package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.function.Supplier;

/**
 * One item on a belt, as the transport sees it: where it is (its feet: the bottom middle of its
 * box, as an entity's position is), how many it is, and which way a routing cell sent it. The
 * world side copies an {@code EntityItem} into one, steps it and copies it back; the route is
 * saved on the entity, so it survives the chunk unloading.
 *
 * @since 2026.12
 */
public final class BeltItem {

  /** No route: the item has not been routed by the cell it is in. */
  public static final long NO_ROUTE = Long.MIN_VALUE;

  /** Half a dropped item's width (vanilla's 0.25 box). */
  public static final double ITEM_HALF = 0.125;

  public double x;
  public double y;
  public double z;
  public int count;
  /**
   * Half its box's width: how far it reaches ahead of where it rides. A belt's end stops it that
   * far short of a block in the way, never inside it (see {@link ConveyorCollision}).
   */
  public double half = ITEM_HALF;
  /** The routing cell that chose {@link #routeExit}, as a packed position, or {@link #NO_ROUTE}. */
  public long routeCell = NO_ROUTE;
  public int routeExit = ConveyorDirs.NONE;
  /** Set when the route changed this step, so the world side saves and sends it. */
  public boolean routeChanged;
  /**
   * Ticks it has waited in the middle of a right-angle transfer for the strips to lift it (0 when
   * it is not on one); saved with the route.
   */
  public int dwell;
  /** Set when {@link #dwell} changed this step. */
  public boolean dwellChanged;
  /** The item's filter key, built only if a filter asks. */
  public Supplier<ConveyorItemKey> key;
  /** The world side's own handle on the item (the entity); the transport never reads it. */
  public Object handle;

  public BeltItem() {
  }

  public BeltItem(double x, double y, double z, int count, Supplier<ConveyorItemKey> key) {
    this.x = x;
    this.y = y;
    this.z = z;
    this.count = count;
    this.key = key;
  }

  /** Packs a position the way the route is stored ({@code BlockPos.toLong}'s layout). */
  public static long pack(int x, int y, int z) {
    return ((long) x & 0x3FFFFFFL) << 38 | ((long) y & 0xFFFL) << 26 | ((long) z & 0x3FFFFFFL);
  }
}
