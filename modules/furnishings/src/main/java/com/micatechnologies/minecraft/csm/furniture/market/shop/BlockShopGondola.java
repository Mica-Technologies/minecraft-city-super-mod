package com.micatechnologies.minecraft.csm.furniture.market.shop;

import static com.micatechnologies.minecraft.csm.furniture.residential.BlockBookcase.DOWN;
import static com.micatechnologies.minecraft.csm.furniture.residential.BlockBookcase.UP;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.furniture.market.BlockGondola;
import com.micatechnologies.minecraft.csm.furniture.market.BlockGondolaDouble;
import javax.annotation.Nonnull;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Shop gondola shelving, and the shop end cap: the Market &amp; Store gondola with its shelves
 * bare, the item the shop sells drawn on them by {@link TileEntityShopRenderer} and its price on
 * a label at the shelf edge. It joins and stacks with every gondola and end cap, stocked or a
 * shop, so a shop shelf sits in a run of ordinary shelving as one more bay.
 *
 * <p>It is a gondola in looks only: it joins and stacks as {@link BlockGondola} does, without the
 * sale tags (a click here is the shop's, {@link ShopBlocks}).</p>
 *
 * @since 2026.10
 */
public class BlockShopGondola extends AbstractBlockShopShelving {

  /**
   * Constructs a shop gondola.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   * @param display      where its item is drawn
   */
  public BlockShopGondola(String registryName, int[] box, ShopDisplay display) {
    super(registryName, box, display);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LEFT, RIGHT, UP, DOWN);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    EnumFacing facing = s.getValue(FACING);
    return super.joinRun(s, world, pos)
        .withProperty(UP, continues(world, pos, facing, EnumFacing.UP))
        .withProperty(DOWN, continues(world, pos, facing, EnumFacing.DOWN));
  }

  @Override
  protected boolean continues(IBlockAccess world, BlockPos pos, EnumFacing facing,
      EnumFacing side) {
    IBlockState other = world.getBlockState(pos.offset(side));
    return (other.getBlock() instanceof BlockGondola
        && !(other.getBlock() instanceof BlockGondolaDouble)
        || other.getBlock() instanceof BlockShopGondola) && other.getValue(FACING) == facing;
  }
}
