package com.micatechnologies.minecraft.csm.novelties;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;

/**
 * Server-side handler for {@link ArcadeHighScorePacket}. Verifies the sender is actually standing at
 * the cabinet and that the game named is one the cabinet has installed, then records the score and
 * tells the player if it took the record.
 *
 * @author Mica Technologies
 * @since 2026.8
 */
public class ArcadeHighScoreHandler
    extends CsmBlockPacketHandler<ArcadeHighScorePacket, TileEntityArcadeCabinet> {

  public ArcadeHighScoreHandler() {
    super(TileEntityArcadeCabinet.class);
  }

  /** Playing builds nothing, so standing at the cabinet is enough. */
  @Override
  protected boolean mayApply(EntityPlayerMP player, ArcadeHighScorePacket message) {
    return CsmPacketUtils.canPlayerReach(player, message.getPos());
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityArcadeCabinet cabinet,
      ArcadeHighScorePacket message) {
    String gameId = message.getGameId();
    if (!ArcadeCatalog.isKnownGame(gameId)) {
      return;
    }
    if (cabinet.tryPostHighScore(gameId, message.getScore(), player.getName())) {
      player.sendStatusMessage(new TextComponentString(
          ArcadeCatalog.titleOf(gameId) + " - new cabinet record: " + message.getScore()), true);
    }
  }
}
