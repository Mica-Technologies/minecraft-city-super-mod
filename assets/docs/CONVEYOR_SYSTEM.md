# Conveyor System

The Transit module's **Baggage & Conveyors** tab (`tabtransitconveyors`, `CsmTabTransitConveyors`):
belts that really carry items and living entities, the pieces that route, hold and sense what is
on them, and the baggage hall built from them. Java in
`modules/transit/src/main/java/com/micatechnologies/minecraft/csm/transit/conveyor/`; assets from
`dev-env-utils/scripts/gen_transit_conveyors.py` (the make-up carousel from
`gen_transit_airport.py`, which owns the carousel models); the buzzer from `gen_transit_sounds.py`.
Player guide: `docs/guides/conveyors.md`.

Escalators and moving walkways are a separate system, not in this tab.

## Design in one paragraph

An item on a belt stays a vanilla `EntityItem`. Nothing ticks per block: the belt block moves the
item from `onEntityCollision`, which vanilla calls every tick for an entity inside the block (an
item's gravity keeps `move()`, and so the collision check, running every tick even at rest). The
cost of a conveyor line is therefore per item on it, and an empty line costs nothing. The
movement itself is a pure function, `ConveyorMotion.step(item, grid, cell)`, of a `BeltItem` (a
position and a count) and a `ConveyorGrid` (what is at a cell), so it is tested without a world
and run identically on the client, which predicts motion instead of receiving it. Lines (cells
joined end to end) are found by `ConveyorLines` only when something changes, and they set every
cell's motion in its block state.

## The pieces

| Registry | `ConveyorType` | What it does |
|---|---|---|
| `conveyor_belt`, `_guarded`, `_overhead` | `BELT`, `BELT_GUARDED`, `BELT_OVERHEAD` | Straight, turning by itself into a corner when fed from one side (`ConveyorSides`) |
| `conveyor_end_stop` | `END_STOP` | Holds items at its end (`ConveyorCell.holds`) |
| `conveyor_head_roller`, `conveyor_tail_roller` (+ `_wide_`) | `HEAD_ROLLER`, `TAIL_ROLLER`, `WIDE_*` | The ends of a run, the belt wrapping its drum; behave as a belt (the head drops or feeds onward, the tail takes hoppers and belts) |
| `conveyor_feed_head`, `_makeup`, `_plain` | `FEED` | Tall guards for feeding a carousel, under a CLAIM sign, a MAKE-UP sign or none (separate blocks, so no belt pays for a sign property) |
| `conveyor_accumulation_zone` | `ACCUMULATION` | Zero-pressure zone: holds at its end while the cell ahead is occupied |
| `conveyor_incline`, `conveyor_decline` (+ `_wide_`) | `*_A` / `*_B` | Half a block of rise a cell; the B piece is hidden and placed by `ItemBlockConveyorRamp` |
| `conveyor_lift_up`, `conveyor_lift_down` | `LIFT_UP`, `LIFT_DOWN` | Vertical chase: items rise or fall in the middle of the cell, leave forward |
| `conveyor_wide_belt`, `_inside_corner`, `_outside_corner` | `WIDE_*` | Two-wide lanes: two cells side by side, their rails joining |
| `conveyor_gravity_rollers` | `GRAVITY_ROLLER` | No motor: runs whatever its line does; never stopped or reversed |
| `conveyor_drop_chute` | `CHUTE` | No motor: items fall through it and leave forward at the bottom |
| `conveyor_merge` | `MERGE` | Takes from both sides and behind |
| `conveyor_splitter` | `SPLITTER` | Round robin over ahead, left and right, skipping a blocked exit |
| `conveyor_diverter` | `DIVERTER` | Filter (item, ore name, mod; up to 9 entries) sends matches left or right, the rest straight |
| `conveyor_swing_diverter` | `SWING_DIVERTER` | A diverter whose arm swings out of its side housing (animated); fires by filter, or on every item while powered |
| `conveyor_popup_diverter` | `POPUP_DIVERTER` | The same, angled wheels popping up through the belt |
| `conveyor_right_angle_transfer` | `TRANSFER` | Items to go off stop in the middle, strips lift them, they leave at a right angle; by filter or redstone |
| `conveyor_tag_printer` | `TAG_PRINTER` | Prints its destination code on every item it carries (and on a bag in hand) |
| `conveyor_tag_reader` | `TAG_READER` | Sends items whose destination tag it lists off to its side; every item while powered |
| `conveyor_screening_machine` | `SCREENING` | A diverter whose filter lists suspect items: a match alarms, sounds and lights its comparator |
| `conveyor_makeup_carousel` | (`BlockBaggageCarousel`) | The claim carousel's model, run clockwise; items ride round it |
| `conveyor_photo_eye` | (`BlockConveyorPhotoEye`) | Redstone from what crosses the belt cell in front of it |
| `conveyor_status_panel` | (`BlockConveyorStatusPanel`) | The line's state, items a minute and total |
| `conveyor_estop`, `conveyor_pull_cord` | (`BlockConveyorEStop`) | Latching emergency stop |
| `conveyor_beacon`, `_buzzer`, `_beacon_buzzer` | (`BlockConveyorWarning`) | Start-up and items warnings |
| `baggage_*` (12) | (`BlockBagProp`) | Bags: a decorative block, and a bag-shaped item on a belt (`EntityBaggage`) |

## Geometry

Every model is drawn facing north, items running toward z = 0. A cell's surface is at 0.5 block
(`ConveyorCell.BELT`). An incline pair rises from 0.5 to 1.5 over two cells (26.6 degrees, one up
per two along).

Straight flat pieces are JSON boxes. Corners, slopes and end rollers are OBJs that
`conveyor_geometry.py` writes: one cross-section (`Section`: rail width and height, underside, deck)
swept along a quarter turn or the true slope. The flat boxes use the same numbers, so every piece
meets the next edge to edge, and the generator fails if an end is off the section (`check_turn`,
`check_slope`). A slope keeps the flat belts' depth, so its underside slopes as well.

- **One-wide corner** (`sides` = `corner_left` / `corner_right`): the belt turns about the cell's
  inner corner between a curved inside and outside rail, its middle on a radius of 0.5 block. It
  is 12 texels long, three slat pitches, so its slats meet the straight belts'.
- **Side feed into a line that also comes from behind** (`left`, `right`, `both`): the line stays
  straight; its rail turns out to meet the feeding belt's rails, and a steel plate carries the deck
  across.
- **Two-wide corner:** the inside corner is the same turn with a filler plate between its curve and
  the outer lane; the outside corner turns about its own inner corner, its slats closing to a
  point there. The lane that feeds the outside corner counts the inside corner as joined, so no rail
  crosses the turn.
- **Lifts and chutes** use `sides` for the cell's place in its shaft: `left` the bottom (a bed the
  feeding belt meets), `right` the top (a ledge, or the chute's open mouth), `both` a shaft of one.

`ConveyorMotion.step` hands an item into the next cell at `1 + EDGE` along, not exactly 1: going
west or north, an item exactly on the block line is still counted (`floor`) in the old cell and
would be routed twice.

## Ownership: who moves an item

An item touches up to four blocks' collision boxes. Only the cell at `floor(prevPos)` (where the
item started the tick) acts on it, so it is moved once a tick. The item's `lifespan` is held back
while it rides (`lifespan++`), so items do not despawn on a long line; they despawn normally once
off it. Vanilla saves an item's age as a short, so once a minute a riding item older than 12000
ticks has its age set back to 0 and its lifespan shortened to match (`ConveyorTransport.trimAge`);
otherwise a bag on a carousel for half an hour would come back from a restart with a negative age
and lie for most of an hour after it left the belt.

