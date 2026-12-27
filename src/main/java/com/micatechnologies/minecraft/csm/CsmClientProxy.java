package com.micatechnologies.minecraft.csm;

import com.micatechnologies.minecraft.csm.codeutils.CsmMemStats;
import com.micatechnologies.minecraft.csm.codeutils.CsmMemStatsModels;
import com.micatechnologies.minecraft.csm.codeutils.CsmVersionChecker;
import com.micatechnologies.minecraft.csm.codeutils.EntityCsmSeat;
import com.micatechnologies.minecraft.csm.codeutils.RenderCsmSeat;
import com.micatechnologies.minecraft.csm.codeutils.ICsmProxy;
import com.micatechnologies.minecraft.csm.codeutils.IHasModel;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Sided proxy for initialization and loading of the mod on the client side. This class is
 * referenced by the {@code @SidedProxy} annotation in {@link Csm}. This class is instantiated by
 * Forge.
 *
 * @version 1.0
 * @see ICsmProxy
 * @since 1.0
 */
public class CsmClientProxy implements ICsmProxy {

  /**
   * Pre-initialize the mod. This method is called by Minecraft Forge during pre-initialization.
   *
   * @param event : additionalData[0] The {@link FMLPreInitializationEvent} that is being
   *              processed.
   *
   * @since 1.0
   */
  @Override
  public void preInit(FMLPreInitializationEvent event) {
    // Loads CSM's OBJ models (through Forge's OBJ loader) and bakes each distinct model part
    // once for every variant that names it; see CsmPartBakeCache.
    com.micatechnologies.minecraft.csm.codeutils.CsmPartBakeCache.install();
    // The seat a block that can be sat in puts its rider on: drawn as nothing.
    RenderingRegistry.registerEntityRenderingHandler(EntityCsmSeat.class, RenderCsmSeat::new);

    // Register on the event bus early so we receive ModelRegistryEvent (fires during preInit)
    MinecraftForge.EVENT_BUS.register(this);
    // /csmclient: reports on this game, so it works on a multiplayer server too
    net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new CommandCsmClient());
    // Clears static sound/strobe/cache state on disconnect (see perf plan §15)
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmClientLifecycleHandler());
    // Samples the wall clock once per render frame to drive signal/strobe flash timing
    // (see CsmRenderUtils) — one JNI call per frame rather than one per visible signal.
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils.FrameClock());
    // Puts the modules' model wrappers in place, in the game's bake and in VintageFix's.
    com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers.install();
    // Draws a glass-fronted block's glass in the translucent pass and the rest in the cutout pass.
    com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers.register(
        com.micatechnologies.minecraft.csm.codeutils.CsmGlassLayerModel::wrap);
    // Keeps each state's quads for the multipart models whose blocks ask for it (the arms).
    com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers.register(
        com.micatechnologies.minecraft.csm.codeutils.CsmMultipartQuadCache::wrap);
    // Draws the modules' listed OptiFine emissive companions full-bright without OptiFine.
    com.micatechnologies.minecraft.csm.codeutils.CsmEmissiveOverlay.install();
    // Redraws what stands on a road, on paint or on a desk when the surface under it changes.
    com.micatechnologies.minecraft.csm.codeutils.SettledStackRenderUpdater.register();
    // Bakes the wayfinding panels' signs into the chunk, whichever module ships the block.
    com.micatechnologies.minecraft.csm.codeutils.wayfinding.WayfindingBakedModel.register();
    // Before the stitch, makes the element copies Forge made to retexture variants share one
    // element per distinct element.
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmRetexturedPartSharing());
    // Once baking is done, makes CSM's baked models share their identical quads.
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmQuadSharing());
    // ...and lets go of the element copies Forge made to retexture them, and the unbaked models.
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmUnbakedModelRelease());
    // ...and of the pixel copies CSM's still sprites keep after the atlas is uploaded.
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmSpriteDataRelease());
    // ...and makes the baked models share their equal location strings and transforms.
    MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelInterning());
  }

  /**
   * Registers the mod's models with the game during the model registry event.
   *
   * @param event the model registry event
   *
   * @see ModelRegistryEvent
   * @since 1.0.0
   */
  @SubscribeEvent
  public void registerModels(ModelRegistryEvent event) {
    CsmRegistry.getBlocks().forEach(block -> {
      if (block instanceof IHasModel) {
        ((IHasModel) block).registerModels();
      }
    });
    CsmRegistry.getItems().forEach(item -> {
      if (item instanceof IHasModel) {
        ((IHasModel) item).registerModels();
      }
    });
    // A block that names the states it needs no model for (a property that is only an input to
    // getActualState, a combination it is never drawn in) bakes no variant for them; see
    // ICsmModelStateRules. Before the multipart mapper, which leaves a block that has a mapper
    // alone.
    CsmRegistry.getBlocks().forEach(block -> {
      if (block instanceof com.micatechnologies.minecraft.csm.codeutils.ICsmModelStateRules) {
        ModelLoader.setCustomStateMapper(block,
            new com.micatechnologies.minecraft.csm.codeutils.CsmModelStateRulesMapper(block));
      }
    });
    // Every state of a multipart block on one model location; see CsmMultipartStateMapper.
    com.micatechnologies.minecraft.csm.codeutils.CsmMultipartStateMapper.register(
        CsmRegistry.getBlocks());
  }

  /**
   * Initialize the mod. This method is called by Minecraft Forge during initialization.
   *
   * @param event : additionalData[0] The {@link FMLInitializationEvent} that is being processed.
   *
   * @since 1.0
   */
  @Override
  public void init(FMLInitializationEvent event) {
    // Nothing module-specific lives here any more. Tile-entity renderers and HUD overlays are
    // bound by the owning module's client proxy (Roads & Traffic, Life Safety, HVAC), so that a
    // module can be absent without Core naming a class that is not there.
    //
    // Note: event bus registration moved to preInit() so ModelRegistryEvent is received.
    // The version check handler (onEntityJoinWorld) also benefits from that registration.
  }

  /**
   * Runs the memory report on the client thread, with the baked model figures the server side
   * cannot see.
   *
   * @param outRoot the folder the report is written under
   * @param dump    true to write the full report
   * @param reply   receives the chat lines when the report is done
   */
  @Override
  public void runMemStats(File outRoot, boolean dump, Consumer<List<String>> reply) {
    Minecraft.getMinecraft().addScheduledTask(() -> reply.accept(
        CsmMemStats.run(outRoot, dump, dump, new CsmMemStatsModels())));
  }

  @Override
  public void runMemStatsVariants(Consumer<List<String>> reply) {
    Minecraft.getMinecraft().addScheduledTask(() -> reply.accept(
        com.micatechnologies.minecraft.csm.codeutils.CsmMemStatsVariants.run()));
  }

  @Override
  public void runChunkBuffers(boolean trim, Consumer<List<String>> reply) {
    Minecraft.getMinecraft().addScheduledTask(() -> {
      List<String> lines = new java.util.ArrayList<>();
      if (trim) {
        long freed = com.micatechnologies.minecraft.csm.codeutils.CsmChunkBuilderBuffers.trim(0);
        lines.add(String.format(java.util.Locale.ROOT, "chunkbuffers: trimmed %.1f MB",
            freed / (1024.0 * 1024.0)));
      }
      lines.addAll(com.micatechnologies.minecraft.csm.codeutils.CsmChunkBuilderBuffers.describe());
      reply.accept(lines);
    });
  }

  /** Client ticks between chunk builder upkeep passes: five seconds. */
  private static final int CHUNK_BUILDER_UPKEEP_TICKS = 100;

  private int chunkBuilderUpkeepCountdown = CHUNK_BUILDER_UPKEEP_TICKS;

  /**
   * Keeps vanilla's chunk builders inside their direct memory budget (see
   * {@link com.micatechnologies.minecraft.csm.codeutils.CsmChunkBuilderBuffers#maintain}).
   *
   * @param event the client tick
   */
  @SubscribeEvent
  public void onClientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
    if (event.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END
        || --chunkBuilderUpkeepCountdown > 0) {
      return;
    }
    chunkBuilderUpkeepCountdown = CHUNK_BUILDER_UPKEEP_TICKS;
    if (Minecraft.getMinecraft().world == null) {
      return;
    }
    com.micatechnologies.minecraft.csm.codeutils.CsmChunkBuilderBuffers.maintain();
  }

  @SubscribeEvent
  public void onEntityJoinWorld(EntityJoinWorldEvent event) {
    if (event.getWorld().isRemote
        && event.getEntity() instanceof EntityPlayer
        && event.getEntity() == Minecraft.getMinecraft().player
        && CsmConfig.isUpdateCheckEnabled()) {
      CsmVersionChecker.checkForUpdatesAsync();
    }
  }

  /**
   * Post-initialize the mod. This method is called by Minecraft Forge during post-initialization.
   *
   * @param event : additionalData[0] The {@link FMLPostInitializationEvent} that is being
   *              processed.
   *
   * @since 1.0
   */
  @Override
  public void postInit(FMLPostInitializationEvent event) {
    // Not implemented (yet). The speech engine used to be started here; it is the Text to
    // Speech module's, and that module's client proxy starts it in its own post-initialization.
  }

  /**
   * Load the mod on the server. This method is called by Minecraft Forge during server load.
   *
   * @param event : additionalData[0] The {@link FMLServerStartingEvent} that is being processed.
   *
   * @since 1.0
   */
  @Override
  public void serverLoad(FMLServerStartingEvent event) {
    // Not implemented (yet)
  }

  /**
   * Set the custom model resource location for the specified {@link Item} with the specified
   * metadata and id.
   *
   * @param item The {@link Item} to set the custom model resource location for.
   * @param meta The metadata of the {@link Item} to set the custom model resource location for.
   * @param id   The id to set the custom model resource location for.
   *
   * @since 1.0
   */
  @Override
  public void setCustomModelResourceLocation(Item item, int meta, String id) {
    if (item != null && item.getRegistryName() != null) {
      ModelLoader.setCustomModelResourceLocation(item, meta,
          new ModelResourceLocation(item.getRegistryName(), id));
    }
  }
}
