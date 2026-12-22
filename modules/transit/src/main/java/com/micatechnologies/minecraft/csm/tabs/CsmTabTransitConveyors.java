package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.transit.airport.BlockBaggageCarousel;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockBagProp;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyor;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyorEStop;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyorPhotoEye;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyorStatusPanel;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyorWarning;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorType;
import net.minecraft.block.Block;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for baggage handling and conveyors: belts one and two wide (straight, turning by
 * themselves where they are fed from the side, guarded and overhead), the end stop, head and
 * tail rollers, accumulation zones, inclines, declines and vertical lifts, gravity rollers and the
 * drop chute, the merge, round-robin splitter and filtered diverter, the swing-arm and pop-up
 * diverters and the right-angle transfer, the bag tag printer and reader, the inline screening
 * machine, the claim-carousel feed head and the make-up carousel, the photo-eye, the line status
 * panel, the emergency stops, the warning beacons and buzzers, and the bags that ride them. The incline's and decline's second pieces are in
 * {@link CsmTabTransitHidden}. See {@code assets/docs/CONVEYOR_SYSTEM.md}.
 *
 * @version 1.0
 * @since 2026.12
 */
@CsmTab.Load(order = 27, sub = 1)
public class CsmTabTransitConveyors extends CsmTab {

  @Override
  public String getTabId() {
    return "tabtransitconveyors";
  }

  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("conveyor_belt");
  }

  @Override
  public boolean getTabSearchable() {
    return true;
  }

  @Override
  public boolean getTabHidden() {
    return false;
  }

  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    // --- CsmTabTransitConveyors (gen_transit_conveyors.py --fragments) ---
    initTabBlock(new BlockConveyor("conveyor_belt", ConveyorType.BELT));
    initTabBlock(new BlockConveyor("conveyor_belt_guarded", ConveyorType.BELT_GUARDED));
    initTabBlock(new BlockConveyor("conveyor_belt_overhead", ConveyorType.BELT_OVERHEAD));
    initTabBlock(new BlockConveyor("conveyor_end_stop", ConveyorType.END_STOP));
    initTabBlock(new BlockConveyor("conveyor_feed_head", ConveyorType.FEED));
    initTabBlock(new BlockConveyor("conveyor_feed_head_makeup", ConveyorType.FEED));
    initTabBlock(new BlockConveyor("conveyor_feed_head_plain", ConveyorType.FEED));
    initTabBlock(new BlockConveyor("conveyor_accumulation_zone", ConveyorType.ACCUMULATION));
    initTabBlock(new BlockConveyor("conveyor_head_roller", ConveyorType.HEAD_ROLLER));
    initTabBlock(new BlockConveyor("conveyor_tail_roller", ConveyorType.TAIL_ROLLER));
    initTabBlock(new BlockConveyor("conveyor_wide_head_roller", ConveyorType.WIDE_HEAD_ROLLER));
    initTabBlock(new BlockConveyor("conveyor_wide_tail_roller", ConveyorType.WIDE_TAIL_ROLLER));
    initTabBlock(new BlockConveyor("conveyor_incline", ConveyorType.INCLINE_A));
    initTabBlock(new BlockConveyor("conveyor_decline", ConveyorType.DECLINE_A));
    initTabBlock(new BlockConveyor("conveyor_wide_incline", ConveyorType.WIDE_INCLINE_A));
    initTabBlock(new BlockConveyor("conveyor_wide_decline", ConveyorType.WIDE_DECLINE_A));
    initTabBlock(new BlockConveyor("conveyor_lift_up", ConveyorType.LIFT_UP));
    initTabBlock(new BlockConveyor("conveyor_lift_down", ConveyorType.LIFT_DOWN));
    initTabBlock(new BlockConveyor("conveyor_wide_belt", ConveyorType.WIDE_BELT));
    initTabBlock(new BlockConveyor("conveyor_wide_inside_corner", ConveyorType.WIDE_INSIDE_CORNER));
    initTabBlock(new BlockConveyor("conveyor_wide_outside_corner", ConveyorType.WIDE_OUTSIDE_CORNER));
    initTabBlock(new BlockConveyor("conveyor_gravity_rollers", ConveyorType.GRAVITY_ROLLER));
    initTabBlock(new BlockConveyor("conveyor_drop_chute", ConveyorType.CHUTE));
    initTabBlock(new BlockConveyor("conveyor_merge", ConveyorType.MERGE));
    initTabBlock(new BlockConveyor("conveyor_splitter", ConveyorType.SPLITTER));
    initTabBlock(new BlockConveyor("conveyor_diverter", ConveyorType.DIVERTER));
    initTabBlock(new BlockConveyor("conveyor_swing_diverter", ConveyorType.SWING_DIVERTER));
    initTabBlock(new BlockConveyor("conveyor_popup_diverter", ConveyorType.POPUP_DIVERTER));
    initTabBlock(new BlockConveyor("conveyor_right_angle_transfer", ConveyorType.TRANSFER));
    initTabBlock(new BlockConveyor("conveyor_tag_printer", ConveyorType.TAG_PRINTER));
    initTabBlock(new BlockConveyor("conveyor_tag_reader", ConveyorType.TAG_READER));
    initTabBlock(new BlockConveyor("conveyor_screening_machine", ConveyorType.SCREENING));
    initTabBlock(new BlockBaggageCarousel("conveyor_makeup_carousel"));
    initTabBlock(new BlockConveyorPhotoEye("conveyor_photo_eye"));
    initTabBlock(new BlockConveyorStatusPanel("conveyor_status_panel"));
    initTabBlock(new BlockConveyorEStop("conveyor_estop", false));
    initTabBlock(new BlockConveyorEStop("conveyor_pull_cord", true));
    initTabBlock(new BlockConveyorWarning("conveyor_beacon", BlockConveyorWarning.Kind.BEACON));
    initTabBlock(new BlockConveyorWarning("conveyor_buzzer", BlockConveyorWarning.Kind.BUZZER));
    initTabBlock(new BlockConveyorWarning("conveyor_beacon_buzzer", BlockConveyorWarning.Kind.COMBO));
    initTabBlock(new BlockBagProp("baggage_suitcase_large_black", new double[]{4, 0, 5.5, 12, 13, 10.5}));
    initTabBlock(new BlockBagProp("baggage_suitcase_large_red", new double[]{4, 0, 5.5, 12, 13, 10.5}));
    initTabBlock(new BlockBagProp("baggage_suitcase_large_blue", new double[]{4, 0, 5.5, 12, 13, 10.5}));
    initTabBlock(new BlockBagProp("baggage_suitcase_carryon_silver", new double[]{5, 0, 6, 11, 10, 10}));
    initTabBlock(new BlockBagProp("baggage_suitcase_carryon_teal", new double[]{5, 0, 6, 11, 10, 10}));
    initTabBlock(new BlockBagProp("baggage_suitcase_carryon_purple", new double[]{5, 0, 6, 11, 10, 10}));
    initTabBlock(new BlockBagProp("baggage_duffel", new double[]{2, 0, 5, 14, 5, 11}));
    initTabBlock(new BlockBagProp("baggage_backpack", new double[]{4.5, 0, 6, 11.5, 9, 10}));
    initTabBlock(new BlockBagProp("baggage_garment_bag", new double[]{2, 0, 4, 14, 2.5, 12}));
    initTabBlock(new BlockBagProp("baggage_golf_bag", new double[]{1, 0, 5, 15, 5, 11}));
    initTabBlock(new BlockBagProp("baggage_box", new double[]{3, 0, 3, 13, 8, 13}));
    initTabBlock(new BlockBagProp("baggage_tote_bin", new double[]{2, 0, 3, 14, 6, 13}));
  }
}
