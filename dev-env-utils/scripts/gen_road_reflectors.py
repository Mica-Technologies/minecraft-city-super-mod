#!/usr/bin/env python3
"""
gen_road_reflectors.py -- raised pavement markers (road reflectors) that sit on the road paint
lines, straight or slanted, turned to the line's angle.

One block per colour pair, slope and facing:
``road_reflector_<colours>_<slope>_<pos|neg>`` for ``white_red`` and ``yellow_red``, and
``road_reflector_yellow_yellow_<slope>`` (both faces alike, so it has no facing). ``slope`` is the
paint's: ``straight``, ``1x1``, ``1x2``, ``1x3``, ``1x4``, ``1x8_x``, ``1x8_z``.

THE METADATA is the road paint's, unchanged (``RoadPaintShape``): the cell of the line, its drift
and its axis. A world generator writing a dashed line puts in a gap cell the metadata that cell's
paint would have had. The marker sits on the line's centre at the middle of the cell, its long
axis along the line.

THE FACING is in the id, because the paint's layout leaves no spare bit for 1:3, 1:4 and 1:8.
``_pos``: the bright face (white or yellow) meets traffic travelling toward + on the line's run
axis (+Z for a line along Z, +X along X); the red face is seen by traffic going the other way.
``_neg`` is the other way round. The two share every model: the marker is the same shape end to
end, so ``_neg`` only swaps the two faces' textures in its blockstate.

Every model is a small OBJ prism, a trapezoid in profile with its lenses on the sloped ends,
drawn at y = 0 and moved down onto the road by the block's render offset like the paint.

Each lens texture has an OptiFine ``_e`` emissive companion, so under OptiFine the lenses glow at
night and the body does not; without OptiFine nothing references it.

Usage:
    py -3 gen_road_reflectors.py               # writes into the repo tree
    py -3 gen_road_reflectors.py --check       # lists drift, writes nothing; exit 1 on drift
    py -3 gen_road_reflectors.py --fragments   # prints the tab and lang lines

Requires Pillow.
"""
import argparse
import hashlib
import math
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402
import gen_road_paint as paint  # noqa: E402

GENERATOR = os.path.basename(__file__)
OWNER = "roads"
MODEL_DIR = layout.asset_dir_for_write(OWNER, "models/block/roadreflector")
ITEM_MODEL_DIR = layout.asset_dir_for_write(OWNER, "models/item")
BLOCKSTATE_DIR = layout.asset_dir_for_write(OWNER, "blockstates")
TEXTURE_DIR = layout.asset_dir_for_write(OWNER, "textures/blocks/roadreflector")
ICON_DIR = layout.asset_dir_for_write(OWNER, "textures/items/roadreflector")

MTL_NAME = "road_reflector.mtl"

PX = 1.0 / 16.0

# --- the marker, in blocks (a sixteenth is 6 cm): a 4 in marker would be lost at this scale, so it
#     is drawn about 18 cm square, as markers read from a car's height -------------------------------
HALF_BASE = 1.5 * PX      # half its length along the line, at the road
HALF_TOP = 0.6 * PX       # half the length of its flat top
HALF_WIDTH = 1.4 * PX     # half its width across the line
HEIGHT = 0.8 * PX
#: How far its foot reaches below the road surface, so a marker lifted onto a layer of paint
#: shows no gap under its edge (the paint's own skirt depth).
FOOT = paint.SKIRT

#: (token, bright face, other face, body, English name). BlockRoadReflector's order.
COLOURS = [
    ("white_red", "white", "red", "white", "White/Red"),
    ("yellow_red", "yellow", "red", "yellow", "Yellow/Red"),
    ("yellow_yellow", "yellow", "yellow", "yellow", "Yellow/Yellow"),
]

LENS_RGB = {"white": (236, 236, 228), "yellow": (240, 182, 24), "red": (206, 30, 30)}
BODY_RGB = {"white": (226, 226, 220), "yellow": (222, 176, 46)}

FACINGS = [("pos", "+"), ("neg", "-")]

