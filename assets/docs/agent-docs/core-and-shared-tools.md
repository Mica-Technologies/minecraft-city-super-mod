# Core and shared tools

Scripts that serve every module: the block index and guidebook reference, the Fabricator audit, the
atlas budget, the model checkers and `model_depth.py`, the benchmarks, the module-split audits, the
release checks, the MCMCP orchestrator client, and Core's wayfinding panel assets.

Moved out of the repository `CLAUDE.md`, which links here; read this file when working on what it
covers. Scripts live in `dev-env-utils/scripts/` (Python 3, Pillow) and are run directly.

- `gen_common.py`, `gen_cli.py`, `sound_common.py` -- what the generators share; import from them
  instead of copying a helper. `gen_common.py`: PNG and JSON contents, colour clamping, vectors,
  UVs. `gen_cli.py`: the command line (write, `--check`, `--fragments`) for a generator that writes
  one folder per kind (`folders_main`, with `write_folders`), writes a whole `assets/csm` tree
  (`tree_main`) or returns `{path: bytes}` (`outputs_main`); `test_gen_cli.py` tests that a check
  catches drift. `sound_common.py`: the OGG writer and command line of the sound generators. What
  only one subsystem shares stays with it: `gen_furniture_residential.py`,
  `gen_healthcare_wards.py`, `gen_venues_common.py` and `venues_units.py`, `gen_cmu.py`,
  `life_safety_gen_common.py`
- `gen_part_textures.py` -- crafting part textures, item models and recipes; validates ingredients before writing
- `gen_fabricator_textures.py` -- CSM Fabricator block textures
- `csm_block_index.py` -- resolves every block to its registry name, package and creative tab by parsing the sources; importable as a module by other scripts
- `gen_wiki_reference.py` -- the guidebook's block catalogue under `docs/reference/`, generated from that index.
  The site publishes only what is committed, so `--check` (writes nothing, exits 1 on drift) runs on every pull request
- `audit_fabricator_costs.py` -- mirrors the Fabricator cost rules against that index to sanity check what every block costs, without launching the game
- `atlas_budget.py` -- how full CSM leaves the block atlas: collects every sprite the game loads
  and packs them with a port of Forge's `Stitcher`. Warns above 95% of 8192 x 8192 and exits 1
  once the atlas outgrows it (which silently doubles its GPU memory and stitch time). Run it
  before adding a large batch of textures; see "Memory" in PERFORMANCE_AND_SECURITY.md
- `model_depth.py` -- separates the coplanar faces that z-fight in JSON block models. Every
  JSON-model generator runs it at the end of `generate` / `write_all` (the furniture, novelties and
  Parks generators, the Life Safety catalogue in `life_safety_gen_common.py`, the Building
  generators and the exit signs, via `separate_dirs` where files go to one folder per kind, and
  `separate_outputs` where a generator builds them in memory first; `keep=` pins a face a
  renderer draws over, such as the preempt confirmation lights' lenses): it takes the models a blockstate draws together (under 0.2 px apart, opaque, different pixels where
  they overlap, measured off the textures) and moves the smaller face along its normal by growing
  its box, in models that generator wrote only, at most 0.65 px in all. `model_depth.py <module>
  [--apply] [--models ...]` runs it once over hand-made models, writing only the numbers that move
  and more carefully: 0.45 px at most, and never the stacked end caps of a round shape made of
  turned copies (fanning those out stair-steps a pole's end). Never run it over a generator's
  output or over a model a generator reads (the silver pole parts `gen_concrete_poles.py` copies,
  the lamp models `gen_lighting_lit_atlases.py` reads, the sign plates `gen_official_faces.py`
  measures). Draw a detail flush and let it separate it; see Residential Furniture in
  `NOVELTIES_SYSTEM.md`. After separating it prunes: a face is removed when every point just in
  front of it lies inside a closed box of the same model (all six faces present, every one opaque
  in every texture set the model is drawn with, child models and Forge blockstate textures
  included). A box's volume hides nothing, only its faces do, so an open box (a basin, a crate
  with no top) never hides what is inside it. `--prune` / `--prune-only` do it once for hand-made
  models, deleting only the removed entries from the file's text
