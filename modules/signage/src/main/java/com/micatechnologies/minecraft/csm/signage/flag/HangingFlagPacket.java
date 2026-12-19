package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * The hanging flag editor's save: the preset and the custom design. The lengths are capped while
 * decoding, and the tile entity keeps only a preset the catalogue has and a design that parses.
 *
 * @since 2026.12
 */
public class HangingFlagPacket implements IMessage {

  private static final int MAX_PRESET = 32;

  private BlockPos pos;
  private String preset = "";
  private String custom = "";

  public HangingFlagPacket() {
    // Required by Forge
  }

  public HangingFlagPacket(BlockPos pos, String preset, String custom) {
    this.pos = pos;
    this.preset = preset;
    this.custom = custom;
  }

  private static String read(ByteBuf buf, int max) {
    String text = ByteBufUtils.readUTF8String(buf);
    if (text.length() > max) {
      throw new IndexOutOfBoundsException("hanging flag text: " + text.length());
    }
    return text;
  }

  private static String cap(String text, int max) {
    return text.length() > max ? text.substring(0, max) : text;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    preset = read(buf, MAX_PRESET);
    custom = read(buf, FlagDesign.MAX_LENGTH);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    ByteBufUtils.writeUTF8String(buf, cap(preset, MAX_PRESET));
    ByteBufUtils.writeUTF8String(buf, cap(custom, FlagDesign.MAX_LENGTH));
  }

  /** Applies the save on the server thread, for a player within reach of the flag. */
  public static class Handler implements IMessageHandler<HangingFlagPacket, IMessage> {

    @Override
    public IMessage onMessage(HangingFlagPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> {
        if (!CsmPacketUtils.canPlayerReach(player, message.pos)) {
          return;
        }
        TileEntity te = player.world.getTileEntity(message.pos);
        if (te instanceof TileEntityHangingFlag) {
          ((TileEntityHangingFlag) te).set(message.preset, message.custom);
        }
      });
      return null;
    }
  }
}
