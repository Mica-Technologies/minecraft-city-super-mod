# Novelties System

Technical documentation for the novelties subsystem in the City Super Mod.

## Overview

The novelties package provides decorative and interactive blocks -- arcade cabinets, water
dispensers, a hand dryer, a xylophone, a record player, seasonal decorations, figurines, and
game tables. Interactive blocks respond to right-click with sound playback, item conversion,
particle effects, or musical notes.

All novelty code lives in `src/main/java/com/micatechnologies/minecraft/csm/novelties/`.
Blocks are registered across two creative tabs:

- **CsmTabNovelties** (order 5) -- seasonal, collectible, and decorative blocks plus
  interactive utilities (hand dryer, water dispensers, xylophone, record player)
- **CsmTabGaming** (order 13) -- arcade cabinets, game tables (air hockey, ping pong)

A novelty that only looks like something has no class of its own: its tab makes it from
`BlockRotatableNSEWUDFactory.Bystander` (or the `NSEW` one) and a `CsmBlockSettings` with its box.
Most turn all six ways; the arcade cabinets, the game tables, the card deck, the dart board and the
clock radio turn the four horizontal ways.
There are **no tile entities** in the novelties system. All logic is handled through
`onBlockActivated` and (for the hand dryer) `randomDisplayTick`.

## Interactive Blocks

### Arcade Cabinets

Seven arcade cabinet blocks play an attract-mode sound clip on right-click. All are one class,
`BlockSoundNovelty`, registered in `CsmTabGaming` with the `FurnishingsSounds` value each plays:
server-side only (`!world.isRemote`), at the block position with volume 1.0 and pitch 1.0. The
Sony Dream Machine clock radio is another `BlockSoundNovelty`, playing its alarm.

Each cabinet emits light level 1 (the `lightOpacity` constructor parameter) and uses the
`SOLID` render layer.

| Registry Name | Sound Enum | Sound Event ID |
|---|---|---|
| `acasteroids` | `ASTEROIDS_CABINET` | `csm:asteroids_cabinet` |
| `acbattlezone` | `BZ_CABINET` | `csm:bz_cabinet` |
| `accentipede` | `CP_CABINET` | `csm:cp_cabinet` |
| `acgalaga` | `GALAGA_CABINET` | `csm:galaga_cabinet` |
| `acmiscmd` | `MISCMD_CABINET` | `csm:miscmd_cabinet` |
| `acpacman` | `PACMAN_CABINET` | `csm:pacman_cabinet` |
| `actempest` | `TEMPEST_CABINET` | `csm:tempest_cabinet` |

### Water Dispensers / Bubblers

Three blocks share identical bottle-filling logic:

| Block Class | Registry Name | Display Name |
|---|---|---|
| `BlockWaterDispenser` | `waterdispenser` | Water Dispenser |
| `BlockWaterBubbler` | `wbs` | Water Bubbler (Short) |
| `BlockWaterBubbler` | `wbt` | Water Bubbler (Tall) |

**Right-click behavior** (server-side only):

- **Holding a glass bottle:** consumes the bottle, gives the player a water bottle
  (`PotionTypes.WATER`), plays `SoundEvents.ITEM_BOTTLE_FILL` at volume 1.0, pitch 1.0.
  If the player's inventory is full, the water bottle is dropped on the ground.
- **Empty hand / other item:** plays `SoundEvents.ITEM_BOTTLE_FILL` at volume 0.5, pitch 1.2
  (a quieter, higher-pitched "running water" effect with no item exchange).

These blocks use vanilla sounds only -- no custom sound assets.

### Hand Dryer

**Block:** `BlockHd` (registry name `hd`)

**Right-click behavior:**

- **Server side:** plays the custom `csm:handdryer` sound at volume 1.0, pitch 1.0.
- **Client side:** records the block position and current timestamp in a static
  `Map<BlockPos, Long>` (`activeDryers`). This map is `@SideOnly(Side.CLIENT)`.

**Particle effect:** `randomDisplayTick` checks the `activeDryers` map. If the block was
activated within the last 16 seconds (`DRYER_DURATION_MS = 16000`), it spawns
`EnumParticleTypes.CLOUD` particles in a randomized area below the block (Y offset 0.15-0.30)
with a slow downward velocity (0, -0.03, 0). After 16 seconds the entry is removed and
particles stop.

A periodic cleanup (1% chance per tick) removes stale entries older than 21 seconds to handle
cases where a dryer block is broken or unloaded while active.

### Xylophone

**Block:** `BlockXylophone` (registry name `xylophone`)

**Right-click behavior** (both client and server):

1. Determines which "bar" the player clicked based on the hit position. The block's facing
   direction selects the axis: `hitZ` for East/West facing, `hitX` for North/South facing,
   counted from the other end for South and West, as the model is turned.
2. Maps the position to one of 6 bars (indices 0-5) using `(int)(position * 6)`, clamped to
   the valid range.
3. Each bar maps to a note value from the `NOTES` array: `{0, 4, 7, 12, 16, 19}` (a
   pentatonic scale spanning two octaves in semitones: C, E, G, C', E', G').
4. Pitch is calculated as `2^((note - 12) / 12.0)`, producing pitches from 0.5 to ~1.68.
5. Plays `SoundEvents.BLOCK_NOTE_XYLOPHONE` at volume 3.0.
6. On the client, spawns a `NOTE` particle with color derived from the note value
   (`note / 24.0`).

### Old Record Player

**Block:** `BlockOldRecordPlayer` (registry name `oldrecordplayer`)

**Right-click behavior** (server-side only):

- **Normal click:** plays `FurnishingsSounds.OLDRECORDPLAYER` (`csm:oldrecordplayer`) --
  track 1.
- **Sneak + click:** plays `FurnishingsSounds.OLDRECORDPLAYER2` (`csm:oldrecordplayer2`) --
  track 2.

- **Either click while a record plays:** stops it. Breaking the block stops it too.

Both tracks play at volume 1.0, pitch 1.0. The server remembers when each player's record ends (in
memory only) and sends `RecordPlayerPacket` to start or stop it; each client keeps the sound it
started (`RecordPlayerPacketHandler`), so stopping one record player leaves the others playing.

## Block Inventory

All novelty blocks extend `AbstractBlockRotatableNSEWUD` unless noted. None connect to
redstone. All use `CUTOUT_MIPPED` render layer except arcade cabinets (`SOLID`).

### Interactive Blocks

| Registry Name | Display Name | Interaction |
|---|---|---|
| `acasteroids` | Asteroids Arcade Cabinet | Sound on click |
| `acbattlezone` | Battlezone Arcade Cabinet | Sound on click |
| `accentipede` | Centipede Arcade Cabinet | Sound on click |
| `acgalaga` | Galaga Arcade Cabinet | Sound on click |
| `acmiscmd` | Missle Command Arcade Cabinet | Sound on click |
| `acpacman` | PAC-MAN Arcade Cabinet | Sound on click |
| `actempest` | Tempest Arcade Cabinet | Sound on click |
| `waterdispenser` | Water Dispenser | Bottle filling |
| `wbs` | Water Bubbler (Short) | Bottle filling |
| `wbt` | Water Bubbler (Tall) | Bottle filling |
| `hd` | Hand Dryer | Sound + particles |
| `xylophone` | Xylophone | Musical notes |
| `oldrecordplayer` | Old Cruddy OwO Record Player | Track selection |

### Decorative Blocks (no interaction)

| Registry Name | Display Name | Creative Tab |
|---|---|---|
| `airhockeytable` | Air Hockey Table | Gaming |
| `coffeecup` | Coffee Cup | Novelties |
| `nutcracker` | Nutcracker | Novelties |
| `picnicbasket` | Picnic Basket | Novelties |
| `pingpongtable` | Ping Pong Table | Gaming |
| `pshawka97` | Player Statue (Akselhok) | Novelties |
| `pspapaginos` | Player Statue (PapaGinos) | Novelties |
| `psthatcrazypandog` | Player Statue (AngelWingsPanda) | Novelties |
| `pumpkins` | Pumpkins | Novelties |
| `scarecrow` | Scarecrow | Novelties |

## Where the Models Come From

These blocks' models are drawn by generators in `dev-env-utils/scripts/`, and
each takes `--check` (the arcade cabinets, statues, air hockey and ping pong tables, record
player and Dream Machine are hand-made models):

| Script | Blocks |
|---|---|
| `gen_produce_crates.py` | The produce crates, the carrot barrel and the large shipping crate |
| `gen_furnishings_gameroom.py` | Wine and beer racks, the beer tap, the wooden barrel, pool table, dartboard, card deck, office chair, radiator, coat rack, tall mirror, restroom signs, hot tub, chains, boarded planks |
| `gen_novelties.py` | Barber pole, birdhouse, doghouse, hand pump, coffee cup, picnic basket, cookies, xylophone, water dispenser, garden flamingo |
| `gen_novelties_seasonal.py` | Wreath, pumpkins, nutcracker, scarecrow, snowman |
| `gen_furnishings_showpieces.py` | Jukebox, grand piano, grandfather clock, swing chair, Christmas tree (OBJ) |

Blocks removed because their models were not our own work are listed, with their old registry
names, in `assets/to-be-added-to-mod/BLOCKS_TO_REVISIT.md`; Core's `CsmRetiredNames` drops
those names from old worlds without a prompt.

## Residential Furniture

The Residential tab (`CsmTabResidential`) is the furniture round-out's living and dining set, all
drawn by `gen_furniture_residential.py`, in the `furniture.residential` package:

- `BlockResidentialFurniture`: single pieces facing the placer; chairs, stools and armchairs sit
  on Core's `EntityCsmSeat` like the park bench (sneak-click does not sit).
- `BlockResidentialRun` (`LEFT`/`RIGHT`, same block and facing) and `BlockBookcase` (adds
  `UP`/`DOWN` so a stack shares one top and plinth; the market's gondolas extend it and keep
  left and right): runs drawn as one piece, end parts only at the ends. All actual state.
