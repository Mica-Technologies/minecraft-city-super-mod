package com.micatechnologies.minecraft.csm.furniture.market;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenCabinet;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenFront;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenLine;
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
 * A store's counter drawn from the reception desk's parts ({@code gen_furniture_market.py}): the
 * customer service desk and the pharmacy's drop-off and pick-up counters. It joins into one
 * counter along a run and turns L and T corners by itself, as stairs do (#428): its one
 * {@link #SHAPE} property (actual state, never stored) says whether it is a straight piece, where
 * its run stops, and which corner it turns, wrapping round the outside of an L or meeting the
 * other run inside one ({@link CsmRunCorners}). Two counters back to back, or side by side
 * facing opposite ways, stay two counters.
 *
 * <p>It joins its kind in any colour or finish ({@link CsmJoinFamilies#same}: a blue service
 * desk and a red one are one desk), and a counter given a group joins every counter of that
 * group too: the pharmacy's drop-off and pick-up counters are one counter. Only the facing is
 * stored, as it was when these counters were plain kitchen-line cabinets with left and right
 * joins, so a world saved then loads unchanged and works its shapes out from its neighbours.</p>
 *
 * <p>It holds nine slots in its drawers. A straight piece keeps the counter's box, a block deep
 * less a sixteenth at the back; a corner, whose counter runs along two sides, fills the
 * block.</p>
 *
 * @since 2026.12
 */
public class BlockStoreCounter extends BlockKitchenCabinet {

  /** The counter's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** Its box facing north, in sixteenths. */
  private static final int[] BOX = {0, 0, 0, 16, 16, 15};

  /** The group it also joins, or null for its own kind only. */
  @Nullable
  private final String group;

  /**
   * Constructs a counter that joins its own kind in any colour.
   *
   * @param registryName its registry name, ending in its colour or finish
   */
  public BlockStoreCounter(String registryName) {
    this(registryName, null);
  }

  /**
   * Constructs a counter that joins its own kind, and every counter of {@code group}.
   *
   * @param registryName its registry name, ending in its colour or finish
   * @param group        the group it joins whatever its kind, or null for none
   */
  public BlockStoreCounter(String registryName, @Nullable String group) {
    super(registryName, BOX, KitchenLine.RECEPTION, 9, KitchenFront.DRAWERS);
    this.group = group;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockStoreCounter::sameKind));
  }

  /**
   * Whether two blocks are one counter: the same kind in any colour or finish, or counters of
   * one group.
   *
   * @param self  the counter asking
   * @param other its neighbour
   *
   * @return whether they join
   *
   * @since 2026.12
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    if (CsmJoinFamilies.same(self, other)) {
      return true;
    }
    if (!(self instanceof BlockStoreCounter) || !(other instanceof BlockStoreCounter)) {
      return false;
    }
    String g = ((BlockStoreCounter) self).group;
    return g != null && g.equals(((BlockStoreCounter) other).group);
  }

  /**
   * A corner fills the block; a straight piece keeps the counter's box. The state is the actual
   * one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return FULL_BLOCK_AABB;
    }
    return super.getBlockBoundingBox(state, source, pos);
  }

  /** No other kitchen-line cabinet runs on through a store counter. */
  @Override
  public boolean acceptsRun(IBlockState state, EnumFacing side, EnumFacing runFacing) {
    return false;
  }

  /** No other kitchen-line cabinet runs on through a store counter. */
  @Override
  public boolean acceptsRun(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side,
      EnumFacing runFacing) {
    return false;
  }
}
