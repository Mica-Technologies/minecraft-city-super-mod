# Wall Materials

What a building is faced in: concrete block, brick, stucco, siding, metal and panel cladding, and
stone veneer, and the screen blocks a wall is pierced with. 115 blocks in **CSM: Building Materials** (counted as the tab shows them, without
the double slabs), all shipped by `csm_building`, every one of
them drawn by a generator from a catalogue.

Where `FRAMING_SYSTEM.md` is about the structure before anything closes it in, this is the skin that
closes it. Until this family existed every material in the tab was coloured metal, and there was no
way to face a building in anything.

## What it is in game

| Material | Sets | Trim blocks | Generator |
|---|---|---|---|
| Concrete block | standard, split face, ground face, glazed | | `gen_cmu.py` |
| Brick | red, brown, buff, grey | soldier course, header course, weep holes (each colour) | `gen_masonry.py` |
| Stucco | smooth, sand float, knockdown | | `gen_stucco.py` |
| Siding | fiber cement lap, board and batten, cedar shingle, vinyl | | `gen_siding.py` |
| Cladding | corrugated steel, standing seam, insulated panel, composite panel | | `gen_cladding.py` |
| Stone veneer | ashlar, fieldstone, cast stone | | `gen_stone.py` |
| Screen blocks | breeze block (circle, quatrefoil, diamond, squares; white, grey, sand), slatted timber screen (teak, oak, walnut) | | `gen_screen_blocks.py` |

Every set is a block, stairs, slab and fence (`AbstractBlockSetBasic`: five registry names with the
double slab), registered in the order above after the coloured metal sets. **Each material comes in
one colour or finish per profile, on purpose**: the list was cut from eight brick colours to four,
and siding and cladding were given the colour each profile is most often seen in. A colour is cheap
to add later (see below); a creative tab full of near-identical swatches is not cheap to take back.

## Files

| File | Holds |
|---|---|
| `dev-env-utils/scripts/gen_cmu.py` | The CMU sets, and the set blockstates and models every other generator here reuses |
| `dev-env-utils/scripts/gen_masonry.py` | Brick and its trims |
| `dev-env-utils/scripts/gen_stucco.py`, `gen_siding.py`, `gen_cladding.py`, `gen_stone.py` | One material each |
| `modules/building/.../buildingmaterials/BlockSet<Material><Name>.java` | One class per set, named by `gen_cmu.class_name` |
| `…/BlockBrickTrim.java` | Every brick trim block: one class, constructed with its registry name |
| `…/tabs/CsmTabBuildingMaterials.java` | Registration order, which is creative order |
| `src/main/java/…/materials/CsmFabricatorCosts.java` | `buildingMaterialCost`, the pricing described below |

Every generator has the same three modes: no flag writes, `--check` writes nothing and fails on
drift, and `--fragments` prints the lang lines and tab registrations to paste. **Never hand-edit a
file a generator writes**; change its catalogue and re-run it.

## One set shape, six generators

A set's blockstates and models are the same whatever is drawn on it, so they live once, in
`gen_cmu.blockstates` and `gen_cmu.models`. Both take `tex_ref`, the texture path pattern, and
`top_suffix`, the suffix of the top texture. Stucco passes an empty suffix: a coat of plaster looks
the same from every face, so its top points at its side texture rather than shipping a copy.

The shared code is what keeps a slab, a stair and a fence of any material behaving the same, and
it means a fix to the set shape lands on all of them at once. Changing it changes every
material's output, and each generator's `--check` says so.

## Scale and tiling

**The texture size follows from the bond.** A running bond only tiles if a unit's length divides
the texture, so on a power-of-two texture a unit is two or four to one, joint included. At 16 px
the only fit for a masonry unit is 8 × 4, which is exactly the CMU's coursing, so a brick drawn at
16 px would differ from the block beside it only in colour. Brick is 32 px, 16 × 4 units: two
bricks across a block and eight courses up it, about twice real size. True scale is sixteen courses
a block, and three-pixel bricks at that density shimmer. Everything after the CMU is 32 px.

**Courses land on a slab.** Siding's courses are 8 px, four to a block and two to a slab, so a
slab's edge falls on a course line and not halfway up a board. Brick, CMU, cast stone and the
panel cladding divide 16 for the same reason. Ashlar deliberately does not: its courses are 12, 8
and 12, so a slab cuts through a stone, as a sawn stone would.

