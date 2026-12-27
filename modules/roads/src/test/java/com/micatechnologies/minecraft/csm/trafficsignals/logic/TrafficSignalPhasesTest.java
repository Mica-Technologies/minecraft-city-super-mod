package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** What each head shows in the phases that are built once from the circuits. */
class TrafficSignalPhasesTest {

  /** The signal lists of a circuit, in the order the expected rows below name them. */
  private static List<List<BlockPos>> lists(TrafficSignalControllerCircuit circuit) {
    return Arrays.asList(circuit.getFlashingLeftSignals(), circuit.getFlashingRightSignals(),
        circuit.getLeftSignals(), circuit.getRightSignals(), circuit.getThroughSignals(),
        circuit.getProtectedSignals(), circuit.getBeaconSignals(),
        circuit.getPedestrianBeaconSignals(), circuit.getPedestrianSignals(),
        circuit.getPedestrianAccessorySignals(), circuit.getNoTurnBlankoutSignals(),
        circuit.getQueueJumpSignals());
  }

  /** Three circuits with one head of every kind each. */
  private static TrafficSignalControllerCircuits circuits() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    for (int c = 0; c < 3; c++) {
      TrafficSignalControllerCircuit circuit = new TrafficSignalControllerCircuit();
      List<List<BlockPos>> lists = lists(circuit);
      for (int kind = 0; kind < lists.size(); kind++) {
        lists.get(kind).add(new BlockPos(kind, 70, c));
      }
      circuits.addCircuit(circuit);
    }
    return circuits;
  }

  /**
   * One letter per head: r, y, g and o for red, yellow, green and off, W, F and D for walk,
   * flashing and steady don't walk. A head in no list or in two shows up as such.
   */
  private static String row(TrafficSignalPhase phase, TrafficSignalControllerCircuit circuit) {
    StringBuilder row = new StringBuilder();
    for (List<BlockPos> heads : lists(circuit)) {
      if (heads.isEmpty()) {
        row.append('-');
      }
      for (BlockPos head : heads) {
        StringBuilder shown = new StringBuilder();
        append(shown, 'r', phase.getRedSignals(), head);
        append(shown, 'y', phase.getYellowSignals(), head);
        append(shown, 'g', phase.getGreenSignals(), head);
        append(shown, 'o', phase.getOffSignals(), head);
        append(shown, 'W', phase.getWalkSignals(), head);
        append(shown, 'F', phase.getFlashDontWalkSignals(), head);
        append(shown, 'D', phase.getDontWalkSignals(), head);
        row.append(shown.length() == 1 ? shown.toString() : "[" + shown + "]");
      }
    }
    return row.toString();
  }

  private static void append(StringBuilder shown, char letter, List<BlockPos> list,
      BlockPos head) {
    for (BlockPos pos : list) {
      if (pos.equals(head)) {
        shown.append(letter);
      }
    }
  }

  private static void check(int index, TrafficSignalPhaseApplicability applicability,
      String... rows) {
    TrafficSignalControllerCircuits circuits = circuits();
    TrafficSignalPhase phase = new TrafficSignalPhases(null, circuits).getPhase(index);
    assertEquals(applicability, phase.getApplicability(), "phase " + index);
    List<String> shown = new ArrayList<>();
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      shown.add(row(phase, circuit));
    }
    assertEquals(Arrays.asList(rows), shown, "phase " + index);
  }

  @Test
  void offAndAllRed() {
    check(TrafficSignalPhases.PHASE_INDEX_OFF, TrafficSignalPhaseApplicability.NO_POWER,
        "oooooooooooo", "oooooooooooo", "oooooooooooo");
    check(TrafficSignalPhases.PHASE_INDEX_ALL_RED, TrafficSignalPhaseApplicability.ALL_RED,
        "rrrrrrrrDDoo", "rrrrrrrrDDoo", "rrrrrrrrDDoo");
  }

  @Test
  void flashAlternatesTheCircuits() {
    check(TrafficSignalPhases.PHASE_INDEX_FLASH_1, TrafficSignalPhaseApplicability.NONE,
        "rrrryyyyoooo", "ooooooyooooo", "rrrrrryroooo");
    check(TrafficSignalPhases.PHASE_INDEX_FLASH_2, TrafficSignalPhaseApplicability.NONE,
        "ooooooyooooo", "rrrrrryroooo", "ooooooyooooo");
    check(TrafficSignalPhases.PHASE_INDEX_FAULT_1, TrafficSignalPhaseApplicability.NONE,
        "rrrrrrrroooo", "oooooooooooo", "rrrrrrrroooo");
    check(TrafficSignalPhases.PHASE_INDEX_FAULT_2, TrafficSignalPhaseApplicability.NONE,
        "oooooooooooo", "rrrrrrrroooo", "oooooooooooo");
  }

  @Test
  void mainRoadRightsFlashYellowWithNothingProtectedToCross() {
    TrafficSignalControllerCircuits circuits = circuits();
    TrafficSignalControllerCircuit main = circuits.getCircuit(0);
    main.getProtectedSignals().clear();
    TrafficSignalPhase flash = new TrafficSignalPhases(null, circuits)
        .getPhase(TrafficSignalPhases.PHASE_INDEX_FLASH_1);
    assertEquals("ryryy-yyoooo", row(flash, main));
  }

  @Test
  void rampMeter() {
    check(TrafficSignalPhases.PHASE_INDEX_RAMP_METER_DISABLED,
        TrafficSignalPhaseApplicability.RAMP_METER_DISABLED,
        "oogggooooooo", "oogggooooooo", "oogggooooooo");
    check(TrafficSignalPhases.PHASE_INDEX_RAMP_METER_STARTING,
        TrafficSignalPhaseApplicability.RAMP_METER_STARTING,
        "yyyyyoyooooo", "yyyyyoyooooo", "yyyyyoyooooo");
    check(TrafficSignalPhases.PHASE_INDEX_RAMP_METER_FLASH_1, TrafficSignalPhaseApplicability.NONE,
        "yyyyyoooFogo", "yyyyyoooFogo", "yyyyyoooFogo");
    check(TrafficSignalPhases.PHASE_INDEX_RAMP_METER_FLASH_2, TrafficSignalPhaseApplicability.NONE,
        "ooooooooFogo", "ooooooooFogo", "ooooooooFogo");
  }

  @Test
  void requestableServingTheFirstCircuit() {
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN,
        TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN,
        "ooggggooWWgo", "rrrrrrorDDoo", "rrrrrrorDDoo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW,
        TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW,
        "ooggggooFFgo", "rrrrrrogDDoo", "rrrrrrogDDoo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_1,
        TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK,
        "ooggggoyFFgo", "rrrrrrogDDoo", "rrrrrrogDDoo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_2,
        TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK,
        "ooggggooFFgo", "rrrrrrogDDoo", "rrrrrrogDDoo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_YELLOW,
        TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_YELLOW,
        "yyyyyyoyDDoo", "rrrrrrogDDoo", "rrrrrrogDDoo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_RED,
        TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_RED,
        "rrrrrrorDDoo", "rrrrrrogDDoo", "rrrrrrogDDoo");
  }

  @Test
  void requestableServingTheOthers() {
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN,
        TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN,
        "rrrrrrorDDoo", "ooggggooWWgo", "ooggggooWWgo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW,
        TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW,
        "rrrrrrogDDoo", "ooggggooFFgo", "ooggggooFFgo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_1,
        TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK,
        "rrrrrrogDDoo", "ooggggoyFFgo", "ooggggoyFFgo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_2,
        TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK,
        "rrrrrrogDDoo", "ooggggooFFgo", "ooggggooFFgo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_YELLOW,
        TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_YELLOW,
        "rrrrrrogDDoo", "yyyyyyoyDDoo", "yyyyyyoyDDoo");
    check(TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_RED,
        TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_RED,
        "rrrrrrogDDoo", "rrrrrrorDDoo", "rrrrrrorDDoo");
  }

  @Test
  void aCopyIsEqualAndItsOwn() {
    TrafficSignalPhase phase = new TrafficSignalPhase(2, null,
        TrafficSignalPhaseApplicability.ALL_LEFTS);
    phase.addOffSignal(new BlockPos(0, 0, 0));
    phase.addFyaSignals(Arrays.asList(new BlockPos(1, 0, 0)));
    phase.addRedAmberSignals(Arrays.asList(new BlockPos(2, 0, 0)));
    phase.addFlashingGreenSignals(Arrays.asList(new BlockPos(3, 0, 0)));
    phase.addGreenSignals(Arrays.asList(new BlockPos(4, 0, 0)));
    phase.addYellowSignals(Arrays.asList(new BlockPos(5, 0, 0)));
    phase.addRedSignals(Arrays.asList(new BlockPos(6, 0, 0)));
    phase.addWalkSignals(Arrays.asList(new BlockPos(7, 0, 0)));
    phase.addFlashDontWalkSignals(Arrays.asList(new BlockPos(8, 0, 0)));
    phase.addDontWalkSignals(Arrays.asList(new BlockPos(9, 0, 0)));

    TrafficSignalPhase copy = phase.copy();
    assertEquals(phase.toNBT(), copy.toNBT());

    copy.addOffSignal(new BlockPos(10, 0, 0));
    assertEquals(1, phase.getOffSignals().size());
  }
}
