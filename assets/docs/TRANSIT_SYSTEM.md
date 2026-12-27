# The Transit Module

CSM: Transit (`csm_transit`, tree `modules/transit`, Java package `transit`) is the optional module
for public transit. Like every module it pins Core to its own exact version and registers nothing
itself. It also **requires Roads & Traffic** (`required-after:csm_roads`), because its bus stop
signs are road signs (below); like Text to Speech on Technology, that is the one other module it
may name. Its creative tab, **Transit** (`tabtransit`, `@CsmTab.Load(order = 27)`), is found by
Core's tab scan, and every block and item keeps the `csm:` namespace.

The module holds the working fare system, which it took over from Technology; the bus stops and
shelters; the bus station canopy kit; the bus station departure boards; the station and platform fit-out and the stations'
entrances and fare lines, made to complement the stations of RCMC, the author's train mod; and an
airport's terminal and airside pieces. A demo world with all of it laid out to walk round is built
by `dev-env-utils/scripts/build_transit_demo.py` (Demo world, below). What the module was left
without, and what it may grow into, is at the end of this page.

| Block or item | Registry name | Class |
|---|---|---|
| Fare Vending Machine | `csm:farevend` | `transit.fare.BlockFareVendingMachine` |
| Fare Gate | `csm:fare_gate` | `transit.fare.BlockFareGate` |
| Fare Gate (ADA, 2-Wide) | `csm:fare_gate_ada_2` | `transit.fare.BlockFareGateAda2` |
| Fare Gate (ADA, 3-Wide) | `csm:fare_gate_ada_3` | `transit.fare.BlockFareGateAda3` |
| Fare Ticket (item) | `csm:fareticket` | `transit.fare.ItemFareTicket` |
| Transit Card (item) | `csm:transitcard` | `transit.fare.ItemTransitCard` |
| Bus Stop Flag (CITYLINE, RIVERWAY, VERDANT, EMBERLINE) | `csm:bus_stop_flag_<agency>` | `transit.stop.BlockBusStopFlag` |
| Bus Stop Timetable Case | `csm:bus_stop_timetable_case` | Roads' `trafficsigns.BlockTrafficSign` |
| Bus Stop Route Map Case | `csm:bus_stop_route_map_case` | Roads' `trafficsigns.BlockTrafficSign` |
| Bus Arrival Display | `csm:bus_stop_arrival_display` | `transit.stop.BlockBusArrivalDisplay` |
| Bus Stop Curb Plaque | `csm:bus_stop_curb_plaque` | `transit.stop.BlockBusStopPlaque` |
| Bus Shelter (Glass, Cantilever, Flat Roof; four agencies each) | `csm:bus_shelter_<style>_<agency>` | `transit.shelter.BlockBusShelter` |
| Bus Departure Board, Bus Bay Display | `csm:bus_departure_board`, `csm:bus_bay_display` | `transit.board.BlockBusBoard` |
| Station and platform fit-out (29 blocks) | see Station and platform fit-out, below | `transit.platform` |
| Station entrances, the fare line, line bullets, the booth counter (13 blocks) | see Stations, below | `transit.station` |
| Airport terminal pieces (25 blocks) and the Boarding Pass (item) | see Airports, below | `transit.airport` |
| Airport airside pieces (26 blocks) | see Airports, Airside, below | `transit.airport` |

---

## The fare gates

