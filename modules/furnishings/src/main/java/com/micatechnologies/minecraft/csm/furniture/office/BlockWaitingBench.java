package com.micatechnologies.minecraft.csm.furniture.office;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockResidentialRun;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The waiting-room bench: a seat and a back each block on a steel beam, legs and arms where the
 * row stops ({@code gen_furniture_office.py}). Benches join left and right into one row and turn
 * L and T corners by themselves as stairs do (#428), as benches run round the walls of a waiting
 * room: its one {@link #SHAPE} property (actual state, never stored, worked out by
 * {@link CsmRunCorners}) says whether it is a straight piece, where its row stops, and which
 * corner it turns. A bench with another behind it facing across it is an outside corner, the
 * backs meeting behind it; one with another in front facing across it is an inside corner, the
 * seats meeting in the inside of the L. Two benches back to back, or side by side facing opposite
 * ways, stay two rows.
 *
 * <p>It joins any waiting bench, whatever its fabric ({@link CsmJoinFamilies#same}). Every block
 * is a seat, a corner too, facing the bench's own way. Only the facing is stored, as it was when
 * the bench was a plain {@link BlockResidentialRun} with left and right joins, so a world saved
 * then loads unchanged. A straight piece keeps the bench's box; a corner, whose seat and beam run
 * along two sides, covers the whole block across at the bench's height.</p>
 *
 * @since 2026.12
 */
public class BlockWaitingBench extends BlockResidentialRun {

  /** The bench's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /**
   * Constructs a bench with a seat in every block.
   *
   * @param registryName  its registry name, ending in its fabric
   * @param box           its box facing north, in sixteenths
   * @param upholstered   whether it is upholstered
   * @param seatTopPx     the top of the seat, in sixteenths
   * @param seatForwardPx how far forward of the middle the seat is, in sixteenths
   */
  public BlockWaitingBench(String registryName, int[] box, boolean upholstered, double seatTopPx,
      double seatForwardPx) {
    super(registryName, box, upholstered, seatTopPx, seatForwardPx);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING));
  }

  /**
   * A corner covers the whole block across at the bench's height; a straight piece keeps the
   * bench's box. The state is the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return new AxisAlignedBB(0, box.minY, 0, 1, box.maxY, 1);
    }
    return box;
  }
}
