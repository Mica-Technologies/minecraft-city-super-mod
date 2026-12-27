package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import java.util.ArrayList;
import java.util.Objects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The class representation of a list of traffic signal controller circuits in a format which can be
 * easily serialized and deserialized as Minecraft NBT data.
 *
 * @author Mica Technologies
 * @version 1.0
 * @see #fromNBT(NBTTagCompound)
 * @see #toNBT()
 * @since 2023.2.0
 */
public class TrafficSignalControllerCircuits {
  // region: Static/Constant Fields

  private static final org.apache.logging.log4j.Logger LOGGER =
      org.apache.logging.log4j.LogManager.getLogger(TrafficSignalControllerCircuits.class);

  /**
   * The highest circuit index {@link #fromNBT(NBTTagCompound)} loads. A stray large key would
   * otherwise pad the list with that many empty circuits.
   *
   * @since 2026.12
   */
  public static final int MAX_CIRCUIT_INDEX = 255;

  // endregion

  // region: Instance Fields

  /**
   * The list of {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @since 1.0
   */
  private final ArrayList<TrafficSignalControllerCircuit> circuits = new ArrayList<>();

  // endregion

  // region: Instance Methods

  /**
   * Gets a {@link TrafficSignalControllerCircuits} object containing the data for the list of
   * traffic signal controller circuits in NBT format.
   *
   * @param nbt The {@link NBTTagCompound} containing the data for the list of traffic signal
   *            controller circuits in NBT format.
   *
   * @return The {@link TrafficSignalControllerCircuits} object containing the data for the list of
   *     traffic signal controller circuits in NBT format.
   *
   * @throws IllegalArgumentException If the {@link NBTTagCompound} is null.
   * @since 1.0
   */
  public static TrafficSignalControllerCircuits fromNBT(NBTTagCompound nbt) {
    // Validate the NBT
    if (nbt == null) {
      throw new IllegalArgumentException("The NBT cannot be null.");
    }

    // Create the circuits object
    TrafficSignalControllerCircuits nbtCircuits = new TrafficSignalControllerCircuits();

    // Each circuit is stored under its index. Read the keys themselves rather than counting
    // them: a compound with a gap in its numbering (0 to 5, then 12 and 13) used to load as
    // circuits 0 to 7, the last two empty, and the circuits past the count were dropped without
    // a word, so whatever named circuit 12 drove nothing. Every circuit loads at its own index
    // and a gap is filled with empty circuits.
    java.util.TreeMap<Integer, NBTTagCompound> byIndex = new java.util.TreeMap<>();
    for (String key : nbt.getKeySet()) {
      int index;
      try {
        index = Integer.parseInt(key);
      } catch (NumberFormatException e) {
        index = -1;
      }
      if (index < 0 || !String.valueOf(index).equals(key)) {
        LOGGER.warn("Traffic signal controller circuits: ignoring key \"" + key
            + "\", which is not a circuit index (a whole number from 0).");
        continue;
      }
      if (index > MAX_CIRCUIT_INDEX) {
        LOGGER.warn("Traffic signal controller circuits: ignoring circuit " + key
            + ", past the highest index loaded (" + MAX_CIRCUIT_INDEX + ").");
        continue;
      }
      byIndex.put(index, nbt.getCompoundTag(key));
    }
    int count = byIndex.isEmpty() ? 0 : byIndex.lastKey() + 1;
    for (int i = 0; i < count; i++) {
      NBTTagCompound circuitNBT = byIndex.get(i);
      nbtCircuits.addCircuit(circuitNBT == null ? new TrafficSignalControllerCircuit()
          : TrafficSignalControllerCircuit.fromNBT(circuitNBT));
    }

    // Return the circuits object
    return nbtCircuits;
  }

  /**
   * Adds the specified {@link TrafficSignalControllerCircuit} to the list of
   * {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @param circuit The {@link TrafficSignalControllerCircuit} to add to the list of
   *                {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @since 1.0
   */
  public boolean addCircuit(TrafficSignalControllerCircuit circuit) {
    return circuits.add(circuit);
  }

  /**
   * Gets the list of {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @return The list of {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @since 1.0
   */
  public ArrayList<TrafficSignalControllerCircuit> getCircuits() {
    return circuits;
  }

  /**
   * Gets the number of {@link TrafficSignalControllerCircuit}s configured for the traffic signal
   * controller.
   *
   * @return The number of {@link TrafficSignalControllerCircuit}s configured for the traffic signal
   *     controller.
   *
   * @since 1.0
   */
  public int getCircuitCount() {
    return circuits.size();
  }

  /**
   * Gets the {@link TrafficSignalControllerCircuit} at the specified index. An index out of
   * bounds gives an empty circuit that is not part of the list: reading never changes the
   * controller's configuration. To make a circuit, use {@link #getOrAddCircuit(int)}.
   *
   * @param index The index of the {@link TrafficSignalControllerCircuit} to get.
   *
   * @return The {@link TrafficSignalControllerCircuit} at the specified index, or an empty one
   *     that belongs to nothing if the index is out of bounds.
   *
   * @since 1.0
   */
  public TrafficSignalControllerCircuit getCircuit(int index) {
    return index < 0 || index >= circuits.size() ? new TrafficSignalControllerCircuit()
        : circuits.get(index);
  }

