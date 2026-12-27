# Building Materials

Wall materials, glazing, finishes, doors, stairs and railings, ceilings, framing and the construction site, and the ceilings demo.

Moved out of the repository `CLAUDE.md`, which links here; read this file when working on what it
covers. Scripts live in `dev-env-utils/scripts/` (Python 3, Pillow) and are run directly.

- `gen_cmu.py` -- the four concrete masonry sets: the coursed textures, and the five
  blockstates and six models each set needs. The bond is drawn at 8 x 4 px, two units across
  a block and four courses up it, because a real 8 x 16 in unit does not divide sixteen
  pixels; `--check` fails on drift. Its stairs states come from `vanilla_stairs.py`, vanilla's
  rotation table written out as forty whole states: Forge keeps the last rotation of separate
  property variants rather than adding them, so never split stairs into one block per property
  (`CsmStairsBlockstateTest`)
- `gen_masonry.py` -- the four brick colours: each a block/stairs/slab/fence set, reusing
  `gen_cmu.py`'s blockstates and models, plus soldier, header and weep-hole trim blocks
  (`BlockBrickTrim`, one class constructed by name). Drawn at 32 px, 16 x 4 units and eight
  courses a block, because at 16 px the only bond that tiles is the CMU's own; `--check` fails
  on drift
- `gen_stucco.py` -- the three stucco finishes (smooth, sand float, knockdown), each a set on
  `gen_cmu.py`'s blockstates with one 32 px texture on every face. The noise wraps at the tile
  edge and its lattices (3 and 5 cells) deliberately do not divide the tile, or the mottling
  reads as a grid; `--check` fails on drift
- `gen_siding.py` -- the four siding profiles (fiber cement lap, board and batten, cedar shingle,
  vinyl), one colour each, as sets on `gen_cmu.py`'s blockstates, and the knotty cedar V-groove
  paneling set (Interior Finishes). Courses are 8 px on a 32 px texture so a slab's edge lands on
  a course line; `--check` fails on drift
- `gen_screen_blocks.py` -- the breeze blocks (`BlockBreezeBlock`, four patterns in three
  colours: the pierced face, a darker web drawn on seven slices inside the block so a hole has
  walls, and the plain edge) and the slatted timber screens (`BlockSlatScreen`, teak, oak, walnut:
  slats on one edge of the cell, rails capping each run by actual state); `--check`,
  `--fragments`
- `gen_cladding.py` -- the four metal and panel cladding profiles (corrugated, standing seam,
  insulated panel, composite panel). The profile is shaded into a 32 px texture rather than
  modelled, with every rib pitch dividing the block; `--check` fails on drift
- `gen_stone.py` -- the three stone veneers (ashlar, fieldstone, cast stone). Fieldstone is a
  Voronoi partition measured on a torus, so its stones wrap across block seams; `--check` fails
  on drift
- `gen_window_treatments.py` -- window blinds, shades and curtains (`BlockWindowTreatment`): the
  parts that belong to the whole blind (headrail, bottom rail, bunched curtain) drawn only on the
  course or end they belong to; `--check` fails on drift
- `gen_flooring.py` -- the floor finishes: one-pixel overlays (`BlockFloorFinish`, carpet, vinyl
  and ceramic tile, hardwood, polished concrete, rubber) whose blockstates pick a turn or a second
  drawing per block position so a floor shows no repeat, full blocks of the other finishes
  (`BlockFloorFinishBlock`, the same textures and picks), and the polished concrete and hardwood
  full-block sets; `--check` fails on drift
- `gen_stairs_railings.py` -- the Stairs & Railings tab (`BlockStairRailing`, `BlockStairFlight`):
  27 railings in eight styles (picket, round-rail picket, two-line pipe, cable, glass, wall
  handrail, square and turned balusters) and six stairs. Every railing part is built from one
  nosing line per shape (level, mid, top, foot, each both ways, and the level cell cut back at
  either corner for landings, #400) as OBJ, a set and MTL per finish,
  with a JSON icon from the level cell; the stairs keep vanilla's volumes and rotations without
  uvlock so the nosing stays at each tread's front; `--check`, `--fragments`, `--report`
- `gen_escalators.py` -- the Escalators & Walkways tab: the tread textures (still, and the
  eight-frame moving sprite once a belt speed, each `.mcmeta` timed so it scrolls exactly at that
  speed: normal 2 and 3 ticks in turn, slow, fast, express), the landing plate, steel and panelled balustrades, the Escalator Module,
  the planner icon, the cell's particle-only blockstate (its geometry is baked in Java by
  `EscalatorCellModel`), and every lang key the planner, its screen and its messages use;
  `--check`, `--fragments`
- `gen_ceilings.py` -- the modern ceiling finishes (`BlockCeilingFinish`, full blocks): tegular,
  fissured and embossed tiles, perforated metal and pressed tin as `cube_all` textures with the
  relief shaded in; wood slats and corrugated metal storing the axis they run along; the open cell
  and exposed T-bar grid as cutout elements at the bottom of the block; `--check`, `--fragments`
