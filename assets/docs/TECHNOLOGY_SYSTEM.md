# The Technology Module: Computers, Racks and Networking

CSM: Technology (`csm_technology`, tree `modules/technology`, Java package `technology`) is the
optional module for the electronics in a city's buildings. Before the 2026-10 expansion it was
one tab of AV gear, phones, set-top boxes, the iMac family, a few access points and the school
time and PA set (SCHOOL_TIME_AND_PA.md). The expansion added the two things a modern office or a
data centre could not be furnished without: **computers and their peripherals**, and **network
and IT gear**, from a desk switch to a room of 42U racks and the radios on the roof. It added 90
blocks and 19 items in two new tabs, all Core only.

Every block here is decorative or nearly so. The module's rule for this expansion was the
Healthcare module's: **baked models, animated textures, click states; nothing ticks, nothing
links, and no renderer.** A rack full of servers costs what an empty one costs to draw (measured,
below).

## Three tabs

| Tab | Id | Order | Holds |
|---|---|---|---|
| **CSM: Technology** | `tabtechnology` | 8 | What was there before: TVs, speakers, the iMac family, set-top boxes, phones, the three older access points (`waptpl225`, `wapac`, `wapn`), the NEMA enclosure, the ONT, the school time and PA set (`technology.school`) and the handheld radios (`technology.radio`) |
| **CSM: Technology - Computers & Peripherals** | `tabtechcomputers` | 31 | Gaming rigs and desktops, monitors, keyboards, mice and pads, desk extras, consoles (51 blocks); console controllers and a VR headset as items (5) |
| **CSM: Technology - Networking & IT** | `tabtechnetworking` | 32 | Micafi desktop switches, gateway, Control Hub, the Corvane modem, PoE injector, wall jacks, floor box, cable trays empty and full; Micafi access points and outdoor radios; the 42U racks, the pre-filled racks and the 12U wall cabinet (40 blocks); the fourteen rack-mount units as items (14) |

The new tabs were given the next free orders, so nothing that existed moved. The computing tab
is not called "Gaming": Furnishings already has a tab of that name, for its arcade cabinets.

Creative order inside a tab is registration order (`gen_*.py --fragments`): the generators
group their catalogue by registry prefix before writing the tab lines (`_GROUPS` at the end of
`gen_technology_computers.py`).

## No overlap with other modules

Furnishings' Commercial & Office tab already has an office desktop, a tower, a silver laptop, a
retro beige computer and gaming chairs; Utilities has the telecom pieces (small cell, monopole,
ice bridge, fibre cabinet). Nothing here re-skins either: a new piece had to be different kit.
Pole-mounted radios fit Roads' poles through Core's `ICsmPoleFitted` / `CsmPoleFit` (as
`nema_enclosure` does), so the module still depends on Core only.

## Micafi, and the brand rule

Every brand is invented. The networking brand is **Micafi**, a member of the house Mica family
with Micaplex (the school clocks) and Micarolla (the ONT), with its own pixel mark
(`gen_technology_common.micafi_mark`): never a real maker's name, logo or livery, and never a
look-alike of one (no U with dots, no "UniFi"). Its products have their own names too: the Beam
building bridge, the Station CPE, the Sector antenna, the Link 60, the Control Hub, the Cloud
Gateway. The consoles are the Orbix, the Vertex, the Pocketeer handheld and an unnamed retro
16-bit console; the cable modem is a Corvane. A new product gets an invented name the same way.

## Desk devices sit at the bottom of their block

Every computer, monitor and peripheral is modelled standing at the bottom of its block, as the
iMac and the Mac keyboard already were (decision D8). There is no per-surface model
(Furnishings' countertop appliances have one model per surface they can rest on; these do not),
which also halves the model count. On a plain full block, or another mod's desk, a device
stands on its top.

On a Furnishings surface lower than a full block a device drops onto it, at the height
Furnishings' own desk pieces use (#396, which revised D8 at the user's choice, 2026-12-06): an
office desk, table or teacher's desk (12 px), a countertop, and a reception desk past its
transaction counter onto the receptionist's work surface, where a front desk keeps its computer
and phone. Before this, a device on an office desk floated 4 px above it. It is drawn down with
no model or state of its own: the desk devices, the screens, the powered computers and the
radios implement Core's `ICsmSurfaceRested`, whose `getOffset` (and bounding box) asks Core's
`CsmSurfaceRest`, and Furnishings registers there what each of its surfaces' drop is
(`SurfaceRest.under`). Technology never names Furnishings.

Desk devices are `BlockDeskDeviceFactory` instances (a registry name and a box; they turn to the
placer and never stand on end), so the 43 of them need no class each.

## Click-cycled states in metadata

A click changes what something shows, through the blockstate swapping one texture, so nothing
ticks and there is no tile entity:

| Class | Property | Values | Metadata | States |
|---|---|---|---|---|
| `BlockDeskScreenFactory` (8 monitors, the open laptop) | `screen` | desktop, game, code, idle | facing bits 0-1, screen bits 2-3 | 16 |
| `BlockMicafiCeilingAp` (3 ceiling APs) | `ring` | blue, white, off, adopting | up/down bit 0 (from the face clicked), ring bits 1-2 | 8 |
| `BlockMicafiDevice` (wall and in-wall AP, outdoor mesh AP: `ring`; Beam, Station, Sector, dishes, Link 60: `link`) | `ring` or `link` (`MicafiLight`) | link: green, blue, white, off | facing bits 0-1, light bits 2-3 | 16; x3 pole fit x2 diagonal for `PoleFitted`; x6 aim for `Aimed` |

Each screen is a 64 px animated texture (`screen_<w|uw|tall>_<kind>`, drawn at the screen's
aspect and squeezed square); `adopting` flashes white and blue by `.mcmeta`. The enums' ordinals
are saved in the metadata: **only ever append, and never past four values** (two bits). Sneak
clicking is left alone, so a sneaking player can place against the device; the one exception is
the wall-arm Beam's aim (below), and only with an empty hand.

## The rack

### The scale

