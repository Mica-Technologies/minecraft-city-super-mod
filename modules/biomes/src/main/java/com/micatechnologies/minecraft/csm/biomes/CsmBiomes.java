package com.micatechnologies.minecraft.csm.biomes;

import com.micatechnologies.minecraft.csm.CommandCsm;
import com.micatechnologies.minecraft.csm.CsmNetwork;
import com.micatechnologies.minecraft.csm.Tags;
import com.micatechnologies.minecraft.csm.codeutils.CsmBiomeRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.Logger;

/**
 * The CSM: Biomes module: city biomes, each a climate (Tropical, Seasonal, Winter, Desert,
 * Coastal, Northern) paired with a location in the city, from Downtown out to Farmland.
 *
 * <p>The biomes are painted onto an existing world with {@code /csm biome}; they never generate
 * on their own. What a painted district gets is its climate's rain or snow, plant, water and sky
 * colours and outdoor temperature (which HVAC starts from), city-appropriate spawning (never
 * hostile mobs), and, when Dynamic Surroundings is installed, the location's soundscape and haze
 * (from {@code assets/csm_biomes/dsurround}, which Dynamic Surroundings reads from this jar on
 * its own; nothing here depends on it).</p>
 *
 * <p>Registration is Core's: this class builds the biomes and hands them to
 * {@link CsmBiomeRegistry}, which names them {@code csm:<path>}. With every climate on, the
 * module adds about 205 biomes, more than 1.12.2's 256 biome ids leave room for, so a full
 * install needs RoughlyEnoughIDs (as a full CSM install already does for block ids).</p>
 *
 * @since 2026.12
 */
@Mod(modid = CsmBiomes.MOD_ID,
     name = CsmBiomes.MOD_NAME,
     version = Tags.VERSION,
     dependencies = "required-after:csm@[" + Tags.VERSION + "]",
     acceptedMinecraftVersions = "[1.12.2]")
public class CsmBiomes {

  public static final String MOD_ID = "csm_biomes";
  public static final String MOD_NAME = "CSM: Biomes";

  /** Registration order fixes the discriminators: append, never insert. */
  public static final CsmNetwork NETWORK = CsmNetwork.create(MOD_ID);

  @Mod.Instance(MOD_ID)
  public static CsmBiomes instance;

  private static Logger logger;
  private static final List<Biome> CITY_BIOMES = new ArrayList<>();
  private static final List<String> ENABLED_CLIMATES = new ArrayList<>();

  public static Logger getLogger() {
    return logger;
  }

  /** @return every city biome this install registers, in table order */
  public static List<Biome> getCityBiomes() {
    return Collections.unmodifiableList(CITY_BIOMES);
  }

  /** @return the climates turned on in the config, in table order */
  public static List<String> getEnabledClimates() {
    return Collections.unmodifiableList(ENABLED_CLIMATES);
  }

  @Mod.EventHandler
  public void preInit(FMLPreInitializationEvent event) {
    logger = event.getModLog();
    logger.info("Pre-initializing " + MOD_NAME + " v" + Tags.VERSION);

    Configuration config = new Configuration(event.getSuggestedConfigurationFile());
    String[] climates = config.getStringList("enabledClimates", Configuration.CATEGORY_GENERAL,
        CityBiomeTable.CLIMATES.clone(),
        "The climates whose city biomes are registered: " + String.join(", ",
            CityBiomeTable.CLIMATES) + ". Each adds one biome per location (about 35)."
            + " Turn some off only if biome ids run short (no RoughlyEnoughIDs). WARNING: on an"
            + " existing world, turning a climate off turns every district painted with it back"
            + " into the world's default biome.", CityBiomeTable.CLIMATES);
    if (config.hasChanged()) {
      config.save();
    }
    Set<String> enabled = new LinkedHashSet<>(Arrays.asList(climates));
    for (String c : CityBiomeTable.CLIMATES) {
      if (enabled.contains(c)) {
        ENABLED_CLIMATES.add(c);
      }
    }

    for (CityBiomeSpec spec : CityBiomeTable.BIOMES) {
      if (!enabled.contains(spec.climate)) {
        continue;
      }
      CityBiome biome = new CityBiome(spec);
      BiomeDictionary.Type[] types = new BiomeDictionary.Type[spec.dictionaryTypes.length];
      for (int i = 0; i < types.length; i++) {
        types[i] = BiomeDictionary.Type.getType(spec.dictionaryTypes[i]);
      }
      CsmBiomeRegistry.register(spec.path, biome, types);
      CITY_BIOMES.add(biome);
    }
    logger.info("{} city biomes in {} climates", CITY_BIOMES.size(), ENABLED_CLIMATES.size());

    NETWORK.registerMessage(BiomeSyncPacket.Handler.class, BiomeSyncPacket.class, Side.CLIENT);
    BiomesSounds.registerSounds();
    CommandCsm.registerSubcommand("biome", new BiomeCommand());
    MinecraftForge.EVENT_BUS.register(new BiomePainter.TickHandler());
  }

  /**
   * Puts the city biomes' spawn lists back to what a city allows, after every mod has had its
   * chance to add spawns by biome type (see {@link CityBiome#enforceSpawns()}).
   */
  @Mod.EventHandler
  public void loadComplete(FMLLoadCompleteEvent event) {
    for (Biome b : CITY_BIOMES) {
      ((CityBiome) b).enforceSpawns();
    }
  }

  @Mod.EventHandler
  public void serverStopping(FMLServerStoppingEvent event) {
    BiomePainter.reset();
  }
}
