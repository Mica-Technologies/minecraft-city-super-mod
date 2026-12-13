#!/usr/bin/env python3
"""Builds the window signs demo street (GitHub #423) in a flat world named "Open Signs 423".

    py -3 dev-env-utils/scripts/build_open_signs_demo.py --instance run-xxxxxx [--create]

Through the MCMCP orchestrator by instance id (mcmcp_orchestrator.py), in a dev client with the
Furniture & Novelties and Building modules. Refuses any world not named "Open Signs 423";
--create makes one (flat) first. Sets peaceful, no mob spawning, the time fixed at dusk so the
neon shows and the street can still be seen.

Four shopfronts on z 0, their insides to the north and the street to the south:

- **Diner** (x 0..8): pane windows, an outswinging storefront door. A red and blue neon on the
  glass, the hours card on the other window, a red neon standing on a counter, and the flip card
  hung on the door's glass from inside (CLOSED faces the room, OPEN the street).
- **Cafe** (x 10..18): an inswinging oak door with a lite. The chasing LED and the flip card
  hang from the ceiling in the windows, a pink and blue neon stands on a counter, a plain LED is
  on the glass, and the hours card is on the door.
- **Market** (x 20..28): full glass blocks and a storefront door. The green neon is wired to a
  lever on the floor under it (it was placed on, so the lever turns it off), the chasing LED and
  the hours card are on the glass, the flip card on the door.
- **Books** (x 30..38): a brick front. The chasing LED and a red neon are on the wall outside,
  a plain LED stands in the window, the hours card is on the glass, the flip card on the door.

Along the sidewalk (x 44..58) every sign stands once, in tab order.

Every sign and door is placed by a click, through the game's own placement path, so each picks
its mount from what was clicked exactly as a player's would: on glass, on the door's leaf (with
its tile entity), on a wall, from a ceiling, on a counter. The player is lifted to y 40 and
looks straight up while the clicks run: the Building module's click-through guard would refuse
a click whose look ray (the server builds it from where the player faces) crosses a door.
"""

import argparse
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

WORLD = "Open Signs 423"
FLOOR = 3              # the flat world's top block
ROOF = FLOOR + 5       # the shops' roof; the facade's glass runs up to just under it
BRICK = "minecraft:brick_block"
ROOF_BLOCK = "minecraft:stonebrick"
FLOORING = ("minecraft:planks", 0)
PANE = "minecraft:glass_pane"
GLASS = "minecraft:glass"
COUNTER = "csm:kitchen_base_cabinet_oak"
LAMP = "minecraft:sea_lantern"
STOREFRONT = "csm:door_storefront_bronze"   # swings out
OAK_LITE = "csm:door_wood_oak_lite"         # swings in
LEVER_FLOOR_ON = 5 + 8                      # on the floor, thrown

NEON = ["open_sign_neon_red_blue", "open_sign_neon_red", "open_sign_neon_pink_blue",
        "open_sign_neon_green"]
LED, CHASE = "open_sign_led", "open_sign_led_chase"
FLIP, HOURS = "open_closed_flip_sign", "store_hours_card"
CATALOGUE = NEON + [LED, CHASE, FLIP, HOURS]


class Build:
    def __init__(self):
        self.cells = {}   # a later write to a cell replaces the earlier one
        self.nbt = []
        self.clicks = []

    def put(self, x, y, z, block, meta=0):
        self.cells[(x, y, z)] = {"x": x, "y": y, "z": z, "block": block, "metadata": meta}

    @property
    def blocks(self):
        return list(self.cells.values())

    def fill(self, x0, y0, z0, x1, y1, z1, block, meta=0):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.put(x, y, z, block, meta)

    def click(self, item, x, y, z, face, sneak=False):
        """A click with the item on a face of a block; the sign goes in the cell it opens on."""
        if ":" not in item:
            item = "csm:" + item
        self.clicks.append({"x": x, "y": y, "z": z, "face": face, "sneak": sneak,
                            "item": {"id": item}})

    def label(self, x, z, *lines):
        """A standing sign on the sidewalk, read from the street."""
        self.put(x, FLOOR + 1, z, "minecraft:standing_sign", 0)
        text = ",".join('Text%d:"{\\"text\\":\\"%s\\"}"' % (i + 1, s)
                        for i, s in enumerate((list(lines) + ["", "", "", ""])[:4]))
        self.nbt.append({"x": x, "y": FLOOR + 1, "z": z, "nbt": "{%s}" % text})


