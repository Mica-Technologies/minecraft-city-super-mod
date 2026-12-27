# Shops (Market & Store)

The Market & Store tab's working shops: shelving, a wall shelf, a display case, a cooler and a
vending machine that sell the real item a player puts in them, and can buy it back. They use the
optional SUM economy's money when SUM is installed and allows it, and emeralds otherwise. CSM
never depends on SUM.

Code: `modules/furnishings/.../furniture/market/shop/`. Models: `gen_furniture_market.py`.
The economy bridge is Core's: `src/main/.../codeutils/economy/`.

The pawn shop, which buys any item at the server's price rather than selling a stocked one, is
`PAWN_SHOP_SYSTEM.md`.

## The blocks

| Registry | Class | Base it looks like |
|---|---|---|
| `shop_gondola_shelf` | `BlockShopGondola` | the gondola, shelves bare |
| `shop_end_cap` | `BlockShopGondola` (deeper box) | the end cap |
| `shop_wall_shelf` | `BlockShopWallShelf` | new: store shelving on a wall |
| `shop_display_case` | `BlockShopDisplayCase` | a glass counter case |
| `shop_cooler` | `BlockShopCooler` | the reach-in cooler (2 tall) |
| `shop_vending_machine` | `BlockShopVendingMachine` | new: vending machine (2 tall) |

They are new registry names beside the decorative pieces, never a mode of them. A shop is a tile
entity with 27 slots and state in every block; the decorative pieces have none. Giving every
gondola already placed in every world a tile entity would have cost memory for nothing, and would
have taken the empty-hand click that hangs sale tags.

A shop gondola joins and stacks with every gondola and end cap, so a shop is one more bay in a run
of ordinary shelving. `BlockGondola.continues` and `BlockShopGondola.continues` each accept the
other. The shop gondola and the shop wall shelf share `AbstractBlockShopShelving`, and
the gondola adds the bookcase's `UP`/`DOWN` to it. It does not extend `BlockGondola`, because
`BlockGondola`'s constructor sets `TAGS` on the default state, and a subclass that leaves `TAGS`
out of its state container crashes there.

## What a shop is (`TileEntityShop`)

- **Template:** one real stack in its own slot. It is the item for sale, it is never sold, and it
  drops when the shop is broken. Stock counts only stacks matching it exactly (item, metadata and
  NBT).
- **Stock:** 27 slots (`TileEntityShop extends TileEntityDisplayCase`, so the coolers' redstone
  light memory and the storage drops and comparator come with it).
- **Sale:** an amount (1 to 64) and a price.
- **Buy-back:** an amount and a price. Zero means the shop doesn't buy.
- **Till:** what a player shop has taken and not yet collected.
- **Owner:** UUID and name.
- **Switches:**
  - **Server shop:** no owner. What it's paid is destroyed, and what it pays out is made. This
    matches SUM's own server shop.
  - **Unlimited stock.**
  - **Decorative:** it shows its item and price but trades nothing.

Prices and tills are kept **per currency**, money (a double, in cents) and emeralds (whole) side
by side. The one in force is used. A server that adds or drops SUM finds every price as the owner
left it, never reinterpreted.

## Trading (`ShopTrade`)

Each trade checks everything it can before anything moves, then moves the payment, then moves the
goods. If the goods can't move after all, the payment goes back.

**The terms shown are the terms charged.** The shop's sync carries its offer (`TradeOffer`: the
item, the currency, the amounts and prices, as one short text). The counter screen sends the offer
it is showing with each Buy or Sell, and the server refuses the trade, with "The price or the item
has changed", unless the shop would still write the same one. Without it, an owner who changed the
price or the item just before a click would have the customer charged what they never saw.

