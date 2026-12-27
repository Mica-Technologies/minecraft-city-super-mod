# Doors

Doors in the **Building Materials** tab of `csm_building`, beside the garage doors: twelve doors in
one class (`BlockBuildingDoor`, constructed by registry name), the **Door Closer** add-on item, the
**Door Swing Tool**, and the **Door Keypad** from the garage doors, which locks a door as well. Every asset comes from
`dev-env-utils/scripts/gen_doors.py` (`--check` fails on drift).

| Door | Registry name |
|---|---|
| Interior Door (Oak / White), and each with a Vision Lite | `door_wood_oak`, `door_wood_oak_lite`, `door_wood_white`, `door_wood_white_lite` |
| Hollow Metal Door (Grey) | `door_metal_grey` |
| Fire Door (Wired Lite) | `door_metal_fire` |
| Exit Door (Push Bar) | `door_metal_exit` |
| Storefront Door (Dark Bronze) | `door_storefront_bronze` |
| Front Door (White / Red / Black) | `door_front_white`, `door_front_red`, `door_front_black` |
| Back Door (Half Glass) | `door_back_halfglass` |
| Job Trailer Door (in the Construction Site tab, for the job trailer; see `CONSTRUCTION_SITE.md`) | `job_trailer_door` |
| Hospital Door (Maple / Blue Metal / Sage Metal; Vision Lite or Half Glass), and each as a Narrow Leaf | `door_hosp_<finish>_<leaf>`, `door_hosp_<finish>_<leaf>_narrow`; finish `maple`, `metal_blue`, `metal_sage`; leaf `lite`, `halfglass` |
| Smoke Barrier Door (Grey / Beige) | `door_smoke_metal_grey`, `door_smoke_metal_beige` |
| Lead-Lined Door (Radiation) | `door_lead_lined` |
| Automatic Sliding Door (Clear Aluminium / Dark Bronze / Black Anodised / White / Stainless Steel / Frameless Glass), and its fixed Sidelite | `auto_door_slider_<finish>`, `auto_door_sidelite_<finish>`; finish `clear`, `bronze`, `black`, `white`, `stainless` (`gen_doors.AUTO_FINISHES`), or `frameless`: full-width toughened glass with green edges, stainless patch fittings at a slider's corners, a floor channel under a sidelite, a slim header (`gen_doors._frameless_panel`); same planes, sensor and slide as the framed doors |
| Wide Automatic Sliding Door and Telescoping Automatic Sliding Door (each in the six finishes above) | `auto_door_wide_slider_<finish>`, `auto_door_tele_slider_<finish>` (`BlockAutoSlidingDoorMulti`, `gen_doors.AUTO_MULTI`); multi-cell leaves, see "Wide and telescoping sliders"; they use the ordinary sidelites |
| Tall Automatic Sliding Door, Tall Wide, Tall Telescoping, Tall Sliding Door Sidelite (each in the six finishes) | `auto_door_tall_slider_<finish>`, `auto_door_tall_wide_slider_<finish>`, `auto_door_tall_tele_slider_<finish>`, `auto_door_tall_sidelite_<finish>` (`gen_doors.AUTO_TALL`); three blocks tall, see "Tall sliders" |
| Tall Sliding Door Header (hidden tab: placed by a tall door, never by hand) | `auto_door_tall_top_<finish>` (`BlockAutoDoorTop`) |
| Automatic Door Activation Mat (legacy: hidden tab, placed mats still work) | `auto_door_mat` |
| Interior Door (Dark Oak), with a Vision Lite, Front Door (Dark Oak), Fire Door (Dark Oak, Wired Lite) | `door_wood_dark_oak`, `door_wood_dark_oak_lite`, `door_front_dark_oak`, `door_wood_dark_oak_fire` |
| Cathedral Door (Dark Oak / Weathered Oak / Bronze), and its Arch Head | `cathedral_door_<variant>`, `cathedral_door_<variant>_arch`; variant `dark_oak`, `weathered_oak`, `bronze` |
| Tympanum (Dark Oak / Weathered Oak / Bronze) | `cathedral_tympanum_<variant>` |
| Carved Panelling (Dark Oak) | `panelling_carved_dark_oak` |
| Style doors: barn, barn with glass, Dutch, horse stall, cottage, raised panel, four-panel, glass, log-framed glass, louvred beach, slatted tropical, saloon, modern flush, shoji, full shoji, paper screen, each in eight finishes | `door_<style>_<finish>`; see **Style doors** |
| Jail Cell Door (Metal Bars), Reinforced Metal Door, Hazard-Striped Metal Door, Metal Door with Window | `door_metal_jail`, `door_metal_reinforced`, `door_metal_warning`, `door_metal_windowed` |
| Address plaques: brass, cast iron, enamel, stone, painted wood and brushed steel plates, stand-off numerals, gold-leaf transom numbers, a lit number box | `address_plaque_<style>`, `address_numerals`, `address_transom_decal`, `address_lamp_box`; see **Address plaques** |

The dark oak and cathedral doors were added for a Gothic church (2026-10), whose great west
portal had to be built of CSM doors; see **Dark oak doors** and **Cathedral doors** below.

The hospital, smoke, lead-lined and automatic doors were added for a hospital build (2026-10),
whose corridors read as white walls with solid white doors; see **Hospital doors** and
**Automatic sliding doors** below, and **Placing by command** for the metadata of every door.

## Using them

- **Placing.** From outside, looking in: the door's facing is the way the player looked, the leaf
  hangs on the outside face of its cell and swings inward, as a vanilla door's does -- except the
  **Exit Door, the Storefront Door and the Fire Door, which swing out** (below). **Sneak while
  placing** to hang it the other way: an interior door that swings out, an exit door that swings
  in. A door placed beside another of the same kind facing the same way, not already one of a
  pair, makes a **pair** with it: it hinges on its far side, so the latches (and handles) meet in
  the middle, and a shut neighbour hinged on the shared side is turned round to match -- one
  already hinged on its far side is preferred, since it needs no change. A pair opens and closes
  together, and swings the way the first door does, sneaking or not. With no door to pair with,
  the hinge is on the side of the opening clicked.
- **Door Swing Tool** (item, crafted from an iron ingot and a Fastener Kit): right-click a door,
  either half, to make it swing the other way, and its pair with it, so a pair always swings the
  same way. It refuses (a status line says so) while the door or its pair is open or still moving,
  and on a custom door, whose movement is set in the Door Workshop.
- **Redstone** holds a door (and its pair) open while either is powered: it shuts when the last
  signal goes. What was powered is kept in the world's save (`DoorPower`, `csm_door_power`), so a
  door held open by a lever still shuts when the lever is turned off after a restart.
- **Door Closer** (item, crafted from two iron ingots, a Sheet Metal and a Fastener Kit): right-click
  a door to fit one. The door then shuts itself three seconds after a player (or a keypad) last
  opened it, unless redstone is holding it open, and wears a parallel-arm closer on its **push side** --
  the side it swings away from: the outside of a door that swings in, the inside of one that swings
  out -- with a shoe on the wall above the opening and an arm that folds and unfolds between them
  as the door moves. Sneak-click the door with an empty hand to take it off again. It is an
  add-on rather than a property of some doors because a real closer is -- any door may have one, and
  none does to begin with (the user asked for it to be optional, 2026-09-18).
