# Advanced Mode — Econolite ASC/3 Realism Design

This document describes how the signal controller's **ADVANCED** (NEMA dual-ring, dual-barrier)
mode mirrors the real **Econolite ASC/3** controller, and the design of the actuated/advanced
features layered on top of the base ring-and-barrier engine.

**Reference:** Econolite *ASC/3 Programming Manual*, P/N 100-0903-001 (2013, software v2.59.00,
April 2014). Hosted by NCDOT:
`https://connect.ncdot.gov/resources/safety/Teppl/TEPPL%20All%20Documents%20Library/ASC3%20Programming%20Manual.pdf`

Keep this doc in sync when the implementation changes — it is meant to be a durable reference.

---

## 1. Architecture recap

ADVANCED mode is a thin overlay on the existing circuit/sensor model. Four pieces:

| File | Role |
|---|---|
| `logic/TrafficSignalProgrammedPhasePlan` | The whole program: 8 NEMA phases, per-ring sequences, coordination, preempts. NBT-persisted. |
| `logic/TrafficSignalProgrammedPhase` | One NEMA phase: `{ring, barrier, circuit, movement, timing…, recall}`. All per-phase timing lives here (ticks; 20 ticks = 1 s). |
| `logic/RingBarrierState` | The runtime engine. Advances each ring through its phase sequence and each phase through its intervals; emits a `ServedMovement(phaseNumber, VehInterval, PedInterval)` per ring each tick. |
| `logic/AdvancedPhaseBuilder` | Translates the two `ServedMovement`s into a concrete `TrafficSignalPhase` (the existing green/yellow/red/fya/off/walk/fdw/dontwalk signal lists), then applies overlaps. |

A phase maps onto a `TrafficSignalControllerCircuit` + a `TrafficSignalPhaseMovement`
(`THROUGH, LEFT, PROTECTED_LEFT, RIGHT, PED, PROTECTED`), which selects both the signal heads it
drives and the sensor-summary zone that calls it. `PROTECTED` (GUI `PROT`, ordinal 5) is the
protected (bus/train/bike) lane as a movement of its own: with one on a circuit, that circuit's
protected heads and protected zone are its alone and the left phase keeps only the left lane;
without one, the left carries them as it always has. See "Phases overlay the existing circuits" in
`TRAFFIC_SIGNAL_SYSTEM.md`.

**Edit flow (GUI → server):** `AdvancedSignalControllerGui` cells `send(action, index, value)` →
`AdvancedSignalControllerConfigPacket` → `…ConfigPacketHandler` → `TileEntityTrafficSignalController
.applyAdvancedConfig(action, index, value)` switch → mutate plan → revalidate + resync.

The renderer already knows how to display FYA, FDW, WALK, etc. — advanced mode's job is only to
*drive the signal-state lists*, never to add new rendering.

---

## 2. ASC/3 parameter mapping

The ASC/3 phase-timing screen (MM-2-1) has far more parameters than the base mod. Implemented and
roadmap parameters, with their real ASC/3 names:

| ASC/3 name | Meaning | Status |
|---|---|---|
| MIN GREEN | Minimum green | implemented (`minGreen`; setting it above MAX 1 raises MAX 1 with it, and setting MAX 1 below it lowers it) |
| VEH EXT (Passage) | Per-call green extension (gap) | implemented (`passage`) |
| MAX 1 (Max Green) | Max green, timed from the first conflicting call | implemented (`maxGreen`; see §5 *Compatibility-aware termination*) |
| YELLOW CHANGE | Yellow clearance | implemented (`yellow`) |
| RED CLEAR | All-red clearance | implemented (`redClear`) |
| WALK | Steady walk interval | implemented (`walk`) |
| PED CLEAR | Flashing don't-walk countdown | implemented (`pedClear`) |
| VEH/MX/SF/PED recall | Recall modes | implemented (`recallMode`, `pedRecall`) |
| **DLY GRN (Delayed Green)** | **Leading ped interval** | **implemented — see §3** |
| **PPLT FYA overlap** | **Protected/permissive FYA lefts** | **implemented — see §4** |
| **MAX 2** | **Secondary max green** | **implemented — see §5** |
| **ADDED / MAX INITIAL** | **Volume-density initial** | **implemented — see §5** |
| **TIME B4 / TTREDUC / MIN GAP** | **Gap reduction (volume-density)** | **implemented — see §5** |
| **BK MGRN** | **Bike minimum green** | **implemented — see §5** |
| WALK 2 / PED CLEAR 2 / PED CARRY OVER | Secondary ped | roadmap |
| **SF RCALL (Soft Recall)** | **Rest-in-phase** | **implemented — see §5** |
| **REST IN WALK** | **Hold WALK while resting** | **implemented — see §5** |
| **MM-2-2 NORMAL overlap** | **Phase-based right-turn overlaps** | **implemented — see §4a** |
| **DUAL ENTRY** | **Companion an uncalled ring** | **implemented — see §5** |
| **Conditional Service** | **Re-serve a lagging phase** | **implemented — see §5** |
| **VEH CALL MEMORY (LOCK)** | **Locking detector memory** | **implemented — see §5** |
| **Flash program (FLSH)** | **Per-phase yellow/red flash assignment** | **implemented — see §5a** |
| **Phase concurrency** | **Bar two compatible phases from timing together** | **implemented (EXC) — see §5** |

---

## 3. Delayed Green (`DLY GRN`) — Leading Pedestrian Interval

### What the ASC/3 does
`DLY GRN` (MM-2-1, 0–255 s) per the manual: *"the time that the vehicle green indication is delayed
from the start of the walk interval. The delay is ignored if there is no pedestrian service call when
the phase is started. If the delay time is greater than the Walk time, the walk is extended to the
end of delay green."* This is exactly a Leading Pedestrian Interval: WALK starts immediately, vehicles
are held a few seconds so pedestrians establish presence in the crosswalk, then the green releases.

### Our model
Per-phase `delayedGreen` (ticks, default **0 = off**) on `TrafficSignalProgrammedPhase`.

**Engine (`RingBarrierState`):** a phase entering green with a pedestrian service *and* `delayedGreen
> 0` enters a delayed-green sub-interval recorded on the `RingRuntime` (`delayActive`, `delayStart`).
While the delay runs:
- the vehicle indication is held **RED** (the ring interval stays `GREEN` internally, but `describe()`
  reports `RED` for display);
- the pedestrian shows **WALK**;
- the green / max-green / passage clocks do **not** start (deferred until the delay ends), so the
  vehicle still gets its full minimum green afterward.

`walkHold = max(walk, delayedGreen)` is captured at green start, implementing *"if the delay time is
greater than the Walk time, the walk is extended to the end of delay green."* `walkHold` is used for
the WALK→FDW boundary and the ped-done check. With no ped call at green start, the delay is skipped
entirely.

**Builder:** unchanged — `ServedMovement(n, RED, WALK)` is already rendered. The whole feature is an
engine change plus a phase field.

**GUI:** the TIMING screen gains a **`DGn`** column (`ph.dlyGreen` action) alongside the other phase
timers.

---

### Red+amber before green

When the controller's red+amber option is on (off by default; see "Red+Amber Before Green" in
`TRAFFIC_SIGNAL_SYSTEM.md`), each green the ring starts shows red+amber for that long first,
after any DLY GRN, with the green clocks held exactly as the delay holds them
(`RingRuntime.raActive`, `RingBarrierState.setRedAmberTicks`). Splits must allow for it:
`findSplitShortfall` adds it to what a phase needs.

### Green flash before yellow

When the controller's green flash option is on (off by default; see "Green Flash Before Yellow" in
`TRAFFIC_SIGNAL_SYSTEM.md`), a ring that decides to end a green flashes it for that long before
the yellow (`RingRuntime.gfActive`, `RingBarrierState.setGreenFlashTicks`). The flash is taken out
of the green: min and max green are judged that much sooner, and the coordinated yield point and
force-off budget the flash with the yellow and red, so splits need nothing extra.

## 4. PPLT FYA — Protected/Permissive Flashing Yellow Arrow lefts

### What the ASC/3 does
FYA is **not a phase setting** on the ASC/3 — it is an **overlap** (MM-2-2), the `PPLT FYA` type
("Protected Permissive Left Turn Flashing Yellow Arrow"). Its two key parameters:
- **`PROTECTED PHASE (LEFT TURN)`** — the left-turn phase that drives the protected green arrow.
- **`PERMISSIVE PHASE (OPPOSING THRU)`** — *"the opposing through movement in which the left turn
  phase is permitted… When the assigned phase is timing green or timing with the protected left turn
  as a next phase decision, then the FLASHING YELLOW ARROW output will be active."*

The FYA head therefore shows: **green arrow** during the protected phase, **steady yellow** during the
protected clearance, **flashing yellow** while the opposing through is green (permissive), and **red**
otherwise.

### Our model
Rather than build a full 16-channel overlap subsystem in the first pass, FYA is attached to the left
phase itself via a `permissivePhase` field (the opposing-through phase number; **0 = protected-only**,
the legacy behavior). This is functionally a `PPLT FYA` overlap whose *protected phase is this phase*.
(A future refactor can promote this to a first-class typed-overlap table — see §5.)

- **Data:** `permissivePhase` (int, default 0) on `TrafficSignalProgrammedPhase`. The template also
  puts the ring order, each phase's ring, barrier and movement and the exclusion mask back to
  standard; overlaps, preempts, coordination and priority plans stay. A phase that is enabled but
  in neither ring sequence is named in the import's reply (`findWarning`), as it is never served.
- **Auto-template (`loadStandardEightPhase`):** populates the standard NEMA opposing-through pairing —
  left 1↔thru 2, left 5↔thru 6, left 3↔thru 4, left 7↔thru 8 (`fyaPairs` in the plan; the left and
  the through it crosses share a ring and barrier, and the same-approach through is the *other*
  member of the barrier pair) — but only when both the left and its opposing through are actually
  assigned (otherwise it stays 0 = protected-only). The flash is keyed to the crossing through so
  it clears together with it; keying it to the same-approach through would end the flash a whole
  change interval early and reintroduce the yellow trap described below.
- **FYA head:** the left phase's circuit `getFlashingLeftSignals()` (the FYA bimodal lens). The solid
  green arrow lens is `getLeftSignals()`.
- **Builder post-pass (`AdvancedPhaseBuilder.applyFyaLenses`):** after the served movements are laid
  down, **every** active LEFT/PROTECTED_LEFT phase whose circuit has a non-empty FYA lens is driven
  to one valid compound indication (authoritative over `applyServed` for its two lenses — the
  3-section flashing-left lens and the 1-section green-arrow add-on), matching the normal-mode
  `applyLeftTurnStatesByFacing` mapping so both modes render an FYA head identically:
  - **PROTECTED_GREEN** (left served GREEN) → 3-section **OFF**, add-on **GREEN**;
  - **SOLID_YELLOW** (left served YELLOW = protected clearance, **or** the opposing through is in its
    yellow = permissive clearance) → 3-section **YELLOW**, add-on **RED**;
  - **FLASH** (left not served, opposing through **GREEN**) → 3-section **flashing yellow**, add-on **RED**;
  - **RED** (left served RED, or not served with the opposing through red/absent) → both **RED**.

  The whole decision is the pure, stateless `baseFyaState(...)` helper. Because it runs for any FYA
  head (not only `permissivePhase > 0`), a protected-only left can never show red-on-3-section with
  green-on-add-on. Managing both lenses together is what fixes the "red arrow lit with the green
  arrow" compound-head bug.
- **Right-turn compound heads** follow the same rule. A head served by a RIGHT phase, or riding a
  THROUGH, shows its add-on **GREEN** with the 3-section lens **OFF**, then the lens **YELLOW** and
  **RED** with the add-on red. A right that rides a through keeps its green arrow; for a flashing
  one use an overlap with permissive phases. A plain vehicle overlap over a compound left or right
  head drives both halves the same way.

