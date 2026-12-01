package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.CsmConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.RegistryEvent;
import org.apache.logging.log4j.Logger;

/**
 * The biomes the modules add, registered by Core so that every one is named {@code csm:<path>}
 * whichever jar ships it (the same arrangement as {@link CsmSoundRegistry}).
 *
 * <p>A module builds its {@link Biome} objects and hands them over from its {@code preInit}
 * with {@link #register}. Core's {@code Register<Biome>} listener names and registers them, then
 * tags them with their {@link BiomeDictionary} types (Forge refuses types on an unregistered
 * biome, so the module cannot do it itself in {@code preInit}).</p>
 *
 * <p>Registering a biome never makes it generate: nothing here adds a biome to
 * {@code BiomeManager}'s generation lists. A module that wants natural generation would have to
 * say so itself; CSM: Biomes deliberately does not (its biomes are painted on).</p>
 *
 * @since 2026.12
 */
public final class CsmBiomeRegistry {

  /** One biome handed over by a module. */
  private static final class Entry {

    final String path;
    final Biome biome;
    final BiomeDictionary.Type[] types;

    Entry(String path, Biome biome, BiomeDictionary.Type[] types) {
      this.path = path;
      this.biome = biome;
      this.types = types;
    }
  }

  /** Vanilla 1.12.2's biome id space; RoughlyEnoughIDs (mod id {@code jeid}) lifts it. */
  public static final int VANILLA_BIOME_ID_LIMIT = 256;

  private static final List<Entry> ENTRIES = new ArrayList<>();
  private static final Set<String> PATHS = new HashSet<>();

  private CsmBiomeRegistry() {
  }

  /**
   * Hands a biome to Core for registration as {@code csm:<path>}. Call from a module's
   * {@code preInit}; the biome must not have a registry name yet.
   *
   * @param path  the registry path, lower case; one already taken is an error
   * @param biome the biome
   * @param types its dictionary types, added once it is registered
   *
   * @since 2026.12
   */
  public static synchronized void register(String path, Biome biome,
      BiomeDictionary.Type... types) {
    if (!PATHS.add(path)) {
      throw new IllegalStateException("csm:" + path + " is already a registered biome");
    }
    ENTRIES.add(new Entry(path, biome, types));
  }

  /** @return how many biomes the modules have handed over */
  public static synchronized int count() {
    return ENTRIES.size();
  }

  /** @return the biomes handed over so far, in registration order */
  public static synchronized List<Biome> getBiomes() {
    List<Biome> out = new ArrayList<>(ENTRIES.size());
    for (Entry e : ENTRIES) {
      out.add(e.biome);
    }
    return Collections.unmodifiableList(out);
  }

  /**
   * Registers every handed-over biome. Called from Core's biome registry listener only.
   *
   * @param event  the biome registry event
   * @param logger Core's logger, for the id-space warning
   * @param idExtenderLoaded whether RoughlyEnoughIDs (or another id extender) is installed
   *
   * @since 2026.12
   */
  public static synchronized void registerAll(RegistryEvent.Register<Biome> event, Logger logger,
      boolean idExtenderLoaded) {
    if (ENTRIES.isEmpty()) {
      return;
    }
    int already = event.getRegistry().getValuesCollection().size();
    if (!idExtenderLoaded && already + ENTRIES.size() > VANILLA_BIOME_ID_LIMIT) {
      logger.fatal("CSM: Biomes adds {} biomes and {} are already registered, past Minecraft"
              + " 1.12.2's limit of {}. Install RoughlyEnoughIDs (with MixinBooter), or turn"
              + " climates off in config/csm_biomes.cfg; the game is about to stop with an"
              + " invalid biome id.", ENTRIES.size(), already, VANILLA_BIOME_ID_LIMIT);
    }
    for (Entry e : ENTRIES) {
      e.biome.setRegistryName(new ResourceLocation(CsmConstants.MOD_NAMESPACE, e.path));
      event.getRegistry().register(e.biome);
    }
    for (Entry e : ENTRIES) {
      if (e.types.length > 0) {
        BiomeDictionary.addTypes(e.biome, e.types);
      }
    }
  }
}
