package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a meter's settings, if the sender is its owner or an operator and can reach it. Only
 * a pay station's number of spaces can be changed; a meter has as many as it has heads.
 *
 * @version 1.0
 */
public class ParkingMeterSettingsPacketHandler
    extends CsmBlockPacketHandler<ParkingMeterSettingsPacket, TileEntityParkingMeter> {

  public ParkingMeterSettingsPacketHandler() {
    super(TileEntityParkingMeter.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityParkingMeter meter,
      ParkingMeterSettingsPacket message) {
    Block block = player.world.getBlockState(message.getPos()).getBlock();
    if (!(block instanceof BlockParkingMeter) || !ParkingPayments.mayConfigure(player, meter)) {
      return;
    }
    boolean station = ((BlockParkingMeter) block).getKind() == BlockParkingMeter.Kind.STATION;
    meter.applySettings(message.getEmeraldsPerBlock(), message.getMinutesPerBlock(),
        message.getMaxMinutes(), message.getMoneyPerBlock(), message.isCollect(),
        station ? message.getSpaces() : meter.getSpaces());
    meter.markDirtySync(player.world, message.getPos(), true);
    BlockParkingMeter.refresh(player.world, message.getPos());
  }
}