A 42U rack is about two metres tall and a block is a metre, so a rack is **two blocks**: 2 px of
plinth, 42U on y 2..30 and 2 px of roof, which makes **a U exactly 2/3 px** (three U to two
pixels). The cell line at y 16 then falls exactly between U21 and U22, so no unit is cut by it
except a unit spanning that line, which each cell draws its own part of. A rack is about 600 mm
wide and drawn a block wide, so a unit's 19-inch face is 12 px across (x 2..14); at a true
aspect a 42U rack would have been three blocks tall. Every frame uses the same 2/3 px, so a unit
looks the same in any rack (`RackFrame`: cells, U, first U, the units' face depth).

### The blocks

- `BlockServerRack`: the open two-post frame and the cabinets with a perforated door or a glass
  door. Placed as one piece into its block and the one above, as a door is (the two-block split
  is copied from Furnishings' `BlockResidentialTall`), and broken as one piece from either; only
  the lower cell (`upper` false) drops the rack and holds the tile entity. Stored: facing (bits
  0-1) and `upper` (bit 2).
- **Rows join by actual state.** Cabinets side by side, facing the same way at the same height,
  draw their side panels only where the row ends (`panel_w`, `panel_e`, named in model space: the
  model's west is the viewer's right facing the door). A fillable cabinet and a pre-filled one
  join each other, so a pre-filled rack sits in a row of filled ones unseen. The open frame has
  no panels and no join state (8 states; a cabinet 32).
- `BlockNetworkCabinet`: the 12U wall-mount cabinet, one block, hung on the wall behind it, glass
  door. Its 12U is y 4..12 at the same 2/3 px a U, but it is only 400 mm deep, so it takes only
  the units no deeper than 6.2 px (`RackFrame.WALL_12U`): the switches, patch panel, firewall,
  gateway, PDU, cable manager and blanking plate. A deeper unit is refused with a message.

### Mounting and removing

Right-click a rack with a unit (`ItemRackUnit`, one factory class, an instance per
`RackUnitType`) to mount it in the highest free span that fits. Sneak-right-click with an empty
hand takes out the unit **at the height clicked** (`RackFrame.uAt(cell * 16 + hitY * 16)`), so
any unit can be taken out, not only the last; right-click with an empty hand reports how full
the rack is. Any cell takes the click. Breaking the rack drops what it holds. A pre-filled rack
ignores clicks.

### Storage: `TileEntityServerRack`

The lowest cell's tile entity holds `RackContents`: each unit and the U its top is at, in the
order mounted. It is **one short key, `u`: a byte array of `[unit ordinal, top U]` pairs**, read
unsigned, absent when empty; units are numbered from U1 at the bottom, as a real rack's are.
Reading drops a pair naming a unit this version does not know, a top outside 1..42 or a span
overlapping one read before it, and keeps the rest. A rack can be filled by command:

```
/setblock X Y Z csm:server_rack_42u_glass 0
/setblock X Y+1 Z csm:server_rack_42u_glass 4
/blockdata X Y Z {u:[B;5b,42b,4b,41b,0b,40b,1b,39b]}
```

(patch panel at U42, 48-port switch at U41, a 1U server at U40, a 2U server at U39..38.) A change
is sent once with a block update that rebuilds both cells' sections; the chunk data carries it to
a client that loads the rack later. `RackContents` is immutable, so it can key a cache.

### Drawing: baked, never a renderer

`AbstractBlockRack` hands the contents to the model as the unlisted property **`CONTENTS`**, which
adds no states, through `getExtendedState` (read from the lowest cell, so the upper cell draws its
half; an empty rack while the tile entity is not there yet). `RackBakedModel` adds the units'
quads to the frame's own, **baked into the chunk mesh**: nothing about a unit runs per frame.
The approach is the mile markers' (`MileMarkerBakedModel`):

- `RackModels` wraps every world variant of every fillable rack **through
  `CsmBakedModelWrappers`**, never by walking the model registry, so a pack running VintageFix's
  dynamic resources draws the units too. It is registered after Core's glass split
  (`CsmGlassLayerModel`), so it wraps that model.
- **Quads are cached by (frame, contents, facing, cell)**, so a room of racks filled alike bakes
  them once. The cache is dropped at every bake, when the sheet's sprite may have moved.
- **Glass and mesh doors are drawn in Core's glass layer** (`CsmGlassLayer`, the rack implements
  `ICsmGlassFronted`; `technology/rack/door_mesh` is in its texture list): the cabinet's
  translucent pass draws only its door, and the units, being opaque, are added in every pass but
  the translucent one.
- `RackUnitBoxes` builds each unit's boxes and leaves out faces nothing can see: the back of a
  unit inside a cabinet, a top or bottom against the next unit when that one is at least as deep,
  and the face a box would have at the cell line.

### The unit sheet

Every unit's face, and the solid colour of its sides, is **one animated 128 px texture**
(`rack/rack_units`, 8 frames, 3 ticks a frame): a band 6 texels a U per unit, top to bottom in
catalogue order, and four colour swatches along the bottom 8 rows. One sprite on the atlas for
every unit there is; the LEDs blink because the sheet does. The band rows are written into
`RackUnitType.java` by the generator, so the two cannot drift.

**The sheet is full.** Fourteen units fill rows 0..119, the swatches the last eight: **the next unit needs a
second sheet** (a sheet index on `RackUnitType`, and a second sprite kept on the atlas by
`RackModels`). `RackUnitType` ordinals are saved in every rack: **units are only ever appended.**

### Pre-filled racks (no tile entity)

For data centres built by the dozens of rows (decision D9) there are seven **pre-filled racks**:
six cabinets (compute, mixed, storage, network, GPU, sparse) and an open-frame network core.
They are `BlockServerRack` with `fillable` false: **no tile entity, no extended state**, plain
baked models whose units the generator writes from **the same unit boxes** as `RackUnitBoxes`.
`RackUnitBoxesTest` reads the generated models and fails the build if a pre-filled rack and the
same units mounted by hand would be drawn differently. They join rows like any cabinet.

### Measured

`csm_bench.py`-style, in the dev client (worlds "Rack Check" and "Rack Perf", 2026-10-21): a
room of 40 filled racks, the same room of 40 pre-filled racks and the room empty each measured
about **0.6 ms renderWork**, indistinguishable. A filled rack is chunk geometry like any other block, so the choice between
fillable and pre-filled is about placing time and tile entities, not frame time.

## Cable trays: `BlockCableTray`

A wire basket and a cable ladder. Stored: the run's axis (along the placer's look) and whether
it hangs at the top of its block on rods to the ceiling or lies at the bottom (on a rack, say),
picked as a slab's half is (the underside of a block, or a side clicked in its upper half,
hangs it): 2 bits. Actual state: `north`, `east`, `south`, `west`, which way the tray reaches out
of its middle (64 states). Every part is drawn once for one direction and turned by a multipart
blockstate: the middle, an arm to the block edge, and a side rail where it does not reach.

