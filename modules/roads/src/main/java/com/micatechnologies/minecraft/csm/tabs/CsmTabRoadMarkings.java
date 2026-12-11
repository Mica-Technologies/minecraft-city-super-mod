package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadPaint;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadPaintStencil;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadReflector;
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
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_straight_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x1_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x2_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x3_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x4_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x8_x_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x8_z_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_straight_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x1_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x2_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x3_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x4_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x8_x_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x8_z_pos"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_straight"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_1x1"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_1x2"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_1x3"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_1x4"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_1x8_x"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_yellow_1x8_z"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_sharrow"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_sharrow_long"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_bike_lane"));
    initTabBlock(new BlockRoadPaintSymbol("road_paint_white_bike_lane_long"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_left"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_wrong_way"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_ahead"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_xing"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_ped"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_keep"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_clear"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_signal"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_school"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_line"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_dot_thin"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_dot_thick"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_long"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_rr_crossing"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_hov_diamond"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_a"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_b"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_c"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_8ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_7ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_6ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_5ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_4ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_3ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_2ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_bar_1ft"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_reduction"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_gore_chevron"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_yellow_gore_chevron"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_accessible_parking"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_ev_charging"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_ev_only"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_arrow"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_arrow_left"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_arrow_right"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_sharrow_full"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bike"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_lane"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_detector"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_crossing_square"));
  }
}
