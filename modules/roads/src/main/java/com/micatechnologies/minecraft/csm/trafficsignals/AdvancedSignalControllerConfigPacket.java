package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * Client&rarr;server packet carrying a single edit to a controller's ADVANCED (NEMA) program from
 * the CSM ASC-3 programming GUI. A compact generic shape — {@code action} names the field/operation,
 * {@code index} addresses a phase number or preempt index where relevant, and {@code value} carries
 * the new value (ticks, enum ordinal, circuit index, phase number to toggle, or 0/1 boolean).
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public class AdvancedSignalControllerConfigPacket extends CsmBlockPacket {

  private String action;
  private int index;
  private long value;
  /**
   * Which coordination pattern the action applies to, for the settings that have one per
   * time-of-day slot. Zero for everything else, which is every action that existed before
   * patterns did.
   */
  private int slot;

  public AdvancedSignalControllerConfigPacket() {
  }

  public AdvancedSignalControllerConfigPacket(BlockPos pos, String action, int index, long value) {
    this(pos, action, index, value, 0);
  }

  public AdvancedSignalControllerConfigPacket(BlockPos pos, String action, int index, long value,
      int slot) {
    super(pos);
    this.action = action;
    this.index = index;
    this.value = value;
    this.slot = slot;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.action = ByteBufUtils.readUTF8String(buf);
    this.index = buf.readInt();
    this.value = buf.readLong();
    this.slot = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    ByteBufUtils.writeUTF8String(buf, this.action);
    buf.writeInt(this.index);
    buf.writeLong(this.value);
    buf.writeInt(this.slot);
  }

  public String getAction() {
    return action;
  }

  public int getIndex() {
    return index;
  }

  public long getValue() {
    return value;
  }

  public int getSlot() {
    return slot;
  }
}
