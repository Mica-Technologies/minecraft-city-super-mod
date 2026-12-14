package com.micatechnologies.minecraft.csm.furniture.office;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenCabinet;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenCorner;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenFront;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenLine;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * An office desk, plain or with a drawer pedestal ({@code gen_furniture_office.py}). Desks join
 * left and right into one desktop, a T-leg only where the run stops, and turn L and T corners by
 * themselves as stairs do (#428): its one {@link #SHAPE} property (actual state, never stored,
 * worked out by {@link CsmRunCorners}) says whether it is a straight piece, where its run stops,
 * and which corner it turns. A desk with another behind it facing across it is an outside
 * corner, the desktop and the rail under its front wrapping round the outside of the L over a
 * corner leg; one with another in front facing across it is an inside corner, the L-desk
 * corner's blind corner. Two desks back to back, or side by side facing opposite ways, stay two
 * desks.
 *
 * <p>Any desk joins any other, plain or with a pedestal, whatever its laminate; a corner is the
 * plain desk's, the pedestal staying on the straight blocks. The hand-placed L-desk corner
 * ({@code office_desk_corner_*}, a {@link BlockKitchenCorner} of {@link KitchenLine#DESK}) still
 * turns a run of its own laminate: a desk beside one that takes its run counts that side as
 * joined, so draws no T-leg against it, and takes the corner's run in turn. Only the facing is
 * stored, as it was when desks were plain kitchen-line cabinets with left and right joins, so a
 * world saved then loads unchanged.</p>
 *
 * @since 2026.12
 */
public class BlockOfficeDesk extends BlockKitchenCabinet {

  /** The desk's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** Its box facing north, in sixteenths: the whole block to the desktop. */
  private static final int[] BOX = {0, 0, 0, 16, 12, 16};

  /**
   * Constructs a desk.
   *
   * @param registryName its registry name, ending in its laminate
   * @param slots        how many slots it holds, a multiple of nine, or zero
   * @param front        what it opens with
   */
  public BlockOfficeDesk(String registryName, int slots, KitchenFront front) {
    super(registryName, BOX, KitchenLine.DESK, slots, front);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, shape(world, pos, s.getValue(FACING)));
  }

  /**
   * The shape of the desk at {@code pos} facing {@code f}: its corner and joins among desks, and a
   * side joined to an L-desk corner block that takes its run.
   */
  private CsmRunShape shape(IBlockAccess world, BlockPos pos, EnumFacing f) {
    CsmRunShape shape = CsmRunCorners.shape(world, pos, this, FACING, BlockOfficeDesk::sameKind);
    return joinedTo(shape, joinsCornerBlock(world, pos, f.rotateYCCW(), f),
        joinsCornerBlock(world, pos, f.rotateY(), f));
  }

  /** Whether the run facing {@code f} goes on past {@code side} into an L-desk corner block. */
  private boolean joinsCornerBlock(IBlockAccess world, BlockPos pos, EnumFacing side,
      EnumFacing f) {
    return world.getBlockState(pos.offset(side)).getBlock() instanceof BlockKitchenCorner
        && joins(world, pos, side, f);
  }

  /**
   * {@code shape} with its run joined on the left, the right or both where it would have ended
   * there.
   *
   * @param shape the shape among desks
   * @param left  whether the run goes on to the left
   * @param right whether it goes on to the right
   *
   * @return the shape
   */
  static CsmRunShape joinedTo(CsmRunShape shape, boolean left, boolean right) {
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
   * Whether two blocks are one desk: any office desk, plain or with a pedestal, in any laminate.
   *
   * @param self  the desk asking
   * @param other its neighbour
   *
   * @return whether they join
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    return other instanceof BlockOfficeDesk;
  }

  /**
   * Takes a run (an L-desk corner block's) facing its own way on a side its shape is joined on:
   * a straight desk on either side, a corner only along its own run.
   */
  @Override
  public boolean acceptsRun(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side,
      EnumFacing runFacing) {
    if (!acceptsRun(state, side, runFacing)) {
      return false;
    }
    EnumFacing f = state.getValue(FACING);
    return shape(world, pos, f).joins(f, side);
  }
}
