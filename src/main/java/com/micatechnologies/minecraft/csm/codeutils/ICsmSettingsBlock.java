package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A block that answers every question {@link ICsmBlock} asks from its {@link CsmBlockSettings}.
 * The factories are these.
 *
 * <p>{@link #getBlockSettings} is asked inside {@code Block}'s constructor, before the block's
 * fields are assigned, so keep the settings in a {@link CsmPending} until then.</p>
 *
 * @since 2026.12
 */
public interface ICsmSettingsBlock extends ICsmBlock {

  /** The block's settings. */
  CsmBlockSettings getBlockSettings();

  @Override
  default AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return getBlockSettings().getBox();
  }

  @Override
  default boolean getBlockIsOpaqueCube(IBlockState state) {
    return getBlockSettings().isOpaqueCube();
  }

  @Override
  default boolean getBlockIsFullCube(IBlockState state) {
    return getBlockSettings().isFullCube();
  }

  @Override
  default boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return getBlockSettings().hasRedstoneConnection();
  }

  @Override
  @Nonnull
  default BlockRenderLayer getBlockRenderLayer() {
    return getBlockSettings().getRenderLayer();
  }
}
