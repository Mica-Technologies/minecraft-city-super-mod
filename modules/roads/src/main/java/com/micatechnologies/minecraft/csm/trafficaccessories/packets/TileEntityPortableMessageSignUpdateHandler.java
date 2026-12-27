package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityPortableMessageSign;
import net.minecraft.entity.player.EntityPlayerMP;

public class TileEntityPortableMessageSignUpdateHandler
    extends CsmBlockPacketHandler<TileEntityPortableMessageSignUpdatePacket,
    TileEntityPortableMessageSign> {

  public TileEntityPortableMessageSignUpdateHandler() {
    super(TileEntityPortableMessageSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityPortableMessageSign sign,
      TileEntityPortableMessageSignUpdatePacket packet) {
    sign.setData(packet.getPages(), packet.getFlasherMode(), packet.getCycleSpeed(),
        packet.getTrailerColor(), packet.getSignAngle(), packet.getHousingColor());
  }
}
