# DynmapRenderdataTool

Generates [Dynmap](https://github.com/webbukkit/dynmap) renderdata files for the CSM mod so the
web map renders CSM blocks correctly. Replaces the broken auto-generated output from
[DynmapBlockScan](https://github.com/webbukkit/DynmapBlockScan), which produced ~226,000 FATAL
warnings on server startup with CSM installed.

## Outputs

Two files written to `dev-env-utils/dynmapRenderdataOutput/`:

- **`csm-models.txt`** — per-block 3D geometry (one `modellist:` line per blockstate variant).
- **`csm-texture.txt`** — texture file declarations + per-block-state texture face mappings.

## How It Works

1. **Discovers blocks** — scans every source tree's `assets/csm/blockstates/` (Core's plus each
   module's, which the game merges into one namespace); cross-references each registry name
   against the Java sources of all those trees.
2. **Expands blockstate variants** — for Forge-format blockstates (`forge_marker: 1`), enumerates
   the cartesian product of all variant properties (excluding `inventory` and `normal`, which are
   render-context selectors, not block properties). Vanilla-format blockstates fall back to a
   single variant. Multipart blockstates (the 15 metal fences) enumerate the cartesian product of
   all properties referenced by `when` clauses, attaching the matching applies to each variant.
   `.obj`-referencing blockstates dispatch to the `.obj` parser (see Checkpoint D below).
3. **Resolves models** — walks the parent chain, merges textures from root → leaf, and converts
   each model element's `from`/`to`/`rotation`/`faces` into a Dynmap `box=…` segment. Parent-only
   models that resolve to a known vanilla terminal (`cube_all`, `fence_post`, `half_slab`, etc.)
   use hard-coded geometry.
4. **Validates and filters** — implements three checks that fix the bulk of the previous tool's bugs:
   - **Degenerate-face filter:** skips emitting a side face when the box dimension on that face's
     normal axis is below 0.0001 model units, or when the face's UV rectangle has zero area.
     These produce patches Dynmap rejects with "Invalid modellist patch" warnings.
   - **Range simulation:** mirrors Dynmap's `PatchDefinition.outOfRange` ([-1, 2] per axis after
     rotation, in unit space). Boxes whose corners exceed this range are replaced with a single
     AABB-cube approximation derived from the model's overall extent.
   - **Dynmap's own face check:** reproduces `PatchDefinition.validate()`, including the two
     swapped coefficients that make it reject a face whose UV window is much narrower than the
     face (a colour swatch on a thin plate edge) although the face is in range. Dynmap leaves such
     a face out of the render and logs one FATAL line for it, so the tool leaves it out of the file.
     Without this the May 2026 output drew 73,107 "Invalid modellist patch" lines on the Alto
     server's startup. See §2.4 of the architecture doc.
5. **Writes output** — emits both files in deterministic registry-name + state order. Texture IDs
   are derived from the path with `/` → `_` for guaranteed uniqueness across the texture tree.

## Usage

```bash
# Via IntelliJ run configuration:
# Use "Generate Dynmap Renderdata" run config (run with -Xmx4G or higher)

# Via command line:
mvn exec:java \
  -Dexec.mainClass="com.micatechnologies.minecraft.csm.tools.DynmapRenderdataTool" \
  -Dexec.args="/path/to/minecraft-city-super-mod"

# Or directly via java with explicit heap (recommended — Maven's exec:java forks):
java -Xmx4G \
  -cp dev-env-utils/target/classes:<dependency-classpath> \
  com.micatechnologies.minecraft.csm.tools.DynmapRenderdataTool \
  /path/to/minecraft-city-super-mod
```

A heap of 4 GB is plenty in practice; CSM has ~35,000 (blockstate × variant) records and the tool
peaks at well under 2 GB. Higher is fine if you want headroom.

## Installation on a Dynmap server

1. Run the tool — it produces `dynmapRenderdataOutput/csm-models.txt` and `csm-texture.txt`.
2. Copy both files into your server's `dynmap/renderdata/` folder (alongside the existing
   `*-models.txt` / `*-texture.txt` files for other mods).
3. Restart the Dynmap plugin/mod (or the whole server) to pick up the new files.

## Output Format Reference

