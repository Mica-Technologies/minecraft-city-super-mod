package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

/**
 * What an intercom's screen sets: its four zones, whether a chime comes before each page, the
 * voice typed pages are read in, and whether it is locked to its owner. Immutable; the same
 * limits hold however it arrives (from a save, a packet or the screen).
 *
 * @since 2026.12
 */
public final class IntercomSettings {

  /** Zones on one intercom. */
  public static final int ZONES = 4;
  /** Every zone, as a mask. */
  public static final int ALL_ZONES = (1 << ZONES) - 1;
  /** The longest typed page, in characters. */
  public static final int MAX_PAGE = 200;
  private static final int MAX_VOICE = 40;

  public static final IntercomSettings DEFAULT = new IntercomSettings(
      new IntercomZone[]{IntercomZone.DEFAULT, IntercomZone.DEFAULT, IntercomZone.DEFAULT,
          IntercomZone.DEFAULT}, true, "", false);

  private final IntercomZone[] zones;
  private final boolean chime;
  private final String voice;
  private final boolean locked;

  private IntercomSettings(IntercomZone[] zones, boolean chime, String voice, boolean locked) {
    this.zones = zones;
    this.chime = chime;
    this.voice = clean(voice, MAX_VOICE);
    this.locked = locked;
  }

  public IntercomZone zone(int index) {
    return zones[index];
  }

  public boolean isChime() {
    return chime;
  }

  /** The voice typed pages are read in; blank for the default. */
  public String getVoice() {
    return voice;
  }

  public boolean isLocked() {
    return locked;
  }

  public IntercomSettings withZone(int index, IntercomZone zone) {
    IntercomZone[] copy = zones.clone();
    copy[index] = zone;
    return new IntercomSettings(copy, chime, voice, locked);
  }

  public IntercomSettings withChime(boolean to) {
    return new IntercomSettings(zones, to, voice, locked);
  }

  public IntercomSettings withVoice(String to) {
    return new IntercomSettings(zones, chime, to, locked);
  }

  public IntercomSettings withLocked(boolean to) {
    return new IntercomSettings(zones, chime, voice, to);
  }

  /** Text with formatting codes and control characters taken out, cut to length. */
  public static String clean(String raw, int max) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; raw != null && i < raw.length() && out.length() < max; i++) {
      char c = raw.charAt(i);
      if (c == '\u00a7') {
        i++;
      } else if (c >= ' ' && c != 127) {
        out.append(c);
      }
    }
    return out.toString().trim();
  }

  // --- saved ---------------------------------------------------------------------------------

  NBTTagCompound write(NBTTagCompound tag) {
    NBTTagList list = new NBTTagList();
    for (IntercomZone z : zones) {
      NBTTagCompound t = new NBTTagCompound();
      t.setString("n", z.getName());
      t.setByte("s", (byte) z.getSource().ordinal());
      t.setInteger("f", z.getFmHz());
      t.setInteger("r", z.getRadioHz());
      t.setByte("v", (byte) z.getVolume());
      list.appendTag(t);
    }
    tag.setTag("zn", list);
    tag.setBoolean("ch", chime);
    tag.setString("vo", voice);
    tag.setBoolean("lk", locked);
    return tag;
  }

  static IntercomSettings read(NBTTagCompound tag) {
    if (!tag.hasKey("zn")) {
      return DEFAULT;
    }
    NBTTagList list = tag.getTagList("zn", Constants.NBT.TAG_COMPOUND);
    IntercomZone[] zones = DEFAULT.zones.clone();
    for (int i = 0; i < ZONES && i < list.tagCount(); i++) {
      NBTTagCompound t = list.getCompoundTagAt(i);
      zones[i] = new IntercomZone(t.getString("n"), IntercomZone.Source.byOrdinal(t.getByte("s")),
          t.getInteger("f"), t.getInteger("r"), t.getByte("v"));
    }
    return new IntercomSettings(zones, tag.getBoolean("ch"), tag.getString("vo"),
        tag.getBoolean("lk"));
  }

  // --- sent ----------------------------------------------------------------------------------

  void write(ByteBuf buf) {
    for (IntercomZone z : zones) {
      writeString(buf, z.getName());
      buf.writeByte(z.getSource().ordinal());
      buf.writeInt(z.getFmHz());
      buf.writeInt(z.getRadioHz());
      buf.writeByte(z.getVolume());
    }
    buf.writeBoolean(chime);
    writeString(buf, voice);
    buf.writeBoolean(locked);
  }

  static IntercomSettings read(ByteBuf buf) {
    IntercomZone[] zones = new IntercomZone[ZONES];
    for (int i = 0; i < ZONES; i++) {
      zones[i] = new IntercomZone(readString(buf, IntercomZone.MAX_NAME),
          IntercomZone.Source.byOrdinal(buf.readUnsignedByte()), buf.readInt(), buf.readInt(),
          buf.readUnsignedByte());
    }
    return new IntercomSettings(zones, buf.readBoolean(), readString(buf, MAX_VOICE),
        buf.readBoolean());
  }

  /** Writes a string whose length in characters is already held to its limit. */
  static void writeString(ByteBuf buf, String s) {
    byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
    buf.writeInt(bytes.length);
    buf.writeBytes(bytes);
  }

  static String readString(ByteBuf buf, int maxChars) {
    return CsmPacketUtils.readBoundedString(buf, maxChars * 3);
  }
}
