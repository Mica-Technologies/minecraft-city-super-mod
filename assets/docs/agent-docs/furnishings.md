# Furniture & Novelties

The Furniture, Residential, Commercial & Office and Market & Store generators.

Moved out of the repository `CLAUDE.md`, which links here; read this file when working on what it
covers. Scripts live in `dev-env-utils/scripts/` (Python 3, Pillow) and are run directly.

- `gen_produce_crates.py`, `gen_furnishings_gameroom.py`, `gen_novelties.py`,
  `gen_novelties_seasonal.py`, `gen_furnishings_showpieces.py` -- the Furniture & Novelties
  models rebuilt in 2026-09: produce crates; bar and game room pieces and the wooden barrel;
  props; seasonal figures; the OBJ showpieces (jukebox, piano, clock, swing chair, tree). Which block each draws
  is tabled in `assets/docs/NOVELTIES_SYSTEM.md`; none writes lang or tab lines; `--check`
- `gen_furniture_residential.py` -- the Residential tab (furniture round-out): tables, chairs, bar
  stools, bookcases, TV stands, sideboards in light oak, walnut and white; armchairs, sofas and
  sofa corners in four fabrics and brown leather (`UPHOLSTERY`; `FABRICS`, which the bedroom
  and outdoor generators import, stays the four fabrics). Joining pieces use multipart blockstates driven by actual state
  (a model parent must be `csm:block/...`; a blockstate may drop the `block/`); writes its own
  lang lines by key; `--check`, `--fragments`. It also holds the helpers every furniture
  generator shares for runs that turn corners (#428): `clip`, `RUN_SHAPE_RULES` (the multipart
  rules on Core's `shape` property), `corner_run` (body, ends, a corner piece turning right,
  `outer`/`inner`, and its mirror image turning left, `outer_left`/`inner_left`),
  `outer_corner` and `inner_corner` (a corner from a body whose elements run the block's
  width) and `CORNER_PARTS`; and for its own runs, `storage_run` (the TV stand's, sideboard's and,
  from the bedroom generator, the desk's corners cut from a plain body, `TV_PLAIN`,
  `SIDEBOARD_PLAIN`, with `STILE_RULES` drawing a stile on each side joined along the run) and
  `bookcase_run` (each stack part, body, plinth, stacked shelf and top, on a straight piece and on
  each corner, keyed on up or down and the shape: `BOOKCASE_RUN`, which the office shelving
  copies). The sofa's inside corner is the sofa corner block's body mirrored (`SOFA_INNER`), its
  outside corner cut from its body (`SOFA_OUTER`)
- `gen_furniture_kitchen.py` -- the Residential tab's kitchen, importing
  `gen_furniture_residential.py`'s helpers and finishes: base cabinets (doors, drawers, door and
  drawer, sink with a working tap), the louvred buffet base, the corner base that turns a run,
  island, wall cabinets and open shelves, each finish with its countertop (the kitchen's own
  `WOODS` adds cherry under tan granite, which the cooktop cabinet, the dishwasher's counter and
  the bathroom vanity follow; `KitchenCountertop.TAN_GRANITE` in Java); range hoods and the under-cabinet light (lit
  lens by blockstate), the two-block refrigerator (drawn whole, cut at the block line into two
  models) and the chest freezer; `--check`, `--fragments`. Base cabinets, wall cabinets and
  shelves turn L and T corners by themselves (#428, `BlockKitchenRun`, the shared
  `R.corner_run`): `corner_piece` makes a cornering run with its own corners or, with
  `corners_from`, another piece's in the same finish (`part_models`; every base kind and the
  cooktop take the base cabinet's), `BASE_OUTER` wraps two pairs of doors round the L
  (`outer_fronts`, `backless`), `BASE_INNER` is the corner base's `CORNER_BLIND` mirrored, and
  the wall cabinet's corners set a door on each front (`outer_fronts`, `inner_fronts`), which
  the vanity borrows; the island stays a left/right run (`run_piece`) and the corner base keeps
  `corner_rules`. `gen_furniture_sounds.py`
  synthesises the cabinet, drawer and refrigerator door sounds (numpy to ffmpeg to OGG)
