package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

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
public class SplitFlapBoardPacket extends CsmBlockPacket {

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
    super(pos);
    this.rows = rows;
    this.yellow = yellow;
    this.frame = frame;
    this.gate = gate;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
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
    super.toBytes(buf);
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
  public static class Handler
      extends CsmBlockPacketHandler<SplitFlapBoardPacket, TileEntitySplitFlapBoard> {

    public Handler() {
      super(TileEntitySplitFlapBoard.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntitySplitFlapBoard board,
        SplitFlapBoardPacket message) {
      board.set(message.rows, message.yellow, message.frame, message.gate);
    }
  }
}
