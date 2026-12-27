package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.SerializationUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityPreemptDetector;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalSensor;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalTickableRequester;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal.SIGNAL_SIDE;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The class representation of a traffic signal controller circuit which stores the following signal
 * types:
 * <ul>
 *     <li>Flashing Left</li>
 *     <li>Flashing Right</li>
 *     <li>Standard Left</li>
 *     <li>Standard Right</li>
 *     <li>Through</li>
 *     <li>Pedestrian</li>
 *     <li>Pedestrian Beacon</li>
 *     <li>Pedestrian Button</li>
 *     <li>Protected</li>
 *     <li>Sensors</li>
 * </ul> in a format which can be easily serialized and deserialized as Minecraft NBT data.
 *
 * @author Mica Technologies
 * @version 1.0
 * @see #fromNBT(NBTTagCompound)
 * @see #toNBT()
 * @since 2023.2.0
 */
public class TrafficSignalControllerCircuit {
  private static final Logger LOGGER = LogManager.getLogger(TrafficSignalControllerCircuit.class);

  // region: Static/Constant Fields

  // Short-form NBT keys used by this circuit's toNBT / fromNBT. LEGACY_* constants hold the
  // historical long-form names so worlds saved before the short-key optimization still load.
  // Writes only emit the short form; fromNBT drops the legacy entries once read.

  /** @since 1.0 */
  private static final String NBT_KEY_FLASHING_LEFT_SIGNAL_LIST = "fL";
  private static final String LEGACY_NBT_KEY_FLASHING_LEFT_SIGNAL_LIST = "flashingLeftSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_FLASHING_RIGHT_SIGNAL_LIST = "fR";
  private static final String LEGACY_NBT_KEY_FLASHING_RIGHT_SIGNAL_LIST = "flashingRightSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_STANDARD_LEFT_SIGNAL_LIST = "sL";
  private static final String LEGACY_NBT_KEY_STANDARD_LEFT_SIGNAL_LIST = "standardLeftSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_STANDARD_RIGHT_SIGNAL_LIST = "sR";
  private static final String LEGACY_NBT_KEY_STANDARD_RIGHT_SIGNAL_LIST = "standardRightSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_THROUGH_SIGNAL_LIST = "th";
  private static final String LEGACY_NBT_KEY_THROUGH_SIGNAL_LIST = "throughSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_PEDESTRIAN_SIGNAL_LIST = "pS";
  private static final String LEGACY_NBT_KEY_PEDESTRIAN_SIGNAL_LIST = "pedestrianSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_PEDESTRIAN_BEACON_SIGNAL_LIST = "pB";
  private static final String LEGACY_NBT_KEY_PEDESTRIAN_BEACON_SIGNAL_LIST =
      "pedestrianBeaconSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_PEDESTRIAN_ACCESSORY_SIGNAL_LIST = "pA";
  private static final String LEGACY_NBT_KEY_PEDESTRIAN_ACCESSORY_SIGNAL_LIST =
      "pedestrianAccessorySignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_PROTECTED_SIGNAL_LIST = "pP";
  private static final String LEGACY_NBT_KEY_PROTECTED_SIGNAL_LIST = "protectedSignalList";

  /** @since 1.0 */
  private static final String NBT_KEY_BEACON_SIGNAL_LIST = "bS";
  private static final String LEGACY_NBT_KEY_BEACON_SIGNAL_LIST = "beaconSignalList";

  private static final String NBT_KEY_NO_TURN_BLANKOUT_SIGNAL_LIST = "ntb";

  private static final String NBT_KEY_QUEUE_JUMP_SIGNAL_LIST = "qjs";

  private static final String NBT_KEY_PREEMPT_INDICATOR_LIST = "pib";

  private static final String NBT_KEY_SENSOR_LIST = "se";
  private static final String LEGACY_NBT_KEY_SENSOR_LIST = "sensorList";

  // endregion

  // region: Instance Fields

  /**
   * The list of {@link BlockPos}es of flashing left signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> flashingLeftSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of flashing right signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> flashingRightSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of standard left signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> leftSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of standard right signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> rightSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of through/solid/ball signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> throughSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of pedestrian signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> pedestrianSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of pedestrian beacon signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> pedestrianBeaconSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of pedestrian accessory signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> pedestrianAccessorySignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of protected signals in the circuit.
   *
   * @since 1.0
   */
  private final List<BlockPos> protectedSignals = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of beacon signals in the circuit. Beacon signals flash
   * yellow in both flash mode and ramp meter active mode.
   */
  private final List<BlockPos> beaconSignals = new ArrayList<>();

  private final List<BlockPos> noTurnBlankoutSignals = new ArrayList<>();

  /**
   * Queue jump heads: the white transit bar a bus gets ahead of the general heads when transit
   * signal priority runs a queue jump on this circuit's phase. Dark at every other time, and in
   * every mode but ADVANCED.
   */
  private final List<BlockPos> queueJumpSignals = new ArrayList<>();

  /**
   * Preemption confirmation beacons: lit while a preempt triggered from this circuit runs.
   */
  private final List<BlockPos> preemptIndicators = new ArrayList<>();

  /**
   * The list of {@link BlockPos}es of sensors in the circuit.
   *
   * @since 1.0
   */
  private final ArrayList<BlockPos> sensors = new ArrayList<>();

  /**
   * Cached sensor summary from the most recent tick. The summary is expensive to compute
   * because it performs entity scans at each sensor position, and multiple callers within
   * the same controller tick may request it. The cache is keyed by world time so that it
   * automatically expires after one tick.
   */
  private transient TrafficSignalSensorSummary cachedSensorSummary = null;

