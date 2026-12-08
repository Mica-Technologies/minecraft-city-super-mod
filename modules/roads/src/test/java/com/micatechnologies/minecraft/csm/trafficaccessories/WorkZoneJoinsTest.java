package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.RoadSurfaceHeight;
import org.junit.jupiter.api.Test;

/**
 * Barrier walls and road plates end their run where a neighbour settled to another height, so a
 * run laid on a road that climbs in sixteenths caps each step instead of showing its open section.
 */
class WorkZoneJoinsTest {

  private static final double SIXTEENTH = 1.0 / 16.0;

  @Test
  void devicesOnTheSameSurfaceAreLevel() {
    assertTrue(WorkZoneJoins.sameHeight(0.0, 0.0));
    assertTrue(WorkZoneJoins.sameHeight(-5 * SIXTEENTH, -5 * SIXTEENTH));
  }

  @Test
  void roundingIsNotAStep() {
    assertTrue(WorkZoneJoins.sameHeight(-0.3125, -0.3125 + 1.0e-6));
  }

  @Test
  void aSixteenthIsAStep() {
    assertFalse(WorkZoneJoins.sameHeight(-5 * SIXTEENTH, -4 * SIXTEENTH));
    assertFalse(WorkZoneJoins.sameHeight(0.0, -SIXTEENTH));
  }

  @Test
  void theToleranceIsUnderASixteenth() {
    assertTrue(WorkZoneJoins.LEVEL_TOLERANCE < SIXTEENTH / 2);
  }

  @Test
  void roadPaintIsNotAStep() {
    // A wall laid across a lane line stands on the paint, lifted by up to two layers of it.
    double paint = RoadSurfaceHeight.markingLift(RoadSurfaceHeight.MAX_MARKING_LAYERS - 1);
    assertTrue(WorkZoneJoins.sameHeight(-0.25, -0.25 + paint));
  }
}
