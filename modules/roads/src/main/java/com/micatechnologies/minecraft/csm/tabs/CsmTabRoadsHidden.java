package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadPaintStencil;
import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadReflector;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockTrafficAccessoryBackplate;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockTrafficAccessoryNSEWUD;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockTrafficPoleHorizontalMount;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockRetiringCrosswalkSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.TrafficSignalBlocks;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.block.Block;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The hidden tab holding the Roads &amp; Traffic blocks that have been retired: the
 * deprecated signal heads, crosswalk signals, backplates, covers and pole mounts that
 * convert themselves to their live replacements when an old world is loaded.
 *
 * <p>Hidden tabs have no creative-inventory presence at all: {@link CsmTab} gives them a
 * {@code null} {@code CreativeTabs}, which is also what keeps their blocks out of the
 * Fabricator. They exist only so a retiring block stays registered and can convert an old
 * placement to its replacement.</p>
 *
 * @version 1.0
 */
@CsmTab.Load(order = -10)
public class CsmTabRoadsHidden extends CsmTab {

  /**
   * Gets the ID (unique identifier) of the tab.
   *
   * @return the ID of the tab
   *
   * @since 1.0
   */
  @Override
  public String getTabId() {
    return null;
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
    return null;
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
    return true;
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
    // Deprecated angled signal blocks (auto-convert to non-angled equivalents via ICsmRetiringBlock)
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_AHEAD_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_BIKE_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_RAIL_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_RIGHT2_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_SOLID_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_U_TURN_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE_UP_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_AHEAD_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_BIKE_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_RAIL_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_RIGHT2_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_SOLID_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_U_TURN_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_ANGLE2_UP_LEFT_SIGNAL);

