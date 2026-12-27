# Advertising System

The advertising boards of **CSM: Signage & Advertising** (`csm_signage`): wall poster boards,
printed and digital billboards built to size up to 40 x 40, and street ad kiosks, showing made-up
ads, public-domain vintage ads, or images the server supplies -- one ad, or a rotation that cuts,
fades or scrolls between them. Road signs are not part of this module; they stay in Roads &
Traffic.

| Block | Registry | Size | Built by | Default light |
|---|---|---|---|---|
| Poster Board | `ad_poster_board` | 1 x 1 to 24 x 12 | its screen | unlit (paper) |
| Billboard | `ad_billboard` | 1 x 2 to 40 x 40 | its screen | lit at night (floodlights) |
| Digital Billboard | `ad_digital_billboard` | 1 x 1 to 40 x 40 | its screen | always lit (screen) |
| Ad Kiosk | `ad_kiosk` | 2 x 4 | itself, on placing | always lit (backlit) |
| Large Ad Kiosk | `ad_kiosk_large` | 4 x 8 | itself, on placing | always lit (backlit) |
| Bus Shelter Ad Panel | `ad_shelter_panel` | 1 x 2 | itself, on placing | always lit (backlit) |

Every block of a board but the one placed is a hidden part (`<name>_part`, and `<name>_service`
for a billboard's catwalk row and a kiosk's post), registered in `CsmTabSignageHidden`.

## A board is one object

The block a player places is the board's **controller**, in its bottom row: the board grows up
from it and to its left, right or both (`AdBoardAlign`), and it holds the board's one tile entity
(`TileEntityAdBoard`: size, alignment, ads, rotation, fit, light, back, transition). Its screen's
Done sends `AdBoardConfigPacket`; the server finds the controller from the block clicked, clamps
everything, and `AdBoards.resize` builds or trims the board, naming whatever is in the way.
Breaking any block of a board takes the whole board down (`AdBoards.onBlockGone`, from
`breakBlock`, so explosions and `/fill` do it too). Parts in a chunk that is not loaded stay
behind; when one of them is next broken, or clicked by a player who may build there, and its
connected blocks are all loaded and hold no controller, they all go (`AdBoards.clearOrphans`).

A resize is refused if the player may not build on any block it adds: spawn protection is asked
directly, and claim mods through one multi-block place event (`CsmBlockPlacing`), raised before
anything else about the board changes.

**No tile entity on the parts.** A part finds its board through its neighbours: its metadata is
facing (2 bits) and a 2-bit **tag** that every block of one board shares and that no touching
board of the same kind and facing does -- `AdBoards.freeTag` picks it when the board is built,
and re-tags the board if a resize brings it against a neighbour holding its tag. That is how two
boards built side by side stay two boards with two frames, and how `findController` walks from
any block to the controller. All four tags taken is refused with a message.

**Survival.** A board built to size costs one of its own item per block, taken as it grows,
given back as it shrinks, dropped in full when a survival player breaks it; nothing is dropped
otherwise. Both count the blocks that are really there, not the size the tile entity says, and an
item copied from a board (ctrl + middle click) keeps its ads but always places one block. A kiosk (`AdBoardKind.isFixedSize`) is one item, bought whole at the Fabricator (sheet
metal x2, LED module, sign blank) and given back whole.

## Drawing: one quad per board

At rest a board is baked models -- backing, cabinet, frame drawn only where a block has no board
neighbour (actual state `left/right/up/down`), catwalk, post -- from `gen_ad_boards.py`. The ad
itself is **one textured quad across the whole board**, drawn by the controller's renderer
(`TileEntityAdBoardRenderer`), plus a second while it fades or scrolls, one for a letterbox and
one for a digital board's LED grid. A baked face was impossible: each block's slice of an
arbitrary image would need its position in the board as block state.

- **Cabinet boards are solid cubes** (billboards, kiosks): the faces between the 1,600 blocks
  of a 40 x 40 board are culled like a wall's. The frame is a 1 px lip standing proud of the box
  front and back, and the ad sits a quarter pixel outside the box. A billboard's **service row**
  (its bottom row: hangers, catwalk under the face, floodlights, end railings) and a kiosk's post
  rows are not opaque, so they hide nothing behind them.
