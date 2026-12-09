# Roads & Traffic: road signs

The road sign generators and the rules they share (face sources, texture size, plate backing, LED
signs).

Moved out of the repository `CLAUDE.md`, which links here; read this file when working on what it
covers. Scripts live in `dev-env-utils/scripts/` (Python 3, Pillow) and are run directly.

- `gen_dynamic_street_sign_texture.py` -- inventory/particle texture for the dynamic street sign block
- `gen_bike_route_shield.py` -- the bicycle route markers (MUTCD M1-8 and M1-9) for the
  shared sign atlas, which had no bicycle marker. M1-8 is the 2004 book's drawing; M1-9 is cut
  from the 11th Edition's Figure 9D-1 (no SHS drawing has the current design). Paints out each
  sample number, squares each for its cell, stamps cells (5, 10) and (7, 10) into the
  committed atlas (touching no other pixel) and prints the four placement values
  `GuideSignShieldType.BIKE_ROUTE` and `US_BIKE_ROUTE` carry, measured off the numerals it
  removed; `--check` fails on drift. Run `gen_route_markers.py` after it
- `gen_route_markers.py` -- the Dynamic Route Marker Sign's assets: one face texture and one
  gray back per route shield, cut from the guide sign atlas that already ships, plus the three
  shift models and the blockstate whose `shield` variant picks the marker. The shield list and
  its order are parsed out of `GuideSignShieldType` rather than repeated, since the ordinals
  are serialized. Faces are 128 px, backs their 64 px source; shields with identical pixels
  share one texture and the orphans are deleted; `--check` fails on drift
- `gen_road_markers.py` -- the mile markers (D10-1 to D10-5, `BlockMileMarkerSign`) and the post
  markers: the mile marker plates drawn from the book's dimensions with MILE in the FHWA series
  and cut into near-square cells (one per quarter of the texture, so a 1:5 plate does not blur),
  the glyph sheet (Series D numerals, the guide sign font's numerals cut from its atlas,
  NORTH/SOUTH/EAST/WEST in Series B), the three shift models and blockstates, and
  `MileMarkerLayout.java`, every slot and glyph the baked model draws the number from, so the
  two cannot drift; the OM1-OM4 object markers from the book's drawings and the U-channel and
  flexible delineators, each a settling `BlockWorkZoneDeviceDiagonal` on its own post. `--apply`
  inserts the four languages' lang lines; `--check`, `--fragments`, `--sheet`
- `measure_shield_legends.py` -- where each state, DC and province route marker on the sign atlas
  sets its route number (cap height, width, centre, colour): fits the largest two-digit number
  into the face region under a seed point and writes the values into `GuideSignShieldType`.
  Run it after `GuideSignAtlasTool` regenerates the atlas; `--check` fails on drift. The markers
  themselves are sourced public-domain SVGs, provenance in `guidesign/shields/SOURCES.md`
- `gen_gap_signs.py` -- the signs that filled the 2026-09 catalogue review's gaps (Keep Left,
  Speed Limit 10/60/70, reverse curves, advisory-speed and distance plaques, No Passing pennant,
  ...): one catalogue of registry + four-language display name + plate shape + face, the face
  either the official FHWA drawing through `shs_signs.py` or, where the book has no sign at the
  mod's wording, Highway Gothic text through `render_sign.py`; fitted at the plate's aspect,
  blockstate cloned from a same-shape sibling, `--apply` inserts the lang lines and tab lines
  after each sign's sibling; `--check` fails on drift (faces and `_back`s, each stored at its
  plate's size through `sign_texture_size.fit`). Silhouettes that are none of the eight
  shapes use the `yield_sign` model with a gray `_back` texture on slot `2`. The 11th Edition
  MUTCD signs are rows in `mutcd11_signs.py` (registry, designation, shape, tab section, four
  names), drawn by `S24` from the 2024 book; their sibling is `'@<section>'`, which places the
  sign by English name in that section of `CsmTabRoadSigns` (each section runs in name order).
  `--only a,b` limits a run to those registries. A `paddle` registers as `BlockInStreetSign`.
  Every new blockstate is written before the first face is fitted (`sign_texture_size` measures
  the plates once), so a run that adds many signs stores each at its plate's size
- `mutcd11_signs.py` -- data only: the 11th Edition signs `gen_gap_signs.py` adds. Push-button
  signs (R10-3/R10-4 series, R10-24/25/26) are left out on purpose: the push buttons carry
  their own faces. The bicycle destination guide signs (D1-xb/c, D2-xa) are dynamic guide sign
  templates instead, and M1-8 / M1-9 are Dynamic Route Marker Sign markers (TRAFFIC_SIGNS.md,
  "The 11th Edition MUTCD Signs")
- `gen_guide_sign_symbols.py` -- the legend symbols of the dynamic guide sign
  (`GuideSignSymbolType`): the bicycle, cut white-on-transparent from the 2024 D2-1a drawing
  (everything inside the green field above the legend), written as
  `guidesign/shields/symbol_bicycle.png` for `GuideSignAtlasTool` and stamped into atlas cell
  (6, 10) of the committed `sign_atlas.png`, touching no other pixel. `--check` fails on drift
  in either file and when the enum's aspect is not the drawing's
- `gen_sign_plates.py` -- the plate families cut from existing templates by moving the plate's
  edges (2:3 `tall_r7`, 3:1 `strip_third`, 4:1 `strip_quarter`, 1.6 `lane_wide`, 7:6
  `squat`), each with its `setback` and `back_to_back` twins; `--check` fails on drift
