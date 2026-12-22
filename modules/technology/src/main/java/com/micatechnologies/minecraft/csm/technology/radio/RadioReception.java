package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.math.BlockPos;

/**
 * Where a client hears a transmission from, as the server tells it: the listener's own radio
 * (played in their ear), a radio another player carries (played at that player), or a radio
 * standing in the world (played at the block); how strong the signal is there, how loud that
 * radio is set, and what its display calls the channel.
 *
 * @since 2026.12
 */
public final class RadioReception {

  /** How far from a radio, in blocks, the players around it hear it play. */
  public static final double HEARING_RANGE = 16.0;

  public static final int OWN = 0;
  public static final int CARRIED = 1;
  public static final int STANDING = 2;
  /** The {@link #entityId} of a {@link #STANDING} one that is an intercom's speaker. */
  public static final int SPEAKER = -1;

  private static final int MAX_LABEL_BYTES = 48;

  public final int kind;
  /** The carrying player's entity id, for {@link #CARRIED}. */
  public final int entityId;
  /** The standing radio's position, for {@link #STANDING}. */
  public final BlockPos pos;
  /** The signal, 0 to 100. */
  public final int signal;
  /** The radio's volume step, 0 to {@link RadioSettings#MAX_VOLUME}. */
  public final int volume;
  /** What the radio's display calls the channel. */
  public final String label;

  public RadioReception(int kind, int entityId, BlockPos pos, int signal, int volume,
      String label) {
    this.kind = kind;
    this.entityId = entityId;
    this.pos = pos == null ? BlockPos.ORIGIN : pos;
    this.signal = Math.max(0, Math.min(100, signal));
    this.volume = Math.max(0, Math.min(RadioSettings.MAX_VOLUME, volume));
    this.label = label == null ? "" : label;
  }

  /** The same reception as heard by the radio's own holder. */
  public RadioReception asOwn() {
    return new RadioReception(OWN, entityId, pos, signal, volume, label);
  }

  /** The same reception as heard by a bystander. */
  public RadioReception asBystander() {
    return new RadioReception(kind == OWN ? CARRIED : kind, entityId, pos, signal, volume, label);
  }

  void write(ByteBuf buf) {
    buf.writeByte(kind);
    buf.writeInt(entityId);
    buf.writeLong(pos.toLong());
    buf.writeByte(signal);
    buf.writeByte(volume);
    writeString(buf, label, MAX_LABEL_BYTES);
  }

  static RadioReception read(ByteBuf buf) {
    int kind = buf.readUnsignedByte();
    int entityId = buf.readInt();
    BlockPos pos = BlockPos.fromLong(buf.readLong());
    int signal = buf.readUnsignedByte();
    int volume = buf.readUnsignedByte();
    String label = CsmPacketUtils.readBoundedString(buf, MAX_LABEL_BYTES);
    return new RadioReception(kind > STANDING ? STANDING : kind, entityId, pos, signal, volume,
        label);
  }

  /** Writes a string as the bounded reader expects, cut to fit. */
  static void writeString(ByteBuf buf, String s, int maxBytes) {
    byte[] bytes = (s == null ? "" : s).getBytes(StandardCharsets.UTF_8);
    int length = bytes.length;
    if (length > maxBytes) {
      // Cut on a character boundary: back off continuation bytes.
      length = maxBytes;
      while (length > 0 && (bytes[length] & 0xC0) == 0x80) {
        length--;
      }
    }
    buf.writeInt(length);
    buf.writeBytes(bytes, 0, length);
  }
}
