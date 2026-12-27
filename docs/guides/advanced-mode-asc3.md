# Advanced Mode (ASC-3)

Normal mode runs a simple two-street alternation. **Advanced mode** replaces it with a NEMA
**dual-ring, dual-barrier** controller modelled on the Econolite ASC/3 — the cabinet a lot of real
American intersections actually run.

Turn it on by setting the controller's mode to **Advanced**, then open the controller's screen to
program it.

!!! info "This is a real phase controller"

    Eight NEMA phases, two rings, barriers between compatible movement groups, per-phase timing,
    recalls, overlaps, preemption and coordination. If you know how an ASC/3 is programmed, this
    will be familiar; if you do not, the defaults run a sane four-way intersection out of the box.

## How it fits together

A **phase** is one movement — say, northbound left. Each phase has:

- a **ring** (1 or 2) and a **barrier**, which together decide what may run alongside it
- a **circuit**, which is the group of signal heads it drives
- a **movement type**: through, left, protected left, right, pedestrian, or protected lane
- its own **timing**, and a **recall** setting

The **protected lane** movement (`PROT` on the phase map) is a bus, train or bike lane timed on
its own. Without one, a circuit's protected-lane heads go green with its left turn and a vehicle in
the sensor's protected zone calls the left. Give the circuit a protected lane phase and those heads
and that zone belong to it instead: the bus gets its own green, and the left arrow serves only the
left lane. It runs alongside the phases on the other ring like any other phase.

Two rings run at once, one phase each, and a barrier is the line neither ring may cross until both
are ready. That is what stops opposing lefts running with opposing throughs.

## Leading pedestrian interval (`DLY GRN`)

The ASC/3 calls this **delayed green**: the walk indication starts, vehicles are held a few seconds
so pedestrians can establish themselves in the crosswalk, and only then does the green release.

Set **delayed green** on a phase, in ticks. While it runs:

- vehicles show **red**
- pedestrians show **walk**
- the green, max-green and passage clocks have **not started**, so the vehicle still gets its full
  minimum green afterwards

If the delay is longer than the walk time, **the walk is extended to the end of the delay** rather
than dropping to flashing don't walk early. With no pedestrian call when the phase starts, the delay
is skipped entirely — exactly as the real unit behaves.

## Flashing yellow arrow lefts (PPLT FYA)

Protected/permissive left turns with a four-section flashing yellow arrow head. The left gets a
protected green arrow in its own phase, then a flashing yellow arrow while the opposing through
runs, and the controller handles the transitions between them.

## Right-turn overlaps

A phase-based overlap lets a right turn run green through more than one parent phase — the usual
case being a right that runs with both its own through movement and the complementary left.

### The green carries straight from one parent to the next

When an overlap is included in two phases that run back to back, it **stays green across the
change** rather than dropping to yellow and red in between and coming back a moment later. The
clearance between two phases belongs to the movement that is ending, and the overlap's movement is
permitted on both sides of the change, so there is nothing for it to clear — which is what a real
controller does. Nothing configures the hold; it is not the lag or lead green, which are extensions
*past* the parents and are unchanged.

Three cases where the overlap clears normally instead, all of them deliberate:

- **Across a barrier.** Crossing a barrier starts the other ring's conflicting movements, about
  which the overlap's included phases say nothing, so it gets its yellow and red as usual.
- **A `-GRN/YEL` overlap while its modifier phase runs.** That type is forced red by the modifier,
  and still goes red in the middle of a hold.
- **Into a phase that opens with a delayed green.** That leading pedestrian interval exists to give
  pedestrians a head start across the very path the overlap turns across, so the overlap has to be
  red for it.

### Leading bike interval

An overlap's **lead green** counts back from its included phase's *vehicle* green, so it also runs
inside that phase's delayed green. Put the bike heads on an overlap of the parallel through, with
the lead set to the through's delayed green: when the through starts with a ped call, the bikes go
green with the walk and the vehicles follow when the delay ends. Within a barrier the lead can also
start in the red clearance before the phase.

## Actuation and volume-density timing

The ASC/3's actuated timing is modelled: maximum 2, added initial, gap reduction, and the
volume-density parameters that shorten the allowable gap as the opposing queue waits.

## Coordination

Yield points and offset correction, so a run of intersections can be coordinated to a common cycle
rather than each running independently.

