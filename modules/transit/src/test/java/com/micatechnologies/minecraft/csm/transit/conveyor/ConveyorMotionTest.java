package com.micatechnologies.minecraft.csm.transit.conveyor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/**
 * Items on belts, worked through {@link ConveyorMotion} against a grid held in a map: they go
 * the way the belts go, climb inclines, wait at ends, go into inventories only as far as there
 * is room, and are never made or lost. The loop here owns each item by the cell its position was
 * in at the start of the tick, as {@code ConveyorTransport} does by {@code prevPos}.
 */
class ConveyorMotionTest {

  private static final int S = ConveyorDirs.SOUTH;
  private static final int W = ConveyorDirs.WEST;
  private static final int N = ConveyorDirs.NORTH;
  private static final int E = ConveyorDirs.EAST;

  /** A grid of cells, solid blocks and inventories with a capacity each. */
  static class MapGrid implements ConveyorGrid {

    final Map<Long, ConveyorCell> cells = new HashMap<>();
    final Set<Long> solid = new HashSet<>();
    final Map<Long, int[]> inventories = new HashMap<>();   // {room, held}

    void cell(int x, int y, int z, ConveyorCell c) {
      cells.put(BeltItem.pack(x, y, z), c);
    }

    void inventory(int x, int y, int z, int room) {
      inventories.put(BeltItem.pack(x, y, z), new int[]{room, 0});
    }

    int held(int x, int y, int z) {
      return inventories.get(BeltItem.pack(x, y, z))[1];
    }

    @Override
    public ConveyorCell cellAt(int x, int y, int z) {
      return cells.get(BeltItem.pack(x, y, z));
    }

    @Override
    public Beyond beyond(int x, int y, int z, int travel, double height) {
      long k = BeltItem.pack(x, y, z);
      if (inventories.containsKey(k)) {
        return Beyond.INVENTORY;
      }
      return solid.contains(k) ? Beyond.SOLID : Beyond.OPEN;
    }

    @Override
    public int insert(int x, int y, int z, int face, BeltItem item, int count) {
      int[] inv = inventories.get(BeltItem.pack(x, y, z));
      int took = Math.min(count, inv[0] - inv[1]);
      inv[1] += took;
      return took;
    }
  }

  private static Supplier<ConveyorItemKey> key(String id) {
    ConveyorItemKey k = new ConveyorItemKey(id, 0, Collections.emptySet());
    return () -> k;
  }

  private static BeltItem item(double x, double y, double z, int count) {
    return new BeltItem(x, y, z, count, key("minecraft:stone"));
  }

  /** One tick for every item: each stepped once, by the cell it starts the tick in. */
  private static Map<BeltItem, ConveyorMotion.Outcome> tick(MapGrid grid, List<BeltItem> items) {
    Map<BeltItem, ConveyorMotion.Outcome> out = new HashMap<>();
    for (BeltItem it : new ArrayList<>(items)) {
      int cx = (int) Math.floor(it.x);
      int cy = (int) Math.floor(it.y);
      int cz = (int) Math.floor(it.z);
      ConveyorCell cell = grid.cellAt(cx, cy, cz);
      if (cell == null) {
        out.put(it, ConveyorMotion.Outcome.IGNORED);
        continue;
      }
      ConveyorMotion.Outcome o = ConveyorMotion.step(it, grid, cx, cy, cz, cell, true);
      out.put(it, o);
      if (o == ConveyorMotion.Outcome.CONSUMED) {
        items.remove(it);
      }
    }
    return out;
  }

  /**
   * Waiting at the far edge of cell {@code cell} (measured along the way it ran): at the edge, or
   * against a block there, its box's reach short of it.
   */
  private static void assertHeldAtEnd(int cell, double along) {
    double from = cell + 1 - BeltItem.ITEM_HALF - ConveyorMotion.END_GAP - ConveyorMotion.SPEED;
    assertTrue(along >= from - 1e-9 && along < cell + 1,
        "held at the end of cell " + cell + ", not at " + along);
  }

