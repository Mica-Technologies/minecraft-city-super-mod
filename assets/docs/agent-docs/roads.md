# Roads & Traffic: signals, poles and streetscape

Signals, poles and mast arms, the European signal parts, enforcement cameras, sign trusses and
bridge cables, the Streetscape tab, parking, the rail crossing, and the European signals demo.

Moved out of the repository `CLAUDE.md`, which links here; read this file when working on what it
covers. Scripts live in `dev-env-utils/scripts/` (Python 3, Pillow) and are run directly.

- `gen_enforcement_cameras.py` -- the red light cameras, speed cameras and flash unit
  (`BlockEnforcementCamera`), in white and black, all hung on the mod's own traffic poles: the
  pole-top units wear a slip-fitter collar that fits every pole width, and the side-arm units
  hang beside the pole with the arm running sideways into it and the device turned to face the
  road, so each is written for both hands and all three pole fits (the `arm` and `polefit`
  actual-state properties, resolved from whichever neighbour is a pole). Also the per-model
  inventory fits, projected rather than guessed; `--check` fails on drift
- `gen_road_reflectors.py` -- the 35 road reflectors (`BlockRoadReflector`): colour pair x paint
  slope x facing (`_pos`/`_neg`, none for yellow/yellow). The metadata is the paint's, read with
  `gen_road_paint.from_meta`; each cell's marker is a small OBJ prism on the line's centre at mid
  cell, turned to the line, with `#front`/`#back`/`#body` retextured per block (so `_neg` only swaps
  the lens textures). Also the lens textures with their OptiFine `_e` glow companions, the body
  textures, icons and item models. `--check`,
  `--fragments` (tab, hidden tab and four-locale lang lines). See ROAD_PAINT_SYSTEM.md § Reflectors
- `gen_road_paint.py` -- the Road Markings tab (`BlockRoadPaint`): 84 road paint blocks, colour x
  stroke x slope (straight, 1:1, 1:2, 1:3, 1:4, 1:8 along X and along Z). Each cell is a flat OBJ
  polygon, the stroke's band clipped to the cell's row so cells join with no notch; one model set
  serves all three colours by retexturing `#paint`. Identical cells share a model. Also the paint
  swatches, a 32 px icon per block and its item model. Also the four white symbols
  (`BlockRoadPaintSymbol`: shared lane marking and bike lane symbol, one block or two) and the 54
  stencils (`BlockRoadPaintStencil`: arrows, words, yield lines, rail crossing, gore chevrons,
  speed hump bars, bicycle markings, over footprints of whole blocks, 119 block ids) and their 130
  slants (thirteen of them turned to each paint slope 1:1 to 1:8, leaning left and right, cut into
  the blocks they cross: 343 hidden block ids, `SLANT_BASES`), whose art and catalogue are
  `road_paint_stencils.py` and whose source drawings `shs_pavement.py` reads from the FHWA SHS
  Pavement chapter and the MUTCD Part 3/9 PDFs (fetched into `_shs_cache/`). It also writes
  `RoadPaintStencil.java` and `assets/docs/road_paint_slant_stencils.json` (each slant's cells,
  for world generators). Turning the slants makes a full run take about two minutes. Every name in de/es/sv comes from one vocabulary per language. The metadata layout is `RoadPaintShape`'s
  contract; see `assets/docs/ROAD_PAINT_SYSTEM.md`; `--check`, `--fragments`
- `gen_streetscape_covers.py` -- the Streetscape tab's covers (`BlockStreetCover`): manholes,
  utility vault lids, valve boxes, drainage grates and the storm drain marker, each with a
  "(Rusted)" twin where it is iron. A cover is one upward face with a 64 px cutout texture, so a
  round cover is round; textures are drawn as the placer sees them and stored turned 180 (the
  item models turn the icon back). Borrows `life_safety_gen_common.py`'s catalogue and font;
  `--check`, `--fragments`
- `gen_streetscape_utility.py` -- the Streetscape tab's utility boxes (`BlockUtilityBox`,
  `BlockUtilityBoxLabelled`): pad-mount transformers in four sizes, metal and plastic telecom
  pedestals, the low telecom enclosure, buried utility markers, with "(Rusted)" twins of the
  metal ones. A unit up to 2x2x2 is drawn whole by its root; invisible `utility_box_part` blocks
  fill its other cells. The unit box and ID-number decal position in each tab line are measured
  from the model's own elements, and a big unit gets a second, shrunken inventory model;
  `--check`, `--fragments`
