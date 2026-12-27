package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet sent from client to server when a player clicks a property button in the
 * signal head configuration GUI. Carries the block position and the action to perform.
 */
public class SignalHeadConfigPacket extends CsmBlockActionPacket {

  /** For Forge. */
  public SignalHeadConfigPacket() {
  }

  public SignalHeadConfigPacket(BlockPos pos, int actionOrdinal) {
    super(pos, actionOrdinal);
  }
}
