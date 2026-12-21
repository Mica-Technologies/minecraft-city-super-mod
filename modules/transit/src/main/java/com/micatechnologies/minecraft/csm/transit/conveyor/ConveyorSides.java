package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.util.IStringSerializable;

/**
 * A conveyor cell's actual-state sides, which its model reads: for a one-wide belt the sides a
 * belt feeds it from (the side rail is left off there, turning it into a corner or a junction);
 * for a lane of a wide belt the sides another lane joins it on (no rail there); for the wide
 * belt's outside corner the side it is fed from. Left and right are as seen looking the way the
 * cell faces.
 *
 * @since 2026.12
 */
public enum ConveyorSides implements IStringSerializable {
  NONE, LEFT, RIGHT, BOTH;

  public static ConveyorSides of(boolean left, boolean right) {
    return left ? (right ? BOTH : LEFT) : (right ? RIGHT : NONE);
  }

  public boolean left() {
    return this == LEFT || this == BOTH;
  }

  public boolean right() {
    return this == RIGHT || this == BOTH;
  }

  @Override
  public String getName() {
    return name().toLowerCase(java.util.Locale.ROOT);
  }
}
