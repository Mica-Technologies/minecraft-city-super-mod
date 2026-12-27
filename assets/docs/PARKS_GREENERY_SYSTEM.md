# Parks & Greenery

**CSM: Parks & Greenery** (`csm_parks`, tree `modules/parks`) is street trees, plantings and park
amenities. It has two creative tabs: **Trees & Plants** (order 19) and **Parks** (order 20).

This document is the design record: how a tree is built, why the blocks are drawn the way they are,
what the planting tool does, and the traps.

---

## Trees are built from blocks

A tree is built block by block from log and leaves blocks, as vanilla trees are. There is no
multi-block tree object and no tree entity. A player can build one by hand, edit one the planting
tool made, or mix vanilla logs in.

The kit has three kinds of block:

| Block | Class | What it is |
|---|---|---|
| Logs | `BlockTreeLog` | One block for every wood in each of five widths: twig 2 px, thin 4, medium 8, thick 12, full 16 |
| Leaves | `BlockTreeLeaves` | One block for each species and season. The same class draws the palm crowns |
| Hanging moss | `BlockHangingMoss` | Spanish moss and willow strands, hung under a limb or crown |

The logs and leaves are one class each, constructed by name. The tab source has one explicit
`initTabBlock(new BlockTreeLog("tree_log_<wood>_<width>", ...))` line per block, because the tools
that read tab sources (the integrity tool, `csm_block_index.py`, `gen_wiki_reference.py`) cannot
follow a loop. `gen_trees.py --fragments` prints those lines.

### Logs: connections carried in an extended state

A log draws an **arm** toward everything it joins:

- each face neighbour that is a log (any width, vanilla logs included);
- leaves it reaches into (up, or opposite a log);
- solid ground below, which gets a flared foot;
- each of its **12 edge-diagonal** neighbours that is a log, when no face neighbour already joins
  the two;
- each of its **8 corner-diagonal** neighbours that is a log (a step on all three axes at once),
  when none of the six cells between them (three face cells, three edge cells) is a log.

The last rule is what makes a leaning tree work. A trunk leans the vanilla acacia and dark-oak way,
by stepping diagonally (`- T / T -`). Without a bridge, a thin log stepping diagonally is a row of
separate sticks. With it, each block draws half a straight tube to the diagonal neighbour's centre,
and the stepped chain reads as one continuous trunk. Limbs that spread at 45 degrees in plan use
the horizontal edge diagonals the same way.

The corner bridge is the same arm, run to the shared corner instead of the shared edge, and it is
there for **hand-built trees** (issue #250). A player stepping a limb up and across both ways at
once had a row of floating stubs, because only edge diagonals were bridged; a generator never
noticed, since it splits a corner step in two. The rule for skipping it is the edge bridge's, one
level up: a log in any of the six cells between already joins the two through faces and edges the
kit draws, so bridging the corner too would double the geometry. The six cells are the same six
seen from either log, so both halves of a bridge are drawn or neither is. Like an edge bridge,
each half keeps its own log's radius; the two rings meet vertex for vertex at the corner
(`TreeLogGeometryTest` checks it for every width and corner).

A wider log under a narrower one tapers into it. Where the arms bend, a slightly wider **knuckle**
reads as a joint.

**Bridge caps.** Each bridge half (edge or corner) is capped where it meets the other half. Where
the two logs match, the caps meet face to face inside one tube and are never seen. Where they
differ (a thick trunk stepping onto a medium limb), the joint used to be an open ring between two
radii you could see into, and is now closed.

**Full-width steps (2026-12).** A full-width log is a cube, and two cubes stepping diagonally (the
lower trunk of an English oak, camphor, sequoia or white pine, leaning) touch only along an edge.
That left a wedge of air on both sides of every step, the "gaps in the trunk" players reported.
Now each of the two fills the wedge beside it: a triangular prism from the shared edge to its own
cube's corner and the other cube's corner, three quads (the slope and two end triangles). A
full-width log does not taper, so its face-width bits are free. For one, `TreeLogConnections`
uses bits 32-43 to say which edge diagonals are full width too (`links(widths, own)`), and only
those get wedges.

**Thinning on a straight joint.** A limbed trunk thins at half height (full to thick). If a lean
step fell at that height, a full cube and a thick tube met across a diagonal. The generator now
keeps the lower width up through any diagonal step (`thinOnStraightJoints`), so the thinning lands
on the next straight joint, where the taper draws it. The trunk's path and the random sequence are
untouched, so a seed grows the same tree.

Measured (`TreeRenderBudgetTest`, one of every preset): the caps and wedges add 1.3% quads
(137,809 to 139,630), 1.4-1.6% on the big oaks. In game, a 94-tree grove measured old, new, new
from the same spot showed no slower frames: 918 and 896 fps new against 828 and 820 old, within
the 5-7% that runs differ by from one restart to the next.

The knuckles, the tapers, the bridges and their caps, the wedges and the flare are all the "angle
supports" there are, and nothing more is added.

26 booleans would be 67 million block states per log, all built eagerly (the MAST_ARM_CURVE_SYSTEM
trap). Instead, `TreeLogConnections.compute` packs the connection mask into a long:

- the faces, the edge and corner diagonals and the leaves;
- the ground flag;
- a 3-bit neighbour width per face, so a taper knows how far to narrow;
- the axis.

The mask travels in the **extended (unlisted) state**. `TreeLogBakedModel` builds the quads from it
through `TreeLogGeometry`, which is pure maths and unit tested, and caches them per mask. The only
listed property is `AXIS`, which orients the bark on a horizontal limb.

`TreeModels` puts the baked models in place at `ModelBakeEvent`, over the placeholder variants the
blockstates name (`axis=x|y|z` for logs, `normal` for leaves). The placeholders are plain JSON
models that also serve as the item model and put the textures on the atlas.

There is deliberately no custom state mapper. One registered in pre-initialization keys on a
registry name that does not exist yet, and collapses every block into one entry. That trap is
described in PEDESTAL_POLE_SYSTEM.md.

### Leaves: sheets and cards, not cubes

Leaves drawn as full cubes read as stacked boxes, and a one-wide crown looks like a pillar. A
leaves block is drawn from the species' leaf-cluster sprite (`TreeLeavesGeometry`) as:

- a **sheet** on each **open** face (one with no leaves and no opaque block beyond it): one quad
  1 px inside the face, facing out, whose ragged alpha keeps the outline soft;
- a **tuft**, a double-sided cutout card reaching up to 3 px past each open side and the top, so a
  crown's outline is not the block grid;
- one card inside the cell (two in an upright needle column), so a gap in the crown is not sky.

Nothing is drawn between two leaves cells, and Fast graphics leaves out the tufts and the curtain.
The crowns read a little blockier than cards alone would, which is deliberate: see Rendering cost.

The open faces and a per-position variant (0 to 3) travel in the extended state (`SHAPE`), so
neighbouring blocks differ but a given block always looks the same.

`TreeLeafType` decides the arrangement. The species decides the texture.

| Type | For |
|---|---|
| `BROADLEAF` | oaks, elm, plane, ginkgo, poplar, sweetgum, hornbeam, linden |
| `AIRY` | honey locust, jacaranda, gum: an open sprite, so the sheets let the light through |
| `NEEDLE` | cypress, arborvitae: upright narrow cards, so a one-wide column is the whole tree |
| `WEEPING` | pepper tree, willow: from the crown's underside (a cell open below), long narrow strands hang down each open side and under the cell, reaching well below it, in place of the side tufts |
| `CLIPPED` | the pleached linden: a flat leafy face flush with each open side, for topiary |
| `PALM_FAN`, `PALM_FAN_SKIRT`, `PALM_FEATHER` | palm crowns, drawn by `TreePalmGeometry` |
| `PALM_CABBAGE`, `PALM_CABBAGE_SKIRT`, `PALM_CANARY`, `PALM_COCONUT`, `PALM_KING` | the crowns with their own shape (Palm crowns, below) |
| `ROSETTE` | the Joshua tree's rosette, drawn by the palm crown machinery |
| `PALM_BANANA`, `PALM_BANANA_FRUIT` | a banana plant's crown, without and with its bunch |
| `PALM_PLUMERIA` | a plumeria's leaf tuft and flowers, one on each branch end |

Leaves never decay on their own: a street tree that disappears would ruin a build. They go only
when the logs holding them are felled (see Felling). They have **no collision**,
so a canopy never blocks a sidewalk or snags on a sign, but the selection box is the full block so
they are still easy to break.

### Palm crowns

A palm crown is one leaves block on top of a palm log. Its fronds are bent strips that reach well
past the cell: a fan palm's round fans, or a feather palm's long arching fronds. The skirted fan
crown adds dead fronds hanging down the trunk. The sprite is a 2 x 2 sheet (live frond, dead frond,
boot), so one crown needs one texture. The palm log below reaches into the crown because the crown
counts as leaves.

The cabbage palm has its own crown (`PALM_CABBAGE`, and `_SKIRT` with the dead fronds): a full
round head rather than the fan palm's tight ball. It has 33 fronds in three tiers, reaching up, level
and bowed down, each tier turned from the one above so it fills the gaps, and each frond bending
further toward its tip, as a sabal's costapalmate fans do. The fronds are 48 px long and 26 px
wide, against the fan palm's 26 and 16. The boot is sized for the stouter trunk (a leaf type's
`bootRadius`), and the sheet has its own darker, bluer green. The lowest tier may bow half a block
below the crown's cell; only a skirt hangs further. The trunk is its own wood, `sabal`, a medium
log whose bark is the criss-cross of old frond bases.

Three more crowns came with the trees of the West (GitHub #250), each its own leaf type and
sheet, drawn in tiers of arching fronds (`tiers`/`arch` in `TreePalmGeometry`: each tier leaves at
its own elevation and bends down by its own droop toward the tips):

- **Canary Island date palm** (`PALM_CANARY`): 72 stiff fronds 72 px long, in three tiers from
  steeply up to level, a huge dense round head. It stands on the "pineapple": an eight-sided knob
  of trimmed leaf bases swelling past the trunk, wearing the same diamond pattern as the `canary`
  bark. The trunk is a thick log, not a full one, since a full log is a square pillar.
- **Coconut palm** (`PALM_COCONUT`): 24 fronds 60 px long that droop hard, a dead frond or two
  hanging under them, and seven to eleven coconuts: small cubes round the boot, textured from the
  sheet's fourth cell, which no other crown used.
- **King palm** (`PALM_KING`): the boot is a smooth green crownshaft, an eight-sided prism a
  little wider than the trunk and 20 px tall, swelling at the middle; the unopened spear stands
  from its top, and 14 long fronds arch out round it.

The **Joshua tree's rosette** (`ROSETTE`, `tree_crown_joshua`) is a crown too: one on the end of
every branch. It has 36 straight dagger strips spread over the sphere from 35 degrees below level
to straight up (a Fibonacci spiral, so no two point the same way), each strip three daggers of the
sheet's live cell, and 14 dead leaves turned down over the branch below, the shag a Joshua tree
wears; its boot is the thatch. A rosette counts as a palm crown for felling, the shears and the
Fabricator. A palm crown's quads are not culled or clipped to its cell, so a frond may reach
several blocks past it.

The coconut and king palms lean in one plane (`planar`): their heading is snapped to an axis, and
the lean's steps are spread evenly up the trunk (the offset grows in proportion to the height,
not with its square). A thin trunk stepped on two axes, or with its steps bunched near the top,
read as a zigzag. Even so, every step of a thin log shows, so the coconut palm leans one or two
steps only: a single gentle lean reads better at a distance than a curve of several. It also
stands on a medium log (`base`), its swollen foot.

