#!/usr/bin/env python3
"""Every asset the construction site's earthworks ship.

    python dev-env-utils/scripts/gen_earthworks.py
    python dev-env-utils/scripts/gen_earthworks.py --check
    python dev-env-utils/scripts/gen_earthworks.py --fragments   # lang lines to paste

Five blocks:

- the trench plate (BlockTrenchPlate), the steel road plate laid over an open trench. Plates side
  by side draw as one plate: the raised edge bar runs only along a side with no plate beside it;
- the trench box (BlockTrenchBox), two steel side panels held apart by spreader pipes, drawn
  running along x and turned by the blockstate. Boxes end to end, stacked and side by side are one
  box: a side joined by another box has no panel and its spreader runs on through, so a box is as
  wide as it is built; the top rail and lifting lugs go on the top course only;
- soil, gravel and sand stockpiles (BlockStockpile), eight layers like vanilla snow, so a heap is
  shaped by hand.

The element helpers are gen_scaffold's, with fitted UVs.
"""

import random
import sys

from PIL import Image

import gen_cmu
import gen_scaffold as sc
from gen_common import lang_lines, offset as _shift, textured_model as _model
import gen_cli

REPO = sc.REPO
TEX_DIR = sc.TEX_DIR
MODEL_DIR = sc.MODEL_DIR
STATE_DIR = sc.STATE_DIR
TEX_REF = sc.TEX_REF
MODEL_REF = sc.MODEL_REF

# Registry name -> name in each language. Order is creative order.
BLOCKS = {
    "trench_plate": ("Trench Plate", "Placa de Zanja", "Grabenabdeckplatte", "Körplåt"),
    "trench_box": ("Trench Box", "Caja de Entibación", "Grabenverbaubox", "Schaktlåda"),
    "stockpile_soil": ("Soil Stockpile", "Acopio de Tierra", "Erdhaufen", "Jordhög"),
    "stockpile_gravel": ("Gravel Stockpile", "Acopio de Grava", "Kieshaufen", "Grushög"),
    "stockpile_sand": ("Sand Stockpile", "Acopio de Arena", "Sandhaufen", "Sandhög"),
}
STOCKPILES = ("soil", "gravel", "sand")


# --------------------------------------------------------------------------------------------
# Textures
# --------------------------------------------------------------------------------------------

def plate_texture():
    """A trench plate: dark mill-scaled steel, polished lighter in streaks where tyres run over it
    and flecked with rust."""
    rng = random.Random(20261301)
    streak = [rng.uniform(-4, 10) if rng.random() < 0.4 else 0 for _ in range(16)]
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift((88, 90, 92), streak[y] + rng.uniform(-6, 6))
    # A few dull rust flecks only: bright ones repeat block to block as an obvious pattern.
    for _ in range(4):
        px[rng.randrange(16), rng.randrange(16)] = _shift((104, 86, 72), rng.uniform(-6, 6))
    return img


def panel_texture():
    """A trench box panel: painted steel, grey-blue, with a weld seam across it every half block
    and the odd scrape through the paint."""
    rng = random.Random(20261302)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        seam = -22 if y % 8 == 0 else 0
        for x in range(16):
            px[x, y] = _shift((78, 90, 102), seam + rng.uniform(-5, 5))
    for _ in range(6):
        px[rng.randrange(16), rng.randrange(16)] = _shift((128, 104, 84), rng.uniform(-8, 8))
    return img


def spreader_texture():
    """A spreader: a safety-orange steel pipe, lit down its middle."""
    rng = random.Random(20261303)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = abs(y - 7.5) / 7.5
            px[x, y] = _shift((214, 104, 36), 16 - 44 * d * d + rng.uniform(-4, 4))
    return img


def soil_texture():
    """Excavated soil: darker and redder than grass-top dirt, with clods and the odd stone."""
    rng = random.Random(20261311)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift((104, 76, 54), rng.uniform(-12, 12))
    for _ in range(10):
        x, y = rng.randrange(16), rng.randrange(16)
        px[x, y] = _shift((74, 54, 38), rng.uniform(-6, 6))
        px[(x + 1) % 16, y] = _shift((82, 60, 42), rng.uniform(-6, 6))
    for _ in range(5):
        px[rng.randrange(16), rng.randrange(16)] = _shift((132, 128, 120), rng.uniform(-10, 10))
    return img


