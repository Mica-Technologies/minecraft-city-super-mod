# APS / Crosswalk / Tweeter Sound System

## Overview

The APS (Accessible Pedestrian Signal) system provides audible crosswalk sounds through three
types of devices: APS push buttons (Campbell and Polara models), and crosswalk tweeters. All
devices use a packet-based MovingSound architecture for distance-based volume attenuation.

## Architecture

Sound playback uses a server-driven, client-rendered approach:
1. The server (a button's tile entity, or a tweeter's block) sends `APSSoundPacket` to the players
   in hearing range
2. Client `APSSoundPacketHandler` creates a single-shot `APSMovingSound` per channel
3. `APSMovingSound` calculates volume based on player distance to source position
4. Sound plays once (repeat=false), server re-sends at next tick for natural gaps

| Component | File | Purpose |
|---|---|---|
| MovingSound | `APSMovingSound.java` | Distance-based volume, single-shot playback |
| Packet | `APSSoundPacket.java` | Server→client sound start/stop |
| Handler | `APSSoundPacketHandler.java` | Client-side active sound management |

## Configuration

| Parameter | Value |
|---|---|
| Hearing range | 10 blocks |
| Min volume | 0.05 (prevents MC discard) |
| Max volume | 1.0 |
| Attenuation | Linear: `MIN + (MAX-MIN) * (1 - dist/range)` |
| Sound category | NEUTRAL |
| Channel format | `aps_X_Y_Z` or `tweeter_X_Y_Z` (per-position) |

## Sound States

APS buttons respond to the crosswalk signal COLOR property:

| Color | State | Sound Played | Repeat Interval |
|---|---|---|---|
| 0 (RED) | Don't Walk | Locate tone | `lenOfLocateSound` (20 ticks) |
| 1 (YELLOW) | Clearance | Clearance sound if the scheme has one, else locate tone | `lenOfClearanceSound`, else 20 ticks |
| 2 (GREEN) | Walk | Walk sound | `lenOfWalkSound` (varies) |
| 3 (OFF) | Off | None | — |

A walk or clearance sound repeats every sound length **counted from the start of the phase**, not
on the world clock, so its first play is never cut off by a second one. Buttons whose phase changed
on the same tick still repeat together. Locate tones do run on the world clock, which is what keeps
every button in earshot on the same beat.

Tweeters play during GREEN (color=2) only: at once when the walk comes on, again every 80 ticks
while it lasts, and stopped when it ends. Nothing is scheduled the rest of the time.

A scheme may carry an optional **clearance sound** (`TrafficSignalAPSSoundScheme#getClearanceSound`).
When it has one, the flashing hand loops that sound exactly as the walk phase loops the walk sound
(the same channel, restarted every `lenOfClearanceSound` ticks from the start of clearance) and the
locate tone stays silent until the hand goes solid. Only the Canadian melody uses it, for its
hurried version; every other scheme leaves it null and keeps the locate tone through clearance.

A button saves its scheme as an index into its list, so **new schemes go after "Audio Disabled"**:
inserting one earlier would silently change the sound of every button already placed. Sneak +
right-click steps a button to its next scheme; that is not a press and places no walk request.

## APS Devices

### Campbell / PedSafety (`TileEntityTrafficSignalAPSCampbell`)

