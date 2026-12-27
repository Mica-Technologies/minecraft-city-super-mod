package com.micatechnologies.minecraft.csm.transit;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Gives back what a one-click builder (the canopy tool, the full-size stop pole) took from the
 * rest of the inventory when the placement is called off.
 *
 * <p>Forge asks other mods about a placement only after the item has been used. If one refuses,
 * Forge takes the blocks away again but restores only the stack in the hand, so anything else the
 * builder used up would be lost. A builder therefore records what it took here; at the end of the
 * tick, when the answer is known, the materials go back if none of the blocks is standing.</p>
 *
 * <p>Server thread only.</p>
 *
 * @since 2026.12
 */
public final class PlacementRefunds {

  private static final class Taken {

    final EntityPlayer player;
    final World world;
    final Block block;
    final List<BlockPos> cells;
    final List<ItemStack> stacks;

    Taken(EntityPlayer player, World world, Block block, List<BlockPos> cells,
        List<ItemStack> stacks) {
      this.player = player;
      this.world = world;
      this.block = block;
      this.cells = cells;
      this.stacks = stacks;
    }

    /** Whether any of the blocks is there: a refused placement leaves none. */
    boolean stands() {
      for (BlockPos p : cells) {
        if (!world.isBlockLoaded(p) || world.getBlockState(p).getBlock() == block) {
          return true;
        }
      }
      return false;
    }
  }

  private static final List<Taken> PENDING = new ArrayList<>();

  private PlacementRefunds() {
  }

  /**
   * Records what a placement took, to be given back if the placement is called off.
   *
   * @param player the player building
   * @param world  the world, server side
   * @param block  the block the structure is known by
   * @param cells  where that block was placed
   * @param stacks what was taken, from {@link #take}
   */
  public static void record(EntityPlayer player, World world, Block block, List<BlockPos> cells,
      List<ItemStack> stacks) {
    if (!world.isRemote && !cells.isEmpty() && !stacks.isEmpty()) {
      PENDING.add(new Taken(player, world, block, cells, stacks));
    }
  }

  /**
   * Takes up to {@code n} items like {@code like} out of a player's inventory, off hand first.
   *
   * @param player the player
   * @param like   the item to take: not a stack of the inventory itself, which this may empty
   * @param n      how many
   *
   * @return the stacks taken
   */
  public static List<ItemStack> take(EntityPlayer player, ItemStack like, int n) {
    List<ItemStack> taken = new ArrayList<>();
    List<ItemStack> stacks = new ArrayList<>(player.inventory.offHandInventory);
    stacks.addAll(player.inventory.mainInventory);
    for (ItemStack s : stacks) {
      if (n <= 0) {
        break;
      }
      if (ItemStack.areItemsEqual(s, like)) {
        ItemStack part = s.splitStack(Math.min(n, s.getCount()));
        n -= part.getCount();
        taken.add(part);
      }
    }
    return taken;
  }

  /**
   * Puts a stack in a player's inventory, or at their feet when it is full.
   *
   * @param player the player
   * @param stack  the stack
   */
  private static void giveOrDrop(EntityPlayer player, ItemStack stack) {
    if (!player.inventory.addItemStackToInventory(stack)) {
      player.dropItem(stack, false);
    }
  }

  private static void settle() {
    if (PENDING.isEmpty()) {
      return;
    }
    List<Taken> due = new ArrayList<>(PENDING);
    PENDING.clear();
    for (Taken t : due) {
      if (!t.stands()) {
        for (ItemStack s : t.stacks) {
          giveOrDrop(t.player, s);
        }
      }
    }
  }

  /** Settles every placement of the tick at its end. */
  public static class Events {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
      if (event.phase == TickEvent.Phase.END) {
        settle();
      }
    }
  }
}
