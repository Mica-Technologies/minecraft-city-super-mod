# Sports & Venues

Arenas, stadiums, ballparks, football and soccer fields, bowling alleys, courts, a running track, a
competition pool, golf and a skate park, mostly at real size (one block a metre). It is the
**CSM: Sports & Venues** module, and it needs nothing but **CSM: Core**.

Nothing here plays a sport for you: there is no puck, ball or score keeping by itself. What works
is what a venue's staff would run: scoreboards and their clocks, ribbon boards and marquees,
turnstiles and tickets, stadium lights, bowling scores, seats you can sit in, and floors and fields
that paint their own lines.

## The tabs

| Tab | What's in it | Catalogue |
|---|---|---|
| **Seating & Venue** | The seating bowl (stadium seats, aisle ends with row letters, wheelchair spaces, step lights, handrails, glass guards, section signs), aluminium bleachers, the press box, the ticket booth and stadium light towers | [Seating](../reference/venues-seating.md) |
| **Arena** | Rink ice and the maple court with their markings, dasher boards and glass, goals, benches, the scorer's table; the centre-hung scoreboard, ribbon boards, banners, speakers and catwalk | [Arena](../reference/venues-arena.md) |
| **Concourse** | Concession counters and machines, menu boards, the beer kiosk, turnstiles and the ticket scanner, suite fixtures, the team store, the marquee, gate blades and the box office window | [Concourse](../reference/venues-concourse.md) |
| **Ballpark** | Baseball and softball: the field, its markings, the mound, bases, dugouts, nets, the outfield wall, foul poles and scoreboards | [Ballpark](../reference/venues-ballpark.md) |
| **Football & Soccer** | Full-size fields with every line, goals, the sideline and scoreboards | [Football & Soccer](../reference/venues-football.md) |
| **Bowling** | Lanes that mark themselves, pins, pinsetters, ball returns, settees and the scoring monitors | [Bowling](../reference/venues-bowling.md) |
| **Courts, Track & Pool** | Tennis, pickleball, basketball and volleyball courts, a 400 m track with its field events, and a pool with its fittings | [Courts, Track & Pool](../reference/venues-courts.md) |
| **Golf** | A course, a driving range and mini-golf | [Golf](../reference/venues-golf.md) |
| **Skate Park** | Quarter pipes, a bowl corner, ramps, a rail and a ledge | [Skate Park](../reference/venues-skate.md) |

## Big pieces and runs

Two rules come up all over the module:

- **Multi-block units** (the scoreboards, goals, the basketball stanchion, the ice resurfacer, the
  ticket booth, light heads, springboards and so on) fill their whole footprint when placed. If
  anything is in the way they won't place, and the action bar says **Not enough room: blocked at
  x, y, z**. Click anywhere on one; breaking any part removes it all.
- **Runs** (benches, dugout rails, the scorer's table, concession counters, the shoe counter,
  settees) join side by side, draw their end pieces only where the run stops, and turn L and T
  corners by themselves, the way stairs do.

## Seating

**Stadium seats** come in ten colours. Seats facing the same way side by side make a row, with
armrests between them and end standards where the row stops.

- **Right-click** a seat to sit in it (or to put down a folded seat). **Sneak + right-click** folds
  it up or down.
- Rows rise **a block at a time**. In a 2-deep row (a lower bowl) the front block is legroom and
  the seat stands in the back block. In a 1-deep row (a steep upper bowl) every block holds a seat.
  A seat placed by hand works out which shape it is from the floor in front of it.
- Put an **Aisle-End Seat** in the end block of a row: it copies the colour and shape of the seat
  beside it and shows the **row letter** on its end plate. **Sneak + right-click** steps the
  letter. There are two blocks: rows A to P, and rows Q to Z and AA to FF.
- The **Companion Seat** goes beside a **Wheelchair Space** and takes the colour of the seats
  beside it.
- **Aisle handrails** and **glass guards** follow the slope of the aisle. **Sneak + right-click**
  a handrail to step it through its pieces: Level, Steep (1:1), 1:2 over the tread, 1:2 over the
  stair.
- The **section** and **portal signs** are [wayfinding panels](wayfinding.md): right-click to edit
  the number or text.

**Aluminium bleachers** are built the same way, a block up per row. Fill every block under the rows
with **bleacher frame**, and right-click a seat block with an empty hand to sit on its plank.

## Rinks and courts: laying the markings

The face-off circles, the crease, centre ice and a basketball court's keys are pictures laid out
round an **anchor** block:

