package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.math.BlockPos;

/**
 * Sent from client to server when a player pastes one signal controller's settings onto another:
 * every setting at once, so the controller restarts and syncs a single time. The settings have the
 * same names and ranges as in {@link SignalControllerSetValuePacket}, and are applied in the order
 * they were added.
 *
 * @since 2026.12
 */
public class SignalControllerPastePacket extends CsmBlockPacket {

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

  private final List<Setting> settings = new ArrayList<>();

  public SignalControllerPastePacket() {
  }

  public SignalControllerPastePacket(BlockPos pos) {
    super(pos);
  }

  /** Adds a setting to the paste, after those already added. */
  public void add(String paramKey, long value) {
    settings.add(new Setting(paramKey, value));
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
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
    super.toBytes(buf);
    buf.writeInt(settings.size());
    for (Setting setting : settings) {
      CsmPacketUtils.writeBoundedString(buf, setting.paramKey, MAX_KEY_BYTES);
      buf.writeLong(setting.value);
    }
  }

  List<Setting> getSettings() {
    return Collections.unmodifiableList(settings);
  }
}
