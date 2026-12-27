package com.micatechnologies.minecraft.csm.codeutils;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A baked model that adds quads built in code, from what its block's extended state says, to the
 * model it wraps. What is built is cached by key, so blocks that look alike build once. Asked from
 * chunk builder threads: {@link #key} and {@link #bake} must not touch the world.
 *
 * @param <K> what the added quads depend on; compared by {@code equals}
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public abstract class CsmCachedQuadModel<K> extends BakedModelWrapper<IBakedModel> {

  protected CsmCachedQuadModel(IBakedModel original) {
    super(original);
  }

  /** The model class's one cache, from {@link #newCache}. */
  protected abstract Cache<K, List<BakedQuad>> cache();

  /** What to add for a state, or null to add nothing. */
  @Nullable
  protected abstract K key(IExtendedBlockState state);

  /** Builds the quads for a key. */
  protected abstract List<BakedQuad> bake(K key);

  @Override
  @Nonnull
  public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
      long rand) {
    List<BakedQuad> base = originalModel.getQuads(state, side, rand);
    if (side != null || !(state instanceof IExtendedBlockState)) {
      return base;
    }
    K key = key((IExtendedBlockState) state);
    if (key == null) {
      return base;
    }
    List<BakedQuad> added;
    try {
      added = cache().get(key, () -> bake(key));
    } catch (ExecutionException e) {
      added = Collections.emptyList();
    }
    if (base.isEmpty()) {
      return added;
    }
    List<BakedQuad> out = new ArrayList<>(base.size() + added.size());
    out.addAll(base);
    out.addAll(added);
    return out;
  }

  @Override
  public boolean isAmbientOcclusion() {
    return false;
  }

  /** The one Forge's block renderer asks; the wrapper would otherwise pass it to the base model. */
  @Override
  public boolean isAmbientOcclusion(@Nonnull IBlockState state) {
    return false;
  }

  /** A cache of at most {@code max} built models. */
  public static <K> Cache<K, List<BakedQuad>> newCache(int max) {
    return CacheBuilder.newBuilder().maximumSize(max).build();
  }

  /**
   * Puts sprites no model file names on the block atlas, and empties a cache of quads made from
   * them whenever the atlas is stitched again. Client pre-initialisation.
   */
  public static void registerSprites(Cache<?, ?> cache, String... sprites) {
    MinecraftForge.EVENT_BUS.register(new Sprites(cache, sprites));
  }

  /** The stitch listener of one {@link #registerSprites} call. */
  public static final class Sprites {

    private final Cache<?, ?> cache;
    private final String[] sprites;

    private Sprites(Cache<?, ?> cache, String[] sprites) {
      this.cache = cache;
      this.sprites = sprites;
    }

    @SubscribeEvent
    public void onStitch(TextureStitchEvent.Pre event) {
      for (String sprite : sprites) {
        event.getMap().registerSprite(new ResourceLocation(sprite));
      }
      cache.invalidateAll();
    }
  }
}
