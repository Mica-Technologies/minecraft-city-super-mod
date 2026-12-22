#!/usr/bin/env python3
"""The intercom set of the Technology tab: the Micaplex wall paging station, the Micaplex desk
paging console and the Intercom Linker's sprite.

    python dev-env-utils/scripts/gen_technology_intercom.py
    python dev-env-utils/scripts/gen_technology_intercom.py --check
    python dev-env-utils/scripts/gen_technology_intercom.py --fragments   # boxes and names

- ``intercom_wall_panel``: a brushed stainless faceplate on a shallow back box, with a backlit
  character display, a louvred speaker, four zone keys with an LED each, ALL and TALK, and a
  black palm microphone hung in a clip, its coiled cord looping down to a socket on the plate.
- ``intercom_desk_console``: a charcoal console whose key deck slopes 22.5 degrees, with the same
  display, zone keys and a wide TALK bar, a row of sockets behind, and a gooseneck microphone.
- ``intercom_linker`` (item): a handheld tone-and-link tool with a green screen.

Each block wears one 128 px sheet at eight texels a model pixel, so sixteen uv units are sixteen
model pixels and a part standing proud of the face samples the face's art at its own place: a key
is drawn once, on the plate, and its box lifts it. The areas left over hold the other parts' art
and plain swatches. The display and the lit LED have an OptiFine ``_e`` companion.

The names and tab lines are not written here (--fragments prints the boxes and suggested names).
"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_technology_common as tc  # noqa: E402

N = 128
K = N // 16                 # texels a model pixel


class IntercomCatalogue(tc.TechCatalogue):
    """The Technology catalogue, leaving the lang files and the tab lines to be written by hand:
    the fragments are each block's box and every name in the four languages."""

    def lang_entries(self):
        return {}

    def fragments(self):
        out = []
        for b in self.blocks:
            out.append("%s\n    box in sixteenths: %s\n    %s"
                       % (b["registry"], b["java"], " | ".join(b["names"])))
        for it in self.items:
            out.append("%s (item)\n    %s" % (it["registry"], " | ".join(it["names"])))
        return "\n".join(out)


C = IntercomCatalogue("gen_technology_intercom.py", "technology/intercom", "technology/intercom",
                      assets=tc.ASSETS)

# ------------------------------------------------------------------------------------------
# Palette
# ------------------------------------------------------------------------------------------
STEEL = (178, 181, 184)
RECESS = (30, 32, 34)
ENGRAVE = (62, 65, 70)
BEZEL = (28, 29, 32)
LCD = (164, 216, 92)
LCD_INK = (28, 46, 20)
LED_ON = (70, 236, 96)
LED_DARK = (38, 66, 42)
KEY = (214, 216, 214)
KEY_INK = (34, 36, 40)
RED = (190, 34, 30)
RED_INK = (255, 240, 236)
RUBBER = (30, 31, 33)
CHARCOAL = (64, 67, 73)
CHARCOAL_INK = (206, 210, 214)

# The 5 x 7 character-display font, the letters the set uses.
FONT5 = {
    "A": "01110 10001 10001 11111 10001 10001 10001", "D": "11110 10001 10001 10001 10001 10001 11110",
    "E": "11111 10000 10000 11110 10000 10000 11111", "K": "10001 10010 10100 11000 10100 10010 10001",
    "L": "10000 10000 10000 10000 10000 10000 11111", "N": "10001 11001 11001 10101 10011 10011 10001",
    "O": "01110 10001 10001 10001 10001 10001 01110", "R": "11110 10001 10001 11110 10100 10010 10001",
    "T": "11111 00100 00100 00100 00100 00100 00100", "Y": "10001 10001 01010 00100 00100 00100 00100",
    "Z": "11111 00001 00010 00100 01000 10000 11111",
    "1": "00100 01100 00100 00100 00100 00100 01110", "2": "01110 10001 00001 00110 01000 10000 11111",
    "3": "01110 10001 00001 00110 00001 10001 01110", "4": "00010 00110 01010 10010 11111 00010 00010",
    " ": "00000 00000 00000 00000 00000 00000 00000",
}


def text5(img, text, x, y, colour):
    px = img.load()
    for i, ch in enumerate(text):
        for gy, row in enumerate(FONT5[ch].split()):
            for gx, bit in enumerate(row):
                if bit == "1":
                    px[x + i * 6 + gx, y + gy] = tuple(colour) + (255,)


def text5_centred(img, text, x0, x1, y, colour):
    text5(img, text, x0 + int(math.ceil((x1 - x0 - (len(text) * 6 - 1)) / 2.0)), y, colour)


# ------------------------------------------------------------------------------------------
# Art shared by the two sheets (texel coordinates)
# ------------------------------------------------------------------------------------------
def stamp(img, x0, y0, w, h, draw, k=8):
    """Draws a w x h texel patch k times larger, from what is under it, and reduces it."""
    x0, y0, w, h = int(x0), int(y0), int(w), int(h)
    big = img.crop((x0, y0, x0 + w, y0 + h)).resize((w * k, h * k), Image.NEAREST)
    draw(ImageDraw.Draw(big), k)
    img.paste(big.resize((w, h), Image.LANCZOS), (x0, y0))