The **banana plant** (`PALM_BANANA`, and `_FRUIT` with its bunch) is no tree: its "log" is the
pseudostem, the `banana` wood, leaf sheaths rolled round each other (green, streaked, with brown
strips of old sheath). Its crown is eight huge paddle leaves (46 px by 13), torn across into
strips on one side or the other, arching out and down, the youngest still rolled and standing
up, and a dry one or two hanging down the stem, shredded lengthwise into ribbons (torn across,
a hanging dry leaf read as a ladder). The fruiting crown adds the bunch: the stalk arching out of
the top and down, the green hands as an eight-sided prism hanging beside the stem, and the purple
bell below them, both from the sheet's fourth cell.

The **plumeria's tuft** (`PALM_PLUMERIA`, `tree_crown_plumeria`) sits on the blunt end of each of
its branches, as a Joshua tree's rosette does: 13 big oblong leaves spread up and out on a short
stub, and two or three clusters of flowers over them, each a card of four white flowers with
yellow throats held nearly flat and tipped up a little, as plumeria flowers face the sky.

### Seasons

Autumn and blossom sets are separate blocks: `tree_leaves_<species>_autumn`, and
`tree_leaves_jacaranda_blossom`. An autumn sprite is drawn with its summer sibling's seed
(`SEASON_OF` in `gen_trees.py`), so the leaves are the same shapes in a new colour. Colours are
fixed for each species, with no biome tint, so a street looks the same in any biome.

---

## The Tree Planting Tool

`ItemTreePlantingTool` plants a whole tree of the selected species, made of ordinary log and leaves
blocks. It works in three steps:

