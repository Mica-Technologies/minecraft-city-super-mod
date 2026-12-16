package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TrafficSignalBodyPitchTest {

  /** The ordinals are what a head saves; a reorder would re-aim every tipped head in a world. */
  @Test
  void ordinalsAreTheSavedContract() {
    assertEquals(0, TrafficSignalBodyPitch.NONE.toNBT());
    assertEquals(1, TrafficSignalBodyPitch.DOWN_5.toNBT());
    assertEquals(2, TrafficSignalBodyPitch.DOWN_10.toNBT());
    assertEquals(3, TrafficSignalBodyPitch.DOWN_15.toNBT());
    assertEquals(4, TrafficSignalBodyPitch.values().length);
  }

  @Test
  void degreesMatchTheNames() {
    assertEquals(0.0f, TrafficSignalBodyPitch.NONE.getDegrees());
    assertEquals(5.0f, TrafficSignalBodyPitch.DOWN_5.getDegrees());
    assertEquals(10.0f, TrafficSignalBodyPitch.DOWN_10.getDegrees());
    assertEquals(15.0f, TrafficSignalBodyPitch.DOWN_15.getDegrees());
  }

  @ParameterizedTest
  @EnumSource(TrafficSignalBodyPitch.class)
  void nbtRoundTrips(TrafficSignalBodyPitch pitch) {
    assertEquals(pitch, TrafficSignalBodyPitch.fromNBT(pitch.toNBT()));
    assertFalse(pitch.getFriendlyName().isEmpty());
  }

  /** A head saved before pitch existed has no tag, which reads as zero. */
  @Test
  void absentAndOutOfRangeReadAsPlumb() {
    assertEquals(TrafficSignalBodyPitch.NONE, TrafficSignalBodyPitch.fromNBT(0));
    assertEquals(TrafficSignalBodyPitch.NONE, TrafficSignalBodyPitch.fromNBT(-1));
    assertEquals(TrafficSignalBodyPitch.NONE, TrafficSignalBodyPitch.fromNBT(99));
  }

  @Test
  void cycleVisitsEveryStepAndWraps() {
    TrafficSignalBodyPitch pitch = TrafficSignalBodyPitch.NONE;
    for (TrafficSignalBodyPitch expected : new TrafficSignalBodyPitch[]{
        TrafficSignalBodyPitch.DOWN_5, TrafficSignalBodyPitch.DOWN_10,
        TrafficSignalBodyPitch.DOWN_15, TrafficSignalBodyPitch.NONE}) {
      pitch = pitch.getNext();
      assertEquals(expected, pitch);
    }
  }
}
