"""Generates the shop window signs (#423): neon and LED OPEN signs, the flip OPEN/CLOSED card and
the store hours card, each in its mounts -- standing (the item), against glass, on a wall, hung
from the ceiling, and (the cards) hung on a glazed door's glass.

Writes, under modules/furnishings/src/main/resources/assets/csm:
  textures/blocks/furniture/market/opensign/   the faces (neon tubes on a black backer, lit and
                                               dark, with OptiFine _e emissive companions; the LED
                                               dot matrix, its border chasing in one; the cards)
  models/block/furniture/market/opensign/      every mount's model (a standing sign once per
                                               counter height it can sit on, a sign against glass
                                               once more reaching across to a pane)
  blockstates/<id>.json                        one per id
  lang/*.lang                                  each id's name, in place

The Java (`BlockShopSign`) reads the same boxes: `--fragments` prints the tab lines, which carry
them. Model space is north-facing with the sign's front to the north; see `ShopSignMount`.

  py -3 gen_shop_open_signs.py               write everything
  py -3 gen_shop_open_signs.py --check       write nothing; exit 1 on drift
  py -3 gen_shop_open_signs.py --fragments   print the tab registration lines
  py -3 gen_shop_open_signs.py --sheet PNG   write a contact sheet of the faces
"""
import argparse
import io
import json
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import life_safety_gen_common as LS  # noqa: E402  (the 3 x 5 pixel font)
import model_depth  # noqa: E402

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(REPO, "modules", "furnishings", "src", "main", "resources", "assets",
                      "csm")
SUB = "furniture/market/opensign"
TEX = "csm:blocks/%s/" % SUB
MODEL = "csm:%s/" % SUB
LOCALES = ("en_us", "de_de", "es_es", "sv_se")

# SHARED with SurfaceRest: how far below its cell a standing piece sits on each surface, px.
RESTS = (("floor", 0), ("counter", 1.5), ("sideboard", 2), ("table", 4), ("side_table", 7),
         ("tv_stand", 8), ("coffee_table", 9))
# SHARED with BlockShopSign.PANE_REACH_PX.
PANE_REACH = 7.0
MOUNTS = ("stand", "glass", "wall", "hang", "door")
SUFFIX = {"stand": "", "glass": "_glass", "wall": "_wall", "hang": "_hang", "door": "_door"}

# --- the signs ------------------------------------------------------------------------------------

# (id, kind, style, light, names (en, de, es, sv))
NEON = [
    ("neon_red_blue", (236, 36, 40), (40, 110, 255), "Red & Blue", "Rot & Blau", "rojo y azul",
     "röd och blå"),
    ("neon_red", (236, 36, 40), (236, 36, 40), "Red", "Rot", "rojo", "röd"),
    ("neon_pink_blue", (255, 70, 190), (40, 140, 255), "Pink & Blue", "Pink & Blau",
     "rosa y azul", "rosa och blå"),
    ("neon_green", (50, 240, 100), (50, 240, 100), "Green", "Grün", "verde", "grön"),
]
LED_RED = (255, 40, 30)
LED_BLUE = (40, 120, 255)


def sign_list():
    """Every sign: (base id, kind, style key, light, names)."""
    out = []
    for key, _l, _b, en, de, es, sv in NEON:
        out.append(("open_sign_" + key, "LIT", key, 10,
                    ("Neon OPEN Sign (%s)" % en, "Neon-Schild OPEN (%s)" % de,
                     "Letrero de neón OPEN (%s)" % es, "Neonskylt OPEN (%s)" % sv)))
    out.append(("open_sign_led", "LIT", "led", 8,
                ("LED OPEN Sign", "LED-Schild OPEN", "Letrero LED OPEN", "LED-skylt OPEN")))
    out.append(("open_sign_led_chase", "LIT", "led_chase", 8,
                ("LED OPEN Sign (Chasing Border)", "LED-Schild OPEN (Lauflicht-Rahmen)",
                 "Letrero LED OPEN (borde animado)", "LED-skylt OPEN (rinnande kant)")))
    out.append(("open_closed_flip_sign", "FLIP", "flip", 0,
                ("OPEN / CLOSED Flip Sign", "OFFEN / GESCHLOSSEN-Wendeschild",
                 "Cartel giratorio ABIERTO / CERRADO", "Vändskylt ÖPPET / STÄNGT")))
    out.append(("store_hours_card", "PRINTED", "hours", 0,
                ("Store Hours Card", "Öffnungszeiten-Schild", "Cartel de horario",
                 "Öppettidsskylt")))
    return out


