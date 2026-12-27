package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.google.common.collect.Lists;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityBlankoutBox;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Tuple;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Utility class for the {@link TrafficSignalControllerTicker} which provides core functionality to
 * the various tick methods without cluttering the class and possibly making it more difficult to
 * interpret/understand.
 *
 * @author Mica Technologies
 * @version 1.0
 * @since 2023.2.0
 */
public class TrafficSignalControllerTickerUtilities {

  /**
   * Gets the flashing don't walk transition phase for the transition from the specified current
   * phase to the specified upcoming phase.
   *
   * @param currentPhase  The current phase.
   * @param upcomingPhase The upcoming phase.
   *
   * @return The flashing don't walk transition phase for the transition from the specified current
   *     phase to the specified upcoming phase.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getFlashDontWalkTransitionPhaseForUpcoming(
      TrafficSignalPhase currentPhase,
      TrafficSignalPhase upcomingPhase) {
    return getFlashDontWalkTransitionPhaseForUpcoming(currentPhase, upcomingPhase,
        Collections.emptySet());
  }

  /**
   * Gets the flashing don't walk transition phase as
   * {@link #getFlashDontWalkTransitionPhaseForUpcoming(TrafficSignalPhase, TrafficSignalPhase)}
   * does, for circuits with no-turn signs. A lit sign shares the walk list with the pedestrian
   * heads, but nobody crosses on it: it needs no clearance and stays lit through one.
   *
   * @param currentPhase  The current phase.
   * @param upcomingPhase The upcoming phase.
   * @param signs         The no-turn blankout signs, from {@link #blankoutSigns}.
   *
   * @return The flashing don't walk transition phase, or null if no pedestrian head needs one.
   *
   * @since 2026.12
   */
  public static TrafficSignalPhase getFlashDontWalkTransitionPhaseForUpcoming(
      TrafficSignalPhase currentPhase,
      TrafficSignalPhase upcomingPhase,
      Set<BlockPos> signs) {
    // Check for green walk signals in the current phase
    TrafficSignalPhase flashDontWalkTransitionPhase = null;
    if (currentPhase.getWalkSignals().size() > 0) {
      // Create the flash don't walk transition phase
      TrafficSignalPhase tempFlashDontWalkTransitionPhase =
          new TrafficSignalPhase(currentPhase.getCircuit(),
              upcomingPhase,
              TrafficSignalPhaseApplicability.FLASH_DONT_WALK_TRANSITIONING);

      // Add the current phase walk signals to the flash don't walk transition phase
      boolean flashDontWalkSignalsAdded = false;
      for (BlockPos walkSignal : currentPhase.getWalkSignals()) {
        // Check if walk signal is still in walk state in the upcoming phase (stay in walk state)
        if (signs.contains(walkSignal) || upcomingPhase.getWalkSignals().contains(walkSignal)) {
          // Add walk signal to flash don't walk transition phase (stay in walk state)
          tempFlashDontWalkTransitionPhase.addWalkSignal(walkSignal);
        }
        // Otherwise, walk signal is not in walk state in the upcoming phase (transition to don't
        // walk state)
        else {
          // Add don't walk signal to flash don't walk transition phase (transition to don't walk
          // state)
          tempFlashDontWalkTransitionPhase.addFlashDontWalkSignal(walkSignal);
          flashDontWalkSignalsAdded = true;
        }
      }

      // Check if flash don't walk signals were added to the flash don't walk transition phase
      if (flashDontWalkSignalsAdded) {
        // Build the rest of the phase (no need to do before and waste tick time otherwise)
        // Copy the previous phase signals to the flash don't walk transition phase (except for
        // walk signals)
        tempFlashDontWalkTransitionPhase.addOffSignals(currentPhase.getOffSignals());
        tempFlashDontWalkTransitionPhase.addFyaSignals(currentPhase.getFyaSignals());
        tempFlashDontWalkTransitionPhase.addRedSignals(currentPhase.getRedSignals());
        tempFlashDontWalkTransitionPhase.addYellowSignals(currentPhase.getYellowSignals());
        tempFlashDontWalkTransitionPhase.addGreenSignals(currentPhase.getGreenSignals());
        tempFlashDontWalkTransitionPhase.addFlashDontWalkSignals(
            currentPhase.getFlashDontWalkSignals());
        tempFlashDontWalkTransitionPhase.addDontWalkSignals(currentPhase.getDontWalkSignals());

        // Set the flash don't walk transition phase
        flashDontWalkTransitionPhase = tempFlashDontWalkTransitionPhase;
      }
    }

    // Return resulting flash don't walk transition phase (null if none)
    return flashDontWalkTransitionPhase;
  }

