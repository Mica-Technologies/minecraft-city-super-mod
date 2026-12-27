package com.micatechnologies.minecraft.csm.transit.conveyor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorStartSequence.Action;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorStartSequence.Motion;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorStartSequence.Pending;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

/**
 * A line's start, stop and reverse: what its redstone asks for, and the start-up warning that
 * holds it before it moves. Also the filter's matching and its round trip through NBT, which is
 * what a diverter keeps over an unload and a restart.
 */
class ConveyorLineLogicTest {

  private static final int WARN = 80;

  @Test
  void aLineAtRestWithAWarningDeviceWarnsBeforeItStarts() {
    Action a = ConveyorStartSequence.decide(Motion.STOPPED, Motion.FORWARD, null, WARN, 100);
    assertNull(a.apply, "nothing moves yet");
    assertTrue(a.warn);
    assertNotNull(a.pending);
    assertEquals(180, a.pending.due);

    Action waiting = ConveyorStartSequence.decide(Motion.STOPPED, Motion.FORWARD, a.pending,
        WARN, 150);
    assertNull(waiting.apply);
    assertFalse(waiting.warn, "the warning is not restarted");
    assertEquals(a.pending, waiting.pending);

    Action go = ConveyorStartSequence.decide(Motion.STOPPED, Motion.FORWARD, a.pending, WARN,
        180);
    assertEquals(Motion.FORWARD, go.apply);
    assertNull(go.pending);
  }

  @Test
  void withoutAWarningDeviceALineStartsAtOnce() {
    Action a = ConveyorStartSequence.decide(Motion.STOPPED, Motion.FORWARD, null, 0, 100);
    assertEquals(Motion.FORWARD, a.apply);
    assertFalse(a.warn);
  }

  @Test
  void stoppingIsImmediateAndCancelsAStartUnderWay() {
    Pending p = new Pending(Motion.FORWARD, 200);
    Action a = ConveyorStartSequence.decide(Motion.STOPPED, Motion.STOPPED, p, WARN, 120);
    assertNull(a.apply);
    assertNull(a.pending);
    Action b = ConveyorStartSequence.decide(Motion.FORWARD, Motion.STOPPED, null, WARN, 120);
    assertEquals(Motion.STOPPED, b.apply);
  }

  @Test
  void reversingAMovingLineStopsItWarnsAndThenReverses() {
    Action a = ConveyorStartSequence.decide(Motion.FORWARD, Motion.REVERSE, null, WARN, 0);
    assertEquals(Motion.STOPPED, a.apply);
    assertTrue(a.warn);
    assertEquals(Motion.REVERSE, a.pending.target);
    Action b = ConveyorStartSequence.decide(Motion.STOPPED, Motion.REVERSE, a.pending, WARN, WARN);
    assertEquals(Motion.REVERSE, b.apply);
  }

  @Test
  void aChangeOfMindDuringTheWarningStartsANewWarning() {
    Pending forward = new Pending(Motion.FORWARD, 100);
    Action a = ConveyorStartSequence.decide(Motion.STOPPED, Motion.REVERSE, forward, WARN, 50);
    assertTrue(a.warn);
    assertEquals(Motion.REVERSE, a.pending.target);
    assertEquals(130, a.pending.due);
  }

  @Test
  void aCellJoiningAWarningLineWaitsWithIt() {
    Pending p = new Pending(Motion.FORWARD, 100);
    Action a = ConveyorStartSequence.decide(Motion.MIXED, Motion.FORWARD, p, WARN, 50);
    assertEquals(Motion.STOPPED, a.apply);
    assertEquals(p, a.pending);
  }

  @Test
  void aLineAlreadyDoingWhatIsAskedIsLeftAlone() {
    Action a = ConveyorStartSequence.decide(Motion.FORWARD, Motion.FORWARD, null, WARN, 0);
    assertNull(a.apply);
    assertNull(a.pending);
    assertFalse(a.warn);
  }

