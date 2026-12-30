package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.ServedMovement;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.VehInterval;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import java.util.Random;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Issue #467: a through that runs as an overlap of its own phase 2 and the lagging left 1 behind
 * it blinked yellow for two ticks a cycle under coordination, as phase 2 began to clear. The hold
 * from parent to parent asked for the ring's next phase with the calls accepted that tick, and the
 * left's was accepted only when its permissive window opened, just after.
 */
class CoordinatedOverlapHoldTest {

  private static final long CYCLE = 3000L;
  private static final BlockPos HEAD = new BlockPos(50, 0, 0);

  /**
   * Ring 1 [2, 1, 4], ring 2 [5, 6, 8]: lead-lag lefts, 2 and 6 coordinated, overlap A of 2 and 1
   * on circuit 6. {@code shift} moves the end of phase 2's split, and with it the left's window.
   */
  private static TrafficSignalProgrammedPhasePlan plan(TrafficSignalRecallMode recall,
      long shift) {
    TrafficSignalProgrammedPhasePlan plan = TrafficSignalProgrammedPhasePlan.createDefault();
    int[] phases = {2, 1, 4, 5, 6, 8};
    for (int i = 0; i < phases.length; i++) {
      RingBarrierStateTest.enable(plan, phases[i], i);
      TrafficSignalProgrammedPhase p = plan.getPhase(phases[i]);
      p.setYellow(80L);
      p.setRedClear(20L);
      p.setPassage(40L);
      p.setMinGreen(100L);
      p.setMaxGreen(2000L);
      p.setRecallMode(recall);
    }
    plan.getPhase(1).setMovement(TrafficSignalPhaseMovement.PROTECTED_LEFT);
    plan.getPhase(5).setMovement(TrafficSignalPhaseMovement.PROTECTED_LEFT);
    plan.setRing1Sequence(new int[] {2, 1, 3, 4});
    plan.setRing2Sequence(new int[] {5, 6, 7, 8});
    TrafficSignalCoordinationPlan co = plan.getCoordination();
    co.setMode(TrafficSignalCoordinationMode.COORDINATED);
    co.setCycleLength(CYCLE);
    co.setOffset(0L);
    co.setCoordinatedPhases(new int[] {2, 6});
    co.setSplit(2, 1300L + shift);
    co.setSplit(1, 500L - shift);
    co.setSplit(5, 500L);
    co.setSplit(6, 1300L);
    co.setSplit(4, 1200L);
    co.setSplit(8, 1200L);
    TrafficSignalProgrammedOverlap ov = new TrafficSignalProgrammedOverlap();
    ov.setEnabled(true);
    ov.setOutputCircuitIndex(6);
    ov.setOutputMovement(TrafficSignalPhaseMovement.THROUGH);
    ov.setIncludedPhases(new int[] {2, 1});
    plan.getVehicleOverlaps().add(ov);
    return plan;
  }

  private static TrafficSignalControllerCircuits circuits() {
    TrafficSignalControllerCircuits ckts = RingBarrierStateTest.circuits(7);
    ckts.getCircuit(6).getThroughSignals().add(HEAD);
    return ckts;
  }

  /** What the overlap's head shows. */
  private static VehInterval head(RingBarrierState rb) {
    TrafficSignalPhase shown = rb.getLastAppliedPhase();
    return shown.getGreenSignals().contains(HEAD) ? VehInterval.GREEN
        : shown.getYellowSignals().contains(HEAD) ? VehInterval.YELLOW : VehInterval.RED;
  }

  private static boolean serving(ServedMovement m, int phase) {
    return m != null && m.phaseNumber == phase && m.vehicle != VehInterval.RED;
  }

  @Test
  @DisplayName("coordination: an overlap of a through and its lagging left stays green from one "
      + "to the other, wherever the left's window opens (issue #467)")
  void staysGreenFromThroughToLaggingLeft() {
    for (long step : new long[] {1L, 2L}) {
      for (long shift : new long[] {0L, 1L, 2L, 5L}) {
        RingBarrierState rb = new RingBarrierState();
        TrafficSignalProgrammedPhasePlan plan = plan(TrafficSignalRecallMode.MAXIMUM, shift);
        TrafficSignalControllerCircuits ckts = circuits();
        int changes = 0;
        for (long t = 0; t < CYCLE * 5; t += step) {
          rb.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, new Demand());
          ServedMovement m1 = rb.getLastServed(1);
          if (t < CYCLE || m1 == null) {
            continue;
          }
          String at = "step " + step + ", shift " + shift + ", cycle position " + t % CYCLE;
          if (m1.phaseNumber == 2) {
            assertTrue(head(rb) == VehInterval.GREEN,
                "the overlap must stay green while phase 2 clears into phase 1: " + head(rb)
                    + " at " + at);
            changes += m1.vehicle == VehInterval.YELLOW ? 1 : 0;
          }
        }
        assertTrue(changes > 0, "phase 2 must have cleared into phase 1");
      }
    }
  }

  @Test
  @DisplayName("coordination: under changing demand the overlap never runs beside the cross "
      + "street, never drops its yellow and never goes from yellow back to green")
  void neverCarriesAGreenOverTheBarrier() {
    for (int seed = 0; seed < 60; seed++) {
      Random random = new Random(seed);
      RingBarrierState rb = new RingBarrierState();
      TrafficSignalProgrammedPhasePlan plan =
          plan(TrafficSignalRecallMode.NONE, random.nextInt(400) - 200);
      TrafficSignalControllerCircuits ckts = circuits();
      Demand demand = new Demand();
      VehInterval was = null;
      for (long t = 0; t < CYCLE * 8; t += 2) {
        if (random.nextInt(60) == 0) {
          demand = new Demand();
          for (int c = 0; c < 6; c++) {
            int waiting = random.nextInt(2);
            boolean left = c == 1 || c == 3;
            demand.veh(c, left ? 0 : waiting, left ? waiting : 0, 0);
          }
        }
        rb.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, demand);
        VehInterval is = head(rb);
        String at = "seed " + seed + ", t=" + t;
        boolean cross = serving(rb.getLastServed(1), 4) || serving(rb.getLastServed(2), 8);
        assertFalse(cross && is != VehInterval.RED,
            "overlap " + is + " beside the cross street at " + at);
        assertFalse(was == VehInterval.GREEN && is == VehInterval.RED,
            "overlap green straight to red at " + at);
        assertFalse(was == VehInterval.YELLOW && is == VehInterval.GREEN,
            "overlap yellow straight back to green at " + at);
        was = is;
      }
    }
  }
}
