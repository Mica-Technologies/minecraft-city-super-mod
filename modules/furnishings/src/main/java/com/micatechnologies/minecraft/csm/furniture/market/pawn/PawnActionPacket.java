package com.micatechnologies.minecraft.csm.furniture.market.pawn;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.furniture.market.TradeOffer;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.util.math.BlockPos;

/**
 * A button on a pawn counter's screens. The server runs it on its own thread only if the player
 * can reach the counter and, for what acts on a screen's slots, still has that counter's screen
 * open; the resale switch is for {@value PawnPermissions#NODE_ADMIN} only, and where they may
 * build. A purchase carries what the buyer's screen showed ({@link TradeOffer}), and is refused if
 * that has changed since.
 *
 * @since 2026.10
 */
public class PawnActionPacket extends CsmBlockPacket {

  /** Pawn what is in the offer slots. */
  public static final int ACCEPT = 0;
  /** Resale on or off. */
  public static final int TOGGLE_RESALE = 1;
  /** Open the resale screen. */
  public static final int OPEN_RESALE = 2;
  /** Back to the pawn screen. */
  public static final int OPEN_PAWN = 3;
  /** Buy from resale slot {@code slot}: one item, or the whole stack with {@code whole}. */
  public static final int BUY = 4;

  private int action;
  private int slot;
  private boolean whole;
  private int count;
  private String offer = "";

  public PawnActionPacket() {
  }

  public PawnActionPacket(BlockPos pos, int action, int slot, boolean whole) {
    super(pos);
    this.action = action;
    this.slot = slot;
    this.whole = whole;
  }

  /** Buys from a resale slot what the screen shows: {@code count} items on the terms given. */
  public PawnActionPacket(BlockPos pos, int slot, boolean whole, int count, String offer) {
    this(pos, BUY, slot, whole);
    this.count = count;
    this.offer = offer;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    action = buf.readByte();
    slot = buf.readByte();
    whole = buf.readBoolean();
    count = buf.readInt();
    offer = CsmPacketUtils.readBoundedString(buf, TradeOffer.MAX_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeByte(action);
    buf.writeByte(slot);
    buf.writeBoolean(whole);
    buf.writeInt(count);
    CsmPacketUtils.writeBoundedString(buf, offer, TradeOffer.MAX_BYTES);
  }

  /** Server side. */
  public static class Handler
      extends CsmBlockPacketHandler<PawnActionPacket, TileEntityPawnCounter> {

    public Handler() {
      super(TileEntityPawnCounter.class);
    }

    /** Any visitor may use the block; what changes it is checked below. */
    @Override
    protected boolean mayApply(EntityPlayerMP player, PawnActionPacket m) {
      return CsmPacketUtils.canPlayerReach(player, m.getPos());
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityPawnCounter counter,
        PawnActionPacket m) {
      Container open = player.openContainer;
      switch (m.action) {
        case ACCEPT:
          if (open instanceof ContainerPawnCounter
              && ((ContainerPawnCounter) open).getCounter() == counter) {
            ((ContainerPawnCounter) open).accept(player);
          }
          return;
        case TOGGLE_RESALE:
          if (PawnPermissions.isAdmin(player) && CsmPacketUtils.mayEdit(player, m.getPos())) {
            counter.setResale(!counter.isResale());
            if (open instanceof ContainerPawnCounter) {
              ((ContainerPawnCounter) open).requote();
            }
          }
          return;
        case OPEN_RESALE:
          if (counter.isResale()) {
            BlockPawnCounter.open(player, m.getPos(), BlockPawnCounter.GUI_RESALE);
          }
          return;
        case OPEN_PAWN:
          BlockPawnCounter.open(player, m.getPos(), BlockPawnCounter.GUI_PAWN);
          return;
        case BUY:
          if (open instanceof ContainerPawnResale
              && ((ContainerPawnResale) open).getCounter() == counter) {
            PawnResale.buy(player, counter, m.slot, m.whole, m.count, m.offer);
          }
          return;
        default:
          break;
      }
    }
  }
}
