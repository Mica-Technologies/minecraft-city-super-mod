#!/usr/bin/env python3
"""Every asset the folding mall grilles ship (#426).

    python dev-env-utils/scripts/gen_folding_grilles.py
    python dev-env-utils/scripts/gen_folding_grilles.py --check
    python dev-env-utils/scripts/gen_folding_grilles.py --fragments   # lang lines to paste

Two classes, each constructed by registry name in three finishes (aluminium, bronze, white):
BlockFoldingGrille, the grille itself, placed a block at a time along its track like a fence --
straight, or round a corner as a quarter circle -- and stacked to the opening's height; and
BlockFoldingGrillePocket, the stacking pocket at one end of the run (it folds away to one side) or
at both (it parts in the middle, a half into each).

A grille block is drawn along the middle of its cell. A straight one is drawn running east-west
(shape x) and turned a quarter for north-south (shape z); a corner (shape ne, es, sw, wn: the two
sides it joins) is an arc of radius half a block round the corner of the cell between them, drawn
for ne and turned for the others. JSON elements turn only in 22.5-degree steps, so the arcs are
OBJ models. The track is drawn along the top of the top course (up = false); the lead post at a
free end of a closed grille (end_lo, end_hi: the west / north and east / south ends).

TileEntityFoldingGrilleRenderer draws a half while it folds or unfolds, along the same centre line
these models use, with one grille texture per block of the half -- squeezed together as it folds
-- so the last frame of a move is the models that replace it. The constants that must agree are
marked SHARED below.
"""

import argparse
import math
import os
import sys

from PIL import Image

import gen_cmu
import gen_garage_doors as gd
import gen_logistics
import gen_scaffold as sc
import model_depth  # noqa: E402

REPO = sc.REPO
MODULE = sc.MODULE
TEX_DIR = os.path.join(MODULE, "textures", "blocks", "garage")
MODEL_DIR = os.path.join(MODULE, "models", "block", "garage")
STATE_DIR = sc.STATE_DIR
TEX_REF = "csm:blocks/garage/%s"
MODEL_REF = "csm:garage/%s"

# finish -> (RGB, the finish's name in each language). Order is creative order.
FINISHES = {
    "aluminium": ((186, 190, 194), ("Aluminium", "Aluminio", "Aluminium", "Aluminium")),
    "bronze": ((118, 88, 56), ("Bronze", "Bronce", "Bronze", "Brons")),
    "white": ((232, 232, 228), ("White", "Blanca", "Weiß", "Vit")),
}
GRILLE_NAMES = ("Folding Grille (%s)", "Reja Plegable (%s)", "Scherengitter (%s)",
                "Vikgaller (%s)")
POCKET_NAMES = ("Folding Grille Pocket (%s)", "Cajón de Reja Plegable (%s)",
                "Scherengitter-Parkfach (%s)", "Vikgallerfack (%s)")

# SHARED with BlockFoldingGrille and TileEntityFoldingGrilleRenderer, in pixels.
PANEL_HALF = 0.25      # half the grille's thickness about the centre line (z 8)
TOP = 14.5             # the top course's grille stops under the track
TRACK_HALF = 1.25      # half the track's width
POST = (1.5, 1.0)      # the lead post: along the run, half across it
POCKET_HALF = 4.5      # half the pocket's width across the run
ARC_STEPS = 6          # segments in a corner's quarter circle, SHARED with the renderer

# --------------------------------------------------------------------------------------------
# Textures
# --------------------------------------------------------------------------------------------

_shift = gd._shift
_canvas = gd._canvas


def grille(rgb):
    """The folding grille: a pair of channel pickets every eight pixels, joined by the lazy-tong
    lattice between them; open everywhere else (cutout)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            if x % 8 == 0:
                px[x, y] = _shift(rgb, 14)
            elif x % 8 == 1:
                px[x, y] = _shift(rgb, -16)
            elif (x + y) % 8 == 4 or (x - y) % 8 == 4:
                px[x, y] = _shift(rgb, -4)
    return img


def post(rgb, seed):
    """The lead post and the track: the finish, a lit edge down one side."""
    img, px, _ = _canvas(seed, rgb, 2)
    for y in range(16):
        px[0, y] = _shift(rgb, 16)
        px[15, y] = _shift(rgb, -18)
    return img


def pocket_side(rgb, seed):
    """A pocket's side and ends: a panel with a seam at each edge and a lock cylinder."""
    img, px, _ = _canvas(seed, rgb, 2)
    for y in range(16):
        px[0, y] = _shift(rgb, -20)
        px[15, y] = _shift(rgb, -20)
    for x, y in ((12, 7), (12, 8)):
        px[x, y] = _shift(rgb, -60)
    return img


