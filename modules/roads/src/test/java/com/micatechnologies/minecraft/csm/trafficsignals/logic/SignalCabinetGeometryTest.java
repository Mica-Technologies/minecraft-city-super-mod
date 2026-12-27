package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.List;
import org.junit.jupiter.api.Test;

class SignalCabinetGeometryTest {

  @Test
  void aBaseMountHasNoHardware() {
    assertTrue(SignalCabinetGeometry.stubs(CrosswalkMountType.BASE, -3, 0, 16, 18).isEmpty());
    assertTrue(SignalCabinetGeometry
        .arms(CrosswalkMountType.BASE, -3, 18, 22, -6, 0, 0, 0).isEmpty());
  }

  @Test
  void theStubStaysWhereItIsWithoutATilt() {
    assertArrayEquals(new float[]{8, 8},
        SignalCabinetGeometry.transformTiltedToBase(8, 8, 0, 90, 90), 1e-4f);
  }

  @Test
  void aTiltOffsetMovesTheStubInTheBaseContext() {
    // Turned a quarter from the base, 2 units along the tilted X are 2 along the base's Z.
    float[] moved = SignalCabinetGeometry.transformTiltedToBase(8, 8, 2, 90, 0);
    assertArrayEquals(new float[]{8, 6}, moved, 1e-4f);
  }

  @Test
  void sideArmsReachThePole() {
    List<Box> left = SignalCabinetGeometry
        .arms(CrosswalkMountType.LEFT, -3, 18, 22, -6, 0, 0, 0);
    List<Box> right = SignalCabinetGeometry
        .arms(CrosswalkMountType.RIGHT, -3, 18, 22, -6, 0, 0, 0);
    float maxX = -100;
    float minX = 100;
    for (Box box : left) {
      maxX = Math.max(maxX, box.to[0]);
    }
    for (Box box : right) {
      minX = Math.min(minX, box.from[0]);
    }
    // The reach, plus half the arm's thickness
    assertEquals(23, maxX, 1e-4f);
    assertEquals(-7, minX, 1e-4f);
  }
}
