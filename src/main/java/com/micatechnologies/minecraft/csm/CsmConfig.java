package com.micatechnologies.minecraft.csm;

import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;
import org.apache.logging.log4j.LogManager;

/**
 * The configuration for the mod.
 *
 * @version 1.0
 * @since 2023.3.1
 */
public class CsmConfig {

  /**
   * The category for general configuration options.
   *
   * @since 1.0
   */
  private static final String CATEGORY_GENERAL = "general";

  /**
   * The category for wiki configuration options.
   *
   * @since 1.0
   */
  private static final String CATEGORY_WIKI = "wiki";

  /**
   * The category for traffic pole configuration options.
   */
  private static final String CATEGORY_TRAFFIC_POLES = "trafficPoles";

  /**
   * The configuration field name for the generateWikiFiles option.
   *
   * @since 1.0
   */
  private static final String FIELD_KEY_GENERATE_WIKI_FILES = "generateWikiFiles";

  /**
   * The configuration field name for the wikiFilesFolder option.
   *
   * @since 1.0
   */
  private static final String FIELD_KEY_WIKI_FILES_FOLDER = "wikiFilesFolder";

  /**
   * The configuration field comment for the generateWikiFiles option.
   *
   * @since 1.0
   */
  private static final String FIELD_DESCRIPTION_GENERATE_WIKI_FILES =
      "Set to true to enable generating wiki files for the mod.";

  /**
   * The configuration field comment for the wikiFilesFolder option.
   *
   * @since 1.0
   */
  private static final String FIELD_DESCRIPTION_WIKI_FILES_FOLDER =
      "The folder to generate wiki files in (relative to Minecraft install).";

  /**
   * The configuration field default value for the generateWikiFiles option.
   *
   * @since 1.0
   */
  private static final boolean FIELD_DEFAULT_GENERATE_WIKI_FILES = false;

  /**
   * The configuration field default value for the wikiFilesFolder option.
   *
   * @since 1.0
   */
  private static final String FIELD_DEFAULT_WIKI_FILES_FOLDER = "csmWiki";

  private static final String FIELD_KEY_ENABLE_STROBE_EFFECT = "enableStrobeEffect";
  private static final String FIELD_DESCRIPTION_ENABLE_STROBE_EFFECT =
      "Set to false to disable the visual strobe flash effect on fire alarm strobe devices.";
  private static final boolean FIELD_DEFAULT_ENABLE_STROBE_EFFECT = true;

  private static final String FIELD_KEY_ENABLE_STROBE_ROOM_FLASH = "enableStrobeRoomFlash";
  private static final String FIELD_DESCRIPTION_ENABLE_STROBE_ROOM_FLASH =
      "Set to false to stop a flashing fire alarm strobe from lighting up the room around you. "
          + "The strobe itself still flashes. With this on, each flash of a strobe near you "
          + "briefly brightens everything dark on screen, once a second for as long as the alarm "
          + "runs; turn it off if a flashing screen bothers you. Drawn on performanceMode HIGH "
          + "and CUSTOM only, and never when enableStrobeEffect is false.";
  private static final boolean FIELD_DEFAULT_ENABLE_STROBE_ROOM_FLASH = true;

  private static final String FIELD_KEY_STROBE_ROOM_FLASH_STRENGTH = "strobeRoomFlashStrength";
  private static final String FIELD_DESCRIPTION_STROBE_ROOM_FLASH_STRENGTH =
      "How far a fire alarm strobe right beside you lifts a dark room towards full brightness "
          + "when it flashes, in percent. 0 turns the room flash off.";
  private static final int FIELD_DEFAULT_STROBE_ROOM_FLASH_STRENGTH = 60;

  private static final String FIELD_KEY_ENABLE_UPDATE_CHECK = "enableUpdateCheck";
  private static final String FIELD_DESCRIPTION_ENABLE_UPDATE_CHECK =
      "Set to false to disable automatic update checking on world join.";
  private static final boolean FIELD_DEFAULT_ENABLE_UPDATE_CHECK = true;

  private static final String FIELD_KEY_ENABLE_THERMOSTAT_DISPLAY = "enableThermostatDisplay";
  private static final String FIELD_DESCRIPTION_ENABLE_THERMOSTAT_DISPLAY =
      "Set to true to enable the dynamic in-world display on HVAC thermostats showing time, "
          + "room temperature, and outside temperature.";
  private static final boolean FIELD_DEFAULT_ENABLE_THERMOSTAT_DISPLAY = true;

  private static final String FIELD_KEY_ANIMATE_DOORS = "animateDoors";
  private static final String FIELD_DESCRIPTION_ANIMATE_DOORS =
      "Set to false to have doors snap open and shut instead of swinging. This only changes how "
          + "doors are drawn, so each player's own setting applies and it need not match the "
          + "server's.";
  private static final boolean FIELD_DEFAULT_ANIMATE_DOORS = true;

  private static final String FIELD_KEY_ARROW_BOARD_SPEED_PERCENT = "arrowBoardSpeedPercent";
  private static final String FIELD_DESCRIPTION_ARROW_BOARD_SPEED_PERCENT =
      "How fast work zone arrow boards run their sequences, as a percentage of the standard "
          + "rate. 100 is the default; lower is slower and higher is faster. 50 runs every "
          + "sequence at half speed, 200 at double.";
  private static final int FIELD_DEFAULT_ARROW_BOARD_SPEED_PERCENT = 100;
  private static final int FIELD_MIN_ARROW_BOARD_SPEED_PERCENT = 10;
  private static final int FIELD_MAX_ARROW_BOARD_SPEED_PERCENT = 400;

  private static final String FIELD_KEY_TRAFFIC_POLE_IGNORE_BLOCKS = "trafficPoleIgnoreBlocks";
  private static final String FIELD_DESCRIPTION_TRAFFIC_POLE_IGNORE_BLOCKS =
      "Additional block registry names that traffic poles should NOT visually connect/mount to, "
          + "beyond the mod's built-in list. Entries may be fully qualified "
          + "(\"modid:blockname\") or a bare name (\"blockname\") which is treated as "
          + "\"minecraft:<name>\". Invalid entries are logged and ignored. "
          + "Manageable in-game by ops via \"/csm poleignore add|remove <block>\".";
  private static final String[] FIELD_DEFAULT_TRAFFIC_POLE_IGNORE_BLOCKS = new String[0];

  private static final String CATEGORY_PARKING = "parking";
  private static final String CATEGORY_PARKING_DESCRIPTION =
      "Parking meters and pay stations. Each meter's owner sets its own rate within the caps "
          + "below; the defaults are what a newly placed meter starts with. The money rate is "
          + "used when the optional economy mod is installed and allows the csm_roads "
          + "integration, the emerald rate otherwise.";
  private static final int FIELD_DEFAULT_PARKING_EMERALDS_PER_BLOCK = 1;
  private static final int FIELD_DEFAULT_PARKING_MINUTES_PER_BLOCK = 15;
  private static final int FIELD_DEFAULT_PARKING_MAX_MINUTES = 240;
  private static final double FIELD_DEFAULT_PARKING_MONEY_PER_BLOCK = 1.00;
  private static final int FIELD_DEFAULT_PARKING_CAP_MINUTES = 1440;
  private static final int FIELD_DEFAULT_PARKING_CAP_EMERALDS = 64;
  private static final double FIELD_DEFAULT_PARKING_CAP_MONEY = 100.0;

  private static final String CATEGORY_SHOPS = "shops";
  private static final String CATEGORY_SHOPS_DESCRIPTION =
      "The Market & Store tab's shop shelves, cases, coolers and vending machines. A shop sells "
          + "one item (and may buy it back). Prices are money when the optional economy mod is "
          + "installed and allows the csm_furnishings integration, emeralds otherwise.";
  private static final boolean FIELD_DEFAULT_SHOPS_DECORATIVE_ONLY = false;
  private static final double FIELD_DEFAULT_SHOPS_MAX_MONEY_PRICE = 1000000.0;
  private static final int FIELD_DEFAULT_SHOPS_MAX_EMERALD_PRICE = 576;
  private static final int FIELD_DEFAULT_SHOPS_RENDER_DISTANCE = 32;
  private static final int FIELD_DEFAULT_SHOPS_LABEL_DISTANCE = 8;

  private static final String CATEGORY_PAWN = "pawn";
  private static final String CATEGORY_PAWN_DESCRIPTION =
      "The Market & Store tab's pawn shop: server-run blocks that buy any item a player hands "
          + "them. An item's value is its entry in config/csm/pawn_values.json if it has one, "
          + "else what its crafting, smelting or Fabricator recipe costs from the raw values in "
          + "that file, else defaultValue. A player is paid payoutFraction of it: money when the "
          + "optional economy mod is installed and allows the csm_furnishings integration, "
          + "emeralds at moneyPerEmerald otherwise.";
  private static final boolean FIELD_DEFAULT_PAWN_ENABLED = true;
  private static final double FIELD_DEFAULT_PAWN_PAYOUT_FRACTION = 0.5;
  private static final double FIELD_DEFAULT_PAWN_RESALE_MARKUP = 1.5;
  private static final double FIELD_DEFAULT_PAWN_DEFAULT_VALUE = 1.0;
  private static final double FIELD_DEFAULT_PAWN_MONEY_PER_EMERALD = 10.0;
  private static final double FIELD_DEFAULT_PAWN_SMELT_FUEL_COST = 0.05;
  private static final double FIELD_DEFAULT_PAWN_ENCHANT_VALUE_PER_LEVEL = 2.0;
  private static final double FIELD_DEFAULT_PAWN_MAX_PAYOUT_PER_DAY = 0.0;
  private static final boolean FIELD_DEFAULT_PAWN_ALLOW_CREATIVE = false;
  private static final boolean FIELD_DEFAULT_PAWN_BIN_ACCEPTS_HOPPERS = true;

