package com.micatechnologies.minecraft.csm.trafficsignals;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * Tells a player's client to open the street name editor for a US push button: sent by the
 * server when the Signal Configuration Tool, in its sign plate mode, has just moved the button
 * onto a street-name plate. The cycle happens on the server, and a screen with no container can
 * only be opened by the client, so the server says when. Carries the position alone; the editor
 * reads the current name from the client's copy of the tile entity.
 *
 * @since 2026.12
 */
public class PushButtonStreetNameEditPacket implements IMessage {

  private BlockPos pos;

  public PushButtonStreetNameEditPacket() {
  }

  public PushButtonStreetNameEditPacket(BlockPos pos) {
    this.pos = pos;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    this.pos = BlockPos.fromLong(buf.readLong());
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(this.pos.toLong());
  }

  public BlockPos getPos() {
    return pos;
  }
}
