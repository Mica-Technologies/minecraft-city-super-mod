# Parks & Greenery

Street trees, plantings and park furniture, from the **CSM: Parks & Greenery** module. It has two
creative tabs: **Trees & Plants** and **Parks**.

## Trees are made of blocks

A CSM tree is built from log and leaves blocks, like a vanilla tree. You can build one by hand,
plant one with the **Tree Planting Tool**, or plant one and then edit it.

**Logs** come in every species' bark and five widths: twig, thin, medium, thick and full (a
vanilla-sized log). Logs join up by themselves:

- A log joins the logs, leaves and ground around it, and flares out where it stands on the ground.
- A wide log tapers into a narrower one above it.
- **To lean a trunk, step it diagonally**, the way vanilla acacias lean. Put each log one block up
  and one block over from the last. The logs bridge the step, so the trunk reads as one smooth,
  leaning trunk. Limbs that spread at 45 degrees work the same way.
- You can mix vanilla logs in.

**Leaves** are drawn as clusters of leaves, not cubes. Their edge reaches a little past the
block, so a crown looks like a crown, and a single column of cypress foliage looks like an Italian
cypress. Leaves:

- never decay on their own; they only go when the tree holding them is cut down (see
  [Cutting trees down](#cutting-trees-down));
- can be walked through, so a canopy over a sidewalk never blocks it;
- come in fixed colours for each species, the same in every biome. Several species also have an
  **autumn** set, and the jacaranda a **blossom** set: swap them in for the season.

**Palm crowns** go on top of a palm log. **Spanish Moss** and **Willow Strands** hang under a limb or
crown and stack downward into a curtain.

### Cutting trees down

Break a log and everything it alone was holding up comes down with it. Cut through the trunk and
the whole tree falls; cut a limb and only that limb goes. A piece of tree stays up as long as one
of its logs stands on solid ground (anything that is not part of a tree) or is joined to a vanilla
log.

- The fallen logs drop as items, except in creative.
- Leaves left too far from any remaining log go too, dropping nothing, as decaying leaves do.
  Leaves near a log that is still standing stay, so a neighbouring tree whose canopy touched the
  one you cut keeps its crown.

**Sneak while breaking** to take out just that one block. Use it to trim or reshape a tree by hand
without felling it.

## The Tree Planting Tool

Right-click the ground to plant a whole tree of the selected species. **Sneak and right-click** to
change species. In survival the tool wears out: each log it places uses one of its 512 uses, and it
needs a second between trees. In creative it never wears.

In the open, the tree **leans and reaches the way you are looking**. Stand on the sidewalk, face
the road and plant, and the tree arches out over the road. Leaning trees keep their canopy above
the street, so nothing hangs into traffic. Each tree comes out a little different, so a planted
row doesn't look copy-pasted: a spreading tree may fork into two leaders, put some limbs lower on
the trunk, or send out side branches.

### Planting next to buildings

The tool grows a tree into the room it has, like a street tree that has grown up against a
building:

- The trunk **leans away from walls**. Next to a building, that wins over the way you are facing.
- Limbs turn toward open space, or are cut short where they cannot, and keep a block clear of
  anything built.
- The crown fills out only into open space, so it meets a wall with a flat, pruned face. It never
  reaches through a wall or grows under an awning or balcony.
- Another tree's leaves do not stop it. Plant a row a few blocks apart and the canopies join into
  one over the street.

If anything was cut back to fit, the tool tells you how many blocks were pruned. It only refuses to
plant when there is no room for the trunk itself.

Plant straight onto mulch, gravel or turf and the trunk goes through it to the ground. Everything
it plants is ordinary blocks, so trim or reshape the tree afterwards if you like (sneak while
breaking, so you take out one block at a time).

| Leaning and spreading | Tall and thin | Palms | Street styles |
|---|---|---|---|
| Southern live oak (with moss) | Italian cypress | Mexican fan palm | Clipped ball-head plane |
| American elm | Ginkgo | Leaning feather palm | Pleached linden |
| London plane | Lombardy poplar | Queen palm | Pollarded plane |
| Honey locust | Slender sweetgum | | |
| Jacaranda | Columnar hornbeam | | |
| California pepper tree | Lemon-scented gum | | |
| Coast live oak | Emerald arborvitae | | |
| Weeping willow | | | |

!!! tip "A hedge on stilts"

    Pleached lindens are clipped into a box that is wide across the way you face. Plant a row of
    them five blocks apart, all facing the same way, and the boxes join into one long clipped hedge
    on bare trunks, the European street style.

### Planting many trees: `/csmtree`

Operators can plant a whole street's trees from one command, keeping their crowns out of the road
and off the sidewalk without filling those spaces with barrier blocks first:

```
/csmtree plant <preset> <x,y,z[,heading][,seed]>;... [options]
/csmtree plantjson {...}
/csmtree presets
```

- **`presets`** lists the tree ids to use as `<preset>`.
- **Spots** are separated by `;`. A spot may be the ground block or the cell above it. Trees are
  planted in order, so a row's canopies join just as when planting by hand.
- **heading** is a compass point (`north`, ...), a yaw in degrees, or `@x:z` to lean toward a
  point. With none, it is drawn from the tree's seed.

| Option | What it does |
|---|---|
| `clear=pattern:height,...` | Keeps that many blocks clear above any block whose registry name matches, for example `clear=somemod:road*:12,somemod:sidewalk*:6`. The trunk's own column is never kept clear |
| `skip=pattern,...` | Full blocks to look through when finding the surface below a cell, such as a kerb |
| `seed=n` | A seed for the call, mixed with each trunk's position, so a re-run grows the same trees |
| `heading=h` | A heading for every spot that has none of its own |
| `best=n` | Tries n seeds (1 to 32) at each spot and keeps the least-trimmed tree |
| `trunkclear=h` | A clean, straight stem with no limbs or leaves below h blocks (0 to 24): a street tree with headroom over a walk |
| `avoid=pattern:length[:both],...` | Keeps sightlines clear in front of matching blocks; `avoid=sightlines` keeps every signal head, crosswalk head, push button and road sign clear |
| `dry` | Plans the trees without placing a block |
| `cells` | Adds every block of every tree to the report |

The last line of the reply is `CSMTREE` and a JSON report for scripts: what was planted, trimmed
or had no room, and for each tree a `spot` that plants that same tree again. At most 256 trees a
call. Chunks a tree reaches into are loaded for the call; chunks never generated are not.
In chat, or from a command block, a report too long for one message goes to the server log instead,
and the reply says so; the server console always gets it whole.

## Around street trees

- **Tree grates** (square and round) and the **mulched tree pit** replace the ground block under a
  tree. The trunk stands on them.
- The **Tree Pit Hoop Fence** goes round a pit and joins up like a fence.
- A **Tree Stake** stands next to a young tree, with its tie reaching over to the trunk; it turns
  to the trunk by itself when you place it. Place one on each side.
- **Hanging baskets** hang on a bracket from a wall or pole, and fit any traffic pole's thickness.

## Plantings

- **Hedges** in boxwood and privet, low and tall, join like fences.
- **Shrubs** (boxwood ball, hydrangea, upright juniper) and **ornamental grasses**.
- **Flower beds**: low bedding flowers on mulch, in four colours.
- **Ground covers**: mulch, pea gravel, decomposed granite and artificial turf, each a thin layer
  you lay on the ground.
- **Planters** in concrete, cedar and corten steel. **Raised beds** join into one bed of any shape,
  walled only round the outside.

### Planting in planters

Planters, raised beds, troughs and the large and round flower pots each take a plant. **Right-click
one with a plant** (a CSM shrub, flower, grass or cactus, a nursery-potted plant, or a vanilla
flower, sapling, fern or mushroom) and it grows out of the soil. Right-click with an empty hand,
or sneak-click, to take it out again. A raised bed or trough takes one plant a block. Breaking a
planter drops its plant, except in creative.

To plant a whole plaza at once, operators can use:

```
/csmparks planter fill <x1 y1 z1> <x2 y2 z2> <plant|mix> [seed]
/csmparks planter clear <x1 y1 z1> <x2 y2 z2>
```

`fill` plants every planter in the box, replacing what was there. The plant is a block name such
as `csm:shrub_lavender` or `minecraft:red_flower:3`, or **`mix`** for a mixed bed. The same box and
seed always give the same mix. `clear` empties them. Nothing is dropped either way. A box may hold
at most 64 × 64 × 64 blocks, and planters in unloaded chunks are skipped.

## The Parks tab

- **Benches and picnic tables.** Place them side by side for a longer one: the legs and arms appear
  only at the two ends. Right-click one to **sit down**, and sneak to get up. A bench seats one
  person a block. A picnic table seats one on each side: you sit on the bench on your side,
  facing across the table.
- **Bins**: a recycling bin, a trash and recycling station, the park trash can and a dog waste
  station.
- **Playground**: the slide, spring rider, swings and teeter totter, and a rubber safety surface to
  go under them.
- **Rubber safety surface** in red, green, blue, black and tan. Each colour comes as:
  - a **thin mat**, laid on top of the ground;
  - a **full block**, which you lay in the ground itself, in place of the dirt or grass;
  - a **slab** and **stairs**, for the edges and ramps.

  Use the full block under playground equipment: a swing, seesaw, spring rider or slide placed on
  it stands at the normal height. On the thin mat it stands a block up. Slabs step the surface down
  to a path, and stairs ramp it up to a raised deck. They turn corners as any stairs do.
- **A pergola**: stand pergola posts at the corners, then fill the top with pergola beams at any
  size. The beams run round the outside and the rafters across.
- **A gazebo**: lay a floor of gazebo deck, stand gazebo posts 3 high at the corners (and at the
  middle of each side for a big one), and run gazebo railings between them, leaving a gap for the
  way in. Then put a **Gazebo Roof** on top of the middle, level with the post tops: the 3x3 roof
  covers a 3 by 3 gazebo, the 5x5 a 5 by 5.
- **Fountains.** Fountain basins join into a pool of any size. Stand a tiered fountain in the middle
  and the pool runs right up to it. There are also water bubblers, a bird bath and flower pots.
- **Irrigation.** The **Irrigation Controller** is a wall box that sends out a redstone signal
  from 5 to 7 in the morning. Right-click it to switch the manual override on or off. Run redstone
  from it past **Pop-Up Sprinklers**: each one rises and sweeps a jet of water while the line
  beside it is powered. A **Backflow Preventer** finishes the job.

## Ziplines

A rideable cable between two anchors, for parks, adventure courses and atriums. Both anchors are
in the Parks tab.

### Stringing a line

1. Set a **Zipline Anchor (Launch)** (green collar) where riders start, on a post, a wall top or a
   platform edge.
2. Set a **Zipline Anchor (Landing)** (red collar) where they get off, lower down, with a floor
   to land on.
3. With the **Zipline Linker**, click the launch anchor, then the landing anchor. Chat says how
   long the line is and how far it drops.

**Sneak-click either anchor with the linker** to take its line down. Breaking either anchor takes
it down too.

The linker refuses a line, and says why, when:

| Refusal | Fix |
|---|---|
| Longer than the longest allowed (128 blocks unless the server changed [`maxLength`](../getting-started/configuration.md#zipline)) | Add a platform halfway and use two lines |
| The anchors are too close together | Move them further apart |
| Blocked: a rider would hit something | Clear the path. A rider hangs about 2.5 blocks under the cable |
| No landing platform within 4 blocks under the end of the line | Build a floor under the landing anchor |

A line may rise or run level: the trolley pulls itself along.

### Riding

**Right-click the launch anchor with an empty hand.** You hang from a trolley and run down the
line, faster on a steep line (up to about 14 blocks a second), and brake to a walk before the
landing, where you are set down on the floor facing on. You can't let go until you are over the
landing. If someone is ahead of you, wait until they are clear. The anchor also refuses if
something has been built across the line, or the floor under the landing has gone, since it was
strung; if the landing anchor itself has gone, the line comes down.

Right-clicking a landing anchor tells you where its line comes from.

**Line lights.** Sneak-right-click a launch anchor with an empty hand to string warm lights along
its cable, or to turn them off again.

### From a command

Operators can string lines from a script or command block:

```
/csmzipline link <launch x y z> <landing x y z>
/csmzipline unlink <x y z>
/csmzipline lights <launch x y z> <on|off>
/csmzipline info <x y z>
```

`link` makes the same checks as the linker. Both anchors must be loaded. The longest line and the
speeds are server settings: see [zipline](../getting-started/configuration.md#zipline).

## Survival

Everything here is made in the **CSM Fabricator**. It takes what a thing is made of:

| Block | Costs |
|---|---|
| Logs | Planks, more for a wider log |
| Leaves | Vanilla leaves |
| Plantings | Saplings, grass or flowers |
| Wooden furniture | Planks |
| Metal pieces | Sheet metal and fasteners |

The Tree Planting Tool is crafted from an iron shovel, a sapling and bone meal. The Zipline Linker
is crafted from two iron ingots, two leads and a fastener kit.
