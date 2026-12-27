package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/** Carries a dynamic street sign's whole configuration from the editing GUI to the server. */
public class DynamicStreetSignUpdatePacket extends CsmBlockPacket {

  private String signDataJson;

  public DynamicStreetSignUpdatePacket() {
  }

  public DynamicStreetSignUpdatePacket(BlockPos pos, String signDataJson) {
    super(pos);
    this.signDataJson = signDataJson;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.signDataJson = ByteBufUtils.readUTF8String(buf);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    ByteBufUtils.writeUTF8String(buf, this.signDataJson);
  }

  public String getSignDataJson() {
    return signDataJson;
  }
}
