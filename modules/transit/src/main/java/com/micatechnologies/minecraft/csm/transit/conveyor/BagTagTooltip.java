package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Shows a stack's destination tag ({@link BagTags}) in its tooltip, whatever the item. A stack
 * with no tag reads no NBT key and adds nothing.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class BagTagTooltip {

  @SubscribeEvent
  public void onTooltip(ItemTooltipEvent event) {
    String code = BagTags.of(event.getItemStack());
    if (!code.isEmpty()) {
      event.getToolTip().add(TextFormatting.GOLD + I18n.format("csm.conveyor.tag.tooltip", code));
    }
  }
}