def pocket_mouth(rgb, seed):
    """A pocket's mouth: its frame round the dark slot the grille folds into, the folded pickets
    showing in it."""
    img, px, _ = _canvas(seed, rgb, 2)
    for y in range(16):
        for x in range(4, 12):
            px[x, y] = _shift((28, 28, 30), 30 if x % 2 == 0 else 0)
    return img


def textures():
    out = {}
    for i, (f, (rgb, _)) in enumerate(FINISHES.items()):
        out["folding_grille_" + f] = grille(rgb)
        out["folding_grille_%s_post" % f] = post(rgb, 20261860 + i)
        out["folding_grille_pocket_" + f] = pocket_side(rgb, 20261870 + i)
        out["folding_grille_pocket_%s_mouth" % f] = pocket_mouth(rgb, 20261880 + i)
    return out


def _t(name):
    return TEX_REF % name

# --------------------------------------------------------------------------------------------
# JSON models: a straight block runs east-west along z 8
# --------------------------------------------------------------------------------------------


box = sc._box
mirror_x = sc._mirror_x


def panel(top):
    return [box(0, 0, 8 - PANEL_HALF, 16, TOP if top else 16, 8 + PANEL_HALF, "#grille",
                faces=("north", "south"))]


def track():
    return [box(0, TOP, 8 - TRACK_HALF, 16, 16, 8 + TRACK_HALF, "#post")]


def lead_post(top):
    """The lead post at the west end (lo); mirrored for the east."""
    return [box(0, 0, 8 - POST[1], POST[0], TOP if top else 16, 8 + POST[1], "#post")]


def pocket():
    """The pocket, its mouth to the north, where the run goes in along x 8."""
    el = box(8 - POCKET_HALF, 0, 0, 8 + POCKET_HALF, 16, 16, "#side")
    el["faces"]["north"]["texture"] = "#mouth"
    return [el]


def _model(elements, textures, parent=None):
    t = dict(textures)
    t["particle"] = next(iter(textures.values()))
    m = {"textures": t, "elements": elements}
    if parent:
        m = {"parent": parent, **m}
    return m


def models():
    out = {}
    for f in FINISHES:
        g = {"grille": _t("folding_grille_" + f)}
        p = {"post": _t("folding_grille_%s_post" % f)}
        name = "folding_grille_" + f
        out[name + "_panel"] = _model(panel(False), g)
        out[name + "_panel_top"] = _model(panel(True), g)
        out[name + "_track"] = _model(track(), p)
        out[name + "_post_lo"] = _model(lead_post(False), p)
        out[name + "_post_lo_top"] = _model(lead_post(True), p)
        out[name + "_post_hi"] = _model(mirror_x(lead_post(False)), p)
        out[name + "_post_hi_top"] = _model(mirror_x(lead_post(True)), p)
        out[name + "_inventory"] = _model(
            panel(True) + track() + lead_post(True) + mirror_x(lead_post(True)), {**g, **p},
            "block/block")
        pk = {"side": _t("folding_grille_pocket_" + f),
              "mouth": _t("folding_grille_pocket_%s_mouth" % f)}
        out["folding_grille_pocket_" + f] = _model(pocket(), pk, "block/block")
    return out

# --------------------------------------------------------------------------------------------
# OBJ models: a corner's quarter circle, drawn for ne (round the cell's north-east corner)
# --------------------------------------------------------------------------------------------


