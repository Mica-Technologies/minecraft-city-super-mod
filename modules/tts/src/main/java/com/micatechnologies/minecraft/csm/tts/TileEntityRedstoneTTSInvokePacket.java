package com.micatechnologies.minecraft.csm.tts;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

public class TileEntityRedstoneTTSInvokePacket implements IMessage {

  private String ttsString;
  private String ttsVoice;

  public TileEntityRedstoneTTSInvokePacket() {
    // Required by Forge
  }

  public TileEntityRedstoneTTSInvokePacket(String ttsString, String ttsVoice) {
    this.ttsString = ttsString;
    this.ttsVoice = ttsVoice;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    this.ttsString =
        CsmPacketUtils.readBoundedString(buf, TileEntityRedstoneTTS.MAX_TEXT_BYTES);
    this.ttsVoice =
        CsmPacketUtils.readBoundedString(buf, TileEntityRedstoneTTS.MAX_VOICE_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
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