**The joining rule.** A tray reaches sideways to a tray beside it at the same height **whose own
run points at it**, which makes a tee, a corner or a crossing; two parallel runs side by side do
not mat together. Along its own axis it reaches to any tray at the same height, and at an open
end too (a run that stops), unless it also reaches sideways: then that end is closed with a
rail, so a corner does not reach two pixels past itself. Ladder rungs are 4 px apart across block
lines: each arm carries half a rung at the block face, which meets the next block's half.

The trays are cutout, not mipped: a mipped mesh of thin wires fades out at a distance. The
basket's mesh is two texels (a pixel) a wire, astride each line, so the sheet is the same
mirrored: an arm turned half round shows it mirrored, and one-texel wires jumped half a pixel at
every block joint (and broke up at a grazing angle). Its top rims are solid bars, not a top face
alone, so they read from the side. The
ladder's black powder coat would make its item icon a black shape on the dark hotbar, so the
inventory model alone uses a charcoal (`ladder_icon`).

**Full trays.** `cable_tray_basket_full` and `cable_tray_ladder_full` are the same class with a
bundle of cables in the middle and arms: mostly black and blue with a pair of yellow and a pair
of red, sixteen across between the rails (x 3 to 13), lying a hair clear of the basket's floor or
the ladder's rungs. **The cable order and each cable's shading read the same both ways**, and
nothing varies along the run: the south and side arms are the north arm turned, so a
turned arm shows the texture mirrored, and only a mirror-symmetric one meets the middle at every
seam (the first cut jogged at every block). The tie is not painted on (a stripe across the
cables read as cables knocked out of line): it is a hook and loop wrap, an element of its own
standing proud of the bundle on every side, once a block in the middle part. Because the bundle is in the middle and arm parts, it runs on along a run, turns
with it at a corner or a tee, and is cut off (`cables_end`) at a run's open end; the rail is the
empty tray's. Full and empty trays are both `BlockCableTray`, so they join each other and a run
can fill up towards its feed. The top's uv runs 16 across the 10 px bundle and the same 1.6 a
pixel along it, so the arms carry the middle's stripes on. Three 32 px cable textures and a 16 px wrap; 64 states each, as the empty trays.

### Hanger extensions (D12)

`cable_tray_hanger` (`BlockCableTrayHanger`) is a block of threaded rod, stacked under a ceiling
so a hung tray (one at the top of its block) can sit one or more blocks lower. One block serves
both trays: they carry their rods at the same places (x 7.75 to 8.25, z 2 to 2.5, turned per
side). It draws a rod, with a coupling nut at its foot where it meets the rod below, on each side
where the tray beneath it has a rail: it looks down through the stack to the first block that is
not a hanger and reads that tray's actual state, so a straight run gets two rods, a tee one, a
corner the outside two, and the rods run on unbroken into the tray's own, which reach the top of
the tray's block. A crossing has no rails, and with no hung tray beneath the hanger uses its own
stored axis (the placer's look, or the tray's or hanger's below when placed on one): rods on the
two sides across it. Stored: the axis, one bit; 32 states; no tile entity, nothing ticks, no
collision (a selection box only). Its last English word, "Hanger", prices it as mounting hardware
(sheet metal and a fastener kit), which is what it is.

## Pole fitting

The seven outdoor radios (`BlockMicafiDevice.PoleFitted`: outdoor mesh AP, Beam on a pole
clamp, Station, Sector, both dishes, Link 60) have a clamp whose saddles reach 2 px into the
block behind, to a large pole's skin. `gen_pole_fit_models.fitted(model, delta)` writes the thin
and pedestal copies with those saddles moved back to each pole's skin, and the blockstate gains a
`polefit` variant picked in Java from the pole behind (`CsmPoleFit`). On a wall the clamp is
inside the wall. The wall-arm Beam (`micafi_beam_bridge`) is not pole-fitted.

## Eight ways round a pole (D10)

A pole device turns a full 45 degrees about the pole, so it points eight ways. The metadata was
already full (two bits of facing, two of light) and every placed device's metadata had to keep its
meaning, so **nothing more is stored**: the diagonal is in the *position*. A device pointing
north-east sits in the block diagonally north-east of the pole, stored facing **north** (the
cardinal 45 degrees anticlockwise of where it points). Its actual state reads `diagonal`: true
when nothing it could be mounted on is straight behind it (no pole, no full block) and a pole
stands at `pos - diagonalOf(facing)` (north-east for north, south-east for east, and so on). Each
stored facing has exactly one diagonal, so there is never a choice to make, and a device placed
before D10 (with a pole or a wall straight behind it) reads exactly as before. The pole fit is
resolved from the diagonal pole.

The blockstate cannot say "turn 45 degrees" with the vanilla `y` (90-degree steps), and the parts
are JSON elements already turned about z (the 16-gon dishes), which cannot take a second axis.
The road signs' answer is used: a Forge `transform` with a y rotation, proven by every eight-way
sign. `BlockMicafiDevice.PoleFitted` registers a state mapper that folds `diagonal` into the
facing the blockstate reads (`facing=northeast` and so on, `variantOf`), and the generator writes
four more facings, each `{"rotation": {"y": -compass}, "translation": ...}`: turned about the
block's middle, then moved so the model's pole axis (8, 24 in sixteenths, a block south) lands on
the diagonal pole (`diagonal_transform` in `gen_technology_wireless.py`). The **whole** model goes
round the pole's axis, clamp and saddles included, so each of the three fits still meets its
pole's skin; the device sits radially, inside its own block (the large dish no longer overhangs
it). 4 facings x 4 lights x 3 fits x 2 = 96 states; the mapper gives 96 model locations.

