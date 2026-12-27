# Intercom, Paging & Music

The **Micaplex intercoms** in **CSM: Technology** turn the mod's ceiling and wall speakers into a
building's paging system. Speak into one with your own microphone, or type a page and have it read
out. Between pages, the speakers can play an FM station or a two-way radio channel.

| Block or item | What it is |
|---|---|
| **Micaplex Wall Paging Intercom** | A steel panel for a wall, with a hand microphone |
| **Micaplex Desk Paging Console** | A gooseneck microphone and keypad for a front desk |
| **Intercom Linker** | Connects speakers to an intercom |

The two intercoms do exactly the same things.

## Setting one up

1. Place an intercom, and any speakers you like: every speaker in the **Technology** tab works,
   and so do the clock/speaker panels.
2. **Right-click the intercom** with the **Intercom Linker**. You are now linking to **zone 1**.
   Right-click it again for zone 2, 3 or 4.
3. **Right-click each speaker** to link it to that zone. Right-click it again to unlink it, or
   click it while on another zone to move it there.
4. **Right-click the intercom** with anything else in your hand to open it.

One intercom takes up to **2,048 speakers**, each within **1,024 blocks** of it: enough for an
airport. A speaker belongs to one
intercom at a time. It can still be linked to a Redstone TTS Module or a bell controller as well.

To clear all of an intercom's links, sneak and right-click it with the linker.

### A large building

Clicking every speaker takes a while in a mall or an airport. An operator can link a whole box of
them at once:

```
/csm intercom link <x y z of the intercom> <zone 1-4> <one corner> <opposite corner>
```

One box covers up to 320 x 320 blocks. `/csm intercom status <x y z>` counts the speakers in each
zone, and how many are loaded or gone. See
[Commands](../getting-started/commands.md#csm-intercom).

The intercom does **not** have to be loaded, and neither do the other speakers. Music, radio and
pages play at any linked speaker somebody is near, however far away the intercom is. You can also
link speakers in a far wing without going back to it.

If you copy a building with its intercom and speakers, the copy's intercom drives the copy's own
speakers. (Turning the copy as you paste it loses the links; link them again.)

A speaker is heard up to **16 blocks** away, so put them about 16 blocks apart or closer for a room
with no quiet spots.

## Zones

A zone is a group of speakers you can page on its own: the lobby, a gate, the back rooms. Name
them on the **Zones & Music** tab. On the **Page** tab, press the zone keys to choose who hears you; a
green light shows each chosen zone. **All** chooses every zone, or none.

## Making a page

**By voice.** Hold the **Hold to Talk** button, or the radio talk key (**V**, unless you changed
it). The chime plays, the display changes to **ON AIR: speak now**, and you talk. Let go to finish. The microphone is
open only after the chime and while you hold the button. You don't hear yourself.

**Typed.** Type the page (up to 200 characters) and press **Read It Out** or Enter. Everyone under a
speaker hears it read in the voice you picked. The natural voices need **CSM: Text to Speech**;
without it, your computer's own narrator reads it.

- **Chime First** turns the chime before each page on or off.
- Each zone carries one page at a time. If one is already being paged, the display says so.
- A voice page is cut off after 60 seconds, like a radio transmission.

!!! tip "Testing by yourself"
    Type `/csm radio echo on`. After each voice page, the speakers play it back to you, so you can
    hear how you sound. It is the same switch as the radios' echo test.

## Music and radio between pages

On the **Zones & Music** tab, choose a zone and press **Plays** to step through:

- **Nothing**: the zone is for pages only.
- **FM Radio**: a broadcast station. Type its frequency, or use **<** and **>** to jump to the next
  station the intercom receives. This needs the **LDEncore** mod, and appears only if you have it.
- **Two-Way Radio Channel**: whatever is said on a radio channel. **<** and **>** step through the
  city talkgroups (Dispatch, TAC 1 and so on) and the 22 consumer channels, or type a frequency.
  Repeaters carry it, as they do for a [handheld radio](radios.md).

**Volume** sets how loud the zone's music or radio is. Pages always play at full volume.

**A page always comes first.** When one starts, the music in the zones being paged drops out. When
it ends, the music comes back at the point the station has reached, as if it had been playing all
along. Other zones carry on.

**A fire alarm's voice message comes before everything.** Wherever you can hear one (or a storm
warning), the intercom's music, radio channels and pages are silent, and the intercom's display says
so. They return when the message stops. Alarm horns without a voice message do not mute anything.
This needs **CSM: Life Safety**.

The station is received **at the intercom**, not at the speakers. An intercom upstairs with good
reception can play FM in a basement that has none.

!!! note "LDEncore versions"
    With an LDEncore release from before it had speaker support, FM still plays, but from the single
    nearest speaker and only where that speaker itself has reception. The station also takes a
    moment to reconnect after a page.

## Who may use it

Anyone can page, and anyone who may build there can change the settings, until you press **Open to Everyone** to change it to
**Locked**. A locked intercom works only for the person who placed it and for server operators.

## If something doesn't work

| What you see | What to do |
|---|---|
| *Use an Intercom Linker to add speakers* | No speakers are linked yet |
| *No speakers are linked in those zones* | You chose a zone with no speakers. Choose another, or link some |
| *No microphone could be opened* | See [Which microphone and speakers](radios.md#which-microphone-and-speakers) |
| *Microphone off in csm_technology.cfg* | Set [`microphone`](../getting-started/configuration.md#csm_technologycfg) to `true` and restart |
| *Voice paging is turned off on this server* | The server has turned off player voice (`voice` in the same file) |
| *ALARM MESSAGE: intercom is muted here* | A fire alarm or storm message is playing. Pages work again when it stops |
| *No station received here* | Nothing on that frequency reaches the intercom. Try **<** and **>** |
| You hear nothing at all | Turn up **Master** and **Voice/Speech** in the game's sound settings; FM music also follows LDEncore's own slider |
