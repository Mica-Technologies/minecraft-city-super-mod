package com.micatechnologies.minecraft.csm.powergrid.services;

import com.micatechnologies.minecraft.csm.codeutils.CsmUnitGuard;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * What the pieces of several cells share when one is placed where it has no room: the tanks, the
 * pedestal column, the access hatches and the sidewalk doors.
 *
 * @since 2026.12
 */
public final class UnitPlacement {

  private UnitPlacement() {
  }

  /**
   * Takes a placed unit back when something is in its way: the block the item placed goes, a
   * survival player keeps the item, and the player is told where it was blocked. Called from
   * {@code onBlockPlacedBy}, before the item takes one from the stack: one more in that same stack
   * makes up for it. Handing the item to the inventory instead would replace the held stack, and
   * the one taken would come off the replaced copy.
   *
   * @param guard     the unit's guard, up while the placed block goes
   * @param placed    where the item placed its block
   * @param stack     the stack being placed from
   * @param blockedBy what is in the way
   * @param message   the translation key, given the position in the way
   */
  public static void refuse(CsmUnitGuard guard, World world, BlockPos placed,
      EntityLivingBase placer, ItemStack stack, BlockPos blockedBy, String message) {
    guard.run(() -> world.setBlockToAir(placed));
    if (placer instanceof EntityPlayer) {
      EntityPlayer player = (EntityPlayer) placer;
      if (!player.capabilities.isCreativeMode) {
        stack.grow(1);
        resend(player, stack);
      }
      player.sendStatusMessage(new TextComponentTranslation(message, blockedBy.getX(),
          blockedBy.getY(), blockedBy.getZ()), true);
    }
  }

  /**
   * Has the held stack sent to the player again: their client placed the unit and took one off,
   * while here the count ends where it began, which would not be sent.
   */
  private static void resend(EntityPlayer player, ItemStack stack) {
    Container container = player.openContainer;
    for (int i = 0; i < container.inventorySlots.size(); i++) {
      if (container.getSlot(i).getStack() == stack) {
        container.inventoryItemStacks.set(i, ItemStack.EMPTY);
      }
    }
  }
}