1. Lay the floor: **rink ice** (white, red, blue or crease blue) or **court maple**.
2. Place the anchor (**Rink Ice Spot** or **Court Floor Anchor**) where the marking's middle goes.
   It faces the way you look. **Sneak + right-click** with an empty hand to choose the marking:

    | Anchor | Markings |
    |---|---|
    | Rink ice spot | End zone face-off circle, Neutral zone face-off spot, Centre ice, Goal crease |
    | Court floor anchor | Basket end (natural, navy or crimson key), Centre court |

3. Fill the floor round it with **painted** blocks (**Rink Ice Painted** or **Court Painted**),
   by hand or with `/fill`. Each painted block shows its piece of the nearest anchor's picture.
   Where the picture has nothing, a painted block is plain ice or maple.

A rink anchor reaches 5 blocks each way, a court anchor 9. The straight lines (red, blue and goal
lines; court boundary and centre lines) are separate **line** blocks that run the way you face.

**Dasher boards** go round the ice, facing it, with **dasher glass** stacked on top (two high along
the sides, three at the ends). Runs close themselves with an end post. For the corners use the
**45 degree corner**, or lay the true **curve**: each corner block has fifteen cells along a quarter
circle of radius 8; **sneak + right-click** a curve piece to step to the next cell. The **bench
gate** and **penalty box door** open and shut on a click.

Ice is as slippery as vanilla ice.

## Scoreboards

### The centre-hung scoreboard

The large (12 x 8) and small (6 x 4) **Centre-Hung Scoreboards** hang from a truss or ceiling: use
the item on the **underside** of the block they hang from.

- **Right-click** opens its editor: **Home** and **Away** names, **Score** and **Shots** (with +1
  buttons), each team's **Colour** (click to step, shift-click to step back), the **Period**, the
  **Clock (m:ss)** and the **Period length (m:ss)**, the **Screens** mode, **Start Clock** / **Stop
  Clock**, **Reset Clock** and **Done**.
- **Sneak + right-click** with an empty hand, or a **redstone pulse** at any of its blocks, starts
  and stops the clock. The action bar shows the time it stopped at.
- The clock counts down in tenths and stops at 0.0. A new board's period is 20:00.

| Screens | Shows |
|---|---|
| **Score while the clock runs, else video** (default) | The score while the clock runs, an intro video while it's stopped |
| **Score** | Always the score |
| **Video** | Always the video |

Team colours, here and on every venue board: Navy, Royal Blue, Ice Blue, Teal, Green, Forest
Green, Gold, Orange, Red, Crimson, Maroon, Purple, Black, Silver, White, Brown.

### The other boards

| Board | Editor holds | Clock |
|---|---|---|
| **Ballpark scoreboard** | Away and home teams, runs by inning (numbers separated by spaces, `X` for a home half not played, `-` for an empty square), hits and errors, balls, strikes and outs, pitch speed, colours, who is batting | No clock |
| **Count board** | Balls, strikes, outs and the pitch speed | No clock |
| **Football scoreboard** | Teams, score, quarter, clock, down, distance and ball on, time-outs, colours, possession | Counts down (15:00) |
| **Soccer scoreboard** | Teams, score, half, clock, added minutes, colours | Counts up |
| **Court scoreboard** | Each player's name, games by set and points, who is serving, colours | No clock |
| **Pool scoreboard** | The event, heat, swimmers by lane (separated by commas), their times and places, the race clock | Typed in |

Right-click any of them to edit it. The football and soccer clocks start and stop like the
centre-hung board's (sneak + right-click with an empty hand, or a redstone pulse); stop the clock
before typing a new time.

## Ribbon boards, banners and the marquee

**LED Ribbon Board.** A band one block tall that goes in front of a tier's fascia, facing the floor.
**Sneak + right-click** with an empty hand steps its pattern: navy and ice blue sweep, crimson and
gold chevrons, green and white chase, white crawl. Every ribbon block keeps time with every other,
so a run plays one sweep; use the **ribbon board corner** at a bowl's chamfered corners.

**Scrolling text.** Put an **LED Ribbon Board (Text)** at the **left end** (as seen from the floor)
of a straight run. Right-click it to set the text (up to 64 characters), its colour, the band's
colour and the speed (**Still**, **Slow**, **Medium**, **Fast**). The text runs across the whole
run to the right, up to 256 blocks, stopping at a corner or a gap.

**Banners.** Championship and retired-number banners hang like the scoreboard. Right-click to set
the top line, the big line (a year or a number) and the bottom line, and the cloth and trim
colours.

**Marquee board.** An outdoor video board built to any size up to 48 x 24:

1. Fill the board's area with **Marquee Board** blocks. Placed normally they are single-sided, for
   a wall; place them **while sneaking** for a double-sided board on a **Marquee Pylon**.
2. Put the **Marquee Board Controller** in the **bottom-left** block, as the reader sees it.
3. Right-click the controller to set three lines of text (the **Event line**, **Second line** and
   **Third line**), the text and background colours, and **Show**: text and video in turn (eight
   seconds each), text only, or video only.

