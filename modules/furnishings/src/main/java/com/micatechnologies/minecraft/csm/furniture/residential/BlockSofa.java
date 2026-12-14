package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A sofa: one seat a block, placed side by side into a run with its arms only at the run's two
 * ends, which turns L and T corners by itself as stairs do (#428). Its one {@link #SHAPE}
 * property (actual state, never stored, worked out by {@link CsmRunCorners}) says whether it is a
 * straight piece, where its run stops, and which corner it turns. A sofa with another in front of
 * it facing across it is an inside corner, the corner seat of an L-shaped sofa, its backs behind
 * it and on the side the other run comes from; one with another behind it facing across it is an
 * outside corner, the two runs' backs meeting behind it and its seat open round the outside. Two
 * sofas back to back, or side by side facing opposite ways, stay two sofas. Every block is a seat,
 * a corner too: right-click to sit, one sitter a block; sneak to get up.
 *
 * <p>It joins any sofa of its kind whatever its fabric ({@link CsmJoinFamilies#same}): a sofa
 * any other sofa, an outdoor sofa any other outdoor sofa, never one with the other. A
 * hand-placed {@link BlockSofaCorner} of its kind (kept for the worlds that hold it) carries a run
 * on where its open side meets the sofa, so the sofa draws no arm against it, and the corner
 * closes that side in turn. Only the facing is stored, as it was when sofas joined only left and
 * right, so a world saved then loads unchanged. A straight piece keeps the sofa's box; a corner's
 * is {@link BlockKitchenRun#cornerBox}.</p>
 *
 * @since 2026.9
 */
public class BlockSofa extends BlockResidentialRun {

  /** The sofa's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** The top of the seat cushion, in sixteenths. */
  private static final double SEAT_TOP = 7.25;
  /** The middle of the seat cushion, forward of the block's middle, in sixteenths. */
  private static final double SEAT_FORWARD = 1.0;

  /**
   * Constructs a sofa.
   *
   * @param registryName its registry name, ending in its fabric
   * @param box          its box facing north, in sixteenths
   */
  public BlockSofa(String registryName, int[] box) {
    super(registryName, box, true, SEAT_TOP, SEAT_FORWARD);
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
   * The shape of the sofa at {@code pos} facing {@code f}: its corner and joins among the sofas
   * of its kind, a sofa corner block of its kind whose open side meets it counted as its run
   * going on ({@link ResidentialRunCorners}).
   *
   * @param world the world
   * @param pos   this sofa
   * @param f     the way it faces
   *
   * @return its shape
   *
   * @since 2026.12
   */
  public CsmRunShape shape(IBlockAccess world, BlockPos pos, EnumFacing f) {
    return ResidentialRunCorners.shape(CsmRunCorners.runs(world, this, FACING,
        CsmJoinFamilies::same), (at, side, g) -> cornerCarriesOn(world, at, side, g), pos, f);
  }

  /**
   * Whether a sofa corner of this sofa's kind is at {@code at}, past {@code side} of a sofa facing
   * {@code facing}, with its open side toward it: a corner facing {@code g} is open on its left
   * ({@code g.rotateYCCW()}) to a sofa facing {@code g}, which finds the corner on its right; and
   * open at its front ({@code g}) to a sofa facing {@code g.rotateYCCW()}, which finds the corner
   * on its left. The corner's stored facing is all that is read.
   */
  private boolean cornerCarriesOn(IBlockAccess world, BlockPos at, EnumFacing side,
      EnumFacing facing) {
    IBlockState other = world.getBlockState(at);
    if (!isCornerOfKind(other.getBlock())) {
      return false;
    }
    EnumFacing g = other.getValue(FACING);
    if (side == facing.rotateY()) {
      return g == facing;
    }
    return side == facing.rotateYCCW() && g.rotateYCCW() == facing;
  }

  /**
   * Whether {@code block} is a sofa corner of this sofa's kind, in any fabric: its family is this
   * sofa's with {@code _corner} added ({@code sofa_corner_red} for {@code sofa_navy}).
   *
   * @param block a block
   *
   * @return whether it is
   *
   * @since 2026.12
   */
  public boolean isCornerOfKind(@Nullable Block block) {
    if (!(block instanceof BlockSofaCorner)) {
      return false;
    }
    String family = CsmJoinFamilies.family(getRegistryName());
    return family != null
        && (family + "_corner").equals(CsmJoinFamilies.family(block.getRegistryName()));
  }

  /**
   * A straight piece keeps the sofa's box; a corner's is {@link BlockKitchenRun#cornerBox}. The
   * state is the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return BlockKitchenRun.cornerBox(box, state.getValue(SHAPE));
    }
    return box;
  }
}
