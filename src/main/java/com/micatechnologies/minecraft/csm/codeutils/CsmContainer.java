package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nonnull;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

/**
 * A block's slots over the player's inventory. It closes when the block goes or the player walks
 * away, and a shift-click moves a stack between the two.
 *
 * <p>A subclass adds the block's own slots first and then calls {@link #addPlayerSlots}.</p>
 *
 * @since 2026.12
 */
public abstract class CsmContainer extends Container {

  /** How far away the player may stand, squared: vanilla's 8 blocks. */
  private static final double REACH_SQ = 64.0;

  private final TileEntity tile;
  private int blockSlots;

  /**
   * Constructs the container.
   *
   * @param tile the block's tile entity
   */
  protected CsmContainer(TileEntity tile) {
    this.tile = tile;
  }

  /**
   * Adds the player's inventory, laid out as vanilla does: three rows of nine, and the hotbar
   * under them. Every slot added before this is the block's.
   *
   * @param inventory the player's inventory
   * @param x         where the first slot is on the screen
   * @param y         where the first slot is on the screen
   */
  protected final void addPlayerSlots(InventoryPlayer inventory, int x, int y) {
    blockSlots = inventorySlots.size();
    for (int row = 0; row < 3; row++) {
      for (int col = 0; col < 9; col++) {
        addSlotToContainer(new Slot(inventory, col + row * 9 + 9, x + col * 18, y + row * 18));
      }
    }
    for (int col = 0; col < 9; col++) {
      addSlotToContainer(new Slot(inventory, col, x + col * 18, y + 58));
    }
  }

  /** How many slots are the block's; the player's follow them. */
  protected final int getBlockSlots() {
    return blockSlots;
  }

  /** Whether the block is still there and in reach. Asked every tick on the server. */
  @Override
  public boolean canInteractWith(@Nonnull EntityPlayer player) {
    return !tile.isInvalid() && player.getDistanceSq(tile.getPos().getX() + 0.5,
        tile.getPos().getY() + 0.5, tile.getPos().getZ() + 0.5) <= REACH_SQ;
  }

  /**
   * Shift-click: out of the block into the inventory, or from the inventory into the block
   * ({@link #moveIn}).
   */
  @Override
  @Nonnull
  public ItemStack transferStackInSlot(@Nonnull EntityPlayer player, int index) {
    Slot slot = inventorySlots.get(index);
    if (slot == null || !slot.getHasStack()) {
      return ItemStack.EMPTY;
    }
    ItemStack stack = slot.getStack();
    ItemStack copy = stack.copy();
    boolean moved = index < blockSlots
        ? mergeItemStack(stack, blockSlots, inventorySlots.size(), true) : moveIn(stack);
    if (!moved) {
      return ItemStack.EMPTY;
    }
    if (stack.isEmpty()) {
      slot.putStack(ItemStack.EMPTY);
    } else {
      slot.onSlotChanged();
    }
    return copy;
  }

  /**
   * Moves what it can of a stack from the player's inventory into the block's slots, taking it
   * off {@code stack}: into any that accept it, unless overridden.
   *
   * @param stack the stack shift-clicked
   *
   * @return whether anything moved
   */
  protected boolean moveIn(ItemStack stack) {
    return mergeItemStack(stack, 0, blockSlots, false);
  }
}
