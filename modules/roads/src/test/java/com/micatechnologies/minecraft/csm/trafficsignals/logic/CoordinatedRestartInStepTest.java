package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.ServedMovement;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.VehInterval;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Issue #408: a program written to a live ADVANCED controller restarts the engine
 * ({@code TileEntityTrafficSignalController.restartAdvancedRuntime}: a fresh engine,
 * {@code beginAfter} the phase on display, {@code beginOnRestPhases}). When the new plan was
 * COORDINATED, the rings came up on the rest phases wherever the background cycle stood, and the
 * coordinated phase then dwelled most of a cycle to get back in step: MAX-recalled phases, the
 * coordinated one included, went without a green for two or three cycles after every write.
 *
 * <p>A cold start had a milder form of the same fault: started late in the coordinated phase's
 * window, the coordinated phase came up with a walk or a minimum green it could not finish by
 * its yield point, dwelled round the whole cycle, and the other barrier went unserved for one
 * cycle. Both now join the cycle in step.</p>
 *
 * <p>A chunk load of an engine already in step adopts the stage it was saving
 * ({@link RingBarrierState#beginAdopting}) and must stay in step the same way.</p>
 *
 * <p>The program is the one from the issue, a one-way x two-way junction: ring 1 [1, 2, 4],
 * ring 2 [6, 7, 8], cycle 1500, offset 48, phase 4 coordinated (window 739-1500), every enabled
 * phase on MAX recall, no detection. The engine is ticked every 2 ticks, as the controller does
 * in ADVANCED. Each start point is checked from the first coordination cycle that begins after
 * the rings start (after the changeover clearance, for a write): every phase must be green in
 * every such cycle, and the coordinated phase must never stay green through the whole of the
 * other barrier's time in any cycle (the whole-cycle dwell of the issue).</p>
 */
class CoordinatedRestartInStepTest {

  private static final String PROGRAM = "{r1:[I;1,2,3,4],r2:[I;5,6,7,8],coe:0b,"
      + "co:{md:1,cy:1500L,of:48L,cp:[I;4],sp:{\"1\":220L,\"2\":519L,\"4\":761L,\"6\":739L,"
      + "\"7\":541L,\"8\":220L}},"
      + "ph:[{n:1,rg:1,ba:0,ci:3,mv:2,en:1b,fo:2,mg:100L,pa:40L,xg:220L,ye:80L,rc:40L,wk:0L,"
      + "pc:0L,dg:0L,rm:2,pr:0b,rw:0b,pp:0},"
      + "{n:2,rg:1,ba:0,ci:0,mv:0,en:1b,fo:2,mg:300L,pa:40L,xg:519L,ye:80L,rc:40L,wk:100L,"
      + "pc:261L,dg:0L,rm:2,pr:1b,rw:0b,pp:0},"
      + "{n:3,rg:1,ba:1,ci:-1,en:0b},"
      + "{n:4,rg:1,ba:1,ci:2,mv:0,en:1b,fo:2,mg:300L,pa:40L,xg:761L,ye:80L,rc:40L,wk:100L,"
      + "pc:280L,dg:60L,rm:2,pr:1b,rw:0b,pp:0},"
      + "{n:5,rg:2,ba:0,ci:-1,en:0b},"
      + "{n:6,rg:2,ba:0,ci:1,mv:0,en:1b,fo:2,mg:300L,pa:40L,xg:739L,ye:80L,rc:40L,wk:100L,"
      + "pc:261L,dg:0L,rm:2,pr:1b,rw:0b,pp:0},"
      + "{n:7,rg:2,ba:1,ci:6,mv:4,en:1b,fo:2,mg:100L,pa:40L,xg:541L,ye:80L,rc:40L,wk:100L,"
      + "pc:280L,dg:0L,rm:2,pr:1b,rw:0b,pp:0},"
      + "{n:8,rg:2,ba:1,ci:4,mv:3,en:1b,fo:2,mg:100L,pa:40L,xg:220L,ye:80L,rc:40L,wk:0L,"
      + "pc:0L,dg:0L,rm:2,pr:0b,rw:0b,pp:0}],"
      + "ov:[{en:1b,oc:5,om:1,ty:0,in:[I;7],tg:0L,lg:0L,md:[I;],cp:0,pm:[I;]}],pe:[],"
      + "pri:{en:0b,tc:0,tm:0,ph:2,ex:200L,er:200L,mc:2,td:1b,qj:0L}}";

  /** The enabled phases, every one on MAX recall. */
  private static final int[] PHASES = {1, 2, 4, 6, 7, 8};
  private static final int COORDINATED_PHASE = 4;
  private static final long OFFSET = 48L;
  private static final long STEP = 2L;
  /** How long the old (FREE) program runs before the write. */
  private static final long FREE_RUN = 6000L;
  private static final int SWITCH_POINTS = 40;
  /** Coordination cycles run after the one the write lands in. */
  private static final int CYCLES_RUN = 5;

  static TrafficSignalProgrammedPhasePlan plan(long cycle, boolean coordinated)
      throws Exception {
    NBTTagCompound adv = JsonToNBT.getTagFromJson(PROGRAM);
    adv.getCompoundTag("co").setLong("cy", cycle);
    adv.getCompoundTag("co").setInteger("md", coordinated
        ? TrafficSignalCoordinationMode.COORDINATED.toNBT()
        : TrafficSignalCoordinationMode.FREE.toNBT());
    return TrafficSignalProgrammedPhasePlan.fromNBT(adv);
  }

  private static TrafficSignalControllerCircuits circuits(TrafficSignalProgrammedPhasePlan plan) {
    int count = AltoCorridorPlans.circuitCount(plan);
    TrafficSignalControllerCircuits ckts = RingBarrierStateTest.circuits(count);
    for (int c = 0; c < count; c++) {
      ckts.getCircuit(c).getThroughSignals().add(new BlockPos(c, 64, 0));
    }
    return ckts;
  }

  private static boolean green(ServedMovement m, int phase) {
    return m != null && m.phaseNumber == phase && m.vehicle == VehInterval.GREEN;
  }

  /** One changeover: green ticks per phase per coordination cycle, and what is checked. */
  private static final class Run {
    /** Index 0 is the cycle the write lands in. */
    final long[][] greens = new long[CYCLES_RUN + 1][PHASES.length];
    /** The first cycle that begins after the rings start. */
    int firstChecked;
    /** Whether the coordinated phase was green through the whole of the other barrier's time. */
    boolean dwelled;
    /** For a reload: whether the saved stage was adopted. */
    boolean adopted;
  }

  /** How the engine that is checked comes to run the coordinated plan. */
  enum Start {
    /** A cold start at the switch point. */
    COLD,
    /** A program write from the FREE plan at the switch point (issue #408). */
    RESTART,
    /** A chunk load at the switch point of an engine that has run the plan since tick 0. */
    RELOAD
  }

  /**
   * Runs one changeover. {@code restart}: run the FREE program first and restart onto the
   * coordinated one as the controller does; otherwise cold-start the coordinated program at the
   * same moment.
   */
  private static Run run(long cycle, long switchAt, Start start) throws Exception {
    boolean restart = start == Start.RESTART;
    TrafficSignalProgrammedPhasePlan free = plan(cycle, false);
    TrafficSignalProgrammedPhasePlan coord = plan(cycle, true);
    TrafficSignalControllerCircuits ckts = circuits(coord);
    Demand none = new Demand();
    TrafficSignalPhase shown = null;
    RingBarrierState rb = new RingBarrierState();
    long ringsStart = switchAt;
    if (restart) {
      RingBarrierState old = new RingBarrierState();
      for (long t = 0; t < switchAt; t += STEP) {
        TrafficSignalPhase p = old.tick(free, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
        shown = p != null ? p : shown;
      }
      rb.beginAfter(shown);
      rb.beginOnRestPhases();
      ringsStart += RingBarrierState.outputClearanceYellow(coord)
          + RingBarrierState.entryClearanceRed(coord);
    }
    TrafficSignalPhase reloadFirst = null;
    boolean reloaded = false;
    Run run = new Run();
    if (start == Start.RELOAD) {
      RingBarrierState old = new RingBarrierState();
      for (long t = 0; t < switchAt; t += STEP) {
        TrafficSignalPhase p = old.tick(coord, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
        shown = p != null ? p : shown;
      }
      ChunkLoadAdoptionTest.Reload r = ChunkLoadAdoptionTest.reload(old.servedState(), shown,
          true, coord, ckts, switchAt, none);
      rb = r.engine;
      run.adopted = r.adopted;
      reloadFirst = r.first;
      reloaded = true;
      if (!r.adopted) {
        ringsStart += RingBarrierState.outputClearanceYellow(coord)
            + RingBarrierState.entryClearanceRed(coord);
      } else {
        assertNull(r.first, "switch at " + switchAt + ": the reload changes nothing");
      }
    }
    long firstCycle = Math.floorDiv(switchAt - OFFSET, cycle);
    run.firstChecked =
        (int) (Math.floorDiv(ringsStart - OFFSET + cycle - 1, cycle) - firstCycle);
    TrafficSignalPhase prev = shown;
    long end = (firstCycle + CYCLES_RUN + 1) * cycle + OFFSET;
    // Barrier A (phases 1, 2 and 6) holds the start of the cycle; phase 4 is barrier B's.
    long barrierA = cycle * 739L / 1500L;
    long[] coordInA = new long[CYCLES_RUN + 1];
    for (long t = switchAt; t < end; t += STEP) {
      TrafficSignalPhase p = reloaded && t == switchAt ? reloadFirst
          : rb.tick(coord, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      if (p != null) {
        if (prev != null) {
          String skipped =
              TrafficSignalControllerTickerUtilities.findSkippedClearance(prev, p, ckts);
          assertNull(skipped, "switch at " + switchAt + ", t=" + t + ": " + skipped);
        }
        prev = p;
      }
      int c = (int) (Math.floorDiv(t - OFFSET, cycle) - firstCycle);
      for (int i = 0; i < PHASES.length; i++) {
        if (green(rb.getLastServed(1), PHASES[i]) || green(rb.getLastServed(2), PHASES[i])) {
          run.greens[c][i] += STEP;
        }
      }
      if (green(rb.getLastServed(1), COORDINATED_PHASE)
          && Math.floorMod(t - OFFSET, cycle) < barrierA) {
        coordInA[c] += STEP;
        run.dwelled |= coordInA[c] >= barrierA - STEP;
      }
    }
    return run;
  }

  private static String table(Run run) {
    StringBuilder sb = new StringBuilder();
    for (int c = 0; c < run.greens.length; c++) {
      sb.append("\n  cycle n+").append(c);
      for (int i = 0; i < PHASES.length; i++) {
        sb.append(' ').append(PHASES[i]).append('=').append(run.greens[c][i]);
      }
      if (c == run.firstChecked) {
        sb.append("   <- checked from here");
      }
    }
    return sb.toString();
  }

  /** The start points that miss a phase or dwell the coordinated phase, with their tables. */
  private static List<String> failures(long cycle, Start start) throws Exception {
    return failures(cycle, start, new int[1]);
  }

  /** {@link #failures(long, Start)}, counting the reloads that adopted in {@code adopted[0]}. */
  private static List<String> failures(long cycle, Start start, int[] adopted)
      throws Exception {
    List<String> bad = new ArrayList<>();
    for (int k = 0; k < SWITCH_POINTS; k++) {
      long switchAt = FREE_RUN + k * cycle / SWITCH_POINTS;
      switchAt -= switchAt % STEP;
      Run run = run(cycle, switchAt, start);
      adopted[0] += run.adopted ? 1 : 0;
      boolean missed = false;
      for (int c = run.firstChecked; c < run.greens.length; c++) {
        for (long g : run.greens[c]) {
          missed |= g == 0L;
        }
      }
      if (missed || run.dwelled) {
        bad.add("switch at local " + Math.floorMod(switchAt - OFFSET, cycle)
            + (run.dwelled ? ", phase " + COORDINATED_PHASE + " dwelled through barrier A" : "")
            + ":" + table(run));
      }
    }
    return bad;
  }

  @Test
  @DisplayName("a cold start onto a coordinated plan joins the cycle in step at every start "
      + "point: no whole-cycle dwell, every MAX-recall phase green in every cycle after it")
  void coldStartJoinsInStep() throws Exception {
    for (long cycle : new long[] {1500L, 3000L}) {
      List<String> bad = failures(cycle, Start.COLD);
      assertTrue(bad.isEmpty(), "cycle " + cycle + ": " + bad.size() + " of " + SWITCH_POINTS
          + " start points fail:" + String.join("\n", bad));
    }
  }

  @Test
  @DisplayName("a program write onto a coordinated plan joins the cycle in step at every switch "
      + "point: no whole-cycle dwell, every MAX-recall phase, the coordinated one included, "
      + "green in every cycle after the changeover (issue #408)")
  void restartOntoCoordinatedPlanJoinsInStep() throws Exception {
    for (long cycle : new long[] {1500L, 3000L}) {
      List<String> bad = failures(cycle, Start.RESTART);
      assertTrue(bad.isEmpty(), "cycle " + cycle + ": " + bad.size() + " of " + SWITCH_POINTS
          + " switch points fail:" + String.join("\n", bad));
    }
  }

  @Test
  @DisplayName("a chunk load at every point of a coordinated cycle adopts the saved stage, "
      + "changes nothing on the street and stays in step: no whole-cycle dwell, every "
      + "MAX-recall phase green in every cycle after it")
  void reloadOnACoordinatedPlanStaysInStep() throws Exception {
    for (long cycle : new long[] {1500L, 3000L}) {
      int[] adopted = new int[1];
      List<String> bad = failures(cycle, Start.RELOAD, adopted);
      assertTrue(bad.isEmpty(), "cycle " + cycle + ": " + bad.size() + " of " + SWITCH_POINTS
          + " reload points fail:" + String.join("\n", bad));
      assertTrue(adopted[0] == SWITCH_POINTS, "cycle " + cycle + ": " + adopted[0] + " of "
          + SWITCH_POINTS + " reloads adopted the saved stage");
    }
  }
}
