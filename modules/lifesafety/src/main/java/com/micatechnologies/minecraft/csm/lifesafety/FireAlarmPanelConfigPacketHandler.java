package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link FireAlarmPanelConfigPacket} messages. Dispatches the
 * requested configuration action to the target fire alarm control panel tile entity.
 *
 * @author Mica Technologies
 * @since 2026.4
 */

public class FireAlarmPanelConfigPacketHandler extends
    CsmBlockPacketHandler<FireAlarmPanelConfigPacket, TileEntityFireAlarmControlPanel> {

  public FireAlarmPanelConfigPacketHandler() {
    super(TileEntityFireAlarmControlPanel.class);
  }

  /**
   * Anyone at the panel may work its keys (acknowledge, silence, reset, drill); its settings take a
   * player who may build there.
   */
  @Override
  protected boolean mayApply(EntityPlayerMP player, FireAlarmPanelConfigPacket message) {
    FireAlarmPanelConfigAction action = message.getAction(FireAlarmPanelConfigAction.values());
    return isSetting(action) ? super.mayApply(player, message)
        : CsmPacketUtils.canPlayerReach(player, message.getPos());
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityFireAlarmControlPanel panel,
      FireAlarmPanelConfigPacket message) {
    FireAlarmPanelConfigAction action = message.getAction(FireAlarmPanelConfigAction.values());
    if (action != null) {
      apply(panel, action, message.getValue());
      panel.syncServerToClient(player.world);
    }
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
