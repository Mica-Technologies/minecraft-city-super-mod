package com.micatechnologies.minecraft.csm.transit.arrival;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

/**
 * An arrival board's or info totem's data from its editor ({@link GuiBusStopInfo}), to the
 * server. Client to server only.
 *
 * <p>Every string is a bounded read ({@link CsmPacketUtils#readBoundedString}, at most
 * {@link BusStopInfo#MAX_WIRE_BYTES}) and an agency no ordinal names is rejected, both while
 * decoding, which disconnects a lying sender ({@link BusStopInfo#readFrom(ByteBuf)}). The handler
 * runs on the server's thread, checks first that the player can reach the board and may change
 * blocks there ({@link CsmPacketUtils#mayEdit}), and copies the values in through the board's
 * setters, so the caps are applied again on the server. No other permission is needed, as for the
 * other sign editors.</p>
 *
 * @since 2026.11
 */
public class BusStopInfoPacket extends CsmBlockPacket {

  private BusStopInfo info;

  public BusStopInfoPacket() {
    // Required by Forge
  }

  /**
   * A packet setting a board's data.
   *
   * @param pos  the board's master
   * @param info its new data
   */
  public BusStopInfoPacket(BlockPos pos, BusStopInfo info) {
    super(pos);
    this.info = info;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    info = BusStopInfo.readFrom(buf);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    info.writeTo(buf);
  }

  /** The data as decoded. */
  public BusStopInfo getInfo() {
    return info;
  }

  /** Applies a packet on the server's thread, if the player can reach the board. */
  public static class Handler
      extends CsmBlockPacketHandler<BusStopInfoPacket, TileEntityBusArrivalBoard> {

    public Handler() {
      super(TileEntityBusArrivalBoard.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityBusArrivalBoard board,
        BusStopInfoPacket message) {
      board.getInfo().copyFrom(message.info);
      board.markChanged();
    }
  }
}
