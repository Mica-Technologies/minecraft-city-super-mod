package com.micatechnologies.minecraft.csm.codeutils;

import java.util.Locale;
import javax.annotation.Nonnull;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;

/**
 * The shape a run block takes from its neighbours (#428): a counter, desk or bench set side by
 * side into a run, which joins along the run and turns L and T corners by itself, as vanilla's
 * stairs pick an inner or outer corner. {@link CsmRunCorners} works it out; a run class keeps it
 * as its one shape property ({@link CsmRunCorners#SHAPE}, actual state, never stored) in place of
 * left and right booleans.
 *
 * <p>The front is the side the block faces. Left and right are the block's own, as CSM's runs
 * have always counted them: seen from behind it looking out of its front ({@code rotateYCCW()}
 * and {@code rotateY()} of its facing), so a block facing north has its left to the west. A
 * customer standing in front of it sees them swapped.</p>
 *
 * <ul>
 *   <li>The straight shapes: {@link #SINGLE} (joined on neither side), {@link #END_LEFT} (the run
 *   stops on its left, so an end panel is drawn there), {@link #END_RIGHT}, {@link #STRAIGHT}
 *   (joined on both sides).</li>
 *   <li>An outer corner: another run stands behind the block, at right angles to it, and the
 *   block's front wraps round the outside of the L. {@link #OUTER_RIGHT} wraps round its right
 *   side, the run behind facing its right, and its own run goes on to its left;
 *   {@link #OUTER_LEFT} is the mirror.</li>
 *   <li>An inner corner: another run stands in front of the block, at right angles to it, and
 *   the two fronts meet inside the L. {@link #INNER_RIGHT} has the inside of the L at its front
 *   right, the run in front facing its right, and its own run going on to its right;
 *   {@link #INNER_LEFT} is the mirror.</li>
 *   <li>Each corner has an {@code _END} form for when its own run stops at the corner (a short L
 *   of a corner and one block on the other run), which draws an end panel on that side.</li>
 * </ul>
 *
 * @since 2026.12
 */
public enum CsmRunShape implements IStringSerializable {
  /** Joined on neither side: an end panel either side. */
  SINGLE,
  /** Joined on its right only: the run stops on its left. */
  END_LEFT,
  /** Joined on its left only: the run stops on its right. */
  END_RIGHT,
  /** Joined on both sides. */
  STRAIGHT,
  /** Outer corner wrapping round its left, its run going on to its right. */
  OUTER_LEFT,
  /** Outer corner wrapping round its left, its run stopping on its right. */
  OUTER_LEFT_END,
  /** Outer corner wrapping round its right, its run going on to its left. */
  OUTER_RIGHT,
  /** Outer corner wrapping round its right, its run stopping on its left. */
  OUTER_RIGHT_END,
  /** Inner corner with the inside of the L at its front left, its run going on to its left. */
  INNER_LEFT,
  /** Inner corner with the inside of the L at its front left, its run stopping on its left. */
  INNER_LEFT_END,
  /** Inner corner with the inside of the L at its front right, its run going on to its right. */
  INNER_RIGHT,
  /** Inner corner with the inside of the L at its front right, its run stopping on its right. */
  INNER_RIGHT_END;

  @Nonnull
  @Override
  public String getName() {
    return name().toLowerCase(Locale.ROOT);
  }

  /**
   * Whether this is one of the four straight shapes.
   *
   * @return whether it turns no corner
   *
   * @since 2026.12
   */
  public boolean isStraight() {
    return ordinal() <= STRAIGHT.ordinal();
  }

  /**
   * Whether this is an outer corner.
   *
   * @return whether the front wraps round the outside of an L
   *
   * @since 2026.12
   */
  public boolean isOuter() {
    return this == OUTER_LEFT || this == OUTER_LEFT_END || this == OUTER_RIGHT
        || this == OUTER_RIGHT_END;
  }

  /**
   * Whether this is an inner corner.
   *
   * @return whether the front meets another run's inside an L
   *
   * @since 2026.12
   */
  public boolean isInner() {
    return !isStraight() && !isOuter();
  }

  /**
   * Whether an end panel is drawn on the block's left: the run stops there.
   *
   * @return whether it ends on its left
   *
   * @since 2026.12
   */
  public boolean endsLeft() {
    return this == SINGLE || this == END_LEFT || this == OUTER_RIGHT_END
        || this == INNER_LEFT_END;
  }

  /**
   * Whether an end panel is drawn on the block's right: the run stops there.
   *
   * @return whether it ends on its right
   *
   * @since 2026.12
   */
  public boolean endsRight() {
    return this == SINGLE || this == END_RIGHT || this == OUTER_LEFT_END
        || this == INNER_RIGHT_END;
  }

  /**
   * Whether a block of this shape, facing {@code facing}, is joined to the run block on its
   * {@code side}: along its run, or to the other run of the corner it turns.
   *
   * @param facing the way the block faces
   * @param side   a horizontal side of the block, in the world
   *
   * @return whether it joins the block that way
   *
   * @since 2026.12
   */
  public boolean joins(EnumFacing facing, EnumFacing side) {
    EnumFacing left = facing.rotateYCCW();
    EnumFacing right = facing.rotateY();
    switch (this) {
      case SINGLE:
        return false;
      case END_LEFT:
        return side == right;
      case END_RIGHT:
        return side == left;
      case STRAIGHT:
        return side == left || side == right;
      case OUTER_LEFT:
        return side == facing.getOpposite() || side == right;
      case OUTER_LEFT_END:
      case OUTER_RIGHT_END:
        return side == facing.getOpposite();
      case OUTER_RIGHT:
        return side == facing.getOpposite() || side == left;
      case INNER_LEFT:
        return side == facing || side == left;
      case INNER_RIGHT:
        return side == facing || side == right;
      default:
        // INNER_LEFT_END, INNER_RIGHT_END
        return side == facing;
    }
  }

  /**
   * This shape seen in a mirror: left and right swapped.
   *
   * @return the mirrored shape
   *
   * @since 2026.12
   */
  public CsmRunShape mirrored() {
    switch (this) {
      case END_LEFT:
        return END_RIGHT;
      case END_RIGHT:
        return END_LEFT;
      case OUTER_LEFT:
        return OUTER_RIGHT;
      case OUTER_LEFT_END:
        return OUTER_RIGHT_END;
      case OUTER_RIGHT:
        return OUTER_LEFT;
      case OUTER_RIGHT_END:
        return OUTER_LEFT_END;
      case INNER_LEFT:
        return INNER_RIGHT;
      case INNER_LEFT_END:
        return INNER_RIGHT_END;
      case INNER_RIGHT:
        return INNER_LEFT;
      case INNER_RIGHT_END:
        return INNER_LEFT_END;
      default:
        return this;
    }
  }
}
