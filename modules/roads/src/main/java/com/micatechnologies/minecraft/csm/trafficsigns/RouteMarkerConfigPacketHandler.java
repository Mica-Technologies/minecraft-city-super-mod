package com.micatechnologies.minecraft.csm.trafficsigns;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignShieldType;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link RouteMarkerConfigPacket}. Both values are clamped where they
 * land -- {@code fromOrdinal} falls back to the default marker and the tile entity trims the
 * route number -- so a crafted packet can only ever produce a legal marker.
 *
 * @version 1.0
 * @since 2026.9.20
 */
public class RouteMarkerConfigPacketHandler
    extends CsmBlockPacketHandler<RouteMarkerConfigPacket, TileEntityDynamicRouteMarkerSign> {

  public RouteMarkerConfigPacketHandler() {
    super(TileEntityDynamicRouteMarkerSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityDynamicRouteMarkerSign sign,
      RouteMarkerConfigPacket packet) {
    sign.configure(GuideSignShieldType.fromOrdinal(packet.getShieldOrdinal()),
        packet.getRouteNumber());
  }
}
