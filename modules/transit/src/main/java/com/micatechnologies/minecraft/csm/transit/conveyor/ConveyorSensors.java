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
 * update in. So the cost is one map write per item per tick, and a sensor's question is one map
 * read. Entries not marked for a while are dropped every {@link #PRUNE_EVERY} ticks.</p>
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
