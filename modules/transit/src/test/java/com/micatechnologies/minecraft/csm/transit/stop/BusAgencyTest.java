package com.micatechnologies.minecraft.csm.transit.stop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which of a custom agency's two colours is lit on a dark screen. */
class BusAgencyTest {

  @Test
  void theBrighterColourWins() {
    assertEquals(0xFFFFFF, BusAgency.brighterOf(0x101010, 0xFFFFFF));
    assertEquals(0xFFFFFF, BusAgency.brighterOf(0xFFFFFF, 0x101010));
  }

  @Test
  void greenCountsForMoreThanRedAndRedForMoreThanBlue() {
    assertEquals(0x00FF00, BusAgency.brighterOf(0xFF0000, 0x00FF00));
    assertEquals(0xFF0000, BusAgency.brighterOf(0x0000FF, 0xFF0000));
  }
}
