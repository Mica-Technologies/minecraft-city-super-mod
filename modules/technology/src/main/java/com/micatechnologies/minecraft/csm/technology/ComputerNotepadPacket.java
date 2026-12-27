package com.micatechnologies.minecraft.csm.technology;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * Client → server packet sent when the player closes the computer GUI. Carries the notepad
 * text, or none when the player has not changed it, so that it cannot overwrite what somebody
 * else has saved since, and a {@code shutdown} flag — when set, the server flips the block's
 * POWERED property
 * to false on top of saving the text, giving the GUI's "Shutdown" button a single round trip
 * instead of two.
 *
 * @author Mica Technologies
 * @since 2026.5
 */
public class ComputerNotepadPacket implements IMessage {

  /** The notepad's limit in bytes of UTF-8, which takes at most three for each character. */
  private static final int MAX_TEXT_BYTES = TileEntityComputer.MAX_NOTEPAD_CHARS * 3;

  private BlockPos pos;
  @Nullable
  private String notepadText;
  private boolean shutdown;

  public ComputerNotepadPacket() {
    // Required by Forge
  }

  public ComputerNotepadPacket(BlockPos pos, @Nullable String notepadText, boolean shutdown) {
    this.pos = pos;
    this.notepadText = notepadText;
    this.shutdown = shutdown;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    this.pos = BlockPos.fromLong(buf.readLong());
    this.notepadText =
        buf.readBoolean() ? CsmPacketUtils.readBoundedString(buf, MAX_TEXT_BYTES) : null;
    this.shutdown = buf.readBoolean();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeBoolean(notepadText != null);
    if (notepadText != null) {
      CsmPacketUtils.writeBoundedString(buf, notepadText, MAX_TEXT_BYTES);
    }
    buf.writeBoolean(shutdown);
  }

  public BlockPos getPos() {
    return pos;
  }

  /** The notepad's new text, or null when it has not been changed. */
  @Nullable
  public String getNotepadText() {
    return notepadText;
  }

  public boolean isShutdown() {
    return shutdown;
  }
}
