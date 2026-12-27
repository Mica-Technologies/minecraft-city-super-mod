package com.micatechnologies.minecraft.csm.hvac;

import net.minecraft.block.Block;

/**
 * A rooftop exhaust fan (#314): the lab exhaust fan's master, the upblast and the mushroom fan.
 *
 * <p>Powered as a heater is (redstone, or Forge Energy drawn while it runs) and linked to a
 * primary thermostat, it exhausts its capacity through the exhaust grilles of that system, which
 * {@link HvacSystemControl} hands out once a second. It is not an anchor of the simulation: it
 * needs no room of its own, so an unlinked fan, or one a world has thousands of, costs nothing.
 * It does not tick.</p>
 *
 * @author Mica Technologies
 * @since 2026.10
 */
public class TileEntityHvacExhaustFan extends AbstractTileEntityHvacPowered {

  /** Energy per game tick while running. */
  private static final int ENERGY_PER_TICK = 5;

  /** Air exhausted in the last step, cubic feet a minute; for {@code /csmhvac}. */
  transient float exhaustCfm;

  /** The fan's capacity, from its block. */
  public int getCapacityCfm() {
    Block b = getBlockType();
    return b instanceof BlockHvacExhaustFan ? ((BlockHvacExhaustFan) b).getCapacityCfm() : 0;
  }

  /** Takes this step's airflow, drawing the energy for it when not on redstone. */
  void applyExhaust(float cfm) {
    exhaustCfm = cfm;
    if (cfm > 0) {
      drawEnergy(ENERGY_PER_TICK * HvacThermalWorld.STEP_TICKS);
    }
  }
}
