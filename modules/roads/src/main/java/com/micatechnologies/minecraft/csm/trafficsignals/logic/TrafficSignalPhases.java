package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.Tuple;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A class implementation of an easily indexed and accessed array of {@link TrafficSignalPhase}s
 * which can be easily serialized and deserialized as Minecraft NBT data.
 *
 * @author Mica Technologies
 * @version 1.0
 * @see TrafficSignalPhase
 * @see #fromNBT(NBTTagCompound)
 * @see #toNBT()
 * @since 2023.2.0
 */
public class TrafficSignalPhases {

  /**
   * The phase index value for the off phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_OFF = 0;

  /**
   * The phase index value for the first flash phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_FLASH_1 = 1;

  /**
   * The phase index value for the second flash phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_FLASH_2 = 2;

  /**
   * The phase index value for the first fault phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_FAULT_1 = 3;

  /**
   * The phase index value for the second fault phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_FAULT_2 = 4;

  /**
   * The phase index value for the all red phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_ALL_RED = 5;

  /**
   * The phase index value for the ramp meter disabled phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_RAMP_METER_DISABLED = 6;

  /**
   * The phase index value for the ramp meter starting phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_RAMP_METER_STARTING = 7;

  /**
   * The phase index value for the ramp meter first flash phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_RAMP_METER_FLASH_1 = 8;

  /**
   * The phase index value for the ramp meter second flash phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_RAMP_METER_FLASH_2 = 9;

  /**
   * The phase index value for the requestable default green phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN = 10;

  /**
   * The phase index value for the requestable default green + flashing don't walk phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW = 11;

  /**
   * The phase index value for the first requestable default green + flashing don't walk + flashing
   * yellow HAWK (High-Intensity Activated crossWalK beacon) phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_1 = 12;

  /**
   * The phase index value for the second requestable default green + flashing don't walk + flashing
   * yellow HAWK (High-Intensity Activated crossWalK beacon) phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_2 = 13;

  /**
   * The phase index value for the requestable default yellow phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_DEFAULT_YELLOW = 14;

  /**
   * The phase index value for the requestable default red phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_DEFAULT_RED = 15;

  /**
   * The phase index value for the requestable service green phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_SERVICE_GREEN = 16;

  /**
   * The phase index value for the requestable service green + flashing don't walk phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW = 17;

  /**
   * The phase index value for the first requestable service green + flashing don't walk + flashing
   * yellow HAWK (High-Intensity Activated crossWalK beacon) phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_1 = 18;

  /**
   * The phase index value for the second requestable service green + flashing don't walk + flashing
   * yellow HAWK (High-Intensity Activated crossWalK beacon) phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_2 = 19;

  /**
   * The phase index value for the requestable service yellow phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_SERVICE_YELLOW = 20;

  /**
   * The phase index value for the requestable service red phase.
   *
   * @since 1.0
   */
  public static final int PHASE_INDEX_REQUESTABLE_SERVICE_RED = 21;

  /**
   * The number of {@link TrafficSignalPhase}s in the array.
   *
   * @since 1.0
   */
  private static final int PHASE_INDEX_COUNT = 22;

  /**
   * The array of {@link TrafficSignalPhase}s.
   *
   * @since 1.0
   */
  private final TrafficSignalPhase[] phases;

  /**
   * Creates a new {@link TrafficSignalPhases} object with the applicable
   * {@link TrafficSignalPhase}s from the given {@link TrafficSignalControllerMode} and
   * {@link TrafficSignalControllerCircuits}.
   *
   * @param world                           The {@link World} that the traffic signal controller is
   *                                        in.
   * @param trafficSignalControllerCircuits The {@link TrafficSignalControllerCircuits} of the
   *                                        traffic signal controller.
   *
   * @since 1.0
   */
  public TrafficSignalPhases(World world,
      TrafficSignalControllerCircuits trafficSignalControllerCircuits) {
    this(world, trafficSignalControllerCircuits, null);
  }

