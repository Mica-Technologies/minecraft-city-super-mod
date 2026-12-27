package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AdvancedPlanJson;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

/**
 * Server-side handler for {@link AdvancedSignalControllerPlanImportPacket}: loads the pasted plan
 * into the controller, under the same reach and op/creative checks as every other ADVANCED panel
 * edit, and tells the player what happened. A plan that does not parse changes nothing.
 *
 * @author Mica Technologies
 * @since 2026.11
 */
public class AdvancedSignalControllerPlanImportPacketHandler
    extends SignalControllerPacketHandler<AdvancedSignalControllerPlanImportPacket> {

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalController controller,
      AdvancedSignalControllerPlanImportPacket packet) {
    String json = packet.inflate();
    if (json == null) {
      tell(player, TextFormatting.RED, "Plan not loaded: the pasted plan was damaged or too "
          + "large.");
      return;
    }
    try {
      tell(player, TextFormatting.GREEN, controller.importAdvancedPlanJson(json));
    } catch (AdvancedPlanJson.PlanFormatException e) {
      tell(player, TextFormatting.RED, "Plan not loaded: " + e.getMessage());
    }
  }

  private static void tell(EntityPlayerMP player, TextFormatting color, String text) {
    TextComponentString msg = new TextComponentString(text);
    msg.getStyle().setColor(color);
    player.sendMessage(msg);
  }
}
