package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicStreetSign;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignData;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a street blade edit server-side, after checking the sender can actually reach the
 * block and that the document is within a sane size.
 */
public class DynamicStreetSignUpdateHandler
    extends CsmBlockPacketHandler<DynamicStreetSignUpdatePacket, TileEntityDynamicStreetSign> {

  // The blade's document is flat and short -- a few hundred bytes in practice. The cap is
  // generous against that but still bounds the NBT payload against an abusive client.
  private static final int MAX_JSON_LENGTH = 4096;

  public DynamicStreetSignUpdateHandler() {
    super(TileEntityDynamicStreetSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityDynamicStreetSign sign,
      DynamicStreetSignUpdatePacket packet) {
    String json = packet.getSignDataJson();
    if (json != null && json.length() > MAX_JSON_LENGTH) {
      return;
    }
    // Stored as this server reads it, never as the client wrote it.
    sign.setSignData(StreetSignData.fromJson(json));
  }
}
