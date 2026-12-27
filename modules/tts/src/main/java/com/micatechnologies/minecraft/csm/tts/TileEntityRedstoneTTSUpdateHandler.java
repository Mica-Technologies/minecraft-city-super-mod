package com.micatechnologies.minecraft.csm.tts;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

public class TileEntityRedstoneTTSUpdateHandler extends
    CsmBlockPacketHandler<TileEntityRedstoneTTSUpdatePacket, TileEntityRedstoneTTS> {

  public TileEntityRedstoneTTSUpdateHandler() {
    super(TileEntityRedstoneTTS.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityRedstoneTTS tts,
      TileEntityRedstoneTTSUpdatePacket packet) {
    tts.setTtsConfig(packet.getTtsString(), packet.getTtsVoice());
  }
}
