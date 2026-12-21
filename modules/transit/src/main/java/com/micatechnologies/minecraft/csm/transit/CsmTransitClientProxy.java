package com.micatechnologies.minecraft.csm.transit;

import com.micatechnologies.minecraft.csm.codeutils.CsmLifecycleHooks;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntityFlightBoard;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntityFlightBoardLarge;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntityFlightBoardLargeRenderer;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntityFlightBoardRenderer;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntitySplitFlapBoard;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntitySplitFlapBoardRenderer;
import com.micatechnologies.minecraft.csm.transit.arrival.TileEntityBusArrivalBoard;
import com.micatechnologies.minecraft.csm.transit.arrival.TileEntityBusArrivalBoardRenderer;
import com.micatechnologies.minecraft.csm.transit.board.BusBoardAnnouncer;
import com.micatechnologies.minecraft.csm.transit.board.BusStation;
import com.micatechnologies.minecraft.csm.transit.board.TileEntityBusBayDisplay;
import com.micatechnologies.minecraft.csm.transit.board.TileEntityBusBayDisplayRenderer;
import com.micatechnologies.minecraft.csm.transit.board.TileEntityBusDepartureBoard;
import com.micatechnologies.minecraft.csm.transit.board.TileEntityBusDepartureBoardRenderer;
import com.micatechnologies.minecraft.csm.transit.platform.TileEntityPlatformClock;
import com.micatechnologies.minecraft.csm.transit.platform.TileEntityPlatformClockRenderer;
import com.micatechnologies.minecraft.csm.transit.stop.TileEntityBusArrivalDisplay;
import com.micatechnologies.minecraft.csm.transit.stop.TileEntityBusArrivalDisplayRenderer;
import com.micatechnologies.minecraft.csm.transit.stop.TileEntityBusStopFlag;
import com.micatechnologies.minecraft.csm.transit.stop.TileEntityBusStopFlagRenderer;
import com.micatechnologies.minecraft.csm.transit.conveyor.BagTagTooltip;
import com.micatechnologies.minecraft.csm.transit.conveyor.TileEntityConveyorGate;
import com.micatechnologies.minecraft.csm.transit.conveyor.TileEntityConveyorGateRenderer;
import com.micatechnologies.minecraft.csm.transit.conveyor.TileEntityConveyorStatusPanel;
import com.micatechnologies.minecraft.csm.transit.conveyor.TileEntityConveyorStatusPanelRenderer;
import com.micatechnologies.minecraft.csm.transit.conveyor.EntityBaggage;
import com.micatechnologies.minecraft.csm.transit.conveyor.RenderBaggage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The transit module's proxy on the client: the renderers for the bus stop flag's route numbers,
 * the arrival display's text, the platform clock's hands, the flight information boards' screens
 * and the bus departure boards' and bay displays' screens, the bags riding conveyors (drawn at bag size), and the departure boards' spoken announcements (only when Text to Speech is installed).
 * Everything else is drawn from baked models.
 *
 * @since 2026.9
 */
public class CsmTransitClientProxy extends CsmTransitCommonProxy {

  @Override
  public void preInit(FMLPreInitializationEvent event) {
    super.preInit(event);
    RenderingRegistry.registerEntityRenderingHandler(EntityBaggage.class, RenderBaggage::new);
    // before the first stitch, which comes between pre-initialization and initialization
    MinecraftForge.EVENT_BUS.register(new TileEntitySplitFlapBoardRenderer.Sprites());
  }

  @Override
  public void init(FMLInitializationEvent event) {
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityBusStopFlag.class,
        new TileEntityBusStopFlagRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityBusArrivalDisplay.class,
        new TileEntityBusArrivalDisplayRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityPlatformClock.class,
        new TileEntityPlatformClockRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityFlightBoard.class,
        new TileEntityFlightBoardRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntitySplitFlapBoard.class,
        new TileEntitySplitFlapBoardRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityFlightBoardLarge.class,
        new TileEntityFlightBoardLargeRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityBusDepartureBoard.class,
        new TileEntityBusDepartureBoardRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityBusBayDisplay.class,
        new TileEntityBusBayDisplayRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityBusArrivalBoard.class,
        new TileEntityBusArrivalBoardRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityConveyorGate.class,
        new TileEntityConveyorGateRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityConveyorStatusPanel.class,
        new TileEntityConveyorStatusPanelRenderer());
    MinecraftForge.EVENT_BUS.register(new BagTagTooltip());
    BusBoardAnnouncer announcer = new BusBoardAnnouncer();
    MinecraftForge.EVENT_BUS.register(announcer);
    CsmLifecycleHooks.onClientDisconnect(() -> {
      BusStation.clear();
      announcer.clear();
    });
    MinecraftForge.EVENT_BUS.register(new WorldUnloadListener());
  }

  /** Drops what the client keeps per world when that world goes, as on a dimension change. */
  public static final class WorldUnloadListener {

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
      if (event.getWorld().isRemote) {
        BusStation.forget(event.getWorld());
      }
    }
  }
}
