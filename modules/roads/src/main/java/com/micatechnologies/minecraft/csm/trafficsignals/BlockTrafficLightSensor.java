package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalSensor;
import javax.annotation.Nullable;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * A traffic light sensor block that detects vehicles or entities in a configurable zone. The
 * models differ only in their housing, so each is an instance with its own name, box and mount
 * axis.
 *
 * @author Mica Technologies
 * @see BlockTrafficLightSensorAngled
 * @since 1.0
 */
public class BlockTrafficLightSensor extends AbstractBlockTrafficSignalSensor {

  /**
   * @param registryName the block's registry name
   * @param boundingBox  its box, facing north
   * @param tiltPivot    {x, z} of the axis its model turns about, or null if it does not tilt
   */
  public BlockTrafficLightSensor(String registryName, AxisAlignedBB boundingBox,
      @Nullable float... tiltPivot) {
    super(registryName, boundingBox, tiltPivot);
  }

  /** A sensor small enough to stand on an arm, which traffic poles grow no connector for. */
  public static class PoleIgnored extends BlockTrafficLightSensor
      implements ICsmTrafficPoleIgnored {

    public PoleIgnored(String registryName, AxisAlignedBB boundingBox, float... tiltPivot) {
      super(registryName, boundingBox, tiltPivot);
    }
  }
}
