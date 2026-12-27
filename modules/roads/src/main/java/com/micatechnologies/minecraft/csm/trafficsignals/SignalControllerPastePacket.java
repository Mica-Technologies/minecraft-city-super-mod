package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * Sent from client to server when a player pastes one signal controller's settings onto another:
 * every setting at once, so the controller restarts and syncs a single time. The settings have the
 * same names and ranges as in {@link SignalControllerSetValuePacket}, and are applied in the order
 * they were added.
 *
 * @since 2026.12
 */
public class SignalControllerPastePacket implements IMessage {

  static final int MAX_SETTINGS = 64;
  static final int MAX_KEY_BYTES = 64;

  /** One pasted setting. */
  static final class Setting {

    final String paramKey;
    final long value;

    Setting(String paramKey, long value) {
      this.paramKey = paramKey;
      this.value = value;
    }
  }

  private BlockPos pos;
  private final List<Setting> settings = new ArrayList<>();

  public SignalControllerPastePacket() {
  }

  public SignalControllerPastePacket(BlockPos pos) {
    this.pos = pos;
  }

  /** Adds a setting to the paste, after those already added. */
  public void add(String paramKey, long value) {
    settings.add(new Setting(paramKey, value));
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    settings.clear();
    // The smallest setting is an empty name (its int length) and a long.
    int count = CsmPacketUtils.readBoundedCount(buf, MAX_SETTINGS, Integer.BYTES + Long.BYTES);
    for (int i = 0; i < count; i++) {
      String paramKey = CsmPacketUtils.readBoundedString(buf, MAX_KEY_BYTES);
      settings.add(new Setting(paramKey, buf.readLong()));
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeInt(settings.size());
    for (Setting setting : settings) {
      CsmPacketUtils.writeBoundedString(buf, setting.paramKey, MAX_KEY_BYTES);
      buf.writeLong(setting.value);
    }
  }

  public BlockPos getPos() {
    return pos;
  }

  List<Setting> getSettings() {
    return Collections.unmodifiableList(settings);
  }
}
