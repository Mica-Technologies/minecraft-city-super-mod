package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server: a warning device's settings from its GUI. Fixed size; on the server's thread
 * the player must reach the device and be allowed to change blocks there, the block must still be
 * one, the mode must be a mode and the
 * seconds are clamped ({@link TileEntityConveyorWarning#configure}).
 *
 * @since 2026.12
 */
public class ConveyorWarningPacket extends CsmBlockPacket {

  private int mode;
  private boolean sound;
  private int seconds;

  public ConveyorWarningPacket() {
    // Required by Forge
  }

  public ConveyorWarningPacket(BlockPos pos, TileEntityConveyorWarning.Mode mode, boolean sound,
      int seconds) {
    super(pos);
    this.mode = mode.ordinal();
    this.sound = sound;
    this.seconds = seconds;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    mode = buf.readByte();
    sound = buf.readBoolean();
    seconds = buf.readByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeByte(mode);
    buf.writeBoolean(sound);
    buf.writeByte(seconds);
  }

  /** Applies the settings on the server's thread, if they and the player check out. */
  public static class Handler
      extends CsmBlockPacketHandler<ConveyorWarningPacket, TileEntityConveyorWarning> {

    public Handler() {
      super(TileEntityConveyorWarning.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityConveyorWarning device,
        ConveyorWarningPacket message) {
      TileEntityConveyorWarning.Mode mode = TileEntityConveyorWarning.Mode.of(message.mode);
      if (mode != null) {
        device.configure(mode, message.sound, message.seconds);
      }
    }
  }
}
