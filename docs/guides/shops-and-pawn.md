# Shops & Pawn Shop

Working shops that sell a real item a player stocks them with and can buy it back, and a pawn shop
that buys almost anything at the server's price. Both are in the **Market & Store** tab of the
**CSM: Furniture & Novelties** module.

Prices are in **money** when the optional **SUM** economy mod is installed and lets CSM use it,
and in **emeralds** otherwise. CSM never needs SUM. For the rest of the store (gondolas, coolers,
checkouts, sale tags, OPEN signs), see [Furniture](furniture.md#the-store).

## The shop blocks

| Block | Looks like |
|---|---|
| **Shop Gondola Shelf** | A gondola shelf, shelves bare until stocked. Joins and stacks with ordinary gondolas and end caps, so a shop can be one bay in a run of shelving |
| **Shop End Cap Display** | An end cap |
| **Shop Wall Shelf** | Store shelving against a wall |
| **Shop Display Case** | A glass counter case |
| **Shop Cooler** | A reach-in cooler, two blocks tall |
| **Vending Machine (Shop)** | A vending machine, two blocks tall |

Each shop sells **one item**. Its stock shows on its shelves, a place filled for every quarter
stack held, with a price card in front.

## Setting up a shop

**Place it and it's yours.** (A shop placed by a command belongs to the first player who clicks
it.) **Right-click** your own shop to open its setup screen:

1. Put one of the item you want to sell in the **For sale** slot. That one is never sold; it says
   what the shop sells. Only stacks that match it exactly (same item, metadata and NBT) count as
   stock.
2. Fill the chest rows with **stock**.
3. Set **Sell** to how many make one sale (1 to 64) **×** the price for them.
4. Set **Buy** to how many the shop buys back at a time **×** what it pays. Leave the price at 0 and
   the shop buys nothing.
5. Press **Apply**.

The screen also shows:

- **Till**: what customers have paid and you haven't collected. **Withdraw** collects it. To let
  the shop pay for buy-backs, put money in with the field and **+**.
