package com.micatechnologies.minecraft.csm.roads;

import com.micatechnologies.minecraft.csm.CsmNetwork;
import com.micatechnologies.minecraft.csm.Tags;
import com.micatechnologies.minecraft.csm.codeutils.ICsmProxy;
import com.micatechnologies.minecraft.csm.codeutils.CsmLifecycleHooks;
import com.micatechnologies.minecraft.csm.codeutils.gui.CsmGuiRegistry;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.DynamicGuideSignUpdateHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.DynamicGuideSignUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.DynamicStreetSignUpdateHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.DynamicStreetSignUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityPortableMessageSignUpdateHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityPortableMessageSignUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityVariableSpeedLimitUpdateHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityVariableSpeedLimitUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.LaneControlSignalConfigPacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.LaneControlSignalConfigPacketHandler;
import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import com.micatechnologies.minecraft.csm.trafficaccessories.LaneControlControllerConfigPacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.LaneControlControllerConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.RadarSpeedSignConfigPacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.RadarSpeedSignConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.SchoolZoneBeaconConfigPacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.SchoolZoneBeaconConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityBarricadeRenderer;
import com.micatechnologies.minecraft.csm.trafficaccessories.TrafficAccessoriesGuiProvider;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.SpanWireMountConfigPacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.SpanWireMountConfigPacketHandler;
import com.micatechnologies.minecraft.csm.streetscape.ParkingMeterActionPacket;
import com.micatechnologies.minecraft.csm.streetscape.ParkingMeterActionPacketHandler;
import com.micatechnologies.minecraft.csm.streetscape.MailboxActionPacket;
import com.micatechnologies.minecraft.csm.streetscape.MailboxActionPacketHandler;
import com.micatechnologies.minecraft.csm.streetscape.ParkingMeterSettingsPacket;
import com.micatechnologies.minecraft.csm.streetscape.ParkingMeterSettingsPacketHandler;
import com.micatechnologies.minecraft.csm.streetscape.ParkingPaymentSum;
import com.micatechnologies.minecraft.csm.streetscape.StreetscapeGuiProvider;
import com.micatechnologies.minecraft.csm.roadpaint.RoadPaintFabricatorRules;
import com.micatechnologies.minecraft.csm.streetscape.StreetscapeFabricatorRules;
import com.micatechnologies.minecraft.csm.streetscape.UtilityBoxLabelPacket;
import com.micatechnologies.minecraft.csm.streetscape.UtilityBoxLabelPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.APSSoundPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.InRoadwayLightConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.InRoadwayLightConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.APSSoundPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.AdvancedSignalControllerConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.AdvancedSignalControllerConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.AdvancedSignalControllerPlanImportPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.AdvancedSignalControllerPlanImportPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.CommandCsmSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.BlankoutBoxConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.BlankoutBoxConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockOverheightDetectionSensor;
import com.micatechnologies.minecraft.csm.trafficsignals.CrosswalkAppearancePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.CrosswalkAppearancePacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.CrosswalkConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.CrosswalkConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.RoadsSounds;
import com.micatechnologies.minecraft.csm.trafficsignals.RrfbConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.RrfbConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SensorConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SensorConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalControllerConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalControllerConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalControllerPastePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalControllerPastePacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalControllerSetValuePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalControllerSetValuePacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.MountColorPastePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.MountColorPastePacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.PushButtonStreetNameEditPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.PushButtonStreetNameEditPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.PushButtonStreetNamePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.PushButtonStreetNamePacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadAppearancePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadAppearancePacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadSectionConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadSectionConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.TrafficSignalsFabricatorRules;
import com.micatechnologies.minecraft.csm.trafficsignals.TrafficSignalsGuiProvider;
import com.micatechnologies.minecraft.csm.trafficsigns.MileMarkerConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsigns.MileMarkerConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsigns.RouteMarkerConfigPacket;
import com.micatechnologies.minecraft.csm.trafficsigns.RouteMarkerConfigPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsigns.TrafficSignsGuiProvider;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.Logger;

