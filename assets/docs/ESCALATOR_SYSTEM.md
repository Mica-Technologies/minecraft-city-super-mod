# Escalators & Moving Walkways

The Building module's Escalators & Walkways tab (`tabescalators`, 2026-12): escalators, level
moving walkways (travelators) and inclined moving walkways, for malls, stations and airport
concourses. A run is never placed block by block: the **Escalator Planner** builds it whole
between two landings. The classes are in `buildingmaterials.escalators`; the assets and lang come
from `dev-env-utils/scripts/gen_escalators.py`.

## What is here

| Thing | Registry name | Class | Notes |
|---|---|---|---|
| Escalator Planner (item) | `escalator_planner` | `ItemEscalatorPlanner` | the tool; crafted (`recipes/escalator_planner.json`, Core, `forge:mod_loaded csm_building`) |
| Escalator Module | `escalator_module` | `BlockEscalatorModule` | a crate; what a run costs a cell in survival (Fabricator: 2 sheet metal, a fastener kit, a wiring harness, `EscalatorFabricatorRules`) |
| Escalator / Moving Walkway | `escalator_cell` | `BlockEscalatorCell` + `TileEntityEscalatorCell` | every block of every run; hidden tab, 16 states |

Why Building and not Transit: the brief puts them in malls as much as stations and airports, they
are building services like the doors and stairs, and Transit already requires Roads. A mall built
with Building alone gets them.

## Building one

1. Click the **first landing** with the planner (for an escalator or ramp, either landing: the
   lower one is always its foot). The server keeps it on the stack (`escFirst`), so two players
   planning at once do not cross; the client reads it back from the synced stack.
2. Click the **second landing**. That click is the client's: it opens `EscalatorPlannerGui` with
   both positions. Click the air later to open it again for the same pair; sneak-click to start
   over.
3. The screen picks the **type** (escalator, moving walkway, inclined walkway), the **width**
   (one person, one lane; two people, two lanes, the second to the right or the left), the
   **direction** (up or down; for a level walkway, toward the second landing or the first),
   **redstone** (stops it, or reverses it), the **slope** (escalators only: 1 in 2, or the steep
   1 in 1; the button is hidden for a walkway), the **speed** (slow, normal, fast, and express
   for walkways only), the **balustrade** (glass, brushed steel, panelled),
   the **steps** (aluminium, aluminium with yellow edges, black) and the **handrail** colour,
   which is also the comb plates' (black, red, blue). Its status line plans and checks the run
   against the client's world on every change. Changing the type drops a choice the new type
   cannot have (`EscalatorOptions.normalised`: a steep walkway back to 1 in 2, an express
   escalator to fast).
4. **Preview** outlines every cell green, the headroom above it faint blue and the block in the
   way red, for 30 s or until the planner is put away (`EscalatorPreview`, a few hundred lines in
   `RenderWorldLastEvent`, nothing while there is no preview).
5. **Build** sends `EscalatorBuildPacket`; the server checks everything again and builds.

## The geometry

`EscalatorPlanner.plan(first, second, options)` is world-free: the client's status line, the
server's build, and every later look at a run (redstone, teardown, the random-tick check) plan it
again from the same three values, which each cell's tile entity holds. Nothing keeps a list of
runs.

**The slope.** A real escalator climbs at 30 degrees, 1 up in 1.73. On the block grid that is
either an irregular run of cells (4 up in 7 is 29.7 degrees but needs seven different cell
shapes) or a clean ratio. CSM's escalator climbs **1 in 2** (26.6 degrees,
`ESCALATOR_RUN`): every incline cell is one of two shapes, `STEP_0` (treads at 4 and 8 px) and
`STEP_1` (12 and 16), each two steps 8 px deep and 4 px high, which is a real step's 400 by
200 mm, so the steps are to scale and only the angle is off. The inclined walkway climbs
**1 in 5** (11.3 degrees, `RAMP_RUN`), inside the 12 degrees EN 115 allows a moving walk, as five
smooth ramp phases `RAMP_0` to `RAMP_4` (3.2 px a cell).

**The steep escalator.** The owner asked for a 1 in 1 option beside the 1 in 2 (45 degrees,
steeper than the 35 degrees any real one is allowed, but compact). `STEEP_RUN` = 1: every
incline cell is the one shape `STEEP`, a block of rise over a block along, with **four** steps
4 px deep and 4 px high. Two 8 px steps would have been the obvious split, but a rider's feet
are held about half way up each tread (below), so an 8 px riser would sink them 4 px into the
front of a step and float them 4 px over its back; four 4 px steps keep the same 2 px either
way, and the same 4 px risers, as the approved 1 in 2. Its truss underside runs a block under
the nosing line (`CellShape.underside`), so it follows the 45 degree line into the empty block
below each cell rather than stepping down a block at a time; the 1 in 2 shapes keep their
underside on the block's floor. `STEEP` is the last `CellShape`, so no saved ordinal moved.