def screw(img, cx, cy, angle):
    """A countersunk screw five texels across, its slot turned as a fitter leaves it."""
    def draw(d, k):
        m = 4 * k
        d.ellipse((m - 3.2 * k, m - 3.2 * k, m + 3.2 * k, m + 3.2 * k), fill=(104, 107, 111, 255))
        d.ellipse((m - 2.6 * k, m - 2.6 * k, m + 2.6 * k, m + 2.6 * k), fill=(206, 208, 210, 255))
        a = math.radians(angle)
        for b in (a, a + math.pi / 2):
            dx, dy = 1.9 * k * math.cos(b), 1.9 * k * math.sin(b)
            d.line((m - dx, m - dy, m + dx, m + dy), fill=(58, 60, 64, 255), width=int(1.0 * k))
    stamp(img, cx - 4, cy - 4, 8, 8, draw)


def brushed(img, x0, y0, x1, y1, base, seed, amount=5.0):
    """Stainless with a horizontal brush: streaks along each row, a soft sheen across the middle."""
    rng = random.Random(seed)
    px = img.load()
    for y in range(y0, y1):
        row = rng.uniform(-amount, amount)
        v = 0.0
        f = (y - y0) / float(max(1, y1 - y0 - 1))
        sheen = 9.0 * math.exp(-((f - 0.28) / 0.22) ** 2) - 7.0 * f
        for x in range(x0, x1):
            v = 0.86 * v + rng.uniform(-1.4, 1.4)
            px[x, y] = tc.clamp(tuple(c + row + v + sheen for c in base)) + (255,)


def matt(img, x0, y0, x1, y1, base, seed, amount=2.0):
    rng = random.Random(seed)
    px = img.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            d = rng.uniform(-amount, amount)
            px[x, y] = tc.clamp(tuple(c + d for c in base)) + (255,)


def key(img, x0, y0, x1, y1, base):
    """A moulded key: lit along the top, shaded at the foot, its corners softened."""
    for y in range(y0, y1):
        f = (y - y0) / float(y1 - y0 - 1)
        tc.rect(img, x0, y, x1, y + 1, tc.shade(base, 1.05 - 0.13 * f))
    tc.rect(img, x0, y0, x1, y0 + 1, tc.shade(base, 1.16))
    tc.rect(img, x0, y1 - 1, x1, y1, tc.shade(base, 0.72))
    for x in (x0, x1 - 1):
        for y in (y0, y1 - 1):
            tc.rect(img, x, y, x + 1, y + 1, tc.shade(base, 0.7))


def led(img, x, y, on):
    """An LED four texels by two, in a dark surround."""
    tc.rect(img, x - 1, y - 1, x + 5, y + 3, (52, 54, 58))
    tc.rect(img, x, y, x + 4, y + 2, LED_ON if on else LED_DARK)


