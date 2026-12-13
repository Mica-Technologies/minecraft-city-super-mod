package com.micatechnologies.minecraft.csm.furniture.market.opensign;

import javax.annotation.Nonnull;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A card hung on a door's glass (#423). It holds nothing: the card's facing and side are its
 * block's metadata. It is here only so its renderer can draw the card on the door's leaf, which
 * moves when the door swings (a baked model could not follow the swing).
 *
 * @since 2026.12
 */
public class TileEntityShopDoorCard extends TileEntity {

  @Override
  public boolean shouldRefresh(World world, BlockPos pos, @Nonnull IBlockState oldState,
      @Nonnull IBlockState newState) {
    // Flipping the card changes the metadata only; keep the tile entity.
    return oldState.getBlock() != newState.getBlock();
  }

  /** The card and the door's cell beside it, whichever way the leaf has swung. */
  @Override
  @Nonnull
  @SideOnly(Side.CLIENT)
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(pos).grow(1.0);
  }
}
