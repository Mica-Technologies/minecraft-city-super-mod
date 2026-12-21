package com.micatechnologies.minecraft.csm.transit.conveyor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorStartSequence.Action;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorStartSequence.Motion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A whole line of mixed pieces, accumulation zones, the photo-eye's three modes and the
 * emergency stop, worked without a world.
 */
class ConveyorLogisticsTest {

  private static final int S = ConveyorDirs.SOUTH;
  private static final int W = ConveyorDirs.WEST;
  private static final int N = ConveyorDirs.NORTH;
  private static final int E = ConveyorDirs.EAST;

  /** A grid that remembers, in order, which items went into its inventories. */
  static final class Grid extends ConveyorMotionTest.MapGrid {

    final List<BeltItem> received = new ArrayList<>();

    @Override
    public int insert(int x, int y, int z, int face, BeltItem item, int count) {
      int took = super.insert(x, y, z, face, item, count);
      if (took > 0) {
        received.add(item);
      }
      return took;
    }
  }

  private static BeltItem item(double x, double y, double z) {
    ConveyorItemKey k = new ConveyorItemKey("minecraft:stone", 0, Collections.emptySet());
    return new BeltItem(x, y, z, 1, () -> k);
  }

  private static long cellOf(BeltItem it) {
    return BeltItem.pack((int) Math.floor(it.x), (int) Math.floor(it.y),
        (int) Math.floor(it.z));
  }

  /** One tick, each item stepped by the cell it starts the tick in. */
  private static void tick(ConveyorMotionTest.MapGrid grid, List<BeltItem> items) {
    for (BeltItem it : new ArrayList<>(items)) {
      int cx = (int) Math.floor(it.x);
      int cy = (int) Math.floor(it.y);
      int cz = (int) Math.floor(it.z);
      ConveyorCell cell = grid.cellAt(cx, cy, cz);
      if (cell == null) {
        continue;
      }
      if (ConveyorMotion.step(it, grid, cx, cy, cz, cell, true)
          == ConveyorMotion.Outcome.CONSUMED) {
        items.remove(it);
      }
    }
  }

  // ---------------------------------------------------------------------------------------
  // A line of every kind of piece
  // ---------------------------------------------------------------------------------------

  /**
   * Flat, a corner, an incline (both pieces) onto a raised flat, a corner, a decline (both
   * pieces) back down, flat, into a bin: twenty items fed in at the start arrive, all of them,
   * in the order they were fed.
   */
  @Test
  void aMixedLineDeliversEveryItemInOrder() {
    Grid grid = new Grid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(2, 0, 0, ConveyorCell.belt(N, false));                  // corner: east to north
    grid.cell(2, 0, -1, ConveyorType.INCLINE_A.describe(N, false, false, S, null));
    grid.cell(2, 1, -2, ConveyorType.INCLINE_B.describe(N, false, false, S, null));
    grid.cell(2, 1, -3, ConveyorCell.belt(N, false));
    grid.cell(2, 1, -4, ConveyorCell.belt(W, false));                 // corner: north to west
    grid.cell(1, 1, -4, ConveyorType.DECLINE_A.describe(W, false, false, E, null));
    grid.cell(0, 0, -4, ConveyorType.DECLINE_B.describe(W, false, false, E, null));
    grid.cell(-1, 0, -4, ConveyorCell.belt(W, false));
    grid.inventory(-2, 0, -4, 64);

    List<BeltItem> fed = new ArrayList<>();
    List<BeltItem> items = new ArrayList<>();
    for (int t = 0; t < 3000; t++) {
      if (t % 12 == 0 && fed.size() < 20) {
        BeltItem it = item(0.5, 0.5, 0.5);
        fed.add(it);
        items.add(it);
      }
      tick(grid, items);
    }
    assertTrue(items.isEmpty(), "every item reached the bin: " + items.size() + " still out");
    assertEquals(20, grid.held(-2, 0, -4));
    assertEquals(fed, grid.received, "in the order fed");
  }

  /** The same line carries an item up and down again at the right heights. */
  @Test
  void aMixedLineFollowsTheHill() {
    Grid grid = new Grid();
    grid.cell(0, 0, 0, ConveyorCell.belt(N, false));
    grid.cell(0, 0, -1, ConveyorType.INCLINE_A.describe(N, false, false, S, null));
    grid.cell(0, 1, -2, ConveyorType.INCLINE_B.describe(N, false, false, S, null));
    grid.cell(0, 1, -3, ConveyorType.DECLINE_A.describe(N, false, false, S, null));
    grid.cell(0, 0, -4, ConveyorType.DECLINE_B.describe(N, false, false, S, null));
    grid.cell(0, 0, -5, ConveyorCell.belt(N, false));
    grid.solid.add(BeltItem.pack(0, 0, -6));
    BeltItem it = item(0.5, 0.5, 0.5);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    double highest = 0;
    for (int t = 0; t < 400; t++) {
      tick(grid, items);
      highest = Math.max(highest, it.y);
      assertTrue(it.y >= 0.5 - 1e-9, "never below the belt");
    }
    assertEquals(1.5, highest, 1e-9, "over the top of the hump");
    assertEquals(0.5, it.y, 1e-9, "and down again");
    assertTrue(it.z > -5 && it.z <= -5 + ConveyorMotion.SPEED + 1e-9,
        "held at the end, at " + it.z);
  }

