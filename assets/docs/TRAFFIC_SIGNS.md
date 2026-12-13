# Traffic Signs System

Technical documentation for the traffic sign subsystem in the City Super Mod.

## Overview

The traffic signs system provides 472 road sign blocks modeled after real US road signs. While
each sign is a simple block with only a registry name override, the system uses a sophisticated
Forge blockstate format with dynamic properties for post extensions and signal arm setback.

All sign code lives in `src/main/java/com/micatechnologies/minecraft/csm/trafficsigns/`.

## Class Hierarchy

```
AbstractBlock
└── AbstractBlockRotatableHZEight  ← 8-direction horizontal rotation
    └── AbstractBlockSign          ← sign-specific properties (DOWNWARD, SETBACK)
        ├── BlockBeachClosedSign
        ├── BlockLHSStopSign
        ├── BlockSpeedLimit25Sign
        ├── ... (472 concrete sign blocks)
        └── BlockTrafficSign           ← one class, registry name per instance
            └── BlockInStreetSign      ← the R1-6 paddle; settles onto the road below
```

Every concrete sign block is minimal -- just a registry name:

```java
public class BlockSpeedLimit25Sign extends AbstractBlockSign {
    @Override
    public String getBlockRegistryName() {
        return "speedlimit25sign";
    }
}
```

All behavior is inherited from `AbstractBlockSign`.

## AbstractBlockSign

**Extends:** `AbstractBlockRotatableHZEight`

### Properties

| Property | Type | Values | Purpose |
|---|---|---|---|
| `FACING` | `PropertyEnum<DirectionEight>` | N, NE, E, SE, S, SW, W, NW | 8-direction rotation (inherited) |
| `DOWNWARD` | `PropertyBool` | true/false | Whether to show extension post below |
| `SHIFT` | `PropertyEnum<SignShift>` | none, setback, backtoback | Where in its block the plate is drawn |

### Dynamic State (`getActualState`)

`DOWNWARD` and `SHIFT` are computed dynamically from the world, not stored in meta:

**DOWNWARD** -- Set to `true` when the block below is a `BlockSlab`, or a guardrail the post
passes down through:
- Adds an extension post model below the sign to visually connect it to the surface
- Automatically detected each render frame

**SHIFT** -- `setback` when the sign is in front of an `AbstractBlockTrafficPole`'s signal arm or
hung from a span wire, `backtoback` when it pairs with a sign facing the other way, `none`
otherwise. Back-to-back wins over setback. See "The Three Shift Models" below.

### Meta Encoding

Only FACING (0-7) is stored in block meta. DOWNWARD and SHIFT are computed from world
context via `getActualState()`. This avoids wasting meta bits on information that can be
derived.

### Bounding Box

Small flat box oriented by facing direction:
```java
new AxisAlignedBB(0.3125, 0.0, 0.875, 0.6875, 1.0, 1.0)
```
Automatically rotated for all 8 directions via `RotationUtils`.

