package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficaccessories.BlockPreemptBeacon;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficBeacon;
import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal.SIGNAL_SIDE;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AdvancedPlanJson;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.PreviousFormatTrafficSignalCircuit;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerCircuit;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerCircuits;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerMode;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerNBTKeys;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerOverlaps;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.ControllerTickContext;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerTicker;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerTickerUtilities;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPhase;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPhaseApplicability;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPhases;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalCoordinationPlan;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPatternSelect;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalProgrammedPhasePlan;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalStartupFlash;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalProgrammedPhase;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalProgrammedOverlap;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalOverlapType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPhaseMovement;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalFlashOverride;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalRecallMode;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPreempt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPreemptType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalCoordinationMode;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.tileentity.TileEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tile entity for the traffic signal controller block.
 *
 * @author Mica Technologies
 * @version 2.0
 */
public class TileEntityTrafficSignalController extends AbstractTickableTileEntity {

  private static final Logger LOGGER =
      LogManager.getLogger(TileEntityTrafficSignalController.class);

  // region: Instance Fields

  /**
   * The current mode of the traffic signal controller.
   *
   * @since 2.0
   */
  private TrafficSignalControllerMode mode = TrafficSignalControllerMode.FLASH;

  /**
   * The current operating mode of the traffic signal controller.
   *
   * @since 2.0
   */
  private TrafficSignalControllerMode operatingMode = mode;

  /**
   * Boolean indicating whether the traffic signal controller is currently paused.
   *
   * @since 2.0
   */
  private boolean paused = false;

  /**
   * When true, the controller has lost power (and flash fallback is disabled) and is periodically
   * retrying {@code powerOffAllSignals} to catch signals in chunks that were unloaded during the
   * initial power-off attempt.
   *
   * @since 2.0
   */
  private boolean powerLossOff = false;

  /**
   * Tick rate used while retrying power-off commands (15 seconds = 300 game ticks).
   */
  private static final long POWER_OFF_RETRY_TICK_RATE = 300L;

  /**
   * The world tick the start-up flash runs until, 0 when there is none. Set when the cabinet's
   * power returns (see {@link #onPowerRestored()}); while it is ahead of the clock the operating
   * mode is FLASH. Saved, so a world that is closed mid-flash comes back still flashing and
   * leaves flash the proper way, rather than reloading into a flash phase that NORMAL mode was
   * never going to move on from.
   *
   * @see TrafficSignalStartupFlash
   * @since 2026.9
   */
  private long startupFlashUntilTick = 0L;

  /**
   * Set as the operating mode leaves flash for NORMAL or ADVANCED, and read by the next tick:
   * steady operation begins on the main street's green (MUTCD 4D.31) instead of wherever the
   * mode's own cold start would have begun. Not saved: a reload in the one tick it lives for
   * falls back to the ordinary cold start, which is safe.
   *
   * @see TrafficSignalStartupFlash#resumesOnPrimaryGreen
   * @since 2026.9
   */
  private boolean resumeOnPrimaryGreen = false;

  /** Set while {@link #setOperatingMode} resets the controller, which is not a restart. */
  private transient boolean changingOperatingMode = false;

  /** Set while {@link #applyConfigBatch} collects edits; the resets they ask for are held here. */
  private transient boolean inConfigBatch = false;
  private transient boolean batchNeedsReset = false;
  private transient boolean batchRegeneratesPhaseCache = false;
  private transient boolean batchForcesTick = false;

  /**
   * The list of circuits for the traffic signal controller.
   *
   * @since 2.0
   */
  private TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

  /**
   * The overlaps for the traffic signal controller.
   *
   * @since 2.0
   */
  private TrafficSignalControllerOverlaps overlaps = new TrafficSignalControllerOverlaps();

  /**
   * The ADVANCED (NEMA ring-and-barrier) programmed phase plan, or {@code null} when the controller
   * has never been configured for advanced operation. Lazily created via
   * {@link #getOrCreateProgrammedPhasePlan()}; only persisted to NBT when non-null, so ordinary
   * controllers carry no extra data.
   *
   * @since 2026.6
   */
  private TrafficSignalProgrammedPhasePlan programmedPhasePlan = null;

  /**
   * Transient runtime state machine for ADVANCED (NEMA ring-and-barrier) operation. Rebuilt on
   * demand (and on chunk load / controller reset); not persisted itself, but a summary of the
   * stage it serves is ({@link #savedServedState}), which a chunk load adopts so the street shows
   * no change ({@link #takeOverAfterChunkLoad()}).
   *
   * @since 2026.6
   */
  private transient RingBarrierState advancedRuntime = null;

  /**
   * The ring stage read back from NBT with the phase on display, until a chunk load takes it up
   * ({@link #takeOverAfterChunkLoad()}). Written back as it was if the controller is saved again
   * before its first tick.
   */
  private transient RingBarrierState.ServedState savedServedState = null;

  /**
   * Whether the engine was just built to adopt the saved ring stage, so its first output still
   * has to be checked against the phase on display before it is kept.
   */
  private transient boolean verifyAdoption = false;

  /** How often the linked pattern select switches are read, in ticks. */
  private static final long PATTERN_SWITCH_POLL_INTERVAL_TICKS = 20L;

  /** The most pattern select switches one controller keeps. */
  private static final int MAX_PATTERN_SWITCHES = 8;

  /**
   * The pattern select switches linked to this controller
   * ({@link BlockTrafficSignalPatternSwitch}). While any of them is on, the ADVANCED plan's switch
   * pattern is the wanted one.
   *
   * @since 2026.11
   */
  private final List<BlockPos> patternSwitches = new ArrayList<>();

  /** Whether a linked pattern select switch was on at the last look. */
  private boolean patternSwitchOn = false;

  /** World tick of the last look at the switches; negative forces one. */
  private transient long patternSwitchPollTick = -1L;

  /**
   * The coordination pattern the ADVANCED engine is running, or negative when it is not known
   * (not ADVANCED, or not ticked yet). Synced so the panel can show it.
   */
  private int runningPatternSlot = -1;

  /**
   * The circuit whose preemption beacons were last lit (-1: none), so they are written only on a
   * change. MIN_VALUE forces the next write, after a link or unlink.
   */
  private transient int litPreemptCircuit = Integer.MIN_VALUE;

  /** Whether the preempt last shown on the beacons was an emergency vehicle's. */
  private transient boolean litPreemptEmergency = false;

  /**
   * Signals the current phase could not be written to because their chunk was unloaded. A head
   * in an unloaded chunk misses the phase change and, once its chunk loads, would keep showing
   * whatever it showed when it was unloaded (possibly a green that conflicts with what the
   * controller now runs) until the next change reached it (issue #288). Each tick the ones that
   * have loaded since are written with the current phase and dropped from the set.
   */
  private final transient java.util.Set<BlockPos> staleSignals = new java.util.HashSet<>();

  /** Preemption beacons skipped as unloaded the last time the beacons were written. */
  private transient boolean staleIndicators = false;

  /**
   * Whether {@link #staleSignals} has been filled since this tile entity was loaded. The set is
   * not saved, so on the first tick after a load the persisted phase is written once to every
   * loaded head (a no-op for one already showing it) and the unloaded ones are recorded.
   */
  private transient boolean staleSignalsSeeded = false;

  /**
   * The list of cached phases for the traffic signal controller.
   *
   * @since 2.0
   */
  private TrafficSignalPhases cachedPhases = new TrafficSignalPhases(getWorld(), circuits);

  /**
   * The format of the phase-building rules in force. Bump it whenever {@link TrafficSignalPhases}
   * changes what it puts in a phase, so a controller saved under the old rules rebuilds its cache
   * on its first tick instead of running the old phases until something is relinked.
   *
   * <p>1: pedestrian beacons split into HAWK-style and flash-on-call in the requestable
   * phases.</p>
   *
   * <p>2: flash-on-call beacons held lit through both halves of the flash and fault flash
   * instead of being switched with the heads.</p>
   *
   * <p>3: queue jump heads listed, dark, in every phase.</p>
   *
   * @since 2026.9
   */
  private static final int CACHED_PHASES_FORMAT_CURRENT = 3;

  /**
   * The format the cached phases were built under, from NBT; {@code 0} for a controller saved
   * before the format was recorded.
   *
   * @since 2026.9
   */
  private int cachedPhasesFormat = CACHED_PHASES_FORMAT_CURRENT;

  /**
   * The time of the last phase change for the traffic signal controller.
   *
   * @since 2.0
   */
  private long lastPhaseChangeTime = -1;

  /**
   * The time of the last phase applicability change for the traffic signal controller.
   *
   * @since 2.0
   */
  private long lastPhaseApplicabilityChangeTime = -1;

  /**
   * The time of the last pedestrian phase for the traffic signal controller.
   *
   * @since 2.0
   */
  private long lastPedPhaseTime = -1;

  /**
   * The current phase for the traffic signal controller.
   *
   * @since 2.0
   */
  private TrafficSignalPhase currentPhase = null;

  /**
   * The current fault message for the traffic signal controller. This is used to display fault
   * messages to the user when the traffic signal controller is in fault mode.
   * <p>
   * If the traffic signal controller is not in fault mode, this will be an empty string.
   *
   * @since 2.0
   */
  private String currentFaultMessage = "";

  /**
   * Boolean indicating whether the traffic signal controller should fallback to flash mode at
   * night.
   *
   * @since 2.0
   */
  private boolean nightlyFallbackToFlashMode = false;

  /**
   * Boolean indicating whether the traffic signal controller should fallback to flash mode after a
   * power loss.
   *
   * @since 2.0
   */
  private boolean powerLossFallbackToFlashMode = false;

  /**
   * The overlap pedestrian signals setting for the traffic signal controller.
   *
   * @since 2.0
   */
  private boolean overlapPedestrianSignals = false;

  /**
   * The lead pedestrian interval time for the traffic signal controller. When greater than zero and
   * overlap pedestrian signals is enabled, pedestrian walk signals are displayed for this duration
   * before the concurrent vehicle phase begins. A value of zero disables the lead pedestrian
   * interval.
   *
   * @since 2.0
   */
  private long leadPedestrianIntervalTime = 0;

  /**
   * The red+amber time in ticks: how long vehicle heads about to turn green show red and amber
   * together first, the European indication. Zero, the default, turns it off, so a controller
   * runs the US sequence unless someone asks for this.
   *
   * @since 2026.10
   */
  private long redAmberTime = 0;

  /**
   * The green flash time in ticks: how much of the end of each green flashes before its yellow,
   * as in Mexico. The flash is taken out of the green, not added to it. Zero, the default, turns
   * it off.
   *
   * @since 2026.10
   */
  private long greenFlashTime = 0;

  /**
   * Boolean indicating whether the traffic signal controller should use all-red flashing instead
   * of yellow/red flashing when in flash mode (including nightly and power loss fallback flash).
   *
   * @since 2.0
   */
  private boolean allRedFlash = false;

  /**
   * The ramp meter night mode. Controls what part-time ramp meters do at night:
   * 0 = GREEN (metering disabled, signals show green/unrestricted)
   * 1 = FLASH (signals flash yellow/red, same as nightly flash)
   * 2 = OFF (signals turned off completely)
   */
  private int rampMeterNightMode = 0;

  /**
   * Transient tracking state for wrong way detection mode. Maps each sensor's position to a map
   * of entity ID to the entity's last known distance to that sensor.
   * Not persisted to NBT — resets on chunk load or mode change.
   *
   * @since 2.0
   */
  private transient Map<BlockPos, Map<Integer, Double>> wwvdsEntityDistances = new HashMap<>();

  /**
   * Transient cumulative approach distance tracking for wrong way detection mode. Maps each
   * sensor's position to a map of entity ID to the total distance (in blocks) that entity has
   * moved toward the sensor. Reset when the entity leaves the zone or moves away.
   * Not persisted to NBT.
   *
   * @since 2.0
   */
  private transient Map<BlockPos, Map<Integer, Double>> wwvdsEntityApproachTotals = new HashMap<>();

  /**
   * Transient hold timers for wrong way detection mode. Maps circuit index to the world time
   * (in ticks) of the last wrong-way approach detection on that circuit. Beacons remain active
   * until {@link TrafficSignalControllerTicker#WWVDS_BEACON_HOLD_TIME} ticks have elapsed since
   * the last detection. Not persisted to NBT.
   *
   * @since 2.0
   */
  private transient Map<Integer, Long> wwvdsCircuitHoldTimers = new HashMap<>();

  /**
   * Transient hold timers for overheight detection mode. Maps circuit index to the world time
   * (in ticks) of the last overheight detection on that circuit. Beacons remain active until
   * {@link TrafficSignalControllerTicker#OVERHEIGHT_BEACON_HOLD_TIME} ticks have elapsed since
   * the last detection. Not persisted to NBT.
   *
   * @since 2.0
   */
  private transient Map<Integer, Long> overheightCircuitHoldTimers = new HashMap<>();

  /**
   * How often, in world ticks, the configuration validators re-run even when nothing has
   * explicitly invalidated them. Both validators (sensor facing in NORMAL, programmed plan in
   * ADVANCED) walk every circuit and resolve a blockstate per linked device, so running them on
   * every tick is wasted work: their verdict can only change when the configuration changes,
   * and every configuration path routes through {@link #resetController(boolean, boolean)}.
   * <p>
   * The periodic re-run exists for the one case explicit invalidation cannot see: a player
   * breaking or replacing a linked device block, which never notifies the controller. Without it,
   * a setup broken that way would run unvalidated until the next configuration edit. With it, the
   * fault still appears on its own — just within ten seconds rather than within one.
   * </p>
   *
   * @since 2026.8
   */
  private static final long CONFIG_VALIDATION_REVALIDATE_INTERVAL_TICKS = 200L;

  /**
   * Whether the cached sensor-facing validation verdict needs recomputing. Set by
   * {@link #invalidateConfigValidation()}; starts true so a freshly constructed or freshly
   * loaded tile entity always validates on its first tick. Not persisted to NBT.
   *
   * @since 2026.8
   */
  private transient boolean sensorFacingValidationDirty = true;

  /**
   * Cached result of the last sensor-facing validation: the fault message, or {@code null} when
   * the configuration validated cleanly. Only meaningful while
   * {@link #sensorFacingValidationDirty} is false. Not persisted to NBT.
   *
   * @since 2026.8
   */
  private transient String cachedSensorFacingError = null;

  /**
   * Whether the cached programmed-plan validation verdict needs recomputing. Tracked separately
   * from {@link #sensorFacingValidationDirty} so that a controller whose operating mode flips
   * between NORMAL and ADVANCED cannot consume the other validator's cleared flag and skip its
   * own first validation. Not persisted to NBT.
   *
   * @since 2026.8
   */
  private transient boolean planValidationDirty = true;

  /**
   * Cached result of the last programmed-plan validation: the fault message, or {@code null} when
   * the plan validated cleanly. Only meaningful while {@link #planValidationDirty} is false. Not
   * persisted to NBT.
   *
   * @since 2026.8
   */
  private transient String cachedPlanValidationError = null;

  /**
   * World time (in ticks) at which the configuration validators last actually ran, used to drive
   * {@link #CONFIG_VALIDATION_REVALIDATE_INTERVAL_TICKS}. Not persisted to NBT.
   *
   * @since 2026.8
   */
  private transient long lastConfigValidationTick = Long.MIN_VALUE;

  /**
   * How often, in world ticks, the cached redstone power state is re-read from the world even
   * when no neighbour change has invalidated it. This is a backstop, not the primary mechanism:
   * {@link BlockTrafficSignalController#neighborChanged} invalidates the cache the moment the
   * redstone around the cabinet actually changes, so response time is unchanged from reading the
   * world directly. The interval only bounds how long a hypothetical missed notification could
   * go unnoticed.
   *
   * @since 2026.8
   */
  private static final long POWERED_CACHE_BACKSTOP_INTERVAL_TICKS = 20L;

  /**
   * Cached result of the last {@code isBlockPowered} probe. Only meaningful while
   * {@link #poweredCacheValid} is true. Not persisted to NBT.
   *
   * @since 2026.8
   */
  private transient boolean cachedPowered = false;

  /**
   * Whether {@link #cachedPowered} holds a usable value. Starts false so the first
   * {@link #pauseTicking()} call after construction or load always probes the world.
   *
   * @since 2026.8
   */
  private transient boolean poweredCacheValid = false;

  /**
   * World time (in ticks) at which {@link #cachedPowered} was last refreshed from the world.
   * Only meaningful while {@link #poweredCacheValid} is true. Not persisted to NBT.
   *
   * @since 2026.8
   */
  private transient long poweredCacheTick = Long.MIN_VALUE;

  /**
   * Default yellow clearance time, in ticks (20 ticks = 1 second). Also surfaced in the
   * controller block's inventory tooltip.
   *
   * @since 2026.7
   */
  public static final long DEFAULT_YELLOW_TIME = 80;

  /**
   * Default all-red clearance time, in ticks. Also surfaced in the controller block's inventory
   * tooltip.
   *
   * @since 2026.7
   */
  public static final long DEFAULT_ALL_RED_TIME = 60;

  /**
   * Default minimum green time, in ticks. Also surfaced in the controller block's inventory
   * tooltip.
   *
   * @since 2026.7
   */
  public static final long DEFAULT_MIN_GREEN_TIME = 300;

  /**
   * Default maximum green time, in ticks. Also surfaced in the controller block's inventory
   * tooltip.
   *
   * @since 2026.7
   */
  public static final long DEFAULT_MAX_GREEN_TIME = 1400;

  /**
   * Default minimum service green time in {@link TrafficSignalControllerMode#REQUESTABLE} mode, in
   * ticks. The service green is held at least this long before demand is even sampled.
   *
   * @since 2026.9.9
   */
  public static final long DEFAULT_MIN_REQUESTABLE_SERVICE_TIME = 500;

  /**
   * Default maximum service green time in {@link TrafficSignalControllerMode#REQUESTABLE} mode, in
   * ticks. The service green ends at this point whether or not demand remains.
   *
   * @since 2026.9.9
   */
  public static final long DEFAULT_MAX_REQUESTABLE_SERVICE_TIME = 2400;

  /**
   * Absolute floor for either requestable service bound, in ticks. One second is the point below
   * which a service green stops being a phase at all; everything above it is the operator's call.
   *
   * @since 2026.9.9
   */
  public static final long REQUESTABLE_SERVICE_FLOOR = 20;

