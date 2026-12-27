package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

public class TileEntityVariableSpeedLimitUpdatePacket extends CsmBlockPacket {

  private int speedValue;
  private int flasherMode;
  private int trailerColor;
  private int signAngle;
  private int housingColor;
  private boolean fullScreen;

  public TileEntityVariableSpeedLimitUpdatePacket() {
  }

  public TileEntityVariableSpeedLimitUpdatePacket(BlockPos pos, int speedValue,
      int flasherMode, int trailerColor, int signAngle) {
    this(pos, speedValue, flasherMode, trailerColor, signAngle, 0, false);
  }

  public TileEntityVariableSpeedLimitUpdatePacket(BlockPos pos, int speedValue,
      int flasherMode, int trailerColor, int signAngle, int housingColor,
      boolean fullScreen) {
    super(pos);
    this.speedValue = speedValue;
    this.flasherMode = flasherMode;
    this.trailerColor = trailerColor;
    this.signAngle = signAngle;
    this.housingColor = housingColor;
    this.fullScreen = fullScreen;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.speedValue = buf.readInt();
    this.flasherMode = buf.readInt();
    this.trailerColor = buf.readInt();
    this.signAngle = buf.readInt();
    if (buf.isReadable()) {
      this.housingColor = buf.readInt();
    }
    if (buf.isReadable()) {
      this.fullScreen = buf.readBoolean();
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(this.speedValue);
    buf.writeInt(this.flasherMode);
    buf.writeInt(this.trailerColor);
    buf.writeInt(this.signAngle);
    buf.writeInt(this.housingColor);
    buf.writeBoolean(this.fullScreen);
  }

  public int getSpeedValue() {
    return speedValue;
  }

  public int getFlasherMode() {
    return flasherMode;
  }

  public int getTrailerColor() {
    return trailerColor;
  }

  public int getSignAngle() {
    return signAngle;
  }

  public int getHousingColor() {
    return housingColor;
  }

  public boolean isFullScreen() {
    return fullScreen;
  }
}