**GUI:** the MAP screen gains an **`FYA`** column showing the permissive phase (`--` or `P6`),
`ph.permPhase` action, cycling 0…8.

### Permissive window and clearance
The permissive flash is shown while the opposing through is **green**. When that through starts its
**yellow** change interval, the FYA lens changes to a **steady yellow arrow** at the same time, and
to **red** when the through goes red — so the FYA clearance runs **concurrently** with the opposing
through and both reach red together. (An earlier version kept flashing through the through's yellow
and then ran its own trailing solid-yellow clearance, which lagged a whole yellow interval behind and
let the next phase start before the FYA had cleared.) Because the clearance is driven directly by the
opposing through's interval, the decision stays stateless — no cross-tick timer.

**Exception — flash straight into protected green.** When the left is **called and on the current
barrier but not yet served** (`RingBarrierState.computeFyaHoldFlash`), its own protected green is
coming — the ring-barrier engine never crosses off a barrier until every called phase on it has been
served, so a called left on this barrier is guaranteed its protected green. The flash therefore
**holds** through the opposing through's yellow/red clearance (and any wrap wait) and then goes
**flash → protected green directly**, with no solid-yellow/red on the FYA head. That clearance
belongs to the opposing through, not the left, so a separate FYA change interval would be redundant;
a flashing yellow is always a safe yield, so holding it is safe. The reverse (**protected green →
flash**) still runs a solid-yellow + red clearance, carried by the left phase's own served yellow
then red. A left with **no** demand doesn't hold — its flash clears (solid yellow with the opposing
through, then red) as it hands off to the cross street.

## 4a. Phase-based vehicle overlaps (right-turn overlaps)

The ASC/3 `MM-2-2` **NORMAL** overlap type is implemented as `TrafficSignalProgrammedOverlap`,
stored as a list on the plan (`getVehicleOverlaps()`, NBT-persisted, edited on the **OVL** GUI
screen). Each overlap has:

- an **output** = `{circuit index, movement}` selecting the signal heads it drives (typically a
  circuit's `RIGHT` heads — the classic right-turn overlap; `LEFT`/`THROUGH` are also supported, and
  `PED` drives the circuit's pedestrian heads — a **pedestrian overlap** that walks/clears with its
  included phases via `overlapPedState`);
- a set of **included phases**.

`AdvancedPhaseBuilder.applyProgrammedOverlaps` (after the served movements + the controller-wide
signal-map overlaps) drives the output heads. The base decision is the pure
`overlapState(included, r1, r2)`: **green** while any included phase is green, **yellow** while an
included phase is in clearance (and none green), else **red**. The classic use: a right turn that
runs with both its own through and the non-conflicting opposing left — include both phases.

**Lag (trailing) green** (`trailGreen`, ASC/3 Lag Overlap): the overlap holds **green** for a
configured time after its included phases leave green, to clear turning vehicles. This needs
cross-tick state, so `RingBarrierState.computeOverlapIntervals` tracks the last-green tick per
overlap and supplies the effective interval to the builder (the stateless base is used when no
trailing applies). Once the trailing window expires, the overlap follows the base — typically the
included phases' **yellow** then **red**, which provides the overlap's own clearance (size
`trailGreen` ≤ the included phases' yellow + red clearance to keep that clean).

**Lead (advance) green** (`leadGreen`, ASC/3 Lead Overlap): the overlap goes **green** for a
configured time *before* an included phase's **vehicle** green (`ringLeadsInto`). The lead counts
back from the end of the phase's delayed green (DLY GRN) when it has one, so it runs in two
windows (never into a transit queue jump, whose hold is the bus's alone: an overlap greening into
it would turn across the bus as it pulls away):

- **In the included phase's own delay.** The vehicle green is then known exactly, however the
  phase was entered, across a barrier included. This is the **leading bike interval**: bike heads
  on an overlap of the parallel through (`in` = the through, `lg` ≤ its `dg`) go green with the
  walk while the through's vehicles are still held (#267). With no ped call there is no delay and so
  no lead from this window.
- **In the red clearance ahead of it, within the barrier.** The next phase is predicted
  (`peekNextWithinBarrier`, mirroring `fillIdleRing`) and so is its delay (`startDelay`, the same
  ped-call rule `startGreen` applies). The cross-barrier next phase isn't determined until the
  barrier is crossed, so across a barrier the lead can only start with the phase.

**Safety:** as on a real ASC/3, the controller does not validate the lead time — the operator is
responsible for keeping it within the preceding clearance plus delay so the overlap doesn't
conflict with a movement still clearing. If a predicted phase doesn't come, the output clearance
enforcer still gives the overlap its yellow.

**Parent to parent: no clearance at all.** Lag and lead green are configured *extensions* past the
parents. On top of them the overlap is held **green** — unconditionally, with neither timer set —
whenever a ring is clearing one of the overlap's included phases straight into another
(`holdsBetweenIncluded`). A right turn that overlaps both of the side street's phases was otherwise
dropped to yellow and then red in the middle of them and went green again a moment later, because
the base decision only ever looks at what the parents are doing *this tick*. The clearance between
two phases belongs to the movement that is ending; the overlap's movement is permitted by the phase
on either side of it, so there is nothing for it to clear and a real controller carries it straight
through. Both rings are checked, but the base is already green whenever *any* included phase is
green, so an overlap spanning both rings never reaches the hold.

The next phase is judged from the calls as they will stand when the clearance **ends**
(`calledAfter`), not as they are this tick. Under coordination a lagging left's call is accepted only
once its window opens, which can be a tick or two into the through's yellow, and until then the
overlap of the two showed yellow and then went back to green (#467). An overlap that has begun its
yellow does finish it, whatever call arrives after (`overlapClearing`), and comes on again with its
next parent.

**Scope/safety.** The same within-barrier limit as lead green, for the same reason and read off the
same `peekNextWithinBarrier` (0 across a barrier): crossing a barrier starts the other ring's
conflicting movements, about which the overlap's included phases say nothing. A parent that begins
with a leading pedestrian interval (`DLY GRN`) is not held into either — that delay exists to give
the pedestrians crossing the overlap's own path a head start, and the overlap has to be red for it.
The hold is applied before the `-GRN/YEL` modifier check below, so a modifier phase still reds the
overlap mid-hold. And a hold that ends because the plan changed under it — the phase skipped or
disabled, a preempt taking the intersection — never snaps the head to red: `enforceOutputClearance`
(see the clearance guarantee in `TRAFFIC_SIGNAL_SYSTEM.md`) sees a head that was green going red
and gives it its yellow first, the same as it does for an over-long lag green.

**Overlap type** (`TrafficSignalOverlapType`, ASC/3 MM-2-2 types):
- **`NORMAL`** — as above.
- **`-GRN/YEL` (Minus Green Yellow)** — NORMAL, but additionally forced **red** while any
  **modifier** phase is green or yellow (`anyServedActive`). Use it to drop a right-turn overlap
  during a specific conflicting phase. The type + modifier phases are edited on the OVL screen.

FYA stays the per-phase `permissivePhase` mechanism (§4); the remaining typed-overlap work (a
`PPLT FYA` overlap type and lead/advance-green timers) is still roadmap.

---

## 5. Actuation / volume-density timing (MAX 2, BK MGRN, added initial, gap reduction)

These actuated features live as per-phase timers and are computed by the pure, world-free helper
`AdvancedActuationTiming` (so the math is unit-tested directly), then consumed in `RingBarrierState`'s
green-interval logic:

- **`MAX 2`** — `effectiveMaxGreen(max1, max2, useMax2)`. `max2` (when set) replaces Max 1 **during
  coordinated operation** (a common ASC/3 pattern), and for the phases a pattern selects it for
  (the pattern's MAX 2 select, §5c "What else a pattern carries"); free operation otherwise uses
  Max 1. `0` disables it.
- **Added Initial / Max Initial** — `addedInitial(queueAtStart, perVehicle, maxInitial)`. Adapted to
  this mod's presence-count detectors: the **queue length at green start** (not actuation pulses
  during red) earns extra guaranteed initial green, `perVehicle` ticks each, capped at Max Initial.
  Folds into the effective minimum green.
- **`BK MGRN`** — folded into `effectiveMinGreen(...)`: when a bike call (protected-zone detection)
  is present at green start, the phase is guaranteed at least the bike minimum green.
- **Gap reduction** — `effectivePassage(passage, minGap, timeBeforeReduce, timeToReduce, greenElapsed)`.
  After `timeBeforeReduce` of green, the passage shrinks linearly from its full value to `minGap`
  over `timeToReduce`, so the phase gaps out sooner under sparse demand. Disabled when `timeToReduce`
  or `minGap` is 0.

The engine snapshots `queueAtStart` and `bikeCall` on the `RingRuntime` at green start. All four
parameters are edited on the **ACT** GUI screen (Mx2 / BkG / AdI / MxI / Gap / TB4 / TTR).

### Phase exclusions (EXC)

The ring-and-barrier model takes any two phases on the same barrier in different rings as
compatible, and runs them together. On a very wide junction two of those movements can cross: a
boulevard's two lefts (phases 1 and 5) sweep paths that meet inside a box a hundred blocks long.
A phase's **exclusions** (`TrafficSignalProgrammedPhase.getExclusionMask()`, NBT `ex`, an int
array of phase numbers; a hand-typed list `ex:[5]` reads too) bar such a pair from ever timing
together, and either phase listing the other is enough (`TrafficSignalProgrammedPhasePlan.excludes`).
The MAP screen's **EXC** column sets one partner per phase and keeps the pair written both ways
round; a list of several survives from NBT and shows as `x5+`. (ASC/3 programs the same idea as
its phase concurrency table.)

The engine honours an exclusion in four places:

- **Selection.** A ring never starts a phase excluded by the phase the other ring is serving, in
  any interval including its red clearance (`excludedByOtherRing`, checked by the forward
  sequence, conditional service, the within-barrier wrap, the coordinated yield's re-serve, dual
  entry and the rest phases). In the forward sequence the ring **waits** at that slot
  (`RingRuntime.exclusionWait`, sequence position left before it) instead of skipping past: a
  skipped phase would wait for the next cycle every time both lefts were called, and the ring
  serves it the moment the other phase has cleared. Dual entry leaves a waiting ring alone, or it
  would companion past the waiting phase. The within-barrier wrap and the coordinated yield's
  re-serve wait the same way when the called phase they reach is excluded (issue #359: skipping
  it restarted a recalled through, the other ring's termination was wasted, and the excluded left
  starved for as long as no other barrier called). The waiting ring records the phase
  (`RingRuntime.exclusionFor`), and the other ring, going idle, starts nothing excluded beside it
  (`excludedBesideOtherRingsWait`). A ring that was already waiting keeps its turn, so two idle
  rings never wait on each other.
- **Coordination windows.** Each ring's windows tile its splits on their own, so a phase
  excluded beside the other ring's phase can get a window that phase holds: with `r1:[1,2,..]`,
  `r2:[5,6,..]` and 1 excluding 5, 5's window opened at the barrier start beside 1, its
  permissive period had closed by the time 1 cleared, and 5 was never served under
  coordination, while FREE served it after 1 every cycle (issue #361).
  `spaceExcludedWindows` now gives the phase that waits a window that keeps its start (the ring
  sits at that slot for the whole wait, so acceptance, the coordinated yield and the hold above
  still work) and ends no earlier than the excluding phase's window end plus its own split. The
  phase that comes up first keeps its window: the earlier one, or ring 1's on a tie. The time
  comes out of the waiting ring's next coordinated phase (else its last phase on the barrier),
  never out of the barrier, so the cycle, the other windows and every yield point stay put. Splits
  that budget the wait (ring 2's `5 + 6` equal to ring 1's `2`, so ring 2 totals `1 + 5 + 6`)
  leave the coordinated phase exactly its split; splits that do not shorten it by the wait.
  `findBarrierMisalignment` counts the wait in a ring's total. Excluded windows that do not
  overlap (a lead-lag order) are left as they were.
- **Termination.** `conflicts()` counts an excluded phase as conflicting demand, so a call on
  phase 5 gaps phase 1 out, runs its max-green timer and is never held at the barrier.
- **The conflict monitor.** `checkExclusions` throws if both rings show an excluded pair green
  or yellow, and the controller faults into flash with the message, as on a skipped yellow.
  Selection never produces it, so a hit is an engine bug. `validate` refuses a preempt whose
  track-clear, dwell or exit set holds an excluded pair, since a preempt serves its sets outside
  the rings.

With `r1:[1,2,..]` and `r2:[5,6,..]` and both lefts called, the result is `1` then `2+5` then
`2+6`: the left that comes up first runs while the other ring waits. A lead-lag order
(`r2:[6,5,..]`) gives `1+6` then `2+5`, which serves both lefts with no dark ring, and is the
better program where the volumes allow it; the exclusion is what makes it safe however the
timing falls (phase 6 gapping out early can no longer bring 5 up beside 1).
`PhaseExclusionTest` drives both orders.

### Phase options: Soft Recall & Rest in Walk

- **Soft Recall (`SF RCALL`)** — a `SOFT` phase places a *conditional* call
  (`placeSoftRecallCalls`, run once per tick before demand is read): it is called whenever no
  **unserved** phase with demand of its own (hard recall, vehicle, ped, latched call, overlap
  detection) conflicts with it. That is what brings the controller back: once the side street's
  traffic clears, the soft call is the conflicting demand that lets the side street gap out, the
  rings cross back to the soft phases and rest there (a soft call cannot conflict with the phase
  resting on it). Vehicles extending a green already being served are extensions, not a waiting
  call, so a side street under continuous traffic maxes out against the soft call instead of
  holding green for good. Unlike `MIN` a soft recall never forces a cycle — while an unserved
  conflicting phase has real demand the soft call is withheld, so continuous cross demand can
  starve it (use `MIN` for a phase that must be served every cycle). Two *conflicting* soft phases
  supply each other's conflicting call and alternate like a pair of `MIN` recalls; put soft recall
  on a compatible pair (2 and 6). Soft calls are judged against real demand only, never other soft
  calls. `restPhaseForRing` also prefers a soft phase when the rings park with nothing at all
  calling (coordinated phase → soft-recall phase → first active phase), and both rings always rest
  on **one** barrier — ring 1's choice fixes it and ring 2 picks on that barrier or stays dark.
  Set via the MAP **RECALL** column.

  *History:* until 2026-09-04 a `SOFT` phase placed no call at all and only steered the rest
  selection, which runs only when both rings are parked with no demand — after the first
  side-street service the ring never parked again (a green with nothing conflicting rests in
  place), so the controller sat on the side street for good and SOFT looked ignored.
- **Rest in Walk (`REST IN WALK`)** — a per-phase flag; while the phase holds green with nothing
  else calling, the WALK indication is recalled (held) instead of don't-walk. This applies whether
  the phase was entered as the no-demand rest **or** served by a call and then left holding green
  (`advanceRing` re-flags it resting each tick it holds without conflict) — so it doesn't run its
  ped clearance once and then sit in don't-walk under a still-green vehicle signal. When a
  conflicting call arrives, the rest-in-walk clearance re-arms a full flashing-don't-walk before the
  phase yields — but a WALK still inside its own walk time (a phase re-flagged resting during its
  first WALK) times out first; a WALK is never cut short of its walk time. Set via the MAP **PED** column, which cycles the combined ped options: `no` / `PedR`
  (ped recall) / `Walk` (rest in walk) / `P+W` (both).
- **Compatibility-aware termination + within-barrier wrap** — a green yields only to demand that
  actually *conflicts* with it (`demandConflictsWith`/`conflicts`): a call conflicts when it is on
  a different barrier, in the same ring, or is the phase's FYA permissive partner (a left and its
  opposing through are a crossing pair even under a nonstandard cross-ring sequence). A call on the
  same barrier in the *other* ring — e.g. a left beside its adjacent through — clears only the
  phases it crosses; the compatible green keeps running. When the ring that cleared has no forward
  phase left and every calling phase is on the current barrier, it **wraps within the barrier**
  (`fillIdleRing` wrap fallback) and serves the called phase directly instead of parking — parking
  would force a full both-ring re-cross, needlessly cycling the compatible green through
  green→yellow→red→green. **MAX 1** follows NEMA semantics: the max-green timer starts at the first
  conflicting call's registration (`RingRuntime.maxStart`) and resets if the call drops, so an
  unopposed recall/rest green rests indefinitely instead of maxing out for nobody. A phase
  *resting* in green (the no-demand rest, or the rest phases a controller comes up on leaving
  flash) times MAX like any other once a conflicting call registers: only the coordinated phase is
  exempt from max-out (issue #317: a FREE rest phase with vehicles standing in its zones could
  otherwise only gap out, and the side street waited for good). Force-off still skips a resting
  phase.
- **Dual Entry (`DUAL ENTRY`)** — a per-phase flag. When one ring is serving a called phase on a
  barrier and the other ring has no call of its own, the idle ring serves its first active dual-entry
  phase on that barrier so the intersection isn't left with one direction dark (`fillDualEntry`).
  The entered companion is flagged (`RingRuntime.dualEntry`) and **rides with the other ring's
  barrier service**: cross-barrier demand alone never ends it — critical under coordination, where
  the coordinated main-street phases are *always* called and would otherwise strip (or block) the
  side-street companion entirely. It yields only to within-barrier demand it conflicts with
  (`withinBarrierConflict`: same ring or FYA permissive pair on the same barrier), or when the
  companion ring finishes its barrier work (`ringWorkingBarrier`: not green and no further called
  phase to serve here, forward or via wrap) — so the pair clears *together*. While riding, the
  companion's own coordinated force-off is exempt (its split applies only when served on its own
  call), and a companion is never entered off another companion's green (mutual riders would hold
  each other forever).