### Four patterns on a clock

A corridor that platoons inbound at 8am platoons outbound at 5pm, and should not be coordinating at
all at 2am. So a controller holds **four coordination patterns** rather than one, and a time-of-day
table picks between them.

<figure markdown="span">
  ![The ASC-3 COORD screen showing TOD enabled, the AM Peak pattern selected and starting at 6 AM, with its mode, cycle length, offset and per-phase splits below](../assets/img/asc3-coordination-patterns.png){ loading=lazy }
  <figcaption>The COORD screen with time-of-day patterns on. The pattern selector chooses which one you are editing; a <code>*</code> marks the one that is running.</figcaption>
</figure>

The four slots — **AM Peak, Midday, PM Peak, Night** — each have a start hour and run until the next
one begins, wrapping past midnight. They partition the whole clock, so there is no way to leave a
gap with no pattern in it.

Each slot holds a **whole plan**: its own mode, cycle length, offset, coordinated phases and splits.
A night slot set to **Free** genuinely stops coordinating.

!!! info "A new pattern is taken up at the end of a cycle, not the moment the clock says so"

    A pattern with a different cycle length would move every force-off point out from under the
    phases timing against them. So the controller finishes the cycle it is running and starts the
    new pattern cleanly at the top of the next one. Expect up to one cycle of delay after the hour
    turns over — that is the design, not a lag.

    Set `SINGLE` instead of `TOD` and the controller runs one plan, exactly as it always did.

!!! tip "Long cycle? Change at the next barrier instead"

    A game hour is 1000 ticks, so a 2400-tick cycle can hold a 6 AM pattern back until past 8.
    The `@CYC` cell on the COORD screen (right of **Omit**) switches to `@BAR`: the controller
    then takes the new pattern as soon as no green is in the middle of timing, which on a quiet
    junction is at once. The first cycle afterwards is uneven while it falls into step.

### Event mode: choosing a pattern by hand or by switch

The clock is not the only thing that can pick a pattern. A stadium's junctions want an egress plan
when the game ends, whatever the time is, and somebody throws a switch to say so. Two settings on
the right of the COORD screen do that, and neither needs the time-of-day table to be on:

| Setting | What it does |
|---|---|
| **Hold** | `CLOCK` leaves the choice to the clock. `P1`-`P4` holds that pattern until you set it back. `/csm signal pattern <clock|1-4>` does the same while you look at the controller (or give its `x y z`), which is the one to use from a command block. |
| **Switch** | The pattern a **Signal Pattern Select Switch** selects while it is on (pattern 2 unless you change it). `IGNORE` makes this controller take no notice of switches. |

<figure markdown="span">
  ![The ASC-3 COORD screen with Hold set to CLOCK, Switch showing P2 ON, and the readout RUN P2 SW under them](../assets/img/asc3-pattern-select.png){ loading=lazy }
  <figcaption>A linked switch is on, so the controller is running pattern 2 (<code>RUN P2 SW</code>) while the screen is looking at pattern 1.</figcaption>
</figure>

The **Signal Pattern Select Switch** is a small grey cabinet box in the Traffic Signals tab.
Right-click throws it, and so does redstone: a lever next to it turns it on and off. To connect
one, hold the **Signal Link Tool**, right-click the controller, then right-click the switch
(sneak-click the switch to disconnect it). One switch can be linked to as many controllers as you
like, and each controller decides for itself which pattern the switch means.

**To set up an event plan:** on the COORD screen step the pattern selector to `PATTERN 2`, give it
its own mode, cycle, offset and splits (longer outbound greens, say), link a switch, and throw it.
All four patterns can be edited whether or not `TOD` is on.

A switch that is on outranks Hold, and Hold outranks the clock. The line under the two settings
says which pattern is running and why: `RUN P2 SW` is pattern 2 chosen by a switch (`MAN` is Hold,
`CLK` the clock), and `P1 > P2 SW` means pattern 2 starts when the running cycle ends. As with a
clock change, a selected pattern is taken up at the end of the cycle, so expect up to one cycle
before the junction changes. An emergency preempt still overrides whichever pattern is running.

### A different set of phases by time of day

A pattern can change more than timing. A kerb lane that is a bus lane from 6 to 9 and a general
lane the rest of the day needs different signals in each: a bus phase of its own in the peak, and
off-peak a right turn that simply follows the side street. Two settings do that.