- **The face is drawn in layers pulled forward by polygon offset** -- letterbox, ad, the fading
  ad, the LED grid -- never by a z gap. A gap small enough to hide banded the ad from sixty blocks
  out; polygon offset is in depth-buffer units and holds at any distance.
- **Ads are their own textures**, not atlas sprites, bound outside any display list, and
  `AdTextures` gives each trilinear filtering and mipmaps on its first bind. The texture manager
  allocates a plain texture with its top mip level and greatest LOD at 0, so both are raised
  first, or the mipmaps are never sampled -- which made the LED grid alias into bands and ad text
  crawl at a distance. A resource reload re-uploads every texture, so the prepared set is reset.
  Past 192 MB of them, textures no board has drawn for 15 s are freed, longest unused first
  (`IdleBudget`): a screen shuffling every ad would otherwise end up holding all of them.
- **Render range is the long range plus the board's own size.** The game measures a tile
  entity's distance to its position alone, the board's bottom corner; without the size a 40-block
  billboard's face vanished while most of it was in range. `isGlobalRenderer` is true for the same
  reason: a board reaches far past its controller's chunk section.
- **Light:** unlit takes the world's light in front of the face's middle, looked up at most once
  a second; lit draws full bright. A digital board dims a little at night and is black, not a
  daylit poster, when switched off (unlit, or redstone mode unpowered).

**Measured** (2026-09-21, `1b2744d99`..`6eda64fb4`): ten 40 x 40 digital billboards (16,000 blocks,
fading, LED grid) and 50 kiosks, all in view, cost **0.32 ms of render work a frame** -- 1.00 ms
with the scene, 0.68 ms with it removed, in one session, three 10 s samples each side agreeing
within 0.02 ms. About 5 microseconds a board.

## The bus shelter panel

`AdBoardKind.SHELTER_PANEL` is the ad panel a Transit glass shelter carries at one end. It was
measured against the kiosks first: the small kiosk is 2 x 4 with a 2 x 3 face on a post, a block
too wide for a shelter's end wall, which is one block deep, so it is a kind of its own sized to the
shelter's slot: one block wide, two tall, fixed size, built whole as it is placed.

- **Slim, not a cabinet.** A lightbox 3 px deep with a 1.5 px aluminium frame lip standing a
  pixel proud front and back. Double-sided like a cabinet (`isDoubleSided`; the back shows the
  next ad by default), with the back face just behind the box (`depthPx - facePx`), which is the
  pixel inside the shelter's frame. It is not an opaque cube.
- **A sill.** The face starts 7.5 px above the bottom frame (`getSillPx`), as a real panel's does.
  That also brings the face to about 13 x 21.5 px, 0.6 wide to 1 tall, so the portrait ads (2:3)
  lose little to the cover crop; a full-height face would have been under 0.45.
- **Set against, not facing the player** (`isPlacedAgainst`): placed against the side of a block
  it turns its back to that block, so a player outside a shelter's end clicking its frame gets
  the panel in the frame whichever way they stand; placed on the ground it faces them. Its item,
  `ItemBlockAdBoardAgainst`, places it a block lower when the click was on the upper half of what
  it is set against and the space under the target is open, so a click at eye level on the
  shelter's frame still builds the panel up from the ground.
- It knows nothing about shelters and a shelter nothing about it: set against a wall it is a slim
  double-sided lightbox like any other board. It is priced whole, like a kiosk: sheet metal, an
  LED module and a sign blank.

## What a board shows

`AdLibrary` reads `assets/csm/ads/<source>.json` off the classpath, so the server knows the same
ads the client does, and adds the server's own (below). An unknown id shows the **house ad**,
`your_ad_here`, which "all" and "random" leave out.

