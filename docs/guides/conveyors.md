# Conveyors and Baggage

Belts that really carry things: items, bags, players and mobs. Build a baggage hall with
check-in belts, sorters, a screening machine and carousels, or use the same pieces for any
item logistics. It is the **Baggage & Conveyors** tab of the **CSM: Transit** module.

Escalators and moving walkways are separate pieces in Transit; this guide covers the belts.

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
- **Inline Baggage Screening Machine**: a diverter for bags. Its filter lists *suspect* items:
  those leave to the side with an alarm and a comparator signal; the rest go straight through.

## Holding and sensing

- **Accumulation Zone**: holds the item on it while the zone ahead is occupied. A row of zones
  queues one bag a zone, with a gap, and releases them front first. Its own redstone: set to
  **stops**, powered, it holds (wire every zone for "hold all"); set to **runs**, powered, it
  lets go whatever is ahead ("release all").
- **Gravity Rollers** and the **Baggage Drop Chute** have no motor: they keep running even when
  the line is stopped. Items fall through the chute and leave forward at the bottom.
- **Photo-Eye**: place it beside a belt, facing across it (stand on the other side of the belt to
  place it). It gives a redstone signal from what crosses the belt in front of it. Sneak-click
  with an empty hand to choose:
  - a **pulse for each item** (for a comparator or a counter);
  - **steady** while something is in the beam;
  - a **jam** signal once the beam has been blocked for a set time; right-click to change the
    time (1 to 30 seconds).

  Wire it to a belt to stop or start it, or to a beacon or buzzer.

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
- the buzzer can be turned off and the light left on.

## Baggage hall pieces

- **Carousel Feed Head**: the tall-sided belt that feeds a claim carousel.
- **Make-Up Carousel**: the baggage room's carousel, built like the claim carousel; items ride
  round it.
- **Bags**: large and carry-on suitcases in several colours, a duffel, a backpack, a garment
  bag, a golf travel bag, a cardboard box and a tote bin. Place one as a decoration, or drop it
  on a belt: it rides as the bag itself, at full size, turned the way it is going.

## Survival

Every piece is made in the **CSM Fabricator**: belts from sheet metal and leather, routing
pieces with a control board, sensors with an optical sensor, warning devices with LED modules
and sounder drivers, bags from leather (the box and the tote from paper).