def gravel_texture():
    """Crushed-stone gravel: angular grey chips, each a two-by-two of light over dark, which reads
    as crushed aggregate rather than vanilla's rounded pebbles."""
    rng = random.Random(20261312)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift((96, 96, 94), rng.uniform(-8, 8))
    for _ in range(34):
        x, y = rng.randrange(16), rng.randrange(16)
        base = rng.uniform(-14, 34)
        px[x, y] = _shift((140, 138, 134), base + 12)
        px[(x + 1) % 16, y] = _shift((140, 138, 134), base)
        px[x, (y + 1) % 16] = _shift((140, 138, 134), base - 26)
    return img


def sand_texture():
    """Washed construction sand: warmer and a little more orange than vanilla sand, fine-grained."""
    rng = random.Random(20261313)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift((204, 172, 120), rng.uniform(-10, 10))
    for _ in range(12):
        px[rng.randrange(16), rng.randrange(16)] = _shift((170, 138, 92), rng.uniform(-6, 6))
    return img


TEXTURES = {"trench_plate": plate_texture, "trench_panel": panel_texture,
            "trench_spreader": spreader_texture, "stockpile_soil": soil_texture,
            "stockpile_gravel": gravel_texture, "stockpile_sand": sand_texture}


# --------------------------------------------------------------------------------------------
# Geometry
# --------------------------------------------------------------------------------------------

box = sc._box
FACES = sc.FACES
PLATE_TOP = 1.0       # the plate is a sixteenth thick
EDGE_TOP = 1.25       # the edge bar stands a quarter pixel proud of it
EDGE_WIDTH = 1.0


def plate_body():
    """The plate's top and underside only; its sides come with the edge bars, and only where a
    side is open."""
    return [box(0, 0, 0, 16, PLATE_TOP, 16, "#plate", faces=("up", "down"))]


def plate_edge():
    """The edge bar along the north side, with the plate's side face under it."""
    return [box(0, 0, 0, 16, EDGE_TOP, EDGE_WIDTH, "#plate",
                faces=("north", "south", "east", "west", "up"))]


PANEL = 1.5           # side panel thickness


SPREADER_Y = 12.0
COLLAR = (PANEL + 0.6, PANEL + 1.6)   # the collar where a spreader meets its panel, north side


def _pipe(z0, z1):
    """A length of spreader pipe across the box; no end faces, since its ends always meet a
    collar or the next length."""
    y = SPREADER_Y
    return box(7.2, y - 0.8, z0, 8.8, y + 0.8, z1, "#spreader",
               faces=("up", "down", "east", "west"))


def trench_box_core():
    """The middle of the spreader pipe, between where the two collars would be. Always drawn."""
    return [_pipe(COLLAR[1], 16 - COLLAR[1])]


def trench_box_side():
    """A side panel on the north side, its stiffener rib, and the collar where the spreader meets
    it. The blockstate turns it onto the south side."""
    y = SPREADER_Y
    return [box(0, 0, 0, 16, 16, PANEL, "#panel"),
            box(7, 0, PANEL, 9, 16, PANEL + 0.6, "#panel"),
            box(6.8, y - 1.2, COLLAR[0], 9.2, y + 1.2, COLLAR[1], "#spreader")]


def trench_box_join():
    """Where another box joins on the north side: no panel, the spreader running on through."""
    return [_pipe(0, COLLAR[1])]


def trench_box_top():
    """The top course's rail along the north panel, and its lifting lug."""
    return [box(0, 16, -0.25, 16, 16.75, PANEL + 0.25, "#panel"),
            box(6.5, 16.75, 0.25, 9.5, 18.25, PANEL - 0.25, "#panel")]


def stockpile(layers):
    """A pile {layers} eighths of a block high. Faces that lie on the cell's boundary cull against
    a solid neighbour; the top of a partial pile never does."""
    el = box(0, 0, 0, 16, 2 * layers, 16, "#all")
    for face in FACES:
        if face != "up" or layers == 8:
            el["faces"][face]["cullface"] = face
    return [el]


# --------------------------------------------------------------------------------------------
# Models and blockstates
# --------------------------------------------------------------------------------------------

PLATE_TEX = {"plate": TEX_REF % "trench_plate"}
BOX_TEX = {"panel": TEX_REF % "trench_panel", "spreader": TEX_REF % "trench_spreader"}


def _turned(elements, quarter):
    """The elements turned {quarter} quarter-turns clockwise seen from above, for an inventory
    model that needs every edge bar at once (a blockstate does this with its y rotation)."""
    out = []
    for el in elements:
        f, t = el["from"], el["to"]
        x0, z0, x1, z1 = f[0], f[2], t[0], t[2]
        for _ in range(quarter):
            x0, z0, x1, z1 = 16 - z1, x0, 16 - z0, x1
        faces = tuple(el["faces"].keys())
        turned = {"north": "east", "east": "south", "south": "west", "west": "north",
                  "up": "up", "down": "down"}
        for _ in range(quarter):
            faces = tuple(turned[x] for x in faces)
        out.append(box(x0, f[1], z0, x1, t[1], z1, next(iter(el["faces"].values()))["texture"],
                       faces=faces))
    return out


