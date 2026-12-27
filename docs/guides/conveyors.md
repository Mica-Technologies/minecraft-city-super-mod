# Conveyors and Baggage

Belts that really carry things: items, bags, players and mobs. Build a baggage hall with
check-in belts, sorters, a screening machine and carousels, or use the same pieces for any
item logistics. It is the **Baggage & Conveyors** tab of the **CSM: Transit** module.

Escalators and moving walkways are in the **CSM: Building Materials** module and have their own
guide, [Escalators & Moving Walkways](escalators.md); this one covers the belts.

## Building a line

**Place a belt and it runs away from you**, the way you were facing. Lay pieces end to end and
they join into one line, which starts, stops and reverses together.

- **Corners build themselves.** Run a belt into the side of another and the second one turns
  into a corner. This works for one-wide and two-wide belts, turning left or right.
- **Hills.** Lay **Inclines** one after another, each one a block up from the last *every
  second piece*: the first climbs half a block, the next (placed a block higher) climbs the
  other half and picks the right shape by itself. **Declines** come down the same way. Put a flat
  belt before and after for a smooth hump; the rollers drawn across each end are where the belt
  bends.
- **Straight up or down.** A **Vertical Conveyor (Up)** or **(Down)** stacked into a column
  carries items up or down its middle and out forward at the end.
- **Two-wide.** Place two **Wide Conveyor Belts** side by side; their rails join. The wide inside
  and outside corners turn a two-wide lane.
- **Ends.** A **Head Roller** ends a run with its drive drum (items drop off, or go into the
  chest, hopper or belt in front). A **Tail Roller** starts one. An **End Stop** holds items at
  the end instead.

**Turn a piece round:** sneak and right-click it with an empty hand. It now runs the other way
for good. A slope turned round becomes the matching piece of the other slope.

## What the belts do

- Items ride along at a steady speed and wait at a closed end. They never despawn while riding.
- When the end of a line is blocked, items queue back along it, up to eight on a belt, and hoppers
  stop feeding it. Belts wait for a gap before putting more on a full carousel.
- A belt that runs into a **chest, barrel, hopper or any inventory** puts items into it, only as
  many as fit; the rest wait.
- **Hoppers, droppers and pipes** can feed a belt from above, behind or a side. A hopper *under*
  a belt picks up what rides over it.
- **Players and mobs** standing on a belt are carried along, and up and down slopes.
- Nothing is lost or duplicated when a chunk unloads, the game restarts or a belt is broken:
  the items on it simply stay where they were.

## Redstone

Hold **redstone dust** and right-click a belt to choose how that piece answers redstone:

- **stops** the line while powered (the default);
- **runs** the line only while powered;
- **reverses** the line while powered.

One piece in a line decides for the whole line.

## Routing

- **Merge**: takes items in from both sides and behind.
- **Splitter**: deals items out ahead, left and right in turn, skipping a blocked exit.
- **Diverter**: right-click to set its filter. Click items in your inventory to add them (up to
  nine); click an entry's letter to match by exact **I**tem, **O**re name or **M**od. Matching
  items leave to the side you choose; everything else goes straight on.
- **Swing-Arm Diverter** and **Pop-Up Wheel Diverter**: diverters you can watch work. The arm
  swings out across the belt, or angled wheels pop up through it, and the item goes off to the
  side. Set the filter as on the diverter; a redstone signal sends *every* item off while it is
  on (wire a photo-eye or a lever to it).
- **Right-Angle Transfer**: an item to go off stops in the middle, strips rise under it and it
  leaves at a right angle. By filter, or every item while powered. Other items pass straight
  through.
- **Inline Baggage Screening Machine**: a diverter for bags. Its filter lists *suspect* items:
  those leave to the side with an alarm and a comparator signal; the rest go straight through.

## Destination tags

Bags can carry a **destination tag**: a code of up to eight letters, digits or dashes, such as an
airport (`LAX`) or a make-up carousel (`MU3`). The tag shows in the item's tooltip.

- **Bag Tag Printer**: right-click it with an empty hand to set its code. Every item it carries
  gets tagged, and right-clicking it with a bag in your hand tags that bag.
- Or rename an item in an anvil with the code after a `#`: `Blue suitcase #LAX`.
- **Bag Tag Reader**: right-click it to list the codes it sends off (up to eight, separated by
  commas) and the side they leave by. Everything else goes straight on. A redstone signal sends
  every item off.

A check-in belt with a printer, then a row of readers, each sending its codes to its own chute or
carousel, is a whole baggage sortation system.

## Holding and sensing

- **Accumulation Zone**: holds the item on it while the zone ahead is occupied. A row of zones
  queues one bag a zone, with a gap, and releases them front first. Its own redstone: set to
  **stops**, powered, it holds (wire every zone for "hold all"); set to **runs**, powered, it
  lets go whatever is ahead ("release all").
- **Gravity Rollers** and the **Baggage Drop Chute** have no motor: they keep running even when
  the line is stopped. Items fall through the chute and leave forward at the bottom.
- **Photo-Eye**: place it beside a belt, facing across it (stand on the other side of the belt to
  place it). It gives a redstone signal from what crosses the belt in front of it (to its other
  sides, never to the belt it watches). Sneak-click
  with an empty hand to choose:
  - a **pulse for each item** (for a comparator or a counter);
  - **steady** while something is in the beam;
  - a **jam** signal once the beam has been blocked for a set time; right-click to change the
    time (1 to 30 seconds).

  Wire it to a belt to stop or start it, or to a beacon or buzzer.

## Line status panel

Put a **Line Status Panel** on a belt (or beside one). It shows the line's state: **RUNNING**,
**REVERSED**, **STOPPED**, **STARTING** (during the start-up warning), **E-STOP** or **JAMMED**
(the line is running but an item has sat still on the belt under the panel for ten seconds), then
how many items a minute pass under it and the total since it was placed or the world loaded.

## Emergency stops

The **Emergency Stop** (red mushroom button) and the **Pull-Cord Stop** stop every line within a
block of them at once, and set off their beacons and buzzers. They stay latched: click again to
reset, and the line restarts after its start-up warning.

## Warning beacons and buzzers

Place a **Warning Beacon**, **Warning Buzzer** or **Beacon and Buzzer** on or beside a belt.
Right-click to set it:

- **before its belt starts**: when a stopped line is switched on, it flashes and buzzes for the
  warning time (4 seconds unless you change it) and only then does the belt move, just like an
  airport baggage belt;
- **while items ride**: while there are items near it, or while it is powered (a photo-eye wired
  to it);
- **both**, or **never**;
- **only while it is powered**: an alarm or jam lamp. It ignores the belt beside it, start-ups and
  emergency stops, and answers to redstone alone (a jam signal from a photo-eye, say);
- the buzzer can be turned off and the light left on.

## Baggage hall pieces

- **Carousel Feed Head**: the tall-sided belt that feeds a claim carousel, under a CLAIM sign. For
  the staff side there is one with a **MAKE-UP** sign, and one with **no sign**.
- **Make-Up Carousel**: the baggage room's carousel, built like the claim carousel; items ride
  round it.
- **Bags**: large and carry-on suitcases in several colours, a duffel, a backpack, a garment
  bag, a golf travel bag, a cardboard box and a tote bin. Place one as a decoration, or drop it
  on a belt: it rides as the bag itself, at full size, turned the way it is going.

## Survival

Every piece is made in the **CSM Fabricator**: belts from sheet metal and leather, routing
pieces with a control board, sensors with an optical sensor, warning devices with LED modules
and sounder drivers, bags from leather (the box and the tote from paper).
