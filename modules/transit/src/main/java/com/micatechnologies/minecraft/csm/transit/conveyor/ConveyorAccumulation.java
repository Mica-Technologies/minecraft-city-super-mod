package com.micatechnologies.minecraft.csm.transit.conveyor;

/**
 * Zero-pressure accumulation: a zone (one {@link ConveyorType#ACCUMULATION} cell) carries its
 * item to its end and holds it there while the cell ahead is occupied
 * ({@link ConveyorSensors}), so a queue of zones keeps one item a zone with a gap between, and
 * nothing is pushed into the item ahead. When the zone ahead clears, the held item moves on, and
 * the queue behind it follows a zone at a time.
 *
 * <p>Each zone's own redstone (not its line's) controls it, by its mode: {@code STOP} powered
 * holds the zone whatever is ahead (hold all, wired to every zone); {@code ENABLE} powered lets
 * it go whatever is ahead (release all); {@code REVERSE} has no meaning for a zone and is
 * ignored.</p>
 *
 * @since 2026.12
 */
public final class ConveyorAccumulation {

  private ConveyorAccumulation() {
  }

  /** Whether the zone holds its item at its end. */
  public static boolean holds(boolean aheadOccupied, ConveyorRedstoneMode mode, boolean powered) {
    if (powered && mode == ConveyorRedstoneMode.STOP) {
      return true;
    }
    if (powered && mode == ConveyorRedstoneMode.ENABLE) {
      return false;
    }
    return aheadOccupied;
  }
}