- `model_uv.py` -- keeps every face inside its own texture (#465). A UV past 0..16 is not repeated:
  the game reads whatever sprite lies next to it in the atlas, so a box longer than a block showed
  another block's pixels. `model_depth.separate` runs its `wrap` last, so every JSON-model generator
  has it: a face past the edge is shifted back, one up to a tenth too long is fitted, and a longer
  one has its box cut where the texture starts again (the cut faces left out). Run alone it lists
  the models that still have one, `--apply PATH...` puts right hand-made ones, and
  `ModelUvRangeTest` fails the build on any
- `forge_multipart.py` -- turns a generator's Forge blockstate whose properties only swap
  textures into multipart (one model location; a child model per texture set under
  `states/<block>/`); `verify_multipart_conversion.py <rev> --changed` checks the result draws
  every state as the Forge form did (PERFORMANCE_AND_SECURITY.md "Memory"). Its second entry
  point, `convert_obj`, turns a Forge blockstate of OBJ models whose properties pick parts (cells,
  stubs, ends) into multipart, the OBJ options in each location (`obj_location`), checking state by
  state; `forge_obj_parts` and `obj_multipart` let a generator edit the parts table in between
  (the double luminaire arms)
- `corner_elements.py` -- corner pieces for runs that turn corners by themselves (#428, Core's
  `CsmRunCorners`), made from the run's body when every element of it runs the block's width:
  `outer_corner` and `inner_corner` (turning right; `mirror_x` gives the left-turning ones),
  `clip`, `turn` and `mirror_x` for plain JSON elements that keep each face's texture window, and
  the `SHAPE_*` multipart condition strings. Imported by `gen_transit_platforms.py`,
  `gen_transit_airport.py`, `gen_park_amenities.py` and `gen_wall_finishes.py`; elements with
  their own rotation are refused (a raked bench back draws its corner another way)
- `verify_obj_multipart.py <rev> --changed` -- checks every OBJ blockstate `convert_obj` wrote
  draws each state and the item as its Forge form at that revision did, triangle by triangle
  (positions, texture coordinates after flip-v, textures) and its particle, files read at the
  revision for the old form; about 40 minutes for the light pole families
- `audit_model_weight.py` -- how heavy every JSON block model is: quads per model and module, the
  heaviest models, and how many of their faces are hidden by the model's own closed opaque boxes
  (what `model_depth.py`'s pruning would remove). Offline, a few seconds a module
- `gen_wayfinding.py` -- the wayfinding panels' assets (#307), for all three blocks: Core's two
  512 px sheets (the glyphs: Series D from the committed highway font, with the fourteen ASCII
  symbols the font lacks drawn in its stroke, and a white swatch; the icons: 46 pictograms and two
  arrows as alpha masks in 64 px cells) and `WayfindingSheet.java` from the same metrics, the empty
  world model, and the airport, hospital and generic panels' blockstates and item models;
  `--check` (the Java too), `--sheet` (an icon review sheet)
- `mcmcp_orchestrator.py` -- a minimal MCP client for the MCMCP orchestrator over its stdio shim,
  for build scripts: every call names its game by instance id, so a script cannot land in another
  running game (a fixed port such as 25586 belongs to whichever game bound it first, which has
  been a live server). New scripts should use it rather than `csm_bench.py`'s port client
- `audit_obj_models.py` -- checks generated OBJ models for the faults that only show up in game:
  coplanar overlapping faces and faces lying on a block boundary (both z-fighting), inconsistent
  winding (a surface that culls from the side you are looking at), and open boundary edges
- `audit_model_closure.py` -- the repo-wide sweep for block models you can see straight through
  (#397): every `.obj` under every tree's `models/` (`--kind json` for the JSON block models, their
  elements turned into quads with rotation and parent elements applied; `--kind all`), worst
  first, or the files named. Casts rays from fourteen
  directions and reports the worst direction's share that meets a back face first (nothing
  drawn there), split into open directions and the ones the model mounts against (a ceiling
  light seen from above), which `audit_obj_models.py` excuses but a slab, glass ceiling or the
  inventory does not; plus open edges and single-sided flat panels. A double-sided panel (a
  plane and its reverse) counts as drawn. `--threshold`, `--mounted`, `--folder`, `--json`,
  `--max-flagged`; about ten minutes for the whole tree. Read it with judgement: a submodel part
  (an arm cell, a tank band, a pole ring) is open where it meets the next part by design and
  scores high on its own; the whole block is what matters
- `preview_block_model.py` -- renders a Forge JSON element model or an OBJ against its texture offline, with Minecraft's face winding and UV origin, so stretched UVs and transparent bleed can be caught without launching the game
- `audit_inventory_renders.py` -- measures, in a running dev client, how far every OBJ-backed item
  actually sits inside its 16px inventory slot, by putting each one alone in a hotbar slot and
  differencing the frame against the empty slot (the slot rectangle calibrated off a vanilla cube).
  `--fix` recentres and rescales the ones that hang out, editing the values where they sit so the
  compact JSON style most of these blockstates use survives. Whether an inventory render fits
  cannot be read off the blockstate -- an offline estimate of this was wrong on most of the tree --
  and the translation in a Forge blockstate transform is in BLOCK units, not the 1/16 a vanilla
  `models/item` display uses. A correction needs a rebuild AND a client restart to re-measure: a
  resource reload does not rebake these, and stopping the Gradle task leaves the game JVM holding
  the MCMCP port, so the next run silently measures the stale client
- `csm_bench.py` -- builds a dense grid of CSM content in a throwaway world and measures client
  frame time against it over MCMCP (`build` / `measure` / `compare`). It pins the time, weather and
  view distance, and refuses to report a figure taken while the frame rate is sitting at the
  configured cap or before the scene has finished loading -- both of which have produced confident
  nonsense before
- `csm_bench_attribute.py` -- answers "where does the frame time actually go" by deleting one
  category of block at a time and differencing. Subtractive rather than instrumented, so it cannot
  be fooled by a mistaken belief about which code runs
- `audit_package_deps.py` -- Java package dependency matrix: which subsystem packages reference
  which, with the symbols. A module may only reference Core, so every non-zero cell between two
  subsystems is a modularization to-do
- `audit_asset_ownership.py` -- resolves every blockstate to its owning creative tab and follows it
  to the models and textures it reaches, then lists every reach into a folder named for a different
  subsystem (the shared assets), unreached models, unreferenced textures, and sound/lang ownership
- `check_module_assets.py` -- resolves every model, texture and sound a module ships against that
  module plus Core and nothing else, which is what a partial install would have. Run it after
  anything that moves an asset between trees
- `diff_registry_dumps.py` -- compares two MCMCP `game_dump_registries` dumps and fails on anything
  a module split must not change: a missing or reordered block, item, tile entity, sound event or
  recipe, or a changed display name or tab. `--ignore-class`, `--ignore-tab-index`,
  `--unordered-sounds` and `--unordered-hidden` waive the four differences the split legitimately
  causes
- `check_reobf_refs.py` -- disassembles release jars and fails if they name a Minecraft member by its dev
  (MCP) name: the reobfuscation gap a dev client and a green build both miss, and that crashed the
  first real launcher test of the module jars. The pull request and release builds run it; with
  `--baseline` it reports only what is new since those jars
- `run_generator_checks.py` -- runs the `--check` of every generator that has one and works offline
  (`--list` prints which, and why the rest are left out; name some to run only those; `--jobs` to
  hold it back), for the "Check Asset Generators" workflow. A new generator with a `--check` is
  picked up by itself; one whose check downloads something goes in its `SKIPPED` table
- `build_emissive_glow_demo.py --instance run-xxxxxx [--create]` -- the emissive glow demo
  (#425) in a flat world named "Emissive Glow 425", at midnight with no light placed: follows
  every texture in the modules' `assets/csm/emissive/<modid>.txt` lists to the blockstates that
  wear it and places each block once per state metadata stores (less its facing), one row per
  module. `--list` prints the blocks found without a game. A new list entry shows up with no
  change to the script
