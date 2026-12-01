#!/usr/bin/env python3
"""
Generates the traffic signal pole-top mount (tlpm*): its models, one per pole width and stub
position, and the five colour blockstates that choose between them.

WHAT IT IS
----------
A slip fitter that sits on top of a vertical traffic pole and carries a signal head: a round cap
over the pole's end, a sleeve that grips the top of the pole, and a stub rising into the bottom
of the head. Placed in the cell above the pole's top, with the head in the cell above it.

WHY GENERATED
-------------
The mount was one hand-made model cut for the 12-across pole, so on the 8-across thin pole and the
6-across pedestal pole its sleeve stood a pixel or two clear of the tube all round (CSM's poles:
CsmPoleFit). And its stub stood at the back edge of the cell, where a head bolts its rear bracket,
so the head sat behind the pole rather than on it -- a real pedestal signal stands with the pole
going up into the middle of its underside.

So the mount is drawn in two variables, both resolved from the world in the block's actual state
(BlockSignalPoleTopMount), never stored:

  * polefit (large / thin / pedestal): the pole BELOW it, sizing the cap and sleeve to that tube;
  * centred (true / false): whether a signal head stands on it. A head moves forward onto the
    pole when it does (TileEntityTrafficSignalHead#getPoleTopForward), so the stub stands in the
    middle of the cell to meet it; anything else on the mount keeps the stub at the back, where
    it always was.

The cap and sleeve are round, so they are drawn upright whatever the block's facing (a mount once
placed facing up or down lay on its side); only the rear stub turns with the facing.

It also writes the signal cluster pedestal mount's (signal_cluster_pedestal) blockstate and item
icon. That block is drawn entirely by its renderer (TileEntitySignalClusterPedestalRenderer): its
world model is the hidden one, and the icon is a pole with a top bar, two drops and a lower bar.

Run:  python dev-env-utils/scripts/gen_signal_pole_mount.py [--check]
"""

import argparse
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402

ROADS = layout.owner_of_folder("trafficaccessories")
MODEL_DIR = "models/block/trafficaccessories/shared_models"
MODEL_PREFIX = "csm:trafficaccessories/shared_models"
BASE = "trafficsignalpolemount"

# Pole tube radius (CsmPoleFit), in pixels: the cap covers the tube's end, the sleeve hugs it.
FITS = {"large": 6.0, "thin": 4.0, "pedestal": 3.0}
SLEEVE = 1.0          # sleeve wall thickness
CAP_Y = (-0.7, 0.3)   # the cap over the pole's end, just below the cell's floor
SLEEVE_Y = (-5.7, 0.3)
STUB_Y = (0.3, 9.3)   # up into the underside of the head in the cell above
STUB_HALF = 0.8       # 1.6 across: the rear stub, as the hand-made model had it
COLLAR = 2.5          # the centred slip-fitter collar's radius, rising into the head's housing
HALF_SIDE = math.tan(math.radians(11.25))  # half a 16-gon side, per unit of radius

COLOURS = {
    "tlpmblack": "csm:blocks/trafficsignals/shared_textures/metal_black",
    "tlpmsilver": "csm:blocks/trafficsignals/shared_textures/metal_silver",
    "tlpmtan": "csm:blocks/trafficaccessories/shared_textures/metal_mattetan",
    "tlpmwhite": "csm:blocks/trafficsignals/shared_textures/metal_mattewhite",
    "tlpmunpainted": "csm:blocks/trafficsignals/shared_textures/metal_white",
}
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270, "up": 0, "down": 0}

# The original model's faces: the whole swatch on every side, as Blockbench left it.
FACES = {
    "north": {"uv": [16, 0, 0, 16], "texture": "#0"},
    "east": {"uv": [0, 16, 16, 0], "rotation": 270, "texture": "#0"},
    "south": {"uv": [16, 0, 0, 16], "rotation": 180, "texture": "#0"},
    "west": {"uv": [0, 16, 16, 0], "rotation": 90, "texture": "#0"},
    "up": {"uv": [0, 16, 16, 0], "rotation": 180, "texture": "#0"},
    "down": {"uv": [0, 16, 16, 0], "texture": "#0"},
}


def r6(v):
    return round(v, 5)


def box(frm, to, angle=0.0):
    return {"from": [r6(c) for c in frm], "to": [r6(c) for c in to],
            "rotation": {"angle": angle, "axis": "y", "origin": [8, -8.7, 8]},
            "faces": json.loads(json.dumps(FACES))}


def sixteen_gon(radius, y0, y1):
    """A solid 16-sided disc: eight bars through the centre, at every 22.5 degrees (Minecraft
    turns an element at most 45 degrees, so half the bars run along z and half along x)."""
    hw = radius * HALF_SIDE
    out = []
    for a in (-45, -22.5, 0, 22.5, 45):
        out.append(box((8 - hw, y0, 8 - radius), (8 + hw, y1, 8 + radius), a))
    for a in (-22.5, 0, 22.5):
        out.append(box((8 - radius, y0, 8 - hw), (8 + radius, y1, 8 + hw), a))
    return out


