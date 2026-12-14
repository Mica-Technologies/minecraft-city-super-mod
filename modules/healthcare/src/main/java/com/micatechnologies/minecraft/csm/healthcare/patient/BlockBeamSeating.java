package com.micatechnologies.minecraft.csm.healthcare.patient;

import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.healthcare.BlockHealthcareRun;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareMaterial;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Waiting room beam seating ({@code waiting_beam_chair_<colour>}): a seat and back on a steel beam
 * each block, joining into one row in any colour, and turning L and T corners by themselves as
 * stairs do (#428). Where two rows meet at right angles the corner block is a corner table on the
 * meeting of the two beams, as real beam seating turns a corner, with a leg under it where a beam
 * stops at it. Rows facing opposite ways (back to back, or side by side) are never joined.
 *
 * <p><b>Metadata</b>: bits 0-1 the facing (S 0, W 1, N 2, E 3), the way the seats face. Its one
 * {@link #SHAPE} property (actual state, never stored) comes from {@link CsmRunCorners}, joining
 * any beam seating (group {@code waiting_beam_chair}). Only the facing is stored, as it was when
 * the ends were the run's {@code east} and {@code west} booleans, so a world saved then loads
 * unchanged. A straight piece is sat on; a corner table is not, and fills its block.</p>
 *
 * @since 2026.12
 */
public class BlockBeamSeating extends BlockHealthcareRun {

  /** The seat's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private static final IProperty<?>[] ACTUAL = {SHAPE};

  /** The group every colour joins. */
  public static final String GROUP = "waiting_beam_chair";

  /** The seat's top above the floor, and how far forward of the middle it is, in px. */
  private static final double SEAT_TOP = 7.6;
  private static final double SEAT_FORWARD = 0;

  /**
   * Constructs a colour of beam seating.
   *
   * @param registryName its registry name
   */
  public BlockBeamSeating(String registryName) {
    super(registryName, new int[]{0, 0, 3, 16, 15, 16}, HealthcareMaterial.METAL, true, GROUP);
    withSeat(SEAT_TOP, SEAT_FORWARD);
  }

  @Override
  protected IProperty<?>[] actualProperties() {
    return ACTUAL;
  }

  @Override
  protected IBlockState defaultExtras(IBlockState state) {
    return state.withProperty(SHAPE, CsmRunShape.SINGLE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockHealthcareRun::sameGroup));
  }

  /**
   * A corner table fills the block; a seat keeps its box. The state is the actual one, turned to
   * the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return FULL_BLOCK_AABB;
    }
    return super.getBlockBoundingBox(state, source, pos);
  }

  /** A seat is sat on; a corner table is not. */
  @Override
  @SuppressWarnings("deprecation")
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (!getActualState(state, world, pos).getValue(SHAPE).isStraight()) {
      return false;
    }
    return super.onBlockActivated(world, pos, state, player, hand, side, hitX, hitY, hitZ);
  }
}
