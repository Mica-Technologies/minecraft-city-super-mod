package com.micatechnologies.minecraft.csm.constructionsite;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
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
 * A construction-site prop with no state of its own: a column form, a rebar mat, rebar dowels,
 * a column cage.
 *
 * <p>They differ in nothing but a registry name, a model, a box and what they are made of, so
 * there is one class, constructed with those, rather than a class each.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class BlockSiteProp extends AbstractBlock implements ICsmTrafficPoleBystander {

  private final AxisAlignedBB box;

  /**
   * Constructs a {@link BlockSiteProp}.
   *
   * @param registryName the registry name
   * @param material     the material
   * @param soundType    the sound type
   * @param tool         the harvest tool class
   * @param box          the block's box, in block units
   *
   * @since 1.0
   */
  public BlockSiteProp(String registryName, Material material, SoundType soundType, String tool,
      AxisAlignedBB box) {
    super(registryName, material, soundType, tool, 0, 1.5F, 6F, 0F, 0);
    this.box = box;
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box;
  }

  @Override
  @Nonnull
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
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
    return BlockRenderLayer.CUTOUT;
  }
}