| Setting | Where | What it does |
|---|---|---|
| **Omit** | COORD screen, the right-hand column of the phase rows | `OMIT` means the pattern you are editing does not serve that phase. Its heads stay red while the pattern runs, and every other pattern serves it as usual. |
| **Off in** | OVL screen, beside `Enabled` | `[2]` means the overlap is off while pattern 2 runs. Its heads then follow the phases of their own circuit, as if the overlap were disabled. |

**To set up a part-time bus lane:** give the bus movement a phase of its own and the right turn an
overlap. On the COORD screen, step to the off-peak patterns and set the bus phase to `OMIT`. On
the OVL screen, turn the right-turn overlap off in the peak pattern. Then let the clock, a Hold or
a pattern select switch choose the pattern, exactly as for timing. A lane control controller on
the same hours changes the overhead lane signals with it.

At a change of pattern the controller takes away first and gives back afterwards. A phase that is
green when its pattern ends finishes its minimum green and its walk, then clears through yellow
and red; an overlap that is switched off gets its yellow. Only when those have cleared do the new
pattern's phases and overlaps start, so the two schemes never show together.

Three things an omit leaves alone: a **preempt** still serves the phases it names; a **transit
priority** plan whose transit phase is omitted simply does nothing until the phase is back; and a
**pedestrian** overlap cannot be switched off by pattern (its cells show `-`).

## Transit signal priority (TSP)

Priority is **not** a preempt, and the difference is the whole point of it. A preempt takes the
intersection: it clears everything conflicting and serves its own phases, and coordination is lost
until it recovers. Priority nudges the cycle that is already running, and the corridor keeps
running.

<figure markdown="span">
  ![The ASC-3 TSP screen, showing transit priority enabled with a trigger circuit and through movement, a transit phase, ten-second extension and early return, and a two-cycle minimum between grants](../assets/img/asc3-transit-priority.png){ loading=lazy }
  <figcaption>The TSP screen. It warns you while the plan has no circuit or no transit phase to act on.</figcaption>
</figure>

Two moves, and nothing else:

- **Green extension** — a call arriving while the transit phase is **already green** holds that
  green a few seconds longer, so a bus that would just miss it gets through.
- **Early return** — a call arriving while the transit phase is **red** shortens the conflicting
  phases toward their minimums, bringing the transit green back sooner.

| Setting | What it does |
|---|---|
| Circuit / movement | Which detector zone calls priority — the same trigger a preempt uses, so no new block |
| Transit phase | The phase priority is trying to favour |
| Extend | The most a transit green may be held past its ceiling |
| Return | The most that may be taken off a conflicting phase's ceiling |
| Min cycles | How many whole cycles must pass between grants |

!!! success "Priority can never make a signal unsafe"

    It only ever moves a phase's **maximum** green. The controller still refuses to end a phase
    before its minimum green and its pedestrian clearance are finished, so priority can lengthen a
    green or bring one forward, but it cannot cut one short, truncate a walk, or skip a yellow.

**The rate limit is what stops a frequent route holding a corridor open permanently**, and it is
counted in whole cycles because that is the only unit a coordinated corridor understands. A grant
lasts as long as the call does and spends a budget that does not refill until the call drops, so a
bus parked in a detection zone cannot sit on a green. Only green time past the phase's normal
maximum is spent.

Railroad and emergency preemption still win: a preempt drives the signal outright, and priority
only ever adjusts a ceiling inside normal service.

## Flash program

A per-phase flash column decides what each movement shows when the controller is put into flash,
rather than every head flashing the same colour.

## The clearance guarantee still applies

Everything on this page runs under the same rule the [conflict monitor](traffic-signals.md#the-conflict-monitor)
enforces everywhere else:

!!! danger "Green never goes straight to red"

    A movement showing green or a flashing yellow arrow always gets its yellow first. If a phase
    plan asks the controller to skip it, the MMU faults the intersection to all-red flash instead
    of doing it.

    So an intersection sitting in flashing red after a program change is the monitor reporting a
    problem in the plan, not a bug in the display.

!!! warning "Ring state is not saved across a reload"

    The runtime ring state is transient by design. After a world reload an Advanced controller
    cold-starts at its first barrier and picks the program back up from there. That is normal; the
    program itself is persisted.
