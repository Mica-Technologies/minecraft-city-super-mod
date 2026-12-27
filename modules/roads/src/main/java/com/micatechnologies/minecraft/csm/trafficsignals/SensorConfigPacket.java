package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet sent from client to server when a player clicks a button in the sensor
 * configuration GUI ({@code SensorConfigGui}). Carries the sensor block position and the
 * {@link SensorConfigAction} ordinal to perform (clear a zone, or set the cosmetic aim angle).
 */
public class SensorConfigPacket extends CsmBlockActionPacket {

  /** For Forge. */
  public SensorConfigPacket() {
  }

  public SensorConfigPacket(BlockPos pos, int actionOrdinal) {
    super(pos, actionOrdinal);
  }
}