def models():
    out = {"trench_plate_body": _model(plate_body(), PLATE_TEX, "plate"),
           "trench_plate_edge": _model(plate_edge(), PLATE_TEX, "plate")}
    edges = []
    for q in range(4):
        edges += _turned(plate_edge(), q)
    out["trench_plate_inventory"] = _model(plate_body() + edges, PLATE_TEX, "plate",
                                           parent="block/block")
    out["trench_box_core"] = _model(trench_box_core(), BOX_TEX, "panel")
    out["trench_box_side"] = _model(trench_box_side(), BOX_TEX, "panel")
    out["trench_box_join"] = _model(trench_box_join(), BOX_TEX, "panel")
    out["trench_box_top"] = _model(trench_box_top(), BOX_TEX, "panel")
    lone = (trench_box_core() + trench_box_side() + _turned(trench_box_side(), 2)
            + trench_box_top() + _turned(trench_box_top(), 2))
    out["trench_box_inventory"] = _model(lone, BOX_TEX, "panel", parent="block/block")
    for mat in STOCKPILES:
        tex = {"all": TEX_REF % ("stockpile_" + mat)}
        for k in range(1, 9):
            out["stockpile_%s_%d" % (mat, k)] = _model(stockpile(k), tex, "all",
                                                       parent="block/block")
    return out


def _ref(model):
    return MODEL_REF % model


# The edge bar model is drawn on the north side; the y rotation that turns it onto each side.
EDGE_SIDES = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def _box_apply(model, rot):
    a = {"model": _ref(model)}
    if rot:
        a["y"] = rot
    return a


def blockstates():
    out = {}
    parts = [{"apply": {"model": _ref("trench_plate_body")}}]
    for side, rot in EDGE_SIDES:
        apply = {"model": _ref("trench_plate_edge")}
        if rot:
            apply["y"] = rot
        parts.append({"when": {side: "false"}, "apply": apply})
    out["trench_plate"] = {"variants": {"inventory": {"model": _ref("trench_plate_inventory")}},
                           "multipart": parts}
    # A side's panel, or the spreader running on into the box beside it; turned a quarter for a
    # box along z, whose side A is its east.
    parts = []
    for axis, base in (("x", 0), ("z", 90)):
        parts.append({"when": {"axis": axis}, "apply": _box_apply("trench_box_core", base)})
        for side, turn in (("side_a", 0), ("side_b", 180)):
            rot = (base + turn) % 360
            parts.append({"when": {"axis": axis, side: "true"},
                          "apply": _box_apply("trench_box_side", rot)})
            parts.append({"when": {"axis": axis, side: "false"},
                          "apply": _box_apply("trench_box_join", rot)})
            parts.append({"when": {"axis": axis, side: "true", "up": "false"},
                          "apply": _box_apply("trench_box_top", rot)})
    out["trench_box"] = {"variants": {"inventory": {"model": _ref("trench_box_inventory")}},
                         "multipart": parts}
    for mat in STOCKPILES:
        variants = {"layers=%d" % k: {"model": _ref("stockpile_%s_%d" % (mat, k))}
                    for k in range(1, 9)}
        variants["inventory"] = {"model": _ref("stockpile_%s_4" % mat)}
        out["stockpile_" + mat] = {"variants": variants}
    return out


# --------------------------------------------------------------------------------------------
# Writing
# --------------------------------------------------------------------------------------------

def write_all(tex_dir, model_dir, state_dir):
    textures = {name: draw() for name, draw in TEXTURES.items()}
    return gen_cli.write_folders([("tex", tex_dir, TEX_DIR, textures),
                                  ("model", model_dir, MODEL_DIR, models()),
                                  ("state", state_dir, STATE_DIR, blockstates())])


LANGS = gen_cmu.LANGS


def lang_entries():
    return [("tile.%s.name" % name, dict(zip(LANGS, names))) for name, names in BLOCKS.items()]


def fragments():
    return "\n".join(lang_lines(LANGS, lang_entries()))


def main():
    roots = {"tex": TEX_DIR, "model": MODEL_DIR, "state": STATE_DIR}
    return gen_cli.folders_main(__doc__, "earthworks", roots, write_all, fragments)


if __name__ == "__main__":
    sys.exit(main())
