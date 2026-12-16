package com.micatechnologies.minecraft.csm.trafficsignals.logic;

/**
 * How far a signal head is tipped forward from plumb, so its faces look down at the road: the aim
 * a head on a tall mast arm or a span over a hill is given in the field.
 *
 * <p>Independent of {@link TrafficSignalBodyTilt}, which turns a head about the vertical. The
 * pitch turns it about its own left-right axis, applied inside the tilt so a head that is both
 * turned and tipped tips toward wherever it now faces. The ordinal is what the tile entity saves,
 * so a step is only ever added at the end.</p>
 */
public enum TrafficSignalBodyPitch {
  NONE("None", 0.0f),
  DOWN_5("Down 5°", 5.0f),
  DOWN_10("Down 10°", 10.0f),
  DOWN_15("Down 15°", 15.0f);

  private final String friendlyName;
  private final float degrees;

  TrafficSignalBodyPitch(String friendlyName, float degrees) {
    this.friendlyName = friendlyName;
    this.degrees = degrees;
  }

  /** The pitch saved as {@code ordinal}, or none for one this version does not have. */
  public static TrafficSignalBodyPitch fromNBT(int ordinal) {
    return ordinal < 0 || ordinal >= values().length ? NONE : values()[ordinal];
  }

  /** @return the value to save */
  public int toNBT() {
    return ordinal();
  }

  /** @return the name shown in the configuration GUI and tool */
  public String getFriendlyName() {
    return friendlyName;
  }

  /** @return degrees the faces look below the horizontal; never negative */
  public float getDegrees() {
    return degrees;
  }

  /** @return the next step, wrapping from the steepest back to none */
  public TrafficSignalBodyPitch getNext() {
    return values()[(ordinal() + 1) % values().length];
  }
}
