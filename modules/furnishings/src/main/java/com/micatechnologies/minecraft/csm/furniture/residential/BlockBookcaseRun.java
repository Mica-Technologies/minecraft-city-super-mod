package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A bookcase that turns L and T corners by itself, as stairs do (#428): the living room's
 * bookcase and the office shelving. Its {@link #SHAPE} property (actual state, never stored,
 * worked out by {@link CsmRunCorners}) takes the place of {@link #LEFT} and {@link #RIGHT}: it
 * says whether it is a straight piece, where its run stops, and which corner it turns. One with
 * another in front of it facing across it is an inside corner, the shelves and backs meeting in
 * the corner of a room; one with another behind it facing across it is an outside corner, the
 * two runs' backs meeting behind it and the shelves wrapping round its outside. Two back to back,
 * or side by side facing opposite ways, stay two runs. It joins its own kind in any finish
 * ({@link CsmJoinFamilies#same}): a bookcase any bookcase, office shelving any office shelving.
 *
 * <p>It stacks as every {@link BlockBookcase} does ({@link #UP}, {@link #DOWN}); each layer works
 * out its corner from its own layer, so a stack of Ls turns as one, with a plinth, a stacked
 * shelf and a top drawn for each corner. Only the facing is stored, as it was when the bookcase
 * joined only left and right, so a world saved then loads unchanged. A straight piece keeps the
 * bookcase's box; a corner's is {@link BlockKitchenRun#cornerBox}. The market's gondolas, which
 * are bookcases too, keep their left and right joins.</p>
 *
 * @since 2026.12
 */
public class BlockBookcaseRun extends BlockBookcase {

  /** The bookcase's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /**
   * Constructs a bookcase that turns corners.
   *
   * @param registryName its registry name, ending in its finish
   * @param box          its box facing north, in sixteenths
   */
  public BlockBookcaseRun(String registryName, int[] box) {
    super(registryName, box);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE, UP, DOWN);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING));
  }

  /**
   * A straight piece keeps the bookcase's box; a corner's is {@link BlockKitchenRun#cornerBox}.
   * The state is the actual one, turned to the block's facing by the caller.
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
