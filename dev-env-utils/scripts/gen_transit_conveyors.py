#!/usr/bin/env python3
"""Generate the Transit module's Baggage & Conveyors tab: the belts, their end rollers, inclines
and lifts, the routing and accumulation pieces, the screening machine and feed head, gravity
rollers and the drop chute, the photo-eye and emergency stops, the warning beacons and buzzers,
and the bags. The make-up carousel is gen_transit_airport.py's, beside the claim carousel it
shares its model with. See assets/docs/CONVEYOR_SYSTEM.md.

Every conveyor is drawn facing north, items running toward z = 0, and its blockstate is
multipart: one rule set for the frame, one for the belt surface (running, reversed or still, by
the block's stopped and reversed bits) and one per side rail (by the actual-state `sides`: a rail
gives way to an opening where a belt feeds in from that side, or to nothing where a two-wide lane
joins its neighbour, and a belt fed from one side alone draws a curved corner). So the states of a
belt share a handful of small models.

Straight flat pieces are JSON boxes. Corners, slopes and end rollers are OBJs from
conveyor_geometry.py, the same cross-section swept along the turn or the true slope, so every
piece meets the next edge to edge; the generator fails if an end is off the section.

The belt surface is an animated texture, not a renderer: a strip of BELT_FRAMES frames, the slats
moving one texel a frame toward the top of the texture (north), at frametime 1. A belt texel is a
sixteenth of a block, so that is ConveyorMotion.SPEED, a sixteenth a tick, and the belt is seen to
move at the speed it carries items. The reversed strip runs the other way; a stopped belt shows the
first frame.

Inclines rise half a block a cell (ConveyorType), 26.6 degrees, drawn true. Their skirts keep the
flat belts' depth, so the underside slopes too. Only the item icons use 22.5 degree boxes.

The warning beacon's lit lens is an animated texture (a reflector sweeping behind amber) with an
emissive _e companion listed in emissive/csm_transit.txt.

    python dev-env-utils/scripts/gen_transit_conveyors.py              # write
    python dev-env-utils/scripts/gen_transit_conveyors.py --check      # fail on drift
    python dev-env-utils/scripts/gen_transit_conveyors.py --fragments  # tab lines
"""

import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import conveyor_geometry as cg  # noqa: E402
import life_safety_gen_common as lc  # noqa: E402
import gen_transit_platforms as gp  # noqa: E402

REPO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ASSETS = os.path.join(REPO, "modules", "transit", "src", "main", "resources", "assets", "csm")

C = lc.Catalogue("gen_transit_conveyors.py", "transit/conveyor", "transit/conveyor",
                 assets=ASSETS)
TAB = "CsmTabTransitConveyors"
HIDDEN = "CsmTabTransitHidden"

B = gp.B
ALL = gp.ALL
SIDES = gp.SIDES
names_of = gp.names_of
gui_display = gp.gui_display
FACINGS = gp.FACINGS

BELT_FRAMES = 4      # the slat pitch, in texels: the loop has no jump
BELT_Y = 8.0         # ConveyorCell.BELT, in sixteenths
FRAME = (70, 74, 80)
RAIL = (150, 154, 160)
RUBBER = (28, 28, 30)
YELLOW = (232, 186, 30)
RED = (196, 28, 28)
STEEL = gp.STEEL


def grain(colour, seed, size=16, amount=3):
    return lc.fill(colour, size, amount, seed)


# ------------------------------------------------------------------------------------------
# Textures
# ------------------------------------------------------------------------------------------
def belt_strip(direction):
    """The belt: rubber with a raised slat every BELT_FRAMES texels across it, as an animation
    strip of 16 x 16 frames; direction -1 moves the slats toward the top (north on an up face,
    up on a side face), +1 the other way, 0 is one still frame."""
    rng = random.Random(801)
    base = Image.new("RGBA", (16, 16))
    px = base.load()
    for y in range(16):
        for x in range(16):
            k = y % BELT_FRAMES
            c = (64, 66, 70) if k == 0 else ((24, 24, 26) if k == BELT_FRAMES - 1 else (38, 39, 42))
            d = rng.uniform(-2.5, 2.5)
            px[x, y] = lc.clamp(tuple(v + d for v in c)) + (255,)
    if direction == 0:
        return base
    strip = Image.new("RGBA", (16, 16 * BELT_FRAMES))
    for f in range(BELT_FRAMES):
        shift = (-f * direction) % 16
        frame = Image.new("RGBA", (16, 16))
        frame.paste(base, (0, -shift))
        frame.paste(base, (0, 16 - shift))
        strip.paste(frame, (0, f * 16))
    return strip


def rail_side():
    img = grain(RAIL, 811)
    lc.rect(img, 0, 0, 16, 1, lc.shade(RAIL, 1.2))
    lc.rect(img, 0, 15, 16, 16, lc.shade(RAIL, 0.6))
    return img