## Lines and motion

`ConveyorLines` floods a line (cells whose outputs and peers join, at most 4096) on a request: a
cell placed or broken, a power change at a cell, a mode change, an E-stop toggled. It reads each
voting cell's redstone mode (`ConveyorRedstoneMode`: STOP, ENABLE, REVERSE; cycled with redstone dust
in hand) and power, and `ConveyorRedstoneMode.demand` gives the line's motion (any STOP powered
stops it; ENABLE cells need one powered; any REVERSE powered reverses). A latched E-stop near the
line overrides that to STOPPED. `ConveyorStartSequence.decide` turns current and demanded motion into
an action: stopping is immediate; starting from rest with a warning device on the line waits the
device's warning time (4 s default) while it warns. The result is written to every driven cell's
meta (`facing | stopped << 2 | reversed << 3`), so motion survives a restart and costs nothing
to read.

**A line that only loaded is left as it was saved until all of it is there.** A stopped or reversed
cell, a warning device and a status panel ask for their line as they load (`requestOnLoad`). If the
flood meets an unloaded position beside the line, the lever that stops or reverses it may be there,
so the line is neither started nor turned round; it is looked at again when that position loads
(`ConveyorStartSequence.waitsForRest`, `WorldLines.waiting`). Stopping never waits, and a change of
power, a mode or a block still acts at once on the part that is loaded.

