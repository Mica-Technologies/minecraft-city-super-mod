package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.util.EnumFacing;

/**
 * Utility class for providing a summary of sensor information for a
 * {@link TrafficSignalControllerCircuit}, including the cumulative count of waiting entities at all
 * sensors and each individual facing direction, east, west, north, south, up, and down.
 *
 * @author Mica Technologies
 * @version 1.0
 * @see TrafficSignalControllerCircuit
 * @since 2023.2.0
 */
public class TrafficSignalSensorSummary {
  // region: Fields

  /**
   * The total count of waiting entities at all standard sensors.
   *
   * @since 1.0
   */
  private final int standardTotal;

  /**
   * The count of waiting entities at standard east sensors.
   *
   * @since 1.0
   */
  private final int standardEast;

  /**
   * The count of waiting entities at standard west sensors.
   *
   * @since 1.0
   */
  private final int standardWest;

  /**
   * The count of waiting entities at standard north sensors.
   *
   * @since 1.0
   */
  private final int standardNorth;

  /**
   * The count of waiting entities at standard south sensors.
   *
   * @since 1.0
   */
  private final int standardSouth;

  /**
   * The total count of waiting entities at all left sensors.
   *
   * @since 1.0
   */
  private final int leftTotal;

  /**
   * The count of waiting entities at left east sensors.
   *
   * @since 1.0
   */
  private final int leftEast;

  /**
   * The count of waiting entities at left west sensors.
   *
   * @since 1.0
   */
  private final int leftWest;

  /**
   * The count of waiting entities at left north sensors.
   *
   * @since 1.0
   */
  private final int leftNorth;

  /**
   * The count of waiting entities at left south sensors.
   *
   * @since 1.0
   */
  private final int leftSouth;

  /**
   * The total count of waiting entities at all protected sensors.
   *
   * @since 1.0
   */
  private final int protectedTotal;

  /**
   * The count of waiting entities at protected east sensors.
   *
   * @since 1.0
   */
  private final int protectedEast;

  /**
   * The count of waiting entities at protected west sensors.
   *
   * @since 1.0
   */
  private final int protectedWest;

  /**
   * The count of waiting entities at protected north sensors.
   *
   * @since 1.0
   */
  private final int protectedNorth;

  /**
   * The count of waiting entities at protected south sensors.
   *
   * @since 1.0
   */
  private final int protectedSouth;

  /**
   * The total count of waiting entities at all right turn sensors.
   *
   * @since 1.0
   */
  private final int rightTotal;

  /**
   * The count of waiting entities at right turn east sensors.
   *
   * @since 1.0
   */
  private final int rightEast;

  /**
   * The count of waiting entities at right turn west sensors.
   *
   * @since 1.0
   */
  private final int rightWest;

  /**
   * The count of waiting entities at right turn north sensors.
   *
   * @since 1.0
   */
  private final int rightNorth;

  /**
   * The count of waiting entities at right turn south sensors.
   *
   * @since 1.0
   */
  private final int rightSouth;

  /**
   * The total count of waiting entities at all sensors.
   *
   * @since 1.0
   */
  private final int totalAll;

  /**
   * The total count of waiting entities at all east sensors.
   *
   * @since 1.0
   */
  private final int totalEast;

  /**
   * The total count of waiting entities at all west sensors.
   *
   * @since 1.0
   */
  private final int totalWest;

  /**
   * The total count of waiting entities at all north sensors.
   *
   * @since 1.0
   */
  private final int totalNorth;

  /**
   * The total count of waiting entities at all south sensors.
   *
   * @since 1.0
   */
  private final int totalSouth;

  /**
   * The total count of waiting entities at all (except protected) sensors.
   *
   * @since 1.0
   */
  private final int nonProtectedTotalAll;

  /**
   * The total count of waiting entities at all (except protected) east sensors.
   *
   * @since 1.0
   */
  private final int nonProtectedTotalEast;

  /**
   * The total count of waiting entities at all (except protected) west sensors.
   *
   * @since 1.0
   */
  private final int nonProtectedTotalWest;

  /**
   * The total count of waiting entities at all (except protected) north sensors.
   *
   * @since 1.0
   */
  private final int nonProtectedTotalNorth;

  /**
   * The total count of waiting entities at all (except protected) south sensors.
   *
   * @since 1.0
   */
  private final int nonProtectedTotalSouth;

