package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.technology.radio.RadioVoiceCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server, from an intercom's screen: a voice page started, a tick of it, its end, or a
 * typed page.
 *
 * @since 2026.12
 */
public class IntercomTalkPacket implements IMessage {

  static final int START = 0;
  static final int DATA = 1;
  static final int END = 2;
  static final int TEXT = 3;

  private int action;
  private BlockPos pos = BlockPos.ORIGIN;
  private int mask;
  private byte[] data = new byte[0];
  private String text = "";

  public IntercomTalkPacket() {
    // Required by Forge
  }

  private IntercomTalkPacket(int action, BlockPos pos, int mask, byte[] data, String text) {
    this.action = action;
    this.pos = pos;
    this.mask = mask;
    this.data = data;
    this.text = text;
  }

  static IntercomTalkPacket start(BlockPos pos, int mask) {
    return new IntercomTalkPacket(START, pos, mask, new byte[0], "");
  }

  static IntercomTalkPacket voice(byte[] data) {
    return new IntercomTalkPacket(DATA, BlockPos.ORIGIN, 0, data, "");
  }

  static IntercomTalkPacket end() {
    return new IntercomTalkPacket(END, BlockPos.ORIGIN, 0, new byte[0], "");
  }

  static IntercomTalkPacket text(BlockPos pos, int mask, String text) {
    return new IntercomTalkPacket(TEXT, pos, mask, new byte[0],
        CsmText.clean(text, IntercomSettings.MAX_PAGE));
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    action = buf.readUnsignedByte();
    if (action == START || action == TEXT) {
      pos = BlockPos.fromLong(buf.readLong());
      mask = buf.readUnsignedByte() & IntercomSettings.ALL_ZONES;
    }
    if (action == DATA) {
      data = CsmPacketUtils.readBoundedBytes(buf, RadioVoiceCodec.MAX_PACKET_BYTES);
    } else if (action == TEXT) {
      text = IntercomSettings.readString(buf, IntercomSettings.MAX_PAGE);
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeByte(action);
    if (action == START || action == TEXT) {
      buf.writeLong(pos.toLong());
      buf.writeByte(mask);
    }
    if (action == DATA) {
      CsmPacketUtils.writeBytes(buf, data);
    } else if (action == TEXT) {
      IntercomSettings.writeString(buf, text, IntercomSettings.MAX_PAGE);
    }
  }

  int getAction() {
    return action;
  }

  BlockPos getPos() {
    return pos;
  }

  int getMask() {
    return mask;
  }

  byte[] getData() {
    return data;
  }

  String getText() {
    return text;
  }

  /** Server side, on the server thread. */
  public static class Handler implements IMessageHandler<IntercomTalkPacket, IMessage> {

    @Override
    public IMessage onMessage(IntercomTalkPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> {
        if (message.action == TEXT) {
          IntercomServer.onText(player, message);
        } else {
          IntercomServer.onTalk(player, message);
        }
      });
      return null;
    }
  }
}
