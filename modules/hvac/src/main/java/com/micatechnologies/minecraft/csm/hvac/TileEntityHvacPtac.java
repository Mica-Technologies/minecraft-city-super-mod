package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.CsmConfig;

/**
 * A PTAC ({@link BlockHvacPtac}): a hotel room's through-the-wall unit, a combination unit of
 * about a ton, a third of a cabinet unit. It sits in the room it serves, so it heats or cools
 * that room with no vents, standalone or linked to a thermostat, and may also feed a system's
 * vents like any unit.
 *
 * <p>It counts as plugged in: it runs with neither redstone nor Forge Energy, since a unit a few
 * pixels deep on a wall one block thick has nowhere to hide either (#466). The server's
 * {@code ptacNeedsPower} option makes it need them as every other unit does.</p>
 *
 * @author Mica Technologies
 * @since 2026.11
 */
public class TileEntityHvacPtac extends TileEntityHvacComboUnit {

  /** Heat moved per second at full output: about a ton against the cabinet unit's three. */
  public static final float PTAC_CAPACITY = 100.0f;

  @Override
  public float getHeatCapacity() {
    return PTAC_CAPACITY;
  }

  @Override
  public boolean hasPower() {
    return !CsmConfig.isHvacPtacNeedsPower() || super.hasPower();
  }

  /** A plugged-in unit leaves any energy it was given alone. */
  @Override
  void drawEnergy(int amount) {
    if (CsmConfig.isHvacPtacNeedsPower()) {
      super.drawEnergy(amount);
    }
  }
}