  @Test
  void redstoneDemand() {
    ConveyorRedstoneMode stop = ConveyorRedstoneMode.STOP;
    ConveyorRedstoneMode enable = ConveyorRedstoneMode.ENABLE;
    ConveyorRedstoneMode reverse = ConveyorRedstoneMode.REVERSE;
    assertEquals(Motion.FORWARD, ConveyorRedstoneMode.demand(
        new ConveyorRedstoneMode[]{stop, stop}, new boolean[]{false, false}));
    assertEquals(Motion.STOPPED, ConveyorRedstoneMode.demand(
        new ConveyorRedstoneMode[]{stop, stop}, new boolean[]{false, true}));
    assertEquals(Motion.STOPPED, ConveyorRedstoneMode.demand(
        new ConveyorRedstoneMode[]{enable, stop}, new boolean[]{false, false}));
    assertEquals(Motion.FORWARD, ConveyorRedstoneMode.demand(
        new ConveyorRedstoneMode[]{enable, stop}, new boolean[]{true, false}));
    assertEquals(Motion.REVERSE, ConveyorRedstoneMode.demand(
        new ConveyorRedstoneMode[]{reverse, stop}, new boolean[]{true, false}));
    assertEquals(Motion.STOPPED, ConveyorRedstoneMode.demand(
        new ConveyorRedstoneMode[]{reverse, stop}, new boolean[]{true, true}),
        "stop wins over reverse");
  }

  @Test
  void aReversedRampRunsDownhillFromItsTop() {
    ConveyorCell up = ConveyorType.INCLINE_A.describe(ConveyorDirs.EAST, false, false,
        ConveyorDirs.WEST, null);
    ConveyorCell back = ConveyorType.INCLINE_A.describe(ConveyorDirs.EAST, false, true,
        ConveyorDirs.WEST, null);
    assertEquals(ConveyorDirs.EAST, up.exit);
    assertEquals(ConveyorDirs.WEST, back.exit);
    assertEquals(up.surfaceAt(1), back.surfaceAt(0), 1e-9);
    assertEquals(up.surfaceAt(0), back.surfaceAt(1), 1e-9);
  }

  @Test
  void aRouterRunBackwardsDoesNotRoute() {
    ConveyorCell c = ConveyorType.SPLITTER.describe(ConveyorDirs.NORTH, false, true,
        ConveyorDirs.SOUTH, new ConveyorRouter.Splitter());
    assertNull(c.router);
    assertEquals(ConveyorDirs.SOUTH, c.exit);
  }

  // ---------------------------------------------------------------------------------------------
  // Filters
  // ---------------------------------------------------------------------------------------------

  private static ConveyorItemKey key(String id, int meta, String... ores) {
    return new ConveyorItemKey(id, meta, new LinkedHashSet<>(Arrays.asList(ores)));
  }

  @Test
  void filterModesMatchByItemOreAndMod() {
    ConveyorFilter.Entry byItem = new ConveyorFilter.Entry(ConveyorFilter.Mode.ITEM,
        key("minecraft:wool", 14));
    ConveyorFilter.Entry anyMeta = new ConveyorFilter.Entry(ConveyorFilter.Mode.ITEM,
        key("minecraft:wool", ConveyorFilter.ANY_META));
    ConveyorFilter.Entry byOre = new ConveyorFilter.Entry(ConveyorFilter.Mode.ORE,
        key("minecraft:iron_ingot", 0, "ingotIron"));
    ConveyorFilter.Entry byMod = new ConveyorFilter.Entry(ConveyorFilter.Mode.MOD,
        key("csm:baggage_box", 0));
    assertTrue(byItem.matches(key("minecraft:wool", 14)));
    assertFalse(byItem.matches(key("minecraft:wool", 1)));
    assertTrue(anyMeta.matches(key("minecraft:wool", 1)));
    assertTrue(byOre.matches(key("othermod:iron_ingot", 0, "ingotIron")));
    assertFalse(byOre.matches(key("othermod:copper_ingot", 0, "ingotCopper")));
    assertTrue(byMod.matches(key("csm:baggage_duffel", 0)));
    assertFalse(byMod.matches(key("minecraft:stone", 0)));
  }

