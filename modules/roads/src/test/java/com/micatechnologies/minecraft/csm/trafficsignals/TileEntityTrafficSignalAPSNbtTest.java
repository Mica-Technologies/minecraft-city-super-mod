package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.*;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalAPSSoundSchemes;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

class TileEntityTrafficSignalAPSNbtTest {

  private static TileEntityTrafficSignalAPS createTestAPS() {
    return new TileEntityTrafficSignalAPS(TrafficSignalAPSSoundSchemes.CAMPBELL);
  }

  @Test
  void legacyKeysAreMigrated() {
    NBTTagCompound legacy = new NBTTagCompound();
    legacy.setInteger("CrosswalkSoundIndex", 2);
    legacy.setLong("CrosswalkSoundLastPlayTime", 5000L);
    legacy.setLong("CrosswalkLastPressTime", 3000L);
    legacy.setInteger("CrosswalkArrowOrientation", 1);

    TileEntityTrafficSignalAPS te = createTestAPS();
    te.readNBT(legacy);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertEquals(2, output.getInteger("cwSi"));
    assertEquals(5000L, output.getLong("cwSL"));
    assertEquals(3000L, output.getLong("cwPr"));
    assertEquals(1, output.getInteger("cwAo"));

    assertFalse(output.hasKey("CrosswalkSoundIndex"));
    assertFalse(output.hasKey("CrosswalkSoundLastPlayTime"));
    assertFalse(output.hasKey("CrosswalkLastPressTime"));
    assertFalse(output.hasKey("CrosswalkArrowOrientation"));
  }

  @Test
  void shortKeyRoundTrip() {
    NBTTagCompound input = new NBTTagCompound();
    input.setInteger("cwSi", 1);
    input.setLong("cwSL", 10000L);
    input.setLong("cwPr", 8000L);
    input.setInteger("cwAo", 3);

    TileEntityTrafficSignalAPS te = createTestAPS();
    te.readNBT(input);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertEquals(1, output.getInteger("cwSi"));
    assertEquals(10000L, output.getLong("cwSL"));
    assertEquals(8000L, output.getLong("cwPr"));
    assertEquals(3, output.getInteger("cwAo"));
  }

  @Test
  void streetNameRoundTripsAndIsWrittenOnlyWhenSet() {
    TileEntityTrafficSignalAPS te = createTestAPS();
    assertFalse(te.writeNBT(new NBTTagCompound()).hasKey("cwSn"));
    assertFalse(te.writeNBT(new NBTTagCompound()).hasKey("cwPl"));

    NBTTagCompound input = new NBTTagCompound();
    input.setByte("cwPl", (byte) PushButtonPlate.R10_3G.ordinal());
    input.setString("cwSn", "Maple Drive");
    te.readNBT(input);
    assertEquals(PushButtonPlate.R10_3G, te.getPlate());
    assertEquals("Maple Drive", te.getStreetName());
    assertTrue(te.hasStreetNameToDraw());
    assertTrue(te.shouldRenderInPass(0));
    assertFalse(te.shouldRenderInPass(1));

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());
    assertEquals("Maple Drive", output.getString("cwSn"));
    assertEquals(PushButtonPlate.R10_3G.ordinal(), output.getByte("cwPl"));

    // Reading a compound without the name clears it
    te.readNBT(new NBTTagCompound());
    assertEquals("", te.getStreetName());
    assertFalse(te.writeNBT(new NBTTagCompound()).hasKey("cwSn"));
  }

  @Test
  void onlyANamedStreetNamePlateRenders() {
    TileEntityTrafficSignalAPS te = createTestAPS();
    assertFalse(te.shouldRenderInPass(0));

    NBTTagCompound named = new NBTTagCompound();
    named.setString("cwSn", "Main St");
    te.readNBT(named);
    assertFalse(te.shouldRenderInPass(0), "a name on a plate without a street line");

    NBTTagCompound unnamed = new NBTTagCompound();
    unnamed.setByte("cwPl", (byte) PushButtonPlate.R10_3F.ordinal());
    te.readNBT(unnamed);
    assertFalse(te.shouldRenderInPass(0), "a street-name plate with no name");
  }

  @Test
  void aSavedStreetNameIsCleanedOnRead() {
    NBTTagCompound input = new NBTTagCompound();
    input.setString("cwSn", "  §cRed§r   Road\u0007 ");
    TileEntityTrafficSignalAPS te = createTestAPS();
    te.readNBT(input);
    assertEquals("Red Road", te.getStreetName());
  }

  @Test
  void cleanStreetName() {
    assertEquals("", TileEntityTrafficSignalAPS.cleanStreetName(null));
    assertEquals("", TileEntityTrafficSignalAPS.cleanStreetName("   "));
    assertEquals("Maple Drive", TileEntityTrafficSignalAPS.cleanStreetName(" Maple\tDrive\n"));
    assertEquals("Elm St", TileEntityTrafficSignalAPS.cleanStreetName("§lElm§r St"));
    assertEquals("Oak Ave", TileEntityTrafficSignalAPS.cleanStreetName("Oak\u0000​ Ave"));
    assertEquals("Q", TileEntityTrafficSignalAPS.cleanStreetName("😀Q"));
    String longName = "Martin Luther King Jr Boulevard West";
    String cut = TileEntityTrafficSignalAPS.cleanStreetName(longName);
    assertEquals(TileEntityTrafficSignalAPS.MAX_STREET_NAME_LENGTH, cut.length());
    assertEquals(longName.substring(0, TileEntityTrafficSignalAPS.MAX_STREET_NAME_LENGTH), cut);
    // A cut that lands on a space does not leave it trailing
    String spaced = "abcdefghijklmnopqrstuvw xyz";
    assertEquals("abcdefghijklmnopqrstuvw",
        TileEntityTrafficSignalAPS.cleanStreetName(spaced));
  }

  @Test
  void outOfRangeSoundIndexClampedToMax() {
    NBTTagCompound input = new NBTTagCompound();
    input.setInteger("cwSi", 99);

    TileEntityTrafficSignalAPS te = createTestAPS();
    te.readNBT(input);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertTrue(output.getInteger("cwSi") < TrafficSignalAPSSoundSchemes.CAMPBELL.length,
        "Sound index should be clamped to soundSchemes.length");
  }

  @Test
  void theWalkSoundRepeatsFromWhenItStartedNotFromTheWorldClock() {
    // Started on tick 1003, 80 ticks long: the world clock's own multiple of 80 (1040) is not due.
    assertFalse(TileEntityTrafficSignalAPS.isWalkRepeatDue(1003L, 1003L, 80));
    assertFalse(TileEntityTrafficSignalAPS.isWalkRepeatDue(1040L, 1003L, 80));
    assertTrue(TileEntityTrafficSignalAPS.isWalkRepeatDue(1083L, 1003L, 80));
    assertFalse(TileEntityTrafficSignalAPS.isWalkRepeatDue(1084L, 1003L, 80));
    assertTrue(TileEntityTrafficSignalAPS.isWalkRepeatDue(1163L, 1003L, 80));
    // A sound of no length never repeats.
    assertFalse(TileEntityTrafficSignalAPS.isWalkRepeatDue(1083L, 1003L, 0));
  }
}
