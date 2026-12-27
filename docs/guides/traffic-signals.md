# Traffic Signals

Signals in CSM are not decoration that cycles on a timer. A **controller** drives them, with real
phases, minimum and maximum greens, clearance intervals, and a conflict monitor that faults the
intersection if it is ever asked to show two conflicting greens.

## Building an intersection

<figure markdown="span">
  ![A signalised four-way intersection with heads on a curved mast arm and pedestrian signals on the corners](../assets/img/signalised-intersection.png){ loading=lazy }
  <figcaption>A four-way running under one controller: through heads out on a curved mast arm, pedestrian signals on the corners.</figcaption>
</figure>

1. **Place a controller cabinet** somewhere near the intersection.
2. **Place your signal heads** on poles, mast arms or a span wire.
3. **Take the Signal Link Tool.**
4. **Right-click the controller** to select it. This stores the controller and defaults you to
   circuit 1.
5. **Right-click each signal head** to link it to that circuit. Sensors, crosswalk signals and APS
   buttons link the same way.
6. **Sneak-click a linked device** to unlink it again. The tool only unlinks from the controller
   you have selected, and tells you when a device is not linked to it.

The tool remembers your controller until you log out or change dimension. The controller has to be
near enough to be loaded; if it is not, the tool says so.

Then use the **Traffic Signal Configuration Tool** to change timings and behaviour after linking.

!!! tip "Changing circuits as you go"

    A circuit is one approach. To start the next one, **right-click any ordinary block** with the
    Signal Link Tool: it steps to the next circuit and tells you which, marking it `(new)` when you
    have gone past the circuits that already exist. So the usual rhythm is controller, then one
    approach's heads, then a block of dirt, then the next approach's heads.

    You never tell it *which* movement a head serves — the controller reads that from the head
    itself, so a left-turn head lands in the circuit's left list and a right-turn head in its right
    list.

    A sensor's detection zone is a separate matter, set with the **Sensor Zone Tool**:
    right-click the sensor, then two opposite corners of a box. The box includes both blocks you
    click, so a lane one block wide works. Each box you draw is added to
    the zone, up to eight a zone, so one sensor can cover two lanes or a bay that bends, and a
    car in two boxes still counts once. Sneak + right-click a sensor to see how many boxes each
    zone has, remove the last one you drew, or clear a zone. A box can be up to 128 blocks on a
    side, no further than 256 blocks from the sensor.

### Pole and wall cabinets

On a tight sidewalk with no room for a ground cabinet, use the **pole/wall cabinet** instead: the
same controller in a slim upright box, in the pole colours (galvanized, black, green and brown),
in the Traffic Signals tab next to the controller. It links, programs and switches modes exactly
like the controller cabinet.

- **On a pole:** click it onto the side of a traffic pole a block or two above the walk. It stands
  in front of the pole, door facing away from it, on two arms that clamp round the pole. Any CSM
  vertical pole works: painted, large, thin, pedestal, concrete and impact poles, mast arm poles
  included, and the clamp fits the pole's width.
- **On a wall:** click it onto a building face and it sits flat against the wall on two rails.

Like the ground cabinet it only runs while it has **redstone power**:

- **On a pole,** power the foot of the pole. A redstone block or a switched-on lever under the
  sidewalk, against the block the pole's base stands on, feeds the cabinet up the pole, the way a
  real cabinet's power comes up from underground. Every cabinet on that pole runs from it, and
  switching it off stops them within a second. Redstone right next to the cabinet works too.
- **On a wall,** a lever on the inside face of the wall block behind it powers it through the
  wall.

## Operating modes

A controller runs in one of these:

| Mode | What it does |
|---|---|
| **Normal** | Full coordinated operation, with minimum and maximum green timing |
| **Flash** | Alternating yellow/red flash |
| **Requestable** | Sits idle until a sensor or push button asks, then services the request |
| **Ramp meter** (full or part time) | Meters vehicles onto a freeway ramp |
| **Wrong way detection** | Runs a WWVDS beacon system rather than a signal |
| **Manual off** | Everything dark |
| **Forced fault** | All-red flash, because a fault was detected |
| **Advanced** | NEMA dual-ring, dual-barrier phase control — see [Advanced Mode](advanced-mode-asc3.md) |

