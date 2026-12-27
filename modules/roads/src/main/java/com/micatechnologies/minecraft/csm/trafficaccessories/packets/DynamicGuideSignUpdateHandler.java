package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicGuideSign;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import java.nio.charset.StandardCharsets;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class DynamicGuideSignUpdateHandler implements
    IMessageHandler<DynamicGuideSignUpdatePacket, IMessage> {

  @Override
  public IMessage onMessage(DynamicGuideSignUpdatePacket message, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> {
      if (!CsmPacketUtils.mayEdit(player, message.getPos())) {
        return;
      }
      World serverWorld = player.world;
      TileEntity tileEntity = serverWorld.getTileEntity(message.getPos());
      if (tileEntity instanceof TileEntityDynamicGuideSign) {
        // Stored as this server reads it, never as the client wrote it: a crafted document would
        // be saved and sent to every client that sees the sign.
        GuideSignData data = GuideSignData.fromJson(message.getSignDataJson());
        if (fitsStorage(data)) {
          ((TileEntityDynamicGuideSign) tileEntity).setSignData(data);
        }
      }
    });
    return null;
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
