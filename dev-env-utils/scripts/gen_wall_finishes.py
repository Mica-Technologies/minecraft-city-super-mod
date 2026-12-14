#!/usr/bin/env python3
"""Every asset the wall finishes and corner guards ship.

    python dev-env-utils/scripts/gen_wall_finishes.py
    python dev-env-utils/scripts/gen_wall_finishes.py --check
    python dev-env-utils/scripts/gen_wall_finishes.py --fragments   # lang and tab lines

Wall finishes (BlockWallFinish, one class constructed by registry name) are thin panels hung on
the face of any wall, as the blinds hang against a window: painted drywall in six colours, ceramic
wall tile, fabric acoustic panels, beadboard and a wood slat wall. Each is drawn here with the wall
to the NORTH (the finish on the wall's south face, its front facing south) and turned by the
blockstate to the way it faces.

Finishes of one kind on the same wall join into one surface, and trim is drawn only where it
belongs: a tile's bullnose cap and a beadboard's chair rail along the top course of the run
(up = false), an edge trim or an acoustic panel's frame at the run's ends (left / right = end,
seen from the room, facing the wall). Paint needs none. In an inside corner the corner cell also
draws the other wall's run on its side (left / right = corner), so a run can turn the corner; where
the corner holds a different finish, the other run reaches into the corner cell up to its face
instead (abut, abut_thin). Round an outside corner, where the same finish hangs on the wall's end
face, the one with the corner on its left draws the column that closes the corner's edge (left =
outer) and the other runs to it as at a join. No two faces in any state share a plane (see the
note above _but).

Corner guards (BlockCornerGuard, by name) are an angle on the outside corner of a wall: one flange
on the wall face the guard hangs on, the other round the corner on the wall's end face -- which is
outside the guard's own cell, so it reaches into the neighbouring one.
"""

import argparse
import os
import random
import sys

from PIL import Image

import gen_cmu
import gen_logistics
import gen_scaffold as sc
import corner_elements as ce  # noqa: E402
import model_depth  # noqa: E402

REPO = sc.REPO
MODULE = sc.MODULE
TEX_DIR = os.path.join(MODULE, "textures", "blocks", "wallfinish")
MODEL_DIR = os.path.join(MODULE, "models", "block", "wallfinish")
STATE_DIR = sc.STATE_DIR
TEX_REF = "csm:blocks/wallfinish/%s"
MODEL_REF = "csm:wallfinish/%s"

# registry name -> (kind, colour, name in each language). Order is creative order.
FINISHES = {
    "wall_paint_white": ("paint", (238, 238, 234), (
        "Painted Drywall (White)", "Pladur Pintado (Blanco)", "Gestrichene Trockenbauwand (Weiß)",
        "Målad Gipsvägg (Vit)")),
    "wall_paint_offwhite": ("paint", (234, 228, 212), (
        "Painted Drywall (Off-White)", "Pladur Pintado (Blanco Roto)",
        "Gestrichene Trockenbauwand (Altweiß)", "Målad Gipsvägg (Bruten Vit)")),
    "wall_paint_greige": ("paint", (196, 188, 174), (
        "Painted Drywall (Greige)", "Pladur Pintado (Greige)",
        "Gestrichene Trockenbauwand (Greige)", "Målad Gipsvägg (Greige)")),
    "wall_paint_grey": ("paint", (186, 188, 190), (
        "Painted Drywall (Light Grey)", "Pladur Pintado (Gris Claro)",
        "Gestrichene Trockenbauwand (Hellgrau)", "Målad Gipsvägg (Ljusgrå)")),
    "wall_paint_blue": ("paint", (182, 200, 214), (
        "Painted Drywall (Pale Blue)", "Pladur Pintado (Azul Pálido)",
        "Gestrichene Trockenbauwand (Hellblau)", "Målad Gipsvägg (Ljusblå)")),
    "wall_paint_sage": ("paint", (170, 184, 160), (
        "Painted Drywall (Sage)", "Pladur Pintado (Salvia)", "Gestrichene Trockenbauwand (Salbei)",
        "Målad Gipsvägg (Salvia)")),
    # Wallpaper hangs as paint does (the same depth, joins and corners), with a printed pattern
    "wall_wallpaper_arrow_navy": ("wallpaper", (36, 50, 82), (
        "Wallpaper (Navy Arrow Print)", "Papel Pintado (Flechas sobre Azul Marino)",
        "Tapete (Pfeilmuster, Marineblau)", "Tapet (Pilmönster, Marinblå)")),
    "wall_tile_subway_white": ("subway", (236, 236, 232), (
        "Ceramic Wall Tile (White Subway)", "Azulejo Cerámico (Metro Blanco)",
        "Keramische Wandfliese (Metro, Weiß)", "Kakel (Vit Tunnelbana)")),
    "wall_tile_subway_green": ("subway", (74, 120, 100), (
        "Ceramic Wall Tile (Green Subway)", "Azulejo Cerámico (Metro Verde)",
        "Keramische Wandfliese (Metro, Grün)", "Kakel (Grön Tunnelbana)")),
    "wall_tile_square_white": ("square", (234, 234, 230), (
        "Ceramic Wall Tile (White Square)", "Azulejo Cerámico (Cuadrado Blanco)",
        "Keramische Wandfliese (Quadrat, Weiß)", "Kakel (Vit Kvadrat)")),
    "wall_acoustic_grey": ("acoustic", (138, 138, 140), (
        "Acoustic Wall Panel (Grey)", "Panel Acústico (Gris)", "Akustikpaneel (Grau)",
        "Akustikpanel (Grå)")),
    "wall_acoustic_blue": ("acoustic", (72, 94, 130), (
        "Acoustic Wall Panel (Blue)", "Panel Acústico (Azul)", "Akustikpaneel (Blau)",
        "Akustikpanel (Blå)")),
    "wall_acoustic_charcoal": ("acoustic", (58, 58, 62), (
        "Acoustic Wall Panel (Charcoal)", "Panel Acústico (Carbón)", "Akustikpaneel (Anthrazit)",
        "Akustikpanel (Koksgrå)")),
    "wall_beadboard_white": ("beadboard", (238, 238, 232), (
        "Beadboard (White)", "Friso Machihembrado (Blanco)", "Profilholz-Täfelung (Weiß)",
        "Pärlspont (Vit)")),
    "wall_slatwall_oak": ("slatwall", (182, 138, 88), (
        "Wood Slat Wall (Oak)", "Pared de Listones (Roble)", "Lamellenwand (Eiche)",
        "Ribbvägg (Ek)")),
}

