package com.micatechnologies.minecraft.csm.technology.school;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server, from the bell controller's screen: save its schedule, or ring a tone now.
 * Every count and string is bounded on decode; the handler checks reach and cleans the rest.
 *
 * @since 2026.10
 */
public class BellScheduleUpdatePacket extends CsmBlockPacket {

  /** Save the schedule carried. */
  public static final byte SAVE = 0;
  /** Ring the tone carried now; the schedule is not touched. */
  public static final byte RING = 1;

  /** The smallest an encoded bell can be: minute, tone, enabled, text length. */
  private static final int MIN_ENTRY_BYTES = 2 + 1 + 1 + 4;

  private byte action;
  private byte ringTone;
  private List<BellSchedule.Entry> entries = new ArrayList<>();

  public BellScheduleUpdatePacket() {
    // Required by Forge
  }

  private BellScheduleUpdatePacket(BlockPos pos, byte action) {
    super(pos);
    this.action = action;
  }

  /**
   * A save.
   *
   * @param pos      the controller
   * @param schedule the schedule to save
   *
   * @return the packet
   */
  public static BellScheduleUpdatePacket save(BlockPos pos, BellSchedule schedule) {
    BellScheduleUpdatePacket p = new BellScheduleUpdatePacket(pos, SAVE);
    p.entries = new ArrayList<>(schedule.getEntries());
    return p;
  }

  /**
   * A ring now.
   *
   * @param pos  the controller
   * @param tone the tone to ring
   *
   * @return the packet
   */
  public static BellScheduleUpdatePacket ring(BlockPos pos, BellTone tone) {
    BellScheduleUpdatePacket p = new BellScheduleUpdatePacket(pos, RING);
    p.ringTone = (byte) tone.ordinal();
    return p;
  }

  public byte getAction() {
    return action;
  }

  public BellTone getRingTone() {
    return BellTone.byOrdinal(ringTone);
  }

  public List<BellSchedule.Entry> getEntries() {
    return entries;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    action = buf.readByte();
    ringTone = buf.readByte();
    int count = CsmPacketUtils.readBoundedCount(buf, BellSchedule.MAX_ENTRIES, MIN_ENTRY_BYTES);
    entries = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      int minute = buf.readShort();
      BellTone tone = BellTone.byOrdinal(buf.readByte());
      boolean enabled = buf.readBoolean();
      String text = CsmPacketUtils.readBoundedString(buf, BellAnnouncePacket.MAX_TEXT_BYTES);
      entries.add(new BellSchedule.Entry(minute, tone, text, enabled));
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeByte(action);
    buf.writeByte(ringTone);
    buf.writeInt(entries.size());
    for (BellSchedule.Entry e : entries) {
      buf.writeShort(e.getMinute());
      buf.writeByte(e.getTone().ordinal());
      buf.writeBoolean(e.isEnabled());
      CsmPacketUtils.writeBoundedString(buf, e.getText(), BellAnnouncePacket.MAX_TEXT_BYTES);
    }
  }
}