- **Runs that turn corners (#428).** The sofa (`BlockSofa`), the bookcase (`BlockBookcaseRun`,
  a `BlockBookcase`) and the TV stand, sideboard and desk (`BlockStorageRun`, a
  `BlockResidentialStorage`) keep Core's one `shape` property (`CsmRunCorners`) in place of left
  and right, and join their own kind in any finish or fabric (`CsmJoinFamilies.same`: sofas with
  sofas, outdoor sofas with outdoor sofas, never one with the other). One with another in front
  of it facing across it is an inside corner, one with another behind it facing across it an
  outside corner; two back to back, or side by side facing opposite ways, stay apart. A sofa's
  inside corner is the sofa corner block's body mirrored (`SOFA_INNER`), the corner seat of an
  L-shaped sofa; its outside corner is cut from the sofa's body (`outer_corner`), the two runs'
  backs meeting in a post behind a seat open round the outside. Every block is a seat, a corner
  too. A TV stand, sideboard or desk corner is cut and turned from a plain body
  (`storage_run`): a closed carcass under the top with plain panels set a tenth of a pixel back
  on its fronts (a desk's: its top over the modesty panel and a plain apron), so the doors,
  drawers and pulls stay on the straight blocks; it still holds its slots. An outside sideboard
  or desk corner stands on a leg under its outside corner. A bookcase corner is cut from each
  stack part (`bookcase_run`: the body, plinth, stacked shelf and top, each with `_outer`,
  `_outer_left`, `_inner` and `_inner_left` forms), and each layer of a stack works out its
  corner from its own layer, so a stack of Ls turns as one; the office shelving copies the
  bookcase's parts and rules and corners with it. A straight piece keeps its box; a corner's is
  `BlockKitchenRun.cornerBox`. Only the facing is stored, so saved worlds load unchanged. States:
  the sofa, TV stand, sideboard and desk go from 16 to 48 a block, the bookcase and office
  shelving from 64 to 192. The dresser and the mirror cabinet stay `BlockResidentialStorage`:
  each is drawn whole with its own sides (the dresser on its own legs), never joined a run, and
  a corner would cut a drawer or a framed door in two.
- `BlockSofaCorner` (kept: worlds hold `sofa_corner_*` and `outdoor_sofa_corner_*`) turns a run of
  sofas of its kind, in any fabric (`left`, `front`). A sofa beside one whose open side meets it
  counts that side as its run going on (`ResidentialRunCorners`), so it draws no arm there and,
  with a run behind it, stays straight rather than wrapping an outside corner into the corner
  block; the corner asks the sofa's own shape whether its run comes on into it, so the two
  agree.
- `BlockDiningTable` (a `BlockFourWayJoined`, as the rug is): no facing; joins N/E/S/W in world
  directions into any rectangle, legs only at the outer corners.
- `BlockResidentialStorage` (TV stand 9 slots, sideboard 18): `TileEntityResidentialStorage` holds
  an `ItemStackHandler` exposed as a capability (hoppers work), drops on break, gives a comparator
  signal; the screen is served by `NoveltiesGuiProvider`.

**Coplanar faces.** Every furniture generator (`gen_furniture_*.py`) ends its `generate` with
`model_depth.py`, which finds faces that z-fight and moves them apart; so do the rebuild
generators (`gen_produce_crates.py`, `gen_furnishings_gameroom.py`, `gen_novelties.py` and
`gen_novelties_seasonal.py` through its catalogue) and the Parks generators. The four hand-made
models no generator writes (the player statue, air hockey table, old record player and ping pong
table) were separated once by the same pass, run over just those files; an edit to one of them
should be checked the same way. A piece is built of
boxes, and two of them often put a face on one plane: a detail laid flush on a body (a clock
face, a door window, a checkout's end panel over its cabinet), or a round part's square and the
same square turned 45 degrees sharing a top. For each set of models a blockstate the generator
wrote draws at once (every combination of its multipart properties), the pass takes faces facing
the same way on planes under 0.2 px apart (`SignFaceDepthTest`'s rule, which a 24-bit depth
buffer holds to about 100 blocks), samples both textures where they overlap, and where both are
opaque and differ moves the smaller face along its normal by growing its box, so nothing else
moves. A face keeps the order it was drawn in (out if it was level or in front, back if it was
a little behind), is placed against every face it overlaps at once so a stack fans out rather
than trading places, stays within the -16..32 a model may hold, and is only moved in a model
the generator itself wrote. Moves are 0.05 to 0.65 px. So: draw a detail flush and let the pass
separate it; do not hand-nudge coordinates to dodge z-fighting, or the pass will measure the
nudge as the design.

The kitchen follows in the same tab, drawn by `gen_furniture_kitchen.py`:

- `BlockKitchenCabinet` (a `BlockResidentialStorage`): the cabinet base class, with a
  `KitchenLine` (base, wall, island, vanity, desk, reception) and a `KitchenFront` (the sound:
  doors, drawers, or an open shelf with no slots and no tile entity). On its own it is the
  island, which joins islands of its finish left and right (`left`, `right`) and turns no
  corner: it is finished on both sides. `acceptsRun(state, side, runFacing)` is how a
  neighbour asks whether a run continues through a block.
- `BlockKitchenRun` (a `BlockKitchenCabinet`): base cabinets (two doors, drawer bank, door and
  drawer, louvred, the sink base and the cooktop base), wall cabinets and open shelves, and the
  vanity and the office desk on lines of their own. They join every `BlockKitchenRun` of their
  line in any finish, whatever its front, so a drawer bank and a sink base share one countertop
  (each block draws its own finish's top), and turn L and T corners by themselves, as stairs do
  (#428): one actual-state property, `shape` (Core's `CsmRunShape`, from `CsmRunCorners`, see
  "Runs that turn corners" in `BLOCK_AND_ITEM_BASE_CLASSES.md`), in place of `left` and
  `right`. A base cabinet with another behind it facing across it is an outside corner, two
  pairs of doors wrapping round the L under the countertop and a stile at the joint (`outer`);
  one with another in front facing across it is an inside corner, the corner base's blind
  corner (`inner`, the mirror image of `CORNER_BLIND`); the corners turning left are their
  mirror images (`outer_left`, `inner_left`). A corner of any base kind is the base cabinet's
  in that finish: the drawers, the sink's bowl and tap and the cooktop stay on the straight
  blocks, and a sink at a corner opens only its doors. Wall cabinets turn the same way, a door
  on each front (an inside corner leaves a crevice between them, an outside one wraps a
  chimney breast with a stile at the joint), and open shelves simply turn. A base cabinet never
  joins a wall cabinet. A fitting (`IKitchenFitting`: the range, the dishwasher) never turns a
  corner; a cabinet beside one that takes its run counts that side as joined, and counts it as
  its run going on when its corner is worked out (`ResidentialRunCorners`, which the cabinets,
  the run behind them included, all ask): so a cabinet with a dishwasher on one side and a run
  behind it facing across toward the dishwasher stays straight, the run behind butting against
  it with its end panel, rather than wrapping an outside corner into the dishwasher. A
  hand-placed corner base beside a cabinet counts the same way. Two runs back to
  back, or side by side facing opposite ways, stay apart. A straight piece keeps its box; an
  inside corner covers the block across, an outside corner the square where the two runs'
  depths cross. Only the facing is stored, so worlds saved with the left/right cabinets load
  unchanged; states go from 16 to 48 a block.
- `BlockKitchenCorner` (kept: worlds hold `kitchen_corner_cabinet_*`) turns a base run of its
  own finish like the sofa corner (`left`, `front`): both joined is a blind corner (countertop
  over an L of carcass, as a real one is), one joined is that run's end with an end panel,
  alone it is a plain base. Corners accept each other, so two make a U. A cabinet beside one
  that takes its run counts that side as joined and takes the corner's run in turn, only on a
  side its shape joins (`BlockKitchenRun#acceptsRun(world, pos, ...)`).
- `BlockKitchenSink` (a `BlockKitchenRun`): an empty bucket or glass bottle fills at the tap
  (vanilla fill sounds); anything else opens the nine slots under it.
- `BlockKitchenLight` (range hoods, under-cabinet light): stored `lit`, toggled by right-click,
  its lens texture swapped by the blockstate. The chimney hood sits in the wall-cabinet row with
  its canopy dipping below the block; the under-cabinet hood and light hang at the top of the
  block under a wall cabinet.
- `BlockRefrigerator`: two blocks, stored `upper`; placed and broken as one like a door, the
  lower half holds the 27 slots and drops the item. The model is drawn whole and cut into two.
- `BlockChestFreezer` + `TileEntityResidentialFreezer`: 27 slots; once a second a water bottle
  that has sat 30 s becomes ice, a water bucket packed ice, the empty container going to another
  slot (the water waits while there is no room).

The kitchen's appliances, the things on its counters and the tableware follow, drawn by
`gen_furniture_appliances.py`:

- **Working appliances** share one small machine framework in `furniture.appliance`, meant for
  the later phases' washing machine and printer too. An `ApplianceRecipeBook` is a named list of
  `ApplianceRecipe`s (`ApplianceRecipeBook.get("oven").add(...)`; a recipe says what input it
  takes and how many, what it makes, how long it takes, and whether the result goes back into
  the input for another cycle, as a repair does). An `ApplianceSpec` says which book a kind of
  appliance works from and how: a time factor, the input slot's limit, a water tank (a bucket
  fills it, a bottle adds a cycle, a `plumbed` predicate keeps it full), furnace fuel from a third
  slot, a sound while running and one when done, and the light it gives. The block implements
  `IAppliance` (its spec; `RUNNING`, stored, lights its window) and hands the shared work to
  `ApplianceHelper`. `TileEntityAppliance` runs the cycle on the server; hoppers can put into the
  input and fuel slots what they take and take only from the output; a comparator reads the
  slots' fill. `ContainerAppliance` + `GuiAppliance` (GUI id 36, served by
  `NoveltiesGuiProvider`) draw on the vanilla furnace screen, the fuel slot and flame painted
  out for an electric appliance, with a water gauge for one that uses water.
- Electric appliances need no fuel or redstone: they run whenever the input holds something they
  can use (a kitchen is not wired, and a hopper-fed oven should just cook). `KitchenAppliances`
  holds the books and specs: the oven (range and wall oven) cooks any smelting recipe whose
  output is food in 8 s; the microwave the same, one item, in 3 s, and beeps; the air fryer raw
  food (meat, fish, potatoes) in 4 s; the toaster bread into `toast` in 5 s; the blender an apple
  or two melon slices into a `smoothie`; the coffee machine cocoa beans into `coffee` (Speed for
  30 s), a cup of water each; the dishwasher repairs a tool or weapon (not armour) by a
  twenty-fifth of its durability every 12 s wash, keeping it until it is whole. The coffee
  machine and dishwasher are plumbed when they stand beside a kitchen sink base.
- `BlockBuiltInAppliance` (range, wall oven) and `BlockDishwasher` stand in the base run as an
  `IKitchenFitting`: a cabinet beside one carries its run through it, so shows no end panel. The
  dishwasher also carries the countertop of the cabinet beside it (`counter`, actual state:
  granite beside oak, quartz beside walnut and white, tan granite beside cherry, its own top
  alone). The cooktop cabinet is
  a drawer bank with a glass cooktop in its countertop, a `BlockKitchenRun` whose corner is the
  base cabinet's.
- `BlockCounterPiece` (tableware, chopping board, kettle, mixer), `BlockCounterAppliance` and
  `BlockCookieJar` stand on whatever is under them: `rest` (actual state, `SurfaceRest`) picks a
  model drawn that far down -- 1.5 px on a countertop, 4 on a dining table, 9 on a coffee table --
  and the box moves with it. The kettle whistles and steams on right-click, the mixer whirrs. The
  cookie jar holds nine stacks of cookies and nothing else (`TileEntityCookieJar`).

The bedroom, study and nursery follow, drawn by `gen_furniture_bedroom.py`:

- `BlockResidentialBed` + `BedLayout` (single, double/king, bunk, day bed): beds are slept in
  through Forge's bed hooks (`isBed`, `getBedDirection`, `getBedSpawnPosition`,
  `setBedOccupied`, a no-op: whether a bed is taken is read off the players sleeping in it), so
  night skipping and respawning work as in a vanilla bed. A bed fills two or four blocks; the
  cell is stored with the facing (`part`), placed as one by its own `ItemBlock` (which refuses
  if any cell is taken) and broken as one; only cell 0 drops it. The sleeping position is the
  head cell of the side (or tier) clicked, so a double, king or bunk sleeps two. In the Nether
  or End a bed says so rather than exploding. A day bed sits by day (when sleeping is refused
  for the time) and sleeps at night.
- Vanilla lays a sleeper out only in a `BlockHorizontal`. The server therefore moves a sleeper
  onto the pillow, and `BedSleepClientHandler` (client-only, registered by the module) sets the
  body's render offset each tick: feet 1.8 blocks from the head, at the mattress's height (a top
  bunk's is not a vanilla bed's). The mattress heights in `BedLayout` are the generator's.
- `BlockResidentialTall` generalises the refrigerator's two-block placing and breaking
  (`TallPieces`, which the toilet partition door uses too), with optional storage:
  the refrigerator now extends it, as do the dresser with mirror, wardrobe
  (27), vanity (9) and standing mirror (none). `BlockCloset` adds left/right joining.
- The nightstand (9), dresser (27), blanket chest (18), cradle with drawers and changing table
  (9 each) are `BlockResidentialStorage` with drawer or door sounds; the desk joins into runs
  and turns their corners (`BlockStorageRun`, above), 9 slots a block. Small counter pieces rest on the nightstand, dresser, desk and blanket chest
  (`SurfaceRest` maps them onto the side table, sideboard, table and coffee table heights).
- The desk chair, rocking chair and vanity stool sit on `EntityCsmSeat`; the crib is decorative.
- `BlockRug`: a sixteenth thick, joins on all four sides; the bound border and its corners are
  drawn only on open sides.

The bathroom, a commercial restroom's fittings and the laundry follow, drawn by
`gen_furniture_bathroom.py`:

- **Taps.** `IWaterTap` marks a block with a working tap and holds the fill: an empty bucket
  or a glass bottle held to it comes back full (vanilla fill sounds). The kitchen sink base,
  `BlockBathroomVanity`, `BlockBasin` (the pedestal sink and the laundry tub) and the bathtub
  have one. An appliance that uses water standing beside any of them is plumbed
  (`KitchenAppliances.nextToSink` now asks for an `IWaterTap`), so a washing machine beside a
  laundry tub never runs dry, as a dishwasher beside a sink does not. A sink base, vanity or
  trough sink drawn as a corner has no bowl and no tap (`IWaterTap#hasTap` is false there), so
  plumbs nothing beside it.
- `BlockBathroomVanity` is a `BlockKitchenRun` on a line of its own (`KitchenLine.VANITY`):
  vanities of any finish join under one stone top with a basin and tap in every block, end
  panels only where the run stops, and never run on into a kitchen. They turn L and T corners
  by themselves as the kitchen's base cabinets do; a corner is a plain vanity top over the
  cabinet, no basin and no tap, a door on each front. Nine slots under each; its top is at a
  countertop's height, so small pieces rest on it. The trough sink (`BlockTroughSink`) joins in
  either finish and turns corners the same way, its lip, floor and back wall turning round the L
  into one trough with no faucet (and no tap or sensor) over a corner.
