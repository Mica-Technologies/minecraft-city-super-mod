package com.micatechnologies.minecraft.csm.trafficsigns;

import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import com.micatechnologies.minecraft.csm.codeutils.SignShift;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The double-sided ONE WAY sign: two blades back to back on either side of the post, running
 * along the facing axis rather than across it, so the arrows point along the street the sign
 * stands beside and read from both sidewalks.
 *
 * <p>Every other sign's plate lies across its facing, at the front of the block, and the box
 * {@link AbstractBlockSign} gives it is a thin slab there. On this sign that slab stood a quarter
 * turn off the blades, a sliver across the post while the blades ran 26 units through it (#393).
 * The box here is the blades' and the post's, read off {@code double_one_way_sign_a} (and its
 * setback twin): the blades at x 6..10 either side of the post, running z -11..15 as authored and
 * z 1.5..27.5 set back.</p>
 *
 * <p>Back-to-back has no model of its own for this sign (its blockstate maps it to the authored
 * model, see "What is exempt" in TRAFFIC_SIGNS.md), so a back-to-back state takes the authored
 * box too.</p>
 */
public class BlockDoubleOneWaySign extends BlockTrafficSign {

  /** The blades' and the post's x span, in blocks: blades at 6..6.5 and 9.5..10. */
  private static final double MIN_X = 6.0 / 16.0;
  private static final double MAX_X = 10.0 / 16.0;

  /** The blades' z span as authored, in blocks; they reach 11 units out in front of the block. */
  static final double MIN_Z = -11.0 / 16.0;
  static final double MAX_Z = 15.0 / 16.0;

  /** The setback model moves the blades 12.5 units back: z 1.5..27.5. */
  static final double SETBACK_Z = 12.5 / 16.0;

  public BlockDoubleOneWaySign(String registryName) {
    super(registryName);
  }

  /**
   * The box, before rotation by facing, for a shift: the blades and the post they clamp.
   *
   * @param shift the sign's shift
   * @param minY  the bottom of the box: 0, or -0.5 into a slab below
   *
   * @return the box in the sign's north-facing frame
   */
  static AxisAlignedBB box(SignShift shift, double minY) {
    double dz = shift == SignShift.SETBACK ? SETBACK_Z : 0.0;
    return new AxisAlignedBB(MIN_X, minY, MIN_Z + dz, MAX_X, 1.0, MAX_Z + dz);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box(state.getValue(SHIFT), reachesIntoSlab(state, source, pos) ? -0.5 : 0.0);
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nullable
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn,
      BlockPos pos) {
    IBlockState actualState = state.getActualState(worldIn, pos);
    return RotationUtils.rotateBoundingBoxByFacing(
        getBlockBoundingBox(actualState, worldIn, pos), actualState.getValue(FACING));
  }
}
