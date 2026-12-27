package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * A meter's settings from its owner's screen. The server checks the sender may change them and
 * clamps every value to its caps ({@link TileEntityParkingMeter#applySettings}).
 *
 * @version 1.0
 */
public class ParkingMeterSettingsPacket extends CsmBlockPacket {

  private int emeraldsPerBlock;
  private int minutesPerBlock;
  private int maxMinutes;
  private double moneyPerBlock;
  private boolean collect;
  private int spaces;

  public ParkingMeterSettingsPacket() {
  }

  public ParkingMeterSettingsPacket(BlockPos pos, int emeraldsPerBlock, int minutesPerBlock,
      int maxMinutes, double moneyPerBlock, boolean collect, int spaces) {
    super(pos);
    this.emeraldsPerBlock = emeraldsPerBlock;
    this.minutesPerBlock = minutesPerBlock;
    this.maxMinutes = maxMinutes;
    this.moneyPerBlock = moneyPerBlock;
    this.collect = collect;
    this.spaces = spaces;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    emeraldsPerBlock = buf.readInt();
    minutesPerBlock = buf.readInt();
    maxMinutes = buf.readInt();
    moneyPerBlock = buf.readDouble();
    collect = buf.readBoolean();
    spaces = buf.readByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(emeraldsPerBlock);
    buf.writeInt(minutesPerBlock);
    buf.writeInt(maxMinutes);
    buf.writeDouble(moneyPerBlock);
    buf.writeBoolean(collect);
    buf.writeByte(spaces);
  }

  public int getEmeraldsPerBlock() {
    return emeraldsPerBlock;
  }

  public int getMinutesPerBlock() {
    return minutesPerBlock;
  }

  public int getMaxMinutes() {
    return maxMinutes;
  }

  public double getMoneyPerBlock() {
    return moneyPerBlock;
  }

  public boolean isCollect() {
    return collect;
  }

  public int getSpaces() {
    return spaces;
  }
}
