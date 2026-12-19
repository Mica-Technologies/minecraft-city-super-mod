package com.micatechnologies.minecraft.csm.furniture.market;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The room a shop checks for before it takes a customer's money (#443). */
class InventoryRoomTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  private static List<ItemStack> slots(int size, ItemStack fill) {
    List<ItemStack> slots = new ArrayList<>();
    for (int i = 0; i < size; i++) {
      slots.add(fill.copy());
    }
    return slots;
  }

  @Test
  void aFullInventoryHasNoRoom() {
    List<ItemStack> full = slots(36, new ItemStack(Items.STICK, 64));
    assertEquals(0, InventoryRoom.roomFor(full, new ItemStack(Items.BOAT)));
    assertEquals(0, InventoryRoom.roomFor(full, new ItemStack(Items.STICK)));
  }

  @Test
  void oneFreeSlotTakesOneStack() {
    List<ItemStack> slots = slots(36, new ItemStack(Items.STICK, 64));
    slots.set(7, ItemStack.EMPTY);
    assertEquals(1, InventoryRoom.roomFor(slots, new ItemStack(Items.BOAT)));
    assertEquals(64, InventoryRoom.roomFor(slots, new ItemStack(Items.STICK)));
    assertEquals(16, InventoryRoom.roomFor(slots, new ItemStack(Items.SNOWBALL)));
  }

  @Test
  void partStacksOfTheSameItemCountAndOthersDoNot() {
    List<ItemStack> slots = slots(36, new ItemStack(Items.STICK, 64));
    slots.set(0, new ItemStack(Items.SNOWBALL, 10));
    slots.set(1, new ItemStack(Items.SNOWBALL, 16));
    slots.set(2, new ItemStack(Items.EGG, 3));
    assertEquals(6, InventoryRoom.roomFor(slots, new ItemStack(Items.SNOWBALL)));
  }

  @Test
  void theSameItemWithAnotherTagIsAnotherItem() {
    List<ItemStack> slots = slots(36, new ItemStack(Items.STICK, 64));
    ItemStack named = new ItemStack(Items.SNOWBALL, 4);
    named.setTagCompound(new NBTTagCompound());
    named.getTagCompound().setString("who", "someone");
    slots.set(0, named);
    assertEquals(0, InventoryRoom.roomFor(slots, new ItemStack(Items.SNOWBALL)));
    assertEquals(12, InventoryRoom.roomFor(slots, named));
  }

  @Test
  void anEmptyInventoryTakesThirtySixStacks() {
    List<ItemStack> empty = slots(36, ItemStack.EMPTY);
    assertEquals(36, InventoryRoom.roomFor(empty, new ItemStack(Items.BOAT)));
    assertEquals(36 * 64, InventoryRoom.roomFor(empty, new ItemStack(Items.STICK)));
    assertEquals(0, InventoryRoom.roomFor(empty, ItemStack.EMPTY));
  }
}