  /**
   * The world time at which {@link #cachedSensorSummary} was last computed.
   */
  private transient long cachedSensorSummaryTick = -1;

  // endregion

  // region: Instance Methods

  /**
   * Gets a {@link TrafficSignalControllerCircuit} object from the given {@link NBTTagCompound}.
   *
   * @param nbt The {@link NBTTagCompound} containing the data for the
   *            {@link TrafficSignalControllerCircuit} object in NBT format.
   *
   * @return The {@link TrafficSignalControllerCircuit} object from the given
   *     {@link NBTTagCompound}.
   *
   * @throws IllegalArgumentException If the given {@link NBTTagCompound} is null.
   * @see #toNBT()
   * @since 1.0
   */
  public static TrafficSignalControllerCircuit fromNBT(NBTTagCompound nbt) {
    // Validate the NBT
    if (nbt == null) {
      throw new IllegalArgumentException("The NBT cannot be null.");
    }

    // Create the circuit
    TrafficSignalControllerCircuit circuit = new TrafficSignalControllerCircuit();

    // Deserialize flashing left signals
    circuit.flashingLeftSignals.addAll(readPosList(nbt, NBT_KEY_FLASHING_LEFT_SIGNAL_LIST,
        LEGACY_NBT_KEY_FLASHING_LEFT_SIGNAL_LIST));

    // Deserialize flashing right signals
    circuit.flashingRightSignals.addAll(readPosList(nbt, NBT_KEY_FLASHING_RIGHT_SIGNAL_LIST,
        LEGACY_NBT_KEY_FLASHING_RIGHT_SIGNAL_LIST));

    // Deserialize standard left signals
    circuit.leftSignals.addAll(readPosList(nbt, NBT_KEY_STANDARD_LEFT_SIGNAL_LIST,
        LEGACY_NBT_KEY_STANDARD_LEFT_SIGNAL_LIST));

    // Deserialize standard right signals
    circuit.rightSignals.addAll(readPosList(nbt, NBT_KEY_STANDARD_RIGHT_SIGNAL_LIST,
        LEGACY_NBT_KEY_STANDARD_RIGHT_SIGNAL_LIST));

    // Deserialize through/solid/ball signals
    circuit.throughSignals.addAll(readPosList(nbt, NBT_KEY_THROUGH_SIGNAL_LIST,
        LEGACY_NBT_KEY_THROUGH_SIGNAL_LIST));

    // Deserialize pedestrian signals
    circuit.pedestrianSignals.addAll(readPosList(nbt, NBT_KEY_PEDESTRIAN_SIGNAL_LIST,
        LEGACY_NBT_KEY_PEDESTRIAN_SIGNAL_LIST));

    // Deserialize pedestrian beacon signals
    circuit.pedestrianBeaconSignals.addAll(readPosList(nbt, NBT_KEY_PEDESTRIAN_BEACON_SIGNAL_LIST,
        LEGACY_NBT_KEY_PEDESTRIAN_BEACON_SIGNAL_LIST));

    // Deserialize pedestrian accessory signals
    circuit.pedestrianAccessorySignals.addAll(readPosList(nbt,
        NBT_KEY_PEDESTRIAN_ACCESSORY_SIGNAL_LIST, LEGACY_NBT_KEY_PEDESTRIAN_ACCESSORY_SIGNAL_LIST));

    // Deserialize protected signals
    circuit.protectedSignals.addAll(readPosList(nbt, NBT_KEY_PROTECTED_SIGNAL_LIST,
        LEGACY_NBT_KEY_PROTECTED_SIGNAL_LIST));

    // Deserialize beacon signals (new field — absent in old NBT data is handled gracefully)
    if (nbt.hasKey(NBT_KEY_BEACON_SIGNAL_LIST) || nbt.hasKey(LEGACY_NBT_KEY_BEACON_SIGNAL_LIST)) {
      circuit.beaconSignals.addAll(readPosList(nbt, NBT_KEY_BEACON_SIGNAL_LIST,
          LEGACY_NBT_KEY_BEACON_SIGNAL_LIST));
    }

    if (nbt.hasKey(NBT_KEY_NO_TURN_BLANKOUT_SIGNAL_LIST)) {
      circuit.noTurnBlankoutSignals.addAll(
          SerializationUtils.getBlockPosListFromBlockPosNBTArray(
              nbt.getTag(NBT_KEY_NO_TURN_BLANKOUT_SIGNAL_LIST)));
    }

    if (nbt.hasKey(NBT_KEY_QUEUE_JUMP_SIGNAL_LIST)) {
      circuit.queueJumpSignals.addAll(
          SerializationUtils.getBlockPosListFromBlockPosNBTArray(
              nbt.getTag(NBT_KEY_QUEUE_JUMP_SIGNAL_LIST)));
    }

    if (nbt.hasKey(NBT_KEY_PREEMPT_INDICATOR_LIST)) {
      circuit.preemptIndicators.addAll(
          SerializationUtils.getBlockPosListFromBlockPosNBTArray(
              nbt.getTag(NBT_KEY_PREEMPT_INDICATOR_LIST)));
    }

    // Deserialize sensors
    circuit.sensors.addAll(readPosList(nbt, NBT_KEY_SENSOR_LIST, LEGACY_NBT_KEY_SENSOR_LIST));

    // Strip legacy long-form keys so the owning controller's next save produces short-form
    // output. fromNBT receives the controller's subtag directly, so modifications persist to
    // the controller's cached compound and through the next writeNBT.
    nbt.removeTag(LEGACY_NBT_KEY_FLASHING_LEFT_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_FLASHING_RIGHT_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_STANDARD_LEFT_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_STANDARD_RIGHT_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_THROUGH_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_PEDESTRIAN_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_PEDESTRIAN_BEACON_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_PEDESTRIAN_ACCESSORY_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_PROTECTED_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_BEACON_SIGNAL_LIST);
    nbt.removeTag(LEGACY_NBT_KEY_SENSOR_LIST);

    // Return the circuit
    return circuit;
  }

