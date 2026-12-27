# Fire Alarm Systems

A working building fire alarm: initiating devices report to a control panel, the panel decides
what to do, and notification appliances sound together across the building.

## The pieces

| | |
|---|---|
| **Control panel** | The brain. Right-click for its front panel screen. Two makes: the Simplex 4100 style **Fire Alarm Control Panel**, and the **Edwards iO** panel in red or white |
| **Initiating devices** | Pull stations, smoke and heat detectors, sprinkler flow switches |
| **Notification appliances** | Horns, horn/strobes, bells, speakers, speaker/strobes, and beacons |
| **NAC booster** | A red wall cabinet that sounds a far part of a big building for its panel (see [Big buildings](#big-buildings)) |

## Wiring it up

1. Place a **control panel**.
2. Place your **horns, bells and strobes** through the building.
3. Place **pull stations and detectors**.
4. With the **linker**, click the panel to select it, then click each appliance and each
   initiating device to link it to that panel. Devices can be re-linked freely — the linker tells
   you whether it linked, re-linked, or was already linked.

The linker remembers its selected panel, even after you put it away. Sneak-right-click the air to
clear the selection before you start on another building. Its tooltip shows which panel it holds.

The panel groups its appliances by the sound they play, so one channel drives every horn making
the same noise rather than each one shouting independently.

!!! tip "Sensitive to flashing light?"
    Each player can turn off the strobes' flash in their own game with
    [`enableStrobeEffect`](../getting-started/configuration.md#enablestrobeeffect). The alarm still
    sounds. To keep the strobes flashing but stop them from lighting up the whole room on your
    screen, turn off
    [`enableStrobeRoomFlash`](../getting-started/configuration.md#enablestroberoomflash) instead.

### A whole building at once

A building with a few hundred appliances is a few hundred aimed clicks, and a wall speaker is a
thin plate the crosshair has to find. The **Fire Alarm Area Linker** links by box instead:

1. Click the **panel** to select it.
2. Click one **corner** of the building, then the **opposite corner**.

Every fire alarm device inside the box is then linked as if you had clicked each one with the
linker. Appliances join the panel. Pull stations, detectors, door holders and annunciators are
pointed at it. A device that belonged to another panel moves to this one. The linker reports how
many of each it linked.

**Sneak-click the second corner** to unlink everything in the box from the panel instead. Sneak-click
the air to forget a half-made box, and again to forget the panel. Sneak-clicking a panel prunes its
missing devices, as the plain linker does.

A box can hold at most 128 × 128 × 128 blocks in all (a tall tower fits easily). The linker loads
the part of the world the box covers before it links, so you need not stand near every wing of a
big building. Operators can do the same from a command block with
[`/csmfirealarm link`](../getting-started/commands.md#csmfirealarm), which also offers `status`
to list a panel's devices and the missing ones.

## Big buildings

A player hears an appliance only within a set distance of it: **32 blocks** for a horn, bell or
strobe and **48 blocks** for a speaker, unless the server has changed them (see
[Hearing range](#hearing-range)). The panel itself does the sending, so it has to be loaded for
anything to sound. Three things keep a large building working when nobody is near the panel:

- **A panel in alarm keeps itself loaded.** From the moment it goes into alarm (or starts the storm
  warning) until it is reset, the panel holds its own chunk loaded, so the far end of the
  building goes on sounding with nobody near the panel. It survives a server restart.
- **A pull station reaches its panel anywhere.** Pulling a station, or a detector going into alarm,
  wakes a panel that is out of range and puts it in alarm. "Lost connection" now means the panel
  is really gone or the device is not linked.
- **NAC boosters** sound a far wing from the wing itself.

### NAC boosters

A **NAC Booster Power Supply** is a red wall cabinet, like the Simplex 4009 or an Edwards booster
in a real building, that drives the horns, strobes and speakers of one area for its panel. It
follows its panel: in alarm, silenced, reset, zones and the storm warning all come from the panel,
and it plays the same voice message. Use one for each wing that is a long way from the panel.

To wire one:

1. Place the booster in the wing it serves.
2. With the **linker**, click the **panel**, then the **booster**. The booster is now linked to the
   panel, and the linker has the booster selected.
3. Click each **appliance** in the wing. It is linked to the booster, in the linker's zone. An
   appliance you had already linked to the panel moves to the booster.
4. Pull stations and detectors still link to the **panel**: select the panel again for them.

The **Area Linker** works the same way: click the panel, then the booster, then two corners of the
wing. Right-click a booster with an empty hand to see which panel it follows and what it is doing.

A booster with no panel, or whose panel has been broken, is in trouble. If a booster is broken,
its panel shows it as a missing device (`MISSING 1/1 BOOSTER ...`) until you put it back or unlink
it. A booster only sounds while its area is loaded, which it is whenever a player is near enough
to hear it.

!!! tip "When to use a booster"
    A panel that is in alarm keeps itself loaded, so most buildings need no booster. Use one when
    the server has turned that off, when a building has more panels in alarm at once than the
    server allows to stay loaded, or to keep a large building's wiring in parts you can find.

### Hearing range

How far the alarms carry is a server setting: `hornHearingRange` (32) and
`voiceEvacHearingRange` (48) in the `fireAlarms` section of `csm.cfg`, and
`keepAlarmingPanelsLoaded` for the panel keeping itself loaded. See
[Configuration](../getting-started/configuration.md#firealarms). Players in another dimension
never hear a building's alarm.

A panel that goes into alarm, starts a drill or is reset says so in chat, at most once every
30 seconds. `alarmAnnouncements` in the same section sets who is told: `EVERYONE`, `NEARBY` (players
within 128 blocks) or `OFF`.

### Unlinking

**Sneak-click a device** with the linker to unlink it from the selected panel. Sneak-clicking a
device the panel does not have tells you it was not linked. With a station alerting or siren
controller selected, the same click takes the device off that controller.

**Sneak-click the panel** itself to unlink every device of that panel's that has gone missing,
since a device that has been broken can no longer be clicked. The linker reports how many it
removed.

### Zones

A panel has **zones 1 to 8**, plus **zone 0, the general zone**. Zones let one panel sound only
the part of a building where the alarm is: a pull station on the third floor sounds the third
floor's horns and leaves the rest quiet.

**Setting a zone.** The Fire Alarm Appliance Linker and the Fire Alarm Area Linker each carry a
zone. **Right-click the air** (not sneaking, and not looking at a block) to step it 0, 1 ... 8 and
back to 0. The action bar says which zone is set, and the tooltip shows it. Every device you link
from then on goes into that zone, and clicking a device that is already linked moves it into the
linker's zone.

| Device | In zone 0 | In zone 1-8 |
|---|---|---|
| **Pull station or detector** | Puts **every** zone in alarm | Puts **its own** zone in alarm |
| **Horn, strobe, bell, speaker** | Sounds for **any** alarm | Sounds while **its** zone is in alarm |

- A second device in another zone **adds** its zone to the alarm. The first device stays the one
  the panel names as the origin.
- **DRILL**, redstone, `/csmfirealarm alarm` and the config tool put every zone in alarm.
- The display names the first device's zone (`ZONE 3 FROM 12, 64, -30  Pull Station`) and lists
  the zones in alarm on the top row (`ZONES 1,3` or `ALL ZONES`).
- **RESET** clears every zone.

Devices linked before zones existed are in zone 0, so an older building sounds exactly as it did.
From a command, give the zone as the last argument:
[`/csmfirealarm link <panel> <corner> <corner> <zone>`](../getting-started/commands.md#csmfirealarm),
or `/csmfirealarm alarm <panel> <zone>` to put just one zone in alarm.

!!! tip "Panels heal their own index"

    A panel keeps a reverse index of what feeds it, and writes to it both when a linker is used and
    whenever a device activates the panel. So a world built before that existed repairs itself the
    first time a device goes off — nothing to migrate.

## The panel — "CSM 4100"

An amber-on-black front panel with the lamps and keys a real one has. The Edwards iO panel opens
the same screen under the name "CSM iO64" and works exactly the same way; its cabinet is taller,
rising into the block above.

| Lamps | Keys |
|---|---|
| FIRE ALARM | **ACK** — acknowledge |
| SUPERVISORY | **SILENCE** — becomes RESOUND while silenced |
| TROUBLE | **RESET** |
| SIGNALS SILENCED | **DRILL** |
| AC POWER | **LAMP TEST** |

### First-alarm annunciation

When a device initiates, the panel records **where it was and what it was** and shows it:

```
FROM -212, 64, 89   Pull Station
```

Only the **first** device to report is kept while the alarm is active, which is what a real panel
does. A reset clears it. Alarms with no reporting device — a drill, a redstone trigger — simply have
no origin line. A device that reports during a drill ends the drill, and the alarm is real.

A **silenced** panel sounds again when another device reports, when another zone goes into alarm or
when somebody pulls a station. The same detector still seeing the same fire does not undo it.

The panel also stays in sync with alarms raised elsewhere, so an open screen tracks a pull station
somebody else just hit.

### The panel's buzzer

Like a real panel, the panel sounds a buzzer of its own, heard close to the panel (about 12
blocks):

| When | Buzzer |
|---|---|
| In alarm, not yet acknowledged or silenced | The alarm tone, repeating |
| Otherwise, in trouble and not acknowledged | The trouble tone, repeating |
| Reset out of an alarm | One reset tone |

The Simplex-style panel uses Simplex tones and the Edwards iO panel uses Edwards tones.
**ACK** quiets the buzzer, for an alarm and for trouble alike.

### Trouble: missing devices

If a linked appliance or initiating device is broken or replaced by something else, the panel does
not forget it. It goes into **trouble**: the TROUBLE lamp lights, the trouble buzzer sounds, and
the display steps through each missing device every two seconds, with its kind and coordinates:

```
MISSING 2/3 INITIATING 142,7,-2297
```

ACK silences the buzzer, but the TROUBLE lamp stays lit while anything is still missing. The
trouble clears when the device is put back (the same kind of block at the same spot) or when you
unlink it with the linker (see [Unlinking](#unlinking)). A panel with nothing linked yet is not
in trouble, so a new panel does not beep before you have set it up, though its display says
NO APPLIANCES LINKED.

## The remote annunciator — "CSM 5860"

The **Remote Fire Alarm Annunciator** is the keypad by the front door that tells the fire
department what the panel says, and lets them work the panel without walking to it. It is
modelled on a Silent Knight 5860: a grey keypad with a backlit four-line, 20-character LCD, five
LEDs and the panel's keys.

Link it like a pull station: click the panel with the linker, then the annunciator. (The Area
Linker picks annunciators up too.)

| LED | Lit when |
|---|---|
| AC POWER (green) | Linked to a panel |
| ALARM (red) | The panel is in alarm. Flashes until the alarm is acknowledged |
| SUPERVISORY (yellow) | The panel's storm warning is on |
| TROUBLE (yellow) | Flashes for a new trouble; steady while a device is still missing |
| SILENCED (yellow) | The signals are silenced |

The LCD shows **SYSTEM NORMAL** with the panel's model and the time of day, or the most important
event: the first alarm with its zone, coordinates and device, then supervisories and troubles.
When there is more than one event, the top right corner counts them (**1/3**).

**Right-click** for its keypad screen: the LCD, the LEDs, the panel's event list, and the **ACK**,
**SILENCE** (RESOUND while silenced), **RESET** and **DRILL** keys, which do exactly what the same
keys on the panel do, however far away the panel is. The arrow keys, or 2 and 8 on the number pad,
step the LCD through the events; a digit jumps to that event.

The panel has to be loaded for the keys to reach it; the display keeps showing what it last saw,
and still shows an alarm, while the panel is too far off to load. An annunciator that is not
linked to a panel lights its ALARM LED when a fire alarm sounds near it.

### More than one panel

Each panel keeps its own sounds and strobes. Two panels in alarm near each other both flash their
own strobes, and silencing or resetting one leaves the other sounding. Breaking a panel during an
alarm puts out its strobes and stops its sounds.

## Detectors

A detector watches the column beneath each position within **15 blocks**, running downward until it
reaches a floor — anything that blocks movement — so a detector on the ceiling of a room covers that
room rather than everything below it in the building.

### Detector with a strobe

The **Gentex 710CS-C** is a smoke detector with a strobe built in. You link it to a panel like any
other detector, and it reports to that panel like one. When the panel goes into alarm, its strobe
flashes with the panel's other strobes, whatever set the alarm off.

## Home smoke and CO alarms

Three home alarms detect and sound on their own, and interconnect so that every alarm in the house
sounds together:

| Alarm | Detects | Sounds |
|---|---|---|
| **Kidde Smoke Alarm** | Smoke | Temporal-three: three beeps and a pause |
| **ADT Carbon Monoxide Detector** | Carbon monoxide | Temporal-four: four short beeps and a long pause |
| **Nest Protect 2nd Generation** | Both | Temporal-three (smoke outranks CO) |

There is no smoke or CO in the game, so all three look for fire, as every detector does. A newly
placed alarm does nothing until you link it, so the ones already in your world stay decorative.
(The **Gentex Smoke Alarm** stays an ordinary detector that only reports to a panel.)

**A home with no panel.** With **no panel selected** on the Fire Alarm Appliance Linker, click one
alarm, then each other alarm in the house. They join that first alarm's group. Sneak-click an
alarm with the linker to take it off its group. To do a whole house at once, use the Fire Alarm
Area Linker with nothing selected: click one alarm, then two corners (sneak-click the second
corner to disconnect them instead). [`/csmfirealarm link <alarm x y z> <corner> <corner>`](../getting-started/commands.md#csmfirealarm)
does the same with an alarm's position in place of a panel's.

- When one alarm detects a fire, every alarm in its group beeps together. They stop about half a
  minute after the fire goes out: nothing latches.
- **Right-click an alarm** (empty hand, or anything but a linker or config tool) to press its
  **test button**: a quiet group sounds for two cycles. Pressed while the group is sounding, it
  **hushes** the group for ten minutes.

**A home with a keypad.** Place a **Home Fire & Security Keypad** (a control panel), select it
with the linker, and link the alarms, horns and strobes to it as on any panel; the linker's zone
applies. Linked to a panel, an alarm reports to it and sounds when the panel is in alarm, in
temporal-four if every report was carbon monoxide (the display says `*** CO ALARM ***`). SILENCE
and RESET stop the alarms with the horns. Right-clicking such an alarm tells you which panel and
zone it reports to; test the home with **DRILL** on the keypad. Linking an alarm to a panel takes
it off any group, and joining a group unlinks it from its panel.

## Sound

Sound is spatially aware and follows the player:

- Appliances are grouped **by channel**, one per distinct sound, rather than one per block.
- Volume attenuates with distance from the appliances on that channel.
- Sound is server-driven and client-rendered, so what you hear matches where you are.

### Choosing a sound

Most appliances have **two** sound options at most. A few have a longer list, as long as the
real unit's: the Gentex Commander 3 family and the bells. On those, **sneak-click with an empty
hand** to step to the next sound; chat tells you which one it is now set to.

### Bells

Three working fire alarm bells ring with the panel's horns: the **Simplex 4090 Fire Alarm Bell**,
and the **System Sensor Fire Alarm Bell** in grey or red. Link them to a panel like any other
appliance. Sneak-click a bell with an empty hand to cycle the four patterns a real bell circuit
rings:

| Pattern | Rings |
|---|---|
| **Code 3** | Three rings and a pause, over and over |
| **Code 4-4** | A coded pattern of fours |
| **Continuous** | Without stopping |
| **March Time** | On and off, 120 times a minute |

## Redstone

The control panel reads redstone input, so an alarm can be triggered by anything in the world that
can produce a signal — a tripwire, a pressure plate, or a circuit of your own.

## Exit signage

Exit signs and emergency lighting have a tab of their own, Exits & Emergency Lighting. They are
not part of the panel system, and are listed in the
[Exits & Emergency Lighting reference](../reference/exits-and-emergency-lighting.md).

### Traditional and specialty exit signs

Seven exit signs are set up after you place them, instead of coming in a block per combination:

| Sign | What it is |
|---|---|
| Traditional Exit Sign | The everyday square-cornered plastic sign, white or black |
| Traditional Exit Sign (Rounded) | The same with rounded corners |
| Exit Sign / Emergency Light Combo | A sign with two emergency lamp heads above its top corners |
| Die-Cast Exit Sign | A heavier cast metal sign: brushed aluminum, black or white |
| Vandal-Resistant Exit Sign | A sign inside a clear protective shield, for garages, stairwells and outdoors |
| Photoluminescent Exit Sign | A thin self-glowing panel that needs no power |
| Explosion-Proof Exit Sign | An industrial sign in a heavy cast frame with a conduit hub on top |

**Right-click a placed sign** to open its screen. Each row is one option; left-click a button for
the next choice and right-click for the previous one. The sign changes as you click:

- **Legend:** EXIT or SALIDA
- **Letters:** red or green
- **Housing:** the sign's color, which its mount matches
- **Arrow:** none, left, right or both. Arrows you have not picked still show faintly, molded
  into the housing, as on a real sign
- **Mount:** on the wall; hung from the ceiling; or sticking out from a wall at one end. A hung
  sign shows its legend on both sides
- **Emergency Heads:** none, square LED heads or round lamps, on the ends of a traditional sign

Placing a sign against a wall mounts it on the wall, facing out; placing it under a ceiling hangs
it from the ceiling. The creative tab has a few common setups ready to place, and a sign you pick
up or break keeps its setup.

!!! tip "Emergency heads and redstone"

    As with the emergency lights, redstone is the building's mains power. A sign with heads that
    loses its redstone signal is running on battery: its heads light up and throw light forward.
    The legend is lit either way. Signs without heads ignore redstone.
