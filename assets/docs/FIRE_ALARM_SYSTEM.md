# Fire Alarm System

Deep-dive technical documentation for the fire alarm subsystem in the City Super Mod.

## Overview

The fire alarm system simulates realistic fire alarm notification appliances (horns, horn
strobes, speakers, speaker strobes) connected to a central control panel. When activated, the
system plays spatially-aware audio that follows the player with distance-based volume
attenuation, using Minecraft's `MovingSound` API via a custom channel-based packet system.

All fire alarm code lives in `modules/lifesafety/src/main/java/com/micatechnologies/minecraft/csm/lifesafety/`.

**Who hears an alarm is decided on the server.** The panel's tile entity sends each player the
sounds of the appliances within hearing range of them, so an alarm sounds only while the panel's
chunk is loaded. A building larger than the server's view distance (the City of Alto's is about
150 blocks to the nearest player) used to go quiet at its far end. Three parts fix that, below:
a sounding panel keeps its own chunk loaded ("Keeping a sounding panel loaded"), a device in alarm
loads its panel's chunk to report ("Waking the panel"), and NAC boosters sound a far wing's
appliances from where the booster is ("NAC booster power supplies").

## Architecture

```
                          Server Side                              Client Side
                    ┌──────────────────────┐              ┌──────────────────────┐
                    │  TileEntity           │   packets    │  FireAlarmSound      │
  Redstone ───────> │  FireAlarmControl    │ ──────────> │  PacketHandler       │
                    │  Panel               │              │                      │
                    │                      │              │  Map<channel,        │
                    │  Groups horns by     │              │    MovingSound>      │
                    │  sound resource name │              │                      │
                    │                      │              │  FireAlarmVoiceEvac  │
                    │  Tracks players in   │              │  Sound (per channel) │
                    │  range per channel   │              │                      │
                    └──────────┬───────────┘              └──────────────────────┘
                               │
                    ┌──────────┴───────────┐
                    │  Connected Appliances │
                    │                      │
                    │  ┌─────────────────┐ │
                    │  │ Horn/Horn Strobe│ │  ← AbstractBlockFireAlarmSounder
                    │  │ (positional)    │ │
                    │  └─────────────────┘ │
                    │  ┌─────────────────┐ │
                    │  │ Speaker/Speaker │ │  ← AbstractBlockFireAlarmSounderVoiceEvac
                    │  │ Strobe (voice)  │ │
                    │  └─────────────────┘ │
                    └──────────────────────┘
```

## Key Classes

### Control Panel
- **`BlockFireAlarmControlPanel`** -- The block class. Detects redstone input via
  `neighborChanged()`. Right-click opens the panel GUI (GUI id 3); the block itself performs no
  alarm actions. Implements `ICsmTileEntityProvider`.
- **`TileEntityFireAlarmControlPanel`** -- Server-side tickable tile entity (20-tick rate).
  Manages connected appliances, groups horns by sound, sends/stops MovingSound packets per
  channel. Stores alarm state, storm state, acknowledgement, drill flag, sound index, and
  connected appliance positions in NBT. State transitions (alarm, storm, audible silence,
  acknowledgement) call `syncServerToClient` so an open GUI tracks alarms raised elsewhere.

### Panel makes: Simplex 4100, Edwards iO and the home keypad

The original panel is a Simplex 4100. `BlockFireAlarmEdwardsIOPanel` (registry names
`firealarmedwardsiopanelred` / `firealarmedwardsiopanelwhite`) is an Edwards iO64 in red or white:
a subclass that shares the tile entity, GUI, linking and every behaviour, and overrides only its
cabinet (15.6 x 26 x 3 px, 1.625 blocks tall, rising into the block above -- the iO64's 0.6
width-to-height ratio, at the tallest that stays one block wide), its GUI title and its buzzer
sounds. The linker and config tool test `instanceof BlockFireAlarmControlPanel`, so a subclass
needs nothing else. Red and white are separate blocks, like the mod's other red/white devices.

`BlockFireAlarmHomePanel` (`home_fire_alarm_keypad`, "Home Fire & Security Keypad") is the third:
a house's alarm keypad by the front door, built the same way, with a 10 x 7 px cabinet from
`gen_fire_protection.py`, the screen titled "CSM HOME / HOME FIRE & SECURITY"
(`getPanelSubtitle`), and keypad beeps synthesised by `gen_life_safety_sounds.py`
(`home_keypad_alarm` in temporal-three, `home_keypad_trouble`, `home_keypad_reset`). See
Residential Smoke and CO Alarms below.

### The panel's own buzzer and trouble

A real panel sounds a buzzer behind its door; CSM's does too, on a channel of its own
(`panelbuzzer_x_y_z`, 12-block range) positioned at the panel, so it never disturbs the
appliances' channels. Each panel block names its three sounds (`getBuzzerAlarmSound`,
`getBuzzerTroubleSound`, `getBuzzerResetSound`): the Simplex 4100 uses `simplex_panel_*`, the
Edwards iO `edwards_io_*`.

| State | Buzzer |
|---|---|
| Alarm, not acknowledged, not silenced | alarm sound, looping |
| Otherwise, trouble latched | trouble sound, looping |
| Reset out of an alarm | reset tone, once (`world.playSound`) |

**Trouble** (`trb`) is raised when more linked devices are missing than the last ACK covered.
Missing means loaded but no longer a device: an appliance whose block is no longer an
`AbstractBlockFireAlarmSounder`, or an initiating device with no `TileEntityFireAlarmSensor`.
ACK clears the latch and quiets the buzzer; the TROUBLE lamp stays lit while anything is still
missing, as on a real panel. An empty panel is not in trouble -- a panel just placed should not
beep before it is set up -- though its display still says NO APPLIANCES LINKED.

**Nothing is forgotten.** A missing device stays linked until it is put back (the same kind of
block at the same position clears it on its own) or unlinked with the linker. The panel used to
prune a missing appliance every five minutes and drop a missing initiating device on reset, which
erased the only record of where it had been. The display steps through the missing devices every
two seconds: `MISSING 2/3 INITIATING 142,7,-2297`.

