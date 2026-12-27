package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Train preemption controller signal block. Provides a protected-phase signal that activates
 * during railroad crossing preemption sequences.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockControllableTrafficSignalTrainController extends AbstractBlockControllableSignal {

  public BlockControllableTrafficSignalTrainController() {
    super(Material.ROCK);
  }

  @Override
  public SIGNAL_SIDE getSignalSide(World world, BlockPos blockPos) {
    return SIGNAL_SIDE.PROTECTED;
  }

  @Override
  public boolean doesFlash() {
    return true;
  }

  /**
   * Retrieves the registry name of the block.
   *
   * @return The registry name of the block.
   *
   * @since 1.0
   */
  @Override
  public String getBlockRegistryName() {
    return "controllabletrafficsignaltraincontroller";
  }

  /** The one signal block that is a whole cube. */
  @Override
  protected boolean leavesRoomInCell(IBlockState state) {
    return false;
  }
}
