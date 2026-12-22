package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Kind;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Speed;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The steep (1 in 1) escalator and the belt speeds: the steep planner's spacing and layout, a
 * rider carried up and down a steep run (and every other kind) at every speed it may have, each
 * speed's displacement a tick, and runs saved before either option reading as 1 in 2 at normal
 * speed.
 */
class EscalatorSteepAndSpeedTest {

  private static final BlockPos LOW = new BlockPos(0, 64, 0);
  private static final EscalatorOptions STEEP = EscalatorOptions.DEFAULT.withSteep(true);
  private static final double EPS = 1e-6;
  /** Half a player's width, px: a rider stands on the highest surface under its footprint. */
  private static final double HALF_WIDTH_PX = 0.3 * 16;
  /** Samples of a surface a px: one for the shortest collision column. */
  private static final int SAMPLES = 8;

  // --- the steep planner --------------------------------------------------------------------

  @Test
  void aSteepEscalatorClimbsOneBlockInOneWithItsOwnSpacing() {
    for (int rise = 1; rise <= EscalatorPlanner.MAX_ESCALATOR_RISE; rise++) {
      int min = EscalatorPlanner.minLength(STEEP, rise);
      int max = EscalatorPlanner.maxLength(STEEP, rise);
      assertEquals(rise + 3, min);
      assertEquals(rise + 1 + EscalatorPlanner.MAX_ESCALATOR_FLATS, max);
      assertEquals("short", error(EscalatorPlanner.plan(LOW, LOW.add(min - 1, rise, 0), STEEP)));
      assertEquals("long", error(EscalatorPlanner.plan(LOW, LOW.add(max + 1, rise, 0), STEEP)));
      for (int len = min; len <= max; len++) {
        RunPlan p = EscalatorPlanner.plan(LOW, LOW.add(len, rise, 0), STEEP);
        assertTrue(p.ok(), rise + "/" + len + ": " + p.error());
        int incline = 0;
        for (RunPlan.Cell c : p.cells()) {
          if (c.shape.sloped()) {
            assertEquals(CellShape.STEEP, c.shape);
            // the k-th incline cell is k + 1 blocks over the lower floor
            assertEquals(LOW.getY() + 1 + incline, c.pos.getY());
            incline++;
          }
        }
        assertEquals(rise, incline);
        assertNosingContinuous(p);
      }
    }
    // the 1 in 2 escalator keeps its own spacing
    assertEquals(2 * 4 + 3, EscalatorPlanner.minLength(EscalatorOptions.DEFAULT, 4));
  }

  @Test
  void onlyAnEscalatorIsSteep() {
    // a walkway or ramp ignores a steep flag in its layout, and the flag never unpacks for one
    for (Kind kind : new Kind[]{Kind.WALKWAY, Kind.RAMP}) {
      EscalatorOptions o = EscalatorOptions.DEFAULT.withKind(kind).withSteep(true);
      assertFalse(o.valid());
      assertNull(EscalatorOptions.unpack(o.pack()));
      assertFalse(o.normalised().steep());
      assertEquals(EscalatorPlanner.runPerRise(kind), EscalatorPlanner.runPerRise(o));
    }
    assertEquals(STEEP, EscalatorOptions.unpack(STEEP.pack()));
  }

  @Test
  void theSteepCellsTrussFollowsTheSlope() {
    CellShape s = CellShape.STEEP;
    assertEquals(4, s.steps());
    for (float u = 0; u <= 16; u += 2) {
      // the underside a block under the nosing line, so it meets the next cell's
      assertEquals(s.nose(u) - 16, s.underside(u), EPS);
    }
    assertEquals(0, CellShape.STEP_0.underside(5), EPS);
    assertFalse(s.endsBlock(), "its far end is closed by the next cell's truss");
  }

  // --- riding -------------------------------------------------------------------------------

  /** A run's walking surface along its first lane, px over the world floor. */
  private static double[] profile(RunPlan p) {
    double[] h = new double[(p.length() + 1) * 16 * SAMPLES];
    for (RunPlan.Cell c : p.cells()) {
      if (c.lane != 0) {
        continue;
      }
      for (float[] b : CellGeometry.localBoxes(c.shape, 0)) {
        for (int u = Math.round(b[0] * SAMPLES); u < Math.round(b[3] * SAMPLES); u++) {
          h[c.along * 16 * SAMPLES + u] = c.pos.getY() * 16 + b[4];
        }
      }
    }
    return h;
  }

