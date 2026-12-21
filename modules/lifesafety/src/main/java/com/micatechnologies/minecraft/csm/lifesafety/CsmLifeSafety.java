package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.CsmNetwork;
import com.micatechnologies.minecraft.csm.Tags;
import com.micatechnologies.minecraft.csm.codeutils.CsmLifecycleHooks;
import com.micatechnologies.minecraft.csm.codeutils.ICsmProxy;
import com.micatechnologies.minecraft.csm.codeutils.gui.CsmGuiRegistry;
import com.micatechnologies.minecraft.csm.lifesafety.stations.BlockFirePole;
import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.Logger;

/**
 * The CSM: Life Safety module — fire alarm appliances and panels, emergency lighting and exit
 * signs.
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
@Mod(modid = CsmLifeSafety.MOD_ID,
     name = CsmLifeSafety.MOD_NAME,
     version = Tags.VERSION,
     dependencies = "required-after:csm@[" + Tags.VERSION + "]",
     acceptedMinecraftVersions = "[1.12.2]")
public class CsmLifeSafety {

  public static final String MOD_ID = "csm_lifesafety";
  public static final String MOD_NAME = "CSM: Life Safety";

  @SidedProxy(clientSide = "com.micatechnologies.minecraft.csm.lifesafety.CsmLifeSafetyClientProxy",
              serverSide = "com.micatechnologies.minecraft.csm.lifesafety.CsmLifeSafetyCommonProxy")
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
  public static CsmLifeSafety instance;

  private static Logger logger;

  public static Logger getLogger() {
    return logger;
  }

  @Mod.EventHandler
  public void preInit(FMLPreInitializationEvent event) {
    logger = event.getModLog();
    logger.info("Pre-initializing " + MOD_NAME + " v" + Tags.VERSION);

    CsmGuiRegistry.register(new LifeSafetyGuiProvider());
    // The fire pole's slide cancels the fall at the bottom (see BlockFirePole.FallHandler).
    MinecraftForge.EVENT_BUS.register(new BlockFirePole.FallHandler());
    // The detectors' fire census drops its counts with their chunk (see FireCensus).
    MinecraftForge.EVENT_BUS.register(new FireCensus.Events());
    MinecraftForge.EVENT_BUS.register(new FireAlarmDeviceSampler.Events());
    // Residential smoke and CO alarms beat in step across a home (#335)
    MinecraftForge.EVENT_BUS.register(new ResidentialInterconnect.Events());
    // Kidde and Nest alarms placed before 2026-12 turn to the standard facing (see the class).
    MinecraftForge.EVENT_BUS.register(new ResidentialAlarmFacingFix.Events());
    // A sounding panel keeps its own chunk loaded with a Forge ticket, so a building larger than
    // the server's view distance still sounds at its far end (see FireAlarmChunkKeeper)
    ForgeChunkManager.setForcedChunkLoadingCallback(this, new FireAlarmChunkKeeper.Callback());
    MinecraftForge.EVENT_BUS.register(new FireAlarmChunkKeeper.Events());
    // Other modules' blocks that follow a panel (fare gates, station gates) ask through Core,
    // every few ticks during an alarm: a membership test, never a copy of the set.
    com.micatechnologies.minecraft.csm.api.CsmFireAlarmLink.setPanelQuery(
        (world, panel) -> com.micatechnologies.minecraft.csm.api.firealarm.FireAlarmPanelRegistry
            .isFireAlarmActive(world.provider.getDimension(), panel));

    // Safe here: Fabricator costs are first read at post-initialization and thereafter only
    // when a Fabricator GUI is opened, both after every mod's pre-initialization.
    CsmFabricatorCosts.registerRule(LifeSafetyFabricatorRules.TAB_ID,
        LifeSafetyFabricatorRules::price);
    CsmFabricatorCosts.registerRule(LifeSafetyFabricatorRules.EXITS_TAB_ID,
        LifeSafetyFabricatorRules::priceExits);
    CsmFabricatorCosts.registerRule(LifeSafetyFabricatorRules.FIRE_PROTECTION_TAB_ID,
        LifeSafetyFabricatorRules::priceFireProtection);
    CsmFabricatorCosts.registerRule(LifeSafetyFabricatorRules.EMERGENCY_SERVICES_TAB_ID,
        LifeSafetyFabricatorRules::priceEmergencyServices);

    // Also clears ActiveStrobeRegistry. A lambda, not
    // FireAlarmSoundPacketHandler::stopAllSounds: that method is @SideOnly(CLIENT), so it is
    // stripped from the class on a dedicated server and a method reference — which resolves the
    // method as soon as it is created — would fail there. A lambda resolves the call only when
    // it runs, and the client disconnect hooks only ever run on the client.
    CsmLifecycleHooks.onClientDisconnect(() -> FireAlarmSoundPacketHandler.stopAllSounds());

    // The packet order here fixes this channel's discriminators; only append to it.
    NETWORK.registerMessage(
        FireAlarmSoundPacketHandler.class,
        FireAlarmSoundPacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        FireAlarmPanelConfigPacketHandler.class,
        FireAlarmPanelConfigPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        com.micatechnologies.minecraft.csm.lifesafety.exitsign.ExitSignConfigPacketHandler.class,
        com.micatechnologies.minecraft.csm.lifesafety.exitsign.ExitSignConfigPacket.class,
        Side.SERVER);
    // A remote annunciator's keys, which act on its panel (#403)
    NETWORK.registerMessage(
        com.micatechnologies.minecraft.csm.lifesafety.fireprotection.AnnunciatorKeyPacketHandler.class,
        com.micatechnologies.minecraft.csm.lifesafety.fireprotection.AnnunciatorKeyPacket.class,
        Side.SERVER);

    // Hand this module's sound names to Core's registrar. Forge runs every mod's
    // pre-initialization before it fires the sound registry event, so Core sees the complete
    // union when it creates the sound events.
    LifeSafetySounds.registerSounds();
    proxy.preInit(event);
  }

  @Mod.EventHandler
  public void init(FMLInitializationEvent event) {
    // Client: bind this module's tile-entity renderers. Server: nothing.
    proxy.init(event);
  }

  @Mod.EventHandler
  public void serverStarting(FMLServerStartingEvent event) {
    event.registerServerCommand(new CommandFireAlarm());
  }
}
