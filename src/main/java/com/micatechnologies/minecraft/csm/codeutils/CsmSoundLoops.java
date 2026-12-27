package com.micatechnologies.minecraft.csm.codeutils;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Restarts looping sounds the sound engine has dropped. Reloading the engine (a resource pack
 * change, F3+T) ends every sound without telling anyone, so a handler that starts a loop once and
 * remembers it would believe it is still playing, and the player would hear nothing until the
 * server started it again.
 *
 * @param <K> what the handler keeps its loops by
 * @param <S> the kind of sound
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class CsmSoundLoops<K, S extends ISound> {

  /** Ticks between looks at the loops. */
  private static final int CHECK_TICKS = 20;

  private final Map<K, S> playing;
  private final UnaryOperator<S> again;
  /** The loops found silent at the last look. One just started can be silent for a moment. */
  private Set<S> silent = Collections.emptySet();
  private int ticks;

  private CsmSoundLoops(Map<K, S> playing, UnaryOperator<S> again) {
    this.playing = playing;
    this.again = again;
  }

  /**
   * Watches a handler's loops for the rest of the session.
   *
   * @param playing the handler's own map of the loops that should be playing, changed only on the
   *                client thread
   * @param again   makes a fresh copy of a loop, or {@code null} to leave it silent
   */
  public static <K, S extends ISound> void watch(Map<K, S> playing, UnaryOperator<S> again) {
    MinecraftForge.EVENT_BUS.register(new CsmSoundLoops<>(playing, again));
  }

  @SubscribeEvent
  public void onClientTick(TickEvent.ClientTickEvent event) {
    // A paused game pauses its sounds, which then do not count as playing
    if (event.phase != TickEvent.Phase.END || playing.isEmpty()
        || Minecraft.getMinecraft().isGamePaused() || ++ticks < CHECK_TICKS) {
      return;
    }
    ticks = 0;
    SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
    Set<S> nowSilent = Collections.newSetFromMap(new IdentityHashMap<>());
    for (Map.Entry<K, S> entry : playing.entrySet()) {
      S sound = entry.getValue();
      // One with no such sound in the resources would never play
      if (handler.isSoundPlaying(sound) || handler.getAccessor(sound.getSoundLocation()) == null) {
        continue;
      }
      if (!silent.contains(sound)) {
        nowSilent.add(sound);
        continue;
      }
      S fresh = again.apply(sound);
      if (fresh != null) {
        handler.stopSound(sound);
        entry.setValue(fresh);
        handler.playSound(fresh);
      }
    }
    silent = nowSilent;
  }
}
