# City Biomes

The **CSM: Biomes** module adds **city biomes**: one for each pairing of a **climate** and a
**location** in the city, 205 in all. Examples are "Tropical City - Downtown", "Winter City - Ski
Village" and "Desert City - Truck Stop".

You paint them onto your city with a command, district by district. They never appear in new
terrain on their own.

A painted district changes in these ways:

- **Colours.** Grass, leaves, water and sky take the climate's colours. They fade toward a city
  grey as the district gets denser.
- **Weather.** Winter cities snow, Desert cities stay dry, and the rest rain.
- **Temperature.** HVAC's outdoor temperature follows the climate.
- **Mobs.** No hostile mobs spawn in any city biome. Farm animals spawn only in City Park,
  Exurban, Farmland, and Orchard & Ranch.
- **Sound and haze**, if you have [Dynamic Surroundings](https://www.curseforge.com/minecraft/mc-mods/dynamic-surroundings).
  Downtown hums with traffic and crowds, the suburbs have dogs and lawnmowers, harbours have gulls
  and foghorns, and farms have cows and tractors. Each sound changes with day, night and rain.
  Dense districts get a light haze.

## What it needs

| Mod | Why |
|---|---|
| **CSM: Core** | Like every module |
| **RoughlyEnoughIDs** (and MixinBooter, which it needs) | All 205 city biomes plus the vanilla ones pass Minecraft's limit of 256 biome ids. Without it the game stops at startup with an invalid biome id, unless you turn climates off (see [Config](#config)) |
| **Dynamic Surroundings** (optional, client side) | The soundscapes and haze. Without it, the biomes still change colour, weather and spawns |

It works alongside Biomes O' Plenty. See [Installation](../getting-started/installation.md).

## The climates

| Climate | Weather | Feel |
|---|---|---|
| **Tropical** | rain | lush green, warm (about 82 °F for HVAC), insects at night |
| **Seasonal** | rain | temperate green (about 59 °F) |
| **Winter** | snow | blue-green, freezing, wind and snowplows |
| **Desert** | none | straw and olive, hot (about 104 °F), dry wind |
| **Coastal** | rain | mild (about 68 °F), gulls |
| **Northern** | rain | dark damp green, cool (about 41 °F), rain-heavy and greyer haze |

## The locations

From the core outwards:

- **Downtown and the centre:** Downtown, Financial District, Midtown, Old Town, Civic Center,
  Entertainment District, Nightlife Strip, Chinatown, Medical Center
- **Shopping:** Main Street, Shopping Mall, Commercial Strip
- **Neighbourhoods:** Inner-City Apartments, Rowhouse Streets, Quiet Side Streets, Suburban, Gated
  Community, Hillside Estates, Mobile Home Park, Exurban, University Campus
- **Water:** Waterfront, Beach (called **Lakeshore** in Winter and Northern cities), Marina
- **Work and transport:** Industrial, Warehouse District, Rail Yard, Airport, Highway Corridor,
  Truck Stop
- **Open land:** City Park, Farmland, Orchard & Ranch, Vineyard (not in Winter), Ski Village
  (Winter and Northern only)

Each biome's id is its climate, then `city`, then its location: `seasonal_city_side_streets`,
`coastal_city_marina`, `winter_city_lakeshore`. Use `/csm biome list` to see them all.

## Painting a district

`/csm biome` is an operator command:

```
/csm biome set <biome> here
/csm biome set <biome> radius <blocks>
/csm biome set <biome> <x1> <z1> <x2> <z2>
```

For example:

- `/csm biome set seasonal_city_downtown here` paints the chunk you are standing in.
- `/csm biome set seasonal_city_downtown radius 64` paints a square 64 blocks out from you.
- `/csm biome set seasonal_city_downtown 100 -200 400 50` paints the box between two corners.

You can add these options:

- **`replace <biome>`** paints only where the biome is already that one, such as
  `replace minecraft:plains`.
- **`replace #<type>`** does the same for a whole group of biomes: `#SNOWY`, `#CSMCITY` (every
  city biome), `#CSMCITY_DOWNTOWN` (every climate's Downtown) or `#CSMCLIMATE_WINTER`.
- **`clearsnow`** clears the natural snow from the painted area, for when you paint a snowy area
  warm. It removes the snow layers on top and the snow blocks the weather piled up, putting back
  grass or dirt so the ground keeps its height. Snow you built with stays: any snow block touching
  a road, wall, roof or other built block, and any long straight line of snow. `undo` does not
  bring cleared snow back.

Other commands:

- `/csm biome undo` puts back what your last paint changed. If that paint is still running, it stops
  it first. Columns painted over since then stay as they are.
- `/csm biome info` says what biome you are standing in.
- `/csm biome list [climate]` lists the biome ids.

The command also paints vanilla and other mods' biomes, such as `minecraft:plains`. One command
paints up to 4096 x 4096 blocks. Big areas are painted a few chunks every tick, so the server keeps
running smoothly, and the colours update for everyone as they go.

FAWE's `//setbiome seasonal_city_downtown` works too, but only with a recent FAWE. An older one
silently turns biomes above id 255 into the wrong biome.

!!! tip "Hearing the new sounds"
    Dynamic Surroundings remembers the area around you. After you repaint a district you are
    standing in, its colours change at once, but its sounds change only when you leave and
    rejoin, or go far enough away that the area unloads.

!!! tip "Make districts wide enough"
    Dynamic Surroundings mixes the sounds of every biome within about 20 blocks of you. A
    district narrower than about 40 blocks always sounds partly like its neighbours. That is
    usually what you want at a boundary, but it means a single street painted Nightlife Strip
    will not sound like one.

## Config

`config/csm_biomes.cfg` has one setting, `enabledClimates`. It lists the climates whose biomes are
registered. Turn a climate off only if you are short of biome ids and cannot add RoughlyEnoughIDs.

!!! warning
    On an existing world, turning a climate off turns every district painted with it back into
    the world's default biome.

## Sound credits

Every city sound is a field recording released under **CC0** (public domain) on
[Freesound](https://freesound.org). Each recording and its author is listed in the module's
[sound credits](https://github.com/Mica-Technologies/minecraft-city-super-mod/blob/main/modules/biomes/src/main/resources/assets/csm/sounds/biomes/CREDITS.md).
