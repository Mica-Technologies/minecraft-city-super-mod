package com.micatechnologies.minecraft.csm.furniture.market.shop;

import com.micatechnologies.minecraft.csm.codeutils.CsmContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmSlotItemHandler;
import javax.annotation.Nonnull;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/**
 * A shop's setup screen's slots: the template (the item it sells, slot 0), its 27 slots of stock
 * laid out as a three-row chest's, and the player's inventory below. Stock takes only the
 * template's item; the template slot holds one.
 *
 * <p>On the client the shop's slots are backed by stand-ins (the client is never sent the stock),
 * the stock stand-in refusing what the shop would. Only a shop's managers may keep it open
 * ({@link #canInteractWith}), checked again every tick.</p>
 *
 * @since 2026.10
 */
public class ContainerShopSetup extends CsmContainer {

  /** Where the panel to the right of the chest begins. */
  public static final int PANEL_X = 176;
  /** The template slot's position. */
  public static final int TEMPLATE_X = PANEL_X + 8;
  public static final int TEMPLATE_Y = 18;

  private final TileEntityShop shop;
  private final boolean server;

  /**
   * Constructs the container.
   *
   * @param playerInventory the player's inventory
   * @param shop            the shop
   * @param server          whether this is the server's container (the real slots)
   */
  public ContainerShopSetup(InventoryPlayer playerInventory, TileEntityShop shop,
      boolean server) {
    super(shop);
    this.shop = shop;
    this.server = server;
    IItemHandler template = server ? shop.getTemplateSlot() : new ItemStackHandler(1);
    IItemHandler stock = server ? shop.getItems() : new ItemStackHandler(TileEntityShop.STOCK_SLOTS) {
      @Override
      public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
        return shop.matches(stack);
      }
    };
    Runnable changed = server ? shop::markDirty : null;
    addSlotToContainer(new CsmSlotItemHandler(template, 0, TEMPLATE_X, TEMPLATE_Y, changed) {
      @Override
      public int getSlotStackLimit() {
        return 1;
      }

      @Override
      public int getItemStackLimit(@Nonnull ItemStack stack) {
        return 1;
      }
    });
    for (int r = 0; r < 3; r++) {
      for (int c = 0; c < 9; c++) {
        addSlotToContainer(new CsmSlotItemHandler(stock, c + r * 9, 8 + c * 18, 18 + r * 18,
            changed) {
          @Override
          public boolean isItemValid(@Nonnull ItemStack stack) {
            return shop.matches(stack);
          }
        });
      }
    }
    // Where a three-row chest puts the player's inventory.
    addPlayerSlots(playerInventory, 8, 84);
  }

  public TileEntityShop getShop() {
    return shop;
  }

  @Override
  public boolean canInteractWith(@Nonnull EntityPlayer player) {
    return super.canInteractWith(player)
        && (!server || ShopPermissions.mayManage(player, shop));
  }

  /** Into the template slot if it is empty, and otherwise into stock if it is what is sold. */
  @Override
  protected boolean moveIn(ItemStack stack) {
    boolean moved = !inventorySlots.get(0).getHasStack() && mergeItemStack(stack, 0, 1, false);
    if (!stack.isEmpty() && shop.matches(stack)) {
      moved |= mergeItemStack(stack, 1, getBlockSlots(), false);
    }
    return moved;
  }
}