def shell(b, x0, front):
    """A shop nine wide and six deep: side and back walls, a roof with lamps in it, a plank
    floor, and a facade on z 0 whose bulkhead, glass and transom are 'front' (a block id, or
    BRICK for a solid front). The door's cells (x0 + 4, the two above the floor) stay clear."""
    x1 = x0 + 8
    b.fill(x0 + 1, FLOOR, -5, x1 - 1, FLOOR, -1, *FLOORING)
    b.fill(x0, FLOOR + 1, -6, x0, ROOF - 1, 0, BRICK)
    b.fill(x1, FLOOR + 1, -6, x1, ROOF - 1, 0, BRICK)
    b.fill(x0, FLOOR + 1, -6, x1, ROOF - 1, -6, BRICK)
    b.fill(x0, ROOF, -6, x1, ROOF, 0, ROOF_BLOCK)
    for x in (x0 + 2, x0 + 6):
        b.put(x, ROOF, -4, LAMP)
    door = x0 + 4
    for x in range(x0 + 1, x1):
        b.put(x, FLOOR + 1, 0, BRICK if x != door else "minecraft:air")
        for y in range(FLOOR + 2, ROOF):
            if x == door and y == FLOOR + 2:
                continue
            b.put(x, y, 0, front)


def street(b):
    b.fill(-4, FLOOR, 1, 62, FLOOR, 3, "minecraft:stone", 0)            # sidewalk
    b.fill(-4, FLOOR, 4, 62, FLOOR, 10, "minecraft:concrete", 15)       # road
    b.fill(-4, FLOOR, 7, 62, FLOOR, 7, "minecraft:concrete", 4)         # centre line


def diner(b, x0=0):
    shell(b, x0, PANE)
    b.click(STOREFRONT, x0 + 4, FLOOR, 0, "up")
    b.click(NEON[0], x0 + 2, FLOOR + 3, 0, "north")
    b.click(HOURS, x0 + 6, FLOOR + 2, 0, "north")
    b.put(x0 + 7, FLOOR + 1, -1, COUNTER, 2)
    b.click(NEON[1], x0 + 7, FLOOR + 1, -1, "up", sneak=True)
    b.click(FLIP, x0 + 4, FLOOR + 2, 0, "north")


def cafe(b, x0=10):
    shell(b, x0, PANE)
    b.click(OAK_LITE, x0 + 4, FLOOR, 0, "up")
    b.click(CHASE, x0 + 2, ROOF, -1, "down")
    b.put(x0 + 2, FLOOR + 1, -1, COUNTER, 2)
    b.click(NEON[2], x0 + 2, FLOOR + 1, -1, "up", sneak=True)
    b.click(FLIP, x0 + 6, ROOF, -1, "down")
    b.click(LED, x0 + 7, FLOOR + 2, 0, "north")
    b.click(HOURS, x0 + 4, FLOOR + 2, 0, "north")


def market(b, x0=20):
    shell(b, x0, GLASS)
    b.click(STOREFRONT, x0 + 4, FLOOR, 0, "up")
    b.click(NEON[3], x0 + 2, FLOOR + 2, 0, "north")
    b.click(CHASE, x0 + 6, FLOOR + 3, 0, "north")
    b.click(HOURS, x0 + 7, FLOOR + 2, 0, "north")
    b.click(FLIP, x0 + 4, FLOOR + 2, 0, "north")
    # placed last, thrown: its neighbour update powers the green neon above it
    return (x0 + 2, FLOOR + 1, -1)


def books(b, x0=30):
    shell(b, x0, BRICK)
    for x in (x0 + 6, x0 + 7):
        for y in (FLOOR + 2, FLOOR + 3):
            b.put(x, y, 0, PANE)
    b.click(OAK_LITE, x0 + 4, FLOOR, 0, "up")
    b.click(CHASE, x0 + 2, FLOOR + 3, 0, "south")
    b.click(NEON[1], x0 + 4, FLOOR + 4, 0, "south")
    b.put(x0 + 6, FLOOR + 1, -1, COUNTER, 2)
    b.click(LED, x0 + 6, FLOOR + 1, -1, "up", sneak=True)
    b.click(HOURS, x0 + 7, FLOOR + 2, 0, "north")
    b.click(FLIP, x0 + 4, FLOOR + 2, 0, "north")


