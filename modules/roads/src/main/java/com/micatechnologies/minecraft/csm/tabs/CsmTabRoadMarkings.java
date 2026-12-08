package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadPaint;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadPaintSymbol;
import net.minecraft.block.Block;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for road paint: straight and slanted lane lines, centre lines, stop bars and crosswalk
 * bars, in white, yellow and red. See {@code assets/docs/ROAD_PAINT_SYSTEM.md}.
 *
 * <p>The lines below are printed by {@code dev-env-utils/scripts/gen_road_paint.py --fragments};
 * change the generator's catalogue, not this list.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
@CsmTab.Load(order = 11, sub = 1)
public class CsmTabRoadMarkings extends CsmTab {

  @Override
  public String getTabId() {
    return "tabroadmarkings";
  }

  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("road_paint_yellow_double_1x2");
  }

  @Override
  public boolean getTabSearchable() {
    return false;
  }

  @Override
  public boolean getTabHidden() {
    return false;
  }

  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thin_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_white_thick_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_white_double_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_white_bar_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thin_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_thick_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_double_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_yellow_bar_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thin_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_red_thick_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_red_double_1x8_z"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_straight"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_1x1"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_1x2"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_1x3"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_1x4"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_1x8_x"));
    initTabBlock(new BlockRoadPaint("road_paint_red_bar_1x8_z"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_sharrow"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_sharrow_long"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_bike_lane"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_bike_lane_long"));
  }
}