  /** Where a rider whose centre is at {@code x} px stands: the highest surface under it. */
  private static double standing(double[] h, double x) {
    double top = -Double.MAX_VALUE;
    int from = (int) Math.max(0, Math.floor((x - HALF_WIDTH_PX) * SAMPLES));
    int to = (int) Math.min(h.length - 1, Math.floor((x + HALF_WIDTH_PX) * SAMPLES));
    for (int i = from; i <= to; i++) {
      top = Math.max(top, h[i]);
    }
    return top;
  }

  /**
   * Carries a rider over the whole run at a speed, up and down, a tick at a time. On every tick,
   * the ends of the slope included, it rises or falls by no more than the slope's own rate give
   * or take one collision column, and never the wrong way: no jerk, no hop onto the first step.
   * And the cell under its middle is within the ride handler's reach, so the run carries it.
   */
  private static void ride(RunPlan p, Speed speed, double slope) {
    double[] h = profile(p);
    double[] cellTop = new double[p.length() + 1];
    for (RunPlan.Cell c : p.cells()) {
      cellTop[c.along] = (c.pos.getY() + 1) * 16;
    }
    double step = speed.blocksPerTick() * 16;
    double end = (p.length() + 1) * 16 - 8;
    double most = step * slope + CellGeometry.COLUMN_RISE;
    for (int sign : new int[]{1, -1}) {
      double x = sign > 0 ? 8 : end;
      double y = standing(h, x);
      while (sign > 0 ? x + step < end : x - step > 8) {
        x += sign * step;
        double next = standing(h, x);
        double climb = (next - y) * sign;
        String at = p.options() + " " + speed + (sign > 0 ? " up" : " down") + " at " + x;
        assertTrue(climb >= -EPS && climb <= most + EPS, at + ": moves " + climb);
        double over = next - cellTop[(int) (x / 16)];
        assertTrue(over <= EscalatorRideHandler.reachDown(2 * HALF_WIDTH_PX / 16) * 16, at
            + ": " + over + " px over the cell that carries it");
        y = next;
      }
    }
  }

  @Test
  void aRiderIsCarriedSmoothlyAtEverySpeedOnEveryKindOfRun() {
    EscalatorOptions[] kinds = {STEEP, EscalatorOptions.DEFAULT,
        EscalatorOptions.DEFAULT.withKind(Kind.RAMP), EscalatorOptions.DEFAULT.withKind(Kind.WALKWAY)};
    for (EscalatorOptions kind : kinds) {
      for (Speed speed : Speed.values()) {
        EscalatorOptions o = kind.withSpeed(speed);
        if (!o.valid()) {
          continue;
        }
        int rise = kind.kind() == Kind.WALKWAY ? 0 : kind.kind() == Kind.RAMP ? 2 : 5;
        int len = EscalatorPlanner.minLength(o, Math.max(rise, 1)) + 2;
        if (kind.kind() == Kind.WALKWAY) {
          len = 12;
        }
        RunPlan p = EscalatorPlanner.plan(LOW, LOW.add(len, rise, 0), o);
        assertTrue(p.ok(), o + ": " + p.error());
        ride(p, speed, kind == STEEP ? 1 : kind.kind() == Kind.RAMP ? 0.2 : 0.5);
      }
    }
  }

  @Test
  void eachSpeedSettlesAtItsDisplacementATick() {
    double[] metres = {0.5, 0.4, 0.65, 0.9};
    for (Speed s : Speed.values()) {
      assertEquals(metres[s.ordinal()], s.metresPerSecond(), 1e-9, s.name());
      for (double slip : new double[]{0.6, 0.8, 0.98}) {
        double f = EscalatorMotion.friction(slip);
        assertEquals(s.blocksPerTick(), EscalatorMotion.settle(f, 400, s), 1e-9, s + " " + slip);
        double[] push = EscalatorMotion.push(net.minecraft.util.EnumFacing.EAST,
            RunMotion.FORWARD, f, s);
        assertEquals(s.blocksPerTick() * (1 - f), push[0], 1e-12);
      }
      // within five ticks of stepping on, at any speed
      assertTrue(EscalatorMotion.settle(EscalatorMotion.friction(0.6), 5, s)
          > 0.95 * s.blocksPerTick(), s.name());
    }
    assertEquals(Speed.NORMAL.blocksPerTick(), EscalatorMotion.SPEED, 0);
  }

