package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Base of the handlers of the signal controller screens' packets. Only a player in reach who is an
 * operator or in creative mode may change a controller, the same players its block opens a screen
 * for.
 *
 * @since 2026.12
 */
abstract class SignalControllerPacketHandler<P extends CsmBlockPacket>
    extends CsmBlockPacketHandler<P, TileEntityTrafficSignalController> {

  SignalControllerPacketHandler() {
    super(TileEntityTrafficSignalController.class);
  }

  @Override
  protected boolean mayApply(EntityPlayerMP player, P packet) {
    return super.mayApply(player, packet) && CsmPacketUtils.isOperatorOrCreative(player);
  }
}