  private static final String CATEGORY_PARKS = "parks";
  private static final String CATEGORY_PARKS_DESCRIPTION =
      "Parks & Greenery (csm_parks): the tree tools.";
  private static final String FIELD_KEY_CHAINSAW_BRUSH_PILES = "chainsawBrushPiles";
  private static final String FIELD_DESCRIPTION_CHAINSAW_BRUSH_PILES =
      "How many brush piles a tree felled with the chainsaw leaves around its stump: NONE, FEW "
          + "or MANY. They are placed only on open ground under the sky, never replacing a "
          + "block.";
  private static final String FIELD_DEFAULT_CHAINSAW_BRUSH_PILES = "FEW";
  private static final String[] FIELD_VALUES_CHAINSAW_BRUSH_PILES = {"NONE", "FEW", "MANY"};

  private static final String CATEGORY_AUTO_DOORS = "automaticDoors";
  private static final String CATEGORY_AUTO_DOORS_DESCRIPTION =
      "Building Materials (csm_building): the automatic sliding doors' approach sensor, on the "
          + "server. A sliding door opens when a player comes within sensorRange blocks of either "
          + "face, as a header-mounted motion sensor would, and shuts a few seconds after the "
          + "last one has gone. Only the doors near a player are ever looked at.";
  private static final String FIELD_KEY_AUTO_DOOR_SENSOR = "sensorEnabled";
  private static final String FIELD_DESCRIPTION_AUTO_DOOR_SENSOR =
      "Whether automatic sliding doors open as a player approaches. Off, they open only for "
          + "redstone, a click, a linked keypad or button, or an old activation mat.";
  private static final boolean FIELD_DEFAULT_AUTO_DOOR_SENSOR = true;
  private static final String FIELD_KEY_AUTO_DOOR_SENSOR_RANGE = "sensorRange";
  private static final String FIELD_DESCRIPTION_AUTO_DOOR_SENSOR_RANGE =
      "How far in front of or behind a sliding door, in blocks, a player opens it.";
  private static final float FIELD_DEFAULT_AUTO_DOOR_SENSOR_RANGE = 2.5F;
  private static final String FIELD_KEY_AUTO_DOOR_SENSOR_INTERVAL = "sensorIntervalTicks";
  private static final String FIELD_DESCRIPTION_AUTO_DOOR_SENSOR_INTERVAL =
      "How often the sensor looks, in ticks (20 a second). Higher is cheaper on a busy server "
          + "and a door a little slower to notice someone.";
  private static final int FIELD_DEFAULT_AUTO_DOOR_SENSOR_INTERVAL = 4;

  private static boolean autoDoorSensor = FIELD_DEFAULT_AUTO_DOOR_SENSOR;
  private static float autoDoorSensorRange = FIELD_DEFAULT_AUTO_DOOR_SENSOR_RANGE;
  private static int autoDoorSensorInterval = FIELD_DEFAULT_AUTO_DOOR_SENSOR_INTERVAL;

  private static final String CATEGORY_HVAC = "hvac";
  private static final String CATEGORY_HVAC_DESCRIPTION =
      "The HVAC module's thermal simulation (csm_hvac), on the server. The full simulation finds "
          + "every room an HVAC device is in and moves its temperature once a second, which on a "
          + "large server with thousands of devices costs several milliseconds a tick. "
          + "Lightweight mode simulates nothing: a thermostat, and the HUD of a player indoors "
          + "near HVAC, read the thermostat's setpoint, and linked units run at a steady part "
          + "load.";
  private static final String FIELD_KEY_HVAC_LIGHTWEIGHT_MODE = "lightweightMode";
  private static final String FIELD_DESCRIPTION_HVAC_LIGHTWEIGHT_MODE =
      "OFF (always the full simulation), ON (always lightweight), or AUTO (lightweight while "
          + "more HVAC devices are loaded than lightweightAutoDevices, the full simulation again "
          + "once fewer than three quarters of that number have been loaded for five minutes). "
          + "Applies on /csm reloadconfig without a restart.";
  private static final String FIELD_DEFAULT_HVAC_LIGHTWEIGHT_MODE = "AUTO";
  private static final String[] FIELD_VALUES_HVAC_LIGHTWEIGHT_MODE = {"OFF", "ON", "AUTO"};
  private static final int FIELD_DEFAULT_HVAC_LIGHTWEIGHT_AUTO_DEVICES = 2000;

  private static String hvacLightweightMode = FIELD_DEFAULT_HVAC_LIGHTWEIGHT_MODE;
  private static int hvacLightweightAutoDevices = FIELD_DEFAULT_HVAC_LIGHTWEIGHT_AUTO_DEVICES;
  private static final int FIELD_DEFAULT_HVAC_MAX_ROOM_CELLS = 40_000;
  private static int hvacMaxRoomCells = FIELD_DEFAULT_HVAC_MAX_ROOM_CELLS;

  private static final String CATEGORY_ZIPLINE = "zipline";
  private static final String CATEGORY_ZIPLINE_DESCRIPTION =
      "The Parks module's rideable zipline (csm_parks), on the server: how long a line may be and "
          + "how fast a rider goes. A rider runs downhill under gravity up to maxSpeed, a level "
          + "or rising line's trolley pulls at minSpeed, and every line brakes to a walk before "
          + "its landing anchor.";
  private static final int FIELD_DEFAULT_ZIPLINE_MAX_LENGTH = 128;
  private static final double FIELD_DEFAULT_ZIPLINE_MAX_SPEED = 14.0;
  private static final double FIELD_DEFAULT_ZIPLINE_MIN_SPEED = 3.0;
  private static int ziplineMaxLength = FIELD_DEFAULT_ZIPLINE_MAX_LENGTH;
  private static double ziplineMaxSpeed = FIELD_DEFAULT_ZIPLINE_MAX_SPEED;
  private static double ziplineMinSpeed = FIELD_DEFAULT_ZIPLINE_MIN_SPEED;

  private static final String CATEGORY_FIRE_ALARMS = "fireAlarms";
  private static final String CATEGORY_FIRE_ALARMS_DESCRIPTION =
      "The Life Safety module's fire alarms (csm_lifesafety), on the server: how far a player "
          + "hears the appliances, and whether a panel in alarm keeps its own chunk loaded. A "
          + "player hears a horn, bell or sounder within hornHearingRange blocks of one, and a "
          + "voice evacuation or storm message within voiceEvacHearingRange blocks of a speaker; "
          + "the volume falls off over that distance. Applies on /csm reloadconfig, to sounds "
          + "started after it.";
  private static final int FIELD_DEFAULT_FIRE_ALARM_HORN_RANGE = 32;
  private static final int FIELD_DEFAULT_FIRE_ALARM_VOICE_RANGE = 48;
  private static final boolean FIELD_DEFAULT_FIRE_ALARM_KEEP_LOADED = true;
  private static int fireAlarmHornRange = FIELD_DEFAULT_FIRE_ALARM_HORN_RANGE;
  private static int fireAlarmVoiceRange = FIELD_DEFAULT_FIRE_ALARM_VOICE_RANGE;
  private static boolean fireAlarmKeepLoaded = FIELD_DEFAULT_FIRE_ALARM_KEEP_LOADED;
  private static final String FIELD_DEFAULT_FIRE_ALARM_ANNOUNCEMENTS = "EVERYONE";
  private static final String[] FIELD_VALUES_FIRE_ALARM_ANNOUNCEMENTS = {"OFF", "NEARBY",
      "EVERYONE"};
  private static String fireAlarmAnnouncements = FIELD_DEFAULT_FIRE_ALARM_ANNOUNCEMENTS;

  private static final String CATEGORY_PERFORMANCE = "performance";
  private static final String CATEGORY_PERFORMANCE_DESCRIPTION =
      "Client memory. Minecraft builds chunk meshes with a pool of builders in direct (off-heap) "
          + "memory, sized from your heap and processor count, and a builder that meets a heavy "
          + "chunk section grows and never shrinks. These settings keep that pool from filling "
          + "direct memory, which crashes the game with \"OutOfMemoryError: Direct buffer "
          + "memory\" after a while in a busy city. Each player's own setting applies.";
  private static final boolean FIELD_DEFAULT_TRIM_CHUNK_BUILDERS = true;
  private static final int FIELD_DEFAULT_CHUNK_BUILDER_BUDGET_PERCENT = 40;
  private static final int FIELD_DEFAULT_CHUNK_BUILDER_LIMIT = 0;

