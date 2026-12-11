package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.util.IStringSerializable;
import org.jetbrains.annotations.NotNull;

/**
 * How far a signal head (or a pedestrian signal, blank-out sign or lane-control signal) is turned
 * about the vertical from square to its block facing.
 *
 * <p>The first five are the original 22.5 and 45 degree steps. The eight after them square a head
 * up to a street at one of the road paint's slants (1:2, 1:3, 1:4 and 1:8, the angles of the
 * angled mast arms), {@code atan(1/N)} either way. The ordinal is what the tile entities save, so
 * a tilt is only ever added at the end; the configuration tools cycle them in angle order
 * ({@link #getNextTilt()}), not ordinal order.</p>
 *
 * <p>Left is a turn toward the viewer's left seen from in front of the head: a negative angle in
 * the renderers' rotation about +Y, where north is 0 and east 270.</p>
 */
public enum TrafficSignalBodyTilt implements IStringSerializable {
  LEFT_ANGLE("left_angle", "Left Angle (45\u00b0)", -45.0f),
  LEFT_TILT("left_tilt", "Left Tilt (22.5\u00b0)", -22.5f),
  NONE("none", "None", 0.0f),
  RIGHT_TILT("right_tilt", "Right Tilt (22.5\u00b0)", 22.5f),
  RIGHT_ANGLE("right_angle", "Right Angle (45\u00b0)", 45.0f),
  LEFT_1X2("left_1x2", "Left 1:2 Slope (26.6\u00b0)", -slope(2)),
  RIGHT_1X2("right_1x2", "Right 1:2 Slope (26.6\u00b0)", slope(2)),
  LEFT_1X3("left_1x3", "Left 1:3 Slope (18.4\u00b0)", -slope(3)),
  RIGHT_1X3("right_1x3", "Right 1:3 Slope (18.4\u00b0)", slope(3)),
  LEFT_1X4("left_1x4", "Left 1:4 Slope (14.0\u00b0)", -slope(4)),
  RIGHT_1X4("right_1x4", "Right 1:4 Slope (14.0\u00b0)", slope(4)),
  LEFT_1X8("left_1x8", "Left 1:8 Slope (7.1\u00b0)", -slope(8)),
  RIGHT_1X8("right_1x8", "Right 1:8 Slope (7.1\u00b0)", slope(8));

  /** The order the configuration tools step through, by angle from full left to full right. */
  private static final TrafficSignalBodyTilt[] CYCLE = {
      LEFT_ANGLE, LEFT_1X2, LEFT_TILT, LEFT_1X3, LEFT_1X4, LEFT_1X8, NONE,
      RIGHT_1X8, RIGHT_1X4, RIGHT_1X3, RIGHT_TILT, RIGHT_1X2, RIGHT_ANGLE};

  /**
   * Model units (sixteenths of a block) a head is nudged sideways per degree of tilt, to stay
   * visually centred: the original steps moved 2 at 22.5 and 4 at 45.
   */
  private static final float LATERAL_OFFSET_PER_DEGREE = 4.0f / 45.0f;

  private final String name;
  private final String friendlyName;
  private final float degrees;

  TrafficSignalBodyTilt(String name, String friendlyName, float degrees) {
    this.name = name;
    this.friendlyName = friendlyName;
    this.degrees = degrees;
  }

  private static float slope(int run) {
    return (float) Math.toDegrees(Math.atan(1.0 / run));
  }

  /** The tilt saved as {@code ordinal}, or the first for one this version does not have. */
  public static TrafficSignalBodyTilt fromNBT(int ordinal) {
    int finalOrdinal = ordinal;
    if (ordinal < 0 || ordinal >= values().length) {
      finalOrdinal = 0;
    }
    return values()[finalOrdinal];
  }

  /** The name the configuration tools and GUIs show. */
  public String getFriendlyName() {
    return friendlyName;
  }

  /**
   * The turn from square, in degrees about +Y as the renderers rotate: negative to the left.
   *
   * @return the signed angle
   */
  public float getDegrees() {
    return degrees;
  }

  /**
   * How far a head with this tilt is nudged along its own X axis to stay visually centred, in model
   * units: exactly -2/+2 and -4/+4 for the original steps, in proportion for the others.
   *
   * @return the shift, positive for a left tilt
   */
  public float getLateralOffset() {
    return -degrees * LATERAL_OFFSET_PER_DEGREE;
  }

  /** The next tilt in angle order, after full right back to full left. */
  public TrafficSignalBodyTilt getNextTilt() {
    for (int i = 0; i < CYCLE.length; i++) {
      if (CYCLE[i] == this) {
        return CYCLE[(i + 1) % CYCLE.length];
      }
    }
    return NONE;
  }

  /** The previous tilt in angle order, before full left round to full right. */
  public TrafficSignalBodyTilt getPreviousTilt() {
    for (int i = 0; i < CYCLE.length; i++) {
      if (CYCLE[i] == this) {
        return CYCLE[(i + CYCLE.length - 1) % CYCLE.length];
      }
    }
    return NONE;
  }

  /** The ordinal, which the tile entities save. */
  public int toNBT() {
    return ordinal();
  }

  @Override
  public @NotNull String getName() {
    return this.name;
  }
}