  /**
   * Absolute ceiling for either requestable service bound, in ticks (ten minutes). This guards
   * against a typo parking a crossing on green, not against any realistic configuration.
   *
   * @since 2026.9.9
   */
  public static final long REQUESTABLE_SERVICE_CEILING = 12000;

  /**
   * The yellow time for the traffic signal controller.
   *
   * @since 2.0
   */
  private long yellowTime = DEFAULT_YELLOW_TIME;

  /**
   * The flashing don't walk time for the traffic signal controller.
   *
   * @since 2.0
   */
  private long flashDontWalkTime = 300;

  /**
   * The flashing all red time for the traffic signal controller.
   *
   * @since 2.0
   */
  private long allRedTime = DEFAULT_ALL_RED_TIME;

  /**
   * The minimum service time when servicing requests to the traffic signal controller in
   * {@link TrafficSignalControllerMode#REQUESTABLE} mode.
   *
   * @since 2.0
   */
  private long minRequestableServiceTime = DEFAULT_MIN_REQUESTABLE_SERVICE_TIME;

  /**
   * The maximum service time when servicing requests to the traffic signal controller in
   * {@link TrafficSignalControllerMode#REQUESTABLE} mode.
   *
   * @since 2.0
   */
  private long maxRequestableServiceTime = DEFAULT_MAX_REQUESTABLE_SERVICE_TIME;

  /**
   * The minimum green time when servicing circuits configured to the traffic signal controller in
   * {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @since 2.0
   */
  private long minGreenTime = DEFAULT_MIN_GREEN_TIME;

  /**
   * The maximum green time when servicing circuits configured to the traffic signal controller in
   * {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @since 2.0
   */
  private long maxGreenTime = DEFAULT_MAX_GREEN_TIME;

  /**
   * The secondary minimum green time when servicing circuits configured to the traffic signal
   * controller in {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @since 2.0
   */
  private long minGreenTimeSecondary = 140;

  /**
   * The secondary maximum green time when servicing circuits configured to the traffic signal
   * controller in {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @since 2.0
   */
  private long maxGreenTimeSecondary = 1000;

  /**
   * The dedicated pedestrian signal time when servicing circuits configured to the traffic signal
   * controller in {@link TrafficSignalControllerMode#NORMAL} mode.
   *
   * @since 2.0
   */
  private long dedicatedPedSignalTime = 160;

  /**
   * Boolean which alternates between true and false every time the traffic signal controller is
   * updated. This is used to determine when the traffic signal controller should flash signals in
   * flash mode.
   *
   * @since 2.0
   */
  private boolean alternatingFlash = false;

  /**
   * The {@link NBTTagCompound} containing the traffic signal controller previous NBT formatted
   * data. This is used to upgrade the previous NBT format on tick.
   */
  private NBTTagCompound previousNbt = null;

  /**
   * Boolean indicating whether the traffic signal controller upgraded data from the previous NBT
   * format. This is used to determine whether to remove the previous NBT format on NBT save.
   */
  private boolean upgradedPreviousNBTFormat = false;

  /**
   * Whether importing {@link #previousNbt} failed since the chunk loaded. The old data is kept and
   * saved as it was, and the import is tried again after the next load rather than every tick.
   */
  private transient boolean previousNbtImportFailed = false;

  // endregion

  // region: Tile Entity/NBT Methods

  /**
   * Returns a boolean indicating if the traffic signal controller tile entity should also tick on
   * the client side. By default, the traffic signal controller tile entity will always tick on the
   * server side, and in the event of single-player/local mode, the host client is considered the
   * server.
   * <p>
   * This method is overridden to return false, as the traffic signal controller tile entity should
   * not tick on the client side.
   * </p>
   *
   * @return a boolean indicating if the traffic signal controller tile entity should also tick on
   *     the client side. This method always returns false.
   *
   * @since 2.0
   */
  @Override
  public boolean doClientTick() {
    return false;
  }

  /**
   * Returns a boolean indicating if the traffic signal controller tile entity ticking should be
   * paused. If the traffic signal controller tile entity is paused, the tick event will not be
   * called.
   * <p>
   * This method returns true if the traffic signal controller is not powered, and false otherwise.
   * </p>
   *
   * @return a boolean indicating if the traffic signal controller tile entity ticking should be
   *     paused. This method returns true if the traffic signal controller is not powered, and false
   *     otherwise.
   *
   * @since 2.0
   */
  @Override
  public boolean pauseTicking() {
    boolean shouldPause = !isControllerPowered() && !powerLossFallbackToFlashMode;

    // Mark dirty if the paused state has changed
    if (shouldPause != paused) {
      // Turn off all signals if the controller is not powered
      if (shouldPause) {
        circuits.powerOffAllSignals(getWorld());
        powerLossOff = true;
        litPreemptCircuit = Integer.MIN_VALUE;   // write the beacons again when power returns
        startupFlashUntilTick = 0L;
        invalidateTickRateCache();
      } else {
        // Keyed on paused, which is saved, and not on powerLossOff, which is not: a world
        // reloaded during an outage comes back paused with powerLossOff false, and its power
        // returning has to count all the same.
        powerLossOff = false;
        onPowerRestored();
      }

      paused = shouldPause;
      markDirtySync(getWorld(), getPos());
    } else if (shouldPause && !powerLossOff) {
      // A world loaded during an outage: paused is saved but powerLossOff is not. Without it the
      // heads whose chunks were unloaded when the power went would never be darkened.
      powerLossOff = true;
      invalidateTickRateCache();
    }

    // When in power-loss-off state, don't fully pause — allow onTick to keep retrying
    // power-off commands so signals in previously-unloaded chunks get cleaned up
    if (powerLossOff) {
      return false;
    }

    return paused;
  }

  /**
   * The cabinet's power has come back. Every head it drives is dark, and the controller still
   * remembers the phase it was showing when the power went -- which is exactly why the heads
   * used to stay dark: every mode but flash answers "no change" until its phase really does
   * change, NORMAL holding a recalled green and ADVANCED's ring engine comparing against the
   * last phase it built, so nothing was ever written to the heads again until the cycle moved
   * on, which at a quiet intersection is never (issue #211).
   *
   * <p>So the controller restarts, as a real one does: it forgets the old phase, which makes
   * the next tick paint the heads whatever the mode, and the modes that run an intersection
   * flash first. See {@link TrafficSignalStartupFlash} for the flash and for how it ends.</p>
   *
   * @since 2026.9
   */
  private void onPowerRestored() {
    startupFlashUntilTick =
        TrafficSignalStartupFlash.armedUntil(mode, getWorld().getTotalWorldTime());
    resetController(false, false);
    // Straight into flash, rather than at the next tick of a mode that may tick once in four
    // seconds: the reset above has already cleared the way.
    updateOperatingMode();
  }

  /**
   * Returns the tick rate of the traffic signal controller tile entity.
   *
   * @return the tick rate of the traffic signal controller tile entity
   *
   * @since 2.0
   */
  @Override
  public long getTickRate() {
    if (powerLossOff) {
      return POWER_OFF_RETRY_TICK_RATE;
    }
    return operatingMode.getTickRate();
  }

  /**
   * Handles the tick event for the traffic signal controller.
   *
   * @since 2.0
   */
  @Override
  public void onTick() {
    // If in power-loss-off state, retry powering off all signals (catches signals in chunks
    // that were unloaded during the initial power-off attempt) and skip normal tick logic
    if (powerLossOff) {
      circuits.powerOffAllSignals(getWorld());
      return;
    }

    // Place the entire tick event in a try/catch block to catch any exceptions and enter fault
    // state
    try {
      // A chunk load brings the phase on display back from NBT but not the ADVANCED engine. A
      // new engine must not cold-start over that display (issue #445), and a chunk load is no
      // reason to flash: the new engine takes over from it (takeOverAfterChunkLoad). Before
      // anything below can reset the controller and forget what is showing; a reset from here
      // on finds an engine running and flashes as any other does.
      if (advancedRuntime == null && !resumeOnPrimaryGreen
          && TrafficSignalStartupFlash.adoptsOnChunkLoad(mode, operatingMode,
          isInFaultState(), currentPhase != null)) {
        takeOverAfterChunkLoad();
      }

      // Verify integrity of cached phases and reset controller if necessary. A cache built under
      // older phase rules is rebuilt the same way, once.
      if (!cachedPhases.verifyPhaseCount()
          || cachedPhasesFormat != CACHED_PHASES_FORMAT_CURRENT) {
        cachedPhasesFormat = CACHED_PHASES_FORMAT_CURRENT;
        resetController(true, false);
      }

      // Check for previous NBT data format and load it if present
      if (!upgradedPreviousNBTFormat && previousNbt != null && !previousNbtImportFailed) {
        try {
          LOGGER.error(
              "Importing previous NBT data format for traffic signal controller at " + getPos());
          importPreviousNBTDataFormat(getWorld(), previousNbt);
          previousNbt = null;
          upgradedPreviousNBTFormat = true;
          resetController(true, false);
          LOGGER.error(
              "Successfully imported previous NBT data format for traffic signal controller at " +
                  getPos());
        } catch (Exception e) {
          previousNbtImportFailed = true;
          LOGGER.error("Failed to import previous NBT data format for traffic signal controller at "
              + getPos() + "; the old data is kept", e);
          currentFaultMessage = "Failed to import previous NBT data format!";
          operatingMode = TrafficSignalControllerMode.FORCED_FAULT;
          invalidateTickRateCache();
        }
      }

      // Update the operating mode before ticking to avoid a one-tick race condition
      // (e.g. brief green flash before nightly flash starts)
      updateOperatingMode();

      // In NORMAL mode, every sensor must face the same direction as at least one signal
      // head on the same circuit, since the per-direction FYA demand correlation depends on
      // matching facings. A mismatch silently breaks single-vehicle FYA-clearance suppression
      // and inflates phase priority — fault here so the broken setup gets visible attention
      // instead of degrading silently. Other modes don't use sensor facing the same way and
      // are not subject to this check.
      long tickTime = getWorld().getTotalWorldTime();

      if (mode == TrafficSignalControllerMode.NORMAL
          && operatingMode == TrafficSignalControllerMode.NORMAL
          && !isInFaultState()) {
        // The verdict only changes when the configuration changes, so reuse the cached one
        // rather than re-resolving a blockstate for every linked device on every tick. See
        // CONFIG_VALIDATION_REVALIDATE_INTERVAL_TICKS for why it still re-runs periodically.
        if (shouldRunConfigValidation(sensorFacingValidationDirty, tickTime)) {
          cachedSensorFacingError = TrafficSignalControllerTickerUtilities.validateSensorFacings(
              getWorld(), circuits);
          sensorFacingValidationDirty = false;
          lastConfigValidationTick = tickTime;
        }
        String mismatch = cachedSensorFacingError;
        if (mismatch != null) {
          enterFaultState(mismatch);
          invalidateTickRateCache();
          return;
        }
      }

      // Pass tick event to traffic signal controller ticker
      long timeSinceLastPhaseChange = tickTime - lastPhaseChangeTime;
      long timeSinceLastPhaseApplicabilityChange = tickTime - lastPhaseApplicabilityChangeTime;
      TrafficSignalPhase newPhase;

      // WWVDS and overheight modes are handled directly because they require mutable tracking state
      if (operatingMode == TrafficSignalControllerMode.WRONG_WAY_DETECTION) {
        newPhase = TrafficSignalControllerTicker.wrongWayDetectionModeTick(
            getWorld(), circuits,
            wwvdsEntityDistances, wwvdsEntityApproachTotals,
            wwvdsCircuitHoldTimers, tickTime);
      } else if (operatingMode == TrafficSignalControllerMode.OVERHEIGHT_DETECTION) {
        newPhase = TrafficSignalControllerTicker.overheightDetectionModeTick(
            getWorld(), circuits, overheightCircuitHoldTimers, tickTime);
      } else if (operatingMode == TrafficSignalControllerMode.ADVANCED) {
        // ADVANCED (NEMA ring-and-barrier) is handled directly here, like the detection modes,
        // because it carries its own mutable runtime state machine. A misconfigured plan faults
        // with a descriptive message rather than running undefined.
        TrafficSignalProgrammedPhasePlan plan = getOrCreateProgrammedPhasePlan();
        // Same caching rationale as the sensor-facing check above -- plan.validate() re-walks
        // every enabled phase and its circuit's signal lists, and ADVANCED ticks ten times a
        // second, so this was by far the hottest thing in the ADVANCED path.
        if (shouldRunConfigValidation(planValidationDirty, tickTime)) {
          cachedPlanValidationError = plan.validate(circuits);
          planValidationDirty = false;
          lastConfigValidationTick = tickTime;
        }
        String validationError = cachedPlanValidationError;
        if (validationError != null) {
          enterFaultState(validationError);
          invalidateTickRateCache();
          return;
        }
        if (advancedRuntime == null) {
          // A new engine only ever starts here with nothing on display: out of flash, out of a
          // fault, after a mode change or from dark. A restart over a live display went
          // through the start-up flash first (armRestartFlash), a chunk load took over from
          // the display (takeOverAfterChunkLoad), and a rewritten program takes over from it
          // too (restartAdvancedRuntime). This one starts at the plan's first barrier, or on
          // the rest phases out of flash.
          advancedRuntime = new RingBarrierState();
          if (resumeOnPrimaryGreen) {
            // Out of flash: come up on the main street, whatever happens to be calling.
            advancedRuntime.beginOnRestPhases();
          }
        }
        boolean patternSwitch = readPatternSwitches(tickTime);
        advancedRuntime.setRedAmberTicks(redAmberTime);
        advancedRuntime.setGreenFlashTicks(greenFlashTime);
        advancedRuntime.setPatternSwitchOn(patternSwitch);
        newPhase = advancedRuntime.tick(getWorld(), plan, circuits, overlaps, tickTime);
        if (verifyAdoption) {
          // The safety net under a chunk load's adoption: the adopted engine is kept only if
          // its first output shows every head what is on display. Otherwise it is dropped for
          // one that clears from the display through yellow and all red.
          verifyAdoption = false;
          if (!advancedRuntime.wasAdopted()) {
            LOGGER.debug("Traffic signal controller at " + getPos() + ": the saved ring stage"
                + " does not fit the plan; clearing from the display after the chunk load");
          } else if (RingBarrierState.reproduces(currentPhase, newPhase)) {
            LOGGER.debug("Traffic signal controller at " + getPos() + ": took up the saved ring"
                + " stage after the chunk load");
          } else {
            LOGGER.debug("Traffic signal controller at " + getPos() + ": the adopted ring stage"
                + " would change the display; clearing from it after the chunk load instead");
            advancedRuntime = RingBarrierState.takingOver(currentPhase);
            advancedRuntime.setRedAmberTicks(redAmberTime);
            advancedRuntime.setGreenFlashTicks(greenFlashTime);
            advancedRuntime.setPatternSwitchOn(patternSwitch);
            newPhase = advancedRuntime.tick(getWorld(), plan, circuits, overlaps, tickTime);
          }
        }
        int runningSlot = advancedRuntime.getActiveCoordinationSlot();
        if (runningSlot != runningPatternSlot) {
          runningPatternSlot = runningSlot;   // a pattern change: a few times a day
          markDirtySync(getWorld(), getPos(), true);   // to clients too: the panel shows it
        }
        showPreemptIndicators(advancedRuntime.getActivePreemptTriggerCircuit(plan),
            advancedRuntime.isActivePreemptEmergency(plan));
      } else if (resumeOnPrimaryGreen && currentPhase == null
          && operatingMode == TrafficSignalControllerMode.NORMAL) {
        // Out of yellow-red flash: the main street's flashing yellow goes to green and the side
        // street's flashing red to steady red, with no all-red between (MUTCD 4D.31). No lead
        // pedestrian interval either -- that would be the same red in front of the same yellow.
        newPhase = TrafficSignalControllerTickerUtilities.getDefaultPhaseForCircuitNumber(
            circuits, overlaps, 1, overlapPedestrianSignals, getWorld());
      } else {
        newPhase = TrafficSignalControllerTicker.tick(new ControllerTickContext(
            getWorld(), mode, operatingMode, circuits,
            overlaps, cachedPhases, currentPhase,
            timeSinceLastPhaseApplicabilityChange,
            timeSinceLastPhaseChange,
            alternatingFlash,
            overlapPedestrianSignals, yellowTime,
            flashDontWalkTime, allRedTime,
            minRequestableServiceTime,
            maxRequestableServiceTime, minGreenTime,
            maxGreenTime, minGreenTimeSecondary,
            maxGreenTimeSecondary,
            dedicatedPedSignalTime,
            leadPedestrianIntervalTime,
            allRedFlash,
            redAmberTime,
            greenFlashTime));
      }
      resumeOnPrimaryGreen = false;
      if (operatingMode != TrafficSignalControllerMode.ADVANCED) {
        showPreemptIndicators(-1, false);   // preemption runs in ADVANCED mode only
      }

      // If the phase index has changed, update the phase
      if (newPhase != null) {
        // Store previous phase temporarily
        TrafficSignalPhase previousPhase = currentPhase;

        // Conflict monitor (MMU): an automatic NORMAL / ADVANCED progression must never take a
        // vehicle signal from GREEN or FYA straight to RED. If one would, fault into flash with
        // the offending head named instead of displaying it — exactly what a real MMU does on a
        // skipped yellow clearance. Manual mode changes, resets and power loss forget the phase
        // on display, so there is nothing to compare and they are not checked. A new ADVANCED
        // engine is checked like any other tick: it starts with nothing on display or takes
        // over from it (a chunk load, a program write), and one that ever cold-started over a
        // live display would be exactly the fault this is here for.
        if (!isInFaultState()
            && (operatingMode == TrafficSignalControllerMode.NORMAL
                || operatingMode == TrafficSignalControllerMode.ADVANCED)) {
          String skipped = TrafficSignalControllerTickerUtilities.findSkippedClearance(
              previousPhase, newPhase, circuits);
          if (skipped != null) {
            LOGGER.error("Traffic signal controller MMU fault at " + getPos() + ": "
                + skipped);
            enterFaultState(skipped);
            invalidateTickRateCache();
            return;
          }
        }

        // Update current phase and last phase change time
        currentPhase = newPhase;
        lastPhaseChangeTime = tickTime;
        // The heads are usually in other chunks, which save their own colours. If this chunk is
        // not saved with them, a restart brings back an old phase beside heads that have moved
        // on. A flash has no order to lose, so its constant switching saves nothing.
        if (operatingMode != TrafficSignalControllerMode.FLASH
            && operatingMode != TrafficSignalControllerMode.FORCED_FAULT) {
          getWorld().markChunkDirty(getPos(), this);
        }
        if (currentPhase.getApplicability() == TrafficSignalPhaseApplicability.PEDESTRIAN) {
          lastPedPhaseTime = lastPhaseChangeTime;
        }

        // Update last phase applicability change time, if applicable
        if (previousPhase == null
            || previousPhase.getApplicability() != currentPhase.getApplicability()) {
          lastPhaseApplicabilityChangeTime = lastPhaseChangeTime;
        }

        // Change to the indicated phase (if valid), fault if a signal is missing
        // (but don't re-fault when already in fault mode — let fault flash work).
        // Note: apply() skips signals in unloaded chunks (they are not considered missing).
        staleSignals.clear();
        BlockPos missingSignal = currentPhase.apply(getWorld(), staleSignals);
        if (missingSignal != null && !isInFaultState()) {
          enterFaultState("Linked signal missing at " + missingSignal);
        }
      }
      // If the current phase is null (and newPhase is null also), enter fault state
      else if (currentPhase == null) {
        enterFaultState(
            "An invalid phase condition was encountered for the " + mode.getName() + " mode.");
        LOGGER.error("Traffic signal controller error: Invalid phase condition for mode " +
            mode.getName() +
            " on controller at " +
            getPos());
      } else if (!staleSignalsSeeded) {
        // First tick since this tile entity loaded: the set of skipped heads was not saved.
        currentPhase.apply(getWorld(), staleSignals);
      } else if (!staleSignals.isEmpty()) {
        refreshStaleSignals();
      }
      staleSignalsSeeded = true;
    }
    // If an exception is caught, enter fault state
    catch (Exception e) {
      enterFaultState(e.getMessage() != null ? e.getMessage()
          : "A critical error occurred while ticking for the " + mode.getName() + " mode.");
      LOGGER.error(
          "Traffic signal controller fault at " + getPos() + " (" + mode.getName() +
              " mode): " + e.getMessage());
    }

    // Toggle alternating flash each controller tick. In flash mode (tick rate 10),
    // this produces a 0.5s on / 0.5s off cycle. Beacons use their own renderer-driven
    // flash (bulbFlashing=true) independent of this toggle.
    alternatingFlash = !alternatingFlash;

  }

