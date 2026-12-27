package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.ICsmBlock;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A block whose model is a shape standing in its cell rather than a cube: not opaque, not a full
 * cube, no redstone, drawn with cut-out textures. A block that differs in one of these overrides
 * that one.
 *
 * @since 2026.12
 */
public interface ICsmOpenModelBlock extends ICsmBlock {

  @Override
  default boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  default boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  default boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  default BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }
}