# Accent wall panels: high-pressure laminate panels with a reveal at every block and a thin
# aluminium trim round the run, wood-look or in a hospital colour. A trimmed kind, as tile is.
ACCENTS = {
    "maple": ((214, 178, 128), True, ("Maple", "Arce", "Ahorn", "Lönn")),
    "walnut": ((122, 86, 58), True, ("Walnut", "Nogal", "Nussbaum", "Valnöt")),
    "teal": ((66, 142, 140), False, ("Teal", "Verde Azulado", "Petrol", "Blågrön")),
    "blue": ((74, 112, 168), False, ("Blue", "Azul", "Blau", "Blå")),
    "green": ((112, 158, 98), False, ("Green", "Verde", "Grün", "Grön")),
    "yellow": ((226, 184, 76), False, ("Yellow", "Amarillo", "Gelb", "Gul")),
}
for _c, (_rgb, _wood, _n) in ACCENTS.items():
    FINISHES["wall_panel_" + _c] = ("panel", _rgb, tuple(
        "%s (%s)" % (h, c) for h, c in zip(
            ("Accent Wall Panel", "Panel de Pared Decorativo", "Akzent-Wandpaneel",
             "Accentväggpanel"), _n)))

GUARDS = {
    "corner_guard_steel": ((190, 194, 198), (
        "Corner Guard (Stainless)", "Guardavivos (Acero Inoxidable)",
        "Kantenschutz (Edelstahl)", "Hörnskydd (Rostfritt)")),
    "corner_guard_white": ((236, 236, 232), (
        "Corner Guard (White Vinyl)", "Guardavivos (Vinilo Blanco)", "Kantenschutz (Weißes Vinyl)",
        "Hörnskydd (Vit Vinyl)")),
}

# --------------------------------------------------------------------------------------------
# Textures
# --------------------------------------------------------------------------------------------

_shift = gen_logistics._shift


def _seed(name):
    return sum(ord(c) * (i + 3) for i, c in enumerate(name))


def _flat(rgb, rng, amount):
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift(rgb, rng.uniform(-amount, amount))
    return img, px


def paint(rgb, rng):
    """Painted drywall: an eggshell finish, the faintest orange-peel."""
    return _flat(rgb, rng, 2.5)[0]


# A wallpaper's print colour, and its motif: an arrow pointing up, as (dx, dy) pixels from its tip
WALLPAPER_INK = (226, 216, 190)
ARROW = ([(0, 0), (-1, 1), (1, 1), (-2, 2), (2, 2)]          # the head
         + [(0, y) for y in range(1, 8)]                     # the shaft
         + [(-1, 7), (1, 7), (-1, 8), (1, 8), (-2, 9), (2, 9)])  # the fletching


