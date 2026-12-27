package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkBulbType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkVisorType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link CrosswalkAppearancePacket}. Validates the tile entity and applies
 * the pasted appearance bundle via {@link TileEntityCrosswalkSignalNew#applyCopiedAppearance}.
 *
 * <p>Whether the target is a double (12-inch) signal is resolved from the block here rather than
 * trusted from the packet, so a client cannot force the fixed-symbol display format onto a single
 * (16-inch) signal.</p>
 */
public class CrosswalkAppearancePacketHandler
    extends CsmBlockPacketHandler<CrosswalkAppearancePacket, TileEntityCrosswalkSignalNew> {

  public CrosswalkAppearancePacketHandler() {
    super(TileEntityCrosswalkSignalNew.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityCrosswalkSignalNew signal,
      CrosswalkAppearancePacket packet) {
    boolean isDouble = player.world.getBlockState(packet.getPos()).getBlock()
        instanceof BlockControllableCrosswalkSignalDouble;

    signal.applyCopiedAppearance(
        TrafficSignalBodyColor.fromNBT(packet.getBodyColor()),
        TrafficSignalBodyColor.fromNBT(packet.getVisorColor()),
        CrosswalkVisorType.fromNBT(packet.getVisorType()),
        CrosswalkBulbType.fromNBT(packet.getBulbType()),
        isDouble);
  }
}