- **Door Keypad**: linked to a door (sneak-click the keypad, then the door, both with an empty
  hand) it locks the door. From outside it then opens only with the keypad's code; from inside --
  the side the door faces -- it opens as ever. A lock on either leaf of a pair stops someone
  outside opening the pair by the other one. The button and control station link to doors too.
  **A door may have several keypads**, one each side say: it is locked while any of them is linked.
  **Who may link:** a control opens a door past its lock, so a door locked only by other players'
  keypads takes a new control from nobody but their owners and operators
  (`GarageDoorLinks.finish`, `DoorLocks.isAnothers`). An unlocked door takes anyone's. This does
  not make a door secure: redstone still opens a locked one, and it can be broken.
  **Doors in other modules** link through Core's `CsmDoorControl` (Building registers the service
  from `preInit`; a door implements `CsmDoorControl.Door`). Life Safety's holding cell door is
  one (#336): its key is the bottom of its stack, and a keypad locks it from **both** sides, so a
  locked cell opens only by its code, its control or redstone.
  Breaking the last keypad unlocks the door. **A lock heals itself if its keypad is gone some other way**
  (a command, an editor, or a keypad broken before 2026-09-26, when breaking one did not unlock its
  door): the lock names its keypads and their owners in `DoorLocks`, and when it is about to stop someone -- a click
  from outside, or someone outside in a sensor door's zone -- the keypad's position is looked at;
  no keypad linked to the door there, and the lock is cleared and the door opens. Only then, never
  on a tick, and never loading a chunk: with the keypad's chunk unloaded the lock stands. A lock
  saved before locks named their keypad, or its owner, has them filled in when the keypad loads; one still nameless
  is cleared once the chunks round the door are loaded, since a keypad is put up beside its door
  (one linked from further away, in a chunk not loaded since, is the case this gets wrong).
- **Between glass panes** a door hangs in line with them, on its cell's centre plane, by itself:
  see **Centred in a wall of panes** below. In a solid wall, or at the end of a run of panes
  beside a solid wall, it hangs flush with the wall as before.
- **Animation** is a client option, `animateDoors` in the CSM configuration, default on. It changes
  only how a door is drawn, so each player's own setting applies and need not match the server's.

## How it works

**Two halves, eight bits.** As a vanilla door, the lower half stores its facing and whether it is
open, the upper half the hinge, whether a closer is fitted, and whether the door is **reversed**
(below); each half reads the rest from the other as actual state (`DoorSwingDirection` holds the
upper half's layout: 8 upper, 1 right hinge, 2 closer, 4 reversed). That is every bit either half
has, which is why a lock is not state: locks live in the world's saved data (`DoorLocks`, keyed by
the lower half, server side only).

**Free at rest.** Open or shut, a door is baked models and nothing else. While it swings -- eight
ticks -- its upper half has a `TileEntityDoorSwing` **on each client that can see it, and nowhere
else**, which holds only the direction and the tick it started. Whether a door is swinging is
whether that tile entity is there: `swing` is actual state, never stored, read off it in
`getActualState` (through the chunk cache's look-only `getTileEntity` while a chunk is built), and
the models draw nothing while it is true.

- **Starting.** Opening or shutting sets the lower half's `open` at once, as ever, and sends a
  block event; each client that gets it makes the tile entity itself (`eventReceived`) and has both
  halves rebuilt on the main thread (`notifyBlockUpdate` with flag 8), so the baked model and the
  renderer hand over in the same frame.
- **Ending.** The tile entity ticks -- on the client, for the eight ticks it exists -- and takes
  itself away once the swing is over, as a moving piston's does, then has the halves rebuilt again.
  Nothing has to tell it the swing is over, so a client that walks out of range mid-swing cannot be
  left holding one; a client that loads the chunk mid-swing sees the door where it is going, without
  the animation. Nothing is saved or sent.
- **The server makes none.** It knows a door is moving by the end-of-swing tick it schedules on the
  upper half (`isUpdateScheduled`), which is what the Door Swing Tool asks. That tick does nothing
  else now.
- **Why the upper half says it has a tile entity in every state.** A chunk refuses a tile entity
  whose block says it has none (`Chunk.addTileEntity`), and nothing in the stored state says the
  door is swinging any more. So `hasTileEntity` is true for every upper half, and
  `createNewTileEntity` makes none: a lookup at a door at rest asks for one and gets null, and the
  door stays free.

The renderer draws both halves' own closed models turned about the hinge, so handles, bars and a
fitted closer's body swing with the leaf; a closer's shoe stays put and its arm is solved for the
angle (below). With `animateDoors` off it draws them where they are going at once. Every face it
draws is shaded as the world shades a block face, by the way it faces at that moment, so the last
frame of a swing is as light or dark as the baked model that replaces it (the renderer used to draw
the leaf unshaded, a visible step at both ends of every swing).

**The open model is the closed one turned about the hinge**, a quarter turn about the pivot
(0.875, 15.125) px for a left hinge, which carries the leaf from the outside face to lie along the
jamb with its outside face to the room and its latch edge inward. The generator writes it out as
its own model, since a blockstate rotation turns about the block's centre and would put the hinge
in the wrong corner; the renderer turns about the same pivot, so the swing ends on exactly the
model that replaces it. The right-hinged models are the left's mirror.

**Which way a door swings: its kind's default, or reversed.** The exit, storefront and fire doors
(`OUTSWING`, in `gen_doors.py` and `DoorSwingDirection`, SHARED) swing **out** by default, toward
the outside, as real ones do: an exit door opens in the direction of escape, which is what lets a
push bar work at all -- on a door that swings toward you it is a pull handle nobody can pull. Every
other door swings in by default. Any placed door may be **reversed** from that (the upper half's
bit 4, the `reversed` state, which the lower half reads from it as it reads the hinge): the way a
door actually swings is its kind's default, the other way if it is reversed
(`BlockBuildingDoor.outward`, `outswing != reversed`). Everything that depends on the direction
reads that, never the kind: the models (through `reversed` in the blockstate), the collision box,
the renderer's pivot and turn, the closer's side and the push bar's press.

A reversed door's models are the **depth mirror of its kind's own**, shut and open, hardware and
all (`_out` for a kind that swings in, `_in` for one that swings out). So a push bar stays on the
face that is pushed: a reversed exit door swings in, and has its bar on the outside. The facing
still decides the inside, so a keypad lock still lets people out freely from the side the door
faces, whichever way it swings.

**Choosing.** Sneaking while placing hangs a door reversed; the Door Swing Tool flips a hung one
and its pair (`flipSwing`), only while both are shut and still, since flipping one open or
mid-swing would jump its leaf across the cell. A door placed as a pair takes its partner's
direction whatever the player does, so a pair can never swing two ways. A custom door is never
reversed (`reversible()`): its movement belongs to its settings, and its swing always goes in.

**Worlds saved before a door could be reversed.** Bit 4 used to mean "swinging", so it is read as
"reversed" now. A door at rest had it clear, so every existing door is unchanged. A door saved in
the eight ticks of a swing had it set -- and also had the swing's tile entity saved with the chunk,
which the server otherwise never has. That is how it is told apart: a `TileEntityDoorSwing` on the
server is put right on its first tick, or by the end-of-swing tick the save brought back, whichever
comes first (`TileEntityDoorSwing.putRightLegacySwing`): bit 4 is cleared, so the door is not
turned round, and the tile entity goes.

A door that swings out is the **depth mirror** of one that swings in: its leaf hangs on the *inside* face of
the cell (z 0..1.75 drawn north-inside) and turns outward about (0.875, 0.875), so the open leaf
lies along the hinge jamb inside its own cell exactly where an inswing door's does, and the open
collision box is the same. Only the shut box moves, to the inside face. The one thing that has to
leave the cell is the hardware on the inside face -- the push bar, the inside lever -- which stands
proud of the wall into the room by its own depth while the door is shut, as it does on a real door
hung flush with the wall; open, it is inside the cell. The facing, the placing rule, pairs,
redstone and keypad locks are untouched: the inside is still the side the door faces, and still
the side a locked door lets people out from, which for an exit door is the side with the push bar.

**The closer's arm articulates.** A real closer is three parts: a body on the leaf, a shoe fixed to
the frame, and an arm of two rigid links between them -- the main arm from the body's spindle to an
elbow, the forearm from the elbow to the shoe. The leaf carries the spindle round the hinge; the
shoe does not move; so the elbow can only be where a circle of the main arm's length about the
spindle meets one of the forearm's length about the shoe, on the side the arm folds to.
`DoorCloserArm.solve` works that out for any angle and `gen_doors.closer_joints` for the two it
bakes, from the same constants (`CLOSER_*`, SHARED): shut, the arm lies folded along the door with
its elbow toward the latch, as a parallel arm does; open, it reaches from the body, now in the
opening, out through the top of the opening to the shoe.

- **It is on the push side, for every door, whichever way it swings.** The leaf opens *within the wall's thickness* and ends
  lying along the jamb, so the face the door swings toward -- where a regular-arm closer would go --
  finishes against the jamb block, and an arm from a body there cannot reach the frame without
  passing through the open leaf. The push face turns into the opening instead, and a parallel-arm
  closer, the common mount on real commercial doors, is what goes there. So an inswing door's
  closer is on its outside (it used to be on the inside, with an arm that swung off with the leaf),
  and an outswing door's -- the exit door's, beside the push bar -- is on its inside. The body and
  shoe stand proud of the wall by a few pixels, as on a real door hung flush with the wall.
- **The models mark which part is which by tint index** (no colour handler is registered for the
  doors, so it tints nothing): the shoe `TINT_FIXED`, which the renderer draws unswung, and the arm
  `TINT_ARM`, which it leaves out and draws itself as bars between the solved points. The body is
  unmarked and swings with the leaf.
- **Both baked poses put each link on a multiple of 22.5 degrees**, the only angles a model element
  can be turned to. That is what fixed the link lengths and the shoe (5.3482 and 5.2133 px, shoe at
  (6.5317, 18.995)): shut the links are at 0 and 157.5, open at 45 and 90. Of the arrangements that
  land on those angles, this is the one that keeps the arm clear of the leaf and the jambs for the
  whole swing and does not pull straight or fold flat. `DoorCloserArmTest` holds the baked models
  to the solver and the arm clear all the way round: change a constant and it fails until the
  generator and the Java agree again.

**A push bar presses.** On the exit and storefront doors the touch bar (`TINT_PUSH`) dips a pixel
toward the leaf over the first quarter of an opening swing and comes back out over the second --
north in model space on a door that swings out, south on one reversed to swing in -- as
it does under the hand that unlatches a real one. Closing, it stays out: a door shutting on its
closer latches without the bar moving. This is the renderer's alone -- at rest the models draw the
bar out, as they always did, so a door with no swing in progress costs nothing more.

Glazed doors (the lites, the fire door, storefront, half-glass back door, job trailer door) draw
in **two passes**: the faces that wear the door's own face textures (`_upper`, `_lower`, where every
lite and pane is drawn) in the translucent pass, and everything else -- the leaf's edges, handles,
push bar and a fitted closer -- in the cutout pass (`DoorLayerModel`, which wraps each glazed door's
baked model and sorts its quads by the pass being drawn). The rest are cutout only. Drawn whole in
the translucent pass, a glazed door's closer lost its body to the frame behind it from some angles
and its arm looked folded the wrong way (issues #235 and #236): see the traps. The wrapper is
registered with Core's `CsmBakedModelWrappers` rather than put in place by walking the model registry
in a `ModelBakeEvent` handler, which in a pack running VintageFix finds no door at all and left every
glazed door's glass opaque (issue #242; PERFORMANCE_AND_SECURITY.md).

### Centred in a wall of panes

A door hangs on one face of its cell, flush with a solid wall's face. In a wall of glass panes,
which stand on the **centre plane** of their cells, that left the leaf 7 px off the glass (#395).
So a swinging door (`BlockBuildingDoor` itself, `centrable()`: not the sliders, which already stand
in the wall's middle, nor custom doors) with a **thin centred wall on both sides** draws its leaf on
its cell's centre plane, in line with the glass. Nothing to do and nothing stored: doors already
standing between panes in a world centre themselves, and one whose pane is broken goes back.

- **What counts as a pane** (`BlockBuildingDoor.beside`, the one place): vanilla glass panes,
  stained glass panes and iron bars (`BlockPane`); any block implementing Core's
  `ICsmCentredThinWall` -- the Glazing panes, a Glazing window set **centred** in the wall (flush and
  inset ones are not), Furnishings' cubicle panels; and a sliding door's fixed sidelite.
- **The rule** (`DoorCentring`, pure and tested): each side, left and right along the wall, meets
  panes if a pane stands beside either half of the door (glass over a knee wall counts), or if a
  centring door facing the same way stands beside its lower half with a pane beside either of
  *its* halves on the far side -- the other leaf of a pair. Both sides must meet panes. So a pair
  between panes centres, both leaves; a door at the end of a run of panes with a solid wall on its
  other side stays flush with that wall; a door in a solid wall is unchanged.
- **How far.** The shut leaf's centre plane moves from half a leaf in from the face (15.125 px
  for a door that swings in, 0.875 px for one that swings out, inside to the north) to 8:
  `SHIFT_PX` = 7.125 px, inward for an inswing door and outward for an outswing (reversed) one.
- **Everything moves by that one offset**, because it is all drawn in the door's own model space:
  the shut and open models, the collision and selection boxes (`leafBox`, the narrow leaf's open
  box), and in the swing renderer the hinge's pivot, a closer's shoe and solved arm, and the push
  bar (one translate before any of them). The open model is the shut one turned about the pivot,
  so moving both keeps the swing ending on the open model. Open, a centred leaf reaches 7 px past
  its cell into the room, as a real door in a glass partition does; its box goes with it.
- **The panes join the door.** A centred door answers `canBeConnectedTo` on the two faces along
  its wall, so a vanilla pane runs its arm on to the door's edge instead of stopping in the middle
  of its cell, and a Glazing pane meets it with an `edge` (its frame, there, is the door's jamb).
- **Neighbour changes redraw it.** A block change redraws only the cells next to it, but the other
  leaf of a pair, and the panes that join a door, can be two cells from the pane that changed. A
  door whose side changes sends a block event (`EVENT_REDRAW`) that has each client redraw two
  cells either way along the wall.

**Why no blockstate property.** `centred` would have doubled every door's states and baked
variants (memory, PERFORMANCE_AND_SECURITY.md) to move quads that are otherwise identical. It is an
**unlisted** property instead (`CENTRE`, the world direction to move, filled in by
`getExtendedState`), and `DoorCentringModel` -- a `CsmBakedModelWrappers` wrapper on every centring
door's world models, outside `DoorLayerModel` -- moves the quads when it is set and passes the model
through untouched when it is not. Moved quads are made once per model, pass, direction and face and
kept. A face culled toward the front or back is no longer flush with anything once moved, so those
are drawn with the unculled faces; faces culled up, down or sideways stay on their planes and keep
their culling. The swing renderer asks the models with a plain state, so it gets them unmoved and
moves the whole drawing itself.

### A card on the glass (#423)

A glazed swinging door implements Core's `ICsmDoorLeaf`: `leafPose` returns where the leaf is --
the facing turn, the centring shift, the hinge pivot and angle (from `TileEntityDoorSwing` part
way through a swing, on a client), the shut leaf's inside and outside faces (14.25 and 16 px for
a door that swings in, 0 and 1.75 for one that swings out) and the middle of its width (off to
one side on a narrow leaf). That is the swing renderer's own transform, so anything drawn through
it lies on the leaf whatever the door does. Furnishings' flip sign and hours card use it
(`SHOP_SYSTEM.md`, "Window signs"); `takesCard()` is `centrable() && glazed()`. The door stores
nothing for it and gains no state: the card is its own block in front of the door. A click with an
`ICsmDoorCard` item in hand is passed to the item instead of opening the door.

## Hospital doors

Twelve leaves on `BlockBuildingDoor`, by registry name, three finishes by two leaves, each full
or narrow: a **maple** veneer, or hollow metal painted **blue** or **sage** (named "Blue Metal",
"Sage Metal", which is also what prices them in sheet metal); a **vision lite**
(a narrow 4 x 25 in lite toward the latch) or **half glass**. Every one has a stainless kick plate
across the foot of both faces and a lever. They swing in, as an interior door does, and do
everything the other doors do: pairs, the Door Closer, the Door Swing Tool, keypad locks,
redstone.

- **Single and double.** One door is a single; two of a kind side by side, latch to latch, are a
  double pair, made by placing them (or by command, below) as any pair is.
- **1.5-leaf (unequal pair).** A **narrow leaf** (`..._narrow`) is an 8 px leaf hinged in the
  middle of its cell, with a fixed sidelite in the other half: an inactive leaf beside its
  frame's sidelite. It pairs with the full leaf of its own finish and leaf type
  (`BlockBuildingDoor.pairFamily`, the registry name without `_narrow`), and is placed on the full
  leaf's latch side, hinged the other way, so the two leaves meet in the middle. How the pair
  opens:
  - a hand (or a linked keypad, button or station) opening the **full leaf** opens it alone; the
    narrow leaf is **held**, as a real inactive leaf is by its flush bolts;
  - a click on the **narrow leaf** opens **both** -- for a bed or a cart;
  - **redstone** at either opens and shuts **both** (`setOpen` skips the held leaf only for a
    hand opening the full leaf);
  - shutting either shuts both.
  The narrow leaf takes no closer (its models have none, and the item refuses it); fit the
  closer to the full leaf, which shuts the pair. It turns about (8.875, 15.125) px rather than the
  usual pivot (`pivotX`, SHARED with `gen_doors.NARROW_PIVOT_X`), and its sidelite is marked
  `TINT_FIXED`, so the swing renderer turns the leaf and leaves the sidelite where it is (the
  renderer now draws a lower half's fixed quads too). Open, its box covers the sidelite and the
  open leaf. Its face texture is the 8 px leaf drawn twice side by side, and the sidelite's the
  same, so a face shows the whole drawing whichever half its position-derived UVs land on.
- **Smoke barrier doors** (`door_smoke_metal_grey`, `door_smoke_metal_beige`): cross-corridor
  smoke compartment doors, hollow metal in neutral colours with no red in them, a tall vision
  panel, a stainless push plate on the push face and a pull bar on the other, kick plates. Placed
  as a double pair across the corridor. **The closer is built in** (`builtInCloser`): the upper
  half reads its closer bit as set whatever the metadata says, sneak-clicking does not take it
  off, and breaking one drops no closer item. So the doors **shut the moment the redstone holding
  them goes**: Life Safety's Magnetic Door Holder powers the door beside it while its panel is
  normal and drops the signal on alarm, which is all the release there is. Nothing in Building
  names Life Safety; any redstone does the same.
- **Lead-lined door** (`door_lead_lined`): a solid veneer leaf with a small lead-glass lite and a
  radiation trefoil plate (the public-domain symbol, black on yellow) on its outside face. The
  plate stays on the outside face whichever way the door swings: reversed, the leaf is mirrored to
  the inside face of the cell and the plate is put back on its outside (`trefoil_plate` in the
  generator), rather than mirrored with it as handles are.

## Automatic sliding doors

`BlockAutoSlidingDoor` (by registry name) is a `BlockBuildingDoor` that slides: two halves, the
same metadata, keypad locks and pairs, so all of that works unchanged. A **slider**'s hinge is the
side it slides toward; it stands in the middle of the wall (z 4..5.75 px, inside to the north)
and slides 15.5 px along it, ending in the next cell: in front of a fixed **sidelite** (which
stands in the plane behind it, z 6.5..8.25) or into the wall, like a pocket door.

- **Bi-parting**: two sliders side by side hinged on their far sides, latch to latch (a pair); they
  part in the middle. **Single-slide**: one slider with a sidelite on its hinge side. An entrance:
  sidelite, slider, slider, sidelite.
- Every cell carries a length of the operator header across the top of its upper half (fixed,
  `TINT_FIXED`), and a slider the motion sensor on each face of it. The panels are aluminium (clear
  or dark bronze) round clear glass with a mid-rail at push height and dark break-out pivots at
  the hinge-side corners, so they read as break-out panels. Glass in the translucent pass, the rest
  in the cutout pass (`ICsmGlassFronted`).
- **Opening.** The **approach sensor** (`AutoDoorSensors`) opens a slider and its pair as a
  player comes within `sensorRange` blocks (2.5 by default) of either face, roughly in line with
  it (within 0.9 of its middle along the wall) and at its height, as a real door's header sensor
  does. Redstone opens it while powered; a click opens it by hand; a linked keypad, button or
  station as on any door; and an old **activation mat** (`BlockAutoDoorMat`, see below) still
  does. A sidelite never moves (a click does nothing). A click on an open slider does nothing
  either: its sensor shuts it, and a click used to shut it in the face of whoever was walking
  through (#352).
- **Closing.** Whatever opened it, it shuts **3 s** (`HOLD_TICKS`, 60) after the last thing that
  did: the sensor, every look while someone is in its zone, and each step on a mat, push the time
  back (`armClose`, the closer's deadline). The door's one
  scheduled tick then shuts it, unless redstone still holds it, or a player or a non-hostile
  creature is in the doorway or within a block and a half either side, when it looks again a
  second later. That look is the only entity search and only an open door makes it. When the
  redstone goes, it shuts the same way after the hold time. **Nothing ticks while the door is idle
  and there is no tile entity at rest.**
- **The slide is animated** by the swing's own machinery: the same client-only
  `TileEntityDoorSwing`, made by the block event and gone when the movement ends, now told how
  long the movement takes (`motionTicks`: 8 for a swing, 14 for a slide), and the same renderer,
  which moves the panel's shut models along the wall (eased) instead of turning them, leaving the
  header where it is. At rest it is baked models; the open models are the shut ones moved 15.5 px
  with the UVs they had shut written out, since past 0..16 a position-derived UV samples other
  sprites.
- **Locks.** A slider locked by a keypad does not open for someone on its outside (the side away
  from its facing), by the sensor or a mat; someone inside still opens it (free egress). A click from outside asks
  for the code as on any locked door.
- **The sensor's cost.** The rule above stands: nothing ticks on an idle door. Each world keeps a
  list of its sliders (lower halves) by chunk, in its saved data (`csm_auto_door_sensors`, beside
  `DoorLocks`), and every `sensorIntervalTicks` (4 by default) looks only in the chunks within
  reach of each player: no players, no work; a player with no slider near costs a map lookup or
  four. Placing a slider adds it, breaking it takes it off, and a slider the sensor finds gone is
  dropped. A slider also ticks randomly, and its random tick does nothing but add it (never the
  vanilla random tick, which would run the closing tick), so sliders placed before the sensor, or
  ever missed, join the list within a few minutes of their chunk loading. Only players trigger it;
  a creature near an open door keeps it open through the doorway check. `automaticDoors` in the
  config: `sensorEnabled`, `sensorRange` (1 to 6), `sensorIntervalTicks` (1 to 20). Measured
  2026-11-05 with 400 sliders in the chunks round a player (none in reach to open): about
  0.013 ms a tick of server time (a CPU sample over 15 s).
- **The mat (legacy)** is in the building module's hidden tab (`CsmTabBuildingHidden`) since the
  sensor: not in the creative inventory or the Fabricator, still registered, so mats already laid
  keep working. It is a pixel-thin rubber mat with an aluminium edge, laid on the floor in front of
  the door. It opens sliders in the four cells around it at its own height and the cell above it (a
  pair opens with either half). It answers players and any creature that is not hostile, at most
  every 10 ticks a mat. It listens through `onEntityCollision`, as a pressure plate does, not
  `onEntityWalk`: the game sends the walking callback to the block under the walker's feet, which
  for a mat a pixel thick is the floor under it.
- No closer (the item refuses it) and no reversing (the Door Swing Tool refuses it).

### Wide and telescoping sliders

`BlockAutoSlidingDoorMulti`, a subclass, for leaves of more than one cell. A **leaf** is a run of
cells side by side, facing the same way and hinged the same way (toward the pocket they slide to).
Where a cell is in its leaf, counted from the hinge side, is the actual-state `cell` (0..2), read
from its neighbours: no metadata, and the ordinary sliders' state count is untouched.

- **Wide** (`auto_door_wide_slider_*`): two cells draw one panel two blocks wide (each draws only
  its outer stile, the rails run through) that slides two blocks into a pocket of two ordinary
  sidelites. Bi-parting: `S S W W W W S S`, a 4-block opening; one leaf alone is a 2-block single
  slide.
- **Telescoping** (`auto_door_tele_slider_*`): two or three cells, each a whole panel on its own
  plane (`TELE_Z`, cell 0 behind, in front of the sidelite's), cell `i` sliding `i + 1` blocks, so
  open they all stack over one ordinary sidelite. Bi-parting 2 + 2: `S T T T T S`, a 4-block
  opening; three cells and one sidelite: a 3-block single slide. The header is deeper to cover the
  planes.
- **Placing.** A cell placed beside one of its kind joins that leaf (same hinge) while the leaf is
  short of full (wide 2, telescoping 3); on a leaf's latch side, sneaking (or a full leaf) starts the
  other leaf of a bi-parting pair instead. With no neighbour, the hinge is the side of the opening
  clicked, as for any door. By command, give the hinges as for a pair (`8` / `9` on the uppers).
- **One door.** Every cell in the run along the wall (both leaves) opens and shuts together; a
  keypad lock on any cell holds the run shut against someone outside; and it shuts only when the
  doorway along the whole run is clear.
- **Models.** Shut, JSON. Open, **OBJ** (`<name>_c<cell>_<half>_<hinge>_open.obj`, MTL per finish,
  `auto_door_<finish>.mtl`): a JSON element cannot reach past -16..32 px, and a 2- or 3-block slide
  does. `gen_doors.write_auto_multi_objs` makes each OBJ from the shut JSON *as written* (after
  `model_depth`), moving every part but the header (`TINT_FIXED`), so open and shut are one
  picture. The slide renderer moves the shut model by `slide(door)` (`travel - STRIP`).

### Tall sliders

Three blocks tall, in every kind and finish: 2 wide (a tall bi-parting pair, or a tall wide leaf
alone), 3 wide (a tall 3-panel telescoping leaf) and 4 wide (tall wide or telescoping bi-parting).

- **Structure.** A tall door is the same class as its 2-tall kind (`tall()`: the name starts
  `auto_door_tall_`), with its usual two halves: the lower half draws the 2-tall **lower** model,
  the upper half a **middle** model (stiles and glass the whole height, nothing across;
  `<2-tall name>_middle_*`, `_c<cell>_middle_*`). Above it stands `auto_door_tall_top_<finish>`
  (`BlockAutoDoorTop`), which draws the 2-tall kind's **upper** model: the top rail, the glass's top
  and the header. No door's metadata or `HALF` changes.
- **The top keeps no state.** Its actual state follows the door below (`kind`: slider, wide, tele,
  sidelite; `cell`, `facing`, `hinge`, `open`, `swing`), so one top block per finish serves every
  kind. Its metadata is always 0.
- **Placing and breaking.** The upper half's `onBlockAdded` puts the top up (so a door placed by
  hand or by command gets one), and a tall door needs the cell two above to be free. The top goes
  by itself when the door below goes (`neighborChanged`); breaking the top breaks the door (which
  drops from its lower half); a click on it is a click on the door.
- **Moving.** The slide renderer draws the top's quads with the halves', its header fixed and the
  rest moved; at rest the top's baked model (hidden while `swing`, as the door's is) takes over.
  The swing's redraw marks the cells round the upper half, which include the top.

## Dark oak doors

Four more leaves on `BlockBuildingDoor`, drawn by the same generator rows as their oak and white
siblings, so they do everything those do (pairs, hinge sides, the Door Closer, the Door Swing
Tool, keypad locks, redstone): a flush veneer **interior door**, the same with a **vision lite**, a
six-panel **front door** (the family's panelled look) and a **fire door** with a wired lite, the
fire door's look on a veneer leaf. As the steel fire door does, the dark oak fire door swings
**out** by default (`OUTSWING`, in `gen_doors.py` and `DoorSwingDirection`). The plain and lite
leaves wear black levers, the front door brass, as the white and black front doors do.

## Cathedral doors

A great door for a church portal: `BlockCathedralDoor` (`cathedral_door_<variant>`), a leaf **two
blocks wide** and as tall as its opening, in dark oak, weathered oak or bronze, with iron strap
hinges on its bottom and top rows (bronze straps on the bronze door), a ring pull, and studded
panels on its outside face (boards and ledges inside). `BlockCathedralDoorArch`
(`cathedral_door_<variant>_arch`) is its **pointed head**: three courses of leaf above it, cut by
the arch, with the stone beside the arch (the spandrel) in the leaf's plane, in the module's own
ashlar or cast stone veneer (below). Two leaves
latch to latch are a **pair**, and their heads make one arch four blocks across; a single leaf's
head is a lancet two across. Both rise three blocks. `BlockCathedralTympanum` fills the same arch,
fixed, over a square-headed door, and `panelling_carved_dark_oak` is a block of linenfold for the
surround. Every asset comes from `gen_cathedral_doors.py`, which `gen_doors.py` imports and writes
and checks with the rest (no religious symbols: the tympanum's carving is plain blind tracery,
two lancets and a ring).

- **A cell is open where it meets the next cell of its leaf, on purpose (#406).**
  `audit_model_closure.py` flags the open latch cells and the arch head and spandrel cells at up
  to 100%: each is a slice of the leaf, open on the plane it shares with its neighbour. No cell is
  seen alone: the item places the whole leaf (`ItemCathedralDoor` to `placeFromItem`) and the head
  as all six of its cells on a leaf (`BlockCathedralDoorArch.placeFromItem`, refused without
  one), and `breakBlock` takes the whole leaf and its head with any body cell, and the head with
  any head cell. Assembled, a leaf is 0% open shut or open, and with its head and spandrel at
  most 8% from a diagonal (not yet pinned to a part; the head alone is open on top, where the
  wall above it closes it). A leaf filled in by command cell by cell is whole once it is filled.
- **Placing from the item.** Look in from outside, as for any door. The cell clicked into is the
  leaf's **hinge column** and the leaf grows to the right (**sneak**: hinged on the right, growing
  left), filling the opening upward: three blocks, or four if the fourth is clear. A leaf placed
  beside another leaf's latch column, that leaf still alone, becomes its **pair**: it hinges on
  the far side and grows away from it. The **arch head** is placed on top of a leaf (click the
  top of its top row): it fills three courses over both columns, hung and opened as the leaf is.
  The **tympanum** is placed from its left column: four blocks across where there is room
  (**sneak** for two), three high, on the top of a square-headed leaf or anywhere else. A click on
  the top of a leaf holding either places it rather than opening the door.
- **The spandrel's stone** is `stone_ashlar` or `stone_cast`, the Building module's own stone
  veneers (`gen_stone.py`), so an arch set in a wall of either reads as part of it: **cast stone
  where a jamb either side of the arch, at that course, is a cast stone block** (the block, its
  stairs, slab or fence), ashlar otherwise. Nothing is stored and nothing is chosen: build the jambs
  of cast stone for cast stone dressings round an ashlar wall's doorway. The tympanum does the
  same.
- **Using.** A click opens or shuts the leaf and its pair. **Redstone** at any cell of a leaf
  holds it and its pair open while powered. A **keypad, button or control station** links to a
  leaf as to any door (sneak-click the control, then any cell of the leaf); a keypad locks the
  leaf (and so the pair) from outside, and the inside still lets people out. No closer and no
  reversing: a cathedral door swings in.
- **Breaking** any cell of the leaf takes the whole leaf and its head; one item drops (and the
  head's, for a survival player). Breaking a head cell takes only the head.

**One block per cell, not a master and parts.** A leaf could have been one master cell with
invisible part cells, as Roads' utility box and Healthcare's units are. That was weighed and
turned down: a master's four bits are spent on the facing, open and hinge every leaf needs, so its
height and its head would have had to live in a tile entity, and a refill command would have been
needed to put back lost parts; one cell drawing a 2 x 7 leaf would be lit by its own light, culled
with its own chunk section, and reach past the -16..32 a JSON element allows. Instead, as a garage
door is built to its opening, **every cell stores the same four bits** -- facing (bits 0-1),
open (bit 2), hinged on the right (bit 3) -- and reads the rest from its neighbours as actual
state:

| Property | Where from |
|---|---|
| `column` (hinge / latch) | count the like cells beside it toward its hinge side: even is the hinge column, odd the latch, so two leaves hinged the same way side by side stay two leaves |
| `row` (bottom / middle / top) | whether a like cell is below it and above it; straps go on the bottom and top rows, the ring pull on the bottom row of the latch column |
| `course` (0-2), `paired` (head only) | like cells below it; whether, past its latch column, the next leaf's head is hinged the other way |
| `stone` (ashlar / cast, head and tympanum) | the jambs either side of the whole arch at the cell's height: beside this leaf's hinge column, and past its latch column (past the other leaf of a pair); cast if either is a `stone_cast` block |
| `swing` | whether the leaf's **master** -- its bottom cell on the hinge side -- has a `TileEntityDoorSwing` |

So each cell draws its own piece from baked models and nothing has a tile entity at rest. States:
the leaf block 4 facings x 2 open x 2 hinges x 2 columns x 3 rows x 2 swing = **192**, the head
4 x 2 x 2 x 2 x 3 courses x 2 paired x 2 stones x 2 swing = **768**, the tympanum 4 facings x
4 columns x 3 courses x 2 paired x 2 stones = **192**, the panelling 1; 3,457 for all ten blocks.
Every blockstate is a multipart, which CSM bakes once for all of a block's states, so the stone
adds states (plain objects, no neighbour table) and no baked model. A body cell draws one model;
a head or tympanum cell draws its piece of leaf and, where the arch leaves any, its spandrel, a
part of its own shared by every variant and the tympana (`cathedral_spandrel_<stone>_...`, 40
children of 20 geometry parents). Each model is a child of a geometry parent shared by the three
variants (a model names textures only): 110 geometry parents and 310 small children in all. The
cost of finding things out from
neighbours is a handful of `getBlockState` calls per cell when a chunk is built (the run walk
stops at the first unlike cell; a leaf is at most 12 cells tall), and the same when a door is
clicked or its neighbours change.

**The swing.** Opening sets every cell of both leaves' `open` (flag 10, no neighbour updates) and
sends a block event to each master; each client that gets it puts a `TileEntityDoorSwing` on the
master (the same client-only tile entity as the doors', told to take 16 ticks) and has every
cell rebuilt. The cells read `swing` true and draw nothing; the renderer draws every cell's own
shut model, moved to where the cell is in the leaf and turned about the hinge pivot (T/2, 16 -
T/2) px, T = 2.5, which `gen_cathedral_doors.py` turns the open models about, so the swing ends on
exactly the open models. The head's stone is marked `TINT_FIXED` and drawn where it is. When the
swing is over the tile entity takes itself away and the cells are rebuilt again. The latch
column's open model lies along the jamb a block inside its cell, at x -16..-13.5 px and z -16..0
in its own frame, inside what a JSON element may reach. Nothing on the inside face of the latch
column can stand proud of the leaf, or its open model would pass -16: the ring pull and the
straps are outside.

**The open leaf's far half.** That half lies in the cell inside the hinge column's, diagonal to
its own cell, and neither the game's collision nor its look ray ever asks a block about a cell
diagonal to it (below, Traps). So the **hinge column's** open box is the whole leaf, its own half
and the latch half beside it, which makes the far half solid; and a click whose look ray meets
the far half before what it landed on (the wall behind, as a rule) is given to the door by
`DoorClickThrough`: a right click works the door as a click on the leaf does, a left click does
nothing, so the wall is neither built on nor broken. The outline still shows the wall there.

**The arch.** Each side of the arch is an arc centred on the springing line: over a pair, a span of
64 px and a rise of 48 (radius 52, a drop arch); over a single leaf, 32 and 48 (radius 80, a
lancet). It is stepped a pixel row at a time and rows of the same width merged, so a head cell is
up to sixteen elements of leaf and as many of stone. The tympanum's carving is one 64 px sheet
drawn at 16 px a block, each cell's face given its window of it as explicit UVs.

## Style doors

Sixteen wood styles in eight finishes each -- oak, spruce, birch, jungle, acacia, dark oak, painted
white, painted black -- and four metal doors: 132 doors, written by
`dev-env-utils/scripts/gen_wood_doors.py`, which `gen_doors.py` imports and writes, checks and
prints fragments for with the rest (as it does `gen_cathedral_doors.py`). They are made for
houses, farms, cottages, beach and tropical builds, Japanese interiors, a western street and a
jail, and stand in for Macaw's Doors in a world that had it (see **Migrating from Macaw's Doors
and Windows**). Every one is a `BlockBuildingDoor` or one of its two subclasses, so it pairs, hinges
either side, locks with a keypad, swings on the swing renderer and is set with the Door Swing Tool.

| Style | Registry name | Class | Hardware |
|---|---|---|---|
| Barn Door (board and batten, a Z brace) | `door_barn_<finish>` | `BlockBuildingDoor` | black lever |
| Barn Door with Glass | `door_barn_glass_<finish>` | `BlockBuildingDoor` | black lever |
| Dutch Door | `door_dutch_<finish>` | `BlockDutchDoor` | black lever |
| Horse Stall Door (a Dutch door, bars in its top) | `door_stall_<finish>` | `BlockDutchDoor` | black lever |
| Cottage Door (boards, iron straps, a small four-light window) | `door_cottage_<finish>` | `BlockBuildingDoor` | black knob |
| Raised Panel Door | `door_classic_<finish>` | `BlockBuildingDoor` | brass knob |
| Four-Panel Door | `door_four_panel_<finish>` | `BlockBuildingDoor` | brass knob |
| Glass Door (full glass in a wood frame) | `door_glass_<finish>` | `BlockBuildingDoor` | silver lever |
| Log-Framed Glass Door (glass in a bark frame) | `door_log_glass_<finish>` | `BlockBuildingDoor` | black lever |
| Louvred Beach Door | `door_louvred_<finish>` | `BlockBuildingDoor` | brass knob |
| Slatted Tropical Door (open between its slats) | `door_slatted_<finish>` | `BlockBuildingDoor` | brass knob |
| Saloon Door | `door_saloon_<finish>` | `BlockSaloonDoor` | none |
| Modern Flush Door (a slim vision strip) | `door_modern_<finish>` | `BlockBuildingDoor` | silver lever |
| Shoji Door, Full Shoji Door, Paper Screen Door | `door_shoji_<finish>`, `door_shoji_full_<finish>`, `door_paper_<finish>` | `BlockBuildingDoor` | none |
| Jail Cell Door (Metal Bars), Reinforced Metal Door, Hazard-Striped Metal Door, Metal Door with Window | `door_metal_jail`, `door_metal_reinforced`, `door_metal_warning`, `door_metal_windowed` | `BlockBuildingDoor` | lever |

`<finish>` is `oak`, `spruce`, `birch`, `jungle`, `acacia`, `dark_oak`, `white`, `black`
(`gen_wood_doors.FINISHES`). All the textures are drawn by the generator, 16 px a half, original
pixel art. Bars, slats and spindles are cut out (alpha 0) and drawn in the cutout pass; glass
is translucent, and a door with glass says so in its name (`glazed()` matches `glass`,
`cottage`, `modern` and `windowed`), which puts its face quads in the translucent pass.

**Models.** The geometry is shared: one parent per hardware kind (lever, knob, none, saloon),
half, hinge, swing and pose (`wooddoor_geo_<kind>_<half>_<hinge>[_out][_open]`, elements only,
built with `gen_doors.leaf`, `lever`, `knob`, `_open` and the depth mirror). Each door's sixteen
models (eight for a Dutch or stall door, which has no reversed set) are children that only name
its face, edge and hardware textures. The blockstates are `gen_doors.state_for`'s multipart; the
Dutch doors have their own (`dutch_state`).

### Dutch and horse stall doors

A Dutch door's top half opens on its own. `BlockDutchDoor` uses the upper half's **`reversed`**
bit to mean "the top is open". A Dutch door therefore has no reversed swing: it always swings in,
and the Door Swing Tool refuses it with a message (`gui.csm.door.swing_dutch`).

- **Clicking the top half of a shut door** opens or shuts only the top, and the top of its pair
  too. The block event carries which halves move (`MOVE_UPPER`), so the swing renderer turns only
  the upper half.
- **Clicking the bottom half** opens or shuts the whole door. Opening a door whose top is
  already open clears the bit and swings only the lower half (`MOVE_LOWER`) to meet it.
- **The upper half's blockstate** draws its open model while the door is open *or* its top is
  open, and its box is the open box then.
- **No Door Closer.** `takesCloser()` is false: the closer arm would have nothing to hold while
  the top stands open.

A horse stall door is the same block with bars in its top.

### Saloon doors

A pair of short leaves at chest height (the leaf runs from `SALOON_FOOT` in the lower half to
`SALOON_TOP` in the upper, shared with `BlockSaloonDoor.LEAF_FOOT` / `LEAF_TOP`). It always hangs
centred in its cell, and its box covers only the leaf, no taller than
the leaf.

- **It swings away from whoever pushes it.** When it is shut, a click sets its `reversed` bit by
  the side the player stands on, on both leaves of a pair, and then opens it.
- **It falls shut by itself** about 1.5 s (30 ticks) after it is opened. `shutsItself()` arms the
  same deadline the Door Closer uses, with its own time (`closerTicks()`), and no closer is fitted
  or drawn.
- **The Door Swing Tool refuses it** (`gui.csm.door.swing_saloon`).

## Migrating from Macaw's Doors and Windows

A world built with Macaw's Doors (`mcwdoors`) and Macaw's Windows (`mcwwindows`) keeps its doors
and windows when those mods are taken out and CSM: Building Materials is installed. Every one of
their 144 blocks and 152 items has a CSM counterpart. The table is `MacawsMigration`, and
`MacawsMigrationTest` checks it against every id in the two jars.

| Macaw's | CSM |
|---|---|
| `<wood>_barn_door`, `_barn_glass_door` | `door_barn_<wood>`, `door_barn_glass_<wood>` |
| `<wood>_stable_door`, `_stable_head_door` | `door_dutch_<wood>`, `door_stall_<wood>` |
| `<wood>_cottage_door`, `_classic_door`, `_four_panel_door` | `door_cottage_<wood>`, `door_classic_<wood>`, `door_four_panel_<wood>` |
| `<wood>_glass_door`, `_bark_glass_door` | `door_glass_<wood>`, `door_log_glass_<wood>` |
| `<wood>_beach_door`, `_tropical_door` | `door_louvred_<wood>`, `door_slatted_<wood>` |
| `<wood>_western_door` | `door_saloon_<wood>` |
| `<wood>_modern_door` | `door_modern_<wood>` |
| `<wood>_japanese_door`, `_japanese2_door`, `_paper_door` | `door_shoji_<wood>`, `door_shoji_full_<wood>`, `door_paper_<wood>` |
| `metal_door`, `metal_hospital_door` | `door_metal_grey`, `door_hosp_metal_blue_lite` (existing CSM doors) |
| `metal_reinforced_door`, `metal_warning_door`, `metal_windowed_door`, `jail_door` | `door_metal_reinforced`, `door_metal_warning`, `door_metal_windowed`, `door_metal_jail` |
| `<wood>_window`, `_plank_window` (a cross of bars) | `glass_window_<wood>_divided` (pattern Divided casement) |
| `<wood>_window2`, `_plank_window2` (plain) | `glass_window_<wood>` (pattern Casement pair) |
| `<wood>_win_2tall`, `_planks_win_2tall`, `_window2_2tall`, `_plank_window2_2tall` | the same, two blocks tall |
| items `print_<wood>` | `minecraft:paper` |
| items `window_base`, `window_centre_bar_base` | `minecraft:stick` |

`<wood>` is Macaw's six woods. The window finishes spell dark oak as one word (`darkoak`). Each
Macaw's door style lacks one wood (cottage has no spruce, classic no oak, beach no jungle, paper
no birch, four-panel no dark oak, tropical no acacia). CSM has all eight finishes of every style.

**Why it is not a plain remap.** `RegistryEvent.MissingMappings` can remap an old block name to a
new block, but Forge's `processMissingEvent` hands the old numeric id to the new block only if that
block has no id in the world yet. A second old name onto the same block (both Macaw's plank and
plain window become one glazing window), or one onto a block the world already holds (Macaw's
metal door onto CSM's), only gets an alias. Its old id is left pointing at nothing, and every cell
of it would turn to air. So `MacawsMigrationHandler` does this instead:

1. **Blocks: ignored, and their ids recorded.** The handler (registered from `CsmBuilding.preInit`)
   IGNOREs each missing Macaw's block name. For a world read from disk, Forge then keeps every
   name still missing as a dummy block holding its old id (`GameData.injectSnapshot`,
   `markDummy`), and writes it back to `level.dat`. On later loads the name is a dummy from the
   start and the event does not fire again. So the old ids are in the block registry before any
   chunk is read. Each fixer resolves itself from there on the first chunk it is handed, so a
   chunk read before the world's load event (a chunk-loading mod's tickets, say) is converted
   too. The handler also records the ids in the world's own data (`data/csm_macaws.dat`) and adds
   that record when the overworld loads.
2. **Items: remapped by name.** An item is only ever looked up by name, so any number of old names
   can share one new item. Stacks in chests and inventories convert as they are read.
3. **Cells: a chunk data fixer.** `MacawsChunkFixer` is a `FixTypes.CHUNK` fixer, registered under
   its own key per mod (`csm_mcwdoors`, `csm_mcwwindows`, version 1). It rewrites each old cell's
   id and metadata as the chunk is first read. It works in both section layouts: the vanilla
   `Blocks`/`Add`/`Data` arrays, which it widens with `Add`/`Add2` when the new id needs them, and
   RoughlyEnoughIDs' `Palette` of `id << 4 | meta`. The id map is filled when the overworld loads
   (`WorldEvent.Load`) and cleared at `FMLServerAboutToStart` / `FMLServerStopped`.
   - **Doors** keep their facing, open, hinge and halves. Vanilla stores the lower half's facing
     turned a quarter (`facing.rotateY()`), so the fixer turns it back. The upper half's powered
     bit is dropped, because it would read as a fitted closer.
   - **Windows** turn their facing round: Macaw's faces the room, a glazing window faces the
     outside. They sit centred in the wall. The fixer adds the glazing window's tile entity, with
     its pattern and open state. A two-tall window also gets a grow flag (`gw`) and a scheduled
     tick, and on that tick it places its upper block in the air above.

**The "ran beside Macaw's" case is covered.** A fixer only runs on a chunk whose stamp for its key
is older than its version, and Forge stamps a chunk only for the fixers registered when it is
saved. Each fixer is registered only while its mod is absent. So a chunk saved while Macaw's was
still installed (even with this version of CSM beside it) carries no stamp and is converted when
the mod goes. A chunk converted once is stamped and never converted again.

**Limits.**
- The old windows' look (bars, plank frame) maps onto the nearest glazing pattern. It is not
  copied.
- A Macaw's window's open state carries over, but the CSM window opens as a casement.
- Removing only one of the two mods converts only that mod's blocks.
- Old Macaw's recipes are gone; the CSM blocks are priced by the Fabricator.

## Placing by command

Every door can be placed and set up with `/setblock` alone; none needs a GUI or a click. A door
is two blocks: put the **lower half first, then the upper half** in the cell above (with nothing
changing round them between, the lower half does not look for its upper half until a neighbour
changes). Facing is a horizontal index: **S 0, W 1, N 2, E 3**. Hinge left or right is as seen
from outside, looking in (facing north: left is west).

| Half | Bits | Meaning |
|---|---|---|
| Lower | 0-1 | facing: the way to the **inside** (the way a player faced, from outside, placing it) |
| Lower | 2 (4) | open |
| Upper | 3 (8) | always set: this is the upper half |
| Upper | 0 (1) | hinge on the right |
| Upper | 1 (2) | closer fitted (always read as set on a smoke barrier door) |
| Upper | 2 (4) | reversed: swings the other way from its kind's default (ignored by sliding doors) |

So a shut door facing north, hinged left: lower `2`, upper `8`; the same hinged right: upper `9`;
with a closer: upper `10` / `11`. A **pair** facing north: the west door hinged left (`8`), the
east door hinged right (`9`). A **1.5 pair**: the full leaf and the narrow leaf of the same finish
and leaf, the narrow one on the full leaf's latch side and hinged the other way (west full `8`,
east narrow `9`). Keypad locks are not state: link a keypad as usual, or leave them out.

| Block | Lower | Upper | Notes |
|---|---|---|---|
| `door_hosp_*` (full) | facing, open | hinge, closer, reversed | swings in by default |
| `door_hosp_*_narrow` | facing, open | hinge, reversed (closer ignored) | pairs with its full leaf |
| `door_smoke_metal_*` | facing, open | hinge, reversed (closer always on) | held open by redstone, shuts when it goes |
| `door_lead_lined` | facing, open | hinge, closer, reversed | plate on the outside face |
| `auto_door_slider_*` | facing, open | hinge = the side it slides to | opens on approach, redstone or a mat |
| `auto_door_sidelite_*` | facing | `8` (hinge ignored) | never moves |
| `auto_door_wide_slider_*`, `auto_door_tele_slider_*` | facing, open | hinge = the side the leaf slides to, the same on every cell of a leaf | the cell number is read from the neighbours |
| `auto_door_tall_*` | as its 2-tall kind | as its 2-tall kind | puts up its `auto_door_tall_top_*` (meta `0`) itself |
| `auto_door_mat` | `0` | -- | legacy; one block, on the floor beside the door |
| `door_wood_dark_oak`, `_lite`, `door_front_dark_oak` | facing, open | hinge, closer, reversed | swing in by default |
| `door_wood_dark_oak_fire` | facing, open | hinge, closer, reversed | swings out by default |
| `door_<style>_<finish>`, `door_metal_jail`/`_reinforced`/`_warning`/`_windowed` | facing, open | hinge, closer, reversed | swing in by default |
| `door_dutch_*`, `door_stall_*` | facing, open | hinge, **top open** (bit 4; closer ignored) | always swing in; upper `12` is a shut door with its top open |
| `door_saloon_*` | facing, open | hinge, reversed = the way it swings (closer ignored) | always centred; shuts itself |

No door has NBT to set: at rest no door has a tile entity (the custom door's settings are the
exception, in its own section).

### Cathedral doors by command

A cathedral door has no master to place and nothing to refill: **every cell of a leaf, head
included, takes one metadata value**, `facing + 4 * open + 8 * hinged right`, and works out the
rest from its neighbours. Fill the leaf's cells with `cathedral_door_<variant>`, the head's three
courses above with `cathedral_door_<variant>_arch`, in any order. Facing is the way to the
inside (the way a player faces, outside, placing it): **S 0, W 1, N 2, E 3**; left and right are
seen from outside, looking in.

| Facing | Left is | Leaf hinged left (shut / open) | Leaf hinged right (shut / open) |
|---|---|---|---|
| north | west (-x) | `2` / `6` | `10` / `14` |
| east | north (-z) | `3` / `7` | `11` / `15` |
| south | east (+x) | `0` / `4` | `8` / `12` |
| west | south (+z) | `1` / `5` | `9` / `13` |

A **pair** is a leaf hinged left with a leaf hinged right on its right, latch to latch. A
**2 x 4 arched pair facing north**, its lower west corner at (x, y, z), dark oak:

```
/fill x   y   z x+1 y+3 z csm:cathedral_door_dark_oak 2
/fill x   y+4 z x+1 y+6 z csm:cathedral_door_dark_oak_arch 2
/fill x+2 y   z x+3 y+3 z csm:cathedral_door_dark_oak 10
/fill x+2 y+4 z x+3 y+6 z csm:cathedral_door_dark_oak_arch 10
```

or cell by cell, the same thing: `/setblock` each of the 16 leaf cells (x..x+3, y..y+3) with
the leaf block and each of the 12 head cells (x..x+3, y+4..y+6) with the head block, `2` for the
west two columns and `10` for the east two. The west leaf's master is (x, y, z), the east
leaf's (x+3, y, z): that is where a keypad links, and where a lock is kept. Facing east, left
is north: the same pair in the wall at x, its north end at z, takes `3` in (x, z) and (x, z+1)
and `11` in (x, z+2) and (x, z+3). To open a placed leaf by command, set every one of its
cells (and its pair's) to the open value; a click or redstone does that for you. A single leaf
with a head is two columns and the head's lancet follows from it having no pair.

A **tympanum** cell's metadata is `facing + 4 * column`, column 0 to 3 from the left seen from
outside; course and pair are found from the neighbours. Over a square-headed pair facing north
at (x, y, z): `/setblock x+c y+k z csm:cathedral_tympanum_dark_oak <2 + 4c>` for c 0-3, k 0-2
(metadata 2, 6, 10, 14 by column). Over a single leaf, columns 0 and 1 only. The stone beside
an arch head or tympanum is not set: it is cast stone where a jamb either side of the arch is
`csm:stone_cast` (or its stairs, slab or fence) and ashlar otherwise, so set the jambs first or
after, in any order.
`panelling_carved_dark_oak` is a plain block, metadata 0.

**Replacing other doors in place.** Clear the old doors first (`/fill ... air` changes the whole
region before any neighbour is told, so nothing drops), or set each two-block door's **lower
half first**: setting an upper half first makes its lower half find itself alone, remove itself
and drop its item. Setting a cathedral cell to anything else takes the rest of its leaf away
(breaking any cell does), so swap a cathedral leaf for another variant by setting all its cells.

## Cost

A storefront door is two glass panes and a Sheet Metal, a hollow metal, fire or exit door two Sheet
Metal and a Fastener Kit, and a wood or residential door three planks. A cathedral door leaf (or
its arch head) is six planks and an iron ingot, or three Sheet Metal and two Fastener Kits in
bronze; a tympanum three planks (two Sheet Metal in bronze); carved panelling two planks. The Door Closer and the
Door Swing Tool are items, so they have crafting recipes (`recipes/door_closer.json`,
`recipes/door_swing_tool.json`, only while `csm_building` is loaded) instead of a Fabricator cost. The Door Workshop is four planks, two Fastener Kits and a Sheet Metal
(a bench with a vice), priced before the door rule catches its name. The style doors fall to the
same rules: the wood ones three planks, the four metal ones (every name says "Metal") two Sheet
Metal and a Fastener Kit.

## Traps

- **An item that acts on a block uses `onItemUseFirst`.** A right-click is offered to the block
  before the held item's `onItemUse`, and the door took it and opened; the closer item and the
  swing tool act in `onItemUseFirst`, which comes first.
- **`hasTileEntity` is asked with the stored state only**, and a chunk drops a tile entity its
  block says it has none of. A tile entity whose presence is itself the state (the swing) needs the
  block to say "yes" for every state and make none itself; making it is then someone else's job
  (here the block event), and so is taking it away (here its own tick).
- **"Hollow Metal Door" is a coloured metal set** to a cost rule on the word "metal", which comes
  first in the Building Materials rules. Doors are priced before it, and the garage door fittings
  and keypad, whose names also say "door", are kept out of the door rule.
- **`renderModelBrightnessColor` throws away a baked model's face shading.** It overwrites every
  vertex colour with the brightness it is given, so a model drawn that way in a renderer is lit
  evenly on every face. The swing renderer writes each quad itself and shades it by where it faces.
- **A closer on the pull face cannot work here** (see the closer's arm): the open leaf lies along
  the jamb inside the wall, and the pull face ends against the jamb block.
- **The translucent pass writes no depth.** `EntityRenderer` draws it under `depthMask(false)`, in
  the order of a per-face distance sort that is redone only as the camera moves. That is right for
  glass and wrong for anything solid: solid parts in that pass are drawn in whatever order the sort
  left them, so a nearer box can be painted over by a farther face. Anything solid on a glazed
  block belongs in the cutout pass.
- **A self-closing door's time runs from its latest opening.** A scheduled tick cannot be moved or
  cancelled, and a second schedule for the same block is dropped while the first is pending, so
  the closer's (and a custom door's auto-close) tick reads a deadline each hand-opening pushes back
  (`armClose` / `closeDue` in `BlockBuildingDoor`) and waits on if it has come early. Before that, a
  door shut by hand and opened again inside its time slammed on the first opening's tick (#234).
- **A cell that finds its leaf from its neighbours cannot do so once it is gone.** `breakBlock`
  is called after the world already holds what replaced the cell, so a cathedral cell works out
  its leaf from the cells still there and its own old state (`was`), not from the world.
- **A JSON element's -16..32 limit binds the open pose, not the shut one.** A cathedral latch
  column turns a block away from its cell; anything on its inside face would have passed -16.
- **An entity collides with nothing diagonal to the cells it is in.** `World.getCollisionBoxes`
  looks one cell past the entity's box each way but leaves out the corners of that ring, so a
  box that reaches into the cell diagonal to its own block is never asked. A cathedral leaf's
  latch half was walked through until the hinge column's box took it in.
- **The look ray asks only the cells it crosses.** A box that reaches into a cell of air is never
  hit by a ray that crosses only that cell: an open cathedral leaf's far half was clicked through,
  and a held block was placed on the wall behind it (`DoorClickThrough` gives such a click to the
  door).
- **A door takes a click before the held item does.** The arch head and tympanum are placed by
  clicking the top of a leaf, which opened the door instead (sneaking placed a head but made a
  tympanum two wide); the leaf passes a click on its top to those two items.
- **1.12's long array tag cannot be read back** (no getter), so `DoorLocks` stores positions as
  pairs of ints.
- **A redraw from a block change reaches one cell.** Anything drawn from neighbours two cells away
  (a centred pair's other leaf, the pane joining it) needs its own redraw: the door sends
  `EVENT_REDRAW`. A client never hears `neighborChanged`, and resending an unchanged state
  redraws nothing (the chunk drops a set of the same state).
- **A door's box is not always where the door is drawn.** A swing's box jumps to where the swing
  ends as it starts, so a second click during the 8 ticks goes through the doorway; a sliding or
  splitting custom door leaves its cell clear once open. Such a click landed on the floor beyond
  and placed the held block (#244). `DoorClickThrough` (both sides) denies the held item's use
  when the look ray crosses a door's cell on the way to its target. The target still gets its
  own click, the cells the player stands in are left out, and sneaking still places.

## Custom doors

`BlockCustomDoor` (`custom_door`) is a door made of any three blocks -- a frame, an upper and a lower
material -- with its own movement, sound, speed, auto-close, redstone mode and proximity sensor, all
in `CustomDoorSettings`. They are made in the **Door Workshop** (below); the plain custom door in the
tab (oak) is what the Fabricator makes.
Modelled on another mod's door factory, which the user asked for; implemented from scratch and
built to be **free at rest**, where that one draws every custom door every frame.

- **Settings** live in a data-only `TileEntityCustomDoor` on the lower half. No renderer is
  registered for it, so it costs nothing a frame: a chunk lists only tile entities with one.
- **Drawn baked.** `CustomDoorBakedModel` reads the settings through the block's extended state and
  faces the leaf from `CustomDoorGeometry` (a frame of stiles and rails round a set-in panel) with
  each material's sprite -- its model's north face, so a log shows its bark, in the block's default
  colour if it is one drawn in a biome's, as leaves are. Quads are cached per
  combination (settings, half, facing, hinge, open, paired, render pass): a street of identical
  doors bakes once. Each material draws in the pass its own block draws in, so glass is translucent.
  Materials are any plain-model block with no tile entity (`CustomDoorMaterials`).
- **Moving doors** are drawn by `CustomDoorRenderer` from `RenderWorldLastEvent`, only the doors in
  `CustomDoorMotion` (put there by a block event the server sends when a door moves), from the same
  cached quads under the movement's transform; the baked model draws nothing for a door while it is
  there. Not a TESR, which would be visited for every door every frame.
- **Movements.** Swing (as the fixed doors: the leaf on the outside face, turned about the hinge
  pivot); Slide (toward the hinge, into the wall -- a pair parts in the middle); Slide Together (a
  pair both to the left, the second stacked behind); Slide Up; Split (upper up, lower down). A door
  that slides, lifts or splits stands in the **middle of the wall's thickness**, as a glass pane does
  (the user's suggestion): it travels along the middle of the wall and ends wholly inside the block
  it slides into. It stops half a pixel short of a whole block, so its edge shows in the jamb like a
  pocket door's rather than lying in the jamb's plane, where the two faces would fight.
- An open door that has slid away is walked through freely; a strip at the jamb it went into can be
  clicked to shut it.
- **Redstone modes:** normal, redstone only, hand only, and redstone lock (a signal shuts and locks
  it). Auto-close is a number of ticks. The closer item does not fit a custom door.
- **Proximity sensor.** A door with the sensor on looks every 5 ticks through its own scheduled
  block tick, which re-schedules itself -- no ticking tile entity, and a door without a sensor
  schedules nothing. It is armed when the door is placed, when its settings change (the workshop,
  or `/blockdata`) and when its chunk loads; a pending tick is saved with the chunk anyway. It sees
  players only (a sensor that opened for mobs would let them in), 2.5 blocks out either side of
  the opening, two blocks high; a pair watches both its openings, or one leaf would shut the pair
  on someone in the other. It shuts once nobody has been there for the auto-close time, or a
  second if that is off, unless redstone is holding it open; a redstone lock stops it opening.
- **Automatic doors say so (#352).** A sensor door wears an "AUTOMATIC / CAUTION / DOOR" decal at
  eye height on both faces of its upper panel (`CustomDoorGeometry.Part.STICKER`, baked only when
  the sensor is on). The texture is `auto_door_sticker`, from `gen_doors.auto_door_sticker`,
  stitched by `CustomDoorRenderer.Events` (the custom doors bake it themselves; the sliders'
  JSON models below name it too).
  - Every automatic sliding door (`auto_door_slider_<finish>`, frameless included) wears it too,
    on both faces of its moving panel's upper glass: one element in the generated upper models
    (`gen_doors._slider_sticker`), its two broad faces standing `model_depth.GAP` (0.2 px) off the
    glass with full UVs written out, so it moves with the panel in the `_open` models. The
    sidelites carry none, and nor do the wide and telescoping sliders yet. The slider is glass
    fronted, and the sticker's texture is not named as glass, so `CsmGlassLayerModel` draws it by
    alpha test in the cutout pass, in front of the glass; the texture is therefore all opaque or
    clear pixels (`CsmGlassLayerTest`).
  - A tall slider wears it on its middle block, at the same height. Its top block draws the
    `auto_door_slider_<finish>_upper_bare_*` models, the upper half without the decal.
  - A click on an open sensor door does nothing but an action-bar line saying it is automatic
    (`clickOnlyOpens`); a click still opens a shut one. Automatic sliding doors behave the same
    way.
  - Before this, players took an automatic door for a manual one, clicked it as the sensor opened
    it, and shut it in their own faces. That read as the door being out of step with the server.
- **Keypad locks** work as on the fixed doors (a custom door is a `BlockBuildingDoor`): link a
  keypad by sneak-clicking it and then the door, and the door is locked in `DoorLocks` from the
  outside. With a sensor, a locked door opens only for someone on the inside -- free to leave,
  the code to come in, as an access-controlled automatic door -- but once open **anyone** in the
  zone holds it open, so it does not shut on the person who has just keyed it open.

### The Door Workshop

`BlockDoorWorkshop` (`door_workshop`, a bench block) opens `GuiDoorWorkshop` (GUI id 27, the one
screen in the module with a server-side container). Its `TileEntityDoorWorkshop` holds five slots
(frame, upper, lower, edit, output), the **design** on the screen, and up to twelve **saved
designs**; it is never ticked or drawn.

- **The design is a whole door**: three materials and the behaviour. A block put in a material slot
  becomes the design's material and stays so when taken out, so an empty slot shows the block the
  next door still needs, faded (a ghost). What Make builds is the slot's block, or the design's
  where the slot is empty. In survival every slot must hold its block and one of each is used up; a
  player in creative uses nothing and may make from the ghosts. Shift-click Make for a stack.
- **Set** gives the doors in the edit slot the screen's behaviour and keeps their materials;
  **Copy** takes the whole design from the door in the edit slot. A placed door's design comes back
  the same way: pick block in creative, or break it (the drop keeps its settings).
- **Saved designs** are named on the workshop and shared by whoever uses it; Save replaces a design
  of the same name.
- **The preview** is the door as Make would build it, turning slowly, shut a second, opening at its
  own speed, open a second, closing -- a pair for Slide Together and Split. It is drawn with
  `CustomDoorRenderer.drawDoor`, the same call and the same cached quads as a moving door in the
  world, so the two cannot disagree, and only while the screen is open. It is clipped to its
  window (scissor), so a sliding panel goes out of sight as into its pocket.
- **Nothing is trusted from the client.** `DoorWorkshopPacket` carries only the behaviour, an action,
  a design index and a name (cut to 24 printable characters); the handler checks reach and that the
  player's open container is this workshop's, takes materials from the slots, and asks the player's
  own game mode for creative.
- **The screen is 236 high** with 18-high buttons (`ShortButton` draws the texture's bottom edge
  rather than cutting it off), so it fits a 240-high window: a small window at GUI scale 2.


## Address plaques

House numbers for the doors above (GitHub #364): nine blocks in one class
(`buildingmaterials/plaques/BlockAddressPlaque`, constructed by registry name), in the Building
Materials tab after the carved panelling. Each block is a `PlaqueStyle`. The textures, blockstates,
models and `PlaqueSheet.java` come from `dev-env-utils/scripts/gen_address_plaques.py`
(`--check` fails on drift, `--fragments` prints the lang and tab lines).

| Block | Registry name | Plate | Default font, numerals |
|---|---|---|---|
| Address Plaque (Brass) | `address_plaque_brass` | 0.5 px, screwed at the corners | classic, black infill |
| Address Plaque (Cast Iron) | `address_plaque_cast_iron` | 0.75 px, gold rim | classic, raised gold |
| Address Plaque (White Enamel) | `address_plaque_enamel` | 0.5 px, blue border (NYC / Paris) | didone, blue |
| Address Tablet (Carved Stone) | `address_plaque_stone` | 2 px limestone | classic, incised slate |
| Address Plaque (Painted Wood) | `address_plaque_wood` | 1 px green board, routed edge | classic, cream |
| Address Plaque (Brushed Steel) | `address_plaque_steel` | 0.5 px | modern, black numerals standing 1.5 px off it |
| House Numerals (Stand-Off) | `address_numerals` | none | classic, brass numerals 1.5 px off the wall |
| Transom Numbers (Gold Leaf) | `address_transom_decal` | none | didone, gold leaf with a dark outline, on glass |
| Illuminated Address Box | `address_lamp_box` | 3 px housing, lens | modern, black on the lens; lit gives light 10 |

**4 states a block, 36 in all.** The only property is the facing, the way to the wall
(S 0, W 1, N 2, E 3 in metadata), as the room plate and the wall finishes. Clicking the side of a
block hangs the plaque on that block; clicking a floor or ceiling hangs it on the wall the player
faces. Nothing checks for a wall or pops off, so `/setblock x y z csm:address_plaque_brass 2`
is exactly what a hand placement facing that way makes. Everything else (the number, the street
line, the font, sizes, layout, colour, offsets, the lamp box's light) is the tile entity's, so
none of it adds a state or a model location.

**Vertical stack, size and fonts are settings, not blocks.** Every block lays out flat or as a
vertical stack for a narrow pier, on a small, medium (14 x 7 px, about 1 x 1/2 block) or large
plate, in any of the four fonts: `classic` (Libre Baskerville Bold), `didone` (Abril Fatface),
`modern` (Poppins SemiBold), all SIL Open Font License faces rendered by the generator as
`gen_ads.py` does, and `narrow` (the mod's own Mica Open Highway Series C) for five digits on a
small plate. A block per combination would have been 9 x 2 x 3 x 4 blocks.

### Drawing

Baked, never rendered, like the room plates and the wayfinding panels. The blockstate's world
model is empty (particle and the two sheets only); `PlaqueBakedModel` (a `CsmBakedModelWrappers`
wrapper on every `BlockAddressPlaque` variant except `inventory`) adds:

- **the plate**: its front as a nine-slice of the style's 64 px tile on
  `textures/blocks/plaques/address_plaque_bodies.png` (corners fixed, the border band
  `PlaqueStyle.border` px whatever the plate's size), its four sides in the style's edge colour;
- **the numerals and street line**, laid out by `PlaqueLayout` (client-free, tested): each glyph a
  window on `address_plaque_glyphs.png` (1024 x 1024, white on clear, capitals 52 px, every font's
  digits, letters, space and `. , - ' / & #`) tinted in its vertices, drawn as the style draws
  them: flat; raised (a darker copy under it); incised (a light edge under the dark letter);
  stand-off (three copies 0.2 px apart, a numeral 0.4 px thick, the front 1.5 px out); or gold leaf (a dark outline of
  four offset copies, and the gilding's back drawn facing the glass, so it reads mirrored from
  inside as real gold leaf does).

Layers stand at least 0.2 px apart (`PlaqueLayout.LIFT`, the `model_depth.py` gap). The number
alone fills 0.95 of the plate's height inside its border, or 0.62 over a 0.3 street line, measured
on the glyphs' own extent (a font's digits often stand taller than its capitals, and a street line
has descenders); each line shrinks to fit across and the whole is scaled by the size setting (0.5
to 1). A vertical stack sets the number's characters one under another, 0.2 of a capital apart,
and leaves the street line out. On a medium plate two or three digits stand about 4 px (a quarter
of a block) tall and five about 3.1 px (3.75 in the narrow font); `AddressPlaqueTest` holds
every style, size, font and layout with two to five digits, with and without a street line, to
numerals at least 1.5 px tall and inside the plate.

**Cost.** Quads are cached by style, facing and plaque (`PlaqueBakedModel.CACHE`, 2,048), so a
terrace of identical plaques bakes once. A plaque is 13 (plate) plus one quad a glyph a layer: a
brass "123" is 16 quads, a stand-off "12345" 15, a stone tablet with a street line about 47. They
sit in the chunk mesh, so nothing runs per frame and nothing ticks; an edit rebuilds the plaque's
chunk section once (`TileEntityAddressPlaque.getBakedModelKey` is the plaque's hash, so a sync
that changes nothing rebuilds nothing). Atlas: the two sheets and nine icons, about 1.1 Mpx padded (`atlas_budget.py`).
Every sprite is square, the icons' art in their top half: 1.12 refuses a non-square atlas sprite
that is not an animation, and the plate tiles have a 4 px gutter of their own edges so the mip
levels do not bleed one tile into the next.

**The lamp box** swaps its lens tile (lit or not) and draws the lit lens and its numerals
unshaded; `address_plaque_bodies_e.png` holds only the lit lens: OptiFine draws it
emissive, and without OptiFine Core's `CsmEmissiveOverlay` does (`PERFORMANCE_AND_SECURITY.md` §
Emissive companions without OptiFine). A lit box gives light 10 (`PlaqueStyle.LAMP_LIGHT`);
`getLightValue` reads the tile
entity through the chunk with `CHECK` (never creating one while light spreads), and switching it
relights the block on both sides.

### Shape and placement

The hitbox is the plate, or the numerals' bounds, from the same `PlaqueLayout` the model draws,
and at most 3 px deep (the lamp box); there is no collision box and no solid face. So a plaque fits
beside a door, under a stoop hood, on a pier or a door frame, at any height, without a block of
depth. Inside its block it can be moved up to 8 px across and up (`dx`, `dy`), never out of the
block, to sit by a door's edge or at eye level.

The **transom decal** is not glass itself, so it stays in the cutout pass and works on every kind
of glass. Placed in the cell in front of a transom, it lies 0.3 px off the glass's face; `dz`
pushes it into the block behind, so 7 reaches a pane centred in its block (a full glass block
needs 0); a negative `dz` brings it forward into its own block. Its hitbox stays in its own
block, a sliver on the face it passed through. Putting the decal on from inside the building
(a stoop hood in the way outside) would need the facing set by command, with the wall on the room
side, and a `dz` near -23 for a centred pane; that is untested.

### Editing and NBT

An empty-handed click opens `AddressPlaqueGui` (GUI id 47, `BuildingGuiProvider`): the number and
street fields, then font, text size, plate, layout, numeral colour, move across and up, and on the
decal its depth and on the lamp box its light. A click steps a setting, Shift-click steps it back,
and every change is sent at once (`AddressPlaquePacket`, the Building channel's fourth packet):
the server checks reach and edit rights and reads the NBT exactly as a `/blockdata`.

The NBT is at the top of the tile entity (`AddressPlaque`); every key is optional:

| Key | Type | Meaning |
|---|---|---|
| `num` | string | the house number, up to 8 characters (default `123`); a number (`num:12`) reads as its digits |
| `st` | string | the street line, up to 32 characters; empty for none |
| `font` | string | `classic`, `didone`, `modern`, `narrow`; absent for the style's |
| `size` | float | text size, 0.5 to 1 (default 1) |
| `plate` | string | `s`, `m` (default), `l` |
| `lay` | string | `h` (default) or `v`, a vertical stack |
| `ink` | string | `default`, `black`, `white`, `gold`, `brass`, `bronze`, `blue`, `steel`, `red`, `green`, `slate` |
| `dx`, `dy` | byte | px across and up, -8 to 8 |
| `dz` | byte | the decal only: px behind its block's back face, -24 to 16 |
| `lit` | byte | the lamp box only: 1 (default) or 0 |

Characters outside the font are dropped, numbers clamped, unknown ids read as the default, and
only keys off their default are written (always `num`). For example:

```
/setblock ~ ~1 ~ csm:address_plaque_enamel 2 replace {num:"245",st:"W 86th St"}
/blockdata ~ ~1 ~ {num:"12",lay:"v",plate:"s"}
```

### Checked in game

In the dev client, in "Address Plaques 364" (`build_address_plaques_demo.py --create`): three
brownstones with stoops, CSM front doors, gold-leaf numbers on the transom pane (`dz` 7) under the
hood, a plate and a lit box beside each door, a stack on a pier, and a gallery of every style
with 2 to 5 digits, flat and stacked. Every sprite loads (no missing texture), all four facings
read the right way round with the hitbox on the wall, an editor edit and the same `/blockdata`
draw the same plaque, a `/setblock` with metadata and NBT equals a hand placement, the lit box
gives light 10 at night, and the numbers read at 3 and 10 blocks. The stand-off numerals were
thinned to 0.4 px after this check showed thicker ones smearing a small street line.

### Traps

- **The facing is the way to the wall**, not the way the plaque faces (the wayfinding panels' is
  the other way round). Metadata 2 (north) hangs a plaque on the block to its north, read from
  the south.
- **Never edit `PlaqueSheet.java` or the sheets by hand**: they and `PlaqueStyle`'s tiles, depths
  and defaults are shared with the generator.
- **The OFL fonts are fetched on first use** into the gitignored `_font_cache/`, so a fresh clone's
  `--check` needs the network once.