**A carousel runs one way** (`IConveyorBlock.reversible`), so on a reversed line it runs forward,
and it counts as agreeing with either direction (`ConveyorStartSequence.withOneWay`).

Pieces that do not vote (`IConveyorBlock.votes`): unpowered pieces (gravity rollers, chute), and
those whose redstone is their own (`ConveyorType.ownsRedstone`): accumulation zones, the gates
(swing-arm, pop-up, transfer) and the tag reader, which fire on it. Unpowered pieces are also not driven
(`drivenByLine`): their state never changes.

**Static reverse.** Sneak-click with an empty hand turns a piece round (facing flipped; a slope
piece becomes the matching piece of the opposite slope, so a hill turned piece by piece keeps its
shape). This is permanent; the redstone REVERSE mode reverses the whole line on top of it.

## Nothing solid may touch what a belt carries

`EntityItem.onUpdate` turns an item whose box is inside any collision box to no-clip and pushes it
out. From then on vanilla no longer reports it to the belt, so it falls through or climbs onto the
piece's roof, and is lost. Every collision box (`ConveyorCollision`) and every step
(`ConveyorMotion`) keeps a bag's 0.45 x 0.27 box clear, on every tick:

- A slope's steps lie `STEP_CLEARANCE` under it, and an item rides at the highest point of the
  surface under its whole box (`ConveyorCell.rideAt`), so it is still tipped up as it leaves a slope.
- An item waits, or goes into an inventory, when its front edge reaches the block ahead.
- An item going down a shaft crosses to the middle first, then starts down.
- A carousel carries at belt height, 0.4 px over its plates, so nothing drops as it leaves the feed.
  It draws items to the middle of its plates and round its corners, as a belt does
  (`ConveyorCell.carousel`).
- An item crossing between a slope's pieces must stay in the cell that moves it, so it rides a hair
  (`ConveyorCell.TOP`) under the cell above, and that hair is inside a full block under the slope.
  `ConveyorItemCollision` tells vanilla that an item a conveyor has hold of is inside nothing, so
  that block, a hopper over a slope, a lift's panel or a column by a carousel never throws it off.
  The query names no entity, so it answers only for a box of exactly an item's or a bag's size.
- An item off a belt's end rests its back on the belt; `ConveyorTransport.tipOff` keeps it going until
  it falls.
- A piece of carousel joined on all four sides turns items at the corner of an island
  (`BlockBaggageCarousel.innerExitFor`), so both bands of a loop two wide go round.
- Before a line starts it reads the blocks round its cells for latched emergency stops
  (`ConveyorLines.findDevices`): the list of loaded ones is an aid, not what safety rests on.
- What a hopper or dropper puts on a belt is set down `LANDING` in from the edge, clear of the block
  that put it there, and above a slope's steps (`landingHeight`).
- The screening machine is solid only at the belt and from 24/16 up, since it sends items out
  through its sides.
- Someone on foot stands under a slope's upper piece as they reach it, so that piece carries feet
  a little below its own cell (`ConveyorTransport.standsOn`).

`ConveyorCollisionTest` rides both sizes over the real boxes. Add a case there for any new piece
with something solid above its belt.

A turn is a quarter circle of radius 0.5 about the cell's inner corner at belt speed
(`TURN_RADIUS`), the middle of the drawn curve. Bags are drawn at their full block size: a large
suitcase stands 14/16 on the belt, so what spans a belt starts at 24/16 (`OVER` in the generator).

## Item I/O and conservation

- `TileEntityConveyor` exposes an `IItemHandler` (one empty slot) on its top, back and sides:
  hoppers, droppers and pipes insert, and the stack is set down on the belt as an item if there is
  room. Nothing from below, so a hopper under a belt pulls items riding over it, as from any floor.
- At an exit into a block with an item handler, the item is inserted, and only as much as fits; the
  rest waits on the belt (`ConveyorGrid.insert` returns what it took).
- At an open end the item drops off; at a solid block it waits at the end.
- **A backed-up line queues back.** Items may overlap, so nothing stopped them gathering without
  end in the last cell of a blocked line. Once 8 are on a cell (`ConveyorMotion.MAX_ITEMS`) that is
  stopped, or where one has been kept waiting, the cell before holds its own and a hopper's insert
  is refused (`ConveyorMotion.isFull`). Items only passing through never fill a cell, so a busy
  line or a loop runs as before. A belt feeding a carousel holds while 8 ride the piece it feeds;
  a carousel's own pieces never refuse each other. A router waits with its item like any cell, so
  one blocked branch in the end holds up the line before it.
