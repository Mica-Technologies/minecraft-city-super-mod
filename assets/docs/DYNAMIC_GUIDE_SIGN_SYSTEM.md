# Dynamic Guide Sign System

The dynamic guide sign is a player-configurable MUTCD-style highway guide sign block (the green,
blue, and brown freeway signs with route shields, exit tabs, directional arrows, and destination
text). A single placeable block renders an arbitrarily-laid-out sign via a TileEntitySpecialRenderer
(TESR). Players edit the sign in-world through a multi-tab GUI; the configuration is stored as a
JSON document in the tile entity's NBT and synced to the server with a single update packet.

- Block registry name: `dynamic_guide_sign`
- GUI ID: `14`
- Subsystem package: `trafficaccessories/` (block, TE, renderer, GUI) and
  `trafficaccessories/guidesign/` (data model)
- Inspired by [SignMaker](https://github.com/JKPotato-Computer/SignMaker)

---

## Architecture

### Data model (`trafficaccessories/guidesign/`)

The data model is a plain-Java-object tree serialized to JSON with Gson. The root,
`GuideSignData`, is stored in one NBT string key (`"signData"`). Nothing in the data model touches
Minecraft rendering or NBT directly — it is pure data plus validation, which keeps it usable on both
client and server.

Hierarchy:

```
GuideSignData                 (root: color, post, border, corner style, min width, panels)
└── GuideSignPanel  (×1–4)    (a stacked section; optional exit tab; up to 6 rows)
    ├── ExitTabData           (optional: position, text, color, toll flag)
    └── GuideSignRow  (×0–6)  (alignment, vertical spacing; up to 6 elements)
        └── GuideSignElement  (×0–6, polymorphic: TEXT / SHIELD / ARROW / DIVIDER / SPACING / SYMBOL)
```

| Class | Role | Key facts |
|---|---|---|
| `GuideSignData` | Root document | `VERSION = 1`, `MAX_PANELS = 4`. Defaults: GREEN, OVERHEAD post, border 1, ROUND corners, `minWidth = 32`, `minHeight = 16`. Sizes are sign pixels (16 px = 1 block); `minWidth` clamps to `MAX_MIN_WIDTH = 480` (30 blocks) and `minHeight` to `MAX_MIN_HEIGHT = 240` (15 blocks) — min-height surplus centers the content vertically. `toJson()` / `fromJson()` via Gson; `fromJson` is defensive (null/empty → fresh default, repairs null lists, never throws). `copy()` = round-trip through JSON. The element `textScale` (0.5–6.0) also sizes shields and arrows, and the APL band scales with lane pitch, never past the panel's largest text scale (so arrows keep their 1.0 proportion to the legend over real lanes, #266), so gigantic signs stay proportionate. The exit tab scales with the top panel's largest text scale too (never below 1), keeping its 0.8 cap ratio to the legend. `autoFit` (default false) uniformly scales ALL content — text, shields, arrows, spacing, dividers, and the exit tab — to fill the min box (renderer `computeContentScale`, capped 8x; every content metric multiplies `contentScale` in compute AND render). The TE render bbox covers ±15 blocks; keep it in sync with these maxima. |
| `GuideSignPanel` | One stacked sign section | `MAX_ROWS = 6`. Holds an optional `ExitTabData`; `enableExitTab()` / `disableExitTab()`. `aplLanes` (0 = off, clamped 0–`MAX_APL_LANES = 8`) turns on an arrow-per-lane band under the panel's rows; `aplExitLanes` (clamped 0–`aplLanes`) marks the rightmost lanes EXIT ONLY. Both absent in older JSON → 0, so existing signs gain no band; lowering `aplLanes` re-clamps `aplExitLanes`. |
| `GuideSignRow` | A horizontal line of elements | `MAX_ELEMENTS = 6` (5 until the bike destination signs, whose rows run arrow, bicycle, destination, fill, distance and one more). `verticalSpacing` clamped 0–16. `alignment` is a `RowAlignment` ordinal (default CENTER). `yellowPatch` (default false) renders the row on a MUTCD "EXIT ONLY"-style yellow band spanning the sign, with dark text and dark-tinted arrows. Element reorder via `moveElementUp/Down`. |
| `GuideSignElement` | Polymorphic cell | Type constants `TYPE_TEXT=0`, `TYPE_SHIELD=1`, `TYPE_ARROW=2`, `TYPE_DIVIDER=3`, `TYPE_SPACING=4`, `TYPE_SYMBOL=5` (types are stored by number: a new one takes the next; a type this version does not know loads, draws nothing and takes no width). Factory methods `createText/createShield/createArrow/createDivider/createSpacing/createFill/createSymbol`. `textScale` clamped 0.5–6.0 (it also sizes shields, arrows and symbols), `spacingWidth` clamped 1–32. Shields also carry `shieldBack` (white backing plate behind the shield, `SHIELD_BACK_MARGIN = 0.75` past the graphic; absent in old JSON → off). A SPACING element with `fill` set takes its row's leftover width (see Fill spaces); a SYMBOL carries `symbolType`. Both are boxed and left `null` unless set, so Gson writes nothing for them and an existing sign's JSON is byte for byte what it was. |
| `GuideSignSymbolType` | Legend symbol | 1 value, BICYCLE (the MUTCD bicycle symbol of the D1/D2 bike destination signs) — **append-only: ordinals are serialized**. Carries its `(atlasCol, atlasRow)` and its `aspect` (width / height): the cell holds the symbol stretched square and the renderer draws it back at its own proportions. Written by `gen_guide_sign_symbols.py`, whose `--check` compares the aspect with the drawing's. |
| `GuideSignColor` | FHWA sign colors | 11 values with normalized RGB floats: GREEN, BLUE, BROWN, YELLOW, WHITE, BLACK, PURPLE, then RED, ORANGE, FLUORESCENT_YELLOW_GREEN, CORAL (appended for #291) — **append-only: ordinals are serialized** (`signColor`, an exit tab's `color`). An out-of-range index reads as GREEN (`GuideSignColor.DEFAULT`), is repaired in the document by `fromJson` and the setters (`sanitize`), and is logged once. `isLight()` (dark legend) is YELLOW, WHITE, ORANGE, FLUORESCENT_YELLOW_GREEN and CORAL, as the MUTCD letters them; `getShortName()` is what a narrow GUI button shows. |
| `GuideSignShieldType` | Route shield marker | 67 values: 8 generic (INTERSTATE, INTERSTATE_BUSINESS, US_ROUTE, STATE_SQUARE, STATE_CIRCLE, COUNTY_ROUTE, TOLL, BLANK_CUSTOM), the 50 states, DC, 6 Canadian provinces (ON, QC, NB, NS, NL, PE) and the two Alto markers — **append-only: ordinals are serialized**. Each carries its `(atlasCol, atlasRow)` and where its route number goes: colour, cap height, maximum width and centre (see Rendering Proportions). |
| `GuideSignBannerType` | Shield banner word | 27 values (original 14: NONE, NORTH, SOUTH, EAST, WEST, TO, LOOP, SPUR, BUSINESS, TOLL, ALTERNATE, BYPASS, CONNECTOR, TRUCK; appended 13: JCT, BEGIN, END, TRUNK, EXPRESS, LOCAL, INNER, OUTER, FUTURE, CITY, OLD, HISTORIC, ARTERIAL — **append-only: ordinals are serialized**). `getBannerText()` returns "" for NONE, otherwise the upper-cased name. |
| `BannerPosition` | Where the banner sits | ABOVE (default; reserves `BANNER_AREA_HEIGHT` over the row), LEFT, RIGHT (beside the shield, vertically centered, widening the element instead). Stored as `bannerPosition` ordinal on `GuideSignElement`; absent in old JSON → ABOVE. |
| `GuideSignArrowType` | Directional arrow | 10 values (UP, DOWN, LEFT, RIGHT, UP_LEFT, UP_RIGHT, DOWN_LEFT, DOWN_RIGHT, UP_LEFT_RIGHT, LEFT_RIGHT). Each carries its `(atlasCol, atlasRow)` within the arrow block. |
| `ExitTabData` | Exit number tab | `POS_LEFT=0 / POS_CENTER=1 / POS_RIGHT=2` (default RIGHT), `text` (default "EXIT"), `color`, `toll` flag, `wide` flag (extra horizontal padding, `EXIT_TAB_PADDING_WIDE = 9` vs `3`; absent in old JSON → narrow). |
| Tilt | Turn toward a road's bearing | `GuideSignData.tilt`, a `TrafficSignalBodyTilt` ordinal (the heads' `tlt` values), written only when not `NONE` (`Integer`, null for square, so older JSON loads and saves unchanged); an out-of-range value reads as `NONE`. `getEffectiveTilt()` is `NONE` unless `PostType.isPostMounted()` (LEFT, RIGHT, CENTER, RURAL). The renderer turns by `getDegrees()` right after the facing rotation, about the vertical line at the block's middle across and the posts' middle in depth (`TILT_PIVOT_Z`, z 16.85 px), so the panel swings on its post and the block, its thin hitbox and the render box stay put (#422). Set from the Properties tab's `< Tilt >` row, the Signal Head Config Tool's Cycle Body Tilt (the block lets that tool's click through), the JSON (`"tilt":N`), or a top-level `tlt` tag, the heads' key (`/blockdata x y z {tlt:4}`, MCMCP `set_block_nbt`): `TileEntityDynamicGuideSign.readNBT` moves it into the JSON and never writes it back, so setting the same value again still applies. |
| `PostType` | Mounting post layout | LEFT, RIGHT, CENTER, OVERHEAD (no posts), RURAL (two posts), TRUSS (hung on an overhead sign truss: galvanized hanger brackets on the sign's back up to the top of the truss behind it, `TileEntityDynamicGuideSign.getTrussTop`, with a clamp over its front chord; a sign placed against a truss starts as TRUSS). Saved by ordinal, so new types go last. |
| `CornerStyle` | Sign corner shape | ROUND (chamfered) or SHARP. |
| `SignLightType` | How the sign is illuminated | NONE (retroreflective only), BOTTOM (luminaires on a bracket below, aimed up), TOP (brackets above, aimed down), INTERNAL (no fixtures; the face itself is lit). `hasFixtures()` is true for BOTTOM/TOP. **Append-only: ordinals are serialized.** |
| `SignLightMode` | When the lighting is energized | OFF, ON, REDSTONE (follows power at the block), NIGHT (photocell). **Append-only: ordinals are serialized.** |
| `RowAlignment` | Per-row horizontal alignment | LEFT, CENTER (default), RIGHT. |
| `SignTemplates` | Preset sign configurations | 18 presets: Blank Green, Blank Blue, Brown Recreation, Standard Exit, Exit Only, Junction Split, the nine bicycle destination signs (D1-1b, D1-1c, D1-2b, D1-2c, D1-3b, D1-3c, D2-1a, D2-2a, D2-3a; see Bicycle Destination Signs), then the D2-1, D2-2 and D2-3 distance signs. Each `get(index)` returns a fresh instance. |
| `GuideSignAtlas` | UV lookup for the shared texture atlas | Maps shield/arrow types to atlas cell UVs (see below). |

All enums expose `next()` (for GUI cycling) and a clamping `fromOrdinal` / `fromNBT` that returns a
safe default for out-of-range values, so deserialized data can never produce an invalid enum.

### Block / TileEntity / Renderer / Network

| Component | File | Notes |
|---|---|---|
| Block | `trafficaccessories/BlockDynamicGuideSign.java` | Extends `AbstractBlockRotatableNSEW` + `ICsmTileEntityProvider`. Material IRON, SoundType METAL, `CUTOUT_MIPPED` render layer, not opaque/full cube. `onBlockActivated` opens GUI 14. Returns a thin 1.5/16-block-thick AABB on the face the TESR actually renders the panel on: south/east/north/west face for FACING SOUTH/WEST/NORTH/EAST — the east/west pair is crossed because the panel sits on the side *opposite* the direction it reads toward. **That box is in world orientation and must not be rotated again**, which is why the block overrides `getBoundingBox` to return it unrotated; see the bug table. |
| TileEntity | `trafficaccessories/TileEntityDynamicGuideSign.java` | Extends `AbstractDynamicSignTileEntity`, shared with the street sign, which stores JSON in NBT key `"signData"`. Lazy deserialization: `cachedData` is built on first `getSignData()` and invalidated on any write; `stateDirty` flag tracks change. `setSignDataJson` calls `markDirtySync` for client sync. `getRenderBoundingBox` is expanded to `pos −8/−4/−8 … +9/+5/+9` so large signs are not culled. |
| Renderer | `trafficaccessories/TileEntityDynamicGuideSignRenderer.java` | `TileEntitySpecialRenderer`. Direct immediate-mode rendering (no display-list cache). Translates to block center, rotates by FACING, scales by `0.0625` (1/16) so all renderer constants are in pixel units. |
| Update packet | `codeutils/packets/DynamicGuideSignUpdatePacket.java` | Carries `BlockPos` (as long) + `signDataJson` (UTF-8). |
| Packet handler | `codeutils/packets/DynamicGuideSignUpdateHandler.java` | Server-side. Validates reach + JSON length, then applies to the TE (see Network/edit path). |
| GUI | `trafficaccessories/DynamicGuideSignGui.java` | 4 tabs on `AbstractScrollingSignGui`, shared with the street sign editor. |

Registration touch-points: GUI case 14 in `CsmGuiHandler.java`; packet registered in `Csm.java`;
TESR bound in `CsmClientProxy.java`; block registered in `CsmTabTrafficAccessories.java`; lang key
in `en_us.lang`.

---

## Texture Atlas

A single combined texture holds every shield background and arrow:
`assets/csm/textures/blocks/trafficaccessories/guidesign/sign_atlas.png`.

### Layout

- Atlas is **512×1024**, divided into **64×64** cells → 8 columns × 16 rows.
- **Row 0, cols 0–7:** generic shield backgrounds (Interstate, Interstate Business, US Route, State
  Square, State Circle, County Route, Toll, Blank/Custom).
- **Row 1:** CA, TX, FL, NY, CT, MA, ME, NH. **Row 2:** RI, VT, AL, AK, AZ, AR, CO, DE.
  **Row 3:** GA, HI, ID, IL, IN, IA, KS, KY.
- **Rows 4–5, cols 0–4:** directional arrows (white on transparent).
- **Row 6:** LA, MD, MI, MN, MS, MO, MT, NE. **Row 7:** NV, NJ, NM, NC, ND, OH, OK, OR.
  **Row 8:** PA, SC, SD, TN, UT, VA, WA, WV. **Row 9:** WI, WY, DC, ON, QC, NB, NS, NL.
- **Row 10:** PE, then the Alto markers (2- and 3-digit variants) in cols 1–4, the bicycle route
  marker (M1-8) in col 5, the bicycle symbol (`GuideSignSymbolType.BICYCLE`) in col 6 and the
  U.S. Bicycle Route marker (M1-9) in col 7.
- **Rows 11–12:** the dynamic street sign's civic logos.

The symbol cells hold a white symbol on transparency, stretched to fill the padded cell like any
PNG the tool draws; `gen_guide_sign_symbols.py` cuts it from the 2024 Standard Highway Signs
drawing of the D2-1a and stamps that one cell into the committed atlas (`--check` fails on
drift), and the tool lists the same PNG so a full regeneration reproduces it.

Shield backgrounds carry **no baked text** — the TESR sets the route number over the shield, so one
background serves every route number.

### UV computation (`GuideSignAtlas`)

`getShieldUV(type)` reads the type's `(col, row)` directly. `getArrowUV(type)` reads the arrow
type's `(col, row)` and adds `ARROW_ROW_OFFSET = 4`, which is why arrow types declare rows 0–1
internally but land in atlas rows 4–5. `getCellUV(col, row)` returns `{u0, v0, u1, v1}` as
`col*64/512`, `row*64/512`, `(col+1)*64/512`, `(row+1)*64/512`.

### Atlas generation

The atlas is generated by the dev-env-utils tool
`dev-env-utils/.../tools/GuideSignAtlasTool.java` (run via the IntelliJ run config or
`mvn -f dev-env-utils/pom.xml exec:java -Dexec.mainClass=...GuideSignAtlasTool`). It writes a
512×1024 ARGB image. Every route marker except State Square, Toll and Blank/Custom (drawn
programmatically) is an SVG from `dev-env-utils/src/main/resources/guidesign/shields/`, rendered
through Apache Batik by `drawSvgShield(g, col, row, file)` into the cell with a 2 px margin, centred
and at its own aspect (Tennessee's and South Carolina's 5:4 markers letterbox; Ontario's tall crown
shield pillarboxes). Arrows are drawn programmatically in all 10 directions.

**State, DC and province markers are the real markers,** not lookalikes. Each is a public-domain
route marker from Wikimedia Commons, simplified to its blank face and named after its enum constant
(`california.svg`, `new_brunswick.svg`, ...); `SOURCES.md` beside them records each file's source,
author and licence. They keep what the real sign has: the black square behind an outline
(Alabama, Georgia), the fixed wording (TEXAS, ILLINOIS, NORTH DAKOTA), the emblems (Colorado's
flag, Nebraska's wagon, Wyoming's bucking horse), and the real colours (California's green spade,
Minnesota's blue, Vermont's green frame). Delaware, Iowa, Kentucky, Mississippi and New Jersey post
the plain MUTCD M1-5 circle, so they share `state_circle.svg` with the generic circle.

They used to be drawn from memory — `drawStateShield` filled a hand-coded silhouette, eleven of them
bespoke and the rest a circle, hexagon, diamond, octagon or oval in a "state-themed" colour — and
that is how California's miner's spade came out as a map pin (#198). Nobody can check a
silhouette typed as coordinates; a sourced SVG is checked by looking at it. Don't bring the
programmatic shapes back for a new marker: find its blank on Commons (the category "Highway shield
blanks of the United States" / "... of Canada" has most of them), and keep only files marked public
domain.

**Where the number goes is measured, not typed.** A real marker does not set its number in the
middle: Texas sets it above the word TEXAS, Colorado below the flag, Idaho in the corner the
state's outline leaves free. `dev-env-utils/scripts/measure_shield_legends.py` reads each marker's
cell off the regenerated atlas, takes the connected region of the face under a seed point (bridging
thin outline strokes the real sign prints the number across, like Florida's and Oklahoma's state
outlines), fits the largest two-digit number inside it with a margin, and writes the four
placement values and the colour into `GuideSignShieldType`. Its `--check` exits 1 when the enum
and the atlas disagree. The seed points and colours live in the script's `MARKERS` table and were
taken from each state's numbered marker on Commons.

---

## Rendering Proportions

All renderer constants are in **pixel units** (the renderer scales by 1/16 so 16 units = one block).
Geometry is built front-facing at `faceZ = 16 − SIGN_DEPTH`, with sub-elements layered toward the
viewer by small negative Z offsets to avoid z-fighting.

**Mirrored pixel space.** After the 1/16 scale, the renderer applies `translate(16,0,0);
scale(-1,1,1)` so that +X in all layout math is the READER's right. Without this, every layout
position renders mirrored (element order right-to-left, LEFT/RIGHT row alignment and exit-tab
positions swapped, LEFT/RIGHT posts swapped) — precisely the pre-2026-08 bug. Consequences inside
this space: FontRenderer text is drawn with `scale(s, -s, s)` and **no** extra 180° rotation, and
atlas quads map `u0` to their **left** edge, exactly like ordinary 2D drawing. Any new overlay
drawing must follow the same rules.

| Constant | Value | Controls |
|---|---|---|
| `SIGN_DEPTH` | `1.5` | Thickness of the whole sign assembly, face plate to aluminum back. |
| `LIT_FACE_DEPTH` | `0.35` | Depth of the painted plates only. The back slab fills the rest — see **Sign lighting**. |
| `BACK_SLEEVE_LIP` / `_MARGIN` | `0.05` / `0.06` | How far the back slab sits behind the border plate's front, and how far it oversizes the painted outline, so it sleeves the plates' side and rear faces. |
| `BORDER_INSET` | `0.4` | Multiplier: actual border thickness = `borderWidth × 0.4`. Also the inset of the colored face inside the border. |
| `PANEL_PADDING_TOP` / `_BOTTOM` | `2.5` / `2.5` | Vertical padding between sign edge and first/last row. |
| `PANEL_PADDING_SIDE` | `3.0` | Horizontal padding inside the sign; also the divider inset. |
| `ROW_HEIGHT` | `10.0` | Fallback height for an empty row. Non-empty rows size dynamically: `computeRowHeight` takes the max of each element's need (text = `FONT_HEIGHT × TEXT_BASE_SCALE × textScale + TEXT_LEADING`; shield/arrow = their size), floored at `ROW_MIN_HEIGHT = 6`. |
| `TEXT_LEADING` | `2.0` | Vertical breathing room added around a text element when sizing its row. |
| `ROW_SPACING` | `1.5` | Gap between consecutive rows (between only — not after a panel's last row). |
| `ELEMENT_SPACING` | `2.0` | Gap between elements within a row. |
| `SHIELD_SIZE` / `ARROW_SIZE` | `12.0` / `12.0` | Rendered size of shields and arrows. Sized to SignMaker/MUTCD ratios: ~2.4× the destination text's cap height. |
| `SYMBOL_SIZE` / `SYMBOL_MARGIN` | `8.4` / `1.5` | A legend symbol's height at scale 1.0 (1.5× `TEXT_CAP_HEIGHT`, the bicycle's proportion to the destination on the D1-1b), and the clear space drawn each side of it; its width is the height times `GuideSignSymbolType.getAspect()` plus both margins. |
| `DIVIDER_ELEMENT_WIDTH` | `0.8` | Width of the vertical bar drawn for a DIVIDER element. |
| `EXIT_TAB_HEIGHT` | `8.0` | Height of the exit tab. |
| `EXIT_TAB_PADDING` | `3.0` | Horizontal text padding inside the exit tab (used in tab width). |
| `PANEL_GAP` | `4.0` | Vertical gap between stacked panels (divider bar sits in the middle). |
| `PANEL_DIVIDER_THICKNESS` | `0.7` | Thickness of the between-panels divider bar. |
| `POST_WIDTH` / `POST_DEPTH` | `2.5` / `1.5` | Mounting post cross-section. Posts run 48 units below the sign bottom. |
| `TEXT_CAP_HEIGHT` | `5.6` | Destination text capital height in sign pixels at `textScale` 1.0; the element's `textScale` multiplies it. All text draws through `GuideSignFontRenderer` (see below), never the Minecraft font. |
| `TEXT_VISUAL_FACTOR` | `1.3` | Row-height factor over cap height (room for lowercase descenders). |
| `EXIT_TAB_CAP_HEIGHT` | `4.5` | Exit-tab text cap height. |
| `BANNER_CAP_FRACTION` | `0.33` | Banner-word cap height as a fraction of `SHIELD_SIZE` (MUTCD ratio). Width reservation uses the same fraction plus `BANNER_CELL_PADDING = 2` so adjacent banners cannot collide. |
| `BANNER_AREA_HEIGHT` | `5.5` | Vertical zone reserved above a banner-bearing row's content; banner text is centered in it. |
| `GuideSignShieldType.getRouteTextCapFraction()` | `0.42` generic; per marker `0.24`–`0.42` | Route-number cap height, as a fraction of `SHIELD_SIZE` (`DEFAULT_ROUTE_CAP_FRACTION` for the generic shields). A state marker's is the height of the largest two-digit number that fits its number area, so one- and two-digit routes are set at the same height, as on the real sign. |
| `GuideSignShieldType.getRouteTextMaxFraction()` | per shield, `0.30`–`0.77` | Max width the route number may span (as a fraction of the shield's width) before it shrinks to fit. The generic shields' values were measured from the atlas cell's y=26–38 mid-band (narrowest opaque run, ×0.80, clamped to `[0.30, 0.62]`). A state marker's is the width of that largest two-digit number, so a three-digit route shrinks to the same width and stays inside the outline. |
| `GuideSignShieldType.getRouteTextCenterX()` / `getRouteTextCenterY()` | `0.5` / `0.5` generic; per marker | Centre of the route number as fractions of the shield, measured from the cell's **top**-left. Pixel space runs upwards, so the renderers subtract the Y offset: `shieldCenterY − (centerY − 0.5) × SHIELD_SIZE`. Colour comes from `getRouteTextColor()` (the real sign's numeral colour: black on white, white on California's green and Minnesota's blue, green on Vermont, blue on South Carolina, yellow on the county pentagon). The state markers' four values and colour are written by `measure_shield_legends.py`; don't edit them by hand. |
| `CORNER_STEP` | `0.6` | Chamfer size per outer corner for ROUND corners. |
| `LIGHT_FIXTURE_SPACING` | `40.0` | Sign pixels of width per luminaire (2.5 blocks), clamped to `[LIGHT_FIXTURE_MIN=1, LIGHT_FIXTURE_MAX=12]`. |
| `LIGHT_ARM_REACH` | `7.0` | How far in FRONT of the face (decreasing Z) the luminaire rail stands off. |
| `LIGHT_HOUSING_WIDTH` / `_HEIGHT` / `_DEPTH` | `7.0` / `3.2` / `4.4` | Luminaire housing box. |
| `JOINT_OVERLAP` | `0.3` | Every member of the lighting assembly overlaps its neighbor by this much so no two faces are ever coplanar. |
| `LIGHT_NIGHT_SKY_THRESHOLD` | `8` | Effective sky light at or below which `SignLightMode.NIGHT` energizes the lights. |

### Sign lighting

`SignLightType` selects the hardware, `SignLightMode` selects when it is energized, and both live
in `GuideSignData` (JSON, not block meta — meta is full with FACING).

`DynamicSignParts.isLit` (shared with the street sign) runs once per render, before any geometry:

- `ON` → always lit. `OFF` / type `NONE` → never.
- `REDSTONE` → `TileEntityDynamicGuideSign.isPowered()`. The block's `neighborChanged` /
  `onBlockPlacedBy` write that flag server-side and `setPowered` syncs it to clients when it
  changes, so the renderer never polls neighbors per frame. `getBlockConnectsRedstone` returns
  true so wire runs up to the sign.
- `NIGHT` → a photocell: `getLightFor(SKY, pos) − calculateSkylightSubtracted(1.0f)`, so the
  lights come on at dusk, in a storm, and inside a tunnel, and stay off at noon in the open. A
  dimension with no sky reads 0 and the lights simply stay on. **Use `calculateSkylightSubtracted`,
  never `getSkylightSubtracted`**: the cached field behind the getter is written once in the
  `WorldClient` constructor and never updated, so on the client it reports the sky as it was when
  the player joined — a sign set to NIGHT while it was day stayed dark all night.

**Lit signs render fullbright.** When `lightOn`, `renderSign` raises `worldSkyLight`/
`worldBlockLight` to 240 for the face, border, and legend — which is how a real lit guide sign
reads at night, and covers INTERNAL entirely (it draws no fixtures). The block's true light is
kept aside in `ambientSkyLight`/`ambientBlockLight`, and `renderPost` and the fixture bracketry
use *that*, so posts and brackets stay dark at night around a glowing sign. Only the lens slab on
each housing goes fullbright, and only while lit; unlit it draws dull gray at ambient light.

**The lit effect is confined to the face by an aluminum sleeve.** `addBoxesToBufferLit` lights all
six faces of a box the same, so a fullbright plate spanning the sign's full depth glows along its
edges and its reverse — a lit sign read from behind was a bright outline in the dark, and its top
edge a bright line. The fix is geometric, not a lighting one: the painted plates (colored face,
border, exit tab background and border) are only `LIT_FACE_DEPTH = 0.35` deep, and each back slab
is drawn `BACK_SLEEVE_MARGIN = 0.06` **oversize** and starting `BACK_SLEEVE_LIP = 0.05` behind the
border plate's front, so it *sleeves* them: their side and rear faces end up inside it and only
their front faces are ever seen. Both back slabs draw at ambient light, so from behind, from the
side, and along the top edge a lit sign is as dark as the night around it.

Depths, front to back, for the body (`faceZ = 14.5`) and the tab (`tabFaceZ = 14.3`):

| Plate | Body z | Tab z |
|---|---|---|
| Colored face / tab background | 14.4 – 14.75 | 14.3 – 14.65 |
| Border plate | 14.5 – 14.85 | 14.4 – 14.75 |
| Aluminum back slab (ambient, oversize) | 14.55 – 16.05 | 14.45 – 15.95 |

No two of those values coincide, and the three outlines differ — coplanar faces z-fight. The
visible cost of the sleeve is a hairline of bare aluminum around the sign's edge, which is what a
real panel's edge looks like anyway. Anything new drawn behind the face plane must follow the same
rule, or it will glow from the back on a lit sign.

`renderSignLighting` draws a continuous stand-off rail across the sign with one arm and one
housing per fixture, below the bottom border for BOTTOM and above the top border for TOP. It runs
in the far-LOD path too — the fixtures are a handful of boxes, and a lit sign that loses its lights
at 64 blocks would be more conspicuous than the cost. `lightingOverhang(data)` is the public
reach beyond the sign edge, used by the GUI preview's fit math.

The sign emits **no** Minecraft block light: this is a rendering effect only, so there is no
chunk-relight cost and no light-update churn when a photocell sign switches at dusk.

### FHWA legend font (`GuideSignFontRenderer`)

Sign legend text (destinations, route numbers, banners, exit tab) renders in an FHWA-style
highway font, not the Minecraft font. `trafficaccessories/GuideSignFontRenderer.java` draws
textured quads from a pre-generated glyph atlas:

- **Atlas:** `textures/fonts/guide_sign_font.png` — 1024×512, fixed 64×72 cells, 16 columns,
  baseline at y=52, pen origin x=8, capital height exactly 40px. White glyphs on transparent,
  tinted per-vertex at draw time (so legend contrast colors and lightmap baking work unchanged).
- **Metrics:** `assets/csm/fonts/guide_sign_font.json` — texture/cell geometry plus per-glyph
  atlas cell and advance; parsed once, lazily, with Gson. Missing characters fall back to `?`;
  a missing metrics file logs once and draws nothing (no crash).
- **API units:** cap height in sign pixels — `getStringWidth(text, capHeightPx)` and
  `drawString(text, leftX, centerY, z, capHeightPx, rgb, sky, block)`. Text is drawn
  left-aligned with capitals vertically centered on `centerY`, in the TESR's un-mirrored pixel
  space (+X reader-right, u0 = glyph left edge).
- **Generation:** dev-env-utils `GuideSignFontAtlasTool` renders
  `assets/csm/fonts/highway_gothic_wide.ttf` (shipped by Core, since every module's
  signs and boards draw with it) at whatever point size makes 'H' exactly 40px tall. Glyph set: A–Z a–z 0–9 and
  ` -.,'"/&():;?!+#%`. Rerun it after changing the font or glyph set; it rewrites both outputs.

The exit tab is **flush-mounted**: its background starts at the sign border's outer edge
(`signTop + borderInset`), so tab and sign read as one attached assembly. Only the **first
panel's** exit tab renders (stacked lower panels have no free top edge); the GUI labels the toggle
accordingly on lower panels. Legend colors (border, dividers, default text) contrast with the sign
color via `GuideSignColor.isLight()` — near-black on WHITE/YELLOW/ORANGE/FLUORESCENT_YELLOW_GREEN/CORAL signs, white otherwise. The
back of the sign body and exit tab is covered by an unpainted-aluminum gray slab, like a real
sign's reverse.

**Dynamic sizing.** The sign auto-sizes to its content. `computeTotalSignWidth` takes the widest
row (and exit-tab width), adds `2 × PANEL_PADDING_SIDE` and `2 × borderInset`, then clamps to a
floor of `data.getMinWidth()` (user-settable 16–96). `computeTotalSignHeight` sums per-row
`ROW_HEIGHT + ROW_SPACING + verticalSpacing` (plus `BANNER_AREA_HEIGHT` for banner rows), adds top
/ bottom padding, panel gaps, and `2 × borderInset`, then clamps to a floor of 16.

**Fill spaces.** A row holding a SPACING element with `fill` set spans the content: it starts at
the content's left edge whatever its alignment, and the room it leaves over
(`contentWidth − computeRowWidth`) is shared among its fill spaces (`rowFillExtra`) on top of
their own width. `computeRowWidth` counts a fill space at its own width only, so a fill never
widens the sign; it takes what the widest row and the min width leave. That is how a
destination sits at the left with its distance at the right edge, and how every row's figures
line up on a D1-xc or D2 sign.

**Arrow-per-lane (APL) band.** A panel with `aplLanes > 0` gets a band under its rows, drawn by
`renderAplBand` before the next panel's divider: one atlas `GuideSignArrowType.UP` arrow per lane,
`APL_ARROW_WIDTH = 9` wide by `APL_HEIGHT − 2` tall, centered in each lane slot at a pitch of
`contentWidth / aplLanes`. The band is `APL_HEIGHT = 15` tall. The rightmost `aplExitLanes` slots sit
on a `GuideSignColor.YELLOW` patch z-layered behind the arrows (`faceZ − 0.15…−0.05`, arrows at
`faceZ − 0.3`), with those arrows tinted `0.08` dark; when the patch spans at least
`APL_EXIT_TEXT_MIN_WIDTH = 20` sign px it carries dark "EXIT ONLY" legend at
`APL_EXIT_TEXT_CAP_HEIGHT = 2.8` near the patch bottom, shrunk to fit if it would overhang. Because
lanes need room, `computeTotalSignWidth` floors the content width at
`aplLanes × APL_LANE_MIN_PITCH (11)`.

The band is subject to the same lockstep rule as rows: the render loop spends exactly
`ROW_SPACING + APL_HEIGHT` on it (after the trailing-spacing give-back), and
`computeTotalSignHeight` adds exactly `APL_HEIGHT + ROW_SPACING` for every panel with APL on. Change
one and you must change the other, or the sign's content drifts off its face.

**ROUND corners.** `DynamicSignParts.addRectBoxes` approximates a rounded corner as two overlapping boxes — a
horizontal strip and a vertical strip — that leave a `CORNER_STEP`-sized square notch at each of the
four outer corners. It falls back to a single SHARP box when the style is SHARP or the rectangle is
too small to notch (≤ `2 × CORNER_STEP` on either axis). Applied to both the sign body and the exit
tab.

**Lighting.** Text, route numbers, banner text, shields, arrows, and geometry all bake the block's
actual combined light per-vertex (`world.getCombinedLight(pos, 0)`, split into sky/block) via the
BLOCK vertex format, so the sign responds to the day/night cycle and nearby lights instead of
rendering fullbright. The renderer binds a 1×1 white texture (`textures/blocks/white1px.png`) for
untextured geometry rather than calling `disableTexture2D`, and restores that binding after every
FontRenderer / atlas pass, because shaders ignore `disableTexture2D` global state.

---

## Network / Edit Path

### GUI (`DynamicGuideSignGui`)

Four tabs on `AbstractScrollingSignGui`, the frame it shares with the street sign editor: tabs,
scrolling, Save/Cancel and the live preview. A tab strip (buttons 100–103) switches `currentTab`; the active tab's button is
disabled. Content between the tab strip and the Save/Cancel buttons scrolls with the mouse wheel
(`Mouse.getEventDWheel()`); buttons and text fields are hidden (`visible = false`) unless they fit
**entirely** between the fixed strips (`CsmScrollViewport.isRowVisible`), so they don't intercept
clicks or bleed through them -- a widget half under the Save row is invisible but still clickable,
and vanilla presses every button under the cursor rather than the first (see the street sign
document), and a scrollbar indicator is drawn
when content overflows.

- **Properties** (`TAB_PROPERTIES`): sign color cycle, post type cycle, border +/−, min-width,
  min-height, corner style, auto-fit, lighting type and light mode (two full-width cycles —
  the friendly names do not fit a half-width button), panel count, the template picker
  (`<` / `>` choose, the middle button applies the template it names), and copy/paste. Cycling the lighting type off parks the mode at OFF; cycling it on from OFF
  moves the mode to NIGHT, so fitting lights to a sign visibly does something.
- **Panel** (`TAB_PANEL`): panel prev/next, exit-tab toggle/position/color/toll/text, APL lane and
  exit-lane steppers, scrollable row list with add/remove, and "edit row" which jumps to the Row tab.
- **Row** (`TAB_ROW`): row prev/next, vertical-spacing +/−, row-alignment cycle, element list with
  add/remove/up/down, and a contextual editor per element type (text field + scale; shield type +
  route field + banner; arrow type + scale; spacing width + the Fill Row toggle; symbol type +
  scale).
- **Preview** (`TAB_PREVIEW`): a live WYSIWYG render of the sign at the top — drawn by the
  TESR's own code path (`renderForGui`, fullbright, scaled to fit, scissor-clipped to its box;
  the GUI transform flips Y because sign pixel space is +Y-up, and flips Z because GUI ortho
  treats larger z as closer while the readable face sits at smaller z than the aluminum back) —
  followed by the text summary (color/post/border/corners/lighting, per-panel exit-tab info,
  per-row alignment/spacing/patch/elements). The preview shows the fixtures energized whenever
  a lighting type is fitted and the mode is not OFF: it has no world to read redstone or the
  time of day from, and showing them dark is not what the player is trying to see. Its fit math
  adds `lightingOverhang(data)` to whichever edge carries the fixtures.

**Copy/paste** uses a process-static `clipboardJson` field. Copy serializes the current data to JSON;
Paste deserializes it back (the Paste button is disabled while the clipboard is empty). This lets a
player duplicate a sign's layout across blocks within a session.

Save sends a `DynamicGuideSignUpdatePacket(pos, data.toJson())`; Cancel closes without sending. A
sign over `DynamicGuideSignUpdatePacket.MAX_JSON_BYTES` (32,000 bytes; a full 4 x 6 x 6 sign in plain
letters is about 27,000) is not sent: the editor stays open and says so in its title line.

Each text field writes back only to the element or exit tab it was opened for, and `initGui` drops
the fields of the tab it replaces, so changing the selection, pasting or applying a template never
puts one field's text into another element.

### Server apply

`DynamicGuideSignUpdateHandler` runs `Side.SERVER`. It schedules work on the server thread and:

1. Rejects the packet if the player may not edit there (`CsmPacketUtils.mayEdit`: reach, build
   permission, spawn protection). The packet itself refuses to decode a document over
   `MAX_JSON_BYTES`.
2. Looks up the TE, and if it is a `TileEntityDynamicGuideSign`, calls
   `setSignData(GuideSignData.fromJson(json))`, which stores the document **as the server reads
   it**, not the client's text, invalidates the cache, and `markDirtySync`s the block so the change
   propagates to clients.

`GuideSignData.fromJson` holds everything to what the editor allows, because Gson writes the fields
past the setters: missing panels, rows and elements are dropped, the lists are cut to 4 / 6 / 6, and
every number goes through its setter's clamp (a NaN scale becomes 1). A crafted document, or one
set by a command, therefore cannot crash the clients that draw it. An element type this version
does not know is left as it is.

---

## Bicycle Destination Signs

The MUTCD 11th Edition bicycle destination guide signs (Figure 9D-1; drawn in the 2024 Standard
Highway Signs) are modes of this sign rather than fixed faces, since every one carries the
player's own destinations, arrows and distances. Two things in the data model make them:

- the **SYMBOL** element, the bicycle (`GuideSignSymbolType.BICYCLE`), white like the arrows and
  tinted the same way, so it goes dark on a yellow patch;
- the **fill space**, which pushes a row's distance (and a right arrow) to the sign's right edge.

The templates lay them out as the figure does:

| Template | Layout |
|---|---|
| D1-1b / D1-1c | one row: `← bicycle Campus`, or `bicycle Stadium [fill] 6 →` with the mileage |
| D1-2b / D1-2c | two panels, one destination each; the panel divider is the white rule between them |
| D1-3b / D1-3c | three panels (up, left, right) |
| D2-1a / D2-2a / D2-3a | one panel: the bicycle at 1.75× over one to three `Destination [fill] miles` rows |
| D2-1 / D2-2 / D2-3 | the same distance list without the bicycle (the general distance signs the D2-a ones derive from) |

A left or up arrow leads its row with the bicycle to its right; a right arrow ends its row and
the bicycle leads it (MUTCD 9D.01, paragraphs 15 and 16). Rows are left-aligned, the arrows set
at 0.85 (about a capital tall and half again as long, as drawn), destinations in mixed case at
1.0. The sign is green on a single centre post; every value is the player's to change.

**Making one.** Open the sign, Properties tab, step the template picker to a `Bike ...` entry
with `<` / `>`, and press Apply. Then on the Row tab edit each destination's text, the distance
text, or the arrow's direction; add a row (or a panel, up to four) for more destinations. A
travel time is one more text element after the distance (a row holds six), though the MUTCD
advises against travel times on bicycle destination signs (9D.01 paragraph 19). Any other
sign can use the bicycle too: Type cycles to Symbol on any element.

## Overhead Sign Trusses

The galvanized box trusses in the Traffic Accessories tab (`trafficaccessories/truss/`, all
assets from `gen_sign_truss.py`) are what a guide sign hangs from over a road.

- **`BlockSignTruss`**, 1x1 (`sign_truss`) and 2x2 (`sign_truss_large`): only the axis is
  stored (meta 0/1/2 = x/y/z), taken like a log's from the face it is placed against, so the
  one block is a sign bridge's span, its leg, or a cantilever's upright and arm. Everything else
  is actual state: an end frame where the truss does not carry on along its axis (the end of a
  cantilever's arm included), and a base plate with anchor bolts under a standing truss on
  anything that is not truss or air. Each 2x2 block is a quarter of the section, finding which
  from whether the same truss carries on below it along the plane's two cross axes (`A_HIGH`,
  `B_HIGH`; the plane's axes are named in `LARGE_CORNERS`, and the Java and the generator must
  agree). It collides as a full block, since a player would fall between a 1x1's chords.
- **`BlockSignTrussLight`** (`sign_truss_light`): the low-profile truss most newer sign
  bridges use, a shallow span of thin pipe chords with verticals and V lacing on twin-post
  ladder frames. One block, four stored kinds (span along x or z, frame carrying a span along x
  or z); placed on a side face it is a span along that axis, on a top or bottom face a frame set
  to carry a span across the way the player looks. A span's end runs its chords into a frame
  beside it (`join_*`) or closes with an end frame; a frame caps its posts and stands on base
  plates. Both truss blocks implement `ISignTruss`, which tells a hung sign the truss's top and
  how far in its front chords are, so the hanger clamps reach them.
- **`BlockTrussCatwalk`** (`sign_truss_catwalk`): the maintenance walkway in front of a truss
  below its signs. Facing is the outer, railed side; side-by-side catwalks of one facing join,
  with railings across open ends. Its railings collide at a fence's height.
- **Hanging a sign**: `PostType.TRUSS` draws hanger brackets on the sign's back up to the top
  of the truss in the block behind it (`TileEntityDynamicGuideSign.getTrussTop`, looking 8
  blocks up and 4 down), with a clamp over the truss's front chord. A sign placed against a truss
  starts as TRUSS. The truss top is part of the hardware display list's key, so a truss built
  after the sign is picked up. The look is up to 13 block reads, so the tile entity caches it
  (with the chord inset) for 20 ticks rather than the renderer taking it every frame; the server
  syncs a TRUSS sign when the cell behind it changes (`BlockDynamicGuideSign.neighborChanged`,
  deferred behind the block change), and the sync's `readNBT` drops the cache, so a truss built
  or broken right behind shows at once and one further up the column within a second
  (`NeighbourLookExpiryTest`).
- **Road signs**: an `AbstractBlockSign` facing square away from a truss span behind it takes
  the setback shift (`getBlockIsInFrontOfSignTruss`, beside the signal arm case), which puts its
  own post against the truss as the hanger. Nothing is added to the signs' 686 blockstates; the
  low-profile truss draws clips from its chords out to the post instead (`sign_neg`, `sign_pos`,
  on the truss), since its chords sit three sixteenths in from the face.

## Key Bugs Fixed (design constraints to preserve)

These were resolved during development; the listed root causes are constraints to keep in mind when
modifying the renderer.

| Symptom | Root cause | Constraint |
|---|---|---|
| Sign face renders white / colors appear on the back | The colored face shared (or sat behind) the border's Z depth | The colored face is drawn at `faceZ − 0.1` (toward the viewer), in front of the border. Keep face/overlay Z offsets negative (toward front). |
| White or grey bands across the face from about sixty blocks out (the far LOD shows nothing but the plates) | The border plate sits 0.1 px behind the face and the back slab 0.05 px behind the border, under the depth buffer's resolution at that range | `renderSignBackground` pushes the border back 1 and the back slab 3 depth-buffer units by polygon offset (units only: a slope factor pushed the slab behind the plates it sleeves at glancing angles); the face is not moved, so the legend keeps its place. Raw GL inside the display list, and `renderSign` resyncs `GlStateManager` after it. Keep the z gaps too. |
| Exit tab z-fights with / clips into the sign | Tab shared the sign face's Z and was anchored inside the content area | The tab uses a separate Z layer (`faceZ − 0.2`) and is anchored to the sign's top edge (`signTop`), not `panelY`. |
| Overhead mode shows two posts | The OVERHEAD case drew posts | OVERHEAD must draw no posts (empty break in `renderPost`). |
| Banner text overflows the sign | Banner floated above the shield, past the row bounds | Banner-bearing rows reserve `BANNER_AREA_HEIGHT` above their content, and banner text is centered in that reserved zone. Both `computeTotalSignHeight` and `rowHasBanner` must account for it. |
| Content drifts under the border for LEFT/RIGHT alignment | Width/height didn't include the border inset | `computeTotalSignWidth/Height` add `2 × borderInset`, and `contentLeft/Right` subtract it, so aligned content stays inside the border. |
| Everything positional rendered mirrored (element order right-to-left, LEFT/RIGHT alignment and tab/post sides swapped) while text/textures read correctly | Local +X points to the reader's LEFT on the readable face; text and atlas quads were individually counter-flipped, masking the mirror | The renderer un-mirrors pixel space once (`translate(16,0,0); scale(-1,1,1)`); overlays draw unflipped (see "Mirrored pixel space" above). Never re-add per-overlay flips. |
| Content drifted lower with each panel; bottom row touched the edge | Render loop spent `ROW_SPACING` after a panel's last row; `computeTotalSignHeight` only counts spacing between rows | The loop gives back the trailing `ROW_SPACING` per panel. Keep the loop and `computeTotalSignHeight` in lockstep — this class of mismatch has bitten repeatedly. |
| Every panel's exit tab rendered at the sign top, overlapping | Tabs were anchored to `signTop` regardless of panel | Only panel 0's tab renders; the GUI labels lower panels' toggles "(top panel only)". |
| Scaled-up text overflowed its row and the sign bottom | Fixed `ROW_HEIGHT` regardless of `textScale` | Rows size via `computeRowHeight` (used by BOTH the render loop and the height calc). |
| Route numbers invisible on white/light shields | Number always drew white | Per-type `GuideSignShieldType.getRouteTextColor()`. |
| State markers that were not the state's marker: California a map pin; Texas a map of Texas when the real marker is a square; most states a generic hexagon or diamond | The silhouettes were typed from memory as coordinates, which nobody can review | Every state, DC and province marker is a sourced public-domain SVG (`guidesign/shields/SOURCES.md`), and its number placement is measured off the atlas by `measure_shield_legends.py`. |
| Sign untargetable (no hitbox) from the readable side | Block AABB face mapping was 90° off from the TESR's rotation | AABB mapping matches the TESR: SOUTH/WEST/NORTH/EAST → south/east/north/west face. |
| Hitbox on the wrong face for three of four facings — and the mapping above kept "looking 90° off" no matter how it was turned | `AbstractBlockRotatableNSEW.getBoundingBox` **already** rotates whatever `getBlockBoundingBox` returns by FACING, so the per-facing switch rotated it a second time. Measured, the box came out on the north face for *all four* facings: only a north-facing sign was ever right. The earlier "90° off" fix was compensating for the second rotation rather than removing it. | The block overrides `getBoundingBox` to return `getBlockBoundingBox` unrotated. Give the box in world orientation and let nothing turn it again. Invisible in a screenshot — the block still has a hitbox, still inside itself — so verify it by reading `boundingBox` back out of a running game with `server_get_block`, never by eye. |

---

## Extending

### Add a new state shield

1. **Append** an enum entry to `GuideSignShieldType` (never insert: ordinals are serialized) with a
   free `(atlasCol, atlasRow)` cell — row 10 col 7 and rows 13–15 are unused.
2. Find the marker's public-domain blank on Wikimedia Commons, simplify it (strip editor metadata,
   empty text placeholders and any numeral; keep a `viewBox`), save it as
   `guidesign/shields/<constant_lower>.svg` and add its row to `SOURCES.md`.
3. Add a `drawSvgShield(g, col, row, "<file>.svg")` line to `drawShields` and regenerate
   `sign_atlas.png` with `GuideSignAtlasTool`.
4. Add the constant to `MARKERS` in `dev-env-utils/scripts/measure_shield_legends.py` with a seed
   point on the face where the real sign sets its number and the numeral colour, run it, and confirm
   `--check` passes.

The TESR, the street sign and the GUI pick it up automatically — shields are looked up by atlas
coordinate and the GUI cycles `GuideSignShieldType.values()`.

### Performance note (display-list caching)

The sign's **background** — border, painted face and backing — is cached in a display list. The
**legend** is not, and deliberately so: skipping the legend entirely is worth 0.4% of frame time at
a dense test scene against 7.6% for the whole renderer, so there is nothing there to justify
reproducing its interleaved white-pixel, atlas and font binds inside a list.

The background list is keyed on the block's combined light **and on whether the sign is lit**. The
lit bit is not optional: `SignLightMode.NIGHT` resolves against the sky every frame, so a sign can
start and stop being lit without the tile entity ever being marked dirty. `cleanupDisplayList`
releases the list from the TE's `invalidate` / `onChunkUnload`.

An earlier attempt at caching the *whole* renderer was reverted, and the note that replaced it
blamed "Tessellator/VBO interaction" and prescribed raw GL11 calls inside the list. **That
diagnosis was wrong.** The real constraint is narrower and is set out in full under
"Display lists: one texture, no cached state" in `TRAFFIC_SIGNAL_SYSTEM.md`. Read it before
extending any list here.
