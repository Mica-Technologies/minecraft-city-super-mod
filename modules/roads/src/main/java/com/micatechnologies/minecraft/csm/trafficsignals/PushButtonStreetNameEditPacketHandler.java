package com.micatechnologies.minecraft.csm.trafficsignals;

import net.minecraft.client.Minecraft;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Opens the street name editor on the client when the server asks
 * ({@link PushButtonStreetNameEditPacket}), unless another screen is already open or the button
 * is not (or no longer) a US push button's tile entity in the client's world.
 *
 * @since 2026.12
 */
public class PushButtonStreetNameEditPacketHandler
    implements IMessageHandler<PushButtonStreetNameEditPacket, IMessage> {

  @Override
  public IMessage onMessage(PushButtonStreetNameEditPacket message, MessageContext ctx) {
    // A lambda, as in APSSoundPacketHandler: open() is client-only, and a lambda resolves it only
    // when it runs, which is only ever on the client.
    Minecraft.getMinecraft().addScheduledTask(() -> open(message));
    return null;
  }

  @SideOnly(Side.CLIENT)
  private static void open(PushButtonStreetNameEditPacket message) {
    Minecraft mc = Minecraft.getMinecraft();
    if (mc.world == null || mc.currentScreen != null || message.getPos() == null
        || !mc.world.isBlockLoaded(message.getPos())) {
      return;
    }
    TileEntity te = mc.world.getTileEntity(message.getPos());
    if (te instanceof TileEntityTrafficSignalAPS) {
      mc.displayGuiScreen(new PushButtonStreetNameGui((TileEntityTrafficSignalAPS) te));
    }
  }
}