- Only the server inserts or routes. The client predicts motion and receives each router's choice in
  `ConveyorRoutePacket` (S2C), so a split or a divert is never guessed.
- Items are entities the whole time, so a chunk unload, a restart or breaking a belt leaves them
  exactly where they were, as any dropped item: no inventory inside the belt to lose or duplicate.
  The tests run a closed loop for 5000 ticks and a mixed line of every piece and count every item.

## Living entities

Players and mobs standing on a belt are pushed at belt speed along its direction, and up inclines
(`ConveyorTransport.pushLiving`); lifts do not carry them. The overhead and screening pieces carry
items only.

## Occupancy index (`ConveyorSensors`)

Photo-eyes and accumulation zones need to know what is in a cell without an entity search. Every
item step marks its cell (`mark`), and a step that crosses into a new cell counts an entry
(`entered`). Living entities mark the cell they stand in, on the server. A cell is occupied if it was
marked in the last tick. The index is a `HashMap<Long, Cell>` per `World` (client and server each
their own), pruned every 200 ticks and dropped with the world. Reads are two map lookups. It also
counts the items on each cell and whether one was kept waiting there (`count`), for the limit
above: last tick's count, plus what has come on since.

## Accumulation zones

`ConveyorAccumulation.holds(aheadOccupied, mode, powered)`, evaluated in `BlockConveyor.describe`
each time an item on the zone steps: a zone holds its item at its end while the cell ahead is
occupied, so a queue of zones holds one item a zone with gaps, nothing pressing on what is ahead,
and releases front first, a zone at a time. STOP mode powered holds the zone (hold all); ENABLE
powered releases it whatever is ahead (release all).

## Photo-eye

`TileEntityConveyorPhotoEye` ticks every 2 ticks on the server and reads the index for the cell in
front of it. The logic is `PhotoEyeLogic` (pure, tested):

- PULSE: a pulse (4 ticks on, 4 off) for each item that enters the cell, queued (64 at most) when
  several enter together, so a comparator or counter sees each one.
- STEADY: on while the beam is blocked.
- JAM: on once the beam has been blocked without a break for the jam time (1 to 30 s), until it
  clears.

Sneak-click with an empty hand cycles the mode; a click without sneaking adds a second to the jam
time (and selects JAM). Output: weak power 15 on every side but the belt cell it watches (a belt in STOP mode would
stop on its own eye and hold the item in the beam for good), with neighbours told only on a
change. The output is saved (`eo`), so an eye that was on when its chunk unloaded tells its
neighbours if the beam is clear when it loads. It is sent to clients only when an accumulation
zone stands beside the eye: a zone's power decides on both sides whether its item waits.
No beam is drawn. Wired to a belt it gives accumulation by redstone; wired to a warning device in an
items mode it lights or sounds it.

## Emergency stops

`TileEntityConveyorEStop` (not ticking) registers with `ConveyorLines` on load. A click toggles the
latch (saved), sets `latched` in the block state (the button drawn pushed in, the cord pulled down)
and asks the lines within a block of it to look again. While latched, every line with a cell within a
block of it is STOPPED and its warning devices warn continuously; on reset the line restarts
through its normal start-up warning, not at once.

## Warning beacons and buzzers