MOUNT_NAMES = {
    "glass": ("Against Glass", "an Glas", "contra el cristal", "mot glas"),
    "wall": ("On Wall", "an der Wand", "en la pared", "på vägg"),
    "hang": ("Hanging", "hängend", "colgante", "hängande"),
    "door": ("On Door", "an der Tür", "en la puerta", "på dörr"),
}


def mounts_of(kind):
    return MOUNTS if kind != "LIT" else MOUNTS[:4]


# --- textures ---------------------------------------------------------------------------------------

BACKER = (18, 18, 22)


def _blank(w, h, col=(0, 0, 0, 0)):
    return Image.new("RGBA", (w, h), col)


def _noisy(w, h, base, seed, grain=6):
    import random
    rng = random.Random(seed)
    img = _blank(w, h)
    px = img.load()
    for y in range(h):
        for x in range(w):
            d = rng.randint(-grain, grain)
            px[x, y] = tuple(max(0, min(255, c + d)) for c in base) + (255,)
    return img


def _neon_masks():
    """The border tube and the OPEN tubes, 64 x 32 alpha masks drawn at 4x and brought down."""
    s = 4
    w, h = 64 * s, 32 * s
    border = Image.new("L", (w, h), 0)
    ImageDraw.Draw(border).rounded_rectangle([10, 10, w - 11, h - 11], radius=22, outline=255,
                                             width=8)
    letters = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(letters)
    lw = 8
    top, bot = 38, 90
    x = 34
    # O
    d.ellipse([x, top, x + 38, bot], outline=255, width=lw)
    x += 50
    # P
    d.line([(x + 4, top), (x + 4, bot)], fill=255, width=lw)
    d.line([(x + 4, top + 4), (x + 20, top + 4)], fill=255, width=lw)
    d.line([(x + 4, top + 28), (x + 20, top + 28)], fill=255, width=lw)
    d.arc([x + 6, top, x + 36, top + 32], -90, 90, fill=255, width=lw)
    x += 46
    # E
    d.line([(x + 4, top), (x + 4, bot)], fill=255, width=lw)
    for yy, ln in ((top + 4, 30), ((top + bot) // 2, 24), (bot - 4, 30)):
        d.line([(x + 4, yy), (x + ln, yy)], fill=255, width=lw)
    x += 42
    # N
    d.line([(x + 4, top), (x + 4, bot)], fill=255, width=lw)
    d.line([(x + 34, top), (x + 34, bot)], fill=255, width=lw)
    d.line([(x + 4, top + 2), (x + 34, bot - 2)], fill=255, width=lw)
    down = lambda m: m.resize((64, 32), Image.LANCZOS)
    glow = lambda m: m.filter(ImageFilter.GaussianBlur(7)).resize((64, 32), Image.LANCZOS)
    return down(border), down(letters), glow(border), glow(letters)


def neon_faces(letter, rim):
    """(lit face, dark face, lit emissive) for a neon sign: tubes on the black backer."""
    border, letters, gb, gl = _neon_masks()
    base = _noisy(64, 32, BACKER, hash(letter) & 0xFFFF, grain=3)
    lit, dark = base.copy(), base.copy()
    emis = _blank(64, 32)
    lp, dp, ep = lit.load(), dark.load(), emis.load()
    bp, lp_, gbp, glp = border.load(), letters.load(), gb.load(), gl.load()
    for y in range(32):
        for x in range(64):
            c = lp[x, y][:3]
            out = list(c)
            e = [0, 0, 0, 0]
            for mask, glowm, col in ((bp, gbp, rim), (lp_, glp, letter)):
                g = glowm[x, y] / 255.0 * 0.85
                out = [o + (k - o) * g * 0.6 for o, k in zip(out, col)]
                e = [max(e[i], int(col[i] * g)) for i in range(3)] + [max(e[3], int(255 * g))]
            for mask, col in ((bp, rim), (lp_, letter)):
                a = mask[x, y] / 255.0
                if a > 0.05:
                    core = [k + (255 - k) * 0.3 for k in col]
                    out = [o + (k - o) * a for o, k in zip(out, core)]
                    e = [int(e[i] + (core[i] - e[i]) * a) for i in range(3)] + [
                        max(e[3], int(255 * a))]
                    dc = dp[x, y][:3]
                    off = [k * 0.28 + 40 for k in col]
                    dp[x, y] = tuple(int(dc[i] + (off[i] - dc[i]) * a) for i in range(3)) + (255,)
            lp[x, y] = tuple(int(max(0, min(255, v))) for v in out) + (255,)
            ep[x, y] = tuple(max(0, min(255, v)) for v in e)
    return lit, dark, emis


# 5 x 7 dot glyphs for the LED sign.
LED_GLYPHS = {
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
}


def _led_dots(frame=None):
    """{(col, row): colour or None} on the 32 x 16 dot grid: OPEN, and the border ring (every
    dot, or for a chase frame every dot but each fourth, the gap moving on a dot a frame)."""
    dots = {}
    ring = [(c, 0) for c in range(32)] + [(31, r) for r in range(1, 16)] + [
        (c, 15) for c in range(30, -1, -1)] + [(0, r) for r in range(14, 0, -1)]
    for i, p in enumerate(ring):
        on = frame is None or (i + frame) % 4 != 0
        dots[p] = LED_BLUE if on else None
    for li, ch in enumerate("OPEN"):
        for r, row in enumerate(LED_GLYPHS[ch]):
            for c, bit in enumerate(row):
                if bit == "#":
                    dots[(4 + li * 6 + c, 4 + r)] = LED_RED
    return dots


def _led_face(dots, lit, emissive=False):
    img = _blank(64, 32) if emissive else _noisy(64, 32, (14, 14, 16), 7, grain=2)
    px = img.load()
    for (c, r), col in dots.items():
        x, y = c * 2, r * 2
        if col is None or not lit:
            if not emissive:
                tint = col or LED_BLUE
                px[x, y] = tuple(int(k * 0.22 + 18) for k in tint) + (255,)
            continue
        core = tuple(int(k + (255 - k) * 0.35) for k in col) + (255,)
        px[x, y] = core
        halo = tuple(int(k * 0.45) for k in col)
        for dx, dy in ((1, 0), (0, 1), (1, 1)):
            if emissive:
                px[x + dx, y + dy] = halo + (140,)
            else:
                b = px[x + dx, y + dy]
                px[x + dx, y + dy] = tuple(max(b[i], halo[i]) for i in range(3)) + (255,)
    return img


def led_faces(chase):
    """(lit, dark, emissive), the lit ones 8 frames tall for the chasing border."""
    if not chase:
        dots = _led_dots()
        return _led_face(dots, True), _led_face(dots, False), _led_face(dots, True, True)
    frames = [_led_dots(f) for f in range(4)]
    lit, emis = _blank(64, 32 * 4), _blank(64, 32 * 4)
    for i, dots in enumerate(frames):
        lit.paste(_led_face(dots, True), (0, 32 * i))
        emis.paste(_led_face(dots, True, True), (0, 32 * i))
    return lit, _led_face(_led_dots(), False), emis


CHASE_META = {"animation": {"frametime": 3}}


def _card(w, h, seed):
    return _noisy(w, h, (246, 246, 242), seed, grain=3)


def flip_faces():
    """(OPEN side, CLOSED side), 64 x 40: a white card, a black keyline, a small line and the
    big word."""
    out = []
    for small, big, col in (("COME IN", "OPEN", (10, 130, 64)), ("SORRY", "CLOSED", (200, 28, 28))):
        img = _card(64, 40, len(big))
        LS.frame(img, 2, 2, 62, 38, (20, 20, 20))
        LS.draw_text_centred(img, small, 32, 7, (20, 20, 20))
        LS.draw_text_centred(img, big, 32, 17, col, scale=2)
        LS.rect(img, 12, 31, 52, 32, col)
        out.append(img)
    return out


def hours_face():
    img = _card(32, 48, 11)
    LS.rect(img, 1, 1, 31, 15, (196, 30, 30))
    LS.draw_text_centred(img, "STORE", 16, 2, (250, 250, 250))
    LS.draw_text_centred(img, "HOURS", 16, 8, (250, 250, 250))
    ink = (24, 24, 24)
    for y, line in ((18, "MON-FRI"), (24, "9-9"), (31, "SAT-SUN"), (37, "10-6")):
        LS.draw_text_centred(img, line, 16, y, ink)
    LS.rect(img, 6, 44, 26, 45, (196, 30, 30))
    return img


def plain(col, seed, size=16, grain=4):
    return _noisy(size, size, col, seed, grain)


def chain():
    img = _blank(16, 16)
    for y in range(16):
        for x in (7, 8):
            if y % 4 != 3 or x == 7:
                img.putpixel((x, y), (150, 152, 158, 255) if y % 4 < 2 else (110, 112, 118, 255))
    return img


# Each face's share of its square sheet, as a model UV (1.12 refuses a texture that is not
# square unless it is an animation, whose frames must be square).
FACE_UV = {"lit": (0, 0, 16, 8), "flip": (0, 0, 16, 10), "hours": (0, 0, 32 / 3, 16)}


def square(img):
    """The face in the top left of the smallest square sheet that holds it."""
    side = max(img.width, img.height)
    out = _blank(side, side)
    out.paste(img, (0, 0))
    return out


def square_frames(img, frame_h):
    """An animation's frames, each put on its own square, stacked."""
    n = img.height // frame_h
    side = max(img.width, frame_h)
    out = _blank(side, side * n)
    for i in range(n):
        out.paste(img.crop((0, i * frame_h, img.width, (i + 1) * frame_h)), (0, i * side))
    return out


def textures():
    """{name: (image, mcmeta or None)}."""
    out = {}
    for key, letter, rim, *_ in NEON:
        lit, dark, emis = neon_faces(letter, rim)
        out[key + "_on"] = (square(lit), None)
        out[key + "_off"] = (square(dark), None)
        out[key + "_on_e"] = (square(emis), None)
    for key, chase in (("led", False), ("led_chase", True)):
        lit, dark, emis = led_faces(chase)
        meta = CHASE_META if chase else None
        fix = (lambda i: square_frames(i, 32)) if chase else square
        out[key + "_on"] = (fix(lit), meta)
        out[key + "_off"] = (square(dark), None)
        out[key + "_on_e"] = (fix(emis), meta)
    opened, closed = flip_faces()
    out["flip_open"] = (square(opened), None)
    out["flip_closed"] = (square(closed), None)
    out["hours"] = (square(hours_face()), None)
    out["card_back"] = (_card(16, 16, 5), None)
    out["backer"] = (plain(BACKER, 1, grain=3), None)
    out["metal"] = (plain((52, 54, 58), 2), None)
    out["cup"] = (plain((196, 206, 212), 3, grain=5), None)
    out["string"] = (plain((60, 52, 44), 4, grain=5), None)
    out["chain"] = (chain(), None)
    return out


# --- models -------------------------------------------------------------------------------------

def el(frm, to, faces, rot=None):
    """A box; faces maps a face to a texture key or (key, uv)."""
    e = {"from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": {}}
    for f, spec in faces.items():
        if isinstance(spec, tuple):
            e["faces"][f] = {"texture": "#" + spec[0], "uv": list(spec[1])}
        else:
            e["faces"][f] = {"texture": "#" + spec}
    if rot:
        e["rotation"] = rot
    return e


ALL = ("north", "south", "east", "west", "up", "down")


def box(frm, to, tex, skip=()):
    return el(frm, to, {f: tex for f in ALL if f not in skip})


def panel(x0, x1, y0, y1, z0, z1, front, back, edge, uv, back_uv=None):
    """A sign panel: front on its north face (its share uv of the sheet), back on its south,
    edges round."""
    faces = {"north": (front, uv), "south": (back, back_uv) if back_uv else back}
    for f in ("east", "west", "up", "down"):
        faces[f] = edge
    return el([x0, y0, z0], [x1, y1, z1], faces)


def lit_geometry(mount, deep):
    """A neon (deep 0.5) or LED (deep 1) sign: 12 x 6 px, front north."""
    d = deep
    if mount == "stand":
        return [box([3, 0, 6.5], [13, 0.75, 9.5], "metal"),
                box([4.5, 0.75, 7.75], [5.5, 1.5, 8.25], "metal", ("up", "down")),
                box([10.5, 0.75, 7.75], [11.5, 1.5, 8.25], "metal", ("up", "down")),
                panel(2, 14, 1.5, 7.5, 8 - d / 2, 8 + d / 2, "face", "backer", "backer", FACE_UV["lit"])]
    if mount == "glass":
        return [panel(2, 14, 6, 12, 0.5, 0.5 + d, "face", "backer", "backer", FACE_UV["lit"]),
                box([3, 11, 0], [4, 12, 0.5], "cup"),
                box([12, 11, 0], [13, 12, 0.5], "cup")]
    if mount == "wall":
        z1 = 15
        return [panel(2, 14, 5, 11, z1 - d, z1, "face", "backer", "backer", FACE_UV["lit"]),
                box([3, 9.5, z1], [4, 10.5, 16], "metal", ("north",)),
                box([12, 9.5, z1], [13, 10.5, 16], "metal", ("north",)),
                box([3, 5.5, z1], [4, 6.5, 16], "metal", ("north",)),
                box([12, 5.5, z1], [13, 6.5, 16], "metal", ("north",))]
    if mount == "hang":
        return [panel(2, 14, 7, 13, 8 - d / 2, 8 + d / 2, "face", "backer", "backer", FACE_UV["lit"]),
                el([3.25, 13, 8], [3.75, 16, 8], {"north": "chain", "south": "chain"}),
                el([12.25, 13, 8], [12.75, 16, 8], {"north": "chain", "south": "chain"}),
                el([3.5, 13, 7.75], [3.5, 16, 8.25], {"east": "chain", "west": "chain"}),
                el([12.5, 13, 7.75], [12.5, 16, 8.25], {"east": "chain", "west": "chain"})]
    raise ValueError(mount)


def _strings(x0, x1, y, z0, z1, length):
    """Two strings from a card's top corners up to a hook between them, at 22.5 degrees."""
    t = 0.15
    return [el([x0 + 0.6, y, z0], [x0 + 0.6 + length, y + t, z1],
               {f: "string" for f in ("north", "south", "up", "down")},
               {"angle": 22.5, "axis": "z", "origin": [x0 + 0.6, y + t / 2, (z0 + z1) / 2]}),
            el([x1 - 0.6 - length, y, z0], [x1 - 0.6, y + t, z1],
               {f: "string" for f in ("north", "south", "up", "down")},
               {"angle": -22.5, "axis": "z", "origin": [x1 - 0.6, y + t / 2, (z0 + z1) / 2]})]


def card_geometry(mount, w, h, glass_y, uv, back_uv):
    """A card w x h px, front north (OPEN, or the hours), back south. Against glass and on a wall
    it hangs from a suction hook on two strings; hung, from two strings to the ceiling."""
    x0, x1 = 8 - w / 2, 8 + w / 2
    half = (x1 - x0) / 2 - 0.6
    length = half / 0.9239 + 0.1
    rise = length * 0.3827
    if mount == "stand":
        return [box([x0 + 0.5, 0, 7], [x1 - 0.5, 0.5, 9], "cup"),
                panel(x0, x1, 0.5, 0.5 + h, 7.875, 8.125, "front", "back", "edge", uv, back_uv)]
    if mount in ("glass", "wall"):
        y0 = glass_y
        y1 = y0 + h
        if mount == "glass":
            zc0, zc1, hz0, hz1 = 0.25, 0.5, 0, 0.35
        else:
            zc0, zc1, hz0, hz1 = 15.5, 15.75, 15.65, 16
        hook_y = y1 + rise
        return ([panel(x0, x1, y0, y1, zc0, zc1, "front", "back", "edge", uv, back_uv)]
                + _strings(x0, x1, y1 - 0.1, zc0 + 0.05, zc1 - 0.05, length)
                + [box([7.5, hook_y - 0.6, hz0], [8.5, hook_y + 0.4, hz1], "cup")])
    if mount == "hang":
        y0 = 16 - h - 5
        return [panel(x0, x1, y0, y0 + h, 7.875, 8.125, "front", "back", "edge", uv, back_uv),
                el([x0 + 1, y0 + h, 8], [x0 + 1.15, 16, 8], {"north": "string", "south": "string"}),
                el([x1 - 1.15, y0 + h, 8], [x1 - 1, 16, 8], {"north": "string", "south": "string"})]
    raise ValueError(mount)


def geometry(style, mount):
    if style.startswith("neon"):
        return lit_geometry(mount, 0.5)
    if style.startswith("led"):
        return lit_geometry(mount, 1.0)
    if style == "flip":
        return card_geometry(mount, 8, 5, 6, FACE_UV["flip"], FACE_UV["flip"])
    if style == "hours":
        return card_geometry(mount, 6, 9, 4, FACE_UV["hours"], None)
    raise ValueError(style)


def bounds(elements):
    lo, hi = [99.0] * 3, [-99.0] * 3
    for e in elements:
        if "rotation" in e:
            # A string: its unturned box is close enough, its far end is the hook's.
            pass
        for i in range(3):
            lo[i] = min(lo[i], e["from"][i], e["to"][i])
            hi[i] = max(hi[i], e["from"][i], e["to"][i])
    return lo + hi


def moved(elements, dy=0.0, dz=0.0):
    out = json.loads(json.dumps(elements))
    for e in out:
        e["from"][1] = round(e["from"][1] - dy, 4)
        e["to"][1] = round(e["to"][1] - dy, 4)
        e["from"][2] = round(e["from"][2] + dz, 4)
        e["to"][2] = round(e["to"][2] + dz, 4)
        if "rotation" in e:
            o = e["rotation"]["origin"]
            e["rotation"]["origin"] = [o[0], round(o[1] - dy, 4), round(o[2] + dz, 4)]
    return out


def textures_of(style):
    """The model's texture keys for a style, at their default (lit / OPEN to the front)."""
    if style.startswith("neon") or style.startswith("led"):
        return {"face": TEX + style + "_on", "backer": TEX + "backer", "metal": TEX + "metal",
                "cup": TEX + "cup", "chain": TEX + "chain", "particle": TEX + "backer"}
    front = TEX + ("flip_open" if style == "flip" else "hours")
    back = TEX + ("flip_closed" if style == "flip" else "card_back")
    return {"front": front, "back": back, "edge": TEX + "card_back", "cup": TEX + "cup",
            "string": TEX + "string", "particle": TEX + "card_back"}


def models():
    """{model name: model}, and {base id: {mount: box px}}."""
    out, boxes = {}, {}
    for base, kind, style, _light, _names in sign_list():
        boxes[base] = {}
        for mount in mounts_of(kind):
            geo_mount = "glass" if mount == "door" else mount
            geo = geometry(style, geo_mount)
            boxes[base][mount] = bounds(geo)
            if mount == "door":
                continue
            name = "%s%s" % (base, SUFFIX[mount])
            if mount == "stand":
                for rest, drop in RESTS:
                    out["%s_%s" % (name, rest)] = {"textures": textures_of(style),
                                                  "elements": moved(geo, dy=drop)}
            else:
                out[name] = {"textures": textures_of(style), "elements": geo}
                if mount == "glass":
                    out[name + "_pane"] = {"textures": textures_of(style),
                                           "elements": moved(geo, dz=-PANE_REACH)}
    out["empty"] = {"textures": {"particle": TEX + "card_back"}, "elements": []}
    return out, boxes


FACINGS = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}}