**Everything wraps.** Anything drawn across a texture's edge is drawn with its coordinates taken
modulo the size, so a brick cut by the edge is one brick with one colour when the texture tiles,
and a stucco mottle or a fieldstone meets itself at the seam.

**Light comes from the upper left**, in every texture in the tab: the top and left edges of
anything raised catch the light, the bottom and right fall into shadow. A texture that breaks the
convention looks inside-out beside the rest.

**Every seed is explicit.** Python's `hash()` is salted per process, so a texture seeded from it is
different on every run and a `--check` can never pass. The CMU generator was caught by exactly
this on its first run.

## Brick

Running bond, eight courses a block. Every **brick** takes its own shade, not just every pixel:
that is what makes a wall read as brick rather than as a pattern, since every real unit came out
of the kiln a little different.

The three trims keep the plain wall's courses where they have them, at the same positions, so they
lay into a wall in bond:

- **Soldier course**: a band of bricks stood on end across the middle of the block, with two
  courses of running bond above and below.
- **Header course**: seven courses of stretchers over one of headers. Stacked, that is American
  common bond, which is what most real brick walls are laid in; in a single row it is a header
  band. The headers step a quarter brick off the stretchers' joints, and they are drawn **darker**,
  as a brick's end fires. In the stretchers' colour a row of half-length bricks reads only as extra
  joints.
- **Weep holes**: the plain wall with one open head joint a block in its bottom course, where the
  cavity drains above the flashing.

The trims are **blocks, not a state** on the brick. A state is free to render and not free to
obtain: the Fabricator enumerates blocks, not metadata, so a trim carried as a state would be
creative-only, and the set's stairs, slab and fence could not carry it anyway. They differ from
each other in nothing but a name and a texture, so there is one class, `BlockBrickTrim`, built from
its registry name through the same `ThreadLocal` hand-off `BlockRotatableNSEWUDFactory` uses:
`AbstractBlock`'s constructor asks for the registry name before a subclass's fields are assigned.

## Stucco

One warm off-white in three finishes; the finish is the choice, not the colour. A smooth coat
mottles as it cures, a floated coat shows its sand, a knockdown coat is splattered on in blobs and
flattened into pads.

The mottling is value noise on two lattices of **3 and 5 cells**, neither of which divides the
tile. At 4 and 8 their cell edges coincided and the mottling read as a grid of squares. The
knockdown shadow is cast onto the coat **below and right of each pad**, not drawn on the pad's own
edge: drawn on the pad it came out no darker than the thin coat around it, and the pads read as
flat patches of lighter paint.

## Siding

Siding's grain is stronger than any other material's here, but like brick courses and cladding ribs
it holds on every face without any work, because `cube_bottom_top` maps the side texture upright on all four sides and a stairs or fence
blockstate only ever rotates about the vertical, so the texture's up is the wall's up around a
corner.

The vinyl is a **Dutch lap**: the cove along the top of each course is the one thing that tells it
from lap siding at a distance. The cedar shingles took three passes. Narrow, even and each tinted
hard, they read as parquet; what makes them shingles is widths from four to twelve pixels, grain
that varies more along a shingle than between shingles, and a ragged butt line where some hang a
pixel lower.

## Cladding

The profile is **shaded into the texture, not modelled**. The framing's roof deck draws its ribs
as geometry, which is right for a deck seen from below and at its edge; a wall is seen face on,
where shading alone reads as the profile, and a full opaque cube keeps the set's stairs, slab and
fence. What carries over from the deck is that every pitch divides the block, so a run has no
split rib at a seam.

The corrugated uses the framing's galvanised steel colour (`gen_framing.STEEL_BASE`), so a
corrugated wall and a steel stud behind it are the same metal. These sets are `Material.IRON` with
metal sounds, unlike the older colour sets, which are stone.

## Stone veneer

Three kinds of order. **Ashlar** is dressed stone in level courses of unequal height with fine
joints, which is what separates it from brick and block. **Fieldstone** has no courses: it is a
Voronoi partition of the tile measured on a **torus**, so the cells wrap and a wall of it has no
visible repeat, each cell a stone of its own colour, rounded by shading, in recessed mortar. **Cast
stone** is manufactured: ashlar's order without its variation, in units a block wide and half a
block tall. At brick-like proportions it read as buff brick.

## Screen blocks