  private static boolean trimChunkBuilders = FIELD_DEFAULT_TRIM_CHUNK_BUILDERS;
  private static int chunkBuilderBudgetPercent = FIELD_DEFAULT_CHUNK_BUILDER_BUDGET_PERCENT;
  private static int chunkBuilderLimit = FIELD_DEFAULT_CHUNK_BUILDER_LIMIT;
  private static final String FIELD_KEY_SHARE_OTHER_MODS_QUADS = "shareOtherModsQuads";
  private static final String FIELD_DESCRIPTION_SHARE_OTHER_MODS_QUADS =
      "Heap, not direct memory: after the models are baked, let every other mod's plain baked "
          + "models share their identical quads, as CSM's own always do (each mod's only with "
          + "its own). Some mods bake the same quad many times over, and in a large pack that "
          + "can be a few hundred megabytes. Off by default, since it relies on those mods "
          + "never changing a quad once it is baked, which CSM cannot check for them. Takes "
          + "effect at the next launch or resource reload, or at once with /csmclient "
          + "quadsharing on. Not affected by performanceMode.";
  private static final boolean FIELD_DEFAULT_SHARE_OTHER_MODS_QUADS = false;
  private static boolean shareOtherModsQuads = FIELD_DEFAULT_SHARE_OTHER_MODS_QUADS;

  private static final String FIELD_KEY_PERFORMANCE_MODE = "performanceMode";
  private static final String FIELD_DESCRIPTION_PERFORMANCE_MODE =
      "How much CSM draws, and how much memory it lets Minecraft keep: HIGH (everything, the "
          + "default), MEDIUM, LOW, or CUSTOM to use the entries marked \"CUSTOM only\" below. "
          + "On HIGH, MEDIUM and LOW the switches in the general category (enableStrobeEffect, "
          + "enableStrobeRoomFlash, animateDoors, enableThermostatDisplay) and trimChunkBuilders can still turn a thing "
          + "off but never on; on CUSTOM they decide on their own. Change it in game with "
          + "/csmclient performance <high|medium|low|custom>.";
  private static final String FIELD_DEFAULT_PERFORMANCE_MODE = "HIGH";
  private static final String[] FIELD_VALUES_PERFORMANCE_MODE =
      {"HIGH", "MEDIUM", "LOW", "CUSTOM"};
  private static final String[] FIELD_VALUES_STROBE_DETAIL = {"FULL", "CONE", "LENS"};

  private static String performanceMode = FIELD_DEFAULT_PERFORMANCE_MODE;
  private static int customMaxRenderDistance = 0;
  private static int customSignDetailDistance = 64;
  private static int customArrowBoardHaloDistance = 48;
  private static String customStrobeDetail = "FULL";
  private static boolean customEmergencyLightGlow = true;
  private static int customThermostatDisplayDistance = 0;
  private static boolean customIncandescentFade = true;
  private static boolean customAdBoardTransitions = true;

  private static String chainsawBrushPiles = FIELD_DEFAULT_CHAINSAW_BRUSH_PILES;

  private static int parkingEmeraldsPerBlock = FIELD_DEFAULT_PARKING_EMERALDS_PER_BLOCK;
  private static int parkingMinutesPerBlock = FIELD_DEFAULT_PARKING_MINUTES_PER_BLOCK;
  private static int parkingMaxMinutes = FIELD_DEFAULT_PARKING_MAX_MINUTES;
  private static double parkingMoneyPerBlock = FIELD_DEFAULT_PARKING_MONEY_PER_BLOCK;
  private static int parkingCapMinutes = FIELD_DEFAULT_PARKING_CAP_MINUTES;
  private static int parkingCapEmeralds = FIELD_DEFAULT_PARKING_CAP_EMERALDS;
  private static double parkingCapMoney = FIELD_DEFAULT_PARKING_CAP_MONEY;

  private static boolean shopsDecorativeOnly = FIELD_DEFAULT_SHOPS_DECORATIVE_ONLY;
  private static double shopsMaxMoneyPrice = FIELD_DEFAULT_SHOPS_MAX_MONEY_PRICE;
  private static int shopsMaxEmeraldPrice = FIELD_DEFAULT_SHOPS_MAX_EMERALD_PRICE;
  private static int shopsRenderDistance = FIELD_DEFAULT_SHOPS_RENDER_DISTANCE;
  private static int shopsLabelDistance = FIELD_DEFAULT_SHOPS_LABEL_DISTANCE;

  private static boolean pawnEnabled = FIELD_DEFAULT_PAWN_ENABLED;
  private static double pawnPayoutFraction = FIELD_DEFAULT_PAWN_PAYOUT_FRACTION;
  private static double pawnResaleMarkup = FIELD_DEFAULT_PAWN_RESALE_MARKUP;
  private static double pawnDefaultValue = FIELD_DEFAULT_PAWN_DEFAULT_VALUE;
  private static double pawnMoneyPerEmerald = FIELD_DEFAULT_PAWN_MONEY_PER_EMERALD;
  private static double pawnSmeltFuelCost = FIELD_DEFAULT_PAWN_SMELT_FUEL_COST;
  private static double pawnEnchantValuePerLevel = FIELD_DEFAULT_PAWN_ENCHANT_VALUE_PER_LEVEL;
  private static double pawnMaxPayoutPerDay = FIELD_DEFAULT_PAWN_MAX_PAYOUT_PER_DAY;
  private static boolean pawnAllowCreative = FIELD_DEFAULT_PAWN_ALLOW_CREATIVE;
  private static boolean pawnBinAcceptsHoppers = FIELD_DEFAULT_PAWN_BIN_ACCEPTS_HOPPERS;

  /**
   * The configuration field value for the enableUpdateCheck option.
   */
  private static boolean enableStrobeEffect;

  private static boolean enableStrobeRoomFlash = FIELD_DEFAULT_ENABLE_STROBE_ROOM_FLASH;
  private static int strobeRoomFlashStrength = FIELD_DEFAULT_STROBE_ROOM_FLASH_STRENGTH;

  private static boolean enableUpdateCheck;
  private static boolean enableThermostatDisplay;
  private static boolean animateDoors = FIELD_DEFAULT_ANIMATE_DOORS;

  /**
   * How fast arrow boards run their sequences, as a percentage of the standard rate.
   *
   * @since 2026.9
   */
  private static int arrowBoardSpeedPercent;

  /**
   * The configuration field value for the generateWikiFiles option.
   *
   * @since 1.0
   */
  private static boolean generateWikiFiles;

  /**
   * The configuration field value for the wikiFilesFolder option.
   *
   * @since 1.0
   */
  private static String wikiFilesFolder;

  /**
   * Parsed, immutable set of registry IDs that traffic poles should skip when evaluating
   * adjacency. Rebuilt on every load/reload and every runtime add/remove, so the field reference
   * is what changes (replace-by-reference), not the set itself — safe to read concurrently without
   * a lock. Volatile guarantees the pole render path always observes the most recent reference.
   */
  private static volatile Set<ResourceLocation> trafficPoleIgnoreBlockIds =
      Collections.emptySet();

  /**
   * Monotonically incremented whenever the config (or any runtime-mutable piece of it) changes.
   * Consumers that cache anything derived from config can compare their last-seen value against
   * this to detect staleness without string-comparing the whole set.
   */
  private static volatile int configVersion = 0;

  /**
   * The configuration object. This is initialized by {@link #init(File)}, and should not be
   * accessed directly.
   *
   * @since 1.0
   */
  private static Configuration config;

  /**
   * Initializes the configuration object.
   *
   * @param configFile the configuration file
   *
   * @since 1.0
   */
  static void init(File configFile) {
    if (config == null) {
      config = new Configuration(configFile);
      packConfigFile = new File(configFile.getParentFile(), PACK_CONFIG_FILE_NAME);
      loadConfig();
    }
  }

  /** The modpack's own file, beside {@code csm.cfg}. */
  private static final String PACK_CONFIG_FILE_NAME = "csm_pack.cfg";

  private static File packConfigFile;

  /** {@code chunkBuilderLimit} from {@code csm_pack.cfg}; 0 when absent. */
  private static int packChunkBuilderLimit = 0;

  /**
   * Reads {@code config/csm_pack.cfg}, the file a modpack ships to set limits for its players
   * without touching their {@code csm.cfg}. The game only reads it, never writes or creates it, so
   * a launcher can refresh it on every launch without overwriting anything a player chose (a
   * {@code csm.cfg} shipped the same way would wipe their performance mode and switches each
   * time). A missing or unreadable file sets nothing.
   */
  private static void loadPackConfig() {
    packChunkBuilderLimit = 0;
    if (packConfigFile == null || !packConfigFile.isFile()) {
      return;
    }
    try {
      Configuration pack = new Configuration(packConfigFile);
      pack.load();
      // Read without creating: an absent entry must not be written back, and nothing is saved
      if (pack.hasCategory(CATEGORY_PERFORMANCE)
          && pack.getCategory(CATEGORY_PERFORMANCE).containsKey("chunkBuilderLimit")) {
        packChunkBuilderLimit = Math.max(0, Math.min(1024,
            pack.getCategory(CATEGORY_PERFORMANCE).get("chunkBuilderLimit").getInt(0)));
      }
      Csm.getLogger().info("Read {}: chunkBuilderLimit {}", PACK_CONFIG_FILE_NAME,
          packChunkBuilderLimit);
    } catch (Exception e) {
      Csm.getLogger().warn("Could not read {}; it sets nothing", PACK_CONFIG_FILE_NAME, e);
      packChunkBuilderLimit = 0;
    }
  }

