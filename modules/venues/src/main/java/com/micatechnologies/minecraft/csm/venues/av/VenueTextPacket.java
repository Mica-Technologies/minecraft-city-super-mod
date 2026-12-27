package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

/**
 * A ribbon board's or a banner's words and colours from {@link GuiVenueText}, to the server. At
 * most {@link IVenueTextHolder#MAX_LINES} lines of at most 128 bytes and
 * {@link IVenueTextHolder#MAX_CHOICES} choices are read; the holder cleans and clamps them.
 *
 * <p>Only what the player changed is sent, or two people at one board would undo each other: a
 * {@code null} line and a choice of {@link IVenueTextHolder#UNCHANGED} are left as they are. On
 * the wire a bit mask says which follow.</p>
 *
 * @since 2026.10
 */
public class VenueTextPacket extends CsmBlockPacket {

  private static final int MAX_WIRE = 128;

  String[] lines;
  int[] choices;

  public VenueTextPacket() {
  }

  public VenueTextPacket(BlockPos pos, String[] lines, int[] choices) {
    super(pos);
    this.lines = lines;
    this.choices = choices;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    int n = buf.readUnsignedByte();
    if (n > IVenueTextHolder.MAX_LINES) {
      throw new IndexOutOfBoundsException("too many lines: " + n);
    }
    int sent = buf.readUnsignedByte();
    lines = new String[n];
    for (int i = 0; i < n; i++) {
      if ((sent >> i & 1) != 0) {
        lines[i] = CsmPacketUtils.readBoundedString(buf, MAX_WIRE);
      }
    }
    int c = buf.readUnsignedByte();
    if (c > IVenueTextHolder.MAX_CHOICES) {
      throw new IndexOutOfBoundsException("too many choices: " + c);
    }
    sent = buf.readUnsignedByte();
    choices = new int[c];
    for (int i = 0; i < c; i++) {
      choices[i] = (sent >> i & 1) != 0 ? buf.readUnsignedByte() : IVenueTextHolder.UNCHANGED;
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    int sent = 0;
    for (int i = 0; i < lines.length; i++) {
      sent |= IVenueTextHolder.given(lines, i) ? 1 << i : 0;
    }
    buf.writeByte(lines.length);
    buf.writeByte(sent);
    for (String line : lines) {
      if (line != null) {
        CsmPacketUtils.writeBoundedString(buf, line, MAX_WIRE);
      }
    }
    sent = 0;
    for (int i = 0; i < choices.length; i++) {
      sent |= IVenueTextHolder.given(choices, i) ? 1 << i : 0;
    }
    buf.writeByte(choices.length);
    buf.writeByte(sent);
    for (int c : choices) {
      if (c >= 0) {
        buf.writeByte(c);
      }
    }
  }

  /** Applies it on the server's thread, if the player can reach the block. */
  public static class Handler extends CsmBlockPacketHandler<VenueTextPacket, IVenueTextHolder> {

    public Handler() {
      super(IVenueTextHolder.class);
    }

    @Override
    protected boolean mayApply(EntityPlayerMP player, VenueTextPacket m) {
      return VenuePackets.canReach(player, m.getPos());
    }

    @Override
    protected void apply(EntityPlayerMP player, IVenueTextHolder board, VenueTextPacket m) {
      board.applyText(m.lines, m.choices);
    }
  }
}
