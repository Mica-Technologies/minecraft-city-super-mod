# CSM: Sports & Venues

Sports venues of every kind: arenas, stadiums, ballparks, football and soccer fields, bowling
alleys, tennis and pickleball courts, tracks and pools, golf courses, driving ranges, mini-golf
and skate parks. GitHub #324 (a hockey and basketball
arena) started it: the seating bowl first, then the arena's event floor, scoreboard and AV, the
concourse and the exterior, then the other sports and what they share (bleachers, press boxes,
stadium light towers). Mod id `csm_venues`, tree `modules/venues`,
Java package `venues`. It depends on **Core alone**: nothing in it names another module's class.
The section and portal signs are Core's wayfinding panel; sitting is Core's `EntityCsmSeat`.

## Why a module of its own

A sports venue is a building type with its own vocabulary (a bowl, a rink, a diamond, a lane, a
centre-hung board) and a city that has no venues should be able to leave every one of their
blocks out. One module rather than one per sport, since most of what a venue is (seats,
bleachers, scoreboards, concourses, light towers) is shared between sports. Nothing in it is a
street fixture (Roads), furniture you would buy (Furnishings) or a hospital's (Healthcare), and
it has no reason to require any of them: the bowl's stairs are whatever the builder lays (CSM's
Stairs & Railings stairs or vanilla stairs), so the rails and lights read the aisle's geometry
from fixed numbers rather than from a Building block.

## Tabs

| Tab | Order | Holds |
|---|---|---|
| Sports & Venues - Seating & Venue (`tabvenuesseating`) | 34 | what every venue shares: the seating bowl, aluminium bleachers, the press box, the ticket booth and stadium light towers (below) |
| Sports & Venues - Arena (`tabvenuesarena`) | 35 | the event floor and, over it, the centre-hung scoreboard, ribbon boards, banners and AV (below) |
| Sports & Venues - Concourse (`tabvenuesconcourse`) | 36 | concession stands and their machines, menu boards, the beer kiosk, turnstiles and the ticket scanner, suite fixtures, the team store, and the arena's outside and entry: the marquee board and its pylon, the wayfinding blades and their bracket, the box office window (below) |
| Sports & Venues - Ballpark (`tabvenuesballpark`) | 37 | baseball and softball: the field's surfaces, edges and chalk lines, the marking anchors and painted cells, the mound, plate, bases and rubber, the dugout, nets, the outfield wall, markers and foul pole, the line score and count boards, a pitching machine (below) |
| Sports & Venues - Football & Soccer (`tabvenuesfootball`) | 38 | American football and soccer: the field's turf, paint, surround and end zone colour, the marking anchors and painted cells that draw every line where it really falls, goals, the sideline, end zone lettering and the scoreboards (below) |
| Sports & Venues - Bowling (`tabvenuesbowling`) | 39 | a ten-pin bowling centre: lanes and approaches that mark themselves, the pins, the pinsetter and masking unit, the ball return, settees and the scorer's console, the overhead scoring monitors, the house ball rack, the shoe counter, cubbies and shoe spray (below) |
| Sports & Venues - Courts, Track & Pool (`tabvenuescourts`) | 40 | outdoor hard courts (tennis, pickleball, basketball, volleyball, sand volleyball) with their nets, fixtures and scoreboard, a 400 m track with its field events and equipment, every line drawn where it falls by the line art engine, and a competition pool and diving well with their fittings (below) |
| Sports & Venues - Golf (`tabvenuesgolf`) | 41 | the golf course's turf, cup, flag, bunker, tee and yardage markers, tee sign, ball washer, bench and cart path; the driving range; mini-golf (below) |
| Sports & Venues - Skate Park (`tabvenuesskate`) | 42 | quarter pipes, the bowl corner, kicker, bank and box, grind rail and ledge (below) |
| hidden (`CsmTabVenuesHidden`) | −12 | `venue_unit_part`, the invisible cells of the multi-block units |

Tabs are one per kind of venue, not one per piece, so the module scales to many sports without a
tab for every block family. The pool joined Courts, Track & Pool (its name already promised it);
golf (with the range and mini-golf) and the skate park are kinds of venue of their own and got
tabs of their own.

A piece used by more than one sport (a stadium light tower, a bleacher, a press box) goes in
Seating & Venue rather than in the first sport that needed it. The exterior did not get a tab of
its own: an arena's outside is not a kind of venue, and its entry pieces (the box office, the
blades) sit with the turnstiles in Concourse.

## Performance rules

The bowl is about eighteen thousand seat cells, so:

- **No tile entity, no renderer, no entity per seat.** A seat is plain baked models. Sitting
  spawns Core's `EntityCsmSeat` only when a player clicks, and it goes when they stand.
- **One set of models for every colour.** The ten seat blocks share the same grey models; the
  shell's faces carry tint index 0 and `CsmVenuesClientProxy` registers a block and item colour
  handler that returns the block's colour. An aisle-end block and the companion seat take the
  colour of the seat beside them through the same handler, at no state cost.
- **State counts** (all through `CsmBlockStateContainer`; multipart blockstates, so one model
  location a block):

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `stadium_seat_<colour>` x 10 | facing, up, riser (16) | end_l, end_r | 64 each, 640 |
| `stadium_seat_aisle_end`, `_2` | label (16) | facing, right, up, riser | 512 each, 1,024 |
| `stadium_companion_seat` | facing | | 4 |
| `stadium_wheelchair_space` | facing | | 4 |
| `stadium_aisle_step_light` | facing, high | | 8 |
| `stadium_aisle_handrail` | facing, piece | | 16 |
| `stadium_glass_guard` | facing | | 4 |
| `stadium_glass_guard_slope` | facing, right, high | | 16 |
| `stadium_glass_guard_steep` | facing, right | | 8 |
| `stadium_section_sign`, `stadium_portal_sign` | facing | (wayfinding face, unlisted) | 4 each |

The aisle-end blocks carry the most states because everything but the row letter is read from
the seat beside them; that is what lets one block cover every colour, shape and side with no
tile entity. They are about 0.4% of CSM's states.

## The blocks, and how a generator places them

Every model faces **north**, towards the event floor, and backs onto **+z**. Facing metadata is
`AbstractBlockRotatableNSEW`'s: **S 0, W 1, N 2, E 3** (the way the seat faces). A bowl that
rises to the south has seats facing north, metadata 2.

### Rows

Rows are 1 block up. A seat sits in the air cell on the row's floor block.

- **2-deep row** (1 up x 2 deep, a lower bowl): the front cell is legroom (air on the floor
  block), the back cell holds the seat, `riser` clear. The seat stands on cast floor standards at
  the back of its cell, its back reclined towards the next row's riser.
