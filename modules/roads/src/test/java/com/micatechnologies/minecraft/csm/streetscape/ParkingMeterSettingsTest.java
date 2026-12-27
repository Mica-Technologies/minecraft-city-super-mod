package com.micatechnologies.minecraft.csm.streetscape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What a meter's time settings are held to, and when its takings protect it. */
class ParkingMeterSettingsTest {

  @Test
  void aBlockOfTimeIsHeldToTheServersCapAsTheMaximumIs() {
    TileEntityParkingMeter meter = new TileEntityParkingMeter();
    // A block longer than the cap would raise the maximum over it, which is never below a block.
    meter.setTimes(1440, 1440, 60);
    assertEquals(60, meter.getMinutesPerBlock());
    assertEquals(60, meter.getMaxMinutes());
  }

  @Test
  void timesWithinTheCapAreKept() {
    TileEntityParkingMeter meter = new TileEntityParkingMeter();
    meter.setTimes(15, 240, 1440);
    assertEquals(15, meter.getMinutesPerBlock());
    assertEquals(240, meter.getMaxMinutes());
    // a maximum under one block would sell nothing
    meter.setTimes(30, 10, 1440);
    assertEquals(30, meter.getMaxMinutes());
    // a payment divides by the block
    meter.setTimes(0, 10, 1440);
    assertEquals(1, meter.getMinutesPerBlock());
  }

  @Test
  void onlyTakingsThatBelongToSomebodyProtectAMeter() {
    TileEntityParkingMeter meter = new TileEntityParkingMeter();
    meter.addTakings(3, 0);
    assertFalse(meter.holdsTakings());
    meter.setOwner(new UUID(1, 2), "Owner");
    assertTrue(meter.holdsTakings());
    meter.clearEmeralds();
    assertFalse(meter.holdsTakings());
    meter.addTakings(0, 1.25);
    assertTrue(meter.holdsTakings());
  }
}
