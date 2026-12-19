package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.signage.AdBoardKind;
import com.micatechnologies.minecraft.csm.signage.BlockAdBoard;
import com.micatechnologies.minecraft.csm.signage.flag.BlockHangingFlag;
import com.micatechnologies.minecraft.csm.signage.flag.ItemFlagRowHanger;
import net.minecraft.block.Block;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for advertising: street ad kiosks, wall poster boards, billboards and the ad panel
 * set into a bus shelter.
 *
 * @version 1.0
 */
@CsmTab.Load(order = 18)
public class CsmTabSignage extends CsmTab {

  /**
   * Gets the ID (unique identifier) of the tab.
   *
   * @return the ID of the tab
   *
   * @since 1.0
   */
  @Override
  public String getTabId() {
    return "tabsignage";
  }

  /**
   * Gets the block to use as the icon of the tab.
   *
   * @return the block to use as the icon of the tab
   *
   * @since 1.0
   */
  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock(AdBoardKind.WALL_POSTER.getRegistryName());
  }

  /**
   * Gets a boolean indicating if the tab is searchable (has its own search bar).
   *
   * @return {@code true} if the tab is searchable, otherwise {@code false}
   *
   * @since 1.0
   */
  @Override
  public boolean getTabSearchable() {
    return false;
  }

  /**
   * Gets a boolean indicating if the tab is hidden (not displayed in the inventory).
   *
   * @return {@code true} if the tab is hidden, otherwise {@code false}
   *
   * @since 1.0
   */
  @Override
  public boolean getTabHidden() {
    return false;
  }

  /**
   * Initializes all the elements belonging to the tab.
   *
   * @param fmlPreInitializationEvent the {@link FMLPreInitializationEvent} that is being processed
   *
   * @since 1.0
   */
  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    initTabBlock(new BlockAdBoard("ad_poster_board")); // Poster Board
    initTabBlock(new BlockAdBoard("ad_billboard")); // Billboard
    initTabBlock(new BlockAdBoard("ad_digital_billboard")); // Digital Billboard
    initTabBlock(new BlockAdBoard("ad_kiosk")); // Ad Kiosk
    initTabBlock(new BlockAdBoard("ad_kiosk_large")); // Large Ad Kiosk
    initTabBlock(new BlockAdBoard("ad_shelter_panel")); // Bus Shelter Ad Panel
    initTabBlock(new BlockHangingFlag("hanging_flag_large", true)); // Large Hanging Flag
    initTabBlock(new BlockHangingFlag("hanging_flag_small", false)); // Small Hanging Flag
    initTabItem(new ItemFlagRowHanger()); // Flag Row Hanger
  }
}
