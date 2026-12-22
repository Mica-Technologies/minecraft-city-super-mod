package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

/**
 * The belt's arithmetic and the surface a rider stands on: the push settles at the belt speed,
 * points the right way and stops; the collided surface climbs in steps a rider's step height
 * takes, is continuous from cell to cell, and leaves a lane a player fits.
 */
class EscalatorMotionTest {

  private static final double PLAYER = 0.6f;
  /** A rider's step height (players and most mobs), px. */
  private static final double STEP_HEIGHT_PX = 0.6 * 16;
  private static final double EPS = 1e-6;

  @Test
  void thePushSettlesAtTheBeltSpeed() {
    for (double slip : new double[]{0.6, 0.8, 0.98}) {
      double f = EscalatorMotion.friction(slip);
      double settled = EscalatorMotion.settle(f, 400);
      assertEquals(EscalatorMotion.SPEED, settled, 1e-9, "slipperiness " + slip);
    }
    // about half a metre a second, as a real escalator runs
    assertEquals(0.5, EscalatorMotion.SPEED * 20, 1e-9);
  }

  @Test
  void theBeltReachesSpeedWithinAFewTicksOnOrdinaryGround() {
    double f = EscalatorMotion.friction(0.6);
    assertTrue(EscalatorMotion.settle(f, 5) > 0.95 * EscalatorMotion.SPEED);
  }

