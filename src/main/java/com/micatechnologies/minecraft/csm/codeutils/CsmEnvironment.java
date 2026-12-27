package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * What the world feels like at a position, for anything that displays it. Core owns the
 * question so that a block which merely <em>reads</em> a temperature — a computer's status
 * screen, say — does not have to be built alongside the HVAC system that answers it best.
 *
 * <p>The answer comes from a {@link TemperatureProvider}. With no provider installed the
 * default one returns the biome baseline, which is exactly what the HVAC system returns when
 * there is no HVAC equipment in range; installing HVAC swaps in its own provider, which adds
 * the offset its equipment contributes. The baseline itself lives here rather than in HVAC
 * because it is world data, not equipment data, and both answers have to agree on it.</p>
 *
 * @author ah@micatechnologies.com
 * @version 1.0
 * @since 2026.9
 */
public class CsmEnvironment {

  /**
   * Answers what the temperature is at a position, in degrees Fahrenheit.
   *
   * @since 1.0
   */
  @FunctionalInterface
  public interface TemperatureProvider {

    /**
     * Gets the temperature at the given position.
     *
     * @param world the world to read
     * @param pos   the position to read at
     *
     * @return the temperature in degrees Fahrenheit
     *
     * @since 1.0
     */
    float getTemperatureAt(World world, BlockPos pos);
  }

  /**
   * The installed temperature provider. Volatile because a module installs it on the main
   * thread while reads happen on the tick and render threads.
   */
  private static volatile TemperatureProvider temperatureProvider =
      CsmEnvironment::getBaselineTemperatureAt;

  /**
   * Installs the provider that answers temperature queries. Called from the HVAC module's
   * pre-initialization; the last provider installed wins.
   *
   * @param provider the provider to answer with, or {@code null} to go back to the baseline
   *
   * @since 1.0
   */
  public static void setTemperatureProvider(TemperatureProvider provider) {
    temperatureProvider = provider != null ? provider : CsmEnvironment::getBaselineTemperatureAt;
  }

  /**
   * Gets the temperature in degrees Fahrenheit at the given position, as the installed provider
   * reports it.
   *
   * @param world the world to read
   * @param pos   the position to read at
   *
   * @return the temperature in degrees Fahrenheit
   *
   * @since 1.0
   */
  public static float getTemperatureAt(World world, BlockPos pos) {
    return temperatureProvider.getTemperatureAt(world, pos);
  }

  /**
   * Gets the biome baseline temperature at the given position, with no equipment contribution of
   * any kind. Not cached: the biome is stored per column and vanilla's temperature falls with
   * height above sea level, so two devices in one chunk may read different values, and looking it
   * up costs no more than a cache would.
   *
   * <p>Biome baseline mapping: {@code tempF = biomeTemp * 90 - 4}, approximately -4°F at
   * biome temp 0.0, ~68°F at 0.8 (plains), and ~176°F at 2.0 (desert).</p>
   *
   * @param world the world to read
   * @param pos   the position to read at
   *
   * @return the baseline temperature in degrees Fahrenheit
   *
   * @since 1.0
   */
  public static float getBaselineTemperatureAt(World world, BlockPos pos) {
    return world.getBiome(pos).getTemperature(pos) * 90.0f - 4.0f;
  }

  // Biome baseline mapping: tempF = biomeTemp * 90 - 4
  //   0.0 (Ice Plains) -> -4°F    (freezing)
  //   0.25 (Taiga)     -> 18.5°F  (cold)
  //   0.5 (Forest)     -> 41°F    (cool)
  //   0.8 (Plains)     -> 68°F    (comfortable)
  //   1.0 (Jungle)     -> 86°F    (warm)
  //   1.5 (Mesa)       -> 131°F   (hot - arid)
  //   2.0 (Desert)     -> 176°F   (scorching)
  // The high end is intentionally extreme to make coolers meaningful in hot biomes.
}
