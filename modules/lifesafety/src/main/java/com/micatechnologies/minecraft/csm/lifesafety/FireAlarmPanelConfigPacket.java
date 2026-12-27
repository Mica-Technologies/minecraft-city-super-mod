package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet that carries a fire alarm panel configuration action from client to server.
 * Encodes the target panel position, the {@link FireAlarmPanelConfigAction} ordinal, and an
 * optional integer value for the actions that need an argument (the voice evacuation message
 * index, for instance).
 *
 * @author Mica Technologies
 * @since 2026.4
 */

public class FireAlarmPanelConfigPacket extends CsmBlockActionPacket {

  private int value;

  public FireAlarmPanelConfigPacket() {
  }

  public FireAlarmPanelConfigPacket(BlockPos pos, int actionOrdinal) {
    this(pos, actionOrdinal, 0);
  }

  public FireAlarmPanelConfigPacket(BlockPos pos, int actionOrdinal, int value) {
    super(pos, actionOrdinal);
    this.value = value;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.value = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(this.value);
  }

  public int getValue() {
    return value;
  }
}
