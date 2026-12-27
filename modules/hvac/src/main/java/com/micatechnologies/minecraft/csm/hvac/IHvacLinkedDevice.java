package com.micatechnologies.minecraft.csm.hvac;

import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;

/**
 * A device a thermostat links: a unit, a vent, an exhaust fan or a zone thermostat. It remembers
 * the one thermostat it belongs to, which is what decides when two thermostats list it (see
 * {@link HvacLinks}).
 *
 * @since 2026.12
 */
interface IHvacLinkedDevice {

  /**
   * The thermostat this device belongs to, or null if it is not linked. A unit or fan linked
   * before it kept this has null too, until its system next runs.
   */
  @Nullable
  BlockPos getOwnerPos();

  /** Sets or, with null, clears the thermostat this device belongs to. */
  void setOwnerPos(@Nullable BlockPos owner);
}
