package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: a warning device's settings from its GUI. Fixed size; on the server's thread
 * the player must reach the device and be allowed to change blocks there, the block must still be
 * one, the mode must be a mode and the
 * seconds are clamped ({@link TileEntityConveyorWarning#configure}).
 *
 * @since 2026.12
 */
public class ConveyorWarningPacket implements IMessage {

  private BlockPos pos;
  private int mode;
  private boolean sound;
  private int seconds;

  public ConveyorWarningPacket() {
    // Required by Forge
  }

  public ConveyorWarningPacket(BlockPos pos, TileEntityConveyorWarning.Mode mode, boolean sound,
      int seconds) {
    this.pos = pos;
    this.mode = mode.ordinal();
    this.sound = sound;
    this.seconds = seconds;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    mode = buf.readByte();
    sound = buf.readBoolean();
    seconds = buf.readByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeByte(mode);
    buf.writeBoolean(sound);
    buf.writeByte(seconds);
  }

  /** Applies the settings on the server's thread, if they and the player check out. */
  public static class Handler implements IMessageHandler<ConveyorWarningPacket, IMessage> {

    @Override
    public IMessage onMessage(ConveyorWarningPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> apply(message, player));
      return null;
    }

    private static void apply(ConveyorWarningPacket message, EntityPlayerMP player) {
      if (!CsmPacketUtils.mayEdit(player, message.pos)) {
        return;
      }
      TileEntityConveyorWarning.Mode mode = TileEntityConveyorWarning.Mode.of(message.mode);
      if (mode == null) {
        return;
      }
      TileEntity te = player.world.getTileEntity(message.pos);
      if (te instanceof TileEntityConveyorWarning) {
        ((TileEntityConveyorWarning) te).configure(mode, message.sound, message.seconds);
      }
    }
  }
}