**Buy** (the customer buys a sale's worth):
1. Is the shop decorative or not set up?
2. Is the buyer its owner?
3. Is there enough stock?
4. Does the whole sale fit in the buyer's main inventory (`InventoryRoom.fits`)? If not, say
   "No room in your inventory" and stop: nothing is charged. A sale to a full inventory used to
   charge and leave the goods on the ground at the buyer's feet, where a full inventory cannot
   pick them up and they despawn in five minutes (#443).
5. Take the payment.
6. Take the stock (refund if short).
7. Add to the till (player shop only).
8. Give the items. They fit, by step 4; `giveItemToPlayer` still drops anything that somehow
   does not, so nothing is destroyed.

**Sell** (the customer sells a buy-back's worth):
1. Does the shop buy, and does the customer hold the items?
2. Does the stock have room? (Unlimited stock needs no room; the items are destroyed.)
3. Can the till pay? (A server shop makes the money.)
4. Take the items.
5. Pay the customer (give the items back if the payment is refused).
6. Draw from the till.
7. Stock the items.

Only the owner collects the till, in person (**Withdraw**): an admin can manage anyone's shop but
never takes its takings. Anyone who manages a shop can top the till up for buy-backs (**+**).

SUM only pays and charges players who are online. So nothing is ever paid to an absent owner: the
till waits for them. Money can't drop as an item, so:
- An owner breaking a shop that has money in its till collects it automatically.
- Anyone else (an admin) can't break it until the till is collected.
- A shop with anything in its till can't be made a server shop, so an op flipping the switch
  never ends up holding the owner's takings.

Creative players pay like anyone else.

## Who may do what (`ShopPermissions`, `ShopBlocks`)

| Node (op level 2) | Allows |
|---|---|
| `csm.shop.admin` | open the setup of, and break, anyone's shop |
| `csm.shop.server` | make a shop a server shop, and set up or break one |
| `csm.shop.infinite` | turn on unlimited stock |

A permissions mod can grant or refuse each node, since they go through vanilla's
`canUseCommand(level, node)`.

**Clicks:**
- An owner's click opens the setup screen. An owner's sneak-click shows the counter as a customer
  would see it.
- Everyone else's click opens the counter.
- A server shop opens the counter for everyone. Its managers sneak-click with an empty hand to set
  it up, as with SUM's server shop. An admin reaches anyone's setup the same way.
- A shop with no owner (one placed by a command) belongs to the first player who clicks it.

**Breaking:**
- Only those who may manage a shop can break it. Others get no break progress.
- Shops have a blast resistance of 2000, and the Wither and the dragon, which ignore blast
  resistance, can't destroy them (`canEntityDestroy`).
- The two-block shops run their checks in `onBlockHarvested` too, because vanilla calls it before
  `removedByPlayer`, and the tall base class clears the other half there. Without that, a refused
  creative break of the upper half still dropped the shop's contents.

**Copies:** a shop item copied with its contents (creative Ctrl + pick block) places an empty shop
of the placer's own. Stock, till and owner never come along (`TileEntityShop.resetPlaced`); the
item, prices and switches do only when an operator places it (`onlyOpsCanSetNbt`), and the server
and unlimited switches only if that operator may use them.

**Hoppers:** they can put matching items into stock, but never take anything out. A two-block
shop (the cooler, the vending machine) holds its shop in the lower half, so a hopper feeds it
from beside or below that half; one over the top feeds nothing. Stock is
reached only through the setup screen; the plain storage screen (GUI 35) refuses a shop's tile
entity.

## Screens and packets

- **Setup (GUI 47):** `ContainerShopSetup` + `GuiShopSetup`, a three-row chest of stock with a
  panel beside it. The panel holds the template slot, the sale and buy-back fields, the till with
  Withdraw and +, and the switches. Unlimited and Server are shown only to those allowed. The
  container re-checks that the player may manage the shop every tick.
- **Counter (GUI 48):** `ContainerShopCounter` + `GuiShopCounter`. It shows the item, what a sale
  is and what a buy-back pays, the stock and the customer's balance, with Buy and Sell buttons. A
  manager also gets a Set up button. The container has no slots. It exists because FML opens a
  screen from the server only when there's a server-side container; a bare `GuiScreen` opened that
  way would also take the player's inventory window id.
- **`ShopActionPacket`** (client to server): every button. The server checks reach and the
  player's rights (a setting also needs `CsmPacketUtils.mayEdit`, so not in adventure mode or
  spawn protection), and the shop clamps every number.
- **`ShopStatusPacket`** (server to one client): the player's balance (money or emeralds held),
  the exact stock, the till, and which switches they may use. It's sent as a screen opens and
  after every trade. The shop's own sync never carries the stock or the till.

## The goods on the shelves (`TileEntityShopRenderer`)

CSM's first in-world item renderer. Each block's `ShopDisplay` holds rows of places on its
shelves (`{x0, x1, y, z0, z1, size, count}`, in sixteenths, model space facing north) and the
price card's point. The numbers are printed into the tab line by the generator, from the same
variables it draws the shelves with, so an item stands on a shelf rather than near one. Each place
is a box: its share of `x0..x1`, `z0..z1` deep (the shelf from its front edge to its back, clear
of the glass) and `size` tall.

- **How many places are filled:** one for every quarter stack held. Every place is filled when
  the stock is unlimited or the shop is decorative.
- **How items are drawn:** with the `FIXED` transform, as an item frame draws them, each fitted
  inside its place's box: one scale on every axis, the largest that keeps the item 0.15 px clear
  of the box's sides, stood 0.1 px above the shelf and centred across and front to back. The fit
  is by the box the item's own model fills under `FIXED` (`TileEntityShopRenderer.measure`, from
  its quads; a built-in renderer such as a chest is taken as its block), measured once per change
  of template and kept with the model on the tile entity.
  - Why measure: `FIXED` draws a flat item a whole block tall, a block half a block, and a model
    with display transforms of its own at any size. Scaling every item as if it were a block drew
    flat items twice the size of their place, so neighbours overlapped one another, the shelves
    and the cooler's glass, and the overlapping copies fought (issue #282).
  - The gap matters as much as the fit: two items touching at one plane fight too.
- **Cost:** the item's model is looked up once per change of template and kept on the tile
  entity. A plain item's whole shelf is then compiled into one display list (`CsmDisplayListCache`
  "shop goods"), keyed by the shop's goods revision (a number that changes when a sync brings a
  different template) and how many places are filled, and replayed every
  frame. The atlas and item lighting are set outside the list, under the rules in
  `TRAFFIC_SIGNAL_SYSTEM.md` ("Display lists: one texture, no cached state").
