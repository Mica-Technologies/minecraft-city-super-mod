package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRetiringBlock;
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
 * A retired thin horizontal pole with a single or double mount built into it. It turns into the
 * plain pole of its colour, which draws its own mounts.
 *
 * @since 2026.12
 */
public class BlockTrafficPoleHorizontalMount extends AbstractBlockRotatableNSEWUD implements
    ICsmRetiringBlock, ICsmNoSnowAccumulation {

  private final AxisAlignedBB boundingBox;
  private final String replacementBlockId;

  /**
   * Constructs a retired pole.
   *
   * @param registryName       its registry name
   * @param farEdge            how far across its cell it reaches, in blocks: 1 with a mount on
   *                           both sides, 0.75 with one
   * @param replacementBlockId the registry name of the pole it turns into
   */
  public BlockTrafficPoleHorizontalMount(String registryName, double farEdge,
      String replacementBlockId) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
    this.boundingBox = new AxisAlignedBB(0.0D, 0.25D, 0.0D, farEdge, 0.75D, 1.0D);
    this.replacementBlockId = replacementBlockId;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return true;
  }

  /** Smaller than its cell: a player beside it is not inside a solid block. */
  @Override
  protected boolean leavesRoomInCell(IBlockState state) {
    return true;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  @Override
  public String getReplacementBlockId() {
    return replacementBlockId;
  }
}