A fare gate is one block with a tile entity (`TileEntityFareGate`, `csm:tileentityfaregate`). The
two ADA gates are the same class with a wider lane: the model, the collision box and the exit
sensing box reach past the placed cell sideways (the iMac's trick), rather than placing a
multi-block. Its item (`ItemBlockFareGate`) places the gate one cell above the block aimed at, so
the gate's cell sits at chest height, where a player looking straight ahead clicks it, and the
cabinet is drawn down into the floor-level cell.

**Direction.** `FACING` points at the gate's outside, the side the player placed it from.

- **Entering** takes fare media, from the outside. Right-clicking with a Fare Ticket uses it up;
  with a Transit Card, one trip comes off the card's balance, and a card with none left is
  refused with a low note. Either opens the gate as `OPEN_ENTRY` (green arrow).
- **Leaving** is free. Every five ticks the tile entity looks for players in the cells behind the
  gate, and one who has just arrived there opens it as `OPEN_EXIT`, which shows the outside a red
  X, so nobody tries to come in against the flow. A player has to leave that box before they can
  open the gate again.

An open gate closes itself after 60 ticks (3 s). The `state` property is a `GateState`: `CLOSED`,
`OPEN_ENTRY`, `OPEN_EXIT`, or `CLOSED_LOCKED` (held shut by an operator, shown with the red X). An
open gate gives off a little light.

**Operator modes.** Sneak and right-click with an empty hand to open the gate's operator screen
(`FareGateConfigGui`, GUI id 17): **Normal**, **Always Open** (held in `OPEN_ENTRY`, no fare
needed) or **Always Closed (Maintenance)** (held in `CLOSED_LOCKED`). The choice goes to the
server as a `FareGateOpModePacket`, which the server takes only from a player within six blocks
of the gate, and is saved in the tile entity as `opMode` (the enum's ordinal).

**Fire alarm release (#301).** A fare gate (all three widths) and the station service gate can
follow a fire alarm control panel: link them with Life Safety's linking tool (select the panel,
click the gate) or with `/csmfirealarm link` over an area, as door holders are. While that panel
is in fire alarm the gate stands open both ways for egress, whatever its operator mode; on reset
a fare gate returns to its mode (in Normal an open gate with no timer shuts on its next look),
and the service gate shuts again only if the alarm opened it. The panel is kept on the gate
(`fp`, and the service gate's `ao`, on its new `TileEntityStationGate`) and looked at every five
ticks by the fare gate's tick, once a second by a scheduled update on the service gate. Transit
does not name Life Safety: the gates are `CsmFireAlarmLink.Follower`s and ask Core's
`CsmFireAlarmLink.isPanelInAlarm`, which Life Safety answers from its panel registry. Without
Life Safety installed nothing links and nothing releases; an unlinked gate behaves as before.

## The fare vending machine and the fare media

The machine itself is drawn by `gen_transit_fare_vending.py`: a free-standing ticket machine two
blocks tall in the invented CITYLINE livery (teal, a yellow accent), with a lit TICKETS header, a
hooded touchscreen, keypad and tap pad, card, cash and coin slots and a ticket tray in relief. It is
one block whose model reaches into the space above (so every machine already placed keeps its
metadata); the model turns ambient occlusion off because that upper half was being shaded by the
lower block's neighbours, and the block gives light 6 for the screen and header. Its bounding box
follows the cabinet. The GUI is unchanged.

Right-clicking the vending machine opens `FareVendingGui` (GUI id 16). It sells, for emeralds
(`FareVendingPurchase`): a single-use ticket for one emerald; a new card with 1, 2, 5, 10 or 25
trips, at one emerald a trip; and reloads of +1, +5 or +25 trips onto the card in the player's
main hand. The choice goes to the server as a `FareVendingPurchasePacket`; the handler checks the
player is within six blocks of a real vending machine, that they can pay, and for a reload that
they hold a card, builds the item before taking the emeralds, and drops the item at the player's
feet if their inventory is full.

A purchase plays the checkout card terminal's approval beep, `csm:verifone_mx915`. That sound
belongs to the Furniture & Novelties module, so the handler looks it up by name and plays a note
block's chime when that module is not installed. Transit requires Roads, and nothing else but
Core.

The **Outdoor Fare Vending Machine** (`BlockFareVendingMachineOutdoor`) is the street version,
at the shelters' scale: a weatherproof stainless cabinet with graphite trim on a short plinth, a
hood (a roof plate and two cheeks) over the screen, the same keypad, tap pad, slots and tray in
relief, and a cap with a small band in the agency's colours, drawn by
`gen_transit_fare_vending_outdoor.py`. It comes in the four agencies' liveries, as the shelters
and canopies do, one block each: `csm:fare_vending_machine_outdoor` is CITYLINE (teal with a
yellow line, the id it first shipped under, unchanged), and
`csm:fare_vending_machine_outdoor_riverway`, `_verdant` and `_emberline` the other three. The
livery is only the cap's band and the bar heading the screen, both in the upper half, so the lower
half's model is shared and each other agency's upper (and item) model is a child of CITYLINE's
naming its own `band_<agency>` and `front_upper_<agency>` textures; each block has the same 12
states (the base class's six-way facing, of which placing uses four, times `upper`). The class takes its registry name (the shelters' pattern, stashed for the base
constructor). It is a subclass of the
indoor machine, so it opens the same GUI (id 16) and the purchase handler's "within six blocks
of a real vending machine" check accepts it unchanged: same packets, same purchases, same prices.
Unlike the indoor machine it is **two blocks**, placed as one piece as a door is: the lower
(`upper` false) is the plinth and lower cabinet, the upper the screen, hood and cap, each its own
model, so the screen half can be clicked. It needs the block above free; breaking either half
takes both, and only the lower drops the machine (the lower, finding its upper gone, drops
itself; breaking the upper in creative clears the lower first, quietly), so one machine comes
back however it is broken, explosions included. Clicking either half opens the GUI for the
lower. Meta is the facing (horizontal only) plus 8 for the upper; it cannot be pushed. Its
Fabricator cost, the same in every livery (`TransitFabricatorRules` matches the registry name's
`fare_vending_machine_outdoor` prefix), is the indoor machine's (a control board, sheet metal, a
wiring harness) with a second sheet of metal.

The **Fare Ticket** is a plain single-use item. The **Transit Card** stacks to one, because every
card carries its own balance (`trips` in its NBT) and its tooltip shows it.

## Moved from Technology, nothing renamed

The fare system shipped in Technology until this module existed. The move kept everything a world
or a server depends on:

- the registry names of all four blocks and both items, and the tile entity's name, so placed
  gates and machines, their tile entity data and the tickets and cards in inventories load as they
  were;
- the GUI ids, 16 and 17 (GUI ids are global across the mod), now answered by
  `TransitGuiProvider`;
- every asset path. The blockstates, models and textures moved into the Transit tree with
  `git mv` but still live under `models/block/technology/shared_models/` and
  `textures/blocks/technology/`, because those paths are what the JSON names. Do not "tidy" them.

What did change: the classes' package (`technology` to `transit.fare`), the creative tab
(Technology to Transit, so these six entries left the Technology tab and appear in the new tab
instead), and the network channel. The two fare packets are registered on Transit's own channel
(`csm_transit`), and Technology's channel keeps its first two packets with their discriminators.

The Fabricator prices the Transit tab through `TransitFabricatorRules`, which gives the fare
equipment the price it had in Technology: a control board, sheet metal and a wiring harness.
`audit_fabricator_costs.py` mirrors that rule.

The textures come from `dev-env-utils/generate_fare_gate_textures.py` and
`generate_fare_item_textures.py`, which find the Transit tree through `csm_layout.owner_of`.

## Bus stops

Everything on a stop is drawn by `gen_transit_stops.py` and lives in `transit.stop`.

### A stop is a signed post

A bus stop is built on the road sign system, not beside it. The flag, the arrival display and the
two poster cases are **road signs**: subclasses of Roads' `BlockTrafficSign` (and so of
`AbstractBlockSign`), each one block of Roads' sign post with its piece on the front of the post
(the flag's across its front and off to one side), exactly as every road sign's model is a length
of post with a plate on it. A player builds a stop
the way a signed post goes up:

1. **Sign posts** (`signpost`, in Roads' Road Signs tab) from the ground, one or two.
2. **The poster cases and the arrival display**, stacked on the posts in any order.
3. **The flag** on top. It takes the facing of the sign below it, as every road sign does, so only
   the bottom post needs turning.

A typical stop is post, timetable case, arrival display, flag: four blocks, the flag's top at about
4.3 m. Because every piece is a road sign, the sign system gives it everything a road sign has, with
no code of Transit's own:

- **Eight facings**, and the facing passed up from the sign or post below.
- **The extension post** (`downward`) onto a slab or down through a guardrail.
- **Setback** (`shift=setback`): in front of a signal arm or hung from a span wire, the piece and
  its post move 12.5 back, into line with the arm's hardware, like any sign on a signal pole.
- **Back to back** (`shift=backtoback`): two flags (or a flag and any road sign) facing opposite
  ways, one on the post and one hanging in the block behind it, share the one post: the hanging one
  is drawn on the far side of the post. `AbstractBlockSign.getShouldBackToBack` picks which moves.
- **Span wires**: a flag hangs from a span like any sign.

Nothing settles onto the road any more: a road sign stands where its post is, and a slab or a
guardrail below is what the extension post is for.

### The models, and the rules they follow

Each piece has the three shift models every road sign has, written by the generator from one
drawing: `sign_<piece>` as drawn (the piece on the front of the post, the post at z 0.5 to 3.5),
`_setback` (all of it 12.5 back) and `_back_to_back` (the piece alone, no post, 28.3 back). The
post is the same five bars every road sign's model carries, so a stop's pieces and the sign posts
between them read as one post. The blockstates are Forge format, like the road signs': facing by
`transform`, `downward` by the `sign_pole` submodel, `shift` by model -- except the flag's, whose
model `hang` picks (Flags and route plates, below).

Two differences from Roads' own signs, both deliberate:

- **Back to back is 28.3, not 28.5.** The road signs' convention puts a shifted plate's front at
  28.5, level with the end of the partner's post, and paints the art on a sliver a hundredth of a
  unit in front of it. Here the whole piece stops 0.2 short, so its face stands the depth test's
  gap clear of the post end and needs no sliver. It still pairs with every road sign: the
  partner's post is where it always is.
- **The post's end caps each paint one texel.** The five bars' ends are coplanar by design, and
  `model_depth.separate` would otherwise stair-step them past the block into the next post.

`SignShiftModelTest` and `SignFaceDepthTest` (Roads' tests, run in the one suite) hold these models
to the same rules as Roads' own: they take a blockstate whose default model is under
`csm:transit/stops/sign_` as a road sign, as well as one under `csm:trafficsigns/`. For a
blockstate with a `hang` variant block (the flag) `SignShiftModelTest` reads the three shift
models from `hang` instead, once for each side.

### Flags and route plates

Four invented agencies, each with its own flag layout so they read as four agencies and not one in
four colours: **CITYLINE** (teal and yellow, the indoor fare machine's livery; the outdoor machine
comes in all four), **RIVERWAY** (navy and
orange), **VERDANT** (green and white) and **EMBERLINE** (red and graphite). Each carries the bus
pictogram, BUS STOP, the agency's name and the accessibility symbol, all drawn by the generator in
its pixel font and pixel art. The flag is a 10 x 13 plate printed on both faces (the back uses the
same art uv, which reads the right way round from behind); it stands on the top of its block and
above it, as the road signs' tall plates do, so the route plates can hang under it inside the
block, where a click reaches them.

Under the flag hang up to three route plates, 10 x 2.5, each in the agency's colour with a white
rim and a small bus. `TileEntityBusStopFlag` keeps their numbers (0 for no plate, 1 to 99; saved as
a three-byte array under `r`). Clicking a plate steps its number up and a sneaking click steps it
down, the aisle sign's pattern. The plate is chosen from the hit's height, split halfway between
plate middles, and the action bar says which plate now shows what.

**The flag hangs off the side of the post**, as New York's bus stop flags do: the post runs up one
edge of the sign and the sign's edge is bolted across the post's front. With the post beside the
sign rather than behind it, the back is as readable as the front. The player picks the side: a
click on the flag itself (anything above y 8.1, between the top plate and the flag's bottom edge)
moves flag and plates to the other side, and the action bar says which. The default, and what
every flag saved before the choice existed loads as, is reaching to the reader's right with the
post at the sign's left edge. The side is saved under `l` (written only while left).

**Bay numbers** (#388). A sneaking click on the flag steps the stop's bay number instead:
automatic, then 1 to 99 and round again; the action bar says which. It is saved as a byte under
`bay`, written only when set, so a script sets it with `/blockdata x y z {bay:17}` (0 or no key
is automatic). A set number replaces the counted one on the departure boards, the bay displays
and the spoken announcements (`BusStation`, below), leads the stop's own arrival display and
arrival board with "BAY 17" (#390: the display's first line, its arrivals on the other two; the
board's first amber line, under its header), and is drawn in a **roundel** standing on the
flag's outer top corner on both faces: a white-ringed dark disc, 6.4 across, with the number 3.2
high in white, drawn by `TileEntityBusStopFlagRenderer` from the same shared number lists as the
route plates. An automatic number draws nothing, so a lone street stop stays plain. A full-size
pole flag takes its bay number from a "BAY 17" written anywhere on it
(`TileEntityBusStopPoleFlag`); the words are taken out of the route line before its routes are
read.

- **Geometry.** The model faces north and the sign frame mirrors x, so the reader's right is the
  model's *low* x: right is x -2 to 8, left 8 to 18 (`SIDES` in the generator,
  `BlockBusStopFlag.FLAG_X_*`). The sign's inner edge ends at the post's middle. A unit further
  across looked more bolted-on, but from behind the post (x 6.5 to 9.5) stands in front of the
  back's inner edge, and there it hid 2.5 units of the ten -- the P of STOP and the end of a
  two-digit route number. Ending at the middle it hides 1.5, the margin beside the art. Every face
  past x 0..16 already names its uv.
- **Why one property picks the model.** A Forge blockstate lets every property's variant name a
  model, and when two do, the last one wins: `shift` and a separate side could never together say
  "setback, reaching left". So the flag's blockstate has no `shift` variants at all, and an
  actual-state `hang` property (`BusStopFlagHang`: `none_right`, `setback_right`,
  `backtoback_right` and the three `_left`), worked out from the sign system's shift and the tile
  entity's side, names one of six models: `sign_flag`, `sign_flag_setback`,
  `sign_flag_back_to_back` and the same three as `sign_flag_left*`. The state count is facing 8 x
  downward 2 x shift 3 x hang 6 x routes 8, 2,304 a flag, of which only a third can occur. Since
  `hang` already carries the shift, the block's state mapper (`BlockBusStopFlag.registerModels`)
  leaves `shift` out of the model locations: 768 a flag rather than 2,304 identical triples, which
  took the Transit module from 11,657 model locations to 4,461. `SignShiftModelTest` reads a
  blockstate with a `hang` block from `hang` and does not ask it for `shift`.
- **The box** is the road sign's, narrowed across to the flag and the post (x -2 to 9.5 or 6.5 to
  18, reaching a little past the block on the flag's side) so the empty side of the post does not
  take clicks; set back, the collision is the road sign's thin slab at the flag's plane, the same
  width. It is read off `hang`, so it follows a flip.
- **Back to back** each flag keeps its own side. Both at the default, right, they reach out on
  opposite sides of the one post, as reading right from both faces means; flip one to put both on
  the same side.
- **The other pieces stay centred.** The timetable and route map cases and the arrival display are
  in the blocks below the flag's, and the flag's lowest plate is in its own block, so nothing
  meets; a case or display centred on the post under a flag hung to one side is how real stops
  mount them.

Which plates are there is actual state (`route1` to `route3`), and it does not pick a model: the
four agencies share one flag model per shift, whose plate faces paint texture slots `p1` to `p3`,
and the blockstate fills a slot with the agency's plate while the plate is there and with a clear
texture while it is not. So the plates are baked in all three shift models without a model for
every combination. A new number rebuilds the chunk section only when a plate appears or goes, or the
flag changes side (`getBakedModelKey` is the mask of plates and the side).

The numbers are drawn by `TileEntityBusStopFlagRenderer`, white, on both faces, each number compiled
once into a display list shared by every flag (`CsmSharedDisplayLists`, keyed on the number) and
replayed under each plate's transform. The renderer works in the route marker sign's frame (the
facing's turn plus a half turn, the reader in front with +x to the right), at the depth of the
shift the sign system has put the flag in (`BusStopSigns.SHIFT_Z`), across the side it hangs
(`BlockBusStopFlag.middleX`: a plate's middle at model x is at 16 - x in that frame, and the
back's number turns a half turn about that middle, so it lands on the moved plate), and multiplies
the white by the plate's diffuse shade (0.8, or 0.6 facing due east or west), which a baked face
carries and a renderer does not. The facing and the shift are looked up once a second
(`AbstractTileEntityBusStopSign.refreshView`), not every frame.

The plate middles, the numbers' place on a plate and the plate faces' depth are constants in
`BlockBusStopFlag` (`PLATE_MIDDLE_Y`, `FLAG_X_*` and the rest) that must match `PLATE_TOPS`,
`PLATE_HT`, `SIDES` and `PZ0`/`PZ1` in the generator.

### Cases, the arrival display and the plaque

The **timetable case** and **route map case** are poster cases on the front of the post with two
bands round it: a shallow graphite box whose front is the poster, a frame standing proud of it,
and a faint glass sheen printed into the poster. The timetable is invented and the map a generic
diagram (a river, a park, three coloured lines, an interchange and a "you are here" dot) with no
place names. They are plain `BlockTrafficSign`s with their own models.

The **arrival display** (`BlockBusArrivalDisplay`, `TileEntityBusArrivalDisplay`,
`TileEntityBusArrivalDisplayRenderer`) is a small LED panel under a hood, clamped to the front of
the post. Its housing and dark screen are baked; the renderer draws three amber dot-matrix lines a
page, "12 DOWNTOWN 3 MIN", fullbright, turning the page every 5 seconds, on the screen at the depth
of the display's shift. It lists the routes on its own stop's flag -- the nearest bus stop flag up
or down its post, walking through the signs and posts of the column (`BusStopSigns.flagNear`) --
or routes 12 and 40 on a post with none. Each route's headway (6 to 16 minutes) and destination are
fixed by its number, from a list of generic destinations (DOWNTOWN, HARBOR, CITY HALL and so on),
so a route goes to the same place everywhere; its phase comes from the world clock and the column
of the stop's post, so neighbouring stops differ while every player at one stop sees the same countdown, a
minute each real minute. The next two buses of each route are listed, soonest first; under a minute
reads DUE. The route numbers, destinations and readings are one shared display list each (99, 16
and 33 at most), already laid out in their column, so a line is three list calls. The display saves
nothing: the routes, the facing and the shift are looked up once a second, not every frame.

The timetable is `BusDepartures`, shared with the departure board and the bay display (Departure
boards, below): the phase is seeded by the column of the stop's post (its x and z, not its
height), so the flag, the display on the same post and a board across the concourse, each looking
at that one post, count down the same buses.

The **curb plaque** (`BlockBusStopPlaque`) is a cast bronze plate reading BUS STOP to the player
who placed it, settling onto the surface below like the Streetscape fixtures. Its texture is
stored turned 180 degrees, because the top face shows it that way to the placer. A plate and not
paint: road markings belong to the external road mod.

A bench or bin at a stop is the station fit-out's **Platform Bench**, **Platform Perch** and
**Platform Litter Bin** (below), or Parks'.

### The full-size stop: pole, flag and name blade

For a stop at street scale (#356), next to wide lanes and tall buildings, beside the small signed
post above, which stays for tight pavements:

| Block | Registry | Class |
|---|---|---|
| Bus Stop Pole (Full Size) | `csm:bus_stop_pole_flag` | `transit.stop.BlockBusStopPoleFlag` |
| Bus Stop Name Blade | `csm:bus_stop_name_blade` | `transit.stop.BlockBusStopBlade` |

- **The pole is built in one click** (`BlockBusStopPoleFlag.ItemPole`): the flag (`FLAG_HEIGHT`,
  2 cells) at the top of a `POLE_HEIGHT` (4) block pole in the column clicked, and two blade cells
  across the top, over the flag and to the reader's left of it, all facing the placer. The flag's
  default mount is `post` (`BusStopSignPresets.FLAG_DEFAULT`), so the panel draws its own post
  down through the two clear cells below it to the ground: one pole with the sign on it. Until
  #367 the item stacked a column of Roads' sign posts and put the flag beside it, mounted
  `ceiling`, which left a bare post standing next to a sign that nothing held up. In survival it
  takes the two flags from the stack and the blade if there are two (else the stop is built
  without one); short of flags, or with a cell in the way (the two cells under the flag must be
  clear for its post), it places one flag cell as any wayfinding panel is placed and says why.
  Sneaking always places one cell. Afterwards each piece is an ordinary block, broken and dropped
  on its own.
- **The flag and the blade are Core's wayfinding panel** (`WAYFINDING_PANELS.md`): baked, no
  renderer, edited with an empty-handed click, any size up to 16 x 6. Their presets
  (`BusStopSignPresets`) put each agency's livery on them: `BusAgency.getSignGround` /
  `getSignLegend`, which a wayfinding preset now carries (`WayfindingPreset.with`, lines 3 and 4
  and fixed colours). The editor's custom colours are a custom agency.
- **The flag's text** is four lines: BUS (with the bus symbol as a line icon,
  `WayfindingPreset.withLineIcon`), STOP, the agency's name (scale 0.55) and the routes (0.8). A
  pictogram would not do: it is a square the panel's height, and on a flag a block wide it takes
  the whole width and leaves the lines no room.
- **The flag is a stop** (`TileEntityBusStopPoleFlag`, an `IBusStopSource`): its routes are the
  ids on its last line (the fourth, or the third when the fourth is empty), its agency the one
  whose sign ground its background is (else a custom agency, whose routes a board prints in the
  brighter of the flag's two colours). Only the controller cell is a stop (`isStopBay`), so a
  two-cell flag is one bay on the boards.

### Route ids and stop sources

- **Route ids** (`TransitRoute`) are one to three of A-Z and 0-9 ("B", "30", "M15"), carried as an
  int key so `BusDepartures` is unchanged: a number 1 to 99 is its own key, the number the small
  flag's plates have always stored (so every old stop and board keeps its routes and countdowns),
  and any other id packs base 37 above 99. `TransitRoute.label` turns a key back into its id;
  every board and display prints labels, never the key. `parseLine` reads the ids out of a line
  ("Routes B, 30" is B and 30; words longer than three characters are passed over).
  `TransitRouteTest` checks that 1-99 are their own keys and that no two ids share one.
- **Stop sources** (`IBusStopSource`): the small flag's tile entity and the full-size flag's. A
  departure board, a bay display and an arrival board read either, so a stop built either way is
  a bay and counts down the same buses (seeded by the source's column). Bays hold up to
  `TransitRoute.MAX_PER_LINE` (6) routes. A custom agency's departures are kept as `-1 - colour`
  in `BusStation.Departures.agency` (`BusStation.colourOf`), and appear only on a board showing
  every agency.

### Traps

- **The flag's blockstate has no `shift` block, on purpose.** `hang` picks the model and carries
  the shift; the state mapper leaves `shift` out of the model locations. Adding `shift` variants
  back (or a second property that names a model) brings back the clash described above, and a
  `shift` block without the mapper's change makes every location miss its variant.
- **The plate numbers are drawn where the generator put the plates.** `PLATE_MIDDLE_Y`,
  `FLAG_X_*` and the depths in `BlockBusStopFlag` must match `PLATE_TOPS`, `PLATE_HT`, `SIDES` and
  `PZ0`/`PZ1` in `gen_transit_stops.py`, or the numbers float off their plates on one side only.
- **A flag is a road sign, so its shift comes from its neighbours.** A flag with a traffic pole
  behind it is set back onto the pole, and a flag hung in the block behind another sign's post
  facing the other way goes back to back; a builder who sees a flag "jump" has usually put it
  next to one of these.
- **A flag's routes are its last line.** Retyping the agency's name onto the fourth line makes the
  stop's routes nothing (CITYLINE is longer than an id); BUS and STOP are never read, being lines
  one and two.
- **Only a flag's controller cell is a stop.** A sign's other cells carry the same text; counting
  them made empty bays and shifted every bay number after them.
- **Nothing on a stop settles.** Only the curb plaque settles onto the surface below; the posts
  stand where they are placed, and a slab below is what the extension post is for.

### Prices

`TransitFabricatorRules` prices a stop by what it is made of: a flag a sign blank and a fastener
kit; a case a sign blank and sheet metal; the arrival display an LED module, a control board and
sheet metal; the plaque sheet metal; the full-size pole's flag a sign blank and a fastener kit; the
name blade a sign blank and an LED module.
`audit_fabricator_costs.py` mirrors the branches.

### Why there is no bus stop pole

The first bus stops had a pole family of their own: six pole blocks (round and square, galvanized
and painted) that the flag, cases and display stacked on, settling onto the road. They were
removed before any release, because a transit sign is a road sign: a stop built on Roads' sign
posts stands next to a signal arm, hangs from a span wire, pairs back to back with a street name
blade or a NO PARKING sign and matches every other post on the street, and a second pole family
could do none of that without copying the sign system. The registry names of the flags, cases and
display were kept. The full-size pole of 2026.11 is no pole block either: its flag is a wayfinding
panel on its own drawn post. Its first release stood the flag beside a column of Roads' sign
posts instead, which read as a bare post next to the sign (#367).

## Shelters

Twelve blocks, `bus_shelter_<style>_<agency>`: three styles (`BusShelterStyle`) in the four
agencies' liveries, all one class, `BlockBusShelter`, and all drawn by `gen_transit_shelters.py`.

| Style | What it is | Layer |
|---|---|---|
| `glass` | glass back and end walls with a dotted frit band at eye level, steel posts, a roof with the agency's name on its fascia, a timber bench, and an empty frame at one end for an ad panel | translucent |
| `cantilever` | a canopy on one column a block, curving down at the back, open front and ends, a perforated steel screen and a bench | cutout |
| `flat` | a thin flat roof with a slim name fascia on slim corner posts, and a lean rail | cutout |

### Real scale: columns of sections

Shelters are built at real scale (the 2-block originals stood the roof at 1.84 m, a player's
height, and one block deep). A shelter is made of **columns**, each three blocks tall or more,
from the ground up: `bottom` (kick rails, bench, the foot of the ad panel frame), `second` (the
frit band at about 1.4 m, the head of the panel frame), any number of `middle` sections (posts
and plain glass, one block more headroom each) and `top`, which carries the roof: its underside
is at 2.75 m at three tall. `BusShelterSection` names them; only `top` is stored (meta bit 4, as
`upper` was), the rest is **actual state** read off the column, so the meta layout is the old
one: facing, the top bit, and bit 8 as `lit` in the top or `powered` in the bottom.

- **Placing** puts down a whole shelter: four columns long and two rows deep (`FOOT_LENGTH`,
  `FOOT_DEPTH`), the front row in the block clicked, running from one block on the placer's left
  to two on their right. It faces the placer; its open front is that side. Sneaking places one
  column. In survival the footprint takes an item a column, and places one column (saying why)
  when the stack is short.
- **Compact**: for a narrow pavement the item can place a **compact** shelter instead: three
  columns long (`COMPACT_LENGTH`), one row deep, from one block on the placer's left to one on
  their right, at the least height (three) unless it joins a taller shelter. A **sneaking click in
  the air** switches the item between full and compact, with a status message; the tooltip shows
  which it places. Only in the air: the client passes a sneaking click on a block that cannot
  place (a column with no room) on to the item's right-click too, so the toggle ray-traces and
  leaves the mode alone when the look meets a block. The mode is the stack's NBT `compact`, written only while compact and removed
  (with an emptied compound) when switched back, so full stacks still stack with fresh ones; a
  compact stack does not stack with a full one until switched back. The footprint
  (`BlockBusShelter.footprint`) and the survival rule are the same code as the full one: three
  items, or one column when short. `BusShelterFootprintTest` pins both footprints.
- **Height**: clicking a shelter with its own item raises every column of that shelter by a
  section (the top moves up and a `middle` takes its place); sneaking lowers it, down to three,
  up to `MAX_HEIGHT` (12). Every column, so the roof stays level. A column or footprint placed
  beside a shelter of the same block facing the same way takes that shelter's height
  (`joinedHeight`); to add a column, sneak-place it on the ground, since a click on the shelter
  itself resizes it.
- **Breaking** any section takes its column; the section broken drops the one item.

Old 2-block shelters in a world load as a column of `bottom` and `top` only; clicking one with its
item grows it to the new height.

### Joining

Shelters of the same block facing the same way join both ways, from actual state only:

- **Along their length** (`left`, `right`: the same block continues on the sitter's left or
  right). End walls, end posts and the roof's end overhang are drawn only where the run stops; the
  back wall, bench and fascia run on through, and a post stands at every joint along the back. Any
  number in a row read as one shelter.
- **Front to back** (`ahead`, `behind`: the same block continues in front or behind). The back
  wall and bench are drawn only in the back row, the fascia and front posts only along the front,
  and the glass end walls only in the back row, so a two-row shelter is open at its front corners
  as real ones are.

Every part is written once in "column coordinates" (y from 0 to 48 over a three-section column)
and cut at the section lines, so a post or a glass pane is one piece in the generator and three
models in the game. A `middle` model is the parts marked `run` (posts, the walls' glass) at the
full height of the block, in plain glass. The collision boxes (`BusShelterStyle.collision`) are
the walls, bench, rail, posts and roof cut to each section from the same numbers. The selection
box is the whole block, so the end of a shelter is easy to click when setting an ad panel
against it. Joins compare only the stored top bit, so columns of one shelter must be the same
height, which resizing keeps.

### The roof light

A lens under the roof, lit when the shelter is placed (or matching the shelter it joins). It is
switched as the Residential lamps are: a click with an empty hand, or a change of redstone power at
any section -- on when power comes, off when it goes. The bottom remembers the power its column
last saw (`powered`), the top holds `lit`, each in bit 8. Either switches every top of the
shelter the block belongs to, up to 256 columns, so one daylight sensor or switch lights a long
shelter. A lit top gives light 10. The column clicked (or the one that saw the power change)
switches at once and the rest follow a few a tick, as the canopy lights do (below). A click
holding anything is left to the item, so an ad panel (or any block) can be placed against a
shelter.

### The ad panel slot

The glass shelter keeps the sitter's left end of its back row for an advertising panel: no glass,
but an empty steel frame -- two posts and a rail at the panel's foot and head, two blocks up --
set in 1.25 px from the block edge, with the back wall and bench stopping at it too. Above the
panel's head the frame is glazed, through every `middle` and the `top`; the roof, high above the
panel, runs on past it. The panel itself is Signage's **Bus
Shelter Ad Panel** (`ad_shelter_panel`, `ADVERTISING_SYSTEM.md`), which the player sets against
that frame from outside the shelter: a 1 x 2 backlit lightbox in the next block, its back lip
reaching the pixel into this one that the shelter leaves clear, one ad facing along the pavement
and one facing into the shelter. Transit and Signage never refer to each other; they meet only in
the world, so a shelter without Signage installed simply has an empty frame.

### Liveries

The geometry is drawn once per style in CITYLINE's colours; every other agency's model of a part
that shows livery is a child model naming its own `frame` and `fascia` textures (`fascia_slim` on
the flat roof). The fascias carry the agency's name and the stripe its flag uses: CITYLINE teal
with yellow, RIVERWAY navy with orange end bars, VERDANT green with white lines, EMBERLINE red on a
graphite frame.

### Traps

- **The collision boxes share the generator's numbers.** `BusShelterStyle.collision` and
  `gen_transit_shelters.py` describe the same walls, bench, posts and roof; change one, change
  both.
- **The ad panel slot is 1.25 px of nothing.** The glass shelter's back row stops short of its
  left end so Signage's panel can put its back lip there; drawing anything in that sliver makes
  the two fight.
- **Only shelters of the same block join.** A glass CITYLINE shelter beside a glass RIVERWAY one
  is two shelters with two sets of end walls, which is right for two agencies' shelters but
  surprises a builder mixing liveries in one run.
- **A shelter is a column.** Set by command or by a script, set at least three blocks: the
  bottom and every section under the top at meta = facing, the top with its bit (4), and the lit
  bit (8) on the top only. A `/setblock` of one block gives a column of one, which draws only its
  bottom section's parts.
- **Removing a section of your own needs `RESHAPING`.** `breakBlock` takes the whole column unless
  that flag is set, which is how resizing moves the top without the shelter breaking itself.

### Prices

`TransitFabricatorRules`: a glass shelter is a pole section, two sheet metal, four glass panes and
an LED module; the cantilever a pole section, two sheet metal and an LED module; the flat roof a
pole section, one sheet metal and an LED module. `audit_fabricator_costs.py` mirrors them.

## Station canopies

The big roofs of a bus station or transit centre: 4 to 12 blocks clear, a dozen deep, thirty
long or more, where a shelter would be lost. A kit of joining pieces in `transit.canopy`, all
drawn by `gen_transit_canopies.py`, laid out by a tool:

| Block / item | Registry | Class |
|---|---|---|
| Bus Station Canopy (Flat, Glass Skylight, Sawtooth, Butterfly, Barrel Vault; four agencies each) | `csm:canopy_deck_<style>_<agency>` | `BlockCanopyDeck` |
| Canopy Column (Steel, White, Graphite) | `csm:canopy_column_<finish>` | `BlockCanopyColumn` |
| Canopy Downlight | `csm:canopy_downlight` | `BlockCanopyDownlight` |
| Canopy Light Strip | `csm:canopy_light_strip` | `BlockCanopyLightStrip` |
| Canopy Tool | `csm:canopy_tool` | `ItemCanopyTool` |

### Decks

A deck tile is one block of roof at the foot of its block, so its underside is the clearance line
and a deck set on a column rests on it (the platform canopy's rule). Tiles of the same block join
on all four **world** sides (`north` .. `west`, actual state); the fascia, with the agency's name
repeated a block at a time, is drawn only round the outside. No facing: a flat deck stores
nothing.

| Style (`CanopyStyle`) | Module | What it is | Layer |
|---|---|---|---|
| `FLAT` | 1 | a flat steel deck, white soffit | cutout |
| `GLASS` | 1 | a steel grid, glass between the beams | translucent |
| `SAWTOOTH` | 3 | a slope rising over three tiles, then a glazed upstand back down | translucent |
| `BUTTERFLY` | 4 | two slopes down to a valley gutter and two back up | cutout |
| `VAULT` | 6 | a shallow barrel arch rising about 1.6 blocks, gutters at the springing | cutout |

A **shaped** style changes across its module, so its tile stores `phase` (its place in the
module, 0 .. module - 1) and `axis` (which way the profile runs): meta is the phase, plus 8 for
axis z. A canopy deeper than one module is modules side by side (a 12-deep vault canopy is two
arches with a gutter between). The tool sets both; a tile placed by hand faces its profile along
the way the placer looks and carries on the phase of a tile of the same block next to it, and a
sneaking click with an empty hand steps a tile's phase on.

The models are drawn with the profile running along +x and turned a quarter for axis z, the
joins they are drawn against turned with them (`TURN` in the generator). Slopes are elements
turned 22.5 or 45 degrees about z with `rescale`, centred on the underside's mid-point, so one
tile's slope meets the next tile's height exactly; the vault is twelve half-tile pieces (45, 45,
22.5 x 3, 0, then the same down). Models reach up to y 28, inside the model limit; the
collision is the 3 px deck slab at the foot, the selection box the whole block.

### Columns and lights

**Columns** are round (an octagon of inradius 3.5 px, about 0.45 m across), one block at a time,
stacked to any height: a base plate where a column meets anything else below (`base`) and a
capital under whatever it carries (`cap`), both actual state. Livery-neutral, in three paints.
Under a sloped tile the soffit is higher than the deck block's foot (up to 16.6 px over the
sawtooth's ridge, 8 px over the vault's springing), so the head reaches up into the deck's block
to meet it: `reach`, actual state, one of `CanopyStyle.REACH_PX`, read off the tile above's style
and phase (`CanopyStyle.soffitAt`). A model ends at y 32, so a head is raised a block at most.

The **downlight** hangs in the block under a deck, flush with the soffit, light 15. Under a
sloped tile it is raised to the soffit as a column head is (`reach`) and turned to lie on it
(`tilt`: 22.5 or 45 degrees, either way, about the profile's axis; `CanopyStyle.slopeAt`), so it
never floats under the slope. Only the (reach, tilt) pairs a tile can give have models. Lit, it
projects Core's **light-up air** into the floor below, as the street lights do
(`CsmLightupAir.projectColumn`, `ICsmLightupAirSource`), because its own light from 4 to 12
blocks up reaches the pavement dim; a light arriving lit places its air a tick later. A click with
an empty hand, or a change of redstone power (on when power comes, off when it goes; `powered`
remembers), switches every light under the same canopy, downlights and strips alike: it walks
the decks joined to the one above it, up to 4096 tiles, and sets each light under them
(`CanopyLights.switchCanopy`; both lights extend `AbstractBlockCanopyLight`). Under a vault, lights hang
only where the soffit is low (the springing), never in mid-air under the crown.

The **light strip** is the continuous LED bar of a bus bay: a white diffuser 1.5 px wide in a
steel channel 2.5 px wide, flush with the soffit, light 15, in the block under a deck as the
downlight is. It stores `lit` (1), `powered` (2) and its `axis` (4 for z); strips set end to end
along the same axis join into one line (`neg`, `pos`, actual state), with a steel end cap only
where the line stops. A strip placed by hand runs the way the placer looks, or carries on the
line of a strip it is set at the end of. Under a shaped tile it always runs **across the
profile**, along the ridge or valley line where the soffit is level, whatever axis it stores
(`CanopyStyle.runAxisUnder`), so it only ever turns about its own length. Its raise and turn
come in one property, `seat`, an index into `CanopyStyle.SEATS`: every (reach, slope) pair a
tile's centre can give, eleven of them, built the same way by the generator (`SEATS`) and
checked against it by `CanopyLightLayoutTest`. That keeps the block at 352 states rather than
the 2,016 separate `reach` and `tilt` properties would give. It switches, and reads power, as the
downlight does, and projects its light-up air from every other block of a line (where x + z is
even), one column each: a strip of thirty places fifteen.

Power at the deck tile a light hangs from counts as power at the light: the deck passes its
neighbour changes down to a light (downlight or strip) under it. So an **inverted daylight
sensor set on the roof**, over any light, is the canopy's photocell and switches the whole
canopy at dusk and dawn. Lights are placed lit; a canopy given a photocell by day stays lit
until it is switched off once, after which it follows the photocell.

**A switch ripples out over a few ticks.** Every light switched is a block light update, and
a downlight's light-up air in the floor a second one: switching the 15 lights of a demo canopy
in one tick made a server tick of 86 ms switching on and 229 ms switching off, nearly all of it
vanilla's relighting. So the walk still finds every light at once, and the light clicked (or the
one that saw the power change) switches at once, but the rest are queued in the order the walk
met them and switched four a server tick (`LightSwitchRipple`, in the module's root package): a
15-light canopy lights as a ripple outward from the light clicked over about four ticks (0.2 s),
and a 4,096-tile canopy's lights over seconds. The shelter's roof lights go the same way. The
queue holds where each light is to end up: a second switch of a light still waiting replaces its
target where it stands (so switching back mid-ripple turns the rest back, and the whole canopy
asking at once under a photocell queues each light once), and a light already as asked costs
only the check. Nothing ticks when nothing is waiting. A chunk that unloads with lights still
waiting has them switched before it is saved, and a server stopping switches everything left
before its last save, so a canopy is never saved half switched; only a crash mid-ripple can
leave one so, and its next switch sets every light again. `/csm renderpass skip
lightSwitchAtOnce` switches every light in the one tick again, for measuring (single player).

### The Canopy Tool

Hold a deck in the off hand (or anywhere in the hotbar), and a column and the downlight (or the
light strip) in the hotbar if wanted. Click the ground at one corner, then the opposite one: the
tool lays the deck over the rectangle at its clearance (4 to 12, default 6; a sneaking click in
the air steps it), stands columns from the ground up and hangs the lights.

The tool has a **lights mode**, `lights` in its NBT, shown in its tooltip and stepped by a
**sneaking click while looking up** (pitch above 60 degrees; under a canopy the look meets the
roof or a light, and that counts too): 0, downlights (the default, and the only behaviour
before the mode existed); 1, one strip down the middle; 2, a strip along each long edge, a block
in. A strip mode takes strips from the hotbar instead of downlights; with none there it hangs no
lights.

- **Columns**: a flat style's stand a block in from each edge (two, on a side of 10 or more, so
  the deck overhangs), at most 9 blocks apart both ways. A shaped style's profile runs across the
  rectangle's shorter side, cut down to whole modules (the tool says so); its columns stand under
  the phases `CanopyStyle.columnAt` names (the sawtooth's low edge, the butterfly's valley, the
  vault's springing) and, for the sawtooth and the vault, under the far edge too, at most 9 apart
  along the run.
- **Lights** every third block both ways on a flat style; on a shaped one under its low phases,
  every third block along the run.
- **Strips** run along the canopy's length (across the profile on a shaped style), a block in
  from each end, broken where a column stands (`ItemCanopyTool.stripRows`). The middle row, or
  the rows a block in from each long edge (the middle alone under three deep). On a shaped style
  each row moves to the nearest row whose soffit is low (`CanopyStyle.lightAt`, the lower row on
  a tie). A vault's middle is its crown, so the middle-strip mode on a vault hangs a strip along
  every springing of every arch instead, symmetric (the edge mode keeps the outer two); a
  butterfly's two edge rows are the two sides of its valley; a sawtooth module has one low row,
  so both edge rows are that one.
- **Nothing is placed unless every cell is free.** In survival every deck, column block and light
  comes out of the inventory, and nothing is placed unless all of them are there. A canopy is at
  most 64 a side. A cell the player may not build in (spawn protection) counts as not free, here
  and in the other pieces that place several blocks at once.
- **A refused canopy gives its materials back.** Forge asks claim mods only after the tool has
  placed everything; if one refuses, Forge removes the blocks and restores the stack in the hand
  alone. `PlacementRefunds` holds what came out of the rest of the inventory until the end of the
  tick, and returns it if none of the deck is standing. The full-size stop pole's blades go through
  it too.

### Traps

- **A slope's end faces only go where they fill a joint.** Each sloped piece draws its ends,
  which close the wedge a convex joint opens on the roof, except the vault's two 45 degree
  pieces over the gutter between arches: turned opposite ways they crossed there and flickered.
- **The slope's sign.** A block model's positive angle about z raises the +x end. From below, a
  correct vault reads as a bowl and a correct butterfly as ridges: check a shaped style from a
  side elevation at deck height, never from under it.
- **Joins are per block.** Two liveries or two styles side by side are two canopies, each with
  its own fascia.
- **The phase belongs to the tile.** Breaking and replacing a tile by hand takes the phase from
  its neighbour; a tile with no neighbour of its block starts at 0, which may be the wrong place
  in the profile. Step it with a sneaking empty-hand click.

### Prices

`TransitFabricatorRules`: a glass or sawtooth deck two sheet metal, two glass panes and a fastener
kit; any other deck two sheet metal and a fastener kit; a column block a pole section; the
downlight and a block of light strip each an LED module and sheet metal.
`audit_fabricator_costs.py` mirrors them. The tool is a
crafting-table recipe in Core (`recipes/canopy_tool.json`, three sheet metal, a pole section and a
fastener kit, on `csm_transit` loaded).

## Departure boards

Two blocks in `transit.board`, both `BlockBusBoard`, drawn by `gen_transit_boards.py`: the **Bus
Departure Board**, the big concourse board a bus station has, and the **Bus Bay Display**, a small
amber LED sign hung over one bay. Bus only: a train's departure board is RCMC's, and the airport has
its own flight information boards.

### What a board lists, and why it agrees with the stops

A board has nothing to be linked to. It looks for the stops around it (`BusStation`): every bus
stop flag within two chunks of the board's chunk and twelve blocks above or below its sixteen-block
band of height. Each flag is a **bay**.

**Reach** (#390). Two chunks each way is a 5 x 5 chunk square, 80 blocks: a large station (South
Shore's is 92 x 76 blocks, 24 bays on four islands) does not fit in it from a board in one of its
halls. A departure board can be given a reach of its own, 1 to 8 chunks each way
(`MAX_CHUNK_REACH`), with `/blockdata x y z {reach:6}`; it is saved under `reach`, written only
when set. A bank uses the largest reach set on any board in the same row or column as the board
drawing (looked up with the bank, once a second), so setting it on one board of a row covers the
row. Past the default two chunks **only flags given a bay number count**: a station's bays are
numbered when it is built and the street stops round it are not, so a board looking six chunks
out lists its own station without the stops along the streets outside. Stations are cached per
chunk, height band and reach. The client only sees loaded chunks, so a reach past the player's
render distance lists what is loaded. A flag given a bay number (see Bay numbers, above) is that
bay; the rest are numbered in world order (west to east, then north to south, then bottom to top),
each taking the lowest number no flag has claimed, so every board and bay display looking at the
same stops numbers them alike, whichever way it faces. At most 64 are kept (`MAX_BAYS`, sixteen
until #388), the first 64 in world order. Two flags given the same number both show it. A
departure keeps its bay's number for the boards and its index (`Departures.bayIndex`) for the
announcer, which tells buses apart by the flag's position. A board lists the next two buses of every
route plate of every bay, soonest first (then by bay, then by route): route, destination, bay and
minutes, DUE under a minute.

The buses come from `BusDepartures`, the arrival display's timetable moved out of its renderer so
the three share it: a route's headway and destination are fixed by its number, and its phase by the
world clock and the column of the stop's post. So a board agrees to the minute with the flag's
plates and with the arrival display on the same post, and a bay display with both. This was checked
in game: at one moment the arrival display on bay 1's post read 12 RIVERSIDE 7 MIN, 40 NORTH END
7 MIN, 40 NORTH END 15 MIN, and the board across the concourse listed the same three buses at bay 1.

Invented throughout: the agencies are the flags' four, the destinations the arrival display's
sixteen generic ones.

### Banks, pages and cycling: the flight board's way, not build-to-size

The plan proposed a build-to-size board, a controller with parts and no tile entity on the parts,
as the ad boards are. It was not done. A departure board is a row of screens in life, and the flight
information board had already shown the simpler way: every block is one monitor, and monitors of the
same block facing the same way side by side and stacked are a **bank**, read like text, left to right
and then down, each monitor showing the page after the one to its reader's left or above. That needs
no controller, no part blocks, no rules for breaking a multi-block and no drawing one quad across
blocks, and a bank of any shape grows or shrinks by placing or breaking a monitor. The cost is a
small tile entity on every monitor, which saves two bytes (below). The two kinds of board behave
alike, so a player who has built one has built the other.

Eight departures a page. When a station has more departures than the bank has rows, the whole bank
turns to the next set every ten seconds (`CYCLE_TICKS`), and each header shows which set ("2/3").

### Setting a board up

A click steps which agency the board lists: every agency, then CITYLINE, RIVERWAY, VERDANT and
EMBERLINE; the title follows ("BUS DEPARTURES", "EMBERLINE DEPARTURES"). A sneaking click turns
spoken announcements on or off. Either is set on every board of the bank at once (a flood fill, at
most 64), and the action bar says what it now is. That is all a board has to set, so there is no
screen. `TileEntityBusDepartureBoard` saves them as `f` (0 every agency, else 1 + the agency's
ordinal) and `a`; the baked model reads neither, so a change never rebuilds the chunk section
(`getBakedModelKey` is 0). The bay display has nothing to set; its bay number is the flag's.

### Drawing

Both follow the flight board. The **departure board** is a slim landscape monitor against the back
of its block, on a wall or on two rods to the block above (`hung`, actual state: no solid face
behind and no board above). The screen's texture (a header band with a bus pictogram on amber, the
column heads' band and the rows' bands) is baked, and `TileEntityBusDepartureBoardRenderer` draws it
again a hair in front, fullbright, so the board glows at night, and every word on it from one flat
display list per board (`CsmDisplayListCache` "bus boards"): the title, the set count, the column
heads and the rows, or one of the two empty-board notices ("NO BUS STOPS NEARBY", "NO DEPARTURES
LISTED"), every glyph quad placed in its column and coloured per vertex in one draw, the route in
its agency's colour (`BusAgency.getTextColour`), the minutes in amber and DUE in green. What the
list was compiled for (the filter, the set, the notice, each row's agency, route, bay and minutes)
is kept on the tile entity, and the list is compiled again in place when that changes: once a game
minute at most, as the minutes count down. Every board changes on the same minute, so an
out-of-date list waits its turn in `CsmCompileBudget` (1 ms of compiling a frame) and is drawn as
it was until then. The list holds the font atlas's geometry only; the atlas, the depth mask and the
lightmap are set outside it, every frame, and `GlStateManager.resetColor()` follows it ("Display
lists: one texture, no cached state"). It is released with the tile entity (removal, chunk unload)
and on disconnect. Until 2026-10-29 each word was a shared list called one by one, a translation
and four calls a row.

The **bay display** is a black case with NEXT BUSES printed over a dark LED screen under a hood,
hung on rods or on a wall. It lists the stop nearest it, a flag within four blocks across and six
up or down, found through the same `BusStation`; with none that close it lists the arrival display's
two stock routes. Its screen is exactly the arrival display's size, 12.8 x 4.4, so its renderer
calls the arrival display's own panel (`TileEntityBusArrivalDisplayRenderer.drawPanel`) and the two
share every list. At a station of more than one bay its first line is "BAY 17" (the flag's number,
or the counted one) and two arrivals fill each page; a lone stop's display lists three, as before.

Both tile entities look their facing, bank and stop up once a second, and `BusStation` walks the
loaded chunks' tile entity maps (never block by block) once every five seconds per chunk and height
band, shared by every board in it; the departures are sorted once a minute of the countdown for each
filter.

### Announcements

With a board's announcements on and the Text to Speech module installed, the player hears "Route 12
to Downtown is now departing from bay 3" as each bus becomes due. `BusBoardAnnouncer` (client only)
speaks through Core's `CsmTts`, the service the Text to Speech module registers its engine with, so
Transit never names that module. Without it the board is silent: nothing is said unless an engine is
registered and loaded (`CsmTts.isReady()`), rather than falling back to the system narrator as a
player-built Redstone TTS block would, because a board talks by itself. Once a second the first
board of each announcing bank within 24 blocks of the player queues every due bus not yet called; a
bus is known by its stop, route and minute, so two boards over the same stops do not both call it.
The queue is read one message every six seconds, since the engine drops a message that arrives while
it is still speaking, and a message older than thirty seconds is dropped rather than read late. The
speech is English, as the voices are. Announcements are off on a new board.

### Measurements

Measured in one session in MKTNG: boards hung in an 8 x 8 grid two blocks apart facing the camera,
every one listing the test scene's four bays (22 departures), daylight pinned, frame rate uncapped,
samples in the order empty, 16, 64, empty, 64, 16, empty, eight seconds each. The empty frame was
1.21-1.24 ms throughout.

| Block | Frame at 16 | Frame at 64 | Per board from the frame | Profiler, per board |
|---|---|---|---|---|
| Bus departure board | 1.43 / 1.56 ms | 1.89 / 2.31 ms | 11-17 µs | 15.7 µs |
| Flight information board (for comparison) | 1.39 / 1.45 ms | 2.00 / 2.07 ms | 12-13 µs | 12.0 µs |
| Bus bay display | 1.27 / 1.30 ms | 1.48 / 1.58 ms | 4-6 µs | 3.5-4.6 µs |

A departure board cost a little more than a flight board because it drew eight rows of four lists
against the flight board's seven of two. Beyond 48 blocks nothing is drawn but the baked model.
Since 2026-10-28 a flight board's heads and rows are one list of their own (see above), which
measured 13 µs while that list called the shared pieces; since 2026-10-29 the flight boards' and
the departure board's lists hold the glyph quads themselves, one draw each: measured 2026-10-29
at 4.6 µs a small flight board (34 drawn live) and 5.2 µs a departure board (21 live).

### Traps

- **The screens stand 0.4 proud of their bezels** (`SCREEN_Z` 14.6), as the flight board's does, so
  `model_depth.separate` leaves them where the renderers draw. See the Airports traps.
- **The bay display's screen must stay 12.8 x 4.4.** The arrival display's panel lists are laid out
  for that width; a bigger screen would need lists of its own.
- **The countdown is seeded by the post's column, not the block.** A board works out a stop's buses
  at its flag, and the arrival display at itself, lower down the same post; seeding by height would
  put the two a few minutes apart.
- **Bays are numbered among the stops a board can see.** Two boards far enough apart to see
  different sets of stops (more than about two chunks) can number the same stop differently. Keep a
  station's stops and boards within a couple of chunks of each other, or give every bay a number
  and the boards a reach (#390): numbered bays read the same everywhere.
- **The agency comes from the flag's registry name** (`BusAgency.ofRegistryName`, the suffix after
  the last underscore); a new agency's flag must end in its id, and the enum keeps the generators'
  order.
- **The board and the generator share the screen's numbers.** `SCREEN_*`, `HEADER_H`, `COLHEAD_H`,
  `ROW_PITCH`, `ROWS`, `TITLE_X` and the 256 x 189 window are in both
  `TileEntityBusDepartureBoardRenderer` and `gen_transit_boards.py`; the bay display's `BAY_SCREEN_*`
  in `TileEntityBusBayDisplayRenderer`. Change one, change both.

### Prices

`TransitFabricatorRules`: both as the arrival display, an LED module, a control board and sheet
metal. `audit_fabricator_costs.py` mirrors the branch.

## Arrival boards and the info totem

Package `transit.arrival`, assets from `gen_transit_arrival_boards.py`. Three blocks share one
class, `BlockBusArrivalBoard`: the **Bus Arrival Board (3x1)**, the **Bus Arrival Board (5x2)** and
the **Bus Stop Info Totem** (1 wide, 3 tall). They replace the live server's hand-built
LittleFrames boards: a 5 x 2 screen, two of them back to back under a canopy, with two pages
turning every five seconds. Page 1 reads `CITYLINE: <stop>` and one line a route
(`Bus Route B:` ... `4 mins`; with a destination typed, `Bus Route B: Upper West Side` ...
`4 mins`, cut to the board's width). Page 2 reads `CITYLINE: <stop>`, a blank line, and
`Northbound - Routes B, 30`. The small arrival display on a stop's post (`bus_stop_arrival_display`)
is unchanged and stays for tight sidewalks.

### What it is

Each piece is placed whole by its item. The block is the **master**, at the bottom-centre cell. It
holds the tile entity (`TileEntityBusArrivalBoard`), and its renderer draws the whole board from
there. The invisible `bus_arrival_board_part` cells fill the rest, in Transit's hidden tab
(`CsmTabTransitHidden`, order -14). A part's metadata is the step towards its master. A part
forwards clicks, its box, the outline and pick-block to the master, and breaking it breaks the
board. This is the venue unit's pattern, which Transit may not name. Breaking any cell removes
every cell, and only the master drops the item, so survival places and breaks one item.

Metadata: the facing's horizontal index in bits 0-1 and the `BoardMount` ordinal in bits 2-3
(hung 0, post 1, wall 2, floor 3). Everything else is in the tile entity.

### Placing and mounts

The face the item is used on picks the mount:

| Face clicked | Mount | Where the master goes | Drawn |
|---|---|---|---|
| a block's underside | hung | the top row just under it, master `height - 1` lower | two steel rods from the housing up to the first block above, at most 16 |
| the ground's top | post | the board's bottom `POST_RISE` (2) blocks up | one post (3x1) or two at the end columns (5x2), down to the first solid block; the post cells are parts, so the posts are solid |
| a wall's side | wall | the clicked cell, facing out of the wall | flat against the wall, one-sided |
| any (totem) | floor | the clicked cell | plinth, body, name panel, map, arrival panel |

The board faces the placer except on a wall. Every cell, the master's included, must be air or
replaceable and editable. Otherwise nothing is placed and the action bar names the cell in the way
(`csm.transit.arrival_board.blocked`). A `/setblock` of the master fills whatever cells are free.

### Data (`BusStopInfo`, saved on the master)

| Key | Type | What |
|---|---|---|
| `ag` | byte | agency: `BoardAgency` ordinal, CITYLINE 0 .. EMBERLINE 3, METRO 4, CUSTOM 5; unknown reads as CITYLINE |
| `an` | string | custom agency name, at most 16 |
| `ac`, `al` | int | custom agency ground and lettering colours, 0xRRGGBB |
| `sn` | string | stop name, at most 32 (the longest live name is 26) |
| `dr` | string | direction line, at most 24; empty means there is no second page |
| `rt` | string | the board's own routes as typed, at most 24, read with `TransitRoute.parseLine` (so `B 30` works); empty lists the nearest stop's |
| `dt` | list of strings | a destination typed for each route, by its place in the routes listed, up to 6 of at most 16; blank shows none. The old `ds` switch (generic destinations) is ignored when read and dropped when written |
| `cl` | bool | closed: STATION CLOSED replaces the route lines |
| `ts` | bool | two-sided; absent means "as the mount suggests" (two-sided unless on a wall). A wall board is always drawn one-sided |

Text is printable ASCII only: the setters take anything else out. Every value goes through
the same setters whether it comes from a save, the packet or the GUI, so the caps hold everywhere.

**Editing.** An empty-handed click on any cell opens `GuiBusStopInfo` (GUI id 80, through
`TransitGuiProvider`). It has an agency button (shift-click steps back), name and hex colour fields
for a custom agency, fields for the stop name, direction and routes, a destination field per
route, toggles for closed and two-sided, and Save. Each destination field is labelled with the
route the routes field reads at that moment (`B 30` shows a B field and a 30 field). With no
routes typed they are numbered #1 to #6, the nearest stop's routes in order. A destination
belongs to its place in the list, so reordering routes means moving destinations too. Save sends one `BusStopInfoPacket`, which is Transit channel
discriminator 2, appended after the fare packets. The packet follows "Network safety": bounded
reads of 128 bytes per string, at most 6 destinations, an unknown agency rejected while decoding, `mayEdit` first
(reach, and allowed to change blocks there), work on the server thread, and the caps applied again
through the setters. No other permission is needed, as for the other sign editors.

### Agreeing with the stop and the boards

The board looks up the nearest stop source (`IBusStopSource`: a stop flag, or a full-size pole's
flag) through the departure boards' own `BusStation` lookup. It must be within 32 blocks across
and 8 up or down, and it must list at least one route. A full-size flag's upper cell is a bay with
no routes and is passed over. The source's column seeds `BusDepartures.minutesToNext`, so the pole,
this board and a departure board count down the same buses. With no source in reach, the board's
own column seeds the countdown. A board with no routes of its own lists that source's routes. One
line per route shows the next bus: `n mins`, `1 min`, or `DUE` under a minute. With no routes at
all it shows `N/A mins`.

### Pages and sizes

`ArrivalBoardText` builds the words and is pure and unit-tested. The route pages come first, then
the direction page if there is a direction line. Pages turn every
`TileEntityBusArrivalDisplayRenderer.PAGE_TICKS`, and every board turns in step. Routes per page:
the 3x1 shows 2 under its header, the 5x2 up to 6, and the totem's panel 3 in compact form (no
header, the route id alone, the direction page on two lines). More routes turn over more pages.

The text is as large as the screen's line slots allow, with at least 3 slots so a two-route board
reads big, as the live ones do. It is also as narrow as the widest line of any page needs, so it
keeps one size through the pages. A line still too long at 55% of the slot's size is cut. The
header is in the agency's screen colour: a built-in agency's text colour, METRO white, or the
brighter of a custom agency's two colours. The route lines are the small display's amber. The
totem's name panel is painted in the agency's sign ground, with the stop name in its lettering
colour; a long name splits onto two lines.

### Rendering and its cost

- **Geometry** (housing, agency band, dark screen, rods, posts, the totem's body) is one
  `CsmSharedDisplayLists` list per look. The key is size and kind, sidedness, mount, rod and post
  length in sixteenths, and band colour. It is drawn on `white1px` with colour and shade per
  vertex, so the list holds no atlas UVs to go stale on a re-stitch. The world light at the master
  is set as the lightmap before the call. The totem's map (`network_map` on the block atlas) is one
  or two quads drawn each frame.
- **Text** is one flat `POSITION_TEX_COLOR` list per board per page, in a `CsmDisplayListCache`
  under the page number. Each list is recompiled when its content key moves (the data's version,
  the looked-up stop, and the minute on route pages). A stale list waits for `CsmCompileBudget`; a
  missing one compiles at once. It is drawn fullbright, with `resetColor()` after. A two-sided
  board replays the same list turned half round. The lists are released in `invalidate()` and
  `onChunkUnload()`.
- **Per frame there are no world queries.** The stop lookup, the rod and post lengths, the light,
  the facing and mount, and the render box are cached on the tile entity. They are refreshed at
  most once a second, and at once after an edit. `getBakedModelKey` is constant, so an edit's sync
  never rebuilds a chunk section. The renderer is global (like the large flight board), so the
  board's far end stays drawn when the master's section is culled, within
  `CsmPerformance.capRenderDistanceSq(96²)`.
- **Measured:** measured 2026-11-16 in Bus Station Demo: about 14 boards in view (ten two-sided 5x2 on posts, four others), with daylight and the camera fixed and 10 s per sample. `renderWork` was 1.30 ms mean with the ten removed, and 1.39 and 1.36 ms with them. That is about 6 to 9 µs per two-sided 5x2 board.

### Traps

- **The part's step chain must reach the master within 16 steps** (`MAX_STEPS`). A wider board
  needs a bigger bound.
- **Two-sided is tri-state on purpose.** A board that was never set follows its mount, so a
  `/setblock` wall board comes up one-sided.
- **`BusStation` keeps zero-route sources as bays.** The board skips them, but the departure
  boards still number them.
- **The 3x1 screen is about 10 px tall.** Three slots give about 2.4 px text, legible from a few
  blocks. Do not add slots there.
- **The rods' ceiling is looked for above the master's column only.** On a 3x1 or 5x2 the rods stand at the end columns. A board hung under a single block (not a deck) draws its rods past that block's sides. The item always hangs under the clicked block, so this shows only with `/setblock` or a one-block ceiling.
- **The dot-matrix comma is given its tail by hand.** `CsmFontRenderer.applyDotMatrix` samples
  a dot at each square's middle, and a comma's thin tail fell between samples, so it read as a
  full stop. The comma's cell gets two tail dots (`addCommaTail`), and no other cell changes
  (`CsmFontRendererDotMatrixTest`).
- **The screen, map and text stand 0.2 px apart** (`SCREEN_LIFT`, `TEXT_LIFT`), the depth
  rule for faces read up to about 100 blocks away. Closer layers z-fight at the 96-block draw
  distance.
- **The masters' block model is empty** (particle only), as is the part's, which is
  `INVISIBLE`. Whether block-breaking cracks show on a master has not been checked in game
  (`PERFORMANCE_AND_SECURITY.md` expects an empty model to lose them).

### Prices

`TransitFabricatorRules`: 3x1 is 2 LED modules, a control board and 2 sheet metal. 5x2 is 4 LED
modules, a control board and 3 sheet metal. The totem is an LED module, a control board, 2 sheet
metal and concrete mix. `audit_fabricator_costs.py` mirrors these. The part is in a hidden tab, so
the Fabricator never lists it.

## Station and platform fit-out

Twenty-nine blocks in `transit.platform`, all drawn by `gen_transit_platforms.py`, with three
sounds from `gen_transit_sounds.py`.

### Made to complement RCMC

The set is designed to fit out stations for **RCMC** (Rails & Coasters: Minecraft), the author's
own train mod, and never to repeat it. RCMC already has the station itself: its **Station
Platform** and **Platform Edge** blocks (decking laid at exactly a metro car's floor height, the
edge carrying its own tactile strip), the Station Line Map sign, the Arrival Board, the Station
Speaker, the operator panel and line desk, and spline track with catenary, switches and
signalling. So Transit has no platform or edge block, no speaker, no arrival board for platforms
(its departure boards, below, are for bus stops and bus concourses), and nothing laid
along the track: RCMC's track is splines, not blocks, and a block-aligned third-rail cover or
buffer stop would clash with it. What is here is the fit-out an RCMC station lacks.

**Clearance.** A metro car in RCMC is 3.8 blocks wide (1.9 either side of the track's centre)
and its roof stands about four blocks above the platform surface. Keep furniture (benches, bins,
help points, validators, columns) at least a block back from the platform edge, hang signs and
clocks over the platform rather than the track, and keep a canopy over the platform: nothing here
checks, so a sign hung over the track will be driven through. The tactile paving is the one piece
meant for the edge itself: a one-pixel overlay, below any car.

| Block | Registry name | Class |
|---|---|---|
| Tactile Paving (Warning or Guidance; Yellow or Grey) | `csm:tactile_warning_yellow` and the other three | `BlockTactilePaving` |
| Platform Bench | `csm:platform_bench` | `BlockPlatformBench` |
| Platform Perch | `csm:platform_perch` | `BlockPlatformRun` |
| Help Point | `csm:platform_help_point` | `BlockPlatformHelpPoint` |
| Station Emergency Point | `csm:station_emergency_point` | `BlockPlatformHelpPoint` |
| CCTV Dome Camera, CCTV Camera (Wall Bracket) | `csm:platform_cctv_dome`, `csm:platform_cctv_camera` | `BlockPlatformFixture` |
| Platform Clock; (Large); (Large, Wall) | `csm:platform_clock`, `_large`, `_large_wall` | `BlockPlatformClock` |
| Platform Litter Bin (Clear Bag) | `csm:platform_litter_bin` | `BlockPlatformFixture` |
| Platform Number Sign | `csm:platform_number_sign` | `BlockPlatformNumberSign` |
| Hanging Sign (To Trains, Exit, Line Bullets) | `csm:platform_sign_to_trains`, `_exit`, `_lines` | `BlockPlatformFixture` |
| Gap Warning Sign | `csm:platform_gap_sign` | `BlockPlatformFixture` |
| Station Name Sign | `csm:station_name_sign` | `BlockStationNameSign` |
| Network Map Board | `csm:station_network_map` | `BlockPlatformFixture` |
| Station Wall Tile (White, and a Band in each agency's colour) | `csm:station_tile_white`, `csm:station_tile_band_<agency>` | `BlockFactory` (`STATION_TILE`) |
| Platform Column (Tiled, Steel) | `csm:platform_column_tile`, `csm:platform_column_steel` | `BlockPlatformColumn` |
| Platform Column (Number Band) | `csm:platform_column_number` | `BlockPlatformColumnNumber` |
| Platform Canopy | `csm:platform_canopy` | `BlockPlatformCanopy` |
| Ticket Validator | `csm:platform_validator` | `BlockPlatformValidator` |

### Tactile paving

One-pixel overlays laid on any solid floor, as vanilla carpet is, RCMC's platform decking
included: truncated warning domes and directional guidance bars, in yellow and in grey with
stainless studs. The class follows Building's floor finish, copied rather than shared (a module
names only Core and the modules it requires): it stores only `axis`, the way the player faced,
and comes up when its floor goes.

A floor of it shows no repeat. Each texture is drawn twice, every dome or bar a little different,
and the blockstate picks one of the two drawings and a turn per block position. The domes sit
centred in 2 px cells on a square grid, so a quarter turn leaves the grid where it was; the bars
run the way they were laid and turn only end for end, their segments on a 32-texel period that
divides the texture, so a run of blocks has no seam.

### Furniture

Every piece faces the player who places it; a wall piece has the wall behind it.

- **Bench** (`BlockPlatformBench`): two perforated steel seats a block on a beam on one
  pedestal, with armrests between and at the ends. Benches side by side facing the same way join:
  the beam runs through, an armrest stands at every joint, and the end armrests are drawn only at
  the bench's ends. Rows turn L and T corners by themselves, as stairs do (#428): the bench keeps
  one `shape` property (Core's `CsmRunShape` from `CsmRunCorners`, actual state; see
  BLOCK_AND_ITEM_BASE_CLASSES.md "Runs that turn corners") in place of `left` and `right`, and
  where two rows meet at right angles the corner block is a **corner table** (perforated steel
  top on a leg at the meeting of the two beams) with a length of beam out to each side it joins:
  behind it for an outside corner, in front for an inside one, and along its own row unless the
  row stops there, the table being its end. Each corner is drawn turning right and mirrored for
  left, at the bench's own facing. Rows facing opposite ways (back to back or side by side) never
  join. A click sits the player in the nearer seat through Core's `EntityCsmSeat`, one person a
  seat; a corner table is not sat on, and its box covers the block across. Only the facing is
  stored, so saved worlds load unchanged; 16 states became 48. It is a platform bench, not Parks'
  timber park bench.
- **Perch** (`BlockPlatformRun`): a lean rail, a padded bar tilted forward over a stainless rail
  on one post a block, joining the same way, capped only at its ends. It stays a straight run
  (`left`, `right`): its pad is raked, and a raked element cannot be cut and mitred into a corner
  from boxes.
- **Help point** (`BlockPlatformHelpPoint`): a column two blocks tall under a lit HELP POINT
  header (light 4), with a green information button over a speaker grille and a guarded red
  emergency button. A click plays `help_point_chime`, three struck bars rising, and says on the
  action bar who is answering; a click on the front below 12.6 px (`HELP_SPLIT_Y`) is the
  emergency button, and its chime is pitched lower. Both buttons are in the column's lower block
  on purpose: a click reaches only the block the player's aim passes through, so anything drawn
  in the space above (the header) cannot be clicked. The **emergency point** is a red wall cabinet
  (a lit EMERGENCY header, a phone handset, an extinguisher behind glass) whose every click is an
  emergency call. Nothing is sent anywhere: a help point is a place, not a service.
- **CCTV**: a dome on a short pipe from the ceiling, and a bullet camera on a wall bracket tilted
  down the platform. Decoration.
- **Clock** (`BlockPlatformClock`, `TileEntityPlatformClock`,
  `TileEntityPlatformClockRenderer`): a double-faced clock hung from the ceiling, its drum and
  dials baked, its hands the renderer's -- the world's time on both dials, four untextured quads
  a frame, the Residential wall clock's approach. The dials stand the same distance either side
  of the block's middle, so the back dial is the front one turned half round.
  **Large clocks** (#300): `platform_clock_large`, the same double-faced drum with a dial about
  two blocks across (1.7), hung as far below its cell as a model may reach, and
  `platform_clock_large_wall`, single-faced with its back to the wall. Both dials are backlit
  (drawn unshaded, the block gives light 9) so they read in a dim hall. The block carries its
  dial geometry (middle, front face, hand scale, one or two faces), written into the tab line
  by `gen_transit_platforms.py` from the numbers the model is drawn with, and the renderer
  scales the hands by it; a large clock's render box and draw distance (96 blocks) grow with it.
  Three blocks across would not fit: a block model reaches at most a block past its cell.
- **Litter bin**: the clear-bag bin stations use, a steel hoop on a post holding a see-through
  bag (translucent layer) under a lid ring.

### Signs

- **Platform number sign** (`BlockPlatformNumberSign`): PLATFORM over a big number, hung on two
  rods, printed on both faces. A click steps the number 1 to 20 and round, a sneaking click back;
  the action bar says the new number. The number is kept by `TileEntityPlatformSign` and read as
  actual state (`number`), and the blockstate swaps the face texture: the aisle sign's pattern,
  shared with the column band and the name sign through `PlatformSigns`.
- **Hanging wayfinding signs**: TO TRAINS and EXIT with an arrow, and a strip of line bullets
  (1, 4, 7 and E, in the four agencies' colours). The back face is read mirrored so it reads the
  right way round, and a sign with an arrow has its own back art with the arrow reversed, so from
  either side it points the same way in the world.
- **Gap warning**: a yellow wall sign, CAUTION, a figure stepping from the platform into the car,
  STEP OVER THE GAP. The wording is invented, as every phrase here is.
- **Station name sign** (`BlockStationNameSign`): a porcelain-enamel panel, white on navy, set on
  the wall. A click steps through ten invented names (Alder Park, Civic Square, Foundry Row,
  Harbor Lights, Kestrel Hill, Lantern Quay, Millstone, Orchard End, Saxton Cross, Willow Bend),
  kept in the same order in `BlockStationNameSign.NAMES` and the generator's `STATION_NAMES`.
- **Network map board**: a framed wall map of a generic network, four lines in the agencies'
  colours over a river and a park, interchanges, a "you are here" dot and a legend of bullets,
  with no place names: the city is whatever the player builds.

### Architecture

- **Station wall tile** (`STATION_TILE` in `CsmTabTransit`): full blocks of glazed subway tile in running bond,
  plain white, or with a frieze course in CITYLINE teal, RIVERWAY orange, VERDANT green or
  EMBERLINE red between two dark liners, on the sides at the same height on every block, so a
  row is one unbroken band.
- **Columns** (`BlockPlatformColumn`): tiled square or painted steel octagon, one block of shaft
  at a time. Stacked, they read as one column: `up` and `down` (actual state) draw the plinth
  only at the foot and the capital only at the head. The **number band column**
  (`BlockPlatformColumnNumber`) is the tiled column with a navy band carrying PLATFORM and its
  number on all four faces, stepped by clicking like the number sign; its band is one model per
  number (children of band 1 naming their texture), picked by the multipart blockstate.
- **Canopy** (`BlockPlatformCanopy`): a steel roof one block at a time, set on columns (the deck
  lies at the foot of its block, so it rests on the column below). Canopies join on all four
  sides, the fascia drawn only round the outside (world sides, actual state); a light strip on the
  white soffit runs along `axis`, the way the player faced, and gives light 11.

### The ticket validator

`BlockPlatformValidator` is a tap post for a platform or a station without gates. Held to it, a
Fare Ticket is used up and a Transit Card gives up one trip, exactly as at a fare gate (the same
items and `ItemTransitCard.consumeTrip`); the screen shows a green tick and `validator_accept`
beeps, or a red cross and `validator_deny` sounds for a card with no trips or anything else, and
the action bar says why. The screen (`light`: 0 idle, 1 accepted, 2 refused, stored in the two
bits above the facing) goes back to idle after 30 ticks by a scheduled tick; lit, it gives light
5. While the tick shows it takes no other fare, so holding the button down pays once. Validating
opens nothing: pairing a validator with a gate or RCMC's doors is the builder's business.

### Traps

- **Tactile paving is an overlay, not a floor.** It stands on the floor block, in the block above
  it, as carpet does; set in place of the floor it leaves a hole under a one-pixel plate.
- **A click reaches only the block the aim passes through.** The help point's buttons and the
  validator's screen are in the lower block for that reason; anything drawn in the space above a
  block cannot be clicked.
- **The name list is written twice.** `BlockStationNameSign.NAMES` and the generator's
  `STATION_NAMES` must stay in the same order: the saved value indexes both.
- **Keep clear of the train.** Nothing checks RCMC's clearance (Made to complement RCMC, above):
  a sign or a clock hung over the track is driven through.

### Prices

`TransitFabricatorRules`: tactile paving and wall tile a concrete mix; the help and emergency
points a control board, a sounder driver and sheet metal; CCTV an optical sensor and sheet metal;
the validator a control board, an LED module and sheet metal; the clock a control board and sheet
metal; the canopy two sheet metal and an LED module; a column a pole section and a concrete mix;
the signs a sign blank and a fastener kit; the bench, perch and bin two sheet metal and a
fastener kit. `audit_fabricator_costs.py` mirrors the branches.

## Stations

Thirteen blocks in `transit.station`, all drawn by `gen_transit_stations.py`: a subway entrance
built to size, an open stair entrance with lit globe lamps, the fare line's railing and service
gate, line bullets and the station agent's booth counter. No sounds. Like the platform fit-out,
the set complements RCMC rather than repeating it.

| Block | Registry name | Class |
|---|---|---|
| Station Entrance Glass | `csm:station_entrance_glass` | `BlockStationGlass` |
| Station Entrance Roof (CITYLINE, RIVERWAY, VERDANT, EMBERLINE) | `csm:station_entrance_roof_<agency>` | `BlockStationEntranceRoof` |
| Station Entrance Globe Lamp | `csm:station_entrance_globe` | `BlockStationGlobe` |
| Station Entrance Railing, and with a Name Plate | `csm:station_entrance_railing`, `_railing_sign` | `BlockStationRailing`, `BlockStationRailingSign` |
| Fare Line Railing, and with a Paid Area Plate | `csm:station_fare_railing`, `_railing_sign` | `BlockStationRailing` |
| Fare Line Service Gate | `csm:station_service_gate` | `BlockStationGate` |
| Line Bullet | `csm:station_line_bullet` | `BlockStationLineBullet` |
| Station Agent Booth Counter | `csm:station_booth_counter` | `BlockStationBoothCounter` |

### What RCMC already has, and what is left out

RCMC has its stations' platforms and edges, the Station Line Map sign (a post-mounted diagram of
one line's stops, drawn from its line registry), arrival boards, station speakers, the coaster
operator panel and the metro line desk. So there is **no line diagram strip** here: it was on the
list, and it would be RCMC's line map sign drawn again without the data behind it. There are
**no "to trains" or "to street" signs** either: the platform fit-out's hanging TO TRAINS and EXIT
signs already say both, and the author asked for no more exit signage (Life Safety has plenty).
The **booth counter** is kept because RCMC's panel and desk run the trains; a booth is where a
station sells and checks fares, and RCMC has no block for that.

### The entrance: a kiosk from pieces, and an open stair

Two entrances, because the two real kinds are built differently and each is simple:

- **The kiosk** is built block by block from two pieces, in the container's pattern
  (`BlockSiteShell`: each block draws its outside only where its neighbour is not part of the
  same thing), not the job trailer's. The trailer has to tell inside from outside by looking up
  and down eight blocks for a floor and a roof, because its walls look different on each side. A
  kiosk's walls do not: glass is glass from both sides, and a roof's only outside is its edge. So
  nothing looks further than the next block, nothing is stored but the name board, and no render
  updater is needed.
  - **Glass** (`BlockStationGlass`) joins as a pane does, toward more glass, a booth counter whose
    run lies that way, or a solid face (`north`..`west`, actual state). A slim post stands at
    every block, a mullion a metre, which is how a kiosk's framing reads. `up` and `down` say
    whether the wall carries on, so the head rail and the stainless kick plate are drawn only
    where it stops: two blocks of glass are one pane. A lone block is drawn as a panel along x.
    Translucent layer. Collision is the pane's, post and arms, a block tall.
  - **The roof** (`BlockStationEntranceRoof`, one per agency) follows the platform canopy's rule:
    a deck at the foot of its block, so it rests on the glass below, joining on all four sides,
    with the agency's fascia (its colour and accent line) drawn only round the outside. It joins a
    roof of any agency. A square soffit light is always on (light 11).
  - **The name board**: a click with an empty hand steps a roof block's board through none,
    SUBWAY, METRO and the station name sign's ten names (`StationLegends`); a sneaking click
    goes back. The board stands on the fascia on every outside side of that block, so set the
    middle of the front to the station's name and the corners to SUBWAY. The value is the
    platform signs' `TileEntityPlatformSign`, read as `legend` (1 is no board). The roof has no
    facing: which side is the front is only which side a board is wanted on.
  - The **stair** is vanilla stairs dug down under the kiosk: the walls stand on the rim of the
    stair well, open at the front.
- **The open stair** has no roof at all, only a railing round the well and a lamp either side of
  the mouth. The **railing** (`BlockStationRailing`) is a vanilla fence (it joins other iron
  railings, the service gate, the globe lamp and solid faces, collides a fence's 1.5 high, and
  takes a lead), painted cast iron with a ball on each post. The **name plate** railing
  (`BlockStationRailingSign`) is the same with a plate on both faces, stepped through the same
  legends (SUBWAY first). The plate is drawn only on a straight run, since a plate across a
  corner has nowhere to hang.
- **The globe lamp** (`BlockStationGlobe`) serves both: a cast-iron post with an opal globe, two
  blocks tall from one block, always lit. Transit may not use Lighting's light logic, so, like the
  airfield lights, the globe glows from its texture (an `_e` companion, drawn by OptiFine or by
  Core's `CsmEmissiveOverlay`, faces
  unshaded) and the block gives light 14. A click steps it green, red, white (in the metadata).

### The fare line

- **Fare line railing**: the same fence class in brushed stainless at 16, the fare gates' cabinet
  height, with rails and balusters on two-pixel centres. It **joins the fare gates**. A gate stands
  one block up with its cabinet drawn down into the floor-level cell, which is air, so the railing
  looks past it for a gate whose box reaches down over that cell, directly above it or up to two
  further along (the ADA gates reach past their cell), and whose lane runs across the railing.
- **Paid Area plate**: the stainless railing with a yellow PAID AREA / FARE REQUIRED plate on
  both faces, again only on a straight run. No floor marking was made: a stencil on one block does
  not read, and floor paint is the road mod's business.
- **Service gate** (`BlockStationGate`): a vanilla fence gate, in the picket gate's pattern. A
  click opens it away from the player, redstone opens it, open it is walked through, and the
  railings join it. It is stainless with a SERVICE GATE plate on both faces; open, the leaf swings
  a quarter about its hinge and reaches past its block, as a real leaf does. It checks no fare:
  which side is paid is the builder's business. It is not labelled as an exit (no exit wording,
  as above).

### Line bullets

`BlockStationLineBullet`: a round enamel plate on the wall, a disc in the line's colour with a
white rim and its letter or number. A click steps through sixteen invented lines, a sneaking click
back (`PlatformSigns`, the value in `TileEntityPlatformSign`). The first four are the platform line
strip's (1, 4, 7, E in the agencies' colours), each with a sister line in the same colour (2, 5, 8,
F), then A and C (blue), K (purple), M (magenta), S (grey), T (brown), X (yellow, black glyph)
and Z (navy). The plate is an octagon set in a little behind a round face texture whose corners
are clear, so it reads round; its edge reads a patch of the disc's own colour.

### The booth counter

`BlockStationBoothCounter`, facing the player who placed it (the customer's side): a stainless
front with the STATION AGENT plate, a ledge with the deal tray, glass from the ledge up with a
speaking grille, and the agent's shelf behind. It is one straight run across its block, in line
with the entrance glass, so glass stacked on it is the booth's window and glass beside it the
booth's walls; a roof (or a ceiling) and a door close it. It does nothing: the fare machine sells.

### Traps

- **A plate on a railing must be thicker than the post.** The first plates were thinner than the
  entrance railing's post, which cut through the middle of the name ("SU|BWAY"). They are 2.6
  thick now, round a 2.2 post.
- **The lists are written twice.** `StationLegends.LEGENDS` (built from
  `BlockStationNameSign.NAMES`) and the generator's `LEGENDS` (from `STATION_NAMES`) must agree in
  order; so must `BlockStationLineBullet.LINES` and the generator's `LINES`, and
  `BlockStationGlobe.Colour` and `GLOBES`.
- **The roof's `legend` counts one more than the railing's.** Roof 1 is no board and 2 is
  SUBWAY; railing 1 is SUBWAY. The generator's board and plate models are numbered by legend, the
  rules by value.
- **The swung gate keeps its plate's uv.** The open leaf's faces take their uv from their new
  place, except the plate's picture, which keeps its window (north turns to west, whose u runs the
  same way over the swung leaf).
- **A fascia's top reads one flat texel.** Two fascias overlap at a roof's corner; reading one
  texel makes the overlap one colour, so it cannot be seen to fight (the octagon caps' trick).

### Prices

`TransitFabricatorRules.station`: glass a sheet metal and two glass panes; a roof two sheet metal
and an LED module; the globe lamp a pole section, a lens assembly and an LED module; a railing a
sheet metal and a fastener kit, with a sign blank more for a plate; the service gate two sheet
metal and a fastener kit; a line bullet a sign blank; the booth counter two sheet metal, two glass
panes and a fastener kit. `audit_fabricator_costs.py` mirrors the branch.

## Airports

Twenty-eight blocks and one item in `transit.airport`, and the large hanging sign in
`transit.wayfinding`, all drawn by `gen_transit_airport.py`, with one sound (`kiosk_print`) from `gen_transit_sounds.py`. Every airline, flight number and city is
invented, and every pictogram generic (a plane, a suitcase, a bus, a taxi).

### Terminal only

These are the pieces inside a terminal: check-in, the queue, security, the gate, the boards,
baggage claim and carts. There are no aircraft; the airside pieces (jet bridges, ground equipment
and airfield lights) are below, under Airside. Two things a terminal needs come from other modules rather
than being drawn again:

- **The walk-through metal detector** is Life Safety's (`metal_detector`, in Emergency Services),
  which already works: it alarms and lights red on a player carrying metal. An airport one was
  built and cut before release, because it was the same block under the same name.
- **Duty-free and cafe fit-out** is Furnishings' Market & Store tab (shelving, coolers, the
  checkout, the counters).

Transit cannot name either module (it may reference only Core and Roads), so these meet only in
the world: an install without Life Safety simply has no detector.

| Block | Registry name | Class |
|---|---|---|
| Check-In Desk | `csm:airport_checkin_desk` | `BlockCheckinDesk` |
| Bag Drop Scale | `csm:airport_checkin_scale` | `BlockBagDropScale` |
| Gate Desk | `csm:airport_gate_desk` | `BlockAirportCounter` |
| Self Check-In Kiosk | `csm:airport_self_checkin_kiosk` | `BlockSelfCheckinKiosk` |
| Large Self Check-In Kiosk | `csm:airport_self_checkin_kiosk_large` | `BlockSelfCheckinKiosk` |
| Queue Stanchion (Black Belt, Blue Belt) | `csm:airport_queue_stanchion_black`, `_blue` | `BlockQueueStanchion` |
| Security X-Ray Scanner | `csm:airport_xray_scanner` | `BlockSecurityLine` |
| Security Roller Conveyor, Divesting Table | `csm:airport_security_roller`, `csm:airport_divest_table` | `BlockSecurityLine` |
| Security Trays (Stack), Security Tray (With Belongings) | `csm:airport_security_trays`, `csm:airport_security_tray_items` | `BlockSecurityTray` |
| Boarding Pass Scanner | `csm:airport_boarding_pass_scanner` | `BlockBoardingPassScanner` |
| Body Scanner, Body Scanner Monitor | `csm:airport_body_scanner` (hidden: `_clear`, `_alarm`), `csm:airport_body_scanner_monitor` | `BlockBodyScanner`, `BlockBodyScannerMonitor` |
| Airport Seating (Black, Blue, Brown, Orange, Tan, Charcoal), Airport Seating Table | `csm:airport_seating_black`, `_blue`, `_brown`, `_orange`, `_tan`, `_charcoal`, `_table` | `transit.platform.BlockPlatformBench` |
| Flight Information Board (Departures, Arrivals) | `csm:airport_flight_board_departures`, `_arrivals` | `BlockFlightBoard` |
| Large Flight Board (Departures, Arrivals) | `csm:airport_flight_board_large_departures`, `_arrivals` | `BlockFlightBoardLarge` |
| Split-Flap Board (Departures, Arrivals, Gate) | `csm:airport_split_flap_departures`, `_arrivals`, `_gate` | `BlockSplitFlapBoard` |
| Baggage Carousel | `csm:airport_baggage_carousel` | `BlockBaggageCarousel` |
| Gate Sign | `csm:airport_gate_sign` | `BlockGateSign` |
| Airport Sign (Gates, Arrivals, Check-In, Baggage Claim, Ground Transport) | `csm:airport_sign_<name>` | `transit.platform.BlockPlatformFixture` |
| Large Hanging Sign | `csm:airport_wayfinding_panel` | `transit.wayfinding.BlockWayfindingPanel` |
| Luggage Cart | `csm:airport_luggage_cart` | `transit.platform.BlockPlatformFixture` |
| Luggage Cart Rack | `csm:airport_cart_rack` | `transit.platform.BlockPlatformRun` |
| Boarding Pass (item) | `csm:boarding_pass` | `ItemBoardingPass` |

Every model faces north as the platform fit-out's do: a counter's customer side, a sign's front
and a monitor's screen look north, a wall piece has its wall at z = 16, and every piece faces the
player who places it. The element helpers are `gen_transit_platforms.py`'s.

### The schedule

`FlightSchedule` is the whole airport's timetable, and it is a function of the world's clock and
nothing else: it saves nothing, sends nothing, and every board, kiosk and scanner in the world
agrees. Each list (departures, arrivals) has a flight every 20 minutes of the day, 72 a day, the
same flights every day as an airline timetable repeats. A flight is made from its slot's place in
the day by a hash: its airline (one of four: KESTREL AIR, LANTERN AIRWAYS, WILLOWJET, SAXTON
AIRLINES), number, city (sixteen invented, PORT VESTA to ST AUBREN), gate (A1 to D20), its time a
few minutes into its slot, and now and then a 30-minute delay (about one in nine) or a
cancellation (about one in thirty). A slot is counted from the world's first 6:00 as a `long`, so a
boarding pass names its flight by slot for as long as anyone keeps it.

The schedule runs on the **world's time of day**, the one the platform clock shows, so the boards
agree with the clocks and the sun. That makes an airport busy: a game hour is 50 real seconds, so
a flight leaves every 17 seconds and the rows roll up the board about that often. The statuses
follow from the minutes left: BOARDING under 45, FINAL CALL under 20, GATE CLOSED under 10, then
DEPARTED for ten minutes; arrivals are ON TIME, LANDING under 15, LANDED for twenty. A world with
the daylight cycle off stops the boards, as it stops the clocks.

### The flight information boards

`BlockFlightBoard` is a slim landscape monitor against the back of its block: on a wall, or on two
rods to the block above when there is no wall behind it (`hung`, actual state; not under another
board). Its bezel and the screen's texture (the DEPARTURES or ARRIVALS header and the row bands)
are baked. `TileEntityFlightBoardRenderer` draws the rest, a board being one quad and two list
calls a frame (its own list and the clock's):

- **The screen, lit.** The same texture again, a hair in front, fullbright, one quad from the
  block atlas, so a board glows at night like a screen rather than going dark with the room.
  Beyond the renderer's range (48 blocks) only the baked screen shows.
- **The board's list.** The column heads and the rows are one flat display list per board
  (`CsmDisplayListCache` "flight boards"): every glyph quad of every piece of text (a row's time,
  flight, city and gate in white, its remark in its colour, the heads), placed in its column and
  scaled into the screen's sixteenths and coloured per vertex, in one draw
  (`CsmFontRenderer.addString(buf, text, x, y, ox, oy, scale, rgb)`). Following "Display lists:
  one texture, no cached state", it holds the font atlas's geometry only; the atlas, the depth
  mask and the fullbright lightmap are set outside it, and `GlStateManager.resetColor()` follows
  the call, since its vertex colours leave GL's current colour where the state manager's cache
  does not know it. `FlightBoardPage` (on the tile entity) holds the flights and remarks last
  drawn and a version that moves exactly when they change: a flight leaves the page, a remark
  changes, the page changes. The list is compiled again, in place, only then. Every board in a
  terminal changes on the same minute, so an out-of-date list asks `CsmCompileBudget` (1 ms of
  compiling a frame, the first always allowed) and is drawn as it was until its turn, a frame or
  two later; a board with no list compiles at once. The clock, which changes every game minute,
  is a list shared by every board, one per minute of the day, drawn outside the board's.
  `FlightBoardPageTest` checks the version against the schedule minute by minute over two game
  days.
- **Why flat.** Until 2026-10-29 the board's list held calls to lists shared by every board (a
  row's white part keyed by the flight's place in the day, each remark, the heads), which cost
  next to nothing to compile but 13 µs a board to draw, nearly all of it the driver replaying the
  nested calls inside `glCallList`. A flat list costs a compile (tens of microseconds) and draws
  in one command.
- **Pages.** Boards of the same kind facing the same way side by side and stacked are a bank, read
  like text: left to right along a row, then the next row down. Each board lists seven flights
  from its page, the number of boards to its reader's left plus the whole rows above it, so a bank
  of six lists the next 42 flights. `AbstractTileEntityBankBoard` looks the page and facing up once a
  second, up to eight boards each way.

The screen's place and the bands (`SCREEN_*`, `HEADER_H`, `COLHEAD_H`, `ROW_PITCH`, `ROWS` and the
256 x 148 window) are in both the generator and the renderer: change one, change both.

### The large flight boards

Under a terminal ceiling fourteen blocks up the one-block board reads as a dot, so there is a
large one beside it (the small board is unchanged): `airport_flight_board_large_departures` and
`_arrivals`, `BlockFlightBoardLarge`, a screen built to size from cells.

- **Building it.** Cells of one board placed side by side and stacked, facing the same way (each
  faces the player who places it), join into one screen from one cell up to 8 wide and 5 tall
  (`MAX_WIDTH`, `MAX_HEIGHT`). The rules are the large hanging sign's, through the same code
  (`transit.panel.CellPanel` and `PanelLayout`, factored out of the sign): the bottom-left cell as
  read is the controller, its row's run to the reader's right the width and its column's run up
  the height, and a cell outside that rectangle is drawn as a plain bezel. Departures and arrivals
  are two blocks and never join each other. Nothing is set up and nothing is saved, so a script
  places them with `/setblock` (facing in the metadata) and needs no NBT.
- **The model.** A cell is a dark bezel slab against the back of its block (z 13..16 facing
  north) with a graphite frame on the board's outer edges only, the same four `edge_*` actual-state
  booleans as the sign (4 x 16 states). Nothing of the screen is baked: past 96 blocks only the
  bezel shows. The item shows a cell with the small board's screen on it.
- **Hanging.** Against a wall the board just sits on it. With nothing behind a column's top cell,
  the renderer hangs rods from the board's top to the first block above, as the sign's are (two, or
  one for about every four blocks, at most 24 blocks up, none with a block right on top).
- **Scale.** `TileEntityFlightBoardLargeRenderer` draws the small board bigger: the same header,
  column-head band, row pitch and text heights in the same proportions, times
  `k = 2 (height / 2)^0.75`: 1.2 for one block tall, 2 for two (the text twice the small
  board's), 2.7 for three, 4 for five, so a taller board has both bigger text and more rows. A
  board narrower in proportion than the small board at that scale is scaled down to fit its
  columns. As many rows of the scaled pitch as fit under the heads are drawn, then spread to fill
  the screen: 9 on a 2 x 1 board, 13 on a 4 x 2, 15 on a 6 x 3, 18 on an 8 x 5. (A one-wide column
  of cells is width-bound: tall and thin, it lists up to 96 rows of small text.) Extra width
  goes to the city column; time and flight keep the left, gate and remark the right, each as far
  from its edge as on the small board.
- **Pages.** A page is `rows` flights from `page x rows` in the list, as a bank of small boards
  pages. A board whose page holds fewer than 24 flights (`PAGE_FLIGHTS`) turns through enough pages
  to list 24, one every eight seconds of world time (`PAGE_TICKS`, total time, so a board pauses
  with the game), all boards in step, with PAGE n/m in the header beside the clock: a 4 x 2 board
  turns two pages of 13, a 2 x 1 three of 9.
- **The screen** is the small board's texture (`fids_departures`, `fids_arrivals`) cut into its
  bands rather than stretched whole: the header's left part (the plane and the title) at its own
  proportions, the rest of the header, the column heads' band and the two zebra row bands stretched
  across, fullbright, one draw. No texture is added.
- **The text.** The heads, the page label and the rows: a row's time and flight, its city (cut to
  the room the board's width gives it, in steps of eight font units), its gate and its remark, each
  set in the font's units at the board's scale with the small board's gaps between its words. The
  clock is a list shared by every large board, one per minute of the day, placed and scaled
  outside. The renderer is global (a board eight wide reaches past its controller's section) and
  draws to 96 blocks.
- **The board's lists.** The controller holds two lists of its own (`CsmDisplayListCache` "large
  flight boards"), one texture each: the screen, on the block atlas, compiled again when the
  board's size or list changes or the atlas moves its sprite (the sprite's corners are kept to
  compare); and the text, on the font atlas, one flat list of every glyph quad placed and scaled
  into the screen's sixteenths and coloured per vertex, in one draw, then
  `GlStateManager.resetColor()`. The text list is compiled again in place when
  `FlightBoardPage`'s version moves (a flight leaves the page, a remark changes, the page turns,
  the board is resized), waiting its turn in `CsmCompileBudget` as the small board's does: every
  paged board turns on the same tick. The clock stays outside. Both lists are released with the
  controller's tile entity (removal, chunk unload) and on disconnect, and stay two whatever the
  board's size, well inside the cache's soft bound.
- **What it cost, and why flat.** Placing the text one shared list at a time, a push, a
  translation, a scale, a colour and a call each (about 55 calls on a 4 x 2 board), measured about
  100 µs a board in 2026-10; a board list holding those calls, about 45 µs, nearly all of it the
  driver replaying the nested calls inside `glCallList`. The flat list draws in one command.
- **What it costs.** A non-controller cell, two block lookups a frame. A controller, the rods, the
  screen's list, the text list and the clock's. Measured 2026-10-29 at 5.1 to 6.5 µs a board,
  1 x 1 to 4 x 2 (57 drawn live); a compile, 80 to 400 µs, once a minute or a page turn, spread
  over frames by `CsmCompileBudget`.

### The split-flap boards

A Solari board for a period terminal or station: a black housing of flaps, a character a flap,
that turn with a clatter when what the board says changes. `airport_split_flap_departures`,
`_arrivals` and `_gate` are one class (`BlockSplitFlapBoard`) and do not join each other.

- **Built to size, as the large flight board is.** Cells placed side by side and stacked, all
  facing the same way, 1 x 1 to 8 x 5 (`CellPanel`, `PanelLayout`): the bottom-left cell as read
  is the controller, the frame is on the board's outer edges only (`edge_*`, actual state), and a
  board with nothing behind it hangs on rods, through light-up air, from the ceiling.
- **The flaps are one size.** 2.2 by 3.5 sixteenths a flap, 1 clear inside the frame
  (`SplitFlapText.PITCH_X`, `PITCH_Y`, `MARGIN`), so a bigger board has more of them:
  `cols(width)` is 6, 13, 20, 28, 35, 42, 50, 57 and `rows(height)` 4, 8, 13, 17, 22.
- **What it says** (`SplitFlapText.grid`, plain Java with a test). A departures or arrivals board
  heads its columns on the first row and lists `FlightSchedule` under it, the same flights the
  LCD boards list. The columns come with the width (`columns`): the city alone on one block; the
  time and city on two; the gate from three; the remarks from five; the flight number from six.
- **The gate board is a strip of one row** (`STRIP_HEIGHT` 5.4 sixteenths) along the top of its
  block, so it meets rods from a ceiling and sits under a soffit over a gate desk. Its cells
  join only side by side (`PanelLayout`'s `singleRow`; a strip above or below is another
  board). It shows the next flight from its gate that has not left, "KS 482 SILVERMOOR" on
  three blocks, with the time from four and the remark from six.
- **Rows of its own.** Give a board rows and it shows them instead, as written, in capitals, a
  character a flap, cut at the board's edge. An empty-handed click on any cell opens the editor
  (`GuiSplitFlapBoard`, GUI id 81, saved by `SplitFlapBoardPacket`, reach the only permission):
  letters white or yellow, frame black, bronze or grey, a gate board's gate, and the rows, six
  to a page. From a command, on any cell of the board:
  `/blockdata x y z {rows:["WELCOME TO ALTO","","GATE CHANGES  SEE AGENT"],yellow:1b,frame:1,gate:32}`.
  `rows:[]` gives the board back to the schedule; `gate` is 1 to 80 (A1 to D20, B12 is 32).
  Every cell holds a copy of the settings (`TileEntitySplitFlapBoard.spread`: what one cell is
  given, by the editor or a command, the rest are given too, and a cell placed against a board
  takes the board's), so the board keeps them whichever cell is its controller; a command
  written to a cell tells from a chunk load by the tile entity having a world.
- **A gate with no flight today borrows one.** There are 80 gates and 72 departures a day, so
  most days some gates have none: such a gate board shows one of the next six flights that have
  not left, picked by the gate's number, rather than a blank board.
- **The flip is the `HIGH` graphics mode's.** On `HIGH` a change turns each changed flap through
  its drum (`SplitFlapText.FLAPS`, at most `MAX_STEPS` steps of `STEP_TICKS` ticks) to its new
  letter, each row starting `ROW_STAGGER` ticks after the one above, with the `split_flap`
  clatter, played by the client, louder the more flaps turn and not at all past 40 blocks. One
  clatter stands for every board that changes together (at most one starts in 30 ticks), and
  fewer than four flaps turning make none. Measured 2026-12-19 (dev client,
  `client_profile_rendering`): six boards of the largest size (8 x 5, 1,254 flaps each) in view
  on High, flipping as the schedule moves, cost 0.06 ms a frame together, 14 microseconds for
  the worst. A
  change arriving mid-turn carries on from where the flaps are. On `MEDIUM`, `LOW` and `CUSTOM`
  the letters change at once and nothing sounds.
- **Drawing** (`TileEntitySplitFlapBoardRenderer`, global). Two flat lists a board on its
  controller: the flaps and a coloured frame, quads on the block atlas, compiled again only when
  the board's size or frame changes or the atlas is stitched again; and the letters, glyph quads
  on the font atlas coloured per vertex, compiled again when the grid changes, as
  `CsmCompileBudget` allows. While flaps turn the letters' list is compiled once every
  `STEP_TICKS` ticks, for about one second for a remark and three for a whole 22-row board;
  between changes nothing is compiled and what the board says is worked out once a game minute.
  Each row's hinge line is one untextured quad a row, drawn every frame after the letters. The
  bronze and grey frames are drawn over the baked black one, so the frame colour costs no block
  state. The letters are lit at least as a lamp on the board's lip would light them (block light
  11), so a board reads in a dark hall without glowing like a screen.
- **The flap sprite** is put in the atlas by the item model, which shows a one-block board's
  flaps; no placed cell bakes one.

### Check-in and the kiosk

- **Check-in desk** (`BlockCheckinDesk`): a customer ledge over a laminate front and a stainless
  kick plate, the agent's work top, monitor and bag-tag printer behind, and a lit airline panel on
  a post. A click with an empty hand steps the airline, a sneaking click back; the airline is kept
  in the two metadata bits above the facing, so the desk has no tile entity.
- **Bag drop scale** (`BlockBagDropScale`, a `BlockAirportCounter` of family `checkin`): a low
  weighing belt between two stainless guards, running into a rubber curtain under a hood, its
  weight read out on the customer's side. Desks and scales facing the same way join into one
  counter: a desk draws its end panel only where the run stops, so desk, scale, desk reads as
  one. The scale is drawn the same wherever it stands, so it keeps no shape (4 states, the facing
  only; it had 16, its `left` and `right` read by nothing).
- **Gate desk** (`BlockAirportCounter`, family `gate`): the same counter in charcoal with a lit
  strip and a boarding pass reader set in the ledge; gate desks join with each other only.
- **Corners** (#428): check-in and gate desks turn L and T corners by themselves, as stairs do.
  `BlockAirportCounter` keeps one `shape` property (Core's `CsmRunShape` from `CsmRunCorners`,
  actual state; see BLOCK_AND_ITEM_BASE_CLASSES.md "Runs that turn corners") in place of `left`
  and `right`, joining pieces of its own family (`sameFamily`). With another run of its family
  behind it facing across, a desk is an outside corner, the customer face and ledge wrapping round
  the outside of the L; with one in front facing across, an inside corner, the two customer faces
  meeting inside the L. A corner is the desk's body cut and turned (`corner_elements.py`), drawn
  turning right and mirrored for left at the desk's own facing, plus its end panel where its own
  run stops (a short L). The monitor, printer, reader and airline panel stand on the straight
  desks only. A corner's box fills the block. Desks back to back, or side by side facing opposite
  ways, stay apart. Only the facing (and the airline) is stored, so saved worlds load unchanged:
  the gate desk went from 16 states to 48, the check-in desk from 64 to 192 (four airlines). A
  scale is part of the run but never draws a corner, so a desk beside a scale standing where a
  corner would be draws no end panel toward it.
- **Self check-in kiosk** (`BlockSelfCheckinKiosk`): a pedestal with a tilted touchscreen over the
  card and passport readers and the pass slot, under a lit CHECK-IN header on a stem. A click
  prints a **Boarding Pass** for one of the next six departures at least 45 minutes off and not
  cancelled, with a seat, and plays `kiosk_print`. The screen and slots are in the lower block
  on purpose: a click reaches only the block the aim passes through, so the header above cannot be
  clicked (the help point's lesson).
- **Large self check-in kiosk** (`airport_self_checkin_kiosk_large`, the same class): the kiosk
  drawn a third bigger again (`KIOSK_LARGE`, 32 / 24), two blocks tall and 13 wide, for a terminal
  built at a large scale. It behaves as the kiosk does, printing the same passes. It is drawn from
  its one block, as the fare vending machine is, with ambient occlusion off (half of it stands in
  the air above that block and would take the block's shade); its box, and so its collision and
  outline, is the whole two blocks. It is clicked through its lower block, which holds the readers
  and the pass slot; the generator's `kiosk_elements(f)` draws both kiosks, the small one exactly
  as before.

The **Boarding Pass** (`ItemBoardingPass`) carries only its flight's slot, a seat and whether it
has been used (`s`, `seat`, `b`); the tooltip works the flight number, city, time and gate out of
`FlightSchedule`, so a pass always agrees with the boards. One taken from the creative tab has no
flight and says where passes come from.

### The queue

`BlockQueueStanchion`: a weighted base, a chrome post and a belt cassette. Its belt reaches out to
every stanchion beside it (world sides, actual state), whatever the colour of the other's belt, so
a row of stanchions is one barrier. A queue is rows of stanchions with a block of floor between
them, each row stopping a block short where the lane turns. The belts collide up to a fence's
height, so a queue cannot be jumped. The belt's faces map the whole texture top to bottom onto
their 1.8 units, which is how the blue belt keeps its two white edges. There are no diagonal
belts: a belt runs only to the four sides.

### Security

The X-ray unit, roller conveyor and divesting table (`BlockSecurityLine`) all have their tops at
12 sixteenths (`LANE_Y`), so a lane of them reads as one. Pieces side by side join whichever way
each faces, as long as the lane runs along the same axis, and the rollers and the table draw their
end plates only where the lane stops. The **X-ray unit** is a housing with a tunnel through it,
lead curtains at both mouths, an animated belt (`xray_belt`, four frames), a generic radiation
sticker and an operator's monitor on top; it collides to its housing's top (22 sixteenths).

**Security trays** (`BlockSecurityTray`), a stack or one tray with a laptop, a jacket and shoes,
stand on the floor, and set on a roller or the divesting table they drop onto its top (`low`,
actual state): the model and the box reach four sixteenths down into the lane's block, which is
where a player means them to be. Not onto the X-ray, whose housing stands over its belt
(`BlockSecurityLine.hasOpenTop`).

**The body scanner** (`BlockBodyScanner`, #434) is the glass-walled millimetre-wave booth that
stands beside the walk-through metal detector (Life Safety's `csm:metal_detector`): two blocks
wide, two deep and two high, walked through.

- **Four real blocks, no tile entity.** Every cell of the 2 x 2 footprint is the block, and
  which cell is in metadata beside the facing: `meta = facing | cell << 2` (facing S 0, W 1,
  N 2, E 3). The facing is the way a passenger walks through. Looking that way, cell 0 is the
  near left one, 1 the near right, 2 the far left, 3 the far right; in code
  `origin.offset(facing.rotateY(), cell & 1).offset(facing, cell >> 1)`. Each cell draws its
  quarter (`scanner_cell` in `gen_transit_airport.py` cuts the booth's boxes to the cell and
  leaves out the faces the cut makes, or the glass would show a line where cells meet) and
  stands up into the block above it, which must be left empty.
- **Placing.** A player places cell 0 looking the way through and the block lays out the other
  three, all or none (the status bar names what is in the way; the four cells above count).
  By command, four `/setblock`s with the metas above build one; nothing is laid out for a cell
  set by command. Breaking any cell takes all four and drops one item.
- **Collision.** Only the side walls (3 sixteenths in from each side, two blocks high); the way
  through, 26 sixteenths wide, is open, and so are both ends.
- **The scan.** A player who steps in is scanned, at most once every `HOLD_TICKS` (40): the lamp
  over the entry goes green, or red when they carry a weapon, a tool or armour other than
  leather (`carriesThreat`), with the validator's accept or refuse tone. A lit scanner is
  another block, as a lit redstone lamp is: `airport_body_scanner_clear` and `_alarm`, in the
  hidden tab, swapped in for all four cells and back by a scheduled tick on cell 0. The alarm
  one gives redstone power 15 while it shows. They drop and pick as the idle one. Three blocks
  is what four cells and four facings leave room for: the 16 metadata values are used up.
- **The monitor** (`BlockBodyScannerMonitor`) is the operator's screen on a pedestal, showing
  the generic body outline. A scanner sets every monitor within `MONITOR_REACH` (5) blocks of
  its cell 0 (one down, two up) to its result, and each monitor also schedules its own way back.
  `meta = facing | light << 2`, light 0 idle, 1 clear, 2 alarm.

### The gate

- **Boarding pass scanner** (`BlockBoardingPassScanner`): the ticket validator's idea for a plane.
  Held to it, a Boarding Pass whose flight has neither departed nor been cancelled, and that has
  not been used, is marked boarded; the screen shows a green tick and the validator's accept tone
  sounds. Otherwise a red cross, the refusal tone, and the action bar says why. It does not check
  the gate: which gate a scanner stands at is the builder's business, and the schedule has no way
  to know.
- **Gate sign** (`BlockGateSign`): GATE over the letter (black on yellow) and number (yellow on
  charcoal), hung on rods, on both faces. A click steps the number 1 to 20, a sneaking click steps
  the letter A to D. The gate is one value 1 to 80 in the platform signs' `TileEntityPlatformSign`,
  read as two actual-state properties, `letter` and `number`, each of which swaps the texture of
  its own cell, so 24 textures make every gate. The back's cells are laid out mirrored, so it reads
  the same from behind. Since the letter and number only swap textures, the gate sign's, both
  stand signs', the platform number sign's, the station name sign's and the line bullet's
  blockstates are multipart (`forge_multipart`, PERFORMANCE_AND_SECURITY.md "Memory"): each
  texture set a child model under `states/<block>/`, one model location a block instead of 320.
- **Airport seating**: beam seating with upholstered seats, chrome armrests and a T leg, in
  black, blue, the 1980s vinyls (brown, burnt orange, tan) and a charcoal fabric (#437). It is `BlockPlatformBench` with its own model: the seats are in the platform bench's places
  (`SEATS`), so the bench's sitting code works unchanged, and seats side by side join the same way
  and turn corners round the same corner table (its top in the seat's colour, on a leg of the beam's steel). The
  colours join each other (`CsmJoinFamilies.same`: one class, and a registry name that starts
  `airport_seating_`); none joins the platform bench. `airport_seating_table` is the row's
  table piece: the beam with a small wood-grain top where a block of seats would be. It is the
  same class built with `seats` false, which is what lets it join a row, and a click on it does
  nothing. It has no armrests of its own; the seats either side bring theirs.

### Baggage claim

`BlockBaggageCarousel` is one block of carousel that joins on all four sides (world sides, actual
state) into a loop of any size; a 2 x N rectangle is the usual carousel. Which of its sides are
open picks its top from sixteen rules in the blockstate: one open side is a straight run of plates
(an animated texture, `carousel_belt`, eight frames) turned so the plates move **clockwise round
the loop** seen from above; two open sides that meet are a corner whose plates fan round the
inner corner; no open side is the middle island of a loop three or more wide; anything else (the
ends of a one-wide run, a lone block) is a round end plate. An open side gets the stainless skirt
and its rubber bumper. The carousel stores nothing, so it needs no facing: the plates' direction
follows from where the loop's edge is.

The carousel is a conveyor (`IConveyorBlock`, CONVEYOR_SYSTEM.md): items and bags on it ride
round the loop clockwise (`exitFor`, the same rule as the plates), a feed head or belt delivers
onto it, and redstone stops it (the `stopped` bit, a still top). The make-up carousel in the
Baggage & Conveyors tab is the same block under another name and belt texture.

### Carts and wayfinding

- **Luggage cart**: a ribbed bed on four small wheels, a nose stop and a ladder frame up to a red
  grip. **Cart rack** (`BlockPlatformRun`): nested carts, three a block, between two blue guide
  rails, running along the player's left and right; a hoop at one end of a row and a post with
  the CARTS sign at the other. A row stays straight: nested carts do not turn a corner.
- **Wayfinding signs**: hanging panels 24 units wide (reaching four past each side of their
  block), yellow capitals on charcoal with a black pictogram on a yellow square and an arrow:
  GATES (a plane taking off), ARRIVALS (a plane landing), CHECK-IN (a figure at a desk), BAGGAGE
  CLAIM (a case over a belt) and GROUND TRANSPORT (a bus over a taxi). Each has its own back art
  with the pictogram and the arrow swapped over, so from either side the arrow points the same way
  in the world; turning the sign round points it the other way.

### The large hanging sign

`airport_wayfinding_panel` is Core's wayfinding panel with the airport's default sign (GATES,
departures, an arrow to the right, the airport colours, lit) and the airport's presets: cells
that join into one sign up to 16 x 6, hung, flat on a wall, on posts or flush to a ceiling, at
any scale, with up to four lines, an icon either side of each and custom colours. Since #307 it
is baked rather than drawn by a renderer, and it shares its engine, NBT and editor with the
hospital and generic panels: see [WAYFINDING_PANELS.md](WAYFINDING_PANELS.md). Its block and tile
entity (`transit.wayfinding`) only name the defaults and keep the tile entity's registered name.

### Traps

- **The airlines are named in two places.** `FlightSchedule.AIRLINES` and the generator's
  `AIRLINES` must list the same airlines in the same order: the desk's `airline` metadata indexes
  both.
- **A property value must be lower case.** The gate sign's letters are `a` to `d` in the
  blockstate, because a property's values are checked against `[a-z0-9_]+`; `BlockGateSign.Letter`
  returns its name in lower case for the same reason.
- **Do not add a second metal detector.** Life Safety has one; a Transit one clashed on its sound
  event name (`metal_detector_alarm`, which `CsmSoundsTest` holds to one module) before it was cut.
- **Keep a renderer's face clear of the model's.** The baked screen stands 0.4 proud of the
  bezel (`SCREEN_Z` 14.6) on purpose: at 0.1, `model_depth.separate` treated the two as a clash and
  moved the screen forward, past the depth the renderer draws at, and the whole lit screen and its
  text vanished behind the baked one with no error. A face a renderer draws on must be more than
  0.2 from any other face of its model.
- **The large board reads its bands off the small board's texture.** Its renderer's `HEADER_V`,
  `COLHEAD_V0`/`_V1`, `ROW0_V`, `ROW1_V` and `TITLE_U` are texels of the 256 square `fids()` draws
  the screen on (the header's 27 rows, the column heads' band to 40, the first two rows' bands, the
  title ending before x 160): move a band in `fids()` and the large board samples the wrong one,
  with no error. They sample each row band's middle, so a band's edge blurred by the texture's
  reduction to 128 never shows.
- **The boards follow the world's time of day, not total time.** `/time set` jumps the boards with
  the clocks, which is right; total world time would put them out of step with every clock in the
  mod.

### Prices

`TransitFabricatorRules.airport`: the desks two sheet metal, a control board and a fastener kit;
the scale a sheet metal, a control board and a wiring harness; the kiosk a control board, an LED
module and sheet metal (the large kiosk two sheet metal); the X-ray an enclosure shell, a control board, an optical sensor and a
wiring harness; the pass scanner a control board, an optical sensor and sheet metal; a board an LED
module, a control board and sheet metal, and each cell of a large board an LED module and sheet
metal; the carousel two sheet metal, a wiring harness and a
fastener kit; a stanchion a pole section and a fastener kit; trays and the cart a sheet metal and a
fastener kit; the signs a sign blank and a fastener kit, and each cell of the large hanging sign a
sign blank and an LED module; the rollers, divesting table, seating and
cart rack two sheet metal and a fastener kit. `audit_fabricator_costs.py` mirrors the branches.

### Airside

Twenty-six more blocks in `transit.airport`, all drawn by `gen_transit_airside.py`: the airfield's
lights and signs, the masts they stand on, the stand sign, ground equipment and the jet bridge;
and since then the jet bridge's slopes, large sizes and turns, and a helipad (below).
**There are no aircraft of any kind**, static or otherwise, so nothing docks or taxis: a jet
bridge is a corridor to walk out along and ground equipment stands where it was parked. Apron and
runway paint is the external road mod's road paint, and cones are Roads' work-zone cones, so
neither is drawn here. No exit or emergency-exit signs either: Life Safety has them.

| Block | Registry name | Class |
|---|---|---|
| Runway Edge Light, Taxiway Edge Light, Runway Threshold Light | `csm:airport_runway_edge_light`, `_taxiway_edge_light`, `_runway_threshold_light` | `BlockAirfieldLight` |
| Runway Centreline Light, Taxiway Centreline Light, Stop Bar Light (inset) | `csm:airport_runway_centreline_light`, `_taxiway_centreline_light`, `_stop_bar_light` | `BlockAirfieldLight` |
| Approach Light Bar, Airport Beacon | `csm:airport_approach_light_bar`, `csm:airport_beacon` | `BlockAirfieldLight` |
| Wind Sock, Antenna Mast (obstruction lit) | `csm:airport_wind_sock`, `csm:airport_antenna_mast` | `BlockAirfieldLight` |
| Taxiway Location, Taxiway Direction, Runway Holding Position and Runway Distance Remaining Signs | `csm:airport_taxiway_location_sign` and the rest | `BlockAirfieldSign` |
| Airfield Mast | `csm:airport_airfield_mast` | `transit.platform.BlockPlatformColumn` |
| Stand Sign | `csm:airport_stand_sign` | `BlockStandSign` |
| Large Stand Sign | `csm:airport_stand_sign_large` | `BlockStandSign` |
| Wheel Chocks, Ground Power Unit, Baggage Tug, Baggage Cart, Air Stairs | `csm:airport_wheel_chocks` and the rest | Roads' `streetscape.BlockUtilityBox` |
| Jet Bridge (Tunnel, Cab, Rotunda) | `csm:airport_jet_bridge_tunnel`, `_cab`, `_rotunda` | `BlockJetBridge` |
| Jet Bridge (Drive Leg, Rotunda Column) | `csm:airport_jet_bridge_drive`, `_column` | `transit.platform.BlockPlatformColumn` |
| Jet Bridge (Corner, Curved Turn, U-Turn) | `csm:airport_jet_bridge_corner`, `_turn`, `_uturn` | `BlockJetBridgeTurn` |
| Large Jet Bridge (Corner, Curved Turn, U-Turn) | `csm:airport_jet_bridge_large_corner`, `_large_turn`, `_large_uturn` | `BlockJetBridgeTurn` |

**Airfield lights are simple on purpose.** The lights live in Transit rather than Lighting, and
Transit may name only Core and Roads, so none of Lighting's light logic (the 4-state control, the
light-up air) is used. A light is lit or not (`lit`, in its metadata beside the facing, with
`powered` above it): the blockstate swaps each lens for its lit texture, which has an `_e`
companion (OptiFine's emissive rendering, or Core's `CsmEmissiveOverlay` without OptiFine), the lens
faces are unshaded, and a lit light gives
block light (runway edge and threshold 12, runway centreline 11, taxiway lights and signs 10,
approach and beacon 15, obstruction 9), bright enough for a lit lens to read at night without
OptiFine. There is no renderer, no tile entity (except the signs'), and nothing ticks. `powered`
only remembers the redstone, and a sign's lens is its legend, lit by block light alone, so no
model reads `powered` (nor, on a sign, `lit`, nor `arrow` except on the direction sign): the
blockstates have no variants for them, and `BlockAirfieldLight.propertiesNoModelReads` leaves them
out of the model locations (a sign 36 locations rather than 288).

**Lights switch a circuit at a time.** A real airfield switches its runway and taxiway lighting
as circuits, and a runway may have a hundred lights, so one lever per light would be useless.
Every light carries a circuit (`runway`: edge, threshold, centreline and approach; `taxiway`:
blue edge, green centreline, the stop bar and the signs; `beacon`; `obstruction`), and all the
lights of one circuit within eight blocks across and two up or down of another are one circuit,
found by a flood fill (at most 512 lights). A click with an empty hand on any light, or a change
of redstone power at any light (on when power comes, off when it goes, the shelters' rule),
switches the whole circuit; the action bar says how many lights it reached. A light placed next
to a lit circuit comes on with it. Keep two runways' lights more than eight blocks apart if they
are to switch separately. One power line along many lights asks each of them in the same tick; the
circuit is walked once and the rest are answered from that walk (`BlockAirfieldLight.LAST`; the
canopies do the same in `CanopyLights`).

**The beacon rotates by texture.** Its lens band is an octagon whose eight sides each take their
own eight-frame animated strip, the frames a step apart from side to side: a side flashes white
when the beam passes it and green half a turn later. So the flash runs round the lens with no
renderer, and every beacon in the world turns in step.

**Signs** stand on two frangible legs, the legend on the front and a dark back: taxiway location
(yellow on black, A to H), direction (black on yellow, a letter and an arrow either side of it),
runway holding position (white on red: 4-22, 9-27, 13-31, 18-36, ILS) and distance remaining
(white on black, 1 to 9). What a sign reads is one value in the platform signs'
`TileEntityPlatformSign`, read as `legend` (which swaps the face's texture) and, on the direction
sign, `arrow` (which picks one of two models, the arrow's cell on that side). A click steps the
legend; a sneaking click turns the arrow round, or steps any other sign back. Every sign's
`legend` runs 1 to 9, so one class serves all four; the labels the action bar shows are passed in
the tab line from the generator, the one list of what the textures say. Signs are on the
taxiway circuit.

**The airfield mast** is a slim galvanised pole that stacks (the platform column's rule: a plinth
where nothing is below, a cap where nothing is above), the same thickness as the posts of the
approach light bar, the wind sock and the stand sign, so each of them stands on it and reads as
one pole. The **stand sign** is the gate sign twice the size on a post, with the gate sign's
cells, tile entity and clicks (1 to 20, sneaking A to D); only its message says "Stand".
The **large stand sign** (`airport_stand_sign_large`, 2026-10) is the same block at twice that
again, for an apron seen from a terminal built at a large scale: a panel three blocks across
(-16 to 32, as far as a JSON element may reach) on a post twice as thick, standing on the same
mast (`stand_sign(large=True)`).

**Ground equipment** is placed through Roads' `BlockUtilityBox`, which Transit may use because it
requires Roads: it settles onto a road surface (an apron built from the external road mod's
surfaces), and a piece two blocks long is placed whole or not at all, drawn by its root, with
Roads' invisible `utility_box_part` filling the other cells and breaking the whole. The tug, the
covered baggage cart, the ground power unit and the towable air stairs are one block wide, two
long and up to two tall, at about two thirds of real size. They are props: their collision is the
whole unit's box, so the air stairs cannot be climbed.

**The jet bridge** is a corridor two blocks wide and two tall (outside), centred on a line of
blocks: the player walks down the middle of the line with the walls half a block out either side
and 29 sixteenths between floor and ceiling, a hair over a player's height. Three ways were
weighed. A build-to-size shell like the job trailer (walls, floor and roof of one block, inside or
outside worked out from the neighbours) would be walkable and any size, but it is that block's
render updater, beads and rays for a corridor that only ever runs straight; the garage doors' build-to-size
opening does not fit a corridor at all. Invisible part blocks (the bounce castle) would stop other
blocks being placed inside the walls, but every tunnel would then place and break five blocks.
One block drawing and colliding past its cell was the simplest that looks right: a model may reach
a block past its cell, and the game looks a block past an entity's box for collision boxes, so
the walls and roof are solid with nothing else placed. What the player aims at is only the floor,
so inside the corridor everything else can still be clicked.

- **Tunnel**: carpet, panelled walls with a window a block, a lit strip down the ceiling, steel
  outside with a navy band. Tunnels facing along the same axis join; a frame closes each end
  that does not continue (`ahead`, `behind`, actual state).
- **Cab**: wider, with big windows, a console, the canopy's bellows round the open front, a
  hazard-striped bumper and a yellow safety bar that collides to a fence's height, so the open end
  cannot be walked off.
- **Rotunda**: an octagonal room three blocks across on its block, open north and south to the
  corridor's width, with a collar out to the edge of its three blocks, so a tunnel two blocks from
  it joins it. Chamfered corners are walls turned 45 degrees; their floor is a turned square a
  hair below the floor.
- **Drive leg** and **rotunda column** (`BlockPlatformColumn`): the leg's two posts stand under
  the tunnel's walls, with a yoke under the floor where nothing stacks above and the wheel bogie
  where nothing stacks below; the column is a thick round pier with a plinth and a head. Build the
  bridge up on them to the terminal's upper floor.
- **Sloped tunnel** (`BlockJetBridgeSlope`, 2026-10): a real bridge runs down from the terminal's
  door to the aircraft's lower sill (or up, to a big jet's). A run of sloped pieces drops one whole
  block over 8 pieces (about 7 degrees) or 4 (about 14), so the piece after it meets a level
  tunnel, the cab or the next run a block lower; sneak and use with an empty hand to cycle the
  grade (down or up, over 8 or 4). Each piece counts the pieces of its grade and facing uphill of
  it on its own level for its place in the run (`step`), so a run is just placed in a line, eight
  (or four) on a level and then on a block lower. The model is the level tunnel's corridor sheared
  along its length, as OBJ (`jet_bridge_slope` in `gen_transit_airside.py`, one a grade and step,
  written from the same elements as the level tunnel's JSON), since a JSON element can be neither
  sheared nor turned to that angle. Level pieces count a sloped run a block above or below as
  carrying on, so no frame closes the join.

- **Large jet bridge** (2026-10): for terminals built at a large scale, with 14-block ceilings
  and more, where the level bridge reads as a pipe. The tunnel, sloped tunnel, cab and drive leg
  again, three blocks wide and four tall inside (`airport_jet_bridge_large_*`). It is the same
  bridge scaled, drawn from the same elements (`gen_transit_airside.py`'s `jet_bridge_large`,
  `LJ_SX` and `LJ_SY`): across about the block's middle, and up above the floor's top, so the
  floor keeps its thickness and both sizes meet a door at the same height. The cab's console,
  bumper and safety bar keep their real heights. Every piece reaches up to two and a half blocks
  past its cell, so all of it is OBJ. It still needs no other block. The game looks for collision
  boxes in the blocks within a block of the *player's* box, not of the block's, and a player
  inside a three-wide corridor is never more than a block from its centre line, nor far above its
  floor. So the root's boxes (`BlockJetBridge.toLarge`, the level boxes scaled the same way) are
  always looked at. The two sizes do not join each other. There is no large rotunda: a room that
  wide would put a player more than a block from its root, and it would need part blocks.

Each piece gives light 9 inside. The facing is the way to the aircraft (the model's north), the
same for every piece of one bridge.

#### Turns

A bridge can turn (2026-10): a square **corner** room, a **curved turn** (a quarter circle) and a
**U-turn** back to a line beside the one it came in on, each at the level bridge's size and the
large one's (`BlockJetBridgeTurn`, six blocks). All are level; a sloped run before or after a turn
changes height.

**Why a turn is several blocks.** A corridor two blocks wide (three and a bit for the large one)
cannot turn inside one cell. Two tunnel lines at right angles next to one cell overlap each
other's walls, and across a large turn the far wall is more than a block from any one cell, which is
as far as the game looks for collision boxes. So a turn is several real blocks, placed and broken as
one, as the mast arm curves are (MAST_ARM_CURVE_SYSTEM.md). Every cell is the same block. Its index
is in `TileEntityJetBridgeTurn`, read into the `cell` actual-state property, and each cell draws and
collides its own share of one shape. Metadata holds `facing` and `left`; `frame` is actual state.
That is 4 x 2 x cells x 2 states, at most 400 (the large corner), and the multipart picks one OBJ a
cell plus the tunnel's own end frame, so the baked parts are a cell's OBJ in four turns.

**The shapes.** One rule sizes them all: a tunnel that joins a turn starts where it does not
overlap the other line's band, half the corridor (16, large 26.5 sixteenths) past the crossing line,
rounded up to the next whole block.

| Turn | Cells | Footprint | End A (entry) | End B (exit) |
|---|---|---|---|---|
| Corner | 9 | a room 3 x 3 blocks, centred where the two lines cross | south face of (0, 0) | east face of (1, -1) |
| Curved turn | 8 | centreline radius 2.5 blocks | south face of (0, 0) | east face of (2, -2) |
| U-turn | 6 | legs 2 blocks apart, the walls between them one wall with a round end | south face of (0, 0) | south face of (2, 0) |
| Large corner | 25 | a room 5 x 5 blocks | south face of (0, 0) | east face of (2, -2) |
| Large curved turn | 11 | centreline radius 3.5 blocks | south face of (0, 0) | east face of (3, -3) |
| Large U-turn | 12 | legs 4 blocks apart, a round-ended wall between them | south face of (0, 0) | south face of (4, 0) |

Cells are (x, z) in blocks for a right-hand turn whose entry looks north: x is to the right, and z
is negative ahead. A turn's open ends are block faces on the corridor's line, so a tunnel, slope, cab
or rotunda meets them exactly as it meets another tunnel.

**One source.** `gen_transit_airside.py` (`jet_bridge_turns`) builds each shape once, as a
right-hand turn, from the straight tunnel's section and textures. That means the carpet, panelled
walls with a window a block, the lit ceiling strip (along the centreline: an L in a corner room),
the skin with its navy band, and the roof. Curves are many short straight pieces. The whole shape
is flat polygons, cut at the block lines. Each piece goes to the cell it lies in, or, past the
turn's cells, to the turn's cell beside it (as a tunnel's walls lie half a block past its own). The
generator writes one OBJ a cell and `JetBridgeTurnShape.java`: each shape's cells, its exit and
each cell's collision boxes, from the same walls and floors. Floors and the level roof collide as
rectangles of the plan, and walls as the box of each two-sixteenth length of wall. The turn's cells
start as the block-wide band along the centreline (every cell of a room). The generator then walks
a player over every spot of every shape, as the game looks for collision boxes: blocks within a
block of the moving box, leaving out that range's four corner columns. It adds a cell wherever a
box could be missed. None of the six needed one; a test that starved the cells did need them.

**A left-hand turn is not a mirror.** A corner and a curved turn are symmetric about their
diagonal, so the left-hand turn is the same cells turned a quarter, entered at end B. A U-turn is
symmetric about its middle, so the left-hand one is the same cells entered at the other leg. No
shape has mirrored models.

**Placing.** Stand at the end the bridge comes from and look the way it goes. The turn is laid out
ahead of the block placed, which is its entry (unlike the other pieces, which face the player).
It turns towards the side of straight ahead the player looks to: look a little right of the line
for a right turn. Every cell is placed or none, and the status bar says what is in the way. To
change the side, sneak and use with an empty hand on any cell: the turn swings over about the same
entry, if there is room. Breaking any cell takes the whole turn and drops one item. A turn is
priced at its cells' worth of tunnel (`TransitFabricatorRules.price`).

**Joining.** `BlockJetBridge.opensToward(world, pos, back, large)` is the one test of whether the
piece at a cell opens back towards the asker. A tunnel, cab or slope opens along its axis. A turn
opens if that cell is one of its ends and that face is the end's face (`BlockJetBridgeTurn.opensAt`).
A rotunda counts a block further on, since its collar reaches the cell's far edge. Tunnels, cabs,
rotundas and slopes ask it in place of the old axis-only checks, so with no turn about they behave
exactly as before. A turn asks the same, through `BlockJetBridge.continuesFrom`, of whatever is
beyond each end. Where nothing continues, it draws the straight tunnel's own end frame
(`airport_jet_bridge_tunnel_end_behind`, or the large one's OBJ) turned to that face. Large turns
join large pieces only.

#### The helipad

A hospital's rooftop pad, or any other (2026-10): the marking, a perimeter stripe, mass and size
boxes and the pad's lights, nine blocks. It lives with the airfield rather than in Healthcare
because its lights are airfield lights. **There is no helicopter.** The wind sock is the airfield's
own (`airport_wind_sock`), which already has its red obstruction light, so there is no second one.

| Block | Registry name | Class |
|---|---|---|
| Helipad Surface (plain deck, perimeter stripe, corner, dash) | `csm:airport_helipad_surface` | `BlockHelipadMarking` |
| Helipad Marking (Circle) | `csm:airport_helipad_circle` | `BlockHelipadMarking` |
| Helipad Marking (H), (H, Hospital) | `csm:airport_helipad_h`, `_h_red` | `BlockHelipadMarking` |
| Helipad Mass and Size Box | `csm:airport_helipad_box` | `BlockHelipadMarking` |
| Helipad Inset Light (Green), Edge Light (Green), Perimeter Light (Yellow) | `csm:airport_helipad_inset_light`, `_edge_light`, `_fato_light` | `BlockAirfieldLight` |
| Helipad Floodlight | `csm:airport_helipad_floodlight` | `BlockAirfieldLight` |

**The marking is drawn whole and found again in pieces.** `gen_transit_airside.py` draws the
5 x 5 blocks round a pad's centre at 32 texels a block: a white circle, a square inscribed in it
(its corners touch the circle) with a white outline, filled red on the hospital's, and a white H
1.75 blocks wide and 2.75 tall. It cuts that into its 25 cells and finds every cell again as one
of a few pictures turned a quarter at a time: the ring of 16 cells is four pictures (corner, the
two cells beside it, the middle of a side) in four turns, exactly the 16 values metadata holds,
and the inner 3 x 3 is five (a leg's end and its mirror, a leg with the crossbar's end, the
crossbar, the fill between the legs). That is why the H's legs sit at the outer edges of their
cells and never cross into the middle column: a sliver there would make the cell between the legs
a picture of its own and overflow the metadata. The search is run for the H along z and along x,
against both fillings, and asserts that every cell is found; what it finds is written into
`HelipadLayout.java`, so the textures and the command cannot disagree.

A cell stores only `piece` (0 to 15), which is its metadata: no tile entity, nothing ticks, and
the blockstate swaps one model's top texture and turns it. One model (`airport_helipad_marking`,
the tactile paving's one-pixel slab) serves all five blocks. Like tactile paving, a piece needs a
solid deck under it and comes up when the deck goes. Placed by hand a piece takes the turn the
player faces (a box then reads from where they stand); a click with an empty hand steps the piece
on, a sneaking click back, and the action bar says which.

**Laying a pad.** `/csmtransit helipad <x y z> <size> [plain|hospital] [north|east|south|west]
[box] [box]` (op level 2) lays a square pad `size` blocks across, odd from 5 to 15, centred on
`x z` at height `y`, the layer above the deck. The marking takes the middle 5 x 5; from 7 up the
outer ring is the perimeter stripe; between them is plain deck, turned by position so it shows no
repeat. The facing is the approach: the H's legs run along it (north and south are the same H)
and the boxes read from it. From 9 up, one or two boxes (`4T`, `6T`, `D12`, `D16`: two mass
limits in tonnes and two D-values in metres) go a block inside the stripe on the near side, two
blocks right of the centreline and then two left. A cell is laid only where the block is free (or
already marking) and the deck under it solid; the reply counts what was skipped. A generator that
would rather not use the command lays the same cells with `/setblock`, from the table below.

| Block | Metadata |
|---|---|
| Every marking block | `piece` = picture x 4 + turn, the turn quarter turns clockwise seen from above (0 as drawn, north up) |
| `airport_helipad_surface` | pictures: 0 plain, 1 stripe along the north edge, 2 stripe round the north-west corner, 3 a dash of stripe (a dashed edge) |
| `airport_helipad_circle` | pictures: 0 the north-west corner cell, 1 the cell east of it, 2 the middle of the north side, 3 the cell west of the north-east corner |
| `airport_helipad_h`, `_h_red` | 0-3 the top of the west leg (turned), 4-7 the top of the east leg, 8-11 the west leg's middle with the crossbar's end, 12 and 13 the crossbar along x and along z, 14 and 15 the fill between the legs |
| `airport_helipad_box` | legend x 4 + turn: legends 0 `4T`, 1 `6T`, 2 `D12`, 3 `D16`; turn 0 reads from the south (the approach heading north) |
| The four lights | facing (0 south, 1 west, 2 north, 3 east, the model's north looking that way) + 4 lit + 8 powered, as every `BlockAirfieldLight` |

The marking's own cells, rows north to south and cells west to east (`c` the circle, `h` the H;
the number the metadata):

| H along | Rows |
|---|---|
| z (approach north or south) | `c0 c4 c8 c12 c1` / `c15 h0 h14 h4 c5` / `c11 h8 h12 h10 c9` / `c7 h6 h14 h2 c13` / `c3 c14 c10 c6 c2` |
| x (approach east or west) | `c0 c4 c8 c12 c1` / `c15 h7 h9 h1 c5` / `c11 h14 h13 h14 c9` / `c7 h3 h11 h5 c13` / `c3 c14 c10 c6 c2` |

The stripe of a pad `n` across, centred on `cx cz` with `h = n / 2`: the north edge cells are
surface 4, east 5, south 6, west 7; the corners north-west 8, north-east 9, south-east 10,
south-west 11. So a 7 x 7 pad centred at 0 64 0 on a deck at y 63 is, for instance,
`/setblock -3 64 -3 csm:airport_helipad_surface 8` and `/setblock 0 64 -3
csm:airport_helipad_surface 4` round the edge, and `/setblock -1 64 -1 csm:airport_helipad_h_red
0` for the top of the H's west leg. No block needs `/blockdata`.

**The lights** are airfield lights on their own circuit, `helipad`, so one lever or click lights
the whole pad, floodlights included, and a pad near a runway still switches apart from it:
green inset lights flush in the deck and green elevated lights round the touchdown area (the TLOF
perimeter), yellow elevated lights round the final approach area (the FATO perimeter, where a
pad has one wider than its deck), and a low white floodlight that stands at the deck's edge with
its lens towards the player who placed it, giving light 15. Lit and unlit lenses and the `_e`
companions are the airfield's (yellow is new to the set). The marking blocks are not lit; the
floodlights and block light do that.

What is left out: the hospital cross marking some countries use (the red square is the generic
sign), a touchdown/positioning circle separate from the aiming circle, painted H orientations
other than the two axes, the obstacle-free sector chevron, and even-sized pads (the marking needs
a centre cell; an even pad is an odd one with a plain row along one side, laid by hand).

#### Traps

- **A sloped floor has to be walked by a player 0.6 blocks long.** A player stands on the highest
  floor under any of their footprint, which covers two or three of the slope's sixteenth steps, so
  a floor and roof that collided where they are drawn stopped a player at the second step (their
  head, still at the level tunnel's height, met the lowered roof) and again at the cab. The
  sloped tunnel's floor collides a player's length ahead of where it is drawn and its roof a few
  sixteenths above (`BlockJetBridgeSlope.boxes`): feet sink a sixteenth or two into the carpet,
  and nobody sees the roof. Walked down and up both grades, 2026-10-04.

- **The large jet bridge collides only from inside.** From outside, a player more than a block
  from the root's cell (beside a wall, or on the roof) is out of the reach that makes a single
  block work: the roof cannot be stood on, and an outer wall stops a player only once they are
  inside its thickness. Nobody walks there on a real bridge either.
- **A face on a block line belongs to one cell.** A turn is cut at the block lines, and a face
  lying exactly on one (the large corner's jambs: its openings are 48 sixteenths, so their sides fall
  on block lines) was kept by both cells. One copy looked into its block, at the depth of the
  neighbour's own face. The cutter gives such a face only to the cell it looks out of
  (`_faces_into`); `audit_obj_models.py` catches it.
- **The game skips the corner columns.** `World.getCollisionBoxes` asks the blocks within a block of
  the moving box, but not the four columns at the corners of that range. A box drawn past its own
  cell is safe only when the cell holding it is beside the player, not diagonal. The generator's
  walk (`_turn_cells`) checks every turn against that rule before it writes the table.
- **The jet bridge's numbers are in two places.** `BlockJetBridge`'s collision boxes and floors
  and the generator's `JB_*`, `CAB_*` and `ROT` share the section; change one, change both.
- **An element may not reach past -16 or 32**, so the corridor stops at two blocks tall, the
  rotunda at three across, and its chamfer walls are sized so that their unturned box stays inside
  the limit. A long diagonal (the air stairs' rails and stringers) is several short pieces turned
  45 degrees.
- **A beacon's side is known by its bearing.** An octagon's four boxes have plain sides and sides
  turned 45 degrees (a positive turn about y takes east to north-east); `airfield_lights` gives
  each side the strip for its bearing. Get the table wrong and the flash jumps about instead of
  running round.
- **The wheel chocks' lower half is in the ground.** Each chock is a square prism turned 45
  degrees about x with its centre on the ground, so only the triangle above shows; on a partial
  road surface the utility box settles the chock down onto it.
- **A sign's legend must not outrun its textures.** `legend` runs 1 to 9 on every sign; the
  blockstate gives values past a sign's own count its last face, and the Java clamps the stored
  value to the sign's count.
- **Circuits are found by distance, not wiring.** Two circuits of the same kind closer than eight
  blocks are one; that is the rule to tell a builder.
- **A helipad marking cell must be one of the pieces.** Change the marking's proportions and a
  cell may stop being a turn of the pictures (an H leg that crosses into the middle column does
  it): the generator's search then fails, by design, rather than ship a pad that cannot be laid
  from metadata. Keep the legs within their columns and every drawing symmetric about the centre.

#### Prices

`TransitFabricatorRules.airside`: a light a lens assembly, an LED module and a fastener kit (the
approach bar two of each and sheet metal, the beacon two lenses, an LED and a control board); a
lit sign a sign blank, an LED and a fastener kit; the stand sign a sign blank and a fastener kit;
the masts a pole section; the wind sock and antenna mast a pole section and a lens; the tug three
sheet metal, a control board and a wiring harness; the ground power unit an enclosure shell, a
control board and two harnesses; the cart two sheet metal; the stairs and a tunnel three sheet
metal; the cab adds a control board; the rotunda four sheet metal; the drive leg two pole
sections and a harness; the column two concrete mix; the chocks one sheet metal.
A jet bridge turn is priced at the top of `TransitFabricatorRules.price`: its cells' worth of tunnel,
a tunnel of its size a cell (the level tunnel's three sheet metal and a fastener kit; the large
tunnel's two and one), so the level corner is 27 sheet metal and 9 fastener kits.
The helipad's lights are priced as the runway edge light, the floodlight a lens assembly, an
LED module and a sheet metal, and every marking block one concrete mix, as tactile paving is.
`audit_fabricator_costs.py` mirrors the branch.

## Demo world

`dev-env-utils/scripts/build_transit_demo.py` builds, over MCMCP, a walkable layout of the whole
Transit tab in a fresh flat creative world (the saved one is called "Transit Demo"): a bus street
with a stop for every agency (flags hung left and right, a back-to-back pair, a flag set back onto a
traffic pole, cases, arrival displays, the plaque), every shelter in every livery with Signage's
ad panel on one, a bus concourse with a board bank and bay displays; a subway station with the
kiosk and the open stair, the concourse, fare line and booth below and an open-cut platform with
the whole fit-out; an airport terminal with check-in, the queue, security, the gate lounge,
boards, baggage claim and carts; and the airside four blocks below it, with the jet bridge, a stand
and its ground equipment, the wind sock, beacon and antenna mast, and a taxiway and runway whose
four circuits are each switched by a labelled lever. It checks the tab's registration list against
what it placed and puts anything left over on a row of signed plinths, so a new Transit block
shows up in the demo without anyone remembering to add it. The landside is raised to y 8 so the
station's lower level fits above bedrock. `--client-port`, `--server-port` and `--config` point it
at a client other than the dev client.

Two things it has to do that a builder placing by hand does not: throw each circuit's lever off
and on again at the end (a light placed takes the state of the circuit it joins, so a batch placed
at once comes up dark), and close the ad panel's setup screen, which opens when the panel is
placed.

### The Bus Station demo

`dev-env-utils/scripts/build_bus_station_demo.py` builds the shelters and the canopy kit at
scale, in a fresh flat creative world (the saved one is "Bus Station Demo"), through the MCMCP
orchestrator by instance id (`--instance`, default the dev client): a street with every shelter
style in every livery, one and two rows deep and three to six tall, Signage's ad panel in each
glass shelter's frame, a stop at the curb and a sign on each; then every canopy style laid by the
Canopy Tool as a player lays it -- a 30 x 14 two-bus bay at 9 clear with its column rows on the
island and the far sidewalk, a glass canopy spanning a two-lane road, the sawtooth, butterfly and
vault, a 4-clear canopy and a 12-clear one -- with photocells on the bay's and the vault's roofs
and four transit buses parked under them (Vehicles; `--no-buses` skips them).

## Where the module is going

Every phase planned for the module shipped: the fare system's move, bus stops on Roads' sign
posts with side-hung flags, shelters with Signage's ad panel, the station and platform fit-out,
stations, the bus departure boards, and an airport's terminal and airside. What was left out, and
why, so it is not built by mistake:

- **RCMC's side of a station.** No platform or platform edge block, PA speaker, platform arrival
  board, line diagram strip or track-side piece (third-rail cover, buffer stop): RCMC has them or
  lays its track as splines. No train departure board either; RCMC's arrival boards serve its
  platforms.
- **Signage that is not wayfinding.** No "to trains" or "to street" direction signs beyond the
  platform fit-out's TO TRAINS and EXIT, and no exit signage at all: Life Safety has plenty. No
  floor PAID AREA marking: one block of stencil does not read, and floor paint is the road mod's.
- **Aircraft**, static or moving, and a control tower's glazed cab (tilted glass corners do not
  work in JSON elements; Building's glazing builds a cab, which the beacon and antenna mast top). No
  PAPI (its colour depends on the angle it is seen from), sloping jet bridge pieces, belt loader or
  container dollies, and the wind sock does not swing.
- **The walk-through metal detector** is Life Safety's, and duty-free and cafe fit-out is Market &
  Store's.
- **Vehicles, road markings and real branding** will not be added: CSM builds infrastructure,
  road paint belongs to the external road mod, and every agency, airline and livery is invented.

What it could grow into, each a candidate rather than a plan:

- a settable bay number on a bus stop (bays are numbered by world order among the stops a board
  sees), a setup screen for the departure boards, and speech in other languages;
- a gate information display over the gate desk, which needs a gate to find its flights (a flight
  per gate is rare with 80 gates and 72 departures a day), a gate check on the boarding pass
  scanner, and diagonal queue belts;
- a jet bridge whose length telescopes or swings, and a visual docking guidance display at a stand;
- fewer block atlas pixels: Transit's textures are 2.78 Mpx of an atlas that is 95.1% full.

Two rules hold throughout: every agency, livery and route bullet is invented, never a real transit
brand; and an advertising panel in a shelter is Signage's board, set into the shelter by the
player, since a module may reference only Core and the modules it requires (for Transit, Roads).
