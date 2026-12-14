#!/usr/bin/env python3
"""Builds the #428 joins demo in a flat world named "Joins Demo".

    py -3 dev-env-utils/scripts/build_joins_demo.py --instance run-xxxxxx [--create]

Through the MCMCP orchestrator by instance id (mcmcp_orchestrator.py), in a dev client with every
module. Refuses any world not named "Joins Demo"; --create makes one (flat) first. Sets peaceful,
no mob spawning, clear weather and midday.

Rows, west to east, each headed by a sign:
- Fences, hedges and panes joining each other: a mixed run, a plus with a hedge at its centre,
  and a chain-link plus, L and T.
- The same thing in another colour joining as one: rugs, dining tables, orange and white
  water-filled barriers.
- Wall finishes and stripes wrapping the outside corners of stone pillars.
- Planter troughs: alone, a run, an L, a T, a plus, a 2x2, a 3x3, and concrete joined to corten.
- Every cornering run family (office, healthcare, kitchen base and wall cabinets, the sink and
  cooktop bases, vanities, trough sinks; sofas, outdoor sofas, TV stands, sideboards, desks,
  bookcases and office shelving stacked two high): straight, outer L, inner L, T, back to back;
  a kitchen cabinet between a dishwasher and a run behind (a T, not a corner); sofas meeting a
  hand-placed sofa corner.
"""

import argparse
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

