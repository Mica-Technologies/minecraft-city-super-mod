package com.micatechnologies.minecraft.csm.trafficsignals;

import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link SignalControllerPastePacket}. Gated like the single-value handler,
 * whose range checks it shares.
 *
 * @since 2026.12
 */
public class SignalControllerPastePacketHandler
    extends SignalControllerPacketHandler<SignalControllerPastePacket> {

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalController controller,
      SignalControllerPastePacket packet) {
    paste(controller, packet.getSettings());
    controller.syncServerToClient(player.world);
  }

  /** Applies pasted settings to a controller, which restarts at most once. */
  static void paste(TileEntityTrafficSignalController controller,
      List<SignalControllerPastePacket.Setting> settings) {
    controller.applyConfigBatch(() -> {
      for (SignalControllerPastePacket.Setting setting : settings) {
        // Setting a mode always restarts the controller, so the mode it is already in is skipped.
        boolean alreadySet = "mode".equals(setting.paramKey)
            && setting.value == controller.getModeOrdinal();
        // A paste copies settings; it never unlinks anything.
        if (!alreadySet && !"clearCircuit".equals(setting.paramKey)) {
          SignalControllerSetValuePacketHandler.applyValue(controller, setting.paramKey,
              setting.value);
        }
      }
    });
  }
}
