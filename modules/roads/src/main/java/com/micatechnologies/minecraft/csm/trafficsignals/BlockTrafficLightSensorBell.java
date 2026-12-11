package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalSensorAngled;
import net.minecraft.block.material.Material;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.IBlockAccess;
import net.minecraft.util.math.BlockPos;

/**
 * Bell-style traffic light sensor block (the GridSmart FE3 bell camera). A visual variant of the
 * standard traffic sensor with a bell-shaped housing that detects vehicles or entities in a
 * configurable zone. Keeps a cardinal facing (so the controller's directional logic applies) plus a
 * configurable aim angle that swings the camera about its pole (see
 * {@link AbstractBlockTrafficSignalSensorAngled}).
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockTrafficLightSensorBell extends AbstractBlockTrafficSignalSensorAngled {

  public BlockTrafficLightSensorBell() {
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
    return "trafficlightsensorbell";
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
        return new AxisAlignedBB(0.28, -0.55, -0.80, 0.72, 2.95, 1.12);
    }

  /** Turns about its pole behind the block (fitted to the pre-swung 45 degree models). */
  @Override
  @javax.annotation.Nullable
  public float[] getTiltPivot() {
    return new float[]{0.5f, 1.05f};
  }
}
