package com.micatechnologies.minecraft.csm.tts;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

public class TileEntityRedstoneTTSUpdatePacket extends CsmBlockPacket {

  private String ttsString;
  private String ttsVoice;

  public TileEntityRedstoneTTSUpdatePacket() {
    // Required by Forge
  }

  public TileEntityRedstoneTTSUpdatePacket(BlockPos pos, String ttsString, String ttsVoice) {
    super(pos);
    this.ttsString = ttsString;
    this.ttsVoice = ttsVoice;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.ttsString =
        CsmPacketUtils.readBoundedString(buf, TileEntityRedstoneTTS.MAX_TEXT_BYTES);
    this.ttsVoice =
        CsmPacketUtils.readBoundedString(buf, TileEntityRedstoneTTS.MAX_VOICE_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    CsmPacketUtils.writeBoundedString(buf, this.ttsString, TileEntityRedstoneTTS.MAX_TEXT_BYTES);
    CsmPacketUtils.writeBoundedString(buf, this.ttsVoice, TileEntityRedstoneTTS.MAX_VOICE_BYTES);
  }

  public String getTtsString() {
    return ttsString;
  }

  public String getTtsVoice() {
    return ttsVoice;
  }
}
