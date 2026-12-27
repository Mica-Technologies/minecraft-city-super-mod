package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Tells a player's client to open the street name editor for a US push button: sent by the
 * server when the Signal Configuration Tool, in its sign plate mode, has just moved the button
 * onto a street-name plate. The cycle happens on the server, and a screen with no container can
 * only be opened by the client, so the server says when. Carries the position alone; the editor
 * reads the current name from the client's copy of the tile entity.
 *
 * @since 2026.12
 */
public class PushButtonStreetNameEditPacket extends CsmBlockPacket {

  public PushButtonStreetNameEditPacket() {
  }

  public PushButtonStreetNameEditPacket(BlockPos pos) {
    super(pos);
  }
}
