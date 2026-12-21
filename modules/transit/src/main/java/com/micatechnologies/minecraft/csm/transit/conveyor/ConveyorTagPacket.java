package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: a tag printer's code, or a tag reader's codes and divert side, from their
 * GUI ({@link GuiConveyorTags}). The text is bounded on the wire, and the server keeps only
 * valid codes ({@link BagTags#normalize}, at most {@link BagTags#MAX_CODES}), from a player in
 * reach of a printer or reader.
 *
 * @since 2026.12
 */
public class ConveyorTagPacket implements IMessage {

  /** The longest text it carries: every code, its separator and some slack. */
  static final int MAX_TEXT = BagTags.MAX_CODES * (BagTags.MAX_LENGTH + 2) + 16;

  private BlockPos pos;
  private String text = "";
  private boolean right;

  public ConveyorTagPacket() {
    // Required by Forge
  }

  public ConveyorTagPacket(BlockPos pos, String text, boolean right) {
    this.pos = pos;
    this.text = text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    this.right = right;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    right = buf.readBoolean();
    text = CsmPacketUtils.readBoundedString(buf, MAX_TEXT);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeBoolean(right);
    byte[] b = text.getBytes(StandardCharsets.UTF_8);
    buf.writeInt(b.length);
    buf.writeBytes(b);
  }

  /** Checks and applies the codes on the server's thread. */
  public static class Handler implements IMessageHandler<ConveyorTagPacket, IMessage> {

    @Override
    public IMessage onMessage(ConveyorTagPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> apply(message, player));
      return null;
    }

    private static void apply(ConveyorTagPacket message, EntityPlayerMP player) {
      if (message.pos == null || !CsmPacketUtils.canPlayerReach(player, message.pos)) {
        return;
      }
      IBlockState state = player.world.getBlockState(message.pos);
      TileEntity te = player.world.getTileEntity(message.pos);
      if (!(state.getBlock() instanceof BlockConveyor) || !(te instanceof TileEntityConveyorRouter)) {
        return;
      }
      ConveyorType type = ((BlockConveyor) state.getBlock()).getType();
      TileEntityConveyorRouter router = (TileEntityConveyorRouter) te;
      Set<String> codes = BagTags.parseList(message.text);
      if (type == ConveyorType.TAG_PRINTER) {
        String code = codes.isEmpty() ? "" : codes.iterator().next();
        router.setTags(code, router.getDiverter().getDestinations(), false);
      } else if (type == ConveyorType.TAG_READER) {
        router.setTags("", codes, message.right);
      }
    }
  }
}
