package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * A coordinated junction with two side phases in a row in one ring (3, then 4) beside one long
 * phase in the other (8), the layout of a bus phase ahead of the side street. When phase 3 ends
 * before its split is used up, phase 4 follows it at once.
 *
 * <p>Before, phase 4 waited for its own split window: the rings crossed back to the coordinated
 * phases, which came up for a minimum green and were cut again when the window opened, and with
 * splits too tight for that phase 4 was never served at all.</p>
 */
class LagPhaseEarlyStartTest {

  private static final int[] PHASES = {2, 6, 4, 8, 3};
  private static final int CYCLES = 10;
  private static final int WARM_UP = 2;

  private static BlockPos head(int circuit) {
    return new BlockPos(circuit * 10 + 1, 64, 0);
  }

  private static TrafficSignalProgrammedPhasePlan plan(long cycle, long split2, long split3,
      long split4, long split6, long split8, long maxGreen) {
    TrafficSignalProgrammedPhasePlan plan = TrafficSignalProgrammedPhasePlan.createDefault();
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      plan.getPhase(n).setEnabled(false);
    }
    for (int i = 0; i < PHASES.length; i++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(PHASES[i]);
      p.setCircuitIndex(i);
      p.setMovement(TrafficSignalPhaseMovement.THROUGH);
      p.setEnabled(true);
      p.setMinGreen(40L);
      p.setPassage(20L);
      p.setMaxGreen(maxGreen);
      p.setYellow(40L);
      p.setRedClear(20L);
      p.setRecallMode(TrafficSignalRecallMode.MINIMUM);
    }
    TrafficSignalCoordinationPlan co = plan.getCoordination(0);
    co.setMode(TrafficSignalCoordinationMode.COORDINATED);
    co.setCycleLength(cycle);
    co.setCoordinatedPhases(new int[] {2, 6});
    co.setSplit(2, split2);
    co.setSplit(3, split3);
    co.setSplit(4, split4);
    co.setSplit(6, split6);
    co.setSplit(8, split8);
    plan.setManualPatternSlot(0);
    return plan;
  }

  /** What a run showed, counted after the warm-up cycles. */
  private static final class Seen {
    /** Greens started, by index into {@link #PHASES}. */
    final int[] greens = new int[PHASES.length];
    /** The cycle position of each green start, by index into {@link #PHASES}. */
    final List<List<Long>> starts = new ArrayList<>();
    /** Ticks phase 8 was not green while phase 3 or 4 was. */
    long sideAloneTicks;

    Seen() {
      for (int i = 0; i < PHASES.length; i++) {
        starts.add(new ArrayList<>());
      }
    }
  }

  private static Seen run(TrafficSignalProgrammedPhasePlan plan, long cycle, Demand demand) {
    RingBarrierState rb = new RingBarrierState();
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    for (int c = 0; c < PHASES.length; c++) {
      TrafficSignalControllerCircuit circuit = new TrafficSignalControllerCircuit();
      circuit.getThroughSignals().add(head(c));
      circuits.addCircuit(circuit);
    }
    Seen seen = new Seen();
    boolean[] wasGreen = new boolean[PHASES.length];
    for (long t = 0; t < cycle * (WARM_UP + CYCLES); t++) {
      rb.tick(plan, circuits, RingBarrierStateTest.NO_OVERLAPS, t, demand);
      TrafficSignalPhase phase = rb.getLastAppliedPhase();
      boolean[] green = new boolean[PHASES.length];
      for (int i = 0; i < PHASES.length; i++) {
        green[i] = phase != null && phase.getGreenSignals().contains(head(i));
        if (green[i] && !wasGreen[i] && t >= cycle * WARM_UP) {
          seen.greens[i]++;
          seen.starts.get(i).add(t % cycle);
        }
        wasGreen[i] = green[i];
      }
      if (t >= cycle * WARM_UP && (green[2] || green[4]) && !green[3]) {
        seen.sideAloneTicks++;
      }
    }
    return seen;
  }

  private static void assertOncePerCycle(Seen seen, String what) {
    for (int i = 0; i < PHASES.length; i++) {
      assertEquals(CYCLES, seen.greens[i], what + ": greens of phase " + PHASES[i] + " in "
          + CYCLES + " cycles, starting at " + seen.starts.get(i));
    }
  }

  @Test
  void aPhaseFollowsOneThatEndedEarlyWithoutWaitingForItsWindow() {
    // Phase 3 runs 100 ticks of a 200 tick split. Phase 4 used to wait the other 100: the mains
    // came up twice a cycle and phase 4 ran alone with phase 8 red.
    Seen seen = run(plan(600L, 200L, 200L, 200L, 200L, 400L, 100L), 600L, new Demand());
    assertOncePerCycle(seen, "roomy splits");
    assertEquals(0L, seen.sideAloneTicks, "phase 8 stays green beside phases 3 and 4");
  }

  @Test
  void splitsTooTightToComeBackForThePhaseStillServeIt() {
    // The numbers the fault was first seen with: phase 4 was never served.
    Seen seen = run(plan(400L, 140L, 120L, 140L, 140L, 260L, 100L), 400L, new Demand());
    assertOncePerCycle(seen, "tight splits");
  }

  @Test
  void aPhaseThatUsesItsWholeSplitIsNotCutShortForTheNext() {
    // With traffic on every approach phase 3 runs to its force-off, and phase 4 starts where its
    // own window does: the time is only given up when it is not used.
    Demand busy = new Demand();
    for (int c = 0; c < PHASES.length; c++) {
      busy.veh(c, 1, 0, 0);
    }
    Seen seen = run(plan(600L, 200L, 200L, 200L, 200L, 400L, 2000L), 600L, busy);
    assertOncePerCycle(seen, "busy");
    for (long start : seen.starts.get(2)) {
      assertTrue(start >= 395L && start <= 405L,
          "phase 4 starts at its window start (400), not " + start);
    }
  }

  @Test
  void theCoordinatedPhasesKeepTheirPlaceInTheCycle() {
    Seen seen = run(plan(600L, 200L, 200L, 200L, 200L, 400L, 100L), 600L, new Demand());
    List<Long> mains = seen.starts.get(0);
    for (long start : mains) {
      assertEquals(mains.get(0), Long.valueOf(start), "phase 2 starts at one cycle position");
    }
  }
}
