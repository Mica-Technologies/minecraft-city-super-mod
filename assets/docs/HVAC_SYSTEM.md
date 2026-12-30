# HVAC System

How the CSM: HVAC module heats and cools rooms: the thermal simulation every temperature comes
from, the controllers that drive the equipment, what the player sees, and why each piece is the
way it is. Everything lives in `modules/hvac/src/main/java/com/micatechnologies/minecraft/csm/hvac/`.

## The model in one paragraph

Rooms hold heat. Every enclosed air space the equipment touches is found by flood fill, split into
regions of about 8 x 4 x 8 blocks, and each region keeps a temperature that is saved with the
world. Once a second, on the server, each region loses heat to what it touches (the outdoors
through walls and openings, the ground, the room next door through a shared wall, and its
neighbouring regions through the open air between them) and gains what the equipment delivers.
Thermostats, the HUD and Core's `CsmEnvironment` all read that one stored number, so they cannot
disagree.

```
   C_r dT_r/dt = Q_r - SUM_i UA_ri (T_r - T_i)          (per region, stepped implicitly)

   thermostat display ──┐
   HUD (via packet) ────┼──>  region temperature  <── controllers deliver Q
   CsmEnvironment ──────┘
```

## Why it was rebuilt (2026-09)

The old engine computed `T(pos) = biome + SUM(offsets of the units running right now)`, with no
state. The moment a call ended, a room fell straight back toward the biome, so a -50°F store could
only swing between extremes. Four smoothing layers (vent residual decay, thermostat blend, HUD
EMA, a two-phase "ramp") were stacked on top to hide it, and they are what produced the swings.
The HUD recomputed its own number on the client from equipment state the client never had
(whether a linked heater was running was not synced), then smoothed it differently, so in a real
store it read 82-84°F beside a thermostat reading 68-70°F. Caps of 50°F + 25°F per unit, a 20%
ramp start and a 15°F vent contribution meant a -50°F biome could never be kept up with. All of
that is gone; see git history before 2026-09-23 for the old design.

## Classes

| Class | Role |
|---|---|
| `ThermalCellSource` | What the scanner needs to know about a cell: `AIR` (enclosed), `SKY`, `WALL`, `UNLOADED`, and a wall's material factor. Lets the scanner run on hand-built grids in unit tests |
| `HvacAirflow` | Which blocks air passes through, and the world implementation of `ThermalCellSource` |
| `ThermalScanner` | Flood fill of a space, its regions, and the envelope of each region |
| `ThermalSpace` | One space: per-region capacity, conductances, temperatures; the implicit step |
| `ThermalAnchor` | A device (or player) that keeps a space alive and reads it |
| `HvacThermalWorld` | One world's simulation: spaces, anchors, rescans, the once-a-second step, players' HUD readings; also the block-change listener |
| `HvacThermal` | Per-world registry, tick and unload events, Core's temperature provider |
| `HvacSystemControl` | The controllers: systems (primary + zones + units + vents) and standalone units |
| `HvacStatus` | Calling modes and status flags shared by control, tile entities and screens |
| `TileEntityHvacThermostatBase` | What both thermostats share: setpoints, vents, the reported status, the anchor |
| `TileEntityHvacThermostat` / `TileEntityHvacZoneThermostat` | Primary (units, zones, system mode) / zone (link to a primary) |
| `TileEntityHvacHeater` (+ `Cooler`, `RtuHeater`, `RtuCooler`, `ComboUnit`) | Units: capacity, power, output, standalone behaviour |
| `TileEntityHvacVentRelay` | Where a system's air enters a room |
| `HvacHudPacket` / `HvacHudOverlay` | Server-sent reading for the player's position, and the HUD that draws it |
| `HvacStatusText` | The status lines on both thermostat screens |
| `CommandHvac` | `/csmhvac` diagnostics and fast-forward |

No tile entity ticks. All control and physics runs in `HvacThermalWorld.tick()`, from the world
tick, once every 20 ticks.

## Lightweight mode

A server can run HVAC without simulating any room (`hvac` category of `csm.cfg`):

| Key | Values | Default |
|---|---|---|
| `lightweightMode` | `OFF` (always simulate), `ON` (never), `AUTO` | `AUTO` |
| `lightweightAutoDevices` | loaded devices in a dimension at which `AUTO` goes lightweight | 2000 |
| `maxRoomCells` | the largest space flooded as a room (1,000 to 262,144); see Large floors | 40000 |

While lightweight, nothing is flooded, stepped or coupled, and the block listener returns at once.
Anchors stay registered, a map entry each, so the devices are still read and controlled once a
second by `HvacSystemControl.runLightweight`:

- A thermostat reads what it is set to hold: the middle of its range on Auto, the low setpoint on
  Heat, the high on Cool, the outdoor temperature when it or its primary is off. Its flags carry
  `FLAG_LIGHTWEIGHT`, and the screen says "Holding setpoint" and "Simplified HVAC (server
  setting)".
- A system's powered units of the kind the outdoor temperature calls for (heaters below the
  primary's heat target, coolers above its cool target) run at a steady 30%. Standalone units do
  the same against their 70°F / 74°F. Nothing calls, so the redstone output never changes.
- The HUD and `CsmEnvironment` read, at a position under a roof within `HUD_RANGE` of a device, the
  nearest thermostat (a floor up or down counting as three blocks), else a standalone unit's
  target, else the biome.

The mode is read once a second, so `/csm reloadconfig` applies it without a restart. Going
lightweight drops every room; going back sets each thermostat's anchor to the temperature it was
showing, so its room starts at its setpoint, and every device finds its room again under the flood
budget. `AUTO` goes lightweight as soon as the count reaches the threshold and back only after five
minutes below three quarters of it, since going back floods every room again. `/csmhvac perf`
names the mode; `info`, `why` and `spaces` say there are no rooms; `settemp`, `rescan` and `ff`
refuse.

Why it exists (2026-10, the Alto server, 3 players, 11,195 devices in 5,072 rooms): the full
simulation cost 2.8 ms of a 20.8 ms mean tick when steady, all of it on two ticks a second (31 ms
of control and physics on tick 10, 20 ms of couplings on tick 5), which set the server's 95th
percentile tick of 45 ms. A player flying into a dense district flooded 2,700 rooms in 41 s at
15 ms a tick, with single ticks of 220 ms. Over 33 hours it had flooded 1.99 million rooms. The
same world in lightweight mode does one pass over the devices a second. In a dev world it cost
0.03 ms a tick against 1.0 ms simulated.

