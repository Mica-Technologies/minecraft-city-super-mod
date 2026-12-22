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
  /** How far an entity on the ground tries to fall a tick (vanilla's -0.0784 motion), px. */
  private static final double GRAVITY_PX = 0.0784 * 16;
  /** A rider's step height, px. */
  private static final double STEP_HEIGHT_PX = 0.6 * 16;

  // --- the steep planner --------------------------------------------------------------------

  @Test
  void aSteepEscalatorClimbsOneBlockInOneWithItsOwnSpacing() {
    for (int rise = 1; rise <= EscalatorPlanner.MAX_ESCALATOR_RISE; rise++) {
      int min = EscalatorPlanner.minLength(STEEP, rise);
      int max = EscalatorPlanner.maxLength(STEEP, rise);
      assertEquals(rise + 3, min);
      assertEquals(rise + 9, max);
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

  /** A run's walking surface along its first lane, px over the world floor, a value a px. */
  private static double[] profile(RunPlan p) {
    List<RunPlan.Cell> cells = p.cells();
    double[] h = new double[(p.length() + 1) * 16];
    for (RunPlan.Cell c : cells) {
      if (c.lane != 0) {
        continue;
      }
      List<float[]> boxes = CellGeometry.localBoxes(c.shape, 0);
      for (float[] b : boxes) {
        for (int u = (int) b[0]; u < (int) b[3]; u++) {
          h[c.along * 16 + u] = c.pos.getY() * 16 + b[4];
        }
      }
    }
    return h;
  }

  /** Where a rider whose centre is at {@code x} px stands: the highest surface under it. */
  private static double standing(double[] h, double x) {
    double top = -Double.MAX_VALUE;
    int from = (int) Math.max(0, Math.floor(x - HALF_WIDTH_PX));
    int to = (int) Math.min(h.length - 1, Math.floor(x + HALF_WIDTH_PX));
    for (int i = from; i <= to; i++) {
      top = Math.max(top, h[i]);
    }
    return top;
  }

  /**
   * Carries a rider over the whole run at a speed, up and down, a tick at a time, and checks every
   * tick's change in height: never more than a pixel on the incline itself (no hop, no drop the
   * ground contact could not follow), and at the two ends no more than the 2.5 px onto the first
   * step a 1 in 2 escalator already has, well inside a rider's step height.
   */
  private static void ride(RunPlan p, Speed speed) {
    double[] h = profile(p);
    for (int i = 1; i < h.length; i++) {
      assertTrue(Math.abs(h[i] - h[i - 1]) <= 2.5 + EPS,
          p.options() + ": the surface breaks at " + i + " px (" + h[i - 1] + " to " + h[i] + ")");
    }
    double step = speed.blocksPerTick() * 16;
    for (int sign : new int[]{1, -1}) {
      double x = sign > 0 ? 8 : h.length - 8;
      double y = standing(h, x);
      while (sign > 0 ? x + step < h.length - 8 : x - step > 8) {
        x += sign * step;
        double next = standing(h, x);
        double dy = next - y;
        String at = p.options() + " " + speed + (sign > 0 ? " up" : " down") + " at " + x;
        assertTrue(dy <= 2.5 + EPS && dy <= STEP_HEIGHT_PX, at + ": climbs " + dy);
        assertTrue(-dy <= 2.5 + EPS, at + ": drops " + -dy);
        int along = (int) (x / 16);
        boolean incline = along > 0 && along < p.length()
            && h[along * 16] != h[along * 16 + 15];
        if (incline) {
          assertTrue(Math.abs(dy) <= 1 + EPS, at + ": " + dy + " on the incline");
          // down the incline the ground contact (gravity's 1.25 px a tick) keeps up
          assertTrue(-dy <= GRAVITY_PX, at + ": leaves the steps");
        }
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
        ride(p, speed);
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
