package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmBeaconFactory;
import com.micatechnologies.minecraft.csm.lifesafety.IStrobeBlock;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmControlPanel;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmEdwardsIOPanel;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmNacBooster;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmHomePanel;
import com.micatechnologies.minecraft.csm.lifesafety.BlockResidentialAlarm;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmDetectorFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSmokeDetector;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmDetectorStrobe;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmPullStationFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSounderFactory;
import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmSoundSets;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSoundIndexFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSoundIndexStrobeFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSounderMetaSoundFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSounderStrobeMetaSoundFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmSounderStrobeFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmVoiceEvacFactory;
import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmVoiceEvacStrobeFactory;
import com.micatechnologies.minecraft.csm.lifesafety.ItemFireAlarmConfigTool;
import com.micatechnologies.minecraft.csm.lifesafety.ItemFireAlarmAreaLinker;
import com.micatechnologies.minecraft.csm.lifesafety.ItemFireAlarmLinker;
import com.micatechnologies.minecraft.csm.lifesafety.fireprotection.BlockRemoteAnnunciator;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The Fire Alarm &amp; Detection tab of the Life Safety module: the control panel, pull stations,
 * notification appliances, detectors and the tools that link them. Exit signs and emergency
 * lighting are in {@link CsmTabExitsEmergency}, sprinklers and the rest of a building's fire
 * protection in {@link CsmTabFireProtection}.
 *
 * @version 1.0
 */
@CsmTab.Load(order = 3)
public class CsmTabLifeSafety extends CsmTab {

