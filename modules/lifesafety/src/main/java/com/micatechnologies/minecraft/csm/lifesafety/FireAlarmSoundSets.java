package com.micatechnologies.minecraft.csm.lifesafety;

/**
 * Selectable alarm tone sets. An appliance with two tones keeps the choice in its metadata
 * ({@link BlockFireAlarmSounderMetaSoundFactory}), one with more in a
 * {@link TileEntityFireAlarmSoundIndex}.
 *
 * <p>A set belongs to a family of appliances rather than to any one of them: every Gentex GOS-based
 * unit offers the same five tones and every Simplex 4903 the same two, and a copy of the list per
 * block class is a copy that can drift out of step with the others. The Commander 3 and the
 * Commander 5 read one of these; the 4903s, horizontal and vertical, read another; every
 * Wheelock MT reads the MT's pair.</p>
 */
public final class FireAlarmSoundSets {

  /** The Gentex GOS tones, in the order a block cycles through them. */
  public static final String[] GENTEX_GOS = {
      "csm:gentex_gos_code3",
      "csm:gentex_gos_code3_chime",
      "csm:gentex_gos_whoop",
      "csm:gentex_gos_continuous_chime",
      "csm:broken_gentex_gos"
  };

  /** Human-readable names for {@link #GENTEX_GOS}, in the same order. */
  public static final String[] GENTEX_GOS_NAMES = {
      "Code 3 Horn",
      "Code 3 Chime",
      "Whoop",
      "Continuous Chime",
      "Broken GOS"
  };

  /** The Simplex 4903's two tones, in the order a block cycles through them. */
  public static final String[] SIMPLEX_4903 = {
      "csm:4030code44",
      "csm:stahorn"
  };

  /** Human-readable names for {@link #SIMPLEX_4903}, in the same order. */
  public static final String[] SIMPLEX_4903_NAMES = {
      "Old",
      "New"
  };

  /** The Wheelock MT's two tones, in the order a block cycles through them. */
  public static final String[] WHEELOCK_MT = {
      "csm:mt_code3",
      "csm:wheelockas"
  };

  /** Human-readable names for {@link #WHEELOCK_MT}, in the same order. */
  public static final String[] WHEELOCK_MT_NAMES = {
      "MT Code 3",
      "Wheelock AS"
  };

  /** The Wheelock AS and Exceeder's two tones, in the order a block cycles through them. */
  public static final String[] WHEELOCK_AS = {
      "csm:wheelockas",
      "csm:marchtime_as"
  };

  /** Human-readable names for {@link #WHEELOCK_AS}, in the same order. */
  public static final String[] WHEELOCK_AS_NAMES = {
      "Code 3",
      "Marchtime"
  };

  /** The Wheelock 7002T's two speeds, in the order it cycles through them. */
  public static final String[] WHEELOCK_7002T = {
      "csm:7002t_medspeed",
      "csm:7002t_slowspeed"
  };

  /** Human-readable names for {@link #WHEELOCK_7002T}, in the same order. */
  public static final String[] WHEELOCK_7002T_NAMES = {
      "Normal",
      "Slow"
  };

  /** The Simplex 4050 and 4051's two tones, in the order a block cycles through them. */
  public static final String[] SIMPLEX_4050 = {
      "csm:2910calcode",
      "csm:simplex_4051_marchtime"
  };

  /** Human-readable names for {@link #SIMPLEX_4050}, in the same order. */
  public static final String[] SIMPLEX_4050_NAMES = {
      "California Code",
      "March Time"
  };

  /** The KAC sounder's two tones, in the order it cycles through them. */
  public static final String[] KAC = {
      "csm:kac_continuous",
      "csm:kac_code3"
  };

  /** Human-readable names for {@link #KAC}, in the same order. */
  public static final String[] KAC_NAMES = {
      "Continuous",
      "Code 3"
  };

  /** The fire alarm bell's four ring patterns, in the order a bell cycles through them. */
  public static final String[] BELL = {
      "csm:code3_bell",
      "csm:code44_bell",
      "csm:continuous_bell",
      "csm:marchtime_bell"
  };

  /** Human-readable names for {@link #BELL}, in the same order. */
  public static final String[] BELL_NAMES = {
      "Code 3",
      "Code 4-4",
      "Continuous",
      "March Time"
  };

  private FireAlarmSoundSets() {
  }
}
