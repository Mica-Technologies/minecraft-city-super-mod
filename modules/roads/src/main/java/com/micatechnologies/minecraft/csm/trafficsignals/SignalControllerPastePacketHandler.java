package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Server-side handler for {@link SignalControllerPastePacket}. Gated like the single-value handler,
 * whose range checks it shares.
 *
 * @since 2026.12
 */
public class SignalControllerPastePacketHandler implements
    IMessageHandler<SignalControllerPastePacket, IMessage> {

  @Override
  public IMessage onMessage(SignalControllerPastePacket message, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> {
      if (!CsmPacketUtils.mayEdit(player, message.getPos())
          || !CsmPacketUtils.isOperatorOrCreative(player)) {
        return;
      }
      TileEntity te = player.world.getTileEntity(message.getPos());
      if (te instanceof TileEntityTrafficSignalController) {
        TileEntityTrafficSignalController controller = (TileEntityTrafficSignalController) te;
        paste(controller, message.getSettings());
        controller.syncServerToClient(player.world);
      }
    });
    return null;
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