def display(img, x0, y0, x1, y1):
    """The backlit display: a black bezel a texel or two wide and two character rows."""
    tc.rect(img, x0, y0, x1, y1, BEZEL)
    ix0, iy0, ix1, iy1 = x0 + 2, y0 + 1, x1 - 2, y1 - 1
    tc.rect(img, ix0, iy0, ix1, iy1, LCD)
    text5(img, "ZONE 1", ix0 + 2, iy0 + 1, LCD_INK)
    text5(img, "READY", ix0 + 2, iy0 + 9, LCD_INK)
    # a level meter at the right of the second row
    for i in range(3):
        tc.rect(img, ix1 - 8 + i * 2 + i // 3, iy1 - 3 - i * 2, ix1 - 7 + i * 2, iy1 - 1, LCD_INK)


def brand(img, rest, x, y, ink):
    """MICAPLEX (or MPX): the 3 x 5 font's M is too narrow to tell from an N this large, so the
    name's M is drawn five wide."""
    for gy, row in enumerate(("10001", "11011", "10101", "10001", "10001")):
        for gx, bit in enumerate(row):
            if bit == "1":
                tc.rect(img, x + gx, y + gy, x + gx + 1, y + gy + 1, ink)
    tc.draw_text(img, rest, x + 6, y, ink)


# ------------------------------------------------------------------------------------------
# Elements over a sheet: a uv unit is a model pixel
# ------------------------------------------------------------------------------------------
def element(frm, to, uvs, rot=None):
    """A box with a uv window per face it draws; rot is (axis, angle, origin)."""
    el = {"from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to],
          "faces": {f: tc.face("s", [round(v, 4) for v in uv]) for f, uv in uvs.items()}}
    if rot:
        el["rotation"] = {"origin": [round(v, 4) for v in rot[2]], "axis": rot[0], "angle": rot[1]}
    return el


class Swatches(object):
    """The plain areas of a sheet, by name: (x0, y0, x1, y1) in texels."""

    def __init__(self, areas):
        self.areas = areas

    def window(self, name, w, h):
        """A uv window w x h model pixels from the swatch, as much of it as there is, half a
        texel clear of its edges."""
        x0, y0, x1, y1 = [v / float(K) for v in self.areas[name]]
        m = 0.5 / K
        return [x0 + m, y0 + m, x0 + m + min(max(w, 0.06), x1 - x0 - 2 * m),
                y0 + m + min(max(h, 0.06), y1 - y0 - 2 * m)]

    def uvs(self, name, frm, to, faces):
        d = [to[i] - frm[i] for i in range(3)]
        size = {"north": (d[0], d[1]), "south": (d[0], d[1]), "east": (d[2], d[1]),
                "west": (d[2], d[1]), "up": (d[0], d[2]), "down": (d[0], d[2])}
        return {f: self.window(name, *size[f]) for f in faces}

    def box(self, frm, to, name, faces=tc.ALL, rot=None, art=None):
        uvs = self.uvs(name, frm, to, faces)
        uvs.update(art or {})
        return element(frm, to, uvs, rot)

    def octagon(self, cx, cz, r, y0, y1, name, top=True):
        """An upright octagonal post of inradius r (see life_safety_gen_common._octagon)."""
        a = r * math.tan(math.pi / 8)
        els = []
        for i, (h1, h2, turned) in enumerate(((r, a, 0), (a, r, 0), (r, a, 45), (a, r, 45))):
            eps = 0.004 * i
            frm, to = (cx - h1, y0, cz - h2), (cx + h1, y1 + eps, cz + h2)
            faces = (("east", "west") if h1 == r else ("north", "south")) + (("up",) if top else ())
            els.append(self.box(frm, to, name, faces,
                                ("y", 45, (cx, y0, cz)) if turned else None))
        return els


SIDES = ("east", "west", "up", "down")

# ------------------------------------------------------------------------------------------
# The wall paging station
# ------------------------------------------------------------------------------------------
# The plate is 12 x 14, placed as it is seen: u across from the left, v down from the top.
WALL_LEFT, WALL_TOP = 14.0, 15.0        # model x and y of the plate's top-left corner
PLATE_Z = 13.8

WS = Swatches({"mic": (97, 1, 123, 37), "micside": (97, 40, 111, 70), "cord": (113, 40, 121, 48),
               "steel": (0, 113, 40, 127), "black": (42, 113, 58, 127), "keyside": (60, 113, 72, 127),
               "redside": (74, 113, 86, 127), "box": (88, 113, 112, 127),
               "ptt": (113, 51, 121, 67), "slat": (0, 113, 60, 116)})

# texel rectangles on the plate
W_LCD = (10, 16, 62, 37)
W_GRILLE = (10, 42, 62, 70)
W_KEYS = [(10 + 14 * i, 79, 20 + 14 * i, 89) for i in range(4)]
W_ALL = (10, 93, 32, 103)
W_TALK = (36, 93, 62, 103)


@C.texture("wall_panel")
def tex_wall_panel():
    img = Image.new("RGBA", (N, N), RUBBER + (255,))
    brushed(img, 0, 0, 96, 112, STEEL, 601)
    tc.rect(img, 0, 0, 96, 1, (226, 228, 230))
    tc.rect(img, 0, 0, 1, 112, (212, 214, 216))
    tc.rect(img, 0, 111, 96, 112, (118, 121, 125))
    tc.rect(img, 95, 0, 96, 112, (134, 137, 141))
    for (x, y), a in zip(((6, 6), (90, 6), (6, 106), (90, 106)), (20, 64, 41, 8)):
        screw(img, x, y, a)
    brand(img, "ICAPLEX", 11, 7, ENGRAVE)
    tc.draw_text(img, "PA-4", 47, 7, (118, 122, 128))

    display(img, *W_LCD)

    # the speaker: a dark recess the louvres stand in, a shaded lip round it
    x0, y0, x1, y1 = W_GRILLE
    tc.rect(img, x0 - 1, y0 - 1, x1 + 1, y1 + 1, (132, 135, 139))
    tc.rect(img, x0, y1, x1 + 1, y1 + 1, (216, 218, 220))
    tc.rect(img, x0, y0, x1, y1, RECESS)
    for y in range(y0 + 1, y1, 2):
        for x in range(x0 + 1 + (y // 2) % 2, x1 - 1, 2):
            tc.rect(img, x, y, x + 1, y + 1, (12, 13, 14))

    for i, (x0, y0, x1, y1) in enumerate(W_KEYS):
        led(img, x0 + 3, y0 - 5, i == 0)
        key(img, x0, y0, x1, y1, KEY)
        text5_centred(img, str(i + 1), x0, x1, y0 + 1, KEY_INK)
    key(img, *W_ALL, base=KEY)
    text5_centred(img, "ALL", W_ALL[0], W_ALL[2], W_ALL[1] + 1, KEY_INK)
    key(img, *W_TALK, base=RED)
    text5_centred(img, "TALK", W_TALK[0], W_TALK[2], W_TALK[1] + 1, RED_INK)

    # the microphone's front, 26 x 36 texels at ten a model pixel
    mx0, my0, mx1, my1 = WS.areas["mic"]
    matt(img, mx0 - 1, my0 - 1, mx1 + 1, my1 + 1, (44, 45, 48), 602, 2)
    for y in range(my0, my1):
        f = (y - my0) / float(my1 - my0)
        for x in (mx0, mx1 - 1):
            tc.rect(img, x, y, x + 1, y + 1, (62, 63, 67) if x == mx0 else (28, 29, 31))
        if f < 0.04:
            tc.rect(img, mx0, y, mx1, y + 1, (74, 76, 80))
    # its sound slots, short at the ends as a round grille's are
    for i, inset in enumerate((6, 4, 3, 3, 3, 4, 6)):
        y = my0 + 6 + i * 3
        tc.rect(img, mx0 + inset, y, mx1 - inset, y + 1, (10, 10, 11))
        tc.rect(img, mx0 + inset, y + 1, mx1 - inset, y + 2, (72, 74, 78))
    brand(img, "PX", mx0 + 6, my0 + 27, (176, 179, 183))
    matt(img, 96, 39, 112, 71, (36, 37, 39), 603, 2)

    # a coil of the cord: plain, since the coils overlap in one plane round its bend and must match
    matt(img, 112, 39, 122, 49, (58, 59, 63), 610, 2)
    matt(img, 112, 50, 122, 68, (72, 74, 78), 604, 2)

    brushed(img, 0, 112, 41, 128, (166, 169, 173), 605, 4)
    matt(img, 41, 112, 59, 128, RUBBER, 606, 2)
    matt(img, 59, 112, 73, 128, (158, 160, 160), 607, 2)
    matt(img, 73, 112, 87, 128, (132, 24, 22), 608, 2)
    matt(img, 87, 112, 113, 128, (92, 95, 99), 609, 2)
    return img


def wall_part(rect, proud, side, back=PLATE_Z, faces=SIDES):
    """A part standing `proud` of the plate over a texel rectangle of its art."""
    u0, v0, u1, v1 = [t / float(K) for t in rect]
    frm = (WALL_LEFT - u1, WALL_TOP - v1, PLATE_Z - proud)
    to = (WALL_LEFT - u0, WALL_TOP - v0, back)
    return WS.box(frm, to, side, faces, art={"north": [u0, v0, u1, v1]})


def cord(path, z, r, pitch):
    """The coiled cord: a ring of the coil every `pitch` along the path, square across it (a
    22.5 degree step at a time, as elements turn), over a thinner core."""
    els = []
    pts = [(WALL_LEFT - u, WALL_TOP - v) for u, v in path]
    lengths = [math.dist(a, b) for a, b in zip(pts, pts[1:])]
    total = sum(lengths)

    def at(s):
        for (a, b), n in zip(zip(pts, pts[1:]), lengths):
            if s <= n or b is pts[-1]:
                f = min(1.0, s / n)
                return (a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)
            s -= n

    def bar(p, q, half, name, faces):
        """A square bar from p to q, turned to the nearest angle an element can take."""
        angle = math.degrees(math.atan2(-(q[0] - p[0]), q[1] - p[1]))
        angle = round(angle / 22.5) * 22.5
        while angle > 90:
            angle -= 180
        while angle <= -90:
            angle += 180
        h = math.dist(p, q) / 2.0
        cx, cy = (p[0] + q[0]) / 2.0, (p[1] + q[1]) / 2.0
        hx, hy = half, h
        if abs(angle) > 45:
            angle -= math.copysign(90, angle)
            hx, hy = h, half
        frm, to = (cx - hx, cy - hy, z - half), (cx + hx, cy + hy, z + half)
        els.append(WS.box(frm, to, name, faces,
                          ("z", angle, (cx, cy, z)) if angle else None))

    n = int(round(total / pitch))
    step = total / n
    for i in range(n):
        s = (i + 0.5) * step
        bar(at(s - 0.15), at(s + 0.15), r, "cord", ("north",) + SIDES)
    # the core between the rings: its straights whole, its bend in chords
    for p, q in zip(pts, pts[1:]):
        bar(p, q, r * 0.45, "black", ("north", "east", "west", "up", "down"))
    return els


def wall_panel():
    reg = "intercom_wall_panel"
    x1, y1 = WALL_LEFT, WALL_TOP
    x0, y0 = x1 - 12, y1 - 14
    # the plate, and the back box a little inside it
    els = [WS.box((x0, y0, PLATE_Z), (x1, y1, PLATE_Z + 0.4), "steel", SIDES + ("south",),
                  art={"north": [0, 0, 12, 14]}),
           WS.box((x0 + 0.5, y0 + 0.5, PLATE_Z + 0.4), (x1 - 0.5, y1 - 0.5, 16), "box",
                  SIDES + ("south",))]

    # the display, sunk in a bezel: the glass, then four bars round it
    els.append(wall_part(W_LCD, 0.22, "black"))
    a, b, c, d = W_LCD
    for r in ((a - 1, b - 1, c + 1, b + 1), (a - 1, d - 1, c + 1, d + 1),
              (a - 1, b + 1, a + 1, d - 1), (c - 1, b + 1, c + 1, d - 1)):
        u0, v0, u1, v1 = [t / float(K) for t in r]
        els.append(WS.box((x1 - u1, y1 - v1, PLATE_Z - 0.5), (x1 - u0, y1 - v0, PLATE_Z), "black",
                          ("north",) + SIDES))

    # the louvres, each tipped out at its foot
    u0, v0, u1, v1 = [t / float(K) for t in W_GRILLE]
    count = 7
    for i in range(count):
        cy = y1 - (v0 + (i + 0.5) * (v1 - v0) / count)
        frm, to = (x1 - u1 + 0.12, cy - 0.17, PLATE_Z - 0.2), (x1 - u0 - 0.12, cy + 0.17, PLATE_Z - 0.08)
        el = WS.box(frm, to, "steel", ("north", "up", "down"),
                    ("x", 22.5, (8, cy + 0.17, PLATE_Z - 0.1)))
        els.append(el)

    for r in W_KEYS + [W_ALL]:
        els.append(wall_part(r, 0.4, "keyside"))
    els.append(wall_part(W_TALK, 0.5, "redside"))

    # the microphone, hung in its clip; mu is its middle
    mu = 10.0

    def mic(du0, v0, du1, v1, z0, z1, faces=("north",) + SIDES, name="micside"):
        """A box of the microphone, its front from the microphone's art (26 x 36 texels over
        2.6 x 3.6), its other faces plain."""
        frm, to = (x1 - mu - du1, y1 - v1, z0), (x1 - mu - du0, y1 - v0, z1)
        ax, ay = WS.areas["mic"][0] / float(K), WS.areas["mic"][1] / float(K)
        q = 10.0 / K
        art = {"north": [ax + (du0 + 1.3) * q, ay + (v0 - 2.2) * q,
                         ax + (du1 + 1.3) * q, ay + (v1 - 2.2) * q]} if "north" in faces else {}
        return WS.box(frm, to, name, faces, art=art)

    els += [mic(-1.3, 2.55, 1.3, 4.9, 11.75, 13.2),
            mic(-1.05, 2.2, 1.05, 2.55, 11.95, 13.05, ("north", "east", "west", "up")),
            mic(-1.08, 4.9, 1.08, 5.4, 11.9, 13.1),
            mic(-0.75, 5.4, 0.75, 5.8, 12.05, 13.0),
            # the grille's raised panel
            mic(-1.05, 2.7, 1.05, 4.75, 11.5, 11.75)]
    # its press-to-talk bar, on the left as it hangs
    els.append(WS.box((x1 - mu + 1.3, y1 - 4.4, 12.1), (x1 - mu + 1.56, y1 - 2.9, 12.85), "ptt",
                      ("north", "south", "east", "up", "down")))
    # the clip: a steel plate screwed to the panel, a hook under the microphone's button
    els += [WS.box((x1 - mu - 0.8, y1 - 5.0, 13.55), (x1 - mu + 0.8, y1 - 1.55, PLATE_Z), "box",
                   ("north",) + SIDES),
            WS.box((x1 - mu - 0.5, y1 - 4.2, 13.2), (x1 - mu + 0.5, y1 - 3.0, 13.55), "black", SIDES)]
    # the strain relief, the cord and the socket it goes back into
    zc = 12.55
    els.append(WS.box((x1 - mu - 0.27, y1 - 6.5, zc - 0.27), (x1 - mu + 0.27, y1 - 5.8, zc + 0.27),
                      "black", ("north",) + SIDES))
    su, sv = 8.85, 9.3
    right, foot = 10.55, 11.2
    mid, bend = (su + right) / 2.0, (right - su) / 2.0
    path = [(mu, 6.45), (right, 7.8), (right, foot)]
    path += [(mid + bend * math.cos(math.radians(t)), foot + bend * math.sin(math.radians(t)))
             for t in (45, 90, 135, 180)]
    path += [(su, sv + 0.5)]
    els += cord(path, zc, 0.38, 0.45)
    els += [WS.box((x1 - su - 0.5, y1 - sv - 0.35, 12.1), (x1 - su + 0.5, y1 - sv + 0.55, 13.55),
                   "black", ("north",) + SIDES),
            WS.box((x1 - su - 0.7, y1 - sv - 0.55, 13.55), (x1 - su + 0.7, y1 - sv + 0.75, PLATE_Z),
                   "box", ("north",) + SIDES),
            WS.box((x1 - su - 0.3, y1 - sv - 0.6, zc - 0.27), (x1 - su + 0.3, y1 - sv - 0.35, zc + 0.27),
                   "black", ("north", "east", "west", "down"))]

    m = tc.model({"s": C.T("wall_panel"), "particle": C.T("wall_panel")}, els)
    m = tc.with_display(m, wall_display())
    add(reg, els, m, tc.names("Micaplex Wall Paging Station", "Micaplex Wandsprechstelle",
                              "Estación de Megafonía de Pared Micaplex",
                              "Micaplex Väggmonterad Utropsstation"))


def wall_display():
    return {
        "gui": {"rotation": [15, 205, 0], "translation": [0.5, 0, 0], "scale": [0.95] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.35] * 3},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.95] * 3},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0],
                                  "scale": [0.375] * 3},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0],
                                  "scale": [0.4] * 3},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0],
                                 "scale": [0.4] * 3},
    }