def blockstate(base, kind, style, mount):
    name = base + SUFFIX[mount]
    if mount == "door":
        return {"forge_marker": 1, "defaults": {"model": MODEL + "empty"},
                "variants": {"normal": [{}], "inventory": [{}]}}
    first = name + ("_floor" if mount == "stand" else "")
    variants = {"facing": FACINGS}
    if kind == "LIT":
        variants["lit"] = {"true": {"textures": {"face": TEX + style + "_on"}},
                           "false": {"textures": {"face": TEX + style + "_off"}}}
    elif kind == "FLIP":
        variants["closed"] = {
            "false": {"textures": {"front": TEX + "flip_open", "back": TEX + "flip_closed"}},
            "true": {"textures": {"front": TEX + "flip_closed", "back": TEX + "flip_open"}}}
    if mount == "stand":
        variants["rest"] = {r: {"model": MODEL + "%s_%s" % (name, r)} for r, _ in RESTS}
    if mount == "glass":
        variants["pane"] = {"false": {}, "true": {"model": MODEL + name + "_pane"}}
    variants["inventory"] = [{}]
    return {"forge_marker": 1, "defaults": {"model": MODEL + first}, "variants": variants}


def lang():
    values = {loc: {} for loc in LOCALES}
    for base, kind, _style, _light, names in sign_list():
        for mount in mounts_of(kind):
            key = "tile.%s%s.name" % (base, SUFFIX[mount])
            for i, loc in enumerate(LOCALES):
                n = names[i]
                if mount != "stand":
                    n = "%s (%s)" % (n, MOUNT_NAMES[mount][i])
                values[loc][key] = n
    return values