  /**
   * The modpack's cap on chunk builders, from {@code config/csm_pack.cfg}; 0 for none. Like the
   * player's own {@code chunkBuilderLimit}, it can only lower the number.
   *
   * @return the cap, 0 for none
   *
   * @since 2026.10
   */
  public static int getPackChunkBuilderLimit() {
    return packChunkBuilderLimit;
  }

  /**
   * Loads the configuration from the configuration file.
   *
   * @since 1.0
   */
  private static void loadConfig() {
    enableStrobeEffect = config.getBoolean(FIELD_KEY_ENABLE_STROBE_EFFECT, CATEGORY_GENERAL,
        FIELD_DEFAULT_ENABLE_STROBE_EFFECT, FIELD_DESCRIPTION_ENABLE_STROBE_EFFECT);
    enableStrobeRoomFlash = config.getBoolean(FIELD_KEY_ENABLE_STROBE_ROOM_FLASH,
        CATEGORY_GENERAL, FIELD_DEFAULT_ENABLE_STROBE_ROOM_FLASH,
        FIELD_DESCRIPTION_ENABLE_STROBE_ROOM_FLASH);
    strobeRoomFlashStrength = config.getInt(FIELD_KEY_STROBE_ROOM_FLASH_STRENGTH,
        CATEGORY_GENERAL, FIELD_DEFAULT_STROBE_ROOM_FLASH_STRENGTH, 0, 100,
        FIELD_DESCRIPTION_STROBE_ROOM_FLASH_STRENGTH);
    enableUpdateCheck = config.getBoolean(FIELD_KEY_ENABLE_UPDATE_CHECK, CATEGORY_GENERAL,
        FIELD_DEFAULT_ENABLE_UPDATE_CHECK, FIELD_DESCRIPTION_ENABLE_UPDATE_CHECK);
    enableThermostatDisplay = config.getBoolean(FIELD_KEY_ENABLE_THERMOSTAT_DISPLAY,
        CATEGORY_GENERAL, FIELD_DEFAULT_ENABLE_THERMOSTAT_DISPLAY,
        FIELD_DESCRIPTION_ENABLE_THERMOSTAT_DISPLAY);
    animateDoors = config.getBoolean(FIELD_KEY_ANIMATE_DOORS, CATEGORY_GENERAL,
        FIELD_DEFAULT_ANIMATE_DOORS, FIELD_DESCRIPTION_ANIMATE_DOORS);
    generateWikiFiles = config.getBoolean(FIELD_KEY_GENERATE_WIKI_FILES, CATEGORY_WIKI,
        FIELD_DEFAULT_GENERATE_WIKI_FILES, FIELD_DESCRIPTION_GENERATE_WIKI_FILES);
    wikiFilesFolder = config.getString(FIELD_KEY_WIKI_FILES_FOLDER, CATEGORY_WIKI,
        FIELD_DEFAULT_WIKI_FILES_FOLDER, FIELD_DESCRIPTION_WIKI_FILES_FOLDER);

    arrowBoardSpeedPercent = config.getInt(FIELD_KEY_ARROW_BOARD_SPEED_PERCENT, CATEGORY_GENERAL,
        FIELD_DEFAULT_ARROW_BOARD_SPEED_PERCENT, FIELD_MIN_ARROW_BOARD_SPEED_PERCENT,
        FIELD_MAX_ARROW_BOARD_SPEED_PERCENT, FIELD_DESCRIPTION_ARROW_BOARD_SPEED_PERCENT);

    String[] rawIgnores = config.getStringList(FIELD_KEY_TRAFFIC_POLE_IGNORE_BLOCKS,
        CATEGORY_TRAFFIC_POLES, FIELD_DEFAULT_TRAFFIC_POLE_IGNORE_BLOCKS,
        FIELD_DESCRIPTION_TRAFFIC_POLE_IGNORE_BLOCKS);
    trafficPoleIgnoreBlockIds = parseBlockIds(rawIgnores);

    config.setCategoryComment(CATEGORY_PARKING, CATEGORY_PARKING_DESCRIPTION);
    parkingCapMinutes = config.getInt("capMinutes", CATEGORY_PARKING,
        FIELD_DEFAULT_PARKING_CAP_MINUTES, 1, 525600,
        "The most time an owner may let a meter sell ahead, in minutes.");
    parkingCapEmeralds = config.getInt("capEmeraldsPerBlock", CATEGORY_PARKING,
        FIELD_DEFAULT_PARKING_CAP_EMERALDS, 1, 4096,
        "The most emeralds an owner may charge per block of time.");
    parkingCapMoney = getDoubleClamped(CATEGORY_PARKING, "capMoneyPerBlock",
        FIELD_DEFAULT_PARKING_CAP_MONEY,
        "The most money an owner may charge per block of time.", 0.01, 1000000.0);
    parkingEmeraldsPerBlock = config.getInt("defaultEmeraldsPerBlock", CATEGORY_PARKING,
        FIELD_DEFAULT_PARKING_EMERALDS_PER_BLOCK, 1, 4096,
        "Emeralds a new meter charges per block of time.");
    parkingMinutesPerBlock = config.getInt("defaultMinutesPerBlock", CATEGORY_PARKING,
        FIELD_DEFAULT_PARKING_MINUTES_PER_BLOCK, 1, 1440,
        "Minutes of parking a new meter sells per block (per payment).");
    parkingMaxMinutes = config.getInt("defaultMaxMinutes", CATEGORY_PARKING,
        FIELD_DEFAULT_PARKING_MAX_MINUTES, 1, 525600,
        "The most time a new meter sells ahead, in minutes.");
    parkingMoneyPerBlock = getDoubleClamped(CATEGORY_PARKING, "defaultMoneyPerBlock",
        FIELD_DEFAULT_PARKING_MONEY_PER_BLOCK,
        "Money a new meter charges per block of time, in the economy's currency.", 0.01,
        1000000.0);
    config.setCategoryComment(CATEGORY_SHOPS, CATEGORY_SHOPS_DESCRIPTION);
    shopsDecorativeOnly = config.getBoolean("decorativeOnly", CATEGORY_SHOPS,
        FIELD_DEFAULT_SHOPS_DECORATIVE_ONLY,
        "Make every shop decorative: shops still show their item and price, but nothing can be "
            + "bought or sold. Owners can also make a single shop decorative.");
    shopsMaxMoneyPrice = getDoubleClamped(CATEGORY_SHOPS, "maxMoneyPrice",
        FIELD_DEFAULT_SHOPS_MAX_MONEY_PRICE,
        "The most money a shop may ask or pay per trade, in the economy's currency.", 0.01,
        1000000000.0);
    shopsMaxEmeraldPrice = config.getInt("maxEmeraldPrice", CATEGORY_SHOPS,
        FIELD_DEFAULT_SHOPS_MAX_EMERALD_PRICE, 1, 2304,
        "The most emeralds a shop may ask or pay per trade (the buyer must carry them).");
    shopsRenderDistance = config.getInt("itemRenderDistance", CATEGORY_SHOPS,
        FIELD_DEFAULT_SHOPS_RENDER_DISTANCE, 0, 128,
        "Client: how far away, in blocks, a shop's items are drawn on its shelves. 0 draws none.");
    shopsLabelDistance = config.getInt("priceLabelDistance", CATEGORY_SHOPS,
        FIELD_DEFAULT_SHOPS_LABEL_DISTANCE, 0, 32,
        "Client: how far away, in blocks, a shop's price label is drawn. 0 draws none.");
    config.setCategoryComment(CATEGORY_PAWN, CATEGORY_PAWN_DESCRIPTION);
    pawnEnabled = config.getBoolean("enabled", CATEGORY_PAWN, FIELD_DEFAULT_PAWN_ENABLED,
        "Whether the pawn shop blocks buy anything. Off, they still quote prices.");
    pawnPayoutFraction = getDoubleClamped(CATEGORY_PAWN, "payoutFraction",
        FIELD_DEFAULT_PAWN_PAYOUT_FRACTION,
        "The share of an item's value a pawn shop pays for it.", 0.0, 1.0);
    pawnResaleMarkup = getDoubleClamped(CATEGORY_PAWN, "resaleMarkup",
        FIELD_DEFAULT_PAWN_RESALE_MARKUP,
        "A reselling pawn counter's price over an item's value. Kept above payoutFraction, so "
            + "buying back and pawning again never makes money.", 1.0, 100.0);
    pawnResaleMarkup = resaleMarkupFor(pawnPayoutFraction, pawnResaleMarkup);
    pawnDefaultValue = getDoubleClamped(CATEGORY_PAWN, "defaultValue",
        FIELD_DEFAULT_PAWN_DEFAULT_VALUE,
        "The value of an item with no entry in pawn_values.json and no recipe to work one out "
            + "from (creative-only items, other mods' raw materials). 0 refuses such items.",
        0.0, 1000000.0);
    pawnMoneyPerEmerald = getDoubleClamped(CATEGORY_PAWN, "moneyPerEmerald",
        FIELD_DEFAULT_PAWN_MONEY_PER_EMERALD,
        "Without the economy mod, how much value one emerald pays for. A remainder is kept for "
            + "each player and paid once it reaches a whole emerald.", 0.01, 1000000.0);
    pawnSmeltFuelCost = getDoubleClamped(CATEGORY_PAWN, "smeltFuelCost",
        FIELD_DEFAULT_PAWN_SMELT_FUEL_COST,
        "Value added to an item for each smelt in the cheapest way to make it.", 0.0, 1000.0);
    pawnEnchantValuePerLevel = getDoubleClamped(CATEGORY_PAWN, "enchantValuePerLevel",
        FIELD_DEFAULT_PAWN_ENCHANT_VALUE_PER_LEVEL,
        "Value added to an item (or an enchanted book) per enchantment level on it.", 0.0,
        1000000.0);
    pawnMaxPayoutPerDay = getDoubleClamped(CATEGORY_PAWN, "maxPayoutPerDay",
        FIELD_DEFAULT_PAWN_MAX_PAYOUT_PER_DAY,
        "The most one player may be paid by pawn shops in a real-time day (the server's date), "
            + "in money; an emerald payout counts at moneyPerEmerald. 0 for no limit.", 0.0,
        1000000000.0);
    pawnAllowCreative = config.getBoolean("allowCreative", CATEGORY_PAWN,
        FIELD_DEFAULT_PAWN_ALLOW_CREATIVE,
        "Whether players in creative mode may pawn items. Off by default: a creative player "
            + "could otherwise make any amount of money.");
    pawnBinAcceptsHoppers = config.getBoolean("binAcceptsHoppers", CATEGORY_PAWN,
        FIELD_DEFAULT_PAWN_BIN_ACCEPTS_HOPPERS,
        "Whether a pawn drop-off bin takes items from a hopper (paying whoever placed the bin).");
    config.setCategoryComment(CATEGORY_PARKS, CATEGORY_PARKS_DESCRIPTION);
    chainsawBrushPiles = config.getString(FIELD_KEY_CHAINSAW_BRUSH_PILES, CATEGORY_PARKS,
        FIELD_DEFAULT_CHAINSAW_BRUSH_PILES, FIELD_DESCRIPTION_CHAINSAW_BRUSH_PILES,
        FIELD_VALUES_CHAINSAW_BRUSH_PILES);
    config.setCategoryComment(CATEGORY_AUTO_DOORS, CATEGORY_AUTO_DOORS_DESCRIPTION);
    autoDoorSensor = config.getBoolean(FIELD_KEY_AUTO_DOOR_SENSOR, CATEGORY_AUTO_DOORS,
        FIELD_DEFAULT_AUTO_DOOR_SENSOR, FIELD_DESCRIPTION_AUTO_DOOR_SENSOR);
    autoDoorSensorRange = config.getFloat(FIELD_KEY_AUTO_DOOR_SENSOR_RANGE, CATEGORY_AUTO_DOORS,
        FIELD_DEFAULT_AUTO_DOOR_SENSOR_RANGE, 1.0F, 6.0F, FIELD_DESCRIPTION_AUTO_DOOR_SENSOR_RANGE);
    autoDoorSensorInterval = config.getInt(FIELD_KEY_AUTO_DOOR_SENSOR_INTERVAL,
        CATEGORY_AUTO_DOORS, FIELD_DEFAULT_AUTO_DOOR_SENSOR_INTERVAL, 1, 20,
        FIELD_DESCRIPTION_AUTO_DOOR_SENSOR_INTERVAL);
    config.setCategoryComment(CATEGORY_HVAC, CATEGORY_HVAC_DESCRIPTION);
    hvacLightweightMode = config.getString(FIELD_KEY_HVAC_LIGHTWEIGHT_MODE, CATEGORY_HVAC,
        FIELD_DEFAULT_HVAC_LIGHTWEIGHT_MODE, FIELD_DESCRIPTION_HVAC_LIGHTWEIGHT_MODE,
        FIELD_VALUES_HVAC_LIGHTWEIGHT_MODE);
    hvacLightweightAutoDevices = config.getInt("lightweightAutoDevices", CATEGORY_HVAC,
        FIELD_DEFAULT_HVAC_LIGHTWEIGHT_AUTO_DEVICES, 1, 1000000,
        "With lightweightMode AUTO: how many loaded HVAC devices (thermostats, heaters, coolers "
            + "and linked vents, in one dimension) switch the simulation to lightweight. A "
            + "289-room test city of 1,900 devices cost about 0.2 ms a tick in full; a server "
            + "district of 11,000 devices cost 2-15 ms a tick.");
    hvacMaxRoomCells = config.getInt("maxRoomCells", CATEGORY_HVAC,
        FIELD_DEFAULT_HVAC_MAX_ROOM_CELLS, 1000, 262144,
        "The largest enclosed air space, in cells, that HVAC treats as a room; anything bigger "
            + "(a cave, the underside of a canopy) cannot be conditioned. 40,000 is a 50 x 50 x 16 "
            + "hall. A room is flooded again when a block in it changes, at about 10 ms per 40,000 "
            + "cells, so a larger limit makes every change in a large room cost more. HVAC Zone "
            + "Boundary blocks split a big open floor into rooms under the limit without a wall.");
    config.setCategoryComment(CATEGORY_ZIPLINE, CATEGORY_ZIPLINE_DESCRIPTION);
    ziplineMaxLength = config.getInt("maxLength", CATEGORY_ZIPLINE,
        FIELD_DEFAULT_ZIPLINE_MAX_LENGTH, 4, 512,
        "The longest line, in blocks from anchor to anchor, the linker or /csmzipline link will "
            + "string. Lines already strung keep working if this is lowered.");
    ziplineMaxSpeed = getDoubleClamped(CATEGORY_ZIPLINE, "maxSpeed", FIELD_DEFAULT_ZIPLINE_MAX_SPEED,
        "The fastest a rider goes, in blocks a second. 14 is about 31 mph.", 2.0, 40.0);
    ziplineMinSpeed = getDoubleClamped(CATEGORY_ZIPLINE, "minSpeed", FIELD_DEFAULT_ZIPLINE_MIN_SPEED,
        "The trolley's own pull, in blocks a second: the slowest a rider goes outside the brake "
            + "zone, and the speed of a level or rising line.", 0.5, 10.0);
    config.setCategoryComment(CATEGORY_FIRE_ALARMS, CATEGORY_FIRE_ALARMS_DESCRIPTION);
    fireAlarmHornRange = config.getInt("hornHearingRange", CATEGORY_FIRE_ALARMS,
        FIELD_DEFAULT_FIRE_ALARM_HORN_RANGE, 8, 256,
        "How far, in blocks, a player hears a fire alarm horn, bell or sounder, and sees its "
            + "strobe flash, from the nearest one sounding.");
    fireAlarmVoiceRange = config.getInt("voiceEvacHearingRange", CATEGORY_FIRE_ALARMS,
        FIELD_DEFAULT_FIRE_ALARM_VOICE_RANGE, 8, 256,
        "How far, in blocks, a player hears the voice evacuation message and the storm "
            + "warning from the nearest speaker playing it.");
    fireAlarmKeepLoaded = config.getBoolean("keepAlarmingPanelsLoaded", CATEGORY_FIRE_ALARMS,
        FIELD_DEFAULT_FIRE_ALARM_KEEP_LOADED,
        "Whether a fire alarm control panel in alarm (or running the storm warning) keeps its "
            + "own chunk loaded until it is reset, so a large building's far end keeps sounding "
            + "when no player is near the panel. Each such panel holds one Forge chunk loading "
            + "ticket for one chunk, within the limits in config/forgeChunkLoading.cfg. Off, a "
            + "panel whose chunk unloads goes quiet until a player comes back near it.");
    fireAlarmAnnouncements = config.getString("alarmAnnouncements", CATEGORY_FIRE_ALARMS,
        FIELD_DEFAULT_FIRE_ALARM_ANNOUNCEMENTS,
        "Who is told in chat, with the panel's coordinates, that a fire alarm control panel has "
            + "gone into alarm, started a drill or been reset: OFF (nobody), NEARBY (players "
            + "within 128 blocks of the panel) or EVERYONE (every player, in every dimension). A "
            + "panel announces at most one alarm every 30 seconds.",
        FIELD_VALUES_FIRE_ALARM_ANNOUNCEMENTS);
    config.setCategoryComment(CATEGORY_PERFORMANCE, CATEGORY_PERFORMANCE_DESCRIPTION);
    performanceMode = config.getString(FIELD_KEY_PERFORMANCE_MODE, CATEGORY_PERFORMANCE,
        FIELD_DEFAULT_PERFORMANCE_MODE, FIELD_DESCRIPTION_PERFORMANCE_MODE,
        FIELD_VALUES_PERFORMANCE_MODE);
    trimChunkBuilders = config.getBoolean("trimChunkBuilders", CATEGORY_PERFORMANCE,
        FIELD_DEFAULT_TRIM_CHUNK_BUILDERS,
        "Give back the direct memory the chunk builders grew, largest first, whenever they hold "
            + "more than their budget of the direct memory limit. Below that it does nothing, so "
            + "a client with plenty of memory never trims. A switch: on HIGH, MEDIUM and LOW it "
            + "can only turn trimming off.");
    chunkBuilderBudgetPercent = config.getInt("chunkBuilderBudgetPercent", CATEGORY_PERFORMANCE,
        FIELD_DEFAULT_CHUNK_BUILDER_BUDGET_PERCENT, 10, 90,
        "CUSTOM only. How much of the direct memory limit the chunk builders may hold before "
            + "some is given back, in percent. HIGH uses 40, MEDIUM 30, LOW 25.");
    chunkBuilderLimit = config.getInt("chunkBuilderLimit", CATEGORY_PERFORMANCE,
        FIELD_DEFAULT_CHUNK_BUILDER_LIMIT, 0, 1024,
        "The most chunk builders to keep, on every level: it can only lower the level's own "
            + "number (HIGH keeps Minecraft's, ten per chunk build thread up to 30% of the heap at "
            + "about 10 MB each; MEDIUM four per thread; LOW two). 0 adds no limit. Fewer use less "
            + "memory but load chunks more slowly while you travel. Never fewer than two per "
            + "build thread. Lowering it takes effect within seconds; raising it again needs a "
            + "restart.");
    shareOtherModsQuads = config.getBoolean(FIELD_KEY_SHARE_OTHER_MODS_QUADS,
        CATEGORY_PERFORMANCE, FIELD_DEFAULT_SHARE_OTHER_MODS_QUADS,
        FIELD_DESCRIPTION_SHARE_OTHER_MODS_QUADS);
    customMaxRenderDistance = config.getInt("maxRenderDistance", CATEGORY_PERFORMANCE, 0, 0, 512,
        "CUSTOM only. The farthest, in blocks, that CSM's animated blocks (signals, crosswalks, "
            + "guide and street signs, message boards, beacons, cranes, ad boards) are drawn. 0 "
            + "keeps each block's own distance, mostly 128. HIGH uses 0, MEDIUM 96, LOW 64.");
    customSignDetailDistance = config.getInt("signDetailDistance", CATEGORY_PERFORMANCE, 64, 8,
        256, "CUSTOM only. Within this many blocks guide and street signs draw their legends; "
            + "farther away only the blank sign. HIGH uses 64, MEDIUM 48, LOW 24.");
    customArrowBoardHaloDistance = config.getInt("arrowBoardHaloDistance", CATEGORY_PERFORMANCE,
        48, 0, 128, "CUSTOM only. Within this many blocks an arrow board's lit lamps glow; 0 "
            + "turns the glow off. HIGH uses 48, MEDIUM 32, LOW 0.");
    customStrobeDetail = config.getString("strobeDetail", CATEGORY_PERFORMANCE, "FULL",
        "CUSTOM only. How much of a fire alarm strobe's flash is drawn: FULL (the lens, its "
            + "beam, and the light it throws on walls and floors), CONE (no light on surfaces) or "
            + "LENS (the lens alone). HIGH uses FULL, MEDIUM CONE, LOW LENS.",
        FIELD_VALUES_STROBE_DETAIL);
    customEmergencyLightGlow = config.getBoolean("emergencyLightGlow", CATEGORY_PERFORMANCE,
        true, "CUSTOM only. Whether lit emergency lights cast their glow. HIGH and MEDIUM draw "
            + "it, LOW does not.");
    customThermostatDisplayDistance = config.getInt("thermostatDisplayDistance",
        CATEGORY_PERFORMANCE, 0, 0, 256,
        "CUSTOM only. Within this many blocks thermostats show their live screen; 0 for any "
            + "distance. HIGH uses 0, MEDIUM 24, LOW none at all.");
    customIncandescentFade = config.getBoolean("incandescentFade", CATEGORY_PERFORMANCE, true,
        "CUSTOM only. Whether incandescent signal lamps fade on and off like a filament, rather "
            + "than switching like an LED. HIGH and MEDIUM fade, LOW switches.");
    customAdBoardTransitions = config.getBoolean("adBoardTransitions", CATEGORY_PERFORMANCE,
        true, "CUSTOM only. Whether advertising boards fade or scroll between ads, rather than "
            + "cutting. HIGH and MEDIUM do, LOW cuts.");
    loadPackConfig();
    configVersion++;

    if (config.hasChanged()) {
      config.save();
    }
  }