- `BlockToilet` sits (Core's seat) when the seat is clicked and flushes when the cistern is: a
  click in the back fifth of the block, or above the seat, plays the synthesised flush and
  swirls water in the bowl. The urinal (`BlockBathroomFixture` with a click sound) flushes on
  any click.
- `BlockBathtub`: two blocks long, placed by its own item only where both are free, broken as
  one; the placed block is the tap end (`head` false), the other is `facing.rotateY()` of it.
  `water` is stored in both and draws the water surface: a water bucket fills it, an empty
  bucket scoops a full one out, an empty hand on the tap end runs the tap (or pulls the plug),
  a bottle fills at the tap, and an empty hand on the head end sits the bather in it, looking
  along the tub to the taps.
- `BlockShower` (a `BlockResidentialTall`, glass-fronted: see Market & Store) and
  `BlockShowerHead` (a wall head at the top of its block) spray while `on` (stored): the block
  schedules its own update every four ticks, and `ShowerSpray` sends one particle packet of
  water (block dust of water, which the client tints and lets fall) from the rose and a splash
  where it lands, and replays the two-second spray loop every forty ticks. No tile entity, and
  nothing ticks while it is off. Only the tray and the glass collide, so a player walks into the
  enclosure through its open side and stands under the rose.
- `BlockFoldingFixture`: the baby changing station folds down on a click and up on the next
  (`open`, stored; its own model and box each way), with the trapdoor sounds. It is meant for
  the block above the floor's, so the bed is at 1.1 m.
- Laundry: `BlockLaundryAppliance` (a `BlockBuiltInAppliance` in no run, drawn in the cutout
  layer so the round door window is a circle on a square) with `LaundryAppliances`: the washing
  machine repairs armour a twenty-fifth a 12 s wash, one wash of water each, until it is whole
  (the elytra is left out, as it is of the dishwasher); the dryer dries wet sponges in 10 s.
  Both windows light while they run. Their tops, the vanity's and the ironing board's are
  counter height in `SurfaceRest`, so the steam iron (a `BlockCounterPiece` that hisses and
  puffs steam on click) stands on the board.
- The rest are plain pieces: `BlockBathroomFixture` (a toilet paper holder, towel rails, the
  radiator, soap and paper towel dispensers, the grab bar, the ironing board), storage (the
  mirror cabinet, wastebaskets and laundry baskets, nine slots each; the wastebasket keeps what
  is put in it rather than voiding it, so nothing is lost by a wrong click), counter pieces (the
  toiletries tray, the toilet brush) and bath mats (`BlockRug` in terry, joining like the rugs).

The commercial restroom sits in the same group of the tab, after the changing
station, from the same generator: generic fittings with no maker's name or logo anywhere.

- **Flushometer toilets and urinals.** A commercial toilet has no cistern: an elongated bowl
  with an open-front seat and no lid (the seat at 0.45 m), floor-mounted on a foot or hung from
  the wall on a carrier, and the flush valve exposed on the wall above it. `flush_valve()` draws
  the valve once for all six: the spud where it enters the fixture, the flush tube and vacuum
  breaker, the body, the supply out of the wall through its control stop, and either the lever
  handle on the body's front (manual) or a sensor housing on its top with its window facing
  forward and an override button (sensor). The toilets are `BlockToilet` with their own seat
  height and flush sound (the constructor that takes both); the valve is behind the seat and
  above it, so the click that flushes is where it is. The flushometer urinal's valve stands
  above its block, up to 1.6 m, as the kitchen tap stands above its sink. Manual and sensor
  differ only in the drawing: nothing senses a player leaving a seat. The waterless urinal has no
  valve and no water, only its trap cartridge (a round cutout texture on an upward face) and no
  click; the urinal screen is a partition panel hung from the wall, meant to stand between two
  urinals a block apart.
- **Toilet partitions** (`BlockToiletPartition`, `BlockToiletPartitionDoor`): a cell system,
  so stalls grow as pieces are added. A run of stalls is a row of fronts placed side by side in
  the row in front of the toilets, facing out. The front stands at the outer edge of its block,
  so a stall is a block wide and two deep: the toilet's block and a clear block to stand in. (It
  first stood across the middle of its block, a 1.5 m stall with a 0.64-block doorway, which a
  player could never get fully into.) Three pieces, each in beige or grey powder coat or
  stainless:
  - **The door** is two blocks tall, placed and broken as one (`UPPER` in the bit above the
    facing, `open` in both halves, the open model the door written out turned a quarter about
    its hinge by `swung()`, lying along the stall's left side in the front block; the locker
    door's sounds). Its narrow pilasters (1.25 and 0.75 px) and 13.5 px door leave 0.81 of a
    block past the open door against a player's 0.6.
  - **The pilaster** (a fixed front the width of the block) and **the panel** (no front: an open
    bay, or an end panel, each panel ending at a slim post) are one-block **cells**. They stack
    to any height: the bottom cell of a column stands on its shoes and the top one carries the
    headrail (`bottom`, `top`, actual state); a cell between draws neither and runs the whole
    block, so a stack has no seam. Each part is one box per place in the column
    (`CELL_HEIGHTS`), never segments, so nothing meets end to end inside a panel.
  - **Height.** Stack cells on a run's fronts. A cell stacked on a door makes a floor-to-ceiling
    stall: the door's upper `top` goes false, its headrail stays as the transom's bottom rail and
    a transom panel fills the rest of its block, and the cell above draws a fixed front (a panel
    cell over a door or pilaster draws the pilaster's front, `front=fixed`). Clicking the top of
    a door with a partition piece in hand places it rather than working the door, so nobody has
    to sneak.
  - **Depth.** The side panels stand on the line between two blocks, which runs through the
    toilet's own block, so a panel can never be a block of its own there. A cell draws its side
    panels through its own block and, when the block behind holds no partition piece, no wall
    and no panel cell reaching up into it (`back`), on through that block too. A
    `toilet_partition_panel` placed on the floor behind a front, facing the same way, makes the
    stall a block deeper: it carries the stall's sides through its own block (`front=none`) and
    the last one on into the toilet's. A panel cell behind a taller front carries its sides on up
    through the empty block above (`front=reach`), so a player places the cells on the floor
    only, behind a door; stacking a cell there instead looks the same. `reach` follows the stall
    back cell by cell. A stall with no panel cells is the old two-deep stall exactly.
  - **Sides** (`left`, `right`, actual state, the viewer behind the front facing out), at every
    depth and height: a side against a solid wall has no panel; an open side, where the run
    stops, has its end panel; where the run goes on, a cell draws its left panel unless its stall
    is fronted by a pilaster. What fronts a cell's stall is found by walking forward through the
    panel cells to the front and down the front's column to its foot. A right side where the next
    stall's front, beside this cell's front, already runs its left panel back through that block
    has none (a deeper stall beside a shallower one).
  - **Wide (accessible) stalls**: a door with one or more pilasters on its right, at any depth or
    height. The pilasters never draw a panel inside the run, and neither do panel cells behind
    them or cells stacked on them, so a wide stall has panels only on its two outer edges and its
    headrail runs across the whole width. Put the toilet and the grab bar in a back corner.
  - **Reach.** Every panel is drawn by a block no more than a block away, behind or above (a
    `back` panel, a `reach` panel), which is as far as 1.12's collision query looks, so it
    collides where it is drawn. Outlines are cut to the block's own space (the part a click can
    hit), and `collisionRayTrace` finds the parts themselves, so a click from inside a stall
    passes the partition to reach the toilet. Collision is kept thin, never thicker than what is
    drawn: fronts and pilasters only as deep as their panels (1 px, not the shoes' and headrail's
    1.5), the open door half its drawn thickness, and the flushometer and close-coupled toilets
    (`BlockToilet`) collide only from 7 px back, so a player turns round in a shut stall.
  - **Conversion.** Every registry name and the meta layout are kept. A pilaster or panel placed
    when they were two-block pieces is two blocks already, and simply reads as two stacked cells;
    the doors are unchanged. Placed stalls look as they did. Breaking is now per cell for
    pilasters and panels (an old one's upper half drops a cell too, at half the old piece's
    Fabricator cost).
  - **Trap: an unused meta bit must stay a state.** The old upper halves are saved with the
    `upper` bit (meta 4-7). A chunk's (id, meta) is looked up among the metas `getMetaFromState`
    gives for the block's valid states, and a meta no state gives back loads as **air**. So the
    cells keep `upper` as a stored property that nothing draws from. Dropping it emptied every
    old upper half on the first test load.
  - **Trap: run-back overlap.** Two cells may not both draw into one block. A cell does not run
    back into a block that a partition piece holds or that a panel cell below reaches up into,
    and does not draw a right panel that the next stall's front already runs back. Keep those
    checks when adding a new way to fill a block.
  - Generated by `gen_furniture_bathroom.py` (`partition_parts`): doors 28 parts, pilasters 30,
    panels 58, each with multipart rules on the actual state. States: doors 256, pilasters 256,
    panels 1,024 (was 64, 32 and 32); every state of a multipart block maps to one model location
    (`CsmMultipartStateMapper`), so there is one variant per block. Nothing ticks and there is no
    tile entity.
- **Lavatories.** `BlockSensorBasin` (the wall-hung lavatory, its rim at 0.86 m with the trap and
  supplies exposed under it) and `BlockTroughSink` (a `BlockResidentialRun` that joins into one
  long trough in either finish, end caps only where it stops, and turns L and T corners by
  itself with one `shape` property, a faucet over every straight block, in white porcelain,
  plain like the other white fixtures, or stainless) both have `sensor_faucet()`'s spout. A bucket or a bottle is filled at it
  (`IWaterTap`, so an appliance beside one is plumbed in), and an empty hand held under it runs
  it once (`SensorFaucet`: a short stream of water from the outlet, a splash, the shower spray
  quietly and higher). Nothing is stored.
- **Hand dryers** (`BlockHandDryer`, a `BlockBathroomFixture` with a click sound): the classic
  warm-air dryer (push button, louvres, a nozzle turned down; drawn up to 1.19 m, past its block
  as the valves are) and the blade dryer the hands are held in (its slot's lips at 1.03 m), each
  in two finishes. A click plays its synthesised run and puffs air from its outlet. The older
  `hd` dryer in the Novelties tab is unchanged.
- **The stall's dispensers**: the jumbo roll toilet paper dispenser (a disc on the wall, an
  `octagon_z()` of four rectangles turned about z, with a smoked sight window and the tail of the
  roll under its tear bar), the seat cover dispenser (meant for the wall above the toilet, the
  block above the floor's) and the sanitary napkin disposal bin (`BlockResidentialStorage`, nine
  slots, keeping what is put in it as the wastebasket does).

The living room's extras follow, drawn by `gen_furniture_living.py` (textures and models under
`furniture/living/`):

- **TVs** (`BlockTelevision`): a flat screen on its stand or on the wall, one block or two wide,
  and an old tube TV. Right-click steps the channel through `TvChannel` (off, news, sports,
  nature, colour bars, snow, food menu, drinks menu), each an animated texture the blockstate
  swaps onto the screen (a flat screen shows its 16:9 band, the tube TV crops it to 4:3). The
  pictures are 64 px; the two menu boards (`tv_menu_food`, `tv_menu_drinks`, the invented Stack
  Shack) are 128 px, since a menu is text and the Life Safety 3 x 5 font needs the room (a
  one-texel full stop keeps a price narrow; the restaurant's name is in the committed highway
  font). Their text sits in the middle 96 columns, which is all the tube TV's 4:3 crop shows, and
  the food and drink pictures in the side strips the crop cuts, so every TV, the tube TV
  included, shares the one channel list. Each board is six 2.5 s frames: two pages, a highlight
  bar stepping down three items on each. Channels are saved by ordinal, so a new one goes at the
  end of `TvChannel` and of `CHANNELS` in the generator. The channel lives in a
  `TileEntityTelevision` (the metadata is full), read by `getActualState`; the tile entity's
  baked-model key is the channel, so only a change of channel rebuilds the section. A standing TV
  rests on what is under it (`SurfaceRest`), a wall TV ignores it. A two-block TV keeps the
  channel in both blocks and a click on either changes both. The stand TV two wide is the one
  blockstate written out in full keys (channel x facing x block x rest), since both the block and
  the rest pick its model. Every TV's blockstate is then written as multipart (`forge_multipart`,
  PERFORMANCE_AND_SECURITY.md "Memory"): the channel only swaps the screen, so each channel's
  screen is a child model under `furniture/living/states/<block>/` and the block is one model
  location instead of one per state.
- **Big TVs** (`BlockLargeTelevision`): the Extra-Large (3 x 2 blocks) and Giant (4 x 2) flat
  screens, each on the wall or standing on a centre pedestal. The picture is exactly 16:9 inside
  a quarter-pixel bezel: 46 x 25.875 px across three blocks (the width limits it), 52 x 29.25 px
  across four (the height does: 16:9 across the full four blocks would be 35 px tall, more than
  two blocks, so the giant panel leaves 5.75 px clear at each side). Drawn whole by `big_tv` and
  cut by `cut_grid` into one model per block (`<piece>_c<col>r<row>`), the screen spanned across
  all of them on the same channel textures, so no new texture and no seam; each block is lit from
  its own position. The item (`ItemLargeTelevision`) places every block at once, centred on the
  block clicked (the left middle column for four) and rising from it, and refuses unless every
  block is free; breaking any block clears the rest (`setBlockToAir`, so only the block broken
  drops the TV, and an explosion drops it once). The metadata holds the facing and the column; the
  row is actual state, counted from the TV's own blocks below in the same column, round the
  height, and `cell` (row x cols + col, actual state) picks the model. A click on any block sets
  the channel in every block's `TileEntityTelevision`. A stand TV reads the rest under its
  pedestal's column (`(cols - 1) / 2`) for all its blocks, so the picture never tears, and is
  drawn for two rests only, the floor and a TV stand (anything else draws as the floor): its
  blockstate is written out in full keys (cell x channel x facing x rest), 384 and 512 states,
  each a multipart rule naming its cell's model with the channel's screen (one model location);
  the wall TVs pick the model by `cell` alone. The panel stands set back (z 10.25) so the
  pedestal sits on a TV stand run's top.
