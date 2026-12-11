package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPS;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPSEuro;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Applies a US push button's street name on the server, if the player can reach the button.
 * Reach is the only gate, as for the configuration tool's sign plate mode that opens the editor:
 * any player may change a button's plate.
 *
 * @since 2026.12
 */
public class PushButtonStreetNamePacketHandler
    implements IMessageHandler<PushButtonStreetNamePacket, IMessage> {

  @Override
  public IMessage onMessage(PushButtonStreetNamePacket message, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> {
      if (!CsmPacketUtils.canPlayerReach(player, message.getPos())) {
        return;
      }
      World world = player.world;
      Block block = world.getBlockState(message.getPos()).getBlock();
      if (!(block instanceof AbstractBlockTrafficSignalAPS)
          || block instanceof AbstractBlockTrafficSignalAPSEuro) {
        return;
      }
      TileEntity te = world.getTileEntity(message.getPos());
      if (te instanceof TileEntityTrafficSignalAPS) {
        ((TileEntityTrafficSignalAPS) te).setStreetName(message.getName());
      }
    });
    return null;
  }
}
