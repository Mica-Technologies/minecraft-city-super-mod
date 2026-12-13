package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuGlazed;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuGroundface;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuSplitface;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSetCmuStandard;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockAutoSlidingDoor;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockAutoSlidingDoorMulti;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockBuildingDoor;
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