- **Two-block pieces** (`WidePieces`, `BlockResidentialWide`, `BlockBathtub`): placed as one by
  their own item (`ItemWidePiece`, which refuses unless both blocks are free), broken as one, `part` 0 where it
  was placed and 1 to the right of someone facing it; drawn whole and cut into the two blocks,
  a picture across both (a screen, the keys, the flames, a canvas) keeping one texture across the
  cut (the generator's spanned UVs). The large TVs, the upright piano, the fireplace and the wide
  wall art.
- **Stereo** (`BlockStereo` + `TileEntityStereo`): right-click with a music disc puts it on the
  turntable and plays it with the jukebox's own world event (1010), so the "Now Playing" line, the
  record volume and the range are vanilla's; right-click again ejects it (the event with 0 stops
  it), and breaking the stereo does both. `record` (stored) draws the disc and lights the display.
  A comparator reads the disc as a jukebox's. Bookshelf speakers and the subwoofer are counter
  pieces.
- **Upright piano** (`BlockUprightPiano`): a click on the keys plays the key under the cursor with
  the note block's harp (pitch 0.5 to 2, two octaves, fifteen white keys, a black key from the
  back half of the keys near one), low notes on the player's left, with a note particle. The
  keyboard's position is `PIANO_KEYS` in the generator. The piano bench (`BlockPianoBench`) faces
  the way its placer looks, so its sitter faces the keys.
- **Clocks** (`TileEntityResidentialClockRenderer`): the digital clock's red HH:MM (24-hour, the
  world's time) is a string drawn fullbright on its display, made again only when the minute
  changes; the wall clock's two hands are two untextured quads. Where the digital clock stands is
  read from the world at most once a second. Both stop drawing past 32 blocks.
- **Ceiling fan** (`BlockCeilingFan`): runs on redstone -- powered, the light is on and the
  blades turn; unpowered, both are off (the last power is a `TileEntityPowerMemory`'s, as the
  metadata holds facing, light and fan). Between changes a click steps off, fan, fan and light,
  light. While it runs the blockstate leaves the blades out and `TileEntityCeilingFanRenderer`
  draws the very same baked quads turning (found as the quads the still fan has and the running
  one does not); a few dozen quads a fan, only while it runs.
- **Fireplace** (`BlockFireplace`): flint and steel lights it, an empty hand lights it or puts it
  out, and a change of redstone power does either; lit, the animated flame and the glowing embers
  are swapped in, it gives light 13, sends up flame and smoke particles and now and then crackles.
  The fire is drawn only: it sets nothing alight.
- **Lamps and candles**: `BlockKitchenLight` and `BlockCounterLight` (and so the kitchen and
  office lights, the floor and table lamps and `BlockCandle`) now follow redstone
  (`LampSwitching`: `powered`, stored, and only a change of power switches them). Candles puff a
  wisp of smoke; their flame is drawn.
- **Light switch** (`BlockLightSwitch`): a lever on the wall (it powers what it is on and beside).
  It can also be linked to one block (`SwitchLinks`, `ItemLightSwitch`): with the switch in hand,
  right-click a block that switches with redstone (this module's `ISwitchable` blocks, Core's
  powered blocks, vanilla's lamp, doors, trapdoors, gates, pistons, dispensers, note blocks, TNT,
  powered rails, hoppers, wire, repeaters and comparators) to link it, sneak-right-click the air
  or any other block to clear it, then place the switch anywhere within 32 blocks in the same
  dimension (`TileEntityLightSwitch` keeps the link; a sneak-right-click with an empty hand says
  what it is linked to). The link is checked as the switch is placed: the target must still be
  such a block, and the player must be allowed to build there (vanilla's checks and a place event,
  so a land claim can refuse). After that anyone may work the switch, as with redstone. Switched
  on, it puts a hidden relay (`BlockSwitchRelay`, in the hidden
  tab: invisible, no box, not breakable by a player, replaceable by a placed block) in a free
  cell beside the linked block, which powers that block alone, weakly and strongly, as a lever
  its wall; switched off or broken, it takes the relay away. A relay removes itself when the
  block it powers goes, or when a neighbour changes and its switch is gone, off or linked
  elsewhere. Nothing ticks. That is what lets it drive a vanilla redstone lamp or door as well as
  this module's lamps: every block reads power from its neighbours.
- **Doorbell** (`BlockDoorbell`): pressed, it rings a synthesised two-note chime and gives a
  one-second redstone pulse, as a stone button does.
- The rest: photo frames and wall art (`BlockLivingDecor`, and the wide art on
  `BlockResidentialWide`), house plants in pots (counter pieces, cutout; a hanging plant), door
  mats (`BlockRug` in coir and rubber), and the storage crate (a `BlockResidentialStorage` of 27
  slots).

The tab's last section, outdoor and backyard, is drawn by `gen_furniture_outdoor.py` (textures
and models under `furniture/outdoor/`), its new classes in the `furniture.outdoor` package. None
of it repeats the Parks module (benches, picnic tables, bins, playground, fountains, planters):
this is a house's own patio and garden.

- **Patio.** The patio table is a `BlockDiningTable` with a slatted top (teak or powder-coated
  black), joining into any rectangle; chairs and Adirondack chairs sit on Core's seat. The sun
  lounger (`BlockSunLounger`) is two blocks long on `WidePieces`, its backrest raised at the end
  it was placed from; a click on either block sits you just past the backrest's hinge, looking
  to the foot. The outdoor sofa and corner are `BlockSofa` and `BlockSofaCorner` with their own
  teak-framed models, joining and turning corners as the living room's do (an inside corner is
  the outdoor corner block's body mirrored, `OSOFA_INNER`), never joining an indoor sofa; outdoor rugs are `BlockRug`s.
- **Umbrellas.** `BlockPatioUmbrella` is a `BlockResidentialTall` on a weighted base, its square
  canopy 2.25 m across with its edge at 2.05 m; `BlockTableUmbrella` is one block set on a patio
  table, its pole drawn down through the table top to a base on the ground and its canopy at the
  same height. A click opens or furls either (`open`, stored; the free-standing one's in both
  blocks). A canopy panel at 22.5 degrees is laid as strips that narrow toward the top, since a
  JSON element cannot be both tilted and turned: from above and below they read as one pyramid.
- **Grills** (`BlockOutdoorGrill`, a `BlockBuiltInAppliance` in no run, `OutdoorAppliances`):
  both cook from the oven's recipe book on the appliance framework and sizzle while they cook,
  the seam under the lid glowing and smoke rising from the vent. The gas grill needs nothing but
  food (6 s); the charcoal kettle grill burns furnace fuel from its third slot (8 s).
- **Fire pits** (`BlockFirePit`, stone ring or steel bowl) light as the fireplace does: flint and
  steel, an empty hand, or a change of redstone power (`LampSwitching.POWERED`, stored; so a
  light switch works one), with the living room's animated flame and embers swapped in, light
  14, flames, smoke and the quiet crackle. The fire is only drawn. **The chimney stack**
  (`BlockChimney`, a fire pit that gives no light) stacks, drawing its crown and two pots only
  on the top block (`up`, actual state); a click or a change of power on any block lights the
  whole stack, and smoke rises from the pots.
