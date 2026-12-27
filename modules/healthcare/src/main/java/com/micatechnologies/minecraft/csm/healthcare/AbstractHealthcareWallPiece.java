package com.micatechnologies.minecraft.csm.healthcare;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A wall piece that follows redstone and keeps a facing and one of four states. Metadata is
 * {@code facing * 4 + state}, the facing's horizontal index (S 0, W 1, N 2, E 3; the way out of
 * the wall). What the states mean is the subclass's. It has a box to aim at and no collision.
 *
 * @since 2026.12
 */
public abstract class AbstractHealthcareWallPiece extends AbstractBlockRotatableNSEW {

  public static final PropertyInteger STATE = PropertyInteger.create("state", 0, 3);

  private final AxisAlignedBB box;

  /**
   * Constructs a wall piece. The reference catalogue reads its tool and hardness from the
   * subclass's call, so they are given there, in {@code AbstractBlock}'s order.
   *
   * @param registryName its registry name
   * @param material     its material and sound
   * @param box          its box facing north (on a wall at +Z), in sixteenths
   * @param tool         the tool that breaks it
   * @param harvestLevel the level that tool needs
   * @param hardness     its hardness
   * @param resistance   its blast resistance
   */
  protected AbstractHealthcareWallPiece(String registryName, HealthcareMaterial material,
      int[] box, String tool, int harvestLevel, float hardness, float resistance) {
    super(registryName, material.getMaterial(), material.getSound(), tool, harvestLevel, hardness,
        resistance, 0.0F, 0, false);
    this.box = RotationUtils.box16(box[0], box[1], box[2], box[3], box[4], box[5]);
    setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(STATE, 0));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, STATE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta >> 2 & 3))
        .withProperty(STATE, meta & 3);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() * 4 + state.getValue(STATE);
  }

  /** Out of the wall it is put on, or towards the placer from a floor or ceiling. */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    EnumFacing front = facing.getAxis().isHorizontal()
        ? facing : placer.getHorizontalFacing().getOpposite();
    return getDefaultState().withProperty(FACING, front);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box;
  }

  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return NULL_AABB;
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
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return true;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }
}
