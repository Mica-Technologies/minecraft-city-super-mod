package com.micatechnologies.minecraft.csm.furniture.market.pawn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Free water does not make a bottle worth a brewed potion. */
class PawnPotionPriceTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  @Test
  void onlyAPotionWithAnEffectIsPricedAsOne() {
    assertEquals("minecraft:glass_bottle@0", PawnValuation.pricedAs(
        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.WATER)));
    assertEquals("minecraft:glass_bottle@0", PawnValuation.pricedAs(
        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.AWKWARD)));
    assertEquals("minecraft:potion@0", PawnValuation.pricedAs(
        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.HEALING)));
    assertEquals("minecraft:apple@0", PawnValuation.pricedAs(new ItemStack(Items.APPLE)));
  }
}