  // ---------------------------------------------------------------------------------------
  // Accumulation
  // ---------------------------------------------------------------------------------------

  @Test
  void aZoneHoldsWhileTheZoneAheadIsOccupiedAndAnswersItsOwnRedstone() {
    assertTrue(ConveyorAccumulation.holds(true, ConveyorRedstoneMode.STOP, false));
    assertFalse(ConveyorAccumulation.holds(false, ConveyorRedstoneMode.STOP, false));
    assertTrue(ConveyorAccumulation.holds(false, ConveyorRedstoneMode.STOP, true), "hold all");
    assertFalse(ConveyorAccumulation.holds(true, ConveyorRedstoneMode.ENABLE, true),
        "release all");
    assertTrue(ConveyorAccumulation.holds(true, ConveyorRedstoneMode.ENABLE, false));
    assertTrue(ConveyorAccumulation.holds(true, ConveyorRedstoneMode.REVERSE, true),
        "reverse means nothing to a zone");
  }

  /** A row of zones, each re-described every tick from the occupancy at its start. */
  private static void zoneTick(Grid grid, List<BeltItem> items, int zones, boolean holdAll,
      boolean releaseAll) {
    Set<Long> occupied = new HashSet<>();
    for (BeltItem it : items) {
      occupied.add(cellOf(it));
    }
    for (int x = 0; x < zones; x++) {
      boolean ahead = occupied.contains(BeltItem.pack(x + 1, 0, 0));
      ConveyorRedstoneMode mode = releaseAll ? ConveyorRedstoneMode.ENABLE
          : ConveyorRedstoneMode.STOP;
      boolean holds = ConveyorAccumulation.holds(ahead, mode, holdAll || releaseAll);
      grid.cell(x, 0, 0, new ConveyorCell(ConveyorCell.Kind.FLAT, E, ConveyorCell.BELT, 0,
          false, true, holds, true, null));
    }
    tick(grid, items);
  }

  @Test
  void zonesQueueOneItemEachWithAGapAndReleaseOneAtATime() {
    Grid grid = new Grid();
    int zones = 5;
    grid.solid.add(BeltItem.pack(zones, 0, 0));
    List<BeltItem> items = new ArrayList<>();
    for (int x = 0; x < 3; x++) {
      items.add(item(x + 0.2, 0.5, 0.5));
    }
    for (int t = 0; t < 300; t++) {
      zoneTick(grid, items, zones, false, false);
    }
    // one item a zone, in the last three, each waiting at its zone's end
    Set<Integer> cells = new HashSet<>();
    for (BeltItem it : items) {
      int x = (int) Math.floor(it.x);
      cells.add(x);
      assertTrue(it.x >= x + 1 - ConveyorMotion.SPEED - 1e-9, "at the end of zone " + x);
    }
    assertEquals(new HashSet<>(java.util.Arrays.asList(2, 3, 4)), cells);

    // a bin at the end: the queue empties a zone at a time, the front item first
    grid.solid.clear();
    grid.inventory(zones, 0, 0, 64);
    BeltItem front = items.get(2);
    Map<BeltItem, Integer> movedAt = new HashMap<>();
    double[] last = new double[items.size()];
    for (int i = 0; i < items.size(); i++) {
      last[i] = items.get(i).x;
    }
    List<BeltItem> all = new ArrayList<>(items);
    for (int t = 0; t < 300 && !items.isEmpty(); t++) {
      zoneTick(grid, items, zones, false, false);
      for (int i = 0; i < all.size(); i++) {
        BeltItem it = all.get(i);
        if (!movedAt.containsKey(it)
            && (Math.abs(it.x - last[i]) > 1e-9 || !items.contains(it))) {
          movedAt.put(it, t);
        }
      }
    }
    assertTrue(items.isEmpty());
    assertEquals(3, grid.held(zones, 0, 0));
    assertEquals(front, grid.received.get(0));
    assertTrue(movedAt.get(all.get(1)) > movedAt.get(all.get(2)),
        "the second waits for the first to clear its zone");
    assertTrue(movedAt.get(all.get(0)) > movedAt.get(all.get(1)));
  }

  @Test
  void holdAllStopsEveryZoneAndReleaseAllRunsThemTogether() {
    Grid grid = new Grid();
    int zones = 4;
    grid.inventory(zones, 0, 0, 64);
    List<BeltItem> items = new ArrayList<>();
    for (int x = 0; x < 4; x++) {
      items.add(item(x + 0.2, 0.5, 0.5));
    }
    for (int t = 0; t < 200; t++) {
      zoneTick(grid, items, zones, true, false);
    }
    assertEquals(4, items.size(), "nothing leaves while held");
    assertEquals(0, grid.held(zones, 0, 0));
    for (BeltItem it : items) {
      int x = (int) Math.floor(it.x);
      assertTrue(it.x >= x + 1 - ConveyorMotion.SPEED - 1e-9, "held at the end of its zone");
    }
    // released together: all four reach the bin in the time the last alone would take
    for (int t = 0; t < 80; t++) {
      zoneTick(grid, items, zones, false, true);
    }
    assertTrue(items.isEmpty());
    assertEquals(4, grid.held(zones, 0, 0));
  }

