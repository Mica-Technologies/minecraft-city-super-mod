package com.micatechnologies.minecraft.csm.roadpaint;

import net.minecraft.util.math.BlockPos;

/**
 * Where the cells of a road paint line sit relative to one another: the step from a cell to the
 * next one of the same line, and back.
 *
 * <p>Within a unit the next cell is one block along the run. After a unit's last cell the line
 * has crossed its column, so the next unit's first cell is one block along <em>and</em> one block
 * over in the direction of the drift. A straight line is one cell long and simply continues along
 * the run.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class RoadPaintRuns {

  private RoadPaintRuns() {
    throw new AssertionError("RoadPaintRuns is a utility class and must not be instantiated");
  }

  /**
   * Gets the position of the cell that follows a cell of a line.
   *
   * @param slope the slope of the line
   * @param shape the shape of the cell
   * @param pos   the position of the cell
   *
   * @return the position of the next cell
   */
  public static BlockPos next(RoadPaintSlope slope, RoadPaintShape shape, BlockPos pos) {
    BlockPos along = step(pos, shape.alongX, 1);
    if (shape.cell < slope.getCells() - 1 || slope == RoadPaintSlope.STRAIGHT) {
      return along;
    }
    return step(along, !shape.alongX, shape.driftNegative ? -1 : 1);
  }

  /**
   * Gets the position of the cell that comes before a cell of a line.
   *
   * @param slope the slope of the line
   * @param shape the shape of the cell
   * @param pos   the position of the cell
   *
   * @return the position of the previous cell
   */
  public static BlockPos previous(RoadPaintSlope slope, RoadPaintShape shape, BlockPos pos) {
    BlockPos along = step(pos, shape.alongX, -1);
    if (shape.cell > 0 || slope == RoadPaintSlope.STRAIGHT) {
      return along;
    }
    return step(along, !shape.alongX, shape.driftNegative ? 1 : -1);
  }

  /**
   * Gets the cell index that follows a cell of a line.
   *
   * @param slope the slope of the line
   * @param cell  the cell index
   *
   * @return the next cell index, wrapping to the next unit's first
   */
  public static int nextCell(RoadPaintSlope slope, int cell) {
    return (cell + 1) % slope.getCells();
  }

  /**
   * Gets the cell index that comes before a cell of a line.
   *
   * @param slope the slope of the line
   * @param cell  the cell index
   *
   * @return the previous cell index, wrapping to the previous unit's last
   */
  public static int previousCell(RoadPaintSlope slope, int cell) {
    return (cell + slope.getCells() - 1) % slope.getCells();
  }

  private static BlockPos step(BlockPos pos, boolean alongX, int by) {
    return alongX ? pos.add(by, 0, 0) : pos.add(0, 0, by);
  }
}
