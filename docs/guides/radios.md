# Handheld Radios & Repeaters

The walkie-talkies in **CSM: Technology** are working two-way radios. You can talk with your own
microphone, send typed messages, key Morse code, reach across a city through repeaters, and,
with LDEncore installed, listen to FM stations.

## The radios

| Make | Channels | Range on its own | Uses repeaters | Extras |
|---|---|---|---|---|
| **Micarolla TalkMate EM-1000** | 22 consumer channels | 250 blocks | No | Privacy codes |
| **Bowfeng BF-5** | 12 memories, two of them weather (listen only) | 500 blocks | Yes | Privacy codes, scan, **any frequency**, **FM radio** |
| **Harrow Unison XG-100** | 10 city talkgroups (Dispatch, TAC 1-3, Fire, EMS, ...) | 1,000 blocks | Yes | Scan, unit ID, **any frequency**, **FM radio** |
| **Micarolla APEX 8000** (black or hi-vis) | The same 10 talkgroups | 1,000 blocks | Yes | Scan, unit ID |

A server can change each make's range (see [Settings](#settings)).

## Setting one up

**Right-click** with a radio in your hand to open it. The screen looks like the radio's own
display and buttons:

- **PWR** turns it on and off. A radio that is off neither talks nor listens.
- **CH + / CH −** change the channel (or, in VFO, step the frequency).
- **VOL + / VOL −** set how loud it plays (0 to 10).
- **SQL + / SQL −** set the squelch: the higher it is, the stronger a signal has to be before
  you hear it (0 to 9). Turn it up to cut out weak, crackly stations at the edge of range.
- **CODE + / CODE −** (TalkMate, BF-5) set the privacy code, 1 to 38: a radio with a code set only hears radios
  sending the same code. A radio with no code hears everyone on the channel.
- **SCAN** (BF-5, XG-100, APEX): listens on all of the radio's channels at once. The display
  says which one came in.
- **Unit ID** (XG-100, APEX): your call sign. It shows on the display of everyone who hears you.
- **MEM / VFO** (BF-5, XG-100): **MEM** steps through the radio's programmed channels. **VFO**
  lets you type any frequency in MHz into the **FREQ** box, or step it with CH +/-.

Radios of different makes talk to each other on the **same frequency**: the TalkMate's channel 1
is the BF-5's memory 1, and the XG-100 and APEX share every talkgroup. Two radios set to the same
typed frequency in VFO also talk to each other.

**Standing radios.** Sneak and right-click a surface to stand a radio on a desk or shelf. A
standing radio works like a carried one, and everyone within 16 blocks hears it. Right-click it to
open its screen; break it to pick it up again, settings and all.

## Talking

| Key (change it in Controls, under CSM: Radios) | What it does |
|---|---|
| Hold **V** | Push to talk: your microphone goes out on the radio |
| Press **B** | Type a message. Enter sends it; Tab switches between **text** and **Morse code** |
| Hold **N** | A Morse key: sends a tone while held. Your own display reads your keying back as letters |

- **Which radio talks:** the one in your hand, else your off hand, else the first radio in your
  hotbar that is on. **Every** radio you carry that is on listens, so you can monitor two channels
  with two radios.
- **The microphone** opens only while you hold the talk key. Your voice is levelled
  automatically, as a real radio's mic amplifier does, so a quiet headset is still heard clearly.
  A radio cuts you off after 60 seconds of talking, like a real one's time-out timer.
- **Hearing it:** your own radio plays in your ear. Other players hear a radio you carry, or one
  standing nearby, from up to 16 blocks away, from where it is.
- **Signal:** near the edge of range a voice gets hissy and drops out. If two people talk at once,
  you hear the stronger.
- **Messages** show on the radio panel at the right of the screen. With the
  [Text to Speech](technology.md#redstone-tts-module) module installed, your radio reads them out.
  A message sent as Morse code beeps out letter by letter on every radio that hears it, and the
  panel shows the letters as they arrive.
- **The XG-100 and APEX chirp** as you key up if a repeater, or a radio on your channel, is in
  range: the talk-permit tone. A **low tone** instead means nobody can hear you from there.

### Hearing yourself: the echo test

`/csm radio echo` (an operator command; `/csm radio echo on` or `off`) turns on an echo test for
you, like an amateur radio "parrot" repeater. Everything you transmit is played back to your own
radio a second after you let go, and your typed messages come back to you. It is the quickest way
to check your microphone with nobody else around.

On a radio that uses repeaters, the echo comes back **at the signal of the best repeater where you
stand**: clear near a tower, hissy at the edge of its range. Where no repeater reaches you, or the
signal is too weak for your squelch, you hear nothing and a message says why. The TalkMate, which
uses no repeaters, always echoes at full strength.

### Which microphone and speakers

The radios use your computer's **default** microphone and speakers (Windows' default recording and
playback devices), not anything picked in Minecraft. With the **LDIC** mod installed, choose the
radio's microphone and voice output on its **Sound Devices** page under **Music & Sounds**; a
change applies at once.

## Repeaters

On their own, radios only reach as far as their range. **Repeaters** carry the BF-5, XG-100 and
APEX across a whole city. The TalkMate never uses them.

**Every repeater in a dimension is linked.** If you are in range of one tower and your partner is
in range of another, anywhere in the world, you hear each other, even where the towers' own
chunks are not loaded. **Both ends** need a tower in range; when the two radios are close enough
to reach each other directly and that is the stronger path, they simply talk direct.

### The repeater blocks

