package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Something a player did on a meter's screen: pay for time on a space, or (the owner) collect
 * the takings. The server decides what the player may do; see
 * {@link ParkingMeterActionPacketHandler}.
 *
 * @version 1.0
 */
public class ParkingMeterActionPacket extends CsmBlockPacket {

  public static final int PAY = 0;
  public static final int COLLECT = 1;

  private int action;
  private int space;
  private int blocks;

  public ParkingMeterActionPacket() {
  }

  public ParkingMeterActionPacket(BlockPos pos, int action, int space, int blocks) {
    super(pos);
    this.action = action;
    this.space = space;
    this.blocks = blocks;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    action = buf.readByte();
    space = buf.readByte();
    blocks = buf.readShort();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeByte(action);
    buf.writeByte(space);
    buf.writeShort(blocks);
  }

  public int getAction() {
    return action;
  }

  public int getSpace() {
    return space;
  }

  public int getBlocks() {
    return blocks;
  }
}
