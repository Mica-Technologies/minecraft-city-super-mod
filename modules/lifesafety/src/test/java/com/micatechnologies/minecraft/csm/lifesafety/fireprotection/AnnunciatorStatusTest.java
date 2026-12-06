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
    AnnunciatorStatus.Event e = s.events(n -> "").get(0);
    assertEquals("TROUBLE", e.line(0));
    assertEquals("COMMUNICATION FAULT", e.line(1));
    assertEquals("NO PANEL AT 1,2,3", e.line(2));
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

  /** A linked panel's status, built the way a sync packet carries it. */
  private static AnnunciatorStatus linked(int flags, BlockPos origin, String originName,
      int appliances, BlockPos... missingAppliances) {
    NBTTagCompound tag = new NBTTagCompound();
    tag.setByte("lk", (byte) AnnunciatorStatus.LINK_OK);
    tag.setIntArray("pp", new int[] {0, 64, 0});
    tag.setInteger("f", flags);
    if (origin != null) {
      tag.setIntArray("op", new int[] {origin.getX(), origin.getY(), origin.getZ()});
      tag.setString("on", originName);
    }
    tag.setInteger("na", appliances);
    tag.setInteger("ni", 2);
    if (missingAppliances.length > 0) {
      int[] flat = new int[missingAppliances.length * 3];
      for (int i = 0; i < missingAppliances.length; i++) {
        flat[i * 3] = missingAppliances[i].getX();
        flat[i * 3 + 1] = missingAppliances[i].getY();
        flat[i * 3 + 2] = missingAppliances[i].getZ();
      }
      tag.setInteger("mac", missingAppliances.length);
      tag.setIntArray("ma", flat);
    }
    return AnnunciatorStatus.fromNbt(tag);
  }

  /** Every line within 20 columns, four of them, the first leaving room for its corner. */
  private static void assertFits(List<AnnunciatorStatus.Event> events, int corner) {
    for (AnnunciatorStatus.Event e : events) {
      for (int row = 0; row < AnnunciatorStatus.LCD_ROWS; row++) {
        String line = e.line(row);
        assertNotNull(line);
        int width = row == 0 ? AnnunciatorStatus.LCD_COLUMNS - corner
            : AnnunciatorStatus.LCD_COLUMNS;
        assertTrue(line.length() <= width, "'" + line + "' is wider than " + width);
      }
    }
  }

  @Test
  void eventLinesFitTheDisplay() {
    AnnunciatorStatus s = AnnunciatorStatus.noPanel(
        new BlockPos(-29999999, 255, -29999999));
    assertFits(s.events(n -> ""), 0);
    AnnunciatorStatus far = linked(1, new BlockPos(-29999999, 255, -29999999), "csm:horn", 0,
        new BlockPos(-29999999, 255, -29999999));
    List<AnnunciatorStatus.Event> events = far.events(
        n -> "A Remarkably Long Device Name For The Display");
    String counter = AnnunciatorStatus.counter(events.size(), events.size());
    assertFits(events, counter.length() + 1);
  }

  @Test
  void systemNormalLeavesRoomForTheClock() {
    AnnunciatorStatus s = linked(0, null, "", 5);
    assertTrue(s.isNormal());
    List<AnnunciatorStatus.Event> events = s.events(n -> "");
    assertEquals(1, events.size());
    AnnunciatorStatus.Event e = events.get(0);
    assertEquals("SYSTEM NORMAL", e.line(0));
    assertEquals("CSM 4100", e.line(1));
    assertEquals("5 APPLIANCES", e.line(2));
    assertEquals("2 INITIATING", e.line(3));
    assertFits(events, AnnunciatorStatus.CLOCK_COLUMNS + 1);
    assertEquals("12:00P", TileEntityRemoteAnnunciatorRenderer.clock(6 * 60));
  }

  @Test
  void fireAlarmShowsTheCounterPositionAndDevice() {
    AnnunciatorStatus s = linked(1, new BlockPos(120, 64, -340), "csm:horn", 0,
        new BlockPos(1, 2, 3));
    List<AnnunciatorStatus.Event> events = s.events(n -> "Horn Strobe");
    assertEquals(3, events.size());
    assertEquals("1/3", AnnunciatorStatus.counter(1, events.size()));
    AnnunciatorStatus.Event alarm = events.get(0);
    assertEquals(AnnunciatorStatus.Event.ALARM, alarm.kind);
    assertEquals("FIRE ALARM", alarm.line(0));
    assertEquals("120,64,-340", alarm.line(1));
    assertEquals("HORN STROBE", alarm.line(2));
    assertEquals("", alarm.line(3));

    AnnunciatorStatus.Event missing = events.get(1);
    assertEquals("TROUBLE", missing.line(0));
    assertEquals("MISSING APPLIANCE", missing.line(1));
    assertEquals("AT 1,2,3", missing.line(2));

    AnnunciatorStatus.Event none = events.get(2);
    assertEquals("NO APPLIANCES LINKED", none.line(1));
    assertEquals("LINK HORNS AND", none.line(2));
    assertEquals("STROBES TO THE PANEL", none.line(3));
    assertFits(events, 4);
  }

  @Test
  void drillFitsBesideItsCounter() {
    // alarm, acknowledged, drill
    AnnunciatorStatus s = linked(1 | 2 | 8, null, "", 3);
    List<AnnunciatorStatus.Event> events = s.events(n -> "");
    assertEquals(2, events.size());
    assertEquals("EVACUATION DRILL", events.get(0).line(0));
    assertEquals("STARTED AT THE PANEL", events.get(0).line(1));
    assertEquals("ALARM", events.get(1).line(0));
    assertEquals("ACKNOWLEDGED", events.get(1).line(1));
    assertFits(events, 4);
  }

  @Test
  void unlinkedWrapsAtWords() {
    AnnunciatorStatus.Event quiet = AnnunciatorStatus.unlinked(false).events(n -> "").get(0);
    assertEquals("NOT LINKED TO A", quiet.line(0));
    assertEquals("PANEL", quiet.line(1));
    assertEquals("LINK WITH THE FIRE", quiet.line(2));
    assertEquals("ALARM LINKER", quiet.line(3));

    AnnunciatorStatus.Event alarm = AnnunciatorStatus.unlinked(true).events(n -> "").get(0);
    assertEquals("FIRE ALARM SOUNDING", alarm.line(2));
    assertEquals("NEARBY", alarm.line(3));
  }

  @Test
  void supervisoryAndSilencedWrap() {
    // alarm, silenced, storm
    AnnunciatorStatus s = linked(1 | 4 | 32, null, "", 3);
    List<AnnunciatorStatus.Event> events = s.events(n -> "");
    AnnunciatorStatus.Event sup = events.get(1);
    assertEquals(AnnunciatorStatus.Event.SUPERVISORY, sup.kind);
    assertEquals("SUPERVISORY", sup.line(0));
    assertEquals("STORM WARNING", sup.line(1));
    assertEquals("STORM MESSAGE ON THE", sup.line(2));
    assertEquals("SPEAKERS", sup.line(3));
    AnnunciatorStatus.Event silenced = events.get(2);
    assertEquals("SIGNALS SILENCED", silenced.line(0));
    assertEquals("STROBES STILL", silenced.line(1));
    assertEquals("FLASHING", silenced.line(2));
  }

  @Test
  void layoutBreaksCoordinatesAfterACommaAndCutsOnlyWhatOverflows() {
    String[] rows = AnnunciatorStatus.layout(0, "NO PANEL AT -29999999,255,-29999999");
    assertEquals("NO PANEL AT", rows[0]);
    assertEquals("-29999999,255,", rows[1]);
    assertEquals("-29999999", rows[2]);
    assertEquals("", rows[3]);

    String[] cut = AnnunciatorStatus.layout(0, "ABCDEFGHIJKLMNOPQRSTUVWXYZ");
    assertEquals("ABCDEFGHIJKLMNOPQRST", cut[0]);
    assertEquals("UVWXYZ", cut[1]);

    String[] over = AnnunciatorStatus.layout(4, "ONE", "TWO", "THREE", "FOUR", "FIVE");
    assertEquals(AnnunciatorStatus.LCD_ROWS, over.length);
    assertEquals("FOUR", over[3]);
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
