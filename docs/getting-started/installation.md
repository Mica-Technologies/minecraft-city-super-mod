# Installation

## What you need

| | |
|---|---|
| **Minecraft** | 1.12.2 |
| **Mod loader** | [Forge for 1.12.2](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.12.2.html) |
| **Java** | Whatever your Forge 1.12.2 profile already uses (Java 8) |
| **Block IDs** | **[RoughlyEnoughIDs](https://modrinth.com/mod/reid) and [MixinBooter](https://modrinth.com/mod/mixinbooter)** -- required with every module installed, and with most installs alongside other content mods. See [Block IDs](#block-ids-roughlyenoughids-is-required) |
| **Memory** | **4 GB** for the game client with every module installed (`-Xmx4G` in the launcher profile's JVM arguments), and more if the modpack has other large mods. If the profile runs the G1 collector (`-XX:+UseG1GC`, as the vanilla launcher's default arguments and most modpack profiles do), 3 GB is the least it starts in. The 2 GB most launchers give by default is **not enough** for every module: the game stops while loading its models. In a world it holds about 2 GB. Install fewer modules to need less; Core alone runs in 512 MB. See [Memory](../performance/memory.md) for video memory and the settings that lighten the load |

## The mod comes in pieces

City Super Mod ships as **CSM: Core plus optional modules**, one jar each. Core is mandatory —
every module requires it. Beyond that, install only the subsystems you actually want.

| Jar | What it adds |
|---|---|
| **CSM: Core** | Required. The crafting parts, the CSM Fabricator, and everything the modules build on. On its own it adds almost no blocks |
| **CSM: Roads & Traffic** | Traffic signals and controllers, span wire, mast arms, crosswalks, road signs and highway guide signs |
| **CSM: Life Safety** | Fire alarms, exit signs and emergency lighting, fire protection, and fire, police and EMS station fittings with sirens and dispatch |
| **CSM: HVAC** | Thermostats, air handlers, ducting and vents |
| **CSM: Lighting** | Street and area luminaires, pendants and wall sconces |
| **CSM: Utilities** | Utility poles, cross arms, insulators, transformers and other electrical infrastructure, and the services a building takes: electric, gas and water meters and the main panel. Formerly CSM: Power Grid, and the same jar: worlds carry on unchanged. **Also requires CSM: Roads & Traffic** |
| **CSM: Technology** | Computers, network gear and server racks, televisions, speakers, the school clock, bell and PA set, and working handheld radios |
| **CSM: Furniture & Novelties** | Indoor and outdoor furniture, arcade cabinets, decorative novelties |
| **CSM: Building Materials** | Block, stair, slab and fence sets |
| **CSM: Text to Speech** | The speech engine and the Redstone TTS block. **Also requires CSM: Technology** |
| **CSM: Signage & Advertising** | Street ad kiosks, wall poster boards and billboards built to size. Road signs are in Roads & Traffic |
| **CSM: Parks & Greenery** | Street trees built from blocks, the Tree Planting Tool, hedges and plantings, benches, playgrounds, fountains and irrigation |
| **CSM: Transit** | Working fare gates, a fare vending machine, fare tickets and transit cards, bus stops and shelters, departure boards, station and platform fit-out, and an airport terminal, airside and helipads. **Also requires CSM: Roads & Traffic** |
| **CSM: Healthcare** | Hospital fit-out: hospital beds, patient headwalls, bedside monitors, IV poles, cubicle curtains, a linked nurse call system, wall dispensers and ward carts |
| **CSM: Sports & Venues** | Sports venues at full size: the seating bowl and concourse, an arena's rink and court, a ballpark, football and soccer fields, a bowling centre, tennis, pickleball, basketball and volleyball courts, a running track, a competition pool, golf, mini-golf and a skate park |
| **CSM: Vehicles** | Fire engines, ambulances, police cars, work trucks and a city bus for Immersive Vehicles, emergency lightbars and sirens for any vehicle, and signal preemption for vehicles running their emergency lights. **Also requires CSM: Roads & Traffic and [Immersive Vehicles](https://www.curseforge.com/minecraft/mc-mods/immersive-vehicles)** |
| **CSM: Biomes** | City biomes painted onto districts with `/csm biome`: six climates (Tropical, Seasonal, Winter, Desert, Coastal, Northern) across city locations from Downtown and Main Street through the suburbs to Farmland. Each brings its own rain or snow, grass, water and sky colours and, with Dynamic Surroundings, its own soundscape. They never generate on their own. **Also requires [RoughlyEnoughIDs](https://modrinth.com/mod/reid) and [MixinBooter](https://modrinth.com/mod/mixinbooter), even on its own**: its 205 biomes pass 1.12.2's 256 biome IDs. [Dynamic Surroundings](https://www.curseforge.com/minecraft/mc-mods/dynamic-surroundings) is optional (client side), for the soundscapes and haze |

!!! warning "All from the same release, all the same version"

    Every module pins Core to its own exact version, so mixing versions is refused at startup
    rather than half-working. Take every jar from the same release — and when you update, update
    all of them together.

!!! tip "Want the whole mod?"

    Install all seventeen jars. That is everything the mod has; every block and item keeps the name it
    had when the mod was a single jar, so worlds carry over, though some have since moved to the tab
    of the module that now holds them (the fare equipment to Transit, for example). Modpacks that
    shipped the old single jar should list every jar they want instead.

## Block IDs: RoughlyEnoughIDs is required

Minecraft 1.12.2 has room for **4,096 block IDs** in a world, shared by vanilla and every mod.
With every module installed, City Super Mod registers about **4,000 blocks**, and vanilla takes
around 250 more, which is already **past the limit with no other mods at all**. Past the limit
the game does not start; it stops with `Invalid id 4096 - maximum id range exceeded` (CSM logs
a line naming RoughlyEnoughIDs just before).

!!! warning "Required: RoughlyEnoughIDs and MixinBooter"

    Install **[RoughlyEnoughIDs](https://modrinth.com/mod/reid)** (REID), which lifts the limit, together with **[MixinBooter](https://modrinth.com/mod/mixinbooter)**, which it needs.
    Both are ordinary jars in `mods`, on the client **and** the server. With them, every CSM
    module and any number of other content mods fit. They are what the City of Alto packs run.

    You can do without them only with a subset of CSM modules and few other mods, keeping the
    total under 4,096 with vanilla's 250 included. The block catalogue's
    [reference pages](../reference/index.md) show how many blocks each module adds.

## Steps

1. Install Forge for 1.12.2 and run it once, so it creates the `mods` folder.
2. Open the
   [Releases page](https://github.com/Mica-Technologies/minecraft-city-super-mod/releases/latest)
   and download **CSM: Core** plus each module you want. Want everything? Download the one
   `minecraft-city-super-mod-all-modules-<version>.zip` instead: it holds every jar, so extract it
   into `mods` and delete any module you do not want (CSM: Vehicles needs
   [Immersive Vehicles](https://www.curseforge.com/minecraft/mc-mods/immersive-vehicles); delete
   its jar if you do not have it). The release lists a `SHA256SUMS.txt` you can check the
   downloads against. Installing every module (or CSM alongside other content
   mods)? Also download **[RoughlyEnoughIDs](https://modrinth.com/mod/reid)** and **[MixinBooter](https://modrinth.com/mod/mixinbooter)** -- see [Block IDs](#block-ids-roughlyenoughids-is-required).

    [![Latest release](https://img.shields.io/github/v/release/Mica-Technologies/minecraft-city-super-mod?sort=semver&display_name=tag&style=for-the-badge&label=Latest%20Version)](https://github.com/Mica-Technologies/minecraft-city-super-mod/releases/latest)

3. Put **all** of the jars you downloaded in `mods`, RoughlyEnoughIDs and MixinBooter included:

    === "Windows"

        ```
        %APPDATA%\.minecraft\mods
        ```

    === "macOS"

        ```
        ~/Library/Application Support/minecraft/mods
        ```

    === "Linux"

        ```
        ~/.minecraft/mods
        ```

4. Launch Minecraft with the Forge 1.12.2 profile.

!!! warning "Only from official locations"

    Download the mod only from the places listed on [Player & Developer Safety](safety.md).
    A jar from anywhere else can contain anything.

## Checking it worked

Open the mod list on the title screen: **CSM: Core** and each module you installed should be listed
by name.

Then open the creative inventory. Each module adds one or more tabs -- Life Safety, for example,
adds Fire Alarm & Detection, Exits & Emergency Lighting, Fire Protection and Emergency Services.
With a subset, you get the tabs belonging to the modules you installed, plus Materials from Core.

If a tab is missing, check the Forge log for a load error: `logs/latest.log` in your Minecraft
folder, searched for `csm`.

## Changing which modules you have

Adding a module later is just another jar in `mods`.

Removing one is the ordinary missing-mod situation: a world that already contains its blocks will
have ids Forge no longer knows, and it will say so on load. **Back the world up first.**

## Servers

The mod works on a dedicated server. Install the **same set of jars, at the same version**, into
the server's `mods` folder as well as the client's — signal logic runs on the server and the
rendering runs on the client, so a client with a module the server lacks (or the reverse) is not a
supported configuration.
