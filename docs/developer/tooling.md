# Tooling

`dev-env-utils/` is a separate Maven project (Java 11+) holding the tools that keep the asset set
honest, plus a folder of Python generators.

## Java tools

Each has an IntelliJ run configuration, and per-tool documentation in `dev-env-utils/docs/`.

| Tool | What it does |
|---|---|
| **Block Item Integrity** | Checks every block has the blockstate, model, texture and lang entry it needs |
| **Bounding Box Extraction** | Works out bounding boxes from models; with `--write` it puts them into the block classes you name |
| **Batch Rename** | Renames blocks across sources and assets together |
| **Lang File Sort** | Sorts the lang files by key, each comment staying above its entry |
| **Signal Light Atlas** (`ImageTilerTool`) | Builds the signal light texture atlas |
| **Model to OglData** | Converts a Blockbench model to vertex data |
| **Registry Consistency** | Cross-checks registrations |
| **Resource Usage / Texture Audit** | Finds unused and missing resources |
| **Forge Blockstate Validator** | Validates the blockstate JSON |
| **Dynmap Renderdata** (`DynmapRenderdataTool`) | Writes the `csm-models.txt` and `csm-texture.txt` that let a [Dynmap](https://github.com/webbukkit/dynmap) web map draw CSM blocks, into `dev-env-utils/dynmapRenderdataOutput/` (gitignored). It expands every blockstate variant, resolves its models and leaves out the faces Dynmap would reject, including the ones its own face check rejects by mistake, so the server log stays quiet. Run it with a 4 GB heap (IntelliJ: **Generate Dynmap Renderdata**). Details in `dev-env-utils/docs/DynmapRenderdataTool.md` |

!!! note "Compile the integrity tool before running it"

    `mvn exec:java` does not rebuild, so always run it as `mvn -q clean compile exec:java`. A clean
    tree reports **0 errors**, so any error it prints is worth investigating. It also reports 236
    "unused files" that are expected: emissive companions and their `.mcmeta` timing files, signal lens textures tiled into an atlas
    at runtime, and assets named from code rather than from a blockstate. Do not delete on its
    say-so. The full breakdown is in `dev-env-utils/docs/BlockItemIntegrityTool.md`.

## Python generators

In `dev-env-utils/scripts/`, run directly. Pillow required for the image ones.

### Assets

| Script | Generates |
|---|---|
| `gen_part_textures.py` | Crafting part textures, item models **and** recipes — validates ingredients before writing |
| `gen_fabricator_textures.py` | CSM Fabricator block textures |
| `gen_firealarm_obj.py` | OBJ models for the round-lens fire alarm appliances, tracing each silhouette off the texture rather than hard-coding it |
| `gen_decorative_lighting.py` | The pendant and sconce family — geometry, textures, blockstates, lang and tab registration, all from one catalogue |
| `gen_mast_arm_curves.py` | The mast arm upsweeps, split across cells, plus the blockstates **and** the Java enum holding the cell layout |
| `gen_signs.py`, `recreate_signs.py` | Road sign faces |
| `gen_gap_signs.py` | The signs the 2026-09 catalogue review added, from one catalogue: the official FHWA face where the drawing exists, Highway Gothic text where it does not; `--check` fails on drift |
| `shs_signs.py` | Accurate sign faces from the FHWA Standard Highway Signs drawings — fetched on demand into a gitignored cache, the dimensioned page stripped down to the sign, rendered with alpha |
| `gen_official_faces.py` | Swaps an existing road sign's face for its SHS drawing (or a drawn face where none exists), texture only, the plate read from the sign's own blockstate; legends in the real FHWA series; `--sheet` for the before/after review, `--check` for drift |
| `detect_legend_series.py` | Measures a sign's original texture: each legend line's position, cap height and FHWA series |
| `gen_dynamic_street_sign_texture.py` | The street sign block's inventory texture |

!!! tip "Generators own everything they touch"

    Several of these emit geometry, textures, blockstates *and* the Java that references them, from
    one source. That is deliberate: it is what stops a blockstate id drifting from the geometry it
    was split on.

### Auditing

| Script | Answers |
|---|---|
| `csm_block_index.py` | Every block's registry name, package, base class and creative tab, from the sources. Importable — the shared source of truth for the recipe tooling and the docs generator |
| `gen_wiki_reference.py` | Rebuilds `docs/reference/` for this site; `--check` fails if it is out of date, and runs on every pull request |
| `audit_fabricator_costs.py` | What every block costs in the Fabricator, without launching the game |
| `audit_obj_models.py` | The OBJ faults that only show up in game — coplanar overlapping faces, faces on a block boundary, inconsistent winding, open boundary edges |
| `run_generator_checks.py` | Whether every generator's output still matches the tree: runs each offline `--check`, `--list` for what it skips. Runs on pull requests that touch assets or scripts |
| `preview_block_model.py` | Renders a model against its texture offline, with Minecraft's winding and UV origin, so stretched UVs and transparent bleed are caught without launching |

### Modules

| Script | Answers |
|---|---|
| `check_module_assets.py` | Whether each module's models, textures and sounds resolve against that module plus Core and nothing else — which is what a partial install has. Run it after anything that moves an asset between trees |
| `partition_assets.py` | Which module ships each resource, moving it there with `git mv` and keeping every `assets/csm` path byte for byte. `--dry-run` prints the whole plan first |
| `audit_package_deps.py` | Which Java packages reference which. A module may only reference Core, so a Core → module cell is a bug |
| `audit_asset_ownership.py` | Which creative tab owns each blockstate and what it reaches, including every reach into a folder named for another subsystem — the assets that have to stay in Core |
| `diff_registry_dumps.py` | Whether a build registers exactly what a known-good one did, from two MCMCP `game_dump_registries` dumps. This is the regression oracle for anything that moves content between jars |

### Performance

| Script | Answers |
|---|---|
| `csm_bench.py` | Frame time against a dense grid of CSM content. Pins time, weather and view distance, and refuses to report a figure taken at the frame cap or before the scene has loaded — both of which have produced confident nonsense |
| `csm_bench_attribute.py` | *Where* the frame time goes, by deleting one category of block at a time and differencing |

## In-game diagnostics

```
/csm renderpass <list|skip|draw|reset> [pass]
/csm displaylists
/csm memstats [dump|variants]
/csm chunkbuffers [trim]
/csmclient chunkbuffers [trim]
/csmclient performance [high|medium|low|custom]
/csmclient quadsharing [on|off|status]
```

Every command is described in [Commands](../getting-started/commands.md). `memstats` reports what
each block costs in memory, `chunkbuffers` the direct memory held by Minecraft's chunk builders,
and `/csmclient performance` the [performance mode](../performance/performance-mode.md),
which also sets how far renderers draw; `/csmclient quadsharing` switches
[sharing other mods' quads](../performance/memory.md#sharing-other-mods-quads) (`CsmQuadSharing`). A renderer's distance and optional effects come from
`CsmPerformance`; see "Rules for render code" in `assets/docs/PERFORMANCE_AND_SECURITY.md`.

`renderpass` turns an individual render pass off mid-session. Attributing **inside** a renderer this
way, rather than by deleting blocks, is what finds the real target — on the crosswalk, the pass
everyone suspected was worth 1.5% of the frame and the one nobody suspected was 10.3%.

Skipping a pass draws the game incorrectly on purpose, so nothing persists across a restart.

!!! warning "Before caching any render pass in a display list"

    Read *"Display lists: one texture, no cached state"* in `assets/docs/TRAFFIC_SIGNAL_SYSTEM.md`.
    The constraints are not obvious and have been rediscovered the hard way more than once.