def sleeve(inner, y0, y1):
    """A 16-sided ring of plates from ``inner`` to ``inner + SLEEVE``."""
    outer = inner + SLEEVE
    hw = outer * HALF_SIDE
    out = []
    for a in (-45, -22.5, 0, 22.5, 45):
        out.append(box((8 - hw, y0, 8 - outer), (8 + hw, y1, 8 - inner), a))
        out.append(box((8 - hw, y0, 8 + inner), (8 + hw, y1, 8 + outer), a))
    for a in (-22.5, 0, 22.5):
        out.append(box((8 - outer, y0, 8 - hw), (8 - inner, y1, 8 + hw), a))
        out.append(box((8 + inner, y0, 8 - hw), (8 + outer, y1, 8 + hw), a))
    return out


def stub(radius, centred):
    """The part that meets the head: a round collar up the middle into the housing's underside
    when a head stands on the mount, else the old flat stub at the back."""
    if centred:
        return sixteen_gon(min(COLLAR, radius), *STUB_Y)
    # At the back (+z, the model faces north): on the cap's rim, as the large one always was
    # (z 13..14.5 for the 6-radius cap).
    z0 = 8 + radius - 1.0
    return [box((8 - STUB_HALF, STUB_Y[0], z0), (8 + STUB_HALF, STUB_Y[1], z0 + 1.5))]


def model(fit, centred):
    r = FITS[fit]
    elements = sixteen_gon(r, *CAP_Y) + sleeve(r, *SLEEVE_Y) + stub(r, centred)
    return {
        "credit": "Generated by dev-env-utils/scripts/gen_signal_pole_mount.py -- do not edit",
        "textures": {"0": "#all", "particle": "#all"},
        "elements": elements,
        "display": {"gui": {"rotation": [27, -180, 17], "translation": [1.75, 3.5, 0],
                            "scale": [0.6, 0.6, 0.6]}},
    }


def model_name(fit, centred):
    return "%s_%s_%s" % (BASE, fit, "centred" if centred else "rear")


def blockstate(texture):
    variants = {}
    for facing, yrot in sorted(FACINGS.items()):
        for fit in FITS:
            for centred in (False, True):
                key = "centred=%s,facing=%s,polefit=%s" % (str(centred).lower(), facing, fit)
                v = {"model": "%s/%s" % (MODEL_PREFIX, model_name(fit, centred))}
                # Only the back stub has a direction; a centred mount is symmetric.
                if not centred and yrot:
                    v["y"] = yrot
                variants[key] = [v]
    variants["inventory"] = [{"model": "%s/%s" % (MODEL_PREFIX, model_name("large", False))}]
    return {
        "forge_marker": 1,
        "defaults": {"textures": {"all": texture, "particle": texture, "0": texture}},
        "variants": variants,
    }


CLUSTER = "signal_cluster_pedestal"
CLUSTER_TEXTURE = "csm:blocks/trafficaccessories/shared_textures/signalbody"


def cluster_icon():
    """The item icon: a pole, a top bar with a drop at each end, and a lower bar."""
    parts = [
        ((7, 0, 7), (9, 15, 9)),          # the pole
        ((1.5, 13.5, 7.25), (14.5, 15, 8.75)),  # the top bar
        ((2, 10, 7.4), (3.2, 13.5, 8.6)),     # the drops
        ((12.8, 10, 7.4), (14, 13.5, 8.6)),
        ((2, 3, 7.5), (14, 4.2, 8.5)),        # the lower bar
    ]
    return {
        "credit": "Generated by dev-env-utils/scripts/gen_signal_pole_mount.py -- do not edit",
        "parent": "block/block",
        "textures": {"0": "#all", "particle": "#all"},
        "elements": [{"from": list(f), "to": list(to),
                      "faces": {face: {"texture": "#0"} for face in
                                ("north", "east", "south", "west", "up", "down")}}
                     for f, to in parts],
    }


def cluster_blockstate():
    return {
        "forge_marker": 1,
        "defaults": {
            "model": "csm:trafficaccessories/shared_models/span_wire_hidden",
            "textures": {"particle": CLUSTER_TEXTURE},
        },
        "variants": {
            "normal": [{}],
            "inventory": [{"model": "%s/%s_icon" % (MODEL_PREFIX, CLUSTER),
                           "textures": {"all": CLUSTER_TEXTURE}}],
        },
    }


def outputs():
    files = {}
    files[MODEL_DIR + "/" + CLUSTER + "_icon.json"] = cluster_icon()
    files["blockstates/%s.json" % CLUSTER] = cluster_blockstate()
    for fit in FITS:
        for centred in (False, True):
            files[MODEL_DIR + "/" + model_name(fit, centred) + ".json"] = model(fit, centred)
    for block, texture in COLOURS.items():
        files["blockstates/%s.json" % block] = blockstate(texture)
    return {rel: (json.dumps(data, indent=2) + "\n").encode("utf-8") for rel, data in files.items()}


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args(argv)
    drift = []
    for rel, data in outputs().items():
        path = layout.asset_for_write(ROADS, rel)
        old = open(path, "rb").read().replace(b"\r\n", b"\n") if os.path.exists(path) else None
        if old == data:
            continue
        if args.check:
            drift.append(rel)
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as fh:
            fh.write(data)
        print("wrote", rel)
    stale = layout.asset_for_write(ROADS, MODEL_DIR + "/" + BASE + ".json")
    if os.path.exists(stale):
        if args.check:
            drift.append(os.path.basename(stale) + " (stale)")
        else:
            os.remove(stale)
            print("removed", os.path.basename(stale))
    if args.check:
        if drift:
            print("gen_signal_pole_mount: out of date:\n  " + "\n  ".join(drift))
            return 1
        print("gen_signal_pole_mount: up to date")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