# ------------------------------------------------------------------------------------------
# The desk paging console
# ------------------------------------------------------------------------------------------
# Its deck is 12 x 6.5, turned up 22.5 degrees about its front edge. On the sheet the deck's art
# runs as its user sees it: u from the left, v from the back edge down to the front one.
DESK_LEFT, FRONT_Z, FRONT_Y = 14.0, 3.3, 1.05
DECK_LEN, DECK_T = 6.5, 0.72
TILT = -22.5
COS, SIN = math.cos(math.radians(22.5)), math.sin(math.radians(22.5))
DECK_END_Z, DECK_END_Y = FRONT_Z + DECK_LEN * COS, FRONT_Y + DECK_LEN * SIN
BACK_Z = 12.3
FOOT = 0.3

DS = Swatches({"side": (97, 1, 127, 41), "black": (97, 44, 111, 58), "keyside": (113, 44, 127, 58),
               "redside": (97, 61, 111, 75), "red": (113, 61, 127, 75), "neck": (97, 78, 103, 126),
               "foam": (106, 78, 126, 98), "steel": (106, 101, 126, 113), "rubber": (106, 115, 126, 127)})

D_LCD = (6, 3, 54, 22)
D_KEYS = [(6 + 16 * i, 28, 18 + 16 * i, 38) for i in range(4)]
D_ALL = (70, 28, 90, 38)
D_TALK = (6, 41, 90, 50)
D_TOP = 52                      # the flat behind the deck, 96 x 20 texels
D_BACK = 80                     # the back, 96 x 26 texels
D_FRONT = 110                   # the front lip, 96 x 6 texels


