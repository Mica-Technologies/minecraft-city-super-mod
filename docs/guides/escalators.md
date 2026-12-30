# Escalators & Moving Walkways

Escalators, moving walkways and inclined moving walkways for malls, stations and airport
concourses. They're in the **CSM: Building Materials** module, in the **Escalators & Walkways**
creative tab, and you don't place them block by block: the **Escalator Planner** builds a whole
run between two landings.

## Building a run

1. Hold the **Escalator Planner** and click the **bottom landing**: the floor block a rider steps
   on from. For an escalator or an inclined walkway you can click either end first; the lower one
   is always the foot.
2. Click the **top landing**: the floor block at the other end. The planner's screen opens.
3. Pick what to build (below); most of it can be [changed later](#changing-a-run-later). The line under the choices says whether it fits, and if not, why
   and where.
4. **Preview** closes the screen and outlines the run in the world: green for the run, faint blue
   for the space riders need above it, red for whatever is in the way. Click the air with the
   planner to open the screen again.
5. **Build**.

Sneak-click with the planner to start over.

The two landing blocks become the run's landing plates, flush with the floor, so click the floor
blocks themselves (plain solid blocks, not slabs or anything with an inventory). Whatever the run
replaces is put back when it comes down.

## The choices

| Choice | Options |
|---|---|
| **Type** | **Escalator**, **Moving walkway** (level), **Inclined walkway** |
| **Slope** | escalators only: **1 in 2** (about 27 degrees) or **1 in 1** (45 degrees, steep and compact) |
| **Width** | **1 person** (one block wide) or **2 people** (two lanes side by side) |
| **2nd lane** | for two people: to the **right** or the **left** of the landings you clicked, looking from the first to the second |
| **Runs** | **Up** or **Down** (a level walkway: toward the second landing or the first) |
| **Speed** | **Slow** (0.4 m/s), **Normal** (0.5 m/s), **Fast** (0.65 m/s), and for walkways **Express** (0.9 m/s) |
| **Redstone** | power on any part of the run **stops it** (an emergency stop) or **reverses it** |
| **Balustrade** | **Glass**, **Brushed steel** or **Panelled** (solid) |
| **Steps** | **Aluminium**, **Yellow edges** (aluminium with yellow safety lines) or **Black** |
| **Handrail** | **Black**, **Red** or **Blue**, for the handrails and the comb plates |

## Changing a run later

You don't have to rebuild a run to change how it works:

1. Hold the **Escalator Planner** and **right-click any part of the run**: a step, a landing or
   the side. (No planner to hand? Pick block on the run gives you one in creative.)
2. The same screen opens as **Escalator Settings**, filled in with the run's own choices.
3. Change what you like, then **Apply**. The whole run changes at once, riders and all, and it
   costs nothing.

| You can change | You can't change |
|---|---|
| speed, direction, what redstone does, balustrade, steps, handrail | type, slope, width, which side the second lane is on |

What you can't change is greyed out, because it moves the run's blocks: break the run and build it
again for those. In survival you get the modules back when you do.

Right-clicking a run with an empty hand reminds you of this.

An operator can also build, change (width and slope included) and remove runs by command: see
[`/csmescalator`](../getting-started/commands.md#csmescalator).

## How far apart the landings go

The landings must line up along X or Z, and riders need **two clear blocks** above every part of
the run.

| Type | Climbs | Rise | Landings apart (rise H) |
|---|---|---|---|
| Escalator | 1 up for 2 along (about 27 degrees) | 1 to 64 blocks | 2H + 3 to 2H + 33 |
| Steep escalator | 1 up for 1 along (45 degrees) | 1 to 64 blocks | H + 3 to H + 33 |
| Inclined walkway | 1 up for 5 along (about 11 degrees) | 1 to 50 blocks | 5H + 3 to 256 |
| Moving walkway | level | none | 3 to 256 |

So an escalator up one storey of four blocks needs its landings at least 11 blocks apart. The flat
steps at each end take up the difference, as on a real escalator. Real escalators climb at 30
degrees; on the block grid that would need steps of seven different heights, so CSM's climb one
block in two, with steps to scale (8 px deep and 4 px high). The steep option climbs a block for
every block along, with smaller steps (4 px each way), for when there's no room for the longer
one: a steep escalator up four blocks needs its landings only 7 blocks apart or more.

The first step of the incline sits one block above the lower floor, and the last one ends level
with the upper floor, so the upper floor needs an opening over the escalator.

### Very long runs

A run is built, and its settings changed, only while all of it is loaded, and the game loads only
so far around you. If the screen says part of the run isn't loaded:

1. Click both landings as usual, then close the screen.
2. Walk to about the **middle** of the run, close enough to touch where it will go.
3. Click the **air** with the planner. The screen opens again for the same landings.

A server with a short view distance may not load a 256-block run at all. Build two shorter ones
end to end there.

A run keeps carrying riders while its far end isn't loaded. An emergency stop works from any loaded
part, and a stopped run stays stopped until all of it is loaded with the power off.

## Riding

The black selection outline stays off a run while you ride or walk through it. It shows only while
you hold the planner or a tool.

Stand on the steps or pallets and you're carried at the speed you picked: half a metre a second
(the speed of a real escalator) at Normal. Walk with it to go faster, against it to go
slower, or sneak and still ride. Mobs ride too. Nobody takes fall damage stepping off at the bottom. The steps' grooves scroll at the speed
you're carried, whatever the speed, and stop when the run stops.

## Redstone

Redstone dust, a lever, a button or a powered block next to any part of a run reaches the whole
run. With **Stops it**, power is an emergency stop; with **Reverses it**, power runs it the other
way, for an escalator that changes direction with the rush hour.

## Taking one down

Break any part of a run and the whole run comes down: the floor blocks it replaced are put back
and you get back the Escalator Modules it cost. Pick block on a run gives you the planner.

## In survival

A run costs one **Escalator Module** for every block of it (both lanes, landings included); the
screen tells you how many, and the CSM Fabricator makes them. In creative a run is free.

The planner is crafted:

| | | |
|---|---|---|
| Sheet Metal | Control Board | Sheet Metal |
| | Paper | |
