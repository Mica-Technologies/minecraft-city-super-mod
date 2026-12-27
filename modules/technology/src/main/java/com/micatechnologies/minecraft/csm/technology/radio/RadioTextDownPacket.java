package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client: a typed radio message this client hears, as text or to be keyed as Morse,
 * with who sent it and where it is heard from.
 *
 * @since 2026.12
 */
public class RadioTextDownPacket implements IMessage {

  private static final int MAX_FROM_BYTES = 64;
  private static final int MAX_TEXT_BYTES = RadioTextUpPacket.MAX_LENGTH * 4;

  private int stream;
  private RadioReception reception;
  private String from = "";
  private String text = "";
  private boolean morse;

  public RadioTextDownPacket() {
    // Required by Forge
  }

  /**
   * @param stream    the sending player's entity id
   * @param reception where it is heard from
   * @param from      who the message says it is from: the radio's unit ID, or the player
   * @param text      the message
   * @param morse     whether it is keyed as Morse
   */
  public RadioTextDownPacket(int stream, RadioReception reception, String from, String text,
      boolean morse) {
    this.stream = stream;
    this.reception = reception;
    this.from = from == null ? "" : from;
    this.text = text == null ? "" : text;
    this.morse = morse;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    stream = buf.readInt();
    morse = buf.readBoolean();
    reception = RadioReception.read(buf);
    from = CsmPacketUtils.readBoundedString(buf, MAX_FROM_BYTES);
    text = CsmPacketUtils.readBoundedString(buf, MAX_TEXT_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeInt(stream);
    buf.writeBoolean(morse);
    reception.write(buf);
    CsmPacketUtils.writeBoundedString(buf, from, MAX_FROM_BYTES);
    CsmPacketUtils.writeBoundedString(buf, text, MAX_TEXT_BYTES);
  }

  public int getStream() {
    return stream;
  }

  public RadioReception getReception() {
    return reception;
  }

  public String getFrom() {
    return from;
  }

  public String getText() {
    return text;
  }

  public boolean isMorse() {
    return morse;
  }

  /** Client side: onto the radio's display, and read out or keyed. */
  public static class Handler implements IMessageHandler<RadioTextDownPacket, IMessage> {

    @Override
    public IMessage onMessage(RadioTextDownPacket message, MessageContext ctx) {
      receive(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(RadioTextDownPacket message) {
      Minecraft.getMinecraft().addScheduledTask(() -> RadioClient.onText(message));
    }
  }
}