## Turnstiles and tickets

The **Venue Ticket** says ADMIT ONE and stacks to 16. Craft four from **paper and any dye**.

The **Stadium Turnstile** lets people through one way, from its front (the end with the green arrow)
to its back.

- **Free** (as placed): walk in from the front and the arms turn and let you through. From the back
  it's a barrier.
- **Ticketed**: locked both ways until a ticket is scanned, then open one way for one person: it
  shuts behind them, or after 3 seconds if nobody goes in. Right-click the turnstile with a Venue Ticket, or use the **Stadium Ticket
  Scanner**: a ticket scanned there opens the nearest shut ticketed turnstile within two blocks.
- **Switching modes:** sneak + right-click with an empty hand, in **creative mode** only.

A scanned ticket becomes a stub and can't be used again. A creative player's tickets aren't used up.

## Concourse and team store

- **Concession counters** come in stainless, navy, crimson and black: **sneak + right-click** with
  an empty hand steps the finish. The countertop machines (hot dog roller, popcorn, pretzel warmer,
  nacho cheese, soft serve) go on top and switch on and off with a click.
- **Concession signs** are [wayfinding panels](wayfinding.md) with presets such as HOT DOGS, BEER,
  PIZZA, SNACKS and TEAM STORE.
- **Menu boards** (3 x 2) step their menu on a sneak-click: hot dogs and grill, beer and drinks,
  pizza and snacks, sweets.
- **Team store fixtures** (jersey mannequin, hat wall, apparel table): right-click with an empty
  hand steps the team colour, sneak + right-click the trim. The jersey wall rack is numbered,
  or blank if placed while sneaking.
- **Box office window**: sneak + right-click with an empty hand steps its header (BOX OFFICE, WILL
  CALL, TICKETS, blank).

## Stadium lights

Stack **Stadium Light Pole** (a monopole) or **Stadium Light Lattice** blocks as tall as you want,
then put a **Stadium Light Head** (5 x 3, 20 floodlights) or the small head (3 x 2) on top. A head
placed by hand is lit and aims towards you.

- **Right-click** with an empty hand switches it, and so does redstone at its bottom middle block.
- A lit head really lights the ground in front of its tower: a 9 x 9 grid of light (the small head
  5 x 5), a light every 3 blocks, reaching from 4 to 28 blocks out (the small head 3 to 15). It
  lights whatever surface is first below it: the turf, a stand roof, a net.
- Several towers switched together come up over a few seconds rather than all at once.
- **Aiming.** By default the light lands straight ahead. To aim it elsewhere, set `aim` on the
  head's bottom middle block to the target, in blocks east and south of the head (up to 96 each
  way): `/blockdata x y z {aim:[13,18]}`. Turn the head to the facing nearest its aim. Two heads
  can be stacked on one tower.

## The ballpark, football and soccer

Fields are laid the same way as rinks: plain surface blocks, then **marking anchors** with
**painted** blocks round them that pick up their piece of the picture.

