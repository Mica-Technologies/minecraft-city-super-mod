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
 * Server to client: a frame of a transmission this client hears, where it hears it from
 * ({@link RadioReception}), and who is talking (the talking radio's unit ID, when it has one);
 * or, with {@code end}, that the transmission is over, for the squelch tail.
 *
 * @since 2026.12
 */
public class RadioVoiceDownPacket implements IMessage {

  private static final int MAX_UNIT_BYTES = 32;

  private int stream;
  private boolean end;
  private RadioReception reception;
  private String unitId = "";
  private byte[] data = new byte[0];

  public RadioVoiceDownPacket() {
    // Required by Forge
  }

  /**
   * @param stream    the talking player's entity id: one transmission per talker
   * @param end       whether the transmission is over
   * @param reception where it is heard from
   * @param unitId    the talking radio's unit ID, possibly empty
   * @param data      the frame, mu-law; empty with {@code end}
   */
  public RadioVoiceDownPacket(int stream, boolean end, RadioReception reception, String unitId,
      byte[] data) {
    this.stream = stream;
    this.end = end;
    this.reception = reception;
    this.unitId = unitId == null ? "" : unitId;
    this.data = data == null ? new byte[0] : data;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    stream = buf.readInt();
    end = buf.readBoolean();
    reception = RadioReception.read(buf);
    unitId = CsmPacketUtils.readBoundedString(buf, MAX_UNIT_BYTES);
    data = CsmPacketUtils.readBoundedBytes(buf, RadioVoiceCodec.MAX_PACKET_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeInt(stream);
    buf.writeBoolean(end);
    reception.write(buf);
    CsmPacketUtils.writeBoundedString(buf, unitId, MAX_UNIT_BYTES);
    int length = Math.min(data.length, RadioVoiceCodec.MAX_PACKET_BYTES);
    buf.writeInt(length);
    buf.writeBytes(data, 0, length);
  }

  public int getStream() {
    return stream;
  }

  public boolean isEnd() {
    return end;
  }

  public RadioReception getReception() {
    return reception;
  }

  public String getUnitId() {
    return unitId;
  }

  public byte[] getData() {
    return data;
  }

  /** Client side: into the radio's speaker. */
  public static class Handler implements IMessageHandler<RadioVoiceDownPacket, IMessage> {

    @Override
    public IMessage onMessage(RadioVoiceDownPacket message, MessageContext ctx) {
      receive(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(RadioVoiceDownPacket message) {
      Minecraft.getMinecraft().addScheduledTask(() -> RadioClient.onVoice(message));
    }
  }
}
