#!/usr/bin/env python3
"""The style doors: sixteen wood door styles in eight finishes, and four metal doors.

Not run on its own: gen_doors.py imports it and writes and checks these files with the rest of the
doors (`gen_doors.py`, `gen_doors.py --check`, `gen_doors.py --fragments`).

Every one is a BlockBuildingDoor (keypad lock, Door Closer, pairs, the swing, the Door Swing Tool)
or one of its two subclasses:

  * BlockDutchDoor -- door_dutch_<finish> and door_stall_<finish> (bars in the top). The top half
    opens on its own; the upper half's "reversed" bit says the top is open, so its blockstate
    draws the upper half's open model when the door OR its top is open, and it has no reversed
    (outswing) models at all.
  * BlockSaloonDoor -- door_saloon_<finish>: a short leaf at chest height (SALOON_*), no hardware,
    centred in its cell, swinging both ways (its reversed models are the other way).

Registry names: door_<style>_<finish> for the wood styles (finishes oak, spruce, birch, jungle,
acacia, dark_oak, white, black) and door_metal_<kind> for the metal ones.

Geometry is shared: one parent model per hardware kind, half, hinge, swing and pose
(`wooddoor_geo_<kind>_<half>_<hinge>[_out][_open]`, elements only), and each door's models are
children of those that only name its textures -- face (`<name>_lower` / `_upper`), edge and
hardware. The face textures are drawn here, all original pixel art; glass is translucent (the door
is glazed: its name says so, BlockBuildingDoor.glazed), bars and slats are cut out with alpha 0.
"""

import random

from PIL import Image

import gen_logistics
import gen_scaffold as sc

_shift = gen_logistics._shift
box = sc._box

TEX_REF = "csm:blocks/doors/%s"
MODEL_REF = "csm:doors/%s"
PARENT_REF = "csm:block/doors/%s"

LEAF = 1.75
Z0, Z1 = 16 - LEAF, 16.0
# SHARED with BlockSaloonDoor.LEAF_FOOT / LEAF_TOP: the short leaf, in px, in each half.
SALOON_FOOT = 6.0
SALOON_TOP = 9.0

GLASS = (176, 204, 214, 110)
PAPER = (234, 228, 208)
CLEAR = (0, 0, 0, 0)

# finish -> (plank colour, bark colour, name in en_us, es_es, de_de, sv_se). Order is creative order.
FINISHES = {
    "oak": ((168, 134, 84), (104, 82, 50), ("Oak", "Roble", "Eiche", "Ek")),
    "spruce": ((116, 86, 52), (60, 42, 26), ("Spruce", "Abeto", "Fichte", "Gran")),
    "birch": ((200, 182, 126), (214, 212, 204), ("Birch", "Abedul", "Birke", "Björk")),
    "jungle": ((164, 118, 82), (86, 68, 28), ("Jungle", "Jungla", "Tropenholz", "Djungelträ")),
    "acacia": ((172, 94, 52), (104, 98, 88), ("Acacia", "Acacia", "Akazie", "Akacia")),
    "dark_oak": ((72, 48, 26), (58, 44, 26),
                 ("Dark Oak", "Roble Oscuro", "Dunkle Eiche", "Mörk Ek")),
    "white": ((234, 234, 228), (210, 210, 204),
              ("Painted White", "Pintada de Blanco", "Weiß lackiert", "Vitmålad")),
    "black": ((40, 40, 42), (30, 30, 32),
              ("Painted Black", "Pintada de Negro", "Schwarz lackiert", "Svartmålad")),
}
PAINTED = ("white", "black")