## Spaces

### Which blocks air passes through (`HvacAirflow.passesAir`)

This module may reference Core and vanilla only, yet rooms are built from every module's blocks,
so a block is judged by its shape and state, not its class:

- Air, replaceable blocks and blocks with no collision box pass air.
- A block with an `open` property set, or a `motion` of `open`/`moving`, passes air: vanilla and
  CSM doors, fence gates, trapdoors, the garage doors. The actual state is read, because a vanilla
  door's upper half never stores that it is open.
- Closed trapdoors, slabs and stairs block air (floors and roofs). Fences and walls pass it.
- A full cube blocks air. A box spanning the cell in two directions is a plane: a vertical plane
  (glass pane, closed door, glazing, wall finish) blocks; a horizontal one blocks only when
  thicker than a quarter block, so carpets, floor finishes and flush ceiling vents stay in the room.
- Everything else (furniture, lights, the thermostats themselves) passes air, so a table does not
  cut a room in two. The old engine used `material.isSolid()`, which did.

### Sky versus enclosed air

A passable cell is enclosed when something that blocks airflow lies anywhere above it in its
column. **Do not use Minecraft's sky or precipitation height for this**: both count a thermostat, a
lamp or a sign as a roof, so a thermostat on a post outdoors made itself a two-cell "room" and held
it at 66°F (found in the lab). A light-based test would count a glass roof as open sky. The
precipitation height only starts the downward search; each column's answer is cached for the life
of one `worldSource`, so a new source is made per scan.

### The scan (`ThermalScanner`)

- Six-connected flood through enclosed air from the anchor's cell. Sky cells are not part of the
  space; a face onto one is an **opening**, losing heat `OPENING_FACTOR` (40) times a wall face:
  an open door in a hard winter roughly doubles a small room's load.
- More than `hvac.maxRoomCells` (40,000 by default, a 50 x 50 x 16 hall; `ThermalScanner.maxCells()`)
  is `TOO_LARGE`: a cave system, the underside of a canopy. Not conditionable; reads the biome. A
  bigger open floor is split by zone boundaries, or the limit raised (see Large floors below).
- Reaching an unloaded chunk is `UNLOADED`: the space is not built until it can be seen whole.
- Each wall face is followed through the wall up to 3 cells: back into the same space is a
  partition (no loss); into other enclosed air records the far cell (coupled later to whatever
  space owns it, e.g. the flat next door, or half-way to outdoors if none does); into the open is
  an exterior wall, `U_FACE` x material factor / thickness; never out is ground, x0.3, to a ground
  temperature half-way between the air and 50°F soil. Material factors: glass/ice x2, wool/snow
  x0.35, wood x0.8.

### Regions

A space is split by a world-aligned grid of 8 x 4 x 8. Each region has its own temperature and
mixes with its neighbours through the open faces between them at `MIX_PER_FACE` (2.0 per face,
~750x a wall face, x3 when the lower region is the warmer: warm air rises). This is what lets the
four zones of one open-plan store hold different setpoints, a tall atrium stratify a little, and
the HUD change as you walk across a big room.

- A **compact** space (<= 2,000 cells, < 20 blocks across, < 8 high) is one region: an ordinary room
  is well mixed, and cutting it by an arbitrary grid made up a 7°F spread across a 10 x 10 room.
- A long hallway or tall stair hall is split even when small.
- In a split space, grid cells holding fewer than 64 of the space's cells (the slivers a wall or
  ceiling line leaves) join their largest neighbour.

### Numbers

| Constant | Value | Meaning |
|---|---|---|
| `U_FACE` | 0.0027 /s/°F | one face of one-block stone wall |
| capacity | 1 per air cell + 0.5 per envelope face | a 10 x 4 x 10 room: C = 580, UA = 0.97, time constant ~10 min |
| `MIX_PER_FACE` | 2.0 | air movement between regions of one space |
| cabinet heater/cooler | 300 /s | holds a ~14 x 14 room against -50°F; a 3-ton condensing unit |
| PTAC | 100 /s | heats and cools; about a ton, a third of a cabinet unit: one hotel room |
| rooftop unit | 1,200 /s | vents only |
| large rooftop unit | 3,000 /s | heats and cools, vents only; about 30 tons, two and a half rooftop units |
| vent | 250 /s max | per vent |

Chosen with the user (2026-09-23): an unheated 10 x 10 x 4 room loses most of its heat to a -50°F
winter in about 10 minutes; a properly sized system warms it from freezing in 4-5.

## Large floors (#305)

A modern open-plan floor outgrows the room limit: the Alto tower's floors are about 90,000 cells
(104 x 114, 7-8 clear) and its sky lounge 200,000. Builders had been adding full-height glass walls
just to bring each part under it. Three things fix it, cheapest first:

- **Zone boundaries** (`hvac_zone_boundary`, `BlockHvacZoneBoundary`). A slim strip hung under
  the ceiling. To the room finder its whole column, from the floor up to the ceiling it hangs
  under, is the edge of a room; to a player it is nothing to walk into (no collision, passes
  air). A line of them from wall to wall splits a floor into rooms each under the limit, and each
  is rescanned on its own when a block in it changes. Across the line heat flows at
  `ThermalScanner.BOUNDARY_UA` (1.0 a face, half the mixing rate inside a room), so the rooms
  even out in minutes where nothing pushes them apart. Measured in a 44,800-cell hall split
  down the middle (21,840 and 22,399 cells), the west room set to 90°F beside the east at 68°F
  read 82.9 and 73.1°F after 30 s and 75.4 and 75.2°F after 150 s, a cooler running in each.
  - How it works: the markers' tile entities keep a per-world index of marker columns
    (`HvacZoneBoundaries`), filled as chunks load as the anchors are, so a room with no marker
    near it pays one map lookup a column. The cell source classifies enclosed air sharing its
    column's run of air with a marker as a `WALL` of `BOUNDARY_FACTOR`, and the scanner follows a
    face onto one across the boundary (`classifyBoundaryFace`): air of the same room (a line that
    stops short of a wall) is a partition, another room is coupled at `BOUNDARY_UA`, the sky is
    an opening, and a real wall or the ground behind the boundary takes nothing.
  - Air beyond a boundary that no room owns yet is taken as the room's own temperature rather
    than half-way to outdoors, which at an open-air coupling would pin the room to the weather.
  - Placing or breaking a marker changes no cell to the airflow rule, so the block listener's
    "same to the scanner" shortcut makes an exception for it.
  - The boundary's own cells belong to no room; a player standing on the line reads the room
    beside them.
