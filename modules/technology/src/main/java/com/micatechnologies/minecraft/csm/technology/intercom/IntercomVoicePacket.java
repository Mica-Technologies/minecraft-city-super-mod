package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.technology.radio.RadioVoiceCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client: a tick of a voice page the client was told of ({@link IntercomPagePacket}).
 *
 * @since 2026.12
 */
public class IntercomVoicePacket implements IMessage {

  private int page;
  private byte[] data = new byte[0];

  public IntercomVoicePacket() {
    // Required by Forge
  }

  IntercomVoicePacket(int page, byte[] data) {
    this.page = page;
    this.data = data;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    page = buf.readInt();
    data = CsmPacketUtils.readBoundedBytes(buf, RadioVoiceCodec.MAX_PACKET_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeInt(page);
    buf.writeInt(data.length);
    buf.writeBytes(data);
  }

  /** Client side: into the speakers. */
  public static class Handler implements IMessageHandler<IntercomVoicePacket, IMessage> {

    @Override
    public IMessage onMessage(IntercomVoicePacket message, MessageContext ctx) {
      receive(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(IntercomVoicePacket message) {
      Minecraft.getMinecraft().addScheduledTask(
          () -> IntercomClient.onVoice(message.page, message.data));
    }
  }
}
