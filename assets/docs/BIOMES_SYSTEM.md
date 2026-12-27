# CSM: Biomes

The `csm_biomes` module (`modules/biomes`) adds **city biomes**. Each one pairs a **climate** (six)
with a **location** in the city (thirty-five, from Downtown out to Farmland), for 205 biomes such as
`csm:tropical_city_downtown`, "Tropical City - Downtown". You paint them onto districts of an
existing world with `/csm biome`. **They never generate**: the module adds nothing to world
generation, the same as the rest of CSM.

A painted district changes in these ways:

- grass, foliage, water and sky colours
- whether it rains, snows or stays dry
- the outdoor temperature HVAC starts from
- what spawns: never hostile mobs, and farm animals only on open land
- with Dynamic Surroundings installed, its soundscape and haze

Player guide: `docs/guides/biomes.md`. Scripts: `assets/docs/agent-docs/biomes.md`.
Tracking issue: #383.

## Why it exists

Alto's districts used to be painted with FAWE `//setbiome` onto vanilla or BoP biomes, which fit a
city poorly. The Altodena pass set about 650,000 columns to `minecraft:plains`, then needed about
23,000 snow layers and blocks removed by hand. With city biomes, rain or snow, colour and sound
are a choice made for each district.

## The model: climate x location

`dev-env-utils/scripts/gen_city_biomes.py` is the only source of truth. It crosses two tables and
writes two things: `CityBiomeTable.java` (one `CityBiomeSpec` per biome) and the Dynamic
Surroundings data. **Never hand-edit either output**; change the tables and re-run (`--check`
fails on drift).

| Climate | Temperature | Weather | HVAC baseline (`temp * 90 - 4` °F) |
|---|---|---|---|
| Tropical | 0.95 | rain | 81.5 |
| Seasonal | 0.70 | rain | 59 |
| Winter | 0.05 | snow | 0.5 |
| Desert | 1.20 | none | 104 |
| Coastal | 0.80 | rain | 68 |
| Northern | 0.50 | rain | 41 |

The generator asserts that no temperature falls in Forge's forbidden 0.1-0.2 band and none is
above 1.3.

Each location carries the following:

- **`urban`**, from 0 to 1. It drives how far plant colours fade toward the city grey and how
  thick the haze is. Downtown is 1.0; Farmland and City Park are 0.
- **A soundscape preset**, such as `core`, `plaza`, `suburban` or `farm`.
- **Optional flags:**
  - farm animals: Exurban, City Park, Farmland, Orchard & Ranch
  - a water location: Waterfront, Beach, Marina
  - a list of allowed climates (the gates)
  - a rename for each climate

The gates cut five pairs: Ski Village is Winter and Northern only, and there is no Winter
Vineyard. Beach is renamed Lakeshore in Winter and Northern, so its path becomes
`winter_city_lakeshore`.

Every biome gets these dictionary types:

- `CSMCITY`
- one per location, such as `CSMCITY_DOWNTOWN`
- one per climate, such as `CSMCLIMATE_WINTER`
- the climate's Forge types
- `PLAINS` when `urban` is 0
- `BEACH` at a water location

`/csm biome set ... replace #<type>` matches against these types.

## Classes