# style -> (Java class, hardware kind, hardware texture, name in each language). Creative order.
STYLES = {
    "barn": ("BlockBuildingDoor", "lever", "door_black",
             ("Barn Door", "Puerta de Granero", "Scheunentür", "Ladugårdsdörr")),
    "barn_glass": ("BlockBuildingDoor", "lever", "door_black",
                   ("Barn Door with Glass", "Puerta de Granero con Vidrio",
                    "Scheunentür mit Glas", "Ladugårdsdörr med Glas")),
    "dutch": ("BlockDutchDoor", "lever", "door_black",
              ("Dutch Door", "Puerta Holandesa", "Klöntür", "Holländsk Dörr")),
    "stall": ("BlockDutchDoor", "lever", "door_black",
              ("Horse Stall Door", "Puerta de Establo", "Pferdestalltür", "Hästboxdörr")),
    "cottage": ("BlockBuildingDoor", "knob", "door_black",
                ("Cottage Door", "Puerta de Cabaña", "Landhaustür", "Stugdörr")),
    "classic": ("BlockBuildingDoor", "knob", "door_brass",
                ("Raised Panel Door", "Puerta de Cuarterón", "Kassettentür", "Spegeldörr")),
    "four_panel": ("BlockBuildingDoor", "knob", "door_brass",
                   ("Four-Panel Door", "Puerta de Cuatro Paneles", "Vierfüllungstür",
                    "Fyrspegeldörr")),
    "glass": ("BlockBuildingDoor", "lever", "door_silver",
              ("Glass Door", "Puerta de Vidrio", "Glastür", "Glasdörr")),
    "log_glass": ("BlockBuildingDoor", "lever", "door_black",
                  ("Log-Framed Glass Door", "Puerta de Vidrio con Marco de Troncos",
                   "Glastür mit Rundholzrahmen", "Glasdörr med Timmerkarm")),
    "louvred": ("BlockBuildingDoor", "knob", "door_brass",
                ("Louvred Beach Door", "Puerta de Playa con Lamas", "Strandtür mit Lamellen",
                 "Strandjalusidörr")),
    "slatted": ("BlockBuildingDoor", "knob", "door_brass",
                ("Slatted Tropical Door", "Puerta Tropical de Listones", "Tropische Lattentür",
                 "Tropisk Spjäldörr")),
    "saloon": ("BlockSaloonDoor", "saloon", "door_black",
               ("Saloon Door", "Puerta de Salón", "Saloontür", "Salongdörr")),
    "modern": ("BlockBuildingDoor", "lever", "door_silver",
               ("Modern Flush Door", "Puerta Moderna Lisa", "Moderne Glatte Tür",
                "Modern Slät Dörr")),
    "shoji": ("BlockBuildingDoor", "none", "door_black",
              ("Shoji Door", "Puerta Shoji", "Shōji-Tür", "Shojidörr")),
    "shoji_full": ("BlockBuildingDoor", "none", "door_black",
                   ("Full Shoji Door", "Puerta Shoji Completa", "Vollständige Shōji-Tür",
                    "Hel Shojidörr")),
    "paper": ("BlockBuildingDoor", "none", "door_black",
              ("Paper Screen Door", "Puerta de Biombo de Papel", "Papierschiebetür",
               "Pappersskärmdörr")),
}

# The metal doors: name -> (style, colour, hardware texture, name in each language).
METAL = {
    "door_metal_jail": ("jail", (62, 64, 68), "door_black",
                        ("Jail Cell Door (Metal Bars)", "Puerta de Celda (Barrotes de Metal)",
                         "Zellentür (Metallgitter)", "Celldörr (Metallgaller)")),
    "door_metal_reinforced": ("reinforced", (92, 96, 100), "door_black",
                              ("Reinforced Metal Door", "Puerta de Metal Reforzada",
                               "Verstärkte Metalltür", "Förstärkt Metalldörr")),
    "door_metal_warning": ("warning", (150, 154, 158), "door_black",
                           ("Hazard-Striped Metal Door", "Puerta de Metal con Franjas de Peligro",
                            "Metalltür mit Warnstreifen", "Metalldörr med Varningsränder")),
    "door_metal_windowed": ("windowed", (146, 152, 158), "door_silver",
                            ("Metal Door with Window", "Puerta de Metal con Ventana",
                             "Metalltür mit Fenster", "Metalldörr med Fönster")),
}

MESSAGES = {
    "gui.csm.door.swing_dutch": ("A Dutch door always swings in: click its top to open the top alone",
                                 "Una puerta holandesa siempre abre hacia dentro: haz clic arriba para abrir solo la parte superior",
                                 "Eine Klöntür schlägt immer nach innen auf: oben klicken öffnet nur die obere Hälfte",
                                 "En holländsk dörr öppnas alltid inåt: klicka upptill för att öppna bara överdelen"),
    "gui.csm.door.swing_saloon": ("A saloon door swings away from whoever pushes it",
                                  "Una puerta de salón se abre alejándose de quien la empuja",
                                  "Eine Saloontür schwingt von dem weg, der sie aufstößt",
                                  "En salongdörr svänger bort från den som knuffar den"),
}