- **The cooler** is a `BlockResidentialStorage` of 18 slots with the refrigerator's seal sounds.
- **Garden.** `BlockPicketFence` (Core's `AbstractBlockFence`) and `BlockPicketGate` (vanilla's
  `BlockFenceGate`, registered as the mod's blocks are) behave as vanilla's: the fence joins
  wooden fences, gates and solid faces, the gate opens away from whoever clicks and on redstone.
  The gate is one picket leaf on its hinges, and the open model is the closed one swung a
  quarter about the hinge (`swing()` in the generator, which carries a turned element's axis
  round with it). `BlockSteppingStones` lies a sixteenth thick like a rug; its blockstate lists
  three layouts each turned four ways, and the game picks one by position, so a path does not
  repeat. `BlockStringLights` is a `BlockResidentialRun` swagged across the top of the block with
  three bulbs, a hook only where the run stops, no collision, light 8 while lit; a click or a
  change of power to any block switches the whole run.
- **Bouncing** (`IBouncy`, `Bounce`). The trampoline (`BlockTrampoline`, a `BlockDiningTable`
  that joins into any rectangle, pad and legs only round the outside), the bounce castle's floor
  and the diving board cancel fall damage and send what lands back up with 0.85 of its speed
  (from `onLanded`, as slime does; sneaking lands dead). A jump off one adds to the bounce it was
  made on (`LivingJumpEvent`, registered by `CsmFurnishings.preInit`, both sides since a
  player's movement is the client's), so jumping each time you land builds up to about six
  blocks; the diving board adds more from its front half, toward the tip. A fall of more than a
  block boings, quietly.
- **The bounce castle** (`BlockBounceCastle`) is three blocks square and two tall, placed and
  broken as one. Its item puts the root in the middle of the floor, one block beyond where the
  player clicked so the doorway faces them, and only where all eighteen blocks are free and
  nobody is in them. The root draws the whole castle (a JSON element may reach -16..32, which is
  just three blocks) and sixteen invisible `BlockBounceCastlePart`s (the hidden tab) fill the
  rest: each stores only its place round the root (`index`, 0 to 15, in the world, not turned),
  reads the castle's facing from the root, and takes its floor, walls and turret boxes from
  `BounceCastleLayout`, whose numbers are the generator's `CASTLE`. The block over the root is
  left empty for bouncing; breaking any part breaks the castle, which drops itself.
- The rest: `BlockDivingBoard` (its board runs out past the block's front), the kiddie pool (sat
  in, on Core's seat), float rings, pet beds, bowls and a litter box (`BlockLivingDecor`), a cat
  tree (`BlockResidentialTall`), the hose reel (`BlockHoseReel`, an `IWaterTap`: a bucket or a
  bottle held to its tap fills, and a water appliance beside it is plumbed) and the outdoor wall
  light (`BlockKitchenLight`, a gooseneck barn light; the Lighting module already has carriage
  lantern sconces).

Every storage block implements `IResidentialStorage` (slots, where the slots are, open and close
sounds), shares `ResidentialStorageHelper` and the one storage screen, and sounds its doors when
the first player opens it and the last closes it.

Finishes are separate blocks (`_oak`, `_walnut`, `_white`; fabrics `_charcoal`, `_navy`,
`_oatmeal`, `_red`; appliances `_stainless`, `_white`; bathroom fittings `_white` porcelain or
`_chrome`). Countertops: dark granite on oak, light
quartz on walnut and white, speckled tan granite on cherry. Cherry (`_cherry`) is the kitchen
generator's own finish, not the living room's: the base, wall and buffet cabinets, island, sink,
cooktop cabinet and bathroom vanity come in it, so a granite top is a cherry block, and nothing
else does. A finish id is one word, because `getFinish()` is the last word of the registry name
(a sofa corner block joins sofas of its kind in any fabric; the island and the other straight
runs join only within a finish). The armchair, sofa and sofa
corner also come in brown leather (`_leather`, `UPHOLSTERY` in the residential generator, kept
out of `FABRICS` so beds and desk chairs do not get it); the single, double and king beds also
in forest green (`_forest`) and in white bedding with a forest-green cross-pattern throw over
the foot (`_forest_throw`, its own base models with the throw drawn in, `BED_THROWS`); and the
rugs in a blue Southwest pattern (`rug_southwest`).

**The lodge set** (`gen_furniture_lodge.py`, `furniture/lodge/`, the end of the Residential tab;
#331), for a mountain lodge or a hotel's lobby, lounge and breakfast room. No new Java: each
piece is an existing Residential class.

- **Hanging canoe** (`hanging_canoe_cedar`, `_green`): a `BlockResidentialRun` hung in the block
  under a ceiling. Canoes side by side facing the same way join into one long canoe (a lodge's
  is eight to ten blocks); a bow is drawn where the run stops at either end, a rope sling round
  the hull just inside each bow, and a run of one is a short canoe with two bows (`solo`). The
  bows step in and up in three lengths to a stem, the hull's ends closed only there.
- **Antler chandelier** and **drum pendant** (`BlockKitchenLight`: placed lit, a click or
  redstone switches them, the lit texture swapped by the blockstate). The chandelier is eight
  antlers on an iron hub, four tilted 22.5 degrees up and four level on the diagonals, a candle
  on each tip. The pendant's octagonal wrought-iron ring is three blocks across, drawn by its one
  block from -16 to 32 on eight spokes, its alabaster bowl lit; its box is only the rod and
  bowl, and its item model is scaled down to fit a slot. They are here and not in Lighting
  because they are lodge furnishings first, as the table lamps are.
- **Wall pieces** (`BlockLivingDecor`, against the wall behind): crossed snowshoes (a cutout
  teardrop frame and lacing, two panels crossed at 22.5 degrees each way, the whole texture on
  each), crossed wooden skis with curled tips, and a framed trout print.
- **Counter pieces** (`BlockCounterPiece`, standing on whatever is under them, drawn once per
  `SurfaceRest`): a bronze horse, standing and rearing (body, neck, head and forelegs turned 45
  degrees about the hindquarters), on a black plinth; a buffet sneeze guard (chrome posts, a
  glass shelf and a front pane leaning towards the customer, translucent, so a run of them along
  a counter reads as one guard); and a glass beverage dispenser, orange juice or water.
- The louvred buffet cabinet is a kitchen base run (`kitchen_louvred_cabinet_*`, in every
  kitchen finish), so it joins the other base cabinets under one top; in cherry its top is the
  tan granite. The plan for the rest of the round-out (bedroom, kitchen, bath, office,
outdoor, working appliances) aims at parity with other furniture mods.

## Commercial & Office

The Commercial & Office tab (`CsmTabCommercialOffice`, `tabcommercialoffice`) holds the furniture
of offices, schools and studios, drawn by `gen_furniture_office.py` (textures and models under
`furniture/office/`), in the `furniture.office` package and on the Residential classes:

- **Desks.** Office desks and desks with a drawer pedestal are `BlockOfficeDesk`s (a
  `BlockKitchenRun` on a line of its own, `KitchenLine.DESK`): any desk joins any other, plain
  or with a pedestal, in any laminate, into one desktop, a T-leg only where the run stops (the
  pedestal holds 18 slots with drawer sounds, the plain desk none). They turn L and T corners by
  themselves, as stairs do (#428): one actual-state property, `shape` (Core's `CsmRunShape`, from
  `CsmRunCorners`, see "Runs that turn corners" in `BLOCK_AND_ITEM_BASE_CLASSES.md`). A desk with
  another behind it facing across it is an outside corner: the desktop and the rail under its
  front wrap round the outside of the L, the modesty panels meet in the back corner and a leg
  stands under the outside corner (`outer`, from the body by `outer_corner`). One with another in
  front facing across it is an inside corner, the L-desk corner's blind corner (`inner`, the
  mirror image of `DESK_BLIND`). The corners turning left are the mirror images (`outer_left`,
  `inner_left`), and a corner is the plain desk's whichever desk it is: the pedestal stays on the
  straight blocks. The L-desk corner (`office_desk_corner_*`) is still a `BlockKitchenCorner` on
  the same line (its constructor takes the line, box, slots and front): with runs on both open
  sides it is the L, a modesty panel along both backs and a leg in the back corner, and it turns
  only a run of its own laminate. A desk beside one that takes its run counts that side as joined
  (no T-leg against it), and takes the corner's run in turn only on a side its shape joins
  (`BlockKitchenRun#acceptsRun(world, pos, ...)`). The reception desk is a `BlockReceptionDesk`
  on `KitchenLine.RECEPTION`: a transaction counter a block high over the front panel, the work
  surface behind at desk height and a drawer bank (9 slots) facing the receptionist, side panels
  only at the ends. It joins any reception desk in any laminate and turns corners the same way,
  with one `shape` property: the counter, its band and the front panel wrap round the outside of
  an L (`outer`, `RECEPTION_OUTER`) or the two counters meet inside it (`inner`,
  `RECEPTION_INNER`), and their mirror images turn left. Only the facing is stored for both, as
  before (the reception desk kept `corner`, `left` and `right`, the desks `left` and `right`, all
  actual state), so old worlds load unchanged. State counts: the reception desk 48 before (facing,
  left, right, corner) and 48 now (facing x 12 shapes); the desks 16 before and 48 now. The
  teacher's desk is a double-pedestal `BlockResidentialStorage` (18), a freestanding desk that
  joins nothing. Desks, pedestals, corners and the teacher's desk are a table's height in
  `SurfaceRest` (TABLE), so the things on a desk rest on them. So is a reception desk: what is set
  on it drops past the counter onto the receptionist's work surface (12/16), as a front desk's
  computer and phone sit, wherever in the block it is set. The service desk and pharmacy
  counters, on the same line but `BlockStoreCounter`s (Market & Store), keep their pieces on the
  counter top (FLOOR), and neither joins the reception desk.
- **Other modules' desk pieces rest on these surfaces too.** `CsmFurnishings` registers
  `SurfaceRest.under(world, pos).getDrop()` with Core's `CsmSurfaceRest`; the Technology module's
  desk devices, monitors, computers and radios implement Core's `ICsmSurfaceRested` and are drawn
  down by it through `getOffset` (no block state), their box with them, onto every surface this
  module's own pieces rest on, at the same height: office desks and tables, countertops, the
  reception desk's work surface. Neither module depends on the other. (Until #396 they stood at
  the bottom of their block on every desk, by an earlier choice the user then reversed.)
- The filing cabinet is a `BlockResidentialTall` (1.3 m, four drawers, 27 slots, drawer sounds).
  The office shelving is a `BlockBookcaseRun` whose part models are the living room's bookcase
  with binders for books; it shares the bookcase's class, parts and rules, so it stacks and turns
  L and T corners as the bookcase does (#428), joining office shelving in any laminate. The conference table is a `BlockDiningTable` with its own top and steel legs.
- **Cubicle panels** (`BlockCubiclePanel`, full and half height, three fabrics) join like a fence
  but thin: each side is `panel` (towards another panel or a solid wall), `end` (the panel runs to
  the block's edge and stops in an end post) or `none`, all actual state. A post stands in the
  middle only where two sides at right angles are `panel` (the multipart asks with an `OR`), so a
  straight run has none and posts appear only at ends and corners; a run's last block is carried
  to its edge. A lone panel stands across the way it was placed (`along_x`, stored). A full panel
  with a panel on it drops its top cap (`up`), so a half on a full reads as one 1.5 m panel.
  Right-clicking a panel's face with an empty hand hangs a shelf on it (`shelf`, stored: the
  world side), again takes it down.
- **Cubicle panels with a name** (`BlockCubiclePanelNamed`, a `BlockCubiclePanel` subclass, full
  height, the three fabrics): one with a slide-in nameplate in a satin aluminium holder (name and
  title, 11 x 4 sixteenths) and one with a larger sign in a black frame (name, title, and the
  department reversed out of a dark band; 13 x 9 sixteenths), `CubicleSignStyle`. They replace a
  vanilla sign stuck on a post: the plate is part of the panel, so it joins, stacks and turns
  corners with the plain panels. The plate is on the face toward whoever placed it (`facing`,
  stored), so placing it from the aisle puts the name on the aisle side; alone it stands across
  that view as a plain panel does. The sign widens to a block and a half (`wide`, actual state,
  a quarter block over each neighbour) where a full-height plain panel runs on from it on both
  sides; that is the size that reads across an aisle, since a name of a dozen letters is limited
  by the insert's width, not its height. Put the sign one block in from the opening to get it.
  The holder and blank insert are the baked model (`plate`, and `plate_wide` for the sign, per
  facing; the parts past the block's sides carry explicit UVs); only the words are drawn, by
  `TileEntityCubicleNamePlateRenderer` from `TileEntityCubicleNamePlate` (up to 24 printable
  ASCII characters a line, NBT `l1`..`l3`, condensed rather than shrunk when a line outgrows the
  insert, nothing drawn past 32 blocks or for a blank plate, `getBakedModelKey` 0 so an edit never
  rebuilds the chunk; `wide` read from the world at most once a second and kept on the tile
  entity). The print is the game's own font: CSM's Highway Gothic ships in the Roads module, which
  Furniture & Novelties does not require. Right-click the plate with an empty hand, or sneak-click
  anywhere on the panel, to open `CubicleNamePlateGui` (GUI id 45); every keystroke goes as a
  `CubicleNamePlatePacket` that the server applies only within reach and where the player may edit
  blocks. The face behind the plate still takes a shelf (`shelf`, a boolean here). Meta: facing
  index, shelf bit 4. The plate stands on the lower panel of a 1.5 m wall at about desk height, or
  on the upper one of a two-metre wall at eye height, whichever layer it is placed as. The insert
  is set 0.25 px into its holder at z 6.5, clear of the corner post's face at 6.75 (an insert
  within 0.2 of it is moved by `model_depth.py`, which once pushed it in front of the print);
  `CubicleSignStyle` repeats the generator's `NAMED_STYLES` numbers, so change both together.
- **Seating** on Core's `EntityCsmSeat`: the task, guest, conference and gaming chairs
  (`BlockResidentialFurniture`) and the waiting-room bench (`BlockWaitingBench`, a
  `BlockResidentialRun`: a seat in every block on one beam, legs and arms at the ends); the school
  desk and chair sits too, facing its desk top. The waiting bench joins any waiting bench in any
  fabric and turns L and T corners by itself as the desks do (one `shape` property, 16 states
  before, 48 now; only the facing stored): an inside corner, as benches meet round the walls of a
  waiting room, has the other row's seat and back run through and its own butt against them
  (`inner_corner`); an outside corner has the backs meet behind it (`outer_corner`). A corner is
  still a seat, facing the bench's way, and its box covers the whole block across at the bench's
  height. Benches back to back stay two rows.
- **Boards**: the whiteboard, chalkboard and cork board are `BlockWallBoard`s (a
  `BlockResidentialRun` that also knows `up` and `down`, the same board facing the same way above
  and below; all four actual state, nothing stored, so boards placed before keep their metadata
  and simply join). A board of any width and height reads as one: the frame is drawn only round
  its outside (the top rail where nothing is above, the bottom rail and the tray only along the
  bottom row, a side stile only where the run stops, reaching on up or down where the board goes
  on), and the surface runs to the block's edge wherever the board continues, so it is one sheet.
  The surface and the stile are each written four ways (`surface`, `surface_u`, `surface_d`,
  `surface_ud`), one element each, rather than built of bands, so there is no seam inside a
  block either; the whiteboard and chalkboard textures repeat exactly in their size so there is
  none between blocks. A board alone draws exactly what the old one-block board did. The markers
  or chalk (a `tools` part) lie on the tray at the bottom row's right-hand end. The cork board's
  surface has three drawings of pinned notes and the multipart's `apply` lists all three, so the
  game picks one for each block by its position and a big board does not repeat; the box grows to
  the block's top or bottom where the board goes on. 64 states (facing x four joins), every one a
  multipart of shared parts.
- The projector screen, the streamer's green screen and the **pull-down map** are
  `BlockFoldingFixture`s (click to let it down or roll it up); the map is an invented world in
  pastel political colours on a 64 px sheet drawn squashed to its 14 x 24 face, rolled on a roller
  in brackets with a slat and a pull ring. Lockers are `BlockCloset`s (two blocks tall, joining
  into a row, 9 slots each) with the locker door sounds. They turn no corner: a row of lockers
  keeps its end panels (#428).
- **School**: the tablet-arm desk (the stacking chair with a writing tablet on an arm at the
  sitter's right and a wire book rack) and the stacking classroom chair (a moulded seat and back
  with a hand slot, on steel tube) are `BlockResidentialFurniture` seats. The lectern (reading desk
  sloping down to the speaker, 1.2 m at its back edge, open with a shelf on the speaker's side)
  and the podium (wider, a raised panel to the audience, a gooseneck microphone) face whoever
  places them, so the speaker stands on the placing side; their slope is one element turned
  22.5 degrees. The trophy case (`BlockTrophyCase`, a `BlockCloset`, glass-fronted as the coolers
  are, 18 slots in its cupboard) joins into a row with glass sides only at its ends, and turns no
  corner (a glass case keeps its ends, #428); its
  trophies (cups, figures, plaques) are a part drawn two ways that the multipart picks between by
  position, as the cork board's notes are. The desk globe is a counter piece; the wall pencil
  sharpener a `BlockBathroomFixture` that grinds (`pencil_sharpener`, synthesised); the classroom
  flag hangs on a bracket with its staff leaning out from the wall at 45 degrees, a US-style flag
  (stars and stripes, no emblem) flying from it.
- **Classroom AV**: the ceiling projector is a `BlockKitchenLight` hanging from a drop pole (a click
  or redstone switches it, its lens a disc the blockstate swaps between dark glass and lit, light
  6). The overhead projector is a `BlockCounterLight` (its Fresnel stage and the head's window lit
  by `glow`, light 8) that stands on a desk, a table or the AV cart, a plain fixture whose top shelf
  is a table's height in `SurfaceRest`.
- **The cafeteria table** (`BlockCafeteriaTable`, a `BlockResidentialWide`): the mobile fold-up
  table with eight round stools on its frame, two blocks long, drawn whole and cut at the block
  line; it folds at the middle, where it stands on two casters. A click sits the player on the
  stool nearest the point clicked, on their side of the table, facing across it (each stool its
  own occupancy box, so eight can sit). Its top is a table's height in `SurfaceRest`.
- **On the desk**: `BlockCounterPiece`s (the computer tower, desk phone (beeps), fax (whirs),
  pen holder, paper tray) and `BlockCounterLight`, a counter piece that switches on and off on a
  click (`lit`, stored; the `glow` texture swapped, and light given while on): the desktop
  computer's and the retro computer's screens, the laptop, the desk lamp. The ring light is a
  `BlockKitchenLight`; the studio camera a plain fixture.
- **The copier** (`BlockBuiltInAppliance` with `OfficeAppliances.COPIER`) copies written books on
  the appliance framework. The framework gained a *supply* slot for it: `ApplianceSpec.supply`
  names what the third slot takes (here a book and quill, with a hint shown over the empty slot)
  and each cycle uses one up; and `ApplianceRecipe.consumesInput()` lets a recipe keep its input.
  So the original stays in the input, each copy (the crafting table's rules: an original makes a
  copy of the original, that a copy of a copy, which cannot be copied) goes to the output and uses
  a book and quill, 5 s each. A written book does not stack, so it makes one copy and waits for it
  to be taken; a hopper under it takes each as it comes.

Laminates are separate blocks: `_white` (white laminate on a white frame), `_grey` (a light grey
laminate on a dark frame) and `_walnut`; seating in `_charcoal`, `_navy` and `_red`; cubicle
panels (plain, half, with a nameplate, with a sign) in `_charcoal`, `_navy` and `_oatmeal`;
the school's plastic in `_blue`, `_red` and `_charcoal`, its wood in `_oak` and `_walnut`. The
tab is priced by `OfficeFabricatorRules` (registered by `CsmFurnishings.preInit`, mirrored in
`audit_fabricator_costs.py`); a panel with a nameplate or sign costs a plain panel's wool and
steel plus a paper for its insert. Its display name ends in "Nameplate", not "Name Plate":
Core's mounting-hardware rule prices anything whose English name ends in "plate" as a bracket.

## Market & Store

The Market & Store tab (`CsmTabMarketStore`, `tabmarketstore`, order 26) holds a grocery store and
a shop floor, drawn by `gen_furniture_market.py` (textures and models under `furniture/market/`),
in the `furniture.market` package and on the Residential classes. The produce crates moved to it
from the Furniture tab, and the Verifone MX915 from the Technology module (below); both kept their
classes' registry names, so placed ones load as they were.

The tab's working shops (shop gondola and end cap, wall shelf, display case, cooler, vending
machine; the `Shops` group of the generator, package `furniture.market.shop`) sell the real item
put in them, so their shelves are drawn bare and a renderer stands the goods on them. Everything
about them is in `SHOP_SYSTEM.md`.

- **Stock is art, not contents.** What is on a shelf or behind glass is part of the model: each
  kind of stock is a 32 px sheet of four product columns (cans in tiers, bottles, cereal boxes,
  crisp bags, jugs, spray bottles, kitchen roll, cartons, shampoo, ice cream tubs, frozen meals,
  milk, yoghurt, cheese, sweets, loaves and pastries) drawn standing on the sheet's bottom at
  their true height, and a second sheet of their tops. A shelf's `stock_row` lays groups four
  pixels wide across it, each group one column as tall as its product, its front set a little in
  or out so the groups read apart. The packaging is invented: colours and shapes, no names.
  Cutout texels (a bottle's neck, the gap between cans) show the shelf behind.
- **Refrigerated displays.** `BlockDisplayCooler` (a `BlockCloset`: two blocks tall, joining into
  a line, 27 slots in the lower half, the refrigerator's door sounds) is the glass-door reach-in
  cooler and freezer and the open multideck dairy case. A cooler's mullion is drawn half in each
  block, so a line of doors has one between each pair; its door is a translucent pane (see
  "Glass and the stock behind it" below). `BlockDisplayCase` (a `BlockResidentialStorage` run,
  27 slots) is the island freezer (sliding glass lids, stock lying flat, double-sided), the ice
  cream dipping cabinet and the deli case (curved glass: three facets at 0, 22.5 and 45 degrees,
  since an element turns only by 22.5, and a flat top back to a light canopy over the server's
  side; the end glass steps back with the curve) and the bakery case (straight glass on an oak
  base, two tiers). All are lit when placed (`LIT`, light 10): a sneaking click with an empty
  hand switches them, and so does a change of redstone power (`LampSwitching`; they are
  `ISwitchable`, so a linked light switch works them). Either switches the display and the
  displays joined to it in its line, up to five (`DisplayLine.REACH`, taken alternately from each
  side, so a switch at the end of a row works the next four and one in the middle two either
  way); a longer row takes a second switch, and the cap keeps one change of power from walking an
  arbitrarily long row. Only the switched display records the power, so the others switching sets
  off nothing further. The one-block case keeps `LIT` and
  `POWERED` in its metadata; the two-block one keeps `LIT` in both halves and remembers the power
  in its lower half's `TileEntityDisplayCase` (a `TileEntityResidentialStorage` with one more
  flag), its metadata being full. The generator writes each part that has a lamp or a header
  sign twice, lit and unlit (`<part>_on`, `<part>_off`), and the multipart picks by `lit`.
- **Gondola shelving** (`BlockGondola`, a `BlockBookcase` in the cutout layer): a pegboard back at
  +Z, a shelf at the half with a price strip on its edge, stock on it and below it; the base deck
  only at the bottom of a stack, the top cap only at its head, uprights and end panels only at a
  run's ends. It joins and stacks with any gondola, whatever its stock, so canned goods beside
  cereal over snacks is one run; two runs set back to back make an island gondola. Stocked with
  canned goods, cereal, snacks, bottled drinks, household, health and beauty, toys, books and
  magazines, school and office, electronics accessories, home goods, kitchen, sports and luggage,
  pet supplies, or empty (the last eight departments are drawn as small pictures, `_good`). A stock
  group's side on the block's edge is left off: an end panel covers it there, and the next
  block's stock continues it anywhere else.
- **Double-sided gondola** (`BlockGondolaDouble`, `gondola_double_*`, every stock the gondola has):
  an island one block thick, the pegboard down its middle and the same stock on both faces. The
  generator draws one half (`double_parts`) and the multipart draws each part twice, the second
  half a turn round with `left` and `right` swapped (`both_sides`). It joins and stacks with other
  double-sided gondolas facing either way along the row, never with one-sided ones, whose back is
  at the block's edge (`BlockGondola.joins`).
- **Produce.** `BlockMarketRun` is a `BlockResidentialStorage` run that joins any block of its
  *group*, not only itself. The produce stand (group `produce_stand`) is oak with its bed tilted
  22.5 degrees towards the shopper, the produce crates' own beds (`furniture/produce/bed_*`) on
  it, and a price card on its lip: apples, oranges, lettuce, tomatoes, potatoes and bananas side
  by side are one stand. The bulk bins (translucent: clear fronts) hold nuts and grains or sweets;
  the produce scale hangs from the block above (`BlockBathroomFixture`).
- **Checkout.** The belt counter, the scanner counter and the bagging end are one group,
  `checkout`, so they join into one lane with end panels only where it stops. The belt is an
  animated 32 px texture (four frames, two ticks each, a ridge every eighth of a metre moving a
  texel a frame); the scanner counter's flatbed and tower (its window facing the cashier) beep on
  click (`SCANNER_BEEP`); the bagging end is lower, with a rack of bags, and holds 9 slots.
  `SurfaceRest` knows them: the belt and scanner counters are a countertop's height, the bagging
  end a table's, so counter pieces stand on them. `BlockCashRegister` (a `BlockCounterPiece` with
  a nine-slot drawer, `IResidentialStorage`) is the POS terminal and the old brass register; the
  drawer opens with a synthesised bell and slide (`REGISTER_DRAWER`) and closes with the drawer
  sound. The receipt printer (the copier's sound, faster), the card terminal on its swivel stand
  (the card beep) and the bagging carousel are counter pieces. The self-checkout
  (`BlockMarketTall`, two blocks, its screen and lane light giving light 7 from the upper half)
  beeps on click. The customer service desk is a `BlockStoreCounter` (a `BlockKitchenCabinet`
  on the office's `KitchenLine.RECEPTION`), drawn from the reception desk's own parts in store
  colours with a CUSTOMER SERVICE sign on the block at the run's customer-left end. It joins
  any service desk, blue or red, and turns L and T corners by itself (see the store counters
  below). The candy rack is a wire
  rack of chocolate displays on stepped shelves.
- **The Verifone MX915** (`furniture.market.BlockVerifoneMx915`, `vf915`) moved here from the
  Technology module: the class, its blockstate, its hand-made model and texture (still at
  `models/block/technology/shared_models/verifone_mx_915.json` and
  `textures/blocks/technology/verifone_mx_915.png`, now in this module's tree) and its lang line.
  Its sound, a recording of unknown origin, is replaced by a synthesised two-beep approval under
  the same key (`verifone_mx915`, now `FurnishingsSounds`). Lying flat it now rests on what is
  under it (`REST`, actual state): the generator writes its model dropped to each surface height
  and the blockstate that picks one. The Transit module's fare vending machine still plays the
  same beep on a purchase: it finds `csm:verifone_mx915` by name and plays a note block's chime if
  this module is not installed.
- **Store fixtures**: shopping carts in three colours (wire mesh as a 32 px cutout), the cart
  corral (group `cart_corral`: rails along the run, a closed hoop with a CART RETURN sign at its
  left end, open at its right), shopping basket stacks, the security gate pedestal (chirps on
  click), the magazine rack, and the bottle return machine (`BlockMarketTall`, decorative). The
  aisle sign (`BlockAisleSign`) hangs from the ceiling with its number on both faces: a click
  steps it 1 to 16 and round, a sneaking click steps back; the number lives in a
  `TileEntityAisleSign` (the metadata holds the facing) whose baked-model key is the number, and
  the blockstate swaps the face texture for it.

The tab is priced by `MarketFabricatorRules` (registered by `CsmFurnishings.preInit`, mirrored in
`audit_fabricator_costs.py`): displays are sheet steel and glass with their controls and lights,
gondolas steel, stands and counters timber (the belt with a wiring harness for its motor, the
scanner with an optical sensor), terminals electronics, carts and racks iron; the moved crates
and the Verifone cost what they did in their old tabs.

### Fresh departments

The butcher, fishmonger, bakery, florist and coffee station, drawn by the same generator on the
same classes, so a store's fresh side is built from pieces that already behave like the rest of
the tab.

- **Butcher and seafood cases** (`butcher_case_*`, `seafood_case_*`, white and black) are the
  deli case's section, the same base, curved glass and canopy (`SERVICE_SEGS`), with different
  things on show: trays of steaks, chops, mince, chicken, sausages, ribs, lamb and a roast split
  by the green plastic parsley butchers lay between trays (`meat_trays`, one 32 px sheet of eight
  trays), or an ice bed tilted 22.5 degrees towards the shopper with fish, fillets, shrimp, crab
  and mussels on it (`seafood_ice`). Because the section is the same, `BlockDisplayCase` takes a
  group (`"service_case"`): the deli, butcher and seafood cases join one another in any order and
  one light switch works across them. The deli joined only itself before and now joins the
  group. Each block carries a scale on its top, its display read from both sides.
- **Glass and the stock behind it.** Every glass-fronted piece (the coolers and freezers, the
  dairy and floral coolers, every `BlockDisplayCase`, the bulk bins, the pastry and tobacco
  cases, the lottery dispenser, the trophy case, the shower) is an `ICsmGlassFronted` block:
  only its glass draws in the translucent layer, and the stock, shelves, frame and liner in the
  cutout layer (`CsmGlassLayer`, `CsmGlassLayerModel`). Drawn whole in the translucent layer, the
  stock vanished from some angles: that pass writes no depth and orders faces by their centres,
  so the liner behind the hot food, whose centre sorted nearer, was painted over it. A face is
  glass by its texture's name (`glass`, `glass_*`, `*_glass`), so a new glass texture must be
  named so and every other texture such a block wears must be opaque or fully clear: a
  part-clear pixel in the cutout layer is drawn opaque (the rotisserie clamshell was redrawn as
  an outline for this). `CsmGlassLayerTest` fails the build on a part-clear texture that is not
  named as glass. Nothing to write in a blockstate: the split is made from the textures.
- **Bakery.** The bread rack (`BlockMarketRun`, group `bread_rack`, oak and walnut) is three
  shelves stepping back with a lip each, bagged sliced bread and crusty loaves (the `bread`
  stock) on the outer two and the bakery case's stock on the middle, under a BREAD sign. The
  self-serve pastry case (translucent, group `pastry_case`) has two tiers of muffins, cinnamon
  rolls, cookies, bagels (`pastry`) and doughnuts behind acrylic doors. The hot food case is a
  `BlockDisplayCase` of its own group on the bakery case's straight glass: rotisserie chickens
  in clear clamshells (an outline and clear texels, since the stock is cutout) and foil trays of hot food (`hot_food`) under amber
  heat lamps and a lit HOT FOOD header, switched as the other displays are.
- **The rotisserie oven, the commercial coffee brewer and the fountain drink machine** are
  `BlockCounterAppliance`s on the kitchen's machine framework with specs in `StoreAppliances`.
  The rotisserie roasts raw meat and fish from the air fryer's recipe book, eight at a time and
  half as slow again; the brewer uses the coffee machine's book but takes 32 and its tank lasts
  sixteen cups; the fountain pours a `fountain_drink` (an `ItemResidentialFood` drink, its own
  16 px sprite in `items/market/`, registered in this tab) from sugar and water. The brewer and
  the fountain are plumbed beside a sink like the kitchen's machines. `RUNNING` retextures their
  `glow` (the rotisserie's window, the brewer's lamp, the fountain's LED strip), which is the
  kitchen appliances' pattern.
- **Floral.** The flower bucket stand (`BlockBathroomFixture`, cutout, black metal or oak) holds
  three tiers of galvanised buckets; the floral cooler is a `BlockDisplayCooler`, the reach-in's
  frame (`reach_in_frame()`) over three shelves of buckets, a front row and a back row raised on
  a step, under a lit FRESH FLOWERS header. Each bunch is a crossed pair of planes at 45
  degrees showing a quadrant of `flowers_a` or `flowers_b` (roses, tulips, sunflowers, daisies,
  carnations, lilies, irises, a bouquet wrapped in kraft paper); buckets are octagons.
- **Coffee station.** The self-serve coffee bar (a condiment caddy and a COFFEE sign on its back
  panel) and the cup and lid counter (cups in three sizes, a lid organiser, straws, a bin flap)
  are one group, `drink_station`, so they join into one station with end panels only at its
  ends; both hold nine slots behind their doors. `SurfaceRest` puts the coffee bar at a
  countertop's height, so the brewer, the fountain and the rotisserie stand on it; the cup
  counter's top is full and is not stood on.

The traps:

- **A shared section is a contract.** The deli, butcher and seafood cases meet because their
  bases, glass and canopies are drawn from the same numbers; change one case's section and the
  group still joins it, with a step where they meet. Change `SERVICE_SEGS` for all three or give
  the odd one a group of its own.
- **Nothing a counter piece carries may reach past z 12.5.** The coffee bar's caddy and back
  panel start there, and a piece resting on it is drawn in the block above; the rotisserie was
  first drawn to z 14 and sat in the caddy.
- **Keep a two-block model's rounds off the half line.** `split_tall` cuts an element at y 16 but
  hands a turned element whole to the half its middle is in, so an octagon (two of its four
  rectangles are turned) straddling the line splits into a sliver above and whole rectangles
  below. The floral cooler's back row stands on a 1.75 px step, not 2, so its buckets on the
  middle shelf end at y 15.75.
- **Stock must fit under the shelf above it.** The bread rack's lower shelves have 4.25 px under
  the next shelf's back, so the `bread` sheet's tallest column is 4 px.
- **The rotisserie's glass is painted.** A counter appliance draws in the solid layer, so its
  door cannot be seen through; the spits of chickens are in the window texture, lit and unlit,
  as the oven's window is.
- **The ice bed's sides are open, so a run's ends close them.** It is a turned slab with only
  its top drawn, and the wedge under it once showed through the end glass. The end models carry
  the pan's end (`_ice_bed_end`): the slab's own end, a band turned with it under its slope, and
  a square back a quarter unit further in whose top corner hides behind the slab's end. A
  turned element cannot be mirrored (`mirror_x` refuses), so the seafood case names its right
  end (`SEAFOOD_RIGHT`). A JSON face is a rectangle: fill a triangle with a turned band along
  the slope and a square piece behind it, and keep every corner either behind something or
  under the end panel's top.
- **Atlas.** The departments added 27 sprites, 16 to 32 px except the two headers (64 px, lit
  and unlit: a sprite must be square and FRESH FLOWERS is 52 texels wide in the pixel font),
  and reuse the bakery stock, the reach-in's frame textures, the kitchen's lamps and the
  residential woods; the block atlas went from 95.1% to 95.2% of 8192 x 4096.

### Front of the store

The pharmacy, the tobacco case and the lottery behind the register, the kiosks inside the door
and the merchandisers outside it, drawn by the same generator on classes the tab already had.
(The counters have since moved to their own class, `BlockStoreCounter`, to turn corners.)

- **Pharmacy.** The drop-off and pick-up counters (`pharmacy_dropoff_*`, `pharmacy_pickup_*`,
  teal and walnut) are `BlockStoreCounter`s in the group `pharmacy`, drawn from the reception
  desk's own parts, as the customer service desk is, with one more part on every block but an
  inside corner: a sign on a post at the back of the transaction top reading PRESCRIPTION DROP
  OFF or PICK UP to both sides. The group makes the drop-off and pick-up counters of any finish
  one counter in any order. The shelf wall behind (`BlockMarketRun`,
  group `pharmacy_shelf`) is three open shelves of generic cartons and pill bottles (the
  `pharmacy` and `pharmacy_b` stock) on a back panel, with no top or base of its own, so blocks
  stacked on one another are one wall; its end panels come only at a run's ends. The PHARMACY
  and PRIVATE CONSULTATION signs hang from the ceiling like the aisle sign, printed both sides.
  **No red cross anywhere:** it is a protected emblem, so the pharmacy has an Rx and a
  two-tone capsule.
- **Tobacco and lottery.** The tobacco case (`BlockMarketRun`, group `tobacco_case`, black and
  walnut, 9 slots, translucent) hangs on the wall behind the register: its model fills the back
  seven pixels of its block, three rows of plain packs in colour bands behind two sliding
  smoked-glass doors. WE CHECK ID, 21 AND OVER is on the frieze of the run's end on the
  shopper's left. The lottery is an invented one, LUCKY CITY LOTTERY: the ticket dispenser (a
  translucent `BlockCounterPiece`) shows four scratch games (a seven, a clover, a star, a coin)
  hanging from their slots behind a clear front, and the terminal has a play-slip reader, the
  clerk's screen tilted towards the back and a jackpot display on a post; it prints (the
  copier's sound, faster) on click. Both rest on counters.
- **Outdoor merchandisers.** The ice merchandiser (`BlockMarketRun`, group
  `ice_merchandiser`, white and blue, 27 slots behind the refrigerator's door sounds) is an
  insulated chest 1.25 m high whose door reads CITY ICE (invented). It is not lit: real ones
  mostly are not, and a lit one would need the display cases' `LIT` and `POWERED`. The propane
  exchange cage (group `propane_cage`, cutout) holds two tiers of cylinders, each an octagon
  with its collar and valve, behind grey mesh; its mullions are drawn half in each block, as the
  reach-in's are, so a run of cages has a door each. The firewood rack (group `firewood_rack`)
  holds eight wrapped bundles on a black steel rack.
- **Kiosks** (`BlockMarketTall`, two blocks, the upper half giving light 7): a coin counting
  kiosk with a coin tray on a ledge, a photo printing kiosk with a tilted touchscreen over its
  print tray, and a movie rental kiosk with four invented films' posters and a disc slot. None
  wears a brand, and none looks like one: generic headers (COIN COUNTER, PHOTO PRINTS, MOVIES),
  colours chosen away from the real kiosks'. CSM has no currency item, so the coin counter
  counts nothing; the kiosks beep or print on click and are otherwise decorative.
- **Pricing** (`MarketFabricatorRules` and its mirror): the pharmacy counters as the service
  desk with a sign blank, the shelf wall as a gondola, the signs a sign blank each, the tobacco
  case timber and glass, the dispenser glass and paper, the terminal electronics and paper, the
  ice chest the island freezer without its glass, the cage and the rack iron (the rack with two
  logs), the kiosks sheet steel with a control board and LEDs.

The traps:

- **A sign is a band of a shared sheet, and its panel must be 4:1.** Every sign of these
  families (twelve of them) is one of the four bands, 64 x 16 texels, of the three 64 px
  sheets in `SIGNS` (`store_signs_a` to `_c`), picked by the model's UV. A panel of any other
  shape stretches its letters; `sign_panel` and `sign_print` take the band's number, so a new
  sign takes a free band or a new sheet, never a re-order of the existing bands, which would
  change the models that point at them.
- **A run's left and right are the block's own.** `LEFT` and `RIGHT` are seen from behind the
  block, looking out of its front, so the shopper sees them swapped: the tobacco case's sign is
  on its `right` end part to stand on the shopper's left. (The cart corral's "left end" is on
  the shopper's right.)
- **The store counters turn corners by themselves (#428).** `BlockStoreCounter` keeps one
  actual-state property, `shape` (Core's `CsmRunShape`: `single`, `end_left`, `end_right`,
  `straight`, `outer_left`/`outer_right`, `inner_left`/`inner_right`, each corner with an `_end`
  form), worked out by `CsmRunCorners` from its neighbours as stairs pick theirs: a counter
  behind it facing across makes it an outer corner (the front wraps round the outside of the
  L), one in front facing across an inner corner (the fronts meet inside the L); a counter
  facing the other way, beside or behind, is never joined. The multipart picks the reception
  desk's body and end panels, its `outer` and `inner` corner pieces for a corner turning right,
  and their mirror images (`outer_left`, `inner_left`, base models only in the office
  generator) for one turning left, all at the block's own facing. The `_end` forms add the end
  panel on the corner's own side (a short L). The service desk's sign comes on `single`,
  `end_right` and `outer_left_end` (an inner corner has no front there); the pharmacy's post on
  every shape but an inner corner, whose top is only the corner's. A corner's box fills the
  block; a straight piece keeps the counter's 15/16. Only the facing is stored, as before, so a
  world saved when these were plain cabinets loads unchanged.
- **The store fixtures that turn corners (#428).** `BlockMarketCornerRun` is a
  `BlockMarketRun` with the same one `shape` property in place of `left` and `right`, joining
  its group as before (a coffee bar and a cup counter are one station, oak and walnut bread racks
  one rack): the coffee bar and cup counter, the bread racks, the pastry cases, the bulk bins,
  the seasonal and folded clothes tables, and along a wall the pharmacy shelf wall and the
  tobacco cases (an inside corner where two walls meet, an outside one round a wall's corner).
  The generator cuts each group's corner pieces from its body (`corner_pieces`): every element
  that runs the block's width (the carcass, the shelves, the tops, the glass) is cut and turned
  by the office's `outer_corner` and `inner_corner`, and each group of touching elements that
  does not (a stock column, a bin with its front, lid and scoop, a stack of folded tees) stays
  whole on whichever run it fits on, untouched on the block's own run or turned a quarter onto
  the other, and is left out where it would be cut or would meet the other run's. A turned
  element keeps the texture window it showed, its top turned with it (a face `rotation`), so a
  picture of stock stays the same picture. The coffee station's corner is its counter alone
  (`DRINK_CORNER`), the same whichever block turns it; the tobacco case's has one smoked pane
  across it (`TOBACCO_CORNER`) for the two sliding doors and their stile. The mirror images
  (`outer_left`, `inner_left`) keep each face's window, so a sign still reads the right way
  round. A corner's box covers both runs of its L at the fixture's own depth and height (a
  counter's fills the block, a wall shelf's outside corner is the quarter behind it); 16 states
  before, 48 now, only the facing stored. Straight on purpose: the checkout lane (a belt that
  cannot turn, ending in the bagging counter), the produce stands (a tilted bed, whose turned
  copy would be a hip no box can mitre), the clothes rail (a rolling rack on two end stands),
  the ice merchandiser, propane cage, firewood rack and cart corral (free-standing units set
  side by side, never wrapped round a corner), the gondolas and end caps (a gondola run ends in
  an end cap), the curved-glass display cases and the glass-door coolers (#428's rule), and the
  shops' wall shelf, display case and the pawn counter: the shop's goods are drawn by its
  renderer at the straight shelf's places, which a corner would leave floating, and the display
  case and pawn counter are the deli case's section with its curved glass, joining the deli,
  butcher and seafood cases.
- **The store counters no longer join the office's reception desk.** Cabinets used to join by
  line and finish, so a walnut pharmacy counter ran on into a walnut reception desk. A
  `BlockStoreCounter` joins only store counters (its kind in any colour, its group), and answers
  `acceptsRun` false, so no other cabinet runs on through it.
- **A piece on a pharmacy counter meets its sign post.** `SurfaceRest` puts a counter piece on
  the transaction top (the block above, at `FLOOR`), where the post stands at z 4.1 to 4.9.
- **The cage's colours are chosen for contrast.** White cylinders behind white mesh vanished
  in the first preview; the cage is grey and its mesh (`mesh_cage`) a wire every 12 cm, so the
  cylinders read through it. The back row has no collars, being hidden by the front one.
- **Atlas.** The families added 25 sprites, 16 to 64 px (the three sign sheets are the only
  64 px ones), and reuse the store's plastics, steels, glass, woods and price strip; the block
  atlas went from 95.2% to 95.3% of 8192 x 4096.
- **Memory.** `/csm memstats`: the 18 blocks have 264 states, 99 model locations (one per
  multipart block, 28 for each counter piece's rests) and about 5,300 baked quads, 1.0 MB in
  all. The two heaviest are the lottery dispenser (1,232 quads over its seven rests) and the
  propane cage (1,167 quads: twelve cylinders of octagons); every other block is under 80 KB.

### Merchandising and fixtures

The things a store puts on its floor between the fixtures: end caps and pallets, signs and tags,
bins and seasonal tables, and a small apparel corner. Three new classes (the department sign,
its tile entity and the fitting room) and one new property (the gondola's tags); everything else
is on the classes the tab already had.

- **End caps** (`end_cap_*`, stocked every way the gondola is) close the end of a gondola run:
  placed against a run's end and facing out, a pegboard back against the run and deeper shelves
  (stock about 11 px deep against the gondola's 8) with the gondola's price strips, a base deck and a
  WEEKLY SPECIAL header on posts over the head of a stack. They are `BlockGondola`s drawn
  differently, so they join and stack with one another exactly as gondolas do (two side by side
  close an island's end as one end cap; a header stands over each), and a run turned their way
  joins them. They carry the tags below, a yellow price tag rather than the red one.
- **Shelf tags and talkers.** A click with an empty hand on a gondola or an end cap hangs red
  SALE tags (yellow price tags on an end cap) under its price strips, a second click adds a shelf
  talker (a starburst card on a clear arm standing square to the shelf, out into the aisle, so a
  shopper walking the aisle sees it), a third takes both off; a sneaking click steps back.
  `BlockGondola.TAGS` (`ShelfTags`: `none`, `sale`, `talker`) is stored in the two bits above the
  facing, and the multipart draws the tags on the shelf strip and on the deck strip or, stacked,
  the bottom strip. The cards, tags and the standing signs' cards share one 64 px sheet,
  `store_cards`, quartered.
- **Pallet stacks** (`pallet_stack_drinks`, `_water`, `_paper`, `BlockBathroomFixture` in the new
  `FixtureMaterial.WOOD`) are a timber pallet and a load in courses (printed cases, trays of
  bottles, bulk kitchen roll) under a stretch wrap's sheen. One model, retextured. Placed on one
  another they are a double-stacked pallet.
- **Bargain bins.** The wire bargain bin on castors and the cardboard SPECIAL BUY dump bin are
  heaped with odds and ends (`jumble`, one 32 px texture used for the heap and the four things
  poking out of it at 22.5 degrees).
- **Seasonal display tables** (`seasonal_table_summer`, `_harvest`, `_winter`, `BlockMarketRun`,
  group `seasonal_table`) are a skirted table and a riser of generic seasonal goods: beach balls,
  sun cream, pails and sandals; pumpkins, gourds, candles and cider; gifts, candles and tins. The
  season's sign stands over the run's end on the shopper's left. One model, retextured: the skirt,
  the goods' sheet and the sign's sheet.
- **The checkout's candy strip** (`checkout_candy_*`, grey and walnut) is a checkout counter of
  group `checkout`, so it joins the belt, scanner and bagging counters into one lane; its top is
  plain and its customer side carries a wire strip of gum, mints and bars on three ledges.
- **Department signs** (`department_sign_black`, `BlockDepartmentSign`) hang from the ceiling like
  the aisle sign but are two metres wide, reaching half a block past each side of their block:
  PRODUCE, BAKERY, DELI, MEAT & SEAFOOD, PHARMACY, FLORAL, DAIRY, FROZEN, CHECKOUT and CUSTOMER
  SERVICE, each in its colour with its pictograms, printed both sides. A click steps to the next
  department, a sneaking click back; the department is kept in a `TileEntityDepartmentSign` (the
  metadata holds the facing), read by `getActualState` as `DEPARTMENT` (`StoreDepartment`), and
  the blockstate picks the band's model and the sheet for it. PHARMACY is the pharmacy sign's own
  band.
- **Standing sale signs**: a SALE card (2 FOR 5.00) and a HOT DEAL card (9.99) in a frame on a
  floor stand, both sides. Every price in the tab is invented.
- **Apparel.** The rolling clothes rail (`BlockMarketRun`, group `clothing_rail`) is a top rail
  with garments along it and the castor frames only at a run's ends; the round rack is a ring of
  eight bars on crossed arms and a pole with a garment at the middle of each side. A garment is a
  plane square to its rail, cut out to its shape on its broad faces (eight garments on one 32 px
  sheet: a tee, a shirt, a dress, a jacket, jeans, a hoodie, a skirt and a blouse on hangers) and
  mapped to the garment's middle column on its edges, so its edge follows its length. The folded
  clothes table (group `apparel_table`, oak and white) holds stacks of folded tees on top and
  jeans below. The mannequin and the dress form are `BlockMarketTall`s: a figure 1.85 m tall on a
  rod, dressed in a top and trousers (gloss white or black), and a padded torso on a pole with a
  turned cap.
- **Fitting rooms** (`BlockFittingRoom`, a `BlockCloset`, white with a charcoal curtain or walnut
  with a red one) are booths two blocks tall with a mirror, a bench and hooks, joining into a row:
  each booth draws the partition on its own left, so a row has one wall between each pair, and
  the booth at the row's right end also draws its right-hand wall and the FITTING ROOMS sign on
  the fascia. A click on either half draws the curtain across or back to its side, with a
  synthesised rattle of rings (`CURTAIN_SLIDE`); `OPEN` is stored in both halves, in the bit
  above the half. Only the walls and a drawn curtain collide, so an open booth can be walked into.
- **Pricing** (`MarketFabricatorRules` and its mirror): end caps as the gondola with a sign blank,
  pallets as planks and paper, the wire bin as iron and a sign blank, the dump bin as paper, the
  seasonal table as timber and cloth with a sign blank, the candy strip as the belt counter less
  its motor with an iron rack, department signs as two sign blanks, the standing signs as one on
  a pole, rails and racks as iron and cloth, tables as timber and cloth, the mannequin as sheet
  steel and cloth, the dress form as cloth and timber, the fitting room as timber, cloth and a
  mirror's glass.

The traps:

- **A retextured model fixes the column heights.** The seasonal tables are one model, so every
  season's sheet draws its four columns at the same heights (`SEASONAL_H`); a shorter drawing
  leaves its box's top face floating over the product. And a table is seen from above, so its
  goods have opaque tops: the bottle and can tops the shelves use (caps on a transparent sheet)
  read as a floating lattice there.
- **The sign's band is in the model, so a retexture cannot change it.** The three seasons' signs
  are band 3 of three sheets (`store_signs_d` to `_f`), so the one table model takes any of them
  by naming the sheet. The department sign needs a model per band and names the sheet in the
  department's variant; with PHARMACY reused there are seven sign sheets in all.
- **`TAGS` and the department are stored ordinals.** `ShelfTags` is in the gondola's metadata and
  `StoreDepartment` in the tile entity: append, never re-order.
- **Only an empty hand hangs tags.** A gondola's click with anything in the hand is left alone,
  or a block could not be placed against the shelving.
- **The tags' particle is the shelf's.** A part's particle texture is added to every finish that
  lacks it; giving the tag parts the cards sheet as their particle rewrote all 49 existing gondola
  finish models for nothing.
- **A pallet's boards have no bottom faces.** A pallet stacked on a load sits on its top; drawn,
  its boards' undersides would fight the load's top.
- **The candy strip is in the cutout layer.** Stock columns leave a transparent texel between
  products; in the solid layer, as the rest of the lane is, they would draw black.
- **A diagonal garment is a square one turned.** An element turns only about its own origin by
  22.5-degree steps, so the round rack's four diagonal garments are the north and south ones
  turned 45 degrees about the pole.
- **The department sign reaches past its block.** Its panel is -8 to 24 px, drawn from one block;
  its box (the part that can be clicked) is only the middle block's.
- **Atlas.** The families added 25 sprites, 16 to 64 px (four sign sheets and the cards sheet are
  the 64 px ones), and reuse the product sheets, the pallets' slats, the residential fabrics and
  woods, the store's plastics and steels; the block atlas went from 95.3% to 95.4% of
  8192 x 4096.
- **Memory.** `/csm memstats`: the 29 new blocks have 1,512 states, 120 model locations (one per
  multipart block, 40 for the department sign's facings and departments, eight for each tall
  piece) and about 6,800 baked quads, 1.7 MB in all; the heaviest are the end caps (the canned
  one 151 KB) and the white fitting room (148 KB). `tags` took each gondola from 64 states to
  192, still one model location each. The department is the one property memstats calls
  texture-only (bands on different sheets share a model), as the aisle sign's number is.

## Sound Assets

All custom sounds are declared in `FurnishingsSounds.java` (handed to Core's registrar by `CsmFurnishings.preInit`) and defined in `sounds.json`. Every
entry uses `"stream": false` (loaded into memory, not streamed) except `oldrecordplayer`, a
three-minute track that would take about 16 MB decoded. A streamed sound takes one of the game's
few streaming channels, so short and looping sounds stay in memory.

| Sound Event ID | FurnishingsSounds Enum | Used By | OGG File |
|---|---|---|---|
| `csm:asteroids_cabinet` | `ASTEROIDS_CABINET` | `acasteroids` | `asteroids_cabinet.ogg` |
| `csm:bz_cabinet` | `BZ_CABINET` | `acbattlezone` | `bz_cabinet.ogg` |
| `csm:cp_cabinet` | `CP_CABINET` | `accentipede` | `cp_cabinet.ogg` |
| `csm:galaga_cabinet` | `GALAGA_CABINET` | `acgalaga` | `galaga_cabinet.ogg` |
| `csm:miscmd_cabinet` | `MISCMD_CABINET` | `acmiscmd` | `miscmd_cabinet.ogg` |
| `csm:pacman_cabinet` | `PACMAN_CABINET` | `acpacman` | `pacman_cabinet.ogg` |
| `csm:tempest_cabinet` | `TEMPEST_CABINET` | `actempest` | `tempest_cabinet.ogg` |
| `csm:handdryer` | `HANDDRYER` | BlockHd | `handdryer.ogg` |
| `csm:oldrecordplayer` | `OLDRECORDPLAYER` | BlockOldRecordPlayer | `oldrecordplayer.ogg` |
| `csm:oldrecordplayer2` | `OLDRECORDPLAYER2` | BlockOldRecordPlayer | `oldrecordplayer2.ogg` |
| `csm:cabinet_open`, `csm:cabinet_close` | `CABINET_OPEN`, `CABINET_CLOSE` | kitchen cabinets with doors | synthesised by `gen_furniture_sounds.py` |
| `csm:drawer_open`, `csm:drawer_close` | `DRAWER_OPEN`, `DRAWER_CLOSE` | the drawer bank | synthesised |
| `csm:fridge_open`, `csm:fridge_close` | `FRIDGE_OPEN`, `FRIDGE_CLOSE` | refrigerator, chest freezer | synthesised |
| `csm:appliance_beep`, `csm:oven_timer`, `csm:toaster_pop` | `APPLIANCE_BEEP`, `OVEN_TIMER`, `TOASTER_POP` | done: microwave, air fryer, dishwasher; ovens; toaster | synthesised |
| `csm:blender_whirr`, `csm:coffee_gurgle`, `csm:dishwasher_hum` | `BLENDER_WHIRR`, `COFFEE_GURGLE`, `DISHWASHER_HUM` | while running (the mixer's click too) | synthesised |
| `csm:kettle_whistle`, `csm:jar_lid` | `KETTLE_WHISTLE`, `JAR_LID` | kettle click, cookie jar | synthesised |
| `csm:toilet_flush` | `TOILET_FLUSH` | toilet (cistern click), urinal | synthesised |
| `csm:shower_spray` | `SHOWER_SPRAY` | shower and shower head while on (a 2 s loop replayed every 40 ticks), the bath's tap, a sensor faucet (quietly, higher) | synthesised |
| `csm:flushometer_flush` | `FLUSHOMETER_FLUSH` | flushometer toilets and urinals | synthesised: the handle's or solenoid's click, a hard high-pressure roar with no cistern behind it, the siphon's slurp, the valve's thunk and the refill's hiss |
| `csm:hand_dryer_run`, `csm:hand_dryer_blade` | `HAND_DRYER_RUN`, `HAND_DRYER_BLADE` | the classic and the blade hand dryer (click) | synthesised: a motor and fan spinning up and down; a high-speed whine under two jets of air |
| `csm:washing_machine_run`, `csm:dryer_tumble` | `WASHING_MACHINE_RUN`, `DRYER_TUMBLE` | while running | synthesised |
| `csm:iron_steam` | `IRON_STEAM` | steam iron click | synthesised |
| `csm:printer_run` | `PRINTER_RUN` | the copier while it copies (a 2 s loop every 40 ticks), the fax's click | synthesised |
| `csm:doorbell_chime` | `DOORBELL_CHIME` | doorbell | synthesised: two struck chime bars, ding and dong |
| `csm:fireplace_crackle` | `FIREPLACE_CRACKLE` | a lit fireplace, now and then from its display tick, quietly | synthesised |
| `csm:grill_sizzle` | `GRILL_SIZZLE` | the gas and charcoal grills while they cook (a 2 s loop every 40 ticks) | synthesised |
| `csm:trampoline_boing` | `TRAMPOLINE_BOING` | a fall of more than a block onto the trampoline, the bounce castle or the diving board, quietly | synthesised |
| `csm:locker_door_open`, `csm:locker_door_close` | `LOCKER_DOOR_OPEN`, `LOCKER_DOOR_CLOSE` | lockers | synthesised (replacing the unused sounds of unknown origin the first version shipped under these names) |
| `csm:verifone_mx915` | `VERIFONE_MX915` | the Verifone MX915 and the card terminal on its stand (click); the Transit module's fare vending machine, by name | synthesised: two piezo beeps, the second higher (replacing a recording of unknown origin that came with the terminal from Technology) |
| `csm:scanner_beep` | `SCANNER_BEEP` | the checkout scanner counter and the self-checkout (click) | synthesised |
| `csm:register_drawer` | `REGISTER_DRAWER` | the POS terminal and the cash register opening | synthesised: key, bell, drawer run and stop |
| `csm:curtain_slide` | `CURTAIN_SLIDE` | the fitting room's curtain drawn or opened (click) | synthesised: rings rattling along the rod over the cloth's swish |

The xylophone, water dispensers/bubblers and the kitchen sink use only vanilla sounds (filling an
appliance's tank with a bucket or bottle does too)
(`SoundEvents.BLOCK_NOTE_XYLOPHONE`, `SoundEvents.ITEM_BOTTLE_FILL`, `ITEM_BUCKET_FILL`).