- **Conditional Service** — a per-phase flag, typically on a lagging left. When a ring finds no
  forward phase called on the barrier, it may re-serve (**at most once per barrier visit**, guarded
  by `condServiceUsed`) an earlier conditional-service phase that has reacquired a call, before the
  barrier crosses. The classic use is a lead-lag left turn that re-fills after its through.
- **Locking detector memory (`LOCK` / ASC-3 vehicle call memory)** — a per-phase flag
  (`TrafficSignalProgrammedPhase.lockCall`, MAP **LOCK** column). Default (non-lock) is presence
  detection: a call exists only while the sensor zone sees a vehicle — right for stop-bar zones,
  where a car that clears on a permissive FYA flash should drop its call. With LOCK set,
  `RingBarrierState.updateLockedCalls` latches a vehicle call registered while the phase is not
  being served green (`lockedCalls[]`, transient like the rest of the runtime), `isCalled` treats
  the latch as demand, and `startGreen` discharges it — pulse-detector behavior: service is
  guaranteed once anything touched the zone, even if the vehicle leaves. Under coordination a
  latched call still waits for its permissive window to open before it registers — but once it
  registers inside the window it is **accepted** (`windowAccepted[]`) and survives the window
  closing, until served or the demand drops. Without that acceptance latch, the coordinated
  phases' rest-in-walk ped clearance could outlast a tight window and the re-gated call would be
  erased mid-sequence — the mains would recycle WALK → FDW → WALK every cycle and the locked side
  street would never be served.

