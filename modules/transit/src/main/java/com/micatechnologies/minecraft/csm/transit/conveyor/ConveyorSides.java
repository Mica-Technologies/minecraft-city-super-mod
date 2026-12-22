package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;

/**
 * A conveyor cell's actual-state sides, which its model reads: for a one-wide belt the sides a
 * belt feeds it from (the side rail is left off there, turning it into a corner or a junction);
 * for a lane of a wide belt the sides another lane joins it on (no rail there); for the wide
 * belt's outside corner the side it is fed from. Left and right are as seen looking the way the
 * cell faces.
 *
 * <p>{@link #CORNER_LEFT} and {@link #CORNER_RIGHT} are a turn: a cell of a type that
 * {@linkplain ConveyorType#turnsCorners() turns corners}, fed from that one side with nothing
 * feeding it from behind, so its model can close the back and draw the bend. They count as fed
 * on that side ({@link #left()}, {@link #right()}) like {@link #LEFT} and {@link #RIGHT}.</p>
 *
 * <p>For a shaft (the lifts and the drop chute) the sides are the cell's place in its shaft
 * instead ({@link #shaft}): {@link #LEFT} the bottom cell, {@link #RIGHT} the top cell,
 * {@link #BOTH} a shaft one cell tall and {@link #NONE} a cell in the middle.</p>
 *
 * @since 2026.12
 */
public enum ConveyorSides implements IStringSerializable {
  NONE, LEFT, RIGHT, BOTH, CORNER_LEFT, CORNER_RIGHT;

  public static ConveyorSides of(boolean left, boolean right) {
    return left ? (right ? BOTH : LEFT) : (right ? RIGHT : NONE);
  }

  /**
   * The sides of a cell that may turn a corner: a turn when one side alone feeds it and nothing
   * feeds it from behind, else as {@link #of}.
   */
  public static ConveyorSides of(boolean left, boolean right, boolean behind) {
    if (!behind && left != right) {
      return left ? CORNER_LEFT : CORNER_RIGHT;
    }
    return of(left, right);
  }

  /**
   * A shaft cell's place in its shaft, from whether the cells below and above are the same piece
   * facing the same way: the bottom ({@link #LEFT}), the top ({@link #RIGHT}), both ({@link #BOTH})
   * or the middle ({@link #NONE}).
   */
  public static ConveyorSides shaft(boolean sameBelow, boolean sameAbove) {
    return of(!sameBelow, !sameAbove);
  }

  /**
   * Whether a wide piece ({@code type}, facing {@code facing}) and the one beside it toward
   * {@code side} are one belt there, with no rail between: a lane beside a lane facing the same
   * way, or a lane beside an inside corner that faces straight away from it (the lane feeding
   * the outside corner of a turn, whose inside corner the belt turns away round).
   */
  public static boolean joinsLane(ConveyorType type, EnumFacing facing, ConveyorType other,
      EnumFacing otherFacing, EnumFacing side) {
    if (!other.isWide()) {
      return false;
    }
    if (otherFacing == facing) {
      return true;
    }
    return type != ConveyorType.WIDE_INSIDE_CORNER && other == ConveyorType.WIDE_INSIDE_CORNER
        && otherFacing == side;
  }

  public boolean left() {
    return this == LEFT || this == BOTH || this == CORNER_LEFT;
  }

  public boolean right() {
    return this == RIGHT || this == BOTH || this == CORNER_RIGHT;
  }

  /** Whether it is a turn: fed from one side, not from behind. */
  public boolean corner() {
    return this == CORNER_LEFT || this == CORNER_RIGHT;
  }

  @Override
  public String getName() {
    return name().toLowerCase(java.util.Locale.ROOT);
  }
}