def fragments(boxes):
    lines = ["// --- CsmTabMarketStore, Signs & Tags ---"]
    hidden = ["// --- CsmTabFurnishingsHidden ---"]
    for base, kind, _style, light, names in sign_list():
        for mount in mounts_of(kind):
            line = ("initTabBlock(new BlockShopSign(\"%s\", ShopSignKind.%s, ShopSignMount.%s, "
                    "%d, new int[]{%s})); // %s" % (base + SUFFIX[mount], kind, mount.upper(), light,
                                                    _int_box(boxes[base][mount]), names[0]))
            (lines if mount == "stand" else hidden).append("    " + line)
    return "\n".join(lines + [""] + hidden)


def _int_box(b):
    """The box as whole pixels, outward (the Java takes ints)."""
    import math
    lo = [math.floor(v) for v in b[:3]]
    hi = [math.ceil(v) for v in b[3:]]
    return ", ".join(str(v) for v in lo + hi)


# --- writing -------------------------------------------------------------------------------------

def encode(data):
    return (json.dumps(data, indent=2, ensure_ascii=False) + "\n").encode("utf-8")


def png(img):
    buf = io.BytesIO()
    img.save(buf, format="PNG", optimize=False)
    return buf.getvalue()


def outputs():
    out = {}
    for name, (img, meta) in textures().items():
        path = os.path.join(ASSETS, "textures", "blocks", *SUB.split("/"), name + ".png")
        out[path] = png(img)
        if meta:
            out[path + ".mcmeta"] = encode(meta)
    mods, boxes = models()
    for name, model in mods.items():
        out[os.path.join(ASSETS, "models", "block", *SUB.split("/"), name + ".json")] = encode(
            model)
    for base, kind, style, _light, _names in sign_list():
        for mount in mounts_of(kind):
            out[os.path.join(ASSETS, "blockstates", base + SUFFIX[mount] + ".json")] = encode(
                blockstate(base, kind, style, mount))
    model_depth.separate_outputs(out, ASSETS, encode)
    return out, boxes


