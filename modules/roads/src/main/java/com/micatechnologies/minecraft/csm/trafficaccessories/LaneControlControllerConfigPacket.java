package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Client-to-server packet for a click in the lane control controller's configuration GUI.
 * Carries the controller's position, the action, the group it applies to and the time-of-day
 * slot, since most of the settings are per group per slot.
 */
public class LaneControlControllerConfigPacket extends CsmBlockActionPacket {

  private int group;
  private int slot;

  /** For Forge. */
  public LaneControlControllerConfigPacket() {
  }

  public LaneControlControllerConfigPacket(BlockPos pos, int actionOrdinal, int group, int slot) {
    super(pos, actionOrdinal);
    this.group = group;
    this.slot = slot;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    group = buf.readInt();
    slot = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(group);
    buf.writeInt(slot);
  }

  public int getGroup() {
    return group;
  }

  public int getSlot() {
    return slot;
  }
}
