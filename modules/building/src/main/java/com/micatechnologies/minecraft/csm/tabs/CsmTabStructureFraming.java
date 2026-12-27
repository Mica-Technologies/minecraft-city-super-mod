package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockFramingSpan;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSteelBeam;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSteelColumn;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSteelConnection;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockSteelFraming;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockWoodFraming;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockWoodRafter;
import com.micatechnologies.minecraft.csm.buildingmaterials.FramingMember;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for structural and framing blocks: steel and wood stud walls, the horizontal structure
 * that spans between them, and structural steel.
 *
 * <p>The families arrive one at a time: steel studs first, then wood, then the joists, trusses
 * and deck, then structural steel.</p>
 *
 * @version 1.0
 */
@CsmTab.Load(order = 15)
public class CsmTabStructureFraming extends CsmTab {

  /** Dimensional lumber. */
  private static final CsmBlockSettings LUMBER =
      CsmBlockSettings.of(Material.WOOD, SoundType.WOOD, "axe", 0, 1.0F, 5F);
  /** Joists and deck. */
  private static final CsmBlockSettings LIGHT_STEEL =
      CsmBlockSettings.of(Material.IRON, SoundType.METAL, "pickaxe", 1, 1.5F, 8F);
  /** Deck with its concrete poured. */
  private static final CsmBlockSettings DECK_CONCRETE =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2.0F, 10F);
  /** The frame's columns and beams and what joins them. */
  private static final CsmBlockSettings STEEL =
      CsmBlockSettings.of(Material.IRON, SoundType.METAL, "pickaxe", 1, 2.0F, 12F);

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
    return "tabstructureframing";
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
    return CsmRegistry.getBlock("steel_stud_wall");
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
    initTabBlock(new BlockSteelFraming("steel_stud_wall", FramingMember.STUD_WALL)); // Steel Stud Wall
    initTabBlock(new BlockSteelFraming("steel_stud_wall_narrow", FramingMember.STUD_WALL)); // Steel Stud Wall (Narrow)
    initTabBlock(new BlockSteelFraming("steel_stud_wall_braced", FramingMember.STUD_WALL)); // Steel Stud Wall (Braced)
    initTabBlock(new BlockSteelFraming("steel_stud_wall_door", FramingMember.DOOR_OPENING)); // Steel Stud Wall (Door Opening)
    initTabBlock(new BlockSteelFraming("steel_stud_wall_window", FramingMember.WINDOW_OPENING)); // Steel Stud Wall (Window Opening)
    initTabBlock(new BlockSteelFraming("steel_track", FramingMember.RUNNER)); // Steel Track
    initTabBlock(new BlockSteelFraming("hollow_metal_door_frame", FramingMember.DOOR_OPENING)); // Hollow Metal Door Frame
    initTabBlock(new BlockWoodFraming("wood_stud_wall", FramingMember.STUD_WALL)); // Wood Stud Wall
    initTabBlock(new BlockWoodFraming("wood_stud_wall_narrow", FramingMember.STUD_WALL)); // Wood Stud Wall (Narrow)
    initTabBlock(new BlockWoodFraming("wood_stud_wall_braced", FramingMember.STUD_WALL)); // Wood Stud Wall (Braced)
    initTabBlock(new BlockWoodFraming("wood_stud_wall_blocking", FramingMember.STUD_WALL)); // Wood Stud Wall (Fire Blocking)
    initTabBlock(new BlockWoodFraming("wood_stud_wall_door", FramingMember.DOOR_OPENING)); // Wood Stud Wall (Door Opening)
    initTabBlock(new BlockWoodFraming("wood_stud_wall_window", FramingMember.WINDOW_OPENING)); // Wood Stud Wall (Window Opening)
    initTabBlock(new BlockWoodFraming("wood_plate", FramingMember.RUNNER)); // Wood Sole Plate
    initTabBlock(new BlockFramingSpan("wood_joist", LUMBER.box(6, 4, 0, 10, 14, 16))); // Wood Joist
    initTabBlock(new BlockFramingSpan("wood_i_joist", LUMBER.box(5, 4, 0, 11, 14, 16))); // Wood I-Joist
    initTabBlock(new BlockFramingSpan("bar_joist", LIGHT_STEEL.box(6, 4, 0, 10, 14, 16))); // Open-Web Bar Joist
    initTabBlock(new BlockFramingSpan("joist_girder", LIGHT_STEEL.box(5, 1, 0, 11, 15, 16))); // Joist Girder
    initTabBlock(new BlockFramingSpan("metal_roof_deck", LIGHT_STEEL.box(0, 0, 0, 16, 3, 16))); // Metal Roof Deck
    initTabBlock(new BlockFramingSpan("metal_roof_deck_concrete", DECK_CONCRETE.box(0, 0, 0, 16, 4, 16))); // Metal Deck with Concrete
    initTabBlock(new BlockFramingSpan("ceiling_joist", LUMBER.box(6, 10, 0, 10, 16, 16))); // Ceiling Joist
    initTabBlock(BlockWoodRafter.class, fmlPreInitializationEvent); // Wood Rafter
    initTabBlock(new BlockSteelColumn("steel_column_primer", STEEL.box(4, 0, 5, 12, 16, 11))); // Steel Column (Primer)
    initTabBlock(new BlockSteelColumn("steel_column_galvanized", STEEL.box(4, 0, 5, 12, 16, 11))); // Steel Column (Galvanized)
    initTabBlock(new BlockSteelBeam("steel_beam_primer", STEEL.box(4, 3, 0, 12, 13, 16))); // Steel Beam (Primer)
    initTabBlock(new BlockSteelBeam("steel_beam_galvanized", STEEL.box(4, 3, 0, 12, 13, 16))); // Steel Beam (Galvanized)
    initTabBlock(new BlockFramingSpan("steel_base_plate_primer", STEEL.box(2, 0, 2, 14, 16, 14))); // Steel Base Plate (Primer)
    initTabBlock(new BlockFramingSpan("steel_base_plate_galvanized", STEEL.box(2, 0, 2, 14, 16, 14))); // Steel Base Plate (Galvanized)
    initTabBlock(new BlockSteelConnection("steel_connection_primer", STEEL.box(4, 0, 5, 12, 16, 13))); // Steel Connection (Primer)
    initTabBlock(new BlockSteelConnection("steel_connection_galvanized", STEEL.box(4, 0, 5, 12, 16, 13))); // Steel Connection (Galvanized)
    initTabBlock(new BlockFramingSpan("steel_brace_x_primer", STEEL)); // Steel X-Brace (Primer)
    initTabBlock(new BlockFramingSpan("steel_brace_x_galvanized", STEEL)); // Steel X-Brace (Galvanized)
  }
}