/**
 * The CSM: Roads &amp; Traffic module — traffic signals, traffic accessories and road signs.
 *
 * <p>A module's mod container exists so that Forge serves the module jar's {@code assets/csm}
 * resources and shows it in the mod list. Content registration is entirely Core's: the creative
 * tab classes in this jar are discovered by {@code CsmTab.initTabs} through the ASM data table,
 * their blocks register themselves with {@code CsmRegistry} as they are constructed, and Core's
 * registry-event listeners hand them to Forge under the {@code csm} namespace. Nothing here may
 * call a Forge registry directly.</p>
 *
 * <p>The dependency pins Core to this exact version. Every module jar is built from the same
 * tree and released together; a mismatch is a broken install and should fail at startup rather
 * than somewhere subtle later.</p>
 */
@Mod(modid = CsmRoads.MOD_ID,
     name = CsmRoads.MOD_NAME,
     version = Tags.VERSION,
     dependencies = "required-after:csm@[" + Tags.VERSION + "]",
     acceptedMinecraftVersions = "[1.12.2]")
public class CsmRoads {

  public static final String MOD_ID = "csm_roads";
  public static final String MOD_NAME = "CSM: Roads & Traffic";

  @SidedProxy(clientSide = "com.micatechnologies.minecraft.csm.roads.CsmRoadsClientProxy",
              serverSide = "com.micatechnologies.minecraft.csm.roads.CsmRoadsCommonProxy")
  public static ICsmProxy proxy;

  /**
   * This module's network channel. Its packets are registered below, in a fixed order, so
   * their discriminators are the same on every client and server regardless of which other
   * modules are installed.
   *
   * @since 2026.9
   */
  public static final CsmNetwork NETWORK = CsmNetwork.create(MOD_ID);

  @Mod.Instance(MOD_ID)
  public static CsmRoads instance;

  private static Logger logger;

  public static Logger getLogger() {
    return logger;
  }

