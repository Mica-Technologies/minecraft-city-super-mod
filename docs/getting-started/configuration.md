# Configuration

Every setting CSM reads from a file: where the files are, which ones a player edits and which ones
a server owner edits, and what each entry does.

## The files

| File | Written by | Holds |
|---|---|---|
| `config/csm.cfg` | Core | The general and performance options, plus the parking meter, shop, pawn shop, HVAC, Parks tool, zipline, fire alarm and automatic door settings, whichever modules you installed |
| `config/csm_signage.cfg` | CSM: Signage & Advertising | Whether a server offers its own ads, and whether a client takes them |
| `config/csm_technology.cfg` | CSM: Technology | The handheld radios: voice, messages and range on a server; the microphone and volume for a player (see [csm_technology.cfg](#csm_technologycfg)) |
| `config/csm_biomes.cfg` | CSM: Biomes | Which climates' city biomes are registered (see [csm_biomes.cfg](#csm_biomescfg)) |
| `config/csm/ads/` | You | A folder of PNG images a server shows on the advertising boards (see [Advertising](../guides/advertising.md)) |
| `config/csm/pawn_values.json` | Furniture & Novelties, then you | The pawn shop's item values (see [pawn](#pawn)) |
| `config/csm_pack.cfg` | A modpack, optionally | Limits a pack sets for its players without touching their `csm.cfg` (see [csm_pack.cfg](#csm_packcfg-for-modpacks)) |

`config/` is the folder next to `mods/` in your game or server directory. Each file is written the
first time the game starts with the jar that owns it, with every entry at its default and a comment
above it. You only need to edit a file to change something. Delete it to go back to the defaults;
the next launch writes it again.

!!! note "Most module settings live in Core's file"
    The parking settings are used only by CSM: Roads & Traffic, the shop and pawn settings only by
    CSM: Furniture & Novelties, the HVAC settings only by CSM: HVAC, the chainsaw and zipline
    settings only by CSM: Parks & Greenery, the fire alarm settings only by CSM: Life Safety, and the
    automatic door settings only by CSM: Building Materials. They all still live in Core's `csm.cfg`, and Core writes them whether or not those
    modules are installed. An entry for a module you don't have does nothing. Three modules do
    write a file of their own: Signage & Advertising (`csm_signage.cfg`), Technology
    (`csm_technology.cfg`) and Biomes (`csm_biomes.cfg`).

### Reading the format

These are standard Forge configuration files. Each entry is a type letter, a name and a value:

```
general {
    # Set to false to disable the visual strobe flash effect on fire alarm strobe devices. [default: true]
    B:enableStrobeEffect=true
}
```

| Prefix | Type | Example |
|---|---|---|
| `B:` | true or false | `B:animateDoors=false` |
| `I:` | whole number, inside the range in its comment | `I:arrowBoardSpeedPercent=150` |
| `D:` | decimal number | `D:defaultMoneyPerBlock=2.5` |
| `S:` | text | `S:chainsawBrushPiles=MANY` |
| `S:name <` … `>` | a list, one entry a line | see [`trafficPoleIgnoreBlocks`](#trafficpoleignoreblocks) |

Change only the value after `=`. An `I:` value outside the range in its comment is treated as the
nearest end of that range. If a `B:` value is not `true` or `false`, the entry's default is used.

### Client, server, or both

In single player your game is the client and the server at once, so it reads one copy of each
file and every setting applies. On a multiplayer server there are two copies, the server's and
each player's, and **each setting is read on one side only**:

- A **client** setting changes what *you* see or hear. Set it in your own `config/`; the server's
  value is ignored, and other players keep their own choice.
- A **server** setting changes the game for everyone. Only the server's file counts, and a player
  editing their own copy changes nothing on that server.

The *Side* column in each table below tells you which copy to edit.

### Applying a change

| File | How to apply an edit |
|---|---|
| `csm.cfg` | Restart the game, or run [`/csm reloadconfig`](commands.md#csm-reloadconfig) (operator) |
| `csm_signage.cfg`, `csm_technology.cfg`, `csm_biomes.cfg` | Restart. They are read once at startup. |
| `config/csm/pawn_values.json` | [`/csmpawn reload`](commands.md#csmpawn), or restart the server |
| `config/csm/ads/` | Restart the server |

`/csm reloadconfig` re-reads `csm.cfg` in the game that runs it. In single player that is your
whole game. On a dedicated server it is the server's copy only, so a player who changes a client
setting in their own file restarts their game to apply it.

## csm.cfg

### general

| Entry | Side | Default | What it does |
|---|---|---|---|
| [`enableStrobeEffect`](#enablestrobeeffect) | Client | `true` | The flash of strobes and flashing beacons |
| [`enableStrobeRoomFlash`](#enablestroberoomflash) | Client | `true` | A flashing fire alarm strobe lights up the room around you |
| [`strobeRoomFlashStrength`](#stroberoomflashstrength) | Client | `60` | How bright that is, in percent |
| [`animateDoors`](#animatedoors) | Client | `true` | Doors swing, or snap |
| [`enableThermostatDisplay`](#enablethermostatdisplay) | Client | `true` | The live screen on HVAC thermostats |
| [`arrowBoardSpeedPercent`](#arrowboardspeedpercent) | Client | `100` | How fast arrow boards run their sequences |
| [`enableUpdateCheck`](#enableupdatecheck) | Client | `true` | A chat message when a newer release exists |

The performance mode and the memory settings have a category of their own: [performance](#performance). On `HIGH`, `MEDIUM` and `LOW` these switches can only turn their effect off; on `CUSTOM` they decide on their own.

#### `enableStrobeEffect`

`B:` · default `true` · **client**

When `false`, CSM stops drawing the bright flash and glow these devices put out:

- the flash of fire alarm strobes and horn-strobes in alarm
- the light cast by emergency lights
- the flash of traffic beacons and signal tattle-tale beacons
- the flashing lamps on barricades, which stay dark
- the halo around an arrow board's lit lamps (the arrows themselves still run)

Nothing else changes: an alarm still sounds and a panel still reports it, and a beacon or an arrow
board still runs.

Turn this off if flashing light bothers you, or to save a little frame time in a building full of
strobes in alarm.

#### `enableStrobeRoomFlash`

`B:` · default `true` · **client**

When a fire alarm strobe near you flashes, everything dark on your screen gets brighter for the
length of the flash, the way lightning lights a landscape: you see the walls, the floor and the
people in an unlit room once a second. The older red strobes, which stay on for half a second at a
time, give a dim red glow instead.

How bright it is depends on how close the strobe is and on whether something solid stands between
you and it: a strobe behind a wall or a closed door does nothing, and one seen through glass still
lights your side. It reaches about 24 blocks. In a room that is already lit, or outside in
daylight, you will not notice it.

The whole screen shares one set of light levels, so the effect is not exact. A dark room you can
see into from the one that is flashing brightens with it, and at night the ground outside a window
brightens a little.

When `false`, strobes flash as they did before, on their own lens and the surfaces near it, and
your screen is left alone. **Turn this off if a flashing screen bothers you** and you still want to
see the strobes; [`enableStrobeEffect`](#enablestrobeeffect) turns both off.

It is drawn on the `HIGH` and `CUSTOM` [performance modes](#performance) only. A shader pack that
does its own lighting may not show it, and OptiFine's custom lightmaps may change how it looks.

#### `strobeRoomFlashStrength`

`I:` · default `60` · `0` to `100` · **client**

How far a strobe right beside you lifts a dark room towards full brightness, in percent. `0` is the
same as turning [`enableStrobeRoomFlash`](#enablestroberoomflash) off.

#### `animateDoors`

`B:` · default `true` · **client**

When `false`, CSM's two-block doors and custom doors snap straight to open or shut instead of
swinging. Garage doors still roll. This
changes only how a door is drawn. It opens and shuts on the same click, and the server decides
when, so your setting never has to match anyone else's. See [Doors](../guides/doors.md).

#### `enableThermostatDisplay`

`B:` · default `true` · **client**

The live screen on HVAC thermostats, which shows the time, the room temperature and the outside
temperature. When `false`, a thermostat shows a blank screen in the world. Its control screen and
the HVAC system itself work exactly as before. See [HVAC](../guides/hvac.md).

#### `arrowBoardSpeedPercent`

`I:` · default `100` · range `10`–`400` · **client**

How fast work zone arrow boards run their sequences, as a percentage of the standard rate. A
bigger number is a faster board: `50` runs every sequence at half speed and `200` at double. Every
stage of every pattern is scaled by the same amount, so the shape of a sequence stays the same.

This sets the speed you see, so players on one server can each pick their own.

#### `enableUpdateCheck`

`B:` · default `true` · **client**

When you join a world, CSM asks GitHub for the latest release. If yours is older, you get a chat
message with a **[Download]** link to the releases page. Set this to `false` to stop the request,
for example in a modpack that manages its own versions or on a machine with no internet access.

### performance

**Client.** How much CSM draws, and how much memory it lets Minecraft keep. Each player's own
setting applies, on any server. What each level does, and why, is in
[Performance mode](../performance/performance-mode.md); the whole picture, memory and frame rate
included, is in the [Performance](../performance/index.md) section.

#### `performanceMode`

`S:` · default `HIGH` · values `HIGH`, `MEDIUM`, `LOW`, `CUSTOM` · **client**

`HIGH` is how CSM has always looked. `MEDIUM` and `LOW` draw less and keep less memory. `CUSTOM`
takes each value from the entries marked *CUSTOM only* below, which the other three levels ignore.
Change it in game with [`/csmclient performance`](commands.md#csmclient); the command saves it here.

The switches `enableStrobeEffect`, `enableStrobeRoomFlash`, `animateDoors`, `enableThermostatDisplay`
and `trimChunkBuilders` still count. On `HIGH`, `MEDIUM` and `LOW` they can only turn a thing off; on `CUSTOM` they decide on
their own.

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `trimChunkBuilders` | `B:` | `true` | | Gives back the memory the chunk builders grew, largest first, whenever they hold more than their share of the direct memory limit. Below that it does nothing. A switch. |
| `maxRenderDistance` | `I:` | `0` | 0–512 | *CUSTOM only.* The farthest, in blocks, that CSM's animated blocks are drawn. `0` keeps each block's own distance, mostly 128. |
| `signDetailDistance` | `I:` | `64` | 8–256 | *CUSTOM only.* Within this many blocks guide and street signs draw their legends; farther away, only the blank sign |
| `arrowBoardHaloDistance` | `I:` | `48` | 0–128 | *CUSTOM only.* Within this many blocks an arrow board's lit lamps glow; `0` turns the glow off |
| `strobeDetail` | `S:` | `FULL` | `FULL`, `CONE`, `LENS` | *CUSTOM only.* How much of a fire alarm strobe's flash is drawn: the lens, its beam and the light it throws on walls and floors; no light on surfaces; or the lens alone |
| `emergencyLightGlow` | `B:` | `true` | | *CUSTOM only.* Whether lit emergency lights cast their glow |
| `thermostatDisplayDistance` | `I:` | `0` | 0–256 | *CUSTOM only.* Within this many blocks thermostats show their live screen; `0` for any distance |
| `incandescentFade` | `B:` | `true` | | *CUSTOM only.* Whether incandescent signal lamps fade on and off like a filament, rather than switching like an LED |
| `adBoardTransitions` | `B:` | `true` | | *CUSTOM only.* Whether advertising boards fade or scroll between ads, rather than cutting |
| `chunkBuilderLimit` | `I:` | `0` | 0–1024 | **Every level.** The most chunk builders to keep; it can only lower the level's own number. `0` adds no limit. Fewer use less memory but load chunks more slowly while you travel. Never fewer than two per chunk build thread. Lowering it takes effect within seconds; raising it again needs a restart. |
| `chunkBuilderBudgetPercent` | `I:` | `40` | 10–90 | *CUSTOM only.* How much of the direct memory limit the chunk builders may hold before some is given back |
| [`shareOtherModsQuads`](#shareothermodsquads) | `B:` | `false` | | **Every level.** Lets other mods' identical baked quads share memory, as CSM's own always do |

The *CUSTOM only* defaults are the `HIGH` values, so switching to `CUSTOM` changes nothing until you
edit them.

`chunkBuilderLimit` is the exception: it applies on every level and can only lower the number of
builders. With OptiFine, chunks are built by only a few builders, so a limit of about twice your
chunk build threads (20 is typical) gives back hundreds of megabytes without changing how anything
looks. A modpack can ship it in its `csm.cfg`.

#### `shareOtherModsQuads`

`B:` · default `false` · **client**

Heap memory, not direct memory. After the game bakes its block models, every quad (a textured face)
of another mod's plain baked models that is identical to one already seen in the same mod is
replaced by that one, so the copies are freed. CSM always does this for its own models. In a large
modpack it can free a few hundred megabytes; with small mods, little or nothing.

It is off by default because it relies on those mods never changing a quad after baking it, which
CSM cannot check for them. The [performance mode](#performancemode) does not change it.

Turn it on or off in game with [`/csmclient quadsharing`](commands.md#csmclient), which saves it
here; `on` also applies it at once. An edit to the file applies at the next launch or resource
reload. What it saves, and what to watch for, is in
[Sharing other mods' quads](../performance/memory.md#sharing-other-mods-quads).

### trafficpoles

#### `trafficPoleIgnoreBlocks`

`S:` list · default empty · **both sides** (see below)

Blocks that traffic poles should **not** connect to. A pole draws a mounting arm towards most
solid blocks beside it. List a block here if it shouldn't, such as another mod's railing, lamp or
decoration that ends up with an unwanted arm. CSM already ignores its own fixtures and the things
that only stand beside a pole: its trees and plants, park amenities, furniture and props, and
vanilla plants, flower pots, signs, banners, beds, chests and the like. This list is for what it
can't know about.

```
trafficpoles {
    S:trafficPoleIgnoreBlocks <
        examplemod:iron_railing
        glass_pane
     >
}
```

Each line is a block's registry name, `modid:name`. A bare name such as `glass_pane` means
`minecraft:glass_pane`. Press **F3+H** in game to show registry names in item tooltips. A line
that is not a valid name is skipped with a warning in the log. A name that is valid but not
installed matches nothing, which does no harm.

**Changing it in game.** An operator can run
[`/csm poleignore add|remove|list`](commands.md#csm-poleignore). The command saves the file at
once, and poles update the next time a block next to them changes.

**Which copy counts.** A pole's arms are drawn by the client, so on a multiplayer server each
player's own list decides what *they* see. `/csm poleignore` edits the list of the game it runs in:
in single player that is the only list, but on a dedicated server it edits the server's copy. To
remove an unwanted arm for everyone on a server, the players add the same entry to their own
`csm.cfg`. A modpack can ship the file with the list already filled in.

### parking

**Server.** Parking meters and pay stations from Roads' Streetscape tab, explained in
[Streetscape](../guides/streetscape.md). A meter's owner sets its rates on the meter. The
`default…` entries are what a newly placed meter starts with, and the `cap…` entries are the most
an owner may set.

A meter charges money when the optional SUM economy is installed and allows the `csm_roads`
integration (see [Compatibility](compatibility.md#known-interactions)). Otherwise it takes
emeralds.

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `defaultEmeraldsPerBlock` | `I:` | `1` | 1–4096 | Emeralds a new meter charges per block of time |
| `defaultMinutesPerBlock` | `I:` | `15` | 1–1440 | Minutes a new meter sells per payment ("block of time") |
| `defaultMaxMinutes` | `I:` | `240` | 1–525600 | The most time a new meter sells ahead, in minutes |
| `defaultMoneyPerBlock` | `D:` | `1.0` | 0.01–1000000 | Money a new meter charges per block of time |
| `capEmeraldsPerBlock` | `I:` | `64` | 1–4096 | The most emeralds an owner may charge per block |
| `capMinutes` | `I:` | `1440` | 1–525600 | The most time an owner may let a meter sell ahead, in minutes |
| `capMoneyPerBlock` | `D:` | `100.0` | 0.01–1000000 | The most money an owner may charge per block |

Minutes here are real minutes, not game time. A meter's paid time runs on the wall clock, so it
keeps expiring while the server is empty.

If a default is above its cap, a new meter starts at the cap instead. Changing these values does
not reprice meters that already exist. Each one keeps its rates until its owner next saves its
settings, and only then do the caps apply to it.

### shops

**Server**, except the two distances. The Market & Store tab's working shops from CSM: Furniture &
Novelties: shop shelves, cases, coolers and vending machines that sell one item and may buy it
back. Prices are money when the optional SUM economy is
installed and allows the `csm_furnishings` integration (see
[Compatibility](compatibility.md#known-interactions)), emeralds otherwise.

| Entry | Side | Type | Default | Range | What it does |
|---|---|---|---|---|---|
| `decorativeOnly` | Server | `B:` | `false` | | Every shop is decorative: it shows its item and price, but nothing can be bought or sold. An owner can also make a single shop decorative. |
| `maxMoneyPrice` | Server | `D:` | `1000000.0` | 0.01–1000000000 | The most money a shop may ask or pay per trade |
| `maxEmeraldPrice` | Server | `I:` | `576` | 1–2304 | The most emeralds a shop may ask or pay per trade |
| `itemRenderDistance` | Client | `I:` | `32` | 0–128 | How far away, in blocks, a shop's goods are drawn on its shelves. `0` draws none. |
| `priceLabelDistance` | Client | `I:` | `8` | 0–32 | How far away, in blocks, a shop's price label is drawn. `0` draws none. |

The two distances are each player's own, and lowering them is one of the
[frame rate](../performance/frame-rate.md#csms-own-options) options.

### pawn

**Server.** The Market & Store tab's pawn shop from CSM: Furniture & Novelties: blocks that buy
any item a player hands them (see [Shops & Pawn Shop](../guides/shops-and-pawn.md)). An item's
value is its entry in `config/csm/pawn_values.json` if it has one, else what its crafting,
smelting or Fabricator recipe costs from the raw values in that file, else `defaultValue`. A
player is paid `payoutFraction` of it: money when the optional SUM economy is installed and allows
the `csm_furnishings` integration, emeralds at `moneyPerEmerald` otherwise.

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `enabled` | `B:` | `true` | | Whether pawn shops buy anything. Off, they still quote prices |
| `payoutFraction` | `D:` | `0.5` | 0–1 | The share of an item's value a pawn shop pays |
| `resaleMarkup` | `D:` | `1.5` | 1–100 | A reselling pawn counter's price over an item's value. Kept above `payoutFraction`, so buying back and pawning again never makes money |
| `defaultValue` | `D:` | `1.0` | 0–1000000 | The value of an item with no entry in the file and no recipe to work one out from. `0` refuses such items |
| `moneyPerEmerald` | `D:` | `10.0` | 0.01–1000000 | Without the economy mod, how much value one emerald pays for. A remainder is kept for each player and paid once it reaches a whole emerald |
| `smeltFuelCost` | `D:` | `0.05` | 0–1000 | Value added for each smelt in the cheapest way to make an item |
| `enchantValuePerLevel` | `D:` | `2.0` | 0–1000000 | Value added per enchantment level on an item or enchanted book |
| `maxPayoutPerDay` | `D:` | `0.0` | 0–1000000000 | The most one player may be paid by pawn shops in a real-time day (the server's date), in money; an emerald payout counts at `moneyPerEmerald`. `0` for no limit |
| `allowCreative` | `B:` | `false` | | Whether players in creative mode may pawn items |
| `binAcceptsHoppers` | `B:` | `true` | | Whether a pawn drop-off bin takes items from a hopper, paying whoever has claimed the bin (sneak + right-click it with an empty hand to claim it). An unclaimed bin takes nothing from a hopper |

**`pawn_values.json`** is written with its defaults the first time a server starts, and from then
on is the server's own: a later CSM version never rewrites it. It has three parts: `raw` (what the
things no recipe makes are worth, such as logs, ores and mob drops), `overrides` (any item's value,
over what its recipes make it) and `blocked` (items a pawn shop never takes). Keys are
`modid:item`, or `modid:item@meta` for one subtype. [`/csmpawn`](commands.md#csmpawn) sets,
blocks, explains and reloads values without editing the file by hand; `set` and `block` rewrite
it, dropping any comments you added.

### hvac

**Server.** The HVAC module's room temperature simulation. What lightweight mode does, and when to
use it, is in [On a server](../performance/servers.md#hvac-lightweight-mode).

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `lightweightMode` | `S:` | `AUTO` | `OFF`, `ON`, `AUTO` | `OFF` always runs the full simulation and `ON` always runs lightweight: no rooms, thermostats read their set point, units run at a steady part load. `AUTO` runs lightweight while at least `lightweightAutoDevices` HVAC devices are loaded, and the full simulation again once fewer than three quarters of that number have been loaded for five minutes. |
| `lightweightAutoDevices` | `I:` | `2000` | 1–1000000 | With `AUTO`, how many loaded HVAC devices (thermostats, heaters, coolers and linked vents, in one dimension) switch the simulation to lightweight |
| `maxRoomCells` | `I:` | `40000` | 1000–262144 | The largest enclosed air space, in cells, that HVAC treats as a room; anything bigger (a cave, the underside of a canopy) cannot be conditioned. 40,000 is a 50 × 50 × 16 hall. A room is measured again whenever a block in it changes, at about 10 ms per 40,000 cells, so a larger limit makes every change in a large room cost more. HVAC Zone Boundary blocks split a big open floor into rooms under the limit without a wall. |

All three apply on [`/csm reloadconfig`](commands.md#csm-reloadconfig) without a restart.

### parks

#### `chainsawBrushPiles`

`S:` · default `FEW` · values `NONE`, `FEW`, `MANY` · **server**

How many brush piles a tree felled with the Parks chainsaw leaves around its stump:

| Value | Piles |
|---|---|
| `NONE` | None |
| `FEW` | 1, plus one more per 12 logs felled, at most 3 |
| `MANY` | 3, plus one more per 6 logs felled, at most 8 |

Piles go only on open ground under the sky, never replacing a block. Fewer may appear than the
table says if there isn't room. Any other value is read as `FEW`. See
[Parks & Greenery](../guides/parks-and-greenery.md).

### zipline

**Server.** The rideable zipline from CSM: Parks & Greenery (see
[Ziplines](../guides/parks-and-greenery.md#ziplines)). A rider runs downhill under gravity up to
`maxSpeed`, the trolley pulls a level or rising line at `minSpeed`, and every line brakes to a walk
before its landing anchor.

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `maxLength` | `I:` | `128` | 4–512 | The longest line, in blocks from anchor to anchor, that the linker or `/csmzipline link` will string. Lines already strung keep working if this is lowered |
| `maxSpeed` | `D:` | `14.0` | 2–40 | The fastest a rider goes, in blocks a second. 14 is about 31 mph |
| `minSpeed` | `D:` | `3.0` | 0.5–10 | The trolley's own pull, in blocks a second: the slowest a rider goes outside the brake zone, and the speed on a level or rising line |

### fireAlarms

**Server.** The fire alarms from CSM: Life Safety (see
[Fire Alarm Systems](../guides/fire-alarms.md#big-buildings)). A player hears an appliance within
its range, and its volume falls off over that distance; a client needs no setting of its own, as
the server sends the range with the sound. Changes apply on `/csm reloadconfig`, to sounds started
after it.

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `hornHearingRange` | `I:` | `32` | 8–256 | How far, in blocks, a player hears a horn, bell or sounder, and sees its strobe flash, from the nearest one sounding |
| `voiceEvacHearingRange` | `I:` | `48` | 8–256 | How far, in blocks, a player hears the voice evacuation message and the storm warning from the nearest speaker |
| `keepAlarmingPanelsLoaded` | `B:` | `true` | | Whether a panel in alarm, or running the storm warning, keeps its own chunk loaded until it is reset, so a large building's far end keeps sounding with no player near the panel. Each such panel holds one Forge chunk loading ticket for one chunk |
| `alarmAnnouncements` | `S:` | `EVERYONE` | `EVERYONE`, `NEARBY`, `OFF` | Who is told in chat that a panel went into alarm, started a drill or was reset. `NEARBY` is the players within 128 blocks of it |

Forge limits how many chunk loading tickets one mod may hold: `maximumTicketCount` for
`csm_lifesafety` in `config/forgeChunkLoading.cfg`, 200 by default. A panel past the limit sounds
only while a player is near it, and the server log says so once.

### automaticDoors

**Server.** The approach sensor of the automatic sliding doors from CSM: Building Materials (see
[Automatic sliding doors](../guides/doors.md#automatic-sliding-doors)). A sliding door opens when a
player comes within `sensorRange` blocks of either face, and shuts a few seconds after the last one
has gone.

| Entry | Type | Default | Range | What it does |
|---|---|---|---|---|
| `sensorEnabled` | `B:` | `true` | | Whether sliding doors open as a player approaches. Off, they open only for redstone, a click, a linked keypad or button, or an activation mat |
| `sensorRange` | `S:` (a decimal) | `2.5` | 1–6 | How far in front of or behind a door, in blocks, a player opens it |
| `sensorIntervalTicks` | `I:` | `4` | 1–20 | How often the sensor looks, in ticks (20 a second). Higher is cheaper on a busy server, and a door a little slower to notice someone |

### wiki

`generateWikiFiles` (default `false`) and `wikiFilesFolder` (default `csmWiki`) belong to a wiki
export that the mod no longer has. The current version reads neither, so leave them as they are.

!!! tip "Entries that aren't listed here"
    A `csm.cfg` written by an older version can hold entries that have since been retired, such as
    `shaderCompatibilityMode` under `general`, with no comment above them. Nothing reads them any
    more and they do no harm. Delete them if you want a tidy file.

## csm_pack.cfg (for modpacks)

**Client.** A file a modpack ships to set limits for all its players. CSM only reads it: the game
never creates it, writes it or adds comments to it. So a launcher can put the pack's copy back on
every launch without overwriting anything a player chose. Shipping `csm.cfg` that way would reset
each player's performance mode and switches on every launch. Players don't need this file, and
without it nothing changes.

It uses the same format as `csm.cfg`. Today it holds one entry:

```
performance {
    I:chunkBuilderLimit=20
}
```

| Entry | Category | Type | Range | What it does |
|---|---|---|---|---|
| `chunkBuilderLimit` | `performance` | `I:` | 0–1024 | The most chunk builders to keep, on every performance level. Like the player's own [`chunkBuilderLimit`](#performance), it can only lower the number; the smallest of the level's number, the player's limit and the pack's applies. `0` or a missing entry adds no limit. |

**Why a pack would set it.** With OptiFine, chunks are built by only a few of Minecraft's chunk
builders, and the rest sit unused, each holding about 10 MB of direct memory. A limit of about twice
the chunk build threads, typically 20, gives that memory back without changing how anything looks.
See [Running out of memory after a while](../performance/memory.md#running-out-of-memory-after-a-while).

The file is read at startup and by `/csm reloadconfig`.
[`/csmclient performance`](commands.md#csmclient) shows a pack's limit as "(modpack)".

## csm_technology.cfg

Written by CSM: Technology, for the [handheld radios](../guides/radios.md) and the
[intercoms](../guides/intercom.md). Restart to apply a change. For an intercom, `voice` allows voice
pages, `messages` typed ones, `maxTransmitSeconds` is the longest voice page, and the microphone
and `volume` entries work as they do for a radio.

| Entry | Category | Side | Type | Default | Range | What it does |
|---|---|---|---|---|---|---|
| `voice` | `radio_server` | Server | `B:` | `true` | | Let players talk over the radios with their microphones. Off, the radios still carry typed messages, Morse and FM |
| `messages` | `radio_server` | Server | `B:` | `true` | | Let players send typed messages, and messages keyed as Morse |
| `maxTransmitSeconds` | `radio_server` | Server | `I:` | `60` | 5–600 | The longest one transmission may last before the radio stops it: the time-out timer |
| `range_micarolla_em1000` | `radio_server` | Server | `I:` | `250` | 16–100000 | How far a TalkMate EM-1000 reaches radio to radio, in blocks |
| `range_bowfeng_bf5` | `radio_server` | Server | `I:` | `500` | 16–100000 | The same for the BF-5 |
| `range_harrow_xg100` | `radio_server` | Server | `I:` | `1000` | 16–100000 | The same for the Unison XG-100 |
| `range_micarolla_apex8000` | `radio_server` | Server | `I:` | `1000` | 16–100000 | The same for the APEX 8000 |
| `microphone` | `radio_client` | Client | `B:` | `true` | | Use the microphone for push to talk. Off, the talk key does nothing and the microphone is never opened |
| `microphoneGain` | `radio_client` | Client | `S:` (a decimal) | `1.0` | 0.1–8 | A fixed boost for the microphone, applied before the automatic gain |
| `microphoneAutomaticGain` | `radio_client` | Client | `B:` | `true` | | Bring the microphone to a steady speaking level, as a real radio's mic amplifier does. Off, only `microphoneGain` is applied |
| `volume` | `radio_client` | Client | `S:` (a decimal) | `1.0` | 0–2 | How loud the radios play, on top of each radio's own volume and the game's Master and Voice/Speech sliders |
| `speakMessages` | `radio_client` | Client | `B:` | `true` | | Read typed radio messages aloud through CSM: Text to Speech, when it is installed |
| `showHud` | `radio_client` | Client | `B:` | `true` | | Show the radio's display (channel, talk and receive, messages) on screen while a radio you carry is on |

The ranges are radio to radio. Repeaters carry the radios that use them further: see
[Repeaters](../guides/radios.md#repeaters).

## csm_biomes.cfg

Written by CSM: Biomes. Restart to apply a change.

| Entry | Category | Type | Default | What it does |
|---|---|---|---|---|
| `enabledClimates` | `general` | `S:` list | every climate | The climates whose [city biomes](../guides/biomes.md) are registered: `tropical`, `seasonal`, `winter`, `desert`, `coastal`, `northern`. Each adds one biome per location, about 35 |

Turn climates off only if biome ids run short, which happens without RoughlyEnoughIDs.

!!! warning "Turning a climate off on an existing world"
    Every district painted with a climate you turn off goes back to the world's default biome.

## csm_signage.cfg

Written by CSM: Signage & Advertising. Restart to apply a change.

| Entry | Category | Side | Default | What it does |
|---|---|---|---|---|
| `allowServerAds` | `server` | Server | `true` | Offer the PNGs in `config/csm/ads/` to every player, for the advertising boards |
| `acceptServerAds` | `client` | Client | `true` | Download the ads a server offers when a board shows one |

**`allowServerAds`.** The server reads its `config/csm/ads/` folder at startup. It takes at most
64 files, each at most 1024 KB and 1024 pixels a side, and skips anything else with a message in
the log. Set this to `false` to keep the folder private: boards then show only the ads built into
the mod.

**`acceptServerAds`.** When `false`, your game downloads nothing. A board that should show a
server ad shows the house ad in its place, for you only.

Making ads for a server is covered in [Advertising](../guides/advertising.md).

## Settings that aren't in a file

Some things you might look for here are set somewhere else:

- **Each block's own setup** (signal timing, sign text, a meter's rate, a thermostat's set point)
  is saved with that block in the world, through its screen. It is not in any config file.
- **How far away CSM's animated blocks are drawn, and Fancy or Fast leaves on Parks trees**, follow
  your Minecraft video settings. [Frame rate](../performance/frame-rate.md) covers which ones
  matter.
- **Diagnostic switches** such as `/csm renderpass` and `/csm incandescent` last only until you
  restart, and are not saved. See [Commands](commands.md#diagnostics).
