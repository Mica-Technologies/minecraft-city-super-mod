package com.micatechnologies.minecraft.csm.venues;

import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * What the Sports & Venues runs that turn corners by themselves (#428) share: benches, tables,
 * counters and rails that join side by side and turn L and T corners as stairs do, through
 * Core's {@link CsmRunCorners}. A venue run joins only its own block: its registry names carry
 * no colour or finish, so the family rule ({@code CsmJoinFamilies}) would join a dugout bench
 * to the dugout rail.
 *
 * @since 2026.12
 */
public final class VenueRunCorners {

  private VenueRunCorners() {
  }

  /**
   * The shape of the run block at {@code pos} among blocks of its own kind.
   *
   * @param world  the world
   * @param pos    the block
   * @param self   its block
   * @param facing its facing property
   *
   * @return its shape
   *
   * @since 2026.12
   */
  public static CsmRunShape shape(IBlockAccess world, BlockPos pos, Block self,
      IProperty<EnumFacing> facing) {
    return CsmRunCorners.shape(world, pos, self, facing, (a, b) -> a == b);
  }

  /**
   * {@code shape} with its run joined on the left, the right or both where it would have ended
   * there: a side that runs into a hand-placed corner block (the settee's curve, the concession
   * counter's corner), which is no run of its kind.
   *
   * @param shape the shape among its own kind
   * @param left  whether the run goes on to the left
   * @param right whether it goes on to the right
   *
   * @return the shape
   *
   * @since 2026.12
   */
  public static CsmRunShape joinedTo(CsmRunShape shape, boolean left, boolean right) {
    CsmRunShape s = shape;
    if (left && s.endsLeft()) {
      switch (s) {
        case SINGLE:
          s = CsmRunShape.END_RIGHT;
          break;
        case END_LEFT:
          s = CsmRunShape.STRAIGHT;
          break;
        case OUTER_RIGHT_END:
          s = CsmRunShape.OUTER_RIGHT;
          break;
        default:
          s = CsmRunShape.INNER_LEFT;
          break;
      }
    }
    if (right && s.endsRight()) {
      switch (s) {
        case SINGLE:
          s = CsmRunShape.END_LEFT;
          break;
        case END_RIGHT:
          s = CsmRunShape.STRAIGHT;
          break;
        case OUTER_LEFT_END:
          s = CsmRunShape.OUTER_LEFT;
          break;
        default:
          s = CsmRunShape.INNER_RIGHT;
          break;
      }
    }
    return s;
  }

  /**
   * A run's box at a corner: the whole block across, at the run's own height. A straight piece
   * keeps {@code box}.
   *
   * @param box   the run's box facing north
   * @param shape its shape
   *
   * @return the box
   *
   * @since 2026.12
   */
  public static AxisAlignedBB box(AxisAlignedBB box, CsmRunShape shape) {
    return shape.isStraight() ? box : new AxisAlignedBB(0, box.minY, 0, 1, box.maxY, 1);
  }
}