  @Test
  void anItemRidesAStraightBeltToItsEndAndWaitsThere() {
    MapGrid grid = new MapGrid();
    for (int x = 0; x < 5; x++) {
      grid.cell(x, 0, 0, ConveyorCell.belt(E, false));
    }
    grid.solid.add(BeltItem.pack(5, 0, 0));
    BeltItem it = item(0.5, 0.5, 0.5, 3);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 200; t++) {
      tick(grid, items);
    }
    assertHeldAtEnd(4, it.x);
    assertEquals(0.5, it.z, 1e-9);
    assertEquals(0.5, it.y, 1e-9);
    assertEquals(3, it.count);
  }

  @Test
  void theBeltMovesASixteenthATick() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(N, false));
    BeltItem it = item(0.5, 0.5, 0.5, 1);
    assertEquals(ConveyorMotion.Outcome.MOVED,
        ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), true));
    assertEquals(0.5 - ConveyorMotion.SPEED, it.z, 1e-9);
  }

  @Test
  void aStoppedBeltHoldsItsItems() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, true));
    BeltItem it = item(0.3, 0.5, 0.5, 1);
    assertEquals(ConveyorMotion.Outcome.HELD,
        ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), true));
    assertEquals(0.3, it.x, 1e-9);
  }

  @Test
  void anItemFallingFromHighAboveIsLeftToFall() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    BeltItem it = item(0.5, 0.95, 0.5, 1);
    assertEquals(ConveyorMotion.Outcome.IGNORED,
        ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), true));
  }

  @Test
  void aCornerTurnsASideFedItemOntoTheBeltsLine() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));    // feeds east into the corner
    grid.cell(1, 0, 0, ConveyorCell.belt(N, false));    // the corner: exits north
    grid.cell(1, 0, -1, ConveyorCell.belt(N, false));
    grid.solid.add(BeltItem.pack(1, 0, -2));
    BeltItem it = item(0.5, 0.5, 0.5, 1);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 100; t++) {
      tick(grid, items);
    }
    assertEquals(1.5, it.x, 1e-9);
    assertHeldAtEnd(0, -it.z);
  }

  @Test
  void anItemClimbsAnInclineAPairAtATime() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 0, 0, ConveyorType.INCLINE_A.describe(E, false, false, W, null));
    grid.cell(2, 1, 0, ConveyorType.INCLINE_B.describe(E, false, false, W, null));
    grid.cell(3, 1, 0, ConveyorCell.belt(E, false));
    grid.solid.add(BeltItem.pack(4, 1, 0));
    BeltItem it = item(0.5, 0.5, 0.5, 1);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 200; t++) {
      tick(grid, items);
    }
    assertHeldAtEnd(3, it.x);
    assertEquals(1.5, it.y, 1e-9);
  }

  @Test
  void anItemRunsDownADecline() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 1, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 1, 0, ConveyorType.DECLINE_A.describe(E, false, false, W, null));
    grid.cell(2, 0, 0, ConveyorType.DECLINE_B.describe(E, false, false, W, null));
    grid.cell(3, 0, 0, ConveyorCell.belt(E, false));
    grid.solid.add(BeltItem.pack(4, 0, 0));
    BeltItem it = item(0.5, 1.5, 0.5, 1);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 200; t++) {
      tick(grid, items);
    }
    assertHeldAtEnd(3, it.x);
    assertEquals(0.5, it.y, 1e-9);
  }

  @Test
  void aLiftCarriesAnItemUpAndOutForward() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 0, 0, ConveyorType.LIFT_UP.describe(E, false, false, W, null));
    grid.cell(1, 1, 0, ConveyorType.LIFT_UP.describe(E, false, false, W, null));
    grid.cell(1, 2, 0, ConveyorType.LIFT_UP.describe(E, false, false, W, null));
    grid.cell(2, 2, 0, ConveyorCell.belt(E, false));
    grid.solid.add(BeltItem.pack(3, 2, 0));
    BeltItem it = item(0.5, 0.5, 0.5, 1);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 300; t++) {
      tick(grid, items);
    }
    assertHeldAtEnd(2, it.x);
    assertEquals(2.5, it.y, 1e-9);
  }

  @Test
  void anEndStopHoldsItemsAtItsEnd() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorType.END_STOP.describe(E, false, false, W, null));
    BeltItem it = item(0.5, 0.5, 0.5, 1);
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 50; t++) {
      tick(grid, items);
    }
    assertHeldAtEnd(0, it.x);
  }

  @Test
  void anOpenEndDropsTheItem() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    BeltItem it = item(0.97, 0.5, 0.5, 1);
    assertEquals(ConveyorMotion.Outcome.DROPPED,
        ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), true));
    assertTrue(it.x > 1);
  }

  @Test
  void beltsRunningIntoEachOtherHoldRatherThanSwap() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 0, 0, ConveyorCell.belt(W, false));
    BeltItem it = item(0.97, 0.5, 0.5, 1);
    assertEquals(ConveyorMotion.Outcome.HELD,
        ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), true));
    assertTrue(it.x < 1);
  }

  @Test
  void anInventoryTakesOnlyWhatItHasRoomFor() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.inventory(1, 0, 0, 40);
    BeltItem a = item(0.2, 0.5, 0.5, 32);
    BeltItem b = item(0.6, 0.5, 0.5, 32);
    List<BeltItem> items = new ArrayList<>();
    items.add(a);
    items.add(b);
    for (int t = 0; t < 100; t++) {
      tick(grid, items);
    }
    int onBelt = 0;
    for (BeltItem it : items) {
      onBelt += it.count;
    }
    assertEquals(40, grid.held(1, 0, 0));
    assertEquals(64, onBelt + grid.held(1, 0, 0), "items are neither made nor lost");
    assertEquals(1, items.size(), "the first stack went in whole");
  }

  @Test
  void theClientNeverInsertsOrRoutes() {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.inventory(1, 0, 0, 64);
    BeltItem it = item(0.97, 0.5, 0.5, 5);
    assertEquals(ConveyorMotion.Outcome.HELD,
        ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), false));
    assertEquals(5, it.count);
    assertEquals(0, grid.held(1, 0, 0));
  }

  @Test
  void aLoopOfManyItemsKeepsEveryOne() {
    // a 6 x 6 ring with a splitter feeding a side spur back in, run for a long time
    MapGrid grid = new MapGrid();
    for (int i = 0; i < 5; i++) {
      grid.cell(i, 0, 0, ConveyorCell.belt(E, false));
      grid.cell(5, 0, i, ConveyorCell.belt(S, false));
      grid.cell(5 - i, 0, 5, ConveyorCell.belt(W, false));
      grid.cell(0, 0, 5 - i, ConveyorCell.belt(N, false));
    }
    List<BeltItem> items = new ArrayList<>();
    int total = 0;
    for (int i = 0; i < 5; i++) {
      items.add(item(i + 0.5, 0.5, 0.5, i + 1));
      total += i + 1;
    }
    for (int t = 0; t < 5000; t++) {
      Map<BeltItem, ConveyorMotion.Outcome> o = tick(grid, items);
      for (ConveyorMotion.Outcome outcome : o.values()) {
        assertNotEquals(ConveyorMotion.Outcome.DROPPED, outcome);
        assertNotEquals(ConveyorMotion.Outcome.IGNORED, outcome);
      }
    }
    int sum = 0;
    for (BeltItem it : items) {
      sum += it.count;
      assertTrue(grid.cellAt((int) Math.floor(it.x), 0, (int) Math.floor(it.z)) != null,
          "every item is still on the ring");
    }
    assertEquals(total, sum);
  }

  // ---------------------------------------------------------------------------------------------
  // Routing
  // ---------------------------------------------------------------------------------------------

  private static MapGrid junction(ConveyorRouter router) {
    MapGrid grid = new MapGrid();
    grid.cell(0, 0, 0, new ConveyorCell(ConveyorCell.Kind.FLAT, N, ConveyorCell.BELT, 0, false,
        true, false, true, router));
    grid.cell(-1, 0, 0, ConveyorCell.belt(W, false));   // left of north is west
    grid.cell(0, 0, -1, ConveyorCell.belt(N, false));   // straight
    grid.cell(1, 0, 0, ConveyorCell.belt(E, false));    // right
    return grid;
  }

  private static int exitTaken(MapGrid grid, BeltItem it) {
    List<BeltItem> items = new ArrayList<>(Collections.singletonList(it));
    for (int t = 0; t < 40; t++) {
      tick(grid, items);
    }
    int cx = (int) Math.floor(it.x);
    int cz = (int) Math.floor(it.z);
    if (cx < 0) {
      return W;
    }
    if (cx > 0) {
      return E;
    }
    return cz < 0 ? N : ConveyorDirs.NONE;
  }

  @Test
  void theSplitterSendsItemsLeftStraightAndRightInTurn() {
    ConveyorRouter.Splitter splitter = new ConveyorRouter.Splitter();
    MapGrid grid = junction(splitter);
    int[] seen = new int[6];
    for (int i = 0; i < 6; i++) {
      seen[i] = exitTaken(grid, item(0.5, 0.5, 0.9, 1));
    }
    assertEquals(W, seen[0]);
    assertEquals(N, seen[1]);
    assertEquals(E, seen[2]);
    assertEquals(W, seen[3]);
    assertEquals(N, seen[4]);
    assertEquals(E, seen[5]);
  }

  @Test
  void theSplitterSkipsAnExitThatLeadsNowhere() {
    ConveyorRouter.Splitter splitter = new ConveyorRouter.Splitter();
    MapGrid grid = junction(splitter);
    grid.cells.remove(BeltItem.pack(-1, 0, 0));
    for (int i = 0; i < 4; i++) {
      assertNotEquals(W, exitTaken(grid, item(0.5, 0.5, 0.9, 1)));
    }
  }

  @Test
  void theSplitterPicksUpWhereItLeftOffAfterAReload() {
    ConveyorRouter.Splitter first = new ConveyorRouter.Splitter();
    first.route(key("a"), N, d -> true);
    ConveyorRouter.Splitter reloaded = new ConveyorRouter.Splitter();
    reloaded.setNext(first.getNext());
    assertEquals(N, reloaded.route(key("a"), N, d -> true));
  }

  @Test
  void anItemKeepsItsRouteThroughAReload() {
    // routed right, then "saved" and restored into a fresh item mid-cell: it still goes right
    ConveyorRouter.Splitter splitter = new ConveyorRouter.Splitter();
    MapGrid grid = junction(splitter);
    splitter.setNext(2);
    BeltItem it = item(0.5, 0.5, 0.9, 1);
    ConveyorMotion.step(it, grid, 0, 0, 0, grid.cellAt(0, 0, 0), true);
    assertEquals(E, it.routeExit);
    BeltItem restored = item(it.x, it.y, it.z, 1);
    restored.routeCell = it.routeCell;
    restored.routeExit = it.routeExit;
    assertEquals(E, exitTaken(grid, restored));
    assertEquals(0, splitter.getNext(), "the router was asked only once");
  }

  @Test
  void theDiverterSendsMatchesAsideAndTheRestStraightOn() {
    ConveyorRouter.Diverter diverter = new ConveyorRouter.Diverter();
    List<ConveyorFilter.Entry> entries = new ArrayList<>();
    entries.add(new ConveyorFilter.Entry(ConveyorFilter.Mode.ITEM,
        new ConveyorItemKey("csm:baggage_duffel", 0, Collections.emptySet())));
    diverter.getFilter().set(entries);
    diverter.setDivertRight(true);
    MapGrid grid = junction(diverter);
    BeltItem bag = new BeltItem(0.5, 0.5, 0.9, 1, key("csm:baggage_duffel"));
    BeltItem stone = item(0.5, 0.5, 0.9, 1);
    assertEquals(E, exitTaken(grid, bag));
    assertEquals(N, exitTaken(grid, stone));
  }

  @Test
  void aDiverterWhoseSideIsBlockedSendsItsMatchStraightOn() {
    ConveyorRouter.Diverter diverter = new ConveyorRouter.Diverter();
    diverter.getFilter().set(Collections.singletonList(new ConveyorFilter.Entry(
        ConveyorFilter.Mode.MOD, new ConveyorItemKey("csm:x", 0, Collections.emptySet()))));
    MapGrid grid = junction(diverter);
    grid.cells.remove(BeltItem.pack(-1, 0, 0));
    assertEquals(N, exitTaken(grid, new BeltItem(0.5, 0.5, 0.9, 1, key("csm:y"))));
  }

  /**
   * Round a turn, both ways, for each facing and a wide turn: from the middle of the side it
   * comes in at to the middle of the exit edge on a quarter circle about the inner corner, at the
   * belt's speed, never off the circle and never off the belt.
   */
  @Test
  void anItemGoesRoundATurnOnAQuarterCircleAtBeltSpeed() {
    ConveyorType[] turns = {ConveyorType.BELT, ConveyorType.WIDE_INSIDE_CORNER,
        ConveyorType.WIDE_OUTSIDE_CORNER};
    for (ConveyorType type : turns) {
      for (int exit = 0; exit < 4; exit++) {
        for (int feed : new int[]{ConveyorDirs.left(exit), ConveyorDirs.right(exit)}) {
          String what = type + " exit " + exit + " fed from " + feed;
          MapGrid grid = new MapGrid();
          grid.cell(0, 0, 0, type.describe(exit, false, false, ConveyorDirs.opposite(exit), null));
          // in at the middle of the fed side, heading across the cell
          BeltItem it = item(0.5 + 0.5 * ConveyorDirs.dx(feed) - 1e-4 * ConveyorDirs.dx(feed),
              0.5, 0.5 + 0.5 * ConveyorDirs.dz(feed) - 1e-4 * ConveyorDirs.dz(feed), 1);
          // the inner corner: the fed side's middle line meets the exit edge
          double ccx = 0.5 + 0.5 * ConveyorDirs.dx(exit) + 0.5 * ConveyorDirs.dx(feed);
          double ccz = 0.5 + 0.5 * ConveyorDirs.dz(exit) + 0.5 * ConveyorDirs.dz(feed);
          int ticks = 0;
          while (true) {
            double px = it.x;
            double pz = it.z;
            ConveyorMotion.Outcome o = ConveyorMotion.step(it, grid, 0, 0, 0,
                grid.cellAt(0, 0, 0), true);
            ticks++;
            double moved = Math.hypot(it.x - px, it.z - pz);
            assertTrue(moved <= ConveyorMotion.SPEED + 1e-6, what + ": too fast, " + moved);
            if (o == ConveyorMotion.Outcome.DROPPED) {
              break;
            }
            assertEquals(ConveyorMotion.TURN_RADIUS, Math.hypot(it.x - ccx, it.z - ccz), 1e-3,
                what + ": off the turn at tick " + ticks);
            assertTrue(it.x >= 0 && it.x <= 1 && it.z >= 0 && it.z <= 1, what + ": off the belt");
            assertTrue(ticks < 40, what + ": never got round");
          }
          double quarter = Math.PI / 2 * ConveyorMotion.TURN_RADIUS;
          assertTrue(ticks >= quarter / ConveyorMotion.SPEED - 1, what + ": cut the corner");
          // out at the middle of the exit edge, going the exit's way
          double lat = ConveyorMotion.lateral(it.x, it.z, exit);
          assertEquals(0, lat, 1e-3, what + ": not out in the middle");
        }
      }
    }
  }

  /** A grid that counts what is on each cell, as the occupancy index does in a world. */
  private static final class CountingGrid extends MapGrid {

    final ConveyorSensors.Index index = new ConveyorSensors.Index();
    long now;

    @Override
    public int items(int x, int y, int z) {
      return index.items(BeltItem.pack(x, y, z), now);
    }

    @Override
    public boolean backedUp(int x, int y, int z) {
      return index.backedUp(BeltItem.pack(x, y, z), now);
    }

    /** One tick, counting each item where it ends it, as {@code ConveyorTransport} does. */
    void tickCounted(List<BeltItem> items) {
      now++;
      for (BeltItem it : items) {
        int cx = (int) Math.floor(it.x);
        int cy = (int) Math.floor(it.y);
        int cz = (int) Math.floor(it.z);
        ConveyorCell cell = cellAt(cx, cy, cz);
        ConveyorMotion.Outcome o = ConveyorMotion.step(it, this, cx, cy, cz, cell, true);
        long here = BeltItem.pack((int) Math.floor(it.x), (int) Math.floor(it.y),
            (int) Math.floor(it.z));
        index.count(here, now, here != BeltItem.pack(cx, cy, cz),
            o == ConveyorMotion.Outcome.HELD && !cell.stopped);
      }
    }

    int on(List<BeltItem> items, int x, int y, int z) {
      int n = 0;
      for (BeltItem it : items) {
        if (Math.floor(it.x) == x && Math.floor(it.y) == y && Math.floor(it.z) == z) {
          n++;
        }
      }
      return n;
    }
  }

  @Test
  void aBlockedLineQueuesBackInsteadOfPilingUpInItsLastCell() {
    CountingGrid grid = new CountingGrid();
    for (int x = 0; x < 6; x++) {
      grid.cell(x, 0, 0, ConveyorCell.belt(E, false));
    }
    grid.solid.add(BeltItem.pack(6, 0, 0));
    List<BeltItem> items = new ArrayList<>();
    for (int t = 0; t < 2000; t++) {
      if (t % 2 == 0 && t < 80) {
        items.add(item(0.1, 0.5, 0.5, 1));
      }
      grid.tickCounted(items);
      for (int x = 1; x < 6; x++) {
        assertTrue(grid.on(items, x, 0, 0) <= ConveyorMotion.MAX_ITEMS + 1,
            grid.on(items, x, 0, 0) + " items on cell " + x + " at tick " + t);
      }
    }
    assertEquals(40, items.size());
    assertEquals(ConveyorMotion.MAX_ITEMS, grid.on(items, 5, 0, 0));
    assertEquals(ConveyorMotion.MAX_ITEMS, grid.on(items, 4, 0, 0));

    // the way out opens: everything goes on
    grid.solid.clear();
    for (int x = 6; x < 60; x++) {
      grid.cell(x, 0, 0, ConveyorCell.belt(E, false));
    }
    for (int t = 0; t < 400; t++) {
      grid.tickCounted(items);
    }
    for (BeltItem it : items) {
      assertTrue(it.x > 6, "still at " + it.x);
    }
  }

  @Test
  void aThickButMovingStreamIsNeverHeld() {
    CountingGrid grid = new CountingGrid();
    // a loop of four belts, far more on it than wait in one cell
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 0, 0, ConveyorCell.belt(S, false));
    grid.cell(1, 0, 1, ConveyorCell.belt(W, false));
    grid.cell(0, 0, 1, ConveyorCell.belt(N, false));
    List<BeltItem> items = new ArrayList<>();
    for (int i = 0; i < 60; i++) {
      items.add(item(0.2 + i * 0.01, 0.5, 0.5, 1));
    }
    for (int t = 0; t < 500; t++) {
      double[] before = new double[items.size()];
      for (int i = 0; i < before.length; i++) {
        before[i] = items.get(i).x + 10 * items.get(i).z;
      }
      grid.tickCounted(items);
      for (int i = 0; i < before.length; i++) {
        assertNotEquals(before[i], items.get(i).x + 10 * items.get(i).z, "item " + i);
      }
    }
  }

  @Test
  void aBeltWaitsForAGapOnAFullCarouselThatKeepsTurning() {
    CountingGrid grid = new CountingGrid();
    grid.cell(0, 0, 0, ConveyorCell.belt(E, false));
    grid.cell(1, 0, 0, ConveyorCell.carousel(S, false));
    grid.cell(1, 0, 1, ConveyorCell.carousel(E, false));
    grid.cell(2, 0, 1, ConveyorCell.carousel(N, false));
    grid.cell(2, 0, 0, ConveyorCell.carousel(W, false));
    List<BeltItem> items = new ArrayList<>();
    for (int t = 0; t < 3000; t++) {
      if (t % 4 == 0 && grid.on(items, 0, 0, 0) < 20) {
        items.add(item(0.1, 0.5, 0.5, 1));
      }
      grid.tickCounted(items);
    }
    int riding = 0;
    for (BeltItem it : items) {
      if (it.x >= 1) {
        riding++;
        double x = it.x;
        double z = it.z;
        ConveyorCell cell = grid.cellAt((int) Math.floor(x), 0, (int) Math.floor(z));
        BeltItem next = item(x, it.y, z, 1);
        assertEquals(ConveyorMotion.Outcome.MOVED, ConveyorMotion.step(next, grid,
            (int) Math.floor(x), 0, (int) Math.floor(z), cell, true));
      }
    }
    assertTrue(riding > 0 && riding <= 4 * 2 * ConveyorMotion.MAX_ITEMS, riding + " riding");
    assertTrue(grid.on(items, 0, 0, 0) >= ConveyorMotion.MAX_ITEMS, "the rest wait their turn");
  }

  @Test
  void aBlockedLiftQueuesDownItsShaft() {
    CountingGrid grid = new CountingGrid();
    for (int y = 0; y < 3; y++) {
      grid.cell(0, y, 0, new ConveyorCell(ConveyorCell.Kind.LIFT_UP, E, ConveyorCell.BELT, 0,
          false, true, false, false, null));
    }
    grid.solid.add(BeltItem.pack(1, 2, 0));
    List<BeltItem> items = new ArrayList<>();
    for (int t = 0; t < 600; t++) {
      if (t % 4 == 0 && items.size() < 20) {
        items.add(item(0.5, 0.5, 0.5, 1));
      }
      grid.tickCounted(items);
    }
    assertEquals(ConveyorMotion.MAX_ITEMS, grid.on(items, 0, 2, 0));
    assertEquals(ConveyorMotion.MAX_ITEMS, grid.on(items, 0, 1, 0));
    assertEquals(4, grid.on(items, 0, 0, 0));
  }

  @Test
  void aLongRideNeverUsesUpWhatAnAgeCanHold() {
    assertEquals(0, ConveyorTransport.timeLeft((short) 0, 6000));
    assertEquals(0, ConveyorTransport.timeLeft((short) 11999, 17999), "not due yet");
    assertEquals(5000, ConveyorTransport.timeLeft((short) 13000, 18000));
    assertEquals(1, ConveyorTransport.timeLeft((short) 13000, 13000), "never less than a tick");
    assertEquals(0, ConveyorTransport.timeLeft((short) -32768, 6000), "never despawns");
    assertEquals(0, ConveyorTransport.timeLeft((short) -6000, 6000), "set to lie longer");
    // saved at 40000, which a short brings back as -25536
    assertEquals(5500, ConveyorTransport.timeLeft((short) 40000, 45500));
    assertEquals(6000, ConveyorTransport.timeLeft((short) 40000, 200000), "nonsense left over");
  }

  @Test
  void anItemJustOffTheMiddleOfAStraightRunIsNotSentRoundATurn() {
    assertTrue(!ConveyorMotion.onTurn(0.5, 0.01));
    assertTrue(!ConveyorMotion.onTurn(0.3, 0.5));
    assertTrue(ConveyorMotion.onTurn(0.5, 0.5));
    assertTrue(ConveyorMotion.onTurn(0.9, -0.2));
  }
}
