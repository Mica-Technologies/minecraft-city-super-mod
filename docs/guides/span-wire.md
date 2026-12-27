# Span Wire

A messenger cable strung between two poles, with signals hanging from it at the height the cable
actually reaches — not at whatever height the block grid happens to offer.

## Setting up a signal on a span

Build it in this order. **Mounts must exist before you string**, because a span adopts the mounts
it can find at the moment it is strung.

<figure markdown="span">
  ![A span wire between two poles carrying five signal assemblies of different heights, with a lower tether below them](../assets/img/span-wire-assemblies.png){ loading=lazy }
  <figcaption>A finished box span. Five assemblies of different depths on one wire, the tether passing under all of them.</figcaption>
</figure>

**1. Put up two poles.** Anything works; the demos use vertical traffic poles. Leave enough height
that the mounts can sit a block or two below the anchors — the cable sags away from the line
joining them, so a mount level with the anchors ends up *above* the cable everywhere in between.

**2. Place a Span Wire Anchor** near the top of each pole, on the side facing the other pole.

**3. Hang your mounts** under where the cable will run:

- **Wire Mount** — one signal head.
- **Signal Cluster Hanger** — a cluster of heads on one frame.

**4. Put the signal heads in place**, in the block directly below each mount. For a cluster, in any
of the nine blocks under and around the hanger.

A road sign can hang from a mount too, either on its own or under a head. It sets itself back in
its block so the drop lands on its post and it lines up with the signal housings, and that happens
as soon as the mount is there — the sign, the head and the mount can go in in any order.

**5. Take the Span Wire Tool** and right-click one anchor, then the other. The tool reports what it
found:

```
Span wire anchored at (-192,11,-1476). Click the far anchor to string it.
Span strung: 4 hangers, 0.85 block sag at midspan.
```

**Read the hanger count.** That is how many mounts the span adopted. If it is lower than the number
of mounts you placed, one of them is not under the wire — check its height. A mount that already
hangs from another span stays on that one; the message names it. Give each cable its own mount where
two of them cross.

!!! tip "Adding a mount later means re-stringing"

    A *mount* added to a finished span sits under the wire unattached until you right-click both
    anchors again. Adding or removing **signal sections** is different — the span notices those on
    its own and re-hangs its tether to suit, with no re-string.