- **1-deep row** (1 up x 1 deep, a steep upper bowl): every cell holds a seat, `riser` set. The
  standards hang off the riser behind (the next row's floor block), the seat is shallower and
  upright, and the legroom is the front of the same cell.

Placed by hand a seat takes the 1-deep shape when the block in front of it, one down, is not a
solid floor (the row below drops straight away).

### Stadium seat: `stadium_seat_<colour>`

Colours: `charcoal`, `navy`, `ice_blue`, `crimson`, `gold`, `silver`, `black`, `red`, `green`,
`white`.

| Bits | Meaning |
|---|---|
| 0-1 | facing (S 0, W 1, N 2, E 3) |
| 2 | folded up |
| 3 | 1-deep (riser-mounted) shape |

So a north-facing seat is meta **2** (2-deep, down), **6** (2-deep, up), **10** (1-deep,
down), **14** (1-deep, up). Seats facing the same way side by side are a row: each draws the
standard (armrest and cupholder) on its left boundary, and a full end standard with a blank
aluminium plate wherever the cell to its left or right holds no seat of the row. Nothing about
the ends is stored, so a generator places plain seats and the rows close themselves.

A click sits in a seat that is down (or puts down a folded seat); a sneak-click folds it.

### Aisle-end seat: `stadium_seat_aisle_end` (rows A-P), `stadium_seat_aisle_end_2` (Q-Z, AA-FF)

The end seat of a row, its end standard's plate carrying the row letter. **Metadata is the
letter's index within the block**, 0-15:

| Block | 0 | 1 | ... | 15 |
|---|---|---|---|---|
| `stadium_seat_aisle_end` | A | B | ... | P |
| `stadium_seat_aisle_end_2` | Q | R | ... | FF (Q-Z are 0-9, AA-FF 10-15) |

Everything else is read from the `stadium_seat_*` beside it (a seat to its left or right,
facing across the line between them): its facing, its shape, whether it is folded, its colour,
and which side the end standard goes on (away from that seat, towards the aisle). Place it in
the row's end cell instead of a seat, after or with the row; a lone one faces north as a
charcoal 2-deep seat. A sneak-click steps the letter on.

### Companion seat: `stadium_companion_seat`

A loose padded chair beside a wheelchair space. Metadata: facing. Its cushion takes the colour
of a stadium seat beside it.

### Wheelchair space: `stadium_wheelchair_space`

The international symbol of access in a bordered blue square, a decal on the platform's floor
(in the air cell on it). No collision. Metadata: facing.

### Aisle step light: `stadium_aisle_step_light`

A small LED in an aluminium housing on the riser of an aisle step, standing in the air cell
over a tread against the step behind it (+z), with an `_e` lens (OptiFine, or Core's
`CsmEmissiveOverlay`); light level 6, no
collision.

| Bits | Meaning |
|---|---|
| 0-1 | facing: the way the light shines, down the aisle |
| 2 | high: on a full-block riser (y 11-14) rather than a stair's half-step riser (y 3-6) |

In a 2-deep aisle (tread, then stair) the light goes in the air over the tread, low, lighting the
stair's front; in a 1-deep aisle (a stair a row) in the air over each stair, low as well.

### Aisles, and the pieces of a slope

Rails and guards follow the aisle's **nosing line**, so cells side by side make one straight
rail. `StadiumSlope` (ordinals saved):

| Piece | Index | Where | Nosing line in the cell |
|---|---|---|---|
| level | 0 | a landing, cross aisle or tier front | y = 0 |
| steep | 1 | 1 in 1: the air over each stair of an aisle beside 1-deep rows | y = z - 8 |
| shallow_low | 2 | 1 in 2: the air over the tread level with a 2-deep row's legroom | y = z / 2 |
| shallow_high | 3 | 1 in 2: the air over the stair beside the seat, a block above the tread before it | y = z / 2 - 8 |

(z is in pixels up the aisle, 0 at the downhill edge of the cell.) A 2-deep aisle is a tread then
a stair a row: shallow_low over the tread at the row's level, shallow_high over the stair one
block up, repeating. Vanilla stairs and CSM's stairs have the same volumes, so either works.

### Aisle handrail: `stadium_aisle_handrail`

A round stainless centre rail 13 px above the nosing line, a post a cell standing on the tread
under it. Metadata: bits 0-1 the facing (down the aisle), bits 2-3 the piece index above. A
sneak-click steps the piece. Collision: a 2 px wall down the middle of the cell, one block high.

### Glass guards

Frameless glass on an aluminium shoe with a stainless cap; cells join edge to edge with no post.

| Block | Metadata |
|---|---|
| `stadium_glass_guard` (level) | facing, towards the drop; the glass on the cell's front edge |
| `stadium_glass_guard_slope` (1 in 2) | bits 0-1 facing (down the aisle), bit 2 right edge (looking down the aisle), bit 3 high piece |
| `stadium_glass_guard_steep` (1 in 1) | bits 0-1 facing, bit 2 right edge |

A sloped guard's glass stands on the steps under it at the left or right edge of its cell, its
top 15 px above the nosing line: shallow low and high pieces alternate as the handrail's do. The
sloped pieces are OBJ (no JSON element can be turned to 1 in 2), the glass in the translucent
layer.

### Section and portal signs: `stadium_section_sign`, `stadium_portal_sign`

Core's wayfinding panel (`WAYFINDING_PANELS.md`): cells side by side and stacked are one sign,
baked, set in the editor or by NBT. Metadata is the facing, towards the reader. The section sign
defaults to `101` centred in navy on a 1 px plate flat on the wall; the portal sign to SECTIONS /
101 - 104 with an arrow up, lit. Any section number is free text:

```
/setblock x y z csm:stadium_section_sign 2
/blockdata x y z {l1:"214",s:"neutral",m:"wall",al:"c",d:0b,lt:0b}
/blockdata x y z {l1:"SECTIONS",l2:"314 - 318",a:"up",s:"transit"}
```

A two-block-tall section sign gives a number about 0.9 blocks high.

## The event floor (Arena tab)

Written by `dev-env-utils/scripts/gen_venues_arena.py` (`--check` holds the Java it writes too,
`--fragments` prints the tab, `--doc` dumps the layout and curve tables as JSON). Everything is
baked models; the only tile entity is the floor marking anchor's (below), and nothing ticks.

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `rink_ice` | paint (4) | | 4 |
| `rink_rubber_floor` | | | 1 |
| `rink_ice_line` | kind x axis (6) | | 6 |
| `rink_ice_spot` | facing, kind (16) | | 16 |
| `rink_ice_painted` | | cell (114), rot (4) | 456 |
| `court_maple` | finish x axis (8) | | 8 |
| `court_line` | facing, kind (12) | | 12 |
| `court_floor_anchor` | facing, kind (16) | | 16 |
| `court_painted` | | cell (138), rot (4) | 552 |
| `dasher_board`, `dasher_glass` | facing | end_l, end_r | 16 each |
| `dasher_board_corner`, `dasher_glass_corner` | facing | | 4 each |
| `dasher_{board,glass}_curve_{nw,ne,se,sw}` x 8 | cell (15) | | 15 each, 120 |
| `dasher_bench_gate`, `dasher_penalty_door` | facing, open, right | | 16 each |
| `hockey_goal`, `basketball_stanchion`, `ice_resurfacer`, `ice_plant` | facing | | 4 each |
| `venue_unit_part` (hidden) | toward | | 6 |
| `player_bench`, `penalty_bench`, `scorers_table` | facing | shape (12) | 48 each |

1,429 states in all. The painted blocks carry most of them: one state per distinct 32 px cell
picture and turn, each a plain cube with one top texture, so they cost a texture each (250 small
sprites) and no geometry worth counting.

### Floors

Full opaque blocks at the floor level; everything else stands on them. Ice (all the `rink_ice*`
blocks) is as slippery as vanilla ice.

| Block | Metadata |
|---|---|
| `rink_ice` | 0 white (three drawings, turned at random by position), 1 red, 2 blue, 3 crease blue: solid paint for anything the markings below do not draw |
| `rink_rubber_floor` | 0 only: black rubber matting for behind the boards, the benches and the corners outside the curve |
| `rink_ice_line` | `kind * 2 + axis`; kind 0 red centre line (12 in), 1 blue line (12 in), 2 goal line (2 in); axis 0 the line runs along x (east-west), 1 along z. So a line across a rink running north-south is 0 (red), 2 (blue), 4 (goal) |
| `court_maple` | `finish * 2 + axis`; finish 0 natural (three drawings), 1 navy, 2 crimson, 3 grey (an apron); axis as above, the way the boards run: lay a court's boards along its length |
| `court_line` | `facing \| kind << 2`; kind 0 a boundary line along the edge the facing points at, 1 a corner (that edge and the one to its left, looking that way), 2 a centre line across the block; facing S 0, W 1, N 2, E 3 |

### Painted markings: anchors and painted blocks

The circles, the crease and the keys are pictures laid out round an **anchor**
(`rink_ice_spot`, `court_floor_anchor`). An anchor is a floor block showing the middle of its
picture; a **painted block** (`rink_ice_painted`, `court_painted`, metadata 0) shows the piece
of the nearest anchor's picture that falls on it, turned with the anchor. Fill the area round an
anchor with painted blocks, by hand or with `/fill`, and the marking appears; where the picture
has nothing, a painted block is plain ice or maple.

Anchor metadata is `facing | kind << 2`, facing S 0, W 1, N 2, E 3: the picture's *forward*.
A painted cell is found by `i` (cells to the anchor's right, looking forward) and `j` (cells
forward). Only cells on the same level are searched (five cells round on the rink, nine on the
court), nearest ring first; where two pictures could reach a cell, the nearest anchor with
something drawn there wins.

| Family / kind | Picture | Centred on | Cells to fill (i, j) |
|---|---|---|---|
| ice 0 | end zone face-off: 15 ft circle, hash marks, the L marks, the spot | the anchor's middle | -5..5, -5..5 |
| ice 1 | neutral zone spot | the anchor's middle | the anchor alone |
| ice 2 | centre ice: the red line across, the blue 15 ft circle and blue spot | the anchor's **left edge** (looking forward), its row's middle | -5..4, -5..5 |
| ice 3 | goal line, crease (6 ft radius, 8 ft wide) and the trapezoid behind the goal to the end boards | the anchor's **left edge**; forward is towards centre ice, the end boards 3.5 blocks behind | -5..4, -3..2 |
| court 0, 1, 2 | a basket end: baseline (along the anchor's back edge), sidelines at i = ±7, the key (natural, navy or crimson; its lines white where painted), free throw circle (dashed inside), restricted arc, three-point line (22 ft corners, 23 ft 9 in arc), lane marks | the anchor's middle; forward is into the court | -7..7, 0..8 |
| court 3 | centre court: the half-court line, the 6 ft and 2 ft circles, the sidelines | the anchor's middle | -7..7, -2..2 |

The two rink pictures centred on an edge are what a 26 wide rink needs: its middle is a block
line. `ArenaFloorLayouts.java` lists every non-plain cell `(i, j, cell)`; a generator may fill
just those, or the whole box (a plain painted block only costs its search).

Placed by hand, an anchor faces the way the placer looks; a sneak-click with an empty hand steps
the kind (and says which). The line blocks run the way the placer looks and step their kind the
same way.

### Dasher boards and glass

A board is one block high on the floor's level, 4 px thick on the **ice side** of its cell,
white with a yellow kick plate and a grey cap; the glass is a block of its own stacked on the
board, as many high as wanted (two along the sides, three at the ends). Facing is towards the
ice: a rink running north-south has its west boards facing east (meta 3), east boards west (1),
north boards south (0), south boards north (2).

| Block | Metadata |
|---|---|
| `dasher_board`, `dasher_glass` | facing. A run closes itself: where there is nothing of its layer beside it (or an open door), a straight draws an end post (an aluminium end cap on a board, a stanchion on glass) |
| `dasher_board_corner`, `dasher_glass_corner` | 45 degrees across a cell, mitred into the straights diagonally beside it. Facing: the board faces between that facing and the next clockwise; at a rink's NW corner 3, NE 0, SE 1, SW 2 |
| `dasher_board_curve_<corner>`, `dasher_glass_curve_<corner>` | the cell along the curve, 0-14 (table below); a sneak-click steps it |
| `dasher_bench_gate` | bits 0-1 facing, bit 2 open, bit 3 hinge on the right (looking at the ice from behind the board). Board height; benches have no glass |
| `dasher_penalty_door` | as the gate, with a glass leaf a block higher (the door draws translucent). A glass block above it is a fixed transom |

A click opens or shuts a door; it swings a quarter turn away from the ice. The glass beside the
cell above a penalty door ends with a post, as a frame's stanchion does.

**Closed boards, open glass (#406).** A straight board's box has always drawn its ends and
underside. The corner and every curve cell now do too: the curve is laid a cell at a time (its
cell is metadata, a sneak-click steps it), so a curve cut short, or a lone cell, showed the
hollow of the board and its cap. Between two cells the two ends lie on one radial plane facing
apart, and where a straight joins a corner or a curve the straight's end lies on the corner's,
again facing apart: each is inside the other's board, never seen, and they cannot fight, so no
state is needed. **The glass keeps its open ends**, straight, corner and curve alike: it is
0.75 px thick, the open end is that thin strip, and an end face would show through the pane as
a line at every joint. A run of straight glass ends in a stanchion (`end_l`, `end_r`); a curve
or corner cut short shows the strip.

### The curve, and laying a 61 x 26 rink

The corner is a true quarter circle of radius 8 blocks round a centre 8 blocks in from both
boards. Its ice face crosses fifteen cells, all inside the ice rectangle's 8 x 8 corner square;
each draws its stretch (the board's back reaches a quarter block into the cell outside, where
the straight's back does). Drawn as the **north-west** corner, cell `k` sits at offset
`(dx, dz)` from the ice's corner cell (the first ice cell in from the west and north boards):

| k | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 | 13 | 14 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| (dx, dz) | 0,7 | 0,6 | 0,5 | 0,4 | 1,4 | 1,3 | 1,2 | 2,2 | 2,1 | 3,1 | 4,1 | 4,0 | 5,0 | 6,0 | 7,0 |

The other corners are the same cells turned: with the ice spanning `x0..x0+25`, `z0..z0+60`,

| Corner block | Cell k at |
|---|---|
| `_nw` | `(x0 + dx, z0 + dz)` |
| `_ne` | `(x0 + 25 - dz, z0 + dx)` |
| `_se` | `(x0 + 25 - dx, z0 + 60 - dz)` |
| `_sw` | `(x0 + dz, z0 + 60 - dx)` |

**Worked example** (the "Venues Arena Test" build, floor at y 3, everything else at y 4): ice
`x 0..25, z 0..60`.

- Floor: `rink_ice` over the rectangle, then `rink_rubber_floor` on every corner-square cell
  whose nearest point to the curve's centre (8, 8 from the corner) is 8 or more blocks away
  (the cells wholly outside the curve); rubber round the outside.
- Straights: west `x -1, z 8..52` meta 3; east `x 26, z 8..52` meta 1; north `z -1, x 8..17`
  meta 0; south `z 61, x 8..17` meta 2. Curves: the fifteen cells of each corner block, meta k.
- Glass: `dasher_glass` (same meta) two high on the sides (y 5, 6), three on the end straights
  (y 5-7); `dasher_glass_curve_<corner>` two high on the curves. The third row on an end
  straight ends in a stanchion beside the curve by itself.
- Benches (east side): no glass over `z 23..28` and `32..37`, gates at each end of each stretch
  (`dasher_bench_gate` meta 1 at the north end, 9 at the south end), and `player_bench` meta 1
  at `x 28`. Penalty boxes (west): `dasher_penalty_door` meta 3 at `z 27` and 11 at `z 33`
  (air above), `penalty_bench` meta 3 at `x -3`, `scorers_table` meta 3 between.
- Lines: red centre row `z 30` (meta 0) outside the centre picture, blue rows `z 22`, `z 38`
  (meta 2), goal lines rows `z 3`, `z 57` (meta 4) on ice outside the goal pictures.
- Anchors (`rink_ice_spot`): centre `(13, 30)` meta 10 (north, kind 2); goals `(12, 3)` meta 12
  (south, kind 3: its left edge, looking south, is the x = 13 line) and `(13, 57)` meta 14
  (north); end zone face-offs `(6, 9)`, `(19, 9)` meta 0 and `(6, 51)`, `(19, 51)` meta 2;
  neutral spots `(6, 24)`, `(19, 24)`, `(6, 36)`, `(19, 36)` meta 4. Then `rink_ice_painted` on
  each picture's cells.
- Goals: `hockey_goal` meta 0 at `(13, 4, 3)` and meta 2 at `(12, 4, 57)` (posts on the goal
  line, 2 blocks wide astride x = 13).

The distances are NHL's to the nearest half block: goal lines 3.5 blocks in from the end boards,
blue lines 22.5 from the ends, end zone spots 6.5 off the middle and 6 out from the goal line.

A 45 degree chamfer approximates the curve if a builder wants fewer pieces: five
`dasher_board_corner` on the line `dx + dz = 4` (cells 0,4 to 4,0) cut the corner as an
octagon, the straights then starting at `dz = 5` and `dx = 5`.

### The court (29 x 15)

`court_maple` along the length, lines navy. With the court on `x c..c+14, z c'..c'+28` running
north-south: `court_floor_anchor` at the middle of each baseline row (`(c + 7, c')` facing south,
`(c + 7, c' + 28)` facing north; kinds 0-2 for the key) and at centre court
(`(c + 7, c' + 14)`, kind 3); `court_painted` over rows 0-8 and 12-16 from each end as the
table above says; `court_line` edge pieces (facing outward) for the sidelines in rows 9-11 and
17-19; natural maple (meta 1) everywhere else, a grey apron (meta 7) round it. Each
`basketball_stanchion` stands in the second row beyond its baseline, on column `c + 7`, facing
the court.

### Units

Drawn whole by their master; `/setblock` the master alone and it fills its footprint with
`venue_unit_part` cells where they are free (cells offset in the model frame, facing north, +x
east, +z away from the front):

| Block | Metadata | Footprint | Where |
|---|---|---|---|
| `hockey_goal` | facing: the mouth | 2 x 2: the master, +x, and the row behind | the master on the goal line row; posts on the line (the middle of the row), 2 blocks wide on +x |
| `basketball_stanchion` | facing: towards the court | 11 cells, 5 high (OBJ: rim at 10 ft, 72 x 42 in glass backboard, a shot clock counting 24 to 0) | the master in the **second** row behind the baseline, on the court's middle column; the backboard's face is 1.22 blocks inside the baseline |
| `ice_resurfacer` | facing: its front | 2 wide x 3 long x 2 high; the master is the left-middle cell | parked |
| `ice_plant` | facing: its front | 2 wide x 1 deep x 2 high | back of house |

The stanchion is real size rather than the two or three blocks first asked for: the rim has to
be 10 ft over a real size court.

### Benches and the scorer's table

`player_bench` (a padded seat, no back), `penalty_bench` (seat and back) and `scorers_table`
(an LED front, an animated texture with an `_e`, drawn by OptiFine or Core's `CsmEmissiveOverlay`):
metadata the facing, the way the
sitter or scorer faces. Side by side they join; a run's ends are drawn by actual state, and a
run turns L and T corners by itself (below). A click sits on a bench (Core's seat entity, one a
block).

### Runs that turn corners (#428)

The benches and tables that join side by side turn L and T corners by themselves, as vanilla's
stairs do: the arena's player and penalty benches and scorer's table, the ballpark's dugout
bench, rail and canopy, the football team bench and the substitutes' shelter, the court
players' bench, the bowling settee (its straights) and shoe counter, and the concourse's
concession counter, back counter, suite bar and drink rail. Each keeps one actual-state
property, `shape` (Core's `CsmRunShape`, worked out by `CsmRunCorners`, see
`BLOCK_AND_ITEM_BASE_CLASSES.md`), in place of `end_l` and `end_r`:

- one with another of **its own block** behind it, facing across it, is an **outside corner**:
  its front (the seat, the LED front, the counter front and top) wraps round the outside of the
  L, and anything at its back (a backrest, the shelter's back panel, the bar's work surface)
  meets the other run's inside it;
- one with another in front of it facing across it is an **inside corner**: the fronts meet in
  the inside of the L and the backs run round its outside;
- each corner has a short form for an L of a corner and one block, with the end drawn on its own
  run's side; two runs back to back, or side by side facing opposite ways, stay two runs.

A run joins only its own block (`VenueRunCorners.shape`): venue names have no colour suffix,
so Core's family rule would join a dugout bench to the dugout rail. A corner's box covers the
whole block across at the piece's height. Only the facing (and the concession counter's finish)
is stored, so worlds saved before the corners load unchanged.

The corner models are cut from each run's straight body by `gen_venues_common.py`'s
`outer_corner` and `inner_corner`: every element that runs the block's width makes its own L
(the other run's piece, the body turned a quarter, carries through the corner; the block's own
run butts against it), and a fitting under it (a leg, a bracket) is the other run's where it
still stands under that run. Each is drawn facing north turning right; its mirror image turns
left at the block's own facing. The concession counter's outside corner is the corner block's
own model (it turns left) and its mirror image.

Two hand-placed corner blocks stay and keep working: `bowling_settee_corner` (the curved quarter
of a horseshoe) and `concession_counter_corner` (an outside corner). A straight beside one that
turns into it counts that side joined and draws no end against it.

Left straight: the house ball rack, the backstroke flags, the golf bench and the skate park's
grind rail and ledge (a rack of balls, a line of pennants over a lane, a bench on a course and a
grind rail run straight), the box office window (a two-block ticket window set into a flat
facade, its upper cell an invisible part), the press box (its own corner), and the stadium
seats, bleachers, bleacher frames and dasher boards (rows and banks that end, and the boards'
own corner and curve pieces).

## Scoreboards and AV (Arena tab)

Written by `dev-env-utils/scripts/gen_venues_av.py` (`--check` holds `ScoreboardSize.java` too,
`--fragments` prints the tab). Everything a player sees at a distance is baked; three renderers
draw only what changes (the scoreboard's screens, the ribbon board's scrolling text, the banners'
lettering), each within its tile entity's render range, and nothing ticks.

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `centre_hung_scoreboard`, `_small` | facing | | 4 each |
| `led_ribbon_board` | facing, pattern (16) | phase (4) | 64 |
| `led_ribbon_board_corner` | facing, pattern (16) | | 16 |
| `led_ribbon_board_text` | facing | phase (4) | 16 |
| `championship_banner`, `_small`, `retired_number_banner`, `_small` | facing | | 4 each, 16 |
| `line_array_speaker`, `broadcast_camera_platform` | facing | | 4 each |
| `venue_catwalk` | | north, east, south, west | 16 |

144 states in all. Thousands of ribbon blocks are 64 states and 16 small models between them.

### Units, hung

The scoreboards, the banners and the speaker cluster are **hung** units
(`BlockVenueUnit(name, true, cells, boxes)`): their item places them against the underside of a
truss or ceiling, the cell clicked under being the unit's top layer, and the master as many cells
below it as the footprint reaches above the master. A `/setblock` names the master, which then
fills its parts as every unit does:

| Block | Footprint | Master | `/setblock` the master at |
|---|---|---|---|
| `centre_hung_scoreboard` | 12 x 8 casing (13 x 9 cells, the edge cells half full), 9 tall: bottom ring, 6-tall screens, top ring, rigging | middle cell of the bottom layer | 9 below the truss's underside block, over the floor's centre |
| `centre_hung_scoreboard_small` | 6 x 4 (7 x 5 cells), 5 tall: half-block rings, 3-tall screens | middle cell of the bottom layer | 5 below |
| `championship_banner`, `retired_number_banner` | 2 wide, 3 tall | the left cell, looking from the north at a north-facing banner, of the middle row | 2 below the truss; the banner reaches to +x at facing north |
| `championship_banner_small`, `retired_number_banner_small` | 1 x 2 | bottom cell | 2 below |
| `line_array_speaker` | 1 x 1, 3 tall | middle cell | 2 below |
| `broadcast_camera_platform` | 2 x 2, 2 high (stands) | front-left (the lens looks north, +x and +z behind) | on the floor |

The scoreboard's facing only turns its long faces: facing north or south puts the 12-wide faces
to the north and south. Its cells are worked out in code from its shell boxes
(`BlockVenueUnit.cellsOf`, the generator's footprint rule): the shell is half a block thick, so
about 480 invisible parts, not the thousand a solid box would claim; the hollow inside stays air.

### The centre-hung scoreboard

The OBJ draws the casing, the corner posts, the rigging (a hoist frame and four bridles up to a
shackle in the top cell), the two LED rings (an animated chase, with an `_e` that OptiFine or Core's
`CsmEmissiveOverlay` draws) and the
screens dark, so the board is there at any distance. `TileEntityScoreboardRenderer` draws over
the screens, fullbright, within 160 blocks (capped by the performance mode):

- **Score**: home and away names on bars in the teams' colours, the scores under them in amber,
  the clock in a panel in the middle in yellow, PERIOD and the period under it, SHOTS at the foot.
- **Video**: the idle video (32 frames of an invented intro and a MAKE SOME NOISE meter, 4 frames a
  second) over the top four-fifths, and a strip along the foot: home colour, HOME 2, the period,
  the clock, 1 AWAY, away colour.

A click anywhere on the board opens its editor; a sneak-click with an empty hand starts or stops
the clock (the action bar says which, and at what time); so does a **rising redstone edge at any
of its cells** (a part passes its neighbour changes to the master, `IVenueUnitListener`). The
board is one signal: it counts as powered while any cell is, so a second wire turning off, or an
unpowered neighbour changing, is not an edge (`BlockVenueUnit.isUnitPowered`).

**The clock never ticks.** While it runs the time left is `clk - (worldTime - t0) / 2` tenths,
worked out each frame from the world's time, so every client shows the same tenth. From a minute
up it reads `M:SS`, under it `S.T`. At 0.0 it stops counting; in mode 0 the screens go back to the
video.

**The editor** (GUI id 70): home and away names, scores and shots (with +1 buttons), colours
(click to step, shift-click back), the period, the clock and a period's length (`m:ss`, `ss.t`
or `m:ss.t`), the screens' mode, Start/Stop, Reset (stops it and sets it to the length) and Done.
The clock field is sent only if it was edited, so a running clock is not set back to when the
screen opened. It sends `ScoreboardPacket` (APPLY, TOGGLE, RESET), its strings bounded on decode
and cleaned again by the tile entity.

**NBT** (`/blockdata` on the master):

| Key | Meaning |
|---|---|
| `home`, `away` | team names, up to 12 printable ASCII characters (default HOME, AWAY) |
| `hs`, `as` | scores, 0-999 |
| `hsh`, `ash` | shots, 0-999 |
| `per` | the period, up to 4 characters (`1`, `OT`, `Q4`) |
| `clk` | the clock, tenths of a second: the time left when last started or stopped (12000 = 20:00) |
| `len` | a period's length, tenths; what Reset sets |
| `run` | `1b` while running; set it without `t0` and it starts now |
| `t0` | the world time it started at, written only while running |
| `mode` | 0 score while running and video while stopped (default), 1 always score, 2 always video |
| `hc`, `ac` | team colours, 0-15 (below) |

```
/setblock 13 20 30 csm:centre_hung_scoreboard 2
/blockdata 13 20 30 {home:"WOLVES",away:"BIRDS",hs:3,as:2,hsh:31,ash:24,per:"3",clk:7215,hc:0,ac:9}
/blockdata 13 20 30 {run:1b}
```

**Team colours** (`VenueColours`, the index stored): 0 navy, 1 royal blue, 2 ice blue, 3 teal,
4 green, 5 forest green, 6 gold, 7 orange, 8 red, 9 crimson, 10 maroon, 11 purple, 12 black,
13 silver, 14 white, 15 brown. A team bar light enough to lose white lettering gets dark lettering.

### The LED ribbon board

| Block | Metadata |
|---|---|
| `led_ribbon_board` | bits 0-1 facing (the way the LED face looks), bits 2-3 pattern: 0 navy and ice blue sweep, 1 crimson and gold chevrons, 2 green and white chase, 3 white crawl (LET'S GO) |
| `led_ribbon_board_corner` | as the straight; the facing is the dasher corner's (the band faces between it and the next facing clockwise: east = south-east, a bowl's north-west corner) |
| `led_ribbon_board_text` | facing |

A band is 1 block tall on the **back** of its cell (3 px deep), so it goes in the air cell in
front of a tier's fascia, facing the floor. Placed by hand it looks back at the placer; a
sneak-click with an empty hand steps the pattern. No tile entity, no renderer: one animated
64 px texture holds the four patterns, each four blocks long, and each block shows the quarter its
**phase** (actual state: its position along the band, counted to the right as seen) picks. Every
block of every band keeps time with every other, so straights side by side play one sweep.

**45 degree corners**, drawn as at a bowl's north-west corner: a corner at `(x, z)` meets the
straight along x at `(x + 1, z)`, the straight along z at `(x, z + 1)`, and the next corner at
`(x - 1, z + 1)`. A bowl corner chamfered over `n` cells: straights along the north row up to
`x0 + n`, corners from `(x0 + n - 1, z0)` down the diagonal to `(x0, z0 + n - 1)`, straights down
the west column from `z0 + n`. Corners show phase 0, so a sweep restarts round them. Only the
inside (concave) corner is drawn; a band round a balcony's outside corner is still open.

**Scrolling text**: put `led_ribbon_board_text` at the **left end** (as seen from the floor) of
a straight run. Its renderer draws a band in the background colour over the run (this cell and
the straights to its right facing the same way, up to 256, stopping at a corner, a gap or another
text piece) and the text on it, sliding left and coming round again three blocks after its end;
speed 0 centres it, still. One display list of the text's glyphs is replayed for each copy; two GL
clip planes cut the copies at the run's ends. The run is walked again at most once a second. A
click opens the text editor (GUI id 71): the text, its colour, the band's colour, the speed.

NBT: `txt` (up to 64 characters), `fg`, `bg` (colours), `spd` (0 still, 1 slow 1 block/s, 2
medium 2, 3 fast 4).

```
/setblock 0 12 -6 csm:led_ribbon_board_text 0
/blockdata 0 12 -6 {txt:"WELCOME TO THE ARENA",fg:6,bg:12,spd:2}
```

### Banners

Cloth and trim are baked, tinted (tint 0 the cloth, 1 the trim) from the tile entity by a block
colour handler, so a colour change rebuilds the chunk section (`getBakedModelKey` is the two
colours); the three lines are `TileEntityVenueBannerRenderer`'s, on both faces, lit as the cloth
is, within 128 blocks: the top line, the big line (a year or a number, up to 8), the bottom line
(up to 24), each shrunk to the cloth's width. A click opens the text editor.

NBT: `l1`, `l2`, `l3`, `bc` (cloth), `tc` (trim), `fc` (lettering). Championship banners start
CHAMPIONS / 2026, white on navy with gold trim; retired numbers PLAYER / 00, white on crimson
with white trim.

```
/blockdata 4 26 0 {l1:"CHAMPIONS",l2:"2026",l3:"NATIONAL HOCKEY CUP",bc:0,tc:6,fc:14}
/blockdata 8 26 0 {l1:"SMITH",l2:"19",l3:"1998 - 2012",bc:9,tc:14,fc:14}
```

### Speakers, camera, catwalk

`line_array_speaker`: nine cabinets hung from a fly bar, curling into a J (OBJ). Metadata the
facing (the way the cabinets point). `broadcast_camera_platform`: a 2 x 2 riser with rails on
three sides and a studio camera on a pedestal, its lens to the open front. `venue_catwalk`: bar
grating at the bottom of its cell; a rail (toe board, mid and top rail) on every side with no
catwalk beside it, so a run closes itself. Nothing stored. Venues may not need Roads, so this is
not Roads' truss catwalk.

### Costs

Measured 2026-10-30 in the "Venues Arena Test" world (dev client, all modules, 854 x 480,
render distance 12, the frame cap lifted), from the stands looking at the board and 298 ribbon
blocks (three runs along each side, the north run with its corners and a text run), all in one
session:

| What | How | Cost |
|---|---|---|
| Large scoreboard's screens, video layout | `client_profile_rendering`, 6 s warm-up | 35 us a frame |
| the same, score layout | the same | 29 us a frame |
| the same, frame level | `/csm renderpass skip venueScoreboard`, A/B/A | render work 0.89 / 0.85 / 0.89 ms: about 40 us |
| 298 ribbon blocks (straights and corners) | delete and difference, A/B/A | render work 0.86 / 0.86 / 0.86 ms: below what a frame measure resolves |
| a ribbon text run (21 cells) | profiler | 8.8 us a frame |
| a banner's lettering | profiler | 2.3 to 3.5 us a frame |

So the ribbon board is free at any length (it is chunk geometry and an atlas animation), a board
costs about as much as one dynamic guide sign, and the text and banners are small. Toggles for
A/B: `venueScoreboard`, `venueRibbonText`, `venueBanners`.

### Traps

- **A hung unit's master is not where you clicked.** Placed by hand, the cell under the truss is
  the top layer; by `/setblock` the master is named, which on the large scoreboard is 8 cells
  below the top of its casing. Its rigging cell reaches one more.
- **A unit's screen packet names its master,** which on a scoreboard may be eleven blocks from
  the cell clicked, so reach is to the nearest point of the unit's outline
  (`VenuePackets.canReach`), not to the master. The player must also be allowed to build there.
- **The text editor sends only what changed.** `VenueTextPacket` carries a mask of the lines and
  choices that follow; `applyText` leaves a null line and a negative choice alone. A holder that
  sets every line it has a slot for would undo another player's edit.
- **Breaking a part breaks the master,** so a part's `removedByPlayer` asks for that too: spawn
  protection and a Forge `BreakEvent` at the master. Placing asks for every cell in one
  multi-block place event.
- **Parts find their master by walking,** up to 64 steps (a scoreboard's far corner is about
  twenty).
- **The video is not a block texture.** It is bound on its own and its frame picked from the time,
  so OptiFine's or VintageFix's animation trimming cannot stop it; nothing names it in a model, so
  the integrity tool lists it as unused.
- **The scoreboard's casing is baked; a baked model is culled with its master's chunk section.**
  The master is the bottom layer's middle cell, so looking up past the board's top edge with that
  section out of view can drop the board for a frame. The renderer is not global, so screens and
  casing go together.
- **A ribbon's sweep restarts at a corner** (corners show phase 0), and only the inside corner is
  drawn.
- **The ribbon text stops at the first cell that is not a straight facing its way**, including a
  corner: put a text piece on each straight that should carry text.
- **The ribbon text's clip planes** are fixed-function GL; a shader pack may ignore them and show
  the copies past the run's ends.
- **A banner's colours are baked** (tint), so changing them rebuilds its chunk section; its words
  are not.
- **The scoreboard GUI sends the clock only if it was edited**, or opening the editor during play
  would set a running clock back to the moment the screen opened.

## The concourse and premium spaces (Concourse tab)

Written by `dev-env-utils/scripts/gen_venues_concourse.py` (`--check`, `--fragments`); the
scanner and turnstile sounds by `gen_venues_sounds.py` (synthesised, no `--check`). Everything
is baked models: no renderer, nothing ticks. The only tile entities are the concession sign's
(Core's wayfinding panel) and the team store fixtures' two colours.

### Use these existing blocks

A concourse shares a lot with a supermarket, a kitchen, a bar and a station, and CSM already has
those. Venues requires none of their modules, so nothing here is copied from them: build with
these where the module is installed.

| Need | Block (registry name) | Module |
|---|---|---|
| Fountain drinks | `fountain_machine_red`, `fountain_machine_blue` | Furnishings (Market & Store) |
| Bottled drinks, beer | `reach_in_cooler_black`, `_white`; `ice_cream_case_white`; `ice_merchandiser_*` | Furnishings (Market & Store) |
| Hot food, rotisserie | `hot_food_case_steel`, `rotisserie_oven_steel` | Furnishings (Market & Store) |
| Registers and card readers on the counter | `pos_terminal_black`, `card_terminal_stand_black`, `cash_register_brass` | Furnishings (Market & Store) |
| Cups and lids, condiments | `cup_counter_grey`, `_walnut`; `coffee_bar_grey` | Furnishings (Market & Store) |
| Draught beer at a bar | `beertap`, `beerrack` | Furnishings (Furniture) |
| Suite and bar stools | `bar_stool_oak`, `_walnut`, `_white` (seat at 12 px: right for the drink rail and the suite bar) | Furnishings (Residential) |
| Suite and concourse TVs | `wall_tv_black`, `large_wall_tv_black`, `xl_wall_tv_black`, `giant_wall_tv_black` (the sports channel; the food and drinks menu channels are a restaurant's) | Furnishings (Residential) |
| Team store rails, tables, mannequins | `clothing_rail_chrome`, `round_rack_chrome`, `apparel_table_oak`, `_white`, `mannequin_black`, `_white`, `dress_form_*`, `security_gate_grey`, `shop_*` (working shops) | Furnishings (Market & Store) |
| Entry security | `metal_detector` (Walk-Through Metal Detector) | Life Safety (Emergency Services) |
| Bag check | `airport_xray_scanner`, `airport_security_roller`, `airport_security_trays` | Transit |
| Queue lines | `airport_queue_stanchion_black`, `_blue` | Transit |
| Restrooms | toilets, urinals, `trough_sink_*`, hand dryers, toilet partitions | Furnishings (Residential) |

Not built for that reason: a security arch (Life Safety's), coolers, a fountain machine,
registers, stools and TVs. What the stadium has and those do not is below.

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `concession_counter` | facing, finish (16) | shape (12) | 192 |
| `concession_counter_corner` | facing, finish (16) | | 16 |
| `concession_back_counter`, `suite_bar_counter`, `suite_drink_rail` | facing | shape (12) | 48 each, 144 |
| `concession_sign` | facing | (wayfinding face, unlisted) | 4 |
| `concession_menu_board` | facing, layout (16) | | 16 |
| `hot_dog_roller_grill`, `popcorn_machine`, `pretzel_warmer`, `nacho_cheese_dispenser`, `soft_serve_machine` | facing, on | | 8 each, 40 |
| `beer_kiosk` | facing | | 4 |
| `stadium_turnstile` | facing, ticketed, open | | 16 |
| `stadium_ticket_scanner` | facing, result (3) | | 12 |
| `jersey_wall_rack` | facing, numbered | | 8 |
| `hat_wall`, `team_apparel_table`, `jersey_mannequin` | facing | (colours in the tile entity) | 4 each, 12 |

464 states. Facing is always bits 0-1, **S 0, W 1, N 2, E 3**, towards the customer, reader or
shopper; every model's back is at +z.

### Placing (metadata and NBT)

| Block | Metadata | Notes |
|---|---|---|
| `concession_counter` | `facing \| finish << 2`; finish 0 stainless, 1 navy, 2 crimson, 3 black | A block-high counter (top at 16 px, so a terminal set on it stands at its cell's floor); the front panel faces the customers, an open shelf behind. Side by side they join; a run's ends draw end panels. Runs turn L and T corners by themselves (`shape`, actual; an outside corner is drawn as the corner block). A sneak-click with an empty hand steps the finish |
| `concession_counter_corner` | as the counter | The **outside** corner: fronts on its facing and the side a quarter turn to its left (looking that way). At a stand's north-west corner it faces north; the north run joins it on its east side, the west run (facing west) on its south side, and neither draws an end panel there. Optional now that the straights turn corners themselves; it stays for builds that hold it |
| `concession_back_counter` | facing (towards the server, its doors) | Stainless cabinets, worktop, a 4 px backsplash rising into the cell above. Joins and turns corners as the counter does |
| `concession_sign` | facing | Core's wayfinding panel (`WAYFINDING_PANELS.md`): cells side by side and stacked are one sign, lit by default. Presets: HOT DOGS (red), BEER (black and gold), PIZZA (orange), SNACKS (blue), GRILL (black), SWEETS (pink), DRINKS (teal), CONCESSIONS, TEAM STORE. A price list is four lines typed in its editor. `/blockdata x y z {l1:"PIZZA",s:"laboratory",al:"c",m:"wall"}` |
| `concession_menu_board` | `facing \| layout << 2`; 0 hot dogs and grill, 1 beer and drinks, 2 pizza and snacks, 3 sweets | A unit 3 wide x 2 tall on the back of its cells (against the wall). The master is the **bottom middle** cell; `/setblock` it and it fills its five parts. A sneak-click steps the menu |
| `hot_dog_roller_grill`, `popcorn_machine`, `pretzel_warmer`, `nacho_cheese_dispenser`, `soft_serve_machine` | `facing \| on << 2` | Countertop machines standing at their cell's floor: put them on a counter. A click switches one on or off (light 6, 10, 8, 6 and 4 on). On, the sausages glisten, the kettle pops, the warmer and the cheese pump glow, the soft-serve display reads ready |
| `beer_kiosk` | facing | A unit 2 wide x 1 deep x 3 tall: a counter with four taps on a T-bar, a DRAFTS price board behind, a lit COLD BEER canopy on two posts. Its other cells are at +x of the master, which is the viewer's **right** cell looking at its front. A click pours (a sound) |
| `stadium_turnstile` | `facing \| ticketed << 2 \| open << 3` | People pass from its front (the end with the green arrow, the way it faces) to its back. Free (bit 2 clear): walking in from the front the arms index a third of a turn and let you through; from the back the arm is a barrier. Ticketed: locked both ways (red cross) until a ticket is scanned on it or at a scanner within two blocks, then open one way until one person is through, or for 3 s. Leave bit 3 clear: the server sets and clears it. A creative player's sneak-click with an empty hand switches free and ticketed |
| `stadium_ticket_scanner` | `facing \| result << 2`; leave result 0 | A click with an unscanned Venue Ticket opens the nearest shut ticketed turnstile within two blocks on its level (green ring, a chirp) and marks the ticket scanned; a stub or no ticket is refused (red ring, a buzz) |
| `suite_bar_counter` | facing (towards the guests) | Walnut front, stone bar top (16 px), LED under the lip, a brass foot rail, the server's work surface behind. Joins and turns corners |
| `suite_drink_rail` | facing (towards the event floor) | An oak ledge at 16 px reaching 8.5 px back over the guests' side, on a slim panel, with a foot bar. Put bar stools in the cells behind it. Joins and turns corners |
| `jersey_wall_rack` | `facing \| numbered << 2` | On the wall behind it: a waterfall arm with three jerseys, the front one numbered 19 when bit 2 is set (placed by hand: numbered, or blank if placed while sneaking) |
| `hat_wall`, `team_apparel_table`, `jersey_mannequin` | facing | Nine caps on slatwall (on the wall behind); folded tees in stacks on a nesting table; a mannequin in a jersey with the number on its back |

**Team colours.** The four team store fixtures share one grey set of models: the garments carry
tint 0 (the team colour) and tint 1 (the trim: cuffs, hem stripes, collar, numbers, a cap's
brim and logo). Their tile entity (`TileEntityTeamColour`, `tileentityvenueteamcolour`) keeps
`c` and `t`, `VenueColours` indices (0 navy ... 14 white; the scoreboard's list), default navy
and white. A click with an empty hand steps the team colour, a sneak-click the trim, and the
action bar names it. `/blockdata x y z {c:9,t:6}` is crimson and gold.

**Venue Ticket** (`venue_ticket`, item): ADMIT ONE, stacks to 16. Crafted four at a time from
paper and any dye (Core's recipes, conditional on `csm_venues`). Scanning splits one ticket off
as a stub (NBT `scanned:1b`); a creative player's tickets are not used up.

### Costs

Every concourse block is chunk geometry and atlas textures. The four menu pictures are the
largest textures (256 px each, with `_e` copies for OptiFine's emissive layer: about 1 MB of
atlas); the popping and sausage animations are 16 px strips. The turnstile's
`open` change and the scanner's ring are one block update each, scheduled, never a ticking tile
entity. A team store fixture's colour change rebuilds its chunk section, once.

### Traps

- **The counter tops are a block high on purpose.** Furnishings' countertop pieces read only
  Furnishings' own counters for their drop (`SurfaceRest`); on anything else they stand at the
  floor of their cell. A 16 px top is where they then sit, and so do this tab's machines.
- **A run turns only into its own block.** A concession counter never turns into the back
  counter or the bar, and the corner block is an outside corner only; the straights draw their
  own inside corners.
- **The turnstile's one way is collision by where you stand.** The arm's box is added only for an
  entity whose middle is past the cell's middle and that does not already overlap the arm (or
  always, while locked). The overlap test is not optional: the server sends a player back when a
  move ends inside a collision box they were not inside before, so an arm that appeared the tick
  their middle crossed it stopped every player dead in the lane (found in game). A mob or item has
  no "from", so a locked turnstile stops everything and a free one stops only what is behind it.
- **Who closes the turnstile:** a free one, a scheduled update that reschedules itself every
  5 ticks while a living entity is in the cell. A ticketed one is one ticket for one player: it
  shuts the moment a player seen in its front half has cleared the arm at the back, so a second
  person behind them needs a ticket. If nobody goes through it shuts after 3 s, or after 10 s with
  a player standing in it. Do not set bit 3 in a `/setblock`: without the scheduled update it
  stays open until something walks through.
- **The menu board's master is in the middle**, unlike the kiosk's (an end cell). A `/setblock`
  names the master; its parts are `venue_unit_part`.
- **The machines are translucent-layer blocks** (glass and sneeze guards), so they sort with the
  world's other translucent faces. A concourse of hundreds of them is still small.

## The exterior and the shared outdoor pieces

Written by `dev-env-utils/scripts/gen_venues_exterior.py` (`--check`, `--fragments`). The arena's
outside and entry (the marquee, the blades, the box office) are in the Concourse tab, after the
concourse; the pieces every outdoor venue shares (bleachers, the press box, the ticket booth, the
stadium light towers) in Seating & Venue, after the bowl. Everything is baked models; the one
renderer is the marquee's, one per board. Nothing ticks: the light heads' field lighting (below)
is placed by Core a few cells a tick when a head is switched, loaded or random-ticked.

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `marquee_board`, `marquee_board_controller` | facing, double | left, right, up, down | 128 each, 256 |
| `marquee_pylon` | facing | up, down | 16 |
| `venue_gate_blade`, `venue_section_blade` | facing | (wayfinding face, unlisted) | 4 each, 8 |
| `venue_blade_bracket` | facing | plate, tip | 16 |
| `box_office_window` | facing, legend (4) | end_l, end_r | 64 |
| `aluminium_bleacher`, `aluminium_bleacher_aisle` | facing, seat | end_l, end_r, back | 64 each, 128 |
| `aluminium_bleacher_frame` | facing | post_l, post_r | 16 |
| `press_box_module` | facing, wall, corner | end_l, end_r | 64 |
| `ticket_booth` | facing | | 4 |
| `stadium_light_pole`, `stadium_light_lattice` | facing | base | 8 each, 16 |
| `stadium_light_head`, `_small` | facing, lit | (tile entity: the field's light-up air, the last redstone seen) | 8 each, 16 |

604 states. The aisle block carries the seat property it never sets (it is the same class), so
half its 64 are never reached.

### Placing (metadata and NBT)

Facing is bits 0-1, **S 0, W 1, N 2, E 3**: towards the reader, the customer or the field; every
model's back is at +z.

| Block | Metadata | Notes |
|---|---|---|
| `marquee_board` | `facing \| double << 2` | One cabinet cell of a board built to any size up to 48 x 24. Single-sided (bit 2 clear) the cabinet is on the back of its cell, its screen 7 px out from the wall; double-sided it is centred in its cell with a screen on each face, for a pylon. Cells of the same facing and sidedness side by side and stacked are one board, framed round the outside only. By hand: faces the placer, double-sided if sneaking |
| `marquee_board_controller` | as the board | The board's **bottom-left cell as the front's reader sees it**: the board is as wide as the cells running to the reader's right of it, as tall as the cells running up from it. A click opens the editor (three lines, the mode, the text and background colours) |
| `marquee_pylon` | facing | A 10 px deep clad slab centred in its cell, under a double-sided board; a plinth where no pylon is below, a cap where none is above. Stack it and set it side by side |
| `venue_gate_blade`, `venue_section_blade` | facing (along the wall, for a projecting blade) | Core's wayfinding panel, lit, double-sided and hung by default: GATE / A, and SECTIONS / 101 - 112 with an arrow up. Presets: gates A-F, BOX OFFICE, WILL CALL, TEAM STORE, ENTRY; section ranges, SUITES / CLUB LEVEL, ALL GATES, ACCESSIBLE SEATING |
| `venue_blade_bracket` | facing: the way the arm reaches out from the wall | Put it in the cell over a blade's top cell, so the blade's rods reach it; a blade two cells out takes two brackets in a line. The cell against the wall draws the plate and knee brace, the outer end a cap. By hand, clicked on a wall it reaches away from it |
| `box_office_window` | `facing \| legend << 2`; legend 0 BOX OFFICE, 1 WILL CALL, 2 TICKETS, 3 blank | A unit two blocks tall set into a wall: the master is the lower block (panel and counter ledge with the deal tray), the part above it the glass with a speaking grille under a lit header (light 7 unless blank). Windows side by side are a run with end jambs only at its ends. A sneak-click with an empty hand steps the header. For one header across a run, set the windows blank and hang a `concession_sign` (presets BOX OFFICE, WILL CALL, TICKETS) above |
| `aluminium_bleacher` | `facing \| seat << 2` | The row's deck filling its cell (planks over a closed riser); with bit 2 its seat plank in the cell above, at the back, half a block over the deck. Bit 2 clear is a plain deck: the front cell of a 2-deep row |
| `aluminium_bleacher_aisle` | facing | A deck with a half step at the back of the cell above, the aisle's tread between rows. It continues a row, so rows beside it stay open |
| `aluminium_bleacher_frame` | facing | The understructure: fill every cell under the rows down to the ground. A ledger under each riser, and a post with a diagonal brace every third cell and at each end |
| `press_box_module` | `facing \| wall << 2 \| corner << 3` | A unit two blocks tall on the front edge of its cells (the master below). Window: siding to desk height, a writing ledge inside, tinted glass leaning out, a fascia; wall: siding up to the fascia. A corner also walls its left side looking the way it faces: build the box clockwise, each corner facing the run that leaves it (north-west corner faces north, north-east east, south-east south, south-west west). A slab roof on top closes it. By hand: a window, a wall if sneaking |
| `ticket_booth` | facing: its window | A unit 2 x 2 x 3 (OBJ): the master is the front cell on the customer's right; the booth reaches a block to the customer's left and a block back. Light 7 (its TICKETS band) |
| `stadium_light_pole`, `stadium_light_lattice` | facing (the head's; the monopole's step bolts are on its back) | Stack as tall as wanted; the bottom cell stands on a concrete pier |
| `stadium_light_head`, `_small` | `facing \| lit << 2` | A unit on top of the shaft: the master is the bottom middle cell, in the cell over the shaft's top; the head is 5 wide and 3 tall (20 floodlights) or 3 wide and 2 tall (6). Facing is the way the floodlights aim, tipped 20 degrees down, and the way its footprint of field lighting lies (below). A click with an empty hand switches it, and so does redstone at the master, on the signal's edges; by hand it is lit and aims at the placer |

**Bleacher rows** rise a block at a time, as the bowl's do. With the bleacher facing north and
its front row at `z`: a **2-deep row** is a plain deck (meta 2) at `z` and a seat block (meta 6)
at `z + 1`, the next row starting a block up at `z + 2`; a **1-deep row** is one line of seat
blocks, each row a block up and a block back. The aisle column takes `aluminium_bleacher_aisle`
in the seat cells (a plain deck in a 2-deep row's front cell). Fill the cells under every row
with frame blocks. The planks are the steps a bleacher is climbed by (the plank is 0.5 block
over the deck, the next deck 1); a click with an empty hand on a seat block's deck sits on its
plank (Core's seat entity).

**Marquee NBT** (`/blockdata` on the controller):

| Key | Meaning |
|---|---|
| `l1`, `l2`, `l3` | the lines: printable ASCII, 32, 32 and 48 characters; the first biggest, an empty line leaves no gap |
| `mode` | 0 text and video in turn, eight seconds each (default), 1 text only, 2 video only |
| `fg`, `bg` | text and background colours, `VenueColours` indices (the scoreboard's list) |

```
/fill -36 8 51 -23 12 51 csm:marquee_board 0
/setblock -36 8 51 csm:marquee_board_controller 0
/blockdata -36 8 51 {l1:"TONIGHT 7PM",l2:"WOLVES VS BIRDS",l3:"TICKETS AT THE BOX OFFICE",fg:6,bg:0}
```

That is the "Venues Arena Test" entry's board: 14 x 5 on the south face of the wall at `z 50`,
facing south, so its reader looks north and the controller is its west end. The plaza's board
on a pylon is double-sided (meta 4): `marquee_pylon` meta 0 at `x -37..-32, y 4..6`, then
`marquee_board` meta 4 over `x -38..-31, y 7..9` with the controller at `(-38, 7, 60)`.

The other placements in that world: `box_office_window` meta 4, 0, 0, 8 at `x -40..-37, y 4,
z 50` (WILL CALL, two BOX OFFICE, TICKETS); a gate blade meta 3 at `(-19, 8..9, 51)` under a
`venue_blade_bracket` meta 0 at `(-19, 10, 51)`, and a two-cell section blade meta 3 at
`(-17, 9, 51..52)` under two brackets; and the field corner south of the arena, a bleacher of
two 2-deep and four 1-deep rows facing north at `x -6..8, z 100..107` with its aisle at `x 1`,
the press box on a platform behind it, a `ticket_booth` meta 2 at `(12, 4, 100)`, and a monopole
at `(-10, 4..23, 104)` and a lattice tower at `(14, 4..23, 106)`, each with a
`stadium_light_head` meta 6 on top.

### The marquee's picture

`TileEntityMarqueeRenderer` draws the board's picture once, as one quad (and the text's one
display list) across the board inside the frame's lip, fullbright, with a second face for a
double-sided board, within 192 blocks plus the board's size (capped by the performance mode).
The **text** is the three lines centred between two thin rules on the background colour, each
line shrunk to fit across; the **video** is the centre-hung scoreboard's idle video
(`textures/blocks/venues/av/scoreboard_video.png`, 32 frames of 128 x 64), cropped to the
board's shape from its middle. In the cycle the switch is on world time, so every board in the
world turns over together. The controller finds the board's size by walking its bottom row and
left column, at most once a second.

### Field lighting

A lit stadium light head lights the ground in front of its tower with Core's light-up air
(`csm:lightupair`, the invisible light-15 block Lighting's fixtures project; see
`LIGHTING_SYSTEM.md`, "Light-Up Air in Core"). The head's own light 15 and its glowing lenses
only light the top of the tower.

**The footprint** is a square grid of columns, a column every 3 blocks, lying along the head's
facing:

| Head | Grid | Centre | Reaches (blocks out from the tower) | Light-up air |
|---|---|---|---|---|
| `stadium_light_head` | 9 x 9 | 16 out | 4 to 28, 24 across | 81 |
| `stadium_light_head_small` | 5 x 5 | 9 out | 3 to 15, 12 across | 25 |

Each column gets one light-up air in the air cell on the first surface below the head's bottom
row (up to 64 blocks down), so a stand roof, a net or the turf under it is lit, whichever comes
first. A column that already holds a light-up air, or has no surface, is skipped. Light 15 every
3 blocks leaves no cell of the grid darker than 13; past its edge the light falls away over about
12 blocks. Towers beside a field facing across it light it best (the ballpark below: four towers,
two each side, light the infield).

**Placing.** `TileEntityLightHead` (on the master, `tileentityvenuelighthead`) says where the
columns are and keeps the cells the head placed (`lpa`, offsets from the master) and the redstone
it last saw (`pw`). Core's `CsmLightFootprints` does the work at the end of each server tick:
the waiting heads round robin, a column or a cell at a time, at most 16 light changes, 512 steps
and 3 ms a tick, so many towers switched together come up (or go out) over a few seconds rather
than in one stalled tick. It never loads a chunk: a column in an unloaded one is skipped and
filled at the next heal; a placed cell in one stays on the head's list until it can be removed.
A head asks again when it is switched (click, or redstone at the master on the signal's edges),
when its chunk loads (the tile entity's `onLoad`; worlds with heads placed before the tile
entity existed get one from Core's backfill and light up as they load), when it is placed
(`onBlockAdded`, a tick late) and on random ticks, the same heal Lighting's fixtures have.

**Aiming.** By default a head's grid lies square to its facing, centred straight ahead. The
master's tile entity takes an `aim` (NBT, two whole numbers, blocks east and south of the head):
the grid's centre moves there and the grid turns to face along the line from the head to it, still
`n x n` columns every 3 blocks, each rounded to the nearest block. `aim:[I;0,0]` is straight
ahead again; each part is clamped to 96.

```
/blockdata 146 24 70 {aim:[I;13,18]}
/blockdata 146 24 70 {aim:[13,18]}
```

(Either form reads.) Re-aiming gives up the cells outside the new grid, through Core's
`CsmLightFootprints.reshaped` (handed on, left to a fixture or removed, as a broken head's are),
keeps the ones still in it and fills the new columns. The head's model still turns only four ways:
give it the facing nearest its aim. Two heads can be stacked on one tower, the second's master
three over the first's. "Lighting a field: aimed heads" under Football and soccer lights a whole
football field with six towers.

**Ownership.** The light-up air stores no owner, so a head only ever removes cells it placed.
Giving a cell up (switched off or broken), it hands it to another loaded, lit head whose own
column scan meets that cell (overlapping grids on the same 3-block lattice), leaves it to a lit
Lighting fixture above that relies on it (`ICsmLightupAirSource`: a street light in a footprint
keeps its light when the head goes off), and otherwise removes it. A street light turning off
removes the first light-up air in its column whoever placed it (Lighting's rule, unchanged); a
head that loses a cell that way fills it again at its next heal. A head broken while some of its
cells are in unloaded chunks leaves those behind.

**Cost**, measured 2026-10-31 in "Venues Arena Test" (dev client, all modules), switching eight
large heads together by redstone (648 cells), `/csm lightfootprints` and `server_tick_stats`:

| What | Ticks | Worst tick spent on it | Median server tick meanwhile |
|---|---|---|---|
| on (648 placed) | 118 (about 6 s) | 5.9 ms | 0.4 ms (p95 4.7) |
| off (648 removed) | 212 (about 11 s) | 6.3 ms | 3.5 ms |
| the switch itself (eight masters' own light 15) | 1 | 33-35 ms | |

Removing costs more than placing (darkening relights a wider volume). Before the time budget
was checked every step, a tick could take 16 changes and 27 ms. Nothing else is spent: an idle
lit head is a tile entity that does not tick and a random tick that rescans its 81 columns about
once a minute. The client relights each change too. `/csm lightfootprints [reset]` reports the
heads loaded, the work waiting and the worst tick.

### Costs

Measured 2026-10-31 in "Venues Arena Test" (dev client, all modules, 854 x 480, render
distance 12, frame cap lifted), standing in the plaza with both boards in view, the arena's
scoreboards behind them:

| What | How | Cost |
|---|---|---|
| a 14 x 5 single-sided marquee, video | `client_profile_rendering`, 6 s warm-up | 5.2 us a frame |
| an 8 x 3 double-sided marquee, text | the same | 7.0 us a frame |
| both, frame level | `/csm renderpass skip venueMarquee`, A/B/A | render work 1.02 / 1.02 / 1.00 ms: below what a frame measure resolves |

A board costs a quad or two and one list call whatever its size, a fifth of a centre-hung
scoreboard. The bleachers, press box, booth, poles and heads are chunk geometry: a head is the
heaviest model (its OBJ is a few hundred quads), drawn once per tower. Toggle for A/B:
`venueMarquee`.

### Traps

- **An unaimed head's footprint is square to its facing**, so it lights the field straight ahead
  of it. A corner tower needs an `aim` to light the middle.
- **A footprint light's chunk unloading does not invalidate its tile entity**, and its list is
  saved with the chunk: work done for it afterwards left light-up air nobody owned (seen when a
  build command loaded the towers' chunks only for its own run). Core drops such a light's work;
  it asks again when it loads.
- **Switching a head is itself a light update.** The master's own light 15 at the top of a
  20-block tower relights a large volume: about 4.5 ms of server tick a head, at once, whatever
  the footprint does. That was so before the footprint; eight heads on one redstone line cost
  about 36 ms in the tick they switch.
- **The marquee's controller is the bottom-left as the front's reader sees it**, which on a
  board facing south is its west end and facing north its east end. A controller anywhere else
  draws a picture on the cells to its right and above it only.
- **A ragged board** (a cell outside the controller's row and column rectangle) is a dark
  cabinet with its own frame; only the rectangle shows the picture.
- **The gate blade's letter is fitted with GATE**: Core's panel scales every line together to
  the widest, so on a one-block blade the letter is about a third of a block. A two-wide blade
  gives a letter twice the size.
- **The press box and box office window are units two blocks tall**, the master below: a
  `/setblock` of the master fills the part above if it is free, and the item will not place one
  under a block. A press box corner's return wall has no collision above the master.
- **The press box glass leans out past its cell** (to z -6.5 at the fascia), so a block directly
  in front of a module's upper half shows through it.
- **The bleacher's plank and rails reach into the cell above** (collision up to 1.9 blocks), as
  a fence's does; a block placed in that cell overlaps them.
- **The booth's TICKETS band and the box office headers are 64 px textures with the legend in
  their top rows**, mapped by explicit UVs (`SIGN_ROWS`, `HEADER_UV`); change the drawing and the
  mapping together.

## The ballpark (Ballpark tab)

Baseball and softball. Written by `dev-env-utils/scripts/gen_venues_ballpark.py` (`--check`
holds `BallparkLayouts.java` too; `--fragments` prints the tab; `--layout baseball|softball`
prints a whole field's blocks as JSON, home plate's cell at (0, 0) and the field to the north;
`--doc` dumps the anchors, the base offsets and the block census). The field itself is one
geometry, `dev-env-utils/scripts/ballpark_field.py` (`--analyse`, `--plan`, `--count` for a
developer): every line, circle and region of a full-size diamond as predicates on world points.
Everything a field cell shows is cut from that one drawing, so a plain block, a standard piece
and a painted picture can never disagree where they meet.

### The scale, and how a diamond lies on the grid

**One block is a metre.** A 90 ft base path is 27.43 blocks, a 60 ft one 18.29. A diamond is laid
with its **centre line along the grid**: home plate at the south, the pitcher and second base
due north of it, centre field beyond. The base paths and the foul lines therefore run at 45
degrees, which is why the field needs diagonal pieces at all (a diamond laid with its base
paths along the grid would put the centre line on the diagonal instead, and the outfield wall
too).

In the canonical frame (x east, z south, blocks; home plate's cell is (0, 0)) home plate's back
point is at **(0.5, 1.0)**: the middle of the south edge of its cell. The foul lines are then
`x + z = 1.5` (first base) and `x - z = -0.5` (third base). Both are half-integers: a 45 degree
chalk line crosses every cell it meets through two mid-edges, so it is a band across one corner
of each cell, two cells a step, and never narrows to a point at a block corner. Surface edges at
45 degrees are on whole diagonals instead (`x + z = 0`, `x - z = 37`, ...), so they split a cell
corner to corner.

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `ballpark_turf` | facing, kind (3) | | 12 |
| `ballpark_clay`, `ballpark_field_edge`, `ballpark_track_edge`, `ballpark_chalk_turf`, `ballpark_chalk_clay` | facing, kind (4) | | 16 each, 80 |
| `ballpark_marking_anchor`, `_third`, `softball_marking_anchor`, `_third` | facing, kind (4) | | 16 each, 64 |
| `ballpark_arc_anchor`, `_third` | facing, kind (3) | | 12 each, 24 |
| `ballpark_painted` | | cell (329), rot (4) | 1,316 |
| `pitchers_mound` | facing | | 4 |
| `pitchers_mound_slope` | | cell (38), rot (4) | 152 |
| `home_plate` | facing, variant (2) | | 8 |
| `baseball_base`, `softball_base` | facing, variant (4) | | 16 each, 32 |
| `pitchers_rubber`, `dugout_helmet_rack`, `dugout_bat_rack`, `dugout_water_cooler`, `ballpark_net_roof`, `pitching_machine` | facing | | 4 each, 24 |
| `dugout_bench`, `dugout_rail`, `dugout_canopy` | facing | shape (12) | 48 each, 144 |
| `ballpark_net` | facing, pole | top, end_l, end_r | 64 |
| `ballpark_net_diagonal` | facing, pole | top | 16 |
| `outfield_wall`, `outfield_wall_diagonal` | facing | top | 8 each, 16 |
| `outfield_wall_marker` | facing, diagonal | top | 16 |
| `foul_pole` | facing, wing | base, cap | 32 |
| `ballpark_scoreboard`, `ballpark_count_board` | facing | | 4 each, 8 |

2,012 states, of which the painted cells are 1,316: one per distinct 32 px picture (214 of
them, plus 115 mirrored copies for the third base side) and turn, each a plain cube with one top
texture. That is the arena's painted floor's pattern, at about twice the court's size; the
pictures cost 214 small sprites and no geometry worth counting.

### Field surfaces and standard pieces

All are `BlockArenaFloor` with `Orient.FACING`: **metadata `facing | kind << 2`**, facing S 0,
W 1, N 2, E 3. A piece is drawn facing north; the facing turns it. By hand it faces the way the
placer looks, and a sneak-click with an empty hand steps the kind. The surfaces' grain has no
direction, so a turned or mirrored cell meets its neighbours unseen.

| Block | Kinds | Facing north draws |
|---|---|---|
| `ballpark_turf` | 0 light stripe, 1 dark stripe, 2 split | 2: dark on the north-west half, light on the south-east (diagonal mowing) |
| `ballpark_clay` | 0 infield skin, 1 dragged skin, 2 packing clay (mound, plate), 3 warning track | 1: drag grooves north-south |
| `ballpark_field_edge` (turf and skin) | 0 diagonal, 1 half, 2 quarter, 3 quarter inverted | 0: turf north-west of the diagonal from the south-west corner to the north-east one; 1: turf on the north half; 2: turf in the north quarter (the triangle to the cell's middle); 3: skin there, turf elsewhere |
| `ballpark_track_edge` (turf and warning track) | 0 diagonal light, 1 diagonal dark, 2 half light, 3 half dark | as the field edge's 0 and 1 |
| `ballpark_chalk_turf` | 0 band light, 1 band dark, 2 middle light, 3 middle dark | band: a chalk line across the north-west corner (`u + v = 0.5`); middle: a line down the middle, north-south |
| `ballpark_chalk_clay` | 0 band on skin, 1 band on track, 2 middle on skin, 3 middle on track | as above |

So a foul line is a staircase of band pieces, alternately cutting the corner on one side and the
other: in the canonical field, first base line cells with `cx + cz = 0` take facing south (meta
0) and those with `cx + cz = 1` facing north (2); on the third base line, `cz - cx = 0` facing
west (1) and `cz - cx = 1` facing east (3). `--layout` lists every one.

### Painted markings: anchors and painted cells

What is not a plain block or a standard piece is a picture laid out round an **anchor**, as on
the arena's floor: a `ballpark_painted` cell finds the nearest anchor within **7 cells** each way
on its level that draws something at its cell and shows that piece, turned with the anchor.
There are three anchor blocks, each with a **third base side twin** (`_third`) that draws the
same kinds **mirrored**:

| Block | Kind 0 | 1 | 2 | 3 |
|---|---|---|---|---|
| `ballpark_marking_anchor` (`_third`) | baseball home plate area | base cutout (first; third on the twin) | coach's box (first; third on the twin) | on-deck circle |
| `ballpark_arc_anchor` (`_third`) | infield arc, centre | infield arc, middle | infield arc, end | |
| `softball_marking_anchor` (`_third`) | softball home plate area | pitcher's circle | softball infield arc, centre | softball infield arc, end |

Anchor metadata is `facing | kind << 2`; facing is the field's (towards centre field), so on a
field laid north every anchor is meta 2, 6, 10 or 14. The home area and the cutouts own every
cell of their circle's square, plain ones included; the arc segments their arc's cells and a
band a cell wide beside it; the coach's box, on-deck circle and pitcher's circle just the cells
their chalk touches, which is what lets them travel to any field. Fill a picture's cells with
`ballpark_painted` (or fill a little wider: a cell no anchor draws is plain skin).

The anchor's tile entity is the arena anchor's (no data, no tick): it asks for the painted cells
within ten blocks to be drawn again when it is loaded, changed or removed.

### The pitcher's mound

`pitchers_mound` is the rubber's cell; `pitchers_mound_slope` cells within three blocks of it
find it and show their cell of the mound, a heightfield OBJ: the 18 ft circle of packing clay
in the infield grass, the 5 ft x 34 in table 10 in up (4 px) with the rubber set in it, the
table's front sloping towards home, the rest rounding down to the circle. Each cell's collision
rises to its highest point (a player stands on the table at 0.31 of a block). Mound metadata is
the field's facing (2 on a field laid north); the slope stores nothing. The mound's middle is
59 ft from home's point and the rubber's front 60 ft 6 in, so the rubber's cell is **(0, -18)**
and the mound's 38 cells are x -3..3, z -20..-15 round it (`--layout` lists them).

### Fixtures

| Block | Metadata | Notes |
|---|---|---|
| `home_plate` | `facing \| variant << 2`; facing the field's | The 17 in pentagon on a black rubber edge. Variant 0: its point on the cell's back (south) edge, the field's home; 1: centred (a bullpen or a cage). Stands in the air cell over the home area anchor |
| `baseball_base` | `facing \| variant << 2` | A 15 in bag, turned 45 degrees to the base paths. Variant 0 first, 1 second, 2 third base: placed off the cell's middle to where the 90 ft diamond puts the bag (first (10.0, 9.6) px in its cell, second (8, 3.3), third (6.0, 9.6), facing north); 3 centred and square to the cell |
| `softball_base` | as above | The 60 ft diamond's bags: first (2.6, 1.1), second (8, 2.2), third (13.4, 1.1); first is the double base, its orange half in foul ground |
| `pitchers_rubber` | facing | 24 x 6 in, flush; the mound has its own, this is for a flat practice area |
| `dugout_bench`, `dugout_rail`, `dugout_canopy` | facing (towards the field) | Runs: side by side they join, ends drawn by actual state, and they turn L and T corners by themselves (the rail and the canopy's fascia wrap round an outside corner). The bench is sat on with a click; the rail is a padded top rail to lean on; the canopy a roof deck at the top of its cell with a padded fascia at the front |
| `dugout_helmet_rack`, `dugout_bat_rack`, `dugout_water_cooler` | facing | Against the wall behind (+z). Decor |
| `ballpark_net` | `facing \| pole << 2` | A net down the middle of its cell, across its facing. Side by side and stacked it is one net; poles stand at a run's ends and wherever bit 2 is set (the panel's left edge, looking the way it faces); the top panel draws the head cable. Backstops, netting over a dugout, batting cage walls |
| `ballpark_net_diagonal` | `facing \| pole << 2` | Across its cell corner to corner, the dasher corner's convention (facing north looks north-east) |
| `ballpark_net_roof` | facing | A batting cage's roof, at the top of its cell; no collision |
| `outfield_wall` | facing (towards the field) | A wall block with dark green padding; stack two for an 8 ft wall. The top block draws the yellow home run line |
| `outfield_wall_diagonal` | facing | Across its cell: facing south looks south-west (a right field wall), facing east south-east (left field). Its back is a smooth band, a little past its cell |
| `outfield_wall_marker` | `facing \| diagonal << 2` | A wall block with a painted distance: NBT `txt` (up to five characters, default 400), `fc` (colour, `VenueColours`, white); a click opens the editor. The number is about 1.4 blocks tall, centred on the block's top edge: use it as the lower block of a two-high wall |
| `foul_pole` | `facing \| wing << 2` | Stack it; a footing where nothing of the pole is below, a cap at the top. Bit 2 puts the yellow mesh wing, a block and a half long, on the facing side: set it on the blocks above the wall, the wing reaching into fair territory |
| `ballpark_scoreboard` | facing (towards the reader) | A unit 12 x 5 on two legs 3 tall; the master is the left leg's foot, looking at the board (the board reaches one block to the master's left and ten to its right) |
| `ballpark_count_board` | facing | A unit 3 x 2 for a wall or fence; the master is the bottom left cell, looking at it |
| `pitching_machine` | facing (the way it throws) | Decor |

### The scoreboards

The line score: the inning numbers (the last nine played if there are more), each team's name on
a bar of its colour with its runs by inning in squares and **R** (summed from the innings),
**H** and **E** in yellow, a lamp beside the batting team, and along the foot the ball (green),
strike and out (red) lamps and the last pitch's speed. The count board: the three rows of lamps
and the speed. The casing is baked; `TileEntityBallparkScoreboardRenderer` draws the squares and
lamps (a few coloured quads) and every glyph (one display list a board, compiled when a value
changes), fullbright, within 192 blocks.

A click opens the venue text editor (`GuiVenueText`, which lays out more than three lines with
their captions beside them): the teams, each team's runs by inning as numbers between spaces
(`X` for a home half not played, `-` for an empty square), `H E H E`, `B S O`, the speed, and
buttons for the two colours and who is batting. The count board's editor has the count and the
speed. NBT on the master:

| Key | Meaning |
|---|---|
| `away`, `home` | up to 10 characters (AWAY, HOME) |
| `ai`, `hi` | runs by inning, up to twelve: `"0 1 0 0 2"` |
| `ah`, `ae`, `hh`, `he` | hits and errors, 0-99 |
| `b`, `s`, `o` | balls 0-3, strikes and outs 0-2 |
| `mph` | 0-199, 0 shows nothing |
| `ac`, `hc` | colours (`VenueColours`; navy, crimson) |
| `bat` | 0 away, 1 home |

```
/blockdata 5 4 172 {away:"VISITORS",ai:"0 1 0 0 2 0 0",hi:"1 0 0 3 0 0",ah:7,ae:1,hh:9,b:2,s:1,o:1,mph:94,bat:1}
```

### A worked diamond: where everything goes

Relative to home plate's cell (0, 0), the field laid north (the field's facing, meta 2 on every
anchor). The ground is one layer; fixtures stand in the layer above. `--layout` gives every cell.

| What | Baseball (90 ft) | Softball (60 ft, 43 ft pitching) |
|---|---|---|
| Home plate area anchor | (0, 0) `ballpark_marking_anchor` 2, `home_plate` 2 above | (0, 0) `softball_marking_anchor` 2, `home_plate` 2 above |
| The home area | the 13 ft dirt circle, cells -4..4 each way | all skin; the boxes, cells -5..5 |
| Batter's boxes | 4 x 6 ft, 6 in off the plate, in the home picture | 3 x 7 ft |
| Catcher's box | 43 in wide, 8 ft back | 8 ft 5 in wide, 10 ft back |
| Foul lines | from the batter's box's front (1.73 m along the line) to the wall; band pieces on `x + z` 0/1 and `z - x` 0/1 | the same, from 1.95 m, out to the fence |
| First base | `baseball_base` 2 at (19, -19); cutout anchor `ballpark_marking_anchor` 6 there | `softball_base` 2 at (13, -12) |
| Second base | `baseball_base` 6 at (0, -38) | `softball_base` 6 at (0, -25) |
| Third base | `baseball_base` 10 at (-19, -19); cutout anchor `ballpark_marking_anchor_third` 6 there | `softball_base` 10 at (-13, -12) |
| Base paths | a 2.1 m skin strip on `x + z` 0..3 and `x - z` -2..1, edges `ballpark_field_edge` 0 | inside the skin |
| Infield grass | `x + z <= 0`, `x - z >= 1`, `x - z <= 37`, `x + z >= -36`, less the circles | none |
| Pitcher | `pitchers_mound` 2 at (0, -18), `pitchers_mound_slope` round it | pitcher's circle anchor `softball_marking_anchor` 6 at (0, -13), plate painted |
| Infield arc (skin to grass) | 95 ft from the rubber's front; `ballpark_arc_anchor` 2, 6, 10 at (7, -46), (22, -36), (27, -28) and the `_third` twins at (-7, -46), (-22, -36), (-27, -28) | 60 ft from the plate's front; `softball_marking_anchor` 10, 14 at (7, -30), (17, -20), twins at (-7, -30), (-17, -20) |
| Coach's boxes | `ballpark_marking_anchor` 10 at (22, -12), `_third` 10 at (-22, -12) | the same blocks at (16, -4), (-16, -4) |
| On-deck circles | `ballpark_marking_anchor` 14 at (12, 0) and (-12, 0) | the same |
| Warning track | 5 blocks inside the wall and along the sides (`x >= 67`, `x <= -67`), behind home from `z >= 10` | |
| Outfield wall | two high: straight at x 72 (z -77..-66) and x -72, 45 degree from (71, -78) to (28, -121) and its mirror, straight at z -122 (x -27..27): 330 ft at the lines, 375 in the alleys, 400 to centre | (none laid; a 200-220 ft fence the same way) |
| Markers | `outfield_wall_marker` 330 at (72, -74) and (-72, -74), 375 diagonal at (44, -105) and (-44, -105), 400 at (0, -122) | |
| Foul poles | at (73, -73) and (-73, -73), behind the wall, 18 high, the wing on the blocks over the wall | |

The cut-off softball picture uses baseball's coach's box: its box sits seven cells nearer home
and one further out than baseball's, so its anchor lands on the same fraction of a cell.

In "Venues Arena Test" the baseball field's home plate cell is at **(0, 3, 300)** (ground y 3),
the field running north; round it: the backstop (a padded wall and nets four high at z 313,
returns at x -11 and 11, the count board on it), dugouts at x 17..20 and -20..-17 (z 296..305),
a bleacher of four rows at x 23..26, the bullpen in right field foul ground (plate at (50, 4,
270), its mound at (50, 3, 252)), a batting cage at x -51..-47, z 269..282 with a pitching
machine, and the line score at (5, 4, 172) facing home over the centre field wall. Four light
towers light the infield, each 20 shafts high under a `stadium_light_head`: monopoles at
`(-30, 4, 292)` facing east (head meta 7) and `(30, 4, 292)` facing west (meta 5), lattice towers
at `(-36, 4, 262)` meta 7 and `(36, 4, 262)` meta 5; the outfield is left dark.

### Costs

The field is chunk geometry and atlas sprites: 214 pictures, 38 mound textures and about 25
plain and piece textures at 32 px (about 1.1 MB of atlas), a cube each (the mound cells an OBJ of
64 quads). A painted cell reads at most 225 blocks to find its anchor, and only when its chunk
section is built; a field has about 250 of them. The renderers are the line score and count
boards (a list call and a few dozen quads each) and the distance markers (a list call each);
toggle `venueBallpark` for A/B.

### Traps

- **A painted cell's reach is seven blocks, the render cache's sixteen.** A picture farther from
  its anchor would read air in the chunk cache a section is built from, so the infield arc, 29 m
  from the mound, is three anchors a side rather than one centre.
- **Pictures are drawn in the light mowing tone.** Stripe the outfield from three blocks past
  the arc's top, or the light grass in the arc's cells shows against a dark stripe.
- **The bases are placed off their cell's middle** to the 90 ft (or 60 ft) diamond laid as above,
  turned 45 degrees: on any other layout use variant 3 (centred, square).
- **The chalk bands depend on the half-integer foul lines.** Lay home plate's point on a cell's
  edge middle as above, or the foul lines will not fall on the band pieces.
- **The mound's cells are full blocks with their top above them** (up to 5 px): a block placed
  on a mound cell sits on the cell's top face, not on the mound.
- **The 45 degree wall's back reaches past its cell**, square to its face at the corners, so a
  run is smooth front and back; the straight wall meets it at the corner with a small notch at
  the back.
- **The scoreboard's text is in front of its squares by 0.03 px** towards the reader; flip the
  sign and the numbers vanish behind the squares.

## Football and soccer (Football & Soccer tab)

American football and soccer at full size, one block a metre. Written by
`dev-env-utils/scripts/gen_venues_football.py` (`--check` holds `FieldLayouts.java` too;
`--fragments` prints the tab; `--layout football|soccer` prints a whole field's blocks as JSON,
and with `--commands X Y Z [--east] [--zone N]` as `/fill` and `/setblock` lines for an
mcfunction; `--doc` dumps the anchors and the block census). The fields themselves are one
geometry, `dev-env-utils/scripts/football_field.py` (`--analyse`), which borrows
`ballpark_field.py`'s resolution and picture key: every line, number, arrow and arc painted onto a
label canvas three samples a texel, and every cell's picture cut from it.

### The two fields

| | Football (pro) | Soccer |
|---|---|---|
| Size | 120 x 53 1/3 yd (109.7 x 48.8 m), a 6 ft white border round it | 105 x 68 m, inside the lines |
| Centre (canonical frame) | the middle of cell (0, 0): the 50 yard line runs north-south through column 0, the field's length east-west | (0.5, 0.0): the halfway line through column 0, the touchlines on the block edges z = -34 and 34, the goal lines on x = -52 and 53 |
| Lines | 4 in (drawn 4 texels), goal lines 8 in, in the end zone | 12 cm |
| Markings | yard lines every 5 yd; hash marks every yard 70 ft 9 in from the sidelines (2 ft long); 2 ft yard ticks 8 in inside the sidelines; numbers every 10 yd, 6 ft x 4 ft, each row read from the sideline nearest it (bottoms 7 yd in from it, tops 9 yd, towards the middle), with direction arrows beside the tops pointing to the nearer goal; the 2 yard marks; the end zones in the end zone colour; the midfield logo area left plain | halfway line, centre circle (9.15 m) and spot, penalty areas (16.5 x 40.32 m), goal areas (5.5 x 18.32 m), penalty spots (11 m) and arcs, corner arcs (1 m), to the Laws of the Game |
| Mowing | 5 yd stripes from goal line to goal line, each edge under a yard line; end zones light | 5 m stripes across the pitch on block edges, the middle one centred on the halfway line, the goal line and halfway columns light |
| Extent laid | cells x -57..58, z -26..27 | cells x -54..55, z -36..36 |

Both are 180 degree symmetric about their centre, which is what lets one goal post model and one
soccer goal model serve both ends.

### How the sub-block lines work

Five yards are 4.572 m, so a football field's lines do not fall on block edges; a soccer pitch's
.5 and .16 m offsets do not either. Rather than line blocks with an offset kind (which would need a
block, an offset and an axis for every combination of line, hash and number edge in a cell), every
cell that is not one plain surface is a **picture**: its 32 x 32 coverage of turf, white paint and
end zone, drawn where everything really falls, snapped only to the texel (1/32 of a block, 3 cm).
A cell can hold a yard line and a hash a yard away, a line and the edge of a number, the corner of
the border: the census simply finds each distinct picture. Hash marks and yard ticks are drawn
with their centres on every second texel from the field's centre (a texel out at most), which
halves their pictures and keeps the far side's the near side's turned.

The pictures are drawn **once, in the light tone**. A picture's top is cut into rectangles by
tint class, each a window of the one texture, and the tints come from the blocks beside it
(`FieldTint`):

| Tint index | Part | Colour |
|---|---|---|
| none | off the field: the border, the surround | as drawn |
| 0 | on the field, one tone | the nearest `field_turf` 0 or 1 along the stripe (the picture's north-south axis turned with the cell, up to 24 cells each way): light as drawn, dark a multiplier |
| 1, 2 | on the field in a cell a stripe edge crosses (under a 5 yard line): the parts west and east of the edge, in the picture's frame | the tone found along the stripe in the column beside the cell on that side |
| 3 | the end zone | the colour of a `football_end_zone` among the cell's eight neighbours (grass if none) |

So the white lines in a dark stripe are a little darker, as painted grass is, a picture serves
both stripes and any of the sixteen end zone colours, and the cell under a yard line takes each
stripe's tone on its own side of the line. Pictures that are a half turn of one another are stored
once (the turn is in the anchor's table): **173 football pictures and 81 soccer pictures**.
Pictures are only stored unturned or turned 180 degrees, never a quarter, so a stored picture's
stripe edges always run along its own north-south axis, the axis its tint looks along.

### Anchors and painted cells

As on the ballpark, a **painted cell** (`football_painted`, `soccer_painted`, metadata 0) looks
round itself, nearest ring first, for a **marking anchor** of its sport on the same level and shows
the picture the anchor's table gives at its offset, turned with the anchor. Each field has
**15 anchors on a regular grid**, each owning the picture cells nearest it within **12 cells**
(the tables are disjoint, so only the owner draws a cell); every anchor is a kind of its own:

| Block | Kinds | Metadata |
|---|---|---|
| `football_marking_anchor` | 0-7 | bit 0: the field runs north-south (the anchor's forward east rather than north); bits 1-3 the kind |
| `football_marking_anchor_2` | 8-14 | as above, kind - 8 |
| `soccer_marking_anchor`, `soccer_marking_anchor_2` | 0-7, 8-14 | as above |

`--layout` places them; a sneak-click with an empty hand steps the kind (the action bar says
which). The anchor's tile entity is the arena anchor's, its redraw reach widened to 13 for these.

### Plain blocks

| Block | Metadata |
|---|---|
| `field_turf` | 0 light stripe, 1 dark stripe (a tint), 2 white paint (the football border), 3 the surround: the same light turf, but a painted cell never takes its tone from it, so a touchline's cells take the field's stripe rather than the grass beyond. Lay it outside the lines |
| `football_end_zone` | the end zone's colour, a venue colour 0-15 (navy 0, the scoreboard's list) |

A sneak-click with an empty hand steps either.

### Worked layouts

```
py -3 dev-env-utils/scripts/gen_venues_football.py --layout football --commands 200 3 100 > football.mcfunction
py -3 dev-env-utils/scripts/gen_venues_football.py --layout soccer --commands 200 3 250 > soccer.mcfunction
```

(The centre cell's position, at the ground's level; `--east` lays the field north-south, the
anchors' bit 0 set and every fixture's facing turned; `--zone 9` makes the end zones crimson.)
Copy them to `<save>/data/functions/csm/`, `/reload`, raise `maxCommandChainLength` above the
football field's 2,308 commands, and `/function csm:football` with the chunks loaded.
The football field is 1,950 painted cells, 3,550 `field_turf`, 749 end zone cells and 15
anchors; the soccer pitch 736 painted cells and 7,279 turf. The fixtures it places, in the
canonical frame (centre cell (0, 0), one block over the ground):

| What | Football | Soccer |
|---|---|---|
| Goals | `football_goal_post` 3 at (-57, 0) and 1 at (57, 0) | `soccer_goal` 3 at (-52, 0) and 1 at (52, -1) |
| Corners | `end_zone_pylon` at the four corners of each end zone, outside the sidelines | `soccer_corner_flag` 3 / 1 at (-52, -34), (52, -34), (-52, 33), (52, 33) |
| Sideline | `football_team_bench` 2, x -17..-5 and 6..18 at z 32, a heater at (-18, 32) and a fan at (19, 32) | `soccer_substitutes_shelter` 2, x -14..-5 and 6..15 at z 37; `fourth_official_board` 2 at (0, 36) |
| Chain crew | north sideline, z -27: stakes 0 on the home 35 and 45, the chain 1 between, the down box 8 (third down) | |
| End zone | `football_end_zone_lettering` 3 HOME at (-50, 0), 1 AWAY at (50, 0) | |

In "Venues Arena Test" the football field's centre cell is (200, 3, 100) and the soccer pitch's
(200, 3, 250), each with its scoreboard behind the east end (`football_scoreboard` 1 at
(262, 4, 95), `soccer_scoreboard` 1 at (262, 4, 245)), and the football field is lit by six
lattice towers, two heads each (below).

### Goals

| Block | Metadata | Notes |
|---|---|---|
| `football_goal_post` | facing: towards the field | A unit, OBJ: the base post (padded to 6 ft) 6 ft behind the uprights' plane, rising and curving forward as a gooseneck to the crossbar's middle; crossbar 10 ft up, 18 ft 6 in between the uprights' insides, uprights 35 ft over the bar (13.7 m to the top) with wind ribbons. The master is the base post's cell; on the canonical field it is cell x -57 (the base 0.81 into it), which puts the uprights' inside on the end line's inner edge. Parts: the post, the gooseneck, the crossbar and both uprights' columns (32 cells) |
| `soccer_goal` | facing: towards the pitch | A unit, OBJ: 12 cm posts and bar, 7.32 x 2.44 m inside, the posts on the goal line (the line's 12 cm), the net's roof 1 m back and its foot 2 m back on a ground frame. Its middle is the master cell's west edge in its own frame, a block edge: on the canonical pitch the west goal's master is (-52, 0) facing east, the east goal's (52, -1) facing west |
| `soccer_goal_small` | facing | A portable small-sided goal, 12 x 6 ft, centred on its master, the posts at its front edge |

The nets are a 32 px mesh texture in the cutout layer, cut into a quad a block so it repeats
(an OBJ's uv may not leave 0..1).

### The sideline

| Block | Metadata | Notes |
|---|---|---|
| `end_zone_pylon` | facing | 4 in x 18 in orange foam; no collision |
| `football_team_bench` | facing (the way the players face) | A run, as the dugout bench: aluminium planks and a backrest, turning corners by itself; sat on with a click |
| `sideline_heater` | facing | A propane cylinder, mast, burner and reflector, 1.9 blocks tall |
| `sideline_fan` | facing | A misting drum fan on a wheeled stand |
| `football_down_box` | `facing \| (down - 1) << 2` | The down on a box on a pole; a sneak-click steps the down |
| `football_chain_stake` | facing | A pole with a red head |
| `football_chain` | facing: the chain runs along its axis | Lying on the ground, no collision |
| `soccer_corner_flag` | facing: the way the flag flies | A 1.5 m post and a red and yellow flag; no collision |
| `soccer_substitutes_shelter` | facing | A run two blocks tall: seats against a back panel under a clear roof, clear end panels where the run stops; it turns corners by itself, the roof covering the corner and the back panel running round an inside corner's outside; sat on with a click |
| `fourth_official_board` | facing | The board on a stand, +3 lit; decor |
| `football_end_zone_lettering` | facing: towards the field | A marker in the air cell over the end zone's middle; its renderer paints the words flat across the end zone, the letters' bottoms towards the goal line (read from the field of play, as most real end zones are; the yard numbers instead read from their nearer sideline), lit as the air over the field (the stadium lights light them). No model in the world |

**End zone lettering NBT**: `txt` (24 characters, HOME), `h` the letters' height in blocks (1-9,
5), `w` the widest they may run (4-48, 40; they shrink to fit), `fc` their colour, `oc` an
outline's (16 none). A click opens the venue text editor.

```
/setblock 150 4 100 csm:football_end_zone_lettering 3
/blockdata 150 4 100 {txt:"WOLVES",h:6,fc:14,oc:6}
```

### The scoreboards

`football_scoreboard`, `soccer_scoreboard`: the ballpark line score's casing (12 x 5 on two legs
3 tall, the master the left leg's foot, looking at the board; metadata the facing, towards the
reader), its own layout: each team's name on a bar of its colour and its score in amber, the clock
in a panel in the middle with QTR or HALF under it; football adds three time-out lamps under each
score, a possession lamp beside the team with the ball and DOWN, TO GO and BALL ON along the foot;
soccer adds ADDED TIME +n. A click opens the venue text editor (the teams, the score, the period,
the clock, down/distance/ball on or the added minutes, time-outs, colours, possession); a
sneak-click with an empty hand starts or stops the clock, as does a rising redstone edge at any
of its cells. The clock never ticks: football's counts down, soccer's up, from the world's time, as
the centre-hung board's does. A running clock is not set from the editor (stop it first).

| Key | Meaning |
|---|---|
| `home`, `away` | up to 10 characters |
| `hs`, `as` | scores, 0-999 |
| `per` | the quarter or half, 3 characters |
| `clk` | tenths: football's time left (default 9000, 15:00), soccer's time played (0) |
| `run`, `t0` | running (set without `t0` it starts now), the world time it started |
| `dn`, `dist`, `ball` | football: the down 0-4 (0 none), the distance (5 characters: `10`, `GOAL`), the ball on (6: `35`, `OWN 20`) |
| `hto`, `ato`, `pos` | football: time-outs left 0-3, possession 0 none 1 home 2 away |
| `add` | soccer: added minutes 0-30 |
| `hc`, `ac` | team colours (navy, crimson) |

```
/blockdata 262 4 95 {home:"WOLVES",away:"BIRDS",hs:21,as:17,per:"3",clk:4235,dn:3,dist:"7",ball:"35",hto:2,ato:3,pos:1}
/blockdata 262 4 245 {home:"CITY",away:"ROVERS",hs:2,as:1,per:"2",clk:43800,add:4,hc:4,ac:12,run:1b}
```

### Lighting a field: aimed heads

A stadium light head's footprint can be aimed (Field lighting, above: `aim`). The football field
in "Venues Arena Test" is lit by six `stadium_light_lattice` towers 20 high, three each side 30
blocks out from the middle of the sidelines' borders, each with two `stadium_light_head`s, the
second stacked on the first (its master three over the first's, on its top row):

| Tower | Heads (meta) | `aim` of the lower head, the upper |
|---|---|---|
| (146, 4, 70), (200, 4, 70), (254, 4, 70) | 4 (facing south, lit) | (13, 18), (40, 30); (-13, 18), (14, 18); (-12, 18), (-40, 30) |
| (146, 4, 131), (200, 4, 131), (254, 4, 131) | 6 (facing north, lit) | the same with z negated |

The corner towers' lower heads light their end of the field diagonally, their upper heads the
middle from the corner; the middle towers split their half between two heads. Twelve heads light
the whole field and its end zones: 940 light-up air for about 6,600 square metres, placed over
127 server ticks (about six seconds), the worst tick spending 5.7 ms on it (`/csm
lightfootprints`, re-aiming all twelve at once).

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `field_turf` | kind (4) | | 4 |
| `football_end_zone` | colour (16) | | 16 |
| `football_marking_anchor`, `soccer_marking_anchor` | east, kind (8) | | 16 each, 32 |
| `football_marking_anchor_2`, `soccer_marking_anchor_2` | east, kind (7) | | 14 each, 28 |
| `football_painted` | | cell (173), rot (4) | 692 |
| `soccer_painted` | | cell (81), rot (4) | 324 |
| `football_goal_post`, `soccer_goal`, `soccer_goal_small` | facing | | 4 each, 12 |
| `end_zone_pylon`, `football_chain_stake`, `football_chain`, `sideline_heater`, `sideline_fan`, `soccer_corner_flag`, `fourth_official_board` | facing | | 4 each, 28 |
| `football_down_box` | facing, down (4) | | 16 |
| `football_team_bench`, `soccer_substitutes_shelter` | facing | shape (12) | 48 each, 96 |
| `football_end_zone_lettering` | facing | | 4 |
| `football_scoreboard`, `soccer_scoreboard` | facing | | 4 each, 8 |

**1,260 states**, of which the painted cells are 1,016: fewer than the ballpark's 1,316 for two
whole fields, because the tone and the end zone colour are tints (drawn into the pictures they
would have about tripled them) and a half turn is free. The pictures cost 254 small sprites
(32 px, about 1 MB of atlas) and a few quads a cell.

### Costs

The fields are chunk geometry: a plain cell is a cube, a painted cell a soil body and one to
three tinted top faces. A painted cell reads at most 625 blocks to find its anchor (radius 12;
most find it within six rings, about 170 reads), and up to 49 for each tinted part's tone (most
find turf a block or two away), only when its chunk section is built. The renderers are the two
scoreboards (a list call, a few dozen quads and the clock's few glyphs a frame) and the end zone
lettering (two to nine copies of a short string a frame); toggle `venueField` for A/B. The aimed
heads cost what unaimed heads do (Field lighting).

### Traps

- **Lay the surround as `field_turf` 3, not 0.** A touchline or sideline cell looks along the
  stripe both ways for its tone; light turf off the field would be found as soon as the stripe.
- **A painted cell's tone is read only when its section is built.** Changing a stripe's turf
  redraws its own section and the cells next to it; a painted cell further along the stripe in
  another section keeps its old tone until that section is built again.
- **The football field's centre is a cell's middle, the soccer pitch's a cell's west edge.**
  `--layout` gives every cell; the goals' masters follow from it (the soccer goals are not mirror
  images on the grid: (-52, 0) and (52, -1)).
- **The goal post is drawn by its master**, 13.7 blocks up and 1.8 back: with the master's chunk
  section out of view (looking straight up at the uprights from beside the base across a section
  line) the whole post is culled with it, as the basketball stanchion is.
- **The heads' models still turn only four ways.** Aim a head whose facing is nearest the line
  to its target; the light follows `aim`, the floodlights' look does not.
- **Stacked heads overlap**: two heads on one tower placing light-up air in the same column share
  it (the first placed keeps it, and hands it over when it goes dark).
- **A sprite must be square** (the fourth official's board once showed the missing texture: its
  32 x 16 face read as a broken animation).
- **A change to `football_field.py` moves which cells are pictures.** The anchors' tables follow
  it, but a field already laid keeps plain turf where a picture now falls (and painted cells
  where one no longer does): lay it again from `--layout`. When the yard numbers were turned to
  read from their own sideline, "Venues Arena Test" showed pieces of numbers until it was.

## Bowling (Bowling tab)

A ten-pin bowling centre at one block a metre. Written by
`dev-env-utils/scripts/gen_venues_bowling.py` (`--check`, `--fragments`; `--layout [--lanes N]`
prints a centre's blocks as JSON, and with `--commands X Y Z` as `/fill` and `/setblock` lines
for an mcfunction). Java in `venues.bowling`.

### The scale

A real lane is 41.5 in (1.054 m) between 9.25 in gutters, 1.52 m in all, and lanes stand about
1.75 m apart, centre to centre. Here **a lane is two blocks wide**: its centre is the block edge
between its two columns, so each block is one half of a lane (the capping it shares with the next
lane, its gutter and half the bed), and the right half is the left half mirrored. The bed, the
gutters and the 39 boards (1.06 in each, drawn where they fall in a 64 px picture) are to scale;
only the capping is wider than most (0.48 m between gutters), which is where the extra quarter
metre of the 2 m pitch goes. Along the lane it is one block a metre: the foul line is the edge
where the approach meets the lane, the head pin is 60 ft (18.29 m) on, in the 19th lane block,
and the pit is at the end of the 20th. The approach is five blocks (15 ft and a bit).

### Lanes that mark themselves

`bowling_lane`, `bowling_lane_synthetic`, `bowling_approach`, `bowling_approach_synthetic` are
the floor: laid in the floor's own layer, end to end towards the pins. A block works out what it
shows from its place along the lane (`mark`, actual state; no stored kind, no anchor):

| Lane block (lane blocks behind it) | Shows |
|---|---|
| 1st (0) | the foul line along its bowler's edge, across the capping and gutter too |
| 3rd (2) | the dots at 7 ft on boards 3, 5, 8, 11 and 14 |
| 5th (4) | the targeting arrows on boards 5, 10, 15, 20 (and 25-35 on the other half), board 20's tip at 16 ft, the others stepping 8 in nearer: a chevron pointing down the lane |
| 13th (12) | the range finders on boards 10 and 30, about 40 to 42 ft |
| the last but one | the pin deck: three rows of pin spots, the head pin's at 60 ft |
| the last | the back row's spots, the tail plank, the pit (sunk 7 px) and the wall under the pit curtain |

| Approach block (counted back from the lane) | Shows |
|---|---|
| 1st | locator dots 3 in behind the foul line on boards 3, 5, 8, 11, 14 and the centre |
| 4th | the 12 ft dots |
| 5th | the 15 ft dots |

So a lane can be any length: the deck is always its last two blocks, and a short lane loses the
marks it is too short for. A lane block reads at most 24 blocks behind it and two ahead, an
approach block at most six ahead, and only when its chunk section is built.

The plain block is most of a lane (15 of its 20 blocks): one picture per finish, mirrored for the
right half. A picture repeats every block along the lane (the grain is periodic), so plain blocks
laid end to end meet unseen. Maple has more board-to-board contrast and grain; synthetic is
lighter, cooler and plainer, with a near-white deck.

| Block | Metadata |
|---|---|
| `bowling_lane`, `bowling_lane_synthetic` | bits 0-1 the facing, towards the pins (S 0, W 1, N 2, E 3); bit 2 the right half (looking down the lane); bit 3 the bumpers up |
| `bowling_approach`, `bowling_approach_synthetic` | bits 0-1 the facing; bit 2 the right half |

Placed by hand a block faces the way the player looks and takes its half from the block behind or
ahead of it in the same column, or else is a right half if the block to its left is a left half.
A sneak-click with an empty hand on any lane block raises or lowers the **bumpers** on every block
of that lane, both halves (a padded rail standing in each gutter; none on the deck). The capping
between lanes is part of every lane block, not a block of its own.

### The rest

| Block | Metadata / NBT | Notes |
|---|---|---|
| `bowling_pins` | `facing`, bit 2 `right`, bit 3 `fallen` | The ten pins in their triangle (12 in apart, rows 10.39 in, 15 in tall, lathed OBJ), in the air cell over the left half's front deck block (`right` 0) or the right half's (`right` 1): one block draws all ten, reaching into the other half. A click plays the ball's roll and 34 ticks later knocks them down with a strike (one scheduled tick, no tile entity); a click on fallen pins stands them again. No collision. Placed by hand it copies the lane block under it |
| `bowling_pinsetter` | `facing`, bits 2-3 the graphic; facing towards the bowlers | A unit for a **pair** of lanes, four blocks wide: the cabinet two blocks deep over the pit (the black curtain on its front), the kickbacks beside both decks, and the masking panel a metre over the front deck blocks (so the pins under it stay free) with its graphic: 0 starburst, 1 cosmic, 2 retro, 3 neon waves (invented; `_e` companions glow, under OptiFine or through Core's `CsmEmissiveOverlay`). The master is the cabinet's bottom cell over the back deck block of the bowlers' right-hand lane's right half. A sneak-click with an empty hand steps the graphic. Light 7 |
| `bowling_ball_return` | facing, towards the settee | A unit two blocks wide centred on the seam between a pair's lanes: the hood (closed at the back) over the track, the hand dryer's grille, and the rack with balls falling to its stop. Facing south (the settee to the south), the master is the east one of the pair's middle two blocks |
| `bowling_settee` | facing, the way a sitter faces | Vinyl on a chrome plinth with a high back; joins side by side, an arm where the run stops, and turns square L and T corners by itself (`shape`, actual); a corner piece beside it that turns into it counts as joined. A click sits on it |
| `bowling_settee_corner` | facing | A quarter round of settee: facing north it joins a straight to its east and one to its north (facing east), the curve's inside its north-east corner. Turn it for the other corners of a horseshoe. It stays for a rounded horseshoe; the straights' own corners are square |
| `bowling_scorer_console` | facing, the screen towards the settee | A pedestal with a tilted touch screen |
| `bowling_scoring_monitor` | facing, towards the reader; NBT below | A hung unit four blocks wide and two tall: two screens on a bar, one a lane |
| `bowling_ball_rack` | facing | A run (`BlockArenaRun`): three shelves of four balls in eight swirled colours, end panels where it stops |
| `bowling_shoe_counter` | facing, towards the customer | A run, its top at a metre, end panels where it stops; it turns L and T corners by itself (a front desk wraps round) |
| `bowling_shoe_cubbies` | facing | Twelve pigeonholes of two-tone rental shoes; stack them for a wall |
| `bowling_shoe_spray` | facing | Two cans and a card on a tray, for a counter top |

Optional pieces left out: there is no oil sheen (a lane's picture is the same oiled or dry), and
the bumpers are one height.

### The scoring monitor

Each screen shows a lane: a header in the screens' colour with LANE n and the frame numbers, then
a row for each of up to three bowlers: the name, ten frames with their marks in the small boxes
(two, three in the tenth: X, /, -, F, pins) and the running total under them once it can be
known (a strike waits for two more balls, a spare for one), and the total. The bowler up has an
amber name and the frame they are in lit; an empty lane says OPEN LANE. The scoring is
`BowlingScore` (plain Java, `BowlingScoreTest`).

A click opens the venue text editor: a line a bowler, three for the left lane and three for the
right, each `NAME: rolls` in score sheet notation (`ALEX: X 9/ 8- X 72`; spaces ignored; a ball
that would knock down more pins than are standing is cut to what is), the left lane's number, and
three buttons: the screens' colour and who is up on each lane.

| NBT | Meaning |
|---|---|
| `b0`, `b1`, `b2` | the left lane's bowlers, `NAME: rolls`, up to 40 characters |
| `b3`, `b4`, `b5` | the right lane's |
| `ln` | the left lane's number, 1-98 (the right is the next) |
| `c` | the screens' colour, a venue colour (royal blue 1) |
| `ua`, `ub` | the bowler up on the left and right lane: 0 none, 1-3 |

```
/blockdata 323 6 181 {ln:1,c:1,ua:1,ub:2,b0:"ALEX: X 9/ 8- X X 72 9/ X",b3:"SAM: X X X 9- 8/ X 7"}
```

### A worked eight-lane centre

```
py -3 dev-env-utils/scripts/gen_venues_bowling.py --layout --commands 320 3 180 > bowling.mcfunction
```

(The foul line's west end at (320, 180), the floor at y 3.) In the canonical frame (lane 1 the
westmost, columns x 0 and 1; the pins to the north; the foul line on the block edge z = 0; the
floor level dy 0, everything else above it):

| What | Where |
|---|---|
| Approaches | x 0..15, z 0..4: lanes 1-4 maple, 5-8 synthetic; meta 2 (left halves) and 6 (right halves) |
| Lanes | x 0..15, z -1..-20 (the deck z -19, -20); lane 3 with its bumpers up (meta 10, 14) |
| Pins | (2L, 1, -19) for lane L from 0, meta 2 |
| Pinsetters | pair P from 0: master (4P + 3, 1, -20), meta `P << 2` (facing south, a graphic each); black concrete under the cabinets at z -21, -22 |
| Ball returns | (4P + 2, 1, 5), meta 0 |
| Settees | a horseshoe a pair: corners (4P, 1, 8) meta 2 and (4P + 3, 1, 8) meta 1, straights (4P + 1, 1, 8) and (4P + 2, 1, 8) meta 2, arms (4P, 1, 7) meta 3 and (4P + 3, 1, 7) meta 1; the console (4P + 1, 1, 6) meta 0 |
| Monitors | (4P + 3, 3, 1), meta 0, with demo scores; hung from a beam at dy 5 on two columns |
| The back | floor (blue wool) z 5..14, the back wall z 14, ball racks x 0..5 at z 13, the shoe counter x 9..13 at z 11, cubbies two high behind it at z 13, the spray on the counter |

In "Venues Arena Test" it is laid at (320, 3, 180), roofless: `data/functions/csm/bowling.mcfunction`
in the save, 664 commands.

### State counts

| Block | Stored (metadata) | Actual | States |
|---|---|---|---|
| `bowling_lane`, `bowling_lane_synthetic` | facing, right, bumpers | mark (7) | 112 each, 224 |
| `bowling_approach`, `bowling_approach_synthetic` | facing, right | mark (4) | 32 each, 64 |
| `bowling_pins` | facing, right, fallen | | 16 |
| `bowling_pinsetter` | facing, design (4) | | 16 |
| `bowling_settee`, `bowling_shoe_counter` | facing | shape (12) | 48 each, 96 |
| `bowling_ball_rack` | facing | end_l, end_r | 16 |
| `bowling_ball_return`, `bowling_settee_corner`, `bowling_scorer_console`, `bowling_scoring_monitor`, `bowling_shoe_cubbies`, `bowling_shoe_spray` | facing | | 4 each, 24 |

**456 states.** The lane pictures are 22 sprites of 64 px (14 lane, 8 approach), the masking
graphics 16 of 64 px (and their 16 `_e` companions); under 1 MB of atlas in all.

### Costs

A lane is chunk geometry: a plain block is a body and four top faces; the pins (ten lathes, about
650 quads a lane) and the pinsetter are the heaviest. A lane block reads at most 26 blocks and an
approach block 6, only when its section is built. The monitors are the one renderer (toggle
`venueBowling`): a few dozen coloured quads a screen a frame and one display list of words a
monitor, compiled when the scores change. The pins' knock is one scheduled tick.
Measured in "Venues Arena Test" from the settee, all four monitors in view: 3.5 to 16 us a
monitor a frame (more bowlers, more words), 34.5 us for the four.

### Traps

- **A lane block's markings are read only when its section is built.** Lengthening a lane at its
  bowler's end moves every mark along it, so `VenueRunRenderUpdater` has every client build the
  sections 24 blocks either way again when a lane block comes or goes (16 along a court net, whose
  sag and antennas move the same way).
- **The pins belong to one half.** `bowling_pins` with `right` 0 sits over a left half; placed by
  hand over a lane block it copies that block's half, but a `/setblock` over the wrong half draws
  the triangle centred on the wrong edge.
- **The pinsetter's master is at the bowlers' right.** Facing south, the unit reaches three blocks
  west of its master, two back (north), and its panel one forward over the decks: the master is
  the pair's east column, over the back deck block.
- **An approach's ends cull, a lane's do not**: a lane's end is open at the gutter, so it is hidden
  only against another lane block. Against anything else (the approach, the pit's cabinet) it
  draws its end, which is what closes the gutter at the foul line.

## Courts and track (Courts, Track & Pool tab)

Outdoor hard courts and a running track at one block a metre, every line where it really
falls. Written by `dev-env-utils/scripts/gen_venues_courts.py` (the courts, and the line art
engine's materials) and `gen_venues_track.py` (the track and field events), both with
`--check`, `--fragments`, `--layout NAME [--commands X Y Z [--rot R]]`, `--preview DIR` and
`--doc`. The geometry is `court_layouts.py` and `track_layout.py`; the engine that paints it is
`venues_lines.py` in Python and `venues.lines` in Java, step for step the same
(`LinePainterTest` holds the Java to samples the generators write, `CourtSamples` and
`TrackSamples`). The pool shares this tab (below); golf and the skate park have their own.

### Line art: lines as geometry, not pictures

Football and the ballpark draw each distinct cell as a 32 px picture. That is fine for a field
whose lines repeat (173 pictures); a 400 m track's bends make every cell different (about 5,800
painted cells, few of them alike, more with staggers and relay marks), so pictures would cost
thousands of sprites and states. The courts and the track instead **compute each cell's top
from the geometry** and bake it as quads:

- A **layout** (`LineArtLayout`) is a base material and an ordered list of paint operations in
  metres in its own frame (x east, z south, cell (i, j) the square [i, i+1] x [j, j+1]). An
  operation paints one material over the intersection of its positive sets less the union of
  its negative sets; a set is a convex polygon (half-planes) or a disc. A lane line on a bend is
  an annulus (disc r1 less disc r0) cut by a half-plane; a stagger is a strip across the lane
  intersected with the lane's annulus; a lane number is strokes of a painted numeral
  (`venues_lines.DIGITS`).
- **A circle is the polygon through its crossings of a grid** of N lines a block, N chosen so no
  chord strays more than 4 mm inside the arc (`n = ceil(1 / sqrt(8 r 0.004))`: 1 for a track's
  bends, 5 for a 1.25 m arc). Within a cell, a disc is just the chords between its crossings of
  that cell's grid lines, and **two cells sharing an edge compute the same crossing on it**, so
  a lane line is continuous from cell to cell all round a bend, at its true radius
  (36.50 m + 1.22 m n).
- `LinePainter.paint(layout, i, j)` cuts the cell's square by each operation's half-planes into
  convex pieces, each one material: **a partition, so nothing overlaps and nothing z-fights**.
- `LineArtBakedModel` (wrapped round the painted and anchor blocks by `LineArtModels` through
  `CsmBakedModelWrappers`) turns the pieces into the block's top quads: fanned polygons, the
  sprite sampled at block-local uv, the colour written into the vertex colour. A raised material
  (the track's inner kerb, 5 cm) stands proud with walls where it is not the cell's own edge.
  Quads are cached by `LineArtKey` (family, layout, cell, quarter turn, colours), 24,576 keys at
  most, emptied at every bake; nothing runs per frame.
- **Materials** (`LineArtMaterials`, written from `venues_lines.MATERIALS`): `SURFACE` and
  `SURROUND` (the family's surface sprite, acrylic or polyurethane, in the anchor's `cc` and
  `sc`), `LINE` and `OVERLAY` (paint in `lc` and `oc`, venue colours), `TAPE` (a beach court's
  tape in `lc`), `GRASS` (the football turf sprite, so it matches `field_turf`), `SAND`, `KERB`,
  `CONCRETE`, `STEEL`, and fixed `WHITE`, `YELLOW`, `BLUE`, `GREEN`, `RED`, `BLACK` paint.

**Drawn width.** A painted band thinner than 1/8 block (12.5 cm) is drawn 12.5 cm wide,
centred on where the true line's centre falls (`venues_lines.MIN_LINE`, applied by `legible()`
as each layout is built: a thin convex band grows on every side, an annulus both ways). The
rules' 5 cm lines are under a screen pixel past about 50 m, and since a line is geometry rather
than a mipmapped texture it does not fade there: it breaks into dashes, worst round a bend. At
12.5 cm a lane line reads continuous from the stands across the whole track (about 150 m) and
from 50 m straight above. The deviation: every line, tape, hurdle mark and numeral stroke under
12.5 cm is 3.75 cm wider each side than the rules (a 10 cm baseline 1.25 cm), so a line measured
to its outer edge now reaches 3.75 cm past it, and a court's boundary line on a block edge
reaches into the next cell (which is why a court's extent and painted cells grew). The Java
tables are generated from the widened layouts, so `LinePainter` needs no rule of its own and
`LinePainterTest` holds it to the same samples. The football and ballpark lines are pictures,
mipmapped, and fade with distance rather than breaking up: they keep their true widths.

**State cost**: a painted cell has one state (metadata 0, the key an unlisted property), an
anchor four. **Atlas cost**: the shared sprites only (acrylic, polyurethane, paint, tape, sand,
kerb, concrete, steel, asphalt, track side and the icons, about a dozen 16-32 px sprites); no
sprite per cell.

### Anchors and painted cells

| Block | Metadata | What it is |
|---|---|---|
| `court_acrylic_anchor`, `track_marking_anchor` | 0-3: the quarter turns clockwise from the layout's frame to the world's (0: its +x east and +z south as drawn) | A cell showing its own piece of the layout, whose tile entity says which layout, where the anchor sits in it and the colours |
| `court_acrylic_painted`, `track_painted` | 0 | A cell that finds the nearest anchor of its family within 12 cells whose layout reaches it (rings out from itself, at most 625 reads, only when its section is built) and shows its piece |
| `court_acrylic`, `track_surface` | the surface colour, 0-15 (`SurfaceColours`) | Plain acrylic or polyurethane, a tint over the same sprite a painted cell uses |
| `sports_sand` | 0 | Sand, for a beach court or a pit |

**Anchor NBT** (`TileEntityLineAnchor`): `lay` the layout (courts: 0 tennis, 1 pickleball,
2 tennis with pickleball over it, 3 basketball, 4 basketball half court, 5 volleyball, 6 sand
volleyball; track: 0 the 400 m track with its field events, 1 long and triple jump, 2 pole
vault), `ax`, `az` the anchor's own cell in the layout's frame, `cc`, `sc` (surface colours),
`lc`, `oc` (line colours, `VenueColours`); a colour left out is the layout's default. By hand an
anchor is placed as the court's centre cell (`ax` = `az` = 0) with the court's far end the way
the placer looks; a sneak-click with an empty hand steps the layout. One anchor at the centre
reaches every cell of a tennis, pickleball or volleyball court; the basketball courts and the
track need more, which `--layout` places on a lattice 25 cells apart.

**Surface colours** (`SurfaceColours`, `cc` and `sc`, and `court_acrylic` / `track_surface`
metadata): 0 green, 1 dark green, 2 blue, 3 light blue, 4 red, 5 terracotta, 6 purple, 7 grey,
8 tan, 9 navy, 10 orange, 11 black, 12 teal, 13 burgundy, 14 yellow, 15 light grey.

### The courts

| Layout | Size and lines | Centre in its frame | Defaults (cc, sc, lc, oc) |
|---|---|---|---|
| `tennis` | ITF doubles 23.77 x 10.97 m, singles 8.23 m, service lines 6.40 m from the net, centre service line, centre marks; baselines 10 cm, other lines 5 cm, measured to their outer edges | the middle of cell (0, 0); the net along the middle of row 0 | blue, green, white, gold |
| `pickleball` | 13.41 x 6.10 m, the non-volley line 2.13 m from the net, centre lines, 5 cm | as tennis | blue, green, white, gold |
| `tennis_pickleball` | tennis with a pickleball court centred on it in the second line colour; the tennis lines painted over | as tennis | blue, green, white, gold |
| `basketball`, `basketball_half` | FIBA 28 x 15 m: the key 4.9 x 5.8 m, the restricted area arc (1.25 m), the three-point line (6.75 m, 0.9 m in from the sidelines), the free throw circle (1.8 m, dashed inside the key), the centre circle; the key and circles in the second surface colour | the middle of cell (0, 0); length north-south | blue, green, white, gold |
| `volleyball` | FIVB 18 x 9 m, the centre line under the net, attack lines 3 m from it with their dashed extensions | the middle of cell (0, 0) | orange, blue, white, gold |
| `sand_volleyball` | FIVB beach 16 x 8 m, the boundary as 5 cm tape in the line colour, no centre line | the west edge of cell (0, 0)'s middle row (so its posts fall in cell middles 0.5 m outside the sidelines) | tan, tan, royal blue, gold |

### The fixtures

| Block | Metadata | Notes |
|---|---|---|
| `tennis_net` | facing (the net's face; the run goes across it) | A run across the court, laid as 13 blocks from cell -6 to 6 on the net row: posts at the run's ends 0.914 m outside the doubles sidelines (a winder on the left one), the net sagging from 1.07 m at the posts to 0.914 m in the middle, where the centre strap is. Actual: `end_l`, `end_r`, `sag` 0-3 and 4 (the middle) |
| `pickleball_net` | facing | The portable net: 7 blocks, posts on feet, 36 in at the posts and 34 in in the middle |
| `volleyball_net` | facing, bit 2 the women's height | 2.43 m (men's) or 2.24 m (women's) to the top of a 1 m band, posts in the end blocks' middles, an antenna over each sideline (the edge of the block next to each post). 11 blocks indoors, 10 on sand. A sneak-click with an empty hand switches the height |
| `tennis_umpire_chair` | facing | A unit two blocks tall |
| `court_players_bench` | facing | A run that turns L and T corners by itself, sat on with a click |
| `court_fence` | the windscreen: 0 none, 1 green, 2 blue, 3 black | Chain-link drawn as Building's is: a post a block, a panel to every side that meets a fence, gate, wall or solid face (CSM's one fence rule, `CsmFenceJoins`, #400), stacking with any chain-link (Building's too), the top rail on the top course; it steps as Building's does (#428, `CsmFenceJoins.stepsUp`): where a run steps up a block the lower run's top course is a step post that rises a block, with a half panel and its windscreen up to it, and the upper run carries its panel across. The curtain does not step |
| `court_divider_curtain` | the colour: 0 green, 1 blue, 2 black, 3 grey | The same joining, mesh and a top pipe |
| `tennis_ball_machine` | facing (the way it shoots) | Decor |
| `court_scoreboard` | facing (towards the reader) | A unit 3 blocks wide, the board 1.5 blocks tall on two posts, the master the left post's foot. Each player's colour, serve lamp, name, games by set (the current set in amber) and points |
| `basketball_hoop_pole` | facing (towards the court) | A unit: a square pole 1 m behind the baseline, an extension arm, the board 1.8 x 1.05 m with its bottom at 2.9 m and face 1.2 m inside the baseline, the rim at 3.05 m (its centre 1.575 m in), a net. The master is the pole's cell. The arena's `basketball_stanchion` serves an indoor court |

**Court scoreboard NBT**: `p1`, `p2` (12 characters), `g1`, `g2` (games by set, up to five,
`"6 4 2"`, `-` for an empty square), `pt1`, `pt2` (3 characters: `0`, `15`, `30`, `40`, `AD`),
`srv` (0 none, 1, 2), `c1`, `c2` (venue colours). A click opens the venue text editor.

```
/blockdata X Y Z {p1:"OKAFOR",p2:"LINDQVIST",g1:"6 3 4",g2:"4 6 3",pt1:"40",pt2:"AD",srv:2}
```

### The track

`track_400m` is the World Athletics standard track: straights of 84.39 m, bends with the inner
kerb's outer edge at 36.50 m, eight 1.22 m lanes (each lane's 5 cm line on its outer side, so
lane n's outer line ends at 36.50 + 1.22 n), 176.91 x 92.52 m to the outside of lane 8, plus a
1 m apron. Lane 1 is measured 0.30 m from the kerb, the others 0.20 m from their inner line;
lane 1's measurement line is 400.0 m. In its frame the centre is (0.5, 0) (the west edge of the
middle of a cell across, the soccer pitch's centre, so a pitch from `gen_venues_football.py
--layout soccer` laid at the same centre cell sits concentric); the straights run east-west,
the home straight south, running anticlockwise, the finish line at the east end of the home
straight (x = 42.695).

Painted, in order: the surface (lanes, apron, the home straight's chute carried 28.6 m west of
bend 2 for the 100 m and 110 m hurdles starts, and the west D for the high jump fan and the
javelin runway; grass elsewhere), the raised inner kerb, the lane lines, then the markings:

| Marking | Colour | Where |
|---|---|---|
| Finish line, 100 m and 110 m H starts | white | across the eight lanes; the starts on the chute |
| 400 m starts | white | staggered into bend 1: lane n `2 pi d_n` ahead, d_n the measurement radius over lane 1's |
| 200 m starts | white | lane 1 at the start of bend 2, the others `pi d_n` into it |
| 800 m starts and break line | green | staggered one bend plus the break's correction; the break line across the back straight where bend 1 ends |
| 4 x 100 m takeover zones | yellow | 30 m, the scratch line 20 m in, at 100, 200 and 300 m from each lane's 400 m start |
| 4 x 400 m first takeover | blue | 10 m either side of each lane's 400 m start |
| Hurdle marks | 100 m H yellow, 110 m H blue, 400 m H green | 10 cm ticks on both lines of every lane at each hurdle |
| Lane numbers | white | 0.8 m numerals before the finish (read from outside the track) and beyond the 100 m start (read from the blocks) |

**The curve scheme and its cost.** Each bend's lines are discs about the bend's centre drawn
as the grid-crossing polygon above, so a line is continuous across every cell edge, at its true
radius, exact to 4 mm; a stagger or relay line is a strip square to the lane at the lane's own
measured distance. A painted cell is one state; the track is 5,833 painted cells (32 anchors),
which bake to a few quads each when first drawn (about 6 quads a cell on average, under 1 MB of
cached quads for the whole track) and cost no sprite.

Field events in the same layout (so their lines and the track's share cells): the javelin runway
(4 m, 30 m long, its 8 m arc at the west D's edge) with its 28.96 degree sector to 85 m; the
shot put circle (2.135 m, concrete) at (60.5, -13.5) and the discus and hammer circle (2.50 m)
at (64.5, 10.5) in the east D, each with its 34.92 degree sector (25 m, 80 m) and 75 cm side
lines. `long_jump` (a layout of its own): a 1.22 m runway 45 m long, take-off boards at 2 m
(long jump) and 11 and 13 m (triple jump) from the pit, a 2.75 x 9 m sand pit with a concrete
rim. `pole_vault`: a runway, the planting box (1 m, 60 cm tapering to 15 cm, steel), the zero
line, a surfaced landing area for the pit.

### Track and field equipment

| Block | Metadata | Notes |
|---|---|---|
| `track_hurdle` | facing (the way the runners go), bits 2-3 the height: 0 0.762 m, 1 0.838 m, 2 0.914 m, 3 1.067 m | 1.18 m wide, centred on its block; feet towards the runners; a sneak-click steps the height |
| `starting_block` | facing | Decor |
| `shot_put_toe_board` | facing (the throw) | Placed on the circle's centre cell; drawn as the 1.21 m arc on the circle's front edge |
| `track_timing_tower` | facing (the camera's) | A unit 4 blocks tall: tripod mast, platform, camera |
| `track_lap_counter` | facing (towards the runners) | A unit 2 blocks tall: LAPS TO GO on two flip cards and a bell. A click turns it down a lap and rings the bell at 1; a sneak-click with an empty hand opens the editor. NBT `laps` 0-99 (25) |
| `high_jump_mat` | facing (towards the approach) | A unit: the 6 x 4 m mat (0.7 m) behind its two standards 4.02 m apart, the bar at 2.0 m. The master is the mat's front middle cell |
| `pole_vault_pit` | facing (towards the runway) | A unit: the 4 x 6 m pit and the front pads either side of the box, the standards 4.35 m apart, the bar at 5.0 m. The master's front edge is the zero line, the box in the gap in front of it |
| `throwing_cage` | facing (the throw) | A unit: netting 7 m tall on ten posts round the circle at 4 m, a 6 m mouth. The master is the back of the cage, 4 m behind the circle's centre |
| `steeplechase_barrier` | facing (towards the runners) | A unit 4 blocks long, the beam at 0.914 m |

### Worked layouts

```
py -3 dev-env-utils/scripts/gen_venues_courts.py --layout tennis_pickleball --commands X Y Z
py -3 dev-env-utils/scripts/gen_venues_track.py --layout track_400m --commands X Y Z [--rot 1]
```

(`X Y Z` is the layout's cell (0, 0) at the ground's level; `--rot R` turns it R quarters
clockwise, the anchors' metadata and the fixtures' facings with it.) The commands lay the
extent: painted cells where a line falls, anchors with their NBT, plain surface, sand or
`field_turf` elsewhere, a court's run-off as the surround, then the fixtures one block up (the
tennis net, umpire chair and benches; the other nets; the hoops; the track's timing tower, lap
counter, a flight of hurdles and the starting blocks, the steeplechase barrier, the high jump
mat, the toe board and the cage; the pole vault pit). Run them as an mcfunction or through a
build script.

In "Venues Arena Test" (`data/functions/csm/courts.mcfunction` and `track.mcfunction` in the
save, 457 and 927 commands; raise `maxCommandChainLength` first): tennis with pickleball at
(450, 3, -30), basketball at (480, 3, -30), sand volleyball at (510, 3, -30), the track's centre
cell at (530, 3, 60), the jumps runway's cell (0, 0) at (470, 3, 6) and the pole vault's at
(540, 3, -4); a chain-link fence with windscreens, a divider curtain, a ball machine, a portable
pickleball net and a court scoreboard (441, 4, -14) round the tennis court.

| What | Painted cells | Anchors | Commands |
|---|---|---|---|
| `tennis` / `tennis_pickleball` | 139 / 183 | 1 | |
| `pickleball` | 58 | 1 | |
| `basketball` / `basketball_half` | 291 / 169 | 2 / 1 | |
| `volleyball` / `sand_volleyball` | 115 / 80 | 1 | |
| `track_400m` | 5,833 | 32 | 864 with its fixtures |
| `long_jump` / `pole_vault` | 136 / 120 | 3 / 3 | |

### Costs

The surfaces are chunk geometry: a painted cell is the plain body and its top's pieces (one to a
few dozen quads where small circles are cut fine; on the track about six), baked once a key and
cached; an anchor search reads at most 625 blocks, only when a section is built. Measured in
"Venues Arena Test" looking over the whole track from the home straight's stand side (12 chunk
view, the track, field events and courts in view): 0.59 ms of render work a frame, 1,350 fps
uncapped, no per-frame cost of the lines at all. The renderers are the court scoreboard and the
lap counter (a few coloured quads and one display list each; toggle `venueCourts`).

**States**: `court_acrylic`, `track_surface` 16 each; `sports_sand` 1; the anchors 4 each; the
painted cells 1 each; `tennis_net`, `pickleball_net` 80 each (facing, ends, sag); `volleyball_net`
128; `court_fence` 2,048 (a four-way side each, for the steps of #428); `court_divider_curtain`
128; `court_players_bench` 48; `track_hurdle` 16;
the other twelve fixtures 4 each. **2,619 states** for 27 blocks, against the thousands a
picture-per-cell track would have needed. **Atlas**: 57 small sprites, 25,088 texels (0.07% of
the atlas, which was already past 8192 x 4096).

### Traps

- **Keep layouts' extents apart.** A painted cell takes the nearest anchor of its family whose
  layout reaches it; two courts whose extents overlap may each draw the other's cells.
- **A painted cell reads its anchor only when its section is built.** The anchor's tile entity
  asks for every cell within 13 blocks to be drawn again when it loads or changes, so a
  `/blockdata` on an anchor (a colour) shows at once; a painted cell placed after a section was
  built is drawn with it.
- **Lines are geometry, so they alias.** A 5 cm line is under a pixel beyond about 50 m and
  breaks into dashes rather than fading as a mipmapped texture would, so every paint band is
  drawn at least 12.5 cm wide (`MIN_LINE`, above). A new layout gets this for nothing; lower
  `MIN_LINE` only after looking from 150 m in game.
- **Vertex colours.** The pieces' colours are in the vertex colour (no tint index), which both
  lighting pipelines multiply in; a shader pack that ignores vertex colour draws them grey.
- **The ops tables are text.** As an array initializer a track's 20,000 numbers would pass a
  method's 64 KB limit, so `TrackLayouts` holds them as short string literals parsed at class
  load (`LineArtLayout.table`).
- **A layout is append-only by id.** Anchors save `lay`; add layouts at the end of
  `court_layouts.layouts()` / `track_layout.layouts()`.
- **Registry names**: the arena already has `court_painted` (the maple court's painted cell);
  the acrylic court's blocks are `court_acrylic_anchor` and `court_acrylic_painted`.


## The pool (Courts, Track & Pool tab)

A competition pool built from blocks round real water, one block a metre. Written by
`dev-env-utils/scripts/gen_venues_pool.py` (`--check`, `--fragments`, `--layout NAME
[--commands X Y Z [--rot R]]`, `--preview DIR`, `--doc`). The floor's lane lines are a third
line art family (`pool`, `PoolLayouts.java`, held by `LinePainterTest` to `PoolSamples`); every
other piece is a baked model.

### How a pool goes together

The deck is level with the water: the water fills the pool's footprint from the deck's level
down (its surface 2 px under the deck's top), `pool_gutter` rings it at the deck's level, tile
walls go down from under the gutter to the floor, and the deck is round the gutter. A 25 m
pool's water is three blocks deep (2.9 m), the diving well's five. Nothing stands in the water:
a block in a water cell leaves a hole in the water and a box of water faces round it, so the
lane ropes, ladders and boards stand in the air above and reach down into the water by drawing
past their own block.

**Lanes.** 2.5 m lanes on a 1 m grid put a lane's middle a quarter of the way across a block,
from one side or the other in turn. An 8-lane pool is 21 m wide (lanes 1-8 with 0.5 m outside
them) and a 10-lane pool 25 m (lanes 0-9): lane n is in the same place from the side walls in
both, so an odd lane's middle is always a quarter of a block from the lower-coordinate edge of
its block and an even lane's three quarters, provided the swimmers at the start end face north
or east. `--layout` lays the start end that way (`--rot` 2 and 3 are the same pools as 0 and 1
with the ends swapped); every quarter-block offset below rests on it.

### Placing (metadata and NBT)

| Block | Metadata | Notes |
|---|---|---|
| `pool_tile` | the colour, 0-15 (`SurfaceColours`; 15 light grey, the default) | Glazed 25 cm tile for walls and floor, tinted |
| `pool_deck` | the colour (8 tan by default) | Non-slip deck tile |
| `pool_gutter` | 0 | The deck-level gutter: a white grate on top |
| `pool_floor_anchor` | 0-3, the layout's quarter turns | NBT `lay` (0 `pool_25m`, 1 `pool_50m`, 2 `diving_well`), `ax`, `az`, `cc`, `lc` (the line colour, default black). As the courts' anchors |
| `pool_floor_painted` | 0 | A floor cell with its piece of the lane lines: 25 cm black lines down each lane's middle ending 2 m from each end wall in a 1 m T |
| `pool_wall_target` | (a sneak-click steps the piece) facing (into the pool) bits 0-1; bit 2 the stem 12 px from the left as a swimmer sees the wall rather than 4; bit 3 the top tile (cross bar 50 cm across, then the stem) | A full wall tile with the lane's target, 25 cm wide |
| `pool_touchpad` | facing; bits 2-3 the piece, stepped by a sneak-click, as the swimmer sees it: 0 whole, 1 a 10 cm gap in the middle, 2 a gap at the left edge, 3 at the right edge | A full wall tile carrying the touch pad: black, yellow edged. Pads are 2.4 m on 2.5 m lanes, so each gap falls in a block's middle or at its edge; a pad ending in a 0.5 m side space is drawn as piece 1, its far half over the space |
| `pool_lane_rope` | the facing names where it runs: north along z through the block's middle, east along x through the middle, south along z on the west edge, west along x on the north edge; bits 2-3 the colour (0 blue, 1 green, 2 yellow, 3 red), stepped by a sneak-click | Floats at the water line, in the air block over the water. No collision |
| `pool_backstroke_flags` | facing | A run across the pool 5 m from each end, in the block two over the deck: pennants on a line 1.8 m over the water on the block's back edge (so the line falls on the 5 m mark from a block edge), a pole from each end of the run down to the deck. No collision |
| `pool_starting_block` | the lane number, 0-9; lane 1 by hand, stepped by a sneak-click | Stands on the gutter at an end, faces the water (read from the world, not stored) and sits in its block where its lane's middle is, from the number alone (above). Numbered front and sides |
| `pool_ladder` | facing (into the pool); bit 2 the grab rails alone, switched by a sneak-click | OBJ from the block over the gutter, down 2.75 m into the water. Decor: swim up |
| `pool_lifeguard_chair` | facing | A unit three blocks tall with its umbrella |
| `pool_springboard_1m`, `pool_springboard_3m` | facing (towards the water) | Units: a 4.88 m board 1 m / 3 m over the water, its tip 1.5 m past the pool's edge with the master on the gutter |
| `pool_dive_platform` | facing | A 5 m platform 2 m wide and 6 m long on a column, tip 2.25 m in front of the master (1.25 m past the edge with the master a block back from the gutter), a ladder at the back. Needs a 3.7 m deep well: the diving well layout is 5 blocks |
| `pool_pace_clock` | facing; bit 2 on a stand rather than a wall: by hand, when sneaking or with no wall behind | A 60 second dial: red sweep hand once a minute, black hand once an hour, from the world's total time, so every clock agrees. Hands by `TileEntityPaceClockRenderer` |
| `pool_scoreboard` | facing | A board 4 x 2 blocks on two posts (OBJ). Text engine (`BlockVenueSign`, style `POOL_BOARD`): `l0` the event, `l1` the heat, `l2` the swimmers by lane separated by commas (more than eight names and the board shows ten rows, lanes 0 to 9, for a ten-lane pool; eight or fewer, lanes 1 to 8), `l3` their times and `l4` their places separated by spaces, `l5` the race clock, `col` the header colour. The winner's row is amber. Facing south it runs from a block east of its master to three west |

```
/blockdata X Y Z {l0:"WOMEN 100 FREE",l1:"FINAL",l2:"OKAFOR,LINDQVIST,MORENO,TANAKA,BAUER,SILVA,NOVAK,REYES",l3:"55.12 54.87 53.94 54.02 54.66 55.40 55.98 56.31",l4:"6 4 1 2 3 7 5 8",l5:"0:53.94"}
```

### Worked layouts

```
py -3 dev-env-utils/scripts/gen_venues_pool.py --layout pool_25m --commands X Y Z [--rot 1]
```

`X Y Z` is the pool's north-west water cell at the deck's level. The commands clear the air
over the deck, lay the floor (anchors and painted cells), the water, the walls with targets at
the turn end and pads over targets at the start end, the gutter ring and a 3-block deck, then
the ropes (red within 5 m of each end, yellow, blue and green outwards from the middle), flags,
numbered blocks at both ends, four ladders, the lifeguard chair, the pace clock on its stand and
the scoreboard over the turn end's deck. `diving_well` (12 x 12, five deep) has the two
springboards on its south side and the platform on its north.

| Layout | Size | Painted floor cells | Anchors | Commands |
|---|---|---|---|---|
| `pool_25m` | 21 x 25, 8 lanes | 184 | 1 | 1,022 |
| `pool_50m` | 25 x 50, 10 lanes | 480 | 2 | 2,158 |
| `diving_well` | 12 x 12 | 0 | 0 | 273 |

In "Venues Arena Test" (`data/functions/csm/pool.mcfunction`): the 25 m pool's deck at y 6,
its water x 690..710, z -20..4; the diving well x 720..731, z -20..-9.

## Golf (Golf tab)

`dev-env-utils/scripts/gen_venues_golf.py` (`--check`, `--fragments`, `--layout green|range|
minigolf --commands X Y Z [--rot R]`). Decor first: nothing simulates a ball.

### Placing

| Block | Metadata | Notes |
|---|---|---|
| `golf_turf` | bits 0-2 the cut: 0 putting green, 1 collar, 2 fairway, 3 rough, 4 tee, 5 green with the cup, stepped by a sneak-click; bit 3 the mower ran east-west (by hand: fairway, the way the placer looks) | Mown stripes as actual state from the block's position (a block wide on a green, collar and cup, two on a fairway and tee, none in the rough), so neighbouring blocks with the same cut and direction make one pattern whatever order they were placed in |
| `golf_bunker_sand`, `golf_cart_path` | 0 | Raked sand; broom-finished concrete |
| `golf_cart_path_curb`, `minigolf_border` | the sides with a rail: north 1, east 2, south 4, west 8 | `BlockEdgeRail`: a low rail along any of its block's sides, standing on the surface in the block above it; corners overlap into a post. A click with an empty hand on a side toggles it (the last one stays) |
| `golf_flagstick` | facing; bits 2-3 the flag: 0 red (front), 1 white (middle), 2 blue (back), 3 yellow | In the block over the cup, its foot in the hole. Sneak-click steps the flag |
| `golf_tee_marker` | facing; bits 2-3 0 red, 1 white, 2 blue, 3 gold | One marker; lay two |
| `golf_yardage_marker` | facing; bits 2-3 100 (red), 150 (white), 200 (blue), 250 yd (yellow) | A post with the number both sides |
| `golf_hole_sign` | facing | The tee sign, a unit two blocks tall. Text engine (style `GOLF_HOLE`): `l0` the hole, `l1` its par, `l2` the yards from each tee separated by spaces (back tee first, up to three, each under a blue, white or red square), `l3` a line under them; `col` the header colour (dark green). Also a mini-golf hole's number |
| `golf_ball_washer`, `golf_bench` | facing | The bench is a run, sat on with a click |
| `driving_range_mat`, `range_tee_divider`, `range_ball_bucket` | facing | A bay is a mat with a divider each side and a bucket |
| `range_ball_dispenser` | facing | A unit two blocks tall |
| `range_target_flag` | facing; bits 2-3 50, 100, 150, 200 yd | A 2 m pole and flag with the distance board at its foot |
| `minigolf_carpet`, `minigolf_cup` | the colour (`SurfaceColours`, 0 green) | Carpet, tinted; the cup is the same with a hole |
| `minigolf_ramp`, `minigolf_scorecard_stand` | facing | A carpeted hump across the lane; the scorecard and pencil stand |
| `minigolf_windmill`, `minigolf_loop` | facing | Units (OBJ): a windmill three blocks tall with its sails on its front; a loop-the-loop on the lane |

```
/blockdata X Y Z {l0:"7",l1:"4",l2:"412 388 341",l3:"HCP 5"}
```

### Worked layouts

`green` (origin the middle of the green): an oval green 13 x 10 with its collar, the cup and a
red flag, a bunker, fairway striped in from the south, rough round them, a tee box with markers,
the tee sign and a ball washer, a yardage marker, a bench and the cart path with its curb (833
commands). `range`: four bays facing north with dividers, buckets and the dispenser, and flags
on the range at a quarter of their distances (1,042). `minigolf`: an L-shaped hole with a ramp
and a straight one past the windmill and through the loop, borders worked out from the carpet's
edges, cups, a scorecard stand and a hole sign (137). In "Venues Arena Test"
(`data/functions/csm/golf.mcfunction`, `minigolf.mcfunction`): the green at (700, 3, 40), the
range at (740, 3, 80), mini-golf at (720, 3, 40).

## The skate park (Skate Park tab)

`dev-env-utils/scripts/gen_venues_skate.py` (`--check`, `--fragments`, `--layout park
--commands X Y Z [--rot R]`). Smooth concrete, every curve drawn true.

### Placing

| Block | Metadata | Notes |
|---|---|---|
| `skate_concrete` | 0 | Smooth trowelled concrete, for the flat and the deck |
| `skate_quarter_pipe` | facing (the way the riding surface faces); bits 2-3 the piece: 0 the 1 m quarter pipe, 1-3 the 2 m one's front, back and top blocks (the back behind the front, the top over the back) | Sneak-click steps the piece. A half pipe is two facing each other with flat between |
| `skate_bowl_corner` | facing | The 1 m transition turned a quarter about the block's inside corner: in model terms, the corner of a north-facing quarter pipe to its west and a west-facing one to its north |
| `skate_ramp` | facing (the way it faces: it rises away); bits 2-3 0 kicker (0.375 m), 1 bank's lower half, 2 bank's upper half, 3 box top (0.5 m, steel edges) | A funbox is a bank's lower half, box tops and another lower half facing the other way |
| `skate_grind_rail`, `skate_ledge` | facing | Runs: a round rail 30 cm up on posts; a concrete ledge with a steel edge |

### How the curves and collision are made

A quarter pipe is the solid under a circle of radius 1 m (or 2 m) swept along its block, cut
into OBJ quads a sixteenth of the radius apart (`swept()`): riding surface, flat top, sides and
back, coping a steel tube along the lip. The 2 m one is the same circle cut at the block lines
into three blocks, so the pieces meet exactly. The bowl corner is the 1 m transition as a
surface of revolution (8 rings x 8 sectors) about the corner, flat there and vertical along the
quarter circle, with the coping as eight straight lengths; its edges are the straight quarter
pipe's profile, so it meets its neighbours exactly.

Collision is a staircase: a box a 2 px column (a 4 x 4 px cell in the bowl corner) under the
curve, as high as the curve at the column's middle (`BlockSkateElement`, boxes written into the
tab line). Steps are under 4 px but the last one at the lip of a transition (6 px on the 1 m
quarter pipe), under a player's step height, so a player walks up a quarter pipe and onto the
deck behind it (checked in game: walking into the half pipe climbs it and drops off the back).
Nothing rides, slides or grinds.

`park` (16 x 12): a 1 m half pipe, a 2 m quarter pipe with its deck, a bowl's inside corner, a
funbox, a kicker, a ledge and a rail (256 commands); in "Venues Arena Test" at (760, 3, -20).

## Pool, golf and skate park: state counts, costs, traps

| Block | States |
|---|---|
| `pool_tile`, `pool_deck` | 16 each |
| `pool_gutter`, `pool_floor_painted` | 1 each |
| `pool_floor_anchor` | 4 |
| `pool_wall_target`, `pool_touchpad`, `pool_lane_rope`, `pool_backstroke_flags` | 16 each |
| `pool_starting_block` | 40 (10 numbers x 4 facings, the facing actual) |
| `pool_ladder`, `pool_pace_clock` | 8 each |
| the four pool units and `pool_scoreboard` | 4 each |
| `golf_turf` | 24 (6 cuts x direction x stripe) |
| `golf_flagstick`, `golf_tee_marker`, `golf_yardage_marker`, `range_target_flag`, `golf_bench`, `minigolf_border`, `golf_cart_path_curb`, `minigolf_carpet`, `minigolf_cup` | 16 each |
| the other golf blocks | 1 or 4 each |
| `skate_quarter_pipe`, `skate_ramp`, `skate_grind_rail`, `skate_ledge` | 16 each |
| `skate_bowl_corner` 4, `skate_concrete` 1 | |

**477 states** for 50 blocks (pool 178, golf 230, skate 69). **Atlas**: 99 sprites, 56,064
texels (0.06 Mpx; the atlas was already past 8192 x 4096). **Frame cost**: the pool floor is
line art (chunk geometry, as the courts); the renderers are the pool scoreboard and the tee
signs (a few coloured quads and one display list each) and the pace clock (four quads a
frame), all under the `venueCourts` render toggle. Nothing ticks.

**Costs** are one table, `VenuesFabricatorRules.POOL_GOLF_SKATE`, which
`audit_fabricator_costs.py` reads rather than repeats: tile hardened clay, painted or marked
tile and a touch pad a dye or a wiring harness more; ropes string and dye; starting blocks and
ladders iron; boards planks and iron, the 3 m board and the platform concrete mix; the clock
and the scoreboard enclosures, LED modules and a control board; turf dirt and seeds; carpet
wool and dye; the windmill bricks, planks and wool; skate pieces concrete mix and iron.

### Traps

- **Nothing in the water.** A block in a water cell is a hole in the water with water faces
  round it; a fixture over the water stands in the air above it and draws down into it (the
  rope floats dip 2 px into the water block, the ladder reaches 2.75 m down as OBJ, since a
  JSON element stops a block below its own).
- **The start end faces north or east.** Starting blocks place themselves from their number on
  that rule; `--layout` keeps it by folding `--rot` 2 and 3 into 0 and 1.
- **Wall tiles are not tinted.** Targets, pads and the gutter use the tile drawn in colour 15
  (`pool_tile_white`); lay the walls in `pool_tile` colour 15 to match.
- **A texture must be square.** The pennant strip was 32 x 16 and drew as the missing texture.
- **The flagstick and range flag end at 31.9 px**: the octagon helper staggers its boxes and a
  pole to 32 fails to load (as the stanchion trap above).
- **The scoreboard is OBJ** because it is wider than a JSON element may reach.
- **Skate collision is per block**, not per unit: a 2 m quarter pipe is three blocks each with
  its own staircase, so it is pieces of one block (`BlockSkateElement`), not a `BlockVenueUnit`,
  whose cells each take one box.

## Brands

None. Team, league and sponsor names are what players type into the signs, the scoreboard and
the banners (HOME and AWAY by default). The idle video is an invented intro and a noise meter;
the ribbon's crawl reads LET'S GO. The concourse's signs say what is sold (HOT DOGS,
COLD BEER, DRAFTS, SOFT SERVE), never whose; the box office headers say BOX OFFICE, WILL CALL
and TICKETS, and the marquee shows what is typed into it. The ice resurfacer
is a generic machine with no maker's name; the scorer's table plays an abstract pattern. The
ballpark's line score says AWAY and HOME until typed into; its helmets, bats, water cooler and
pitching machine carry no maker's name. The football and soccer scoreboards say HOME and AWAY,
the end zones HOME and AWAY until typed into; the goals, heater, fan and boards carry no maker's
name. The bowling centre's masking graphics are invented (a starburst, a cosmic scene, retro boomerangs, neon waves), its scoring monitors show the names typed into them, and the ball return, settees, console and shoe spray carry no maker's name. The court scoreboard says HOME and AWAY until typed into; the nets, ball machine, hoop, hurdles, blocks, mats, cage and timing camera carry no maker's name. The pool scoreboard and tee signs say what is typed into them; the pool, golf and skate park pieces carry no maker's name.

## Traps

- **A model's parent in an item model is `csm:block/...`**, not the blockstate's `csm:...`.
- **The aisle-end block reads only `BlockStadiumSeat`s**, never another aisle-end block, so the
  two never ask each other for their facing in a loop.
- **The seat shell is grey on purpose.** Its colour is the tint; a texture with colour in it
  would be multiplied twice.
- **A painted floor block reads its anchor only when its section is drawn.** The client redraws
  only the chunk section a block change is in, so the anchor has a tile entity (no data, no tick)
  whose load, update and removal ask for the cells within ten blocks to be drawn again. Without
  it, painted cells across a section line from a newly placed anchor stay plain.
- **Two rink pictures are centred on a block line** (centre ice and the goal crease), on their
  anchor's left edge looking forward: on a rink of odd width they sit half a block off.
- **A model reaching past its cell is drawn with that cell's chunk section.** The stanchion's
  backboard is four blocks over its master: with the master's section out of view (looking
  straight up at the rim across a section line) the whole stanchion is culled with it.
- **Boards are drawn without ambient occlusion** (the OBJ corners and curves through
  `"custom": {"ambient": false}`), or the floor darkens their white face from the foot up.
- **A unit's footprint is written into its tab line** by the generator from its boxes; a box
  reaching less than 6 px into a cell does not claim it, and has no collision there.
- **A JSON element may not reach 32 exactly plus an epsilon.** The octagon helpers stagger
  their four boxes by 0.004 px, so a round part ending at 32 fails to load; end it at 31.9.
