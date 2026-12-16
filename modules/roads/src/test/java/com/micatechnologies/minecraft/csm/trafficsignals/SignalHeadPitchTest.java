package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

class SignalHeadPitchTest {

  private static final float EPS = 1.0e-3f;

  @Test
  void thePivotLineDoesNotMove() {
    SignalHeadPitch.Pose pose = new SignalHeadPitch.Pose(15.0f, -10.0f, 16.0f);
    assertEquals(-10.0f, pose.pitchedY(-10.0f, 16.0f), EPS);
    assertEquals(16.0f, pose.pitchedZ(-10.0f, 16.0f), EPS);
  }

  /** The model faces -Z, so tipping the lenses down carries the top of the head toward -Z. */
  @Test
  void aPointAboveTheBottomPivotLeansForwardAndSinks() {
    SignalHeadPitch.Pose pose = new SignalHeadPitch.Pose(15.0f, 0.0f, 16.0f);
    float y = pose.pitchedY(36.0f, 16.0f);
    float z = pose.pitchedZ(36.0f, 16.0f);
    assertTrue(z < 16.0f, "the top went forward, got z " + z);
    assertTrue(y < 36.0f && y > 30.0f, "and came down a little, got y " + y);
    assertEquals(36.0, Math.hypot(y, z - 16.0f), 1.0e-2);
  }

  /** Hung from the top instead, the bottom of the head swings back toward +Z. */
  @Test
  void aPointBelowTheTopPivotSwingsBack() {
    SignalHeadPitch.Pose pose = new SignalHeadPitch.Pose(10.0f, 40.0f, 8.0f);
    assertTrue(pose.pitchedZ(4.0f, 8.0f) > 8.0f);
  }

  @Test
  void unpitchUndoesPitch() {
    SignalHeadPitch.Pose pose = new SignalHeadPitch.Pose(10.0f, 3.5f, 13.5f);
    float y = pose.pitchedY(21.0f, 2.0f);
    float z = pose.pitchedZ(21.0f, 2.0f);
    assertEquals(21.0f, pose.unpitchedY(y, z), EPS);
    assertEquals(2.0f, pose.unpitchedZ(y, z), EPS);
  }

  /** The hit box must hold the tipped head: it reaches further forward than the plumb one. */
  @Test
  void thePitchedBoxHoldsTheTippedHead() {
    AxisAlignedBB plumb = new AxisAlignedBB(0.125, -0.75, 0.0, 0.875, 1.5, 0.875);
    SignalHeadPitch.Pose pose = new SignalHeadPitch.Pose(15.0f, -12.0f, 16.0f);
    AxisAlignedBB pitched = SignalHeadPitch.pitchBox(plumb, pose, 0.0f);
    assertEquals(plumb.minX, pitched.minX, 1.0e-9);
    assertEquals(plumb.maxX, pitched.maxX, 1.0e-9);
    assertTrue(pitched.minZ < plumb.minZ, "forward of the plumb box");
    assertTrue(pitched.maxY <= plumb.maxY + 1.0e-6, "and no taller");
  }
}
