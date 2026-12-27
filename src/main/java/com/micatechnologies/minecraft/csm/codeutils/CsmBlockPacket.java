package com.micatechnologies.minecraft.csm.codeutils;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * A packet about one block. On the wire the position comes first, as a long; a subclass that
 * carries more overrides {@link #fromBytes} and {@link #toBytes} and calls {@code super} first.
 *
 * <p>Forge gives each packet class of a channel its own number, so every message is a class of
 * its own, however small, and needs a constructor with no arguments.</p>
 *
 * @see CsmBlockPacketHandler
 * @since 2026.12
 */
public abstract class CsmBlockPacket implements IMessage {

  private BlockPos pos;

  /** For Forge, which then calls {@link #fromBytes}. */
  protected CsmBlockPacket() {
  }

  /**
   * Constructs a packet to send.
   *
   * @param pos the block it is about
   */
  protected CsmBlockPacket(BlockPos pos) {
    this.pos = pos;
  }

  /** The block the packet is about. */
  public final BlockPos getPos() {
    return pos;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
  }
}