Mid-century and tropical walls that light, air and a view pass through (#329), from
`gen_screen_blocks.py`. Neither is a set: a breeze block is one unit, and a screen has no stairs.

- **Breeze blocks** (`BlockBreezeBlock`, by name `breeze_block_<pattern>_<colour>`): pierced
  concrete units, four to a block face (a real one is about a foot square) on a 32 px cutout
  texture. The pattern goes right through, which a cube of cutout faces cannot show, so the
  model adds the pattern again on seven slices inside the block, 2 px apart, in a darker "web"
  texture: at an angle, through a hole, the slices stack into the hole's walls. 20 quads a block,
  and no face is drawn against another breeze block, so a wall is one screen. The block stores
  the axis it is seen through (placed, the pattern faces the player); every pattern is
  mirror-symmetric, so the far face lines up with the near one. Not opaque and not a full cube:
  it shades nothing, light passes, and the model has no smooth lighting, which would shade the
  slices from the blocks round the cell.
- **Slatted screens** (`BlockSlatScreen`, by name `slat_screen_<timber>`): vertical slats 2 px
  wide with 2 px gaps, standing along one edge of the cell, a wall screen, a balcony privacy fin
  or a sunshade. Facing is the edge (the way to the wall it was placed against; on a floor, the
  far edge ahead of the player) and the only stored state; `up` / `down` are actual state, and a
  rail caps the top and bottom of each run, so a stack is one screen with one head and one sill.
  The slats are inset half a pixel inside the rails' faces, so no two faces share a plane.
- **By command**: a breeze block's metadata is 0 for the pattern facing north and south, 1 for
  east and west (2 states); a screen's is the horizontal index of its edge, S 0, W 1, N 2, E 3
  (16 states with `up` and `down`).

## Glazing

Glass that joins into one window, in the same tab: eight kinds -- clear; grey, bronze and blue
tint; one-way; wired; bullet-resistant; frosted (`GlassKind`) -- each as a full block
(`BlockGlazing`) and a pane (`BlockGlazingPane`), sixteen blocks from `gen_glazing.py`. All are one
class per form, constructed by registry name (`glass_<kind>`, `glass_pane_<kind>`).

- **Glass of one kind joins with no seams; a thin dark bronze frame runs only around the outside
  of the whole window.** A block draws no face against the same glass (`shouldSideBeRendered`)
  and a frame rail only along an edge where both faces are outside, the rule the site containers
  use. A pane's sides are three-valued (`Side`): `none` (no pane that way), `edge` (it runs to the
  block's edge and meets a wall or different glass -- framed there) or `glass` (it runs on into the
  same glass -- no frame); frames go along the top where no pane of the same glass is above and
  the bottom where none is below, and a mullion stands where the pane turns, branches or ends
  free. Different kinds are different windows, so a frame runs between them.
- **One-way glass needs nothing but two textures.** It is dark on its outside face and clear on the
  inside one, and Minecraft never draws the back of a face, so from outside only the dark face is
  seen and from inside only the clear one. The dark face is fully opaque: at 90% it still showed
  the inside faintly, and one-way glass that can be seen through is not one-way. The outside is the way the placer was looking (they
  are taken to be standing inside). A pane's facing is turned a quarter in its actual state if it
  runs along the pane.
- **A pane's arm is drawn twice, running east and running west, never turned 180 degrees**:
  turning it would move the dark face to the other side of the glass on half of every pane (the
  privacy-screen trap from `CONSTRUCTION_SITE.md`). The blockstate turns those two onto the north
  and south arms by the facing.
- **Frames stand a quarter pixel proud of the glass**, so an opaque frame and a translucent face
  never share a plane.
- **The glass textures are one flat tint with a little noise.** A streak or a glint would repeat on
  every block of a big window and read as a pattern. Wired glass is 32 px so its mesh can be half
  a pixel wide.
- Everything is on the translucent layer. The glass drops itself, unlike vanilla glass.
  Bullet-resistant glass is hardness 25 and blast resistance 2000; the rest break like glass.
- A pane's inventory icon is a flat item texture (the glass in its frame), from
  `models/item`; a block's is the block with its full frame.
