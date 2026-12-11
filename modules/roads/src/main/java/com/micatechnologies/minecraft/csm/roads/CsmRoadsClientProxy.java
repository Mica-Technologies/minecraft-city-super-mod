package com.micatechnologies.minecraft.csm.roads;

import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * Client proxy for the Roads & Traffic module: binds this module's tile-entity special renderers (and any
 * client-only overlays) once Forge reaches initialization. These bindings used to live in Core's
 * client proxy; they are here so Core never names a class that belongs to a module.
 */
public class CsmRoadsClientProxy extends CsmRoadsCommonProxy {

  /**
   * The mile markers' baked models and glyph sheet: their handlers must be on the bus before the
   * first model bake, which comes before initialization.
   */
  @Override
  public void preInit(FMLPreInitializationEvent event) {
    com.micatechnologies.minecraft.csm.trafficsigns.MileMarkerModels.register();
    // The concrete poles' ends, unlisted, drawn from the blockstate's variants for them
    com.micatechnologies.minecraft.csm.trafficaccessories.ConcretePoleModels.register();
    // The push buttons' sign plates, swapped onto the plate's quads by the chosen design
    com.micatechnologies.minecraft.csm.trafficsignals.PushButtonPlateModels.register();
    // Sensors and preempt detectors, turned by their tilt about their mount
    com.micatechnologies.minecraft.csm.trafficsignals.DeviceTiltModels.register();
  }

  @Override
  public void init(FMLInitializationEvent event) {
    // A parking gate's arm, swung by its tile entity (#302)
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.streetscape.TileEntityParkingGate.class,
        new com.micatechnologies.minecraft.csm.streetscape.TileEntityParkingGateRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficsigns.TileEntityDynamicRouteMarkerSign.class,
        new com.micatechnologies.minecraft.csm.trafficsigns.TileEntityDynamicRouteMarkerSignRenderer());
    // Both street name blades are drawn by the dynamic street sign's renderer -- they are
    // that sign's document on a post-top bracket, not a second kind of sign.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficsigns.TileEntityStreetNameBladeClamp.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicStreetSignRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficsigns.TileEntityStreetNameBladeCross.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicStreetSignRenderer());
    // Bind the TESR to the TileEntity
    ClientRegistry.bindTileEntitySpecialRenderer(com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead.class, new com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHeadRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySchoolZoneBeacon.class, new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySchoolZoneBeaconRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityRadarSpeedSign.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityRadarSpeedSignRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySignalBackplate.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySignalBackplateRenderer());
    // A US push button's typed street name, on the street-name plates only: every other button's
    // tile entity declines to render (shouldRenderInPass), so they cost nothing.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalAPS.class,
        new com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalAPSRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignal.class, new com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNew.class, new com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNewRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(com.micatechnologies.minecraft.csm.trafficsignals.TileEntityBlankoutBox.class, new com.micatechnologies.minecraft.csm.trafficsignals.TileEntityBlankoutBoxRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityLaneControlSignal.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityLaneControlSignalRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityRailroadCrossingGate.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityRailroadCrossingGateRenderer());
    // Span wire: both ends of every cable segment draw their own piece, so both attachment
    // kinds get the same renderer behaviour bound to their own tile entity type.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireAnchor.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireAnchorRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireHanger.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireHangerRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireClusterMount.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireClusterMountRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySignalClusterHanger.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySignalClusterHangerRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySignalClusterPedestal.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySignalClusterPedestalRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireDisconnectBox.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySpanWireHangerRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.bridgecable.TileEntityBridgeCableAnchor.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.bridgecable.TileEntityBridgeCableAnchorRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficLightMountKit.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficLightMountKitRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficLightCover.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficLightCoverRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityPortableMessageSign.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityPortableMessageSignRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityOverheadMessageSign.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityOverheadMessageSignRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityVariableSpeedLimit.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityPortableSpeedLimitRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityOverheadSpeedLimit.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityOverheadSpeedLimitRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityPoleMountSpeedLimit.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityPoleMountSpeedLimitRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicGuideSign.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicGuideSignRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicStreetSign.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityDynamicStreetSignRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficBeacon.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficBeaconRenderer());

    // A barricade draws whatever it is carrying: warning lights, and any mounted sign.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityBarricade.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityBarricadeRenderer());
    // The sign panels it reads hold atlas sprites, which a resource reload replaces.
    net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityBarricadeRenderer.Events());

    // The arrow board draws its own mast, panel and animated lamp grid.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityArrowBoard.class,
        new com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityArrowBoardRenderer());

    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTattleTaleBeacon.class,
        new com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTattleTaleBeaconRenderer());

    // A utility box's ID number decal.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.streetscape.TileEntityUtilityBoxLabel.class,
        new com.micatechnologies.minecraft.csm.streetscape.TileEntityUtilityBoxLabelRenderer());
    // A parking meter's dial, LCD or pay station screen.
    ClientRegistry.bindTileEntitySpecialRenderer(
        com.micatechnologies.minecraft.csm.streetscape.TileEntityParkingMeter.class,
        new com.micatechnologies.minecraft.csm.streetscape.TileEntityParkingMeterRenderer());
  }
}