**6. Optionally, add a lower tether** — see [The box span](#the-box-span) below.

### Aiming the heads

Each head keeps its own facing, so aim them individually with the Signal Head Configuration Tool.
Nothing about the span forces heads to agree, which is the entire point of a diagonal crossing an
intersection with approaches on several sides.

### Wiring them up

The cable is **decoration**. It carries no power and no signal. Link the heads to a controller
exactly as you would on a pole or a mast arm — see [Traffic Signals](traffic-signals.md).

## What you get

Signals **rise to meet the cable** rather than sitting on their block. The cable is solved as a real
catenary, so a head near midspan hangs lower than one near an anchor, and the hardware follows: a
mast down to the housing, a clamp on the messenger, a saddle, and the coiled slack conductor with a
pigtail running back into the mast.

Backplates follow their head, so a plate stays framed around a signal that has risen, and their
retroreflective bands pick up light after dark the way the real tape does.

<figure markdown="span">
  ![Span wire signals at night, the yellow retroreflective bands around their backplates glowing](../assets/img/span-wire-retroreflective-night.png){ loading=lazy }
  <figcaption>The same hardware after dark. The bands are drawn as retroreflective rather than lit, so they read without turning the plate into a lamp.</figcaption>
</figure>

## Stacked signals and add-ons

A signal is often more than one block: a three-section head with a single-section add-on bolted
under it, a doghouse main over its secondary, a through head with a double-arrow add-on a block
below across a gap. Build these exactly as you would on a pole — the span treats the whole stack as
one signal.

<figure markdown="span">
  ![A box span seen from below, its tether passing beneath five signal assemblies of differing depths](../assets/img/span-wire-addons.png){ loading=lazy }
  <figcaption>Seen from underneath. The tether hangs below the <em>deepest</em> assembly on the span, and every head gets a tie down to it — long ones for the short heads, short ones for the tall.</figcaption>
</figure>

- The whole stack **rises together** onto the cable. Sections stay bolted to their head.
- A box span's tether measures itself against the **deepest** assembly on the span, so it passes
  under all of them rather than through the tallest. It measures where the heads actually hang,
  so heads that have risen to a flush mount get a tether just under them, not one left down at
  their blocks.
- **Add or remove a section at any time.** The span re-measures and re-hangs its tether without
  being re-strung. Switching a mount between flush and extending mast re-measures too.

!!! note "How far a stack can reach"

    Two blocks below the head under the mount — which covers an add-on bolted straight on, or one a
    block down across a doghouse gap. A body further away than that does not ride up onto the cable
    with the rest, so it is not treated as part of the assembly either.

## Diagonals

<figure markdown="span">
  ![A span wire strung diagonally between two poles, with signal heads on it facing different ways](../assets/img/span-wire-diagonal.png){ loading=lazy }
  <figcaption>A 45° span. The heads on it face independently — each one is aimed at its own approach, not at the cable.</figcaption>
</figure>

Spans do not have to run along an axis. A cable strung across an intersection at 45° works, and the
hardware follows it: the clamp sits square to a skewed messenger, and heads on it can face **any direction independently** —
which is the whole point of a diagonal crossing an intersection with approaches on several sides.

## Clusters

<figure markdown="span">
  ![A four-wide signal cluster mount carrying heads that face two different directions](../assets/img/span-wire-cluster.png){ loading=lazy }
  <figcaption>A four-wide cluster: two heads facing the camera, two facing away, all on one bracket under one mast and tied at the bottom.</figcaption>
</figure>

A Signal Cluster Hanger carries a cluster of heads from one point: a back-to-back or side-by-side
pair, a 3-way, a 4-way, or a head with an add-on beside it. Place it in the block above the middle
of the cluster. It picks up every head in the nine blocks under and around it, by itself.

- Heads on a cluster **need not face the same way.** A cluster covering a side road and a main
  approach is a real arrangement and is what a cluster is for.
- The heads **stay where you placed them.** The frame reaches out to each one, and the mast comes
  down at the frame's middle.
- Heads on a cluster hang **level with each other** rather than each tracing the cable, because a
  frame is rigid.
- A thin tie joins the bottoms of the housings, which is what stops them swinging independently.
  Heads of **different depths** are handled: the tie runs under the deepest one, and a lower head
  gets a longer drop.
- The hanger also works **under a mast arm**, or under anything solid, with no span at all.
- Its colour is any signal body colour: sneak and right-click with an empty hand, use the Signal
  Head Configuration Tool in its body colour mode, or use the *Hanger Colour* row in the options
  screen.

!!! note "The old Signal Cluster Mount"

    The earlier Wire Mount (Signal Cluster) block is retired. Any already placed turns into a
    Signal Cluster Hanger by itself shortly after its area loads, keeping its span, tether and
    mount settings, in Battleship Gray to match the old steel.

## The box span

<figure markdown="span">
  ![A diagonal box span: a messenger cable above and a tether cable below the signals](../assets/img/span-wire-box-span.png){ loading=lazy }
  <figcaption>A box span on a diagonal run — messenger above carrying the weight, tether below holding the heads square.</figcaption>
</figure>

A second, lower tether cable running parallel to the messenger, tying the bottoms of the heads
together. Real installations use one to stop heads twisting in wind.

Turn it on from **any mount's options screen** — it is a property of the whole span, not of one
mount.

Place a second pair of anchors lower on the same poles and the tether dead-ends on them, at the
height you put them. You can add them before or after stringing; the span picks them up as soon as
the pair exists. Without them the tether hangs at a height derived from what is on the span, which
is the fallback rather than the intent.

!!! warning "Anchors override the automatic height"

    Lower anchors say *put the tether here*, and the span obeys. Place them too high for the
    tallest assembly on the wire and the tether will cut through it. Either lower the anchors, or
    remove them and let the span work the height out for itself.

The tether is strung far tighter than the messenger, because the messenger carries the weight and is
allowed to sag while the tether only has to stop things turning.

## The mount options screen

Right-click a mount with anything other than the Span Wire Tool:

| Setting | What it does |
|---|---|
| **Mount Style** | Flush to the wire, or an extending mast |
| **Conductor Coil** | None, one side, or both sides |
| **Signal Side** | Shifts the whole span sideways so it lines up over the signal housings, which do not sit on their blocks' centre lines. Auto follows the signals |
| **Lower Tether** | None, or box span |
| **Cable Sag** | How far the messenger droops: taut (2.5%), standard (5%), relaxed (8%) or loose (12%) of the span length. Applies to the whole span. A tauter cable can end up passing below a mount that sat under it before; the screen's status line says so |
| **Hanger Colour** | The cluster hanger's hardware colour. Only shown on a Signal Cluster Hanger |

## Things worth knowing

- **The cable is purely visual.** It carries no power and has no collision. Signals are wired the
  way they always were.
- **There is no Immersive Engineering dependency.** The span wire is CSM's own implementation.
- **A back-guy is optional**, not automatic. Nothing runs from a pole to the ground unless you put
  it there.
- **A mount above the cable draws nothing.** That is a placement error being reported rather than
  hidden — move the mount below the wire.
