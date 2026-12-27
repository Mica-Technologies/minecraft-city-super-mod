package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;

/**
 * Reads a circuit as controllers saved it before the present format, so that an old world's
 * controllers can be converted. Nothing writes this format any more.
 */
public class PreviousFormatTrafficSignalCircuit {

  /**
   * Character used to separate items in lists.
   */
  private static final String ITEM_SEPARATOR_CHAR = ";";

  /**
   * Character used to separate lists.
   */
  private static final String LIST_SEPARATOR_CHAR = "/";

  /**
   * Index of the hybrid left turn signals list
   */
  private static final int HYBRID_LEFT_LIST_INDEX = 0;

  /**
   * Index of the left turn signals list
   */
  private static final int LEFT_LIST_INDEX = 1;

  /**
   * Index of the ahead signals list
   */
  private static final int AHEAD_LIST_INDEX = 2;

  /**
   * Index of the right turn signals list
   */
  private static final int RIGHT_LIST_INDEX = 3;

  /**
   * Index of the pedestrian signals list
   */
  private static final int PEDESTRIAN_LIST_INDEX = 4;

  /**
   * Index of the protected signals list
   */
  private static final int PROTECTED_LIST_INDEX = 5;

  /**
   * Index of the sensors list
   */
  private static final int SENSORS_LIST_INDEX = 6;

  /**
   * Index of the last service time
   */
  private static final int LAST_SERVICE_TIME_INDEX = 7;

  /**
   * List of hybrid left turn signal block positions.
   */
  private final List<BlockPos> hybridLeftSignals = new ArrayList<>();

  /**
   * List of left turn signal block positions.
   */
  private final List<BlockPos> leftSignals = new ArrayList<>();

  /**
   * List of ahead signal block positions.
   */
  private final List<BlockPos> aheadSignals = new ArrayList<>();

  /**
   * List of right turn signal block positions.
   */
  private final List<BlockPos> rightSignals = new ArrayList<>();

  /**
   * List of pedestrian signal block positions.
   */
  private final List<BlockPos> pedestrianSignals = new ArrayList<>();

  /**
   * List of protected (bike, rail) signal block positions.
   */
  private final List<BlockPos> protectedSignals = new ArrayList<>();

  /**
   * List of sensor block positions.
   */
  private final List<BlockPos> sensors = new ArrayList<>();

  /**
   * Constructs a traffic signal circuit and populates its lists using the specified serialized
   * traffic signal circuit string.
   *
   * @param serialized serialized traffic signal circuit
   */
  public PreviousFormatTrafficSignalCircuit(String serialized) {
    // Split serialized string to lists
    String[] serializedLists = serialized.split(LIST_SEPARATOR_CHAR);

    // Process each serialized list
    for (int serializedListIndex = 0; serializedListIndex < serializedLists.length;
        serializedListIndex++) {
      if (serializedListIndex != LAST_SERVICE_TIME_INDEX) {
        // Split list into individual items
        String[] serializedListItems =
            serializedLists[serializedListIndex].split(ITEM_SEPARATOR_CHAR);

        // Handle each item in list
        for (String serializedListItem : serializedListItems) {
          if (serializedListItem.length() > 0) {
            // Get block position
            BlockPos listItemBlockPosition = BlockPos.fromLong(Long.parseLong(serializedListItem));

            // Add to proper list
            if (serializedListIndex == HYBRID_LEFT_LIST_INDEX) {
              hybridLeftSignals.add(listItemBlockPosition);
            } else if (serializedListIndex == LEFT_LIST_INDEX) {
              leftSignals.add(listItemBlockPosition);
            } else if (serializedListIndex == AHEAD_LIST_INDEX) {
              aheadSignals.add(listItemBlockPosition);
            } else if (serializedListIndex == RIGHT_LIST_INDEX) {
              rightSignals.add(listItemBlockPosition);
            } else if (serializedListIndex == PEDESTRIAN_LIST_INDEX) {
              pedestrianSignals.add(listItemBlockPosition);
            } else if (serializedListIndex == PROTECTED_LIST_INDEX) {
              protectedSignals.add(listItemBlockPosition);
            } else if (serializedListIndex == SENSORS_LIST_INDEX) {
              sensors.add(listItemBlockPosition);
            }
          }
        }

      } else {
        // Not kept, but a circuit without a number here is damaged and must not be read
        Long.parseLong(serializedLists[serializedListIndex]);
      }
    }
  }

  /**
   * Returns the list of hybrid left turn signals in the circuit
   *
   * @return hybrid left turn signal list
   */
  public List<BlockPos> getHybridLeftSignals() {
    return hybridLeftSignals;
  }

  /**
   * Returns the list of left turn signals in the circuit
   *
   * @return left turn signal list
   */
  public List<BlockPos> getLeftSignals() {
    return leftSignals;
  }

  /**
   * Returns the list of ahead signals in the circuit
   *
   * @return ahead signal list
   */
  public List<BlockPos> getAheadSignals() {
    return aheadSignals;
  }

  /**
   * Returns the list of right turn signals in the circuit
   *
   * @return right turn signal list
   */
  public List<BlockPos> getRightSignals() {
    return rightSignals;
  }

  /**
   * Returns the list of pedestrian signals in the circuit
   *
   * @return pedestrian signal list
   */
  public List<BlockPos> getPedestrianSignals() {
    return pedestrianSignals;
  }

  /**
   * Returns the list of protected ahead signals in the circuit
   *
   * @return protected ahead signal list
   */
  public List<BlockPos> getProtectedSignals() {
    return protectedSignals;
  }

  /**
   * Returns the list of sensors in the circuit
   *
   * @return sensors list
   */
  public List<BlockPos> getSensors() {
    return sensors;
  }

}
