package com.micatechnologies.minecraft.csm.lifesafety;

/**
 * Who is told in chat that a fire alarm control panel went into alarm, started a drill or was
 * reset (the server's {@code fireAlarms.alarmAnnouncements} setting).
 *
 * @author Mica Technologies
 * @since 2026.12
 */
enum FireAlarmAnnouncements {
  /** Nobody. */
  OFF,
  /** Players near the panel. */
  NEARBY,
  /** Every player, in every dimension. */
  EVERYONE;

  /** How far from the panel a player still counts as near it, in blocks. */
  static final double NEARBY_RANGE = 128.0;

  /** The setting by the name written in the file, {@link #EVERYONE} for anything else. */
  static FireAlarmAnnouncements fromConfig(String name) {
    for (FireAlarmAnnouncements value : values()) {
      if (value.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
        return value;
      }
    }
    return EVERYONE;
  }

  /**
   * Whether a player is told.
   *
   * @param sameDimension whether the player is in the panel's dimension
   * @param distanceSq    how far the player is from the panel, squared
   *
   * @return whether the player is told
   */
  boolean reaches(boolean sameDimension, double distanceSq) {
    return this == EVERYONE
        || (this == NEARBY && sameDimension && distanceSq <= NEARBY_RANGE * NEARBY_RANGE);
  }
}