**The run.** The two clicked blocks become the landings (`LANDING_LOW`, `LANDING_HIGH`), full
blocks flush with the floor they replace. Between them along the run: flat moving steps (`FLAT`,
also full blocks), at least `MIN_FLATS` = 2, split between the ends (the odd one at the foot),
and the incline, `rise * run` cells, the first one block above the lower floor and the last ending
flush with the upper floor's top. So an escalator rising H needs its landings
**2H + 3 to 2H + 33** blocks apart (`MAX_ESCALATOR_FLATS` = 32: past that, use a walkway), a
steep escalator **H + 3 to H + 33**, an inclined walkway **5H + 3 to 256**, a level walkway
**3 to 256** (`MAX_LENGTH`). Rises: escalator 1 to 64, ramp 1 to 50 (`MAX_RAMP_RISE`, what fits in
the longest run). The landings must line up along X or Z.

**The nosing line.** Each shape is described by N(u), the line through the step nosings (or a
pallet's surface), at u = 0 and 16 px: level cells 16, `STEP_0` 0 to 8, `STEP_1` 8 to 16,
`STEEP` 0 to 16, each ramp phase a fifth of a block. Every part follows it: the skirt's top at N + 5 (`SKIRT`, a pixel
over the tallest tread), the balustrade panel to N + 14 and the handrail on top to N + 16 (0.94 m
over the nosings; codes ask 0.9 to 1.1). `EscalatorPlannerTest` checks N is continuous from
landing to landing for every rise and length.

**Headroom.** The two blocks above every cell must be clear (air or replaceable): a rider stands
at most a block up in its cell. The balustrade is drawn up into the block above the cell, which
stays air.

**The check.** `EscalatorPlanner.check(plan, probe)`: every cell loaded (never loaded to look),
editable by the player (`isBlockModifiable` and `canPlayerEdit`), a landing a plain full solid
block without a tile entity, every other cell clear or such a block, every headroom block clear.
A plain block a cell replaces is kept on its tile entity (`rb`, `rm`) and put back when the run
comes down.

## The cell

One block, `escalator_cell`, for every cell of every run. **Block state**: `facing` (the way the
run climbs, or runs from the first landing to the second) and `motion` (`RunMotion`: `forward`,
`backward`, `stopped`, and `static` for a landing), both in metadata, so the ride handler and the
model read no tile entity for them. **Tile entity** (`TileEntityEscalatorCell`): the run's two
landings (`lo`, `hi`, and as offsets from the cell `dl`, `dh`) and packed options (`op`, `EscalatorOptions.pack`, 15 bits: the three top bits, steep and speed, were added
after the first release and read as 1 in 2 at normal speed when clear, so older runs keep their
layout and pace), its shape
(`sh`), balustrade sides (`sd`), the replaced block and whether a module was spent on it (`pd`).
The offsets win when both are there, so a run copied with `/clone` or a world editor is a run of its
own; it used to name the original, and breaking the copy took the original down. A cell that does not
stand in the run it names (`inOwnRun`: a copy from before the offsets, or a turned one) acts on
nothing and is broken alone. Never ticked; `getBakedModelKey` is the look, so a sync that changes nothing drawn rebuilds
nothing.

**Collision** (`CellGeometry.boxesNear`): a level cell is a full block. A sloped cell is columns
along the nosing line N, each 1/8 px higher than the last (`COLUMN_RISE`), so a rider climbs and
descends in a straight line with the game's own step-up. Whole-pixel columns looked fine on paper
but bobbed the camera several times a second. The columns follow N itself, not the middle of the
treads: an entity stands on the highest thing under its box, its leading edge, which lifts it about
to the treads, and the slope then meets the flat steps at both ends without a hop. Only the columns
near the entity are made. Each balustrade edge is a 2 px slab up to the handrail's top, leaving a
one-lane run a 12 px (0.75 block) lane for a 0.6 wide player.

**Breaking** any cell takes the whole run down (`EscalatorRuns.tearDown`): every loaded cell of
the run is replaced by the block it replaced or air, the broken one too when a player broke it
(`removedByPlayer`), and the run's Escalator Modules drop where it was broken. A run built in
creative cost nothing and drops nothing. A cell in a chunk that was not loaded at the time is
caught by its own **random tick** (`EscalatorRuns.verify`), which takes it down when it finds
its run incomplete. Pick-block gives the planner.

**Long runs.** What a run costs must not grow faster than its length:

- A cell's tile entity holds two positions and packed options whatever the length, and it is drawn
  by the baked model, so a long run costs a client the same a cell as a short one.