The double-sided ONE WAY signs (`signdoubleoneway`, `signdoubleonewayb`) are the exception:
their blades run along the facing axis, either side of the post, rather than across it, so the
ordinary slab stood a quarter turn off them (#393). `BlockDoubleOneWaySign` gives them the
blades' and post's own box, z -11..15 as authored and 12.5 further back set back, for both the
selection and the collision box; `DoubleOneWaySignBoxTest` holds it to the models' bounds.

### Render Layer

`BlockRenderLayer.CUTOUT_MIPPED` -- required for transparent sign textures.

## The Three Shift Models

Every sign's blockstate names a model for each value of `shift`, and the three are not three
independent models. They are one model drawn in three places, and how far back each one goes is
fixed by what has to line up with it.

| `shift` | Where the model sits | Why there |
|---|---|---|
| `none` | as authored: plate at the front of the block, post behind it at z 0.5 to 3.5 | the ordinary sign |
| `setback` | the whole model moved **+12.5** in z: plate at 12.5 to 13, post filling 13 to 16 | the plate lands in line with a signal arm's hardware, or with the housings hanging beside it on a span |
| `backtoback` | the whole model moved **+28.5** in z -- the setback plus a block -- **and the post dropped** | the plate lands in the PARTNER's block, on the far side of the partner's post, so one post carries a face each way |

The 28.5 is not a free choice. The partner a block behind is turned 180 degrees, so its own post
occupies z 28.5 to 31.5 in this sign's frame and its plate 31.5 to 32. Putting this sign's plate
at 28.5 to 29 backs it onto the near end of that post: two faces, one post, the way a real
back-to-back assembly is built. Anything nearer leaves daylight between the two signs; anything
further lands inside the partner's own plate and z-fights with it across the whole face. A sign
that is several blocks wide does the same thing at the same depth (see "Signs Bigger Than Their
Block") -- 28.5 is the one convention, whatever the plate is made of.

Two details that look like noise and are not. The back-to-back model paints its face on a
hundredth-of-a-unit sliver at 28.49 rather than on the plate itself, because the plate's own front
face is coplanar with the end cap of the partner's post; and it keeps no post of its own, because
the partner's is already standing there.

A third, which did ship wrong. Every hand-built plate paints its art on that sliver, in all three
shift models, and the plate used to draw its own front face as well: bare metal a hundredth of a
unit -- 0.000625 blocks -- behind the art. A 24-bit depth buffer behind Minecraft's 0.05 near plane
resolves `z * z / 838861` blocks at `z` blocks away, which passes that gap at 23 blocks and is
unreliable from half of it, so two thirds of the mod's signs flickered between their face and bare
metal from a dozen blocks out, and looked perfect from where a model gets checked (issue #212). The
plate's front face cannot simply be deleted: most faces have rounded corners and many do not fill
their plate, so the metal behind the art is part of the sign. Instead the plate keeps its sides and
back and loses its front, and a **backing** element carries that face 0.4 units further back --
0.41 behind the art, good past 100 blocks, where a sign is a few pixels. From the front nothing
changes, and the art does not move, so 28.49 stands. The yield-shaped models have no plate; there
it was the end cap of the post's centre bar, which the next box of the post covers anyway, and it
is simply gone. `SignFaceDepthTest` fails the build on two overlapping faces, looking the same way
in different textures, less than 0.2 units apart; `dev-env-utils/scripts/fix_sign_plate_backing.py
--apply` is the repair for a plate copied from an old revision.

### The invariant, and the check that holds it

**Every `shift` entry must name a model that actually differs from the one it is shifting from,
and a `backtoback` model must put its geometry in the block behind.** Both ways of breaking that
have shipped:

- a `shift` entry that names the default model -- the shift then renders as nothing, and the sign
  simply never goes back to back;
- a `backtoback` model built by keeping the FIRST element of the `none` model and moving that.
  On a sign model element zero is the plate, so this worked; on a mount model it is one bar of a
  bracket, so what appeared in the block behind was a fragment of the hardware with the rest of
  the bracket missing. A wrong model looks worse than no model.

`SignShiftModelTest` (roads module) measures the shipped resources and fails the build on either:
it resolves all three models for every blockstate whose default model lives under
`csm:trafficsigns/`, and requires that `setback` and `backtoback` each differ from `none`, that
`backtoback` is not merely the setback model, that its front-most geometry lies between one block
and 29 units behind the `none` model's, and that the plate it paints is the same size as the
sign's own. It reads OBJ-backed signs too, in blocks rather than model units.

A `backtoback` model with no elements at all is allowed for a piece that has no face of its own:
`signpost` is all post, and in back-to-back the partner's post already stands through this block,
so drawing a second one would only z-fight with it.

### What is exempt, and why

Three signs are on the test's exemption list, because back-to-back has no meaning for them
rather than because it is unfinished:

- **`signstatelawstopforpeds`** and its LED twin -- the R1-6 in-street paddle stands in the
  roadway on a flexible base, painted on both sides. There is no plate to move and no post to
  share.
- **`signdoubleoneway`** / **`signdoubleonewayb`** -- the double one-way blades already read from
  both sides, and they run 26 units along the very axis the shift moves. A copy a block back
  would have to reach z 43.5, past the -16..32 an element may occupy before the whole model
  silently fails to load.

### Every element needs a rotation, even a zero one

A sign facing a diagonal is its model turned 45 degrees by the blockstate's `transform`, and
Minecraft's `FaceBakery` does one more thing to an element that has **no** `rotation`: after
turning its quads it snaps each to the quad's own axis-aligned bounding box (`applyFacing`).
At 0, 90, 180 and 270 degrees that changes nothing; at 45 it redraws the face square to the
world. The STOP sign's back plane (`gen_octagon_sign_back.py`, #358) went in without one, and
every diagonal STOP sign showed a flat square back across its post, 45 degrees off the octagon
(#392). Give every element `"rotation": {"angle": 0, "axis": "y", "origin": [8, 8, 8]}` when it
has no real one; `SignDiagonalModelTest` fails the build on a sign model element without it, in
Roads and in Transit's `sign_*` bus stop models alike.

### Which sign of a pair moves

Only one of the two may take `backtoback`: the model puts the plate in the partner's block, so if
both took it they would swap places, each ending up behind the other with its art pointing inward
and its blank back to the world.

Support below normally decides it -- the sign standing on its own post keeps its place, the one
hanging in front of it moves. Support is the ground (any block with a solid top), a slab, a
traffic pole, a guardrail the post passes through, or a sign below that keeps its post in this
column. The ground was missing until #399: two posts built side by side on the ground, facing
opposite ways, counted as a pair hung in the air, and the tie-break sent the bottom block of one
of them back to back, where a post's model is empty -- it vanished and left its box behind. Two
signs standing directly on the ground back to back are therefore two posts now, not one. But a pair hung in the air, on a span wire or on a mast, has support
under neither, and both used to qualify; that is what made back-to-back look broken on the big
panel signs. `AbstractBlockSign.isDesignatedShifter` breaks the tie: the facings of a pair are
always opposite, so exactly one of them is north or west, and that one moves. It has to be a
property of the pair rather than of whichever block the renderer reaches first, because each
block computes its own `getActualState` knowing nothing of what the other decided --
`SignBackToBackRuleTest` pins that down as a pure function.

**Stacked pairs.** "Support below" includes a sign below, but only one that keeps its own post in
this column. Two signs stacked on a post with two more hung on their backs used to come out half
right (#394): the lower hung sign, over nothing, moved its plate behind the post and dropped its
own post, but the upper one stood "on" that lower sign, counted as supported and stayed put -- its
plate a whole block behind the assembly, on a stub of post standing on air. A sign below that has
itself gone back to back has left the column and carries nothing, so `hasSupportBelow` asks it
how it is drawn, which walks the stack down (both columns, memoised per call, at most
`MAX_STACK_DEPTH` levels). Every sign of the hung column then moves and every sign of the posted
one stays, at any height; a pair hung with neither column posted moves the tie-break's column
whole. The walk only happens for a sign that has a partner behind it. It is still worked out
afresh on every call, never stored: what it reads is the blocks, not another sign's shift.

## Forge Blockstate Format

Traffic signs use the **Forge blockstate format** (`"forge_marker": 1`) instead of vanilla's
flat variant system. This is critical for managing the combinatorial explosion of properties.

### Why Forge Format?

With 8 facing x 2 downward x 2 setback = **32 variant combinations** per sign, vanilla's flat
format would require 32 explicit entries. Forge's format lets you define each property
independently.

### Structure

```json
{
  "forge_marker": 1,
  "defaults": {
    "model": "csm:metal_signpostback_diamond_sign",
    "textures": {
      "all": "csm:blocks/signpostmetal",
      "particle": "csm:blocks/signpostmetal",
      "0": "csm:blocks/signpostmetal",
      "1": "csm:blocks/speedlimit25sign"
    }
  },
  "variants": {
    "facing": {
      "n":  {},
      "ne": { "transform": { "rotation": [{"x":0}, {"y":45},  {"z":0}] } },
      "e":  { "transform": { "rotation": [{"x":0}, {"y":90},  {"z":0}] } },
      "se": { "transform": { "rotation": [{"x":0}, {"y":135}, {"z":0}] } },
      "s":  { "transform": { "rotation": [{"x":0}, {"y":180}, {"z":0}] } },
      "sw": { "transform": { "rotation": [{"x":0}, {"y":225}, {"z":0}] } },
      "w":  { "transform": { "rotation": [{"x":0}, {"y":270}, {"z":0}] } },
      "nw": { "transform": { "rotation": [{"x":0}, {"y":315}, {"z":0}] } }
    },
    "downward": {
      "false": {},
      "true": {
        "submodel": {
          "extension": {
            "model": "csm:metal_signpost",
            "transform": { "translation": [0, -1, 0] }
          }
        }
      }
    },
    "setback": {
      "false": {},
      "true": {
        "model": "csm:metal_signpostback_diamond_sign_setback"
      }
    }
  }
}
```

### Key Forge Features

| Feature | Vanilla | Forge |
|---|---|---|
| **Marker** | None | `"forge_marker": 1` required |
| **Defaults** | N/A | Shared config applied to all variants |
| **Variant Structure** | Flat map of all combinations | Separate maps per property |
| **Transformations** | Only `"y"` rotation (0/90/180/270) | Full `transform` with x/y/z rotation and translation |
| **Submodels** | N/A | Conditional model addition with positioning |
| **Texture Override** | Per-variant only | Global defaults with per-variant overrides |

### Texture Slots

| Slot | Purpose |
|---|---|
| `"all"` | Fallback texture |
| `"particle"` | Break/fall particle texture |
| `"0"` | Metal post texture (shared across all signs) |
| `"1"` | Sign face texture (unique per sign block) |

### Shared Base Models

| Model | Shape | Used By |
|---|---|---|
| `metal_signpostback_diamond_sign` | Diamond frame | Warning signs |
| `metal_signpostback_diamond_sign_setback` | Diamond frame (set back) | Warning signs near poles |
| `metal_signpost_octagon_sign` | Octagonal frame | Stop signs |
| `metal_signpost` | Simple vertical post | Extension posts (DOWNWARD) |
| (and others for rectangular, square, etc.) | | |

### What the Three Shift Models Are

`AbstractBlockSign.getActualState` works out a `shift` of `none`, `setback` or `backtoback` from
the sign's neighbours, and the blockstate's `shift` variant swaps the model for it. The shift is
*only* that model swap -- the block never moves -- so a plate shape needs all three models
authored, and each has a fixed geometry:

| Shift | Plate | Post | Why |
|---|---|---|---|
| `none` | at the block's front face, z 0..0.5 | z 0.5..3.5, behind the plate | the ordinary roadside sign |
| `setback` | z 12.5..13 | z 13..16, reaching the back of the block | the whole assembly moved 12.5 units to the back of its own block, to clear a signal mast arm or to line up under a span wire |
| `backtoback` | z 28.5..29, i.e. in the block *behind* | none | the partner's plate crosses into the supported sign's block and mounts on the back of *its* post; the two share one post |

Back-to-back only ever shifts the partner that has nothing under it, so the sign that owns the
post keeps `none` and its post stays where it is. That is what makes the fixed 28.5 work: a
`none` post always ends at z 3.5, so a plate whose front face lands at z 28.49 (28.5 - the plate's
own thickness, mirrored into the neighbour's block) always comes to rest flush against the back
of it.

**Every `shift` entry must name a model that actually differs from the default.** An entry that
repeats the default model, or names a copy with the same element boxes, compiles and loads
cleanly and then does nothing: the computed shift never reaches the screen, and two signs placed
back to back simply intersect. This is what the yield-plate family
(`yieldsign`, `signnopassingzone`, `signrailroadcrossbuck`, `signschoolbusstopahead`,
`signschoolcrossing`, `signschoolcrossingflashingled`) did until `yield_sign_setback` and
`yield_sign_back_to_back` were written for it.

On a plate that is painted on both sides -- the yield family paints `#1` on the north face and a
`_back` texture on the south -- the back-to-back model keeps **both** faces. The back is not
merely hidden behind the partner: the yield plate is 23 units across, wider than the block and
wider than a standard 16-unit plate, so on a mixed pair its corners show around whatever is in
front of them, and they have to show the sign's own back rather than its legend reversed.

The one deliberate exception is the in-street paddle (see "The In-Street Pedestrian Sign" below),
which has no post to move and already carries its legend on both faces.

## Adding a New Traffic Sign

1. Create a class extending `AbstractBlockSign`:
   ```java
   public class BlockMyCustomSign extends AbstractBlockSign {
       @Override
       public String getBlockRegistryName() {
           return "mycustomsign";
       }
   }
   ```

2. Create the sign face texture at `textures/blocks/trafficsigns/mycustomsign.png`, at the size
   its plate is given (see [Texture resolution](#texture-resolution): 128 px for any plate up to
   1.5 blocks). Draw it larger if that is easier and bring it down with
   `sign_texture_size.fit`, or `cap_sign_textures.py --apply`; `SignTextureSizeTest` fails the
   build on a face stored larger than its plate needs

3. Create blockstate JSON at `blockstates/mycustomsign.json`:
   - Copy an existing sign's blockstate as a template
   - Change `"1"` texture in defaults to `"csm:blocks/mycustomsign"`
   - Choose the appropriate base model (diamond, octagon, rectangle, etc.)

4. No block model JSON needed -- the Forge blockstate format handles everything via the
   shared base models and texture slots.

5. Add lang entry: `tile.mycustomsign.name=My Custom Sign`

6. Register in `CsmTabRoadSigns` via `initTabBlock(BlockMyCustomSign.class, event)`

The 8-direction rotation, slab extension, and pole setback behavior are all inherited
automatically.

## Stacking Behavior

Signs inherit facing from the sign directly below them (from `AbstractBlockRotatableHZEight`,
through `AbstractBlockSign.inheritsFacingFrom`). This means placing a sign on top of another sign
automatically aligns them. Players only need to set the facing on the bottom sign. Only a sign
block passes its facing up: a sign on a guardrail faces the way the player chose.

A double-sided assembly is built the same way: stack the signs on the post, then hang their
partners on the back of each, facing the other way. Every hung partner goes back to back onto the
post, however many are stacked; see "Which sign of a pair moves" for how the stack is read.

A sign standing on a guardrail (any `ICsmPostPassesThrough` block) sets `downward`, the same
property the slab extension uses, and draws its post one block further down to the ground. Only
the slab case also extends the sign's bounding box; see `GUARDRAIL_SYSTEM.md`.

## The In-Street Pedestrian Sign

`signstatelawstopforpeds` (and its LED twin) is the R1-6 paddle: a 12 x 36 face on a flexible
base standing in the roadway at a crosswalk, not a plate on a post. It has its own model,
`trafficsigns/in_street_sign` -- an 8 x 24 face at the other signs' scale, painted on both
sides, on a low base -- and its own block class, `BlockInStreetSign`. That subclass of
`BlockTrafficSign` is `ICsmRoadSurfaceAware`: because the paddle stands on the road rather
than on a post, it settles onto a partial-height surface below it (a road that climbs, a slab,
a snow layer) exactly as the work-zone devices do, applying the same offset to its render
offset, its selection box and its collision box (see `WORK_ZONE_ACCESSORIES.md`, "Settling
onto the road below"). The shift and downward variants exist on it, since every traffic sign
carries those properties, but its blockstate maps them all to the same model: there is no
post to set back or extend.

It is the one place the "every shift entry must name a model that actually differs" rule above
is deliberately broken, and it is worth saying why rather than leaving it to be found again.
Setback exists to get a plate out from under a signal mast arm or into line with a span wire,
neither of which an object bolted to the pavement ever meets; and back-to-back exists so two
signs can share one post, where this one has no post, already carries its legend on both faces,
and would have its base dragged out of the block a player put it in. So both entries are empty
on purpose.

The four 11th Edition in-street signs, R1-6 / R1-6a (`signinstreetpedyield`,
`signinstreetpedstop`) and the school R1-6b / R1-6c (`signinstreetschoolyield`,
`signinstreetschoolstop`), are the same block: `gen_gap_signs.py` registers every `paddle`
shape as a `BlockInStreetSign`, and `SignShiftModelTest` lists them beside this one.

Its face is written at 256 px: a 1:3 face squished into a square texture has only 5 px per
plate unit down its long side at 128, and it blurred a few blocks away.

## Signs Bigger Than Their Block

`danger_low_clearance_sign` (3 x 2 blocks), `cars_only_banner_sign` (5 x 1) and
`truckers_use_expressways_sign` (5 x 3) are panels several blocks across, made from the user's
own artwork. Each is still one ordinary `BlockTrafficSign` in one block: the plate overhangs the
neighbouring blocks, centred on the block it was placed in both across and up and down, so a
3 x 2 panel reaches one block either side and half a block above and below.

The plate cannot be a JSON element model like the others. An element may reach no further than
-16..32 on any axis, and past that the whole model silently fails to load, so the widest JSON
plate is 48 units. These are Forge OBJ models instead, which have no such limit, generated by
`dev-env-utils/scripts/gen_large_custom_signs.py` from one catalogue line per sign (size in
blocks, texture size). A block model transform `scale` on a small JSON plate would also have
reached, but it scales the setback and back-to-back depths along with the plate, so those models
would have had to be authored at a fraction of their real offsets.

Everything else is the ordinary sign, on the JSON plates' own offsets: the plate is half a unit
thick on the same 1 x 3 post, the setback model moves it back 12.5 units onto a post reaching the
back of the block, and the back-to-back model moves it 28.49 units back, into the partner's
block, with no post of its own -- a hundredth of a unit in front of the back of the partner's
post, where the JSON plates put their own art sliver, so neither face z-fights the other. The
front face wears the art and the back and edges wear `absolutely_nothing_sign`, so transparent
corners in the art are see-through rather than grey. The source art is not in the repository; the
script's `--art` option rebuilds the textures from it, and `--check` covers the models and
blockstates.

What the overhang does not bring with it: the selection and collision boxes are the ordinary
sign's, inside the placed block, so the plate is only clicked and only stops a player there; and
the overhanging part is drawn with the placed block's render section, so it can vanish at the
very edge of the screen when that section is culled.

### A back-to-back pair, and why only one plate may move

Moving a plate nearly two blocks back is only right while exactly ONE sign of a pair does it. The
first pair of these panels hung in mid air showed what happens otherwise: neither had support
below it, so both took the shift, both plates moved 28.49 units back, and they swapped places --
each ended up behind the other, arts pointing at each other, blank backs to the world, a block
and a half apart. The panels made it obvious, but the geometry is every sign family's.

The answer is not a second convention for the big panels. `AbstractBlockSign.getShouldBackToBack`
picks one sign of the pair, so a pair with no support under either still moves one plate and
leaves the other where it is, and the assembly comes out the way a posted pair always did: the
unshifted panel's plate, its post, then the shifted panel's plate bolted to the back of that same
post, each art facing out. Keep the panels on 28.49 for that reason -- an offset of their own
would look tidy on a hanging pair and break every pairing with a sign of another family.

### Why the art is letterboxed, not squished

Every one-block sign squishes its face into a square texture and lets the plate stretch it back
out, and at those aspects it does no harm. On these panels it did: the first version squished a
5:1 banner into a 512 px square, so the legend had 512 texels over 16 units down the plate and
512 over 80 across it, a fivefold difference. OpenGL picks the mip level from the axis with more
texels per screen pixel, so a few blocks away the whole face was drawn from the level the tall
axis wanted, and the long axis -- where the lettering is -- got a fifth of the detail it needed
and turned to mush.

So the art keeps the plate's aspect. `--art` resamples it once to the plate's proportions (the
2.06:1 DANGER art is fitted to its 3 x 2 plate here, not by the UVs), at a whole number of pixels
per block on both axes, and centres it in the square texture; the front face's UVs pick out just
that rectangle, brought in half a texel. Texel density is then the same both ways, and the
texture size follows the rule every sign face does ([Texture resolution](#texture-resolution),
at least 85.3 texels a block): 512 px for all three, which is 96 texels a block on the 5-wide
panels and 149 on DANGER. The 5-wide panels were 1024 until 2026-09; the originals are not in the
repository, so `--from-existing` halved the committed textures, which is why their catalogue
entries carry a padding of 16 rather than 32: the layout halves exactly and every art pixel stays
where the UVs expect it. The rest of the square is not left
transparent. The art's edge pixels are repeated outward to fill it, alpha included, so the lower
mip levels average the plate's rim with more of itself rather than with transparency or a
neighbouring atlas sprite, while an edge the art itself leaves transparent (the TRUCKERS panel's
rounded corners) stays transparent. Squishing the art to fill the square again would look like
a tidy simplification and would bring the blur straight back.

## The Dynamic Route Marker Sign

`dynamic_route_marker_sign` is the route marker a route is posted under: an Interstate, US,
county, state, provincial or bicycle route marker with the route number typed in rather than
baked into the texture. All 69 markers the
[dynamic guide sign](DYNAMIC_GUIDE_SIGN_SYSTEM.md) offers are available on it, and it is the
same artwork -- the block's textures are cut from that system's `sign_atlas.png` by
`dev-env-utils/scripts/gen_route_markers.py`, so a route drawn on a guide sign and the same
route on a post cannot drift apart.

The 68th is the **bicycle route marker** (MUTCD M1-8), which the atlas did not have. Every
other marker came from a public-domain SVG on Commons; this one is taken from the book's own
drawing by `gen_bike_route_shield.py`, which paints out its sample "13" with the oval's green
-- the renderer sets the number -- squares it for the cell, stamps that cell into the
committed atlas, and measures the four placement values the enum carries off the numerals it
removed. It is not one of `measure_shield_legends.py`'s markers; that script covers the state,
DC and province ones.

The 69th is the **U.S. Bicycle Route marker** (MUTCD M1-9), built by the same script. It has no
2024 drawing, and the 2004 book's is the superseded black design, so it is cut from the 11th
Edition's own vector figure (Figure 9D-1, sheet 3): US and the bicycle in a white shield, the
number in green on a white panel below. The script measures the placement off the figure's
sample "23" and paints it out with the panel's white.

It is an **ordinary `AbstractBlockSign`**, which is the whole point of building it this way: it
takes the eight facings, the extension post onto a slab or through a guardrail, the setback in
front of a signal arm or under a span wire, the back-to-back pairing that puts two faces on one
post, and every sign pole, mount and back already in the catalogue, with no code of its own for
any of it.

| Piece | Where |
|---|---|
| `BlockDynamicRouteMarkerSign` | the block; GUI id 28, `SHIELD` property |
| `TileEntityDynamicRouteMarkerSign` | two values: the marker (`sh`) and the route number (`rt`) |
| `TileEntityDynamicRouteMarkerSignRenderer` | draws the route number, and nothing else |
| `DynamicRouteMarkerSignGui` / `RouteMarkerConfigPacket` | the editor and its one packet |
| `gen_route_markers.py` | the faces and gray backs (one texture per distinct image), three models, the blockstate |

### The marker is a block property, not something the renderer draws

`SHIELD` is a `PropertyEnum<GuideSignShieldType>` filled in by `getActualState` from the tile
entity, exactly as `DOWNWARD` and `SHIFT` are filled in from the neighbours. The blockstate then
carries a `shield` variant per marker that overrides texture slots `1` and `2`, so the marker's
face is baked into the chunk mesh like every other sign's and the renderer is left with two or
three glyphs. Sixty-eight markers times eight facings, two extension states and three shifts is
3,264 variants -- the cost of about sixty-eight ordinary signs, for one block that replaces all
of them.

Two consequences worth knowing:

- **Changing the marker has to rebuild the section.** A tile entity packet on its own does not
  invalidate the chunk mesh, and the face is in the mesh. The tile entity's setters go through
  the `markDirtySync` overload that notifies a block update as well, and `onDataPacket` marks
  the range for render update on the client for the case where only the entity packet arrives.
- **Renaming a `GuideSignShieldType` constant renames its variant.** `getName()` is the
  constant's own name in lower case and the generator writes the blockstate's keys from the same
  enum, so the two move together -- but a rename still needs `gen_route_markers.py` re-run and
  the regenerated blockstate committed, and it orphans any marker saved under the old ordinal.

### The plate is the yield sign's, and the legend is drawn over it

The atlas cells are already cut to each marker's outline, so the model is the silhouette kind: a
double-sided plate one block square with the face on slot `1` and a gray back on slot `2`, over
the standard five-bar sign post. There is no metal box behind it, because a route marker is cut
to its outline and a rectangular plate would show bare metal in the corners a shield leaves
empty. The three shift models follow the one convention -- as authored, `+12.5`, and `+28.5`
with the post dropped -- so `SignShiftModelTest` holds it like any other sign's.

**The legend has to be shaded by hand.** Minecraft bakes a diffuse multiplier into a block face's
vertex colours when the chunk is meshed -- 0.8 for a face looking along z, 0.6 along x -- and a
tile entity renderer gets none of it. A route number drawn at its own colour therefore came out
brighter than the shield it sits on, worst on an east or west facing where the plate is at 0.6
and the legend was at 1.0. The renderer multiplies the legend's colour by the plate's shade first.
A diagonal facing leaves the plate's quad normal halfway between two sides and Minecraft resolves
that tie toward north or south, so only a due east or west marker takes the darker one. Measured
in game: white reads 200 on a south-facing marker and 150 on an east-facing one, matching the
shield's own white in both.

The renderer turns by `DirectionEight.getRotationDegrees()` (the angle the blockstate turns the
model by) **plus a half turn**, which puts the reader in front of the plate with +X to their
right: the un-mirrored pixel space `GuideSignFontRenderer` draws in. In that frame a marker's
`routeTextCenterX`, measured from its left edge as it is read, is simply `16 * fraction`, and
the plate's own depth mirrors with it -- a face the model puts at `z` sits at `16 - z`, which is
where the renderer's three shift depths come from. The number is set at the cap height the
marker asks for and shrunk if it would run outside the part of the face the marker leaves free,
which is what fits a three-digit route into a shield drawn around a two-digit one.

### The auxiliaries

A marker is posted with plaques above and below it, and those are ordinary signs, not part of
this block. The mod's coverage was audited against the M-series pages of the book's Guide
chapter, which is the authoritative list.

Already present: `signjct` (M2-1), the four cardinals (M3-1..4), `signalternate` and `signalt`
(M4-1, M4-1a), `signbusiness` (M4-2), `signbypass` (M4-3), `signtruckhalf` (M4-4), `signto`
(M4-5), `signend` (M4-6), `signtemporary` (M4-7) and the BEGIN/END plaques.

Added: the whole **directional arrow auxiliary** family, which the mod had none of.

| Signs | What |
|---|---|
| `signroutearrow{right,left,diagonalright,diagonalleft,ahead,leftright}` | M6-1 to M6-4 and the mirrors |
| `signrouteadvanceturn{left,right,diagonalleft,diagonalright}` | M5-1, M5-2 and the mirrors |
| `signroutearrow{diagonaltwoway,aheadorright,aheadorleft,aheadordiagonalright,aheadordiagonalleft}` | M6-5 to M6-7 and the mirrors |
| `signroutearrow{aheadandright,aheadandleft,splitleftright}` | M6-8 (21 x 21) and M6-9 (21 x 13) |
| `signjctinterstate`, `signtointerstate`, `signtempplaque` | the blue JCT and TO, and TEMP |
| `sign{begin,end,to}bikeroute` | M4-11 to M4-13, white on green |
| `signbikeroute{right,ahead,diagonaltwoway,diagonalright,leftright,aheadorright,aheadordiagonalright}` | M7-1 to M7-7, the bicycle facility arrows |
| `signbikeroute` | D11-1, the green panel with the bicycle over BIKE ROUTE |

The two **street name blades** (`signpoststreetnamesignmount1` and `...2`) are road signs
too, and stack on the same posts, but everything they draw belongs to the
[dynamic street sign](DYNAMIC_STREET_SIGN_SYSTEM.md) -- see its "post-top blades" section.

**The white arrows the mod already had are not these.** `signleftahead` / `signrightahead`
are the two-headed curved through-or-turn arrows and `signaheadonly` is an up arrow with ONLY:
lane-use signs, not route marker auxiliaries. Its other arrows are the yellow W1-6 / W1-7
warnings and the brown recreational ones. Reading the mod's catalogue by display name put the
M5 arrows in the "already present" column once; they were not there.

**Two deliberate departures.** M2-2 is absent: it is a 60 x 48 composed panel carrying real
route shields, which is what the [dynamic guide sign](DYNAMIC_GUIDE_SIGN_SYSTEM.md) builds, so
a fixed copy of one would be the wrong tool. And the green BEGIN / END / TO are set in the
FHWA series rather than lifted from the book, because the book's are 24 x 6 -- four times as
wide as they are tall -- and no plate in the mod is that shape; squeezing the drawing onto the
2:1 plaque stretched the legend.

## Mile Markers and Post Markers

Issue #237: the reference location signs (MUTCD 2H.05) with their number set in world, the
object markers, and post-mounted delineators. Everything -- textures, models, blockstates, lang,
and the Java table the mile markers are laid out from -- is written by
`dev-env-utils/scripts/gen_road_markers.py` (`--check`, `--fragments`, `--apply` for the lang
lines, `--sheet` for a contact sheet of every face).

### The mile markers

| Block | Plate | What it carries |
|---|---|---|
| `mile_marker_sign_1`, `_2`, `_3` | D10-1, D10-2, D10-3 (10 x 18, 27, 36 in) | MILE over 1, 2 or 3 stacked numerals |
| `mile_marker_sign_1_intermediate`, `_2_`, `_3_` | D10-1a, D10-2a, D10-3a (10 x 27, 36, 48 in) | the same, and a tenth panel (".2") under a divider |
| `mile_marker_sign_enhanced` | D10-4 (18 x 54 in) | direction, route shield and route number, MILE, the number |
| `mile_marker_sign_enhanced_intermediate` | D10-5 (18 x 60 in) | the same with its tenth panel |

Each is an ordinary `AbstractBlockSign` (`BlockMileMarkerSign`, one class constructed per plate
from `MileMarkerLayout`): eight facings, the extension post, setback, back-to-back, every post and
mount. Its three shift models follow the one convention and are held by `SignShiftModelTest`,
`SignFaceDepthTest` and `SignTextureSizeTest` like any sign's. The plates are drawn at the
catalogue's 1.5 in a unit, centred on the block's middle, and a plate shorter than the post
reaches the post's top. A taller plate would reach below its block and bury its number on bare
ground, and one 36 or 40 units tall cannot be drawn from y 0 inside an element's -16 to 32, so
the blockstate lifts the whole model instead: each `facing` variant's transform carries a y
translation (`MileMarkerLayout.getLift()`, 1 to 12 units, none on the D10-1) that stands the
plate's bottom edge on the block's floor. The post is drawn that much below 0 so it still meets
the ground, the `downward` extension's own translation takes the lift off again (Forge composes
the variant's transform with a submodel's), and `MileMarkerBakedModel.transformation` builds
the same translation for the legend, so the two agree on every facing and shift.

**The number is not a block property.** A number is a thousand values; as a property it would
multiply the states by a thousand. `TileEntityMileMarkerSign` holds the settings (mile, tenth,
shield, route, direction; short NBT keys), and `BlockMileMarkerSign.getExtendedState` hands a
clamped `MileMarkerLegend` to the model as the unlisted `LEGEND` property, which adds no states.
`MileMarkerBakedModel` wraps every baked variant of the blockstate (put in place by
`MileMarkerModels` at `ModelBakeEvent`, keyed on the registry name, no state mapper) and appends
the legend as quads: `MileMarkerFaces` lays out one rectangle per glyph, and each is baked by the
vanilla `FaceBakery` under the same `TRSRTransformation` the blockstate's `facing` variant builds,
so the eight facings, the 45-degree ones included, cannot disagree with the plate. Quads are
cached by (legend, facing, shift). There is **no tile entity renderer and no per-frame cost**:
the legend is in the chunk mesh, and a change rebuilds the section (the setter's
`markDirtySync(..., state, true)`, and `onDataPacket` for a client told only by the entity
packet). States added: 48 a plate (8 facings x downward x shift), 384 in all.

Depth: the legend is 0.2 units in front of the plate's art and a route number 0.2 in front of its
shield. It is in the same pass as the plate, so anything nearer z-fights at a distance -- 0.2 is
`SignFaceDepthTest`'s own threshold.

**The glyph sheet**, `trafficsigns/mile_marker_glyphs` (256 px), holds the mile numerals and point
in FHWA Series D (the D10 drawings' series) from `shs_signs.series_font`, the guide sign font's
numerals cut from `textures/fonts/guide_sign_font.png` (so a route number on a D10-4's shield is
set exactly as the Dynamic Route Marker Sign and the guide sign set it, at the shield's own
`GuideSignShieldType` centre, cap and width fractions), and NORTH, SOUTH, EAST and WEST in Series
B. The blockstates name it on an unused texture key, so it is on the atlas and every asset tool
sees it, and `MileMarkerModels` registers it at texture stitch as well. A route number takes its
shield's colour as vertex colour, which both lighting pipelines shade like the shield under it.
The shields themselves are the route marker sign's faces, read off that sign's baked models so the
texture sharing stays `gen_route_markers.py`'s business. Route numbers are digits only, three at
most: the sheet holds nothing else.

**The plate face is cut into cells.** A 10 x 48 in plate squished into one square texture has five
times the texels across as down, and Minecraft picks the mip level from the denser axis, so MILE
blurred a few blocks out. Each face is cut into 2 to 4 cells of roughly its width square (at
catalogue cut points that never run through MILE or the divider), each drawn into a quarter of the
texture and painted on its own face. The texture is then the size `sign_texture_size` gives the
plate. The panel, border and corner radius are drawn from the book's dimensions (Guide chapter pp.
3-80 to 3-83; the 10 in plates' 0.4 in border and 1.15 in radius measured off the D10-1 drawing)
with MILE set in Series B (C on the 18 in plates) through `shs_signs.set_legend_line`: the book's
own panels could not be used whole, because it draws the intermediate plates as two panels split
at the divider and the D10-4's shield in paths.

**Setting it.** A click opens `MileMarkerSignGui` (GUI id 37): the mile, the tenth, and on an
enhanced plate the direction (click / shift-click), the shield (with jump buttons, as the route
marker's editor) and the route number. Every change is sent at once (`MileMarkerConfigPacket`) and
clamped on the server to the plate: 0-9, 10-99 or 100-999 on the stacked plates, 0-999 on the
enhanced ones. A screen rather than click-to-count because a marker is set once to three digits.

### The object markers and delineators

Ground devices, not signs on the sign posts: each stands on its own green steel U-channel post (or
is a flexible post), and is a `BlockWorkZoneDeviceDiagonal`, so it takes all eight facings and
settles onto a sloped or partial-height road like the work zone devices
(`WORK_ZONE_ACCESSORIES.md`). Drawn at 2 in a unit with the posts shortened, so an OM3 still fits
under the 32-unit element limit.

| Blocks | Tab | Face |
|---|---|---|
| `object_marker_om1_1`, `_om1_2`, `_om1_3` | Road Signs, end of the warning group | OM1-1 to OM1-3 |
| `object_marker_om2_1v`, `_2v`, `_1h`, `_2h` | the same | OM2-1V/H, OM2-2V/H |
| `object_marker_om3_l`, `_c`, `_r` | the same | OM3-L (OM3-R mirrored), OM3-C, OM3-R |
| `end_of_road_marker_om4_1`, `_2`, `_3` | the same | OM4-1 to OM4-3 |
| `delineator_uchannel_{white,yellow,red}`, `_{white,yellow}_double` | Streetscape, after the delineators | a reflector plate, or two |
| `delineator_flexible_{white,yellow,red}` | the same | a band of sheeting on a flat post |

The object marker faces are the book's drawings (Markers chapter pp. 11-1 to 11-4) through
`shs_signs.book_sign`, recoloured onto `MOD_COLOURS`; OM1-1 and OM4-1, which the book draws as
outlines on the page's white, are filled with their colour. Each plate is a silhouette like the
yield family's -- the face on its north side, a gray back cut to the same outline on its south --
in cells as above where it is tall or wide. States added: 8 a device, 168 in all.

What already existed and was not duplicated: the white and yellow plastic `delineator_post`s, the
zebra delineator and the tubular flexible delineators (`bollard_flexible_*`). The mod had no
object markers or mile markers before.

## Road Signs in Other Modules: the Bus Stop

Transit's bus stop flags (`bus_stop_flag_<agency>`), arrival display and timetable and route map
cases are road signs that live in the Transit module, which requires Roads for exactly this: each
is a `BlockTrafficSign` (the flag and the display subclasses of it, with a tile entity each) on the
standard sign post, with its own three shift models, so a stop stands on these sign posts, stacks
with them, sets back beside a signal arm, hangs from a span and pairs back to back like any sign
here. Their models are `csm:transit/stops/sign_*`, which `SignShiftModelTest` and
`SignFaceDepthTest` check alongside `csm:trafficsigns/`. Two details differ, deliberately: the
back-to-back models sit at 28.3 rather than 28.5, so the face clears the partner's post end by the
depth test's 0.2 with no art sliver, and the post's end caps paint one texel so the generator's
depth pass leaves them level. See [TRANSIT_SYSTEM.md](TRANSIT_SYSTEM.md), "Bus stops".

## LED-Enhanced Flashing Signs

`signpoststopsignflashingled`, `signpoststopsignflashingleddense`, `signwrongwayflashingled`,
`signdonotenterflashingled`, `signpedestrianflashingled`, the two
`signarrowplaquefloyellowdown{left,right}flashingled` plaques, `signschoolcrossingflashingled`,
`signstatelawstopforpedsflashingled` and `signyieldheretopedsflashingled` are the solar LED-enhanced signs
(MUTCD 2A.07): the plain sign with a ring of LEDs on its face along the border, blinking once a
second -- red on the regulatory signs, amber on the pedestrian warning diamond and its W16-7P
arrow plaques, as on the real units. They are ordinary `BlockTrafficSign` blocks with no control
-- the real units run whenever they are installed.

Nothing about them is geometry. The LEDs are composited into the sign's own face texture as a
two-frame strip (dark, lit) and the `.mcmeta` gives the lit frame 2 ticks of a 20-tick cycle:
one 100 ms blink per second. Putting the clock in the texture rather than in a tile entity is
the same choice the RRFB makes, and for the same reason -- Minecraft advances every sprite
animation off the global tick counter, so every LED sign in the world blinks in step, as a bank
of them on one solar controller does. The blockstate is the plain sign's with the texture paths
swapped, so shift, downward and stacking all carry over untouched.

Each strip has an OptiFine emissive companion (`<name>_e.png`, declared by suffix in Core's
`assets/minecraft/optifine/emissive.properties`) animated on the same timing: an empty frame
while dark, the lit LEDs and their bloom alone while lit. That frame draws at full
brightness, so the blink reads as light at night: OptiFine draws it, and without OptiFine Core's
`CsmEmissiveOverlay` does (the strips are listed in `emissive/csm_roads.txt`;
`PERFORMANCE_AND_SECURITY.md` (Emissive companions without OptiFine)). OptiFine does not run in the
deobfuscated dev client, but
the overlay does, so the dev client shows the glow.

All of it -- textures, `.mcmeta`, companions, blockstates -- comes from
`dev-env-utils/scripts/gen_led_signs.py`, which reads the LED positions off each base texture's
own outline (the octagon's vertices are where its edge meets the texture edge; a rectangle's
panel is its opaque bounds; the diamond's points are where it meets each texture edge, its
edges inset by the diamond's own apothem) rather than hard-coding them, and pre-stretches the WRONG WAY dots
by the wide plate's 22:16 aspect so they come out round in the world. The lang lines and tab
registrations it prints are added by hand next to the plain sign's own. The strip is drawn at
its base face's size, which is the size its plate is given ([Texture resolution](#texture-resolution);
a base still above it is reduced first), so re-run the script whenever a base face changes:
`--check` fails if a strip, companion, `.mcmeta` or blockstate no longer matches its base.

## The 11th Edition MUTCD Signs

The 11th Edition of the MUTCD (2023) added signs and redesigned some the mod already had. The
missing ones were added from the 2024 Standard Highway Signs drawings and built by
`gen_gap_signs.py`, 195 in all: 194 rows in `dev-env-utils/scripts/mutcd11_signs.py`, plus I1-1,
which `gen_gap_signs.py` lists itself because it comes from the 2004 book:

- **School (Part 7):** W17-1 SPEED HUMP, S5-1 school speed limit WHEN FLASHING, the S4-1P to
  S4-6P plaques, S4-5 / S4-5a reduced school speed ahead, S5-3 END SCHOOL SPEED LIMIT, and the
  R1-6 / R1-6a / R1-6b / R1-6c in-street crossing signs.
- **Pedestrian and bicycle (Part 9):** R3-5hP BIKE LANE, the R3-8xa/xb/xc lane control signs
  with a bike lane, W9-5 / W9-5a, R9-23 to R9-23c, W16-21P, R10-12b, R10-22, W11-15 / W11-15a /
  W11-15P, R4-19, W16-20P, R5-1b, R9-3cP, R9-7, R9-8, R9-12, W20-5b, the R10-40 / R10-41 BICYCLE
  SIGNAL series, D4-3, D4-4 / D4-4a, D11-1bP, D11-1c, D11-20 and D11-20aL; and the trail and
  path signs: the R1-6d / R1-6e in-street trail crossing signs (`BlockInStreetSign`, like the
  other paddles), R1-9d / R1-9e overhead trail crossing signs, R9-21 USE SHOULDER ONLY, R9-22
  BICYCLES MUST EXIT, the bicycle turn signs R9-24 / R9-24a (ALL TURNS), R9-25 / R9-25a /
  R9-25b (U AND LEFT TURNS), R9-26 / R9-26a / R9-26b (U TURN) and R9-27 / R9-27a / R9-27b
  (LEFT TURN), with an oblique, a horizontal and a through arrow as the book draws them, and
  W8-10 bicycle surface condition with its W8-10P SLIPPERY WHEN WET plaque.
- **Regulatory, warning, work zone and guide:** the R3-8 / R3-8a / R3-8b lane control signs,
  parking (R7-1, R7-2, R7-2a, R7-9a NO PARKING BIKE LANE (symbol, beside the mod's R7-9),
  R7-10 BACK-IN PARKING ONLY, R7-20, R7-21, R7-21aP, R7-22, R7-107a / R7-107b, the R7-111 to R7-113bP
  electric vehicle signs, R7-202P, R7-203), the R2-5P / R2-6P plaques and R2-10 / R2-11 / R2-12,
  turn and lane signs (R3-1e/f/g, R3-5bP/dP/fP, R3-6a/b, R3-19/a/b, R3-20, R3-27, R4-9),
  R5-2aP, R5-2b, R5-10c, R5-11, R5-12, R6-5P, R6-6, R6-7, R9-9, R9-10, R9-11, R9-13, R10-10, R10-18,
  R10-23, R10-31P, R11-3 / R11-3a, R14-1, R15-4a/b/c, R15-6 / R15-6a, R15-8, R16-15 / R16-15a,
  the W16 plaques (W16-1P IN ROAD, W16-1aP, W16-3P/3aP, W16-5P, W16-6P, W16-7P, W16-9P,
  W16-8P / W16-8aP, W16-10P/10aP, W16-13P, W16-15P), W4-5, W8-12, W8-18, W8-24, W8-26a, W11-9,
  W23-2a, the W20 / W21 work zone diamonds, G20-1, G20-5aP, the M4-8 detour set, M4-10, D3-2,
  D4-2 PARK & RIDE, and I1-1 SIGNALS SET FOR 25 M.P.H. (from the 2004 book: it is not among the
  2024 releases).

The W16-8P / W16-8aP / D3-2 street-name signs and the R7-21aP payment plaque carry the book's
example names and numbers; the R7-107b keeps its blank space for a transit agency's logo.

Left out on purpose: the push-button signs (R10-3 to R10-3i, R10-4, R10-4a, R10-24, R10-25,
R10-26), since the mod's push buttons carry their own sign faces.

Not fixed faces, by design:

- **The bicycle destination guide signs** (D1-1b / D1-1c, D1-2b / D1-2c, D1-3b / D1-3c, D2-1a,
  D2-2a, D2-3a) carry the player's own destinations, arrows and distances, so they are
  templates of the [dynamic guide sign](DYNAMIC_GUIDE_SIGN_SYSTEM.md#bicycle-destination-signs),
  with the bicycle as a legend symbol cut from the 2024 D2-1a drawing.
- **M1-8**, the State or Local Bicycle Route marker, carries a route number: it is the
  `BIKE_ROUTE` marker of the Dynamic Route Marker Sign (below), drawn from the 2004 book's
  M1-8, whose design the 11th Edition keeps.
- **M1-9**, the U.S. Bicycle Route marker, also carries a route number: it is the
  `US_BIKE_ROUTE` marker of the Dynamic Route Marker Sign. Neither M1-8 nor M1-9 is in the 2024
  Standard Highway Signs releases, and the 2004 book's M1-9 is the superseded black design
  (number over the bicycle), so this one is cut from the 11th Edition's Figure 9D-1 (Section
  9D.07): green, with US and the bicycle in the shield and the number below.

### A redesigned sign is added beside the old one

Where the 11th Edition changed a sign the mod already had, the old block stays exactly as it
was (its registry id, face and name) and the compliant version is a new block beside it, so a
world built with the old one does not change under its builder. Pairs so far:

| Kept as it was | 11th Edition version beside it |
|---|---|
| Speed Bump Sign (`signspeedhump`) | Speed Hump Sign, W17-1 (`signspeedhumpmutcd`) |
| Turn Off 2-Way Radio (`signturnoff2way`, old W22-2) | R22-2 ... AND CELL PHONE (`signturnoffradioandcellphone`) |
| Truck Speed 40 / Minimum Speed 40 (full signs) | the R2-2P / R2-4P plaques |
| Tow-Away Zone Sign | the R7-201P (symbol) and R7-201aP plaques |
| Bike Lane Sign (Plaque) (bicycle + LANE) | R3-5hP BIKE LANE word plaque (`signbikelaneplaquemutcd`) |
| Bike Lane Ends Sign | W9-5 Bicycle Lane Ends (`signbicyclelaneends`) |
| Bike Signal Sign | the R10-40 / R10-41 series |
| Pedestrians Prohibited Sign (`signpedestrianprohibit`, the 2004 R5-10c legend) | R5-10c NO PEDESTRIANS (`signnopedestrianstext`) |
| State Law Stop For Pedestrians In Crosswalk (`signstatelawstopforpeds`, the interim R1-6c: WITHIN CROSSWALK) | R1-6c ... IN CROSSWALK (`signinstreetschoolstop`) |

Signs the 11th Edition dropped with no replacement (Share the Road, the 4-WAY plaque, R6-4,
R12-3, R4-6, W13-5) are kept and not paired; where `gen_official_faces.py` captions the face
with a designation (W16-1, R12-3, R4-6, W13-5), the caption says it is gone. The designations
written beside a face there were also corrected where they were wrong (R5-10c, R9-3,
R9-4 / R9-4a, R3-5gP, R9-20).

Where the 11th Edition drawing has only one hand of an arrow, the other is made by mirroring
just the arrow's band of the face (`S24(..., flip_band=(top, bottom))`); the words are outlines
on those pages, so flipping the symbols alone, as the 2004 pages allow, is not possible.

## Where Sign Faces Come From

Almost every road sign's face texture is generated, not hand-painted. Two generators own them,
and both have a `--check` that fails when a texture no longer matches the script:

- `dev-env-utils/scripts/gen_official_faces.py` -- re-faces signs that already exist. It never
  touches registration, lang or blockstates: it reads the sign's blockstate for the plate model and
  the texture on slot `1` (often not named after the registry), measures the plate's aspect off the
  model's `#1` faces, and writes that one texture.
- `dev-env-utils/scripts/gen_gap_signs.py` -- signs added by the 2026-09 catalogue review and the
  11th Edition MUTCD signs (listed in `mutcd11_signs.py`); it also owns their blockstates, lang
  lines and tab registration (`--apply`).

### Preference order

1. **The official drawing.** `shs_signs.py` renders a sign straight off the FHWA Standard Highway
   Signs book (2004 chapter PDFs, public domain) or an interim per-sign ZIP, both fetched into the
   gitignored `_shs_cache/`. `recolour` maps the book's print colours onto `MOD_COLOURS`
   (`SHS_PALETTE`); a face stretches to fill its plate. Options on `SHS(...)`: `pick` (a page with
   several signs), `mirror` / `mirror_symbols` / `rotate_symbols` (left-hand and turned arrows),
   `replace=` (re-set a numeral or word: `('50', '35')`, pairs may carry a colour), `blank=True`
   (panel only, every legend dropped).

   For a sign the 11th Edition MUTCD (2023) added or redesigned, the drawing comes from the
   **2024 edition** of the book instead (`sign2024(code)`, by designation; `S24(...)` in
   `gen_gap_signs.py`). Its words are outlines rather than text, so neither `replace=` nor
   `mirror_symbols` works on a 2024 page: a sign is added at the numeral the book draws, and an
   arrow's other hand by mirroring only its band of the face (`flip_band`).
2. **A book panel with the mod's own legend.** `BOOK_LINES`, `TEXT_PANEL`, `TEXT_DIAMOND` (the W8-1
   diamond, lines fitted to its width band by band), `TWO_PANEL` (the W13-3 RAMP layout),
   `SHS_PANEL_COLOUR` (a book sign on another panel colour when its symbol shares the panel's
   yellow).
3. **A public-domain MUTCD SVG** in `dev-env-utils/scripts/artwork/` (`SVG_SIGN`, `_svg_ink`), for a
   symbol the 2004 book does not draw (a pictorial narrow bridge, from an SVG of the old W5-2a
   -- the 11th Edition gives W5-2a to NARROW UNDERPASS; California W82 streetcar, and the
   D9-11b EV charging pump of #315, which `gen_gap_signs.py` uses whole (`EV_SYMBOL`), as the
   white pump alone on its own panel with an arrow (`EV_ARROW`, the EV wayfinding arrows) and
   above an R7-style green EV CHARGING ONLY legend (`EV_ONLY`); its D9-11bP plaque is the interim
   drawing `d09_11bp`).
4. **Drawn from a photograph or the original texture**: `PANEL` / `PANEL_LINES` panels and the named
   drawers (`STATE_PROPERTY`, `BUS_LANE`, `FALLOUT_SHELTER`, `LA_NO_STOPPING`, `HV_DANGER`, ...),
   with book symbols lifted off their pages where one fits (`_ink_symbol`, `_book_stop`), or a
   glyph lifted off the sign's own original texture and sharpened (`_original_glyph`).
5. **Left as it was.** Branded or artwork signs (store price tags, agency logos, route shields,
   facility placards) keep their textures; several had only their background shifted onto
   `MOD_COLOURS` by a one-off recolour, so `--check` does not cover them.

### A face fills its plate

The plate model, not the texture, gives a sign its proportions: every plate's `#1` face maps the
whole square texture, so the drawn sign must run to the texture's edges and the plate must have
the sign's aspect. A narrow sign drawn in the middle of a square texture with transparent margins
looks right from the front only -- the plate's back and edges show the full plate around it, a
wide gray board behind a slim face. Two kept-artwork signs were drawn that way on the 16 x 21 tall
plate and now have plates of their own, the same height as the tall plate and with its post and
its `setback` / `back_to_back` twins:

| Model | Face | Signs |
|---|---|---|
| `metal_sign_tall_narrow` | 12.6 x 21 (0.6) | `ladotsignalsync` (an 18 x 30 in sign) |
| `metal_sign_tall_extra_narrow` | 10.5 x 21 (0.5) | `verizondig` |

The 11th Edition signs brought five more, cut from existing templates by
`dev-env-utils/scripts/gen_sign_plates.py` (each with its two shift twins, `--check` for drift):

| Model | Face | For |
|---|---|---|
| `metal_sign_tall_r7` | 14 x 21 (2:3) | the 12 x 18 regulatory signs: parking, R9-23, D4-4, R10-22 |
| `metal_sign_strip_third` | 16 x 5.33 (3:1) | S4-3P SCHOOL, D11-1bP BIKE ROUTE |
| `metal_sign_strip_quarter` | 16 x 4 (4:1) | the R2-5aP/bP/cP CITYWIDE / NEIGHBORHOOD / RESIDENTIAL plaques |
| `metal_sign_lane_wide` | 22 x 13.75 (1.6) | the three-lane advance lane control signs (R3-8a/b, R3-8xc) |
| `metal_sign_squat` | 16 x 13.7 (7:6) | R22-2 TURN OFF 2-WAY RADIO AND CELL PHONE |

Their textures were cropped to the drawn sign and stretched back out to the square (then 256 px,
so the stretch lost nothing; both are 128 now, by the texture resolution rule). Before giving a sign a new plate, measure the opaque bounds of its face
texture against the plate's `#1` face; a fill well under the full width or height is this fault.

### Texture resolution

A sign face is stored at **the smallest power of two that gives its plate at least 85.3 texels a
block**: 128 px on a plate up to 1.5 blocks, 256 up to 3, 512 up to 6. It is never stored below
128, and never larger than it is drawn. A texture drawn by several plates takes the largest; an
animation strip counts one frame; an OptiFine `_e` companion follows its base.

Why: every sign face is a sprite in the one block atlas, whose size is the next power of two that
holds every sprite, and the road signs are nearly half of CSM's share. At 256 px a one-block face
had 256 texels a block, which only shows within about six blocks on a 1080p screen, and the signs
at that size were what pushed the atlas from 8192 x 4096 to 8192 x 8192 -- twice the GPU memory
and twice the stitching at launch. At 85.3 texels a block a face matches the old one from about
nine blocks out, and nothing changes past that: the reduction uses the same average as the game's
own mip levels. What is lost is small print within a few blocks on the 1.5-block plates (the
permit parking fine print, "PER UIA FEDERAL LAW"). The 16 x 8 plaques and the 8 x 24 paddle are
one block across, so they are 128 like any one-block sign; the earlier choice to give them 256
was about their legend being small on the plate, not about density.

How it is enforced:

- **`dev-env-utils/scripts/sign_texture_size.py`** measures the plate and gives the size. It
  walks every model any blockstate draws: JSON element faces through their UV window and element
  rescale, OBJ polygons through their UV Jacobian, recording how many blocks one full width or
  height of the texture covers (the *span*); `size = pow2ceil(85.3 x span)`, with 2% tolerance
  so a 24-unit plate is 1.5 blocks. `fit(img, path)` brings an image to that size with the one
  filter: an area average in linear light (gamma 2.2, premultiplied alpha -- exactly the game's
  own mip level on an opaque area), then a light unsharp mask (0.6 px, 60%) on the opaque pixels
  only, since sharpening the colour under a cutout's soft edge pulls a dark rim into it.
- **Every generator** that writes a face calls `fit` before it saves or compares, so its
  `--check` holds the reduced output: `gen_official_faces.py`, `gen_gap_signs.py`,
  `gen_led_signs.py`, and the retired one-off scripts (`upscale_signs.py`, `clean_signs.py`,
  `render_ladot.py`, `render_steep_edge.py`, `render_tolled_bike.py`) if they are ever re-run.
  The generators still *draw* at 256 where they did (plaques, paddles, composed faces): the
  legend is set crisply and then reduced, which is what was reviewed.
- **`gen_route_markers.py`** keeps the faces at 128 (their 64 px atlas cell magnified with
  `GL_NEAREST` turns visibly blocky up close) and stores the gray backs at their 64 px source.
  Shields with pixel-identical faces or backs share one texture.
- **`gen_large_custom_signs.py`** sizes its panels to the rule in its catalogue.
- **`cap_sign_textures.py --check`** fails on any sign texture above its size and names the fix;
  `--apply` reduces the ones no generator writes (hand-made faces). **`SignTextureSizeTest`**
  (Roads tests) holds the same rule in the build, with its own port of the measurement.

For a new sign: draw the face at any power-of-two size at or above the rule's and let `fit`
bring it down, or draw it at 128 if its plate is 1.5 blocks or less. A pixel-identical copy of
an existing face is not a new texture: point the blockstate at the existing one. And watch the
atlas: `atlas_budget.py` reports how full it is (see "Memory" in `PERFORMANCE_AND_SECURITY.md`).

### A plate needs its own shift twins

The same aspect rule binds the `shift` variants. A sign's blockstate swaps the whole model for
`setback` and `backtoback`, so those models have to carry the *same* plate as the default one --
only moved back in Z, by 12.5 for the setback and to the neighbouring cell at 28.5 for the
back-to-back, which drops the post and paints the face on a 0.01-thick decal in front of a blank
plate. Borrowing another family's twin silently changes the plate size, and because the `#1` face
maps the whole texture either way, the art squashes to whatever plate it lands on: the four
ultra-tall signs pointed at the 16 x 21 tall twins and shrank to half their height the moment
they were set back.

| Plate | Default | Setback | Back to back |
|---|---|---|---|
| 16 x 40 | `metal_sign_ultratall` | `metal_signpostback_ultratall_sign_setback` | `..._back_to_back` |
| 20 x 40 | `metal_sign_ultratall_wide` | `metal_signpostback_ultratall_wide_sign_setback` | `..._back_to_back` |

So a new plate is three models, not one. The check is mechanical: for each blockstate with a
`shift` variant, the `#1` element of the shift model must span the same width and height as the
`#1` element of the default model.

### Lettering

Every legend a generator *sets* uses the real FHWA Standard Alphabets, Series B, C, D, E, E(M) and
F, extracted at run time from the book's `Alphabets.pdf` into `_shs_cache/series/`. They are never
committed. `shs_signs.set_legend_line` picks the widest allowed series that fits the line at its cap
height, with the fonts' own letter spacing (it matches the book's glyph placement to within 0.3%) and
the book's measured word space: 0.49 cap height for B/C/D, 0.69 for E and wider. The book chooses the
series per line, not per sign -- long lines drop to B or C -- so drawers pass a tuple of acceptable
series per line. No alphabet has an apostrophe; the series' own comma is drawn raised. Squeezing one
wide font sideways to fit a line is exactly what not to do: it thins the verticals and leaves the
horizontals heavy.

The mod's shipped `highway_gothic_wide.ttf` is Series E width; it remains the fallback for a
character no alphabet has.

### Matching the sign being replaced

`dev-env-utils/scripts/detect_legend_series.py <registry> "LINE|LINE"` reads a sign's first version
from git and measures each legend line's centre, cap height and nearest series. `PANEL(layout=...)`,
`PANEL_LINES` and `BOOK_LINES` take those measurements, so a remake keeps the layout the sign had.
Check its output by eye on small 128 px originals: a blurry thin line measures a series too wide.

### Reviewing a change

`gen_official_faces.py --only a,b --sheet out.png` writes a before/after contact sheet without
touching the tree; every batch of face changes has been reviewed on one before being written.
