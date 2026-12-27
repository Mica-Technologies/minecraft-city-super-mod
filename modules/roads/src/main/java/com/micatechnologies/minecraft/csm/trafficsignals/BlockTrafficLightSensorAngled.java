package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalSensorAngled;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * A traffic light sensor on its own pole or stalk whose camera body can also swing 45 degrees
 * about it. Keeps a cardinal facing, so the controller's directional logic applies, plus the aim
 * angle (see {@link AbstractBlockTrafficSignalSensorAngled}).
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockTrafficLightSensorAngled extends AbstractBlockTrafficSignalSensorAngled {

  /**
   * @param registryName the block's registry name
   * @param boundingBox  its box, facing north
   * @param tiltPivot    {x, z} of the axis its model turns about, fitted to its pre-swung models
   */
  public BlockTrafficLightSensorAngled(String registryName, AxisAlignedBB boundingBox,
      float... tiltPivot) {
    super(registryName, boundingBox, tiltPivot);
  }
}