def catalogue(b, x0=44):
    for i, name in enumerate(CATALOGUE):
        b.click(name, x0 + 2 * i, FLOOR, 2, "up")


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--instance", required=True)
    ap.add_argument("--create", action="store_true")
    a = ap.parse_args()
    client, server = a.instance + ".client", a.instance + ".server"
    o = Orchestrator()
    if a.create:
        o.call("client_world_create", instance=client, name=WORLD, worldType="flat",
               generateStructures=False)
        o.call("client_wait", instance=client, waitFor="worldLoaded", ticks=1200)
    motd = o.call("server_world_info", instance=server).get("motd", "")
    if not motd.endswith(" - " + WORLD):
        sys.exit("refusing: the loaded world is %r, not %r" % (motd, WORLD))
    # a new world has not generated these chunks yet, and a write never generates terrain
    o.call("server_pregen_chunks", instance=server, x=-8, z=-12, toX=66, toZ=14,
           chunksPerTick=4)
    player = o.call("server_list_players", instance=server)["players"][0]["name"]
    for cmd in ("/difficulty peaceful", "/gamerule doMobSpawning false",
                "/gamerule doDaylightCycle false", "/time set 12800",
                "/kill @e[type=!player]"):
        o.call("server_run_command", instance=server, command=cmd)
    time.sleep(2)

    b = Build()
    street(b)
    diner(b)
    cafe(b)
    lever = market(b)
    books(b)
    catalogue(b)
    b.label(7, 2, "Diner", "click a sign:", "on / off")
    b.label(17, 2, "Cafe", "open the door:", "the card swings", "with it")
    b.label(27, 2, "Market", "the lever inside", "runs the neon")
    b.label(37, 2, "Books", "on the wall", "and in the window")

    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:air", x=-4,
           y=FLOOR + 1, z=-8, toX=62, toY=FLOOR + 12, toZ=10, load=True)
    r = o.call("server_set_blocks", instance=server, mode="list", blocks=b.blocks,
               pairTwoPart=False, load=True)
    done = r.get("written", 0) + r.get("unchanged", 0)
    print("placed %d of %d blocks" % (done, len(b.blocks)))
    if done < len(b.blocks):
        sys.exit("refusing to click signs onto an unfinished street: %s" % r)
    o.call("server_set_blocks", instance=server, mode="list", blocks=b.nbt, pairTwoPart=False,
           load=True)

    # Clicks from a perch, looking straight up and facing north: doors then face north (their
    # inside the shop) and stands face south (read from the street).
    o.call("server_set_blocks", instance=server, mode="list", pairTwoPart=False, load=True,
           blocks=[{"x": 20, "y": 39, "z": 5, "block": "minecraft:barrier", "metadata": 0}])
    o.call("server_run_command", instance=server,
           command="/tp %s 20.5 40 5.5 180 -90" % player)
    time.sleep(1)
    r = o.call("server_use_item_on_blocks", instance=server, player=player, uses=b.clicks,
               load=True)
    bad = [u for u in r.get("uses", []) if not u.get("placed")]
    print("clicks: %d placed of %d" % (len(b.clicks) - len(bad), len(b.clicks)))
    for u in bad:
        print("  not placed: %s at %d %d %d (%s)" % (u.get("item", ""), u["x"], u["y"], u["z"],
                                                     u.get("result")))
    x, y, z = lever
    o.call("server_set_blocks", instance=server, mode="list", pairTwoPart=False, load=True,
           blocks=[{"x": x, "y": y, "z": z, "block": "minecraft:lever",
                    "metadata": LEVER_FLOOR_ON}])
    o.call("server_set_blocks", instance=server, mode="list", pairTwoPart=False, load=True,
           blocks=[{"x": 20, "y": 39, "z": 5, "block": "minecraft:air", "metadata": 0}])
    o.call("server_run_command", instance=server,
           command="/tp %s 19.5 %d 9.5 180 5" % (player, FLOOR + 1))
    o.close()
    return 0 if not bad else 1


if __name__ == "__main__":
    sys.exit(main())
