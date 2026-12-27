# Span Wire System

Wire-span mounting for traffic signals: a messenger cable strung between two poles, with signal
heads, signs and hardware hanging from it at the height the cable actually reaches rather than at
whatever height the block grid offers.

Everything lives in `trafficaccessories/spanwire/`.

---

## What a span is made of

```
   ANCHOR                MOUNT       MOUNT       MOUNT                ANCHOR
  (pole side)                                                       (pole side)
      ●━━━━━━━━━━━━━━━━━━━━●━━━━━━━━━━━━●━━━━━━━━━━━━●━━━━━━━━━━━━━━━━━━━━●   messenger
      ┊  segment owned      ┊            ┊            ┊   segment owned    ┊
      ┊  by left anchor     ╪            ╪            ╪   by mount 3       ┊
   thimble               clamp        clamp        clamp              thimble
   (+ optional guy)     + coils      + coils      + coils          (+ optional guy)
                           │            │            │
                         [head]      [head]       [sign]
                           │            │            │
      ──────────────────────────────────────────────────────────────────    tether (box span)
```

* **Anchors** (`spanwireanchor`) terminate the span on a pole. Two of them define it.
* **Mounts** are the existing `tlitehorzwiremount` / `tlitevertwiremount` blocks, plus
  `signal_cluster_hanger` for a cluster of heads and `spanwiredisconnectbox` for the break-out box.
  All of them share one tile entity type's behaviour. The old `spanwireclustermount` is retired
  into the hanger (see "Clusters: the signal cluster hanger" below).
* **Guy anchors** (`spanwireguyanchor`) sit on the ground behind a pole. A back-guy is
  **optional and explicit** — see below.
* The **span wire tool** (`spanwiretool`) links two anchors. Mounts between them are found
  automatically.

**A mount hangs from one cable.** Where two spans cross, the second passes over a mount the first
already has, looks further down that column for one of its own, and says so in chat. A span is told
apart by its two anchors (`SpanWireManager.isSameSpan`), and changing or removing one never touches
a block that is on another.

## Using it

| Action | How |
|---|---|
| String a span | Click one anchor with the tool, then the other |
| Remove a span | Sneak + click either anchor |
| Plain or box span, when stringing | Sneak + click anything that is not part of a span, then link |
| Add or remove the tether afterwards | Mount screen, *Lower Tether* |
| Check a mount | Click it with the tool — reports its drop against its style's limit |
| Configure a mount | Right-click it with anything but the tool |
| Add a back-guy | Click an anchor with the tool, then a ground anchor |
| Remove a back-guy | Sneak + click the ground anchor |

A mount's screen carries mount style (flush or extending mast), conductor coil (off, one side,
both), signal side, lower tether and cable sag, plus one extra row by mount type: hanger colour on
a signal cluster hanger, cluster width on the retired cluster mount. The rows are a per-tile-entity
list in `SpanWireMountConfigGui`, so new `SpanWireMountConfigAction` values are appended and never
reordered (the packet sends the ordinal).

Signal side, lower tether and cable sag apply to the **whole span**, not the mount they are set
from. The wires are single runs; a per-mount answer would let them zigzag, exist along only part
of their own length, or droop by two different amounts at once.

