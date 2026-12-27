package com.micatechnologies.minecraft.csm.transit.conveyor;

import javax.annotation.Nullable;

/**
 * The cells the transport moves items through, and what lies past a belt's end. The world side
 * ({@link ConveyorWorld}) answers from blocks and tile entities and treats an unloaded position
 * as nothing; the tests answer from a map.
 *
 * @since 2026.12
 */
public interface ConveyorGrid {

  /** What is past a belt's end, when it is not another conveyor. */
  enum Beyond {
    /** Nothing in the way: an item falls off the end. */
    OPEN,
    /** A block in the way: an item waits at the end. */
    SOLID,
    /** An inventory: an item goes into it, or waits while it is full. */
    INVENTORY
  }

  /** The conveyor cell at a position, or null for anything else (or an unloaded position). */
  @Nullable
  ConveyorCell cellAt(int x, int y, int z);

  /**
   * What an item leaving a belt finds at a position that holds no conveyor.
   *
   * @param travel the direction the item is going
   * @param height the item's height above that position's floor
   */
  Beyond beyond(int x, int y, int z, int travel, double height);

  /**
   * Puts as much of an item as fits into the inventory at a position (server only).
   *
   * @param face  the inventory's side the item comes in by
   * @param item  the item
   * @param count how many are on offer
   *
   * @return how many it took, 0 to {@code count}
   */
  int insert(int x, int y, int z, int face, BeltItem item, int count);

  /** How many items are on the cell, as of the last tick, with those that came on since. */
  default int items(int x, int y, int z) {
    return 0;
  }

  /** Whether something kept an item waiting on the cell while it ran, this tick or the last. */
  default boolean backedUp(int x, int y, int z) {
    return false;
  }
}
