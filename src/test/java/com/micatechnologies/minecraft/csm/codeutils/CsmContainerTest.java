package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Where a block's screen puts the player's slots, and what a shift-click moves. */
class CsmContainerTest {

  private static final int BOX = 2;

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  /** Two slots over the player's inventory. */
  private static final class Box extends CsmContainer {

    final InventoryBasic box = new InventoryBasic("box", false, BOX);
    final InventoryPlayer player = new InventoryPlayer(null);

    Box() {
      super(null);
      for (int i = 0; i < BOX; i++) {
        addSlotToContainer(new Slot(box, i, 8 + i * 18, 18));
      }
      addPlayerSlots(player, 8, 84);
    }
  }

  @Test
  void thePlayersSlotsFollowTheBlocksAsVanillaLaysThemOut() {
    Box c = new Box();
    assertEquals(BOX, c.getBlockSlots());
    assertEquals(BOX + 36, c.inventorySlots.size());
    Slot first = c.getSlot(BOX);
    assertEquals(9, first.getSlotIndex());
    assertEquals(8, first.xPos);
    assertEquals(84, first.yPos);
    Slot hotbar = c.getSlot(BOX + 27);
    assertEquals(0, hotbar.getSlotIndex());
    assertEquals(142, hotbar.yPos);
    assertEquals(8 + 8 * 18, c.getSlot(BOX + 35).xPos);
  }

  @Test
  void aShiftClickInTheBlockFillsTheInventoryFromItsEnd() {
    Box c = new Box();
    c.box.setInventorySlotContents(1, new ItemStack(Items.STICK, 5));
    assertEquals(5, c.transferStackInSlot(null, 1).getCount());
    assertTrue(c.box.getStackInSlot(1).isEmpty());
    assertEquals(5, c.player.getStackInSlot(8).getCount());
  }

  @Test
  void aShiftClickInTheInventoryFillsTheBlockAndLeavesTheRest() {
    Box c = new Box();
    c.box.setInventorySlotContents(0, new ItemStack(Items.STICK, 60));
    c.box.setInventorySlotContents(1, new ItemStack(Items.BOAT));
    c.player.setInventorySlotContents(0, new ItemStack(Items.STICK, 10));
    int hotbar = BOX + 27;
    assertEquals(10, c.transferStackInSlot(null, hotbar).getCount());
    assertEquals(64, c.box.getStackInSlot(0).getCount());
    assertEquals(6, c.player.getStackInSlot(0).getCount());
    assertTrue(c.transferStackInSlot(null, hotbar).isEmpty());
  }
}
