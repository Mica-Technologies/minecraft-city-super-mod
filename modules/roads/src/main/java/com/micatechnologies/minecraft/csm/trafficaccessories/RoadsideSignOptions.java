package com.micatechnologies.minecraft.csm.trafficaccessories;

/**
 * The settings the radar speed sign and the school zone beacon share: they are made to stand on
 * the same pole, so they offer the same panel sizes and step their settings the same way.
 *
 * @since 2026.12
 */
final class RoadsideSignOptions {

  /** Selectable panel sizes, as a multiplier on the drawn assembly. */
  static final float[] SCALES = {0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
  static final String[] SCALE_NAMES = {"75%", "100%", "125%", "150%", "200%"};

  /** How far one step moves a posted speed. */
  private static final int SPEED_STEP = 5;

  private RoadsideSignOptions() {
  }

  /** An index stepped past either end of a list of {@code count}, brought round to the other. */
  static int wrap(int index, int count) {
    return Math.floorMod(index, count);
  }

  /**
   * A posted speed moved by some steps. Past either end it goes to the other one.
   *
   * @param speed the speed now
   * @param steps how many steps, down if negative
   * @param min   the lowest speed the sign posts
   * @param max   the highest
   */
  static int stepSpeed(int speed, int steps, int min, int max) {
    int next = speed + steps * SPEED_STEP;
    return next > max ? min : next < min ? max : next;
  }
}
