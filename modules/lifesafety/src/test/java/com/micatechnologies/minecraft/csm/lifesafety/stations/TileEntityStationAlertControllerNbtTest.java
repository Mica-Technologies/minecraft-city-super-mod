package com.micatechnologies.minecraft.csm.lifesafety.stations;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** The controller's device list, and the devices still to be set once their chunk loads. */
class TileEntityStationAlertControllerNbtTest {

  private static final BlockPos LIGHT = new BlockPos(100, 70, -200);
  private static final BlockPos RELAY = new BlockPos(101, 70, -200);

  @Test
  void aDeviceCanBeTakenOff() {
    TileEntityStationAlertController te = new TileEntityStationAlertController();
    assertTrue(te.addDevice(LIGHT));
    assertTrue(te.addDevice(RELAY));
    assertTrue(te.unlink(LIGHT));
    assertFalse(te.unlink(LIGHT));
    assertEquals(1, te.getDeviceCount());
  }

  @Test
  void devicesNotYetReachedSurviveARestart() {
    long packed = LIGHT.toLong();
    int[] one = {(int) (packed >>> 32), (int) packed};
    NBTTagCompound input = new NBTTagCompound();
    input.setInteger("t", -1);
    input.setIntArray("d", one);
    input.setIntArray("u", one);

    TileEntityStationAlertController te = new TileEntityStationAlertController();
    te.readNBT(input);
    assertFalse(te.isAlerting());
    assertFalse(te.pauseTicking(), "a light left on is still to be turned off");
    assertArrayEquals(one, te.writeNBT(new NBTTagCompound()).getIntArray("u"));

    te.unlink(LIGHT);
    assertTrue(te.pauseTicking());
    assertFalse(te.writeNBT(new NBTTagCompound()).hasKey("u"));
  }
}