  @Test
  void thePushFollowsTheFacingAndTheMotion() {
    double f = EscalatorMotion.friction(0.6);
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      double[] up = EscalatorMotion.push(facing, RunMotion.FORWARD, f);
      double[] down = EscalatorMotion.push(facing, RunMotion.BACKWARD, f);
      double along = up[0] * facing.getXOffset() + up[1] * facing.getZOffset();
      assertTrue(along > 0, facing + " forward");
      assertEquals(-up[0], down[0], EPS);
      assertEquals(-up[1], down[1], EPS);
      for (RunMotion still : new RunMotion[]{RunMotion.STOPPED, RunMotion.STATIC}) {
        double[] none = EscalatorMotion.push(facing, still, f);
        assertEquals(0, none[0], 0);
        assertEquals(0, none[1], 0);
      }
    }
  }

  @Test
  void redstoneStopsOrReversesTheSetDirection() {
    EscalatorOptions up = EscalatorOptions.DEFAULT;
    EscalatorOptions down = up.withRunsDown(true);
    assertEquals(RunMotion.FORWARD, RunMotion.of(up, false));
    assertEquals(RunMotion.BACKWARD, RunMotion.of(down, false));
    assertEquals(RunMotion.STOPPED, RunMotion.of(up, true));
    assertEquals(RunMotion.STOPPED, RunMotion.of(down, true));
    assertEquals(RunMotion.BACKWARD, RunMotion.of(up.withRedstoneReverses(true), true));
    assertEquals(RunMotion.FORWARD, RunMotion.of(down.withRedstoneReverses(true), true));
  }

  /** The collided surface's height at the start and end of a cell, px above the cell's block. */
  private static double[] surfaceEnds(CellShape shape) {
    List<float[]> boxes = CellGeometry.localBoxes(shape, 0);
    return new double[]{boxes.get(0)[4], boxes.get(boxes.size() - 1)[4]};
  }

  @Test
  void theCollidedSurfaceClimbsInStepsARiderTakes() {
    for (CellShape shape : CellShape.values()) {
      List<float[]> boxes = CellGeometry.localBoxes(shape, 0);
      for (int i = 1; i < boxes.size(); i++) {
        double rise = boxes.get(i)[4] - boxes.get(i - 1)[4];
        assertTrue(rise >= 0 && rise <= CellGeometry.COLUMN_RISE + EPS, shape + " column " + i + " rises " + rise);
      }
    }
    // from cell to cell along an escalator: flat (top at 16 below), step 0, step 1, step 0 above
    double flatTop = 0;   // the flat's top is this block's floor
    double[] s0 = surfaceEnds(CellShape.STEP_0);
    double[] s1 = surfaceEnds(CellShape.STEP_1);
    assertTrue(s0[0] - flatTop <= STEP_HEIGHT_PX, "onto the first step");
    assertTrue(s1[0] - s0[1] <= STEP_HEIGHT_PX);
    assertTrue((16 + s0[0]) - s1[1] <= STEP_HEIGHT_PX, "into the next block up");
    assertTrue(Math.abs(16 - s1[1]) <= STEP_HEIGHT_PX, "off the top step onto the flat");
    for (CellShape ramp : new CellShape[]{CellShape.RAMP_0, CellShape.RAMP_2, CellShape.RAMP_4}) {
      double[] r = surfaceEnds(ramp);
      assertTrue(r[0] >= ramp.nose0() - EPS && r[1] <= ramp.nose1() + EPS, ramp.name());
    }
  }

  @Test
  void anEntityMeetsTheSameSurfaceFromTheColumnsNearIt() {
    for (CellShape shape : CellShape.values()) {
      for (EnumFacing facing : EnumFacing.HORIZONTALS) {
        List<AxisAlignedBB> all = CellGeometry.boxes(shape, RunPlan.LEFT, facing);
        for (double c = -0.25; c <= 1.25; c += 0.05) {
          AxisAlignedBB near = new AxisAlignedBB(c - 0.3, 0, c - 0.3, c + 0.3, 2, c + 0.3);
          List<AxisAlignedBB> some = CellGeometry.boxesNear(shape, RunPlan.LEFT, facing, near);
          assertTrue(all.containsAll(some), shape + " " + facing);
          for (AxisAlignedBB b : all) {
            assertTrue(!b.intersects(near) || some.contains(b), shape + " " + facing + " " + b);
          }
        }
      }
    }
  }

  @Test
  void aOneLaneRunLeavesAPlayerRoomBetweenItsBalustrades() {
    for (CellShape shape : CellShape.values()) {
      for (EnumFacing facing : EnumFacing.HORIZONTALS) {
        List<AxisAlignedBB> boxes = CellGeometry.boxes(shape, RunPlan.LEFT | RunPlan.RIGHT,
            facing);
        AxisAlignedBB left = boxes.get(boxes.size() - (shape.sloped() ? 4 : 2));
        AxisAlignedBB right = boxes.get(boxes.size() - 1);
        double lane = facing.getAxis() == EnumFacing.Axis.X
            ? Math.max(left.minZ, right.minZ) - Math.min(left.maxZ, right.maxZ)
            : Math.max(left.minX, right.minX) - Math.min(left.maxX, right.maxX);
        assertTrue(lane > PLAYER, shape + " " + facing + ": lane " + lane);
      }
    }
  }

  @Test
  void theFacingTurnKeepsBoxesInTheBlock() {
    for (CellShape shape : CellShape.values()) {
      for (EnumFacing facing : EnumFacing.HORIZONTALS) {
        for (AxisAlignedBB b : CellGeometry.boxes(shape, RunPlan.LEFT | RunPlan.RIGHT, facing)) {
          assertTrue(b.minX >= -EPS && b.maxX <= 1 + EPS && b.minZ >= -EPS
              && b.maxZ <= 1 + EPS && b.minY >= 0 && b.maxY <= 2 + EPS, shape + " " + b);
        }
      }
    }
    // climbing east, the first column is at the west end; climbing west, at the east end
    AxisAlignedBB east = CellGeometry.boxes(CellShape.STEP_0, 0, EnumFacing.EAST).get(0);
    AxisAlignedBB west = CellGeometry.boxes(CellShape.STEP_0, 0, EnumFacing.WEST).get(0);
    assertEquals(0, east.minX, EPS);
    assertEquals(1, west.maxX, EPS);
    // and the left edge climbing east is the north edge
    AxisAlignedBB leftGuard = CellGeometry.boxes(CellShape.FLAT, RunPlan.LEFT, EnumFacing.EAST)
        .get(1);
    assertEquals(0, leftGuard.minZ, EPS);
  }
}