- **Enchanted items** (anything with a glint: enchanted books and tools, potions) are two lists
  in the same cache entry: the shelf's models, and the shelf's glint geometry (the same quads in
  the glint's colour, `-8372020`). The glint's state is `RenderItem.renderEffect`'s, set around the
  lists every frame: depth func EQUAL with the depth mask off, lighting off, blend SRC_COLOR/ONE,
  the glint texture, and the glint list replayed twice, each under one of vanilla's two scrolling
  texture matrices (scale 8, a 3,000 ms and a 4,873 ms scroll on `Minecraft.getSystemTime`, turned
  -50 and 10 degrees). The matrix mode is back on the model view before each call, since the list's
  own placing applies to whichever matrix is current. All the shelf's bases are drawn before its
  glints, not item by item; with the EQUAL depth test each glint still lands only on its own
  item's surface. A model whose quads switch lighting or shading as they draw (Forge's emissive
  items), with a glint or without, is drawn vanilla's way, every frame.
- **What can't be cached:** a built-in renderer (a chest, a banner, a shield, a skull, another
  mod's item renderer) is drawn item by item, once a place: it binds its own textures (a banner's
  pattern texture is made on demand, a skull's skin arrives from the network), sets cached GL
  state, and may compile its own model lists on first use, none of which a list can hold. Its cost
  is the same as vanilla item frames holding it.
- **Measured** (dev client, 64 full shop gondolas, 512 items in view, render work per frame):

  | Setup | Render work |
  |---|---|
  | Items off | 0.97 ms |
  | Every item drawn each frame (before the cache) | 4.56 ms |
  | Cached shelves | 1.78 ms, about 13 µs a shop |

  - Each price card in range costs about 37 µs (glyphs are drawn every frame).
  - Each shop of chests costs 25-63 µs (2026-10-28). A shop of enchanted items cost 76-190 µs
    drawn item by item with two glint passes each, against 6-14 for plain items; from lists it is
    expected at 10-20.
- **Distances:** items draw within `shops.itemRenderDistance` (default 32 blocks), never past
  the performance mode's cap (`CsmPerformance.capRenderDistanceSq`: 96 blocks on MEDIUM, 64 on
  LOW, none on HIGH), and the price card within `shops.priceLabelDistance` (8).
- **Syncing:** the shop syncs only when the stock changes how full the shelf looks, or whether a
  sale can be made. A trade moves stock quietly and syncs once. A sync never rebuilds the chunk
  (`getBakedModelKey` is constant), since no baked model reads the shop.

## SUM, optionally (`CsmSumEconomy`)

Core's `codeutils/economy/CsmSumEconomy` is the one place CSM reaches SUM, and it does so by
reflection only. Each module makes its own instance under its own integration id:
- parking meters: `csm_roads` (`ParkingPaymentSum`);
- shops: `csm_furnishings` (`ShopEconomy.SUM`).

Each module acquires its handle in `FMLServerStartedEvent` and releases it in
`FMLServerStoppingEvent`. It must be server *started*: SUM attaches its economy in its own
starting handler and loads after CSM.

A server operator allows each id in SUM's `economy_integration.allowedMods`, for example:

```
csm_furnishings=wallet_read,wallet_write
```

Reading a balance (the counter screen) needs `wallet_read`. Without it, or without SUM, shops
take emeralds (`CsmEmeralds`), and one log line says why.

While SUM refuses, the bridge asks again at most every 30 seconds, whenever a shop or meter checks
which currency is in force. So an operator who allows the integration and runs
`/sum econ api reload` sees it take effect within half a minute, with no restart.

## Config (`shops` category)