  /**
   * Processes the reading of the {@link TileEntityTrafficSignalController}'s NBT data from the
   * supplied NBT tag compound.
   *
   * @param compound the NBT tag compound to read the {@link TileEntityTrafficSignalController}'s
   *                 NBT data from
   *
   * @since 2.0
   */
  @Override
  public void readNBT(NBTTagCompound compound) {
    // Everything the configuration validators inspect is about to be replaced, so drop their
    // cached verdicts. (The transient flags already default to dirty on a freshly constructed
    // tile entity; this covers a re-read into an existing one.)
    invalidateConfigValidation();

    // A re-read into a controller whose ADVANCED engine is already running (/blockdata, or any
    // other NBT write into the live tile entity) must restart that engine if it changes what the
    // engine runs, as a panel edit does; see the end of this method. A chunk load has no engine
    // yet, and cold-starts on its first tick as it always has.
    String runningBefore = advancedRuntime != null ? advancedProgramFingerprint() : null;

    // Load the traffic signal controller mode (key unchanged — "tcMode")
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MODE)) {
      mode = TrafficSignalControllerMode.fromNBT(
          compound.getInteger(TrafficSignalControllerNBTKeys.MODE));
    }

    // Load the traffic signal controller operating mode
    if (compound.hasKey(TrafficSignalControllerNBTKeys.OPERATING_MODE)) {
      operatingMode = TrafficSignalControllerMode.fromNBT(
          compound.getInteger(TrafficSignalControllerNBTKeys.OPERATING_MODE));
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_OPERATING_MODE)) {
      operatingMode = TrafficSignalControllerMode.fromNBT(
          compound.getInteger(TrafficSignalControllerNBTKeys.LEGACY_OPERATING_MODE));
    } else {
      operatingMode = mode;
    }
    invalidateTickRateCache();

    // Load the traffic signal controller circuits
    if (compound.hasKey(TrafficSignalControllerNBTKeys.CIRCUITS)) {
      circuits = TrafficSignalControllerCircuits.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.CIRCUITS));
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_CIRCUITS)) {
      circuits = TrafficSignalControllerCircuits.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.LEGACY_CIRCUITS));
    }

    // Load the traffic signal controller overlaps
    if (compound.hasKey(TrafficSignalControllerNBTKeys.OVERLAPS)) {
      overlaps = TrafficSignalControllerOverlaps.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.OVERLAPS));
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_OVERLAPS)) {
      overlaps = TrafficSignalControllerOverlaps.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.LEGACY_OVERLAPS));
    }

    // Load the traffic signal controller paused state
    if (compound.hasKey(TrafficSignalControllerNBTKeys.PAUSED)) {
      paused = compound.getBoolean(TrafficSignalControllerNBTKeys.PAUSED);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_PAUSED)) {
      paused = compound.getBoolean(TrafficSignalControllerNBTKeys.LEGACY_PAUSED);
    }

    // Load the traffic signal controller cached phases, and the rules they were built under
    // (absent before the format was recorded, which reads as 0 and forces one rebuild)
    cachedPhasesFormat = compound.getInteger(TrafficSignalControllerNBTKeys.CACHED_PHASES_FORMAT);
    if (compound.hasKey(TrafficSignalControllerNBTKeys.CACHED_PHASES)) {
      cachedPhases = TrafficSignalPhases.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.CACHED_PHASES));
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_CACHED_PHASES)) {
      cachedPhases = TrafficSignalPhases.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.LEGACY_CACHED_PHASES));
    }

    // Load the traffic signal controller last phase change time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.LAST_PHASE_CHANGE_TIME)) {
      lastPhaseChangeTime = compound.getLong(TrafficSignalControllerNBTKeys.LAST_PHASE_CHANGE_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_LAST_PHASE_CHANGE_TIME)) {
      lastPhaseChangeTime =
          compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_LAST_PHASE_CHANGE_TIME);
    }

    // Load the traffic signal controller last phase applicability change time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.LAST_PHASE_APPLICABILITY_CHANGE_TIME)) {
      lastPhaseApplicabilityChangeTime = compound.getLong(
          TrafficSignalControllerNBTKeys.LAST_PHASE_APPLICABILITY_CHANGE_TIME);
    } else if (compound.hasKey(
        TrafficSignalControllerNBTKeys.LEGACY_LAST_PHASE_APPLICABILITY_CHANGE_TIME)) {
      lastPhaseApplicabilityChangeTime = compound.getLong(
          TrafficSignalControllerNBTKeys.LEGACY_LAST_PHASE_APPLICABILITY_CHANGE_TIME);
    }

    // Load the traffic signal controller last pedestrian phase time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.LAST_PEDESTRIAN_PHASE_TIME)) {
      lastPedPhaseTime =
          compound.getLong(TrafficSignalControllerNBTKeys.LAST_PEDESTRIAN_PHASE_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_LAST_PEDESTRIAN_PHASE_TIME)) {
      lastPedPhaseTime =
          compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_LAST_PEDESTRIAN_PHASE_TIME);
    }

    // Load the traffic signal controller current phase
    if (compound.hasKey(TrafficSignalControllerNBTKeys.CURRENT_PHASE)) {
      currentPhase = TrafficSignalPhase.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.CURRENT_PHASE));
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_CURRENT_PHASE)) {
      currentPhase = TrafficSignalPhase.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.LEGACY_CURRENT_PHASE));
    }

    // Load the traffic signal controller current fault message
    if (compound.hasKey(TrafficSignalControllerNBTKeys.CURRENT_FAULT_MESSAGE)) {
      currentFaultMessage =
          compound.getString(TrafficSignalControllerNBTKeys.CURRENT_FAULT_MESSAGE);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_CURRENT_FAULT_MESSAGE)) {
      currentFaultMessage =
          compound.getString(TrafficSignalControllerNBTKeys.LEGACY_CURRENT_FAULT_MESSAGE);
    }

    // Load the traffic signal controller nightly fallback to flash mode setting
    if (compound.hasKey(TrafficSignalControllerNBTKeys.NIGHTLY_FALLBACK_FLASH_MODE)) {
      nightlyFallbackToFlashMode = compound.getBoolean(
          TrafficSignalControllerNBTKeys.NIGHTLY_FALLBACK_FLASH_MODE);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_NIGHTLY_FALLBACK_FLASH_MODE)) {
      nightlyFallbackToFlashMode = compound.getBoolean(
          TrafficSignalControllerNBTKeys.LEGACY_NIGHTLY_FALLBACK_FLASH_MODE);
    }

    // Load the traffic signal controller power loss fallback to flash mode setting
    if (compound.hasKey(TrafficSignalControllerNBTKeys.POWER_LOSS_FALLBACK_FLASH_MODE)) {
      powerLossFallbackToFlashMode = compound.getBoolean(
          TrafficSignalControllerNBTKeys.POWER_LOSS_FALLBACK_FLASH_MODE);
    } else if (compound.hasKey(
        TrafficSignalControllerNBTKeys.LEGACY_POWER_LOSS_FALLBACK_FLASH_MODE)) {
      powerLossFallbackToFlashMode = compound.getBoolean(
          TrafficSignalControllerNBTKeys.LEGACY_POWER_LOSS_FALLBACK_FLASH_MODE);
    }

    // Load the traffic signal controller overlap pedestrian signals setting
    if (compound.hasKey(TrafficSignalControllerNBTKeys.OVERLAP_PEDESTRIAN_SIGNALS)) {
      overlapPedestrianSignals =
          compound.getBoolean(TrafficSignalControllerNBTKeys.OVERLAP_PEDESTRIAN_SIGNALS);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_OVERLAP_PEDESTRIAN_SIGNALS)) {
      overlapPedestrianSignals =
          compound.getBoolean(TrafficSignalControllerNBTKeys.LEGACY_OVERLAP_PEDESTRIAN_SIGNALS);
    }

    // Load the traffic signal controller lead pedestrian interval time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.LEAD_PEDESTRIAN_INTERVAL_TIME)) {
      leadPedestrianIntervalTime =
          compound.getLong(TrafficSignalControllerNBTKeys.LEAD_PEDESTRIAN_INTERVAL_TIME);
    } else if (compound.hasKey(
        TrafficSignalControllerNBTKeys.LEGACY_LEAD_PEDESTRIAN_INTERVAL_TIME)) {
      leadPedestrianIntervalTime = compound.getLong(
          TrafficSignalControllerNBTKeys.LEGACY_LEAD_PEDESTRIAN_INTERVAL_TIME);
    }

    // Load the red+amber time; absent means off
    redAmberTime = compound.hasKey(TrafficSignalControllerNBTKeys.RED_AMBER_TIME)
        ? Math.max(0L, compound.getLong(TrafficSignalControllerNBTKeys.RED_AMBER_TIME)) : 0L;

    // Load the green flash time; absent means off
    greenFlashTime = compound.hasKey(TrafficSignalControllerNBTKeys.GREEN_FLASH_TIME)
        ? Math.max(0L, compound.getLong(TrafficSignalControllerNBTKeys.GREEN_FLASH_TIME)) : 0L;

    // Load the traffic signal controller all red flash setting
    if (compound.hasKey(TrafficSignalControllerNBTKeys.ALL_RED_FLASH)) {
      allRedFlash = compound.getBoolean(TrafficSignalControllerNBTKeys.ALL_RED_FLASH);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_ALL_RED_FLASH)) {
      allRedFlash = compound.getBoolean(TrafficSignalControllerNBTKeys.LEGACY_ALL_RED_FLASH);
    }

    // Load the start-up flash deadline (absent: none running)
    startupFlashUntilTick = compound.getLong(TrafficSignalControllerNBTKeys.STARTUP_FLASH_UNTIL);

    // Load the traffic signal controller ramp meter night mode
    if (compound.hasKey(TrafficSignalControllerNBTKeys.RAMP_METER_NIGHT_MODE)) {
      rampMeterNightMode = compound.getInteger(TrafficSignalControllerNBTKeys.RAMP_METER_NIGHT_MODE);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_RAMP_METER_NIGHT_MODE)) {
      rampMeterNightMode =
          compound.getInteger(TrafficSignalControllerNBTKeys.LEGACY_RAMP_METER_NIGHT_MODE);
    }

    // Load the traffic signal controller yellow time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.YELLOW_TIME)) {
      yellowTime = compound.getLong(TrafficSignalControllerNBTKeys.YELLOW_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_YELLOW_TIME)) {
      yellowTime = compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_YELLOW_TIME);
    }

    // Load the traffic signal controller flashing don't walk time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.FLASH_DONT_WALK_TIME)) {
      flashDontWalkTime = compound.getLong(TrafficSignalControllerNBTKeys.FLASH_DONT_WALK_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_FLASH_DONT_WALK_TIME)) {
      flashDontWalkTime =
          compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_FLASH_DONT_WALK_TIME);
    }

    // Load the traffic signal controller all red time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.ALL_RED_TIME)) {
      allRedTime = compound.getLong(TrafficSignalControllerNBTKeys.ALL_RED_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_ALL_RED_TIME)) {
      allRedTime = compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_ALL_RED_TIME);
    }

    // Load the traffic signal controller minimum requestable service time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MIN_REQUESTABLE_SERVICE_TIME)) {
      minRequestableServiceTime =
          compound.getLong(TrafficSignalControllerNBTKeys.MIN_REQUESTABLE_SERVICE_TIME);
    } else if (compound.hasKey(
        TrafficSignalControllerNBTKeys.LEGACY_MIN_REQUESTABLE_SERVICE_TIME)) {
      minRequestableServiceTime = compound.getLong(
          TrafficSignalControllerNBTKeys.LEGACY_MIN_REQUESTABLE_SERVICE_TIME);
    }

    // Load the traffic signal controller maximum requestable service time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MAX_REQUESTABLE_SERVICE_TIME)) {
      maxRequestableServiceTime =
          compound.getLong(TrafficSignalControllerNBTKeys.MAX_REQUESTABLE_SERVICE_TIME);
    } else if (compound.hasKey(
        TrafficSignalControllerNBTKeys.LEGACY_MAX_REQUESTABLE_SERVICE_TIME)) {
      maxRequestableServiceTime = compound.getLong(
          TrafficSignalControllerNBTKeys.LEGACY_MAX_REQUESTABLE_SERVICE_TIME);
    }

    // Load the traffic signal controller minimum green time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MIN_GREEN_TIME)) {
      minGreenTime = compound.getLong(TrafficSignalControllerNBTKeys.MIN_GREEN_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_MIN_GREEN_TIME)) {
      minGreenTime = compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_MIN_GREEN_TIME);
    }

    // Load the traffic signal controller maximum green time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MAX_GREEN_TIME)) {
      maxGreenTime = compound.getLong(TrafficSignalControllerNBTKeys.MAX_GREEN_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_MAX_GREEN_TIME)) {
      maxGreenTime = compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_MAX_GREEN_TIME);
    }

    // Load the traffic signal controller secondary minimum green time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MIN_GREEN_TIME_SECONDARY)) {
      minGreenTimeSecondary =
          compound.getLong(TrafficSignalControllerNBTKeys.MIN_GREEN_TIME_SECONDARY);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_MIN_GREEN_TIME_SECONDARY)) {
      minGreenTimeSecondary =
          compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_MIN_GREEN_TIME_SECONDARY);
    }

    // Load the traffic signal controller secondary maximum green time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.MAX_GREEN_TIME_SECONDARY)) {
      maxGreenTimeSecondary =
          compound.getLong(TrafficSignalControllerNBTKeys.MAX_GREEN_TIME_SECONDARY);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_MAX_GREEN_TIME_SECONDARY)) {
      maxGreenTimeSecondary =
          compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_MAX_GREEN_TIME_SECONDARY);
    }

    // Load the traffic signal controller dedicated pedestrian signal time
    if (compound.hasKey(TrafficSignalControllerNBTKeys.DEDICATED_PED_SIGNAL_TIME)) {
      dedicatedPedSignalTime =
          compound.getLong(TrafficSignalControllerNBTKeys.DEDICATED_PED_SIGNAL_TIME);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_DEDICATED_PED_SIGNAL_TIME)) {
      dedicatedPedSignalTime =
          compound.getLong(TrafficSignalControllerNBTKeys.LEGACY_DEDICATED_PED_SIGNAL_TIME);
    }

    patternSwitches.clear();
    int[] switchCoords = compound.getIntArray(TrafficSignalControllerNBTKeys.PATTERN_SWITCHES);
    for (int i = 0; i + 2 < switchCoords.length && patternSwitches.size() < MAX_PATTERN_SWITCHES;
        i += 3) {
      BlockPos switchPos = new BlockPos(switchCoords[i], switchCoords[i + 1], switchCoords[i + 2]);
      if (!patternSwitches.contains(switchPos)) {
        patternSwitches.add(switchPos);
      }
    }
    patternSwitchOn = !patternSwitches.isEmpty()
        && compound.getBoolean(TrafficSignalControllerNBTKeys.PATTERN_SWITCH_ON);
    patternSwitchPollTick = -1L;
    runningPatternSlot = TrafficSignalPatternSelect.normalize(
        compound.getInteger(TrafficSignalControllerNBTKeys.RUNNING_PATTERN) - 1);

    // Load the ADVANCED-mode programmed phase plan, if present (no legacy fallback — new feature)
    if (compound.hasKey(TrafficSignalControllerNBTKeys.ADVANCED_PLAN)) {
      programmedPhasePlan = TrafficSignalProgrammedPhasePlan.fromNBT(
          compound.getCompoundTag(TrafficSignalControllerNBTKeys.ADVANCED_PLAN));
    }

    // The ring stage saved with the phase on display, for a chunk load to take up. Absent in a
    // save from before it was kept: the chunk load then clears from the display instead. A
    // re-read into a running controller (an NBT write) has its engine already: nothing to take up.
    savedServedState = advancedRuntime == null
        && compound.hasKey(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME)
        ? RingBarrierState.ServedState.fromNBT(
            compound.getCompoundTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME))
        : null;

    // Load the traffic signal controller upgrade previous NBT data format flag
    if (compound.hasKey(TrafficSignalControllerNBTKeys.UPGRADED_PREVIOUS_NBT_FORMAT)) {
      upgradedPreviousNBTFormat = compound.getBoolean(
          TrafficSignalControllerNBTKeys.UPGRADED_PREVIOUS_NBT_FORMAT);
    } else if (compound.hasKey(TrafficSignalControllerNBTKeys.LEGACY_UPGRADED_PREVIOUS_NBT_FORMAT)) {
      upgradedPreviousNBTFormat = compound.getBoolean(
          TrafficSignalControllerNBTKeys.LEGACY_UPGRADED_PREVIOUS_NBT_FORMAT);
    }

    // Strip any legacy long-form v2.0 keys we just migrated so the next write produces only
    // short-form output. Safe on receive-side update tags (the mutation is local); required on
    // save-side reads so the old tags don't linger in the chunk file forever.
    removeLegacyV2LongFormKeys(compound);

    // Check for any previous NBT data format keys
    if (!upgradedPreviousNBTFormat && hasPreviousNBTDataFormat(compound)) {
      previousNbt = compound;
      previousNbtImportFailed = false;
    }

    if (runningBefore != null && !runningBefore.equals(advancedProgramFingerprint())) {
      restartAdvancedRuntime();
    }
  }

  /**
   * What the running ADVANCED engine depends on, as one comparable value: the program, the
   * circuits it drives and the controller-wide red+amber and green flash times.
   */
  private String advancedProgramFingerprint() {
    return (programmedPhasePlan == null ? "" : programmedPhasePlan.toNBT().toString()) + "|"
        + (circuits == null ? "" : circuits.toNBT().toString()) + "|" + redAmberTime + "|"
        + greenFlashTime;
  }

  /**
   * Restarts the ADVANCED engine on a controller whose program was replaced while it ran (an NBT
   * write such as {@code /blockdata}, or a whole-plan import), without the snap a plain reset
   * makes. Before this an NBT write kept the old engine running on the new program, its rings,
   * windows, acceptances and commitments all from the old one (issue #318 traced one symptom to
   * it). The new engine takes over from the phase on display ({@link RingBarrierState#beginAfter}):
   * every head clears to red, the green and FYA ones through their yellow, holds all red for the
   * longest red clearance, and the rings then come up on the rest phases, as out of flash (on a
   * coordinated plan they instead join the cycle in step from the calls its windows accept, as a
   * cold start does; issue #408). The
   * conflict monitor watches the whole changeover, so nothing goes from green to red unseen.
   * With nothing on display, or out of ADVANCED operation, the engine is simply dropped and
   * cold-starts on its next tick as it always has.
   */
  private void restartAdvancedRuntime() {
    invalidateConfigValidation();
    if (getWorld() != null && programmedPhasePlan != null) {
      // The flash program is precomputed from the plan's FLSH overrides.
      cachedPhases = new TrafficSignalPhases(getWorld(), circuits, programmedPhasePlan);
    }
    savedServedState = null; // the old program's ring stage is nothing to take up
    verifyAdoption = false;
    if (operatingMode == TrafficSignalControllerMode.ADVANCED && currentPhase != null) {
      advancedRuntime = RingBarrierState.takingOver(currentPhase);
    } else {
      advancedRuntime = null;
    }
  }

  /**
   * Removes every legacy v2.0 long-form NBT key from the supplied compound. Called at the end of
   * {@link #readNBT(NBTTagCompound)} once all fields have been migrated to their short-form
   * equivalents.
   *
   * @param compound the NBT compound to scrub
   *
   * @since 2026.4.22
   */
  private static void removeLegacyV2LongFormKeys(NBTTagCompound compound) {
    for (String legacyKey : TrafficSignalControllerNBTKeys.LEGACY_V2_KEY_LIST) {
      if (compound.hasKey(legacyKey)) {
        compound.removeTag(legacyKey);
      }
    }
  }

  /**
   * Returns the specified NBT tag compound with the {@link TileEntityTrafficSignalController}'s NBT
   * data.
   *
   * @param compound the NBT tag compound to write the {@link TileEntityTrafficSignalController}'s
   *                 NBT data to
   *
   * @return the NBT tag compound with the {@link TileEntityTrafficSignalController}'s NBT data
   *
   * @since 2.0
   */
  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    // Write the mode to NBT
    compound.setInteger(TrafficSignalControllerNBTKeys.MODE, mode.toNBT());

    // Write the operating mode to NBT
    compound.setInteger(TrafficSignalControllerNBTKeys.OPERATING_MODE, operatingMode.toNBT());

    // Write the circuits to NBT
    compound.setTag(TrafficSignalControllerNBTKeys.CIRCUITS, circuits.toNBT());

    // Write the overlaps to NBT
    compound.setTag(TrafficSignalControllerNBTKeys.OVERLAPS, overlaps.toNBT());

    // Write the paused state to NBT
    compound.setBoolean(TrafficSignalControllerNBTKeys.PAUSED, paused);

    // Write the cached phases to NBT, with the rules they were built under
    compound.setTag(TrafficSignalControllerNBTKeys.CACHED_PHASES, cachedPhases.toNBT());
    compound.setInteger(TrafficSignalControllerNBTKeys.CACHED_PHASES_FORMAT, cachedPhasesFormat);

    // Write the last phase change time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.LAST_PHASE_CHANGE_TIME, lastPhaseChangeTime);

    // Write the last phase applicability change time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.LAST_PHASE_APPLICABILITY_CHANGE_TIME,
        lastPhaseApplicabilityChangeTime);

    // Write the last pedestrian phase time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.LAST_PEDESTRIAN_PHASE_TIME, lastPedPhaseTime);

    // Write the current phase to NBT if non-null
    if (currentPhase != null) {
      compound.setTag(TrafficSignalControllerNBTKeys.CURRENT_PHASE, currentPhase.toNBT());
    } else {
      compound.removeTag(TrafficSignalControllerNBTKeys.CURRENT_PHASE);
    }

    // Write the current fault message to NBT
    compound.setString(TrafficSignalControllerNBTKeys.CURRENT_FAULT_MESSAGE, currentFaultMessage);

    // Write the nightly fallback to flash mode setting to NBT
    compound.setBoolean(TrafficSignalControllerNBTKeys.NIGHTLY_FALLBACK_FLASH_MODE,
        nightlyFallbackToFlashMode);

    // Write the power loss fallback to flash mode setting to NBT
    compound.setBoolean(TrafficSignalControllerNBTKeys.POWER_LOSS_FALLBACK_FLASH_MODE,
        powerLossFallbackToFlashMode);

    // Write the overlap pedestrian signals setting to NBT
    compound.setBoolean(TrafficSignalControllerNBTKeys.OVERLAP_PEDESTRIAN_SIGNALS,
        overlapPedestrianSignals);

    // Write the lead pedestrian interval time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.LEAD_PEDESTRIAN_INTERVAL_TIME,
        leadPedestrianIntervalTime);

    // Write the red+amber time, only while it is on
    if (redAmberTime > 0) {
      compound.setLong(TrafficSignalControllerNBTKeys.RED_AMBER_TIME, redAmberTime);
    }

    // Write the green flash time, only while it is on
    if (greenFlashTime > 0) {
      compound.setLong(TrafficSignalControllerNBTKeys.GREEN_FLASH_TIME, greenFlashTime);
    }

    // Write the all red flash setting to NBT
    compound.setBoolean(TrafficSignalControllerNBTKeys.ALL_RED_FLASH, allRedFlash);

    // Write the start-up flash deadline to NBT, only while one is running
    if (startupFlashUntilTick != 0L) {
      compound.setLong(TrafficSignalControllerNBTKeys.STARTUP_FLASH_UNTIL, startupFlashUntilTick);
    }

    // Write the ramp meter night mode to NBT
    compound.setInteger(TrafficSignalControllerNBTKeys.RAMP_METER_NIGHT_MODE, rampMeterNightMode);

    // Write the yellow time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.YELLOW_TIME, yellowTime);

    // Write the flashing don't walk time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.FLASH_DONT_WALK_TIME, flashDontWalkTime);

    // Write the all red time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.ALL_RED_TIME, allRedTime);

    // Write the minimum requestable service time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.MIN_REQUESTABLE_SERVICE_TIME,
        minRequestableServiceTime);

    // Write the maximum requestable service time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.MAX_REQUESTABLE_SERVICE_TIME,
        maxRequestableServiceTime);

    // Write the minimum green time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.MIN_GREEN_TIME, minGreenTime);

    // Write the maximum green time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.MAX_GREEN_TIME, maxGreenTime);

    // Write the secondary minimum green time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.MIN_GREEN_TIME_SECONDARY,
        minGreenTimeSecondary);

    // Write the secondary maximum green time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.MAX_GREEN_TIME_SECONDARY,
        maxGreenTimeSecondary);

    // Write the dedicated pedestrian signal time to NBT
    compound.setLong(TrafficSignalControllerNBTKeys.DEDICATED_PED_SIGNAL_TIME,
        dedicatedPedSignalTime);

    // Pattern select: nothing at all for a controller with no switch that is not ADVANCED.
    if (patternSwitches.isEmpty()) {
      compound.removeTag(TrafficSignalControllerNBTKeys.PATTERN_SWITCHES);
      compound.removeTag(TrafficSignalControllerNBTKeys.PATTERN_SWITCH_ON);
    } else {
      int[] switchCoords = new int[patternSwitches.size() * 3];
      for (int i = 0; i < patternSwitches.size(); i++) {
        BlockPos switchPos = patternSwitches.get(i);
        switchCoords[i * 3] = switchPos.getX();
        switchCoords[i * 3 + 1] = switchPos.getY();
        switchCoords[i * 3 + 2] = switchPos.getZ();
      }
      compound.setIntArray(TrafficSignalControllerNBTKeys.PATTERN_SWITCHES, switchCoords);
      compound.setBoolean(TrafficSignalControllerNBTKeys.PATTERN_SWITCH_ON, patternSwitchOn);
    }
    if (runningPatternSlot >= 0) {
      compound.setInteger(TrafficSignalControllerNBTKeys.RUNNING_PATTERN, runningPatternSlot + 1);
    } else {
      compound.removeTag(TrafficSignalControllerNBTKeys.RUNNING_PATTERN);
    }

    // Write the ADVANCED-mode programmed phase plan only when one exists, so ordinary controllers
    // add no NBT overhead. Remove any stale tag when the plan has been cleared.
    if (programmedPhasePlan != null) {
      compound.setTag(TrafficSignalControllerNBTKeys.ADVANCED_PLAN, programmedPhasePlan.toNBT());
    } else {
      compound.removeTag(TrafficSignalControllerNBTKeys.ADVANCED_PLAN);
    }

    // The ring stage the ADVANCED engine is serving, saved with the phase on display so that a
    // chunk load can take it up without changing what the street shows (takeOverAfterChunkLoad).
    // Before the first tick after a load it is the one read back, written again as it was.
    RingBarrierState.ServedState served = null;
    if (operatingMode == TrafficSignalControllerMode.ADVANCED && currentPhase != null) {
      served = advancedRuntime != null ? advancedRuntime.servedState() : savedServedState;
    }
    if (served != null) {
      compound.setTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME, served.toNBT());
    } else {
      compound.removeTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME);
    }

    // Write the upgrade previous NBT data format flag to NBT
    compound.setBoolean(TrafficSignalControllerNBTKeys.UPGRADED_PREVIOUS_NBT_FORMAT,
        upgradedPreviousNBTFormat);

    // Data in the previous format that has not been imported is written back as it was read. A save
    // starts from an empty compound, so it would otherwise be lost.
    if (!upgradedPreviousNBTFormat && previousNbt != null && previousNbt != compound) {
      for (String key : TrafficSignalControllerNBTKeys.V1_KEY_LIST) {
        if (previousNbt.hasKey(key) && !compound.hasKey(key)) {
          compound.setTag(key, previousNbt.getTag(key).copy());
        }
      }
    }

    // Return the NBT tag compound with previous NBT data format removed
    if (upgradedPreviousNBTFormat && hasPreviousNBTDataFormat(compound)) {
      removePreviousNBTDataFormat(compound);
      LOGGER.debug(
          "Removed previous NBT data format from traffic signal controller at " + getPos());
    }
    return compound;
  }

  /**
   * What the clients are sent: the controller without the phases the server runs. The cached
   * phases name every head of the junction some twenty times over, and nothing on a client reads
   * them, the phase on display or the ring stage. A copy of the controller made from a client's
   * tile entity rebuilds its phases on its first tick.
   *
   * @return the tag for the clients
   */
  @Override
  public NBTTagCompound getUpdateTag() {
    NBTTagCompound tag = super.getUpdateTag();
    tag.removeTag(TrafficSignalControllerNBTKeys.CACHED_PHASES);
    tag.removeTag(TrafficSignalControllerNBTKeys.CACHED_PHASES_FORMAT);
    tag.removeTag(TrafficSignalControllerNBTKeys.CURRENT_PHASE);
    tag.removeTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME);
    for (String key : TrafficSignalControllerNBTKeys.V1_KEY_LIST) {
      tag.removeTag(key);
    }
    return tag;
  }

  /**
   * Utility method which returns a boolean indicating whether the provided {@link NBTTagCompound}
   * has the previous NBT data format.
   *
   * @param compound The {@link NBTTagCompound} to check for the previous NBT data format.
   *
   * @return {@code true} if the provided {@link NBTTagCompound} has the previous NBT data format,
   *     {@code false} otherwise.
   *
   * @since 2.0
   */
  public static boolean hasPreviousNBTDataFormat(NBTTagCompound compound) {

    // Check for any previous NBT data format keys
    boolean previousNBTDataFormatFound = false;
    for (String key : TrafficSignalControllerNBTKeys.V1_KEY_LIST) {
      if (compound.hasKey(key)) {
        previousNBTDataFormatFound = true;
        break;
      }
    }

    return previousNBTDataFormatFound;
  }

  /**
   * Utility method which removes the previous NBT data format from the provided
   * {@link NBTTagCompound}.
   *
   * @param compound The {@link NBTTagCompound} to remove the previous NBT data format from.
   *
   * @since 2.0
   */
  public static void removePreviousNBTDataFormat(NBTTagCompound compound) {

    // Remove any previous NBT data format keys
    for (String key : TrafficSignalControllerNBTKeys.V1_KEY_LIST) {
      if (compound.hasKey(key)) {
        compound.removeTag(key);
      }
    }
  }

  /**
   * Utility method which imports a previous NBT data formatted circuit
   * ({@link PreviousFormatTrafficSignalCircuit}) to the current/new format circuit
   * ({@link TrafficSignalControllerCircuit}) and adds it to the traffic signal controller's
   * {@link TrafficSignalControllerCircuits} list, {@link #circuits}.
   *
   * @param linkWorld           The {@link World} to link the imported circuit to.
   * @param importSourceCircuit The {@link PreviousFormatTrafficSignalCircuit} to import the
   *                            previous NBT data formatted circuit
   *                            ({@link PreviousFormatTrafficSignalCircuit}) from.
   *
   * @since 2.0
   */
  public void importPreviousNBTDataFormatCircuit(World linkWorld,
      PreviousFormatTrafficSignalCircuit importSourceCircuit) {
    circuits.addCircuit(convertPreviousNBTDataFormatCircuit(linkWorld, importSourceCircuit));
  }

  /**
   * Converts one circuit of the previous NBT data format without adding it to the controller.
   *
   * @param linkWorld           the {@link World} the circuit's devices are in
   * @param importSourceCircuit the circuit in the previous format
   *
   * @return the circuit in the present format
   */
  private static TrafficSignalControllerCircuit convertPreviousNBTDataFormatCircuit(World linkWorld,
      PreviousFormatTrafficSignalCircuit importSourceCircuit) {
    // Create import destination circuit object
    TrafficSignalControllerCircuit importDestinationCircuit = new TrafficSignalControllerCircuit();

    // Get signal lists from imported old circuit
    List<BlockPos> importedAheadSignals = importSourceCircuit.getAheadSignals();
    LOGGER.debug("importedAheadSignals: " + importedAheadSignals.size());
    List<BlockPos> importedLeftSignals = importSourceCircuit.getLeftSignals();
    LOGGER.debug("importedLeftSignals: " + importedLeftSignals.size());
    List<BlockPos> importedHybridLeftSignals = importSourceCircuit.getHybridLeftSignals();
    LOGGER.debug("importedHybridLeftSignals: " + importedHybridLeftSignals.size());
    List<BlockPos> importedRightSignals = importSourceCircuit.getRightSignals();
    LOGGER.debug("importedRightSignals: " + importedRightSignals.size());
    List<BlockPos> importedPedestrianSignals = importSourceCircuit.getPedestrianSignals();
    LOGGER.debug("importedPedestrianSignals: " + importedPedestrianSignals.size());
    List<BlockPos> importedProtectedSignals = importSourceCircuit.getProtectedSignals();
    LOGGER.debug("importedProtectedSignals: " + importedProtectedSignals.size());
    List<BlockPos> importedSensors = importSourceCircuit.getSensors();
    LOGGER.debug("importedSensors: " + importedSensors.size());

    // Loop through lists and add to new circuit format with proper facing direction and/or APS list
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedSensors, true);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedRightSignals, false);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedProtectedSignals, false);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedPedestrianSignals, false);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedHybridLeftSignals, false);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedAheadSignals, false);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedLeftSignals, false);
    importDestinationCircuit.tryLinkDevicesMigration(linkWorld, importedPedestrianSignals, false);

    LOGGER.debug("Imported circuit with " + importDestinationCircuit.getSize() + " devices.");
    return importDestinationCircuit;
  }

  /**
   * Utility method which imports the previous NBT data format from the provided
   * {@link NBTTagCompound}.
   *
   * @param importWorld The {@link World} to link the imported circuit to.
   * @param compound    The {@link NBTTagCompound} to import the previous NBT data format from.
   *
   * @since 2.0
   */
  public void importPreviousNBTDataFormat(World importWorld, NBTTagCompound compound) {

    // Import serialized signals list (if present)
    if (compound.hasKey(TrafficSignalControllerNBTKeys.V1_KEY_SERIALIZED_SIGNAL_CIRCUIT_LIST)) {
      LOGGER.debug("Importing previous NBT data format...");
      String serializedSignalCircuitList = compound.getString(
          TrafficSignalControllerNBTKeys.V1_KEY_SERIALIZED_SIGNAL_CIRCUIT_LIST);
      String[] serializedSignalCircuits = serializedSignalCircuitList.split(
          TrafficSignalControllerNBTKeys.V1_SERIALIZED_SIGNAL_CIRCUIT_LIST_SEPARATOR);
      // Converted first and added together, so that a circuit that cannot be read leaves the
      // controller as it was rather than with half of its circuits.
      List<TrafficSignalControllerCircuit> converted = new java.util.ArrayList<>();
      for (String serializedSignalCircuit : serializedSignalCircuits) {
        PreviousFormatTrafficSignalCircuit importedCircuit = new PreviousFormatTrafficSignalCircuit(
            serializedSignalCircuit);
        converted.add(convertPreviousNBTDataFormatCircuit(importWorld, importedCircuit));
      }
      converted.forEach(circuits::addCircuit);
      LOGGER.debug("Imported " + circuits.getCircuitCount() + " circuits.");
    } else {
      LOGGER.debug("No previous NBT data formatted circuits to import.");
    }

    // Import mode
    if (compound.hasKey(TrafficSignalControllerNBTKeys.V1_KEY_CURRENT_MODE)) {
      int previousMode = compound.getInteger(TrafficSignalControllerNBTKeys.V1_KEY_CURRENT_MODE);
      if (previousMode == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_FLASH) {
        mode = TrafficSignalControllerMode.FLASH;
      } else if (previousMode == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_STANDARD) {
        mode = TrafficSignalControllerMode.NORMAL;
      } else if (previousMode
          == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_STANDARD_FLASH_NIGHT) {
        mode = TrafficSignalControllerMode.NORMAL;
        nightlyFallbackToFlashMode = true;
      } else if (previousMode
          == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_STANDARD_FLASH_NO_POWER) {
        mode = TrafficSignalControllerMode.NORMAL;
        powerLossFallbackToFlashMode = true;
      } else if (previousMode
          == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_STANDARD_FLASH_NO_POWER_NIGHT) {
        mode = TrafficSignalControllerMode.NORMAL;
        nightlyFallbackToFlashMode = true;
        powerLossFallbackToFlashMode = true;
      } else if (previousMode == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_METER) {
        mode = TrafficSignalControllerMode.RAMP_METER_FULL_TIME;
      } else if (previousMode == TrafficSignalControllerNBTKeys.V1_CURRENT_MODE_REQUESTABLE) {
        mode = TrafficSignalControllerMode.REQUESTABLE;
      } else {
        mode = TrafficSignalControllerMode.FORCED_FAULT;
      }
    } else {
      LOGGER.debug("No previous NBT data formatted mode to import.");
    }
  }

  // endregion

  // region: Getters and Setters

  /**
   * Gets the traffic signal controller's fallback to flash mode at night setting.
   *
   * @return true if the traffic signal controller's fallback to flash mode at night is enabled,
   *     false otherwise
   *
   * @since 2.0
   */
  public boolean getNightlyFallbackToFlashMode() {
    return nightlyFallbackToFlashMode;
  }

  /**
   * Sets the traffic signal controller's fallback to flash mode at night setting.
   *
   * @param nightlyFallbackToFlashMode true if the traffic signal controller's fallback to flash
   *                                   mode at night setting should be enabled, false otherwise
   *
   * @since 2.0
   */
  public void setNightlyFallbackToFlashMode(boolean nightlyFallbackToFlashMode) {
    if (this.nightlyFallbackToFlashMode != nightlyFallbackToFlashMode) {
      this.nightlyFallbackToFlashMode = nightlyFallbackToFlashMode;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's fallback to flash during power loss setting.
   *
   * @return true if the traffic signal controller's fallback to flash during power loss setting is
   *     enabled, false otherwise
   *
   * @since 2.0
   */
  public boolean getPowerLossFallbackToFlashMode() {
    return powerLossFallbackToFlashMode;
  }

  /**
   * Sets the traffic signal controller's fallback to flash during power loss setting.
   *
   * @param powerLossFallbackToFlashMode true if the traffic signal controller's fallback to flash
   *                                     during power loss setting should be enabled, false
   *                                     otherwise
   *
   * @since 2.0
   */
  public void setPowerLossFallbackToFlashMode(boolean powerLossFallbackToFlashMode) {
    if (this.powerLossFallbackToFlashMode != powerLossFallbackToFlashMode) {
      this.powerLossFallbackToFlashMode = powerLossFallbackToFlashMode;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's overlap pedestrian signals setting.
   *
   * @return true if the traffic signal controller's overlap pedestrian signals setting is enabled,
   *     false otherwise
   *
   * @since 2.0
   */
  public boolean getOverlapPedestrianSignals() {
    return overlapPedestrianSignals;
  }

  /**
   * Sets the traffic signal controller's overlap pedestrian signals setting.
   *
   * @param overlapPedestrianSignals true if the traffic signal controller's overlap pedestrian
   *                                 signals setting should be enabled, false otherwise
   *
   * @since 2.0
   */
  public void setOverlapPedestrianSignals(boolean overlapPedestrianSignals) {
    if (this.overlapPedestrianSignals != overlapPedestrianSignals) {
      this.overlapPedestrianSignals = overlapPedestrianSignals;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's lead pedestrian interval time.
   *
   * @return the lead pedestrian interval time in ticks (0 = disabled)
   *
   * @since 2.0
   */
  public long getLeadPedestrianIntervalTime() {
    return leadPedestrianIntervalTime;
  }

  /**
   * Sets the traffic signal controller's lead pedestrian interval time.
   *
   * @param leadPedestrianIntervalTime the lead pedestrian interval time in ticks (0 = disabled)
   *
   * @since 2.0
   */
  public void setLeadPedestrianIntervalTime(long leadPedestrianIntervalTime) {
    if (this.leadPedestrianIntervalTime != leadPedestrianIntervalTime) {
      this.leadPedestrianIntervalTime = leadPedestrianIntervalTime;
      resetController(false, true);
    }
  }

  /**
   * Gets the red+amber time: how long heads about to turn green show red and amber first.
   *
   * @return the red+amber time in ticks (0 = off)
   *
   * @since 2026.10
   */
  public long getRedAmberTime() {
    return redAmberTime;
  }

  /**
   * Sets the red+amber time. Zero turns red+amber off.
   *
   * @param redAmberTime the red+amber time in ticks (0 = off)
   *
   * @since 2026.10
   */
  public void setRedAmberTime(long redAmberTime) {
    long clamped = Math.max(0L, redAmberTime);
    if (this.redAmberTime != clamped) {
      this.redAmberTime = clamped;
      resetController(false, true);
    }
  }

  /**
   * Gets the green flash time: how much of the end of each green flashes before its yellow.
   *
   * @return the green flash time in ticks (0 = off)
   *
   * @since 2026.10
   */
  public long getGreenFlashTime() {
    return greenFlashTime;
  }

  /**
   * Sets the green flash time. Zero turns the green flash off.
   *
   * @param greenFlashTime the green flash time in ticks (0 = off)
   *
   * @since 2026.10
   */
  public void setGreenFlashTime(long greenFlashTime) {
    long clamped = Math.max(0L, greenFlashTime);
    if (this.greenFlashTime != clamped) {
      this.greenFlashTime = clamped;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's all red flash setting.
   *
   * @return true if all red flash is enabled, false otherwise
   *
   * @since 2.0
   */
  public boolean getAllRedFlash() {
    return allRedFlash;
  }

  /**
   * Sets the traffic signal controller's all red flash setting.
   *
   * @param allRedFlash true to enable all red flash, false for standard yellow/red flash
   *
   * @since 2.0
   */
  public void setAllRedFlash(boolean allRedFlash) {
    if (this.allRedFlash != allRedFlash) {
      this.allRedFlash = allRedFlash;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's ramp meter night mode.
   *
   * @return the ramp meter night mode (0=GREEN, 1=FLASH, 2=OFF)
   *
   * @since 2.0
   */
  public int getRampMeterNightMode() {
    return rampMeterNightMode;
  }

  /**
   * Sets the traffic signal controller's ramp meter night mode.
   *
   * @param rampMeterNightMode the ramp meter night mode (0=GREEN, 1=FLASH, 2=OFF)
   *
   * @since 2.0
   */
  public void setRampMeterNightMode(int rampMeterNightMode) {
    if (this.rampMeterNightMode != rampMeterNightMode) {
      this.rampMeterNightMode = rampMeterNightMode;
      resetController(false, true);
    }
  }

  /**
   * Gets a human-readable name for the current ramp meter night mode.
   *
   * @return the ramp meter night mode name
   *
   * @since 2.0
   */
  public String getRampMeterNightModeName() {
    switch (rampMeterNightMode) {
      case 1: return "Flash";
      case 2: return "Off";
      default: return "Green";
    }
  }

  /**
   * Gets the traffic signal controller's yellow time.
   *
   * @return the yellow time in ticks
   *
   * @since 2.0
   */
  public long getYellowTime() {
    return yellowTime;
  }

  /**
   * Sets the traffic signal controller's yellow time.
   *
   * @param yellowTime the yellow time in ticks
   *
   * @since 2.0
   */
  public void setYellowTime(long yellowTime) {
    if (this.yellowTime != yellowTime) {
      this.yellowTime = yellowTime;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's all red time.
   *
   * @return the all red time in ticks
   *
   * @since 2.0
   */
  public long getAllRedTime() {
    return allRedTime;
  }

  /**
   * Sets the traffic signal controller's all red time.
   *
   * @param allRedTime the all red time in ticks
   *
   * @since 2.0
   */
  public void setAllRedTime(long allRedTime) {
    if (this.allRedTime != allRedTime) {
      this.allRedTime = allRedTime;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's flash don't walk time.
   *
   * @return the flash don't walk time in ticks
   *
   * @since 2.0
   */
  public long getFlashDontWalkTime() {
    return flashDontWalkTime;
  }

  /**
   * Sets the traffic signal controller's flash don't walk time.
   *
   * @param flashDontWalkTime the flash don't walk time in ticks
   *
   * @since 2.0
   */
  public void setFlashDontWalkTime(long flashDontWalkTime) {
    if (this.flashDontWalkTime != flashDontWalkTime) {
      this.flashDontWalkTime = flashDontWalkTime;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's dedicated pedestrian signal time.
   *
   * @return the dedicated pedestrian signal time in ticks
   *
   * @since 2.0
   */
  public long getDedicatedPedSignalTime() {
    return dedicatedPedSignalTime;
  }

  /**
   * Sets the traffic signal controller's dedicated pedestrian signal time.
   *
   * @param dedicatedPedSignalTime the dedicated pedestrian signal time in ticks
   *
   * @since 2.0
   */
  public void setDedicatedPedSignalTime(long dedicatedPedSignalTime) {
    if (this.dedicatedPedSignalTime != dedicatedPedSignalTime) {
      this.dedicatedPedSignalTime = dedicatedPedSignalTime;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's minimum green time.
   *
   * @return the minimum green time in ticks
   *
   * @since 2.0
   */
  public long getMinGreenTime() {
    return minGreenTime;
  }

  /**
   * Sets the traffic signal controller's minimum green time.
   *
   * @param minGreenTime the minimum green time in ticks
   *
   * @since 2.0
   */
  public void setMinGreenTime(long minGreenTime) {
    if (this.minGreenTime != minGreenTime) {
      this.minGreenTime = minGreenTime;
      maxGreenTime = Math.max(maxGreenTime, minGreenTime);
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's maximum green time.
   *
   * @return the maximum green time in ticks
   *
   * @since 2.0
   */
  public long getMaxGreenTime() {
    return maxGreenTime;
  }

  /**
   * Sets the traffic signal controller's maximum green time.
   *
   * @param maxGreenTime the maximum green time in ticks
   *
   * @since 2.0
   */
  public void setMaxGreenTime(long maxGreenTime) {
    if (this.maxGreenTime != maxGreenTime) {
      this.maxGreenTime = maxGreenTime;
      minGreenTime = Math.min(minGreenTime, maxGreenTime);
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's secondary minimum green time.
   *
   * @return the secondary minimum green time in ticks
   *
   * @since 2.0
   */
  public long getMinGreenTimeSecondary() {
    return minGreenTimeSecondary;
  }

  /**
   * Sets the traffic signal controller's secondary minimum green time.
   *
   * @param minGreenTimeSecondary the secondary minimum green time in ticks
   *
   * @since 2.0
   */
  public void setMinGreenTimeSecondary(long minGreenTimeSecondary) {
    if (this.minGreenTimeSecondary != minGreenTimeSecondary) {
      this.minGreenTimeSecondary = minGreenTimeSecondary;
      maxGreenTimeSecondary = Math.max(maxGreenTimeSecondary, minGreenTimeSecondary);
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's secondary maximum green time.
   *
   * @return the secondary maximum green time in ticks
   *
   * @since 2.0
   */
  public long getMaxGreenTimeSecondary() {
    return maxGreenTimeSecondary;
  }

  /**
   * Sets the traffic signal controller's secondary maximum green time.
   *
   * @param maxGreenTimeSecondary the secondary maximum green time in ticks
   *
   * @since 2.0
   */
  public void setMaxGreenTimeSecondary(long maxGreenTimeSecondary) {
    if (this.maxGreenTimeSecondary != maxGreenTimeSecondary) {
      this.maxGreenTimeSecondary = maxGreenTimeSecondary;
      minGreenTimeSecondary = Math.min(minGreenTimeSecondary, maxGreenTimeSecondary);
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's minimum requestable service time.
   *
   * @return the minimum requestable service time in ticks
   *
   * @since 2026.9.9
   */
  public long getMinRequestableServiceTime() {
    return minRequestableServiceTime;
  }

  /**
   * Sets the traffic signal controller's minimum requestable service time. The value is clamped
   * into {@link #REQUESTABLE_SERVICE_FLOOR}..{@link #REQUESTABLE_SERVICE_CEILING} and then held at
   * or below the current maximum.
   *
   * <p>The clamp lives here rather than in the packet handlers because min-not-above-max is an
   * invariant of the pair, not of one input path: the ticker samples demand only once the minimum
   * has elapsed and cuts service off at the maximum, so a crossed pair would end the service green
   * the instant it became eligible. Every caller — cycle button, typed field, clipboard paste —
   * therefore gets the same guarantee.
   *
   * @param minRequestableServiceTime the minimum requestable service time in ticks
   *
   * @since 2026.9.9
   */
  public void setMinRequestableServiceTime(long minRequestableServiceTime) {
    long clamped = Math.max(REQUESTABLE_SERVICE_FLOOR,
        Math.min(REQUESTABLE_SERVICE_CEILING, minRequestableServiceTime));
    clamped = Math.min(clamped, maxRequestableServiceTime);
    if (this.minRequestableServiceTime != clamped) {
      this.minRequestableServiceTime = clamped;
      resetController(false, true);
    }
  }

  /**
   * Gets the traffic signal controller's maximum requestable service time.
   *
   * @return the maximum requestable service time in ticks
   *
   * @since 2026.9.9
   */
  public long getMaxRequestableServiceTime() {
    return maxRequestableServiceTime;
  }

  /**
   * Sets the traffic signal controller's maximum requestable service time. The value is clamped
   * into {@link #REQUESTABLE_SERVICE_FLOOR}..{@link #REQUESTABLE_SERVICE_CEILING} and then held at
   * or above the current minimum.
   *
   * <p>See {@link #setMinRequestableServiceTime(long)} for why the pair is kept ordered here
   * rather than at each call site.
   *
   * @param maxRequestableServiceTime the maximum requestable service time in ticks
   *
   * @since 2026.9.9
   */
  public void setMaxRequestableServiceTime(long maxRequestableServiceTime) {
    long clamped = Math.max(REQUESTABLE_SERVICE_FLOOR,
        Math.min(REQUESTABLE_SERVICE_CEILING, maxRequestableServiceTime));
    clamped = Math.max(clamped, minRequestableServiceTime);
    if (this.maxRequestableServiceTime != clamped) {
      this.maxRequestableServiceTime = clamped;
      resetController(false, true);
    }
  }

  /**
   * Gets the ADVANCED-mode programmed phase plan, or {@code null} if the controller has never been
   * configured for advanced operation.
   *
   * @return the programmed phase plan, or {@code null}
   *
   * @since 2026.6
   */
  public TrafficSignalProgrammedPhasePlan getProgrammedPhasePlan() {
    return programmedPhasePlan;
  }

  /**
   * Gets the ADVANCED-mode programmed phase plan, creating a fresh default 8-phase plan if one does
   * not yet exist. Used by the ADVANCED ticker and the CSM ASC-3 programming GUI, which always need
   * a plan to operate on.
   *
   * @return the (possibly newly created) programmed phase plan
   *
   * @since 2026.6
   */
  public TrafficSignalProgrammedPhasePlan getOrCreateProgrammedPhasePlan() {
    if (programmedPhasePlan == null) {
      programmedPhasePlan = TrafficSignalProgrammedPhasePlan.createDefault();
      markDirtySync(getWorld(), getPos());
    }
    return programmedPhasePlan;
  }

  /**
   * Applies a single edit to the ADVANCED (NEMA) program from the CSM ASC-3 GUI. See
   * {@link AdvancedSignalControllerConfigPacket} for the action vocabulary. After a recognized edit
   * the controller resets (rebuilding its ring-and-barrier runtime) and re-syncs to clients.
   *
   * @param action the field/operation name
   * @param index  the phase number or preempt index (where applicable)
   * @param value  the new value (ticks, enum ordinal, circuit index, phase number, or 0/1)
   *
   * @since 2026.6
   */
  public void applyAdvancedConfig(String action, int index, long value) {
    applyAdvancedConfig(action, index, value, 0);
  }

  /**
   * Applies one configuration action from the ADVANCED panel.
   *
   * @param action the action name
   * @param index  the action's index argument, where it has one
   * @param value  the action's value argument
   * @param slot   which coordination pattern the action applies to, for the settings that have
   *               one per time-of-day slot; ignored by everything else
   */
  public void applyAdvancedConfig(String action, int index, long value, int slot) {
    TrafficSignalProgrammedPhasePlan plan = getOrCreateProgrammedPhasePlan();
    // Choosing a pattern is operating the controller, not reprogramming it: no restart. The
    // running engine takes the new choice up at its next cycle boundary, or at its next barrier
    // when the plan says so.
    if ("co.manualSlot".equals(action)) {
      setManualPattern((int) value);
      return;
    }
    if ("co.changeAtBarrier".equals(action)) {
      plan.setPatternChangeAtBarrier(value != 0);
      markDirtySync(getWorld(), getPos());
      syncServerToClient(getWorld());
      return;
    }
    if ("co.switchSlot".equals(action)) {
      plan.setSwitchPatternSlot((int) value);
      markDirtySync(getWorld(), getPos());
      syncServerToClient(getWorld());
      return;
    }
    TrafficSignalProgrammedPhase phase = plan.getPhase(index);
    boolean changed = true;
    switch (action) {
      case "loadTemplate":
        plan.loadStandardEightPhase(circuits, getWorld());
        break;
      case "ph.enabled":
        if (phase != null) {
          phase.setEnabled(value != 0);
        }
        break;
      case "ph.circuit":
        if (phase != null) {
          phase.setCircuitIndex((int) value);
        }
        break;
      case "ph.movement":
        if (phase != null) {
          phase.setMovement(TrafficSignalPhaseMovement.fromNBT((int) value));
        }
        break;
      case "ph.flash":
        if (phase != null) {
          phase.setFlashOverride(TrafficSignalFlashOverride.fromNBT((int) value));
        }
        break;
      case "ph.recall":
        if (phase != null) {
          phase.setRecallMode(TrafficSignalRecallMode.fromNBT((int) value));
        }
        break;
      case "ph.pedRecall":
        if (phase != null) {
          phase.setPedRecall(value != 0);
        }
        break;
      case "ph.pedOpts":
        if (phase != null) {
          // Combined ped-recall (bit 0) + rest-in-walk (bit 1).
          phase.setPedRecall((value & 1L) != 0L);
          phase.setRestInWalk((value & 2L) != 0L);
        }
        break;
      case "ph.phaseOpts":
        if (phase != null) {
          // Combined dual-entry (bit 0) + conditional-service (bit 1).
          phase.setDualEntry((value & 1L) != 0L);
          phase.setConditionalService((value & 2L) != 0L);
        }
        break;
      case "ph.lockCall":
        if (phase != null) {
          phase.setLockCall(value != 0);
        }
        break;
      case "ph.minGreen":
        if (phase != null) {
          phase.setMinGreen(clampTicks(value));
        }
        break;
      case "ph.passage":
        if (phase != null) {
          phase.setPassage(clampTicks(value));
        }
        break;
      case "ph.maxGreen":
        if (phase != null) {
          phase.setMaxGreen(clampTicks(value));
        }
        break;
      case "ph.yellow":
        if (phase != null) {
          phase.setYellow(clampTicks(value));
        }
        break;
      case "ph.redClear":
        if (phase != null) {
          phase.setRedClear(clampTicks(value));
        }
        break;
      case "ph.walk":
        if (phase != null) {
          phase.setWalk(clampTicks(value));
        }
        break;
      case "ph.pedClear":
        if (phase != null) {
          phase.setPedClear(clampTicks(value));
        }
        break;
      case "ph.dlyGreen":
        if (phase != null) {
          phase.setDelayedGreen(clampTicks(value));
        }
        break;
      case "ph.permPhase":
        if (phase != null) {
          // 0 = protected-only; otherwise the opposing-through phase number (clamped 0..8).
          int pp = (int) value;
          phase.setPermissivePhase(Math.max(0,
              Math.min(TrafficSignalProgrammedPhasePlan.PHASE_COUNT, pp)));
        }
        break;
      case "ph.exclusion":
        if (phase != null) {
          // One partner per phase from the panel (0 = none), kept both ways round so either
          // phase's row shows the pair; a hand-written list in NBT may still hold several.
          int partner = (int) Math.max(0,
              Math.min(TrafficSignalProgrammedPhasePlan.PHASE_COUNT, value));
          int self = phase.getPhaseNumber();
          for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
            TrafficSignalProgrammedPhase other = plan.getPhase(n);
            if (other != null && other != phase && phase.excludes(n)) {
              other.setExclusionMask(other.getExclusionMask() & ~(1 << self));
            }
          }
          if (partner == 0 || partner == self) {
            phase.setExclusionMask(0);
          } else {
            phase.setExclusionMask(1 << partner);
            TrafficSignalProgrammedPhase other = plan.getPhase(partner);
            if (other != null) {
              other.setExclusionMask(other.getExclusionMask() | (1 << self));
            }
          }
        }
        break;
      case "ph.max2":
        if (phase != null) {
          phase.setMax2(clampTicks(value));
        }
        break;
      case "ph.bikeMinGreen":
        if (phase != null) {
          phase.setBikeMinGreen(clampTicks(value));
        }
        break;
      case "ph.addedInitial":
        if (phase != null) {
          phase.setAddedInitial(clampTicks(value));
        }
        break;
      case "ph.maxInitial":
        if (phase != null) {
          phase.setMaxInitial(clampTicks(value));
        }
        break;
      case "ph.minGap":
        if (phase != null) {
          phase.setMinGap(clampTicks(value));
        }
        break;
      case "ph.timeB4Reduce":
        if (phase != null) {
          phase.setTimeBeforeReduce(clampTicks(value));
        }
        break;
      case "ph.timeToReduce":
        if (phase != null) {
          phase.setTimeToReduce(clampTicks(value));
        }
        break;
      case "co.mode":
        plan.getCoordination(slot).setMode(TrafficSignalCoordinationMode.fromNBT((int) value));
        break;
      case "co.cycle":
        plan.getCoordination(slot).setCycleLength(clampTicks(value));
        break;
      case "co.offset":
        plan.getCoordination(slot).setOffset(clampTicks(value));
        break;
      case "co.split":
        plan.getCoordination(slot).setSplit(index, clampTicks(value));
        break;
      case "co.coordToggle":
        if (validPhaseNumber(value)) {
          plan.getCoordination(slot).setCoordinatedPhases(
              toggleInArray(plan.getCoordination(slot).getCoordinatedPhases(), (int) value));
        }
        break;
      case "co.omitToggle": {
        // Toggles whether the pattern omits a phase (value: the phase number).
        TrafficSignalCoordinationPlan pattern = plan.getCoordination(slot);
        pattern.setPhaseOmitted((int) value, !pattern.isPhaseOmitted((int) value));
        break;
      }
      case "co.max2Toggle": {
        // Toggles whether the pattern times MAX 2 on a phase (value: the phase number).
        TrafficSignalCoordinationPlan pattern = plan.getCoordination(slot);
        pattern.setMax2Phase((int) value, !pattern.isMax2Phase((int) value));
        break;
      }
      case "co.recall": {
        // The pattern's recall for phase `index`: -1 as programmed, else a recall mode ordinal.
        TrafficSignalRecallMode[] modes = TrafficSignalRecallMode.values();
        plan.getCoordination(slot).setRecallOverride(index,
            value >= 0 && value < modes.length ? modes[(int) value] : null);
        break;
      }
      case "pri.enabled":
        plan.getPriority(index).setEnabled(value != 0);
        break;
      case "pri.circuit":
        plan.getPriority(index).setTriggerCircuitIndex(
            (int) Math.max(-1L, Math.min(circuits.getCircuitCount() - 1L, value)));
        break;
      case "pri.movement": {
        TrafficSignalPhaseMovement[] movements = TrafficSignalPhaseMovement.values();
        int ordinal = (int) value;
        plan.getPriority(index).setTriggerMovement(
            ordinal >= 0 && ordinal < movements.length ? movements[ordinal] : null);
        plan.getPriority(index).setTriggerOnDetectors(false);
        break;
      }
      case "pri.phase":
        plan.getPriority(index).setTransitPhase((int) value);
        break;
      case "pri.extension":
        plan.getPriority(index).setMaxExtension(clampTicks(value));
        break;
      case "pri.earlyReturn":
        plan.getPriority(index).setMaxEarlyReturn(clampTicks(value));
        break;
      case "pri.minCycles":
        plan.getPriority(index).setMinCyclesBetweenGrants((int) value);
        break;
      case "pri.detectors":
        // The trigger circuit's preempt detectors, seeing a bus, call priority instead of its zone.
        plan.getPriority(index).setTriggerOnDetectors(value != 0);
        break;
      case "pri.queueJump":
        plan.getPriority(index).setQueueJump(value);
        break;
      case "co.todEnabled":
        plan.setTimeOfDayPatterns(value != 0);
        break;
      case "co.todStart":
        plan.getCoordinationSchedule().setStartHour(index, (int) value);
        break;
      case "pe.add":
        if (plan.getPreempts().size() < TrafficSignalProgrammedPhasePlan.MAX_PREEMPTS) {
          plan.getPreempts().add(new TrafficSignalPreempt());
        }
        break;
      case "pe.remove":
        if (index >= 0 && index < plan.getPreempts().size()) {
          plan.getPreempts().remove(index);
        }
        break;
      case "pe.enabled":
        if (validPreempt(plan, index)) {
          plan.getPreempts().get(index).setEnabled(value != 0);
        }
        break;
      case "pe.type":
        if (validPreempt(plan, index)) {
          plan.getPreempts().get(index).setType(TrafficSignalPreemptType.fromNBT((int) value));
        }
        break;
      case "pe.trigCircuit":
        if (validPreempt(plan, index)) {
          plan.getPreempts().get(index).setTriggerCircuitIndex((int) value);
        }
        break;
      case "pe.trigMovement":
        if (validPreempt(plan, index)) {
          // PED is not a valid preempt trigger (a latched button request would never drop, so the
          // dwell stage could never exit — see plan validation); clamp it to THROUGH. The GUI
          // cycle skips PED, so this only defends against stale clients/values.
          TrafficSignalPhaseMovement trigMovement = TrafficSignalPhaseMovement.fromNBT((int) value);
          if (trigMovement == TrafficSignalPhaseMovement.PED) {
            trigMovement = TrafficSignalPhaseMovement.THROUGH;
          }
          TrafficSignalPreempt pe = plan.getPreempts().get(index);
          pe.setTriggerMovement(trigMovement);
          pe.setTriggerOnDetectors(false);
        }
        break;
      case "pe.trigDetectors":
        // The trigger circuit's preempt detectors call the preempt instead of its sensor zone.
        if (validPreempt(plan, index)) {
          plan.getPreempts().get(index).setTriggerOnDetectors(value != 0);
        }
        break;
      case "pe.permLefts":
        // FYA lefts keep flashing beside the phases this preempt serves (off: held red, #370).
        if (validPreempt(plan, index)) {
          plan.getPreempts().get(index).setPermissiveLefts(value != 0);
        }
        break;
      case "pe.minDwell":
        if (validPreempt(plan, index)) {
          plan.getPreempts().get(index).setMinDwell(clampTicks(value));
        }
        break;
      case "pe.trackToggle":
        if (validPreempt(plan, index) && validPhaseNumber(value)) {
          TrafficSignalPreempt pe = plan.getPreempts().get(index);
          pe.setTrackClearPhases(toggleInArray(pe.getTrackClearPhases(), (int) value));
        }
        break;
      case "pe.dwellToggle":
        if (validPreempt(plan, index) && validPhaseNumber(value)) {
          TrafficSignalPreempt pe = plan.getPreempts().get(index);
          pe.setDwellPhases(toggleInArray(pe.getDwellPhases(), (int) value));
        }
        break;
      case "pe.exitToggle":
        if (validPreempt(plan, index) && validPhaseNumber(value)) {
          TrafficSignalPreempt pe = plan.getPreempts().get(index);
          pe.setExitPhases(toggleInArray(pe.getExitPhases(), (int) value));
        }
        break;
      case "pe.signToggle":
        // Toggles a CIRCUIT (0-based), not a phase: the preempt-driven blankout legends on that
        // circuit light for the whole sequence.
        if (validPreempt(plan, index) && value >= 0 && value < circuits.getCircuitCount()) {
          TrafficSignalPreempt pe = plan.getPreempts().get(index);
          pe.setSignCircuits(toggleInArray(pe.getSignCircuits(), (int) value));
        }
        break;
      case "ov.add":
        if (plan.getVehicleOverlaps().size() < TrafficSignalProgrammedPhasePlan.MAX_OVERLAPS) {
          plan.getVehicleOverlaps().add(new TrafficSignalProgrammedOverlap());
        }
        break;
      case "ov.remove":
        if (index >= 0 && index < plan.getVehicleOverlaps().size()) {
          plan.getVehicleOverlaps().remove(index);
        }
        break;
      case "ov.callPhase":
        if (validOverlap(plan, index)) {
          // 0 = no call; otherwise the phase number called by output-zone detection (clamped 0..8).
          plan.getVehicleOverlaps().get(index).setCallPhase(Math.max(0,
              Math.min(TrafficSignalProgrammedPhasePlan.PHASE_COUNT, (int) value)));
        }
        break;
      case "ov.enabled":
        if (validOverlap(plan, index)) {
          plan.getVehicleOverlaps().get(index).setEnabled(value != 0);
        }
        break;
      case "ov.outCircuit":
        if (validOverlap(plan, index)) {
          plan.getVehicleOverlaps().get(index).setOutputCircuitIndex((int) value);
        }
        break;
      case "ov.outMovement":
        if (validOverlap(plan, index)) {
          plan.getVehicleOverlaps().get(index)
              .setOutputMovement(TrafficSignalPhaseMovement.fromNBT((int) value));
        }
        break;
      case "ov.includedToggle":
        if (validOverlap(plan, index) && validPhaseNumber(value)) {
          TrafficSignalProgrammedOverlap ov = plan.getVehicleOverlaps().get(index);
          ov.setIncludedPhases(toggleInArray(ov.getIncludedPhases(), (int) value));
        }
        break;
      case "ov.trailGreen":
        if (validOverlap(plan, index)) {
          plan.getVehicleOverlaps().get(index).setTrailGreen(clampTicks(value));
        }
        break;
      case "ov.leadGreen":
        if (validOverlap(plan, index)) {
          plan.getVehicleOverlaps().get(index).setLeadGreen(clampTicks(value));
        }
        break;
      case "ov.type":
        if (validOverlap(plan, index)) {
          plan.getVehicleOverlaps().get(index)
              .setType(TrafficSignalOverlapType.fromNBT((int) value));
        }
        break;
      case "ov.modifierToggle":
        if (validOverlap(plan, index) && validPhaseNumber(value)) {
          TrafficSignalProgrammedOverlap ov = plan.getVehicleOverlaps().get(index);
          ov.setModifierPhases(toggleInArray(ov.getModifierPhases(), (int) value));
        }
        break;
      case "ov.patternToggle":
        // Toggles whether the overlap is off in a pattern (value: the pattern's slot, 0-3).
        if (validOverlap(plan, index)) {
          TrafficSignalProgrammedOverlap ov = plan.getVehicleOverlaps().get(index);
          ov.setOffInPattern((int) value, !ov.isOffInPattern((int) value));
        }
        break;
      case "ov.permToggle":
        if (validOverlap(plan, index) && validPhaseNumber(value)) {
          TrafficSignalProgrammedOverlap ov = plan.getVehicleOverlaps().get(index);
          ov.setPermissivePhases(toggleInArray(ov.getPermissivePhases(), (int) value));
        }
        break;
      default:
        changed = false;
        break;
    }
    if (changed) {
      // Clearing the fault lets a now-valid ADVANCED plan resume (the next tick re-validates and
      // re-faults if it is still broken). A controller in any other mode is faulted for reasons
      // this GUI's edits cannot fix, so its fault must stay until its own cause is resolved.
      if (isInFaultState() && mode == TrafficSignalControllerMode.ADVANCED) {
        currentFaultMessage = "";
        operatingMode = mode;
      }
      // The flash phases are precomputed from the circuits AND the program's FLSH overrides, so any
      // edit that can change the programmed flash has to regenerate the phase cache.
      resetController(affectsProgrammedFlash(action), true);
      syncServerToClient(getWorld());
    }
  }

  /**
   * The whole ADVANCED program as plan JSON (SPATT's {@code csm-asc3-plan} format), with the
   * controller-wide red+amber and green flash times. See {@link AdvancedPlanJson}.
   *
   * @param name a name to write into the plan, or {@code null}
   *
   * @return the plan JSON
   *
   * @since 2026.11
   */
  public String exportAdvancedPlanJson(String name) {
    return AdvancedPlanJson.export(getOrCreateProgrammedPhasePlan(), circuits, redAmberTime,
        greenFlashTime, name);
  }

  /**
   * Loads a whole ADVANCED program from plan JSON (SPATT's {@code csm-asc3-plan} format), as one
   * edit: the plan is applied to a copy of the program and swapped in only if all of it applies,
   * then the controller resets its runtime and re-syncs exactly as a panel edit does — unlike a
   * plan written with {@code /blockdata}, which keeps the running engine. Fields the plan leaves
   * out keep their values; see {@link AdvancedPlanJson} for the rules.
   *
   * @param json the plan text
   *
   * @return a one-line summary for the player, with the plan's validation problem appended when
   *     it does not yet suit this controller's circuits (it is loaded anyway, as a panel edit
   *     would be, and the controller faults with that message in ADVANCED mode)
   *
   * @throws AdvancedPlanJson.PlanFormatException if the text is not a plan; nothing changes
   * @since 2026.11
   */
  public String importAdvancedPlanJson(String json) throws AdvancedPlanJson.PlanFormatException {
    AdvancedPlanJson.Result result =
        AdvancedPlanJson.apply(json, getOrCreateProgrammedPhasePlan());
    programmedPhasePlan = result.plan;
    if (result.redAmber != null) {
      redAmberTime = result.redAmber;
    }
    if (result.greenFlash != null) {
      greenFlashTime = result.greenFlash;
    }
    boolean wasFaulted = isInFaultState();
    if (wasFaulted && mode == TrafficSignalControllerMode.ADVANCED) {
      currentFaultMessage = "";
      operatingMode = mode;
    }
    if (wasFaulted || operatingMode != TrafficSignalControllerMode.ADVANCED) {
      resetController(true, true);
    } else {
      // Running: clear what is showing to all red before the new program starts, rather than
      // snapping it (restartAdvancedRuntime).
      restartAdvancedRuntime();
      markDirtySync(getWorld(), getPos());
    }
    syncServerToClient(getWorld());
    int enabled = 0;
    for (TrafficSignalProgrammedPhase p : result.plan.getPhases()) {
      enabled += p.isEnabled() ? 1 : 0;
    }
    String summary = "Loaded plan" + (result.name != null ? " \"" + result.name + "\"" : "")
        + ": " + enabled + " phases enabled.";
    String problem = result.plan.validate(circuits);
    if (problem == null) {
      problem = result.plan.findWarning();
    }
    return problem == null ? summary : summary + " Warning: " + problem;
  }

  /**
   * @param action the advanced-config action name
   *
   * @return whether the action can change the {@code ADVANCED} programmed flash phases, and so
   *     requires the cached {@link TrafficSignalPhases} to be regenerated.
   *
   * @since 2026.7
   */
  private static boolean affectsProgrammedFlash(String action) {
    return "ph.flash".equals(action)
        || "ph.circuit".equals(action)
        || "ph.movement".equals(action)
        || "ph.enabled".equals(action)
        || "loadTemplate".equals(action);
  }

  private static long clampTicks(long value) {
    return Math.max(0L, Math.min(12000L, value));
  }

  /** Whether a value a client sent is a phase number: the lists it goes into are saved as sent. */
  private static boolean validPhaseNumber(long value) {
    return value >= 1L && value <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT;
  }

  private static boolean validPreempt(TrafficSignalProgrammedPhasePlan plan, int index) {
    return index >= 0 && index < plan.getPreempts().size();
  }

  private static boolean validOverlap(TrafficSignalProgrammedPhasePlan plan, int index) {
    return index >= 0 && index < plan.getVehicleOverlaps().size();
  }

  /** Returns a copy of {@code arr} with {@code value} added if absent or removed if present. */
  private static int[] toggleInArray(int[] arr, int value) {
    for (int i = 0; i < arr.length; i++) {
      if (arr[i] == value) {
        int[] out = new int[arr.length - 1];
        System.arraycopy(arr, 0, out, 0, i);
        System.arraycopy(arr, i + 1, out, i, arr.length - i - 1);
        return out;
      }
    }
    int[] out = new int[arr.length + 1];
    System.arraycopy(arr, 0, out, 0, arr.length);
    out[arr.length] = value;
    return out;
  }

  // endregion

  // region: Signal Controller Methods

  /**
   * Updates the operating traffic signal controller mode based on the current traffic signal
   * controller state.
   *
   * @since 2.0
   */
  public void updateOperatingMode() {
    TrafficSignalControllerMode desiredOperatingMode;

    // If the traffic signal controller is currently in a fault state, return the fault mode
    if (isInFaultState()) {
      desiredOperatingMode = TrafficSignalControllerMode.FORCED_FAULT;
    }
    // Start-up flash: the power came back a moment ago
    else if (isInStartupFlash()) {
      desiredOperatingMode = TrafficSignalControllerMode.FLASH;
    }
    // If the traffic signal controller is currently in a fallback flash mode, return the flash mode
    else if (isInFallbackFlashMode()) {
      desiredOperatingMode = TrafficSignalControllerMode.FLASH;
    }
    // Ramp meter night mode OFF: turn signals off at night
    else if (rampMeterNightMode == 2 && !getWorld().isDaytime()
        && (mode == TrafficSignalControllerMode.RAMP_METER_PART_TIME
            || mode == TrafficSignalControllerMode.RAMP_METER_FULL_TIME)) {
      desiredOperatingMode = TrafficSignalControllerMode.MANUAL_OFF;
    }
    // Otherwise, return the configured mode
    else {
      desiredOperatingMode = mode;
    }

    setOperatingMode(desiredOperatingMode);
  }

  /**
   * Sets the operating traffic signal controller mode. This is the mode that the traffic signal
   * controller is currently operating in. This may be different from the configured mode if the
   * traffic signal controller is currently in a fault state, or has fallen back to flash mode.
   *
   * @param newOperatingMode the new operating mode to set
   *
   * @since 2.0
   */
  private void setOperatingMode(TrafficSignalControllerMode newOperatingMode) {
    if (operatingMode != newOperatingMode) {
      boolean primaryGreen = TrafficSignalStartupFlash.resumesOnPrimaryGreen(operatingMode,
          newOperatingMode, allRedFlash);
      operatingMode = newOperatingMode;
      changingOperatingMode = true;
      try {
        resetController(false, false);
      } finally {
        changingOperatingMode = false;
      }
      // After the reset, which clears it: this holds for every way out of flash, the start-up
      // flash, the nightly flash and the power-loss flash alike.
      resumeOnPrimaryGreen = primaryGreen;
    }
  }

  /**
   * Returns whether the start-up flash that follows the return of power is still running, and
   * forgets it once it is not.
   *
   * @return true while the controller should flash because its power has just come back
   *
   * @see TrafficSignalStartupFlash
   * @since 2026.9
   */
  public boolean isInStartupFlash() {
    if (startupFlashUntilTick == 0L) {
      return false;
    }
    // The mode is asked again, not only when the flash is armed: it can be changed by hand
    // while the flash runs, and a controller just switched off should go off.
    if (TrafficSignalStartupFlash.appliesTo(mode) && TrafficSignalStartupFlash.isActive(
        startupFlashUntilTick, getWorld().getTotalWorldTime())) {
      return true;
    }
    startupFlashUntilTick = 0L;
    return false;
  }

  /**
   * Returns a boolean indicating if the traffic signal controller is currently in fallback flash
   * mode.
   *
   * @return true if the traffic signal controller is currently in  fallback flash mode, false
   *     otherwise.
   *
   * @since 2.0
   */
  public boolean isInFallbackFlashMode() {
    boolean inFallbackFlashMode = nightlyFallbackToFlashMode && !getWorld().isDaytime();

    // Also flash at night if ramp meter night mode is FLASH and mode is a ramp meter mode
    if (!inFallbackFlashMode && rampMeterNightMode == 1 && !getWorld().isDaytime()
        && (mode == TrafficSignalControllerMode.RAMP_METER_PART_TIME
            || mode == TrafficSignalControllerMode.RAMP_METER_FULL_TIME)) {
      inFallbackFlashMode = true;
    }

    // Set true if power loss fallback to flash mode is enabled and the traffic signal controller
    // is currently in a power loss state
    if (powerLossFallbackToFlashMode && !isControllerPowered()) {
      inFallbackFlashMode = true;
    }

    return inFallbackFlashMode;
  }

  /**
   * Returns a boolean indicating if the traffic signal controller is currently in a fault state.
   *
   * @return true if the traffic signal controller is currently in a fault state, false otherwise.
   *
   * @since 2.0
   */
  public boolean isInFaultState() {
    return currentFaultMessage != null && !currentFaultMessage.isEmpty();
  }

  /**
   * Returns the current fault message if the traffic signal controller is currently in a fault
   * state, or an empty string otherwise.
   *
   * @return the current fault message if the traffic signal controller is currently in a fault
   *     state, or an empty string otherwise.
   *
   * @since 2.0
   */
  public String getCurrentFaultMessage() {
    return currentFaultMessage;
  }

  /**
   * Enters a fault state with the specified fault message.
   *
   * @param faultMessage the fault message to display
   *
   * @since 2.0
   */
  private void enterFaultState(String faultMessage) {
    // Store current fault message
    currentFaultMessage = faultMessage;

    // Switch to fault mode
    operatingMode = TrafficSignalControllerMode.FORCED_FAULT;
    resetController(false, false);
  }

  /**
   * Clears the fault state if the traffic signal controller is currently in a fault state.
   *
   * @since 2.0
   */
  public void clearFaultState() {
    // Clear current fault message
    currentFaultMessage = "";

    // Switch to configured mode
    operatingMode = mode;
    resetController(false, true);
  }

  /**
   * Resets the traffic signal controller, then regenerates the cached {@link TrafficSignalPhases}
   * (if desired), and forces a tick operation (if desired). This is useful to force an update when
   * a device is linked, unlinked, or the traffic signal controller mode was changed.
   *
   * @param regeneratePhaseCache true to force a regeneration of the cached
   *                             {@link TrafficSignalPhases}, false otherwise.
   * @param forceTick            true to force a tick the traffic signal controller after resetting
   *                             the traffic signal controller, false otherwise.
   *
   * @since 2.0
   */
  /**
   * Marks both configuration validators dirty so the next tick recomputes their verdicts instead
   * of reusing the cached ones. Called from every path that can change what the validators would
   * conclude: device link/unlink, mode change, retiming, plan edits, controller reset, and NBT
   * load.
   *
   * @see #CONFIG_VALIDATION_REVALIDATE_INTERVAL_TICKS
   * @since 2026.8
   */
  private void invalidateConfigValidation() {
    sensorFacingValidationDirty = true;
    planValidationDirty = true;
  }

  /**
   * Marks the cached redstone power state stale so the next {@link #pauseTicking()} call re-reads
   * it from the world. Called from {@link BlockTrafficSignalController#neighborChanged}, which is
   * exactly when the redstone around the cabinet can change.
   *
   * @since 2026.8
   */
  public void invalidatePoweredCache() {
    poweredCacheValid = false;
  }

  /**
   * Returns whether the controller cabinet is receiving redstone power, reading a cached value
   * where possible.
   * <p>
   * This is called from {@link #pauseTicking()}, which the tickable base class evaluates on
   * <em>every</em> world tick — ahead of the tick-rate gate, because {@code &&} short-circuits
   * left to right. Probing {@code isBlockPowered} there meant six neighbour blockstate lookups
   * twenty times a second per controller, even for modes that tick once every four or fifteen
   * seconds. The cache is invalidated on neighbour change, so a redstone edit is still seen on
   * the very next tick.
   * </p>
   * <p>
   * What counts as power is the block's to say ({@link BlockTrafficSignalController#isControllerPowered}):
   * redstone into the cabinet's own cell, and for the pole cabinet also redstone at the foot of
   * its pole, which no neighbour change here reports; the backstop re-read picks that up within
   * a second. The block's {@code powered} property is kept with the answer.
   * </p>
   *
   * @return true if the controller is powered
   *
   * @see #POWERED_CACHE_BACKSTOP_INTERVAL_TICKS
   * @since 2026.8
   */
  private boolean isControllerPowered() {
    long now = getWorld().getTotalWorldTime();
    if (!poweredCacheValid || now - poweredCacheTick >= POWERED_CACHE_BACKSTOP_INTERVAL_TICKS) {
      IBlockState state = getWorld().getBlockState(getPos());
      if (state.getBlock() instanceof BlockTrafficSignalController) {
        BlockTrafficSignalController block = (BlockTrafficSignalController) state.getBlock();
        cachedPowered = block.isControllerPowered(getWorld(), getPos(), state);
        if (!getWorld().isRemote
            && state.getValue(BlockTrafficSignalController.POWERED) != cachedPowered) {
          getWorld().setBlockState(getPos(),
              state.withProperty(BlockTrafficSignalController.POWERED, cachedPowered), 2);
        }
      } else {
        cachedPowered = getWorld().isBlockPowered(getPos());
      }
      poweredCacheValid = true;
      poweredCacheTick = now;
    }
    return cachedPowered;
  }

  /**
   * Returns whether the configuration validators should actually run on this tick, rather than
   * reusing their cached verdicts. True when the caller's validator has been explicitly
   * invalidated, or when the periodic safety re-validation interval has elapsed.
   *
   * @param dirty    whether the calling validator's own dirty flag is set
   * @param tickTime the current world time, in ticks
   *
   * @return true if the validator should run, false to reuse the cached verdict
   *
   * @since 2026.8
   */
  private boolean shouldRunConfigValidation(boolean dirty, long tickTime) {
    return dirty
        || tickTime - lastConfigValidationTick >= CONFIG_VALIDATION_REVALIDATE_INTERVAL_TICKS;
  }

  /**
   * Starts the start-up flash because a reset (a panel edit, a link or unlink, a retiming, a
   * rebuilt phase cache) is about to rebuild the engine from nothing while the heads show a
   * phase. A new engine knows nothing of what is showing and comes up on its own first phases at
   * once: started over a green it took that green, and every overlap with it, straight to red
   * and brought the conflicting movement up in the same tick, with the conflict monitor seeing
   * nothing because the phase on display had been forgotten. So the controller restarts as a
   * real one does after its program is touched: it flashes, as when its power returns
   * ({@link #onPowerRestored()}), and comes up on the rest phases. A chunk load is not such a
   * restart and does not flash: see {@link #takeOverAfterChunkLoad()}.
   *
   * @see TrafficSignalStartupFlash#restartsThroughFlash
   * @since 2026.12
   */
  private void armRestartFlash() {
    if (getWorld() != null) {
      startupFlashUntilTick =
          TrafficSignalStartupFlash.armedUntil(mode, getWorld().getTotalWorldTime());
    }
  }

  /**
   * Builds the ADVANCED engine for a controller whose chunk has just loaded with a phase on
   * display: the phase came back from NBT, the engine did not. No flash, since nobody touched the
   * program. When the ring stage saved with the phase is there and every linked head in a loaded
   * chunk shows what the phase gives it, the new engine adopts that stage
   * ({@link RingBarrierState#beginAdopting}) and nothing on the street changes; its first output
   * is still checked against the display before it is kept (in {@link #onTick()}). Otherwise (a
   * save from before the stage was kept, or heads saved at another time than the controller and
   * showing an older phase) it takes over from the display through yellow and all red and comes
   * up on the rest phases ({@link RingBarrierState#takingOver}).
   *
   * @since 2026.12
   */
  private void takeOverAfterChunkLoad() {
    RingBarrierState.ServedState saved = savedServedState;
    savedServedState = null;
    String why = null;
    if (saved == null) {
      why = "no ring stage was saved";
    } else if (getWorld() != null) {
      BlockPos disagrees = currentPhase.findHeadNotShowing(getWorld());
      if (disagrees != null) {
        why = "the head at " + disagrees + " does not show the phase on display";
      }
    }
    if (why == null) {
      advancedRuntime = new RingBarrierState();
      advancedRuntime.beginAdopting(saved, currentPhase);
      verifyAdoption = true;
    } else {
      LOGGER.debug("Traffic signal controller at " + getPos() + ": " + why
          + "; clearing from the display after the chunk load");
      advancedRuntime = RingBarrierState.takingOver(currentPhase);
      verifyAdoption = false;
    }
  }

  /**
   * Removes the empty circuits at the end of the list. In ADVANCED it stops at the last circuit
   * a programmed overlap names: an overlap written before its circuit has any heads, or whose
   * heads were all unlinked, would otherwise point past the end of the list.
   */
  private void pruneTrailingEmptyCircuits() {
    int keep = mode == TrafficSignalControllerMode.ADVANCED && programmedPhasePlan != null
        ? programmedPhasePlan.getHighestOverlapCircuitIndex() + 1 : 0;
    while (circuits.getCircuits().size() > keep
        && circuits.getCircuit(circuits.getCircuits().size() - 1).getSize() == 0) {
      // By index: removing by value would take the first empty circuit, which may be one in the
      // middle, and move every circuit after it down a number.
      circuits.getCircuits().remove(circuits.getCircuits().size() - 1);
    }
  }

  private void resetController(boolean regeneratePhaseCache, boolean forceTick) {
    invalidateTickRateCache();
    invalidateConfigValidation();
    // A reset that leaves a running NORMAL or ADVANCED controller in that operation while it is
    // showing a phase (a panel edit, a link or unlink, a retiming, a rebuilt phase cache)
    // restarts through flash. Not a mode change: the phase on display then belongs to the mode
    // being left (setOperatingMode).
    if (!changingOperatingMode
        && (operatingMode != TrafficSignalControllerMode.ADVANCED || advancedRuntime != null)
        && TrafficSignalStartupFlash.restartsThroughFlash(mode, operatingMode, isInFaultState(),
        currentPhase != null)) {
      armRestartFlash();
    }
    if (inConfigBatch) {
      batchNeedsReset = true;
      batchRegeneratesPhaseCache |= regeneratePhaseCache;
      batchForcesTick |= forceTick;
      return;
    }
    lastPhaseChangeTime = -1;
    currentPhase = null;
    staleSignals.clear();
    resumeOnPrimaryGreen = false;
    // Clear transient tracking state on reset (mode change, device link/unlink, etc.)
    wwvdsEntityDistances.clear();
    wwvdsEntityApproachTotals.clear();
    wwvdsCircuitHoldTimers.clear();
    overheightCircuitHoldTimers.clear();
    // Rebuild the ADVANCED state machine on any reset (mode change, device link/unlink, retiming).
    advancedRuntime = null;
    savedServedState = null;
    verifyAdoption = false;
    // Prune trailing empty circuits before regenerating phases
    pruneTrailingEmptyCircuits();
    if (regeneratePhaseCache) {
      cachedPhases = new TrafficSignalPhases(getWorld(), circuits, programmedPhasePlan);
    }
    if (forceTick) {
      if (paused) {
        // No power: the tick may only darken the heads, not run the junction. powerLossOff is
        // not saved, so after a reload it may not say so yet.
        powerLossOff = true;
      }
      onTick();
    }
    markDirtySync(getWorld(), getPos());
  }

  /**
   * Runs several settings changes as one edit: the resets they ask for are held back and made once
   * at the end, so the controller restarts a single time and never runs a half-changed timing plan.
   *
   * @param edits the calls that change the settings
   *
   * @since 2026.12
   */
  void applyConfigBatch(Runnable edits) {
    inConfigBatch = true;
    batchNeedsReset = false;
    batchRegeneratesPhaseCache = false;
    batchForcesTick = false;
    try {
      edits.run();
    } finally {
      inConfigBatch = false;
    }
    if (batchNeedsReset) {
      resetController(batchRegeneratesPhaseCache, batchForcesTick);
    }
  }

  /**
   * Forcibly power off all signals connected to the traffic signal controller. This is useful when
   * removing a traffic signal controller from the world.
   *
   * @since 2.0
   */
  public void forciblyPowerOff() {
    // Power off all signals
    if (circuits != null) {
      for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
        circuit.powerOffAllSignals(getWorld());
      }
    }
    litPreemptCircuit = Integer.MIN_VALUE;

    // Set the mode to off
    mode = TrafficSignalControllerMode.MANUAL_OFF;
    operatingMode = TrafficSignalControllerMode.MANUAL_OFF;
    invalidateTickRateCache();
  }

  /**
   * Switches the traffic signal controller to the next mode and returns the name of the new mode.
   *
   * @return The name of the new mode.
   *
   * @since 2.0
   */
  public String switchMode() {
    // Switch to next mode if not in fault state (see canChangeModeManually for the one fault a
    // mode change may clear)
    if (canChangeModeManually()) {
      currentFaultMessage = "";
      mode = mode.getNextMode();
      operatingMode = mode;
      resetController(false, true);
    }
    return mode.getName();
  }

  /**
   * Sets the controller mode by ordinal value. Used by the visual timing editor for direct
   * mode selection (as opposed to cycling via switchMode).
   *
   * @param ordinal the ordinal value of the mode to set
   */
  public void setModeByOrdinal(int ordinal) {
    if (canChangeModeManually()) {
      currentFaultMessage = "";
      mode = TrafficSignalControllerMode.fromNBT(ordinal);
      operatingMode = mode;
      resetController(false, true);
    }
  }

  /**
   * Returns whether a manual mode change ({@link #switchMode()}, {@link #setModeByOrdinal(int)})
   * may go ahead: always when the controller is not faulted, and otherwise only when the fault is
   * {@code ADVANCED} mode's own plan-validation fault (see {@link #isInAdvancedPlanFault()}).
   * <p>
   * {@code ADVANCED} is the last mode in the cycle and faults on its very first tick when no plan
   * is programmed, so a player cycling modes used to be stuck on it for good: every fault blocked
   * the next mode change, and clearing the fault restored {@code ADVANCED}, which faulted again.
   * Leaving {@code ADVANCED} fixes that fault by definition. Every other fault — the conflict
   * monitor's skipped clearance above all, a missing signal, a fault in any other mode — still
   * blocks a mode change until it is cleared with the signal changer tool.
   * </p>
   *
   * @return true if a manual mode change may proceed (clearing the plan fault if there is one)
   *
   * @since 2026.9.17
   */
  private boolean canChangeModeManually() {
    return !isInFaultState() || isInAdvancedPlanFault();
  }

  /**
   * Returns whether the controller is faulted because its configured mode is {@code ADVANCED} and
   * the programmed phase plan fails validation — the fault {@code onTick} raises before running
   * the ring engine, as opposed to one raised while the plan was running.
   * <p>
   * Derived rather than flagged: the fault message is persisted in NBT and the plan's verdict can
   * be recomputed, so the answer survives a world reload (and faults saved before this existed are
   * recognised too). The plan is validated as the tick would see it, a never-programmed controller
   * being judged on the default plan the tick would create, without creating it here.
   * </p>
   *
   * @return true if the current fault is {@code ADVANCED} mode's plan-validation fault
   *
   * @since 2026.9.17
   */
  public boolean isInAdvancedPlanFault() {
    if (!isInFaultState() || mode != TrafficSignalControllerMode.ADVANCED) {
      return false;
    }
    TrafficSignalProgrammedPhasePlan plan = programmedPhasePlan != null ? programmedPhasePlan
        : TrafficSignalProgrammedPhasePlan.createDefault();
    return isAdvancedPlanFault(mode, currentFaultMessage, plan.validate(circuits));
  }

  /**
   * Decides whether a fault is {@code ADVANCED} mode's plan-validation fault. It is only when the
   * configured mode is {@code ADVANCED} and the fault message is exactly the error the plan's
   * validation reports now. Matching the message, rather than merely finding the plan invalid,
   * keeps a fault raised for another reason (a skipped yellow clearance, a missing signal) from
   * being cleared just because the plan also happens to be invalid at the moment.
   *
   * @param configuredMode      the controller's configured mode
   * @param faultMessage        the current fault message ({@code null} or empty when not faulted)
   * @param planValidationError the plan's current validation error, or {@code null} if it is valid
   *
   * @return true if the fault is {@code ADVANCED} mode's plan-validation fault
   *
   * @since 2026.9.17
   */
  static boolean isAdvancedPlanFault(TrafficSignalControllerMode configuredMode,
      String faultMessage, String planValidationError) {
    return configuredMode == TrafficSignalControllerMode.ADVANCED
        && faultMessage != null && !faultMessage.isEmpty()
        && faultMessage.equals(planValidationError);
  }

  /**
   * Returns the configured mode name for display purposes.
   *
   * @return the configured mode name
   *
   * @since 2.0
   */
  public String getModeName() {
    return mode.getName();
  }

  public int getModeOrdinal() {
    return mode.toNBT();
  }

  /**
   * Returns the current count of signal circuits for the traffic signal controller.
   *
   * @return the current count of signal circuits for the traffic signal controller
   *
   * @since 2.0
   */
  public int getSignalCircuitCount() {
    return circuits.getCircuitCount();
  }

  // region: pattern select

  /**
   * Links a pattern select switch ({@link BlockTrafficSignalPatternSwitch}) to this controller.
   * A switch belongs to no circuit, and one switch may be linked to several controllers.
   *
   * @param pos the switch's position
   *
   * @return true if it was linked; false if it already was, or the controller has its fill
   *
   * @since 2026.11
   */
  public boolean linkPatternSwitch(BlockPos pos) {
    if (patternSwitches.contains(pos) || patternSwitches.size() >= MAX_PATTERN_SWITCHES) {
      return false;
    }
    patternSwitches.add(pos.toImmutable());
    patternSwitchPollTick = -1L;
    markDirtySync(getWorld(), getPos(), true);
    return true;
  }

  /**
   * Unlinks a pattern select switch from this controller.
   *
   * @param pos the switch's position
   *
   * @return true if it was linked
   *
   * @since 2026.11
   */
  public boolean unlinkPatternSwitch(BlockPos pos) {
    if (!patternSwitches.remove(pos)) {
      return false;
    }
    if (patternSwitches.isEmpty()) {
      patternSwitchOn = false;
    }
    patternSwitchPollTick = -1L;
    markDirtySync(getWorld(), getPos(), true);
    return true;
  }

  /** The pattern select switches linked to this controller. */
  public List<BlockPos> getPatternSwitches() {
    return java.util.Collections.unmodifiableList(patternSwitches);
  }

  /** Whether a linked pattern select switch was on at the last look. */
  public boolean isPatternSwitchOn() {
    return patternSwitchOn;
  }

  /**
   * The coordination pattern the ADVANCED engine is running, which trails the wanted one until the
   * cycle rolls over.
   *
   * @return the slot index, or negative when it is not known
   */
  public int getRunningPatternSlot() {
    return runningPatternSlot;
  }

  /**
   * The pattern a lane control controller following this junction should show: the one the
   * ADVANCED engine is running. In any other mode the junction runs no pattern (the last one it
   * ran is still remembered, and would be stale), so there is nothing to follow.
   *
   * @return the slot index, or negative when this controller is not running a pattern
   */
  public int getFollowablePatternSlot() {
    return operatingMode == TrafficSignalControllerMode.ADVANCED ? runningPatternSlot : -1;
  }

  /**
   * Holds a coordination pattern by hand, or lets go of it, without restarting the controller: the
   * running engine takes it up at its next cycle boundary.
   *
   * @param slot the slot to hold; anything that is not a slot hands the choice back
   *
   * @since 2026.11
   */
  public void setManualPattern(int slot) {
    getOrCreateProgrammedPhasePlan().setManualPatternSlot(slot);
    markDirtySync(getWorld(), getPos());
    syncServerToClient(getWorld());
  }

  /**
   * Reads the linked pattern select switches, at most once every
   * {@link #PATTERN_SWITCH_POLL_INTERVAL_TICKS}: a pattern is only taken up at a cycle boundary,
   * so a second's delay in seeing the switch costs nothing.
   *
   * <p>A switch in a chunk that is not loaded cannot be read, and is taken to be as the switches
   * last were rather than off; a controller must not drop out of its event plan because the
   * cabinet across the road unloaded. A linked position that no longer holds a switch is
   * unlinked.</p>
   *
   * @param now the world tick
   *
   * @return whether a linked switch is on
   */
  private boolean readPatternSwitches(long now) {
    if (patternSwitches.isEmpty()) {
      return false;
    }
    if (patternSwitchPollTick >= 0L && now - patternSwitchPollTick < PATTERN_SWITCH_POLL_INTERVAL_TICKS
        && now >= patternSwitchPollTick) {
      return patternSwitchOn;
    }
    patternSwitchPollTick = now;
    boolean anyOn = false;
    boolean anyUnread = false;
    boolean changed = false;
    for (java.util.Iterator<BlockPos> it = patternSwitches.iterator(); it.hasNext(); ) {
      BlockPos switchPos = it.next();
      if (!getWorld().isBlockLoaded(switchPos)) {
        anyUnread = true;
        continue;
      }
      Boolean on = BlockTrafficSignalPatternSwitch.readSwitch(getWorld(), switchPos);
      if (on == null) {
        it.remove();
        changed = true;
      } else if (on) {
        anyOn = true;
      }
    }
    boolean on = anyOn || (anyUnread && patternSwitchOn);
    if (on != patternSwitchOn || changed) {
      patternSwitchOn = on;
      // To clients too (plain markDirtySync only saves): the panel shows the switch's state.
      markDirtySync(getWorld(), getPos(), true);
    }
    return patternSwitchOn;
  }

  /**
   * One line on which coordination pattern is in force and why, for the panel and
   * {@code /csm signal pattern}.
   *
   * @return for example {@code "Running pattern 2 (switch)"}, or
   *     {@code "Running pattern 1; pattern 2 (manual) at the next cycle"}
   *
   * @since 2026.11
   */
  public String describePattern() {
    if (programmedPhasePlan == null) {
      return "No ADVANCED program";
    }
    TrafficSignalPatternSelect.Source source = programmedPhasePlan.getPatternSource(patternSwitchOn);
    int wanted = programmedPhasePlan.getWantedCoordinationSlot(getWorld(), patternSwitchOn);
    String wantedText = "pattern " + (wanted + 1) + " (" + source.getLabel() + ")";
    if (operatingMode != TrafficSignalControllerMode.ADVANCED || runningPatternSlot < 0) {
      return "Not running; would run " + wantedText;
    }
    if (runningPatternSlot == wanted) {
      return "Running " + wantedText;
    }
    return "Running pattern " + (runningPatternSlot + 1) + "; " + wantedText + " at the next "
        + (programmedPhasePlan.isPatternChangeAtBarrier() ? "barrier" : "cycle");
  }

  // endregion

  /**
   * Links the device at the specified {@link BlockPos} to the circuit with the specified circuit
   * number. The device will be linked as the specified {@link SIGNAL_SIDE}.
   *
   * @param pos           the {@link BlockPos} of the device to link
   * @param signalSide    the {@link SIGNAL_SIDE} of the device to link
   * @param circuitNumber the circuit number to link the device to
   *
   * @return true if the device was successfully linked, false otherwise
   *
   * @since 2.0
   */
  public boolean linkDevice(BlockPos pos, SIGNAL_SIDE signalSide, int circuitNumber) {
    // Return false if device is already linked
    boolean linked = !circuits.isDeviceLinked(pos) &&
        circuits.getOrAddCircuit(circuitNumber - 1).linkDevice(pos, signalSide);

    if (linked) {
      litPreemptCircuit = Integer.MIN_VALUE;   // show a new beacon its state on the next tick
      resetController(true, true);
    }
    return linked;
  }

  /**
   * The number of the circuit {@link #linkDevice} links to when asked for {@code requested}: a
   * number past the last circuit makes the next one, whatever was asked for.
   *
   * @param requested the circuit number asked for
   *
   * @return the circuit number, from 1
   *
   * @since 2026.12
   */
  public int resolveCircuitNumber(int requested) {
    return circuits.resolveCircuitNumber(requested);
  }

  /**
   * Creates an overlap from the specified source {@link BlockPos} to the specified target
   * {@link BlockPos}. Both must be linked to this controller, or the overlap would do nothing.
   *
   * @param overlapSource the {@link BlockPos} of the source device
   * @param overlapTarget the {@link BlockPos} of the target device
   *
   * @return true if the overlap was successfully created, false otherwise
   *
   * @since 2.0
   */
  public boolean createOverlap(BlockPos overlapSource, BlockPos overlapTarget) {
    // Create overlap
    boolean created = circuits.isDeviceLinked(overlapSource)
        && circuits.isDeviceLinked(overlapTarget)
        && overlaps.addOverlap(overlapSource, overlapTarget);

    if (created) {
      resetController(true, true);
    }
    return created;
  }

  /**
   * Removes the overlap from one signal to another, leaving the source's other overlaps.
   *
   * @param overlapSource the {@link BlockPos} of the source device
   * @param overlapTarget the {@link BlockPos} of the target device
   *
   * @return true if there was such an overlap
   *
   * @since 2026.12
   */
  public boolean removeOverlap(BlockPos overlapSource, BlockPos overlapTarget) {
    boolean removed = overlaps.removeOverlap(overlapSource, overlapTarget);
    if (removed) {
      resetController(true, true);
    }
    return removed;
  }

  /**
   * Unlinks the device at the specified {@link BlockPos}.
   *
   * @param pos the {@link BlockPos} of the device to unlink
   *
   * @return true if the device was successfully unlinked, false otherwise
   *
   * @since 2.0
   */
  /**
   * Returns the circuits container for read access by GUIs.
   */
  public TrafficSignalControllerCircuits getCircuits() {
    return circuits;
  }

  /**
   * Clears all devices from the circuit at the specified index (0-based). The circuit remains
   * in the list but is emptied. Trailing empty circuits are pruned automatically.
   *
   * @param circuitIndex the 0-based circuit index to clear
   */
  public void clearCircuit(int circuitIndex) {
    if (circuitIndex >= 0 && circuitIndex < circuits.getCircuitCount()) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(circuitIndex);
      // Unlink all devices in this circuit by collecting positions first
      java.util.List<net.minecraft.util.math.BlockPos> allPositions = new java.util.ArrayList<>();
      allPositions.addAll(circuit.getThroughSignals());
      allPositions.addAll(circuit.getLeftSignals());
      allPositions.addAll(circuit.getRightSignals());
      allPositions.addAll(circuit.getFlashingLeftSignals());
      allPositions.addAll(circuit.getFlashingRightSignals());
      allPositions.addAll(circuit.getPedestrianSignals());
      allPositions.addAll(circuit.getPedestrianBeaconSignals());
      allPositions.addAll(circuit.getPedestrianAccessorySignals());
      allPositions.addAll(circuit.getProtectedSignals());
      allPositions.addAll(circuit.getBeaconSignals());
      allPositions.addAll(circuit.getNoTurnBlankoutSignals());
      allPositions.addAll(circuit.getQueueJumpSignals());
      allPositions.addAll(circuit.getPreemptIndicators());
      allPositions.addAll(circuit.getSensors());
      for (net.minecraft.util.math.BlockPos devicePos : allPositions) {
        releaseDevice(circuit, devicePos);
        circuit.unlinkDevice(devicePos);
        overlaps.removeOverlaps(devicePos);
      }
      litPreemptCircuit = Integer.MIN_VALUE;
      // Prune trailing empty circuits
      pruneTrailingEmptyCircuits();
      resetController(true, true);
    }
  }

  /**
   * Darkens a device that is about to leave the controller: nothing writes to it afterwards, so
   * it would show its last indication for good.
   *
   * @param circuit the circuit it is still linked to
   * @param pos     the device
   */
  private void releaseDevice(TrafficSignalControllerCircuit circuit, BlockPos pos) {
    if (getWorld() == null) {
      return;
    }
    if (circuit.getPreemptIndicators().contains(pos)) {
      setIndicator(pos, false);
    } else {
      AbstractBlockControllableSignal.changeSignalColor(getWorld(), pos,
          AbstractBlockControllableSignal.SIGNAL_OFF);
    }
  }

  public boolean unlinkDevice(BlockPos pos) {
    for (TrafficSignalControllerCircuit circuit : circuits.getCircuits()) {
      if (circuit.isDeviceLinked(pos)) {
        releaseDevice(circuit, pos);
      }
    }
    litPreemptCircuit = Integer.MIN_VALUE;
    // Return true if device it was unlinked
    boolean unlinked = circuits.unlinkDevice(pos);

    // Remove overlaps if they exist
    if (unlinked) {
      overlaps.removeOverlaps(pos);
    }

    // Prune all trailing empty circuits (can't remove from the middle without
    // shifting circuit numbering, but trailing empties serve no purpose and
    // cause allSensored checks to fail)
    pruneTrailingEmptyCircuits();

    if (unlinked) {
      resetController(true, true);
    }
    return unlinked;
  }

  // endregion
  /**
   * Lights the preemption beacons of the circuit whose preempt is running and darkens every
   * other circuit's -- except the red beacons, which an emergency-vehicle preempt lights on every
   * circuit, so each approach sees that an emergency vehicle has the intersection. Written only
   * when the running preempt changes, or after a link or unlink.
   *
   * @param circuit   the running preempt's trigger circuit, or -1 for none
   * @param emergency whether the running preempt is an emergency vehicle's
   */
  private void showPreemptIndicators(int circuit, boolean emergency) {
    if ((circuit == litPreemptCircuit && emergency == litPreemptEmergency && !staleIndicators)
        || getWorld() == null || circuits == null) {
      return;
    }
    litPreemptCircuit = circuit;
    litPreemptEmergency = emergency;
    // A beacon skipped as unloaded is written again on every tick until its chunk has loaded;
    // the loaded ones cost nothing, since setControllerLit ignores an unchanged call.
    staleIndicators = false;
    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      for (BlockPos pos : circuits.getCircuit(i).getPreemptIndicators()) {
        if (!getWorld().isBlockLoaded(pos)) {
          staleIndicators = true;
          continue;
        }
        setIndicator(pos, i == circuit || (emergency && isLitForAnyEmergencyPreempt(pos)));
      }
    }
  }

  /**
   * Writes the current phase to the signals it skipped as unloaded whose chunks have loaded
   * since, so a head never shows an indication the controller is not running.
   */
  private void refreshStaleSignals() {
    java.util.Set<BlockPos> loaded = null;
    for (BlockPos pos : staleSignals) {
      if (getWorld().isBlockLoaded(pos)) {
        if (loaded == null) {
          loaded = new java.util.HashSet<>();
        }
        loaded.add(pos);
      }
    }
    if (loaded == null) {
      return;
    }
    staleSignals.removeAll(loaded);
    currentPhase.applyTo(getWorld(), loaded, null);
  }

  /** Whether the beacon at {@code pos} is a red, every-circuit one; false if unloaded. */
  private boolean isLitForAnyEmergencyPreempt(BlockPos pos) {
    if (!getWorld().isBlockLoaded(pos)) {
      return false;
    }
    Block block = getWorld().getBlockState(pos).getBlock();
    return block instanceof BlockPreemptBeacon
        && ((BlockPreemptBeacon) block).isLitForAnyEmergencyPreempt();
  }

  /** Sets one preemption beacon's controller call, if its chunk is loaded. */
  private void setIndicator(BlockPos pos, boolean lit) {
    if (!getWorld().isBlockLoaded(pos)) {
      return;
    }
    TileEntity te = getWorld().getTileEntity(pos);
    if (te instanceof TileEntityTrafficBeacon) {
      ((TileEntityTrafficBeacon) te).setControllerLit(lit);
    }
  }
}