| # | Scheme | Locate | Press | Walk Sound | Walk Len |
|---|---|---|---|---|---|
| 1 | Std Voice - Walk Sign On | campbell_tone1 | campbell_wait | campbell_walk_sign_on | 80t |
| 2 | Std Voice - Warning Lights Flashing | campbell_tone1 | campbell_wait_look_both_ways | campbell_warning_lights_are_flashing | 80t |
| 3 | Std Voice - Yellow Lights Flashing | campbell_tone1 | campbell_wait_look_both_ways | campbell_yellow_lights_are_flashing | 80t |
| 4 | Std Voice - Walk Sign On All Crossings | campbell_tone1 | campbell_wait | campbell_walk_exclusive | 100t |
| 5 | Std Percussive (East-West) | campbell_tone1 | campbell_wait | campbell_perc_ew | 60t |
| 6 | Std Percussive (North-South) | campbell_tone1 | campbell_wait | campbell_perc_ns | 60t |
| 7 | Phil Voice - Walk Sign On | campbell_tone1 | campbell_phil_wait | campbell_phil_walk_on | 80t |
| 8 | Phil Voice - Warning Lights Activated | campbell_tone1 | campbell_phil_wait_look_both_ways | campbell_phil_warning_lights_activated | 160t |
| 9 | Phil Voice - Crossing Lights Activated | campbell_tone1 | campbell_phil_wait_look_both_ways | campbell_phil_crossing_lights_activated | 140t |
| 10 | Phil Voice - Walk Sign On All Crossings | campbell_tone1 | campbell_phil_wait | campbell_phil_walk_exclusive | 100t |
| 11 | Audio Disabled | — | — | — | — |
| 12 | Canadian Melody | campbell_tone1 | campbell_wait | crosswalk_canadian_melody (clearance: crosswalk_canadian_melody_hurry, 40t) | 60t |
| 13 | Automated Walk Signal | campbell_tone1 | crosswalk_male2_automated (80t) | crosswalk_male2_cross | 80t |
| 14 | Ancient | campbell_old_locate | crosswalk_male2_wait | crosswalk_beepboop | 60t |

### Polara (`TileEntityTrafficSignalAPSPolara`)

| # | Scheme | Locate | Press | Walk Sound | Walk Len |
|---|---|---|---|---|---|
| 1 | Std Rapid Tick | polara_tone1 | polara_wait | polara_rapid_tick1 | 60t |
| 2 | Voice - Walk Sign On | polara_tone1 | polara_wait | polara_walk | 60t |
| 3 | Voice - Walk Sign On All Crossings | polara_tone1 | polara_wait | polara_walk_all_crossings | 80t |
| 4 | Spanish Std Rapid Tick | polara_tone1 | polara_lang2_wait | polara_rapid_tick1 | 60t |
| 5 | Spanish Voice - Walk Sign On | polara_tone1 | polara_lang2_wait | polara_lang2_walk | 80t |
| 6 | Spanish Voice - Walk Sign On All Crossings | polara_tone1 | polara_lang2_wait | polara_lang2_walk_all_crossings | 100t |
| 7 | Audio Disabled | — | — | — | — |
| 8 | Automated Walk Signal | polara_tone1 | crosswalk_male2_automated (80t) | crosswalk_male2_cross | 80t |
| 9 | Meme | polara_tone1 | polara_wait | crosswalk_awahh | 60t |

The Automated Walk Signal is on both lists with the same voice, but each list keeps its own
brand's locate tone, so a Campbell button never chirps like a Polara one.

### Sign plates (`PushButtonPlate`)

The US buttons (Campbell Guardian, Polara iN2 and the PedSafety housing) draw a sign plate above
the button. It used to be fixed, the hand-drawn R10-3e face, with the arrow picked by the
button's arrow orientation. The Signal Configuration Tool's **Change Push Button Sign Plate**
mode now cycles it, one click a design, with a chat line naming it:

| Plate | Legend |
|---|---|
| Original | the hand-drawn R10-3e (countdown) face every button had, the default |
| R10-3 | PUSH BUTTON FOR (walking person) |
| R10-3a | PUSH BUTTON TO CROSS STREET WAIT FOR (walking person) |
| R10-3b, R10-3c, R10-3d | the walk interval legends: symbols, WALK / DONT WALK words, to median |
| R10-3e | the countdown legend as the 2024 drawing has it |
| R10-3f, R10-3g, R10-3h, R10-3i | R10-3b to R10-3e ending PUSH BUTTON TO CROSS *street name*: the name is typed |
| R10-4, R10-4a | PUSH BUTTON FOR GREEN; PUSH BUTTON TO CROSS STREET WAIT FOR GREEN |
| R10-24, R10-26 | the bicycle PUSH BUTTON FOR GREEN LIGHT, without and with an arrow |
| R10-25 | PUSH BUTTON FOR WARNING LIGHTS, WAIT FOR GAP IN TRAFFIC (RRFB, beacon) |

