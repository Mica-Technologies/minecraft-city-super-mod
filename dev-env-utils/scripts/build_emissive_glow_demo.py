#!/usr/bin/env python3
"""Builds the emissive glow demo (GitHub #425) in a flat world named "Emissive Glow 425".

    py -3 dev-env-utils/scripts/build_emissive_glow_demo.py --instance run-xxxxxx [--create]

Through the MCMCP orchestrator by instance id (mcmcp_orchestrator.py), in a dev client with
every module (no OptiFine, so Core's CsmEmissiveOverlay draws the glow). Refuses any world not
named "Emissive Glow 425"; --create makes one (flat) first. Sets peaceful, no mob spawning and
the time fixed at midnight, with no light placed but the blocks' own (the floodlights light
the ground around them), so a face that reads as lit is the overlay.

Which blocks: every texture listed in a module's assets/csm/emissive/<modid>.txt is followed,
from the repository, to the blockstates that end up using it (through models, their parents,
and OBJ material files), so a new list entry turns up here with no change to this script. Each
block is placed once per distinct state that metadata can store, less its facing (the one that
faces south, towards the walkway, is used): so a lit and an unlit lens stand side by side, and
every lens colour, status light and graphic shows.

One row per module along z, its blocks four apart on x, on a stone pad, each row headed by a
sign; the player stands on the walkway south of the rows, looking north.
"""

import argparse
import json
import os
import re
import subprocess
import sys
import time
from collections import defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

WORLD = "Emissive Glow 425"
FLOOR = 3              # the flat world's top block
STEP = 4               # blocks apart in a row
ROW = 6                # rows apart
FACING_KEYS = ("facing", "rotation", "dir", "direction")
MAX_STATES = 4         # per block: a block with more states shows its first ones
ROW_CELLS = 30         # a module with more cells than this takes more than one row
# Left out: the OPEN signs' glass, wall and hanging blocks (each needs its support; the standing
# sign shows the same face, and build_open_signs_demo.py has the rest), and the road reflectors
# other than the 1x1s (the same lens on every slant; build_slope_tilt_demo.py has them all).
SKIP = re.compile(r"^open_sign_.*_(glass|wall|hang)$|^road_reflector_.*_(1x[2-8]|straight)")
REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ASSETS = re.compile(r"^(?:src|modules/([^/]+)/src)/main/resources/assets/csm/(.*)$")


def git_files():
    # tracked files and new ones not yet added, so an uncommitted list counts
    out = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard"],
                         cwd=REPO, capture_output=True, text=True, check=True).stdout
    return [f for f in out.split("\n") if f]


def glowing_blocks():
    """{module: [registry name, ...]} for the blocks that wear a listed texture."""
    files = git_files()
    texts, listed = {}, {}
    for f in files:
        m = ASSETS.match(f)
        if not m:
            continue
        rel = m.group(2)
        if rel.startswith("emissive/") and rel.endswith(".txt"):
            with open(os.path.join(REPO, f), encoding="utf-8") as fh:
                for line in fh:
                    line = line.strip()
                    if line and not line.startswith("#"):
                        listed[line] = m.group(1) or "core"
        elif (rel.startswith("models/") or rel.startswith("blockstates/")) and rel.endswith(
                (".json", ".obj", ".mtl")):
            with open(os.path.join(REPO, f), encoding="utf-8", errors="replace") as fh:
                texts[rel] = fh.read()

    keys = {}
    for rel in texts:
        if rel.startswith("models/"):
            key = rel[len("models/"):]
            keys[key[:-5] if key.endswith(".json") else key] = rel
    users = defaultdict(set)   # file -> files that name it
    for rel, text in texts.items():
        for m in re.finditer(r'"(?:csm:)?([A-Za-z0-9_./-]+)"', text):
            s = m.group(1)
            for k in (s, "block/" + s, s + ".obj"):
                if k in keys:
                    users[keys[k]].add(rel)
        for m in re.finditer(r"mtllib\s+(\S+)", text):
            mtl = os.path.normpath(os.path.join(os.path.dirname(rel), m.group(1))).replace("\\",
                                                                                           "/")
            if mtl in texts:
                users[mtl].add(rel)

    def blockstates(start):
        seen, stack, out = set(), list(start), set()
        while stack:
            x = stack.pop()
            if x in seen:
                continue
            seen.add(x)
            if x.startswith("blockstates/"):
                out.add(x[len("blockstates/"):-len(".json")])
            stack.extend(users.get(x, ()))
        return out

    by_module = defaultdict(set)
    for texture, module in listed.items():
        pat = re.compile(re.escape(texture) + r"(?![A-Za-z0-9_])")
        start = [rel for rel, text in texts.items() if pat.search(text)]
        for name in blockstates(start):
            if not SKIP.search(name):
                by_module[module].add(name)
    return {m: sorted(n) for m, n in sorted(by_module.items())}