  /**
   * Reloads the configuration from disk and updates all cached values. Safe to call at runtime
   * (for example, from the {@code /csm reloadconfig} command). No-op if the configuration has
   * not been initialized yet.
   */
  public static synchronized void reload() {
    if (config == null) {
      return;
    }
    config.load();
    loadConfig();
    Csm.getLogger().info("CSM configuration reloaded from disk.");
  }

  /**
   * Reads a decimal setting and keeps it in its range. Forge writes the range into the file's
   * comment but, unlike the whole number settings, hands back whatever the file says.
   */
  private static double getDoubleClamped(String category, String key, double defaultValue,
      String comment, double min, double max) {
    double set = config.get(category, key, defaultValue, comment, min, max).getDouble();
    double value = clampSetting(set, defaultValue, min, max);
    if (Double.compare(value, set) != 0) {
      LogManager.getLogger().warn("csm.cfg: {}.{} is {}, outside {} to {}; using {}", category, key,
          set, min, max, value);
    }
    return value;
  }

  /** A setting held to its range; the default when it is not a number. */
  static double clampSetting(double set, double defaultValue, double min, double max) {
    return Double.isNaN(set) ? defaultValue : Math.max(min, Math.min(max, set));
  }

  /**
   * The resale markup to use: never under what a pawn shop pays, or buying an item back and pawning
   * it again would make money.
   */
  static double resaleMarkupFor(double payoutFraction, double resaleMarkup) {
    if (resaleMarkup >= payoutFraction) {
      return resaleMarkup;
    }
    LogManager.getLogger().warn("csm.cfg: pawn resaleMarkup {} is under payoutFraction {}; using"
        + " the latter", resaleMarkup, payoutFraction);
    return payoutFraction;
  }