- `gen_acoustic_ceilings.py` -- the hanging acoustic baffles (`BlockAcousticBaffle`, joining
  along their axis, edges only at run ends) and clouds (`BlockAcousticCloud`) in the linear
  lights' ten finishes, drawn with the same Core textures (imports `gen_linear_lights.py`);
  `--check`, `--fragments`
- `gen_wall_finishes.py` -- wall finishes hung on any wall (`BlockWallFinish`: paint, wallpaper,
  ceramic tile, acoustic panels, beadboard, slat wall) with caps, edge trims and frames drawn only at the
  edges of a joined run, runs turning inside corners and wrapping outside ones (the finish with the
  corner on its left draws the column, `_outer_left*`; the stripes too), and the corner guards
  (`BlockCornerGuard`) that wrap an outside corner
  into the next cell, and the wall fittings: stripes, room signs and the nurse station glass
  screen, whose runs turn L and T corners keyed on Core's `shape` (`screen_models`: corner pieces
  cut and turned from the screen's shoe and glass by `corner_elements.py`, a post where they
  meet); `--check` fails on drift
- `gen_doors.py` -- the doors: two halves per door, left and right hinge, and the open pose written
  as the closed model turned a quarter about the hinge pivot the swing renderer shares; the door
  closer's parts and item; and, through `gen_cathedral_doors.py`, the cathedral doors (a leaf's
  cells, the arch head stepped a pixel row at a time, geometry parents shared by the three
  variants), the tympana and the carved panelling; and, through `gen_wood_doors.py`, the style
  doors (#429): sixteen wood styles x eight finishes and four metal doors, original 16 px faces,
  geometry parents per hardware kind (`wooddoor_geo_*`) and per-door texture-only children, the
  Dutch doors' own blockstate (the upper half open while `open` or `reversed`, their "top open"
  bit), lang in four languages and tab lines naming `BlockBuildingDoor`, `BlockDutchDoor` or
  `BlockSaloonDoor`; `SALOON_FOOT`/`SALOON_TOP` are shared with `BlockSaloonDoor`;
  `--check` fails on drift
