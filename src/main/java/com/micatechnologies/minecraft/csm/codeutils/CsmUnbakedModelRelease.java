package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.Csm;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.model.BlockPart;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Once baking is done, lets go of the element copies Forge made to retexture CSM's models.
 *
 * <p>For every blockstate variant that sets {@code textures}, Forge's
 * {@code VanillaModelWrapper.retexture} copies the whole model: a new {@link ModelBlock} with a
 * new {@link BlockPart} and a new face map for every element. The copy is only needed to bake
 * that variant, but the baked model keeps it reachable afterwards: the baked wrapper holds the
 * {@code VanillaModelWrapper} it came from (for Forge's animation support, which re-bakes from
 * it), and so do the unbaked variant models Forge caches until the next reload. With every
 * module that came to 138 thousand model copies holding 1.3 million elements, about 440 MB.</p>
 *
 * <p>After the bake ({@link ModelBakeEvent}, lowest priority) this walks the unbaked variant
 * models under {@code csm:} locations in Forge's model cache, finds each retextured
 * {@code VanillaModelWrapper} copy, and empties its element list. The objects stay where they
 * are; only the elements they no longer use are released. A model that is itself in the cache
 * (a model file, not a per-variant copy) is never touched, nor is any element list one of them
 * uses, so everything that can still be asked for a bake after this is intact.</p>
 *
 * <p>What would need the released elements is a second bake of the same copy. Forge does that
 * in two places only: its animation state machine (a block with the {@code AnimationProperty}
 * unlisted property, or an item with the animation capability), which no CSM block or item
 * uses; and nothing else, since a resource reload makes a new model loader, clears the cache
 * and loads every model again from its file. <b>The rule this makes:</b> never bake a CSM
 * variant's unbaked model again after the bake event; ask the model manager for the baked one,
 * or load the model file afresh through {@link ModelLoaderRegistry}.</p>
 *
 * <p>Then it drops CSM's unbaked models themselves: the {@code csm:} entries of Forge's model
 * cache and of the model loader's maps (see {@link #releaseUnbaked}). After that a CSM model
 * cannot be loaded through Forge again until the next reload, so the rule is stricter still:
 * <b>never ask {@link ModelLoaderRegistry} for a CSM model after the bake.</b></p>
 *
 * @since 2026.9
 */
@SideOnly(Side.CLIENT)
public final class CsmUnbakedModelRelease {

  /** Set to {@code true} to keep the unbaked models, for {@code /csm memstats variants}. */
  public static final String KEEP_PROPERTY = "csm.keepUnbakedModels";

  /**
   * Runs the release on the model cache the bake just used.
   *
   * @param event the bake event
   */
  @SubscribeEvent(priority = EventPriority.LOWEST)
  public void onModelBake(ModelBakeEvent event) {
    long start = System.nanoTime();
    try {
      Class<?> wrapperClass = CsmModelWalk.wrapperClass();
      Field modelField = CsmModelWalk.open(wrapperClass, "model");
      Map<?, ?> cache = CsmModelWalk.modelCache();

      // Everything a model file in the cache uses stays: its wrapper, its model, its elements.
      ReferenceOpenHashSet<Object> keep = new ReferenceOpenHashSet<>();
      for (Object model : cache.values()) {
        if (wrapperClass.isInstance(model)) {
          keep.add(model);
          // With its parents, whose elements a model without its own resolves to.
          for (ModelBlock block = (ModelBlock) modelField.get(model); block != null
              && keep.add(block); block = block.parent) {
            keep.add(block.getElements());
          }
        }
      }

      // The per-variant models under csm: locations, and every wrapper copy inside them.
      List<Object> copies = CsmModelWalk.csmWrappers(cache, wrapperClass);

      long models = 0;
      long elements = 0;
      ReferenceOpenHashSet<Object> cleared = new ReferenceOpenHashSet<>();
      for (Object copy : copies) {
        if (keep.contains(copy)) {
          continue;
        }
        ModelBlock block = (ModelBlock) modelField.get(copy);
        if (block == null || keep.contains(block)) {
          continue;
        }
        List<BlockPart> parts = block.getElements();
        if (parts == null || keep.contains(parts) || parts.isEmpty()
            || block.parent != null && parts == block.parent.getElements()
            || !cleared.add(parts)) {
          continue;
        }
        models++;
        elements += parts.size();
        parts.clear();
        if (parts instanceof ArrayList) {
          ((ArrayList<BlockPart>) parts).trimToSize();
        }
      }
      Csm.getLogger().info("Released the retextured model copies Forge kept after baking: "
              + "{} element lists ({} elements) from {} wrapper copies, {} ms", models, elements,
          copies.size(), (System.nanoTime() - start) / 1_000_000L);
    } catch (Throwable t) {
      // A Forge whose internals differ: keep the copies, which only costs memory.
      Csm.getLogger().warn("Could not release retextured model copies; models are unaffected",
          t);
    }
    if (!Boolean.getBoolean(KEEP_PROPERTY)) {
      releaseUnbaked(event);
    }
  }