def lang_text(path, values):
    text = ""
    if os.path.exists(path):
        with open(path, encoding="utf-8", newline="") as fh:
            text = fh.read()
    eol = "\r\n" if "\r\n" in text else "\n"
    lines = text.replace("\r\n", "\n").split("\n")
    if lines and lines[-1] == "":
        lines.pop()
    seen = set()
    for i, line in enumerate(lines):
        key = line.split("=", 1)[0]
        if key in values:
            lines[i] = "%s=%s" % (key, values[key])
            seen.add(key)
    # New keys go after the PAWN sign's, together, in order.
    new = ["%s=%s" % (k, v) for k, v in values.items() if k not in seen]
    if new:
        at = next((i + 1 for i, l in enumerate(lines)
                   if l.startswith("tile.pawn_neon_sign.name=")), len(lines))
        lines[at:at] = new
    return eol.join(lines) + eol


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--fragments", action="store_true")
    ap.add_argument("--sheet", metavar="PNG")
    args = ap.parse_args()
    out, boxes = outputs()
    if args.fragments:
        print(fragments(boxes))
        return 0
    if args.sheet:
        tex = textures()
        names = [n for n in tex if not n.endswith("_e")]
        sheet = Image.new("RGBA", (4 * 140, ((len(names) + 3) // 4) * 90), (90, 90, 96, 255))
        for i, n in enumerate(names):
            img = tex[n][0]
            img = img.crop((0, 0, img.width, min(img.height, img.width)))
            k = min(128 // img.width, 64 // img.height) or 1
            img = img.resize((img.width * k, img.height * k), Image.NEAREST)
            sheet.paste(img, ((i % 4) * 140 + 4, (i // 4) * 90 + 4), img)
        sheet.save(args.sheet)
        print("Wrote " + args.sheet)
        return 0
    for loc, values in lang().items():
        out[os.path.join(ASSETS, "lang", loc + ".lang")] = lang_text(
            os.path.join(ASSETS, "lang", loc + ".lang"), values).encode("utf-8")
    drift = []
    for path, data in sorted(out.items()):
        old = None
        if os.path.exists(path):
            with open(path, "rb") as fh:
                old = fh.read()
        if old == data:
            continue
        # A checkout may have given a text file the platform's line endings.
        if old and not path.endswith(".png") and old.replace(b"\r\n", b"\n") == data.replace(
                b"\r\n", b"\n"):
            continue
        drift.append(os.path.relpath(path, REPO))
        if not args.check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "wb") as fh:
                fh.write(data)
    # The tab lines carry the boxes: each must be in its tab file as --fragments prints it.
    tabs = os.path.join(REPO, "modules", "furnishings", "src", "main", "java", "com",
                        "micatechnologies", "minecraft", "csm", "tabs")
    with open(os.path.join(tabs, "CsmTabMarketStore.java"), encoding="utf-8") as fh:
        java = fh.read()
    with open(os.path.join(tabs, "CsmTabFurnishingsHidden.java"), encoding="utf-8") as fh:
        java += fh.read()
    for line in fragments(boxes).splitlines():
        code = line.split(" // ")[0].strip()
        if code.startswith("initTabBlock") and code not in java:
            drift.append("tab line missing or stale: " + code)
    if args.check:
        for d in drift:
            print("drift: " + d)
        print("%d file(s) differ" % len(drift))
        return 1 if drift else 0
    print("%d file(s) written, %d generated" % (len(drift), len(out)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
