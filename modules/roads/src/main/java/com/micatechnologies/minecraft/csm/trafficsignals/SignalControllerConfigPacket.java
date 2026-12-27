package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet sent from client to server when a player clicks a property button in the
 * signal controller configuration GUI.
 */
public class SignalControllerConfigPacket extends CsmBlockActionPacket {

  public SignalControllerConfigPacket() {
  }

  public SignalControllerConfigPacket(BlockPos pos, int actionOrdinal) {
    super(pos, actionOrdinal);
  }
}
