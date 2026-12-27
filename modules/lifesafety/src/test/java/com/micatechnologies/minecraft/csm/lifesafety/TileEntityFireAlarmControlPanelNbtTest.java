package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class TileEntityFireAlarmControlPanelNbtTest {

  @Test
  void legacyKeysAreMigrated() {
    NBTTagCompound legacy = new NBTTagCompound();
    legacy.setInteger("soundIndex", 5);
    legacy.setBoolean("alarm", true);
    legacy.setBoolean("alarmStorm", false);
    legacy.setBoolean("alarmAnnounced", true);
    legacy.setBoolean("audibleSilence", true);
    legacy.setBoolean("glitchy", false);
    legacy.setString("connectedAppliances", "10 20 30\n40 50 60\n");

    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(legacy);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    // Short keys present
    assertEquals(5, output.getInteger("sIx"));
    assertTrue(output.getBoolean("a"));
    assertFalse(output.getBoolean("aSm"));
    assertTrue(output.getBoolean("aAn"));
    assertTrue(output.getBoolean("aSi"));
    assertFalse(output.getBoolean("gl"));
    assertArrayEquals(new int[] {10, 20, 30, 40, 50, 60}, output.getIntArray("appL"));
    assertFalse(output.hasKey("apps"));

    // Legacy keys absent
    assertFalse(output.hasKey("soundIndex"));
    assertFalse(output.hasKey("alarm"));
    assertFalse(output.hasKey("alarmStorm"));
    assertFalse(output.hasKey("alarmAnnounced"));
    assertFalse(output.hasKey("audibleSilence"));
    assertFalse(output.hasKey("glitchy"));
    assertFalse(output.hasKey("connectedAppliances"));
  }

  @Test
  void shortKeyRoundTrip() {
    NBTTagCompound input = new NBTTagCompound();
    input.setInteger("sIx", 11);
    input.setBoolean("a", true);
    input.setBoolean("aSm", true);
    input.setBoolean("aAn", false);
    input.setBoolean("aSi", false);
    input.setBoolean("gl", true);
    input.setString("apps", "1 2 3\n4 5 6\n7 8 9\n");

    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(input);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertEquals(11, output.getInteger("sIx"));
    assertTrue(output.getBoolean("a"));
    assertTrue(output.getBoolean("aSm"));
    assertFalse(output.getBoolean("aAn"));
    assertFalse(output.getBoolean("aSi"));
    assertTrue(output.getBoolean("gl"));

    assertArrayEquals(new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9}, output.getIntArray("appL"));

    TileEntityFireAlarmControlPanel again = new TileEntityFireAlarmControlPanel();
    again.readNBT(output);
    assertArrayEquals(output.getIntArray("appL"),
        again.writeNBT(new NBTTagCompound()).getIntArray("appL"));
  }

  @Test
  void appliancesThatAreNotPositionsAreSkipped() {
    NBTTagCompound input = new NBTTagCompound();
    input.setString("apps", "1 2 3\nx y z\n4 5\n99999999999 1 1\n4 5 6\n");
    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(input);
    assertArrayEquals(new int[] {1, 2, 3, 4, 5, 6},
        te.writeNBT(new NBTTagCompound()).getIntArray("appL"));
  }

  /** A build script writes the text onto a panel that already has the newer list. */
  @Test
  void appliancesWrittenAsTextReplaceTheList() {
    NBTTagCompound input = new NBTTagCompound();
    input.setIntArray("appL", new int[] {1, 1, 1});
    input.setString("apps", "2 2 2\n");
    input.setIntArray("appsList", new int[] {3, 3, 3});
    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(input);
    assertArrayEquals(new int[] {2, 2, 2, 3, 3, 3},
        te.writeNBT(new NBTTagCompound()).getIntArray("appL"));
  }

  @Test
  void aPanelTakesOnlySoManyAppliancesButKeepsWhatItWasSavedWith() {
    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    for (int i = 0; i < TileEntityFireAlarmControlPanel.MAX_APPLIANCES; i++) {
      assertTrue(te.addLinkedAlarm(new BlockPos(i, 64, 0), i % 9));
    }
    assertTrue(te.isApplianceListFull());
    assertFalse(te.addLinkedAlarm(new BlockPos(-1, 64, 0), 0));
    assertFalse(te.isLinkedAppliance(new BlockPos(-1, 64, 0)));

    int over = TileEntityFireAlarmControlPanel.MAX_APPLIANCES + 10;
    int[] saved = new int[over * 3];
    for (int i = 0; i < over; i++) {
      saved[i * 3] = i;
    }
    NBTTagCompound input = new NBTTagCompound();
    input.setIntArray("appL", saved);
    te.readNBT(input);
    assertArrayEquals(saved, te.writeNBT(new NBTTagCompound()).getIntArray("appL"));
  }

  @Test
  void acknowledgedTroubleIsKept() {
    NBTTagCompound input = new NBTTagCompound();
    input.setInteger("trA", 3);
    input.setIntArray("trP", new int[] {1, 2, 3});
    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(input);
    NBTTagCompound output = te.writeNBT(new NBTTagCompound());
    assertEquals(3, output.getInteger("trA"));
    assertArrayEquals(new int[] {1, 2, 3}, output.getIntArray("trP"));
  }

  @Test
  void emptyCompoundProducesDefaults() {
    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(new NBTTagCompound());

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertEquals(0, output.getInteger("sIx"));
    assertFalse(output.getBoolean("a"));
    assertFalse(output.getBoolean("aSm"));
    assertFalse(output.getBoolean("aAn"));
    assertFalse(output.getBoolean("aSi"));
    assertFalse(output.getBoolean("gl"));
  }

  /**
   * A message index nothing in the game would have stored (written by a script, say) used to be
   * kept as it was, and the alarm tick then threw on every tick it tried to name the message.
   */
  @Test
  void outOfRangeSoundIndexFallsBackToTheFirstMessage() {
    int messages = TileEntityFireAlarmControlPanel.getSoundNames().length;
    for (int stored : new int[]{messages, messages + 1, 255, -1, Integer.MIN_VALUE,
        Integer.MAX_VALUE}) {
      for (String key : new String[]{"sIx", "soundIndex"}) {
        NBTTagCompound input = new NBTTagCompound();
        input.setInteger(key, stored);

        TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
        te.readNBT(input);

        assertEquals(0, te.getSoundIndex(), key + "=" + stored);
        assertEquals("csm:svenew", te.getCurrentSoundResourceName(), key + "=" + stored);
        assertEquals(TileEntityFireAlarmControlPanel.getSoundNames()[0], te.getCurrentSoundName(),
            key + "=" + stored);
        assertEquals(0, te.writeNBT(new NBTTagCompound()).getInteger("sIx"), key + "=" + stored);
      }
    }
  }

  @Test
  void lastSoundIndexIsKept() {
    int last = TileEntityFireAlarmControlPanel.getSoundNames().length - 1;
    NBTTagCompound input = new NBTTagCompound();
    input.setInteger("sIx", last);

    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    te.readNBT(input);

    assertEquals(last, te.getSoundIndex());
    assertEquals("csm:fci_voic_evac_male", te.getCurrentSoundResourceName());
  }

  @Test
  void validSoundIndexCoversBothTables() {
    // The two tables are indexed by the same value; one longer than the other is the same crash.
    int messages = TileEntityFireAlarmControlPanel.getSoundNames().length;
    assertEquals(messages - 1, TileEntityFireAlarmControlPanel.validSoundIndex(messages - 1));
    assertEquals(0, TileEntityFireAlarmControlPanel.validSoundIndex(messages));
    TileEntityFireAlarmControlPanel te = new TileEntityFireAlarmControlPanel();
    for (int i = 0; i < messages; i++) {
      te.setSoundIndex(i);
      assertNotNull(te.getCurrentSoundResourceName());
      assertNotNull(te.getCurrentSoundName());
    }
  }
}
