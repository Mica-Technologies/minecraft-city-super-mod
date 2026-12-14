package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.transit.platform.BlockPlatformFixture;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A piece of an airport counter that joins into a run with the pieces of its family beside it,
 * facing the same way: the check-in desks and the bag drop scales between them are one family
 * ({@code "checkin"}), the gate desks another ({@code "gate"}). The run turns L and T corners by
 * itself, as stairs do (#428): its one {@link #SHAPE} property (actual state, never stored; Core's
 * {@link CsmRunCorners}) says whether a desk is a straight piece, where its run stops, and which
 * corner it turns, the customer face wrapping round the outside of an L or meeting the other
 * run's inside one. The blockstate draws a desk's end panel only where the run stops, so a row of
 * desks and scales reads as one counter. Two counters back to back, or side by side facing
 * opposite ways, stay two counters.
 *
 * <p>Only the facing is stored, as it was when the run was left and right booleans, so a world
 * saved then loads unchanged. A straight piece keeps its box; a corner, whose counter runs along
 * two sides, fills the block.</p>
 *
 * @since 2026.9
 */
public class BlockAirportCounter extends BlockPlatformFixture {

  /** The desk's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private final String family;

  /**
   * Constructs a counter piece.
   *
   * @param registryName its registry name
   * @param family       the pieces it joins with
   * @param box          its box facing north, in sixteenths
   */
  public BlockAirportCounter(String registryName, String family, double[] box) {
    super(registryName, box);
    this.family = family;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return state.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockAirportCounter::sameFamily));
  }

  /**
   * Whether two blocks are pieces of one counter: airport counter pieces of the same family.
   *
   * @param self  the piece asking
   * @param other its neighbour
   *
   * @return whether they join
   *
   * @since 2026.12
   */
  public static boolean sameFamily(Block self, @Nullable Block other) {
    return self instanceof BlockAirportCounter && other instanceof BlockAirportCounter
        && ((BlockAirportCounter) self).family.equals(((BlockAirportCounter) other).family);
  }

  /**
   * A corner fills the block; a straight piece keeps the desk's box. The state is the actual one,
   * turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return FULL_BLOCK_AABB;
    }
    return super.getBlockBoundingBox(state, source, pos);
  }
}