  /**
   * Every no-turn blankout sign linked to the controller.
   *
   * @param circuits the controller's circuits
   *
   * @return the signs' positions; empty for most junctions
   *
   * @since 2026.12
   */
  public static Set<BlockPos> blankoutSigns(TrafficSignalControllerCircuits circuits) {
    Set<BlockPos> signs = new HashSet<>();
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      signs.addAll(circuit.getNoTurnBlankoutSignals());
    }
    return signs;
  }

  /**
   * Whether going straight from one phase to another takes a pedestrian head from WALK to DON'T
   * WALK with no flashing don't walk between them.
   *
   * @param from  the phase being left
   * @param to    the phase that would follow it directly
   * @param signs the no-turn blankout signs, from {@link #blankoutSigns}, which may change at once
   *
   * @return whether a WALK would be cut short
   *
   * @since 2026.12
   */
  public static boolean cutsWalk(TrafficSignalPhase from, TrafficSignalPhase to,
      Set<BlockPos> signs) {
    for (BlockPos walkSignal : from.getWalkSignals()) {
      if (!signs.contains(walkSignal) && !to.getWalkSignals().contains(walkSignal)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Gets the yellow transition phase for the transition from the specified current phase to the
   * specified upcoming phase.
   *
   * @param currentPhase  The current phase.
   * @param upcomingPhase The upcoming phase.
   *
   * @return The yellow transition phase for the transition from the specified current phase to the
   *     specified upcoming phase.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getYellowTransitionPhaseForUpcoming(
      TrafficSignalPhase currentPhase,
      TrafficSignalPhase upcomingPhase) {
    // Create the yellow transition phase
    TrafficSignalPhase yellowTransitionPhase =
        new TrafficSignalPhase(currentPhase.getCircuit(), upcomingPhase,
            TrafficSignalPhaseApplicability.YELLOW_TRANSITIONING);

    // Copy the previous phase signals to the yellow transition phase (except for off/green/FYA
    // signals)
    yellowTransitionPhase.addRedSignals(currentPhase.getRedSignals());
    yellowTransitionPhase.addYellowSignals(currentPhase.getYellowSignals());
    yellowTransitionPhase.addWalkSignals(currentPhase.getWalkSignals());
    yellowTransitionPhase.addDontWalkSignals(currentPhase.getFlashDontWalkSignals());
    yellowTransitionPhase.addDontWalkSignals(currentPhase.getDontWalkSignals());

    // Add the current phase green signals to the yellow transition phase
    for (BlockPos greenSignal : currentPhase.getGreenSignals()) {
      // Check if green signal is still in green state in the upcoming phase (stay in green state)
      if (upcomingPhase.getGreenSignals().contains(greenSignal)) {
        yellowTransitionPhase.addGreenSignal(greenSignal);
      }
      // Otherwise, green signal is not in green state in the upcoming phase (transition to
      // yellow state). This applies to all transitions including GREEN→FYA — the yellow
      // clearance interval must always occur per MUTCD requirements.
      else {
        yellowTransitionPhase.addYellowSignal(greenSignal);
      }
    }

    // FYA signals: stay FYA when the upcoming phase also has them FYA (no state change) and
    // when the movement is going PROTECTED — the permissive flash continues through the
    // adjacent through's clearance and then goes straight to the green arrow (FYA -> GREEN
    // needs no clearance; MUTCD lagging-left operation). In the compound hybrid layout that
    // means the 3-section block keeps flashing while its add-on waits at red, then goes OFF as
    // the add-on lights green; a bimodal head simply flips its section from flashing yellow to
    // solid green. Only FYA ending restrictively (upcoming RED) gets the solid yellow arrow.
    for (BlockPos fyaSignal : currentPhase.getFyaSignals()) {
      if (fyaContinuesInto(upcomingPhase, fyaSignal)) {
        yellowTransitionPhase.addFyaSignal(fyaSignal);
      } else {
        yellowTransitionPhase.addYellowSignal(fyaSignal);
      }
    }

    // Off signals going to a non-off state get yellow clearance. In the compound hybrid
    // left/right layout, the 3-section block (flashingLeftSignals / flashingRightSignals)
    // is OFF during protected green (the add-on block shows the green arrow instead).
    // When transitioning away, the 3-section block must display its solid yellow arrow
    // section as clearance. Signals staying off are preserved as off.
    for (BlockPos offSignal : currentPhase.getOffSignals()) {
      if (upcomingPhase.getOffSignals().contains(offSignal)) {
        yellowTransitionPhase.addOffSignal(offSignal);
      } else {
        yellowTransitionPhase.addYellowSignal(offSignal);
      }
    }

    // Return resulting yellow transition phase
    return yellowTransitionPhase;
  }

  /**
   * Gets the red transition phase for the transition from the specified current phase to the
   * specified upcoming phase.
   *
   * @param currentPhase  The current phase.
   * @param upcomingPhase The upcoming phase.
   *
   * @return The red transition phase for the transition from the specified current phase to the
   *     specified upcoming phase.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getRedTransitionPhaseForUpcoming(TrafficSignalPhase currentPhase,
      TrafficSignalPhase upcomingPhase) {
    // Create the red transition phase
    TrafficSignalPhase redTransitionPhase =
        new TrafficSignalPhase(currentPhase.getCircuit(), upcomingPhase,
            TrafficSignalPhaseApplicability.RED_TRANSITIONING);

    // Copy non-vehicle signals
    redTransitionPhase.addOffSignals(currentPhase.getOffSignals());
    redTransitionPhase.addWalkSignals(currentPhase.getWalkSignals());
    redTransitionPhase.addFlashDontWalkSignals(currentPhase.getFlashDontWalkSignals());
    redTransitionPhase.addDontWalkSignals(currentPhase.getDontWalkSignals());
    redTransitionPhase.addRedSignals(currentPhase.getRedSignals());

    // Yellow signals become red
    redTransitionPhase.addRedSignals(currentPhase.getYellowSignals());

    // FYA signals staying FYA in the upcoming phase, or going protected (FYA -> green arrow
    // needs no clearance), are preserved — no red blip for a permissive movement that continues.
    // All others become red. (An FYA that is ending restrictively was already turned yellow by
    // the yellow transition and is handled by the yellow -> red rule above.)
    for (BlockPos fyaSignal : currentPhase.getFyaSignals()) {
      if (fyaContinuesInto(upcomingPhase, fyaSignal)) {
        redTransitionPhase.addFyaSignal(fyaSignal);
      } else {
        redTransitionPhase.addRedSignal(fyaSignal);
      }
    }

    // Green signals that stay green in the upcoming phase remain green (no unnecessary
    // red blip); all others become red
    for (BlockPos greenSignal : currentPhase.getGreenSignals()) {
      if (upcomingPhase.getGreenSignals().contains(greenSignal)) {
        redTransitionPhase.addGreenSignal(greenSignal);
      } else {
        redTransitionPhase.addRedSignal(greenSignal);
      }
    }

    // Return resulting red transition phase
    return redTransitionPhase;
  }

  /**
   * Whether a head that is currently showing the permissive flashing yellow arrow keeps flashing
   * into {@code upcomingPhase}: it does when the upcoming phase has it FYA again, and when the
   * movement is going protected — the upcoming phase has the head OFF (compound hybrid 3-section
   * whose add-on lights green) or GREEN (bimodal head, or the resolved state of a dual-member
   * head). FYA -> green arrow needs no clearance; only FYA -> RED does.
   *
   * @since 2026.8
   */
  static boolean fyaContinuesInto(TrafficSignalPhase upcomingPhase, BlockPos fyaSignal) {
    return upcomingPhase.getFyaSignals().contains(fyaSignal)
        || upcomingPhase.getOffSignals().contains(fyaSignal)
        || upcomingPhase.getGreenSignals().contains(fyaSignal);
  }

  /**
   * Checks whether LPI (Lead Pedestrian Interval) conditions are met, and if so, returns an LPI
   * phase that wraps the specified upcoming green phase. If LPI conditions are not met, returns
   * the upcoming green phase directly.
   *
   * @param originatingPhase           The phase we are transitioning from (e.g., the ALL_RED or
   *                                   RED_TRANSITIONING phase). Signals that are green in both this
   *                                   phase and the upcoming phase will stay green during LPI.
   * @param upcomingGreenPhase         The upcoming green phase to potentially wrap with LPI.
   * @param overlapPedestrianSignals   Whether overlap pedestrian signals are enabled.
   * @param leadPedestrianIntervalTime The lead pedestrian interval time in ticks (0 = disabled).
   *
   * @return An LPI phase wrapping the upcoming green phase if conditions are met, otherwise the
   *     upcoming green phase itself.
   *
   * @since 1.0
   */
  /**
   * Puts a red+amber interval in front of a green when the controller has red+amber on and the
   * green turns at least one vehicle head green that was not already green or flashing.
   *
   * @param originatingPhase the phase being left
   * @param nextPhase        the phase the ticker chose, or null for no change
   * @param redAmberTime     red+amber time in ticks; 0 or less is off
   *
   * @return the red+amber phase leading into {@code nextPhase}, or {@code nextPhase} unchanged
   *
   * @since 2026.10
   */
  public static TrafficSignalPhase maybeWrapWithRedAmber(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase nextPhase, long redAmberTime) {
    if (redAmberTime <= 0 || originatingPhase == null || nextPhase == null) {
      return nextPhase;
    }
    // Releasing a red+amber interval, or building any interval that is not itself a green
    if (originatingPhase.getApplicability() == TrafficSignalPhaseApplicability.RED_AMBER
        || !isRedAmberEligible(nextPhase.getApplicability())) {
      return nextPhase;
    }
    TrafficSignalPhase wrapped = getRedAmberPhaseForUpcoming(originatingPhase, nextPhase);
    return wrapped.getRedAmberSignals().isEmpty() ? nextPhase : wrapped;
  }

  /**
   * Puts a green flash in front of a yellow when the controller has the green flash on and the
   * yellow takes at least one vehicle head off green. The flash is the last part of the green,
   * not time added to it: the NORMAL ticker brings its decision to end a green forward by the
   * same time.
   *
   * @param originatingPhase the phase being left
   * @param nextPhase        the phase the ticker chose, or null for no change
   * @param greenFlashTime   green flash time in ticks; 0 or less is off
   *
   * @return the green flash phase leading into {@code nextPhase}, or {@code nextPhase} unchanged
   *
   * @since 2026.10
   */
  public static TrafficSignalPhase maybeWrapWithGreenFlash(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase nextPhase, long greenFlashTime) {
    if (greenFlashTime <= 0 || originatingPhase == null || nextPhase == null
        || originatingPhase.getApplicability() == TrafficSignalPhaseApplicability.GREEN_FLASH
        || nextPhase.getApplicability()
        != TrafficSignalPhaseApplicability.YELLOW_TRANSITIONING) {
      return nextPhase;
    }
    TrafficSignalPhase wrapped = getGreenFlashPhaseForYellow(originatingPhase, nextPhase);
    return wrapped.getFlashingGreenSignals().isEmpty() ? nextPhase : wrapped;
  }

  /**
   * Creates the green flash in front of a yellow: vehicle heads the yellow takes off green flash
   * green; heads the yellow takes off a flashing arrow or off dark keep showing that until the
   * yellow; everything else, walk signals included, already shows what the yellow shows.
   *
   * @param originatingPhase the phase being left (a green, or its pedestrian clearance)
   * @param yellowPhase      the yellow that follows the flash
   *
   * @return the green flash phase, whose upcoming phase is {@code yellowPhase}; its flashing green
   *     list is empty when no head goes from green to yellow
   *
   * @since 2026.10
   */
  public static TrafficSignalPhase getGreenFlashPhaseForYellow(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase yellowPhase) {
    TrafficSignalPhase phase = new TrafficSignalPhase(originatingPhase.getCircuit(), yellowPhase,
        TrafficSignalPhaseApplicability.GREEN_FLASH);
    List<BlockPos> originGreen = originatingPhase.getGreenSignals();
    List<BlockPos> originFya = originatingPhase.getFyaSignals();
    List<BlockPos> originOff = originatingPhase.getOffSignals();
    for (BlockPos yellow : yellowPhase.getYellowSignals()) {
      if (originGreen.contains(yellow)) {
        phase.addFlashingGreenSignal(yellow);
      } else if (originFya.contains(yellow)) {
        phase.addFyaSignal(yellow);
      } else if (originOff.contains(yellow)) {
        phase.addOffSignal(yellow);
      } else {
        phase.addYellowSignal(yellow);
      }
    }
    phase.addGreenSignals(yellowPhase.getGreenSignals());
    phase.addFyaSignals(yellowPhase.getFyaSignals());
    phase.addRedSignals(yellowPhase.getRedSignals());
    phase.addOffSignals(yellowPhase.getOffSignals());
    phase.addRedAmberSignals(yellowPhase.getRedAmberSignals());
    phase.addWalkSignals(yellowPhase.getWalkSignals());
    phase.addFlashDontWalkSignals(yellowPhase.getFlashDontWalkSignals());
    phase.addDontWalkSignals(yellowPhase.getDontWalkSignals());
    return phase;
  }

  /**
   * Whether a phase of this applicability may be led into by red+amber: a green. Clearance
   * intervals, the all-red, the lead pedestrian interval and red+amber itself may not.
   */
  private static boolean isRedAmberEligible(TrafficSignalPhaseApplicability applicability) {
    switch (applicability) {
      case FLASH_DONT_WALK_TRANSITIONING:
      case YELLOW_TRANSITIONING:
      case RED_TRANSITIONING:
      case LEAD_PEDESTRIAN_INTERVAL:
      case ALL_RED:
      case RED_AMBER:
      case GREEN_FLASH:
        return false;
      default:
        return true;
    }
  }

  /**
   * Creates the red+amber interval in front of an upcoming green: the European indication that
   * a red is about to change. Vehicle heads newly turning green show red and amber together;
   * every head whose indication does not change keeps it (green stays green, a flashing arrow
   * keeps flashing, off stays off), and a newly permissive flashing arrow is held red, as the
   * lead pedestrian interval holds it. Walk signals already walking keep walking (a lead
   * pedestrian interval comes before red+amber); a walk starts with the green, not before it.
   *
   * @param originatingPhase   the phase being left
   * @param upcomingGreenPhase the green that follows the red+amber
   *
   * @return the red+amber phase, whose upcoming phase is {@code upcomingGreenPhase}; its red+amber
   *     list is empty when no head newly turns green
   *
   * @since 2026.10
   */
  public static TrafficSignalPhase getRedAmberPhaseForUpcoming(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase upcomingGreenPhase) {
    TrafficSignalPhase phase = new TrafficSignalPhase(
        upcomingGreenPhase.getCircuit(), upcomingGreenPhase,
        TrafficSignalPhaseApplicability.RED_AMBER);
    List<BlockPos> originGreen = originatingPhase.getGreenSignals();
    List<BlockPos> originFya = originatingPhase.getFyaSignals();
    List<BlockPos> originOff = originatingPhase.getOffSignals();
    List<BlockPos> originWalk = originatingPhase.getWalkSignals();

    for (BlockPos walk : upcomingGreenPhase.getWalkSignals()) {
      if (originWalk.contains(walk)) {
        phase.addWalkSignal(walk);
      } else {
        phase.addDontWalkSignal(walk);
      }
    }
    phase.addDontWalkSignals(upcomingGreenPhase.getDontWalkSignals());
    phase.addDontWalkSignals(upcomingGreenPhase.getFlashDontWalkSignals());

    for (BlockPos green : upcomingGreenPhase.getGreenSignals()) {
      if (originGreen.contains(green)) {
        phase.addGreenSignal(green);
      } else if (originFya.contains(green)) {
        phase.addFyaSignal(green);
      } else {
        phase.addRedAmberSignal(green);
      }
    }
    for (BlockPos fya : upcomingGreenPhase.getFyaSignals()) {
      if (originFya.contains(fya)) {
        phase.addFyaSignal(fya);
      } else {
        phase.addRedSignal(fya);
      }
    }
    for (BlockPos off : upcomingGreenPhase.getOffSignals()) {
      if (originOff.contains(off)) {
        phase.addOffSignal(off);
      } else if (originFya.contains(off)) {
        phase.addFyaSignal(off);
      } else {
        phase.addRedSignal(off);
      }
    }
    phase.addRedSignals(upcomingGreenPhase.getRedSignals());
    phase.addRedSignals(upcomingGreenPhase.getYellowSignals());
    return phase;
  }

  public static TrafficSignalPhase maybeWrapWithLpi(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase upcomingGreenPhase,
      boolean overlapPedestrianSignals,
      long leadPedestrianIntervalTime) {
    return maybeWrapWithLpi(originatingPhase, upcomingGreenPhase, overlapPedestrianSignals,
        leadPedestrianIntervalTime, Collections.emptySet());
  }

  /**
   * {@link #maybeWrapWithLpi(TrafficSignalPhase, TrafficSignalPhase, boolean, long)} for circuits
   * with no-turn signs, which share the walk list but give no pedestrian a head start.
   *
   * @param signs the no-turn blankout signs, from {@link #blankoutSigns}
   *
   * @since 2026.12
   */
  public static TrafficSignalPhase maybeWrapWithLpi(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase upcomingGreenPhase,
      boolean overlapPedestrianSignals,
      long leadPedestrianIntervalTime,
      Set<BlockPos> signs) {
    // LPI only applies when overlap pedestrian signals are enabled and LPI time is configured
    if (!overlapPedestrianSignals || leadPedestrianIntervalTime <= 0) {
      return upcomingGreenPhase;
    }

    // LPI only makes sense if the upcoming phase has walk signals
    if (signs.containsAll(upcomingGreenPhase.getWalkSignals())) {
      return upcomingGreenPhase;
    }

    // Create the LPI phase
    return getLpiPhaseForUpcoming(originatingPhase, upcomingGreenPhase);
  }

  /**
   * Creates a lead pedestrian interval (LPI) phase for the specified upcoming green phase. During
   * the LPI phase, vehicle signals that are newly turning green (or newly FYA) are held at red
   * while pedestrian walk signals from the upcoming phase are displayed, giving pedestrians a
   * head start before the vehicle phase begins. Signals whose indication does not change between
   * the originating phase and the upcoming phase are left alone: green stays green, permissive
   * FYA stays FYA, and off stays off. Forcing a continuing FYA to red would end a permissive
   * movement restrictively without any yellow clearance (and it would come straight back to FYA
   * when LPI ends); forcing a continuing OFF to red would light the red arrow of a compound
   * hybrid head while its green add-on stays green.
   *
   * @param originatingPhase   The phase we are transitioning from. Signals green (or FYA, or off)
   *                           in both this phase and the upcoming phase keep that indication
   *                           during LPI.
   * @param upcomingGreenPhase The upcoming green phase that will follow the LPI phase.
   *
   * @return The LPI phase with walk signals active and newly-green vehicle signals held at red.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getLpiPhaseForUpcoming(TrafficSignalPhase originatingPhase,
      TrafficSignalPhase upcomingGreenPhase) {
    TrafficSignalPhase lpiPhase = new TrafficSignalPhase(
        upcomingGreenPhase.getCircuit(), upcomingGreenPhase,
        TrafficSignalPhaseApplicability.LEAD_PEDESTRIAN_INTERVAL);

    // Signals that are green in the originating phase (used to determine which greens to preserve)
    List<BlockPos> originGreenSignals = originatingPhase.getGreenSignals();

    // Pedestrian walk signals get their head start during LPI
    lpiPhase.addWalkSignals(upcomingGreenPhase.getWalkSignals());

    // Don't walk signals remain as don't walk
    lpiPhase.addDontWalkSignals(upcomingGreenPhase.getDontWalkSignals());

    // Flash don't walk signals from the upcoming phase stay as don't walk during LPI
    lpiPhase.addDontWalkSignals(upcomingGreenPhase.getFlashDontWalkSignals());

    // For green signals: keep green if already green in the originating phase; a head that was
    // flashing (FYA) and is going protected keeps flashing (see the OFF rule below); otherwise
    // hold red
    List<BlockPos> originFyaSignals = originatingPhase.getFyaSignals();
    for (BlockPos greenSignal : upcomingGreenPhase.getGreenSignals()) {
      if (originGreenSignals.contains(greenSignal)) {
        lpiPhase.addGreenSignal(greenSignal);
      } else if (originFyaSignals.contains(greenSignal)) {
        lpiPhase.addFyaSignal(greenSignal);
      } else {
        lpiPhase.addRedSignal(greenSignal);
      }
    }

    // For FYA signals: a permissive arrow that is already flashing keeps flashing (there is no
    // new movement to hold back, and FYA -> RED needs yellow clearance); a newly-permissive
    // arrow is held red until LPI ends
    for (BlockPos fyaSignal : upcomingGreenPhase.getFyaSignals()) {
      if (originFyaSignals.contains(fyaSignal)) {
        lpiPhase.addFyaSignal(fyaSignal);
      } else {
        lpiPhase.addRedSignal(fyaSignal);
      }
    }

    // For OFF signals: a head that is off in both phases stays off (e.g. the 3-section block of
    // a compound hybrid whose add-on keeps its green); a head that was flashing (FYA) and is
    // going protected keeps flashing while its add-on is held red (FYA -> RED would need a yellow
    // this interval does not have; FYA + WALK is a legitimate permissive display); a head that
    // is newly off from anything else is held red
    List<BlockPos> originOffSignals = originatingPhase.getOffSignals();
    for (BlockPos offSignal : upcomingGreenPhase.getOffSignals()) {
      if (originOffSignals.contains(offSignal)) {
        lpiPhase.addOffSignal(offSignal);
      } else if (originFyaSignals.contains(offSignal)) {
        lpiPhase.addFyaSignal(offSignal);
      } else {
        lpiPhase.addRedSignal(offSignal);
      }
    }

    // All other vehicle signals remain red during LPI
    lpiPhase.addRedSignals(upcomingGreenPhase.getRedSignals());
    lpiPhase.addRedSignals(upcomingGreenPhase.getYellowSignals());

    return lpiPhase;
  }

  /**
   * Checks whether two phases have conflicting vehicle signal assignments. Returns {@code true} if
   * any BlockPos appears in a different vehicle signal list (green, FYA, yellow, red, off) between
   * the two phases — meaning a direct transition from one to the other would change a vehicle
   * signal without clearance.
   *
   * @param a The first phase.
   * @param b The second phase.
   *
   * @return {@code true} if any vehicle signal would change state between the two phases.
   *
   * @since 1.0
   */
  public static boolean hasVehicleSignalConflict(TrafficSignalPhase a, TrafficSignalPhase b) {
    // A signal leaving GREEN needs yellow clearance before any other state
    for (BlockPos pos : a.getGreenSignals()) {
      if (!b.getGreenSignals().contains(pos)) return true;
    }
    // A signal leaving YELLOW must drop to RED before going anywhere else — going to
    // GREEN, FYA, or OFF without an all-red interval skips the standard
    // yellow → red → next-state clearance sequence.
    for (BlockPos pos : a.getYellowSignals()) {
      if (!b.getYellowSignals().contains(pos) && !b.getRedSignals().contains(pos)) {
        return true;
      }
    }
    // A signal leaving FYA to RED needs clearance (permissive ending restrictively).
    // FYA→OFF is safe (compound hybrid going to protected green via add-on block).
    // FYA→GREEN doesn't occur in practice (GREEN on 3-section block IS FYA).
    for (BlockPos pos : a.getFyaSignals()) {
      if (b.getRedSignals().contains(pos)) return true;
    }
    // RED→anything and OFF→anything are safe (signal was already restrictive/dark)
    return false;
  }

  /**
   * Determines whether the right turn signals for the specified active circuit should display a
   * solid green arrow (suppressing a concurrent pedestrian walk / redding a same-direction bike)
   * or a permissive indication (flashing yellow arrow, or red on a non-FYA head). Two independent
   * concerns can warrant a solid green right; {@code true} is returned if <i>either</i> applies on
   * any direction.
   *
   * <p><b>Overlap-ped arbitration</b> (only when {@code overlapPedestrianSignals} is {@code true}):
   * the right turn vehicle count on a direction is compared against the total pedestrian accessory
   * request count across all other circuits. If the right count exceeds the combined ped request
   * count a solid green right is warranted (concurrent peds it could turn across are suppressed);
   * otherwise the right runs permissive.</p>
   *
   * <p><b>Right-vs-bike arbitration</b> (any mode): where a same-direction protected (transit/bike)
   * signal shares the approach, the right turn crosses the bike movement, so the two cannot both
   * run green. The right runs solid green (redding the bike) when its waiting count is at least the
   * bike's; otherwise the bike keeps green and the right stays permissive. This is what lets a
   * regular red/yellow/green right turn signal (no FYA flash to fall back on) ever earn a green
   * when it shares an approach with a bike signal — see {@link #addBikeArbitrationRightFacings}.</p>
   *
   * <p><b>Asymmetry with {@link #computeGreenLeftTurn}:</b> the left-turn variant refuses
   * protected green on a multi-direction circuit (via {@code !areSignalsFacingSameDirection})
   * because opposing protected lefts intersect each other. Right turns on a multi-direction
   * circuit do <i>not</i> intersect (NB→E and SB→W use disjoint paths), so the same-direction
   * guard is intentionally omitted here. Pedestrian conflicts are still arbitrated by the
   * vehicle-count vs. ped-request comparison, and the protected-vs-right conflict against
   * transit/bike signals is handled by the caller.</p>
   *
   * <p><b>Demand semantic vs. {@link #getEffectiveRightDemand}:</b> this method uses the raw
   * {@code getRightTotal()} count without FYA-clearance adjustment. {@code getEffectiveRightDemand}
   * by contrast subtracts the single-vehicle "clears permissively on FYA" assumption per
   * direction. The split is intentional: phase priority (which decides whether to <i>switch</i>
   * to a turn-specific phase) should not be triggered by a single car that can clear on the
   * concurrent FYA, while the through-phase indication arbitration done here should serve a
   * waiting car a protected arrow whenever it can without giving up nothing — the car is
   * already at the line, so a brief protected green is cheaper than waiting for it to clear
   * permissively.</p>
   *
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param activeCircuitNumber      The 1-based circuit number currently being served.
   * @param overlapPedestrianSignals Whether concurrent pedestrian signals are enabled.
   * @param world                    The world in which the controller is located.
   *
   * @return {@code true} if the active circuit's right turn signals should show a green arrow and
   *     concurrent pedestrian signals should be suppressed; {@code false} if a flashing yellow
   *     arrow should be used and concurrent pedestrian walk is permitted.
   *
   * @since 1.0
   */
  public static boolean computeGreenRightTurn(TrafficSignalControllerCircuits circuits,
      int activeCircuitNumber,
      boolean overlapPedestrianSignals,
      World world) {
    return !computeGreenRightTurnFacings(circuits, activeCircuitNumber,
        overlapPedestrianSignals, world).isEmpty();
  }

  /**
   * Per-direction variant of {@link #computeGreenRightTurn}: returns the set of facings on
   * which the active circuit's right turn signals should display a solid green arrow. Other
   * facings (or facings with no demand) show FYA permissive.
   *
   * <p>Each direction is arbitrated independently against the total pedestrian request count
   * on other circuits. A direction qualifies when its right-zone count is non-zero AND
   * exceeds the cross-circuit ped request total. This prevents a single car in one direction
   * from carrying empty-lane directions to solid green and unnecessarily suppressing
   * concurrent peds at unrelated crosswalks.</p>
   *
   * <p>Cross-direction ped counts aren't currently tracked, so the per-direction comparison
   * uses the total ped count (a more conservative threshold than aggregating right counts
   * across directions). For single-direction circuits this is identical to the old aggregated
   * comparison.</p>
   *
   * <p>Independently of overlap mode, a direction also qualifies through the right-vs-bike
   * arbitration: where a same-direction protected (transit/bike) signal shares the approach and
   * the right-turn count is at least the bike count, the right runs solid green (redding the
   * bike). See {@link #addBikeArbitrationRightFacings}. So this set can be non-empty even when
   * overlap is disabled — but only on directions that actually have a same-direction bike signal.</p>
   *
   * @param circuits                 The configured/connected circuits of the controller.
   * @param activeCircuitNumber      The 1-based circuit number currently being served.
   * @param overlapPedestrianSignals Whether concurrent pedestrian signals are enabled.
   * @param world                    The world in which the controller is located.
   *
   * @return The set of facings where solid green right is warranted; empty when no direction
   *     qualifies (overlap arbitration off/unmet and no right-beats-bike direction) or when the
   *     circuit number is out of range.
   *
   * @since 1.0
   */
  public static EnumSet<EnumFacing> computeGreenRightTurnFacings(
      TrafficSignalControllerCircuits circuits,
      int activeCircuitNumber,
      boolean overlapPedestrianSignals,
      World world) {
    EnumSet<EnumFacing> result = EnumSet.noneOf(EnumFacing.class);
    if (activeCircuitNumber < 1 || activeCircuitNumber > circuits.getCircuitCount()
        || world == null) {
      // Without a world we can't read sensor counts or resolve signal facings, so no direction
      // can be promoted to solid green. (Production always passes a non-null world.)
      return result;
    }
    TrafficSignalControllerCircuit circuit = circuits.getCircuit(activeCircuitNumber - 1);
    TrafficSignalSensorSummary summary = circuit.getSensorsWaitingSummary(world);
    // Overlap-ped arbitration (only when concurrent peds are enabled): a solid green right
    // suppresses the concurrent walk at other circuits' crosswalks it could turn across, so
    // it is warranted only where the right-turn count beats the cross-circuit ped demand.
    if (overlapPedestrianSignals) {
      int otherPedCount = sumOtherCircuitPedRequests(circuits, activeCircuitNumber, world);
      addFacingIfQualifies(result, EnumFacing.EAST, summary.getRightEast(), otherPedCount);
      addFacingIfQualifies(result, EnumFacing.WEST, summary.getRightWest(), otherPedCount);
      addFacingIfQualifies(result, EnumFacing.NORTH, summary.getRightNorth(), otherPedCount);
      addFacingIfQualifies(result, EnumFacing.SOUTH, summary.getRightSouth(), otherPedCount);
    }
    // Right-vs-bike arbitration (any mode): where a same-direction protected (transit/bike)
    // signal shares the approach, the right turn crosses the bike movement and the two cannot
    // both run green. Promote the right to solid green (which then reds the bikes circuit-wide
    // when the served phase is built) when the right-turn waiting count is at least the bike
    // waiting count; otherwise leave the right permissive so the bike keeps green. Without this a
    // right turn sharing an approach with a bike signal could never earn a green outside
    // overlap-ped mode — and a regular (non-FYA) red/yellow/green right head, having no permissive
    // flash to fall back on, would simply sit dark/red forever.
    addBikeArbitrationRightFacings(result, circuit, summary, world);
    return result;
  }

  /**
   * Adds, to {@code result}, each facing where the active circuit's right turn should run solid
   * green because it shares the approach with a same-direction protected (transit/bike) signal
   * and the right-turn demand at least matches the bike demand there. Facings without a
   * same-direction protected signal are left to the overlap-ped arbitration (they have no bike
   * to conflict with). This implements the per-approach demand arbitration: ties go to the
   * right turn (right count {@code >=} bike count) so a waiting right-turn queue is served
   * rather than starved.
   *
   * @since 1.0
   */
  private static void addBikeArbitrationRightFacings(EnumSet<EnumFacing> result,
      TrafficSignalControllerCircuit circuit, TrafficSignalSensorSummary summary, World world) {
    EnumSet<EnumFacing> bikeFacings =
        collectFacingsFromSignals(world, circuit.getProtectedSignals());
    addRightIfBeatsBike(result, bikeFacings, EnumFacing.EAST,
        summary.getRightEast(), summary.getProtectedEast());
    addRightIfBeatsBike(result, bikeFacings, EnumFacing.WEST,
        summary.getRightWest(), summary.getProtectedWest());
    addRightIfBeatsBike(result, bikeFacings, EnumFacing.NORTH,
        summary.getRightNorth(), summary.getProtectedNorth());
    addRightIfBeatsBike(result, bikeFacings, EnumFacing.SOUTH,
        summary.getRightSouth(), summary.getProtectedSouth());
  }

  private static void addRightIfBeatsBike(EnumSet<EnumFacing> result,
      EnumSet<EnumFacing> bikeFacings, EnumFacing facing, int rightCount, int bikeCount) {
    if (shouldServeRightOverBike(bikeFacings.contains(facing), rightCount, bikeCount)) {
      result.add(facing);
    }
  }

  /**
   * Pure per-approach right-vs-bike arbitration predicate. Returns {@code true} when the right
   * turn should run solid green (redding the same-direction bike): there must be a same-direction
   * bike signal to conflict with, a non-zero right-turn queue, and a right-turn count at least the
   * bike count. Ties go to the right turn ({@code rightCount >= bikeCount}) so a waiting right-turn
   * queue is served rather than starved behind a quieter bike movement.
   *
   * @param sameDirectionBikePresent Whether a protected (transit/bike) signal faces this approach.
   * @param rightCount               Right-turn waiting count on this approach.
   * @param bikeCount                Bike (protected) waiting count on this approach.
   *
   * @return {@code true} if the right should run solid green (and the bike go red) here.
   *
   * @since 1.0
   */
  static boolean shouldServeRightOverBike(boolean sameDirectionBikePresent, int rightCount,
      int bikeCount) {
    return sameDirectionBikePresent && rightCount > 0 && rightCount >= bikeCount;
  }

  /**
   * Determines whether the active circuit's left turn signals should display a green arrow
   * (protected left, suppressing concurrent pedestrian walk) or a flashing yellow arrow (permissive
   * left, allowing concurrent pedestrian walk). This method mirrors {@link #computeGreenRightTurn}
   * but uses the left turn scan zone count, and additionally refuses protected green on a
   * multi-direction circuit because opposing protected lefts intersect each other.
   *
   * <p><b>Demand semantic vs. {@link #getEffectiveLeftDemand}:</b> uses the raw
   * {@code getLeftTotal()} count, not the FYA-adjusted directional count. See
   * {@link #computeGreenRightTurn} for the rationale — the through-phase indication should
   * serve a waiting car a protected arrow whenever it can, while phase priority should not
   * promote a single car that can clear permissively to its own ALL_LEFTS phase.</p>
   *
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param activeCircuitNumber      The 1-based circuit number currently being served.
   * @param overlapPedestrianSignals Whether concurrent pedestrian signals are enabled.
   * @param world                    The world in which the controller is located.
   *
   * @return {@code true} if the active circuit's left turn signals should show a green arrow and
   *     concurrent pedestrian signals should be suppressed; {@code false} if a flashing yellow
   *     arrow should be used and concurrent pedestrian walk is permitted.
   *
   * @since 1.0
   */
  public static boolean computeGreenLeftTurn(TrafficSignalControllerCircuits circuits,
      int activeCircuitNumber,
      boolean overlapPedestrianSignals,
      World world) {
    return !computeGreenLeftTurnFacings(circuits, activeCircuitNumber,
        overlapPedestrianSignals, world).isEmpty();
  }

  /**
   * Per-direction variant of {@link #computeGreenLeftTurn}: returns the set of facings on
   * which the active circuit's left turn signals should display a solid green arrow.
   *
   * <p>Multi-direction circuits return an empty set unconditionally — opposing protected
   * lefts intersect, so left demand on a multi-direction circuit must always be served via
   * FYA permissive. For single-direction circuits each facing is arbitrated independently
   * against cross-circuit ped requests, the same way as right turns.</p>
   *
   * @param circuits                 The configured/connected circuits of the controller.
   * @param activeCircuitNumber      The 1-based circuit number currently being served.
   * @param overlapPedestrianSignals Whether concurrent pedestrian signals are enabled.
   * @param world                    The world in which the controller is located.
   *
   * @return The set of facings where solid green left is warranted; empty when no direction
   *     qualifies, the circuit is multi-direction, overlap is disabled, or the circuit
   *     number is out of range.
   *
   * @since 1.0
   */
  public static EnumSet<EnumFacing> computeGreenLeftTurnFacings(
      TrafficSignalControllerCircuits circuits,
      int activeCircuitNumber,
      boolean overlapPedestrianSignals,
      World world) {
    EnumSet<EnumFacing> result = EnumSet.noneOf(EnumFacing.class);
    if (!overlapPedestrianSignals || activeCircuitNumber < 1
        || activeCircuitNumber > circuits.getCircuitCount()) {
      return result;
    }
    TrafficSignalControllerCircuit circuit = circuits.getCircuit(activeCircuitNumber - 1);
    // Multi-direction guard: opposing protected lefts intersect, so always FYA.
    if (world != null && !circuit.areSignalsFacingSameDirection(world)) {
      return result;
    }
    TrafficSignalSensorSummary summary = circuit.getSensorsWaitingSummary(world);
    int otherPedCount = sumOtherCircuitPedRequests(circuits, activeCircuitNumber, world);
    addFacingIfQualifies(result, EnumFacing.EAST, summary.getLeftEast(), otherPedCount);
    addFacingIfQualifies(result, EnumFacing.WEST, summary.getLeftWest(), otherPedCount);
    addFacingIfQualifies(result, EnumFacing.NORTH, summary.getLeftNorth(), otherPedCount);
    addFacingIfQualifies(result, EnumFacing.SOUTH, summary.getLeftSouth(), otherPedCount);
    return result;
  }

  private static int sumOtherCircuitPedRequests(TrafficSignalControllerCircuits circuits,
      int activeCircuitNumber, World world) {
    int count = 0;
    for (int i = 1; i <= circuits.getCircuitCount(); i++) {
      if (i != activeCircuitNumber) {
        count += circuits.getCircuit(i - 1).getPedestrianAccessoriesRequestCount(world);
      }
    }
    return count;
  }

  private static void addFacingIfQualifies(EnumSet<EnumFacing> result, EnumFacing facing,
      int directionalCount, int otherPedCount) {
    if (directionalCount > 0 && directionalCount > otherPedCount) {
      result.add(facing);
    }
  }

  /**
   * Gets the default phase for the specified circuit number when the traffic signal controller is
   * operating in {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param overlaps                 The {@link TrafficSignalControllerOverlaps} to apply to the
   *                                 specified {@link TrafficSignalPhase}.
   * @param circuitNumber            The circuit number to get the default phase for. This is a
   *                                 1-based index.
   * @param overlapPedestrianSignals The overlap pedestrian signals setting of the traffic signal
   *                                 controller. This boolean value is used to determine if the
   *                                 pedestrian signals of all other circuits should be overlapped
   *                                 when servicing a circuit.
   *
   * @return The default phase for the specified circuit number when the traffic signal controller
   *     is operating in {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getDefaultPhaseForCircuitNumber(
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      int circuitNumber,
      boolean overlapPedestrianSignals,World world) {
    // Only create a default phase if there are circuits
    TrafficSignalPhase defaultPhase = new TrafficSignalPhase(
        TrafficSignalPhase.CIRCUIT_NOT_APPLICABLE, null,
        TrafficSignalPhaseApplicability.ALL_RED);
    if (circuits.getCircuitCount() > 0) {
      // Check if circuit has protected signals
      boolean hasProtectedSignals =
          !circuits.getCircuit(circuitNumber - 1).getProtectedSignals().isEmpty();

      // Determine which directions warrant a protected green arrow (vs. FYA permissive). Each
      // direction is arbitrated independently against cross-circuit ped requests.
      EnumSet<EnumFacing> greenRightTurnFacings = computeGreenRightTurnFacings(
          circuits, circuitNumber, overlapPedestrianSignals, world);
      EnumSet<EnumFacing> greenLeftTurnFacings = computeGreenLeftTurnFacings(
          circuits, circuitNumber, overlapPedestrianSignals, world);
      // Booleans for circuit-wide decisions (e.g., should peds on OTHER circuits be
      // suppressed because this circuit has any solid green turn).
      boolean greenRightTurn = !greenRightTurnFacings.isEmpty();
      boolean greenLeftTurn = !greenLeftTurnFacings.isEmpty();

      // Get appropriate phase applicability
      TrafficSignalPhaseApplicability phaseApplicability =
          TrafficSignalPhaseApplicability.ALL_THROUGHS_RIGHTS;
      if (hasProtectedSignals) {
        phaseApplicability = TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTEDS;
      }

      // Create the default phase
      defaultPhase = new TrafficSignalPhase(circuitNumber, null, phaseApplicability);
      for (int i = 1; i <= circuits.getCircuitCount(); i++) {
        TrafficSignalControllerCircuit circuit = circuits.getCircuit(i - 1);
        if (i == circuitNumber) {
          // Check if all facing same direction
          boolean allFacingSameDir = circuit.areSignalsFacingSameDirection(world);

          // Resolve the set of facings where the active circuit's left turn shows solid green.
          // Use the demand-derived facings when overlap arbitration is in play; otherwise the
          // legacy "all-or-nothing" fallback (single-direction circuit without protecteds and
          // without overlap → all left facings present get protected green).
          boolean hasLeftSignals = !circuit.getLeftSignals().isEmpty();
          EnumSet<EnumFacing> activeLeftFacings;
          if (hasLeftSignals && greenLeftTurn) {
            activeLeftFacings = greenLeftTurnFacings;
          } else if (hasLeftSignals && allFacingSameDir
              && !hasProtectedSignals && !overlapPedestrianSignals) {
            activeLeftFacings = collectFacingsFromSignals(world, circuit.getLeftSignals());
            activeLeftFacings.addAll(
                collectFacingsFromSignals(world, circuit.getFlashingLeftSignals()));
          } else {
            activeLeftFacings = EnumSet.noneOf(EnumFacing.class);
          }
          applyLeftTurnStatesByFacing(world, circuit, defaultPhase, activeLeftFacings);

          defaultPhase.addGreenSignals(circuit.getThroughSignals());

          // Resolve the set of facings where the active circuit's right turn shows solid
          // green. Demand-derived in overlap or has-protected modes; "all directions present"
          // in the no-overlap, no-protected case (right always solid green).
          EnumSet<EnumFacing> activeRightFacings;
          if (hasProtectedSignals || overlapPedestrianSignals) {
            activeRightFacings = greenRightTurnFacings;
          } else {
            activeRightFacings = collectFacingsFromSignals(world, circuit.getRightSignals());
            activeRightFacings.addAll(
                collectFacingsFromSignals(world, circuit.getFlashingRightSignals()));
          }
          applyRightTurnAndProtectedStatesByFacing(world, circuit, defaultPhase,
              activeRightFacings, activeLeftFacings);

          defaultPhase.addOffSignals(circuit.getPedestrianBeaconSignals());
          defaultPhase.addOffSignals(circuit.getBeaconSignals());
          defaultPhase.addDontWalkSignals(circuit.getPedestrianSignals());
          defaultPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
          addBlankoutSignalsToPhase(world, circuit, defaultPhase);
        } else {
          addCircuitToPhaseAllRed(circuit, defaultPhase,
              overlapPedestrianSignals && !greenRightTurn && !greenLeftTurn);
        }
      }
    }

    // Add overlaps if necessary
    defaultPhase =
        TrafficSignalControllerTickerUtilities.getPhaseWithOverlapsApplied(defaultPhase, overlaps);

    return defaultPhase;
  }

  /**
   * Utility method to add all signals from the specified {@link TrafficSignalControllerCircuit} to
   * their respective red states in the specified {@link TrafficSignalPhase}.
   *
   * @param circuit               The circuit to add to the specified phase.
   * @param destinationPhase      The phase to add the specified circuit to.
   * @param pedestrianSignalsWalk The boolean indicating if the circuit's pedestrian signals should
   *                              be set to walk or don't walk.
   *
   * @since 1.0
   */
  public static void addCircuitToPhaseAllRed(TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase destinationPhase,
      boolean pedestrianSignalsWalk) {
    destinationPhase.addRedSignals(circuit.getFlashingLeftSignals());
    destinationPhase.addRedSignals(circuit.getFlashingRightSignals());
    destinationPhase.addRedSignals(circuit.getLeftSignals());
    destinationPhase.addRedSignals(circuit.getRightSignals());
    destinationPhase.addRedSignals(circuit.getThroughSignals());
    destinationPhase.addRedSignals(circuit.getProtectedSignals());
    destinationPhase.addYellowSignals(circuit.getBeaconSignals());
    destinationPhase.addRedSignals(circuit.getPedestrianBeaconSignals());
    if (pedestrianSignalsWalk) {
      destinationPhase.addWalkSignals(circuit.getPedestrianSignals());
      destinationPhase.addWalkSignals(circuit.getPedestrianAccessorySignals());
    } else {
      destinationPhase.addDontWalkSignals(circuit.getPedestrianSignals());
      destinationPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
    }
    // All vehicle signals on this circuit are red, so the main indication already tells
    // drivers no turns are permitted. A "NO LEFT/RIGHT TURN" sign would just clutter, so
    // the convention is to keep blankouts dark during all-red rather than route them
    // through addBlankoutSignalsToPhase. Phases where some signals are green/FYA on this
    // circuit (the active ALL_LEFTS / ALL_THROUGHS_* / directional branches) do call the
    // helper instead, so the sign lights only when contradicting indication exists.
    destinationPhase.addDontWalkSignals(circuit.getNoTurnBlankoutSignals());
    destinationPhase.addOffSignals(circuit.getQueueJumpSignals());
  }

  /**
   * Builds the active-circuit signal assignments for an
   * {@link TrafficSignalPhaseApplicability#ALL_THROUGHS_PROTECTEDS} phase. Each direction's
   * left and right turn arrows are arbitrated independently — only directions present in
   * {@code greenLeftTurnFacings} / {@code greenRightTurnFacings} get protected (solid green)
   * arrows; other directions show FYA permissive.
   *
   * <p>For directions where a turn is solid green, same-facing transit/bike protected signals
   * go red (conflict): a solid green right crosses a right-side bike lane and a solid green
   * left crosses a left-side bike lane, so the protected indication is redded at any facing
   * present in {@code greenLeftTurnFacings} <i>or</i> {@code greenRightTurnFacings}. Directions
   * where both same-direction turns are FYA permissive let the protected stay green.</p>
   *
   * @param world                  The world (used for facing lookups and by
   *                               {@link #addBlankoutSignalsToPhase}; may be {@code null}
   *                               in tests when both facing sets are empty and no blankouts
   *                               are configured).
   * @param circuit                The active circuit being served.
   * @param upcomingPhase          The phase being built; this method appends to it.
   * @param greenLeftTurnFacings   Facings on which the active circuit's left turn should show
   *                               solid green (protected). Other facings on the same circuit
   *                               show FYA permissive.
   * @param greenRightTurnFacings  Facings on which the active circuit's right turn should show
   *                               solid green. Other facings show FYA permissive.
   *
   * @since 1.0
   */
  static void buildAllThroughsProtectedsActivePhase(World world,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase upcomingPhase,
      EnumSet<EnumFacing> greenLeftTurnFacings,
      EnumSet<EnumFacing> greenRightTurnFacings) {
    Function<BlockPos, EnumFacing> resolver =
        world == null ? null : pos -> signalFacingOrNull(world, pos);
    buildAllThroughsProtectedsActivePhase(resolver, circuit, upcomingPhase,
        greenLeftTurnFacings, greenRightTurnFacings);
    addBlankoutSignalsToPhase(world, circuit, upcomingPhase);
  }

  /**
   * Function-based overload of
   * {@link #buildAllThroughsProtectedsActivePhase(World, TrafficSignalControllerCircuit, TrafficSignalPhase, EnumSet, EnumSet)}
   * that does the facing partitioning without a Minecraft world (for unit tests with a
   * Map-backed facing resolver). Skips the blankout pass, which needs TileEntity lookups — the
   * {@code World} overload calls {@link #addBlankoutSignalsToPhase} after this.
   *
   * @since 1.0
   */
  static void buildAllThroughsProtectedsActivePhase(
      Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase upcomingPhase,
      EnumSet<EnumFacing> greenLeftTurnFacings,
      EnumSet<EnumFacing> greenRightTurnFacings) {
    // ALL bikes on the circuit go red when ANY protected (solid green) turn — left or right, on
    // any approach — runs this phase. A protected turn sweeps across the intersection and
    // conflicts with bike movements on the other approaches too, so the conflict is circuit-wide,
    // not per-facing. FYA-permissive turns don't conflict, so when no turn is solid green every
    // bike keeps green.
    boolean anyProtectedTurnGreen =
        !greenLeftTurnFacings.isEmpty() || !greenRightTurnFacings.isEmpty();
    // Cross-direction right-turn promotion: once any protected turn runs, every bike is red and
    // concurrent peds are already suppressed (peds only walk when no turn is protected), so a
    // right turn has no bike/ped left to yield to — promote ALL rights to solid green rather than
    // holding them FYA. This is what lets a right turn run while its bike is red for, e.g., an
    // opposing protected left, and what makes a regular (non-FYA) right head show green there.
    Tuple<List<BlockPos>, List<BlockPos>> flashingRightPartition = anyProtectedTurnGreen
        ? singleBucketPartition(circuit.getFlashingRightSignals(), true)
        : partitionSignalsByFacingSet(facingResolver, circuit.getFlashingRightSignals(),
            greenRightTurnFacings);
    Tuple<List<BlockPos>, List<BlockPos>> rightPartition = anyProtectedTurnGreen
        ? singleBucketPartition(circuit.getRightSignals(), true)
        : partitionSignalsByFacingSet(facingResolver, circuit.getRightSignals(),
            greenRightTurnFacings);
    applyAllThroughsProtectedsSignalStates(circuit, upcomingPhase,
        partitionSignalsByFacingSet(facingResolver, circuit.getFlashingLeftSignals(),
            greenLeftTurnFacings),
        partitionSignalsByFacingSet(facingResolver, circuit.getLeftSignals(),
            greenLeftTurnFacings),
        flashingRightPartition,
        rightPartition,
        singleBucketPartition(circuit.getProtectedSignals(), anyProtectedTurnGreen));
  }

  /**
   * Places every signal in {@code signals} into a single bucket of the returned tuple: the
   * "first" (typically the green/active bucket) when {@code inFirst} is true, otherwise the
   * "second". The lists are fresh, mutable copies so downstream phase methods may append to them.
   * Used for the all-or-nothing assignments in the circuit-wide bike-vs-protected-turn rule and
   * the cross-direction right-turn promotion.
   *
   * @since 1.0
   */
  private static Tuple<List<BlockPos>, List<BlockPos>> singleBucketPartition(
      List<BlockPos> signals, boolean inFirst) {
    List<BlockPos> copy = new ArrayList<>(signals);
    return inFirst
        ? new Tuple<>(copy, new ArrayList<>())
        : new Tuple<>(new ArrayList<>(), copy);
  }

  /**
   * Per-direction left turn state assignment: at facings present in {@code protectedFacings}
   * the left arrow shows solid green (FYA companion off); at other facings the FYA flashes
   * yellow and the protected arrow stays red.
   *
   * @since 1.0
   */
  private static void applyLeftTurnStatesByFacing(World world,
      TrafficSignalControllerCircuit circuit, TrafficSignalPhase phase,
      EnumSet<EnumFacing> protectedFacings) {
    Tuple<List<BlockPos>, List<BlockPos>> flashing = partitionSignalsByFacingSet(world,
        circuit.getFlashingLeftSignals(), protectedFacings);
    Tuple<List<BlockPos>, List<BlockPos>> left = partitionSignalsByFacingSet(world,
        circuit.getLeftSignals(), protectedFacings);
    phase.addOffSignals(flashing.getFirst());
    phase.addFyaSignals(flashing.getSecond());
    phase.addGreenSignals(left.getFirst());
    phase.addRedSignals(left.getSecond());
  }

  /**
   * Per-direction right turn + transit/bike protected state assignment. At facings present in
   * {@code solidGreenRightFacings}: right arrow solid green, FYA companion off. At other
   * facings: right arrow red, FYA permissive flashes yellow.
   *
   * <p><b>Protected (transit/bike) conflict:</b> a protected (solid green) turn — left or right,
   * on <i>any</i> approach of the circuit — sweeps across the intersection and conflicts with
   * every bike movement on the circuit, so the conflict is circuit-wide. When any solid green
   * turn is present ({@code solidGreenLeftFacings} or {@code solidGreenRightFacings} non-empty),
   * <i>all</i> protected/bike signals on the circuit go red; otherwise (all turns FYA permissive
   * or absent) every bike keeps green. FYA-permissive turns do not conflict with a green bike.</p>
   *
   * @since 1.0
   */
  private static void applyRightTurnAndProtectedStatesByFacing(World world,
      TrafficSignalControllerCircuit circuit, TrafficSignalPhase phase,
      EnumSet<EnumFacing> solidGreenRightFacings,
      EnumSet<EnumFacing> solidGreenLeftFacings) {
    boolean anyProtectedTurnGreen =
        !solidGreenRightFacings.isEmpty() || !solidGreenLeftFacings.isEmpty();
    if (anyProtectedTurnGreen) {
      // Any solid green turn reds every bike circuit-wide, and concurrent peds are already
      // suppressed whenever a turn is protected — so a right turn has nothing left to yield to
      // and every right runs solid green (cross-direction right-turn promotion; also what makes a
      // regular non-FYA right head show green while its bike is red for an opposing protected
      // left).
      phase.addOffSignals(circuit.getFlashingRightSignals());
      phase.addGreenSignals(circuit.getRightSignals());
      phase.addRedSignals(circuit.getProtectedSignals());
    } else {
      // No protected turn: every right runs FYA permissive (yielding to the green bikes/peds) and
      // every bike keeps green. (solidGreenRightFacings is necessarily empty in this branch.)
      phase.addFyaSignals(circuit.getFlashingRightSignals());
      phase.addRedSignals(circuit.getRightSignals());
      phase.addGreenSignals(circuit.getProtectedSignals());
    }
  }


  /**
   * Collects the set of {@link EnumFacing} directions present on the given signal positions.
   * Used to build "all directions present" facings sets for non-overlap branches that
   * unconditionally promote turns at every direction the circuit serves.
   *
   * @since 1.0
   */
  private static EnumSet<EnumFacing> collectFacingsFromSignals(World world,
      List<BlockPos> signals) {
    EnumSet<EnumFacing> facings = EnumSet.noneOf(EnumFacing.class);
    if (world == null || signals == null) {
      return facings;
    }
    for (BlockPos pos : signals) {
      EnumFacing f = signalFacingOrNull(world, pos);
      if (f != null) {
        facings.add(f);
      }
    }
    return facings;
  }

  /**
   * Pure variant of {@link #buildAllThroughsProtectedsActivePhase} that takes pre-partitioned
   * signal tuples instead of doing world-based facing lookups. The {@code first} list of each
   * tuple holds signals at "protected-green" facings; the {@code second} list holds the rest
   * (which will show FYA permissive for left/right and stay green for protected).
   *
   * <p>Extracted so the world-free phase logic can be unit-tested without a Minecraft world.</p>
   *
   * @since 1.0
   */
  static void applyAllThroughsProtectedsSignalStates(TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase upcomingPhase,
      Tuple<List<BlockPos>, List<BlockPos>> flashingLeftPartition,
      Tuple<List<BlockPos>, List<BlockPos>> leftPartition,
      Tuple<List<BlockPos>, List<BlockPos>> flashingRightPartition,
      Tuple<List<BlockPos>, List<BlockPos>> rightPartition,
      Tuple<List<BlockPos>, List<BlockPos>> protectedPartition) {
    // Left: matching facings → protected green; others → FYA permissive
    upcomingPhase.addOffSignals(flashingLeftPartition.getFirst());
    upcomingPhase.addFyaSignals(flashingLeftPartition.getSecond());
    upcomingPhase.addGreenSignals(leftPartition.getFirst());
    upcomingPhase.addRedSignals(leftPartition.getSecond());
    // Right: matching facings → solid green (suppress peds at those crosswalks);
    // others → FYA permissive (peds may walk at those crosswalks)
    upcomingPhase.addOffSignals(flashingRightPartition.getFirst());
    upcomingPhase.addFyaSignals(flashingRightPartition.getSecond());
    upcomingPhase.addGreenSignals(rightPartition.getFirst());
    upcomingPhase.addRedSignals(rightPartition.getSecond());
    // Protected (transit/bike): the "first" bucket goes red, the "second" green. The caller
    // applies the circuit-wide rule — when any protected (solid green) turn runs this phase it
    // puts EVERY bike in the red bucket (a protected turn conflicts with all bike movements on
    // the circuit); otherwise every bike goes in the green bucket. This method just applies it.
    upcomingPhase.addRedSignals(protectedPartition.getFirst());
    upcomingPhase.addGreenSignals(protectedPartition.getSecond());
    // Through, peds, beacons — circuit-wide
    upcomingPhase.addGreenSignals(circuit.getThroughSignals());
    upcomingPhase.addOffSignals(circuit.getPedestrianBeaconSignals());
    upcomingPhase.addOffSignals(circuit.getBeaconSignals());
    upcomingPhase.addDontWalkSignals(circuit.getPedestrianSignals());
    upcomingPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
  }

  /**
   * Gets the specified {@link TrafficSignalPhase} with all applicable overlaps applied.
   *
   * @param phase    The {@link TrafficSignalPhase} to apply overlaps to.
   * @param overlaps The {@link TrafficSignalControllerOverlaps} to apply to the specified
   *                 {@link TrafficSignalPhase}.
   *
   * @return The specified {@link TrafficSignalPhase} with all applicable overlaps applied.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getPhaseWithOverlapsApplied(TrafficSignalPhase phase,
      TrafficSignalControllerOverlaps overlaps) {
    // Check if overlaps are configured
    if (overlaps == null || overlaps.getOverlapCount() == 0) {
      return phase;
    }

    // Loop through each green signal in the phase
    List<BlockPos> greenSignals = Lists.newArrayList(phase.getGreenSignals());
    for (BlockPos greenSignal : greenSignals) {

      // Get the overlap signals for the green signal
      List<BlockPos> overlapSignals = overlaps.getOverlapsForSource(greenSignal);

      // Check if overlap signals were found
      if (overlapSignals != null) {

        // Loop through each overlap signal
        overlapSignals.forEach(phase::moveOverlapSignalToGreen);
      }
    }

    // Return the updated phase
    return phase;
  }

  /**
   * Applies overlaps to a transition phase. Overlap targets follow the <em>most permissive</em>
   * state of any of their sources (green over yellow over red), and are never demoted past a
   * clearance step: a target that is green stays green (it is green in its own right or through
   * another source and will get its own yellow when that ends), and a target that is yellow is
   * never dropped straight to red by a red source. The transition builders already carry overlap
   * targets through green → yellow → red on their own, because both the current and the upcoming
   * phase have overlaps applied; this pass only fills in targets the builders could not see
   * (e.g. a target still off/red while its source is yellow or green).
   *
   * <p>Demoting here was the cause of overlap targets skipping their yellow interval: any
   * transition in which some source was red (its circuit not being served, or a second source of
   * a multi-source target) forced the target red mid-clearance.</p>
   *
   * @param phase    The transition phase to apply overlaps to.
   * @param overlaps The configured overlaps.
   *
   * @return The phase with overlaps applied.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getTransitionPhaseWithOverlapsApplied(
      TrafficSignalPhase phase, TrafficSignalControllerOverlaps overlaps) {
    if (overlaps == null || overlaps.getOverlapCount() == 0) {
      return phase;
    }

    // Resolve the best (most permissive) source state per target: 3 = green, 2 = yellow,
    // 1 = red. Iteration order is deterministic (LinkedHashMap) so the writes below are too.
    Map<BlockPos, Integer> bestSourceState = new LinkedHashMap<>();
    collectOverlapTargets(bestSourceState, phase.getGreenSignals(), overlaps, 3);
    collectOverlapTargets(bestSourceState, phase.getYellowSignals(), overlaps, 2);
    collectOverlapTargets(bestSourceState, phase.getRedSignals(), overlaps, 1);

    for (Map.Entry<BlockPos, Integer> entry : bestSourceState.entrySet()) {
      BlockPos target = entry.getKey();
      switch (entry.getValue()) {
        case 3:
          // Source green: target green (same as the green-phase overlap rule)
          phase.moveOverlapSignalToGreen(target);
          break;
        case 2:
          // Source yellow: target yellow unless it is green in its own right
          if (!phase.getGreenSignals().contains(target)) {
            phase.moveOverlapSignalToYellow(target);
          }
          break;
        default:
          // Source red: only pull in a target that is dark; never skip a target's own
          // green -> yellow -> red clearance, and never end a permissive FYA restrictively
          if (!phase.getGreenSignals().contains(target)
              && !phase.getYellowSignals().contains(target)
              && !phase.getFyaSignals().contains(target)) {
            phase.moveOverlapSignalToRed(target);
          }
          break;
      }
    }

    return phase;
  }

  /**
   * Records {@code state} for every overlap target of every source in {@code sources}, keeping the
   * highest state seen per target.
   */
  private static void collectOverlapTargets(Map<BlockPos, Integer> bestSourceState,
      List<BlockPos> sources, TrafficSignalControllerOverlaps overlaps, int state) {
    for (BlockPos source : Lists.newArrayList(sources)) {
      List<BlockPos> targets = overlaps.getOverlapsForSource(source);
      if (targets == null) {
        continue;
      }
      for (BlockPos target : targets) {
        Integer existing = bestSourceState.get(target);
        if (existing == null || state > existing) {
          bestSourceState.put(target, state);
        }
      }
    }
  }

  /**
   * MMU-style conflict monitor: checks whether applying {@code next} after {@code previous} would
   * take any vehicle signal from GREEN or FYA straight to RED, skipping its yellow clearance
   * interval. States are compared after per-position resolution
   * ({@link TrafficSignalPhase#resolveVehicleSignalStates()}), so a head that legitimately sits in
   * two lists (bimodal FYA heads) is judged on what it will actually display. Beacon and
   * pedestrian-beacon heads are excluded: they use the same colour slots for flash / wig-wag
   * indications that are not a green-to-red vehicle movement.
   *
   * <p>A real controller's malfunction management unit would drop the intersection into flash on
   * exactly this condition, and so does ours: callers fault with the returned message. Every
   * automatic NORMAL / ADVANCED phase progression is expected to satisfy this, so a hit is a
   * controller bug, not a configuration problem.</p>
   *
   * @param previous the phase currently displayed (may be {@code null} — nothing to check)
   * @param next     the phase about to be applied
   * @param circuits the controller circuits (used to exclude beacon heads); may be {@code null}
   *
   * @return a human-readable fault message describing the first violation, or {@code null} if the
   *     transition is clean
   *
   * @since 2026.8
   */
  public static String findSkippedClearance(TrafficSignalPhase previous, TrafficSignalPhase next,
      TrafficSignalControllerCircuits circuits) {
    if (previous == null || next == null || previous == next) {
      return null;
    }
    Map<BlockPos, Integer> before = previous.resolveVehicleSignalStates();
    if (before.isEmpty()) {
      return null;
    }
    Map<BlockPos, Integer> after = next.resolveVehicleSignalStates();
    for (Map.Entry<BlockPos, Integer> entry : before.entrySet()) {
      int was = entry.getValue();
      boolean permissive = TrafficSignalPhase.isGreenIndication(was)
          || was == TrafficSignalPhase.INDICATION_FYA;
      if (!permissive) {
        continue;
      }
      Integer now = after.get(entry.getKey());
      if (now == null || !TrafficSignalPhase.isRedIndication(now)) {
        continue;
      }
      if (circuits != null && isBeaconPosition(circuits, entry.getKey())) {
        continue;
      }
      return "Skipped yellow clearance at " + entry.getKey() + ": "
          + (was == TrafficSignalPhase.INDICATION_FYA ? "FYA"
              : was == TrafficSignalPhase.INDICATION_FLASHING_GREEN ? "FLASHING GREEN" : "GREEN")
          + " -> RED ("
          + previous.getApplicability() + " -> " + next.getApplicability() + ")";
    }
    return null;
  }

  private static boolean isBeaconPosition(TrafficSignalControllerCircuits circuits,
      BlockPos pos) {
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      if (circuit.getBeaconSignals().contains(pos)
          || circuit.getPedestrianBeaconSignals().contains(pos)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Gets the priority indicator of the upcoming phase to service. The priority indicator is a tuple
   * containing the circuit number and the applicability of the upcoming phase to service.
   *
   * @param world                    The world where the traffic signal controller and devices are
   *                                 located.
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param overlapPedestrianSignals The overlap pedestrian signals setting of the traffic signal
   *                                 controller. This boolean value is used to determine if the
   *                                 pedestrian signals of all other circuits should be overlapped
   *                                 when servicing a circuit.
   *
   * @return The priority indicator of the upcoming phase to service.
   *
   * @since 1.0
   */
  public static Tuple<Integer, TrafficSignalPhaseApplicability> getUpcomingPhasePriorityIndicator(
      World world,
      TrafficSignalControllerCircuits circuits,
      boolean overlapPedestrianSignals) {
    return getUpcomingPhasePriorityIndicator(world, circuits, overlapPedestrianSignals, 0);
  }

  /**
   * {@link #getUpcomingPhasePriorityIndicator(World, TrafficSignalControllerCircuits, boolean)}
   * with one circuit left out: the best call waiting anywhere else. Demand ties go to the circuit
   * evaluated last, which is often the one already running, so a phase whose max green is up
   * asks this for the call it should serve next rather than taking the next circuit's default
   * (#292).
   *
   * @param excludedCircuit The circuit (1-based) to leave out, or {@code 0} for none.
   *
   * @return The priority indicator of the best call outside {@code excludedCircuit}, or
   *     {@code null} if there is none.
   *
   * @since 2026.10
   */
  public static Tuple<Integer, TrafficSignalPhaseApplicability> getUpcomingPhasePriorityIndicator(
      World world,
      TrafficSignalControllerCircuits circuits,
      boolean overlapPedestrianSignals,
      int excludedCircuit) {
    return getUpcomingPhasePriorityIndicator(circuits, overlapPedestrianSignals, excludedCircuit,
        circuit -> circuit.getSensorsWaitingSummary(world),
        circuit -> circuit.getPedestrianAccessoriesRequestCount(world),
        pos -> signalFacingOrNull(world, pos));
  }

  /**
   * World-free form of
   * {@link #getUpcomingPhasePriorityIndicator(World, TrafficSignalControllerCircuits, boolean, int)}:
   * the sensor summaries, pedestrian request counts and signal facings come from the given
   * functions, so the ranking is unit-testable.
   *
   * @since 2026.10
   */
  static Tuple<Integer, TrafficSignalPhaseApplicability> getUpcomingPhasePriorityIndicator(
      TrafficSignalControllerCircuits circuits,
      boolean overlapPedestrianSignals,
      int excludedCircuit,
      Function<TrafficSignalControllerCircuit, TrafficSignalSensorSummary> summaryResolver,
      ToIntFunction<TrafficSignalControllerCircuit> pedestrianRequestResolver,
      Function<BlockPos, EnumFacing> facingResolver) {
    // Create variables to track the highest priority phase
    int highestPriorityCircuitNumber = Integer.MIN_VALUE;
    TrafficSignalPhaseApplicability highestPriorityPhaseApplicability =
        TrafficSignalPhaseApplicability.NONE;
    int highestPriorityWaitingCount = 1;

    // Loop through all circuits to map pedestrian request counts
    int[] pedestrianRequestCount = new int[circuits.getCircuitCount()];
    for (int i = circuits.getCircuitCount(); i > 0; i--) {
      // Get the circuit
      int i0 = i - 1;
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i0);

      // Get pedestrian request count for circuit
      int pedestrianAccessoriesRequestCount = pedestrianRequestResolver.applyAsInt(circuit);

      // Store pedestrian request count for circuit
      pedestrianRequestCount[i0] = pedestrianAccessoriesRequestCount;
    }

    // Loop through all circuits
    for (int i = circuits.getCircuitCount(); i > 0; i--) {
      // Get the circuit
      int i0 = i - 1;
      if (i == excludedCircuit) {
        continue;
      }
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i0);

      // Get sensor summary for circuit
      TrafficSignalSensorSummary sensorSummary = summaryResolver.apply(circuit);

      // Check circuit left turn demand, adjusted for permissive FYA turns.
      // Directions with FYA left signals require 2+ detections to trigger a protected
      // left phase (single detection is assumed to clear on the permissive turn).
      // This FYA-adjusted count is used only for the ALL_LEFTS decision below — it is
      // intentionally NOT used in the through-phase demand sums, which use raw counts.
      int allLeftTurnLanesDetectionCount =
          getEffectiveLeftDemand(facingResolver, circuit, sensorSummary);
      // Raw turn-lane counts for through-phase demand. A car sitting in a turn lane is
      // real demand for the circuit's through phase, which serves both turns:
      //   - Left turn: FYA permissive, or protected green arrow when
      //     computeGreenLeftTurn agrees against opposing peds.
      //   - Right turn: solid green right, or FYA permissive right.
      // Excluding raw turn-lane counts here causes "single car in a turn lane with FYA
      // available" to produce zero demand everywhere (the FYA-adjusted counts go to
      // zero, and standard/protected lane counts are still zero), leaving the
      // controller stuck on the previous circuit (or cycling FDW→walk recycle
      // indefinitely).
      int rawLeftTurnLanesDetectionCount = sensorSummary.getLeftTotal();
      int rawRightTurnLanesDetectionCount = sensorSummary.getRightTotal();
      if (allLeftTurnLanesDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_LEFTS;
        highestPriorityWaitingCount = allLeftTurnLanesDetectionCount;
      }

      // Check circuit directional detection counts for highest priority.
      // Uses FYA-adjusted directional demand so that a single left turn detection
      // on a direction with FYA doesn't inflate that direction's count. This prevents
      // a single permissive-clearable left detection from triggering a directional
      // phase (ALL_EAST etc.) that stops opposing traffic unnecessarily.
      boolean leftsWasBest =
          highestPriorityPhaseApplicability == TrafficSignalPhaseApplicability.ALL_LEFTS;

      int eastFacingDetectionCount = getEffectiveDirectionalDemand(facingResolver, circuit,
          sensorSummary, EnumFacing.EAST);
      if (leftsWasBest
          ? eastFacingDetectionCount > highestPriorityWaitingCount
          : eastFacingDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_EAST;
        highestPriorityWaitingCount = eastFacingDetectionCount;
        leftsWasBest = false;
      }

      int westFacingDetectionCount = getEffectiveDirectionalDemand(facingResolver, circuit,
          sensorSummary, EnumFacing.WEST);
      if (leftsWasBest
          ? westFacingDetectionCount > highestPriorityWaitingCount
          : westFacingDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_WEST;
        highestPriorityWaitingCount = westFacingDetectionCount;
        leftsWasBest = false;
      }

      int northFacingDetectionCount = getEffectiveDirectionalDemand(facingResolver, circuit,
          sensorSummary, EnumFacing.NORTH);
      if (leftsWasBest
          ? northFacingDetectionCount > highestPriorityWaitingCount
          : northFacingDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_NORTH;
        highestPriorityWaitingCount = northFacingDetectionCount;
        leftsWasBest = false;
      }

      int southFacingDetectionCount = getEffectiveDirectionalDemand(facingResolver, circuit,
          sensorSummary, EnumFacing.SOUTH);
      if (leftsWasBest
          ? southFacingDetectionCount > highestPriorityWaitingCount
          : southFacingDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_SOUTH;
        highestPriorityWaitingCount = southFacingDetectionCount;
        leftsWasBest = false;
      }

      // Check circuit pedestrian request count for highest priority
      int pedestrianAccessoriesRequestCount = pedestrianRequestCount[i0];
      if (pedestrianAccessoriesRequestCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = -1;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.PEDESTRIAN;
        highestPriorityWaitingCount = pedestrianAccessoriesRequestCount;
      }

      // Calculate the number of requests for services pedestrian overlaps
      int pedestrianOverlapRequestCount = 0;
      if (overlapPedestrianSignals) {
        for (int x = 0; x < pedestrianRequestCount.length; x++) {
          if (x != i0) {
            pedestrianOverlapRequestCount += pedestrianRequestCount[x];
          }
        }
      }

      // Through-type checks: these use >= to match the baseline threshold, BUT they cannot
      // override TURN-SPECIFIC demand at equal count. Turn-specific phases (ALL_LEFTS for
      // single-direction circuits, ALL_EAST/WEST/NORTH/SOUTH for multi-direction circuits
      // with directional demand) are the only phases that can serve a protected green left
      // arrow at the demanding approach — letting through override them at tie would
      // collapse the protected indication into FYA permissive even when the demand
      // perfectly justifies protected. Re-check whether a turn-specific phase is still the
      // best (later checks below may have overridden it with strictly higher demand).
      boolean currentBestIsTurnSpecific =
          highestPriorityPhaseApplicability == TrafficSignalPhaseApplicability.ALL_LEFTS
              || isDirectionalPhase(highestPriorityPhaseApplicability);

      // A circuit of solid left arrows alone has no through phase worth calling: its through
      // phase turns no vehicle head green (a solid arrow runs only under ALL_LEFTS or a
      // directional phase), it only walks the other circuits' pedestrians. Two cars in its bays
      // made the throughs out-count either direction's one, and the junction sat in that phase
      // for as long as they waited, every vehicle head red (#289). Its demand is served by the
      // left-turn and directional candidates above.
      if (!throughPhaseServesVehicles(circuit)) {
        continue;
      }

      // Check circuit through/protecteds detection count for highest priority.
      // Raw turn-lane counts are used here (not FYA-adjusted) because the through phase
      // serves left turns (via FYA permissive or the protected green arrow when
      // computeGreenLeftTurn agrees) and right turns (via solid green or FYA permissive).
      // A single car in either turn lane is genuine demand for the circuit's through.
      int throughsProtectedsDetectionCount = sensorSummary.getStandardTotal() +
          sensorSummary.getProtectedTotal() +
          rawLeftTurnLanesDetectionCount +
          rawRightTurnLanesDetectionCount +
          pedestrianOverlapRequestCount;
      if (circuit.getProtectedSignals().size() > 0 &&
          (currentBestIsTurnSpecific
              ? throughsProtectedsDetectionCount > highestPriorityWaitingCount
              : throughsProtectedsDetectionCount >= highestPriorityWaitingCount)) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTEDS;
        highestPriorityWaitingCount = throughsProtectedsDetectionCount;
        currentBestIsTurnSpecific = false;
      }

      // Check circuit through/rights detection count for highest priority
      int throughsDetectionCount = sensorSummary.getStandardTotal() +
          rawLeftTurnLanesDetectionCount +
          rawRightTurnLanesDetectionCount +
          pedestrianOverlapRequestCount;
      if (currentBestIsTurnSpecific
          ? throughsDetectionCount > highestPriorityWaitingCount
          : throughsDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability = TrafficSignalPhaseApplicability.ALL_THROUGHS_RIGHTS;
        highestPriorityWaitingCount = throughsDetectionCount;
        currentBestIsTurnSpecific = false;
      }

      // Check circuit through/protected rights detection count for highest priority
      int rawThroughsDetectionCount = sensorSummary.getStandardTotal() +
          rawLeftTurnLanesDetectionCount +
          rawRightTurnLanesDetectionCount;
      if (currentBestIsTurnSpecific
          ? rawThroughsDetectionCount > highestPriorityWaitingCount
          : rawThroughsDetectionCount >= highestPriorityWaitingCount) {
        highestPriorityCircuitNumber = i;
        highestPriorityPhaseApplicability =
            TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTED_RIGHTS;
        highestPriorityWaitingCount = rawThroughsDetectionCount;
      }
    }

    // Return the highest priority phase (or null if none)
    if (highestPriorityCircuitNumber == Integer.MIN_VALUE) {
      return null;
    } else {
      return new Tuple<>(highestPriorityCircuitNumber, highestPriorityPhaseApplicability);
    }
  }

  /**
   * Gets the upcoming {@link TrafficSignalPhase} to service based on the specified priority
   * indicator.
   *
   * @param world                    The world where the traffic signal controller and devices are
   *                                 located.
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param overlaps                 The {@link TrafficSignalControllerOverlaps} to apply to the
   *                                 specified {@link TrafficSignalPhase}.
   * @param priorityIndicator        The priority indicator of the upcoming phase to service.
   * @param overlapPedestrianSignals The overlap pedestrian signals setting of the traffic signal
   *                                 controller. This boolean value is used to determine if the
   *                                 pedestrian signals of all other circuits should be overlapped
   *                                 when servicing a circuit.
   *
   * @return The upcoming {@link TrafficSignalPhase} to service based on the specified priority
   *     indicator.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase getUpcomingPhaseForPriorityIndicator(World world,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      Tuple<Integer, TrafficSignalPhaseApplicability> priorityIndicator,
      boolean overlapPedestrianSignals) {
    // Get the circuit number and phase applicability from the priority indicator
    int circuitNumber = priorityIndicator.getFirst();
    TrafficSignalPhaseApplicability phaseApplicability = priorityIndicator.getSecond();

    // Determine which directions warrant a protected green arrow (vs. FYA permissive). Each
    // direction is arbitrated independently against cross-circuit ped requests.
    EnumSet<EnumFacing> greenRightTurnFacings = computeGreenRightTurnFacings(
        circuits, circuitNumber, overlapPedestrianSignals, world);
    EnumSet<EnumFacing> greenLeftTurnFacings = computeGreenLeftTurnFacings(
        circuits, circuitNumber, overlapPedestrianSignals, world);
    // Booleans for circuit-wide decisions (e.g., should peds on OTHER circuits be suppressed
    // because this circuit has any solid green turn).
    boolean greenRightTurn = !greenRightTurnFacings.isEmpty();
    boolean greenLeftTurn = !greenLeftTurnFacings.isEmpty();

    // Create the upcoming phase object
    TrafficSignalPhase upcomingPhase = new TrafficSignalPhase(circuitNumber, phaseApplicability);

    // Loop through all circuits
    for (int i = 1; i <= circuits.getCircuitCount(); i++) {
      // Get the circuit
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i - 1);

      // Handle dedicated pedestrian phase applicability
      if (phaseApplicability == TrafficSignalPhaseApplicability.PEDESTRIAN) {
        boolean pedestrianSignalsWalk = true;
        addCircuitToPhaseAllRed(circuit, upcomingPhase, pedestrianSignalsWalk);
      }
      // Handle all left turn lanes phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_LEFTS) {
        if (i == circuitNumber) {
          upcomingPhase.addOffSignals(circuit.getFlashingLeftSignals());
          upcomingPhase.addRedSignals(circuit.getFlashingRightSignals());
          upcomingPhase.addGreenSignals(circuit.getLeftSignals());
          upcomingPhase.addRedSignals(circuit.getRightSignals());
          upcomingPhase.addRedSignals(circuit.getThroughSignals());
          upcomingPhase.addRedSignals(circuit.getProtectedSignals());
          upcomingPhase.addYellowSignals(circuit.getBeaconSignals());
          upcomingPhase.addRedSignals(circuit.getPedestrianBeaconSignals());
          upcomingPhase.addDontWalkSignals(circuit.getPedestrianSignals());
          upcomingPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
          // Drive blankout signs from the phase's GREEN/FYA assignments so a "NO RIGHT
          // TURN" sign stays lit when the right turn is red (and a "NO LEFT TURN" sign
          // hides while leftSignals are green).
          addBlankoutSignalsToPhase(world, circuit, upcomingPhase);
        } else {
          boolean pedestrianSignalsWalk = false;
          addCircuitToPhaseAllRed(circuit, upcomingPhase, pedestrianSignalsWalk);
        }
      }
      // Handle all east facing lanes phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_EAST) {
        if (i == circuitNumber) {
          addActiveCircuitToDirectionalGreenPhase(world, circuit, upcomingPhase, EnumFacing.EAST);
        } else {
          boolean pedestrianSignalsWalk = false;
          addCircuitToPhaseAllRed(circuit, upcomingPhase, pedestrianSignalsWalk);
        }
      }
      // Handle all west facing lanes phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_WEST) {
        if (i == circuitNumber) {
          addActiveCircuitToDirectionalGreenPhase(world, circuit, upcomingPhase, EnumFacing.WEST);
        } else {
          boolean pedestrianSignalsWalk = false;
          addCircuitToPhaseAllRed(circuit, upcomingPhase, pedestrianSignalsWalk);
        }
      }
      // Handle all north facing lanes phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_NORTH) {
        if (i == circuitNumber) {
          addActiveCircuitToDirectionalGreenPhase(world, circuit, upcomingPhase, EnumFacing.NORTH);
        } else {
          boolean pedestrianSignalsWalk = false;
          addCircuitToPhaseAllRed(circuit, upcomingPhase, pedestrianSignalsWalk);
        }
      }
      // Handle all south facing lanes phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_SOUTH) {
        if (i == circuitNumber) {
          addActiveCircuitToDirectionalGreenPhase(world, circuit, upcomingPhase, EnumFacing.SOUTH);
        } else {
          boolean pedestrianSignalsWalk = false;
          addCircuitToPhaseAllRed(circuit, upcomingPhase, pedestrianSignalsWalk);
        }
      }
      // Handle all throughs and rights phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_THROUGHS_RIGHTS) {
        if (i == circuitNumber) {
          upcomingPhase.addGreenSignals(circuit.getThroughSignals());
          upcomingPhase.addOffSignals(circuit.getPedestrianBeaconSignals());
          upcomingPhase.addOffSignals(circuit.getBeaconSignals());
          upcomingPhase.addDontWalkSignals(circuit.getPedestrianSignals());
          upcomingPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
          // Resolve facings sets for this branch's per-direction arbitration.
          // - Right: demand-derived in overlap; "all directions present" without overlap
          //   (right unconditionally solid green when peds aren't a concern).
          // - Left: demand-derived in overlap; in non-overlap, the legacy fallback gave
          //   solid green only on single-direction circuits, which we replicate by using
          //   "all directions present" only when areSignalsFacingSameDirection is true.
          EnumSet<EnumFacing> activeRightFacings;
          EnumSet<EnumFacing> activeLeftFacings;
          if (overlapPedestrianSignals) {
            activeRightFacings = greenRightTurnFacings;
            activeLeftFacings = greenLeftTurnFacings;
          } else {
            activeRightFacings = collectFacingsFromSignals(world, circuit.getRightSignals());
            activeRightFacings.addAll(
                collectFacingsFromSignals(world, circuit.getFlashingRightSignals()));
            if (circuit.areSignalsFacingSameDirection(world)) {
              activeLeftFacings = collectFacingsFromSignals(world, circuit.getLeftSignals());
              activeLeftFacings.addAll(
                  collectFacingsFromSignals(world, circuit.getFlashingLeftSignals()));
            } else {
              activeLeftFacings = EnumSet.noneOf(EnumFacing.class);
            }
          }
          applyRightTurnAndProtectedStatesByFacing(world, circuit, upcomingPhase,
              activeRightFacings, activeLeftFacings);
          applyLeftTurnStatesByFacing(world, circuit, upcomingPhase, activeLeftFacings);
          addBlankoutSignalsToPhase(world, circuit, upcomingPhase);
        } else {
          addCircuitToPhaseAllRed(circuit, upcomingPhase,
              overlapPedestrianSignals && !greenRightTurn && !greenLeftTurn);
        }
      }
      // Handle all throughs and protected rights phase applicability
      else if (phaseApplicability
          == TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTED_RIGHTS) {
        if (i == circuitNumber) {
          // Left: demand-derived in overlap mode; legacy single-direction fallback when no
          // overlap is configured (all directions present get protected green). Resolved
          // before the right/protected assignment so the protected signals can be redded
          // wherever a same-direction LEFT runs solid green, too.
          EnumSet<EnumFacing> activeLeftFacings;
          if (greenLeftTurn) {
            activeLeftFacings = greenLeftTurnFacings;
          } else if (circuit.areSignalsFacingSameDirection(world)
              && !overlapPedestrianSignals) {
            activeLeftFacings = collectFacingsFromSignals(world, circuit.getLeftSignals());
            activeLeftFacings.addAll(
                collectFacingsFromSignals(world, circuit.getFlashingLeftSignals()));
          } else {
            activeLeftFacings = EnumSet.noneOf(EnumFacing.class);
          }
          // Right + protected: demand-derived per-direction arbitration.
          applyRightTurnAndProtectedStatesByFacing(world, circuit, upcomingPhase,
              greenRightTurnFacings, activeLeftFacings);
          upcomingPhase.addGreenSignals(circuit.getThroughSignals());
          upcomingPhase.addOffSignals(circuit.getPedestrianBeaconSignals());
          upcomingPhase.addOffSignals(circuit.getBeaconSignals());
          upcomingPhase.addDontWalkSignals(circuit.getPedestrianSignals());
          upcomingPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
          applyLeftTurnStatesByFacing(world, circuit, upcomingPhase, activeLeftFacings);
          addBlankoutSignalsToPhase(world, circuit, upcomingPhase);
        } else {
          addCircuitToPhaseAllRed(circuit, upcomingPhase,
              overlapPedestrianSignals && !greenRightTurn && !greenLeftTurn);
        }
      }
      // Handle all throughs and protecteds phase applicability
      else if (phaseApplicability == TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTEDS) {
        if (i == circuitNumber) {
          buildAllThroughsProtectedsActivePhase(world, circuit, upcomingPhase,
              greenLeftTurnFacings, greenRightTurnFacings);
        } else {
          addCircuitToPhaseAllRed(circuit, upcomingPhase,
              overlapPedestrianSignals && !greenRightTurn && !greenLeftTurn);
        }
      } else {
        throw new IllegalStateException(
            "Encountered an improper phase applicability during standard " +
                "operation: " +
                phaseApplicability);
      }

    }

    // Add overlaps if necessary
    upcomingPhase =
        TrafficSignalControllerTickerUtilities.getPhaseWithOverlapsApplied(upcomingPhase, overlaps);

    // Return the upcoming phase
    return upcomingPhase;
  }

  /**
   * Utility method to add all signals from the specified active
   * {@link TrafficSignalControllerCircuit} to their respective states (green or red) in the
   * specified {@link TrafficSignalPhase} based on the specified {@link EnumFacing}.
   *
   * @param world            The world where the traffic signal controller and devices are located.
   * @param circuit          The active circuit to add to the specified phase.
   * @param destinationPhase The phase to add the specified active circuit to.
   * @param enumFacing       The {@link EnumFacing} direction to apply green signals to.
   *
   * @since 1.0
   */
  public static void addActiveCircuitToDirectionalGreenPhase(World world,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase destinationPhase,
      EnumFacing enumFacing) {
    // World-based delegate: build the partitions via the World facing resolver, then defer to
    // the function-based overload for the rest of the work. The blankout helper still uses
    // the World overload (it needs World-based TileEntity lookup for blankout types).
    Function<BlockPos, EnumFacing> resolver =
        world == null ? null : pos -> signalFacingOrNull(world, pos);
    addActiveCircuitToDirectionalGreenPhase(resolver, circuit, destinationPhase, enumFacing);
    addBlankoutSignalsToPhase(world, circuit, destinationPhase);
  }

  /**
   * Function-based overload of
   * {@link #addActiveCircuitToDirectionalGreenPhase(World, TrafficSignalControllerCircuit, TrafficSignalPhase, EnumFacing)}
   * that does the directional partitioning + per-state assignment. Skips the blankout pass
   * (which needs both facing and TileEntity lookups) — call
   * {@link #addBlankoutSignalsToPhase(World, TrafficSignalControllerCircuit, TrafficSignalPhase)}
   * separately if blankouts need updating, or use the {@code World} overload, which calls both.
   *
   * <p>Unit tests use this overload with a Map-backed facing resolver to exercise the
   * directional partitioning end-to-end without a Minecraft world.</p>
   *
   * @since 1.0
   */
  public static void addActiveCircuitToDirectionalGreenPhase(
      Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase destinationPhase,
      EnumFacing enumFacing) {
    Tuple<List<BlockPos>, List<BlockPos>> flashingLeftSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getFlashingLeftSignals(), enumFacing);
    Tuple<List<BlockPos>, List<BlockPos>> flashingRightSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getFlashingRightSignals(), enumFacing);
    Tuple<List<BlockPos>, List<BlockPos>> leftSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getLeftSignals(), enumFacing);
    Tuple<List<BlockPos>, List<BlockPos>> rightSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getRightSignals(), enumFacing);
    Tuple<List<BlockPos>, List<BlockPos>> throughSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getThroughSignals(), enumFacing);
    Tuple<List<BlockPos>, List<BlockPos>> pedestrianBeaconSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getPedestrianBeaconSignals(), enumFacing);
    Tuple<List<BlockPos>, List<BlockPos>> protectedSignals = filterSignalsByFacingDirection(
        facingResolver, circuit.getProtectedSignals(), enumFacing);

    applyDirectionalGreenSignalAssignments(circuit, destinationPhase,
        flashingLeftSignals, flashingRightSignals, leftSignals, rightSignals,
        throughSignals, pedestrianBeaconSignals, protectedSignals);
  }

  /**
   * Applies the per-direction signal-state assignments for a directional green phase
   * (ALL_EAST/WEST/NORTH/SOUTH) given pre-filtered signal tuples. Each tuple's
   * {@link Tuple#getFirst()} is the matching-direction subset and {@link Tuple#getSecond()} is
   * the opposite-direction subset.
   *
   * <p>Matching-direction lefts become protected green when an add-on left arrow exists, FYA
   * permissive otherwise. Matching-direction right turns keep their solid green unless a
   * matching-direction protected (transit/bike) signal exists on the same approach, in which
   * case the right turn is held at FYA so the protected can serve concurrently without
   * conflict. The matching protected itself is held green only while no same-direction turn
   * runs solid green — when the matching add-on left runs protected/solid green it crosses a
   * left-side bike lane, so the protected is redded. Opposite-direction signals all go red.</p>
   *
   * <p>Extracted from {@link #addActiveCircuitToDirectionalGreenPhase} so the world-free phase
   * logic can be unit-tested without a Minecraft world.</p>
   *
   * @since 1.0
   */
  static void applyDirectionalGreenSignalAssignments(
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase destinationPhase,
      Tuple<List<BlockPos>, List<BlockPos>> flashingLeftSignals,
      Tuple<List<BlockPos>, List<BlockPos>> flashingRightSignals,
      Tuple<List<BlockPos>, List<BlockPos>> leftSignals,
      Tuple<List<BlockPos>, List<BlockPos>> rightSignals,
      Tuple<List<BlockPos>, List<BlockPos>> throughSignals,
      Tuple<List<BlockPos>, List<BlockPos>> pedestrianBeaconSignals,
      Tuple<List<BlockPos>, List<BlockPos>> protectedSignals) {
    // Matching direction left turn: protected green if green arrow exists, FYA if not
    if (!leftSignals.getFirst().isEmpty()) {
      destinationPhase.addOffSignals(flashingLeftSignals.getFirst());
      destinationPhase.addGreenSignals(leftSignals.getFirst());
    } else {
      destinationPhase.addFyaSignals(flashingLeftSignals.getFirst());
    }
    // Non-matching direction: fully stopped, FYA and left both RED
    destinationPhase.addRedSignals(flashingLeftSignals.getSecond());
    destinationPhase.addRedSignals(leftSignals.getSecond());
    // Matching direction right vs. matching direction protected (transit/bike): solid
    // green right would conflict with a same-direction protected indication, so when a
    // matching protected exists, hold the right turn at FYA (permissive) and serve the
    // protected green concurrently. When no matching protected is configured, the right
    // turn keeps its solid green as before.
    boolean hasMatchingProtected = !protectedSignals.getFirst().isEmpty();
    // A matching-direction add-on left arrow runs solid green (see the left block above). That
    // protected left crosses a left-side protected/bike lane, so the matching protected must go
    // red when it is present — keeping it green here would put a green bike signal concurrent
    // with a protected left arrow (a major conflict).
    boolean matchingLeftSolidGreen = !leftSignals.getFirst().isEmpty();
    // The matching right yields to the matching bike (FYA) only while that bike runs green. Once
    // the bike is forced red by the same-direction protected left, there is no conflict left, so
    // the right runs solid green — including a regular non-FYA right head, which would otherwise
    // sit red. With no matching bike at all, the right is solid green as before.
    boolean bikeHeldGreen = hasMatchingProtected && !matchingLeftSolidGreen;
    if (bikeHeldGreen) {
      destinationPhase.addFyaSignals(flashingRightSignals.getFirst());
      destinationPhase.addRedSignals(rightSignals.getFirst());
      destinationPhase.addGreenSignals(protectedSignals.getFirst());
    } else {
      destinationPhase.addOffSignals(flashingRightSignals.getFirst());
      destinationPhase.addGreenSignals(rightSignals.getFirst());
      // Empty when there is no matching bike; the protected left (if any) reds the bike here.
      destinationPhase.addRedSignals(protectedSignals.getFirst());
    }
    destinationPhase.addRedSignals(flashingRightSignals.getSecond());
    destinationPhase.addRedSignals(rightSignals.getSecond());
    destinationPhase.addGreenSignals(throughSignals.getFirst());
    destinationPhase.addRedSignals(throughSignals.getSecond());
    destinationPhase.addOffSignals(pedestrianBeaconSignals.getFirst());
    destinationPhase.addRedSignals(pedestrianBeaconSignals.getSecond());
    destinationPhase.addRedSignals(protectedSignals.getSecond());
    destinationPhase.addOffSignals(circuit.getBeaconSignals());
    destinationPhase.addDontWalkSignals(circuit.getPedestrianSignals());
    destinationPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
  }

  /**
   * Utility method to filter signals in the specified {@link List<BlockPos>} by their facing
   * direction. This method will return a {@link Tuple} containing two {@link List<BlockPos>}, the
   * first containing the signals that are facing the specified direction, and the second containing
   * the signals that are not facing the specified direction.
   *
   * @param world            The world where the traffic signal controller and devices are located.
   * @param signalBlockPoses The {@link List<BlockPos>} containing the signals to filter.
   * @param enumFacing       The {@link EnumFacing} to filter the signals by.
   *
   * @return A {@link Tuple} containing two {@link List<BlockPos>}, the first containing the signals
   *     that are facing the specified direction, and the second containing the signals that are not
   *     facing the specified direction.
   *
   * @since 1.0
   */
  public static Tuple<List<BlockPos>, List<BlockPos>> filterSignalsByFacingDirection(World world,
      List<BlockPos> signalBlockPoses,
      EnumFacing enumFacing) {
    Function<BlockPos, EnumFacing> resolver =
        world == null ? null : pos -> signalFacingOrNull(world, pos);
    return filterSignalsByFacingDirection(resolver, signalBlockPoses, enumFacing);
  }

  /**
   * Function-based overload of {@link #filterSignalsByFacingDirection(World, List, EnumFacing)}.
   * The {@code facingResolver} supplies the facing for each signal position; the first list of
   * the returned tuple holds positions where the resolved facing equals {@code enumFacing}, the
   * second holds the rest. Positions with a {@code null} resolved facing land in the second
   * list.
   *
   * @since 1.0
   */
  public static Tuple<List<BlockPos>, List<BlockPos>> filterSignalsByFacingDirection(
      Function<BlockPos, EnumFacing> facingResolver,
      List<BlockPos> signalBlockPoses,
      EnumFacing enumFacing) {
    Predicate<BlockPos> facingMatches = signalPos -> {
      EnumFacing facing = facingResolver == null ? null : facingResolver.apply(signalPos);
      return facing == enumFacing && facing != null;
    };
    Map<Boolean, List<BlockPos>> filteredSignalLists = signalBlockPoses.stream()
        .collect(Collectors.partitioningBy(facingMatches));
    return new Tuple<>(filteredSignalLists.get(true), filteredSignalLists.get(false));
  }

  /**
   * Partitions a signal list by membership in a set of facings. The first list of the returned
   * tuple contains signals whose {@link BlockHorizontal#FACING} is in {@code matchingFacings};
   * the second list contains the rest. Signals whose facing can't be resolved (null world,
   * unloaded chunk, missing FACING property) fall into the second list.
   *
   * <p>Used by per-direction phase building to split signal lists into "this direction is
   * promoted" vs. "this direction is not promoted" subsets.</p>
   *
   * @param world            The world for facing lookups; if {@code null}, every signal lands in
   *                         the non-matching list.
   * @param signalBlockPoses The signal positions to partition.
   * @param matchingFacings  The set of facings considered "matching."
   *
   * @return A tuple of (matching-facing signals, non-matching-facing signals).
   *
   * @since 1.0
   */
  public static Tuple<List<BlockPos>, List<BlockPos>> partitionSignalsByFacingSet(World world,
      List<BlockPos> signalBlockPoses,
      EnumSet<EnumFacing> matchingFacings) {
    Function<BlockPos, EnumFacing> resolver =
        world == null ? null : pos -> signalFacingOrNull(world, pos);
    return partitionSignalsByFacingSet(resolver, signalBlockPoses, matchingFacings);
  }

  /**
   * Function-based overload of
   * {@link #partitionSignalsByFacingSet(World, List, EnumSet)}. The {@code facingResolver}
   * supplies the facing for each signal position; positions with a {@code null} resolved
   * facing fall into the non-matching list. A {@code null} resolver puts every signal in the
   * non-matching list.
   *
   * @since 1.0
   */
  public static Tuple<List<BlockPos>, List<BlockPos>> partitionSignalsByFacingSet(
      Function<BlockPos, EnumFacing> facingResolver,
      List<BlockPos> signalBlockPoses,
      EnumSet<EnumFacing> matchingFacings) {
    List<BlockPos> matching = new ArrayList<>();
    List<BlockPos> nonMatching = new ArrayList<>();
    if (signalBlockPoses == null || signalBlockPoses.isEmpty()) {
      return new Tuple<>(matching, nonMatching);
    }
    for (BlockPos pos : signalBlockPoses) {
      EnumFacing facing = facingResolver == null ? null : facingResolver.apply(pos);
      if (facing != null && matchingFacings != null && matchingFacings.contains(facing)) {
        matching.add(pos);
      } else {
        nonMatching.add(pos);
      }
    }
    return new Tuple<>(matching, nonMatching);
  }

  /**
   * Utility method to filter signals in the specified {@link List<BlockPos>} by whether they should
   * flash. This method will return a {@link Tuple} containing two {@link List<BlockPos>}, the first
   * containing the signals that should flash, and the second containing the signals that should not
   * flash.
   *
   * @param world            The world where the traffic signal controller and devices are located.
   * @param signalBlockPoses The {@link List<BlockPos>} containing the signals to filter.
   *
   * @return A {@link Tuple} containing two {@link List<BlockPos>}, the first containing the signals
   *     that should flash, and the second containing the signals that should not flash.
   *
   * @since 1.0
   */
  public static Tuple<List<BlockPos>, List<BlockPos>> filterSignalsByShouldFlash(World world,
      List<BlockPos> signalBlockPoses) {
    // Create flash enabled stream collector predicate
    Predicate<BlockPos> flashEnabledPredicate = signalPos -> {
      boolean shouldFlash = false;
      if (world != null) {
        IBlockState blockState = LinkedDeviceStateCache.blockState(world, signalPos);
        if (blockState.getBlock() instanceof AbstractBlockControllableSignal) {
          shouldFlash = ((AbstractBlockControllableSignal) blockState.getBlock()).doesFlash();
        }
      } else {
        shouldFlash = true;
      }
      return shouldFlash;
    };

    // Partition the signal list by the flash enabled predicate
    Map<Boolean, List<BlockPos>> filteredSignalLists = signalBlockPoses.stream()
        .collect((Collectors.partitioningBy(
            flashEnabledPredicate)));

    // Return the filtered signal lists
    return new Tuple<>(filteredSignalLists.get(true), filteredSignalLists.get(false));
  }

  /**
   * Checks whether all circuits in the controller have at least one sensor configured.
   * When true, the controller can rely on sensor data for demand-based decisions like
   * vehicle phase recall (holding green when no conflicting demand exists).
   *
   * @param circuits The configured/connected circuits of the traffic signal controller.
   *
   * @return {@code true} if every circuit has at least one sensor, {@code false} otherwise.
   *
   * @since 1.0
   */
  /**
   * Returns whether the given phase applicability represents a through-type movement
   * (straight, directional, or through+turns). Through-type demand is compatible with
   * the current circuit's green phase and can be served without a phase change — making
   * it safe for phase recall and ped recycle decisions. Non-through demand (left turns,
   * pedestrian phases) requires its own dedicated phase and must not be suppressed.
   *
   * @param applicability The phase applicability to check.
   *
   * @return {@code true} if the applicability is a through-type movement, {@code false}
   *     for left turns, pedestrian phases, or other non-through movements.
   *
   * @since 1.0
   */
  public static boolean isThroughTypeApplicability(TrafficSignalPhaseApplicability applicability) {
    return isOmnidirectionalThroughType(applicability) || isDirectionalPhase(applicability);
  }

  public static boolean isOmnidirectionalThroughType(
      TrafficSignalPhaseApplicability applicability) {
    return applicability == TrafficSignalPhaseApplicability.ALL_THROUGHS_RIGHTS ||
        applicability == TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTED_RIGHTS ||
        applicability == TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTEDS;
  }

  /**
   * Whether a circuit's through-type phases (ALL_THROUGHS_*) can give any vehicle head a green or
   * a flashing arrow: it has throughs, rights, flashing arrows or protected (transit/bike) heads.
   * A circuit of solid left arrows alone has none of these, so its through phase serves no vehicle
   * and is never chosen from demand (#289).
   *
   * @param circuit the circuit
   *
   * @return whether a through phase on the circuit serves a vehicle movement
   *
   * @since 2026.10
   */
  static boolean throughPhaseServesVehicles(TrafficSignalControllerCircuit circuit) {
    return !circuit.getThroughSignals().isEmpty() || !circuit.getRightSignals().isEmpty()
        || !circuit.getFlashingRightSignals().isEmpty()
        || !circuit.getFlashingLeftSignals().isEmpty()
        || !circuit.getProtectedSignals().isEmpty();
  }

  public static boolean isDirectionalPhase(TrafficSignalPhaseApplicability applicability) {
    return applicability == TrafficSignalPhaseApplicability.ALL_EAST ||
        applicability == TrafficSignalPhaseApplicability.ALL_WEST ||
        applicability == TrafficSignalPhaseApplicability.ALL_NORTH ||
        applicability == TrafficSignalPhaseApplicability.ALL_SOUTH;
  }

  /**
   * Returns whether two phase applicabilities are in the same movement category and thus
   * compatible for phase recall. Omnidirectional through-type variants (ALL_THROUGHS_*)
   * are compatible with each other. Directional phases (ALL_EAST etc.) are NOT compatible
   * with omnidirectional phases because they serve fundamentally different signal
   * arrangements. All other types must match exactly (ALL_LEFTS↔ALL_LEFTS, etc.).
   *
   * @param a The first phase applicability.
   * @param b The second phase applicability.
   *
   * @return {@code true} if both applicabilities are in the same movement category.
   *
   * @since 1.0
   */
  public static boolean isSamePhaseCategory(TrafficSignalPhaseApplicability a,
      TrafficSignalPhaseApplicability b) {
    if (isOmnidirectionalThroughType(a) && isOmnidirectionalThroughType(b)) {
      return true;
    }
    return a == b;
  }

  /**
   * Computes the effective left turn demand for a circuit, accounting for permissive FYA
   * (flashing yellow arrow) turns. When a direction has a FYA left signal active, a single
   * vehicle in the left turn detection zone is expected to clear on the permissive turn.
   * Only when 2+ vehicles are detected in a FYA-equipped direction does it count toward
   * protected left turn demand. Directions without FYA count all detections normally.
   *
   * <p>This handles mixed installations where one approach has FYA and another has a
   * standard protected-only left turn signal.</p>
   *
   * <p><b>Demand semantic vs. {@link #computeGreenLeftTurn}:</b> this returns FYA-adjusted
   * directional counts and is used by phase <i>priority</i> selection — i.e., should the
   * controller switch to ALL_LEFTS to serve waiting left turners? A single car on a FYA
   * direction is not enough; it can clear permissively. {@code computeGreenLeftTurn} uses
   * raw counts and decides whether the left turn shows protected green vs. FYA <i>during
   * the through phase that's already running</i>, where serving a single waiting car a
   * protected arrow costs nothing. The two semantics are intentionally different.</p>
   *
   * @param world   The world where the controller is located.
   * @param circuit The circuit to compute effective left demand for.
   * @param summary The sensor summary for the circuit.
   *
   * @return The effective left turn demand count, adjusted for FYA permissive turns.
   *
   * @since 1.0
   */
  public static int getEffectiveLeftDemand(World world, TrafficSignalControllerCircuit circuit,
      TrafficSignalSensorSummary summary) {
    if (world == null) {
      // Match the historical null-world semantic: skip the same-direction guard and the
      // FYA-direction lookup, returning the raw directional sum (no FYA adjustment).
      return getEffectiveLeftDemand((Function<BlockPos, EnumFacing>) null, circuit, summary);
    }
    return getEffectiveLeftDemand(pos -> signalFacingOrNull(world, pos), circuit, summary);
  }

  /**
   * Function-based overload of {@link #getEffectiveLeftDemand(World, TrafficSignalControllerCircuit, TrafficSignalSensorSummary)}.
   * The {@code facingResolver} replaces direct {@link World#getBlockState} lookups so this method
   * is unit-testable without a Minecraft world. A {@code null} resolver short-circuits the
   * world-dependent same-direction guard and FYA-direction adjustment, returning the raw
   * directional left-demand sum.
   *
   * @param facingResolver Position-to-facing lookup, or {@code null} to skip world-dependent
   *                       checks (multi-direction guard + FYA adjustment).
   * @param circuit        The circuit to compute effective left demand for.
   * @param summary        The sensor summary for the circuit.
   *
   * @return The effective left turn demand count, adjusted for FYA permissive turns.
   *
   * @since 1.0
   */
  public static int getEffectiveLeftDemand(Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuit circuit, TrafficSignalSensorSummary summary) {
    if (circuit.getLeftSignals().isEmpty()) {
      return 0;
    }
    if (facingResolver != null && !circuit.areSignalsFacingSameDirection(facingResolver)) {
      // Checked before the left-zone total: the bays of a circuit of left arrows alone are
      // usually drawn as the sensors' main zone, the zone tool's default, so their cars count as
      // standard rather than left (#292).
      return opposedLeftCalls(facingResolver, circuit, summary);
    }
    if (summary.getLeftTotal() == 0) {
      return 0;
    }

    boolean fyaEast = false, fyaWest = false, fyaNorth = false, fyaSouth = false;
    if (facingResolver != null) {
      for (BlockPos signalPos : circuit.getFlashingLeftSignals()) {
        EnumFacing facing = facingResolver.apply(signalPos);
        if (facing == null) continue;
        switch (facing) {
          case EAST:  fyaEast = true;  break;
          case WEST:  fyaWest = true;  break;
          case NORTH: fyaNorth = true; break;
          case SOUTH: fyaSouth = true; break;
          default: break;
        }
      }
    }

    int effectiveCount = 0;
    effectiveCount += adjustForFya(summary.getLeftEast(), fyaEast);
    effectiveCount += adjustForFya(summary.getLeftWest(), fyaWest);
    effectiveCount += adjustForFya(summary.getLeftNorth(), fyaNorth);
    effectiveCount += adjustForFya(summary.getLeftSouth(), fyaSouth);
    return effectiveCount;
  }

  /**
   * Computes the effective right turn demand for a circuit, mirroring
   * {@link #getEffectiveLeftDemand} but for right-turn detection zones. Per-direction counts
   * are FYA-adjusted: a single vehicle on a FYA-equipped direction is assumed to clear on the
   * permissive turn and contributes 0 to the demand total.
   *
   * <p><b>Demand semantic vs. {@link #computeGreenRightTurn}:</b> see
   * {@link #getEffectiveLeftDemand} — phase priority uses FYA-adjusted demand here, while the
   * through-phase indication arbitration in {@code computeGreenRightTurn} uses raw counts.</p>
   *
   * @param world   The world where the controller is located.
   * @param circuit The circuit to compute effective right demand for.
   * @param summary The sensor summary for the circuit.
   *
   * @return The effective right turn demand count, adjusted for FYA permissive turns.
   *
   * @since 1.0
   */
  public static int getEffectiveRightDemand(World world, TrafficSignalControllerCircuit circuit,
      TrafficSignalSensorSummary summary) {
    if (world == null) {
      return getEffectiveRightDemand((Function<BlockPos, EnumFacing>) null, circuit, summary);
    }
    return getEffectiveRightDemand(pos -> signalFacingOrNull(world, pos), circuit, summary);
  }

  /**
   * Function-based overload of {@link #getEffectiveRightDemand(World, TrafficSignalControllerCircuit, TrafficSignalSensorSummary)}.
   * The {@code facingResolver} replaces direct {@link World#getBlockState} lookups; a
   * {@code null} resolver short-circuits the FYA-direction adjustment and returns the raw
   * directional sum.
   *
   * @since 1.0
   */
  public static int getEffectiveRightDemand(Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuit circuit, TrafficSignalSensorSummary summary) {
    if (summary.getRightTotal() == 0) {
      return 0;
    }

    boolean fyaEast = false, fyaWest = false, fyaNorth = false, fyaSouth = false;
    if (facingResolver != null) {
      for (BlockPos signalPos : circuit.getFlashingRightSignals()) {
        EnumFacing facing = facingResolver.apply(signalPos);
        if (facing == null) continue;
        switch (facing) {
          case EAST:  fyaEast = true;  break;
          case WEST:  fyaWest = true;  break;
          case NORTH: fyaNorth = true; break;
          case SOUTH: fyaSouth = true; break;
          default: break;
        }
      }
    }

    int effectiveCount = 0;
    effectiveCount += adjustForFya(summary.getRightEast(), fyaEast);
    effectiveCount += adjustForFya(summary.getRightWest(), fyaWest);
    effectiveCount += adjustForFya(summary.getRightNorth(), fyaNorth);
    effectiveCount += adjustForFya(summary.getRightSouth(), fyaSouth);
    return effectiveCount;
  }

  /**
   * The cars waiting at a circuit of solid left arrows alone, facing two opposite ways (an
   * east-west or a north-south pair, the opposing lefts of one street), when both have a car: its
   * demand as {@code ALL_LEFTS}, which out-counts either direction's own phase. {@code 0} for any
   * other circuit, or when only one direction is called. Such a circuit has no through phase to
   * run its arrows beside, so the same-direction guard left it only the directional phases, one
   * arrow at a time: with both bays occupied, one arrow went green and the other stayed red for
   * the whole phase (#292). Opposing lefts run together like any dual left; a single call still
   * gets its own direction's phase.
   *
   * <p>A car counts in any of its sensor's zones, the main zone as well as the left: such a
   * circuit has nothing but its arrows to serve, and one sensor a bay is usually drawn with the
   * zone tool's default, the main zone. Counting the left zone alone, as the first fix did, missed
   * every such bay, and the junction still served one arrow (#292).</p>
   *
   * @return The cars at both directions' bays, or {@code 0}.
   *
   * @since 2026.10
   */
  static int opposedLeftCalls(Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuit circuit, TrafficSignalSensorSummary summary) {
    if (throughPhaseServesVehicles(circuit)) {
      return 0;
    }
    EnumSet<EnumFacing> facings = EnumSet.noneOf(EnumFacing.class);
    for (BlockPos signalPos : circuit.getLeftSignals()) {
      EnumFacing facing = facingResolver.apply(signalPos);
      if (facing != null) {
        facings.add(facing);
      }
    }
    EnumFacing one;
    if (facings.equals(EnumSet.of(EnumFacing.EAST, EnumFacing.WEST))) {
      one = EnumFacing.EAST;
    } else if (facings.equals(EnumSet.of(EnumFacing.NORTH, EnumFacing.SOUTH))) {
      one = EnumFacing.NORTH;
    } else {
      return 0;
    }
    int oneCalls = bayCalls(summary, one);
    int otherCalls = bayCalls(summary, one.getOpposite());
    return oneCalls > 0 && otherCalls > 0 ? oneCalls + otherCalls : 0;
  }

  /** The cars a direction's sensors see in their main and left zones. */
  private static int bayCalls(TrafficSignalSensorSummary summary, EnumFacing direction) {
    switch (direction) {
      case EAST:  return summary.getStandardEast() + summary.getLeftEast();
      case WEST:  return summary.getStandardWest() + summary.getLeftWest();
      case NORTH: return summary.getStandardNorth() + summary.getLeftNorth();
      case SOUTH: return summary.getStandardSouth() + summary.getLeftSouth();
      default:    return 0;
    }
  }

  private static int adjustForFya(int leftCount, boolean hasFya) {
    if (hasFya && leftCount <= 1) {
      return 0; // Single detection with FYA available — assume permissive turn
    }
    return leftCount;
  }

  public static int getEffectiveDirectionalDemand(World world,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalSensorSummary summary,
      EnumFacing direction) {
    if (world == null) {
      return getEffectiveDirectionalDemand((Function<BlockPos, EnumFacing>) null, circuit,
          summary, direction);
    }
    return getEffectiveDirectionalDemand(pos -> signalFacingOrNull(world, pos), circuit,
        summary, direction);
  }

  /**
   * Function-based overload of {@link #getEffectiveDirectionalDemand(World, TrafficSignalControllerCircuit, TrafficSignalSensorSummary, EnumFacing)}.
   * Computes a single direction's demand as {@code standard + adjustForFya(left,hasLeftFya) +
   * adjustForFya(right,hasRightFya)} where {@code hasLeftFya} / {@code hasRightFya} ask whether
   * any flashing-arrow signal on this circuit is at the queried direction. A {@code null}
   * resolver treats both as {@code false} (no FYA adjustment), returning the raw directional
   * sum.
   *
   * @since 1.0
   */
  public static int getEffectiveDirectionalDemand(Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalSensorSummary summary,
      EnumFacing direction) {
    int standard;
    int left;
    int right;
    switch (direction) {
      case EAST:  standard = summary.getStandardEast();  left = summary.getLeftEast();  right = summary.getRightEast();  break;
      case WEST:  standard = summary.getStandardWest();  left = summary.getLeftWest();  right = summary.getRightWest();  break;
      case NORTH: standard = summary.getStandardNorth(); left = summary.getLeftNorth(); right = summary.getRightNorth(); break;
      case SOUTH: standard = summary.getStandardSouth(); left = summary.getLeftSouth(); right = summary.getRightSouth(); break;
      default: return 0;
    }
    boolean hasLeftFya = false;
    if (facingResolver != null) {
      for (BlockPos signalPos : circuit.getFlashingLeftSignals()) {
        if (facingResolver.apply(signalPos) == direction) {
          hasLeftFya = true;
          break;
        }
      }
    }
    boolean hasRightFya = false;
    if (facingResolver != null) {
      for (BlockPos signalPos : circuit.getFlashingRightSignals()) {
        if (facingResolver.apply(signalPos) == direction) {
          hasRightFya = true;
          break;
        }
      }
    }
    return standard + adjustForFya(left, hasLeftFya) + adjustForFya(right, hasRightFya);
  }

  /**
   * Sets the on/off state of every "no turn" blankout sign in the circuit based on whether
   * the corresponding turn is permitted at the sign's facing direction in this phase.
   *
   * <p>A turn is permitted at a given direction when any of the circuit's signals on that
   * side at that facing is in either {@code GREEN} (protected) or {@code FYA} (permissive
   * flashing yellow) within this phase. Both indications legally allow a driver to make the
   * turn, so a "NO TURN" blankout sign at the same facing would directly contradict the
   * active signal indication. When neither protected nor permissive is shown for the
   * blankout's facing, the turn is forbidden and the sign is lit.</p>
   *
   * <p>The per-facing match matters in directional phases (ALL_EAST/WEST/NORTH/SOUTH) where
   * only matching-direction signals get green/FYA — a west-facing blankout must remain lit
   * during ALL_EAST even though east-facing left turns are green. In omnidirectional phases
   * (ALL_THROUGHS_*), all directions of a turn type share the same state, so per-facing and
   * facing-agnostic matching produce identical results.</p>
   *
   * <p>Must be called <i>after</i> the phase's vehicle-signal lists are populated for the
   * circuit, since the helper inspects {@link TrafficSignalPhase#getGreenSignals()} and
   * {@link TrafficSignalPhase#getFyaSignals()} to determine turn allowance. When
   * {@code world} is {@code null} (test path with no blankouts), all blankouts are emitted
   * to the walk list (sign visible) since no facing lookup is possible.</p>
   *
   * @param world   The world containing the blankout box tile entities (may be {@code null}
   *                in tests with no blankout signals configured).
   * @param circuit The circuit whose blankout signals to update.
   * @param phase   The phase being built; the helper reads its green/FYA assignments and
   *                writes the blankout signals into the walk/don't-walk lists.
   *
   * @since 1.0
   */
  static void addBlankoutSignalsToPhase(World world,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase phase) {
    addBlankoutSignalsToPhase(world, circuit, phase, false);
  }

  /**
   * As {@link #addBlankoutSignalsToPhase(World, TrafficSignalControllerCircuit,
   * TrafficSignalPhase)}, but able to illuminate the preempt-driven legends.
   *
   * @param preemptSignsLit whether an active preempt lights this circuit's No-U-Turn / Train
   *                        blankout signs. Those legends have no phase logic of their own: they are
   *                        dark unless a running preempt names their circuit.
   *
   * @since 2026.7
   */
  static void addBlankoutSignalsToPhase(World world,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase phase,
      boolean preemptSignsLit) {
    if (world == null) {
      // Match historical null-world behavior: every blankout goes to walk list (sign visible)
      // because we can't look up TE types or facings without a World.
      addBlankoutSignalsToPhase((Function<BlockPos, EnumFacing>) null,
          (Function<BlockPos, BlankoutBoxType>) null, circuit, phase, preemptSignsLit);
      return;
    }
    Function<BlockPos, EnumFacing> facingResolver = pos -> signalFacingOrNull(world, pos);
    // Cached: a plain getTileEntity loads the box's chunk, and phases are rebuilt every tick.
    Function<BlockPos, BlankoutBoxType> typeResolver = pos ->
        LinkedDeviceStateCache.tileValue(world, pos, "blankoutType",
            te -> te instanceof TileEntityBlankoutBox
                ? ((TileEntityBlankoutBox) te).getBlankoutType() : null);
    addBlankoutSignalsToPhase(facingResolver, typeResolver, circuit, phase, preemptSignsLit);
  }

  /**
   * Function-based overload of
   * {@link #addBlankoutSignalsToPhase(World, TrafficSignalControllerCircuit, TrafficSignalPhase)}.
   * Decouples the helper from {@link World} by accepting two resolvers: one for block-facing
   * lookups (used to determine each blankout sign's facing and to collect the per-direction
   * "turn allowed" set) and one for resolving each blankout's {@link BlankoutBoxType} (so the
   * helper can distinguish NO_LEFT_TURN from NO_RIGHT_TURN signs without instantiating a
   * {@link TileEntity}).
   *
   * <p>If either resolver is {@code null}, the helper conservatively keeps every blankout
   * visible (sign on / walk list) — matching the historical null-world fallback.</p>
   *
   * @param facingResolver Position-to-facing lookup for signal heads and the blankout signs
   *                       themselves; {@code null} disables per-facing matching.
   * @param typeResolver   Position-to-{@link BlankoutBoxType} lookup for blankout signs;
   *                       returns {@code null} for positions that aren't blankout boxes
   *                       (skipped). A {@code null} resolver disables type matching.
   * @param circuit        The circuit whose blankout signals to update.
   * @param phase          The phase being built; the helper reads its green/FYA assignments
   *                       and writes the blankout signals into the walk/don't-walk lists.
   *
   * @since 1.0
   */
  static void addBlankoutSignalsToPhase(Function<BlockPos, EnumFacing> facingResolver,
      Function<BlockPos, BlankoutBoxType> typeResolver,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase phase) {
    addBlankoutSignalsToPhase(facingResolver, typeResolver, circuit, phase, false);
  }

  /**
   * As {@link #addBlankoutSignalsToPhase(Function, Function, TrafficSignalControllerCircuit,
   * TrafficSignalPhase)}, with the preempt-driven legends' state.
   *
   * @param preemptSignsLit whether an active preempt lights this circuit's No-U-Turn / Train
   *                        signs; see {@link #addBlankoutSignalsToPhase(World,
   *                        TrafficSignalControllerCircuit, TrafficSignalPhase, boolean)}.
   *
   * @since 2026.7
   */
  static void addBlankoutSignalsToPhase(Function<BlockPos, EnumFacing> facingResolver,
      Function<BlockPos, BlankoutBoxType> typeResolver,
      TrafficSignalControllerCircuit circuit,
      TrafficSignalPhase phase,
      boolean preemptSignsLit) {
    EnumSet<EnumFacing> leftAllowedFacings =
        collectAllowedFacings(facingResolver, circuit.getLeftSignals(), phase.getGreenSignals(),
            circuit.getFlashingLeftSignals(), phase.getFyaSignals());
    EnumSet<EnumFacing> rightAllowedFacings =
        collectAllowedFacings(facingResolver, circuit.getRightSignals(), phase.getGreenSignals(),
            circuit.getFlashingRightSignals(), phase.getFyaSignals());

    List<BlockPos> onSignals = new ArrayList<>();
    List<BlockPos> offSignals = new ArrayList<>();
    List<BlockPos> flashSignals = new ArrayList<>();
    for (BlockPos pos : circuit.getNoTurnBlankoutSignals()) {
      BlankoutBoxType type =
          typeResolver != null && facingResolver != null ? typeResolver.apply(pos) : null;

      // Preempt-driven legends: no phase logic of their own, so they are dark unless a running
      // preempt lights this circuit's signs. The train legend flashes; No-U-Turn burns steady.
      if (type == BlankoutBoxType.TRAIN || type == BlankoutBoxType.NO_U_TURN) {
        if (!preemptSignsLit) {
          offSignals.add(pos);
        } else if (type == BlankoutBoxType.TRAIN) {
          flashSignals.add(pos);
        } else {
          onSignals.add(pos);
        }
        continue;
      }

      boolean turnOff = false;
      if (type != null) {
        EnumFacing boxFacing = facingResolver.apply(pos);
        if (boxFacing != null) {
          if (type == BlankoutBoxType.NO_RIGHT_TURN
              && rightAllowedFacings.contains(boxFacing)) {
            turnOff = true;
          } else if (type == BlankoutBoxType.NO_LEFT_TURN
              && leftAllowedFacings.contains(boxFacing)) {
            turnOff = true;
          }
        }
      }
      if (turnOff) {
        offSignals.add(pos);
      } else {
        onSignals.add(pos);
      }
    }
    phase.addWalkSignals(onSignals);
    phase.addDontWalkSignals(offSignals);
    phase.addYellowSignals(flashSignals);
  }

  /**
   * Function-based variant of {@code collectAllowedFacings}: builds the set of facings where a
   * turn is "allowed" using a position-to-facing resolver instead of a {@link World}. Returns
   * an empty set when the resolver is {@code null}.
   */
  private static EnumSet<EnumFacing> collectAllowedFacings(
      Function<BlockPos, EnumFacing> facingResolver,
      List<BlockPos> protectedSignals,
      List<BlockPos> greenSignals,
      List<BlockPos> permissiveSignals,
      List<BlockPos> fyaSignals) {
    EnumSet<EnumFacing> allowed = EnumSet.noneOf(EnumFacing.class);
    if (facingResolver == null) {
      return allowed;
    }
    for (BlockPos pos : protectedSignals) {
      if (greenSignals.contains(pos)) {
        EnumFacing facing = facingResolver.apply(pos);
        if (facing != null) allowed.add(facing);
      }
    }
    for (BlockPos pos : permissiveSignals) {
      if (fyaSignals.contains(pos)) {
        EnumFacing facing = facingResolver.apply(pos);
        if (facing != null) allowed.add(facing);
      }
    }
    return allowed;
  }

  /**
   * Reads the {@link BlockHorizontal#FACING} property from the block at {@code pos}, or
   * {@code null} if the block does not carry that property (defensive against malformed
   * states). A head whose chunk is unloaded keeps the facing it was last seen with: without one
   * its turn arrow would drop out of the phase being built, then come back, as the chunk
   * unloads and loads.
   */
  private static EnumFacing signalFacingOrNull(World world, BlockPos pos) {
    IBlockState state = LinkedDeviceStateCache.blockState(world, pos);
    if (state.getPropertyKeys().contains(BlockHorizontal.FACING)) {
      return state.getValue(BlockHorizontal.FACING);
    }
    return null;
  }

  public static boolean allCircuitsHaveSensors(TrafficSignalControllerCircuits circuits) {
    if (circuits.getCircuitCount() == 0) {
      return false;
    }
    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      if (circuits.getCircuit(i).getSensors().isEmpty()) {
        return false;
      }
    }
    return true;
  }

  /**
   * Validates that every sensor on every circuit faces the same direction as at least one signal
   * head linked to the same circuit. Returns a human-readable fault message describing the first
   * mismatch found, or {@code null} when all sensors align with their circuit's signal facings.
   *
   * <p>The per-direction FYA-vs-protected demand arbitration (see {@link #getEffectiveLeftDemand}
   * and {@link #getEffectiveRightDemand}) correlates each sensor's directional zone count with
   * FYA signals of matching {@code FACING}. A facing mismatch silently breaks that correlation —
   * single-vehicle FYA-clearance suppression no longer applies and every detection counts as
   * protected demand. This validator surfaces the misconfiguration as a controller fault so the
   * setup error gets attention instead of degrading silently.</p>
   *
   * <p>This check is intended for {@link TrafficSignalControllerMode#NORMAL} where the
   * facing-correlation invariant is load-bearing. Other modes (FLASH, MANUAL_OFF, etc.) don't
   * use sensor data the same way and should not be subject to this check.</p>
   *
   * <p>Circuits with no sensors or no signal facings are skipped — there's nothing to validate.
   * Sensors in unloaded chunks or with malformed states (no FACING property) are also skipped
   * without being read, since on the server {@link World#getBlockState} would load them.</p>
   *
   * <p>Convenience overload of {@link #validateSensorFacings(Function, TrafficSignalControllerCircuits)}
   * — wraps the {@code World} as a position-to-facing resolver. Production callers use this form
   * for ergonomic call-site syntax; tests use the function-based overload with a Map-backed
   * resolver to drive the validator without a Minecraft world.</p>
   *
   * @param world    The world containing the controller and devices.
   * @param circuits The configured circuits to validate.
   *
   * @return A fault message describing the first mismatch found, or {@code null} if every sensor
   *     facing matches a signal facing on the same circuit.
   *
   * @since 1.0
   */
  public static String validateSensorFacings(World world,
      TrafficSignalControllerCircuits circuits) {
    if (world == null) {
      return null;
    }
    return validateSensorFacings(pos -> signalFacingOrNull(world, pos), world::isBlockLoaded,
        circuits);
  }

  /**
   * Function-based overload of {@link #validateSensorFacings(World, TrafficSignalControllerCircuits)}.
   * The {@code facingResolver} returns the {@link EnumFacing} of the block at a given position,
   * or {@code null} if the position has no facing (unloaded chunk, missing FACING property,
   * unknown block). This signature decouples the validator from {@link World}, so tests can pass
   * a Map-backed resolver and exercise the full validation logic without instantiating a
   * Minecraft world.
   *
   * @param facingResolver A function that returns the facing of a block at a given position, or
   *                       {@code null} if unavailable. Returning {@code null} on missing FACING
   *                       is required — it tells the validator to skip that position rather than
   *                       fault on it.
   * @param circuits       The configured circuits to validate.
   *
   * @return A fault message describing the first mismatch found, or {@code null} if every sensor
   *     facing matches a signal facing on the same circuit (or inputs are null).
   *
   * @since 1.0
   */
  public static String validateSensorFacings(Function<BlockPos, EnumFacing> facingResolver,
      TrafficSignalControllerCircuits circuits) {
    return validateSensorFacings(facingResolver, pos -> true, circuits);
  }

  /**
   * {@link #validateSensorFacings(Function, TrafficSignalControllerCircuits)} that first skips
   * every circuit with a signal head or sensor whose chunk is not loaded.
   *
   * <p>An unloaded head resolves to a {@code null} facing and is left out of the circuit's
   * signal facings, exactly like a block with no facing. Judged that way, a circuit whose sensor
   * was loaded and whose matching head was not -- one standing at the edge of the loaded area, or
   * across a chunk border while the chunks around a player came and went -- faulted with "no
   * matching signal facing" although it had one, and the fault stayed until cleared by hand. A
   * circuit is only judged once all of it can be seen.</p>
   *
   * @param facingResolver the facing of a block, or {@code null} when it has none
   * @param isLoaded       whether a position's chunk is loaded
   * @param circuits       the configured circuits to validate
   *
   * @return a fault message for the first mismatch on a fully loaded circuit, or {@code null}
   *
   * @since 2026.10
   */
  public static String validateSensorFacings(Function<BlockPos, EnumFacing> facingResolver,
      Predicate<BlockPos> isLoaded, TrafficSignalControllerCircuits circuits) {
    if (facingResolver == null || isLoaded == null || circuits == null) {
      return null;
    }
    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      if (circuit.getSensors().isEmpty()) {
        continue;
      }
      if (!allLoaded(isLoaded, circuit.getSensors(), circuit.getThroughSignals(),
          circuit.getLeftSignals(), circuit.getRightSignals(), circuit.getFlashingLeftSignals(),
          circuit.getFlashingRightSignals(), circuit.getProtectedSignals(),
          circuit.getPedestrianBeaconSignals())) {
        continue;
      }

      EnumSet<EnumFacing> signalFacings = EnumSet.noneOf(EnumFacing.class);
      addSignalFacingsTo(facingResolver, circuit.getThroughSignals(), signalFacings);
      addSignalFacingsTo(facingResolver, circuit.getLeftSignals(), signalFacings);
      addSignalFacingsTo(facingResolver, circuit.getRightSignals(), signalFacings);
      addSignalFacingsTo(facingResolver, circuit.getFlashingLeftSignals(), signalFacings);
      addSignalFacingsTo(facingResolver, circuit.getFlashingRightSignals(), signalFacings);
      addSignalFacingsTo(facingResolver, circuit.getProtectedSignals(), signalFacings);
      addSignalFacingsTo(facingResolver, circuit.getPedestrianBeaconSignals(), signalFacings);

      if (signalFacings.isEmpty()) {
        continue;
      }

      List<Tuple<BlockPos, EnumFacing>> sensorFacings = new ArrayList<>();
      for (BlockPos sensorPos : circuit.getSensors()) {
        sensorFacings.add(new Tuple<>(sensorPos, facingResolver.apply(sensorPos)));
      }

      String mismatch = findCircuitSensorFacingMismatch(i + 1, signalFacings, sensorFacings);
      if (mismatch != null) {
        return mismatch;
      }
    }
    return null;
  }

  /**
   * Pure helper for {@link #validateSensorFacings}: given a circuit's signal facings and the
   * facing of each sensor on that circuit, returns a fault message for the first sensor whose
   * facing isn't present in the signal set, or {@code null} if all sensors align.
   *
   * <p>Sensors with a {@code null} facing (unloaded chunk, malformed state) are skipped — the
   * validator can't make a determination without the sensor's actual facing. An empty
   * {@code signalFacings} set yields {@code null}; a circuit with no signals has no facing
   * constraint to enforce.</p>
   *
   * @param circuitNumber The 1-based circuit number to include in the fault message.
   * @param signalFacings The set of facings present on signal heads linked to this circuit.
   * @param sensorFacings The (position, facing) pairs for each sensor on this circuit.
   *
   * @return A fault message for the first mismatch, or {@code null} if none.
   *
   * @since 1.0
   */
  static String findCircuitSensorFacingMismatch(int circuitNumber,
      EnumSet<EnumFacing> signalFacings,
      List<Tuple<BlockPos, EnumFacing>> sensorFacings) {
    if (signalFacings == null || signalFacings.isEmpty() || sensorFacings == null) {
      return null;
    }
    for (Tuple<BlockPos, EnumFacing> sensor : sensorFacings) {
      EnumFacing sensorFacing = sensor.getSecond();
      if (sensorFacing == null) {
        continue;
      }
      if (!signalFacings.contains(sensorFacing)) {
        return "Sensor at " + sensor.getFirst() + " (facing " + sensorFacing.getName()
            + ") on circuit " + circuitNumber
            + " has no matching signal facing on the same circuit";
      }
    }
    return null;
  }

  @SafeVarargs
  private static boolean allLoaded(Predicate<BlockPos> isLoaded, List<BlockPos>... lists) {
    for (List<BlockPos> list : lists) {
      for (BlockPos pos : list) {
        if (!isLoaded.test(pos)) {
          return false;
        }
      }
    }
    return true;
  }

  private static void addSignalFacingsTo(Function<BlockPos, EnumFacing> facingResolver,
      List<BlockPos> signals, EnumSet<EnumFacing> out) {
    for (BlockPos pos : signals) {
      EnumFacing facing = facingResolver.apply(pos);
      if (facing != null) {
        out.add(facing);
      }
    }
  }

}
