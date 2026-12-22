package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Kind;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorPlanner.Space;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The run planner, world-free: which landings carry a run, how the incline and flats are laid
 * between them, and what the world check refuses.
 */
class EscalatorPlannerTest {

  private static final BlockPos LOW = new BlockPos(0, 64, 0);
  private static final EscalatorOptions ESC = EscalatorOptions.DEFAULT;
  private static final EscalatorOptions WALK = ESC.withKind(Kind.WALKWAY);
  private static final EscalatorOptions RAMP = ESC.withKind(Kind.RAMP);

  private static RunPlan plan(BlockPos a, BlockPos b, EscalatorOptions o) {
    return EscalatorPlanner.plan(a, b, o);
  }

  private static String error(RunPlan p) {
    assertFalse(p.ok(), "expected a refusal, got a plan");
    return p.error().key.substring("csm.escalator.err.".length());
  }

  // --- escalators -------------------------------------------------------------------------------

  @Test
  void anEscalatorClimbsOneBlockInTwo() {
    int rise = 4;
    BlockPos high = LOW.add(EscalatorPlanner.minLength(Kind.ESCALATOR, rise), rise, 0);
    RunPlan p = plan(LOW, high, ESC);
    assertTrue(p.ok(), String.valueOf(p.error()));
    assertEquals(EnumFacing.EAST, p.facing());
    assertEquals(rise, p.rise());
    List<RunPlan.Cell> cells = p.cells();
    assertEquals(p.length() + 1, cells.size());
    assertEquals(CellShape.LANDING_LOW, cells.get(0).shape);
    assertEquals(LOW, cells.get(0).pos);
    assertEquals(CellShape.LANDING_HIGH, cells.get(cells.size() - 1).shape);
    assertEquals(high, cells.get(cells.size() - 1).pos);
    int steps = 0;
    for (RunPlan.Cell c : cells) {
      if (c.shape.stepped()) {
        steps++;
      }
    }
    assertEquals(EscalatorPlanner.ESCALATOR_RUN * rise, steps);
  }

  @Test
  void theNosingLineIsContinuousFromLandingToLanding() {
    for (Kind kind : new Kind[]{Kind.ESCALATOR, Kind.RAMP}) {
      for (int rise = 1; rise <= 3; rise++) {
        for (int len = EscalatorPlanner.minLength(kind, rise);
            len <= Math.min(EscalatorPlanner.maxLength(kind, rise),
                EscalatorPlanner.minLength(kind, rise) + 6); len++) {
          RunPlan p = plan(LOW, LOW.add(0, rise, len), ESC.withKind(kind));
          assertTrue(p.ok(), kind + " " + rise + "/" + len + ": " + p.error());
          List<RunPlan.Cell> cells = p.cells();
          for (int i = 1; i < cells.size(); i++) {
            RunPlan.Cell a = cells.get(i - 1);
            RunPlan.Cell b = cells.get(i);
            double end = a.pos.getY() * 16 + a.shape.nose1();
            double start = b.pos.getY() * 16 + b.shape.nose0();
            assertEquals(end, start, 1e-4, kind + " " + rise + "/" + len + " at " + i);
            assertEquals(1, Math.abs(b.pos.getZ() - a.pos.getZ()));
          }
        }
      }
    }
  }

  @Test
  void flatsAreSplitBetweenTheEnds() {
    // rise 2: 4 incline cells; 9 apart leaves 8 between, so 4 flats, two each end
    RunPlan p = plan(LOW, LOW.add(9, 2, 0), ESC);
    assertTrue(p.ok());
    List<RunPlan.Cell> c = p.cells();
    assertEquals(CellShape.FLAT, c.get(1).shape);
    assertEquals(CellShape.FLAT, c.get(2).shape);
    assertEquals(CellShape.STEP_0, c.get(3).shape);
    assertEquals(LOW.getY() + 1, c.get(3).pos.getY());
    assertEquals(CellShape.STEP_1, c.get(6).shape);
    assertEquals(LOW.getY() + 2, c.get(6).pos.getY());
    assertEquals(CellShape.FLAT, c.get(7).shape);
    assertEquals(CellShape.FLAT, c.get(8).shape);
    assertEquals(LOW.getY() + 2, c.get(8).pos.getY());
  }