  /**
   * Gets the ID (unique identifier) of the tab.
   *
   * @return the ID of the tab
   *
   * @since 1.0
   */
  @Override
  public String getTabId() {
    return "tablifesafety";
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
    return CsmRegistry.getBlock("firealarmgenericpullstation");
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
    return true;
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
    initTabBlock(new BlockRotatableNSEWUDFactory("eep", Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0, new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000), false, false, false, BlockRenderLayer.SOLID, false, false));
    initTabBlock(new BlockFireAlarmBeaconFactory("firealarmbeaconred", new AxisAlignedBB(0.187500, 0.187500, 0.500000, 0.812500, 0.812500, 1.000000), new float[]{5.4f, 5.4f, 8f}, new float[]{10.6f, 10.6f, 9f}, new float[]{1.0f, 0.12f, 0.1f}));
    initTabBlock(new BlockFireAlarmBeaconFactory("firealarmbeacongreen", new AxisAlignedBB(0.187500, 0.187500, 0.500000, 0.812500, 0.812500, 1.000000), new float[]{5.4f, 5.4f, 8f}, new float[]{10.6f, 10.6f, 9f}, new float[]{0.2f, 1.0f, 0.32f}));
    initTabBlock(new BlockFireAlarmBeaconFactory("firealarmbeaconblue", new AxisAlignedBB(0.187500, 0.187500, 0.500000, 0.812500, 0.812500, 1.000000), new float[]{5.4f, 5.4f, 8f}, new float[]{10.6f, 10.6f, 9f}, new float[]{0.28f, 0.5f, 1.0f}));
    initTabBlock(new BlockFireAlarmBeaconFactory("firealarmbeaconclear", new AxisAlignedBB(0.187500, 0.187500, 0.500000, 0.812500, 0.812500, 1.000000), new float[]{5.4f, 5.4f, 8f}, new float[]{10.6f, 10.6f, 9f}, new float[]{1.0f, 1.0f, 1.0f}));
    initTabBlock(new BlockFireAlarmControlPanel("firealarmcontrolpanel"));
    initTabBlock(new BlockFireAlarmEdwardsIOPanel("firealarmedwardsiopanelred"));
    initTabBlock(new BlockFireAlarmEdwardsIOPanel("firealarmedwardsiopanelwhite"));
    initTabBlock(new BlockFireAlarmHomePanel("home_fire_alarm_keypad", new AxisAlignedBB(0.187500, 0.281250, 0.906250, 0.812500, 0.718750, 1.000000)));
    initTabBlock(new BlockRemoteAnnunciator("remote_annunciator", new int[]{2, 3, 14, 14, 13, 16}));
    initTabBlock(new BlockFireAlarmNacBooster("fire_alarm_nac_booster", new int[]{3, 1, 13, 13, 15, 16}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmest2028atstrobered", null, new AxisAlignedBB(0.187500, 0.087500, 0.675000, 0.812500, 1.000000, 1.000000), new float[]{5.63f, 2.78f, 10.8f}, new float[]{10.55f, 14.38f, 12.6f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmest2028atwstrobewhite", null, new AxisAlignedBB(0.187500, 0.087500, 0.675000, 0.812500, 1.000000, 1.000000), new float[]{5.63f, 2.78f, 10.8f}, new float[]{10.55f, 14.38f, 12.6f}));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmestadaptahorngray", "csm:edwards_adaptahorn_code44", new AxisAlignedBB(0.000000, 0.000000, 0.900000, 1.000000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmestadaptahornred", "csm:edwards_adaptahorn_code44", new AxisAlignedBB(0.000000, 0.000000, 0.900000, 1.000000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSoundIndexFactory("simplex_4090_bell", new AxisAlignedBB(0.062500, 0.031250, 0.590625, 0.937500, 1.000000, 1.000000), FireAlarmSoundSets.BELL, FireAlarmSoundSets.BELL_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexFactory("system_sensor_bell_grey", new AxisAlignedBB(0.062500, 0.062500, 0.590625, 0.937500, 0.937500, 1.000000), FireAlarmSoundSets.BELL, FireAlarmSoundSets.BELL_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexFactory("system_sensor_bell_red", new AxisAlignedBB(0.062500, 0.062500, 0.590625, 0.937500, 0.937500, 1.000000), FireAlarmSoundSets.BELL, FireAlarmSoundSets.BELL_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmestgenesisred", "csm:est_genesis", new AxisAlignedBB(0.312500, 0.375000, 0.937500, 0.687500, 1.000000, 1.000000), new float[]{5f, 7f, 14.25f}, new float[]{11f, 9f, 15f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmestgenesiswhite", "csm:est_genesis", new AxisAlignedBB(0.312500, 0.375000, 0.937500, 0.687500, 1.000000, 1.000000), new float[]{5f, 7f, 14.25f}, new float[]{11f, 9f, 15f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmestintegrityhornstrobered", "csm:est_integrity", new AxisAlignedBB(0.187500, 0.312500, 0.687500, 0.875000, 1.000000, 1.000000), new float[]{7f, 6f, 11f}, new float[]{10f, 15f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmestintegrityhornstrobewhite", "csm:est_integrity", new AxisAlignedBB(0.187500, 0.312500, 0.687500, 0.875000, 1.000000, 1.000000), new float[]{7f, 6f, 11f}, new float[]{10f, 15f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmestintegrityspeakerstrobered", new AxisAlignedBB(0.187500, 0.312500, 0.687500, 0.875000, 1.000000, 1.000000), new float[]{7f, 6f, 11f}, new float[]{10f, 15f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmestintegrityspeakerstrobewhite", new AxisAlignedBB(0.187500, 0.312500, 0.687500, 0.875000, 1.000000, 1.000000), new float[]{7f, 6f, 11f}, new float[]{10f, 15f, 14f}));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmestpull", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmedwardsglassrodpullstation", new AxisAlignedBB(0.250000, 0.250000, 0.875000, 0.750000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmfcipull", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmfirelitebg12", new AxisAlignedBB(0.250000, 0.312500, 0.875000, 0.750000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmfirelitebg6", new AxisAlignedBB(0.125000, 0.312500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmfirelitebg8", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmgamewellcenturypull", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmgenericpullstation", new AxisAlignedBB(0.250000, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmpyrotronicspull", new AxisAlignedBB(0.250000, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmtornadopull", new AxisAlignedBB(0.250000, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmoldlocalpull", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmSoundIndexStrobeFactory("firealarmgentexcommander3outdoorred", new AxisAlignedBB(0.187500, 0.231250, 0.600000, 0.812500, 1.000000, 1.000000), new float[]{4.56f, 10.03f, 9.6f}, new float[]{11.03f, 15.4f, 11f}, FireAlarmSoundSets.GENTEX_GOS, FireAlarmSoundSets.GENTEX_GOS_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexStrobeFactory("firealarmgentexcommander3red", new AxisAlignedBB(0.187500, 0.243750, 0.718750, 0.812500, 1.000000, 1.000000), new float[]{5.26f, 10.79f, 11.5f}, new float[]{10.62f, 14.94f, 13.3f}, FireAlarmSoundSets.GENTEX_GOS, FireAlarmSoundSets.GENTEX_GOS_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexStrobeFactory("firealarmgentexcommander3white", new AxisAlignedBB(0.187500, 0.243750, 0.718750, 0.812500, 1.000000, 1.000000), new float[]{5.26f, 10.79f, 11.5f}, new float[]{10.62f, 14.94f, 13.3f}, FireAlarmSoundSets.GENTEX_GOS, FireAlarmSoundSets.GENTEX_GOS_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexStrobeFactory("firealarmgentexcommander5red", new AxisAlignedBB(0.156250, 0.156250, 0.775000, 0.843750, 0.843750, 1.000000), new float[]{4.74f, 4.74f, 12.4f}, new float[]{11.17f, 8.38f, 13.1f}, FireAlarmSoundSets.GENTEX_GOS, FireAlarmSoundSets.GENTEX_GOS_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexStrobeFactory("firealarmgentexcommander5white", new AxisAlignedBB(0.156250, 0.156250, 0.775000, 0.843750, 0.843750, 1.000000), new float[]{4.74f, 4.74f, 12.4f}, new float[]{11.17f, 8.38f, 13.1f}, FireAlarmSoundSets.GENTEX_GOS, FireAlarmSoundSets.GENTEX_GOS_NAMES));
    initTabBlock(new BlockFireAlarmSoundIndexStrobeFactory("firealarmgentexcommander5black", new AxisAlignedBB(0.156250, 0.156250, 0.775000, 0.843750, 0.843750, 1.000000), new float[]{4.74f, 4.74f, 12.4f}, new float[]{11.17f, 8.38f, 13.1f}, FireAlarmSoundSets.GENTEX_GOS, FireAlarmSoundSets.GENTEX_GOS_NAMES));
    initTabBlock(new BlockFireAlarmDetectorFactory("firealarmheatdetector", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000)));
    initTabBlock(new BlockFireAlarmSmokeDetector("smoke_detector_photoelectric", new AxisAlignedBB(0.218750, 0.218750, 0.812500, 0.781250, 0.781250, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorFactory("duct_smoke_detector", new AxisAlignedBB(0.125000, 0.187500, 0.750000, 0.875000, 0.812500, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorFactory("beam_smoke_detector", new AxisAlignedBB(0.250000, 0.187500, 0.625000, 0.750000, 0.812500, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorFactory("systemsensor_i3_smoke_detector", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorFactory("systemsensor_5251_heat_detector", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorFactory("systemsensor_5601_heat_detector", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorFactory("gentex_smoke_alarm", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000)));
    initTabBlock(new BlockFireAlarmDetectorStrobe("gentex710csc", new AxisAlignedBB(0.040000, 0.040000, 0.625000, 0.960000, 0.960000, 1.000000), new float[]{0.96f, 1.44f, 9.5f}, new float[]{4.736f, 15.36f, 11.5f}));
    initTabBlock(new BlockResidentialAlarm("adt_co_detector", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000), BlockResidentialAlarm.Kind.CARBON_MONOXIDE, 0));
    initTabBlock(new BlockRotatableNSEWUDFactory("hwam", Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0, new AxisAlignedBB(0.125000, 0.312500, 0.937500, 0.875000, 0.937500, 1.000000), false, false, true, BlockRenderLayer.SOLID, false, false));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmkaccallpoint", new AxisAlignedBB(0.250000, 0.062500, 0.937500, 0.750000, 0.562500, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderMetaSoundFactory("firealarmkacsounderred", new AxisAlignedBB(0.125000, 0.187500, 0.750000, 0.875000, 0.812500, 1.000000), FireAlarmSoundSets.KAC, FireAlarmSoundSets.KAC_NAMES, BlockFireAlarmSounderMetaSoundFactory.ALARM_SOUND));
    initTabBlock(new BlockResidentialAlarm("kiddesmoke", new AxisAlignedBB(0.000000, 0.000000, 0.900000, 1.000000, 1.000000, 1.000000), BlockResidentialAlarm.Kind.SMOKE, 0));
    initTabBlock(new BlockResidentialAlarm("nestprotect", new AxisAlignedBB(0.125000, 0.125000, 0.900000, 0.875000, 0.875000, 1.000000), BlockResidentialAlarm.Kind.COMBINATION, 1));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmsimplex2901hornred", "csm:2910calcode", new AxisAlignedBB(0.187500, 0.312500, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsimplex2901hornstrobered", "csm:2910calcode", new AxisAlignedBB(0.187500, 0.125000, 0.750000, 0.812500, 1.000000, 1.000000), new float[]{3.8f, 12.5f, 12f}, new float[]{12f, 15.5f, 14f}));
    initTabBlock(new BlockFireAlarmSounderMetaSoundFactory("firealarmsimplex4050red", new AxisAlignedBB(0.187500, 0.375000, 0.875000, 0.812500, 1.000000, 1.000000), FireAlarmSoundSets.SIMPLEX_4050, FireAlarmSoundSets.SIMPLEX_4050_NAMES, BlockFireAlarmSounderMetaSoundFactory.ALARM_SOUND));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmsimplex4051red", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000), new float[]{4.25f, 2.25f, 14f}, new float[]{11.75f, 5f, 15f}, FireAlarmSoundSets.SIMPLEX_4050, FireAlarmSoundSets.SIMPLEX_4050_NAMES, BlockFireAlarmSounderMetaSoundFactory.ALARM_SOUND, true));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmsimplex4903hornstrobered", new AxisAlignedBB(0.062500, 0.437500, 0.687500, 0.937500, 1.000000, 1.000000), new float[]{1.3f, 7.3f, 11f}, new float[]{4.7f, 15.8f, 14f}, FireAlarmSoundSets.SIMPLEX_4903, FireAlarmSoundSets.SIMPLEX_4903_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmsimplex4903hornstrobewhite", new AxisAlignedBB(0.062500, 0.437500, 0.687500, 0.937500, 1.000000, 1.000000), new float[]{1.3f, 7.3f, 11f}, new float[]{4.7f, 15.8f, 14f}, FireAlarmSoundSets.SIMPLEX_4903, FireAlarmSoundSets.SIMPLEX_4903_NAMES));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsimplex4903speakerstrobered", new AxisAlignedBB(0.062500, 0.437500, 0.687500, 0.937500, 1.000000, 1.000000), new float[]{1.3f, 7.3f, 11f}, new float[]{4.7f, 15.8f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsimplex4903speakerstrobewhite", new AxisAlignedBB(0.062500, 0.437500, 0.687500, 0.937500, 1.000000, 1.000000), new float[]{1.3f, 7.3f, 11f}, new float[]{4.7f, 15.8f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmsimplex4903verticalhornstrobered", new AxisAlignedBB(0.209375, 0.125000, 0.687500, 0.790625, 1.000000, 1.000000), new float[]{3.92f, 11.31f, 11f}, new float[]{12.13f, 15.32f, 14f}, FireAlarmSoundSets.SIMPLEX_4903, FireAlarmSoundSets.SIMPLEX_4903_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmsimplex4903verticalhornstrobewhite", new AxisAlignedBB(0.209375, 0.125000, 0.687500, 0.790625, 1.000000, 1.000000), new float[]{3.92f, 11.31f, 11f}, new float[]{12.13f, 15.32f, 14f}, FireAlarmSoundSets.SIMPLEX_4903, FireAlarmSoundSets.SIMPLEX_4903_NAMES));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsimplex4903verticalspeakerstrobered", new AxisAlignedBB(0.209375, 0.125000, 0.687500, 0.790625, 1.000000, 1.000000), new float[]{3.92f, 11.31f, 11f}, new float[]{12.13f, 15.32f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsimplex4903verticalspeakerstrobewhite", new AxisAlignedBB(0.209375, 0.125000, 0.687500, 0.790625, 1.000000, 1.000000), new float[]{3.92f, 11.31f, 11f}, new float[]{12.13f, 15.32f, 14f}));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmsimplexchevronpull", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmPullStationFactory("firealarmsimplextbarpull", new AxisAlignedBB(0.125000, 0.062500, 0.937500, 0.875000, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmsimplextruealerthornred", "csm:stahorn", new AxisAlignedBB(0.125000, 0.218750, 0.875000, 0.875000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsimplextruealerthornstrobered", "csm:stahorn", new AxisAlignedBB(0.100000, -0.200000, 0.806250, 0.900000, 1.000000, 1.000000), new float[]{2.18f, 0.22f, 12.9f}, new float[]{13.74f, 3.92f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsimplextruealerthornstrobewhite", "csm:stahorn", new AxisAlignedBB(0.100000, -0.200000, 0.806250, 0.900000, 1.000000, 1.000000), new float[]{2.18f, 0.22f, 12.9f}, new float[]{13.74f, 3.92f, 14f}));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmsimplextruealerthornwhite", "csm:stahorn", new AxisAlignedBB(0.125000, 0.218750, 0.875000, 0.875000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsimplextruealertledred", "csm:stahorn", new AxisAlignedBB(0.250000, 0.250000, 0.875000, 0.750000, 1.000000, 1.000000), new float[]{6.5f, 6f, 14f}, new float[]{9.5f, 8.5f, 15f}));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmsimplextruealertspeakerred", new AxisAlignedBB(0.125000, 0.218750, 0.875000, 0.875000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsimplextruealertspeakerstrobered", new AxisAlignedBB(0.100000, -0.200000, 0.806250, 0.900000, 1.000000, 1.000000), new float[]{2.18f, 0.22f, 12.9f}, new float[]{13.74f, 3.92f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsimplextruealertspeakerstrobewhite", new AxisAlignedBB(0.100000, -0.200000, 0.806250, 0.900000, 1.000000, 1.000000), new float[]{2.18f, 0.22f, 12.9f}, new float[]{13.74f, 3.92f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmsimplextruealertspeakerwhite", new AxisAlignedBB(0.125000, 0.218750, 0.875000, 0.875000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmspaceageav32red", "csm:sae_marchtime", new AxisAlignedBB(0.125000, 0.062500, 0.875000, 0.875000, 0.937500, 1.000000), new float[]{4.8f, 2.1f, 13.5f}, new float[]{11.4f, 5.4f, 14f}, true));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvanceceilinghornstrobered", "csm:spectralert", new AxisAlignedBB(0.062500, 0.062500, 0.937500, 0.937500, 0.937500, 1.000000), new float[]{6f, 6f, 15f}, new float[]{10f, 10f, 16f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvanceceilinghornstrobewhite", "csm:spectralert", new AxisAlignedBB(0.062500, 0.062500, 0.937500, 0.937500, 0.937500, 1.000000), new float[]{6f, 6f, 15f}, new float[]{10f, 10f, 16f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancehornstrobeoutdoorred", "csm:spectralert", new AxisAlignedBB(0.000000, 0.125000, 0.812500, 1.000000, 1.000000, 1.000000), new float[]{6f, 6.7f, 13f}, new float[]{10f, 11.2f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancehornstrobeoutdoorwhite", "csm:spectralert", new AxisAlignedBB(0.000000, 0.125000, 0.812500, 1.000000, 1.000000, 1.000000), new float[]{6f, 6.7f, 13f}, new float[]{10f, 11.2f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancehornstrobered", "csm:spectralert", new AxisAlignedBB(0.187500, 0.250000, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6f, 6.7f, 13f}, new float[]{10f, 11.2f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancehornstrobewhite", "csm:spectralert", new AxisAlignedBB(0.187500, 0.250000, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6f, 6.7f, 13f}, new float[]{10f, 11.2f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancehornstrobeamber", "csm:spectralert", new AxisAlignedBB(0.187500, 0.250000, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6f, 6.7f, 13f}, new float[]{10f, 11.2f, 14f}, new float[]{1.0f, 0.62f, 0.08f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancelfhornstrobered", "csm:spectralert_lf", new AxisAlignedBB(0.187500, 0.125000, 0.806250, 0.812500, 1.000000, 1.000000), new float[]{4.98f, 4.54f, 12.9f}, new float[]{10.48f, 10.08f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensoradvancelfhornstrobewhite", "csm:spectralert_lf", new AxisAlignedBB(0.187500, 0.125000, 0.806250, 0.812500, 1.000000, 1.000000), new float[]{4.98f, 4.54f, 12.9f}, new float[]{10.48f, 10.08f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensoradvancespeakerstrobered", new AxisAlignedBB(0.187500, 0.250000, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6f, 7.7f, 13f}, new float[]{10f, 12.2f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensoradvancespeakerstrobewhite", new AxisAlignedBB(0.187500, 0.250000, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6f, 7.7f, 13f}, new float[]{10f, 12.2f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorclassichornstrobered", "csm:spectralert_classic", new AxisAlignedBB(0.078125, 0.012500, 0.725000, 0.921875, 0.993750, 1.000000), new float[]{3.83f, 0.69f, 11.6f}, new float[]{12.42f, 7.44f, 14.5f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorclassichornstrobewhite", "csm:spectralert_classic", new AxisAlignedBB(0.078125, 0.012500, 0.725000, 0.921875, 0.993750, 1.000000), new float[]{3.83f, 0.69f, 11.6f}, new float[]{12.42f, 7.44f, 14.5f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesceilinghornstrobered", "csm:spectralert", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{5.46f, 5.79f, 13.5f}, new float[]{10.21f, 10.54f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesceilinghornstrobewhite", "csm:spectralert", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{5.46f, 5.79f, 13.5f}, new float[]{10.21f, 10.54f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesceilinghornstrobewpred", "csm:spectralert", new AxisAlignedBB(0.062500, 0.062500, 0.531250, 0.937500, 0.937500, 1.000000), new float[]{5.46f, 5.79f, 8.5f}, new float[]{10.21f, 10.54f, 9.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesceilinghornstrobewpwhite", "csm:spectralert", new AxisAlignedBB(0.062500, 0.062500, 0.531250, 0.937500, 0.937500, 1.000000), new float[]{5.46f, 5.79f, 8.5f}, new float[]{10.21f, 10.54f, 9.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmsystemsensorlseriesceilingspeakerred", new AxisAlignedBB(0.062500, 0.062500, 0.900000, 0.937500, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesceilingspeakerstrobered", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{5.26f, 5.72f, 13.5f}, new float[]{10.16f, 10.63f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesceilingspeakerstrobewhite", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{5.26f, 5.72f, 13.5f}, new float[]{10.16f, 10.63f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmsystemsensorlseriesceilingspeakerwhite", new AxisAlignedBB(0.062500, 0.062500, 0.900000, 0.937500, 0.937500, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmsystemsensorlserieshornred", "csm:spectralert", new AxisAlignedBB(0.187500, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlserieshornstrobered", "csm:spectralert", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.71f, 5.34f, 13f}, new float[]{10.38f, 9.7f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlserieshornstrobewhite", "csm:spectralert", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.71f, 5.34f, 13f}, new float[]{10.38f, 9.7f, 14f}));
    initTabBlock(new BlockFireAlarmSounderFactory("firealarmsystemsensorlserieshornwhite", "csm:spectralert", new AxisAlignedBB(0.187500, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledceilingspeakerstrobered", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{6.33f, 6.35f, 13.5f}, new float[]{9.77f, 9.68f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledceilingspeakerstrobewhite", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{6.33f, 6.35f, 13.5f}, new float[]{9.77f, 9.68f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledceilingspeakerstrobeblack", new AxisAlignedBB(0.062500, 0.062500, 0.843750, 0.937500, 0.937500, 1.000000), new float[]{6.33f, 6.35f, 13.5f}, new float[]{9.77f, 9.68f, 14.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledceilingspeakerstrobewpred", new AxisAlignedBB(0.062500, 0.062500, 0.531250, 0.937500, 0.937500, 1.000000), new float[]{6.33f, 6.35f, 8.5f}, new float[]{9.77f, 9.68f, 9.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledceilingspeakerstrobewpwhite", new AxisAlignedBB(0.062500, 0.062500, 0.531250, 0.937500, 0.937500, 1.000000), new float[]{6.33f, 6.35f, 8.5f}, new float[]{9.77f, 9.68f, 9.4f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesledhornstrobeoutdoorred", "csm:spectralert", new AxisAlignedBB(0.218750, 0.046875, 0.656250, 0.781250, 0.921875, 1.000000), new float[]{5.96f, 4.26f, 10.5f}, new float[]{9.99f, 8.06f, 11.5f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesledhornstrobered", "csm:spectralert", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.96f, 6.33f, 13f}, new float[]{9.42f, 9.99f, 14f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmsystemsensorlseriesledhornstrobewhite", "csm:spectralert", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.96f, 6.33f, 13f}, new float[]{9.42f, 9.99f, 14f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledspeakerstrobered", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6.38f, 9.4f, 13f}, new float[]{9.64f, 12.65f, 14f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledspeakerstrobewhite", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6.38f, 9.4f, 13f}, new float[]{9.64f, 12.65f, 14f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesledspeakerstrobeblack", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{6.38f, 9.4f, 13f}, new float[]{9.64f, 12.65f, 14f}, IStrobeBlock.StrobeLensShape.ROUND));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmsystemsensorlseriesspeakerred", new AxisAlignedBB(0.187500, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesspeakerstrobered", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.57f, 5.84f, 13f}, new float[]{10.03f, 10.11f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmsystemsensorlseriesspeakerstrobewhite", new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.57f, 5.84f, 13f}, new float[]{10.03f, 10.11f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmsystemsensorlseriesspeakerwhite", new AxisAlignedBB(0.187500, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelock7002tred", new AxisAlignedBB(0.187500, 0.250000, 0.875000, 0.812500, 1.000000, 1.000000), new float[]{3.75f, 13f, 14.25f}, new float[]{12.25f, 16f, 15.75f}, FireAlarmSoundSets.WHEELOCK_7002T, FireAlarmSoundSets.WHEELOCK_7002T_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockasred", new AxisAlignedBB(0.125000, 0.312500, 0.750000, 0.875000, 1.000000, 1.000000), new float[]{3f, 13f, 12f}, new float[]{13f, 15.7f, 14f}, FireAlarmSoundSets.WHEELOCK_AS, FireAlarmSoundSets.WHEELOCK_AS_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockaswhite", new AxisAlignedBB(0.125000, 0.312500, 0.750000, 0.875000, 1.000000, 1.000000), new float[]{3f, 13f, 12f}, new float[]{13f, 15.7f, 14f}, FireAlarmSoundSets.WHEELOCK_AS, FireAlarmSoundSets.WHEELOCK_AS_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockaswpceilingred", new AxisAlignedBB(0.125000, 0.156250, 0.500000, 0.875000, 0.843750, 1.000000), new float[]{3f, 10.5f, 8f}, new float[]{13f, 13.2f, 10f}, FireAlarmSoundSets.WHEELOCK_AS, FireAlarmSoundSets.WHEELOCK_AS_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockaswpceilingwhite", new AxisAlignedBB(0.125000, 0.156250, 0.500000, 0.875000, 0.843750, 1.000000), new float[]{3f, 10.5f, 8f}, new float[]{13f, 13.2f, 10f}, FireAlarmSoundSets.WHEELOCK_AS, FireAlarmSoundSets.WHEELOCK_AS_NAMES));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocke50red", new AxisAlignedBB(0.187500, 0.162500, 0.800000, 0.812500, 1.000000, 1.000000), new float[]{3.63f, 12.59f, 12.8f}, new float[]{12.24f, 15.37f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocke50white", new AxisAlignedBB(0.187500, 0.162500, 0.800000, 0.812500, 1.000000, 1.000000), new float[]{3.63f, 12.59f, 12.8f}, new float[]{12.24f, 15.37f, 14f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocke60white", new AxisAlignedBB(0.000000, 0.000000, 0.875000, 1.000000, 1.000000, 1.000000), new float[]{4f, 7f, 14f}, new float[]{12f, 9f, 16f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmwheelocke70chimered", "csm:et70_chime", new AxisAlignedBB(0.125000, 0.250000, 0.750000, 0.875000, 1.000000, 0.937500), new float[]{3f, 9f, 13f}, new float[]{13f, 12f, 15f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmwheelocke70chimewhite", "csm:et70_chime", new AxisAlignedBB(0.125000, 0.250000, 0.750000, 0.875000, 1.000000, 0.937500), new float[]{3f, 9f, 13f}, new float[]{13f, 12f, 15f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocke70red", new AxisAlignedBB(0.125000, 0.250000, 0.750000, 0.875000, 1.000000, 0.937500), new float[]{3f, 9f, 13f}, new float[]{13f, 12f, 15f}));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmwheelocke70speakerred", new AxisAlignedBB(0.125000, 0.250000, 0.937500, 0.875000, 1.000000, 1.000000)));
    initTabBlock(new BlockFireAlarmVoiceEvacFactory("firealarmwheelocke70speakerwhite", new AxisAlignedBB(0.125000, 0.250000, 0.875000, 0.875000, 1.000000, 0.937500)));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocke70white", new AxisAlignedBB(0.125000, 0.250000, 0.750000, 0.875000, 1.000000, 0.937500), new float[]{3f, 9f, 13f}, new float[]{13f, 12f, 15f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocket70red", new AxisAlignedBB(0.125000, 0.250000, 0.718750, 0.875000, 1.000000, 1.000000), new float[]{7.1f, 5.2f, 11.5f}, new float[]{9.5f, 14.8f, 13.11f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocket70wpred", new AxisAlignedBB(0.125000, 0.250000, 0.500000, 0.875000, 1.000000, 1.000000), new float[]{2.9f, 10.7f, 8f}, new float[]{12.9f, 13.7f, 12f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocket70wpwhite", new AxisAlignedBB(0.125000, 0.250000, 0.500000, 0.875000, 1.000000, 1.000000), new float[]{2.9f, 10.7f, 8f}, new float[]{12.9f, 13.7f, 12f}));
    initTabBlock(new BlockFireAlarmVoiceEvacStrobeFactory("firealarmwheelocket70white", new AxisAlignedBB(0.125000, 0.250000, 0.718750, 0.875000, 1.000000, 1.000000), new float[]{7.1f, 5.2f, 11.5f}, new float[]{9.5f, 14.8f, 13.11f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("firealarmwheelocket80red", "csm:simplex_4051_marchtime", new AxisAlignedBB(0.125000, 0.250000, 0.687500, 0.875000, 1.000000, 1.000000), new float[]{6.6f, 5f, 11f}, new float[]{9.6f, 15f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockexceederred", new AxisAlignedBB(0.125000, 0.250000, 0.812500, 0.875000, 1.000000, 1.000000), new float[]{3f, 10f, 13f}, new float[]{13f, 13f, 14f}, FireAlarmSoundSets.WHEELOCK_AS, FireAlarmSoundSets.WHEELOCK_AS_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockexceederwhite", new AxisAlignedBB(0.125000, 0.250000, 0.812500, 0.875000, 1.000000, 1.000000), new float[]{3f, 10f, 13f}, new float[]{13f, 13f, 14f}, FireAlarmSoundSets.WHEELOCK_AS, FireAlarmSoundSets.WHEELOCK_AS_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelocket24sounderstrobered", new AxisAlignedBB(0.093750, 0.093750, 0.750000, 0.906250, 0.906250, 1.000000), new float[]{7.54f, 3.17f, 12f}, new float[]{10.94f, 13.69f, 14f}, FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES));
    initTabBlock(new BlockFireAlarmSounderMetaSoundFactory("firealarmwheelockmthornred", new AxisAlignedBB(0.187500, 0.375000, 0.875000, 0.812500, 1.000000, 1.000000), FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES, BlockFireAlarmSounderMetaSoundFactory.ALARM_HORN_SOUND));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockmthornstrobered", new AxisAlignedBB(0.187500, 0.375000, 0.750000, 0.812500, 1.000000, 1.000000), new float[]{3.9f, 11.5f, 12f}, new float[]{12.1f, 14f, 14f}, FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockmtgridhornstrobered", new AxisAlignedBB(0.187500, 0.375000, 0.750000, 0.812500, 1.000000, 1.000000), new float[]{3.9f, 11.5f, 12f}, new float[]{12.1f, 14f, 14f}, FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockmthornstrobewhite", new AxisAlignedBB(0.187500, 0.375000, 0.750000, 0.812500, 1.000000, 1.000000), new float[]{3.9f, 11.5f, 12f}, new float[]{12.1f, 14f, 14f}, FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES));
    initTabBlock(new BlockFireAlarmSounderStrobeMetaSoundFactory("firealarmwheelockmthornstrobewhiteblue", new AxisAlignedBB(0.187500, 0.375000, 0.750000, 0.812500, 1.000000, 1.000000), new float[]{3.9f, 11.5f, 12f}, new float[]{12.1f, 14f, 14f}, FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES));
    initTabBlock(new BlockFireAlarmSounderMetaSoundFactory("firealarmwheelockmthornwhite", new AxisAlignedBB(0.187500, 0.375000, 0.875000, 0.812500, 1.000000, 1.000000), FireAlarmSoundSets.WHEELOCK_MT, FireAlarmSoundSets.WHEELOCK_MT_NAMES, BlockFireAlarmSounderMetaSoundFactory.ALARM_HORN_SOUND));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("rssstrobe", null, new AxisAlignedBB(0.187500, 0.375000, 0.750000, 0.812500, 1.000000, 1.000000), new float[]{3.4f, 9.7f, 12f}, new float[]{12.9f, 12.2f, 14f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("rssstrobevertical", null, new AxisAlignedBB(0.070313, 0.070313, 0.812500, 0.929688, 0.929688, 1.000000), new float[]{5.875f, 1.5f, 12.5f}, new float[]{10.0f, 14.375f, 14.5f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("gentexgxsstrobered", null, new AxisAlignedBB(0.070313, 0.070313, 0.812500, 0.929688, 0.929688, 1.000000), new float[]{6.125f, 1.5f, 12.5f}, new float[]{9.75f, 14.375f, 14.5f}));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("gentexgxsstrobewhite", null, new AxisAlignedBB(0.070313, 0.070313, 0.812500, 0.929688, 0.929688, 1.000000), new float[]{6.125f, 1.5f, 12.5f}, new float[]{9.75f, 14.375f, 14.5f}));
    initTabBlock(new BlockRotatableNSEWUDFactory("gamewellfirebox", Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0, new AxisAlignedBB(0.000000, 0.000000, 0.900000, 1.000000, 1.000000, 1.000000), false, false, false, BlockRenderLayer.CUTOUT_MIPPED, false, false));
    initTabBlock(new BlockFireAlarmSounderStrobeFactory("sslstrobe", null, new AxisAlignedBB(0.187500, 0.187500, 0.812500, 0.812500, 1.000000, 1.000000), new float[]{5.5f, 4.86f, 13f}, new float[]{10.25f, 9.63f, 14f}));
    initTabItem(ItemFireAlarmLinker.class, fmlPreInitializationEvent);
    initTabItem(ItemFireAlarmAreaLinker.class, fmlPreInitializationEvent);
    initTabItem(ItemFireAlarmConfigTool.class, fmlPreInitializationEvent);
  }
}