def doors():
    """Every style door: registry name -> (style, Java class, hardware kind, hardware texture,
    plank colour, bark colour, names). Creative order: by style, then finish; the metal ones
    last."""
    out = {}
    for style, (cls, kind, hw, names) in STYLES.items():
        for finish, (rgb, bark, fnames) in FINISHES.items():
            out["door_%s_%s" % (style, finish)] = (
                style, cls, kind, hw, rgb, bark,
                tuple("%s (%s)" % (n, f) for n, f in zip(names, fnames)))
    for name, (style, rgb, hw, names) in METAL.items():
        out[name] = (style, "BlockBuildingDoor", "lever", hw, rgb, rgb, names)
    return out


DOORS = doors()


def dutch(name):
    return DOORS[name][1] == "BlockDutchDoor"


# --------------------------------------------------------------------------------------------
# Textures -- each half 16 x 16, row 0 at the top, the hinge on the left seen from outside
# --------------------------------------------------------------------------------------------

def _seed(name):
    return sum(ord(c) * (i + 7) for i, c in enumerate(name)) + 20261213


def _canvas(rgb, rng, amount=2):
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = _shift(rgb, rng.uniform(-amount, amount))
    return img, px


def _grain(px, rgb, rng, painted, vertical=True):
    """Timber grain along the leaf's height (or across it), each line its own tone. Paint is
    nearly flat."""
    if painted:
        return
    tones = [rng.uniform(-8, 8) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            t = tones[x] if vertical else tones[y]
            px[x, y] = _shift(rgb, t + rng.uniform(-3, 3))


def _boards(px, rgb, rng, painted, width=4):
    """Vertical boards, a dark seam between each, each board its own shade."""
    shades = [rng.uniform(-10, 10) for _ in range(16 // width + 1)]
    for y in range(16):
        for x in range(16):
            d = (0 if painted else shades[x // width]) + rng.uniform(-3, 3)
            if x % width == 0:
                d -= 26
            px[x, y] = _shift(rgb, d)


def _rect(px, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = colour if len(colour) == 4 else colour + (255,)


def _batten(px, rgb, rng, x0, y0, x1, y1, lift=16):
    """A board laid over the face: lighter, its lower edge in shadow."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = _shift(rgb, lift + rng.uniform(-3, 3) - (10 if y == y1 else 0))


def _diagonal(px, rgb, rng, a, b, thick=2, lift=16):
    """A brace from a to b (pixel centres), `thick` pixels across, laid over the face."""
    (x0, y0), (x1, y1) = a, b
    steps = max(abs(x1 - x0), abs(y1 - y0))
    for i in range(steps + 1):
        x = round(x0 + (x1 - x0) * i / steps)
        y = round(y0 + (y1 - y0) * i / steps)
        for k in range(thick):
            if 0 <= y + k < 16:
                px[x, y + k] = _shift(rgb, lift + rng.uniform(-3, 3) - (8 if k == thick - 1 else 0))


def _frame(px, rgb, rng, t, top=None, bottom=None, lift=10):
    """Stiles t wide down both sides; rails across the rows given."""
    for y in range(16):
        for x in list(range(t)) + list(range(16 - t, 16)):
            px[x, y] = _shift(rgb, lift + rng.uniform(-3, 3))
    for rows in (top, bottom):
        if rows:
            for y in range(rows[0], rows[1] + 1):
                for x in range(t, 16 - t):
                    px[x, y] = _shift(rgb, lift + rng.uniform(-3, 3))


def _raised(px, rgb, x0, y0, x1, y1, bevel=1):
    """A raised panel: a lit top-left bevel, a shaded bottom-right one, the field a touch light."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            edge_tl = x < x0 + bevel or y < y0 + bevel
            edge_br = x > x1 - bevel or y > y1 - bevel
            r, g, b, a = px[x, y]
            base = (r, g, b)
            if edge_br:
                px[x, y] = _shift(base, -24)
            elif edge_tl:
                px[x, y] = _shift(base, 16)
            else:
                px[x, y] = _shift(base, 5)


def _glass(px, x0, y0, x1, y1):
    _rect(px, x0, y0, x1, y1, GLASS)


def _bark(px, bark, rng, cells):
    """Rough bark on the given cells: streaky, with darker fissures."""
    for (x, y) in cells:
        d = rng.uniform(-14, 10)
        if rng.random() < 0.18:
            d -= 22
        px[x, y] = _shift(bark, d)


def faces(name):
    """(lower, upper) face textures of a style door."""
    style, _, _, _, rgb, bark, _ = DOORS[name]
    painted = any(name.endswith("_" + p) for p in PAINTED) or name.startswith("door_metal_")
    rng = random.Random(_seed(name))
    lo, lp = _canvas(rgb, rng)
    up, uq = _canvas(rgb, rng)
    dark = _shift(rgb, -40)[:3]
    if style in ("barn", "barn_glass"):
        _boards(lp, rgb, rng, painted)
        _boards(uq, rgb, rng, painted)
        # Board and batten with a Z brace: a rail at the foot, at the middle and at the head,
        # and a diagonal rising from the hinge side at the foot to the latch side of each bay.
        _batten(lp, rgb, rng, 0, 12, 15, 14)
        _batten(lp, rgb, rng, 0, 0, 15, 1)
        _diagonal(lp, rgb, rng, (1, 11), (14, 2))
        _batten(uq, rgb, rng, 0, 14, 15, 15)
        _batten(uq, rgb, rng, 0, 1, 15, 3)
        if style == "barn":
            _diagonal(uq, rgb, rng, (1, 12), (14, 4))
        else:
            _batten(uq, rgb, rng, 0, 4, 2, 13)
            _batten(uq, rgb, rng, 13, 4, 15, 13)
            _glass(uq, 3, 4, 12, 13)
            _rect(uq, 7, 4, 8, 13, _shift(rgb, 12))
            _rect(uq, 3, 8, 12, 9, _shift(rgb, 12))
    elif style in ("dutch", "stall"):
        _boards(lp, rgb, rng, painted)
        _boards(uq, rgb, rng, painted)
        # The lower leaf: a crossbuck in a frame, and the shelf along its top.
        _frame(lp, rgb, rng, 2, (0, 1), (13, 15), lift=14)
        _diagonal(lp, rgb, rng, (2, 11), (13, 2), thick=2, lift=14)
        _diagonal(lp, rgb, rng, (2, 2), (13, 11), thick=2, lift=14)
        _rect(lp, 0, 0, 15, 0, _shift(rgb, 26)[:3])
        if style == "dutch":
            _frame(uq, rgb, rng, 2, (1, 2), (14, 15), lift=14)
            _diagonal(uq, rgb, rng, (2, 12), (13, 3), thick=2, lift=14)
        else:
            # The stall's top: a frame round upright bars, open between them.
            _frame(uq, rgb, rng, 2, (1, 3), (13, 15), lift=14)
            for y in range(4, 13):
                for x in range(2, 14):
                    uq[x, y] = (46, 46, 48, 255) if x in (4, 7, 10) else CLEAR
    elif style == "cottage":
        _boards(lp, rgb, rng, painted, width=3)
        _boards(uq, rgb, rng, painted, width=3)
        iron = (36, 34, 34)
        for y in (3, 11):
            _rect(lp, 0, y, 9, y + 1, iron)
            _rect(lp, 10, y, 10, y + 1, _shift(iron, 20)[:3])
        _rect(uq, 0, 12, 9, 13, iron)
        # A small four-light window high in the leaf.
        _rect(uq, 4, 2, 11, 9, _shift(rgb, -18)[:3])
        _glass(uq, 5, 3, 10, 8)
        _rect(uq, 7, 3, 8, 8, _shift(rgb, -18)[:3])
        _rect(uq, 5, 5, 10, 5, _shift(rgb, -18)[:3])
    elif style == "classic":
        _grain(lp, rgb, rng, painted)
        _grain(uq, rgb, rng, painted)
        # One tall raised panel in each half, with a wide bevel.
        _raised(uq, rgb, 3, 2, 12, 14, bevel=2)
        _raised(lp, rgb, 3, 1, 12, 12, bevel=2)
    elif style == "four_panel":
        _grain(lp, rgb, rng, painted)
        _grain(uq, rgb, rng, painted)
        for img in (uq, lp):
            y0, y1 = (2, 13) if img is uq else (2, 12)
            _raised(img, rgb, 2, y0, 6, y1)
            _raised(img, rgb, 9, y0, 13, y1)
    elif style in ("glass", "log_glass"):
        t = 2 if style == "glass" else 3
        if style == "glass":
            _grain(lp, rgb, rng, painted)
            _grain(uq, rgb, rng, painted)
            frame_rows_up, frame_rows_lo = (0, 1), (11, 15)
        else:
            frame_rows_up, frame_rows_lo = (0, 2), (11, 15)
        _glass(uq, t, frame_rows_up[1] + 1, 15 - t, 13)
        _glass(lp, t, 2, 15 - t, frame_rows_lo[0] - 1)
        if style == "log_glass":
            cells_up = [(x, y) for y in range(16) for x in range(16)
                        if x < t or x > 15 - t or y <= frame_rows_up[1] or y >= 14]
            cells_lo = [(x, y) for y in range(16) for x in range(16)
                        if x < t or x > 15 - t or y <= 1 or y >= frame_rows_lo[0]]
            _bark(uq, bark, rng, cells_up)
            _bark(lp, bark, rng, cells_lo)
            # The inner face of each log, cut and lighter, round the glass.
            for x in range(t, 16 - t):
                uq[x, frame_rows_up[1]] = _shift(rgb, 8)
                lp[x, frame_rows_lo[0]] = _shift(rgb, 8)
            for y in range(frame_rows_up[1] + 1, 14):
                uq[t - 1, y] = _shift(rgb, 8)
                uq[16 - t, y] = _shift(rgb, -8)
            for y in range(2, frame_rows_lo[0]):
                lp[t - 1, y] = _shift(rgb, 8)
                lp[16 - t, y] = _shift(rgb, -8)
    elif style in ("louvred", "slatted"):
        _grain(lp, rgb, rng, painted)
        _grain(uq, rgb, rng, painted)
        for img, rails in ((uq, ((0, 1), (14, 15))), (lp, ((0, 1), (12, 15)))):
            _frame(img, rgb, rng, 2, rails[0], rails[1], lift=8)
            for y in range(rails[0][1] + 1, rails[1][0]):
                for x in range(2, 14):
                    if style == "louvred":
                        # Angled louvres: a lit top edge, the slat, a shadow under it.
                        d = (16, 0, -26)[y % 3]
                        img[x, y] = _shift(rgb, d + rng.uniform(-2, 2))
                    else:
                        img[x, y] = CLEAR if y % 3 == 2 else _shift(
                            rgb, (10 if y % 3 == 0 else -6) + rng.uniform(-2, 2))
    elif style == "saloon":
        # The leaf is short: rows 0-9 of the lower texture and rows 7-15 of the upper are drawn.
        _grain(lp, rgb, rng, painted)
        _grain(uq, rgb, rng, painted)
        _frame(lp, rgb, rng, 2, (0, 1), (8, 9), lift=10)
        _raised(lp, rgb, 3, 3, 12, 6)
        # The top: a rail, and turned spindles open between them.
        for y in range(7, 16):
            for x in range(16):
                if y in (7, 8) or y >= 14 or x < 2 or x > 13:
                    uq[x, y] = _shift(rgb, 10 + rng.uniform(-3, 3))
                elif x in (4, 7, 10, 13):
                    uq[x, y] = _shift(rgb, (-14 if y % 2 else 4) + rng.uniform(-2, 2))
                else:
                    uq[x, y] = CLEAR
        for x in (0, 1, 14, 15):
            uq[x, 7] = CLEAR
    elif style == "modern":
        _grain(lp, rgb, rng, painted)
        _grain(uq, rgb, rng, painted)
        # A slim vision strip near the hinge, running down both halves.
        _rect(uq, 2, 1, 5, 15, _shift(rgb, -20)[:3])
        _glass(uq, 3, 2, 4, 15)
        _rect(lp, 2, 0, 5, 12, _shift(rgb, -20)[:3])
        _glass(lp, 3, 0, 4, 11)
    elif style in ("shoji", "shoji_full", "paper"):
        wood = rgb
        _rect(lp, 0, 0, 15, 15, PAPER)
        _rect(uq, 0, 0, 15, 15, PAPER)
        for img in (lp, uq):
            for y in range(16):
                for x in range(16):
                    if img[x, y][:3] == PAPER:
                        img[x, y] = _shift(PAPER, rng.uniform(-4, 3))
        if style == "shoji":
            cols, up_rows, lo_rows = (5, 10), (4, 8, 12), (3,)
            kick = True
        elif style == "shoji_full":
            cols, up_rows, lo_rows = (7, 8), (7, 8), (7, 8)
            kick = False
        else:
            cols, up_rows, lo_rows = (4, 7, 10), (3, 6, 9, 12), ()
            kick = True
        for img, rows in ((uq, up_rows), (lp, lo_rows)):
            for y in range(16):
                for x in range(16):
                    if x in (0, 1, 14, 15) or x in cols or y in rows:
                        img[x, y] = _shift(wood, rng.uniform(-4, 4))
        _rect(uq, 0, 0, 15, 1, wood)
        if style == "paper":
            # A wooden lower leaf under a fine paper grid.
            _boards(lp, wood, rng, painted, width=4)
            _rect(lp, 0, 0, 15, 1, _shift(wood, 10)[:3])
        elif kick:
            _rect(lp, 0, 7, 15, 15, wood)
            _raised(lp, wood, 2, 9, 13, 13)
            _rect(lp, 0, 7, 15, 8, _shift(wood, 10)[:3])
        else:
            _rect(lp, 0, 14, 15, 15, wood)
    elif style == "jail":
        for img in (lp, uq):
            for y in range(16):
                for x in range(16):
                    img[x, y] = CLEAR
        bar = rgb
        for img in (lp, uq):
            for y in range(16):
                for x in (0, 1, 14, 15, 4, 7, 10):
                    img[x, y] = _shift(bar, (12 if x in (4, 7, 10) else 0) + rng.uniform(-3, 3))
        _rect(uq, 0, 0, 15, 1, bar)
        _rect(uq, 0, 14, 15, 15, bar)
        _rect(lp, 0, 0, 15, 1, bar)
        _rect(lp, 0, 13, 15, 15, bar)
        # The lock box on the latch stile.
        _rect(lp, 11, 2, 15, 6, _shift(bar, -14)[:3])
        _rect(lp, 13, 3, 13, 4, (18, 18, 18))
    elif style == "reinforced":
        _raised(uq, rgb, 2, 2, 13, 13, bevel=1)
        _raised(lp, rgb, 2, 2, 13, 12, bevel=1)
        for img, ys in ((uq, (1, 14)), (lp, (1, 13))):
            for y in ys:
                for x in (1, 5, 10, 14):
                    img[x, y] = _shift(rgb, 40)
            _rect(img, 0, 7, 15, 8, _shift(rgb, -12)[:3])
    elif style == "warning":
        yellow, black = (232, 186, 28), (28, 28, 30)
        for y in range(9, 15):
            for x in range(16):
                lp[x, y] = (yellow if ((x + y) // 3) % 2 else black) + (255,)
        for y in range(0, 3):
            for x in range(16):
                uq[x, y] = (yellow if ((x + y) // 3) % 2 else black) + (255,)
    elif style == "windowed":
        _rect(uq, 4, 3, 11, 10, dark)
        _glass(uq, 5, 4, 10, 9)
    return lo, up


def edge(rgb, rng):
    return _canvas(_shift(rgb, -10)[:3], rng, 2)[0]


def door_icon(lower, upper):
    """Both halves squeezed into a door-shaped 8 x 16 in the middle of the slot."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    img.paste(upper.resize((8, 8), Image.NEAREST), (4, 0))
    img.paste(lower.resize((8, 8), Image.NEAREST), (4, 8))
    return img


def textures():
    out = {}
    for name, v in DOORS.items():
        lower, upper = faces(name)
        out[name + "_lower"] = lower
        out[name + "_upper"] = upper
        out[name + "_edge"] = edge(v[4], random.Random(_seed(name) + 1))
        out[name + "_icon"] = door_icon(lower, upper)
    return out


# --------------------------------------------------------------------------------------------
# Models -- left hinge, closed, inside to the north; the open and reversed poses as gen_doors
# --------------------------------------------------------------------------------------------

def _gd():
    import gen_doors
    return gen_doors


def saloon_leaf(upper):
    """The saloon door's short leaf: from SALOON_FOOT in the lower half to SALOON_TOP in the
    upper, on the outside face like any inswing leaf (the door is drawn centred by
    DoorCentringModel)."""
    y0, y1 = (0, SALOON_TOP) if upper else (SALOON_FOOT, 16)
    el = box(0, y0, Z0, 16, y1, Z1, "#edge")
    el["faces"]["south"]["texture"] = "#face"
    el["faces"]["north"]["texture"] = "#face"
    return [el]


def geometry():
    """The shared parents: elements only, by hardware kind, half, hinge, swing and pose."""
    gd = _gd()
    out = {}
    for kind in ("lever", "knob", "none", "saloon"):
        for half in ("lower", "upper"):
            upper = half == "upper"
            els = saloon_leaf(upper) if kind == "saloon" else gd.leaf(upper, Z0, Z1)
            if not upper and kind == "lever":
                els = els + gd.lever(Z0, Z1)
            elif not upper and kind == "knob":
                els = els + gd.knob(Z0, Z1)
            left = els
            left_open = gd._open(els)
            poses = {"left": left, "right": sc._mirror_x(left), "left_open": left_open,
                     "right_open": sc._mirror_x(left_open)}
            for pose, elements in list(poses.items()):
                hinge = pose.split("_")[0]
                rest = pose[len(hinge):]
                out["wooddoor_geo_%s_%s_%s%s" % (kind, half, hinge, rest)] = elements
                out["wooddoor_geo_%s_%s_%s_out%s" % (kind, half, hinge, rest)] = gd._rounded(
                    sc._mirror_z(elements))
    return out


def _variants(name):
    """The model names a door needs: a Dutch door has no reversed ones."""
    out = []
    for half in ("lower", "upper"):
        for hinge in ("left", "right"):
            for rev in (("",) if dutch(name) else ("", "_out")):
                for open_ in ("", "_open"):
                    out.append("%s_%s%s%s" % (half, hinge, rev, open_))
    return out


def models():
    out = {}
    for name, elements in geometry().items():
        out[name] = {"elements": elements}
    for name, (style, _, kind, hw, _, _, _) in DOORS.items():
        for v in _variants(name):
            half = v.split("_")[0]
            tex = {"face": TEX_REF % ("%s_%s" % (name, half)), "edge": TEX_REF % (name + "_edge"),
                   "hw": TEX_REF % hw, "particle": TEX_REF % ("%s_%s" % (name, half))}
            out["%s_%s" % (name, v)] = {"parent": PARENT_REF % ("wooddoor_geo_%s_%s" % (kind, v)),
                                        "textures": tex}
        out[name + "_inventory"] = {"parent": "item/generated",
                                    "textures": {"layer0": TEX_REF % (name + "_icon")}}
    return out


SIDES = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def dutch_state(name):
    """A Dutch door: the upper half's open model while the door or its top (the reversed bit) is
    open; no reversed models, no closer."""
    parts = []
    for side, rot in SIDES:
        for half in ("lower", "upper"):
            for hinge in ("left", "right"):
                for open_ in (False, True):
                    for top in (False, True):
                        shown = open_ or (top and half == "upper")
                        model = "%s_%s_%s%s" % (name, half, hinge, "_open" if shown else "")
                        when = {"facing": side, "half": half, "hinge": hinge,
                                "open": str(open_).lower(), "reversed": str(top).lower(),
                                "swing": "false"}
                        apply = {"model": MODEL_REF % model}
                        if rot:
                            apply["y"] = rot
                        parts.append({"when": when, "apply": apply})
    return {"variants": {"inventory": {"model": MODEL_REF % (name + "_inventory")}},
            "multipart": parts}


def blockstates():
    gd = _gd()
    out = {}
    for name in DOORS:
        out[name] = dutch_state(name) if dutch(name) else gd.state_for(name)
    return out


# --------------------------------------------------------------------------------------------
# Lang and tab lines
# --------------------------------------------------------------------------------------------

def lang_entries(langs):
    out = [("tile.%s.name" % name, dict(zip(langs, v[6]))) for name, v in DOORS.items()]
    out += [(k, dict(zip(langs, v))) for k, v in MESSAGES.items()]
    return out


def tab_lines():
    return ['    initTabBlock(new %s("%s")); // %s' % (v[1], name, v[6][0])
            for name, v in DOORS.items()]
