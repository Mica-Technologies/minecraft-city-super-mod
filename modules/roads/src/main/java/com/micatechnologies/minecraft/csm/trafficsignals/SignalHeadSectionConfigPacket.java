package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet sent from client to server when a player clicks a property button in the
 * per-section page of the signal head configuration GUI. Carries the block position, the
 * target section index, and the action to perform on that section.
 */
public class SignalHeadSectionConfigPacket extends CsmBlockPacket {

  private int sectionIndex;
  private int actionOrdinal;

  /** For Forge. */
  public SignalHeadSectionConfigPacket() {
  }

  public SignalHeadSectionConfigPacket(BlockPos pos, int sectionIndex, int actionOrdinal) {
    super(pos);
    this.sectionIndex = sectionIndex;
    this.actionOrdinal = actionOrdinal;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    sectionIndex = buf.readInt();
    actionOrdinal = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(sectionIndex);
    buf.writeInt(actionOrdinal);
  }

  public int getSectionIndex() {
    return sectionIndex;
  }

  public int getActionOrdinal() {
    return actionOrdinal;
  }
}