### Panel GUI ("CSM 4100")
- **`FireAlarmControlPanelGui`** -- Client-side front-panel screen: amber-on-black display,
  FIRE ALARM / SUPERVISORY / TROUBLE / SIGNALS SILENCED / AC POWER lamps, and ACK, SILENCE
  (RESOUND while silenced), RESET, DRILL and LAMP TEST membrane keys. Drawn in a fixed
  372x238 design space scaled about the screen centre, the same approach the ASC-3 programmer
  uses; mouse coordinates are mapped back through that scale. The voice evacuation message is
  picked from a scrollable list rather than cycled.
  - The appliance census (SPKR / HORN / STRB) is computed **client-side** once a second by
    classifying each linked position exactly as `rebuildApplianceCache` does. Positions in
    unloaded chunks are counted separately and never reported as trouble -- a client cannot
    tell an unloaded appliance from a removed one. "Unloaded" is `CsmChunks.isReallyLoaded`, not
    `isBlockLoaded`: on the client a chunk it was never sent comes back as a blank chunk that
    counts as loaded and reads as air, so every appliance past the render distance showed as
    MISSING and lit TROUBLE on a healthy panel (#260). The panel's own missing lists use it too.
  - LAMP TEST is purely local: it lights the panel's own lamps for 60 ticks and sends nothing.
- **`FireAlarmPanelConfigAction`** -- Actions the GUI and the config tool can request:
  `CYCLE_VOICE_EVAC_SOUND`, `AUDIBLE_SILENCE`, `RESET_PANEL`, `TOGGLE_GLITCHY`,
  `SET_VOICE_EVAC_SOUND` (index carried in the packet's `value`), `ACKNOWLEDGE`, `DRILL`,
  `RESOUND`. Append new actions to the end -- the ordinal is what goes over the wire.
- **`ItemFireAlarmConfigTool`** -- Still useful for operating a panel without opening it
  (silence, reset, cycle sound); its `OPEN_GUI` mode was removed when the GUI moved onto the
  block.
- **Who may use it.** `FireAlarmPanelConfigPacketHandler` takes the keys (ACK, SILENCE, RESOUND,
  RESET, DRILL) from any player in reach, and the settings (the voice message, the glitch flag)
  only from one who may build there (`CsmPacketUtils.mayEdit`).

### Alarm Origin (Annunciation)
`activateLinkedPanel` reports the initiating device's position and block registry name to the
panel, which stores them (`aoP` / `aoN`) and shows them on the display as
`FROM x, y, z  <device name>`. Only the **first** device to report is kept while an alarm is
active, matching a real panel's first-alarm display; a reset clears it. Alarms with no reporting
device -- drills, redstone, external API callers -- have no origin and the line is omitted. The
GUI resolves the registry name to a localised name client-side and elides it to fit, so the
coordinates always survive truncation.

### Zones (#335)

A panel has zones 1 to 8 and zone 0, the general zone (`FireAlarmZones`). Every device linked to
it carries a zone:

- **Initiating devices** keep theirs on `TileEntityFireAlarmSensor` (`zn`, written only when not 0).
- **Appliances** keep theirs in the panel's link data (`apZ`, a flat IntArray of x, y, z, zone
  quads listing only the appliances not in zone 0), because most appliances are not tile entities.

A link made before zones existed has no zone and reads as 0, and a panel saved mid-alarm before
zones (no `aZn`) reads as every zone in alarm, so an existing world sounds exactly as it did.

| What | Zones it puts in alarm |
|---|---|
| A device in zone 1-8 | its own zone |
| A device in zone 0 | every zone |
| DRILL, redstone, `/csmfirealarm alarm`, the config tool, the external API (`setAlarmState(true)`) | every zone |
| `/csmfirealarm alarm <panel> <zone>` | that zone (0 = every zone) |

An appliance (horn, strobe, speaker, the strobe-only channel, voice evac) sounds or flashes when its
zone is 0 or is in alarm. A detector with a built-in strobe and a residential alarm (below) are
initiating devices, and use their own zone the same way. A second device in another zone adds its
zone to the alarm (`aZn`, a mask, bit *n* for zone *n*); the first device stays the origin. RESET
clears the zones with the rest.

**How the channels take it.** `rebuildApplianceCache` sorts only the appliances that sound for the
zones in alarm into the channel lists, and adding a zone clears the cache. On the next tick every
channel whose positions changed goes out to the players already on it as the #259 update packet
(`FireAlarmSoundPacket.update`), so the strobes and speakers of a zone joining mid-alarm come in
without the sound already playing restarting; a horn tone that was not playing before starts its
own channel. The speakers are also cached whatever their zone (`cachedAllVoiceEvacPositions`) for
the storm warning, which is not a zoned alarm.

**The display** shows the origin's zone, `ZONE 3 FROM 12, 64, -30  <device>`, and the zones in
alarm right-aligned on the headline row (`ZONES 1,3`, or `ALL ZONES` on a panel whose appliances
are zoned). An unzoned panel in a general alarm shows neither, as before. `/csmfirealarm status`
adds `zones=` (`none`, `all` or `1,3`) and `originZone=` to its `state:` line.

**Setting zones.** The linker and the area linker carry a zone: right-click in the **air** (not
sneaking) cycles it 0, 1 ... 8, 0, shown in the action bar and the tooltip. Sneak-right-click in the
air was taken (it clears the selected panel), and a click on a block that linked nothing is also
offered to the item by the game, so the cycle checks that the player is not looking at a block.
Every link either tool makes is stamped with that zone; clicking a device already linked moves it
into the linker's zone and says so ("Moved from zone 2 to ..."). `/csmfirealarm link <panel>
<corner> <corner> [zone]` takes it as a tenth argument.

### Initiating Devices and the Reverse Index
The link itself lives on the **device** (`TileEntityFireAlarmSensor.lp`), which stores the one
panel it reports to. The panel additionally keeps a reverse index of its initiating devices
(`init`), because the device-side link alone gives a panel no way to enumerate what feeds it.
The index is written both when the linker is used and whenever a device activates the panel, so
worlds predating it heal themselves on first use and need no migration.

Devices can be **re-linked** freely. `setLinkedPanelPos` returns a `LinkResult`
(`LINKED` / `RELINKED` / `ALREADY_LINKED`) and the linker reports each outcome; it previously
refused any device that already had a panel, silently, so the only way to move a pull station was
to break it. The linkers take the device off the panel it reported to before (`relinkTo`, and in one
go for a box), or that panel would go on counting it, flashing it and draining it. A panel that was
not loaded then drops the device itself when it next rebuilds its cache
(`dropDevicesLinkedElsewhere`).

### Detectors with a strobe built in

`BlockFireAlarmDetectorStrobe` (the Gentex 710CS-C) is a detector -- linked, indexed and reporting
exactly as one -- that also implements `IStrobeBlock`. Its tile entity is
`TileEntityFireAlarmSensorStrobe`, a sensor subclass that exists only so the strobe flash renderer
can be bound to these devices and not to every sensor. The panel's `rebuildApplianceCache` adds
indexed initiating devices that are strobes to its strobe-only positions, so they flash with the
appliances; indexing one clears the cache so it flashes at the next alarm without waiting for the
periodic rebuild.

### Detector Scanning
`AbstractBlockFireAlarmDetector.findFire` covers the column under each position within
`RADIUS_AROUND_BLOCKS_CHECK` (15), running down from the detector **until it reaches a floor** --
any block whose material blocks movement -- or until it has descended
`VERT_BELOW_BLOCKS_CHECK` (30), whichever comes first. Liquids and fire do not count as floors, so
a sprinkler's own discharge cannot blind it.

The depth is therefore the height of the room, not a fixed number. That matters because a fixed
depth is simultaneously too deep for a five-block room and too shallow for an atrium: a normal
room now stops after a handful of layers, while an open shaft is still covered to the full 30.
It also means a detector no longer alarms for a fire on the floor below through an intact floor,
which it used to and should not have.

**Why the horizontal radius is not the lever.** Volume is `W^2 x V` and floor area is `W^2`, so
cost per unit of protected floor is exactly `V`, the vertical extent -- the horizontal term
cancels. Halving the radius quarters each scan but needs four times as many heads for the same
floor, which is a wash (slightly worse, given per-head tile entities and looks). Only
the vertical axis buys anything, which is why this stops at floors rather than shrinking the box.

**How it is walked.** Layer by layer from the top down, carrying a per-column "has hit its floor"
flag, rather than column by column. Both cover the same space, but chunk storage is indexed
`y << 8 | z << 4 | x`, so descending a column strides 256 entries per step and misses the cache on
every read, while walking a layer reads contiguously. The flags keep the fast order and still stop
at the floor, and the scan ends early once every column has floored. Reads come straight from each
chunk's `ExtendedBlockStorage`; an all-air section is skipped whole.

**The detector's own layer is exempt from flooring** (read for fire, never marks a column). Without
that, a head mounted flush in a ceiling marks every column blocked on the first layer and is blind
forever -- a silent, total loss of coverage. Verified explicitly (test 5 below).

Chunks are checked with `isBlockLoaded` before being touched: `World.getBlockState` resolves its
chunk through `provideChunk`, which loads from disk and generates terrain for an absent chunk, so
scanning used to pull in neighbouring chunks every 25 seconds. Nothing is lost by skipping them --
fire does not burn in a chunk that is not ticking.

**The fire census skips chunks with no fire** (`FireCensus`, 2026-10). Every section a detector's
height reaches is counted once (its 4,096 blocks; an all-air section is 0 unread), and the count
is then kept by a world listener that hears every block change sent to clients: fire placed,
spreading and burning out. A chunk whose sections in range all hold no fire is not read at all,
and a detector in a building that is not burning costs a few map lookups. Before it, thousands of
detectors re-read their overlapping 31 x 31 areas every 25 s, and on the Alto server that was 3%
of the tick. A change made without telling clients (direct chunk writes, `setBlockState` without
flag 2) is not heard, so a count is trusted for five minutes at most and then taken again. Counts
go with their chunk.

Traversal *order* differs from the old `BlockPos.getAllInBox` walk, so with several fires in range
the one reported may differ. Any fire in range is an equally correct answer and only the first is
used.

Verified in-game against a live panel:

| Case | Expected | Result |
|---|---|---|
| Fire on the room floor, clear air between | detect | `[-470,42,270]` |
| Fire one floor below, intact floor between | **no** detect | no alarm |
| Fire above that floor, same room as head | detect | `[-470,44,270]` |
| Open shaft, fire at exactly 30 below | detect | `[-470,15,270]` |
| Horizontal +15 / +16 | detect / **no** detect | `[-455,44,270]` / no alarm |
| Head flush in a solid ceiling | detect | `[-470,44,270]` |

### Sprinklers
All sprinkler heads extend `AbstractBlockFireSprinkler`, which holds the discharge logic that was
formerly duplicated verbatim in nine block classes. On detecting fire a head floods **two**
blocks: the one beneath itself (the visible discharge) and the fire it actually found -- the
detector used to locate the fire and discard the position, so heads could only ever water
themselves. Flooding is guarded to air, fire and other replaceable blocks, so a head can no
longer delete what a player built under it.

Each flooded position is recorded on the head's tile entity (`wtr`). **Resetting the panel drains
them**: `setAlarmState(false)` walks the reverse index and calls `clearDischargedWater` on every
loaded device. A head whose chunk was not loaded drains at its next look with its panel quiet
(`drainWhenPanelQuiet`), water in a chunk that is not loaded stays on the list until it is, and a
head that is broken drains first. Only blocks that are still water are cleared, and water that spread from the discharge
drains on its own once the sources are gone.

### Sound Playback
- **`FireAlarmSoundPacket`** -- Network packet (server -> client) with fields: `start`
  (boolean), `channel` (string), `soundResource` (string), `hearingRange` (float),
  `speakerPositions` (list of BlockPos). Registered on `Side.CLIENT`.
- **`FireAlarmSoundPacketHandler`** -- Client-side handler. Manages
  `Map<String, FireAlarmVoiceEvacSound>` keyed by channel name. Handles start (create new
  MovingSound), stop (specific channel), and stop-all (empty channel string). `isVoiceHeardAt`
  tells Core's `CsmVoiceAlarms` where a voice or storm message is heard; intercoms are silent
  there (horns do not count, `FireAlarmNacChannels.isVoice`).
- **`FireAlarmVoiceEvacSound`** -- Extends Minecraft's `MovingSound`. Follows the player's
  position every tick. Calculates volume based on distance to nearest speaker/horn position
  using linear attenuation. Uses `MIN_VOLUME = 0.05f` (never zero, to prevent MC from
  discarding the sound) and `MAX_VOLUME = 1.0f`.

### Base Block Classes
- **`AbstractBlockFireAlarmSounder`** -- Base for all horn and horn strobe devices. Extends
  `AbstractBlockRotatableNSEWUD`. Defines abstract method `getSoundResourceName(IBlockState)`
  which subclasses implement to return their sound event ID.
- **`AbstractBlockFireAlarmSounderVoiceEvac`** -- Base for speaker and speaker strobe devices.
  Extends `AbstractBlockFireAlarmSounder`. Returns `null` from `getSoundResourceName()` since
  voice evac audio is managed as a unified channel from the control panel, not per-block.

### Tile Entities
- **`TileEntityFireAlarmSoundIndex`** -- Simple non-ticking tile entity that stores a sound
  selection index in NBT. Used by blocks that need more than 2 selectable sounds (which
  exceeds the 4-bit block meta capacity when combined with NSEWUD rotation).

## Channel System

The sound system uses named "channels" to manage multiple concurrent sounds:

| Channel Name | Purpose | Hearing Range |
|---|---|---|
| `"voiceevac"` | Voice evacuation speakers | `fireAlarms.voiceEvacHearingRange`, 48 blocks by default |
| `"storm"` | Storm/tornado alarm speakers | the same as voice evac |
| `"csm:<sound_id>"` | Each unique horn sound | `fireAlarms.hornHearingRange`, 32 blocks by default |
| `"strobeonly"` | Strobes with no sound of their own | the horn range |

The ranges are server config (`CsmConfig`, category `fireAlarms`, 8 to 256 blocks), read through
`FireAlarmRanges`. The start packet carries the range (`hearingRange`), and the client's falloff
(`FireAlarmVoiceEvacSound.calculateVolume`) is computed from it, so a client needs no setting of
its own. `CsmFireAlarmQuery.MAX_HEARING_RANGE` and `HORN_HEARING_RANGE` are the defaults;
`getMaxHearingRange()` and `getHornHearingRange()` are the ranges in force. The query answers for
the appliances that sound or flash: those in a zone in alarm, silenced or not, and for the storm
warning the speakers only.

**Only players in the source's dimension hear it.** A position in the Nether at the same
coordinates as a speaker in the Overworld used to be sent the alarm. `FireAlarmNacChannels.hears`
checks the dimension first; every online player is still walked, so one who has changed dimension
is sent the stop.

Multiple channels play simultaneously. For example, a building with SpectrAlert horns and
TrueAlert horns running simultaneously would have channels `"csm:spectralert"` and
`"csm:stahorn"` active at the same time, each with their own `MovingSound` instance on
each player's client.

**Channels are per panel on the wire.** The names above are what the panel keeps internally;
every start and stop packet carries the name with the panel's position appended
(`"voiceevac@12_64_-30"`, `FireAlarmNacChannels.scoped`; the buzzer's channel already
carries it). With shared names, two panels a player could hear would replace each other's
positions on the client -- one panel's strobes flashing, the other's dark -- and one panel's stop
would silence the other. For the same reason a panel stopping everything sends a stop per channel
it runs, never the stop-all packet (an empty channel), which the client still honours but only
its own disconnect cleanup uses. A panel stops its channels when it is broken or its chunk
unloads (`invalidate`, `onChunkUnload`), since it never ticks again to do so; before, a broken
panel's strobes kept flashing on every client that had them.

`ActiveStrobeRegistry` holds positions per channel, and a strobe flashes while any running
channel names it: a horn strobe is on its horn's channel and on the strobe channel at once, so
stopping one must not put out a strobe the other still drives.

### Strobes light the room (`StrobeRoomFlash`)

Everything `TileEntityFireAlarmStrobeRenderer` draws (the lens, halo, beam, wall wash and the
surface pools from `StrobeSurfaceProjection`) is an additive white quad. On an unlit wall that adds
grey to black and never shows the wall. `StrobeRoomFlash` is the part that shows the room: for the
frames a strobe near the camera is lit, it lifts the dark end of the game's **lightmap** (the 16x16
texture every block, entity and held item is multiplied by, indexed by sky and block light) towards
the strobe's colour, so everything in view is drawn in its own texture, brighter.

- **Why not vanilla's lightning.** `EntityRenderer.updateLightmap` lifts only the sky column for
  `lastLightningBolt`, so it does nothing under a roof, and it recomputes once a tick, too coarse
  for a 75 ms flash.
- **Per frame, and self-restoring.** `EntityViewRenderEvent.FogColors` fires at the start of each
  world pass, after `updateLightmap` and before anything is drawn. There the class rewrites
  `lightmapColors`, uploads `lightmapTexture`, and sets `lightmapUpdateNeeded` so vanilla recomputes
  the texture on the next frame. That flag doubles as the guard against lifting twice in one frame
  (a second world pass): set means vanilla has not recomputed since. The three private fields are
  reached through `ObfuscationReflectionHelper` by SRG name (`field_78504_Q`, `field_78513_d`,
  `field_78536_aa`); if they cannot be found or written, it logs once and the feature is off.
- **One texture for the whole screen**, so the lift is made local through the camera. Every two
  ticks `measure` takes the 12 nearest flashing positions within 24 blocks of the camera and gives
  each a reach: inverse-square falloff (half at 9 blocks, faded to nothing at 24) times line of
  sight. The line of sight is its own block walk, not a collision ray, because glass has to let
  the flash through: a full opaque cube stops it; a shaped block of an opaque material stops it
  where the line crosses its shape (`collisionRayTrace`), which is a closed door, a partition or a
  slab; a block of a translucent material or drawn in the translucent layer (CSM's glazed doors
  are iron) never does. A strobe whose lens is hidden but whose block in front is visible counts
  at 60%. The reaches are summed per colour channel in two sets, the strobes that flash and the
  red ones that glow.
- **Sky rows.** The texture's rows are sky light, the only thing it knows about where a surface
  is. The lift is full on rows up to 8 above the highest sky light at a contributing strobe and
  falls to a quarter over the next 6, so a strobe in a windowless room (sky 0) leaves the street
  seen through a doorway at a quarter, and a room with windows still lights to the glass. What it
  cannot tell apart is two dark rooms: one seen from the other lifts with it.
- **The lift is proportional to what is missing** (`c += (1 - c) * lift`), so a texel that is
  already bright barely moves. That is the whole daylight rule: nothing has to detect a lit room.
- **Timing** is the renderer's own constants (75 ms full, 75 ms fade). Red slow-toggle strobes lift
  at 30% of the strength for their half second, with an 80 ms ramp at each end.
- **Settings.** `CsmPerformance.strobeRoomFlashStrength()`: `strobeRoomFlashStrength` percent (60)
  on `HIGH` and `CUSTOM`, nothing on `MEDIUM` and `LOW`, and off whenever `enableStrobeRoomFlash` or
  `enableStrobeEffect` is false. It is a far larger change on screen than a flashing lens, hence a
  switch of its own.
- **Shader packs and OptiFine: not verified.** A shader pack that does its own lighting should
  ignore the lightmap texture and leave the flash as it was before, and OptiFine patches
  `updateLightmap` for its custom lightmaps; neither has been run. Nothing depends on the lift
  having taken effect, and the reflection failing turns the feature off rather than throwing.
- **Looking at it.** `/csm renderpass skip strobeRoomFlashHold` holds the lift at its peak while a
  strobe is flashing nearby (a 75 ms flash is hard to photograph); `skip strobeRoomFlash` turns the
  lift off for an A/B.

**Appliances whose chunks load mid-alarm.** The panel's appliance cache skips a device whose chunk
is not loaded, and a player is sent a channel's positions once, when they first come into range.
So a strobe in a chunk that loaded after the alarm started never flashed (#259). The panel now
counts its linked devices in loaded chunks every tick and rebuilds the cache when the count
changes, and a channel whose list changed goes out to the players already on it as an update
packet (`FireAlarmSoundPacket.update`): the client replaces the channel's strobe positions and the
playing sound's positions without restarting the sound.

**A packet carries 4,096 positions** (`FireAlarmSoundPacket.MAX_POSITIONS`). A longer channel sends
each player the ones nearest them, and sends them afresh every few seconds as they move.

**A sound engine reload** (a resource pack change, F3+T) ends every sound and tells nobody.
`CsmSoundLoops` (Core) looks at the channels once a second and starts again any that has gone
silent; the ambient speakers in Technology use it too.

## How Sound Playback Works (Detailed Flow)

### Alarm Activation
1. Redstone signal reaches `BlockFireAlarmControlPanel.neighborChanged()`
2. Sets `alarm = true` on `TileEntityFireAlarmControlPanel`
3. Announces it in chat: "The fire alarm at [x,y,z] has been activated!" (`announce`). The
   `fireAlarms.alarmAnnouncements` setting says who is told (`FireAlarmAnnouncements`: everyone, the
   players within 128 blocks, or nobody), and one panel announces at most once in 30 seconds

**What cancels SILENCE.** A report that is new (`activateAlarmFrom`): a device that had not reported
in this alarm (`aRp`), a zone not yet in alarm, or a station pulled again. A detector reports on
every look while it still sees the fire, and that leaves the panel silenced.

**A report during a drill** ends the drill: the alarm is real from then on, with that device as its
origin, unacknowledged, and announced again.

### Per-Tick Processing (every 20 ticks)

The sorting and the sounding are shared by the panel and the NAC booster, so a booster sounds its
appliances exactly as a panel does:

1. **Sort the appliances** (`FireAlarmApplianceSort.of`, cached and rebuilt when the zones in
   alarm or the loaded count change, or every `CACHE_REFRESH_TICKS`): voice evac speakers apart,
   horns grouped by `getSoundResourceName()`, strobes with no sound of their own, every strobe,
   every speaker. An appliance in a zone not in alarm is left out.
2. **Sound them** (`FireAlarmNacChannels.soundAlarm`, one instance per panel or booster): the
   voice evac channel with the selected message, a channel per horn sound, the strobe-only
   channel; silenced, only the strobes. A channel that ran last tick and not this one is stopped.
   The storm warning is `soundStorm` on the speakers.

### Player Range Management (`FireAlarmNacChannels.manage`)
- For each online player, checks (`hears`) that they are in the source's dimension and within
  hearing range of a position in the channel's list.
- **Player enters range**: Sends `FireAlarmSoundPacket.start(channel, sound, range, positions)`
- **Player leaves range**: Sends `FireAlarmSoundPacket.stop(channel)`
- **Positions change** (an appliance added mid-alarm): sends an update to those already hearing
- **Player disconnects**: Cleaned up on the next pass

### Alarm Deactivation
1. Player presses RESET on the panel GUI (or uses the config tool in RESET_PANEL mode)
2. Sets `alarm = false`, clearing audible silence, acknowledgement and the drill flag
3. `FireAlarmNacChannels.stopAll` sends a stop for each channel it runs to the players hearing it
   (never the stop-all packet; see "Channels are per panel on the wire")
4. Releases the panel's chunk ticket, unless the storm warning still runs
5. Announces the reset, if the alarm was announced

A NAC booster sees the reset within a second, when its panel leaves `FireAlarmPanelRegistry`, and
stops its own channels.

## Keeping a sounding panel loaded (`FireAlarmChunkKeeper`)

While a panel sounds (fire alarm, silenced or not, or the storm warning:
`TileEntityFireAlarmControlPanel.wantsChunkLoaded`), it holds a Forge chunk ticket
(`ForgeChunkManager`, `Type.NORMAL`, one chunk) on its own chunk, so it goes on ticking and sending
the alarm with no player near it.

- **Ownership.** One ticket per panel, owned by the Life Safety mod (`CsmLifeSafety.instance`),
  its panel's position in the ticket's mod data (`panel`, a long). `FireAlarmChunkKeeper` keeps a
  book of them by dimension and position, so a panel never holds two.
- **Taken** when the panel goes into alarm or the storm warning (`applyAlarmState`,
  `setAlarmStormState`, and on load in `registerActiveAlarms`), and re-asserted each tick while it
  wants it.
- **Released** when it no longer sounds (reset, storm ended), when the panel is broken
  (`invalidate`), and by a sweep every 100 ticks that drops a ticket whose panel is gone, replaced
  or quiet. Chunk unload does not release it: a forced chunk unloads only with its world, and
  Forge saves the tickets then.
- **After a restart** Forge hands back the saved tickets (`Callback`, an `OrderedLoadingCallback`
  registered in `CsmLifeSafety.preInit`). The ordered step keeps one per panel position and no
  more than the mod's limit; the plain step re-forces and books them without reading the world,
  which is still loading. A panel still latched in alarm loads with its chunk and carries on; the
  sweep releases any ticket whose panel no longer wants it.
- **Limits.** Forge's per-mod ticket limit (`config/forgeChunkLoading.cfg`, 200 by default) caps
  how many panels sound unattended at once. Past it `requestTicket` returns null: the panel sounds
  as before, only while a player is near, `hold` stops asking for a minute in that dimension, and
  the refusal is logged once per dimension.
- **Off switch:** `fireAlarms.keepAlarmingPanelsLoaded=false`.
- **Letting chunks go.** In 1.12 a chunk loaded on demand (`World.getTileEntity` on an unloaded
  position) or let go by a ticket is unloaded only once a player has watched it and walked away;
  otherwise it stays loaded until the server stops. So everything here that loads a far chunk (a
  device waking its panel, a released ticket, the area linker's box, `/csmfirealarm` and the
  linker reaching a far panel) hands it to `FireAlarmChunkKeeper.releaseLater`, which at the end
  of the tick queues it for unload unless a player is watching it or a ticket holds it (a woken
  panel that went into alarm has taken its ticket in the same tick).

A held chunk keeps the panel and whatever else is in that one chunk ticking; nothing else is
loaded. The appliances need not be: the panel reads their positions from its own list, and a
client draws a strobe it has been sent whether or not the server has the chunk loaded.

## Waking the panel

A device that reports an alarm (a pull, a detection, a residential alarm tripping,
`/csmfirealarm trigger`) calls `AbstractBlockFireAlarmActivator.activateLinkedPanel`. On the
server that now loads the panel's chunk if it is not loaded (`World.getTileEntity`, synchronous,
one chunk, and only a chunk that has been generated), puts the panel in alarm, and the panel then
keeps itself loaded. Before, a pull station more than the view distance from every player said
"lost connection" and nothing sounded. Every caller is an alarm, never a routine look: the
detectors' 25-second scans read the world near the detector and call it only when they detect.
A device that is not linked, or whose panel position holds no panel, still fails with the "lost
connection" message.

## NAC booster power supplies (`fire_alarm_nac_booster`)

A NAC booster (the Simplex 4009 NAC extender, the Edwards BPS) is a red wall cabinet that sounds a
far part of a building for its panel. In the game its point is where the sound is sent from: the
booster's tile entity sends its appliances' sounds to the players near it, so a wing two hundred
blocks from the panel sounds from its own booster.

- **Classes.** `BlockFireAlarmNacBooster` (a `BlockFireProtectionProp` wall cabinet, written by
  `gen_fire_protection.py`), `TileEntityFireAlarmNacBooster` (ticks every 20 ticks), and
  `NacBoosterState`, the pure rule for what it does.
- **Following.** Each second the booster asks `FireAlarmPanelRegistry` whether its panel is in
  fire alarm or the storm warning. If the panel's tile entity is loaded (and a sounding panel is,
  by the keep-alive) it reads the zones in alarm, silence, the voice message and the glitch flag
  from it; both must agree, so a panel that has just been reset stops its boosters at once. If the
  panel cannot be read the booster sounds every zone with the first message.
- **Sounding.** The same `FireAlarmApplianceSort` and `FireAlarmNacChannels` as the panel, with
  the booster's own channel scope (`voiceevac@<booster pos>`), so a panel and its boosters never
  stop each other's sounds. Zones work as on the panel: each appliance on a booster has a zone.
- **Not loaded.** A booster with no player near it does nothing, and needs nothing: its
  appliances are heard only by players near them, and those players keep it loaded. Its channels
  are stopped when it unloads or is broken.
- **Trouble.** A booster with no panel, or whose panel position holds no panel, is in trouble
  (its status line says so). The panel keeps an index of its boosters (`nacB`), and a booster
  that is missing from its position is the panel's trouble, shown as `MISSING ... BOOSTER` on the
  screen, counted with the missing appliances on an annunciator, and pruned like any missing
  device.
- **Linking.** With the linker, click the panel, then the booster: it is linked to the panel and
  becomes the selection, and the appliances clicked next are linked to the booster. An appliance
  also on the panel's own list is taken off it, so it sounds once, from the booster.
  Sneak-click an appliance to take it off the booster; sneak-click the booster with its panel
  selected to unlink it from the panel, or with nothing (or another panel) selected to unlink its
  missing appliances. Initiating devices and followers always report to the panel.
  The area linker does the same with a box: click a booster (after its panel), then two corners.
  `/csmfirealarm link|unlink|status|prune` take a booster's position in place of a panel's.
  A box linked to a panel links any booster in it to the panel, and leaves alone an appliance
  already on one of that panel's boosters.
- **NBT.** `lp` the panel, `apps` the appliances (flat IntArray), `apZ` the zones other than 0.
- **Queries.** `CsmFireAlarmQuery.isFireAlarmActiveNear` counts a booster's appliances, measured
  from the booster; `getBoosterSounderPositions` lists them.

## Connecting Appliances to a Control Panel

Appliances are connected to a control panel by linking their BlockPos. The connection is stored
in the control panel's NBT as a flat IntArray of x, y, z triples (`appL`). The
`addLinkedAlarm(BlockPos)` method on the tile entity handles this. A panel takes 4,096 appliances
(`MAX_APPLIANCES`); more go on NAC boosters. One saved with more keeps them all.

Panels saved before 2026-12 hold the list as text (`apps`, lines of `"x y z"`), which is still read
and then saved as `appL`. A string tag cannot hold more than 65,535 bytes, so a very large panel
could not be saved, and its chunk with it. A panel saved by this version has no appliances in an
older one.

Connection is typically initiated by the appliance block classes (e.g., fire alarm pull
stations, activator blocks) which find a nearby control panel and call `addLinkedAlarm`.

Links are never pruned: a device that goes missing puts the panel in trouble and stays listed
until it is put back or unlinked (see "The panel's own buzzer and trouble").

**Unlinking** is a sneak-click with the linker. On a device, with a panel selected, it removes the
device from that panel -- from the appliance list, from the initiating-device index, and, for a
device that keeps its own link (pull stations, detectors, door holders, annunciators), from the
device's `lp` too (`TileEntityFireAlarmSensor.clearLinkedPanel`). On a panel it unlinks every
device of that panel's that is missing, since a device that is gone cannot be clicked.

**The selection** is kept on the linker's stack with its dimension (`SelectedPanelPos`,
`SelectedPanelDim`; without the second, it is taken to be in the dimension the linker is used in). A
selection in another dimension is refused with a message, and one whose chunk was never generated is
not looked up, since that would generate it (`ItemFireAlarmLinker.selectionProblem`). Sneaking and
right-clicking clears it only with no block in view.

### Linking a whole building at once

One aimed click a device does not scale: the City of Alto's office tower took 479 appliance
clicks, each needing the crosshair on a speaker plate an eighth of a block deep. Three ways
around it, all on `FireAlarmAreaLink`, which treats every device in a box exactly as a linker
click on it would:

- **The Fire Alarm Area Linker** (`ItemFireAlarmAreaLinker`, a silver key): click a panel, then
  two opposite corners of the building; sneak-click the second corner to unlink the box instead.
  It is its own item, not a mode of the linker, because linking is scripted (a client driven
  device by device) and a mode one stray click into the air could flip would turn the next device
  click into a corner. It extends `ItemFireAlarmLinker`, so every block that steps aside for a
  linker in hand steps aside for it.
- **`/csmfirealarm`** (permission level 2): `link|unlink <panel x y z> <x1 y1 z1> <x2 y2 z2> [zone]`
  (with a residential alarm's position in place of the panel's, it interconnects every smoke and
  CO alarm in the box with that alarm's home system),
  `status <panel x y z>` (counts, missing devices, how many are unloaded, the NAC boosters and
  the appliances on them) and
  `prune <panel x y z>` (unlinks the missing ones, as a sneak-click on the panel does).
  `alarm|drill|ack|silence|resound|reset <panel x y z>` (`alarm` takes an optional zone) call the same panel methods the
  config packet handler does (`setAlarmState`, `startDrill`, `acknowledge`, `setAudibleSilence`),
  and `trigger <device x y z>` calls the device's `activateLinkedPanel` with no player, so a
  system is tested by script without a player's hotbar (#330). `status` prints a `state:` line
  (status string, alarm, drill, acknowledged, silenced, trouble, origin) for a script to match.
- **`appsList`**: `/blockdata x y z {appsList:[I;x,y,z,x,y,z,...]}` on a panel adds every triple to
  the appliances when the panel reads it and is never written back. `/blockdata ... {apps:"x y z"}`
  still works, and replaces the whole list.

A box is capped at 128 x 128 x 128 blocks. It is read chunk section by chunk section, and a section
whose palette holds no fire alarm device is passed over (`forEachDevice`). The area linker also
rests for a second after each box, and leaves alone any device in a place its player may not build
(spawn protection, adventure mode); mods that protect land by other means are not asked. The
command changes any device. The chunks the box
covers are loaded first (`FireAlarmAreaLink.loadChunks`, synchronous, at most 9 x 9 chunks, and
only chunks that have been generated), so a building larger than the view distance links in one
pass. Cells in chunks never generated are skipped and counted, so the report still says when part
of a box was not reached.
An appliance linked to another panel is not taken off it, as with a click: appliances keep no
back-reference to find that panel by.

### Devices that follow a panel (door holders, annunciators)

The magnetic door holders and the remote annunciator (`IFireAlarmPanelFollower`, base
`AbstractBlockPanelFollower`) are neither appliances nor initiating devices: the panel has
nothing to send them, so they look. The linker stores the panel on the device's
`TileEntityFireAlarmSensor` (`lp`), as it does for a pull station, but adds it to none of the
panel's lists. Once a second the device asks `FireAlarmPanelRegistry` whether
its panel is in alarm (`isFireAlarmActive`, a membership test: the snapshot
`getActiveFireAlarmPanels` hands out is a copy, which other modules' followers, the fare gates
every 5 ticks through Core's `CsmFireAlarmLink`, made afresh each time during an alarm), and keeps the answer as its `alarm` block state, in metadata, so the model
and redstone read it without a tile entity lookup. A panel is in the registry only while its
chunk is loaded: it joins in `onLoad` and leaves in `onChunkUnload` and `invalidate`. A sounding
panel keeps its chunk loaded (see "Keeping a sounding panel loaded"), so a follower far from it
still sees the alarm; with the keep-alive switched off or refused, a follower whose panel has
unloaded sees no alarm. An unlinked device follows any fire alarm sounding near it
(`CsmFireAlarmQuery.isFireAlarmActiveNear`).

**A door holder holds the door with redstone.** It gives weak power on every side until its
panel alarms, and every door in the game is held open by power, so it needs to know nothing
about doors and works with CSM's and vanilla's alike. That keeps the Building Materials doors
out of this module's code (a module may only reference Core).

**The looks run from one world tick, not from scheduled block updates** (`FireAlarmDeviceSampler`,
#308). Detectors (every 25 seconds, for fire) and panel followers (every second) join their
world's roster when their `TileEntityFireAlarmSensor` loads -- placed, pasted or with its chunk --
and leave when it is invalidated or unloaded; nothing is saved. Each roster is split into one
bucket per tick of its period, a device's bucket picked from its position, so the looks spread
over the period. Pull stations look at nothing and are not on it.

They used to reschedule their own block update after every look, which kept one entry per device
in `WorldServer`'s pending-tick set for as long as it existed. Vanilla walks that whole set once
for every chunk it saves (`getPendingBlockUpdates`), so every autosave, `/save-all` and backup cost
(chunks saved) x (devices), and a server that added 2,500 alarm devices in a day stalled in it. An
update still pending from an older save runs once and is not renewed; a follower's random tick is
kept as one more look. A device put down by something that skips `onBlockAdded` (a WorldEdit
paste, a schematic) still looks, since joining is the tile entity's (#261).

### The remote annunciator ("CSM 5860", #403)

`BlockRemoteAnnunciator` (`remote_annunciator`) is modelled on a Silent Knight 5860: a grey keypad
box 12 x 10 px on the wall and 2 deep (the real unit's 9.1 x 7.4 x 1.5 in at the home keypad's
1.38 px an inch), with a backlit 4-line, 20-character LCD as on the real unit, five LEDs (AC POWER green, ALARM red, SUPERVISORY,
TROUBLE and SILENCED yellow), the ACK, SILENCE, RESET and DRILL keys, two arrow keys and a number
pad. `gen_fire_protection.py` draws the face (`annunciator_face`, 128 px so the legends read) and
writes a plain facing blockstate (`alarm` is still a property, for the follower base class, but
picks nothing); the function and arrow keys are raised elements.

**What it knows of the panel** is an `AnnunciatorStatus`, read from the panel by `followPanel`
once a second and kept on the annunciator's tile entity (`ann` on `TileEntityFireAlarmSensor`):
link state, the panel's title and position, alarm / acknowledged / silenced / drill / CO,
supervisory (the storm warning, as the panel's own SUPERVISORY lamp), the latched trouble, the
zones in alarm and the first alarm (position, device, zone), the appliance and initiating counts,
and the missing devices (the first 16 of each kind and the totals). It is synced only when it
changes (`setAnnunciatorStatus`). While the panel's chunk is not loaded the last status is kept,
with the alarm taken from `FireAlarmPanelRegistry`; a panel gone from its position is a
communication fault (TROUBLE flashing). Unlinked, it follows any alarm sounding near it as before,
with the LCD saying so and the power LED dark.

The status is kept on the sensor class, not on `TileEntityRemoteAnnunciator`, because an
annunciator placed before #403 is still loaded on the server with the plain sensor its save names;
the client always builds `TileEntityRemoteAnnunciator` from the block, and that class exists so the
face renderer is bound to annunciators alone, not to every pull station and detector. Its
`getBakedModelKey` is constant: a status sync never rebuilds the chunk section.

**LEDs and LCD** (`AnnunciatorStatus`, one place for the face and the GUI): ALARM flashes until the
alarm is acknowledged, then holds steady; TROUBLE flashes for an unacknowledged trouble (or a
communication fault) and holds steady while a device is still missing or nothing is linked; AC
POWER is steady while linked. The LCD shows SYSTEM NORMAL with the panel's model and the time of
day, or the top event: alarms first, then supervisories, then troubles, then the status lines
(signals silenced, acknowledged), with `1/N` at the right of the first line when there are more.
`events()` builds that list; device names are resolved on the client. Each event is a few fields
(a heading such as FIRE ALARM or TROUBLE, then the detail: for the first alarm its zone and
coordinates, the device's name, the zones in alarm), each starting a new line and wrapped at
word boundaries into 4 lines of 20 by `layout()`; a word longer than a line (coordinates) breaks
after a comma, and only a message longer than the whole display loses its last line. The first
line is kept short enough for the corner text: the `1/N` counter, or SYSTEM NORMAL's clock.
`TileEntityRemoteAnnunciatorRenderer` draws the backlight, the lit LEDs (flashing at 1 Hz from
world time) and the four lines in immediate mode,
within 32 blocks; the text is rebuilt only when the status or the clock minute changes. Nothing
is cached in a display list.

**The GUI** (`RemoteAnnunciatorGui`, GUI id 52) is the keypad: the LCD (the same four lines,
in fixed character cells half as large again as the screen's text), the LEDs, the event list in
the panel screen's amber-on-black (click a row, the arrow keys, or 2 / 8 on the pad to step the
LCD; a digit picks an event, * the first, # closes), and the keys. ACK, SILENCE (RESOUND while
silenced), RESET and DRILL send an `AnnunciatorKeyPacket` naming the **annunciator**; the server
checks reach to the annunciator, that it is one, finds the panel through its link (which must
already be loaded), accepts only those five actions, and runs
`FireAlarmPanelConfigPacketHandler.apply` -- the same code the panel's own keys run -- then looks
again so the status comes straight back. The keys are enabled as the panel's are, and not at all
without a panel. The old chat read-out is gone. A linker or config tool in hand steps aside, so
the linker links it with a plain click.

### Weatherproof ceiling appliances

An open parking deck or a loading dock canopy is open to the weather, so its appliances are
weatherproof models, and over the stall rows they hang from the ceiling (#257). Six blocks: the
System Sensor L-Series ceiling horn strobe and L-Series LED ceiling speaker strobe, red and white,
on their round SBBCRL / SBBCWL surface boxes, and the Wheelock ASWP ceiling horn strobe, red and
white, on its square WPBB box. Each behaves exactly as its indoor sibling (the same factory class
and sound; the ASWP subclasses the AS, sound toggle included); only the model differs.

The face of a weatherproof unit is the same moulding as the indoor one, so each wears its
sibling's photograph: an outdoor L-Series device's face is the indoor face with a moulded WP mark
added by `gen_firealarm_obj.py`, which also writes the L-Series models (the device stood off the
ceiling on its box, the box on a `#box` material of its own) and the back box textures in each
housing's colour with the black gasket band. The box is drawn 2.5 in deep where the data sheet's
whole unit is 4.66 in, so it does not read as a can at this scale. The ASWP model
(`wheelock_aswp_ceiling_hornstrobe_*.json`) is the AS model's two elements moved forward and
centred, with the box and gasket added as two elements on the same back box texture. Seen from
below, a ceiling unit's WP reads upright from one side and turned from the other, as the real one
does.

### New detectors

`BlockFireAlarmDetectorFactory` builds detectors that differ only in name and box: the
photoelectric smoke detector, the duct detector and the beam detector. They scan exactly as the
heat detector does and only report. The water motor gong in the Fire Protection tab is an
ordinary sounder (`BlockFireAlarmSounderFactory` with its own `water_motor_gong` sound, a dome
struck about three times a second, synthesised by `gen_life_safety_sounds.py`), so it links to a
panel with the linker and rings with the panel's horns; a real one rings on sprinkler water flow,
which the mod does not model separately.

## Residential Smoke and CO Alarms (#335)

`BlockResidentialAlarm` is a detector (`AbstractBlockFireAlarmDetector`, so a
`TileEntityFireAlarmSensor` and a place on `FireAlarmDeviceSampler`'s 25 s roster) that also
sounds. Three existing blocks became one **in place**, same registry ids:

| Block | Kind | Sounds |
|---|---|---|
| `kiddesmoke` (Kidde Smoke Alarm) | smoke | temporal-three |
| `adt_co_detector` (ADT Carbon Monoxide Detector) | carbon monoxide | temporal-four |
| `nestprotect` (Nest Protect 2nd Generation) | combination | temporal-three (smoke outranks CO); keeps its light value 1 |

They were decorative `BlockRotatableNSEWUDFactory` blocks on the same `AbstractBlockRotatableNSEWUD`
base, so the metadata (the facing) and the blockstates are unchanged. A placed one has no tile
entity and gets none until a linker touches it (the right-click handler looks with `CHECK`, not
`world.getTileEntity`, so it does not make one either); an unlinked alarm, even with a tile entity,
skips its scan and ignores a right-click. Every alarm already in a world therefore does exactly
what it did -- nothing -- until a player links it.

**Facing: `DOWN` is the ceiling, as for every other device (2026-12).** Every fire alarm device has its back plate at the block's south face and its face pointing north. So facing `DOWN` (meta 0) mounts it on the ceiling, and a horizontal facing (meta 2-5) mounts it on the wall behind it. `kiddesmoke` and `nestprotect` used to be drawn as a plate already lying on the ceiling, which made their ceiling mount a horizontal facing and stood them up on a wall at meta 0. Their models now follow the convention.

`ResidentialAlarmFacingFix` turns the alarms placed before the change, once per chunk, so each keeps the look it had:
- horizontal becomes `DOWN`
- `DOWN` becomes `SOUTH`
- `UP` becomes `NORTH`

A chunk saved since carries the `csmResidentialAlarmFacing` key in its NBT and is never converted twice. A schematic copied from an older world pastes with the old metadata.

`gentex_smoke_alarm` stays a plain reporting detector: it was already one, and existing ones linked
to commercial panels would otherwise start sounding with them.

Smoke and CO do not exist in the game, so both kinds look for fire as every detector does (a fire
is a source of both). Neither sends the server-wide "A fire has been detected" chat line.

### Systems: a panel, a group of alarms, or nothing

`ResidentialInterconnect` resolves each alarm's system from its sensor tile entity:

1. **Linked to a panel** (`lp`): the home keypad, or any panel. The alarm is an ordinary initiating
   device: it reports (with its zone and, for a CO alarm, `reportsCarbonMonoxide`), and the panel
   sounds it. `rebuildApplianceCache` collects the panel's indexed residential alarms whose zone is
   in alarm, and once a second `manageResidentialAlarms` hands them to `ResidentialInterconnect
   .setPanel` with temporal-three, or temporal-four when every report in the alarm was CO
   (`aCo`; any smoke report, a drill or an external alarm makes it a fire alarm). SILENCE and RESET
   stop them with the horns. The display says `*** CO ALARM ***` for a CO-only alarm. An alarm
   whose panel cannot be reached sounds on its own, as a real alarm sounds where it detects.
2. **An interconnect group** (`ig` on the sensor, no panel): the hard-wired interconnect of a home
   with no panel. The group's key is the position of the alarm it was started from; it is only a
   key, never looked up, so breaking that alarm leaves the others joined. Members join an in-memory
   map as their tile entities load and leave as they unload.
3. **Neither**: does nothing.

Why groups rather than a hidden implicit panel: a panel would need a tile entity that ticks, a
place in the world and NBT for every home, and the Alto homes have none. A group is two ints on
each alarm and a map rebuilt from loaded tile entities, so it has nothing to keep consistent.

### Sounding

The sound is positional `world.playSound` at each alarm (volume 1, about 16 blocks), not the
panel's `MovingSound` channels: a house is small, and each alarm should be heard from where it is.
`ResidentialInterconnect.Events` (a world tick) plays one cycle at every member of a sounding group
whenever `(now - start) % period == 0`, so every alarm in a house beeps together. The OGG holds
the beeps only; the period is code: 80 ticks for temporal-three (3 x 0.5 s on, 0.5 s off, 1.5 s
pause = 4 s), 114 for temporal-four (4 x 0.1 s on, 0.1 s off, 5 s pause = 5.7 s).

A group sounds while a member keeps detecting: each detection holds it up for
`CLEAR_TICKS` (600, one and a half detector periods), so it falls quiet within about half a minute of
the fire going out. Nothing latches: residential alarms are self-restoring. A smoke trip outranks a
CO trip and restarts the beat in temporal-three. An alarm on two systems at once plays once, the
stronger signal. Nothing here is saved: a fire still burning trips its alarms again within one look.

**The test button** is a right-click (empty hand or anything but a linker or config tool) on an
alarm in a group: quiet, it sounds the group for two cycles; sounding, it hushes the group for ten
minutes (`HUSH_TICKS`), during which detections are ignored. On a panel-linked alarm it says which
panel and zone it reports to; test that home with DRILL.

### Building a home system

- **No panel:** with no panel selected, linker-click one alarm (it becomes the selection), then
  each other alarm in the house. Each joins the first alarm's group (created on the second click).
  Sneak-click an alarm to take it off its group. The area linker does a whole house: with nothing
  selected click one alarm, then two corners (sneak-click the second corner to disconnect instead);
  so does `/csmfirealarm link <alarm x y z> <corner> <corner>`.
- **With a keypad:** select the keypad with the linker and click the alarms, horns and strobes as on
  any panel; the linker's zone applies. Clicking an alarm with an alarm that already reports to a
  panel selected links the new one to the same panel, in the selected alarm's zone. Linking an
  alarm to a panel takes it off any group; joining a group unlinks it from its panel.
- `/csmfirealarm trigger <alarm>` trips a group alarm's group, or a panel alarm's panel.

The sounds (`residential_alarm_t3`, `residential_alarm_t4`, the three keypad sounds) are
synthesised by `gen_life_safety_sounds.py` (a ~3.1 kHz piezo for the alarms, 2.9 kHz for the
keypad). The older `smokealarm`, `codetector` and `nest_test` events, from the initial import
and of unknown origin, were never used and have been deleted with their recordings.

## Sound Selection Patterns

### Block Meta (max 2 options)
Most blocks with selectable sounds use a `PropertyInteger SOUND` in block state, encoded in
the 4-bit meta alongside `FACING`. With NSEWUD using 6 values, only 2 sound values fit
(`floor(15/6) + 1 = 2`).

**Pattern:**
```java
public static final PropertyInteger SOUND = PropertyInteger.create("sound", 0, 1);
public static final String[] SOUND_NAMES = {"Option A", "Option B"};

@Override
public String getSoundResourceName(IBlockState blockState) {
    if (blockState.getValue(SOUND) == 0) {
        return "csm:sound_a";
    } else {
        return "csm:sound_b";
    }
}
```

Requires: `getStateFromMeta`, `getMetaFromState`, `createBlockState` overrides, blockstate
JSON with `sound=0` and `sound=1` variants, and `onBlockActivated` with sneak-click cycling.

### Tile Entity (unlimited options)
Blocks needing >2 sounds use `TileEntityFireAlarmSoundIndex`. The control panel checks for
this via `instanceof` in its tick loop.

**Pattern:**
```java
public class BlockExample extends AbstractBlockFireAlarmSounder
    implements ICsmTileEntityProvider {

    private static final String[] SOUND_RESOURCE_NAMES = {...};

    // Fallback for non-world-aware callers
    @Override
    public String getSoundResourceName(IBlockState blockState) {
        return SOUND_RESOURCE_NAMES[0];
    }

    // World-aware version used by the control panel
    public String getSoundResourceName(World world, BlockPos pos, IBlockState blockState) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityFireAlarmSoundIndex) {
            int idx = ((TileEntityFireAlarmSoundIndex) te).getSoundIndex();
            if (idx >= 0 && idx < SOUND_RESOURCE_NAMES.length) {
                return SOUND_RESOURCE_NAMES[idx];
            }
        }
        return SOUND_RESOURCE_NAMES[0];
    }
}
```

**Important:** The control panel's `onTick()` must be updated with an `instanceof` check for
each block class that uses this pattern. Currently only `BlockFireAlarmGentexCommander3Red`
and `BlockFireAlarmGentexCommander3White` use it.

## Sound File Standards

### Code 3 Horns
All Code 3 (Temporal 3) horn sounds follow these targets for consistency:
- **Total length:** ~4.024 seconds (one full T3 cycle: 3 bursts + trailing silence)
- **Burst alignment:** Onsets at ~0.040s, ~1.020s, ~2.000s
- **Burst duration:** ~0.5s each (varies by device character)
- **Volume:** ~9,900 burst RMS
- **Format:** OGG Vorbis, `"stream": false` in sounds.json

### Voice Evac
- **Volume:** ~4,500 RMS (normalized across all voice evac files)
- **Format:** OGG Vorbis, `"stream": false`

### Non-Code-3 Sounds
March time, Code 4-4, chime, continuous, and California Code sounds have varying lengths
appropriate to their patterns. Volume is normalized to ~9,900 burst RMS to match horn levels.

### Volume Normalization Reference

RMS values are on the 16-bit PCM scale (0–32,768). Use `ffmpeg -af volumedetect` to measure
mean volume in dB, then convert: `RMS = 10^(mean_dB / 20) * 32768`.

**Horn target:** ~9,900 RMS (~-10.4 dB mean). **Voice evac target:** ~4,500 RMS (~-17.2 dB mean).

To adjust a file, calculate the needed dB change: `dB = 20 * log10(target_RMS / current_RMS)`,
then apply with ffmpeg:
```bash
ffmpeg -i input.ogg -af "volume=<dB>dB" -c:a libvorbis -q:a 6 output.ogg
```

**Normalized voice evac files (reference measurements):**

| File | RMS | dB Change |
|---|---|---|
| `simplex_voice_evac_new.ogg` | 4,410 | (baseline) |
| `simplex_voice_evac_old.ogg` | 4,499 | -6.0 dB |
| `simplex_voice_evac_old_alt.ogg` | 4,503 | -5.0 dB |
| `mills_firealarm.ogg` | 4,488 | +5.2 dB |
| `lms_voice_evac.ogg` | 4,453 | +3.0 dB |
| `notifier_voice_evac.ogg` | 4,418 | -0.6 dB |
| `notifier_voice_evac_alt.ogg` | 4,533 | +0.4 dB |
| `notifier_voice_evac_alt2.ogg` | 4,539 | (skip) |
| `notifier_ucla_voice_evac.ogg` | 4,523 | (skip) |
| `awful_notifier_ve.ogg` | 4,468 | (skip) |
| `mclalifesafetyve.ogg` | 4,524 | +1.0 dB |
| `firecom8500.ogg` | 4,494 | -1.9 dB |
| `notifier_tornado_voice_evac.ogg` | 4,481 | -0.4 dB |

### Adding a New Sound File
1. Add `.ogg` file to `modules/lifesafety/src/main/resources/assets/csm/sounds/`
2. Add entry to that module's `assets/csm/sounds.json` with matching key
3. Add enum entry to `LifeSafetySounds.java`, which hands it to Core's `CsmSoundRegistry`
4. Normalize volume to target RMS (see above)
5. For voice evac: add to `SOUND_RESOURCE_NAMES` and `SOUND_NAMES` arrays in
   `TileEntityFireAlarmControlPanel.java` (arrays must stay index-aligned)

See `README.md` "Adding a Sound" section for full details with code examples.

## Complete Horn Sound Inventory

### Code 3 Pattern (Temporal 3)
| Sound ID | File | Used By |
|---|---|---|
| `csm:stahorn` | `simplex_truealart_horn.ogg` | TrueAlert horns/strobes, TrueAlert LED, 4903 (alt) |
| `csm:spectralert` | `spectalert.ogg` | System Sensor Advance + L-Series, incl. L-Series LED (16 blocks) |
| `csm:spectralert_classic` | `spectralert_classic_code3.ogg` | System Sensor SpectrAlert Classic horn strobes |
| `csm:spectralert_lf` | `spectralert_lf_code3.ogg` | System Sensor SpectrAlert Advance LF low frequency sounders |
| `csm:est_integrity` | `est_integrity.ogg` | EST Integrity horn strobes |
| `csm:wheelockas` | `wheelockas.ogg` | Wheelock AS/Exceeder/MT (alt) |
| `csm:mt_code3` | `mt_code3_bldng_m_lbcc.ogg` | Wheelock MT (default) |
| `csm:gentex_gos_code3` | `gentex_gos_code3.ogg` | Gentex Commander 3 (default) |
| `csm:gentex_gos_code3_chime` | `gentex_gos_code3_chime.ogg` | Gentex Commander 3 (alt) |
| `csm:est_genesis` | `est_genesis.ogg` | EST Genesis |
| `csm:kac_code3` | `kac_sounder_code3.ogg` | KAC Sounder (alt) |

### March Time Pattern
| Sound ID | File | Used By |
|---|---|---|
| `csm:marchtime_as` | `marchtime_as.ogg` | Wheelock AS/Exceeder (alt) |
| `csm:sae_marchtime` | `sae_marchtime.ogg` | Space Age AV32 |
| `csm:simplex_4051_marchtime` | `simplex_4051_marchtime.ogg` | Wheelock ET80, Simplex 4050/4051 (alt) |

### Code 4-4 Pattern
| Sound ID | File | Used By |
|---|---|---|
| `csm:edwards_adaptahorn_code44` | `edwards_adaptahorn_code44.ogg` | EST Adaptahorn |
| `csm:4030code44` | `simplex4030_code44.ogg` | Simplex 4903 (default) |

### Continuous / Other
| Sound ID | File | Pattern | Used By |
|---|---|---|---|
| `csm:kac_continuous` | `kac_sounder_calcode_continuous.ogg` | Continuous tone | KAC Sounder (default) |
| `csm:et70_chime` | `et70_chime.ogg` | Repeating chime | Wheelock E70 |
| `csm:7002t_medspeed` | `wheelock_7002t_medspeed.ogg` | Continuous | Wheelock 7002T (default) |
| `csm:7002t_slowspeed` | `wheelock_7002t_slowspeed.ogg` | Continuous | Wheelock 7002T (alt) |
| `csm:2910calcode` | `simplex2901_calcode.ogg` | California Code | Simplex 2901, 4050, 4051 (default) |
| `csm:gentex_gos_whoop` | `gentex_gos_whoop.ogg` | Whoop | Gentex Commander 3 (alt) |
| `csm:gentex_gos_continuous_chime` | `gentex_gos_continuous_chime.ogg` | Continuous chime | Gentex Commander 3 (alt) |

### Voice Evac (Selectable on Control Panel)
| Sound ID | File |
|---|---|
| `csm:svenew` | `simplex_voice_evac_new.ogg` |
| `csm:sveold` | `simplex_voice_evac_old.ogg` |
| `csm:simplex_voice_evac_old_alt` | `simplex_voice_evac_old_alt.ogg` |
| `csm:mills_firealarm` | `mills_firealarm.ogg` |
| `csm:lms_voice_evac` | `lms_voice_evac.ogg` |
| `csm:notifier_voice_evac` | `notifier_voice_evac.ogg` |
| `csm:notifier_voice_evac_alt` | `notifier_voice_evac_alt.ogg` |
| `csm:notifier_voice_evac_alt2` | `notifier_voice_evac_alt2.ogg` |
| `csm:notifier_ucla_voice_evac` | `notifier_ucla_voice_evac.ogg` |
| `csm:awful_notifier_ve` | `awful_notifier_ve.ogg` |
| `csm:mclalsve` | `mclalifesafetyve.ogg` |
| `csm:firecom8500` | `firecom8500.ogg` |

### Storm
| `csm:notifier_tornado_voice_evac` | `notifier_tornado_voice_evac.ogg` |

## Temporal Pattern Reference

| Pattern | Pulses | ON | OFF | Pause | Standard |
|---|---|---|---|---|---|
| Code 3 (T3) | 3 | 0.5s | 0.5s | 1.5s | NFPA 72 fire evacuation |
| Code 4 (T4) | 4 | 0.1s | 0.1s | 5.0s | NFPA 72 carbon monoxide |
| March Time | Continuous | 0.25s | 0.25s | None | Pre-1996 general alarm |
| California Code | Varies | -- | -- | -- | Pre-1996 regional |
| Code 4-4 | 4+4 | 0.32s | 0.18s | 0.7s+long | Municipal box alarm |

## Known Issues / Future Work

- **Wheelock ET80** uses `csm:simplex_4051_marchtime` which is a sound mismatch. Needs a
  proper ET80 recording replacement.
- **Continuous tone sounds** (KAC, 7002T) loop seamlessly but haven't been exhaustively tested
  for click artifacts at loop boundaries.
- **`est_genesis_with_echo.ogg`** backup exists in the sounds directory. The production
  `est_genesis.ogg` has been noise-gated to remove reverb. Backup can be deleted once
  confirmed satisfactory.
