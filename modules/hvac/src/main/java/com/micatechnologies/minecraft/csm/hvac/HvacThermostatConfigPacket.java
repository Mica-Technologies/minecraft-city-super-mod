package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet sent from client to server when a player adjusts thermostat settings in the GUI.
 */
public class HvacThermostatConfigPacket extends CsmBlockPacket {

  private int targetTempLow;
  private int targetTempHigh;
  private int switchMode;

  public HvacThermostatConfigPacket() {
  }

  public HvacThermostatConfigPacket(BlockPos pos, int targetTempLow, int targetTempHigh,
      int switchMode) {
    super(pos);
    this.targetTempLow = targetTempLow;
    this.targetTempHigh = targetTempHigh;
    this.switchMode = switchMode;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.targetTempLow = buf.readInt();
    this.targetTempHigh = buf.readInt();
    this.switchMode = buf.readByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(this.targetTempLow);
    buf.writeInt(this.targetTempHigh);
    buf.writeByte(this.switchMode);
  }

  public int getTargetTempLow() {
    return targetTempLow;
  }

  public int getTargetTempHigh() {
    return targetTempHigh;
  }

  public int getSwitchMode() {
    return switchMode;
  }
}