def pick_metas(states):
    """The metas to place: one per distinct state less its facing, the south-facing one."""
    groups = {}
    for meta, entry in sorted(states.items(), key=lambda kv: int(kv[0])):
        props = dict(entry.get("state", {}))
        facing = None
        for k in FACING_KEYS:
            if k in props:
                facing = str(props.pop(k))
                break
        key = json.dumps(props, sort_keys=True)
        best = groups.get(key)
        if best is None or (facing == "south" and best[1] != "south"):
            groups[key] = (int(meta), facing)
    return [meta for meta, _ in list(groups.values())[:MAX_STATES]]


def block_states(o, server, name):
    r = o.call("game_block_states", instance=server, block="csm:" + name)
    metas = r.get("metas") or r.get("states") or {}
    if isinstance(metas, list):
        metas = {str(e.get("meta", i)): e for i, e in enumerate(metas)}
    return {k: v for k, v in metas.items() if v and not v.get("invalid")}


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--instance", required=True)
    ap.add_argument("--create", action="store_true")
    ap.add_argument("--list", action="store_true", help="print the blocks found and stop")
    a = ap.parse_args()
    found = glowing_blocks()
    if a.list:
        for module, names in found.items():
            print("%s (%d): %s" % (module, len(names), " ".join(names)))
        return 0
    client, server = a.instance + ".client", a.instance + ".server"
    o = Orchestrator()
    if a.create:
        o.call("client_world_create", instance=client, name=WORLD, worldType="flat",
               generateStructures=False)
        o.call("client_wait", instance=client, waitFor="worldLoaded", ticks=1200)
    motd = o.call("server_world_info", instance=server).get("motd", "")
    if not motd.endswith(" - " + WORLD):
        sys.exit("refusing: the loaded world is %r, not %r" % (motd, WORLD))

    rows = []   # (module, [(name, meta), ...])
    for module, names in found.items():
        cells = []
        for name in names:
            states = block_states(o, server, name)
            if not states:
                print("  no states for csm:%s (not registered?)" % name)
                continue
            cells.extend((name, meta) for meta in pick_metas(states))
        for start in range(0, len(cells), ROW_CELLS):
            rows.append((module, cells[start:start + ROW_CELLS]))
    width = max(len(c) for _, c in rows) * STEP + 8
    depth = len(rows) * ROW + 8

    o.call("server_pregen_chunks", instance=server, x=-16, z=-depth - 16, toX=width + 16,
           toZ=24, chunksPerTick=4)
    player = o.call("server_list_players", instance=server)["players"][0]["name"]
    for cmd in ("/difficulty peaceful", "/gamerule doMobSpawning false",
                "/gamerule doDaylightCycle false", "/time set 18000",
                "/kill @e[type=!player]"):
        o.call("server_run_command", instance=server, command=cmd)
    time.sleep(2)

    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:air", x=-8,
           y=FLOOR + 1, z=-depth, toX=width, toY=FLOOR + 24, toZ=12, load=True)
    o.call("server_set_blocks", instance=server, mode="fill", block="minecraft:concrete",
           metadata=7, x=-8, y=FLOOR, z=1, toX=width, toY=FLOOR, toZ=6, load=True)

    blocks, signs = [], []
    for r, (module, cells) in enumerate(rows):
        z = -2 - r * ROW
        blocks.append({"x": -4, "y": FLOOR + 1, "z": z, "block": "minecraft:standing_sign",
                       "metadata": 8})
        text = 'Text1:"{\\"text\\":\\"%s\\"}",Text2:"{\\"text\\":\\"%d states\\"}"' % (
            module, len(cells))
        signs.append({"x": -4, "y": FLOOR + 1, "z": z, "nbt": "{%s}" % text})
        for i, (name, meta) in enumerate(cells):
            x = i * STEP
            blocks.append({"x": x, "y": FLOOR, "z": z, "block": "minecraft:stone",
                           "metadata": 0})
            blocks.append({"x": x, "y": FLOOR + 1, "z": z, "block": "csm:" + name,
                           "metadata": meta})
    r = o.call("server_set_blocks", instance=server, mode="list", blocks=blocks, load=True)
    done = r.get("written", 0) + r.get("unchanged", 0)
    print("placed %d of %d blocks" % (done, len(blocks)))
    o.call("server_set_blocks", instance=server, mode="list", blocks=signs, pairTwoPart=False,
           load=True)
    for module, cells in rows:
        print("%-12s %3d states: %s" % (module, len(cells),
                                         " ".join(sorted({n for n, _ in cells}))))
    o.call("server_run_command", instance=server,
           command="/tp %s %.1f %d 4.5 180 10" % (player, width / 2, FLOOR + 1))
    o.close()
    return 0 if done >= len(blocks) else 1


if __name__ == "__main__":
    sys.exit(main())
