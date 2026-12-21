#!/usr/bin/env python3
"""
gen_fire_protection.py -- the Life Safety module's building fire protection equipment.

Everything a building fights a fire with besides its alarm, and the new detection devices:

  * extinguishers on their brackets (ABC, CO2, water, class K);
  * cabinets with doors that open (extinguisher, hose, AED -- which chirps -- and the Knox box);
  * the standpipe (hose valve, riser pipe) and fire department connections (wall Siamese in brass
    and chrome, freestanding, Storz);
  * the riser room (alarm check valve, OS&Y valve, post indicator valve, backflow preventer, the
    water motor gong outside, which rings with the panel's horns);
  * the magnetic door holders, which hold a door open by redstone until the panel alarms;
  * wall sign plates;
  * in the Fire Alarm & Detection tab: a photoelectric smoke detector, a duct detector, a beam
    detector and a remote annunciator.

One catalogue says, for each block, the Java that constructs it (and so its box), its models,
blockstate and names in the four languages. The script writes, under the Life Safety module's
assets/csm:

  * textures/blocks/lifesafety/fireprotection/*.png
  * models/block/lifesafety/fireprotection/*.json
  * blockstates/<registry>.json
  * the tile names in all four lang files, kept in place by key

--fragments prints the tab registration lines, grouped by tab, which carry each block's box, so
the Java and the models are written from the same numbers.

Usage:
    python gen_fire_protection.py              # write everything
    python gen_fire_protection.py --check      # fail if the tree has drifted
    python gen_fire_protection.py --fragments  # print the tab registration lines

Requires Pillow.
"""
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from life_safety_gen_common import (  # noqa: E402
    Catalogue, bevel, box, clamp, cylinder_shading, disc, draw_text, draw_text_centred, face,
    facing_state,
    fill, frame, model, north_region, nsewud_state, pipe_x, pipe_z, post, rect, shade, text_width)

C = Catalogue("gen_fire_protection.py", "lifesafety/fireprotection", "lifesafety/fireprotection")
T = C.T
M = C.M

FP = "Fire Protection"
FA = "Fire Alarm & Detection"

RED = (188, 30, 36)
RED_DARK = (140, 20, 26)
WHITE = (232, 232, 226)
OFFWHITE = (214, 210, 196)
BEIGE = (206, 196, 170)
CHROME = (196, 200, 206)
STEEL = (122, 126, 132)
BRASS = (198, 158, 74)
BRONZE = (96, 76, 52)
BLACK = (34, 34, 36)
GREEN = (0, 140, 70)
YELLOW = (236, 190, 36)
GLASS_GLARE = (226, 238, 244)


def B(*v):
    """A box in sixteenths for the Java side, as the tab line writes it."""
    return "new int[]{%s}" % ", ".join("%g" % x for x in v)


def aabb(*v):
    return "new AxisAlignedBB(%s)" % ", ".join("%.6f" % (x / 16.0) for x in v)


# ==========================================================================================
# Textures
# ==========================================================================================
def flat(name, colour, grain=4, seed=1, size=16):
    C.textures[name] = lambda: fill(colour, size=size, grain=grain, seed=seed)


flat("red", RED, seed=2)
flat("red_dark", RED_DARK, seed=3)
flat("white", WHITE, seed=4, grain=3)
flat("beige", BEIGE, seed=5, grain=3)
flat("chrome", CHROME, seed=6, grain=6)
flat("steel", STEEL, seed=7, grain=5)
flat("brass", BRASS, seed=8, grain=7)
flat("bronze", BRONZE, seed=9, grain=5)
flat("black", BLACK, seed=10, grain=3)
flat("yellow", YELLOW, seed=11, grain=4)


def body(colour, label=None, seed=1):
    """An extinguisher shell's paint, with a label band wrapped round it: white, with a coloured
    rule for the agent class and rows of fine print. Every side of the octagonal shell samples a
    different column range, so nothing here depends on the column."""
    def draw():
        img = fill(colour, grain=3, seed=seed)
        if label:
            rect(img, 0, 8, 16, 12, (240, 238, 230))
            rect(img, 0, 8, 16, 9, label)
            px = img.load()
            rng = random.Random(seed)
            for y in (10, 11):
                for x in range(16):
                    if rng.random() < 0.5:
                        px[x, y] = (60, 60, 64, 255)
        # the shell's highlight near the top
        rect(img, 0, 5, 16, 6, shade(colour, 1.15))
        return img
    return draw


C.textures["ext_red"] = body(RED, seed=21)
C.textures["ext_red_label"] = body(RED, label=(20, 90, 200), seed=21)
C.textures["ext_silver"] = body(CHROME, seed=22)
C.textures["ext_silver_label"] = body(CHROME, label=(20, 120, 60), seed=22)
C.textures["ext_k_label"] = body(CHROME, label=(20, 20, 20), seed=23)


