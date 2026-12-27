package com.micatechnologies.minecraft.csm.technology.radio;

import java.lang.reflect.Method;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Line;
import javax.sound.sampled.Mixer;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Which sound devices the radio captures from and plays to. Minecraft offers no choice of device,
 * so the choice belongs to LDIC, which CSM asks by reflection (LDIC stays optional): its
 * {@code LdicApi.audio()} names a voice capture and a voice playback mixer, or null for the Java
 * Sound default. Without LDIC, or with an LDIC older than its audio API (version 4), the radio
 * uses the Java Sound defaults, which are Windows' default recording and playback devices.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
final class RadioDevices {

  private static final Logger LOGGER = LogManager.getLogger("CSM-Radio");
  private static final String API = "com.micatechnologies.minecraft.ldic.api.LdicApi";
  private static final int MIN_API = 4;

  private static boolean resolved;
  @Nullable
  private static Object audio;
  @Nullable
  private static Method capture;
  @Nullable
  private static Method playback;

  /** Set by LDIC's listener when a choice changes, for the speaker side to reopen its line. */
  static volatile boolean changed;

  private RadioDevices() {
  }

  private static synchronized void resolve() {
    if (resolved) {
      return;
    }
    resolved = true;
    if (!Loader.isModLoaded("ldic")) {
      return;
    }
    try {
      Class<?> api = Class.forName(API);
      int version = api.getField("API_VERSION").getInt(null);
      if (version < MIN_API) {
        LOGGER.info("Radio: LDIC audio API {} is older than {}; using the default devices",
            version, MIN_API);
        return;
      }
      Object devices = api.getMethod("audio").invoke(null);
      if (devices == null) {
        return;
      }
      Class<?> type = devices.getClass();
      capture = publicMethod(type, "voiceCaptureMixer");
      playback = publicMethod(type, "voicePlaybackMixer");
      publicMethod(type, "addListener", Runnable.class).invoke(devices,
          (Runnable) () -> changed = true);
      audio = devices;
    } catch (Exception | LinkageError e) {
      LOGGER.warn("Radio: could not reach LDIC's audio devices ({}); using the defaults",
          e.toString());
      audio = null;
    }
  }

  /** A method by name, looked up on the public interfaces first so a hidden class still works. */
  private static Method publicMethod(Class<?> type, String name, Class<?>... args)
      throws NoSuchMethodException {
    for (Class<?> c = type; c != null; c = c.getSuperclass()) {
      for (Class<?> i : c.getInterfaces()) {
        try {
          return i.getMethod(name, args);
        } catch (NoSuchMethodException ignored) {
          // Not on this one.
        }
      }
    }
    Method method = type.getMethod(name, args);
    method.setAccessible(true);
    return method;
  }

  @Nullable
  private static Object call(@Nullable Method method) {
    if (audio == null || method == null) {
      return null;
    }
    try {
      return method.invoke(audio);
    } catch (Exception | LinkageError e) {
      return null;
    }
  }

  /** LDIC's chosen voice capture mixer, or null for the default. */
  @Nullable
  static Mixer.Info captureMixer() {
    resolve();   // first: it is what finds the method passed below
    Object info = call(capture);
    return info instanceof Mixer.Info ? (Mixer.Info) info : null;
  }

  /** LDIC's chosen voice playback mixer, or null for the default. */
  @Nullable
  static Mixer.Info playbackMixer() {
    resolve();
    Object info = call(playback);
    return info instanceof Mixer.Info ? (Mixer.Info) info : null;
  }

  /**
   * A line from the chosen mixer when there is one and it offers the line, else from the Java
   * Sound default.
   *
   * @throws Exception when neither can supply it
   */
  static Line open(@Nullable Mixer.Info chosen, DataLine.Info info) throws Exception {
    if (chosen != null) {
      try {
        Mixer mixer = AudioSystem.getMixer(chosen);
        if (mixer.isLineSupported(info)) {
          return mixer.getLine(info);
        }
      } catch (Exception | LinkageError e) {
        // Unplugged since LDIC answered, or the driver refused: the default below.
      }
    }
    return AudioSystem.getLine(info);
  }
}
