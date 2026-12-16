package com.micatechnologies.minecraft.csm.trafficsignals;

/**
 * Enum defining the available modes for the signal head configuration tool. Each mode corresponds
 * to a configurable property of a traffic signal head block.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public enum ItemSignalHeadConfigToolMode {
  OPEN_GUI("Open Config GUI"),
  CYCLE_BODY_COLOR("Cycle Body Color"),
  CYCLE_DOOR_COLOR("Cycle Door Color"),
  CYCLE_VISOR_COLOR("Cycle Visor Color"),
  CYCLE_VISOR_TYPE("Cycle Visor Type"),
  CYCLE_BODY_TILT("Cycle Body Tilt"),
  CYCLE_BULB_STYLE("Cycle Bulb Style"),
  CYCLE_BULB_TYPE("Cycle Bulb Type"),
  CYCLE_SIGNAL_COLOR("Cycle Signal Color"),
  CYCLE_ALTERNATE_FLASH("Cycle Alternate Flash"),
  CYCLE_MOUNT_TYPE("Cycle Mount Type"),
  // Appended (not inserted) so saved tools' NBT mode ordinals stay stable.
  CYCLE_BODY_STYLE("Cycle Body Style"),
  CYCLE_NUDGE_FORWARD("Nudge Forward/Back"),
  CYCLE_NUDGE_SIDE("Nudge Left/Right"),
  CYCLE_BODY_PITCH("Cycle Downward Tilt"),
  TOGGLE_VISOR_TILT("Toggle Visor Tilt");

  private final String friendlyName;

  ItemSignalHeadConfigToolMode(String friendlyName) {
    this.friendlyName = friendlyName;
  }

  public String getFriendlyName() {
    return friendlyName;
  }
}
