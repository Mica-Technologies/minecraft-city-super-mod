package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Sent from client to server when a copied colour is pasted onto the hardware that holds a head:
 * a signal cluster hanger's colour, or a signal head's mount colour. Carries the target and the
 * colour as its {@code TrafficSignalBodyColor.toNBT()} ordinal; see
 * {@link SignalAppearanceClipboard} for what a paste does where.
 *
 * @see MountColorPastePacketHandler
 */
public class MountColorPastePacket extends CsmBlockPacket {

  private int color;

  public MountColorPastePacket() {
    // Required by Forge
  }

  public MountColorPastePacket(BlockPos pos, int color) {
    super(pos);
    this.color = color;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.color = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(this.color);
  }

  public int getColor() {
    return color;
  }
}
