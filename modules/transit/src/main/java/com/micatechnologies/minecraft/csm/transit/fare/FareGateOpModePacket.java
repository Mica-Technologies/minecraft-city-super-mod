package com.micatechnologies.minecraft.csm.transit.fare;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Client → server packet that sets the operator override mode on a fare gate.
 *
 * @author Mica Technologies
 * @since 2026.5
 */
public class FareGateOpModePacket extends CsmBlockActionPacket {

  public FareGateOpModePacket() {
    // Required by Forge
  }

  public FareGateOpModePacket(BlockPos pos, FareGateOpMode mode) {
    super(pos, mode.ordinal());
  }
}