| Key | Default | Side | What it does |
|---|---|---|---|
| `decorativeOnly` | false | server | every shop shows its item and trades nothing; sent to clients in each shop's sync |
| `maxMoneyPrice` | 1,000,000 | server | the most money a trade may ask or pay |
| `maxEmeraldPrice` | 576 | server | the most emeralds; a buyer must carry them loose |
| `itemRenderDistance` | 32 | client | how far away the goods are drawn |
| `priceLabelDistance` | 8 | client | how far away the price card is drawn |

## Window signs: OPEN, CLOSED and store hours (#423)

Shop window signs for any shop, working or decorative: four neon OPEN signs (red and blue, red,
pink and blue, green), an LED OPEN sign and the same with a chasing border, a flip card that reads
OPEN one side and CLOSED the other, and a store hours card. Code:
`modules/furnishings/.../furniture/market/opensign/`; assets: `gen_shop_open_signs.py`, which
also checks the tab lines (they carry the boxes).

**Mounts are block ids.** The metadata is full (facing, lit or flipped, and the last redstone
signal), so each mount is its own id: the base id stands (the item, on the Signs & Tags row) and
`_glass`, `_wall`, `_hang` and, for the two cards, `_door` are in `CsmTabFurnishingsHidden`. The
item places whichever the clicked face asks for (`BlockShopSign.getStateForPlacement`):

| Clicked | Mount | Facing (front) |
|---|---|---|
| a top | stands (`REST` sits it on a counter, as the other counter pieces) | toward the player |
| an underside | hangs on chains or strings | toward the player |
| the side of glass (material glass, a pane, or an `ICsmCentredThinWall`) | `_glass`, against it; reaches 7 px across to a pane's centre plane (`PANE`, read, never stored) | into the glass, so it reads from outside |
| the side of a glazed swinging door (a card only) | `_door` | into the leaf |
| the side of anything else | `_wall` | out from the wall |

Every mount drops, and picks as, the standing sign. A sign whose support goes (the block below,
above or behind, or its door) drops.

**Switching.** A neon or LED sign is lit or dark (`LIT`); a click switches it, and a redstone
signal *changing* switches it to match (powered is lit), so a switch or a daylight sensor runs it
and a click overrides it until the signal next changes. `POWERED` keeps the last signal so only a
change acts; the state mapper leaves it out of the model, so it costs no baked variant. A flip
card turns the same way (`CLOSED`; powered shows OPEN). Lit signs give light 10 (neon) and 8 (LED),
and each lit face has an `_e` emissive companion (the tubes or LEDs alone); the chasing LED's face
and its `_e` are both four frames tall with the same `.mcmeta`. OptiFine draws the companions
itself. Without OptiFine, Core's `CsmEmissiveOverlay` does: the six lit faces are listed in
`assets/csm/emissive/csm_furnishings.txt`, and a quad drawn in the world with one of them gets a
full-bright copy with the companion's texture in the chunk mesh, with no tile entity and nothing
per frame (`PERFORMANCE_AND_SECURITY.md` § Emissive companions without OptiFine). An unlit sign
shows its `_off` face, which has no companion, so it goes dark with the switch.

**On a door.** A card clicked onto a glazed swinging door (Building's storefront, half-glass,
lite and fire doors; not the sliders or custom doors) becomes `_door`: a block in the cell in
front of the door on the side it was hung from, which draws nothing itself. Its tile entity
(`TileEntityShopDoorCard`, no data) exists only for `TileEntityShopDoorCardRenderer`, which asks
the door for its leaf's pose through Core's `ICsmDoorLeaf` and draws the card's `_glass` model
on the leaf's face: the door's facing, its centring between panes and its swing, part way
through a swing too. Its box is the card's, carried through the same pose, so a click on the card
from its side flips it (the ray meets the card's cell first) while a click anywhere else on the
door opens the door. The door lets a click with a card in hand through to the item
(`ICsmDoorCard`), so no sneaking is needed to hang one. Neither module names the other's classes:
without Building a card against a door is just a card against whatever is there.

The card's cell must be free (air) in front of the door. A card on the inside of a door that
swings in is drawn in the door's own cell while the door is shut, which is why the box, not the
cell, decides what a click hits.

## Testing

- **Emerald mode** needs nothing extra.
- **Money mode:**
  1. Copy SUM's `build/libs/*-dev.jar` into `run/mods` (MixinBooter is already there).
  2. Launch once to write `run/config/sum.cfg`.
  3. Add `csm_furnishings=wallet_read,wallet_write` to `allowedMods`, then relaunch.
  4. Give money with `/sum econ add <amount> <player>`.
  5. Remove the jar and `run/config/sum*` afterwards.
- **Non-op:** set `allowCommands` to 0 in the world's `level.dat`.
