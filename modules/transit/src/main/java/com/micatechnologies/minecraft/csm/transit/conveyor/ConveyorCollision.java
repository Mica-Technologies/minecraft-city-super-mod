package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.EnumFacing;

/**
 * The collision boxes of the conveyor pieces, in the cell's own block (0 to 1), apart from the
 * block so the tests can check them against the surface items ride on.
 *
 * <p><b>No box may reach into an item the belt is carrying.</b> Vanilla starts every dropped
 * item's tick by asking whether its box is inside any block's collision box, and if it is,
 * pushes it out with no clipping at all ({@code EntityItem.onUpdate}, {@code pushOutOfBlocks}):
 * the item falls straight through the belt, never touches the cell again (so the belt cannot
 * catch it) and settles on whatever is under the conveyor. A box is a sixteenth too tall
 * somewhere an item's box reaches, and the item is lost. So the steps under a slope stay a
 * {@link #STEP_CLEARANCE} below it: a box is as wide as the item, and the slope under its front
 * edge (going up) or back edge (going down) is higher than under its middle, where it rides.</p>
 *
 * @since 2026.12
 */
public final class ConveyorCollision {

  /** A flat belt: solid to its surface. */
  static final AxisAlignedBB FLAT = new AxisAlignedBB(0, 0, 0, 1, ConveyorCell.BELT, 1);
  /** An overhead belt: just the belt, hung at the same height. */
  static final AxisAlignedBB OVERHEAD = new AxisAlignedBB(0, 0.3125, 0, 1, ConveyorCell.BELT, 1);

  /**
   * How far the steps under a slope stay below it, at their highest. An item's box reaches
   * half its width ahead of and behind where it rides, and the slope climbs half a block a
   * block, so a box up to half a block wide (a bag is 0.45) clears them.
   */
  public static final double STEP_CLEARANCE = 0.125;

  /** How many steps a slope is built of. */
  static final int STEPS = 4;

  /**
   * The underside of the screening machine's scanner, over the whole cell, and its top. It stands
   * on legs with a curtain on every side, so nothing at belt level is solid: what it rejects
   * leaves through a side. High enough for a box still tipped up by a slope behind it.
   */
  static final double SCANNER_FROM = 24 / 16.0;
  static final double SCANNER_TO = 2.0;

  /**
   * How far a box may reach up past an item's underside and still only be what it lies on. An
   * item crossing between a slope's two pieces rides a hair under the upper one's cell
   * ({@link ConveyorCell#TOP}), which is that hair inside a full block under the slope.
   */
  static final double TOUCH = 2.0E-4;

  /** How far in from the edge it came over an item put on a belt is set down: a bag clears it. */
  static final double LANDING = 0.25;

  /** Half the widest item's width, a bag's ({@link EntityBaggage}). */
  static final double WIDEST_HALF = 0.225;

  private ConveyorCollision() {
  }

  /** Whether an item's box is inside a collision box, rather than lying on it. */
  static boolean isInside(AxisAlignedBB box, AxisAlignedBB item) {
    return box.intersects(item) && box.maxY - item.minY > TOUCH;
  }

  /** How high an item is set down on a piece, so nothing of it is in the steps of a slope. */
  static double landingHeight(ConveyorType type, double along) {
    if (!type.ramp) {
      return ConveyorCell.BELT;
    }
    double back = Math.max(0, along - WIDEST_HALF);
    double front = Math.min(1, along + WIDEST_HALF);
    return type.rampBase() + type.rampRise() * (type.rampRise() > 0 ? front : back) + 0.01;
  }

  /**
   * A piece's collision boxes, facing {@code facing}, in the cell's own block.
   *
   * @param type   the piece
   * @param facing the way it faces (items on it travel this way)
   *
   * @return the boxes, none for a piece with nothing solid
   */
  public static List<AxisAlignedBB> boxes(ConveyorType type, EnumFacing facing) {
    if (type == ConveyorType.BELT_OVERHEAD) {
      return Collections.singletonList(OVERHEAD);
    }
    List<AxisAlignedBB> out = new ArrayList<>(4);
    if (type.ramp) {
      // steps under the slope, each a STEP_CLEARANCE below the slope at its lower end (a
      // player still walks up them: each is an eighth higher than the last)
      for (int i = 0; i < STEPS; i++) {
        double a0 = i / (double) STEPS;
        double a1 = (i + 1) / (double) STEPS;
        double h = Math.min(type.rampBase() + type.rampRise() * a0,
            type.rampBase() + type.rampRise() * a1) - STEP_CLEARANCE;
        if (h > 0.01) {
          out.add(rotate(new AxisAlignedBB(0, 0, 1 - a1, 1, h, 1 - a0), facing));
        }
      }
      return out;
    }
    if (type.isLift()) {
      // the belt's panel, down the left side; the way through is open
      out.add(rotate(new AxisAlignedBB(0, 0, 0, 0.1875, 1, 1), facing));
      return out;
    }
    out.add(FLAT);
    if (type == ConveyorType.SCREENING) {
      out.add(new AxisAlignedBB(0, SCANNER_FROM, 0, 1, SCANNER_TO, 1));
    }
    return out;
  }

  /** A box drawn facing north, turned to {@code facing}. */
  static AxisAlignedBB rotate(AxisAlignedBB b, EnumFacing facing) {
    switch (facing) {
      case EAST:
        return new AxisAlignedBB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
      case SOUTH:
        return new AxisAlignedBB(1 - b.maxX, b.minY, 1 - b.maxZ, 1 - b.minX, b.maxY, 1 - b.minZ);
      case WEST:
        return new AxisAlignedBB(b.minZ, b.minY, 1 - b.maxX, b.maxZ, b.maxY, 1 - b.minX);
      default:
        return b;
    }
  }
}