- `gen_furniture_appliances.py` -- the kitchen's appliances and tableware, importing the
  residential and kitchen generators: range, wall oven, dishwasher (carrying the neighbouring
  cabinet's countertop), cooktop cabinet (a cornering base run whose corners are the base
  cabinet's, `K.corner_piece`), the countertop appliances (microwave, toaster, air
  fryer, blender, coffee machine, kettle, stand mixer), cookie jar, chopping board, plates, mugs,
  a glass, cake stands, and the toast / smoothie / coffee item sprites. Each countertop piece is
  drawn once per surface it can stand on (`SurfaceRest`, dropped to sit on a counter or table),
  its UVs fitted before the drop; `--check`, `--fragments`. The appliances run on the
  `furniture.appliance` machine framework (NOVELTIES_SYSTEM.md, Residential Furniture)
- `gen_furniture_bedroom.py` -- the bedroom, study and nursery, importing the residential and
  kitchen generators: beds (single, double, king in four fabrics; day bed and bunk in the wood
  finishes; single, double and king also in forest green and in white with a forest-green
  throw, `BED_FABRICS`, the throw beds on their own base models) drawn whole in `BedLayout`'s
  frame and cut at the block lines into one model per cell, the two-block pieces (dresser with mirror, wardrobe, standing mirror, vanity, the
  joining white closet) cut into halves, the one-block storage and seats, the desk that turns
  corners (`DESK_RUN`, the residential `storage_run` from `DESK_PLAIN` with a leg under an
  outside corner), and rugs whose border is drawn only on an open side (multipart `OR`
  corners); `--check`, `--fragments`. The mattress
  heights must match `BedLayout.java`
- `gen_furniture_bathroom.py` -- the bathroom, commercial restroom and laundry, importing the
  residential, kitchen, bedroom and appliance generators: toilet, pedestal sink, vanities that
  join under one top (own `KitchenLine`) and turn corners (`VANITY_OUTER`/`VANITY_INNER`: a
  plain top over `VANITY_FRAME` turned round the L, a door on each front from the kitchen's
  `outer_fronts`/`inner_fronts`), mirror cabinets, the two-block bathtub (cut into cells
  like a bed, its water a part shown while full), the two-tall shower enclosure (translucent
  glass), shower head, towel rails, radiator, wastebaskets, bath mats (the bedroom's rug geometry
  in terry), urinal, dispensers, grab bar, the fold-down changing station, the washing machine
  and dryer (round door windows as cutouts, lit while running), iron, ironing board, baskets and
  laundry tub; and the commercial restroom: flushometer toilets (floor-mounted and wall-hung,
  manual and sensor) and urinals with the valve drawn once by `flush_valve()`, the waterless
  urinal and urinal screen, toilet partitions (`BlockToiletPartition`: door, pilaster and panel
  fronts at the outer edge of the block in front of the toilet, the stall panels on the block
  line reaching back into the toilet's block; pilaster and panel pieces are one-block cells
  that stack to any height, shoes on the bottom cell and headrail on the top, a cell on a
  door making a floor-to-ceiling stall with a transom; panel cells on the floor behind a front
  deepen a stall; pilasters beside a door widen it with no divider; the door stays two tall,
  its open pose written out swung about its hinge; see NOVELTIES_SYSTEM.md), the wall-hung lavatory and the joining trough sink with sensor faucets (it turns corners, `TROUGH_SHELL` round the L, no faucet on a corner), two hand
  dryers, the jumbo roll and seat cover dispensers and the napkin bin; `--check`, `--fragments`.
  `gen_furniture_sounds.py` synthesises the flush, flushometer flush, hand dryer, shower,
  washer, dryer and iron sounds
