package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link InRoadwayLightConfigPacket}.
 */
public class InRoadwayLightConfigPacketHandler
    extends CsmBlockPacketHandler<InRoadwayLightConfigPacket, TileEntityInRoadwayWarningLight> {

  public InRoadwayLightConfigPacketHandler() {
    super(TileEntityInRoadwayWarningLight.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityInRoadwayWarningLight light,
      InRoadwayLightConfigPacket packet) {
    InRoadwayLightConfigAction action = packet.getAction(InRoadwayLightConfigAction.values());
    if (action == null) {
      return;
    }
    switch (action) {
      case CYCLE_LINK_MODE:
        light.getNextLinkMode();
        break;
      case CYCLE_PATTERN:
        light.getNextPattern();
        break;
      default:
        break;
    }
  }
}