- **Decorative: ON/OFF**: the shop shows its item and price but trades nothing.
- **Unlimited: ON/OFF** and **Server: ON/OFF**, shown only to players allowed to use them (see
  [Server shops and permissions](#server-shops-and-permissions)).

**Sneak + right-click** your own shop with an empty hand to see it as a customer does.

**Hoppers** can feed matching items into a shop's stock, but never take anything out. On the
cooler and the vending machine, feed the lower block, from the side or below.

## Buying and selling

**Right-click** someone else's shop to open its counter. It shows the item, **Sells *n* for
*price***, **Buys *n* for *price*** (if it buys), how many are in stock and how much you have.
Press **Buy** or **Sell**.

- A sale goes through only if the whole lot fits in your inventory; if it doesn't, you get "No
  room in your inventory" and pay nothing.
- With emeralds, the price is taken from the emeralds you carry loose.
- If the price or the item changed after you opened the counter, the trade is refused; look again
  and press the button once more.
- You can't trade with your own shop.
- Creative players pay like anyone else.

## Server shops and permissions

A **server shop** has no owner: what it takes is destroyed and what it pays out is made. It opens
the counter for everyone; its managers **sneak + right-click** with an empty hand to set it up.

| Permission (operators, level 2) | Lets a player |
|---|---|
| `csm.shop.admin` | Open the setup of, and break, anyone's shop |
| `csm.shop.server` | Make a shop a server shop, and set up or break one |
| `csm.shop.infinite` | Turn on unlimited stock |

A permissions mod can grant or refuse each of these. An admin manages anyone's shop the same way,
with a sneak + right-click, but only the owner can ever collect a till.

**Breaking a shop:** only someone who may manage it can break it; anyone else makes no progress.
An owner who breaks a shop with money in its till collects it automatically; an admin has to wait
until the owner has collected it. A shop with anything in its till can't be made a server shop.
Shops resist explosions, and the Wither can't destroy them.

**Copying a shop** in creative (Ctrl + pick block) gives you a shop of your own with no stock and an
empty till. Only an operator's copy keeps the item, prices and switches.

## The pawn shop

| Block | What it does |
|---|---|
| **Pawn Shop Counter** | A screen with nine offer slots: put items in for a quote, then press **Pawn** |
| **Pawn Drop-Off Bin** | Right-click it holding an item to pawn the whole stack at once, no screen |
| **Pawn Price Check Kiosk** | Right-click it holding an item to see what a pawn shop pays for it, and for one. Buys nothing |
| **PAWN Neon Sign**, **Jewellery Case**, **Guitar Wall**, **WE BUY GOLD Sign** | Decoration |

**Pawn counters and bins are the server's.** Only staff with the `csm.pawn.admin` permission
(operators, level 2) can place or break one, since they pay out of nothing. Anyone can place the
price check kiosk.

### Pawning

At the counter, put items in the offer slots. Each slot shows its quote (hover to read it) or why
it's refused, tinted red, and the screen shows the total. **Pawn** takes every item it can and pays
you. Anything left in the slots goes back to you when you close the screen.

A pawn shop pays **half an item's value** (by default):

- An item is worth what its **cheapest recipe** costs, worked out from crafting, smelting and
  Fabricator recipes and a list of raw material values. So no item pays more than another way to
  make it, and crafting something to pawn it makes no profit.
- Worn tools pay less, by how much durability is left. Enchantments add value per level.
- Refused: anything on the server's blocked list (bedrock, command blocks, spawn eggs and so on),
  a container that still holds items (a filled shulker box), and anything worth nothing.
- Players in creative mode can't pawn, unless the server allows it.

**Paid in emeralds,** a pawn shop keeps the part of a payout that doesn't make a whole emerald and
pays it once it adds up, so selling cheap things still earns something.

A server can cap how much one player is paid in a day. Past the cap, whole stacks that would go
over it stay with you.

### The drop-off bin and hoppers

- **Sneak + right-click** an unclaimed bin with an empty hand to **claim** it. From then on,
  anything a hopper feeds it is pawned and paid to you, even while you're offline (you're paid when
  you next log in or open a pawn counter). Sneak-click your own bin again to release it.
- Items the bin refuses stay in the hopper.
- A server can turn hopper feeding off.

### Resale

Staff can switch a counter's **Resale: on**. It then keeps what it buys, and a **Buy back** button
lets anyone buy those items: click to buy one, shift-click to buy the stack. The resale price is
the item's value × 1.5 (by default), always above what pawning pays, so buying back and pawning
again never makes money.

## /csmpawn

Operator command (level 2). `<item>` is an item id such as `minecraft:diamond`, or `hand` for the
item you hold (the default).

| Command | What it does |
|---|---|
| `/csmpawn value [hand\|<item>]` | What an item is worth, how that was found, and what one and a stack pay |
| `/csmpawn explain [hand\|<item>]` | The cheapest recipe chain behind the value, a step a line |
| `/csmpawn set <hand\|item> <value\|clear>` | Fixes an item's value, or clears the override |
| `/csmpawn block <hand\|item>` | Stops pawn shops taking an item, or lets them again |
| `/csmpawn reload` | Reads `pawn_values.json` again and works every value out again |
| `/csmpawn dump` | Writes every item's value to `csm_pawn_values.csv` in the server folder |
| `/csmpawn sell` | Pawns the stack you hold, as a pawn shop would, to try the payout |
| `/csmpawn ledger [player]` | A player's emerald remainder, today's payouts and what they are owed |

### pawn_values.json

`config/csm/pawn_values.json` is written the first time a server starts and is the server's own
from then on: a later CSM version never rewrites it. It has three parts:

- `raw`: what the things no recipe makes are worth (logs, ores, mob drops, crops and so on);
- `overrides`: a fixed value for any item, over what its recipes make it;
- `blocked`: items a pawn shop never takes.

Keys are `modid:item` (every subtype) or `modid:item@meta`. Values are in money. Values don't look
at NBT, so every brewed potion is worth the same unless you set otherwise; a water bottle, or any
potion with no effect, is worth its glass bottle. After editing the file, run
`/csmpawn reload`. `set` and `block` rewrite the file for you, dropping any comments you added.

## SUM money or emeralds

Shops and the pawn shop use **SUM** money when SUM is installed and its
`economy_integration.allowedMods` lets CSM in. Add this line there:

```
csm_furnishings=wallet_read,wallet_write
```

Then run `/sum econ api reload`: CSM notices within half a minute, without a restart. Without SUM,
or without that line, everything is priced in emeralds.

Prices are kept per currency, so a server that adds or removes SUM later finds every shop priced
as its owner left it. Without SUM, the pawn shop pays at `moneyPerEmerald` (10 money's worth an
emerald by default).

## Settings

Both sets of settings are in `config/csm.cfg`:

- **`shops`**: `decorativeOnly`, the highest price in money or emeralds, and how far away a shop's
  goods and price card are drawn. See [Configuration](../getting-started/configuration.md#shops).
- **`pawn`**: whether pawn shops buy at all, the payout share, the resale markup, the value of an
  item with no recipe, the emerald rate, enchantment value, the daily cap, creative players and
  hopper feeding. See [Configuration](../getting-started/configuration.md#pawn).

## Survival

The shop and pawn blocks are made at the **CSM Fabricator**, like the rest of the Market & Store
tab; placing a pawn counter or bin still needs the `csm.pawn.admin` permission. See
[Survival & Crafting](survival-and-crafting.md).
