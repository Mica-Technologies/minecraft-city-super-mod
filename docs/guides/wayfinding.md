# Wayfinding Panels

Overhead and wall signs that point people round a building: GATES, EMERGENCY, ELEVATORS, ROOM 101.
Three blocks share one sign engine and one editor, each with its own default sign and presets:

| Block | Comes with | Creative tab | Presets for |
|---|---|---|---|
| **Large Hanging Sign** | **CSM: Transit** | Transit | An airport terminal |
| **Hospital Wayfinding Panel** | **CSM: Healthcare** | Healthcare: Patient Care | A hospital's departments |
| **Wayfinding Panel** | **CSM: Building Materials** | Interior Finishes | Any building: offices, a museum, a station |

Apart from the presets and the sign a fresh block starts with, the three work exactly alike.

## Building a panel

A panel faces you as you place it. Place more of the **same** block beside it and above it, all
facing the same way, and they join into **one sign**, up to **16 blocks wide and 6 tall**. The
sign is laid out across the whole rectangle: one long legend, one pictogram, one arrow.

- The editor's title shows the size of the sign you are working on: **Sign: 8 x 2 blocks**.
- A block added to a finished panel takes on its sign, so you can grow a panel without retyping it.
- Build a full rectangle. A block outside it (a ragged edge) shows as a plain blank slab.
- Editing any block of a panel edits the whole panel.

## The editor

**Right-click a panel with an empty hand** to open the editor. Every change shows on the panel at
once, and typing as soon as you pause; there is nothing to save. It has two pages, **Text** and **Style and mount**, and **Done**
closes it.

!!! tip "Turning the arrow without the editor"

    **Sneak + right-click** a panel with an empty hand to step its arrow round: None, Left, Right,
    Up (ahead), Down, Up left, Up right, Down left, Down right. The new direction shows above your
    hotbar.

Most buttons step through their choices when clicked. **Shift-click** a size, drop or line-count
button to step the other way.

### Text

- **Four lines**, up to 32 characters each (plain letters, numbers and punctuation).
- The button beside each line sets that **line's size**, from 100% down to 50%.
- Each line can carry an **icon on its left and right**: click the slot and choose from the icon
  grid (restrooms, elevator, stairs, parking, first aid, an arrow in any direction, and more).
- **Lines:** how many lines the sign shows. **Those with text** (the default) shows only the lines
  you typed; 1 to 4 shows exactly that many, so an empty line leaves a gap.
- **Align:** Left, Centre or Right.

### Style and mount

| Button | Choices |
|---|---|
| **Pictogram** | The big symbol at the end of the sign away from the arrow; pick it from the icon grid, or None |
| **Arrow** | None, Left, Right, Up (ahead), Down and the four diagonals |
| **Colours** | A colour scheme: Corporate, Neutral (navy), Transit, Hospital, Airport, Metro, Exit, Information, and the hospital departments (Emergency, Imaging, Surgery, Maternity, Outpatient, Inpatient, Laboratory, Administration) |
| **Icons** | **On a tile** (a coloured square behind each icon) or **Plain** |
| **Mount** | See [Mounting](#mounting) |
| **Drop** | How far the sign sits down from the top of its blocks when hung (or up from the bottom on posts): 0 to 16 pixels |
| **Panel size** | Shrink or grow the sign within its blocks: 50%, 75%, 100%, 125%, 150%, 200% |
| **Border** | None, Thin or Thick, in the text colour |
| **Both sides** | Print the sign on the back too (with its arrows mirrored so they still point the right way). Never on a wall mount |
| **Lit** | A lit panel glows and gives off a little light |
| **Text size** | The whole legend's size, 100% down to 50% |
| **Preset** | Fills in a ready-made sign (below) |

**Background** and **Text colour** take a custom colour as `#RRGGBB`; leave them empty to use the
scheme's colours. The text colour also tints the icon tiles.

### Presets

Each click on **Preset** moves to the next ready-made sign and applies it. A preset writes the
words, line icons, pictogram, colour scheme and, if it has one, the arrow, and clears custom
colours. It keeps your mount, size, drop and the rest.

| Block | Presets |
|---|---|
| Large Hanging Sign | GATES, ARRIVALS, CHECK-IN, BAGGAGE CLAIM, GROUND TRANSPORTATION, TO TRAINS, EXIT, RESTROOMS |
| Hospital Wayfinding Panel | INFORMATION, EMERGENCY, IMAGING, SURGERY, MATERNITY, OUTPATIENT CLINICS, WARDS, LABORATORY, PHARMACY, ADMINISTRATION, ELEVATORS, STAIRS, RESTROOMS, CAFE, CHAPEL, PARKING, EXIT |
| Wayfinding Panel | INFORMATION, LEVEL 1 / STAIR A, ELEVATORS, RESTROOMS, RECEPTION, MEETING ROOMS, ROOM 101, GALLERIES, CAFE, GIFT SHOP, TICKETS, FIRST AID, EXIT |

## Mounting

| Mount | How the sign is held |
|---|---|
| **Auto** (default) | **Flat on wall** if there is a solid block behind the panel, otherwise **Hung on rods** |
| **Flat on wall** | A thin plate against the block behind, one-sided |
| **Hung on rods** | In the middle of its blocks, on rods up to the first block above (within 24 blocks) |
| **On posts** | On posts down to the first block below (within 24 blocks) |
| **Flush to ceiling** | Its top flush with the top of its blocks, no rods |

A wide panel gets more rods or posts, about one for every four blocks of width. Rods and posts find
the ceiling or floor by themselves; if you build a ceiling high above a hung panel later, the rods
catch up the next time that part of the world redraws.

## Setting a panel with /blockdata

A panel's sign can also be set with `/blockdata` on any of its blocks, which changes the whole
panel. Useful keys: `l1` to `l4` (the lines), `a` (the arrow: `none`, `left`, `right`, `up`,
`down`, `up_left`, ...), `s` (the scheme, by its lower-case name: `airport`, `exit`, `neutral`,
...), `m` (the mount: `auto`, `wall`, `hung`, `post`, `ceiling`), `sc` (the panel size, 0.25 to
2), `bg` and `fg` (`"#RRGGBB"`). For example:

```
/blockdata ~ ~ ~ {l1:"BAGGAGE CLAIM",l2:"CAROUSELS 1-6",a:"right",s:"airport"}
```

## See also

- [Transit](transit.md): the airport terminal the Large Hanging Sign is made for.
- [Healthcare](healthcare.md): the hospital fit-out.
- The block catalogues: [Transit](../reference/transit.md),
  [Healthcare: Patient Care](../reference/healthcare-patient-care.md) and
  [Interior Finishes](../reference/interior-finishes.md).

## Survival

All three panels are made at the **CSM Fabricator**, at their tab's cost. See
[Survival & Crafting](survival-and-crafting.md).
