package com.micatechnologies.minecraft.csm.technology.radio;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client, as a public-safety radio's talk key goes down: whether anything in range (a
 * repeater, or another radio on the channel) will carry it. Only the server knows the repeaters.
 *
 * @since 2026.12
 */
public class RadioPermitPacket implements IMessage {

  private boolean granted;

  public RadioPermitPacket() {
    // Required by Forge
  }

  public RadioPermitPacket(boolean granted) {
    this.granted = granted;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    granted = buf.readBoolean();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeBoolean(granted);
  }

  /** Client side: the chirp, or the out of range tone. */
  public static class Handler implements IMessageHandler<RadioPermitPacket, IMessage> {

    @Override
    public IMessage onMessage(RadioPermitPacket message, MessageContext ctx) {
      receive(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(RadioPermitPacket message) {
      Minecraft.getMinecraft().addScheduledTask(() -> RadioClient.onPermit(message.granted));
    }
  }
}
