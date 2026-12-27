package com.micatechnologies.minecraft.csm.technology;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * Server → client packet that starts or stops a {@link SpeakerAmbientSound} for a single
 * speaker. The server fires this when a speaker enters or leaves a player's hearing range
 * with the ambient sound active. Carries the speaker position, the sound resource (for
 * start packets), and the hearing range used by the client to compute distance falloff.
 *
 * @author Mica Technologies
 * @since 2026.5
 */
public class SpeakerAmbientPacket extends CsmBlockPacket {

  private boolean start;
  private String soundResource;
  private float hearingRange;

  public SpeakerAmbientPacket() {
    // Required by Forge
  }

  private SpeakerAmbientPacket(BlockPos pos, boolean start, String soundResource,
      float hearingRange) {
    super(pos);
    this.start = start;
    this.soundResource = soundResource;
    this.hearingRange = hearingRange;
  }

  /** Convenience: build a "start playing this sound" packet. */
  public static SpeakerAmbientPacket start(BlockPos pos, String soundResource,
      float hearingRange) {
    return new SpeakerAmbientPacket(pos, true, soundResource == null ? "" : soundResource,
        hearingRange);
  }

  /** Convenience: build a "stop the sound at this speaker" packet. */
  public static SpeakerAmbientPacket stop(BlockPos pos) {
    return new SpeakerAmbientPacket(pos, false, "", 0f);
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.start = buf.readBoolean();
    this.soundResource = ByteBufUtils.readUTF8String(buf);
    this.hearingRange = buf.readFloat();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeBoolean(start);
    ByteBufUtils.writeUTF8String(buf, soundResource);
    buf.writeFloat(hearingRange);
  }

  public boolean isStart() {
    return start;
  }

  public String getSoundResource() {
    return soundResource;
  }

  public float getHearingRange() {
    return hearingRange;
  }
}
