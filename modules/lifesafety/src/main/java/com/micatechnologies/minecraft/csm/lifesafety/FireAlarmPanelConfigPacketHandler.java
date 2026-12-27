package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Server-side handler for {@link FireAlarmPanelConfigPacket} messages. Dispatches the
 * requested configuration action to the target fire alarm control panel tile entity.
 *
 * @author Mica Technologies
 * @since 2026.4
 */

public class FireAlarmPanelConfigPacketHandler implements
    IMessageHandler<FireAlarmPanelConfigPacket, IMessage> {

  @Override
  public IMessage onMessage(FireAlarmPanelConfigPacket message, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> {
      if (!CsmPacketUtils.canPlayerReach(player, message.getPos())) {
        return;
      }
      World world = player.world;
      TileEntity te = world.getTileEntity(message.getPos());
      if (!(te instanceof TileEntityFireAlarmControlPanel)) {
        return;
      }

      int ordinal = message.getActionOrdinal();
      if (ordinal < 0 || ordinal >= FireAlarmPanelConfigAction.values().length) {
        return;
      }

      FireAlarmPanelConfigAction action = FireAlarmPanelConfigAction.values()[ordinal];
      // Anyone at the panel may work its keys (acknowledge, silence, reset, drill); its settings
      // take a player who may build there
      if (isSetting(action) && !CsmPacketUtils.mayEdit(player, message.getPos())) {
        return;
      }

      TileEntityFireAlarmControlPanel panel = (TileEntityFireAlarmControlPanel) te;
      apply(panel, action, message.getValue());
      panel.syncServerToClient(world);
    });
    return null;
  }

  /** Whether an action changes how the panel is set up rather than working the alarm. */
  static boolean isSetting(FireAlarmPanelConfigAction action) {
    return action == FireAlarmPanelConfigAction.CYCLE_VOICE_EVAC_SOUND
        || action == FireAlarmPanelConfigAction.SET_VOICE_EVAC_SOUND
        || action == FireAlarmPanelConfigAction.TOGGLE_GLITCHY;
  }

  /**
   * Does what a panel key does. The panel's own GUI and a remote annunciator's (#403) both come
   * here, so a key does the same whichever front it is pressed on.
   *
   * @param panel  the panel, on the server
   * @param action the key
   * @param value  the action's argument, where it takes one
   *
   * @since 2026.12
   */
  public static void apply(TileEntityFireAlarmControlPanel panel,
      FireAlarmPanelConfigAction action, int value) {
    switch (action) {
      case CYCLE_VOICE_EVAC_SOUND:
        panel.switchSound();
        break;
      case AUDIBLE_SILENCE:
        if (panel.getAlarmState()) {
          panel.setAudibleSilence(true);
        }
        break;
      case RESET_PANEL:
        panel.setAlarmState(false);
        break;
      case TOGGLE_GLITCHY:
        panel.toggleGlitchy();
        break;
      case SET_VOICE_EVAC_SOUND:
        panel.setSoundIndex(value);
        break;
      case ACKNOWLEDGE:
        panel.acknowledge();
        break;
      case DRILL:
        panel.startDrill();
        break;
      case RESOUND:
        panel.setAudibleSilence(false);
        break;
      default:
        break;
    }
  }
}
