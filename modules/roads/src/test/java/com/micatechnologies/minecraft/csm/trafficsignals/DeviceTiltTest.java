package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmPreemptEmitter;
import com.micatechnologies.minecraft.csm.codeutils.CsmPreemptSources;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.DeviceTilt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A sensor's or preempt detector's tilt: where a tilted detector looks, and that the tilt is
 * saved and read back on both tile entities.
 */
class DeviceTiltTest {

  private static final double EPS = 1.0E-6;

  /** An emitter {@code degrees} off the detector's square-on line, 40 blocks out, aimed at it. */
  private static CsmPreemptEmitter emitterAt(EnumFacing facing, double degrees) {
    double a = Math.toRadians(degrees);
    double fx = facing.getXOffset();
    double fz = facing.getZOffset();
    // The same turn the models and DeviceTilt.aim use (glRotatef about +Y).
    double x = (fx * Math.cos(a) + fz * Math.sin(a)) * 40;
    double z = (-fx * Math.sin(a) + fz * Math.cos(a)) * 40;
    return new CsmPreemptEmitter(x, 0, z, -x, -z, CsmPreemptEmitter.Kind.EMERGENCY);
  }

  private static boolean sees(EnumFacing facing, TrafficSignalBodyTilt tilt,
      CsmPreemptEmitter emitter) {
    double[] aim = DeviceTilt.aim(facing, tilt);
    return CsmPreemptSources.sees(emitter, 0, 0, 0, aim[0], aim[1], 120, 15);
  }

  @Test
  @DisplayName("an untilted detector looks straight along its facing")
  void noneIsTheFacing() {
    for (EnumFacing facing : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.EAST,
        EnumFacing.SOUTH, EnumFacing.WEST}) {
      double[] aim = DeviceTilt.aim(facing, TrafficSignalBodyTilt.NONE);
      assertEquals(facing.getXOffset(), aim[0], EPS);
      assertEquals(facing.getZOffset(), aim[1], EPS);
    }
  }

  @Test
  @DisplayName("a tilted detector's cone turns with it, to its own side only")
  void coneFollowsTilt() {
    for (EnumFacing facing : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.EAST,
        EnumFacing.SOUTH, EnumFacing.WEST}) {
      CsmPreemptEmitter plus = emitterAt(facing, 40);
      CsmPreemptEmitter minus = emitterAt(facing, -40);
      assertFalse(sees(facing, TrafficSignalBodyTilt.NONE, plus), facing + " none, +40");
      assertFalse(sees(facing, TrafficSignalBodyTilt.NONE, minus), facing + " none, -40");
      assertTrue(sees(facing, TrafficSignalBodyTilt.RIGHT_ANGLE, plus), facing + " +45, +40");
      assertFalse(sees(facing, TrafficSignalBodyTilt.RIGHT_ANGLE, minus), facing + " +45, -40");
      assertTrue(sees(facing, TrafficSignalBodyTilt.LEFT_ANGLE, minus), facing + " -45, -40");
      assertFalse(sees(facing, TrafficSignalBodyTilt.LEFT_ANGLE, plus), facing + " -45, +40");
    }
  }

  @Test
  @DisplayName("the tilt is saved under tlt, and NONE is not written")
  void tiltRoundTrips() {
    TileEntityTrafficSignalSensor sensor = new TileEntityTrafficSignalSensor();
    sensor.setDeviceTilt(TrafficSignalBodyTilt.RIGHT_1X3);
    NBTTagCompound saved = sensor.writeNBT(new NBTTagCompound());
    assertEquals(TrafficSignalBodyTilt.RIGHT_1X3.toNBT(), saved.getInteger(DeviceTilt.NBT_KEY));
    TileEntityTrafficSignalSensor loaded = new TileEntityTrafficSignalSensor();
    loaded.readNBT(saved);
    assertEquals(TrafficSignalBodyTilt.RIGHT_1X3, loaded.getDeviceTilt());

    sensor.setDeviceTilt(TrafficSignalBodyTilt.NONE);
    assertFalse(sensor.writeNBT(new NBTTagCompound()).hasKey(DeviceTilt.NBT_KEY));

    TileEntityPreemptDetector detector = new TileEntityPreemptDetector();
    detector.setDeviceTilt(TrafficSignalBodyTilt.LEFT_ANGLE);
    TileEntityPreemptDetector reloaded = new TileEntityPreemptDetector();
    reloaded.readNBT(detector.writeNBT(new NBTTagCompound()));
    assertEquals(TrafficSignalBodyTilt.LEFT_ANGLE, reloaded.getDeviceTilt());
  }
}