  /**
   * How many of the circuit's preempt detectors have a call ({@link
   * com.micatechnologies.minecraft.csm.trafficsignals.TileEntityPreemptDetector}). Not a vehicle
   * count: detectors call preempts only, never a phase.
   *
   * @since 2026.10
   */
  private int preemptDetectorCalls = 0;

  /**
   * How many of the circuit's preempt detectors see a transit emitter. Calls transit signal
   * priority only, never a preempt or a phase.
   *
   * @since 2026.10
   */
  private int transitDetectorCalls = 0;

  // endregion

  // region: Constructors

  /**
   * Creates a new instance of the {@link TrafficSignalSensorSummary} class with the specified
   * cumulative count of waiting entities at all sensors and each individual facing direction, east,
   * west, north, and south.
   *
   * @param standardTotal  The total count of waiting entities at all standard sensors.
   * @param standardEast   The count of waiting entities at standard east sensors.
   * @param standardWest   The count of waiting entities at standard west sensors.
   * @param standardNorth  The count of waiting entities at standard north sensors.
   * @param standardSouth  The count of waiting entities at standard south sensors.
   * @param leftTotal      The total count of waiting entities at all left sensors.
   * @param leftEast       The count of waiting entities at left east sensors.
   * @param leftWest       The count of waiting entities at left west sensors.
   * @param leftNorth      The count of waiting entities at left north sensors.
   * @param leftSouth      The count of waiting entities at left south sensors.
   * @param protectedTotal The total count of waiting entities at all protected sensors.
   * @param protectedEast  The count of waiting entities at protected east sensors.
   * @param protectedWest  The count of waiting entities at protected west sensors.
   * @param protectedNorth The count of waiting entities at protected north sensors.
   * @param protectedSouth The count of waiting entities at protected south sensors.
   * @param rightTotal     The total count of waiting entities at all right turn sensors.
   * @param rightEast      The count of waiting entities at right turn east sensors.
   * @param rightWest      The count of waiting entities at right turn west sensors.
   * @param rightNorth     The count of waiting entities at right turn north sensors.
   * @param rightSouth     The count of waiting entities at right turn south sensors.
   *
   * @since 1.0
   */
  public TrafficSignalSensorSummary(int standardTotal,
      int standardEast,
      int standardWest,
      int standardNorth,
      int standardSouth,
      int leftTotal,
      int leftEast,
      int leftWest,
      int leftNorth,
      int leftSouth,
      int protectedTotal,
      int protectedEast,
      int protectedWest,
      int protectedNorth,
      int protectedSouth,
      int rightTotal,
      int rightEast,
      int rightWest,
      int rightNorth,
      int rightSouth) {
    this.standardTotal = standardTotal;
    this.standardEast = standardEast;
    this.standardWest = standardWest;
    this.standardNorth = standardNorth;
    this.standardSouth = standardSouth;
    this.leftTotal = leftTotal;
    this.leftEast = leftEast;
    this.leftWest = leftWest;
    this.leftNorth = leftNorth;
    this.leftSouth = leftSouth;
    this.protectedTotal = protectedTotal;
    this.protectedEast = protectedEast;
    this.protectedWest = protectedWest;
    this.protectedNorth = protectedNorth;
    this.protectedSouth = protectedSouth;
    this.rightTotal = rightTotal;
    this.rightEast = rightEast;
    this.rightWest = rightWest;
    this.rightNorth = rightNorth;
    this.rightSouth = rightSouth;
    this.totalAll = standardTotal + leftTotal + protectedTotal + rightTotal;
    this.totalEast = standardEast + leftEast + protectedEast + rightEast;
    this.totalWest = standardWest + leftWest + protectedWest + rightWest;
    this.totalNorth = standardNorth + leftNorth + protectedNorth + rightNorth;
    this.totalSouth = standardSouth + leftSouth + protectedSouth + rightSouth;
    this.nonProtectedTotalAll = standardTotal + leftTotal;
    this.nonProtectedTotalEast = standardEast + leftEast;
    this.nonProtectedTotalWest = standardWest + leftWest;
    this.nonProtectedTotalNorth = standardNorth + leftNorth;
    this.nonProtectedTotalSouth = standardSouth + leftSouth;
  }

  // endregion

  // region: Properties

  /**
   * Gets how many of the circuit's preempt detectors have a call.
   *
   * @return the number of called preempt detectors
   *
   * @since 2026.10
   */
  public int getPreemptDetectorCalls() {
    return preemptDetectorCalls;
  }

