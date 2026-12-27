package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server: a tag printer's code, or a tag reader's codes and divert side, from their
 * GUI ({@link GuiConveyorTags}). The text is bounded on the wire, and the server keeps only
 * valid codes ({@link BagTags#normalize}, at most {@link BagTags#MAX_CODES}), from a player in
 * reach of a printer or reader.
 *
 * @since 2026.12
 */
public class ConveyorTagPacket extends CsmBlockPacket {

  /** The longest text it carries: every code, its separator and some slack. */
  static final int MAX_TEXT = BagTags.MAX_CODES * (BagTags.MAX_LENGTH + 2) + 16;

  private String text = "";
  private boolean right;

  public ConveyorTagPacket() {
    // Required by Forge
  }

  public ConveyorTagPacket(BlockPos pos, String text, boolean right) {
    super(pos);
    this.text = text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    this.right = right;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    right = buf.readBoolean();
    text = CsmPacketUtils.readBoundedString(buf, MAX_TEXT);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeBoolean(right);
    CsmPacketUtils.writeBytes(buf, text.getBytes(StandardCharsets.UTF_8));
  }

  /** Checks and applies the codes on the server's thread. */
  public static class Handler
      extends CsmBlockPacketHandler<ConveyorTagPacket, TileEntityConveyorRouter> {

    public Handler() {
      super(TileEntityConveyorRouter.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityConveyorRouter router,
        ConveyorTagPacket message) {
      IBlockState state = player.world.getBlockState(message.getPos());
      if (!(state.getBlock() instanceof BlockConveyor)) {
        return;
      }
      ConveyorType type = ((BlockConveyor) state.getBlock()).getType();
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
