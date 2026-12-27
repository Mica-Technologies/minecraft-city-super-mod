package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPS;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlockTrafficSignalAPSEuro;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a US push button's street name on the server, if the player can reach the button.
 * Reach is the only gate, as for the configuration tool's sign plate mode that opens the editor:
 * any player may change a button's plate.
 *
 * @since 2026.12
 */
public class PushButtonStreetNamePacketHandler
    extends CsmBlockPacketHandler<PushButtonStreetNamePacket, TileEntityTrafficSignalAPS> {

  public PushButtonStreetNamePacketHandler() {
    super(TileEntityTrafficSignalAPS.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalAPS button,
      PushButtonStreetNamePacket packet) {
    Block block = player.world.getBlockState(packet.getPos()).getBlock();
    if (!(block instanceof AbstractBlockTrafficSignalAPS)
        || block instanceof BlockTrafficSignalAPSEuro) {
      return;
    }
    button.setStreetName(packet.getName());
  }
}
