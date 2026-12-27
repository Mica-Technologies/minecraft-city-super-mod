package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.Locale;
import javax.annotation.Nonnull;
import net.minecraft.util.IStringSerializable;

/**
 * How a cell is moving, held in its block state (so the ride handler and the model need no tile
 * entity read): toward the run's second landing, toward its first, stopped, or never (a landing).
 *
 * @version 1.0
 * @since 2026.12
 */
public enum RunMotion implements IStringSerializable {
  /** Toward the second landing: up an escalator or ramp. */
  FORWARD,
  /** Toward the first landing: down. */
  BACKWARD,
  /** Stopped by redstone (the emergency stop). */
  STOPPED,
  /** A landing, which does not move. */
  STATIC;

  private static final RunMotion[] VALUES = values();

  @Override
  @Nonnull
  public String getName() {
    return name().toLowerCase(Locale.ROOT);
  }

  /** +1 toward the second landing, -1 toward the first, 0 not moving. */
  public int sign() {
    return this == FORWARD ? 1 : this == BACKWARD ? -1 : 0;
  }

  public static RunMotion byIndex(int i) {
    return VALUES[Math.floorMod(i, VALUES.length)];
  }

  /**
   * What a moving cell of a run with these options does: its set direction, or with redstone on
   * any of its cells either stopped or reversed.
   */
  public static RunMotion of(EscalatorOptions options, boolean powered) {
    RunMotion set = options.runsDown() ? BACKWARD : FORWARD;
    if (!powered) {
      return set;
    }
    if (!options.redstoneReverses()) {
      return STOPPED;
    }
    return set == FORWARD ? BACKWARD : FORWARD;
  }
}
