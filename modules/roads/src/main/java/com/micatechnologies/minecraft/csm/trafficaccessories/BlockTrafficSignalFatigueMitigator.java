package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableHZEight;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A mast arm fatigue mitigator: the plate or damper that stops the wind from shaking the arm.
 *
 * @since 2026.12
 */
public class BlockTrafficSignalFatigueMitigator extends AbstractBlockRotatableHZEight
    implements ICsmOpenModelBlock, ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  private final AxisAlignedBB boundingBox;

  /**
   * Constructs a fatigue mitigator.
   *
   * @param registryName its registry name
   * @param boundingBox  its box facing north, in block space
   */
  public BlockTrafficSignalFatigueMitigator(String registryName, AxisAlignedBB boundingBox) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
    this.boundingBox = boundingBox;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }

  /** Only the same style stacks as one; another style on top faces whoever places it. */
  @Override
  protected boolean inheritsFacingFrom(IBlockState below) {
    return below.getBlock() == this;
  }
}
