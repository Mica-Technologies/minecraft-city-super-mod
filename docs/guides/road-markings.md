# Road Markings

Road paint for lane lines, centre lines, edge lines, stop bars and crosswalk bars, straight or
slanted, so a street that runs at an angle to the block grid can be painted without stair steps.
It's the **Road Markings** tab of the **CSM: Roads & Traffic** module.

## What there is

Every piece comes in **white**, **yellow** and **red**, in four strokes:

| Stroke | Use |
|---|---|
| **Thin Line** | lane lines and edge lines |
| **Thick Line** | heavier lane lines, a crosswalk's two transverse lines |
| **Double Line** | double centre lines |
| **Wide Bar** | stop bars and the bars of a ladder crosswalk |

and seven runs: **Straight**, and slants of **1:1** (45°), **1:2**, **1:3**, **1:4** and **1:8**
(the 1:8 comes as two blocks, one running along X and one along Z).

There are also four white **symbols** for cycling:

| Symbol | Use |
|---|---|
| **Shared Lane Marking** | a bicycle under two chevrons ("sharrow"), down the middle of a lane cars and bikes share |
| **Bike Lane Symbol** | a bicycle and a straight arrow, in a marked bike lane |

each on one block, or as a **Two Blocks** version that reads better on a wide lane. A symbol
faces the way you look when you place it, so look the way traffic in the lane travels; a
two-block one paints the block ahead of the one you click as well. Right-click a one-block symbol
with an empty hand to turn it.

## Arrows, words and stencilled markings

Lane-use arrows, words (STOP, ONLY, BUS, SLOW, SCHOOL...), the bicycle symbol, yield lines, the
rail crossing X, speed hump chevrons, gore chevrons and more, each at its real size over a
footprint of several blocks. Click the block that should be the middle of the marking's rear
row, looking the way traffic travels, and the rest is laid out ahead of it. Breaking any block of
a marking takes the whole marking.

**On a slanted lane**, the lane-use arrows, ONLY, the bicycle symbol, the U-turn and lane
reduction arrows, BUS, STOP and SLOW are laid at the lane's angle. Place one between slanted lane
lines (1:1 to 1:8), looking along the lane, and it turns to match the slanted paint near it.
Look straight down the block grid instead and it is laid straight, so a straight road is never
affected. Where a turned marking crosses a lane line, that part is stacked on the line like any
paint on paint.

## Laying a slanted line

A slant of 1:N is laid in **units** of N blocks. Across a unit the line crosses one column of the
grid, from one side to the other; the next unit starts one block over. You don't have to work
this out yourself:

- **Place a piece next to one of the same kind** and it continues that line: it picks the right
  piece of the unit and turns the same way.
- **Start a new line** and it runs the way you are facing: look along the street, turned a little
  toward the side the line should drift to.
- **Right-click a piece with an empty hand** to step it to the next piece of the unit;
  **sneak + right-click** turns it.

A straight line joins a 1:2, 1:4 or 1:8 slant with no jog: end the straight and place the slant
next to it, and it starts at the middle of a unit, where the slant crosses the middle of the
block.

A stop bar or a crosswalk bar square to an angled street is a **Wide Bar** laid at the crossing
slope: across a street running 1:2 one way, lay the bar 1:2 the other way.

## On the road

Paint goes on top of the road and lies on it at whatever height the road is: full blocks, slabs
and roads that climb in sixteenths alike. It has no collision; you walk and drive over it.

- **Paint stacks**: place paint on paint and it is drawn on the same road just above it, so a
  stop bar can cross a lane line. Two layers at most.
- **Bollards, delineators, cones, drums and the other road-standing blocks** can go on a painted
  block, and stand on the road through the paint.

## Reflectors

**Raised pavement markers** for the gaps of a dashed line, or along a solid one, in every run the
paint has (straight, 1:1 to 1:8), in three colour pairs:

| Reflector | Use |
|---|---|
| **White / Red** | lane lines: white to traffic going your way, red to anyone driving the wrong way |
| **Yellow / Red** | the left edge of a one-way road |
| **Yellow / Yellow** | two-way centre lines: yellow both ways |

A reflector sits on the line's centre, turned to the line's angle, so on a slanted line it stays on
the line rather than in the middle of the block. Place one next to paint or a reflector of the
same run and it continues that line, with its bright face toward traffic going **the way you are
looking**. Right-click with an empty hand to step it along the unit, as with paint;
**sneak + right-click** turns it, including round to face the other way. Like paint, it goes onto
any road height and other blocks can stand on it.

With OptiFine, a reflector's lenses glow at night; the body does not.

## Placing by command

Each block's metadata says which piece of a unit it is and which way it runs, so generators can
write paint directly:

```
/setblock ~ ~ ~ csm:road_paint_white_thick_1x2 5
```

A reflector takes the metadata the paint would have in its block; which way it faces is in its
name (`_pos` or `_neg`). A slanted arrow or word is a set of blocks of its own, and which blocks
it covers is listed in `assets/docs/road_paint_slant_stencils.json`. The layout is in the
developer documentation, `assets/docs/ROAD_PAINT_SYSTEM.md`.