Sneak-click the controller to step to the next mode; it tells you which one it landed on. Only
operators and creative players can do this, or change a controller with its screen or the signal
tools.

!!! tip "Cycling past an unprogrammed Advanced"

    Advanced is last in the cycle, so sneak-clicking round the modes lands on it on the way back to
    Flash — and an Advanced controller with no phase plan programmed faults immediately. Landing
    there says the plan needs programming and that the next sneak-click moves on, and that one
    fault does not block the mode change, so you are never stuck on it.

    Every other fault still holds the controller until you clear it with the Signal Configuration
    Tool — the conflict monitor's skipped-clearance fault above all.

## Timing

Every time is in ticks, and 20 ticks is a second. The visual editor shows and takes seconds, with a
point or a comma. Press Enter, Tab or click elsewhere to save a typed value; Escape drops it. If you
set a minimum green above its maximum, the maximum moves up with it, and the other way round.

**Copy** and **Paste** in the visual editor carry every setting from one controller to another. The
controller you paste onto restarts once.

| Parameter | Default | What it is |
|---|---|---|
| Yellow | 80 (~4s) | Yellow duration |
| All red | 60 (~3s) | All-red clearance between movements |
| Flashing don't walk | 300 (~15s) | Pedestrian clearance |
| Minimum green | 300 (~15s) | Shortest green on the main movement |
| Maximum green | 1400 (~70s) | Longest green on the main movement |
| Minimum green (secondary) | 140 (~7s) | Shortest green on the side street |
| Maximum green (secondary) | 1000 (~50s) | Longest green on the side street |
| Pedestrian walk | 160 (~8s) | Minimum walk indication |
| Leading pedestrian interval | 0 (off) | Walk starts this far before the parallel vehicle green |
| Red+amber | 0 (off) | Heads about to turn green show red and amber together this long first, the European sequence; Off, 1s or 2s in the simple view, any value up to 3s in the visual editor's **R+A** field |
| Green flash | 0 (off) | The last part of each green flashes before the yellow, as in Mexico; the flash comes out of the green, so greens are no longer. Off, 2s, 3s or 4s in the simple view, any value up to 5s in the visual editor's **G Flash** field |

## European signals

The **European Traffic Signal** heads come ready set up in the European housing: rounded modules
under open-bottomed hoods, with evenly lit LED lenses and arrows lit through a black mask. There
are 300 mm, 200 mm and 300/200/200 mm heads, left, right and straight-ahead arrow heads, a
bicycle head and a small 100 mm repeater for low on the pole. They link and run like any other
head, and every part of their look can still be changed with the Signal Head Configuration Tool,
so any existing head can be given the European look the same way. A black/white backplate is the
usual European contrast board. To run them the European way, turn on **Red+Amber** in the
controller (see Timing).

## European pedestrian signals