def arc(r):
    """Points (x, z) in block units on the quarter circle of radius {r} round the north-east
    corner (1, 0), from the north side to the east side. SHARED with the renderer's corner."""
    pts = []
    for i in range(ARC_STEPS + 1):
        a = math.pi - (math.pi / 2) * i / ARC_STEPS
        pts.append((1 + r * math.cos(a), r * math.sin(a)))
    return pts


def corner_panel_obj(f, top):
    o = gd.Obj("folding_grille_" + f)
    y1 = (TOP if top else 16) / 16
    v_top = 1 - y1
    for r, out in ((0.5 + PANEL_HALF / 16, 1), (0.5 - PANEL_HALF / 16, -1)):
        pts = arc(r)
        for i in range(ARC_STEPS):
            (xa, za), (xb, zb) = pts[i], pts[i + 1]
            ua, ub = i / ARC_STEPS, (i + 1) / ARC_STEPS
            # outward from the corner for the outer face, toward it for the inner
            mx, mz = (xa + xb) / 2 - 1, (za + zb) / 2
            o.quad("grille", [(xa, 0, za), (xb, 0, zb), (xb, y1, zb), (xa, y1, za)],
                   [(ua, 1), (ub, 1), (ub, v_top), (ua, v_top)], (mx * out, 0, mz * out))
    return o


def corner_track_obj(f):
    o = gd.Obj("folding_grille_" + f)
    y0, y1 = TOP / 16, 1.0
    outer, inner = arc(0.5 + TRACK_HALF / 16), arc(0.5 - TRACK_HALF / 16)
    for i in range(ARC_STEPS):
        ua, ub = i / ARC_STEPS, (i + 1) / ARC_STEPS
        uv = [(ua, 0), (ub, 0), (ub, 1), (ua, 1)]
        (oa, ob), (ia, ib) = (outer[i], outer[i + 1]), (inner[i], inner[i + 1])
        for y, n in ((y1, 1), (y0, -1)):
            o.quad("post", [(oa[0], y, oa[1]), (ob[0], y, ob[1]), (ib[0], y, ib[1]),
                            (ia[0], y, ia[1])], uv, (0, n, 0))
        for (a, b), out in (((oa, ob), 1), ((ia, ib), -1)):
            mx, mz = (a[0] + b[0]) / 2 - 1, (a[1] + b[1]) / 2
            o.quad("post", [(a[0], y0, a[1]), (b[0], y0, b[1]), (b[0], y1, b[1]),
                            (a[0], y1, a[1])], [(ua, 1), (ub, 1), (ub, 0.9), (ua, 0.9)],
                   (mx * out, 0, mz * out))
    return o


def obj_files():
    out = {}
    for f in FINISHES:
        out["folding_grille_%s.mtl" % f] = gd.mtl([("grille", "folding_grille_" + f),
                                                   ("post", "folding_grille_%s_post" % f)])
        out["folding_grille_%s_corner.obj" % f] = corner_panel_obj(f, False).text("corner")
        out["folding_grille_%s_corner_top.obj" % f] = corner_panel_obj(f, True).text("corner")
        out["folding_grille_%s_corner_track.obj" % f] = corner_track_obj(f).text("track")
    return out

# --------------------------------------------------------------------------------------------
# Blockstates
# --------------------------------------------------------------------------------------------

STRAIGHT = (("x", 0), ("z", 90))
CORNERS = (("ne", 0), ("es", 90), ("sw", 180), ("wn", 270))


def grille_state(f):
    name = "folding_grille_" + f
    parts = []

    def add(when, model, rot):
        a = {"model": MODEL_REF % model}
        if rot:
            a["y"] = rot
        parts.append({"when": when, "apply": a})

    for shape, rot in STRAIGHT:
        add({"shape": shape, "motion": "closed", "up": "true"}, name + "_panel", rot)
        add({"shape": shape, "motion": "closed", "up": "false"}, name + "_panel_top", rot)
        add({"shape": shape, "up": "false"}, name + "_track", rot)
        for end in ("lo", "hi"):
            add({"shape": shape, "motion": "closed", "end_" + end: "true", "up": "true"},
                "%s_post_%s" % (name, end), rot)
            add({"shape": shape, "motion": "closed", "end_" + end: "true", "up": "false"},
                "%s_post_%s_top" % (name, end), rot)
    for shape, rot in CORNERS:
        add({"shape": shape, "motion": "closed", "up": "true"}, name + "_corner.obj", rot)
        add({"shape": shape, "motion": "closed", "up": "false"}, name + "_corner_top.obj", rot)
        add({"shape": shape, "up": "false"}, name + "_corner_track.obj", rot)
    return {"variants": {"inventory": {"model": MODEL_REF % (name + "_inventory")}},
            "multipart": parts}