- `gen_streetscape_meters.py` -- the parking meters (`BlockParkingMeter`: mechanical and digital,
  one or two heads, the multi-space pay station) and the pay-by-phone sign, on the utility box
  multi-block code. Each head's window is written into its tab line so the meter renderer draws
  exactly on it. Payment is emeralds, or money through the optional SUM economy (reached by
  reflection in `ParkingPaymentSum`, never a build dependency); `--check`, `--fragments`
- `gen_parking_garage.py` -- the parking garage pieces (#302): the gate arm cabinet
  (`BlockParkingGate`, its arm `TileEntityParkingGateRenderer`'s), the ticket dispenser and exit
  pay kiosk (`BlockParkingMachine`) and the Parking Ticket sprite; `--check`, `--fragments`.
  `gen_ev_charging.py` writes the EV chargers (#315: pedestal, wall mount, DC fast; status
  light by blockstate) and the EV stall markings the same way
- `gen_streetscape_bollards.py` -- the bollard styles external road mods lack: cast-iron
  decorative, stainless, crash-rated, pipe with a cover sleeve, flexible delineators
  (`BlockBollardFlexible`, no collision) and the red concrete sphere, a lathed OBJ written through
  the Life Safety catalogue's `extra` files; `--check`, `--fragments`
- `gen_streetscape_street_furniture.py` -- dry-barrel fire hydrants (one lathed OBJ with #body
  and #cap materials, six NFPA colour schemes by retexture), the wall hydrant, the sidewalk
  standpipe, and the news racks (`BlockNewsRack`: a multipart blockstate draws end panels only at
  the ends of a bank); `--check`, `--fragments`
- `gen_streetscape_mailboxes.py` -- the mailboxes (`BlockMailbox`, `BlockMailboxCurbside`): the
  UIA MAIL collection box, cluster box units, curbside boxes whose flag is actual state, and the
  wall bank. Each door's rectangle goes into the tab line from the same layout the front decal
  is drawn from, since a click opens the door nearest the point looked at; `--check`,
  `--fragments`
- `gen_rail_crossing.py` -- the railroad crossing hardware's assets: the flasher's wig-wag lens
  strip with its `_e` companion, the hardware swatch, the flasher and gate JSON models and the
  four blockstates. `gen_rail_crossing_sounds.py` synthesises the crossing bell (numpy →
  ffmpeg → OGG)
- `gen_euro_lenses.py` -- the European signal lens tiles (diffused ball and masked arrow, off and
  on, in green, amber and red, and the masked standing and walking pedestrian figures) that
  `ImageTilerTool` appends to the lens atlas at cells 64-79, plus the pedestrian heads' opaque
  inventory lenses; `--check` fails on drift, `--sheet` writes a contact sheet
- `gen_push_button_plates.py` -- the US push buttons' sign plates (#412, `PushButtonPlate`): the
  R10-3, R10-3a to R10-3i, R10-4, R10-4a, R10-24, R10-25 and R10-26 faces from the 2024 SHS
  drawings (`shs_signs.sign2024`), four per arrowed design (arrow as drawn, mirrored, both ways,
  none: the arrow is found as the headed dark shape and moved alone, so words stay), each
  stretched over the whole 7 x 9 plate face (the housings have the old sign painted under it, so
  a transparent strip would show it). The street-name plates (R10-3f to R10-3i) have the sample
  name (Maple Drive), the lowest line of words, painted out to the panel's white, and the
  generator measures where the typed name goes (centre, first capital's height, the panel's
  inside width, as fractions of the face, plus the ink and the face's 1.295 stretch): those are
  `PushButtonPlate`'s numbers, printed by `--fragments`. The 2024 R10-3g drawing lost the i of
  Vehicles; `PATCHES` copies it from R10-3f, whose words stand at the same place. Texture names are a contract with the
  enum. `--check` fails on a changed texture or a drifted enum number.
- `gen_euro_push_button.py` -- the European push buttons (pedestrian and bicycle): the model,
  drawn at full height and scaled to 75% about the pole face, its front textures (zebra chevron,
  pointing hand, walker or bicycle, signal mark, drawn at their true aspect and squeezed square),
  the ribbed sides, caps and the request lamp off and lit, and both blockstates (the lamp is the
  `requested` actual state); prints the bounding box the block class must match; `--check`
- `gen_euro_button_sounds.py` -- the European push button's click and walk tick, cleaned from a
  field recording passed on the command line (high-pass, spectral subtraction against the
  recording's quiet tail, the click cut out): the click is the locator and the press, the walk is
  the click every 100 ms (Polara's rate) in a file exactly one 20-tick cycle long, so it loops with
  no pause. No `--check`: listen, then commit the OGGs
- `gen_pv_lens_atlas.py` -- the programmable-visibility lens atlas (`lights/atlas_pv.png`) from the
  light atlas: an edge-preserving smoothing that removes the LED dot texture but keeps legends and
  the lens rim crisp and never pushes colour past the disc's alpha; `--check` fails on drift
- `build_euro_signals_demo.py` -- builds the European signals demo world in a flat creative world
  named "Euro Signals Demo" (refuses any other) in the dev client: a gallery of every European
  head on a NORMAL controller with red+amber and the green flash both on, a German junction
  (NORMAL, red+amber, steady red pedestrian clearance), a Mexican one (ADVANCED, US heads, green
  flash, flashing green pedestrian clearance) and an Austrian one (ADVANCED, both). Every
  controller is programmed by NBT; it drives the game through the orchestrator
  (`--instance run-f2eb58`), never a game port
- `build_lights_alarms_signals_demo.py` -- builds the demo of the lights, alarms, signals and HVAC
  batch in a flat creative world named "Lights Alarms Signals Demo" (refuses any other): the
  condensers, rooftop units, large rooftop units and PTACs; a zoned office fire alarm and two
  houses (interconnected alarms, home keypad) with command-block buttons; every automatic sliding
  door; the cell door keypad lock, trash compactor and bear lockers; the 36 luminaire arms with the
  new street lights on their tips, the LA and Anaheim arms, all 17 post tops and the 15 floodlights
  on each mounting, switched on; an ADVANCED intersection running Elm's real Alto plan (circuit
  lists as the live controller has them), the pole-side preempt pieces and the R7-8P plaque.
  Curved arms take their direction from where the placer stands, so it steps in front of each
  pole before clicking; `--only <areas>` rebuilds an area in place
- `gen_sign_truss.py` -- the overhead sign trusses (Roads, `BlockSignTruss`: 1x1 and 2x2
  galvanized box trusses, laced on every face, end frames and base plates from actual state, each
  2x2 block a quarter of the section; the low-profile `BlockSignTrussLight` span and its twin-post
  frames) and the catwalk (`BlockTrussCatwalk`): textures, part models and multipart
  blockstates; see "Overhead Sign Trusses" in `DYNAMIC_GUIDE_SIGN_SYSTEM.md`;
  `--check`, `--fragments`
- `gen_bridge_cables.py` -- the bridge cable anchors (Roads, `BlockBridgeCableAnchor`: socket,
  clevis, saddle, deck anchor) drawn in the sign trusses' textures, their blockstates (six
  facings for the wall-mounted two, four for the others), the Bridge Cable Tool's sprite and
  model, and the four languages' lang lines; the cable is the renderer's, and each anchor's
  attach point and hitbox are shared with `BridgeCableAnchorKind.java`; `--check`, `--fragments`
- `gen_mast_arm_curves.py` -- the realistically scaled mast arm upsweeps: sweeps a tapered
  parabolic tube, splits it across the block cells it passes through, and emits one OBJ per
  cell plus all 30 blockstates AND the Java enum holding the cell layout, so the placement code
  cannot disagree with the geometry it was split on. It has no `--check`: running it rewrites
  the tree, so `git status` afterwards is the check
- `gen_mast_arm_angled.py` -- the angled monotube signal arms (GitHub #415) at the road paint's
  slopes 1:2/1:3/1:4/1:8 in the five pole colours (`trafficpolemastarmangled<slope><colour>`, 20
  blocks), laid a cell at a time by `BlockTrafficPoleMastArmAngled`. Writes one OBJ per slot (row
  mod N, tip, and a root and a one-cell arm per pole width, the thin and pedestal ones ending in
  the curves' bolted bracket; each drift its own mesh), the pooled mount stubs
  (`mastarmangled_stub_<n>.obj`), the inventory icons, the multipart blockstates and
  `AngledMastArmProfile.java` (slot packing, hitboxes, rails). Asserts that each row meets the
  next and that the line passes through the pole's axis. `--check`, `--fragments`.
  MAST_ARM_CURVE_SYSTEM.md, "Angled mast arms"
- `build_angled_arm_demo.py` -- builds the "Angled Mast Arm Demo" flat creative world (refuses
  any other; `--create` makes it): a two-lane street painted at 1:2 with a silver 1:2 arm across it
  from each side carrying Plumbizer Mount heads over the lanes, a gallery arm with every way of
  mounting to it (Plumbizer Mount on both sides, the separate plumbizer block, Overhead Mount
  heads under it, a beacon and a preemption detector on top), the same mounts on a straight arm,
  all twenty blocks in a grid, and every US push button sign plate (#412) on each US button, with
  a row of the arrowed plates at each arrow (`cwPl`/`cwAo` set in the placed NBT), an arm at every
  slope from a large, a thin and a pedestal pole (the narrow ones' bracket), and #415's skewed T
  junction at 1:2. Arms are laid by clicks (`server_use_item_on_blocks`), never set: each cell
  keeps its index in a tile entity. A far click is refused as unloaded even with `load: true`, so
  the builder moves the player to each batch first. Heads get their mount type by
  `/blockdata {mT:N}`.
- `build_slope_tilt_demo.py` -- builds the "Slope Tilt Demo" flat creative world (refuses any
  other; `--create` makes it), parts chosen with `--only`: `reflectors`, the road reflectors (#419)
  on every way a line can lie (each slope along Z and along X, drifting either way, so the 1:1 axis
  bit both ways), three colour pairs a panel, half `_pos` and half `_neg`, one line on a half-slab
  road; `tilts`, every tilting device at all thirteen body tilts (#416, `{tlt:N}` in the placed NBT)
  by four facings: head, head with a backplate, horizontal head with its backplate, a head over an
  add-on (both with backplates), head with the dynamic cover, head on a pole-top mount, pedestrian
  signal, blank-out and lane control, the camera, bell, GRIDSMART, Miovision, radar box and
  Vantage sensors and the preempt detector (their `DeviceTilt`), plus a row per mount type; `arms`, a 1:2, 1:3, 1:4 and 1:8
  street under an angled arm with its heads at the matching slope tilt; and `plates`, the
  street-name push button plates (#417) on each US button at each facing with short, typical,
  over-long and no names (`cwSn`); and `span`, a span wire strung by the Span Wire Tool with a
  head and backplate per tilt, each mount a block under the sagging cable; and `stencils`, the 130
  slanted stencils (#421) written straight from `road_paint_slant_stencils.json` (a row per
  marking, a column per slope and lean, each on a short lane of that slope, cells over a line a
  layer up). The `tilts` grid also has a row of dynamic guide signs on a centre post (#422). A backplate goes behind its head facing away from it (NSEWUD
  meta, the head's opposite), the cover in front facing the same way. MCMCP writes never generate
  terrain, so it pregenerates the site first and clears with MCMCP fills, not `/fill` (which skips
  unloaded chunks); a skipped write is printed.
- `gen_luminaire_arms.py` -- the luminaire arms (GitHub #99): Hapco-style truss arms 8/10/12/15 ft
  and Caltrans arms 6/8/10/12/15 ft (the truss arm's upsweep without its lower member), single and
  double, curved or straight (`upsweep`), in the six pole colours (`POLE_FINISHES`): 216 blocks; the
  Los Angeles upsweep arms 8/10/12 ft (with a tie rod; galvanized, silver, black) and the
  Anaheim Resort Area 8 ft scroll arm (green only: `FINISHES_FOR` sets a profile's finishes); the
  Van Nuys Special, a flat three-tine fork placed ON the pole's top (the one arm that leaves its
  plane: `Member.side`, three-element cells). Built
  like the mast arm curves (one block per cell, cell list and hitboxes in the generated
  `LuminaireArmProfile.java`) and placed by the same block class; the tip lands where every
  street light's neck expects an arm. Writes the per-cell OBJs, the pole-joint cells once per
  `CsmPoleFit`, the inventory icons, the blockstates and the enum; `--check`, `--fragments`.
  The blockstates are multipart (`forge_multipart.convert_obj`), and a double arm draws its single
  arm's cell files (the second arm at `y` + 180), so it writes none of its own
- `gen_truss_signal_arms.py` -- the truss signal mast arms (GitHub #99): two-chord signal arms,
  level top 6/8/10/12/16/20/24 blocks, sloped 8/12/16/20/24, and diagonal across a corner 5/8 steps,
  in galvanized, silver and black (`trusssignalarm<id><finish>`, 42 blocks; the long arms of #382
  are deeper at the pole and come last in the catalogue, so the shared stub numbers hold). Straight pipes cut at cell
  boundaries, saddle-cut pole ends with a clamp collar per `CsmPoleFit`, mount stubs per cell and
  side (identical ones shared as `trusssignalarm_stub_<n>.obj`). Writes the OBJs, the blockstates
  and `TrussSignalArmProfile.java`, whose `shape` packing is per cell; a diagonal arm's cell 0 has
  a sideways offset, which is how the block knows to move itself on placement. `--check`,
  `--fragments`. The blockstates are multipart (`forge_multipart.convert_obj`).
  MAST_ARM_CURVE_SYSTEM.md, "Truss signal mast arms". The same script writes a
  second family, the New York City guyed arms (`nycsignalarm<id><finish>`, 15 blocks: regular
  4/6/8, diagonal 4/6, in brown, galvanized and black; `NycSignalArmProfile.java`): a bent,
  tapered pipe under two guy rods, and the `metal_brown` texture it tints from `metal_silver`.
  Add a family in `FAMILIES`, not a new script
- `gen_decorative_poles.py` -- the decorative and historic street light poles
  (`decopole<id>`, `BlockTrafficPoleDecorative`: the LA electroliers, Hollywood, Anaheim #749,
  the reproduction post) AND their post-top fixtures in Lighting (`la*`, `repro*`). Lathes,
  fluted lathes, tubes and lantern frames into OBJ: per pole the shaft, base, cap and capital
  at each model end, the flank clamp turned into each flank, and the inventory icon (the pole
  blockstates are multipart, `forge_multipart.convert_obj`); per fixture the model and a shrunk
  `_inv`; the two MTLs, the blockstates and the paint and glass swatches in Core
  (`textures/blocks/decorativepoles`). `--check`, `--fragments` (tab lines for both modules and
  the English lang), `--stats` (triangles and boxes). See CONCRETE_POLE_SYSTEM.md, "Decorative
  and historic poles", and LIGHTING_SYSTEM.md, "Decorative and Historic Post Tops"
- `gen_concrete_poles.py` -- the concrete traffic poles (round and octagon, thick and thin):
  each end's model carrying its own half of the shaft (plinth, cap, tenon, plain), the four
  blockstates, the concrete accessories (silver blockstates retextured, their 16-gon body
  redrawn with UVs that suit concrete, and again as an octagon for the straight vertical
  sections) and the `concrete_light_pole` texture itself; `--check` fails on drift
- `gen_pattern_select_switch.py` -- the pattern select switch (`traffic_signal_pattern_switch`):
  its off and on models (the toggle moves, so on is geometry), the legend and lamp textures and
  the blockstate; prints the bounding box `BlockTrafficSignalPatternSwitch` uses; `--check` fails
  on drift. The legend is drawn marks, not lettering, so the output does not depend on fonts
- `gen_lane_control_aspects.py` -- the lane control signal's three preferential-lane faces
  (`bus_only`, `diamond`, `bus`, white over `off.png`; #439) and the face atlas
  `lane_control_signal_atlas.png`, a 4 x 4 grid in `LaneControlSignalType` ordinal order. The
  arrows and X's are hand-drawn tiles it only reads. Append to its `ORDER`, the enum and
  `LaneControlSignalAtlasTool` together, never insert. `--check`.
- `gen_preempt_detector.py` -- the preempt detector's model and blockstate: a small black optical
  head (octagon body, lens in a bezel, cable connector, stepped sun-shield fin) on a mount stub
  reaching down to a thin traffic pole in the cell below, so it sits on top of a mast arm; and on
  the same stub the arm-mounted confirmation lights (white and blue PAR lamps in a yoke, a red 360 degree
  dome), whose lens boxes `BlockPreemptConfirmationLight` must match; and the span wire versions
  of all four (`<name>_span`, #321): the device without its stub, hung on a collar and pipe from
  the top of the cell under a span wire mount; and the pole-side versions (`<name>_pole`, #338):
  the device on a bracket and clamp band reaching back into a vertical pole's cell; `--check`
- `gen_pole_controller.py` -- the pole/wall controller cabinets (#360,
  `signalcontroller_pole_<colour>`, `BlockTrafficSignalControllerPole`): a slim NYC-style
  upright cabinet (rain cap, door on three hinge knuckles, handle and lock, police panel, door
  louvres, data plate, side vents, a conduit that turns back into the pole or wall) as JSON
  models, one per `mount` actual-state value (`wall` rails, and arms with a clamp band sized for
  the `large`, `thin` and `pedestal` poles, CsmPoleFit's radii), the four colour blockstates
  (multipart through `forge_multipart.py`, the colour a child model under `states/<block>/`, since
  it only swaps the body texture and `powered` draws nothing), and `metal_green.png`, recoloured from `metal_brown.png`. The cabinet
  body must stay the same in every model: the Java box does not look at the mount. `--check`
  (pixels for the PNG), `--fragments` (lang in the four locales, tab lines)
- `build_pole_controller_demo.py` -- builds the "Pole Controller Demo" flat creative world
  (refuses any other; `--create` makes it): a tight NYC corner on four mast arms run by the
  galvanized cabinet on a mast pole, the same junction on black pedestal poles run by the black
  cabinet, a one-way street run by the green cabinet flat on a shop front (a lever inside powers
  it through the wall), and every colour on large, thin and pedestal poles and on a wall. Pole
  cabinets are powered from the foot of their pole, by a redstone block under the walk below the
  pole's base. `--only <parts>` rebuilds a
  part in place; drives the game through the orchestrator by instance id
- `gen_pole_bases.py` -- the bolted bases of the painted thin, thick and impact resistant
  traffic poles (square, squircle, slim, pedestal) as OBJ, borrowing the pedestal pole's mesh
  and lathe; the impact resistant pole's tube; and those fifteen poles' blockstates, whose one
  `foot` property carries the base and the reach-down extension; `--check` fails on drift
- `gen_pedestal_pole.py` -- the pedestal (pedestrian) traffic pole: lathes the tube, domed cap,
  tapered base with its access door and the clamp bracket as OBJ, and emits the five
  blockstates plus lang/tab fragments; `--check` fails if the tree has drifted from the script
- `gen_pole_finials.py` -- the six cast finials a pedestal pole wears on top (ball, acorn,
  urn, spire, flat cap), each one lathe sharing the collar that sleeves over the pole below,
  plus the blockstate; borrows the pedestal pole's lathe rather than copying it, and the urn
  is cut by a fluted lathe that takes its normals from the surface; `--check` fails on drift
- `gen_signal_pole_mount.py` -- the traffic signal pole-top mount (`tlpm*`): one model per
  pole fit (large / thin / pedestal) and stub (a centred collar when a head stands on it, the
  old rear stub otherwise), and the five colour blockstates keyed on `polefit` and `centred`
  (`BlockSignalPoleTopMount`); also the signal cluster pedestal mount's blockstate (hidden world
  model) and its item icon; `--check` fails on drift
- `gen_pole_fit_models.py` -- the `_thin` and `_pedestal` copies of every side-mounted arm that
  clamps to a pole (light mounts, NOV tapered masts, SCE light mounts), with
  the pole-end plate moved back to the thinner pole's skin, and the `polefit` variant block in
  each arm's blockstate that swaps them in. Its catalogue is the one list of which arms adapt
  to the pole behind them (`ICsmPoleFitted` / `CsmPoleFit`); `--check` fails on drift
