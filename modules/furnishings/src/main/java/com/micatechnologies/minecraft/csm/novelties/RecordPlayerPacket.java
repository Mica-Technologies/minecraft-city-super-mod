package com.micatechnologies.minecraft.csm.novelties;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * Server to client: an old record player has started a track, or stopped.
 *
 * @version 1.0
 * @since 2026.12
 */
public class RecordPlayerPacket implements IMessage {

  /** Nothing plays. */
  public static final int STOPPED = 0;
  /** The first track, a click's. */
  public static final int TRACK_ONE = 1;
  /** The second track, a sneaking click's. */
  public static final int TRACK_TWO = 2;

  private BlockPos pos = BlockPos.ORIGIN;
  private int track;

  /** For the network. */
  public RecordPlayerPacket() {
  }

  /**
   * Constructs the packet.
   *
   * @param pos   the record player
   * @param track what it plays now: {@link #STOPPED} or a track
   */
  public RecordPlayerPacket(BlockPos pos, int track) {
    this.pos = pos;
    this.track = track;
  }

  public BlockPos getPos() {
    return pos;
  }

  public int getTrack() {
    return track;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    track = buf.readByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeByte(track);
  }
}
