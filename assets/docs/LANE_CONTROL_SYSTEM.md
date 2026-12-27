# Lane Control System

Reversible lanes and lane-use control: the overhead X / arrow signals, and the cabinet that runs
them off the clock.

| Block | Registry name | GUI ID | Tile entity |
|---|---|---|---|
| Lane Control Signal | `lane_control_signal` | 13 | `TileEntityLaneControlSignal` |
| Lane Control Controller | `lane_control_controller` | 24 | `TileEntityLaneControlController` |

Both live in `modules/roads/src/main/java/com/micatechnologies/minecraft/csm/trafficaccessories/`.

---

## Why this is not a mode on the signal controller

The obvious place to put lane control was a second mode on `TileEntityTrafficSignalController`.
It is the wrong place, for two reasons that are worth stating because the alternative keeps
looking attractive:

- **They share no machinery.** The signal controller's whole model is phases, rings, barriers,
  circuits and detection. A reversible lane uses none of it — the centre lanes run inbound in the
  morning and outbound in the evening because of the *clock*, not because of a phase.
- **It is the file the ASC-3 audit had to repair.** Bolting an unrelated second state machine onto
  the largest and most safety-critical tile entity in the mod, for no shared code, puts new work
  inside exactly the thing that most needs to stay stable.

Separate blocks also stay independently testable, and a builder who wants a reversible lane does
not have to stand up an intersection to get one.

What the controller borrows is the **shape**, not the code: a linked-device list kept as
positions, `markDirtySync` on change, a configuration GUI, and the same `ItemSignalLinkTool`.

---

## The signal (`lane_control_signal`)

The overhead head itself, drawn by `TileEntityLaneControlSignalRenderer`. Its aspects are
`LaneControlSignalType`:

| Aspect | Lane state |
|---|---|
| `GREEN_ARROW` | open |
| `SHARED_TURN` | open |
| `TURN` | open |
| `YELLOW_X` | closing |
| `YELLOW_LEFT_ARROW`, `YELLOW_RIGHT_ARROW` | merge warning |
| `RED_X` | closed |
| `OFF` | dark |
| `BUS_ONLY`, `DIAMOND`, `BUS` | preferential: open to buses (or whoever the diamond is posted for), closed to everyone else |

`LaneControlGroup.isOpen(aspect)` is the single definition of "general traffic may use this lane",
`isPreferential(aspect)` of "one class of vehicle may", and the clearance rule below is written
against the two.