    // Deprecated gray signal head blocks (auto-convert to non-gray equivalents via ICsmRetiringBlock)
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_FLASH_GREEN_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_FLASH_YELLOW_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_FLASH_RED_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_AHEAD_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIKE_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RAIL_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_HYBRID_LEFT_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_HYBRID_LEFT_ADD_ON_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_ADD_ON_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_ADD_ON_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_ADD_ON_FYA_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_ADD_ON_FYA_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_DOUBLE_ADD_ON_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_DOUBLE_ADD_ON_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_UP_LEFT_ADD_ON_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.VERTICAL_UP_LEFT_SIGNAL_GRAY);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_RED_GRAY);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW_GRAY);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_GREEN_GRAY);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW_ADVANCE_FLASH_GRAY_A);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW_ADVANCE_FLASH_GRAY_B);

    // Deprecated single-section angled signal blocks
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_RED_LEFT_ANGLE);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_RED_RIGHT_ANGLE);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW_LEFT_ANGLE);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW_RIGHT_ANGLE);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_GREEN_LEFT_ANGLE);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_GREEN_RIGHT_ANGLE);

    // Deprecated horizontal angled signal blocks
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_AHEAD_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_BIKE_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_RAIL_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_RIGHT2_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_SOLID_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_U_TURN_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_ANGLE_UP_LEFT_SIGNAL);

    // Deprecated static horizontal signal blocks — horizontal is now a per-TE toggle on any
    // vertical signal (see SignalHeadConfigAction.TOGGLE_HORIZONTAL), so the dedicated
    // horizontal variants are redundant. Each retires to its vertical counterpart with the
    // horizontalFlip flag forced on so the visual is preserved.
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_AHEAD_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_BIKE_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_RAIL_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_RIGHT2_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_SOLID_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_U_TURN_SIGNAL);
    initTabBlock(TrafficSignalBlocks.HORIZONTAL_UP_LEFT_SIGNAL);

    // Deprecated dotted-LED three-section signal variants. Bulb style is now a per-section
    // configurable property on any signal head via the config GUI, so dedicated blocks that
    // hardcode LED_DOTTED in their default section infos are redundant. Each retires to its
    // non-LED base (same section sizes); the TE NBT copy preserves the existing dotted
    // section infos so the visual stays intact, and the user can cycle bulb style later.
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_LED);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_LED1288_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_LED8812_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_LED8_INCH);

    // Deprecated Barlo strobe signal (now a visor type option on any signal)
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_BARLO);

    // Deprecated crosswalk signal blocks (auto-convert to new custom-rendered equivalents)
    initTabBlock(new BlockRetiringCrosswalkSignal("controllablecrosswalk", "controllablecrosswalksingle",
        CrosswalkMountType.BASE, RotationUtils.box16(0, 1, 1, 16, 17, 9))
        .withCountdown(0.4375f, 0.5625f));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkmount", "controllablecrosswalksingle",
        CrosswalkMountType.REAR, RotationUtils.box16(0, 0, 6, 16, 20, 22))
        .withCountdown(0.125f, 0.625f));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkleftmount", "controllablecrosswalksingle",
        CrosswalkMountType.LEFT, RotationUtils.box16(0, 0, 4, 20, 20, 12))
        .withCountdown(0.25f, 0.625f));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkrightmount", "controllablecrosswalksingle",
        CrosswalkMountType.RIGHT, RotationUtils.box16(-4, 0, 4, 16, 20, 12))
        .withCountdown(0.25f, 0.625f));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkmountgray", "controllablecrosswalksingle",
        CrosswalkMountType.REAR, RotationUtils.box16(0, 0, 6, 16, 20, 22))
        .withCountdown(0.125f, 0.625f).withBodyColor(TrafficSignalBodyColor.BATTLESHIP_GRAY));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkmount90deg", "controllablecrosswalksingle",
        CrosswalkMountType.REAR, RotationUtils.box16(0, 0, 3, 16, 20, 28))
        .withTilt(TrafficSignalBodyTilt.LEFT_ANGLE));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkleftmount90deg", "controllablecrosswalksingle",
        CrosswalkMountType.LEFT, RotationUtils.box16(0, 0, 4, 29, 20, 12))
        .withTilt(TrafficSignalBodyTilt.LEFT_ANGLE));
    // Turned the same way as the left mount: the two old models were.
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkrightmount90deg", "controllablecrosswalksingle",
        CrosswalkMountType.RIGHT, RotationUtils.box16(-13, 0, 4, 16, 20, 12))
        .withTilt(TrafficSignalBodyTilt.LEFT_ANGLE));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkdoublewordedbasemount", "controllablecrosswalkdouble",
        CrosswalkMountType.BASE, RotationUtils.box16(2, -3, 0, 14, 25, 11)));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkdoublewordedleftmount", "controllablecrosswalkdouble",
        CrosswalkMountType.LEFT, RotationUtils.box16(2, -2, 0, 20, 26, 11)));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkdoublewordedrearmount", "controllablecrosswalkdouble",
        CrosswalkMountType.REAR, RotationUtils.box16(2, -2, 0, 14, 26, 20)));
    initTabBlock(new BlockRetiringCrosswalkSignal.PoleIgnored("controllablecrosswalkdoublewordedrightmount", "controllablecrosswalkdouble",
        CrosswalkMountType.RIGHT, RotationUtils.box16(-4, -2, 0, 14, 26, 11)));

    // Deprecated static horizontal backplates — the vertical tlborder*/tlborderaddon* blocks
    // now auto-adjust to horizontal mode when placed next to a horizontal signal, so these
    // fixed-horizontal variants are redundant. Retire each to its closest vertical analog.
    initTabBlock(new BlockTrafficAccessoryBackplate("tlhborderblack", "tlborderblackblack"));
    initTabBlock(new BlockTrafficAccessoryBackplate("tlhbordertan", "tlborderlargegray"));
    initTabBlock(new BlockTrafficAccessoryBackplate("tlhborderwhite", "tlborderwhiteblack"));
    initTabBlock(new BlockTrafficAccessoryBackplate("tlhborderyellow", "tlborderyellowblack"));

    // Deprecated static horizontal signal cover — tlvcover is now a dynamic TESR-based cover
    // that auto-adapts to the adjacent signal's orientation (vertical or horizontal), size,
    // tilt, and add-on signals, so the fixed-horizontal variant is redundant. Retires to
    // tlvcover with its facing preserved; the dynamic cover then re-detects orientation.
    initTabBlock(new BlockTrafficAccessoryNSEWUD("tlhcover", BB_TL_H_COVER_DEPRECATED,
        BlockRenderLayer.SOLID, 2F, true, "tlvcover"));

    // Deprecated horizontal angle pole + pre-attached mount variants. The base
    // trafficpolehorizontalangle{color} blocks auto-connect to adjacent mount kits now, so
    // the ..mount1/2/3 variants are redundant. Retire each color family back to its base.
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount1black", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangleblack"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount1silver", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalanglesilver"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount1tan", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangletan"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount1unpainted", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangleunpainted"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount1white", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalanglewhite"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount2black", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangleblack"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount2silver", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalanglesilver"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount2tan", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangletan"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount2unpainted", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangleunpainted"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount2white", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalanglewhite"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount3black", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangleblack"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount3silver", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalanglesilver"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount3tan", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangletan"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount3unpainted", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalangleunpainted"));
    initTabBlock(new BlockTrafficAccessoryNSEWUD("trafficpolehorizontalanglemount3white", BB_DEPRECATED, BlockRenderLayer.CUTOUT_MIPPED, 2F, true, "trafficpolehorizontalanglewhite"));

    // Deprecated straight horizontal pole w/ pre-attached single/double mount variants.
    // These classes were already ICsmRetiringBlock; just relocating them out of the visible
    // traffic accessories tab so the creative inventory isn't cluttered with redundancies.
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalmountdouble", 1.0D, "trafficpolehorizontal"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalmountdoubleblack", 1.0D, "trafficpolehorizontalblack"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalmountdoubletan", 1.0D, "trafficpolehorizontaltan"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalmountdoublewhite", 1.0D, "trafficpolehorizontalwhite"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalsinglemount", 0.75D, "trafficpolehorizontal"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalsinglemountblack", 0.75D, "trafficpolehorizontalblack"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalsinglemounttan", 0.75D, "trafficpolehorizontaltan"));
    initTabBlock(new BlockTrafficPoleHorizontalMount("trafficpolehorizontalsinglemountwhite", 0.75D, "trafficpolehorizontalwhite"));
    // Retired span wire cluster mount: becomes a signal cluster hanger on a random tick, keeping
    // its span, tether, mount and coil styles, in Battleship Gray for the old steel
    // (BlockSpanWireClusterMount#configureReplacement).
    initTabBlock(new com.micatechnologies.minecraft.csm.trafficaccessories.spanwire
        .BlockSpanWireClusterMount("spanwireclustermount",
        CsmTabTrafficAccessories.BB_TLITE_VERT_WIRE_MOUNT, BlockRenderLayer.SOLID, 1F, true,
        "signal_cluster_hanger"));
    // The invisible cells of a utility box more than one block in size.
    initTabBlock(com.micatechnologies.minecraft.csm.streetscape.BlockUtilityBoxPart.class,
        fmlPreInitializationEvent);

    // The hidden blocks of the road paint stencils past their first four cells (the item is
    // the first, on the Road Markings tab; BlockRoadPaintStencil lays the rest).
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_left_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_left_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_left_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_part4"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_part4"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_wrong_way_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_ahead_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_ahead_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_xing_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_xing_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_ped_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_ped_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_keep_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_keep_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_clear_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_clear_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_signal_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_signal_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_school_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_school_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_school_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_long_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_long_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_long_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_yield_ahead_long_part4"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_rr_crossing_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_rr_crossing_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_rr_crossing_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_rr_crossing_part4"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_hov_diamond_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_hov_diamond_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_a_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_b_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_c_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_speed_hump_c_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_gore_chevron_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_gore_chevron_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_yellow_gore_chevron_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_yellow_gore_chevron_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_left_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_right_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_l_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x1_r_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x3_r_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_left_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_l_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x1_r_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_l_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x3_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_through_right_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_l_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x1_r_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x3_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_only_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_bike_symbol_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x3_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_uturn_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_l_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x1_r_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x3_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x3_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_right_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_l_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x1_r_part3"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x3_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x3_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_arrow_lane_reduction_left_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_bus_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_stop_1x8_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x1_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x1_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x1_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x1_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x1_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x1_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x2_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x2_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x2_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x2_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x2_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x2_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x3_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x3_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x3_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x3_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x3_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x4_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x4_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x4_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x4_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x4_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x4_r_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x8_l"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x8_l_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x8_l_part2"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x8_r"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x8_r_part1"));
    initTabBlock(new BlockRoadPaintStencil("road_paint_white_word_slow_1x8_r_part2"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_straight_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x1_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x2_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x3_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x4_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x8_x_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_white_red_1x8_z_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_straight_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x1_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x2_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x3_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x4_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x8_x_neg"));
    initTabBlock(new BlockRoadReflector("road_reflector_yellow_red_1x8_z_neg"));
  }

  /**
   * Shared placeholder bounding box for deprecated NSEWUD factory-registered blocks in this
   * hidden tab. These blocks exist only to satisfy world-load of legacy placements; they auto-
   * retire on random tick to their live replacements, so their collision shape is only ever
   * seen briefly (if at all). Full-cube keeps selection/hit-testing sane in the meantime.
   */
  private static final AxisAlignedBB BB_DEPRECATED =
      new AxisAlignedBB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);

  /**
   * Real bounding box for the deprecated tlhcover block. Unlike the BB_DEPRECATED full-cube
   * placeholder, this keeps the legacy horizontal cover's actual shape so existing placements
   * look and target correctly until they auto-retire into the dynamic tlvcover.
   */
  private static final AxisAlignedBB BB_TL_H_COVER_DEPRECATED =
      new AxisAlignedBB(-0.687500, 0.000000, 1.062500, 1.687500, 0.875000, 1.875000);
}