| Class | What it does |
|---|---|
| `CsmBiomes` | `@Mod` class (`csm_biomes`). Reads the `enabledClimates` config. Registers each enabled spec's biome through Core's `CsmBiomeRegistry`, the sync packet, the sounds, the `/csm biome` subcommand and the painter's tick handler. Re-applies spawn rules at `FMLLoadCompleteEvent` |
| `CityBiome` | Applies the spec's temperature, rainfall, precipitation and water colour. Overrides grass, foliage and sky colours (client only). `decorate` does nothing. `enforceSpawns()` sets the spawn lists |
| `CityBiomeSpec` / `CityBiomeTable` | The generated table |
| `BiomeAccess` | Reads and writes a chunk's 256 biome ids: through RoughlyEnoughIDs' `BiomeApi` by reflection when present (ids above 255), otherwise vanilla's byte array |
| `BiomePainter` | The paint queue: up to 16 chunks or 8 ms per server tick across every job. Skips chunks that were never generated. Queues the chunks it had to load for unloading as it goes. Keeps one undo record per sender, capped at 16,384 chunks. `clearsnow`. `nameOf()` gives a biome's name on either side |
| `BiomeSyncPacket` | Sends a repainted chunk's 256 ids to every player who has that chunk. The client writes them in and re-renders, so colours change at once |
| `BiomeCommand` | `/csm biome set / undo / info / list` |
| `BiomesSounds` | The 48 `csm:city_*` events (`CsmSoundsTest` checks them against `sounds.json`) |

Core's side is `codeutils/CsmBiomeRegistry`. `register(path, biome, types...)` sets the registry
name (so every biome is `csm:`), registers the biome during Core's `RegistryEvent.Register<Biome>`
and adds the dictionary types. Past 256 biomes without RoughlyEnoughIDs, it logs a fatal message.
`CsmBiomesNoWorldgenTest` fails the build on any `BiomeManager.add*` call.

## Painting

```
/csm biome set <biome> here | radius <blocks> | <x1> <z1> <x2> <z2>
               [replace <biome|#type>] [clearsnow]
/csm biome undo | info | list [climate]
```

- **Biome names.** `<biome>` is the path (`seasonal_city_downtown`) or any registry name
  (`minecraft:plains`), so the command also paints vanilla and other mods' biomes.
- **`here` is one whole chunk.** Biome ids are stored per column, but `here` takes the chunk you
  stand in.
- **Size limit.** One command paints at most 4096 x 4096 columns, so `radius` goes to 2047.
- **Jobs run asynchronously, in order.** Progress messages go to the sender.
- **`undo`** restores the sender's last paint. The console has its own undo slot. If the sender's
  newest paint has not finished, `undo` stops it and restores what it had changed. Only columns
  that still hold the painted biome are restored, so later paints over them stay.
- **`clearsnow`** clears natural snow from each painted column (`SnowClearer`):
  - snow layers on the surface
  - solid snow blocks within 16 blocks below it that the weather piled up

  A snow block counts as natural only when all 26 blocks around it are terrain (air, snow, ice,
  earth, sand, clay, natural stone and ores, logs, leaves, plants, water, judged by material,
  class or block) and it is not in a straight run of 12 or more at most 3 wide (a painted line).
  Anything built touching it (a road, wall, roof, any CSM block) or a neighbour chunk that was
  never generated keeps it. The painter loads the eight chunks around each one first, and the line
  test counts snow this paint already cleared, so the visiting order does not change the answer.
  This is the Altodena hand clean-up's rule.

  A natural stack becomes dirt with grass on top, or air where it sat on grass, plants or water,
  so the ground keeps its height; a buried stack becomes dirt. The paint's message counts the
  layers, the cleared blocks and the snow blocks kept as built. Cleared snow is not part of undo.
- **FAWE `//setbiome <path>`** works too, but only with an LDFAWE from 2026-10-09 or later. An
  older one silently stores ids above 255 modulo 256.

## Dynamic Surroundings

DS 3.6.3 is client-only and optional. Nothing on the server references it.

**How it finds our rules.** DS walks every active mod's jar for
`assets/<modid>/dsurround/manifest.json`, then reads `data/<modid>.json` beside it. So the module
ships `assets/csm_biomes/dsurround/` and needs no pack config change.

**The data file is shared entries, not one entry per biome:**

1. **One entry per location.** It matches the location's biomes by display name (an OR of
   `biome.name == '...'`), sets `soundReset` so DS's own plains, insect and dog rules never play
   in a city biome, and lists the location's soundscape layers.
