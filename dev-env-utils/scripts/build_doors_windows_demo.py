#!/usr/bin/env python3
"""Builds the style doors and windows demo (GitHub #429) in a flat world named
"Doors and Windows 429".

    py -3 dev-env-utils/scripts/build_doors_windows_demo.py --instance run-xxxxxx [--create]

Through the MCMCP orchestrator by instance id (mcmcp_orchestrator.py), in a dev client with the
Building module. Refuses any world not named "Doors and Windows 429"; --create makes one (flat)
first. Sets peaceful, no mob spawning, fixed time.

- **The door gallery** (x 0..75, the walls on z 0, the street to the south): four brick walls of
  four style rows each, every wood style door in every finish (finishes west to east in
  creative order: oak, spruce, birch, jungle, acacia, dark oak, white, black), shut, hinged
  left; and a fifth wall with the four metal doors, each shut and open.
- **The showcase** (x 0..60, the wall on z 16): a barn door pair (double doors, hinges at the
  outer jambs), the same pair open; a Dutch door shut, one with its top open (upper meta 12),
  one fully open, a Dutch pair with their tops open; a horse stall door with its top open; a
  saloon pair; a glass door pair open; a shoji pair; and the jail door in a cell front.
- **The windows** (x 0..80, the wall on z 32): for every timber finish (oak, spruce, birch,
  jungle, acacia, dark oak, white, black) a casement pair window, a divided window, a shuttered
  window shut and one open, and an arched fanlight on a divided window; then a run of four
  divided windows two tall (one window, mullions between) and a run of shuttered ones.
  The new spruce, birch, jungle and acacia finishes' plain and canted windows stand in a row
  of their own.

It places blocks, then writes each window's NBT as hand placement and clicks would leave it,
checks every new door and window block was placed, and leaves the player in the door gallery's
street. Doors: lower half `facing | open << 2`, upper `8 | hinge right | reversed << 2` (a Dutch
door's bit 4 is "the top is open"; DOORS.md "Placing by command"); facing north (2) puts the
inside to the north, the street side to the south.
"""

import argparse
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

import gen_glazing_windows  # noqa: E402
import gen_wood_doors  # noqa: E402

WORLD = "Doors and Windows 429"
FLOOR = 3            # the flat world's top block
BRICK = "brick_brown"
FACE_N = 2           # a door's facing: the inside to the north
HINGE_L, HINGE_R = 0, 1
TOP_OPEN = 4         # a Dutch door's upper-half bit 4

# Glazing windows: metadata facing | depth << 2 (facing the outside: S 0); NBT pt / op / sl / hd /
# ar (WALL_MATERIALS.md "Glazing windows").
FACE_S = 0
CASEMENT, DIVIDED, SHUTTERED = 3, 4, 5
SILL_STONE, HEAD_LINTEL = 1, 1


class Build:
    def __init__(self):
        self.blocks = []
        self.nbt = []
        self.placed = set()

    def put(self, x, y, z, block, meta=0):
        if not block.startswith("minecraft:"):
            self.placed.add(block)
            block = "csm:" + block
        self.blocks.append({"x": x, "y": y, "z": z, "block": block, "metadata": meta})

    def fill(self, x0, y0, z0, x1, y1, z1, block, meta=0):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.put(x, y, z, block, meta)

    def data(self, x, y, z, **nbt):
        """Tile entity data written after every block is placed: bytes."""
        body = ",".join("%s:%db" % (k, v) for k, v in nbt.items())
        self.nbt.append({"x": x, "y": y, "z": z, "nbt": "{%s}" % body})

    def door(self, x, y, z, name, hinge=HINGE_L, opened=False, upper_bits=0):
        """A door's two halves, the lower first."""
        self.put(x, y, z, name, FACE_N | (4 if opened else 0))
        self.put(x, y + 1, z, name, 8 | hinge | upper_bits)

    def pair(self, x, y, z, name, opened=False, upper_bits=0):
        """Double doors at x (hinged left, the west leaf) and x + 1 (hinged right)."""
        self.door(x, y, z, name, HINGE_L, opened, upper_bits)
        self.door(x + 1, y, z, name, HINGE_R, opened, upper_bits)