The **European Pedestrian Signal** heads show a standing red figure and a walking green one in the
European housing. Link them to a circuit as pedestrian signals, the way you link a crosswalk
signal. Through the pedestrian clearance (when a US signal flashes DON'T WALK) the plain head
shows its red figure, and the **Flashing Green Clearance** head flashes its green figure instead.
The **100 mm Repeater** is the small head mounted low on the pole, facing the people waiting.

The **European Crosswalk Button** (pedestrian or bicycle) goes on the pole under them and links
like any push button, as a pedestrian accessory. Press it and its yellow lamp lights and stays lit
until the walk comes. It clicks once a second so people can find it, and ticks rapidly, without
a pause, while the walk is on. Sneak-click it to turn the sound off.

## The conflict monitor

Real cabinets carry a malfunction management unit that watches the signal outputs and drops the
intersection to flashing red if it sees something that could kill someone. CSM has one.

!!! danger "A signal never goes green to red without a yellow"

    In Normal and Advanced mode, a movement showing green or a flashing yellow arrow **always**
    gets its yellow before it gets red. If the controller is ever asked to skip that, the MMU
    faults the intersection into all-red flash rather than doing it.

    Ramp meters are the deliberate exception — metering signals legitimately drop straight to red.

If your intersection drops into flashing red and stays there, that is the MMU telling you the phase
plan asked for something unsafe, not a rendering bug.

## Wrong way detection

Modelled on TAPCO-style wrong-way vehicle detection. Each circuit runs independently:

1. Sensors poll twice a second for entities in their detection zone.
2. An entity's distance to the sensor is tracked over time. Getting **closer** counts as wrong-way
   approach travel.
3. An entity has to accumulate **at least three blocks** of approach before it triggers anything,
   so someone flying past the zone does not set it off.
4. On trigger, the circuit's **beacons** go active.
5. Beacons hold for **30 seconds** after the last confirmed approach, then drop.

**Setting it up:** link one or more sensors per circuit — several lets you cover a curve or layer
the detection — and link beacons to the same circuit. Place sensors at the *wrong way end* of the
road, because the sensor block is the reference point and the system is looking for things moving
toward it.

## Configuring a head

Signal heads carry their own appearance, independent of the controller. With the **Signal Head
Configuration Tool**, sneak-click to change mode and click a head to apply it:

| Setting | Options |
|---|---|
| Body / door / visor colour | The usual highway colours, plus anthracite (RAL 7016) for European heads |
| Visor type | Full, cap, tunnel and so on, the open-bottomed European hood, and two long angled visors cut on a slant, which hide the lens from drivers off to the left or to the right |
| Body style | Housing generation: standard, bubbled, programmed (PV), or European modular |
| Bulb style and type | Incandescent, LED, dotted LED, GE GTX and DR6, and European LED (a diffused disc, arrows lit through a black mask) |
| Body tilt | None, left/right tilt (22.5°), left/right angle (45°), and left/right at each road paint slant: 1:2 (26.6°), 1:3 (18.4°), 1:4 (14.0°) and 1:8 (7.1°), so a head faces square down a street painted at that slant. The tool steps through them in angle order, 45° left to 45° right |
| Mount type | How it attaches to what carries it: rear, left or right brackets to a pole, overhead (hung under an arm), or plumbizer (face-mounted beside a mast arm, a short stem and a saddle on the near side of the arm's tube; it finds the tube on the angled arms too) |
| Downward tilt | None, 5°, 10° or 15°: tips the whole head forward so it looks down at the stop line, as heads on a tall arm or a span wire often do. The head tips about whatever holds it (the arm clamp, the hanger, the foot of a pole bracket), and its backplate, cover and mount kit tip with it |
| Visor tilt | Tilted down (the default) or level. Louvered and programmable visors always keep their tilt |
| Nudge forward/back, left/right | Fine placement, a sixteenth of a block at a time |

Sensors and preempt detectors take the same tilts, so on an angled or curved arm they point down
the same approach as the heads beside them. One placed next to a tilted head facing the same way
takes that head's tilt; to change it, use the Signal Head Config Tool in **Cycle Body Tilt**
mode, or the **<** / **>** tilt row in a sensor's configuration screen (sneak + right-click it
with the Sensor Zone Tool). A preempt detector's view turns with it. The below-ground loop has
nothing to aim, so it does not tilt.

Backplates follow the head automatically — tilt a head and its plate tilts with it. Every plate
family comes in the usual colour pairs — black with a yellow, white, blue, pink or green
retroreflective band, or the reverse — plus gray and an all-yellow plate whose whole front is
retroreflective. Green is bike-lane green, for plates on bicycle signals.

The **Dynamic Signal Cover** goes in the block in front of a head, for a signal that is not in
service yet. Right-click it with an empty hand to change its style: the fitted cover, a trash bag
pulled over the whole head, or a bag over each lens. Sneak + right-click changes the fitted
cover's colour, or what a bag is tied on with: black tape, a red bungee or a yellow strap.

### Programming where a head is seen from

Real optically programmed heads are masked on site so only the drivers in one lane, or on one
approach, see them lit. The **Signal Visibility Programmer** does that job:

1. Give the head the **Programmable Visibility** visor (or a **Horizontal Louvered** one) with the
   Signal Head Configuration Tool.
2. **Right-click the head** with the programmer.
3. **Right-click the road blocks** that outline the area the head should be seen from, in order
   round the shape: two points make a rectangle, and you can set up to eight. Every point must be
   within 96 blocks of the head.
4. **Right-click the head again** to apply (or sneak + right-click anywhere).

Nothing is written to the head until you apply, so walking away halfway changes nothing.
**Sneak + right-click the head** to clear its area.

- A **Programmable Visibility** head looks lit only to a player standing in that area, and dark
  from everywhere else.
- A **Horizontal Louvered** head tilts its slats to pass the band between the area's nearest and
  farthest points, so drivers in the area see it and drivers farther back do not.

## Blankout signs

The **Blankout Box** is a sign that is dark until it is needed: a lit legend on a black face, like
the NO LEFT TURN sign that lights only while pedestrians are crossing.

**Setting it up.** Take the Signal Head Configuration Tool in **Open Config GUI** mode and
right-click the box. Each row is one setting: **Body Color**, **Visor Color**, **Visor Type**,
**Mount Type**, **Body Tilt**, **Sign Type** (the legend) and **Signal State**. The tool's other
modes work on it as on a head, and **Cycle Bulb Type** steps the legend.

| Legend | Lit when linked to a controller |
|---|---|
| **Don't Walk** | While its pedestrian signal shows DON'T WALK (flashing during the clearance) |
| **Do Not Enter** | The same as Don't Walk |
| **No Left Turn**, **No Right Turn** | While the turn is not allowed: during the pedestrian and protected phases |
| **No U-Turn** | Steady while an [Advanced mode](advanced-mode-asc3.md) preempt that lights this circuit's signs is running; dark otherwise |
| **Train** | Flashing while such a preempt is running; dark otherwise |

**Link it** with the Signal Link Tool to the circuit it belongs to, like a head. The No U-Turn and
Train legends are lit only by preempts: in the controller's preempt screen, turn on the circuit in
the preempt's **SIGNS** row. In Normal mode, which has no preempts, they stay dark.

**A box that is not linked** is run by hand: set **Signal State** to Green for lit, Yellow for
flashing, or Red or Off for dark.

## Where signals can hang

- **Poles and mast arms** — see [Mast Arms](mast-arms.md) for the multi-block curved arms.
- **Span wire** — see [Span Wire](span-wire.md).
- **Pedestal bases**, for crosswalk signals and low-mounted heads.

### Impact resistant poles

For a corner with a history of being hit, the **Impact Resistant Traffic Pole** is a heavier
version of the thick pole: a tube the full width of its block, in the same five finishes. It
stacks, carries signals, arms and signs, and stands on the same choice of bases as the thin and
thick poles.

### Pole finials

A pedestal pole's top can wear a decorative **Pole Finial** — Small Ball, Large Ball, Acorn,
Fluted Urn, Spire or Flat Cap. It is a block of its own, placed on top of the pole, and it takes
the pole's own colour, so a repaint of the post repaints the ornament with it.

The **Street Light Configuration Tool** is the quicker way: right-click anywhere on an upright
pedestal pole and it fits, swaps or removes the finial on the top of that stack, so a tall post can
be styled from the ground. Sneak-right-click changes the tool's mode, the same as the other
configuration tools.

A finial only fits an **upright pedestal pole** — its collar is cut to that tube, and it pops off
as an item if the pole below it goes.

A **concrete pole** has its finial built in. The same tool mode switches the top of a concrete
pole between its flat cap and its metal finial: a ball on the round pole, a stepped pyramid on
the octagon.

### Pole bases

An upright **thin, thick or impact resistant traffic pole** standing on the ground draws a
bolted base at its foot. Sneak-right-click the Street Light Configuration Tool to its **Cycle Pole Base** mode,
then right-click anywhere on the pole to step through the styles:

| Style | Looks like |
|---|---|
| Standard square bolted base | A square plate with a domed nut cover at each corner. The default |
| Standard squircle bolted base | The same plate with rounded corners |
| Slim square bolted base | A thin plate on exposed anchor bolts, for a slimmer pole |
| Pedestal base | A tall tapered square base |
| No base | The bare pole |

A pole standing on a hand-placed Traffic Pole Base block, on another pole or on a guardrail
draws no base of its own.

On a **concrete pole** the same mode steps its plinth: the pole's own, the other profile's (an
octagon plinth under a round pole, or the reverse), or none.

## Related

- [Advanced Mode (ASC-3)](advanced-mode-asc3.md) — ring-barrier phase plans, overlaps, preemption
- [Crosswalks & APS](crosswalks-and-aps.md) — pedestrian signals and audible units
