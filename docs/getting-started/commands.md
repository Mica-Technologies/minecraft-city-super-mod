# Commands

Every chat command CSM adds. All but `/csmclient` are **operator commands** (permission level 2):
in single player turn cheats on, or open the world to LAN with cheats allowed. On a server you need
to be an op. `/csmclient` runs in your own game and anyone can use it.

| Command | Module | For |
|---|---|---|
| [`/csm`](#csm) (alias `/citysupermod`) | Core | The config file, traffic pole connections, and diagnostics |
| [`/csm biome`](#csm-biome) | Biomes | Painting city biomes onto a district |
| [`/csm flag`](#csm-flag) | Signage & Advertising | Setting what a hanging flag shows |
| [`/csm radio`](#csm-radio) | Technology | The handheld radios' echo test, listing the repeaters, and the signal at a place |
| [`/csm signal`](#csm-signal) | Roads & Traffic | Exporting and importing a signal controller's Advanced plan, and holding a coordination pattern |
| [`/csmescalator`](#csmescalator) | Building Materials | Checking, building, changing and removing escalators and moving walkways without the planner |
| [`/csmfirealarm`](#csmfirealarm) | Life Safety | Wiring a whole building to a fire alarm panel at once, in a zone, checking a panel, and testing it without touching it |
| [`/csmhvac`](#csmhvac) | HVAC | Inspecting and testing the room temperature simulation |
| [`/csmlighting`](#csmlighting) | Lighting | Repairing the light a lamp throws |
| [`/csmpawn`](#csmpawn) | Furniture & Novelties | The pawn shop's item values: checking, setting, blocking and reloading them |
| [`/csmhealthcare`](#csmhealthcare) | Healthcare | Linking nurse call, queue displays and code blue; hanging cubicle curtains and ceiling booms |
| [`/csmtransit`](#csmtransit) | Transit | Laying a helipad |
| [`/csmtree`](#csmtree) | Parks & Greenery | Planting many street trees at once, with clearances over roads and walks |
| [`/csmparks`](#csmparks) | Parks & Greenery | Planting or emptying every planter in a box |
| [`/csmzipline`](#csmzipline) | Parks & Greenery | Stringing, taking down and inspecting ziplines |
| [`/csmclient`](#csmclient) | Core | Your own game: the performance mode, sharing other mods' quads, and the chunk builder memory, on any server |

Each command shows its own usage if you type it with no arguments, and tab completes its
subcommands and coordinates. Coordinates take `~` like vanilla commands.

## `/csm`

### `/csm reloadconfig`

Re-reads `config/csm.cfg` from disk, so an edit takes effect without a restart. It reloads the copy
belonging to the game you run it in. On a dedicated server that is the server's copy, so it can't
reload a setting a player changed in their own game. [Configuration](configuration.md#applying-a-change)
covers which settings live on which side. `csm_signage.cfg` is not reloaded; it needs a restart.

### `/csm poleignore`

```
/csm poleignore list
/csm poleignore add <block>
/csm poleignore remove <block>
```

Manages [`trafficPoleIgnoreBlocks`](configuration.md#trafficpoleignoreblocks): the blocks traffic
poles don't draw a mounting arm towards. `<block>` is a registry name such as
`examplemod:iron_railing`. A bare name such as `glass_pane` means `minecraft:glass_pane`, and tab
completion offers every block that is registered. `add` and `remove` save the config file at once.
A pole picks up the change the next time a block beside it changes, so if an arm stays, break and
replace the block next to it.

As the configuration page explains, on a dedicated server this edits the **server's** list, while
each player's game draws arms from its own list.

### `/csm biome`

```
/csm biome set <biome> here | radius <blocks> | <x1> <z1> <x2> <z2> [replace <biome|#type>] [clearsnow]
/csm biome undo
/csm biome info
/csm biome list [climate]
```

Added by **CSM: Biomes**. Paints a city biome (or any biome, such as `minecraft:plains`) onto an
area:

- **`here`** paints the chunk you are standing in.
- **`radius`** paints a square around you, up to 2047 blocks out.
- **Two corners** paint the box between them.
- **`replace`** paints only over one biome or a dictionary type (`#CSMCITY`, `#SNOWY`, ...).
- **`clearsnow`** also clears natural snow: the layers on top and the drifted snow blocks, but
  never snow that touches something built.

`undo` puts back your last paint, or stops it and puts it back if it is still running. `info` names the biome where you stand. `list` lists the city
biome ids. See [City Biomes](../guides/biomes.md).

### `/csm flag`

```
/csm flag set <x> <y> <z> <preset>
/csm flag design <x> <y> <z> <design>
/csm flag list [text]
```

Added by **CSM: Signage & Advertising**. `set` gives the hanging flag at that position a preset
(`us`, `jp`, `gb-sct`, `un`, `airline_kestrel`, ...) and drops any custom design. `design` gives
it a custom design, such as `blue;stripe_top:white;circle:#FFCC00`. `list` shows the preset ids
and names, or only those matching `text`. See [Hanging flags](../guides/advertising.md#hanging-flags).

### `/csm radio`

```
/csm radio echo [on|off]
/csm radio repeaters
/csm radio signal [x y z]
```

Added by **CSM: Technology**. `echo` turns on (or off, or with no word toggles) your echo test:
everything you transmit on a handheld radio is played back to your own radio a second after you
let go of the talk key, and your typed messages come back to you, so you can hear how your
microphone sounds on the air with nobody else around, at the signal of the repeater in range.
`signal` gives the best repeater's position, distance and signal where you stand or at a position
(the console needs the position). `repeaters` says how many radio repeaters
this dimension has and lists the five nearest with their range. See
[Handheld Radios & Repeaters](../guides/radios.md).

### `/csm intercom`

```
/csm intercom link <x y z> <zone 1-4> <x1 y1 z1> <x2 y2 z2>
/csm intercom unlink <x y z> <x1 y1 z1> <x2 y2 z2>
/csm intercom status <x y z>
```

Added by **CSM: Technology**. The first position is always the intercom's; it does not have to be
loaded. `link` puts every speaker in the box into the zone, moving any that are in another zone of
the same intercom. Speakers on a different intercom, or more than 1,024 blocks away, are left alone
and counted. A box covers up to 400 chunks (320 x 320 blocks), at any height; link a larger
building in parts. `unlink` removes the links in a box. `status` counts the speakers in each zone,
and how many are loaded, not loaded now, or gone. See
[Intercom, Paging & Music](../guides/intercom.md#a-large-building).

### `/csm signal`

```
/csm signal export <name> [x y z]
/csm signal import <name> [x y z]
/csm signal pattern [clock|1-4] [x y z]
/csm signal mounts
```

Added by **CSM: Roads & Traffic**. Each acts on the signal controller at `x y z`, or, without
coordinates, the one you are looking at (within 8 blocks).

- **`export`** writes the controller's [Advanced mode](../guides/advanced-mode-asc3.md) plan to
  `<world>/csm/timing/<name>.json`, in the plan format the SPATT timing tool reads. A name is
  letters, digits, `.`, `-` and `_`.
- **`import`** loads a plan from that folder into the controller as one edit: it restarts the
  controller's timing and updates it for everyone, as a panel edit does. A file that does not parse
  changes nothing, and the reply says why.
- **`pattern`** with no value says which coordination pattern the controller is running and what
  chose it (the clock, a hold by hand, or a pattern select switch). `1` to `4` holds that pattern
  by hand; `clock` hands the choice back to the time-of-day schedule. The controller is not
  restarted: it changes pattern at its next cycle boundary.
- **`mounts`** is a diagnostic: how often the cached signal mount readings (span wire offsets,
  pole-top steps, cluster hardware) had to be worked out again.

### Diagnostics

`/csm` also carries the tools the mod's developers use to measure frame time and memory. They
are safe to run, but some draw the game wrongly on purpose, and they exist to answer "where is the
time going?" rather than to change how the game looks. **Nothing they change is saved**: a
restart puts everything back. Which one to reach for, and how to read what it says, is in
[Finding what is slow](../performance/diagnostics.md).

These subcommands act on the game they run in, and most of them affect drawing. Use them in single
player, or on a LAN world you host. On a dedicated server they would only change the server, which
draws nothing.

| Subcommand | What it does |
|---|---|
| `renderpass list` | Lists the render passes that can be switched off, and which are off now |
| `renderpass skip <pass>` / `renderpass draw <pass>` | Stops drawing one pass, or draws it again |
| `renderpass reset` | Draws every pass again |
| `incandescent [ms\|reset]` | Shows or sets how fast an incandescent signal lamp heats up: the milliseconds to reach 90% brightness through a red lens, from 10 to 2000 (default 120). How fast it cools follows from the same value. |
| `displaylists` | Reports what CSM's geometry caches hold, and the heap in use |
| `memstats` | Reports what each block costs in memory: its states, and in a game with a client, its baked models |
| `memstats dump` | The same, and writes the full report as CSV files under `csm-memstats/<time>/` in the game folder |
| `memstats variants` | Counts the model variants and baked parts that repeat |
| `chunkbuffers` | Reports the direct (off-heap) memory held by Minecraft's chunk builders: how many there are, how much each render layer holds, and how many have grown past their starting size |
| `chunkbuffers trim` | Gives back what the chunk builders grew: each idle builder's oversized buffers are replaced at their starting size and the memory freed at once |
| `statecheck` | Checks every CSM block's states against how vanilla would build them, and reports any difference. Read only |
| `lightfootprints [reset]` | Reports the work of the lights that light a whole area (the stadium light heads): how many are loaded, how many are waiting to light or darken their area, the light-up air placed and removed, and the busiest tick. `reset` clears the counters first |

On a multiplayer server `/csm` runs on the server, which has no chunk builders. Use
[`/csmclient chunkbuffers`](#csmclient) instead.

**Render passes.** Each pass is one piece of an expensive renderer, such as the bulbs of a signal
head, a crosswalk signal's countdown or a guide sign's lighting. To find what a busy intersection
costs you, switch one pass off with `skip` and watch the frame time (F3), then switch it back on
with `draw`. A pass that is off is simply missing from the world until you `draw` it or restart.

!!! warning "Not a graphics setting"
    Skipping a pass makes blocks render incorrectly: bodies without bulbs, signs without legends.
    It is meant for measuring. To make CSM lighter to run, see
    [Performance](../performance/index.md).

`memstats` and `statecheck` print to chat and to the game log. `memstats` only reads: it never
builds a model just to measure it.

## `/csmclient`

```
/csmclient performance [high|medium|low|custom]
/csmclient quadsharing [on|off|status]
/csmclient chunkbuffers [trim]
```

Commands that act on **your own game**, not the server. They work in single player and on any
multiplayer server, need no operator rights, and change nothing for other players.

**`/csmclient performance`** shows your [performance mode](../performance/performance-mode.md)
and what it is doing now: how far animated blocks are drawn, sign detail, strobes, thermostats,
door swing and the chunk builder settings. Add a level to change it:

```
/csmclient performance medium
```

The new level applies at once, with no restart, and is saved to your `config/csm.cfg` for next
time. `custom` uses the *CUSTOM only* entries in the [configuration](configuration.md#performance).

**`/csmclient quadsharing`** turns [sharing other mods' quads](../performance/memory.md#sharing-other-mods-quads)
on or off, and saves it as [`shareOtherModsQuads`](configuration.md#shareothermodsquads) in your
`config/csm.cfg`. It is off by default.

- **`on`** also shares the models loaded now, at once, and reports how many quads it replaced,
  about how many MB they held and how long it took. From then on it runs whenever the game loads
  its models.
- **`off`** only saves the setting. Quads already shared stay shared, and look the same, until
  the next launch or resource reload.
- **`status`**, or no argument, shows the setting, whether the models loaded now are shared, and
  what the last pass did.

**`/csmclient chunkbuffers`** reports the direct (off-heap) memory held by Minecraft's chunk
builders, the same report as `/csm chunkbuffers` but from your own game. Add `trim` to give back
what they grew at once. You do not normally need to: CSM trims them automatically when they hold
too much (see [Running out of memory after a while](../performance/memory.md#running-out-of-memory-after-a-while)).

## `/csmescalator`

```
/csmescalator check  <landing x y z> <landing x y z> [option=value ...]
/csmescalator build  <landing x y z> <landing x y z> [option=value ...]
/csmescalator set    <x y z> option=value ...
/csmescalator remove <x y z>
/csmescalator info   <x y z>
```

Added by **CSM: Building Materials**. What the [Escalator Planner](../guides/escalators.md) does,
from coordinates, for scripts and command blocks. The landings are the two floor blocks a player
would click, in either order for an escalator or a ramp.

| Option | Values (the first is what you get if you leave it out) |
|---|---|
| `type` | `escalator`, `walkway` (level), `ramp` (inclined walkway) |
| `slope` | `normal` (1 in 2), `steep` (1 in 1, escalators only) |
| `width` | `1`, `2` |
| `lane2` | which side the second lane is on: `right`, `left` (looking from the lower landing to the upper one), or `north`, `south`, `east`, `west` |
| `runs` | `up`, `down`; for a level walkway `up` is towards the second landing |
| `speed` | `normal`, `slow`, `fast`, `express` (walkways and ramps only) |
| `redstone` | `stop`, `reverse` |
| `balustrade` | `glass`, `steel`, `panelled` |
| `steps` | `aluminium`, `safety`, `black` |
| `handrail` | `black`, `red`, `blue` |

- **`check`** says whether the run fits, and how long it is, how far it rises and how many cells it
  takes. If it does not fit, it names every block in the way. It changes nothing.
- **`build`** makes the same check, then builds.
- **`set`** changes any run, given any block of it. Speed, direction, redstone and looks change in
  place. For type, slope, width or the side of the second lane it rebuilds the run between the same
  landings, but only if the new one fits, so `set <x y z> width=2` is safe on a run in use.
- **`remove`** takes the run down and puts the floor back, as breaking it does.
- **`info`** prints the landings and every option as `build` takes them, then the number of cells
  and which way it is moving.

It works from the server console with nobody near: the run's chunks are loaded while the command
runs. Ground that has never been generated is refused. A command that fails changes nothing, and
counts as failed for a command block. It uses no Escalator Modules. A player running it still can't
build where spawn protection or a claim stops them.

For example, `/csmescalator build 10 64 5 21 68 5 width=2 lane2=south handrail=red`.

## `/csmfirealarm`

```
/csmfirealarm link   <panel x y z> <x1 y1 z1> <x2 y2 z2> [zone]
/csmfirealarm unlink <panel x y z> <x1 y1 z1> <x2 y2 z2>
/csmfirealarm status <panel x y z>
/csmfirealarm prune  <panel x y z>
/csmfirealarm sound  <panel x y z> [index]
/csmfirealarm alarm <panel x y z> [zone]
/csmfirealarm drill|ack|silence|resound|reset <panel x y z>
/csmfirealarm trigger <device x y z>
```

The panel coordinates must point at a fire alarm control panel.

- **`link`** wires every fire alarm device inside the box between the two corners to the panel,
  exactly as if you had clicked each one with the linker. Appliances (horns, strobes, speakers)
  join the panel's list. Initiating devices (pull stations, detectors) and followers (door
  holders, annunciators) are pointed at the panel. A device that was linked to another panel is
  moved to this one. A box may hold at most 128 × 128 × 128 blocks in all (its volume, not each
  side). The chunks the box covers are loaded for the link, so the whole box is checked wherever
  you stand. **`zone`** (0 to 8, default 0, the general zone) puts
  every device it links in that [zone](../guides/fire-alarms.md#zones).
- **With a home smoke or CO alarm's position in place of the panel's**, `link` interconnects every
  such alarm in the box with that alarm's home system, and `unlink` disconnects them (see
  [Home smoke and CO alarms](../guides/fire-alarms.md#home-smoke-and-co-alarms)).
- **`unlink`** does the reverse for every device in the box that is linked to this panel.
- **`status`** counts the panel's appliances, voice evac speakers and initiating devices. It also
  lists any that are **missing**, meaning the panel still has them linked but the block is gone,
  and how many sit in unloaded chunks and so went unchecked, and the panel's NAC boosters with the
  appliances on them.
- **`prune`** unlinks the missing devices that `status` reports.
- **`sound`** prints the panel's voice evac message as its number and name. With an `index` it
  selects that message and prints the old and the new one. The numbers follow the order of the list
  on the panel's screen, starting at 0. It is refused while the panel is in alarm: reset it first.
  `status` prints the message too.
- **`alarm`**, **`drill`**, **`ack`**, **`silence`**, **`resound`** and **`reset`** press the
  panel's buttons: they do what the panel's screen and the Signal Configuration Tool do. `alarm`
  starts an alarm with no initiating device named, in every zone, or with a `zone` in just that
  one (a zone named during an alarm joins it); `silence` stops the horns and speakers but
  leaves the strobes flashing; `reset` ends the alarm and resets the sprinklers.
- **`trigger`** takes the coordinates of a pull station or detector, not a panel. The device
  reports to the panel it is linked to, as if someone had pulled it, and the panel names it as
  where the alarm started. A panel out of range of every player is loaded to take the alarm.
- **With a NAC booster's position in place of the panel's**, `link`, `unlink`, `status` and
  `prune` work on the booster's appliances (see
  [NAC boosters](../guides/fire-alarms.md#nac-boosters)).
- `status` also prints the panel's state on one line (`state: Alarm Active; alarm=true,
  drill=false, acknowledged=false, silenced=false, trouble=false, origin=…`, with the zones in
  alarm as `zones=none`, `all` or `1,3`), so a script can check each step of a test.

The **Fire Alarm Area Linker** item does `link` and `unlink` with three clicks and no
commands: see [Fire Alarm Systems](../guides/fire-alarms.md#a-whole-building-at-once).

## `/csmhvac`

```
/csmhvac info [x y z]
/csmhvac why [x y z]
/csmhvac spaces [page]
/csmhvac settemp <F>
/csmhvac ff <seconds>
/csmhvac rescan
/csmhvac perf [reset]
```

Tools for seeing what the [HVAC](../guides/hvac.md) simulation thinks of a room. Without
coordinates, each one acts on the room you are standing in.

| Subcommand | What it does |
|---|---|
| `info [x y z]` | The room's size, regions, openings, the systems serving it and its temperatures. Outdoors, the outdoor temperature. |
| `why [x y z]` | `info`, plus what the simulation counts each neighbouring cell as and whether the spot is open to the sky: why a space is, or is not, a room |
| `spaces [page]` | Every room the simulation knows in this dimension, with its size, mean and outdoor temperature, 15 to a page |
| `settemp <F>` | Sets the whole room to a temperature in °F, to test how a system recovers |
| `ff <seconds>` | Runs the simulation forward this many seconds at once (at most 36,000, ten hours), then prints `info`. It stops early if that would hold the server for more than ten seconds, and says how far it got |
| `rescan` | Measures the room again now, instead of waiting for its next scan, and says how long that took, or why it could not |
| `perf [reset]` | The simulation's running cost on this server, and whether it is running lightweight; `reset` starts the count again. See [HVAC lightweight mode](../performance/servers.md#hvac-lightweight-mode) |

## `/csmlighting`

```
/csmlighting relight <x1 y1 z1> <x2 y2 z2>
```

A CSM lamp that is lit lights the ground below it by placing invisible light blocks in the air
under it (see [Lighting](../guides/lighting.md)). If those blocks have been lost, for example to a
world edit that copied the lamps but not the air, a lamp looks on but leaves the street dark.
`relight` finds every lit CSM lamp in the box and puts back any light block that is missing, a few
lamps at a time so the server keeps running smoothly. When it is done it reports how many lamps it
checked and how many blocks it added. A box may hold at most
512 × 64 × 512 blocks, and chunks that aren't loaded are skipped and counted.

## `/csmpawn`

```
/csmpawn value [hand|<item>]
/csmpawn explain [hand|<item>]
/csmpawn set <hand|item> <value|clear>
/csmpawn block <hand|item>
/csmpawn reload
/csmpawn dump
/csmpawn sell
/csmpawn ledger [player]
```

Added by **CSM: Furniture & Novelties**, for the [pawn shop](../guides/shops-and-pawn.md#the-pawn-shop).
An item is `modid:item`, or `modid:item@meta` for one subtype; `hand` (the default) is the stack you
are holding.

| Subcommand | What it does |
|---|---|
| `value` | What the item is worth, where that value came from, and what a pawn shop pays for one and for a full stack |
| `explain` | The cheapest recipe chain behind that value |
| `set` | Fixes the item's value in `config/csm/pawn_values.json`; `clear` goes back to what its recipes make it |
| `block` | Stops pawn shops taking the item, or lets them again (a toggle) |
| `reload` | Reads `pawn_values.json` again and works every value out again |
| `dump` | Writes every item's value to `csm_pawn_values.csv` in the server folder |
| `sell` | Pawns the stack you hold, as a pawn shop would, to try the payout without a shop |
| `ledger` | A player's emerald remainder, what they were paid today and what they are still owed |

The settings are in [`pawn`](configuration.md#pawn).

## `/csmhealthcare`

```
/csmhealthcare nursecall link|unlink <parent x y z> <device x y z>
/csmhealthcare nursecall status <x y z>
/csmhealthcare nursecall prune
/csmhealthcare curtain fill <track x y z> [drop|auto] [pattern]
/csmhealthcare curtain open|close|clear <x y z>
/csmhealthcare curtain pattern <x y z> <pattern>
/csmhealthcare boom fill|clear <head x y z>
/csmhealthcare unit fill <master x y z>
/csmhealthcare queue link|unlink <controller x y z> <display x y z>
/csmhealthcare queue next|status <x y z>
/csmhealthcare queue set <x y z> <number>
/csmhealthcare queue prune
/csmhealthcare codeblue link|unlink <button x y z> <annunciator x y z>
/csmhealthcare codeblue status|reset <x y z>
/csmhealthcare codeblue prune
```

Added by **CSM: Healthcare**, for wiring a hospital from a command or a generator. See
[Healthcare](../guides/healthcare.md#commands).

| Subcommand | What it does |
|---|---|
| `nursecall link` / `unlink` | Links a dome light or call device to a master panel, a call device to a dome light (its room), or a nurses' station counter with monitors to a master panel; `unlink` undoes one link |
| `nursecall status` | What a panel, dome light, device or station monitor is linked to, and which are calling |
| `nursecall prune` | Drops every link to a block that is gone (loaded chunks only) |
| `curtain fill` | Hangs the cubicle curtain under a whole track run: `drop` is how many blocks it hangs (1 to 15), `auto` down to a block above the floor; pattern `mint` (default), `blue_check`, `beige` or `white` |
| `curtain open` / `close` | Opens or closes the curtain at a track or panel; opened, it bunches at the end nearest that position |
| `curtain pattern` / `clear` | Changes a curtain's cloth, or takes the curtain under a track run down |
| `boom fill` / `clear` | Fills the drop column above a ceiling-hung head (ICU pendant, surgical boom, trauma light) up to the ceiling, or takes it down |
| `unit fill` | Fills the free cells of a unit bigger than a block (the CT and MRI scanners) with its parts |
| `queue link` / `unlink` | Links a now-serving display to a check-in kiosk or queue call console |
| `queue next` / `set` / `status` / `prune` | Calls the next number, sets it, reports a queue, or drops queues and displays that are gone |
| `codeblue link` / `unlink` | A code blue button calls an annunciator |
| `codeblue status` / `reset` / `prune` | Reports a button's or annunciator's links, resets the code, or drops links to blocks that are gone |

## `/csmtransit`

```
/csmtransit helipad <x y z> <size> [plain|hospital] [north|east|south|west] [4T|6T|D12|D16] [4T|6T|D12|D16]
```

Added by **CSM: Transit**. Lays a square helipad `size` blocks across (odd, 5 to 15) centred on
`x z`, at height `y` (the layer above the deck): the H marking, the perimeter stripe from 7 up, and
from 9 up up to two mass and size boxes. `hospital` fills the H's square red; the direction is the
approach. A cell is laid only where it is free and the deck under it solid. See
[Helipads](../guides/transit.md#helipads).

## `/csmtree`

```
/csmtree plant <preset> <x,y,z[,heading][,seed]>;... [clear=pattern:height,...] [skip=pattern,...]
               [seed=n] [heading=h] [best=n] [trunkclear=h] [avoid=pattern:length[:both],...|sightlines]
               [dry] [cells]
/csmtree plantjson {...}
/csmtree presets
```

Added by **CSM: Parks & Greenery**. Plants up to 256 trees a call, keeping clearances over roads
and walks and sightlines in front of signals and signs, and ends its reply with a `CSMTREE` JSON
report for scripts. `presets` lists the tree ids. Every option is explained in
[Planting many trees](../guides/parks-and-greenery.md#planting-many-trees-csmtree).

## `/csmparks`

```
/csmparks planter fill <x1 y1 z1> <x2 y2 z2> <plant|mix> [seed]
/csmparks planter clear <x1 y1 z1> <x2 y2 z2>
```

Added by **CSM: Parks & Greenery**. `fill` plants every planter, raised bed, trough and flower pot
in the box with one plant (`csm:shrub_lavender`, `minecraft:red_flower:3`, ...) or a repeatable
`mix`; `clear` empties them. Nothing is dropped. At most 64 × 64 × 64 blocks a call. See
[Planting in planters](../guides/parks-and-greenery.md#planting-in-planters).

## `/csmzipline`

```
/csmzipline link <launch x y z> <landing x y z>
/csmzipline unlink <x y z>
/csmzipline lights <launch x y z> <on|off>
/csmzipline info <x y z>
```

Added by **CSM: Parks & Greenery**. `link` strings a line, with the same checks as the Zipline
Linker; `unlink` takes down the line either anchor is on; `lights` turns a line's lights on or off;
`info` says what an anchor is and where its line goes. Both anchors must be loaded. See
[Ziplines](../guides/parks-and-greenery.md#ziplines).
