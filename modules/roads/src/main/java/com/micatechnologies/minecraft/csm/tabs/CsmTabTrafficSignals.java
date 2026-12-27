package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableCrosswalkSignalDouble;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableCrosswalkSignalSingle;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableCrosswalkSignalSingle12Inch;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableCrosswalkTweeter;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableHawkSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableRampMeterOnSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableRrfb;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockInRoadwayWarningLight;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableTattleTaleBeacon;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableTrafficSignalTrainController;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockBlankoutBox;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockOverheightDetectionSensor;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockPreemptDetector;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockTrafficLightSensor;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockTrafficLightSensorAngled;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockTrafficSignalPatternSwitch;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockPreemptDetectorPole;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockPreemptDetectorSpan;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockTrafficSignalController;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockTrafficSignalControllerPole;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSensorZoneTool;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalVisibilityProgrammer;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalConfigurationTool;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalHeadConfigTool;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalLinkTool;
import com.micatechnologies.minecraft.csm.trafficsignals.TrafficSignalBlocks;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlockTrafficSignalAPSCampbell;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlockTrafficSignalAPSEuro;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlockTrafficSignalAPSPolara;
import net.minecraft.block.Block;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for traffic signal blocks.
 *
 * @version 1.0
 */
@CsmTab.Load(order = 10)
public class CsmTabTrafficSignals extends CsmTab {

