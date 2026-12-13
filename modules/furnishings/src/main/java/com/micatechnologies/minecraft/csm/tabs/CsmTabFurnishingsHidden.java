package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.furniture.market.opensign.BlockShopSign;
import com.micatechnologies.minecraft.csm.furniture.market.opensign.ShopSignKind;
import com.micatechnologies.minecraft.csm.furniture.market.opensign.ShopSignMount;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.furniture.outdoor.BlockBounceCastlePart;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockSwitchRelay;
import net.minecraft.block.Block;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The Furniture &amp; Novelties module's hidden tab: the blocks its other blocks place for
 * themselves, which no player places -- the relay a linked light switch puts beside the block it
 * powers.
 *
 * @version 1.0
 * @since 2026.9
 */
@CsmTab.Load(order = -7)
public class CsmTabFurnishingsHidden extends CsmTab {

  @Override
  public String getTabId() {
    return null;
  }

  @Override
  public Block getTabIcon() {
    return null;
  }

  @Override
  public boolean getTabSearchable() {
    return false;
  }

  @Override
  public boolean getTabHidden() {
    return true;
  }

  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    initTabBlock(new BlockSwitchRelay()); // Light Switch Relay
    initTabBlock(new BlockBounceCastlePart()); // Bounce Castle Part
    // The shop window signs' other mounts, placed by the standing sign (#423)
    initTabBlock(new BlockShopSign("open_sign_neon_red_blue_glass", ShopSignKind.LIT, ShopSignMount.GLASS, 10, new int[]{2, 6, 0, 14, 12, 1}));
    initTabBlock(new BlockShopSign("open_sign_neon_red_blue_wall", ShopSignKind.LIT, ShopSignMount.WALL, 10, new int[]{2, 5, 14, 14, 11, 16}));
    initTabBlock(new BlockShopSign("open_sign_neon_red_blue_hang", ShopSignKind.LIT, ShopSignMount.HANG, 10, new int[]{2, 7, 7, 14, 16, 9}));
    initTabBlock(new BlockShopSign("open_sign_neon_red_glass", ShopSignKind.LIT, ShopSignMount.GLASS, 10, new int[]{2, 6, 0, 14, 12, 1}));
    initTabBlock(new BlockShopSign("open_sign_neon_red_wall", ShopSignKind.LIT, ShopSignMount.WALL, 10, new int[]{2, 5, 14, 14, 11, 16}));
    initTabBlock(new BlockShopSign("open_sign_neon_red_hang", ShopSignKind.LIT, ShopSignMount.HANG, 10, new int[]{2, 7, 7, 14, 16, 9}));
    initTabBlock(new BlockShopSign("open_sign_neon_pink_blue_glass", ShopSignKind.LIT, ShopSignMount.GLASS, 10, new int[]{2, 6, 0, 14, 12, 1}));
    initTabBlock(new BlockShopSign("open_sign_neon_pink_blue_wall", ShopSignKind.LIT, ShopSignMount.WALL, 10, new int[]{2, 5, 14, 14, 11, 16}));
    initTabBlock(new BlockShopSign("open_sign_neon_pink_blue_hang", ShopSignKind.LIT, ShopSignMount.HANG, 10, new int[]{2, 7, 7, 14, 16, 9}));
    initTabBlock(new BlockShopSign("open_sign_neon_green_glass", ShopSignKind.LIT, ShopSignMount.GLASS, 10, new int[]{2, 6, 0, 14, 12, 1}));
    initTabBlock(new BlockShopSign("open_sign_neon_green_wall", ShopSignKind.LIT, ShopSignMount.WALL, 10, new int[]{2, 5, 14, 14, 11, 16}));
    initTabBlock(new BlockShopSign("open_sign_neon_green_hang", ShopSignKind.LIT, ShopSignMount.HANG, 10, new int[]{2, 7, 7, 14, 16, 9}));
    initTabBlock(new BlockShopSign("open_sign_led_glass", ShopSignKind.LIT, ShopSignMount.GLASS, 8, new int[]{2, 6, 0, 14, 12, 2}));
    initTabBlock(new BlockShopSign("open_sign_led_wall", ShopSignKind.LIT, ShopSignMount.WALL, 8, new int[]{2, 5, 14, 14, 11, 16}));
    initTabBlock(new BlockShopSign("open_sign_led_hang", ShopSignKind.LIT, ShopSignMount.HANG, 8, new int[]{2, 7, 7, 14, 16, 9}));
    initTabBlock(new BlockShopSign("open_sign_led_chase_glass", ShopSignKind.LIT, ShopSignMount.GLASS, 8, new int[]{2, 6, 0, 14, 12, 2}));
    initTabBlock(new BlockShopSign("open_sign_led_chase_wall", ShopSignKind.LIT, ShopSignMount.WALL, 8, new int[]{2, 5, 14, 14, 11, 16}));
    initTabBlock(new BlockShopSign("open_sign_led_chase_hang", ShopSignKind.LIT, ShopSignMount.HANG, 8, new int[]{2, 7, 7, 14, 16, 9}));
    initTabBlock(new BlockShopSign("open_closed_flip_sign_glass", ShopSignKind.FLIP, ShopSignMount.GLASS, 0, new int[]{4, 6, 0, 12, 13, 1}));
    initTabBlock(new BlockShopSign("open_closed_flip_sign_wall", ShopSignKind.FLIP, ShopSignMount.WALL, 0, new int[]{4, 6, 15, 12, 13, 16}));
    initTabBlock(new BlockShopSign("open_closed_flip_sign_hang", ShopSignKind.FLIP, ShopSignMount.HANG, 0, new int[]{4, 6, 7, 12, 16, 9}));
    initTabBlock(new BlockShopSign("open_closed_flip_sign_door", ShopSignKind.FLIP, ShopSignMount.DOOR, 0, new int[]{4, 6, 0, 12, 13, 1}));
    initTabBlock(new BlockShopSign("store_hours_card_glass", ShopSignKind.PRINTED, ShopSignMount.GLASS, 0, new int[]{5, 4, 0, 11, 15, 1}));
    initTabBlock(new BlockShopSign("store_hours_card_wall", ShopSignKind.PRINTED, ShopSignMount.WALL, 0, new int[]{5, 4, 15, 11, 15, 16}));
    initTabBlock(new BlockShopSign("store_hours_card_hang", ShopSignKind.PRINTED, ShopSignMount.HANG, 0, new int[]{5, 2, 7, 11, 16, 9}));
    initTabBlock(new BlockShopSign("store_hours_card_door", ShopSignKind.PRINTED, ShopSignMount.DOOR, 0, new int[]{5, 4, 0, 11, 15, 1}));
  }
}
