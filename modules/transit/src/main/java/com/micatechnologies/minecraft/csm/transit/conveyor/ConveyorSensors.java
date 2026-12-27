package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.World;

/**
 * Which conveyor cells have something on them: the occupancy index photo-eyes and accumulation
 * zones read instead of searching for entities.
 *
 * <p>{@link ConveyorTransport} already handles every item on a belt once a tick; as it does, it
 * marks the cell the item ends the tick in ({@link #mark}), and counts an item crossing into a
 * cell ({@link #entered}). A living entity standing on a belt marks its cell too. A cell is
 * occupied if it was marked this tick or the last, which covers the order entities happen to
 * update in. So the cost is a map write or two per item per tick, and a sensor's question is one
 * map read. Entries not marked for a while are dropped every {@link #PRUNE_EVERY} ticks.</p>
 *
 * <p>It also counts the items on each cell and notes whether one was kept waiting there
 * ({@link #count}), which is how a belt knows that the next cell is full
 * ({@link ConveyorMotion#isFull}).</p>
 *
 * <p>Both sides keep one (per world object): the client steps items the same way, so the
 * accumulation zones it predicts agree with the server's.</p>
 *
 * @since 2026.12
 */
public final class ConveyorSensors {

  static final int PRUNE_EVERY = 200;

  /** One cell's record. */
  static final class Cell {

    long lastTick = Long.MIN_VALUE;
    int entered;
    /** The tick {@link #items} is being counted in. */
    long countTick = Long.MIN_VALUE;
    int items;
    int arrived;
    int itemsBefore;
    boolean waiting;
    boolean waitingBefore;
  }

  /** One world's records. */
  static final class Index {

    final Map<Long, Cell> cells = new HashMap<>();
    long lastPrune;

    void mark(long cell, long now) {
      cells.computeIfAbsent(cell, k -> new Cell()).lastTick = now;
      if (now - lastPrune >= PRUNE_EVERY) {
        lastPrune = now;
        for (Iterator<Cell> it = cells.values().iterator(); it.hasNext(); ) {
          if (now - it.next().lastTick > PRUNE_EVERY) {
            it.remove();
          }
        }
      }
    }

    void entered(long cell, long now) {
      Cell c = cells.computeIfAbsent(cell, k -> new Cell());
      c.lastTick = now;
      c.entered++;
    }

    boolean occupied(long cell, long now) {
      Cell c = cells.get(cell);
      return c != null && now - c.lastTick <= 1;
    }

    /** An item ended the tick on the cell, having just come on to it or been kept waiting. */
    void count(long cell, long now, boolean arrived, boolean waiting) {
      Cell c = cells.computeIfAbsent(cell, k -> new Cell());
      if (c.countTick != now) {
        boolean follows = c.countTick == now - 1;
        c.itemsBefore = follows ? c.items : 0;
        c.waitingBefore = follows && c.waiting;
        c.items = 0;
        c.arrived = 0;
        c.waiting = false;
        c.countTick = now;
      }
      c.items++;
      if (arrived) {
        c.arrived++;
      }
      c.waiting |= waiting;
    }

    /** The items on the cell at the end of the last tick, with those that came on since. */
    int items(long cell, long now) {
      Cell c = cells.get(cell);
      if (c == null) {
        return 0;
      }
      return c.countTick == now ? c.itemsBefore + c.arrived
          : c.countTick == now - 1 ? c.items : 0;
    }

    boolean backedUp(long cell, long now) {
      Cell c = cells.get(cell);
      return c != null && (c.countTick == now ? c.waiting || c.waitingBefore
          : c.countTick == now - 1 && c.waiting);
    }

    int enteredCount(long cell) {
      Cell c = cells.get(cell);
      return c == null ? 0 : c.entered;
    }
  }

  private static final Map<World, Index> WORLDS = new WeakHashMap<>();

  private ConveyorSensors() {
  }

  static synchronized Index of(World world) {
    return WORLDS.computeIfAbsent(world, w -> new Index());
  }

  /** Something is on the cell at {@code cell} ({@link BeltItem#pack}) this tick. */
  public static void mark(World world, long cell) {
    of(world).mark(cell, world.getTotalWorldTime());
  }

  /** An item crossed into the cell this tick. */
  public static void entered(World world, long cell) {
    of(world).entered(cell, world.getTotalWorldTime());
  }

  /**
   * Counts an item on the cell this tick.
   *
   * @param arrived whether it came on to the cell this tick
   * @param waiting whether something ahead kept it where it is while the cell ran
   */
  static void count(World world, long cell, boolean arrived, boolean waiting) {
    of(world).count(cell, world.getTotalWorldTime(), arrived, waiting);
  }

  /** How many items were on the cell last tick, with those that came on this tick. */
  static int items(World world, long cell) {
    return of(world).items(cell, world.getTotalWorldTime());
  }

  /** Whether an item was kept waiting on the cell this tick or the last. */
  static boolean backedUp(World world, long cell) {
    return of(world).backedUp(cell, world.getTotalWorldTime());
  }

  /** Whether something was on the cell this tick or the last. */
  public static boolean occupied(World world, long cell) {
    return of(world).occupied(cell, world.getTotalWorldTime());
  }

  /**
   * Whether anything is on a cell within {@code reach} blocks across and {@code rise} up or down
   * of {@code (x, y, z)} this tick or the last: at most (2 reach + 1)^2 (2 rise + 1) lookups.
   */
  public static boolean occupiedNear(World world, int x, int y, int z, int reach, int rise) {
    Index index = of(world);
    if (index.cells.isEmpty()) {
      return false;
    }
    long now = world.getTotalWorldTime();
    for (int dy = -rise; dy <= rise; dy++) {
      for (int dx = -reach; dx <= reach; dx++) {
        for (int dz = -reach; dz <= reach; dz++) {
          if (index.occupied(BeltItem.pack(x + dx, y + dy, z + dz), now)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  /** How many items have crossed into the cell (a running count; wraps). */
  public static int enteredCount(World world, long cell) {
    return of(world).enteredCount(cell);
  }

  static synchronized void clear(World world) {
    WORLDS.remove(world);
  }
}
