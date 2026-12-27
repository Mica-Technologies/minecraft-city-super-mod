package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for HVAC thermostat configuration packets. Applies the requested target
 * temperature range, clamped, to a primary or a zone thermostat.
 */
public class HvacThermostatConfigPacketHandler extends
    CsmBlockPacketHandler<HvacThermostatConfigPacket, TileEntityHvacThermostatBase> {

  public HvacThermostatConfigPacketHandler() {
    super(TileEntityHvacThermostatBase.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityHvacThermostatBase thermostat,
      HvacThermostatConfigPacket message) {
    int low = Math.max(0, Math.min(115, message.getTargetTempLow()));
    int high = Math.max(low + 5, Math.min(120, message.getTargetTempHigh()));
    thermostat.setConfig(low, high, message.getSwitchMode());
  }
}
