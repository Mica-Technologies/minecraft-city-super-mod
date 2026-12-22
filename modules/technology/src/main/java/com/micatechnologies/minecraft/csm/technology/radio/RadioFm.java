package com.micatechnologies.minecraft.csm.technology.radio;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Broadcast FM, through LDEncore's stations: the radios with an FM band play whatever LDEncore
 * station reaches them on the frequency they are tuned to.
 *
 * <p>LDEncore is optional and never named at compile time. Its portable-radio facade
 * ({@code dev.theatricalmod.theatrical.api.radio.PortableRadio}, all static, client thread
 * only) is looked up once by reflection; a later version only adds to it. LDEncore
 * owns everything about the sound: the stream, coverage (judged on its server at the position
 * given), the gain from its own sliders, and playing each station once from the nearest of the
 * keys tuned to it. CSM tells it, every tick, each radio tuned to FM that this client can hear:
 * a key, the frequency, a volume and where the radio is. A key not refreshed for a second is
 * dropped by LDEncore, so a radio switched off or out of earshot needs nothing more than not
 * being named again; {@link #endTick} releases them at once anyway.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class RadioFm {

  private static final Logger LOGGER = LogManager.getLogger("CSM-Radio");
  private static final String MOD_ID = "theatrical";
  private static final String FACADE = "dev.theatricalmod.theatrical.api.radio.PortableRadio";
  /** The first version this class can call; later ones only add to it. */
  private static final int FIRST_VERSION = 1;

  private static boolean looked;
  @Nullable
  private static MethodHandle tune;
  private static MethodHandle release;
  private static MethodHandle nowPlaying;
  private static MethodHandle signal;
  private static MethodHandle receivable;
  /** Several speakers on one receiver; null with an LDEncore from before it. */
  @Nullable
  private static MethodHandle tuneSpeakers;

  private static Set<String> tunedLastTick = new HashSet<>();
  private static Set<String> tunedThisTick = new HashSet<>();

  private RadioFm() {
  }

  /** Whether LDEncore is installed with a facade this version knows. */
  public static boolean isAvailable() {
    lookUp();
    return tune != null;
  }

  private static void lookUp() {
    if (looked) {
      return;
    }
    looked = true;
    if (!Loader.isModLoaded(MOD_ID)) {
      return;
    }
    try {
      Class<?> c = Class.forName(FACADE);
      MethodHandles.Lookup lookup = MethodHandles.publicLookup();
      int version = (int) lookup.findStatic(c, "apiVersion", MethodType.methodType(int.class))
          .invokeExact();
      if (version < FIRST_VERSION) {
        LOGGER.info("Radio: LDEncore's portable radio API is version {}, not {}; broadcast FM "
            + "is off", version, FIRST_VERSION);
        return;
      }
      MethodHandle t = lookup.findStatic(c, "tune", MethodType.methodType(void.class,
          String.class, int.class, float.class, double.class, double.class, double.class,
          boolean.class));
      release = lookup.findStatic(c, "release", MethodType.methodType(void.class, String.class));
      nowPlaying = lookup.findStatic(c, "nowPlaying", MethodType.methodType(String[].class,
          String.class));
      signal = lookup.findStatic(c, "signal", MethodType.methodType(int.class, String.class));
      receivable = lookup.findStatic(c, "receivable", MethodType.methodType(int[].class,
          double.class, double.class, double.class));
      try {
        tuneSpeakers = lookup.findStatic(c, "tuneSpeakers", MethodType.methodType(void.class,
            String.class, int.class, float.class, double.class, double.class, double.class,
            double[].class, float.class));
      } catch (NoSuchMethodException e) {
        tuneSpeakers = null;
      }
      tune = t;
      LOGGER.info("Radio: broadcast FM plays LDEncore's stations");
    } catch (Throwable e) {
      tune = null;
      LOGGER.info("Radio: LDEncore has no portable radio API this version knows ({}); "
          + "broadcast FM is off", e.toString());
    }
  }

  /**
   * Tells LDEncore a radio this client hears is tuned to FM. Call each tick for each such radio,
   * between ticks' {@link #endTick} calls.
   *
   * @param key      the radio's key, the same every tick
   * @param tenths   its frequency in tenths of a megahertz
   * @param volume   0 to 1
   * @param x        where it is
   * @param y        where it is
   * @param z        where it is
   * @param listener whether it is the listener's own (played in their ear)
   */
  static void tune(String key, int tenths, float volume, double x, double y, double z,
      boolean listener) {
    if (!isAvailable()) {
      return;
    }
    try {
      tune.invokeExact(key, tenths, volume, x, y, z, listener);
      tunedThisTick.add(key);
    } catch (Throwable e) {
      fail(e);
    }
  }

  /**
   * Tells LDEncore an intercom zone is playing a station: received at the intercom, heard from
   * its speakers. An LDEncore from before it had speakers plays it from the nearest one, as a
   * radio standing there.
   *
   * @param key      the zone's key, the same every tick
   * @param tenths   its frequency in tenths of a megahertz
   * @param volume   0 to 1; 0 holds the station silent, ready to come back
   * @param receiver where the station is received
   * @param speakers the zone's speakers near the listener, nearest first
   * @param range    how far a speaker carries, in blocks
   */
  public static void tuneSpeakers(String key, int tenths, float volume, BlockPos receiver,
      List<BlockPos> speakers, float range) {
    if (!isAvailable() || speakers.isEmpty()) {
      return;
    }
    if (tuneSpeakers == null) {
      BlockPos at = speakers.get(0);
      tune(key, tenths, volume, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, false);
      return;
    }
    double[] xyz = new double[speakers.size() * 3];
    for (int i = 0; i < speakers.size(); i++) {
      BlockPos p = speakers.get(i);
      xyz[i * 3] = p.getX() + 0.5;
      xyz[i * 3 + 1] = p.getY() + 0.5;
      xyz[i * 3 + 2] = p.getZ() + 0.5;
    }
    try {
      tuneSpeakers.invokeExact(key, tenths, volume, receiver.getX() + 0.5,
          receiver.getY() + 0.5, receiver.getZ() + 0.5, xyz, range);
      tunedThisTick.add(key);
    } catch (Throwable e) {
      fail(e);
    }
  }

  /** At the end of a tick: releases every key not tuned during it. */
  static void endTick() {
    if (!isAvailable()) {
      return;
    }
    for (String key : tunedLastTick) {
      if (!tunedThisTick.contains(key)) {
        releaseKey(key);
      }
    }
    Set<String> swap = tunedLastTick;
    tunedLastTick = tunedThisTick;
    tunedThisTick = swap;
    tunedThisTick.clear();
  }

  /** Releases every key (leaving a world). */
  static void releaseAll() {
    if (!isAvailable()) {
      return;
    }
    for (String key : tunedLastTick) {
      releaseKey(key);
    }
    tunedLastTick.clear();
    tunedThisTick.clear();
  }

  private static void releaseKey(String key) {
    try {
      release.invokeExact(key);
    } catch (Throwable e) {
      fail(e);
    }
  }

  /** {call sign, title, artist} for what a key hears, or null with no signal. */
  @Nullable
  public static String[] nowPlaying(String key) {
    if (!isAvailable()) {
      return null;
    }
    try {
      return (String[]) nowPlaying.invokeExact(key);
    } catch (Throwable e) {
      fail(e);
      return null;
    }
  }

  /** The signal a key has, 0 to 100. */
  public static int signal(String key) {
    if (!isAvailable()) {
      return 0;
    }
    try {
      return (int) signal.invokeExact(key);
    } catch (Throwable e) {
      fail(e);
      return 0;
    }
  }

  /** The broadcast frequencies (tenths) with a signal at a position: for seek. */
  public static int[] receivable(double x, double y, double z) {
    if (!isAvailable()) {
      return new int[0];
    }
    try {
      int[] out = (int[]) receivable.invokeExact(x, y, z);
      return out == null ? new int[0] : out;
    } catch (Throwable e) {
      fail(e);
      return new int[0];
    }
  }

  /** A call that threw: turn the bridge off for the session rather than throw every tick. */
  private static void fail(Throwable e) {
    LOGGER.warn("Radio: LDEncore's portable radio API failed ({}); broadcast FM is off", e.toString());
    tune = null;
  }
}