def guard_side():
    """A tall side guard: steel with a yellow-and-black hazard band along its top."""
    img = grain(RAIL, 812)
    for x in range(16):
        for y in range(0, 3):
            lc.rect(img, x, y, x + 1, y + 1, YELLOW if ((x + y) // 2) % 2 == 0 else RUBBER)
    lc.rect(img, 0, 15, 16, 16, lc.shade(RAIL, 0.6))
    return img


def frame_side():
    img = grain(FRAME, 813)
    lc.rect(img, 0, 0, 16, 1, lc.shade(FRAME, 1.25))
    for x in (1, 14):
        lc.rect(img, x, 2, x + 1, 3, lc.shade(FRAME, 0.6))   # bolts
    return img


def label(text, bg=YELLOW, fg=RUBBER):
    img = grain(bg, 820 + len(text), 32, 2)
    lc.frame(img, 0, 0, 32, 32, fg, 1)
    lc.draw_text_centred(img, text, 16, 13, fg, 1)
    return img


def wide_label(text, bg=YELLOW, fg=RUBBER):
    """A label for a word too long for 32 pixels: drawn twice as wide as tall, as the sign is,
    then its rows doubled, since the game takes only square textures."""
    img = Image.new("RGBA", (64, 32))
    img.paste(grain(bg, 820 + len(text), 32, 2), (0, 0))
    img.paste(grain(bg, 840 + len(text), 32, 2), (32, 0))
    lc.frame(img, 0, 0, 64, 32, fg, 1)
    lc.draw_text_centred(img, text, 32, 11, fg, 2)
    return img.resize((64, 64), Image.NEAREST)


def screening_side():
    """The screening machine's tunnel: pale housing, a dark band and its legend."""
    img = grain((214, 214, 206), 830, 32, 2)
    lc.rect(img, 0, 20, 32, 23, (60, 64, 70))
    lc.rect(img, 3, 5, 29, 15, (24, 70, 140))
    lc.draw_text_centred(img, "EDS", 16, 8, (240, 240, 240), 1)
    lc.rect(img, 0, 29, 32, 32, (90, 92, 96))
    return img


def curtain():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x in range(16):
        if x % 4 != 3:
            lc.rect(img, x, 0, x + 1, 16, (40, 44, 50, 255) if x % 4 else (60, 64, 70, 255))
    return img


def drum():
    """A roller's face: brushed steel, banded so it reads as round."""
    img = grain((170, 174, 180), 816)
    for y in range(16):
        k = 0.75 + 0.35 * math.sin(math.pi * (y + 0.5) / 16.0)
        lc.rect(img, 0, y, 16, y + 1, lc.shade((170, 174, 180), k))
    return img


def gravity_rollers():
    """Unpowered rollers seen from above: steel rollers across the lane every four texels."""
    img = grain(FRAME, 818)
    for y in range(0, 16, 4):
        lc.rect(img, 0, y, 16, y + 3, (170, 174, 180))
        lc.rect(img, 0, y, 16, y + 1, (206, 210, 214))
        lc.rect(img, 0, y + 2, 16, y + 3, (120, 124, 130))
    return img


def chute_panel():
    """A drop chute's folded steel wall: the rails' grey, with a seam down each edge."""
    img = grain(RAIL, 819)
    for x in (0, 15):
        lc.rect(img, x, 0, x + 1, 16, lc.shade(RAIL, 0.72))
    lc.rect(img, 1, 0, 2, 16, lc.shade(RAIL, 1.15))
    return img


def slots():
    """The slots in a pop-up diverter's or transfer's belt, where the wheels or strips rise
    through: dark slots on a clear ground, laid just over the belt."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in (3, 7, 11):
        for x in (3, 7, 11):
            lc.rect(img, x, y, x + 2, y + 2, (18, 18, 20, 255))
    return img


def strip_slots():
    """The slots a right-angle transfer's strips rise through, across the belt (the renderer's
    strips are at z 4, 8 and 12)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in (3, 7, 11):
        lc.rect(img, 1, y, 15, y + 2, (18, 18, 20, 255))
    return img


def arrow():
    """The direction arrow on a roller's motor cover: a yellow arrow pointing up (north on the
    cover's top face)."""
    img = grain((40, 42, 46), 817)
    for y in range(3, 13):
        if y < 7:
            lc.rect(img, 8 - (y - 2), y, 8 + (y - 2), y + 1, YELLOW)
        else:
            lc.rect(img, 7, y, 9, y + 1, YELLOW)
    return img


def lens(on, emissive=False):
    """The beacon's dome: amber; lit, a bright band sweeping round it (a turning reflector), as
    an 8-frame strip; the _e companion is the same strip with only the bright parts."""
    frames = 8 if on else 1
    strip = Image.new("RGBA", (16, 16 * frames))
    for f in range(frames):
        frame = Image.new("RGBA", (16, 16))
        px = frame.load()
        for y in range(16):
            for x in range(16):
                if not on:
                    c, a = (150, 92, 16), 255
                else:
                    phase = (x / 16.0 - f / float(frames)) * 2 * math.pi
                    k = max(0.0, math.cos(phase)) ** 3
                    c = lc.clamp((200 + 55 * k, 120 + 110 * k, 20 + 120 * k))
                    a = 255
                    if emissive:
                        a = int(round(255 * min(1.0, 0.25 + k)))
                px[x, y] = c + (a,)
        strip.paste(frame, (0, f * 16))
    return strip


def grille():
    img = grain((40, 42, 46), 840)
    for y in range(2, 14, 2):
        lc.rect(img, 2, y, 14, y + 1, (14, 14, 16))
    return img


def eye_face():
    """The photo-eye's face: a black housing with a red lens and its green ready light."""
    img = grain((30, 32, 36), 843)
    lc.disc(img, 8, 8, 3.5, (110, 10, 10))
    lc.disc(img, 8, 8, 2.0, (230, 40, 40))
    lc.rect(img, 12, 2, 14, 4, (60, 220, 80))
    return img


def estop_face():
    """The E-stop box's face: yellow with EMERGENCY STOP round where the button stands."""
    img = grain(YELLOW, 844, 32, 2)
    lc.draw_text_centred(img, "STOP", 16, 25, RUBBER, 1)
    lc.disc(img, 16, 14, 8, lc.shade(YELLOW, 0.75))
    return img


def shell(colour, seed, ribs=True, tag=True):
    """A hard-shell suitcase's side: its colour with moulded ribs, a darker seam and, on the
    front, a white bag tag."""
    img = grain(colour, seed, 16, 3)
    if ribs:
        for x in (3, 6, 9, 12):
            lc.rect(img, x, 1, x + 1, 15, lc.shade(colour, 1.18))
    lc.rect(img, 0, 0, 16, 1, lc.shade(colour, 0.6))
    lc.rect(img, 0, 15, 16, 16, lc.shade(colour, 0.6))
    if tag:
        lc.rect(img, 11, 2, 15, 6, (236, 236, 230))
        lc.rect(img, 12, 3, 14, 4, (30, 30, 30))
    return img


def fabric(colour, seed):
    img = grain(colour, seed, 16, 6)
    for y in range(0, 16, 3):
        lc.rect(img, 0, y, 16, y + 1, lc.shade(colour, 0.85))
    return img


def cardboard():
    img = grain((176, 136, 88), 850, 16, 5)
    lc.rect(img, 6, 0, 10, 16, (196, 170, 120))     # tape
    return img


SUITCASES = [
    # registry suffix, colour, names
    ("large_black", (34, 36, 40), ("Large Suitcase (Black)", "Großer Koffer (Schwarz)",
                                   "Maleta Grande (Negra)", "Stor Resväska (Svart)")),
    ("large_red", (168, 32, 36), ("Large Suitcase (Red)", "Großer Koffer (Rot)",
                                  "Maleta Grande (Roja)", "Stor Resväska (Röd)")),
    ("large_blue", (36, 70, 150), ("Large Suitcase (Blue)", "Großer Koffer (Blau)",
                                   "Maleta Grande (Azul)", "Stor Resväska (Blå)")),
    ("carryon_silver", (178, 182, 188), ("Carry-On Suitcase (Silver)",
                                         "Handgepäckkoffer (Silber)",
                                         "Maleta de Cabina (Plateada)",
                                         "Kabinväska (Silver)")),
    ("carryon_teal", (30, 132, 130), ("Carry-On Suitcase (Teal)", "Handgepäckkoffer (Petrol)",
                                      "Maleta de Cabina (Verde Azulado)",
                                      "Kabinväska (Blågrön)")),
    ("carryon_purple", (104, 54, 140), ("Carry-On Suitcase (Purple)",
                                        "Handgepäckkoffer (Lila)",
                                        "Maleta de Cabina (Morada)", "Kabinväska (Lila)")),
]


def register_textures():
    tex = {
        "belt_run": lambda: belt_strip(-1),
        "belt_reverse": lambda: belt_strip(1),
        "belt_still": lambda: belt_strip(0),
        "frame": frame_side,
        "rail": rail_side,
        "guard": guard_side,
        "steel": lambda: grain(STEEL, 814),
        "rubber": lambda: grain(RUBBER, 815, 16, 2),
        "drum": drum,
        "arrow": arrow,
        "gravity": gravity_rollers,
        "chute": chute_panel,
        "bumper": lambda: label("STOP"),
        "label_split": lambda: label("SPLIT"),
        "label_sort": lambda: label("SORT"),
        "label_merge": lambda: label("MERGE"),
        "label_feed": lambda: label("CLAIM"),
        "label_makeup": lambda: wide_label("MAKE-UP"),
        "label_zone": lambda: label("ZONE"),
        "label_tag": lambda: label("TAG"),
        "label_read": lambda: label("READ"),
        "label_xfer": lambda: label("XFER"),
        "slots": slots,
        "strip_slots": strip_slots,
        "panel_screen": lambda: grain((14, 18, 22), 846, 16, 1),
        "screening": screening_side,
        "screening_top": lambda: grain((200, 200, 192), 831),
        "curtain": curtain,
        "lens_off": lambda: lens(False),
        "lens_lit": lambda: lens(True),
        "lens_lit_e": lambda: lens(True, True),
        "housing": lambda: grain((40, 42, 46), 841),
        "grille": grille,
        "eye": eye_face,
        "estop_face": estop_face,
        "red": lambda: grain(RED, 845, 16, 3),
        "yellow": lambda: grain(YELLOW, 842),
        "handle": lambda: grain((22, 22, 24), 851, 16, 2),
        "wheel": lambda: grain((12, 12, 14), 852, 16, 1),
        "duffel": lambda: fabric((40, 60, 44), 853),
        "duffel_end": lambda: fabric((28, 42, 30), 854),
        "backpack": lambda: fabric((180, 70, 30), 855),
        "backpack_pocket": lambda: fabric((140, 50, 22), 856),
        "garment": lambda: fabric((30, 32, 40), 857),
        "golf": lambda: fabric((22, 40, 92), 858),
        "golf_end": lambda: fabric((180, 180, 186), 859),
        "box": cardboard,
        "box_top": lambda: grain((186, 146, 96), 860, 16, 5),
        "tote": lambda: grain((84, 88, 96), 861, 16, 2),
        "tote_rim": lambda: grain((60, 64, 70), 862, 16, 2),
    }
    for i, (suffix, colour, _) in enumerate(SUITCASES):
        tex["shell_" + suffix] = (lambda c=colour, s=870 + i: shell(c, s))
        tex["shell_" + suffix + "_plain"] = (lambda c=colour, s=880 + i: shell(c, s, True, False))
    for name, draw in tex.items():
        C.texture(name)(draw)
    for name, frametime in (("belt_run", 1), ("belt_reverse", 1), ("lens_lit", 2),
                            ("lens_lit_e", 2)):
        C.extra["textures/blocks/transit/conveyor/%s.png.mcmeta" % name] = \
            '{\n  "animation": {\n    "frametime": %d\n  }\n}\n' % frametime


# ------------------------------------------------------------------------------------------
# Conveyors
# ------------------------------------------------------------------------------------------
BELT_TEX = {"run": "belt_run", "reverse": "belt_reverse", "still": "belt_still"}
MOTIONS = (("run", {"stopped": False, "reversed": False}),
           ("reverse", {"stopped": False, "reversed": True}),
           ("still", {"stopped": True}))
# ConveyorSides: every value but the two corners, which draw their own curved piece
STRAIGHT = "none|left|right|both"
MTL = "conveyor"
OBJ_HEADER = "# Generated by dev-env-utils/scripts/gen_transit_conveyors.py -- do not edit"
MODEL_FOLDER = "models/block/%s/" % C.M("x").split(":", 1)[1].rsplit("/", 1)[0]

NARROW = cg.Section(2.0, 9.0)
GUARDED = cg.Section(2.0, 13.0, rail_mat="guard")
HUNG = cg.Section(2.0, 9.0, base=5.0)
WIDE = cg.Section(1.0, 10.0)


def textures(extra=None):
    t = {"belt": C.T("belt_still"), "frame": C.T("frame"), "rail": C.T("rail"),
         "guard": C.T("guard"), "steel": C.T("steel"), "rubber": C.T("rubber"),
         "drum": C.T("drum"), "arrow": C.T("arrow"), "particle": C.T("frame")}
    for k, v in (extra or {}).items():
        t[k] = C.T(v)
    return t


_objs = {}


def obj_model(name, mesh):
    """Writes a mesh beside the JSON models and gives its model location; the same geometry under
    a second name (an overhead corner's belt is a plain corner's) shares the first one's file."""
    if MODEL_FOLDER + MTL + ".mtl" not in C.extra:
        mats = ["belt_run", "belt_reverse", "belt_still", "frame", "rail", "guard", "steel",
                "drum"]
        C.extra[MODEL_FOLDER + MTL + ".mtl"] = "\n".join(
            [OBJ_HEADER] + ["newmtl %s\nmap_Kd %s" % (m, C.T(m)) for m in mats]) + "\n"
    key = mesh.obj("mesh", MTL, OBJ_HEADER)
    if key not in _objs:
        _objs[key] = name
        C.extra[MODEL_FOLDER + name + ".obj"] = mesh.obj(name, MTL, OBJ_HEADER)
    return C.M(_objs[key]) + ".obj"


def rules_for(reg, parts, tex):
    """Multipart models and rules: parts [(name, when, elements, (elements, textures) or a
    conveyor_geometry Mesh)], each turned to the four facings; `when` values are strings ("a|b"
    for either) or booleans."""
    models = {}
    rules = []
    for name, cond, els in parts:
        mname = "%s_%s" % (reg, name)
        if isinstance(els, cg.Mesh):
            location = obj_model(mname, els)
        else:
            location = C.M(mname)
            if isinstance(els, tuple):
                models[mname] = lc.model(dict(tex, **els[1]), els[0])
            else:
                models[mname] = lc.model(tex, els)
        for f, y in FACINGS:
            when = {"facing": f}
            for k, v in cond.items():
                when[k] = ("true" if v else "false") if isinstance(v, bool) else v
            apply = {"model": location}
            if y:
                apply["y"] = y
            rules.append({"when": when, "apply": apply})
    return models, {"multipart": rules}


def surface_parts(els_of_texture, when=None):
    """The belt surface three times over: running, reversed, still."""
    out = []
    for motion, cond in MOTIONS:
        out.append(("belt_" + motion, dict(cond, **(when or {})),
                    (els_of_texture(), {"belt": C.T(BELT_TEX[motion])})))
    return out


def mesh_surface(name, mesh_of_material, when=None):
    """The same for a curved or sloped belt."""
    return [("%s_%s" % (name, motion), dict(cond, **(when or {})),
             mesh_of_material(BELT_TEX[motion])) for motion, cond in MOTIONS]


def flat_surface(x0=2.0, x1=14.0, z0=0.0, z1=16.0, y=BELT_Y):
    return lambda: [B((x0, y - 1, z0), (x1, y, z1), "belt", ("up",),
                      uv={"up": [x0, z0, x1, z1]})]


def R(frm, to, tex="rail", faces=ALL):
    """A piece of rail: steel above and below, and a guard's hazard band along its top edge."""
    uv = None
    if tex == "guard":
        h = min(16.0, to[1] - frm[1])
        uv = {"north": [16 - to[0], 0, 16 - frm[0], h], "south": [frm[0], 0, to[0], h],
              "west": [frm[2], 0, to[2], h], "east": [16 - to[2], 0, 16 - frm[2], h]}
    return B(frm, to, tex, faces, per={"up": "steel", "down": "steel"}, uv=uv)


def rails(sec, left=(), right=()):
    """The left (west, facing north) and right rails, each its own part so a fed or joined side
    can leave one off; `left` and `right` are more elements that go with them."""
    w, y0, y1 = sec.rail, sec.base, sec.rail_top
    return [("rail_left", {"sides": "none|right"},
             [R((0, y0, 0), (w, y1, 16), sec.rail_mat)] + list(left)),
            ("rail_right", {"sides": "none|left"},
             [R((16 - w, y0, 0), (16, y1, 16), sec.rail_mat)] + list(right))]


def openings(sec):
    """A side another belt feeds in from: the rail turns out to meet that belt's own rails at
    the two ends of the opening, and a steel plate carries the deck across to it."""
    w, y0, y1 = sec.rail, sec.base, sec.rail_top
    out = []
    for name, when, x0, x1, side in (("open_left", "left|both", 0, w, "west"),
                                     ("open_right", "right|both", 16 - w, 16, "east")):
        out.append((name, {"sides": when},
                    [R((x0, y0, 0), (x1, y1, w), sec.rail_mat),
                     R((x0, y0, 16 - w), (x1, y1, 16), sec.rail_mat),
                     B((x0, y0, w), (x1, BELT_Y, 16 - w), "steel", ("up", "down", side))]))
    return out


def turn_pieces(name, sec, inner_rail=True, outer_rail=True, x0=None, x1=None, filler=False):
    """A corner fed from the left, as (frame mesh, belt mesh by material)."""
    path, n = cg.turn_left, cg.TURN_STEPS
    x0 = sec.rail if x0 is None else x0
    x1 = 16 - sec.rail if x1 is None else x1
    bits = [cg.frame(sec, path, n, x0, x1)]
    if inner_rail:
        bits.append(cg.rail(sec, path, n, 0.0, sec.rail, sec.rail))
    if outer_rail:
        bits.append(cg.rail(sec, path, n, 16 - sec.rail, 16.0, 16 - sec.rail))
    solid = cg.join(*bits)
    belt = lambda mat: cg.deck(sec, path, n, x0, x1, mat)
    cg.check_turn(name, cg.join(solid, belt("belt_still")), sec,
                  (0, sec.rail, 16 - sec.rail, 16))
    if filler:
        solid = cg.join(solid, cg.turn_filler(sec))
    return solid, belt


def corners(name, sec, when=("corner_left", "corner_right"), **kw):
    """Both hands of a corner: the parts for the sides values in `when`."""
    solid, belt = turn_pieces(name, sec, **kw)
    return ([("corner_left_frame", {"sides": when[0]}, solid),
             ("corner_right_frame", {"sides": when[1]}, solid.mirrored())]
            + mesh_surface("corner_left", belt, {"sides": when[0]})
            + mesh_surface("corner_right", lambda mat: belt(mat).mirrored(), {"sides": when[1]}))


def body(x0=2.0, x1=14.0, y0=0.0, y1=BELT_Y):
    """The bed, up to the belt itself: its ends are what shows where a line stops."""
    return [B((x0, y0, 0), (x1, y1, 16), "frame", ("north", "south", "down"))]


def item_from(models, reg, keep):
    els = []
    tex = {}
    for name in keep:
        m = models["%s_%s" % (reg, name)]
        els += m["elements"]
        tex.update(m["textures"])
    item = lc.model(tex, els)
    top = max(el["to"][1] for el in els)
    scale = 0.55 if top <= 20 else 0.4
    item["display"] = gui_display(scale, 0.0 if top <= 20 else -(top - 16) / 2.0 * scale)
    return item


def add_conveyor(reg, java, names, parts, tex, tab=TAB, item_parts=None):
    """`item_parts` draw the item where the block's own parts are curved or change with their
    neighbours; else it is the parts a lone block shows."""
    models, state = rules_for(reg, parts, tex)
    shown = item_parts if item_parts is not None else \
        [p for p in parts if p[0] not in ("belt_run", "belt_reverse", "open_left", "open_right")
         and not isinstance(p[2], cg.Mesh) and not p[0].startswith("corner")]
    item_models = rules_for_item(reg, shown, tex)
    C.add(reg, java, names, models, state,
          item=item_from(item_models, reg, [p[0] for p in shown]), tab=tab)


def rules_for_item(reg, parts, tex):
    out = {}
    for name, _, els in parts:
        out["%s_%s" % (reg, name)] = (lc.model(dict(tex, **els[1]), els[0])
                                      if isinstance(els, tuple) else lc.model(tex, els))
    return out


def belts():
    tex = textures()
    straight = {"sides": STRAIGHT}

    def line(name, sec, more=(), left=(), right=()):
        return ([("frame", straight, body(y0=sec.base) + list(more))] + rails(sec, left, right)
                + openings(sec) + surface_parts(flat_surface(), straight) + corners(name, sec))

    add_conveyor("conveyor_belt", 'new BlockConveyor("conveyor_belt", ConveyorType.BELT)',
                 names_of("Conveyor Belt", "Förderband", "Cinta Transportadora",
                          "Transportband"), line("conveyor_belt", NARROW), tex)

    add_conveyor("conveyor_belt_guarded",
                 'new BlockConveyor("conveyor_belt_guarded", ConveyorType.BELT_GUARDED)',
                 names_of("Conveyor Belt (Guarded)", "Förderband (mit Seitenschutz)",
                          "Cinta Transportadora (con Guardas)", "Transportband (med Skydd)"),
                 line("conveyor_belt_guarded", GUARDED), tex)

    # hung from above by a rod on each rail; an open side has none, so nothing stands in the way
    def rod(x, z):
        return [B((x - 0.4, 9, z - 0.4), (x + 0.4, 16, z + 0.4), "steel", SIDES),
                B((x - 0.8, 15.4, z - 0.8), (x + 0.8, 16, z + 0.8), "steel", ALL)]
    arc = 15.0 * math.sqrt(0.5)      # the middle of a corner's outside rail
    overhead = line("conveyor_belt_overhead", HUNG, (), rod(1, 8), rod(15, 8)) + [
        ("corner_left_rods", {"sides": "corner_left"}, rod(1, 1) + rod(arc, arc)),
        ("corner_right_rods", {"sides": "corner_right"}, rod(15, 1) + rod(16 - arc, arc))]
    add_conveyor("conveyor_belt_overhead",
                 'new BlockConveyor("conveyor_belt_overhead", ConveyorType.BELT_OVERHEAD)',
                 names_of("Overhead Conveyor", "Hängeförderer", "Transportador Aéreo",
                          "Takhängd Transportör"), overhead, tex)

    stop = ([("frame", {}, body() + [B((2, 8, 0), (14, 11, 1.5), "bumper", ALL,
                                       per={"up": "rubber", "down": "rubber",
                                            "east": "rubber", "west": "rubber"},
                                       uv={"south": [2, 5, 14, 8], "north": [2, 5, 14, 8]})])]
            + rails(NARROW) + surface_parts(flat_surface()))
    add_conveyor("conveyor_end_stop",
                 'new BlockConveyor("conveyor_end_stop", ConveyorType.END_STOP)',
                 names_of("Conveyor End Stop", "Förderband-Endanschlag",
                          "Tope Final de Cinta", "Transportbandsstopp"), stop,
                 textures({"bumper": "bumper"}))

    # the rubber lip at the exit laps onto the carousel
    feed_plain = body() + [
        R((0, 0, 0), (2, 11, 16), "guard"), R((14, 0, 0), (16, 11, 16), "guard"),
        B((2, 7.4, -0.8), (14, 8.2, 0.6), "rubber", ALL)]
    feed = ([("frame", {}, feed_plain + [
        B((0.5, 11, 13), (1.5, OVER, 14), "steel", SIDES),
        B((14.5, 11, 13), (15.5, OVER, 14), "steel", SIDES),
        B((0.5, OVER, 13), (15.5, OVER + 1, 14), "steel", ALL),
        B((4, OVER + 1, 13), (12, OVER + 5, 14), "label", ("north", "south"),
          uv={"north": [0, 0, 16, 16], "south": [0, 0, 16, 16]}),
        B((4, OVER + 1, 13), (12, OVER + 5, 14), "steel", ("up", "east", "west"))])]
        + surface_parts(flat_surface()))
    add_conveyor("conveyor_feed_head",
                 'new BlockConveyor("conveyor_feed_head", ConveyorType.FEED)',
                 names_of("Carousel Feed Head", "Karussell-Zuführung",
                          "Alimentador de Carrusel", "Karusellmatare"), feed,
                 textures({"label": "label_feed"}))
    # the same for the staff side: a make-up carousel's sign, or none
    add_conveyor("conveyor_feed_head_makeup",
                 'new BlockConveyor("conveyor_feed_head_makeup", ConveyorType.FEED)',
                 names_of("Carousel Feed Head (Make-Up)", "Karussell-Zuführung (Sortierung)",
                          "Alimentador de Carrusel (Clasificación)",
                          "Karusellmatare (Sortering)"), feed,
                 textures({"label": "label_makeup"}))
    add_conveyor("conveyor_feed_head_plain",
                 'new BlockConveyor("conveyor_feed_head_plain", ConveyorType.FEED)',
                 names_of("Carousel Feed Head (No Sign)", "Karussell-Zuführung (Ohne Schild)",
                          "Alimentador de Carrusel (Sin Letrero)",
                          "Karusellmatare (Utan Skylt)"),
                 [("frame", {}, feed_plain)] + surface_parts(flat_surface()), tex)

    zone = ([("frame", {}, body() + [
        B((0.5, 9, 1), (1.5, 12, 2), "steel", SIDES),
        B((14.5, 9, 1), (15.5, 12, 2), "steel", SIDES),
        B((0, 12, 0.5), (2, 14, 2.5), "eye", ALL),
        B((14, 12, 0.5), (16, 14, 2.5), "eye", ALL),
        B((-0.1, 1.5, 5), (0.5, 7.5, 11), "label", ("west",), uv={"west": [0, 0, 16, 16]}),
        B((15.5, 1.5, 5), (16.1, 7.5, 11), "label", ("east",), uv={"east": [0, 0, 16, 16]})])]
        + rails(NARROW) + surface_parts(flat_surface()))
    add_conveyor("conveyor_accumulation_zone",
                 'new BlockConveyor("conveyor_accumulation_zone", ConveyorType.ACCUMULATION)',
                 names_of("Accumulation Zone", "Staustrecke", "Zona de Acumulación",
                          "Ackumuleringszon"), zone,
                 textures({"eye": "eye", "label": "label_zone"}))


def roller_parts(head, wide):
    """An end roller: the belt wrapping round a drum at the cell's exit (head, the drive end,
    with its drive housing and a direction arrow) or entry (tail), between the same rails as the
    line it ends. Returns (parts, the item's parts)."""
    sec = WIDE if wide else NARROW
    w = sec.rail
    x0, x1 = (0.0, 16.0) if wide else (2.0, 14.0)
    zc = 4.0 if head else 12.0
    bed = [B((x0, 0, 8 if head else 0), (x1, BELT_Y, 16 if head else 8), "frame",
             ("south", "down") if head else ("north", "down"))]
    cap = lambda xa, xb: [B((xa, 2.5, zc - 1.5), (xb, 5.5, zc + 1.5), "steel", ALL)]
    left, right = cap(-0.3, 0), cap(16, 16.3)
    if head:
        right += [B((16 - max(w, 2), sec.rail_top, 0.5), (16, sec.rail_top + 2.5, 9.5), "steel",
                    ALL, per={"up": "arrow"}, uv={"up": [2, 1, 14, 15]})]
    sides = rails(sec, left, right)
    parts = [("frame", {}, bed)] + sides + mesh_surface(
        "belt", lambda mat: cg.end_roller(mat, x0, x1, head))
    flat = flat_surface(x0, x1, 4.0, 16) if head else flat_surface(x0, x1, 0, 12.0)
    item = ([("frame", {}, bed + lc.pipe_x(4.0, zc, 3.9, x0, x1, "drum"))] + sides
            + [("belt_still", {}, flat())])
    return parts, item


def rollers():
    tex = textures()
    for reg, t, head, wide, names in (
            ("conveyor_head_roller", "HEAD_ROLLER", True, False,
             ("Conveyor Head Roller", "Förderband-Antriebstrommel",
              "Rodillo Motriz de Cinta", "Transportbandets Drivtrumma")),
            ("conveyor_tail_roller", "TAIL_ROLLER", False, False,
             ("Conveyor Tail Roller", "Förderband-Umlenktrommel",
              "Rodillo de Cola de Cinta", "Transportbandets Ändtrumma")),
            ("conveyor_wide_head_roller", "WIDE_HEAD_ROLLER", True, True,
             ("Wide Conveyor Head Roller", "Breite Förderband-Antriebstrommel",
              "Rodillo Motriz de Cinta Ancha", "Brett Transportbands Drivtrumma")),
            ("conveyor_wide_tail_roller", "WIDE_TAIL_ROLLER", False, True,
             ("Wide Conveyor Tail Roller", "Breite Förderband-Umlenktrommel",
              "Rodillo de Cola de Cinta Ancha", "Brett Transportbands Ändtrumma"))):
        parts, item = roller_parts(head, wide)
        add_conveyor(reg, 'new BlockConveyor("%s", ConveyorType.%s)' % (reg, t),
                     names_of(*names), parts, tex, item_parts=item)


def shaft_base(lift):
    """The bottom cell of a lift or chute: a bed to belt height that the belt feeding it, or
    taking from it, meets as it would another belt."""
    return [B((3 if lift else 2, 0, 0), (14, BELT_Y, 16), "frame", ("north", "south", "down")),
            B((3 if lift else 2, 7, 0), (14, BELT_Y, 16), "steel", ("up",)),
            R((14, 0, 2), (16, 9, 14))]


def unpowered():
    """Gravity rollers and the drop chute: no belt, no motor, so no animation."""
    tex = textures({"gravity": "gravity", "chute": "chute"})
    bed = body(y1=6.5) + [B((2, 5.5, 0), (14, 6.5, 16), "frame", ("up",))]
    centres = (2.0, 6.0, 10.0, 14.0)
    parts = ([("frame", {}, bed)] + rails(NARROW)
             + [("rollers", {}, cg.rollers_across("drum", centres, 6.4, 1.6, 2.0, 14.0))])
    item = ([("frame", {}, body(y1=7.5) + [B((2, 6.5, 0), (14, 7.5, 16), "gravity", ("up",),
                                             uv={"up": [2, 0, 14, 16]})])] + rails(NARROW))
    add_conveyor("conveyor_gravity_rollers",
                 'new BlockConveyor("conveyor_gravity_rollers", ConveyorType.GRAVITY_ROLLER)',
                 names_of("Gravity Rollers", "Schwerkraft-Rollenbahn", "Rodillos por Gravedad",
                          "Gravitationsrullbana"), parts, tex, item_parts=item)

    # the chute: an open-fronted steel shaft; BlockConveyor gives a shaft's cell its place in the
    # `sides` property: left where it is the bottom one, right where it is the top one
    walls = [B((0, 0, 0), (2, 16, 16), "chute", ALL), B((14, 0, 0), (16, 16, 16), "chute", ALL)]
    back = [B((2, 0, 14), (14, 16, 16), "chute", ALL)]
    low_back = [B((2, 0, 14), (14, 7.9, 16), "chute", ALL)]
    foot = [B((2, 0, 0), (14, BELT_Y, 14), "steel", ("north", "up", "down"))]
    parts = [("frame", {}, walls), ("back", {"sides": "none|left"}, back),
             ("mouth", {"sides": "right|both"}, low_back),
             ("foot", {"sides": "left|both"}, foot)]
    add_conveyor("conveyor_drop_chute",
                 'new BlockConveyor("conveyor_drop_chute", ConveyorType.CHUTE)',
                 names_of("Baggage Drop Chute", "Gepäckrutsche", "Tolva de Equipaje",
                          "Bagageschakt"), parts, tex,
                 item_parts=[("frame", {}, walls), ("back", {}, back), ("foot", {}, foot)])


def posts():
    """Low corner posts for a piece open at its sides."""
    out = []
    for x in (0, 14):
        for z in (0, 14):
            out.append(R((x, 0, z), (x + 2, 9, z + 2)))
    return out


def open_bed():
    """The bed of a piece whose belt runs out to both sides: posts at its corners, in line with
    the rails of the belts before and after it, and a skirt between them up to the belt."""
    return posts() + [
        B((0, 0, 0), (16, BELT_Y, 16), "frame", ("down",)),
        B((2, 0, 0), (14, BELT_Y, 16), "frame", ("north", "south")),
        B((0, 0, 2), (16, BELT_Y, 14), "rail", ("east", "west"))]


# what stands over a belt clears the tallest thing that rides it: a large suitcase, 14 on the belt's 8
OVER = 24


def gantry(z=1.0, deep=0.4):
    """A frame over the belt with the piece's label on it: at the exit end, on the corner posts,
    so a side a bag leaves or joins by is clear."""
    return [B((0.5, 9, z - 0.75), (1.5, OVER, z + 0.75), "steel", SIDES),
            B((14.5, 9, z - 0.75), (15.5, OVER, z + 0.75), "steel", SIDES),
            B((0.5, OVER, z - 1), (15.5, OVER + 1.5, z + 1), "steel", ALL),
            B((4, OVER + 1.5, z - deep), (12, OVER + 5.5, z + deep), "label",
              ("north", "south"), uv={"north": [0, 0, 16, 16], "south": [0, 0, 16, 16]}),
            B((4, OVER + 1.5, z - deep), (12, OVER + 5.5, z + deep), "steel",
              ("up", "east", "west"))]


def routers():
    for reg, t, lab, extra, names in (
            ("conveyor_merge", "MERGE", "label_merge", [],
             ("Conveyor Merge", "Förderband-Zusammenführung", "Unión de Cintas",
              "Transportbandssammanslagning")),
            ("conveyor_splitter", "SPLITTER", "label_split", [],
             ("Conveyor Splitter", "Förderband-Verteiler", "Divisor de Cinta",
              "Transportbandsdelare")),
            ("conveyor_diverter", "DIVERTER", "label_sort",
             [B((7.25, 8, 2), (8.75, 8.3, 14), "yellow", SIDES + ("up",))],
             ("Conveyor Diverter", "Förderband-Weiche", "Desviador de Cinta",
              "Transportbandsväxel"))):
        parts = ([("frame", {}, open_bed() + gantry() + extra)]
                 + surface_parts(flat_surface(0, 16)))
        if t == "MERGE":       # it only takes from its sides: a rail where nothing feeds it
            parts += [("rail_left", {"sides": "none|right"}, [R((0, 8, 2), (2, 9, 14))]),
                      ("rail_right", {"sides": "none|left"}, [R((14, 8, 2), (16, 9, 14))])]
        add_conveyor(reg, 'new BlockConveyor("%s", ConveyorType.%s)' % (reg, t),
                     names_of(*names), parts, textures({"label": lab, "yellow": "yellow"}))
    # the screening machine: a scanner over the whole cell on four legs, a lead curtain on every
    # side, so what it rejects leaves through one
    curtain_y = (8.1, OVER)
    tunnel = [B((0, OVER, 0), (16, 32, 16), "screening", ALL,
                per={"up": "screening_top", "down": "screening_top"},
                uv={f: [0, 0, 16, 11.5] for f in SIDES})]
    for x in (0, 14):
        for z in (0, 14):
            tunnel.append(B((x, 9, z), (x + 2, OVER, z + 2), "screening_top", SIDES))
    tunnel += [B((2, curtain_y[0], z), (14, curtain_y[1], z), "curtain", ("north", "south"),
                 uv={"north": [2, 0, 14, 16], "south": [2, 0, 14, 16]}) for z in (1, 15)]
    tunnel += [B((x, curtain_y[0], 2), (x, curtain_y[1], 14), "curtain", ("east", "west"),
                 uv={"east": [2, 0, 14, 16], "west": [2, 0, 14, 16]}) for x in (1, 15)]
    screen = [("frame", {}, open_bed() + tunnel)] + surface_parts(flat_surface(0, 16))
    gates()
    add_conveyor("conveyor_screening_machine",
                 'new BlockConveyor("conveyor_screening_machine", ConveyorType.SCREENING)',
                 names_of("Inline Baggage Screening Machine", "Inline-Gepäckprüfanlage",
                          "Máquina de Inspección de Equipaje en Línea",
                          "Inbyggd Bagagescanner"), screen,
                 textures({"screening": "screening", "screening_top": "screening_top",
                           "curtain": "curtain"}))


def gates():
    """The animated diverters, the right-angle transfer and the tag pieces. A gate's moving part
    (the swing arm, the wheels, the strips) is not here: TileEntityConveyorGateRenderer draws it,
    the arm at rest along the side it swings from, the others only while they fire."""
    # the arm's pivots, on the posts at the upstream end (the renderer's arm turns about z 14)
    pivots = [R((0, 9, 12), (2, 12, 16), "guard"), R((14, 9, 12), (16, 12, 16), "guard"),
              R((0, 8, 12), (2, 9, 14)), R((14, 8, 12), (16, 9, 14))]
    swing = [("frame", {}, open_bed() + pivots)] + surface_parts(flat_surface(0, 16))
    add_conveyor("conveyor_swing_diverter",
                 'new BlockConveyor("conveyor_swing_diverter", ConveyorType.SWING_DIVERTER)',
                 names_of("Swing-Arm Diverter", "Schwenkarm-Weiche", "Desviador de Brazo",
                          "Svängarmsväxel"), swing, textures({"yellow": "yellow"}))

    bed = lambda: [B((1, BELT_Y + 0.04, 1), (15, BELT_Y + 0.04, 15), "slots", ("up",),
                     uv={"up": [1, 1, 15, 15]})]
    popup = ([("frame", {}, open_bed())] + surface_parts(flat_surface(0, 16))
             + [("bed", {}, bed())])
    add_conveyor("conveyor_popup_diverter",
                 'new BlockConveyor("conveyor_popup_diverter", ConveyorType.POPUP_DIVERTER)',
                 names_of("Pop-Up Wheel Diverter", "Pop-up-Radweiche",
                          "Desviador de Ruedas Emergentes", "Uppfällbar Hjulväxel"), popup,
                 textures({"slots": "slots"}))

    xfer = ([("frame", {}, open_bed() + [
        B((14.5, 9, 0.5), (15.5, 13, 1.5), "steel", SIDES),
        B((14, 13, 0), (16, 15, 4), "label", ("north", "south", "east", "west"),
          uv={"east": [0, 0, 16, 16], "west": [0, 0, 16, 16]}),
        B((14, 13, 0), (16, 15, 4), "steel", ("up", "down"))])]
        + surface_parts(flat_surface(0, 16)) + [("bed", {}, (bed(), {"slots": C.T("strip_slots")}))])
    add_conveyor("conveyor_right_angle_transfer",
                 'new BlockConveyor("conveyor_right_angle_transfer", ConveyorType.TRANSFER)',
                 names_of("Right-Angle Transfer", "Rechtwinkel-Umsetzer",
                          "Transferencia en Ángulo Recto", "Vinkelöverföring"), xfer,
                 textures({"slots": "slots", "label": "label_xfer"}))

    # these two only pass a bag straight on, so they keep the line's rails
    printer = ([("frame", {}, body() + gantry(8.0, 2.1) + [
        B((3, OVER + 1.5, 6), (13, OVER + 6.5, 10), "housing", ALL),
        B((6, OVER - 1, 6.8), (10, OVER, 9.2), "steel", ALL)])] + rails(NARROW)
        + surface_parts(flat_surface()))
    add_conveyor("conveyor_tag_printer",
                 'new BlockConveyor("conveyor_tag_printer", ConveyorType.TAG_PRINTER)',
                 names_of("Bag Tag Printer", "Gepäckanhänger-Drucker",
                          "Impresora de Etiquetas de Equipaje", "Bagagetaggskrivare"), printer,
                 textures({"label": "label_tag", "housing": "housing"}))

    reader = ([("frame", {}, open_bed() + gantry() + [
        B((0.5, 9, 14.5), (1.5, 12, 15.5), "steel", SIDES),
        B((14.5, 9, 14.5), (15.5, 12, 15.5), "steel", SIDES),
        B((0.5, 12, 12.5), (1.5, 20, 16), "eye", ALL, uv={"east": [0, 0, 16, 16]}),
        B((14.5, 12, 12.5), (15.5, 20, 16), "eye", ALL, uv={"west": [0, 0, 16, 16]})])]
        + surface_parts(flat_surface(0, 16)))
    add_conveyor("conveyor_tag_reader",
                 'new BlockConveyor("conveyor_tag_reader", ConveyorType.TAG_READER)',
                 names_of("Bag Tag Reader", "Gepäckanhänger-Leser",
                          "Lector de Etiquetas de Equipaje", "Bagagetaggläsare"), reader,
                 textures({"label": "label_read", "eye": "eye"}))


def status_panel():
    """The line status panel: a dark screen on a short post (the text is
    TileEntityConveyorStatusPanelRenderer's; PANEL_SCREEN_* below are its SCREEN_*)."""
    reg = "conveyor_status_panel"
    tex = {"housing": C.T("housing"), "screen": C.T("panel_screen"), "steel": C.T("steel"),
           "particle": C.T("housing")}
    els = [B((6.5, 0, 11.5), (9.5, 0.5, 14.5), "steel", ALL),
           B((7.5, 0.5, 12.5), (8.5, 6, 13.5), "steel", SIDES),
           B(PANEL_SCREEN_FROM, PANEL_SCREEN_TO, "housing", ALL, per={"north": "screen"},
             uv={"north": [0, 0, 16, 16]})]
    m = lc.model(tex, els)
    item = dict(m)
    item["display"] = gui_display(0.9, 0.0)
    C.add(reg, 'new BlockConveyorStatusPanel("%s")' % reg,
          names_of("Conveyor Line Status Panel", "Förderband-Statusanzeige",
                   "Panel de Estado de la Línea", "Statuspanel för Transportband"),
          {reg: m}, lc.facing_state(C.M(reg)), item=item, tab=TAB)


# the screen, facing north: TileEntityConveyorStatusPanelRenderer's SCREEN_X/Y/Z are its middle
# and front face (less a hair)
PANEL_SCREEN_FROM = (1, 6, 11)
PANEL_SCREEN_TO = (15, 15, 14)


def ramp_parts(reg, base, rise, wide):
    """A slope piece: the flat belts' cross-section swept up (or down) the true slope, so its
    deck, rails and skirts run on from the flat pieces' at both ends and from one piece of a
    slope to the next. The lower piece stands on legs."""
    sec = WIDE if wide else NARROW
    w = sec.rail
    x0, x1 = (0.0, 16.0) if wide else (2.0, 14.0)
    shift = base - BELT_Y
    path = cg.slope(shift, rise)
    bed = cg.frame(sec, path, 1, x0, x1)
    left = cg.rail(sec, path, 1, 0.0, w, w)
    right = cg.rail(sec, path, 1, 16 - w, 16.0, 16 - w)
    belt = lambda mat: cg.deck(sec, path, 1, x0, x1, mat)
    cg.check_slope(reg, cg.join(bed, left, right, belt("belt_still")), sec, (0, w, 16 - w, 16),
                   shift, rise)
    parts = [("frame", {}, bed), ("rail_left", {"sides": "none|right"}, left),
             ("rail_right", {"sides": "none|left"}, right)] + mesh_surface("belt", belt)
    if min(base, base + rise) >= 8:      # its underside rises off its own cell's floor
        z = 2.0 if rise > 0 else 14.0
        top = shift + abs(rise) * (16 - z if rise > 0 else z) / 16.0 + 0.4
        legs = lambda x: [B((x, 0, z - 1), (x + 1, top, z + 1), "steel", SIDES)]
        parts += [("leg_left", {"sides": "none|right"}, legs(0.5)),
                  ("leg_right", {"sides": "none|left"}, legs(14.5))]
    return parts


def ramp_item(base, rise, wide):
    """The slope as its item shows it, in boxes turned 22.5 degrees (an item model cannot be an
    OBJ here)."""
    w, h = (1, 2) if wide else (2, 1)
    x0, x1 = (0.0, 16.0) if wide else (2.0, 14.0)
    mid = base + rise / 2.0

    def tilt(el):
        el["rotation"] = {"origin": [8, mid, 8], "axis": "x",
                          "angle": 22.5 if rise > 0 else -22.5, "rescale": True}
        return el
    return [("frame", {}, [tilt(B((x0, mid - 6, 0), (x1, mid - 1, 16), "frame",
                                  ("down", "north", "south"))),
                           tilt(R((0, mid - 6, 0), (w, mid + h, 16))),
                           tilt(R((16 - w, mid - 6, 0), (16, mid + h, 16)))]),
            ("belt_still", {}, [tilt(B((x0, mid - 1, 0), (x1, mid, 16), "belt",
                                       ("up", "north", "south"),
                                       uv={"up": [x0, 0, x1, 16]}))])]


RAMPS = [
    # registry, first piece, second piece, (base, rise) of each, wide, names
    ("conveyor_incline", "INCLINE_A", "INCLINE_B", (8, 8), (0, 8), False,
     ("Conveyor Incline", "Förderband-Steigung", "Cinta Inclinada (Subida)",
      "Transportband Uppför")),
    ("conveyor_decline", "DECLINE_A", "DECLINE_B", (8, -8), (16, -8), False,
     ("Conveyor Decline", "Förderband-Gefälle", "Cinta Inclinada (Bajada)",
      "Transportband Nedför")),
    ("conveyor_wide_incline", "WIDE_INCLINE_A", "WIDE_INCLINE_B", (8, 8), (0, 8), True,
     ("Wide Conveyor Incline", "Breite Förderband-Steigung",
      "Cinta Ancha Inclinada (Subida)", "Brett Transportband Uppför")),
    ("conveyor_wide_decline", "WIDE_DECLINE_A", "WIDE_DECLINE_B", (8, -8), (16, -8), True,
     ("Wide Conveyor Decline", "Breites Förderband-Gefälle",
      "Cinta Ancha Inclinada (Bajada)", "Brett Transportband Nedför")),
]


def ramps():
    tex = textures()
    for reg, t1, t2, (b1, r1), (b2, r2), wide, names in RAMPS:
        for r, t, b, rise, tab in ((reg, t1, b1, r1, TAB), (reg + "_b", t2, b2, r2, HIDDEN)):
            add_conveyor(r, 'new BlockConveyor("%s", ConveyorType.%s)' % (r, t), names_of(*names),
                         ramp_parts(r, b, rise, wide), tex, tab=tab,
                         item_parts=ramp_item(8, r1, wide))


def lifts():
    """A vertical belt up the shaft's left side; items rise (or fall) beside it, in the middle,
    and leave forward at the top (or bottom). Posts carry the shaft's open side; the bottom cell
    has a bed the feeding belt meets, the top one a ledge on the side the belt there joins.
    BlockConveyor gives a shaft's cell its place in `sides`: left the bottom, right the top."""
    tex = textures()
    for reg, t, up, names in (
            ("conveyor_lift_up", "LIFT_UP", True,
             ("Vertical Conveyor (Up)", "Senkrechtförderer (Aufwärts)",
              "Elevador de Cinta (Subida)", "Vertikal Transportör (Upp)")),
            ("conveyor_lift_down", "LIFT_DOWN", False,
             ("Vertical Conveyor (Down)", "Senkrechtförderer (Abwärts)",
              "Elevador de Cinta (Bajada)", "Vertikal Transportör (Ned)"))):
        frame = [R((0, 0, 0), (2, 16, 16)),
                 R((2, 0, 0), (3, 16, 1)), R((2, 0, 15), (3, 16, 16)),
                 R((14, 0, 0), (16, 16, 2)), R((14, 0, 14), (16, 16, 16)),
                 B((14.5, 14, 2), (15.5, 15, 14), "steel", ("up", "down", "east", "west"))]
        ledge = [B((3, 7, 0 if up else 12.5), (14, 8, 3.5 if up else 16), "steel", ALL)]
        motions = []
        for motion, cond in MOTIONS:
            name = BELT_TEX[motion]
            if not up and motion != "still":
                name = BELT_TEX["reverse" if motion == "run" else "run"]
            motions.append(("belt_" + motion, cond,
                            ([B((2, 0, 1), (3, 16, 15), "belt", ("east",),
                                uv={"east": [1, 0, 15, 16]})], {"belt": C.T(name)})))
        parts = [("frame", {}, frame), ("foot", {"sides": "left|both"}, shaft_base(True)),
                 ("ledge", {"sides": "right"}, ledge)] + motions
        add_conveyor(reg, 'new BlockConveyor("%s", ConveyorType.%s)' % (reg, t),
                     names_of(*names), parts, tex,
                     item_parts=[parts[0], parts[1], motions[-1]])


def wide():
    tex = textures()
    belt = ([("frame", {"sides": STRAIGHT}, body(0, 16))] + rails(WIDE)
            + surface_parts(flat_surface(0, 16), {"sides": STRAIGHT}))
    outside = belt + corners("conveyor_wide_outside_corner", WIDE, inner_rail=False,
                             x0=0.0, x1=16.0)
    # an inside corner knows its hand from the lane beside it: joined on the right, it is fed
    # from the left. Alone, or between two lanes, it draws as a plain lane.
    alone = {"sides": "none|both"}
    inside = ([("frame", alone, body(0, 16)),
               ("rails", {"sides": "none"}, [R((0, 0, 0), (1, 10, 16)),
                                             R((15, 0, 0), (16, 10, 16))])]
              + surface_parts(flat_surface(0, 16), alone)
              + corners("conveyor_wide_inside_corner", WIDE, ("right", "left"),
                        outer_rail=False, x0=1.0, x1=16.0, filler=True))
    for reg, t, parts, names in (
            ("conveyor_wide_belt", "WIDE_BELT", belt,
             ("Wide Conveyor Belt", "Breites Förderband", "Cinta Transportadora Ancha",
              "Brett Transportband")),
            ("conveyor_wide_inside_corner", "WIDE_INSIDE_CORNER", inside,
             ("Wide Conveyor Inside Corner", "Breites Förderband (Innenkurve)",
              "Cinta Ancha (Curva Interior)", "Brett Transportband (Innerkurva)")),
            ("conveyor_wide_outside_corner", "WIDE_OUTSIDE_CORNER", outside,
             ("Wide Conveyor Outside Corner", "Breites Förderband (Außenkurve)",
              "Cinta Ancha (Curva Exterior)", "Brett Transportband (Ytterkurva)"))):
        add_conveyor(reg, 'new BlockConveyor("%s", ConveyorType.%s)' % (reg, t),
                     names_of(*names), parts, tex,
                     item_parts=corner_item(reg == "conveyor_wide_inside_corner")
                     if parts is not belt else None)


def corner_item(inside):
    """A wide corner's item: its two rails at the turn, and the belt turning on the diagonal."""
    if inside:
        fence = [R((0, 0, 0), (2, 10, 2))]
    else:
        fence = [R((15, 0, 0), (16, 10, 16)), R((0, 0, 15), (15, 10, 16))]
    return [("frame", {}, body(0, 16) + fence + [B((0, 0, 0), (16, 8, 16), "frame",
                                                   ("east", "west"))]),
            ("belt_still", {}, flat_surface(0, 16)())]


# ------------------------------------------------------------------------------------------
# The photo-eye, the emergency stops and the warning devices
# ------------------------------------------------------------------------------------------
def photo_eye():
    """A photo-eye on a short post, beside a belt and looking across it (north, at the belt
    in front of it)."""
    reg = "conveyor_photo_eye"
    tex = {"housing": C.T("housing"), "eye": C.T("eye"), "steel": C.T("steel"),
           "particle": C.T("housing")}
    els = [B((6.5, 0, 12.5), (9.5, 0.5, 15.5), "steel", ALL),
           B((7.5, 0.5, 13.5), (8.5, 9, 14.5), "steel", SIDES),
           B((6, 9, 11), (10, 13, 15), "housing", ALL, per={"north": "eye"},
             uv={"north": [0, 0, 16, 16]})]
    m = lc.model(tex, els)
    item = dict(m)
    item["display"] = gui_display(0.9, 0.0)
    C.add(reg, 'new BlockConveyorPhotoEye("%s")' % reg,
          names_of("Conveyor Photo-Eye", "Förderband-Lichtschranke",
                   "Fotocélula de Cinta", "Fotocell för Transportband"),
          {reg: m}, lc.facing_state(C.M(reg)), item=item, tab=TAB)


def estops():
    """The mushroom-button E-stop in its yellow box (on a wall, the wall at z = 16), and the
    pull-cord along a belt's side; latched, the button is pushed in, the cord pulled down."""
    tex = {"face": C.T("estop_face"), "yellow": C.T("yellow"), "red": C.T("red"),
           "steel": C.T("steel"), "particle": C.T("yellow")}
    for reg, cord, names in (
            ("conveyor_estop", False, ("Conveyor Emergency Stop", "Förderband-Not-Halt",
                                       "Parada de Emergencia de Cinta",
                                       "Nödstopp för Transportband")),
            ("conveyor_pull_cord", True, ("Conveyor Pull-Cord Stop", "Förderband-Reißleine",
                                          "Cable de Parada de Cinta",
                                          "Nödlina för Transportband"))):
        models = {}
        for latched in (False, True):
            if cord:
                sag = 10.5 if latched else 12
                els = [B((0, 9, 14.5), (1, 14, 16), "steel", ALL),
                       B((15, 9, 14.5), (16, 14, 16), "steel", ALL),
                       B((1, 12, 15), (7.5, 12.6, 15.6), "yellow", ALL),
                       B((8.5, 12, 15), (15, 12.6, 15.6), "yellow", ALL),
                       B((7.5, sag, 14.8), (8.5, 12.6, 15.8), "red", ALL)]
            else:
                depth = 13.2 if latched else 12.4
                els = [B((5, 4, 14), (11, 12, 16), "yellow", ALL, per={"north": "face"},
                         uv={"north": [0, 0, 16, 16]}),
                       B((7.25, 7.25, 13.4), (8.75, 8.75, 14), "steel", ALL),
                       B((6.5, 6.5, depth), (9.5, 9.5, depth + 0.8), "red", ALL)]
            models[reg + ("_latched" if latched else "")] = lc.model(tex, els)
        item = dict(models[reg])
        item["display"] = gui_display(0.9, 0.0)
        state = lc.facing_state(C.M(reg), {"latched": {
            "false": {}, "true": {"model": C.M(reg + "_latched")}}})
        C.add(reg, 'new BlockConveyorEStop("%s", %s)' % (reg, "true" if cord else "false"),
              names_of(*names), models, state, item=item, tab=TAB)


def beacon_els(y0):
    return [B((6, y0, 6), (10, y0 + 1.5, 10), "housing", ALL),
            B((6.5, y0 + 1.5, 6.5), (9.5, y0 + 5, 9.5), "lens", ALL, shade=False),
            B((7, y0 + 5, 7), (9, y0 + 5.5, 9), "housing", ALL)]


def buzzer_els(y0):
    return [B((5, y0, 5), (11, y0 + 4, 11), "housing", ALL,
              per={"north": "grille", "south": "grille", "east": "grille", "west": "grille"})]


def warning_devices():
    kinds = (
        ("conveyor_beacon", "BEACON", beacon_els,
         ("Conveyor Warning Beacon", "Förderband-Warnleuchte", "Baliza de Aviso de Cinta",
          "Varningsljus för Transportband")),
        ("conveyor_buzzer", "BUZZER", buzzer_els,
         ("Conveyor Warning Buzzer", "Förderband-Warnsummer", "Zumbador de Aviso de Cinta",
          "Varningssummer för Transportband")),
        ("conveyor_beacon_buzzer", "COMBO", lambda y: buzzer_els(y) + beacon_els(y + 4),
         ("Conveyor Beacon and Buzzer", "Förderband-Warnleuchte mit Summer",
          "Baliza y Zumbador de Cinta", "Varningsljus och Summer för Transportband")))
    for reg, kind, els_of, names in kinds:
        variants = {}
        models = {}
        for lit in (False, True):
            tex = {"housing": C.T("housing"), "grille": C.T("grille"), "steel": C.T("steel"),
                   "lens": C.T("lens_lit" if lit else "lens_off"), "particle": C.T("housing")}
            floor = [B((6.5, 0, 6.5), (9.5, 0.5, 9.5), "steel", ALL)] + els_of(0.5)
            # on a wall (facing north: the wall is at z = 16): an arm out, the device on its end
            wall = ([B((7, 2, 10), (9, 3, 15), "steel", ALL),
                     B((6, 0, 15), (10, 4, 16), "steel", ALL),
                     B((5.5, 3, 5.5), (10.5, 3.5, 10.5), "steel", ALL)] + els_of(3.5))
            suffix = "_lit" if lit else ""
            models[reg + "_floor" + suffix] = lc.model(tex, floor)
            models[reg + "_wall" + suffix] = lc.model(tex, wall)
            for facing in ("up", "down", "north", "east", "south", "west"):
                key = "facing=%s,lit=%s" % (facing, "true" if lit else "false")
                if facing in ("up", "down"):
                    v = {"model": C.M(reg + "_floor" + suffix)}
                    if facing == "down":
                        v["x"] = 180
                else:
                    v = {"model": C.M(reg + "_wall" + suffix)}
                    y = dict(FACINGS)[facing]
                    if y:
                        v["y"] = y
                variants[key] = v
        item = dict(models[reg + "_floor"])
        item["display"] = gui_display(1.0, 1.0)
        C.add(reg, 'new BlockConveyorWarning("%s", BlockConveyorWarning.Kind.%s)' % (reg, kind),
              names_of(*names), models, {"variants": variants}, item=item, tab=TAB)


# ------------------------------------------------------------------------------------------
# Bags
# ------------------------------------------------------------------------------------------
def suitcase_els(x0, x1, z0, z1, h):
    plain = {"south": "plain", "east": "plain", "west": "plain", "up": "plain", "down": "plain"}
    return [B((x0, 1, z0), (x1, h, z1), "shell", ALL, per=plain,
              uv={"north": [0, 0, 16, 16], "south": [0, 0, 16, 16]}),
            B((x0 + 0.5, 0, z0 + 0.5), (x0 + 1.5, 1, z0 + 1.5), "wheel", ALL),
            B((x1 - 1.5, 0, z0 + 0.5), (x1 - 0.5, 1, z0 + 1.5), "wheel", ALL),
            B((x0 + 0.5, 0, z1 - 1.5), (x0 + 1.5, 1, z1 - 0.5), "wheel", ALL),
            B((x1 - 1.5, 0, z1 - 1.5), (x1 - 0.5, 1, z1 - 0.5), "wheel", ALL),
            B((x0 + 2, h, (z0 + z1) / 2 - 0.5), (x1 - 2, h + 1, (z0 + z1) / 2 + 0.5),
              "handle", ALL)]


BAGS = [
    # registry, box (x0 y0 z0 x1 y1 z1), elements, textures, names
    ("baggage_duffel", (2, 0, 5, 14, 5, 11),
     [B((2.5, 0, 5), (13.5, 5, 11), "duffel", ALL),
      B((2, 0.5, 5.5), (2.5, 4.5, 10.5), "end", ALL),
      B((13.5, 0.5, 5.5), (14, 4.5, 10.5), "end", ALL),
      B((5, 5, 7.6), (11, 5.6, 8.4), "handle", ALL)],
     {"duffel": "duffel", "end": "duffel_end", "handle": "handle"},
     ("Duffel Bag", "Reisetasche", "Bolsa de Viaje", "Bag")),
    ("baggage_backpack", (4.5, 0, 6, 11.5, 9, 10),
     [B((4.5, 0, 6.5), (11.5, 9, 10), "pack", ALL),
      B((5.5, 1, 5.8), (10.5, 5, 6.5), "pocket", ALL),
      B((7, 9, 7.75), (9, 9.8, 8.75), "handle", ALL)],
     {"pack": "backpack", "pocket": "backpack_pocket", "handle": "handle"},
     ("Backpack", "Rucksack", "Mochila", "Ryggsäck")),
    ("baggage_garment_bag", (2, 0, 4, 14, 2.5, 12),
     [B((2, 0, 4), (14, 2.5, 12), "garment", ALL),
      B((7.5, 0.5, 3), (8.5, 2, 4), "handle", ALL)],
     {"garment": "garment", "handle": "handle"},
     ("Garment Bag", "Kleidersack", "Portatrajes", "Klädpåse")),
    ("baggage_golf_bag", (1, 0, 5, 15, 5, 11),
     [B((1, 0, 5.5), (13, 5, 10.5), "golf", ALL),
      B((13, 0, 5), (15, 5, 11), "end", ALL),
      B((4, 5, 7.6), (10, 5.6, 8.4), "handle", ALL)],
     {"golf": "golf", "end": "golf_end", "handle": "handle"},
     ("Golf Travel Bag", "Golf-Reisetasche", "Funda de Viaje para Golf", "Golfresebag")),
    ("baggage_box", (3, 0, 3, 13, 8, 13),
     [B((3, 0, 3), (13, 8, 13), "box", ALL, per={"up": "top", "down": "top"})],
     {"box": "box", "top": "box_top"},
     ("Cardboard Box", "Karton", "Caja de Cartón", "Kartong")),
    ("baggage_tote_bin", (2, 0, 3, 14, 6, 13),
     [B((2.5, 0, 3.5), (13.5, 5, 12.5), "tote", ALL),
      B((2, 5, 3), (14, 6, 13), "rim", ALL)],
     {"tote": "tote", "rim": "tote_rim"},
     ("Baggage Tote Bin", "Gepäckwanne", "Bandeja de Equipaje", "Bagagelåda")),
]


def bags():
    def add(reg, box, els, tex, names):
        t = {k: C.T(v) for k, v in tex.items()}
        t["particle"] = t[next(iter(tex))]
        m = lc.model(t, els)
        item = dict(m)
        item["display"] = gui_display(0.9, 1.0)
        C.add(reg, 'new BlockBagProp("%s", %s)' % (reg, gp.box_java(box)), names_of(*names),
              {reg: m}, lc.facing_state(C.M(reg)), item=item, tab=TAB)
    for suffix, _, names in SUITCASES:
        reg = "baggage_suitcase_" + suffix
        large = suffix.startswith("large")
        box = (4, 0, 5.5, 12, 13, 10.5) if large else (5, 0, 6, 11, 10, 10)
        els = suitcase_els(box[0], box[3], box[2], box[5], box[4] - 1)
        add(reg, box, els, {"shell": "shell_" + suffix, "plain": "shell_" + suffix + "_plain",
                            "wheel": "wheel", "handle": "handle"}, names)
    for reg, box, els, tex, names in BAGS:
        add(reg, box, els, tex, names)


# ------------------------------------------------------------------------------------------
# Words
# ------------------------------------------------------------------------------------------
def lang():
    L = C.add_lang
    L("itemGroup.tabtransitconveyors", ("CSM: Baggage & Conveyors", "CSM: Gepäck & Förderbänder",
                                        "CSM: Equipaje y Cintas",
                                        "CSM: Bagage & Transportband"))
    L("csm.conveyor.mode.stop", ("Redstone stops this belt (a zone: holds it)",
                                 "Redstone hält dieses Band an (Staustrecke: hält)",
                                 "La piedra roja detiene esta cinta (zona: retiene)",
                                 "Rödsten stoppar det här bandet (zon: håller)"))
    L("csm.conveyor.mode.enable", ("Redstone runs this belt (a zone: releases it)",
                                   "Redstone lässt dieses Band laufen (Staustrecke: gibt frei)",
                                   "La piedra roja pone en marcha esta cinta (zona: libera)",
                                   "Rödsten kör det här bandet (zon: släpper)"))
    L("csm.conveyor.mode.reverse", ("Redstone reverses this belt",
                                    "Redstone kehrt dieses Band um",
                                    "La piedra roja invierte esta cinta",
                                    "Rödsten backar det här bandet"))
    L("csm.conveyor.turned", ("Belt turned round", "Band umgedreht", "Cinta invertida",
                              "Bandet vänt"))
    L("csm.conveyor.filter.title", ("Diverter Filter", "Weichenfilter", "Filtro del Desviador",
                                    "Växelfilter"))
    L("csm.conveyor.filter.screening", ("Screening: Suspect Items", "Prüfung: Verdächtige Teile",
                                        "Inspección: Objetos Sospechosos",
                                        "Kontroll: Misstänkta Föremål"))
    L("csm.conveyor.filter.left", ("Matches leave to the left", "Treffer gehen nach links",
                                   "Las coincidencias salen por la izquierda",
                                   "Träffar går åt vänster"))
    L("csm.conveyor.filter.right", ("Matches leave to the right", "Treffer gehen nach rechts",
                                    "Las coincidencias salen por la derecha",
                                    "Träffar går åt höger"))
    L("csm.conveyor.filter.mode.item", ("I", "G", "O", "F"))
    L("csm.conveyor.filter.mode.ore", ("O", "O", "D", "O"))
    L("csm.conveyor.filter.mode.mod", ("M", "M", "M", "M"))
    L("csm.conveyor.filter.empty", ("Click your items below to add them",
                                    "Gegenstände unten anklicken, um sie hinzuzufügen",
                                    "Pulsa tus objetos abajo para añadirlos",
                                    "Klicka på dina föremål nedan för att lägga till"))
    L("csm.conveyor.filter.hint", ("I item, O ore name, M mod; click an entry to remove it",
                                   "G Gegenstand, O Erzname, M Mod; Eintrag anklicken entfernt",
                                   "O objeto, D diccionario, M mod; pulsa una entrada para quitarla",
                                   "F föremål, O malmnamn, M mod; klicka för att ta bort"))
    L("csm.conveyor.warning.title", ("Conveyor Warning", "Förderband-Warnung",
                                     "Aviso de Cinta", "Transportbandsvarning"))
    L("csm.conveyor.warning.mode.off", ("Warns: never", "Warnt: nie", "Avisa: nunca",
                                        "Varnar: aldrig"))
    L("csm.conveyor.warning.mode.startup", ("Warns: before its belt starts",
                                            "Warnt: bevor das Band anläuft",
                                            "Avisa: antes de arrancar la cinta",
                                            "Varnar: innan bandet startar"))
    L("csm.conveyor.warning.mode.items", ("Warns: while items ride (or it is powered)",
                                          "Warnt: solange Teile darauf sind (oder bei Strom)",
                                          "Avisa: mientras hay objetos (o con señal)",
                                          "Varnar: medan föremål åker (eller vid signal)"))
    L("csm.conveyor.warning.mode.both", ("Warns: at start-up and while items ride",
                                         "Warnt: beim Anlauf und solange Teile darauf sind",
                                         "Avisa: al arrancar y mientras hay objetos",
                                         "Varnar: vid start och medan föremål åker"))
    L("csm.conveyor.warning.sound.on", ("Buzzer: on", "Summer: an", "Zumbador: activado",
                                        "Summer: på"))
    L("csm.conveyor.warning.sound.off", ("Buzzer: off", "Summer: aus",
                                         "Zumbador: desactivado", "Summer: av"))
    L("csm.conveyor.warning.sound.none", ("No buzzer", "Kein Summer", "Sin zumbador",
                                          "Ingen summer"))
    L("csm.conveyor.warning.seconds", ("Start-up warning: %s s", "Anlaufwarnung: %s s",
                                       "Aviso de arranque: %s s", "Startvarning: %s s"))
    L("csm.conveyor.tag.none", ("This printer has no destination set: right-click it empty-handed",
                                "Kein Ziel eingestellt: mit leerer Hand rechtsklicken",
                                "Sin destino: haz clic derecho con la mano vacía",
                                "Inget mål inställt: högerklicka med tom hand"))
    L("csm.conveyor.tag.printed", ("Tagged for %s", "Etikettiert für %s", "Etiquetado para %s",
                                   "Taggad till %s"))
    L("csm.conveyor.tag.tooltip", ("Bag tag: %s", "Gepäckanhänger: %s",
                                   "Etiqueta de equipaje: %s", "Bagagetagg: %s"))
    L("csm.conveyor.tag.printer.title", ("Bag Tag Printer", "Gepäckanhänger-Drucker",
                                         "Impresora de Etiquetas", "Taggskrivare"))
    L("csm.conveyor.tag.printer.hint", ("Destination code (up to 8 letters or digits)",
                                        "Zielcode (bis 8 Buchstaben oder Ziffern)",
                                        "Código de destino (hasta 8 letras o cifras)",
                                        "Destinationskod (upp till 8 tecken)"))
    L("csm.conveyor.tag.reader.title", ("Bag Tag Reader", "Gepäckanhänger-Leser",
                                        "Lector de Etiquetas", "Taggläsare"))
    L("csm.conveyor.tag.reader.hint", ("Codes to send off, by commas (up to 8)",
                                       "Auszuleitende Codes, mit Kommas (bis 8)",
                                       "Códigos a desviar, con comas (hasta 8)",
                                       "Koder att leda av, med komman (upp till 8)"))
    L("csm.conveyor.status.running", ("RUNNING", "LÄUFT", "EN MARCHA", "I DRIFT"))
    L("csm.conveyor.status.reversed", ("REVERSED", "RÜCKWÄRTS", "INVERTIDA", "BACKAR"))
    L("csm.conveyor.status.stopped", ("STOPPED", "GESTOPPT", "PARADA", "STOPPAD"))
    L("csm.conveyor.status.starting", ("STARTING", "ANLAUF", "ARRANCANDO", "STARTAR"))
    L("csm.conveyor.status.estop", ("E-STOP", "NOT-HALT", "PARADA EMERG.", "NÖDSTOPP"))
    L("csm.conveyor.status.jammed", ("JAMMED", "STAU", "ATASCO", "STOCKNING"))
    L("csm.conveyor.status.rate", ("%s /min", "%s /min", "%s /min", "%s /min"))
    L("csm.conveyor.status.total", ("Total %s", "Gesamt %s", "Total %s", "Totalt %s"))
    L("csm.conveyor.eye.pulse", ("Photo-eye: a pulse for each item passing",
                                 "Lichtschranke: ein Impuls je durchlaufendem Teil",
                                 "Fotocélula: un pulso por cada objeto que pasa",
                                 "Fotocell: en puls för varje föremål som passerar"))
    L("csm.conveyor.eye.steady", ("Photo-eye: on while its beam is blocked",
                                  "Lichtschranke: an, solange sie unterbrochen ist",
                                  "Fotocélula: activa mientras el haz está cortado",
                                  "Fotocell: på medan strålen är bruten"))
    L("csm.conveyor.eye.jam", ("Photo-eye: jam signal after %s s blocked",
                               "Lichtschranke: Staumeldung nach %s s Unterbrechung",
                               "Fotocélula: señal de atasco tras %s s cortada",
                               "Fotocell: stoppsignal efter %s s bruten"))


register_textures()
belts()
rollers()
ramps()
lifts()
wide()
unpowered()
routers()
photo_eye()
status_panel()
estops()
warning_devices()
bags()
lang()

if __name__ == "__main__":
    sys.exit(C.main())
