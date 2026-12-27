package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Client-to-server packet for a click in the RRFB configuration GUI. Carries the beacon's
 * position and which {@link RrfbConfigAction} to apply to it.
 */
public class RrfbConfigPacket extends CsmBlockActionPacket {

  /** For Forge. */
  public RrfbConfigPacket() {
  }

  public RrfbConfigPacket(BlockPos pos, int actionOrdinal) {
    super(pos, actionOrdinal);
  }
}