  /**
   * Gets the ID (unique identifier) of the tab.
   *
   * @return the ID of the tab
   *
   * @since 1.0
   */
  @Override
  public String getTabId() {
    return "tabtrafficsignals";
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
    return CsmRegistry.getBlock("controllableverticalsolidsignal");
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
    initTabBlock(BlockControllableCrosswalkSignalSingle.class,
        fmlPreInitializationEvent); // New custom-rendered crosswalk signal (symbol)
    initTabBlock(BlockControllableCrosswalkSignalDouble.class,
        fmlPreInitializationEvent); // New custom-rendered crosswalk signal (text)
    initTabBlock(BlockControllableCrosswalkSignalSingle12Inch.class,
        fmlPreInitializationEvent); // New custom-rendered crosswalk signal (12-inch single)
    initTabBlock(new BlockTrafficSignalAPSCampbell("controllablecrosswalkbuttonaudible"));
    initTabBlock(new BlockTrafficSignalAPSPolara("controllablecrosswalkbuttonautomated"));
    initTabBlock(new BlockTrafficSignalAPSCampbell("controllablecrosswalkbuttonfemale"));
    initTabBlock(new BlockTrafficSignalAPSPolara("controllablecrosswalkbuttonmale"));
    initTabBlock(new BlockTrafficSignalAPSEuro("controllablecrosswalkbuttoneuro"));
    initTabBlock(new BlockTrafficSignalAPSEuro("controllablecrosswalkbuttoneurobike"));
    initTabBlock(new BlockControllableCrosswalkTweeter("controllablecrosswalktweeter1", "csm:crosswalk_cookoo_1"));
    initTabBlock(new BlockControllableCrosswalkTweeter("controllablecrosswalktweeter2", "csm:crosswalk_cookoo_2"));
    // Factory-created signal head blocks (from TrafficSignalBlocks)
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_MAIN_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_MAIN_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_SECONDARY_LEFT_FYA_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_SECONDARY_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_SECONDARY_RIGHT_FYA_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_SECONDARY_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_SECONDARY_BIMODAL_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.DOGHOUSE_SECONDARY_BIMODAL_RIGHT_SIGNAL);
    initTabBlock(BlockControllableHawkSignal.class,
        fmlPreInitializationEvent); // ControllableHawkSignal
    // Beside the HAWK: the other pedestrian-activated beacon for an uncontrolled crossing.
    initTabBlock(BlockControllableRrfb.class, fmlPreInitializationEvent); // ControllableRrfb
    initTabBlock(BlockInRoadwayWarningLight.class, fmlPreInitializationEvent);
    initTabBlock(new BlockControllableRampMeterOnSignal("controllablerampmeteronsignalleftmount",
        RotationUtils.box16(0, 0, 4, 20, 20, 12)));
    initTabBlock(new BlockControllableRampMeterOnSignal("controllablerampmeteronsignalmount",
        RotationUtils.box16(0, 0, 6, 16, 20, 22)));
    initTabBlock(new BlockControllableRampMeterOnSignal("controllablerampmeteronsignalrightmount",
        RotationUtils.box16(-4, 0, 4, 16, 20, 12)));
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_GREEN);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_RED);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW);
    initTabBlock(TrafficSignalBlocks.SINGLE_SOLID_SIGNAL_YELLOW_ADVANCE_FLASH);
    initTabBlock(BlockControllableTattleTaleBeacon.class,
        fmlPreInitializationEvent); // ControllableTattleTaleBeacon
    initTabBlock(BlockControllableTrafficSignalTrainController.class,
        fmlPreInitializationEvent); // ControllableTrafficSignalTrainController
    initTabBlock(TrafficSignalBlocks.VERTICAL_AHEAD_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_AHEAD_SIGNAL8812_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIKE_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIKE_SIGNAL8_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIKE_SIGNAL8_INCH_BLACK);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIKE_SIGNAL4_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_HYBRID_LEFT_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_HYBRID_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIMODAL_YELLOW_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIMODAL_YELLOW_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIMODAL_GREEN_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_BIMODAL_GREEN_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_ADD_ON_FYA_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_DOUBLE_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_SIGNAL8812_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_SIGNAL_LED);
    initTabBlock(TrafficSignalBlocks.VERTICAL_LEFT_SIGNAL_SOLID_RED);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RAIL_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_TRANSIT_THROUGH_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT2_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_ADD_ON_FYA_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_DOUBLE_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_FLASH_YELLOW_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_QUEUE_JUMP_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_FLASH_YELLOW_SR_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_FLASH_YELLOW_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_RIGHT_SIGNAL8812_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_FLASH_GREEN_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_FLASH_RED_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_FLASH_YELLOW_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL1288_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL2_SECTION);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_200);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_300_200);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_LEFT);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_RIGHT);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_AHEAD);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_BIKE);
    initTabBlock(TrafficSignalBlocks.EURO_SIGNAL_REPEATER);
    initTabBlock(TrafficSignalBlocks.EURO_PEDESTRIAN_SIGNAL);
    initTabBlock(TrafficSignalBlocks.EURO_PEDESTRIAN_SIGNAL_FLASHING_GREEN);
    initTabBlock(TrafficSignalBlocks.EURO_PEDESTRIAN_SIGNAL_REPEATER);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL8812_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL8_INCH);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_NO_RED_VISOR);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_NO_VISORS);
    initTabBlock(TrafficSignalBlocks.VERTICAL_SOLID_SIGNAL_REVERSED);
    initTabBlock(TrafficSignalBlocks.VERTICAL_UP_LEFT_ADD_ON_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_UP_LEFT_SIGNAL);
    initTabBlock(TrafficSignalBlocks.VERTICAL_UTURN_SIGNAL);
    initTabBlock(new BlockTrafficSignalAPSCampbell("controllablecrosswalkbuttonpsgray"));
    initTabBlock(new BlockTrafficLightSensor("trafficlightsensor",
        new AxisAlignedBB(0.34, 0.06, 0.30, 0.66, 2.60, 1.05), 0.5f, 0.82f));
    // GridSmart FE3
    initTabBlock(new BlockTrafficLightSensorAngled("trafficlightsensorbell",
        new AxisAlignedBB(0.28, -0.55, -0.80, 0.72, 2.95, 1.12), 0.5f, 1.05f));
    // A buried loop: nothing to aim, so it does not tilt
    initTabBlock(new BlockTrafficLightSensor("trafficlightsensorbelowground",
        Block.FULL_BLOCK_AABB, (float[]) null));
    initTabBlock(new BlockTrafficLightSensor.PoleIgnored("trafficlightsensorbox",
        new AxisAlignedBB(0.36, -0.34, -0.16, 0.64, 0.40, 0.66), 0.5f, 0.445f));
    initTabBlock(new BlockTrafficLightSensorAngled("trafficlightsensormodern",
        new AxisAlignedBB(0.34, 0.06, 0.34, 0.66, 2.15, 1.05), 0.5f, 0.82f));
    initTabBlock(new BlockTrafficLightSensor("trafficlightsensorshort",
        new AxisAlignedBB(0.34, 0.06, 0.36, 0.66, 1.52, 1.05), 0.5f, 0.82f));
    // FLIR TrafiCam
    initTabBlock(new BlockTrafficLightSensor.PoleIgnored("trafficlightsensortinycam",
        new AxisAlignedBB(0.36, -0.50, 0.20, 0.64, 0.40, 0.68), 0.5f, 0.5f));
    // FLIR TrafiRadar
    initTabBlock(new BlockTrafficLightSensor.PoleIgnored("trafficlightsensortrafiradar",
        new AxisAlignedBB(0.36, -0.50, 0.26, 0.64, 0.58, 0.68), 0.5f, 0.5f));
    // Iteris Vantage Vector
    initTabBlock(new BlockTrafficLightSensor.PoleIgnored("trafficlightsensorvantagevector",
        new AxisAlignedBB(0.20, -0.50, 0.20, 0.80, 0.52, 0.72), 0.5f, 0.48f));
    initTabBlock(new BlockTrafficLightSensorAngled("trafficlightsensormiovision360",
        new AxisAlignedBB(0.26, -0.25, -0.06, 0.74, 1.40, 1.08), 0.5f, 1.0f));
    initTabBlock(new BlockTrafficLightSensorAngled("trafficlightsensormiovision360tall",
        new AxisAlignedBB(0.26, -0.45, 0.00, 0.74, 4.65, 1.08), 0.5f, 1.0f));
    initTabBlock(BlockBlankoutBox.class, fmlPreInitializationEvent); // BlankoutBox
    initTabBlock(BlockOverheightDetectionSensor.class,
        fmlPreInitializationEvent); // OverheightDetectionSensor
    initTabBlock(BlockPreemptDetector.class,
        fmlPreInitializationEvent); // PreemptDetector
    initTabBlock(BlockPreemptDetectorSpan.class,
        fmlPreInitializationEvent); // PreemptDetectorSpan (span wire)
    initTabBlock(BlockPreemptDetectorPole.class,
        fmlPreInitializationEvent); // PreemptDetectorPole (pole side)
    initTabBlock(new BlockTrafficSignalController("signalcontroller")); // TrafficSignalController
    initTabBlock(BlockTrafficSignalPatternSwitch.class,
        fmlPreInitializationEvent); // TrafficSignalPatternSwitch (ADVANCED pattern select)
    // The same controller in a pole or wall cabinet (#360), one per pole colour
    initTabBlock(new BlockTrafficSignalControllerPole("signalcontroller_pole_galvanized"));
    initTabBlock(new BlockTrafficSignalControllerPole("signalcontroller_pole_black"));
    initTabBlock(new BlockTrafficSignalControllerPole("signalcontroller_pole_green"));
    initTabBlock(new BlockTrafficSignalControllerPole("signalcontroller_pole_brown"));
    initTabItem(ItemSensorZoneTool.class, fmlPreInitializationEvent); // Sensor Zone Tool
    initTabItem(ItemSignalLinkTool.class, fmlPreInitializationEvent); // Signal Link Tool
    initTabItem(ItemSignalConfigurationTool.class,
        fmlPreInitializationEvent); // SignalConfigurationTool
    initTabItem(ItemSignalHeadConfigTool.class,
        fmlPreInitializationEvent); // SignalHeadConfigTool
    initTabItem(ItemSignalVisibilityProgrammer.class,
        fmlPreInitializationEvent); // SignalVisibilityProgrammer
  }
}