- **The limit as a server setting** (`hvac.maxRoomCells`, 1,000 to 262,144). A room is flooded
  again whenever a block in it changes, at about 10 ms per 40,000 cells, so raising it makes
  every change in a large room cost more; zone boundaries are the better answer on a busy
  server. Raising it with `/csm reloadconfig` lets a room that was too large be found on its next
  look (within 30 s): a remembered too-large flood keeps the limit it passed, and is forgotten once
  the limit is above that.
- **Zones without walls or ducts.** In a system with no vents, each unit's region now follows the
  system's thermostat (primary or zone) nearest the unit in the same room
  (`HvacSystemControl.nearestZone`), so one big room holds a zone per thermostat, each over its own
  units. With vents nothing changes: a region follows the zone whose vents blow into it, as before.

**CRAC and CRAH units** (`hvac_crac_downflow`, `hvac_crac_upflow`, `hvac_crah`; `BlockHvacCrac`,
`TileEntityHvacCrac`) for data halls: floor-standing cabinets drawn and collided two blocks tall
from one block, as the fare vending machine is, 900 /s of cooling each (three cabinet coolers).
Like a cabinet unit they cool the room they stand in with no vents (holding 74°F standalone, or a
system's setpoint when linked) or feed a system's vents. Downflow, upflow and the chilled-water
CRAH differ only in looks (`gen_hvac_data_hall.py`). A cabinet narrower than its cell passes air,
so the unit's own cell is in the room.

## Lifecycle: anchors, rescans, unloads

- Thermostats, units and **linked** vents register as anchors on `onLoad` and unregister on
  `onChunkUnload`/`invalidate`. An unlinked, decorative vent costs nothing. A vent linked (or
  unlinked) by writing its data in place -- `/setblock` with a data tag, `/blockdata` -- registers
  (or unregisters) from `readNBT`, since `onLoad` has already run: it used to join only when its
  chunk next loaded (issue #243).
- **Anchors are owned, and audited after a load (#353).**
  - Each anchor remembers the tile entity that registered it last, and only that instance's
    unload or invalidation removes it. Before, an old instance unloading a tick late after a chunk
    reloaded within one tick took the new instance's anchor with it.
  - Thermostats and units also re-register from `readNBT` when written in place, as vents do.
  - On the live server some thermostats still came back from every reload without an anchor.
    So `HvacThermal` queues each chunk that loads, and `HvacThermalWorld.runChunkAudits` walks
    its HVAC tile entities (`IHvacAnchorDevice`) one tick later and again 40 ticks later,
    re-registering any that are live but not their anchor's owner.
  - Each repair is logged ("HVAC re-registered N device(s) a chunk load left without an
    anchor"), so the log names the devices that lose their load registration. Those lines are
    the lead to the cause, which was not reproduced in a test world.
- **A thermostat's links survive a build by command** (2026-11). Each step resolves a primary's
  units, zones, vents and exhaust fans (`HvacSystemControl.resolveLinks`): a link to an unloaded
  place is a member the system waits for; a link to a loaded place holding **nothing** is kept and
  skipped, without holding the system back; only a link to a place holding some *other* tile
  entity is dropped (and the owner marked dirty). Before, every link to a loaded place without the
  right tile entity was dropped on the first step. A build that wrote the thermostat's `lU`/`lV`/
  `lZ` first and placed the units, zones or vents after (by `/setblock`, MCMCP, or as their chunks
  loaded in) lost those links at once, so the thermostat read `tU 0`/`pU 0` and no vents; the
  shortened lists were then saved with the thermostat's next change, while a chunk reload before
  that brought the links back from the save, which is why it looked like a load-order problem. A
  unit broken and placed again at the same spot now rejoins its system on its own.
  `HvacLinkResolutionTest` holds it.
- An anchor without a space tries its own cell, then its six neighbours (a full-block heater sits
  beside its room). A failure is retried 5 s later if open to the sky, 30 s if too large.
- A too-large flood's cells are remembered, so neither a retry nor a neighbouring anchor floods it
  again, until something that could make the space smaller happens: a block change in a column of
  its cells or a column beside one (a block placed inside it, a roof over it removed so part of it
  sees the sky), or a chunk it lies in unloading. Nothing else can shrink it. It used to be
  forgotten after 30 s, just as its anchors came round to retry, so a hall too large to condition
  was flooded to 40,000 cells every 30 s for as long as it was loaded (about 10 ms each); now once.
  At most 16 floods and 640,000 cells are remembered, the least recently used forgotten first.
  Walling the 49,000-cell test hall in two made both halves rooms within 25 s, as before.
- A failure because the room reaches an **unloaded chunk** is not retried on a timer. The anchor
  remembers the chunks it stopped at and waits, checking once a step, until one of them loads or a
  block inside the cells it flooded changes; anything else would fail the same way. The flood is
  kept while anyone waits on it, and another anchor whose cell is in it shares its answer instead
  of flooding the same room again. Before 2026-10 every anchor in such a room flooded it every
  2 s, all on the same tick, for as long as the chunk stayed unloaded: a building cut by a
  player's view distance was rescanned continuously (in a test city, 4,320 floods of 1.3 million
  cells a minute for one tower at the edge of view, with nothing changing).
- New rooms are flooded for at most 4 ms a tick (`ATTACH_BUDGET_NANOS`); anchors left over are
  picked up on the following ticks, between steps as well as on them. When a building's chunks
  load, all its anchors come due together, and four 24-floor towers arriving at once were one
  235 ms tick; spread out, the worst HVAC step is 17-21 ms. Past the budget the anchors left get one
  map lookup each: one whose own cell is in a room already found joins it, the rest wait. The
  `/csmhvac` commands run their work at once.
- A player standing in a room that reaches an unloaded chunk floods it once; it is kept among the
  same unloaded floods until that chunk loads or the room changes.
- **The per-second work is spread over the second** (#256): rescans run on its tick 0, the rolling
  coupling refresh on tick 5, control and physics on tick 10 and the players' HUD on tick 15, with
  new rooms flooded on any tick that has a backlog. They used to run together on one tick, which
  at district scale (1,357 spaces, 3,196 anchors on the live server) was 6.2 ms every twentieth
  tick, a regular p95 spike. A room is coupled and settled in the tick it is built, while there
  are few of them; left for the step, a district loading settled hundreds on one tick, each by some
  two hundred passes over its regions. Its neighbours' couplings, made stale by it, wait for the
  step, so rooms arriving one a tick do not resolve the rooms around them over and over. `perf`
  reports the worst single tick of each part, so a spike in the worst tick can be put down to
  one part. Measured in a 289-room test city, one sample each and noisy: steady state 2.0 ms worst
  tick before and after (the step alone dominates at that size); a world loading, 20-30 ms worst
  tick either way, which is one room's flood, work a time budget cannot split.
- An anchor waiting on an unloaded chunk costs a chunk lookup or two a retry (the `retries
  skipped` in `perf`): the 24,560 the live district counted over 4,036 s is six a second.
- A space with no anchors left is dropped.
- A player standing in enclosed air near HVAC that no device's space covers (a hallway, a
  storeroom) anchors a space of their own, started at its equilibrium, so the HUD there comes from
  the simulation too.
- A space with nothing to inherit starts at its equilibrium. Spaces that appear together (a new
  building's floors, which are coupled through their slabs) start at the outdoor temperature and
  settle together; each used to settle against its neighbours' untouched arrays, which read 0°F,
  and a new ten-storey tower started every floor at 4-9°F.
- `HvacThermalWorld` is an `IWorldEventListener`: a block **state** change on or beside a space's
  cells marks it dirty and it is rescanned a second later. A same-state update (a tile-entity
  sync) is ignored, and so is a change that leaves the cell the same to the scanner: it passed air
  before and after (or blocked it both times) and its wall material is unchanged. A lamp
  switching, a furnace lighting or a machine's state flipping beside a room changes nothing, and
  each used to cost a rescan of the whole room every second for as long as it kept flipping.
- At most four spaces are rescanned in a step, and 8,000 cells between them (`rescansThisStep`; the
  first is taken whatever its size), the longest waiting first; the rest wait a step or two. A space
  changed again as soon as each rescan is done waits twice as long before the next, from a second
  up to ten (`nextRescanDelay`), and a second again once it has been quiet; the space a rescan
  builds takes the wait over from the one it replaces. Every space is also rescanned every 5 minutes as a safety net, one a step and only when the
  step has room, so floors found together do not all come due on one tick. Rescanning the
  25,714-cell store takes 15-25 ms, a 2,600-cell office floor 4-5 ms.
- A rescan keeps each cell's temperature: new regions start from the cells they took over (from
  live spaces, or ones taken apart this step), so opening a door mixes two rooms and closing it
  leaves each as it was. A rescan that hits an unloaded chunk puts the old space back unchanged,
  and it is not rescanned again until one of the chunks it stopped at loads or a block on or beside
  it changes (it used to retry every 3 s).
- **Couplings** (which region of which space lies beyond each wall face) depend only on who owns the
  cells beyond a space's walls, and that changes only where a space appears, goes or is put back.
  Each of those stamps the 16-block cubes the space's cells lie in, and a space is resolved again
  only when a cube beyond its walls has a newer stamp (the stamps are cleared each time every space
  has been looked at, so they do not pile up as players travel); the outdoor temperature is refreshed for every
  space every 10 s, a tenth of them a step. Every space used to be resolved again whenever anything
  anywhere changed, and every 10 s regardless: about 14 ms for a city of 288 rooms, and every second
  once the 5-minute rescans came round (one a step past 300 spaces). Cubes rather than chunk columns,
  so rescanning one floor of a tower sends only the floors around it, not the whole tower, back to
  be resolved.

### Holding temperature while unloaded

Asked for explicitly: a room held at its setpoint must not need reheating because nobody was
nearby. Three rules make that true:

1. **Saved temperature.** Every anchor saves its region's temperature (thermostat `cT`, vent
   `sT`); a space found again seeds each region from the anchors in it, the rest from their mean.
2. **Waiting for chunks.** A scan that reaches an unloaded chunk does not build a partial space.
3. **Freezing.** Chunks do not unload all at once. In the lab, the west end of the store (with the
   primary thermostat) unloaded first, the rest kept simulating with no system running, cooled
   toward -49°F, and each thermostat saved whatever it had when its own chunk went: the store came
   back at 4-45°F. So a space is **frozen** (not stepped, nothing delivered) in any step where any
   chunk it lies in is unloaded, or any member of a system serving it (primary, zone, unit, vent)
   is unloaded. Verified: store at 71/71/69.5/66.7/66°F before leaving, 71.3/70.7/69.1/67.4/67.0 on
   return; the same after a save-and-quit.

## Control (`HvacSystemControl`)

### Model-based, modulating

The simulation knows exactly how fast every region is losing heat, so a region's need is computed,
not guessed:

```
need = lossAt(target) + C * (target - T) / TAU        TAU = 90 s
```

At the target the request equals the loss, so the room is held with no error and nothing to cycle;
away from it the gap closes smoothly. Because the request scales with the room's own capacity and
loss, the loop behaves the same in a 2 x 3 x 2 closet on a rooftop unit (1% output) and in a
25,000-cell store on eight. The step is implicit, so nothing can ring. Equipment output modulates
0-100%.

Targets: heating holds the low setpoint + 1°F, cooling the high setpoint - 1°F (so the display
reads inside the range); nothing runs in between.

### What is regulated

- **Ducted systems** (any vent linked anywhere in the system): every region a zone's vents blow
  into is held at that zone's setpoints. A zone serving five offices from a hallway thermostat
  keeps all five right. A region two zones blow into follows the zone whose thermostat is in that
  room. Equipment capacity is pooled and shared in proportion to requests; each vent is capped at
  250/s.
- **Vent throw.** 40% of a vent's air stays in its own region, 60% is thrown down the column below
  it (up to three regions, twelve blocks), as a ceiling diffuser's jet reaches the floor. Without it
  a 20-tall atrium sat 16°F colder at the floor than under the roof.
- **Trim.** Where a zone's vents share a room with its thermostat, a slow integrator raises (or
  lowers) the vent regions' target until the thermostat itself reads the setpoint, up to 20°F. It
  only integrates once those regions have reached the target they are being given (anti-windup);
  integrating during warm-up overshot the store's zone 1 to 73°F.
- **No vents at all:** each unit delivers into its own region. Rooftop units then deliver nothing
  (flag "Rooftop units need vents").
- **Standalone** (unlinked, powered) units hold their own room: heaters at 70°F, coolers at 74°F,
  like a space heater or window unit (decided with the user). A combination unit (below) heats
  below 70°F and cools above 74°F, and does nothing between, as a PTAC on its own thermostat does.

### One mode at a time

A system with heaters and coolers heats or cools, never both. It reverses only after a minute with
nothing to do in its current mode, or when the other mode has out-demanded it for five minutes
without a break (`otherModeSince`). Zones wanting the opposite show "Waiting". The last mode it ran
in is saved, and both waits start again when the thermostat loads, so a reload does not let it
reverse at once.

**Combination units** (`TileEntityHvacComboUnit`: the PTAC and the large packaged rooftop units)
both heat and cool, never at once, as a real packaged unit with a cooling section and a gas heat
section does. `IHvacUnit.canHeat()` and `canCool()` say which ways a unit goes, and the controllers
ask those, never `isCoolingUnit()` (which now means "cooling only"): a combination unit counts
towards a system's heating capacity and its cooling capacity (`HvacSystemControl.Equipment`), runs
in whichever mode the system has chosen (`runsIn`), and standalone serves whichever its room needs
(`standaloneDelivery`). A system can mix them freely with heaters and coolers: a cooler and a PTAC
heat on the PTAC alone and cool on both. In lightweight mode a standalone combination unit runs
when the weather is below 70°F or above 74°F, and the HUD reads its room at the weather clamped to
that range. `HvacComboUnitTest` holds all of it.

### The switch: Auto, Heat, Cool, Off

Every thermostat has a switch, as a real one does, on its screen's Mode button (`sw`, absent on
older thermostats, which is Auto). Auto holds the range as before. Heat and Cool ask only that way:
a room past the other end of the range drifts, as it would with that switch on a real system. Off
asks nothing. A primary's switch governs its whole system, a zone's only the rooms its vents blow
into (a room two zones blow into follows the zone it belongs to, as above). The wall display
shows `Heat: 68°F`, `Cool: 80°F` or `System Off` in place of the range; a zone under a primary
that is off says so.

