# Bridge Cables

Stay cables, suspension main cables, hangers and rope, strung between anchor blocks at any
angle, up to 512 blocks apart. They come with **CSM: Roads & Traffic** and sit in the **Traffic Accessories** tab,
right after the span wire tool. Use them for a cable-stayed bridge, a suspension bridge or the
hangers of a tied arch.

Cables are purely for looks: they have no collision, and a cable passes straight through anything
in its way.

## The pieces

| Block or item | What it is | Which way it faces |
|---|---|---|
| **Bridge Cable Socket** | A stay's socket on a pylon face: a bearing plate and a boss the cable leaves from | Away from the face you place it against (any of six ways) |
| **Bridge Cable Clevis** | A forked clevis and pin, for an open end such as the underside of an arch | Away from the face you place it against (any of six ways) |
| **Suspension Cable Saddle** | Sits on a suspension tower; the main cable passes over it in a groove | The way you face as you place it: the groove runs that way |
| **Bridge Cable Deck Anchor** | Sits on top of a deck edge beam, where a stay or hanger comes down | The way you face as you place it |
| **Bridge Cable Tool** | The item that strings a cable between two clicks | |

The anchor you click first **owns** the cable and draws it. The other end can be another anchor or
any block at all; a cable that ends on an ordinary block ends on top of it.

## Stringing a cable

Hold the **Bridge Cable Tool**:

1. **Right-click the anchor** that should own the cable. Chat confirms the start and the kind of
   cable you are about to string.
2. **Right-click the anchor or block** the cable runs to. Chat says what was strung and how long it
   is. If the first anchor is more than 512 blocks away, or its area is no longer loaded, the tool
   says so and you start again.

The tool strings one of five presets. **Sneak + right-click** anything that is not an anchor, or
sneak + use the tool in the air, to step to the next one:

| Preset | Shape |
|---|---|
| **Stay cable** | Straight. White, 4 px thick |
| **Main cable (10% sag)** | A suspension curve sagging a tenth of its span. Galvanized, 8 px |
| **Main cable with hangers every 5 blocks** | The same, with a vertical hanger dropped every 5 blocks to the deck below |
| **Hanger** | Straight, thin (2 px). Use it between two anchors, for an arch |
| **Rope (4% sag)** | A gently hanging rope, 2 px |

Other things the tool does:

- **Use it in the air** (not sneaking) to drop a half-made link and start again.
- **Sneak + right-click an anchor** to remove every cable that anchor owns.
- Linking A to B removes any B-to-A cable, so a cable is never drawn twice.
- An anchor owns at most **16 cables**. A pylon socket can carry several stays: click the same
  socket once for each.

## How the cables hang

- **Stays and hangers** are straight lines.
- **Main cables** sag the set amount below the straight line between their ends at the middle,
  whatever the difference in height between the ends.
- **Rope** hangs under its own weight.
- **Automatic hangers** (on a main cable or rope with hangers set) fall straight down to the first
  deck anchor, or the first solid block, below them. Water and plants don't count. A deck you build
  after the cable gets its hangers within a couple of seconds.
- If the block at a cable's far end is gone (the far anchor was broken, or that part of the bridge
  isn't built yet), the cable is hidden, not deleted: it comes back as soon as something is there
  to hold it.

## Fine-tuning with /blockdata

Thickness, colour, exact sag, stripes, an LED strip and hanger spacing are set with `/blockdata` on
the **owning** anchor. Each command like this one **adds** a cable, or **replaces** the one already
running to the same block:

```
/blockdata ~ ~ ~ {target:[0,64,30],style:"stay",thick:6,color:"white",stripes:"blue",led:"blue"}
```

| Key | Values | Default |
|---|---|---|
| `target` | Where the cable runs to, `[x,y,z]` | |
| `dx`, `dy`, `dz` | The same, relative to the anchor (used when there is no `target`) | |
| `style` | `"stay"`, `"main"`, `"hanger"`, `"rope"` (also `"suspension"`, `"suspender"`, `"net"`) | `"stay"` |
| `thick` | Pixels, 1 to 16; 2, 4, 6 and 8 look best | stay 4, main 8, hanger 2, rope 2 |
| `color` | `white`, `light_grey`, `galvanized`, `black`, `red`, `international_orange`, `blue`, `yellow`, `green`, or `#rrggbb` | stay white, the rest galvanized |
| `sag` | Blocks (`6`), or a share of the span as a string (`"8%"`) | main `"10%"`, rope `"4%"` |
| `stripes` | A colour: two spiral stripes wound round the cable | none |
| `led` | A colour: an LED strip along the top, always lit | none |
| `hangers` | Main and rope only: a hanger every N blocks | none |
| `hangerThick` | The hangers' thickness in pixels | 2 |
| `hangerColor` | The hangers' colour | the cable's |
| `remove` | `[x,y,z]`: removes the cable running to that block | |

Some more examples:

```
/blockdata ~ ~ ~ {target:[-1320,111,-2300],style:"main",thick:8,color:"international_orange",sag:6,hangers:5}
/blockdata ~ ~ ~ {remove:[0,64,30]}
/blockdata ~ ~ ~ {cables:[]}
```

The last one removes every cable the anchor owns. Setting `cables:[{...},{...}]` replaces the whole
list at once, each entry taking the keys above.

!!! tip "Cables survive copy and paste"

    An anchor stores its cables relative to itself, so a bridge copied and pasted elsewhere (with
    a structure block or a world editor) keeps its cables.

## Things worth knowing

- Breaking the **far** anchor only hides a cable; the owner still remembers it. Remove a cable for
  good by sneak-clicking the owner with the tool or with `remove:[x,y,z]`.
- A cable takes its light from its owning anchor all the way along. At night, a stay running from
  a lit pylon into a dark deck stays as bright as the pylon end.
- The LED strip is always on; nothing switches it.
- Cables are drawn out to your view distance, so a whole bridge stays visible from far away, and
  they are cheap to draw.

See [Traffic Accessories](../reference/traffic-accessories.md) for the blocks' stats.

## Survival

The four anchors are made at the **CSM Fabricator**, like the rest of the Traffic Accessories tab.
The Bridge Cable Tool has no crafting recipe. See [Survival & Crafting](survival-and-crafting.md).