  /**
   * Parses an array of user-supplied block id strings into a {@link ResourceLocation} set.
   * Bare names (no colon) are treated as {@code minecraft:<name>}. Invalid or empty entries are
   * logged and skipped; existence of the target block is not verified here (the caller checking
   * adjacency simply won't match a nonexistent id).
   */
  private static Set<ResourceLocation> parseBlockIds(String[] rawIds) {
    if (rawIds == null || rawIds.length == 0) {
      return Collections.emptySet();
    }
    Set<ResourceLocation> parsed = new HashSet<>();
    for (String raw : rawIds) {
      if (raw == null) {
        continue;
      }
      String trimmed = raw.trim();
      if (trimmed.isEmpty()) {
        continue;
      }
      try {
        ResourceLocation rl = trimmed.contains(":") ? new ResourceLocation(trimmed)
            : new ResourceLocation("minecraft", trimmed);
        parsed.add(rl);
      } catch (Exception e) {
        Csm.getLogger().warn(
            "Ignoring invalid traffic pole ignore block id in config: \"" + trimmed + "\"");
      }
    }
    return Collections.unmodifiableSet(parsed);
  }

  /**
   * Persists the current in-memory ignore set back to disk, sorted for stable diffs.
   */
  private static void persistTrafficPoleIgnoreBlocks(Set<ResourceLocation> ids) {
    String[] serialized = ids.stream().map(ResourceLocation::toString).sorted()
        .toArray(String[]::new);
    config.get(CATEGORY_TRAFFIC_POLES, FIELD_KEY_TRAFFIC_POLE_IGNORE_BLOCKS,
            FIELD_DEFAULT_TRAFFIC_POLE_IGNORE_BLOCKS,
            FIELD_DESCRIPTION_TRAFFIC_POLE_IGNORE_BLOCKS)
        .setValues(serialized);
    config.save();
  }

  /**
   * How many brush piles a chainsaw-felled tree leaves: {@code NONE}, {@code FEW} or
   * {@code MANY}, upper case. Read by the Parks &amp; Greenery module.
   *
   * @return the setting, {@code FEW} if it is not one of the three
   *
   * @since 2026.10
   */
  public static String getChainsawBrushPiles() {
    String v = chainsawBrushPiles == null ? "" : chainsawBrushPiles.trim().toUpperCase(Locale.ROOT);
    for (String allowed : FIELD_VALUES_CHAINSAW_BRUSH_PILES) {
      if (allowed.equals(v)) {
        return v;
      }
    }
    return FIELD_DEFAULT_CHAINSAW_BRUSH_PILES;
  }

  /**
   * The longest zipline the Parks module will string, in blocks from anchor to anchor.
   *
   * @since 2026.11
   */
  public static int getZiplineMaxLength() {
    return ziplineMaxLength;
  }

  /**
   * A zipline rider's top speed, in blocks a second.
   *
   * @since 2026.11
   */
  public static double getZiplineMaxSpeed() {
    return ziplineMaxSpeed;
  }

