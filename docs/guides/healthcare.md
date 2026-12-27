# Healthcare

A hospital's fit-out: patient rooms and wards, the ICU and emergency department, nurses' stations,
the operating room, clinics, dialysis, imaging, the lab, the pharmacy, the morgue, maternity,
rehabilitation and the waiting room, plus the building systems a hospital runs on. It is the
**CSM: Healthcare** module, and it needs nothing but **CSM: Core**.

Nothing here is a working medical simulation. Most pieces are furniture with a click or two (a
screen that switches, a light, a seat); a handful are small working systems: **nurse call**, the
**waiting room queue**, **code blue**, the **medical gas alarm**, **infant security** and the
**ED tracking board**.

## The two tabs

| Tab | What's in it |
|---|---|
| **CSM: Healthcare - Patient Care** | Beds, stretchers and everything round a bed (headwalls, monitors, IV poles, curtains, room furniture, nurse call devices and dome lights), corridor rails, wheelchairs and lifts, the exam room, dental and eye exam chairs, dialysis and infusion chairs, maternity, rehabilitation, the waiting room and its queue, the playroom and the [hospital wayfinding panel](wayfinding.md) |
| **CSM: Healthcare - Clinical** | The nurse call master panel and nurses' station, medication carts and dispensers, the ICU and ED, surgery support, dialysis and endoscopy equipment, imaging (CT, MRI, X-ray, C-arm, mammography, ultrasound), the lab and research lab, the pharmacy, the morgue, teaching models, the building systems and the operating room |

Every block is listed in [Healthcare: Patient Care](../reference/healthcare-patient-care.md) and
[Healthcare: Clinical](../reference/healthcare-clinical.md).

A hospital also uses pieces from other modules: hospital doors, sliding doors, smoke barrier doors,
wayfinding stripes and room signs come with **CSM: Building Materials** (see [Doors](doors.md)),
the helipad with **CSM: Transit** ([Transit](transit.md)), the eyewash station and decon sink with
**CSM: Life Safety** ([Emergency Services](emergency-services.md)), and pews and the commercial
laundry with **CSM: Furniture & Novelties**.

## Common clicks

Most pieces follow a few simple rules:

- **Screens** (monitors, ventilators, analysers, pumps, the patient room TV, the anaesthesia
  machine and so on): **right-click** switches the screen on or off.
- **Seats** (recliners, visitor chairs, wheelchairs, beam seating, lecture seats, the operating
  table): **right-click** to sit. A seat that also has a screen, the **infusion recliner** and
  **dental chair**, sits on a click and switches its pump screen or operatory light on a
  **sneak + right-click**.
- **Lights** (reading lights, exam lights, the surgical light, IN USE lights, the infant warmer):
  **right-click** steps from following redstone to off, then on, then back to following redstone.
- **Cabinets with doors** (the morgue cabinet, the CO2 incubator): **right-click** opens or shuts
  the door of the cell you click. The morgue tray slides half out.
- **Two-block pieces** (tall cabinets, wide tables, the headwall): placing one places both halves,
  and breaking either breaks both.

## Beds and stretchers

A hospital bed is two blocks long, like a vanilla bed. Place it where the **head** should go
(usually against a wall); the foot stretches out towards you. There are white, blue, green and
mauve blanket beds, an ICU bed, a bariatric bed, a labour and delivery bed, and two **transport
stretchers** (standard and trauma) that work the same way.

| Click | What it does |
|---|---|
| **Right-click a long side** | Raises or lowers the side rails |
| **Sneak + right-click** | Raises or lowers the bed |
| **Right-click anywhere else** (the top, or an end) | Sits you up in the bed, facing the foot |

You can't sleep in a hospital bed; it is a seat. Hang a **Patient Headwall** on the wall above the
head, with its **upper panel** above that.

The **Patient Simulation Mannequin** goes in the block **above** a bed or table and lies down on
it: on a bed it follows the bed's height and raised back. Place it on the bed and it takes the
bed's direction.

## Privacy curtains

The **Cubicle Curtain Track** goes in the ceiling, in place of a ceiling tile (it draws a tile of
its own). Tracks side by side join into runs with corners, tees and end caps.

- **Placing a track** hangs a curtain under it straight away: the same length as the curtain
  beside it, or down to one block above the floor.
