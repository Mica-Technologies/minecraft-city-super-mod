package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A painted wall finish as a full block. Whatever hangs in a finish's own cell (a picture, a horn
 * strobe, a pull station) takes the finish's place there, so the wall behind it shows; built of
 * this, that wall matches the paint round it (#469). It can also be a whole wall by itself. One
 * class, constructed by registry name ({@code wall_paint_<colour>_full}), the name of the
 * {@link BlockWallFinish} it is a block of plus {@code _full}. The models come from
 * {@code dev-env-utils/scripts/gen_wall_finishes.py}.
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockWallFinishBlock extends AbstractBlock {

  /**
   * Constructs a {@link BlockWallFinishBlock}.
   *
   * @param registryName {@code wall_paint_<colour>_full}
   *
   * @since 1.0
   */
  public BlockWallFinishBlock(String registryName) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 0, 1.5F, 10F, 0F, 255);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return SQUARE_BOUNDING_BOX;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return true;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return true;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }
}