2. **One entry per climate.** It adds that climate's layer (tropical night insects, desert or
   winter wind, northern rain, coastal gulls) to every location except the densest core.
3. **One entry per distinct haze.** It sets the fog colour and visibility.

**Soundscape layers.** Beds loop and are conditioned on `diurnal.isDay` / `isNight`,
`weather.isNotRaining` and `weather.canWaterFreeze`. Spot sounds play only outdoors
(`!player.isInside`). The mall bed plays only indoors.

**The recordings.** All 48 are CC0 from Freesound, fetched, licence-checked and processed by
`fetch_city_sounds.py`. `sounds/biomes/CREDITS.md` lists every source.

## Traps

- **A biome's registry path is what a saved world stores.** Never rename a path that has shipped.
- **Its display name is what DS matches.** Rename a biome only through the generator.
- **`Biome.getBiomeName()` is client-only.** Calling it on a dedicated server crashes. Use
  `BiomePainter.nameOf`.
- **DS refuses a data file of 128 KiB or more.** It fails the whole file with
  `IOException: Mark invalid`. One entry per biome came to 275 KB, which is why entries are
  shared. The generator asserts the limit (now about 79 KB).
- **DS's `fogDensity` is a visibility factor, not a density.** DS averages it over the 41 x 41
  columns around the player, using 1 for any biome without fog, and puts the far end of the fog at
  that average x 240 blocks. So 1 is clear and 0 is a white wall; DS's own swamps use 0.4. The
  first "light" haze values (0.006-0.1) whited out every district. Haze now runs from 0.95 in
  the suburbs down to 0.45 in Northern Downtown, and the generator asserts it never drops below
  0.3.
- **DS caches client chunks.** A district repainted while you stand in it keeps its old sounds
  until its chunks reload (rejoin). Colours change at once. DS also caches the fog range by
  position, so a teleport can briefly show the old range.
- **DS surveys about 20 blocks around the player.** A district narrower than about 40 blocks
  always mixes in its neighbours' sounds.
- **Weather 2 Remastered overrides vanilla weather.** `/weather rain` does nothing under it; its
  storms make the snow instead (`StormObject.tickSnowFall`), with `Snow PerformSnowfall=true` (Alto's
  setting). A storm lays snow on loaded columns inside its rain footprint once it is actually
  raining, where W2R's temperature (the biome's, minus about 0.16 of daily cooling) is at most
  0.15 and block light is below 10. Winter City qualifies and the other climates do not. Checked
  2026-12-01 under Forge 2860 with BoP, DS, REID and OptiFine: a stationary storm over a Winter /
  Seasonal boundary left 3,996 snow layers on the Winter half and none on the Seasonal half in
  about four minutes. A storm that has only just been made may not be raining yet.
- **Turning a climate off in `enabledClimates` is destructive.** On an existing world, every
  district painted with that climate reverts to the world's default biome.
- **Ids above 255 need RoughlyEnoughIDs.** All 205 biomes plus vanilla's pass 256. Without REID,
  Core's `CsmBiomeRegistry` logs a fatal message and the game stops at startup with an invalid biome
  id, unless climates are turned off in `enabledClimates`. With fewer climates registered, painting
  a biome whose id is above 254 is still refused.

## Adding a location or climate

1. Add the row to `LOCATIONS` or `CLIMATES` in `gen_city_biomes.py`, with its gates, renames and
   soundscape preset. A new preset needs layers in `SOUNDSCAPES`.
2. A new sound: add the event to `fetch_city_sounds.py`'s `CATALOG` and `PICKS` (CC0 only), run
   the fetch, listen to the result, then add the `BiomesSounds` constant.
3. Run `py -3 dev-env-utils/scripts/gen_city_biomes.py`, then `--check`. Commit the Java table
   and the DS JSON.
4. Rebuild and paint it in the demo world (`build_biomes_demo.py`). Check the colours, and the
   sounds after a rejoin.
