package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

public class DynamicGuideSignUpdatePacket extends CsmBlockPacket {

  /**
   * The largest sign document the packet carries, in UTF-8 bytes. A client may send 32,767 bytes in
   * one packet; the largest sign the editor builds in plain letters is about 27,000.
   */
  public static final int MAX_JSON_BYTES = 32000;

  private String signDataJson;

  public DynamicGuideSignUpdatePacket() {
  }

  public DynamicGuideSignUpdatePacket(BlockPos pos, String signDataJson) {
    super(pos);
    this.signDataJson = signDataJson;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.signDataJson = CsmPacketUtils.readBoundedString(buf, MAX_JSON_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    CsmPacketUtils.writeBoundedString(buf, this.signDataJson, MAX_JSON_BYTES);
  }

  public String getSignDataJson() {
    return signDataJson;
  }
}
