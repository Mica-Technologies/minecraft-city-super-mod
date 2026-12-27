package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Client-to-server packet for a click in the school zone beacon configuration GUI. Carries the
 * beacon's position, the action, an index (which schedule hour, for
 * {@link SchoolZoneBeaconConfigAction#ADJUST_SCHEDULE_HOUR}) and a step, so one packet covers
 * both incrementing and decrementing a value.
 */
public class SchoolZoneBeaconConfigPacket extends CsmBlockActionPacket {

  private int index;
  private int step;

  /** For Forge. */
  public SchoolZoneBeaconConfigPacket() {
  }

  public SchoolZoneBeaconConfigPacket(BlockPos pos, int actionOrdinal, int index, int step) {
    super(pos, actionOrdinal);
    this.index = index;
    this.step = step;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    index = buf.readInt();
    step = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(index);
    buf.writeInt(step);
  }

  public int getIndex() {
    return index;
  }

  public int getStep() {
    return step;
  }
}
