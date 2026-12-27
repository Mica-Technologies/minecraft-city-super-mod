package com.micatechnologies.minecraft.csm.codeutils;

import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;

/**
 * A packet that asks one block to do one of a list of things: the position, then the action's
 * place in its enum as an int. What a configuration screen's buttons send.
 *
 * @see CsmBlockPacketHandler
 * @since 2026.12
 */
public abstract class CsmBlockActionPacket extends CsmBlockPacket {

  private int action;

  /** For Forge, which then calls {@link #fromBytes}. */
  protected CsmBlockActionPacket() {
  }

  /**
   * Constructs a packet to send.
   *
   * @param pos    the block it is about
   * @param action the action's ordinal
   */
  protected CsmBlockActionPacket(BlockPos pos, int action) {
    super(pos);
    this.action = action;
  }

  /** The action's ordinal as sent, which a changed client may have set to anything. */
  public final int getActionOrdinal() {
    return action;
  }

  /**
   * The action.
   *
   * @param actions the action enum's {@code values()}
   *
   * @return the action, or {@code null} if there is none of that ordinal
   */
  @Nullable
  public final <E extends Enum<E>> E getAction(E[] actions) {
    return CsmPacketUtils.enumAt(actions, action);
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    action = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(action);
  }
}
