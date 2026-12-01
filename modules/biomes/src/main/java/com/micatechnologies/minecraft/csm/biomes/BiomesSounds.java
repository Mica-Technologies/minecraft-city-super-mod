package com.micatechnologies.minecraft.csm.biomes;

import com.micatechnologies.minecraft.csm.codeutils.CsmSoundRegistry;
import com.micatechnologies.minecraft.csm.codeutils.ICsmSound;

/**
 * The CSM: Biomes city soundscape sounds: CC0 field recordings, trimmed and looped by
 * {@code dev-env-utils/scripts/fetch_city_sounds.py} (credits in
 * {@code assets/csm/sounds/biomes/CREDITS.md}). Nothing plays them from Java: Dynamic
 * Surroundings does, from the rules in {@code assets/csm_biomes/dsurround/}. Registering them
 * makes them {@code csm:} sound events it can name.
 *
 * <p>The beds ({@code city_traffic_heavy}, {@code city_park} ...) are looping backgrounds; the
 * rest are one-shot spot sounds.</p>
 *
 * @since 2026.12
 */
public enum BiomesSounds implements ICsmSound {
  CITY_TRAFFIC_HEAVY("city_traffic_heavy"),
  CITY_TRAFFIC_LIGHT("city_traffic_light"),
  CITY_DOWNTOWN_DAY("city_downtown_day"),
  CITY_DOWNTOWN_NIGHT("city_downtown_night"),
  CITY_CROWD("city_crowd"),
  CITY_PLAZA_FOUNTAIN("city_plaza_fountain"),
  CITY_NIGHTLIFE("city_nightlife"),
  CITY_MALL("city_mall"),
  CITY_HARBOR("city_harbor"),
  CITY_SURF("city_surf"),
  CITY_HIGHWAY("city_highway"),
  CITY_RAIL_YARD("city_rail_yard"),
  CITY_AIRPORT("city_airport"),
  CITY_INDUSTRIAL("city_industrial"),
  CITY_SUBURB_DAY("city_suburb_day"),
  CITY_SUBURB_NIGHT("city_suburb_night"),
  CITY_FARM("city_farm"),
  CITY_COUNTRYSIDE("city_countryside"),
  CITY_PARK("city_park"),
  CITY_TROPICAL_NIGHT("city_tropical_night"),
  CITY_DESERT_WIND("city_desert_wind"),
  CITY_WINTER_WIND("city_winter_wind"),
  CITY_RAIN_STREET("city_rain_street"),
  CITY_SKI_VILLAGE("city_ski_village"),
  CITY_CAMPUS("city_campus"),
  CITY_CAR_HORN("city_car_horn"),
  CITY_SIREN("city_siren"),
  CITY_BUS_BRAKES("city_bus_brakes"),
  CITY_MOTORCYCLE("city_motorcycle"),
  CITY_PIGEONS("city_pigeons"),
  CITY_GULLS("city_gulls"),
  CITY_FOGHORN("city_foghorn"),
  CITY_SHIP_HORN("city_ship_horn"),
  CITY_TRAIN_HORN("city_train_horn"),
  CITY_FREIGHT_CLANK("city_freight_clank"),
  CITY_JET("city_jet"),
  CITY_HELICOPTER("city_helicopter"),
  CITY_DOG_BARK("city_dog_bark"),
  CITY_LAWNMOWER("city_lawnmower"),
  CITY_KIDS_PLAYING("city_kids_playing"),
  CITY_CHURCH_BELLS("city_church_bells"),
  CITY_JACKHAMMER("city_jackhammer"),
  CITY_REVERSE_BEEP("city_reverse_beep"),
  CITY_ROOSTER("city_rooster"),
  CITY_COWS("city_cows"),
  CITY_TRACTOR("city_tractor"),
  CITY_SNOWPLOW("city_snowplow"),
  CITY_WIND_CHIMES("city_wind_chimes");

  private final String soundName;

  BiomesSounds(String soundName) {
    this.soundName = soundName;
  }

  @Override
  public String getSoundName() {
    return soundName;
  }

  /** Hands every sound to Core's sound registry; call from the module's {@code preInit}. */
  public static void registerSounds() {
    CsmSoundRegistry.register(values());
  }
}
