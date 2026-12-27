package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicGuideSign;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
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
        // be saved and sent to every client that sees the sign. The packet bounds its size.
        ((TileEntityDynamicGuideSign) tileEntity)
            .setSignData(GuideSignData.fromJson(message.getSignDataJson()));
      }
    });
    return null;
  }
}