def wallpaper(rgb, rng):
    """An arrow print on a paper ground: small cream arrows pointing up in a half-drop repeat,
    four to a 32 px tile (one block), each about a foot tall. The paper has a faint linen
    texture; the print is flat, a shade off in places as a printed ink is."""
    size = 32
    img = Image.new("RGBA", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            px[x, y] = _shift(rgb, rng.uniform(-2.5, 2.5) + (2 if (x + y) % 3 == 0 else 0))
    # Half-drop: the second column of arrows sits half a repeat lower, so the print runs on
    # diagonals and no row of arrows lines up across the wall
    for cx, cy in ((8, 3), (8, 19), (24, 11), (24, 27)):
        for dx, dy in ARROW:
            px[(cx + dx) % size, (cy + dy) % size] = _shift(WALLPAPER_INK, rng.uniform(-6, 3))
    return img


def _grout(rgb):
    return (196, 196, 190) if sum(rgb) > 500 else (206, 206, 200)


def subway(rgb, rng):
    """Subway tile: 3 x 6 in bricks, 8 x 4 px, laid running bond, with grout lines and a lit top
    edge on each tile. The bond repeats every block, so a wall of it has no seam."""
    img, px = _flat(rgb, rng, 2)
    g = _grout(rgb)
    for y in range(16):
        course = y // 4
        off = 4 if course % 2 else 0
        for x in range(16):
            if y % 4 == 3 or (x + off) % 8 == 7:
                px[x, y] = _shift(g, rng.uniform(-2, 2))
            elif y % 4 == 0:
                px[x, y] = _shift(rgb, 10)
    return img


def square(rgb, rng):
    """4 x 4 in square tile: four across a block, a grout line on two edges of each."""
    img, px = _flat(rgb, rng, 2)
    g = _grout(rgb)
    for y in range(16):
        for x in range(16):
            if x % 4 == 3 or y % 4 == 3:
                px[x, y] = _shift(g, rng.uniform(-2, 2))
            elif x % 4 == 0 or y % 4 == 0:
                px[x, y] = _shift(rgb, 8)
    return img


def cap(rgb, rng):
    """A bullnose cap or edge trim: the tile colour, lit along its rounded face."""
    img, px = _flat(rgb, rng, 2)
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift(rgb, 12 - abs(x - 5) * 3 - abs(y - 5) * 0)
    return img


def acoustic(rgb, rng):
    """Fabric over a fibreglass core: an even weave, no pattern to repeat."""
    img, px = _flat(rgb, rng, 5)
    for y in range(0, 16, 2):
        for x in range(0, 16, 2):
            px[x, y] = _shift(rgb, -6 + rng.uniform(-2, 2))
    return img


def frame(rgb, rng):
    """An acoustic panel's frame, where the fabric wraps its edge: a shade darker."""
    return _flat(_shift(rgb, -22)[:3], rng, 3)[0]


def beadboard(rgb, rng):
    """Beadboard: vertical boards 4 px wide, each with a bead -- a groove shadowed on one side and
    lit on the other."""
    img, px = _flat(rgb, rng, 2)
    for x in range(0, 16, 4):
        for y in range(16):
            px[x, y] = _shift(rgb, -34)
            px[(x + 1) % 16, y] = _shift(rgb, 10)
    return img


def felt(rgb, rng):
    """The black acoustic felt behind a slat wall."""
    return _flat((34, 34, 36), rng, 3)[0]


def slat(rgb, rng):
    """Oak slat: grain running up the slat."""
    img, px = _flat(rgb, rng, 3)
    for x in range(16):
        tone = rng.uniform(-10, 10)
        for y in range(16):
            px[x, y] = _shift(rgb, tone + rng.uniform(-3, 3))
    return img


def guard(rgb, rng):
    """A corner guard: brushed stainless streaked up its length, or plain white vinyl."""
    img, px = _flat(rgb, rng, 2)
    if sum(rgb) < 650:
        for x in range(16):
            tone = rng.uniform(-8, 8)
            for y in range(16):
                px[x, y] = _shift(rgb, tone + rng.uniform(-2, 2))
    return img


def accent(rgb, rng, wood):
    """An accent panel: laminate with a wood grain running up it, or a plain colour with the
    faintest speckle, and the reveal between panels down one edge of every block."""
    img, px = _flat(rgb, rng, 2)
    for x in range(16):
        tone = rng.uniform(-9, 9) if wood else 0
        for y in range(16):
            px[x, y] = _shift(rgb, tone + rng.uniform(-3 if wood else -1.5, 3 if wood else 1.5))
    for y in range(16):
        px[15, y] = _shift(rgb, -46)
        px[0, y] = _shift(rgb, 8)
    return img


def panel_trim(rgb, rng):
    """The accent panels' trim: clear anodised aluminium."""
    img, px = _flat((196, 198, 200), rng, 2)
    for x in range(16):
        tone = rng.uniform(-6, 6)
        for y in range(16):
            px[x, y] = _shift((196, 198, 200), tone + rng.uniform(-2, 2))
    return img


DRAW = {"paint": paint, "wallpaper": wallpaper, "subway": subway, "square": square, "acoustic": acoustic,
        "beadboard": beadboard, "slatwall": slat}


def textures():
    out = {}
    for name, (kind, rgb, _) in FINISHES.items():
        rng = random.Random(_seed(name))
        if kind == "panel":
            out[name] = accent(rgb, rng, ACCENTS[name[len("wall_panel_"):]][1])
            continue
        out[name] = DRAW[kind](rgb, rng)
        if kind in ("subway", "square", "beadboard"):
            out[name + "_cap"] = cap(rgb, random.Random(_seed(name) + 1))
        elif kind == "acoustic":
            out[name + "_frame"] = frame(rgb, random.Random(_seed(name) + 1))
        elif kind == "slatwall":
            out["wall_slatwall_felt"] = felt(rgb, random.Random(_seed(name) + 1))
    for name, (rgb, _) in GUARDS.items():
        out[name] = guard(rgb, random.Random(_seed(name)))
    out["wall_panel_trim"] = panel_trim(None, random.Random(20261961))
    out.update(fitting_textures())
    return out

# --------------------------------------------------------------------------------------------
# Models -- the wall to the north, the finish on its south face
# --------------------------------------------------------------------------------------------

box = sc._box
mirror_x = sc._mirror_x

# How far each kind stands off the wall, in px.
DEPTH = {"paint": 0.25, "wallpaper": 0.25, "subway": 1.0, "square": 1.0, "acoustic": 1.5, "beadboard": 1.0,
         "slatwall": 0.5, "panel": 0.75}

# A trimmed kind's trim, in px: (edge width, edge depth, cap height, cap depth). The cap is the top
# course's trim -- a bullnose cap on tile, a chair rail on beadboard, a top rail on a slat wall --
# and the edge the trim at an end of the run.
TRIM = {"subway": (0.75, 1.75, 1.0, 1.75), "square": (0.75, 1.75, 1.0, 1.75),
        "beadboard": (0.75, 1.75, 1.5, 2.0), "slatwall": (1.0, 1.75, 1.0, 1.75),
        "panel": (0.5, 1.25, 0.5, 1.25)}
TRIM_TEX = {"subway": "#cap", "square": "#cap", "beadboard": "#cap", "slatwall": "#slat",
            "panel": "#trim"}

# An acoustic panel's frame: its width, and the lip it stands on the fabric's face (z from, to).
FRAME_W = 0.5
FRAME_Z = (1.5, 1.6)

# How far a different finish in an inside corner stands off its wall at most, in px, which is
# where a run reaching into that corner stops: every trimmed kind's trims and an acoustic panel's
# frame are inside 2 (beadboard's chair rail is 2), paint is 0.25.
ABUT = (("abut", 2.0), ("abut_thin", DEPTH["paint"]))

# Where a slat wall's slats stand along the run (x), and how far proud of the felt (z).
SLATS = (1, 5, 9, 13)
SLAT_Z = (0.5, 1.5)

ALL_FACES = ("north", "south", "east", "west", "up", "down")

# No two faces, in any state, may lie in one plane facing the same way over the same area: the
# depth test cannot choose between them and the two textures flicker through each other (#218 --
# at the end of every slat wall run the felt's end face and the edge trim's were one plane). So a
# face some part always covers is left off, and a part that would overlap another only in some
# states is cut, and each piece drawn only in the states it shows in:
#
# - On a trimmed kind the panel has no end or top faces: at an end of the run the edge trim covers
#   them, at a join the next panel does, and on top the cap or the course above.
# - The strip of panel an edge trim stands over is its own part, drawn only where the run goes on
#   (left / right not end); under the trim, its bottom face and the trim's were one plane.
# - The top course's trim runs the full width and owns the corner, so an edge trim stops under it
#   and its top piece is drawn only where the run goes on up. An acoustic panel's frame is split
#   the same way round its four corners.
# - The cap has no back face: the panel's and the edge trims' already cover the wall behind it,
#   and hung on glass the two were seen overlapping from the far side.
#
# An inside corner: the cell in the corner hangs on one wall, and when the run on the other wall
# reaches it (left / right = corner), it draws that run's last stretch on its own side too,
# butted against the face of its own panel rather than through it, so the two runs meet without a
# face in common. Both runs count the corner as a join (left / right = corner, join), so neither
# draws an edge trim there.
#
# A different finish in the corner cannot draw this one, so this run's last cell reaches into the
# corner cell instead (left / right = abut): the panel goes on, against its own wall, and stops at
# the deepest the corner's finish stands off its wall (ABUT), leaving that finish's own edge trim
# whole. Where the corner's finish is thinner than that there is a small step, never a face in
# common and never a gap onto the wall.


def _but(*faces):
    return tuple(f for f in ALL_FACES if f not in faces)


def _mirror(elements):
    """The right-hand twin of a left-hand part. An element that leaves off one of its end faces
    leaves off the other end once it is mirrored, so the two swap names, and take their UVs again
    from where they now lie."""
    out = mirror_x(elements)
    for e in out:
        f = e["faces"]
        if ("east" in f) != ("west" in f):
            e["faces"] = {{"east": "west", "west": "east"}.get(k, k): v for k, v in f.items()}
            sc._reuv(e)
    return out


def _against(el):
    """The face against the wall, culled when the wall is solid."""
    el["faces"]["north"]["cullface"] = "north"
    return el


def _item(kind):
    """The whole panel with no trim: the inventory's model, and paint's and an acoustic panel's
    panel in the world, whose ends show."""
    d = DEPTH[kind]
    el = _against(box(0, 0, 0, 16, 16, d, "#face",
                      faces=("south", "north", "up", "down", "east", "west")))
    if kind != "slatwall":
        return [el]
    # A slat wall: slats standing proud of the felt.
    return [el] + [box(x, 0, SLAT_Z[0], x + 2, 16, SLAT_Z[1], "#slat") for x in SLATS]


def _slats(kind, faces):
    if kind != "slatwall":
        return []
    return [box(x, 0, SLAT_Z[0], x + 2, 16, SLAT_Z[1], "#slat", faces=faces) for x in SLATS]


def _side_slats(kind, y0, y1, faces):
    """The slats of the run on the left wall, drawn in a corner cell: a slat at x along that run
    lies at z = 16 - x here. The one nearest the corner starts in front of this cell's own slats,
    which it would otherwise pass through."""
    if kind != "slatwall":
        return []
    return [box(SLAT_Z[0], y0, max(14 - x, SLAT_Z[1]), SLAT_Z[1], y1, 16 - x, "#slat", faces=faces)
            for x in SLATS]


def _ext_slats(kind, x0, y0, y1, faces):
    """The slats of the stretch reaching into the cell to the left, cut off at x0."""
    if kind != "slatwall":
        return []
    return [box(max(x - 16, x0), y0, SLAT_Z[0], x - 14, y1, SLAT_Z[1], "#slat", faces=faces)
            for x in SLATS if x - 14 > x0]


def _abut(kind):
    """The stretch of panel reaching into the corner cell to the left, where a different finish
    hangs, for each depth it stops at."""
    d = DEPTH[kind]
    out = {}
    for value, stop in ABUT:
        x0 = stop - 16
        if kind in TRIM:
            w, ed, h, cd = TRIM[kind]
            tex = TRIM_TEX[kind]
            out["_%s_left" % value] = [_against(box(x0, 0, 0, 0, 16 - h, d, "#face",
                                                    faces=("south", "north", "down", "west")))] \
                + _ext_slats(kind, x0, 0, 16 - h, _but("up"))
            out["_%s_left_upper" % value] = [_against(box(x0, 16 - h, 0, 0, 16, d, "#face",
                                                          faces=("south", "north", "up", "west")))] \
                + _ext_slats(kind, x0, 16 - h, 16, _but("down"))
            out["_%s_left_top" % value] = [box(x0, 16 - h, 0, 0, 16, cd, tex,
                                               faces=_but("north", "east"))]
        else:
            out["_%s_left" % value] = [_against(box(x0, 0, 0, 0, 16, d, "#face",
                                                    faces=("south", "north", "up", "down",
                                                           "west")))]
        if kind == "acoustic":
            z0, z1 = FRAME_Z
            out["_%s_left_top" % value] = [box(x0, 16 - FRAME_W, z0, 0, 16, z1, "#frame",
                                               faces=_but("north", "east"))]
            out["_%s_left_bottom" % value] = [box(x0, 0, z0, 0, FRAME_W, z1, "#frame",
                                                  faces=_but("north", "east"))]
    return out


def _trimmed(kind):
    """A trimmed kind's parts, by model suffix; each left part's right twin is its mirror."""
    w, ed, h, cd = TRIM[kind]
    d = DEPTH[kind]
    tex = TRIM_TEX[kind]
    return {
        "_body": [_against(box(w, 0, 0, 16 - w, 16, d, "#face", faces=("south", "north", "down")))]
        + _slats(kind, _but("up")),
        "_top": [box(0, 16 - h, 0, 16, 16, cd, tex, faces=_but("north"))],
        "_join_left": [_against(box(0, 0, 0, w, 16, d, "#face",
                                    faces=("south", "north", "down")))],
        "_left": [_against(box(0, 0, 0, w, 16 - h, ed, tex, faces=_but("up")))],
        "_left_upper": [_against(box(0, 16 - h, 0, w, 16, ed, tex, faces=_but("down")))],
        "_corner_left": [box(0, 0, d, d, 16 - h, 16, "#face", faces=("east", "down"))]
        + _side_slats(kind, 0, 16 - h, _but("up")),
        "_corner_left_upper": [box(0, 16 - h, d, d, 16, 16, "#face", faces=("east", "up"))]
        + _side_slats(kind, 16 - h, 16, _but("down")),
        "_corner_left_top": [box(0, 16 - h, cd, cd, 16, 16, tex,
                                 faces=("east", "up", "down", "south"))],
    }


def _acoustic():
    """An acoustic panel's frame, round the outside of the whole panel, by model suffix."""
    d = DEPTH["acoustic"]
    fw = FRAME_W
    z0, z1 = FRAME_Z
    lip = _but("north")
    return {
        "_top": [box(d, 16 - fw, z0, 16 - d, 16, z1, "#frame", faces=lip)],
        "_bottom": [box(d, 0, z0, 16 - d, fw, z1, "#frame", faces=lip)],
        "_top_left": [box(0, 16 - fw, z0, d, 16, z1, "#frame", faces=lip)],
        "_bottom_left": [box(0, 0, z0, d, fw, z1, "#frame", faces=lip)],
        "_left": [box(0, fw, z0, fw, 16 - fw, z1, "#frame", faces=lip)],
        "_left_upper": [box(0, 16 - fw, z0, fw, 16, z1, "#frame", faces=lip)],
        "_left_lower": [box(0, 0, z0, fw, fw, z1, "#frame", faces=lip)],
        "_corner_left": [box(0, 0, d, d, 16, 16, "#face", faces=("east", "up", "down"))],
        "_corner_left_top": [box(d, 16 - fw, z1, z1, 16, 16, "#frame", faces=_but("west"))],
        "_corner_left_bottom": [box(d, 0, z1, z1, fw, 16, "#frame", faces=_but("west"))],
    }


def _paint():
    d = DEPTH["paint"]
    return {"_corner_left": [box(0, 0, d, d, 16, 16, "#face", faces=("east", "up", "down"))]}


# An outside corner: the wall ends at this cell's left, and the same finish hangs on its end face
# in the cell diagonally round the corner (x < 0, z < 0 here). The two panels' ends leave a column
# of the finish's depth bare at the corner, at x -d..0, z 0..d in the open cell to the left. The
# cell with the corner on its left draws it (left = outer); the other, with it on its right, runs
# to the block line as at a join (right = join), so the column is drawn once. Its faces carry on
# this panel's front (south) and the other's (west); the faces against the two panels' ends (east,
# north) lie inside and are left off, as are the ends' own faces, which the join strips never draw.


def _outer(kind):
    """The corner column of an outside corner at this cell's left, by model suffix (left only)."""
    d = DEPTH[kind]
    out_faces = ("west", "south")
    if kind in TRIM:
        w, ed, h, cd = TRIM[kind]
        tex = TRIM_TEX[kind]
        return {
            "_outer_left": [box(-d, 0, 0, 0, 16 - h, d, "#face", faces=out_faces + ("down",))],
            "_outer_left_upper": [box(-d, 16 - h, 0, 0, 16, d, "#face",
                                      faces=out_faces + ("up",))],
            # The cap turns the corner too, its column cd square.
            "_outer_left_top": [box(-cd, 16 - h, 0, 0, 16, cd, tex,
                                    faces=out_faces + ("up", "down"))],
        }
    out = {"_outer_left": [box(-d, 0, 0, 0, 16, d, "#face", faces=out_faces + ("up", "down"))]}
    if kind == "acoustic":
        # The frame's lip turns the corner as an L round the column, never over it: the column's
        # top and bottom faces lie on the frame's.
        z0, z1 = FRAME_Z
        fw = FRAME_W
        for suffix, y0, y1 in (("_outer_left_top", 16 - fw, 16), ("_outer_left_bottom", 0, fw)):
            out[suffix] = [box(-z0, y0, z0, 0, y1, z1, "#frame", faces=("south", "up", "down")),
                           box(-z1, y0, 0, -z0, y1, z1, "#frame",
                               faces=("west", "south", "up", "down"))]
    return out


def _model(elements, textures):
    t = dict(textures)
    t["particle"] = next(iter(textures.values()))
    return {"textures": t, "elements": elements}


def _tex(name, kind):
    t = {"face": TEX_REF % name}
    if kind == "panel":
        t["trim"] = TEX_REF % "wall_panel_trim"
    if kind in ("subway", "square", "beadboard"):
        t["cap"] = TEX_REF % (name + "_cap")
    elif kind == "acoustic":
        t["frame"] = TEX_REF % (name + "_frame")
    elif kind == "slatwall":
        t = {"face": TEX_REF % "wall_slatwall_felt", "slat": TEX_REF % name}
    return t


def guard_model(rgb_name):
    """The left-hand guard (at x = 0): a flange on the face it hangs on and one round the corner on
    the wall's end face, which lies in the cell to the west of the wall's."""
    return _model([box(0, 0, 0, 1.5, 16, 0.75, "#guard"),
                   box(-0.75, 0, -1.5, 0, 16, 0.75, "#guard")],
                  {"guard": TEX_REF % rgb_name})


def finish_parts(kind):
    """Every part of a finish but the whole panel, by model suffix, the right-hand ones mirrored
    from the left."""
    if kind in ("paint", "wallpaper"):
        parts = _paint()
    elif kind == "acoustic":
        parts = _acoustic()
    else:
        parts = _trimmed(kind)
    parts.update(_abut(kind))
    out = {}
    for suffix, elements in parts.items():
        out[suffix] = elements
        if "left" in suffix:
            out[suffix.replace("left", "right")] = _mirror(elements)
    # The outside corner's column has no right-hand twin: the left-hand finish of the pair draws it.
    out.update(_outer(kind))
    return out


def models():
    out = {}
    for name, (kind, _, _) in FINISHES.items():
        t = _tex(name, kind)
        out[name] = _model(_item(kind), t)
        for suffix, elements in finish_parts(kind).items():
            out[name + suffix] = _model(elements, t)
    for name in GUARDS:
        left = guard_model(name)
        out[name + "_left"] = left
        out[name + "_right"] = _model(mirror_x(left["elements"]), {"guard": TEX_REF % name})
    out.update(fitting_models())
    return out

# --------------------------------------------------------------------------------------------
# Blockstates
# --------------------------------------------------------------------------------------------

SIDES = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def _parts(conds):
    parts = []
    for when, model in conds:
        for side, rot in SIDES:
            w = dict(when)
            w["facing"] = side
            a = {"model": MODEL_REF % model}
            if rot:
                a["y"] = rot
            parts.append({"when": w, "apply": a})
    return parts


# What lies past each side (BlockWallFinish.End): the run ends (edge trim), joins the next cell,
# turns an inside corner this cell draws, reaches into a corner holding a different finish, or
# (left only: the right side has no such value, and a multipart condition naming a value its
# property lacks fails the whole blockstate) turns an outside corner whose column it draws.
GOES_ON = {"left": "join|corner|abut|abut_thin|outer", "right": "join|corner|abut|abut_thin"}
NOT_CORNER = {"left": "end|join|abut|abut_thin|outer", "right": "end|join|abut|abut_thin"}


def finish_state(name):
    """Which parts each state draws, from what lies past each side and whether the run goes on up
    and down."""
    kind = FINISHES[name][0]
    abut = [v for v, _ in ABUT]
    if kind in ("paint", "wallpaper"):
        conds = [({}, name), ({"left": "outer"}, name + "_outer_left")]
        for s in ("left", "right"):
            conds.append(({s: "corner"}, "%s_corner_%s" % (name, s)))
            conds += [({s: v}, "%s_%s_%s" % (name, v, s)) for v in abut]
    elif kind == "acoustic":
        conds = [({}, name), ({"up": "false"}, name + "_top"),
                 ({"down": "false"}, name + "_bottom"),
                 ({"left": "outer"}, name + "_outer_left"),
                 ({"left": "outer", "up": "false"}, name + "_outer_left_top"),
                 ({"left": "outer", "down": "false"}, name + "_outer_left_bottom")]
        for s in ("left", "right"):
            conds += [({"up": "false", s: NOT_CORNER[s]}, "%s_top_%s" % (name, s)),
                      ({"down": "false", s: NOT_CORNER[s]}, "%s_bottom_%s" % (name, s)),
                      ({s: "end"}, "%s_%s" % (name, s)),
                      ({s: "end", "up": "true"}, "%s_%s_upper" % (name, s)),
                      ({s: "end", "down": "true"}, "%s_%s_lower" % (name, s)),
                      ({s: "corner"}, "%s_corner_%s" % (name, s)),
                      ({s: "corner", "up": "false"}, "%s_corner_%s_top" % (name, s)),
                      ({s: "corner", "down": "false"}, "%s_corner_%s_bottom" % (name, s))]
            for v in abut:
                conds += [({s: v}, "%s_%s_%s" % (name, v, s)),
                          ({s: v, "up": "false"}, "%s_%s_%s_top" % (name, v, s)),
                          ({s: v, "down": "false"}, "%s_%s_%s_bottom" % (name, v, s))]
    else:
        conds = [({}, name + "_body"), ({"up": "false"}, name + "_top"),
                 ({"left": "outer"}, name + "_outer_left"),
                 ({"left": "outer", "up": "true"}, name + "_outer_left_upper"),
                 ({"left": "outer", "up": "false"}, name + "_outer_left_top")]
        for s in ("left", "right"):
            conds += [({s: GOES_ON[s]}, "%s_join_%s" % (name, s)),
                      ({s: "end"}, "%s_%s" % (name, s)),
                      ({s: "end", "up": "true"}, "%s_%s_upper" % (name, s)),
                      ({s: "corner"}, "%s_corner_%s" % (name, s)),
                      ({s: "corner", "up": "true"}, "%s_corner_%s_upper" % (name, s)),
                      ({s: "corner", "up": "false"}, "%s_corner_%s_top" % (name, s))]
            for v in abut:
                conds += [({s: v}, "%s_%s_%s" % (name, v, s)),
                          ({s: v, "up": "true"}, "%s_%s_%s_upper" % (name, v, s)),
                          ({s: v, "up": "false"}, "%s_%s_%s_top" % (name, v, s))]
    return {"variants": {"inventory": {"model": MODEL_REF % name}}, "multipart": _parts(conds)}


def guard_state(name):
    variants = {"inventory": {"model": MODEL_REF % (name + "_left")}}
    for side, rot in SIDES:
        for edge in ("left", "right"):
            v = {"model": MODEL_REF % (name + "_" + edge)}
            if rot:
                v["y"] = rot
            variants["edge=%s,facing=%s" % (edge, side)] = v
    return {"variants": variants}


def blockstates():
    out = {name: finish_state(name) for name in FINISHES}
    out.update({name: guard_state(name) for name in GUARDS})
    out.update(fitting_states())
    return out

# --------------------------------------------------------------------------------------------
# Fittings: the department stripe, room-number plates and the nurse-station glass screen
# --------------------------------------------------------------------------------------------
#
# The stripe (BlockWallStripe) is a thin coloured band hung on a bare wall, at one of four
# heights (stored), joining along the wall and turning inside and outside corners as the
# finishes do. A
# room plate (BlockRoomPlate) is a sign plate whose number and room name its tile entity holds
# and its baked model draws from one glyph sheet (no renderer). A nurse-station screen
# (BlockNurseScreen) is a glass panel standing on the far edge of a counter, joining in runs with
# a post at each end, and turning L and T corners by itself as the nurse station counter under it
# does (one shape property, Core's CsmRunShape, #428): round the outside of the counter's corner
# or inside it, the glass meeting at a corner post.

STRIPES = {
    "blue": ((44, 98, 182), ("Blue", "Azul", "Blau", "Blå")),
    "green": ((54, 150, 86), ("Green", "Verde", "Grün", "Grön")),
    "teal": ((30, 140, 146), ("Teal", "Verde Azulado", "Petrol", "Blågrön")),
    "yellow": ((236, 186, 32), ("Yellow", "Amarillo", "Gelb", "Gul")),
    "orange": ((232, 122, 38), ("Orange", "Naranja", "Orange", "Orange")),
    "purple": ((122, 72, 162), ("Purple", "Morado", "Violett", "Lila")),
}
STRIPE_NAMES = ("Wayfinding Stripe", "Franja de Señalización", "Leitstreifen",
                "Orienteringsrand")
# SHARED with BlockWallStripe.BANDS: each height's band, (y from, y to) in px, and its depth.
STRIPE_Y = ((2, 4), (6, 8), (10, 12), (13, 15))
STRIPE_D = 0.25

PLATES = {
    "charcoal": ((54, 58, 62), ("Charcoal", "Carbón", "Anthrazit", "Koksgrå")),
    "blue": ((34, 68, 118), ("Blue", "Azul", "Blau", "Blå")),
}
PLATE_NAMES = ("Room Sign", "Rótulo de Sala", "Raumschild", "Rumsskylt")
# SHARED with RoomPlateGlyphs: the plate, in px (x from, y from, x to, y to), its depth, the
# room names in index order (0 is none), and the glyph sheet's layout.
PLATE = (1, 2, 15, 14)
PLATE_D = 0.5
ROOM_NAMES = ("", "EXAM", "PATIENT", "SOILED|UTILITY", "CLEAN|UTILITY", "NOURISHMENT",
              "STAFF|ONLY", "MED ROOM", "STORAGE")
SHEET_W, SHEET_H = 128, 128   # square: a block sprite that is not square is refused as a broken animation
NAME_SLOT = (64, 12)   # each name's slot on the sheet: two columns of four, from y 8
NAME_TOP = 8
NAME_ROW = 14

SCREENS = {
    "clear": ("Clear", "Transparente", "Klar", "Klar"),
    "frosted": ("Frosted", "Esmerilado", "Satiniert", "Frostad"),
}
SCREEN_NAMES = ("Nurse Station Glass Screen", "Mampara de Vidrio de Control de Enfermería",
                "Glasschutzwand für Stationstresen", "Glasskärm för Sjuksköterskeexpedition")
# SHARED with BlockNurseScreen: the screen's depth (z from, to) and height, in px.
SCREEN_Z = (0.25, 1.75)
SCREEN_TOP = 11.75


def _font():
    import importlib.util
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "life_safety_gen_common.py")
    spec = importlib.util.spec_from_file_location("life_safety_gen_common", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def glyph_sheet():
    """The room plates' glyph sheet: the digits 0-9 across the top, four texels apart, and each
    room name in its own slot below, one or two lines centred, white on clear."""
    font = _font()
    img = Image.new("RGBA", (SHEET_W, SHEET_H), (0, 0, 0, 0))
    white = (246, 246, 244)
    for d in range(10):
        font.draw_text(img, str(d), d * 4, 0, white)
    for i, name in enumerate(ROOM_NAMES[1:]):
        col, row = i % 2, i // 2
        x0, y0 = col * NAME_SLOT[0], NAME_TOP + row * NAME_ROW
        lines = name.split("|")
        ys = (y0 + 3,) if len(lines) == 1 else (y0, y0 + 7)
        for line, y in zip(lines, ys):
            font.draw_text_centred(img, line, x0 + NAME_SLOT[0] / 2, y, white)
    return img


def plate_texture(rgb, rng):
    """A room plate's face: its colour, a fine lighter border round the plate, and a row of
    braille dots below the name."""
    img, px = _flat(rgb, rng, 2)
    x0, y0, x1, y1 = PLATE
    for x in range(x0, x1):
        px[x, 16 - y1] = _shift(rgb, 26)
        px[x, 15 - y0] = _shift(rgb, -18)
    for y in range(16 - y1, 16 - y0):
        px[x0, y] = _shift(rgb, 20)
        px[x1 - 1, y] = _shift(rgb, -14)
    for x in (5, 7, 8, 10):
        px[x, 12] = _shift(rgb, 60)
    return img


def screen_glass(frosted):
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            if frosted and y >= 5:
                px[x, y] = (226, 232, 234, 196)
            else:
                px[x, y] = (196, 218, 226, 84) if (x + 2 * y) % 13 else (220, 236, 240, 120)
    return img


def fitting_textures():
    out = {}
    for c, (rgb, _) in STRIPES.items():
        out["wall_stripe_" + c] = _flat(rgb, random.Random(_seed("wall_stripe_" + c)), 2)[0]
    for c, (rgb, _) in PLATES.items():
        out["room_plate_" + c] = plate_texture(rgb, random.Random(_seed("room_plate_" + c)))
    out["room_plate_glyphs"] = glyph_sheet()
    out["nurse_screen_glass"] = screen_glass(False)
    out["nurse_screen_frosted_glass"] = screen_glass(True)
    return out


def stripe_models(c):
    t = {"stripe": TEX_REF % ("wall_stripe_" + c)}
    out = {}
    for h, (y0, y1) in enumerate(STRIPE_Y):
        body = _against(box(0, y0, 0, 16, y1, STRIPE_D, "#stripe"))
        out["wall_stripe_%s_%d" % (c, h)] = _model([body], t)
        corner = [box(0, y0, STRIPE_D, STRIPE_D, y1, 16, "#stripe", faces=("east", "up", "down"))]
        out["wall_stripe_%s_%d_corner_left" % (c, h)] = _model(corner, t)
        out["wall_stripe_%s_%d_corner_right" % (c, h)] = _model(_mirror(corner), t)
        # Round an outside corner, the band's column in the open cell to the left (see _outer).
        outer = [box(-STRIPE_D, y0, 0, 0, y1, STRIPE_D, "#stripe",
                     faces=("west", "south", "up", "down"))]
        out["wall_stripe_%s_%d_outer_left" % (c, h)] = _model(outer, t)
    return out


def plate_glyph_uv(ch):
    """A digit's window on the glyph sheet, in the 0..16 UV units of the sprite."""
    d = int(ch)
    return [d * 4 * 16 / SHEET_W, 0, (d * 4 + 3) * 16 / SHEET_W, 5 * 16 / SHEET_H]


def plate_name_uv(i):
    col, row = (i - 1) % 2, (i - 1) // 2
    x0, y0 = col * NAME_SLOT[0], NAME_TOP + row * NAME_ROW
    return [x0 * 16 / SHEET_W, y0 * 16 / SHEET_H, (x0 + NAME_SLOT[0]) * 16 / SHEET_W,
            (y0 + NAME_SLOT[1]) * 16 / SHEET_H]


# SHARED with RoomPlateGlyphs: where the legend goes on the plate, in px.
DIGIT_W, DIGIT_H, DIGIT_ADVANCE, DIGIT_TOP = 1.5, 2.5, 2.0, 12.5
NAME_BOX = (1.75, 6.0, 14.25, 8.875)   # x from, y from, x to, y to: the name slot's quad
LEGEND_Z = PLATE_D + 0.05


def legend_elements(number, name_index):
    """The legend as flat elements on the plate's face, for the item model; the baked model
    draws the same quads from the tile entity's number and name."""
    els = []
    width = len(number) * DIGIT_ADVANCE - (DIGIT_ADVANCE - DIGIT_W)
    x = 8 - width / 2
    for ch in number:
        el = box(round(x, 4), DIGIT_TOP - DIGIT_H, LEGEND_Z, round(x + DIGIT_W, 4), DIGIT_TOP,
                 LEGEND_Z, "#glyphs", faces=("south",), uv=plate_glyph_uv(ch))
        els.append(el)
        x += DIGIT_ADVANCE
    if name_index:
        x0, y0, x1, y1 = NAME_BOX
        els.append(box(x0, y0, LEGEND_Z, x1, y1, LEGEND_Z, "#glyphs", faces=("south",),
                       uv=plate_name_uv(name_index)))
    return els


def plate_models(c):
    t = {"plate": TEX_REF % ("room_plate_" + c), "glyphs": TEX_REF % "room_plate_glyphs"}
    x0, y0, x1, y1 = PLATE
    plate = _against(box(x0, y0, 0, x1, y1, PLATE_D, "#plate"))
    tp = {"plate": t["plate"]}
    return {"room_plate_" + c: _model([plate], tp),
            "room_plate_%s_item" % c: _model([json_copy(plate)] + legend_elements("101", 1), t)}


def json_copy(e):
    import json
    return json.loads(json.dumps(e))


SILVER_REF = "csm:blocks/doors/door_silver"


def screen_models(kind):
    glass = "nurse_screen_glass" if kind == "clear" else "nurse_screen_frosted_glass"
    t = {"glass": TEX_REF % glass, "post": SILVER_REF}
    z0, z1 = SCREEN_Z
    body = [box(0, 0, z0, 16, 1, z1, "#post", faces=("north", "south", "up", "down")),
            box(0, 1, 0.75, 16, 11, 1.25, "#glass", faces=("north", "south", "up"))]
    left = [box(0, 1, z0, 1, SCREEN_TOP, z1, "#post", faces=_but("down"))]
    end_left = [box(0, 0, z0, 0.01, 1, z1, "#post", faces=("west",))]
    # The corners (#428): the screen's shoe and glass cut and turned into an L (corner_elements),
    # with a post where the two meet, turning right; mirrored, turning left.
    post = [box(16 - z1, 1, z0, 16 - z0, SCREEN_TOP, z1, "#post", faces=_but("down"))]
    outer = ce.outer_corner(body) + post
    inner = ce.inner_corner(body) + post
    out = {"nurse_screen_%s_body" % kind: _model(body, t),
           "nurse_screen_%s_left" % kind: _model(left + end_left, t),
           "nurse_screen_%s_right" % kind: _model(_mirror(left + end_left), t),
           "nurse_screen_%s_outer" % kind: _model(outer, t),
           "nurse_screen_%s_outer_left" % kind: _model(ce.mirror_x(outer), t),
           "nurse_screen_%s_inner" % kind: _model(inner, t),
           "nurse_screen_%s_inner_left" % kind: _model(ce.mirror_x(inner), t),
           "nurse_screen_%s" % kind: _model(body + left + _mirror(left), t)}
    return out


def fitting_models():
    out = {}
    for c in STRIPES:
        out.update(stripe_models(c))
    for c in PLATES:
        out.update(plate_models(c))
    for k in SCREENS:
        out.update(screen_models(k))
    return out


def fitting_states():
    out = {}
    for c in STRIPES:
        conds = []
        for h in range(len(STRIPE_Y)):
            conds.append(({"height": str(h)}, "wall_stripe_%s_%d" % (c, h)))
            for s in ("left", "right"):
                conds.append(({"height": str(h), s: "corner"},
                              "wall_stripe_%s_%d_corner_%s" % (c, h, s)))
            conds.append(({"height": str(h), "left": "outer"},
                          "wall_stripe_%s_%d_outer_left" % (c, h)))
        out["wall_stripe_" + c] = {
            "variants": {"inventory": {"model": MODEL_REF % ("wall_stripe_%s_2" % c)}},
            "multipart": _parts(conds)}
    for c in PLATES:
        variants = {"inventory": {"model": MODEL_REF % ("room_plate_%s_item" % c)}}
        for side, rot in SIDES:
            v = {"model": MODEL_REF % ("room_plate_" + c)}
            if rot:
                v["y"] = rot
            variants["facing=" + side] = v
        out["room_plate_" + c] = {"variants": variants}
    for k in SCREENS:
        conds = [({"shape": ce.SHAPE_STRAIGHT}, "nurse_screen_%s_body" % k),
                 ({"shape": ce.SHAPE_ENDS_LEFT}, "nurse_screen_%s_left" % k),
                 ({"shape": ce.SHAPE_ENDS_RIGHT}, "nurse_screen_%s_right" % k),
                 ({"shape": "outer_right|outer_right_end"}, "nurse_screen_%s_outer" % k),
                 ({"shape": "outer_left|outer_left_end"}, "nurse_screen_%s_outer_left" % k),
                 ({"shape": "inner_right|inner_right_end"}, "nurse_screen_%s_inner" % k),
                 ({"shape": "inner_left|inner_left_end"}, "nurse_screen_%s_inner_left" % k)]
        out["nurse_screen_" + k] = {
            "variants": {"inventory": {"model": MODEL_REF % ("nurse_screen_" + k)}},
            "multipart": _parts(conds)}
    return out


def fitting_lang():
    out = []
    for c, (_, n) in STRIPES.items():
        out.append(("tile.wall_stripe_%s.name" % c, dict(zip(LANGS, (
            "%s (%s)" % (a, b) for a, b in zip(STRIPE_NAMES, n))))))
    for c, (_, n) in PLATES.items():
        out.append(("tile.room_plate_%s.name" % c, dict(zip(LANGS, (
            "%s (%s)" % (a, b) for a, b in zip(PLATE_NAMES, n))))))
    for k, n in SCREENS.items():
        out.append(("tile.nurse_screen_%s.name" % k, dict(zip(LANGS, (
            "%s (%s)" % (a, b) for a, b in zip(SCREEN_NAMES, n))))))
    return out


def fitting_tab_lines():
    lines = ['    initTabBlock(new BlockWallStripe("wall_stripe_%s")); // %s (%s)'
             % (c, STRIPE_NAMES[0], n[0]) for c, (_, n) in STRIPES.items()]
    lines += ['    initTabBlock(new BlockRoomPlate("room_plate_%s")); // %s (%s)'
              % (c, PLATE_NAMES[0], n[0]) for c, (_, n) in PLATES.items()]
    lines += ['    initTabBlock(new BlockNurseScreen("nurse_screen_%s")); // %s (%s)'
              % (k, SCREEN_NAMES[0], n[0]) for k, n in SCREENS.items()]
    return lines

# --------------------------------------------------------------------------------------------
# Writing
# --------------------------------------------------------------------------------------------


def write_all(tex_dir, model_dir, state_dir):
    written = []
    os.makedirs(tex_dir, exist_ok=True)
    for name, img in sorted(textures().items()):
        img.save(os.path.join(tex_dir, name + ".png"))
        written.append(("tex", name + ".png"))
    for name, body in sorted(models().items()):
        gen_cmu._write_json(os.path.join(model_dir, name + ".json"), body)
        written.append(("model", name + ".json"))
    for name, body in sorted(blockstates().items()):
        gen_cmu._write_json(os.path.join(state_dir, name + ".json"), body)
        written.append(("state", name + ".json"))
    model_depth.separate_dirs([(tex_dir, TEX_DIR), (model_dir, MODEL_DIR), (state_dir, STATE_DIR)], written, gen_cmu._write_json)
    return written


LANGS = gen_cmu.LANGS


def lang_entries():
    out = [("tile.%s.name" % name, dict(zip(LANGS, names)))
           for name, (_, _, names) in FINISHES.items()]
    out += [("tile.%s.name" % name, dict(zip(LANGS, names))) for name, (_, names) in GUARDS.items()]
    out += fitting_lang()
    return out


def tab_lines():
    lines = ['    initTabBlock(new BlockWallFinish("%s")); // %s' % (n, v[2][0])
             for n, v in FINISHES.items()]
    lines += ['    initTabBlock(new BlockCornerGuard("%s")); // %s' % (n, v[1][0])
              for n, v in GUARDS.items()]
    lines += fitting_tab_lines()
    return lines


def fragments():
    lines = ["# lang lines, one per language file under assets/csm/lang/", ""]
    for lang in LANGS:
        lines.append("## " + lang)
        for key, names in lang_entries():
            lines.append("%s=%s" % (key, names[lang]))
        lines.append("")
    lines.append("# tab registration, in CsmTabInteriorFinishes")
    lines += tab_lines()
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true",
                    help="write nothing; exit 1 if the tree differs from what would be generated")
    ap.add_argument("--fragments", action="store_true",
                    help="print the lang and tab-registration lines and exit")
    args = ap.parse_args()
    if args.fragments:
        print(fragments())
        return 0
    roots = {"tex": TEX_DIR, "model": MODEL_DIR, "state": STATE_DIR}
    if args.check:
        return gen_logistics.check("wall finish", write_all, roots)
    written = write_all(TEX_DIR, MODEL_DIR, STATE_DIR)
    print("Wrote %d wall finish files" % len(written))
    return 0


if __name__ == "__main__":
    sys.exit(main())