WORLD = "Joins Demo"
FLOOR = 3
# EnumFacing horizontal indices, as metadata stores them.
S, W, N, E = 0, 1, 2, 3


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
    # A world just created takes a few seconds to load, and its server to connect.
    motd = ""
    for _ in range(60):
        try:
            motd = o.call("server_world_info", instance=server).get("motd", "")
        except Exception:  # not connected yet
            motd = ""
        if motd.endswith(" - " + WORLD) or not a.create:
            break
        time.sleep(1)
    if not motd.endswith(" - " + WORLD):
        sys.exit("refusing: the loaded world is %r, not %r" % (motd, WORLD))

    o.call("server_pregen_chunks", instance=server, x=-48, z=-96, toX=96, toZ=48,
           chunksPerTick=4)
    player = o.call("server_list_players", instance=server)["players"][0]["name"]
    for cmd in ("/difficulty peaceful", "/gamerule doMobSpawning false",
                "/gamerule doDaylightCycle false", "/gamerule doWeatherCycle false",
                "/weather clear", "/time set 6000", "/kill @e[type=!player]"):
        o.call("server_run_command", instance=server, command=cmd)
    time.sleep(2)
    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:air", x=-40,
           y=FLOOR + 1, z=-88, toX=90, toY=FLOOR + 10, toZ=30, load=True)
    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:concrete",
           metadata=8, x=-40, y=FLOOR, z=-88, toX=90, toY=FLOOR, toZ=30, load=True)

    blocks, signs = [], []
    y0 = FLOOR + 1

    def put(x, y, z, block, meta=0):
        blocks.append({"x": x, "y": y, "z": z, "block": block, "metadata": meta})

    def sign(x, z, l1, l2=""):
        blocks.append({"x": x, "y": y0, "z": z, "block": "minecraft:standing_sign",
                       "metadata": 8})
        text = 'Text1:"{\\"text\\":\\"%s\\"}",Text2:"{\\"text\\":\\"%s\\"}"' % (l1, l2)
        signs.append({"x": x, "y": y0, "z": z, "nbt": "{%s}" % text})

    # --- fences, hedges and panes ---------------------------------------------------------------
    run = ["csm:chainlink_fence", "csm:chainlink_fence", "csm:hedge_boxwood_low",
           "csm:hedge_boxwood_low", "csm:glass_pane_clear", "csm:glass_pane_clear",
           "csm:chainlink_fence", "csm:hedge_privet_tall", "minecraft:fence",
           "csm:glass_pane_clear"]
    for i, b in enumerate(run):
        put(i, y0, 0, b)
    sign(4, -3, "Fences, hedges,", "panes: one run")
    # a plus with a hedge at its centre: fence north, pane south, fences east and west
    cx, cz = 4, 6
    put(cx, y0, cz, "csm:hedge_boxwood_tall")
    put(cx, y0, cz - 1, "csm:chainlink_fence")
    put(cx, y0, cz + 1, "csm:glass_pane_clear")
    put(cx - 1, y0, cz, "csm:chainlink_fence_black")
    put(cx + 1, y0, cz, "csm:glass_pane_clear")
    # chain-link: a plus, an L and a T, two high
    for (x, z) in ((10, 6), (9, 6), (11, 6), (10, 5), (10, 7),
                   (14, 5), (14, 6), (15, 5),
                   (18, 6), (19, 6), (20, 6), (19, 7)):
        for dy in range(2):
            put(x, y0 + dy, z, "csm:chainlink_fence")
    sign(14, 2, "Chain-link:", "plus, L and T")

    # --- one piece in any colour ----------------------------------------------------------------
    x0 = 26
    for i, c in enumerate(("red", "navy", "charcoal", "oatmeal")):
        put(x0 + (i % 2), y0, (i // 2), "csm:rug_" + c)
    for i, c in enumerate(("oak", "walnut", "white")):
        put(x0 + 4 + i, y0, 0, "csm:dining_table_" + c)
    for i in range(6):
        put(x0 + i, y0, 5, "csm:channelizing_wall_" + ("orange" if i % 2 == 0 else "white"), S)
    sign(x0 + 2, -3, "Any colour,", "one piece")
    # containers and dumpsters, then canopy decks of two styles
    for i, c in enumerate(("container_blue", "container_grey", "container_green")):
        put(x0 + i, y0, 9, "csm:" + c, S)
    for i, c in enumerate(("dumpster_blue", "dumpster_maroon")):
        put(x0 + 4 + i, y0, 9, "csm:" + c, S)
    for i, c in enumerate(("cityline", "cityline", "riverway", "riverway")):
        put(x0 + i, y0 + 2, 13, "csm:canopy_deck_flat_" + c)

    # --- a window run with a door set into it, at the window's front and middle depths ---------
    for row, depth in ((-8, 0), (-12, 1)):
        for x in (0, 1, 2, 4, 5, 6):
            for dy in range(2):
                put(x, y0 + dy, row, "csm:glass_window_aluminium", S | depth << 2)
        blocks.append({"x": 3, "y": y0, "z": row, "block": "csm:door_wood_oak", "metadata": 3})
    sign(8, -10, "Window run", "with a door")

    # --- wall finishes round outside corners ----------------------------------------------------
    pillars = (("wall_paint_white", 1), ("wall_tile_subway_white", 2),
               ("wall_acoustic_grey", 2), ("wall_beadboard_white", 2), ("wall_slatwall_oak", 2),
               ("wall_stripe_blue", 1))
    for i, (finish, high) in enumerate(pillars):
        px, pz = 40 + i * 5, 2
        for dy in range(3):
            put(px, y0 + dy, pz, "minecraft:stone")
        for dy in range(high):
            y = y0 + (1 if finish.startswith("wall_stripe") else 0) + dy
            put(px, y, pz + 1, "csm:" + finish, N)
            put(px, y, pz - 1, "csm:" + finish, S)
            put(px - 1, y, pz, "csm:" + finish, E)
            put(px + 1, y, pz, "csm:" + finish, W)
        sign(px, pz + 4, finish.replace("wall_", "").replace("_", " "), "outside corners")

    # --- chain-link stepping a one-block ledge ---------------------------------------------------
    CL, BT = "csm:chainlink_fence", "csm:chainlink_barbed_top"

    def stepped(z, high=1, top=None, upper_first=True, lower=CL, upper=CL):
        """A run along x at z: three fences on a one-block ledge and three on the floor."""
        up_x, low_x = ((0, 1, 2), (3, 4, 5)) if upper_first else ((3, 4, 5), (0, 1, 2))
        for x in up_x:
            put(x, y0, z, "minecraft:stone")
            for dy in range(high):
                put(x, y0 + 1 + dy, z, upper)
            if top:
                put(x, y0 + 1 + high, z, top)
        for x in low_x:
            for dy in range(high):
                put(x, y0 + dy, z, lower)
            if top:
                put(x, y0 + high, z, top)

    stepped(16)                                        # the reported case
    stepped(19, upper_first=False)                     # mirrored
    stepped(22, high=2)                                # two courses tall
    stepped(25, top=BT)                                # with barbed tops
    stepped(28, lower="csm:court_fence", upper="csm:court_fence")
    stepped(31, lower="csm:court_fence")               # court fence below Building's chain-link
    # along z, upper run to the north
    for z in (16, 17, 18):
        put(10, y0, z, "minecraft:stone")
        put(10, y0 + 1, z, CL)
    for z in (19, 20, 21):
        put(10, y0, z, CL)
    # a staircase, one block a step
    for i in range(5):
        for dy in range(4 - i):
            put(14 + i, y0 + dy, 16, "minecraft:stone")
        put(14 + i, y0 + 4 - i, 16, CL)
    # a one-block ditch between two ledges
    for x in (14, 15, 16, 18, 19, 20):
        put(x, y0, 20, "minecraft:stone")
        put(x, y0 + 1, 20, CL)
    put(17, y0, 20, CL)
    # the lower run turns a corner at the step post
    for x in (14, 15, 16):
        put(x, y0, 24, "minecraft:stone")
        put(x, y0 + 1, 24, CL)
    for (x, z) in ((17, 24), (18, 24), (17, 25), (17, 26)):
        put(x, y0, z, CL)
    sign(7, 13, "Chain-link", "on a step")

    # --- store counters turning corners by themselves (facing as horizontal index) --------------
    SD, SDR = "csm:service_desk_blue", "csm:service_desk_red"
    PD, PP = "csm:pharmacy_dropoff_teal", "csm:pharmacy_pickup_walnut"

    def run(cells, base_x, base_z, dy=0):
        for (dx, dz, block, f) in cells:
            put(base_x + dx, y0 + dy, base_z + dz, block, f)

    cz = -24
    run([(0, 0, SD, N), (1, 0, SD, N), (2, 0, SD, N)], 0, cz)                      # straight
    run([(-1, 0, SD, N), (0, 0, SD, N), (0, 1, SD, E), (0, 2, SD, E)], 7, cz)     # outer L
    run([(0, 0, SD, N), (1, 0, SD, N), (0, -1, SD, E), (0, -2, SD, E)], 12, cz + 2)  # inner L
    run([(0, 0, SD, N), (0, 1, SD, E)], 17, cz)                                   # short L
    run([(0, 0, SD, N), (1, 0, SD, N), (2, 0, SD, N), (1, 1, SD, E), (1, 2, SD, E)],
        21, cz)                                                                   # T
    run([(0, 0, SD, N), (1, 0, SD, N), (2, 0, SD, N), (0, 1, SD, W), (2, 1, SD, E)],
        27, cz)                                                                   # U
    run([(0, 0, SD, N), (1, 0, SD, E), (1, 1, SD, S), (0, 1, SD, W)], 33, cz)     # island
    run([(0, 0, SD, S), (1, 0, SD, W), (1, 1, SD, N), (0, 1, SD, E)], 37, cz)     # booth
    run([(0, 0, SD, N), (1, 0, SD, N), (0, 1, SD, S), (1, 1, SD, S)], 41, cz)     # back to back
    run([(0, 0, SD, N), (1, 0, SDR, N), (1, 1, SDR, E), (3, 0, PD, N), (4, 0, PP, N),
         (5, 0, SD, N)], 45, cz)                                                  # colours, kinds
    sign(20, cz - 3, "Store counters", "turn corners")

    # --- every other cornering family: straight, outer L, inner L, T, back to back, one row each
    def corner_set(block, other, z, x0=0, dy=0):
        run([(0, 0, block, N), (1, 0, other, N), (2, 0, block, N)], x0, z, dy)
        run([(-1, 0, block, N), (0, 0, block, N), (0, 1, other, E), (0, 2, block, E)],
            x0 + 6, z, dy)
        run([(0, 0, block, N), (1, 0, block, N), (0, -1, other, E), (0, -2, block, E)],
            x0 + 10, z, dy)
        run([(0, 0, block, N), (1, 0, block, N), (2, 0, block, N), (1, 1, other, E)],
            x0 + 14, z, dy)
        run([(0, 0, block, N), (1, 0, block, N), (0, 1, other, S), (1, 1, other, S)],
            x0 + 19, z, dy)

    families = [
        ("csm:reception_desk_white", "csm:reception_desk_walnut"),
        ("csm:office_desk_white", "csm:office_desk_pedestal_grey"),
        ("csm:waiting_bench_navy", "csm:waiting_bench_red"),
        ("csm:lab_bench", "csm:lab_bench_sink"),
        ("csm:nurse_station_counter", "csm:nurse_station_counter"),
        ("csm:waiting_beam_chair_blue", "csm:waiting_beam_chair_teal"),
        ("csm:kitchen_base_cabinet_oak", "csm:kitchen_drawer_cabinet_walnut"),
        ("csm:kitchen_sink_cabinet_white", "csm:kitchen_cooktop_cabinet_cherry"),
        ("csm:kitchen_wall_cabinet_oak", "csm:kitchen_wall_shelf_white"),
        ("csm:bathroom_vanity_oak", "csm:bathroom_vanity_cherry"),
        ("csm:trough_sink_white", "csm:trough_sink_stainless"),
    ]
    for i, (block, other) in enumerate(families):
        z = -30 - 5 * i
        corner_set(block, other, z)
        sign(-3, z, block.split(":")[1].replace("_", " "), "")

    # venues, transit, parks; the nurse screen stands on a cornering counter
    families2 = [
        ("csm:player_bench", "csm:player_bench"),
        ("csm:dugout_canopy", "csm:dugout_canopy"),
        ("csm:concession_counter", "csm:concession_counter"),
        ("csm:bowling_settee", "csm:bowling_settee"),
        ("csm:airport_checkin_desk", "csm:airport_checkin_desk"),
        ("csm:airport_gate_desk", "csm:airport_gate_desk"),
        ("csm:airport_seating_black", "csm:airport_seating_blue"),
        ("csm:park_bench_wood", "csm:park_bench_steel"),
    ]
    for i, (block, other) in enumerate(families2):
        z = -30 - 5 * i
        corner_set(block, other, z, x0=30)
        sign(27, z, block.split(":")[1].replace("_", " "), "")
    corner_set("csm:nurse_station_counter", "csm:nurse_station_counter", -70, x0=30)
    corner_set("csm:nurse_screen_clear", "csm:nurse_screen_frosted", -70, x0=30, dy=1)
    sign(27, -70, "nurse screen", "on counter")

    # residential: sofas, storage runs, bookcases (stacked two high), then the kitchen T beside a
    # dishwasher and a sofa run meeting a hand-placed sofa corner
    families3 = [
        ("csm:sofa_red", "csm:sofa_navy", 1),
        ("csm:outdoor_sofa_sand", "csm:outdoor_sofa_teal", 1),
        ("csm:tv_stand_oak", "csm:tv_stand_walnut", 1),
        ("csm:sideboard_oak", "csm:sideboard_white", 1),
        ("csm:desk_oak", "csm:desk_walnut", 1),
        ("csm:bookcase_oak", "csm:bookcase_white", 2),
        ("csm:office_shelving_white", "csm:office_shelving_grey", 2),
    ]
    for i, (block, other, layers) in enumerate(families3):
        z = -30 - 5 * i
        for dy in range(layers):
            corner_set(block, other, z, x0=60, dy=dy)
        sign(57, z, block.split(":")[1].replace("_", " "), "")
    z = -30 - 5 * len(families3)
    kb, dw = "csm:kitchen_base_cabinet_oak", "csm:dishwasher_stainless"
    # the cabinet beside the dishwasher stays straight, the run behind butting against its back
    run([(0, 0, kb, N), (1, 0, dw, N), (0, 1, kb, E), (0, 2, kb, E)], 60, z)
    # the same with a cabinet in the dishwasher's place: also straight, as the run goes on there
    run([(0, 0, kb, N), (1, 0, kb, N), (0, 1, kb, E), (0, 2, kb, E)], 66, z)
    sign(57, z, "kitchen T", "by dishwasher")
    z -= 5
    # sofas either side of a hand-placed corner block: one facing its way on its left, one facing
    # its left in front of it
    run([(0, 0, "csm:sofa_corner_red", N), (-1, 0, "csm:sofa_navy", N),
         (-2, 0, "csm:sofa_navy", N), (0, -1, "csm:sofa_red", W), (0, -2, "csm:sofa_red", W)],
        62, z)
    sign(57, z, "sofa corner", "block")

    # market fixtures, in a column west of the rest
    families4 = [
        ("csm:coffee_bar_grey", "csm:cup_counter_walnut"),
        ("csm:bread_rack_oak", "csm:bread_rack_walnut"),
        ("csm:pastry_case_white", "csm:pastry_case_walnut"),
        ("csm:bulk_bins_nuts", "csm:bulk_bins_candy"),
        ("csm:seasonal_table_summer", "csm:seasonal_table_harvest"),
        ("csm:apparel_table_oak", "csm:apparel_table_white"),
        ("csm:pharmacy_shelf_white", "csm:pharmacy_shelf_white"),
        ("csm:tobacco_case_black", "csm:tobacco_case_walnut"),
    ]
    for i, (block, other) in enumerate(families4):
        z = -30 - 5 * i
        corner_set(block, other, z, x0=-32)
        sign(-35, z, block.split(":")[1].replace("_", " "), "")
    # a walnut run beside a walnut corner block, an oak run behind: the oak end stays drawn
    wb = "csm:kitchen_base_cabinet_walnut"
    run([(0, 0, wb, N), (1, 0, "csm:kitchen_corner_cabinet_walnut", N),
         (0, 1, kb, E), (0, 2, kb, E)], -32, -72)
    sign(-35, -72, "corner block", "other finish")

    # --- planter troughs ------------------------------------------------------------------------
    c, k = "csm:planter_trough_concrete", "csm:planter_trough_corten"
    bx = 72
    layouts = [
        [(0, 0)],                                            # alone
        [(0, 0), (1, 0), (2, 0), (3, 0)],                    # a run
        [(0, 0), (1, 0), (2, 0), (0, 1), (0, 2)],            # an L
        [(0, 0), (1, 0), (2, 0), (1, 1), (1, 2)],            # a T
        [(1, 0), (0, 1), (1, 1), (2, 1), (1, 2)],            # a plus
        [(0, 0), (1, 0), (0, 1), (1, 1)],                    # 2x2
        [(x, z) for x in range(3) for z in range(3)],        # 3x3
    ]
    z = -14
    for lay in layouts:
        for (dx, dz) in lay:
            put(bx + dx, y0, z + dz, c)
        z += 5
    for i in range(4):
        put(bx + 6 + i, y0, -14, c if i < 2 else k)
    sign(bx + 2, -17, "Planter troughs", "")

    r = o.call("server_set_blocks", instance=server, mode="list", blocks=blocks, load=True)
    done = r.get("written", 0) + r.get("unchanged", 0)
    print("placed %d of %d blocks" % (done, len(blocks)))
    o.call("server_set_blocks", instance=server, mode="list", blocks=signs, pairTwoPart=False,
           load=True)
    o.call("server_run_command", instance=server,
           command="/tp %s 30.5 %d -8.5 0 20" % (player, FLOOR + 3))
    o.close()
    return 0 if done >= len(blocks) else 1


if __name__ == "__main__":
    sys.exit(main())
