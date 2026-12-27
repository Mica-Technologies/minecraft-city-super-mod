package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityOverheightDetectionSensor;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalSensor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Tuple;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Utility class for ticking the traffic signal controller tile entity
 * ({@link com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalController}) in
 * supported {@link TrafficSignalControllerMode}s.
 *
 * @author Mica Technologies
 * @version 1.0
 * @since 2023.2.0
 */
public class TrafficSignalControllerTicker {

  /**
   * Handles the tick event for the traffic signal controller using a
   * {@link ControllerTickContext} to encapsulate all parameters. This delegates to the
   * multi-parameter {@link #tick(World, TrafficSignalControllerMode, TrafficSignalControllerMode,
   * TrafficSignalControllerCircuits, TrafficSignalControllerOverlaps, TrafficSignalPhases,
   * TrafficSignalPhase, long, long, boolean, boolean, long, long, long, long, long, long, long,
   * long, long, long, long, boolean)} method.
   *
   * @param ctx the {@link ControllerTickContext} containing all tick parameters
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase tick(ControllerTickContext ctx) {
    return tick(ctx.getWorld(), ctx.getConfiguredMode(), ctx.getOperatingMode(),
        ctx.getCircuits(), ctx.getOverlaps(), ctx.getCachedPhases(), ctx.getOriginalPhase(),
        ctx.getTimeSinceLastPhaseApplicabilityChange(), ctx.getTimeSinceLastPhaseChange(),
        ctx.isAlternatingFlash(), ctx.isOverlapPedestrianSignals(), ctx.getYellowTime(),
        ctx.getFlashDontWalkTime(), ctx.getAllRedTime(), ctx.getMinRequestableServiceTime(),
        ctx.getMaxRequestableServiceTime(), ctx.getMinGreenTime(), ctx.getMaxGreenTime(),
        ctx.getMinGreenTimeSecondary(), ctx.getMaxGreenTimeSecondary(),
        ctx.getDedicatedPedSignalTime(), ctx.getLeadPedestrianIntervalTime(),
        ctx.isAllRedFlash(), ctx.getRedAmberTime(), ctx.getGreenFlashTime());
  }

  /**
   * Handles the tick event for the traffic signal controller and passes the event to the
   * appropriate tick method based on the mode of the traffic signal controller.
   *
   * @param world                                 The world in which the traffic signal controller
   *                                              is located.
   * @param configuredMode                        The configured mode of the traffic signal
   *                                              controller.
   * @param operatingMode                         The operating mode of the traffic signal
   *                                              controller.
   * @param circuits                              The configured/connected circuits of the traffic
   *                                              signal controller.
   * @param overlaps                              The configured overlaps of the traffic signal
   *                                              controller.
   * @param cachedPhases                          The programmed phases of the traffic signal
   *                                              controller.
   * @param originalPhase                         The original (current) phase of the traffic signal
   *                                              controller.
   * @param timeSinceLastPhaseApplicabilityChange The time since the traffic signal controller last
   *                                              changed phase applicability.
   * @param timeSinceLastPhaseChange              The time since the traffic signal controller last
   *                                              changed phases.
   * @param alternatingFlash                      The alternating flash state of the traffic signal
   *                                              controller. This boolean value alternates between
   *                                              true and false each tick and is used to control
   *                                              the flashing of traffic signal devices.
   * @param overlapPedestrianSignals              The overlap pedestrian signals setting of the
   *                                              traffic signal controller. This boolean value is
   *                                              used to determine if the pedestrian signals of all
   *                                              other circuits should be overlapped when servicing
   *                                              a circuit.
   * @param yellowTime                            The yellow time for the traffic signal
   *                                              controller.
   * @param flashDontWalkTime                     The flashing don't walk time for the traffic
   *                                              signal controller.
   * @param allRedTime                            The all red time for the traffic signal
   *                                              controller.
   * @param minRequestableServiceTime             The minimum service time for the traffic signal
   *                                              controller when in requestable mode.
   * @param maxRequestableServiceTime             The maximum service time for the traffic signal
   *                                              controller when in requestable mode.
   * @param minGreenTime                          The minimum green time for the traffic signal
   *                                              controller when in normal mode.
   * @param maxGreenTime                          The maximum green time for the traffic signal
   *                                              controller when in normal mode.
   * @param minGreenTimeSecondary                 The secondary minimum green time for the traffic
   *                                              signal controller when in normal mode.
   * @param maxGreenTimeSecondary                 The secondary maximum green time for the traffic
   *                                              signal controller when in normal mode.
   * @param dedicatedPedSignalTime                The dedicated pedestrian signal time for the
   *                                              traffic signal controller when in normal mode.
   * @param leadPedestrianIntervalTime            The lead pedestrian interval time for the traffic
   *                                              signal controller when in normal mode. A value of
   *                                              zero disables the lead pedestrian interval.
   * @param allRedFlash                           Whether to use all-red flashing instead of
   *                                              yellow/red flashing when in flash mode.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase tick(World world,
      TrafficSignalControllerMode configuredMode,
      TrafficSignalControllerMode operatingMode,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      TrafficSignalPhases cachedPhases,
      TrafficSignalPhase originalPhase,
      long timeSinceLastPhaseApplicabilityChange,
      long timeSinceLastPhaseChange,
      boolean alternatingFlash,
      boolean overlapPedestrianSignals,
      long yellowTime,
      long flashDontWalkTime,
      long allRedTime,
      long minRequestableServiceTime,
      long maxRequestableServiceTime,
      long minGreenTime,
      long maxGreenTime,
      long minGreenTimeSecondary,
      long maxGreenTimeSecondary,
      long dedicatedPedSignalTime,
      long leadPedestrianIntervalTime,
      boolean allRedFlash,
      long redAmberTime,
      long greenFlashTime) {
    // Call appropriate tick method based on mode
    switch (operatingMode) {
      case FORCED_FAULT:
        return faultModeTick(cachedPhases, alternatingFlash);
      case MANUAL_OFF:
        return manualOffModeTick(cachedPhases, originalPhase);
      case REQUESTABLE:
        return requestableModeTick(world, circuits, cachedPhases, originalPhase,
            timeSinceLastPhaseApplicabilityChange, alternatingFlash, yellowTime,
            flashDontWalkTime, allRedTime, minRequestableServiceTime,
            maxRequestableServiceTime, minGreenTime);
      case RAMP_METER_FULL_TIME:
        return rampMeterFullTimeModeTick(world, circuits, cachedPhases, originalPhase);
      case RAMP_METER_PART_TIME:
        return rampMeterPartTimeModeTick(world, circuits, cachedPhases, originalPhase);
      case WRONG_WAY_DETECTION:
        // WWVDS is handled directly by the controller via wrongWayDetectionModeTick()
        // because it requires mutable tracking state not available in this parameter list.
        return null;
      case OVERHEIGHT_DETECTION:
        // Overheight detection is handled directly by the controller via
        // overheightDetectionModeTick() because it requires mutable hold timer state.
        return null;
      case NORMAL:
        return normalModeTick(world, circuits, overlaps, cachedPhases, originalPhase,
            timeSinceLastPhaseChange,
            overlapPedestrianSignals, yellowTime, flashDontWalkTime, allRedTime,
            minGreenTime, maxGreenTime, minGreenTimeSecondary, maxGreenTimeSecondary,
            dedicatedPedSignalTime, leadPedestrianIntervalTime, redAmberTime, greenFlashTime);
      case FLASH:
      default:
        return flashModeTick(configuredMode, cachedPhases, alternatingFlash, allRedFlash);
    }
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#FORCED_FAULT} mode.
   *
   * @param cachedPhases     The programmed phases of the traffic signal controller.
   * @param alternatingFlash The alternating flash state of the traffic signal controller. This
   *                         boolean value alternates between true and false each tick and is used
   *                         to control the flashing of traffic signal devices.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @implNote This method always returns the {@link TrafficSignalPhase} from
   *     {@code cachedPhases} index 0 or 1, depending on the value of {@code alternatingFlash}.
   * @since 1.0
   */
  public static TrafficSignalPhase faultModeTick(TrafficSignalPhases cachedPhases,
      boolean alternatingFlash) {
    // Return alternating fault phase (0 or 1) from cached phases
    return cachedPhases.getPhase(
        alternatingFlash ? TrafficSignalPhases.PHASE_INDEX_FAULT_1
            : TrafficSignalPhases.PHASE_INDEX_FAULT_2);
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#MANUAL_OFF} mode.
   *
   * @param cachedPhases  The programmed phases of the traffic signal controller.
   * @param originalPhase The original (current) phase of the traffic signal controller.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @implNote This method always returns 0, which is the index of the off phase.
   * @since 1.0
   */
  public static TrafficSignalPhase manualOffModeTick(TrafficSignalPhases cachedPhases,
      TrafficSignalPhase originalPhase) {
    // Return off phase if original phase is null (not already set), otherwise return null
    // (already set)
    return originalPhase == null ? cachedPhases.getPhase(TrafficSignalPhases.PHASE_INDEX_OFF)
        : null;
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#REQUESTABLE} mode.
   *
   * @param world                                 The world in which the traffic signal controller
   *                                              is located.
   * @param circuits                              The configured/connected circuits of the traffic
   *                                              signal controller.
   * @param cachedPhases                          The programmed phases of the traffic signal
   *                                              controller.
   * @param originalPhase                         The original (current) phase of the traffic signal
   *                                              controller.
   * @param timeSinceLastPhaseApplicabilityChange The time since the traffic signal controller last
   *                                              changed phase applicability.
   * @param alternatingFlash                      The alternating flash state of the traffic signal
   *                                              controller. This boolean value alternates between
   *                                              true and false each tick and is used to control
   *                                              the flashing of traffic signal devices.
   * @param yellowTime                            The yellow time for the traffic signal
   *                                              controller.
   * @param flashDontWalkTime                     The flashing don't walk time for the traffic
   *                                              signal controller.
   * @param allRedTime                            The all red time for the traffic signal
   *                                              controller.
   * @param minRequestableServiceTime             The minimum service time for the traffic signal
   *                                              controller when in requestable mode.
   * @param maxRequestableServiceTime             The maximum service time for the traffic signal
   *                                              controller when in requestable mode.
   * @param minGreenTime                          The minimum green time for the traffic signal
   *                                              controller when in normal mode.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase requestableModeTick(World world,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalPhases cachedPhases,
      TrafficSignalPhase originalPhase,
      long timeSinceLastPhaseApplicabilityChange,
      boolean alternatingFlash,
      long yellowTime,
      long flashDontWalkTime,
      long allRedTime,
      long minRequestableServiceTime,
      long maxRequestableServiceTime,
      long minGreenTime) {
    TrafficSignalPhaseApplicability current =
        originalPhase == null ? null : originalPhase.getApplicability();

    // Only what has to be read from the world is read here -- whether a button has been pressed,
    // whether the served street still has traffic waiting, and what kinds of device are linked
    // -- and only in the phases that act on it. The sequencing itself is pure, in
    // requestableNextPhaseIndex, so it can be tested without a world.
    boolean requestPending = false;
    if (current == TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN
        && timeSinceLastPhaseApplicabilityChange >= minGreenTime) {
      requestPending = circuits.getCircuits()
          .stream()
          .mapToInt(value -> value.getPedestrianAccessoriesRequestCount(world))
          .sum() > 0;
    }
    int serviceDemand = 0;
    if (current == TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN
        && timeSinceLastPhaseApplicabilityChange >= minRequestableServiceTime) {
      ArrayList<TrafficSignalControllerCircuit> circuitsList = circuits.getCircuits();
      for (int i = 1; i < circuitsList.size(); i++) {
        serviceDemand += circuitsList.get(i).getSensorsWaitingSummary(world).getStandardTotal();
      }
    }
    RequestableCircuitNeeds needs = null;
    if (requestPending
        || current == TrafficSignalPhaseApplicability.REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK
        || current == TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK) {
      needs = RequestableCircuitNeeds.of(world, circuits);
    }

    int nextIndex = requestableNextPhaseIndex(current, timeSinceLastPhaseApplicabilityChange,
        alternatingFlash, requestPending, serviceDemand, needs, yellowTime, flashDontWalkTime,
        allRedTime, minRequestableServiceTime, maxRequestableServiceTime, minGreenTime);
    if (nextIndex == REQUESTABLE_NO_CHANGE) {
      return null;
    }

    // Leaving the service green is what consumes the requests that called it
    if (current == TrafficSignalPhaseApplicability.REQUESTABLE_SERVICE_GREEN) {
      circuits.getCircuits().forEach(value -> value.resetPedestrianAccessoriesRequestCount(world));
    }
    return cachedPhases.getPhase(nextIndex);
  }

  /**
   * The value {@link #requestableNextPhaseIndex} returns when the phase should not change.
   *
   * @since 2026.9
   */
  static final int REQUESTABLE_NO_CHANGE = -1;

  /**
   * Decides the next requestable phase from the current one, the timers, and what the crossing
   * actually needs, with no world in sight.
   *
   * <p>The sequence is the one the mode has always run -- main street pedestrian clearance, HAWK
   * pre-flash, yellow, all-red, service, service pedestrian clearance, wig-wag, yellow, all-red --
   * but each step that clears a specific kind of device is taken only when such a device is
   * linked, per {@code needs}. The two pedestrian-clearance steps are the exception: the
   * "flashing don't walk + HAWK" phase is entered after every flashing don't walk whether or not
   * there is a HAWK, because it carries the last {@code yellowTime} of the clearance interval and
   * skipping it would cut the clearance short.</p>
   *
   * <p>With nothing on the main street but flash-on-call beacons and nothing on the served
   * circuits but pedestrian devices, this reduces to: request, serve, clear, return -- the beacons
   * coming on with the WALK and going off with the end of its clearance.</p>
   *
   * @param current                   the current phase's applicability, or {@code null} at start
   * @param timeInApplicability       ticks since the applicability last changed
   * @param alternatingFlash          the controller's flash alternator, for the wig-wag phases
   * @param requestPending            whether a request is waiting (only read in default green)
   * @param serviceDemand             vehicles waiting on the served circuits (only read in service
   *                                  green)
   * @param needs                     what is linked; only read where a step can be skipped, and
   *                                  may be {@code null} elsewhere
   * @param yellowTime                the yellow time
   * @param flashDontWalkTime         the flashing don't walk time
   * @param allRedTime                the all-red time
   * @param minRequestableServiceTime the minimum service green
   * @param maxRequestableServiceTime the maximum service green
   * @param minGreenTime              the minimum default green before a request is honoured
   *
   * @return the index of the next phase, or {@link #REQUESTABLE_NO_CHANGE}
   *
   * @since 2026.9
   */
  static int requestableNextPhaseIndex(TrafficSignalPhaseApplicability current,
      long timeInApplicability,
      boolean alternatingFlash,
      boolean requestPending,
      int serviceDemand,
      RequestableCircuitNeeds needs,
      long yellowTime,
      long flashDontWalkTime,
      long allRedTime,
      long minRequestableServiceTime,
      long maxRequestableServiceTime,
      long minGreenTime) {
    int defaultHawkFlash = alternatingFlash
        ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_1
        : TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK_2;
    int serviceHawkFlash = alternatingFlash
        ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_1
        : TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK_2;

    if (current == null) {
      return TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN;
    }
    switch (current) {
      case REQUESTABLE_DEFAULT_GREEN:
        if (timeInApplicability < minGreenTime || !requestPending) {
          return REQUESTABLE_NO_CHANGE;
        }
        if (needs.needsFlashDontWalk()) {
          return TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN_FLASH_DW;
        }
        if (needs.needsHawkPreflash()) {
          return defaultHawkFlash;
        }
        return needs.needsDefaultClearance()
            ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_YELLOW
            : TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN;

      case REQUESTABLE_DEFAULT_GREEN_FLASH_DW:
        // The HAWK phase finishes the clearance interval whether or not there is a HAWK
        return timeInApplicability >= (flashDontWalkTime - yellowTime)
            ? defaultHawkFlash : REQUESTABLE_NO_CHANGE;

      case REQUESTABLE_DEFAULT_GREEN_FLASH_DW_HAWK:
        if (timeInApplicability >= yellowTime) {
          return needs.needsDefaultClearance()
              ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_YELLOW
              : TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN;
        }
        return defaultHawkFlash;

      case REQUESTABLE_DEFAULT_YELLOW:
        return timeInApplicability >= yellowTime
            ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_RED : REQUESTABLE_NO_CHANGE;

      case REQUESTABLE_DEFAULT_RED:
        return timeInApplicability >= allRedTime
            ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN : REQUESTABLE_NO_CHANGE;

      case REQUESTABLE_SERVICE_GREEN:
        if (timeInApplicability < minRequestableServiceTime) {
          return REQUESTABLE_NO_CHANGE;
        }
        return (timeInApplicability >= maxRequestableServiceTime || serviceDemand == 0)
            ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_GREEN_FLASH_DW
            : REQUESTABLE_NO_CHANGE;

      case REQUESTABLE_SERVICE_GREEN_FLASH_DW:
        return timeInApplicability >= (flashDontWalkTime - yellowTime)
            ? serviceHawkFlash : REQUESTABLE_NO_CHANGE;

      case REQUESTABLE_SERVICE_GREEN_FLASH_DW_HAWK:
        if (timeInApplicability >= yellowTime) {
          return needs.needsServiceClearance()
              ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_YELLOW
              : TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN;
        }
        return serviceHawkFlash;

      case REQUESTABLE_SERVICE_YELLOW:
        return timeInApplicability >= yellowTime
            ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_SERVICE_RED : REQUESTABLE_NO_CHANGE;

      case REQUESTABLE_SERVICE_RED:
        return timeInApplicability >= allRedTime
            ? TrafficSignalPhases.PHASE_INDEX_REQUESTABLE_DEFAULT_GREEN : REQUESTABLE_NO_CHANGE;

      default:
        return REQUESTABLE_NO_CHANGE;
    }
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#RAMP_METER_FULL_TIME} mode.
   *
   * @param world         The world in which the traffic signal controller is located.
   * @param circuits      The configured/connected circuits of the traffic signal controller.
   * @param cachedPhases  The programmed phases of the traffic signal controller.
   * @param originalPhase The original (current) phase of the traffic signal controller.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase rampMeterFullTimeModeTick(World world,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalPhases cachedPhases,
      TrafficSignalPhase originalPhase) {
    // Create variable to store next phase (null phase indicates no change)
    TrafficSignalPhase nextPhase = null;

    // If original phase is null, switch to all red phase
    if (originalPhase == null) {
      nextPhase = cachedPhases.getPhase(TrafficSignalPhases.PHASE_INDEX_ALL_RED);
    }
    // If currently in green ramp meter phase, switch to all red phase
    else if (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.RAMP_METER_GREEN) {
      nextPhase = cachedPhases.getPhase(TrafficSignalPhases.PHASE_INDEX_ALL_RED);
    }
    // Otherwise, switch to green ramp meter phase
    else {
      nextPhase = new TrafficSignalPhase(TrafficSignalPhase.CIRCUIT_NOT_APPLICABLE, null,
          TrafficSignalPhaseApplicability.RAMP_METER_GREEN);
      for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
        // Turn circuit vehicle signals green if there are vehicles waiting
        if (circuit.getSensorsWaitingSummary(world).getStandardTotal() > 0) {
          nextPhase.addOffSignals(circuit.getFlashingLeftSignals());
          nextPhase.addOffSignals(circuit.getFlashingRightSignals());
          nextPhase.addGreenSignals(circuit.getLeftSignals());
          nextPhase.addGreenSignals(circuit.getRightSignals());
          nextPhase.addGreenSignals(circuit.getThroughSignals());
          nextPhase.addOffSignals(circuit.getProtectedSignals());
          nextPhase.addYellowSignals(circuit.getBeaconSignals());
          nextPhase.addOffSignals(circuit.getPedestrianBeaconSignals());
          nextPhase.addDontWalkSignals(circuit.getPedestrianSignals());
          nextPhase.addDontWalkSignals(circuit.getPedestrianAccessorySignals());
        }
        // Keep circuit signals red if there are no vehicles waiting
        else {
          boolean pedestrianSignalsWalk = false;
          TrafficSignalControllerTickerUtilities.addCircuitToPhaseAllRed(circuit, nextPhase,
              pedestrianSignalsWalk);
        }
      }
    }

    // Beacons should flash continuously while the ramp meter is active
    nextPhase = overrideBeaconsToYellow(nextPhase, circuits);

    // Return next phase (null phase indicates no change)
    return nextPhase;
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#RAMP_METER_PART_TIME} mode.
   *
   * @param world         The world in which the traffic signal controller is located.
   * @param circuits      The configured/connected circuits of the traffic signal controller.
   * @param cachedPhases  The programmed phases of the traffic signal controller.
   * @param originalPhase The original (current) phase of the traffic signal controller.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase rampMeterPartTimeModeTick(World world,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalPhases cachedPhases,
      TrafficSignalPhase originalPhase) {
    // Create variable to store next phase (null phase indicates no change)
    TrafficSignalPhase nextPhase = null;

    // Check if it is currently nighttime
    boolean isNight = !world.isDaytime();

    // If nighttime, operate using part time mode tick (metering disabled)
    if (isNight) {
      // If original phase is null or not set to meter disabled, switch to meter disabled phase
      if (originalPhase == null ||
          originalPhase.getApplicability() != TrafficSignalPhaseApplicability.RAMP_METER_DISABLED) {
        nextPhase = cachedPhases.getPhase(TrafficSignalPhases.PHASE_INDEX_RAMP_METER_DISABLED);
      }
    }
    // If not nighttime, operate using full time mode tick (metering enabled)
    else {
      // If original phase is not null and set to ramp meter disabled phase, set to ramp meter
      // starting phase
      if (originalPhase != null &&
          originalPhase.getApplicability() == TrafficSignalPhaseApplicability.RAMP_METER_DISABLED) {
        nextPhase = cachedPhases.getPhase(TrafficSignalPhases.PHASE_INDEX_RAMP_METER_STARTING);
      }
      // Otherwise pass directly to full time mode tick
      else {
        nextPhase = rampMeterFullTimeModeTick(world, circuits, cachedPhases, originalPhase);
      }
    }

    // Return next phase (null phase indicates no change)
    return nextPhase;
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @param world                    The world in which the traffic signal controller is located.
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param overlaps                 The configured overlaps of the traffic signal controller.
   * @param cachedPhases             The programmed phases of the traffic signal controller.
   * @param originalPhase            The original (current) phase of the traffic signal controller.
   * @param timeSinceLastPhaseChange The time since the traffic signal controller last changed
   *                                 phases.
   * @param overlapPedestrianSignals The overlap pedestrian signals setting of the traffic signal
   *                                 controller. This boolean value is used to determine if the
   *                                 pedestrian signals of all other circuits should be overlapped
   *                                 when servicing a circuit.
   * @param yellowTime               The yellow time for the traffic signal controller.
   * @param flashDontWalkTime        The flashing don't walk time for the traffic signal
   *                                 controller.
   * @param allRedTime               The all red time for the traffic signal controller.
   * @param minGreenTime             The minimum green time for the traffic signal controller when
   *                                 in normal mode.
   * @param maxGreenTime             The maximum green time for the traffic signal controller when
   *                                 in normal mode.
   * @param minGreenTimeSecondary    The secondary minimum green time for the traffic signal
   *                                 controller when in normal mode.
   * @param maxGreenTimeSecondary    The secondary maximum green time for the traffic signal
   *                                 controller when in normal mode.
   * @param dedicatedPedSignalTime       The dedicated pedestrian signal time for the traffic
   *                                     signal controller when in normal mode.
   * @param leadPedestrianIntervalTime   The lead pedestrian interval time for the traffic signal
   *                                     controller when in normal mode. A value of zero disables
   *                                     the lead pedestrian interval.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase normalModeTick(World world,
      TrafficSignalControllerCircuits circuits,
      TrafficSignalControllerOverlaps overlaps,
      TrafficSignalPhases cachedPhases,
      TrafficSignalPhase originalPhase,
      long timeSinceLastPhaseChange,
      boolean overlapPedestrianSignals,
      long yellowTime,
      long flashDontWalkTime,
      long allRedTime,
      long minGreenTime,
      long maxGreenTime,
      long minGreenTimeSecondary,
      long maxGreenTimeSecondary,
      long dedicatedPedSignalTime,
      long leadPedestrianIntervalTime,
      long redAmberTime,
      long greenFlashTime) {
    // Create variable to store next phase (null phase indicates no change)
    TrafficSignalPhase nextPhase = null;

    // If original phase is null, switch to all red phase
    if (originalPhase == null) {
      nextPhase = cachedPhases.getPhase(TrafficSignalPhases.PHASE_INDEX_ALL_RED);
    }
    // If original phase is all red, change to initial green phase (or LPI if applicable)
    else if (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.ALL_RED &&
        timeSinceLastPhaseChange >= allRedTime) {
      // Change to initial green phase (on circuit 1)
      TrafficSignalPhase greenPhase =
          TrafficSignalControllerTickerUtilities.getDefaultPhaseForCircuitNumber(circuits,
              overlaps, 1,
              overlapPedestrianSignals, world);

      // Insert LPI phase if applicable (originating from ALL_RED, so no signals are green)
      nextPhase = TrafficSignalControllerTickerUtilities.maybeWrapWithLpi(originalPhase,
          greenPhase, overlapPedestrianSignals, leadPedestrianIntervalTime,
          TrafficSignalControllerTickerUtilities.blankoutSigns(circuits));
    }
    // If original phase is lead pedestrian interval, and LPI time is up, change to the upcoming
    // green phase
    else if (originalPhase.getApplicability()
        == TrafficSignalPhaseApplicability.LEAD_PEDESTRIAN_INTERVAL &&
        timeSinceLastPhaseChange >= leadPedestrianIntervalTime) {
      nextPhase = originalPhase.getUpcomingPhase();
    }
    // If original phase is red+amber, change to the green it leads into once its time is up. The
    // phase is never treated as a green: it has no min or max of its own.
    else if (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.RED_AMBER) {
      if (timeSinceLastPhaseChange >= redAmberTime) {
        nextPhase = originalPhase.getUpcomingPhase();
      }
    }
    // If original phase is the green flash, change to the yellow it leads into once its time is
    // up. The decision to end the green was made before the flash and is not revisited.
    else if (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.GREEN_FLASH) {
      if (timeSinceLastPhaseChange >= greenFlashTime) {
        nextPhase = originalPhase.getUpcomingPhase();
      }
    }
    // If original phase is flashing don't walk transitioning and FDW time is complete,
    // re-check demand before proceeding. At this point ped clearance has fully completed
    // but vehicle signals are still green — ideal checkpoint for ped recycle. If the
    // demand that triggered the transition is gone, recycle peds back to walk and resume
    // the current circuit's green phase with no vehicle signal disruption.
    else if (originalPhase.getApplicability()
        == TrafficSignalPhaseApplicability.FLASH_DONT_WALK_TRANSITIONING &&
        timeSinceLastPhaseChange >= flashDontWalkTime) {
      // Re-check demand at FDW completion
      boolean allSensored =
          TrafficSignalControllerTickerUtilities.allCircuitsHaveSensors(circuits);
      boolean recycleToGreen = false;

      if (allSensored) {
        int activeCircuit = originalPhase.getCircuit();
        Tuple<Integer, TrafficSignalPhaseApplicability> currentDemand =
            TrafficSignalControllerTickerUtilities.getUpcomingPhasePriorityIndicator(world,
                circuits, overlapPedestrianSignals);

        if (currentDemand == null) {
          // No demand anywhere — recycle peds to walk, stay green
          recycleToGreen = true;
        } else if (activeCircuit > 0 && currentDemand.getFirst() == activeCircuit) {
          // Demand is for the same circuit — only recycle if it's omnidirectional
          // through-type demand. Directional demand (ALL_EAST etc.) serves a different
          // signal arrangement than the default phase and must not be recycled.
          // Left turn or pedestrian demand on the same circuit requires its own phase,
          // so we must proceed to yellow transition for those.
          // Not while a car waits on another circuit: demand ties go to the circuit already
          // running, so a car there would recycle a change made for that car, as at max green,
          // and the waiting lefts were never served (#292).
          recycleToGreen =
              TrafficSignalControllerTickerUtilities.isOmnidirectionalThroughType(
                  currentDemand.getSecond())
                  && !otherCircuitHasDemand(world, circuits, activeCircuit);
        }
      }

      if (recycleToGreen) {
        // Recycle: return to the active circuit's default phase (restores walk signals).
        // But first verify the rebuilt phase doesn't change any vehicle signals — if the
        // FYA/green-arrow decision has changed (e.g., left-turn vehicles cleared during
        // FDW), we must proceed to yellow transition to provide proper clearance.
        int activeCircuit = originalPhase.getCircuit();
        TrafficSignalPhase rebuiltPhase =
            TrafficSignalControllerTickerUtilities.getDefaultPhaseForCircuitNumber(
                circuits, overlaps, activeCircuit > 0 ? activeCircuit : 1,
                overlapPedestrianSignals, world);
        if (!servesAnyVehicle(rebuiltPhase)) {
          // A circuit of left heads alone has a default that turns no vehicle head green: no
          // phase to recycle to. Carry on to the phase this clearance was started for (#289).
          recycleToGreen = false;
        } else if (!TrafficSignalControllerTickerUtilities.hasVehicleSignalConflict(
            originalPhase, rebuiltPhase)) {
          // The rebuilt phase may end a WALK this clearance left running (a turn arrow that came
          // up meanwhile crosses it): that one gets its own flashing don't walk first.
          nextPhase = TrafficSignalControllerTickerUtilities
              .getFlashDontWalkTransitionPhaseForUpcoming(originalPhase, rebuiltPhase,
                  TrafficSignalControllerTickerUtilities.blankoutSigns(circuits));
          if (nextPhase == null) {
            nextPhase = rebuiltPhase;
          }
        } else {
          // Vehicle signals changed (e.g., green arrow ↔ FYA flip). Transition to the
          // rebuilt phase for the SAME circuit so through signals that are green in both
          // phases stay green — only the signals that actually changed get clearance.
          nextPhase = TrafficSignalControllerTickerUtilities.getYellowTransitionPhaseForUpcoming(
              originalPhase, rebuiltPhase);
          recycleToGreen = false;
        }
      }
      if (!recycleToGreen) {
        // Demand still present on another circuit — proceed to yellow transition.
        // Only build the transition if the conflict path above didn't already set it.
        if (nextPhase == null) {
          nextPhase = TrafficSignalControllerTickerUtilities.getYellowTransitionPhaseForUpcoming(
              originalPhase,
              originalPhase.getUpcomingPhase());
        }
      }
    }
    // If original phase is yellow transitioning to red, and yellow time is up, change to red
    // transition phase
    else if (
        originalPhase.getApplicability() == TrafficSignalPhaseApplicability.YELLOW_TRANSITIONING &&
            timeSinceLastPhaseChange >= yellowTime) {
      // Change to red transition phase
      nextPhase = TrafficSignalControllerTickerUtilities.getRedTransitionPhaseForUpcoming(
          originalPhase,
          originalPhase.getUpcomingPhase());
    }
    // If original phase is red transitioning to upcoming, and all red time is up, re-check
    // demand and change to the most appropriate green phase (or LPI if applicable).
    // This is the ped recycle point: if demand that triggered the transition is now gone
    // (e.g., vehicle turned right on red, pedestrian walked away), redirect to the
    // appropriate circuit instead of blindly going to the stored upcoming phase.
    else if (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.RED_TRANSITIONING
        &&
        timeSinceLastPhaseChange >= allRedTime) {
      // Re-check current demand to decide which circuit to serve
      TrafficSignalPhase upcomingGreenPhase = originalPhase.getUpcomingPhase();
      int activeCircuit = originalPhase.getCircuit();
      boolean allSensored =
          TrafficSignalControllerTickerUtilities.allCircuitsHaveSensors(circuits);

      if (allSensored && upcomingGreenPhase != null) {
        Tuple<Integer, TrafficSignalPhaseApplicability> currentDemand =
            TrafficSignalControllerTickerUtilities.getUpcomingPhasePriorityIndicator(world,
                circuits, overlapPedestrianSignals);

        if (currentDemand == null) {
          // No demand anywhere — go back to the original circuit's default phase, unless that
          // phase turns no vehicle head green (a circuit of left heads alone), which would rest
          // the junction on red for every vehicle; then keep the phase the clearance was built
          // for (#289)
          TrafficSignalPhase originalDefault = TrafficSignalControllerTickerUtilities
              .getDefaultPhaseForCircuitNumber(circuits, overlaps,
                  activeCircuit > 0 ? activeCircuit : 1, overlapPedestrianSignals, world);
          if (servesAnyVehicle(originalDefault)) {
            upcomingGreenPhase = originalDefault;
          }
        } else if (activeCircuit > 0 && currentDemand.getFirst() == activeCircuit) {
          // Demand is for the original circuit — only redirect to default if it's
          // omnidirectional through-type demand. Directional demand (ALL_EAST etc.)
          // requires its own phase and should not be redirected to the default.
          // Left turn demand on the same circuit should proceed to the stored
          // upcoming phase (which is the left turn phase). Nor while a car waits on another
          // circuit, for the reason given at the flashing don't walk recycle above (#292).
          if (TrafficSignalControllerTickerUtilities.isOmnidirectionalThroughType(
              currentDemand.getSecond())
              && !otherCircuitHasDemand(world, circuits, activeCircuit)) {
            upcomingGreenPhase = TrafficSignalControllerTickerUtilities
                .getDefaultPhaseForCircuitNumber(circuits, overlaps, activeCircuit,
                    overlapPedestrianSignals, world);
          }
        }
        // If demand is still for another circuit, keep the stored upcoming phase
      }

      // The stored upcoming phase is clearance-safe by construction (the yellow and red
      // transitions were built against it). A redirected phase is not guaranteed to be — e.g. an
      // FYA head kept flashing through the clearance because the stored phase was on its own
      // circuit would drop straight to red if the redirect lands on another circuit. Never
      // apply such a redirect; fall back to the stored phase and let the next cycle re-decide.
      // The same goes for a WALK the clearance kept lit and the redirect would cut off.
      TrafficSignalPhase storedUpcoming = originalPhase.getUpcomingPhase();
      java.util.Set<BlockPos> signs =
          TrafficSignalControllerTickerUtilities.blankoutSigns(circuits);
      if (storedUpcoming != null && upcomingGreenPhase != storedUpcoming
          && (TrafficSignalControllerTickerUtilities.findSkippedClearance(originalPhase,
              upcomingGreenPhase, circuits) != null
              || TrafficSignalControllerTickerUtilities.cutsWalk(originalPhase,
              upcomingGreenPhase, signs))) {
        upcomingGreenPhase = storedUpcoming;
      }

      // Insert LPI phase if applicable (originating phase preserves signals that stay green)
      nextPhase = TrafficSignalControllerTickerUtilities.maybeWrapWithLpi(originalPhase,
          upcomingGreenPhase, overlapPedestrianSignals, leadPedestrianIntervalTime, signs);

    }
    // If original phase is green, get corresponding min/max green times and check for phase change
    else if (originalPhase.getApplicability() != TrafficSignalPhaseApplicability.FLASH_DONT_WALK_TRANSITIONING
        && originalPhase.getApplicability() != TrafficSignalPhaseApplicability.YELLOW_TRANSITIONING
        && originalPhase.getApplicability() != TrafficSignalPhaseApplicability.RED_TRANSITIONING
        && originalPhase.getApplicability() != TrafficSignalPhaseApplicability.LEAD_PEDESTRIAN_INTERVAL
        && originalPhase.getApplicability() != TrafficSignalPhaseApplicability.ALL_RED) {
      // Get corresponding min/max green times
      long phaseMinGreenTimeMs = minGreenTimeSecondary;
      long phaseMaxGreenTimeMs = maxGreenTimeSecondary;

      // Special case time for pedestrian signals
      if (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.PEDESTRIAN) {
        phaseMinGreenTimeMs = dedicatedPedSignalTime;
        phaseMaxGreenTimeMs = dedicatedPedSignalTime;
      }
      // Special case time for primary circuit (1) default/throughs
      else if (originalPhase.getCircuit() == 1 &&
          (originalPhase.getApplicability() == TrafficSignalPhaseApplicability.ALL_THROUGHS_RIGHTS
              ||
              originalPhase.getApplicability() ==
                  TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTED_RIGHTS ||
              originalPhase.getApplicability() ==
                  TrafficSignalPhaseApplicability.ALL_THROUGHS_PROTECTEDS)) {
        phaseMinGreenTimeMs = minGreenTime;
        phaseMaxGreenTimeMs = maxGreenTime;
      }

      // Green flash: the flash is the last part of the green, so the decision to end it comes
      // that much sooner and a phase that maxes out still turns yellow when it always did. A
      // dedicated pedestrian phase has no vehicle green to flash.
      if (greenFlashTime > 0
          && originalPhase.getApplicability() != TrafficSignalPhaseApplicability.PEDESTRIAN) {
        phaseMinGreenTimeMs = Math.max(0L, phaseMinGreenTimeMs - greenFlashTime);
        phaseMaxGreenTimeMs = Math.max(0L, phaseMaxGreenTimeMs - greenFlashTime);
      }

      // If min green time is up, check for phase change
      if (timeSinceLastPhaseChange >= phaseMinGreenTimeMs) {
        // Check if max green time is met
        boolean maxGreenTimeMet = (timeSinceLastPhaseChange >= phaseMaxGreenTimeMs);

        // Get the next phase priority indicator (tells us what should be next based on traffic
        // counts)
        Tuple<Integer, TrafficSignalPhaseApplicability> currentPhasePriorityIndicator
            = originalPhase.getPriorityIndicator();
        Tuple<Integer, TrafficSignalPhaseApplicability> upcomingPhasePriorityIndicator
            = TrafficSignalControllerTickerUtilities.getUpcomingPhasePriorityIndicator(world,
            circuits,
            overlapPedestrianSignals);

        // Vehicle phase recall / max recall: when all circuits have sensors and no demand
        // exists on any other circuit, hold the current circuit's green phase indefinitely
        // — even past max green time. This prevents unnecessary red cycling when no one is
        // waiting, matching real-world actuated controller behavior. Pedestrians stay in
        // walk state since no FDW transition is triggered. As soon as conflicting demand
        // appears on another circuit, normal phase change logic resumes immediately.
        // Phase recall only applies when demand is for the same circuit AND the same type
        // of movement (through variants). Left turn demand on the same circuit should still
        // trigger a phase change to serve the left turn.
        boolean allSensored =
            TrafficSignalControllerTickerUtilities.allCircuitsHaveSensors(circuits);
        boolean phaseRecall = false;
        // Whether the running green serves one movement (protected lefts, or one direction) rather
        // than the circuit's throughs. Such a phase is held only while its own demand lasts.
        boolean turnSpecific = originalPhase.getApplicability()
            == TrafficSignalPhaseApplicability.ALL_LEFTS
            || TrafficSignalControllerTickerUtilities.isDirectionalPhase(
            originalPhase.getApplicability());
        // Create variable to store upcoming phase
        TrafficSignalPhase upcomingPhase = null;
        if (allSensored) {
          if (upcomingPhasePriorityIndicator == null
              && restsOnPrimaryWithNoDemand(originalPhase, turnSpecific)) {
            // No demand anywhere, and the movement this phase served has gone (or it serves
            // none, as a circuit of left heads alone has for a default): rest on the primary
            // circuit's throughs rather than hold a turn arrow, or all red, for no one (#289).
            // The dedicated pedestrian phase too: held as a recall, the all-walk never ended
            // once its pedestrians had gone, with every vehicle head red.
            TrafficSignalPhase rest =
                TrafficSignalControllerTickerUtilities.getDefaultPhaseForCircuitNumber(
                    circuits, overlaps, 1, overlapPedestrianSignals, world);
            if (servesAnyVehicle(rest)
                && !rest.getGreenSignals().equals(originalPhase.getGreenSignals())) {
              upcomingPhase = rest;
            } else {
              phaseRecall = true; // circuit 1 has nothing better to rest on
            }
          } else if (upcomingPhasePriorityIndicator == null) {
            // No demand anywhere — hold green (max recall)
            phaseRecall = true;
          } else if (originalPhase.getCircuit() > 0 &&
              upcomingPhasePriorityIndicator.getFirst() == originalPhase.getCircuit()) {
            // Demand is for the same circuit — recall only if the demand and current phase
            // are in the same movement category (e.g., both through-type, or both left turn).
            // This allows extended recall for any phase type while ensuring mismatched demand
            // (e.g., through demand during a left turn phase) triggers a phase change.
            phaseRecall = TrafficSignalControllerTickerUtilities.isSamePhaseCategory(
                upcomingPhasePriorityIndicator.getSecond(),
                originalPhase.getApplicability());
            // Once max green is up, a car waiting on another circuit ends the
            // recall even when this circuit's demand ranks first. Demand ties go to the circuit
            // already running, so a car standing in a left bay held its arrow for as long as it
            // stood there while the side street waited behind it (#289).
            if (phaseRecall && maxGreenTimeMet
                && otherCircuitHasDemand(world, circuits, originalPhase.getCircuit())) {
              phaseRecall = false;
              // Serve that car. The ranking still puts this circuit first, so the change below
              // used to fall to the next circuit's default phase, which on a circuit of left heads
              // alone turns nothing green: the arrows were never served again and this circuit
              // came straight back (#292).
              Tuple<Integer, TrafficSignalPhaseApplicability> elsewhere =
                  TrafficSignalControllerTickerUtilities.getUpcomingPhasePriorityIndicator(world,
                      circuits, overlapPedestrianSignals, originalPhase.getCircuit());
              if (elsewhere != null) {
                upcomingPhasePriorityIndicator = elsewhere;
              }
            }
          }
        }

        // Phase recall is active — same circuit, same category. But the signal
        // arrangement might have changed (e.g., greenRightTurn flipped because
        // vehicles entered/left the right turn detection zone). Rebuild the phase being
        // held and check for vehicle signal differences. A turn or directional phase is
        // rebuilt as itself: rebuilding the circuit's default (its throughs) turned a held
        // left arrow into the through phase, which on a circuit of left heads alone shows
        // no vehicle green at all, and the demand then called the arrow back, alternating
        // the two for as long as a car sat in the bay and serving nothing else (#289).
        if (phaseRecall && originalPhase.getCircuit() > 0) {
          TrafficSignalPhase rebuiltPhase = turnSpecific
              ? TrafficSignalControllerTickerUtilities.getUpcomingPhaseForPriorityIndicator(
                  world, circuits, overlaps,
                  new Tuple<>(originalPhase.getCircuit(), originalPhase.getApplicability()),
                  overlapPedestrianSignals)
              : TrafficSignalControllerTickerUtilities.getDefaultPhaseForCircuitNumber(
                  circuits, overlaps, originalPhase.getCircuit(),
                  overlapPedestrianSignals, world);
          if (TrafficSignalControllerTickerUtilities.hasVehicleSignalConflict(
              originalPhase, rebuiltPhase)) {
            upcomingPhase = rebuiltPhase;
          } else if (!rebuiltPhase.getGreenSignals().equals(originalPhase.getGreenSignals()) ||
              !rebuiltPhase.getOffSignals().equals(originalPhase.getOffSignals()) ||
              !rebuiltPhase.getFyaSignals().equals(originalPhase.getFyaSignals())) {
            // A turn arrow that has come up ends the WALK it crosses, which needs its flashing
            // don't walk first; the change is then made at the end of that interval.
            if (TrafficSignalControllerTickerUtilities.cutsWalk(originalPhase, rebuiltPhase,
                TrafficSignalControllerTickerUtilities.blankoutSigns(circuits))) {
              upcomingPhase = rebuiltPhase;
            } else {
              nextPhase = rebuiltPhase;
            }
          }
        }

        // If phase recall is not active (and no rest phase was chosen above), check for phase
        // change
        if (!phaseRecall && upcomingPhase == null) {
          // If the current phase priority indicator is different than the upcoming phase priority
          // indicator, then we need to change phases
          if (upcomingPhasePriorityIndicator != null &&
              (currentPhasePriorityIndicator.getFirst().intValue() !=
                  upcomingPhasePriorityIndicator.getFirst().intValue() ||
                  currentPhasePriorityIndicator.getSecond() !=
                      upcomingPhasePriorityIndicator.getSecond())) {
            upcomingPhase =
                TrafficSignalControllerTickerUtilities.getUpcomingPhaseForPriorityIndicator(
                    world,
                    circuits,
                    overlaps,
                    upcomingPhasePriorityIndicator,
                    overlapPedestrianSignals);
          }
          // If max green time is met (and priority indicators are the same), then we need to
          // change phases to the next circuit default phase
          else if (maxGreenTimeMet) {
            // Get next circuit number
            int nextCircuitNumber = 1;
            if (originalPhase.getCircuit() >= 0
                && originalPhase.getCircuit() < circuits.getCircuitCount()) {
              nextCircuitNumber = originalPhase.getCircuit() + 1;
            }

            // Get next circuit default phase to set as upcoming phase
            upcomingPhase = TrafficSignalControllerTickerUtilities.getDefaultPhaseForCircuitNumber(
                circuits,
                overlaps,
                nextCircuitNumber,
                overlapPedestrianSignals, world);
          }
        }

        // Build next phase if an upcoming phase was generated
        if (upcomingPhase != null) {
          // Get next phase (flash don't walk transition unless null, otherwise yellow transition)
          nextPhase =
              TrafficSignalControllerTickerUtilities.getFlashDontWalkTransitionPhaseForUpcoming(
                  originalPhase, upcomingPhase,
                  TrafficSignalControllerTickerUtilities.blankoutSigns(circuits));
          if (nextPhase == null) {
            nextPhase = TrafficSignalControllerTickerUtilities.getYellowTransitionPhaseForUpcoming(
                originalPhase, upcomingPhase);
          }
        }

      }
    }

    // Red+amber: a green that turns vehicle heads green that were not already green goes in behind
    // a red+amber interval, so its green timers start when the green does. Never wraps the
    // release of a red+amber interval, which would hold the green off for ever.
    nextPhase = TrafficSignalControllerTickerUtilities.maybeWrapWithRedAmber(originalPhase,
        nextPhase, redAmberTime);

    // Green flash: a yellow that takes vehicle heads off green goes in behind a green flash.
    // Never wraps the release of a green flash, which would hold the yellow off for ever.
    nextPhase = TrafficSignalControllerTickerUtilities.maybeWrapWithGreenFlash(originalPhase,
        nextPhase, greenFlashTime);

    // Apply overlaps to transition phases so overlap targets get yellow/red clearance
    // matching their source signals (green phases already have overlaps applied)
    if (nextPhase != null && (
        nextPhase.getApplicability() == TrafficSignalPhaseApplicability.FLASH_DONT_WALK_TRANSITIONING
            || nextPhase.getApplicability() == TrafficSignalPhaseApplicability.YELLOW_TRANSITIONING
            || nextPhase.getApplicability() == TrafficSignalPhaseApplicability.RED_TRANSITIONING)) {
      TrafficSignalControllerTickerUtilities.getTransitionPhaseWithOverlapsApplied(
          nextPhase, overlaps);
    }

    // Beacon advance warning: override per-circuit beacons based on whether their
    // circuit's through signals are green in this phase. Beacons on circuits where
    // through signals are NOT green should flash yellow. This handles transition phases
    // where the generic phase builders may not preserve beacon state correctly.
    if (nextPhase != null) {
      boolean needsCopy = false;
      for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
        if (circuit.getBeaconSignals().isEmpty()) continue;
        boolean throughIsGreen = false;
        for (BlockPos tp : circuit.getThroughSignals()) {
          if (nextPhase.getGreenSignals().contains(tp)) {
            throughIsGreen = true;
            break;
          }
        }
        for (BlockPos bp : circuit.getBeaconSignals()) {
          boolean beaconShouldBeYellow = !throughIsGreen;
          boolean beaconIsYellow = nextPhase.getYellowSignals().contains(bp);
          boolean beaconIsOff = nextPhase.getOffSignals().contains(bp);
          if (beaconShouldBeYellow && !beaconIsYellow) { needsCopy = true; break; }
          if (!beaconShouldBeYellow && !beaconIsOff) { needsCopy = true; break; }
        }
        if (needsCopy) break;
      }
      if (needsCopy) {
        TrafficSignalPhase overridden = new TrafficSignalPhase(
            nextPhase.getCircuit(), nextPhase.getUpcomingPhase(), nextPhase.getApplicability());
        overridden.addOffSignals(nextPhase.getOffSignals());
        overridden.addGreenSignals(nextPhase.getGreenSignals());
        overridden.addYellowSignals(nextPhase.getYellowSignals());
        overridden.addRedSignals(nextPhase.getRedSignals());
        overridden.addFyaSignals(nextPhase.getFyaSignals());
        overridden.addRedAmberSignals(nextPhase.getRedAmberSignals());
        overridden.addFlashingGreenSignals(nextPhase.getFlashingGreenSignals());
        overridden.addWalkSignals(nextPhase.getWalkSignals());
        overridden.addDontWalkSignals(nextPhase.getDontWalkSignals());
        overridden.addFlashDontWalkSignals(nextPhase.getFlashDontWalkSignals());
        for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
          if (circuit.getBeaconSignals().isEmpty()) continue;
          boolean throughIsGreen = false;
          for (BlockPos tp : circuit.getThroughSignals()) {
            if (nextPhase.getGreenSignals().contains(tp)) {
              throughIsGreen = true;
              break;
            }
          }
          overridden.removeSignals(circuit.getBeaconSignals());
          if (throughIsGreen) {
            overridden.addOffSignals(circuit.getBeaconSignals());
          } else {
            overridden.addYellowSignals(circuit.getBeaconSignals());
          }
        }
        nextPhase = overridden;
      }
    }

    // Return next phase (null phase indicates no change)
    return nextPhase;
  }

  /**
   * Whether any circuit other than {@code circuitNumber} (1-based) has a vehicle on one of its
   * sensors. Pedestrian requests are left out: they already rank as demand of their own, and a
   * button pressed while its walk shows keeps its count, which would end recalls for nothing.
   */
  private static boolean otherCircuitHasDemand(World world,
      TrafficSignalControllerCircuits circuits, int circuitNumber) {
    for (int i = 1; i <= circuits.getCircuitCount(); i++) {
      if (i == circuitNumber) {
        continue;
      }
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i - 1);
      TrafficSignalSensorSummary summary = circuit.getSensorsWaitingSummary(world);
      if (summary.getStandardTotal() + summary.getLeftTotal() + summary.getRightTotal()
          + summary.getProtectedTotal() > 0) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether a phase gives any vehicle head a green, a flashing yellow arrow or a flashing green.
   * A circuit of left heads alone has a default (through) phase that does none of these; NORMAL
   * never rests on or recycles to such a phase (#289).
   */
  /**
   * Whether a green, once nothing is calling anywhere, should give way to the primary circuit's
   * throughs rather than be held as a recall: a turn or directional phase, a phase that turns no
   * vehicle head green, and always the dedicated pedestrian phase (circuit -1). The pedestrian
   * phase serves no vehicle and belongs to no circuit, so the rest test used to skip it and the
   * recall held the all-walk for good.
   */
  static boolean restsOnPrimaryWithNoDemand(TrafficSignalPhase phase, boolean turnSpecific) {
    if (phase == null) {
      return false;
    }
    if (phase.getApplicability() == TrafficSignalPhaseApplicability.PEDESTRIAN) {
      return true;
    }
    return phase.getCircuit() > 0 && (turnSpecific || !servesAnyVehicle(phase));
  }

  private static boolean servesAnyVehicle(TrafficSignalPhase phase) {
    return phase != null && (!phase.getGreenSignals().isEmpty()
        || !phase.getFyaSignals().isEmpty() || !phase.getFlashingGreenSignals().isEmpty());
  }

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#FLASH} mode.
   *
   * @param configuredMode   The configured mode of the traffic signal controller.
   * @param cachedPhases     The programmed phases of the traffic signal controller.
   * @param alternatingFlash The alternating flash state of the traffic signal controller. This
   *                         boolean value alternates between true and false each tick and is used
   *                         to control the flashing of traffic signal devices.
   *
   * @return The next phase to use for the traffic signal controller. If null is returned, then the
   *     phase is not changed.
   *
   * @implNote This method always returns the {@link TrafficSignalPhase} from
   *     {@code cachedPhases} index 0 or 1, depending on the value of {@code alternatingFlash}.
   * @since 1.0
   */
  public static TrafficSignalPhase flashModeTick(TrafficSignalControllerMode configuredMode,
      TrafficSignalPhases cachedPhases,
      boolean alternatingFlash,
      boolean allRedFlash) {
    TrafficSignalPhase flashPhase;

    // If configured mode is ramp meter, return ramp meter specific alternating flash phase from
    // cached phases
    if (configuredMode == TrafficSignalControllerMode.RAMP_METER_FULL_TIME ||
        configuredMode == TrafficSignalControllerMode.RAMP_METER_PART_TIME) {
      flashPhase = cachedPhases.getPhase(alternatingFlash ?
          TrafficSignalPhases.PHASE_INDEX_RAMP_METER_FLASH_1 :
          TrafficSignalPhases.PHASE_INDEX_RAMP_METER_FLASH_2);
    }
    // If all red flash is enabled, use fault phases (all-red alternating) instead of standard
    // yellow/red flash
    else if (allRedFlash) {
      flashPhase = cachedPhases.getPhase(alternatingFlash ?
          TrafficSignalPhases.PHASE_INDEX_FAULT_1 :
          TrafficSignalPhases.PHASE_INDEX_FAULT_2);
    }
    // Otherwise, return standard alternating flash phase from cached phases
    else {
      flashPhase = cachedPhases.getPhase(alternatingFlash ?
          TrafficSignalPhases.PHASE_INDEX_FLASH_1 :
          TrafficSignalPhases.PHASE_INDEX_FLASH_2);
    }

    return flashPhase;
  }

  /**
   * The hold time in ticks for wrong way detection beacons after the last approach detection.
   * 30 seconds = 600 ticks.
   *
   * @since 1.0
   */
  public static final long WWVDS_BEACON_HOLD_TIME = 600L;

  /**
   * The minimum cumulative approach distance (in blocks) an entity must travel toward a sensor
   * before it is considered a confirmed wrong-way approach. This prevents brief pass-throughs
   * (e.g. flying past the zone) from triggering the beacons.
   *
   * @since 1.0
   */
  public static final double WWVDS_APPROACH_THRESHOLD = 3.0;

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#WRONG_WAY_DETECTION} mode. This mode polls linked sensors
   * rapidly and tracks entity movement to detect wrong-way approaches. When an entity in a sensor's
   * main detection zone is moving closer to the sensor block, it is considered a wrong-way
   * approach. Each circuit operates independently — beacons on a circuit are activated only when
   * that circuit's sensors detect an approach. Multiple sensors per circuit are supported (e.g. for
   * curved roads with multiple detection layers), and a detection on any sensor in the circuit
   * triggers that circuit's beacons. Each sensor follows an entity by its own distance only, so
   * a vehicle handed from one sensor's zone to the next, right way, is not taken for one that
   * jumped closer. Beacons flash yellow for {@link #WWVDS_BEACON_HOLD_TIME} ticks after the last
   * detection before turning off.
   *
   * @param world                    The world in which the traffic signal controller is located.
   * @param circuits                 The configured/connected circuits of the traffic signal
   *                                 controller.
   * @param entityDistances          Mutable map of sensor position to (entity ID to last known
   *                                 distance to that sensor). Updated in place each tick.
   * @param entityApproachTotals     Mutable map of sensor position to (entity ID to cumulative
   *                                 approach distance in blocks). An entity must accumulate at
   *                                 least {@link #WWVDS_APPROACH_THRESHOLD} blocks of approach
   *                                 before triggering. Cleared for an entity when it leaves the
   *                                 zone or moves away.
   * @param circuitHoldTimers        Mutable map of circuit index to the world time of the last
   *                                 wrong-way detection. Updated in place when an approach is
   *                                 detected.
   * @param worldTime                The current total world time in ticks.
   *
   * @return The next phase to apply. Always returns a non-null phase.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase wrongWayDetectionModeTick(
      World world,
      TrafficSignalControllerCircuits circuits,
      Map<BlockPos, Map<Integer, Double>> entityDistances,
      Map<BlockPos, Map<Integer, Double>> entityApproachTotals,
      Map<Integer, Long> circuitHoldTimers,
      long worldTime) {

    // Built afresh, so entities that left a zone and sensors that were unlinked drop out
    Map<BlockPos, Map<Integer, Double>> newDistances = new HashMap<>();
    Map<BlockPos, Map<Integer, Double>> newApproachTotals = new HashMap<>();

    // First pass: scan all circuits, track entity distances, determine which circuits are active
    boolean anyCircuitActive = false;
    boolean[] circuitActive = new boolean[circuits.getCircuitCount()];

    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      boolean approachDetected = false;


      // Scan ALL sensors in this circuit (supports multiple sensors for curved roads, etc.)
      for (BlockPos sensorPos : circuit.getSensors()) {
        if (!world.isBlockLoaded(sensorPos)) {
          continue; // never load a sensor's chunk to poll it
        }
        TileEntity te = world.getTileEntity(sensorPos);
        if (te instanceof TileEntityTrafficSignalSensor) {
          TileEntityTrafficSignalSensor sensor = (TileEntityTrafficSignalSensor) te;
          List<Tuple<Integer, Vec3d>> entities = sensor.scanEntitiesWithPositions();

          Vec3d sensorVec = new Vec3d(
              sensorPos.getX() + 0.5, sensorPos.getY() + 0.5, sensorPos.getZ() + 0.5);

          Map<Integer, Double> distances = new HashMap<>();
          for (Tuple<Integer, Vec3d> entityData : entities) {
            distances.put(entityData.getFirst(), entityData.getSecond().distanceTo(sensorVec));
          }
          Map<Integer, Double> totals = accumulateApproach(
              entityDistances.getOrDefault(sensorPos, java.util.Collections.emptyMap()),
              entityApproachTotals.getOrDefault(sensorPos, java.util.Collections.emptyMap()),
              distances);
          for (double total : totals.values()) {
            // Only trigger once cumulative approach exceeds threshold
            approachDetected |= total >= WWVDS_APPROACH_THRESHOLD;
          }
          newDistances.put(sensorPos, distances);
          newApproachTotals.put(sensorPos, totals);
        }
      }

      // Update hold timer if approach was detected
      if (approachDetected) {
        circuitHoldTimers.put(i, worldTime);
      }

      // Check if this circuit is still within the hold period
      Long lastDetectionTime = circuitHoldTimers.get(i);
      circuitActive[i] =
          lastDetectionTime != null && (worldTime - lastDetectionTime) < WWVDS_BEACON_HOLD_TIME;
      if (circuitActive[i]) {
        anyCircuitActive = true;
      }
    }

    entityDistances.clear();
    entityDistances.putAll(newDistances);
    entityApproachTotals.clear();
    entityApproachTotals.putAll(newApproachTotals);

    // Second pass: build the phase based on detection results
    TrafficSignalPhaseApplicability applicability = anyCircuitActive
        ? TrafficSignalPhaseApplicability.WRONG_WAY_ACTIVE
        : TrafficSignalPhaseApplicability.WRONG_WAY_IDLE;

    TrafficSignalPhase nextPhase = new TrafficSignalPhase(
        TrafficSignalPhase.CIRCUIT_NOT_APPLICABLE, null, applicability);

    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);

      if (circuitActive[i]) {
        // Beacons stay on (yellow) — the beacon renderer handles flash logic internally
        nextPhase.addYellowSignals(circuit.getBeaconSignals());
      } else {
        // Beacons off when no active detection on this circuit
        nextPhase.addOffSignals(circuit.getBeaconSignals());
      }

      // All non-beacon signals are turned off in WWVDS mode
      addAllButBeaconsOff(nextPhase, circuit);
    }

    return nextPhase;
  }

  /**
   * One poll of one wrong-way sensor: how far each entity has come towards it without turning
   * back. An entity seen for the first time, or that moved away or stayed put, has no total.
   *
   * @param previousDistances each entity's distance to this sensor at the poll before
   * @param previousTotals    each entity's total at the poll before
   * @param distances         each entity's distance to this sensor now
   *
   * @return the totals now, in blocks, by entity id
   *
   * @since 2026.12
   */
  static Map<Integer, Double> accumulateApproach(Map<Integer, Double> previousDistances,
      Map<Integer, Double> previousTotals, Map<Integer, Double> distances) {
    Map<Integer, Double> totals = new HashMap<>();
    for (Map.Entry<Integer, Double> entry : distances.entrySet()) {
      Double previous = previousDistances.get(entry.getKey());
      if (previous != null && previous > entry.getValue()) {
        totals.put(entry.getKey(), previousTotals.getOrDefault(entry.getKey(), 0.0)
            + previous - entry.getValue());
      }
    }
    return totals;
  }

  /** Puts every head and sign of a circuit except its beacons in a phase as dark. */
  private static void addAllButBeaconsOff(TrafficSignalPhase phase,
      TrafficSignalControllerCircuit circuit) {
    phase.addOffSignals(circuit.getThroughSignals());
    phase.addOffSignals(circuit.getLeftSignals());
    phase.addOffSignals(circuit.getRightSignals());
    phase.addOffSignals(circuit.getFlashingLeftSignals());
    phase.addOffSignals(circuit.getFlashingRightSignals());
    phase.addOffSignals(circuit.getProtectedSignals());
    phase.addOffSignals(circuit.getPedestrianSignals());
    phase.addOffSignals(circuit.getPedestrianBeaconSignals());
    phase.addOffSignals(circuit.getPedestrianAccessorySignals());
    phase.addOffSignals(circuit.getNoTurnBlankoutSignals());
    phase.addOffSignals(circuit.getQueueJumpSignals());
  }

  /**
   * The hold time in ticks for overheight detection beacons after the last detection.
   * 30 seconds = 600 ticks.
   *
   * @since 1.0
   */
  public static final long OVERHEIGHT_BEACON_HOLD_TIME = 600L;

  /**
   * Handles the tick event for the traffic signal controller in
   * {@link TrafficSignalControllerMode#OVERHEIGHT_DETECTION} mode. This mode polls linked
   * overheight detection sensors and activates beacons on circuits where an overheight entity is
   * detected in the sensor pair's detection zone. Each circuit operates independently. Multiple
   * sensor pairs per circuit are supported. Beacons stay on (yellow) for
   * {@link #OVERHEIGHT_BEACON_HOLD_TIME} ticks after the last detection. Entity detection is
   * mod-agnostic — any entity with a bounding box height exceeding
   * {@link TileEntityOverheightDetectionSensor#MIN_ENTITY_HEIGHT} is detected, including modded
   * vehicles from Immersive Vehicles/MTS.
   *
   * @param world             The world in which the traffic signal controller is located.
   * @param circuits          The configured/connected circuits of the traffic signal controller.
   * @param circuitHoldTimers Mutable map of circuit index to the world time of the last overheight
   *                          detection. Updated in place when a detection occurs.
   * @param worldTime         The current total world time in ticks.
   *
   * @return The next phase to apply. Always returns a non-null phase.
   *
   * @since 1.0
   */
  public static TrafficSignalPhase overheightDetectionModeTick(
      World world,
      TrafficSignalControllerCircuits circuits,
      Map<Integer, Long> circuitHoldTimers,
      long worldTime) {

    // First pass: scan all circuits for overheight detections
    boolean anyCircuitActive = false;
    boolean[] circuitActive = new boolean[circuits.getCircuitCount()];

    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      boolean detected = false;

      // Scan ALL sensors in this circuit (supports multiple sensor pairs per circuit)
      for (BlockPos sensorPos : circuit.getSensors()) {
        if (!world.isBlockLoaded(sensorPos)) {
          continue; // never load a sensor's chunk to poll it
        }
        TileEntity te = world.getTileEntity(sensorPos);
        if (te instanceof TileEntityOverheightDetectionSensor) {
          TileEntityOverheightDetectionSensor sensor =
              (TileEntityOverheightDetectionSensor) te;
          if (sensor.isPaired() && sensor.scanForOverheightEntities() > 0) {
            detected = true;
            break;
          }
        }
      }

      // Update hold timer if detection occurred
      if (detected) {
        circuitHoldTimers.put(i, worldTime);
      }

      // Check if this circuit is still within the hold period
      Long lastDetectionTime = circuitHoldTimers.get(i);
      circuitActive[i] =
          lastDetectionTime != null && (worldTime - lastDetectionTime) < OVERHEIGHT_BEACON_HOLD_TIME;
      if (circuitActive[i]) {
        anyCircuitActive = true;
      }
    }

    // Second pass: build the phase based on detection results
    TrafficSignalPhaseApplicability applicability = anyCircuitActive
        ? TrafficSignalPhaseApplicability.OVERHEIGHT_ACTIVE
        : TrafficSignalPhaseApplicability.OVERHEIGHT_IDLE;

    TrafficSignalPhase nextPhase = new TrafficSignalPhase(
        TrafficSignalPhase.CIRCUIT_NOT_APPLICABLE, null, applicability);

    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);

      if (circuitActive[i]) {
        // Beacons stay on (yellow) — the beacon renderer handles flash logic internally
        nextPhase.addYellowSignals(circuit.getBeaconSignals());
      } else {
        // Beacons off when no active detection on this circuit
        nextPhase.addOffSignals(circuit.getBeaconSignals());
      }

      // All non-beacon signals are turned off in overheight detection mode
      addAllButBeaconsOff(nextPhase, circuit);
    }

