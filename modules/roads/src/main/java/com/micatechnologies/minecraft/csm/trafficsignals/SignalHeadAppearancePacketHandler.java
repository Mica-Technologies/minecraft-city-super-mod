package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyStyle;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbStyle;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalVisorType;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link SignalHeadAppearancePacket}. Validates the tile entity and applies
 * the pasted appearance bundle via {@link TileEntityTrafficSignalHead#applyCopiedAppearance}.
 */
public class SignalHeadAppearancePacketHandler
    extends CsmBlockPacketHandler<SignalHeadAppearancePacket, TileEntityTrafficSignalHead> {

  public SignalHeadAppearancePacketHandler() {
    super(TileEntityTrafficSignalHead.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalHead signalHead,
      SignalHeadAppearancePacket packet) {
    signalHead.applyCopiedAppearance(
        TrafficSignalBodyColor.fromNBT(packet.getBodyColor()),
        TrafficSignalBodyColor.fromNBT(packet.getDoorColor()),
        TrafficSignalBodyColor.fromNBT(packet.getVisorColor()),
        TrafficSignalVisorType.fromNBT(packet.getVisorType()),
        TrafficSignalBodyStyle.fromNBT(packet.getBodyStyle()),
        TrafficSignalBulbStyle.fromNBT(packet.getBulbStyle()),
        packet.isAgingEnabled(),
        TrafficSignalBodyColor.fromNBT(packet.getMountColor()),
        packet.isHorizontalFlip(),
        packet.isVisorsLevel());
  }
}
