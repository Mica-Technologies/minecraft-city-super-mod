package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * Network packet sent from client to server when a player directly sets a parameter value in the
 * signal controller configuration GUI, as opposed to cycling through preset options.
 */
public class SignalControllerSetValuePacket extends CsmBlockPacket {

  private String paramKey;
  private long tickValue;

  public SignalControllerSetValuePacket() {
  }

  public SignalControllerSetValuePacket(BlockPos pos, String paramKey, long tickValue) {
    super(pos);
    this.paramKey = paramKey;
    this.tickValue = tickValue;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.paramKey = ByteBufUtils.readUTF8String(buf);
    this.tickValue = buf.readLong();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    ByteBufUtils.writeUTF8String(buf, this.paramKey);
    buf.writeLong(this.tickValue);
  }

  public String getParamKey() {
    return paramKey;
  }

  public long getTickValue() {
    return tickValue;
  }
}
