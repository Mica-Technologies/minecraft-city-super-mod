package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Issue #445: on a live ADVANCED controller the heads of a NORMAL overlap whose only included
 * phase is 6 went green to red with no yellow, and at once the heads of the overlap of phase 5
 * (same ring) went red to green.
 *
 * <p>This replays that controller's own program: ring 1 [2, 1, 3, 4], ring 2 [5, 6, 7, 8] with
 * 1, 3, 7 and 8 disabled, FREE, phases 2, 5 and 6 on MIN recall, three NORMAL overlaps (phase 6
 * on circuit 4, phase 2 on circuit 5, phase 5 on circuit 6), two detector-triggered emergency
 * preempts (dwell 2 + 5, dwell 6) and a transit priority plan on phase 5. The circuits carry the
 * head counts the controller had. The engine is ticked every 2 ticks, as the controller does.</p>
 *
 * <p>Every phase the engine hands back is held to three rules, head by head:</p>
 * <ol>
 *   <li>no vehicle head goes from green straight to red;</li>
 *   <li>an overlap's heads show what its only included phase's heads show;</li>
 *   <li>nothing that conflicts is green together: phase 5 or its overlap with phase 6 or its
 *       overlap, and the side street (phase 4) with anything on the main street.</li>
 * </ol>
 *
 * <p>The running engine keeps all three through free running under changing demand, both
 * preempts, priority calls, pattern changes, a start out of flash (power on), and a restart that
 * takes over from the phase on display ({@link RingBarrierState#beginAfter}: what an NBT write
 * to a running controller does), including the program write that was made to this controller
 * (eight circuits and four overlaps down to seven and three).</p>
 *
 * <p>The one thing that breaks them is a fresh engine started over a live display without
 * {@code beginAfter}, which is what {@code TileEntityTrafficSignalController.resetController}
 * (any panel edit, a link or unlink, a mode change, a cleared fault, a stale phase cache format)
 * and, before the fix, a chunk load did. The last test pins down what a reset does instead (the
 * start-up flash); {@link ChunkLoadAdoptionTest} what a chunk load does (it adopts the saved
 * ring stage, or clears from the display, and never flashes).</p>
 */
class OverlapClearanceReplayTest {

  /** The controller's {@code tcAdv} as read back for the issue, up to its overlaps. */
  private static final String PLAN_HEAD = "{\"cos\":{\"tods\":[6,9,15,19]},\"cop\":[{\"md\":0,"
      + "\"cy\":1800,\"of\":0,\"cp\":[2,6],\"sp\":{}},{\"md\":0,\"cy\":1800,\"of\":0,"
      + "\"cp\":[2,6],\"sp\":{}},{\"md\":0,\"cy\":1800,\"of\":0,\"cp\":[2,6],\"sp\":{}}],"
      + "\"r2\":[5,6,7,8],\"pe\":[{\"sc\":[],\"tk\":[],\"td\":1,\"mb\":100,\"md\":200,\"ty\":1,"
      + "\"ex\":[],\"en\":1,\"dw\":[2,5],\"tc\":0,\"tm\":0},{\"sc\":[],\"tk\":[],\"td\":1,"
      + "\"mb\":100,\"md\":200,\"ty\":1,\"ex\":[],\"en\":1,\"dw\":[6],\"tc\":1,\"tm\":0}],"
      + "\"r1\":[2,1,3,4],\"coe\":0,\"ph\":["
      + "{\"dg\":0,\"ci\":-1,\"tr\":0,\"ai\":0,\"en\":0,\"rc\":40,\"mv\":0,\"wk\":140,\"n\":1,"
      + "\"rg\":1,\"pp\":0,\"pr\":0,\"ba\":0,\"x2\":0,\"ye\":70,\"rm\":0,\"de\":0,\"t4\":0,"
      + "\"pa\":40,\"pc\":200,\"mn\":0,\"xi\":0,\"mg\":100,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":600,\"fo\":0},"
      + "{\"dg\":60,\"ci\":0,\"tr\":0,\"ai\":0,\"en\":1,\"rc\":40,\"mv\":0,\"wk\":140,\"n\":2,"
      + "\"rg\":1,\"pp\":0,\"pr\":0,\"ba\":0,\"x2\":0,\"ye\":80,\"rm\":1,\"de\":0,\"t4\":0,"
      + "\"pa\":0,\"pc\":220,\"mn\":0,\"xi\":0,\"mg\":400,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":600,\"fo\":2},"
      + "{\"dg\":0,\"ci\":-1,\"tr\":0,\"ai\":0,\"en\":0,\"rc\":40,\"mv\":0,\"wk\":140,\"n\":3,"
      + "\"rg\":1,\"pp\":0,\"pr\":0,\"ba\":1,\"x2\":0,\"ye\":70,\"rm\":0,\"de\":0,\"t4\":0,"
      + "\"pa\":40,\"pc\":200,\"mn\":0,\"xi\":0,\"mg\":100,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":600,\"fo\":0},"
      + "{\"dg\":60,\"ci\":3,\"tr\":0,\"ai\":0,\"en\":1,\"rc\":80,\"mv\":0,\"wk\":140,\"n\":4,"
      + "\"rg\":1,\"pp\":0,\"pr\":0,\"ba\":1,\"x2\":0,\"ye\":80,\"rm\":0,\"de\":0,\"t4\":0,"
      + "\"pa\":0,\"pc\":220,\"mn\":0,\"xi\":0,\"mg\":160,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":400,\"fo\":2},"
      + "{\"dg\":0,\"ci\":2,\"tr\":0,\"ai\":0,\"en\":1,\"rc\":40,\"mv\":2,\"wk\":140,\"n\":5,"
      + "\"rg\":2,\"pp\":0,\"pr\":0,\"ba\":0,\"x2\":0,\"ye\":80,\"rm\":1,\"de\":0,\"t4\":0,"
      + "\"pa\":0,\"pc\":220,\"mn\":0,\"xi\":0,\"mg\":100,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":240,\"fo\":2},"
      + "{\"dg\":60,\"ci\":1,\"tr\":0,\"ai\":0,\"en\":1,\"rc\":40,\"mv\":0,\"wk\":140,\"n\":6,"
      + "\"rg\":2,\"pp\":0,\"pr\":0,\"ba\":0,\"x2\":0,\"ye\":80,\"rm\":1,\"de\":0,\"t4\":0,"
      + "\"pa\":0,\"pc\":220,\"mn\":0,\"xi\":0,\"mg\":300,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":600,\"fo\":2},"
      + "{\"dg\":0,\"ci\":-1,\"tr\":0,\"ai\":0,\"en\":0,\"rc\":40,\"mv\":0,\"wk\":140,\"n\":7,"
      + "\"rg\":2,\"pp\":0,\"pr\":0,\"ba\":1,\"x2\":0,\"ye\":70,\"rm\":0,\"de\":0,\"t4\":0,"
      + "\"pa\":40,\"pc\":200,\"mn\":0,\"xi\":0,\"mg\":100,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":600,\"fo\":0},"
      + "{\"dg\":0,\"ci\":-1,\"tr\":0,\"ai\":0,\"en\":0,\"rc\":40,\"mv\":0,\"wk\":140,\"n\":8,"
      + "\"rg\":2,\"pp\":0,\"pr\":0,\"ba\":1,\"x2\":0,\"ye\":70,\"rm\":0,\"de\":0,\"t4\":0,"
      + "\"pa\":40,\"pc\":200,\"mn\":0,\"xi\":0,\"mg\":100,\"cs\":0,\"lc\":0,\"bk\":0,\"rw\":0,"
      + "\"xg\":600,\"fo\":0}],"
      + "\"pri\":{\"td\":1,\"mc\":2,\"ph\":5,\"en\":0,\"ex\":200,\"er\":200,\"qj\":0,\"tc\":0,"
      + "\"tm\":0},\"ov\":[";

  /** The overlaps at the time of the report: bikes, eastbound bus lane, bus crossings. */
  private static final String OVERLAPS = overlap(6, 4) + "," + overlap(2, 5) + ","
      + overlap(5, 6);

  /**
   * The overlaps of the program first written to this controller, on eight circuits: bikes and
   * the westbound bus lane with phase 6, the eastbound bus lane with 2, the bus crossings with
   * 5. The later write took the westbound bus lane's circuit out and moved the last two down.
   */
  private static final String EARLIER_OVERLAPS = overlap(6, 4) + "," + overlap(6, 5) + ","
      + overlap(2, 6) + "," + overlap(5, 7);

  private static final String PLAN_TAIL =
      "],\"co\":{\"md\":0,\"cy\":1800,\"of\":0,\"cp\":[2,6],\"sp\":{}}}";

  private static String overlap(int included, int circuit) {
    return "{\"in\":[" + included + "],\"oc\":" + circuit + ",\"md\":[],\"tg\":0,\"ty\":0,"
        + "\"om\":1,\"lg\":0,\"en\":1,\"pm\":[]}";
  }

  /** The controller ticks ADVANCED every 2 ticks. */
  static final long STEP = 2L;

  static final int C_PH2 = 0;
  static final int C_PH6 = 1;
  static final int C_PH5 = 2;
  static final int C_PH4 = 3;
  static final int C_OV6 = 4;
  static final int C_OV2 = 5;
  static final int C_OV5 = 6;
  private static final int CIRCUITS = 7;

  // The heads, named for what they are. x is the group, z the head within it.
  static final List<BlockPos> EB_THROUGH = heads(0, 2);
  static final BlockPos WB_KERB = new BlockPos(1, 64, 0);
  static final BlockPos WB_OUTER = new BlockPos(1, 64, 1);
  static final BlockPos WB_INNER = new BlockPos(1, 64, 2);
  static final BlockPos WB_BAY = new BlockPos(1, 64, 3);
  static final List<BlockPos> EB_LEFT = heads(2, 1);
  static final List<BlockPos> SIDE_STREET = heads(3, 2);
  static final List<BlockPos> BIKES = heads(4, 7);
  static final List<BlockPos> EB_BUS = heads(5, 1);
  static final List<BlockPos> BUS_CROSSINGS = heads(6, 5);
  static final List<BlockPos> WB_WALK = heads(7, 2);
  static final List<BlockPos> WB_BUTTONS = heads(8, 2);
  static final List<BlockPos> SIDE_WALK = heads(9, 6);
  static final List<BlockPos> SIDE_BUTTONS = heads(10, 6);

  private static List<BlockPos> heads(int group, int count) {
    List<BlockPos> list = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      list.add(new BlockPos(group, 64, i));
    }
    return list;
  }

  /**
   * The plan from the issue. A JSON dump loses the NBT types: every number array in the plan is
   * an int array on the controller, so they are typed back here ({@code [6]} to {@code [I;6]});
   * the lists of compounds are left alone.
   */
  private static TrafficSignalProgrammedPhasePlan plan(String overlaps, boolean priority)
      throws Exception {
    String typed = (PLAN_HEAD + overlaps + PLAN_TAIL)
        .replaceAll(":\\[(?!\\{)([^\\]]*)\\]", ":[I;$1]");
    NBTTagCompound adv = JsonToNBT.getTagFromJson(typed);
    if (priority) {
      adv.getCompoundTag("pri").setBoolean("en", true);
    }
    return TrafficSignalProgrammedPhasePlan.fromNBT(adv);
  }

  static TrafficSignalProgrammedPhasePlan plan(boolean priority) throws Exception {
    return plan(OVERLAPS, priority);
  }

  /** The circuits with the heads the controller reported (7 circuits). */
  static TrafficSignalControllerCircuits circuits() {
    TrafficSignalControllerCircuits ckts = RingBarrierStateTest.circuits(CIRCUITS);
    ckts.getCircuit(C_PH2).getThroughSignals().addAll(EB_THROUGH);
    ckts.getCircuit(C_PH6).getThroughSignals()
        .addAll(Arrays.asList(WB_KERB, WB_OUTER, WB_INNER));
    ckts.getCircuit(C_PH6).getPedestrianSignals().addAll(WB_WALK);
    ckts.getCircuit(C_PH6).getPedestrianAccessorySignals().addAll(WB_BUTTONS);
    ckts.getCircuit(C_PH5).getLeftSignals().addAll(EB_LEFT);
    ckts.getCircuit(C_PH4).getThroughSignals().addAll(SIDE_STREET);
    ckts.getCircuit(C_PH4).getPedestrianSignals().addAll(SIDE_WALK);
    ckts.getCircuit(C_PH4).getPedestrianAccessorySignals().addAll(SIDE_BUTTONS);
    ckts.getCircuit(C_OV6).getProtectedSignals().addAll(BIKES);
    ckts.getCircuit(C_OV2).getProtectedSignals().addAll(EB_BUS);
    ckts.getCircuit(C_OV5).getProtectedSignals().addAll(BUS_CROSSINGS);
    return ckts;
  }

  /** The eight circuits of the program first written: see {@link #EARLIER_OVERLAPS}. */
  private static TrafficSignalControllerCircuits earlierCircuits() {
    TrafficSignalControllerCircuits ckts = RingBarrierStateTest.circuits(8);
    ckts.getCircuit(0).getThroughSignals().addAll(EB_THROUGH);
    ckts.getCircuit(1).getThroughSignals().addAll(Arrays.asList(WB_INNER, WB_BAY));
    ckts.getCircuit(1).getRightSignals().add(WB_OUTER);
    ckts.getCircuit(1).getPedestrianSignals().addAll(WB_WALK);
    ckts.getCircuit(1).getPedestrianAccessorySignals().addAll(WB_BUTTONS);
    ckts.getCircuit(2).getLeftSignals().addAll(EB_LEFT);
    ckts.getCircuit(3).getThroughSignals().addAll(SIDE_STREET);
    ckts.getCircuit(3).getPedestrianSignals().addAll(SIDE_WALK);
    ckts.getCircuit(3).getPedestrianAccessorySignals().addAll(SIDE_BUTTONS);
    ckts.getCircuit(4).getProtectedSignals().addAll(BIKES);
    ckts.getCircuit(5).getProtectedSignals().add(WB_KERB);
    ckts.getCircuit(6).getProtectedSignals().addAll(EB_BUS);
    ckts.getCircuit(7).getProtectedSignals().addAll(BUS_CROSSINGS);
    return ckts;
  }

  private static char category(Integer indication) {
    if (indication == null) {
      return '?';
    }
    if (TrafficSignalPhase.isGreenIndication(indication)
        || indication == TrafficSignalPhase.INDICATION_FYA) {
      return 'G';
    }
    if (indication == AbstractBlockControllableSignal.SIGNAL_YELLOW) {
      return 'Y';
    }
    if (TrafficSignalPhase.isRedIndication(indication)) {
      return 'R';
    }
    return 'O';
  }

  /** What the heads of each of the seven circuits show: one letter per circuit. */
  static final class Display {
    final char[] circuit = new char[CIRCUITS];
    final Map<BlockPos, Integer> heads;

    Display(TrafficSignalPhase phase, TrafficSignalControllerCircuits ckts, String at) {
      heads = phase.resolveVehicleSignalStates();
      for (int c = 0; c < CIRCUITS; c++) {
        TrafficSignalControllerCircuit ck = ckts.getCircuit(c);
        List<BlockPos> group = new ArrayList<>(ck.getThroughSignals());
        group.addAll(ck.getLeftSignals());
        group.addAll(ck.getProtectedSignals());
        char shown = 0;
        for (BlockPos pos : group) {
          char one = category(heads.get(pos));
          assertTrue(shown == 0 || shown == one,
              at + ": the heads of circuit " + c + " disagree with each other");
          shown = one;
        }
        circuit[c] = shown;
      }
    }

    boolean green(int c) {
      return circuit[c] == 'G';
    }

    @Override
    public String toString() {
      return "ph2=" + circuit[C_PH2] + " ph6=" + circuit[C_PH6] + " ph5=" + circuit[C_PH5]
          + " ph4=" + circuit[C_PH4] + " ov6=" + circuit[C_OV6] + " ov2=" + circuit[C_OV2]
          + " ov5=" + circuit[C_OV5];
    }
  }

  /** Holds every phase the engine hands back to the three rules. */
  static final class Monitor {
    final TrafficSignalControllerCircuits ckts;
    final String name;
    TrafficSignalPhase shown;
    Display display;
    long changes;

    Monitor(TrafficSignalControllerCircuits ckts, String name) {
      this.ckts = ckts;
      this.name = name;
    }

    /** Takes the display over from another engine's, without judging it. */
    void seed(TrafficSignalPhase phase) {
      shown = phase;
      display = phase == null ? null : new Display(phase, ckts, name + " seed");
    }

    /** Returns what is wrong with {@code next} after what was shown, or null. */
    String judge(TrafficSignalPhase next, long t) {
      String at = name + " t=" + t;
      Display now = new Display(next, ckts, at);
      String was = display == null ? "nothing" : display.toString();
      String fault = null;
      if (shown != null) {
        // (a) head by head, and with the controller's own conflict monitor
        for (Map.Entry<BlockPos, Integer> e : display.heads.entrySet()) {
          if (category(e.getValue()) == 'G' && category(now.heads.get(e.getKey())) == 'R') {
            fault = "head " + e.getKey() + " went green to red with no yellow";
            break;
          }
        }
        if (fault == null) {
          fault = TrafficSignalControllerTickerUtilities.findSkippedClearance(shown, next, ckts);
        }
      }
      // (b) an overlap shows what its only included phase shows
      if (fault == null && now.circuit[C_OV6] != now.circuit[C_PH6]) {
        fault = "the phase 6 overlap disagrees with phase 6's heads";
      }
      if (fault == null && now.circuit[C_OV2] != now.circuit[C_PH2]) {
        fault = "the phase 2 overlap disagrees with phase 2's heads";
      }
      if (fault == null && now.circuit[C_OV5] != now.circuit[C_PH5]) {
        fault = "the phase 5 overlap disagrees with phase 5's heads";
      }
      // (c) nothing that conflicts is green together
      if (fault == null && (now.green(C_OV5) || now.green(C_PH5))
          && (now.green(C_OV6) || now.green(C_PH6))) {
        fault = "phase 5 (or its overlap) is green beside phase 6 (or its overlap)";
      }
      if (fault == null && now.green(C_PH4) && (now.green(C_PH2) || now.green(C_PH5)
          || now.green(C_PH6) || now.green(C_OV2) || now.green(C_OV5) || now.green(C_OV6))) {
        fault = "the side street is green beside the main street";
      }
      shown = next;
      display = now;
      changes++;
      return fault == null ? null : at + ": " + fault + "\n  was " + was + "\n  now " + now;
    }

    void observe(TrafficSignalPhase next, long t) {
      if (next == null) {
        return; // unchanged: the controller writes nothing
      }
      String fault = judge(next, t);
      assertNull(fault, fault);
    }
  }

  /** Changing demand: cars, pedestrians, and detector calls for the preempts and priority. */
  static final class Traffic {
    final Random random;
    final boolean vehicles;
    final boolean preempts;
    final boolean transit;
    Demand demand = new Demand();
    long preempt0Until = -1L;
    long preempt1Until = -1L;
    long transitUntil = -1L;
    int preemptRuns;
    int transitRuns;

    Traffic(long seed, boolean vehicles, boolean preempts, boolean transit) {
      this.random = new Random(seed);
      this.vehicles = vehicles;
      this.preempts = preempts;
      this.transit = transit;
    }

    Demand at(long t) {
      if (t % 20L != 0L) {
        return demand;
      }
      Demand d = new Demand();
      boolean on = vehicles;
      d.veh(C_PH2, on && random.nextInt(3) == 0 ? 2 : 0, 0, 0);
      d.veh(C_PH6, on && random.nextInt(3) == 0 ? 2 : 0, 0, 0);
      d.veh(C_PH5, 0, on && random.nextInt(4) == 0 ? 1 : 0, 0);
      d.veh(C_PH4, on && random.nextInt(6) == 0 ? 1 : 0, 0, 0);
      if (on && random.nextInt(25) == 0) {
        d.ped(C_PH6);
      }
      if (on && random.nextInt(25) == 0) {
        d.ped(C_PH4);
      }
      if (preempts) {
        if (t > preempt0Until && t > preempt1Until && random.nextInt(60) == 0) {
          long length = 20L + 20L * random.nextInt(30);
          if (random.nextBoolean()) {
            preempt0Until = t + length;
          } else {
            preempt1Until = t + length;
          }
          if (random.nextInt(5) == 0) {
            // the other one called while the first is still running
            preempt0Until = Math.max(preempt0Until, t + 20L * random.nextInt(30));
            preempt1Until = Math.max(preempt1Until, t + 20L * random.nextInt(30));
          }
          preemptRuns++;
        }
        d.summaries.get(C_PH2).withPreemptDetectorCalls(t <= preempt0Until ? 1 : 0);
        d.summaries.get(C_PH6).withPreemptDetectorCalls(t <= preempt1Until ? 1 : 0);
      }
      if (transit) {
        if (t > transitUntil && random.nextInt(30) == 0) {
          transitUntil = t + 20L + 20L * random.nextInt(20);
          transitRuns++;
        }
        d.summaries.get(C_PH2).withTransitDetectorCalls(t <= transitUntil ? 1 : 0);
      }
      demand = d;
      return d;
    }
  }

  @Test
  @DisplayName("the issue's plan loads as the controller had it")
  void planLoads() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = plan(false);
    assertNull(plan.validate(circuits()), "the plan is valid on these circuits");
    assertNull(plan(EARLIER_OVERLAPS, false).validate(earlierCircuits()));
    assertArrayEquals(new int[] {2, 1, 3, 4}, plan.getRingSequence(1));
    assertArrayEquals(new int[] {5, 6, 7, 8}, plan.getRingSequence(2));
    assertFalse(plan.getCoordination().isCoordinated(), "FREE");
    for (int n : new int[] {1, 3, 7, 8}) {
      assertFalse(plan.getPhase(n).isActive(), "phase " + n + " is disabled");
    }
    assertEquals(C_PH2, plan.getPhase(2).getCircuitIndex());
    assertEquals(C_PH4, plan.getPhase(4).getCircuitIndex());
    assertEquals(C_PH5, plan.getPhase(5).getCircuitIndex());
    assertEquals(C_PH6, plan.getPhase(6).getCircuitIndex());
    assertEquals(TrafficSignalPhaseMovement.PROTECTED_LEFT, plan.getPhase(5).getMovement());
    assertEquals(100L, plan.getPhase(5).getMinGreen());
    assertEquals(240L, plan.getPhase(5).getMaxGreen());
    assertEquals(80L, plan.getPhase(5).getYellow());
    assertEquals(40L, plan.getPhase(5).getRedClear());
    assertEquals(300L, plan.getPhase(6).getMinGreen());
    assertEquals(60L, plan.getPhase(6).getDelayedGreen());
    assertEquals(TrafficSignalRecallMode.MINIMUM, plan.getPhase(5).getRecallMode());
    assertEquals(TrafficSignalRecallMode.MINIMUM, plan.getPhase(6).getRecallMode());
    assertEquals(TrafficSignalRecallMode.MINIMUM, plan.getPhase(2).getRecallMode());
    assertEquals(TrafficSignalRecallMode.NONE, plan.getPhase(4).getRecallMode());
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    assertEquals(3, ovs.size());
    int[][] included = {{6}, {2}, {5}};
    int[] out = {C_OV6, C_OV2, C_OV5};
    for (int i = 0; i < 3; i++) {
      assertTrue(ovs.get(i).isActive());
      assertArrayEquals(included[i], ovs.get(i).getIncludedPhases());
      assertEquals(out[i], ovs.get(i).getOutputCircuitIndex());
      assertEquals(TrafficSignalOverlapType.NORMAL, ovs.get(i).getType());
      assertEquals(TrafficSignalPhaseMovement.LEFT, ovs.get(i).getOutputMovement());
      assertEquals(0L, ovs.get(i).getTrailGreen());
      assertEquals(0L, ovs.get(i).getLeadGreen());
    }
    assertEquals(2, plan.getPreempts().size());
    assertArrayEquals(new int[] {2, 5}, plan.getPreempts().get(0).getDwellPhases());
    assertArrayEquals(new int[] {6}, plan.getPreempts().get(1).getDwellPhases());
    for (TrafficSignalPreempt pe : plan.getPreempts()) {
      assertTrue(pe.isActive());
      assertTrue(pe.isTriggerOnDetectors(), "called by a detector, not by a sensor zone");
      assertEquals(TrafficSignalPreemptType.EMERGENCY, pe.getType());
    }
    assertFalse(plan.getPriorities().get(0).isRunnable(), "transit priority is disabled");
    assertTrue(plan(true).getPriorities().get(0).isRunnable());
    assertEquals(5, plan(true).getPriorities().get(0).getTransitPhase());
  }

  /** Runs one engine under {@code traffic}, every phase held to the rules. */
  private static Monitor run(String name, TrafficSignalProgrammedPhasePlan plan, Traffic traffic,
      long ticks, boolean changePatterns, boolean outOfFlash) {
    TrafficSignalControllerCircuits ckts = circuits();
    Monitor monitor = new Monitor(ckts, name);
    RingBarrierState rb = new RingBarrierState();
    if (outOfFlash) {
      rb.beginOnRestPhases();
    }
    Random patterns = new Random(99L);
    boolean[] greenSeen = new boolean[CIRCUITS];
    for (long t = 0L; t < ticks; t += STEP) {
      if (changePatterns && t % 400L == 0L) {
        plan.setManualPatternSlot(patterns.nextInt(4) - 1);
        plan.setPatternChangeAtBarrier(patterns.nextBoolean());
        rb.setPatternSwitchOn(patterns.nextBoolean());
      }
      monitor.observe(
          rb.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, traffic.at(t)), t);
      if (t == 0L && outOfFlash) {
        assertEquals("ph2=G ph6=G ph5=R ph4=R ov6=G ov2=G ov5=R", monitor.display.toString(),
            "out of flash the rings come up on the rest phases, 2 and 6");
      }
      for (int c = 0; c < CIRCUITS; c++) {
        greenSeen[c] |= monitor.display != null && monitor.display.green(c);
      }
    }
    for (int c = 0; c < CIRCUITS; c++) {
      if (c != C_PH4 || traffic.vehicles) {
        assertTrue(greenSeen[c], name + ": circuit " + c + " was green at some point");
      }
    }
    assertTrue(monitor.changes > 100L, name + ": the display changed (" + monitor.changes + ")");
    return monitor;
  }

  @Test
  @DisplayName("free running on recalls alone, and under changing demand: every overlap clears "
      + "through yellow with its phase, and phase 5's and phase 6's are never green together")
  void freeRunningKeepsTheRules() throws Exception {
    run("recalls only", plan(false), new Traffic(1L, false, false, false), 60_000L, false,
        false);
    for (long seed = 1L; seed <= 6L; seed++) {
      run("demand seed " + seed, plan(false), new Traffic(seed, true, false, false), 120_000L,
          false, false);
    }
  }

  @Test
  @DisplayName("a start out of flash (power on) comes up on phases 2 and 6 and keeps the rules")
  void startOutOfFlashKeepsTheRules() throws Exception {
    run("out of flash, recalls only", plan(false), new Traffic(1L, false, false, false),
        30_000L, false, true);
    run("out of flash, demand", plan(false), new Traffic(7L, true, true, false), 60_000L, false,
        true);
  }

  @Test
  @DisplayName("both preempts, entered and left at any point of the cycle, keep the rules")
  void preemptsKeepTheRules() throws Exception {
    int runs = 0;
    for (long seed = 1L; seed <= 8L; seed++) {
      Traffic traffic = new Traffic(100L + seed, seed % 2L == 0L, true, false);
      run("preempt seed " + seed, plan(false), traffic, 120_000L, false, false);
      runs += traffic.preemptRuns;
    }
    assertTrue(runs > 200, "preempts ran (" + runs + ")");
  }

  @Test
  @DisplayName("transit priority calls on phase 5, enabled or (as on the controller) disabled, "
      + "keep the rules, with and without the preempts")
  void priorityCallsKeepTheRules() throws Exception {
    int runs = 0;
    for (long seed = 1L; seed <= 6L; seed++) {
      Traffic traffic = new Traffic(200L + seed, true, seed % 2L == 0L, true);
      run("priority seed " + seed, plan(true), traffic, 120_000L, false, false);
      runs += traffic.transitRuns;
      run("disabled priority seed " + seed, plan(false),
          new Traffic(200L + seed, true, seed % 2L == 0L, true), 60_000L, false, false);
    }
    assertTrue(runs > 200, "transit calls ran (" + runs + ")");
  }

  @Test
  @DisplayName("pattern changes (by hand, by switch, at the cycle or at the barrier) keep the "
      + "rules")
  void patternChangesKeepTheRules() throws Exception {
    for (long seed = 1L; seed <= 4L; seed++) {
      run("pattern seed " + seed, plan(false),
          new Traffic(300L + seed, true, seed % 2L == 0L, false), 120_000L, true, false);
    }
  }

  /** How a fresh engine is started over a display another engine left. */
  private enum Start {
    /** {@code restartAdvancedRuntime}: an NBT write or a plan import on a running controller. */
    TAKE_OVER,
    /** {@code resetController} and a chunk load: nothing is told to the new engine. */
    BARE
  }

  /** What the fresh engines' first phases did over one stretch of start points. */
  private static final class ColdStarts {
    int points;
    int snapped;
    int reportedPattern;
    int reportedPatternWithPhase6StillGreen;
    String firstSnap;
  }

  /**
   * Runs an engine on recalls alone on {@code oldPlan} and, at every tick of two full ring 2
   * cycles, starts a fresh engine on the issue's plan over what it shows. A
   * {@link Start#TAKE_OVER} start is held to all three rules from its first phase; a
   * {@link Start#BARE} one has its first phase counted and is held to the rules after it.
   */
  private static ColdStarts coldStarts(Start start, TrafficSignalProgrammedPhasePlan oldPlan,
      TrafficSignalControllerCircuits oldCkts) throws Exception {
    TrafficSignalProgrammedPhasePlan plan = plan(false);
    TrafficSignalControllerCircuits ckts = circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    ColdStarts result = new ColdStarts();
    for (long t = 0L; t < 6000L + 1400L; t += STEP) {
      TrafficSignalPhase p = old.tick(oldPlan, oldCkts, RingBarrierStateTest.NO_OVERLAPS, t,
          none);
      shown = p != null ? p : shown;
      if (t < 6000L) {
        continue;
      }
      result.points++;
      Monitor monitor = new Monitor(ckts, start + " start at " + t);
      monitor.seed(shown);
      Display before = monitor.display;
      RingBarrierState fresh = new RingBarrierState();
      if (start == Start.TAKE_OVER) {
        fresh.beginAfter(shown);
        fresh.beginOnRestPhases();
      }
      boolean first = true;
      for (long u = t + STEP; u < t + 1600L; u += STEP) {
        TrafficSignalPhase q =
            fresh.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none);
        if (q == null) {
          continue;
        }
        if (start == Start.TAKE_OVER || !first) {
          // after its first phase even a bare start is an ordinary running engine
          monitor.observe(q, u);
          continue;
        }
        first = false;
        String fault = monitor.judge(q, u);
        if (fault != null) {
          result.snapped++;
          if (result.firstSnap == null) {
            result.firstSnap = fault;
          }
        }
        Display after = monitor.display;
        // What was reported: phase 6's overlap green to red, phase 5's overlap red to green.
        if (before.circuit[C_OV6] == 'G' && after.circuit[C_OV6] == 'R'
            && before.circuit[C_OV5] == 'R' && after.circuit[C_OV5] == 'G') {
          result.reportedPattern++;
          assertEquals('G', before.circuit[C_PH2], "phase 2 was green before");
          assertEquals('G', after.circuit[C_PH2], "phase 2's car heads stay green across it");
          assertEquals('G', after.circuit[C_OV2], "and so does phase 2's overlap");
          if (after.circuit[C_PH6] == 'G') {
            result.reportedPatternWithPhase6StillGreen++;
          }
        }
      }
    }
    return result;
  }

  @Test
  @DisplayName("a restart that takes over from the display (beginAfter, as an NBT write to a "
      + "running controller does) keeps the rules at every point of the cycle")
  void takingOverFromTheDisplayKeepsTheRules() throws Exception {
    ColdStarts result = coldStarts(Start.TAKE_OVER, plan(false), circuits());
    assertEquals(700, result.points);
  }

  @Test
  @DisplayName("the program write made to this controller (eight circuits and four overlaps "
      + "down to seven and three), taken over at every point of the cycle, keeps the rules")
  void programWriteOverTheEarlierProgramKeepsTheRules() throws Exception {
    ColdStarts result =
        coldStarts(Start.TAKE_OVER, plan(EARLIER_OVERLAPS, false), earlierCircuits());
    assertEquals(700, result.points);
  }

  @Test
  @DisplayName("the engine itself, started bare over a live display, shows the reported fault: "
      + "phase 6's overlap green to red with no yellow and phase 5's overlap green in the same "
      + "tick (issue #445). This is why the controller never starts it that way")
  void engineStartedBareOverALiveDisplayIsTheReportedFault() throws Exception {
    ColdStarts result = coldStarts(Start.BARE, plan(false), circuits());
    assertEquals(700, result.points);
    // The engine starts on the first barrier's first called phases, 2 and 5, whatever was
    // showing. Started while phase 6 is green, that is the report, except that phase 6's own
    // heads go red with its overlap.
    assertTrue(result.reportedPattern > 0,
        "a bare cold start while phase 6 is green drops its overlap with no yellow and brings "
            + "phase 5's overlap up at once");
    assertNotNull(result.firstSnap);
    assertTrue(result.snapped >= result.reportedPattern);
    // The engine cannot show the overlap red and its phase green: the car heads that stay
    // green through a bare cold start are phase 2's.
    assertEquals(0, result.reportedPatternWithPhase6StillGreen,
        "phase 6's own heads never stay green while its overlap drops");
  }

  @Test
  @DisplayName("a controller reset over a live display goes through the start-up flash from "
      + "every point of the cycle, and the engine that follows comes up on the rest phases and "
      + "keeps the rules; a chunk load does not flash")
  void resetOverALiveDisplayGoesThroughFlash() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = plan(false);
    TrafficSignalControllerCircuits ckts = circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    int points = 0;
    for (long t = 0L; t < 6000L + 1400L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
      if (t < 6000L) {
        continue;
      }
      points++;
      // The controller's decision for a reset (the engine is running): flash first. A chunk
      // load (the phase on display came back from NBT, the engine did not) takes over from the
      // display instead, without a flash (ChunkLoadAdoptionTest).
      assertTrue(TrafficSignalStartupFlash.restartsThroughFlash(
          TrafficSignalControllerMode.ADVANCED, TrafficSignalControllerMode.ADVANCED, false,
          shown != null), "a restart at " + t + " flashes first");
      assertTrue(TrafficSignalStartupFlash.adoptsOnChunkLoad(
          TrafficSignalControllerMode.ADVANCED, TrafficSignalControllerMode.ADVANCED, false,
          shown != null), "a chunk load at " + t + " takes over from the display");
      long flashEnds = TrafficSignalStartupFlash.armedUntil(TrafficSignalControllerMode.ADVANCED,
          t);
      assertTrue(TrafficSignalStartupFlash.isActive(flashEnds, t));
      assertFalse(TrafficSignalStartupFlash.isActive(flashEnds, flashEnds));
      // Leaving flash resets the controller, so nothing is on display for the new engine to
      // be judged against, and ADVANCED comes up on the rest phases.
      assertTrue(TrafficSignalStartupFlash.resumesOnPrimaryGreen(
          TrafficSignalControllerMode.FLASH, TrafficSignalControllerMode.ADVANCED, false));
      assertFalse(TrafficSignalStartupFlash.restartsThroughFlash(
          TrafficSignalControllerMode.ADVANCED, TrafficSignalControllerMode.ADVANCED, false,
          false), "out of flash there is no second flash");
      Monitor monitor = new Monitor(ckts, "restart through flash at " + t);
      RingBarrierState fresh = new RingBarrierState();
      fresh.beginOnRestPhases();
      boolean first = true;
      for (long u = flashEnds; u < flashEnds + 1600L; u += STEP) {
        TrafficSignalPhase q =
            fresh.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none);
        if (q == null) {
          continue;
        }
        monitor.observe(q, u);
        if (first) {
          first = false;
          assertEquals("ph2=G ph6=G ph5=R ph4=R ov6=G ov2=G ov5=R", monitor.display.toString(),
              "out of the flash the rings come up on the rest phases, 2 and 6");
        }
      }
      assertFalse(first, "the new engine showed a phase");
    }
    assertEquals(700, points);
  }
}
