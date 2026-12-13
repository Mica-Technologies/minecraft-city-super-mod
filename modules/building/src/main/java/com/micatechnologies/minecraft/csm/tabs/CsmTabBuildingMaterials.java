package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuGlazed;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuGroundface;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuSplitface;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuStandard;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockAutoSlidingDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockAutoSlidingDoorMulti;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockBuildingDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockDutchDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSaloonDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCarvedPanelling;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCathedralTympanum;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCathedralDoorArch;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCathedralDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCustomDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockDoorWorkshop;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockFoldingGrille;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockFoldingGrillePocket;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGarageDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSlatScreen;
import com.micatechnologies.minecraft.csm.buildingmaterials.ItemDoorCloser;
import com.micatechnologies.minecraft.csm.buildingmaterials.ItemDoorSwingTool;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGarageDoorControl;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGarageDoorHanger;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGarageDoorOpener;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGarageDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGlazing;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGlazingPane;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGlazingWindow;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetBlackMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetBlueMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCopperMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetGreenMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetIridescentMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetLightBlueMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetLimeMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetMagentaMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetOrangeMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetPinkMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetPurpleMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetRedMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetSilverMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetWhiteMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetYellowMetal;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockBrickTrim;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockBreezeBlock;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetBrickBrown;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetBrickBuff;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetBrickGrey;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetBrickRed;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetStuccoSmooth;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetStuccoSandfloat;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetStuccoKnockdown;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetSidingLap;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetSidingBoardbatten;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetSidingShingle;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetSidingVinyl;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCladdingCorrugated;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCladdingStandingseam;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCladdingInsulated;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCladdingComposite;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetStoneAshlar;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetStoneFieldstone;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetStoneCast;
import com.micatechnologies.minecraft.csm.buildingmaterials.plaques.BlockAddressPlaque;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.constructionsite.BlockSiteFence;
import net.minecraft.block.Block;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for building material blocks.
 *
 * @version 1.0
 */
@CsmTab.Load(order = 1)
public class CsmTabBuildingMaterials extends CsmTab {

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
   * Gets the ID (unique identifier) of the tab.
   *
   * @return the ID of the tab
   *
   * @since 1.0
   */
  @Override
  public String getTabId() {
    return "tabbuildingmaterials";
  }

