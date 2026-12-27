package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Client-to-server packet for a click in the radar speed feedback sign's configuration GUI.
 * Carries the sign's position, the action and a step, so one packet covers both stepping a
 * setting forward and stepping it back.
 */
public class RadarSpeedSignConfigPacket extends CsmBlockActionPacket {

  private int step;

  /** For Forge. */
  public RadarSpeedSignConfigPacket() {
  }

  public RadarSpeedSignConfigPacket(BlockPos pos, int actionOrdinal, int step) {
    super(pos, actionOrdinal);
    this.step = step;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    step = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(step);
  }

  public int getStep() {
    return step;
  }
}