  /**
   * Sets how many of the circuit's preempt detectors have a call.
   *
   * @param calls the number of called preempt detectors
   *
   * @return this summary
   *
   * @since 2026.10
   */
  public TrafficSignalSensorSummary withPreemptDetectorCalls(int calls) {
    this.preemptDetectorCalls = calls;
    return this;
  }

  /**
   * Gets how many of the circuit's preempt detectors see a transit emitter.
   *
   * @return the number of detectors with a transit call
   *
   * @since 2026.10
   */
  public int getTransitDetectorCalls() {
    return transitDetectorCalls;
  }

  /**
   * Sets how many of the circuit's preempt detectors see a transit emitter.
   *
   * @param calls the number of detectors with a transit call
   *
   * @return this summary
   *
   * @since 2026.10
   */
  public TrafficSignalSensorSummary withTransitDetectorCalls(int calls) {
    this.transitDetectorCalls = calls;
    return this;
  }

  /**
   * Gets the total count of waiting entities at all standard sensors.
   *
   * @return The total count of waiting entities at all standard sensors.
   *
   * @since 1.0
   */
  public int getStandardTotal() {
    return standardTotal;
  }

  /**
   * Gets the count of waiting entities at standard east sensors.
   *
   * @return The count of waiting entities at standard east sensors.
   *
   * @since 1.0
   */
  public int getStandardEast() {
    return standardEast;
  }

  /**
   * Gets the count of waiting entities at standard west sensors.
   *
   * @return The count of waiting entities at standard west sensors.
   *
   * @since 1.0
   */
  public int getStandardWest() {
    return standardWest;
  }

  /**
   * Gets the count of waiting entities at standard north sensors.
   *
   * @return The count of waiting entities at standard north sensors.
   *
   * @since 1.0
   */
  public int getStandardNorth() {
    return standardNorth;
  }

  /**
   * Gets the count of waiting entities at standard south sensors.
   *
   * @return The count of waiting entities at standard south sensors.
   *
   * @since 1.0
   */
  public int getStandardSouth() {
    return standardSouth;
  }

  /**
   * Gets the total count of waiting entities at all left sensors.
   *
   * @return The total count of waiting entities at all left sensors.
   *
   * @since 1.0
   */
  public int getLeftTotal() {
    return leftTotal;
  }

  /**
   * Gets the count of waiting entities at left east sensors.
   *
   * @return The count of waiting entities at left east sensors.
   *
   * @since 1.0
   */
  public int getLeftEast() {
    return leftEast;
  }

  /**
   * Gets the count of waiting entities at left west sensors.
   *
   * @return The count of waiting entities at left west sensors.
   *
   * @since 1.0
   */
  public int getLeftWest() {
    return leftWest;
  }

  /**
   * Gets the count of waiting entities at left north sensors.
   *
   * @return The count of waiting entities at left north sensors.
   *
   * @since 1.0
   */
  public int getLeftNorth() {
    return leftNorth;
  }

  /**
   * Gets the count of waiting entities at left south sensors.
   *
   * @return The count of waiting entities at left south sensors.
   *
   * @since 1.0
   */
  public int getLeftSouth() {
    return leftSouth;
  }

  /**
   * Gets the total count of waiting entities at all protected sensors.
   *
   * @return The total count of waiting entities at all protected sensors.
   *
   * @since 1.0
   */
  public int getProtectedTotal() {
    return protectedTotal;
  }

  /**
   * Gets the count of waiting entities at protected east sensors.
   *
   * @return The count of waiting entities at protected east sensors.
   *
   * @since 1.0
   */
  public int getProtectedEast() {
    return protectedEast;
  }

  /**
   * Gets the count of waiting entities at protected west sensors.
   *
   * @return The count of waiting entities at protected west sensors.
   *
   * @since 1.0
   */
  public int getProtectedWest() {
    return protectedWest;
  }

  /**
   * Gets the count of waiting entities at protected north sensors.
   *
   * @return The count of waiting entities at protected north sensors.
   *
   * @since 1.0
   */
  public int getProtectedNorth() {
    return protectedNorth;
  }

  /**
   * Gets the count of waiting entities at protected south sensors.
   *
   * @return The count of waiting entities at protected south sensors.
   *
   * @since 1.0
   */
  public int getProtectedSouth() {
    return protectedSouth;
  }

  /**
   * Gets the total count of waiting entities at all right turn sensors.
   *
   * @return The total count of waiting entities at all right turn sensors.
   *
   * @since 1.0
   */
  public int getRightTotal() {
    return rightTotal;
  }

