package com.micatechnologies.minecraft.csm.biomes;

import java.util.Random;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A city biome: a climate paired with a location in the city (see {@link CityBiomeSpec}).
 *
 * <p>City biomes are painted onto an existing world ({@code /csm biome}); they never generate,
 * so there is no terrain or decoration here. What they change is what a painted district looks
 * and feels like: grass, foliage, water and sky colours, whether it rains, snows or stays dry,
 * the outdoor temperature HVAC starts from, and what spawns (never hostile mobs; farm animals
 * only in the open-land locations).</p>
 *
 * @since 2026.12
 */
public class CityBiome extends Biome {

  private final CityBiomeSpec spec;

  public CityBiome(CityBiomeSpec spec) {
    super(properties(spec));
    this.spec = spec;
    enforceSpawns();
  }

  /**
   * Sets the spawn lists to what a city biome allows: no hostile mobs ever; vanilla's farm
   * animals (sheep, pigs, chickens, cows) on the open-land locations and nothing elsewhere;
   * squid only in the water locations. Bats in the caves under the city stay.
   *
   * <p>Called from the constructor and again once every mod has loaded, because other mods add
   * spawns to biomes by dictionary type in their own initialisation (a city biome carries HOT,
   * COLD, SNOWY and so on), which would otherwise put their mobs back on the streets.</p>
   */
  void enforceSpawns() {
    spawnableMonsterList.clear();
    spawnableCreatureList.clear();
    if (spec.farmAnimals) {
      spawnableCreatureList.add(new SpawnListEntry(EntitySheep.class, 12, 4, 4));
      spawnableCreatureList.add(new SpawnListEntry(EntityPig.class, 10, 4, 4));
      spawnableCreatureList.add(new SpawnListEntry(EntityChicken.class, 10, 4, 4));
      spawnableCreatureList.add(new SpawnListEntry(EntityCow.class, 8, 4, 4));
    }
    spawnableWaterCreatureList.clear();
    if (spec.waterLocation) {
      spawnableWaterCreatureList.add(new SpawnListEntry(EntitySquid.class, 10, 4, 4));
    }
  }

  private static BiomeProperties properties(CityBiomeSpec spec) {
    BiomeProperties p = new BiomeProperties(spec.name)
        .setTemperature(spec.temperature)
        .setRainfall(spec.rainfall)
        .setBaseHeight(0.125F)
        .setHeightVariation(0.05F)
        .setWaterColor(spec.waterColor);
    if (spec.precipitation == CityBiomeSpec.Precipitation.SNOW) {
      p.setSnowEnabled();
    } else if (spec.precipitation == CityBiomeSpec.Precipitation.NONE) {
      p.setRainDisabled();
    }
    return p;
  }

  /** @return the table row this biome was built from */
  public CityBiomeSpec getSpec() {
    return spec;
  }

  /** Painted on, never generated: nothing to decorate. */
  @Override
  public void decorate(World worldIn, Random rand, BlockPos pos) {
  }

  @Override
  @SideOnly(Side.CLIENT)
  public int getGrassColorAtPos(BlockPos pos) {
    return getModdedBiomeGrassColor(spec.grassColor);
  }

  @Override
  @SideOnly(Side.CLIENT)
  public int getFoliageColorAtPos(BlockPos pos) {
    return getModdedBiomeFoliageColor(spec.foliageColor);
  }

  @Override
  @SideOnly(Side.CLIENT)
  public int getSkyColorByTemp(float currentTemperature) {
    return spec.skyColor;
  }
}