**Trap: a turned transform folds a JSON model's plain elements flat.** The first cut used the
ordinary models, and in game every diagonal device was wrecked: clamps and saddles as stepped
slabs square to the world, the face pictures folded into a cross, the cable a flat blue sheet,
holes where faces had collapsed. Not lighting: geometry. Vanilla's `FaceBakery.makeBakedQuad`
bakes each face, then, **only for an element with no `rotation`**, trusts it to be square to an
axis and rebuilds its four corners from their bounding box on the nearest axis (`applyFacing`).
A 90-degree `y` keeps that true; a 45-degree Forge transform (or the Beam head's 20-degree tilt)
does not, so every plain element's faces were squared back onto the axes. The 16-gon's turned
rectangles, which carry a rotation, came out right, which is why the discs half survived. A flat
road sign plate turned 45 degrees hides it (a face that is all one picture stays a plate).

The fix is a copy of each model in which every plain element carries a **zero turn**
(`"rotation": {"angle": 0, ...}`, a valid angle): an element with a rotation skips
`applyFacing`, so its quads are the truly turned faces, with the normals Forge fills from them.
The mapper also folds `diagonal` into the pole fit (`polefit=large_diagonal`, `thin_diagonal`,
`pedestal_diagonal`), whose variants draw `<model>_diagonal`, `<model>_thin_diagonal` and
`<model>_pedestal_diagonal` (`turnable` in the generator; the copies are otherwise identical, and
use the same textures and the same `led` key, so the atlas and the light swap are untouched). The
upright models keep no zero turns: without `applyFacing` a face turned by a 90-degree `y` keeps its
corners in turned order, which vanilla's own smooth lighting (used when Forge's light pipeline is
off, as under OptiFine) reads per corner. An OBJ copy was the other way, but bakes the same quads
and would have cost every face picture's UVs again; nothing in it is better here. Any JSON model
a transform turns off the axes needs the same treatment.

Placing: a block put against a face always lands straight out from it, so the diagonal block,
in the air beside a pole, could not be reached. `ItemBlockMicafiPoleDevice` handles a click on a
pole's side while looking from a diagonal that includes that side (from the south-east, clicking
the east or south face): the device goes into the diagonal block, if free, and
`getStateForPlacement` stores the facing (`aimFromYaw`, `storedFacing`). A click on a pole's side
from straight on now faces the device away from that side whatever the look. The selection box is
the north box carried round the pole the same way (`diagonalBox`), clamped to the block.

**Trap:** vanilla calls every face of every block solid unless told otherwise, and the devices
did not say: a device straight behind another (a cardinal one beside the diagonal block) counted
as "mounted on", and the diagonal never showed. `BlockMicafiDevice` now answers `UNDEFINED`, and
the test also wants a full block.

## The wall-arm Beam's aim (D11)

The Beam on its wall arm (`BlockMicafiDevice.Aimed`) keeps its wall facing; its head swivels on
the arm's ball joint. `MicafiAim`: centre, left, right (45 degrees, as the installer at the wall
looking out sees it), and each tipped down 20 degrees: six, cycled by sneak-clicking with an
empty hand (holding something, a sneak-click still places it); a plain click still cycles the
link light. Ordinals are saved: append only.

The metadata is full, so the aim lives on `TileEntityMicafiAim` (`a`, one byte; it does not tick,
has no renderer, and its `getBakedModelKey` is the aim, so only an aim change rebuilds the chunk),
read into the actual state. The model is split: the arm and wall plate are the block's model, the
head (disc, hub, and its cable as far as the swivel) a Forge **submodel** in the `aim` variants,
turned by a transform about the joint (`BEAM_PIVOT`, 8, 9.5, 8: the middle of the block across, so
yaw needs no translation; the tilt does). Two Forge facts make this work: a submodel's transform is
composed with the variant's `y` facing (`ModelStateComposition`), and the variant's textures (the
link light) are synced into its submodels. A rotation list is applied last to first, so
`[{"y": yaw}, {"x": tilt}]` tips the head, then swings it. 4 x 4 x 6 = 96 states. The five
aims off centre draw `micafi_beam_bridge_head_turned`, the head with the zero turns of D10's trap
(the centre aim keeps the plain head): without them the turned head baked as flat sheets too.

Only the Beam on its arm is aimed. The wall AP and the in-wall AP are flush on the wall, with no
swivel to turn on; the pole-fitted pieces on a wall have their clamp in the wall.

## Lit LEDs (`_e` companions)

