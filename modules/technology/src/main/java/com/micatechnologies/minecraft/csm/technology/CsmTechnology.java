package com.micatechnologies.minecraft.csm.technology;

import com.micatechnologies.minecraft.csm.CsmNetwork;
import com.micatechnologies.minecraft.csm.Tags;
import com.micatechnologies.minecraft.csm.codeutils.CsmLifecycleHooks;
import com.micatechnologies.minecraft.csm.codeutils.ICsmProxy;
import com.micatechnologies.minecraft.csm.codeutils.gui.CsmGuiRegistry;
import com.micatechnologies.minecraft.csm.CommandCsm;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomPagePacket;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomProgramPacket;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomServer;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomSettingsPacket;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomTalkPacket;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomVoicePacket;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomCommand;
import com.micatechnologies.minecraft.csm.technology.radio.RadioCommand;
import com.micatechnologies.minecraft.csm.technology.radio.RadioConfig;
import com.micatechnologies.minecraft.csm.technology.radio.RadioServer;
import com.micatechnologies.minecraft.csm.technology.radio.RadioSettingsHandler;
import com.micatechnologies.minecraft.csm.technology.radio.RadioServer;
import com.micatechnologies.minecraft.csm.technology.radio.RadioSettingsPacket;
import com.micatechnologies.minecraft.csm.technology.radio.RadioPermitPacket;
import com.micatechnologies.minecraft.csm.technology.radio.RadioTextDownPacket;
import com.micatechnologies.minecraft.csm.technology.radio.RadioTextUpPacket;
import com.micatechnologies.minecraft.csm.technology.radio.RadioVoiceDownPacket;
import com.micatechnologies.minecraft.csm.technology.radio.RadioVoiceUpPacket;
import net.minecraftforge.common.MinecraftForge;
import com.micatechnologies.minecraft.csm.technology.school.BellAnnounceHandler;
import com.micatechnologies.minecraft.csm.technology.school.BellAnnouncePacket;
import com.micatechnologies.minecraft.csm.technology.school.BellScheduleUpdateHandler;
import com.micatechnologies.minecraft.csm.technology.school.BellScheduleUpdatePacket;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.Logger;

/**
 * The CSM: Technology module — computers, servers, routers, televisions and speakers, and the
 * school set: PA speakers, clocks, clock/speaker panels, the bell schedule controller and the
 * hallway bell.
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
@Mod(modid = CsmTechnology.MOD_ID,
     name = CsmTechnology.MOD_NAME,
     version = Tags.VERSION,
     dependencies = "required-after:csm@[" + Tags.VERSION + "]",
     acceptedMinecraftVersions = "[1.12.2]")
public class CsmTechnology {

  public static final String MOD_ID = "csm_technology";
  public static final String MOD_NAME = "CSM: Technology";

  /**
   * This module's network channel. Its packets are registered below, in a fixed order, so
   * their discriminators are the same on every client and server regardless of which other
   * modules are installed.
   *
   * @since 2026.9
   */
  public static final CsmNetwork NETWORK = CsmNetwork.create(MOD_ID);

  @SidedProxy(
      clientSide = "com.micatechnologies.minecraft.csm.technology.CsmTechnologyClientProxy",
      serverSide = "com.micatechnologies.minecraft.csm.technology.CsmTechnologyCommonProxy")
  public static ICsmProxy proxy;

  @Mod.Instance(MOD_ID)
  public static CsmTechnology instance;

  private static Logger logger;

  public static Logger getLogger() {
    return logger;
  }

  @Mod.EventHandler
  public void preInit(FMLPreInitializationEvent event) {
    logger = event.getModLog();
    logger.info("Pre-initializing " + MOD_NAME + " v" + Tags.VERSION);

    CsmGuiRegistry.register(new TechnologyGuiProvider());
    RadioConfig.load(event.getModConfigurationDirectory());
    MinecraftForge.EVENT_BUS.register(new RadioServer.Events());
    MinecraftForge.EVENT_BUS.register(new IntercomServer.Events());
    CommandCsm.registerSubcommand("radio", new RadioCommand());
    CommandCsm.registerSubcommand("intercom", new IntercomCommand());

    // A lambda, not SpeakerAmbientPacketHandler::stopAllSounds: that method is
    // @SideOnly(CLIENT), so it is stripped from the class on a dedicated server and a method
    // reference — which resolves the method as soon as it is created — would fail there. A
    // lambda resolves the call only when it runs, and the client disconnect hooks only ever run
    // on the client.
    CsmLifecycleHooks.onClientDisconnect(() -> SpeakerAmbientPacketHandler.stopAllSounds());

    // The packet order here fixes this channel's discriminators; only append to it.
    NETWORK.registerMessage(
        ComputerNotepadHandler.class,
        ComputerNotepadPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        SpeakerAmbientPacketHandler.class,
        SpeakerAmbientPacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        BellScheduleUpdateHandler.class,
        BellScheduleUpdatePacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        BellAnnounceHandler.class,
        BellAnnouncePacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        RadioSettingsHandler.class,
        RadioSettingsPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        RadioVoiceUpPacket.Handler.class,
        RadioVoiceUpPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        RadioVoiceDownPacket.Handler.class,
        RadioVoiceDownPacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        RadioTextUpPacket.Handler.class,
        RadioTextUpPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        RadioTextDownPacket.Handler.class,
        RadioTextDownPacket.class,
        Side.CLIENT);

    NETWORK.registerMessage(
        IntercomSettingsPacket.Handler.class,
        IntercomSettingsPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        IntercomTalkPacket.Handler.class,
        IntercomTalkPacket.class,
        Side.SERVER);
    NETWORK.registerMessage(
        IntercomPagePacket.Handler.class,
        IntercomPagePacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        IntercomVoicePacket.Handler.class,
        IntercomVoicePacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        IntercomProgramPacket.Handler.class,
        IntercomProgramPacket.class,
        Side.CLIENT);
    NETWORK.registerMessage(
        RadioPermitPacket.Handler.class,
        RadioPermitPacket.class,
        Side.CLIENT);

    // Hand this module's sound names to Core's registrar. Forge runs every mod's
    // pre-initialization before it fires the sound registry event, so Core sees the complete
    // union when it creates the sound events.
    TechnologySounds.registerSounds();

    proxy.preInit(event);
  }

  @Mod.EventHandler
  public void init(FMLInitializationEvent event) {
    proxy.init(event);
  }

  @Mod.EventHandler
  public void serverStopped(net.minecraftforge.fml.common.event.FMLServerStoppedEvent event) {
    RadioServer.clearAll();
    IntercomServer.clearAll();
  }
}