LOCALES = {
    "de_de": {
        "name": "Fahrbahnreflektor (%s, %s)",
        "facing": "Fahrbahnreflektor (%s, %s, %s)",
        "colour": {"white_red": "Weiß/Rot", "yellow_red": "Gelb/Rot",
                   "yellow_yellow": "Gelb/Gelb"},
        "dir": {"pos": "Hell nach +", "neg": "Hell nach -"},
    },
    "es_es": {
        "name": "Captafaro (%s, %s)",
        "facing": "Captafaro (%s, %s, %s)",
        "colour": {"white_red": "Blanco/Rojo", "yellow_red": "Amarillo/Rojo",
                   "yellow_yellow": "Amarillo/Amarillo"},
        "dir": {"pos": "Cara Clara Hacia +", "neg": "Cara Clara Hacia -"},
    },
    "sv_se": {
        "name": "Vägbanereflex (%s, %s)",
        "facing": "Vägbanereflex (%s, %s, %s)",
        "colour": {"white_red": "Vit/Röd", "yellow_red": "Gul/Röd",
                   "yellow_yellow": "Gul/Gul"},
        "dir": {"pos": "Ljus Mot +", "neg": "Ljus Mot -"},
    },
}

_write = paint._write
_png = paint._png
_json = paint._json


# --- geometry -------------------------------------------------------------------------------------
def marker_frame(slope_token, cells, cell, drift_negative):
    """The marker's centre and unit vectors in the unit frame (lateral, along-within-cell)."""
    if slope_token == "straight":
        lat0, dlat = 0.5, 0.0
    else:
        lat0 = 1.0 if drift_negative else 0.0
        dlat = (-1.0 if drift_negative else 1.0) / cells
    centre = (lat0 + dlat * (cell + 0.5), 0.5)
    length = math.hypot(dlat, 1.0)
    direction = (dlat / length, 1.0 / length)        # toward + along the run
    normal = (direction[1], -direction[0])            # across it
    return centre, direction, normal


def _block(point, along_x):
    lat, along = point
    return (along, lat) if along_x else (lat, along)


def marker_faces(slope_token, cells, cell, drift_negative, along_x):
    """The marker's faces as (material, [(x, y, z), ...] counter-clockwise seen from outside)."""
    (cl, ca), (dl, da), (nl, na) = marker_frame(slope_token, cells, cell, drift_negative)

    def at(t, s, y):
        # t along the line, s across it, y up
        x, z = _block((cl + dl * t + nl * s, ca + da * t + na * s), along_x)
        return (x, y, z)

    b, tp, w, h, f = HALF_BASE, HALF_TOP, HALF_WIDTH, HEIGHT, -FOOT
    # Corners: foot (y = f) at +-b, top (y = h) at +-tp; s = +-w.
    faces = [
        ("body", [at(-tp, -w, h), at(-tp, w, h), at(tp, w, h), at(tp, -w, h)]),       # top
        ("front", [at(-b, -w, f), at(-b, w, f), at(-tp, w, h), at(-tp, -w, h)]),     # toward -
        ("back", [at(b, w, f), at(b, -w, f), at(tp, -w, h), at(tp, w, h)]),          # toward +
        ("body", [at(-b, w, f), at(b, w, f), at(tp, w, h), at(-tp, w, h)]),          # side +s
        ("body", [at(b, -w, f), at(-b, -w, f), at(-tp, -w, h), at(tp, -w, h)]),      # side -s
    ]
    centre = at(0.0, 0.0, h / 2.0)
    out = []
    for material, quad in faces:
        normal = _normal(quad)
        mid = [sum(p[k] for p in quad) / 4.0 for k in range(3)]
        if sum((mid[k] - centre[k]) * normal[k] for k in range(3)) < 0:
            quad = list(reversed(quad))
            normal = tuple(-c for c in normal)
        out.append((material, quad, normal))
    return out


def _normal(quad):
    a, b, c = quad[0], quad[1], quad[2]
    e1 = [b[k] - a[k] for k in range(3)]
    e2 = [c[k] - a[k] for k in range(3)]
    n = (e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2],
         e1[0] * e2[1] - e1[1] * e2[0])
    length = math.sqrt(sum(c * c for c in n)) or 1.0
    return tuple(c / length for c in n)


def obj_text(faces):
    lines = ["# Procedurally generated by dev-env-utils/scripts/%s -- do not hand edit" % GENERATOR,
             "mtllib %s" % MTL_NAME, "o reflector"]
    verts, normals, groups = [], [], {}
    uv_quad = [(0.0, 0.0), (1.0, 0.0), (1.0, 1.0), (0.0, 1.0)]
    for material, quad, normal in faces:
        normals.append(normal)
        n_index = len(normals)
        idx = []
        for x, y, z in quad:
            verts.append((round(x, 6), round(y, 6), round(z, 6)))
            idx.append(len(verts))
        groups.setdefault(material, []).append((idx, n_index))
    for v in verts:
        lines.append("v %.6f %.6f %.6f" % v)
    for u, v in uv_quad:
        lines.append("vt %.6f %.6f" % (u, v))
    for n in normals:
        lines.append("vn %.6f %.6f %.6f" % n)
    for material in ("body", "front", "back"):
        lines.append("usemtl %s" % material)
        for idx, n_index in groups.get(material, []):
            lines.append("f " + " ".join("%d/%d/%d" % (v, t + 1, n_index)
                                         for t, v in enumerate(idx)))
    return "\n".join(lines) + "\n"


