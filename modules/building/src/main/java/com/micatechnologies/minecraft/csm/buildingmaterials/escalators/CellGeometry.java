package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Where a cell's parts are, in its own frame (see {@link CellShape}: u along the run, w across it,
 * y up, all px), and the turn into the world. Shared by the collision boxes here and the model
 * ({@code EscalatorCellModel}), so what a rider stands on is where the steps are drawn.
 *
 * <p>Heights above the nosing line N(u): the skirt's top at {@link #SKIRT}, the balustrade panel
 * up to {@link #RAIL_LOW}, the handrail on top of it to {@link #RAIL_TOP} (a handrail 0.94 m over
 * the nosings, inside the 0.9 to 1.1 m the standards ask for).</p>
 *
 * <p><b>Collision.</b> A sloped cell's walking surface is collided as columns along the nosing
 * line, each {@link #COLUMN_RISE} px higher than the last: too small a rise to see, so a rider
 * climbs and descends in a straight line rather than in jerks. The line itself, not one raised to
 * the middle of the treads: an entity stands on the highest thing under its box, its leading
 * edge, which lifts a rider about that much already, and on the line the slope meets the flat
 * steps at both ends with no hop. Only the columns under an entity are made ({@link #boxesNear}).
 * A balustrade edge collides as a slab {@link #GUARD} px thick up to the handrail's top, which
 * leaves a one-lane run a 12 px (0.75 block) lane: a player is 0.6 wide.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class CellGeometry {

  /** Skirt top above the nosing line, px: a pixel clear of the tallest tread. */
  public static final float SKIRT = 5;
  /** Balustrade panel top (the handrail's underside) above the nosing line, px. */
  public static final float RAIL_LOW = 14;
  /** Handrail top above the nosing line, px. */
  public static final float RAIL_TOP = 16;
  /** The skirt's thickness, px, from the edge in. */
  public static final float SKIRT_DEPTH = 1;
  /** Where a landing's balustrade ends (the newel), px from the landing's outer end. */
  public static final float NEWEL = 3;
  /** The comb plate's depth along the run, px. */
  public static final float COMB = 3;
  /** A balustrade edge's collision thickness, px. */
  public static final float GUARD = 2;
  /** How much a sloped surface rises from one collision column to the next, px. */
  public static final float COLUMN_RISE = 0.125f;
  /** An inclined walkway's column length, px: a rise of 0.1 px each. */
  private static final float RAMP_COLUMN = 0.5f;

  private CellGeometry() {
  }

  /** Where a landing's balustrade runs along u: from the newel to the moving steps. */
  public static float[] balustradeSpan(CellShape shape) {
    if (shape == CellShape.LANDING_LOW) {
      return new float[]{NEWEL, 16};
    }
    if (shape == CellShape.LANDING_HIGH) {
      return new float[]{0, 16 - NEWEL};
    }
    return new float[]{0, 16};
  }

  /** The collision column length of a sloped shape, px: always a whole number of them to a cell. */
  public static float column(CellShape shape) {
    return shape.stepped() ? COLUMN_RISE * 16 / (shape.nose1() - shape.nose0()) : RAMP_COLUMN;
  }

  /** The height of the collided walking surface over a column centred at {@code u}, px. */
  public static float surface(CellShape shape, float u) {
    return shape.sloped() ? shape.nose(u) : 16;
  }

  /**
   * The collision boxes of a cell in its own frame, px: {u0, y0, w0, u1, y1, w1} each. The walking
   * surface first (one box for a level cell, columns for a sloped one), then a guard along each
   * balustrade edge in {@code sides}.
   */
  public static List<float[]> localBoxes(CellShape shape, int sides) {
    return localBoxes(shape, sides, 0, 16);
  }

  /** {@link #localBoxes(CellShape, int)} with only the columns touching {@code from..to} px. */
  static List<float[]> localBoxes(CellShape shape, int sides, double from, double to) {
    List<float[]> out = new ArrayList<>();
    if (!shape.sloped()) {
      out.add(new float[]{0, 0, 0, 16, 16, 16});
    } else {
      float col = column(shape);
      int last = Math.min(Math.round(16 / col), (int) Math.ceil(to / col) + 1);
      for (int i = Math.max(0, (int) Math.floor(from / col) - 1); i < last; i++) {
        out.add(new float[]{i * col, 0, 0, (i + 1) * col, surface(shape, (i + 0.5f) * col), 16});
      }
    }
    float[] span = balustradeSpan(shape);
    float mid = (span[0] + span[1]) / 2;
    for (int side : new int[]{RunPlan.LEFT, RunPlan.RIGHT}) {
      if ((sides & side) == 0) {
        continue;
      }
      float w0 = side == RunPlan.LEFT ? 0 : 16 - GUARD;
      float w1 = w0 + GUARD;
      if (!shape.sloped()) {
        out.add(new float[]{span[0], 0, w0, span[1], 16 + RAIL_TOP, w1});
      } else {
        // two halves, each as tall as the rail at its upper end
        out.add(new float[]{span[0], 0, w0, mid, shape.nose(mid) + RAIL_TOP, w1});
        out.add(new float[]{mid, 0, w0, span[1], shape.nose(span[1]) + RAIL_TOP, w1});
      }
    }
    return out;
  }

  /** A cell's collision boxes in block space (0 to 1, the facing turned in). */
  public static List<AxisAlignedBB> boxes(CellShape shape, int sides, EnumFacing facing) {
    return toBlock(localBoxes(shape, sides), facing);
  }

  /**
   * {@link #boxes} without the columns clear of {@code near}, a box in the same block space: a
   * slope is up to 128 columns, and an entity stands over a few dozen.
   */
  public static List<AxisAlignedBB> boxesNear(CellShape shape, int sides, EnumFacing facing,
      AxisAlignedBB near) {
    double a = along(near.minX, near.minZ, facing);
    double b = along(near.maxX, near.maxZ, facing);
    return toBlock(localBoxes(shape, sides, Math.min(a, b), Math.max(a, b)), facing);
  }

  /** How far along the run a point in block space is, px. */
  private static double along(double x, double z, EnumFacing facing) {
    return 8 + 16 * ((x - 0.5) * facing.getXOffset() + (z - 0.5) * facing.getZOffset());
  }

  private static List<AxisAlignedBB> toBlock(List<float[]> local, EnumFacing facing) {
    List<AxisAlignedBB> out = new ArrayList<>(local.size());
    for (float[] b : local) {
      out.add(toBlock(b, facing));
    }
    return out;
  }

  /** One local box turned to the facing, in block space. */
  public static AxisAlignedBB toBlock(float[] b, EnumFacing facing) {
    double[] p = point(b[0], b[1], b[2], facing);
    double[] q = point(b[3], b[4], b[5], facing);
    return new AxisAlignedBB(p[0], p[1], p[2], q[0], q[1], q[2]);
  }

  /**
   * A point of the cell's frame (px) in block space (0 to 1): u along {@code facing}, w along its
   * clockwise turn (the right hand, looking along the run), y up.
   */
  public static double[] point(double u, double y, double w, EnumFacing facing) {
    EnumFacing right = facing.rotateY();
    double x = 0.5 + ((u - 8) * facing.getXOffset() + (w - 8) * right.getXOffset()) / 16.0;
    double z = 0.5 + ((u - 8) * facing.getZOffset() + (w - 8) * right.getZOffset()) / 16.0;
    return new double[]{x, y / 16.0, z};
  }
}