  /**
   * A zipline trolley's own pull, in blocks a second, never above {@link #getZiplineMaxSpeed}.
   *
   * @since 2026.11
   */
  public static double getZiplineMinSpeed() {
    return Math.min(ziplineMinSpeed, ziplineMaxSpeed);
  }

  /**
   * How far a player hears a fire alarm horn, bell or sounder, in blocks. Read by the Life Safety
   * module's panels and NAC boosters.
   *
   * @return the range, 8 to 256; 32 by default
   *
   * @since 2026.12
   */
  public static int getFireAlarmHornHearingRange() {
    return fireAlarmHornRange;
  }

  /**
   * How far a player hears a fire alarm's voice evacuation message or storm warning, in blocks.
   *
   * @return the range, 8 to 256; 48 by default
   *
   * @since 2026.12
   */
  public static int getFireAlarmVoiceEvacHearingRange() {
    return fireAlarmVoiceRange;
  }

  /**
   * Whether a fire alarm control panel in alarm keeps its own chunk loaded with a Forge ticket.
   *
   * @return whether alarming panels keep their chunk loaded; true by default
   *
   * @since 2026.12
   */
  public static boolean isFireAlarmKeepPanelsLoaded() {
    return fireAlarmKeepLoaded;
  }

  /**
   * Who is told in chat that a fire alarm control panel went into alarm or was reset.
   *
   * @return {@code OFF}, {@code NEARBY} or {@code EVERYONE}, as written in the file
   *
   * @since 2026.12
   */
  public static String getFireAlarmAnnouncements() {
    return fireAlarmAnnouncements;
  }

  /**
   * The HVAC lightweight mode: {@code OFF}, {@code ON} or {@code AUTO}, upper case. Read by the
   * HVAC module's simulation once a second.
   *
   * @return the setting, {@code AUTO} if it is not one of the three
   *
   * @since 2026.10
   */
  public static String getHvacLightweightMode() {
    String v = hvacLightweightMode == null ? "" : hvacLightweightMode.trim().toUpperCase(Locale.ROOT);
    for (String allowed : FIELD_VALUES_HVAC_LIGHTWEIGHT_MODE) {
      if (allowed.equals(v)) {
        return v;
      }
    }
    return FIELD_DEFAULT_HVAC_LIGHTWEIGHT_MODE;
  }

  /**
   * With the HVAC lightweight mode on {@code AUTO}, the number of loaded HVAC devices in a
   * dimension at which its simulation becomes lightweight.
   *
   * @since 2026.10
   */
  public static int getHvacLightweightAutoDevices() {
    return hvacLightweightAutoDevices;
  }

  /**
   * The largest enclosed air space, in cells, that HVAC treats as a room.
   *
   * @since 2026.10
   */
  public static int getHvacMaxRoomCells() {
    return hvacMaxRoomCells;
  }

  /**
   * The trimChunkBuilders switch as written. What applies is
   * {@link com.micatechnologies.minecraft.csm.codeutils.CsmPerformance#trimChunkBuilders()}.
   *
   * @return whether to trim
   *
   * @since 2026.10
   */
  public static boolean isChunkBuilderTrimEnabled() {
    return trimChunkBuilders;
  }

  /**
   * CUSTOM only: the share of the direct memory limit the chunk builders may hold before they are
   * trimmed. What applies is {@code CsmPerformance.chunkBuilderBudgetPercent()}.
   *
   * @return a percentage, 10 to 90
   *
   * @since 2026.10
   */
  public static int getChunkBuilderBudgetPercent() {
    return chunkBuilderBudgetPercent;
  }

  /**
   * The chunkBuilderLimit entry: a cap on every level, 0 for none. What applies
   * is {@code CsmPerformance.chunkBuilderLimit(int)}.
   *
   * @return the limit
   *
   * @since 2026.10
   */
  public static int getChunkBuilderLimit() {
    return chunkBuilderLimit;
  }

  /**
   * The shareOtherModsQuads switch: whether {@code CsmQuadSharing} also shares the identical
   * baked quads of other mods' models, each mod's among its own.
   *
   * @return whether to share other mods' quads
   *
   * @since 2026.10
   */
  public static boolean isShareOtherModsQuads() {
    return shareOtherModsQuads;
  }

  /**
   * Sets the shareOtherModsQuads switch and saves it to the file, as {@code /csmclient
   * quadsharing} does. Only the value: running the pass over the live models is the caller's.
   *
   * @param on whether to share other mods' quads
   *
   * @return false if the configuration has not been loaded yet
   *
   * @since 2026.10
   */
  public static synchronized boolean setShareOtherModsQuads(boolean on) {
    if (config == null) {
      return false;
    }
    config.get(CATEGORY_PERFORMANCE, FIELD_KEY_SHARE_OTHER_MODS_QUADS,
        FIELD_DEFAULT_SHARE_OTHER_MODS_QUADS, FIELD_DESCRIPTION_SHARE_OTHER_MODS_QUADS).set(on);
    shareOtherModsQuads = on;
    configVersion++;
    config.save();
    return true;
  }

  /**
   * The performance mode as written, upper case: {@code HIGH}, {@code MEDIUM}, {@code LOW} or
   * {@code CUSTOM}; {@code HIGH} if the file holds anything else. Read through
   * {@link com.micatechnologies.minecraft.csm.codeutils.CsmPerformance}, which turns it into the
   * values every renderer uses.
   *
   * @return the mode's name
   *
   * @since 2026.10
   */
  public static String getPerformanceModeName() {
    String v = performanceMode == null ? "" : performanceMode.trim().toUpperCase(Locale.ROOT);
    for (String allowed : FIELD_VALUES_PERFORMANCE_MODE) {
      if (allowed.equals(v)) {
        return v;
      }
    }
    return FIELD_DEFAULT_PERFORMANCE_MODE;
  }

  /**
   * Sets the performance mode and saves it to the file, as {@code /csmclient performance} does.
   *
   * @param mode {@code HIGH}, {@code MEDIUM}, {@code LOW} or {@code CUSTOM}, any case
   *
   * @return false if the mode is not one of those or the configuration is not loaded
   *
   * @since 2026.10
   */
  public static synchronized boolean setPerformanceMode(String mode) {
    if (config == null || mode == null) {
      return false;
    }
    String upper = mode.trim().toUpperCase(Locale.ROOT);
    for (String allowed : FIELD_VALUES_PERFORMANCE_MODE) {
      if (allowed.equals(upper)) {
        config.get(CATEGORY_PERFORMANCE, FIELD_KEY_PERFORMANCE_MODE,
            FIELD_DEFAULT_PERFORMANCE_MODE, FIELD_DESCRIPTION_PERFORMANCE_MODE,
            FIELD_VALUES_PERFORMANCE_MODE).set(upper);
        performanceMode = upper;
        configVersion++;
        config.save();
        return true;
      }
    }
    return false;
  }

  /** CUSTOM only: the farthest CSM's animated blocks are drawn, in blocks; 0 for no limit. */
  public static int getCustomMaxRenderDistance() {
    return customMaxRenderDistance;
  }

  /** CUSTOM only: within how many blocks guide and street signs draw their legends. */
  public static int getCustomSignDetailDistance() {
    return customSignDetailDistance;
  }

  /** CUSTOM only: within how many blocks an arrow board's lamps glow; 0 for never. */
  public static int getCustomArrowBoardHaloDistance() {
    return customArrowBoardHaloDistance;
  }

  /** CUSTOM only: {@code FULL}, {@code CONE} or {@code LENS}, upper case; {@code FULL} if not. */
  public static String getCustomStrobeDetail() {
    String v = customStrobeDetail == null ? "" : customStrobeDetail.trim().toUpperCase(Locale.ROOT);
    for (String allowed : FIELD_VALUES_STROBE_DETAIL) {
      if (allowed.equals(v)) {
        return v;
      }
    }
    return "FULL";
  }

  /** CUSTOM only: whether lit emergency lights cast their glow. */
  public static boolean isCustomEmergencyLightGlow() {
    return customEmergencyLightGlow;
  }

  /** CUSTOM only: within how many blocks thermostats show their screen; 0 for any distance. */
  public static int getCustomThermostatDisplayDistance() {
    return customThermostatDisplayDistance;
  }

  /** CUSTOM only: whether incandescent signal lamps fade. */
  public static boolean isCustomIncandescentFade() {
    return customIncandescentFade;
  }

  /** CUSTOM only: whether advertising boards fade or scroll between ads. */
  public static boolean isCustomAdBoardTransitions() {
    return customAdBoardTransitions;
  }

  /** Emeralds a newly placed parking meter charges per block of time. */
  public static int getParkingEmeraldsPerBlock() {
    return Math.min(parkingEmeraldsPerBlock, parkingCapEmeralds);
  }

  /** Minutes a newly placed parking meter sells per block. */
  public static int getParkingMinutesPerBlock() {
    return Math.min(parkingMinutesPerBlock, parkingCapMinutes);
  }

  /** The most time a newly placed parking meter sells ahead, in minutes. */
  public static int getParkingMaxMinutes() {
    return Math.min(parkingMaxMinutes, parkingCapMinutes);
  }