# --- textures -------------------------------------------------------------------------------------
def lens_texture(rgb):
    """A 16 x 16 lens: rows of cube-corner prisms, a bright facet and a darker one each."""
    image = Image.new("RGB", (16, 16))
    for y in range(16):
        for x in range(16):
            facet = ((x // 2) + (y // 2)) % 2
            edge = x in (0, 15) or y in (0, 15)
            k = 0.62 if edge else (1.0 if facet == 0 else 0.84)
            image.putpixel((x, y), tuple(int(c * k) for c in rgb))
    return image


def lens_emissive(rgb):
    """The lens's OptiFine ``_e`` companion: the prisms drawn full-bright, the rim left out.

    OptiFine draws a sprite's ``_e`` over it at full brightness (Core's ``emissive.properties``),
    so the lens catches the eye at night the way a reflector does in headlights while the body and
    the lens's dark rim stay lit by the world. Without OptiFine it is never referenced."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    lens = lens_texture(rgb)
    for y in range(1, 15):
        for x in range(1, 15):
            image.putpixel((x, y), lens.getpixel((x, y)) + (255,))
    return image


def body_texture(rgb):
    return paint.paint_texture(rgb, 3571)


def icon(bright, other, body):
    """A 32 x 32 item icon: the marker seen from the side on a strip of asphalt."""
    scale = 8
    size = 32 * scale
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    s = scale
    draw.rectangle([2 * s, 20 * s, 30 * s - 1, 26 * s - 1], fill=paint.ASPHALT + (255,))
    foot_l, foot_r, top_l, top_r, top_y, foot_y = 4 * s, 28 * s, 11 * s, 21 * s, 9 * s, 20 * s
    draw.polygon([(top_l, top_y), (top_r, top_y), (foot_r, foot_y), (foot_l, foot_y)],
                 fill=BODY_RGB[body] + (255,))
    draw.polygon([(foot_l, foot_y), (top_l, top_y), (top_l + 2 * s, top_y),
                  (foot_l + 2 * s, foot_y)], fill=LENS_RGB[bright] + (255,))
    draw.polygon([(foot_r, foot_y), (top_r, top_y), (top_r - 2 * s, top_y),
                  (foot_r - 2 * s, foot_y)], fill=LENS_RGB[other] + (255,))
    return image.resize((32, 32), Image.LANCZOS)


# --- the catalogue --------------------------------------------------------------------------------
def registry_name(colour, slope, facing):
    name = "road_reflector_%s_%s" % (colour, slope)
    return name + "_" + facing if facing else name


def facings_of(colour):
    return [None] if colour == "yellow_yellow" else [f for f, _ in FACINGS]


def generate():
    models, model_text, variants_of = {}, {}, {}
    for s_token, cells, cell_bits, fixed, _s_name in paint.SLOPES:
        variants = {}
        for meta in range(16):
            cell, drift, along_x = paint.from_meta(cells, cell_bits, fixed, meta)
            if s_token == "straight":
                drift = False
            text = obj_text(marker_faces(s_token, cells, cell, drift, along_x))
            key = hashlib.sha1(text.encode("utf-8")).hexdigest()
            if key not in models:
                name = "reflector_%s_%s_%s_c%d" % (
                    s_token.replace("_x", "").replace("_z", ""), "x" if along_x else "z",
                    "n" if drift else "p", cell)
                models[key] = name
                model_text[name] = text
            variants[str(meta)] = {"model": "csm:roadreflector/%s.obj" % models[key]}
        variants_of[s_token] = variants
    blocks = []
    for c_token, bright, other, body, c_name in COLOURS:
        for s_token, _cells, _bits, _fixed, s_name in paint.SLOPES:
            for facing in facings_of(c_token):
                front, back = (bright, other) if facing != "neg" else (other, bright)
                blocks.append((c_token, s_token, facing, front, back, body, c_name, s_name))
    return model_text, variants_of, blocks


def blockstate(front, back, body, variants):
    return {
        "forge_marker": 1,
        "defaults": {
            "custom": {"flip-v": True, "ambient": False},
            "textures": {"#front": "csm:blocks/roadreflector/lens_%s" % front,
                         "#back": "csm:blocks/roadreflector/lens_%s" % back,
                         "#body": "csm:blocks/roadreflector/body_%s" % body},
        },
        "variants": {"shape": variants},
    }


def display_name(c_name, s_name, facing):
    if facing is None:
        return "Road Reflector (%s, %s)" % (c_name, s_name)
    return "Road Reflector (%s, %s, Bright Face to %s Travel)" % (
        c_name, s_name, dict(FACINGS)[facing])


def main():
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="list drift, write nothing")
    parser.add_argument("--fragments", action="store_true", help="print tab and lang lines")
    args = parser.parse_args()
    paint._CHECK["on"] = args.check

    model_text, variants_of, blocks = generate()

    if args.fragments:
        print("// --- tab lines (CsmTabRoadMarkings) ---")
        for c, s, f, *_rest in blocks:
            if f != "neg":
                print('    initTabBlock(new BlockRoadReflector("%s"));' % registry_name(c, s, f))
        print("// --- hidden tab lines (CsmTabRoadsHidden) ---")
        for c, s, f, *_rest in blocks:
            if f == "neg":
                print('    initTabBlock(new BlockRoadReflector("%s"));' % registry_name(c, s, f))
        print("# --- lang lines ---")
        for c, s, f, _fr, _bk, _bd, c_name, s_name in blocks:
            print("tile.%s.name=%s" % (registry_name(c, s, f), display_name(c_name, s_name, f)))
        for locale, words in sorted(LOCALES.items()):
            print("# --- %s.lang ---" % locale)
            slope_words = paint.LOCALES[locale]["slope"]
            for c, s, f, *_rest in blocks:
                if f is None:
                    text = words["name"] % (words["colour"][c], slope_words[s])
                else:
                    text = words["facing"] % (words["colour"][c], slope_words[s], words["dir"][f])
                print("tile.%s.name=%s" % (registry_name(c, s, f), text))
        return 0

    _write(os.path.join(MODEL_DIR, MTL_NAME),
           "# Procedurally generated by dev-env-utils/scripts/%s -- do not hand edit\n"
           "# Each blockstate retextures #front, #back and #body.\n"
           "newmtl body\nmap_Kd csm:blocks/roadreflector/body_white\n"
           "newmtl front\nmap_Kd csm:blocks/roadreflector/lens_white\n"
           "newmtl back\nmap_Kd csm:blocks/roadreflector/lens_red\n" % GENERATOR)
    for name, text in sorted(model_text.items()):
        _write(os.path.join(MODEL_DIR, name + ".obj"), text)
    for colour, rgb in sorted(LENS_RGB.items()):
        _write(os.path.join(TEXTURE_DIR, "lens_%s.png" % colour), _png(lens_texture(rgb)))
        _write(os.path.join(TEXTURE_DIR, "lens_%s_e.png" % colour), _png(lens_emissive(rgb)))
    for colour, rgb in sorted(BODY_RGB.items()):
        _write(os.path.join(TEXTURE_DIR, "body_%s.png" % colour), _png(body_texture(rgb)))
    for c, s, f, front, back, body, _c_name, _s_name in blocks:
        rn = registry_name(c, s, f)
        _write(os.path.join(BLOCKSTATE_DIR, rn + ".json"),
               _json(blockstate(front, back, body, variants_of[s])))
        _write(os.path.join(ITEM_MODEL_DIR, rn + ".json"), _json(
            {"parent": "item/generated",
             "textures": {"layer0": "csm:items/roadreflector/%s" % rn}}))
        _write(os.path.join(ICON_DIR, rn + ".png"), _png(icon(front, back, body)))

    keep = set(n + ".obj" for n in model_text) | {MTL_NAME}
    for existing in sorted(os.listdir(MODEL_DIR)) if os.path.isdir(MODEL_DIR) else []:
        if existing not in keep:
            path = os.path.join(MODEL_DIR, existing)
            if paint._CHECK["on"]:
                paint._DRIFT.append(path)
            else:
                os.remove(path)

    if paint._CHECK["on"]:
        for path in paint._DRIFT:
            print("drift: " + os.path.relpath(path))
        print("%d file(s) drift from %s" % (len(paint._DRIFT), GENERATOR))
        return 1 if paint._DRIFT else 0
    print("%d blocks, %d models" % (len(blocks), len(model_text)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