  @Test
  void aFilterKeepsAtMostNineEntries() {
    List<ConveyorFilter.Entry> many = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      many.add(new ConveyorFilter.Entry(ConveyorFilter.Mode.ITEM, key("m:i" + i, 0)));
    }
    ConveyorFilter f = new ConveyorFilter();
    f.set(many);
    assertEquals(ConveyorFilter.MAX_ENTRIES, f.getEntries().size());
  }

  @Test
  void aCarouselAgreesWithALineRunningEitherWay() {
    assertEquals(Motion.REVERSE, ConveyorStartSequence.withOneWay(Motion.REVERSE, true, false));
    assertEquals(Motion.FORWARD, ConveyorStartSequence.withOneWay(Motion.FORWARD, true, false));
    assertEquals(Motion.FORWARD, ConveyorStartSequence.withOneWay(null, true, false));
    assertEquals(Motion.MIXED, ConveyorStartSequence.withOneWay(Motion.STOPPED, true, false));
    assertEquals(Motion.STOPPED, ConveyorStartSequence.withOneWay(Motion.STOPPED, false, true));
    assertEquals(Motion.STOPPED, ConveyorStartSequence.withOneWay(null, false, true));
    assertEquals(Motion.MIXED, ConveyorStartSequence.withOneWay(Motion.REVERSE, false, true));
    assertEquals(Motion.MIXED, ConveyorStartSequence.withOneWay(null, true, true));
    assertEquals(Motion.REVERSE, ConveyorStartSequence.withOneWay(Motion.REVERSE, false, false));
    assertNull(ConveyorStartSequence.withOneWay(null, false, false));

    // a reversed line with a carousel on it is left alone when it is looked at again
    Action a = ConveyorStartSequence.decide(
        ConveyorStartSequence.withOneWay(Motion.REVERSE, true, false), Motion.REVERSE, null,
        WARN, 100);
    assertNull(a.apply);
    assertFalse(a.warn);
  }

  @Test
  void aHalfLoadedLineIsNotStartedOnlyBecauseItLoaded() {
    assertTrue(ConveyorStartSequence.waitsForRest(false, Motion.STOPPED, Motion.FORWARD, null));
    assertTrue(ConveyorStartSequence.waitsForRest(false, Motion.REVERSE, Motion.FORWARD, null));
    assertFalse(ConveyorStartSequence.waitsForRest(true, Motion.STOPPED, Motion.FORWARD, null),
        "all of it is there: its redstone can be trusted");
    assertFalse(ConveyorStartSequence.waitsForRest(false, Motion.FORWARD, Motion.STOPPED, null),
        "stopping never waits");
    assertFalse(ConveyorStartSequence.waitsForRest(false, Motion.STOPPED, Motion.FORWARD,
        new Pending(Motion.FORWARD, 200)), "a start already warning goes on");
  }

  @Test
  void aFilterSurvivesSavingAndLoading() {
    ConveyorFilter f = new ConveyorFilter();
    List<ConveyorFilter.Entry> entries = new ArrayList<>();
    entries.add(new ConveyorFilter.Entry(ConveyorFilter.Mode.ITEM,
        key("minecraft:wool", ConveyorFilter.ANY_META)));
    entries.add(new ConveyorFilter.Entry(ConveyorFilter.Mode.ORE,
        key("minecraft:iron_ingot", 0, "ingotIron")));
    entries.add(new ConveyorFilter.Entry(ConveyorFilter.Mode.MOD, key("csm:baggage_box", 0)));
    f.set(entries);
    NBTTagCompound tag = new NBTTagCompound();
    f.write(tag, "fl");
    ConveyorFilter g = new ConveyorFilter();
    g.read(tag, "fl");
    assertEquals(3, g.getEntries().size());
    assertTrue(g.matches(key("minecraft:wool", 7)));
    assertTrue(g.matches(key("x:y", 0, "ingotIron")));
    assertTrue(g.matches(key("csm:anything", 0)));
    assertFalse(g.matches(key("minecraft:stone", 0)));
  }

  @Test
  void anEmptyFilterMatchesNothing() {
    ConveyorFilter f = new ConveyorFilter();
    f.set(Collections.emptyList());
    assertFalse(f.matches(key("minecraft:stone", 0)));
  }
}
