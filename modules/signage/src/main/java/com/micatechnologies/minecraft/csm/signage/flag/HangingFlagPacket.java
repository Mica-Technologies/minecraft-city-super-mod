package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * The hanging flag editor's save: the preset and the custom design. The lengths are capped while
 * decoding, and the tile entity keeps only a preset the catalogue has and a design that parses.
 *
 * @since 2026.12
 */
public class HangingFlagPacket extends CsmBlockPacket {

  private static final int MAX_PRESET = 32;

  private String preset = "";
  private String custom = "";

  public HangingFlagPacket() {
    // Required by Forge
  }

  public HangingFlagPacket(BlockPos pos, String preset, String custom) {
    super(pos);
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
    super.fromBytes(buf);
    preset = read(buf, MAX_PRESET);
    custom = read(buf, FlagDesign.MAX_LENGTH);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    ByteBufUtils.writeUTF8String(buf, cap(preset, MAX_PRESET));
    ByteBufUtils.writeUTF8String(buf, cap(custom, FlagDesign.MAX_LENGTH));
  }

  /** Applies the save on the server thread, for a player who may edit the flag. */
  public static class Handler
      extends CsmBlockPacketHandler<HangingFlagPacket, TileEntityHangingFlag> {

    public Handler() {
      super(TileEntityHangingFlag.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityHangingFlag flag,
        HangingFlagPacket message) {
      flag.set(message.preset, message.custom);
    }
  }
}
