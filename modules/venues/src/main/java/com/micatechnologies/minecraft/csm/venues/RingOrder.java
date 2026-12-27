package com.micatechnologies.minecraft.csm.venues;

/**
 * The order a painted cell looks round itself for its anchor: its own cell, then ring by ring
 * outwards, so the first anchor met is the nearest.
 *
 * @since 2026.12
 */
public final class RingOrder {

  private RingOrder() {
  }

  /**
   * Every cell of the square {@code radius} cells each way, nearest ring first. Within a ring the
   * rows go from low z to high, and each row from low x to high.
   *
   * @param radius how far to look
   *
   * @return {@code dx, dz} pairs, the cell itself first
   */
  public static int[] within(int radius) {
    int side = 2 * radius + 1;
    int[] order = new int[2 * side * side];
    int n = 2;
    for (int ring = 1; ring <= radius; ring++) {
      for (int dz = -ring; dz <= ring; dz++) {
        boolean edgeRow = dz == -ring || dz == ring;
        for (int dx = -ring; dx <= ring; dx += edgeRow ? 1 : 2 * ring) {
          order[n++] = dx;
          order[n++] = dz;
        }
      }
    }
    return order;
  }
}
