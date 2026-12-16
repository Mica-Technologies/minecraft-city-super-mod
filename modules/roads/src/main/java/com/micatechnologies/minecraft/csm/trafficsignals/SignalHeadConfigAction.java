package com.micatechnologies.minecraft.csm.trafficsignals;

/**
 * Enum representing the configurable properties of a traffic signal head that can be cycled
 * via the signal head configuration GUI.
 */
public enum SignalHeadConfigAction {
  CYCLE_BODY_COLOR,
  CYCLE_DOOR_COLOR,
  CYCLE_VISOR_COLOR,
  CYCLE_VISOR_TYPE,
  CYCLE_BODY_TILT,
  CYCLE_BULB_STYLE,
  CYCLE_BULB_TYPE,
  CYCLE_ALTERNATE_FLASH,
  TOGGLE_AGING,
  TOGGLE_HORIZONTAL,
  CYCLE_MOUNT_TYPE,
  CYCLE_MOUNT_COLOR,
  // Appended (not inserted) so existing button-id/packet ordinals stay stable.
  CYCLE_BODY_STYLE,
  /** Forgets the programmed visibility area; programming one is the visibility tool's job. */
  CLEAR_VISIBILITY_AREA,
  /** Steps how far the whole head is tipped forward to look down at the road. */
  CYCLE_BODY_PITCH,
  /** Switches the plain visors between tipped down and level. */
  TOGGLE_VISOR_TILT
}