- **Ballpark:** the marking anchor (home plate area, base cutout, coach's box, on-deck circle), the
  arc anchor (the infield arc's centre, middle and end) and the softball anchor, each with a
  **third base twin** that draws the mirror image. A ballpark painted block looks up to 7 blocks
  each way. Then the **mound** (the rubber's block, with **mound slope** blocks round it), **home
  plate**, the **bases** (each sits where the 90 ft diamond puts its bag; sneak + right-click with
  an empty hand to switch first, second, third or centred), dugouts, nets, the
  outfield wall, distance markers (right-click to type the number) and the foul pole.
- **Football and soccer:** full-size fields with every yard line, hash mark, number and arc where
  it really falls. Each field uses 15 anchors on a grid, and a painted block looks up to 12 blocks
  for its anchor. **Sneak + right-click** an anchor with an empty hand to step its kind. The
  **end zone** block takes any team colour, and **End Zone Lettering** paints a team name across
  the end zone (right-click to type it).

!!! tip "Big fields are a big job by hand"

    A football or soccer field is over 5,000 blocks and its anchors must sit at exact spots. Lay
    one with commands (`/fill` for the surface and painted blocks, `/setblock` for the anchors)
    rather than block by block.

## Bowling

A lane is **two blocks wide** (each block is one half) and laid end to end towards the pins:

1. Lay **Bowling Approach** blocks (five is real length), then **Bowling Lane** blocks (twenty is
   real length), maple or synthetic, facing the pins. Each block works out its half from its
   neighbours.
2. The lane **marks itself** from each block's place along it: the foul line, the dots, the
   targeting arrows, the range finders, and the pin deck and pit on its last two blocks. A shorter
   lane just loses the marks it's too short for.
3. Put **Bowling Pins** in the block above the lane's second-last block (the front of the deck). **Right-click** them to roll a ball and knock them
   down; right-click again to stand them up.
4. Add a **Pinsetter** (one for each pair of lanes), a **Ball Return**, **Settees** and the
   **scorer's console**.

**Sneak + right-click** any lane block with an empty hand to raise or lower the **bumpers** on that
whole lane. **Sneak + right-click** a pinsetter to change its masking panel's graphic.

**Scoring monitors** hang over a pair of lanes. Right-click to type up to three bowlers a lane, as
`NAME: rolls` in score sheet notation, for example `ALEX: X 9/ 8- X 72`. The monitor works out every
frame and running total (a strike waits for two more balls, a spare for one). The editor also sets
the left lane's number, the screen colour and who is up on each lane.

## Courts, track and pool

These lines are drawn from the real geometry, so every curve is true. Each uses one kind of anchor:

1. Lay the surface: **Court Acrylic**, **Track Surface** or **Pool Tile**, in sixteen colours.
2. Place the anchor (**Court Acrylic Anchor**, **Track Marking Anchor** or **Pool Floor Anchor**)
   at the **centre** of the court or pool, with its far end the way you look.
   **Sneak + right-click** with an empty hand to choose the layout:

    | Anchor | Layouts |
    |---|---|
    | Court | Tennis, pickleball, tennis with pickleball, basketball, basketball half court, volleyball, sand volleyball |
    | Track | The 400 m track with its field events, long and triple jump, pole vault |
    | Pool | 25 m pool, 50 m pool, diving well |

3. Fill the area with the matching **painted** blocks. Each looks up to 12 blocks for its anchor.

One anchor covers a tennis, pickleball or volleyball court. A basketball court, a 400 m track and a
50 m pool are bigger than one anchor reaches, so they need more anchors at the right offsets; set
them with `/blockdata` (`ax` and `az`, the anchor's place in the layout).

**Court fixtures:** the tennis net (a 13-block run across the court), the pickleball net, the
volleyball net (**sneak + right-click** switches between men's and women's height), an umpire
chair, a fence with a windscreen, a divider curtain and a pole-mounted hoop.

**Track equipment:** hurdles (**sneak + right-click** steps the height), starting blocks, the
**lap counter** (right-click turns it down a lap and rings the bell at 1; sneak + right-click with an
empty hand to set the laps), the high jump and pole vault landing areas, the throwing cage and the
steeplechase barrier.

**The pool** is built round real water, its deck level with the water: a **gutter** ring at deck
level, tile walls below it, the deck round it. **Lane ropes** float in the air block over the water
(**sneak + right-click** steps the colour). Add wall targets, touch pads, **starting blocks**
(numbered 0 to 9), backstroke flags, ladders, a lifeguard chair, springboards and a dive platform,
and a **pace clock** whose hands keep the world's time. **Sneak + right-click** with an empty hand
steps a starting block's number, a wall target's or touch pad's piece, and a ladder to grab rails
alone. The pace clock goes on the wall behind it; place it **while sneaking**, or with no wall
there, to stand it on the deck.

## Golf and the skate park

**Golf** is decor; no ball is simulated.

- **Golf turf** comes in five cuts (putting green, collar, fairway, rough, tee) plus a green with
  the cup, and its mowing stripes line up across blocks whatever order you lay them in. It is
  placed as fairway, mown the way you look; **sneak + right-click** with an empty hand steps the
  cut.
- The **flagstick** goes in the block over the cup: **sneak + right-click** steps the flag (red,
  white, blue, yellow).
- **Cart path curb** and **mini-golf border**: right-click a side with an empty hand to add or
  remove the rail on that side.
- The **tee sign** takes the hole, its par and the yards from up to three tees: right-click it to
  type them.
- The driving range has mats, dividers, a ball dispenser, buckets and distance flags; mini-golf
  has carpet in sixteen colours, cups, a ramp, a windmill and a loop.

**Skate park** pieces are smooth concrete with true curves. **Sneak + right-click** a quarter pipe
to step its piece: the 1 m quarter pipe, or the 2 m one's front, back and top blocks. Ramps make a
kicker, a bank (lower and upper half) or a box top; a funbox is a bank, box tops and a bank facing
back. You can walk up every curve, but nothing rides, slides or grinds.

## Commands and settings

The module has no commands or config file of its own. Almost everything can also be set with
`/blockdata`; see the reference catalogue pages for each tab's blocks.

## Survival

Every Venues block is made at the **CSM Fabricator**, priced by what it is made of. The **Venue
Ticket** is crafted (paper and any dye makes four). See [Survival & Crafting](survival-and-crafting.md).
