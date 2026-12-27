package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityOverheadSpeedLimit;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityVariableSpeedLimit;
import net.minecraft.entity.player.EntityPlayerMP;

public class TileEntityVariableSpeedLimitUpdateHandler
    extends CsmBlockPacketHandler<TileEntityVariableSpeedLimitUpdatePacket,
    TileEntityVariableSpeedLimit> {

  public TileEntityVariableSpeedLimitUpdateHandler() {
    super(TileEntityVariableSpeedLimit.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityVariableSpeedLimit sign,
      TileEntityVariableSpeedLimitUpdatePacket packet) {
    if (sign instanceof TileEntityOverheadSpeedLimit) {
      ((TileEntityOverheadSpeedLimit) sign).setFullScreen(packet.isFullScreen());
    }
    sign.setData(packet.getSpeedValue(), packet.getFlasherMode(), packet.getTrailerColor(),
        packet.getSignAngle(), packet.getHousingColor());
  }
}
