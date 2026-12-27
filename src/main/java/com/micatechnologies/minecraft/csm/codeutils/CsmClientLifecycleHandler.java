package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side lifecycle event handler that clears static sound/strobe/render caches when the
 * client disconnects from a server or closes a single-player world. Without this, channel
 * sound maps, strobe position registries, and per-position caches survive into the next world
 * the player joins — both a memory leak and a correctness bug (stale strobe positions could
 * render in a different world at the same coordinates). Registered on the Forge event bus
 * during {@code CsmClientProxy.preInit}.
 *
 * <p>The subsystem caches are cleared by the hooks each subsystem registers with
 * {@link CsmLifecycleHooks}; this handler only knows about Core's own display list cache.</p>
 *
 * <p>See the memory &amp; lifecycle hygiene review in
 * {@code assets/docs/agent_progress/PERFORMANCE_IMPROVEMENT_PLAN.md} (§15).</p>
 *
 * @author Mica Technologies
 * @since 2026.6
 */
@SideOnly(Side.CLIENT)
public class CsmClientLifecycleHandler {

  /** How many times the block atlas has been stitched. */
  private static int atlasGeneration;

  /**
   * A number that changes each time the block atlas is stitched (a resource pack change, F3+T).
   * For a renderer that keeps a baked model, a sprite or a display list of its own outside
   * {@link CsmDisplayListCache} and {@link CsmSharedDisplayLists}: what it kept is out of date once
   * this has changed.
   *
   * @return the atlas generation
   */
  public static int getAtlasGeneration() {
    return atlasGeneration;
  }

  /**
   * Releases every cached display list when the block atlas is stitched: the sprites may have
   * moved, and a compiled list keeps the old texture coordinates. Fires on the client thread, which
   * owns the GL context.
   *
   * @param event the stitch event
   */
  @SubscribeEvent
  public void onAtlasStitched(TextureStitchEvent.Post event) {
    atlasGeneration++;
    CsmDisplayListCache.clearAll();
    CsmSharedDisplayLists.clearAll();
  }

  /**
   * Clears all client-side static caches on disconnect. The event fires on the netty thread,
   * so the cleanup (which touches the sound handler) is scheduled onto the client thread.
   *
   * @param event the client disconnection event
   */
  @SubscribeEvent
  public void onClientDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
    Minecraft.getMinecraft().addScheduledTask(() -> {
      CsmLifecycleHooks.runClientDisconnect();
      // Release every cached OpenGL display list. These hold driver/GPU memory, so carrying
      // them into the next world the player joins would be a genuine leak rather than just a
      // stale map. Safe here: addScheduledTask puts this on the client thread, which is the
      // render thread that owns the GL context.
      CsmDisplayListCache.clearAll();
      CsmSharedDisplayLists.clearAll();
      CsmCompileBudget.reset();
    });
  }
}
