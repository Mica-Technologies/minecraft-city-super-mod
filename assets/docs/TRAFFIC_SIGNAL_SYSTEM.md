# Traffic Signal System

Deep-dive technical documentation for the traffic signal subsystem in the City Super Mod.

## Overview

The traffic signal system simulates realistic traffic signal control with configurable timing,
multiple operating modes, pedestrian signals with accessible pedestrian signal (APS) audio,
vehicle detection sensors, and signal overlaps. All traffic signal code lives in
`src/main/java/com/micatechnologies/minecraft/csm/trafficsignals/` with APS logic in the
`logic/` subdirectory. Decorative accessories are in `trafficaccessories/`.

## Architecture

```
  Redstone ───> BlockTrafficSignalController
                         │
                TileEntityTrafficSignalController
                         │
                TrafficSignalControllerTicker (phase transitions)
                         │
          ┌──────────────┼──────────────────────────┐
          │              │                          │
    ┌─────┴─────┐  ┌────┴─────┐             ┌─────┴──────┐
    │  Circuits  │  │  Phases  │             │  Overlaps  │
    │  (1..n)   │  │  (cached)│             │            │
    └─────┬─────┘  └──────────┘             └────────────┘
          │
    ┌─────┴──────────────────────────────────────┐
    │           Linked Devices Per Circuit        │
    │                                             │
    │  Vehicle Signals    Pedestrian Signals       │
    │  ├─ Through         ├─ Walk/Don't Walk      │
    │  ├─ Left Arrow      ├─ Beacon               │
    │  ├─ Right Arrow     ├─ Crosswalk Buttons    │
    │  ├─ Protected Left  └─ APS (audio)          │
    │  └─ Flashing Arrows                         │
    │                                             │
    │  Sensors                                    │
    │  └─ Vehicle detection (scan regions)        │
    └─────────────────────────────────────────────┘
```

## Key Classes

### Controller

- **`BlockTrafficSignalController`** -- The block class. Responds to redstone power, handles
  player interaction (plain click by an op or creative player = open the controller GUI,
  sneak-click = switch to the next mode and report it, or the fault that blocked it). Implements
  `ICsmTileEntityProvider`.
- **`TileEntityTrafficSignalController`** -- Server-side tickable tile entity. The brain of the
  system. Manages circuits, phases, timing, overlaps, and operating modes. Stores all state
  in NBT via `TrafficSignalControllerNBTKeys`.
- **`TrafficSignalControllerTicker`** -- Handles phase transition logic per operating mode.
  Called from `onTick()`. Tracks `timeSinceLastPhaseChange` using world tick time.

### Pole and wall cabinets (#360)

For a tight sidewalk with no room for a ground cabinet, the controller also comes in a slim
NYC-style cabinet that clamps to a pole or bolts to a wall: `signalcontroller_pole_galvanized`,
`signalcontroller_pole_black`, `signalcontroller_pole_green`, `signalcontroller_pole_brown`
(`BlockTrafficSignalControllerPole`, one instance per colour, Traffic Signals tab next to the
controller). Each **is** the controller: it subclasses `BlockTrafficSignalController` and makes
the same `TileEntityTrafficSignalController`, so linking (Signal Link Tool), every mode, the
ADVANCED programming GUI (plain click by an op or creative player), sneak-click mode switching,
the NBT, the tooltip and the Fabricator cost (`TrafficSignalsFabricatorRules`, `instanceof
BlockTrafficSignalController`: enclosure shell, two control boards, wiring harness) are the
controller's own. It is `ICsmTrafficPoleIgnored`, so a pole draws no mount stub at it. All it adds
is a model, a box and placement:

- **Placement.** Click it onto the side of a pole or a wall: it takes the clicked face as its
  facing (`IPreemptPoleMounted.placementFacing`, as the pole-side preempt devices do), so it stands
  in the cell in front of what was clicked with its door facing away from it. Placed on a top or
  bottom face it faces back toward the player. Put it a block or two above the walk: the cabinet
  is about 0.9 m tall, so a cabinet one block up has its bottom about 1 m up, at waist height,
  and its top at head height.
- **Pole or wall.** `mount` is an actual-state property (`BlockTrafficSignalControllerPole.Mount`:
  `wall`, `large`, `thin`, `pedestal`), never stored. `mountBehind` reads the block behind the
  cabinet (`pos.offset(facing.getOpposite())`, the block it was clicked onto) by `getBlockState`
  alone: an `AbstractBlockTrafficPole` (painted, large, thin, pedestal, concrete, impact,
  decorative) gives the arms and clamp band sized for its tube by `CsmPoleFit.forPoleRadius`;
  anything else (a wall, a full block, a pole connector, air) gives the wall rails. Breaking the
  pole or wall leaves the cabinet drawing the wall rails against nothing.
- **States.** `facing` (4) x `powered` (2) x `mount` (4) = 32 states per block, 128 for the four;
  metadata holds the horizontal facing index in bits 0-1 (south 0, west 1, north 2, east 3, as
  every NSEW block) and `powered` in bit 2. The box (the cabinet, its rain cap and its mount up to
  the back of the cell) is rotated from `NORTH_BOUNDING_BOX` by the stored facing and is the same
  for every mount, since the cabinet body is.
- **Models.** `gen_pole_controller.py` writes the four mount models
  (`models/block/trafficsignals/pole_controller/signalcontroller_pole_<mount>.json`), the green
  texture, and the four blockstates. The body texture differs per colour (galvanized is
  `metal_white`, as on the NYC signal arms; `metal_black`; `metal_brown`; and `metal_green`, which
  the generator recolours from the brown) and `powered` draws nothing, so the blockstates are
  written as multipart through `forge_multipart.py`: one model location per block, sixteen
  `facing` x `mount` rules, each naming a child model under `pole_controller/states/<block>/`
  that is the mount model with the colour's texture. The conduit drops out of the cabinet floor and turns back
  into the pole or wall, so the model never reaches the ground and works at any height.
