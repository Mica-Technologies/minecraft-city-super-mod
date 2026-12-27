package com.micatechnologies.minecraft.csm.tts;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

public class TileEntityRedstoneTTSUpdatePacket implements IMessage {

  private BlockPos pos;
  private String ttsString;
  private String ttsVoice;

  public TileEntityRedstoneTTSUpdatePacket() {
    // Required by Forge
  }

  public TileEntityRedstoneTTSUpdatePacket(BlockPos pos, String ttsString, String ttsVoice) {
    this.pos = pos;
    this.ttsString = ttsString;
    this.ttsVoice = ttsVoice;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    this.pos = BlockPos.fromLong(buf.readLong());
    this.ttsString =
        CsmPacketUtils.readBoundedString(buf, TileEntityRedstoneTTS.MAX_TEXT_BYTES);
    this.ttsVoice =
        CsmPacketUtils.readBoundedString(buf, TileEntityRedstoneTTS.MAX_VOICE_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(this.pos.toLong());
    CsmPacketUtils.writeBoundedString(buf, this.ttsString, TileEntityRedstoneTTS.MAX_TEXT_BYTES);
    CsmPacketUtils.writeBoundedString(buf, this.ttsVoice, TileEntityRedstoneTTS.MAX_VOICE_BYTES);
  }

  public BlockPos getPos() {
    return pos;
  }

  public String getTtsString() {
    return ttsString;
  }

  public String getTtsVoice() {
    return ttsVoice;
  }
}