  @Test
  void clickingTheTopFirstPlansTheSameEscalator() {
    BlockPos high = LOW.add(0, 3, -10);
    RunPlan up = plan(LOW, high, ESC);
    RunPlan down = plan(high, LOW, ESC);
    assertTrue(up.ok() && down.ok());
    assertEquals(EnumFacing.NORTH, up.facing());
    assertEquals(up.facing(), down.facing());
    assertEquals(up.low(), down.low());
    assertEquals(up.cells().size(), down.cells().size());
  }

  @Test
  void anEscalatorTooShortOrTooLongIsRefusedWithTheSpanItNeeds() {
    int rise = 3;
    int min = EscalatorPlanner.minLength(Kind.ESCALATOR, rise);
    int max = EscalatorPlanner.maxLength(Kind.ESCALATOR, rise);
    assertEquals(2 * rise + 3, min);
    assertEquals(min - EscalatorPlanner.MIN_FLATS + EscalatorPlanner.MAX_ESCALATOR_FLATS, max);
    RunPlan shortRun = plan(LOW, LOW.add(min - 1, rise, 0), ESC);
    assertEquals("short", error(shortRun));
    assertEquals(min, shortRun.error().args[1]);
    assertEquals("long", error(plan(LOW, LOW.add(max + 1, rise, 0), ESC)));
    assertTrue(plan(LOW, LOW.add(max, rise, 0), ESC).ok());
  }

  @Test
  void anEscalatorNeedsARiseAndAStraightLine() {
    assertEquals("norise", error(plan(LOW, LOW.add(8, 0, 0), ESC)));
    assertEquals("inline", error(plan(LOW, LOW.add(9, 2, 1), ESC)));
    assertEquals("same", error(plan(LOW, LOW.up(3), ESC)));
    assertEquals("toohigh", error(plan(LOW,
        LOW.add(40, EscalatorPlanner.MAX_ESCALATOR_RISE + 1, 0), ESC)));
  }

  // --- long runs --------------------------------------------------------------------------------

  @Test
  void theHighestRunsOfEveryKindCanBePlanned() {
    for (EscalatorOptions o : new EscalatorOptions[]{ESC, ESC.withSteep(true)}) {
      int rise = EscalatorPlanner.MAX_ESCALATOR_RISE;
      RunPlan p = plan(LOW, LOW.add(EscalatorPlanner.minLength(o, rise), rise, 0), o);
      assertTrue(p.ok(), String.valueOf(p.error()));
    }
    int rise = EscalatorPlanner.MAX_RAMP_RISE;
    assertTrue(plan(LOW, LOW.add(EscalatorPlanner.minLength(RAMP, rise), rise, 0), RAMP).ok());
    assertTrue(plan(LOW, LOW.add(EscalatorPlanner.MAX_LENGTH, 0, 0), WALK).ok());
  }

  @Test
  void aCellsNeighboursAreTheOnesBesideItInThePlan() {
    BlockPos[] ends = {LOW.add(70, 20, 0), LOW.add(-70, 20, 0), LOW.add(0, 20, 70),
        LOW.add(0, 20, -70)};
    for (BlockPos high : ends) {
      for (EscalatorOptions o : new EscalatorOptions[]{ESC, ESC.withTwoLanes(true),
          ESC.withTwoLanes(true).withLaneLeft(true)}) {
        RunPlan p = plan(LOW, high, o);
        assertTrue(p.ok(), String.valueOf(p.error()));
        List<RunPlan.Cell> cells = p.cells();
        for (RunPlan.Cell c : cells) {
          Set<BlockPos> want = new HashSet<>();
          for (RunPlan.Cell n : cells) {
            if (n.lane == c.lane && Math.abs(n.along - c.along) == 1
                || n.lane != c.lane && n.along == c.along) {
              want.add(n.pos);
            }
          }
          List<BlockPos> got = EscalatorPlanner.neighbours(p.low(), p.high(), o, c.pos);
          assertEquals(want.size(), got.size());
          assertEquals(want, new HashSet<>(got), c.toString());
        }
        assertTrue(EscalatorPlanner.neighbours(p.low(), p.high(), o, LOW.up(5)).isEmpty());
      }
    }
  }