The Micafi gear's LEDs glow: every networking, wireless and rack texture with a lit LED has an
emissive companion (`<name>_e`, Core's `emissive.properties`) holding only those pixels, drawn at
full brightness over the texture, by OptiFine or, without it, by Core's `CsmEmissiveOverlay` from
`emissive/csm_technology.txt` (`PERFORMANCE_AND_SECURITY.md` § Emissive companions without
OptiFine). `gen_technology_common.emissive` makes
them from the very drawing, at the end of the networking, wireless and rack generators, so they
cannot drift: a pixel is lit when it is within a few levels of an LED colour the generators draw
with (`LED_PALETTE`), or, on a face picture squeezed into its texture (which blends an LED with
what is round it), when it is bright and strongly coloured but not the Micafi mark's printed teal.
Near-white counts only on the white link swatch and the access points' white and adopting faces,
where the companion is the ring's band itself (`white_ring`), since a white ring on a white disc
cannot be told from it by colour. An animated texture's companion has the same frames and a copy
of its `.mcmeta`, so the glow blinks with the LED; a texture with nothing lit (an unlit ring, a
top with only the mark) gets none. Cables are left out (they come in yellow and red). Neither draw
path needs a tile entity or a per-frame cost.

## Round faces and `model_depth.py`

A round face (an AP's ring, a dish's radome, the Beam's disc) is a **square plane whose picture
is cut to the part's outline**, so a disc costs one quad. The prism behind it (octagons from
`lsc._octagon`, and since 2026-10-21 16-gons from `round_z` for the dishes and the Beam: eight
rectangles turned 0, 22.5, -22.5 and 45 degrees, each giving two of the sixteen sides) is drawn
**without its own end cap there**. That rule matters: with a cap coplanar with the picture,
`model_depth.py` separates the two and moves the cap over the picture, and the face reads as a
blank octagon. The picture is cut to the same n-gon as the prism (`ngon` in the wireless
generator), not a circle, so its edge meets the sides. Small discs (the APs) stay octagons.

## Fabricator words come from the English display name

`CsmFabricatorCosts` prices both new tabs by words (`techComputersCost`, `techNetworkingCost`,
mirrored in `audit_fabricator_costs.py`): a rig is a board, sheet metal and wiring; a screen adds
an LED module; peripherals are a board and a shell; a mouse pad or desk mat is cloth; a rack or
cabinet is steel and bolts, a pre-filled one ("Pre-Filled" in its name) the servers in it
besides; jacks, trays and patch hardware are passive metalwork; outdoor radio gear adds a
weatherproof housing. The words are read from the **English display name**
(`CsmBlockDisplayNames`, which lower-cases it and strips anything in parentheses), not the
registry name.

**The trap:** the mounting-hardware rule (`MOUNT_NOUNS`: mount, bracket, plate, arm, cap, top,
base, ...) runs before any tab's rule, on the name's last word. A display name ending in one of
those words is priced as a bracket. The names were written so that their last word is the thing
itself: the wall jacks are "Network Wall Jack (1 Port)", not "... Wall Plate"; the dual monitor is
"Dual 24" Monitors on a Desk Stand", not "... on an Arm"; a qualifier goes in parentheses, where it
is ignored. Keep to that when naming a new piece.

## Handheld radios (`technology.radio`)

Five walkie-talkies of four invented makes, in the main Technology tab: the **Bowfeng BF-5**
(the cheap black dual-band handheld), the **Harrow Unison XG-100** (a grey-railed public-safety
portable with a colour screen), the **Micarolla TalkMate EM-1000** (the blister-pack consumer
radio) and the **Micarolla APEX 8000** in black and in high-visibility yellow-green (the rugged
police and fire portable). They are the module's one exception to "nothing links, no screen of
its own": each has a settings screen. **They work** (2026.12): push to talk with the
microphone, typed messages, Morse code, range and repeaters, and on two makes broadcast FM from
LDEncore's stations (see "On the air", below).

### An item first, a block second

A radio is a `BlockRadio` (facing only: 4 states, no setting is a block-state property) whose
item is `ItemBlockRadio`, handed to Core through `AbstractBlock.createItemBlock`. The item is
what a player mostly sees:

| Action | What happens |
|---|---|
| Right-click with a radio in hand (air or block) | Opens the radio's screen. `onItemUse` passes unless the holder sneaks, so the click falls through to `onItemRightClick` |
| Sneak and right-click a surface | Stands the radio up as a block, facing the placer |
| Right-click a standing radio | Opens the same screen for that block |
| Break or pick-block a standing radio | Gives the item back with its settings |

One radio to a slot (`maxStackSize` 1): two radios are two sets of settings. The block's
material is `Material.CIRCUITS`, not iron, so it comes away in the hand and drops; a
tool-requiring material would break without giving the radio back.

### Settings: one set of keys in the stack and in the tile entity

`RadioSettings` is the whole of a radio's state: `on`, `ch` (preset index), `vol` (0..10), `sq`
(0..9), `pc` (privacy code, 0 = none, up to 38), `scan`, `vfo` (on free frequency entry rather than a
preset), `fq` (the VFO's frequency in hertz; 0 means the make's default), `uid` (unit ID, at most 8 characters of
capitals, digits, space and dash; not `id`, which in a tile entity's compound is the tag vanilla
finds its class by). The same keys are written by `TileEntityRadio` and into the
stack's `BlockEntityTag`, which vanilla's `ItemBlock` copies into the tile entity on placement.
So setting a radio down needs no code at all, and picking it up is `BlockRadio.stackOf` writing
the tile entity's settings back (`getDrops`, with the `removedByPlayer`/`harvestBlock` delay so
the tile entity is still there, and `getPickBlock`). Every key is stored for every make, zero
where the make lacks the setting.

Nothing read from NBT or a packet is trusted. The `RadioSettings` constructor clamps every value
to the widest range any make has; `forModel(RadioModel)` then narrows it to one make (a preset
it has, no scan on a radio without scan). `RadioSettingsTest` covers both and the packet.

### Makes and presets: `RadioModel`, `RadioChannel`

`RadioModel` holds what differs between makes: brand and product words, the preset list, which
of privacy code, scan and unit ID the make has, and the colours its screen is drawn in.

| Make | Presets | Extras |
|---|---|---|
| Bowfeng BF-5 | 12 memories shown as frequencies (`MR 001`...), two of them receive-only weather | privacy code, scan |
| Harrow Unison XG-100 | 10 talkgroups (`DISPATCH`, `TAC 1`-`3`, `FIRE`, `FIREGROUND`, `EMS`, `PUBLIC WORKS`, `TRANSIT`, `EVENTS`) | scan, unit ID |
| Micarolla TalkMate EM-1000 | 22 numbered consumer channels | privacy code |
| Micarolla APEX 8000 | the same 10 talkgroups | scan, unit ID |

A `RadioChannel` is a name and a **frequency in hertz**, and the frequency is the channel's
identity: the two public-safety radios share one talkgroup list, and the BF-5's first three
memories are the EM-1000's channels 1 to 3. **When the radios are made to work, match on
`getFrequencyHz()` (and the privacy code), never on the preset index or name**, which differ
between makes. Presets may be appended to a make's list; inserting or reordering changes what a
saved index means.

### The screen and its packet

