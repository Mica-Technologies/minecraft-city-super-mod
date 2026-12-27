package com.micatechnologies.minecraft.csm.codeutils.economy;

import java.util.function.Consumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * Emeralds as CSM's fallback currency, when SUM's economy ({@link CsmSumEconomy}) is not there:
 * counting, taking and giving the loose emeralds in a player's main inventory. Server side only.
 *
 * @since 2026.10
 */
public final class CsmEmeralds {

  private CsmEmeralds() {
  }

  /** The emeralds in the player's main inventory. */
  public static int count(EntityPlayer player) {
    int count = 0;
    for (ItemStack stack : player.inventory.mainInventory) {
      if (stack.getItem() == Items.EMERALD) {
        count += stack.getCount();
      }
    }
    return count;
  }

  /**
   * Takes {@code count} emeralds from the player's main inventory, all or none.
   *
   * @return whether they were taken
   */
  public static boolean take(EntityPlayer player, int count) {
    if (count <= 0) {
      return true;
    }
    if (count(player) < count) {
      return false;
    }
    int left = count;
    for (ItemStack stack : player.inventory.mainInventory) {
      if (left <= 0) {
        break;
      }
      if (stack.getItem() == Items.EMERALD) {
        int take = Math.min(left, stack.getCount());
        stack.shrink(take);
        left -= take;
      }
    }
    player.inventory.markDirty();
    return true;
  }

  /** Up to this many (a player's whole inventory) are handed out loose, more in blocks. */
  private static final int MAX_LOOSE = 36 * 64;

  /** The emeralds in one emerald block. */
  private static final int PER_BLOCK = 9;

  /** The most stacks one {@link #give} hands over. */
  private static final int MAX_STACKS_PER_GIVE = 256;

  /**
   * The most emeralds a till or a meter holds: what one {@link #give} hands over in blocks, so
   * breaking a full one drops no more stacks than that either. Saved counts are held to it when
   * they are read.
   */
  public static final long MAX_HELD = (long) MAX_STACKS_PER_GIVE * 64 * PER_BLOCK;

  /** A saved or added-up count, held to what a till may hold. */
  public static long clampHeld(long count) {
    return Math.max(0, Math.min(MAX_HELD, count));
  }

  /**
   * How {@code count} emeralds are handed out: loose stacks for an ordinary amount, blocks and a
   * loose remainder for a large one.
   *
   * @param count the emeralds
   *
   * @return {whole emerald blocks, loose emeralds}
   */
  static long[] split(long count) {
    if (count <= MAX_LOOSE) {
      return new long[]{0, Math.max(0, count)};
    }
    return new long[]{count / PER_BLOCK, count % PER_BLOCK};
  }

  /**
   * {@code count} emeralds as stacks, in blocks when there are many, at most {@link #MAX_HELD}.
   *
   * @param count  the emeralds
   * @param action what takes each stack
   */
  public static void forEachStack(long count, Consumer<ItemStack> action) {
    long[] split = split(clampHeld(count));
    for (long left = split[0]; left > 0; left -= 64) {
      action.accept(new ItemStack(Blocks.EMERALD_BLOCK, (int) Math.min(64, left)));
    }
    for (long left = split[1]; left > 0; left -= 64) {
      action.accept(new ItemStack(Items.EMERALD, (int) Math.min(64, left)));
    }
  }

  /**
   * How many of {@code count} emeralds one {@link #give} hands over: all of them, unless they
   * would take more than its limit of stacks.
   */
  static long deliverable(long count) {
    return Math.max(0, Math.min(MAX_HELD, count));
  }

  /**
   * Gives emeralds, dropping what does not fit; a large amount comes as emerald blocks.
   *
   * @param player the player
   * @param count  the emeralds
   *
   * @return how many were not handed over, because they would take more stacks than one call
   *     gives; the caller keeps them
   */
  public static long give(EntityPlayer player, long count) {
    long now = deliverable(count);
    forEachStack(now, stack -> {
      if (!player.inventory.addItemStackToInventory(stack)) {
        player.dropItem(stack, false);
      }
    });
    player.inventory.markDirty();
    return Math.max(0, count) - now;
  }

  /** "1 emerald", "5 emeralds". */
  public static String format(long count) {
    return count + (count == 1 ? " emerald" : " emeralds");
  }
}
