package com.micatechnologies.minecraft.csm.furniture.market;

import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/**
 * Whether a customer has room for what they are about to buy. A shop asks before it takes the
 * money: a sale to a full inventory used to charge, say "bought" and leave the goods on the
 * ground at the customer's feet, where a full inventory cannot pick them up and they are gone in
 * five minutes.
 */
public final class InventoryRoom {

  private InventoryRoom() {
  }

  /**
   * Whether {@code count} of an item fits in a player's main inventory (the hotbar and the 27
   * slots above it; never the armour or the off hand).
   *
   * @param player the customer
   * @param item   the item, with its damage and tag; its count is ignored
   * @param count  how many
   *
   * @return whether all of them fit
   */
  public static boolean fits(EntityPlayer player, ItemStack item, int count) {
    return roomFor(player.inventory.mainInventory, item) >= count;
  }

  /**
   * How many of an item a set of slots can still take: a whole stack for each empty slot, and
   * the rest of each stack of the same item already there.
   *
   * @param slots the slots
   * @param item  the item, with its damage and tag; its count is ignored
   *
   * @return the room, capped at {@link Integer#MAX_VALUE}
   */
  public static int roomFor(List<ItemStack> slots, ItemStack item) {
    if (item.isEmpty()) {
      return 0;
    }
    int max = Math.max(1, item.getMaxStackSize());
    long room = 0;
    for (ItemStack there : slots) {
      if (there.isEmpty()) {
        room += max;
      } else if (max > 1 && there.getCount() < max && ItemStack.areItemsEqual(there, item)
          && ItemStack.areItemStackTagsEqual(there, item)) {
        room += max - there.getCount();
      }
    }
    return (int) Math.min(Integer.MAX_VALUE, room);
  }
}