  /**
   * Creates a new {@link TrafficSignalPhases} object as {@link #TrafficSignalPhases(World,
   * TrafficSignalControllerCircuits)} does, but with the flash phases built from the given
   * {@code ADVANCED} (ASC-3) program when it carries per-phase flash overrides (the MAP screen's
   * {@code FLSH} column). Without overrides — or without a plan at all — the flash phases are the
   * legacy circuit-ordinal ones, unchanged.
   *
   * @param world                           The {@link World} that the traffic signal controller is
   *                                        in.
   * @param trafficSignalControllerCircuits The {@link TrafficSignalControllerCircuits} of the
   *                                        traffic signal controller.
   * @param programmedPhasePlan             The controller's advanced program, or {@code null} if it
   *                                        has none.
   *
   * @see AdvancedFlashProgram
   * @since 2026.7
   */
  public TrafficSignalPhases(World world,
      TrafficSignalControllerCircuits trafficSignalControllerCircuits,
      TrafficSignalProgrammedPhasePlan programmedPhasePlan) {
    // Create a new TrafficSignalPhase array
    phases = new TrafficSignalPhase[PHASE_INDEX_COUNT];
    List<TrafficSignalControllerCircuit> circuits = trafficSignalControllerCircuits.getCircuits();

    phases[PHASE_INDEX_OFF] =
        uniformPhase(circuits, TrafficSignalPhaseApplicability.NO_POWER, OFF);
    phases[PHASE_INDEX_ALL_RED] =
        uniformPhase(circuits, TrafficSignalPhaseApplicability.ALL_RED, RED);

    // Flash and fault flash: odd circuits are lit in the first half and even ones in the second.
    // The first circuit is the main road and flashes yellow, the others red; a fault is all red.
    TrafficSignalPhase flash1 = newPhase(TrafficSignalPhaseApplicability.NONE);
    TrafficSignalPhase flash2 = newPhase(TrafficSignalPhaseApplicability.NONE);
    TrafficSignalPhase fault1 = newPhase(TrafficSignalPhaseApplicability.NONE);
    TrafficSignalPhase fault2 = newPhase(TrafficSignalPhaseApplicability.NONE);
    for (int i = 0; i < circuits.size(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.get(i);
      boolean odd = i % 2 == 0;
      if (i == 0) {
        addMainRoadFlash(world, flash1, circuit);
      } else {
        addRedFlash(world, odd ? flash1 : flash2, circuit);
      }
      addDarkFlash(odd ? flash2 : flash1, circuit);
      addHeadsAndBeacons(odd ? fault1 : fault2, circuit, RED);
      addPedestrianSideOff(odd ? fault1 : fault2, circuit);
      addHeadsAndBeacons(odd ? fault2 : fault1, circuit, OFF);
      addPedestrianSideOff(odd ? fault2 : fault1, circuit);
    }
    phases[PHASE_INDEX_FLASH_1] = flash1;
    phases[PHASE_INDEX_FLASH_2] = flash2;
    phases[PHASE_INDEX_FAULT_1] = fault1;
    phases[PHASE_INDEX_FAULT_2] = fault2;

    // ADVANCED (ASC-3) programmed flash: when the phase map carries FLSH overrides, they replace
    // the circuit-ordinal flash phases built above. The phase indices are unchanged, so the ticker
    // and every other consumer are unaffected.
    if (programmedPhasePlan != null && programmedPhasePlan.hasFlashOverrides()) {
      TrafficSignalPhase[] programmedFlash = AdvancedFlashProgram.build(world,
          trafficSignalControllerCircuits, programmedPhasePlan);
      phases[PHASE_INDEX_FLASH_1] = programmedFlash[0];
      phases[PHASE_INDEX_FLASH_2] = programmedFlash[1];
    }

    // Flash and fault flash alternate their two halves every half second, which is how the heads
    // flash. A flash-on-call beacon flashes by itself, in its animated texture, so switching it
    // with the heads cost a block update per flash and cut its own sequence in half. Hold it lit
    // through both halves instead, as the plain beacons are (the programmed ADVANCED flash keeps
    // it dark in both already).
    holdFlashOnCallBeaconsLit(world, trafficSignalControllerCircuits,
        phases[PHASE_INDEX_FLASH_1], phases[PHASE_INDEX_FLASH_2]);
    holdFlashOnCallBeaconsLit(world, trafficSignalControllerCircuits,
        phases[PHASE_INDEX_FAULT_1], phases[PHASE_INDEX_FAULT_2]);

    phases[PHASE_INDEX_RAMP_METER_DISABLED] = rampMeterPhase(circuits,
        TrafficSignalPhaseApplicability.RAMP_METER_DISABLED, OFF, GREEN, OFF, false);
    phases[PHASE_INDEX_RAMP_METER_STARTING] = rampMeterPhase(circuits,
        TrafficSignalPhaseApplicability.RAMP_METER_STARTING, YELLOW, YELLOW, YELLOW, false);
    // Beacons OFF in ramp meter flash — metering is inactive at night, so the
    // beacon (which indicates active metering) should not flash
    phases[PHASE_INDEX_RAMP_METER_FLASH_1] = rampMeterPhase(circuits,
        TrafficSignalPhaseApplicability.NONE, YELLOW, YELLOW, OFF, true);
    phases[PHASE_INDEX_RAMP_METER_FLASH_2] = rampMeterPhase(circuits,
        TrafficSignalPhaseApplicability.NONE, OFF, OFF, OFF, true);

    // The requestable phases tell the two kinds of pedestrian beacon apart. A HAWK runs the
    // approach these phases were written for: flashing yellow, steady yellow, steady red, then
    // its wig-wag over the pedestrian clearance. A flash-on-call beacon (an RRFB, an in-roadway
    // light) has no approach: it is called for exactly the crossing interval -- the walk and its
    // clearance -- and dark at every other point, so it comes on with the WALK, which is when a
    // real one is pressed into life. Yellow is the colour that lights every flash-on-call block.
    //
    // Each row reads: vehicle heads, HAWK, pedestrian heads and push buttons. The first row is the
    // first circuit (served by default), the second every other one (served on request). Last
    // comes the flash-on-call beacons of all of them.
    phases[PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN] =
        requestablePhase(world, circuits, TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN,
            new Row(GREEN, OFF, Walk.WALK), new Row(RED, RED, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW,
            new Row(GREEN, OFF, Walk.FLASH_DONT_WALK), new Row(RED, GREEN, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_1] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK,
            new Row(GREEN, YELLOW, Walk.FLASH_DONT_WALK), new Row(RED, GREEN, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_2] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK,
            new Row(GREEN, OFF, Walk.FLASH_DONT_WALK), new Row(RED, GREEN, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_DEFAULT_YELLOW] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_YELLOW,
            new Row(YELLOW, YELLOW, Walk.DONT_WALK), new Row(RED, GREEN, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_DEFAULT_RED] =
        requestablePhase(world, circuits, TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_RED,
            new Row(RED, RED, Walk.DONT_WALK), new Row(RED, GREEN, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_SERVICE_GREEN] =
        requestablePhase(world, circuits, TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN,
            new Row(RED, RED, Walk.DONT_WALK), new Row(GREEN, OFF, Walk.WALK), YELLOW);
    phases[PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW,
            new Row(RED, GREEN, Walk.DONT_WALK), new Row(GREEN, OFF, Walk.FLASH_DONT_WALK), YELLOW);
    phases[PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_1] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK,
            new Row(RED, GREEN, Walk.DONT_WALK), new Row(GREEN, YELLOW, Walk.FLASH_DONT_WALK),
            YELLOW);
    phases[PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_2] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK,
            new Row(RED, GREEN, Walk.DONT_WALK), new Row(GREEN, OFF, Walk.FLASH_DONT_WALK), YELLOW);
    phases[PHASE_INDEX_REQUESTABLE_SERVICE_YELLOW] =
        requestablePhase(world, circuits,
            TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_YELLOW,
            new Row(RED, GREEN, Walk.DONT_WALK), new Row(YELLOW, YELLOW, Walk.DONT_WALK), OFF);
    phases[PHASE_INDEX_REQUESTABLE_SERVICE_RED] =
        requestablePhase(world, circuits, TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_RED,
            new Row(RED, GREEN, Walk.DONT_WALK), new Row(RED, RED, Walk.DONT_WALK), OFF);

    // A queue jump head is lit by ADVANCED only. It is listed, dark, in every phase here, as a
    // head that no list names keeps whatever it last showed.
    for (TrafficSignalPhase phase : phases) {
      for (TrafficSignalControllerCircuit circuit : trafficSignalControllerCircuits.getCircuits()) {
        for (BlockPos queueJump : circuit.getQueueJumpSignals()) {
          if (!phase.getOffSignals().contains(queueJump)) {
            phase.addOffSignal(queueJump);
          }
        }
      }
    }
  }

  private static final int RED = AbstractBlockControllableSignal.SIGNAL_RED;
  private static final int YELLOW = AbstractBlockControllableSignal.SIGNAL_YELLOW;
  private static final int GREEN = AbstractBlockControllableSignal.SIGNAL_GREEN;
  private static final int OFF = AbstractBlockControllableSignal.SIGNAL_OFF;

  /** What the pedestrian heads and push buttons of a circuit show. */
  private enum Walk {
    WALK, FLASH_DONT_WALK, DONT_WALK, OFF;

    void add(TrafficSignalPhase phase, List<BlockPos> signals) {
      switch (this) {
        case WALK:
          phase.addWalkSignals(signals);
          break;
        case FLASH_DONT_WALK:
          phase.addFlashDontWalkSignals(signals);
          break;
        case DONT_WALK:
          phase.addDontWalkSignals(signals);
          break;
        default:
          phase.addOffSignals(signals);
          break;
      }
    }
  }

  /** What a circuit shows in a requestable phase. */
  private static final class Row {

    final int heads;
    final int hawk;
    final Walk walk;

    Row(int heads, int hawk, Walk walk) {
      this.heads = heads;
      this.hawk = hawk;
      this.walk = walk;
    }
  }

  private static TrafficSignalPhase newPhase(TrafficSignalPhaseApplicability applicability) {
    return new TrafficSignalPhase(TrafficSignalPhase.CIRCUIT_NOT_APPLICABLE, null, applicability);
  }

  /** Every head of every circuit dark, or red with its pedestrians at don't walk. */
  private static TrafficSignalPhase uniformPhase(List<TrafficSignalControllerCircuit> circuits,
      TrafficSignalPhaseApplicability applicability, int color) {
    TrafficSignalPhase phase = newPhase(applicability);
    Walk walk = color == RED ? Walk.DONT_WALK : Walk.OFF;
    for (TrafficSignalControllerCircuit circuit : circuits) {
      addHeadsAndBeacons(phase, circuit, color);
      walk.add(phase, circuit.getPedestrianSignals());
      walk.add(phase, circuit.getPedestrianAccessorySignals());
      phase.addOffSignals(circuit.getNoTurnBlankoutSignals());
    }
    return phase;
  }

  /**
   * A ramp meter phase.
   *
   * @param flashingTurns the colour of the flashing turn arrows
   * @param heads         the colour of the plain turn and through heads
   * @param beacons       the colour of the beacons
   * @param flash         whether it is one half of the night flash, which flashes don't walk and
   *                      lights the no-turn signs
   */
  private static TrafficSignalPhase rampMeterPhase(List<TrafficSignalControllerCircuit> circuits,
      TrafficSignalPhaseApplicability applicability, int flashingTurns, int heads, int beacons,
      boolean flash) {
    TrafficSignalPhase phase = newPhase(applicability);
    for (TrafficSignalControllerCircuit circuit : circuits) {
      phase.addVehicleSignals(flashingTurns, circuit.getFlashingLeftSignals());
      phase.addVehicleSignals(flashingTurns, circuit.getFlashingRightSignals());
      phase.addVehicleSignals(heads, circuit.getLeftSignals());
      phase.addVehicleSignals(heads, circuit.getRightSignals());
      phase.addVehicleSignals(heads, circuit.getThroughSignals());
      phase.addOffSignals(circuit.getProtectedSignals());
      phase.addVehicleSignals(beacons, circuit.getBeaconSignals());
      phase.addOffSignals(circuit.getPedestrianBeaconSignals());
      (flash ? Walk.FLASH_DONT_WALK : Walk.OFF).add(phase, circuit.getPedestrianSignals());
      phase.addOffSignals(circuit.getPedestrianAccessorySignals());
      phase.addVehicleSignals(flash ? GREEN : OFF, circuit.getNoTurnBlankoutSignals());
    }
    return phase;
  }

  /**
   * A requestable phase.
   *
   * @param first       what the first circuit shows
   * @param others      what every other circuit shows
   * @param flashOnCall the colour of the flash-on-call beacons, on every circuit
   */
  private static TrafficSignalPhase requestablePhase(World world,
      List<TrafficSignalControllerCircuit> circuits, TrafficSignalPhaseApplicability applicability,
      Row first, Row others, int flashOnCall) {
    TrafficSignalPhase phase = newPhase(applicability);
    for (int i = 0; i < circuits.size(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.get(i);
      Row row = i == 0 ? first : others;
      // Beside a green the flashing turn arrows are dark, as the plain ones are lit
      int flashingTurns = row.heads == GREEN ? OFF : row.heads;
      phase.addVehicleSignals(flashingTurns, circuit.getFlashingLeftSignals());
      phase.addVehicleSignals(flashingTurns, circuit.getFlashingRightSignals());
      phase.addVehicleSignals(row.heads, circuit.getLeftSignals());
      phase.addVehicleSignals(row.heads, circuit.getRightSignals());
      phase.addVehicleSignals(row.heads, circuit.getThroughSignals());
      phase.addVehicleSignals(row.heads, circuit.getProtectedSignals());
      phase.addOffSignals(circuit.getBeaconSignals());
      phase.addVehicleSignals(row.hawk, circuit.getHawkBeaconSignals(world));
      phase.addVehicleSignals(flashOnCall, circuit.getFlashOnCallBeaconSignals(world));
      row.walk.add(phase, circuit.getPedestrianSignals());
      row.walk.add(phase, circuit.getPedestrianAccessorySignals());
      phase.addVehicleSignals(row.heads == GREEN ? GREEN : OFF,
          circuit.getNoTurnBlankoutSignals());
    }
    return phase;
  }

  /** Puts all of a circuit's vehicle heads, beacons and pedestrian beacons in one colour. */
  private static void addHeadsAndBeacons(TrafficSignalPhase phase,
      TrafficSignalControllerCircuit circuit, int color) {
    addHeads(phase, circuit, color);
    phase.addVehicleSignals(color, circuit.getBeaconSignals());
    phase.addVehicleSignals(color, circuit.getPedestrianBeaconSignals());
  }

  private static void addHeads(TrafficSignalPhase phase, TrafficSignalControllerCircuit circuit,
      int color) {
    phase.addVehicleSignals(color, circuit.getFlashingLeftSignals());
    phase.addVehicleSignals(color, circuit.getFlashingRightSignals());
    phase.addVehicleSignals(color, circuit.getLeftSignals());
    phase.addVehicleSignals(color, circuit.getRightSignals());
    phase.addVehicleSignals(color, circuit.getThroughSignals());
    phase.addVehicleSignals(color, circuit.getProtectedSignals());
  }

  /** Puts a circuit's pedestrian heads, push buttons and no-turn signs in a phase as dark. */
  private static void addPedestrianSideOff(TrafficSignalPhase phase,
      TrafficSignalControllerCircuit circuit) {
    phase.addOffSignals(circuit.getPedestrianSignals());
    phase.addOffSignals(circuit.getPedestrianAccessorySignals());
    phase.addOffSignals(circuit.getNoTurnBlankoutSignals());
  }

  /** Lights those of the heads that flash; the others go dark. */
  private static void addFlash(World world, TrafficSignalPhase phase, int color,
      List<BlockPos> signals) {
    Tuple<List<BlockPos>, List<BlockPos>> filtered =
        TrafficSignalControllerTickerUtilities.filterSignalsByShouldFlash(world, signals);
    phase.addVehicleSignals(color, filtered.getFirst());
    phase.addOffSignals(filtered.getSecond());
  }

  /**
   * The lit half of the first circuit's flash: yellow, except for the lefts, and for the rights
   * too where they would cross a protected (bike or rail) signal, which flashes yellow then.
   */
  private static void addMainRoadFlash(World world, TrafficSignalPhase phase,
      TrafficSignalControllerCircuit circuit) {
    int rights = circuit.getProtectedSignals().isEmpty() ? YELLOW : RED;
    addFlash(world, phase, RED, circuit.getFlashingLeftSignals());
    addFlash(world, phase, RED, circuit.getLeftSignals());
    addFlash(world, phase, YELLOW, circuit.getThroughSignals());
    addFlash(world, phase, YELLOW, circuit.getPedestrianBeaconSignals());
    addFlash(world, phase, YELLOW, circuit.getBeaconSignals());
    addPedestrianSideOff(phase, circuit);
    addFlash(world, phase, rights, circuit.getFlashingRightSignals());
    addFlash(world, phase, rights, circuit.getRightSignals());
    addFlash(world, phase, YELLOW, circuit.getProtectedSignals());
  }

  /** The lit half of every other circuit's flash: red. */
  private static void addRedFlash(World world, TrafficSignalPhase phase,
      TrafficSignalControllerCircuit circuit) {
    addFlash(world, phase, RED, circuit.getFlashingLeftSignals());
    addFlash(world, phase, RED, circuit.getFlashingRightSignals());
    addFlash(world, phase, RED, circuit.getLeftSignals());
    addFlash(world, phase, RED, circuit.getRightSignals());
    addFlash(world, phase, RED, circuit.getThroughSignals());
    addFlash(world, phase, RED, circuit.getProtectedSignals());
    addFlash(world, phase, RED, circuit.getPedestrianBeaconSignals());
    // Beacons: set to YELLOW (solid on) in flash mode — the TESR renderer handles
    // visual flashing via bulbFlashing in the signal head's default section infos.
    // Setting them to alternating RED/OFF here would double-flash with the renderer.
    phase.addYellowSignals(circuit.getBeaconSignals());
    addPedestrianSideOff(phase, circuit);
  }

  /** The dark half of a circuit's flash. Its beacons stay lit, as the renderer flashes them. */
  private static void addDarkFlash(TrafficSignalPhase phase,
      TrafficSignalControllerCircuit circuit) {
    addHeads(phase, circuit, OFF);
    phase.addYellowSignals(circuit.getBeaconSignals());
    phase.addOffSignals(circuit.getPedestrianBeaconSignals());
    addPedestrianSideOff(phase, circuit);
  }

  /**
   * Gives every flash-on-call beacon ({@link AbstractBlockControllableSignal#isFlashOnCallBeacon()})
   * the same colour in both halves of a flash pair: the colour it is lit with in either half, or
   * off if it is lit in neither. The block's colour is only "called or not"; the flashing is its
   * animated texture, so a beacon switched off and on with the heads is written twice a second
   * for nothing and shows half of its own sequence.
   *
   * @param world    the world the beacons are in, or {@code null}, in which case nothing is
   *                 known to be flash-on-call and nothing changes
   * @param circuits the controller's circuits
   * @param first    the first half of the pair
   * @param second   the second half of the pair
   *
   * @since 2026.11
   */
  static void holdFlashOnCallBeaconsLit(World world, TrafficSignalControllerCircuits circuits,
      TrafficSignalPhase first, TrafficSignalPhase second) {
    if (world == null || circuits == null || first == null || second == null) {
      return;
    }
    List<BlockPos> beacons = new java.util.ArrayList<>();
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      beacons.addAll(circuit.getFlashOnCallBeaconSignals(world));
    }
    holdLit(beacons, first, second);
  }

  /**
   * {@link #holdFlashOnCallBeaconsLit} for the given positions, apart from any world.
   *
   * @param beacons the flash-on-call beacons
   * @param first   the first half of the pair
   * @param second  the second half of the pair
   *
   * @since 2026.11
   */
  static void holdLit(List<BlockPos> beacons, TrafficSignalPhase first,
      TrafficSignalPhase second) {
    java.util.Map<BlockPos, Integer> a = first.resolveVehicleSignalStates();
    java.util.Map<BlockPos, Integer> b = second.resolveVehicleSignalStates();
    for (BlockPos pos : beacons) {
      int lit = litColour(a.get(pos));
      if (lit == AbstractBlockControllableSignal.SIGNAL_OFF) {
        lit = litColour(b.get(pos));
      }
      List<BlockPos> one = java.util.Collections.singletonList(pos);
      for (TrafficSignalPhase phase : new TrafficSignalPhase[] {first, second}) {
        phase.removeSignals(one);
        phase.addVehicleSignals(lit, one);
      }
    }
  }

  private static int litColour(Integer indication) {
    return indication == null ? AbstractBlockControllableSignal.SIGNAL_OFF
        : TrafficSignalPhase.indicationColor(indication);
  }

  /**
   * Private constructor for creating a new {@link TrafficSignalPhases} object from the given array
   * of {@link TrafficSignalPhase}s from an {@link NBTTagCompound}.
   *
   * @param phases The array of {@link TrafficSignalPhase}s from the {@link NBTTagCompound}.
   *
   * @since 1.0
   */
  private TrafficSignalPhases(TrafficSignalPhase[] phases) {
    this.phases = phases;
  }

  /**
   * Gets a {@link TrafficSignalPhases} object from the given {@link NBTTagCompound}.
   *
   * @param nbt The {@link NBTTagCompound} containing the data for the {@link TrafficSignalPhases}
   *            object in NBT format.
   *
   * @return The {@link TrafficSignalPhases} object from the given {@link NBTTagCompound}.
   *
   * @throws IllegalArgumentException If the given {@link NBTTagCompound} is null.
   * @see #toNBT()
   * @since 1.0
   */
  public static TrafficSignalPhases fromNBT(NBTTagCompound nbt) {
    // Validate the NBT
    if (nbt == null) {
      throw new IllegalArgumentException("The NBT cannot be null.");
    }

    // Create new phases array using phase count
    TrafficSignalPhase[] phases = new TrafficSignalPhase[nbt.getSize()];

    // Deserialize phases
    for (int i = 0; i < phases.length; i++) {
      phases[i] = TrafficSignalPhase.fromNBT(nbt.getCompoundTag(String.valueOf(i)));
    }

    // Return the TrafficSignalPhases object
    return new TrafficSignalPhases(phases);
  }

  /**
   * Gets the {@link TrafficSignalPhase} at the given index.
   *
   * @param phaseIndex The index of the {@link TrafficSignalPhase} to get.
   *
   * @return The {@link TrafficSignalPhase} at the given index.
   *
   * @throws IndexOutOfBoundsException If the given index is out of bounds.
   * @since 1.0
   */
  public TrafficSignalPhase getPhase(int phaseIndex) {
    return phases[phaseIndex];
  }

  /**
   * Verifies that the number of {@link TrafficSignalPhase}s in this {@link TrafficSignalPhases}
   * object is equal to the expected number of phases, defined by {@link #PHASE_INDEX_COUNT}.
   *
   * @return {@code true} if the number of {@link TrafficSignalPhase}s in this
   *     {@link TrafficSignalPhases} object is equal to the expected number of phases, defined by
   *     {@link #PHASE_INDEX_COUNT}, {@code false} otherwise.
   */
  public boolean verifyPhaseCount() {
    return getPhaseCount() == PHASE_INDEX_COUNT;
  }

  /**
   * Gets the number of {@link TrafficSignalPhase}s in this {@link TrafficSignalPhases} object.
   *
   * @return The number of {@link TrafficSignalPhase}s in this {@link TrafficSignalPhases} object.
   *
   * @since 1.0
   */
  public int getPhaseCount() {
    return phases.length;
  }

  /**
   * Gets an {@link NBTTagCompound} containing the data for this {@link TrafficSignalPhases} object
   * in NBT format.
   *
   * @return The {@link NBTTagCompound} containing the data for this {@link TrafficSignalPhases}
   *     object in NBT format.
   *     <p>
   *     The returned {@link NBTTagCompound} can be used to reconstruct the
   *     {@link TrafficSignalPhases} object.
   *     </p>
   *
   * @see #fromNBT(NBTTagCompound)
   * @since 1.0
   */
  public NBTTagCompound toNBT() {
    // Create the compound
    NBTTagCompound compound = new NBTTagCompound();

    // Add the list of phases
    for (int i = 0; i < phases.length; i++) {
      // Get the phase
      TrafficSignalPhase phase = phases[i];

      // Add the phase to the compound
      compound.setTag(String.valueOf(i), phase.toNBT());
    }

    // Return the compound
    return compound;
  }

  /**
   * Gets the hash code of this {@link TrafficSignalPhases} object.
   *
   * @return The hash code of this {@link TrafficSignalPhases} object.
   *
   * @since 1.0
   */
  @Override
  public int hashCode() {
    return Arrays.hashCode(phases);
  }

  /**
   * Checks if the given {@link Object} is equal to this {@link TrafficSignalPhases} object.
   *
   * @param o The {@link Object} to check.
   *
   * @return {@code true} if the given {@link Object} is equal to this {@link TrafficSignalPhases}
   *     object, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    TrafficSignalPhases that = (TrafficSignalPhases) o;
    return Arrays.equals(phases, that.phases);
  }
}
