package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: a tick's worth of a player's transmission, mu-law at 8 kHz
 * ({@link RadioVoiceCodec}), from their microphone or their Morse key; or, with {@code end}, the
 * key let go. The server decides which radio is talking and who hears it ({@link RadioServer}).
 *
 * @since 2026.12
 */
public class RadioVoiceUpPacket implements IMessage {

  private boolean end;
  private byte[] data = new byte[0];

  public RadioVoiceUpPacket() {
    // Required by Forge
  }

  public RadioVoiceUpPacket(boolean end, byte[] data) {
    this.end = end;
    this.data = data == null ? new byte[0] : data;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    end = buf.readBoolean();
    data = CsmPacketUtils.readBoundedBytes(buf, RadioVoiceCodec.MAX_PACKET_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeBoolean(end);
    int length = Math.min(data.length, RadioVoiceCodec.MAX_PACKET_BYTES);
    buf.writeInt(length);
    buf.writeBytes(data, 0, length);
  }

  public boolean isEnd() {
    return end;
  }

  public byte[] getData() {
    return data;
  }

  /** Server side: hands the frame to the radio network on the server thread. */
  public static class Handler implements IMessageHandler<RadioVoiceUpPacket, IMessage> {

    @Override
    public IMessage onMessage(RadioVoiceUpPacket message, MessageContext ctx) {
      net.minecraft.entity.player.EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> RadioServer.onVoice(player, message));
      return null;
    }
  }
}
