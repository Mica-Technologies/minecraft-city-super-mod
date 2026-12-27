package com.micatechnologies.minecraft.csm.hvac;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

/** When a system with heaters and coolers changes over, and that a reload does not hurry it. */
class HvacChangeoverTest {

  private static final int IDLE = HvacStatus.MODE_IDLE;
  private static final int HEAT = HvacStatus.MODE_HEATING;
  private static final int COOL = HvacStatus.MODE_COOLING;

  private final TileEntityHvacThermostat t = new TileEntityHvacThermostat();

  private int at(long tick, float heat, float cool) {
    return HvacSystemControl.chooseMode(t, heat, cool, tick);
  }

  @Test
  void aNewSystemStartsAtOnce() {
    assertEquals(HEAT, at(100, 50, 0));
  }

  @Test
  void theOtherModeMustWantMoreForFiveMinutesTogether() {
    assertEquals(HEAT, at(0, 100, 0));
    // an hour of heating does not count towards the five minutes
    assertEquals(HEAT, at(72_000, 100, 101));
    assertEquals(HEAT, at(77_980, 100, 101));
    // it stops wanting more for a second: the five minutes start again
    assertEquals(HEAT, at(78_000, 100, 99));
    assertEquals(HEAT, at(78_020, 100, 101));
    assertEquals(HEAT, at(84_000, 100, 101));
    assertEquals(COOL, at(84_020, 100, 101));
    // and the same the other way
    assertEquals(COOL, at(84_040, 101, 100));
    assertEquals(COOL, at(90_020, 101, 100));
    assertEquals(HEAT, at(90_040, 101, 100));
  }

  @Test
  void reversingWaitsAMinuteAlsoAfterAReload() {
    assertEquals(HEAT, at(0, 100, 0));
    assertEquals(IDLE, at(20, 0, 0));
    NBTTagCompound saved = t.writeNBT(new NBTTagCompound());

    TileEntityHvacThermostat back = new TileEntityHvacThermostat();
    back.readNBT(saved);
    assertEquals(HEAT, back.lastActiveMode);
    long load = 1_000_000;
    assertEquals(IDLE, HvacSystemControl.chooseMode(back, 0, 100, load));
    assertEquals(IDLE, HvacSystemControl.chooseMode(back, 0, 100, load + 1180));
    assertEquals(COOL, HvacSystemControl.chooseMode(back, 0, 100, load + 1200));
  }

  @Test
  void aSystemSavedBeforeTheLastModeWasKeepsItsMode() {
    NBTTagCompound old = new NBTTagCompound();
    old.setInteger("sM", COOL);
    t.readNBT(old);
    assertEquals(COOL, t.systemMode);
    assertEquals(COOL, t.lastActiveMode);
  }
}