@C.texture("desk_console")
def tex_desk_console():
    img = Image.new("RGBA", (N, N), CHARCOAL + (255,))
    # the shell, a flat colour: its sides are several boxes in one plane, which must match
    for y in range(0, 52):
        f = y / 51.0
        tc.rect(img, 0, y, 96, y + 1, tc.shade(CHARCOAL, 1.06 - 0.1 * f))
    tc.rect(img, 0, 0, 96, 1, tc.shade(CHARCOAL, 1.3))
    tc.rect(img, 0, 51, 96, 52, tc.shade(CHARCOAL, 1.25))
    tc.frame(img, 3, 25 - 2, 93, 25 - 1, tc.shade(CHARCOAL, 0.7))

    display(img, *D_LCD)
    brand(img, "ICAPLEX", 57, 4, CHARCOAL_INK)
    # the call speaker: rows of holes under the name
    for y in range(12, 22, 2):
        for x in range(58, 90, 2):
            tc.rect(img, x, y, x + 1, y + 1, (20, 21, 23))
    for i, (x0, y0, x1, y1) in enumerate(D_KEYS):
        led(img, x0 + 4, y0 - 3, i == 0)
        key(img, x0, y0, x1, y1, KEY)
        text5_centred(img, str(i + 1), x0, x1, y0 + 1, KEY_INK)
    key(img, *D_ALL, base=KEY)
    text5_centred(img, "ALL", D_ALL[0], D_ALL[2], D_ALL[1] + 1, KEY_INK)
    key(img, *D_TALK, base=RED)
    text5_centred(img, "TALK", D_TALK[0], D_TALK[2], D_TALK[1] + 1, RED_INK)

    # the flat behind the deck: vent slots to the right of the microphone
    tc.rect(img, 0, D_TOP, 96, D_TOP + 20, tc.shade(CHARCOAL, 1.0))
    for i in range(4):
        y = D_TOP + 5 + i * 3
        tc.rect(img, 48, y, 88, y + 1, (22, 23, 25))
        tc.rect(img, 48, y + 1, 88, y + 2, tc.shade(CHARCOAL, 1.25))
    # the back: a recessed socket plate with a network socket, a line jack and power
    tc.rect(img, 0, D_BACK, 96, D_BACK + 26, tc.shade(CHARCOAL, 0.94))
    y = D_BACK + 6
    tc.rect(img, 12, y, 84, y + 14, (30, 31, 34))
    tc.rect(img, 16, y + 3, 26, y + 11, (150, 153, 156))
    tc.rect(img, 17, y + 4, 25, y + 10, (12, 12, 13))
    for x in range(18, 24, 2):
        tc.rect(img, x, y + 4, x + 1, y + 6, tc.PIN_GOLD)
    for cx, c in ((38, (176, 60, 50)), (50, (190, 192, 194))):
        tc.disc(img, cx, y + 7, 4, c)
        tc.disc(img, cx, y + 7, 2.1, (10, 10, 11))
    tc.disc(img, 72, y + 7, 4, (92, 95, 99))
    tc.disc(img, 72, y + 7, 2.9, (10, 10, 11))
    tc.disc(img, 72, y + 7, 1.0, (196, 160, 72))
    tc.rect(img, 0, D_FRONT, 96, D_FRONT + 6, tc.shade(CHARCOAL, 0.9))

    tc.rect(img, 96, 0, 128, 42, CHARCOAL)
    matt(img, 96, 43, 112, 59, RUBBER, 611, 2)
    matt(img, 112, 43, 128, 59, (158, 160, 160), 612, 2)
    matt(img, 96, 60, 112, 76, (132, 24, 22), 613, 2)
    matt(img, 112, 60, 128, 76, (222, 38, 32), 614, 3)
    # the gooseneck: a wound steel tube in black, a bright and a dark line to each turn
    for y in range(77, 128):
        for x in range(96, 105):
            f = (x - 97 + 0.5) / 6.0
            k = 0.7 + 0.7 * max(0.0, 1 - abs(f - 0.4) * 2)
            tc.rect(img, x, y, x + 1, y + 1, tc.shade((66, 68, 72) if y % 2 else (30, 31, 33), k))
    # foam, in tones close enough that the ball's boxes match where they share a plane
    rng = random.Random(615)
    px = img.load()
    for y in range(77, 99):
        for x in range(105, 128):
            v = rng.choice((29, 32, 34, 36))
            px[x, y] = (v, v, v + 2, 255)
    matt(img, 105, 100, 128, 114, (156, 159, 163), 616, 2)
    matt(img, 105, 114, 128, 128, (20, 20, 21), 617, 2)
    return img