**Off is idle, not just no heat.** A system whose primary is off does no control work at all: its
units are set to zero and its thermostats told they are off, and the rooms it serves sleep
(`ThermalSpace.idle`): frozen as an unloaded room is, so their temperatures hold, and not
rescanned, so a block change while they sleep leaves them dirty and they are rescanned once the
system is switched back on. A room something else is working in stays awake (another system, a
space heater), so switching one system off never stops another from heating a room they share.

### What the thermostats report

`applyControl` sets the display temperature (the region's; the saved value while the room loads;
the biome's outdoors), calling mode (drives the redstone output, 15 when calling), output %
(primary: equipment; zone: its vents' share), `HvacStatus` flags, and on the primary the capacity
as a percentage of the served rooms' load at the setpoint. Output is kept to the nearest 5% (never 0
while running) and capacity rounded down to 5%, so 99% never reads as enough: a system following
the weather otherwise synced its thermostat every second. Clients are sent how many devices are
linked (`nV`, `nZ`), not the lists. Flags: not enclosed, too large, room
still loading, finding its room, no power, at full capacity, no vents, no vent in this room,
rooftop units need vents, waiting, not linked to a primary. `HvacStatusText` turns them into the
screen's lines.

**Not enclosed is a finding, not a default** (#280). An anchor's `status` stays `OK` until an
attach fails, so an anchor that has not been looked at yet (or waits behind the per-tick flood
budget) has no space and an `OK` status. `spaceFlags` reports that as *finding its room*
(`FLAG_FINDING_ROOM`); only an attach that actually found no enclosed air at the device or beside
it reports *not enclosed*. Before, every unattached anchor that was not too large or waiting for a
chunk read as not enclosed, and a finished building whose chunks had only just loaded looked as
if it leaked: two agents spent an hour hunting a hole that was not there.

## What the player sees

- **HUD.** `HvacThermalWorld` sends each player near HVAC (24 blocks) or inside a known space
  their region's temperature about once a second (`HvacHudPacket`, only when it changes by 0.1°F or
  every 5 s). The overlay draws it as received and hides after 8 s without one. It computes
  nothing. In the lab, HUD and thermostat read the same number in every zone of the store.
- **Thermostat screen (TESR)** shows the synced display temperature, synced whenever its rounded
  value changes.
- **`CsmEnvironment.getTemperatureAt`** (Core, used by the technology module's computer screens):
  the simulation on the server; on the client, the HUD's last reading when the position is within
  8 blocks of where it was taken, else the biome.

## Core's biome baseline (`CsmEnvironment`)

`tempF = biomeTemp(pos) * 90 - 4`, worked out at the position asked for, with no cache. Biomes are
stored per column and the temperature falls with height above y 64 (about 0.15°F a block), so a
thermostat at the top of a tower reads colder than one in the street of the same chunk.

## Testing

### `/csmhvac` (permission level 2)

| Command | Does |
|---|---|
| `info [x y z]` | the room at your feet: cells, regions, openings, anchors, outdoor/mean/here, capacity, UA, loss, delivered, region range. With no room there, why not, from the device's anchor: not scanned yet (next look, or waiting behind the flood budget), waiting for chunks (each named, loaded or not), not enclosed (the open-sky cell beside it, or buried in a wall), too large; or that no device is there to find a room |
| `why [x y z]` | `info`, plus what the room finder sees there: the kind (AIR, SKY, WALL, UNLOADED) of the cell and the six beside it, and where the column's roof is |
| `spaces [page]` | every room in the dimension, 15 a page |
| `settemp <F>` | sets your room's every region (start a test from cold or hot) |
| `ff <seconds>` | runs that much simulated time now (an hour of the whole lab: ~0.2 s); stops after 10 s of real time and says how far it got |
| `rescan` | rescans your room now and reports the time and the room it became; says so if the room is asleep or reaches an unloaded chunk, when nothing is measured |
| `perf [reset]` | what the simulation has cost since the counters were reset: ms a second and a tick, by part (rescan, attach, couplings, control and physics, players), the worst tick of each part, rescans on a change and periodic, spaces whose couplings were resolved, floods and their cells, block changes seen and those that changed a room, anchors waiting for a chunk to load and the retries that saved |

What it costs (issue #246, a ten-storey tower of 2,600-cell floors, each with a thermostat, a
heater and eight vents): idle, 0.6-0.8 ms a step, 0.03-0.04 ms a tick; a lamp toggled beside every
floor each second, the same (398 block changes seen, none changed a room). Before the listener
ignored such changes, that lamp cost a rescan of every floor every second. A block appearing and
vanishing inside every room each second, which does change them, is the load the per-step cap
spreads out: 190 rescans in 40 s, worst step 43 ms, before it; 160 rescans, worst step 27 ms, after
(0.5 ms a tick on average). `perf` on the server that reported the lag is how to find
what it is doing there.

At city scale (2026-10, a dev server: five 24-floor towers of three rooms a floor, each room a
thermostat, a heater and four vents; a 37,000-cell warehouse; a hall too large to condition; 289
rooms and 1,900 anchors in view), the cost was not in the controllers or the physics but in three
things that grow with a city: rooms at the edge of view, rooms arriving with their chunks, and the
couplings resolved after every change. The method and the rest of the server tick are in
`PERFORMANCE_AND_SECURITY.md`, "The server tick at city scale":

| Scene | Before | After |
|---|---|---|
| A tower cut by the edge of view, nothing changing | 6.3 ms a step, 0.32 ms a tick; 4,320 floods a minute | 1.7 ms a step, 0.09 ms a tick; no floods |
| Arriving at four towers from far away | one 235 ms step | worst step 17-21 ms |
| Steady, every room more than 5 minutes old (one safety-net rescan a second) | 17.5 ms a step, 0.88 ms a tick | 4.2 ms a step, 0.21 ms a tick |
| Steady, no rescans due | 2.8 ms a step, 0.14 ms a tick | 1.6 ms a step, 0.08 ms a tick |

What is left of a step is the controllers and physics (about 1.2 ms for 289 rooms) and, once rooms
are old, the safety-net rescan and the couplings it touches. The worst tick in every scene, about
25 ms, is the world autosave, not HVAC. Not done, because measuring showed it would not pay: a
cache of cell kinds per scan (the world reads are about a fifth of a 37,000-cell rescan; the rest is
hash-set work on its cells), and stretching the 5-minute safety net (with the couplings fixed, one
rescan a second costs about 2.5 ms a second).

### The lab

`dev-env-utils/scripts/build_hvac_lab.py` builds twelve scenarios along +X in a superflat world
loaded in the dev client, linking and powering everything through saved data: a small room, a
closet on a rooftop unit, a 20-tall atrium, a 40-block hallway, an L-shaped room, two storeys with an
open stair, three flats sharing walls (middle unheated), an office of three zones off a hallway, a
replica of a real store (86 x 13 x 23, 8 rooftop units, a primary with no vents, four zones), open
door and window, a standalone unit, and a thermostat under the sky. It refuses to build unless the
server's world name contains "HVAC Lab". Worlds: a Cold Taiga superflat (~-49°F) and a Desert one
(~176°F), `--cooling` for the second; create them by copying a flat world's `level.dat` with
`generatorOptions` `3;minecraft:bedrock,3*minecraft:dirt,minecraft:grass;30;` (or `;2;`).

Results (2026-09-23), from -49°F and from 176°F: every scenario reaches its target in 5-10 minutes,
overshoots by under 1°F, and holds to 0.1°F with delivered = loss. Unit tests
(`ThermalModelTest`) cover the scanner on hand-built grids and the physics/control law.

## Linking

The `ItemHvacLinker` (`hvaclinker`) keeps one thermostat as the source, for each player and only in
the dimension it was picked in (`CsmLinkerSelection`, server side):

1. Click a primary thermostat to select it.
2. Click a heater/cooler to link it (primary only); any cell of a large rooftop unit will do.
3. Click a vent to link it to the selected thermostat (primary or zone); within 30 blocks, or 100
   with a rooftop unit in the system.
4. Click a zone thermostat with a primary selected to link it; with none selected, to select it.

Sneak+click unlinks: a vent clears its link, a zone its vents and primary, a primary everything.
The selected thermostat has to be loaded, and a new unit, fan or zone link is at most 512 blocks.

**One thermostat per device.** Every linked device keeps its owner (`IHvacLinkedDevice`: a vent's
link, a zone's primary, a unit's and fan's `oP`), and `HvacLinks` keeps the lists to it:

- Linking a device takes it off its previous owner's list. Before, two primaries that listed one
  zone or unit ran it in turn, undoing each other's work and syncing it twice every second.
- A list and an owner can still disagree: the previous thermostat was unloaded when the device was
  moved, or the world is older than the owners. Each step a thermostat leaves alone a device whose
  owner is another thermostat: it drops it if that one is loaded and lists it, waits if it is not
  loaded, and takes the device if the owner is gone or does not list it. A unit or fan saved
  without an owner gets one the first time its system runs.
- Clicking a vent or zone its thermostat already lists repairs the device's own link if that is
  missing. A listed vent without a link is not taken up by itself, since it may have been unlinked
  on purpose.
- Breaking a thermostat unlinks its loaded devices. Breaking a *device* leaves it listed, so one
  placed again at the same spot rejoins.
- A powered unit whose thermostat is unloaded is not a standalone unit: it and its room stay as
  they are until the thermostat loads.

## Block inventory

| Family | Registry names | Tile entity | Capacity |
|---|---|---|---|
| Cabinet heaters | `hvac_heater`, `_black`, `_silver` | `TileEntityHvacHeater` | 300 /s |
| Cabinet coolers | `hvac_cooler`, `_black`, `_silver` | `TileEntityHvacCooler` | 300 /s |
| Rooftop heaters | `hvac_rtu_heater`, `_black`, `_silver` | `TileEntityHvacRtuHeater` | 1,200 /s, vents only |
| Rooftop coolers | `hvac_rtu_cooler`, `_black`, `_silver` | `TileEntityHvacRtuCooler` | 1,200 /s, vents only |
| PTACs | `hvac_ptac` (off-white), `hvac_ptac_almond` | `TileEntityHvacPtac` (combination) | 100 /s, heat and cool |
| PTAC wall sleeve grille | `hvac_ptac_wall_grille` (decorative) | | |
| Large rooftop units | `hvac_rtu_large`, `_black`, `_silver` (3 x 2 x 5; cells `hvac_rtu_large_part`) | `TileEntityHvacPackagedRtu` (combination) | 3,000 /s, heat and cool, vents only |
| Data hall coolers | `hvac_crac_downflow`, `hvac_crac_upflow`, `hvac_crah` | `TileEntityHvacCrac` | 900 /s |
| Exhaust fans (#314) | `hvac_lab_exhaust_fan` (2 x 2, five tall; cells `hvac_exhaust_fan_part`), `hvac_upblast_exhaust_fan`, `hvac_mushroom_exhaust_fan` | `TileEntityHvacExhaustFan` | 10,000 / 2,500 / 1,200 CFM |
| Exhaust grille (#314) | `hvac_exhaust_grille` | `TileEntityHvacExhaustGrille` (a vent) | up to 500 CFM out |
| Zone boundary | `hvac_zone_boundary` | `TileEntityHvacZoneBoundary` (index only) | |
| Thermostats | `hvac_thermostat`, `hvac_zone_thermostat` | primary / zone | |
| Vents | `hvac_vent_relay` and 30 decorative (`art*`, `dfv*`, `lcv`, `mv*`, `pbf`, `pv`/`pvd`, `rv*`, `scv`, `sv*`/`svd*` via `BlockHvacVentFactory`) | `TileEntityHvacVentRelay` | 250 /s each |
| Linker | `hvaclinker` | | |

All `BlockHvacVentFactory` instances register under one tile-entity name; the duplicate-name
warnings at start-up are expected.

Units run on redstone or Forge Energy (1,000 FE buffer, 100 FE/t in, up to 10 FE/t at full output
drawn in proportion to output; redstone is free). `TileEntityHvacRtuCooler` extends
`TileEntityHvacCooler` so `instanceof` finds it as a cooler.

### What the units look like (2026-11)

Every unit is a baked OBJ from `dev-env-utils/scripts/gen_hvac_units.py` (no tile entity
renderer); see `assets/docs/agent-docs/hvac.md`. Finishes are a retexture of one material, so
each model is written once.

- **Cabinet heater and cooler**: one model, a residential condensing unit / heat pump (louvred
  coil guard on four sides between corner posts, the fan under a round wire guard in the top cap,
  a service panel with its badge and rating plate on the front-right corner, the line set and
  electrical whip low on the back, on a composite pad). Told apart only by name. Finishes:
  sandstone (the warm beige-grey of the standard cabinet, replacing the old blue and orange),
  black, silver. `BlockHvacUnit` is all of these and the rooftop units: they keep
  their six-way facing so old worlds load, but are placed only on the compass now, and one placed
  up or down before stands upright facing north (model and box).
- **Rooftop unit**: a packaged rooftop unit in the old footprint (2 1/8 x 2 x 3, drawn and
  collided from its one block as before, `ambient: false`): roof curb, base rail with lifting
  lugs, the outside air hood on the front, filter and economizer louvres, two access doors a
  side, the condenser coil round the back with two fans on top, the disconnect, the gas flue and
  riser.
- **Large rooftop unit** (`BlockHvacPackagedRtu`, a multi-block like the lab exhaust fan): the
  same unit 3 wide, 2 tall and 5 long with four fans. Every cell is a block that draws its own
  slice of the model, cut by the generator, so nothing is drawn outside its cell. The master is
  the middle of the front edge and the unit reaches back from the placer. Its parts
  (`BlockHvacPackagedRtuPart`) store the facing and finish; which cell a part is (`cell`, actual
  state only) is found from where its master is, so a part with no master draws nothing.
  `PackagedRtuTest` holds the footprint, the master search (units side by side too), the
  collision shares and the blockstate's cell-to-slice mapping. 372 part states.
  **A slice is open where it was cut, on purpose (#406).** `audit_model_closure.py` flags the
  upper middle slices (`rtu_large_x0_y1_z1..3`) at 100% from below: they are the unit's inside,
  the cells under them draw the rest. No slice is ever seen alone: the item
  (`ItemMultiCellUnit.placeBlockAt`) places the unit only when every cell is free,
  breaking a part breaks the master (`AbstractBlockUnitPart.removedByPlayer`, and
  `breakBlock` for a command or an explosion), and the master's `breakBlock` clears every part.
  (`CsmUnits.fillParts` skips a taken cell, which only matters for a master put down by command into an
  occupied footprint.) Capping the cut planes would draw a wall inside every unit. Judge the
  unit whole: the unsliced model measures under 1% open. Both rooftop units' roof curb draws its
  underside, so a unit on a slab, glass or a beam is not open below.
- **PTAC** (`BlockHvacPtac`): on the floor against the outside wall, back to the wall the placer
  faces: intake grille in front, discharge grille on top, the control door top right. The box is
  the model's (15.5 x 8.25 x 6.25 px), so the room's air passes its cell. It counts as plugged in:
  `TileEntityHvacPtac.hasPower()` is always true and it draws no energy, unless the server sets
  `ptacNeedsPower` (#466). **Wall sleeve grille**
  (`hvac_ptac_wall_grille`): the architectural louvre on the outside of the wall, at the
  height of a PTAC inside.

## Exhaust and room pressure (#314)

A lab building exhausts its wet labs through risers to high-plume fans on the roof, separate from
the supply side, and keeps each lab under negative pressure so air leaks in, not out. The module
had supply only; three things add the other half.

- **Exhaust grilles** (`hvac_exhaust_grille`, `BlockHvacExhaustGrille`): a lay-in egg-crate grille
  flush under the ceiling, the room end of an exhaust duct. Its tile entity extends the vent's, so
  it links to a thermostat (primary or zone) with the linker exactly as a vent does, sits in the
  thermostat's vent list (`lV`), anchors its room and saves its temperature the same way. Control
  sorts each zone's vent list once a step into supply vents and grilles by type; a grille delivers
  no heat and does not make the system ducted (a system with grilles and no supply vents still
  heats from its units' own rooms). Placed over a fume hood or biosafety cabinet it stands for the
  hood's exhaust connection; the Healthcare hoods themselves are not exhaust points (this module may
  not name them, and linking them would need their own tile entity data).
- **Exhaust fans** (`TileEntityHvacExhaustFan`): the high-plume lab fan (10,000 CFM), the kitchen
  upblast fan (2,500) and the toilet-exhaust mushroom fan (1,200), linked to a **primary**
  thermostat as a heater is (any cell of the lab fan will do) and powered the same way, by redstone
  or Forge Energy. A fan is not an anchor and does not tick: an unlinked one, decorative, costs
  nothing. A linked fan that is unloaded makes its system incomplete, which freezes its rooms as an
  unloaded unit does.
- **The book-keeping** (`HvacAirBalance`, `ThermalSpace.addSupply/addExhaust/finishAirflow`). While
  a system runs (not switched off), each supply vent supplies 300 CFM if any unit has power and its
  zone is not off; each grille in a room draws an equal share of the system's powered fans, at
  most 500 CFM, whatever the units are doing. Every space adds up what the systems put through it
  this step; after all systems have run, the totals become the space's `lastSupplyCfm` and
  `lastExhaustCfm`. A room drawing out more than 5% (and 25 CFM) beyond its supply is **negative**.

**What it costs in heat.** The vents' air is conditioned and already counted as delivered heat. The
air a negative room draws in to make up the shortfall is taken as outdoor air leaking in: a
conductance to the outdoors of the shortfall in blocks of air a second (CFM / 2,119), added to the
regions the grilles draw from in proportion to each one's draw, and so seen by the controller's
`lossAt` from the next step, the capacity percentage and `info`'s envelope UA. 500 CFM of
imbalance adds about a quarter to a 10 x 4 x 10 room's loss. Positive pressure costs nothing.
Supply air's own ventilation load is not modelled, as before.

**What it costs to run.** Nothing for a space no grille draws from: two float additions per vent a
step, and the per-region arrays (`exhaustRegionCfm`, `infiltrationUA`) stay null. A system with
grilles does one more pass over them and its fans a step. The vent lists are now sorted with one
tile entity lookup per vent a step, which replaced the lookup the served loop already made.
**Lightweight mode** does nothing with exhaust: no rooms, so no pressure; the fans and grilles cost
the map entry a grille anchor already did.

**What the player sees.** `/csmhvac info` (and `why`) prints, for a room with any air through it,
`air: supply 300 CFM, exhaust 500 CFM: negative pressure (-200 CFM); make-up air UA 0.09, 11/s`.
The thermostat screen adds "Room under negative pressure" (`FLAG_NEGATIVE_PRESSURE`, from the last
step's totals) and "Exhaust grilles, but no exhaust fan running" (`FLAG_NO_EXHAUST_FAN`).

### Placing them by command

| Block | Metadata | NBT |
|---|---|---|
| `hvac_lab_exhaust_fan` | facing, S 0, W 1, N 2, E 3 (the bypass hood's side). The master alone: when added it fills every free cell of its 2 x 2 x 5 footprint with parts, reaching +x and +z of the master when facing north (turned with the facing) | `energy` |
| `hvac_exhaust_fan_part` | never placed by hand: bits 0-1 the unit's facing, bits 2-3 the piece (0 nothing, 1 nozzle, 2 windband) | |
| `hvac_upblast_exhaust_fan`, `hvac_mushroom_exhaust_fan` | facing, as above | `energy` |
| `hvac_exhaust_grille` | 0 | the vent's: `{hasLink:1b,linkX:..,linkY:..,linkZ:..}` |
| `hvac_rtu_large` (and `_black`, `_silver`) | facing, as above (the air hood's side). The master alone: when added it fills every free cell of its 3 x 2 x 5 footprint with parts, one block either side of it and four behind it | `energy` |
| `hvac_rtu_large_part` | never placed by hand: bits 0-1 the unit's facing, bits 2-3 the finish (0 sandstone, 1 silver, 2 black) | |
| primary thermostat | | add the grille to `lV` and the fan to `lX`, `[{x:..,y:..,z:..}]` |

Both ends of a grille's link must be written (the grille's `link*` and the thermostat's `lV`), as
for a vent. A fan is linked by the thermostat's `lX` alone.

## Saved data

| Tile entity | Keys |
|---|---|
| both thermostats | `tLo`, `tHi` setpoints; `cT` region temperature; `cL`, `cM` calling; `bM` blocked mode; `eff` output %; `sF` flags; `cap` capacity % (-1 n/a); `pU`, `tU` units powered/total; `trH`, `trC` trims; `lV` vents; `sw` switch (0 Auto, 1 Heat, 2 Cool, 3 Off) |
| primary | `lU` units, `lZ` zones, `lX` exhaust fans (written only when there are any), `sM` system mode, `sA` last mode that was not idle (absent: `sM`) |
| zone | `hP`, `lP` primary |
| unit | `energy`, `out` output fraction, `oP` its thermostat's position as a long (absent: not linked, or not known yet) |
| vent, exhaust grille | `hasLink`, `linkX/Y/Z`, `sT` region temperature |
| exhaust fan | `energy`, `oP` as a unit's |

Update tags sent to clients carry `nV` and `nZ`, the numbers of vents and zones, in place of `lV`,
`lU`, `lZ` and `lX`; neither is saved.

Long-form keys from before the short-key change are still read. The retired ramp (`rT`/`rampTicks`)
and vent `contribution` are dropped on load.

## Known limitations

- A system's units far from the rooms it serves (a rooftop unit 100 blocks away) freeze those
  rooms while unloaded; a room whose system is incomplete neither heats nor cools until it loads.
- Two systems heating and cooling one room at once fight to an equilibrium between their
  setpoints, as real ones do.
- A vent that was unloaded when its thermostat was broken keeps its link (and its room alive) until
  it is relinked or unlinked.
- Fahrenheit only.

## Exposed ducts and pipes (decorative)

`BlockExposedDuct` (`gen_exposed_services.py`): round spiral duct 12 px across (galvanized,
black, white, charcoal), rectangular duct 12 x 8 (galvanized, black) and painted pipe 4 px across
(black, white, red, silver), for an open ceiling. **Decorative only**: no air moves through it,
and by `HvacAirflow`'s shape rule it passes air (it spans its cell in one direction at most), so
a duct across a room does not split it.

Stored: the `axis` a segment runs along (the wall face clicked, or the placer's look; straight up
or down when the placer looks steeply, never for the rectangular duct). Actual state, by the cable
trays' joining rule: along its axis a segment reaches any neighbour of its kind (any colour) and
out of an open end unless it also turns; sideways only to a neighbour whose own axis points at it,
so parallel runs do not mat together. `rod` hangs a level segment from a solid ceiling directly
above it, or from a threaded rod hanger (`BlockExposedServiceHanger`, `exposed_service_hanger`,
stacked under a ceiling to hang a run one or more blocks lower), with a strap round the duct
where the run is straight. 384 states a block.

**Reading the joins** (#314 asked why stacked axis-y segments placed by `/setblock ... 1` read
`up=false, down=false`): metadata holds only the axis, so the stored state always carries `false`
for every arm and `rod`; the joins exist only in the actual state, as for a vanilla fence. A
server read's `state` is the stored one; MCMCP's `actualState` (or F3) shows `up=true,
down=true` for a stacked riser, and the model is drawn from that. `ExhaustBlocksTest` holds the
rule for risers, level runs and a tee without a world.

The round sections are exact octagons, four rectangles two of them turned 45 degrees about the
run. The vanilla multipart draws an arm to every face reached (turned by y for the level sides, by
x for up and down), and the middle from the arms alone: a length along the one axis all the arms
share, or a fitting a little larger than the section where they span two axes.