- **A door between panes stands in line with them** (#395, `DOORS.md`, "Centred in a wall of
  panes"): panes and centred glazing windows are `ICsmCentredThinWall`, and a pane frames against
  a centred door (`edge`), as against a wall, through the door's `canBeConnectedTo`.
- **A pane is 1.5 blocks tall to anything walking into it**, a fence's height, so no one can jump
  over it and a run of panes serves as a glass railing or balustrade. Only the collision is that
  tall; the outline the player picks, and what the HVAC scanner reads, is the pane's own cell.

## Glazing windows

Framed windows that extend the Glazing set (#357), for rows of windows in a 1-thick wall and for
brownstone bays that project a block: clear glass (the panes' own `glass_clear`) in a frame of one
of eleven finishes -- dark bronze, painted white, painted black, oak, walnut, dark oak,
aluminium, spruce, birch, jungle, acacia. Each finish is a straight window
(`glass_window_<finish>`, "Window (Oak)") and a 45-degree canted bay corner
(`glass_window_<finish>_canted`, "Canted Bay Window (Oak)"). The eight finishes a timber house
uses (oak, spruce, birch, jungle, acacia, dark oak, white, black) also come as the presets below
(**Divided, shuttered and arched presets**): fifty-six blocks, one class (`BlockGlazingWindow`), a data-only tile entity
(`TileEntityGlazingWindow`), a pure layout (`WindowLayout`) and a baked model
(`GlazingWindowBakedModel`). The existing `glass_*` and `glass_pane_*` blocks are unchanged; a
pane now frames against a window beside it, as it does against another pane.

**What a window joins to, computed from the neighbours every time.** It runs across its cell
square to its facing. At each end of the run it meets:

| Neighbour | End |
|---|---|
| The same window, same depth (same facing; or square to it, a bay's side; or opposite, if centred) | joined: no frame between plain windows, one shared mullion between sash windows |
| A canted corner of the same finish and depth | joined; the corner draws the post |
| Other glass, a pane, another window | framed |
| A solid face | framed, and (sash patterns) the frame lines the opening back to the inner face |
| Nothing | framed |

It turns a 90-degree corner, with one post, toward a window of the same finish and depth that
faces square to it (a deeper bay's side window), or, when one end of its run is free, toward a
solid face behind it -- or, where the bay's back opens into the room and the cell behind is not
solid, toward the facade carrying on beside that cell: the end window of a 1-deep bay turns back
to the facade, so the bay's side is glazed full depth and shows no daylight. The side glass's outside is the free end's side on an
outside corner and the run's side on an inside one. Windows of the same block, facing and depth
stacked are one tall window (up to `MAX_STACK`, 8): one sill at the foot, one head at the top.

**The canted corner** runs on the cell diagonal from `(16, d)` to `(d, 16)` in its model space,
where `d` is the depth's glass plane: it meets a straight window's glass at one edge and a side
window's -- or a 1-deep bay's facade -- at the other, at any depth (mid-edge to mid-edge centred,
corner to corner flush). It faces the quarter the placer looks into: looking north-west it faces
north, its outsides north and west. Its glass is drawn turned 45 degrees about y, with a post at
each end, and its collision is eight overlapping steps along the diagonal.

**Patterns.** Plain is the pane's look (glass to the edges, a 1 px frame only where the window
ends). The others give each cell its own sash unit in a 1.5 px frame:

| Pattern | Closed | Open |
|---|---|---|
| Double-hung 1/1 | upper sash on the outer track, lower on the inner | the lower sash slid up behind the upper |
| Double-hung 6/6 | the same, each sash three lights by two | the same |
| Casement pair | two side-hung sashes meeting in the middle | both swung out square to the wall |
| Divided casement | a four-light sash behind a muntin cross (`WindowLayout.divided`) | the sash swung out square to the wall |
| Shuttered | a casement pair behind two board-and-batten shutter leaves meeting in the middle, on the outer face | the shutters stand square to the wall at each jamb, the glass shut |

Over a stack the sashes are laid out in stack coordinates and clipped per block, so the meeting
rail is halfway up the opening: the middle of a 1-tall window, the joint of a 2-tall one (the
lower sash is the bottom block, the upper the top), the middle of a 3-tall one's middle block. A
6/6 sash spreads its two rows over its own height. Casements run the stack's full height. An
open window collides as a closed one: nothing passes through it either way.

**Divided, shuttered and arched presets.** `glass_window_<finish>_divided` and
`glass_window_<finish>_shuttered` are the same window, placed with the Divided casement or
Shuttered pattern. The block's `defaultPattern` comes from its name, and the tile entity's stored
pattern overrides it as usual, so a click on the window's middle still cycles it through every
pattern. `glass_window_<finish>_arch` is an **arched fanlight**: a window one block tall whose
arch is always on (`archPiece`), meant to stand on a window of the same finish. Windows stack
and join only with the same block, so it is a stack of its own: framed across the joint, with its
own round head. The window below keeps its own head. `BlockGlazingWindow.finishOf` (shared with
`gen_glazing_windows.finish_of`) strips `_canted`, `_divided`, `_shuttered` and `_arch` to find
the finish, which picks the frame texture.

The pattern is stored in 3 bits. Patterns 4 and 5 set the pattern's high bit, which the packed
shape carries at bit 30 (`WindowLayout.Shape.pack`). The settings key (`settingsKey`) is widened
to match.

**Grow** (`gw`, tile entity): a window placed with this flag set puts a copy of itself, with its
pattern and open state, in the air above on its next tick, then clears the flag. The Macaw's
migration (DOORS.md, **Migrating from Macaw's Doors and Windows**) uses it to make a two-tall
window from one converted cell.

**Depth** (metadata): centred (glass at 8 px), flush (the frame's face on the outer face, glass at
1.5 px) or inset (a deep reveal, glass at 14.5 px). The outside is the way the placer looked. Two
windows at different depths are different windows and frame against each other.

**Arched top** (stored on the stack's top block): a round arch over each cell's opening, the
spandrels filled with frame, stepped a pixel row at a time; the rise is half the opening's width,
at most 12 px, so it stays in the top block.

**Spandrel panel** (stored on the block itself, `pn`): the block draws a solid stone panel, 3 px
thick, in its spans' plane instead of glass and sashes, between the posts, with no face where the
same window carries on beside it, and fills the cell behind that plane back to the inner face (a
canted corner: the triangle behind its diagonal, in 16 steps), drawn and collidable, so at a
storey join it is the bay's floor and at the top its ceiling, as the brick was. Beside a glazed
window of the same finish it is framed, not joined. It is for a bay's base, the band at a floor line and the top:
brick blocks there stand square past a canted corner's diagonal and a turned end's side (the
#357 two-storey bay showed it at every storey join), where a panel keeps the window's line. A
panel is its own stack (two blocks are one stack only if both are panels or both glass), so a
storey's window above and below one keeps its own sill and head; a window placed by hand never
copies a panel neighbour, and never copies `pn`. Turning a block into a panel clears its own
sill, head, arch and open state (copied from the window it was placed on, they would trim the
floor line); its pattern stays, for the posts' width.

**Sill and head** (the sill stored on the foot, the head on the top): sill none / stone / frame;
head none / flat stone lintel / keystone lintel. Both sit on the outside of the glass, from past the
wall's outer face to the frame, with 1.5 px horns into a wall at a run's solid ends; a run's
sills meet round an outside corner. The keystone rises 2 px above the window.

**Controls** (an empty hand; the tooltip says the same):

| | Anywhere else | Bottom quarter of the stack's foot | Top quarter of the stack's top |
|---|---|---|---|
| Right-click | next pattern, whole stack | open / close, whole stack (not plain) | arched / square top |
| Sneak + right-click | next depth, whole stack (from the room side: panel or glass, this block) | next sill | next head |

The room side is the face opposite the one the window looks out of (a canted corner's two such
faces); a straight window's ends never count, since at a bay's end one faces the street. Each
click says what it set on the action bar.

**Placing by hand copies the neighbour.** A window placed against another of the same block
facing the same way (looked for below, above, then either side) takes its depth, pattern, open
state, arch, sill and head (`BlockGlazingWindow.placementNeighbour`). So growing a 1/1 stack
downward keeps it 1/1 with its sill on the new foot, and a window added beside a flush run joins
it. Scripted placement never runs this: there, meta and NBT say everything.

**Stored, and scripted placement.** Metadata `facing | depth << 2` (facing S0 W1 N2 E3; depth 0
centred, 1 flush, 2 inset): 12 states a block. Tile entity, every key optional (missing = default,
so a meta-only `server_set_blocks` gives a plain closed window with no trim):

| Key | Type | Values | Read from |
|---|---|---|---|
| `pt` | byte | pattern: 0 plain, 1 double-hung 1/1, 2 double-hung 6/6, 3 casement pair | the stack's foot |
| `op` | byte | 1 open | the stack's foot |
| `sl` | byte | sill: 0 none, 1 stone, 2 frame | the stack's foot |
| `ar` | byte | 1 arched top | the stack's top |
| `hd` | byte | head: 0 none, 1 flat lintel, 2 keystone lintel | the stack's top |
| `pn` | byte | 1 spandrel panel (written only while set) | the block itself |

A click writes the pattern and open state to every block of the stack, so the stack keeps them
whichever block is broken. Joins are never stored.

**How it is drawn.** `getExtendedState` packs the joins, the stack and the settings into one
`long` (`WindowLayout.Shape`, the unlisted `SHAPE`); the baked model lays out boxes from it, bakes
them with `FaceBakery` under the facing's turn (and a 45-degree `BlockPartRotation` for the
canted span), and caches the quads by finish and shape. The wrapper is registered after Core's
glass split, so it splits its own quads: glass (named `glass_*`) in the translucent pass, frame
and stone (`window_frame_*`, `window_stone`, never named glass) in the cutout pass. The tile
entity's `getBakedModelKey` is its six settings, and a client listener
(`GlazingWindowRenderUpdater`) rebuilds a window's whole column when any block of it changes or
syncs, since a block's look depends on blocks up to seven away.

**Assets** come from `gen_glazing_windows.py`: the frame and stone textures, an empty base model
per finish (the particle texture only), the twelve-variant blockstates and the inventory icons.
The geometry is `WindowLayout`'s, not the generator's, since it depends on run, stack and settings
at run time; `WindowLayoutTest` covers it.

**Traps.**

- **No listed property for any stored setting.** A pane already has 2,592 states; the windows
  keep 12 and pass everything else unlisted.
- **A texture named glass is drawn translucent.** Frame and stone textures must not be named
  `glass_*`; the item icons may be, since items are not split.
- **The stack reaches further than a rebuild.** Without the render updater, a block two above a
  changed one in the next section keeps its old sashes.
- **Concave corners get no sill on their cross span**: the two sills would overlap in the outside
  quarter and fight.

## Pricing

`CsmFabricatorCosts.buildingMaterialCost` decides by **whole words in the English display name**,
in this order:

| Rule | Matches | Cost |
|---|---|---|
| metal | the coloured metal sets | Sheet Metal + that colour's dye (scaled for slab, stairs, fence) |
| cladding | all four cladding profiles | 2 Sheet Metal + Fastener Kit |
| veneer, not cast | ashlar, fieldstone | cobblestone + Concrete Mix |
| siding + cement | fiber cement lap | Concrete Mix + paper |
| siding + vinyl | vinyl | 2 paper + any dye |
| siding | board and batten, cedar shingle | 2 planks |
| anything else | CMU, brick and its trims, stucco, cast stone | Concrete Mix + clay ball |

`dev-env-utils/scripts/audit_fabricator_costs.py` mirrors these rules. Change one and change the
other, then check the result **per block** with `--grep <registry prefix>`; a summary count cannot
show a block priced wrong, only one not priced at all.

## Adding a colour or a finish

1. Add an entry to the generator's catalogue with its own explicit seed, and add it to `ORDER`.
2. Add the set class: copy a sibling, change the class name (`gen_cmu.class_name` of the registry
   name) and the registry name.
3. Run the generator, then `--fragments`, and paste the lang lines (the lang files are sorted, C
   order, CRLF) and the tab line after its siblings.
4. Check the display name against the pricing table: a name decides the price.
5. `python dev-env-utils/scripts/gen_wiki_reference.py`, build, and look at it in game.

## Traps

**A name decides a price.** Pricing reads the English display name, so renaming a block in
`en_us.lang` can move it to a different rule. The cladding is named to avoid the word "metal",
which would take it into the colour-set rule and charge each block a dye.

**Fine detail mipmaps away.** The corrugations read up close and turned to flat grey a few blocks
off. Check every new texture **from a distance** as well as up close; the fix there was contrast,
not pitch, since the pitch was right for real corrugated at this scale.

**Texture-only changes still need a rebuild.** `runClient` puts each module's built jar on the game
classpath, not its `src` tree (`modules.gradle`), so a regenerated PNG does not appear in a running
client, reload or not, until the jar is rebuilt. Never build while a dev client is running; quit it
first.

**Near-identical materials must differ in more than colour.** Brick at 16 px would have been the
CMU in red, cast stone at brick proportions read as buff brick, and vinyl without its cove would be
lap siding in beige. Before drawing a new material, ask what shape tells it from its nearest
neighbour in the tab, and draw that first.

## Related

- `assets/docs/FRAMING_SYSTEM.md` — the structure these materials close in
- `assets/docs/SURVIVAL_AND_RECIPES.md` — the Fabricator and how costs are derived
- `assets/docs/BLOCK_AND_ITEM_BASE_CLASSES.md` — `AbstractBlockSetBasic` and the other base classes
- `assets/docs/MODULE_SYSTEM.md` — how a module's tabs and assets reach Core