  /**
   * Gets the block to use as the icon of the tab
   *
   * @return the block to use as the icon of the tab
   *
   * @since 1.0
   */
  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("silvermetal");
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
   * Initializes all the items belonging to the tab.
   *
   * @since 1.0
   */
  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    initTabBlock(BlockSetBlackMetal.class,
        fmlPreInitializationEvent); // Black Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetSilverMetal.class,
        fmlPreInitializationEvent); // Silver Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetWhiteMetal.class,
        fmlPreInitializationEvent); // White Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetGreenMetal.class,
        fmlPreInitializationEvent); // Green Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetBlueMetal.class,
        fmlPreInitializationEvent); // Blue Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetRedMetal.class,
        fmlPreInitializationEvent); // Red Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCopperMetal.class,
        fmlPreInitializationEvent); // Copper Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetLightBlueMetal.class,
        fmlPreInitializationEvent); // Light Blue Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetLimeMetal.class,
        fmlPreInitializationEvent); // Lime Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetMagentaMetal.class,
        fmlPreInitializationEvent); // Magenta Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetOrangeMetal.class,
        fmlPreInitializationEvent); // Orange Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetPinkMetal.class,
        fmlPreInitializationEvent); // Pink Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetPurpleMetal.class,
        fmlPreInitializationEvent); // Purple Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetYellowMetal.class,
        fmlPreInitializationEvent); // Yellow Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetIridescentMetal.class,
        fmlPreInitializationEvent); // Iridescent Metal Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCmuStandard.class,
        fmlPreInitializationEvent); // Concrete Block Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCmuSplitface.class,
        fmlPreInitializationEvent); // Split-Face Block Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCmuGroundface.class,
        fmlPreInitializationEvent); // Ground-Face Block Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCmuGlazed.class,
        fmlPreInitializationEvent); // Glazed Block Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetBrickRed.class,
        fmlPreInitializationEvent); // Red Brick Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockBrickTrim("brick_red_soldier")); // Red Brick (Soldier Course)
    initTabBlock(new BlockBrickTrim("brick_red_header")); // Red Brick (Header Course)
    initTabBlock(new BlockBrickTrim("brick_red_weep")); // Red Brick (Weep Holes)
    initTabBlock(BlockSetBrickBrown.class,
        fmlPreInitializationEvent); // Brown Brick Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockBrickTrim("brick_brown_soldier")); // Brown Brick (Soldier Course)
    initTabBlock(new BlockBrickTrim("brick_brown_header")); // Brown Brick (Header Course)
    initTabBlock(new BlockBrickTrim("brick_brown_weep")); // Brown Brick (Weep Holes)
    initTabBlock(BlockSetBrickBuff.class,
        fmlPreInitializationEvent); // Buff Brick Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockBrickTrim("brick_buff_soldier")); // Buff Brick (Soldier Course)
    initTabBlock(new BlockBrickTrim("brick_buff_header")); // Buff Brick (Header Course)
    initTabBlock(new BlockBrickTrim("brick_buff_weep")); // Buff Brick (Weep Holes)
    initTabBlock(BlockSetBrickGrey.class,
        fmlPreInitializationEvent); // Grey Brick Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockBrickTrim("brick_grey_soldier")); // Grey Brick (Soldier Course)
    initTabBlock(new BlockBrickTrim("brick_grey_header")); // Grey Brick (Header Course)
    initTabBlock(new BlockBrickTrim("brick_grey_weep")); // Grey Brick (Weep Holes)
    initTabBlock(BlockSetStuccoSmooth.class,
        fmlPreInitializationEvent); // Smooth Stucco Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetStuccoSandfloat.class,
        fmlPreInitializationEvent); // Sand Float Stucco Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetStuccoKnockdown.class,
        fmlPreInitializationEvent); // Knockdown Stucco Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetSidingLap.class,
        fmlPreInitializationEvent); // Fiber Cement Lap Siding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetSidingBoardbatten.class,
        fmlPreInitializationEvent); // Board and Batten Siding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetSidingShingle.class,
        fmlPreInitializationEvent); // Cedar Shingle Siding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetSidingVinyl.class,
        fmlPreInitializationEvent); // Vinyl Siding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCladdingCorrugated.class,
        fmlPreInitializationEvent); // Corrugated Steel Cladding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCladdingStandingseam.class,
        fmlPreInitializationEvent); // Standing Seam Cladding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCladdingInsulated.class,
        fmlPreInitializationEvent); // Insulated Panel Cladding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetCladdingComposite.class,
        fmlPreInitializationEvent); // Composite Panel Cladding Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetStoneAshlar.class,
        fmlPreInitializationEvent); // Ashlar Stone Veneer Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetStoneFieldstone.class,
        fmlPreInitializationEvent); // Fieldstone Veneer Set (Block, Fence, Slab, Stairs)
    initTabBlock(BlockSetStoneCast.class,
        fmlPreInitializationEvent); // Cast Stone Veneer Set (Block, Fence, Slab, Stairs)

    // Screen blocks: pierced breeze blocks and slatted timber screens.
    initTabBlock(new BlockBreezeBlock("breeze_block_circle_white")); // Breeze Block (Circle, White)
    initTabBlock(new BlockBreezeBlock("breeze_block_circle_grey")); // Breeze Block (Circle, Grey)
    initTabBlock(new BlockBreezeBlock("breeze_block_circle_sand")); // Breeze Block (Circle, Sand)
    initTabBlock(new BlockBreezeBlock("breeze_block_quatrefoil_white")); // Breeze Block (Quatrefoil, White)
    initTabBlock(new BlockBreezeBlock("breeze_block_quatrefoil_grey")); // Breeze Block (Quatrefoil, Grey)
    initTabBlock(new BlockBreezeBlock("breeze_block_quatrefoil_sand")); // Breeze Block (Quatrefoil, Sand)
    initTabBlock(new BlockBreezeBlock("breeze_block_diamond_white")); // Breeze Block (Diamond, White)
    initTabBlock(new BlockBreezeBlock("breeze_block_diamond_grey")); // Breeze Block (Diamond, Grey)
    initTabBlock(new BlockBreezeBlock("breeze_block_diamond_sand")); // Breeze Block (Diamond, Sand)
    initTabBlock(new BlockBreezeBlock("breeze_block_square_white")); // Breeze Block (Squares, White)
    initTabBlock(new BlockBreezeBlock("breeze_block_square_grey")); // Breeze Block (Squares, Grey)
    initTabBlock(new BlockBreezeBlock("breeze_block_square_sand")); // Breeze Block (Squares, Sand)
    initTabBlock(new BlockSlatScreen("slat_screen_teak")); // Slatted Screen (Teak)
    initTabBlock(new BlockSlatScreen("slat_screen_oak")); // Slatted Screen (Oak)
    initTabBlock(new BlockSlatScreen("slat_screen_walnut")); // Slatted Screen (Walnut)

    initTabBlock(new BlockSiteFence("chainlink_fence")); // Chain-Link Fence
    initTabBlock(new BlockSiteFence("chainlink_fence_black")); // Chain-Link Fence (Black)
    initTabBlock(new BlockSiteFence("chainlink_barbed_top")); // Chain-Link Barbed Wire Top

    // Glazing: each kind of glass as a block and a pane.
    initTabBlock(new BlockGlazing("glass_clear")); // Clear Glass
    initTabBlock(new BlockGlazingPane("glass_pane_clear")); // Clear Glass Pane
    initTabBlock(new BlockGlazing("glass_grey")); // Grey Tinted Glass
    initTabBlock(new BlockGlazingPane("glass_pane_grey")); // Grey Tinted Glass Pane
    initTabBlock(new BlockGlazing("glass_bronze")); // Bronze Tinted Glass
    initTabBlock(new BlockGlazingPane("glass_pane_bronze")); // Bronze Tinted Glass Pane
    initTabBlock(new BlockGlazing("glass_blue")); // Blue Tinted Glass
    initTabBlock(new BlockGlazingPane("glass_pane_blue")); // Blue Tinted Glass Pane
    initTabBlock(new BlockGlazing("glass_oneway")); // One-Way Glass
    initTabBlock(new BlockGlazingPane("glass_pane_oneway")); // One-Way Glass Pane
    initTabBlock(new BlockGlazing("glass_wired")); // Wired Glass
    initTabBlock(new BlockGlazingPane("glass_pane_wired")); // Wired Glass Pane
    initTabBlock(new BlockGlazing("glass_bullet")); // Bullet-Resistant Glass
    initTabBlock(new BlockGlazingPane("glass_pane_bullet")); // Bullet-Resistant Glass Pane
    initTabBlock(new BlockGlazing("glass_frosted")); // Frosted Glass
    initTabBlock(new BlockGlazingPane("glass_pane_frosted")); // Frosted Glass Pane

    // Glazing windows: framed sash and casement windows, and canted bay corners.
    initTabBlock(new BlockGlazingWindow("glass_window_bronze")); // Window (Dark Bronze)
    initTabBlock(new BlockGlazingWindow("glass_window_bronze_canted")); // Canted Bay Window (Dark Bronze)
    initTabBlock(new BlockGlazingWindow("glass_window_white")); // Window (Painted White)
    initTabBlock(new BlockGlazingWindow("glass_window_white_canted")); // Canted Bay Window (Painted White)
    initTabBlock(new BlockGlazingWindow("glass_window_black")); // Window (Painted Black)
    initTabBlock(new BlockGlazingWindow("glass_window_black_canted")); // Canted Bay Window (Painted Black)
    initTabBlock(new BlockGlazingWindow("glass_window_oak")); // Window (Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_oak_canted")); // Canted Bay Window (Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_walnut")); // Window (Walnut)
    initTabBlock(new BlockGlazingWindow("glass_window_walnut_canted")); // Canted Bay Window (Walnut)
    initTabBlock(new BlockGlazingWindow("glass_window_darkoak")); // Window (Dark Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_darkoak_canted")); // Canted Bay Window (Dark Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_aluminium")); // Window (Aluminium)
    initTabBlock(new BlockGlazingWindow("glass_window_aluminium_canted")); // Canted Bay Window (Aluminium)
    initTabBlock(new BlockGlazingWindow("glass_window_spruce")); // Window (Spruce)
    initTabBlock(new BlockGlazingWindow("glass_window_spruce_canted")); // Canted Bay Window (Spruce)
    initTabBlock(new BlockGlazingWindow("glass_window_birch")); // Window (Birch)
    initTabBlock(new BlockGlazingWindow("glass_window_birch_canted")); // Canted Bay Window (Birch)
    initTabBlock(new BlockGlazingWindow("glass_window_jungle")); // Window (Jungle)
    initTabBlock(new BlockGlazingWindow("glass_window_jungle_canted")); // Canted Bay Window (Jungle)
    initTabBlock(new BlockGlazingWindow("glass_window_acacia")); // Window (Acacia)
    initTabBlock(new BlockGlazingWindow("glass_window_acacia_canted")); // Canted Bay Window (Acacia)
    initTabBlock(new BlockGlazingWindow("glass_window_oak_divided")); // Divided-Light Casement Window (Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_spruce_divided")); // Divided-Light Casement Window (Spruce)
    initTabBlock(new BlockGlazingWindow("glass_window_birch_divided")); // Divided-Light Casement Window (Birch)
    initTabBlock(new BlockGlazingWindow("glass_window_jungle_divided")); // Divided-Light Casement Window (Jungle)
    initTabBlock(new BlockGlazingWindow("glass_window_acacia_divided")); // Divided-Light Casement Window (Acacia)
    initTabBlock(new BlockGlazingWindow("glass_window_darkoak_divided")); // Divided-Light Casement Window (Dark Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_white_divided")); // Divided-Light Casement Window (Painted White)
    initTabBlock(new BlockGlazingWindow("glass_window_black_divided")); // Divided-Light Casement Window (Painted Black)
    initTabBlock(new BlockGlazingWindow("glass_window_oak_shuttered")); // Shuttered Window (Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_spruce_shuttered")); // Shuttered Window (Spruce)
    initTabBlock(new BlockGlazingWindow("glass_window_birch_shuttered")); // Shuttered Window (Birch)
    initTabBlock(new BlockGlazingWindow("glass_window_jungle_shuttered")); // Shuttered Window (Jungle)
    initTabBlock(new BlockGlazingWindow("glass_window_acacia_shuttered")); // Shuttered Window (Acacia)
    initTabBlock(new BlockGlazingWindow("glass_window_darkoak_shuttered")); // Shuttered Window (Dark Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_white_shuttered")); // Shuttered Window (Painted White)
    initTabBlock(new BlockGlazingWindow("glass_window_black_shuttered")); // Shuttered Window (Painted Black)
    initTabBlock(new BlockGlazingWindow("glass_window_oak_arch")); // Arched Fanlight (Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_spruce_arch")); // Arched Fanlight (Spruce)
    initTabBlock(new BlockGlazingWindow("glass_window_birch_arch")); // Arched Fanlight (Birch)
    initTabBlock(new BlockGlazingWindow("glass_window_jungle_arch")); // Arched Fanlight (Jungle)
    initTabBlock(new BlockGlazingWindow("glass_window_acacia_arch")); // Arched Fanlight (Acacia)
    initTabBlock(new BlockGlazingWindow("glass_window_darkoak_arch")); // Arched Fanlight (Dark Oak)
    initTabBlock(new BlockGlazingWindow("glass_window_white_arch")); // Arched Fanlight (Painted White)
    initTabBlock(new BlockGlazingWindow("glass_window_black_arch")); // Arched Fanlight (Painted Black)

    // Garage doors: built to the size of the opening, animated only while they move.
    initTabBlock(new BlockGarageDoor("garage_door_sectional_white")); // Garage Door (White Raised Panel)
    initTabBlock(new BlockGarageDoor("garage_door_sectional_windowed")); // Garage Door (Windowed)
    initTabBlock(new BlockGarageDoor("garage_door_sectional_commercial")); // Sectional Door (Commercial Steel)
    initTabBlock(new BlockGarageDoor("garage_door_rollup_galvanized")); // Roll-Up Door (Galvanized)
    initTabBlock(new BlockGarageDoor("garage_door_grille")); // Security Grille
    initTabBlock(new BlockFoldingGrille("folding_grille_aluminium")); // Folding Grille (Aluminium)
    initTabBlock(new BlockFoldingGrille("folding_grille_bronze")); // Folding Grille (Bronze)
    initTabBlock(new BlockFoldingGrille("folding_grille_white")); // Folding Grille (White)
    initTabBlock(new BlockFoldingGrillePocket("folding_grille_pocket_aluminium")); // Folding Grille Pocket (Aluminium)
    initTabBlock(new BlockFoldingGrillePocket("folding_grille_pocket_bronze")); // Folding Grille Pocket (Bronze)
    initTabBlock(new BlockFoldingGrillePocket("folding_grille_pocket_white")); // Folding Grille Pocket (White)
    initTabBlock(new BlockGarageDoor("roll_shutter_white")); // Roll Shutter (White)
    initTabBlock(new BlockGarageDoor("roll_shutter_beige")); // Roll Shutter (Beige)
    initTabBlock(new BlockGarageDoor("roll_shutter_silver")); // Roll Shutter (Silver)
    initTabBlock(new BlockGarageDoor("roll_shutter_anthracite")); // Roll Shutter (Anthracite)
    initTabBlock(new BlockGarageDoor("roll_shutter_brown")); // Roll Shutter (Brown)
    initTabBlock(new BlockGarageDoor("roll_shutter_green")); // Roll Shutter (Dark Green)
    initTabBlock(BlockGarageDoorOpener.class, fmlPreInitializationEvent); // Garage Door Opener
    initTabBlock(BlockGarageDoorHanger.class, fmlPreInitializationEvent); // Garage Door Hanger
    initTabBlock(new BlockGarageDoorControl("garage_door_button")); // Garage Door Button
    initTabBlock(new BlockGarageDoorControl("garage_door_station")); // Garage Door Control Station
    initTabBlock(new BlockGarageDoorControl("garage_door_keypad")); // Door Keypad

    // Doors: two blocks tall, hinged, paired, and the add-on door closer.
    initTabBlock(new BlockBuildingDoor("door_wood_oak")); // Interior Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_wood_oak_lite")); // Interior Door (Oak, Vision Lite)
    initTabBlock(new BlockBuildingDoor("door_wood_white")); // Interior Door (White)
    initTabBlock(new BlockBuildingDoor("door_wood_white_lite")); // Interior Door (White, Vision Lite)
    initTabBlock(new BlockBuildingDoor("door_metal_grey")); // Hollow Metal Door (Grey)
    initTabBlock(new BlockBuildingDoor("door_metal_fire")); // Fire Door (Wired Lite)
    initTabBlock(new BlockBuildingDoor("door_metal_exit")); // Exit Door (Push Bar)
    initTabBlock(new BlockBuildingDoor("door_storefront_bronze")); // Storefront Door (Dark Bronze)
    initTabBlock(new BlockBuildingDoor("door_front_white")); // Front Door (White)
    initTabBlock(new BlockBuildingDoor("door_front_red")); // Front Door (Red)
    initTabBlock(new BlockBuildingDoor("door_front_black")); // Front Door (Black)
    initTabBlock(new BlockBuildingDoor("door_back_halfglass")); // Back Door (Half Glass)
    initTabBlock(new BlockBuildingDoor("door_wood_dark_oak")); // Interior Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_wood_dark_oak_lite")); // Interior Door (Dark Oak, Vision Lite)
    initTabBlock(new BlockBuildingDoor("door_front_dark_oak")); // Front Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_wood_dark_oak_fire")); // Fire Door (Dark Oak, Wired Lite)
    initTabBlock(new BlockBuildingDoor("door_hosp_maple_lite")); // Hospital Door (Maple, Vision Lite)
    initTabBlock(new BlockBuildingDoor("door_hosp_maple_lite_narrow")); // Hospital Door (Maple, Vision Lite, Narrow Leaf)
    initTabBlock(new BlockBuildingDoor("door_hosp_maple_halfglass")); // Hospital Door (Maple, Half Glass)
    initTabBlock(new BlockBuildingDoor("door_hosp_maple_halfglass_narrow")); // Hospital Door (Maple, Half Glass, Narrow Leaf)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_blue_lite")); // Hospital Door (Blue Metal, Vision Lite)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_blue_lite_narrow")); // Hospital Door (Blue Metal, Vision Lite, Narrow Leaf)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_blue_halfglass")); // Hospital Door (Blue Metal, Half Glass)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_blue_halfglass_narrow")); // Hospital Door (Blue Metal, Half Glass, Narrow Leaf)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_sage_lite")); // Hospital Door (Sage Metal, Vision Lite)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_sage_lite_narrow")); // Hospital Door (Sage Metal, Vision Lite, Narrow Leaf)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_sage_halfglass")); // Hospital Door (Sage Metal, Half Glass)
    initTabBlock(new BlockBuildingDoor("door_hosp_metal_sage_halfglass_narrow")); // Hospital Door (Sage Metal, Half Glass, Narrow Leaf)
    initTabBlock(new BlockBuildingDoor("door_smoke_metal_grey")); // Smoke Barrier Door (Grey Metal)
    initTabBlock(new BlockBuildingDoor("door_smoke_metal_beige")); // Smoke Barrier Door (Beige Metal)
    initTabBlock(new BlockBuildingDoor("door_lead_lined")); // Lead-Lined Door (Radiation)
    // The style doors: wood in eight finishes (Dutch and horse-stall doors open their top on
    // its own; saloon doors swing both ways and shut themselves), and four metal doors.
    initTabBlock(new BlockBuildingDoor("door_barn_oak")); // Barn Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_barn_spruce")); // Barn Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_barn_birch")); // Barn Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_barn_jungle")); // Barn Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_barn_acacia")); // Barn Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_barn_dark_oak")); // Barn Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_barn_white")); // Barn Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_barn_black")); // Barn Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_oak")); // Barn Door with Glass (Oak)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_spruce")); // Barn Door with Glass (Spruce)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_birch")); // Barn Door with Glass (Birch)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_jungle")); // Barn Door with Glass (Jungle)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_acacia")); // Barn Door with Glass (Acacia)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_dark_oak")); // Barn Door with Glass (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_white")); // Barn Door with Glass (Painted White)
    initTabBlock(new BlockBuildingDoor("door_barn_glass_black")); // Barn Door with Glass (Painted Black)
    initTabBlock(new BlockDutchDoor("door_dutch_oak")); // Dutch Door (Oak)
    initTabBlock(new BlockDutchDoor("door_dutch_spruce")); // Dutch Door (Spruce)
    initTabBlock(new BlockDutchDoor("door_dutch_birch")); // Dutch Door (Birch)
    initTabBlock(new BlockDutchDoor("door_dutch_jungle")); // Dutch Door (Jungle)
    initTabBlock(new BlockDutchDoor("door_dutch_acacia")); // Dutch Door (Acacia)
    initTabBlock(new BlockDutchDoor("door_dutch_dark_oak")); // Dutch Door (Dark Oak)
    initTabBlock(new BlockDutchDoor("door_dutch_white")); // Dutch Door (Painted White)
    initTabBlock(new BlockDutchDoor("door_dutch_black")); // Dutch Door (Painted Black)
    initTabBlock(new BlockDutchDoor("door_stall_oak")); // Horse Stall Door (Oak)
    initTabBlock(new BlockDutchDoor("door_stall_spruce")); // Horse Stall Door (Spruce)
    initTabBlock(new BlockDutchDoor("door_stall_birch")); // Horse Stall Door (Birch)
    initTabBlock(new BlockDutchDoor("door_stall_jungle")); // Horse Stall Door (Jungle)
    initTabBlock(new BlockDutchDoor("door_stall_acacia")); // Horse Stall Door (Acacia)
    initTabBlock(new BlockDutchDoor("door_stall_dark_oak")); // Horse Stall Door (Dark Oak)
    initTabBlock(new BlockDutchDoor("door_stall_white")); // Horse Stall Door (Painted White)
    initTabBlock(new BlockDutchDoor("door_stall_black")); // Horse Stall Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_cottage_oak")); // Cottage Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_cottage_spruce")); // Cottage Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_cottage_birch")); // Cottage Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_cottage_jungle")); // Cottage Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_cottage_acacia")); // Cottage Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_cottage_dark_oak")); // Cottage Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_cottage_white")); // Cottage Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_cottage_black")); // Cottage Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_classic_oak")); // Raised Panel Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_classic_spruce")); // Raised Panel Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_classic_birch")); // Raised Panel Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_classic_jungle")); // Raised Panel Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_classic_acacia")); // Raised Panel Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_classic_dark_oak")); // Raised Panel Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_classic_white")); // Raised Panel Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_classic_black")); // Raised Panel Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_four_panel_oak")); // Four-Panel Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_four_panel_spruce")); // Four-Panel Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_four_panel_birch")); // Four-Panel Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_four_panel_jungle")); // Four-Panel Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_four_panel_acacia")); // Four-Panel Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_four_panel_dark_oak")); // Four-Panel Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_four_panel_white")); // Four-Panel Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_four_panel_black")); // Four-Panel Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_glass_oak")); // Glass Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_glass_spruce")); // Glass Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_glass_birch")); // Glass Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_glass_jungle")); // Glass Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_glass_acacia")); // Glass Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_glass_dark_oak")); // Glass Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_glass_white")); // Glass Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_glass_black")); // Glass Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_log_glass_oak")); // Log-Framed Glass Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_log_glass_spruce")); // Log-Framed Glass Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_log_glass_birch")); // Log-Framed Glass Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_log_glass_jungle")); // Log-Framed Glass Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_log_glass_acacia")); // Log-Framed Glass Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_log_glass_dark_oak")); // Log-Framed Glass Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_log_glass_white")); // Log-Framed Glass Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_log_glass_black")); // Log-Framed Glass Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_louvred_oak")); // Louvred Beach Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_louvred_spruce")); // Louvred Beach Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_louvred_birch")); // Louvred Beach Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_louvred_jungle")); // Louvred Beach Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_louvred_acacia")); // Louvred Beach Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_louvred_dark_oak")); // Louvred Beach Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_louvred_white")); // Louvred Beach Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_louvred_black")); // Louvred Beach Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_slatted_oak")); // Slatted Tropical Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_slatted_spruce")); // Slatted Tropical Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_slatted_birch")); // Slatted Tropical Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_slatted_jungle")); // Slatted Tropical Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_slatted_acacia")); // Slatted Tropical Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_slatted_dark_oak")); // Slatted Tropical Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_slatted_white")); // Slatted Tropical Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_slatted_black")); // Slatted Tropical Door (Painted Black)
    initTabBlock(new BlockSaloonDoor("door_saloon_oak")); // Saloon Door (Oak)
    initTabBlock(new BlockSaloonDoor("door_saloon_spruce")); // Saloon Door (Spruce)
    initTabBlock(new BlockSaloonDoor("door_saloon_birch")); // Saloon Door (Birch)
    initTabBlock(new BlockSaloonDoor("door_saloon_jungle")); // Saloon Door (Jungle)
    initTabBlock(new BlockSaloonDoor("door_saloon_acacia")); // Saloon Door (Acacia)
    initTabBlock(new BlockSaloonDoor("door_saloon_dark_oak")); // Saloon Door (Dark Oak)
    initTabBlock(new BlockSaloonDoor("door_saloon_white")); // Saloon Door (Painted White)
    initTabBlock(new BlockSaloonDoor("door_saloon_black")); // Saloon Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_modern_oak")); // Modern Flush Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_modern_spruce")); // Modern Flush Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_modern_birch")); // Modern Flush Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_modern_jungle")); // Modern Flush Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_modern_acacia")); // Modern Flush Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_modern_dark_oak")); // Modern Flush Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_modern_white")); // Modern Flush Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_modern_black")); // Modern Flush Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_shoji_oak")); // Shoji Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_shoji_spruce")); // Shoji Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_shoji_birch")); // Shoji Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_shoji_jungle")); // Shoji Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_shoji_acacia")); // Shoji Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_shoji_dark_oak")); // Shoji Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_shoji_white")); // Shoji Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_shoji_black")); // Shoji Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_oak")); // Full Shoji Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_spruce")); // Full Shoji Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_birch")); // Full Shoji Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_jungle")); // Full Shoji Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_acacia")); // Full Shoji Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_dark_oak")); // Full Shoji Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_white")); // Full Shoji Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_shoji_full_black")); // Full Shoji Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_paper_oak")); // Paper Screen Door (Oak)
    initTabBlock(new BlockBuildingDoor("door_paper_spruce")); // Paper Screen Door (Spruce)
    initTabBlock(new BlockBuildingDoor("door_paper_birch")); // Paper Screen Door (Birch)
    initTabBlock(new BlockBuildingDoor("door_paper_jungle")); // Paper Screen Door (Jungle)
    initTabBlock(new BlockBuildingDoor("door_paper_acacia")); // Paper Screen Door (Acacia)
    initTabBlock(new BlockBuildingDoor("door_paper_dark_oak")); // Paper Screen Door (Dark Oak)
    initTabBlock(new BlockBuildingDoor("door_paper_white")); // Paper Screen Door (Painted White)
    initTabBlock(new BlockBuildingDoor("door_paper_black")); // Paper Screen Door (Painted Black)
    initTabBlock(new BlockBuildingDoor("door_metal_jail")); // Jail Cell Door (Metal Bars)
    initTabBlock(new BlockBuildingDoor("door_metal_reinforced")); // Reinforced Metal Door
    initTabBlock(new BlockBuildingDoor("door_metal_warning")); // Hazard-Striped Metal Door
    initTabBlock(new BlockBuildingDoor("door_metal_windowed")); // Metal Door with Window
    initTabBlock(new BlockAutoSlidingDoor("auto_door_slider_clear")); // Automatic Sliding Door (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_slider_bronze")); // Automatic Sliding Door (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_slider_black")); // Automatic Sliding Door (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_slider_white")); // Automatic Sliding Door (White)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_slider_stainless")); // Automatic Sliding Door (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_slider_frameless")); // Automatic Sliding Door (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_sidelite_clear")); // Sliding Door Sidelite (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_sidelite_bronze")); // Sliding Door Sidelite (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_sidelite_black")); // Sliding Door Sidelite (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_sidelite_white")); // Sliding Door Sidelite (White)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_sidelite_stainless")); // Sliding Door Sidelite (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_sidelite_frameless")); // Sliding Door Sidelite (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_wide_slider_clear")); // Wide Automatic Sliding Door (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_wide_slider_bronze")); // Wide Automatic Sliding Door (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_wide_slider_black")); // Wide Automatic Sliding Door (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_wide_slider_white")); // Wide Automatic Sliding Door (White)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_wide_slider_stainless")); // Wide Automatic Sliding Door (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_wide_slider_frameless")); // Wide Automatic Sliding Door (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tele_slider_clear")); // Telescoping Automatic Sliding Door (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tele_slider_bronze")); // Telescoping Automatic Sliding Door (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tele_slider_black")); // Telescoping Automatic Sliding Door (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tele_slider_white")); // Telescoping Automatic Sliding Door (White)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tele_slider_stainless")); // Telescoping Automatic Sliding Door (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tele_slider_frameless")); // Telescoping Automatic Sliding Door (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_slider_clear")); // Tall Automatic Sliding Door (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_slider_bronze")); // Tall Automatic Sliding Door (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_slider_black")); // Tall Automatic Sliding Door (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_slider_white")); // Tall Automatic Sliding Door (White)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_slider_stainless")); // Tall Automatic Sliding Door (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_slider_frameless")); // Tall Automatic Sliding Door (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_wide_slider_clear")); // Tall Wide Automatic Sliding Door (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_wide_slider_bronze")); // Tall Wide Automatic Sliding Door (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_wide_slider_black")); // Tall Wide Automatic Sliding Door (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_wide_slider_white")); // Tall Wide Automatic Sliding Door (White)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_wide_slider_stainless")); // Tall Wide Automatic Sliding Door (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_wide_slider_frameless")); // Tall Wide Automatic Sliding Door (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_tele_slider_clear")); // Tall Telescoping Automatic Sliding Door (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_tele_slider_bronze")); // Tall Telescoping Automatic Sliding Door (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_tele_slider_black")); // Tall Telescoping Automatic Sliding Door (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_tele_slider_white")); // Tall Telescoping Automatic Sliding Door (White)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_tele_slider_stainless")); // Tall Telescoping Automatic Sliding Door (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoorMulti("auto_door_tall_tele_slider_frameless")); // Tall Telescoping Automatic Sliding Door (Frameless Glass)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_sidelite_clear")); // Tall Sliding Door Sidelite (Clear Aluminium)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_sidelite_bronze")); // Tall Sliding Door Sidelite (Dark Bronze)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_sidelite_black")); // Tall Sliding Door Sidelite (Black Anodised)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_sidelite_white")); // Tall Sliding Door Sidelite (White)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_sidelite_stainless")); // Tall Sliding Door Sidelite (Stainless Steel)
    initTabBlock(new BlockAutoSlidingDoor("auto_door_tall_sidelite_frameless")); // Tall Sliding Door Sidelite (Frameless Glass)
    initTabItem(ItemDoorCloser.class, fmlPreInitializationEvent); // Door Closer
    initTabItem(ItemDoorSwingTool.class, fmlPreInitializationEvent); // Door Swing Tool
    initTabBlock(BlockCustomDoor.class, fmlPreInitializationEvent); // Custom Door
    initTabBlock(BlockDoorWorkshop.class, fmlPreInitializationEvent); // Door Workshop
    // Cathedral doors: a leaf two blocks wide built to its opening, a pointed head, the
    // tympanum for a square-headed door, and carved panelling for the surround.
    initTabBlock(new BlockCathedralDoor("cathedral_door_dark_oak")); // Cathedral Door (Dark Oak)
    initTabBlock(new BlockCathedralDoorArch("cathedral_door_dark_oak_arch")); // Cathedral Door Arch Head (Dark Oak)
    initTabBlock(new BlockCathedralDoor("cathedral_door_weathered_oak")); // Cathedral Door (Weathered Oak)
    initTabBlock(new BlockCathedralDoorArch("cathedral_door_weathered_oak_arch")); // Cathedral Door Arch Head (Weathered Oak)
    initTabBlock(new BlockCathedralDoor("cathedral_door_bronze")); // Cathedral Door (Bronze)
    initTabBlock(new BlockCathedralDoorArch("cathedral_door_bronze_arch")); // Cathedral Door Arch Head (Bronze)
    initTabBlock(new BlockCathedralTympanum("cathedral_tympanum_dark_oak")); // Tympanum (Dark Oak)
    initTabBlock(new BlockCathedralTympanum("cathedral_tympanum_weathered_oak")); // Tympanum (Weathered Oak)
    initTabBlock(new BlockCathedralTympanum("cathedral_tympanum_bronze")); // Tympanum (Bronze)
    initTabBlock(new BlockCarvedPanelling("panelling_carved_dark_oak")); // Carved Panelling (Dark Oak)

    // Address plaques: house numbers on a plate, as stand-off numerals, as gold leaf on
    // transom glass, or in a lit box, beside the doors above (GitHub #364).
    initTabBlock(new BlockAddressPlaque("address_plaque_brass")); // Address Plaque (Brass)
    initTabBlock(new BlockAddressPlaque("address_plaque_cast_iron")); // Address Plaque (Cast Iron)
    initTabBlock(new BlockAddressPlaque("address_plaque_enamel")); // Address Plaque (White Enamel)
    initTabBlock(new BlockAddressPlaque("address_plaque_stone")); // Address Tablet (Carved Stone)
    initTabBlock(new BlockAddressPlaque("address_plaque_wood")); // Address Plaque (Painted Wood)
    initTabBlock(new BlockAddressPlaque("address_plaque_steel")); // Address Plaque (Brushed Steel)
    initTabBlock(new BlockAddressPlaque("address_numerals")); // House Numerals (Stand-Off)
    initTabBlock(new BlockAddressPlaque("address_transom_decal")); // Transom Numbers (Gold Leaf)
    initTabBlock(new BlockAddressPlaque("address_lamp_box")); // Illuminated Address Box
  }
}