- **Power.** It needs redstone power to run, as the ground controller does, and on a pole it
  also takes it from the **foot of the pole**, the way a real cabinet's feed comes up the pole
  from a service under the sidewalk. The controller asks its block
  (`BlockTrafficSignalController.isControllerPowered`; the tile entity's `isControllerPowered`
  caches the answer, re-reads it on a neighbour change and at least every 20 ticks, and keeps
  the block's `powered` property with it, as does `neighborChanged`). The ground controller's
  answer is `isBlockPowered` on its own cell, as before. The cabinet's is that, or, when the
  block behind it is an `AbstractBlockTrafficPole`, `isBlockPowered` on the block under that
  pole's foot: `poleFoot` walks down the column of pole blocks from the one behind the cabinet,
  at most 32 blocks (`MAX_POLE_WALK`, unit-tested in `PoleControllerPowerTest`). So a redstone
  block or a switched lever under the walk, below the pole's base, runs every cabinet on that
  pole, and switching it off stops them within a second (the foot is no neighbour of the cabinet,
  so the once-a-second re-read is what sees it; no column is walked per frame). Direct power into
  the cabinet's cell still works. A wall cabinet keeps plain redstone: a lever on the wall
  block's inside face strongly powers that block and so the cabinet. The power-loss flash
  fallback (`isInFallbackFlashMode`) asks the same question. The cabinet's faces are all
  `UNDEFINED` (`getBlockFaceShape`), so fences and panes do not join it and nothing attaches to
  its sides.

By command, with the pole or wall at `x y z+1` and the cabinet facing north, a block above the
walk at `y-1`:

```
/setblock x y z csm:signalcontroller_pole_galvanized 2
```

The demo world is `dev-env-utils/scripts/build_pole_controller_demo.py` ("Pole Controller Demo").

### Circuits and Phases

- **`TrafficSignalControllerCircuit`** -- Groups linked devices for one direction/movement.
  As many circuits per controller as are linked (no fixed cap; see "How Large a Junction
  Can Be"). Maintains separate device lists: `throughSignals`,
  `leftSignals`, `rightSignals`, `protectedSignals`, `flashingLeftSignals`,
  `flashingRightSignals`, `pedestrianSignals`, `pedestrianBeaconSignals`,
  `pedestrianAccessorySignals`, `sensorList`.
- **`TrafficSignalControllerCircuits`** -- Container for all of a controller's circuits.
- **`TrafficSignalPhase`** -- Immutable phase definition with 8 signal state lists: `offSignals`,
  `fyaSignals` (flashing yellow arrow), `greenSignals`, `yellowSignals`, `redSignals`,
  `walkSignals`, `flashDontWalkSignals`, `dontWalkSignals`. Has `apply(World)` to set all
  signals to their phase colors.
- **`TrafficSignalPhases`** -- Pre-cached array of phases (computed on controller reset):
  - Index 0: All off
  - Index 1-2: Flash cycle
  - Index 3-4: Fault state alternation
  - Index 5: All red
  - Index 6-9: Ramp metering phases
  - Index 10+: Requestable mode green phases
- **`TrafficSignalPhaseApplicability`** -- Enum: `VEHICLE`, `PEDESTRIAN`, `OVERLAP`.
- **`TrafficSignalControllerOverlaps`** -- Defines concurrent green movements (e.g., a
  protected left running simultaneously with the opposing through).

### Signal Blocks

- **`AbstractBlockControllableSignal`** -- Base class for all controllable signal blocks.
  Has `COLOR` property (RED, GREEN, YELLOW, OFF) and abstract methods:
  - `getSignalSide(World, BlockPos)` -- Returns the signal's role (see SIGNAL_SIDE below)
  - `doesFlash()` -- Whether the signal flashes in flash mode

**Signal Side Types (`SIGNAL_SIDE` enum):**
| Value | Purpose |
|---|---|
| `THROUGH` | Standard through-movement signal |
| `LEFT` | Left turn arrow |
| `RIGHT` | Right turn arrow |
| `PROTECTED` | Protected left turn signal |
| `FLASHING_LEFT` | Flashing left turn arrow |
| `FLASHING_RIGHT` | Flashing right turn arrow |
| `BIMODAL_LEFT` | Single-head bimodal FYA left signal (protected green + permissive FYA in one head); linked into **both** the flashing-left and left lists — see [Single-Head Bimodal FYA Signals](#single-head-bimodal-fya-signals) |
| `BIMODAL_RIGHT` | Right-turn counterpart of `BIMODAL_LEFT` |
| `PEDESTRIAN` | Walk/don't walk signal |
| `PEDESTRIAN_BEACON` | Beacon-style pedestrian signal |
| `PEDESTRIAN_ACCESSORY` | Crosswalk button or APS block |
| `BEACON` | Yellow beacon signal (flashes in flash/ramp modes) |
| `NO_TURN_BLANKOUT` | No-left/no-right-turn blankout box (ON during ped/protected phases) — see [Blankout Box](#blankout-box-blankout_box) |
| `NA_SENSOR` | Vehicle detection sensor |

### Compound Hybrid Left/Right (FYA) Signals

Hybrid left and right turn signals are built from **two cooperating block types** that
together form one compound indication:

1. **3-section hybrid block** (`FLASHING_LEFT` / `FLASHING_RIGHT` side, linked as
   `flashingLeftSignals` or `flashingRightSignals`): Contains red arrow (top), solid yellow
   arrow (middle), and flashing yellow arrow (bottom). The FYA section uses `bulbColor=GREEN`
   with `bulbCustomColor=YELLOW` and `bulbFlashing=true`, so the controller sets this block to
   signal state `GREEN` (color=2) to display a flashing yellow arrow.

2. **1-section add-on block** (`LEFT` / `RIGHT` side, linked as `leftSignals` or
   `rightSignals`): Contains only a green arrow. Displays green on color=2, dark/off on all
   other color states (0, 1, 3). Physically mounts below the 3-section block.

**Signal state mappings for the compound indication:**

| Desired indication | 3-section block state | Add-on block state | Visual result |
|---|---|---|---|
| Protected green arrow | OFF (color=3) | GREEN (color=2) | 3-section dark, add-on shows green arrow |
| Solid yellow arrow | YELLOW (color=1) | RED (color=0) | 3-section shows yellow arrow, add-on dark |
| Red arrow | RED (color=0) | RED (color=0) | 3-section shows red arrow, add-on dark |
| Flashing yellow arrow (FYA) | GREEN (color=2) | RED (color=0) | 3-section flashes yellow arrow, add-on dark |
| All off | OFF (color=3) | OFF (color=3) | Both dark |

**Phase transition clearance rules for compound signals:**

- **Protected green → any other state**: The 3-section block transitions from OFF to YELLOW
  during the yellow clearance interval (lights the solid yellow arrow section). The add-on
  block transitions from GREEN to YELLOW (which renders as dark, since it only displays green).
- **FYA → RED** (permissive ending restrictively): The 3-section block transitions from
  GREEN/FYA to YELLOW (solid yellow arrow replaces flashing yellow arrow), then RED. Requires
  full yellow + red clearance before the next indication.
- **FYA → protected green** (lagging left): **no clearance.** The flashing yellow arrow keeps
  flashing through the adjacent through's yellow + all-red (add-on held red) and goes straight
  to the green arrow — 3-section OFF, add-on GREEN (a bimodal head flips its section from
  flashing yellow to solid green). Implemented by `fyaContinuesInto` in the yellow/red
  transition builders and mirrored in the LPI builder; ADVANCED does the same via
  `fyaHoldFlash`.
- **FYA → FYA (no state change)**: No clearance needed; FYA continues uninterrupted.
- **Any state → FYA** (including protected green arrow → FYA): Must go through yellow + red
  clearance first, then FYA activates.

**Per-direction protected-vs-FYA arbitration:** the controller decides protected-green
vs. permissive-FYA on a **per-facing** basis, not per-circuit.
`computeGreenLeftTurnFacings()` / `computeGreenRightTurnFacings()` return an
`EnumSet<EnumFacing>` of directions where solid green is warranted; each direction is
compared independently against cross-circuit pedestrian request counts. Phase builders then
partition signal lists by `FACING` against the returned set: signals at "protected-green
facings" go solid green (FYA companion off), signals at other facings go FYA permissive (or
red companion).

This matters most for multi-direction circuits — a single car waiting in one direction's
turn lane no longer forces solid green at every other direction's turn signal. The boolean
helpers `computeGreenLeftTurn()` / `computeGreenRightTurn()` are kept as `!isEmpty()`
wrappers for callers that only need a circuit-wide "any direction qualifies" check.

The same-direction guard for protected left (`!areSignalsFacingSameDirection → empty
facings set`) still applies: opposing protected lefts intersect, so multi-direction
circuits never get solid green left (the one exception is a circuit of opposed left arrows
alone with both called, which runs them together under `ALL_LEFTS`; see #292 below). Right turns on multi-direction circuits don't
intersect (NB→E vs SB→W use disjoint paths), so the right-turn variant has no
same-direction guard — but per-facing arbitration ensures only the directions with their
own demand get solid green.

The transit/bike protected-vs-right-turn conflict is also resolved per-facing: a protected
signal at a facing where right is solid green goes red; at a facing where right is FYA
permissive, the protected stays green.

### Single-Head Bimodal FYA Signals

The two-head compound above needs a separate green add-on because a head has exactly one
`COLOR` value (0–3, meta is full) fed by one circuit list, and FYA is folded into green
(`COLOR=2`) when a phase is applied. Real installations also use **single heads** that show
the protected green arrow *and* the permissive flashing yellow arrow, with one "bimodal"
section switching between two indications. Three families ship, each in left and right:

| Family | Layout (top → bottom) | Blocks |
|---|---|---|
| Doghouse FYA add-on | yellow arrow / **bimodal green ▸ FYA** (mounts *below* the doghouse main; the shared red ball is the turn's red) | `controllabledoghousesignalsecondarybimodalleft` / `…right` |
| 3-section, bimodal yellow | red arrow / **bimodal yellow ▸ FYA** / green arrow | `controllableverticalbimodalyellowleftsignal` / `…rightsignal` |
| 3-section, bimodal green | red arrow / yellow arrow / **bimodal green ▸ FYA** | `controllableverticalbimodalgreenleftsignal` / `…rightsignal` |

Bimodal sections whose two indications differ in color (green ▸ FYA) use
`TrafficSignalBulbStyle.LED_DOTTED`, whose off texture is not color-tinted; the yellow ▸ FYA
section keeps plain `LED`.

Inventory icons use animated textures that show the bimodal cycle (`shared_textures/
bimodalgreenarrow{left,right}flash.png` = dotted green held, then dotted yellow flashing;
`bimodalyellowarrow{left,right}flash.png` = solid yellow held, then flashing), with per-frame
timing in the `.png.mcmeta`. `ledgreenarrowright.png` was added for the right-hand green frame.

**Head state (the "5th state").** `TileEntityTrafficSignalHead.fyaActive` (NBT `fya`, synced
to the client) records that the controller is commanding the permissive arrow. `COLOR` stays
`2` while it is set, so light emission, backplates, the mount kit and every other consumer of
the color property are unaffected. It is written by
`AbstractBlockControllableSignal.changeSignalColor(world, pos, color, fya)`; any non-green
color clears it. The legacy 3-arg overload passes `fya=false`.

**Bimodal section flag.** `TrafficSignalSectionInfo.bimodal` (compound key `bimodal`, int-array
slot 11; absent = false). Block-defined via `.bimodal(true)` on the section, persisted with the
rest of the section data. Lighting rule in the head TE's per-frame pass: **if the head has at
least one bimodal section and `fyaActive` is set (with `COLOR=2`)**, only bimodal sections
light, as flashing yellow (`bulbCustomColor=YELLOW`, in phase with the other flashing bulbs);
otherwise the normal color mapping applies and bimodal sections render their base color
solid. Heads with no bimodal section — including the legacy hybrid, whose FYA section is a
plain green section drawn yellow — ignore the flag entirely.

**Controller side.** A bimodal head is linked as `SIGNAL_SIDE.BIMODAL_LEFT/RIGHT`, which
`TrafficSignalControllerCircuit.linkDevice` puts into **both** `flashingLeft(Right)Signals`
and `left(Right)Signals` (dual membership; `getSize()` counts it once, `unlinkDevice` removes it
from both). Every ticker site therefore hands the head the same *pair* of assignments the
two-head compound gets, with no per-site changes; `TrafficSignalPhase.apply()` reconciles them
via `resolveVehicleSignalStates()` with priority **GREEN > FYA > YELLOW > RED > OFF** and writes
each position once:

| Situation | Flashing-list assignment | Plain-list assignment | Resolved |
|---|---|---|---|
| Protected green | OFF | GREEN | GREEN (`COLOR=2`, `fya=false`) |
| Permissive FYA | FYA | RED | FYA (`COLOR=2`, `fya=true`) |
| Yellow clearance | YELLOW | RED / YELLOW | YELLOW |
| Stopped / flash mode | RED | RED / OFF | RED (dark on the doghouse add-on, red arrow on the 3-section heads) |

Positions that appear in exactly one list (every legacy head) resolve to that list, so
existing worlds are unaffected. `moveOverlapSignalTo*` removes a position from *every* other
list before adding it, so an overlap move cannot leave a dual-member head in two states.

### Sensor Blocks

- **`AbstractBlockTrafficSignalSensor`** -- Base class. Small wall-mounted block with
  `ICsmTileEntityProvider`.
- **`TileEntityTrafficSignalSensor`** -- Defines four zone types (main lane, left turn,
  protected, right turn), each made of up to `MAX_BOXES_PER_ZONE` (8) boxes given by corner
  pairs, so one zone can cover two lanes, an L-shaped bay or a curve. When polled, it runs one
  `world.getEntitiesWithinAABB()` per box for `EntityPlayer` and `EntityVillager` and reports,
  per type, the number of **distinct** entities across that type's boxes: a vehicle in two
  overlapping boxes, or straddling the edge two boxes share, is one vehicle. A box covers both
  corner blocks on X and Z (`DetectionBoxes.between`, which the radar speed sign uses too), so a
  lane one block wide detects; Y runs between the stored corners, the upper of which the zone tool
  has already raised by 4. A one-box zone
  takes the old single-query path with no set allocated, and the boxes' `AxisAlignedBB`s are
  built once per change rather than every poll. Wrong-way detection
  (`scanEntitiesWithPositions`) covers every main-zone box, each entity once.
- Concrete implementations: `BlockTrafficLightSensor`, its `PoleIgnored` flavour for the ones
  small enough to stand on an arm, and `BlockTrafficLightSensorAngled`. The models are instances
  of these with their own name, box and mount axis, listed in `CsmTabTrafficSignals`.

#### Tilting a Sensor or Preempt Detector (`DeviceTilt`)

A sensor or preempt detector takes the signal heads' 13 tilts (`TrafficSignalBodyTilt`), so on
an angled or curved arm it points down the same approach as the heads beside it. The tilt is
cosmetic for a sensor (its zones are world boxes and its facing still names the approach). A
preempt detector's cone turns with it (`DeviceTilt.aim` replaces the facing vector in
`TileEntityPreemptDetector.sees`).

- **Stored** on the tile entity under `tlt` (the heads' key and ordinals; `NONE` is not
  written). `getBakedModelKey` returns the tilt, so only a tilt change rebuilds the chunk.
- **Drawn** by `DeviceTiltModels`, a baked-model wrapper registered through
  `CsmBakedModelWrappers`. It wraps every world variant of a `DeviceTilt.Tiltable` block with a
  pivot. The tilt reaches it as the unlisted `DeviceTilt.PROPERTY` (from `getExtendedState`). For
  a tilt it turns every quad, positions and normals, by the exact angle about the vertical axis
  through the block's mount (`getTiltPivot`, model space facing north; the pivot turns with the
  facing). The turned lists are cached per state and tilt. This is chunk geometry, so nothing
  runs per frame.
- **Pivots:** the camera poles at z 0.82, the bell's pole at 1.05 and the Miovision mount at 1.0
  (all three fitted to the old pre-swung 45° models to 1e-6), the box and Vantage stubs at their
  arm, the preempt detector at the block centre, and the pole-mounted detector on the pole axis
  (z 1.5). The below-ground loop has no pivot (`null`): nothing to aim, so it takes no tilt.
- **Set** in four ways:
  - On placement, a device takes the tilt of the nearest signal head within 4 blocks that has
    the same facing (`DeviceTilt.nearestHeadTilt`).
  - The Signal Head Config Tool in **Cycle Body Tilt** mode steps it in angle order.
  - The tilt row (`<` / `>`) in `SensorConfigGui` steps it (`TILT_PREVIOUS` / `TILT_NEXT`).
  - The Signal Configuration Tool's **Reorient Sensor** re-faces sensors and the plain and
    span-hung preempt detectors; the pole-mounted detector's facing is its mount, so it is
    left out.
- **The legacy `ANGLE` property** (`AbstractBlockTrafficSignalSensorAngled`: bell, GRIDSMART and
  Miovision) still loads and still picks the pre-swung models. `getTilt` reads `angle=left` as
  `RIGHT_ANGLE` and `angle=right` as `LEFT_ANGLE`: the `left` model is turned +45° about +Y.
  Setting any tilt puts `ANGLE` back to `none` first, so the two never add. The old
  `ANGLE_*` actions keep their ordinals and set those tilts.

#### Drawing Zones and the Zone NBT

The Sensor Zone Tool (`ItemSensorZoneTool`, `ewsignallinker`): right-click the sensor, then two
opposite corners. Each box drawn is **added** to the current mode's zone (sneak-click any other
block to cycle Through / Left / Protected / Right) and the chat names it "box N of 8". A ninth
box is refused, and so is a box with the same extent as one the zone already has (corners in
either order). Nothing a tool click does replaces or removes a box: sneak + right-click the
sensor to open `SensorConfigGui`, which shows each zone's box count and has a **Remove Last**
button per zone (the most recently drawn box), a **Clear** per zone (every box) and **Clear
All Zones**. The `SensorConfigAction` ordinals travel in the packet, so the `REMOVE_LAST_*`
actions were appended after `ANGLE_RIGHT`. A box may be up to 128 blocks on a side and reach up to
256 blocks from its sensor (`DetectionBoxes.isAllowed`); the tool refuses a larger one, for the
radar speed sign too, as a scan visits every chunk its box touches. Corners already saved past
the limits are kept, and `DetectionBoxes.forScan` scans the part nearest the device. The radar speed sign keeps its single zone, and a
new box still replaces it.

| Zone | Box 0 corners | Boxes 1..7 |
|---|---|---|
| Through (main) | `m1`, `m2` (legacy `blockPos1/2`) | `mx` |
| Left | `l1`, `l2` (legacy `leftBlockPos1/2`) | `lx` |
| Protected | `p1`, `p2` (legacy `protectedBlockPos1/2`) | `px` |
| Right | `r1`, `r2` (legacy `rightBlockPos1/2`) | `rx` |

Box 0 keeps the original keys, each a `BlockPos.toLong()`, so a sensor with one box per zone
saves byte for byte as it did before multi-box zones and old worlds load unchanged. The extra
boxes are a list of int arrays, each `[x1, y1, z1, x2, y2, z2]`, written only when the zone has
more than one box. A list read without box 0 becomes boxes 0 and up, so box 0 is always the
first box. A second main-zone box by command:

```
/blockdata <x> <y> <z> {mx:[[I;10,64,20,14,68,30]]}
```

#### Sensor Facing Convention

**Sensors must be oriented the same way as the signal heads serving the same approach.**
Both inherit `getStateForPlacement` from `AbstractBlockRotatableNSEW`, which sets
`FACING = placer.getHorizontalFacing().getOpposite()` — i.e., the block "faces" the player
who placed it. A signal head placed by a player standing on the road and looking south at
oncoming southbound traffic is `FACING=NORTH`; the sensor monitoring that same approach
should also be placed `FACING=NORTH` (placer also looking south).

This matters because the FYA-vs-protected demand arbitration in
`getEffectiveLeftDemand` / `getEffectiveRightDemand` correlates a sensor's per-direction
left-zone count with the FYA signal of the same `FACING`:

```
fyaNorth (any flashing-left signal facing NORTH)
  ↔ summary.getLeftNorth() (sum of left-lane counts from sensors facing NORTH)
```

If a sensor is placed with the opposite facing convention (e.g., player standing where the
vehicle would be and looking the same direction the vehicle travels), the sensor's
`FACING` flips and the per-direction match silently fails. Single-car FYA-clearance
suppression no longer applies — every detection counts as protected demand, which
inflates phase priority for ALL_LEFTS / ALL_RIGHTS.

**Validator:** in `NORMAL` mode, the controller validates each tick that every sensor on
every circuit has its `FACING` matching at least one signal head on the same circuit. Any
mismatch enters fault state with a per-sensor message, surfacing the misconfiguration
instead of letting it degrade silently. Other operating modes (FLASH, MANUAL_OFF, etc.)
are exempt because they don't use sensor data the same way. See
`TrafficSignalControllerTickerUtilities.validateSensorFacings`.

### Pedestrian / APS Blocks

- **`AbstractBlockTrafficSignalRequester`** -- Base for blocks that request signal service
  (buttons, APS). On activation, increments `requestCount` on the tile entity.
- **`AbstractBlockTrafficSignalAPS`** -- Extends the requester with audio. Has
  `ARROW_ORIENTATION` property (0-3: left, right, both, none). Sound schemes include
  Campbell and Polara variants with customizable walk/don't-walk audio cues.
- **`TileEntityTrafficSignalAPS`** -- Stores `crosswalkSoundIndex`, `crosswalkArrowOrientation`,
  last press/play times. Handles sound scheme cycling.

## Operating Modes

| Mode | Tick Rate | Behavior |
|---|---|---|
| `NORMAL` | 20 | Full coordinated signal operation with min/max green timing |
| `FLASH` | 10 | Alternating yellow/red flash |
| `REQUESTABLE` | 10 | Waits for sensor/button requests, then services with configurable timing |
| `RAMP_METER_FULL_TIME` | 80 | Full-time ramp metering |
| `RAMP_METER_PART_TIME` | 80 | Part-time ramp metering |
| `WRONG_WAY_DETECTION` | 10 | Wrong way vehicle detection system (WWVDS) — see below |
| `MANUAL_OFF` | 300 | All signals off |
| `FORCED_FAULT` | 10 | All-red flash due to detected fault condition |
| `ADVANCED` | 2 | NEMA dual-ring, dual-barrier phase controller (see below) |

### Wrong Way Detection Mode (WWVDS)

Inspired by real-world TAPCO-style wrong way vehicle detection systems. Each circuit operates
independently:

1. **Sensors** are polled every 0.5s for entities (players/villagers) in the main detection zone.
2. Entity distance to the sensor block is tracked across ticks, for each sensor on its own. If an
   entity is **moving closer** to a sensor, that counts as wrong-way approach travel. A vehicle
   that passes from one sensor's zone into the next starts from nothing at the next one.
3. An entity must accumulate at least **3 blocks** of approach distance before triggering — this
   prevents brief pass-throughs (e.g. flying past the zone) from causing false activations.
4. When triggered, the circuit's **beacon signals** are set to yellow (on). The beacon block's
   renderer handles the visual flash internally.
5. Beacons hold active for **30 seconds** after the last confirmed approach, then turn off.
6. All non-beacon signals (vehicle, pedestrian, etc.) are turned off in this mode.

**Setup:**
- Link one or more sensors per circuit (multiple sensors support curved roads / layered detection)
- Set the sensor's main detection zone along the wrong-way approach path
- Link beacon signals to the same circuit(s)
- The sensor block position is the reference point — place sensors at the "wrong way end" of the
  road so approaching entities move toward them

## Power Loss, Restoration and Leaving Flash

The cabinet runs on redstone. Unpowered, with Power Loss Flash off, it darkens every head it
drives and stops (`pauseTicking`); with Power Loss Flash on it never stops, and flashes instead.
Dark means the preemption beacons too, and it lasts: a panel edit made during the outage does not
relight the heads, and a world loaded during one still darkens heads whose chunks load later.

**Restoration.** When the power returns the controller restarts, as a real one does
(`onPowerRestored`): it forgets the phase it was showing, and the modes that run an intersection
-- NORMAL, ADVANCED, REQUESTABLE -- run a **start-up flash** for `TrafficSignalStartupFlash
.DURATION_TICKS` (five seconds) in the cabinet's configured flash, yellow-red or all-red. The
other modes are just repainted: flashing a wrong-way or overheight warning at nobody is a false
alarm. The deadline is saved (`tcSfu`), so a world closed mid-flash comes back flashing and leaves
flash properly.

The restart is the fix for issue #211, and the reason it is needed is a contract worth knowing:
**every mode but flash answers "no change" until its phase really changes**, and the heads are
written only on a change. NORMAL returns null while it holds a green, forever under recall at a
quiet intersection; ADVANCED's ring engine compares each phase it builds with the last it
returned (`changedOrNull`). Both still remembered the pre-outage phase, so with the power back
they saw nothing to change and the heads, which the outage had darkened behind their backs, stayed
dark. Anything that alters the heads other than by applying a phase has to reset the controller.
The restore is keyed on `paused`, which is saved, and not on `powerLossOff`, which is not -- a
world reloaded during an outage comes back with only the first. The same path heals a chunk that
loads before the chunk holding its redstone source: it goes dark for a tick, and used to stay so.

**Leaving flash** follows MUTCD Section 4D.31, for every way out of FLASH -- the start-up flash,
the nightly flash and the power-loss flash (`TrafficSignalStartupFlash.resumesOnPrimaryGreen`,
asked in `setOperatingMode`):

| Flashing | NORMAL | ADVANCED |
|---|---|---|
| yellow-red | main street straight to green (circuit 1), side street's flashing red to steady red, no all-red between -- that would put a red in front of a flashing yellow with no yellow change interval | comes up on the rest phases |
| all-red | steady all-red for the all-red time, then circuit 1's green | comes up on the rest phases |

ADVANCED's rest phases are the coordinated phases, else the soft-recall ones, else each ring's
first: the main street. `RingBarrierState.beginOnRestPhases` makes the first tick serve them
before any ring is filled from the calls; an ordinary cold start hands the first green to
whoever is calling on the first barrier, which with a car in the left-turn bay is the left turn.
The waiting calls are served from there in turn. A manual mode change or a cleared fault is not
"leaving flash" and restarts the ordinary way. None of this is a progression, so the MMU does not
judge it: the reset clears the previous phase it would compare against.

**Restarting over a live display.** The same start-up flash runs whenever an edit would
otherwise rebuild the ADVANCED ring engine from nothing while the heads show a phase: a
controller reset on a running ADVANCED controller (any single panel edit, a link or unlink, a
timing change, a rebuilt phase cache). The controller flashes for the start-up flash time and
comes up on the rest phases. See ADVANCED_MODE_ASC3.md, "A restart over a live display goes
through the start-up flash". A **chunk load** is not an edit and never flashes. It brings the
phase on display back from NBT but not the engine, so the controller also saves a summary of the
ring stage (`tcAdvRt`), and the new engine adopts it: the street shows exactly what it showed,
with every interval timed afresh from the load (a yellow, a red clearance, a walk or a flashing
don't walk runs in full again, a green restarts its minimum green). When it cannot adopt (an
older save with no summary, a linked head that shows something other than the phase on display,
a stage the plan cannot run, or a first output that would not reproduce the display), it clears
from the display instead: greens and FYA through yellow, all red, then the rest phases, as a
program write does. See ADVANCED_MODE_ASC3.md, "A chunk load adopts the stage on display, without
a flash". A reset on a running NORMAL
controller flashes first too: it used to put its opening all-red up on the next tick, which held
off any conflicting green but still took a green straight to red with no yellow. A NORMAL chunk
load needs nothing, since NORMAL's state is saved. A mode change does not count as a restart
(`setOperatingMode` sets `changingOperatingMode` around its reset).

## Timing Parameters

All times in ticks (20 ticks = 1 second):

| Parameter | Default | Purpose |
|---|---|---|
| `yellowTime` | 80 (~4s) | Yellow light duration |
| `allRedTime` | 60 (~3s) | All-red clearance interval |
| `flashDontWalkTime` | 300 (~15s) | Flashing don't walk duration |
| `minGreenTime` | 300 (~15s) | Minimum green for primary movement |
| `maxGreenTime` | 1400 (~70s) | Maximum green for primary movement |
| `minGreenTimeSecondary` | 140 (~7s) | Minimum green for secondary movement |
| `maxGreenTimeSecondary` | 1000 (~50s) | Maximum green for secondary movement |
| `dedicatedPedSignalTime` | 160 (~8s) | Minimum pedestrian walk time |
| `leadPedestrianIntervalTime` | 0 (disabled) | Walk starts before vehicle green |
| `minRequestableServiceTime` | 500 (~25s) | Min service green in requestable mode |
| `maxRequestableServiceTime` | 2400 (~120s) | Max service green in requestable mode |

### Requestable service bounds

The two requestable values are the only timings that do nothing outside their own mode, so they
live on their own screen — the **Requestable** button at the bottom right of the visual editor —
rather than on the main panel, the same way the ADVANCED plan lives behind **ASC-3**. They are
also cycle buttons in the simple GUI.

In `REQUESTABLE` mode the service green holds for `minRequestableServiceTime` before demand is
sampled at all, then ends as soon as no sensor still reports waiting traffic, or unconditionally at
`maxRequestableServiceTime`. The window between the two is the part that responds to demand; the
sub-screen draws it as a lighter green extension so the pair reads at a glance.

`setMinRequestableServiceTime` and `setMaxRequestableServiceTime` clamp into
`REQUESTABLE_SERVICE_FLOOR`..`REQUESTABLE_SERVICE_CEILING` (1s..10min) and hold min at or below
max. That ordering is enforced in the setters rather than at each call site, because a crossed pair
would make the service green eligible to end the instant its floor elapsed. Anything that writes
these values — cycle button, typed field, clipboard paste — inherits the guarantee, so a paste that
moves the whole window upward has to send the maximum first (see
`SignalControllerVisualGui.pasteRequestableServiceTimes`).

The minimum and maximum green pairs keep the same order, but the value just set wins: raising a
minimum above its maximum raises the maximum with it, and lowering a maximum below its minimum
lowers the minimum.

### Typed timings and pasting

The two screens with typed timings share `AbstractSignalTimingGui`: every field follows the
controller while nobody types in it, and is sent only when its text was changed (Enter, Tab, or a
click elsewhere), since any timing edit restarts the controller. Escape drops an unfinished edit.
`SignalTimeFormat` turns ticks into seconds and back without loss, and reads a comma as a point.

**Paste** sends every setting in one `SignalControllerPastePacket`. The server applies them inside
`TileEntityTrafficSignalController.applyConfigBatch`, which holds the resets back and makes one at
the end, so the controller restarts once and never runs a half-pasted plan. The names and ranges
are those of `SignalControllerSetValuePacketHandler.applyValue`.

### What is linked decides the requestable sequence

The full requestable sequence is: main street flashing don't walk → HAWK pre-flash (flashing
yellow) → main street yellow → all-red → service (WALK) → service flashing don't walk → wig-wag →
served street yellow → all-red → default green. It was written for a signalised crossing, and
every step exists to clear one kind of device. `RequestableCircuitNeeds` reads off the circuits
which of those devices are actually linked, and `TrafficSignalControllerTicker.requestableNextPhaseIndex`
takes a step only when something needs it:

| Step | Taken when |
|---|---|
| Flashing don't walk (default side) | circuit 1 has pedestrian signals or accessories |
| HAWK pre-flash | circuit 1 has a HAWK-style beacon |
| Yellow + all-red (default side) | circuit 1 has vehicle heads, or a HAWK |
| Yellow + all-red (service side) | a served circuit has vehicle heads, or a HAWK |

The two "flashing don't walk + HAWK" phases are always entered after their flashing don't walk,
HAWK or not: each carries the last `yellowTime` of the clearance interval, and skipping it would
cut the clearance short.

The distinction that makes this work is between the two kinds of pedestrian beacon, which link on
the same `PEDESTRIAN_BEACON` side. A HAWK runs an approach of its own and is driven through the
phases as before. A **flash-on-call** beacon — the RRFB, the in-roadway warning light,
`AbstractBlockControllableSignal.isFlashOnCallBeacon()` — has no approach: a real one is dark until
the button is pressed and then flashes for exactly the crossing interval. The requestable phases
split each circuit's beacons with `getHawkBeaconSignals(world)` / `getFlashOnCallBeaconSignals(world)`
and hold the flash-on-call ones OFF everywhere except service green and its pedestrian clearance,
where they are YELLOW (the colour every flash-on-call block lights on). So an RRFB comes on with
the WALK and goes off with the end of the clearance, and a crossing with nothing on the main
street but RRFBs and nothing served but buttons reduces to: press, serve, clear, return.

Two consequences worth knowing. A HAWK-only crossing no longer returns to steady red after its
wig-wag — it goes dark, which is what a HAWK does. And because phases are cached in NBT and only
rebuilt on a link change, the cache carries a format stamp (`tcPhF`,
`TileEntityTrafficSignalController.CACHED_PHASES_FORMAT_CURRENT`); a controller saved under older
rules rebuilds once on its first tick. Bump the stamp whenever `TrafficSignalPhases` changes what
it puts in a phase.

## Connecting Devices to a Controller

### Linking Workflow
1. Player holds a **signal linker tool** (ItemNSSignalLinker for N-S, ItemEWSignalLinker for E-W)
2. Right-click the **controller block** to select it (stores controller position, defaults to
   circuit 1)
3. Right-click **signal blocks** to link them to the selected circuit
4. Sneak-click to **unlink** a signal from the controller. A device that is already linked, or
   that is not linked to the selected controller, is left alone and the tool says which
5. Use **ItemSignalConfigurationTool** to edit parameters after linking

### How Linking Works Internally
- `TileEntityTrafficSignalController.linkDevice(BlockPos, SIGNAL_SIDE, circuitNumber)` adds
  the device to the appropriate list in the specified circuit
- `AbstractBlockControllableSignal.getSignalSide(World, BlockPos)` determines which list
  the device belongs to based on the block type
- `unlinkDevice(BlockPos)` removes from all circuits

### How large a junction can be

There is **no link range and no device limit**, at any level (issue #286):

- **Distance.** The Signal Link Tool remembers the controller's position and dimension per player
  until they log out (`CsmLinkerSelection`), and nothing compares the device's distance to the
  controller. The controller's chunk does have to be loaded: the tool never loads it, and says so
  when the controller is too far away. A controller in one corner of a 109 x 40 junction links its farthest head, about
  105 blocks away, exactly like its nearest.
- **Count.** A circuit's device lists are plain lists, a controller's circuits are a plain list
  (the link tool's sneak-click on the controller steps to circuit *n* + 1 and creates it on the
  first link), and nothing caps either. ADVANCED mode still has eight NEMA phases, each mapped to
  one circuit and movement, plus overlaps; more circuits than phases are useful for heads that
  only follow an overlap or for detection.
- **Circuit keys.** `tcCrc` holds one compound per circuit under its index ("0", "1", ...). Each
  loads at its own index, a gap in the numbering is padded with empty circuits, and a key that is
  not a whole number from 0 to 255 is skipped with a warning in the log.
- **Saved size.** A circuit's NBT (`tcCrc`) grows by one position per device. Three to four
  thousand characters for ~90 devices is far inside what a tile entity or its update packet
  carries, so a relay or sub-panel block is not needed.

What does bound a large junction is **chunk loading**, not linking:

- The controller runs only while its own chunk is loaded and ticking (a player within simulation
  distance, or spawn chunks). Put it where the junction's users are, not off at a far corner
  beyond them.
- A **sensor** whose chunk is unloaded reports nothing (`getSensorsWaitingSummary` skips it rather
  than load the chunk), so an approach whose detection is out of range is simply not called.
- A **head** whose chunk is unloaded misses phase changes; since #288 the controller writes the
  current phase to it as soon as its chunk loads (see "Heads in unloaded chunks" below). The
  controller itself no longer loads a head's chunk to build a phase, in any mode.

## Signal Color Changes

Signal state changes use direct block state updates -- no custom network packets needed:
```java
AbstractBlockControllableSignal.changeSignalColor(World, BlockPos, int color)
// Sets: world.setBlockState(blockPos, state.withProperty(COLOR, signalColor))
```

This is synchronized to all clients automatically by Minecraft's block state system.

### Heads in unloaded chunks

A phase is written to the world only when it changes, and `TrafficSignalPhase.apply` skips every
head whose chunk is not loaded (not a fault: it is out of range). A junction wider than a chunk or
two, with the player at one corner, therefore has heads that miss a change. Before issue #288
they kept whatever they showed when their chunk unloaded until the next change reached them,
which after a reload could be a green the controller was no longer running.

The controller now records the heads it skipped (`staleSignals`, filled by
`apply(World, Collection)`) and, on every tick with no phase change, writes the current phase to
the ones whose chunk has loaded since (`refreshStaleSignals`, through `applyTo`, which writes those
positions only). The set is not saved, so on the first tick after the controller's own chunk loads
it applies its saved phase once, which is a no-op for every head already showing it and records
the unloaded ones. The preemption beacons are handled the same way: a beacon skipped as unloaded
keeps the beacons being rewritten each tick until it has loaded (`staleIndicators`). The cost when
nothing is stale is one `isEmpty()` a tick.

Building a phase also reads static facts about the heads: their facing
(`areSignalsFacingSameDirection`, which NORMAL calls for its active circuit every controller tick
while it holds a green), their block type (the flash filter, the pedestrian beacon split) and a
blankout box's legend. Those go through `LinkedDeviceStateCache`: a fresh read while the chunk is
loaded, the remembered answer while it is not, and one read (chunk load included) for a position
never seen since the world loaded, so a phase never depends on which chunks happen to be loaded.
Before that, every one of these reads was a plain `getBlockState` / `getTileEntity`, which on the
server loads the chunk; a NORMAL controller therefore kept its active circuit's head chunks loaded
for as long as it ran, which is also why the stale heads above were only ever seen in ADVANCED.

## Phase Transition Flow (Normal Mode)

1. **Green Phase**: Vehicle signals green, pedestrian walk (if overlapped). Timer counts up.
2. **Min Green Check**: Must hold green for at least `minGreenTime`.
3. **Max Green / Gap Out**: Transitions to yellow at `maxGreenTime` or when sensors detect
   no vehicles (gap out).
4. **Yellow Phase**: `yellowTime` ticks. Pedestrian flashing don't walk starts.
5. **All Red Phase**: `allRedTime` ticks. All signals red for clearance.
6. **Next Phase**: Advances to next circuit's green phase. Rechecks sensor requests.

### Priority Indicator Demand Composition

`getUpcomingPhasePriorityIndicator` ranks candidate phases by detection counts, with two
distinct demand semantics applied at different decision points:

- **ALL_LEFTS demand**: uses the **FYA-adjusted** left count (`getEffectiveLeftDemand`).
  A single car in a left lane where FYA is available contributes `0`, because it can clear
  on the permissive FYA without needing its own protected left phase. Two or more cars
  promote ALL_LEFTS.
- **Directional demand (ALL_EAST/WEST/NORTH/SOUTH)**: uses **FYA-adjusted** per-direction
  counts (`getEffectiveDirectionalDemand`). Same rationale — single FYA-clearable cars
  shouldn't trigger a directional override that stops opposing traffic.
- **Through-phase demand (ALL_THROUGHS_RIGHTS / ALL_THROUGHS_PROTECTEDS /
  ALL_THROUGHS_PROTECTED_RIGHTS)**: uses **raw** left- and right-lane counts
  (`sensorSummary.getLeftTotal()` and `getRightTotal()`), NOT FYA-adjusted. The through
  phase is the phase that *serves* a permissive FYA turn (and the `computeGreenLeftTurn`
  protected-vs-permissive arbitration only runs *inside* a through phase). A car in a
  turn lane is genuine demand for that circuit's through phase to start — without the
  raw count, a single car with FYA available would produce zero demand at every check,
  and the controller would stay on a different circuit indefinitely or cycle FDW back to
  walk without ever serving the waiting car.

The split is load-bearing: keeping ALL_LEFTS and directional checks FYA-adjusted prevents
spurious dedicated-phase promotion, while keeping through-phase checks raw ensures the
demand still routes the controller to the right circuit.

### Tie-Breaking Between Turn-Specific and Through Phases

`getUpcomingPhasePriorityIndicator` walks candidate phases in this order: ALL_LEFTS,
directional (EAST/WEST/NORTH/SOUTH), PEDESTRIAN, then the three ALL_THROUGHS_* variants.
A later check at equal demand will override an earlier one **unless** the current best is
"turn-specific" — i.e., either ALL_LEFTS or a directional phase. The through-type checks
then require **strictly greater** demand to override a turn-specific best.

This guard matters for multi-direction circuits (e.g., NB+SB on one circuit) where
opposing protected lefts intersect: `getEffectiveLeftDemand` returns 0 (the multi-direction
guard), so ALL_LEFTS is unreachable. The directional phase (ALL_NORTH / ALL_SOUTH /
ALL_EAST / ALL_WEST) is the only path to a protected green left arrow on that circuit, and
it triggers when one direction has demand but the opposing direction does not. Without the
turn-specific tie protection, through demand at equal count would override the directional
phase and the controller would fall back to FYA permissive even when the demand profile
perfectly justifies a directional phase with protected green.

Single-direction circuits are unaffected: ALL_LEFTS already takes priority via the same
guard, and ALL_DIRECTIONAL vs ALL_THROUGHS_* on a single-direction circuit serves the same
set of cars either way (all signals share one facing).

## Class Hierarchy

```
AbstractBlock
├── BlockTrafficSignalController (ICsmTileEntityProvider)
│   └── BlockTrafficSignalControllerPole (pole/wall cabinet, ICsmTrafficPoleIgnored)
└── AbstractBlockRotatableNSEW
    ├── AbstractBlockTrafficSignalSensor (ICsmTileEntityProvider)
    └── AbstractBlockControllableSignal
        ├── Vehicle signals (Through, Left, Right, Protected, Flashing)
        │   ├── BlockControllableVerticalSolidSignal (8", 8.8", 12.8")
        │   ├── BlockControllableVerticalLeftSignal / RightSignal
        │   ├── BlockControllableHorizontalSolidSignal / LeftSignal
        │   └── Doghouse-style signals
        ├── BlockRetiringCrosswalkSignal (the retired crosswalk mount variants)
        └── AbstractBlockControllableCrosswalkAccessory
            ├── AbstractBlockTrafficSignalRequester (ICsmTileEntityProvider)
            │   └── AbstractBlockTrafficSignalAPS
            │       ├── BlockTrafficSignalAPSCampbell
            │       ├── BlockTrafficSignalAPSPolara
            │       └── BlockTrafficSignalAPSEuro
            └── BlockControllableCrosswalkTweeter
```

## Signal Head In-Block Configuration

Configurable signal heads (`AbstractBlockControllableSignalHead` subclasses —
`BlockControllableSignal`, `BlockControllableHawkSignal`, etc.) carry their visual state
on a `TileEntityTrafficSignalHead` rather than through separate block variants. The
`SignalHeadConfigGui` lets the player cycle each property in-world, and changes travel
to the server via `SignalHeadConfigPacket` / `SignalHeadConfigPacketHandler` which looks
up the TE and calls the corresponding `getNext*()` / `toggle*()` method.

Configurable properties:

| Property | Enum | Notes |
|---|---|---|
| Body paint color | `TrafficSignalBodyColor` | All three body pieces share the color enum. Anthracite (RAL 7016) is the European finish; the RRFB uses the enum as its `housing` property, so a new colour also needs an `rrfb_housing_<name>` texture and a variant in `controllablerrfb.json` |
| Door paint color | `TrafficSignalBodyColor` | |
| Visor paint color | `TrafficSignalBodyColor` | Tinted at render time so true black stays distinct from glossy black |
| Visor type | `TrafficSignalVisorType` | Circle / Tunnel / Cutaway / Louvered (H/V/Both) / Barlo / None / Programmable / European Hood (closed over the top and down the sides, open underneath: full depth at the crown, its sides cut back in a straight line to a shallow collar 35° below the lens centre; `buildEuroHood`) |
| Body style | `TrafficSignalBodyStyle` | Standard (flat back) / Bubbled (Eagle-style rounded casting) / European (Modular): each section its own near-square module with rounded corners (`addRoundedSlab`), straight sides and a flat rear at the block's back face, with a darker groove where the frame meets the body; as slim as the standard housing, so mounts and backplates treat it as standard. It is the one style with its own door (`resolveDoorData`), rounded to match, or the square door's corners would stand proud / PV (the deep housing of an optically programmed head: a full-size frame plate behind the door, then a box inset 0.7 on every side and as deep as the section is tall, so each section is its own casting with a gap to the next; finely ridged sides, chamfered rear, reaching 7 units into the block behind, and drawn under the visor's 9° shear about the door plane so the whole optical unit aims down together). Per-section; swaps only the housing geometry (`TrafficSignalVertexData.resolveBodyData`, plus `resolveBodyShadeData` for the parts drawn a shade darker so recesses read without directional lighting) — doors, visors and bulbs are shared. PV sections are joined through coupling hubs in the gaps (collar plus flanges, at the box's mid-depth, in the mount colour), with the same hub as a boss on an end section's outer face. A head that is PV throughout anchors its brackets at that mid-depth so the stub rises out of the boss; otherwise the mounts bolt to the deepest section's rear (`bodyRearZ`). A bracket on a bubbled or PV end sinks into the housing (1.5 and 0.9 units) so it meets the dome or the inset box rather than starting in the air behind the frame. A rear mount on a head whose housing reaches past the block's back face (`bodyMaxZ` > 16: the PV box, the bubbled belly) aims its arms at the pole two blocks behind, since the housing occupies the first |
| Body tilt | `TrafficSignalBodyTilt` | `LEFT_ANGLE` / `LEFT_TILT` / `NONE` / `RIGHT_TILT` / `RIGHT_ANGLE` (±45° / ±22.5°), then the road paint slopes `LEFT_1X2`/`RIGHT_1X2` (±26.6°), `_1X3` (±18.4°), `_1X4` (±14.0°), `_1X8` (±7.1°), which square a head up to a street at an angled mast arm's slope. Ordinals are saved, so new tilts go at the end; the tools cycle them in angle order (`getNextTilt`). Shared by the pedestrian, blank-out and lane-control signals. Every renderer turns by `AbstractBlockControllableSignalHead.getTiltedRotation` (exact degrees) and nudges by `getLateralOffset` (±2/±4 model units for the original steps, in proportion for the rest); `getTiltedFacing` is only the nearest sixteenth |
| Bulb style | `TrafficSignalBulbStyle` | `getEnforcedBulbStyle()` can lock a style for bi-modal signals. European LED: an evenly lit diffused disc, and arrows lit through a black mask (cells 64-75 of the lens atlas, which grew to 8 x 16 below the original rows so no index moved; tiles from `gen_euro_lenses.py`, see `dev-env-utils/docs/ImageTilerTool.md`). A programmable visibility section ignores the style and draws LED, as it always has |
| Bulb type | `TrafficSignalBulbType` | Ball / Arrow / Other (affects texture lookup + rotation) |
| Alternate flash | `TrafficSignalFlashPattern` | `OFF` (lit on the second half-second) / `B` (lit on the first half-second, the wig-wag counterpart of `OFF`) / `C` (rapid five-pulse strobe, shares its timing with the Barlo safety beam) / `D` (the same strobe delayed by one burst length, C's wig-wag counterpart) / `E` and `F` (the `OFF`/`B` pair at 5 Hz instead of 1 Hz: 100 ms lit, 100 ms dark, `E` lit on the second half of each cycle). The 1300 ms strobe cycle holds C's burst at 0-500 ms and D's at 500-1000 ms, so a pair set to C and D alternate and never overlap; the fast cycle divides the slow one, so E and F line up with OFF and B at the top of each second. Persisted as an ordinal under `flsP`; the pre-pattern boolean `altF` migrates to `OFF`/`B` |
| Aging | boolean | Dims / discolors textures. The server rolls each bulb once per day (on load, and when a controller sets the head) and saves the result |
| Horizontal orientation | boolean | `allowsHorizontalFlip()` gates whether the toggle is shown |
| Mount type | `SignalHeadMountType` | `NONE` / `REAR` / `LEFT` / `RIGHT` / `OVERHEAD` / `PLUMBIZER` — see below |
| Mount color | `TrafficSignalBodyColor` | Reused body-color enum |
| Downward tilt | `TrafficSignalBodyPitch` | `NONE` / `DOWN_5` / `DOWN_10` / `DOWN_15`: the whole head tipped forward so its lenses look down at the stop line. Saved by ordinal under `ptc`, written only when set. See "Downward tilt (pitch)" below |
| Visor tilt | boolean (`vLv`) | Tilted down (the default, `VISOR_TILT_DEGREES`) or level. Level applies to the plain shells only: circle, tunnel, cutaway, Barlo, the European hood and the long angled visors. Louvered and programmable visors keep their tilt, since it is part of how they are aimed (`TrafficSignalVisorType.keepsDownwardTilt`) |

Single-section vs. multi-section layout, section sizes (4"/8"/12"), and per-section X/Y
offsets come from the block class (`getSectionSizes` / `getSectionXPositions` /
`getSectionYPositions`), not the TE — layout is block-type static, finish/tilt is
per-instance configurable.

## Blankout Box (`blankout_box`)

One block (`BlockBlankoutBox` + `TileEntityBlankoutBox` + `TileEntityBlankoutBoxRenderer`)
covers every blankout legend; the legend is a per-instance TE property (`BlankoutBoxType`,
NBT key `boT`), cycled with the signal head config tool (`CYCLE_BULB_TYPE`) or the
`BlankoutBoxConfigGui` "Sign Type" button. Body/visor color, visor type, mount and tilt are
configured the same way as a signal head.

| Legend | Texture prefix | Lit when |
|---|---|---|
| Don't Walk | `DW_BO` | Signal color RED (flashes on YELLOW) |
| No Left Turn | `NLT_BO` | Signal color GREEN or YELLOW |
| No Right Turn | `NRT_BO` | Signal color GREEN or YELLOW |
| Do Not Enter | `DNE_BO` | Signal color RED (flashes on YELLOW) |
| No U-Turn | `NUT_BO` | Signal color GREEN (flashes on YELLOW) |
| Train | `TRAIN_BO` | Signal color GREEN (flashes on YELLOW) |

`getSignalSide()` reports `NO_TURN_BLANKOUT` for every legend the controller drives — the No
Left/Right Turn pair (driven from the phase's permitted turns by
`TrafficSignalControllerTickerUtilities.addBlankoutSignalsToPhase`) plus No-U-Turn and Train
(driven by preempts, below). Don't Walk and Do Not Enter report `PEDESTRIAN`.

**Unlinked boxes are manual.** Nothing drives the `COLOR` property of a box that isn't linked
to a controller, so any legend can be run by hand: cycle it with the config tool's *Signal
Color* mode or the config GUI's **Signal State** button — GREEN lit, YELLOW flashing, RED/OFF
dark. There is no separate per-instance on/off state; the signal-state property *is* the switch.

### Preempt-driven legends (No-U-Turn / Train)

These two have no phase logic of their own. When linked to a controller they are **dark**
unless a running ADVANCED-mode preempt names their circuit in its `signCircuits` set (the
PREEMPT screen's **SIGNS** row, NBT key `sc` on `TrafficSignalPreempt`). While such a preempt
runs — through every stage, enter to exit — the Train legend **flashes** (driven yellow) and
No-U-Turn **burns steady** (driven walk/green):

```
RingBarrierState.buildPreemptPhase(...)          // passes the active TrafficSignalPreempt
  -> AdvancedPhaseBuilder.buildForPhases(..., activePreempt)
    -> applyAccessoryStates(world, phase, circuits, activePreempt)
      -> addBlankoutSignalsToPhase(world, circuit, phase, preemptSignsLit)
```

`preemptSignsLit` is `activePreempt.lightsSignsOnCircuit(circuitIndex)`. Normal (non-preempt)
advanced phases pass `null` for the preempt, and NORMAL mode has no preempts at all, so in
both cases these legends stay dark.

### Display face atlas

All legends render from one atlas, `textures/blocks/trafficsignals/blankout_boxes/blankout_box_atlas.png`
— an 8x2 grid of 256x256 tiles (2048x512). Row 0 is the lit faces in `BlankoutBoxType`
ordinal order, row 1 the unlit ones, so a type's off tile is always its on tile + 8
(`BlankoutBoxTextureMap`). Two columns are spare.

Source tiles live beside the atlas as individual PNGs. `dev-env-utils/scripts/render_blankout_faces.py`
renders the `nut_bo` / `train_bo` pairs in the family's dot-matrix style (~4 px dots on a
5.15 px pitch; the No-U-Turn ring is lifted from `nlt_bo.png` so it registers exactly).
After changing any tile, regenerate the atlas with the `BlankoutBoxAtlasTool`
("Generate Blankout Box Atlas" run configuration).

## Signal Head Mount Hardware

Each signal head can render a Pelco-style bracket pair directly on the housing, so the
head can be placed beside a pole without a separate mount block. Rendered by
`TileEntityTrafficSignalHeadRenderer.renderMount`, outside the body's cached display list so
adjacency changes take effect immediately. The side and rear brackets come from display lists
shared by every head whose brackets look the same.

Mount types:
- `NONE` — no brackets (default).
- `REAR` — arms extend toward the block behind the signal's base facing direction.
- `LEFT` / `RIGHT` — arms extend toward the side neighbour. In horizontal mode, `LEFT`
  maps to the bottom neighbour and `RIGHT` to the top (so the user-facing label stays
  consistent regardless of body orientation).
- `OVERHEAD` — a cap and a post up to the arm the head hangs under (`renderOverheadHanger`).
- `PLUMBIZER` — a built-in plumbizer for a head face-mounted on a mast arm: a stem straight back
  from the housing to the arm's tube and a saddle on its near face, buried in the tube past its axis so nothing shows from behind (`renderPlumbizer`). It sits the
  head in the block beside the arm, where the separate `plumbizer_signal_mount` block puts a whole
  block between them. The stem runs at the tube's height while that is on the body, otherwise at
  the nearest height that is, with a riser to the tube. With nothing behind, it stops at the
  middle of the block behind, as a rear bracket would.

`OVERHEAD` and `PLUMBIZER` reach for the tube where it really runs (`SignalHeadArmTube`). An arm
that describes its pipes (`getWorldRails`: the angled arms, curves and trusses) is met on its
pipe: an angled arm's tube crosses a cell up to half a block off the middle, and its underside is
above the block boundary. A straight arm or pole is met on its centre line. The plumbizer looks
behind the head at its own height, then one up, then one down. The overhead post looks in the
column above, from the first block the body does not reach into, and stops inside the tube instead
of at the boundary. The tile entity keeps the answer for a second and drops it with the render
layout (`getArmTube`), since an arm can grow or be broken a few blocks away without a neighbour
change reaching the head. Both values are appended to the enum, which is stored by ordinal.

Geometry is a three-part shape anchored to the housing back (`BODY_Z_CENTER = 14`):
stub → 90° elbow → pole-direction arm. The arm's length and rotation are solved per
bracket so the tip lands at the centre of the neighbouring block — when the body is
tilted, the bracket's target is inverse-rotated so the tip stays on the world-fixed
pole. For horizontal-plane mounts (REAR / LEFT / RIGHT), the tube length is further
shortened by `halfSize * tan(worldTubeAngle)` so the tilted far-face **corners** — not
the face centre — land at the pole centre; otherwise the corners protrude past on
LEFT_ANGLE / RIGHT_ANGLE tilts. UP / DOWN mounts (horizontal signals) keep the full
length since their natural diagonal is hidden inside the mounting surface.

**Each end's bracket is sized to, and bolted onto, the section at that end**
(`mountScaleFor`, `mountAnchorZFor`). The stub, elbow and arm sections and the stub's length
scale by the end section's size over twelve, and the anchor is the same setback, scaled, from
that section's own rear: a smaller housing is scaled about its door (z = 11), so its rear is at
`11 + 5 * size / 12`, not 16. Anchored at the 12-inch depth (as it was until 2026-10-13) the
bracket of a 100 mm head stood wholly behind the housing, a full-size casting floating beside a
head a third its size; on 200 mm heads the same, less obviously. A head with a PV section keeps
`bodyRearAnchorZ`, which follows the PV box. The overhead hanger scales with the top section.

### Mount-Edge Suppression for Add-on Signals

When two signal heads share a mount edge, only one bracket is drawn:
- **Single-section add-ons** sit directly adjacent to the main signal. The main hides
  its `LOW` bracket, the add-on hides its `HIGH` bracket (or the corresponding
  left/right pair in horizontal mode).
- **Double-arrow add-ons** sit with a one-block air gap between them and the main.
  `hasPairedSignalAlong` scans one step out and, if the immediate neighbour is air,
  one more step past the gap, so the same suppression fires.

### Standing on a pole-top mount (`tlpm*`)

The five pole-top mounts (`tlpmblack`, `tlpmsilver`, `tlpmtan`, `tlpmwhite`, `tlpmunpainted`;
`BlockSignalPoleTopMount`) are slip fitters that sit on top of a vertical traffic pole, with a
signal head in the cell above. A real pedestal or post-top signal stands with the pole going
up into the middle of its housing's underside, so a head on one moves forward onto the pole:

- **Detection.** `TileEntityTrafficSignalHead.getPoleTopForward` walks down from the head
  through a column of heads (looking through one air block, for a double-arrow add-on's gap) to
  an `ICsmSignalPoleTopMount`. An add-on beside a main signal follows its main
  (`getTiltPivotOffset`). Every head in the column moves by the bottom head's amount, so a
  stack stays in line. Cached on the tile entity until something it is derived from changes;
  see "When a mounting is read again" below.
- **Amount.** From the bottom section's mount anchor (`TrafficSignalVertexData.mountAnchorZ`,
  the point a rear bracket would bolt on, after the small-head push-back) to the block's
  centre: six units for a 12-inch head.
- **Where it goes.** Into `getHeadDisplacement`, along the head's facing, beside the span wire
  offset and the nudge. Everything that follows a moved head follows this too: the renderer,
  the hitbox (`getBoundingBoxSlide`), the view-angle lens positions and the backplate
  (`AbstractBlockSignalBackplate.spanOffsetOf`).
- **Hardware.** A head in such a column draws no brackets: the pole is its mount. The bottom
  head draws a post from the mount's stub up into its housing when the housing stops short of
  it (a one- or two-section head; `renderPoleTopPost`).

The mount itself reads two actual-state properties, never stored: `polefit` from the pole
**below** it (its cap and sleeve fit the large, thin and pedestal poles), and `centred`
(a signal head stands on it: a round collar up the middle into the housing; anything else on
top keeps the old flat stub at the back of the cell). The models and blockstates are written
by `gen_signal_pole_mount.py`. The crosswalk heads are a separate family and are not moved.

### When a mounting is read again (`SignalMountEpoch`)

Where a head hangs is derived from the blocks round it and cached: its span wire offset and
whether a cluster hanger carries it, its pole-top step, whether a cluster pedestal holds it, and
its paired bracket ends. The hardware caches the mirror image: a span hanger's reading of what it
carries, a cluster mount's payload list, a cluster pedestal's heads.

These used to expire on a timer, once a second each. That was a re-derivation per reading per
second for answers that almost never change, and it was wrong for up to a second when one did.
The case players saw: a chunk arriving creates the head's tile entity, the game asks for its
collision box at once (`World.addTileEntity` notifies the block, and the path listener reads the
box), and the reading taken then finds a hanger that has not received its span yet. The zero was
kept for a second, so every head on a span hung low and then jumped up as a player approached.

`trafficaccessories/SignalMountEpoch` is one counter. Every reading is stamped with it and is
good while the stamp is current. It advances when:

- a span wire attachment's span is set or read (`onSpanChanged`), it loads, goes or unloads, a
  hanger's mount style changes, or a hanger's reading of its payload comes out different;
- a cluster mount's claimed columns change;
- a signal head loads, goes or unloads, is nudged, receives its first data, or receives a sync
  that changes what the hardware and the heads stacked on it read from it (`mountSignature`:
  section count and body styles, nudge, flip, tilt). A sync that only changes a lamp advances
  nothing. The server's copy checks the same signature whenever it is sent (`getUpdateTag`),
  which covers every setter;
- a head's server copy finds that a neighbour change moved its layout (`flushLayoutSync`, whose
  signature now includes the pole-top step and the pedestal flag). The sync carries the
  signature (`lSg`, in the update tag only, never saved), and a client that sees it change
  advances its own side. This is how a `tlpm` mount, which has no tile entity, reaches the heads
  higher up a stack that are not its neighbours;
- a cluster pedestal loads, goes or unloads.

Rules for anything new that caches a mounting:

- Take `SignalMountEpoch.beginReading()` **before** reading the world, and store it with the
  value. An advance that lands mid-derivation then leaves the reading already stale.
- A reading that a bounding box reaches (`getHeadDisplacement`) is also read on chunk build
  threads. Hold the value and its stamp in one immutable object and replace it whole
  (`SpanReading`, `PoleTopReading`).
- Advance from whatever the new reading depends on. Do not advance from anything that fires on
  a phase change (a head's colour, its neighbour notifications): every head in the world would
  re-derive each time.
- Never re-derive or advance in a loop: a derivation must not advance, apart from the hanger's
  payload reading, which advances only when its answer changed.

Two readings keep a one-second check, because a sign (or anything else with no signal tile
entity) hung under a span advances nothing and a client hears of no neighbour change:

- a span hanger compares the block state under it with the one it last read, one lookup a
  second, and takes the reading again only when it differs;
- a cluster mount takes its payload list again once a second, as it always did. Clusters are
  few.

A reading also expires after ten seconds plus a per-block stagger (`FALLBACK_TICKS`), as a net
under an input that advances nothing. It should never find a different answer; when it does a
warning is logged naming the reading and the block. `/csm signal mounts` prints how many changes
were noticed, how many readings were derived and how many the fallback corrected (in single
player the client's and the integrated server's together).

Measured on the span wire test world, 51 heads and their hangers in view and nothing being
built: about 28 derivations a second, 9 of them the cluster lists. The old timers took each of
those readings once a second, about 190 by count (not measured: the old code had no counter).

Testing a change here in single player hides a missed notice, because the integrated server
shares the counter and its advance refreshes the client. To see what a client on a server sees,
make `advance()` ignore the thread named "Server thread" for the test.

### Pole Auto-Connect Opt-Out

`AbstractBlockControllableSignalHead` implements `ICsmTrafficPoleIgnored`, and the
marker is inherited by every signal head subclass, so poles never sprout an auto-connect
stub toward a configurable signal head. This
prevents visual competition between the pole's stub and the head's own bracket (or the
stand-alone `BlockTrafficLightMountKit` Pelco Astro-brac mount if one is used instead).

## Signal cluster hanger

`signal_cluster_hanger` (`trafficaccessories/spanwire/BlockSignalClusterHanger`, tile entity
`TileEntitySignalClusterHanger`, renderer `TileEntitySignalClusterHangerRenderer`) draws the
bracketing that holds a cluster of heads: a back-to-back or side-by-side pair, a 3-way, a 4-way,
heads 90 degrees apart, or a head with a single-section add-on beside it, hung lower. The heads
stay ordinary signal blocks where they were placed. The hanger draws only the hardware, and
nothing slides: controllers, links and the heads' own configuration are untouched. Its block model
is the item icon only; in the world the renderer draws everything.

**Footprint and placement.** Place the hanger in the block above the middle of the cluster, under
the arm or the wire. It claims every head in the 3x3 columns directly below it, one row down
(`SignalClusterFrame.footprint` / `carries`); a head lower in the same column is not carried. An
add-on under a head rides on that head's own stacking. An add-on beside a head is simply another
payload in a neighbouring column whose top is lower. Heads are re-read on a neighbour change and on
a one-second poll (inherited from the span cluster mount), because a head two columns away
notifies nothing. A claimed head takes no span rise.

**Frame and lower tie.** The hub sits at the centroid of the points where the drops land, so a pair
across two columns centres its tee on their shared edge and a T's hub sits nearer the stem. Arms
run out from the hub at bracket height (`BRACKET_DROP` below the attach point), and a drop runs
from each arm end to that head's reported top. A lower top gives a longer drop, which is the L arm
for an add-on beside a head. Drops are capped at 1.5 blocks. With two or more heads, a thinner
lower tie runs at the deepest head's underside from a centre post to each head. It uses the
height a box span's tether ties at. There is no shape classifier: one generic frame covers every
layout.

**Mounting.** On a span, the hanger is the cable's hangable like any wire mount. The span hanger's
mast, offset arm and saddle come down onto the hub in the hanger's colour; the conductor coils
stay black. Unlinked, `SignalClusterUpperMount.find` reads the block above about once a second
and folds it into the display-list key:
- **ARM**: a horizontal `AbstractBlockTrafficPole` (diagonal included) or a curve cell's lowest
  rail over the middle. It gets a band clamped round the pipe along its run, plus a seat.
- **FLANGE**: a curve cell that grows its down stub, an upright pole end, or anything mountable.
  It gets a flange just under the boundary. Mast arm curves grow that stub to an unlinked hanger
  (`BlockTrafficPoleMastArmCurve.hangsHardwareBelow`).
- **NONE**: the hub hangs on its own.

A pipe drops from the band or flange and jogs over to the hub where the cluster's middle is not
under it.

**Colour.** Any `TrafficSignalBodyColor`, stored on the tile entity as `scC` (ordinal, append
only), default Flat Black. There are three ways to cycle it:
- sneak and right-click with an empty hand;
- click with the signal head config tool in Cycle Body Color mode (handled in the hanger's
  `onBlockActivated`, because the mount screen otherwise swallows the click);
- use the mount screen's "Hanger Colour" row (`SpanWireMountConfigAction.CYCLE_HANGER_COLOR`).

The hanger's mount screen also has **Copy** and **Paste** buttons beside Close, sharing
`SignalAppearanceClipboard` with the signal head screen's Copy/Paste Appearance; whichever was
copied last is held. Pasting a copied hanger, or a copied head's mount colour, onto a hanger sets
`scC`. Pasting a copied hanger colour onto a head sets only that head's mount colour; a copied head
still pastes its whole appearance onto a head as before. A paste is one `MountColorPastePacket`
(the target and the colour). The copy and the paste each say so on the action bar
(`csm.signalappearance.*` in the Roads lang files).

The colour is not a block property, which would multiply the states for nothing. A retired
`spanwireclustermount` arrives as Battleship Gray, the nearest body colour to its old steel (see
`SPAN_WIRE_SYSTEM.md`).

**Head post suppression.** A carried head must not draw its own overhead post up to the block
boundary, or the post would stand beside the drop. `SpanWireHangOffset.read` reports whether the
head's mount is a hanger that carries it. `TileEntityTrafficSignalHead` caches the answer
(`isOnClusterHanger`) with its span wire offset, read again only when something it is derived
from changes ("When a mounting is read again") and never looked up per frame. `TileEntityTrafficSignalHeadRenderer` skips `renderOverheadHanger` when it is set.

**Display-list cache.** Linked, the frame is baked into the span renderer's own list. Unlinked, the
hanger has its own `CsmDisplayListCache` ("signal_cluster_hanger"). Both are keyed on
`getHardwareStateKey()` and the combined light. The key folds in the colour, the upper mount's
state key, and each head's column, offset, top and underside heights, so any change is a new list
and nothing has to invalidate by hand. The white texture is bound outside the list every frame,
per "Display lists: one texture, no cached state" below. The list is released on colour change,
`invalidate` and chunk unload. Cost has not yet been measured with `/csm renderpass` and
`/csm displaylists`.

## Signal cluster pedestal mount

`signal_cluster_pedestal` (`trafficaccessories/BlockSignalClusterPedestal`, tile entity
`TileEntitySignalClusterPedestal`, renderer `TileEntitySignalClusterPedestalRenderer`) is the
pole-top counterpart of the cluster hanger: the bracketing of a pedestal-mounted cluster at a city
corner. Place it on top of a traffic pole, level with the heads, which stand in the columns round
it. As with the hanger, the heads stay ordinary blocks and nothing slides; it draws only the
hardware, and its block model is the item icon only.

**What it claims.** The heads in the eight columns round it, level with it or one block higher
(`MAX_RISE`: the post then carries the cluster up, and the mount looks level first), each with the
rest of its column: heads stacked on it or under it, looking through one air block between two heads
(`TileEntityTrafficSignalHead.columnTop` / `columnBottom`). So a 3-section head with an add-on
under it (a 4-section stack) or a double-arrow add-on across its gap is held as one head.

**Frame.** A slim post rises through the block, about 3.5 px across (`MAX_POLE_RADIUS`) and a
little stouter than the arm pipes, as in the photographed clusters; a reducer collar covers the
step where it stands on a wider pole. It rises to a level top bar `BAR_CLEARANCE` over the tallest head's top. An arm runs from
the pole top to each head and a drop comes down onto its top. A lower arm runs from a collar on the
pole to each head's underside, at that head's own height, so mixed sizes (8-inch beside 12-inch, a
3-section beside a 4-section stack) each get theirs; nothing levels them. The drops and lower arms
meet each head where a span hanger's would (`getSpanHardwareOffset` plus the hand nudge), and the
heights are the heads' own reports (`getSpanHangerTopY`, `getSpanTetherTieY`).

**Heads draw no brackets.** `TileEntityTrafficSignalHead.isOnClusterPedestal` is true when a
cluster pedestal stands beside any head of the head's column, level with it or one block below; the head renderer then
skips `renderMount`. Read again when a pedestal or a head of the column appears, goes or changes
("When a mounting is read again").

**Colour.** Any `TrafficSignalBodyColor`, NBT `scC` as on the hanger, default Flat Black. Sneak
with an empty hand, or click with the signal head config tool in Cycle Body Color mode. There is no
mount screen, so no Copy/Paste yet.

**Refresh and cache.** The heads and the pole are read again when a head appears, goes or changes
shape, and at once on a neighbour change (the server syncs the mount when the block under it
changes, since a client hears of no neighbour change). The geometry is one display list ("signal_cluster_pedestal") keyed on the colour,
the pole radius and each head's point, top and underside, plus the light; the white texture is
bound outside it.

## Traffic Accessories

Decorative and structural blocks in `trafficaccessories/` package:

- **Control Boxes**: `BlockControlBoxSmall*`, `BlockControlBoxLarge*` (various colors)
- **Signal Pole Hardware**: `BlockSignalPoleMount2`, `BlockMetalWireCenter`, `BlockMetalWireOffset`
- **Signal Frames**: `BlockTLBorder*` (various color combinations), `BlockTLDoghouseBorder*`
- **Horizontal Mounting**: `BlockTLHBorder*`, `BlockTLHMountKit`, wire mounts
- **Misc**: `BlockFreewayCallBox`, `BlockTLDCover`

### Downward tilt (pitch)

A head can be tipped forward 5, 10 or 15 degrees (`TrafficSignalBodyPitch`), from the config screen
or the tool's **Cycle Downward Tilt** mode. `SignalHeadPitch` is the one place that knows how:
every renderer and the hit box ask it for a head's `Pose` (the angle and a pivot line) and nothing
else carries pitch maths of its own.

- **In the head's transform the pitch is innermost**: after the facing and body tilt rotation,
  the tilt offset and the height offset, immediately before the sections are drawn. It is a
  matrix outside the display lists, so changing it rebuilds nothing. The model faces -Z, so
  tipping the lenses down is `glRotatef(-degrees, 1, 0, 0)` about the pivot line.
- **The pivot is where the head is held**, worked out by `SignalHeadPitch.derivePivot` for the
  whole column (a head and its add-ons share one line, each keeps its own angle, as with body
  tilt) and kept on the tile entity for a second (`getPitchPivot`, dropped with the render
  layout):

  | Held by | Pivot |
  |---|---|
  | Span wire, cluster hanger | top of the column's top housing, on the drop (body centre) |
  | `OVERHEAD` mount | top of the top housing, on the post's axis (block centre) |
  | `PLUMBIZER` mount | the height the arm's tube runs at behind that head (`SignalHeadArmTube.behind`, so an angled arm's off-centre pipe is followed; block centre with no arm), on the housing's rear face: the stem |
  | `plumbizer_signal_mount` block behind | that head's block centre height, on the housing's rear face: the stub |
  | Dynamic mount kit behind | the kit's block centre height at its back face: the clamp on the arm |
  | Pole-top mount | bottom of the bottom housing, on the post's anchor |
  | Anything else (rear and side brackets, nothing) | bottom of the bottom housing, on its rear face |

- **Hardware fixed to the world stays plumb, hardware fixed to the housing tips with it.** The
  overhead post and the pole-top post are drawn with the pitch undone (`applyPitch(pose, true)`);
  a bracket's arm gets a target that is inverse-pitched after the inverse yaw, so its tip stays on
  the pole; the plumbizer's stem is drawn pitched and the tube it reaches for is brought into the
  pitched frame (`intoPitchedFrame`).
- **What follows a tipped head**: its backplate (`TileEntitySignalBackplateRenderer.applyPitch`,
  whichever side of the head the plate's block is on), the dynamic cover (`CoverLayout`), and the
  dynamic mount kit, which leans as one piece about the same line. Sensors do not pitch.
- **Copy / Paste Appearance** carries the visor tilt setting with the visor type (one more boolean
  on `SignalHeadAppearancePacket`); the downward tilt is aim, not appearance, and is not copied,
  as body tilt is not.
- **The hit box** is the plumb box put through `SignalHeadPitch.pitchBox`, so the outline holds
  the tipped housing. Span wire hardware keeps using the plumb box.
- **Louvers**: a louver's bands are world elevation angles, so the head's pitch is added to the
  visor's own tilt before the bands are worked out, and the lens point is pitched before it is
  turned. A head tipped 10 degrees with horizontal louvers is cut off 10 degrees lower.
- `mountSignature()` carries the pitch (bits 29-30), so a change advances `SignalMountEpoch` and
  the neighbours that cache a mounting look again.

### Long angled visors

`ANGLED_LEFT` and `ANGLED_RIGHT` (appended to `TrafficSignalVisorType`, saved by ordinal) are
tunnel visors whose front edge is cut on a slant: `buildAngledVisor` takes the tunnel's strips and
sets each one's front from where it sits across the visor, from `ANGLED_VISOR_SHORT_Z` on one side
to `ANGLED_VISOR_LONG_Z` on the other, about 1.8 times a tunnel visor's depth. The name says which
side the lens is hidden from: model +X is the viewer's left once the head faces them, so "Shields
Left" is long there. 8 and 4 inch versions are the same boxes scaled. `visorFrontZ(type, size)`
gives the furthest forward any visor reaches, which the cover uses to stand its face plate clear.

### Dynamic Signal Cover (`tlvcover`)

`BlockTrafficLightCover` (registry name `tlvcover`, kept for world compatibility) is a
TESR-based rain hood that wraps the adjacent signal head. Like the dynamic mount kit
(`BlockTrafficLightMountKit`), the renderer re-detects the signal every frame:

- **Placement**: one block in front of the signal, facing the same direction; the shell
  (face plate + four wrap panels) extends backward over the signal block. A fallback also
  finds a signal on the cover's facing side and mirrors the shell.
- **Envelope adaptation**: section count, section sizes, X/Y offsets, and
  vertical/horizontal orientation are read from the signal block + tile entity
  (`BlockTrafficLightCover.scanForSignal`, shared by the bounding box and the TESR).
  Add-on signals up to 3 blocks above/below the primary head expand the shell
  automatically — no break on one-block air gaps (legacy double add-on placement).
- **Tilt sync**: replicates the signal head renderer's two-stage transform — body tilt
  rotation around the *signal's* block center (world-aligned pivot one block away), then
  facing rotation around the cover's own center, plus the same ±2/±4 model-unit lateral
  shift — so the cover stays clamped to the housing at every tilt/angle setting.
- **Color**: sneak + right-click cycles `MountKitColorScheme` (covers default to Black).
- **Style** (`SignalCoverStyle`, saved by ordinal as `coverStyle`, written only when not the
  default): right-click with an empty hand cycles the fitted cover, a trash bag over the whole
  head, and a bag over each section's visor. On a bag, sneak + right-click cycles what it is tied
  with instead of the colour (`SignalCoverStyle.Tie`, `coverTie`: black tape, red bungee, yellow
  strap). `SignalCoverBagGeometry` builds a bag from boxes in four shades: slack plastic round
  the housing, a lump pushed out by each visor, lighter creases, and the ties; the whole-head bag
  also has its two corners standing up at the top and its mouth gathered and tied below. One of
  four crease and tail variants is picked from the block's position, so a row of bagged heads is
  not a row of copies. The style, tie and variant go in the display list key's finish byte.
- **Long visors**: the fitted cover's face plate stands `FACE_PLATE_CLEARANCE` in front of the
  longest visor under it (`CoverSignalScan.frontZ`), so a long angled visor does not poke through.
- **Pitch**: follows a head's downward tilt (see above).
- **Retirement/migration**: the old static `tlhcover` retires into `tlvcover` with its
  facing preserved (see `CsmTabRoadsHidden`); legacy `tlvcover` placements saved without a tile
  entity are migrated by a one-time `randomTick` TE creation + client sync.

## Resource File Structure

Traffic signal blockstates use **Forge blockstate format** (`forge_marker: 1`) with texture
overrides per color variant. This eliminates the need for separate block model files per color
state and separate item model files.

Each signal type requires only **two resource files**:
1. **Blockstate** (`blockstates/<registry_name>.json`) — Forge format with `facing` and `color`
   variant blocks. Forge computes the cartesian product automatically. An `"inventory"` variant
   handles item rendering.
2. **Base model** (`models/block/<registry_name>.json`) — Thin wrapper referencing the custom
   parent model with off-state default textures.

The actual 3D geometry lives in shared custom models (`models/custom/trafficlight*.json`).

### Blockstate Template (Standard 3-Section Signal)

```json
{
  "forge_marker": 1,
  "defaults": {
    "model": "csm:<registry_name>",
    "textures": {
      "all": "csm:blocks/solidoff",
      "particle": "csm:blocks/solidoff",
      "0": "csm:blocks/<red_off_tex>",
      "1": "csm:blocks/<yellow_off_tex>",
      "2": "csm:blocks/<green_off_tex>"
    }
  },
  "variants": {
    "facing": {
      "north": {},
      "east": { "y": 90 },
      "south": { "y": 180 },
      "west": { "y": 270 }
    },
    "color": {
      "0": { "textures": { "0": "csm:blocks/<red_on_tex>" } },
      "1": { "textures": { "1": "csm:blocks/<yellow_on_tex>" } },
      "2": { "textures": { "2": "csm:blocks/<green_on_tex>" } },
      "3": {}
    },
    "inventory": [{}]
  }
}
```

### Texture Index Conventions

| Orientation | Index 0 | Index 1 | Index 2 |
|-------------|---------|---------|---------|
| **Vertical** | Red | Yellow | Green |
| **Horizontal** | Green | Yellow | Red |
| **Reversed** | Green | Yellow | Red |

### Special Signal Types

- **Crosswalk signals**: Use `_dontwalk`/`_flashdontwalk`/`_walk`/`_off` states mapped to
  color 0/1/2/3. Single texture index (0) for single-lamp designs; indices 0+1 for
  double-worded designs.
- **Hawk signal**: Only 3 meaningful states (red, yellow, wigwag). Color 2 = wigwag, color 3 = off.
  Two texture indices (0=red, 1=yellow).
- **Single solid signals**: Preset color per block. Colors 0+1 = on, colors 2+3 = off.
  All textures (all, particle, 0) change together.
- **Two-section 12-inch head** (`controllableverticalsolidsignal2section`): Red over green, with
  no yellow section. The controller still commands the yellow clearance, and a head that mapped
  color 1 by bulb color alone would go dark in the middle of it, so the block sets
  `BlockControllableSignal.Builder.lightAllOnYellow` and both lenses light on color 1. Its two
  12-inch sections (`sectionYPositions(0, -12)`, `sectionSizes(12, 12)`) span the same 24 model
  units as the three-section 8-inch head, so the two share mounts, backplates and span-wire
  drops. The inventory model `trafficlightvertical2section` is the canonical
  `trafficlightvertical` with the center band dropped and the upper band moved down onto it.
- **RRFB** (`controllablerrfb`): Two rectangular amber indications in one housing for an
  uncontrolled or midblock crossing, linked as a `PEDESTRIAN_BEACON` so a controller drives it
  exactly as it drives the HAWK. Unlike the configurable heads it has no renderer (its tile
  entity holds only the housing paint and whether it is double sided): the blockstate swaps
  between `rrfb_off` and the animated `rrfb_flash`, dark only on color 3 and flashing on any
  called state. The lamps run their sequence *inside* the texture:
  the 16-frame, 800 ms sequence FHWA Interim Approval IA-21 requires — left 50, dark 50, right
  50, dark 50, left 50, dark 50, right 50, dark 50, **both** 50, dark 50, **both** 50, dark 250,
  at 75 sequences per minute. Note the two simultaneous flashes: an RRFB is not a strictly
  alternating wig-wag. Minecraft advances texture animations from the global tick counter, so
  every RRFB in the world stays in step, which is what a pair facing each other across a
  crossing needs. Regenerate with
  `dev-env-utils/scripts/gen_rrfb_textures.py`; the art is drawn to land exactly on the model's
  `uv [1, 5, 15, 11]` band so it maps one texture pixel per model pixel.

  **Reading an RRFB's state from outside** (a test script, MCMCP, a city team's tooling): the
  block's `color` is *called or not*, never the lamp. It is written once when the call starts
  (to 1 in the requestable service phases, the colour every flash-on-call block lights on) and
  once when it ends (back to 3), and nothing in between: the flashes are texture frames on the
  client, so a flashing beacon costs no block updates and no packets. Read `color != 3` as
  "flashing", and expect it to match the RRFB's position in the controller's current phase
  (`tcCp`: `yS` while called, `oS` while dark), read in the same tick. Whether either lamp is lit
  at a given instant is not server state at all. The controller's flash and fault flash hold a
  flash-on-call beacon at one colour through both of their halves for the same reason; until
  2026.11 they switched it with the heads, writing the block twice a second and cutting its
  sequence in half, and it read 3 in every other half second of the flash.

  In requestable mode the RRFB is lit for the service green (`ap` 19), its pedestrian clearance
  (20) and the clearance's last interval (21), and dark in every other phase, the main street's
  clearance (15) and rest (14) included. Two things make a reading look wrong when it is not:
  block and phase read at different moments (the lit window is only the service and its
  clearance, so a sample a second or two off can land outside it), and a beacon whose chunk was
  unloaded when the call started. The controller cannot write an unloaded block, so it keeps the
  position and writes it on its first tick after the chunk loads; a tool that loads the chunk
  only to read it sees the old 3 in that moment. `RrfbRequestableEngineTest` runs the whole call
  through the real controller tick by tick, beacons on either circuit, linked by tool or by NBT,
  and in an unloaded chunk.
- **In-roadway warning light** (`in_roadway_warning_light`): The fixture set flush into the
  pavement at a crosswalk, flashing up and along the road at approaching drivers. A row of them
  goes across the approach. Built on the RRFB's pattern — no tile-entity renderer, the flash
  lives in an animated texture — but with two things the RRFB does not have:

  **It links either way.** The tile entity carries an `InRoadwayLightLinkMode`, and
  `getSignalSide` returns `PEDESTRIAN_BEACON` or `PEDESTRIAN` from it, so the controller files it
  into whichever list matches. That is not cosmetic: **the two modes read the same colour
  differently**, and `isLit(color, mode)` is where that lives.

  | Mode | Lit on | Because |
  |---|---|---|
  | `BEACON` | anything but `SIGNAL_OFF` | a beacon is dark only when nothing is calling it, exactly as the RRFB |
  | `CROSSWALK` | `SIGNAL_GREEN`, `SIGNAL_YELLOW` | walk and the pedestrian clearance — and dark on don't-walk, which **is** `SIGNAL_RED` |

  Get that backwards in `CROSSWALK` mode and the pavement lights up to tell people not to cross.
  It is static and package-visible precisely so it can be tested without a world.

  **It picks its own phase.** Each `InRoadwayLightPattern` — `RRFB` (the IA-21 sequence, imported
  from the RRFB's own generator so the pavement and the beacon above cannot drift), `WIG_WAG`,
  `FLASH` — is drawn as two texture strips half a cycle apart, and the block chooses between them
  from `((pos.getX() + pos.getZ()) & 1)`. Any two fixtures placed side by side, along either axis
  or across a diagonal, land on opposite phases, so a row laid down in one pass alternates with
  no configuration and no way to get it wrong.

  Note that the RRFB sequence alternates on only 4 of its 16 frames — a row running it looks
  close to unison, which is correct. `WIG_WAG` is where the alternation is obvious.

  A sixteenth of a block tall, collision box to match, so it is walked and driven over without a
  step. Regenerate the strips with `dev-env-utils/scripts/gen_irwl_textures.py`.
- **Tweeters/Train controller**: Same appearance in all color states (empty color variant overrides).
- **Gray variants**: Already use newer texture paths (`trafficsignals/old_bulb_body/gray/*`)
  and reference backplate models.

## Adding a New Signal Type

1. Extend `AbstractBlockControllableSignal` (or appropriate subclass)
2. Implement `getSignalSide(World, BlockPos)` returning the appropriate `SIGNAL_SIDE` enum
3. Implement `doesFlash()` (true for signals that flash in flash mode)
4. Create a Forge-format blockstate JSON (`blockstates/<registry_name>.json`) using the template
   above, with texture overrides per color variant
5. Create a base model (`models/block/<registry_name>.json`) referencing the appropriate custom
   parent model with off-state default textures
6. Add textures, lang entry per standard block process
7. Register in appropriate tab

No separate item model file is needed — the `"inventory": [{}]` variant in the blockstate
handles creative tab / inventory rendering.

The signal will automatically work with the existing controller and linker tools.

## Adding a New Sensor Type

1. Extend `AbstractBlockTrafficSignalSensor`
2. Create model/texture/blockstate/lang per standard block process
3. The tile entity (`TileEntityTrafficSignalSensor`) provides scan region configuration
4. Link to controller via the signal linker tools

## Data Persistence

All controller state is saved to NBT via `TrafficSignalControllerNBTKeys`:
- Operating mode and configured mode
- All timing parameters
- All circuit device lists
- Cached phase data
- Overlap configuration
- Fault state and messages

Legacy format upgrade is supported via `importPreviousNBTDataFormat()` for backward
compatibility with older saved worlds. A failed upgrade adds no circuits, keeps the old data in
the save, and is tried again when the chunk next loads.

Outside flash, each phase change marks the controller's chunk for saving, so its phase is saved
along with its heads' colours. `getUpdateTag` leaves the cached phases, the current phase and the
ring stage out of what clients are sent: only the server reads them.

## Advanced (Phase-Based / NEMA) Mode

`ADVANCED` mode is a full **NEMA dual-ring, dual-barrier actuated controller** (Econolite ASC-3
style), layered on top of the existing circuit system without changing `NORMAL` mode. Where `NORMAL`
services one circuit at a time, `ADVANCED` runs concurrent movements across two rings separated by
barriers, with per-phase timing, detection, recalls, coordination, and preemption.

### Concept

Standard 8-phase ring diagram:

```
        BARRIER A          BARRIER B
 Ring 1 | p1   p2     |   p3   p4
 Ring 2 | p5   p6     |   p7   p8
   p2/p6 = opposing through (major)   p1/p5 = their lefts
   p4/p8 = opposing through (minor)   p3/p7 = their lefts
```

One active phase per ring; the two active phases must be on the same barrier. Rings advance through
their sequence in lockstep and cross a barrier only together. With no demand the controller rests in
green on the coordinated phases.

### Phases overlay the existing circuits

A programmed phase (`TrafficSignalProgrammedPhase`) references an existing **circuit + movement**
(`TrafficSignalPhaseMovement`: THROUGH / LEFT / PROTECTED_LEFT / RIGHT / PED / PROTECTED). That
selects both the signal heads it drives and the sensor zone that calls it:

- THROUGH → through signals / sensor `standardTotal`
- LEFT / PROTECTED_LEFT → protected+left signals / sensor `leftTotal`+`protectedTotal`, or left
  signals / `leftTotal` only when the plan has a PROTECTED phase on the same circuit
- RIGHT → right signals / sensor `rightTotal`
- PED → pedestrian signals / pedestrian button request count
- PROTECTED → protected (bus/train/bike lane) signals / sensor `protectedTotal`

The movement ordinal is saved (phase `mv`, overlap output, preempt and priority triggers), so
PROTECTED was appended as ordinal 5 and 0-4 decode as they always have.

**The protected-lane movement (GitHub #297).** Before it, a circuit's protected heads and its
protected zone belonged to the left turn: a bus lane could only run with the left arrow. A
PROTECTED phase takes both for itself: it lights only the circuit's protected heads, only the
protected zone calls it, and the left phase on that circuit (and a LEFT/PROTECTED_LEFT overlap
output on it) drives and counts the left lane alone
(`TrafficSignalProgrammedPhasePlan.hasProtectedPhaseFor`). A plan with no PROTECTED phase on a
circuit is exactly as before; `ProtectedMovementRegressionTest` pins head colours and service
tick by tick for the standard dual ring, PPLT/FYA lefts and overlaps of every output against
traces captured before the change. Otherwise it is an ordinary phase: ring and barrier rules are
untouched, so it runs beside the same-barrier phases on the other ring, gets the same yellow and
red clearance, and goes red under a preempt unless the preempt's phase sets serve it. It is never
half of an FYA pair: `RingBarrierState.conflicts` ignores a permissive phase set on it, the FYA
lens and hold-flash logic stay left-only, and validation skips its permissive field. In flash it
claims the protected heads only when it has a FLSH override of its own; left at none, they keep
flashing with the left phase as before. Validation needs protected heads on its circuit, and a
left phase whose only heads were the protected ones now reports that it has none.

No new linking or sensor blocks — set circuits up as today (one circuit per approach recommended).

### Per-phase timing (NEMA)

`minGreen`, `passage` (vehicle extension / gap-out), `maxGreen` (max-out), `yellow`, `redClear`,
`walk`, `pedClear`, plus a `recallMode` (NONE / MINIMUM / MAXIMUM / PEDESTRIAN / SOFT) and a ped
recall flag. A green ends on max-out, or once min green is met and the phase has gapped out with a
conflicting call waiting (and ped clearance is done).

**Only demand that can actually be served next ends a green.** A call in the other ring on the same
barrier is a compatible movement and never ends this phase. A call on the *other* barrier does count
as conflicting demand — the max-green timer runs against it, as on a real controller — but while the
other ring is still working this barrier the barrier cannot cross, so terminating would only turn
this ring dark beside a green it does not conflict with. The phase is **held at the barrier** instead
(`RingBarrierState.barrierWaiting`) and ends the moment the other ring is done, which is what keeps
the ring 2 through green straight through a lead left's `1+6` → `2+6` change rather than dropping it
to red in between. Two rings that have both finished flag each other, so they cannot hold one another
and still go to yellow together. Coordination's own terminations — force-off and the coordinated
yield point — are timed against the cycle and are never held.

### Coordination

`TrafficSignalCoordinationPlan` adds FREE vs COORDINATED. Coordinated operation runs a background
cycle (cycle length + offset against world time, so multiple intersections sync), tiles the cycle
into per-phase **permissive windows** from the splits, barrier by barrier, force-offs non-coordinated phases at
their yield point (never truncating an in-progress ped clearance), and rests the coordinated phases
(default p2/p6) in green. A call **registers** only while its phase's window is open, but once
accepted it **sticks** (`RingBarrierState.windowAccepted`) until the phase is served, the demand
drops, or the phase is forced off — serving it takes real time (the mains' rest-in-walk ped
clearance alone can outlast a tight window), so re-gating each tick would erase the call
mid-sequence and the side street would never be served. An accepted call is only *started*
while the phase's **permissive period** is open, though (next section): a phase that could no
longer run its minimum green before its yield point waits for its next window instead.

#### Windows are laid out per barrier, not per ring

The rings cross a barrier together, so each barrier is one slice of the cycle both rings share
(`RingBarrierState.barrierSplits`, in the engine's crossing order). A barrier's length is the
**longer** of the two rings' split totals on it; the barriers are then scaled to tile the cycle,
and each ring's phases on a barrier are scaled to fill that barrier. A ring with no phase on a
barrier has no window there and simply waits at it.

This is what makes a coordinated **T intersection** work. With `1 + 2 + 4 / 6` on a 90 s cycle,
ring 2 has nothing on the side-street barrier and cannot total the cycle. Tiling each ring on its
own (the old behavior) gave phase 6 a window of the *entire* cycle, over the side street's time,
whatever split was typed. Now `φ6 = φ1 + φ2` puts phase 6's window on barrier A only. When both
rings do have phases on a barrier but their totals differ, the shorter ring's phases run longer
than typed and `findBarrierMisalignment` logs an advisory comparing the **typed** splits.

#### Splits include clearance — the yield point

**A split is the time a movement owns end to end: green *and* its clearance.** A phase therefore
terminates at its **yield point**, set back from its window end by its own yellow + red-clear, so
the *next* phase's green begins exactly at that phase's window start (`pastYieldPoint`).

The **permissive period** closes earlier still: at the yield point less what the phase needs once
it starts — its minimum green, plus any delayed green and red+amber, or its walk and pedestrian
clearance when it would start with a walk (`RingBarrierState.startableIn`). That is NEMA/ASC-3
practice, and it is what guarantees that a phase which starts is never cut short at force-off: it
is simply not started that late. The one rule is applied everywhere a call can turn into a green
(issue #340):

- **Acceptance** (`acceptanceOpen`): a call arriving after the period has closed is not accepted
  this cycle, so it does not hand the phase a standing call into the next one.
- **Starting**: an accepted call whose period has closed by the time a ring could reach it is not
  called; the acceptance stands and the phase is served at its next window start.
- **Phase next** (`commitConflictingCalls`) commits only calls that will still be startable when
  the terminating phase has cleared.
- **The coordinated yield** yields only to a call startable once its own clearance is over, at
  its yield point and at a waiting phase's window opening (`conflictingWindowOpening`) alike.
  Yielding to a call that has missed its period served nobody, and the coordinated green went
  green, yellow, red and green again. With a lead left in the coordinated ring and nothing on the
  other barrier, that happened at the through's yield point every cycle, a barrier away from the
  left's window, which read in game as the left never being served (issue #339); the left is
  served at the start of its own window, where the through's window-opening yield brings it in.

Before this a call accepted late in its window was started after the coordinated phase had
cleared for it, past its own yield point, and force-off ended it the moment its minimum green was
up: the green arrow ran a bare minimum and the left's clearance overran its split into the
coordinated phase's time. A split too short to hold the phase at all (an over-subscribed split,
which `findSplitShortfall` reports) keeps the old rule, open up to the yield point, so a ring that
arrives a tick late cannot starve it.

Both are measured as a position *within the window* rather than against `windowEnd` directly — the
last window on the last barrier ends exactly at the cycle wrap, where a plain `localCycle >= windowEnd`
test can never be true. Positions wrap, so a phase being served late (outside its window, on a sticky
accepted call) is past its yield point and force-offs at once. Min green is still guaranteed
(`terminate && minMet`), and a split configured shorter than its own clearance keeps a one-tick
acceptance sliver rather than starving.

A phase can also be reached *before* its window opens, and that one is legitimate: a ring does not
wait out the split of a phase nothing called — it skips the slot and starts the next phase at the
barrier. `effectiveWindowStart` therefore walks a phase's window start back over the phases ahead of
it in its ring that were not served this window instance, so a through whose lead left never got a
call owns that left's time instead of counting as "outside its window" for the whole of it (which
force-off'd it the instant it met min green, or left the ring dark because its call was never
accepted). The yield point itself does not move: it is always `windowEnd - clearance`.

> **Behavior change for existing worlds:** splits previously behaved as if they were all green, so
> every phase overran its window by its clearance. Side-street greens are now shorter by their own
> yellow + red-clear. If a split was tuned to the old behavior, add the clearance to it.

#### Offset correction — the coordinated phase dwells

The local cycle is a perfect clock derived from world time, but it used to be only a *gate*, never
a *target*: nothing steered actual operation back onto it, so once a controller was knocked off
(preempt, reload, mode change) it stayed off. In-game this read as signals that get out of sync and
never catch up.

The coordinated phase now has a yield point of its own, budgeting the pedestrian clearance it still
**owes** (a ped recall has usually finished by then; a phase resting on WALK recycles its walk and
still owes all of it) plus yellow and red. That single point does both jobs:

- **It stops the phase yielding early.** Until the yield point, ordinary gap-out/conflict
  termination cannot take the coordinated phase off green — it holds *past max green*, which
  coordinated phases are already exempt from, rather than giving the time away and shifting the
  rest of the cycle.
- **It makes the phase dwell to recover.** A coordinated phase that finds itself outside its own
  window holds green until the yield point comes round again (`coordYieldReached`). This is
  **add-only** correction: the coordinated phase absorbs the entire error by running long, and no
  side-street split or pedestrian interval is ever shortened to catch up.

Whether the yield point has been reached is measured **from the start of the green**, not from
where the cycle sits now. An instantaneous comparison cannot separate a green that started on time
and has just crossed its yield point (terminate now — it may have crossed between two sparse ticks)
from one that only just started well beyond it because the cycle is out of alignment (dwell).

**A coordinated green outside its window is not always late.** After an *early return* (a side
street that gapped out) the coordinated phase comes up early, and the time it is filling can be a
conflicting phase's window still ahead of it — typically a lead left at the top of the cycle.
Dwelling to its own yield point there held the left's accepted call to the far end of the window,
so the left ran straight after the side street every cycle. So a coordinated phase outside its own
window also yields when a waiting conflicting phase's window is about to open, set back by its
clearance so that phase starts at its window start (`conflictingWindowOpening`). The decision is
latched on the ring (`coordYieldFor`) so min green or a pedestrian clearance cannot make it miss the
point, and the target is committed as the phase-next call because its window has not accepted it
yet. Only windows still ahead count; an already-open window is left to the dwell, and inside its
own window the coordinated phase still never yields early.

**One service per window.** A non-coordinated phase is served at most once per occurrence of its
window (`servedWindow`, keyed by `windowInstance`). A recall phase that gapped out early otherwise
re-registered its call for the rest of its window: a standing side-street call that kept the idle
ring from returning to the phases ahead of it on the other barrier.

Note the consequence when reading a running controller: while recovering, the coordinated phase's
green *starts* late and spans the top of the cycle. What defines correct coordination is that the
coordinated phase is **green at the offset** (the green band) and that the side street **starts at
its window start** — not that the coordinated green begins at the offset.

### Preemption

`TrafficSignalPreempt` table (railroad > emergency-vehicle > transit priority). A preempt is called
by a circuit's sensor zone, or by the circuit's **preempt detectors** (below), and overrides
normal/coordinated operation: **enter** (clear conflicting greens, yellow then all-red) → **track
clear** (serve the track-clearance phases) → **dwell** (hold the dwell phases until the call drops
and min-dwell elapses) → **exit** → resume.

#### The preempt detector

`BlockPreemptDetector` (`csm:preempt_detector`) is the small black optical head real intersections
mount on top of the mast arm: it sees an approaching emergency vehicle's emitter long before the vehicle reaches
the stop bar, where a sensor zone would first see it. It is linked to a circuit with the Signal
Link Tool like a sensor, and a preempt whose **Trig MOV** is set to **DET** fires while any of that
circuit's detectors is called (`TrafficSignalPreempt.triggerOnDetectors`, NBT `td`; the sensor
summary carries the count as `getPreemptDetectorCalls()`). A DET preempt ignores ordinary vehicles
in the zone, and a zone preempt ignores detectors.

A detector is called by:

- **an emitter it can see**, from Core's `CsmPreemptSources`. Roads names no vehicle mod: a module
  that knows about vehicles registers an `ICsmPreemptSource` (CSM: Vehicles does, for Immersive
  Vehicles). The emitters are collected once a world tick for every detector, and a detector sees
  one when it is within its range (60/120/200/300 blocks, right-click to step), inside its cone
  (10/20/35 degrees either side, sneak-right-click), and pointed at the detector within 45 degrees,
  so a vehicle that has passed through and drives away calls nothing. With no source registered the
  detector does not tick.
- **redstone**, which is how a fire station's alert relay holds the road for its trucks. The
  stored flag (`pw`) is set by a neighbour change, but a standing call is checked against the
  redstone actually reaching the detector each time the controller reads it (only while the
  detector and its neighbours are loaded), so it ends with its source even when no block update
  reaches the detector, and a `pw:1` written by `/blockdata` or saved with the chunk ends at the
  next read (issue #319).
- **a test call**: NBT `tst` in ticks (`/blockdata x y z {tst:200}`, a 10 s call) starts at the
  controller's next read and ends by itself, like a vehicle passing; what is left of it is saved.

It looks the way it faces: place it on top of the arm over the approach it serves, facing up that
approach. Its model (`gen_preempt_detector.py`) stands in the cell above a thin traffic pole on a
square mount stub reaching 4 px down to the pole's top (or into a full block below), with a
half-size head, lens, connector and sun-shield fin above it. A clamp drawn round the pole never
matched its round contour, and a full-size head read far too big on an arm. It has no lamp of its own (an early version had a small one underneath, too
small to see): the confirmation light is the preemption beacon.

**The preemption beacon** (`tlpreemptbeacon`, Traffic Accessories) is the confirmation light. It
lights for redstone, as it always has, and for a controller: linked to a circuit with the Signal
Link Tool (`SIGNAL_SIDE.PREEMPT_INDICATOR`, the circuit's `pib` list), it is lit while a preempt
triggered from that circuit runs, entry to exit (`RingBarrierState.getActivePreemptTriggerCircuit`).
The controller writes each beacon's `TileEntityTrafficBeacon.controllerLit` only when that circuit
(or its type) changes or a device is linked or unlinked, and the beacon shows POWERED while either its controller
or redstone says so (`BlockPreemptBeacon.showPower`). Unlinking one darkens it. Preemption runs in
ADVANCED mode only, so in any other mode a linked beacon answers redstone alone. Its bracket clips
to the side of a pole: facing the approach, it sits in the cell beside the mast pole.

**Arm-mounted confirmation lights** (`BlockPreemptConfirmationLight`, a preemption beacon in all
but its model, lens and flash): a white and a blue PAR lamp in a yoke, facing the approach and
flashing once a second, and a red 360 degree dome with the beacon's double flash. They stand on the
detector's mount stub on top of a thin pole (`gen_preempt_detector.py` writes their models, whose lens
boxes the class's must match) and face the player placing them, never up, though they are placed
onto the top of an arm.

**Span wire versions (#321).** A junction strung on span wire has no arm to stand them on, so
each of the four has a version that hangs from the wire: `preempt_detector_span`
(`BlockPreemptDetectorSpan`, Traffic Signals tab) and `preempt_confirm_par_white_span`,
`preempt_confirm_par_blue_span`, `preempt_confirm_dome_red_span`
(`BlockPreemptConfirmationLight.SpanHung`, Traffic Accessories, beside the arm ones). Each is a subclass of the
arm-mounted block, so the tile entity, linking, detection, flash and lighting are the arm one's
code, unchanged. All they add is `IPreemptSpanHung` (an `ISpanWireHangable`), their own model and
box, and, for the lights, their own lens boxes (`*_SPAN_*` in `BlockPreemptConfirmationLight`).
They hang the way a sign does (`SPAN_WIRE_SYSTEM.md`, "How a payload hangs"): placed in the cell
directly under a span wire mount (`tlitevertwiremount` or `tlitehorzwiremount`), at whole-block
height, with the mount's drop coming down to the top of their cell (`getSpanHangerTopY`). Their
models (`gen_preempt_detector.py`, `<name>_span`) are the arm devices without the stub, raised so
the top is at 11.8 px, on a collar and a pipe up to the top of the cell; the PAR lamp hangs in its
yoke turned over, the detector and the dome from their caps. They are powered, so the mount shows
its conductor coil. Facing is as on the arm: the detector looks the way it faces and the lights
face the player placing them.

By command, under a mount at `x y+1 z` (detector metadata is the horizontal index, south 0, west
1, north 2, east 3; the lights' is the facing index, north 2, south 3, west 4, east 5):

```
/setblock x y z csm:preempt_detector_span 2
/setblock x y z csm:preempt_confirm_par_white_span 2
/setblock x y z csm:preempt_confirm_dome_red_span 2
```

**Pole-side versions (#338).** A junction whose heads stand on corner posts or pedestals has
neither arm nor wire, and the arm-top devices stacked on a bare pole tip sat above and behind the
heads. So each of the four also clamps to the side of a vertical pole: `preempt_detector_pole`
(`BlockPreemptDetectorPole`, Traffic Signals tab) and `preempt_confirm_par_white_pole`,
`preempt_confirm_par_blue_pole`, `preempt_confirm_dome_red_pole` (`BlockPreemptConfirmationLight.PoleMounted`,
Traffic Accessories). As with the span versions each subclasses the arm block, so the tile entity,
linking (Signal Link Tool, DET on the PREEMPT screen, `td`, `tst`, redstone), detection along its
facing, flash and lighting are unchanged; they add `IPreemptPoleMounted`, a model, a box and, for
the lights, the `*_POLE_*` lens boxes in `BlockPreemptConfirmationLight`. Place one on the face of
the pole that looks up the approach: it stands in the cell in front of the pole facing that way
(`IPreemptPoleMounted.placementFacing` takes the clicked face), on a bracket that runs back into
the pole's cell and ends in a clamp band round its centre line, sized for the thin pedestal pole
and hidden inside a thicker one, the way the GridSmart bell camera mounts. Their models
(`gen_preempt_detector.py`, `<name>_pole`) are the arm devices without the stub, raised 5 px.
The confirmation lamp is a separate pole-side light a cell above or below the detector on the
same pole, linked to the same circuit, rather than a lamp built into the detector: the detector
links as a sensor and the light as a preempt indicator, and one block cannot be both. By command,
with the pole at `x y z+1` and the device facing north:

```
/setblock x y z csm:preempt_detector_pole 2
/setblock x y+1 z csm:preempt_confirm_par_white_pole 2
```

**The red ones answer every approach.** The beacon and the red dome
(`BlockPreemptBeacon.isLitForAnyEmergencyPreempt`, true for both, false for the white and blue PAR
lamps) are also lit while an emergency-vehicle preempt triggered from *any* of the controller's
circuits runs (`RingBarrierState.isActivePreemptEmergency`), so every approach sees that an
emergency vehicle has the intersection. A railroad or transit priority preempt still lights only
its own circuit's lamps, and the white and blue lamps still confirm only their own approach.

A **transit** emitter (a bus) is a separate call (`isTransitCalled()`, counted as
`getTransitDetectorCalls()`): it never calls a preempt and never lights the lamp. It calls ADVANCED
mode's transit signal priority when its trigger is DET, and with the **Transit Queue Jump add-on**
(`SIGNAL_SIDE.QUEUE_JUMP`, one section showing the white vertical transit bar) under a head on the
transit phase's circuit, a granted call lets the bus leave a few seconds before the general green.
See `ADVANCED_MODE_ASC3.md` §5d.

### Programming GUI ("CSM ASC-3")

A front-panel-style GUI (`AdvancedSignalControllerGui`) with an amber LCD, keypad, and status LEDs,
opened from the **ASC-3** button in the visual editor (or by an op/creative player clicking the
controller block). Screens: STATUS (overview + ring diagram), TIMING (per-phase intervals), MAP
(phase→circuit/movement/recall/ped), COORD (coordination, and the four time-of-day patterns),
PREEMPT, TSP (transit signal priority), ACT (actuation), OVL (overlaps) and HELP. "Load Std
8-Phase" auto-assigns phases to circuits by approach facing, and asks for a second click when there
is a plan to overwrite. A typed value is saved by ENTER and by leaving its field, tab or panel. Edits travel via `AdvancedSignalControllerConfigPacket` →
`TileEntityTrafficSignalController.applyAdvancedConfig()`.

### Implementation

- `RingBarrierState` — the per-tick dual-ring/barrier state machine (transient; rebuilt on load).
- `AdvancedPhaseBuilder` — turns ring state into a `TrafficSignalPhase` (reusing overlaps + apply).
- `TrafficSignalProgrammedPhasePlan` — phases + ring sequence + coordination + preempt table +
  transit priority; NBT under key `tcAdv`, written only when an advanced plan exists. Coordination
  is **four** patterns indexed by time-of-day slot rather than one, with slot 0 being the plan a
  controller has always had — see `ADVANCED_MODE_ASC3.md` §5c and §5d. A pattern can also omit
  phases and turn overlaps off, so one junction runs two schemes by time of day (§5c, "Phases a
  pattern omits").
- The controller dispatches `ADVANCED` directly in `onTick` (like the detection modes); a
  misconfigured plan enters fault state with a descriptive message.
- **Leaving a faulted `ADVANCED` by changing mode.** A fault normally blocks every manual mode
  change (`switchMode`, `setModeByOrdinal`) until it is cleared with the signal changer tool.
  `ADVANCED` is declared last, so cycling modes lands on it on the way back round to `FLASH`, and
  an unprogrammed controller faults on that very first tick. Clearing the fault restores the
  configured mode, which faults again, so a player cycling modes used to be stuck on `ADVANCED`
  for good (issue #204). The plan-validation fault is therefore the one fault a manual mode change
  clears: leaving `ADVANCED` removes its cause. `isInAdvancedPlanFault()` recognises it by
  derivation — configured mode `ADVANCED` and the persisted fault message equal to the plan's
  current `validate()` error (a never-programmed controller is judged on the default plan, which
  is not created as a side effect) — so it needs no extra NBT and still works after a reload.
  Matching the exact message is what keeps the conflict monitor's fault below, a missing-signal
  fault or any other mode's fault blocking a mode change exactly as before, even while the plan
  also happens to be invalid. Sneak-clicking onto an unprogrammed `ADVANCED` says the plan needs
  programming and that the next sneak-click moves on.

**Current limitation:** left movements display protected-or-red; permissive flashing-yellow (FYA)
arbitration within ADVANCED mode is a planned refinement. Live runtime status (active phase /
countdown) is not yet synced to the GUI, so STATUS shows the program overview rather than a live
countdown.

## Clearance Guarantee & Conflict Monitor (MMU)

**Invariant:** in `NORMAL` and `ADVANCED` modes no vehicle signal ever goes from GREEN or FYA
straight to RED — a yellow interval always sits in between. (Ramp-meter modes are exempt by
design; a mode change, a fault, a power loss and the entry to the start-up flash are not phase
progressions and are not subject to it: the heads go to flash or dark at once.)

The controller enforces this like a real malfunction management unit:
`TileEntityTrafficSignalController.onTick` runs
`TrafficSignalControllerTickerUtilities.findSkippedClearance(previousPhase, newPhase, circuits)`
before applying every automatic phase progression. If any head would skip its yellow, the
controller **enters fault state** with a message of the form
`Skipped yellow clearance at BlockPos{…}: FYA -> RED (YELLOW_TRANSITIONING -> RED_TRANSITIONING)`
instead of displaying it. States are compared after `TrafficSignalPhase.resolveVehicleSignalStates()`
(so dual-member bimodal heads are judged on what they display); beacon and pedestrian-beacon
heads are excluded (they use the same colour slots for flash / wig-wag). A hit is a controller
bug, not a configuration problem — report it with the message.

Rules the phase builders follow so the monitor never trips:

- **Transitions** (`getYellowTransitionPhaseForUpcoming` / `getRedTransitionPhaseForUpcoming`)
  carry every green/FYA head through yellow; FYA heads stay FYA only when the upcoming phase
  also has them FYA.
- **Lead pedestrian interval** (`getLpiPhaseForUpcoming`) holds *newly* green/FYA heads at red
  but leaves continuing indications alone: green stays green, FYA stays FYA, off stays off.
  (Historically it forced every upcoming FYA to red, which produced FYA→red→FYA blips whenever
  the controller recycled to the same circuit's phase with peds walking.)
- **Overlaps on transition phases** (`getTransitionPhaseWithOverlapsApplied`) are
  non-demoting: a target follows the most permissive of its sources and is never dropped past a
  clearance step (a red source no longer forces a mid-yellow or own-green target to red). The
  transition builders already carry overlap targets because both the current and the upcoming
  phase have overlaps applied.
- **All-red-end redirects**: when demand changes during clearance and the ticker would redirect
  to a different green phase than the one the transitions were built against, the redirect is
  only taken if it passes `findSkippedClearance`; otherwise the stored upcoming phase is used.
- **Direct rebuild/recall applications** are guarded by `hasVehicleSignalConflict`.
- **A WALK is never cut** by either of the two above: `cutsWalk` finds a pedestrian head that would
  go from WALK to DON'T WALK in one step (a turn arrow coming up under recall ends the overlapped
  walks it crosses). Recall then runs the flashing don't walk first; a redirect falls back to the
  stored phase.
- **No-turn blankout signs** share the walk list while lit, but are not pedestrian heads. The
  flashing don't walk and the lead pedestrian interval take `blankoutSigns(circuits)` and ignore
  them when deciding whether an interval is needed; a lit sign stays lit through one.
- **Queue jump heads** are listed as off in every cached phase and in the detection modes, so a
  lit transit bar goes dark on a fault or a mode change.
- **A circuit of solid left arrows alone (#289).** Its through phase turns no vehicle head green,
  only walking the other circuits' pedestrians, and NORMAL used to land in it three ways, each a
  junction frozen for as long as a car sat in a left bay: two cars (one each way) out-counted
  either direction as through demand; recall rebuilt a held arrow as the circuit's default, so
  the arrow and the empty phase alternated; and the no-demand redirects at the end of a
  clearance went back to that default. Now `throughPhaseServesVehicles` keeps a circuit with no
  through, right, flashing or protected head out of the through candidates, recall rebuilds a
  held turn or directional phase (`ALL_LEFTS`, `ALL_EAST`...) as itself, a redirect never goes to
  a phase that greens no vehicle (`servesAnyVehicle`), and a turn or directional phase with no
  demand anywhere clears to circuit 1's throughs (or, if the redirect at the end of the clearance
  finds its own circuit's throughs serve someone, rests there) instead of holding the arrow.
- **Recall yields at max green to a waiting car on another circuit.** Demand ties go to the circuit
  already running, so a car standing on a left bay's sensor held its arrow while the side street
  waited behind it; once max green is up, any vehicle on another circuit's sensors now ends the
  recall. Pedestrian requests are left out (they rank as demand of their own). The phase that
  follows is the best call ranked with the running circuit left out
  (`getUpcomingPhasePriorityIndicator(..., excludedCircuit)`), not the next circuit's default:
  that default, on a circuit of left arrows alone, greens nothing, and the running circuit came
  straight back, so waiting lefts were never served again (#292). For the same reason the
  flashing don't walk recycle and the all-red-end redirect no longer send a change back to the
  running circuit while a vehicle waits on another one.
- **Opposed left arrows alone run together (#292).** A circuit of solid left arrows alone that
  face one opposite pair (east and west, or north and south) with a car at both gets `ALL_LEFTS`
  (`opposedLeftCalls`), both arrows green; the same-direction guard otherwise left it only
  the directional phases, one arrow at a time. A single call still gets its own direction's
  phase, and a circuit with throughs, or with crossing arrows, keeps the guard. A bay's car counts
  in its sensor's main zone as well as its left zone: one sensor a bay is usually drawn with the
  zone tool's default, the main zone, so its car is standard demand at the sensor's facing. The
  first fix counted the left zone alone and missed every such bay; traced in game, the ranking
  saw `std[E1 W1] left[0]` and picked `ALL_WEST`, one arrow.
- **ADVANCED**: `RingBarrierState.enforceOutputClearance` is an output-stage clearance for the
  statelessly-computed layers (programmed overlaps' trailing green, `-GRN/YEL` modifiers, FYA
  overlays, preempt entry). Any head that was GREEN/FYA in the last applied phase and would be RED
  is held at solid yellow for the plan's longest programmed yellow, then released to red; a head
  that goes green/FYA again while held is released immediately.
- **ADVANCED overlap holds**: `RingBarrierState.computeOverlapIntervals` keeps a vehicle overlap
  green straight through a parent phase's clearance when the phase its ring serves next on the
  barrier is another of that overlap's included phases (`holdsBetweenIncluded` —
  `ADVANCED_MODE_ASC3.md` §4a). That adds no way to *end* a green, so the invariant is untouched:
  the hold only ever makes a green longer. The case to watch is a hold that ends because the plan
  changed under it (the phase skipped or disabled, a preempt taking the intersection), and that
  falls to the enforcer above — the head was green in the last applied phase, so it is given its
  yellow before red rather than snapping.
- **ADVANCED runtime cold start**: `TileEntityTrafficSignalController.advancedRuntime` (the
  `RingBarrierState`) is `transient` — it is not written to NBT — while `currentPhase` (the last
  *displayed* phase) is. So every chunk unload/reload or server restart rebuilds the ring engine
  from scratch, and a new engine starts at the plan's first barrier
  (`RingBarrierState.firstBarrier`), independent of whichever circuit was actually green when the
  world was saved. Started over that display it snapped heads straight from green to red and
  brought a conflicting movement up in the same tick (issue #445), and so did the engine rebuilt
  by a controller reset. So the controller never starts a new engine over a live display: a
  reload, and a reset on a running ADVANCED controller, go through the start-up flash first
  (`TrafficSignalStartupFlash.restartsThroughFlash`) and come up on the rest phases. The former
  `advancedRuntimeColdStart` exemption from the conflict monitor is gone: a new engine has
  nothing on display to be judged against, and one that had would be a real fault. A plan
  rewritten into a *running* controller's NBT (`/blockdata`) is not a cold start: the engine is
  restarted through an entry clearance from the phase on display, under the conflict monitor
  (`RingBarrierState.beginAfter`; see ADVANCED_MODE_ASC3.md, "Rewriting the plan of a running
  controller").

## European Vehicle Heads

Preset `BlockControllableSignal`s in the European housing, hood and lens
(`TrafficSignalBlocks.europeanSections(type)`: red, amber, green of one legend), each mirroring the
side and layout of its US counterpart, so they link and behave exactly as those do:

| Block | Side | Lenses |
|---|---|---|
| `controllableeurosignal` | THROUGH | 3 x 300 mm ball |
| `controllableeurosignal200` | THROUGH | 3 x 200 mm ball |
| `controllableeurosignal300200` | THROUGH | 300 mm red, 200 mm amber and green |
| `controllableeurosignalleft` / `right` / `ahead` | LEFT / RIGHT / THROUGH | 3 x 300 mm masked arrow |
| `controllableeurosignalbike` | PROTECTED | 3 x 200 mm bicycle (the bike lens, as on US heads) |
| `controllableeurosignalrepeater` | THROUGH | 3 x 100 mm ball, the low pole-mounted repeater |

Every appearance setting can still be changed per section with the head configuration tool; the
presets only choose the defaults. The housing ends at the block's back face like the standard one,
so the existing backplates (black/white is the usual European contrast board) and mounts fit
without a European family of their own. Inventory icons use the opaque lens textures
`gen_euro_lenses.py` writes to `shared_textures/euro_*_item`.

## European Pedestrian Heads

Three ordinary signal heads (`BlockControllableSignal`) that report `PEDESTRIAN`, so the link tool
puts them in a circuit's pedestrian list like a crosswalk signal: `controllableeuropedsignal`
(200 mm), `controllableeuropedsignalflashinggreen` (200 mm) and `controllableeuropedsignal4inch`
(the 100 mm repeater mounted low on the pole). Each is two sections, a standing red figure over a
walking green one (`TrafficSignalBulbType.PED_STANDING` / `PED_WALKING`, appended; atlas cells
76-79, one drawing each whatever the section's style or colour, from `gen_euro_lenses.py`), in the
European housing, hood and lens. Linked as pedestrian signals they take walk as green, don't walk
as red, and the pedestrian clearance as **yellow**, which a red/green head has no lens for.
`BlockControllableSignal.PedestrianClearance` decides what it shows instead:

| Clearance | Shown | Where |
|---|---|---|
| `STEADY_RED` | the red figure, steady | most of Europe |
| `FLASHING_GREEN` | the green figure, flashing until the red comes on | some countries |

The lighting goes through `shouldLightBulb`, and the flashing through a new head hook,
`AbstractBlockControllableSignalHead.shouldFlashBulb(colorState, bulbColor)` (default false),
which the head tile entity ORs with the section's own flashing flag. They are dark in flash mode
(`doesFlash` false). Their inventory icons use opaque copies of the lit lenses
(`shared_textures/euro_ped_*_item`), since the two-section item model paints its body from a corner
of the lens texture.

## Red+Amber Before Green

The European indication that a red is about to change: red and amber together for a moment,
then green. A per-controller option, **off by default** (`redAmberTime`, NBT `tcRaT`, written
only while on), so a controller runs the US sequence unless someone asks for this. The config
GUI cycles it Off / 1 s / 2 s (Germany uses 1 s, the UK 2 s; NORMAL ticks once a second, so finer
steps would not take effect); the visual editor takes any value up to 3 s in its **R+A** field
and draws the interval before each green in the cycle bars. Copy/paste carries it, including
"off".

**On the head it is a flag, not a colour.** `COLOR` (4 values) times `FACING` (4) fills all 16
metadata values, so red+amber is `COLOR=RED` plus the tile entity flag `rAm`, exactly as the
flashing yellow arrow is green plus `fya`. The head lights every section its block would light for
red or for amber (`shouldLightBulb`), so a block's own colour mapping is respected. Everything
that reads the block colour, the conflict monitor included, sees red; a head with no tile entity
just shows red.

**In a phase it is a list and a pseudo-indication.** `TrafficSignalPhase` carries
`redAmberSignals` (NBT `raS`, only when non-empty) and resolves them as `INDICATION_RED_AMBER`,
ranked GREEN > FYA > YELLOW > RED+AMBER > RED > OFF. `apply()` writes it through
`changeSignalColor(..., redAmber)`; the plain overloads clear the flag, so any other colour write
ends it. Both clearance checks (`findSkippedClearance` and ADVANCED's `enforceOutputClearance`)
ask `TrafficSignalPhase.isRedIndication`, which counts red+amber as red: comparing against red
alone would let a green go straight to red+amber unnoticed.

**NORMAL mode: a wrapper phase**, built like the lead pedestrian interval. Whenever the ticker
chooses a green that turns a vehicle head green that was not already green or flashing,
`maybeWrapWithRedAmber` puts a `RED_AMBER` phase in front of it (applicability appended to its
enum): the newly green heads show red+amber, heads that keep their indication keep it, a newly
permissive FYA is held red, and a walk that is not already walking (from an LPI) waits for the
green. When the red+amber time is up the ticker applies the wrapped green, so its min and max
green start when the green does. The release itself is never wrapped, nor is any clearance, the
all-red or the LPI.

**ADVANCED mode: a ring stage after delayed green.** `startGreen` arms red+amber; the GREEN case
holds the green, max, gap-out and force-off clocks while it runs, after any DLY GRN, then rebases
them. `describe()` reports the movement as RED with `redAmber` set and `applyServed` lists those
heads as red+amber, so overlaps, FYA lenses and the output clearance stage all treat them as red.
The walk starts with the green unless a leading walk is already running. The overlap lead-green
prediction and the coordination split advisory both add the red+amber time. Preemption greens do
not get it.

Not covered: requestable (HAWK and pedestrian) controllers, the flash-exit straight to primary
green, and vehicle overlaps in ADVANCED (an overlap follows its parent's green, so it goes red to
green without red+amber).

## Green Flash Before Yellow

The last moments of a green flash before the yellow, as in Mexico (and Austria and its
neighbours). A per-controller option, **off by default** (`greenFlashTime`, NBT `tcGfT`, written
only while on). The config GUI cycles it Off / 2 s / 3 s / 4 s (Mexico uses 3 s); the visual
editor takes any value up to 5 s in its **G Flash** field and draws it as the light green end of
each green in the cycle bars. Copy/paste carries it, including "off". It is independent of
red+amber: either, both or neither.

**The flash is part of the green, not time added to it.** Under actuation nobody knows when a
green will end until the controller decides to end it, so the decision is brought forward by the
flash time instead: min and max green (and, in ADVANCED, the coordinated yield point and
force-off) are judged that much sooner, the green then flashes out the flash time and the yellow
starts when it would have without it. A green that maxes out, or gaps out at its minimum, is
exactly as long as before. Once the flash starts the decision is final: demand that comes or goes
during it changes nothing. A gap-out later in the green still ends with the full flash, since a
gap-out is an extension anyway. Pedestrian clearance runs before the flash, so with the flash on
the walk ends that much earlier.

**On the head it is a flag, not a colour**, like red+amber: `COLOR=GREEN` plus the tile entity
flag `gFl`, and every section the head lights for green flashes on the head's own flash pattern.
Everything that reads the block colour sees green; a head with no tile entity shows a steady green.

**In a phase it is a list and a pseudo-indication.** `TrafficSignalPhase` carries
`flashingGreenSignals` (NBT `fgS`, only when non-empty) and resolves them as
`INDICATION_FLASHING_GREEN`, ranked GREEN > FLASHING GREEN > FYA > YELLOW > RED+AMBER > RED > OFF.
`apply()` writes it through `changeSignalColor(..., greenFlash)`; the shorter overloads clear the
flag. Both clearance checks count it as green through `TrafficSignalPhase.isGreenIndication`, so
a flashing green straight to red faults like a green would.

**NORMAL mode: a wrapper phase in front of the yellow.** Whenever the ticker builds a yellow that
takes a vehicle head off green, `maybeWrapWithGreenFlash` puts a `GREEN_FLASH` phase (appended to
the applicability enum) in front of it: those heads flash green, a flashing arrow or dark section
the yellow ends keeps what it showed, and everything else, walks included, already shows what the
yellow shows. When its time is up the ticker applies the yellow. With pedestrians on the green the
order is walk, pedestrian clearance (vehicles steady green), green flash, yellow. A dedicated
pedestrian phase has no vehicle green and is not brought forward.

**ADVANCED mode: a ring stage at the end of the green.** When a ring decides to terminate it sets
`gfActive` instead of going yellow; the GREEN case then waits out the flash and goes yellow.
`describe()` reports the movement as GREEN with `flashingGreen` set and `applyServed` lists those
heads as flashing green. A flashing ring no longer counts as working its barrier, so a held
companion ring ends with it rather than after it. Preemption clearances do not flash.

Not covered: requestable (HAWK and pedestrian) controllers, the preemption clearance, and vehicle
overlaps in ADVANCED (an overlap follows its parent's green steadily, then its yellow).

## European Push Button

`controllablecrosswalkbuttoneuro` (pedestrian) and `controllablecrosswalkbuttoneurobike`
(bicycle), `BlockTrafficSignalAPSEuro` over the ordinary APS: linked as a pedestrian
accessory, with the APS's locator, press and walk sounds and the same request count. What it adds
is the **request lamp**, the yellow LED panel that lights on a press and stays lit until the walk
("Signal kommt"). The request count is server-side only, so the lamp is its own flag on
`TileEntityTrafficSignalAPSEuro` (`rqL`, written only while lit): lit while a request is held and
the button is not on walk (`COLOR` green), updated every tick and on the press itself, synced only
on change, and drawn through the `requested` actual state picking the lamp texture. The stored
state always has it off.

Sound scheme `TrafficSignalAPSSoundSchemes.EURO` (append only; the index is saved per button):
"European Rapid Tick", a mechanical click as the locator (once a second, the global APS beat) and
as the press confirmation, and for the walk the same click at 10 Hz. Unlike the US rapid ticks
there is **no pause between loops**: the walk file is exactly one walk cycle (20 ticks, ten clicks
100 ms apart), so the server's replay at each cycle boundary runs the tick on unbroken. The click
is cleaned from a field recording by `gen_euro_button_sounds.py`; then "Audio Disabled".

Model and textures from `gen_euro_push_button.py`: a blue ribbed box with navy caps, about 300 mm
(75% of a block-tall authoring, standing 1.5 px off the ground), the zebra chevron, a pointing
hand, the walker or bicycle and a signal mark down the front, the lamp under them.

## European Signals Demo World

`dev-env-utils/scripts/build_euro_signals_demo.py` builds a flat world named "Euro Signals Demo"
with everything above in use: a gallery of every European head (the presets, an anthracite head, a
US head with European lenses, the pedestrian heads and an anthracite RRFB) cycling red,
red+amber, green, flashing green, amber on one NORMAL controller; a German junction (NORMAL,
red+amber, heads at the stop line with a 100 mm repeater, steady red pedestrian clearance); a
Mexican one (ADVANCED, US heads, 3 s green flash, flashing green pedestrian clearance); and an
Austrian one (ADVANCED, red+amber and a 4 s green flash). Measured on it (2026-10-13): Mexico
12 s green, 3.0 s flash, yellow at its 15 s max; Austria 1.0 s red+amber, 11 s green, 4.0 s
flash, yellow at 15 s; the pedestrian clearance ends before its street's flash.

Pedestrian heads are linked differently in the two modes: NORMAL walks a circuit's pedestrian
heads while the *other* circuit is green (they are listed under the street they cross), ADVANCED
walks them with their own circuit's phase. The script lists them accordingly.

## Known Considerations

- Sensors detect `EntityPlayer` and `EntityVillager` as vehicle proxies -- there are no
  actual vehicle entities in vanilla Minecraft.
- Phase caching (`TrafficSignalPhases`) is recomputed on controller reset. If phases seem
  stale after modifying circuits, trigger a reset.
- Signal color changes are block state updates, which means each change triggers a block
  update on all nearby clients. Large intersections with many signals changing simultaneously
  could have minor performance implications.
- The controller only ticks server-side (`doClientTick()` returns false).

## Shader-Compatible TESR Rendering

Every CSM TESR (traffic signals, beacons, message signs, blankout boxes, lane-control
signals, crosswalk signals, emergency lights, fire-alarm strobes, thermostats, the dynamic
mount kit and cover, etc.) draws its untextured colored geometry through a single
shader-safe pattern so OptiFine/Iris shader packs don't break the fixed-function rendering
the mod historically relied on. The shared emission helpers live in
`codeutils/RenderHelper.java`; `trafficsignals/TileEntityTrafficSignalHeadRenderer.java` is
the reference implementation.

### Why fixed-function TESR rendering breaks under shaders

The old pattern drew geometry with `DefaultVertexFormats.POSITION_COLOR` (no UV, no
lightmap), called `GlStateManager.disableTexture2D()` to skip texture sampling, set global
fixed-function lightmap state via `OpenGlHelper.setLightmapTextureCoords(...)`, and
sometimes used `GL11.glColor4f` instead of per-vertex color. That works in vanilla because
the fixed-function pipeline honors all of it. A shader pack's `gbuffers_*` programs replace
fixed-function entirely and instead:

1. **Always sample whatever texture is currently bound** — `disableTexture2D` is ignored.
   With the block atlas left bound, undefined UVs land on a yellow bulb sprite, producing
   the characteristic **yellow-rectangle artifact**.
2. **Read the lightmap from a per-vertex attribute**, not from global state — so geometry
   submitted without a lightmap attribute reads light `0` and renders pitch-black or gets
   alpha-discarded (the body/door/visor go **invisible**).
3. **Expect a known vertex format** — typically `BLOCK` (POSITION + COLOR + UV + LMAP).

Lit bulb sprites survived the bug because that pass bound a real texture (`atlas.png`) and
emitted valid UVs; only the untextured colored draws failed.

### The fix recipe

Replace every untextured `disableTexture2D` draw with this sequence:

1. **Bind a known-white texture** instead of disabling texturing:
   `csm:textures/blocks/white1px.png` (a tiny solid-white PNG that ships in the resources
   tree at `src/main/resources/assets/csm/textures/blocks/white1px.png`).
2. **Emit `DefaultVertexFormats.BLOCK`** — POSITION + COLOR + UV + LMAP, the layout shader
   gbuffers programs expect.
3. **Per-vertex UV of `(0.5, 0.5)`.** On a uniform white texture every UV is equivalent;
   centering avoids edge-sampling artifacts.
4. **Per-vertex packed lightmap.** Compute once from `world.getCombinedLight(pos, 0)` and
   split into sky/block components, then pass through to each vertex:

   ```java
   int combinedLight = world.getCombinedLight(pos, 0);
   int skyLight   = (combinedLight >> 16) & 0xFFFF;
   int blockLight =  combinedLight        & 0xFFFF;
   // fullbright (lit bulbs / strobes / digit segments): 240, 240
   ```

5. **Drop** `disableTexture2D` / `enableTexture2D`, `OpenGlHelper.setLightmapTextureCoords`,
   and direct `GL11.glColor4f` — all of it is now carried in the bound white texture plus
   the per-vertex COLOR and LMAP attributes.

`RenderHelper` provides a `*Lit` variant of every box-emitting method that bakes this in —
`addBoxesToBufferLit`, `addBoxesToBufferDualColorLit`, `addTiltedBoxesToBufferDualColorLit`,
`addBoxesInnerFacesToBufferLit`, `addTiltedBoxesInnerFacesToBufferLit`. Each takes
`(int skyLight, int blockLight)` and emits BLOCK-format vertices with fixed `(0.5, 0.5)` UV
through the shared private `litVertex(...)` helper. The original (non-`Lit`) methods are
left unchanged for any caller that still uses them.

### The corollary: whoever bound a texture last wins

Step 3 above — a per-vertex UV of `(0.5, 0.5)` — is only white because a white texture is bound.
Nothing in the pipeline enforces that, so **any pass that binds something else and does not put
it back silently repaints every untextured draw after it**.

`CsmFontRenderer.drawString` is exactly such a pass: it binds the font atlas and never restores
what was there. `(0.5, 0.5)` on the font sheet is padding — fully transparent — so geometry drawn
after a legend does not render wrong, it renders **invisible**.

This cost a full debugging round on the school zone beacon, where the beacon housings vanished
and the lamps read as "floating LEDs with no housing". Nothing about it fails a build, and it
looks exactly like a geometry bug.

> **Rule: bind the white swatch yourself at the top of every geometry pass.** Do not trust the
> state you inherit, and treat a `drawString` anywhere earlier in the renderer as having
> invalidated it.

### Display lists: one texture, no cached state

For TESRs that cache geometry in a GL display list (`glNewList` / `glCallList`), binding the
white texture *inside* the list is **not** sufficient. Minecraft's
`TextureManager.bindTexture()` skips the underlying `glBindTexture` when the texture is
already current — so a signal whose list compiled while `white1px` was already bound (e.g.,
right after another signal's mount draw left it bound) records **no** bind into its list. At
replay time, vanilla rendering has since rebound the block atlas, so the cached BLOCK-format
draws sample the atlas at UV `(0.5, 0.5)` — a near-white pixel — and the body renders
**white-tinted**. This is compile-order-dependent, which is why only *some* signals were
affected.

The fix is to **bind the texture outside the display list, every frame, immediately before
`GL11.glCallList(displayList)`**. New display-list TESRs should follow the same outside-list
pre-call pattern and add the combined light value to the cache-invalidation key (the lightmap
is baked into the vertex data, so the cache must rebuild when world light changes).

#### The general rule

Compile-time elision is only half of it, and the half that is easy to miss cost three failed
attempts at caching the signal bulbs. **`glCallList` changes real GL state without
`GlStateManager` noticing**, because nothing routes through it. If a list rebinds the texture,
the shadow state still names the *old* texture while the *new* one is genuinely bound — so the
next `bindTexture(old)` is skipped as redundant and everything drawn afterwards, including the
following tile entity, samples the wrong texture. That is why the failures varied frame to
frame rather than failing consistently: compile order decided which signal got corrupted.

So, for any geometry compiled into a display list:

1. **One texture per list.** If a pass needs two, it needs two lists, each bound from outside.
2. **No cached `GlStateManager` call inside the list.** `bindTexture`, `depthMask`, `color`,
   `blend` and `cull` are all cached, so a call issued during `GL_COMPILE` may simply not be
   recorded. Hoist them out — the crosswalk countdown's `depthMask(false)` / `depthMask(true)`
   sit either side of its `glCallList` for exactly this reason.
3. **`Tessellator.draw()` is not geometry-only.** It reaches `ForgeHooksClient.preDraw`, which
   issues `glVertexPointer` / `glColorPointer` / `glTexCoordPointer` and `glEnableClientState`.
   Those wrappers are *not* cached, so they are safe — but do not assume a "geometry" call is
   only geometry.
4. **Read the tile entity's dirty flag once, before anything clears it.** Several renderers call
   `clearDirtyFlag()` inside the first pass that recompiles; a later pass re-reading the flag
   always sees false and will happily serve a list compiled against the previous configuration.
5. **A display list does not capture the model-view matrix**, so one list can be replayed under
   several transforms — the street sign draws both faces of a double-sided blade from one list.

#### Writing one

`CsmDisplayListCache` (a list per position) and `CsmSharedDisplayLists` (a list per appearance) hold
the compile, replay and fallback, so a renderer writes the geometry once:

```java
bindTexture(TEXTURE);                     // and blend, depth mask, colour: outside, every frame
if (!LISTS.call(pos, key)) {              // draws the list if there is one
  int list = LISTS.begin(pos, key);       // NO_LIST if the driver refused: what follows then draws
  drawGeometry();
  LISTS.end(list);                        // finishes the list and draws it
}
```

A list compiled again in place as its board changes uses `callOrDefer(pos, 0, stale)` and
`beginTimed`, which keep to the frame's `CsmCompileBudget`. Every replay is followed by
`GlStateManager.resetColor()`, since the list's vertex colours leave GL's current colour where the
state manager does not know it. `CsmLitFace` holds what a lit board or screen needs round its lists:
the move into the screen, the GL state, quads, text and the atlas picture.

#### Verifying a bake

A screenshot diff proves nothing on its own, because the scene animates: signals flash, faces
flash, countdown digits tick, and clouds drift even with the day cycle frozen. Two instruments
make the comparison mean something, both driven by the `/csm renderpass` toggles:

* **Make the scene provably still, then assert it.** Skip the animated passes, crop out the sky,
  and confirm every frame pair is byte-identical *before* comparing baked against live.
* **Always run a positive control.** Skip the pass under test entirely and confirm the pixels
  move. Without it a "no difference" result may just mean the thing was never on screen.
* **Where a pass cannot be stilled, use a matched interval.** Capture live, baked, live — so the
  cross-path gap equals the same-path gap. Animation appears in both comparisons; a bake fault
  appears only in the first.

Note: the per-frame pre-call bind is now **unconditional** in the shipped renderer. It began
life behind a `shaderCompatibilityMode` config gate, but the white-tint bug occurs without
shaders too (any time display-list compile order leaves `white1px` bound), so the bind is no
longer gated. Any reference to a `shaderCompatibilityMode` option is legacy.

### Incandescent fade

A section with the incandescent bulb style warms up and cools down instead of switching, the
way a filament does; LED, GTX and DR6 sections still switch within a frame. The model is
`logic/IncandescentFade`, and it models the filament's temperature, not a brightness:

* **Heating:** `dθ/dt = k (θ^-1.2 - θ^4) / c(θ)`, with `θ` the temperature as a fraction of the
  operating 2650 K. Power in is `V²/R` and tungsten's resistance grows as `T^1.2`, so a cold
  filament draws about fourteen times its running current. Power out is radiation, and the heat
  capacity `c(θ)` grows with temperature.
* **Cooling:** `dθ/dt = -k θ^4 / c(θ)`.
* **Light through the lens:** Wien's law at the lens's wavelength, `exp(c2/(λ T_op) (1 - 1/θ))`,
  then raised to `1/2.2` because the lens blend and the visor tint both mix gamma-encoded values.

That is what gives the filament look, which the first version's pair of exponentials (time
constants 50 and 90 ms, used directly as the blend) did not have. That version started the rise
at once, about a quarter of the way up in the first frame, and its decay read as a crossfade.
Now, switched on, nothing shows for about the first 20 ms while the filament is still below red
heat, then the light climbs steeply. Switched off, the light halves within a frame and lingers as
a dim glow for a couple of hundred milliseconds. A green lens goes dark first and a red one last,
since a cooling filament loses its short wavelengths soonest.

The two curves are integrated once into 1 ms tables. A lamp switched again mid-fade carries on
from the temperature it had, found by inverting the table, so a fast flasher never jumps.

The time scale is the one setting: how long a cold lamp takes to reach 90% through a red lens,
120 ms by default. The decay follows from the same filament and is not set separately. The 120 ms
is a judgement. A 12 V automotive bulb shows discernible light after about 50 ms and reaches 90%
after about 250 ms (Palaniappan et al., arXiv 2010.10584, citing the stop-lamp literature). A
120 V traffic lamp's filament is thinner, and a 230 V 100 W lamp settles to its running current
within about 50 ms (lamptech.co.uk, incandescent starting characteristics). The older 140 ms rise
and 120 ms decay figure (AN 1155-3) is not used, since its lamp and detector are not known; a
silicon photodiode sees infrared, which lingers longer than the visible glow.
`/csm incandescent <ms>` changes the time scale for the session (`reset` restores it), so the fade
can be judged by eye without a rebuild.

Nothing is baked for it. `incandescentFadeLevels` works out each fading section's brightness
once a frame (null when nothing is mid-fade), and two passes draw from it. The bulb display list
already shows the new lens, and `renderIncandescentLensFades` draws the state being left over it,
one lens quad per fading section through `emitBulbQuad`, at the opacity that state still shows.
The visor interior fades with it: an unlit interior is black and a lit one is the bulb's tint at
fullbright, so `renderIncandescentVisorFades` redraws the inner faces opaque at the lit tint times
the brightness, over the same faces the display list drew (the overdraw the louvered visors' wash
already relies on). A settled head draws nothing, and a head with no incandescent section never
makes its `IncandescentFade.Tracker` (a transient field on the tile entity, client only, never
saved).

**A lit interior fades towards the visor's open end** (`innerFadeFor`, `RenderHelper.InnerFade`):
the bulb's tint is at 60% beside the lens (`BESIDE_LENS`) and gone at the front edge. Lit evenly, a tunnel visor's
inner wall was as bright from the cross street as a lens, and read as a green of their own at night
(#468); light falls off along a real visor, and its bright part is behind the visor's near wall from
the side. The fade is in the vertex colours, which need `GL_SMOOTH` (tile entities are drawn
`GL_FLAT`, one colour a face), set round the passes and outside the display list; and all three passes that draw those faces (the display
list, the fullbright wash and the incandescent fade) must take the same one. Louvered and
programmable visors have none: the viewer's angle already dims theirs.

Two rules keep it from fading at the wrong time:

* A change first seen after `STALE_MILLIS` (250 ms) with no frame drawn is shown settled, so a
  head that switched while off screen does not fade the moment it comes back into view.
* Sections behind louvers or a programmable visor are left out. Their visibility is worked out
  for lit sections only, so a lamp cooling behind one would glow at angles the louvers hide.

`/csm renderpass skip signalIncandescentFade` turns it off.

## Signal Backplate Colourways

Every backplate block is one of six model families -- `tlborder` (3-section, plus `8inch` and
`8812inch` sizes), `tlbordersingle`, `tlborderaddon`, `tlborder5addon`, `tldoghouseborder` and
`tlhawkborder` -- times a colourway. The family's block class takes only a registry name
(`BlockTrafficAccessoryBackplate`, or `BlockTrafficAccessoryBackplateFitted` for doghouse and
hawk), so a colourway is a blockstate, a texture and a lang line, nothing more.

A block is named `<family><outer><inner>`: `tlborderblackyellow` is a black rim around a wide
yellow band, `tlborderyellowblack` a thin yellow rim around black. The texture it points at is
named the other way round and carries a third colour for the back,
`signalbackplate<back><inner><outer>`, and is a 128x128 swatch sheet that every model in the
family samples by quadrant:

| Quadrant | What samples it |
|---|---|
| top-left | the front (`north`) faces of the inner band |
| bottom half | the front faces of the outer rim |
| top-right | every side and back face of every element |

So a colourway is three flat 64-pixel squares. The `_e` companion is the OptiFine emissive
overlay: the sheeting colour where the front is coloured, transparent everywhere else, so under
a shader pack only the front reflects. Core's `CsmEmissiveOverlay` does not draw these without
OptiFine, because the backplate renderer owns them (`SPAN_WIRE_SYSTEM.md`).

The colourways are black/white, black/yellow, black/blue, black/pink and each of those reversed,
gray/gray, black/black, and two added for bike facilities and full-sheeting plates:

- **Green** (`*blackgreen`, `*greenblack`, plus the `8inch`/`8812inch` sizes of `greenblack`):
  bike-lane green, the FHWA pavement green, for plates on bicycle signals. Same two orders as
  every other colour.
- **Yellow/Yellow** (`*yellowyellow`, all sizes): retroreflective yellow across the whole front.
  The back and edges are painted yellow rather than sheeting -- a duller swatch in the
  top-right quadrant -- and `TileEntitySignalBackplateRenderer` draws its retroreflection pass
  only on the quads that face the block's `FACING`, so the front catches headlights and the back
  never does. That front-only rule applies to every plate; it simply had nothing to exclude while
  every back was black.

## Horizontal Signal Backplates

The backplate blocks (`trafficaccessories/AbstractBlockSignalBackplate.java`) auto-detect
whether the signal head behind them is horizontal and switch to horizontal geometry, so a
single block serves both orientations — there is no separate horizontal backplate block per
type. Doghouse and hawk backplates are vertical-only.

### `MODEL_VARIANT` enum

Forge v1 blockstates can only branch model selection on **one** property at a time (when
multiple standalone property blocks each set `model`, the last one processed wins). Tilt and
horizontal orientation are therefore collapsed into a single computed enum,
`BackplateModelVariant` (`PropertyEnum` named `modelvariant`), with ten values covering the
tilt × orientation product:

```
v_none  v_left_tilt  v_right_tilt  v_left_angle  v_right_angle
h_none  h_left_tilt  h_right_tilt  h_left_angle  h_right_angle
```

The `v_` prefix is vertical, `h_` is horizontal. `getActualState` reads the
`TileEntityTrafficSignalHead` in the block behind the backplate (one step opposite `FACING`,
with a forward fallback) for its `bodyTilt`, calls the world-aware
`isHorizontal(IBlockAccess, BlockPos)` on the adjacent `AbstractBlockControllableSignalHead`,
and maps the pair to a variant via `BackplateModelVariant.of(tilt, horizontal)`. No tile
entity or metadata is stored on the backplate itself — the variant is recomputed per frame.

### Horizontal model coordinate transform (preserve this math)

The horizontal model geometry is the vertical model rotated **90° counter-clockwise around
the center (8, 6) in the XY plane**. For each element, given the vertical
`from = [old_from_x, old_from_y, old_from_z]` and `to = [old_to_x, old_to_y, old_to_z]`:

```
new_from = [14 - old_to_y,   old_from_x - 2, old_from_z]
new_to   = [14 - old_from_y, old_to_x   - 2, old_to_z]
```

(The Z axis is unchanged — rotation is purely in-plane.) The element-level `rotation` block
that produces a tilt variant is **NOT transformed**: tilt is always a Y-axis rotation with
the same pivot regardless of backplate orientation, so the rotation params are copied
verbatim from the vertical tilt model.

**Add-on models** (`addon_1`, `addon_2`) need an extra step. The vertical add-on models are
offset from block center (they sit below/above the main head); a plain rotation transfers
that vertical offset onto the X axis and pushes the horizontal model off-center. So add-on
models get an additional **Y-mirror after rotation and a re-centering translation back to
(8, 6)**.

### Forge v1 combined-key parser bug (why standalone properties are used)

The reason tilt and horizontal are collapsed into one enum rather than kept as two separate
properties is a Forge `forge_marker: 1` parser bug. Authoring fully enumerated **combined**
variant keys (e.g. `"facing=north,horizontal=false,tilt=none": {...}`) for the standard
backplate blocks throws, during `ModelBakery.loadModelBlockDefinition()`:

```
java.util.NoSuchElementException
    at com.google.gson.internal.LinkedTreeMap$LinkedTreeMapIterator.nextNode
```

inside Forge's `ForgeBlockStateV1` parser as it iterates the Gson `LinkedTreeMap` of variant
entries. (Doghouse/hawk blocks, authored with combined keys from the start, are unaffected;
converting standard blocks from standalone to combined keys triggers it.) Dropping
`forge_marker` to use vanilla format parses but loses per-variant texture overrides. The
working resolution is the single `MODEL_VARIANT` enum keyed in a standalone property block —
one property, one model branch, no combined keys.

### Property maps merge fragment by fragment

A related constraint in the same `forge_marker: 1` dialect, and the reason the in-roadway warning
light has one `LENS` property rather than three:

**Each property in a property-map blockstate contributes its own fragment, and the fragments are
merged.** So N independent properties cannot between them name a texture that depends on all N —
a `lit` property, a `pattern` property and a `phase` property can each contribute *something*,
but no one of them can name `flash_b` on the grounds that the other two happen to say `true` and
`FLASH`.

The resolution is the same one `MODEL_VARIANT` reaches above: **derive one property that carries
the whole decision.** `InRoadwayLightLens` is computed in `getActualState` from the controller's
colour, the tile entity's pattern and link mode, and the block's own position, and the blockstate
is then a flat list of seven cases with nothing to get subtly wrong. Nothing sets it directly.

### Add-on backplates

An add-on plate (`tlborderaddon*` one block below, `tlborder5addon*` two) is open at the end that
meets the three-section plate and laps over its rim, a tenth of a model unit in front. That is
less than the depth buffer resolves from a distance, so the renderer cuts the main plate's face off where
the add-on starts (`BackplateAddOnTrim`) rather than relying on the gap to hide it. The cut is
skipped when the two heads are tilted, pitched or hung differently. It is measured from the add-on
models' open ends, so moving those means changing the constants there; `BackplateAddOnTrimTest`
checks them against the models.

### Tilted backplates (formerly a known limitation)

Tilted plates used to be pre-tilted JSON models, limited to JSON's ±22.5°/±45° element rotations
and misaligned on horizontal add-ons. That is gone: `TileEntitySignalBackplateRenderer` draws
every plate from its untilted model and turns it about the head's centre by the head's exact
angle (`getTiltedRotation`) and lateral nudge, reading the tilt from the head itself
(`AbstractBlockSignalBackplate.tiltOf`). So any tilt, the road paint slopes included, needs no
model work; the `modelvariant` tilt values only tell a chunk to redraw, and the slope tilts map
to `v_none`/`h_none`. See the class javadoc on `BackplateModelVariant`.

The nudge is along the **head's** heading, not the plate's. A plate behind its head faces the
other way, so its own heading is 180° off; taking the nudge from it pushed every tilted plate
twice the nudge sideways off its head (up to half a block at 45°), and nobody saw it until the
Slope Tilt demo looked down on a row of them.

## Dynamic Signal Mount Kit & Horizontal Add-on Signals

### Dynamic mount kit (`trafficlightmountkit`)

`BlockTrafficLightMountKit` is a single NSEWUD-rotatable TESR block that replaces the former
static mount-kit variants (`tlhmountkit`, `tlvmountkit`, `tlvmountkit8inch`,
`tlvmountkit8812inch`). It detects adjacent signal heads each frame and renders Pelco
Astro-brac-style bracket geometry sized to fit. Pieces (`TileEntityTrafficLightMountKitRenderer`):

- **C-channel arms** — each arm is three boxes (top flange, bottom flange, recessed web),
  reproducing the U-shaped Astro-brac cross-section.
- **Pivot joint hubs** — thick dark blocks where the arms meet the spine.
- **Knuckle clamps** — two-part (main body + bolt plate), inset 0.01 into the signal housing
  to avoid z-fighting and spanning the full arm height plus a small margin.
- **Spine tube** — narrower than the arms, connecting the pivot joints at the back.
- **Mounting collar** — at the top (vertical) or right (horizontal) end of the spine.

A head with a downward tilt takes its kit with it: the whole bracket leans about the head's pitch
pivot, which for a kit-held head is the kit's clamp on the arm (see "Downward tilt (pitch)"), so
the knuckles stay on the housing and the clamp stays on the arm.

Color comes from `MountKitColorScheme`, a **4-tone palette** (aluminum body, slightly darker
recessed C-channel shade, knuckle hardware, darkest pivot hubs/collar). Schemes:
`DEFAULT` (raw cast aluminum, body ~0.64), `WHITE`, `DARK_GRAY`, `BLACK`, `ORANGE` (the portable
signal trailers' own highway orange, for a bracket clamped to one of their booms — it is painted
with the machine, not left in raw aluminum). Cycled by sneak + right-click and persisted on the
tile entity **by ordinal**, which is why `ORANGE` is appended rather than slotted in beside the
other colors: anywhere else and every mount kit already placed silently repaints itself.

#### Clamped to a portable signal trailer's boom

A mount kit placed in one of the cells a signal trailer's boom runs through clamps to the boom
instead of to a pole, which is what lets a head sit **beside** the boom in the traditional way
rather than hanging under it with `SignalHeadMountType.OVERHEAD`.

The bracket is **shallower** in that case and its back moves **forward**. Everywhere else, the
thing it clamps is a pole in the block *behind*, so the spine, the pivot hubs and the far end of
the arms' webs all sit at the back face of the block. A boom is not there — it is a bar through
the **middle** of this block — so a bracket left at its normal depth reaches straight past it and
clamps thin air. `SignalInfo.backZ` carries that depth through every piece; it is
`DEFAULT_BACK_Z` normally and the boom's near face when clamped. The mounting collar, which
wraps a vertical pole rising past the top of the bracket, is replaced by a **saddle** band around
the bar, because on a boom there is no such pole.

Finding the boom is the awkward part and is why `SignalTrailerBoom` exists. The boom is the one
thing in the mod a mount can fix to that **is not a block** — it is geometry belonging to a
`portable_signal_trailer_arm` up to eight cells away — so the kit cannot find it by looking at its
neighbours. It walks back along both axes across its own facing (a head on a boom faces *across*
it) looking for the trailer that owns it. The cell layout it walks comes from
`SignalTrailerGeometry`, generated by `gen_work_zone_devices.py` from the same numbers the boom is
swept from, so the clamp cannot drift off the bar when the boom is next reshaped.

Two things that are easy to get wrong here:

- The result is cached on the tile entity but **expires on a timer**, not only on
  `invalidateCachedBB()`. The trailer is eight cells out and eight down, so placing or breaking
  it never reaches the mount kit as a neighbour change; a kit put up before its trailer would
  otherwise cache "no boom" and keep clamping air.
- The trailer **settles** onto the road under it, and the whole model moves with that, boom
  included. `SignalTrailerBoom.settleY` carries the offset so the saddle follows the bar down a
  slope instead of floating over it.

#### Signal detection algorithm

1. **Primary signal**: probe one block **forward** along `FACING`, then **backward** (the
   opposite). First signal head found is the primary.
2. **Vertical add-ons**: scan **up and down to 3 blocks** (`MAX_SCAN_DISTANCE`), with **no
   break on air gaps**, so a double add-on placed two blocks away with an intervening air gap
   is still merged. Each detected envelope is shifted by `±dy * 16` model units and merged
   into the running min/max envelope.
3. **Lateral** scan (for horizontal double add-ons) is handled signal-side in
   `BlockControllableSignal.detectAdjacentHorizontal` (see below).
4. **Fallback**: when no signal is found, the renderer/BB use a default 3-section 12-inch
   vertical bracket (`DEFAULT_BB`).

#### Bounding box

The collision/selection box is computed from the merged signal envelope and **cached on the
tile entity** (invalidated on neighbor change). `collisionRayTrace` **clamps** the trace to
the 0–1 block range so the large fitted bracket can't steal clicks from neighbouring blocks.
The **render bounding box is expanded to 9×9×9** (4 blocks each direction) so a bracket whose
arms reach toward a distant pole isn't prematurely frustum-culled. (The signal head TE
likewise uses a 3×3×3 render box.)

### Horizontal-aware add-on signals

Add-on signals automatically detect when they're placed against a horizontal main signal and
re-orient to match. The block-type-static layout has **world-aware overrides** on
`AbstractBlockControllableSignalHead` (each defaults to the static version):

- `isHorizontal(IBlockAccess, BlockPos)`
- `getSectionYPositions(int, IBlockAccess, BlockPos)`
- `getSectionXPositions(int, IBlockAccess, BlockPos)`
- `getSignalYOffset(IBlockAccess, BlockPos)`
- `getTiltPivotOffset(IBlockAccess, BlockPos)` — returns `{0,0,0}` by default; horizontal
  add-ons return the block-unit offset `{dx, dy, dz}` to the main signal.

`BlockControllableSignal` marks add-on definitions with a `.addon(true)` builder flag (17
signal blocks in `TrafficSignalBlocks.java`). `detectAdjacentHorizontal` scans along the
facing axis, vertically, and **laterally up to 3 blocks** (covering double add-ons placed
with a gap). When a horizontal main signal is detected, the add-on reports `isHorizontal()`
true (body rotates 90°), its Y section positions become X positions with `signalYOffset`
folded in, and `getSignalYOffset` returns 0.

#### Two-step GL rotation decomposition for tilt pivot

A tilted horizontal add-on must rotate around the **main** signal's center, not its own, or
it swings out of alignment. When `getTiltPivotOffset` is non-zero **and** body tilt is not
`NONE`, `TileEntityTrafficSignalHeadRenderer` decomposes the single body rotation into two
stages (emitted in reverse order, since GL matrices compose last-applied-first):

```java
float baseFacingAngle = RotationUtils.getAngleFromNorth(facing);
float tiltAngle       = bodyDirection.getRotation() - baseFacingAngle;
float pivotX = 8 + tiltPivotOffset[0] * 16.0f;   // main signal center in this block's model space
float pivotZ = 8 + tiltPivotOffset[2] * 16.0f;

// Step 1: tilt around the MAIN signal center
GL11.glTranslated(pivotX, 8, pivotZ);
GL11.glRotatef(tiltAngle, 0, 1, 0);
GL11.glTranslated(-pivotX, -8, -pivotZ);

// Step 2: base facing around this block's own center
GL11.glTranslated(8, 8, 8);
GL11.glRotatef(baseFacingAngle, 0, 1, 0);
GL11.glTranslated(-8, -8, -8);
```

Non-pivot signals use the standard single rotation around their own center (8,8,8). The
existing ±2 (tilt) / ±4 (angle) model-unit lateral compensation shift is applied afterward.

### Dual-color visor rendering & RAL yellow

The visor renders with **dual-color** helpers — `RenderHelper.addBoxesToBufferDualColorLit` /
`addTiltedBoxesToBufferDualColorLit` color each box face by its position relative to the visor
center: **outside** faces take the configured visor color, **inside** faces (those facing the
visor center) take a flat black, matching real visor construction.
`addBoxesInnerFacesToBufferLit` and `addTiltedBoxesInnerFacesToBufferLit` overlay only the inner
faces at fullbright for the lit reflected-light effect. The `addon` body color `YELLOW` ships as
`(0.957, 0.667, 0.0)` in `TrafficSignalBodyColor` (a traffic-yellow tuned toward RAL 1023;
earlier iterations used `(0.969, 0.710, 0.0)` and `(0.996, 0.749, 0.008)`).

### Louvered and programmable visibility visors

Three visor types exist to *not* be seen from the wrong place: vertical louvers hide the lens
from anyone off to the side, horizontal louvers hide it from anyone outside a band of elevation
(the far approach, the adjacent intersection), and the **Programmable Visibility** visor (3M /
McCain "PV") is masked so the lens is lit only from a patch of road. At a sixteenth scale the
slat geometry cannot do this on its own, so the renderer works out, per section and per frame,
how visible the lens is from the viewer's eye — a factor from 0 to 1 — and applies it to the
lit-visor wash and to the lens itself.

**The gate.** Every bit of this is behind one null check in
`TileEntityTrafficSignalHeadRenderer.render()`: `computeViewAngleState` returns `null` for a
head with no view-angle-sensitive section (`TrafficSignalVisorType.isViewAngleSensitive()`),
and every consumer then takes exactly the path it always took — same display list key, same
baked passes, no extra draws. Only heads that actually use louvers or PV pay for them.

**The maths** lives in `logic/SignalVisibility` (pure Java, unit tested; every tunable is a
named constant there) and the programmed area in `logic/SignalVisibilityArea`:

* Frames: the head's rotation is the angle `glRotatef(rot, 0, 1, 0)` gets — facing *plus* body
  tilt — so a head turned by its tilt setting carries its louvers with it. The model faces −Z;
  azimuth is positive to the head's right, elevation positive above the lens. Each section's
  lens is found by running its model-space centre through the same transform the GL stack
  applies; the eye is the render view entity's position plus eye height.
* Vertical louvers: full within ±8° of azimuth, gone by ±20°.
* Horizontal louvers: full inside an elevation band, fading over 5° outside it. Unprogrammed,
  the band is what the modelled slats pass geometrically (slat angle ± atan(gap/depth)), so
  existing worlds look as they did. Programmed, the band runs from the eye of a driver at the
  area's farthest vertex to one at its nearest, padded 2°, and the slats are re-aimed at the
  band's centre (static geometry: it changes only when the area is reprogrammed, through the
  dirty flag).
* Programmable: the eye is projected through the lens onto the area's eye plane (road + 1.6);
  inside the polygon is lit, then a 9° fade past the edge as seen from the lens, then dark apart
  from a residual leak (25% at the lens, gone by 8 blocks) for someone standing under the head.
  An unprogrammed PV head is unmasked, like one fresh from the factory.
* Night floor: after dark the wash of any lit angle-sensitive section is never below 30% (scaled
  by darkness), because a lit signal spills light round its visor and that is visible from the
  side even when the lens is masked. The lens mask ignores the floor.

**How the factor is applied.** For angle-sensitive lit sections the body list bakes the visor
interior *black* and the wash is drawn per frame at fullbright × factor (the baked interior
pass skips those sections). The lens mask is the section's *unlit* lens texture drawn 0.05
units in front of the lit one with alpha `1 − factor`, so a masked lens looks unlit rather than
black. PV sections go further: their lens is always drawn per frame from `atlas_pv.png` — the
light atlas with every tile smoothed by `dev-env-utils/scripts/gen_pv_lens_atlas.py` (an
edge-preserving filter: the LED dot texture goes, legends and the lens rim stay crisp, and
nothing is pushed past the disc's alpha, which is what leaked past the visor the first time) —
with the LED bulb style forced, since the optical system is built round the LED array. Two
`/csm renderpass` toggles, `signalVisibilityWash` and `signalVisibilityMask`, turn the passes
off for A/B work.

**Programming an area.** One area per head (`TileEntityTrafficSignalHead.getVisibilityArea`,
NBT key `vA`, an int array of block triples) serves both the PV mask and the horizontal louver
aim. The **Signal Visibility Programmer** item: right-click the head, right-click up to eight
road blocks in order round the area (two make a rectangle), then right-click the head again to
apply (sneak + right-click anywhere also applies); sneak + right-click the head clears it. While
the programmer is held, every head with an area draws its polygon on the road with a post at each
vertex and a line from the head to the polygon's centre. The head config GUI shows the area's
point count and clears it on click; the appearance clipboard does not copy it, since an area is
a place rather than a look.
