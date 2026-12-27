package com.micatechnologies.minecraft.csm.codeutils.economy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Handing out emeralds: every one is paid, and an absurd count never makes many stacks. */
class CsmEmeraldsTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  /** The emeralds a set of stacks is worth, a block counting nine. */
  private static long worth(List<ItemStack> stacks) {
    long worth = 0;
    for (ItemStack stack : stacks) {
      boolean block = stack.getItem() == Item.getItemFromBlock(Blocks.EMERALD_BLOCK);
      assertTrue(block || stack.getItem() == Items.EMERALD);
      assertTrue(stack.getCount() > 0 && stack.getCount() <= 64);
      worth += (long) stack.getCount() * (block ? 9 : 1);
    }
    return worth;
  }

  private static List<ItemStack> stacks(long count) {
    List<ItemStack> stacks = new ArrayList<>();
    CsmEmeralds.forEachStack(count, stacks::add);
    return stacks;
  }

  @Test
  void ordinaryAmountsComeLoose() {
    assertEquals(0, stacks(0).size());
    assertEquals(1, stacks(64).size());
    assertEquals(2, stacks(65).size());
    assertArrayEquals(new long[]{0, 2304}, CsmEmeralds.split(2304));
  }

  @Test
  void largeAmountsComeInBlocksAndNoneAreLost() {
    assertArrayEquals(new long[]{256, 1}, CsmEmeralds.split(2305));
    for (long count : new long[]{1, 63, 2304, 2305, 2313, 99_999, CsmEmeralds.MAX_HELD}) {
      assertEquals(count, worth(stacks(count)), "count " + count);
    }
  }

  @Test
  void savedCountsAreHeldToTheirRange() {
    assertEquals(0, CsmEmeralds.clampHeld(-5));
    assertEquals(7, CsmEmeralds.clampHeld(7));
    assertEquals(CsmEmeralds.MAX_HELD, CsmEmeralds.clampHeld(Long.MAX_VALUE));
    assertTrue(stacks(Long.MAX_VALUE).size() < 2_000);
    assertEquals(0, stacks(Long.MIN_VALUE).size());
  }

  @Test
  void oneHandOutIsBounded() {
    assertEquals(500, CsmEmeralds.deliverable(500));
    assertEquals(0, CsmEmeralds.deliverable(-1));
    long most = CsmEmeralds.deliverable(Long.MAX_VALUE);
    assertEquals(256L * 64 * 9, most);
    assertTrue(stacks(most).size() <= 257);
  }
}
