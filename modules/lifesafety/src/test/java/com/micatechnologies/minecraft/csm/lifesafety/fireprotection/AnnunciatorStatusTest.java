package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import static org.junit.jupiter.api.Assertions.*;

import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmPanelConfigAction;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmSensor;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class AnnunciatorStatusTest {

  @Test
  void unlinkedHasNoPowerAndFlashesAlarmNearby() {
    AnnunciatorStatus quiet = AnnunciatorStatus.unlinked(false);
    assertEquals(AnnunciatorStatus.LED_OFF, quiet.powerLed());
    assertEquals(AnnunciatorStatus.LED_OFF, quiet.alarmLed());
    assertFalse(quiet.canOperate());
    assertFalse(quiet.isNormal());

    AnnunciatorStatus alarm = AnnunciatorStatus.unlinked(true);
    assertEquals(AnnunciatorStatus.LED_FLASH, alarm.alarmLed());
    List<AnnunciatorStatus.Event> events = alarm.events(n -> "");
    assertEquals(1, events.size());
    assertEquals(AnnunciatorStatus.Event.ALARM, events.get(0).kind);
  }

  @Test
  void missingPanelIsACommunicationFault() {
    AnnunciatorStatus s = AnnunciatorStatus.noPanel(new BlockPos(1, 2, 3));
    assertEquals(AnnunciatorStatus.LED_ON, s.powerLed());
    assertEquals(AnnunciatorStatus.LED_FLASH, s.troubleLed());
    assertTrue(s.hasTrouble());
    assertFalse(s.canOperate());
    assertTrue(s.events(n -> "").get(0).line2.contains("1,2,3"));
  }

  @Test
  void nbtRoundTripKeepsState() {
    AnnunciatorStatus s = AnnunciatorStatus.noPanel(new BlockPos(-10, 64, 2000));
    AnnunciatorStatus back = AnnunciatorStatus.fromNbt(s.toNbt());
    assertEquals(s.toNbt(), back.toNbt());
    assertEquals(new BlockPos(-10, 64, 2000), back.getPanelPos());
    assertEquals(AnnunciatorStatus.LINK_NO_PANEL, back.getLink());
  }

  @Test
  void hostileCompoundIsBounded() {
    NBTTagCompound tag = new NBTTagCompound();
    tag.setByte("lk", (byte) 99);
    tag.setIntArray("ma", new int[3 * 1000]);
    tag.setInteger("mac", 1000);
    StringBuilder longName = new StringBuilder();
    for (int i = 0; i < 1000; i++) {
      longName.append('x');
    }
    tag.setString("pt", longName.toString());
    AnnunciatorStatus s = AnnunciatorStatus.fromNbt(tag);
    assertEquals(AnnunciatorStatus.LINK_NONE, s.getLink());
    assertTrue(s.getPanelTitle().length() <= 96);
    assertTrue(s.toNbt().getIntArray("ma").length <= 3 * AnnunciatorStatus.MAX_LISTED_MISSING);
  }

  @Test
  void withAlarmClearsAlarmDetailOnReset() {
    AnnunciatorStatus s = AnnunciatorStatus.noPanel(new BlockPos(0, 0, 0)).withAlarm(true);
    assertTrue(s.isAlarm());
    assertFalse(s.withAlarm(false).isAlarm());
  }

  @Test
  void eventLinesFitTheDisplay() {
    AnnunciatorStatus s = AnnunciatorStatus.noPanel(
        new BlockPos(-29999999, 255, -29999999));
    for (AnnunciatorStatus.Event e : s.events(n -> "")) {
      assertTrue(e.line1.length() <= AnnunciatorStatus.LCD_COLUMNS);
      assertTrue(e.line2.length() <= AnnunciatorStatus.LCD_COLUMNS);
    }
  }

  @Test
  void onlyTheAnnunciatorKeysAreAccepted() {
    assertEquals(FireAlarmPanelConfigAction.ACKNOWLEDGE, AnnunciatorKeyPacketHandler.keyAction(
        FireAlarmPanelConfigAction.ACKNOWLEDGE.ordinal()));
    assertNotNull(AnnunciatorKeyPacketHandler.keyAction(
        FireAlarmPanelConfigAction.DRILL.ordinal()));
    assertNull(AnnunciatorKeyPacketHandler.keyAction(
        FireAlarmPanelConfigAction.TOGGLE_GLITCHY.ordinal()));
    assertNull(AnnunciatorKeyPacketHandler.keyAction(
        FireAlarmPanelConfigAction.SET_VOICE_EVAC_SOUND.ordinal()));
    assertNull(AnnunciatorKeyPacketHandler.keyAction(-1));
    assertNull(AnnunciatorKeyPacketHandler.keyAction(1000));
  }

  @Test
  void sensorKeepsTheStatusOnlyWhenSet() {
    TileEntityFireAlarmSensor plain = new TileEntityFireAlarmSensor();
    plain.readNBT(new NBTTagCompound());
    assertFalse(plain.writeNBT(new NBTTagCompound()).hasKey("ann"));

    NBTTagCompound in = new NBTTagCompound();
    in.setTag("ann", AnnunciatorStatus.unlinked(true).toNbt());
    TileEntityFireAlarmSensor te = new TileEntityFireAlarmSensor();
    te.readNBT(in);
    NBTTagCompound out = te.writeNBT(new NBTTagCompound());
    assertEquals(in.getCompoundTag("ann"), out.getCompoundTag("ann"));
  }
}