`TileEntityConveyorWarning` (ticks every 10 ticks, server only) attaches to the lines it is next to
(3 x 3 x 3). Modes: off, start-up, items, both, powered
(redstone alone: not its line's start, its items or an emergency stop); the buzzer can be turned off; start-up warning 1 to 10
seconds. Items mode warns while items are on the belt cells near it, or while the device is powered
(a photo-eye wired to it). It changes its block state's `lit` only on a change: the light is a
model swap and an animated texture with an emissive `_e` companion (listed in
`emissive/csm_transit.txt`), not a renderer, and nothing is sent each tick. Settings GUI id 84,
`ConveyorWarningPacket` (C2S, `mayEdit`, values clamped).

## Gates: swing-arm, pop-up and right-angle transfer

They route as a diverter does (`ConveyorRouter.Diverter`, the filter GUI), and also fire on
redstone: `BlockConveyor.describe` sets the diverter `forced` while the cell is powered, and a
forced diverter sends every item off to its side (if that side leads anywhere).

The right-angle transfer's cell has `ConveyorCell.transfer`: an item routed to a side is first
carried to the middle along the line, waits `ConveyorMotion.TRANSFER_TICKS` (10) there while the
strips lift it (`BeltItem.dwell`, saved on the entity as `csmConvDwell`, cleared when it leaves),
and only then leaves at a right angle. Items going straight pass without stopping.

**Animation, and why this way.** The moving part (the arm, the wheels, the strips) is not in the
baked model: at rest the arm is tucked inside its side housing and the wheels and strips are under
the belt, so the baked model is the whole picture. `TileEntityConveyorGateRenderer` (bound to
`TileEntityConveyorGate`, used only by the three gates) draws the moving part while it fires, and
otherwise returns after one comparison, so an idle gate costs next to nothing a frame. The client
learns of a firing from the route packet the server already sends for each routed item, so firing
sends nothing extra. The alternative, a block state for "fired", would rebuild the chunk section
twice for every diverted item, which costs more on a busy sorter than a few boxes drawn for 16
ticks.

## Destination tags

`BagTags`: a code of 1 to 8 capitals, digits or dashes. A stack's destination is its NBT tag
`CsmBagTag`, else a code after a `#` in its custom name (`"Blue case #LAX"`, so an anvil tags a
bag too). `ConveyorItemKey.destination` carries it to the routers; tooltips show it
(`BagTagTooltip`).

- **Printer** (`TAG_PRINTER`): a belt that prints its code on every item it carries
  (`IConveyorBlock.onCarried`, server only, once: it skips an item already tagged with it), and
  on the stack in the hand of a player who right-clicks it.
- **Reader** (`TAG_READER`): a diverter whose `destinations` (up to 8) send matching items off.
- GUI 85 (`GuiConveyorTags`), `ConveyorTagPacket` (C2S): text bounded on the wire, `mayEdit` and
  the block checked, and only valid codes kept (`BagTags.parseList`).

## Line status panel

`TileEntityConveyorStatusPanel` registers with `ConveyorLines` as a device (it hears of the
E-stop and the start-up warning when its line is evaluated) and, once a second on the server,
samples the belt cell under (or beside) it through the occupancy index (`ConveyorLineStatus`,
pure): the state (E-stop first, then jammed, starting, reversed, running, stopped), the items a
minute through that cell (twelve five-second buckets) and the total. **Jammed** means the line
runs, the cell is occupied and no new item has arrived for 10 s: an item that is not moving (a
steady stream keeps the cell occupied but keeps arriving). It sends an update only when what it
shows changed, so at most once a second. `TileEntityConveyorStatusPanelRenderer` draws the three
lines within 24 blocks.

## Filters

`ConveyorFilter`: up to 9 entries, each an item (id + meta or any meta), an ore name, or a mod id.
GUI id 83 (`GuiConveyorFilter`), `ConveyorFilterPacket` (C2S): the server checks `mayEdit`, the tile
entity, the entry count and string lengths, that each item exists, and computes the ore names
itself.

## Bags

`BlockBagProp` is a decorative block with a facing. Its item, dropped or put on a belt, is replaced by
an `EntityBaggage` (an `EntityItem` subclass, CSM entity id 2, `csm:baggage`, through Forge's
`hasCustomEntity` / `createEntity`), which `RenderBaggage` draws as the bag's block model at full size,
turned to the way it is moving, instead of a small spinning item. It rides belts as any item.

## Cost

Per item on a belt, per tick: one `ConveyorMotion.step` (a few comparisons) and two occupancy-index
writes, on both sides. No packets, except a router's choice (one small packet per routed item). Per
line change: one flood. Per photo-eye: two map reads every 2 ticks. Per warning device: a small check
every 10 ticks. Models are multipart (frame, rails by `sides`, belt surface by motion), so a belt's 96
states share a handful of small baked models; the moving belt is an animated texture whose slats move
a texel a frame, which is the speed items are carried (`ConveyorMotion.SPEED`, a sixteenth a tick).

## Tests

`modules/transit/src/test/java/.../transit/conveyor/`: `ConveyorMotionTest` (motion, corners, ramps,
lifts, ends, inventories, the 5000-tick conservation loop, splitter and diverter),
`ConveyorLineLogicTest` (start sequence, redstone demand, filters), `ConveyorLogisticsTest` (a mixed
line flat, corner, incline, corner, decline into a bin delivering 20 items in order; the hill heights;
accumulation queueing, hold all and release all; the photo-eye's three modes and jam timing; E-stop
stopping and restarting through the warning; tag codes, the tag reader alone and sorting a line of
tagged bags; a powered gate firing; the transfer's stop in the middle and its straight pass; the
status panel's counts, state order and jam rule).
