package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Ramp meter signal-on indicator. Displays a two-section signal used to indicate metered ramp
 * status to approaching drivers. One block for each mount: left, rear and right.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockControllableRampMeterOnSignal extends AbstractBlockControllableSignal {

  private final AxisAlignedBB boundingBox;

  /**
   * @param registryName the block's registry name
   * @param boundingBox  its box, facing north
   */
  public BlockControllableRampMeterOnSignal(String registryName, AxisAlignedBB boundingBox) {
    super(registryName, Material.ROCK);
    this.boundingBox = boundingBox;
  }

  @Override
  public SIGNAL_SIDE getSignalSide(World world, BlockPos blockPos) {
    return SIGNAL_SIDE.PEDESTRIAN;
  }

  @Override
  public boolean doesFlash() {
    return true;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }
}
