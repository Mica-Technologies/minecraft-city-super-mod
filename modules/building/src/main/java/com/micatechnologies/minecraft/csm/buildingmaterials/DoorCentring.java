package com.micatechnologies.minecraft.csm.buildingmaterials;

/**
 * Whether a door hangs on its cell's centre plane, in line with the glass panes either side of
 * it, and how far that moves it (#395). The pure part: the neighbour rule and the offset, with no
 * world in them; {@link BlockBuildingDoor#centred} looks at the world and asks this.
 *
 * <p>A door hangs as a vanilla door does, its leaf along one face of its cell: the outside face
 * for a door that swings in, the inside face for one that swings out. In a solid wall that is
 * right -- the leaf is flush with the wall's face. In a wall of glass panes, which stand on the
 * centre plane of their cells, the leaf stood 7 px off the glass on one side. So a door with a
 * thin centred wall on both sides draws everything -- shut and open models, boxes, the swing, the
 * closer and the push bar -- moved along its depth until the shut leaf's centre plane is the
 * cell's, {@link #SHIFT_PX} pixels. Nothing is stored: it is read from the neighbours every time,
 * so doors already standing in such walls put themselves right.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
final class DoorCentring {

  /**
   * The leaf's thickness, in pixels. SHARED with {@code gen_doors.py} and
   * {@link BlockBuildingDoor}'s boxes.
   */
  static final double LEAF_PX = 1.75;

  /**
   * How far a centred door moves, in pixels: from the leaf's centre plane, half a leaf in from the
   * cell's face, to the cell's centre plane at 8.
   */
  static final double SHIFT_PX = 8 - LEAF_PX / 2;

  /** What stands beside a door, at one height, on one side along its wall. */
  enum Beside {
    /** A thin wall on its cell's centre plane: a glass pane, iron bars, a sidelite, a partition. */
    PANE,
    /** Another door of the kind that centres, facing the same way: a pair, or two doors in a run. */
    DOOR,
    /** Anything else: a solid wall, air, a door of another kind. */
    OTHER
  }

  private DoorCentring() {
  }

  /**
   * Whether one side of a door meets a thin centred wall: a pane beside either half, or a door
   * beside the lower half with a pane beside either of its halves on its far side (the other leaf
   * of a pair between panes).
   *
   * @param lower    what is beside the door's lower half
   * @param upper    what is beside its upper half
   * @param farLower beside the neighbouring door's lower half, on its far side (OTHER if
   *                 {@code lower} is not a door)
   * @param farUpper beside the neighbouring door's upper half, on its far side
   *
   * @return whether that side is a pane wall
   */
  static boolean sideMeetsPane(Beside lower, Beside upper, Beside farLower, Beside farUpper) {
    if (lower == Beside.PANE || upper == Beside.PANE) {
      return true;
    }
    return lower == Beside.DOOR && (farLower == Beside.PANE || farUpper == Beside.PANE);
  }

  /**
   * Whether a door is centred: both sides meet panes. A door at the end of a run of panes, a solid
   * wall on its other side, stays where it hangs, flush with that wall.
   *
   * @param left  whether its left side meets panes ({@link #sideMeetsPane})
   * @param right whether its right side does
   *
   * @return whether to centre it
   */
  static boolean centred(boolean left, boolean right) {
    return left && right;
  }

  /**
   * How far a centred door is moved along its depth, in pixels of model space (the inside to the
   * north, z growing outward): a door that swings in hangs on the outside face and moves in
   * (negative), one that swings out hangs on the inside face and moves out (positive).
   *
   * @param outward whether the door swings out ({@link BlockBuildingDoor#outward})
   *
   * @return the move along z, in pixels
   */
  static double shiftZ(boolean outward) {
    return outward ? SHIFT_PX : -SHIFT_PX;
  }

  /**
   * Where the shut leaf's centre plane is, in pixels of model space.
   *
   * @param outward  whether the door swings out
   * @param centred  whether it is centred
   *
   * @return the leaf's centre z
   */
  static double leafCentreZ(boolean outward, boolean centred) {
    double hung = outward ? LEAF_PX / 2 : 16 - LEAF_PX / 2;
    return hung + (centred ? shiftZ(outward) : 0);
  }
}