- `shs_signs.py` -- accurate sign faces from the FHWA Standard Highway Signs drawings (public
  domain): fetches the 2004 book chapters and the interim per-sign ZIPs into the gitignored
  `_shs_cache/` on first use (~8 MB a chapter, so a fresh clone's `--check` needs the network
  once), then strips a dimensioned book page down to the sign -- the filled paths, the strokes
  heavier than a dimension line and the glyphs set in a Highway Gothic font -- and renders it
  with alpha. `recolour` maps the drawings' print colours onto the mod's palette, `fit_plate`
  squishes a face to the square texture its plate stretches back out. `find` locates a sign's
  page by legend; the page map lives in `gen_gap_signs.py`'s catalogue. `sign2024(code)` reads
  the 2024 edition (the 11th Edition designs) by designation off the bookmarks of three books
  (Release 6 Regulatory, Releases 1-4 Regulatory/Warning/TTC/School, Release 6 Guide: ~190 MB,
  fetched into `_shs_cache/` on first use). Those pages draw dimension lines at 0.5 pt and
  ticks as 0.5 pt fills, so 2024 mode raises the stroke threshold to 0.75 pt, drops fills under
  1 pt thick, keeps round colon dots under `MIN_FILL_PT`, and clips the render to the sign's
  outline (`_clip_to_outline`) with white under it. Words there are outlines, not text:
  `replace` and `mirror_symbols` cannot work on them (`S24(..., flip_band=...)` mirrors only an
  arrow's band of the face for the other hand)
- `gen_official_faces.py` -- swaps an EXISTING road sign's face for its SHS drawing: reads the
  sign's own blockstate for the plate model and the texture it paints (slot `1`, often not
  named after the registry), measures the plate's aspect off the model's `#1` faces, and
  writes that texture, at its plate's size (`sign_texture_size.fit`), and nothing else -- registration and blockstates are untouched, so
  `--check` is a byte comparison and a batch reverts with `git checkout`. `--sheet` makes the
  before/after contact sheet a batch is reviewed on; `--verify-sheet` puts each unverified
  match-table guess beside its cited book page. `replace=('50', '35')` re-sets the one numeral
  a page draws. Also the drawers for signs with no drawing (book panels with the mod's legend,
  public-domain MUTCD SVGs in `artwork/`, photo-measured panels). Every set legend uses the real
  FHWA Series B-F, extracted from the book at run time and never committed; see "Where Sign Faces
  Come From" in `assets/docs/TRAFFIC_SIGNS.md`
- `gen_large_custom_signs.py` -- road signs whose plate is several blocks across (the 5 x 3
  TRUCKERS panel): an OBJ plate centred on the placed block for each shift, since a JSON element
  cannot reach past -16..32, plus the blockstate with a slot-fitted inventory transform;
  `--art <dir>` rebuilds the face textures from the source art (not in the repository),
  `--from-existing` reduces the committed ones to the catalogue size; `--check` fails on drift
  and on a face texture not at its catalogue size
- `sign_texture_size.py` -- the road sign texture resolution rule every sign generator applies:
  measures each sign texture's largest plate off every model that draws it (JSON faces through
  their UV window, OBJ polygons through their UVs) and gives the smallest power of two with at
  least 85.3 texels a block (128 px to 1.5 blocks, 256 to 3, 512 to 6, never below 128);
  `fit(img, path)` reduces with the one approved filter (linear-light area average, light
  unsharp on opaque pixels). `--all` lists every texture over its size. See "Texture
  resolution" in `assets/docs/TRAFFIC_SIGNS.md`
- `cap_sign_textures.py` -- `--check` fails on any road sign texture above its plate's size,
  whatever wrote it, and names the fix; `--apply` reduces only the ones no checked generator
  writes (hand-made faces, retired one-off scripts' output); `--claims` lists who writes each.
  `SignTextureSizeTest` holds the same rule in the build
- `detect_legend_series.py` -- measures a sign's original texture (first git version): each legend
  line's centre, cap height and nearest FHWA series, for a remake's `layout=`
- `fix_sign_plate_backing.py` -- recesses the bare-metal face behind a hand-built sign plate's
  art, which z-fought with it from a dozen blocks out; rewrites a model only if it can reproduce
  the file byte for byte first, so the diff is the geometry and nothing else. `--apply` repairs,
  `--check` fails on a plate that still has the defect (`SignFaceDepthTest` holds the same rule
  for road signs); the pull request integrity job runs `--check` over every module's models, so
  a generated model with the defect is fixed in its generator
- `gen_octagon_sign_back.py` -- the STOP (octagon) sign's back: one plane cut to the octagon by
  `octagon_sign_back.png` in place of the four plate boxes' overlapping back faces (#358), patched
  into the six octagon models in place. The planes carry a zero-angle rotation, without which a
  diagonal STOP sign drew its back square to the world (#392, `SignDiagonalModelTest`);
  `--check` fails on drift
- `gen_led_signs.py` -- the LED-enhanced flashing STOP / WRONG WAY / DO NOT ENTER / PEDESTRIAN
  signs and the pedestrian arrow plaques: composites the border LEDs into the plain sign's face
  texture as a two-frame strip (one 100 ms blink a
  second, timed by the `.mcmeta` so every sign in the world blinks in step), writes the OptiFine
  `_e` companion on the same clock, and clones the plain sign's blockstate, so no model changes.
  The LED positions are read off each base texture's own outline, not hard-coded, and the strip
  is drawn at the base's size (the plate's). Re-run it whenever a base face changes; `--check`
  fails on drift
