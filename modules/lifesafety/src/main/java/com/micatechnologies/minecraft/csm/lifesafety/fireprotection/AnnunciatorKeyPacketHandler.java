package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmPanelConfigAction;
import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmPanelConfigPacketHandler;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmControlPanel;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmSensor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Server side of {@link AnnunciatorKeyPacket}: checks the player can reach the annunciator, finds
 * its panel through the annunciator's link, and does what the same key on the panel does
 * ({@link FireAlarmPanelConfigPacketHandler#apply}). Only the annunciator's own keys are accepted:
 * ACK, SILENCE, RESOUND, RESET and DRILL; the panel's voice message and audio settings stay at the
 * panel. The panel must already be loaded: a packet never loads a chunk.
 *
 * @since 2026.12
 */
public class AnnunciatorKeyPacketHandler implements
    IMessageHandler<AnnunciatorKeyPacket, IMessage> {

  @Override
  public IMessage onMessage(AnnunciatorKeyPacket message, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> {
      BlockPos pos = message.getPos();
      if (!CsmPacketUtils.canPlayerReach(player, pos)) {
        return;
      }
      FireAlarmPanelConfigAction action = keyAction(message.getActionOrdinal());
      if (action == null) {
        return;
      }
      World world = player.world;
      IBlockState state = world.getBlockState(pos);
      if (!(state.getBlock() instanceof BlockRemoteAnnunciator)) {
        return;
      }
      TileEntity te = world.getTileEntity(pos);
      BlockPos panelPos = te instanceof TileEntityFireAlarmSensor
          ? ((TileEntityFireAlarmSensor) te).getLinkedPanelPos(world) : null;
      if (panelPos == null || !world.isBlockLoaded(panelPos)) {
        return;
      }
      TileEntity panelTe = world.getTileEntity(panelPos);
      if (!(panelTe instanceof TileEntityFireAlarmControlPanel)) {
        return;
      }
      TileEntityFireAlarmControlPanel panel = (TileEntityFireAlarmControlPanel) panelTe;
      FireAlarmPanelConfigPacketHandler.apply(panel, action, 0);
      panel.syncServerToClient(world);
      // Show the result at once rather than at the annunciator's next look
      ((BlockRemoteAnnunciator) state.getBlock()).look(world, pos, state);
    });
    return null;
  }

  /** The action for a wire ordinal, or {@code null} if it is not one of the annunciator's keys. */
  static FireAlarmPanelConfigAction keyAction(int ordinal) {
    FireAlarmPanelConfigAction[] all = FireAlarmPanelConfigAction.values();
    if (ordinal < 0 || ordinal >= all.length) {
      return null;
    }
    switch (all[ordinal]) {
      case ACKNOWLEDGE:
      case AUDIBLE_SILENCE:
      case RESOUND:
      case RESET_PANEL:
      case DRILL:
        return all[ordinal];
      default:
        return null;
    }
  }
}