def desk_console():
    reg = "intercom_desk_console"
    x1, x0 = DESK_LEFT, DESK_LEFT - 12
    tilt = ("x", TILT, (8, FRONT_Y, FRONT_Z))

    def seen(u0, v0, u1, v1):
        """The uv of an up face whose art runs as the user (at the north) sees it."""
        return [u1, v1, u0, v0]

    def deck(rect, proud, side):
        u0, v0, u1, v1 = [t / float(K) for t in rect]
        frm = (x1 - u1, FRONT_Y - 0.1, FRONT_Z + DECK_LEN - v1)
        to = (x1 - u0, FRONT_Y + proud, FRONT_Z + DECK_LEN - v0)
        return DS.box(frm, to, side, ("north", "south", "east", "west"), tilt,
                      {"up": seen(u0, v0, u1, v1)})

    sides = ("east", "west")
    top = DECK_END_Y
    els = [
        # the deck, the base under it, and the wedge between them in three steps the deck hides
        DS.box((x0, FRONT_Y - DECK_T, FRONT_Z), (x1, FRONT_Y, FRONT_Z + DECK_LEN), "side", sides,
               tilt, {"up": seen(0, 0, 12, DECK_LEN)}),
        DS.box((x0, FOOT, FRONT_Z), (x1, FRONT_Y, BACK_Z), "side", sides + ("down",),
               art={"north": [0, D_FRONT / 8.0, 12, (D_FRONT + 6) / 8.0]}),
        DS.box((x0, FRONT_Y, 5.15), (x1, 1.78, DECK_END_Z), "side", sides),
        DS.box((x0, 1.78, 6.9), (x1, 2.45, DECK_END_Z), "side", sides),
        DS.box((x0, 2.45, 8.3), (x1, 3.05, DECK_END_Z), "side", sides),
        DS.box((x0, FRONT_Y, DECK_END_Z), (x1, top, BACK_Z), "side", sides,
               art={"up": seen(0, D_TOP / 8.0, 12, (D_TOP + 20) / 8.0)}),
        DS.box((x0, FOOT, BACK_Z - 0.01), (x1, top, BACK_Z), "side", (),
               art={"south": [0, D_BACK / 8.0, 12, (D_BACK + 26) / 8.0]}),
    ]
    for fx in (x0 + 0.6, x1 - 1.9):
        for fz in (FRONT_Z + 0.6, BACK_Z - 1.9):
            els.append(DS.box((fx, 0, fz), (fx + 1.3, FOOT, fz + 1.3), "rubber",
                              ("north", "south", "east", "west", "down")))

    # the display in one slab, its bezel only drawn: one standing round it would hide the lower
    # row from a user looking along the deck
    els.append(deck(D_LCD, 0.25, "black"))
    # the LEDs stand as high as the keys, or the keys would hide them
    for x, y in (k[:2] for k in D_KEYS):
        els.append(deck((x + 3, y - 4, x + 9, y), 0.3, "black"))
    for r in D_KEYS + [D_ALL]:
        els.append(deck(r, 0.25, "keyside"))
    els.append(deck(D_TALK, 0.3, "redside"))

    # the gooseneck microphone: a collar on the flat, a tube that bends over the deck in two
    # steps, a red ring and a foam ball
    mx, mz = 11.2, 11.1
    y = top
    els += DS.octagon(mx, mz, 0.85, y, y + 0.4, "black")
    els += DS.octagon(mx, mz, 0.55, y + 0.4, y + 0.85, "steel")
    r = 0.27
    tube = DS.octagon(mx, mz, r, y + 0.85, 7.0, "neck", top=False)
    # the tube's flanks are in one plane from length to length: plain, so they match there
    plain = DS.window("black", 2 * r, 2.0)
    tube[0]["faces"]["east"]["uv"] = tube[0]["faces"]["west"]["uv"] = plain
    els += tube
    px, py, pz = mx, 7.0, mz

    def lean(half_x, half_z, lo, hi, name, angle, faces=tc.ALL):
        """A box along the leaning line from (px, py, pz), from lo to hi along it."""
        return DS.box((px - half_x, py + lo, pz - half_z), (px + half_x, py + hi, pz + half_z),
                      name, faces, ("x", angle, (px, py, pz)))

    walls = ("north", "south", "east", "west")
    for angle, length in ((-22.5, 1.35), (-45, 0.9)):
        el = lean(r, r, -0.11, length, "neck", angle, walls)
        el["faces"]["east"]["uv"] = el["faces"]["west"]["uv"] = plain
        els.append(el)
        py += length * math.cos(math.radians(angle))
        pz += length * math.sin(math.radians(angle))
    # the capsule's sleeve and the red ring, each two crossed boxes so their corners are cut
    for lo, hi, w, name in ((0, 0.4, 0.42, "black"), (0.4, 0.75, 0.6, "red")):
        els += [lean(w, w * 0.62, lo, hi, name, -45), lean(w * 0.62, w, lo + 0.03, hi - 0.03, name, -45)]
    # the ball: six boxes, whose corners all lie on about one sphere
    mid, a, b, c = 1.6, 0.82, 0.66, 0.42
    for hx, hy, hz in ((a, c, c), (c, a, c), (c, c, a), (b, b, c), (b, c, b), (c, b, b)):
        els.append(lean(hx, hz, mid - hy, mid + hy, "foam", -45))

    m = tc.model({"s": C.T("desk_console"), "particle": C.T("desk_console")}, els, ao=False)
    m = tc.with_display(m, tc.desk_display(0.85, 1.5))
    add(reg, els, m, tc.names("Micaplex Desk Paging Console", "Micaplex Tischsprechstelle",
                              "Consola de Megafonía de Escritorio Micaplex",
                              "Micaplex Utropskonsol för Skrivbord"))


