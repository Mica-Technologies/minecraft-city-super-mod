package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.CsmConfig;

/**
 * How far a player hears a fire alarm: the {@code fireAlarms} category of {@code csm.cfg}, read
 * each time so {@code /csm reloadconfig} applies to the next sound started. The server sends the
 * range with every start packet ({@link FireAlarmSoundPacket}), and the client's volume falls off
 * over it ({@link FireAlarmVoiceEvacSound}), so a client needs no setting of its own.
 *
 * @since 2026.12
 */
public final class FireAlarmRanges {

  /** The horn range before it was a setting: sounder volume 2.0 x 16. */
  public static final float DEFAULT_HORN = 32.0f;

  /** The voice evacuation and storm range before it was a setting: volume 3.0 x 16. */
  public static final float DEFAULT_VOICE_EVAC = 48.0f;

  private FireAlarmRanges() {
  }

  /**
   * How far a horn, bell or sounder is heard, and its strobe seen, in blocks.
   *
   * @return the configured range, 32 by default
   */
  public static float horn() {
    return CsmConfig.getFireAlarmHornHearingRange();
  }

  /**
   * How far the voice evacuation message is heard from a speaker, in blocks.
   *
   * @return the configured range, 48 by default
   */
  public static float voiceEvac() {
    return CsmConfig.getFireAlarmVoiceEvacHearingRange();
  }

  /**
   * How far the storm warning is heard from a speaker: the voice evacuation range, since it plays
   * on the same speakers.
   *
   * @return the configured range, 48 by default
   */
  public static float storm() {
    return voiceEvac();
  }

  /**
   * The farther of the two ranges: how far from an appliance anything of a fire alarm is heard.
   *
   * @return the larger range
   */
  public static float max() {
    return Math.max(horn(), voiceEvac());
  }
}