  /** Money a newly placed parking meter charges per block of time. */
  public static double getParkingMoneyPerBlock() {
    return Math.min(parkingMoneyPerBlock, parkingCapMoney);
  }

  /** The most time any parking meter may sell ahead, in minutes. */
  public static int getParkingCapMinutes() {
    return parkingCapMinutes;
  }

  /** The most emeralds any parking meter may charge per block. */
  public static int getParkingCapEmeralds() {
    return parkingCapEmeralds;
  }

  /** The most money any parking meter may charge per block. */
  public static double getParkingCapMoney() {
    return parkingCapMoney;
  }

  /** Whether every shop is decorative (shows its item, trades nothing). */
  public static boolean isShopsDecorativeOnly() {
    return shopsDecorativeOnly;
  }

  /** The most money a shop may ask or pay per trade. */
  public static double getShopsMaxMoneyPrice() {
    return shopsMaxMoneyPrice;
  }

  /** The most emeralds a shop may ask or pay per trade. */
  public static int getShopsMaxEmeraldPrice() {
    return shopsMaxEmeraldPrice;
  }

  /** How far away, in blocks, a shop's items are drawn. */
  public static int getShopsRenderDistance() {
    return shopsRenderDistance;
  }

  /** How far away, in blocks, a shop's price label is drawn. */
  public static int getShopsLabelDistance() {
    return shopsLabelDistance;
  }

  /** Whether the pawn shop blocks buy anything. */
  public static boolean isPawnEnabled() {
    return pawnEnabled;
  }

  /** The share of an item's value a pawn shop pays. */
  public static double getPawnPayoutFraction() {
    return pawnPayoutFraction;
  }

  /** A reselling pawn counter's price over an item's value. */
  public static double getPawnResaleMarkup() {
    return pawnResaleMarkup;
  }

  /** The value of an item with no configured value and no recipe. */
  public static double getPawnDefaultValue() {
    return pawnDefaultValue;
  }

  /** How much value one emerald pays for, without the economy mod. */
  public static double getPawnMoneyPerEmerald() {
    return pawnMoneyPerEmerald;
  }

  /** Value added per smelt when an item's value is worked out from its recipes. */
  public static double getPawnSmeltFuelCost() {
    return pawnSmeltFuelCost;
  }

  /** Value added per enchantment level. */
  public static double getPawnEnchantValuePerLevel() {
    return pawnEnchantValuePerLevel;
  }

  /** The most one player may be paid by pawn shops a day, in money; 0 for no limit. */
  public static double getPawnMaxPayoutPerDay() {
    return pawnMaxPayoutPerDay;
  }

  /** Whether creative-mode players may pawn. */
  public static boolean isPawnAllowCreative() {
    return pawnAllowCreative;
  }

  /** Whether a pawn drop-off bin takes hopper input. */
  public static boolean isPawnBinAcceptsHoppers() {
    return pawnBinAcceptsHoppers;
  }

  /**
   * Scales a sequence stage length by the configured arrow board speed.
   *
   * <p>Expressed as a speed rather than a duration so the number reads the way a player expects:
   * a bigger value is a faster board. It scales every stage of every pattern together, so the
   * shape of a sequence is unchanged by retiming it.</p>
   *
   * @param stageMillis the stage length at the standard rate
   *
   * @return the stage length to use, never less than one millisecond
   *
   * @since 2026.9
   */
  public static long scaleArrowBoardStage(long stageMillis) {
    int percent = arrowBoardSpeedPercent <= 0 ? FIELD_DEFAULT_ARROW_BOARD_SPEED_PERCENT
        : arrowBoardSpeedPercent;
    return Math.max(1L, stageMillis * 100L / percent);
  }

  /**
   * Retrieves whether wiki generation is enabled.
   *
   * @return {@code true} if wiki generation is enabled, {@code false} otherwise.
   *
   * @since 1.0
   */
  public static boolean isWikiGenerationEnabled() {
    return generateWikiFiles;
  }

  /**
   * Retrieves the wiki files folder.
   *
   * @return the wiki files folder
   *
   * @since 1.0
   */
  public static String getWikiFilesFolder() {
    return wikiFilesFolder;
  }

  /**
   * Retrieves whether the automatic update check is enabled.
   *
   * @return {@code true} if the update check is enabled, {@code false} otherwise.
   */
  public static boolean isUpdateCheckEnabled() {
    return enableUpdateCheck;
  }

  /**
   * Retrieves whether the visual strobe flash effect on fire alarm devices is enabled.
   *
   * @return {@code true} if the strobe effect is enabled, {@code false} otherwise.
   */
  public static boolean isStrobeEffectEnabled() {
    return enableStrobeEffect;
  }

  /** Whether a flashing fire alarm strobe may light up the room around the player. */
  public static boolean isStrobeRoomFlashEnabled() {
    return enableStrobeRoomFlash;
  }

  /** How far a strobe beside the player lifts a dark room when it flashes, 0 to 100 percent. */
  public static int getStrobeRoomFlashStrength() {
    return Math.max(0, Math.min(100, strobeRoomFlashStrength));
  }

  /**
   * Whether doors swing when they open and shut, rather than snapping. Drawing only: each client
   * reads its own configuration.
   *
   * @return whether doors are animated
   *
   * @since 2026.9
   */
  public static boolean isDoorAnimationEnabled() {
    return animateDoors;
  }

  /**
   * Whether automatic sliding doors open as a player approaches (their approach sensor).
   *
   * @return whether the sensor is on
   *
   * @since 2026.11
   */
  public static boolean isAutoDoorSensorEnabled() {
    return autoDoorSensor;
  }

  /**
   * How far in front of or behind an automatic sliding door, in blocks, a player opens it.
   *
   * @return the sensor's range
   *
   * @since 2026.11
   */
  public static float getAutoDoorSensorRange() {
    return autoDoorSensorRange;
  }

  /**
   * How often the automatic sliding doors' approach sensor looks, in ticks.
   *
   * @return the interval, 1 to 20
   *
   * @since 2026.11
   */
  public static int getAutoDoorSensorInterval() {
    return autoDoorSensorInterval;
  }

  /**
   * Retrieves whether the in-world thermostat display (TESR) is enabled.
   *
   * @return {@code true} if the thermostat display is enabled, {@code false} otherwise.
   */
  public static boolean isThermostatDisplayEnabled() {
    return enableThermostatDisplay;
  }

  /**
   * Retrieves the current set of user-configured block registry names that traffic poles should
   * skip when evaluating adjacency. The returned set is immutable; callers must use
   * {@link #addTrafficPoleIgnoreBlock(ResourceLocation)} and
   * {@link #removeTrafficPoleIgnoreBlock(ResourceLocation)} to mutate.
   *
   * @return the immutable current ignore set (never {@code null})
   */
  public static Set<ResourceLocation> getTrafficPoleIgnoreBlockIds() {
    return trafficPoleIgnoreBlockIds;
  }

  /**
   * Retrieves the current config version. Increments on every load, reload, and runtime mutation.
   * Consumers can compare against a stored value to invalidate derived caches cheaply.
   */
  public static int getConfigVersion() {
    return configVersion;
  }

  /**
   * Adds a block registry id to the traffic-pole ignore set and persists to disk. Idempotent:
   * returns {@code false} if the id was already present or the config is not yet initialized.
   */
  public static synchronized boolean addTrafficPoleIgnoreBlock(ResourceLocation blockId) {
    if (config == null || blockId == null) {
      return false;
    }
    if (trafficPoleIgnoreBlockIds.contains(blockId)) {
      return false;
    }
    Set<ResourceLocation> updated = new HashSet<>(trafficPoleIgnoreBlockIds);
    updated.add(blockId);
    trafficPoleIgnoreBlockIds = Collections.unmodifiableSet(updated);
    configVersion++;
    persistTrafficPoleIgnoreBlocks(updated);
    return true;
  }

  /**
   * Removes a block registry id from the traffic-pole ignore set and persists to disk. Returns
   * {@code false} if the id was not present or the config is not yet initialized.
   */
  public static synchronized boolean removeTrafficPoleIgnoreBlock(ResourceLocation blockId) {
    if (config == null || blockId == null) {
      return false;
    }
    if (!trafficPoleIgnoreBlockIds.contains(blockId)) {
      return false;
    }
    Set<ResourceLocation> updated = new HashSet<>(trafficPoleIgnoreBlockIds);
    updated.remove(blockId);
    trafficPoleIgnoreBlockIds = Collections.unmodifiableSet(updated);
    configVersion++;
    persistTrafficPoleIgnoreBlocks(updated);
    return true;
  }

  /**
   * Convenience: parse a user-supplied block id string (with or without a namespace) into a
   * {@link ResourceLocation}, or {@code null} if unparseable. Bare names resolve to the
   * {@code minecraft} namespace.
   */
  public static ResourceLocation parseBlockId(String raw) {
    if (raw == null) {
      return null;
    }
    String trimmed = raw.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    try {
      return trimmed.contains(":") ? new ResourceLocation(trimmed)
          : new ResourceLocation("minecraft", trimmed);
    } catch (Exception e) {
      return null;
    }
  }
}