- **Dual-entry limits (2026-09-04 audit)** — a companion that picks up demand of its own (a
  vehicle in its zone, a button press) drops the `dualEntry` flag and is an ordinary served phase
  from then on: it extends on its passage timer and is subject to force-off, the coordinated yield
  and cross-barrier conflict. (Left flagged it had no split, so under coordination a companion with
  traffic held the mains out for a full max green after its companion had cleared.) And dual
  entry is an *entry* rule, not a re-entry rule: a ring remembers which green it last cleared
  beside (`RingRuntime.clearedAlongside` vs the other ring's `serviceSeq`) and never re-enters a
  companion beside that same green — otherwise a companion cleared for a call that then dropped
  went green → yellow → red → green for nobody. The ring waits at the barrier for the next cross.
  A flagged companion also ends without gapping out (issue #275): with no demand of its own, its
  only extender is MAX recall, which re-arms the passage timer every tick, and a coordinated phase
  dual-entered on MAX recall is exempt from max-out, force-off and the coordinated yield too — so
  once the ring it rode with had finished, nothing ended it and the controller froze in that green.
- **Pedestrian call on a phase already in green** — served when nothing conflicting is waiting
  (`advanceRing`: the walk is recycled — a real controller does the same for a resting phase);
  with a conflicting call the phase terminates and the latched request recalls it. Before this a
  button pressed after the walk had finished, or while the phase rested with no ped service, was
  never served, and since the requester resets only on WALK/FDW it stayed lit for good. The
  no-demand rest path (`restRing`) also keeps the ped service `startGreen` armed — it used to
  overwrite it with the rest-in-walk flag, silently dropping a ped recall on the rest phase — and
  the rest-in-walk clearance re-arm applies only to rest-in-walk phases (a finished, timed ped
  service is not re-run as an extra FDW when a conflict arrives).
  A **coordinated** phase recycles its walk only inside its pedestrian permissive period while a
  conflicting call waits: the new walk, its clearance, yellow and red must end by its window end,
  or the request waits for the next walk. Its conflicts' windows have not opened, so they do not
  count as conflicting there, and on the UWS W-E4 program (`UwsWe4ReplayTest`) a button held on
  coordinated phase 6's crosswalk recycled the walk at local 300 with 220 ticks left to the yield
  point: 6 held green 80 ticks past it, 5 started 80 late and cleared into barrier B, and under a
  cold start it cost 3 and 8 whole cycles. A press on coordinated phase 2's crosswalk just
  before its yield point did it at once: 2 held green 200 ticks past its yield point, and ring 1
  skipped 3 that cycle. The rule holds with **nothing** calling at the press too: on a UWS
  junction (ring 1 [1, 2, 4], ring 2 [5, 6]) a W press 60 ticks before phase 2's yield re-ran the
  walk, a phase 4 press a second later then missed barrier B's window, and 4 (no slack) waited a
  cycle (`CoordinatedLatePedestrianTest`). Outside its window the request waits for the walk at
  its window start.
- **FYA flash hold is decided on "next"** — `computeFyaHoldFlash` holds a called left's flash
  only when that left is what its ring will serve next on this barrier (`servesNextOnBarrier`:
  forward sequence, conditional service, or the within-barrier wrap). A left whose slot the ring
  has already passed is not served before the cross when the other barrier has demand (NEMA: it
  waits a cycle); holding it anyway flashed the arrow through the all-red and then had the output
  clearance paint a solid yellow arrow over the cross street's green. The wrap is only predicted
  when no other barrier has demand even before coordination's window gate (issue #318): the
  wrap is decided when the ring goes idle, and under coordination the cross street's call is
  accepted just as the through's clearance ends, so a wrap predicted from the gated calls
  mid-clearance did not happen. A plan re-sent with `/blockdata` used to keep the running engine
  (fixed since: see "Rewriting the plan of a running controller" below), and a lead left served
  in FREE just before the switch into coordination was accepted again in its window, which made
  that case show up on the first cycle after programming.
  The hold also needs a flash to hold: it applies only while the permissive phase is up and past
  its delayed green. With a leading pedestrian interval on the opposing through, holding before
  that through had greened flashed the arrow while it was still red and the crosswalk was
  walking, then a steady yellow arrow over the walk when the hold dropped. And the hold reads a
  call committed on the same tick (phase next): without it the arrow showed a one-step steady
  yellow as the opposing through went yellow, then flashed again (`FyaLeadingPedestrianTest`,
  replaying the UWS W2-E4 and RIM-E5 programs).

- **Rewriting the plan of a running controller** — `/blockdata` (which merges into the tile
  entity's NBT and re-reads it, whether the write is the whole `tcAdv` or only `tcAdv:{co:...}` or
  `tcAdv:{ph:[...]}`), or any other NBT write into a live controller, used to swap the program
  under the engine and leave the old `RingBarrierState` running on it: its rings, windows,
  acceptances and commitments all from the old program. `readNBT` now compares what the engine
  runs on (the plan, the circuits, red+amber and green flash) before and after, and when it
  changed on a controller whose engine is running it restarts the engine
  (`restartAdvancedRuntime`, also used by the whole-plan import). The fresh engine takes over
  from the phase on display (`RingBarrierState.beginAfter`): every vehicle head goes to red,
  the green and FYA ones through their yellow (the output clearance, timed by the plan's longest
  yellow), all red holds for the plan's longest red clearance, and the rings then come up on the
  rest phases as out of flash. The conflict monitor checks the whole changeover. A re-read that
  changes nothing leaves the engine alone. A write that also sets `tcOm` to something other than ADVANCED (a full
  write with `tcOm:0`) was already a mode change: the next tick leaves FLASH for ADVANCED and the
  engine restarts there. Pedestrian heads showing WALK or FDW go straight to don't walk at the
  changeover, as at preempt entry.

- **A restart over a live display goes through the start-up flash** (issue #445) — the ring
  engine is not saved, and a new `RingBarrierState` knows nothing of what the heads show: it
  comes up on the first barrier's first called phases at once. Two things used to start one over
  a live display. A controller reset (`resetController`: every single panel edit, a link or
  unlink, a timing change, a rebuilt phase cache) dropped the engine and forgot the phase on
  display, and a chunk load restored the phase on display from `tcCp` but not the engine. Either
  way the next tick took whatever was green, and every overlap with it, straight to red and
  brought the first phases up in the same tick: on the reported junction phase 6's bike overlap
  green to red with no yellow while phase 5's bus crossing went green. The conflict monitor saw
  nothing, because the reset had cleared the phase it compares against and a new engine's first
  phase was exempt. Now the controller restarts as a real cabinet does when its program is
  touched: `TrafficSignalStartupFlash.restartsThroughFlash` (configured and operating in
  ADVANCED, not faulted, a phase on display) arms the start-up flash from `resetController`
  when an engine is running. The controller flashes for `DURATION_TICKS` in its configured
  flash and then comes up on the rest phases, exactly as when its power returns. So **every
  panel edit on a running ADVANCED controller flashes the junction for the start-up flash
  time**; a batch of edits made during the flash does not extend it. A mode change, a fault and
  a power loss keep their own behaviour, and a program rewritten by NBT or imported whole still
  takes over through the changeover clearance above without flashing. A chunk load does not
  flash either (next item). No new engine ever cold-starts over a live display, and its first
  phase is not exempt from the conflict monitor.
  NORMAL resets go through the same flash (its reset put the all-red up at once, a green to red
  with no yellow); see TRAFFIC_SIGNAL_SYSTEM.md, "Restarting over a live display".
  `OverlapClearanceReplayTest` replays the junction's program: the engine started bare over the
  display shows the reported fault at 360 of 700 start points, and the restart through flash
  keeps every rule from all 700.

- **A chunk load adopts the stage on display, without a flash** — the first fix for issue #445
  sent a chunk load through the start-up flash too, and a server with players coming and going
  flashed its junctions every time a chunk reloaded. A chunk load is not an edit: nobody touched
  the program. So the controller now saves a small summary of the ring stage with the phase on
  display, `tcAdvRt` (`RingBarrierState.ServedState`, written by `writeNBT` whenever an ADVANCED
  engine runs normally with a phase on display; `servedState()` is `null`, and nothing is
  written, during a changeover clearance, a preempt, a transit grant or queue jump, or while the
  output stage holds a head in a yellow the rings did not time). It holds the barrier, the
  phase-next and locked calls (`cc`, `lk` bit masks, only when set), and per ring (`r1`, `r2`, six
  ints) the phase (0 idle), its stage (green, flashing green, yellow, red clearance, delayed green,
  red+amber), its pedestrian interval, the rest, dual-entry and cleared-alongside flags, its
  sequence position and how long its green had run. On the first tick after a chunk load
  (`advancedRuntime == null`, ADVANCED, a phase on display, not faulted, not leaving flash:
  `TrafficSignalStartupFlash.adoptsOnChunkLoad`), `takeOverAfterChunkLoad` builds the engine:
  - If the summary is there and every linked head in a loaded chunk shows what the phase on
    display gives it (`TrafficSignalPhase.findHeadNotShowing`: block colour plus the head tile
    entity's FYA, red+amber and green flash flags; pedestrian heads by colour; push buttons and
    unloaded heads skipped), the engine adopts the stage (`RingBarrierState.beginAdopting`).
    Its first tick sets the rings to it, after the coordination windows are computed and before
    any demand is read, and every interval restarts from that tick, so nothing is cut short: a
    green restarts its minimum green and passage (it may run long, which is legal) and keeps
    resting if it rested; a flashing green flashes its whole flash time; a yellow runs a whole
    yellow, then its red clearance; a red clearance runs a whole red clearance; a delayed green
    or a red+amber runs its whole length; a WALK runs its whole walk again, an FDW its whole
    clearance, a don't walk stays; an idle ring stays idle at its sequence position. On a
    coordinated plan a green instead keeps the time it had run (`greenStart` set back by it), so
    that its yield point and force-off stay where the background cycle, which is the world
    clock's, puts them; the window bookkeeping (`servedWindow`) is redone as at any green start
    and `coordinatedEntry` is off, since the engine is already in step. A stage the plan cannot
    run (a phase disabled, wired to no circuit, moved to another ring or barrier, excluded beside
    the other ring's) makes that first tick clear from the display instead
    (`findAdoptionProblem`).
  - **Safety net.** The adopting engine's `lastApplied` is the phase on display, so a perfect
    adoption returns nothing on its first tick. The controller keeps it only if that first output
    reproduces the display head for head (`RingBarrierState.reproduces`: vehicle heads as
    displayed, red+amber, flashing green and FYA included, and the pedestrian heads); otherwise
    it drops it for `RingBarrierState.takingOver` (below) in the same tick. Each outcome logs a
    debug line.
  - Otherwise (no summary: a save from before it was kept; heads that disagree: a head chunk
    saved at another time than the controller, still showing an older phase; or the safety net)
    the engine takes over from the display through the changeover clearance, as a program write
    does (`beginAfter` + `beginOnRestPhases`): greens and FYA through their yellow, all red for the
    longest red clearance, then the rest phases. No flash.
  A reset after that (any edit, a rebuilt phase cache) finds an engine running and flashes as
  before. `ChunkLoadAdoptionTest` reloads the issue's program at all 700 start points (all
  adopted, nothing on the street changes, every rule holds after), with red+amber and green
  flash on, under changing demand with both preempts and transit calls, with disagreeing heads
  and with no summary; checks that an adopted walk, flashing don't walk, yellow and red clearance
  each run in full; and `CoordinatedRestartInStepTest` reloads a coordinated plan at 40 points of
  each of two cycle lengths: all adopted, every MAX-recall phase green in every cycle after and
  no whole-cycle dwell. `ControllerChunkLoadTest` does the whole chunk load through the tile
  entity in a stand-in world, forty times in a row.

- **Circuit keys load at their own index** — `tcCrc` holds one compound per circuit under its
  index, "0", "1", and so on. The loader used to count the keys and read "0" to count-1, so a
  write with a gap (0 to 5, then 12 and 13) loaded as eight circuits with the last two empty,
  and whatever named circuit 12 drove nothing. `TrafficSignalControllerCircuits.fromNBT` now
  reads every key: each circuit loads at its own index and a gap is padded with empty circuits
  (that write loads as 14). A key that is not a whole number from 0, or is past
  `MAX_CIRCUIT_INDEX` (255), is skipped with a warning in the log. The list saves with
  contiguous keys. The pruning of empty circuits at the end of the list
  (`pruneTrailingEmptyCircuits`) stops, in ADVANCED, at the highest circuit a programmed overlap
  names, so an overlap whose circuit has no heads yet is not left pointing past the end.

- **Phase next (call commitment)** — when a phase begins terminating (green → yellow), every
  called, unserved phase that conflicts with it is latched in `committedCalls`
  (`commitConflictingCalls`) and stays called until served (`startGreen` discharges it; a phase
  that becomes unservable drops it). NEMA fixes the next phase at the start of yellow, so the
  car that ended the mains gets its green (at least min green) even if it leaves the zone during
  the clearance; before this the mains cleared and simply went green again for nobody, and a
  dual-entry companion could re-enter beside the same green. A committed call was accepted when
  it was committed, so `isCalled` does not re-gate it on the coordination window. Soft calls are
  committed the same way, which is what carries one through the clearance it caused.
  The coordinated yield commits its call too. Its yield point is decided on *raw* demand,
  because the waiting phase's window has not opened and so cannot have accepted the call; the
  commitment made from accepted calls therefore missed exactly the call the yield was for. When
  that call dropped during the clearance (a presence call clearing, a car turning away), nothing
  was left to serve and the coordinated phases went yellow, red and green again for nobody: the
  phantom clearances seen on the Alto Springs Main St corridor. At yield time the engine now also
  commits every raw conflicting call that will be startable once the clearance is over
  (`startableIn`, the same test the yield itself uses), so the phase it yielded for is served.
  `PhantomClearanceTest` replays the corridor's eight real plans: seeded random demand over 20
  cycles and 6 seeds per junction found 177 such clearances before (16 to 34 per junction) and
  none after.
- **FYA permissive pairing is validated** — `validate` rejects a left whose permissive phase is
  itself, not a phase, or on the *same barrier in the other ring*: the rings can serve such a pair
  concurrently and nothing on the service path consults `conflicts()`, so a hand-set pairing like
  1↔6 would show the green arrow beside the "opposing" through. The ring/barrier structure is the
  only conflict guard, and this keeps the pairing inside it.
- **Barrier alignment advisory** — `findBarrierMisalignment` (reported once per load with the
  split-shortfall advisory) compares each barrier's typed split total between the rings. Windows
  are laid out per barrier, so a barrier runs the longer ring's total and the shorter ring's
  phases are stretched to fill it; the advisory says so, because those phases then run longer
  than typed. A barrier only one ring has phases on (a T intersection) is not compared: that ring
  alone sets its length and the other waits at it. Advisory rather than fault, like the shortfall.

### Preemption clearances

A preempt's trigger is a circuit plus either a movement (that circuit's sensor zone) or **DET**,
the circuit's preempt detectors, which a real ASC/3 takes from its optical preemption inputs; see
"The preempt detector" in TRAFFIC_SIGNAL_SYSTEM.md. The clearances below are the same whichever
input called it.

Every preempt stage change that takes a movement from green to red runs a yellow then red
clearance timed from the phases it clears (`preemptClearance`):
- **Yellow:** the longest `ye` of those phases.
- **Red:** the longest `rc` of those phases, or, when none has one, the plan's longest `rc`
  (`entryClearanceRed`).
- **Fallback:** 70 / 40 ticks only for a plan with no timing at all.

The stage also waits until any head the output clearance is still holding yellow (a flashing
left the preempt dropped, an overlap) has been red for that red clearance too (`stageCleared`).
Until #371 it was a fixed 70 / 40 whatever the plan said, so the walks and greens resumed after a
preempt came up 40 ticks after the dwell heads went red on plans that program 60. After a
dropped FYA arrow the gap was only 30.

| Stage | Shows |
|---|---|
| `ENTER` | whatever was green/yellow at the call clears yellow → red — except a movement the first stage serves anyway, which continues green; ped heads that were in WALK/FDW flash don't-walk through the entry (a truncated clearance, which MUTCD 4D.27 permits on entry to preemption) instead of snapping to don't-walk |
| `TRACK_CLEAR` | the track-clear phases green (100 ticks) |
| `TRACK_EXIT` | track-clear phases that are **not** dwell phases clear yellow → red while those that continue stay green; skipped when every track-clear phase continues into the dwell |
| `DWELL` | the dwell phases green until the call drops and `minDwell` has elapsed |
| `EXIT` | the dwell phases clear yellow → red, then normal service resumes: on the preempt's **exit phases** (`ex`) when it names any (each in its own ring, on the barrier of the first, none beside one it is excluded from), otherwise from the calls |

Before the audit `TRACK_CLEAR` went straight to `DWELL` (conflicting greens together, with the
output clearance painting the track-clear heads yellow *beside* the dwell greens), and `EXIT` was
a 40-tick all-red — shorter than the yellow the output clearance synthesises for the skipped
dwell clearance, so the dwell heads were still yellow after the resumed phase had gone green.
`buildForMovements` is the builder entry that lets a stage mix continuing greens with clearing
movements and per-movement ped intervals.

**Flashing yellow arrows in a preempt (#370, #374).** An FYA left (or FYA left overlap) that the
preempt does not serve never *starts* flashing during it. An emergency vehicle's dwell on SB used
to bring up the NBL arrow, which tells the left it may turn across the approach the vehicle is
coming down. So:

- A left that is **not flashing** when the preempt begins (red, or in its own protected
  interval) is held red from entry to exit, whatever its permissive phase does.
- A left that **is flashing** when the preempt begins keeps flashing while its permissive
  (opposing through) phase stays green, and clears with it: solid yellow during the through's
  yellow, then red. Taking it to yellow and red while the opposing through stays green into the
  dwell is a yellow trap: the turning driver reads the yellow as oncoming traffic stopping too
  (#374). Once its through has cleared, it is held red for the rest of the preempt, even if the
  through greens again.

"Flashing at entry" is read from the heads on the tick before the preempt, not inferred from
the phases (`RingBarrierState.captureFlashingLefts`). A preempt's **permissive lefts** flag (NBT
`fy`, the preempt page's *Lefts* cell, `permissiveLefts` in the JSON bridge) lets every left
flash beside its permissive phase, for a transit preempt where that turn is wanted. It is off
by default.

Dual Entry and Conditional Service are set via the MAP **OPT** column, a combined cycle:
`-` / `DE` / `CS` / `D+C`.

## 5a. Flash program (MAP `FLSH` column)

### The problem
Flash mode is built from `TrafficSignalPhases`' precomputed `FLASH_1` / `FLASH_2` phases, whose
yellow-vs-red decision comes purely from a circuit's **ordinal** position: circuit 1 flashes yellow,
the remaining odd circuits flash red on the first half-cycle, even circuits on the second. That
works when circuits happen to have been linked in street order — the NORMAL-mode assumption. An
ADVANCED intersection generally violates it: circuits are linked in whatever order the operator
wired them, the main street may be C3, and one circuit can carry several movements. Switching such a
controller to flash lit the wrong approaches yellow.

### Our model
A per-phase `TrafficSignalFlashOverride` (`AUTO` / `YELLOW` / `RED` / `DARK`, NBT key `fo`) on
`TrafficSignalProgrammedPhase`, edited from the MAP **FLSH** column (`--` / `YEL` / `RED` / `off`).

As long as every phase is `AUTO`, nothing changes — the legacy flash phases are used verbatim. As
soon as **any** phase carries an override (`TrafficSignalProgrammedPhasePlan.hasFlashOverrides()`),
`AdvancedFlashProgram.build(...)` replaces `FLASH_1` / `FLASH_2` with a programmed pair:

- **Alternating by barrier.** A phase lights on the half-cycle its barrier owns — barrier A
  (`φ1, φ2, φ5, φ6`: the main street and its lefts) on the first, barrier B (`φ3, φ4, φ7, φ8`: the
  side street) on the second — and is explicitly dark on the other. This keeps the familiar
  main-versus-cross wig-wag of the legacy flash, but derives it from the phase map instead of the
  order the circuits happened to be linked in.
- **Fail-safe.** Any vehicle head not claimed by an overridden phase flashes **red**, on barrier A's
  half-cycle.
- **Movement-scoped.** A phase's heads are resolved from its `(circuit, movement)` pair with the
  same mapping `AdvancedPhaseBuilder.applyServed` uses, so a through phase carries its concurrent
  right turn and a left phase carries both its protected and permissive lenses. Two phases on one
  circuit can therefore flash yellow (through) and red (left) independently. If two enabled phases
  claim the same heads, the higher phase number wins.
- **Ped facilities are dark**; beacons stay solid yellow in both halves (the TESR flashes them, so
  alternating here would double-flash); `doesFlash()` block-type filtering still forces
  non-flashing head types off.
- A `PED`-movement phase has no vehicle movement, so its FLSH cell reads `n/a`.

Because the program lives in the precomputed phases rather than in the ADVANCED tick path, it
applies to **every** way the controller reaches flash: operator-selected `FLASH`, nightly fallback,
and power-loss fallback. `allRedFlash` still wins (it routes to the all-red FAULT phases), and the
fault flash is unchanged.

`Load Std 8-Phase` prefills the standard program: major-street throughs (φ2/φ6) `YEL`, minor-street
throughs (φ4/φ8) `RED`, every left `RED`.

Any edit that can change the programmed flash — `ph.flash`, `ph.circuit`, `ph.movement`,
`ph.enabled`, `loadTemplate` — regenerates the cached phases
(`TileEntityTrafficSignalController.affectsProgrammedFlash`).

## 5b. Coordination: yield points and offset correction

### What the ASC/3 does

A coordinated controller runs a fixed background cycle and gives each phase a **split** — the time
that movement owns end to end, *green plus its yellow and all-red*. The coordinated phase (usually
the arterial through) is the slack: it rests in green and gives up time only at its **yield point**,
the moment it must begin clearing so the next phase's green starts on schedule. When the controller
drifts off its offset, an offset-correction mode pulls it back; `Add Only` (dwell) does so purely by
running the coordinated phase long, never by shortening another phase's split.

### Our model

Splits tile the cycle into permissive windows barrier by barrier (a barrier is as long as the
longer ring's total on it, and a ring with no phase on a barrier waits at it; a phase that waits
for one excluded beside it in the other ring gets a window that holds the wait, see
[Phase exclusions](#phase-exclusions-exc)), and **every phase terminates at its yield
point** — window end less its own clearance — rather than at the window end. Non-coordinated phases
force off there; the same point gates whether a new call is even accepted, since a call arriving
later cannot be served this cycle.

The coordinated phase has a yield point too, budgeting the pedestrian clearance it still **owes**
(a ped recall has normally finished by then; a phase resting on WALK recycles its walk and still
owes the full interval) plus yellow and red. It ends a coordinated green, with one exception below:

- Before it, gap-out and conflicting calls **cannot** take the phase off green — it holds past max
  green (coordinated phases are already max-out exempt).
- A call **across the barrier** is one decision for both rings, since the barrier crosses
  only once both have cleared:
  - The call must still be startable once the *slower* ring has cleared (`barrierClearTime`:
    the longer of its remaining minimum green and walk, then its clearance).
  - While the other ring has more to time than this one, this ring holds green and yields
    when its clearance ends with the other's. Yielding at once sat it red beside a green it
    does not conflict with.
  - When either ring's coordinated phase yields for such a call (`crossYieldWanted`), the
    other's follows on the same tick, even before its own yield point or while it dwells
    outside its window. If the call could not start in time, neither yields and both dwell.
    After a preempt exit, one through used to yield early for barrier B's window while the
    other (still in the minimum green behind its leading interval) missed it, and its ring sat
    dark beside the other through for a cycle (#372, `PreemptCoordinationResyncTest`
    replaying Madison Ave x 86th).

  A call on its own barrier still ends it at the yield point.
- A **lead** (the first phase of its ring on a barrier, not coordinated) may start **early**,
  when the rings reach its barrier before its window opens because the barrier before gapped
  or maxed out (`beforeLeadWindow`). Its window position used to wrap round to the end of the
  cycle there: the call was refused, the coordinated phase behind it started early, and the
  lead was cut in after it or skipped every cycle (#369, `CoordinatedEarlyLeadTest`). The early
  start has these effects:
  - The call is accepted for the window about to open.
  - The lead is not forced off as outside its window.
  - The service counts for that window, so the window does not accept the call again.
  - It applies only while no coordinated phase is up, so a coordinated phase never yields
    ahead of the cycle for a lead that is merely early.
- A phase **behind another** on its barrier in its ring (3 then 4, or a bus phase ahead of the
  side street) starts as soon as the phase ahead has finished, without waiting for its own
  window (`effectiveWindowStart`, `inDonatedTime`). The phase ahead gives up the part of its
  split it did not use, the same as a phase nothing called gives up all of it. Before, the
  phase waited: with phase 8 alone in the other ring the rings crossed back to the coordinated
  phases, which showed a minimum green and were cut again when the window opened, and with
  splits too tight for that the phase was never served (`LagPhaseEarlyStartTest`).
  - The time is given up only once the phase ahead has ended. While it is green its split is
    its own, so a phase with traffic still runs to its force-off and the next starts at its
    own window start.
  - A coordinated phase never gives its window away to a phase behind it.
  - The service counts for the window about to open, as for an early lead.
- A coordinated phase sitting outside its own window **dwells** on green until the yield point comes
  round again. That is the whole of our offset correction, and it is add-only by construction: no
  side-street split and no pedestrian interval is ever cut short to catch up.
- The exception: outside its own window, it also yields when a waiting conflicting phase's window is
  **about to open** (a lead left at the top of the cycle, after an early return), timed so that
  phase starts at its window start. The time given up was never the coordinated phase's own.
  When that phase is in the same ring and sits **behind** the coordinated phase in the sequence,
  only the within-barrier wrap reaches it, and the wrap is closed while another barrier calls —
  which under coordination is always. So the ring remembers the phase it yielded for
  (`RingRuntime.yieldedFor`) and may wrap to that one phase, but only while the other ring is
  still working the barrier; once the other ring is done the barrier crosses instead, or the
  next barrier's phases would be skipped for a cycle. Wrapping to every committed call looped the
  barrier's phases (issue #275).

**Joining the cycle.** A fresh engine (a cold start, the end of startup flash, or a program
written to a running controller) joins the coordinated cycle in step rather than dwelling into it.
This applies only from its first tick until the rings first cross a barrier after a coordinated
phase has come up (`coordinatedEntry`). In service nothing changes: an out-of-step controller still
dwells. A chunk load that adopts the saved stage is not joining: it was in step before the unload,
the background cycle is the world clock's, and its greens keep the time they had run, so
`coordinatedEntry` stays off (see "A chunk load adopts the stage on display").
- A **program write** onto a coordinated plan clears to all red as before. The rings then fill from
  the calls the windows accept at that moment, as a cold start does. They no longer come up on the
  rest phases wherever the background cycle stands. A ring rested on a non-coordinated phase
  outside its window sat there for most of a cycle. The coordinated phase then dwelled to get back
  in step. MAX-recalled phases, the coordinated one included, went without a green for 2 to 3
  cycles after every write (issue #408). Out of flash still comes up on the main street.
- A coordinated phase that comes up inside its window too late to finish its delayed green, walk
  and pedestrian clearance (then yellow and red) by the window end comes up **without the walk**
  (`coordinatedEntryWalkFits`). The pedestrians get the walk at its next green, which starts at
  its window start. Started anyway, the walk it still owed put its yield point behind the green's
  start, so it dwelled round the cycle and skipped the other barrier.
- A coordinated phase whose open window cannot hold even its minimum green, yellow and red is
  **not started** while another phase is calling (`holdLateCoordinatedEntry`). The rings hold red
  until a window they can serve opens, normally the next barrier's at the cycle rollover. With
  nothing else calling, it comes up and rests as before.

`CoordinatedRestartInStepTest` replays the issue's program over 40 start points at cycles 1500 and
3000, as both a cold start and a program write. Every phase is green in every cycle that begins
after the rings start, and the coordinated phase never stays green through the other barrier's
time. A write that lands within the changeover clearance of the rollover can still miss a lead
whose permissive period closes during the clearance. That happens in the partial cycle the rings
start in, and no later.

A non-coordinated phase is served at most **once per window**, so a recall phase that gaps out early
does not re-register a standing call for the rest of its window.

**Permissive periods.** A non-coordinated phase may start only while it can still run its minimum
green (with its delayed green and red+amber, or its walk and pedestrian clearance when it starts
with a walk) before its yield point: the ASC/3 permissive period, which ends at the force-off
point less the phase's minimum time. Acceptance, the start of an accepted call, the phase-next
commitment and the coordinated phase's yield (at its yield point or at a waiting window's opening)
all apply it (`RingBarrierState.startableIn`). A call that has missed the period waits for the
phase's next window rather than starting late and being forced off at bare minimum green
(issue #340), and the coordinated phase no longer clears for a call that cannot be served yet,
which had it go green, yellow, red and green again for nobody: with a lead left in the
coordinated ring and no call across the barrier, every cycle at the through's yield point
(issue #339). Over-subscribed splits
(`findSplitShortfall`) keep the period open up to the yield point, as before. The choice to hold
the call rather than let minimum green override force-off follows NEMA practice: overriding
force-off would push the overrun into the coordinated phase's time every cycle, which add-only
offset correction then has to absorb.

"Has the yield point been reached" is evaluated from the **start of the green**, not from the
current cycle position — that is what separates a green that legitimately crossed its yield point
between two sparse ticks from one that only just started beyond it and should dwell.

### Simplifications

- Correction is not selectable. `Add Only` behavior is intrinsic; there is no `Shortway`, no
  `Subtract`, and no max-correction-per-cycle limit (the dwell is bounded by one cycle anyway).
- There is no master/secondary relationship between controllers. Each derives its local cycle
  independently from world time + offset, which is enough for a shared clock across an arterial.

See `TRAFFIC_SIGNAL_SYSTEM.md` § Coordination for the mechanism and the note that splits now
include clearance, which shortens side-street greens on plans tuned to the older behavior.

## 5c. Time-of-day coordination patterns

### What the ASC/3 does

A real controller does not run one coordination plan. It holds a **time-of-day table** that selects
among several patterns through the day — a different cycle length, offset and split set for the AM
peak, the midday, the PM peak and the night, because a corridor that platoons inbound at 8am
platoons outbound at 5pm and should not be coordinating at all at 2am.

### Our model

`TrafficSignalProgrammedPhasePlan` holds **four** `TrafficSignalCoordinationPlan`s indexed by
`TrafficTimeOfDaySchedule` slot, plus its own copy of the schedule and a `timeOfDayPatterns`
switch. Each pattern is a whole plan, so a pattern changes cycle length, offset, coordinated phase
set and splits together — which is what makes a corridor genuinely run differently at 8am and 8pm.

**Slot 0 is the plan a controller has always had.** A controller saved before patterns existed
reads its single plan into slot 0, and with the switch off behaves exactly as it did; the other
three write as empty compounds. There is no migration step.

The schedule itself (`TrafficTimeOfDaySchedule`, in `trafficsignals/logic`) is shared with the lane
control controller and the school zone beacon, so the road system has **one** answer to what time
of day it is. Its four slots — AM Peak, Midday, PM Peak, Night, starting 6/9/15/19 by default —
**partition the clock** rather than each holding a window: a slot runs until the next one starts,
wrapping past midnight. That makes a gap between patterns impossible to express by accident, which
a set of four independent windows does not.

### The change rule, which is a correctness rule

The active pattern is read **once per cycle, not once per tick**:

```java
static int nextCoordinationSlot(int activeSlot, int scheduledSlot, boolean coordinated,
    long localCycle, long previousLocalCycle)
```

A pattern is adopted only when the background cycle rolls over (`localCycle < previousLocalCycle`).
This is not a simplification to avoid modelling a transition — **a pattern with a different cycle
length taken up mid-cycle moves every force-off point out from under the phases that are timing
against them.** Nothing inside `RingBarrierState`'s per-tick force-off and yield maths learns that
patterns exist at all; it keeps seeing one plan.

Two cases skip the wait, and both matter:

- **Cold start.** `RingBarrierState` is transient and rebuilt on load, so `activeCoordinationSlot`
  starts at `-1` and takes whatever the clock says on the first tick. Remembering the slot instead
  would have a reloaded controller running the wrong pattern until the next rollover.
- **Not coordinated.** A FREE pattern has no cycle to roll over. Without the exemption a controller
  whose night pattern is FREE could enter it and never leave.

**A controller can give the rule up for promptness** (`patternChangeAtBarrier`, NBT `tcAdv.cpb`,
written only when on; COORD cell `@CYC` / `@BAR`; JSON `schedule.changeAtBarrier`). The rule
costs up to a cycle, and a game hour is 1000 ticks: a 2400-tick cycle can hold a 6 AM pattern
back until past 8. With the setting on, `nextCoordinationSlot` also takes a wanted pattern as
soon as both rings are at a boundary (`atPatternBoundary`): idle, clearing (where a ring crosses
a barrier), resting, or green on a coordinated phase. The last is what makes a quiet junction,
which sits on its coordinated phases all cycle, change at once. Phases then time against the new
pattern from wherever its cycle is, so the first cycle is uneven and a phase cut short can come
round a little late once; nobody waits two cycles, and from then on every phase is served every
cycle. Clearances are not involved, and the omit rules below apply unchanged. It is off by
default so that every existing corridor changes exactly as it did.

What it buys, measured on a saturated 2400-tick junction: the pattern is taken within half a
cycle (at once when quiet) where the cycle-end rule waits up to a whole one, and a phase the new
pattern adds is green within one cycle of the request (mean about 1100 ticks) where the cycle-end
rule can take about 3300. It cannot do better than that: a coordinated phase has one place in the
cycle. A junction that must answer the clock faster needs a shorter cycle or a FREE pattern,
which changes at once.

### GUI

The **COORD** screen gains two cells: `SINGLE`/`TOD`, and a pattern selector that chooses which
slot's plan the rest of the screen is editing (marked `*` when it is the one running). All four
patterns can be edited with `SINGLE` too, where they are labelled `PATTERN 1`-`4` rather than by
time of day: pattern select (below) can call for any of them without the clock table.

### Tests

`TrafficTimeOfDayScheduleTest` covers slot selection across all 24 hours including the wrap and the
NBT round trip; `CoordinationPatternTest` and `RingBarrierStateCoordinationTest` cover the
boundary-deferred adoption, the cold start and the free-pattern exemption.

### Pattern select: a manual hold and the pattern select switch

The clock is not the only thing that may choose a pattern. A stadium's junctions run an egress
plan when the game ends, whatever the time, and somebody throws a switch in a cabinet to say so.
`TrafficSignalPatternSelect` ranks three authorities, highest first:

1. **A pattern select switch that is on.** `BlockTrafficSignalPatternSwitch`
   (`traffic_signal_pattern_switch`) is a small cabinet switch box, thrown by right-click or by
   redstone: power arriving turns it on and power leaving turns it off, and it can be thrown by
   hand between edges (its `powered` state is only that edge memory). It has no tile entity and
   knows nothing about controllers. A controller is linked to it with the signal link tool
   (controller, then switch; sneak to unlink) and keeps the positions itself (`tcPsw`, up to 8),
   so one switch serves any number of controllers. Each plan says which pattern a switch selects
   (`switchPatternSlot`, default pattern 2, or none to ignore switches), so the same lever can mean
   different patterns at different junctions.
2. **A manual hold**: `manualPatternSlot` on the plan, set from the COORD screen's `Hold` cell,
   `/csm signal pattern <clock|1-4> [x y z]`, or NBT (`tcAdv.cpm`, stored as slot + 1).
3. **The clock**: the time-of-day table, or pattern 1 when it is `SINGLE`.

`plan.getWantedCoordinationSlot(world, switchOn)` is the only thing the engine asks, in place of
the clock's answer, so **a selected pattern is taken up exactly as a scheduled one is: at the next
cycle boundary** (at once on a cold start or from a FREE pattern). Neither setting restarts the
controller: `co.manualSlot` and `co.switchSlot` are the two panel actions that skip
`resetController`, because choosing a pattern is operating the controller, not reprogramming it.
Preemption is untouched: a preempt overrides whatever pattern is running, and the selected pattern
is still in force when it ends.

The controller reads its switches once a second (`readPatternSwitches`), from the block state. A
switch in an unloaded chunk reads as "what the switches last were", not as off, and that last
reading is saved (`tcPswOn`): a controller must not fall out of its event plan because the cabinet
across the road unloaded. A linked position that no longer holds a switch is unlinked.

`RingBarrierState` is server-side and transient, so the pattern it is running is copied to the
tile entity (`tcPat`, slot + 1) whenever it changes, which is at most once a cycle. The COORD
screen shows it to the right of the offset: `RUN P2 SW` (running pattern 2, chosen by a switch;
`MAN` a hold, `CLK` the clock), or `P1 > P2 SW` while the change is waiting for the cycle to end.
`/csm signal pattern` with no value prints the same in words.

The plan JSON carries both settings as `schedule.manualSlot` and `schedule.switchSlot` (-1: none).
SPATT writes neither, and an import that leaves them out keeps the controller's own.

`PatternSelectTest` covers the ranking, the save, the boundary rule for a switch and for a hold,
every phase being served on either pattern, and a preempt winning over both.
`gen_pattern_select_switch.py` writes the switch's models, textures and blockstate.

### Phases a pattern omits, and overlaps it turns off

A pattern changes timing. Some junctions need the **scheme** to change too: a part-time bus lane
whose kerb lane is a general lane off-peak (its right turn following the side street by overlap)
and a bus lane in the peak (a bus phase of its own, and no overlap, because the turn would cross
the buses). On an ASC/3 that is the split table's `OMT` mode and the pattern's overlap set. Here
it is two settings:

| Setting | Stored on | NBT | Panel | Plan JSON |
|---|---|---|---|---|
| Phases the pattern omits | the pattern (`TrafficSignalCoordinationPlan`) | `om`: int array of phase numbers, in `tcAdv.co` (pattern 1) and each `tcAdv.cop[]` entry (patterns 2-4) | COORD, `Omit` column | `omitPhases` on the pattern |
| Patterns an overlap is off in | the overlap (`TrafficSignalProgrammedOverlap`) | `op`: int array of pattern numbers **1-4**, in each `tcAdv.ov[]` entry | OVL, `Off in` | `offInPatterns` on the overlap |

Both keys are written only when they hold something, so a plan that uses neither saves as it
always did. The overlap setting lives on the overlap because overlaps are a list: removing one
renumbers the rest, and a per-pattern list of overlap indices would then point at the wrong ones.
A FREE pattern can omit phases too, and nothing needs `TOD` on: a hold or a pattern select switch
changes the scheme the same way.

**An omitted phase is, to the rings, a disabled one.** `RingBarrierState.servable(p)` is
`p.isActive()` and not omitted, and every place the rings decide what to call, serve, skip, lay a
window over or wait for asks it. No shared object is changed, so nothing has to be undone. What is
*shown* still goes by `isActive()`: an omitted phase's heads are red, not dark. Three things an
omit does not reach:

- **Preemption.** A preempt serves the phases it names whatever the pattern omits (a fire
  station's exit phase is not a matter for the time of day). An overlap the pattern turned off
  stays off inside a preempt.
- **Transit priority.** A priority plan whose transit phase is omitted is inert for as long as it
  is: no call, no early return, no queue jump.
- **A pedestrian overlap.** `isPatternSwitchable()` is false for a `PED` output: taken off in the
  middle of a walk its head would drop to don't-walk with no clearance, and nothing times one for
  an overlap alone. Its `Off in` cells show `-`.

**The change is the dangerous part**, because each pattern was written to be safe on its own and
says nothing about a phase of one running beside an overlap of the other. `updatePatternOmits`
(called from `computeCoordination`, so with the pattern the rest of the tick uses) holds what is
*in force*, which trails what the pattern says:

1. **Taking away is immediate.** A newly omitted phase stops being called at once. If it is
   green, `advanceRing` ends it as a conflicting call would, with nothing needing to be waiting:
   after its minimum green and its pedestrian clearance (never cut short), not held by a
   coordinated hold or a barrier wait, and through its own yellow and red. An overlap newly off
   stops at once and the output clearance gives its heads their yellow.
2. **Giving back waits** until no ring is still serving an omitted phase, and until an overlap
   that was just turned off has had the plan's longest yellow and red. Only then are newly served
   phases callable and newly enabled overlaps run.

So the bus phase and the right-turn overlap are never both out of red, in either direction, and a
head that changes hands between its overlap and a phase of its own gets its yellow from whichever
had it. A cold start (first tick, or out of the flash a reload or a panel edit restarts through)
has nothing showing and takes the pattern's omits as they are.

`findOmitAdvisory` logs, each time a pattern is taken up, a pattern that omits every enabled phase
(the junction shows red while it runs, which is a legitimate way to close one) or that omits a
phase it also names as coordinated (it runs without it).

**JSON.** `omitPhases` left out keeps the pattern's omits. The overlap list is replaced whole on
import, so an overlap object without `offInPatterns` keeps the setting of the controller's overlap
in the same place when it drives the same circuit and movement; otherwise it starts on in every
pattern. SPATT's schema passes overlap objects through as written and does not yet know
`omitPhases`.

`PatternOmitTest` runs the bus lane fixture free, coordinated and mixed, changing pattern at
offsets spread across the cycle in both directions, and holds every tick to two rules: no head
goes green to red without a yellow, and the bus head and the right-turn head are never both out
of red. It also covers the shared head, the minimum green of a phase omitted while green, a
preempt dwelling on an omitted phase, a pattern that omits everything, the cold start, the save
(all four patterns) and the JSON. For the change at the barrier it measures the wait against the
cycle-end rule on a 2400-tick cycle (never more than half a cycle, at once on a quiet junction),
runs the same two rules through it, and checks that two patterns with different cycles and
offsets fall into step.

### What else a pattern carries: MAX 2 select and recall

A pattern also says how long chosen phases may run and whether they are recalled (issue #442),
which is how two FREE patterns differ at all: a coordinated pattern has its splits, a free one
had nothing to change.

| Setting | NBT (in `tcAdv.co` and each `tcAdv.cop[]` entry) | COORD screen | JSON (in a pattern) |
|---|---|---|---|
| MAX 2 select | `m2`: int array of phase numbers, absent when none | `Mx2` column, `MX2` / `-` | `max2Phases`: `[2, 6]` |
| Recall override | `rc`: 9 ints by phase slot (index 0 unused), `-1` as programmed, else a `TrafficSignalRecallMode` ordinal (0 NONE, 1 MINIMUM, 2 MAXIMUM, 3 PEDESTRIAN, 4 SOFT); absent when no phase is overridden | `Recall` column, `-` / `NONE` / `MIN` / `MAX` / `PED` / `SOFT` | `recallOverrides`: `{"4": "MINIMUM"}` |

- **MAX 2 select.** While the pattern runs, a selected phase times its `MAX 2` in place of its
  `MAX 1`. The phase must have a `MAX 2` (0 keeps `MAX 1`). A coordinated pattern already times
  `MAX 2` on every phase that has one, so the select matters in a FREE pattern.
- **Recall override.** While the pattern runs the phase has the pattern's recall in place of its
  own; `NONE` is an override too (a phase on minimum recall that this pattern calls only on
  demand). The phase's `pedRecall` and `restInWalk` switches are not touched.

The engine keeps the running pattern (`RingBarrierState.runningPattern`, set in
`computeCoordination`) and asks it through `recallOf(phase)` and `patternMax2(n)`; nothing else
reads a phase's recall. Unlike the omits there is nothing to clear at a change, so both follow
the pattern on the tick it is taken up: a recall taken away stops calling at once, and a
maximum that changes under a running green is compared with the green already timed. A green is
never ended short of its minimum by either. Both are written only when set, so a plan that uses
neither saves as it always did, and a JSON plan that leaves the keys out keeps the controller's.
SPATT's schema does not yet know `max2Phases` or `recallOverrides`.

`PatternRecallMax2Test` runs a free junction on two patterns and changes between them: the
selected phases run to `MAX 2` and the others to `MAX 1`, a pattern gives the side street
recall and takes a phase's own away, maximum recall from a pattern holds a green to its
maximum, and every tick is held to no red-to-yellow, no green-to-red and no green under its
minimum. It also covers the save and the JSON.

## 5d. Transit signal priority (TSP)

### What the ASC/3 does

Priority and preemption are different things, and the ASC/3 treats them differently. A **preempt**
is the heavy hammer: terminate everything conflicting through yellow and red clearance, serve a
track-clear, dwell, exit. Coordination is lost and recovered afterwards. **Priority** does neither
— it nudges the cycle that is already running so a bus makes the green it would otherwise miss,
and the corridor stays coordinated throughout.

The mod already had `TrafficSignalPreemptType.PRIORITY`, which is a preempt. This is the other
thing.

### Our model

`TrafficSignalPriorityPlan` (NBT key `pri` inside the phase plan) holds a trigger — **a circuit
index plus a movement**, exactly how railroad and emergency preempts are triggered, **or DET**, the
circuit's preempt detectors seeing a bus (below) — a transit phase, and four bounds:

| Setting | Default | Effect |
|---|---|---|
| `maxExtension` | 200 ticks (10 s) | how far past its ceiling a transit green may be held |
| `maxEarlyReturn` | 200 ticks (10 s) | how much may be taken off a conflicting phase's ceiling |
| `minCyclesBetweenGrants` | 2 | rate limit, counted in whole cycles |
| `queueJump` | 80 ticks (4 s), at most 10 s | bus-only green ahead of the general heads; 0 runs none |

`RingBarrierState.computePriority` decides once per tick whether a call is being honoured, before
any phase is timed. `applyPriorityToMaxGreen` then adjusts one phase's ceiling, immediately after
`effMaxGreen` is computed:

- the **transit phase** gets `+ min(extensionLeft, maxExtension)`;
- a phase that **conflicts** with the transit phase gets `- maxEarlyReturn`, floored at its own
  minimum green;
- a phase that conflicts with nothing is left alone — shortening it would rob a movement that was
  never in the way.

### More than one plan

A controller holds up to four priority plans (`TrafficSignalProgrammedPhasePlan.getPriorities()`,
`MAX_PRIORITY_PLANS`), one per bus movement: on a corridor with buses both ways, the southbound
bus following phase 2 and the northbound following phase 6 each get their own trigger, transit
phase, bounds and rate limit (issue #287). Before this one plan meant one transit phase, so both
directions' detectors had to share a circuit and both buses called the same phase, which worked
only where the two bus phases happened to run together.

The engine keeps each plan's call, grant, extension budget and last grant cycle in arrays indexed
by plan. Where grants overlap, a phase any grant is extending stays extended; a phase no grant
extends is shortened toward its minimum by the largest early return of the grants it conflicts
with; a phase that two grants want to queue jump takes the longer jump.

NBT: one plan is still written as the single `pri` compound, so a world saved with one plan reads
in an older version unchanged; several are a list of those compounds under the same key, which
is also what a hand-written `pri:[{tc:7,ph:2,...},{tc:8,ph:6,...}]` gives. Trailing plans left at
their defaults (the panel creates one when it pages to it) are not written. The TSP screen's
**PLAN** cell pages through the four, and every `pri.*` action's index is the plan's.
`MultiplePriorityPlansTest` serves two buses on phases on different barriers, which one plan
cannot.

### Detector calls (DET)

The preempt detector (`TRAFFIC_SIGNAL_SYSTEM.md`, "The preempt detector") tells an emergency
emitter from a transit one, as a real optical detector does by the strobe's rate. A transit
emitter is a separate call, `TileEntityPreemptDetector.isTransitCalled()`, counted into the sensor
summary as `getTransitDetectorCalls()`. It never calls a preempt and never lights the confirmation
lamp, which is for the emergency driver. With **Circuit / move** set to DET
(`triggerOnDetectors`, NBT `td`), a circuit's detectors seeing a bus call priority instead of its
sensor zone. CSM: Vehicles' Metro bus carries such an emitter.

A priority call is also a **vehicle call on the transit phase** (`transitCall`), granted or not:
the bus is a vehicle waiting there whether or not a sensor counts it, and while it is in view it
holds the green as an actuation would. Without that a bus with no sensor under it was never
served at all. Only the extension, the early return and the queue jump wait for a grant.

### The queue jump

When the transit phase's circuit has **queue jump heads** linked (`SIGNAL_SIDE.QUEUE_JUMP`, the
circuit's `qjs` list; the one-section *Vertical Traffic Signal Add-On (Transit Queue Jump)*
showing the white vertical transit bar), a granted call runs a queue jump: the transit phase
starts its green with those heads lit and its general heads still red, for `queueJump` ticks, so
the bus leaves ahead of the queue beside it.

It is the delayed green (DLY GRN) mechanism with the bar lit. `startGreen` sets the ring's delay
to the longer of the delayed green and the jump (`RingRuntime.delayLength`, `queueJump`); the
green clocks start when it ends, so the phase still gets its whole minimum green, and a pedestrian
walk runs through it. `describe` reports `ServedMovement.queueJump` while it runs, and
`AdvancedPhaseBuilder.applyQueueJump` lights that circuit's queue jump heads. They are dark in the
baseline, so the jump ends lit to dark, never green to red: the output clearance and the MMU see
nothing to clear.

Only a green that **starts** while the grant holds jumps: a bus arriving on a green already
running has nothing to jump. Without queue jump heads on the circuit nothing is held, since a jump
would hold the general heads red with nothing shown to the bus. The heads are dark in every other
mode; standard mode has no transit priority at all.

### The transit signal head (centre-running bus lanes)

A bus lane with faces of its own wants heads that show the transit bar and follow the lane's
**through** movement. The only bar-faced three-section head used to be the rail signal
(`controllableverticalrailsignal`, "Rail, Protected"), which links as `SIGNAL_SIDE.PROTECTED` into
the circuit's protected list and so lit only through a LEFT / PROTECTED_LEFT phase: a
through-running bus needed its own circuit and an overlap at every junction (issue #285). A
PROTECTED phase (#297) now serves the protected list on its own, called by the protected zone.

**Vertical Traffic Signal (Transit, Through)** (`controllableverticaltransitsignal`,
`TrafficSignalBlocks.VERTICAL_TRANSIT_THROUGH_SIGNAL`) has the same three transit-bar sections and
links as `SIGNAL_SIDE.THROUGH`. It is an ordinary through head in every respect, in every mode:
link it to the bus lane's circuit and it greens, clears and flashes with that circuit's THROUGH
movement. For a bus lane timed apart from the general lanes, give it a circuit of its own and map
a phase to that circuit's THROUGH; that phase can be a transit priority plan's transit phase, so
early green and extension apply to it directly. No new circuit list or engine path was needed.

### Why this is safe to bolt onto the ring engine

**Only the maximum green ever moves.** The engine will not terminate a phase until `minMet` and
`pedDone` regardless of what the maximum says, so priority can lengthen a green or bring one
forward but can never cut one short, never truncate a pedestrian clearance, and never touch the
clearance invariant (§ *Clearance Guarantee* in `TRAFFIC_SIGNAL_SYSTEM.md`). Early return shortens
a phase *toward* its minimum, and that phase then clears normally.

`adjustMaxGreen` floors at the minimum green itself rather than relying on the engine to catch it:
a maximum below the minimum is a nonsense the plan should not be able to express in the first
place.

### The grant lifecycle

A grant lasts as long as the call does and spends an extension budget that **does not refill until
the call drops** — otherwise a bus sitting in a detection zone holds a green indefinitely on one
call. Only green held past the phase's normal maximum is spent, in game ticks, and it is taken off
when that green ends: a green that ends within its maximum costs nothing. A fresh call is granted only if `mayGrant(currentCycle, lastGrantCycle)` allows it.

The rate limit is counted in whole cycles because that is the only unit that means anything to a
coordinated corridor. Free operation has no cycle number, so the limit does not apply there and the
extension cap is what bounds priority instead — refusing every grant would have silently disabled
the feature for every uncoordinated controller.

All of this state is **transient**, like the rest of `RingBarrierState`: a grant is a live thing,
and a controller that came back from a reload still holding one would be favouring a bus that left
long ago.

### Precedence

Priority loses to railroad and emergency preemption by construction — a preempt drives the phase
build outright, and priority only ever adjusts a ceiling inside normal ring service. No second
precedence mechanism was invented for it.

### GUI

Its own **TSP** screen, not a block on the PREEMPT page: the preempt table already fills the LCD
and a block hanging off the bottom of it ran into the keypad. The PLAN selector, then seven cells
for the selected plan — enable, trigger circuit and movement (the movements, then DET), transit
phase, extension and early return, minimum cycles and the queue jump.

### Tests

`TrafficSignalPriorityPlanTest` covers the extension arithmetic and its cap, early return applying
only to conflicting phases, the minimum-green floor, the cycle-counted rate limit and its free-mode
exemption, `isRunnable` gating, and the round trip — including a plan saved before priority existed
reading back with it off. `TransitQueueJumpTest` drives the engine: a bus seen by the detectors
gets its jump (bar lit, general head red, the green exactly the jump later, the bar dark after),
a bus no sensor counts still calls its phase, and no heads, no bus or a zero jump hold nothing.

## 5e. Whole-plan JSON (SPATT plan format)

A controller's whole program moves in and out as JSON in SPATT's `csm-asc3-plan` format, version 2
(Mica-Technologies/SPATT `docs/profiles/csm-asc3-plan.schema.json`; version 1's single `priority`
is read as the first of `priorities`). `logic/AdvancedPlanJson` is the mapper (Gson):

- **Fields.** Every `tcAdv` field has a named JSON field in ticks and enum constant names
  (`recall: "MINIMUM"`, `movement: "PROTECTED_LEFT"`, `flash: "RED"`, pattern `mode`), plus the
  controller-level `tcRaT` and `tcGfT` as `redAmber` and `greenFlash`. Circuits are indices. SPATT
  carries `overlaps`, `preempts` and `priorities` verbatim; their objects use the names
  `AdvancedPlanJson` writes (`outputCircuit`, `included`, `permissive`, `trackClear`, `dwell`,
  `triggerOnDetectors`, `transitPhase`, ...). Export writes every phase, all four pattern slots and
  each phase's informational `hasPedestrianSignals` (from its circuit's ped heads).
- **Import is "absent means keep".** Fields a plan leaves out keep the controller's values;
  listed phases are set and unlisted phases disabled; unlisted pattern slots are kept; the three
  lists are replaced whole when present (one exception: an overlap without `offInPatterns` keeps
  that setting from the controller's overlap in the same place, §5c). Times clamp to 0..12000 as the panel clamps them, a PED
  preempt trigger becomes THROUGH as on the panel, and a phase's ring follows the sequence it is
  in. The import is atomic — it works on a copy, and any problem (bad JSON, an unknown enum, a
  phase out of range or listed twice, a fractional time) throws `PlanFormatException` naming the
  field, with nothing changed. A plan holds at most 32 overlaps and 32 preempts
  (`MAX_OVERLAPS`, `MAX_PREEMPTS`); a longer list is refused, and the panel's add buttons stop there.
- **Applying it** (`TileEntityTrafficSignalController.importAdvancedPlanJson`) swaps the program
  in, clears an ADVANCED fault, then restarts the runtime through the same changeover clearance
  as an NBT rewrite (`restartAdvancedRuntime`; a faulted or non-ADVANCED controller resets as a
  panel edit does) and re-syncs. A plan that fails `validate` for this controller's circuits is still
  loaded, like a panel edit, and the warning is returned to the player.
- **Transport.** `/csm signal export|import <name> [x y z]` (`CommandCsmSignal`, registered into
  Core's `/csm` with `CommandCsm.registerSubcommand`) reads and writes
  `<world>/csm/timing/<name>.json` for the controller looked at. The panel's **Copy Plan** /
  **Paste Plan** buttons use the clipboard; paste sends `AdvancedSignalControllerPlanImportPacket`,
  gzip-compressed and capped at 30000 bytes (under the 32767-byte client payload limit; a plan is
  a few kilobytes and compresses about tenfold), with the reach and op/creative checks of every
  panel edit.
- **Tests.** `AdvancedPlanJsonTest`: NBT &rarr; JSON &rarr; NBT is byte-equal for the engine tests'
  plans and a plan with every part set; the five SPATT fixtures (copied into
  `modules/roads/src/test/resources/spatt/`) import; refused plans change nothing.

## 6. Roadmap

Only niche / poor-fit items remain:

1. **`PPLT FYA` overlap type** — would duplicate the working per-phase FYA mechanism (§4); low value.
2. **Cross-barrier lead green into the clearance** — a lead during the included phase's own delay
   works across a barrier (§4a); leading during the *clearance* before a barrier crossing needs
   speculative barrier-cross resolution.
3. **Secondary ped:** Walk 2 / Ped Clear 2 / Ped Carryover — built around a `WALK2` detector input
   this mod doesn't model.

---

## 7. Testing

The engine is now **world-free under test**: `RingBarrierState` reads all detector/ped demand
through an injectable `DemandSource` (production wraps the world; tests supply canned demand), and
`getLastServed(ring)` exposes the served movements. Coverage:

- `RingBarrierStateTest` — drives the engine with canned demand (`Demand` helper): basic actuation,
  bike-minimum-green holding a phase under conflict, soft-recall rest selection, rest-in-walk, dual
  entry (an uncalled ring companions the served barrier), a timed conditional-service sequence
  (a lagging left re-serves once on a fresh call before the barrier crosses), overlap lag
  (trailing) green holding the head green past its included phase (via `getLastAppliedPhase()`),
  compatible-green holding (a left-turn call clears only its opposing through — the adjacent
  through, recall-served or dual-entered, holds green through the left's whole service),
  max-green timing from the first conflicting call, and locking detector memory (a latched call
  survives the vehicle leaving the zone and is discharged by service; presence phases drop it).
- `AdvancedActuationTimingTest` — the pure volume-density math (added initial, effective min/max
  green, gap-reduction ramp), tested directly.
- `TrafficTimeOfDayScheduleTest`, `CoordinationPatternTest` and `RingBarrierStateCoordinationTest`
  — the time-of-day schedule and the cycle-boundary pattern adoption (§5c).
- `TrafficSignalPriorityPlanTest` — the transit priority arithmetic and its guards (§5d).
- `TransitQueueJumpTest` — detector-called priority and the queue jump (§5d).
- `AdvancedPhaseBuilderTest` — the pure `applyFyaLensState(...)` FYA decision (all four outcomes),
  the pure `overlapState(...)` decision plus a builder integration test that an overlap drives a
  different circuit's heads, `TrafficSignalProgrammedOverlap` NBT round-trip, and
  `TrafficSignalProgrammedPhase` NBT round-trip / default-fallback for every advanced field.

The **delayed-green interval** sequencing (`startGreen`/`advanceRing`/`describe`) is exercisable via
the same harness; its math is small. New engine features should add `RingBarrierStateTest` cases
rather than relying on in-world checks.

### Implementation notes / simplifications

- During a protected left's **yellow clearance** the 3-section FYA lens shows the **solid yellow
  arrow** (the add-on green-arrow goes dark), matching the compound-hybrid clearance in
  `TRAFFIC_SIGNAL_SYSTEM.md`.
- **Preemption phases drive FYA compound heads too** — `buildForPhases` (preempt enter /
  track-clear / dwell / exit) runs the same `applyFyaLenses` post-pass as the normal build, so a
  dwell serving a left phase shows lens-OFF + green arrow (never red-lens-under-green-arrow), and
  an unserved left flashes permissive while its opposing through dwells green.
- **Preemption phases drive the programmed overlaps too** (issue #341) — `buildForMovements`
  evaluates the `tcAdv.ov` overlaps (`applyProgrammedOverlaps`) against the movements each preempt
  stage serves, the same way the normal build evaluates them against the rings: an overlap whose
  included phase continues into or dwells in the preempt stays green, an FYA overlap flashes while
  its permissive parent dwells, and entry, track-clear exit and exit clear an overlap with its
  parents' yellow and red. The evaluation is stateless inside a preempt (no lag or lead green, no
  parent-to-parent hold); a head that loses its green at entry still gets its yellow from the
  output clearance. Before this every overlap head went red for the whole preempt, so a right-turn
  FYA on the preempted approach showed a red arrow to the emergency vehicle it was clearing for.
- **`-GRN/YEL` holds inside a preempt** (issue #363). The preempt path applies the modifier like
  the rings do: the overlap is red while a modifier phase is green or yellow among the stage's
  movements. Each stage also passes the phases the next stage starts green (entry: the first
  stage; track clear and track-clear exit: the dwell), so an overlap whose modifier is coming up
  clears with its yellow beforehand and is never green when the modifier greens. Before this, a
  dwell serving both parent and modifier (bike heads `in:[8] md:[3]`, dwell `[3, 8]`) showed the
  overlap green beside the left arrow it must not run with.
- **Advance-warning beacons and NO-TURN blankouts are driven in ADVANCED mode**
  (`AdvancedPhaseBuilder.applyAccessoryStates`, mirroring NORMAL mode): beacons flash yellow
  whenever their circuit's through is not green, and blankout signs light per-facing wherever the
  corresponding turn is neither protected (green) nor permissive (FYA).
- **Preempts drive the No-U-Turn / Train blankout legends** — each preempt carries a set of
  circuits (`TrafficSignalPreempt.signCircuits`, NBT `sc`, the PREEMPT screen's **SIGNS** row).
  While that preempt runs — every stage, enter through exit — the preempt-driven blankout boxes on
  those circuits illuminate: Train flashes, No-U-Turn burns steady. The active preempt is threaded
  from `RingBarrierState.buildPreemptPhase` into `buildForPhases` → `applyAccessoryStates` →
  `addBlankoutSignalsToPhase`; with no preempt running (or in NORMAL mode) those legends are dark.
  A rail preempt with the crossing approaches selected therefore lights their TRAIN signs for the
  whole sequence without any extra wiring. See `TRAFFIC_SIGNAL_SYSTEM.md` for the box itself.
- **Pedestrian-output overlaps place calls from button requests** — an overlap whose output
  movement is PED calls its `callPhase` from the output circuit's pedestrian request count (there
  is no vehicle zone for PED, so `zoneCount` would silently report zero forever).
- **A preempt cannot trigger on the PED movement** — a latched button request only clears when the
  accessory shows walk, which a preempt dwell never does, so the dwell could never exit. The GUI
  cycle skips PED for the trigger movement, the server clamps stale values to THROUGH, and
  `validate` faults descriptively on a saved plan that still has one.
- **Preempt/overlap circuit references are validated** — `validate` faults loudly (like phases) on
  an active preempt trigger circuit or overlap output circuit that no longer exists (e.g. after an
  empty trailing circuit was pruned), instead of leaving the entry silently dead.
- Delayed green is **per ring** — if one ring's phase has `DLY GRN` and the concurrent ring's does
  not, only the delaying ring holds red while its walk leads; the other ring greens normally. The
  barrier crossing still waits for both rings.
