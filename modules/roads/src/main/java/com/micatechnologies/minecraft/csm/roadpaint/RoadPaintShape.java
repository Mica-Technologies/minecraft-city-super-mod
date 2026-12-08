package com.micatechnologies.minecraft.csm.roadpaint;

/**
 * Which cell of a road paint line a block is, and which way the line runs: the meaning of a road
 * paint block's metadata.
 *
 * <p><b>This layout is a contract.</b> World generators write these values directly
 * ({@code /setblock ... csm:road_paint_white_thick_1x2 5}), so it may never be renumbered. With
 * {@code c} the slope's {@link RoadPaintSlope#getCellBits() cell bits}:</p>
 * <pre>
 *   bits 0 .. c-1   cell index within the unit, counted toward +X or +Z
 *   bit  c          1 = the line drifts toward -X or -Z as the cell index rises
 *   bit  c+1        1 = the line runs along X (absent for 1:8, whose two blocks fix the axis)
 * </pre>
 * <p>So the line in cell {@code k} of a unit running along Z and drifting toward +X crosses its
 * column at {@code x = (k + t) / N} for {@code t} from 0 to 1 down the cell; drifting toward -X it
 * crosses at {@code x = 1 - (k + t) / N}. Running along X, swap X and Z. The next unit starts one
 * column over, in the direction of the drift.</p>
 *
 * <p>For a straight line the drift bit is meaningless and both values draw the same; for 1:1 the
 * axis bit is, as the diagonal is the same line read along either axis.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class RoadPaintShape {

  /** The cell index within the unit. */
  public final int cell;

  /** Whether the line drifts toward -X or -Z as the cell index rises. */
  public final boolean driftNegative;

  /** Whether the line runs along X rather than Z. */
  public final boolean alongX;

  /**
   * Constructs a {@link RoadPaintShape}.
   *
   * @param cell          the cell index within the unit
   * @param driftNegative whether the line drifts toward -X or -Z
   * @param alongX        whether the line runs along X
   */
  public RoadPaintShape(int cell, boolean driftNegative, boolean alongX) {
    this.cell = cell;
    this.driftNegative = driftNegative;
    this.alongX = alongX;
  }

  /**
   * Gets how many metadata values a slope's blocks use; every value from 0 up to this is a valid
   * shape (1:3 aside, whose cell index has one value spare, read as its last cell).
   *
   * @param slope the slope
   *
   * @return the number of metadata values used, at most 16
   */
  public static int metaCount(RoadPaintSlope slope) {
    int flags = slope.getFixedAlongX() == null ? 2 : 1;
    return 1 << (slope.getCellBits() + flags);
  }

  /**
   * Encodes a shape as metadata.
   *
   * @param slope the slope of the block
   * @param shape the shape
   *
   * @return the metadata
   */
  public static int toMeta(RoadPaintSlope slope, RoadPaintShape shape) {
    int c = slope.getCellBits();
    int cell = Math.max(0, Math.min(slope.getCells() - 1, shape.cell));
    int meta = cell | (shape.driftNegative ? 1 << c : 0);
    if (slope.getFixedAlongX() == null && shape.alongX) {
      meta |= 1 << (c + 1);
    }
    return meta;
  }

  /**
   * Decodes metadata as a shape, reading an out-of-range cell index as the unit's last cell.
   *
   * @param slope the slope of the block
   * @param meta  the metadata
   *
   * @return the shape
   */
  public static RoadPaintShape fromMeta(RoadPaintSlope slope, int meta) {
    int c = slope.getCellBits();
    int cell = Math.min(slope.getCells() - 1, meta & ((1 << c) - 1));
    boolean drift = (meta >> c & 1) != 0;
    boolean alongX = slope.getFixedAlongX() != null ? slope.getFixedAlongX()
        : (meta >> (c + 1) & 1) != 0;
    return new RoadPaintShape(cell, drift, alongX);
  }

  /**
   * Gets whether two shapes are the same line run the same way, whichever cell they are.
   *
   * @param other the other shape
   *
   * @return {@code true} if the two run along the same axis with the same drift
   */
  public boolean sameRun(RoadPaintShape other) {
    return other != null && other.alongX == alongX && other.driftNegative == driftNegative;
  }

  @Override
  public boolean equals(Object o) {
    if (!(o instanceof RoadPaintShape)) {
      return false;
    }
    RoadPaintShape s = (RoadPaintShape) o;
    return s.cell == cell && s.driftNegative == driftNegative && s.alongX == alongX;
  }

  @Override
  public int hashCode() {
    return cell * 4 + (driftNegative ? 2 : 0) + (alongX ? 1 : 0);
  }

  @Override
  public String toString() {
    return "cell " + cell + (alongX ? " along x" : " along z")
        + (driftNegative ? " drifting -" : " drifting +");
  }
}
