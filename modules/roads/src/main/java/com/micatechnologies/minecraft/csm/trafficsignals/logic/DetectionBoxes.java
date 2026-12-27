package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * The space a detection zone covers, worked out from the two corner blocks a player clicked, the
 * same way for every device drawn with the sensor zone tool.
 *
 * @since 2026.12
 */
public final class DetectionBoxes {

  /**
   * The longest side of a box, in blocks between its corners. A scan visits every loaded chunk
   * the box touches, several times a second, so a box across a town costs the server for good.
   */
  public static final int MAX_EDGE = 128;

  /** How far from its device a box may reach, in blocks along any axis. */
  public static final int MAX_DISTANCE = 256;

  private DetectionBoxes() {
  }

  /**
   * Whether a player may draw a box between two corners for a device: no side longer than
   * {@link #MAX_EDGE} and no corner further than {@link #MAX_DISTANCE} from the device.
   *
   * @param device  the sensor's or sign's own position
   * @param corner1 one corner block
   * @param corner2 the opposite corner block
   *
   * @return whether the box is within the limits
   */
  public static boolean isAllowed(BlockPos device, BlockPos corner1, BlockPos corner2) {
    return largestStep(corner1, corner2) <= MAX_EDGE
        && largestStep(device, corner1) <= MAX_DISTANCE
        && largestStep(device, corner2) <= MAX_DISTANCE;
  }

  private static long largestStep(BlockPos a, BlockPos b) {
    return Math.max(Math.abs((long) a.getX() - b.getX()),
        Math.max(Math.abs((long) a.getY() - b.getY()), Math.abs((long) a.getZ() - b.getZ())));
  }

  /**
   * The box a device scans for two saved corners. Corners within the limits give
   * {@link #between(BlockPos, BlockPos)}. A box saved before there were limits, or written by a
   * command, is cut to the part of it nearest the device; the saved corners stay as they are.
   *
   * @param device  the sensor's or sign's own position
   * @param corner1 one corner block
   * @param corner2 the opposite corner block
   *
   * @return the box to scan
   */
  public static AxisAlignedBB forScan(BlockPos device, BlockPos corner1, BlockPos corner2) {
    AxisAlignedBB box = between(corner1, corner2);
    if (isAllowed(device, corner1, corner2)) {
      return box;
    }
    double[] x = cut(device.getX(), box.minX, box.maxX);
    double[] y = cut(device.getY(), box.minY, box.maxY);
    double[] z = cut(device.getZ(), box.minZ, box.maxZ);
    return new AxisAlignedBB(x[0], y[0], z[0], x[1], y[1], z[1]);
  }

  /** One axis of {@link #forScan}: the ends, no further apart or away than the limits. */
  private static double[] cut(double device, double from, double to) {
    double low = clamp(from, device - MAX_DISTANCE, device + MAX_DISTANCE + 1);
    double high = clamp(to, device - MAX_DISTANCE, device + MAX_DISTANCE + 1);
    double longest = MAX_EDGE + 1;
    if (high - low > longest) {
      low = clamp(device - MAX_EDGE / 2.0, low, high - longest);
      high = low + longest;
    }
    return new double[]{low, high};
  }

  private static double clamp(double value, double low, double high) {
    return Math.max(low, Math.min(high, value));
  }

  /**
   * The box between two corner blocks, given in any order. Both corner blocks are inside it on X
   * and Z, so a lane one block wide is one block wide. Y runs from one corner to the other as
   * stored, since the zone tool has already raised the upper corner to give the zone its height.
   *
   * @param corner1 one corner block
   * @param corner2 the opposite corner block
   *
   * @return the box to scan
   */
  public static AxisAlignedBB between(BlockPos corner1, BlockPos corner2) {
    return new AxisAlignedBB(
        Math.min(corner1.getX(), corner2.getX()),
        Math.min(corner1.getY(), corner2.getY()),
        Math.min(corner1.getZ(), corner2.getZ()),
        Math.max(corner1.getX(), corner2.getX()) + 1.0,
        Math.max(corner1.getY(), corner2.getY()),
        Math.max(corner1.getZ(), corner2.getZ()) + 1.0);
  }
}
