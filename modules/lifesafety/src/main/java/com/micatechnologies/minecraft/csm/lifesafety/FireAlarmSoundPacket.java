package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * Network packet sent from server to client to start or stop a fire alarm voice evac sound that
 * follows the player. When starting, includes the sound resource name, hearing range, and all
 * linked speaker positions so the client can calculate distance-based volume locally.
 */
public class FireAlarmSoundPacket implements IMessage {

  /**
   * Most positions one packet carries. The client refuses a longer list, and a packet it refuses
   * closes the connection, so the sender keeps to it too.
   */
  static final int MAX_POSITIONS = 4096;

  private boolean start;
  private String channel;
  private String soundResource;
  private float hearingRange;
  private List<BlockPos> speakerPositions;
  private boolean glitchy;
  /**
   * An update rather than a start: the channel's positions change and nothing else does, so a
   * playing sound carries on and its strobes take the new list (#259).
   */
  private boolean update;

  public FireAlarmSoundPacket() {
    // Required by Forge
  }

  /**
   * Creates a stop packet for a specific channel.
   */
  public static FireAlarmSoundPacket stop(String channel) {
    FireAlarmSoundPacket pkt = new FireAlarmSoundPacket();
    pkt.start = false;
    pkt.channel = channel;
    pkt.soundResource = "";
    pkt.hearingRange = 0;
    pkt.speakerPositions = new ArrayList<>();
    return pkt;
  }

  /**
   * Creates a stop packet that stops all channels (empty channel = stop all).
   */
  public static FireAlarmSoundPacket stopAll() {
    return stop("");
  }

  /**
   * Creates a start packet with the given channel, sound, range, and speaker positions. Glitchy
   * mode defaults to false.
   */
  public static FireAlarmSoundPacket start(String channel, String soundResource,
      float hearingRange, List<BlockPos> speakerPositions) {
    return start(channel, soundResource, hearingRange, speakerPositions, false);
  }

  /**
   * Creates a start packet with the given channel, sound, range, speaker positions, and glitchy
   * flag.
   */
  public static FireAlarmSoundPacket start(String channel, String soundResource,
      float hearingRange, List<BlockPos> speakerPositions, boolean glitchy) {
    FireAlarmSoundPacket pkt = new FireAlarmSoundPacket();
    pkt.start = true;
    pkt.channel = channel;
    pkt.soundResource = soundResource;
    pkt.hearingRange = hearingRange;
    pkt.speakerPositions = speakerPositions;
    pkt.glitchy = glitchy;
    return pkt;
  }

  /**
   * Creates an update packet: new positions for a channel already playing on the client, without
   * restarting its sound. Sent when appliances come into or go out of loaded chunks mid-alarm.
   */
  public static FireAlarmSoundPacket update(String channel, List<BlockPos> speakerPositions) {
    FireAlarmSoundPacket pkt = start(channel, "", 0, speakerPositions, false);
    pkt.update = true;
    return pkt;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    start = buf.readBoolean();
    channel = CsmPacketUtils.readBoundedString(buf, 256);
    soundResource = CsmPacketUtils.readBoundedString(buf, 256);
    hearingRange = buf.readFloat();
    int count = CsmPacketUtils.readBoundedCount(buf, MAX_POSITIONS, 12);
    speakerPositions = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      speakerPositions.add(new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()));
    }
    glitchy = buf.readBoolean();
    update = buf.readBoolean();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeBoolean(start);
    byte[] channelBytes = channel.getBytes(StandardCharsets.UTF_8);
    buf.writeInt(channelBytes.length);
    buf.writeBytes(channelBytes);
    byte[] bytes = soundResource.getBytes(StandardCharsets.UTF_8);
    buf.writeInt(bytes.length);
    buf.writeBytes(bytes);
    buf.writeFloat(hearingRange);
    int count = Math.min(speakerPositions.size(), MAX_POSITIONS);
    buf.writeInt(count);
    for (BlockPos pos : speakerPositions.subList(0, count)) {
      buf.writeInt(pos.getX());
      buf.writeInt(pos.getY());
      buf.writeInt(pos.getZ());
    }
    buf.writeBoolean(glitchy);
    buf.writeBoolean(update);
  }

  public boolean isStart() {
    return start;
  }

  public String getChannel() {
    return channel;
  }

  public String getSoundResource() {
    return soundResource;
  }

  public float getHearingRange() {
    return hearingRange;
  }

  public List<BlockPos> getSpeakerPositions() {
    return speakerPositions;
  }

  public boolean isGlitchy() {
    return glitchy;
  }

  public boolean isUpdate() {
    return update;
  }
}
