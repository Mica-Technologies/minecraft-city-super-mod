package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link RrfbConfigPacket}. Validates the tile entity and the action
 * ordinal, then applies the change to the beacon.
 */
public class RrfbConfigPacketHandler
    extends CsmBlockPacketHandler<RrfbConfigPacket, TileEntityRrfb> {

  public RrfbConfigPacketHandler() {
    super(TileEntityRrfb.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityRrfb rrfb,
      RrfbConfigPacket packet) {
    RrfbConfigAction action = packet.getAction(RrfbConfigAction.values());
    if (action == null) {
      return;
    }
    switch (action) {
      case CYCLE_HOUSING_COLOR:
        rrfb.getNextHousingColor();
        break;
      case TOGGLE_DOUBLE_SIDED:
        rrfb.toggleDoubleSided();
        break;
    }
  }
}