- **Shapes.** Every bundled ad is drawn in up to four shapes -- portrait 2:3 (kiosks), square,
  poster 2:1 (wall boards), bulletin 7:2 (billboards); a board takes the one nearest its face
  (`AdShape.nearest`, on the log of the aspect) and fits it by `AdFit`: cover (crop, default),
  contain (letterbox in the ad's background colour) or stretch.
- **Rotation** (`AdRotation`): one ad, or every ad or one category in order or shuffled, at an
  interval of 5 s to 10 min. What is up is worked out from the world time and the board's
  position (a SplitMix64 hash, so neighbouring boards are not in step) -- nothing ticks and
  nothing is sent. A double-sided board's back shows the same ad or the next one.
- **Transitions** (`AdTransition`): cut, fade, or scroll (the old ad rolls up out of the top as
  the new one rolls in), 16 ticks, eased.

### Where the ads come from

| Source | Script | Rights |
|---|---|---|
| `parody` -- 34 invented brands and the house ad | `gen_ads.py` + `ad_art.py`: SVG through resvg, text measured with the same OFL fonts | Original. No real company, product, person or near-miss parody |
| `vintage` -- 18 US print ads, 1900-1910 | `fetch_vintage_ads.py`: Wikimedia Commons, into a gitignored cache | Public domain (pre-1930 US); each file's own licence checked, refused otherwise; `ads/vintage-sources.md` |
| `server` -- a server's own PNGs | none: `config/csm/ads/` | The server admin's |

No ad is fetched from the web while the game runs. Left out of the vintage set on review: patent
medicine, alcohol, tobacco and firearms ads, brands still trading, and the racist caricatures a
good deal of period advertising carries.

## Server-supplied ads

A server offers the PNGs in `config/csm/ads/` (`ServerAds`), switched by `allowServerAds` in
`config/csm_signage.cfg`; a client can refuse them with `acceptServerAds`. On joining, a client is
sent the catalogue (`ServerAdPackets.Catalogue`: id, name, SHA-256, size); it asks for an ad only
when a board on its screen shows it (`ServerAdImages.shown`), one download at a time, in 30 KB
chunks, and caches it as `csm_ad_cache/<sha256>.png`. Until then the board shows the house ad; a
rotating board asks two seconds before an ad is due. The cache is kept under 256 MB, the ads used
longest ago going first (`AdImageCache`).

A worker thread reads, checks and decodes; only the upload is on the client thread, and no copy of
the pixels is kept. `AdDownloadQueue` (pure Java) holds the timing: requests at least 300 ms apart,
a refusal asked again a second later and given up on after three, and a download asked for again
only when **no piece** has come for 30 s, so a slow line is not started over. The server sends at
most four chunks a tick to a player, and only while the connection takes them (`ServerAdSync`), so
a large ad does not hold up the keep-alive behind it.

Nothing on either side is trusted:

- 64 files, 1 MB, 1024 px a side. The PNG header is read **before** anything is decoded, on the
  server as it loads the folder and again on the client for a download, so a tiny file claiming a
  vast image is refused; the client also checks the hash.
- Every packet read is bounded before it allocates (`CsmPacketUtils`); chunks are taken only in
  order and only up to the catalogue's length.
- A request is answered only for an index the server has, at least 250 ms after the player's
  last, within a budget of twice the catalogue per session; otherwise an empty chunk says no.
- Ids are made from file names (`server_<letters_digits>`) and never used as paths; names lose
  formatting codes and control characters.

## Hanging flags

`signage/flag/`. A flag is **one mount block** (`hanging_flag_large`, `hanging_flag_small`): a rod
across the top of its cell, placed under a ceiling. The cloth hangs below it through open air,
2.88 x 4.8 blocks (small: 1.8 x 3.0), both 3 to 5. Only the rod is a block; the cloth takes no
cells and has no collision, so a row hangs over a concourse and people walk under and through it.

- **What it shows** is two strings on `TileEntityHangingFlag`: `preset`, an id from
  `FlagCatalogue` (`us`, `gb-sct`, `un`, `airline_kestrel`; default `un`), and `custom`, a
  `FlagDesign` line, which wins while it is set. `/blockdata x y z {preset:"jp"}` is all a build
  script needs; the tile entity keeps only a preset the catalogue has and a design that parses.
- **The sheet.** Every preset is a 96 x 160 cell of one 2048 x 2048 texture,
  `textures/flags/flags.png`, bound on its own and **never stitched into the block atlas**: 220
  flags cost the atlas nothing. `flags/flags.json` (id, name, cell) is read from the jar by both
  sides, so the server can check a preset's name. `gen_hanging_flags.py` writes both.
- **Where the art comes from.** The 193 UN members and 23 observers, organisations and
  territories are flag-icons 7.2.3 (MIT), rasterised by the generator from its 4x3 SVGs; the four
  airline liveries are drawn by the generator. The licence ships in the jar
  (`assets/csm/flags/LICENSE-flag-icons.txt`) and is credited in the README. A flag is hung by its
  hoist: the landscape drawing is stretched to 5:3 and transposed, so the canton stays at the
  observer's top left, as protocol has a flag hung vertically. **Never rename a preset id**:
  worlds store it.
- **Custom designs** (`FlagDesign`, pure Java): `ground;shape:colour;shape:colour`, up to 8
  shapes, colours by dye name or `#RRGGBB`, e.g. `blue;stripe_top:white;circle:#FFCC00`. Each
  shape is a test of a point on the cloth, so a design is rasterised by asking each pixel; the
  client makes a 48 x 80 texture per design in sight (`FlagTextures`; past 64, those out of sight
  for a second go).
- **Drawing** (`TileEntityHangingFlagRenderer`): one texture bind and 30 quads straight from the
  tessellator, both sides (the back is the front mirrored). The cloth sways slowly, more at the
  foot, each flag out of step by its position. On the Low performance preset, and past 48
  blocks, it hangs still and is one quad. Nothing is cached: a swaying cloth is new every frame.
  Measured 2026-12-19 (dev client, `client_profile_rendering`): 5.1 microseconds a flag, 1.05 ms
  a frame for 207 large flags all in view and swaying. A mount hung below its ceiling (up to 12
  open cells, light-up air counted as open) gets two cables up to it.
- **Setting one**: an empty hand opens the editor (`GuiHangingFlag`, GUI id 82: search, the
  list, a preview, the custom line); `/csm flag set <x> <y> <z> <preset>`,
  `/csm flag design <x> <y> <z> <design>` and `/csm flag list [text]` (`FlagCommand`).
- **The Flag Row Hanger** (`ItemFlagRowHanger`) hangs a row in one click: `count` flags (2 to 12)
  `spacing` blocks apart (2 to 10) to the user's right, facing the user, each showing the next
  preset in catalogue order, and remembers where the next row starts. Sneak-use in the air steps
  the count, on a block the spacing; used on a flag, the next row starts from that flag. A small
  flag in the other hand hangs small flags. A cell that is not free is skipped with its preset;
  a row that runs out of flags is carried on by the next from the flag it stopped at.
- **Adding a preset**: a code in `EXTRA` (a flag flag-icons has) or an entry in `LIVERIES` (a
  drawn one) in `gen_hanging_flags.py`, then re-run. New ones go after the existing cells of
  their group; the sheet has room for 239.

## Adding

- **An ad:** add it to `ad_art.py`'s `CATALOGUE` (and an illustration), run `gen_ads.py`, review
  `gen_ads.py --sheet`. Never rename a shipped id: boards store it.
- **A vintage ad:** add the Commons file to `fetch_vintage_ads.py`'s `CATALOGUE`; the script
  refuses anything not recorded as public domain.
- **A board kind:** an `AdBoardKind` entry, a `KINDS` entry in `gen_ad_boards.py`, tab and hidden
  tab lines, lang in all four files. Fixed-size, service rows, cabinet, wall or slim, double-sided,
  sill and set-against are all flags on the kind.

## Traps

- **A z gap is not enough for anything drawn over the ad.** See polygon offset above.
- **`glGenerateMipmap` does nothing useful on a texture the manager allocated** until
  `GL_TEXTURE_MAX_LEVEL` and `GL_TEXTURE_MAX_LOD` are raised.
- **`/fill` places a pedestal pole lying down** (metadata 0): for a test pole under a billboard
  use `csm:trafficpolevertical` at metadata 1.
- **A dedicated server stops ticking entities 15 s after its last player leaves**, so TNT summoned
  with no one on does not go off; test explosions in single player.
- **A UV span longer than a block** (the catwalk's rails) must be squeezed into 0..16, or it reads
  the neighbouring sprite in the atlas; `gen_ad_boards.py` does, and every element outside its cell
  gets explicit UVs.
