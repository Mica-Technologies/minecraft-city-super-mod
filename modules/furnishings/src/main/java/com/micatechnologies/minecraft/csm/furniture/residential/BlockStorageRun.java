package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.codeutils.ICsmSound;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A long, low storage piece that runs along a wall and turns L and T corners by itself, as
 * stairs do (#428): the TV stand, the sideboard, the desk. Its one {@link #SHAPE} property
 * (actual state, never stored, worked out by {@link CsmRunCorners}) says whether it is a
 * straight piece, where its run stops, and which corner it turns. One with another behind it
 * facing across it is an outside corner, its top and front wrapping round the outside of the L;
 * one with another in front of it facing across it is an inside corner, the two fronts meeting
 * inside the L. Two back to back, or side by side facing opposite ways, stay two runs.
 *
 * <p>It joins its own kind in any finish ({@link CsmJoinFamilies#same}): TV stands with TV
 * stands, never with a sideboard. A corner is a closed carcass under the top, plain panels on
 * its fronts, the doors and drawers staying on the straight blocks; it still holds its slots.
 * Only the facing is stored, as it was when these pieces were plain
 * {@link BlockResidentialStorage} runs joining only left and right, so a world saved then loads
 * unchanged. A straight piece keeps the piece's box; a corner's is
 * {@link BlockKitchenRun#cornerBox}.</p>
 *
 * <p>The other storage pieces (nightstands, dressers, chests, the mirror cabinet, baskets) stand
 * on their own and stay {@link BlockResidentialStorage}.</p>
 *
 * @since 2026.12
 */
public class BlockStorageRun extends BlockResidentialStorage {

  /** The piece's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /**
   * Constructs a cornering storage piece that opens silently.
   *
   * @param registryName its registry name, ending in its finish
   * @param box          its box facing north, in sixteenths
   * @param slots        how many slots a block holds, a multiple of nine
   */
  public BlockStorageRun(String registryName, int[] box, int slots) {
    super(registryName, box, slots);
  }

  /**
   * Constructs a cornering storage piece with the sounds of its doors or drawers.
   *
   * @param registryName its registry name, ending in its finish
   * @param box          its box facing north, in sixteenths
   * @param slots        how many slots a block holds, a multiple of nine
   * @param openSound    the sound of opening it, or null
   * @param closeSound   the sound of closing it, or null
   */
  public BlockStorageRun(String registryName, int[] box, int slots,
      @Nullable ICsmSound openSound, @Nullable ICsmSound closeSound) {
    super(registryName, box, slots, openSound, closeSound);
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
   * A straight piece keeps its box; a corner's is {@link BlockKitchenRun#cornerBox}. The state is
   * the actual one, turned to the block's facing by the caller.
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