# ------------------------------------------------------------------------------------------
# The linker's sprite
# ------------------------------------------------------------------------------------------
@C.texture("intercom_linker")
def tex_intercom_linker():
    """A tone-and-link tool, 32 px: a charcoal handset with blue grips and a probe tip, a green
    screen showing two stations joined, a link key and three small ones."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    edge, body, light = (34, 37, 43), (70, 75, 84), (104, 110, 120)
    blue, blue_d, blue_l = (44, 122, 204), (26, 78, 142), (108, 176, 240)
    # the probe: a brass tip in a black boot
    tc.rect(img, 15, 0, 17, 3, (226, 190, 96))
    tc.rect(img, 16, 0, 17, 3, (176, 138, 56))
    tc.rect(img, 14, 3, 18, 6, (28, 30, 34))
    tc.rect(img, 14, 3, 15, 6, (64, 68, 76))
    # the body, corners cut
    tc.rect(img, 9, 6, 23, 31, edge)
    tc.rect(img, 10, 5, 22, 32, edge)
    tc.rect(img, 10, 6, 22, 31, body)
    tc.rect(img, 10, 6, 22, 7, light)
    tc.rect(img, 10, 6, 11, 31, light)
    # the grips
    for x in (8, 22):
        tc.rect(img, x, 14, x + 2, 27, blue)
        tc.rect(img, x, 14, x + 2, 15, blue_l)
        tc.rect(img, x, 26, x + 2, 27, blue_d)
        for y in (17, 20, 23):
            tc.rect(img, x, y, x + 2, y + 1, blue_d)
    # the screen: two stations and the line between them
    tc.rect(img, 11, 8, 21, 17, (18, 22, 20))
    tc.rect(img, 12, 9, 20, 16, (30, 92, 56))
    lit = (130, 250, 150)
    for x, y in ((12, 13), (17, 9)):
        tc.rect(img, x, y, x + 3, y + 3, lit)
    for x, y in ((15, 13), (15, 12), (16, 12), (16, 11)):
        tc.rect(img, x, y, x + 1, y + 1, (220, 255, 226))
    # the link key and the keys under it
    tc.rect(img, 12, 19, 20, 23, (24, 118, 58))
    tc.rect(img, 12, 19, 20, 22, (52, 186, 92))
    tc.rect(img, 12, 19, 20, 20, (138, 236, 164))
    for i, c in enumerate(((206, 210, 216), (206, 210, 216), (214, 62, 52))):
        x = 12 + i * 3
        tc.rect(img, x, 25, x + 2, 27, c)
        tc.rect(img, x, 27, x + 2, 28, tc.shade(c, 0.6))
    return img


# ------------------------------------------------------------------------------------------
# Catalogue
# ------------------------------------------------------------------------------------------
def add(reg, els, m, names):
    """A block and its Forge blockstate: four facings, the item and `normal`."""
    state = tc.facing_state(C.M(reg), {"normal": [{}]})
    C.add(reg, "{%s}" % ", ".join("%g" % v for v in tc.extent(els)), names, {reg: m}, state)


wall_panel()
desk_console()
C.add_item("intercom_linker", None, tc.names("Intercom Linker", "Sprechanlagen-Verknüpfer",
                                             "Enlazador de Intercomunicador", "Snabbtelefonlänkare"),
           "intercom_linker")
tc.emissive(C, palette=[LCD, LED_ON], tol=1, skip=("linker",))

if __name__ == "__main__":
    sys.exit(C.main())
