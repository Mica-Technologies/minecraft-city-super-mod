package com.micatechnologies.minecraft.csm.hvac;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.hvac.HvacLinks.Claim;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** One device, one thermostat: who keeps a device two thermostats list, and what is saved. */
class HvacLinksTest {

  private static final BlockPos A = new BlockPos(-10, 64, 20);
  private static final BlockPos B = new BlockPos(300, 70, -5);
  private static final BlockPos DEVICE = new BlockPos(4, 5, 6);

  @Test
  void theDevicesOwnerKeepsIt() {
    assertEquals(Claim.OWN, HvacLinks.claim(A, A, true, true));
    assertEquals(Claim.DROP, HvacLinks.claim(B, A, true, true));
  }

  @Test
  void aDeviceNobodyHoldsIsTaken() {
    assertEquals(Claim.TAKE, HvacLinks.claim(A, null, false, false), "linked before owners");
    assertEquals(Claim.TAKE, HvacLinks.claim(A, B, true, false), "its owner is gone");
  }

  @Test
  void anUnloadedOwnerIsNotRobbed() {
    assertEquals(Claim.SKIP, HvacLinks.claim(A, B, false, false));
  }

  @Test
  void unitsAndFansSaveTheirOwner() {
    TileEntityHvacHeater unit = new TileEntityHvacHeater();
    unit.setOwnerPos(A);
    TileEntityHvacHeater unitBack = new TileEntityHvacCooler();
    unitBack.readNBT(unit.writeNBT(new NBTTagCompound()));
    assertEquals(A, unitBack.getOwnerPos());

    TileEntityHvacExhaustFan fan = new TileEntityHvacExhaustFan();
    fan.setOwnerPos(B);
    TileEntityHvacExhaustFan fanBack = new TileEntityHvacExhaustFan();
    fanBack.readNBT(fan.writeNBT(new NBTTagCompound()));
    assertEquals(B, fanBack.getOwnerPos());

    unitBack.readNBT(new TileEntityHvacHeater().writeNBT(new NBTTagCompound()));
    assertNull(unitBack.getOwnerPos(), "a unit saved before it kept an owner");
  }

  @Test
  void unitsAndFansSaveTheirEnergy() {
    AbstractTileEntityHvacPowered[] from = {new TileEntityHvacHeater(),
        new TileEntityHvacExhaustFan()};
    AbstractTileEntityHvacPowered[] to = {new TileEntityHvacHeater(),
        new TileEntityHvacExhaustFan()};
    for (int i = 0; i < from.length; i++) {
      assertEquals(100, from[i].receiveEnergy(250, true));
      assertEquals(0, from[i].getEnergyStored(), "only asked");
      assertEquals(100, from[i].receiveEnergy(250, false), "100 at a time");
      NBTTagCompound saved = from[i].writeNBT(new NBTTagCompound());
      assertEquals(100, saved.getInteger("energy"));
      to[i].readNBT(saved);
      assertEquals(100, to[i].getEnergyStored());
    }
  }

  @Test
  void aPrimaryListsAndForgetsEveryKindOfDevice() {
    TileEntityHvacThermostat t = new TileEntityHvacThermostat();
    assertFalse(t.lists(DEVICE));
    assertTrue(t.linkUnit(DEVICE));
    assertTrue(t.linkExhaustFan(DEVICE.up()));
    assertTrue(t.linkZone(DEVICE.up(2)));
    assertTrue(t.linkVent(DEVICE.up(3), 30));
    for (int i = 0; i < 4; i++) {
      assertTrue(t.lists(DEVICE.up(i)));
      assertTrue(t.removeFromLists(DEVICE.up(i)));
      assertFalse(t.lists(DEVICE.up(i)));
    }
  }

  @Test
  void clientsAreSentCountsNotLists() {
    if (TileEntity.getKey(TileEntityHvacThermostat.class) == null) {
      TileEntity.register("csm:test_hvac_thermostat", TileEntityHvacThermostat.class);
    }
    TileEntityHvacThermostat t = new TileEntityHvacThermostat();
    t.linkUnit(DEVICE);
    t.linkZone(DEVICE.up());
    t.linkVent(DEVICE.up(2), 30);
    t.linkVent(DEVICE.up(3), 30);

    NBTTagCompound sent = t.getUpdateTag();
    assertEquals(2, sent.getInteger("nV"));
    assertEquals(1, sent.getInteger("nZ"));
    for (String list : new String[]{"lV", "lU", "lZ", "lX"}) {
      assertFalse(sent.hasKey(list), list);
    }

    NBTTagCompound saved = t.writeNBT(new NBTTagCompound());
    assertFalse(saved.hasKey("nV"));
    assertFalse(saved.hasKey("nZ"));
    assertEquals(2, saved.getTagList("lV", 10).tagCount());
  }
}
