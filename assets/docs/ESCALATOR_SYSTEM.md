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
   **redstone** (stops it, or reverses it), the **balustrade** (glass, brushed steel, panelled),
   the **steps** (aluminium, aluminium with yellow edges, black) and the **handrail** colour,
   which is also the comb plates' (black, red, blue). Its status line plans and checks the run
   against the client's world on every change.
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

**The run.** The two clicked blocks become the landings (`LANDING_LOW`, `LANDING_HIGH`), full
blocks flush with the floor they replace. Between them along the run: flat moving steps (`FLAT`,
also full blocks), at least `MIN_FLATS` = 2, split between the ends (the odd one at the foot),
and the incline, `rise * run` cells, the first one block above the lower floor and the last ending
flush with the upper floor's top. So an escalator rising H needs its landings
**2H + 3 to 2H + 9** blocks apart (`MAX_ESCALATOR_FLATS` = 8: past that, use a walkway), an
inclined walkway **5H + 3 to 64**, a level walkway **3 to 64**. Rises: escalator 1 to 12, ramp 1
to 3. The landings must line up along X or Z.

**The nosing line.** Each shape is described by N(u), the line through the step nosings (or a
pallet's surface), at u = 0 and 16 px: level cells 16, `STEP_0` 0 to 8, `STEP_1` 8 to 16, each
ramp phase a fifth of a block. Every part follows it: the skirt's top at N + 5 (`SKIRT`, a pixel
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
landings (`lo`, `hi`) and packed options (`op`, `EscalatorOptions.pack`, 12 bits), its shape
(`sh`), balustrade sides (`sd`), the replaced block and whether a module was spent on it (`pd`).
Never ticked; `getBakedModelKey` is the look, so a sync that changes nothing drawn rebuilds
nothing.

**Collision** (`CellGeometry.localBoxes`): a level cell is a full block. A sloped cell is eight
columns 2 px long, an incline's at N + 2 (half way between a tread's front and back) rising a
pixel a column, a ramp's on its surface, so a rider climbs it a pixel at a time with the game's
own step-up rather than a quarter-block jolt each tread. Each balustrade edge is a 2 px slab up
to the handrail's top, leaving a one-lane run a 12 px (0.75 block) lane for a 0.6 wide player.

**Breaking** any cell takes the whole run down (`EscalatorRuns.tearDown`): every loaded cell of
the run is replaced by the block it replaced or air, the broken one too when a player broke it
(`removedByPlayer`), and the run's Escalator Modules drop where it was broken. A run built in
creative cost nothing and drops nothing. A cell in a chunk that was not loaded at the time is
caught by its own **random tick** (`EscalatorRuns.verify`), which takes it down when it finds
its run incomplete. Pick-block gives the planner.

**Redstone.** `getBlockConnectsRedstone` (AbstractBlock's `canConnectRedstone`) is true, so dust points into a cell. A neighbour change on
any cell schedules one update on the run's first landing (`POWER_DELAY` = 2 ticks; the pending
tick set dedupes a burst), which plans the run, asks `isBlockPowered` of each loaded cell, and
sets every moving cell's `motion` from `RunMotion.of(options, powered)`: the set direction, or
with power stopped (the emergency stop) or reversed. The state change is flag 2: clients rebuild
the section, no neighbour is told, so it cannot loop.

## Movement

`EscalatorRideHandler`, on `LivingEvent.LivingUpdateEvent`, both sides. For a living entity whose
feet are on a cell (the block just below its feet, or within 0.3 below for one a pixel up off a
descending step):

- its **fall distance is cleared**, on both sides, so the pixel-high drops down a descending run
  never add up to damage at the bottom;
- if the cell is moving, `EscalatorMotion.push` is **added to its motion** before it moves, on the
  side that moves it: a player on its own client (`isUser()`; the server checks the move as for
  any player), everything else on the server. That is vanilla's split for who steers a vehicle.

**Speed** (`SPEED`): 0.025 blocks a tick along the run, 0.5 m/s, a real escalator's speed and a
little under a real moving walk's 0.65. Ground friction keeps `f = slipperiness x 0.91` a tick, so
the push is `SPEED x (1 - f)`, which settles at exactly `SPEED` (`EscalatorMotionTest`), reaches
95% in five ticks, and lets a rider stepping off coast a tick or two. **Why motion and not
position**: `LivingUpdateEvent` runs before the game takes the previous position for drawing, so
moving the entity there would show the belt's share as a jump every tick; motion goes through the
one ordinary move, which interpolates, collides, climbs the incline's pixel steps and adds the
rider's own walking: with the belt faster, against it slower, sneaking still carried (vanilla's
sneak edge guard allows a 1 px drop).

**Cost**: one block-state read a living entity a tick (two for one a few pixels into a block, as
on a ramp), nothing more off a run; no tile entity is read.

## Drawn by a baked model

`EscalatorCellModel` (Building client proxy, through `CsmBakedModelWrappers`) bakes every part
from the cell's look (`LOOK`, an unlisted property from the tile entity) and its state, with
`UnpackedBakedQuad`s in the cell's frame turned to the facing (`CellGeometry.point`): treads and
risers, the body and its stepped underside, skirts, balustrade panels, handrails, a landing's
floor plate, comb plate and newel. Cached by look, facing and motion (2,048 entries), dropped on
re-stitch. Glass balustrades draw in the translucent pass, everything else in the solid pass;
faces flush with the block's sides are listed under that side so a solid neighbour culls them.
No ambient occlusion: parts reach into the block above, where vanilla's occlusion samples the
wrong neighbours.

**The moving steps** are an animated texture, not a renderer. `tread_<finish>_moving` is eight
frames, each the still tread moved a pixel down v, held 2 and 3 ticks in turn: 8 px every 20
ticks, a block every 40, `SPEED` exactly, so a rider standing still keeps pace with the seams.
The model maps v along the direction of travel (on a riser, up), the other way round for a run
going backward, and a stopped run wears the still sprite. **Cost**: nothing a frame; a run is
chunk geometry like a stair, and the scroll is the atlas's ordinary animated-sprite upload for
three 16 px sprites, shared by every run in the world. The step solids themselves stay put and
only the grooves and seams travel, which reads as motion at any distance a rider looks from; a
special renderer moving real step solids would draw every cell every frame.

**Textures**: 10 new 16 px block sprites (three still treads, three moving, the landing plate,
the steel and panelled balustrades, the module's side) and the planner's icon; glass and the
skirt reuse Stairs & Railings' `glass` and `stainless`, the handrails vanilla's black, red and
blue concrete.

## Network

`EscalatorBuildPacket` (Building channel, appended): two positions and the packed options, fixed
size. On the server, on the main thread: `allowEdit`; a planner held whose first landing is the
one sent; `canPlayerReach` to either landing; options that unpack (any bit past the layout, or a
value past an enum, is refused); the plan and the full world check again with the server's
probe; and, outside creative, the modules carried.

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
