package com.micatechnologies.minecraft.csm.trafficaccessories.spanwire;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/** Client to server: cycle one setting on the wire mount at a position. */
public class SpanWireMountConfigPacket extends CsmBlockActionPacket {

  public SpanWireMountConfigPacket() {
  }

  public SpanWireMountConfigPacket(BlockPos pos, int actionOrdinal) {
    super(pos, actionOrdinal);
  }
}