  /**
   * Drops CSM's unbaked models from Forge's model cache and the model loader's maps.
   *
   * <p>Forge keeps every model it loaded in {@code ModelLoaderRegistry}'s static cache until
   * the next resource reload, and the {@link ModelLoader} that did the loading stays alive too:
   * every baked vanilla-style model is an inner class of an unbaked {@code VanillaModelWrapper}
   * ({@code this$1}), which is itself an inner class of the loader ({@code this$0}), and Forge's
   * {@code VanillaLoader} and {@code VariantLoader} hold it statically. So its maps of every
   * variant's unbaked model ({@code stateModels}), every parsed blockstate file
   * ({@code blockDefinitions}) and every multipart definition stay reachable. For CSM that was
   * about 240 MB. Nothing reads them once the bake is over: the loader's post-bake report reads
   * only its exception maps, and a reload makes a new loader and clears the cache.</p>
   *
   * <p>Only {@code csm:} entries are removed; other mods' entries are left as Forge keeps them.
   * If anything did ask {@link ModelLoaderRegistry#getModel} for a CSM model afterwards, a plain
   * model or variant would be read again from its file; a multipart variant would not, since
   * its definition is gone, which is why the rule is never to load a CSM model through Forge
   * after the bake. Start the game with {@code -Dcsm.keepUnbakedModels=true} to keep them, for
   * {@code /csm memstats variants}, which counts them.</p>
   */
  private void releaseUnbaked(ModelBakeEvent event) {
    long start = System.nanoTime();
    try {
      int cacheRemoved = removeCsmKeys(CsmModelWalk.modelCache().keySet());

      ModelLoader loader = event.getModelLoader();
      Map<?, ?> stateModels =
          (Map<?, ?>) CsmModelWalk.open(ModelLoader.class, "stateModels").get(loader);
      Map<?, ?> multipartDefinitions =
          (Map<?, ?>) CsmModelWalk.open(ModelLoader.class, "multipartDefinitions").get(loader);
      Map<?, ?> multipartModels =
          (Map<?, ?>) CsmModelWalk.open(ModelLoader.class, "multipartModels").get(loader);
      Map<?, ?> blockDefinitions = (Map<?, ?>) ObfuscationReflectionHelper
          .findField(ModelBakery.class, "field_177614_t").get(loader);

      // The multipart models built for CSM's definitions go with the definitions. By identity:
      // the loader keys them by the very definition objects it parsed, and a definition's own
      // hash code walks every variant in it.
      ReferenceOpenHashSet<Object> csmDefinitions = new ReferenceOpenHashSet<>();
      for (Map.Entry<?, ?> e : multipartDefinitions.entrySet()) {
        if (CsmModelWalk.isCsm(e.getKey())) {
          csmDefinitions.add(e.getValue());
        }
      }
      int multipartRemoved = multipartModels.size();
      multipartModels.keySet().removeIf(csmDefinitions::contains);
      multipartRemoved -= multipartModels.size();
      int stateRemoved = removeCsmKeys(stateModels.keySet());
      int definitionsRemoved = removeCsmKeys(multipartDefinitions.keySet())
          + removeCsmKeys(blockDefinitions.keySet());
      Csm.getLogger().info("Released CSM's unbaked models after baking: {} from Forge's model "
              + "cache, {} variant models, {} blockstate and multipart definitions and {} "
              + "multipart models from the model loader, {} ms", cacheRemoved, stateRemoved,
          definitionsRemoved, multipartRemoved, (System.nanoTime() - start) / 1_000_000L);
    } catch (Throwable t) {
      // A Forge whose internals differ: keep them, which only costs memory.
      Csm.getLogger().warn("Could not release CSM's unbaked models; models are unaffected", t);
    }
  }

  private static int removeCsmKeys(Collection<?> keys) {
    int before = keys.size();
    keys.removeIf(CsmModelWalk::isCsm);
    return before - keys.size();
  }
}