- **Right-click the curtain** (or its track) to draw the whole curtain open or closed. Open, it
  bunches at the end of the run nearest where you clicked.
- **Sneak + right-click the curtain** to change the cloth of the whole curtain: mint, blue check,
  beige or white.
- **Breaking a track** takes down the curtain under it.

To hang a curtain under a whole run at once, or to set its drop exactly, use
`/csmhealthcare curtain fill` (see [Commands](#commands)).

## Ceiling booms, pendants and lights

The **ICU Pendant**, **Surgical Equipment Boom**, **Trauma Bay Exam Light**, **Surgical Light
(Twin Head)** and **Ceiling X-Ray Tube** hang from the ceiling on a drop column.

**Use the item on the underside of a ceiling.** The head goes in at its working height (one block
above the floor for the pendant and boom, two for the lights and the X-ray tube), and the column
fills up to the ceiling by itself. Breaking the head or any part of the column takes the whole
piece down.

The **Ceiling Patient Lift** is different: it goes in the ceiling-tile layer like the curtain
track, with its motor hanging below.

## CT, MRI and other big equipment

The **CT Scanner** and **MRI Scanner** take up several blocks (the CT 8, the MRI 13: the table and
the gantry or magnet). Place one and it fills its whole footprint; if anything is in the way, it
won't place and the action bar says **Not enough room -- blocked at x, y, z**. You can click it
anywhere, and breaking any part removes the whole scanner.

The **Mobile C-Arm** reaches over the cell in front of it with no collision, so you can wheel it
over an X-ray or operating table.

## Nurse call

A patient presses a **device** (the **Nurse Call Station** on the wall, the **Pillow Speaker** or
the bathroom **Pull Cord**); the call lights that room's **Dome Light** over the door, and the dome
light is one room on a nurses' station **Master Panel**.

| Block | What a click does |
|---|---|
| A device | **Right-click** places a call, or cancels it. While it calls, it gives a redstone signal of 15 |
| **Dome Light** | **Right-click** cancels the room's calls, as a nurse does on arriving |
| **Master Panel** | **Right-click** lists the calling rooms. A new call chimes; while any room calls, the panel's alarm lamp lights and it gives redstone |
| **Nurses' Station Counter (Monitors)** | **Right-click** lists the calling rooms of its panel |

**Each master panel holds six rooms**, numbered in the order you link them. For more rooms, put
more panels side by side. A device can also link straight to a panel, as a room of its own.

### Linking by hand

1. **Sneak + right-click the master panel** to pick it.
2. **Sneak + right-click each dome light** to make it a room on that panel.
3. To link devices to a room: **sneak + right-click the dome light** to pick it (with nothing
   picked, a dome light picks itself), then **sneak + right-click each device** in that room.

The action bar confirms each pick and link. Your pick lasts until you pick another block or log
out. Sneak + right-click something already linked to your pick to **unlink** it; breaking a block
unlinks it too, which frees its room on the panel. A device that was calling before you linked it keeps its call, and its room lights up as soon
as the link is made.

### The station monitors

The **Nurses' Station Counter (Monitors)** shows one master panel's calls. Pick the panel with a
sneak-click, then sneak-click the counter. While any of the panel's rooms is calling, both screens
change to a flashing CALL screen with the room numbers (1 to 3 on the left screen, 4 to 6 on the
right), the calling rooms lit amber. Any number of counters can show the same panel.

Station counters, lab benches and waiting room beam seating join into runs on their own and turn
L and T corners, the way stairs do.

## The waiting room queue

A **queue** belongs to a controller: the **Check-In Kiosk** or the **Queue Call Console (Desk)**.

- **Right-click the controller** to call the next number. The action bar shows **[Queue] Now
  serving 042**. Numbers run from 1 to 999, then start again at 1.
- A **Now Serving Display** shows NOW SERVING, the number and, if set, the desk. Link it to a
  controller with `/csmhealthcare queue link <controller x y z> <display x y z>`; several displays
  can follow one controller.
- Set a display's desk number with `/blockdata` on it: `{desk:3}` (0 to 99; 0 shows no desk line).

## Code blue

The **Code Blue Button** is the blue wall station a nurse presses; the **Code Blue Annunciator**
is the strobe and chime that answers.

- **Right-click the button** to call a code. It lights, gives a strong redstone signal of 15 (into
  its wall too, as a vanilla button does) and sets off every annunciator linked to it.
- An active annunciator flashes, gives off light and chimes every few seconds until the code is
  reset. It also goes off whenever it is powered by redstone, with no links at all.
- **Sneak + right-click** the button or any linked annunciator to **reset** the code. If redstone
  still holds an annunciator on, it says so.

Buttons and annunciators are linked by command only, any number to any number:
`/csmhealthcare codeblue link <button x y z> <annunciator x y z>`.

## Medical gas and infant security alarms

**Medical Gas Master Alarm Panel.** Power it with redstone and it goes into alarm: the oxygen LOW
lamp flashes and it buzzes every few seconds. **Right-click** silences the buzzer (and right-click
again turns it back on); the lamp keeps flashing while the alarm lasts.

**Infant Security Door Panel.** It is linked by redstone only. Power the **wall block behind it**
and it goes into alarm, giving a redstone signal of 15 out of every other side. The alarm
**latches**: it stays on after the input goes off, until you **right-click** it. While the input
is still on, a click tells you the tag alarm is still active.

## The ED tracking board

The **ED Tracking Board** is a wall screen listing the emergency department's beds, seven to a
board: bed, patient initials, status, time in the department and nurse, under a title and the
clock. It runs on its own from the time of day: patients move through TRIAGE, WAITING, IN ROOM,
LAB or IMAGING, ADMIT or DISCHARGE, then CLEANING and OPEN. Every name is invented.

Boards side by side or stacked, facing the same way, page on through the beds: a bank of four shows
28. Two settings, by `/blockdata` on a board:

| Key | What it sets |
|---|---|
| `beds` | How many beds the department has, 1 to 40 (default 24) |
| `seed` | Any whole number: a different seed gives a different set of patients |

## Commands

`/csmhealthcare` needs operator permission (level 2). Positions are `x y z`.

| Command | What it does |
|---|---|
| `nursecall link <parent> <device>` | Links a dome light or device to a master panel, a device to a dome light, or a station counter with monitors to a master panel |
| `nursecall unlink <parent> <device>` | Undoes one link |
| `nursecall status <x y z>` | What a panel, dome light, device or station counter is linked to, and which are calling |
| `nursecall prune` | Drops links to blocks that are gone |
| `curtain fill <track> [drop\|auto] [pattern]` | Hangs a curtain under the whole run: `drop` is 1 to 15 panels, `auto` reaches down to one block above the floor; pattern `mint`, `blue_check`, `beige` or `white` |
| `curtain open <x y z>` / `curtain close <x y z>` | Opens or closes the curtain at a track or curtain panel |
| `curtain pattern <x y z> <pattern>` | Changes a curtain's cloth |
| `curtain clear <track>` | Takes down the curtain under a run |
| `boom fill <head>` | Fills the drop column above a ceiling-hung head up to the ceiling (at most 8 blocks) |
| `boom clear <head>` | Takes the column down, leaving the head |
| `unit fill <scanner>` | Fills any free cells of a CT or MRI's footprint |
| `queue link <controller> <display>` / `queue unlink ...` | Links a now-serving display to a kiosk or desk console, or undoes it |
| `queue next <x y z>` | Calls the next number at a controller (or a linked display's controller) |
| `queue set <x y z> <number>` | Sets the number |
| `queue status <x y z>` / `queue prune` | A controller's number and displays, or a display's controller; drops what is gone |
| `codeblue link <button> <annunciator>` / `codeblue unlink ...` | Links a button to an annunciator, or undoes it |
| `codeblue status <x y z>` | A button's annunciators or an annunciator's buttons, and which are active |
| `codeblue reset <x y z>` | Resets the code at a button or annunciator |
| `codeblue prune` | Drops links to blocks that are gone |

The module has no config file of its own.

## Survival

Both tabs are made at the **CSM Fabricator**, priced by what a piece is made of: a bed costs a
frame, a motor and its controls; anything with a screen, or that calls someone, costs electronics;
the CT and MRI cost several of each; a curtain costs cloth; a sign costs a sign blank. See
[Survival & Crafting](survival-and-crafting.md).