Five telecom blocks from **CSM: Utilities** are repeaters:

| Block | Range |
|---|---|
| **Monopole Antenna Array** | 1,500 blocks, plus 12 for every block it stands above sea level (y 64), up to **4,000** |
| **Large Monopole Antenna Array** | 2,000 blocks, plus 15 per block above y 64, up to **5,000** |
| **Extra Large Monopole Antenna Array** | 2,500 blocks, plus 18 per block above y 64, up to **6,000** |
| **Small Cell Canister Antenna** | 500 blocks, plus 4 per block above y 64, up to **1,000** |
| **Small Cell Radio** | The same as the canister antenna |

Height counts, as it does for a real site: a monopole on a hill or on top of a tall building
covers far more than one at street level. A monopole or two on high ground covers a city's core;
small cells on street poles fill the gaps. The bigger arrays reach further at every height: at
y 144, for example, a standard array covers 2,460 blocks, a Large one 3,200 and an Extra Large one
3,940.

### Putting one on the air

1. **Place it.** A repeater comes on the air as soon as it is placed.
2. **Towers built before repeaters existed** are not on the air yet: **right-click one with an
   empty hand** and it comes on and tells you its range.
3. **Sneak and right-click one with empty hands** to switch it between on the air and **decor
   only**. The action bar says which: on the air with its range, or decor only, not a repeater.
   A decor-only block stays that way through restarts; right-clicking it without sneaking only
   reminds you it is decor only. (Clicking with an item in hand does neither, so you can still
   place blocks against the tower. Your off hand must be empty too for the sneak-click to
   reach the block.)
4. **Breaking** a repeater takes it off the air. A new one placed in its spot starts on the air.
5. **`/csm radio repeaters`** lists how many repeaters the dimension has and the five nearest you,
   with their range and how far away they are. Decor-only blocks are not counted.
6. **`/csm radio signal`** says which repeater you receive best where you stand, and how well. Add a
   position (`/csm radio signal 100 70 -200`) to check a place without going there.

A dimension holds up to 4,096 repeaters; past that, a tower says the list is full.

!!! tip "One working array per pole is enough"

    Real poles often carry two or three carriers' arrays, and a pole in your city can too. Only
    one of them needs to be a repeater: sneak-click the others to make them decor only. Every
    repeater in the dimension is linked anyway, so a second working array on the same pole adds
    nothing but another entry in `/csm radio repeaters`.

## FM radio (LDEncore)

With **LDEncore** installed, the **BF-5** and the **XG-100** also tune in to LDEncore's FM
stations.

1. Open the radio and press **VFO**.
2. Type the station's frequency in the **FREQ** box, for example `101.1`, and press Enter. FM runs
   from 87.9 to 107.9 MHz in 0.2 MHz steps, so a station is always on an odd tenth.
3. Or, anywhere on the FM band, **CH + / CH −** seek to the next station that actually reaches
   you, wrapping round the dial.

The display shows the station's call sign, what is playing and the signal. Out of reach it says
"No signal".

- A station is heard only within its **FM Broadcast Antenna's** range (64 blocks unless its owner
  set it otherwise). The station must be on the air: a Playout Workstation started with **Go**,
  with its antenna within 48 blocks of it. See LDEncore's own documentation for building a station.
- On FM a radio only receives: switch back to a channel to talk.
- A standing radio tuned to FM plays out loud for everyone nearby.
- LDEncore's audio follows Minecraft's **Master** and **Jukebox/Note Blocks** sliders: with either
  at zero, the display still shows the station but you hear nothing.

## Settings

`config/csm_technology.cfg`:

| Side | Setting | What it does |
|---|---|---|
| Server | `voice` | Let players talk with their microphones (default on). Off, radios still carry messages, Morse and FM |
| Server | `messages` | Let players send typed and Morse messages (default on) |
| Server | `maxTransmitSeconds` | The time-out timer: the longest one transmission may last (default 60) |
| Server | `range_<make>` | Each make's radio-to-radio range in blocks |
| Player | `microphone` | Use the microphone at all (default on). Off, the talk key does nothing and the mic is never opened |
| Player | `microphoneGain` | A fixed boost for the microphone, applied before the automatic level |
| Player | `microphoneAutomaticGain` | Level the microphone automatically (default on) |
| Player | `volume` | How loud the radios play, on top of each radio's volume and the game's Master and Voice/Speech sliders |
| Player | `speakMessages` | Read typed messages aloud with Text to Speech (default on) |
| Player | `showHud` | Show the radio panel on screen while a radio you carry is on (default on) |

## Troubleshooting

- **Nobody hears me.** Check the radio is on (PWR), that you are holding the radio you mean to
  talk on, and that the other radio is on the same channel and privacy code. Out of direct range,
  both of you need to be in range of a repeater (and on a make that uses repeaters).
- **"Radio microphone is turned off"** when you hold V: `microphone` is off in your
  `config/csm_technology.cfg`.
- **I hear myself very faintly in the echo test.** Check `microphoneAutomaticGain` is on, and the
  game's Master and Voice/Speech sliders. If your headset has several inputs, choose the right one
  with LDIC (see [Which microphone and speakers](#which-microphone-and-speakers)), or set it as the
  Windows default recording device.
- **The radio panel shows TX but nothing goes out:** the panel says "no microphone could be
  opened". Another program may hold the microphone exclusively, or Windows' microphone privacy
  setting is blocking desktop apps.
- **FM says "No signal".** You are outside the station's antenna range, or the station is not on
  the air.
