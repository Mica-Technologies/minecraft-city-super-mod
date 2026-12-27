package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Translates the live ring-and-barrier state of {@link RingBarrierState} into a concrete
 * {@link TrafficSignalPhase} that can be applied to the world.
 *
 * <p>The build starts from an all-red / don't-walk baseline across every circuit, then lights the
 * movements being served by each ring at their current interval colour, applies pedestrian Walk /
 * FDW, and finally applies the controller's overlap map (an overlap target follows its green
 * source). This reuses the existing {@link TrafficSignalPhase} signal-state lists and
 * {@link TrafficSignalPhase#apply(World)} machinery — no new signal-setting code.
 *
 * <p>Protected/permissive left turns are supported via the ASC/3 PPLT FYA model: a left phase with a
 * {@code permissivePhase} (opposing-through phase) shows a flashing yellow arrow while that opposing
 * through is green, a solid green/yellow arrow during its own protected phase, and red otherwise.
 * See {@code assets/docs/ADVANCED_MODE_ASC3.md}.
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public final class AdvancedPhaseBuilder {

  private AdvancedPhaseBuilder() {
  }

  /**
   * Builds the phase for the current ring state.
   *
   * @param world    the world
   * @param plan     the programmed phase plan
   * @param circuits the controller circuits
   * @param overlaps the controller overlap map
   * @param ring1    what ring 1 is serving (or {@code null} if ring 1 is dark/all-red)
   * @param ring2    what ring 2 is serving (or {@code null})
   *
   * @return a fully-populated {@link TrafficSignalPhase}
   */
  public static TrafficSignalPhase build(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      RingBarrierState.ServedMovement ring1,
      RingBarrierState.ServedMovement ring2) {
    return build(world, plan, circuits, overlaps, ring1, ring2, null);
  }

  /**
   * Build overload that takes precomputed effective intervals for the plan's vehicle overlaps (by
   * overlap index) — used by {@link RingBarrierState} to apply lag (trailing) green, which needs
   * cross-tick state. A {@code null} entry (or a {@code null}/short list) falls back to the
   * stateless {@link #overlapState} decision.
   */
  public static TrafficSignalPhase build(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      RingBarrierState.ServedMovement ring1,
      RingBarrierState.ServedMovement ring2,
      List<RingBarrierState.VehInterval> overlapIntervals) {
    return build(world, plan, circuits, overlaps, ring1, ring2, overlapIntervals, null);
  }

  /**
   * Build overload that also takes the set of FYA left-phase numbers whose permissive flash should
   * be <em>held</em> (rather than cleared) this tick because their own protected green is imminent —
   * so the head goes FLASH &rarr; protected green directly instead of running a solid-yellow/red
   * clearance it doesn't need. Computed by {@link RingBarrierState}; a {@code null} set holds nothing
   * (the stateless permissive clearance runs).
   */
  public static TrafficSignalPhase build(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      RingBarrierState.ServedMovement ring1,
      RingBarrierState.ServedMovement ring2,
      List<RingBarrierState.VehInterval> overlapIntervals,
      java.util.Set<Integer> holdFlash) {
    return build(world, plan, circuits, overlaps, ring1, ring2, overlapIntervals, holdFlash,
        null);
  }

  /**
   * Build overload that also names the programmed overlaps, by plan index, that the running
   * coordination pattern turns off ({@code overlapOff}; {@code null} or a short array for none).
   * An overlap that is off is not applied at all, so its heads show what the phases of their own
   * circuit give them, exactly as when the overlap is disabled.
   */
  public static TrafficSignalPhase build(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      RingBarrierState.ServedMovement ring1,
      RingBarrierState.ServedMovement ring2,
      List<RingBarrierState.VehInterval> overlapIntervals,
      java.util.Set<Integer> holdFlash,
      boolean[] overlapOff) {
    TrafficSignalPhase phase = redBaseline(circuits);
    applyServed(phase, plan, circuits, ring1);
    applyServed(phase, plan, circuits, ring2);
    applyQueueJump(phase, plan, circuits, ring1);
    applyQueueJump(phase, plan, circuits, ring2);
    List<RingBarrierState.ServedMovement> served = new ArrayList<>(2);
    if (ring1 != null) {
      served.add(ring1);
    }
    if (ring2 != null) {
      served.add(ring2);
    }
    applyFyaLenses(phase, plan, circuits, served, holdFlash, false, null);
    applyOverlaps(phase, overlaps);
    applyProgrammedOverlaps(phase, plan, circuits, served, overlapIntervals, null, false, null,
        overlapOff);
    // No preempt is running on this path — preempt-driven blankout legends stay dark.
    applyAccessoryStates(world, phase, circuits, null);
    return phase;
  }

  /**
   * Applies the plan's phase-based vehicle overlaps (ASC/3 NORMAL overlap type). Each active overlap
   * drives its output circuit+movement heads green while any included phase is green, yellow while an
   * included phase is in yellow clearance (and none green), and red otherwise. The classic use is a
   * right-turn overlap that runs with both its own through and a non-conflicting opposing left.
   *
   * <p>{@code served} is what the rings serve this tick, or, during a preempt, the movements the
   * preempt stage serves (any number), so an overlap follows the phases a preempt runs exactly as
   * it follows the rings: green while an included phase dwells, an FYA overlap flashing while its
   * permissive parent does, and the parents' own clearance at entry and exit (issue #341).</p>
   *
   * <p>A {@code -GRN/YEL} overlap is forced red while a modifier phase is green or yellow on
   * either path. The rings' path has it already in {@code overlapIntervals}; the stateless preempt
   * path applies it here. {@code upcomingGreen} names the phases the next preempt stage starts
   * green, so an overlap one of them modifies clears in the stage before rather than being green
   * when its modifier comes up; {@code null} on the rings' path.</p>
   */
  private static void applyProgrammedOverlaps(TrafficSignalPhase phase,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      List<RingBarrierState.ServedMovement> served,
      List<RingBarrierState.VehInterval> overlapIntervals,
      int[] upcomingGreen, boolean noPermissive, java.util.Set<Integer> keepFlashing,
      boolean[] overlapOff) {
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    for (int i = 0; i < ovs.size(); i++) {
      TrafficSignalProgrammedOverlap ov = ovs.get(i);
      if (!ov.isActive() || ov.getOutputCircuitIndex() >= circuits.getCircuitCount()) {
        continue;
      }
      if (overlapOff != null && i < overlapOff.length && overlapOff[i]) {
        continue; // off in the running pattern: the heads stay with their own circuit's phases
      }
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(ov.getOutputCircuitIndex());
      List<BlockPos> heads = overlapOutputHeads(plan, ov.getOutputCircuitIndex(), circuit,
          ov.getOutputMovement());
      if (heads.isEmpty()) {
        continue;
      }
      if (ov.getOutputMovement() == TrafficSignalPhaseMovement.PED) {
        // Pedestrian overlap: the ped head walks/clears with its included phases' ped intervals.
        phase.removeSignals(heads);
        switch (overlapPedState(ov.getIncludedPhases(), served)) {
          case WALK:
            phase.addWalkSignals(heads);
            break;
          case FDW:
            phase.addFlashDontWalkSignals(heads);
            break;
          case DONT_WALK:
          default:
            phase.addDontWalkSignals(heads);
            break;
        }
        continue;
      }
      RingBarrierState.VehInterval precomputed =
          overlapIntervals != null && i < overlapIntervals.size() ? overlapIntervals.get(i) : null;
      boolean modifierActive = ov.getType() == TrafficSignalOverlapType.MINUS_GREEN_YELLOW
          && (anyServedActive(ov.getModifierPhases(), served)
              || containsAny(ov.getModifierPhases(), upcomingGreen));
      RingBarrierState.VehInterval state =
          precomputed != null ? precomputed : overlapState(ov.getIncludedPhases(), served);
      if (modifierActive) {
        // The bike heads of an overlap that must not run beside a left arrow went green with the
        // arrow in a preempt dwell serving both: the preempt path never applied the modifier.
        state = RingBarrierState.VehInterval.RED;
      }
      if (ov.getPermissivePhases().length > 0) {
        // A preempt that holds permissive lefts red forces an FYA left overlap's flash off as the
        // modifier does (#370), unless it was flashing as the preempt began and its permissive
        // parent has not left green since: clearing it then is a yellow trap (#374). An FYA right
        // yields only to the crosswalk beside it and keeps flashing with its permissive parent
        // (#341).
        boolean leftOverlap = ov.getOutputMovement() == TrafficSignalPhaseMovement.LEFT
            || ov.getOutputMovement() == TrafficSignalPhaseMovement.PROTECTED_LEFT;
        boolean holdRed = noPermissive && leftOverlap
            && (keepFlashing == null || !keepFlashing.contains(i));
        applyFyaOverlap(phase, ov, circuit, heads, state, modifierActive || holdRed, served);
        continue;
      }
      List<BlockPos> lens = fyaLensFor(circuit, ov.getOutputMovement());
      if (!lens.isEmpty()) {
        List<BlockPos> lensOnly = without(lens, heads);
        if (state == RingBarrierState.VehInterval.RED) {
          // The lens may be flashing or clearing for a left phase's permissive turn; a red add-on
          // beside that is a whole indication, so only a dark lens is taken back to red.
          List<BlockPos> dark = new ArrayList<>(lensOnly);
          dark.removeAll(phase.getFyaSignals());
          dark.removeAll(phase.getYellowSignals());
          lensOnly = dark;
        }
        phase.removeSignals(heads);
        phase.removeSignals(lensOnly);
        addCompoundHead(phase, lensOnly, heads, lens, state);
        continue;
      }
      phase.removeSignals(heads);
      switch (state) {
        case GREEN:
          phase.addGreenSignals(heads);
          break;
        case YELLOW:
          phase.addYellowSignals(heads);
          break;
        case RED:
        default:
          phase.addRedSignals(heads);
          break;
      }
    }
  }

  /**
   * FYA overlap display (e.g. a right-turn FYA): included phases are the <i>protected</i> sources
   * and {@link TrafficSignalProgrammedOverlap#getPermissivePhases() permissive} phases drive a
   * flashing yellow arrow, layered under the (trail/lead-aware) protected interval:
   *
   * <ul>
   *   <li>protected interval GREEN &rarr; protected green arrow;</li>
   *   <li>protected interval YELLOW &rarr; solid yellow clearance;</li>
   *   <li>otherwise: permissive phase GREEN &rarr; flashing yellow, YELLOW &rarr; solid yellow
   *       clearance, else red. The {@code -GRN/YEL} modifier still forces red over the flash.</li>
   * </ul>
   *
   * <p>Rendered on the compound head when the output circuit has a flashing lens linked for the
   * output movement (3-section lens + arrow add-on, mirroring {@code applyFyaLenses}); otherwise
   * the output heads themselves flash.
   */
  private static void applyFyaOverlap(TrafficSignalPhase phase,
      TrafficSignalProgrammedOverlap ov, TrafficSignalControllerCircuit circuit,
      List<BlockPos> heads, RingBarrierState.VehInterval protectedInterval,
      boolean modifierActive, List<RingBarrierState.ServedMovement> served) {
    FyaLensState state;
    switch (protectedInterval) {
      case GREEN:
        state = FyaLensState.PROTECTED_GREEN;
        break;
      case YELLOW:
        state = FyaLensState.SOLID_YELLOW;
        break;
      case RED:
      default: {
        // The protected interval is already -GRN/YEL-aware, but its forced RED must not be
        // overridden by the permissive flash.
        RingBarrierState.VehInterval perm =
            modifierActive ? RingBarrierState.VehInterval.RED
                : overlapState(ov.getPermissivePhases(), served);
        state = perm == RingBarrierState.VehInterval.GREEN ? FyaLensState.FLASH
            : perm == RingBarrierState.VehInterval.YELLOW ? FyaLensState.SOLID_YELLOW
                : FyaLensState.RED;
        break;
      }
    }
    List<BlockPos> lens = fyaLensFor(circuit, ov.getOutputMovement());
    phase.removeSignals(heads);
    if (!lens.isEmpty()) {
      // Compound head: 3-section flashing lens + arrow add-on, one valid indication at a time.
      phase.removeSignals(lens);
      switch (state) {
        case PROTECTED_GREEN:
          phase.addOffSignals(lens);
          phase.addGreenSignals(heads);
          break;
        case SOLID_YELLOW:
          phase.addYellowSignals(lens);
          phase.addRedSignals(heads);
          break;
        case FLASH:
          phase.addFyaSignals(lens);
          phase.addRedSignals(heads);
          break;
        case RED:
        default:
          phase.addRedSignals(lens);
          phase.addRedSignals(heads);
          break;
      }
      return;
    }
    switch (state) {
      case PROTECTED_GREEN:
        phase.addGreenSignals(heads);
        break;
      case SOLID_YELLOW:
        phase.addYellowSignals(heads);
        break;
      case FLASH:
        phase.addFyaSignals(heads);
        break;
      case RED:
      default:
        phase.addRedSignals(heads);
        break;
    }
  }

  /** The flashing lens blocks that sit above a movement's green-arrow add-on; empty for none. */
  private static List<BlockPos> fyaLensFor(TrafficSignalControllerCircuit circuit,
      TrafficSignalPhaseMovement movement) {
    switch (movement) {
      case RIGHT:
        return circuit.getFlashingRightSignals();
      case LEFT:
      case PROTECTED_LEFT:
        return circuit.getFlashingLeftSignals();
      default:
        return java.util.Collections.emptyList();
    }
  }

  /** The positions of {@code from} that are not in {@code others}. */
  private static List<BlockPos> without(List<BlockPos> from, List<BlockPos> others) {
    List<BlockPos> out = new ArrayList<>(from);
    out.removeAll(others);
    return out;
  }

  /**
   * Adds both halves of a compound arrow head for a vehicle interval, so they always read as one
   * head: green arrow with the lens dark, yellow lens with the arrow red, or both red. A bimodal
   * head is linked as both halves at once ({@code lens} and {@code heads}); it shows the interval
   * itself. The caller has removed the positions from the phase.
   */
  private static void addCompoundHead(TrafficSignalPhase phase, List<BlockPos> lensOnly,
      List<BlockPos> heads, List<BlockPos> lens, RingBarrierState.VehInterval interval) {
    switch (interval) {
      case GREEN:
        phase.addOffSignals(lensOnly);
        phase.addGreenSignals(heads);
        break;
      case YELLOW: {
        phase.addYellowSignals(lensOnly);
        List<BlockPos> arrowOnly = without(heads, lens);
        phase.addRedSignals(arrowOnly);
        phase.addYellowSignals(without(heads, arrowOnly));
        break;
      }
      case RED:
      default:
        phase.addRedSignals(lensOnly);
        phase.addRedSignals(heads);
        break;
    }
  }

  /**
   * Pure pedestrian-overlap decision: WALK if any included phase is serving WALK, else FDW (flashing
   * don't walk) if any is in ped clearance, else DON'T WALK.
   */
  static RingBarrierState.PedInterval overlapPedState(int[] includedPhases,
      RingBarrierState.ServedMovement ring1, RingBarrierState.ServedMovement ring2) {
    return overlapPedState(includedPhases, pair(ring1, ring2));
  }

  /** {@link #overlapPedState(int[], RingBarrierState.ServedMovement,
   * RingBarrierState.ServedMovement)} over any number of served movements. */
  static RingBarrierState.PedInterval overlapPedState(int[] includedPhases,
      List<RingBarrierState.ServedMovement> served) {
    boolean anyFdw = false;
    for (int p : includedPhases) {
      RingBarrierState.PedInterval pi = servedPed(p, served);
      if (pi == RingBarrierState.PedInterval.WALK) {
        return RingBarrierState.PedInterval.WALK;
      }
      if (pi == RingBarrierState.PedInterval.FDW) {
        anyFdw = true;
      }
    }
    return anyFdw ? RingBarrierState.PedInterval.FDW : RingBarrierState.PedInterval.DONT_WALK;
  }

  /** The pedestrian interval the given phase is served with this tick, or NONE. */
  private static RingBarrierState.PedInterval servedPed(int phaseNumber,
      List<RingBarrierState.ServedMovement> served) {
    for (RingBarrierState.ServedMovement m : served) {
      if (m != null && m.phaseNumber == phaseNumber) {
        return m.pedestrian;
      }
    }
    return RingBarrierState.PedInterval.NONE;
  }

  /** The two rings' movements as a list (either may be {@code null}). */
  private static List<RingBarrierState.ServedMovement> pair(RingBarrierState.ServedMovement ring1,
      RingBarrierState.ServedMovement ring2) {
    List<RingBarrierState.ServedMovement> served = new ArrayList<>(2);
    served.add(ring1);
    served.add(ring2);
    return served;
  }

  /**
   * Pure overlap-interval decision (world-free, unit-testable): green if any included phase is
   * green, else yellow if any included phase is in yellow clearance, else red.
   */
  static RingBarrierState.VehInterval overlapState(int[] includedPhases,
      RingBarrierState.ServedMovement ring1, RingBarrierState.ServedMovement ring2) {
    return overlapState(includedPhases, pair(ring1, ring2));
  }

  /** {@link #overlapState(int[], RingBarrierState.ServedMovement,
   * RingBarrierState.ServedMovement)} over any number of served movements (a preempt stage). */
  static RingBarrierState.VehInterval overlapState(int[] includedPhases,
      List<RingBarrierState.ServedMovement> served) {
    boolean anyYellow = false;
    for (int p : includedPhases) {
      RingBarrierState.VehInterval iv = servedInterval(p, served);
      if (iv == RingBarrierState.VehInterval.GREEN) {
        return RingBarrierState.VehInterval.GREEN;
      }
      if (iv == RingBarrierState.VehInterval.YELLOW) {
        anyYellow = true;
      }
    }
    return anyYellow ? RingBarrierState.VehInterval.YELLOW : RingBarrierState.VehInterval.RED;
  }

  /**
   * Resolves an overlap's output signal heads from its circuit and movement. A left output carries
   * the circuit's protected heads only while no PROTECTED phase on that circuit owns them, as
   * {@link #applyServed} does for a left phase.
   */
  private static List<BlockPos> overlapOutputHeads(TrafficSignalProgrammedPhasePlan plan,
      int circuitIndex, TrafficSignalControllerCircuit circuit,
      TrafficSignalPhaseMovement movement) {
    switch (movement) {
      case RIGHT:
        return circuit.getRightSignals();
      case THROUGH:
        return circuit.getThroughSignals();
      case LEFT:
      case PROTECTED_LEFT: {
        List<BlockPos> combined = new ArrayList<>(circuit.getLeftSignals());
        if (!plan.hasProtectedPhaseFor(circuitIndex)) {
          combined.addAll(circuit.getProtectedSignals());
        }
        return combined;
      }
      case PROTECTED:
        return circuit.getProtectedSignals();
      case PED: {
        List<BlockPos> peds = new ArrayList<>(circuit.getPedestrianSignals());
        peds.addAll(circuit.getPedestrianAccessorySignals());
        return peds;
      }
      default:
        return new ArrayList<>();
    }
  }

  /**
   * Where an FYA left overlap shows its flash: its circuit's compound flashing-left lens, or its
   * output heads when the circuit has none, as {@link #applyFyaOverlap} draws it. Empty when the
   * overlap's circuit is missing.
   */
  static List<BlockPos> fyaLeftOverlapFlashPositions(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalProgrammedOverlap ov, TrafficSignalControllerCircuits circuits) {
    int ci = ov.getOutputCircuitIndex();
    if (ci < 0 || ci >= circuits.getCircuitCount()) {
      return java.util.Collections.emptyList();
    }
    TrafficSignalControllerCircuit circuit = circuits.getCircuit(ci);
    List<BlockPos> lens = circuit.getFlashingLeftSignals();
    return lens.isEmpty() ? overlapOutputHeads(plan, ci, circuit, ov.getOutputMovement()) : lens;
  }

  /** The four compound FYA-head indications (3-section lens + 1-section green-arrow add-on). */
  public enum FyaLensState { PROTECTED_GREEN, SOLID_YELLOW, FLASH, RED }

  /**
   * The stateless (instantaneous) FYA-head indication for a PPLT left, from the left phase's own
   * served interval and its opposing-through ("permissive") interval. FLASH&harr;RED clearance
   * sequencing is layered on statefully by {@link RingBarrierState}; this is the base decision.
   *
   * <ul>
   *   <li>own phase served GREEN &rarr; protected green arrow;</li>
   *   <li>own phase served YELLOW &rarr; solid yellow arrow (protected clearance);</li>
   *   <li>own phase served RED, or not served with the opposing through red &rarr; red arrow;</li>
   *   <li>not served, opposing through GREEN &rarr; flashing yellow (permissive);</li>
   *   <li>not served, opposing through YELLOW &rarr; solid yellow arrow — the permissive flash
   *       clears <em>concurrently</em> with the opposing through's change interval, so both reach
   *       red together (rather than the flash lingering and clearing a yellow-interval late).</li>
   * </ul>
   */
  static FyaLensState baseFyaState(RingBarrierState.VehInterval servedThis,
      RingBarrierState.VehInterval permInterval, boolean hasPermissive) {
    if (servedThis == RingBarrierState.VehInterval.GREEN) {
      return FyaLensState.PROTECTED_GREEN;
    }
    if (servedThis == RingBarrierState.VehInterval.YELLOW) {
      return FyaLensState.SOLID_YELLOW;
    }
    if (servedThis == RingBarrierState.VehInterval.RED) {
      return FyaLensState.RED;
    }
    if (hasPermissive) {
      if (permInterval == RingBarrierState.VehInterval.GREEN) {
        return FyaLensState.FLASH;
      }
      if (permInterval == RingBarrierState.VehInterval.YELLOW) {
        return FyaLensState.SOLID_YELLOW;
      }
    }
    return FyaLensState.RED;
  }

  /**
   * Drives every FYA compound head — an active LEFT / PROTECTED_LEFT phase whose circuit has a
   * non-empty {@link TrafficSignalControllerCircuit#getFlashingLeftSignals() flashing-left lens} —
   * to a single valid combined indication, authoritative over {@link #applyServed} for its two
   * lenses. This mirrors the normal-mode {@code applyLeftTurnStatesByFacing} mapping so both modes
   * render an FYA head identically (never red-on-3-section with green-on-add-on):
   *
   * <ul>
   *   <li>PROTECTED_GREEN &rarr; 3-section OFF, green-arrow add-on GREEN;</li>
   *   <li>SOLID_YELLOW &rarr; 3-section YELLOW, add-on RED;</li>
   *   <li>FLASH &rarr; 3-section flashing yellow, add-on RED;</li>
   *   <li>RED &rarr; 3-section RED, add-on RED.</li>
   * </ul>
   */
  private static void applyFyaLenses(TrafficSignalPhase phase,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      List<RingBarrierState.ServedMovement> served,
      java.util.Set<Integer> holdFlash, boolean noPermissive, java.util.Set<Integer> keepFlashing) {
    for (TrafficSignalProgrammedPhase p : plan.getPhases()) {
      if (!p.isActive()) {
        continue;
      }
      if (p.getMovement() != TrafficSignalPhaseMovement.LEFT
          && p.getMovement() != TrafficSignalPhaseMovement.PROTECTED_LEFT) {
        continue;
      }
      int ci = p.getCircuitIndex();
      if (ci < 0 || ci >= circuits.getCircuitCount()) {
        continue;
      }
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(ci);
      List<BlockPos> fyaLens = circuit.getFlashingLeftSignals();
      if (fyaLens.isEmpty()) {
        continue; // not an FYA compound head
      }
      RingBarrierState.VehInterval servedThis = servedInterval(p.getPhaseNumber(), served);
      FyaLensState state = baseFyaState(servedThis,
          servedInterval(p.getPermissivePhase(), served), p.getPermissivePhase() > 0);
      // Hold the permissive flash instead of clearing it when this left's protected green is
      // imminent (going FLASH → protected green needs no solid-yellow/red — the opposing through's
      // own clearance suffices). Only overrides the permissive clearance, never the left's own
      // protected clearance (servedThis != null).
      if (servedThis == null && holdFlash != null && holdFlash.contains(p.getPhaseNumber())
          && (state == FyaLensState.SOLID_YELLOW || state == FyaLensState.RED)) {
        state = FyaLensState.FLASH;
      }
      // A preempt that does not allow permissive lefts (TrafficSignalPreempt#isPermissiveLefts)
      // holds every FYA left it does not serve red, whatever its permissive phase does: an
      // emergency vehicle's dwell must not tell the opposing left it may turn across the
      // approach the vehicle is coming down (issue #370). The exception is a left that was
      // already flashing as the preempt began (keepFlashing): taking it to yellow and red while
      // its opposing through stays green is a yellow trap (#374), so it keeps flashing, and clears
      // with that through, until the through first leaves green. It never starts flashing again.
      if (servedThis == null && noPermissive
          && (keepFlashing == null || !keepFlashing.contains(p.getPhaseNumber()))
          && (state == FyaLensState.FLASH || state == FyaLensState.SOLID_YELLOW)) {
        state = FyaLensState.RED;
      }
      List<BlockPos> arrowLens = circuit.getLeftSignals();
      phase.removeSignals(fyaLens);
      phase.removeSignals(arrowLens);
      switch (state) {
        case PROTECTED_GREEN:
          phase.addOffSignals(fyaLens);
          phase.addGreenSignals(arrowLens);
          break;
        case SOLID_YELLOW:
          phase.addYellowSignals(fyaLens);
          phase.addRedSignals(arrowLens);
          break;
        case FLASH:
          phase.addFyaSignals(fyaLens);
          phase.addRedSignals(arrowLens);
          break;
        case RED:
        default:
          phase.addRedSignals(fyaLens);
          phase.addRedSignals(arrowLens);
          break;
      }
    }
  }

  /**
   * Whether any of {@code phases} is served green or yellow this tick. Used by the
   * {@code -GRN/YEL} overlap type to drop the overlap to red while a modifier movement runs.
   */
  static boolean anyServedActive(int[] phases, RingBarrierState.ServedMovement ring1,
      RingBarrierState.ServedMovement ring2) {
    return anyServedActive(phases, pair(ring1, ring2));
  }

  /** {@link #anyServedActive(int[], RingBarrierState.ServedMovement,
   * RingBarrierState.ServedMovement)} over any number of served movements. */
  /** Whether any of {@code phases} is in {@code among} ({@code null} holds none). */
  private static boolean containsAny(int[] phases, int[] among) {
    if (among == null) {
      return false;
    }
    for (int p : phases) {
      for (int a : among) {
        if (p == a) {
          return true;
        }
      }
    }
    return false;
  }

  static boolean anyServedActive(int[] phases, List<RingBarrierState.ServedMovement> served) {
    for (int p : phases) {
      RingBarrierState.VehInterval iv = servedInterval(p, served);
      if (iv == RingBarrierState.VehInterval.GREEN || iv == RingBarrierState.VehInterval.YELLOW) {
        return true;
      }
    }
    return false;
  }

  /**
   * The interval the given phase is served at this tick among {@code served} movements (the two
   * rings', or a preempt stage's, which may be more than two), or {@code null}.
   */
  static RingBarrierState.VehInterval servedInterval(int phaseNumber,
      List<RingBarrierState.ServedMovement> served) {
    for (RingBarrierState.ServedMovement m : served) {
      if (m != null && m.phaseNumber == phaseNumber) {
        return m.vehicle;
      }
    }
    return null;
  }

  /**
   * Builds a phase that lights a given set of NEMA phases at one interval, with everything else red
   * — used by preemption's track-clear / dwell stages. An empty {@code phaseNumbers} yields an
   * all-red phase (used for preempt enter/exit clearance).
   *
   * @param phaseNumbers the phases to serve
   * @param interval     the vehicle interval to display them at
   */
  public static TrafficSignalPhase buildForPhases(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      Collection<Integer> phaseNumbers,
      RingBarrierState.VehInterval interval) {
    return buildForPhases(world, plan, circuits, overlaps, phaseNumbers, interval, null);
  }

  /**
   * As {@link #buildForPhases(World, TrafficSignalProgrammedPhasePlan,
   * TrafficSignalControllerCircuits, TrafficSignalControllerOverlaps, Collection,
   * RingBarrierState.VehInterval)}, for a phase built while a preempt is running.
   *
   * @param activePreempt the preempt currently running, whose {@code signCircuits} illuminate their
   *                      No-U-Turn / Train blankout signs for the whole sequence; {@code null} when
   *                      no preempt is running.
   *
   * @since 2026.7
   */
  public static TrafficSignalPhase buildForPhases(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      Collection<Integer> phaseNumbers,
      RingBarrierState.VehInterval interval,
      TrafficSignalPreempt activePreempt) {
    return buildForPhases(world, plan, circuits, overlaps, phaseNumbers, interval, activePreempt,
        null);
  }

  /**
   * As {@link #buildForPhases(World, TrafficSignalProgrammedPhasePlan,
   * TrafficSignalControllerCircuits, TrafficSignalControllerOverlaps, Collection,
   * RingBarrierState.VehInterval, TrafficSignalPreempt)}, naming the phases the next preempt stage
   * starts green ({@code null} for none): see {@link #buildForMovements(World,
   * TrafficSignalProgrammedPhasePlan, TrafficSignalControllerCircuits,
   * TrafficSignalControllerOverlaps, List, TrafficSignalPreempt, int[])}.
   */
  public static TrafficSignalPhase buildForPhases(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      Collection<Integer> phaseNumbers,
      RingBarrierState.VehInterval interval,
      TrafficSignalPreempt activePreempt,
      int[] upcomingGreen) {
    List<RingBarrierState.ServedMovement> served = new ArrayList<>(phaseNumbers.size());
    for (int n : phaseNumbers) {
      served.add(new RingBarrierState.ServedMovement(n, interval,
          RingBarrierState.PedInterval.NONE));
    }
    return buildForMovements(world, plan, circuits, overlaps, served, activePreempt,
        upcomingGreen);
  }

  /**
   * Builds a phase from an explicit list of served movements over the all-red baseline, each with
   * its own vehicle and pedestrian interval — the form the preempt stages need when some
   * movements continue green while others clear yellow &rarr; red beside them.
   */
  public static TrafficSignalPhase buildForMovements(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      List<RingBarrierState.ServedMovement> served,
      TrafficSignalPreempt activePreempt) {
    return buildForMovements(world, plan, circuits, overlaps, served, activePreempt, null);
  }

  /**
   * As {@link #buildForMovements(World, TrafficSignalProgrammedPhasePlan,
   * TrafficSignalControllerCircuits, TrafficSignalControllerOverlaps, List,
   * TrafficSignalPreempt)}, with {@code upcomingGreen} the phases the next preempt stage starts
   * green ({@code null} for none). A {@code -GRN/YEL} overlap one of them modifies is cleared in
   * this stage, so its heads have had their yellow before the modifier comes up rather than being
   * green beside it.
   */
  public static TrafficSignalPhase buildForMovements(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      List<RingBarrierState.ServedMovement> served,
      TrafficSignalPreempt activePreempt,
      int[] upcomingGreen) {
    return buildForMovements(world, plan, circuits, overlaps, served, activePreempt,
        upcomingGreen, null, null);
  }

  /**
   * As {@link #buildForMovements(World, TrafficSignalProgrammedPhasePlan,
   * TrafficSignalControllerCircuits, TrafficSignalControllerOverlaps, List, TrafficSignalPreempt,
   * int[])}, naming the FYA left phases ({@code keepLefts}) and FYA left overlaps, by plan index
   * ({@code keepOverlaps}), that a preempt holding permissive lefts red lets keep flashing: those
   * flashing as it began whose opposing through has not left green since (#374). {@code null}
   * names none.
   */
  public static TrafficSignalPhase buildForMovements(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      List<RingBarrierState.ServedMovement> served,
      TrafficSignalPreempt activePreempt,
      int[] upcomingGreen,
      java.util.Set<Integer> keepLefts,
      java.util.Set<Integer> keepOverlaps) {
    return buildForMovements(world, plan, circuits, overlaps, served, activePreempt,
        upcomingGreen, keepLefts, keepOverlaps, null);
  }

  /**
   * As {@link #buildForMovements(World, TrafficSignalProgrammedPhasePlan,
   * TrafficSignalControllerCircuits, TrafficSignalControllerOverlaps, List, TrafficSignalPreempt,
   * int[], java.util.Set, java.util.Set)}, naming the programmed overlaps, by plan index, that the
   * running coordination pattern turns off ({@code null} for none). A preempt serves the phases
   * it names whatever the pattern omits, but an overlap the pattern turned off stays off: its
   * heads belong to their own circuit's phases while that pattern runs.
   */
  public static TrafficSignalPhase buildForMovements(World world,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      List<RingBarrierState.ServedMovement> served,
      TrafficSignalPreempt activePreempt,
      int[] upcomingGreen,
      java.util.Set<Integer> keepLefts,
      java.util.Set<Integer> keepOverlaps,
      boolean[] overlapOff) {
    TrafficSignalPhase phase = redBaseline(circuits);
    boolean anyGreen = false;
    for (RingBarrierState.ServedMovement movement : served) {
      applyServed(phase, plan, circuits, movement);
      anyGreen |= movement.vehicle == RingBarrierState.VehInterval.GREEN;
    }
    // FYA compound heads must be driven as one combined indication here too, or a preempt
    // dwell/track-clear serving a left phase shows a red 3-section lens under a lit green arrow.
    boolean noPermissive = activePreempt != null && !activePreempt.isPermissiveLefts();
    applyFyaLenses(phase, plan, circuits, served, null, noPermissive, keepLefts);
    if (anyGreen) {
      applyOverlaps(phase, overlaps);
    }
    // The programmed (tcAdv.ov) overlaps follow the preempt's movements too: an overlap whose
    // included phase dwells is green with it, an FYA overlap flashes while its permissive parent
    // dwells, and entry and exit clear it with its parents. Left out, every overlap head went red
    // for the whole preempt, even on the approach being preempted (issue #341). Stateless here:
    // no lag, lead or parent-to-parent hold is run inside a preempt.
    applyProgrammedOverlaps(phase, plan, circuits, served, null, upcomingGreen, noPermissive,
        keepOverlaps, overlapOff);
    applyAccessoryStates(world, phase, circuits, activePreempt);
    return phase;
  }

  /**
   * Drives the per-circuit accessory devices from the finished phase, mirroring NORMAL mode:
   * advance-warning beacons flash yellow whenever their circuit's through signals are not green
   * (off otherwise), and NO-TURN blankout signs light per-facing wherever the corresponding turn
   * is neither protected (green) nor permissive (FYA). Must run after every vehicle state is
   * final — both decisions read the phase's green/FYA lists.
   */
  private static void applyAccessoryStates(World world, TrafficSignalPhase phase,
      TrafficSignalControllerCircuits circuits, TrafficSignalPreempt activePreempt) {
    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      if (!circuit.getBeaconSignals().isEmpty()) {
        boolean throughGreen = false;
        for (BlockPos throughPos : circuit.getThroughSignals()) {
          if (phase.getGreenSignals().contains(throughPos)) {
            throughGreen = true;
            break;
          }
        }
        phase.removeSignals(circuit.getBeaconSignals());
        if (throughGreen) {
          phase.addOffSignals(circuit.getBeaconSignals());
        } else {
          phase.addYellowSignals(circuit.getBeaconSignals());
        }
      }
      if (!circuit.getNoTurnBlankoutSignals().isEmpty()) {
        phase.removeSignals(circuit.getNoTurnBlankoutSignals());
        boolean preemptSignsLit = activePreempt != null && activePreempt.lightsSignsOnCircuit(i);
        TrafficSignalControllerTickerUtilities.addBlankoutSignalsToPhase(world, circuit, phase,
            preemptSignsLit);
      }
    }
  }

  /**
   * Lights the queue jump heads of a phase whose green is being held for a bus: the white transit
   * bar, while the phase's general heads are still red. They are dark the rest of the time (the
   * baseline), so ending the jump takes them from lit to dark, never green to red.
   */
  private static void applyQueueJump(TrafficSignalPhase phase,
      TrafficSignalProgrammedPhasePlan plan, TrafficSignalControllerCircuits circuits,
      RingBarrierState.ServedMovement movement) {
    if (movement == null || !movement.queueJump) {
      return;
    }
    TrafficSignalProgrammedPhase programmed = plan.getPhase(movement.phaseNumber);
    if (programmed == null) {
      return;
    }
    int ci = programmed.getCircuitIndex();
    if (ci < 0 || ci >= circuits.getCircuitCount()) {
      return;
    }
    List<BlockPos> heads = circuits.getCircuit(ci).getQueueJumpSignals();
    phase.removeSignals(heads);
    phase.addGreenSignals(heads);
  }

  /** Creates the all-red / don't-walk baseline across every circuit. */
  private static TrafficSignalPhase redBaseline(TrafficSignalControllerCircuits circuits) {
    TrafficSignalPhase phase = new TrafficSignalPhase(
        TrafficSignalPhase.CIRCUIT_NOT_APPLICABLE, TrafficSignalPhaseApplicability.NONE);
    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      phase.addRedSignals(circuit.getThroughSignals());
      phase.addRedSignals(circuit.getLeftSignals());
      phase.addRedSignals(circuit.getRightSignals());
      phase.addRedSignals(circuit.getProtectedSignals());
      phase.addRedSignals(circuit.getFlashingLeftSignals());
      phase.addRedSignals(circuit.getFlashingRightSignals());
      phase.addDontWalkSignals(circuit.getPedestrianSignals());
      phase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
      phase.addDontWalkSignals(circuit.getPedestrianBeaconSignals());
      phase.addOffSignals(circuit.getBeaconSignals());
      phase.addOffSignals(circuit.getNoTurnBlankoutSignals());
      phase.addOffSignals(circuit.getQueueJumpSignals());
    }
    return phase;
  }

  /** Applies the overlap map: any overlap target of a now-green signal follows it to green. */
  private static void applyOverlaps(TrafficSignalPhase phase,
      TrafficSignalControllerOverlaps overlaps) {
    List<BlockPos> greenSnapshot = new ArrayList<>(phase.getGreenSignals());
    for (BlockPos source : greenSnapshot) {
      List<BlockPos> targets = overlaps.getOverlapsForSource(source);
      if (targets != null) {
        for (BlockPos target : targets) {
          phase.moveOverlapSignalToGreen(target);
        }
      }
    }
  }

  /**
   * Reassigns the signals of the movement served by {@code served} from the red baseline to their
   * current interval colour, plus pedestrian Walk/FDW where applicable.
   */
  private static void applyServed(TrafficSignalPhase phase,
      TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits,
      RingBarrierState.ServedMovement served) {
    if (served == null) {
      return;
    }
    TrafficSignalProgrammedPhase programmed = plan.getPhase(served.phaseNumber);
    if (programmed == null || programmed.getCircuitIndex() < 0
        || programmed.getCircuitIndex() >= circuits.getCircuitCount()) {
      return;
    }
    TrafficSignalControllerCircuit circuit = circuits.getCircuit(programmed.getCircuitIndex());

    // Vehicle signals for the movement.
    List<BlockPos> vehicleSignals = new ArrayList<>();
    switch (programmed.getMovement()) {
      case THROUGH:
        vehicleSignals.addAll(circuit.getThroughSignals());
        // A through phase also serves the concurrent right turn.
        vehicleSignals.addAll(circuit.getRightSignals());
        break;
      case LEFT:
      case PROTECTED_LEFT:
        // The protected (bus/train/bike lane) heads ride with the left turn unless a PROTECTED
        // phase on this circuit serves them on their own.
        if (!plan.hasProtectedPhaseFor(programmed.getCircuitIndex())) {
          vehicleSignals.addAll(circuit.getProtectedSignals());
        }
        vehicleSignals.addAll(circuit.getLeftSignals());
        break;
      case RIGHT:
        vehicleSignals.addAll(circuit.getRightSignals());
        break;
      case PROTECTED:
        vehicleSignals.addAll(circuit.getProtectedSignals());
        break;
      case PED:
        // Pedestrian-only phase: no vehicle movement of its own.
        break;
      default:
        break;
    }

    if (!vehicleSignals.isEmpty()) {
      phase.removeSignals(vehicleSignals);
      switch (served.vehicle) {
        case GREEN:
          if (served.flashingGreen) {
            phase.addFlashingGreenSignals(vehicleSignals);
          } else {
            phase.addGreenSignals(vehicleSignals);
          }
          break;
        case YELLOW:
          phase.addYellowSignals(vehicleSignals);
          break;
        case RED:
        default:
          if (served.redAmber) {
            phase.addRedAmberSignals(vehicleSignals);
          } else {
            phase.addRedSignals(vehicleSignals);
          }
          break;
      }
    }

    // A right-turn head may be two blocks: a lens linked as a flashing right above the green-arrow
    // add-on lit here. The lens has to follow, or it stays red over a lit green arrow. A right
    // that runs with its through keeps its green arrow, as a right head without a lens does; a
    // junction that wants it to flash there uses an overlap with permissive phases.
    if (programmed.getMovement() == TrafficSignalPhaseMovement.THROUGH
        || programmed.getMovement() == TrafficSignalPhaseMovement.RIGHT) {
      List<BlockPos> arrows = circuit.getRightSignals();
      List<BlockPos> lens = arrows.isEmpty() ? java.util.Collections.<BlockPos>emptyList()
          : without(circuit.getFlashingRightSignals(), arrows);
      if (!lens.isEmpty()) {
        phase.removeSignals(lens);
        switch (served.vehicle) {
          case GREEN:
            phase.addOffSignals(lens);
            break;
          case YELLOW: {
            List<BlockPos> arrowOnly = without(arrows, circuit.getFlashingRightSignals());
            phase.addYellowSignals(lens);
            phase.removeSignals(arrowOnly);
            phase.addRedSignals(arrowOnly);
            break;
          }
          case RED:
          default:
            phase.addRedSignals(lens);
            break;
        }
      }
    }

    // Pedestrian interval (for through / ped movements).
    if (served.pedestrian != RingBarrierState.PedInterval.NONE) {
      List<BlockPos> peds = new ArrayList<>(circuit.getPedestrianSignals());
      peds.addAll(circuit.getPedestrianAccessorySignals());
      phase.removeSignals(peds);
      switch (served.pedestrian) {
        case WALK:
          phase.addWalkSignals(peds);
          break;
        case FDW:
          phase.addFlashDontWalkSignals(peds);
          break;
        case DONT_WALK:
        default:
          phase.addDontWalkSignals(peds);
          break;
      }
    }
  }
}
