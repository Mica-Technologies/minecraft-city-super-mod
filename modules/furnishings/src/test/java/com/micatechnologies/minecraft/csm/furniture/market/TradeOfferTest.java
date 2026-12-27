package com.micatechnologies.minecraft.csm.furniture.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** An offer is the same for the same goods and terms, and differs when any of them does. */
class TradeOfferTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  @Test
  void changesWithTheGoodsAndTheTerms() {
    String offer = TradeOffer.of(new ItemStack(Items.DIAMOND), true, 1, 2.5);
    assertEquals(offer, TradeOffer.of(new ItemStack(Items.DIAMOND), true, 1, 2.5));
    assertNotEquals(offer, TradeOffer.of(new ItemStack(Items.COAL), true, 1, 2.5));
    assertNotEquals(offer, TradeOffer.of(new ItemStack(Items.DIAMOND), true, 1, 3.5));
    assertNotEquals(offer, TradeOffer.of(new ItemStack(Items.DIAMOND), false, 1, 2.5));
    ItemStack named = new ItemStack(Items.DIAMOND);
    NBTTagCompound tag = new NBTTagCompound();
    tag.setString("x", "y");
    named.setTagCompound(tag);
    assertNotEquals(offer, TradeOffer.of(named, true, 1, 2.5));
  }
}
