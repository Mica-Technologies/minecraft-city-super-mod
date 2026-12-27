package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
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

/**
 * Server side of {@link AnnunciatorKeyPacket}: checks the player can reach the annunciator, finds
 * its panel through the annunciator's link, and does what the same key on the panel does
 * ({@link FireAlarmPanelConfigPacketHandler#apply}). Only the annunciator's own keys are accepted:
 * ACK, SILENCE, RESOUND, RESET and DRILL; the panel's voice message and audio settings stay at the
 * panel. The panel must already be loaded: a packet never loads a chunk.
 *
 * @since 2026.12
 */
public class AnnunciatorKeyPacketHandler extends
    CsmBlockPacketHandler<AnnunciatorKeyPacket, TileEntityFireAlarmSensor> {

  public AnnunciatorKeyPacketHandler() {
    super(TileEntityFireAlarmSensor.class);
  }

  /** Anyone at the annunciator may work its keys. */
  @Override
  protected boolean mayApply(EntityPlayerMP player, AnnunciatorKeyPacket message) {
    return CsmPacketUtils.canPlayerReach(player, message.getPos());
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityFireAlarmSensor annunciator,
      AnnunciatorKeyPacket message) {
    FireAlarmPanelConfigAction action = keyAction(message.getActionOrdinal());
    World world = player.world;
    BlockPos pos = message.getPos();
    IBlockState state = world.getBlockState(pos);
    if (action == null || !(state.getBlock() instanceof BlockRemoteAnnunciator)) {
      return;
    }
    BlockPos panelPos = annunciator.getLinkedPanelPos(world);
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
  }

  /** The action for a wire ordinal, or {@code null} if it is not one of the annunciator's keys. */
  static FireAlarmPanelConfigAction keyAction(int ordinal) {
    FireAlarmPanelConfigAction action =
        CsmPacketUtils.enumAt(FireAlarmPanelConfigAction.values(), ordinal);
    if (action == null) {
      return null;
    }
    switch (action) {
      case ACKNOWLEDGE:
      case AUDIBLE_SILENCE:
      case RESOUND:
      case RESET_PANEL:
      case DRILL:
        return action;
      default:
        return null;
    }
  }
}