The complete on-disk format (with parser line numbers in Dynmap's source) is documented in
[`assets/docs/agent_progress/DYNMAP_RENDERDATA_GENERATOR_PLAN.md`](../../assets/docs/agent_progress/DYNMAP_RENDERDATA_GENERATOR_PLAN.md).
That document is the only definitive reference — the format is otherwise undocumented outside
Dynmap's source code.

## TESR Geometry (Checkpoint B)

Blocks rendered by a TileEntitySpecialRenderer have no geometry in their JSON model — the renderer
draws everything in code from `*VertexData.java` constants. The tool parses these Java sources and
synthesises the corresponding `modellist:` boxes, applying a default `metal_black` texture to all
faces.

Currently covered:

| Recipe | Source | Block count |
|---|---|---:|
| Vehicle traffic signals (`controllable*signal*`) | `TrafficSignalVertexData.SIGNAL_BODY_VERTEX_DATA` + `SIGNAL_DOOR_VERTEX_DATA` + `NONE_VISOR_VERTEX_DATA` | ~85 |
| Crosswalk signals (`controllable*crosswalk*`) | `CrosswalkSignalVertexData.SINGLE_BODY_VERTEX_DATA` + `SINGLE_VISOR_HOOD_VERTEX_DATA` | ~30 |
| Blankout boxes (`blankout*`) | `BlankoutBoxVertexData.BODY_VERTEX_DATA` + `VISOR_HOOD_VERTEX_DATA` | ~3 |
| Lane control signal | Shares `BlankoutBoxVertexData` body + visor | 1 |
| `portable_message_sign`, `portable_speed_limit_sign` | Hard-coded silhouette: trailer (19.5×6×36) + lower portion of mast (clamped to y≤32). Sign panel sits above mast at y=40+, out of Dynmap range. | 2 |
| `overhead_message_sign` | Hard-coded silhouette of the 144×64×20 sign panel, clamped to Dynmap's [-16, 32] window — emits as a 3-block-wide × 3-tall silhouette of the panel face. | 1 |
| `overhead_speed_limit_sign` | Hard-coded silhouette of the 48×64×12 sign panel, clamped to Dynmap's window. | 1 |
| `dynamic_guide_sign` | Hard-coded silhouette: representative 3-wide × 2-tall back-of-block panel, since per-sign panel size is data-driven and varies per block. | 1 |
| Crosswalk button/tweeter accessories | (intentionally falls through to JSON model) | — |

Hard-coded silhouettes for the four sign families come from each renderer's own `SIGN_*` /
`TRAILER_*` / `MAST_*` constants (see `TileEntity*Renderer.java`), translated into the block's
default-facing local frame. Variant rotation (`facing` property) is then applied via the standard
`R/x/y/z` token in the `modellist:` line.

The remaining TESR-rendered block families (fire alarm strobe, emergency light, HVAC thermostat,
traffic beacon halo, mount kit bracket, tattle-tale beacon halo) all have correct **static JSON
geometry** already — their TESRs only paint glow/text overlays on top of that geometry, and
Dynmap's renderdata format has no way to represent overlays. These go through the JSON pipeline
unchanged.

## Multipart Fences (Checkpoint C)

The 15 `*metal_fence` blocks use the vanilla multipart blockstate format. The tool now properly
expands these: it enumerates the cartesian product of `(north, south, east, west) ∈ {true, false}^4`
(16 combinations) and, for each combination, evaluates which multipart entries match (including
nested `OR` arrays and pipe-separated alt values). The matched applies are resolved as separate
sub-models (post + connection arms), with each apply's `y` rotation folded into per-box element
rotation around `(8, 8, 8)`. Result: 15 fences × 16 states = 240 modellist rows, with each row
emitting the post cuboid plus 0–4 arm cuboids matching the connection state.

The `fence_side` fallback geometry is the half-block north-arm cuboid `(7, 6, 0) → (9, 15, 9)`
(merged from the two thin rails of vanilla MC's `block/fence_side`).

## `.obj` Model Blocks (Checkpoint D + polish pass)

The 86 novelty blocks that reference `csm:<name>.obj` go through `ObjModelParser`. It reads the
vertex array and `f` (face) directives, tracks the active `o`/`g` group plus `usemtl` material
per face, then computes one AABB per **(group, material)** pair. The companion `.mtl` file's
`newmtl` / `map_Kd` records map material names to texture references.

Each per-group AABB is fitted to Dynmap's `[0, 16]^3` model space using the same global transform
(so the parts retain their relative positions):

- Centering the horizontal extents on `(x=8, z=8)` (block centre).
- Anchoring the vertical extent to `y_min → 0` (sitting on the ground).
- Clamping all coordinates to `[0, 16]`.

To prevent absurd box counts (some Blockbench exports have 90+ groups for individual decorations
like apples in a crate), the result is capped at 24 boxes per block; if exceeded, the smallest
groups by volume merge into a single residual envelope. Per-cuboid textures use each group's
material → `map_Kd` mapping when available, falling back to the model's first-material texture.

This is still a lossy representation — Dynmap supports only axis-aligned cuboids, so curved /
sloped `.obj` geometry (the barber pole's helix, anchor flukes) cannot round-trip faithfully —
but largely cuboidal models (crates, jukeboxes, anchors) now decompose into a recognisable set of
parts rather than a single bounding cube.

## Transparency Derivation

The tool reads each block's `getBlockRenderLayer()` return value and maps it into Dynmap's
transparency keyword. Direct match in the block's own Java file, with a parent-chain walk for
blocks whose layer comes from an abstract base. For blocks instantiated via
`new BlockRotatableNSEWUDFactory(...)` or another block factory in tab files (no per-block Java
file), the layer is the one named in the constructor call or in the `CsmBlockSettings` passed to it.

Mapping:

| `BlockRenderLayer` | Dynmap output |
|---|---|
| `SOLID`, or `null` (vanilla-default fences/slabs/stairs) | `OPAQUE` (omitted from output) |
| `CUTOUT`, `CUTOUT_MIPPED` | `TRANSPARENT` |
| `TRANSLUCENT` | `SEMITRANSPARENT` |
| undetectable | `TRANSPARENT` (safe fallback that keeps cutout textures visible) |

## Current Limitations

These remain on the roadmap:

1. **TESR families without a `*VertexData` class** fall back to the static JSON model (typically
   the host block's correct silhouette). This affects ~10 renderers: fire alarm strobe, emergency
   light, HVAC thermostat, traffic beacon halo, mount kit bracket, tattle-tale beacon halo. Each
   one's TESR only paints glow/text overlays on top of static geometry — Dynmap's renderdata
   format has no way to express those overlays regardless, so no per-renderer adapter would help.
2. **Variant rotation** (`x` / `y` from blockstate variants) is emitted as a trailing `R/x/y/0`
   token but its rotation contribution is not currently counted toward the over-extent simulation
   for non-90-degree-multiple values.
3. **Submodels** (`submodel.extension` directives, e.g. sign poles attached below sign blocks)
   are intentionally not emitted. All CSM uses translate `(0, -1, 0)` and would render in the
   block *below* the host — which Dynmap renders from that block's modellist entry, not this
   one. Including them would either (a) trip the over-extent check and worsen rendering or
   (b) silently no-op.
4. **TESR placeholder texture** — all TESR-derived geometry uses `metal_black`. Refining this to
   per-block textures (e.g. yellow signal bodies for school-zone signals) would require a
   per-recipe texture override table.

## Statistics (current CSM state, October 2026)

| Metric | Value |
|---|---:|
| Blocks processed | 3,040 |
| Variants emitted | 69,637 |
| Boxes emitted | 645,301 |
| Textures registered | 2,525 |
| Faces skipped (degenerate filter) | 10,714 |
| Faces skipped (Dynmap would reject) | 246,779 |
| Boxes replaced (AABB fallback) | 4,086 |
| Blocks via TESR geometry | 157 |
| Missing texture files | 0 |
| Failed blocks | 0 |

`csm-models.txt` is about 190 MB and `csm-texture.txt` about 14 MB. A port of Dynmap's face check
run over the written `csm-models.txt` finds none of its 3,077,379 faces rejected.

`Missing texture files: 0` and `failed: 0` (under "Blockstate kinds") are the indicators to watch. The skipped-face
counts are not a measure of loss: every face counted there is one Dynmap would not draw.