The three preferential legends (issue #439) are for a part-time bus or HOV lane: `BUS_ONLY` reads
BUS / ONLY, `DIAMOND` is the preferential-lane diamond, `BUS` a front-view bus symbol, all white.

**The ordinal is a contract.** A placed signal stores it (`sT`), a group stores it per slot (`as`),
and the face atlas is indexed by it, so a new aspect is appended to `LaneControlSignalType` and
nothing is ever inserted or reordered. That is why the table above is not in enum order: the enum
runs `GREEN_ARROW` 0, `OFF` 1, `RED_X` 2, `SHARED_TURN` 3, `TURN` 4, `YELLOW_LEFT_ARROW` 5,
`YELLOW_RIGHT_ARROW` 6, `YELLOW_X` 7, `BUS_ONLY` 8, `DIAMOND` 9, `BUS` 10
(`LaneControlGroupTest.aspectOrdinalsAreAContract`).

**The faces** are one atlas, `lane_control_signal_atlas.png`: a 4 x 4 grid of 256 px tiles in
ordinal order (`LaneControlSignalTextureMap`), five of them spare. The arrows and X's are
hand-drawn tiles; `dev-env-utils/scripts/gen_lane_control_aspects.py` draws the three preferential
tiles over `off.png` and writes the atlas, with a `--check`. `LaneControlSignalAtlasTool` writes the
same atlas from the same list.

A signal in no group **keeps working by hand** through its own GUI (id 13), exactly as it did
before controllers existed. That is deliberate: every lane control signal already placed in a world
would otherwise break the moment this shipped.

---

## The controller (`lane_control_controller`)

A full cabinet block holding **groups**. Each `LaneControlGroup` is:

- a list of linked signal positions,
- **one aspect per time-of-day slot** (four, from `TrafficTimeOfDaySchedule`),
- a clearance interval, default `DEFAULT_CLEARANCE` = 60 ticks (3 s), at most `MAX_CLEARANCE`
  (5 minutes).

A controller takes up to `MAX_GROUPS` (16) groups, because every change sends all of them to each
player nearby. One saved with more keeps them.

The group, not the signal, is the unit of configuration. A reversible lane is a group — every
signal over those lanes changes together — and half a lane changing direction is not a state
anyone should be able to express.

### The clearance, which is the only real timing here

`onTick` runs every `TICK_RATE` (10) ticks: a lane aspect changes a handful of times a day, and a
controller that walked its whole signal list every tick would be the most expensive block in a city
for nothing.

When a group's target aspect differs from what it is showing:

```
if LaneControlGroup.needsClearance(current, target):
    push YELLOW_X, hold for the group's clearance interval, then push the target
else:
    push the target immediately
```

**Closing a lane warns it first; opening one does not**, because there is nobody in it to warn.
That asymmetry is the entire reason the transition is modelled rather than snapped, and it is the
lane-control equivalent of the signal system's clearance invariant.

`needsClearance` asks whether somebody who may be in the lane now may not stay in it:

| Leaving | Warns when the target is |
|---|---|
| an open aspect | anything else: closed, another use of the lane, or a preferential legend (general traffic is being turned out for the buses) |
| a preferential aspect | closed or dark only. Buses to general traffic turns nobody out, and one preferential legend to another is the same lane |
| a closed aspect, or nothing yet | never |

So a part-time bus lane set to `BUS_ONLY` in the peak and `GREEN_ARROW` otherwise shows the yellow
X at the start of the peak and none at the end of it.

### Membership is exclusive

`linkSignal` removes the signal from every other group before adding it. A signal in two groups
would be written twice a tick by two different aspects, and which one won would depend on group
order — a configuration a player could set up and then never understand.

### Manual override

`manualSlot` holds one slot regardless of the clock; `MANUAL_OFF` (-1) follows the clock. Real
systems are driven by hand for an incident or a closure, and without this the block would only ever
be a clock.

### What is not saved

The per-group "what is currently shown" and "when does clearance end" are **transient**. A
controller that came back from a reload mid-clearance would be holding a `YELLOW_X` nobody asked
for; recomputing from the clock on the next tick is both simpler and correct. They start at `null`
rather than `OFF` so the first tick after a load pushes the real aspect instead of deciding it has
nothing to do.

`push` also skips positions in unloaded chunks. Reaching into one would force it to load, and a
controller with signals spread down a corridor would keep the whole corridor loaded.

### The repeat

A signal skipped that way would keep its old aspect: the group is recorded as showing the target,
and nothing writes to a group that already shows it. So every `REFRESH_INTERVAL` (100 ticks) the
controller pushes each group's current aspect again (`isRefreshDue`), which is what brings a head
that loaded late into line (issue #441). `setSignalType` returns without a sync for an aspect the
signal already shows, so the repeat costs a tile entity lookup per loaded signal and no packets.
A head that loads during a clearance gets the YELLOW X at the next repeat, or the target if the
clearance has ended by then.

### Following a junction

A lane on its own clock changes on the hour. A junction does not: a coordinated ADVANCED
controller takes a new pattern up at the end of its cycle or at its next barrier, and a cycle can
be hours of game time (1000 ticks to the hour). Where the lane's use and the junction's phases
belong together, as on a part-time bus lane, the lane controller can **follow** a signal
controller instead of the clock:

- `followPos` (NBT `fol`, a block position long; absent for none) names the signal controller.
  Set with the link tool: select the lane controller, then **sneak-click the signal controller**
  (again to stop), or by NBT.
- Every tick of its own (10 game ticks) the lane controller reads
  `TileEntityTrafficSignalController.getFollowablePatternSlot()`: the pattern the ADVANCED engine
  is *running*, not the one wanted, and negative in any other mode. Pattern 1 is the AM Peak
  column, pattern 2 Midday, and so on, which is the same slot the junction's own clock table
  uses.
- `resolveSlot` ranks the choices: a hold by hand, then a followed junction that is running a
  pattern, then the clock. So a junction in flash, or one that was never read, leaves the lane on
  its own clock, and an incident closure by hand still wins.
- The last reading is saved (`fsl`) and an unloaded junction keeps it, for the reason the pattern
  select switch does: the lane must not change because the cabinet down the road unloaded. A
  position that no longer holds a signal controller is let go of.

The group's own clearance still runs after the junction changes, so the heads show the YELLOW X
for `cl` ticks and then the new aspect. This is the one place the two blocks touch, and it is a
read of one number: the reasons above for keeping them apart stand.

---

## Linking

With `ItemSignalLinkTool`:

1. **Right-click the controller** to select it, together with group 1. Sneak-click it again to step
   to the next group; the chat message names the group and how many there are.
2. **Right-click each signal** to add it to the selected group. Sneak-click a signal to unlink it.
3. **Sneak-click a signal controller** to have the selected lane controller follow it (again to
   stop). A plain click on a signal controller still selects it for signal linking.

Lane control is resolved in the tool *before* the signal controller flow, since it is its own
subject with its own targets.

> **The activate-before-use trap.** A block's `onBlockActivated` runs **before** the held item's
> `onItemUse`. Both the controller and the signal therefore return `false` from `onBlockActivated`
> while the link tool is held — without that, their configuration GUIs open over the top of every
> attempt to link, and the tool appears to be broken with nothing in the log.

Groups must exist before signals can be linked into one; the tool says so rather than silently
creating a group.

---

## The cabinet's livery

The controller reuses the **signal controller's OBJ model** — it is the same roadside enclosure —
but not its paint. `dev-env-utils/scripts/gen_lane_control_cabinet_textures.py` recolours the
signal controller's own textures to a McCain ATC-style traffic yellow, so the two read as different
machines at a glance when they stand within sight of each other, and so a redraw of the signal
controller's artwork can be carried across by re-running the script rather than by drawing a second
cabinet.

The recolour **measures the source's value range and stretches it into `[0.85, 1.0]`** rather than
applying a gain. A hue shift alone on a dark blue gives olive, and a naive brightness gain either
flattens the panel shading or clips it; the source cabinet's paint occupies a narrow dark band, so
its range is measured and remapped, which keeps the shading in proportion.

> Forge caches an OBJ model's material textures. F3+T does **not** pick up a retexture of one — the
> dev client has to be restarted.

---

## GUI

`LaneControlControllerGui`: the schedule's four slot start hours, and a table of groups with an
aspect cell per slot, the clearance, the linked signal count, and add/remove.

> **A GUI built from a tile entity's list has to notice the list changing.** `initGui` runs on open
> only, and a group added on the server arrives later as a sync — so the table rebuilds whenever the
> group count no longer matches the count it was built for (`builtForGroups`).

The table shows as many rows as fit between the title and the footer. With more groups than that,
the mouse wheel and the footer's *Up* and *Down* buttons move through them.

---

## Tests

`LaneControlControllerRefreshTest` covers when the repeat is due. `LaneControlControllerFollowTest`
covers who chooses the slot (hold, followed junction, clock) and the save. `LaneControlGroupTest` pins the
aspect ordinals, gives every aspect its own atlas tile, and covers the clearance rule (general
traffic to buses warns, buses to general traffic does not, a bus lane closing warns, the older
open and closed cases unchanged), as well as the open/closed reading of every aspect, a group starting dark in
every slot, refusing a duplicate signal, out-of-range slots clamping rather than throwing,
non-negative clearance, aspect cycling wrapping, and the NBT round trip including an empty compound
producing a usable group.

---

## See also

- `TRAFFIC_SIGNAL_SYSTEM.md` — the signal system whose cabinet, link tool and clearance thinking
  this borrows from.
- `ADVANCED_MODE_ASC3.md` §5c — `TrafficTimeOfDaySchedule`, shared with the signal controller's
  coordination patterns and the school zone beacon, so the road system has one answer to what time
  of day it is.