@C.texture("gauge")
def _gauge():
    img = fill(WHITE, grain=1)
    disc(img, 8, 8, 7, (30, 30, 30))
    disc(img, 8, 8, 6, (244, 244, 240))
    # green "charged" arc and the needle in it
    px = img.load()
    for y in range(16):
        for x in range(16):
            a = math.atan2(y + 0.5 - 8, x + 0.5 - 8)
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            if 4 < d < 6 and -2.2 < a < -0.9:
                px[x, y] = (30, 160, 60, 255)
    for k in range(5):
        px[8 + k // 2, 8 - k] = (200, 20, 20, 255)
    return img


@C.texture("hose")
def _hose():
    img = fill(BLACK, grain=5, seed=31)
    px = img.load()
    for y in range(0, 16, 3):
        for x in range(16):
            r, g, b, a = px[x, y]
            px[x, y] = shade((r, g, b), 1.5) + (a,)
    return img


@C.texture("hose_folds")
def _hose_folds():
    """Rack-folded fire hose seen from the front: red fabric in horizontal loops."""
    img = fill((196, 50, 44), grain=6, seed=32)
    for y in range(16):
        k = 0.7 + 0.45 * math.sin((y % 4) / 4.0 * math.pi)
        rect(img, 0, y, 16, y + 1, shade((196, 50, 44), k))
    return img


def door_glass(text_lines, colour):
    """A glass cabinet door 12 x 14 px (north face of x 2..14, y 1..15) on a 64 px texture: clear
    glass with glare, lettered in colour."""
    def draw():
        img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        x0, y0, x1, y1 = north_region((2, 1), (14, 15), 64)
        frame(img, x0, y0, x1, y1, WHITE, 1)
        px = img.load()
        for i in range(y1 - y0):
            for off in (10, 14, 34):
                x = x0 + i + off - 40
                if x0 + 1 <= x < x1 - 1 and (i // 3) % 4 != 0:
                    px[x, y1 - 1 - i] = GLASS_GLARE + (255,)
        y = y0 + 4
        for line in text_lines:
            draw_text_centred(img, line, (x0 + x1) / 2.0, y, colour)
            y += 7
        return img
    return draw


def door_solid(colour, text_lines, text_colour, louvre=False):
    def draw():
        img = fill(colour, size=64, grain=3, seed=41)
        x0, y0, x1, y1 = north_region((2, 1), (14, 15), 64)
        bevel(img, x0, y0, x1, y1, colour)
        y = y0 + 6
        for line in text_lines:
            draw_text_centred(img, line, (x0 + x1) / 2.0, y, text_colour)
            y += 7
        if louvre:
            for yy in range(y1 - 20, y1 - 6, 3):
                rect(img, x0 + 10, yy, x1 - 10, yy + 1, shade(colour, 0.6))
        # the handle
        rect(img, x0 + 4, (y0 + y1) // 2 - 4, x0 + 6, (y0 + y1) // 2 + 4, CHROME)
        return img
    return draw


C.textures["door_ext_glass"] = door_glass(["FIRE", "EXTINGUISHER"], RED)
C.textures["door_ext_red"] = door_solid(RED, ["FIRE", "EXTINGUISHER"], WHITE)
C.textures["door_hose"] = door_solid(RED, ["FIRE HOSE"], WHITE, louvre=True)


@C.texture("door_aed")
def _door_aed():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    x0, y0, x1, y1 = north_region((3, 2), (13, 14), 64)
    rect(img, x0, y0, x1, y1, WHITE)
    rect(img, x0, y0, x1, y0 + 14, GREEN)
    draw_text_centred(img, "AED", (x0 + x1) / 2.0, y0 + 2, WHITE, scale=2)
    # a window onto the AED
    rect(img, x0 + 5, y0 + 18, x1 - 5, y1 - 5, (0, 0, 0, 0))
    frame(img, x0 + 4, y0 + 17, x1 - 4, y1 - 4, shade(WHITE, 0.8))
    return img


@C.texture("aed_unit")
def _aed_unit():
    img = fill(YELLOW, grain=3, seed=51)
    rect(img, 4, 5, 12, 10, (40, 40, 40))
    disc(img, 8, 7.5, 1.6, (40, 170, 70))
    rect(img, 3, 12, 13, 13, shade(YELLOW, 0.7))
    return img


@C.texture("knox_front")
def _knox_front():
    img = fill(BRONZE, grain=4, seed=61)
    x0, y0, x1, y1 = north_region((5, 4), (11, 11), 16)
    bevel(img, x0, y0, x1, y1, BRONZE)
    disc(img, 8, 6.5, 1.1, (200, 190, 150))
    img.load()[8, 6] = (30, 30, 30, 255)
    rect(img, x0, y0 + 1, x0 + 1, y0 + 2, (60, 50, 40))
    rect(img, x0, y1 - 2, x0 + 1, y1 - 1, (60, 50, 40))
    return img


@C.texture("keys")
def _keys():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x in (6, 8, 10):
        rect(img, x, 6, x + 1, 10, BRASS)
        disc(img, x + 0.5, 6, 1.1, BRASS)
    return img


@C.texture("handwheel")
def _handwheel():
    """A handwheel seen from above: rim and four spokes, the rest clear (cutout)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            if 6 <= d <= 7.9 or d < 1.5 or ((abs(x - 7.5) < 0.9 or abs(y - 7.5) < 0.9) and d < 7):
                px[x, y] = RED + (255,)
    return img


@C.texture("plate_fdc_brass")
def _plate_fdc_brass():
    img = fill(BRASS, size=64, grain=6, seed=71)
    x0, y0, x1, y1 = north_region((2, 3), (14, 13), 64)
    frame(img, x0, y0, x1, y1, shade(BRASS, 0.7), 2)
    draw_text_centred(img, "AUTO SPKR", (x0 + x1) / 2.0, y0 + 4, shade(BRASS, 0.45))
    return img


@C.texture("plate_fdc_chrome")
def _plate_fdc_chrome():
    img = fill(CHROME, size=64, grain=6, seed=72)
    x0, y0, x1, y1 = north_region((2, 3), (14, 13), 64)
    frame(img, x0, y0, x1, y1, shade(CHROME, 0.7), 2)
    draw_text_centred(img, "STANDPIPE", (x0 + x1) / 2.0, y0 + 4, shade(CHROME, 0.4))
    return img


@C.texture("storz")
def _storz():
    img = fill(CHROME, grain=6, seed=73)
    disc(img, 8, 8, 6.5, shade(CHROME, 0.8))
    disc(img, 8, 8, 3.5, shade(CHROME, 1.1))
    for (x, y) in ((8, 1), (8, 14), (1, 8), (14, 8)):
        rect(img, x - 1, y - 1, x + 1, y + 1, shade(CHROME, 0.55))
    return img


@C.texture("cap_brass")
def _cap_brass():
    img = fill(BRASS, grain=6, seed=74)
    disc(img, 8, 8, 6, shade(BRASS, 0.85))
    for a in range(6):
        ang = a * math.pi / 3
        rect(img, int(8 + 5 * math.cos(ang)), int(8 + 5 * math.sin(ang)),
             int(8 + 5 * math.cos(ang)) + 1, int(8 + 5 * math.sin(ang)) + 1, shade(BRASS, 0.6))
    return img


@C.texture("cap_chrome")
def _cap_chrome():
    img = fill(CHROME, grain=6, seed=75)
    disc(img, 8, 8, 6, shade(CHROME, 0.85))
    return img


@C.texture("piv_head")
def _piv_head():
    img = fill(RED, grain=3, seed=81)
    x0, y0, x1, y1 = north_region((5, 12), (11, 15), 16)
    rect(img, x0 + 1, y0 + 1, x1 - 1, y1 - 1, BLACK)
    # "OPEN" in white is too long for six pixels: the window shows its first two letters.
    img.load()[x0 + 2, y0 + 1] = (240, 240, 240, 255)
    img.load()[x0 + 3, y0 + 1] = (240, 240, 240, 255)
    return img


@C.texture("gong_face")
def _gong_face():
    # Drawn over the dome's stepped rings, each ring's front showing its own band: lighter
    # toward the crown, a highlight, and the chrome bolt at the centre.
    img = fill(RED, grain=3, seed=91)
    disc(img, 8, 8, 5.6, shade(RED, 1.08))
    disc(img, 8, 8, 4.2, shade(RED, 1.16))
    disc(img, 8, 8, 2.4, shade(RED, 1.24))
    disc(img, 6.6, 6.6, 1.4, shade(RED, 1.45))
    disc(img, 8, 8, 1.0, CHROME)
    return img


@C.texture("smoke_face")
def _smoke_face():
    img = fill(WHITE, grain=2, seed=101)
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            a = math.atan2(y + 0.5 - 8, x + 0.5 - 8)
            if 3 < d < 5 and (int((a + math.pi) / (2 * math.pi) * 16) % 2 == 0):
                px[x, y] = shade(WHITE, 0.68) + (255,)
    px[10, 5] = (40, 200, 60, 255)
    return img


@C.texture("smoke_face_black")
def _smoke_face_black():
    """The photoelectric detector's black finish: the same face, the vents a lighter grey."""
    black = (30, 30, 32)
    img = fill(black, grain=2, seed=102)
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            a = math.atan2(y + 0.5 - 8, x + 0.5 - 8)
            if 3 < d < 5 and (int((a + math.pi) / (2 * math.pi) * 16) % 2 == 0):
                px[x, y] = (64, 64, 68, 255)
    px[10, 5] = (40, 200, 60, 255)
    return img


@C.texture("duct_front")
def _duct_front():
    img = fill((150, 152, 156), grain=3, seed=111)
    x0, y0, x1, y1 = north_region((2, 3), (14, 13), 16)
    bevel(img, x0 + 1, y0 + 1, x1 - 1, y1 - 1, (196, 208, 214))
    disc(img, 8, 8, 2, (70, 72, 76))
    img.load()[5, 5] = (220, 30, 30, 255)
    return img


@C.texture("beam_front")
def _beam_front():
    img = fill(OFFWHITE, grain=3, seed=121)
    disc(img, 8, 8, 3.2, (30, 30, 34))
    disc(img, 7.2, 7.2, 1.0, (120, 150, 190))
    img.load()[8, 4] = (40, 200, 60, 255)
    return img


# The remote annunciator (#403), a Silent Knight 5860: a grey keypad 9.1 x 7.4 x 1.5 in, at the
# home keypad's scale (1.38 px an inch) 12 x 10 px on the wall, 2 deep. Its face is drawn at 8
# texels a pixel on a 128 px texture so the key legends read. ANN_* are in face texels from the
# face's top-left corner as seen; TileEntityRemoteAnnunciatorRenderer keeps the LCD window and
# LED centres in pixels from the same numbers (x = 14 - fx / 8, y = 13 - fy / 8).
ANN_FROM = (2, 3, 14)
ANN_TO = (14, 13, 16)
ANN_GREY = (186, 186, 180)
# the LCD is the real unit's 4 lines x 20 characters: a window 60 x 22 texels (7.5 x 2.75 px), the
# 3:1 of a 20 x 4 character module's viewing area
ANN_LCD_BEZEL = (4, 8, 68, 34)
ANN_LCD = (6, 10, 66, 32)
ANN_LED_X = 76
ANN_LED_Y = (10.5, 16.5, 22.5, 28.5, 34.5)
ANN_LED_LABELS = ("PWR", "ALM", "SUP", "TBL", "SIL")
# (label, x0, y0, x1, y1, colour, legend colour): the function keys, larger than the number pad's
# as on the real unit, and the two arrow keys that step through the events
ANN_KEYS = (("ACK", 4, 40, 26, 55, (226, 224, 216), (40, 40, 40)),
            ("SIL", 28, 40, 50, 55, (232, 196, 64), (40, 40, 40)),
            ("RESET", 4, 58, 26, 73, (196, 44, 40), (244, 240, 236)),
            ("DRILL", 28, 58, 50, 73, (226, 224, 216), (40, 40, 40)),
            ("^", 53, 40, 61, 55, (210, 208, 200), (40, 40, 40)),
            ("v", 53, 58, 61, 73, (210, 208, 200), (40, 40, 40)))
ANN_PAD_X = (64, 74, 84)
ANN_PAD_Y = (40, 49, 58, 67)
ANN_PAD = ("123", "456", "789", "*0#")


def _ann_arrow(img, x0, y0, x1, y1, up, colour):
    cx = (x0 + x1) // 2
    cy = (y0 + y1) // 2
    for i in range(3):
        y = cy - 1 + i if up else cy + 1 - i
        rect(img, cx - i, y, cx + i + 1, y + 1, colour)


@C.texture("annunciator_face")
def _annunciator_face():
    img = fill(ANN_GREY, size=128, grain=2, seed=131)
    fx0, fy0, fx1, fy1 = north_region(ANN_FROM, ANN_TO, 128)
    bevel(img, fx0, fy0, fx1, fy1, ANN_GREY)

    def at(x0, y0, x1, y1):
        return fx0 + x0, fy0 + y0, fx0 + x1, fy0 + y1

    draw_text(img, "CSM 5860", fx0 + 4, fy0 + 2, (70, 70, 72))
    # the LCD: a dark bezel, the window unlit (the renderer backlights it)
    x0, y0, x1, y1 = at(*ANN_LCD_BEZEL)
    rect(img, x0, y0, x1, y1, (46, 46, 48))
    x0, y0, x1, y1 = at(*ANN_LCD)
    rect(img, x0, y0, x1, y1, (66, 78, 50))
    rect(img, x0, y0, x1, y0 + 1, (52, 62, 40))
    # the five LEDs, off, and their legends
    for (y, label) in zip(ANN_LED_Y, ANN_LED_LABELS):
        disc(img, fx0 + ANN_LED_X, fy0 + y, 2.2, (40, 40, 42))
        disc(img, fx0 + ANN_LED_X, fy0 + y, 1.6, (92, 92, 88))
        draw_text(img, label, fx0 + ANN_LED_X + 4, int(fy0 + y - 2), (54, 54, 56))
    # the keys
    for label, kx0, ky0, kx1, ky1, colour, legend in ANN_KEYS:
        x0, y0, x1, y1 = at(kx0, ky0, kx1, ky1)
        bevel(img, x0, y0, x1, y1, colour)
        if label in ("^", "v"):
            _ann_arrow(img, x0, y0, x1, y1, label == "^", legend)
        else:
            draw_text_centred(img, label, (x0 + x1) / 2.0, (y0 + y1) // 2 - 2, legend)
    for row, keys in enumerate(ANN_PAD):
        for col, key in enumerate(keys):
            x0, y0, x1, y1 = at(ANN_PAD_X[col], ANN_PAD_Y[row], ANN_PAD_X[col] + 8,
                                ANN_PAD_Y[row] + 7)
            bevel(img, x0, y0, x1, y1, (224, 222, 214))
            if key == "*":
                cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
                rect(img, cx - 1, cy, cx + 2, cy + 1, (40, 40, 40))
                rect(img, cx, cy - 1, cx + 1, cy + 2, (40, 40, 40))
            else:
                draw_text_centred(img, key, (x0 + x1) / 2.0, y0 + 1, (40, 40, 40))
    # the key lock and the screws at the corners
    disc(img, fx0 + 87, fy0 + 3.5, 1.6, (120, 120, 118))
    for (sx, sy) in ((2.5, 77.5), (93.5, 77.5)):
        disc(img, fx0 + sx, fy0 + sy, 1.2, (130, 130, 126))
    return img


flat("annunciator_grey", ANN_GREY, seed=132, grain=2)


@C.texture("magnet")
def _magnet():
    img = fill((70, 72, 76), grain=4, seed=141)
    disc(img, 8, 8, 6.5, (110, 114, 120))
    disc(img, 8, 8, 4.5, (70, 72, 76))
    disc(img, 8, 8, 2, (150, 154, 160))
    return img


flat("led_green", (60, 240, 90), grain=2, seed=151)
flat("led_off", (40, 60, 44), grain=2, seed=152)


# --- sign plates: 12 x 14 px (x 2..14, y 1..15) on a 64 px texture ---
def sign(bg, fg, lines, picto=None):
    """lines: (text, scale) from the top; picto(img, region) draws a pictogram above them."""
    def draw():
        img = fill(bg, size=64, grain=2, seed=161)
        x0, y0, x1, y1 = north_region((2, 1), (14, 15), 64)
        frame(img, x0, y0, x1, y1, shade(bg, 0.75), 1)
        cy = y0 + 4
        if picto:
            picto(img, (x0, y0, x1, y1), fg)
            cy = y0 + 32
        for text, scale in lines:
            w = text_width(text, scale)
            if w > (x1 - x0):
                raise ValueError("sign line too wide: %r" % text)
            draw_text_centred(img, text, (x0 + x1) / 2.0, cy, fg, scale)
            cy += 6 * scale + 1
        return img
    return draw


def picto_extinguisher(img, r, fg):
    x0, y0, x1, y1 = r
    cx = (x0 + x1) // 2
    rect(img, cx - 4, y0 + 10, cx + 4, y0 + 28, fg)          # body
    rect(img, cx - 2, y0 + 6, cx + 2, y0 + 10, fg)            # neck
    rect(img, cx - 5, y0 + 5, cx + 6, y0 + 7, fg)             # handle
    rect(img, cx + 6, y0 + 6, cx + 8, y0 + 18, fg)            # hose
    rect(img, cx + 8, y0 + 17, cx + 10, y0 + 20, fg)


def picto_hose(img, r, fg):
    x0, y0, x1, y1 = r
    cx, cy = (x0 + x1) / 2.0, y0 + 16
    px = img.load()
    for y in range(y0 + 2, y0 + 30):
        for x in range(x0 + 2, x1 - 2):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if (d < 12.5 and int(d) % 3 == 0) or d < 2:
                px[x, y] = clamp(fg) + (255,)
    rect(img, int(cx) + 10, int(cy), int(cx) + 12, int(cy) + 12, fg)


def picto_heart(img, r, fg):
    x0, y0, x1, y1 = r
    cx, cy = (x0 + x1) / 2.0, y0 + 14
    px = img.load()
    for y in range(y0 + 2, y0 + 30):
        for x in range(x0 + 2, x1 - 2):
            u, v = (x + 0.5 - cx) / 11.0, -(y + 0.5 - cy) / 11.0
            if (u * u + v * v - 1) ** 3 - u * u * v ** 3 <= 0:
                px[x, y] = clamp(fg) + (255,)
    # the lightning bolt through it, in the background colour
    bg = px[x0 + 3, y1 - 3]
    for k in range(9):
        px[int(cx) + 2 - k // 2, int(cy) - 6 + k] = bg
        px[int(cx) - 1 + k // 3, int(cy) + 1 + k // 2] = bg


C.textures["sign_extinguisher"] = sign(RED, WHITE, [("FIRE", 1), ("EXTINGUISHER", 1)],
                                       picto_extinguisher)
C.textures["sign_hose"] = sign(RED, WHITE, [("FIRE", 1), ("HOSE", 1)], picto_hose)
C.textures["sign_fdc"] = sign(RED, WHITE, [("FDC", 3), ("FIRE DEPT", 1), ("CONNECTION", 1)])
C.textures["sign_riser"] = sign(RED, WHITE, [("RISER", 2), ("ROOM", 2), ("SPRINKLER", 1),
                                             ("CONTROL", 1)])
C.textures["sign_fire_door"] = sign(WHITE, RED, [("FIRE", 2), ("DOOR", 2), ("KEEP", 1),
                                                 ("CLOSED", 1)])
C.textures["sign_aed"] = sign(GREEN, WHITE, [("AED", 2)], picto_heart)
flat("sign_back", (170, 172, 176), grain=2, seed=171)


# ==========================================================================================
# Blocks
# ==========================================================================================
def fp_prop(reg, box6, collides, names, models, state, tab=FP):
    C.add(reg, 'new BlockFireProtectionProp("%s", %s, %s)' % (reg, B(*box6),
                                                              "true" if collides else "false"),
          names, models, state, tab=tab)


# --- extinguishers -------------------------------------------------------------------------
def extinguisher_elements(body_tex, label_tex, kind, cz=12.5, r=1.8, y0=0.5, y1=11.5,
                          bracket=True):
    els = []
    if bracket:
        els += [box([6.5, 4, 15], [9.5, 10, 16], "steel"),
                box([7, 8.5, cz + r - 0.2], [9, 9.5, 15], "steel")]
    body = post(8, cz, r, y0, y1, "body")
    for el in body:
        for f, spec in el["faces"].items():
            if f not in ("up", "down"):
                spec["texture"] = "#label"
    els += body
    els += post(8, cz, r * 0.4, y1, y1 + 1, "chrome", bottom=False)
    top = y1 + 1
    els += [box([7, top, cz - 1.5], [9, top + 1, cz + 1.5], "chrome"),
            box([7.25, top + 1, cz - 2], [8.75, top + 1.5, cz + 2], "black")]
    if kind == "abc" or kind == "water":
        els.append(box([7.25, top + 0.1, cz - 2], [8.75, top + 0.9, cz - 1.5], "chrome",
                       faces=("east", "west", "up", "down")))
        els.append(box([7.3, top + 0.15, cz - 2.01], [8.7, top + 0.85, cz - 2], "gauge",
                       faces=("north",)))
    if kind == "co2":
        # the horn, clipped to the side of the body
        els += [box([8 + r + 0.2, y0 + 2, cz - 1.2], [8 + r + 2.2, y0 + 8, cz + 1.2], "black"),
                box([8 + r + 0.6, y0 + 8, cz - 0.4], [8 + r + 1.4, top + 0.6, cz + 0.4], "hose")]
    elif kind == "k":
        # the long discharge wand, clipped alongside
        els += [box([8 + r + 0.3, y0 + 1, cz - 0.3], [8 + r + 0.9, top + 0.5, cz + 0.3], "black"),
                box([8 + r + 0.1, y0 + 0.5, cz - 0.6], [8 + r + 1.1, y0 + 1.5, cz + 0.6], "black")]
    else:
        # the hose, down the front-right and into the strap
        els += [box([8 + r - 0.6, y0 + 3, cz - r - 0.4], [8 + r + 0.2, top + 0.5, cz - r + 0.4],
                    "hose"),
                box([8 + r - 0.8, y0 + 2, cz - r - 0.6], [8 + r + 0.4, y0 + 3.5, cz - r + 0.6],
                    "black")]
    return els


EXTINGUISHERS = [
    ("abc", "ext_red", "ext_red_label",
     ("ABC Dry Chemical Fire Extinguisher", "ABC-Pulverlöscher", "Extintor de polvo ABC",
      "ABC-pulversläckare")),
    ("co2", "ext_red", "ext_red", ("CO2 Fire Extinguisher", "CO2-Feuerlöscher",
                                   "Extintor de CO2", "Koldioxidsläckare")),
    ("water", "ext_silver", "ext_silver_label",
     ("Water Fire Extinguisher", "Wasserlöscher", "Extintor de agua", "Vattensläckare")),
    ("k", "ext_silver", "ext_k_label",
     ("Class K Fire Extinguisher", "Fettbrandlöscher (Klasse F)", "Extintor clase K",
      "Fettbrandsläckare (klass F)")),
]
for kind, body_tex, label_tex, names in EXTINGUISHERS:
    reg = "fire_extinguisher_" + kind
    tex = {"body": T(body_tex), "label": T(label_tex), "chrome": T("chrome"),
           "steel": T("steel"), "black": T("black"), "hose": T("hose"), "gauge": T("gauge"),
           "particle": T(body_tex)}
    fp_prop(reg, (4, 0, 8, 12, 14, 16), False, names,
            {reg: model(tex, extinguisher_elements(body_tex, label_tex, kind))},
            facing_state(M(reg)))


# --- cabinets ------------------------------------------------------------------------------
def cabinet_shell(tex, x0, y0, x1, y1, z_front, lip=1):
    """An open-fronted box against the wall: back, sides, top and bottom, lip thick."""
    return [box([x0, y0, 15], [x1, y1, 16], tex),
            box([x0, y0, z_front], [x0 + lip, y1, 15], tex),
            box([x1 - lip, y0, z_front], [x1, y1, 15], tex),
            box([x0 + lip, y1 - lip, z_front], [x1 - lip, y1, 15], tex),
            box([x0 + lip, y0, z_front], [x1 - lip, y0 + lip, 15], tex)]


def door_closed(x0, y0, x1, y1, z, tex, edge):
    return box([x0, y0, z - 0.5], [x1, y1, z], edge, per={"north": tex})


def door_open(x0, y0, x1, y1, z, tex, edge):
    """The door swung 90 degrees on its hinge at x0 (the viewer's right), out into the room.
    Its faces carry the closed door's UVs so the lettering is not stretched."""
    w = x1 - x0
    d = box([x0 - 0.5, y0, z - w], [x0, y1, z], edge)
    d["faces"]["east"] = face(tex, [16 - x1, 16 - y1, 16 - x0, 16 - y0])
    d["faces"]["west"] = face(tex, [16 - x0, 16 - y1, 16 - x1, 16 - y0])
    return d


def cabinet(reg, names, shell_tex, door_tex, door_edge, inside, rect6, alarmed=False,
            extra_tex=None):
    x0, y0, z0, x1, y1, _ = rect6
    tex = {"shell": T(shell_tex), "door": T(door_tex), "edge": T(door_edge),
           "particle": T(shell_tex)}
    tex.update(extra_tex or {})
    shell = cabinet_shell("shell", x0, y0, x1, y1, z0 + 0.5)
    closed = model(tex, shell + inside + [door_closed(x0, y0, x1, y1, z0 + 0.5, "door", "edge")])
    opened = model(tex, shell + inside + [door_open(x0, y0, x1, y1, z0 + 0.5, "door", "edge")])
    C.add(reg, 'new BlockFireProtectionCabinet("%s", %s, %s)'
          % (reg, B(*rect6), "true" if alarmed else "false"),
          names, {reg: closed, reg + "_open": opened},
          facing_state(M(reg), {"open": {"false": {}, "true": {"model": M(reg + "_open")}}}),
          tab=FP)


EXT_TEX = {"body": T("ext_red"), "label": T("ext_red_label"), "chrome": T("chrome"),
           "steel": T("steel"), "black": T("black"), "hose": T("hose"), "gauge": T("gauge")}
inside_ext = extinguisher_elements("ext_red", "ext_red_label", "abc", cz=12.8, r=1.6, y0=2,
                                   y1=11, bracket=False)
cabinet("extinguisher_cabinet_glass",
        ("Fire Extinguisher Cabinet (Glass Door)", "Feuerlöscherschrank (Glastür)",
         "Gabinete de extintor (puerta de vidrio)", "Brandsläckarskåp (glasdörr)"),
        "white", "door_ext_glass", "white", inside_ext, (2, 1, 9, 14, 15, 16),
        extra_tex=EXT_TEX)
cabinet("extinguisher_cabinet_steel",
        ("Fire Extinguisher Cabinet (Steel Door)", "Feuerlöscherschrank (Stahltür)",
         "Gabinete de extintor (puerta de acero)", "Brandsläckarskåp (ståldörr)"),
        "red", "door_ext_red", "red", inside_ext, (2, 1, 9, 14, 15, 16), extra_tex=EXT_TEX)

inside_hose = ([box([3, 3, 11], [13, 12, 15], "folds")]
               + pipe_z(4, 13.5, 0.9, 11.5, 15, "brassx")
               + post(4, 12.5, 1.2, 12.6, 13.6, "wheel"))
cabinet("fire_hose_cabinet",
        ("Fire Hose Cabinet", "Wandhydrant (Schlauchschrank)",
         "Gabinete de manguera contra incendios", "Brandpostskåp"),
        "red", "door_hose", "red", inside_hose, (2, 1, 9, 14, 15, 16),
        extra_tex={"folds": T("hose_folds"), "brassx": T("brass"), "wheel": T("red_dark")})

inside_aed = [box([5, 4, 12], [11, 10, 15], "aed", per={"north": "aedf"}),
              box([7, 10, 13], [9, 11, 14], "black")]
cabinet("aed_cabinet",
        ("AED Cabinet", "AED-Wandschrank", "Gabinete de DEA", "Hjärtstartarskåp"),
        "white", "door_aed", "white", inside_aed, (3, 2, 10, 13, 14, 16), alarmed=True,
        extra_tex={"aed": T("yellow"), "aedf": T("aed_unit"), "black": T("black")})

cabinet("knox_box",
        ("Knox Box (Key Lock Box)", "Feuerwehr-Schlüsseldepot", "Caja de llaves para bomberos",
         "Nyckelskåp för räddningstjänsten"),
        "bronze", "knox_front", "bronze",
        [box([5.5, 4.5, 15], [10.5, 10.5, 15.1], "keys", faces=("north",))],
        (5, 4, 12, 11, 11, 16), extra_tex={"keys": T("keys")})


# --- standpipe and fire department connections -----------------------------------------------
fp_prop("standpipe_hose_valve", (5, 4, 5, 11, 12, 16), True,
        ("Standpipe Hose Valve", "Steigleitungs-Schlauchventil", "Válvula de manguera de columna seca",
         "Stigarledningsventil"),
        {"standpipe_hose_valve": model(
            {"red": T("red"), "brass": T("brass"), "cap": T("cap_brass"), "wheel": T("handwheel"),
             "particle": T("brass")},
            pipe_z(8, 8, 1.6, 12, 16, "red", front=False)
            + [box([6.4, 6.4, 9], [9.6, 9.6, 12], "brass")]
            + post(8, 10.5, 0.6, 9.6, 11, "brass", bottom=False)
            + [box([4.5, 11, 7], [11.5, 11.6, 14], "wheel", faces=("up", "down"))]
            + pipe_z(8, 7.2, 1.3, 6.5, 9, "brass", front=False)
            + pipe_z(8, 7.2, 1.6, 5.5, 6.5, "brass")
            + [box([6.4, 5.6, 5.49], [9.6, 8.8, 5.5], "cap", faces=("north",))])},
        facing_state(M("standpipe_hose_valve")))

# The Standpipe Riser is the red wall branch pipe of the connectable standpipe now, and
# gen_standpipe_system.py writes it.


def siamese(reg, names, metal, plate, cap):
    fp_prop(reg, (2, 3, 8, 14, 13, 16), True, names,
            {reg: model({"m": T(metal), "plate": T(plate), "cap": T(cap), "particle": T(metal)},
                        [box([2, 3, 15], [14, 13, 16], "m", per={"north": "plate"})]
                        + pipe_z(5, 7, 1.8, 10.5, 15, "m", front=False)
                        + pipe_z(11, 7, 1.8, 10.5, 15, "m", front=False)
                        + pipe_z(5, 7, 2.1, 9.5, 10.5, "cap")
                        + pipe_z(11, 7, 2.1, 9.5, 10.5, "cap"))},
            facing_state(M(reg)))


siamese("fdc_siamese_brass",
        ("Fire Department Connection (Brass)", "Feuerwehreinspeisung (Messing)",
         "Conexión para bomberos (latón)", "Brandförsörjningsanslutning (mässing)"),
        "brass", "plate_fdc_brass", "cap_brass")
siamese("fdc_siamese_chrome",
        ("Fire Department Connection (Chrome)", "Feuerwehreinspeisung (Chrom)",
         "Conexión para bomberos (cromo)", "Brandförsörjningsanslutning (krom)"),
        "chrome", "plate_fdc_chrome", "cap_chrome")

fp_prop("fdc_freestanding", (4, 0, 3, 12, 13, 11), True,
        ("Freestanding Fire Department Connection", "Freistehende Feuerwehreinspeisung",
         "Conexión para bomberos exenta", "Fristående brandförsörjningsanslutning"),
        {"fdc_freestanding": model(
            {"red": T("red"), "brass": T("brass"), "cap": T("cap_brass"), "particle": T("brass")},
            post(8, 8, 1.6, 0, 9, "red", top=False)
            + [box([4, 9, 6], [12, 12, 10], "brass")]
            + pipe_z(5.5, 10.5, 1.4, 4, 6, "brass", front=False)
            + pipe_z(10.5, 10.5, 1.4, 4, 6, "brass", front=False)
            + pipe_z(5.5, 10.5, 1.7, 3, 4, "cap")
            + pipe_z(10.5, 10.5, 1.7, 3, 4, "cap"))},
        facing_state(M("fdc_freestanding")))

fp_prop("fdc_storz", (3, 3, 9, 13, 13, 16), True,
        ("Storz Fire Department Connection", "Storz-Feuerwehreinspeisung",
         "Conexión Storz para bomberos", "Storz-anslutning för räddningstjänsten"),
        {"fdc_storz": model(
            {"chrome": T("chrome"), "storz": T("storz"), "particle": T("chrome")},
            [box([3, 3, 15], [13, 13, 16], "chrome")]
            + pipe_z(8, 8, 3, 10.5, 15, "chrome", front=False)
            + [box([4.5, 4.5, 9.5], [11.5, 11.5, 10.5], "chrome", per={"north": "storz"})])},
        facing_state(M("fdc_storz")))


# --- riser room ----------------------------------------------------------------------------
fp_prop("sprinkler_alarm_valve", (4, 0, 7, 12, 16, 16), True,
        ("Sprinkler Riser Alarm Check Valve", "Nassalarmventil (Sprinklersteigleitung)",
         "Válvula de alarma del rociador", "Larmventil för sprinklerstam"),
        {"sprinkler_alarm_valve": model(
            {"red": T("red"), "dark": T("red_dark"), "gauge": T("gauge"), "brass": T("brass"),
             "particle": T("red")},
            post(8, 11.5, 2.5, 0, 16, "red", top=False, bottom=False)
            + post(8, 11.5, 3.5, 4, 10, "dark")
            + pipe_x(12, 11.5, 0.6, 3.5, 12.5, "brass")
            + [box([3, 11, 9.5], [5.5, 13.5, 11], "brass", per={"north": "gauge"}),
               box([10.5, 11, 9.5], [13, 13.5, 11], "brass", per={"north": "gauge"})])},
        facing_state(M("sprinkler_alarm_valve")))

fp_prop("osy_gate_valve", (3, 0, 7, 13, 16, 16), True,
        ("OS&Y Gate Valve", "Absperrschieber mit steigender Spindel", "Válvula de compuerta OS&Y",
         "Slidventil med stigande spindel"),
        {"osy_gate_valve": model(
            {"red": T("red"), "dark": T("red_dark"), "brass": T("brass"), "wheel": T("handwheel"),
             "particle": T("red")},
            post(8, 11.5, 2.5, 0, 16, "red", top=False, bottom=False)
            + [box([4.5, 3, 8.5], [11.5, 9, 14.5], "dark"),
               box([5.5, 9, 9.5], [10.5, 10, 13.5], "dark"),
               box([5.5, 10, 7.5], [6.5, 13, 8.5], "red"),
               box([9.5, 10, 7.5], [10.5, 13, 8.5], "red"),
               box([5.5, 13, 7.5], [10.5, 14, 8.5], "red"),
               box([7.6, 9, 7.6], [8.4, 16, 8.4], "brass"),
               box([3.5, 14.5, 3.5], [12.5, 15.1, 12.5], "wheel", faces=("up", "down"))])},
        facing_state(M("osy_gate_valve")))

fp_prop("post_indicator_valve", (5, 0, 4, 11, 16, 12), True,
        ("Post Indicator Valve", "Hydrantenschieber mit Stellungsanzeige",
         "Válvula de poste indicador", "Ventilpost med lägesvisare"),
        {"post_indicator_valve": model(
            {"red": T("red"), "head": T("piv_head"), "steel": T("steel"), "particle": T("red")},
            post(8, 8, 2.2, 0, 12, "red", top=False)
            + [box([5, 12, 5], [11, 15, 11], "red", per={"north": "head"}),
               box([7.5, 15, 4], [8.5, 16, 12], "steel"),
               box([7, 15.5, 7], [9, 16, 9], "steel")])},
        facing_state(M("post_indicator_valve")))

fp_prop("fire_backflow_preventer", (0, 0, 4, 16, 14, 12), True,
        ("Fire Line Backflow Preventer", "Systemtrenner (Löschwasserleitung)",
         "Válvula antirretorno de la red de incendios", "Återströmningsskydd för brandvattenledning"),
        {"fire_backflow_preventer": model(
            {"red": T("red"), "bronze": T("bronze"), "steel": T("steel"), "wheel": T("handwheel"),
             "particle": T("red")},
            post(2.5, 8, 1.8, 0, 8, "red", top=False)
            + post(13.5, 8, 1.8, 0, 8, "red", top=False)
            + pipe_x(8, 8, 2, 0.7, 15.3, "red")
            + [box([5, 5.5, 5.5], [11, 11, 10.5], "bronze"),
               box([7.6, 11, 7.6], [8.4, 13, 8.4], "steel"),
               box([4.5, 13, 4.5], [11.5, 13.6, 11.5], "wheel", faces=("up", "down"))])},
        facing_state(M("fire_backflow_preventer")))

def gong_dome():
    """The gong's dome, crown out: stepped rings, each capped at the front with its band of the
    face texture, so the steps read as one rounded bell. (Each ring must be capped: an open ring
    shows its inside, as the first gong did.)"""
    els = [box([6, 6, 15.5], [10, 10, 16], "steel")]
    for r, z0, z1 in ((6.5, 13.6, 15.5), (5.6, 12.2, 13.6), (4.2, 11.1, 12.2), (2.4, 10.4, 11.1)):
        for el in pipe_z(8, 8, r, z0, z1, "red"):
            if "north" in el["faces"]:
                el["faces"]["north"]["texture"] = "#face"
            els.append(el)
    return els


# The water motor gong rings with the panel's horns: it is a sounder, and a sounder is six-way
# like every fire alarm appliance. Its sound is its own, a struck gong, not the electric bell.
C.add("water_motor_gong",
      'new BlockFireAlarmSounderFactory("water_motor_gong", "csm:water_motor_gong", %s)'
      % aabb(1.5, 1.5, 10.4, 14.5, 14.5, 16),
      ("Water Motor Gong", "Wassermotorglocke", "Campana hidráulica de alarma",
       "Vattenmotorklocka"),
      {"water_motor_gong": model({"red": T("red"), "face": T("gong_face"), "steel": T("steel"),
                                  "particle": T("red")}, gong_dome())},
      nsewud_state(M("water_motor_gong")), tab=FP)


# --- fire alarm bells ----------------------------------------------------------------------
# Three vibrating bells, the notification appliance before horns: a Simplex 4090 on its tan
# base and System Sensor's grey and red. They ring with the panel's horns and a sneak-click
# cycles the four patterns a bell circuit could ring (FireAlarmSoundSets.BELL).
BELL_TAN = (165, 145, 120)
BELL_GREY = (110, 116, 118)
BELL_RED = (190, 30, 45)

# The dome's stepped rings (radius, front z, back z), crown out, and the radius each ring's
# band is painted to on the 32 px face texture (the model's units doubled).
BELL_RINGS = ((7.0, 13.0, 16.0), (6.2, 11.4, 13.0), (4.8, 10.2, 11.4), (2.8, 9.6, 10.2))


def bell_face(colour, seed, cy=16):
    """A bell dome's face, seen from the front, its centre cy texels down: each ring's band a
    little lighter toward the crown, where the dome faces the light. Everything is round about
    the centre: half of each ring's octagon is turned 45 degrees and samples the texture turned
    with it, so an off-centre highlight would show four times."""
    def draw():
        img = fill(colour, size=32, grain=3, seed=seed)
        for (r, _, _), k in zip(BELL_RINGS, (0.94, 1.0, 1.08, 1.16)):
            disc(img, 16, cy, r * 2, shade(colour, k))
        return img
    return draw


# The Simplex dome sits a sixteenth higher than the others: its centre is 14 texels down.
C.textures["bell_face_tan"] = bell_face(BELL_TAN, 121, cy=14)
C.textures["bell_face_grey"] = bell_face(BELL_GREY, 122)
C.textures["bell_face_red"] = bell_face(BELL_RED, 123)
flat("bell_tan", BELL_TAN, seed=124, grain=3)
flat("bell_tan_dark", shade(BELL_TAN, 0.85), seed=125, grain=3)
flat("bell_grey", BELL_GREY, seed=126, grain=3)
flat("bell_red", BELL_RED, seed=127, grain=3)


@C.texture("bell_label_round")
def _bell_label_round():
    # System Sensor's round centre label: black, with a ring of fine white print. Drawn round
    # about the centre, since the octagon it is painted on is partly turned 45 degrees.
    img = fill(BLACK, size=32, grain=2, seed=128)
    px = img.load()
    for a in range(12):
        ang = a * math.pi / 6
        x, y = 16 + 3.2 * math.cos(ang), 16 + 3.2 * math.sin(ang)
        px[int(x), int(y)] = (180, 180, 176, 255)
    disc(img, 16, 16, 1.4, (70, 70, 72))
    return img


# The Simplex's label is square, so it is its own unturned element and can carry lines of
# print: the maker's mark across the top and the rating below it.
SIMPLEX_LABEL = ([6.0, 7.0, 9.4], [10.0, 11.0, 9.6])


@C.texture("bell_label_simplex")
def _bell_label_simplex():
    img = fill(BELL_TAN, size=32, grain=3, seed=129)
    x0, y0, x1, y1 = north_region(SIMPLEX_LABEL[0], SIMPLEX_LABEL[1], 32)
    rect(img, x0, y0, x1, y1, BLACK)
    px = img.load()
    rect(img, x0 + 1, y0 + 1, x1 - 1, y0 + 2, (232, 232, 226))
    for y in (y0 + 4, y0 + 6):
        for x in range(x0 + 1, x1 - 1, 2):
            px[x, y] = (200, 200, 196, 255)
    return img


def bell_dome(body, cy=8, label=None):
    """A bell's dome, crown out, from the gong's stepped rings; the System Sensor bells carry a
    round black label on the crown, the Simplex its square one (label=elements)."""
    els = []
    for r, z0, z1 in BELL_RINGS:
        for el in pipe_z(8, cy, r, z0, z1, body):
            if "north" in el["faces"]:
                el["faces"]["north"]["texture"] = "#face"
            els.append(el)
    if label is None:
        for el in pipe_z(8, cy, 1.9, 9.45, 9.6, "label"):
            els.append(el)
    else:
        els.extend(label)
    return els


def add_bell(reg, names, face, body, bb, extra=(), cy=8, label=None):
    textures = {"body": T(body), "face": T(face), "particle": T(body)}
    if label is None:
        textures["label"] = T("bell_label_round")
    else:
        textures["label"] = T("bell_label_simplex")
    C.add(reg,
          'new BlockFireAlarmSoundIndexFactory("%s", %s, FireAlarmSoundSets.BELL, '
          'FireAlarmSoundSets.BELL_NAMES)' % (reg, bb),
          names,
          {reg: model(dict(textures, **{"base": T("bell_tan_dark")}) if extra else textures,
                      list(extra) + bell_dome("body", cy, label))},
          nsewud_state(M(reg)), tab=FA)


# The Simplex's dome sits high on its base, whose foot shows below it.
add_bell("simplex_4090_bell",
         ("Simplex 4090 Fire Alarm Bell", "Simplex 4090 Feueralarmglocke",
          "Campana de alarma de incendio Simplex 4090", "Simplex 4090 brandlarmklocka"),
         "bell_face_tan", "bell_tan", aabb(1, 0.5, 9.45, 15, 16, 16),
         extra=[box([3.5, 0.5, 14.0], [12.5, 8.0, 16.0], "base")], cy=9,
         label=[box(SIMPLEX_LABEL[0], SIMPLEX_LABEL[1], "label", faces=("north",))])
add_bell("system_sensor_bell_grey",
         ("System Sensor Fire Alarm Bell (Grey)", "System Sensor Feueralarmglocke (grau)",
          "Campana de alarma de incendio System Sensor (gris)",
          "System Sensor brandlarmklocka (grå)"),
         "bell_face_grey", "bell_grey", aabb(1, 1, 9.45, 15, 15, 16))
add_bell("system_sensor_bell_red",
         ("System Sensor Fire Alarm Bell (Red)", "System Sensor Feueralarmglocke (rot)",
          "Campana de alarma de incendio System Sensor (roja)",
          "System Sensor brandlarmklocka (röd)"),
         "bell_face_red", "bell_red", aabb(1, 1, 9.45, 15, 15, 16))

# --- magnetic door holders -----------------------------------------------------------------
def holder_state(reg):
    return facing_state(M(reg), {"alarm": {"false": {}, "true": {"textures": {"led": T("led_off")}}}})


C.add("magnetic_door_holder",
      'new BlockMagneticDoorHolder("magnetic_door_holder", %s)' % B(5, 4, 12, 11, 12, 16),
      ("Magnetic Door Holder (Wall)", "Haftmagnet (Wand)", "Retenedor magnético de puerta (pared)",
       "Magnetisk dörrhållare (vägg)"),
      {"magnetic_door_holder": model(
          {"beige": T("beige"), "magnet": T("magnet"), "led": T("led_green"), "particle": T("beige")},
          [box([5, 4, 15], [11, 12, 16], "beige")]
          + pipe_z(8, 7.5, 2.5, 12.5, 15, "beige", front=False)
          + [box([5.5, 5, 12], [10.5, 10, 12.5], "beige", per={"north": "magnet"}),
             box([7.5, 10.6, 14.4], [8.5, 11.4, 15], "led")])},
      holder_state("magnetic_door_holder"), tab=FP)

C.add("magnetic_door_holder_floor",
      'new BlockMagneticDoorHolder("magnetic_door_holder_floor", %s)' % B(5, 0, 4, 11, 9, 12),
      ("Magnetic Door Holder (Floor)", "Haftmagnet (Boden)", "Retenedor magnético de puerta (suelo)",
       "Magnetisk dörrhållare (golv)"),
      {"magnetic_door_holder_floor": model(
          {"beige": T("beige"), "magnet": T("magnet"), "led": T("led_green"), "steel": T("steel"),
           "particle": T("beige")},
          post(8, 8, 2.5, 0, 1, "steel")
          + post(8, 8, 1, 1, 5.5, "steel", bottom=False)
          + [box([5.5, 4.5, 6.5], [10.5, 9, 10], "beige", per={"north": "magnet"}),
             box([7.5, 9, 8], [8.5, 9.4, 9], "led")])},
      holder_state("magnetic_door_holder_floor"), tab=FP)


# --- sign plates ---------------------------------------------------------------------------
SIGNS = [
    ("sign_extinguisher", ("Fire Extinguisher Sign", "Schild Feuerlöscher", "Señal de extintor",
                           "Skylt brandsläckare")),
    ("sign_hose", ("Fire Hose Sign", "Schild Löschschlauch", "Señal de manguera contra incendios",
                   "Skylt brandslang")),
    ("sign_fdc", ("Fire Department Connection Sign", "Schild Feuerwehreinspeisung",
                  "Señal de conexión para bomberos", "Skylt brandförsörjningsanslutning")),
    ("sign_riser", ("Sprinkler Riser Room Sign", "Schild Sprinklerzentrale",
                    "Señal de sala de válvulas de rociadores", "Skylt sprinklercentral")),
    ("sign_fire_door", ("Fire Door Keep Closed Sign", "Schild Brandschutztür geschlossen halten",
                        "Señal de puerta cortafuego mantener cerrada",
                        "Skylt branddörr hålls stängd")),
    ("sign_aed", ("AED Sign", "Schild AED", "Señal de DEA", "Skylt hjärtstartare")),
]
for tex_name, names in SIGNS:
    reg = tex_name[len("sign_"):] + "_sign"
    fp_prop(reg, (2, 1, 15, 14, 15, 16), False, names,
            {reg: model({"face": T(tex_name), "back": T("sign_back"), "particle": T(tex_name)},
                        [box([2, 1, 15.5], [14, 15, 16], "back", per={"north": "face"})])},
            facing_state(M(reg)))


# --- the "What to do in case of fire" placard ----------------------------------------------
# The framed notice hung beside a local alarm's pull station in older buildings, whose alarm
# rang in the building and nowhere else. Too much to say for a sign plate, so it is its own
# landscape board: 15 x 10 units, x 0.5..15.5 and y 3..13, on a 128 px texture (8 px a unit).
PLACARD = ((0.5, 3, 15.25), (15.5, 13, 16))
WOOD = (112, 78, 46)
PAPER = (226, 218, 192)
INK = (38, 34, 30)
PLACARD_LINES = [
    # (text, colour, gap above in px)
    ("WHAT TO DO IN CASE OF FIRE", RED_DARK, 0),
    ("1 PULL THE NEAREST ALARM", INK, 7),
    ("2 LEAVE BY THE NEAREST EXIT", INK, 4),
    ("3 CALL THE FIRE DEPARTMENT", INK, 4),
    ("  FROM A SAFE PLACE", INK, 1),
    ("THIS ALARM DOES NOT CALL", RED_DARK, 6),
    ("THE FIRE DEPARTMENT", RED_DARK, 1),
]


@C.texture("placard_wood")
def _placard_wood():
    img = fill(WOOD, size=16, grain=4, seed=181)
    px = img.load()
    for y in (3, 9, 13):
        for x in range(16):
            px[x, y] = clamp(shade(WOOD, 0.82)) + (255,)
    return img


@C.texture("placard_fire")
def _placard_fire():
    img = fill(WOOD, size=128, grain=4, seed=182)
    x0, y0, x1, y1 = north_region(PLACARD[0], PLACARD[1], 128)
    # the frame: lit on its top and left, shaded on its bottom and right, with grain along it
    bevel(img, x0, y0, x1, y1, WOOD, light=1.25, dark=0.7)
    px = img.load()
    rng = random.Random(183)
    for y in range(y0 + 1, y1 - 1):
        for x in range(x0 + 1, x1 - 1):
            if rng.random() < 0.08:
                px[x, y] = clamp(shade(WOOD, 0.85)) + (255,)
    # the card, set 4 px in, with a shadow line under the frame's inner edge
    p0, q0, p1, q1 = x0 + 4, y0 + 4, x1 - 4, y1 - 4
    rect(img, p0 - 1, q0 - 1, p1 + 1, q1 + 1, shade(WOOD, 0.55))
    paper = fill(PAPER, size=128, grain=3, seed=184)
    img.paste(paper.crop((p0, q0, p1, q1)), (p0, q0))
    # four brass screws in the frame's corners
    for sx, sy in ((x0 + 2, y0 + 2), (x1 - 3, y0 + 2), (x0 + 2, y1 - 3), (x1 - 3, y1 - 3)):
        rect(img, sx, sy, sx + 1, sy + 1, BRASS)
    cx = (p0 + p1) / 2.0
    y = q0 + 4
    for i, (text, colour, gap) in enumerate(PLACARD_LINES):
        y += gap
        if text_width(text) > (p1 - p0 - 4):
            raise ValueError("placard line too wide: %r" % text)
        if text.startswith(("1", "2", "3", " ")):
            draw_text(img, text, p0 + 3, y, colour)
        else:
            draw_text_centred(img, text, cx, y, colour)
        y += 6
        if i == 0:
            rect(img, p0 + 6, y + 1, p1 - 6, y + 2, RED_DARK)
        if i == 4:
            rect(img, p0 + 6, y + 2, p1 - 6, y + 3, shade(INK, 1.6))
    return img


fp_prop("in_case_of_fire_sign", (1, 3, 15, 15, 13, 16), False,
        ("What To Do in Case of Fire Sign", "Schild Verhalten im Brandfall",
         "Señal de qué hacer en caso de incendio", "Skylt vid brand"),
        {"in_case_of_fire_sign": model(
            {"face": T("placard_fire"), "wood": T("placard_wood"),
             "particle": T("placard_wood")},
            [box(list(PLACARD[0]), list(PLACARD[1]), "wood", per={"north": "face"})])},
        facing_state(M("in_case_of_fire_sign")))

# --- eyewash stations for the lab floors (GitHub #313) ----------------------------------------
# The plumbed eyewash a lab bench or a corridor wall carries. Emergency Services' cabinet-style
# eyewash_station is the station's; these two are the lab's: one on the wall over its own bowl,
# one on a bench's deck that swings over the sink. Generic, nothing named.
flat("eyewash_green", GREEN, seed=191, grain=3)
flat("eyewash_bowl_in", shade(YELLOW, 0.8), seed=192, grain=2)


@C.texture("eyewash_tag")
def _eyewash_tag():
    """The green tag plate, drawn whole: EYE WASH in white, and the eye-and-water mark."""
    img = fill(GREEN, size=32, grain=2, seed=193)
    frame(img, 0, 0, 32, 32, shade(GREEN, 0.72), 1)
    draw_text_centred(img, "EYE", 16, 4, WHITE, scale=2)
    draw_text_centred(img, "WASH", 16, 17, WHITE)
    for k in range(3):
        rect(img, 10 + k * 5, 25, 12 + k * 5, 28, WHITE)
    return img


fp_prop("eyewash_station_wall", (2, 2, 4, 13, 16, 16), True,
        ("Wall-Mounted Eyewash Station", "Augendusche (Wandmontage)", "Lavaojos de pared",
         "Ögondusch (väggmonterad)"),
        {"eyewash_station_wall": model(
            {"chrome": T("chrome"), "yellow": T("yellow"), "bowl": T("eyewash_bowl_in"),
             "cap": T("eyewash_green"), "green": T("eyewash_green"), "tag": T("eyewash_tag"),
             "particle": T("yellow")},
            [box([5, 11.5, 15.5], [11, 15.5, 16], "green", per={"north": "tag"})]
            + post(8, 9, 4, 8, 10, "yellow")
            + post(8, 9, 3.4, 10, 10.2, "bowl", bottom=False)
            + post(6.5, 9, 0.7, 10.2, 11.2, "chrome", bottom=False)
            + post(9.5, 9, 0.7, 10.2, 11.2, "chrome", bottom=False)
            + post(6.5, 9, 0.9, 11.2, 11.8, "cap")
            + post(9.5, 9, 0.9, 11.2, 11.8, "cap")
            # the drain under the bowl and its trap back into the wall
            + post(8, 9, 0.6, 2.6, 8, "chrome", top=False)
            + pipe_z(8, 2.6, 0.6, 8.4, 16, "chrome", front=False)
            # the tempered supply, up into the bowl's back
            + pipe_z(11, 6, 0.5, 11.5, 16, "chrome", front=False)
            + post(11, 12, 0.5, 6, 8.2, "chrome", top=False)
            # the push flag on the right as you face it, and its arm into the valve
            + [box([2.2, 8.5, 7.5], [2.9, 12.5, 10.5], "yellow"),
               box([2.9, 9.2, 8.6], [4.4, 9.8, 9.4], "chrome")])},
        facing_state(M("eyewash_station_wall")))
C.blocks[-1]["models"]["eyewash_station_wall"]["elements"][0]["faces"]["north"]["uv"] = \
    [0, 0, 16, 16]

fp_prop("eyewash_station_deck", (5, 0, 4, 15, 10, 15), False,
        ("Deck-Mounted Eyewash (Swing-Down)", "Augendusche (Tischmontage, schwenkbar)",
         "Lavaojos de encimera (abatible)", "Ögondusch (bänkmonterad, nedfällbar)"),
        {"eyewash_station_deck": model(
            {"chrome": T("chrome"), "yellow": T("yellow"), "cap": T("eyewash_green"),
             "green": T("eyewash_green"), "tag": T("eyewash_tag"), "particle": T("chrome")},
            post(11, 12, 1.6, 0, 0.4, "chrome", bottom=False)
            + post(11, 12, 0.8, 0.4, 7.6, "chrome", bottom=False)
            # the swing arm out over the sink, and the yoke carrying the two heads
            + pipe_z(11, 7.2, 0.6, 6, 11.2, "chrome")
            + pipe_x(7.2, 6, 0.55, 6.5, 11.6, "chrome")
            + post(7.5, 6, 0.7, 7.75, 8.6, "chrome", bottom=False)
            + post(10.5, 6, 0.7, 7.75, 8.6, "chrome", bottom=False)
            + post(7.5, 6, 0.9, 8.6, 9.2, "cap")
            + post(10.5, 6, 0.9, 8.6, 9.2, "cap")
            # the yellow lever that opens the valve as the arm is swung down, and the tag
            + [box([11.8, 3.6, 11.4], [14.6, 4.4, 12.6], "yellow"),
               box([14, 2.2, 11.3], [14.8, 4.4, 12.7], "yellow"),
               box([10, 2, 10.9], [12, 5.5, 11.1], "green", per={"north": "tag"})])},
        facing_state(M("eyewash_station_deck")))
for _e in C.blocks[-1]["models"]["eyewash_station_deck"]["elements"]:
    if _e["faces"].get("north", {}).get("texture") == "#tag":
        _e["faces"]["north"]["uv"] = [0, 0, 16, 16]

# --- detection (Fire Alarm & Detection tab) --------------------------------------------------
def detector(reg, bbox, names, textures, elements):
    C.add(reg, 'new BlockFireAlarmDetectorFactory("%s", %s)' % (reg, aabb(*bbox)), names,
          {reg: model(textures, elements)}, nsewud_state(M(reg)), tab=FA)


detector("smoke_detector_photoelectric", (3.5, 3.5, 13, 12.5, 12.5, 16),
         ("Photoelectric Smoke Detector", "Optischer Rauchmelder", "Detector de humo fotoeléctrico",
          "Optisk rökdetektor"),
         {"white": T("white"), "face": T("smoke_face"), "particle": T("white")},
         pipe_z(8, 8, 4.5, 14.8, 16, "white")
         + pipe_z(8, 8, 3.5, 13.6, 14.8, "white")
         + [box([5, 5, 13.5], [11, 11, 13.6], "face", faces=("north",))])
# The photoelectric detector comes in white and black (the user's request, 2026-10-22): one
# block, its finish in the metadata above the facing and in the item's damage
# (BlockFireAlarmSmokeDetector), so detectors already placed stay white.
_PHOTO = C.blocks[-1]
_PHOTO["java"] = _PHOTO["java"].replace("BlockFireAlarmDetectorFactory",
                                        "BlockFireAlarmSmokeDetector")
_BLACK = {"textures": {"white": T("black"), "face": T("smoke_face_black"),
                       "particle": T("black")}}
_v = _PHOTO["blockstate"]["variants"]
del _v["inventory"], _v["normal"]
_v["black"] = {"false": {}, "true": _BLACK}
_v["inventory_white"] = [{}]
_v["inventory_black"] = [_BLACK]
C.add_lang("tile.smoke_detector_photoelectric.black.name",
           ("Photoelectric Smoke Detector (Black)", "Optischer Rauchmelder (Schwarz)",
            "Detector de humo fotoeléctrico (negro)", "Optisk rökdetektor (svart)"))
detector("duct_smoke_detector", (2, 3, 12, 14, 13, 16),
         ("Duct Smoke Detector", "Kanalrauchmelder", "Detector de humo para conductos",
          "Kanalrökdetektor"),
         {"gray": T("steel"), "front": T("duct_front"), "particle": T("steel")},
         [box([2, 3, 12.5], [14, 13, 16], "gray", per={"north": "front"})])
detector("beam_smoke_detector", (4, 3, 10, 12, 13, 16),
         ("Beam Smoke Detector", "Linienförmiger Rauchmelder", "Detector de humo de haz",
          "Linjerökdetektor"),
         {"body": T("beige"), "front": T("beam_front"), "particle": T("beige")},
         [box([4.5, 3.5, 15], [11.5, 12.5, 16], "body"),
          box([4, 3, 10.5], [12, 13, 15], "body", per={"north": "front"})])

def _ann_key_elements():
    """The function and arrow keys stand 0.25 px proud of the face, their tops the face texture's
    own key art (box() maps a north face by position, so a raised key shows the key under it)."""
    out = []
    for label, kx0, ky0, kx1, ky1, colour, legend in ANN_KEYS:
        out.append(box([14 - kx1 / 8.0, 13 - ky1 / 8.0, 13.75],
                       [14 - kx0 / 8.0, 13 - ky0 / 8.0, 14], "grey",
                       faces=("north", "east", "west", "up", "down"), per={"north": "face"}))
    return out


C.add("remote_annunciator",
      'new BlockRemoteAnnunciator("remote_annunciator", %s)' % B(*(ANN_FROM + ANN_TO)),
      ("Remote Fire Alarm Annunciator", "Feuerwehr-Anzeigetableau", "Anunciador remoto de alarma",
       "Brandlarmstablå"),
      {"remote_annunciator": model({"face": T("annunciator_face"),
                                    "grey": T("annunciator_grey"),
                                    "particle": T("annunciator_grey")},
                                   [box(list(ANN_FROM), list(ANN_TO), "grey",
                                        per={"north": "face"})] + _ann_key_elements())},
      # alarm is kept in the metadata for the door holders' base class; the face does not change
      # with it, the renderer lights the LEDs
      facing_state(M("remote_annunciator"), extra={"alarm": {"true": {}, "false": {}}}),
      tab=FA)

# The home fire and security keypad (#335): a fire alarm panel subclass, the keypad by a
# house's front door. 10 x 7 px on the wall, 1.5 deep: a Honeywell-style keypad's 7.25 x 5.25 in.
KEYPAD_FROM = (3, 4.5, 14.5)
KEYPAD_TO = (13, 11.5, 16)


@C.texture("home_keypad")
def _home_keypad():
    img = fill(OFFWHITE, size=64, grain=2, seed=151)
    x0, y0, x1, y1 = north_region(KEYPAD_FROM, KEYPAD_TO, 64)
    bevel(img, x0, y0, x1, y1, OFFWHITE)
    # the display, backlit
    rect(img, x0 + 3, y0 + 2, x1 - 3, y0 + 10, (34, 38, 40))
    rect(img, x0 + 4, y0 + 3, x1 - 4, y0 + 9, (92, 150, 120))
    draw_text(img, "READY", x0 + 6, y0 + 4, (20, 44, 30))
    # ARMED (red, off) and READY (green, lit) lamps
    disc(img, x0 + 5, y0 + 12.5, 1.3, (110, 30, 30))
    disc(img, x0 + 9, y0 + 12.5, 1.3, (60, 220, 90))
    # the function keys down the left: fire (red), police (blue), medical (grey)
    for i, colour in enumerate(((200, 40, 40), (40, 80, 190), (150, 150, 150))):
        bevel(img, x0 + 3, y0 + 15 + i * 4, x0 + 8, y0 + 18 + i * 4, colour)
    # the 12 keys, 3 across and 4 down
    for row in range(4):
        for col in range(3):
            kx = x0 + 13 + col * 8
            ky = y0 + 15 + row * 3
            bevel(img, kx, ky, kx + 6, ky + 2, (200, 200, 196))
    return img


C.add("home_fire_alarm_keypad",
      'new BlockFireAlarmHomePanel("home_fire_alarm_keypad", %s)' % aabb(*(KEYPAD_FROM
                                                                            + KEYPAD_TO)),
      ("Home Fire & Security Keypad", "Brand- und Einbruchmelde-Bedienteil (Haus)",
       "Teclado de alarma de incendio y seguridad para el hogar",
       "Manöverpanel för hemmets brand- och inbrottslarm"),
      {"home_fire_alarm_keypad": model({"face": T("home_keypad"), "body": T("beige"),
                                        "particle": T("beige")},
                                       [box(list(KEYPAD_FROM), list(KEYPAD_TO), "body",
                                            per={"north": "face"})])},
      facing_state(M("home_fire_alarm_keypad")),
      tab=FA)

# The NAC booster power supply (2026-12): a red wall cabinet after the Simplex 4009 NAC extender
# and the Edwards BPS, which sounds a far wing's appliances for its panel. 10 x 14 px on the wall,
# 3 deep: a 4009's 14 x 19 x 4 in cabinet at about 0.7 px an inch. A plain facing blockstate; the
# cabinet looks the same in alarm and out of it, as the real one does with its door shut.
BOOSTER_FROM = (3, 1, 13)
BOOSTER_TO = (13, 15, 16)


@C.texture("nac_booster_face")
def _nac_booster_face():
    img = fill(RED, size=32, grain=3, seed=161)
    x0, y0, x1, y1 = north_region(BOOSTER_FROM, BOOSTER_TO, 32)
    bevel(img, x0, y0, x1, y1, RED)
    # the door's inset panel
    frame(img, x0 + 1, y0 + 1, x1 - 1, y1 - 1, RED_DARK)
    draw_text_centred(img, "FIRE", (x0 + x1) / 2.0, y0 + 3, WHITE)
    draw_text_centred(img, "ALARM", (x0 + x1) / 2.0, y0 + 9, WHITE)
    # the window over the status LEDs: AC power (lit green), trouble and alarm (dark)
    rect(img, x0 + 4, y0 + 16, x1 - 4, y0 + 20, BLACK)
    disc(img, x0 + 6.5, y0 + 18, 1.0, (60, 220, 90))
    disc(img, (x0 + x1) / 2.0, y0 + 18, 1.0, (120, 100, 30))
    disc(img, x1 - 6.5, y0 + 18, 1.0, (110, 30, 30))
    draw_text_centred(img, "NAC", (x0 + x1) / 2.0 - 2, y0 + 21, OFFWHITE)
    # the key lock at the bottom right
    disc(img, x1 - 4, y1 - 3, 1.0, CHROME)
    return img


C.add("fire_alarm_nac_booster",
      'new BlockFireAlarmNacBooster("fire_alarm_nac_booster", %s)' % B(*(BOOSTER_FROM
                                                                        + BOOSTER_TO)),
      ("NAC Booster Power Supply", "NAC-Erweiterungsnetzteil", "Fuente de alimentación de "
       "refuerzo NAC", "NAC-förstärkaraggregat"),
      {"fire_alarm_nac_booster": model({"face": T("nac_booster_face"), "red": T("red"),
                                        "particle": T("red")},
                                       [box(list(BOOSTER_FROM), list(BOOSTER_TO), "red",
                                            per={"north": "face"})])},
      facing_state(M("fire_alarm_nac_booster")),
      tab=FA)
C.add_lang("csm.fire_alarm_nac_booster.note",
           ("Drives fire alarm appliances far from their panel",
            "Steuert Brandmelde-Signalgeber fern ihrer Zentrale",
            "Acciona dispositivos de alarma lejos de su panel",
            "Driver brandlarmsdon långt från centralen"))
C.add_lang("csm.fire_alarm_nac_booster.howto",
           ("Linker: select the panel, click the booster, then its appliances",
            "Verknüpfer: Zentrale wählen, Netzteil klicken, dann seine Signalgeber",
            "Enlazador: elige el panel, pulsa la fuente y luego sus dispositivos",
            "Länkverktyg: välj centralen, klicka aggregatet, sedan dess don"))

if __name__ == "__main__":
    sys.exit(C.main())
