package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicGuideSign;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import java.nio.charset.StandardCharsets;
import net.minecraft.entity.player.EntityPlayerMP;

public class DynamicGuideSignUpdateHandler
    extends CsmBlockPacketHandler<DynamicGuideSignUpdatePacket, TileEntityDynamicGuideSign> {

  public DynamicGuideSignUpdateHandler() {
    super(TileEntityDynamicGuideSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityDynamicGuideSign sign,
      DynamicGuideSignUpdatePacket packet) {
    // Stored as this server reads it, never as the client wrote it: a crafted document would
    // be saved and sent to every client that sees the sign.
    GuideSignData data = GuideSignData.fromJson(packet.getSignDataJson());
    if (fitsStorage(data)) {
      sign.setSignData(data);
    }
  }

  /**
   * Whether a sign is small enough to save. Writing the document back out can make it several
   * times longer than what arrived, and saved text over 64 KB breaks the chunk it is in. The
   * editor never sends a sign over this size.
   */
  static boolean fitsStorage(GuideSignData data) {
    return data.toJson().getBytes(StandardCharsets.UTF_8).length
        <= DynamicGuideSignUpdatePacket.MAX_JSON_BYTES;
  }
}