1. **Grow.** `TreeGenerators.grow(preset, heading, rng, space)` fills a `TreePlan`, a map from
   each position to a named part. Logs win over leaves, and leaves over moss. The `TreeSpace`
   answers, cell by cell, what is around the spot: `FREE` (air, a plant, snow, a ground cover such
   as a `COVER` prop or a carpet, and editable by the player), `FOLIAGE` (another tree's leaves)
   or `BLOCKED` (anything else).
2. **Refuse only for want of a trunk.** The tree grows into whatever room there is (next
   section). Nothing is planted only when the trunk cannot reach its shortest clear height, or the
   tree would have no leaves at all; the action bar then says there is no room for its trunk.
   Clicking a ground cover plants through it: the trunk replaces the cover and stands on the
   ground, where it would otherwise stand a block up, on top of a one-pixel layer.
3. **Place.** Logs first, then leaves, then moss, then a ground cover (a cherry's fallen
   petals), so each has what it hangs from. If anything was pruned to fit, the action bar says
   how many blocks were cut back.

In the open the tree leans and reaches the way the player looks (the yaw, not the nearest
facing). Stand on a sidewalk facing the road and the tree arches over the road. Sneak and
right-click to change species. In survival the tool wears by one for each log placed (512 in all)
and has a one-second cooldown; the tree that breaks it is still planted whole. The preset is the tool's `csm_tree_preset` NBT ordinal, so **add
presets at the end** of `TreePreset`.

### Growing into the room there is

A street tree planted against a building has spent years leaning away from it and being pruned
flat on that side. The generator reproduces the result rather than the years:

- **It looks round first.** `awayFromWalls` marches out in 16 directions at the heights the crown
  will fill, and sums a vector pointing from what is built toward the open, longer the nearer and
  wider the walls. The planter's heading is jittered (about 20 degrees, so a row is not cloned)
  and then turned by that vector; the walls win. Pushed off a wall, a tree leans a step or two
  further than it would in the open.
- **The trunk steps sideways on one axis at a time**, whichever keeps it nearer the heading's
  line, so a diagonal lean is a staircase of edge-diagonal steps the log kit bridges. It goes
  round something overhead where it can.
- **Limbs keep a block off anything built** (no wall beside a limb log, no roof on it). A limb
  that would run into something tries turning up to about 60 degrees either way, and takes the
  direction that runs furthest, less a little for each step turned and for crowding a limb already
  grown. Where it cannot turn it is cut back, and keeps a smaller tuft at the cut.
- **Foliage is filled outward from its limb through open cells only**, so a crown meets a wall
  with a flat face (leaves may touch the wall; logs may not) and never reaches through it or round
  it into a room. Leaves also need three clear blocks over them, so nothing grows under an awning
  or balcony.
- **Another tree's leaves are no wall.** A limb and a crown grow up to them without entering, and
  sensing ignores them, so a row planted a few blocks apart joins into one canopy over the street.

For the variety the open-ground trees lacked, a limbed tree now also:

- forks into two leaders now and then (`fork`: elm 60%, jacaranda 40%, plane and pepper tree
  30%), each carrying half the limbs and its own closing cluster;
- springs some limbs a block or two lower on the trunk;
- grows each limb as an arch (up early, then levelling off) with its own curve, reach jitter and
  fan jitter;
- puts out a side branch with a smaller cluster from about 45% of the way along a long limb
  (`branchChance`, 45%), sharing the limb's foliage rather than adding to it;
- draws each cluster a little lopsided.

A preset (`TreePreset`) is a generator **shape** plus species parameters: trunk and height ranges,
lean, limb count, reach, rise, cluster size, street clearance and the leaves block. Each planting
draws within those ranges from a fresh seed, so a planted row looks alike without being identical.
That idea comes from Biomes O' Plenty's generator builders (see Decisions).

| Shape | How it grows | Presets |
|---|---|---|
| Profile | Straight trunk, crown radius from a profile of height (rounded bottom, pointed top) | cypress, ginkgo, poplar, sweetgum, hornbeam, arborvitae, Colorado blue spruce, coast redwood, Douglas fir (a cone), southern magnolia |
| Limb | Trunk leaning by diagonal steps, then limbs drawn as voxel lines to flattened clusters | live oak, elm, plane, honey locust, jacaranda, pepper tree, coast live oak, willow, lemon-scented gum, paper birch, Japanese maple, Scots pine, European beech, old English oak, camphor, California sycamore (several stems), blue gum, avocado, olive (several stems), the three apples, mulberry, sugar maple, white willow, mahogany, crape myrtle (stems from the foot), Chinese chestnut, trident maple, dwarf jacaranda, the three cherries |
| Palm | Sideways offset grows with the square of the height, so the trunk curves; crown on the top log | fan palm, leaning feather palm, queen palm, cabbage palm, Canary Island date palm, coconut palm, king palm |
| Head | Clear trunk and a clipped ball | ball-head plane, orange, lemon, lime, grapefruit, dwarf crape myrtle |
| Box | Clear trunk and a box crown, wide across the facing | pleached linden: a row joins into a hedge on stilts |
| Pollard | Stout trunk cut back to knuckles, a tuft on each | pollarded plane |
| Tiered | Tall trunk; above a clear stretch, a whorl of level limbs every two or three blocks, each tipped with a flat pad, shorter toward the top, each whorl turned from the last | eastern white pine |
| Giant | A trunk three blocks across, straight up; short stout limbs in turned layers above a long clear stretch, each with a clump | giant sequoia |
| Branching | A trunk forking again and again into short angular arms, a rosette on every end | Joshua tree, young Joshua tree, plumeria |
| Gnarled | A squat trunk and limbs that wander, turning at every step and climbing or sagging, some bare deadwood | Great Basin bristlecone pine |
| Clump | A stem with a crown on top, and younger, shorter suckers from the same foot, each with its own crown | banana |

Douglas fir, coconut, king and Canary Island palms, California sycamore and blue gum use the
older shapes with three new options: a profile tree may be a **cone** (a straight cone rather than
the rounded spire, its outline stepped into three-block layers, each widest at its foot, which
reads as branches drooping toward their tips); a limbed tree may have several **stems** from one
foot (the second and third start a block up the first and lean apart at once, each its own leader
with its own limbs); and a palm may lean **planar** with a wider **base** (Palm crowns).

The last six presets are regional: paper birch (New Hampshire), Colorado blue spruce, cabbage
palm (Florida), Japanese maple, Scots pine (Sweden) and European beech (Denmark). California was
already covered by the coast live oak. They brought five woods (birch, maple, spruce, pine,
beech) and eight leaves blocks, autumn sets for the birch, maple and beech among them. The
Japanese maple's leaves are small five-lobed stars (the `palmate` sprite), and the spruce and
pine wear a needle sprite across a whole cluster (`needle_wide`) with the broadleaf
arrangement, since a wide conifer crown needs sheets rather than the cypress's upright cards.
The cabbage palm first wore the fan palm's crown on a thin trunk, which looked spindly; it now
has its own crown and trunk (Palm crowns, above), skirted more often than not.

Four big trees followed, for specimens and parks rather than streets:

| Preset | Shape | How big | What it is |
|---|---|---|---|
| Coast redwood (California) | Profile | 30-36 tall | A full-width trunk clear for 7-9 blocks, a narrow dark spire above |
| Eastern white pine (New Hampshire's state tree) | Tiered | 22-27 tall | A tall straight trunk, layered pads of soft blue-green needles |
| Old English oak (Denmark's Kongeegen, Sweden's old oaks) | Limb | 25-30 across | A full-width trunk and heavy limbs under a vast, dense crown |
| Camphor tree (Japan's shrine trees) | Limb | a high dome some 25 across | A full-width trunk forking low into climbing limbs |

Ten trees of the American West and its deserts followed (GitHub #250), each looked at in game
against photographs of the real species until it read as that species:

| # | Preset | Shape | Wood | Leaves | What it is |
|---|---|---|---|---|---|
| 31 | Giant sequoia | Giant | `sequoia` (new: cinnamon, rounded ridges) | `sequoia` (new: grey-green cords) | 28-33 tall, a trunk three across with buttress roots, a rounded crown of clumps high up |
| 32 | Joshua tree | Branching | `joshua` (new: shaggy thatch) | `tree_crown_joshua` (new rosette) | a thick trunk forking three times into angular arms, four to eight rosettes |
| 33 | Young Joshua tree | Branching | `joshua` | `tree_crown_joshua` | a single trunk, branched once if at all, one to three rosettes |
| 34 | Canary Island date palm | Palm | `canary` (new: diamond leaf bases) | `tree_crown_palm_canary` (new) | 7-11 tall, a thick straight trunk and a huge round crown |
| 35 | Coconut palm | Palm, planar | `palmgrey` (new: pale grey, ringed) | `tree_crown_palm_coconut` (new) | a slender trunk leaning gently from a swollen foot, drooping fronds, coconuts |
| 36 | King palm | Palm, planar | `palmgrey` | `tree_crown_palm_king` (new) | a straight slender trunk, a green crownshaft, arching fronds |
| 37 | Douglas fir | Profile, cone | `douglasfir` (new: deep furrows) | `douglasfir` (new: dark soft needles) | 22-27 tall, a narrow cone in drooping layers nearly to the ground |
| 38 | Great Basin bristlecone pine | Gnarled | `bristlecone` (new: twisted silver deadwood) | `bristlecone` (new: foxtails flecked with resin) | low and wide, over half its limbs bare, the rest tipped with foxtails |
| 39 | California sycamore | Limb, 2-3 stems | `sycamore` (new: white, tan and grey patches) | `plane` (the London plane's) | leaning trunks from one foot, an irregular open crown of big leaves |
| 40 | Blue gum eucalyptus | Limb | `bluegum` (new: peeling streaks) | `bluegum` (new: hanging sickles, airy) | a tall straight trunk, a few long diverging limbs from high up, an open crown |

What was reused and why: the California sycamore wears the London plane's leaves (both are
plane trees with big maple-like leaves; only the bark tells them apart, so the bark is new); the
coconut and king palms share one pale grey ringed wood. Everything else is its own: the coast
redwood's dark red bark and flat dark sprays are not a giant sequoia's cinnamon trunk and
grey-green cords, the lemon-scented gum's powdery white bark is not a blue gum's peeling streaks,
and the existing pine and spruce foliage is too blue for a Douglas fir and too open for a
bristlecone. They brought eight woods (40 log blocks) and eight leaves and crown blocks.

- **The giant sequoia's trunk** is a core column with a ring round it: full-width sides to half
  its height and thick ones a little further, thick corners (rounding the section) to a quarter
  of the way up, everything full at the foot, and thick and medium buttress roots a block out. A
  full log is a plain cube and cheap; a thick corner log is a tube with arms and costs five times
  as much, which is why the corners stop low. Its crown starts at 11 to 14 blocks: limbs from the
  side of the trunk they leave, longest a quarter of the way up the crown, a big clump on top.
- **A Joshua tree's** arms are one block out and one or two up, so they are angular, not arched.
  Short arms from one node can land on the same cells, so an arm whose end or rosette cell is
  already taken turns, in steps of 0.7 radians, until it has its own; past the first fork an arm
  often carries on alone rather than forking, and forks spread wide, or the crown becomes a
  lattice. In the open its first fork spreads round the trunk; against a wall it fans away.
- **A bristlecone's** dead limbs are stubs (three fifths as long) that end thin, not in a twig; a
  living one carries a tuft on every other one of its last five cells, so it reads as a foxtail
  rather than a ball. If every living limb is cut back to nothing the tree keeps a tuft on its
  trunk.

Eleven fruit trees followed (GitHub #250, presets 41 to 51), each bearing its fruit where the real
tree shows it:

| # | Preset | Shape | Wood | Leaves |
|---|---|---|---|---|
| 41-44 | Orange, lemon, lime, grapefruit | Head on a 1-2 block trunk, a dome from 1.8 (lime) to 2.7 (grapefruit) across its radius | `citrus` | `citrus_orange`, `_lemon`, `_lime`, `_grapefruit` |
| 45 | Avocado | Limb: taller, steep limbs, a broad dense dome | `avocado` | `avocado` (dark pear-shaped fruit) |
| 46 | Olive | Limb, two or three stems: a short twisted trunk split from the foot, an open crown | `olive` (twisted grey) | `olive` (narrow silvery leaves, a few olives, airy) |
| 47 | Banana | Clump | `banana` (the pseudostem) | `tree_crown_banana_fruit` on the main stem, `tree_crown_banana` on the suckers |
| 48-50 | Honeycrisp, Granny Smith, Golden Delicious apples | Limb: an orchard tree, a short trunk and wide low limbs | `apple` | `apple_honeycrisp`, `_granny`, `_golden` |
| 51 | Mulberry | Limb: a broad rounded dense crown | `mulberry` | `mulberry` (dark and some red berries) |

- **Fruit is in the leaves, not in geometry.** A fruiting set is its plain sibling's sprite, drawn
  with the same seed (`SEASON_OF`), with the fruit dotted over it (`FRUIT` in `gen_trees.py`:
  each fruit a shaded ball, a pear or a berry, placed only where it lies wholly on leaves), so a
  crown of it bears fruit on every face that shows and costs not one quad more. The plain `citrus`
  and `apple` leaves are for building a tree out of season. An orange is about 2.5 px of the 32 px
  sprite, a lime 2, a grapefruit 4; limes and Granny Smith apples are green on green, as they are.
- **Citrus are heads**, not limbed trees: a limbed citrus was a broad, flat umbrella twice the
  size of a grove tree, where the real thing is a dense dome nearly to the ground.
- **The banana's suckers** stand a block from the main stem at the foot and step a block further
  out before they rise. Two stems side by side are joined by the log kit at every height, which
  read as a ladder.

Ten ornamental trees and three flowering cherries came last (presets 52 to 64):

| # | Preset | Shape | Wood | Leaves |
|---|---|---|---|---|
| 52 | Sugar maple | Limb: a broad, dense oval crown | `sugarmaple` (furrowed grey) | `sugarmaple` (big five-lobed leaves), `_autumn` (orange-red) |
| 53 | Southern magnolia | Profile: a dense pyramid to oval nearly to the ground | `magnolia` (smooth grey) | `magnolia` (big glossy dark leaves, a few turned to show their rusty undersides, big white cup flowers) |
| 54 | White willow | Limb: upright and broad, irregular, not weeping | `willow` (the weeping willow's) | `whitewillow` (narrow silvery leaves) |
| 55 | West Indies mahogany | Limb: a tall straight trunk, a broad umbrella | `mahogany` (dark red-brown, furrowed) | `mahogany` (small pinnate leaves) |
| 56 | Crape myrtle | Limb, four or five stems from the foot: a vase | `crapemyrtle` (mottled pink-tan and grey) | `crapemyrtle` (crinkled pink panicles over small leaves) |
| 57 | Dwarf crape myrtle | Head: a ball of flowers two or three blocks high | `crapemyrtle` | `crapemyrtle` |
| 58 | Chinese chestnut | Limb: low, broad, rounded, spreading | `chestnut` | `chestnut` (spiny green burs) |
| 59 | Trident maple | Limb: small and rounded | `tridentmaple` (grey peeling to orange-brown) | `tridentmaple` (three-lobed), `_autumn` |
| 60 | Dwarf jacaranda | Limb: a jacaranda's umbrella three to five blocks high | `jacaranda` | `jacaranda_blossom` |
| 61 | Plumeria | Branching: thick blunt grey branches like a candelabra | `plumeria` (smooth, succulent, ringed) | `tree_crown_plumeria` |
| 62 | Yoshino cherry | Limb: a wide spreading umbrella on a short trunk | `cherry` (glossy dark red-brown, banded with lenticels) | `cherry_yoshino` (pale blush) |
| 63 | Kanzan cherry | Limb: a more upright vase | `cherry` | `cherry_kanzan` (deeper pink pom-poms) |
| 64 | Weeping cherry | Limb, weeping leaves | `cherry` | `cherry_weeping` (`WEEPING`: curtains of blossom) |

- **The cherries' blossom** is a cloud of small five-petalled flowers (or, for the Kanzan, full
  pom-poms of them) over a pink underlayer, so the gaps between flowers are blossom and not sky,
  layered from the palest petal to a deeper pink at each heart, with a few rose anthers and
  hardly a leaf. The pinks are a little more saturated than a petal is: Minecraft shades a side
  face to 60-80%, and the palest blush turned a dusty mauve there.
- **Fallen petals.** A preset may scatter a ground cover under its crown (`ground`): in a share
  of the cells at the foot whose column has leaves over it, never the trunk's, only where the cell
  is open and something solid lies under it. The cherries scatter `ground_cherry_petals`, a
  Trees & Plants block in its own right (`gen_park_plantings.py`): one cutout face a quarter of a
  pixel over the ground, blush petals on nothing so the grass shows. It is a `TreePlan.Kind.COVER`
  part, placed after everything else, and not felled with the tree.
- **The crape myrtle's stems rise from round the foot** (`footStems`): each from the cell beside
  the first stem, stepping a block straight out before it rises and once more halfway up, so the
  stems fan into a vase. Rising from the first stem's side, they stood beside it and the log kit
  joined them at every height, a ladder (the banana's suckers do the same).
- **The white willow** shares the weeping willow's bark: they are both willows, and it is the
  crown, upright rather than weeping, that tells them apart.

Two of the West's trees were fixed with them:

- **Blue gum**: three or four long limbs (reach 4-6) from high up, fanned wide (spread 2.8), and
  hardly ever a forked leader. With five or six steep limbs and a fork, neighbouring limbs climbed
  side by side, stepped, and read as scaffolding.
- **Coconut palm**: the lean's steps spread evenly up the trunk, and one or two of them only
  (Palm crowns, above).

A big broadleaf crown reads as one crown only when its clusters are nearly as wide as its limbs
are long; with the reach of a small tree's and bigger clusters the crown broke into separate
lobes. They brought four woods (redwood, white pine, oak, camphor) and five leaves blocks,
`oak_autumn` among them.

A limbed tree has **no leaves below its street clearance** (about 4 to 5 blocks over a road, 3
in a park). Its canopy stays above traffic and its trunk stays clear.

A limb line never steps on all three axes at once: a corner step is split in two. The log kit
bridges corner diagonals too now, but only so a hand-built limb holds together; a generated tree
keeps to faces and edges, so its shape and quad count never lean on a corner bridge (one is skipped
whenever any log is beside the step). `TreeGeneratorsTest` grows every preset in every facing from
20 seeds and fails if the logs are not one piece joined through faces and edge diagonals alone. The same test fails if a limbed tree has leaves under its clearance, or if a palm's
crown is not on its top log. It also grows every preset against a wall and in a building's
corner: nothing may grow into a wall, no limb may stand against one, a tree by a wall must reach
mostly away from it, nothing grows under an awning, another tree's leaves are never entered, and
every leaf must be near enough a log that felling a neighbouring limb could not strip it.

### Planting from the server: `/csmtree`

Planting a district's street trees by hand meant a player at every spot and, to keep crowns out
of the road and the walk, barrier blocks filling those clearances first (over a million barrier
cells for 454 trees, written and removed again). `/csmtree` (`CommandTree`, op level 2) plants
from the server, many trees to a call, with the clearances as rules (issue #278):

```
/csmtree plant <preset> <x,y,z[,heading][,seed]>;... [clear=pattern:height,...]
               [skip=pattern,...] [seed=n] [heading=h] [best=n] [trunkclear=h]
               [avoid=pattern:length[:both],...|sightlines] [dry] [cells]
/csmtree plantjson {"preset":..,"clear":[..],"skip":[..],"avoid":[..],"seed":..,"best":..,"trunkclear":..,
                    "trees":[{"x","y","z","preset","heading","seed","trunkclear"}, ..]}
/csmtree presets
```

- **Clearance** (`TreeClearance`): `clear=somemod:road*:12,somemod:sidewalk*:6` keeps the 12
  cells above any block whose registry name matches `somemod:road*` clear, and 6 above a walk.
  A cell is kept clear by looking down its column to the first surface: paint, bumps, petal
  covers, posts and signs (anything not a full opaque cube) are looked through, a full cube that
  matches no rule ends the look (a lawn, a planter, a roof), and `skip=` names full cubes to look
  through too (a kerb). The trunk's own column is never kept clear, so a trunk in a strip between
  road and walk still grows; only its crown is shaped. It plugs into the `TreeSpace` the tool
  already used: a kept-clear cell is simply `BLOCKED`, so the generators prune and turn round it
  exactly as round a wall. `TreeClearanceTest` grows every preset beside a road and walk and fails
  on any block in a clearance.
- **Spots** may name the ground block or the cell above it; a spot with nothing solid under its
  trunk (a wrong y, or another tree's crown) is reported as `noground` rather than planted. Trees are planted **in order**, so a
  later tree meets an earlier one's leaves as foliage and a row's canopies join; a `dry` run plans
  the same way without placing anything.
- **Heading** is a compass point, a Minecraft yaw in degrees, `@x:z` to lean toward a point, or
  `-`; with none the heading is drawn from the tree's seed. **Seed**: a tree's own, else the
  call's `seed=` mixed with the trunk's position (so a re-run gives the same crowns in any order),
  else random. Each tree's report carries `spot`, the `x,y,z,heading,seed` that plants that very
  tree again: paste it as the spot (any `seed=` or `heading=` left on the call is overridden).
  The reported `seed` and `yaw` alone do **not** reproduce a tree whose heading was drawn (issue
  #320): the drawn heading is the first number taken from the seed, so a spot given a heading
  grows from a different point in the stream, and the yaw is rounded to whole degrees besides.
  The replay spot gives such a tree `-` as its heading, which draws it from the seed again.
  `TreeReplayTest` holds the replay to the same blocks.
- **`best=n`** (1 to 32) grows each spot that has no seed of its own from n seeds and keeps the
  tree with the fewest trimmed cells, then the most blocks, then the first. The first seed tried
  is the one the spot has without `best`, so `best=1` changes nothing, and the next are mixed
  from it (`TreeBatch.trySeed`), so a `best` run repeats with the same `seed=`. The pick's `spot`
  replays it without `best`. A spot with a seed of its own is planted as given. Each try is a
  whole tree grown, so the call costs up to n times as much.
- **`trunkclear=h`** (0 to 24; #386) grows a limbed preset as a street tree, with a clean stem
  under a full crown:
  - The trunk stands straight, with no lean step, from its base to h above it.
  - No limb starts below that, and no leaves or hanging strands grow below it in any column.
  - Extra stems from the foot are off.
  - The trunk is lengthened to at least h + 3 if the preset's is shorter.
  - Above h the preset's own crown grows, lean and fan included, so the heading still steers it
    over the road.

  It is the way to keep headroom over a walk beside a 1-cell curb pit. A `clear=` mask over the
  walk cannot do this: its cells are `BLOCKED`, a limb needs its four sides free, and a pit
  ringed by walk then kills every low limb, so the tree comes out a stubby lollipop. Other
  shapes ignore it. In JSON it can be set for the call or for each tree, and the report carries
  `trunkclear` for a tree that had one.
- **`avoid=`** (`TreeSightlines`) keeps sightlines clear, so a crown never hides a signal, a sign
  or a lamp, without temporary barrier blocks.
  - Each rule is `pattern:length[:both]`, matching registry names like `clear=`.
  - Every matching block keeps clear a one-block shell round itself, plus a cone along its
    `facing` (the way a CSM signal's lens and a sign's face point, as placed toward the player).
  - The cone is 1 wide for 2 blocks, 3 wide to 6, then 5 wide out to the length.
  - `:both` clears behind it too, for a two-sided sign. A lamp facing down clears the cone below
    it.
  - `avoid=sightlines` is `csm:controllable*:12,csm:*sign*:8:both`: every signal head,
    crosswalk head and push button, and the road signs.
  - Each chunk within 16 + the longest length of a tree is scanned once per call; the section
    palette skips sections with no match.
  - The kept-clear cells are `BLOCKED` for every tree in the call, as with a clearance. Also as
    with a clearance, the tree's own trunk column is exempt, so a sightline aimed at a trunk
    shapes the crown rather than refusing the tree. A trunk that would lean into the cone still
    stops, and can then be refused.
  - The report adds `sightlineBlocks`.
  - Measured in game: an English oak with a signal head inside its crown grew about 95 leaves and
    limbs in the head's cone. The same seed with `avoid=sightlines` grew none there, trimming 60
    cells elsewhere.
- **Chunks**: a chunk a tree reaches into is loaded for the call and queued to unload after it.
  One never generated is not generated; it counts as in the way, and a spot in one is reported.
- **Output**: a human line, then `CSMTREE {json}`: `planted`, `trimmed` (`[x,y,z,cells]`),
  `noroom`, `skippedUnloaded`, and per tree its base, seed, yaw, replay `spot`, result, block count, trimmed
  count and bounding box (`cells` adds every block). Plain text, not lang keys, for scripts.
  For a player or a command block, a report over about 30,000 bytes goes to the server log and a
  note is sent instead: a longer chat message disconnects the player. The console and scripts'
  connections always get the whole line.
- At most 256 trees a call, so one command cannot stall the server for long. The tries of `best=`
  at one spot share what they read of the world.

The tool and the command share `TreePlanter`: what a tree grows through, the world as a
`TreeSpace`, and placing a plan.

---

## Felling

Broken by a player, a tree log fells what it alone held up (`BlockTreeLog.removedByPlayer` to
`TreeFelling.fell`). **Sneaking breaks just that block**, so a tree can still be edited by hand.

- **Logs.** From each log joined to the broken one (through faces, edge diagonals and corner
  diagonals, as the kit draws them), the connected logs are searched. A piece is held up if any of its logs stands on
  something solid that is not part of a tree, or is joined to a vanilla log; otherwise it falls,
  dropping its logs unless the player is in creative. Cut the trunk and the tree comes down; cut
  a limb and only the limb goes. A log or leaf the player may not change (spawn protection, the
  world border) stays. A log touching a wall does not hold anything up: the generator
  keeps logs off walls, and a limb resting on a roof stands on it anyway.
- **Leaves.** The leaves joined, through leaves, to what went are kept if they are within
  `LEAF_REACH` (8) steps through leaves of a remaining log, or stand straight on one through
  leaves (a cypress's one-wide column, which has no room for a trunk inside it). The rest go,
  dropping nothing, as decaying leaves do. A neighbour's canopy that touched the felled tree keeps
  every leaf near its own logs.
- **Bounded.** More than 2,048 logs in a piece is taken as held up, and leaves are searched only
  within a box 26 blocks past what went, with the box's edge counted as held, so a felling can
  only ever do too little. The first 24 logs play their break effect; the rest go quietly.

A giant sequoia stands on thirteen logs (its foot and buttress roots), each holding the tree up
on its own: it comes down only when the last of them is cut. A banana's suckers each stand on
their own piece of the corm, so cutting the main stem leaves them, as cutting a real one does.
`TreeFellingTest` cuts every log at the foot, and fells from each, for that reason. A cherry's
fallen petals are a ground cover, not part of the tree, and stay.

The searches are pure functions over a `Cells` view (`TreeFellingTest`).

---

## Tree tools

Next to the Tree Planting Tool in the Trees & Plants tab, four tools take trees down and back
(`parks/tools/`): the **chainsaw** (`ItemChainsaw`), the **pole trimmer** (`ItemPoleTrimmer`),
the **tree shears** (`ItemTreeShears`) and the **stump grinder** (`ItemStumpGrinder`), which
clears what the chainsaw leaves. None is enchantable and none is repairable by combining: the
chainsaw is not an axe to be given Efficiency or Unbreaking, and fuel and wear are its cost. The
chipper and any vehicle were left out on purpose.

The chainsaw and the stump grinder share one engine, `ItemFuelledTool`: the fuel store, the
refuel, the pull start, idling, stalling, the running state on the stack and the tooltip's fuel
lines. Its NBT keys (`csm_fuel`, `csm_running`, `csm_pulls`, `csm_pulls_needed`,
`csm_held_at`) are the ones the chainsaw always wrote, so a saved chainsaw keeps its fuel; its
generic messages and tooltip lines are still the `csm.parks.chainsaw.*` keys, and each tool has
its own `cold`, `started`, `stopped` and `ranout` messages under its own prefix.

### The chainsaw

| Action | What it does |
|---|---|
| Right-click (off) | Pulls the cord. It catches on a random third to fifth pull; each pull has its sound, the last the start, then it idles |
| Sneak + right-click (off) | Refuels: one item from the inventory, the one burning longest that still fits; a lava bucket hands back its bucket. In creative, with no fuel to hand, it fills the tank |
| Sneak + right-click (running) | Stops it |
| Left-click a log (running) | Cuts fast, and the tree standing on the log falls at once. Sneaking cuts only that log, as with a hand-broken tree log |

- **Fuel, because a free tree-feller is a free wood farm.** It burns what a furnace burns
  (`TileEntityFurnace.getItemBurnTime`, which includes Forge's fuel event), kept on the stack in
  burn ticks (`ChainsawFuel`). The tank holds 20,000 ticks, a lava bucket's worth, so a lava bucket
  only goes into an empty saw. It burns one tick a tick while running in the hand and 40 a log
  felled: a piece of coal is 80 seconds of idling or 40 logs. It also wears one durability a log
  (1,200 in all).
- **Running state.** The stack holds whether it runs, the pulls so far and the pulls needed. It
  stops when the tank runs dry, when it has not been the selected item for three seconds, or when
  it is dropped. Fuel is written once a second, not every tick, so the held item is not resent to
  the client each tick, and `shouldCauseReequipAnimation` keeps a fuel change from bobbing it. The
  item model swaps to its running sprite by the `csm:running` property, registered in the client
  proxy because `IItemPropertyGetter` is client-only.
- **Felling.** `onBlockStartBreak` takes over the break of a log (after the break event has
  passed): it removes and harvests the cut log itself, then fells. This module's trees fall by
  `TreeFelling`, exactly as a hand-broken log fells them. Any other tree falls by
  `AnyTreeFelling`, a guess kept timid: logs of any mod (`BlockLog`, `isWood`, or an ore
  dictionary `log*` name) joined to the cut through faces, edges and corners, **at or above the
  cut** and within 12 blocks sideways, and only when they touch at least two **natural** leaves
  (vanilla marks a leaves block a player placed as not decaying). A log cabin has no leaves, so a
  wall log is cut alone. More than 512 logs is taken as a build and nothing past the cut falls.
  Leaves within 8 steps of the felled logs go, except those within 4 of a log that stays (a
  neighbouring tree's, as vanilla leaves live within four of a log) or of leaves past the search;
  at most 2,048. Leaves drop what decaying leaves drop. A cell the player may not change is skipped.
- **The mess.** A felling leaves brush piles (`BlockBrushPile`: low, walked through, broken
  instantly, two to four sticks) around the stump, `chainsawBrushPiles` in Core's `csm.cfg`
  (`parks` category): `NONE`, `FEW` (default, one to three) or `MANY` (three to eight). A pile goes
  only in an air cell on a solid top **open to the sky**, within four blocks of the stump and two
  up or down, one a column, never replacing anything. The sky test is what keeps them out of
  buildings: a tree felled beside a house leaves nothing on its floor, under its porch or in its
  basement. Placing a block over a pile replaces it, as with tall grass.
- **Sounds** (`ParksSounds`, `gen_parks_tool_sounds.py`): the pull, the start, a one-second idle
  played back to back from the server while it runs, and the cut. All synthesised.

### The stump grinder

A hand-guided stump grinder, fuelled and started exactly as the chainsaw is (the same actions in
the table above, the same tank and burn rate, the chainsaw's cord pull sound).

| Action | What it does |
|---|---|
| Hold left-click on a stump (running) | About two seconds of holding, then the stump and its roots are ground away, leaving mulch |
| Left-click a log with a tree still on it | Refused, with "That tree is still standing -- fell it with the chainsaw first" |
| Left-click a log (off) | The hint to pull the cord |

- **Holding, as the chainsaw is held.** The chainsaw cuts by mining, so the grinder grinds by
  mining: running, its dig speed on wood is 1.5, which is 40 ticks (2 seconds) on a log of
  hardness 2 (vanilla's and this module's); a harder modded log takes longer. When the dig
  completes, `onBlockStartBreak` (after the break event has passed, so protection mods can refuse
  it) takes over the break. In creative, as with the chainsaw, a dig completes at once.
- **A stump** (`StumpGrinding.isStump`) is a log with no log over it: not straight above, and
  not on the eight diagonals above, since logs join through edges and corners (as the chainsaw's
  felling and the tree kit join them) and a leaning trunk steps that way. A log with any of those
  is a standing tree: `TreeToolEvents` cancels the left-click on both sides, so the block never
  starts to crack, and the server sends the hint. A side effect: a stump directly beside a
  standing trunk (sharing a corner with a log above) is refused too.
- **In the ground** (`StumpGrinding.groundLevel`): going down the stump's column, within three
  logs, there must be natural soil (by material: ground, grass, sand, clay), or a log with soil
  beside it, and that is ground level. A log on a floor, a foundation or nothing is no stump, and
  the grinder says so (`csm.parks.grinder.notstump`). **Above ground only the stump's own column
  goes**; roots spread sideways only at and below ground level. That is what keeps a log wall
  safe: its top logs have nothing over them either, but the wall beside the clicked log stands
  over the logs below it (diagonally), so at most the clicked log goes, and only if the wall
  stands on soil.
- **The roots** (`StumpGrinding.grind`): the logs joined to the stump through faces, edges and
  corners, **at or below ground level**, within 3 blocks of it sideways and 4 below. Then
  any of them with a log over it that is not itself taken stays, repeated until nothing changes,
  and only what is still joined to the stump through what is left goes. So the trunk of a
  neighbouring tree, or a root running under it, is never undercut. Logs are what
  `AnyTrees.isLog` says: vanilla `BlockLog` / `BlockLog2` and anything extending them, a block
  whose `isWood` is true, an ore dictionary `log*` name (`logWood` and the like), and this
  module's `BlockTreeLog`. Nothing else is ever touched, and a cell the player may not change
  (`isBlockModifiable`) is skipped.
- **Nothing drops.** The logs are set to air directly, so this module's logs do not run
  `TreeFelling` (which a player break would), and the first 12 play their break effect. Where the
  stump stood at ground level, if that cell is air and the block under it has a solid top, a layer of the
  module's `ground_mulch` (a `BlockParkProp` COVER) is placed; otherwise nothing.
- **Machines grind by the same rules.** The grind itself is `ParksStumpGrinder`, which Parks
  also registers with Core's `CsmStumpGrinders` from its pre-initialization: CSM: Vehicles' stump
  grinder grinds the log under its cutter through it, with no reference to this module. A machine
  with no player at its controls grinds nothing; one with a player is held to that player's
  build permissions, as the hand tool is.
- **Ore names.** The tree kit's logs and leaves are registered as `logWood` and `treeLeaves`
  (`CsmParks.registerOres`, at initialisation), so anything that takes wood by ore name takes
  ours: CSM: Vehicles' chip bed chips them into Mulch. The chainsaw still tells its own logs
  from anyone else's by class, so this changes no felling.
- **Cost.** Fuel and wear are paid per log ground, as the chainsaw pays per log felled (40 burn
  ticks and one durability a log; 1,000 durability in all).
- **Sounds** (`ParksSounds`, `gen_parks_tool_sounds.py`): its start, a one-second idle with the
  cutter wheel turning, and a 2.2 second grind, started on the server as the button goes down on
  a stump (`PlayerInteractEvent.LeftClickBlock`) so it runs while the button is held, and not
  restarted for the same player within 30 ticks.
- **Sprites:** a side view with handlebars, the red engine, the rear wheel and the toothed cutter
  wheel; running, the teeth turn, chips fly and exhaust trails (`gen_parks_tools.py`, swapped by
  `csm:running` like the chainsaw's).

### The pole trimmer and the tree shears

Manual, no fuel, durability (350 and 476). Both cut small growth only (`BranchCutting`): leaves
of any mod, this module's hanging moss, and its twig and thin logs, and of a log only when what
falls with it is a branch: no more than 48 logs, every one twig or thin (`isBranch`). A thin
leader carrying the crown, a thicker log, a palm crown or another mod's log is too big: a
left-click on one is cancelled with the hint "Too big for the ... -- use a chainsaw"
(`TreeToolEvents`). On what they may cut they mine fast.

Right-click cuts: the shears within normal reach, the pole trimmer up to 8 blocks away by its own
ray trace from the eyes, for trimming a canopy from the ground. A cut log goes through
`TreeFelling.fell`, so the branch past the cut falls with the leaves only it held, and the tree
stays (`BranchCutTest` cuts every small log of every preset to hold that). A cut leaves block takes
the leaves it alone kept within reach of a log (`TreeFelling.orphanedLeaves`). Each cut fires the
break event, so protection mods can refuse it.

### Bounds

| | Limit |
|---|---|
| Logs felled by the chainsaw on another mod's tree | 512 (more: nothing past the cut falls) |
| Sideways reach of that felling | 12 blocks from the cut |
| Leaves taken with it | 2,048, within 8 steps of a felled log |
| Logs taken by one branch tool cut | 48, all twig or thin |
| Brush piles | 0, 1-3 or 3-8; within 4 blocks of the stump |
| Logs taken by one stump grind | Within 3 blocks sideways and 4 below the stump, none above it |
| This module's trees | `TreeFelling`'s own bounds (2,048 logs, 16,384 leaves) |

The searches are pure over cell views and tested without a world (`AnyTreeFellingTest`,
`ChainsawFuelTest`, `BranchCutTest`, `StumpGrindingTest`). Recipes (Core's `recipes/`, on
`forge:mod_loaded` `csm_parks`): the chainsaw from iron, sheet metal and a piston; the tree shears
from shears and two sticks; the pole trimmer from the tree shears and two sticks; the stump
grinder from a chainsaw (any wear, `"data": 32767`), four iron ingots and two flint.

---

## Street tree accessories and plantings (Trees & Plants tab)

All written by `gen_park_plantings.py`, and built from three classes:

- `BlockParkProp`: a sized prop. Its `Kind` is GROUND, COVER, PLANTER, POST, SHRUB, PLANT or
  CACTUS.
- `BlockParkJoining`: joins its neighbours in four directions, from actual state and a multipart
  blockstate. Its `Kind` is HEDGE, FENCE, BED or PERGOLA.
- `BlockParkFacing`: faces what it attaches to, which sits behind it at +Z. Its `PoleFitted`
  flavour is for the hanging baskets.

**Nothing shares a cell with a trunk.** A tree grate or a mulched tree pit is a full ground block
that the trunk stands on, so the log's ground flare still sees solid ground. A guard round the
trunk would have to share the trunk's cell, so the tree guard became:

- a **hoop fence** round the pit, a joining fence of arches (it and the gazebo railing join any
  fence, gate, wall or solid face by CSM's one fence rule, `CsmFenceJoins`, #400);
- a **tree stake** that stands in the next cell, with its tie reaching back to a thin trunk's skin
  (the element runs past the cell, to z = 22). Placed like any facing prop it would face the
  player, pointing the tie wherever the player happens to look, so `BlockParkFacing.TreeStake`
  turns it toward a neighbouring log when it is placed (the one looked toward first).

**Hanging baskets** are side-mounted accessories (`ICsmPoleFitted`). Their `_thin` and `_pedestal`
model copies move the bracket plate back to the thinner pole's skin, as
`gen_pole_fit_models.py` does for the light mounts. The copies are generated by
`gen_park_plantings.py`, not by that script's catalogue.

**Raised beds** join into one bed with walls only round the outside, as do **fountain basins**.
Their wall is drawn where the side is *not* joined (`side_when "false"`). A hedge or fence draws an
arm where it *is* joined.

A raised bed's wall stops 2 px short of each corner, and the corner is a post of its own, drawn
where either wall beside it is (a multipart `OR`). Two whole walls overlapped there, and a turned
wall's top carries turned pixels, so the corners flickered. The soil draws only its top and
underside: its sides lay on the walls' outer faces. The fountain basin keeps whole walls, turned
with `uvlock` as the pergola's beams are, so its corners carry the same stone.

### Regional plantings and nursery pots

A handful of plants native to each of six places, so a garden or a plant nursery can be stocked
by region. Each is one `BlockParkProp`, like the plantings above, grouped in the tab by region:

| Region | Plants |
|---|---|
| California | California poppy, manzanita, California lilac (ceanothus), white sage, deergrass |
| New Hampshire | mountain laurel, highbush blueberry, winterberry, wild lupine, pink lady's slipper |
| Colorado | blue columbine, Rocky Mountain penstemon, rubber rabbitbrush, big sagebrush, blue grama, soapweed yucca |
| Florida | saw palmetto, coontie, American beautyberry, firebush, coreopsis, pink muhly grass |
| Japan | satsuki azalea, camellia, Japanese iris, bamboo, Japanese forest grass (the hydrangea already there is Japan's too) |
| Sweden and Denmark | heather, lingonberry, wood anemone, harebell, oxeye daisy (marguerite) |

- **Flowers, grasses and the palm-like plants** are four crossed planes (`PLANT`, walked
  through), each its own drawing: a stem stand with a head per stem (`herb_tex`, which a lupine
  stand fills with mixed colours and a poppy stand with one), or a drawing of its own where the
  plant's shape is the point (the yucca's rosette and bell stalk, the saw palmetto's fans, the
  coontie's arching fronds, the iris's swords, the lady's slipper's pouch).
- **Shrubs** are stacked boxes as before, but shaped to the species (a clipped satsuki dome, a
  tall camellia oval, a low heather mound, sagebrush and manzanita lopsided), with bare stems
  under a raised canopy where the plant has them, white sage's spikes standing over it, and
  berries dotted singly over the leaves.
- **Bamboo's** canes, nodes and leaf sprays repeat every eight pixels, so blocks stacked on each
  other read as one tall grove.
- **Every regional plant also comes potted** (`potted_<name>`): the same model at 60% on the soil
  of a black plastic nursery container (8 x 6 px), so a nursery's benches and rows can be filled
  and a plant planted out beside its pot. The pot is added by the generator (`potted()`), not
  drawn per plant. A potted plant is a `SHRUB`: it has a box to stand on and to bump into.

### Herbs, cacti and succulents, garden flowers

Three more groups after the regions (GitHub #250), each also potted, drawn from the real plant's
habit, colour and size at 1 px = 6.25 cm:

| Group | Plants |
|---|---|
| Herbs and garden | English lavender, rosemary, Mexican bush sage, Russian sage, star jasmine, bird of paradise, foxtail fern, wild mustard |
| Cacti and succulents | saguaro, golden barrel cactus, prickly pear, century plant (agave), aloe vera, echeveria, jade plant |
| Garden flowers | tulips, daffodils, shrub rose, sunflower, marigolds, zinnias, hibiscus, bougainvillea |

- **No solid body where the real plant has none.** Lavender, rosemary and Mexican bush sage are
  crossed cards only (`SHRUB`, so still solid to bump into): an opaque leafy box read in game as
  a stone block with flowers on top. The rose, hibiscus, bougainvillea and star jasmine keep a
  small leafy core box, wrapped in four crossed cards (`fringe_tex`) that carry a rounded,
  ragged-edged mound, bare stems under it where the plant has them, fewer and larger flowers,
  and the bougainvillea's sprays of bracts cascading off its sides, so none reads as a cube.
- **Cacti are `CACTUS`** (`cactus_` names, priced at a vanilla cactus): solid to their box, and
  they prick a living thing that presses against them, as a vanilla cactus does. The box stands
  in from the cell, so touching the cactus is entering the cell. Succulents are not cacti and do
  not prick. Potted cacti are `SHRUB`s like every potted plant, and do not prick either.
- **The saguaro is stacked** (`BlockParkSaguaro`): the trunk in every block, a rounded crown on
  the top one, and a pair of arms, at different heights, on the second block of a saguaro three
  or more blocks tall, rising past the block into the one above (drawn only, not solid). A one-
  or two-block saguaro is a young one with no arms, as a real saguaro branches only once it is
  several metres tall; the potted saguaro is that young column.
- **Cacti are solid bodies**, not planes: the saguaro and golden barrel are ribbed boxes, the
  prickly pear is pads drawn as cards turned to different angles, fruit on the top ones. The
  echeveria is rosettes of square layers, each turned 45 degrees from the one under it.
- **The sunflower is two blocks tall**: its crossed planes stand on two 16 px textures, the stem
  and leaves to y = 16 and the head above it (a block texture must be square). Its box is the
  whole plant; its potted copy is a dwarf one.
- **The new crop rows** are `BlockParkCrop` rows like the lettuce and tomato: pole lima beans on
  stakes, pumpkin and watermelon patches (vine cards with the fruit lying on the ridge; the
  watermelon's cards are only diagonal, since cards along the row would hide a low melon), and
  boysenberries trained on two wires between posts.

### Nursery, garden centre and farm

Fifteen pieces for laying out a plant nursery, a garden centre or a small farm, at the end of
the tab. The plants for them are the `potted_` blocks; none of these is a potted plant again, and
none repeats the Furniture tabs' hose reel, storage crates, produce crates, wooden barrel,
pumpkins or scarecrow.

| Group | Pieces |
|---|---|
| Planters (`BlockPlanter`, a `PLANTER` prop; plantable, see below) | small and large terracotta pots, a glazed ceramic urn, a concrete bowl of bedding flowers, a half barrel |
| Nursery | a window box of trailing flowers (`BlockParkFacing`, hung against the wall behind it), the nursery growing bench (`BlockParkJoining.Kind.TABLE`), a potting bench, stacked empty nursery pots, seedling flats |
| Farm | a slatted compost bin, a wheelbarrow of soil, lettuce and staked tomato rows (`BlockParkCrop`), a trellis with a clematis, then pole lima bean, pumpkin, watermelon and boysenberry rows |

- **A pot's rim is a ring drawn into its top texture** at the pixels the rim box's up face samples
  (`rim_top`), so a small pot's soil sits inside a rim rather than across the whole top.
- **The nursery bench is a block high**, so a potted plant placed on it stands on its mesh top. It
  joins into a run like the raised beds: rails only round the outside, stopping short of corner
  pieces. Each open side carries the leg at its left-hand corner, so a run has one leg a block
  along each long edge and every corner of the whole bench has one.
- **Crop rows face**, so a field can run either way; their ridge runs across the block, so rows
  placed end to end are one ridge. `BlockParkCrop` is the facing prop in plant material: broken
  by hand, walked through, and it burns.
- **The wheelbarrow's wheel is an exact octagon**, a cross of two rectangles and the same cross
  turned 45 degrees, in one flat colour so the four sides on one plane show the same pixels.

### Planting in planters

Every planter with soil in its model takes a plant (asked for by the Alto hospital city's
builder, for medians and plazas). Right-click one with a plantable item and the plant grows out
of its soil; right-click with an empty hand, or sneak-click, and it comes out into the hand.

| Blocks | Class | Soil (px) | Plant scale |
|---|---|---|---|
| `planter_concrete`, `planter_wood`, `planter_corten` | `BlockPlanter` | 14 | 1.0 |
| `planter_terracotta_small` | `BlockPlanter` | 8 | 0.45 |
| `planter_terracotta_large` | `BlockPlanter` | 13 | 0.7 |
| `planter_glazed_urn` | `BlockPlanter` | 14 | 0.55 |
| `planter_concrete_bowl` | `BlockPlanter` | 8 | 0.8, its bedding flowers left out while planted |
| `planter_half_barrel` | `BlockPlanter` | 10 | 0.85 |
| `raised_bed_concrete`, `_wood`, `_corten` | `BlockPlanterBed` | 10 | 1.0, one plant a cell |
| `planter_trough_concrete`, `_corten` | `BlockPlanterTrough` | 9 | 0.7, one plant a cell |
| `largeflowerpot`, `roundflowerpot` | `AbstractBlockPlanterFacing` | 14 | 1.0, upright only |

The soil is the top of the model's soil (or rim) element, measured by `gen_park_plantings.py`,
which writes it and the scale into each tab line; `PlanterSoilTest` holds every tab line's soil to
a drawn top in that block's model. The plant stands on it, neither floating nor sunk below the
rim. The scale is cut further where the plant would reach past the top of the block above
(`PlanterSoil.MAX_TOP`, 32 px): a sunflower in a concrete planter is drawn at 0.64. A flower pot
lying on its side (facing `up` or `down`) takes nothing.

**What is plantable** (`PlanterPlants`):

- CSM's plantings: every `BlockParkProp` of kind `SHRUB`, `PLANT` or `CACTUS` (shrubs, flowers,
  grasses, flower beds, the regional plants, herbs, cacti and succulents, the young saguaro);
- a nursery-potted plant (`potted_*`): the plant in it is planted, and a survival player keeps the
  pot as a vanilla flower pot (what the Fabricator charges for it);
- vanilla's cactus and any `BlockBush`: flowers, saplings, tall grass and fern, the dead bush,
  mushrooms, and other mods' bushes. Not the two-block plants (`BlockDoublePlant`), the lily pad
  or the melon and pumpkin stems.

Planting over a plant swaps them (a survival player gets the old one back). Breaking a planter
drops its plant, except in creative.

#### NBT and metadata

The planter's tile entity (`TileEntityPlanter`, `csm:tileentityparkplanter`) holds the plant and
nothing else. It is data only: no renderer, no ticking. `/blockdata` sets it and the client
redraws (a sync rebuilds the chunk section only when the plant changed):

```
/blockdata 100 64 200 {plant:"csm:shrub_lavender",variant:0}
/blockdata 100 64 200 {plant:"minecraft:red_flower",variant:3}
/blockdata 100 64 200 {plant:""}
```

| Key | Type | Meaning |
|---|---|---|
| `plant` | string | The plant block's registry name. A bare name is CSM's (`shrub_lavender`); a `potted_*` name stands for the plant in it; `""` empties the planter. A `:n` suffix (`minecraft:sapling:2`) sets the variant when `variant` is not given. An empty planter writes neither key |
| `variant` | int | The plant block's metadata, 0 to 15. `/blockdata` merges, so give it with `plant` when the old plant had another |

A name that is not a plantable block is kept but drawn as nothing.

| Plant | `plant` | `variant` |
|---|---|---|
| Any CSM planting | `csm:<registry name>` | 0 |
| Poppy, blue orchid, allium, azure bluet, red, orange, white and pink tulip, oxeye daisy | `minecraft:red_flower` | 0 to 8, in that order |
| Dandelion | `minecraft:yellow_flower` | 0 |
| Oak, spruce, birch, jungle, acacia and dark oak sapling | `minecraft:sapling` | 0 to 5 |
| Dead shrub, grass, fern | `minecraft:tallgrass` | 0, 1, 2 |
| Dead bush, cactus, brown and red mushroom | `minecraft:deadbush`, `minecraft:cactus`, `minecraft:brown_mushroom`, `minecraft:red_mushroom` | 0 |
| Wheat, carrots, potatoes, beetroot, nether wart (by command only) | `minecraft:wheat`, `carrots`, `potatoes`, `beetroots`, `nether_wart` | the crop's age |

The planters' own metadata is unchanged: `BlockPlanter`, the beds and the troughs store none (a
trough's old axis bit is ignored, see "The troughs"); the flower pots store their facing (2 to 5
upright).

#### `/csmparks planter`

```
/csmparks planter fill <x1> <y1> <z1> <x2> <y2> <z2> <plant|mix> [seed]
/csmparks planter clear <x1> <y1> <z1> <x2> <y2> <z2>
```

`CommandParks`, op level 2, for generators. `fill` plants every planter in the box, a cell at a
time (so every cell of a trough or raised bed), replacing what was there without dropping it.
The plant is written as for `plant` (`csm:shrub_lavender`, `minecraft:red_flower:3`), or `mix`
for a mixed bed: one of `PlanterMix.PLANTS` (lavender, boxwood, blue fescue, fountain grass,
marigolds, zinnias, rosemary, coreopsis, pink muhly, hydrangea, tulips, star jasmine, marguerite,
Japanese forest grass) picked by a hash of the planter's position and the seed (default 0). It is
a hash rather than a random draw, so the same box and seed give the same bed every time, in any
order (`PlanterMixTest`). `clear` empties them, dropping nothing. At most 262,144 cells (64 cubed)
a call; cells in unloaded chunks are skipped and counted in the reply.

#### How a plant is drawn

No TESR. `PlanterBakedModel` wraps each planter's baked model variant (through
`CsmBakedModelWrappers`, so VintageFix's dynamic bakes get it too) and adds the plant block's own
baked quads, every side's, copied with their positions scaled about the block's middle and foot
and lifted onto the soil. The plant travels in the unlisted property `Planters.PLANT` of a
`CsmExtendedBlockState`, the way a log's connections reach its baked model, so a planter has
exactly the states it had before (one for a planter, sixteen for a bed, 256 for a trough).

- **Two passes.** A planter draws in the cutout and cutout-mipped passes: its own faces in its own
  pass, as before, and the plant's in the pass its block draws in (leaves are mipped, a planter is
  not). An empty planter returns its model's quads unchanged in its own pass and nothing in the
  other, so it looks exactly as it did.
- **Cached** per (planter model variant, plant state, pass), bounded at 256 lists a variant. The
  side lists are the planter's own and are passed through.
- **Tint.** A plant's quads keep their tint index, and the planters' block colour is the plant's
  (`PlanterModels.registerColours`), so planted grass and fern take the biome's green.
- **Cull faces.** A plant's cull-face quads join the general list: moved off the block's faces,
  a neighbour must not cull them.
- **The tile entity is never created to draw.** A chunk builder looks it up without creating it,
  so a planter never planted costs a map lookup.

#### The troughs

`planter_trough_concrete` and `planter_trough_corten` (`BlockPlanterTrough`) are a long planter for
a median or a plaza: walls 11 px high standing 1 px in from the block line, and soil at 9 px
between them. A trough joins a trough on **all four sides** (#428), like a fence, so a run turns an
L, branches into a T or a cross, and troughs laid two or more wide are one wide bed, walled only
round the outside. **Any trough joins any trough**, concrete to corten, each drawing its own
material; `BlockPlanterTrough.JOINS_ANY_MATERIAL` is the one switch (false: only the same block).

Nothing is stored. Actual state: `north` / `east` / `south` / `west` (a trough on that side) and
`ne` / `se` / `sw` / `nw` (both sides beside that corner join and the diagonal cell is a trough
too), 256 states. The multipart blockstate (`gen_park_plantings.py`) treats a cell as a 3 x 3 grid:
soil in the middle; along each side a wall where it does not join, or soil carried to the block
line where it does; and in each corner one of five pieces, from its two sides and its diagonal:
`outer` (neither side joins: the walls meet), `along` / `across` (one side joins: the other side's
wall carries on to the block line, as in a straight run), `inner` (both join, the diagonal is no
trough: a post where the two runs' walls meet, in the inside corner of an L or T) and `fill` (both
join and the diagonal is a trough: soil, the middle of a wide bed, so no post stands in it). The
pieces tile the cell without overlapping and no wall draws a face another piece always meets. The
collision box runs to the block line on each joined side.

**Older worlds.** Until 2026.12 a trough stored its axis (metadata 0 east-west, 1 north-south),
joined only along it and only to the same block, and its end cap was flush with the block line.
The metadata is now ignored: both values load as the one state and take their shape from the
neighbours, so a straight run looks as it did except that its end caps now stand 1 px in, like its
side walls. Old troughs laid side by side (two parallel runs), or meeting end to side, now join
into one bed.

---

## Park amenities (Parks tab)

The Parks tab holds the nine items moved from Furniture & Novelties, with their registry ids
unchanged: the swings, teeter totter, park trash can, water bubblers, bird bath and flower pots.
The two swing sets, the teeter totter, the slatted trash can and the bird bath are drawn by
`gen_park_legacy_amenities.py` (the swing sets as OBJ, since at 2.78 m to the beam they pass
the two blocks a JSON model can reach); everything else there is written by
`gen_park_amenities.py`. The two flower pots keep their own classes (a six-way facing, which
saved worlds store) but draw the Trees & Plants tab's `planter_concrete` and
`planter_corten` models, with their box, and are plantable like them while they stand upright
(`AbstractBlockPlanterFacing`; see "Planting in planters").

- **Benches and picnic tables** (`BlockParkBench`) are one block of seat each, placed side by side
  into a run. The multipart blockstate draws the legs and arms only where the run ends, so three in
  a row are one long bench. A picnic table keeps `LEFT` and `RIGHT` (the sitter's, actual state:
  whether the same block, facing the same way, continues on that side) and runs straight.
- **Benches turn corners** (`BlockParkBenchRun`, a `BlockParkBench`; #428). The three park
  benches keep one `shape` property instead (Core's `CsmRunShape` from `CsmRunCorners`, actual
  state; see BLOCK_AND_ITEM_BASE_CLASSES.md "Runs that turn corners") and turn L and T corners by
  themselves, as stairs do. With another bench behind it facing across, a bench is an outside
  corner: the seats run round the outside of the L and the backs meet inside it. With one in
  front facing across, an inside corner: the seats meet inside the L, the backs round its outside.
  The corner piece is the bench's own slats cut and turned (`corner_elements.py`), drawn turning
  right and mirrored for left at the bench's facing, with its end frame where its own run stops at
  the corner (a short L). The wood and perforated steel benches, which share a profile, join each
  other; the backless bench joins only backless benches. Benches back to back, or side by side
  facing opposite ways, never join. A corner is still a seat, and its box covers the block across.
  Only the facing is stored, so saved worlds load unchanged; each bench went from 16 states to 48.
- **Sitting.** Right-click a bench or table to sit on Core's `EntityCsmSeat` (the portable
  toilet's seat), and sneak to get up. A bench seats one a block, on the middle of its slats,
  facing out. A picnic table seats one on each side: the bench on the player's side, facing across
  the table, and you step out on that side. That second seat is why `EntityCsmSeat.sit` has an
  overload taking the box another seat must be in to count as taken.
- **Bear-proof food lockers** (`bear_proof_food_locker_brown`, `_galvanized`) are the steel
  campground box, about 4 ft wide, 3 ft tall and 2 1/2 ft deep, on angle legs and skids: two
  doors, and the latch hood across the top of their seam that a hand reaches under and a paw
  cannot. Drawn a block wide, so a row of them is the bank of lockers at a campsite. Decorative
  (`BlockParkFacing`), since no block in the module stores items yet; opening one like a chest
  would be the module's first inventory.
- **Pergola.** Timber posts, and a joining roof that sits straight on them: a beam along each
  outer row, centred over the post line, and rafters across on top. Where two beams cross at a
  corner the turned one is drawn with `uvlock`, so the shared faces carry identical pixels and
  cannot z-fight.
- **Gazebos** are a kit, like the pergola:
  - posts (`BlockParkColumn`, which draws its base only on the bottom block of a stack and its
    capital only on the top one, so a three-block post is one column);
  - railings (a `RAIL` joining block, which also runs into a post beside it);
  - a board deck;
  - one **roof block** set on top of the middle of the footprint: `gazebo_roof_3x3` or
    `_5x5`.

  The roof is the one OBJ model in the module. A hip roof has sloped triangular faces, which no
  JSON element can draw, and its footprint (up to 86 px across) is past the -16..32 an element
  may reach. It has:
  - four shingled faces up to a cupola and finial;
  - a white fascia round the eave, which sits on the posts;
  - a board ceiling underneath, tiled at 16 px so the boards keep their width.

  The roof block is solid only inside its own cell (Kind `ROOF` clips its collision), because a
  box past the cell is only consulted when an entity is inside the cell. Its selection box
  covers the whole roof.
- **Fountains.** The basin joins into a pool of any size, and also runs up to any `fountain_` block
  standing in it. The tiered fountain's water and falling water are animated textures (`.mcmeta`).
- **Irrigation.** `BlockIrrigationController` is a wall box that polls the world clock every 2
  seconds by scheduled tick. It powers redstone from 05:00 to 07:00 in game time (23000 to 1000),
  when a real controller runs before a park opens. Right-click toggles a manual override. Only its
  metadata is stored: facing, powered and manual.
  `BlockSprinkler` pops up while powered. Its `TileEntitySprinkler` throws a sweeping rotor stream
  of particles, on the client only. A sprinkler also runs off a **live redstone wire beside it**.
  Dust only powers the blocks it points into, and a line that connects to sprinklers on both sides
  becomes a cross that points nowhere, so a row of heads along one line would stay dry.

### The rubber safety surface (#365)

Poured playground rubber, in five colours: red, green, blue, black and tan. Each colour comes in
four blocks, all separate blocks with no colour property:

| Block | Registry name | Class | States |
|---|---|---|---|
| Thin mat (1 px) | `ground_rubber_safety` (red), `ground_rubber_safety_<colour>` | `BlockParkProp`, Kind `COVER` | 1 |
| Full block | `ground_rubber_safety_<colour>_full` | `BlockRubberSafetySurface` | 1 |
| Slab | `ground_rubber_safety_<colour>_slab` (+ `_slab_double`) | `BlockRubberSafetySurfaceSlab` | 2 (+1) |
| Stairs | `ground_rubber_safety_<colour>_stairs` | `BlockRubberSafetySurfaceStairs` | 40 |

`<colour>` is `red`, `green`, `blue`, `black` or `tan`. The red thin mat is the original block. It
keeps its id, which has no colour, and its look, so existing playgrounds do not change.
Together the 24 blocks have 4 x 5 + 5 x (1 + 2 + 1 + 40) = 240 states.

- **Why the full block.** The thin mat sits in the cell above the ground, so a swing, seesaw,
  spring rider or slide placed on it goes in the cell above that, a block up. The full block is
  laid in the ground layer instead, in place of the soil, and equipment placed on it stands on its
  top face at the normal height. The equipment models were not changed.
- **Slabs and stairs** are the edges and ramps: a slab steps the surface down to a path, and stairs
  ramp it up to a raised deck. They are vanilla's slab and stairs (`AbstractBlockSlab`,
  `AbstractBlockStairs`). Slabs place top or bottom and stack into the double slab. Stairs join
  into inner and outer corners and turn upside down. The stairs override `createBlockState` with
  `CsmBlockStateContainer`. `AbstractBlockStairs` would otherwise keep vanilla's container, with a
  neighbour table on each of the 40 states.
- **Registry names in the constructor.** The slab and stairs base constructors ask for the registry
  name before a subclass field is set. Each class parks the name in a `ThreadLocal` first, as
  `BlockFloorFinishBlock` does. The stairs' model block is the full block of the same colour,
  which `CsmRegistry` looks up by name. The tab therefore lists each colour's full block before its
  stairs.
- **Material.** Rubber is cloth to the game, as the studded rubber floor block is:
  - `Material.CLOTH` and `SoundType.CLOTH`;
  - wool's hardness (0.8) and blast resistance (4);
  - no tool needed, so it is taken up by hand.
- **Textures.** Red is the original `rubber.png`. `rubber_<colour>.png` is drawn with the same
  noise seed, so every colour has the same grain. Each palette has three tones of the colour and
  a fleck; black's fleck is a lighter grey, like the recycled crumb in a black top coat. The full
  block, slab and stairs use the thin mat's texture of the same colour. Their models have vanilla
  parents (`cube_all`, `half_slab`, `upper_slab`, `stairs`, `inner_stairs`, `outer_stairs`), and
  the stairs blockstate is vanilla's 40-variant oak stairs table.
- **Checked in game** (2026-11-16, flat world "Safety Surface 365"):
  - every colour of full block was laid in the ground layer;
  - spring riders, teeter totters, slides and both swing sets were placed by the normal
    right-click path. On a full block each stands in the cell directly above, on its top face. On
    the thin mat of the same colour it stands a cell higher;
  - a hand-placed slab goes on top or bottom by where it is clicked, and stacks into the double
    slab;
  - stairs ramps turn outer corners, and an upside-down stair draws correctly;
  - no model or texture errors in the log.

### The zipline (#351)

A rideable line between two anchors, for parks, adventure courses and venue atriums. Loops and
tracks are out of scope: the RCMC mod already does rides on track.

- **Blocks.** `zipline_anchor_launch` (green collar) and `zipline_anchor_landing` (red collar),
  one class, `BlockZiplineAnchor`, told apart by registry name. Each is a bracket with a crossed
  cable eye and no facing, so it reads the same whichever way a line leaves. Set it on a post, a
  wall top or a platform edge. Its `TileEntityZiplineAnchor` keeps the other end (`zL`, a packed
  position). Breaking either end takes the line down (`Ziplines.unlink`). If the other end was not
  loaded at the time, its line is taken down when someone next tries to ride it.
- **Stringing.** The Zipline Linker: click a launch anchor, then a landing anchor. The selection is
  kept on the stack's NBT, not the item, so two players linking at once do not cross. Sneak-click
  an anchor to take its line down. `/csmzipline link <launch xyz> <landing xyz>`,
  `unlink <xyz>` and `info <xyz>` (op level 2) do the same from a script. `Ziplines.check` refuses
  a line:
  - longer than `zipline.maxLength` (128 by default);
  - shorter than `ZiplineLine.MIN_LENGTH`;
  - with anything solid in the rider's path (a 0.6-wide body hanging 2.45 below the cable,
    checked every quarter block from the clip-on point to the stop point);
  - or with no floor within 4 blocks under the stop point, to land on.
- **The line.** `ZiplineLine` is built from the two anchors' positions alone, so the server and
  every client work it out without sending it. The cable leaves each anchor at 14/16 of a block
  and sags 2% of the plan-view span at midspan, as a parabola. Distances are arc lengths from a
  96-chord table. A rider clips on 1 block out from the launch sheave, is set down 1.5 blocks
  short of the landing sheave, and brakes over the last 8 blocks before that (a quarter of the
  ride at most).
- **Riding.** Right-click a launch anchor with an empty hand. `EntityZiplineTrolley`
  (`csm:zipline_trolley`, registered through Core's `CsmEntities`) carries the rider, hanging,
  not sitting. The ride is refused if something solid has been built across the line since it was
  strung, or its landing floor has gone (`Ziplines.checkRide`, which passes over parts of the line
  that are not loaded). Each server tick `ZiplineRide.next` moves it on:
  - gravity along the cable (14 blocks/s²) against air drag, capped at `zipline.maxSpeed`
    (14 blocks/s);
  - never slower than the trolley's own pull, `zipline.minSpeed` (3), so a level or rising line
    still runs;
  - braked at 7 blocks/s² to arrive at 1.5 blocks/s;
  - held at least 6 blocks behind the rider ahead. A new rider waits until the one ahead is that
    far out.

  The server syncs the distance and speed every tick. A client runs the trolley on along the
  same line at the synced speed and eases towards the server's distance. It ignores the
  tracker's position packets, so a rider does not rubber-band. At the stop point the rider is set
  on the landing floor, facing on, with their fall distance cleared. Sneaking off is refused,
  with a word on the action bar, until the brake zone (`ZiplineEvents`). The trolley is never
  saved: a ride does not survive a restart.
- **Drawing.** The launch anchor's TESR (`TileEntityZiplineCableRenderer`, a global renderer out
  to 256 blocks) draws the cable as an untextured steel tube, a chord a block. `RenderZiplineTrolley`
  draws the housing, the hangers and the yellow grip bar. Both are a few hundred quads at most.
- **Line lights.** Sneak-click a launch anchor with an empty hand, or
  `/csmzipline lights <launch xyz> on|off`, to draw warm beads every 6 blocks along its cable,
  lit whatever the light around them. The flag is kept on the launch anchor (`zLt`).
- **No controlling passenger.** The trolley reports none, so the rider's client never sends
  vehicle moves for it: a dedicated server without allow-flight would otherwise take the
  client's positions and kick the rider for floating a vehicle.
- **Survival.** The anchors are fabricated at the Parks tab's cost. The linker is crafted from
  Core's `recipes/zipline_linker.json` (two iron ingots, two leads, a fastener kit), gated on
  `csm_parks` being loaded.
- **Assets.** `gen_zipline.py` writes the anchor models and blockstates, the linker's sprite and
  item model, and every zipline lang line in the four languages.

---

## The Fabricator

Two rules, registered from `CsmParks.preInit` (`ParksFabricatorRules`):

- **Trees & Plants:**
  - logs cost planks by width (twig or thin 1, medium 2, thick 3, full 4);
  - leaves cost vanilla leaves (2 for a palm crown); moss costs a vine;
  - plantings cost what they are planted with or made of (saplings, tall grass, flowers, gravel,
    sand, planks, stone), by name: `shrub_` and `plant_` a sapling, `grass_` tall grass,
    `flower_` a flower, `cactus_` a cactus; a `potted_` plant costs its plant and a flower pot;
  - grates and the pit fence take the generic steel cost;
  - the nursery and farm pieces cost what they are made of: clay for the terracotta pots and
    the urn, planks for the barrel, window box, potting bench and compost bin, stone for the
    bowl, flower pots for the stacked pots, seeds for the flats and crop rows (pumpkin and melon
    seeds for those patches, a sapling and sticks for the boysenberries), sticks and a vine for
    the trellis. The nursery bench and the wheelbarrow take the generic steel cost.
- **Parks:**
  - flower pots cost clay; the bird bath and fountains cost stone;
  - wooden benches, tables and the pergola cost planks;
  - the controller costs a control board;
  - the rubber safety surface costs clay balls in any colour: 1 for the thin mat, 4 for the full
    block, 2 for a slab and 3 for stairs;
  - everything else takes the generic steel cost.

---

## Generators

| Script | Writes |
|---|---|
| `gen_trees.py` | Bark and leaf-cluster textures; the palm crown sheets and icons; moss; the log and leaves placeholder models and blockstates; the lang for woods, leaves and presets; the tool's icon, model and messages. `--fragments` prints the tab lines |
| `gen_park_plantings.py` | Every block in the accessories and plantings catalogue, the regional plantings and their potted copies, and the nursery, garden centre and farm pieces, and the troughs: textures, element models, blockstates, item models and lang. The planters' tab lines carry their soil height and plant scale. `--fragments` |
| `gen_park_amenities.py` | The same for the amenities, including the rubber safety surface in every colour (the thin mats, and the full blocks, slabs and stairs with their textures, models and blockstates). It borrows `gen_park_plantings.py`'s helpers |
| `gen_zipline.py` | The zipline anchors' models and blockstates, the Zipline Linker's sprite and item model, and the zipline's lang (names and chat lines). `--check`, `--fragments` |
| `gen_park_legacy_amenities.py` | The models, textures and blockstates of the five amenities that kept their old ids (both swing sets, the teeter totter, the trash can, the bird bath). It writes no lang and no tab lines, since those blocks already have them |
| `gen_parks_tools.py` | The tree tools' item sprites and models (the chainsaw's and the stump grinder's running sprites by their `csm:running` override) and the brush pile's textures, model and blockstate. `--check` (text compared with line endings ignored). The tools' lang and tab lines are hand-written |
| `gen_parks_tool_sounds.py` | The chainsaw's four sounds and the stump grinder's three, synthesised (numpy to ffmpeg to OGG), and their `sounds.json` entries. No `--check`: Vorbis is not byte-stable |

All three take `--check`. Each writes lang lines by key in all four languages, leaving every other
line in place, so the three can share the module's lang files.

The woods, leaves and presets must agree with `TreeWood`, the tab lines and `TreePreset`. The
scripts only append, so existing textures, whose seeds are their index, never change when the
catalogue grows.

---

## The demo world

`dev-env-utils/scripts/build_parks_demo.py` builds a showcase of the whole module in a flat
creative world loaded in the dev client: a street of leaning trees on grates with pleached lindens
opposite, a park (fountain plaza, playground, pergola with picnic tables, community garden, pond
and willow, an irrigated lawn), an arboretum of every planting preset with a sign each, and the
tree kit: every leaves block on a plinth, a hand-built lean in each log width, every bark, the palm
crowns, moss and willow strands. It plants with the real tool, so it doubles as a test of it.

## Rendering cost

Trees are chunk geometry (baked models, no renderer), so their cost is the quads they add to
their chunks, and the cutout fragments those quads cover. A whole demo world of trees in view cost
about 0.2 ms a frame on a fast card, but a canopy is exactly where a slower one feels it.
`TreeRenderBudgetTest` counts each preset's quads exactly, from the geometry the baked models use,
and fails when any preset grows more than 15% past its recorded budget.

One pass (2026-09-23) took one of every preset from 82,178 quads to 31,199 without changing how
the trees read. The adaptive generator that followed (forks, side branches, lopsided clusters)
brought it back to about 33,700, the price of limbed trees that no longer all look alike. The six
regional presets added about 9,800 more (the beech, a big broad dome, is 3,951 of it). The
cabbage palm's own crown took it from 231 to 439, and the four big trees added about 29,400: the
old oak, the camphor and the white pine are some 9,000 each, nearly half of it their thick limbs.
They are specimens: a street of them costs what a street of three times as many live oaks does.
The ten trees of the West added about 21,100 (one of every preset: 93,900): the giant sequoia
8,500, over half of it trunk; the Joshua tree 1,800; each palm a few hundred. The eleven fruit
trees added about 13,000 (one of every preset: 105,900), the citrus a few hundred each and the
avocado and mulberry about 2,400; their fruit is in the leaves' sprites and costs nothing. The
ornamental trees and cherries added about 31,900 more (one of every preset: 137,800): the sugar
maple and mahogany about 4,000 each, the cherries 3,100 to 3,400, the dwarf crape myrtle 229. Leaves were about 85% of a tree, at 25 to 30 quads a cell.
- **Sheeted leaves.** Every leaf type but clipped draws a leaf sheet on each open face (one quad,
  facing out, 1 px inside the face), a tuft card past each open side and the top, and one card
  inside, where they had drawn six interior cards, three fringe cards per open face and cover
  cards. The crowns read a little more like blocks, deliberately (the user preferred it), and keep
  their ragged outline. Airy leaves are sheeted too; their sprite is mostly gaps, so the jacaranda
  and honey locust still let the light through.
- **A curtain only under the crown.** Weeping leaves hang their strands only from cells open
  below, two to a side and two under, and draw no side tufts there. Strands hung higher up the
  crown's wall were hidden behind the ones below them. The willow went from 7,822 quads to 5,557
  and the pepper tree from 4,767 to 3,242.
- **Fewer log sides where they cannot be seen.** A twig is a 4-sided tube and a thin log 6-sided;
  8 sides only from medium up.
- **Straight-through tubes.** A log between two logs of its width in a straight line draws one
  tube through the cell, not two arms meeting at the centre.

Off the render thread: a log's collision boxes are cached per width and connection mask
(`TreeLogGeometry.boxes`), since every entity near a tree asks for them every tick. The sprinkler's
spray is client-only particles, which the game already drops beyond 32 blocks, and the irrigation
controller is one scheduled tick every two seconds. Nothing in the module has a tile entity
renderer. A planted planter is chunk geometry too: its plant's own quads (a few to a few dozen)
merged into the planter's baked model, and a planter's tile entity holds two values and never
ticks.

## Decisions

- **Trees are blocks, not objects.** The user asked for trees built like vanilla trees, which can
  also be edited.
- **The lean comes from diagonal steps, not a lean property.** It is how players already build
  curved trees. The bridge is what makes thin logs work.
- **Leaves are fixed colours for each species, never decay on their own and have no collision.**
  See the leaves section.
- **A tree adapts to its site; it is not refused for it.** The tool used to refuse a tree if any
  cell was in the way. Now it grows into the room there is, and refuses only when the trunk has
  none, because a street tree against a building is exactly the case a city needs.
- **Leaves touch a wall, logs keep off it.** A crown pruned flat against a facade reads right; a
  limb pressed into one does not.
- **Felling is on by default, sneaking opts out.** The user asked for trees that come down when
  cut, and hand editing still needs single blocks.
- **Nothing bicycle-related.** LDIB covers bicycles, racks, docks and bike-share.
- **Biomes O' Plenty (CC BY-NC-ND 4.0) was a reference for ideas only.** Those ideas were a
  generator for each shape with parameter ranges, checking the whole volume before placing, a
  curving palm offset, limbs as voxel lines to clusters, and profile trees. Nothing of its code,
  textures or models was copied or adapted.

## Traps

- **Faces on one plane z-fight, and the generators separate them.** A bench's end frame over its
  seat, a raised bed's post over its side: two boxes putting different pixels on one plane flicker
  in game. `gen_park_plantings.py`, `gen_park_amenities.py` and `gen_park_legacy_amenities.py` end
  their `generate` with `model_depth.py`, which moves the smaller face along its normal until
  the planes are 0.2 px apart (see Residential Furniture in `NOVELTIES_SYSTEM.md`). Draw details
  flush and let it do so; hand-nudged offsets are measured as the design.
- **`model_depth.py` sees only the unturned parts of a multipart.** A side turned by `y` is
  never measured against the post or the other sides, and item models no blockstate draws are
  not measured at all. Where turned sides meet (a bed's corners), keep them from overlapping, or
  turn them with `uvlock` so they carry the same pixels. It also moves the smaller face out in
  front: the raised bed's soil side ended up 0.2 px in front of its wall, so leave out a face
  that only lies on another rather than letting it be separated.
- **The `Block` constructor asks before your fields exist.** `isOpaqueCube` and `createBlockState`
  run inside `super(...)`. A class constructed by name must stash whatever those calls read (the
  registry name, `BlockParkProp`'s `Kind`) in a `ThreadLocal` before calling `super`, as every
  class here does. A null field there crashes pre-initialization.
- **Item-model parents resolve from `models/`.** In a blockstate, `csm:parks/x` means
  `models/block/parks/x`. In a model's `parent` it means `models/parks/x`, which does not exist.
  Write `csm:block/parks/...`.
- **A world saved with another module's blocks stalls a client without that module.** It stalls on
  FML's missing-registry prompt. Test a subset in a fresh world, or with the modules the world was
  saved with.
- **An element can only turn in steps of 22.5 degrees, up to 45.** The slide's chute is 45
  degrees, and the fuller grasses are four planes at ±22.5 degrees about each axis.
- **A trunk cell may stand against a wall; a limb may not.** A tree may be planted in a pit right
  beside a building, so `canLog` accepts any open cell and only `canLimb` asks for the margin.
- **Leaf reach and cluster size go together.** Felling keeps leaves within `LEAF_REACH` of a log.
  A preset whose clusters reach further from their limbs would have part of its crown stripped
  whenever a neighbouring limb is cut; `TreeGeneratorsTest.everyLeafIsNearALog` catches it.
- **Corner steps are bridged, and only where nothing else joins.** A corner-diagonal log is
  bridged only when none of the six cells between is a log; with one there, the join is drawn
  through that log. Before the corner bridge (issue #250) a hand-built limb stepping on all three
  axes fell apart into floating stubs. Felling joins every diagonal whether or not it is drawn
  bridged, which is never less than the drawing joins. The generators still split corner steps,
  and `TreeGeneratorsTest` still holds them to faces and edges: a corner bridge between two parts
  of a generated tree is incidental (where two limbs pass corner to corner) and cost the presets
  about 0.1% of their quads (61 of 73,100) when it was added.