- `EscalatorRuns.verify`, on every cell's random tick (which runs nothing else: vanilla's would run
  `updateTick`, the whole run's redstone, from every cell), looks only at the cells next to it
  (`EscalatorPlanner.neighbours`). It used to plan and read the whole run from every cell, which
  grew with the square of the length. A run with a cell missing always has a cell beside the gap.
- `MAX_LENGTH` is 256 because a run is built and changed only whole, and a server at view distance 10
  loads 160 blocks each way. So `EscalatorBuildPacket` takes a player in reach of any cell of the
  run, not only of a landing, and the planner reopens for the same landings from the middle.
- **Partly loaded.** `refreshMotion` acts at once on power at a loaded cell. With none, and part of
  the run not loaded, it leaves the run as it is, so an emergency stop out of sight is never
  forgotten. `verify` asks for another look from the first landing, and from any cell moving
  differently from its neighbour, which brings the run in step once it is loaded.
- The preview outlines every box in one draw.
- `EscalatorPreview.onHighlight` cancels the selection outline on cells (steps and balustrades
  alike) unless the player holds the planner or an `ItemTool`: the crosshair rests on a cell for
  most of a ride. Drawing only; clicks, picking and breaking are untouched.

**Changing a built run.** The planner used on any cell opens `EscalatorPlannerGui` on that run
(`EscalatorClientHooks.openSettings`), with the choices that would move cells
(`EscalatorOptions.sameLayout`: type, slope, lanes) disabled. `EscalatorChangePacket` names a cell
and the new options; the server checks the planner is held, reach and every cell's edit rights, and
`EscalatorRuns.change` rewrites the options of every cell in one tick or refuses. It must be all or
nothing: `sameRun` compares options, so a half-changed run would look broken to `verify` and come
down. That is why it refuses while any cell is unloaded. An empty hand on a cell shows a hint.

**Redstone.** `getBlockConnectsRedstone` (AbstractBlock's `canConnectRedstone`) is true, so dust points into a cell. A neighbour change on
any cell schedules one update on the run's first landing (`POWER_DELAY` = 2 ticks; the pending
tick set dedupes a burst), which plans the run, asks `isBlockPowered` of each loaded cell, and
sets every moving cell's `motion` from `RunMotion.of(options, powered)`: the set direction, or
with power stopped (the emergency stop) or reversed. The state change is flag 2: clients rebuild
the section, no neighbour is told, so it cannot loop.

## Movement

`EscalatorRideHandler`, on `LivingEvent.LivingUpdateEvent`, both sides. For a living entity whose
feet are on a cell (the block just below its feet, or within `reachDown`: 0.1 plus half its width,
since on the steep incline what holds it up is that much higher than the cell its middle is over):

- its **fall distance is cleared**, on both sides, so the small drops down a descending run
  never add up to damage at the bottom;
- on the ground, it is **held down** (`HOLD_DOWN`) before it moves, so walking down the steep incline
  follows the slope instead of dropping in small falls; a jump still jumps;
- a player standing still has the **walking sway** of the view faded out (`onPlayerTick`): the game
  sways it by ground speed, which a belt has too;
- if the cell is moving, `EscalatorMotion.push` is **added to its motion** before it moves, on the
  side that moves it: a player on its own client (`isUser()`; the server checks the move as for
  any player), everything else on the server. That is vanilla's split for who steers a vehicle.

**Speed** (`EscalatorOptions.Speed`, per run): slow 0.4 m/s (0.02 blocks a tick), normal
0.5 m/s (0.025, `SPEED`, a real escalator's), fast 0.65 m/s (0.0325, a real moving walk's) and
express 0.9 m/s (0.045) for level and inclined walkways only. `NORMAL` is ordinal 0, so a run
saved without a speed is normal; `Speed.ORDER` is the screen's order. Ground friction keeps
`f = slipperiness x 0.91` a tick, so the push is `v x (1 - f)`, which settles at exactly `v`
(`EscalatorMotionTest`, `EscalatorSteepAndSpeedTest`), reaches 95% in five ticks at every speed, and lets a rider stepping off coast a tick or two. **Why motion and not
position**: `LivingUpdateEvent` runs before the game takes the previous position for drawing, so
moving the entity there would show the belt's share as a jump every tick; motion goes through the
one ordinary move, which interpolates, collides, climbs the incline and adds the
rider's own walking: with the belt faster, against it slower, sneaking still carried (vanilla's
sneak edge guard allows a 1 px drop).

**Riding the inclines.** The push is horizontal on every slope; the climb is the game's own step-up
against the collision columns, the descent its ground contact. `EscalatorSteepAndSpeedTest` carries
a rider as wide as a player tick by tick up and down every kind of run at every speed it may have:
each tick moves it by the slope's own rate within one column, ends included, and always leaves the
cell under it within `reachDown`. A rider modelled as a point passed while real ones stuck at the
foot of the steep incline.