    return nextPhase;
  }

  /**
   * Returns a copy of the given phase with all beacon signals overridden to yellow.
   * If all beacons are already yellow, returns the original phase unchanged (avoids
   * unnecessary copy). Creates a fresh phase to avoid mutating cached phases.
   */
  private static TrafficSignalPhase overrideBeaconsToYellow(
      TrafficSignalPhase phase, TrafficSignalControllerCircuits circuits) {
    if (phase == null) return null;
    boolean needsOverride = false;
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      for (BlockPos bp : circuit.getBeaconSignals()) {
        if (!phase.getYellowSignals().contains(bp)) {
          needsOverride = true;
          break;
        }
      }
      if (needsOverride) break;
    }
    if (!needsOverride) return phase;

    TrafficSignalPhase overridden = new TrafficSignalPhase(
        phase.getCircuit(), phase.getUpcomingPhase(), phase.getApplicability());
    overridden.addOffSignals(phase.getOffSignals());
    overridden.addGreenSignals(phase.getGreenSignals());
    overridden.addYellowSignals(phase.getYellowSignals());
    overridden.addRedSignals(phase.getRedSignals());
    overridden.addFyaSignals(phase.getFyaSignals());
    overridden.addRedAmberSignals(phase.getRedAmberSignals());
    overridden.addFlashingGreenSignals(phase.getFlashingGreenSignals());
    overridden.addWalkSignals(phase.getWalkSignals());
    overridden.addDontWalkSignals(phase.getDontWalkSignals());
    overridden.addFlashDontWalkSignals(phase.getFlashDontWalkSignals());
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      overridden.removeSignals(circuit.getBeaconSignals());
      overridden.addYellowSignals(circuit.getBeaconSignals());
    }
    return overridden;
  }
}