  // ---------------------------------------------------------------------------------------
  // The photo-eye
  // ---------------------------------------------------------------------------------------

  @Test
  void pulseModeGivesOnePulsePerItemEvenWhenSeveralPassAtOnce() {
    PhotoEyeLogic eye = new PhotoEyeLogic();
    eye.setMode(PhotoEyeLogic.Mode.PULSE);
    long t = 1000;
    assertFalse(eye.update(t, false, 7), "items counted before it was watching are not its own");
    int on = 0;
    int rises = 0;
    boolean was = false;
    int entered = 7 + 3;   // three items cross at once
    for (int i = 0; i < 40; i++) {
      t += PhotoEyeLogic.CHECK_EVERY;
      boolean now = eye.update(t, i < 2, entered);
      if (now) {
        on++;
      }
      if (now && !was) {
        rises++;
      }
      was = now;
    }
    assertEquals(3, rises, "a rising edge per item, for a comparator or counter");
    assertEquals(3 * PhotoEyeLogic.PULSE_TICKS / PhotoEyeLogic.CHECK_EVERY, on);
    assertFalse(was, "and quiet after");
  }

  @Test
  void steadyModeFollowsTheBeam() {
    PhotoEyeLogic eye = new PhotoEyeLogic();
    eye.setMode(PhotoEyeLogic.Mode.STEADY);
    assertFalse(eye.update(0, false, 0));
    assertTrue(eye.update(2, true, 1));
    assertTrue(eye.update(4, true, 1));
    assertFalse(eye.update(6, false, 1));
  }

  @Test
  void jamModeSignalsOnlyAfterTheBeamIsBlockedForTheJamTime() {
    PhotoEyeLogic eye = new PhotoEyeLogic();
    eye.setMode(PhotoEyeLogic.Mode.JAM);
    eye.setJamSeconds(3);
    long t = 0;
    assertFalse(eye.update(t, true, 1));
    while (t < 3 * 20 - PhotoEyeLogic.CHECK_EVERY) {
      t += PhotoEyeLogic.CHECK_EVERY;
      assertFalse(eye.update(t, true, 1), "not yet jammed at " + t);
    }
    t += PhotoEyeLogic.CHECK_EVERY;
    assertTrue(eye.update(t, true, 1), "jammed after three seconds blocked");
    assertFalse(eye.update(t + 2, false, 1), "clears with the beam");
    // a break in the blockage starts the count again
    assertFalse(eye.update(t + 4, true, 2));
    assertFalse(eye.update(t + 4 + 50, true, 2));
    assertTrue(eye.update(t + 4 + 60, true, 2));
  }

  @Test
  void jamTimeIsClamped() {
    PhotoEyeLogic eye = new PhotoEyeLogic();
    eye.setJamSeconds(0);
    assertEquals(PhotoEyeLogic.MIN_JAM_SECONDS, eye.getJamSeconds());
    eye.setJamSeconds(1000);
    assertEquals(PhotoEyeLogic.MAX_JAM_SECONDS, eye.getJamSeconds());
  }

  // ---------------------------------------------------------------------------------------
  // The emergency stop
  // ---------------------------------------------------------------------------------------

  @Test
  void aLatchedEmergencyStopStopsTheLineWhateverItsCellsAsk() {
    ConveyorRedstoneMode[] modes = {ConveyorRedstoneMode.ENABLE, ConveyorRedstoneMode.REVERSE};
    boolean[] powered = {true, true};
    assertEquals(Motion.REVERSE, ConveyorRedstoneMode.demand(modes, powered, false));
    assertEquals(Motion.STOPPED, ConveyorRedstoneMode.demand(modes, powered, true));
    assertEquals(Motion.STOPPED,
        ConveyorRedstoneMode.demand(new ConveyorRedstoneMode[0], new boolean[0], true),
        "a line of no modes at all");
  }

  @Test
  void aLineStopsAtOnceWhenLatchedAndWarnsBeforeRestartingWhenReset() {
    final int warn = 80;
    // running; the stop is pressed: it stops at once, with no warning
    Action stop = ConveyorStartSequence.decide(Motion.FORWARD,
        ConveyorRedstoneMode.demand(new ConveyorRedstoneMode[0], new boolean[0], true), null,
        warn, 100);
    assertEquals(Motion.STOPPED, stop.apply);
    assertNull(stop.pending);
    // reset: it does not lurch back into motion, it warns first
    Action reset = ConveyorStartSequence.decide(Motion.STOPPED,
        ConveyorRedstoneMode.demand(new ConveyorRedstoneMode[0], new boolean[0], false), null,
        warn, 200);
    assertNull(reset.apply);
    assertTrue(reset.warn);
    assertEquals(280, reset.pending.due);
  }
}
