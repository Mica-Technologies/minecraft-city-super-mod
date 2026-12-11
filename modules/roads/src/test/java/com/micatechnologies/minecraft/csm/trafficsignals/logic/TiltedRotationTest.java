package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/**
 * Pins {@link AbstractBlockControllableSignalHead#getTiltedRotation} to the headings the original
 * five tilts were drawn at when the renderers read a sixteen-way direction, so the exact-angle
 * path turns every existing head exactly as before.
 */
class TiltedRotationTest {

  private static final EnumFacing[] FACINGS =
      {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};

  /** The old table: [facing][LEFT_ANGLE, LEFT_TILT, NONE, RIGHT_TILT, RIGHT_ANGLE]. */
  private static final float[][] OLD = {
      {315.0f, 337.5f, 0.0f, 22.5f, 45.0f},      // N: NE, NNE, N, NNW, NW
      {225.0f, 247.5f, 270.0f, 292.5f, 315.0f},  // E: SE, ESE, E, ENE, NE
      {135.0f, 157.5f, 180.0f, 202.5f, 225.0f},  // S: SW, SSW, S, SSE, SE
      {45.0f, 67.5f, 90.0f, 112.5f, 135.0f},     // W: NW, WNW, W, WSW, SW
  };

  @Test
  void originalTiltsTurnAsTheyAlwaysDid() {
    for (int f = 0; f < FACINGS.length; f++) {
      for (int t = 0; t < 5; t++) {
        TrafficSignalBodyTilt tilt = TrafficSignalBodyTilt.values()[t];
        assertEquals(OLD[f][t],
            AbstractBlockControllableSignalHead.getTiltedRotation(tilt, FACINGS[f]), 1e-4,
            FACINGS[f] + " " + tilt);
        assertEquals(OLD[f][t],
            AbstractBlockControllableSignalHead.getTiltedFacing(tilt, FACINGS[f]).getRotation(),
            1e-4, FACINGS[f] + " " + tilt);
      }
    }
  }

  @Test
  void slopeTiltIsExact() {
    assertEquals(360.0f - 26.565f, AbstractBlockControllableSignalHead.getTiltedRotation(
        TrafficSignalBodyTilt.LEFT_1X2, EnumFacing.NORTH), 1e-3);
    assertEquals(270.0f + 7.125f, AbstractBlockControllableSignalHead.getTiltedRotation(
        TrafficSignalBodyTilt.RIGHT_1X8, EnumFacing.EAST), 1e-3);
  }
}