  // --- walkways ---------------------------------------------------------------------------------

  @Test
  void aLevelWalkwayIsFlatFromLandingToLanding() {
    RunPlan p = plan(LOW, LOW.add(-12, 0, 0), WALK);
    assertTrue(p.ok());
    assertEquals(EnumFacing.WEST, p.facing());
    for (RunPlan.Cell c : p.cells()) {
      assertEquals(LOW.getY(), c.pos.getY());
      assertFalse(c.shape.sloped());
    }
    assertEquals(13, p.cells().size());
  }

  @Test
  void aLevelWalkwayRefusesARiseAndKeepsItsClickOrder() {
    assertEquals("level", error(plan(LOW, LOW.add(10, 1, 0), WALK)));
    RunPlan back = plan(LOW.add(10, 0, 0), LOW, WALK);
    assertEquals(EnumFacing.WEST, back.facing());
    assertEquals("short", error(plan(LOW, LOW.add(2, 0, 0), WALK)));
    assertEquals("long", error(plan(LOW, LOW.add(EscalatorPlanner.MAX_LENGTH + 1, 0, 0), WALK)));
  }

  @Test
  void aRampClimbsOneInFiveAndIsGentlerThanAnEscalator() {
    RunPlan p = plan(LOW, LOW.add(0, 2, EscalatorPlanner.minLength(Kind.RAMP, 2)), RAMP);
    assertTrue(p.ok());
    int ramps = 0;
    for (RunPlan.Cell c : p.cells()) {
      if (c.shape.sloped()) {
        assertFalse(c.shape.stepped());
        ramps++;
      }
    }
    assertEquals(EscalatorPlanner.RAMP_RUN * 2, ramps);
    double rampAngle = Math.toDegrees(Math.atan(1.0 / EscalatorPlanner.RAMP_RUN));
    double escalatorAngle = Math.toDegrees(Math.atan(1.0 / EscalatorPlanner.ESCALATOR_RUN));
    assertTrue(rampAngle <= 12, "a moving walk may not pass 12 degrees: " + rampAngle);
    assertTrue(escalatorAngle > 25 && escalatorAngle <= 30, "escalator " + escalatorAngle);
    assertEquals("toohigh",
        error(plan(LOW, LOW.add(0, EscalatorPlanner.MAX_RAMP_RISE + 1, 30), RAMP)));
  }

  // --- width ------------------------------------------------------------------------------------

  @Test
  void aTwoPersonRunHasALaneBesideTheFirstAndBalustradesOutside() {
    BlockPos high = LOW.add(9, 2, 0);
    RunPlan right = plan(LOW, high, ESC.withTwoLanes(true));
    assertTrue(right.ok());
    int perLane = right.length() + 1;
    assertEquals(2 * perLane, right.cells().size());
    RunPlan.Cell first = right.cells().get(0);
    RunPlan.Cell second = right.cells().get(perLane);
    assertEquals(1, second.lane);
    // climbing east, the right hand is south (+z)
    assertEquals(first.pos.south(), second.pos);
    assertEquals(RunPlan.LEFT, first.sides);
    assertEquals(RunPlan.RIGHT, second.sides);

    RunPlan left = plan(LOW, high, ESC.withTwoLanes(true).withLaneLeft(true));
    RunPlan.Cell leftSecond = left.cells().get(perLane);
    assertEquals(first.pos.north(), leftSecond.pos);
    assertEquals(RunPlan.RIGHT, left.cells().get(0).sides);
    assertEquals(RunPlan.LEFT, leftSecond.sides);

    RunPlan one = plan(LOW, high, ESC);
    assertEquals(RunPlan.LEFT | RunPlan.RIGHT, one.cells().get(0).sides);
    Set<BlockPos> unique = new HashSet<>();
    for (RunPlan.Cell c : right.cells()) {
      assertTrue(unique.add(c.pos), "two cells at " + c.pos);
    }
  }

  // --- the world check --------------------------------------------------------------------------

