package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalSensor;
import net.minecraft.block.material.Material;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.IBlockAccess;
import net.minecraft.util.math.BlockPos;

/**
 * Short-profile traffic light sensor block. A compact visual variant of the standard traffic
 * sensor that detects vehicles or entities in a configurable zone.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockTrafficLightSensorShort extends AbstractBlockTrafficSignalSensor {

  public BlockTrafficLightSensorShort() {
    super(Material.ROCK);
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
    return "trafficlightsensorshort";
  }


    /**
     * Retrieves the bounding box of the block.
     *
     * @param state  the block state
     * @param source the block access
     * @param pos    the block position
     *
     * @return The bounding box of the block.
     *
     * @since 1.0
     */
    @Override
    public AxisAlignedBB getBlockBoundingBox( IBlockState state, IBlockAccess source, BlockPos pos ) {
        return new AxisAlignedBB(0.34, 0.06, 0.36, 0.66, 1.52, 1.05);
    }

  /** Turns about the camera pole, clamped to the arm behind it. */
  @Override
  @javax.annotation.Nullable
  public float[] getTiltPivot() {
    return new float[]{0.5f, 0.82f};
  }
}