The arrow mode still sets the arrow, on the button and on any plate drawn with one: left, right,
both or none. A short arrow beside a word (R10-3a's and R10-4a's STREET) has no two-way form, so
"both" leaves it as drawn.

The tool cycles in `PushButtonPlate.CYCLE` order, which keeps the R10-3 family together (the
street-name plates come after R10-3e), not in ordinal order.

**Street-name plates (R10-3f to R10-3i).** These end PUSH BUTTON TO CROSS with the name of the
street the button crosses. When the tool's click lands a button on one of the four, the server
sends that player a `PushButtonStreetNameEditPacket` and the client opens
`PushButtonStreetNameGui`, one field filled with the button's current name (the cycle runs on the
server, and a screen with no container can only be opened by the client, so the server says
when). Every landing on one of the four opens it, so cycling from R10-3f to R10-3i shows the
editor four times, each time already filled; Escape, Enter and Done all close it and keep what
is in the field. The name is sent once, on close and only if it changed, as a
`PushButtonStreetNamePacket` (Roads channel; bounded string on decode). The server checks
`canPlayerReach` and that the block is a US button (any player may change a plate, so reach is
the only gate), cleans the name and stores it in the tile entity (`cwSn`, written only when not
empty), which syncs it. `TileEntityTrafficSignalAPS.cleanStreetName` is the one cleaner the GUI,
the handler and `readNBT` share: it drops formatting codes (a section sign and its letter),
control, format and surrogate characters, makes any run of white space one space, trims and cuts
to 24 characters. The name belongs to the button, not the plate: it stays when the plate moves
on, and shows again when the tool comes back round to a street-name plate. An empty name leaves
the plate's line blank. To rename without changing the plate, click the button with the tool
in its Open Config GUI mode (the controller editor's mode), which opens the same editor on a
street-name plate.

The faces have the drawing's sample name (Maple Drive) painted out to the panel's white by
`gen_push_button_plates.py`, which also measures where the name goes: the panel's centre across,
the centre of the first capital down, that capital's height and the panel's inside width at
those rows less half a cap height each side, all as fractions of the face, plus the ink and the
stretch the face puts on the drawing (1.295: a 1084 x 1803 drawing on a 7 x 9 face). Those
numbers are the enum's (`--fragments` prints them, `--check` fails if they drift). R10-3i's line
sits lower and runs narrower than the other three's.

`TileEntityTrafficSignalAPSRenderer` draws the name, and only the name: in the guide sign font
(`GuideSignFontRenderer`), in the drawing's ink (0x141414), centred where the sample name was, at
its cap height (a third of a model pixel), widened by the face's stretch to match the words
around it and condensed further if a long name would outrun the panel. The placement is the
plate element's north face, the same in both housings (`aps_campbell`, which the PedSafety
button uses too, and `aps_polara`), turned with the blockstate's facing;
`PushButtonStreetNameLayout` holds that arithmetic without GL, and
`PushButtonStreetNameLayoutTest` reads both models and every US blockstate to hold it to them.
Binding a renderer to every APS tile entity would otherwise cost every button in view a frustum
test and the dispatcher's light lookup, so the tile entity's `shouldRenderInPass` is false unless
it carries a street-name plate and a name: Forge asks it before either. A drawn name is culled
at 32 blocks (`getMaxRenderDistanceSquared`, capped by the performance mode) and at the mode's
sign detail distance, its width is measured once per name and kept on the tile entity, and it is
drawn straight, a few dozen vertices with the light in them, with no display list. A sync of the
name rebuilds the chunk section once, as every APS sync does (`getBakedModelKey` is not
overridden: the European button's lamp reads the tile entity).

**How.** The plate is not a block state, which would multiply every button's baked variants by
twelve for a texture swap. The tile entity keeps it (`cwPl`, the ordinal, written only when not
the original), the block hands it to the model as an unlisted property (`PLATE`, on a
`CsmExtendedBlockState`), and `PushButtonPlateModels` wraps every baked variant of every US
button (through `CsmBakedModelWrappers`, so VintageFix's dynamic baking is covered): for any
plate but the original it moves the quads on an `mutcd_r10-3e*` sprite onto the chosen face with
`BakedQuadRetextured`, cached per (side, plate, arrow). The faces are on the atlas by
`TextureStitchEvent.Pre`, since no model names them. Faces come from the 2024 Standard Highway
Signs drawings through `dev-env-utils/scripts/gen_push_button_plates.py`: each is cropped to the
sign's edge and stretched over the whole 7 x 9 plate face, as the hand-drawn one is. The housing
textures have the original sign painted under the plate, so a face left transparent at the sides
of a narrower sign shows the old one through it. A new plate
goes at the end of the enum and of the generator's list (the ordinal is saved, and so is the
tool's mode), and wherever it belongs in `CYCLE` (`PushButtonPlateTest` pins the ordinals and
checks the cycle visits every plate once). The European buttons draw no MUTCD plate and keep theirs.

### Tweeters

| Block | Sound | Repeat |
|---|---|---|
| `BlockControllableCrosswalkTweeter1` | crosswalk_cookoo_1 | 80t |
| `BlockControllableCrosswalkTweeter2` | crosswalk_cookoo_2 | 80t |

Both extend `AbstractBlockControllableCrosswalkTweeter`, which starts and stops the sound from
`onSignalColorChanged`, the hook `AbstractBlockControllableSignal` calls after a controller or a
tool has changed a signal's color.

## Sound File Profile

All measurements taken with ffmpeg volumedetect (2026-03-29).

### Locate Tones

| File | Duration | Mean Vol | Max Vol | Target Gap |
|---|---|---|---|---|
| campbell_tone1.ogg | 0.10s | -7.4 dB | -4.0 dB | 0.9s |
| polara_tone1.ogg | 0.10s | -10.8 dB | -2.5 dB | 0.9s |

### Wait / Press Sounds

| File | Duration | Mean Vol | Max Vol |
|---|---|---|---|
| campbell_wait.ogg | 0.38s | -15.2 dB | -1.6 dB |
| polara_wait.ogg | 0.44s | -15.7 dB | -0.3 dB |
| campbell_phil_wait.ogg | 0.50s | -13.9 dB | 0.0 dB |
| campbell_wait_look_both_ways.ogg | 1.75s | -16.5 dB | 0.0 dB |
| campbell_phil_wait_look_both_ways.ogg | 1.97s | -11.3 dB | 0.0 dB |
| polara_lang2_wait.ogg | 0.69s | -13.8 dB | 0.0 dB |

### Walk Sounds

| File | Duration | Mean Vol | Max Vol |
|---|---|---|---|
| campbell_walk_sign_on.ogg | 2.11s | -16.0 dB | -0.2 dB |
| campbell_perc_ew.ogg | 1.00s | -14.0 dB | 0.0 dB |
| campbell_perc_ns.ogg | 1.00s | -13.2 dB | -0.1 dB |
| campbell_walk_exclusive.ogg | 2.85s | -16.9 dB | -0.2 dB |
| campbell_warning_lights_are_flashing.ogg | 1.99s | -16.5 dB | -0.1 dB |
| campbell_yellow_lights_are_flashing.ogg | 1.99s | -17.5 dB | -0.1 dB |
| campbell_phil_walk_on.ogg | 1.87s | -13.7 dB | 0.0 dB |
| campbell_phil_walk_exclusive.ogg | 2.87s | -13.4 dB | 0.0 dB |
| campbell_phil_warning_lights_activated.ogg | 5.81s | -14.2 dB | 0.0 dB |
| campbell_phil_crossing_lights_activated.ogg | 5.46s | -14.9 dB | 0.0 dB |
| polara_rapid_tick1.ogg | 1.59s | -15.7 dB | 0.0 dB |
| polara_walk.ogg | 1.73s | -14.8 dB | -0.1 dB |
| polara_walk_all_crossings.ogg | 2.32s | -13.2 dB | 0.0 dB |
| polara_lang2_walk.ogg | 2.30s | -15.3 dB | -1.5 dB |
| polara_lang2_walk_all_crossings.ogg | 3.25s | -12.4 dB | 0.0 dB |

### Tweeter Sounds

| File | Duration | Mean Vol | Max Vol |
|---|---|---|---|
| crosswalk_cookoo_1.ogg | 1.50s | -17.9 dB | 0.0 dB |
| crosswalk_cookoo_2.ogg | 1.50s | -18.3 dB | 0.0 dB |

## Volume Normalization Status

**COMPLETE (2026-03-31).** All 27 files normalized to -14.0 dB mean via ffmpeg volume filter.

| Metric | Before | After |
|---|---|---|
| Volume spread | 8.6 dB (-7.4 to -16.0) | **1.3 dB** (-15.2 to -13.9) |
| Files adjusted | — | 24 of 27 |

Tweeter `volume: 0.6` multiplier removed from sounds.json (no longer needed).
Originals backed up in `sounds/_originals_backup/`.
Full before/after data in `agent_progress/APS_SOUND_IMPROVEMENTS.md`.

# Crosswalk Signal Custom Rendering

This is a separate concern from the APS sound system above: it covers the **visual** crosswalk
(pedestrian) signal heads. The signals are rendered by a custom TESR
(`TileEntityCrosswalkSignalNewRenderer`) that draws the housing, visor, mount bracket, and the
animated display face from scratch, so a single block can present any combination of body color,
visor, mount style, and tilt without needing a dedicated block variant for each.

## Block Consolidation

A fleet of 12 fixed-variant crosswalk blocks (one per mounting style / angle / color combination)
was replaced by custom-rendered blocks whose appearance is driven entirely by tile-entity
properties. The customizable attributes — `bodyColor`, `visorColor`, `visorType`, `mountType`,
`bodyTilt`, and `bulbType` — live on `TileEntityCrosswalkSignalNew` rather than being baked into the
block class.

Three new blocks remain, distinguished only by their fixed `CrosswalkDisplayType` (display content
and housing geometry), all extending `AbstractBlockControllableCrosswalkSignalNew`:

| Block | Registry name | Display type | Housing |
|---|---|---|---|
| `BlockControllableCrosswalkSignalSingle` | `controllablecrosswalksingle` | `SYMBOL` | 16-inch single face (hand/man symbol) |
| `BlockControllableCrosswalkSignalSingle12Inch` | `controllablecrosswalksingle12inch` | `SYMBOL_12INCH` | 12-inch single section (bimodal hand/man) |
| `BlockControllableCrosswalkSignalDouble` | `controllablecrosswalkdouble` | `TEXT` | 12-inch double stacked (WORDED or HAND_MAN_COUNTDOWN) |

The 12 retired blocks remain registered (moved to `CsmTabRoadsHidden`) but implement `ICsmRetiringBlock`.
On world load each auto-migrates to one of the new blocks via `configureReplacement()`, which sets
the appropriate `mountType` / `bodyTilt` / `bodyColor` on the new TE and transfers learned countdown
clearance timing from the old TE's NBT (`readLearnedClearanceTicksFromNbt`).

### Migration Mapping

| Old block | New block | Mount | Tilt | Body color |
|---|---|---|---|---|
| `controllablecrosswalk` | single | BASE | NONE | default |
| `controllablecrosswalkmount` | single | REAR | NONE | default |
| `controllablecrosswalkleftmount` | single | LEFT | NONE | default |
| `controllablecrosswalkrightmount` | single | RIGHT | NONE | default |
| `controllablecrosswalkmountgray` | single | REAR | NONE | BATTLESHIP_GRAY |
| `controllablecrosswalkmount90deg` | single | REAR | LEFT_ANGLE | default |
| `controllablecrosswalkleftmount90deg` | single | LEFT | LEFT_ANGLE | default |
| `controllablecrosswalkrightmount90deg` | single | RIGHT | LEFT_ANGLE | default |
| `controllablecrosswalkdoublewordedbasemount` | double | BASE | NONE | default |
| `controllablecrosswalkdoublewordedleftmount` | double | LEFT | NONE | default |
| `controllablecrosswalkdoublewordedrearmount` | double | REAR | NONE | default |
| `controllablecrosswalkdoublewordedrightmount` | double | RIGHT | NONE | default |

## Customization Properties

| Property | Type | Values | Controls |
|---|---|---|---|
| Body color | `TrafficSignalBodyColor` | 5 colors (reused from signal heads) | Housing tint |
| Visor color | `TrafficSignalBodyColor` | 5 colors (independent of body) | Visor exterior tint (interior is always flat black) |
| Visor type | `CrosswalkVisorType` | `NONE`, `CRATE`, `HOOD`, `DEEP_HOOD` | Visor geometry over the display face |
| Mount type | `CrosswalkMountType` | `BASE`, `REAR`, `LEFT`, `RIGHT` | Bracket direction (replaces the old per-mount blocks) |
| Body tilt | `TrafficSignalBodyTilt` | 5 values (`LEFT_ANGLE`…`RIGHT_ANGLE`) | Housing tilt (replaces the old 90° angle blocks) |
| Bulb type | `CrosswalkBulbType` | `WORDED`, `HAND_MAN_COUNTDOWN` | Double 12-inch face mode only; fixed/unused on the single blocks |

`CrosswalkDisplayType` (`SYMBOL`, `TEXT`, `SYMBOL_12INCH`) is **not** runtime-configurable — it is
set per block class via `getDisplayType()` and selects the housing geometry and which face renderer
runs.

On placement, `onBlockPlacedBy` auto-detects the mount type by probing adjacent blocks (priority
REAR > LEFT > RIGHT > BASE), looking for solid/opaque cubes and traffic poles
(`AbstractBlockTrafficPole`, `AbstractBlockTrafficPoleDiagonal`). The result can be overridden
afterward with the signal head config tool or the crosswalk config GUI.

## Rendering Pipeline

`TileEntityCrosswalkSignalNewRenderer` draws everything from display lists shared by every
crosswalk that looks the same (`CsmSharedDisplayLists`): the body and visor, keyed on housing,
colours, visor and light; the display face, keyed on its atlas tiles; the countdown, keyed on the
number shown; and the mount arms and stubs. Nothing is kept per position, so a change of a
signal's settings only changes which lists it asks for, and a countdown stepping on forty signals
at once compiles its new number once.

### Three GL Matrix Contexts (tilt compensation)

The key technical detail is that the renderer splits geometry across three matrix setups so that a
tilted housing stays visually attached to a pole-mounted bracket whose pole end must remain
stationary:

1. **Base context** — rotated by the *untilted* facing only (`bodyTilt = NONE`). The **horizontal
   bracket arms** are rendered here so their pole-side endpoint never moves regardless of tilt.
   Because the arms must still reach the tilted housing, their housing-side endpoint is computed by
   `CrosswalkSignalVertexData.transformTiltedToBase()`, which takes the stub-center point through
   the tilted-context transform (apply `tiltOffset`, rotate by the tilted angle about pivot 8,8)
   into world space, then inverse-transforms it through the base-context rotation. The arm is then
   built as a stepped box via `addAngledArm2D()` spanning whatever X-Z diagonal results.

2. **Tilted context** — rotated by the *tilted* facing plus an X `tiltOffset`
   (`±2` for the half tilts, `±4` for the full 90° angles). Rendered here: the cached **body + visor**
   display list, the **vertical bracket stubs** (so they rotate exactly with the housing), the
   **display-face textures**, and the **countdown overlay**. Stubs render before the display list is
   replayed.

3. **Countdown overlay** (nested inside the tilted context) — a 7-segment display drawn with
   `depthMask(false)`. A dim "88" ghost (RGB 50,50,50) is *always* drawn to mimic unlit LED
   segments; bright amber digits (RGB 255,136,0) are layered on top only during clearance
   (`colorState == 1`) when `getCurrentCountdown() >= 0`. Single digits are right-aligned to match
   the two-digit layout. On the single 16-inch face the countdown sits in the right half; on the
   double signal's lower section it is centered and scaled to the 12-unit section.

Flash timing for the clearance phase is a 1 Hz on/off cycle derived from the pause-aware game clock
(`CsmRenderUtils.gameMillis`) using the renderer's `partialTicks`, not from `.mcmeta` texture
animation (a TESR cannot use animated texture metadata).

Hood-style visors (`HOOD`, `DEEP_HOOD`) render with dual-color geometry: the configured visor color
on the outside, flat black on the inside, decided per-face from a visor-center reference point.

## Texture Atlas

All display-face textures are composited into a single 512×512 atlas at
`textures/blocks/trafficsignals/crosswalk/crosswalk_atlas.png`, a 4×4 grid of 128 px tiles. The
renderer binds the atlas once and selects tiles by UV index through `CrosswalkTextureMap`. Eleven
tiles (indices 0–10) are active; the remainder are reserved.

| Index | Source file | Signal | Section | State |
|---|---|---|---|---|
| 0 | `crosswalk_hand_lit.png` | 16-inch | face | don't walk (lit) |
| 1 | `crosswalk_man_lit.png` | 16-inch | face | walk (lit) |
| 2 | `crosswalk_off.png` | 16-inch | face | off (ghosted) |
| 3 | `crosswalk_hand_lit_12in.png` | 12-inch | upper | don't walk (lit) |
| 4 | `crosswalk_man_lit_12in.png` | 12-inch | upper | walk (lit) |
| 5 | `crosswalk_off_12in.png` | 12-inch | upper | off (ghosted) |
| 6 | `crosswalk_base_texture_12in.png` | 12-inch | lower | countdown base |
| 7 | `crosswalktextdontwalkon.png` | 12-inch | upper | "DON'T WALK" lit |
| 8 | `crosswalktextdontwalkoff.png` | 12-inch | upper | "DON'T WALK" off |
| 9 | `crosswalktextwalkon.png` | 12-inch | lower | "WALK" lit |
| 10 | `crosswalktextwalkoff.png` | 12-inch | lower | "WALK" off |
| 11–15 | *(reserved)* | — | — | future use |

The atlas is regenerated by `CrosswalkAtlasTool` in `dev-env-utils`; to add a tile, append its
filename to the tool's input list, regenerate, and add the matching index constant in
`CrosswalkTextureMap`.

The 16-inch source textures are authored at 144×128 (18:16 ratio) and squashed to a square 128×128
atlas tile; the housing's wider face UV-stretches the tile back to the correct aspect ratio. The
12-inch sections are square, so their textures are native 128×128.

## Key Design Decisions

| Decision | Choice | Rationale |
|---|---|---|
| Block count | Separate single / single-12in / double blocks | Fundamentally different housing geometry and display content; not expressible as one TE property |
| Mount direction | TE property + TESR bracket | Eliminates the 10 per-mount/per-angle block variants |
| Visor enum | Separate `CrosswalkVisorType` | Crosswalk flat-face covers are a different geometry domain than round traffic-bulb hoods |
| Display face | Single atlas, UV-indexed tiles | One texture bind per frame, all display modes batched |
| Flashing hand | Timer-based in renderer | A TESR cannot use `.mcmeta` texture animation |
| Countdown | Merged into the main renderer | One TESR per TE class instead of a second renderer |
| Countdown background | Dim "88" always drawn | Realistic unlit-LED-segment appearance |
| Bracket split | Stubs in tilted context, arms in base context | Pole-side endpoint stays put while the housing-side endpoint follows the tilt |
| Bulb type | `CrosswalkBulbType` enum | Extensible double-signal display modes (worded vs. hand/man + countdown) |
| Hood gap | No bottom gap on 16-inch, 20% gap on each 12-inch section | Proportional to section height |
| Auto-mount | Detect adjacent blocks on placement | Natural placement UX; manual override still available |
| Config | Extend the shared signal-head config tool + dedicated crosswalk GUI | Player familiarity; one tool covers all signal types |