  /** A world of floor blocks at the landings' level and air everywhere else. */
  private static final class World implements EscalatorPlanner.Probe {

    final Map<BlockPos, Space> overrides = new HashMap<>();
    final Set<BlockPos> floors = new HashSet<>();
    final Set<BlockPos> protectedBlocks = new HashSet<>();

    @Override
    public Space space(BlockPos pos) {
      Space s = overrides.get(pos);
      if (s != null) {
        return s;
      }
      return floors.contains(pos) ? Space.FLOOR : Space.CLEAR;
    }

    @Override
    public boolean mayEdit(BlockPos pos) {
      return !protectedBlocks.contains(pos);
    }
  }

  private static World worldFor(RunPlan p) {
    World w = new World();
    for (RunPlan.Cell c : p.cells()) {
      if (!c.shape.moving()) {
        w.floors.add(c.pos);
      }
    }
    return w;
  }

  @Test
  void aClearSpanPassesTheCheck() {
    RunPlan p = plan(LOW, LOW.add(9, 2, 0), ESC.withTwoLanes(true));
    assertNull(EscalatorPlanner.check(p, worldFor(p)));
  }

  @Test
  void theCheckRefusesObstructionsHeadroomLandingsUnloadedAndProtectedBlocks() {
    RunPlan p = plan(LOW, LOW.add(9, 2, 0), ESC);
    RunPlan.Cell step = p.cells().get(4);

    World blocked = worldFor(p);
    blocked.overrides.put(step.pos, Space.BLOCKED);
    assertEquals("csm.escalator.err.blocked", EscalatorPlanner.check(p, blocked).key);

    World floorInTheWay = worldFor(p);
    floorInTheWay.floors.add(step.pos);
    assertNull(EscalatorPlanner.check(p, floorInTheWay), "a plain block is replaced");

    World lowCeiling = worldFor(p);
    lowCeiling.floors.add(step.pos.up(2));
    RunPlan.Problem head = EscalatorPlanner.check(p, lowCeiling);
    assertNotNull(head);
    assertEquals("csm.escalator.err.headroom", head.key);
    assertEquals(step.pos.up(2), head.pos);

    World noFloor = worldFor(p);
    noFloor.floors.remove(LOW);
    assertEquals("csm.escalator.err.landing", EscalatorPlanner.check(p, noFloor).key);

    World unloaded = worldFor(p);
    unloaded.overrides.put(step.pos.up(), Space.UNLOADED);
    assertEquals("csm.escalator.err.unloaded", EscalatorPlanner.check(p, unloaded).key);

    World claim = worldFor(p);
    claim.protectedBlocks.add(step.pos);
    assertEquals("csm.escalator.err.protected", EscalatorPlanner.check(p, claim).key);
  }

  @Test
  void aRefusedPlanReportsItsOwnErrorFromTheCheck() {
    RunPlan p = plan(LOW, LOW.add(3, 2, 0), ESC);
    assertEquals(p.error(), EscalatorPlanner.check(p, new World()));
  }

  // --- options ----------------------------------------------------------------------------------

  @Test
  void optionsRoundTripAndRejectNonsense() {
    for (Kind k : Kind.values()) {
      for (EscalatorOptions.Balustrade b : EscalatorOptions.Balustrade.values()) {
        for (EscalatorOptions.Finish f : EscalatorOptions.Finish.values()) {
          for (EscalatorOptions.Trim t : EscalatorOptions.Trim.values()) {
            for (int flags = 0; flags < 16; flags++) {
              EscalatorOptions o = new EscalatorOptions(k, (flags & 1) != 0, (flags & 2) != 0,
                  (flags & 4) != 0, (flags & 8) != 0, b, f, t);
              assertEquals(o, EscalatorOptions.unpack(o.pack()));
            }
          }
        }
      }
    }
    assertNull(EscalatorOptions.unpack(3));            // kind 3 does not exist
    assertNull(EscalatorOptions.unpack(3 << 6));       // balustrade 3
    assertNull(EscalatorOptions.unpack(1 << 15));      // a bit past the layout
    assertNull(EscalatorOptions.unpack(-1));
  }
}