  @Mod.EventHandler
  public void preInit(FMLPreInitializationEvent event) {
    logger = event.getModLog();
    logger.info("Pre-initializing " + MOD_NAME + " v" + Tags.VERSION);

    CsmGuiRegistry.register(new TrafficSignalsGuiProvider());
    CsmGuiRegistry.register(new TrafficAccessoriesGuiProvider());
    CsmGuiRegistry.register(new TrafficSignsGuiProvider());
    CsmGuiRegistry.register(new StreetscapeGuiProvider());

    // Safe here: Fabricator costs are first read at post-initialization and thereafter only
    // when a Fabricator GUI is opened, both after every mod's pre-initialization.
    CsmFabricatorCosts.registerRule(TrafficSignalsFabricatorRules.TAB_ID,
        TrafficSignalsFabricatorRules::price);
    CsmFabricatorCosts.registerRule(StreetscapeFabricatorRules.TAB_ID,
        StreetscapeFabricatorRules::price);
    CsmFabricatorCosts.registerRule(RoadPaintFabricatorRules.TAB_ID,
        RoadPaintFabricatorRules::price);

    // A lambda, not APSSoundPacketHandler::stopAllSounds: that method is @SideOnly(CLIENT), so
    // it is stripped from the class on a dedicated server and a method reference — which
    // resolves the method as soon as it is created — would fail there. A lambda resolves the
    // call only when it runs, and the client disconnect hooks only ever run on the client.
    CsmLifecycleHooks.onClientDisconnect(() -> APSSoundPacketHandler.stopAllSounds());
    // The barricade's sign panels hold atlas sprites; a lambda for the same reason as above.
    CsmLifecycleHooks.onClientDisconnect(() -> TileEntityBarricadeRenderer.clearSignPanels());
    CsmLifecycleHooks.onPlayerLoggedOut(BlockOverheightDetectionSensor::clearPendingPairing);

    // The packet order here fixes this channel's discriminators; only append to it.
    NETWORK.registerMessage(
        APSSoundPacketHandler.class,
        APSSoundPacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        SignalHeadConfigPacketHandler.class,
        SignalHeadConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SignalHeadSectionConfigPacketHandler.class,
        SignalHeadSectionConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SignalHeadAppearancePacketHandler.class,
        SignalHeadAppearancePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SensorConfigPacketHandler.class,
        SensorConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        CrosswalkConfigPacketHandler.class,
        CrosswalkConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        BlankoutBoxConfigPacketHandler.class,
        BlankoutBoxConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SpanWireMountConfigPacketHandler.class,
        SpanWireMountConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        LaneControlSignalConfigPacketHandler.class,
        LaneControlSignalConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SignalControllerConfigPacketHandler.class,
        SignalControllerConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SignalControllerSetValuePacketHandler.class,
        SignalControllerSetValuePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        AdvancedSignalControllerConfigPacketHandler.class,
        AdvancedSignalControllerConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        TileEntityPortableMessageSignUpdateHandler.class,
        TileEntityPortableMessageSignUpdatePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        TileEntityVariableSpeedLimitUpdateHandler.class,
        TileEntityVariableSpeedLimitUpdatePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        DynamicGuideSignUpdateHandler.class,
        DynamicGuideSignUpdatePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        DynamicStreetSignUpdateHandler.class,
        DynamicStreetSignUpdatePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        CrosswalkAppearancePacketHandler.class,
        CrosswalkAppearancePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        RrfbConfigPacketHandler.class,
        RrfbConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SchoolZoneBeaconConfigPacketHandler.class,
        SchoolZoneBeaconConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        RadarSpeedSignConfigPacketHandler.class,
        RadarSpeedSignConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        InRoadwayLightConfigPacketHandler.class,
        InRoadwayLightConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        LaneControlControllerConfigPacketHandler.class,
        LaneControlControllerConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        RouteMarkerConfigPacketHandler.class,
        RouteMarkerConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        UtilityBoxLabelPacketHandler.class,
        UtilityBoxLabelPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        ParkingMeterActionPacketHandler.class,
        ParkingMeterActionPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        ParkingMeterSettingsPacketHandler.class,
        ParkingMeterSettingsPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        MailboxActionPacketHandler.class,
        MailboxActionPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        MileMarkerConfigPacketHandler.class,
        MileMarkerConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        AdvancedSignalControllerPlanImportPacketHandler.class,
        AdvancedSignalControllerPlanImportPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        MountColorPastePacketHandler.class,
        MountColorPastePacket.class,
        Side.SERVER);
    // A US push button's street name (R10-3f to R10-3i): the editor's name to the server, and
    // the server's word to open the editor once the configuration tool lands on such a plate.
    NETWORK.registerMessage(
        PushButtonStreetNamePacketHandler.class,
        PushButtonStreetNamePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        PushButtonStreetNameEditPacketHandler.class,
        PushButtonStreetNameEditPacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        SignalControllerPastePacketHandler.class,
        SignalControllerPastePacket.class,
        Side.SERVER);

    // /csm signal export|import: whole ADVANCED plans as JSON files in the world folder.
    com.micatechnologies.minecraft.csm.CommandCsm.registerSubcommand("signal",
        new CommandCsmSignal());

    // Hand this module's sound names to Core's registrar. Forge runs every mod's
    // pre-initialization before it fires the sound registry event, so Core sees the complete
    // union when it creates the sound events.
    RoadsSounds.registerSounds();
    proxy.preInit(event);
  }

  /**
   * Parking meters take money through SUM's economy when SUM is installed and allows it. SUM
   * attaches its economy in its own server-starting handler, and SUM loads after CSM, so asking
   * in this module's server-starting handler is too early: the handle is asked for once the
   * server has started, after every mod's.
   */
  @Mod.EventHandler
  public void serverStarted(FMLServerStartedEvent event) {
    ParkingPaymentSum.acquire();
  }

  @Mod.EventHandler
  public void serverStopping(FMLServerStoppingEvent event) {
    ParkingPaymentSum.release();
  }

  @Mod.EventHandler
  public void init(FMLInitializationEvent event) {
    // Client: bind this module's tile-entity renderers. Server: nothing.
    proxy.init(event);
  }
}