**Cost**: one block-state read a living entity a tick (two for one a few pixels into a block, as
on a ramp), nothing more off a run; a rider on a moving cell adds one tile-entity lookup for
its run's speed (the state's metadata is full: facing and motion).

## Drawn by a baked model

`EscalatorCellModel` (Building client proxy, through `CsmBakedModelWrappers`) bakes every part
from the cell's look (`LOOK`, an unlisted property from the tile entity) and its state, with
`UnpackedBakedQuad`s in the cell's frame turned to the facing (`CellGeometry.point`): treads and
risers, the body and its stepped underside, skirts, balustrade panels, handrails, a landing's
floor plate, comb plate and newel. Cached by look (shape, sides, finishes, speed), facing and motion (2,048 entries), dropped on
re-stitch. Glass balustrades draw in the translucent pass, everything else in the solid pass;
faces flush with the block's sides are listed under that side so a solid neighbour culls them.
No ambient occlusion: parts reach into the block above, where vanilla's occlusion samples the
wrong neighbours.

**The moving steps** are an animated texture, not a renderer. `tread_<finish>_moving<speed>` is
eight frames, each the still tread moved a pixel down v, one sprite a finish and speed
(suffix `Speed.spriteSuffix`: none for normal, `_slow`, `_fast`, `_express`), the look's speed
bits picking it. Each `.mcmeta` holds frame i from tick floor(i / v) over the fewest whole 8 px
periods that end on a whole tick, so every speed loops exactly: normal 2 and 3 ticks in turn
over 20, slow 25 ticks, fast 13 periods in 200, express 9 in 100. A rider standing still keeps
pace with the seams at every speed.
The model maps v along the direction of travel (on a riser, up), the other way round for a run
going backward, and a stopped run wears the still sprite. **Cost**: nothing a frame; a run is
chunk geometry like a stair, and the scroll is the atlas's ordinary animated-sprite upload for
twelve 16 px sprites, shared by every run in the world. The step solids themselves stay put and
only the grooves and seams travel, which reads as motion at any distance a rider looks from; a
special renderer moving real step solids would draw every cell every frame.

**Textures**: 19 new 16 px block sprites (three still treads, twelve moving, the landing plate,
the steel and panelled balustrades, the module's side) and the planner's icon; glass and the
skirt reuse Stairs & Railings' `glass` and `stainless`, the handrails vanilla's black, red and
blue concrete.

## Network

`EscalatorBuildPacket` (Building channel, appended): two positions and the packed options, fixed
size. On the server, on the main thread: `allowEdit`; a planner held whose first landing is the
one sent; `canPlayerReach` to any cell of the run; options that unpack (any bit past the layout, or a
value past an enum, is refused); the plan and the full world check again with the server's
probe; outside creative, the modules carried; and a Forge block place event for every cell, so a
claim mod can refuse the run ("protected") before anything is placed.

## The command

`/csmescalator check|build|set|remove|info` (`CommandEscalator`, #458) is the planner without a
player, for scripts. It has no logic of its own for where a run goes: `EscalatorPlanner.plan`, then
`EscalatorPlanner.problems` (the whole list `check` returns the first of), then
`EscalatorRuns.build(world, plan, 0)`. Its options are `EscalatorOptionText`, which reads and writes
`option=value` words, so `info`'s output goes back into `build`; `lane2` is printed as a compass side
because left and right depend on which way the run faces.

- **Chunks.** `LoadedChunks` loads the plan's chunks and those within two blocks of it
  (`refreshMotion` only starts a run whose redstone it can read whole), refuses ground never
  generated, and queues what it loaded for unloading again when the command ends.
- **`set` with another layout** checks the new plan against the world `without` the old run (each
  old cell read as the block it replaced), and only then calls `EscalatorRuns.rebuild`. A cell both
  runs have is rewritten, never broken, so what is attached to it stays; the rest of the old cells
  get their floor back. Modules paid for the old run count towards the new.
- **Replies are plain English**, since a dedicated server loads no module's lang file. A failure is
  a `CommandException`, so a command block or a script sees it.

## Traps

- **Plan from the stored landings, never from a cell.** Every cell knows its run only through
  `lo`, `hi` and `op`; anything that changes how `plan` lays a run out moves the cells of every
  run already built. Change the planner only with a migration.
- **`facing` is the climb, not the travel.** A down escalator is `facing` up the slope with
  `motion=backward`; the push and the texture both take the sign from `motion`.
- **`STEP_1` and `RAMP_4` end at the block's top**, so their far end shows under the run
  (`endsBlock`); every other phase's far end is hidden by the next cell.
- **Collision boxes reach 2 blocks up** (a `STEP_1` handrail): vanilla only looks one block below
  an entity for boxes, which is why nothing reaches higher.
