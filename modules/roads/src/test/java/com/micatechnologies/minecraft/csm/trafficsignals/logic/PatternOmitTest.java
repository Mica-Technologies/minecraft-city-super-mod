package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.ServedMovement;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.VehInterval;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Phases a coordination pattern omits and overlaps it turns off (#440): one junction that runs two
 * different signal schemes by time of day.
 *
 * <p>The fixture is a part-time bus lane. Off-peak (pattern 1) the kerb lane is a general lane and
 * its right turn follows the side street by overlap; the bus phase is omitted. In the peak
 * (pattern 2) the bus phase runs and the right-turn overlap is off, because the turn would cross
 * the buses. The two can run in the same barrier, so only the patterns keep them apart, and a
 * change of pattern is where they could meet.</p>
 */
class PatternOmitTest {

  private static final int OFF_PEAK = 0;
  private static final int PEAK = 1;

  /** The bus phase: ring 1, in the side street's barrier. */
  private static final int BUS_PHASE = 3;
  private static final int BUS_CIRCUIT = 4;
  private static final int TURN_CIRCUIT = 5;
  private static final int CIRCUITS = 6;

  private static final int THROUGH = 1;
  private static final int LEFT = 2;
  private static final int RIGHT = 3;

  private static BlockPos head(int circuit, int kind) {
    return new BlockPos(circuit * 10 + kind, 64, 0);
  }

  private static final BlockPos BUS_HEAD = head(BUS_CIRCUIT, LEFT);
  private static final BlockPos TURN_HEAD = head(TURN_CIRCUIT, RIGHT);

  private static TrafficSignalControllerCircuits circuits() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    for (int c = 0; c < CIRCUITS; c++) {
      TrafficSignalControllerCircuit circuit = new TrafficSignalControllerCircuit();
      circuit.getThroughSignals().add(head(c, THROUGH));
      circuit.getLeftSignals().add(head(c, LEFT));
      circuit.getRightSignals().add(head(c, RIGHT));
      circuits.addCircuit(circuit);
    }
    return circuits;
  }

  private static List<BlockPos> heads() {
    List<BlockPos> heads = new ArrayList<>();
    for (int c = 0; c < CIRCUITS; c++) {
      for (int kind = THROUGH; kind <= RIGHT; kind++) {
        heads.add(head(c, kind));
      }
    }
    return heads;
  }

  /**
   * Mains 2 and 6, side street 4 and 8, the bus phase 3 beside phase 8, and a right-turn overlap
   * that follows phase 8. Pattern 1 omits the bus phase; pattern 2 turns the overlap off.
   */
  private static TrafficSignalProgrammedPhasePlan busLanePlan() {
    TrafficSignalProgrammedPhasePlan plan = TrafficSignalProgrammedPhasePlan.createDefault();
    int[][] phaseCircuit = {{2, 0}, {6, 1}, {4, 2}, {8, 3}, {BUS_PHASE, BUS_CIRCUIT}};
    for (int[] pc : phaseCircuit) {
      TrafficSignalProgrammedPhase p = plan.getPhase(pc[0]);
      p.setCircuitIndex(pc[1]);
      p.setEnabled(true);
      p.setMinGreen(60L);
      p.setPassage(30L);
      p.setMaxGreen(300L);
      p.setYellow(60L);
      p.setRedClear(20L);
    }
    TrafficSignalProgrammedOverlap turn = new TrafficSignalProgrammedOverlap();
    turn.setEnabled(true);
    turn.setOutputCircuitIndex(TURN_CIRCUIT);
    turn.setOutputMovement(TrafficSignalPhaseMovement.RIGHT);
    turn.setIncludedPhases(new int[] {8});
    turn.setOffInPattern(PEAK, true);
    plan.getVehicleOverlaps().add(turn);
    plan.getCoordination(OFF_PEAK).setPhaseOmitted(BUS_PHASE, true);
    plan.setManualPatternSlot(OFF_PEAK);
    return plan;
  }

  private static void coordinate(TrafficSignalProgrammedPhasePlan plan, long cycle) {
    for (int slot : new int[] {OFF_PEAK, PEAK}) {
      plan.getCoordination(slot).setMode(TrafficSignalCoordinationMode.COORDINATED);
      plan.getCoordination(slot).setCycleLength(cycle);
    }
  }

  private static Demand everyApproachCalling() {
    Demand d = new Demand();
    for (int c = 0; c < CIRCUITS; c++) {
      d.veh(c, 1, 1, 1);
    }
    return d;
  }

  private static char colour(TrafficSignalPhase phase, BlockPos pos) {
    if (phase == null) {
      return '?';
    }
    if (phase.getGreenSignals().contains(pos) || phase.getFlashingGreenSignals().contains(pos)) {
      return 'G';
    }
    if (phase.getFyaSignals().contains(pos)) {
      return 'F';
    }
    if (phase.getYellowSignals().contains(pos)) {
      return 'Y';
    }
    if (phase.getRedSignals().contains(pos) || phase.getRedAmberSignals().contains(pos)) {
      return 'R';
    }
    return '-';
  }

  /**
   * Runs an engine a tick at a time and holds it to what must be true on every tick whatever the
   * patterns are doing: no head goes from green to red without a yellow or from red to yellow,
   * and the bus head and the right-turn head are never both out of red.
   */
  private static final class Run {
    final RingBarrierState rb = new RingBarrierState();
    final TrafficSignalProgrammedPhasePlan plan;
    final TrafficSignalControllerCircuits circuits = circuits();
    final List<BlockPos> heads = heads();
    final Map<BlockPos, Character> shown = new HashMap<>();
    Demand demand = everyApproachCalling();
    long t = 0L;
    boolean busGreen;
    boolean turnGreen;
    boolean anyGreen;
    /** The overlap and the omitted phase drive one head, so there are not two to keep apart. */
    boolean sharedHead;

    Run(TrafficSignalProgrammedPhasePlan plan) {
      this.plan = plan;
    }

    void forget() {
      busGreen = false;
      turnGreen = false;
      anyGreen = false;
    }

    void tick(String what) {
      rb.tick(plan, circuits, RingBarrierStateTest.NO_OVERLAPS, t, demand);
      TrafficSignalPhase phase = rb.getLastAppliedPhase();
      for (BlockPos pos : heads) {
        char now = colour(phase, pos);
        Character before = shown.put(pos, now);
        if (before != null && (before == 'G' || before == 'F')) {
          assertTrue(now != 'R' && now != '-', what + ": head " + pos + " went " + before
              + " to " + now + " with no yellow at t=" + t);
        }
        assertFalse(before != null && before == 'R' && now == 'Y',
            what + ": head " + pos + " went red to yellow at t=" + t);
        anyGreen |= now == 'G';
      }
      char bus = shown.get(BUS_HEAD);
      char turn = shown.get(TURN_HEAD);
      assertFalse(!sharedHead && (bus == 'G' || bus == 'Y') && (turn == 'G' || turn == 'Y'),
          what + ": the bus head is " + bus + " while the right turn is " + turn + " at t=" + t);
      busGreen |= bus == 'G';
      turnGreen |= turn == 'G';
      t++;
    }

    void run(long ticks, String what) {
      for (long end = t + ticks; t < end; ) {
        tick(what);
      }
    }

    /** Runs until the engine is on {@code slot}, failing if it does not get there. */
    void runUntilSlot(int slot, long limit, String what) {
      for (long end = t + limit; t < end && rb.getActiveCoordinationSlot() != slot; ) {
        tick(what);
      }
      assertEquals(slot, rb.getActiveCoordinationSlot(), what + ": pattern taken up");
    }
  }

  // region: the two schemes, and changing between them

  /** One change each way, with the first change made {@code offset} ticks into the run. */
  private static void changeBothWays(TrafficSignalProgrammedPhasePlan plan, long offset,
      long settle, long watch, String name) {
    String what = name + ", change at +" + offset;
    Run run = new Run(plan);
    run.run(settle + offset, what + " (off-peak)");

    run.forget();
    run.run(watch, what + " (off-peak)");
    assertFalse(run.busGreen, what + ": the omitted bus phase is never served off-peak");
    assertTrue(run.turnGreen, what + ": the right turn runs by its overlap off-peak");
    assertTrue(run.rb.isPhaseOmitted(BUS_PHASE));
    assertFalse(run.rb.isOverlapOff(0));

    plan.setManualPatternSlot(PEAK);
    run.runUntilSlot(PEAK, settle, what + " (to peak)");
    run.run(settle, what + " (to peak)");
    run.forget();
    run.run(watch, what + " (peak)");
    assertTrue(run.busGreen, what + ": the bus phase is served in the peak");
    assertFalse(run.turnGreen, what + ": the right-turn overlap is off in the peak");
    assertFalse(run.rb.isPhaseOmitted(BUS_PHASE));
    assertTrue(run.rb.isOverlapOff(0));

    plan.setManualPatternSlot(OFF_PEAK);
    run.runUntilSlot(OFF_PEAK, settle, what + " (to off-peak)");
    run.run(settle, what + " (to off-peak)");
    run.forget();
    run.run(watch, what + " (off-peak again)");
    assertFalse(run.busGreen, what + ": the bus phase is omitted again");
    assertTrue(run.turnGreen, what + ": the right turn is back on its overlap");
  }

  @Test
  void aFreeJunctionRunsEachSchemeAndChangesBetweenThemCleanly() {
    // Changes spread across a cycle and a half, so that some land on the bus phase's green, some
    // on the overlap's, and some on a clearance.
    for (long offset = 0L; offset < 1500L; offset += 53L) {
      changeBothWays(busLanePlan(), offset, 1500L, 2500L, "free");
    }
  }

  @Test
  void aCoordinatedJunctionDoesTheSame() {
    long cycle = 1200L;
    for (long offset = 0L; offset < cycle; offset += 211L) {
      TrafficSignalProgrammedPhasePlan plan = busLanePlan();
      coordinate(plan, cycle);
      changeBothWays(plan, offset, 2 * cycle, 3 * cycle, "coordinated");
    }
  }

  @Test
  void oneCoordinatedAndOneFreePatternChangeCleanlyToo() {
    long cycle = 1200L;
    for (long offset = 0L; offset < cycle; offset += 307L) {
      TrafficSignalProgrammedPhasePlan plan = busLanePlan();
      plan.getCoordination(PEAK).setMode(TrafficSignalCoordinationMode.COORDINATED);
      plan.getCoordination(PEAK).setCycleLength(cycle);
      changeBothWays(plan, offset, 2 * cycle, 3 * cycle, "free off-peak, coordinated peak");
    }
  }

  /**
   * The other way to use the pair: one right-turn head that follows the side street by overlap
   * off-peak and is driven by a phase of its own in the peak. The head changes hands at each
   * change of pattern, and must get its yellow from whichever had it.
   */
  @Test
  void aHeadThatChangesHandsBetweenItsOverlapAndItsOwnPhaseIsNeverCutToRed() {
    BlockPos shared = head(BUS_CIRCUIT, RIGHT);
    for (long offset = 0L; offset < 1500L; offset += 41L) {
      TrafficSignalProgrammedPhasePlan plan = busLanePlan();
      plan.getPhase(BUS_PHASE).setMovement(TrafficSignalPhaseMovement.RIGHT);
      plan.getVehicleOverlaps().get(0).setOutputCircuitIndex(BUS_CIRCUIT);
      Run run = new Run(plan);
      run.sharedHead = true;
      String what = "shared head, change at +" + offset;
      run.run(1500L + offset, what);
      for (int pass = 0; pass < 2; pass++) {
        for (int slot : new int[] {PEAK, OFF_PEAK}) {
          plan.setManualPatternSlot(slot);
          run.run(700L, what + " (changing)");
          boolean green = false;
          for (int i = 0; i < 2500; i++) {
            run.tick(what);
            if (run.shown.get(shared) != 'G') {
              continue;
            }
            green = true;
            ServedMovement own = run.rb.getLastServed(1);
            ServedMovement parent = run.rb.getLastServed(2);
            if (slot == PEAK) {
              assertTrue(own != null && own.phaseNumber == BUS_PHASE
                  && own.vehicle == VehInterval.GREEN,
                  what + ": in the peak the head is green only with its own phase, t=" + run.t);
            } else {
              assertTrue(parent != null && parent.phaseNumber == 8
                  && parent.vehicle == VehInterval.GREEN,
                  what + ": off-peak the head is green only with the overlap's parent, t="
                      + run.t);
            }
          }
          assertTrue(green, what + ": the head is served in pattern " + (slot + 1));
        }
      }
    }
  }

  @Test
  void aBusPhaseThatIsGreenWhenItIsOmittedKeepsItsMinimumGreenAndClears() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    plan.setManualPatternSlot(PEAK);
    plan.getPhase(BUS_PHASE).setMinGreen(120L);
    Run run = new Run(plan);
    // Find the bus phase going green, then omit it on its second tick.
    long greenAt = -1L;
    for (int i = 0; i < 4000 && greenAt < 0L; i++) {
      run.tick("peak");
      ServedMovement m = run.rb.getLastServed(1);
      if (m != null && m.phaseNumber == BUS_PHASE && m.vehicle == VehInterval.GREEN) {
        greenAt = run.t - 1L;
      }
    }
    assertTrue(greenAt >= 0L, "the bus phase is served in the peak");
    plan.setManualPatternSlot(OFF_PEAK);
    long yellowAt = -1L;
    for (int i = 0; i < 1000 && yellowAt < 0L; i++) {
      run.tick("omitted while green");
      ServedMovement m = run.rb.getLastServed(1);
      if (m == null || m.phaseNumber != BUS_PHASE || m.vehicle != VehInterval.GREEN) {
        assertTrue(m != null && m.phaseNumber == BUS_PHASE && m.vehicle == VehInterval.YELLOW,
            "the omitted green ends in its own yellow");
        yellowAt = run.t - 1L;
      }
    }
    assertTrue(yellowAt >= 0L, "an omitted green is ended, with nothing having to call against it");
    assertTrue(yellowAt - greenAt >= 120L, "after its minimum green (" + (yellowAt - greenAt) + ")");
    assertTrue(yellowAt - greenAt < 200L, "and not held to its maximum (" + (yellowAt - greenAt)
        + ")");
  }

  // endregion

  // region: changing at the next barrier

  /** Haywood's case: a cycle that is 2.4 game hours long against a peak of three. */
  private static final long LONG_CYCLE = 2400L;

  /** How long the engine takes to reach {@code slot} once it is asked for. */
  private static long ticksToTakeUp(Run run, int slot, String what) {
    long asked = run.t;
    run.plan.setManualPatternSlot(slot);
    run.runUntilSlot(slot, 2 * LONG_CYCLE + 2L, what);
    return run.t - asked;
  }

  @Test
  void aControllerSetToChangeAtTheBarrierDoesNotWaitForTheCycleToEnd() {
    long worstAtBarrier = 0L;
    long worstAtCycle = 0L;
    for (long offset = 0L; offset < LONG_CYCLE; offset += 173L) {
      for (boolean atBarrier : new boolean[] {false, true}) {
        TrafficSignalProgrammedPhasePlan plan = busLanePlan();
        coordinate(plan, LONG_CYCLE);
        plan.setPatternChangeAtBarrier(atBarrier);
        Run run = new Run(plan);
        String what = (atBarrier ? "at barrier" : "at cycle end") + ", change at +" + offset;
        run.run(2 * LONG_CYCLE + offset, what);
        long toPeak = ticksToTakeUp(run, PEAK, what);
        run.run(2 * LONG_CYCLE + 97L, what);
        long toOffPeak = ticksToTakeUp(run, OFF_PEAK, what);
        run.run(2 * LONG_CYCLE, what);
        if (atBarrier) {
          worstAtBarrier = Math.max(worstAtBarrier, Math.max(toPeak, toOffPeak));
        } else {
          worstAtCycle = Math.max(worstAtCycle, Math.max(toPeak, toOffPeak));
        }
      }
    }
    assertTrue(worstAtCycle > LONG_CYCLE * 3 / 4,
        "at the cycle end a change can wait most of a cycle (" + worstAtCycle + ")");
    assertTrue(worstAtBarrier <= LONG_CYCLE / 2,
        "at the barrier it never waits more than half of one (" + worstAtBarrier + ")");
  }

  @Test
  void changingAtTheBarrierKeepsTheTwoSchemesApartToo() {
    for (long offset = 0L; offset < LONG_CYCLE; offset += 131L) {
      TrafficSignalProgrammedPhasePlan plan = busLanePlan();
      coordinate(plan, LONG_CYCLE);
      plan.setPatternChangeAtBarrier(true);
      changeBothWays(plan, offset, 2 * LONG_CYCLE, 2 * LONG_CYCLE, "at barrier");
    }
  }

  @Test
  void aQuietJunctionRestingOnItsCoordinatedPhasesChangesAtOnce() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    coordinate(plan, LONG_CYCLE);
    plan.setPatternChangeAtBarrier(true);
    Run run = new Run(plan);
    run.demand = new Demand();
    for (int c = 0; c < CIRCUITS; c++) {
      run.demand.veh(c, 0, 0, 0);
    }
    run.run(2 * LONG_CYCLE + 700L, "quiet");
    assertTrue(ticksToTakeUp(run, PEAK, "quiet") <= 2L, "nothing is timing: change at once");
    run.run(LONG_CYCLE, "quiet");
    assertTrue(ticksToTakeUp(run, OFF_PEAK, "quiet") <= 2L);
  }

  @Test
  void patternsWithDifferentCyclesAndOffsetsFallIntoStepAfterAChangeAtTheBarrier() {
    // No omits here: an ordinary corridor junction whose two patterns differ in timing only.
    for (long offset = 0L; offset < 1800L; offset += 89L) {
      TrafficSignalProgrammedPhasePlan plan = busLanePlan();
      plan.getCoordination(OFF_PEAK).setOmittedPhases(new int[0]);
      plan.getVehicleOverlaps().clear();
      plan.setPatternChangeAtBarrier(true);
      long[] cycle = {1200L, 1800L};
      for (int slot : new int[] {OFF_PEAK, PEAK}) {
        plan.getCoordination(slot).setMode(TrafficSignalCoordinationMode.COORDINATED);
        plan.getCoordination(slot).setCycleLength(cycle[slot]);
        plan.getCoordination(slot).setOffset(slot * 350L);
      }
      Run run = new Run(plan);
      run.sharedHead = true; // no overlap in this plan: nothing to keep apart
      String what = "timing only, change at +" + offset;
      run.run(2400L + offset, what);
      for (int pass = 0; pass < 2; pass++) {
        for (int slot : new int[] {PEAK, OFF_PEAK}) {
          plan.setManualPatternSlot(slot);
          run.runUntilSlot(slot, cycle[1 - slot], what);
          // Falling into step takes the first cycle and can run a little into the second: a
          // phase that started early in the cycle of the change comes round at its proper
          // place in the next, which is a little over a cycle later (traced: 1880 ticks on the
          // 1800 cycle). So nobody waits two cycles, and after that every phase is served in
          // every cycle, in the order a cold start on the pattern gives.
          for (int n = 0; n < 4; n++) {
            long span = n == 0 ? 2 * cycle[slot] : cycle[slot];
            java.util.Set<Integer> served = new java.util.HashSet<>();
            for (long end = run.t + span; run.t < end; ) {
              run.tick(what);
              for (int ring = 1; ring <= 2; ring++) {
                ServedMovement m = run.rb.getLastServed(ring);
                if (m != null && m.vehicle == VehInterval.GREEN) {
                  served.add(m.phaseNumber);
                }
              }
            }
            assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(2, 3, 4, 6, 8)), served,
                what + ": every phase served in "
                    + (n == 0 ? "the first two cycles" : "cycle " + (n + 2)) + " of pattern "
                    + (slot + 1));
          }
        }
      }
    }
  }

  @Test
  void theBusPhaseIsServedWithinACycleOfBeingAskedForAtTheBarrier() {
    // What the setting is for. The pattern is taken up within half a cycle, and the bus phase
    // then waits for its place in the cycle like any coordinated phase, so a cycle is the bound.
    // At the cycle end the same request can wait well over one.
    long worstAtBarrier = 0L;
    long worstAtCycle = 0L;
    for (long offset = 0L; offset < LONG_CYCLE; offset += 97L) {
      for (boolean atBarrier : new boolean[] {true, false}) {
        TrafficSignalProgrammedPhasePlan plan = busLanePlan();
        coordinate(plan, LONG_CYCLE);
        plan.setPatternChangeAtBarrier(atBarrier);
        Run run = new Run(plan);
        String what = "bus service, change at +" + offset;
        run.run(2 * LONG_CYCLE + offset, what);
        plan.setManualPatternSlot(PEAK);
        long asked = run.t;
        run.forget();
        while (!run.busGreen && run.t - asked < 3 * LONG_CYCLE) {
          run.tick(what);
        }
        if (atBarrier) {
          worstAtBarrier = Math.max(worstAtBarrier, run.t - asked);
        } else {
          worstAtCycle = Math.max(worstAtCycle, run.t - asked);
        }
      }
    }
    assertTrue(worstAtBarrier <= LONG_CYCLE,
        "the bus phase is green within a cycle of the request (" + worstAtBarrier + ")");
    assertTrue(worstAtCycle > LONG_CYCLE,
        "which the cycle-end rule cannot promise (" + worstAtCycle + ")");
  }

  @Test
  void theChangeSettingSavesOnlyWhenItIsOnAndTravelsInThePlanJson() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = TrafficSignalProgrammedPhasePlan.createDefault();
    assertFalse(plan.isPatternChangeAtBarrier());
    assertFalse(plan.toNBT().hasKey("cpb"));
    plan.setPatternChangeAtBarrier(true);
    assertTrue(plan.toNBT().getBoolean("cpb"));
    assertTrue(TrafficSignalProgrammedPhasePlan.fromNBT(plan.toNBT()).isPatternChangeAtBarrier());

    String json = AdvancedPlanJson.export(plan, null, 20L, 60L, "t");
    assertTrue(AdvancedPlanJson.apply(json, TrafficSignalProgrammedPhasePlan.createDefault())
        .plan.isPatternChangeAtBarrier());
    String without = json.replaceAll("\"changeAtBarrier\"\\s*:\\s*(true|false)\\s*,?", "")
        .replaceAll(",(\\s*})", "$1");
    assertFalse(without.contains("changeAtBarrier"));
    assertTrue(AdvancedPlanJson.apply(without, plan).plan.isPatternChangeAtBarrier(),
        "a file that does not say keeps the controller's setting");
  }

  // endregion

  // region: what an omit does not reach

  @Test
  void aPreemptStillServesAPhaseThePatternOmits() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    TrafficSignalPreempt pe = new TrafficSignalPreempt();
    pe.setEnabled(true);
    pe.setType(TrafficSignalPreemptType.EMERGENCY);
    pe.setTriggerCircuitIndex(BUS_CIRCUIT);
    pe.setTriggerOnDetectors(true);
    pe.setDwellPhases(new int[] {BUS_PHASE});
    plan.getPreempts().add(pe);

    Run run = new Run(plan);
    run.run(1700L, "before the preempt");
    assertFalse(run.busGreen, "omitted off-peak");
    Demand normal = run.demand;
    Demand calling = everyApproachCalling();
    calling.summaries.get(BUS_CIRCUIT).withPreemptDetectorCalls(1);
    run.demand = calling;
    run.run(900L, "preempt");
    assertTrue(run.busGreen, "the preempt dwells on the bus phase although the pattern omits it");
    run.demand = normal;
    run.run(600L, "after the preempt");
    run.forget();
    run.run(2500L, "after the preempt");
    assertFalse(run.busGreen, "and the pattern omits it again afterwards");
    assertTrue(run.turnGreen, "with the rest of the junction served");
  }

  @Test
  void aPatternThatOmitsEveryPhaseShowsRedAndRecovers() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      plan.getCoordination(PEAK).setPhaseOmitted(n, true);
    }
    Run run = new Run(plan);
    run.run(1500L, "off-peak");
    plan.setManualPatternSlot(PEAK);
    run.run(1500L, "to nothing");
    run.forget();
    run.run(1500L, "nothing served");
    assertFalse(run.anyGreen, "nothing is green on a pattern that omits every phase");
    plan.setManualPatternSlot(OFF_PEAK);
    run.run(2500L, "back");
    assertTrue(run.anyGreen && run.turnGreen, "and the junction runs again afterwards");
  }

  @Test
  void aControllerThatStartsOnAPatternStartsWithItsOmits() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    plan.setManualPatternSlot(PEAK);
    RingBarrierState rb = new RingBarrierState();
    rb.tick(plan, circuits(), RingBarrierStateTest.NO_OVERLAPS, 900L, everyApproachCalling());
    assertFalse(rb.isPhaseOmitted(BUS_PHASE));
    assertTrue(rb.isOverlapOff(0));
  }

  @Test
  void aPedestrianOverlapIsNotTurnedOff() {
    TrafficSignalProgrammedOverlap ped = new TrafficSignalProgrammedOverlap();
    ped.setEnabled(true);
    ped.setOutputCircuitIndex(0);
    ped.setOutputMovement(TrafficSignalPhaseMovement.PED);
    ped.setIncludedPhases(new int[] {2});
    ped.setOffInPattern(PEAK, true);
    assertFalse(ped.isPatternSwitchable());
    assertTrue(ped.runsInPattern(PEAK), "a pedestrian overlap runs in every pattern");
    ped.setOutputMovement(TrafficSignalPhaseMovement.RIGHT);
    assertFalse(ped.runsInPattern(PEAK));
    assertTrue(ped.runsInPattern(OFF_PEAK));
  }

  @Test
  void aPatternThatOmitsTooMuchIsAdvisedAbout() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    assertEquals(null, RingBarrierState.findOmitAdvisory(plan, OFF_PEAK));
    assertEquals(null, RingBarrierState.findOmitAdvisory(plan, PEAK));
    coordinate(plan, 1200L);
    plan.getCoordination(PEAK).setCoordinatedPhases(new int[] {2, 6});
    plan.getCoordination(PEAK).setPhaseOmitted(6, true);
    assertTrue(RingBarrierState.findOmitAdvisory(plan, PEAK).contains("phase 6"));
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      plan.getCoordination(2).setPhaseOmitted(n, true);
    }
    assertTrue(RingBarrierState.findOmitAdvisory(plan, 2).contains("every enabled phase"));
  }

  // endregion

  // region: saving

  @Test
  void aPlanThatOmitsNothingSavesAsItAlwaysDid() {
    NBTTagCompound saved = TrafficSignalProgrammedPhasePlan.createDefault().toNBT();
    assertFalse(saved.getCompoundTag("co").hasKey("om"));
    TrafficSignalProgrammedOverlap ov = new TrafficSignalProgrammedOverlap();
    assertFalse(ov.toNBT().hasKey("op"));
    assertEquals(0, TrafficSignalCoordinationPlan.fromNBT(new NBTTagCompound())
        .getOmittedPhaseMask());
  }

  @Test
  void omitsSurviveASaveInAllFourPatterns() {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    plan.getCoordination(0).setOmittedPhases(new int[] {3});
    plan.getCoordination(1).setOmittedPhases(new int[] {1, 5});
    plan.getCoordination(2).setOmittedPhases(new int[] {8, 7, 2});
    plan.getVehicleOverlaps().get(0).setOffPatternNumbers(new int[] {2, 4});
    NBTTagCompound saved = plan.toNBT();
    assertArrayEquals(new int[] {3}, saved.getCompoundTag("co").getIntArray("om"));
    assertArrayEquals(new int[] {2, 4},
        saved.getTagList("ov", 10).getCompoundTagAt(0).getIntArray("op"));

    TrafficSignalProgrammedPhasePlan loaded = TrafficSignalProgrammedPhasePlan.fromNBT(saved);
    assertArrayEquals(new int[] {3}, loaded.getCoordination(0).getOmittedPhases());
    assertArrayEquals(new int[] {1, 5}, loaded.getCoordination(1).getOmittedPhases());
    assertArrayEquals(new int[] {2, 7, 8}, loaded.getCoordination(2).getOmittedPhases());
    assertArrayEquals(new int[0], loaded.getCoordination(3).getOmittedPhases());
    TrafficSignalProgrammedOverlap ov = loaded.getVehicleOverlaps().get(0);
    assertFalse(ov.isOffInPattern(0));
    assertTrue(ov.isOffInPattern(1));
    assertFalse(ov.isOffInPattern(2));
    assertTrue(ov.isOffInPattern(3));
  }

  @Test
  void numbersThatAreNotPhasesOrPatternsAreIgnored() {
    TrafficSignalCoordinationPlan co = new TrafficSignalCoordinationPlan();
    co.setOmittedPhases(new int[] {0, -3, 9, 40, 4});
    assertArrayEquals(new int[] {4}, co.getOmittedPhases());
    TrafficSignalProgrammedOverlap ov = new TrafficSignalProgrammedOverlap();
    ov.setOffPatternNumbers(new int[] {0, 5, -1, 3});
    assertArrayEquals(new int[] {3}, ov.getOffPatternNumbers());
  }

  @Test
  void thePlanJsonCarriesTheOmitsAndAPlanWithoutThemKeepsTheControllers() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = busLanePlan();
    plan.getCoordination(2).setOmittedPhases(new int[] {4, 8});
    String json = AdvancedPlanJson.export(plan, null, 20L, 60L, "t");
    assertTrue(json.contains("omitPhases") && json.contains("offInPatterns"));
    TrafficSignalProgrammedPhasePlan back =
        AdvancedPlanJson.apply(json, TrafficSignalProgrammedPhasePlan.createDefault()).plan;
    assertArrayEquals(new int[] {BUS_PHASE}, back.getCoordination(0).getOmittedPhases());
    assertArrayEquals(new int[] {4, 8}, back.getCoordination(2).getOmittedPhases());
    assertArrayEquals(new int[] {2}, back.getVehicleOverlaps().get(0).getOffPatternNumbers());

    // A file that says nothing about either must not serve the bus phase all day, nor turn the
    // right-turn overlap back on beside it in the peak.
    String without = json.replaceAll("\"omitPhases\"\\s*:\\s*\\[[^\\]]*\\]\\s*,?", "")
        .replaceAll("\"offInPatterns\"\\s*:\\s*\\[[^\\]]*\\]\\s*,?", "")
        .replaceAll(",(\\s*})", "$1");
    assertFalse(without.contains("omitPhases") || without.contains("offInPatterns"));
    TrafficSignalProgrammedPhasePlan kept = AdvancedPlanJson.apply(without, back).plan;
    assertArrayEquals(new int[] {BUS_PHASE}, kept.getCoordination(0).getOmittedPhases());
    assertArrayEquals(new int[] {4, 8}, kept.getCoordination(2).getOmittedPhases());
    assertArrayEquals(new int[] {2}, kept.getVehicleOverlaps().get(0).getOffPatternNumbers());
    // An overlap that drives other heads is a different overlap, and starts on in every pattern.
    back.getVehicleOverlaps().get(0).setOutputCircuitIndex(0);
    assertArrayEquals(new int[0], AdvancedPlanJson.apply(without, back).plan
        .getVehicleOverlaps().get(0).getOffPatternNumbers());
  }

  // endregion
}