  @Test
  void whatCanBeChangedOnABuiltRunLeavesItsCellsWhereTheyAre() {
    EscalatorOptions o = STEEP.withTwoLanes(true);
    EscalatorOptions changed = o.withSpeed(Speed.SLOW).withRunsDown(true)
        .withRedstoneReverses(true).withBalustrade(EscalatorOptions.Balustrade.STEEL)
        .withFinish(EscalatorOptions.Finish.BLACK).withTrim(EscalatorOptions.Trim.RED);
    assertTrue(o.sameLayout(changed));
    List<RunPlan.Cell> a = EscalatorPlanner.plan(LOW, LOW.add(8, 4, 0), o).cells();
    List<RunPlan.Cell> b = EscalatorPlanner.plan(LOW, LOW.add(8, 4, 0), changed).cells();
    assertFalse(a.isEmpty());
    assertEquals(a.size(), b.size());
    for (int i = 0; i < a.size(); i++) {
      assertEquals(a.get(i).pos, b.get(i).pos);
      assertEquals(a.get(i).shape, b.get(i).shape);
      assertEquals(a.get(i).sides, b.get(i).sides);
    }
    assertFalse(o.sameLayout(o.withSteep(false)));
    assertFalse(o.sameLayout(o.withTwoLanes(false)));
    assertFalse(o.sameLayout(o.withLaneLeft(true)));
    assertFalse(o.sameLayout(o.withKind(Kind.RAMP)));
  }

  @Test
  void expressIsForWalkwaysOnly() {
    EscalatorOptions esc = EscalatorOptions.DEFAULT.withSpeed(Speed.EXPRESS);
    assertFalse(esc.valid());
    assertNull(EscalatorOptions.unpack(esc.pack()));
    assertEquals(Speed.FAST, esc.normalised().speed());
    for (Kind kind : new Kind[]{Kind.WALKWAY, Kind.RAMP}) {
      EscalatorOptions o = esc.withKind(kind);
      assertTrue(o.valid());
      assertEquals(o, EscalatorOptions.unpack(o.pack()));
    }
    assertNull(EscalatorOptions.unpack(1 << 15), "a bit past the layout");
  }

  // --- older runs ---------------------------------------------------------------------------

  @Test
  void optionsPackedBeforeSlopeAndSpeedReadAsOneInTwoAtNormalSpeed() {
    // every value the 12-bit layout could hold
    for (int old = 0; old < 1 << 12; old++) {
      EscalatorOptions o = EscalatorOptions.unpack(old);
      if (o == null) {
        continue;
      }
      assertFalse(o.steep());
      assertEquals(Speed.NORMAL, o.speed());
      assertEquals(old, o.pack(), "packs back the same");
    }
  }

  @Test
  void aCellSavedBeforeSlopeAndSpeedLoadsAsOneInTwoAtNormalSpeed() {
    EscalatorOptions before = EscalatorOptions.DEFAULT.withTwoLanes(true).withRunsDown(true);
    NBTTagCompound c = new NBTTagCompound();
    c.setLong("lo", LOW.toLong());
    c.setLong("hi", LOW.add(11, 4, 0).toLong());
    c.setInteger("op", before.pack() & 0xFFF);
    c.setByte("sh", (byte) CellShape.STEP_0.ordinal());
    c.setByte("sd", (byte) RunPlan.LEFT);
    TileEntityEscalatorCell te = new TileEntityEscalatorCell();
    te.readNBT(c);
    assertFalse(te.options().steep());
    assertEquals(Speed.NORMAL, te.options().speed());
    assertEquals(before, te.options());
    assertNotNull(te.plan().cells());
    assertTrue(te.plan().ok(), "the saved run plans again from its landings");
    // and the look the model draws from names the normal-speed sprite (speed bits clear)
    assertEquals(0, te.look() >> 12 & 3);
  }

  // --- helpers ------------------------------------------------------------------------------

  private static String error(RunPlan p) {
    assertFalse(p.ok(), "expected a refusal, got a plan");
    return p.error().key.substring("csm.escalator.err.".length());
  }

  private static void assertNosingContinuous(RunPlan p) {
    List<RunPlan.Cell> cells = p.cells();
    for (int i = 1; i < cells.size(); i++) {
      RunPlan.Cell a = cells.get(i - 1);
      RunPlan.Cell b = cells.get(i);
      if (a.lane != b.lane) {
        continue;
      }
      assertEquals(a.pos.getY() * 16 + a.shape.nose1(), b.pos.getY() * 16 + b.shape.nose0(),
          1e-4, "at " + i);
    }
  }
}