  /**
   * Gets the {@link TrafficSignalControllerCircuit} at the specified index, or adds one empty
   * circuit to the end of the list and gives that. Circuits are added one at a time, so asking
   * for an index further past the end still gives the next one; {@link #resolveCircuitNumber(int)}
   * says which circuit it will be.
   *
   * @param index The index of the {@link TrafficSignalControllerCircuit} to get.
   *
   * @return The circuit, which is in the list.
   *
   * @since 2026.12
   */
  public TrafficSignalControllerCircuit getOrAddCircuit(int index) {
    if (index < 0 || index >= circuits.size()) {
      TrafficSignalControllerCircuit added = new TrafficSignalControllerCircuit();
      circuits.add(added);
      return added;
    }
    return circuits.get(index);
  }

  /**
   * The number (from 1) of the circuit a device linked to circuit {@code requested} really goes
   * to: the circuit itself if there is one, else the next new one.
   *
   * @param requested the circuit number asked for
   *
   * @return the circuit number
   *
   * @since 2026.12
   */
  public int resolveCircuitNumber(int requested) {
    return requested >= 1 && requested <= circuits.size() ? requested : circuits.size() + 1;
  }

  /**
   * Unlinks the device at the specified {@link BlockPos} from the applicable
   * {@link TrafficSignalControllerCircuit}, if present.
   *
   * @param pos The {@link BlockPos} of the device to unlink.
   *
   * @return True if the device was unlinked, false otherwise.
   *
   * @since 1.0
   */
  public boolean unlinkDevice(BlockPos pos) {
    for (TrafficSignalControllerCircuit circuit : circuits) {
      if (circuit.unlinkDevice(pos)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Removes the specified {@link TrafficSignalControllerCircuit} from the list of
   * {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @param circuit The {@link TrafficSignalControllerCircuit} to remove from the list of
   *                {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @since 1.0
   */
  public boolean removeCircuit(TrafficSignalControllerCircuit circuit) {
    return circuits.remove(circuit);
  }

  /**
   * Executes the specified {@link java.util.function.Consumer} for each signal device linked to any
   * (all) of the {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @param action The {@link java.util.function.Consumer} to execute for each signal device linked
   *               to any (all) of the {@link TrafficSignalControllerCircuit}s for the traffic
   *               signal controller.
   *
   * @since 1.0
   */
  public void forAllSignals(java.util.function.Consumer<? super BlockPos> action) {
    for (TrafficSignalControllerCircuit circuit : circuits) {
      circuit.forAllSignals(action);
    }
  }

  /**
   * Powers off each signal device linked to any (all) of the
   * {@link TrafficSignalControllerCircuit}s for the traffic signal controller.
   *
   * @param world The {@link World} in which the signal devices are located.
   */
  public void powerOffAllSignals(World world) {
    for (TrafficSignalControllerCircuit circuit : circuits) {
      circuit.powerOffAllSignals(world);
    }
  }

  // endregion

  // region: Serialization Methods

  /**
   * Gets a boolean indicating whether the specified device {@link BlockPos} is linked to any of the
   * {@link TrafficSignalControllerCircuit}s configured for the traffic signal controller.
   *
   * @param devicePos The {@link BlockPos} of the device to check.
   *
   * @return True if the specified device {@link BlockPos} is linked to any of the
   *     {@link TrafficSignalControllerCircuit}s, false otherwise.
   *
   * @since 1.0
   */
  public boolean isDeviceLinked(BlockPos devicePos) {
    // Check if the device is linked to any of the circuits, if so return true
    for (TrafficSignalControllerCircuit circuit : circuits) {
      if (circuit.isDeviceLinked(devicePos)) {
        return true;
      }
    }

    // The device is not linked to any of the circuits, false
    return false;
  }

  /**
   * Gets an {@link NBTTagCompound} containing the data for the list of traffic signal controller
   * circuits in NBT format.
   *
   * @return The {@link NBTTagCompound} containing the data for the list of traffic signal
   *     controller circuits in NBT format.
   *     <p>
   *     The returned {@link NBTTagCompound} can be used to reconstruct the
   *     {@link TrafficSignalControllerCircuits} object.
   *     </p>
   *
   * @since 1.0
   */
  public NBTTagCompound toNBT() {
    // Create the compound
    NBTTagCompound compound = new NBTTagCompound();

    // Add the list of circuits
    for (int i = 0; i < circuits.size(); i++) {
      // Get the circuit
      TrafficSignalControllerCircuit circuit = circuits.get(i);

      // Add the circuit to the compound
      compound.setTag(String.valueOf(i), circuit.toNBT());
    }

    // Return the compound
    return compound;
  }

  /**
   * Gets the hash code for this {@link TrafficSignalControllerCircuits} object.
   *
   * @return The hash code for this {@link TrafficSignalControllerCircuits} object.
   *
   * @since 1.0
   */
  @Override
  public int hashCode() {
    return Objects.hash(circuits);
  }

  /**
   * Checks if the given {@link Object} is equal to this {@link TrafficSignalControllerCircuits}
   * object.
   *
   * @param o The {@link Object} to check.
   *
   * @return {@code true} if the given {@link Object} is equal to this
   *     {@link TrafficSignalControllerCircuits} object, {@code false} otherwise.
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
    TrafficSignalControllerCircuits that = (TrafficSignalControllerCircuits) o;
    return Objects.equals(circuits, that.circuits);
  }

  // endregion
}