- `gen_furniture_office.py` -- the Commercial & Office tab, importing the residential, kitchen,
  bedroom and appliance generators: office desks and pedestals (`BlockOfficeDesk`, their own
  `KitchenLine.DESK`) and the L-desk corner block (`BlockKitchenCorner`), the reception desk
  (`RECEPTION`, `BlockReceptionDesk`); the desks, the reception desk and the waiting bench turn
  L and T corners by themselves (#428), one `shape` property from Core's `CsmRunCorners`, through
  the residential generator's shared `corner_run` and `RUN_SHAPE_RULES` (aliased here): body,
  ends, a corner piece turning right (`outer`, `inner`) and its mirror image turning left
  (`outer_left`, `inner_left`); `outer_corner` and `inner_corner` build a corner from a body
  whose elements run the block's width (the bench, the desk's outside corner), the reception
  desk keeps its hand-drawn `RECEPTION_OUTER` /
  `RECEPTION_INNER` (the store counters copy all four base models) and the desk's inside corner
  is the L-desk's `DESK_BLIND`; the office shelving copies the residential bookcase's
  `BOOKCASE_RUN` parts and rules, so it corners with it; lockers, the trophy case and the pew
  stay straight runs; filing
  cabinet, office shelving (the bookcase's parts with binders), conference table, cubicle panels
  (`BlockCubiclePanel`: arms and posts from the neighbours, stacking, a shelf per face), office
  seating and the waiting bench (`BlockWaitingBench`), the whiteboard, chalkboard and cork board (`BlockWallBoard`:
  join both ways into one N x M board, frame round the outside, tray on the bottom row, all from
  actual state) and projector screen, the school desk, teacher's desk and lockers, the school
  set (tablet-arm desk, stacking chair, lectern, podium, desk globe, pencil sharpener, pull-down
  map, wall flag, ceiling and overhead projectors on an AV cart, the cafeteria table that seats
  eight, the trophy case), the things on a desk (`BlockCounterLight` for the
  screens and the desk lamp), the copier (`OfficeAppliances`, a supply slot on the appliance
  framework) and a streamer's set; `--check`, `--fragments`. `gen_furniture_sounds.py`
  synthesises the copier's run, the locker door and the pencil sharpener
- `gen_furniture_living.py` -- the Residential tab's living extras: TVs (animated channel
  textures, one- and two-block, stand and wall, a tube TV), the disc-playing stereo, speakers,
  the playable upright piano and bench, the digital and wall clocks, photo frames, wall art,
  house plants, the fireplace, ceiling fan, lamps, candles, door mats, the linkable light switch
  and its hidden relay, the doorbell and the storage crate. Two-block pieces are cut into their
  blocks with spanned UVs so a picture stays whole; `--check`, `--fragments`.
  `gen_furniture_sounds.py` synthesises the doorbell chime and the fireplace crackle
- `gen_furniture_lodge.py` -- the Residential tab's lodge set, importing the residential and
  appliance generators: the hanging canoe (a `BlockResidentialRun`, bows where a run stops, a
  run of one a short canoe), the antler chandelier and the three-block iron drum pendant with an
  alabaster bowl (`BlockKitchenLight`), crossed snowshoes, crossed skis and a framed trout print
  (`BlockLivingDecor`), bronze horses standing and rearing, a buffet sneeze guard and a glass
  beverage dispenser (`BlockCounterPiece`, one model per `SurfaceRest`). Textures and models
  under `furniture/lodge/`; writes its own lang lines by key; `--check`, `--fragments` (a
  `// ---- Lodge ----` block for the end of `CsmTabResidential`)
- `gen_furniture_outdoor.py` -- the Residential tab's outdoor and backyard section, importing the
  residential, bedroom, appliance and living generators: the patio set (a slatted table joining
  like the dining table, chairs, Adirondack chairs, two-block sun loungers, an outdoor sofa that
  turns corners, `OSOFA_PARTS` with `SOFA_RULES` on the shape, its inside corner the corner
  block's body mirrored, and the corner block, rugs), umbrellas (free-standing, two blocks, and one for a table's middle; a square
  canopy of strips narrowing to the top, open or furled), the gas and charcoal grills (the
  appliance framework), fire pits, a cooler, a stacking chimney, the picket fence and gate
  (vanilla fence and gate behaviour), stepping stones (layouts picked by position), string
  lights, the trampoline, the bounce castle (drawn whole by its root, -16..32; sixteen invisible
  parts carry its floor and walls), a diving board, a kiddie pool, float rings, pet furniture, a
  hose reel with a working tap and an outdoor wall light; `--check`, `--fragments`.
  `gen_furniture_sounds.py` synthesises the grill sizzle and the trampoline boing
