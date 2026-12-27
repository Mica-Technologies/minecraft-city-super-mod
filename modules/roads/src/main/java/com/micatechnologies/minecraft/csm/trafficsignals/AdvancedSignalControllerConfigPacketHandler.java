package com.micatechnologies.minecraft.csm.trafficsignals;

import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link AdvancedSignalControllerConfigPacket}. Applies the requested
 * ADVANCED-program edit to the controller tile entity, which validates, mutates the plan, and
 * re-syncs to clients.
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public class AdvancedSignalControllerConfigPacketHandler
    extends SignalControllerPacketHandler<AdvancedSignalControllerConfigPacket> {

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalController controller,
      AdvancedSignalControllerConfigPacket packet) {
    controller.applyAdvancedConfig(packet.getAction(), packet.getIndex(), packet.getValue(),
        packet.getSlot());
  }
}
