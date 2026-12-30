package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.CsmNetwork;
import com.micatechnologies.minecraft.csm.Tags;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.CommandEscalator;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorBuildPacket;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorChangePacket;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorFabricatorRules;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorRideHandler;
import com.micatechnologies.minecraft.csm.buildingmaterials.plaques.AddressPlaquePacket;
import com.micatechnologies.minecraft.csm.buildingmaterials.stairs.StairsRailingsFabricatorRules;
import com.micatechnologies.minecraft.csm.codeutils.ICsmProxy;
import com.micatechnologies.minecraft.csm.codeutils.gui.CsmGuiRegistry;
import com.micatechnologies.minecraft.csm.constructionsite.BuildingGuiProvider;
import com.micatechnologies.minecraft.csm.constructionsite.CraneCollision;
import com.micatechnologies.minecraft.csm.constructionsite.CraneHeadConfigPacket;
import com.micatechnologies.minecraft.csm.constructionsite.CraneHeadConfigPacketHandler;
import com.micatechnologies.minecraft.csm.constructionsite.ScaffoldRailCollision;
import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.Logger;

/**
 * The CSM: Building Materials module — the block, stair, slab and fence sets the rest of a city
 * is built out of.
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
@Mod(modid = CsmBuilding.MOD_ID,
     name = CsmBuilding.MOD_NAME,
     version = Tags.VERSION,
     dependencies = "required-after:csm@[" + Tags.VERSION + "]",
     acceptedMinecraftVersions = "[1.12.2]")
public class CsmBuilding {

  public static final String MOD_ID = "csm_building";
  public static final String MOD_NAME = "CSM: Building Materials";

  @SidedProxy(
      clientSide = "com.micatechnologies.minecraft.csm.buildingmaterials.CsmBuildingClientProxy",
      serverSide = "com.micatechnologies.minecraft.csm.buildingmaterials.CsmBuildingCommonProxy")
  public static ICsmProxy proxy;

  /**
   * This module's network channel. Its packets are registered in {@link #preInit}, in a fixed
   * order and only ever appended to, so their discriminators match on every client and server.
   *
   * @since 2026.9
   */
  public static final CsmNetwork NETWORK = CsmNetwork.create(MOD_ID);

  @Mod.Instance(MOD_ID)
  public static CsmBuilding instance;

  private static Logger logger;

  public static Logger getLogger() {
    return logger;
  }

  @Mod.EventHandler
  public void preInit(FMLPreInitializationEvent event) {
    logger = event.getModLog();
    logger.info("Pre-initializing " + MOD_NAME + " v" + Tags.VERSION);
    // Safe here: Fabricator costs are first read at post-initialization.
    CsmFabricatorCosts.registerRule(StairsRailingsFabricatorRules.TAB_ID,
        StairsRailingsFabricatorRules::price);
    CsmFabricatorCosts.registerRule(EscalatorFabricatorRules.TAB_ID,
        EscalatorFabricatorRules::price);
    // Escalators and moving walkways carry whoever stands on them. Both sides: a player is
    // carried by its own client, everything else by the server.
    EscalatorRideHandler.register();
    // Guardrail collision that a jump would otherwise clear. Both sides, so they agree.
    ScaffoldRailCollision.register();
    // A tower crane's deck, walkways and cab, which its renderer draws but no block backs.
    CraneCollision.register();
    // A click that went through a door's cell does not place the held block beyond it.
    DoorClickThrough.register();
    // A world that had Macaw's Doors or Windows: their blocks and items become CSM's.
    MacawsMigrationHandler.register();
    // Automatic sliding doors open as a player approaches (their header sensor).
    AutoDoorSensors.register();
    // Other modules' doors (the holding cell door) link to the door controls and keypad locks.
    DoorControlService.register();
    CsmGuiRegistry.register(new BuildingGuiProvider());
    // The packet order here fixes this channel's discriminators; only append to it.
    NETWORK.registerMessage(CraneHeadConfigPacketHandler.class, CraneHeadConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(GarageKeypadPacketHandler.class, GarageKeypadPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(DoorWorkshopPacketHandler.class, DoorWorkshopPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(AddressPlaquePacket.Handler.class, AddressPlaquePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(EscalatorBuildPacket.Handler.class, EscalatorBuildPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(EscalatorChangePacket.Handler.class, EscalatorChangePacket.class,
        Side.SERVER);
    proxy.preInit(event);
  }

  @Mod.EventHandler
  public void init(FMLInitializationEvent event) {
    proxy.init(event);
  }

  @Mod.EventHandler
  public void serverAboutToStart(FMLServerAboutToStartEvent event) {
    MacawsMigrationHandler.reset();
  }

  /** {@code /csmescalator}: a run planned, built, changed and removed without the planner. */
  @Mod.EventHandler
  public void serverStarting(FMLServerStartingEvent event) {
    event.registerServerCommand(new CommandEscalator());
  }

  @Mod.EventHandler
  public void serverStopped(FMLServerStoppedEvent event) {
    MacawsMigrationHandler.reset();
  }
}