**Cable sag is chosen from presets, not typed.** `SpanWireSag` carries four: taut (2.5%), standard
(5%, the solver's default and what real signal spans are strung to), relaxed (8%) and loose (12%).
Each is stored as the slack that produces it, through `slack = 1 + (8/3) * sag^2`, because slack
is what the catenary solver takes and sag is what a builder can see. The standard preset returns
`DEFAULT_SLACK` exactly rather than the formula's answer, so every span strung before the option
existed reads back as standard. Changing the sag re-applies the span, which re-solves every
mount's drop and every head's rise, and then re-measures a box span's tether against the moved
heads. A mount left above the cable by a tauter setting is reported by its own screen, the same
as one built too high.

## The back-guy is optional, and that is a correction

An earlier version ran a guy automatically: an anchor searched the blocks below itself and guyed
down to any ground anchor it found. It was wrong, and worth recording as a shape of mistake rather
than a one-off. A signal span is hung pole to pole and a guy is the exception, so deriving one
from "is there a ground anchor nearby" put a wire on nearly every installation that should not
have had one — and the builder had no way to say no short of moving the block.

The pairing is now made explicitly with the tool, and nothing creates one on its own.
`SpanWireGuyFinder` no longer finds anything; what is left of it is the range check the tool
validates against and the cleanup that drops a guy when its ground anchor is broken. Those two
share one definition of "in range", deliberately: because the tool refuses a pairing outside the
box, a bounded sweep at break time cannot miss one.

The general lesson: deriving a *decoration* from proximity is not the same as deriving a
*constraint* from it. Geometry can be inferred. Whether the builder wanted a wire cannot.

## Hardware meets the housing, not the visor

A signal head is not centred in its block. Its body sits at the back and the visors hang off the
front, so hardware coming straight down the block's centre line lands on the top visor —
conspicuously, since that is the lens a driver looks at.

`ISpanWireHangable.getSpanHardwareOffset` lets the payload say where its hardware should meet it.
Signal heads answer with `TrafficSignalBoundingBoxHelper.BODY_CENTRE_SETBACK` backwards along
their facing; that constant is derived from the same model numbers the bounding box is built
from, so re-proportioning a signal moves the drop with it. Everything else returns zero, which is
why zero is the default.

The offset is taken up by **a short arm at the top of the mast, not by leaning the mast across**.
Leaning is the obvious implementation and is wrong: the setback is fixed but the drop is not, so
a mount sitting close under the cable — most of them, near midspan — would lean about forty
degrees. An upright mast with an offset arm at the clamp is also what the real hardware looks
like.

**The two offsets are measured from different origins, and that is load-bearing.** The cable sits
at the *span's* offset from the block centre line; the mast foot sits at the *payload's*. So
`getHardwareFootPoint` is built from the raw `SpanWireDefinition.attachPoint`, **not** from
`getAttachPoint`, which is already shifted by the span. Adding one to the other applies the setback
twice and stands the mast off the back of the housing — which is exactly what happened once the
span's own default started following these same payload offsets.

Kept separate, the geometry corrects itself: when span and payload offsets agree, which is what
`AUTO` arranges, the offset arm has zero length and the mast is plumb. When they do not, a head
that takes the rise also slides the rest of the way under the clamp (`getPayloadSlide`).

**The foot is where the payload rests; the mast is drawn where it ends up.** `getHardwareFootPoint`
is the resting foot, and the slide is measured from it, so it can never include the slide itself.
The renderer draws the mast and the tether tie on `getDrawnFootPoint` instead: the resting foot
plus the slide, plus the head's hand-placed nudge. Drawing on the resting foot stood the mast where
the head would have been, beside the housing, with an arm out to the clamp (#270). It showed on
every span carrying heads facing opposite ways -- no one Signal Side sits over both, so one pair
slides the whole setback. The arm remains only for a payload that does not move (a sign, an
extending mast), where the gap it bridges is real.

The nudge reaches the mount through its own question, `ISpanWireHangable.getSpanHandOffset`, and
never through `getSpanHardwareOffset`: the slide would be measured from a nudged foot and undo the
nudge, putting the head back under the clamp whatever the builder asked for. A cluster keeps its
mast on the bracket (`getDrawnFootPoint` is its resting foot), since its heads slide onto the bar.

**Anything with a fixed block model needs the same treatment.** An anchor's eyebolt is drawn by a
JSON model, identical for every anchor in the world and sitting on the block's centre line, so once
the span runs to one side of that line the cable dead-ends *beside* the eyebolt rather than through
it. `emitOffsetLink` closes the gap with a short shackle — the real hardware for exactly this, a
fitting taking up the difference between a fixed plate and where the wire has to land. It draws
nothing when the span runs down the centre line.

The other blocks avoid the problem in their own ways, worth knowing before adding a fifth: a
cluster mount hides its model entirely once linked, and a disconnect box carries no payload, so its
foot is already on the block centre line and the mast's own arm absorbs the offset.

## The five things worth knowing before changing any of it

**1. Mounts go *below* the cable, never above.** Hardware hangs downward from a clamp, so a mount
above the messenger cannot be reached by anything. A mount left level with its anchors is
therefore *wrong*: the cable sags away from the line joining them, so it ends up above the cable
everywhere except at the anchors. At the default 5% sag a builder wants mounts about a block below
the anchors on a 20-block span. `SpanWireDefinition.cableDropAt` returns this signed — positive is
buildable, negative is a placement error — and the link tool reports the two cases separately
because they need opposite corrections.

**2. The messenger is one smooth catenary.** It does not kink at mounts. What looks like a kink in
photographs is the lashed conductor coiled up at the clamp. `SpanWireCatenary` solves
`y = a·cosh((x−x₀)/a) + y₀` by Newton iteration; `DEFAULT_SLACK = 1.0066` gives a 5% sag and holds
that ratio at *every* span length, so it never needs re-tuning for a wider intersection.

**3. Everything derived from a span is computed when the span changes, never per frame.**
Minecraft asks every visible tile entity for its render bounding box every frame, and the renderer
needs the solved curve on top of that. `AbstractTileEntitySpanWireAttachment` solves once in
`onSpanChanged` and caches the cable, the tether, the attach point, the parameters and the bounds.
A Newton solve per attachment per frame would be invisible until someone built a corridor of them.

**4. Each attachment draws only its own piece of cable**, from itself to the next attachment.
That keeps each tile entity's geometry to the gap between two mounts, so culling and chunk
unloading degrade a long span gracefully instead of taking all of it away with one chunk. Every
piece is a slice of the same solved curve, so the joins are exact.

**A span stays in view as long as its signals do, and then as far as its own cable reaches.** The
attachments once fell through to vanilla's `getMaxRenderDistanceSquared`, 64 blocks, while every
signal head draws to 128 — so between those two distances the heads hung from nothing. The cut-off
now builds on `AbstractTileEntity.LONG_RANGE_RENDER_DISTANCE`, the one constant every long-range
tile entity in the mod returns, so the two cannot drift apart again. It then adds the distance
from the block to the far corner of what it draws, because vanilla measures the cut-off to the
tile entity's block and an anchor draws the whole run out to the first mount: twenty blocks or
more on a wide intersection. Without the reach, an anchor just past the limit dropped a segment
whose far end, and the head hanging there, were well inside it.

**A segment that leaves its owner's chunk section is a global renderer.** Vanilla draws an ordinary
tile entity only while its 16-block section is visible, before it looks at the render box, so a long
segment vanished whenever its anchor's section was behind the camera or a building.
`SpanWireCableRenderer.isGlobalRenderer` answers true when the box reaches past that section; it is
then frustum-tested on the box alone. Vanilla asks when it rebuilds the section, which every sync of
an attachment causes, so do not give these tile entities a `getBakedModelKey` that skips it.

**5. This package knows nothing about signals or signs, and must not learn.** The payload calls
in — `SpanWireHangOffset.computeFor` for a vertical offset, `hangsFromSpan` for a yes/no — never
the other way. A new kind of hangable thing implements `ISpanWireHangable` and needs no edit here.

## How a payload hangs

Three different mechanisms, because three different kinds of block can hang:

| Payload | Mechanism | Why |
|---|---|---|
| Signal heads | Sub-block vertical offset via `getSignalYOffset`, cached on the head's tile entity until the hanger, its span or the head changes (`SignalMountEpoch`, see TRAFFIC_SIGNAL_SYSTEM.md "When a mounting is read again") | Fully TESR-drawn, so it can move a fraction of a block. The hitbox follows for free through `TrafficSignalBoundingBoxHelper`, and covers and mount kits follow because they read the same hook |
| Signs | The existing **setback** mode, triggered by `hangsFromSpan` | A sign is a plain block model and *cannot* take a sub-block offset. Setback was built for wall and pole mounting, but the shift it produces is exactly what a span needs. One change in `AbstractBlockSign` covers all 472 signs |
| Preempt detector and confirmation lights (`*_span`, #321) | As a sign: whole-block height, the drop down to `getSpanHangerTopY` (the top of the cell, where each device's own hanger pipe ends) | Plain block models like a sign, but powered, so the mount keeps its conductor coil. `IPreemptSpanHung` in `trafficaccessories`; see `TRAFFIC_SIGNAL_SYSTEM.md`, "Span wire versions" |
| Boxes and anything new | A strap drawn from the mount, via `ISpanWireHangable.needsSpanHangerStrap()` | Nothing of its own to line up; the strap is what stops it reading as floating |

**The sign's span check runs in front of its setback cache, not behind it.** `AbstractBlockSign`
caches the setback answer per position and drops the entry on a neighbour change at the sign. That
is fine for the signal-arm cases the cache was built for, which are all adjacent, but a mount can
be up to `MAX_SEARCH_UP` blocks above its sign — sign under head under mount is the everyday
arrangement — and placing, breaking or stringing that mount notifies the head, never the sign. The
entry then held a `false` from before the mount existed, and the sign hung forward of the head's
housing with the drop coming down behind it, until some unrelated neighbour change happened to
touch it. So `hangsFromSpan` is asked live on every call, ahead of the cache; it is three tile
entity lookups and a hash lookup, cheaper than the back-to-back check that already runs uncached
beside it. `TileEntitySpanWireHanger.onLoad`/`invalidate` mark the column below for a render
rebuild for the same reason, since a block placement's own render update reaches one block, not
three.

**Every payload hangs from one central drop.** Two earlier attempts are worth recording, because
both looked reasonable and neither survived contact:

* A short strap drawn down from the mast foot. It was *invisible* — the foot sits three quarters of
  the way up the payload's own block, so the strap ran entirely inside the sign it was meant to be
  holding. Geometry that is drawn but never seen looks identical to geometry that was never drawn,
  and no build catches it.
* A pair of drops with a bar across the top, on the theory that a wide panel on one pin reads as
  balanced rather than hung. In game two poles straddling a sign read as scaffolding. One centre
  drop, reaching the payload's own top, is what it should have been.

What a payload *does* still change is whether its mount shows coiled conductor.
`needsSpanConductorFeed()` is true by default, since most of what hangs from a span is powered, and
false for signs: the coil is surplus conductor left from dropping power into the thing below, so on
a sign — bolted to the wire and wired to nothing — it is hardware for a circuit that does not
exist.

**Stringing a span fires no block change at a payload's own position.** `setSpan` therefore calls
`notifyNeighborsOfStateChange`, which is the vanilla path a sign's setback cache already listens
on. Without it, a sign placed before the link keeps a stale answer forever.

## A linked mount stops drawing its own bracket

The bracket in `tliteverticalwiremount` / `tlitehorizontalwiremount` is the decorative mount these
blocks have always been. Once a mount is on a span the renderer draws the real hardware, so the
old bracket is a second bracket in the same place — and it hangs into the block below, where a
signal that has risen to meet the cable now is, showing through the lens as a **black square**.

`BlockSpanWireHangerMount.LINKED` is a `PropertyBool` set only in `getActualState`, so block
metadata still holds nothing but the facing and existing builds are bit-for-bit unchanged. The
blockstate maps `linked=true` to `shared_models/span_wire_hidden`, a model with no elements.

The **disconnect box deliberately has no such variant**: its model *is* the object hanging on the
wire, so it must keep drawing when linked. That distinction lives in the blockstate JSON, not in
code — a new mount block opts in or out by what its own blockstate says.

## Clusters: the signal cluster hanger

The cluster block is now the **signal cluster hanger** (`signal_cluster_hanger`), which hangs from a
span, a mast arm or anything solid, claims the heads in the 3x3 columns below it and draws its
frame in any signal body colour. How it works is in `TRAFFIC_SIGNAL_SYSTEM.md`, "Signal cluster
hanger".

The original `spanwireclustermount` (a straight bar along the cable, two to four heads, width set
by hand, steel only) is **retired** into it. It sits in `CsmTabRoadsHidden` with the
hanger as its `ICsmRetiringBlock` replacement, so a placed one becomes a hanger on a random tick.
`BlockSpanWireClusterMount.configureReplacement` runs its NBT through
`TileEntitySignalClusterHanger.fromRetiredClusterMountNBT` (span, tether, mount and coil style
kept; width dropped; colour Battleship Gray for the old steel) and then re-applies the span to
every attachment, because the swap's `breakBlock` has just dropped the mount out of it. Heads
under a retired mount stop sliding onto its bar and the frame reaches them where they are; a
fourth head two columns along a width-4 bar is outside the 3x3 footprint and is left unclaimed.

The hanger is built on the cluster mount's tile entity (`TileEntitySignalClusterHanger extends
TileEntitySpanWireClusterMount`), so the sections below still describe machinery it uses: the mast
foot (the hanger moves it to its frame hub), the clamp, the lower tie and the zero rise. The bar
along the cable, its width and the slide are the retired block's alone.

## A cluster hangs from the middle of its bracket

The mast comes down at the **middle of the bar**, not on the mount's own block.

That is not where the block is, and it cannot be. Coverage for an even-width cluster is this column
and the next one along -- `-(clusterWidth - 1) / 2` truncates to zero in Java, and there is no half
column to sit on anyway -- so a two-head cluster's bar runs from the block forward and its middle is
half a block along. Drawing the mast on the block put it at one end, which reads as a bar bolted to
the side of a mount rather than as something hanging from a mast.

The bar cannot move instead: its drops have to land on the heads that are actually there. So
`getHardwareFootPoint` is overridden to stand the mast on `getBracketCentreOffset`, and it stops at
the bar rather than reaching down to a payload the way a single mount's does -- from the bar it is
the drops that carry the heads.

**Which columns the bar spans is one answer, `getBracketColumns`**, occupied where anything hangs
and covered where nothing does. Both the bar and the mast standing on it ask for it, so the mast
cannot end up centred on a different bar than the one drawn.

### The clamp grips above the mast

Once the mast moved, the arm at the top reached back along the wire to wherever the clamp still was.
Fixing that turned out to matter for **every** mount, not just clusters, and it lives in the base
renderer.

The offset between a block and its payload has two parts, and only one of them is real hardware:

- **Across** the cable is genuine. The messenger runs down the span's centre line and a housing sits
  to one side of it, so something has to reach across. That arm stays.
- **Along** the cable is not. A head is set back along the way it faces, which puts its housing
  further down the span, and clamping at the block's own parameter left a stub of pipe lying on the
  messenger reaching out to meet it.

`cable.parameterAt(foot.x, foot.z)` projects the mast foot onto the span, which drops the
along-cable part and keeps the across-cable part. A mount that lines up under the wire now clamps
straight above itself; one that does not still gets its arm.

### The lower tie bar

A cluster draws a thin bar joining the bottoms of its heads, which real ones have and which is what
stops two heads on a common bracket swinging independently.

It is drawn at the height the payload already reports for a box span's tether, because both are
asking the same question -- where is the underside of the housing. Nothing is drawn for a single
head, or where no head reports a height: a guessed one would put a bar through the lenses. It runs
between the outermost heads rather than past them; the top bracket overhangs because it has to look
like it is carrying them, but this one is a tie between housings and stops at the ones it ties.

That overhang is `0.09`. It was `0.4` -- most of a half block past the last head at each end, which
read as a bar sized for heads that were not there.

## Payloads on a cluster bracket do not rise

A cluster bracket is rigid and hangs at a fixed height under its mast, so everything on it sits
level with everything else on it — which is what a real cluster looks like. `SpanWireHangOffset`
therefore returns zero for a clustered payload, the same as it does for an extending mast.

This is not a nicety. The clearance is tiny: a head one block down reaches 0.5 above its own
block, and the attach point is 0.75 up, so `BRACKET_BELOW` has about a quarter of a block to work
in. Letting the heads rise drove their tops straight up through the bracket that is supposed to be
carrying them, and the bar came out across the lenses.

## Sideways alignment

Signal housings do not sit on their blocks' centre lines, but a cable strung between two block
centres does. `SpanWireSignalSide` (CENTRED / LEFT / RIGHT, `OFFSET` = 0.3125) shifts the **whole
span** — messenger, tether, masts, clamps, thimbles, guys — through
`SpanWireDefinition.attachPointOn`. The static `attachPoint` remains the raw block centre that
geometry is defined against.

It is stored **on the span**, not per mount, because the wires are single runs and a per-mount
answer would let them zigzag. The screen resolves the relative side to a compass direction for the
span it is on, because "left" is not something a builder can act on while standing under a wire.

**The default is `AUTO`, and it measures rather than guesses.** Which way to shift cannot be
derived from the span — it depends which way the heads face, which this package does not know —
but it does not have to be *asked* either. Each payload already reports where its hardware wants
to be met, so `SpanWireManager.measureAutoOffset` projects those onto the span's left-hand normal
and takes the **median**: a span carrying four signals and one sign runs over the signals, not at
an average depth suiting neither. `CENTRED`, `LEFT` and `RIGHT` remain as manual overrides.

Two things about that measurement are load-bearing:

* **It runs after the span is applied, not before**, and the span is then applied a second time
  with the result. A sign only reports where its panel is once it is in setback, and it only goes
  into setback once it knows it is on a span — so measuring first gets the answer for a sign still
  sitting at the front of its block. Linking is a click, not a tick, so applying twice is cheap.
* **`AUTO` is appended last in the enum, not inserted first.** The ordinal is what goes to NBT, so
  appending keeps every span saved before this existed reading back as the side it was actually
  set to. A tag with no side key still means centred, which is what those spans were.

Because the amount is measured when the span is strung, changing what hangs on an existing span
does not move its wires until it is restrung. That is the trade for not re-measuring on every
neighbour change, and the tool's summary is where a builder finds out.

The offset is perpendicular, so nothing that depends on position *along* a span — the drop, the
ordering, segment ownership — has to know it exists.

## The box span tether

A box span carries a second, lower wire tying the signal bottoms together so the heads do not turn
in wind. Two things about it are not obvious:

* It is strung **far** tighter than the messenger — `TETHER_SLACK = 1.000265` against the
  messenger's `1.0066`, which is 80% less sag. Solved for, not guessed.
* It **dead-ends on a second pair of anchors**, which are ordinary `spanwireanchor` blocks placed
  lower on the same poles. Same block as the messenger's own anchors, deliberately: the lower end
  of a box span then looks exactly like the upper one, has a hitbox, and takes part in the traffic
  poles' auto-connection like any other block. The tether runs anchor to anchor, at whatever
  height they were placed, and the hardware drawn to meet them is the same shackle-and-thimble the
  messenger gets.

  **Both ends or neither.** One end dead-ended and the other hanging at a derived drop would be a
  tether at two different heights depending on which end you looked at -- worse than either answer
  alone -- so a lone lower anchor is ignored until its partner exists, and breaking one drops both
  back to the derived height. `SpanWireManager.onTetherAnchorRemoved` is the inverse of
  `findTetherAnchorBelow` and shares its reach, so the two cannot drift apart.

  **Placing one takes effect immediately, as breaking one already did.** For a long time only half
  of that was wired up: `onTetherAnchorRemoved` ran from the anchor's `breakBlock`, but nothing ran
  on placement, so an anchor added under a finished span did nothing until the span was re-strung.
  `onTetherAnchorPlaced` closes it, and re-reads *both* ends rather than attaching the one just
  placed, so the both-or-neither rule still falls out of one function.

  With no anchors placed the tether falls back to hanging at the derived clearance below, with a
  stub back to the pole. That stub is aimed at the block's own centre line, where the pole is, and
  is bounded rather than fixed -- an earlier fixed-length stub run back along the wire pointed
  wherever the span happened to leave and stopped in mid-air, so the wire ended *near* its bracket
  rather than on it. This is still the fallback, not the intent.
* Its drop is **derived, not fixed**. A tight tether and a sagging messenger converge toward
  midspan, so a fixed drop is only correct at the anchors: on a 20-block span a 2.75 drop leaves
  1.95 of real clearance in the middle, straight through the lamps, and a 40-block span is twice
  as bad. `tetherDropAtAnchors` adds the sag difference so the clearance at the *tightest* point
  is `TETHER_MIN_CLEARANCE` at every span length.

`TETHER_MIN_CLEARANCE` is now only the **fallback**. A span with payloads on it measures its own
clearance at link time — `SpanWireManager.measureTetherClearance` — from the deepest thing hanging
on it, plus a gap. The constant could never be right for every head, because how far a head reaches
below the cable depends on its section count and sizes; a figure that clears a three-section head
is cut straight through a taller one.

**Measured against where the heads hang, not where their blocks are.** A payload reports its
underside on the block grid, before any rise its mount gives it, and a flush mount lifts a head up
to a block and a half to meet the cable. Measuring against the unrisen bottom hung the tether that
far below a flush span's heads, with every tie stretched down to reach it — the gap was worst on
exactly the span where every mount had been set flush. `measureTetherClearance` now adds
`SpanWireHangOffset.riseFor` for any payload that takes the rise, which is the same lookup the head
renderer moves the head with, so the two cannot disagree. Because the rise depends on the mount
style, `cycleMountStyle` calls `SpanWireManager.onMountStyleChanged` and the span re-measures,
the same way it does when a section is added under a head.

The **deepest** payload wins here, not the median that the sideways offset uses. The two statistics
answer different questions: sideways, an outlier should be ignored so the run stays where most of
the hardware is; vertically, an outlier must not be sliced through, and every tie has to point
upward to be drawn at all. Payloads that take no tie — signs — are not consulted, since nothing
ties to them.

**A payload is an assembly, not a block.** This is the correction that matters most, because nearly
every real signal is more than one block: a three-section head with a single-section add-on bolted
under it, a doghouse main over its bimodal secondary, a head with a double-arrow add-on a block
below through a gap. All of those are one signal to a driver, and the tether was measured against
whichever block the mount happened to sit above — so it was strung straight through the rest.
`AbstractBlockControllableSignalHead.getSpanTetherTieY` now walks down through the bodies bolted to
it, adjacent or across a one-block gap, and reports the underside of the whole stack.

How far it walks is **derived from `SpanWireHangOffset.MAX_SEARCH_UP`, not chosen separately**. That
search is what decides whether a body finds its mount, and therefore whether it takes the span's
rise; a body beyond its reach is not hanging with the head at all, and dropping the wire to clear
one would be clearing something that is not there. Reading the constant is the only way the two can
be certain to agree.

**Every column of a cluster is measured, not just the one under the mast.** A cluster carries up to
four heads spread along its bracket and only one is under the mount block, so reading
`hanger.down()` alone measured one head in four. The cable is sampled under each *payload* rather
than under the mast, which on a diagonal is not the same place.

**And it is re-measured when an assembly changes, without re-stringing.** A mount hears about its
own neighbours, so a block placed under the block under it is silent — which is what made adding an
add-on to a finished span require tearing it down and rebuilding it. The section reports its own
placement and removal (`onBlockAdded` / `breakBlock` calling
`SpanWireManager.onPayloadDepthChanged`) rather than relying on a neighbour notification that, for
the gapped add-on, never reaches any head at all. The mount separately re-reads what it carries on a
one-second interval, so the drawn hardware follows too.

**The ties themselves reach the payload rather than standing a fixed height.** This is the part that
actually fixes the alignment: the tether is strung far tighter than the messenger, so heads hanging
from the messenger's curve sit at different heights above a taut tether along the span. A fixed stub
is correct at exactly one point and pokes into the lenses everywhere else. Each mount asks its
payload for `getSpanTetherTieY` and draws to it, clamped so a bad answer cannot reach across the
sky.

**That clamp is the span's own tether clearance, not a constant.** It used to be a fixed 1.5 blocks,
which was fine until the tether started hanging below the deepest thing on the span: a plain head
sharing a span with a tall assembly then needs a longer tie than that, and drew nothing at all. No
honest tie can be longer than the clearance, since what it reaches is hanging from the messenger, so
the bound moves with the span instead.

**A cluster ties differently from a mount, and is not a special case of it.** A cluster reuses the
single mount's whole hardware pass for its mast, saddle and coils — there is one mast — and for a
while it reused the tie with it, which put one stub at the bracket's midpoint holding neither
housing. Ties are per *head*; masts are per mount. But a cluster's heads are also already tied to
each other by the bar across their bottoms, so one tie per head is hardware holding what is held.
The arrangement is:

* the **bar** runs at the deepest assembly's underside, the only height that passes beneath every
  housing rather than through one;
* any head sitting above the bar gets a short **leg** down to it, at the same point along the
  bracket its drop comes down at — on a cluster of matching heads none of these is drawn;
* **one drop** goes from the middle of what the bar spans down to the tether.

`TileEntitySpanWireHangerRenderer.emitTetherTieAt` is the shared geometry; `drawsTetherTie()` is
what the cluster's borrowed copy turns off.

## Rendering

Geometry is procedural, emitted per frame into a display list — no OBJ files, so
`audit_obj_models.py` does not apply. Everything round goes through
`SpanWireCableGeometry.emitTubePath`.

**The texture is bound outside the display list, unconditionally, immediately before the call.**
This is not optional — see "Display lists: one texture, no cached state" in
`TRAFFIC_SIGNAL_SYSTEM.md`. Binding inside the list can silently record no bind at all, and the
list then samples whatever the block atlas holds at the white pixel's UV.

`/csm renderpass skip spanWireCable` removes the whole pass; `spanWireCablePerFrame` draws it
without the display list, for A/B measurement inside one session.

### What it costs

Measured on a deliberate stress scene: three 64-block spans carrying 189 attachments, all in frame
at once, with the time, weather and daylight cycle pinned (a light change invalidates every display
list) and the frame cap lifted, because a figure taken at the cap means nothing.

| State | Frame time | Cable pass costs |
|---|---|---|
| Pass skipped | 1.56 ms | — |
| Baked (display list) | 1.92 ms | **0.36 ms** |
| Per frame (list bypassed) | 3.97 ms | **2.41 ms** |

The display list cuts the pass's cost by 85%: 1.9 us per visible attachment baked, against
12.8 us drawn per frame. The baked leg is noisy (roughly 15% spread, GC-driven) and the per-frame
leg is not, so a *small* baked delta is not measurable this way; this conclusion is safe only
because the two legs do not overlap at all. A real intersection carries four to eight attachments,
which puts the pass around 0.015 ms. `/csm displaylists` reports one compiled list per attachment.

## Backplates follow a risen signal

A signal that rises to meet a cable used to leave its backplate behind, stranded at the block grid.
A plate is a block model, and a block model cannot be drawn a fraction of a block off its own
position.

So backplates are no longer drawn as chunk geometry at all. `AbstractBlockSignalBackplate` returns
`INVISIBLE` from `getRenderType`, and every plate is drawn by `TileEntitySignalBackplateRenderer`,
which reads the neighbouring head's span offset through `AbstractBlockSignalBackplate.spanOffsetOf`
and applies it as a translation. What it reads of the head is kept on the tile entity (`HeadScan`)
until `SignalMountEpoch` advances or about a second passes, so anything new a plate should follow
has to advance the epoch or it is up to a second late.

### What that did to the emissive borders

Eleven backplate textures have `_e` companions in `shared_textures` -- the OptiFine emissive
overlay for the coloured border, which is retroreflective on a real plate. They stopped taking
effect when the drawing moved here. Core's `CsmEmissiveOverlay`, which draws listed companions
without OptiFine, leaves them out on purpose (`EmissiveListTest`'s left-out list): this renderer
owns the plates, and a pass added to their chunk geometry would never be drawn
(`PERFORMANCE_AND_SECURITY.md` § Emissive companions without OptiFine).

The declaration is not what is missing. The mod never shipped an `emissive.properties` of its
own until the work zone pavement markers needed one, so the emissive these used to show came from
a resource pack supplying `suffix.emissive=_e`. Core ships that same declaration now
(`assets/minecraft/optifine/emissive.properties`); it is global, so it covers these too, and
there is no per-texture opt-in in OptiFine to add.

What broke them is this renderer. With the pack's declaration in place the whole time, the
borders stopped lighting the moment the plates moved off chunk geometry — so OptiFine's emissive
pass, which patches `BlockModelRenderer`, does not reach them here even though the renderer does
route through `renderModelFlat`. Adding the declaration to the mod does not bring them back.

Note that the pavement markers are unaffected by any of this: they are ordinary chunk geometry,
which is the case OptiFine's pass was written for.

The fix, if the borders are wanted back, is a second pass in this renderer: stitch the `_e` sprites
and draw the same quads again with them at a full-bright lightmap, which is what OptiFine would
have done, and what every other lit thing in this mod does by hand.

The obvious design was the other one: derive an "is it shifted" property, swap in an empty model
when true, and keep the cheap chunk batch for every plate that has not moved. It was tried and
abandoned, and it is worth writing down why, because it looks like the better plan right up until
it is implemented:

- There are four backplate families -- `tlborder`, `tlhborder`, `tldoghouseborder`, `tlhawkborder`
  -- and a prefix glob over the blockstates silently catches only one of them. Three families come
  back later as missing-variant errors at model load.
- Twenty of those files do not use the property-map dialect at all. They enumerate all one hundred
  and twenty `facing`/`fitted`/`modelvariant` combinations by hand, and adding a boolean doubles
  every one of them.
- `AbstractBlockSignalBackplateFitted` builds its own `BlockStateContainer`. A property added to the
  parent is absent there, and `withProperty` on it throws.

One render path for every plate is less code and less to get wrong. It is also the path that can
shift, tilt or rotate a plate freely, which is what the span wire needed first and is not the last
thing that will want it.

The plate's own baked model is re-rendered rather than rebuilt in code. Nineteen models across
shapes and section counts, with ninety-odd blocks pointing at them and their own textures --
including the colour bands that make a plate read as retroreflective -- all stay exactly as
authored. Only the transform is new.

Cost is kept down the same way the cable is: the vertices go into a display list keyed on the
plate's state, its rise and its light, so a plate that is not moving costs one `glCallList`. The
texture is bound outside the list, per the rule in `TRAFFIC_SIGNAL_SYSTEM.md`.

Verified in game with two identical signal-and-plate pairs whose blocks both sit at `y=9`, one hung
from a span and one not: the span pair draws visibly higher, and in both pairs the plate stays
locked to its own head.

### Plates from before the renderer

Moving the drawing into a TESR gave every backplate a tile entity, and a plate placed before that
change has none saved with it. Nothing on the server ever creates one, and the client cannot draw
a TESR for a tile entity it was never sent, so such a plate is invisible -- until something near
the player looks it up on the client and conjures a temporary one, at which point it appears at
close range and vanishes again on the next chunk reload. A plate written by a world editor's fast
path, or pasted from a clipboard captured before the change, has the same problem.

`CsmTileEntityBackfillHandler` creates the missing tile entity as the chunk loads on the server
and marks the chunk for saving, so each plate is migrated once, the first time its chunk is
visited. The mechanism and its limits are written up under "Giving a block that already exists a
tile entity" in `BLOCK_AND_ITEM_BASE_CLASSES.md`. Verified by writing a plate into a far-off chunk
with FAWE, which bypasses `setBlockState`: invisible beside its head; one chunk unload and reload
later, drawn, logged as created, and still there on the following reload with nothing left to
create.

The plate also draws to `LONG_RANGE_RENDER_DISTANCE`, like the head and the cable, rather than
vanilla's 64 blocks. A head still visible with its plate gone is the same complaint the cable
answered.

### Light a plate flat, not smooth

Plates were blotchy -- dark smears across a back face that should be one flat colour, worst where a
plate sits against its head and pole, which is how every plate in a real build sits.

Smooth lighting computes ambient occlusion per vertex from the blocks around the face, meaning the
*block's* face. A plate's geometry is nowhere near its block: the models run from -2 to 18 across
and -16 to 28 up, so most of the plate hangs a block and a half outside the position whose
neighbours are being sampled, and the head and pole occluded parts of it that are not next to them
at all. Measured along one scanline across a mounted plate, the back read 0, 7, 10, 19 and 23 side
by side.

`renderModelFlat` takes one brightness per quad, and since none of these quads lie on a block
boundary they all resolve to the block's own light -- one uniform value, which is what every other
renderer in CSM already does by hand with `getCombinedLight`. The same scanline now reads 23, with
25 on the side rails from the per-direction shade baked into the quad colours at bake time, so the
plate keeps its depth rather than going flat.

An isolated plate in open air looks identical either way, because with no neighbours there is no
occlusion to misplace. It is a useless control; check a mounted plate.

### Tilt is a transform, not a model

A plate is bolted to the back of a head, so when the head swings the plate has to swing with it
about the **head's** centre -- a block away, in the facing direction.

Each tilt used to select its own pre-tilted model file. A blockstate can bake only one rotation
origin into a model, and the right origin is a different point for every facing, so those models
were authored for whichever facing looked best and the rest drifted. That drift was the visible gap
between a tilted signal and its plate, worst on the horizontal add-ons -- a quarter to half a block
out, because a head's add-on pivots about the *main* signal rather than itself.

The renderer now draws every plate from the untilted model of its orientation and applies the
rotation itself. Two numbers have to match the head exactly, and both come from the methods the
head's renderer uses rather than from copies, because a plate that disagrees with its head about
either is the bug all over again:

- `RotationUtils.getAngleFromNorth` -- the tilt is applied as a *delta* from it, because unlike the
  head's model the plate's already has its facing baked in by the blockstate.
- `getLateralTiltOffset` -- the sideways nudge a tilted head makes to stay centred. The head applies
  it in its own turned frame, so it is rotated into world axes and applied outside the rotation,
  which lands in the same place.

An untilted plate takes an early return and is byte-identical to before, which is nearly all of
them. Plates facing up or down are skipped: flat on its back, a plate has no left or right for a
tilt to mean.

The tilted `BackplateModelVariant` constants stay, because `getActualState` is still how the tilt
reaches the renderer -- they simply no longer pick geometry. That made 64 pre-tilted model files
unreferenced, and they are gone: 83 backplate models down to 19, about 56,000 lines. Their
blockstate entries remain but no longer override `model`, and **the two dialects need different
treatment**: a property-map variant may be `{}`, but a combined-key one may not. Forge types a
combined-key variant by peeking its first sub-entry, so an empty one throws at model load and takes
the whole blockstate down with it -- those keep an explicit `model` plus their `x`/`y`.

## Considered and not built

**The tether is not pinned to the bottom of each signal.** It is strung anchor to anchor like the
messenger. Pinning it would mean the span wire package knowing where each payload's bottom is,
which is the dependency on the signal package that `ISpanWireHangable` exists to avoid, and it
would have to cope with heads of different heights on one span. Clearance is measured from the
deepest payload instead, and the ties reach down to each payload's actual underside.

**No anti-chafe loop over the clamp.** Real installs route one, but the conductor coil occupies
exactly the spot it would, and an arc on top of the coil reads as clutter at any distance a span
is viewed from. Held back on purpose, not forgotten.

**Cluster heads stay blocks.** Real clusters hang heads around one point facing several ways, and
the only arrangement that matches the photographs exactly is heads drawn by the mount at sub-block
positions. That was rejected: heads would stop being blocks and lose their controller wiring,
hitboxes and per-head configuration. What shipped is a line along the wire with every head facing
freely and the bracket trimmed to the columns that hold something. A plus shape around the drop,
or a 2x2 under the mount, would keep heads as blocks and are the options if a tighter cluster is
ever wanted.

**The old per-block wire blocks are not reused.** `metalwirecenter`, `metalwirecentertop`,
`metalwireoffset` and `metalwireoffsettop` are straight tubes a block long, with no sag and no
linking. The tether is drawn by the same renderer as the messenger, so it needs none of them.
They stay registered for decorative use.

## Deliberately not carried over from Immersive Engineering

The cable is **purely visual**: no collision, no damage, no energy, no network semantics. All
interaction is on the anchor and mount blocks, which have hitboxes. There is no per-block spatial
index, no obstruction raytracing along the curve, and no per-tick work — a span exists only as the
copies of its `SpanWireDefinition` held by the blocks taking part in it.

## Tests

`SpanWireCatenaryTest` and `SpanWireDefinitionTest` pin the parts that fail silently rather than
crashing: the solver's endpoints and arc length, its stability across six orders of magnitude of
slack, the sag ratio holding at every span length, the NBT round trip including negative
coordinates, the tether's sag ratio and minimum clearance, and that a sideways offset moves the
whole span without moving anything along it.

**Building a test scene in game:** MCMCP's `server_set_block` bypasses the block-place event, so a
mount placed that way does not join a span even when it sits right under the cable -- its state
reports `linked=false`. Re-string the span with the tool afterwards and it picks the mounts up; the
tool's "N hangers" message is the confirmation.
