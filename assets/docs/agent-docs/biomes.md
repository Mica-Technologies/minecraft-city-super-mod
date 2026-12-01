# Biomes scripts (`dev-env-utils/scripts/`)

## `gen_city_biomes.py`

The one source of truth for CSM: Biomes. Two tables, `CLIMATES` (temperature, rainfall,
precipitation, plant, water, sky and fog colours, dictionary types) and `LOCATIONS` (how built-up
it is, a straw or lush tint, farm animals, water, which climates may have it, a per-climate rename,
and its soundscape preset), crossed into every city biome. Writes:

- `modules/biomes/.../biomes/CityBiomeTable.java`: one `CityBiomeSpec` per biome
- `modules/biomes/src/main/resources/assets/csm_biomes/dsurround/manifest.json` and
  `.../dsurround/data/csm_biomes.json`: the Dynamic Surroundings rules, one entry per biome matched
  by display name, with `soundReset` (so DS's own rules, such as its global dog barks and the plains
  and insect beds, never play in a city biome), the preset's layers, the climate's layer below the
  densest core, and urban haze as DS fog

```
py -3 dev-env-utils/scripts/gen_city_biomes.py           # write
py -3 dev-env-utils/scripts/gen_city_biomes.py --check   # exit 1 on drift
py -3 dev-env-utils/scripts/gen_city_biomes.py --list    # every path and display name
```

Rules it asserts: unique paths and names; no climate temperature in Forge's forbidden 0.1-0.2;
none above 1.3 (HVAC's outdoor baseline is `temp * 90 - 4` °F).

Traps:

- **The registry path is what a saved world stores.** Never rename one that has shipped; add a
  `rename` only for a new climate/location pair.
- **The display name is what Dynamic Surroundings matches**, so renaming a biome means re-running
  the script, never hand-editing the JSON.
- **Dynamic Surroundings loads the file by mod id**: `assets/csm_biomes/dsurround/data/csm_biomes.json`
  beside a `manifest.json`, read from the module jar for every active mod (verified in game
  2026-11-30: a winter city biome got the module's wind layer, a downtown biome went silent).
- **FAWE `//setbiome` needs a current LDFAWE.** It takes the path without `csm:`
  (`//setbiome northern_city_ski_village`). LDFAWE 2026.11.23 (Alto's) writes ids above 255
  through RoughlyEnoughIDs correctly (checked 2026-11-30, id 339). LDFAWE jars from before its
  2026-10-09 fix store the id modulo 256, silently: the dev `run/mods` jar (2026-03-31) turned
  `northern_city_ski_village` (266) into Frozen Ocean (10). `/csm biome` works either way.
- **Dynamic Surroundings cannot read a data file over 128 KiB.** `ConfigData` marks the reader at
  131,072 bytes to validate, then fails the whole file with `IOException: Mark invalid` (logged
  as `[dsurround:data/csm_biomes.json] from [csm_biomes]`). One entry per biome came to 275 KB,
  so the file holds one entry per location and one per climate, each matching its biomes by an OR
  of `biome.name ==` (DS 3.6.3 has only the conditions matcher, no name pattern), plus one per
  distinct haze: ~79 KB. The generator asserts the limit.
- **DS's `fogDensity` is a visibility factor, not a density.** DS averages it over the 41 x 41
  columns round the player, with 1 for a biome that has no fog. The fog's far end is that average
  x 240 blocks: 1 is clear, 0 is a white wall, and DS's own swamps use 0.4. The first haze values
  (0.006-0.1, meant as "light") whited out every city district. The generator now takes
  visibility off per unit urban (`URBAN_FOG_LOSS`) and asserts it stays at or above 0.3.
  DS caches the fog range by position, so a teleport can briefly show the old range.
- **A district painted while you stand in it keeps its old sounds until its chunks reload**
  (Dynamic Surroundings caches client chunks). Colours update at once; sounds after a rejoin.
  When checking sounds with a muted client, DS re-requests each muted sound instance every tick
  from where it was created, so an old instance can look like a live leak: read the `pos`.
- Every soundscape layer names a `csm:city_*` event from `fetch_city_sounds.py`; the generator
  run is checked against nothing else, so add the event there (and to `BiomesSounds`) first.

## `build_biomes_demo.py`

Builds the "Biomes Demo" flat world over the MCMCP orchestrator (by instance id; it refuses any
other world). It has two parts:

- **The sound board:** at spawn (24, 4, -17), one button per city sound event, each playing that
  recording on its own at the player. Beds are on the north wall and spot sounds on the south
  wall, with stop, day, night, rain and clear buttons.
- **The grid:** one 48 x 48 plot per climate x location (climates as rows, locations as columns,
  in the generator's order). Each plot holds a pond, an oak, tall grass and a name sign, so the
  colours read.

To hear the soundscapes, put Dynamic Surroundings and OreLib in `run/mods`.

```
py -3 dev-env-utils/scripts/build_biomes_demo.py --instance run-f2eb58 --create
py -3 dev-env-utils/scripts/build_biomes_demo.py --instance run-f2eb58 --only verify
```

Traps:

- **Plots are 48 wide on purpose.** Dynamic Surroundings mixes every biome within about 20 blocks,
  so the centre of a smaller plot plays its neighbours too.
- **The board is painted Mushroom Island.** Dynamic Surroundings gives Mushroom Island no
  background sound. Plains plays its wind and crickets, and The Void plays the End ambience, so
  neither would let a sound be heard on its own.
- **Leave and reload the world after painting, before listening.** Dynamic Surroundings caches
  client chunks.
- **On a muted client, MCMCP's `client_sounds` lists Dynamic Surroundings' sounds as
  "requested", not "playing".** Read both fields, or the districts look silent.

## `fetch_city_sounds.py`

Fetches the city soundscape recordings: **CC0 only**, from Freesound. `CATALOG` lists the 48
events (25 `bed` loops, 23 `spot` one-shots) with the search behind each; `PICKS` pins the chosen
Freesound id, where in the recording to start and how long to keep. At fetch time it asks
Freesound for each pick's licence and refuses anything but CC0, downloads the high-quality OGG
preview (token auth; originals need OAuth) into `build/city_sounds_cache/`, and writes:

- `modules/biomes/.../assets/csm/sounds/biomes/<event>.ogg`: beds as stereo seamless loops (the
  3 s past the loop point crossfaded into its start), levelled to -26 dB RMS, Vorbis q2; spots
  mono, silence trimmed, levelled to -20 dB RMS with a -1 dB peak cap, faded out, Vorbis q3
- the module's `sounds.json` (beds stream) and `sounds/biomes/CREDITS.md`

```
py -3 dev-env-utils/scripts/fetch_city_sounds.py --search [event...]   # CC0 candidates
py -3 dev-env-utils/scripts/fetch_city_sounds.py [event...]            # fetch + process picks
```

The Freesound API key comes from `FREESOUND_API_KEY` or `~/.config/csm/freesound_api_key`, never
the repository; requests carry a generic User-Agent. No `--check` (Vorbis is not byte-stable):
re-run a sound after changing its pick, listen to it, commit the OGG. A new event also needs its
`BiomesSounds` constant (`CsmSoundsTest` fails without it) and a layer in `gen_city_biomes.py`.
Previews download slowly (a 5-minute source is ~8 MB); the cache keeps re-runs fast.