- `build_doors_windows_demo.py` -- a demo of the style doors and the new windows (#429) through the
  MCMCP orchestrator: every style door in every finish, a paired double door, Dutch doors (one
  with its top open), a saloon pair, the four metal doors, and each timber finish's window,
  divided, shuttered and arched windows, plus a run of windows
- `gen_address_plaques.py` -- the address plaques (#364, `buildingmaterials/plaques/`): the glyph
  sheet (four fonts at a 52 px cap, on a square 1024 sheet, three of them OFL faces fetched into the gitignored
  `_font_cache/` as `gen_ads.py` does, the fourth Mica Open Highway Series C), the body sheet of
  nine-slice plate tiles and its `_e` (the lit lens), the item icons, the blockstates and models,
  and `PlaqueSheet.java`, the glyph metrics and tile positions the baked model lays text out from;
  `--check` fails on drift, `--fragments` prints the lang and tab lines, `--sheet` a contact sheet.
  The layout itself is `PlaqueLayout.java`; `CSM_PLAQUE_PREVIEW=<png> ./gradlew test --tests
  '*PlaqueLayoutPreview*'` draws every style head on from it without a client (DOORS.md "Address
  plaques")
- `build_address_plaques_demo.py` -- builds the #364 test street in a flat world named "Address
  Plaques 364" (refuses any other; `--create` makes one) through the orchestrator by instance id:
  three brownstones with stoops, hooded doors, transom numbers, a plaque and a lit box beside each
  door and a vertical stack on a pier, and a gallery wall of every style with 2 to 5 digits, flat
  and stacked. Places blocks, then writes each plaque's NBT, and checks every plaque block placed.
  It also builds the glazing windows street (#357, `windows()`, x 65..175): every finish in every
  pattern, the depths with 2- and 3-tall stacks and every sill and head, open sashes, arched tops,
  a two-storey brownstone with a canted and a 90-degree bay (`bay()`, spandrel panels at base,
  floor line and top) and a canted bay per finish. `stack()` writes a window the way hand
  placement and clicks leave it (meta `facing | depth << 2`; `pt`, `op` on every block, `sl` on
  the foot, `ar`, `hd` on the top, `pn` on a panel); `bay()` and `facade()` are reusable for
  other test worlds
- `gen_garage_doors.py` -- the garage doors, opener and hanger: textures, the part models drawn
  on the edge of the door they belong to, the sectional door's ceiling runs and tracks and the
  opener's rail as OBJ per length, and the multipart blockstates; also the six roll shutters
  (#427), drawn with the wall to the north since they stand in front of the opening;
  `--fragments` prints the lang lines; `--check` fails on drift
- `gen_folding_grilles.py` -- the folding mall grilles and their pockets (#426), three finishes:
  the cutout lattice and post textures, the straight part models drawn east-west and turned, the
  corner as a quarter-circle OBJ drawn for `ne` and turned (its arc SHARED with
  `TileEntityFoldingGrilleRenderer`), the multipart and pocket blockstates; `--fragments` prints
  the lang lines; `--check` fails on drift
- `gen_glazing.py` -- the glazing: eight kinds of glass (clear, three tints, one-way, wired,
  bullet-resistant, frosted) as blocks and panes that join into one window with a frame only
  around its outside. One-way glass is two textures on two faces, since the back of a face is
  never drawn; a pane arm is drawn east and west, never turned 180; `--check` fails on drift
- `gen_glazing_windows.py` -- the glazing windows (#357): eleven frame finishes, each a straight
  window and a 45-degree canted bay corner, and for the eight timber finishes (`TIMBER`) a divided,
  a shuttered and an arched-fanlight preset (#429). Writes the frame and stone textures (named
  `window_frame_*` / `window_stone`, never `glass_*`, which would put them in the translucent
  pass), an empty base model per finish (particle only), the twelve-variant facing x depth
  blockstates, the inventory icons and item models; `--fragments` prints the lang lines (blocks,
  tooltip, action-bar messages) and the tab lines. The geometry is `WindowLayout.java`'s, laid out
  at run time from joins, stack and stored settings (WALL_MATERIALS.md "Glazing windows");
  `--check` fails on drift
- `gen_scaffold.py` -- the frame scaffold: its textures, part models and the multipart blockstate
  that picks frames, braces, deck, jacks and guardrails from the neighbours, plus the three add-on
  items' icons. Stored: the frame axis and the add-ons (ladder frame, netting, casters), one bit
  each; everything else is actual state, so the look can change here without touching a placed
  block. Sides are three-valued (scaffold/open/rail) to hold the state count at 5,184; `--check`
  fails on drift
- `gen_formwork.py` -- the construction site's formwork, shoring and rebar: wall and column forms,
  the stack-aware post shore, and rebar mat, dowels, column cage and bundle. Reuses gen_scaffold's
  element helpers so every face has fitted UVs; `--check` fails on drift
- `build_ceilings_demo.py` -- builds the modern ceilings demo in a flat creative world named
  "Ceilings Demo" (refuses any other; `--create` makes one) through the orchestrator by instance
  id: a drop-ceiling corridor with a section of each ceiling finish and every troffer in its tiles
  (a plenum with pipe and duct over the open grids), an open office of baffles over hung linear
  runs with clouds, ducts and a pipe rack, and a gallery of every light, baffle, cloud, duct and
  pipe finish. Sets blocks only, and checks every block the five ceiling generators register was
  placed
- `gen_crane.py` -- the tower crane mast in three liveries: 3D corner chords, and the lacing drawn
  into a cutout texture on a plane per face -- a 1x1 face's chord-to-chord diagonal is not an angle
  an element can be turned to, and a texture diagonal can be any angle and meets the chord at the
  cell edge; `--check` fails on drift
- `gen_earthworks.py` -- the trench plate (edge bar only on open sides, so plates side by side are
  one plate), the stacking trench box, and soil/gravel/sand stockpiles in eight layers like snow;
  `--check` fails on drift
- `gen_logistics.py` -- the construction site's loads: brick, block, drywall and bagged concrete
  pallets, lumber stack, insulation rolls, pipe and conduit bundles, wire spool (one axial class,
  `BlockSiteAxialProp`); round things are a square plus the same square turned 45; `--check`
- `gen_facilities.py` -- build-to-size shipping containers, roll-off dumpsters and compactor receivers (four colours,
  `BlockSiteShell`: walls only on outside faces, rails only on outside edges), the job trailer's
  wall and window (`BlockJobTrailer`: built hollow, each face inside or outside by whether its
  space has trailer above and below; its door is a `gen_doors.py` door), plus the portable toilet,
  gang box and concrete washout (`BlockSiteFacingProp`), and the store trash compactor: its
  build-to-size receiver container and its power unit, charge box, hopper and control station;
  `--check` fails on drift
- `gen_fencing.py` -- the site and chain-link fences (one class, `BlockSiteFence`): temporary
  fence with and without privacy screen, silt fence, stacking chain-link in two finishes and its
  barbed-wire top. The mesh is a zero-thickness cutout plane, a panel is drawn once running east
  and turned by the multipart blockstate; `--check` fails on drift. The stepped run (#428) is
  drawn here too: the chain-link step post and step panel (`*_step_post_*`, `*_step_mesh`,
  drawn in the cell above with AO off) and the barbed top's `barbed_top_step`, and the
  blockstates key them off the six-way chain-link and three-way barbed side values
  (CONSTRUCTION_SITE.md, Fencing). `--check` compares bytes, so a CRLF working copy of a file it
  writes reads as drift though git sees no change: `.gitattributes` checks every text file out
  as LF, but a file checked out before it was added stays CRLF until git writes it again
- `gen_framing.py` -- every asset the framing family ships: the textures, the shared geometry, and
  each of the 32 blocks' models and blockstate, from one catalogue. `--check` fails on drift,
  `--fragments` prints the lang and tab-registration lines. It was made to reproduce the
  hand-built first block byte-identically before any other block entered its catalogue, which is
  the only way to know a generator describes what was actually looked at in game