WOOD_STYLES = list(gen_wood_doors.STYLES)
FINISHES = list(gen_wood_doors.FINISHES)
METAL = list(gen_wood_doors.METAL)


def gallery(b):
    """Four walls of four style rows, each row a style in every finish; then the metal doors."""
    per_wall = 4
    wall_w = 2 * len(FINISHES) + 1
    for w in range(0, len(WOOD_STYLES), per_wall):
        x0 = (w // per_wall) * (wall_w + 2)
        styles = WOOD_STYLES[w:w + per_wall]
        b.fill(x0, FLOOR + 1, 0, x0 + wall_w - 1, FLOOR + 1 + 3 * len(styles), 0, BRICK)
        for r, style in enumerate(styles):
            y = FLOOR + 1 + 3 * r
            for c, finish in enumerate(FINISHES):
                b.door(x0 + 1 + 2 * c, y, 0, "door_%s_%s" % (style, finish))
    x0 = (len(WOOD_STYLES) // per_wall) * (wall_w + 2)
    b.fill(x0, FLOOR + 1, 0, x0 + 2 * len(METAL), FLOOR + 6, 0, BRICK)
    for c, name in enumerate(METAL):
        b.door(x0 + 1 + 2 * c, FLOOR + 1, 0, name)
        b.door(x0 + 1 + 2 * c, FLOOR + 4, 0, name, opened=True)


def showcase(b):
    """Pairs, Dutch doors, a saloon pair and a cell front, in one wall at z 16."""
    z = 16
    b.fill(0, FLOOR + 1, z, 60, FLOOR + 4, z, BRICK)
    y = FLOOR + 1
    b.pair(2, y, z, "door_barn_oak")
    b.pair(6, y, z, "door_barn_dark_oak", opened=True)
    b.door(10, y, z, "door_dutch_white")
    b.door(12, y, z, "door_dutch_white", upper_bits=TOP_OPEN)
    b.door(14, y, z, "door_dutch_white", opened=True)
    b.pair(17, y, z, "door_dutch_spruce", upper_bits=TOP_OPEN)
    b.door(21, y, z, "door_stall_oak", upper_bits=TOP_OPEN)
    b.door(23, y, z, "door_stall_dark_oak")
    b.pair(26, y, z, "door_saloon_oak")
    b.pair(30, y, z, "door_saloon_dark_oak", opened=True)
    b.pair(34, y, z, "door_glass_birch", opened=True)
    b.pair(38, y, z, "door_shoji_white")
    b.pair(42, y, z, "door_paper_dark_oak")
    # a cell front: iron bars either side of the jail door
    b.fill(46, y, z, 52, y + 2, z, "minecraft:iron_bars")
    b.door(49, y, z, "door_metal_jail")
    b.pair(55, y, z, "door_metal_reinforced")


def window(b, x, y, z, name, height=1, pattern=CASEMENT, opened=False, arch=False):
    """A window `height` tall from (x, y, z) up, as one stack, set up as hand placement and
    clicks would leave it."""
    for i in range(height):
        b.put(x, y + i, z, name, FACE_S)
        nbt = {"pt": pattern, "op": int(opened)}
        if i == 0:
            nbt["sl"] = SILL_STONE
        if i == height - 1:
            nbt.update(hd=0 if arch else HEAD_LINTEL, ar=int(arch))
        b.data(x, y + i, z, **nbt)


def windows(b):
    """Each timber finish's windows; runs; the new finishes' plain and canted windows."""
    z = 32
    timber = list(gen_glazing_windows.TIMBER)
    b.fill(0, FLOOR + 1, z, 12 * len(timber) + 1, FLOOR + 8, z, BRICK)
    for c, f in enumerate(timber):
        x = 1 + 12 * c
        y = FLOOR + 2
        window(b, x, y, z, "glass_window_" + f, 2)
        window(b, x + 2, y, z, "glass_window_%s_divided" % f, 2, DIVIDED)
        window(b, x + 4, y, z, "glass_window_%s_shuttered" % f, 2, SHUTTERED)
        window(b, x + 6, y, z, "glass_window_%s_shuttered" % f, 2, SHUTTERED, opened=True)
        window(b, x + 8, y, z, "glass_window_%s_divided" % f, 2, DIVIDED)
        window(b, x + 8, y + 2, z, "glass_window_%s_arch" % f, 1, DIVIDED, arch=True)
    z = 40
    b.fill(0, FLOOR + 1, z, 30, FLOOR + 6, z, BRICK)
    for dx in range(4):
        window(b, 2 + dx, FLOOR + 2, z, "glass_window_oak_divided", 2, DIVIDED)
    for dx in range(4):
        window(b, 9 + dx, FLOOR + 2, z, "glass_window_white_shuttered", 2, SHUTTERED)
    for dx in range(3):
        window(b, 16 + dx, FLOOR + 2, z, "glass_window_spruce_divided", 2, DIVIDED, opened=True)
    # the new finishes' plain and canted windows (the canted ones by themselves, facing south)
    z = 48
    new = ("spruce", "birch", "jungle", "acacia")
    b.fill(0, FLOOR + 1, z, 4 * len(new) + 1, FLOOR + 5, z, BRICK)
    for c, f in enumerate(new):
        window(b, 1 + 4 * c, FLOOR + 2, z, "glass_window_" + f, 2)
        window(b, 3 + 4 * c, FLOOR + 2, z + 1, "glass_window_%s_canted" % f, 2)


def expected():
    new_windows = {n for n in gen_glazing_windows.BLOCKS
                   if any(n.endswith(k) for k in ("_divided", "_shuttered", "_arch"))
                   or any(f in n for f in ("spruce", "birch", "jungle", "acacia"))}
    return set(gen_wood_doors.DOORS) | new_windows


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--instance", required=True)
    ap.add_argument("--create", action="store_true")
    a = ap.parse_args()
    client, server = a.instance + ".client", a.instance + ".server"
    o = Orchestrator()
    if a.create:
        o.call("client_world_create", instance=client, name=WORLD, worldType="flat")
        o.call("client_wait", instance=client, waitFor="worldLoaded", ticks=1200)
    motd = o.call("server_world_info", instance=server).get("motd", "")
    if not motd.endswith(" - " + WORLD):
        sys.exit("refusing: the loaded world is %r, not %r" % (motd, WORLD))
    for cmd in ("/difficulty peaceful", "/gamerule doMobSpawning false",
                "/gamerule doDaylightCycle false", "/time set 6000",
                "/kill @e[type=!player]", "/tp @p 8 5 8"):
        o.call("server_run_command", instance=server, command=cmd)
    time.sleep(4)

    b = Build()
    gallery(b)
    showcase(b)
    windows(b)
    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:air", x=-2,
           y=FLOOR + 1, z=-4, toX=100, toY=FLOOR + 20, toZ=52, load=True)
    r = o.call("server_set_blocks", instance=server, mode="list", blocks=b.blocks,
               pairTwoPart=False, load=True)
    print("placed %s of %d" % (r.get("written"), len(b.blocks)))
    o.call("server_set_blocks", instance=server, mode="list", blocks=b.nbt, pairTwoPart=False,
           load=True)
    missing = sorted(expected() - b.placed)
    print("every new door and window block placed" if not missing
          else "not placed: %s" % ", ".join(missing))
    o.call("server_run_command", instance=server,
           command="/tp @p 8.5 %d 8.5 180 -5" % (FLOOR + 1))
    o.close()
    return 0 if not missing else 1


if __name__ == "__main__":
    sys.exit(main())
