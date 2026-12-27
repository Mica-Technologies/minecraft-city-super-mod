package com.micatechnologies.minecraft.csm.hvac;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** How much is rescanned in a step, how a room that keeps changing waits, and the 5% steps. */
class HvacBudgetTest {

  @Test
  void aStepTakesFourSmallRoomsOrOneLargeOne() {
    assertEquals(0, HvacThermalWorld.rescansThisStep(new int[0]));
    assertEquals(4, HvacThermalWorld.rescansThisStep(new int[]{200, 200, 200, 200, 200}));
    assertEquals(1, HvacThermalWorld.rescansThisStep(new int[]{39_000, 39_000, 39_000}));
    assertEquals(1, HvacThermalWorld.rescansThisStep(new int[]{39_000, 10}));
    assertEquals(2, HvacThermalWorld.rescansThisStep(new int[]{4_000, 4_000, 1}));
  }

  @Test
  void aRoomThatKeepsChangingWaitsLonger() {
    long delay = HvacThermalWorld.RESCAN_DEBOUNCE_TICKS;
    for (long expected : new long[]{40, 80, 160, 200, 200}) {
      delay = HvacThermalWorld.nextRescanDelay(delay, delay);
      assertEquals(expected, delay);
    }
    // quiet for a while: a second again
    assertEquals(20, HvacThermalWorld.nextRescanDelay(delay, 6000));
    assertEquals(20, HvacThermalWorld.nextRescanDelay(20, 61));
  }

  @Test
  void outputIsInFivesAndNeverHidesRunningEquipment() {
    assertEquals(0, TileEntityHvacThermostatBase.outputStep(0));
    assertEquals(5, TileEntityHvacThermostatBase.outputStep(1));
    assertEquals(50, TileEntityHvacThermostatBase.outputStep(52));
    assertEquals(55, TileEntityHvacThermostatBase.outputStep(53));
    assertEquals(100, TileEntityHvacThermostatBase.outputStep(100));
  }

  @Test
  void capacityNeverRoundsUpPastItsWarnings() {
    assertEquals(-1, TileEntityHvacThermostatBase.capacityStep(-1));
    assertEquals(3, TileEntityHvacThermostatBase.capacityStep(3));
    assertEquals(95, TileEntityHvacThermostatBase.capacityStep(99));
    assertEquals(100, TileEntityHvacThermostatBase.capacityStep(100));
    assertEquals(115, TileEntityHvacThermostatBase.capacityStep(119));
    assertEquals(1000, TileEntityHvacThermostatBase.capacityStep(9999));
  }
}