  /**
   * Gets the count of waiting entities at right turn east sensors.
   *
   * @return The count of waiting entities at right turn east sensors.
   *
   * @since 1.0
   */
  public int getRightEast() {
    return rightEast;
  }

  /**
   * Gets the count of waiting entities at right turn west sensors.
   *
   * @return The count of waiting entities at right turn west sensors.
   *
   * @since 1.0
   */
  public int getRightWest() {
    return rightWest;
  }

  /**
   * Gets the count of waiting entities at right turn north sensors.
   *
   * @return The count of waiting entities at right turn north sensors.
   *
   * @since 1.0
   */
  public int getRightNorth() {
    return rightNorth;
  }

  /**
   * Gets the count of waiting entities at right turn south sensors.
   *
   * @return The count of waiting entities at right turn south sensors.
   *
   * @since 1.0
   */
  public int getRightSouth() {
    return rightSouth;
  }

  /**
   * Gets the total count of waiting entities at all sensors.
   *
   * @return The total count of waiting entities at all sensors.
   *
   * @since 1.0
   */
  public int getTotalAll() {
    return totalAll;
  }

  /**
   * Gets the total count of waiting entities at all east sensors.
   *
   * @return The total count of waiting entities at all east sensors.
   *
   * @since 1.0
   */
  public int getTotalEast() {
    return totalEast;
  }

  /**
   * Gets the total count of waiting entities at all west sensors.
   *
   * @return The total count of waiting entities at all west sensors.
   *
   * @since 1.0
   */
  public int getTotalWest() {
    return totalWest;
  }

  /**
   * Gets the total count of waiting entities at all north sensors.
   *
   * @return The total count of waiting entities at all north sensors.
   *
   * @since 1.0
   */
  public int getTotalNorth() {
    return totalNorth;
  }

  /**
   * Gets the total count of waiting entities at all south sensors.
   *
   * @return The total count of waiting entities at all south sensors.
   *
   * @since 1.0
   */
  public int getTotalSouth() {
    return totalSouth;
  }

  /**
   * Gets the total count of waiting entities at all (except protected) sensors.
   *
   * @return The total count of waiting entities at all (except protected) sensors.
   *
   * @since 1.0
   */
  public int getNonProtectedTotalAll() {
    return nonProtectedTotalAll;
  }

  /**
   * Gets the total count of waiting entities at all (except protected) east sensors.
   *
   * @return The total count of waiting entities at all (except protected) east sensors.
   *
   * @since 1.0
   */
  public int getNonProtectedTotalEast() {
    return nonProtectedTotalEast;
  }

  /**
   * Gets the total count of waiting entities at all (except protected) west sensors.
   *
   * @return The total count of waiting entities at all (except protected) west sensors.
   *
   * @since 1.0
   */
  public int getNonProtectedTotalWest() {
    return nonProtectedTotalWest;
  }

  /**
   * Gets the total count of waiting entities at all (except protected) north sensors.
   *
   * @return The total count of waiting entities at all (except protected) north sensors.
   *
   * @since 1.0
   */
  public int getNonProtectedTotalNorth() {
    return nonProtectedTotalNorth;
  }

  /**
   * Gets the total count of waiting entities at all (except protected) south sensors.
   *
   * @return The total count of waiting entities at all (except protected) south sensors.
   *
   * @since 1.0
   */
  public int getNonProtectedTotalSouth() {
    return nonProtectedTotalSouth;
  }

  /** The vehicles waiting in the main zones of the sensors facing {@code direction}. */
  int getStandard(EnumFacing direction) {
    return byFacing(direction, standardEast, standardWest, standardNorth, standardSouth);
  }

  /** The vehicles waiting in the left turn zones of the sensors facing {@code direction}. */
  int getLeft(EnumFacing direction) {
    return byFacing(direction, leftEast, leftWest, leftNorth, leftSouth);
  }

  /** The vehicles waiting in the protected zones of the sensors facing {@code direction}. */
  int getProtected(EnumFacing direction) {
    return byFacing(direction, protectedEast, protectedWest, protectedNorth, protectedSouth);
  }

  /** The vehicles waiting in the right turn zones of the sensors facing {@code direction}. */
  int getRight(EnumFacing direction) {
    return byFacing(direction, rightEast, rightWest, rightNorth, rightSouth);
  }

  private static int byFacing(EnumFacing direction, int east, int west, int north, int south) {
    switch (direction) {
      case EAST:
        return east;
      case WEST:
        return west;
      case NORTH:
        return north;
      case SOUTH:
        return south;
      default:
        return 0;
    }
  }

  // endregion
}
