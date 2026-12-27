package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficTimeOfDaySchedule;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class LaneControlGroupTest {

  @Test
  void anOpenLaneIsOneTrafficMayUse() {
    // This is what decides whether a change gets a clearance interval, so the two sets have to
    // be right: closing an open lane warns the drivers in it, opening a closed one does not.
    assertTrue(LaneControlGroup.isOpen(LaneControlSignalType.GREEN_ARROW));
    assertTrue(LaneControlGroup.isOpen(LaneControlSignalType.SHARED_TURN));
    assertTrue(LaneControlGroup.isOpen(LaneControlSignalType.TURN));

    assertFalse(LaneControlGroup.isOpen(LaneControlSignalType.RED_X));
    assertFalse(LaneControlGroup.isOpen(LaneControlSignalType.YELLOW_X));
    assertFalse(LaneControlGroup.isOpen(LaneControlSignalType.OFF));
    assertFalse(LaneControlGroup.isOpen(LaneControlSignalType.YELLOW_LEFT_ARROW));
    assertFalse(LaneControlGroup.isOpen(LaneControlSignalType.YELLOW_RIGHT_ARROW));
  }

  @Test
  void aGroupStartsDarkInEverySlot() {
    // A freshly added group must not open a lane it was never configured to open.
    LaneControlGroup group = new LaneControlGroup();
    for (int slot = 0; slot < TrafficTimeOfDaySchedule.SLOT_COUNT; slot++) {
      assertEquals(LaneControlSignalType.OFF, group.getAspect(slot), "slot " + slot);
    }
  }

  @Test
  void aSignalCannotBeAddedToTheSameGroupTwice() {
    // Every push walks the list, so a duplicate would be written twice for no reason.
    LaneControlGroup group = new LaneControlGroup();
    assertTrue(group.addSignal(new BlockPos(1, 2, 3)));
    assertFalse(group.addSignal(new BlockPos(1, 2, 3)));
    assertEquals(1, group.getSignals().size());
  }

  @Test
  void anOutOfRangeSlotIsClampedRatherThanThrowing() {
    // Slot indices arrive from NBT and from configuration packets.
    LaneControlGroup group = new LaneControlGroup();
    group.setAspect(-3, LaneControlSignalType.GREEN_ARROW);
    assertEquals(LaneControlSignalType.GREEN_ARROW, group.getAspect(0));
    group.setAspect(99, LaneControlSignalType.RED_X);
    assertEquals(LaneControlSignalType.RED_X,
        group.getAspect(TrafficTimeOfDaySchedule.SLOT_COUNT - 1));
  }

  @Test
  void clearanceCannotBeNegative() {
    // The GUI steps it down, and a negative would mean a clearance that had already expired
    // before it started -- a lane closing with no warning at all.
    LaneControlGroup group = new LaneControlGroup();
    group.setClearanceTicks(-100L);
    assertEquals(0L, group.getClearanceTicks());
  }

  @Test
  void clearanceHasALongestValueHoweverItArrives() {
    LaneControlGroup group = new LaneControlGroup();
    group.setClearanceTicks(Integer.MAX_VALUE * 20L);
    assertEquals(LaneControlGroup.MAX_CLEARANCE, group.getClearanceTicks());

    NBTTagCompound saved = group.toNBT();
    saved.setLong("cl", Long.MAX_VALUE);
    assertEquals(LaneControlGroup.MAX_CLEARANCE,
        LaneControlGroup.fromNBT(saved).getClearanceTicks());
  }

  @Test
  void aControllerStopsAddingGroupsButKeepsTheOnesItWasSavedWith() {
    TileEntityLaneControlController controller = new TileEntityLaneControlController();
    for (int i = 0; i < TileEntityLaneControlController.MAX_GROUPS; i++) {
      assertNotNull(controller.addGroup());
    }
    assertNull(controller.addGroup());
    assertEquals(TileEntityLaneControlController.MAX_GROUPS, controller.getGroups().size());

    NBTTagCompound saved = controller.writeNBT(new NBTTagCompound());
    saved.getTagList("grp", 10).appendTag(new LaneControlGroup().toNBT());
    TileEntityLaneControlController loaded = new TileEntityLaneControlController();
    loaded.readNBT(saved);
    assertEquals(TileEntityLaneControlController.MAX_GROUPS + 1, loaded.getGroups().size());
  }

  @Test
  void cyclingAnAspectWrapsAllTheWayRound() {
    LaneControlGroup group = new LaneControlGroup();
    LaneControlSignalType first = group.getAspect(0);
    for (int i = 0; i < LaneControlSignalType.values().length; i++) {
      group.cycleAspect(0);
    }
    assertEquals(first, group.getAspect(0));
  }

  @Test
  void nbtRoundTripsSignalsAspectsAndClearance() {
    LaneControlGroup group = new LaneControlGroup();
    group.addSignal(new BlockPos(10, 64, -20));
    group.addSignal(new BlockPos(11, 64, -20));
    group.setAspect(TrafficTimeOfDaySchedule.SLOT_AM_PEAK, LaneControlSignalType.GREEN_ARROW);
    group.setAspect(TrafficTimeOfDaySchedule.SLOT_PM_PEAK, LaneControlSignalType.RED_X);
    group.setClearanceTicks(100L);

    LaneControlGroup restored = LaneControlGroup.fromNBT(group.toNBT());
    assertEquals(2, restored.getSignals().size());
    assertTrue(restored.getSignals().contains(new BlockPos(10, 64, -20)));
    assertTrue(restored.getSignals().contains(new BlockPos(11, 64, -20)));
    assertEquals(LaneControlSignalType.GREEN_ARROW,
        restored.getAspect(TrafficTimeOfDaySchedule.SLOT_AM_PEAK));
    assertEquals(LaneControlSignalType.RED_X,
        restored.getAspect(TrafficTimeOfDaySchedule.SLOT_PM_PEAK));
    assertEquals(100L, restored.getClearanceTicks());
  }

  @Test
  void anEmptyCompoundProducesAUsableGroup() {
    LaneControlGroup restored = LaneControlGroup.fromNBT(new NBTTagCompound());
    assertTrue(restored.getSignals().isEmpty());
    assertEquals(LaneControlGroup.DEFAULT_CLEARANCE, restored.getClearanceTicks());
    assertEquals(LaneControlSignalType.OFF, restored.getAspect(0));
  }

  @Test
  void aspectOrdinalsAreAContract() {
    // A placed signal (sT) and a group (as) store the ordinal and the atlas is indexed by it, so
    // a new aspect goes at the end and nothing already placed changes its face.
    LaneControlSignalType[] expected = {
        LaneControlSignalType.GREEN_ARROW, LaneControlSignalType.OFF,
        LaneControlSignalType.RED_X, LaneControlSignalType.SHARED_TURN,
        LaneControlSignalType.TURN, LaneControlSignalType.YELLOW_LEFT_ARROW,
        LaneControlSignalType.YELLOW_RIGHT_ARROW, LaneControlSignalType.YELLOW_X,
        LaneControlSignalType.BUS_ONLY, LaneControlSignalType.DIAMOND,
        LaneControlSignalType.BUS,
    };
    for (int ordinal = 0; ordinal < expected.length; ordinal++) {
      assertEquals(expected[ordinal], LaneControlSignalType.fromNBT(ordinal), "ordinal " + ordinal);
    }
  }

  @Test
  void everyAspectHasItsOwnAtlasTile() {
    java.util.Set<String> seen = new java.util.HashSet<>();
    for (LaneControlSignalType type : LaneControlSignalType.values()) {
      float[] uv = LaneControlSignalTextureMap.getAtlasUV(type);
      assertTrue(uv[0] >= 0f && uv[1] >= 0f && uv[2] <= 1f && uv[3] <= 1f,
          type + " falls off the atlas");
      assertTrue(seen.add(uv[0] + "," + uv[1]), type + " shares a tile");
    }
  }

  @Test
  void thePreferentialLegendsAreNotOpenToGeneralTraffic() {
    for (LaneControlSignalType type : new LaneControlSignalType[] {
        LaneControlSignalType.BUS_ONLY, LaneControlSignalType.DIAMOND,
        LaneControlSignalType.BUS}) {
      assertTrue(LaneControlGroup.isPreferential(type), type.toString());
      assertFalse(LaneControlGroup.isOpen(type), type.toString());
    }
    assertFalse(LaneControlGroup.isPreferential(LaneControlSignalType.GREEN_ARROW));
    assertFalse(LaneControlGroup.isPreferential(LaneControlSignalType.RED_X));
  }

  @Test
  void generalTrafficIsWarnedBeforeTheLaneGoesToBuses() {
    // The part-time bus lane: open off-peak, buses only in the peak.
    assertTrue(LaneControlGroup.needsClearance(
        LaneControlSignalType.GREEN_ARROW, LaneControlSignalType.BUS_ONLY));
    // Handing it back turns nobody out.
    assertFalse(LaneControlGroup.needsClearance(
        LaneControlSignalType.BUS_ONLY, LaneControlSignalType.GREEN_ARROW));
    // One preferential legend to another is the same lane.
    assertFalse(LaneControlGroup.needsClearance(
        LaneControlSignalType.BUS_ONLY, LaneControlSignalType.DIAMOND));
  }

  @Test
  void aBusLaneIsWarnedBeforeItCloses() {
    assertTrue(LaneControlGroup.needsClearance(
        LaneControlSignalType.BUS, LaneControlSignalType.RED_X));
    assertTrue(LaneControlGroup.needsClearance(
        LaneControlSignalType.DIAMOND, LaneControlSignalType.OFF));
    // The warning itself is not warned about.
    assertFalse(LaneControlGroup.needsClearance(
        LaneControlSignalType.BUS_ONLY, LaneControlSignalType.YELLOW_X));
  }

  @Test
  void theOlderClearanceRuleIsUnchanged() {
    // Leaving an open aspect always warned, whatever came next; leaving a closed one never did.
    for (LaneControlSignalType target : LaneControlSignalType.values()) {
      if (target != LaneControlSignalType.GREEN_ARROW) {
        assertTrue(LaneControlGroup.needsClearance(LaneControlSignalType.GREEN_ARROW, target),
            "green arrow to " + target);
      }
      assertFalse(LaneControlGroup.needsClearance(LaneControlSignalType.RED_X, target),
          "red X to " + target);
      assertFalse(LaneControlGroup.needsClearance(LaneControlSignalType.YELLOW_X, target),
          "yellow X to " + target);
      assertFalse(LaneControlGroup.needsClearance(null, target), "first push of " + target);
    }
    assertFalse(LaneControlGroup.needsClearance(
        LaneControlSignalType.GREEN_ARROW, LaneControlSignalType.GREEN_ARROW));
  }
}