- `gen_furniture_market.py` -- the Market & Store tab, importing the residential, kitchen,
  bedroom, appliance and office generators and the Life Safety pixel font: refrigerated displays
  (two-block reach-in coolers and freezers and the open dairy case, cut at the block line with
  their explicit UVs kept; the island freezer and the curved-glass ice cream, deli and bakery
  cases, three facets at 0/22.5/45 degrees), all stocked from product sheets (four product
  columns a 32 px sheet, drawn bottom-aligned at their true height, and a sheet of their tops)
  and lit, the lit parts written twice (lit and unlit copies) for the multipart; gondola
  shelving stocked fourteen ways and bare (bookcase-style stacking; the last eight departments
  are pixel drawings, `_good`), and the same double-sided, one half drawn twice (`both_sides`); produce stands (the produce
  crates' beds on a tilted board), the scale, bulk bins; the checkout lane (animated belt with
  its `.mcmeta`), registers, printer, card terminal, self-checkout, the customer service desk
  (the office's reception desk parts in store colours plus a sign; a `BlockStoreCounter`, one
  `shape` property from Core's `CsmRunCorners`, so it turns L and T corners with the reception
  desk's corner pieces and their mirror images: `COUNTER_PARTS` / `COUNTER_RULES`), candy rack;
  a run spec given `"corners": True` (and optionally `"corner_body"`) is a
  `BlockMarketCornerRun` that turns corners too, its `outer`/`inner` pieces cut from the body by
  `corner_pieces` (full-width elements by the office's `outer_corner`/`inner_corner`, other
  element groups kept whole where they fit, turned by `quarter` with their windows kept) and
  mirrored by `mirrored`, picked by the office's `RUN_SHAPE_RULES` (the coffee station, bread
  racks, pastry cases, bulk bins, seasonal and folded clothes tables, pharmacy shelf wall,
  tobacco case);
  carts, the cart
  corral, basket stacks, security gates, the numbered aisle sign, magazine rack, bottle return;
  the fresh departments: butcher and seafood cases on the deli case's section (so the three
  join as one counter, a scale on each), bread racks, the self-serve pastry case, the hot food
  case and the rotisserie oven, the flower bucket stand and floral cooler (bunches as crossed
  planes in octagon buckets), and the coffee station (coffee bar and cup counter that join, the
  brewer and fountain drink machine on the appliance framework, the fountain drink's sprite);
  the front of the store: pharmacy drop-off and pick-up counters (the reception desk's parts
  with a sign on a post, cornering as the service desk does), a stacking shelf wall and hanging PHARMACY and CONSULTATION signs (an
  Rx and a capsule, never a cross), the wall-hung tobacco case, the lottery dispenser and
  terminal (an invented lottery), the ice merchandiser, propane exchange cage and firewood rack,
  and the coin, photo and movie kiosks, every sign a 4:1 band of one of seven shared 64 px
  sheets (`SIGNS`); the merchandising: end caps (gondolas drawn deeper under a header, so they
  join and stack as gondolas), the sale tags and shelf talker a click hangs on a gondola's or an
  end cap's shelf edges (`tags`, from the shared `store_cards` sheet), pallet stacks, the wire
  bargain bin and cardboard dump bin, seasonal tables (one model, every season's sheet at the
  same column heights and its sign band 3 of its own sheet), the checkout's candy strip (a lane
  counter), the hanging department sign (click-cycled, a model per band and the blockstate
  picking band and sheet) and standing sale signs, and the apparel corner: clothes rails and a
  round rack (garments as cutout planes square to the rail), folded clothes tables, mannequins,
  dress forms and fitting rooms whose curtain a click draws; and the moved Verifone's blockstate
  with its model dropped onto each counter height; `--check`, `--fragments` (the whole tab body,
  moved crates included). `gen_furniture_sounds.py` synthesises the card terminal beep, the
  scanner beep, the cash drawer and the fitting room curtain
- `gen_shop_open_signs.py` -- the window signs (#423): four neon OPEN colours, an LED OPEN and
  an LED with an animated chasing border (4 frames, `.mcmeta`), the OPEN/CLOSED flip card and a
  store hours card, each in a stand, against-glass (plus a `_pane` model), wall and hanging
  mount, and the two cards on a door (an empty model: `TileEntityShopDoorCardRenderer` draws the
  glass model on the door's leaf). Lit faces get an OptiFine `_e` copy; a non-square face is
  padded onto a square sheet (1.12 rejects one that is not an animation) and mapped by
  `FACE_UV`. Writes the blockstates, models, textures and lang, and `--check` also compares
  the tab lines with `--fragments`; `--sheet PNG` draws every face for review
- `build_open_signs_demo.py --instance run-xxxxxx [--create]` -- the window signs demo street
  in a flat world named "Open Signs 423": four shopfronts (panes, glass blocks, brick; an
  outswing and an inswing door) carrying every mount, a lever-fed neon, and every sign on a
  stand along the sidewalk. Signs and doors go in by click, from a perch at y 40 looking up
  (the Building module's click-through guard refuses a click whose look ray crosses a door)
