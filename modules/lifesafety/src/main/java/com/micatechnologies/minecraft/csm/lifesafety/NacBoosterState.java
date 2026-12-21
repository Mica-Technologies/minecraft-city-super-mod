package com.micatechnologies.minecraft.csm.lifesafety;

import javax.annotation.Nullable;

/**
 * What a NAC booster should be doing this second, worked out from what its panel says: whether
 * it is in fire alarm or running the storm warning (as {@code FireAlarmPanelRegistry} lists it),
 * and, when the panel's tile entity can be read, which zones are in alarm, whether it is silenced,
 * and which voice evacuation message plays.
 *
 * <p>The registry decides whether anything sounds, as it does for the door holders and
 * annunciators that follow a panel: a panel leaves it when it is reset, broken or its chunk
 * unloads, so a booster can never keep sounding for a panel that has gone quiet. The tile entity
 * only fills in the detail; without it (which a panel kept loaded while it sounds should not be)
 * the booster sounds every zone, unsilenced, with the first message.</p>
 *
 * <p>Pure: no world, so it is tested on its own.</p>
 *
 * @since 2026.12
 */
public final class NacBoosterState {

  /** What can be read off a loaded panel. */
  public static final class PanelView {

    final boolean alarm;
    final boolean storm;
    final boolean silenced;
    final int zones;
    final String voiceSound;
    final boolean glitchy;

    public PanelView(boolean alarm, boolean storm, boolean silenced, int zones,
        String voiceSound, boolean glitchy) {
      this.alarm = alarm;
      this.storm = storm;
      this.silenced = silenced;
      this.zones = zones;
      this.voiceSound = voiceSound;
      this.glitchy = glitchy;
    }
  }

  /** The state of a booster whose panel is quiet, missing or unlinked. */
  public static final NacBoosterState QUIET =
      new NacBoosterState(false, false, false, 0, DefaultVoice.NAME, false);

  public final boolean alarm;
  public final boolean storm;
  public final boolean silenced;
  /** The zones in alarm, a {@link FireAlarmZones} mask; 0 when not in alarm. */
  public final int zones;
  public final String voiceSound;
  public final boolean glitchy;

  private NacBoosterState(boolean alarm, boolean storm, boolean silenced, int zones,
      String voiceSound, boolean glitchy) {
    this.alarm = alarm;
    this.storm = storm;
    this.silenced = silenced;
    this.zones = zones;
    this.voiceSound = voiceSound;
    this.glitchy = glitchy;
  }

  /**
   * Works out the booster's state.
   *
   * @param registryAlarm whether the registry lists the panel in fire alarm
   * @param registryStorm whether the registry lists the panel running the storm warning
   * @param panel         the panel as read, or {@code null} if it could not be (not loaded)
   *
   * @return what the booster does
   */
  public static NacBoosterState resolve(boolean registryAlarm, boolean registryStorm,
      @Nullable PanelView panel) {
    if (!registryAlarm && !registryStorm) {
      return QUIET;
    }
    if (panel == null) {
      return new NacBoosterState(registryAlarm, registryStorm, false,
          registryAlarm ? FireAlarmZones.ALL : 0, DefaultVoice.NAME, false);
    }
    // Both must agree: the registry for whether, the panel for how
    boolean alarm = registryAlarm && panel.alarm;
    boolean storm = registryStorm && panel.storm;
    if (!alarm && !storm) {
      return QUIET;
    }
    return new NacBoosterState(alarm, storm, alarm && panel.silenced,
        alarm ? panel.zones : 0,
        panel.voiceSound == null ? DefaultVoice.NAME : panel.voiceSound, panel.glitchy);
  }

  /** The first voice evacuation message, which a panel plays until another is picked. */
  static final class DefaultVoice {

    static final String NAME = "csm:svenew";

    private DefaultVoice() {
    }
  }
}
