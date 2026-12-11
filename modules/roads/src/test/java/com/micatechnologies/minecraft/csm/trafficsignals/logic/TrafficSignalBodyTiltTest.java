package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TrafficSignalBodyTiltTest {

  @Test
  void allValuesHaveUniqueOrdinals() {
    Set<Integer> ordinals = new HashSet<>();
    for (TrafficSignalBodyTilt value : TrafficSignalBodyTilt.values()) {
      assertTrue(ordinals.add(value.ordinal()),
          "Duplicate ordinal: " + value.ordinal() + " for " + value);
    }
  }

  @ParameterizedTest
  @EnumSource(TrafficSignalBodyTilt.class)
  void fromNbtRoundTrip(TrafficSignalBodyTilt tilt) {
    int nbt = tilt.toNBT();
    assertEquals(tilt, TrafficSignalBodyTilt.fromNBT(nbt));
  }

  @Test
  void fromNbtOutOfRangeReturnsSafeDefault() {
    assertEquals(TrafficSignalBodyTilt.values()[0], TrafficSignalBodyTilt.fromNBT(-1));
    assertEquals(TrafficSignalBodyTilt.values()[0], TrafficSignalBodyTilt.fromNBT(999));
  }

  @ParameterizedTest
  @EnumSource(TrafficSignalBodyTilt.class)
  void friendlyNameIsNonNullAndNonEmpty(TrafficSignalBodyTilt tilt) {
    assertNotNull(tilt.getFriendlyName());
    assertFalse(tilt.getFriendlyName().isEmpty());
  }

  @ParameterizedTest
  @EnumSource(TrafficSignalBodyTilt.class)
  void getNameIsNonNullAndNonEmpty(TrafficSignalBodyTilt tilt) {
    assertNotNull(tilt.getName());
    assertFalse(tilt.getName().isEmpty());
  }

  @Test
  void originalTiltsKeepTheirSavedOrdinals() {
    assertEquals(0, TrafficSignalBodyTilt.LEFT_ANGLE.toNBT());
    assertEquals(1, TrafficSignalBodyTilt.LEFT_TILT.toNBT());
    assertEquals(2, TrafficSignalBodyTilt.NONE.toNBT());
    assertEquals(3, TrafficSignalBodyTilt.RIGHT_TILT.toNBT());
    assertEquals(4, TrafficSignalBodyTilt.RIGHT_ANGLE.toNBT());
  }

  @Test
  void getNextTiltVisitsEveryTiltInAngleOrder() {
    TrafficSignalBodyTilt[] values = TrafficSignalBodyTilt.values();
    Set<TrafficSignalBodyTilt> seen = new HashSet<>();
    TrafficSignalBodyTilt tilt = TrafficSignalBodyTilt.LEFT_ANGLE;
    for (int i = 0; i < values.length; i++) {
      assertTrue(seen.add(tilt), "visited twice: " + tilt);
      TrafficSignalBodyTilt next = tilt.getNextTilt();
      if (i < values.length - 1) {
        assertTrue(next.getDegrees() > tilt.getDegrees(), tilt + " -> " + next);
      }
      tilt = next;
    }
    assertEquals(TrafficSignalBodyTilt.LEFT_ANGLE, tilt, "full right wraps to full left");
    assertEquals(values.length, seen.size());
  }

  @Test
  void slopeTiltsMatchTheRoadPaintSlopes() {
    assertEquals(Math.toDegrees(Math.atan(0.5)), TrafficSignalBodyTilt.RIGHT_1X2.getDegrees(),
        1e-4);
    assertEquals(-Math.toDegrees(Math.atan(1.0 / 3)), TrafficSignalBodyTilt.LEFT_1X3.getDegrees(),
        1e-4);
    assertEquals(Math.toDegrees(Math.atan(0.25)), TrafficSignalBodyTilt.RIGHT_1X4.getDegrees(),
        1e-4);
    assertEquals(-Math.toDegrees(Math.atan(0.125)), TrafficSignalBodyTilt.LEFT_1X8.getDegrees(),
        1e-4);
  }

  @Test
  void originalLateralOffsetsAreUnchanged() {
    assertEquals(4.0f, TrafficSignalBodyTilt.LEFT_ANGLE.getLateralOffset(), 1e-6);
    assertEquals(2.0f, TrafficSignalBodyTilt.LEFT_TILT.getLateralOffset(), 1e-6);
    assertEquals(0.0f, TrafficSignalBodyTilt.NONE.getLateralOffset(), 1e-6);
    assertEquals(-2.0f, TrafficSignalBodyTilt.RIGHT_TILT.getLateralOffset(), 1e-6);
    assertEquals(-4.0f, TrafficSignalBodyTilt.RIGHT_ANGLE.getLateralOffset(), 1e-6);
  }
}