`RadioGui` draws the radio's own face in its make's colours: the display (dark when the radio is
off) with the product name, the unit ID, the preset's name at twice the size, its frequency, and
a status line (volume, squelch, privacy code, a blinking `SCAN`); under it keys for power,
channel, volume and squelch, then whichever of code, scan and the unit ID box the make has. The
keys change a local copy. One `RadioSettingsPacket` (the module's channel, appended after the
bell packets) goes to the server when the screen closes, and only if something changed.
`RadioSettingsHandler` applies it to the radio in the named hand, or to the standing radio at
the named position if the sender is within reach (`CsmPacketUtils.canPlayerReach`), narrowed to
that radio's make; a packet naming anything else changes nothing.

The GUI ids are 90 (held; the position's x is the hand's ordinal) and 91 (standing), served by
`TechnologyGuiProvider`. The held screen is opened on the client only; the standing one through
the mod's usual both-sides `openGui`.

### Models

`gen_technology_radios.py` writes everything. A radio's body is about 2.5 px wide in a 16 px
block, so the face is one 64 px picture squeezed to the face's shape (`Pic`) and the rest is
flat swatches; a body of two boxes (the BF-5's proud head, the EM-1000's waist) gives each box
its window of the same picture. The APEX 8000 is one set of boxes with two face pictures and two
body swatches. Models stand in the middle of the block on its floor, facing north, and the Java
box in each tab line is the model's own extent. The display transforms enlarge the model in the
hand, the inventory slot and an item frame.

### On the air (2026.12)

Everything that carries a transmission is in `technology.radio` and runs on the module's own
network channel (four packets appended after `RadioSettingsPacket`).

**What a radio is on.** `RadioTuning` reads a make and its settings: the frequency (a preset's,
or the VFO's), the label its display shows, whether it may transmit there (not a weather preset,
not broadcast FM, not outside the make's talk bands), and `hears(frequency, code)`. Matching is
on hertz, as `RadioChannel` always said: a BF-5's VFO on 462.5625 hears a TalkMate's channel 1.
A privacy code opens only to that code; a radio without one hears every code. A **scanning**
radio hears any of its presets, and its display names the one that came in (`labelFor`), so scan
finally does something. **Squelch** is a signal threshold: `0.07 x` the squelch step.

**Free frequency entry (VFO).** The BF-5 and the XG-100 (the user's choice, 2026-12-21: the
hobby radio and the front-panel-programmable multiband portable) have `RadioBand`s: broadcast FM
first (receive only, the odd tenths 87.9 to 107.9, LDEncore's own dial), then their talk bands at
12.5 kHz (BF-5 136-174 and 400-520 MHz; XG-100 136-174, 380-520 and 764-870). The screen gains a
MEM/VFO key and a frequency box; CH +/- steps the VFO, and on FM **seeks** to the next station
LDEncore reports as receivable. `forModel` snaps a stored frequency onto a band, and puts a radio
whose frequency is off the dial back on the make's default channel.

**Who carries what.** `RadioCarried` holds the rule both sides use: every radio switched on
anywhere in a player's inventory listens (two radios on two channels are both heard); the one
that **talks** is the main hand's, else the off hand's, else the first in the hotbar that may
transmit.

**Voice.** Push to talk (key `V`) opens the microphone only while the key is held (`RadioMic`:
Java Sound, the first of 8/16/48/44.1 kHz the device takes, brought down to 8 kHz and encoded
G.711 mu-law by `RadioVoiceCodec`, 400 bytes a 50 ms frame, so 8 KB/s a talker to each listener).
The client sends a frame a tick in `RadioVoiceUpPacket`. `RadioServer` decides which radio talks,
and when a transmission starts and every 10 ticks after works out its **audience**: each other
player's best receiving radio, and each standing radio (`RadioRegistry` lists loaded
`TileEntityRadio`s on both sides), whose signal (`RadioCoverage`) clears its squelch. A player
hears it on their own radio, or else from the nearest receiving radio within 16 blocks of them
(one another player carries, or one standing), so a radio on a desk or on a partner's belt is
heard by the people round it. Half duplex: a talking player's radios hear nothing, and a talker
never hears themselves. The server cuts a transmission at the time-out (config, 60 s), ends one
whose frames stop for 10 ticks, and drops bytes past twice the real rate. That budget, and the
5 ticks that must pass before a player's next transmission starts, are in a `TalkLimit` kept for
each player rather than in the transmission: a client decides when its transmissions end.

**Coverage and repeaters.** `RadioCoverage.signal` is pure arithmetic (tested): radio to radio,
1 at the radio falling straight to 0 at the pair's range (the mean of both makes' ranges, config:
TalkMate 250, BF-5 500, the two public-safety radios 1000). Through repeaters, when both radios
use them (every make but the licence-free TalkMate), it is the weaker of two legs: talker to the
repeater that hears it best, and the repeater that reaches the listener best back to them. **All
repeaters in a dimension are linked**, as a trunked system's sites are. The repeaters are Core's
`CsmRadioRepeaters` (per-dimension saved data, so a tower in unloaded chunks still works) and
`ICsmRadioRepeater`; Utilities' monopole antenna array and both small-cell blocks implement it
(UTILITIES_SYSTEM.md, Telecom), so Technology never names Utilities.

