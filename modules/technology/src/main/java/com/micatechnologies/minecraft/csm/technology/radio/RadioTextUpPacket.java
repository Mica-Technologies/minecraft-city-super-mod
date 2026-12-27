package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: a typed message to send over the player's radio, as text or keyed as Morse.
 *
 * @since 2026.12
 */
public class RadioTextUpPacket implements IMessage {

  /** The longest message, in characters. */
  public static final int MAX_LENGTH = 100;
  private static final int MAX_BYTES = MAX_LENGTH * 4;

  private String text = "";
  private boolean morse;

  public RadioTextUpPacket() {
    // Required by Forge
  }

  public RadioTextUpPacket(String text, boolean morse) {
    this.text = text == null ? "" : text;
    this.morse = morse;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    morse = buf.readBoolean();
    text = CsmPacketUtils.readBoundedString(buf, MAX_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeBoolean(morse);
    CsmPacketUtils.writeBoundedString(buf, text, MAX_BYTES);
  }

  public String getText() {
    return text;
  }

  public boolean isMorse() {
    return morse;
  }

  /** Server side. */
  public static class Handler implements IMessageHandler<RadioTextUpPacket, IMessage> {

    @Override
    public IMessage onMessage(RadioTextUpPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> RadioServer.onText(player, message));
      return null;
    }
  }
}
