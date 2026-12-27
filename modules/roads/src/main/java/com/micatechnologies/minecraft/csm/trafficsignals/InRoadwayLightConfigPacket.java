package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Client-to-server packet for a click in the in-roadway warning light's configuration GUI.
 * Carries the fixture's position and which {@link InRoadwayLightConfigAction} to apply.
 */
public class InRoadwayLightConfigPacket extends CsmBlockActionPacket {

  /** For Forge. */
  public InRoadwayLightConfigPacket() {
  }

  public InRoadwayLightConfigPacket(BlockPos pos, int actionOrdinal) {
    super(pos, actionOrdinal);
  }
}
