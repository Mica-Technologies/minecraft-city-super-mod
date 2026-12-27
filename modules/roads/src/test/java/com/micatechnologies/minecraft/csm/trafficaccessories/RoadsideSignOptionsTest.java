package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RoadsideSignOptionsTest {

  @Test
  void anIndexComesRoundAtBothEnds() {
    assertEquals(0, RoadsideSignOptions.wrap(5, 5));
    assertEquals(4, RoadsideSignOptions.wrap(-1, 5));
    assertEquals(3, RoadsideSignOptions.wrap(3, 5));
  }

  @Test
  void aSpeedStepsByFiveAndGoesRound() {
    assertEquals(30, RoadsideSignOptions.stepSpeed(25, 1, 5, 75));
    assertEquals(20, RoadsideSignOptions.stepSpeed(25, -1, 5, 75));
    assertEquals(5, RoadsideSignOptions.stepSpeed(75, 1, 5, 75));
    assertEquals(75, RoadsideSignOptions.stepSpeed(5, -1, 5, 75));
  }

  @Test
  void everyScaleHasAName() {
    assertEquals(RoadsideSignOptions.SCALES.length, RoadsideSignOptions.SCALE_NAMES.length);
  }
}