**Receiving.** `RadioAudioOut` is the radios' speaker: **one Java Sound line mixed on its own
thread, no OpenAL source taken** (the game, LDEncore's stations and vehicle mods share those), as
the TTS module's voice takes none. If no line opens (the chosen device, then the default), what
was playing is dropped and the next thing after 5 s, or after another device is chosen, tries
again. A transmission is a `StreamVoice`: two frames of jitter buffer,
a 300 Hz-3 kHz band-pass, hiss and 50 ms drop-outs as the signal fades past its last quarter, and
a short noise burst for the squelch tail. The client thread sets each voice's gain (radio volume
x Master x Voice/Speech x config, then distance squared over 16 blocks for a radio not one's own)
and stereo pan every tick. Two transmissions reaching one radio at once: the stronger is heard
(FM capture). The public-safety radios ask as the key goes
down (an empty voice frame); `RadioPermitPacket` answers, and they chirp the talk-permit tone, or
give a low one when no repeater and no radio on the channel is in range.

**Typed messages and Morse.** Key `B` opens `RadioMessageGui`: Enter sends, Tab (or the mode
button) switches between text and Morse. One message a second, 100 characters, formatting codes
stripped (`RadioServer.clean`). A text message shows on the radio display and, with the TTS
module, is read aloud on one's own radio (config `speakMessages`). A Morse message travels as its
text and **every receiver keys it itself** (`RadioMorse`: international code, 18 WPM, 700 Hz,
standard 1/3/1/3/7 timing), the display filling in each letter as its last element ends. The
**Morse key** (`N`) is a straight key: held, it transmits a 700 Hz tone in voice frames (so it
needs no microphone and is heard through the same path, hiss and all), keeps the transmission
open for 1.5 s between letters, plays sidetone to the sender, and reads their keying back to
them as letters (`RadioClient.MorseKeyer`, dots up to two units).

**The echo test.** `/csm radio echo` (`RadioCommand`, op) records an echoing player's
transmissions on the server (at most 30 s) and plays each back to their own radio, a frame a
tick, a second after they let go (stream id `-1 - entityId`, label `ECHO`), as an amateur parrot
repeater does; their messages come back to them too. It is how one client tests the whole voice
path, and how a player checks their microphone. On a radio that uses repeaters it comes back at
`RadioCoverage.repeaterSignal` where they stand, or not at all, with a message.
`/csm radio signal [x y z]` prints that signal for any place. `/csm radio repeaters` counts the dimension's
repeaters and lists the nearest five.

**The display.** `RadioHud`, right of the screen above the hotbar, while a radio is on: the
talking radio's make, label and frequency; TX with a timer (or "no microphone"); RX, the label,
the talker's unit ID and a four-bar meter; on FM the station's call sign with its signal and the
track; the last four messages for 20 s.

**Broadcast FM (LDEncore).** `RadioFm` reaches LDEncore's static facade
`dev.theatricalmod.theatrical.api.radio.PortableRadio` by reflection, only when mod `theatrical`
is loaded and its `apiVersion()` is 1 (agreed with the LDEncore session, 2026-12-21). Each client
tick CSM calls `tune(key, tenths, volume, x, y, z, atListener)` for every radio it can hear that
is on broadcast FM: its own (key `csm:inv:<slot>`, in the ear), another player's held radio
(`csm:ent:<id>:<slot>`) and standing radios (`csm:blk:<pos>`) within 16 blocks; `endTick`
releases the keys not tuned this tick, and LDEncore itself drops a key not refreshed for 20 ticks.
LDEncore owns the audio, the coverage (judged on its server at the given position, within 128
blocks of the player), and plays each station once from the nearest key. `nowPlaying` and
`signal` feed the display, `receivable` the seek. A call that throws turns the bridge off for the
session.

**Sound devices (LDIC, optional).** The radio captures and plays through Java Sound, not the
game's OpenAL, so it does not share the game's output device. Minecraft offers no device choice;
LDIC does (Music & Sounds screen), and `RadioDevices` asks it by reflection: when `ldic` is
loaded and `LdicApi.API_VERSION >= 4`, `LdicApi.audio()` returns the public interface
`AudioDevices`, whose `voiceCaptureMixer()` is read on every push to talk and
`voicePlaybackMixer()` whenever the output line opens, and `addListener` makes the output thread
reopen its line on a change (`gameOutputDevice()` is LDIC's too, unused here). A null mixer, a mixer that refuses the line, or no LDIC means the Java Sound default
(Windows' default recording and playback devices). LDIC lists only mixers that support the
radio's formats: mono 16-bit at 8, 16, 48 or 44.1 kHz in, stereo 16-bit at 16 kHz out. Names
agreed with the LDIC session, 2026-12-21; a rename on either side fails silently to the defaults.

**Config** (`config/csm_technology.cfg`, `RadioConfig`): server `voice`, `messages`,
`maxTransmitSeconds`, `range_<make>`; client `microphone`, `microphoneGain`,
`microphoneAutomaticGain` (`RadioAgc`: speech to about -16 dBFS RMS, up to +24 dB, gated below
-50 dBFS, peak-limited; a typical headset mic peaks near -24 dB without it), `volume`,
`speakMessages`, `showHud`.

### Left for later

- A desk charger or a multi-unit charging rack, a speaker microphone, a belt or vest slot.

## Intercoms (`technology.intercom`)

Two blocks (`intercom_wall_panel`, `intercom_desk_console`, both `BlockIntercom`), one linker, and
any `TileEntitySpeaker` as the loudspeaker. The player's side is `docs/guides/intercom.md`.

**The data.** `IntercomData` (settings, owner, up to 2,048 links with a zone each, within 1,024
blocks) is the tile entity's, and the *same object* is in the dimension's `IntercomNetwork` saved
data. So everything works with the intercom's chunk unloaded: music, two-way channels, pages in
progress, and linking. Nothing holds or loads a chunk. The two copies are saved apart, so a
`revision` goes up with each change and `IntercomNetwork.join` keeps the later one when the chunk
loads. Links are indexed by chunk: finding what a player is under reads at most nine short lists,
however large the building. Clients get the settings and a count per zone (`writeForClient`), never
the positions. `settle` shifts the links of a copied intercom by as much as it moved. The sizes come
from a real airport build: 860 blocks end to end, 1,000 to 1,800 speakers. `IntercomCommand` links a
box of them, one chunk at a time. Links live only here; a speaker knows nothing about its intercom. `IntercomServer`
drops intercoms whose block is gone every ten seconds, and links whose loaded chunk has shown no
speaker there for three minutes (a paste may place the intercom long before its speakers).

**An alarm's voice message silences it.** Core's `CsmVoiceAlarms` asks Life Safety, on the client,
whether a voice evacuation or storm channel is heard where the player is
(`FireAlarmSoundPacketHandler.isVoiceHeardAt`; horns do not count). While one is,
`IntercomClient` holds every zone at volume 0 and mutes pages, chimes and radio traffic from
intercom speakers. Desk and handheld radios are not muted.

**A page** is a `Page` in `IntercomServer`: voice, text, or an echo-test playback. Every half second
the listeners (players within 16 blocks of a loaded, linked speaker of the zones paged) are worked
out again, and each is sent `IntercomPagePacket.HEARD` with the speakers they are under when that
changes. That packet is also what holds the programme. Voice frames are the radios' (mu-law, 8 kHz,
`RadioMic`, `RadioAudioOut`) through `StreamVoice.wired()`: no hiss, drop-outs or squelch tail. The
talker is never sent their own voice, and is told whenever the server ends the page. The client plays a page once, from the nearest speaker it was told of, so
nothing depends on the speakers' or the intercom's chunks being loaded there.

**Typed pages** go through `CsmTts.say(text, voice, gain, finished)`: `gain` is read per audio buffer
(the voice fades as the listener walks away) and `finished` releases the programme after the last
word. The system narrator cannot say when it is done, so there the length is estimated.

**Programmes.** A zone plays nothing, broadcast FM or a two-way channel.

- *FM.* The server sends each player the FM zones they are under (`IntercomProgramPacket`, on
  change only). The client hands each to LDEncore every tick through
  `PortableRadio.tuneSpeakers(key, tenths, volume, rx, ry, rz, speakers, range)`: one key per zone,
  received at the intercom, heard from a point that glides between the speakers. **Volume 0 means
  hold**: the stream runs on silently, which is how a page gives way to the live point. LDEncore
  releases up to 2026.12.21 lack the method; `RadioFm` then falls back to `tune()` at the nearest speaker.
  `PortableRadio.apiVersion()` must stay 1: CSM 2026.12.22 turns FM off on any other number (later
  CSM accepts any version from 1 up).
- *Two-way.* `RadioServer.audience` asks `IntercomServer.radioListeners` for zones on the frequency.
  The signal is judged at the intercom with the XG-100's range, repeaters included. It arrives as
  an ordinary `STANDING` reception at the speaker; the player's own radio wins over it, and the
  client silences it while that speaker carries a page.

**Settings are sent as they are made**; there is no Save. The server applies them only from a
player in reach whom the lock lets in, and only the owner or an operator changes the lock itself.

## Generators

All six share `gen_technology_common.py` (the Life Safety catalogue pointed at the Technology
tree, the `Pic` face-picture class, the element helper `E`, shared swatches, the Micafi mark,
`model_depth.py` at the end of every write) and each has `--check` and `--fragments`:

| Script | Writes |
|---|---|
| `gen_technology_computers.py` | the Computers & Peripherals tab: models, the 256 px shelf-packed keyboard sheet (`BANDS`), the animated screens, the console sprites |
| `gen_technology_networking.py` | the desktop networking gear, wall jacks, floor box, both cable trays (empty and full) and the tray hanger |
| `gen_technology_rack.py` | the racks, the wall cabinet, the unit sheet and item models, the pre-filled racks' models, `RackUnitType.java` and `RackFrame.java`, the units' recipes (conditional on `csm_technology`) |
| `gen_technology_wireless.py` | the Micafi access points and outdoor radios, their light textures, pole fits, the diagonal facings' transforms and the Beam's aimed head |
| `gen_technology_school.py` | the school time and PA set (SCHOOL_TIME_AND_PA.md) |
| `gen_technology_radios.py` | the five handheld radios: face pictures, swatches, models, blockstates, names and tooltip strings |

`gen_pole_fit_models.py --check` covers the pole-fit copies too.

## Weight

Counted from the block classes: the Computers & Peripherals tab is 300 states (43 desk devices
at 4, 8 screens at 16); Networking & IT about 1,450 (12 desk devices at 4, 4 trays at 64, the
tray hanger at 32, 3 ceiling APs at 8, 2 wall devices at 16, the aimed Beam at 96, 7 pole-fitted
devices at 96, 8 cabinets at 32, 2 open frames at 8, the wall cabinet at 4). Phase 7 added no
textures. The `blocks/technology` textures are 1.46 Mpx of the block
atlas, which stood at 96.2% of 8192 x 4096 after the expansion (`atlas_budget.py`, 2026-10-21).

## The demo world

`dev-env-utils/scripts/build_technology_demo.py` builds it through the MCMCP orchestrator by
instance id (default `run-f2eb58`) in a flat creative world named "Technology Demo" (it refuses
any other), loaded in a dev client with every module: an office of twelve workstations on
full-block desks with the whole Computers tab and a gaming corner; a server room with two rows of
fillable cabinets filled through the `u` byte array, an open frame, two rows of pre-filled racks,
a basket and a ladder tray hung over the rows (a corner and a tee, full of cable towards their
feeds; the ladder a block lower on threaded rod hangers), ceiling APs; a network
closet with the wall cabinet, the desktop gear, the wall APs and jacks; and a roof of Roads poles
carrying every outdoor radio, aimed at a second building that carries the far Beam and Link 60,
with two more sector antennas turned 45 degrees either way round the sector's pole and a second
wall-arm Beam aimed left and down.
It checks both new tabs' registration lists against what it placed and puts the rest on signed
plinths (none, at the first run).

## Left out, and what the module could grow into

- **Linked networks** (PoE reachability, bridge pairs that show signal, an AP that knows its
  switch): rejected for now (D3). Everything is a look; a network is a link map in saved data,
  as nurse call is, if it is ever asked for.
- **Patch cables** between rack ports: expensive geometry for a look, revisit only with numbers.
- **Opening rack doors**: a door is part of the baked frame; an open pose would be a state on the
  cabinet (x2 states) and a second door model.
- **Glass and mesh door presets** for the pre-filled racks: they are all perforated-door
  cabinets; a glass-door copy of each preset is one more model each.
- **A gaming rig as a working computer**, like the iMac's notepad: not attempted.
- Growth: a second unit sheet (more units: tape library, blade chassis, KVM over IP), a raised
  floor tile with a perforated vent, a hot-aisle containment door and roof, overhead busway for
  the racks, a NOC video wall, a fibre patch frame.

Open items and checks still to do are in `agent_progress/UNFINISHED_ITEMS.md`, D.29.
