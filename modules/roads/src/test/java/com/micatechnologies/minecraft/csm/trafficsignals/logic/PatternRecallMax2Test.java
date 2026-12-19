package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * What a pattern carries besides its omits (issue #442): the phases that time MAX 2 while it
 * runs, and a recall for a phase in place of the phase's own. A free junction, main road on
 * phases 2 and 6 and side street on 4 and 8, run on pattern 1 and pattern 2 and changed between
 * them.
 */
class PatternRecallMax2Test {

  private static final int[] PHASES = {2, 6, 4, 8};
  private static final long MIN_GREEN = 60L;
  private static final long MAX_1 = 200L;
  private static final long MAX_2 = 600L;

  private static BlockPos head(int circuit) {
    return new BlockPos(circuit * 10 + 1, 64, 0);
  }

  /** Mains on minimum recall, the side street on demand, both patterns free. */
  private static TrafficSignalProgrammedPhasePlan plan() {
    TrafficSignalProgrammedPhasePlan plan = TrafficSignalProgrammedPhasePlan.createDefault();
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      plan.getPhase(n).setEnabled(false);
    }
    for (int i = 0; i < PHASES.length; i++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(PHASES[i]);
      p.setCircuitIndex(i);
      p.setMovement(TrafficSignalPhaseMovement.THROUGH);
      p.setEnabled(true);
      p.setMinGreen(MIN_GREEN);
      p.setPassage(20L);
      p.setMaxGreen(MAX_1);
      p.setMax2(MAX_2);
      p.setYellow(40L);
      p.setRedClear(20L);
      p.setRecallMode(i < 2 ? TrafficSignalRecallMode.MINIMUM : TrafficSignalRecallMode.NONE);
    }
    plan.setManualPatternSlot(0);
    return plan;
  }

  /** The lengths of the greens each phase showed, and what must never be seen. */
  private static final class Run {
    final RingBarrierState rb = new RingBarrierState();
    final TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    final List<List<Long>> greens = new ArrayList<>();
    final long[] since = new long[PHASES.length];
    final int[] was = new int[PHASES.length];   // 0 red, 1 yellow, 2 green
    long t;

    Run() {
      for (int c = 0; c < PHASES.length; c++) {
        TrafficSignalControllerCircuit circuit = new TrafficSignalControllerCircuit();
        circuit.getThroughSignals().add(head(c));
        circuits.addCircuit(circuit);
        greens.add(new ArrayList<>());
      }
    }

    void run(TrafficSignalProgrammedPhasePlan plan, Demand demand, long ticks) {
      for (long end = t + ticks; t < end; t++) {
        rb.tick(plan, circuits, RingBarrierStateTest.NO_OVERLAPS, t, demand);
        TrafficSignalPhase phase = rb.getLastAppliedPhase();
        for (int i = 0; i < PHASES.length; i++) {
          int now = phase == null ? 0 : phase.getGreenSignals().contains(head(i)) ? 2
              : phase.getYellowSignals().contains(head(i)) ? 1 : 0;
          assertFalse(was[i] == 0 && now == 1, "phase " + PHASES[i] + " red to yellow at " + t);
          assertFalse(was[i] == 2 && now == 0, "phase " + PHASES[i] + " green to red at " + t);
          if (now == 2 && was[i] != 2) {
            since[i] = t;
          } else if (now != 2 && was[i] == 2) {
            long length = t - since[i];
            assertTrue(length >= MIN_GREEN, "phase " + PHASES[i] + " green for " + length
                + " ticks, ended at " + t);
            greens.get(i).add(length);
          }
          was[i] = now;
        }
      }
    }

    /** The greens of a phase that ended since {@code from}. */
    List<Long> clear() {
      List<Long> all = new ArrayList<>();
      for (List<Long> g : greens) {
        all.addAll(g);
        g.clear();
      }
      return all;
    }
  }

  private static Demand busy() {
    Demand demand = new Demand();
    for (int c = 0; c < PHASES.length; c++) {
      demand.veh(c, 1, 0, 0);
    }
    return demand;
  }

  /** A green held to a maximum: the tick it is seen to end is one after the one it was cut. */
  private static void assertMaximum(long maximum, long longest, String what) {
    assertTrue(Math.abs(longest - maximum) <= 2L, what + ": longest green " + longest
        + " ticks, maximum " + maximum);
  }

  private static void assertMaximum(long maximum, long longest) {
    assertMaximum(maximum, longest, "green");
  }

  private static long longest(List<Long> greens) {
    long max = 0;
    for (long g : greens) {
      max = Math.max(max, g);
    }
    return max;
  }

  @Test
  void aFreePatternTimesMax2OnThePhasesItSelects() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    plan.getCoordination(1).setMax2Phase(2, true);
    plan.getCoordination(1).setMax2Phase(6, true);
    Run run = new Run();
    run.run(plan, busy(), 4000L);
    assertMaximum(MAX_1, longest(run.greens.get(0)), "main road on pattern 1: MAX 1");
    assertMaximum(MAX_1, longest(run.greens.get(2)), "side street on pattern 1: MAX 1");
    run.clear();

    plan.setManualPatternSlot(1);
    run.run(plan, busy(), 1500L);   // the change, and the green it lands in
    run.clear();
    run.run(plan, busy(), 6000L);
    assertMaximum(MAX_2, longest(run.greens.get(0)), "main road on pattern 2: MAX 2");
    assertMaximum(MAX_2, longest(run.greens.get(1)), "the other main phase too");
    assertMaximum(MAX_1, longest(run.greens.get(2)), "side street was not selected: MAX 1");

    plan.setManualPatternSlot(0);
    run.run(plan, busy(), 1500L);
    run.clear();
    run.run(plan, busy(), 4000L);
    assertMaximum(MAX_1, longest(run.greens.get(0)), "back on pattern 1: MAX 1 again");
  }

  @Test
  void aPhaseWithNoMax2KeepsMax1WhenSelected() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    plan.getPhase(2).setMax2(0L);
    plan.getPhase(6).setMax2(0L);
    plan.getCoordination(0).setMax2Phase(2, true);
    plan.getCoordination(0).setMax2Phase(6, true);
    Run run = new Run();
    run.run(plan, busy(), 4000L);
    assertMaximum(MAX_1, longest(run.greens.get(0)));
  }

  @Test
  void aPatternGivesAPhaseRecallAndTakesItAway() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    plan.getCoordination(1).setRecallOverride(4, TrafficSignalRecallMode.MINIMUM);
    plan.getCoordination(1).setRecallOverride(8, TrafficSignalRecallMode.MINIMUM);
    Run run = new Run();
    Demand quiet = new Demand();
    run.run(plan, quiet, 3000L);
    assertTrue(run.greens.get(2).isEmpty(), "pattern 1, nobody waiting: side street not served");

    plan.setManualPatternSlot(1);
    run.run(plan, quiet, 3000L);
    assertTrue(run.greens.get(2).size() >= 3, "pattern 2 recalls the side street: "
        + run.greens.get(2));
    assertTrue(run.greens.get(3).size() >= 3, "and its other phase: " + run.greens.get(3));

    plan.setManualPatternSlot(0);
    run.run(plan, quiet, 600L);   // whatever was running finishes
    run.clear();
    run.run(plan, quiet, 3000L);
    assertTrue(run.greens.get(2).isEmpty(), "back on pattern 1: on demand only again");
  }

  @Test
  void aPatternCanTakeAPhasesOwnRecallAway() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    plan.getPhase(4).setRecallMode(TrafficSignalRecallMode.MINIMUM);
    plan.getPhase(8).setRecallMode(TrafficSignalRecallMode.MINIMUM);
    plan.getCoordination(1).setRecallOverride(4, TrafficSignalRecallMode.NONE);
    plan.getCoordination(1).setRecallOverride(8, TrafficSignalRecallMode.NONE);
    Run run = new Run();
    Demand quiet = new Demand();
    run.run(plan, quiet, 3000L);
    assertTrue(run.greens.get(2).size() >= 3, "the phase's own recall on pattern 1");
    plan.setManualPatternSlot(1);
    run.run(plan, quiet, 600L);
    run.clear();
    run.run(plan, quiet, 3000L);
    assertTrue(run.greens.get(2).isEmpty(), "pattern 2 says none: " + run.greens.get(2));
    // and a car still gets it, as it does on a phase with no recall
    run.run(plan, new Demand().veh(2, 1, 0, 0), 1000L);
    assertFalse(run.greens.get(2).isEmpty(), "a waiting car is still served");
  }

  @Test
  void maximumRecallFromAPatternHoldsTheGreenToItsMaximum() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    plan.getCoordination(0).setRecallOverride(4, TrafficSignalRecallMode.MAXIMUM);
    plan.getCoordination(0).setRecallOverride(8, TrafficSignalRecallMode.MAXIMUM);
    Run run = new Run();
    run.run(plan, new Demand(), 4000L);
    assertMaximum(MAX_1, longest(run.greens.get(2)), "side street runs to its maximum");
  }

  @Test
  void aPlanThatSetsNeitherSavesAsItAlwaysDid() {
    NBTTagCompound saved = plan().toNBT();
    assertFalse(saved.getCompoundTag("co").hasKey("m2"));
    assertFalse(saved.getCompoundTag("co").hasKey("rc"));
    TrafficSignalCoordinationPlan empty =
        TrafficSignalCoordinationPlan.fromNBT(new NBTTagCompound());
    assertArrayEquals(new int[0], empty.getMax2Phases());
    assertFalse(empty.hasRecallOverrides());
  }

  @Test
  void bothSurviveASaveInEveryPattern() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    for (int slot = 0; slot < TrafficTimeOfDaySchedule.SLOT_COUNT; slot++) {
      plan.getCoordination(slot).setMax2Phase(2 + slot, true);
      plan.getCoordination(slot).setRecallOverride(8 - slot,
          TrafficSignalRecallMode.values()[slot]);
    }
    TrafficSignalProgrammedPhasePlan loaded =
        TrafficSignalProgrammedPhasePlan.fromNBT(plan.toNBT());
    for (int slot = 0; slot < TrafficTimeOfDaySchedule.SLOT_COUNT; slot++) {
      TrafficSignalCoordinationPlan co = loaded.getCoordination(slot);
      assertArrayEquals(new int[] {2 + slot}, co.getMax2Phases(), "pattern " + (slot + 1));
      for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
        if (n == 8 - slot) {
          assertEquals(TrafficSignalRecallMode.values()[slot], co.getRecallOverride(n));
        } else {
          assertNull(co.getRecallOverride(n), "pattern " + (slot + 1) + " phase " + n);
        }
      }
    }
  }

  @Test
  void numbersThatAreNotPhasesAreIgnored() {
    TrafficSignalCoordinationPlan co = new TrafficSignalCoordinationPlan();
    co.setMax2Phases(new int[] {0, 9, -3, 4});
    co.setRecallOverride(0, TrafficSignalRecallMode.MAXIMUM);
    co.setRecallOverride(9, TrafficSignalRecallMode.MAXIMUM);
    assertArrayEquals(new int[] {4}, co.getMax2Phases());
    assertFalse(co.hasRecallOverrides());
    assertNull(co.getRecallOverride(12));
  }

  @Test
  void thePlanJsonCarriesBothAndAPlanWithoutThemKeepsTheControllers() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = plan();
    plan.getCoordination(1).setMax2Phases(new int[] {2, 6});
    plan.getCoordination(1).setRecallOverride(4, TrafficSignalRecallMode.SOFT);
    String json = AdvancedPlanJson.export(plan, null, 20L, 60L, "t");
    TrafficSignalProgrammedPhasePlan back =
        AdvancedPlanJson.apply(json, TrafficSignalProgrammedPhasePlan.createDefault()).plan;
    assertArrayEquals(new int[] {2, 6}, back.getCoordination(1).getMax2Phases());
    assertEquals(TrafficSignalRecallMode.SOFT, back.getCoordination(1).getRecallOverride(4));
    assertNull(back.getCoordination(1).getRecallOverride(8));

    // a plan written by a tool that knows neither leaves the controller's own alone
    String without = json.replaceAll("\"max2Phases\"\\s*:\\s*\\[[^\\]]*\\]\\s*,?", "")
        .replaceAll("\"recallOverrides\"\\s*:\\s*\\{[^}]*\\}\\s*,?", "")
        .replaceAll(",(\\s*})", "$1");
    assertFalse(without.contains("max2Phases") || without.contains("recallOverrides"));
    TrafficSignalProgrammedPhasePlan kept = AdvancedPlanJson.apply(without, back).plan;
    assertArrayEquals(new int[] {2, 6}, kept.getCoordination(1).getMax2Phases());
    assertEquals(TrafficSignalRecallMode.SOFT, kept.getCoordination(1).getRecallOverride(4));
  }
}
