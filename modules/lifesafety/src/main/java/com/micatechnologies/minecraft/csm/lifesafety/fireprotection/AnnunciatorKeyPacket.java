package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmPanelConfigAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * A key pressed on a remote annunciator's GUI (#403), client to server: the annunciator's
 * position and the {@link FireAlarmPanelConfigAction} ordinal. It names the annunciator, not the
 * panel, since the panel may be far beyond the player's reach; the server finds the panel through
 * the annunciator's own link.
 *
 * @since 2026.12
 */
public class AnnunciatorKeyPacket implements IMessage {

  private BlockPos pos;
  private int actionOrdinal;

  public AnnunciatorKeyPacket() {
  }

  public AnnunciatorKeyPacket(BlockPos pos, FireAlarmPanelConfigAction action) {
    this.pos = pos;
    this.actionOrdinal = action.ordinal();
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    this.pos = BlockPos.fromLong(buf.readLong());
    this.actionOrdinal = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(this.pos.toLong());
    buf.writeInt(this.actionOrdinal);
  }

  public BlockPos getPos() {
    return pos;
  }

  public int getActionOrdinal() {
    return actionOrdinal;
  }
}
