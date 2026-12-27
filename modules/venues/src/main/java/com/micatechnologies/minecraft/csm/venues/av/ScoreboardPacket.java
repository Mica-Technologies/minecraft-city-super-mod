package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

/**
 * The scoreboard editor, to the server: everything it edits ({@link #APPLY}), or start/stop
 * ({@link #TOGGLE}) or reset ({@link #RESET}) the clock. Strings are bounded on decode; the tile
 * entity cleans, clamps and range-checks everything again.
 *
 * @since 2026.10
 */
public class ScoreboardPacket extends CsmBlockPacket {

  public static final int APPLY = 0;
  public static final int TOGGLE = 1;
  public static final int RESET = 2;

  /** Longest string on the wire, bytes; the tile entity cuts names to 12 characters. */
  private static final int MAX_WIRE = 64;

  int action;
  String home = "";
  String away = "";
  int homeScore;
  int awayScore;
  int homeShots;
  int awayShots;
  String period = "";
  int clock = -1;
  int length = -1;
  int mode;
  int homeColour;
  int awayColour;

  public ScoreboardPacket() {
  }

  private ScoreboardPacket(BlockPos pos, int action) {
    super(pos);
    this.action = action;
  }

  /** A clock action alone. */
  public static ScoreboardPacket action(BlockPos pos, int action) {
    return new ScoreboardPacket(pos, action);
  }

  /** Everything the editor holds. A clock or length of -1 leaves it as it is. */
  public static ScoreboardPacket apply(BlockPos pos, String home, String away, int homeScore,
      int awayScore, int homeShots, int awayShots, String period, int clock, int length,
      int mode, int homeColour, int awayColour) {
    ScoreboardPacket p = new ScoreboardPacket(pos, APPLY);
    p.home = home;
    p.away = away;
    p.homeScore = homeScore;
    p.awayScore = awayScore;
    p.homeShots = homeShots;
    p.awayShots = awayShots;
    p.period = period;
    p.clock = clock;
    p.length = length;
    p.mode = mode;
    p.homeColour = homeColour;
    p.awayColour = awayColour;
    return p;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    action = buf.readUnsignedByte();
    if (action != APPLY) {
      return;
    }
    home = CsmPacketUtils.readBoundedString(buf, MAX_WIRE);
    away = CsmPacketUtils.readBoundedString(buf, MAX_WIRE);
    homeScore = buf.readUnsignedShort();
    awayScore = buf.readUnsignedShort();
    homeShots = buf.readUnsignedShort();
    awayShots = buf.readUnsignedShort();
    period = CsmPacketUtils.readBoundedString(buf, MAX_WIRE);
    clock = buf.readInt();
    length = buf.readInt();
    mode = buf.readUnsignedByte();
    homeColour = buf.readUnsignedByte();
    awayColour = buf.readUnsignedByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeByte(action);
    if (action != APPLY) {
      return;
    }
    CsmPacketUtils.writeBoundedString(buf, home, MAX_WIRE);
    CsmPacketUtils.writeBoundedString(buf, away, MAX_WIRE);
    buf.writeShort(homeScore);
    buf.writeShort(awayScore);
    buf.writeShort(homeShots);
    buf.writeShort(awayShots);
    CsmPacketUtils.writeBoundedString(buf, period, MAX_WIRE);
    buf.writeInt(clock);
    buf.writeInt(length);
    buf.writeByte(mode);
    buf.writeByte(homeColour);
    buf.writeByte(awayColour);
  }

  /** Applies it on the server's thread, if the player can reach the board. */
  public static class Handler
      extends CsmBlockPacketHandler<ScoreboardPacket, TileEntityScoreboard> {

    public Handler() {
      super(TileEntityScoreboard.class);
    }

    @Override
    protected boolean mayApply(EntityPlayerMP player, ScoreboardPacket m) {
      return VenuePackets.canReach(player, m.getPos());
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityScoreboard board, ScoreboardPacket m) {
      switch (m.action) {
        case APPLY:
          board.apply(m.home, m.away, m.homeScore, m.awayScore, m.homeShots, m.awayShots,
              m.period, Math.min(m.clock, TileEntityScoreboard.MAX_CLOCK),
              Math.min(m.length, TileEntityScoreboard.MAX_CLOCK), m.mode, m.homeColour,
              m.awayColour);
          break;
        case TOGGLE:
          board.toggleClock();
          break;
        case RESET:
          board.resetClock();
          break;
        default:
          break;
      }
    }
  }
}
