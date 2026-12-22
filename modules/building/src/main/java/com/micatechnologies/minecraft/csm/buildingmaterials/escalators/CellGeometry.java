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
 * <p><b>Collision.</b> The walking surface is collided as columns 2 px long. An incline's columns
 * follow the nosing line 2 px up, half way between a tread's front and back, rising a pixel a
 * column, so a rider climbs it with the game's own step-up a pixel at a time instead of a
 * quarter-block jolt each tread (and goes down it a pixel at a time); the steep incline's columns
 * are 1 px long ({@link #STEEP_COLUMN}) so it rises a pixel a column too. A ramp's columns follow
 * its surface. A balustrade edge collides as a slab {@link #GUARD} px thick up to the handrail's
 * top, which leaves a one-lane run a 12 px (0.75 block) lane: a player is 0.6 wide.</p>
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
  /** How high above the nosing line an incline's collision columns are, px. */
  public static final float STEP_COLLIDE = 2;
  /** The length of a collision column along the run, px. */
  public static final int COLUMN = 2;
  /**
   * The steep incline's column length, px: half the usual, so it too rises a pixel a column (a
   * 2 px column would make every rise 2 px, a visible hop at the belt's 0.4 px a tick).
   */
  public static final int STEEP_COLUMN = 1;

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

  /** The collision column length of a sloped shape, px. */
  public static int column(CellShape shape) {
    return shape.steep() ? STEEP_COLUMN : COLUMN;
  }

  /** The height of the collided walking surface over a column centred at {@code u}, px. */
  public static float surface(CellShape shape, float u) {
    if (!shape.sloped()) {
      return 16;
    }
    return shape.nose(u) + (shape.stepped() ? STEP_COLLIDE : 0);
  }

  /**
   * The collision boxes of a cell in its own frame, px: {u0, y0, w0, u1, y1, w1} each. The walking
   * surface first (one box for a level cell, a column each {@link #COLUMN} px for a sloped one),
   * then a guard along each balustrade edge in {@code sides}.
   */
  public static List<float[]> localBoxes(CellShape shape, int sides) {
    List<float[]> out = new ArrayList<>();
    if (!shape.sloped()) {
      out.add(new float[]{0, 0, 0, 16, 16, 16});
    } else {
      int col = column(shape);
      for (int u = 0; u < 16; u += col) {
        out.add(new float[]{u, 0, 0, u + col, surface(shape, u + col / 2f), 16});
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
    List<float[]> local = localBoxes(shape, sides);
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
