package com.micatechnologies.minecraft.csm.furniture.residential;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Freezing gives one ice and one empty container back for each container of water. */
class TileEntityResidentialFreezerTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  private static boolean freeze(ItemStackHandler items) {
    return TileEntityResidentialFreezer.freezeOne(items, 0, new ItemStack(Blocks.PACKED_ICE),
        new ItemStack(Items.BUCKET));
  }

  private static int count(ItemStackHandler items, Item item) {
    int n = 0;
    for (int i = 0; i < items.getSlots(); i++) {
      if (items.getStackInSlot(i).getItem() == item) {
        n += items.getStackInSlot(i).getCount();
      }
    }
    return n;
  }

  @Test
  void oneBucketTurnsToIceWhereItIs() {
    ItemStackHandler items = new ItemStackHandler(2);
    items.setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
    assertTrue(freeze(items));
    assertEquals(Item.getItemFromBlock(Blocks.PACKED_ICE), items.getStackInSlot(0).getItem());
    assertEquals(1, count(items, Items.BUCKET));
  }

  @Test
  void waitsWithNoRoomForTheBucket() {
    ItemStackHandler items = new ItemStackHandler(1);
    items.setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
    assertFalse(freeze(items));
    assertEquals(Items.WATER_BUCKET, items.getStackInSlot(0).getItem());
  }

  @Test
  void aStackFreezesOneAtATimeAndLosesNothing() {
    ItemStackHandler items = new ItemStackHandler(3);
    items.setStackInSlot(0, new ItemStack(Items.WATER_BUCKET, 3));
    for (int i = 0; i < 3; i++) {
      assertTrue(freeze(items));
      assertEquals(2 - i, count(items, Items.WATER_BUCKET));
    }
    assertEquals(3, count(items, Item.getItemFromBlock(Blocks.PACKED_ICE)));
    assertEquals(3, count(items, Items.BUCKET));
  }

  @Test
  void aStackWaitsUntilBothFit() {
    ItemStackHandler items = new ItemStackHandler(2);
    items.setStackInSlot(0, new ItemStack(Items.WATER_BUCKET, 3));
    assertFalse(freeze(items));
    assertEquals(3, items.getStackInSlot(0).getCount());
    assertTrue(items.getStackInSlot(1).isEmpty());
  }
}
