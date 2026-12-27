package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * The split-flap board's editor saving: the board's own rows, its letters' colour, its frame and
 * a gate board's gate, for the controller at a position.
 *
 * <p>The row count and each row's length are capped while decoding, so a lying sender cannot
 * make the server allocate, and {@link TileEntitySplitFlapBoard#set} caps and cleans every value
 * again. The handler runs on the server's thread and checks that the player can reach the board
 * and may change blocks there ({@link CsmPacketUtils#mayEdit}), as the other sign editors do.</p>
 *
 * @since 2026.12
 */
public class SplitFlapBoardPacket implements IMessage {

  private BlockPos pos;
  private List<String> rows = new ArrayList<>();
  private boolean yellow;
  private int frame;
  private int gate;

  public SplitFlapBoardPacket() {
    // Required by Forge
  }

  /**
   * A packet setting a board.
   *
   * @param pos    the board's controller
   * @param rows   its own rows; none shows the schedule
   * @param yellow yellow letters
   * @param frame  0 black, 1 bronze, 2 grey
   * @param gate   a gate board's gate
   */
  public SplitFlapBoardPacket(BlockPos pos, List<String> rows, boolean yellow, int frame,
      int gate) {
    this.pos = pos;
    this.rows = rows;
    this.yellow = yellow;
    this.frame = frame;
    this.gate = gate;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    yellow = buf.readBoolean();
    frame = buf.readByte();
    gate = buf.readShort();
    int n = buf.readUnsignedByte();
    if (n > TileEntitySplitFlapBoard.MAX_ROWS) {
      throw new IndexOutOfBoundsException("split-flap rows: " + n);
    }
    rows = new ArrayList<>(n);
    for (int i = 0; i < n; i++) {
      String row = ByteBufUtils.readUTF8String(buf);
      if (row.length() > TileEntitySplitFlapBoard.MAX_ROW_LENGTH) {
        throw new IndexOutOfBoundsException("split-flap row length: " + row.length());
      }
      rows.add(row);
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeBoolean(yellow);
    buf.writeByte(frame);
    buf.writeShort(gate);
    int n = Math.min(rows.size(), TileEntitySplitFlapBoard.MAX_ROWS);
    buf.writeByte(n);
    for (int i = 0; i < n; i++) {
      String row = rows.get(i);
      ByteBufUtils.writeUTF8String(buf, row.length() > TileEntitySplitFlapBoard.MAX_ROW_LENGTH
          ? row.substring(0, TileEntitySplitFlapBoard.MAX_ROW_LENGTH) : row);
    }
  }

  /** Applies a packet on the server's thread, if the player can reach the board. */
  public static class Handler implements IMessageHandler<SplitFlapBoardPacket, IMessage> {

    @Override
    public IMessage onMessage(SplitFlapBoardPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> apply(message, player));
      return null;
    }

    private static void apply(SplitFlapBoardPacket message, EntityPlayerMP player) {
      if (!CsmPacketUtils.mayEdit(player, message.pos)) {
        return;
      }
      TileEntity te = player.world.getTileEntity(message.pos);
      if (te instanceof TileEntitySplitFlapBoard) {
        ((TileEntitySplitFlapBoard) te).set(message.rows, message.yellow, message.frame,
            message.gate);
      }
    }
  }
}
