#!/usr/bin/env python3
"""Builds the roll shutter (#427) and folding grille (#426) demo in a flat world named
"Shutters And Grilles".

    py -3 dev-env-utils/scripts/build_shutters_grilles_demo.py --instance run-xxxxxx [--create]

Through the MCMCP orchestrator by instance id (mcmcp_orchestrator.py), in a dev client with the
Building module. Refuses any world not named "Shutters And Grilles"; --create makes one (flat)
first. Sets peaceful, no mob spawning and midday.

North: a brick wall with six windows, a roll shutter in front of each (one per colour; brown and
anthracite open, the beige one worked by a Garage Door Button on the inside of the wall, the dark
green one by a lever beside it), and a door opening with a white shutter over it. Behind the player, south, five folding grille runs, three blocks high, each headed by a sign:
one-way (aluminium), bi-parting (bronze), round a corner (white), a U round three sides with one
pocket (aluminium), and one left open (bronze). The player stands between them, looking north at the shutters.
"""

import argparse
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

WORLD = "Shutters And Grilles"
FLOOR = 3
WALL_Z = -10
GRILLE_Z = 6
HIGH = 3

# EnumFacing horizontal indices, as metadata stores them.
S, W, N, E = 0, 1, 2, 3
# BlockGarageDoor: facing | motion << 2 (closed 0, open 1)
# BlockFoldingGrille: motion | (axis z) << 2; BlockFoldingGrillePocket: facing | moving << 2


def packed(x, y, z):
    """A BlockPos as BlockPos.toLong packs it: how a door control stores its door."""
    return ((x & 0x3FFFFFF) << 38) | ((y & 0xFFF) << 26) | (z & 0x3FFFFFF)


def shutter(colour, motion=0):
    return "csm:roll_shutter_" + colour, N | (motion << 2)


def grille(finish, axis_z, motion=0):
    return "csm:folding_grille_" + finish, motion | (4 if axis_z else 0)


def pocket(finish, facing):
    return "csm:folding_grille_pocket_" + finish, facing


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

    o.call("server_pregen_chunks", instance=server, x=-32, z=-48, toX=64, toZ=48,
           chunksPerTick=4)
    player = o.call("server_list_players", instance=server)["players"][0]["name"]
    for cmd in ("/difficulty peaceful", "/gamerule doMobSpawning false",
                "/gamerule doDaylightCycle false", "/time set 6000",
                "/kill @e[type=!player]"):
        o.call("server_run_command", instance=server, command=cmd)
    time.sleep(2)
    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:air", x=-8,
           y=FLOOR + 1, z=-45, toX=48, toY=FLOOR + 12, toZ=24, load=True)
    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:concrete",
           metadata=8, x=-8, y=FLOOR, z=-45, toX=48, toY=FLOOR, toZ=24, load=True)

    blocks, signs = [], []

    def put(x, y, z, bm):
        blocks.append({"x": x, "y": y, "z": z, "block": bm[0], "metadata": bm[1]})

    def sign(x, z, l1, l2=""):
        blocks.append({"x": x, "y": FLOOR + 1, "z": z, "block": "minecraft:standing_sign",
                       "metadata": 0})
        text = 'Text1:"{\\"text\\":\\"%s\\"}",Text2:"{\\"text\\":\\"%s\\"}"' % (l1, l2)
        signs.append({"x": x, "y": FLOOR + 1, "z": z, "nbt": "{%s}" % text})

    # --- the wall, its windows and the shutters (#427) ---------------------------------------
    for x in range(-2, 46):
        for y in range(FLOOR + 1, FLOOR + 7):
            put(x, y, WALL_Z, ("minecraft:brick_block", 0))
    colours = ("white", "beige", "silver", "anthracite", "brown", "green")
    for i, c in enumerate(colours):
        x0 = i * 6
        motion = 1 if c in ("anthracite", "brown") else 0
        for dx in range(2):
            for y in (FLOOR + 2, FLOOR + 3):
                put(x0 + dx, y, WALL_Z, ("minecraft:glass_pane", 0))
                put(x0 + dx, y, WALL_Z + 1, shutter(c, motion))
        sign(x0, WALL_Z + 4, "Roll Shutter", c + (" (open)" if motion else ""))
        if c == "green":
            # A lever on the wall beside it: redstone opens and shuts it.
            put(x0 + 2, FLOOR + 2, WALL_Z + 1, ("minecraft:lever", 3))
        if c == "beige":
            # The switch the issue asks for: a Garage Door Button on the inside of the wall,
            # linked to the shutter outside (what a sneak-click on each would do by hand).
            blocks.append({"x": x0 + 2, "y": FLOOR + 2, "z": WALL_Z - 1,
                           "block": "csm:garage_door_button", "metadata": N,
                           "nbt": "{tg:%dL,hc:0}" % packed(x0, FLOOR + 2, WALL_Z + 1)})
    # a door opening, two wide and three high, and its shutter
    for dx in range(2):
        for y in range(FLOOR + 1, FLOOR + 4):
            put(38 + dx, y, WALL_Z, ("minecraft:air", 0))
            put(38 + dx, y, WALL_Z + 1, shutter("white"))
    sign(38, WALL_Z + 4, "Roll Shutter", "over a door")

    # --- the folding grilles (#426) -----------------------------------------------------------
    def column(x, z, bm):
        for j in range(HIGH):
            put(x, FLOOR + 1 + j, z, bm)

    z = GRILLE_Z
    # one-way: a pocket at the west end
    column(0, z, pocket("aluminium", E))
    for x in range(1, 7):
        column(x, z, grille("aluminium", False))
    sign(3, z - 2, "Folding Grille", "one-way")
    # bi-parting: a pocket at each end
    column(10, z, pocket("bronze", E))
    for x in range(11, 17):
        column(x, z, grille("bronze", False))
    column(17, z, pocket("bronze", W))
    sign(13, z - 2, "Folding Grille", "bi-parting")
    # round a corner: east, then south, into a pocket at each end
    column(22, z, pocket("white", E))
    for x in range(23, 26):
        column(x, z, grille("white", False))
    column(26, z, grille("white", True))
    for dz in range(1, 4):
        column(26, z + dz, grille("white", True))
    column(26, z + 4, pocket("white", N))
    sign(20, z - 2, "Folding Grille", "round a corner")
    # a U round three sides, one pocket, free at the far end
    column(32, z, pocket("aluminium", E))
    for x in range(33, 36):
        column(x, z, grille("aluminium", False))
    for dz in range(0, 4):
        column(36, z + dz, grille("aluminium", True))
    for x in range(33, 36):
        column(x, z + 3, grille("aluminium", False))
    sign(34, z - 2, "Folding Grille", "U, one pocket")
    # open
    z2 = GRILLE_Z + 10
    column(0, z2, pocket("bronze", E))
    for x in range(1, 6):
        column(x, z2, grille("bronze", False, motion=1))
    sign(3, z2 - 2, "Folding Grille", "open")

    r = o.call("server_set_blocks", instance=server, mode="list", blocks=blocks, load=True)
    done = r.get("written", 0) + r.get("unchanged", 0)
    print("placed %d of %d blocks" % (done, len(blocks)))
    o.call("server_set_blocks", instance=server, mode="list", blocks=signs, pairTwoPart=False,
           load=True)
    o.call("server_run_command", instance=server,
           command="/tp %s 18.5 %d 0.5 180 10" % (player, FLOOR + 1))
    o.close()
    return 0 if done >= len(blocks) else 1


if __name__ == "__main__":
    sys.exit(main())
