package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockAcousticBaffle;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockAcousticCloud;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCeilingFinish;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockFloorFinish;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockFloorFinishBlock;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockCornerGuard;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockNurseScreen;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockRoomPlate;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockWallStripe;
import com.micatechnologies.minecraft.csm.buildingmaterials.wayfinding.BlockWayfindingPanelGeneric;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockWallFinish;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockWallFinishBlock;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockWindowTreatment;
import com.micatechnologies.minecraft.csm.codeutils.BlockFactory;
import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.codeutils.BlockSetFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for interior finish blocks: the surfaces that go on last.
 *
 * <p>The ceiling finishes moved here from {@link CsmTabBuildingMaterials}, which had been holding
 * them because it was the only tab this module owned. They are registered here in the order they
 * appeared there, so their order relative to one another is unchanged; their position in the
 * overall registry moves, because this tab is visited later.</p>
 *
 * @version 1.0
 */
@CsmTab.Load(order = 16)
public class CsmTabInteriorFinishes extends CsmTab {

  /** Solid blocks of masonry, concrete, plaster and painted metal. */
  private static final CsmBlockSettings MASONRY =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F)
          .light(0F, 255).opaqueCube().fullCube().layer(BlockRenderLayer.SOLID);
  /** Solid blocks of hardwood flooring and paneling. */
  private static final CsmBlockSettings HARDWOOD =
      CsmBlockSettings.of(Material.WOOD, SoundType.WOOD, "axe", 0, 2F, 10F)
          .light(0F, 255).opaqueCube().fullCube().layer(BlockRenderLayer.SOLID);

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
    return "tabinteriorfinishes";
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
    return CsmRegistry.getBlock("pcc");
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
    initTabBlock(new BlockRotatableNSEWUDFactory("pcc", MASONRY)); // PCC
    initTabBlock(new BlockFactory("ctf", MASONRY)); // CTF
    initTabBlock(new BlockFactory("ctfd", MASONRY)); // CTFD
    initTabBlock(new BlockFactory("ct50s1", MASONRY)); // CT50s1
    initTabBlock(new BlockFactory("ct50s2", MASONRY)); // CT50s2
    initTabBlock(new BlockFactory("ct50s3", MASONRY)); // CT50s3
    initTabBlock(new BlockFactory("cts1", MASONRY)); // CTS1
    initTabBlock(new BlockFactory("cts2", MASONRY)); // CTS2
    initTabBlock(new BlockFactory("cts3", MASONRY)); // CTS3
    initTabBlock(new BlockFactory("dct1", MASONRY)); // DCT1
    initTabBlock(new BlockFactory("dct2", MASONRY)); // DCT2
    initTabBlock(new BlockFactory("dct3", MASONRY)); // DCT3
    initTabBlock(new BlockCeilingFinish("ceiling_tegular_white")); // Tegular Ceiling Tile (White)
    initTabBlock(new BlockCeilingFinish("ceiling_tegular_grey")); // Tegular Ceiling Tile (Light Grey)
    initTabBlock(new BlockCeilingFinish("ceiling_fissured_white")); // Fine Fissured Ceiling Tile
    initTabBlock(new BlockCeilingFinish("ceiling_embossed_white")); // Square Embossed Ceiling Tile
    initTabBlock(new BlockCeilingFinish("ceiling_perforated_silver")); // Perforated Metal Ceiling Tile (Silver)
    initTabBlock(new BlockCeilingFinish("ceiling_perforated_white")); // Perforated Metal Ceiling Tile (White)
    initTabBlock(new BlockCeilingFinish("ceiling_tin_silver")); // Pressed Tin Ceiling (Silver)
    initTabBlock(new BlockCeilingFinish("ceiling_tin_copper")); // Pressed Tin Ceiling (Antique Copper)
    initTabBlock(new BlockCeilingFinish("ceiling_slat_oak")); // Wood Slat Ceiling (Light Oak)
    initTabBlock(new BlockCeilingFinish("ceiling_slat_walnut")); // Wood Slat Ceiling (Walnut)
    initTabBlock(new BlockCeilingFinish("ceiling_corrugated_silver")); // Corrugated Metal Ceiling (Silver)
    initTabBlock(new BlockCeilingFinish("ceiling_corrugated_white")); // Corrugated Metal Ceiling (White)
    initTabBlock(new BlockCeilingFinish("ceiling_corrugated_black")); // Corrugated Metal Ceiling (Black)
    initTabBlock(new BlockCeilingFinish("ceiling_open_cell_black")); // Open Cell Ceiling (Black)
    initTabBlock(new BlockCeilingFinish("ceiling_open_cell_white")); // Open Cell Ceiling (White)
    initTabBlock(new BlockCeilingFinish("ceiling_grid_white")); // Exposed Ceiling Grid (White)
    initTabBlock(new BlockCeilingFinish("ceiling_grid_black")); // Exposed Ceiling Grid (Black)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_black")); // Acoustic Baffle (Black)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_silver")); // Acoustic Baffle (Silver)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_white")); // Acoustic Baffle (White)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_light_grey")); // Acoustic Baffle (Light Grey)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_charcoal")); // Acoustic Baffle (Charcoal)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_navy")); // Acoustic Baffle (Navy)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_sage")); // Acoustic Baffle (Sage)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_terracotta")); // Acoustic Baffle (Terracotta)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_oak")); // Acoustic Baffle (Light Oak)
    initTabBlock(new BlockAcousticBaffle("acoustic_baffle_walnut")); // Acoustic Baffle (Walnut)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_black")); // Acoustic Ceiling Cloud (Black)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_silver")); // Acoustic Ceiling Cloud (Silver)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_white")); // Acoustic Ceiling Cloud (White)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_light_grey")); // Acoustic Ceiling Cloud (Light Grey)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_charcoal")); // Acoustic Ceiling Cloud (Charcoal)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_navy")); // Acoustic Ceiling Cloud (Navy)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_sage")); // Acoustic Ceiling Cloud (Sage)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_terracotta")); // Acoustic Ceiling Cloud (Terracotta)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_oak")); // Acoustic Ceiling Cloud (Light Oak)
    initTabBlock(new BlockAcousticCloud("acoustic_cloud_walnut")); // Acoustic Ceiling Cloud (Walnut)

    // Window treatments: blinds, shades and curtains, hung against a window.
    initTabBlock(new BlockWindowTreatment("blind_venetian_white")); // Venetian Blind (White)
    initTabBlock(new BlockWindowTreatment("shade_roller_white")); // Roller Shade (White)
    initTabBlock(new BlockWindowTreatment("shade_roller_grey")); // Roller Shade (Grey)
    initTabBlock(new BlockWindowTreatment("shade_roller_blackout")); // Roller Shade (Blackout)
    initTabBlock(new BlockWindowTreatment("blind_vertical_white")); // Vertical Blind (White)
    initTabBlock(new BlockWindowTreatment("curtain_beige")); // Curtain (Beige)
    initTabBlock(new BlockWindowTreatment("curtain_grey")); // Curtain (Grey)
    initTabBlock(new BlockWindowTreatment("curtain_navy")); // Curtain (Navy)
    initTabBlock(new BlockWindowTreatment("curtain_striped")); // Curtain (Blanket Stripe)
    initTabBlock(new BlockWindowTreatment("curtain_sheer")); // Sheer Curtain

    // Flooring: finishes laid over any floor, and the sets built of them.
    initTabBlock(new BlockFloorFinish("floor_carpet_grey")); // Carpet Tile (Grey)
    initTabBlock(new BlockFloorFinish("floor_carpet_blue")); // Carpet Tile (Blue)
    initTabBlock(new BlockFloorFinish("floor_carpet_charcoal")); // Carpet Tile (Charcoal)
    initTabBlock(new BlockFloorFinish("floor_vct_white")); // Vinyl Composition Tile (White)
    initTabBlock(new BlockFloorFinish("floor_vct_beige")); // Vinyl Composition Tile (Beige)
    initTabBlock(new BlockFloorFinish("floor_ceramic_white")); // Ceramic Floor Tile (White)
    initTabBlock(new BlockFloorFinish("floor_ceramic_grey")); // Ceramic Floor Tile (Grey)
    initTabBlock(new BlockFloorFinish("floor_hardwood_oak")); // Hardwood Floor (Oak)
    initTabBlock(new BlockFloorFinish("floor_hardwood_walnut")); // Hardwood Floor (Walnut)
    initTabBlock(new BlockFloorFinish("floor_polished_concrete")); // Polished Concrete Floor
    initTabBlock(new BlockFloorFinish("floor_rubber_studded")); // Rubber Floor (Studded)
    initTabBlock(new BlockFloorFinishBlock("floor_carpet_grey_block")); // Carpet Tile Block (Grey)
    initTabBlock(new BlockFloorFinishBlock("floor_carpet_blue_block")); // Carpet Tile Block (Blue)
    initTabBlock(new BlockFloorFinishBlock("floor_carpet_charcoal_block")); // Carpet Tile Block (Charcoal)
    initTabBlock(new BlockFloorFinishBlock("floor_vct_white_block")); // Vinyl Composition Tile Block (White)
    initTabBlock(new BlockFloorFinishBlock("floor_vct_beige_block")); // Vinyl Composition Tile Block (Beige)
    initTabBlock(new BlockFloorFinishBlock("floor_ceramic_white_block")); // Ceramic Floor Tile Block (White)
    initTabBlock(new BlockFloorFinishBlock("floor_ceramic_grey_block")); // Ceramic Floor Tile Block (Grey)
    initTabBlock(new BlockFloorFinishBlock("floor_rubber_studded_block")); // Rubber Floor Block (Studded)
    initTabBlock(new BlockSetFactory("polished_concrete", MASONRY)); // Polished Concrete Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockSetFactory("hardwood_oak", HARDWOOD)); // Oak Hardwood Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockSetFactory("hardwood_walnut", HARDWOOD)); // Walnut Hardwood Set (Block, Fence, Slab, Stairs)
    initTabBlock(new BlockSetFactory("paneling_knotty_cedar", HARDWOOD)); // Knotty Cedar V-Groove Paneling Set (Block, Fence, Slab, Stairs)

    // Wall finishes hung on any wall, and corner guards.
    initTabBlock(new BlockWallFinish("wall_paint_white")); // Painted Drywall (White)
    initTabBlock(new BlockWallFinish("wall_paint_offwhite")); // Painted Drywall (Off-White)
    initTabBlock(new BlockWallFinish("wall_paint_greige")); // Painted Drywall (Greige)
    initTabBlock(new BlockWallFinish("wall_paint_grey")); // Painted Drywall (Light Grey)
    initTabBlock(new BlockWallFinish("wall_paint_blue")); // Painted Drywall (Pale Blue)
    initTabBlock(new BlockWallFinish("wall_paint_sage")); // Painted Drywall (Sage)
    initTabBlock(new BlockWallFinish("wall_wallpaper_arrow_navy")); // Wallpaper (Navy Arrow Print)
    initTabBlock(new BlockWallFinish("wall_tile_subway_white")); // Ceramic Wall Tile (White Subway)
    initTabBlock(new BlockWallFinish("wall_tile_subway_green")); // Ceramic Wall Tile (Green Subway)
    initTabBlock(new BlockWallFinish("wall_tile_square_white")); // Ceramic Wall Tile (White Square)
    initTabBlock(new BlockWallFinish("wall_acoustic_grey")); // Acoustic Wall Panel (Grey)
    initTabBlock(new BlockWallFinish("wall_acoustic_blue")); // Acoustic Wall Panel (Blue)
    initTabBlock(new BlockWallFinish("wall_acoustic_charcoal")); // Acoustic Wall Panel (Charcoal)
    initTabBlock(new BlockWallFinish("wall_beadboard_white")); // Beadboard (White)
    initTabBlock(new BlockWallFinish("wall_slatwall_oak")); // Wood Slat Wall (Oak)
    initTabBlock(new BlockWallFinish("wall_panel_maple")); // Accent Wall Panel (Maple)
    initTabBlock(new BlockWallFinish("wall_panel_walnut")); // Accent Wall Panel (Walnut)
    initTabBlock(new BlockWallFinish("wall_panel_teal")); // Accent Wall Panel (Teal)
    initTabBlock(new BlockWallFinish("wall_panel_blue")); // Accent Wall Panel (Blue)
    initTabBlock(new BlockWallFinish("wall_panel_green")); // Accent Wall Panel (Green)
    initTabBlock(new BlockWallFinish("wall_panel_yellow")); // Accent Wall Panel (Yellow)
    initTabBlock(new BlockWallFinishBlock("wall_paint_white_full")); // Painted Drywall Block (White)
    initTabBlock(new BlockWallFinishBlock("wall_paint_offwhite_full")); // Painted Drywall Block (Off-White)
    initTabBlock(new BlockWallFinishBlock("wall_paint_greige_full")); // Painted Drywall Block (Greige)
    initTabBlock(new BlockWallFinishBlock("wall_paint_grey_full")); // Painted Drywall Block (Light Grey)
    initTabBlock(new BlockWallFinishBlock("wall_paint_blue_full")); // Painted Drywall Block (Pale Blue)
    initTabBlock(new BlockWallFinishBlock("wall_paint_sage_full")); // Painted Drywall Block (Sage)
    initTabBlock(new BlockCornerGuard("corner_guard_steel")); // Corner Guard (Stainless)
    initTabBlock(new BlockCornerGuard("corner_guard_white")); // Corner Guard (White Vinyl)
    initTabBlock(new BlockWallStripe("wall_stripe_blue")); // Wayfinding Stripe (Blue)
    initTabBlock(new BlockWallStripe("wall_stripe_green")); // Wayfinding Stripe (Green)
    initTabBlock(new BlockWallStripe("wall_stripe_teal")); // Wayfinding Stripe (Teal)
    initTabBlock(new BlockWallStripe("wall_stripe_yellow")); // Wayfinding Stripe (Yellow)
    initTabBlock(new BlockWallStripe("wall_stripe_orange")); // Wayfinding Stripe (Orange)
    initTabBlock(new BlockWallStripe("wall_stripe_purple")); // Wayfinding Stripe (Purple)
    initTabBlock(new BlockRoomPlate("room_plate_charcoal")); // Room Sign (Charcoal)
    initTabBlock(new BlockRoomPlate("room_plate_blue")); // Room Sign (Blue)
    initTabBlock(new BlockWayfindingPanelGeneric("wayfinding_panel")); // Wayfinding Panel
    initTabBlock(new BlockNurseScreen("nurse_screen_clear")); // Nurse Station Glass Screen (Clear)
    initTabBlock(new BlockNurseScreen("nurse_screen_frosted")); // Nurse Station Glass Screen (Frosted)
  }
}
