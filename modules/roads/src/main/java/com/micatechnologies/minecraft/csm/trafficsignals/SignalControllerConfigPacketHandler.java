package com.micatechnologies.minecraft.csm.trafficsignals;

import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for signal controller configuration packets: moves the requested setting on
 * to its next value ({@link SignalControllerConfigAction}).
 */
public class SignalControllerConfigPacketHandler
    extends SignalControllerPacketHandler<SignalControllerConfigPacket> {

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalController controller,
      SignalControllerConfigPacket packet) {
    SignalControllerConfigAction action = packet.getAction(SignalControllerConfigAction.values());
    if (action == null) {
      return;
    }
    action.step(controller, 0);
    // Force sync to client so the GUI sees updated values
    controller.syncServerToClient(player.world);
  }
}
