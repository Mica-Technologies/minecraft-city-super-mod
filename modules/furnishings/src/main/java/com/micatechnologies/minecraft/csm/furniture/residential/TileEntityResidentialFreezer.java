package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.ITickable;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

/**
 * A chest freezer's slots, which freeze water: a water bottle that has sat in a slot for
 * {@link #FREEZE_SECONDS} seconds becomes a block of ice, a water bucket packed ice (a bucket
 * is a whole source of water, a bottle a third of one), and the empty bottle or bucket goes
 * into another slot. While there is no room for it the water waits, unfrozen.
 *
 * <p>Checked once a second on the server. Each slot's time is saved with the block.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class TileEntityResidentialFreezer extends TileEntityResidentialStorage
    implements ITickable {

  /** How long water takes to freeze, in seconds. */
  public static final int FREEZE_SECONDS = 30;
  private static final String KEY_FROZEN = "f";

  private int[] seconds = new int[0];

  /** Constructs an empty one, as the game does before loading a saved one. */
  public TileEntityResidentialFreezer() {
    super(27);
  }

  /**
   * Constructs one with {@code slots} slots.
   *
   * @param slots how many slots
   */
  public TileEntityResidentialFreezer(int slots) {
    super(slots);
  }

  @Override
  public void update() {
    if (world == null || world.isRemote
        || (world.getTotalWorldTime() + AbstractTickableTileEntity.phaseOf(pos, 20)) % 20L != 0) {
      return;
    }
    ItemStackHandler items = getItems();
    if (seconds.length != items.getSlots()) {
      int[] resized = new int[items.getSlots()];
      System.arraycopy(seconds, 0, resized, 0, Math.min(seconds.length, resized.length));
      seconds = resized;
    }
    for (int s = 0; s < items.getSlots(); s++) {
      ItemStack stack = items.getStackInSlot(s);
      ItemStack product = frozen(stack);
      if (product.isEmpty()) {
        seconds[s] = 0;
        continue;
      }
      if (++seconds[s] < FREEZE_SECONDS) {
        continue;
      }
      ItemStack empty = new ItemStack(stack.getItem() == Items.WATER_BUCKET ? Items.BUCKET
          : Items.GLASS_BOTTLE);
      seconds[s] = freezeOne(items, s, product, empty) ? 0 : FREEZE_SECONDS;
    }
  }

  /**
   * Freezes one container in slot {@code slot}: on its own, the ice takes its place; from a
   * stack (another mod can make water containers stack), the ice goes into another slot and the
   * rest of the stack stays to freeze in its turn.
   *
   * @param items   the freezer's slots
   * @param slot    the slot
   * @param product the ice
   * @param empty   the empty container
   *
   * @return whether there was room; if not, nothing has changed
   */
  static boolean freezeOne(ItemStackHandler items, int slot, ItemStack product, ItemStack empty) {
    if (items.getStackInSlot(slot).getCount() <= 1) {
      if (!roomFor(items, slot, empty)) {
        return false;
      }
      items.setStackInSlot(slot, product);
      insertElsewhere(items, slot, empty);
      return true;
    }
    for (int e = 0; e < items.getSlots(); e++) {
      if (e == slot || !items.insertItem(e, empty, true).isEmpty()) {
        continue;
      }
      for (int p = 0; p < items.getSlots(); p++) {
        if (p != slot && p != e && items.insertItem(p, product, true).isEmpty()) {
          items.extractItem(slot, 1, false);
          items.insertItem(e, empty, false);
          items.insertItem(p, product, false);
          return true;
        }
      }
    }
    return false;
  }

  /** What {@code stack} freezes into, or empty if it does not freeze. */
  private static ItemStack frozen(ItemStack stack) {
    Item item = stack.getItem();
    if (item == Items.WATER_BUCKET) {
      return new ItemStack(Blocks.PACKED_ICE);
    }
    if (item == Items.POTIONITEM && PotionUtils.getPotionFromItem(stack) == PotionTypes.WATER) {
      return new ItemStack(Blocks.ICE);
    }
    return ItemStack.EMPTY;
  }

  /** Whether {@code empty} fits in a slot other than {@code except}. */
  private static boolean roomFor(ItemStackHandler items, int except, ItemStack empty) {
    for (int s = 0; s < items.getSlots(); s++) {
      if (s != except && items.insertItem(s, empty, true).isEmpty()) {
        return true;
      }
    }
    return false;
  }

  private static void insertElsewhere(ItemStackHandler items, int except, ItemStack empty) {
    ItemStack left = empty;
    for (int s = 0; s < items.getSlots() && !left.isEmpty(); s++) {
      if (s != except) {
        left = items.insertItem(s, left, false);
      }
    }
    if (!left.isEmpty()) {
      // roomFor said it fitted; this is only reached if the slots changed in between.
      ItemHandlerHelper.insertItemStacked(items, left, false);
    }
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    seconds = compound.getIntArray(KEY_FROZEN);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    super.writeNBT(compound);
    compound.setIntArray(KEY_FROZEN, seconds);
    return compound;
  }
}