def pocket_state(f):
    name = "folding_grille_pocket_" + f
    variants = {"inventory": {"model": MODEL_REF % name}}
    for side, rot in gd.SIDES:
        for moving in ("false", "true"):
            v = {"model": MODEL_REF % name}
            if rot:
                v["y"] = rot
            variants["facing=%s,moving=%s" % (side, moving)] = v
    return {"variants": variants}


def blockstates():
    out = {}
    for f in FINISHES:
        out["folding_grille_" + f] = grille_state(f)
        out["folding_grille_pocket_" + f] = pocket_state(f)
    return out

# --------------------------------------------------------------------------------------------
# Writing
# --------------------------------------------------------------------------------------------


def write_all(tex_dir, model_dir, state_dir):
    written = []
    os.makedirs(tex_dir, exist_ok=True)
    os.makedirs(model_dir, exist_ok=True)
    for name, img in sorted(textures().items()):
        img.save(os.path.join(tex_dir, name + ".png"))
        written.append(("tex", name + ".png"))
    for name, body in sorted(models().items()):
        gen_cmu._write_json(os.path.join(model_dir, name + ".json"), body)
        written.append(("model", name + ".json"))
    for name, text in sorted(obj_files().items()):
        with open(os.path.join(model_dir, name), "w", encoding="utf-8", newline="\n") as fh:
            fh.write(text)
        written.append(("model", name))
    for name, body in sorted(blockstates().items()):
        gen_cmu._write_json(os.path.join(state_dir, name + ".json"), body)
        written.append(("state", name + ".json"))
    model_depth.separate_dirs([(tex_dir, TEX_DIR), (model_dir, MODEL_DIR), (state_dir, STATE_DIR)],
                              written, gen_cmu._write_json)
    return written


LANGS = gen_cmu.LANGS

MESSAGES = {
    "gui.csm.folding_grille.no_pocket": (
        "This grille has no pocket to fold into: put one at an end of its track",
        "Esta reja no tiene cajón donde plegarse: pon uno en un extremo de su guía",
        "Dieses Gitter hat kein Parkfach: eines an ein Ende seiner Schiene setzen",
        "Gallret har inget fack att vikas in i: sätt ett i ena änden av skenan"),
}


def lang_entries():
    out = []
    for f, (_, names) in FINISHES.items():
        out.append(("tile.folding_grille_%s.name" % f,
                    dict(zip(LANGS, (fmt % n for fmt, n in zip(GRILLE_NAMES, names))))))
    for f, (_, names) in FINISHES.items():
        out.append(("tile.folding_grille_pocket_%s.name" % f,
                    dict(zip(LANGS, (fmt % n for fmt, n in zip(POCKET_NAMES, names))))))
    out += [(key, dict(zip(LANGS, names))) for key, names in MESSAGES.items()]
    return out


def fragments():
    lines = ["# lang lines, one per language file under assets/csm/lang/", ""]
    for lang in LANGS:
        lines.append("## " + lang)
        for key, names in lang_entries():
            lines.append("%s=%s" % (key, names[lang]))
        lines.append("")
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true",
                    help="write nothing; exit 1 if the tree differs from what would be generated")
    ap.add_argument("--fragments", action="store_true", help="print the lang lines and exit")
    args = ap.parse_args()
    if args.fragments:
        print(fragments())
        return 0
    roots = {"tex": TEX_DIR, "model": MODEL_DIR, "state": STATE_DIR}
    if args.check:
        return gen_logistics.check("folding grille", write_all, roots)
    written = write_all(TEX_DIR, MODEL_DIR, STATE_DIR)
    print("Wrote %d folding grille files" % len(written))
    return 0


if __name__ == "__main__":
    sys.exit(main())
