package com.micatechnologies.minecraft.csm.roadpaint;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;

/**
 * Placing a cell of a road paint line by hand: which way a new line runs for the player placing
 * it, and which cell of a line already on the road it continues. Shared by the paint
 * ({@link BlockRoadPaint}) and the reflectors that sit in its gaps ({@link BlockRoadReflector}),
 * which read the same metadata.
 *
 * @version 1.0
 * @since 2026.12
 */
public final class RoadPaintLines {

  /** Reads a block state as a cell of the line being placed, or {@code null} if it is not one. */
  @FunctionalInterface
  public interface LineReader {

    /**
     * Gets the shape a state draws, if it belongs to the line being placed.
     *
     * @param state the state
     *
     * @return its shape, or {@code null}
     */
    @Nullable
    RoadPaintShape shapeOf(IBlockState state);
  }

  private RoadPaintLines() {
    throw new AssertionError("RoadPaintLines is a utility class and must not be instantiated");
  }

  /**
   * The orientations (cell 0) a line of a slope can take, the one the placer faces first.
   *
   * @param slope  the slope
   * @param placer the placing entity, or {@code null} for the fixed order
   *
   * @return the orientations, each once
   */
  public static List<RoadPaintShape> orientationsFor(RoadPaintSlope slope,
      @Nullable EntityLivingBase placer) {
    double hx = 0.0;
    double hz = 1.0;
    if (placer != null) {
      float yaw = placer.rotationYaw * 0.017453292F;
      hx = -MathHelper.sin(yaw);
      hz = MathHelper.cos(yaw);
    }
    boolean alongX = slope.getFixedAlongX() != null ? slope.getFixedAlongX()
        : Math.abs(hx) > Math.abs(hz);
    double along = alongX ? hx : hz;
    double lateral = alongX ? hz : hx;
    boolean drift = slope != RoadPaintSlope.STRAIGHT && along * lateral < 0;

    List<RoadPaintShape> out = new ArrayList<>();
    out.add(new RoadPaintShape(0, drift, alongX));
    for (boolean ax : new boolean[]{alongX, !alongX}) {
      if (slope.getFixedAlongX() != null && ax != slope.getFixedAlongX()) {
        continue;
      }
      for (boolean dr : new boolean[]{drift, !drift}) {
        if (slope == RoadPaintSlope.STRAIGHT && dr) {
          continue;
        }
        RoadPaintShape shape = new RoadPaintShape(0, dr, ax);
        if (!out.contains(shape)) {
          out.add(shape);
        }
      }
    }
    return out;
  }

  /**
   * Whether the placer faces toward + on an axis: the way it would travel along a line on it.
   *
   * @param placer the placing entity, or {@code null}
   * @param alongX the axis
   *
   * @return {@code true} if it faces toward +X (or +Z), or there is no placer
   */
  public static boolean facesPositive(@Nullable EntityLivingBase placer, boolean alongX) {
    if (placer == null) {
      return true;
    }
    float yaw = placer.rotationYaw * 0.017453292F;
    double h = alongX ? -MathHelper.sin(yaw) : MathHelper.cos(yaw);
    return h >= 0.0;
  }

  /**
   * Gets the cell of a line with the given orientation that a block at a position would be, judged
   * from the line beside it, or {@code null} if nothing beside it is part of such a line.
   *
   * @param world       the world
   * @param pos         where the block goes
   * @param slope       its slope
   * @param orientation the orientation to try
   * @param line        reads a neighbour as a cell of this line (same slope)
   * @param straight    reads a neighbour as a cell of a straight line a slant may leave or join
   *
   * @return the cell, or {@code null}
   */
  @Nullable
  public static RoadPaintShape continuation(IBlockAccess world, BlockPos pos,
      RoadPaintSlope slope, RoadPaintShape orientation, LineReader line, LineReader straight) {
    int n = slope.getCells();
    for (int cell = 0; cell < n; cell++) {
      RoadPaintShape mine = new RoadPaintShape(cell, orientation.driftNegative,
          orientation.alongX);
      // Something before this cell that this one follows, or after it that it leads into.
      RoadPaintShape before = sameRunAt(world, RoadPaintRuns.previous(slope, mine, pos), mine,
          line);
      if (before != null && RoadPaintRuns.nextCell(slope, before.cell) == cell) {
        return mine;
      }
      RoadPaintShape after = sameRunAt(world, RoadPaintRuns.next(slope, mine, pos), mine, line);
      if (after != null && RoadPaintRuns.previousCell(slope, after.cell) == cell) {
        return mine;
      }
    }
    // A slant leaving or joining a straight line at the middle of a unit.
    int middle = slope.getMiddleCell();
    if (middle > 0) {
      BlockPos back = orientation.alongX ? pos.west() : pos.north();
      BlockPos ahead = orientation.alongX ? pos.east() : pos.south();
      if (isStraightAlong(world, back, orientation.alongX, straight)) {
        return new RoadPaintShape(middle, orientation.driftNegative, orientation.alongX);
      }
      if (isStraightAlong(world, ahead, orientation.alongX, straight)) {
        return new RoadPaintShape(middle - 1, orientation.driftNegative, orientation.alongX);
      }
    }
    return null;
  }

  /** The shape of a cell of the line at a position, a cell up or down included, if it runs alike. */
  @Nullable
  private static RoadPaintShape sameRunAt(IBlockAccess world, BlockPos at, RoadPaintShape run,
      LineReader line) {
    for (int dy : new int[]{0, -1, 1}) {
      RoadPaintShape shape = line.shapeOf(world.getBlockState(at.up(dy)));
      if (shape != null && shape.sameRun(run)) {
        return shape;
      }
    }
    return null;
  }

  /** Whether a straight line runs along the given axis at a position. */
  private static boolean isStraightAlong(IBlockAccess world, BlockPos at, boolean alongX,
      LineReader straight) {
    for (int dy : new int[]{0, -1, 1}) {
      RoadPaintShape shape = straight.shapeOf(world.getBlockState(at.up(dy)));
      if (shape != null && shape.alongX == alongX) {
        return true;
      }
    }
    return false;
  }
}