  /**
   * Deserializes a BlockPos list from the supplied NBT compound, preferring the short key but
   * falling back to the legacy long key for worlds saved before the short-key optimization.
   * Returns an empty list if neither key is present.
   */
  private static List<BlockPos> readPosList(NBTTagCompound nbt, String shortKey,
      String legacyKey) {
    if (nbt.hasKey(shortKey)) {
      return SerializationUtils.getBlockPosListFromBlockPosNBTArray(nbt.getTag(shortKey));
    }
    if (nbt.hasKey(legacyKey)) {
      return SerializationUtils.getBlockPosListFromBlockPosNBTArray(nbt.getTag(legacyKey));
    }
    return new ArrayList<>();
  }

  /**
   * Gets the list of {@link BlockPos}es of flashing left signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of flashing left signals in the circuit.
   *
   * @see #flashingLeftSignals
   * @since 1.0
   */
  public List<BlockPos> getFlashingLeftSignals() {
    return flashingLeftSignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of flashing right signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of flashing right signals in the circuit.
   *
   * @see #flashingRightSignals
   * @since 1.0
   */
  public List<BlockPos> getFlashingRightSignals() {
    return flashingRightSignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of standard left signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of standard left signals in the circuit.
   *
   * @see #leftSignals
   * @since 1.0
   */
  public List<BlockPos> getLeftSignals() {
    return leftSignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of standard right signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of standard right signals in the circuit.
   *
   * @see #rightSignals
   * @since 1.0
   */
  public List<BlockPos> getRightSignals() {
    return rightSignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of through/solid/ball signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of through/solid/ball signals in the circuit.
   *
   * @see #throughSignals
   * @since 1.0
   */
  public List<BlockPos> getThroughSignals() {
    return throughSignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of pedestrian signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of pedestrian signals in the circuit.
   *
   * @see #pedestrianSignals
   * @since 1.0
   */
  public List<BlockPos> getPedestrianSignals() {
    return pedestrianSignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of pedestrian beacon signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of pedestrian beacon signals in the circuit.
   *
   * @see #pedestrianBeaconSignals
   * @since 1.0
   */
  public List<BlockPos> getPedestrianBeaconSignals() {
    return pedestrianBeaconSignals;
  }

  /**
   * The pedestrian beacons that run an approach sequence of their own -- HAWKs -- plus any beacon
   * whose block cannot be read (no world, or the position no longer holds a controllable signal),
   * which is treated the way every pedestrian beacon was before the distinction existed.
   *
   * @param world the world the beacons are in, or {@code null}
   *
   * @return the HAWK-style pedestrian beacons, a new list
   *
   * @see AbstractBlockControllableSignal#isFlashOnCallBeacon()
   * @since 2026.9
   */
  public List<BlockPos> getHawkBeaconSignals(World world) {
    return partitionPedestrianBeacons(world, false);
  }

  /**
   * The pedestrian beacons that simply flash while called -- RRFBs and in-roadway warning lights
   * -- and so belong on with the WALK rather than with a HAWK's approach.
   *
   * @param world the world the beacons are in, or {@code null}
   *
   * @return the flash-on-call pedestrian beacons, a new list
   *
   * @see AbstractBlockControllableSignal#isFlashOnCallBeacon()
   * @since 2026.9
   */
  public List<BlockPos> getFlashOnCallBeaconSignals(World world) {
    return partitionPedestrianBeacons(world, true);
  }

  private List<BlockPos> partitionPedestrianBeacons(World world, boolean flashOnCall) {
    List<BlockPos> matching = new ArrayList<>();
    for (BlockPos pos : pedestrianBeaconSignals) {
      boolean isFlashOnCall = false;
      if (world != null) {
        // Cached: NORMAL rebuilds phases every tick, and a plain read loads the chunk.
        Block block = LinkedDeviceStateCache.blockState(world, pos).getBlock();
        isFlashOnCall = block instanceof AbstractBlockControllableSignal
            && ((AbstractBlockControllableSignal) block).isFlashOnCallBeacon();
      }
      if (isFlashOnCall == flashOnCall) {
        matching.add(pos);
      }
    }
    return matching;
  }

  /**
   * Whether the circuit has any vehicle signal heads at all -- left, right, through, protected
   * or flashing-arrow -- which is what decides whether it needs a yellow and an all-red to be
   * brought to a stop.
   *
   * @return {@code true} if any vehicle head is linked
   *
   * @since 2026.9
   */
  public boolean hasVehicleSignals() {
    return !(flashingLeftSignals.isEmpty() && flashingRightSignals.isEmpty()
        && leftSignals.isEmpty() && rightSignals.isEmpty() && throughSignals.isEmpty()
        && protectedSignals.isEmpty());
  }

  /**
   * Gets the list of {@link BlockPos}es of pedestrian accessory signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of pedestrian accessory signals in the circuit.
   *
   * @see #pedestrianAccessorySignals
   * @since 1.0
   */
  public List<BlockPos> getPedestrianAccessorySignals() {
    return pedestrianAccessorySignals;
  }

  /**
   * Gets the list of {@link BlockPos}es of protected signals in the circuit.
   *
   * @return The list of {@link BlockPos}es of protected signals in the circuit.
   *
   * @see #protectedSignals
   * @since 1.0
   */
  public List<BlockPos> getProtectedSignals() {
    return protectedSignals;
  }

  public List<BlockPos> getBeaconSignals() {
    return beaconSignals;
  }

  public List<BlockPos> getNoTurnBlankoutSignals() {
    return noTurnBlankoutSignals;
  }

  public List<BlockPos> getQueueJumpSignals() {
    return queueJumpSignals;
  }

  public List<BlockPos> getPreemptIndicators() {
    return preemptIndicators;
  }

  /**
   * Gets the list of {@link BlockPos}es of sensors in the circuit.
   *
   * @return The list of {@link BlockPos}es of sensors in the circuit.
   *
   * @see #sensors
   * @since 1.0
   */
  public List<BlockPos> getSensors() {
    return sensors;
  }

  /**
   * Gets the count of waiting entities at all sensors in the circuit.
   *
   * @return The count of waiting entities at all sensors in the circuit.
   *
   * @since 1.0
   */
  public TrafficSignalSensorSummary getSensorsWaitingSummary(World world) {
    // Return cached summary if it was computed during this same world tick
    long currentTick = world.getTotalWorldTime();
    if (cachedSensorSummary != null && cachedSensorSummaryTick == currentTick) {
      return cachedSensorSummary;
    }

    // Create variables to track counts
    int standardAll = 0, leftAll = 0, protectedAll = 0, rightAll = 0;
    int standardEast = 0, leftEast = 0, protectedEast = 0, rightEast = 0;
    int standardWest = 0, leftWest = 0, protectedWest = 0, rightWest = 0;
    int standardNorth = 0, leftNorth = 0, protectedNorth = 0, rightNorth = 0;
    int standardSouth = 0, leftSouth = 0, protectedSouth = 0, rightSouth = 0;
    int preemptDetectorCalls = 0;
    int transitDetectorCalls = 0;

    // Loop through each sensor and count appropriately
    for (BlockPos sensorPos : sensors) {
      // A sensor whose chunk is not loaded has nothing to detect. Asking for its tile entity
      // would load the chunk from disk on every poll, and keep it loaded with nobody near it.
      if (!world.isBlockLoaded(sensorPos)) {
        continue;
      }
      TileEntity tileEntity = world.getTileEntity(sensorPos);
      if (tileEntity instanceof TileEntityPreemptDetector) {
        // A preempt detector is linked like a sensor but counts no vehicles: it only calls the
        // preempts that trigger on this circuit's detectors.
        if (((TileEntityPreemptDetector) tileEntity).isCalled()) {
          preemptDetectorCalls++;
        }
        if (((TileEntityPreemptDetector) tileEntity).isTransitCalled()) {
          transitDetectorCalls++;
        }
      } else if (tileEntity instanceof TileEntityTrafficSignalSensor) {
        TileEntityTrafficSignalSensor tileEntityTrafficSignalSensor
            = (TileEntityTrafficSignalSensor) tileEntity;
        int standardCount = tileEntityTrafficSignalSensor.scanEntities();
        int leftCount = tileEntityTrafficSignalSensor.scanLeftEntities();
        int protectedCount = tileEntityTrafficSignalSensor.scanProtectedEntities();
        int rightCount = tileEntityTrafficSignalSensor.scanRightEntities();
        standardAll += standardCount;
        leftAll += leftCount;
        protectedAll += protectedCount;
        rightAll += rightCount;

        // Get the direction of the sensor
        IBlockState blockState = world.getBlockState(sensorPos);
        // An eight-way sensor (AbstractBlockTrafficSignalSensorHZEight) has no BlockHorizontal
        // FACING; reading it threw and faulted the controller. It counts in the totals only.
        EnumFacing sensorFacingDirection =
            blockState.getPropertyKeys().contains(BlockHorizontal.FACING)
                ? blockState.getValue(BlockHorizontal.FACING) : null;
        if (sensorFacingDirection == EnumFacing.EAST) {
          standardEast += standardCount;
          leftEast += leftCount;
          protectedEast += protectedCount;
          rightEast += rightCount;
        } else if (sensorFacingDirection == EnumFacing.WEST) {
          standardWest += standardCount;
          leftWest += leftCount;
          protectedWest += protectedCount;
          rightWest += rightCount;
        } else if (sensorFacingDirection == EnumFacing.NORTH) {
          standardNorth += standardCount;
          leftNorth += leftCount;
          protectedNorth += protectedCount;
          rightNorth += rightCount;
        } else if (sensorFacingDirection == EnumFacing.SOUTH) {
          standardSouth += standardCount;
          leftSouth += leftCount;
          protectedSouth += protectedCount;
          rightSouth += rightCount;
        }
      }
    }

    // Cache and return new summary object
    cachedSensorSummary = new TrafficSignalSensorSummary(standardAll, standardEast, standardWest,
        standardNorth, standardSouth,
        leftAll, leftEast, leftWest, leftNorth, leftSouth, protectedAll,
        protectedEast, protectedWest, protectedNorth, protectedSouth,
        rightAll, rightEast, rightWest, rightNorth, rightSouth)
        .withPreemptDetectorCalls(preemptDetectorCalls)
        .withTransitDetectorCalls(transitDetectorCalls);
    cachedSensorSummaryTick = currentTick;
    return cachedSensorSummary;
  }

  /**
   * Gets the total request count from all pedestrian accessories in the circuit.
   *
   * @return The total request count from all pedestrian accessories in the circuit.
   *
   * @since 1.0
   */
  public int getPedestrianAccessoriesRequestCount(World world) {
    int count = 0;
    for (BlockPos accessoryPos : pedestrianAccessorySignals) {
      if (!world.isBlockLoaded(accessoryPos)) {
        continue; // as for sensors: never load a chunk to ask
      }
      TileEntity tileEntity = world.getTileEntity(accessoryPos);
      if (tileEntity instanceof TileEntityTrafficSignalTickableRequester) {
        TileEntityTrafficSignalTickableRequester tileEntityTrafficSignalTickableRequester
            = (TileEntityTrafficSignalTickableRequester) tileEntity;
        count += tileEntityTrafficSignalTickableRequester.getRequestCount();
      }
    }
    return count;
  }

  /**
   * Resets the request count for all pedestrian accessories in the circuit.
   *
   * @since 1.0
   */
  public void resetPedestrianAccessoriesRequestCount(World world) {
    for (BlockPos accessoryPos : pedestrianAccessorySignals) {
      if (!world.isBlockLoaded(accessoryPos)) {
        continue;
      }
      TileEntity tileEntity = world.getTileEntity(accessoryPos);
      if (tileEntity instanceof TileEntityTrafficSignalTickableRequester) {
        TileEntityTrafficSignalTickableRequester tileEntityTrafficSignalTickableRequester
            = (TileEntityTrafficSignalTickableRequester) tileEntity;
        tileEntityTrafficSignalTickableRequester.resetRequestCount();
      }
    }
  }

  /**
   * Powers off all signal devices linked to this circuit in the specified {@link World}.
   *
   * @param world The {@link World} in which the signal devices are located.
   */
  public void powerOffAllSignals(World world) {
    forAllSignals(signal -> {
      if (!world.isBlockLoaded(signal)) {
        return;
      }
      net.minecraft.block.state.IBlockState before = world.getBlockState(signal);
      AbstractBlockControllableSignal.changeSignalColor(world, signal,
          AbstractBlockControllableSignal.SIGNAL_OFF);
      boolean changed = world.getBlockState(signal) != before;
      // Mark signal TEs as power-loss-off so they can drop their light level
      net.minecraft.tileentity.TileEntity te = world.getTileEntity(signal);
      if (te instanceof com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) {
        com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead head =
            (com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) te;
        changed |= !head.isPowerLossOff();
        head.setPowerLossOff(true);
      }
      if (te instanceof com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNew) {
        com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNew crosswalk =
            (com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNew) te;
        changed |= !crosswalk.isPowerLossOff();
        crosswalk.setPowerLossOff(true);
      }
      // Force light update so getLightValue is re-queried, but only for a head that just went
      // dark: this runs again and again for as long as the power is out.
      if (changed) {
        world.checkLight(signal);
      }
    });
    // A preemption beacon is lit by a flag on its tile entity, not by a signal colour
    for (BlockPos indicator : preemptIndicators) {
      if (world.isBlockLoaded(indicator)) {
        net.minecraft.tileentity.TileEntity te = world.getTileEntity(indicator);
        if (te instanceof com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficBeacon) {
          ((com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficBeacon) te)
              .setControllerLit(false);
        }
      }
    }
  }

  /**
   * Executes the specified {@link java.util.function.Consumer} for each signal device linked to
   * this circuit.
   *
   * @param action The {@link java.util.function.Consumer} to execute for each signal device linked
   *               to this circuit.
   *
   * @since 1.0
   */
  public void forAllSignals(java.util.function.Consumer<? super BlockPos> action) {
    throughSignals.forEach(action);
    leftSignals.forEach(action);
    rightSignals.forEach(action);
    flashingLeftSignals.forEach(action);
    flashingRightSignals.forEach(action);
    pedestrianSignals.forEach(action);
    pedestrianBeaconSignals.forEach(action);
    pedestrianAccessorySignals.forEach(action);
    protectedSignals.forEach(action);
    beaconSignals.forEach(action);
    noTurnBlankoutSignals.forEach(action);
    queueJumpSignals.forEach(action);
    preemptIndicators.forEach(action);
  }

  /**
   * Gets a boolean indicating whether the specified device {@link BlockPos} is linked to this
   * circuit.
   *
   * @param devicePos The {@link BlockPos} of the device to check.
   *
   * @return True if the specified device {@link BlockPos} is linked to this circuit, false
   *     otherwise.
   *
   * @since 1.0
   */
  public boolean isDeviceLinked(BlockPos devicePos) {
    return throughSignals.contains(devicePos) ||
        leftSignals.contains(devicePos) ||
        rightSignals.contains(devicePos) ||
        flashingLeftSignals.contains(devicePos) ||
        flashingRightSignals.contains(devicePos) ||
        pedestrianSignals.contains(devicePos) ||
        pedestrianBeaconSignals.contains(devicePos) ||
        pedestrianAccessorySignals.contains(devicePos) ||
        protectedSignals.contains(devicePos) ||
        beaconSignals.contains(devicePos) ||
        noTurnBlankoutSignals.contains(devicePos) ||
        queueJumpSignals.contains(devicePos) ||
        preemptIndicators.contains(devicePos) ||
        sensors.contains(devicePos);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a flashing left
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkFlashingLeftSignals(List<BlockPos> signalPoses) {
    return flashingLeftSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a flashing right
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkFlashingRightSignals(List<BlockPos> signalPoses) {
    return flashingRightSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a standard left
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkLeftSignals(List<BlockPos> signalPoses) {
    return leftSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a standard right
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkRightSignals(List<BlockPos> signalPoses) {
    return rightSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a
   * through/solid/ball signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkThroughSignals(List<BlockPos> signalPoses) {
    return throughSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a pedestrian
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkPedestrianSignals(List<BlockPos> signalPoses) {
    return pedestrianSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a pedestrian beacon
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkPedestrianBeaconSignals(List<BlockPos> signalPoses) {
    return pedestrianBeaconSignals.addAll(signalPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a pedestrian
   * accessory signal.
   *
   * @param buttonPoses The list of {@link BlockPos}es of signal to link.
   *
   * @since 1.0
   */
  public boolean linkPedestrianAccessorySignals(List<BlockPos> buttonPoses) {
    return pedestrianAccessorySignals.addAll(buttonPoses);
  }

  /**
   * Links each signal {@link BlockPos} in the specified list to this circuit as a protected
   * signal.
   *
   * @param signalPoses The list of {@link BlockPos}es of signals to link.
   *
   * @since 1.0
   */
  public boolean linkProtectedSignals(List<BlockPos> signalPoses) {
    return protectedSignals.addAll(signalPoses);
  }

  /**
   * Links each sensor {@link BlockPos} in the specified list to this circuit.
   *
   * @param sensorPoses The list of {@link BlockPos}es of sensors to link.
   *
   * @since 1.0
   */
  public boolean linkSensors(List<BlockPos> sensorPoses) {
    return sensors.addAll(sensorPoses);
  }

  /**
   * Tries to link the devices in the specified device {@link BlockPos} list to this circuit (for
   * migration from previous NBT data format). If the device is not an
   * {@link AbstractBlockControllableSignal} or {@link AbstractBlockTrafficSignalSensor} then it is
   * ignored. If specified boolean {@code isSensorsList} is true, then the devices will be linked as
   * sensors, otherwise they will be linked as signals. Signal lists can be any type of signal, but
   * sensor lists must be sensors.
   *
   * @param linkWorld     The {@link World} to link the devices in.
   * @param devicePosList The list of {@link BlockPos}es of devices to link.
   * @param isSensorsList Whether the list is a list of sensors. If true, the devices will be linked
   *                      as sensors, otherwise they will be linked as signals.
   *
   * @since 1.0
   */
  public void tryLinkDevicesMigration(World linkWorld, List<BlockPos> devicePosList,
      boolean isSensorsList) {
    devicePosList.forEach(signalPos -> {
      try {
        if (signalPos != null) {
          if (isSensorsList) {
            linkSensor(signalPos);
          } else {
            AbstractBlockControllableSignal controllableSignal
                = AbstractBlockControllableSignal.getSignalBlockInstanceOrNull(linkWorld,
                signalPos);
            if (controllableSignal != null) {
              SIGNAL_SIDE signalSide = controllableSignal.getSignalSide(linkWorld, signalPos);
              boolean linked = linkDevice(signalPos, signalSide);
              if (linked) {
                LOGGER.debug(
                    "Linked device at " + signalPos + " to circuit on side " + signalSide.name());
              } else {
                LOGGER.error("Failed to link device (tryLinkDevices) at " +
                    signalPos +
                    " to " +
                    "circuit!");
              }
            } else {
              LOGGER.error("Failed to link device (tryLinkDevices) at " +
                  signalPos +
                  " to " +
                  "circuit because it was null!");
            }
          }
        }
      } catch (Exception e) {
        LOGGER.error(
            "Error linking device (tryLinkDevices) at " + signalPos + " to circuit!", e);
      }
    });
  }

  /**
   * Links the specified sensor {@link BlockPos} to this circuit
   *
   * @param sensorPos The {@link BlockPos} of the sensor to link.
   *
   * @since 1.0
   */
  public boolean linkSensor(BlockPos sensorPos) {
    return sensors.add(sensorPos);
  }

  /**
   * Links the specified device {@link BlockPos} to this circuit with the specified
   * {@link SIGNAL_SIDE}
   *
   * @param devicePos The {@link BlockPos} of the device to link.
   * @param side      The {@link SIGNAL_SIDE} of the device to link.
   *
   * @since 1.0
   */
  public boolean linkDevice(BlockPos devicePos, SIGNAL_SIDE side) {
    if (side == SIGNAL_SIDE.LEFT) {
      return linkLeftSignal(devicePos);
    } else if (side == SIGNAL_SIDE.RIGHT) {
      return linkRightSignal(devicePos);
    } else if (side == SIGNAL_SIDE.THROUGH) {
      return linkThroughSignal(devicePos);
    } else if (side == SIGNAL_SIDE.PEDESTRIAN) {
      return linkPedestrianSignal(devicePos);
    } else if (side == SIGNAL_SIDE.PEDESTRIAN_BEACON) {
      return linkPedestrianBeaconSignal(devicePos);
    } else if (side == SIGNAL_SIDE.PEDESTRIAN_ACCESSORY) {
      return linkPedestrianAccessorySignal(devicePos);
    } else if (side == SIGNAL_SIDE.PROTECTED) {
      return linkProtectedSignal(devicePos);
    } else if (side == SIGNAL_SIDE.FLASHING_LEFT) {
      return linkFlashingLeftSignal(devicePos);
    } else if (side == SIGNAL_SIDE.FLASHING_RIGHT) {
      return linkFlashingRightSignal(devicePos);
    } else if (side == SIGNAL_SIDE.BIMODAL_LEFT) {
      // Dual membership: the head is both the FYA head and the protected green arrow.
      boolean linked = linkFlashingLeftSignal(devicePos);
      linked |= linkLeftSignal(devicePos);
      return linked;
    } else if (side == SIGNAL_SIDE.BIMODAL_RIGHT) {
      boolean linked = linkFlashingRightSignal(devicePos);
      linked |= linkRightSignal(devicePos);
      return linked;
    } else if (side == SIGNAL_SIDE.BEACON) {
      return linkBeaconSignal(devicePos);
    } else if (side == SIGNAL_SIDE.NO_TURN_BLANKOUT) {
      return linkNoTurnBlankoutSignal(devicePos);
    } else if (side == SIGNAL_SIDE.QUEUE_JUMP) {
      return linkQueueJumpSignal(devicePos);
    } else if (side == SIGNAL_SIDE.PREEMPT_INDICATOR) {
      return preemptIndicators.add(devicePos);
    } else if (side == SIGNAL_SIDE.NA_SENSOR) {
      return linkSensor(devicePos);
    }
    return false;
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a standard left signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkLeftSignal(BlockPos signalPos) {
    return leftSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a standard right signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkRightSignal(BlockPos signalPos) {
    return rightSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a through/solid/ball signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkThroughSignal(BlockPos signalPos) {
    return throughSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a pedestrian signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkPedestrianSignal(BlockPos signalPos) {
    return pedestrianSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a pedestrian beacon signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkPedestrianBeaconSignal(BlockPos signalPos) {
    return pedestrianBeaconSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a pedestrian accessory signal.
   *
   * @param buttonPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkPedestrianAccessorySignal(BlockPos buttonPos) {
    return pedestrianAccessorySignals.add(buttonPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a protected signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkProtectedSignal(BlockPos signalPos) {
    return protectedSignals.add(signalPos);
  }

  public boolean linkBeaconSignal(BlockPos signalPos) {
    return beaconSignals.add(signalPos);
  }

  public boolean linkNoTurnBlankoutSignal(BlockPos signalPos) {
    return noTurnBlankoutSignals.add(signalPos);
  }

  public boolean linkQueueJumpSignal(BlockPos signalPos) {
    return queueJumpSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a flashing left signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkFlashingLeftSignal(BlockPos signalPos) {
    return flashingLeftSignals.add(signalPos);
  }

  /**
   * Links the specified signal {@link BlockPos} to this circuit as a flashing right signal
   *
   * @param signalPos The {@link BlockPos} of the signal to link.
   *
   * @since 1.0
   */
  public boolean linkFlashingRightSignal(BlockPos signalPos) {
    return flashingRightSignals.add(signalPos);
  }

  /**
   * Unlinks the specified device {@link BlockPos} from this circuit, if it is linked.
   *
   * @param blockPos The {@link BlockPos} of the device to unlink.
   *
   * @return True if the device was unlinked, false otherwise.
   *
   * @since 1.0
   */
  public boolean unlinkDevice(BlockPos blockPos) {
    boolean removed = false;
    if (blockPos != null) {
      removed = throughSignals.remove(blockPos);
      removed |= leftSignals.remove(blockPos);
      removed |= rightSignals.remove(blockPos);
      removed |= flashingLeftSignals.remove(blockPos);
      removed |= flashingRightSignals.remove(blockPos);
      removed |= pedestrianSignals.remove(blockPos);
      removed |= pedestrianBeaconSignals.remove(blockPos);
      removed |= pedestrianAccessorySignals.remove(blockPos);
      removed |= protectedSignals.remove(blockPos);
      removed |= beaconSignals.remove(blockPos);
      removed |= noTurnBlankoutSignals.remove(blockPos);
      removed |= queueJumpSignals.remove(blockPos);
      removed |= preemptIndicators.remove(blockPos);
      removed |= sensors.remove(blockPos);
    }
    return removed;
  }

  /**
   * Gets the size of this circuit in terms of the number of connected devices.
   *
   * @return The size of this circuit.
   *
   * @since 1.0
   */
  public int getSize() {
    // Bimodal FYA heads sit in both a flashing list and its plain counterpart; count each
    // such device once.
    int bimodalDuplicates = 0;
    for (BlockPos pos : flashingLeftSignals) {
      if (leftSignals.contains(pos)) {
        bimodalDuplicates++;
      }
    }
    for (BlockPos pos : flashingRightSignals) {
      if (rightSignals.contains(pos)) {
        bimodalDuplicates++;
      }
    }
    return flashingLeftSignals.size() +
        flashingRightSignals.size() +
        leftSignals.size() +
        rightSignals.size() -
        bimodalDuplicates +
        throughSignals.size() +
        pedestrianSignals.size() +
        pedestrianBeaconSignals.size() +
        pedestrianAccessorySignals.size() +
        protectedSignals.size() +
        beaconSignals.size() +
        noTurnBlankoutSignals.size() +
        queueJumpSignals.size() +
        preemptIndicators.size() +
        sensors.size();
  }

  // endregion

  // region: Serialization Methods

  /**
   * Gets a boolean indicating whether all the signals in this circuit are facing the same
   * direction.
   *
   * @param world The {@link World} to check the signals in.
   *
   * @return {@code true} if all the signals in this circuit are facing the same direction,
   *     {@code false} otherwise.
   *
   * @since 1.0
   */
  public boolean areSignalsFacingSameDirection(World world) {
    // Cached rather than read: NORMAL calls this for its active circuit every tick, and a plain
    // read loads the chunk of every head that is out of range (LinkedDeviceStateCache).
    return areSignalsFacingSameDirection(pos -> {
      IBlockState blockState = LinkedDeviceStateCache.blockState(world, pos);
      if (blockState.getBlock() instanceof AbstractBlockControllableSignal) {
        return blockState.getValue(BlockHorizontal.FACING);
      }
      return null;
    });
  }

  /**
   * Function-based overload of {@link #areSignalsFacingSameDirection(World)} for unit testing
   * without a Minecraft {@link World}. The {@code facingResolver} returns the
   * {@link EnumFacing} of the signal at a given position, or {@code null} if the position
   * doesn't carry a usable facing (unloaded chunk, non-signal block, missing FACING property).
   * Positions that resolve to {@code null} are skipped — they don't constrain the result.
   *
   * <p>Iterates the same signal lists as the {@code World} overload (flashing left/right,
   * standard left/right, throughs, protecteds, pedestrian beacons). Returns {@code true} if
   * every resolvable facing in those lists is identical, {@code false} on the first
   * mismatch.</p>
   *
   * @param facingResolver Position-to-facing lookup; returns {@code null} for positions to
   *                       skip. Must not be {@code null}.
   *
   * @return {@code true} if all the circuit's signals share one facing (or no facings are
   *     resolvable), {@code false} on first mismatch.
   *
   * @since 1.0
   */
  public boolean areSignalsFacingSameDirection(Function<BlockPos, EnumFacing> facingResolver) {
    EnumFacing encountered = null;
    @SuppressWarnings("unchecked")
    List<BlockPos>[] lists = (List<BlockPos>[]) new List<?>[] {
        flashingLeftSignals, flashingRightSignals, leftSignals, rightSignals,
        throughSignals, protectedSignals, pedestrianBeaconSignals
    };
    for (List<BlockPos> list : lists) {
      for (BlockPos signalPos : list) {
        EnumFacing facing = facingResolver.apply(signalPos);
        if (facing == null) {
          continue;
        }
        if (encountered == null) {
          encountered = facing;
        } else if (encountered != facing) {
          return false;
        }
      }
    }
    return true;
  }

  /**
   * Gets an {@link NBTTagCompound} containing the data for this circuit in NBT format.
   *
   * @return The {@link NBTTagCompound} containing the data for this circuit in NBT format.
   *     <p>
   *     The returned {@link NBTTagCompound} can be used to reconstruct the
   *     {@link TrafficSignalControllerCircuit} object.
   *     </p>
   *
   * @see #fromNBT(NBTTagCompound)
   * @since 1.0
   */
  public NBTTagCompound toNBT() {
    // Create the compound
    NBTTagCompound compound = new NBTTagCompound();

    // Serialize flashing left signals
    compound.setTag(NBT_KEY_FLASHING_LEFT_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(flashingLeftSignals));

    // Serialize flashing right signals
    compound.setTag(NBT_KEY_FLASHING_RIGHT_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(flashingRightSignals));

    // Serialize standard left signals
    compound.setTag(NBT_KEY_STANDARD_LEFT_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(leftSignals));

    // Serialize standard right signals
    compound.setTag(NBT_KEY_STANDARD_RIGHT_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(rightSignals));

    // Serialize through/solid/ball signals
    compound.setTag(NBT_KEY_THROUGH_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(throughSignals));

    // Serialize pedestrian signals
    compound.setTag(NBT_KEY_PEDESTRIAN_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(pedestrianSignals));

    // Serialize pedestrian beacon signals
    compound.setTag(NBT_KEY_PEDESTRIAN_BEACON_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(pedestrianBeaconSignals));

    // Serialize pedestrian accessory signals
    compound.setTag(NBT_KEY_PEDESTRIAN_ACCESSORY_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(pedestrianAccessorySignals));

    // Serialize protected signals
    compound.setTag(NBT_KEY_PROTECTED_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(protectedSignals));

    // Serialize beacon signals
    compound.setTag(NBT_KEY_BEACON_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(beaconSignals));

    compound.setTag(NBT_KEY_NO_TURN_BLANKOUT_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(noTurnBlankoutSignals));

    compound.setTag(NBT_KEY_QUEUE_JUMP_SIGNAL_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(queueJumpSignals));

    compound.setTag(NBT_KEY_PREEMPT_INDICATOR_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(preemptIndicators));

    // Serialize sensors
    compound.setTag(NBT_KEY_SENSOR_LIST,
        SerializationUtils.getBlockPosNBTArrayFromBlockPosList(sensors));

    // Return the compound
    return compound;
  }

  /**
   * Gets the hash code of this {@link TrafficSignalControllerCircuit} object.
   *
   * @return The hash code of this {@link TrafficSignalControllerCircuit} object.
   *
   * @since 1.0
   */
  @Override
  public int hashCode() {
    return Objects.hash(flashingLeftSignals, flashingRightSignals, leftSignals, rightSignals,
        throughSignals,
        pedestrianSignals, pedestrianBeaconSignals, pedestrianAccessorySignals, protectedSignals,
        beaconSignals, noTurnBlankoutSignals, queueJumpSignals, preemptIndicators, sensors);
  }

  /**
   * Checks if the given {@link Object} is equal to this {@link TrafficSignalControllerCircuit}
   * object.
   *
   * @param o The {@link Object} to check.
   *
   * @return {@code true} if the given {@link Object} is equal to this
   *     {@link TrafficSignalControllerCircuit} object, {@code false} otherwise.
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
    TrafficSignalControllerCircuit that = (TrafficSignalControllerCircuit) o;
    return Objects.equals(flashingLeftSignals, that.flashingLeftSignals) &&
        Objects.equals(flashingRightSignals, that.flashingRightSignals) &&
        Objects.equals(leftSignals, that.leftSignals) &&
        Objects.equals(rightSignals, that.rightSignals) &&
        Objects.equals(throughSignals, that.throughSignals) &&
        Objects.equals(pedestrianSignals, that.pedestrianSignals) &&
        Objects.equals(pedestrianBeaconSignals, that.pedestrianBeaconSignals) &&
        Objects.equals(pedestrianAccessorySignals, that.pedestrianAccessorySignals) &&
        Objects.equals(protectedSignals, that.protectedSignals) &&
        Objects.equals(beaconSignals, that.beaconSignals) &&
        Objects.equals(noTurnBlankoutSignals, that.noTurnBlankoutSignals) &&
        Objects.equals(queueJumpSignals, that.queueJumpSignals) &&
        Objects.equals(preemptIndicators, that.preemptIndicators) &&
        Objects.equals(sensors, that.sensors);
  }

  // endregion
}
