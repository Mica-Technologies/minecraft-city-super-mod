package com.micatechnologies.minecraft.csm.powergrid.sewer;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Riprap: a layer of broken stone on the ground, for an outfall's apron and a channel's banks.
 * It has no state at all: its blockstate picks one of its drawings, turned, by the block's
 * position (a vanilla blockstate's weighted list), so an apron laid block by block shows no
 * repeat.
 *
 * @since 2026.9
 */
public class BlockRiprap extends AbstractBlock {

  private final AxisAlignedBB box;

  /**
   * @param registryName its registry name
   * @param height       the layer's height, in sixteenths
   */
  public BlockRiprap(String registryName, double height) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 0, 1.5F, 10F, 0F, 0);
    this.box = new AxisAlignedBB(0, 0, 0, 1, height / 16.0, 1);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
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
