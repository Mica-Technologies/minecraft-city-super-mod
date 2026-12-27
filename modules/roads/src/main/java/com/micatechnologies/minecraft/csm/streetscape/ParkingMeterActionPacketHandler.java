package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Pays for time or collects takings on the server, for a player who can reach the meter.
 * Collecting is its owner's or an operator's alone ({@link ParkingPayments#collect} checks).
 *
 * @version 1.0
 */
public class ParkingMeterActionPacketHandler
    extends CsmBlockPacketHandler<ParkingMeterActionPacket, TileEntityParkingMeter> {

  /** A single payment buys at most this many blocks, whatever the packet says. */
  private static final int MAX_BLOCKS = 1440;

  public ParkingMeterActionPacketHandler() {
    super(TileEntityParkingMeter.class);
  }

  /** Anyone who can reach the meter may pay it. */
  @Override
  protected boolean mayApply(EntityPlayerMP player, ParkingMeterActionPacket message) {
    return CsmPacketUtils.canPlayerReach(player, message.getPos());
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityParkingMeter meter,
      ParkingMeterActionPacket message) {
    if (message.getAction() == ParkingMeterActionPacket.PAY) {
      int blocks = Math.max(1, Math.min(MAX_BLOCKS, message.getBlocks()));
      ParkingPayments.pay(player, player.world, message.getPos(), meter, message.getSpace(),
          blocks);
    } else if (message.getAction() == ParkingMeterActionPacket.COLLECT) {
      ParkingPayments.collect(player, player.world, message.getPos(), meter);
    }
  }
}
