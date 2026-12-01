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
- The soundscape presets use Dynamic Surroundings' own sounds until the CC0 city recordings land.
