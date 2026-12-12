#!/usr/bin/env python3
"""
gen_road_paint.py -- road paint: straight and slanted lane lines, centre lines, stop bars and
crosswalk bars, in white, yellow and red.

One block per colour x stroke x slope, ``road_paint_<colour>_<width>_<slope>``, whose metadata is
the cell of the line and its direction. The layout is ``RoadPaintShape``'s (a contract with world
generators, see that class); this script and ``BlockRoadPaint`` must agree on it, and
``RoadPaintShapeTest`` pins the values.

The symbols -- a shared lane marking and a bike lane symbol, each on one block or over two --
are ``road_paint_white_<symbol>`` (``BlockRoadPaintSymbol``): original artwork drawn here from
circles, strokes and polygons into a white cutout texture on one flat face, turned by the
blockstate to face the direction of travel.

THE GEOMETRY
------------
Every model is a flat, upward-facing polygon at y = 0, drawn down onto the road by the block's
render offset. A slant of 1:N is laid in units of N cells; across a unit the line's centre crosses
one column of the grid, from one side to the other, and the next unit carries on one column over.
The stroke is the band of TRUE width w about that centre line (measured square to the line, so a
slant reads as wide as a straight), and the model of a cell is that band clipped to the cell's ROW
only. Clipping to the row and not to the column is what makes the joints seamless: the band
crosses a column boundary at a unit's ends, and the row clip hands each part of it to exactly one
cell, so neighbouring cells meet edge to edge with no notch and no overlap. The price is that a
cell's paint may reach a little way into the column beside it, which is where the line really is.

A straight line is centred in its cell, which is where a 1:2, 1:4 or 1:8 slant crosses the middle
of its column, at the start of cell N/2: a straight joins those with no jog.

Coordinates are written in 0..1 block space with x and z in [-1, 2] (the row's own cell plus a
column each side), so UVs map the same range onto 0..1 -- Forge's OBJ loader refuses a model with
any UV outside it.

Usage:
    py -3 gen_road_paint.py               # writes into the repo tree
    py -3 gen_road_paint.py --check       # lists drift, writes nothing; exit 1 on drift
    py -3 gen_road_paint.py --fragments   # prints the tab and lang lines

Requires Pillow.
"""
import argparse
import hashlib
import io
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402
import road_paint_stencils as stencils  # noqa: E402

GENERATOR = os.path.basename(__file__)
OWNER = "roads"
MODEL_DIR = layout.asset_dir_for_write(OWNER, "models/block/roadpaint")
ITEM_MODEL_DIR = layout.asset_dir_for_write(OWNER, "models/item")
BLOCKSTATE_DIR = layout.asset_dir_for_write(OWNER, "blockstates")
TEXTURE_DIR = layout.asset_dir_for_write(OWNER, "textures/blocks/roadpaint")
ICON_DIR = layout.asset_dir_for_write(OWNER, "textures/items/roadpaint")

MTL_NAME = "road_paint.mtl"
MATERIAL = "paint"

PX = 1.0 / 16.0

#: How far each edge's skirt reaches down: the lift of the highest layer of a stack (two layers
#: of RoadSurfaceHeight.MARKING_LIFT), so an upper layer's edge always meets the paint below it.
SKIRT = 0.02

# --- the strokes, in blocks (a block is a metre; a sixteenth is 6 cm) ---------------------------------
#: (token, [(offset from the centre line, width), ...], display name)
WIDTHS = [
    ("thin", [(0.0, 2.0 * PX)], "Thin Line"),
    # 4/16: measured in game against the straight thick lines of the road mods the paint sits
    # beside, so a CSM slant continues one with no change of width.
    ("thick", [(0.0, 4.0 * PX)], "Thick Line"),
    # Two thin lines with a gap of their own width: about 0.35 m over all, a real double line.
    ("double", [(-(2.0 * PX + 1.75 * PX) / 2.0, 1.75 * PX),
                ((2.0 * PX + 1.75 * PX) / 2.0, 1.75 * PX)], "Double Line"),
    ("bar", [(0.0, 8.0 * PX)], "Wide Bar"),
]

#: (token, cells, cell bits, fixed along-x or None, display name). RoadPaintSlope's order.
SLOPES = [
    ("straight", 1, 0, None, "Straight"),
    ("1x1", 1, 0, None, "1:1 Slant"),
    ("1x2", 2, 1, None, "1:2 Slant"),
    ("1x3", 3, 2, None, "1:3 Slant"),
    ("1x4", 4, 2, None, "1:4 Slant"),
    ("1x8_x", 8, 3, True, "1:8 Slant, Along X"),
    ("1x8_z", 8, 3, False, "1:8 Slant, Along Z"),
]

#: (token, RGB, display name). RoadPaintColour's order.
COLOURS = [
    ("white", (244, 244, 238), "White"),
    ("yellow", (238, 186, 40), "Yellow"),
    ("red", (196, 44, 40), "Red"),
]

#: The other languages' names, built from one vocabulary so all 84 read alike (a machine
#: translation of each name on its own drifts from one to the next). The colour is its own item
#: in the list, so no adjective has to agree with the stroke.
LOCALES = {
    "de_de": {
        "tab": "CSM: Fahrbahnmarkierungen",
        "stencil": "Fahrbahnmarkierung (%s)",
        "slant": "%s, Schräg 1:%d %s",
        "side": {"l": "Links", "r": "Rechts"},
        "name": "Fahrbahnmarkierung (%s, %s, %s)",
        "colour": {"white": "Weiß", "yellow": "Gelb", "red": "Rot"},
        "width": {"thin": "Dünne Linie", "thick": "Dicke Linie", "double": "Doppellinie",
                  "bar": "Breiter Balken"},
        "slope": {"straight": "Gerade", "1x1": "Schräg 1:1", "1x2": "Schräg 1:2",
                  "1x3": "Schräg 1:3", "1x4": "Schräg 1:4", "1x8_x": "Schräg 1:8 Entlang X",
                  "1x8_z": "Schräg 1:8 Entlang Z"},
        "symbols": {"sharrow": "Fahrbahnmarkierung (Gemeinsame Fahrspur)",
                    "sharrow_long": "Fahrbahnmarkierung (Gemeinsame Fahrspur, Zwei Blöcke)",
                    "bike_lane": "Fahrbahnmarkierung (Radfahrstreifen-Symbol)",
                    "bike_lane_long": "Fahrbahnmarkierung (Radfahrstreifen-Symbol, Zwei Blöcke)"},
    },
    "es_es": {
        "tab": "CSM: Marcas Viales",
        "stencil": "Pintura Vial (%s)",
        "slant": "%s, Diagonal 1:%d %s",
        "side": {"l": "Izquierda", "r": "Derecha"},
        "name": "Pintura Vial (%s, %s, %s)",
        "colour": {"white": "Blanco", "yellow": "Amarillo", "red": "Rojo"},
        "width": {"thin": "Línea Fina", "thick": "Línea Gruesa", "double": "Línea Doble",
                  "bar": "Barra Ancha"},
        "slope": {"straight": "Recta", "1x1": "Diagonal 1:1", "1x2": "Diagonal 1:2",
                  "1x3": "Diagonal 1:3", "1x4": "Diagonal 1:4",
                  "1x8_x": "Diagonal 1:8 a lo Largo de X", "1x8_z": "Diagonal 1:8 a lo Largo de Z"},
        "symbols": {"sharrow": "Pintura Vial (Carril Compartido)",
                    "sharrow_long": "Pintura Vial (Carril Compartido, Dos Bloques)",
                    "bike_lane": "Pintura Vial (Símbolo de Carril Bici)",
                    "bike_lane_long": "Pintura Vial (Símbolo de Carril Bici, Dos Bloques)"},
    },
    "sv_se": {
        "tab": "CSM: Vägmarkeringar",
        "stencil": "Vägmarkering (%s)",
        "slant": "%s, Lutning 1:%d %s",
        "side": {"l": "Vänster", "r": "Höger"},
        "name": "Vägmarkering (%s, %s, %s)",
        "colour": {"white": "Vit", "yellow": "Gul", "red": "Röd"},
        "width": {"thin": "Tunn Linje", "thick": "Tjock Linje", "double": "Dubbellinje",
                  "bar": "Bred Balk"},
        "slope": {"straight": "Rak", "1x1": "Lutning 1:1", "1x2": "Lutning 1:2",
                  "1x3": "Lutning 1:3", "1x4": "Lutning 1:4", "1x8_x": "Lutning 1:8 Längs X",
                  "1x8_z": "Lutning 1:8 Längs Z"},
        "symbols": {"sharrow": "Vägmarkering (Delat Körfält)",
                    "sharrow_long": "Vägmarkering (Delat Körfält, Två Block)",
                    "bike_lane": "Vägmarkering (Cykelfältssymbol)",
                    "bike_lane_long": "Vägmarkering (Cykelfältssymbol, Två Block)"},
    },
}

ASPHALT = (58, 58, 60)

_CHECK = {"on": False}
_DRIFT = []


# --- output --------------------------------------------------------------------------------------
def _write(path, data):
    old = None
    if os.path.exists(path):
        with open(path, "rb") as handle:
            old = handle.read()
    if isinstance(data, str):
        eol = "\r\n" if old is not None and b"\r\n" in old else "\n"
        data = data.replace("\n", eol).encode("utf-8")
    if _CHECK["on"]:
        if old is None or (old.replace(b"\r\n", b"\n") != data.replace(b"\r\n", b"\n")):
            _DRIFT.append(path)
        return
    if data != old:
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as handle:
            handle.write(data)


def _png(image):
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    return buffer.getvalue()


def _json(value, indent=2):
    import json
    return json.dumps(value, indent=indent) + "\n"


# --- metadata, as RoadPaintShape lays it out --------------------------------------------------
def meta_count(cell_bits, fixed):
    return 1 << (cell_bits + (1 if fixed is not None else 2))


def from_meta(cells, cell_bits, fixed, meta):
    cell = min(cells - 1, meta & ((1 << cell_bits) - 1))
    drift_negative = (meta >> cell_bits) & 1 == 1
    along_x = fixed if fixed is not None else (meta >> (cell_bits + 1)) & 1 == 1
    return cell, drift_negative, along_x


# --- geometry -------------------------------------------------------------------------------------
def clip(poly, a, b, c):
    """Keeps the part of a convex polygon where a*x + b*y + c >= 0 (Sutherland-Hodgman)."""
    out = []
    n = len(poly)
    for i in range(n):
        p, q = poly[i], poly[(i + 1) % n]
        fp = a * p[0] + b * p[1] + c
        fq = a * q[0] + b * q[1] + c
        if fp >= 0:
            out.append(p)
        if (fp >= 0) != (fq >= 0):
            t = fp / (fp - fq)
            out.append((p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])))
    return out


def area(poly):
    s = 0.0
    for i in range(len(poly)):
        p, q = poly[i], poly[(i + 1) % len(poly)]
        s += p[0] * q[1] - q[0] * p[1]
    return abs(s) / 2.0


def cell_polygons(strokes, slope_token, cells, cell, drift_negative):
    """The paint of one cell as polygons in the unit frame (lateral, along), along in [cell,
    cell+1]."""
    if slope_token == "straight":
        lat0, dlat = 0.5, 0.0
    else:
        lat0 = 1.0 if drift_negative else 0.0
        dlat = (-1.0 if drift_negative else 1.0) / cells
    length = math.hypot(dlat, 1.0)
    # Unit normal to the centre line (lat0 + dlat * u, u).
    nx, ny = 1.0 / length, -dlat / length
    polys = []
    for offset, width in strokes:
        rect = [(-1.0, float(cell)), (2.0, float(cell)), (2.0, cell + 1.0), (-1.0, cell + 1.0)]
        # signed distance d(p) = nx * (lat - lat0) + ny * along; keep offset-w/2 <= d <= offset+w/2
        c0 = -nx * lat0
        poly = clip(rect, nx, ny, c0 - (offset - width / 2.0))
        poly = clip(poly, -nx, -ny, -c0 + (offset + width / 2.0))
        if len(poly) >= 3 and area(poly) > 1e-9:
            polys.append([(lat, along - cell) for lat, along in poly])
    return polys


def to_block(polys, along_x):
    """Unit-frame (lateral, along-within-cell) polygons to block (x, z)."""
    out = []
    for poly in polys:
        out.append([(along, lat) if along_x else (lat, along) for lat, along in poly])
    return out


def obj_text(polys):
    lines = ["# Procedurally generated by dev-env-utils/scripts/%s -- do not hand edit" % GENERATOR,
             "mtllib %s" % MTL_NAME, "o paint"]
    verts, uvs = [], []
    normals = [(0.0, 1.0, 0.0)]
    faces = []
    for poly in sorted(polys, key=lambda p: min((round(x, 6), round(z, 6)) for x, z in p)):
        # Wind counter-clockwise seen from above (+y), so the face points up.
        pts = list(poly)
        s = sum(pts[i][0] * pts[(i + 1) % len(pts)][1] - pts[(i + 1) % len(pts)][0] * pts[i][1]
                for i in range(len(pts)))
        # In (x, z) with y up, a face is seen from above when it is clockwise in the x-z plane.
        if s > 0:
            pts.reverse()
        # Start each polygon at its least vertex, so the same shape reached by a different route
        # writes the same text and shares one model.
        pts = [(round(x, 6), round(z, 6)) for x, z in pts]
        start = pts.index(min(pts))
        pts = pts[start:] + pts[:start]
        idx = []
        for x, z in pts:
            verts.append((x, 0.0, z))
            uvs.append(((x + 1.0) / 3.0, 1.0 - (z + 1.0) / 3.0))
            idx.append(len(verts))
        for i in range(1, len(idx) - 1):
            faces.append(((idx[0], idx[i], idx[i + 1]), 1))
        # The skirt: a short outward face down every edge, into the road. A layer of paint drawn
        # over another is lifted above it, and from a low angle the road showed through the step
        # at the upper layer's edge as a dark seam; the skirt closes it. On the first layer it is
        # below the road surface and never seen.
        cx = sum(p[0] for p in pts) / len(pts)
        cz = sum(p[1] for p in pts) / len(pts)
        for i in range(len(pts)):
            (ax, az), (bx, bz) = pts[i], pts[(i + 1) % len(pts)]
            if abs(ax - bx) < 1e-9 and abs(az - bz) < 1e-9:
                continue
            nx, nz = bz - az, -(bx - ax)
            if nx * ((ax + bx) / 2.0 - cx) + nz * ((az + bz) / 2.0 - cz) < 0:
                nx, nz = -nx, -nz
            length = math.hypot(nx, nz)
            normal = (nx / length, 0.0, nz / length)
            normals.append(normal)
            n_index = len(normals)
            quad = [(ax, 0.0, az), (bx, 0.0, bz), (bx, -SKIRT, bz), (ax, -SKIRT, az)]
            # Wound so its geometric normal agrees with the outward one.
            e1 = [quad[1][k] - quad[0][k] for k in range(3)]
            e2 = [quad[2][k] - quad[0][k] for k in range(3)]
            g = (e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2],
                 e1[0] * e2[1] - e1[1] * e2[0])
            if g[0] * normal[0] + g[2] * normal[2] < 0:
                quad.reverse()
            q = []
            for x, y, z in quad:
                verts.append((x, y, z))
                uvs.append(((x + 1.0) / 3.0, 1.0 - (z + 1.0) / 3.0))
                q.append(len(verts))
            faces.append(((q[0], q[1], q[2]), n_index))
            faces.append(((q[0], q[2], q[3]), n_index))
    for v in verts:
        lines.append("v %.6f %.6f %.6f" % v)
    for t in uvs:
        if not (0.0 <= t[0] <= 1.0 and 0.0 <= t[1] <= 1.0):
            raise AssertionError("UV out of range: %r" % (t,))
        lines.append("vt %.6f %.6f" % t)
    for n in normals:
        lines.append("vn %.6f %.6f %.6f" % n)
    lines.append("usemtl %s" % MATERIAL)
    for f, n in faces:
        lines.append("f " + " ".join("%d/%d/%d" % (i, i, n) for i in f))
    return "\n".join(lines) + "\n"


# --- textures -------------------------------------------------------------------------------------
def paint_texture(rgb, seed):
    """A 16 x 16 paint swatch: the colour with a faint, fixed grain, so a long line is not one flat
    tone."""
    image = Image.new("RGB", (16, 16))
    state = seed
    for y in range(16):
        for x in range(16):
            state = (state * 1103515245 + 12345) & 0x7FFFFFFF
            d = ((state >> 16) % 9) - 4
            image.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in rgb))
    return image


def icon(rgb, strokes, slope_token, cells):
    """A 32 x 32 item icon: a square of asphalt with the line across it at its slope."""
    scale = 8
    size = 32 * scale
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    inset = 2 * scale
    draw.rectangle([inset, inset, size - inset - 1, size - inset - 1], fill=ASPHALT + (255,))
    # The icon shows a 2 x 2 block patch; one block is (size - 2*inset) / 2 pixels.
    block = (size - 2 * inset) / 2.0
    if slope_token == "straight":
        dlat = 0.0
    else:
        dlat = 1.0 / cells
    length = math.hypot(dlat, 1.0)
    dx, dy = dlat / length, -1.0 / length   # up the icon, drifting right
    nx, ny = -dy, dx
    cx = cy = size / 2.0
    reach = size
    canvas = Image.new("L", (size, size), 0)
    cd = ImageDraw.Draw(canvas)
    for offset, width in strokes:
        hw = width * block / 2.0
        ox, oy = cx + nx * offset * block, cy + ny * offset * block
        pts = [(ox - dx * reach + nx * hw, oy - dy * reach + ny * hw),
               (ox + dx * reach + nx * hw, oy + dy * reach + ny * hw),
               (ox + dx * reach - nx * hw, oy + dy * reach - ny * hw),
               (ox - dx * reach - nx * hw, oy - dy * reach - ny * hw)]
        cd.polygon(pts, fill=255)
    asphalt_mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(asphalt_mask).rectangle([inset, inset, size - inset - 1, size - inset - 1],
                                           fill=255)
    from PIL import ImageChops
    canvas = ImageChops.multiply(canvas, asphalt_mask)
    image.paste(Image.new("RGBA", (size, size), rgb + (255,)), (0, 0), canvas)
    return image.resize((32, 32), Image.LANCZOS)


# --- symbols ----------------------------------------------------------------------------------------
#: (token, blocks long, English name). RoadPaintSymbol's order.
SYMBOLS = [
    ("sharrow", 1, "Shared Lane Marking"),
    ("sharrow_long", 2, "Shared Lane Marking, Two Blocks"),
    ("bike_lane", 1, "Bike Lane Symbol"),
    ("bike_lane_long", 2, "Bike Lane Symbol, Two Blocks"),
]
SYMBOL_DIR = "symbols"
STENCIL_DIR = "stencils"
EV_TEXTURE_DIR = layout.asset_dir_for_write(OWNER, "textures/blocks/streetscape/ev_charging")
JAVA_STENCIL = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(
    __file__)))), "modules", "roads", "src", "main", "java", "com", "micatechnologies",
    "minecraft", "csm", "roadpaint", "RoadPaintStencil.java")
#: The slant stencils' cells, for world generators (ROAD_PAINT_SYSTEM.md, "Slanted stencils").
SLANT_TABLE = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(
    __file__)))), "assets", "docs", "road_paint_slant_stencils.json")


def _painted(mask, seed=104729):
    """White paint, with the swatch's grain, wherever ``mask`` is set; clear elsewhere."""
    paint = paint_texture(COLOURS[0][1], seed)
    image = Image.new("RGBA", mask.size, (0, 0, 0, 0))
    for y in range(mask.size[1]):
        for x in range(mask.size[0]):
            if mask.getpixel((x, y)):
                image.putpixel((x, y), paint.getpixel((x % 16, y % 16)) + (255,))
    return image


def _painted_colour(mask, colour):
    rgb = dict((c[0], c[1]) for c in COLOURS)[colour]
    paint = paint_texture(rgb, 104729)
    image = Image.new("RGBA", mask.size, (0, 0, 0, 0))
    for y in range(mask.size[1]):
        for x in range(mask.size[0]):
            if mask.getpixel((x, y)):
                image.putpixel((x, y), paint.getpixel((x % 16, y % 16)) + (255,))
    return image


def symbol_textures(token, blocks):
    """The block textures of a symbol, rear first: white paint with a hard edge, for cutout."""
    stencil = stencils.legacy_symbols()[token]
    return [_painted(m) for m in stencils.cell_masks(stencil, stencil.px)]


def footprint_icon(stencil):
    """A 32 x 32 item icon: a square of asphalt with the marking on it, front up."""
    scale = 8
    size = 32 * scale
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    inset = 2 * scale
    ImageDraw.Draw(image).rectangle([inset, inset, size - inset - 1, size - inset - 1],
                                    fill=ASPHALT + (255,))
    inner = size - 2 * inset
    mask, _scale = stencils.footprint_mask(stencil, max(8, inner // max(stencil.width,
                                                                         stencil.length)))
    # The marking alone, cropped to its paint, filling the square.
    box = mask.getbbox() or (0, 0, mask.size[0], mask.size[1])
    mask = mask.crop(box)
    k = 0.9 * inner / max(mask.size)
    mask = mask.resize((max(1, int(mask.size[0] * k)), max(1, int(mask.size[1] * k))),
                       Image.LANCZOS)
    if stencil.bold or max(mask.size) < inner * 0.5:
        mask = mask.filter(ImageFilter.MaxFilter(3))
    rgb = dict((c[0], c[1]) for c in COLOURS)[stencil.colour]
    image.paste(Image.new("RGBA", mask.size, rgb + (255,)),
                (inset + (inner - mask.size[0]) // 2, inset + (inner - mask.size[1]) // 2), mask)
    return image.resize((32, 32), Image.LANCZOS)


def symbol_icon(token, blocks):
    """A 32 x 32 item icon: a strip of asphalt with the symbol on it, front up."""
    return footprint_icon(stencils.legacy_symbols()[token])


def symbol_model_names(token, blocks):
    return [token] if blocks == 1 else [token + "_rear", token + "_front"]


def symbol_model(name):
    texture = "csm:blocks/roadpaint/%s/%s" % (SYMBOL_DIR, name)
    return {
        "ambientocclusion": False,
        "textures": {"particle": texture, "symbol": texture},
        "elements": [{
            "from": [0, 0, 0], "to": [16, 0, 16],
            "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#symbol"}},
        }],
    }


#: Direction of travel by EnumFacing horizontal index, and the model's turn to face it (the
#: drawing's front is north).
_TRAVEL_Y = {0: 180, 1: 270, 2: 0, 3: 90}


def symbol_blockstate(token, blocks):
    names = symbol_model_names(token, blocks)
    variants = {}
    for meta in range(8):
        name = names[0] if blocks == 1 else names[(meta >> 2) & 1]
        variant = {"model": "csm:roadpaint/%s/%s" % (SYMBOL_DIR, name)}
        if _TRAVEL_Y[meta & 3]:
            variant["y"] = _TRAVEL_Y[meta & 3]
        variants[str(meta)] = variant
    return {"forge_marker": 1, "variants": {"shape": variants}}


def symbol_registry_name(token):
    return "road_paint_white_%s" % token


# --- stencils ----------------------------------------------------------------------------------------
def stencil_registry_name(stencil, part=0):
    base = "road_paint_%s_%s" % (stencil.colour, stencil.token)
    return base if part == 0 else "%s_part%d" % (base, part)


def stencil_cell_name(stencil, cell):
    return "%s_c%d" % (stencil.key, cell)


def stencil_model(texture_name):
    if texture_name is None:
        # An empty cell of the footprint: nothing to draw, but a block all the same.
        return {"ambientocclusion": False,
                "textures": {"particle": "csm:blocks/roadpaint/paint_white"}, "elements": []}
    return symbol_model_at(STENCIL_DIR, texture_name)


def symbol_model_at(folder, name):
    texture = "csm:blocks/roadpaint/%s/%s" % (folder, name)
    return {
        "ambientocclusion": False,
        "textures": {"particle": texture, "symbol": texture},
        "elements": [{
            "from": [0, 0, 0], "to": [16, 0, 16],
            "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#symbol"}},
        }],
    }


def stencil_blockstate(stencil, part, model_of_cell):
    """``model_of_cell`` maps a cell to its model name. Metadata: bits 0-1 the direction of
    travel, bits 2-3 the cell among this block's four (BlockRoadPaintStencil)."""
    variants = {}
    for meta in range(16):
        cell = part * 4 + (meta >> 2)
        if cell >= stencil.cells:
            cell = part * 4
        variant = {"model": "csm:roadpaint/%s/%s" % (STENCIL_DIR, model_of_cell[cell])}
        if _TRAVEL_Y[meta & 3]:
            variant["y"] = _TRAVEL_Y[meta & 3]
        variants[str(meta)] = variant
    return {"forge_marker": 1, "variants": {"shape": variants}}


def java_constant(token):
    return token.upper()


def stencil_java(catalogue, slants=()):
    lines = [
        "package com.micatechnologies.minecraft.csm.roadpaint;",
        "",
        "/**",
        " * The stencilled road markings and their footprints, W blocks across the lane by L along",
        " * it, then their slants: the same markings turned to the paint slopes, each with the cells",
        " * it crosses. Generated by {@code dev-env-utils/scripts/%s} from its catalogue" % GENERATOR,
        " * ({@code road_paint_stencils.py}), which draws them: change it there, not here.",
        " *",
        " * @version 1.0",
        " * @since 2026.12",
        " */",
        "public enum RoadPaintStencil {",
    ]
    every = list(catalogue) + list(slants)
    for i, s in enumerate(every):
        end = "," if i < len(every) - 1 else ";"
        lines.append("  /** %s. */" % s.name)
        if getattr(s, "base", None) is None:
            lines.append('  %s("%s", "%s", %d, %d)%s' % (java_constant(s.key), s.token, s.colour,
                                                        s.width, s.length, end))
        else:
            flat = ", ".join("%d, %d" % rc for rc in s.offsets)
            lines.append('  %s("%s", "%s", %d, %d, "%s", %d, %s,' % (
                java_constant(s.key), s.token, s.colour, s.width, s.length, s.base.token, s.n,
                "true" if s.veer == "r" else "false"))
            lines.append("      new int[]{%s})%s" % (flat, end))
    lines += [
        "",
        "  private final String token;",
        "  private final String colour;",
        "  private final int width;",
        "  private final int length;",
        "  /** A slant's straight stencil's token; null for a straight one. */",
        "  private final String baseToken;",
        "  /** A slant's run N of 1:N; 0 for a straight one. */",
        "  private final int run;",
        "  /** Whether a slant leans to the road user's right. */",
        "  private final boolean veerRight;",
        "  /** A slant's cells, (rows ahead, blocks to the right) of the block clicked; null for a",
        "   * straight one, whose cells fill its W x L footprint. */",
        "  private final int[] offsets;",
        "",
        "  RoadPaintStencil(String token, String colour, int width, int length) {",
        "    this(token, colour, width, length, null, 0, false, null);",
        "  }",
        "",
        "  RoadPaintStencil(String token, String colour, int width, int length, String baseToken,",
        "      int run, boolean veerRight, int[] offsets) {",
        "    this.token = token;",
        "    this.colour = colour;",
        "    this.width = width;",
        "    this.length = length;",
        "    this.baseToken = baseToken;",
        "    this.run = run;",
        "    this.veerRight = veerRight;",
        "    this.offsets = offsets;",
        "  }",
        "",
        "  /** @return whether this is a slant of a straight stencil, laid at a paint slope */",
        "  public boolean isSlant() {",
        "    return offsets != null;",
        "  }",
        "",
        "  /** @return a slant's straight stencil; this one if it is straight */",
        "  public RoadPaintStencil getBase() {",
        "    if (baseToken == null) {",
        "      return this;",
        "    }",
        "    for (RoadPaintStencil s : values()) {",
        "      if (!s.isSlant() && s.token.equals(baseToken) && s.colour.equals(colour)) {",
        "        return s;",
        "      }",
        "    }",
        "    return this;",
        "  }",
        "",
        "  /** @return a slant's run N of 1:N, 0 for a straight stencil */",
        "  public int getRun() {",
        "    return run;",
        "  }",
        "",
        "  /** @return whether a slant leans to the road user's right (false: left, or straight) */",
        "  public boolean isVeerRight() {",
        "    return veerRight;",
        "  }",
        "",
        "  /**",
        "   * Gets the slant of this straight stencil at a paint slope.",
        "   *",
        "   * @param run       N of the 1:N slope",
        "   * @param veerRight whether it leans to the road user's right",
        "   *",
        "   * @return the slant, or null if this stencil has none at that slope",
        "   */",
        "  public RoadPaintStencil getSlant(int run, boolean veerRight) {",
        "    for (RoadPaintStencil s : values()) {",
        "      if (s.isSlant() && s.run == run && s.veerRight == veerRight",
        "          && s.baseToken.equals(token) && s.colour.equals(colour)) {",
        "        return s;",
        "      }",
        "    }",
        "    return null;",
        "  }",
        "",
        "  /** @return whether this straight stencil has slants */",
        "  public boolean hasSlants() {",
        "    return !isSlant() && getSlant(1, true) != null;",
        "  }",
        "",
        "  /**",
        "   * Gets how many rows ahead of the block clicked a cell lies.",
        "   *",
        "   * @param cell the cell",
        "   *",
        "   * @return rows ahead, negative behind",
        "   */",
        "  public int getCellRow(int cell) {",
        "    return offsets != null ? offsets[2 * cell] : cell / width;",
        "  }",
        "",
        "  /**",
        "   * Gets how many blocks to the road user's right of the block clicked a cell lies.",
        "   *",
        "   * @param cell the cell",
        "   *",
        "   * @return blocks to the right, negative to the left",
        "   */",
        "  public int getCellAcross(int cell) {",
        "    return offsets != null ? offsets[2 * cell + 1] : cell % width - width / 2;",
        "  }",
        "",
        "  /** @return the cell that is the block clicked: the middle of the rear row */",
        "  public int getOriginCell() {",
        "    for (int cell = 0; offsets != null && cell < getCells(); cell++) {",
        "      if (offsets[2 * cell] == 0 && offsets[2 * cell + 1] == 0) {",
        "        return cell;",
        "      }",
        "    }",
        "    return width / 2;",
        "  }",
        "",
        "  /** @return the token that names the marking in its registry names */",
        "  public String getToken() {",
        "    return token;",
        "  }",
        "",
        "  /** @return the paint colour's token */",
        "  public String getColour() {",
        "    return colour;",
        "  }",
        "",
        "  /** @return how many blocks across the lane the (straight) footprint is (odd) */",
        "  public int getWidth() {",
        "    return width;",
        "  }",
        "",
        "  /** @return how many blocks along the lane the (straight) footprint is */",
        "  public int getLength() {",
        "    return length;",
        "  }",
        "",
        "  /** @return how many blocks the footprint covers */",
        "  public int getCells() {",
        "    return offsets != null ? offsets.length / 2 : width * length;",
        "  }",
        "",
        "  /** @return how many block ids hold it, four cells each */",
        "  public int getParts() {",
        "    return (getCells() + BlockRoadPaintStencil.CELLS_PER_PART - 1)",
        "        / BlockRoadPaintStencil.CELLS_PER_PART;",
        "  }",
        "}",
    ]
    return "\n".join(lines) + "\n"


def slant_table(slants):
    """The slants' contract for world generators, one line a slant: the item that lays it, the
    slope, the lean and its cells as [rows ahead, blocks to the right] of the block clicked, in
    cell order (cell c is in block ``_part<c // 4>``, metadata ``travel | (c % 4) << 2``)."""
    import json
    lines = ["{", '  "_about": "CSM slanted road paint stencils, generated by dev-env-utils/'
             'scripts/%s: see assets/docs/ROAD_PAINT_SYSTEM.md, Slanted stencils",' % GENERATOR]
    for i, s in enumerate(slants):
        entry = {"item": stencil_registry_name(s.base), "run": s.n,
                 "lean": "right" if s.veer == "r" else "left", "parts": s.parts,
                 "cells": [list(rc) for rc in s.offsets]}
        lines.append('  "%s": %s%s' % (stencil_registry_name(s), json.dumps(entry),
                                        "," if i < len(slants) - 1 else ""))
    lines.append("}")
    return "\n".join(lines) + "\n"


def write_stencils(catalogue, slants=()):
    """Writes every stencil's textures, models, blockstates, item models and icons, and its
    slants' (which drop and show their straight stencil's item); returns the model and texture
    file names written (for clearing out stale ones)."""
    models, textures = set(), set()
    for s in list(catalogue) + list(slants):
        slant = getattr(s, "base", None) is not None
        model_of_cell = {}
        empty = "%s_empty" % s.key
        masks = s.cell_masks() if slant else stencils.cell_masks(s, s.px)
        for cell, mask in enumerate(masks):
            if mask.getbbox() is None:
                model_of_cell[cell] = empty
                continue
            name = stencil_cell_name(s, cell)
            model_of_cell[cell] = name
            _write(os.path.join(TEXTURE_DIR, STENCIL_DIR, name + ".png"),
                   _png(_painted_colour(mask, s.colour)))
            textures.add(name + ".png")
            _write(os.path.join(MODEL_DIR, STENCIL_DIR, name + ".json"),
                   _json(stencil_model(name)))
            models.add(name + ".json")
        if empty in model_of_cell.values():
            _write(os.path.join(MODEL_DIR, STENCIL_DIR, empty + ".json"),
                   _json(stencil_model(None)))
            models.add(empty + ".json")
        icon_name = stencil_registry_name(s.base if slant else s)
        if not slant:
            _write(os.path.join(ICON_DIR, icon_name + ".png"), _png(footprint_icon(s)))
        for part in range(s.parts):
            rn = stencil_registry_name(s, part)
            _write(os.path.join(BLOCKSTATE_DIR, rn + ".json"),
                   _json(stencil_blockstate(s, part, model_of_cell)))
            _write(os.path.join(ITEM_MODEL_DIR, rn + ".json"), _json(
                {"parent": "item/generated",
                 "textures": {"layer0": "csm:items/roadpaint/%s" % icon_name}}))
    _write(JAVA_STENCIL, stencil_java(catalogue, slants))
    _write(SLANT_TABLE, slant_table(slants))
    return models, textures


def _clear_stale(folder, keep):
    for existing in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
        if existing not in keep:
            path = os.path.join(folder, existing)
            if _CHECK["on"]:
                _DRIFT.append(path)
            else:
                os.remove(path)


# --- the catalogue --------------------------------------------------------------------------------
def registry_name(colour, width, slope):
    return "road_paint_%s_%s_%s" % (colour, width, slope)


def display_name(colour_name, width_name, slope_name):
    return "Road Paint (%s %s, %s)" % (colour_name, width_name, slope_name)


def generate():
    models = {}          # geometry hash -> model name
    model_text = {}      # model name -> obj text
    blocks = []
    for w_token, strokes, w_name in WIDTHS:
        for s_token, cells, cell_bits, fixed, s_name in SLOPES:
            variants = {}
            for meta in range(16):
                cell, drift, along_x = from_meta(cells, cell_bits, fixed, meta)
                if s_token == "straight":
                    drift = False
                polys = to_block(cell_polygons(strokes, s_token, cells, cell, drift), along_x)
                text = obj_text(polys)
                key = hashlib.sha1(text.encode("utf-8")).hexdigest()
                if key not in models:
                    name = "%s_%s_%s_%s_c%d" % (w_token, s_token.replace("_x", "").replace(
                        "_z", ""), "x" if along_x else "z", "n" if drift else "p", cell)
                    models[key] = name
                    model_text[name] = text
                variants[str(meta)] = {"model": "csm:roadpaint/%s.obj" % models[key]}
            for c_token, rgb, c_name in COLOURS:
                blocks.append((c_token, w_token, s_token, variants, strokes, cells, rgb,
                               display_name(c_name, w_name, s_name)))
    return model_text, blocks


def blockstate(colour, variants):
    return {
        "forge_marker": 1,
        "defaults": {
            "custom": {"flip-v": True, "ambient": False},
            "textures": {"#%s" % MATERIAL: "csm:blocks/roadpaint/paint_%s" % colour},
        },
        "variants": {"shape": variants},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="list drift, write nothing")
    parser.add_argument("--fragments", action="store_true", help="print tab and lang lines")
    args = parser.parse_args()
    _CHECK["on"] = args.check

    model_text, blocks = generate()
    catalogue = stencils.catalogue(EV_TEXTURE_DIR)
    slants = stencils.slant_catalogue(catalogue)

    if args.fragments:
        # Creative order: by colour, then stroke, then slope.
        order = {t: i for i, t in enumerate([c[0] for c in COLOURS] + [w[0] for w in WIDTHS]
                                            + [s[0] for s in SLOPES])}
        blocks = sorted(blocks, key=lambda b: (order[b[0]], order[b[1]], order[b[2]]))
        print("// --- tab lines (CsmTabRoadMarkings) ---")
        for c, w, s, *_rest in blocks:
            print('    initTabBlock(new BlockRoadPaint("%s"));' % registry_name(c, w, s))
        for token, _b, _n in SYMBOLS:
            print('    initTabBlock(new BlockRoadPaintSymbol("%s"));' % symbol_registry_name(token))
        for s in catalogue:
            print('    initTabBlock(new BlockRoadPaintStencil("%s"));' % stencil_registry_name(s))
        print("// --- hidden tab lines (CsmTabRoadsHidden) ---")
        for s in catalogue:
            for part in range(1, s.parts):
                print('    initTabBlock(new BlockRoadPaintStencil("%s"));'
                      % stencil_registry_name(s, part))
        print("// --- slant lines (CsmTabRoadsHidden) ---")
        for s in slants:
            for part in range(s.parts):
                print('    initTabBlock(new BlockRoadPaintStencil("%s"));'
                      % stencil_registry_name(s, part))
        print("# --- lang lines ---")
        for c, w, s, _v, _st, _cells, _rgb, name in blocks:
            print("tile.%s.name=%s" % (registry_name(c, w, s), name))
        for token, _b, name in SYMBOLS:
            print("tile.%s.name=Road Paint (%s)" % (symbol_registry_name(token), name))
        for s in list(catalogue) + slants:
            for part in range(s.parts):
                print("tile.%s.name=Road Paint (%s)" % (stencil_registry_name(s, part), s.name))
        for locale, words in sorted(LOCALES.items()):
            print("# --- %s.lang ---" % locale)
            print("itemGroup.tabroadmarkings=%s" % words["tab"])
            for c, w, s, *_rest in blocks:
                print("tile.%s.name=%s" % (registry_name(c, w, s), words["name"] % (
                    words["colour"][c], words["width"][w], words["slope"][s])))
            for token, _b, _n in SYMBOLS:
                print("tile.%s.name=%s" % (symbol_registry_name(token), words["symbols"][token]))
            col = sorted(LOCALES).index(locale)
            for s in list(catalogue) + slants:
                if getattr(s, "base", None) is None:
                    name = stencils.NAMES_I18N[s.key][col]
                else:
                    name = words["slant"] % (stencils.NAMES_I18N[s.base.key][col], s.n,
                                             words["side"][s.veer])
                for part in range(s.parts):
                    print("tile.%s.name=%s" % (stencil_registry_name(s, part),
                                               words["stencil"] % name))
        return 0

    _write(os.path.join(MODEL_DIR, MTL_NAME),
           "# Procedurally generated by dev-env-utils/scripts/%s -- do not hand edit\n"
           "# One material; each colour's blockstate retextures #%s.\n"
           "newmtl %s\nmap_Kd csm:blocks/roadpaint/paint_white\n" % (GENERATOR, MATERIAL,
                                                                    MATERIAL))
    for name, text in sorted(model_text.items()):
        _write(os.path.join(MODEL_DIR, name + ".obj"), text)
    for i, (c_token, rgb, _n) in enumerate(COLOURS):
        _write(os.path.join(TEXTURE_DIR, "paint_%s.png" % c_token),
               _png(paint_texture(rgb, 7919 * (i + 1))))
    for c, w, s, variants, strokes, cells, rgb, _name in blocks:
        rn = registry_name(c, w, s)
        _write(os.path.join(BLOCKSTATE_DIR, rn + ".json"), _json(blockstate(c, variants)))
        _write(os.path.join(ITEM_MODEL_DIR, rn + ".json"), _json(
            {"parent": "item/generated", "textures": {"layer0": "csm:items/roadpaint/%s" % rn}}))
        _write(os.path.join(ICON_DIR, rn + ".png"), _png(icon(rgb, strokes, s, cells)))

    symbol_models = set()
    for token, length, _name in SYMBOLS:
        rn = symbol_registry_name(token)
        names = symbol_model_names(token, length)
        for name, image in zip(names, symbol_textures(token, length)):
            _write(os.path.join(TEXTURE_DIR, SYMBOL_DIR, name + ".png"), _png(image))
            _write(os.path.join(MODEL_DIR, SYMBOL_DIR, name + ".json"), _json(symbol_model(name)))
            symbol_models.add(name + ".json")
        _write(os.path.join(BLOCKSTATE_DIR, rn + ".json"), _json(symbol_blockstate(token, length)))
        _write(os.path.join(ITEM_MODEL_DIR, rn + ".json"), _json(
            {"parent": "item/generated", "textures": {"layer0": "csm:items/roadpaint/%s" % rn}}))
        _write(os.path.join(ICON_DIR, rn + ".png"), _png(symbol_icon(token, length)))

    stencil_models, stencil_textures = write_stencils(catalogue, slants)
    _clear_stale(os.path.join(MODEL_DIR, STENCIL_DIR), stencil_models)
    _clear_stale(os.path.join(TEXTURE_DIR, STENCIL_DIR), stencil_textures)

    # Models left over from an earlier catalogue are this script's to remove.
    symbol_dir = os.path.join(MODEL_DIR, SYMBOL_DIR)
    for existing in sorted(os.listdir(symbol_dir)) if os.path.isdir(symbol_dir) else []:
        if existing not in symbol_models:
            path = os.path.join(symbol_dir, existing)
            if _CHECK["on"]:
                _DRIFT.append(path)
            else:
                os.remove(path)
    keep = set(n + ".obj" for n in model_text) | {MTL_NAME, SYMBOL_DIR, STENCIL_DIR}
    for existing in sorted(os.listdir(MODEL_DIR)) if os.path.isdir(MODEL_DIR) else []:
        if existing not in keep:
            path = os.path.join(MODEL_DIR, existing)
            if _CHECK["on"]:
                _DRIFT.append(path)
            else:
                os.remove(path)

    if _CHECK["on"]:
        for path in _DRIFT:
            print("drift: " + os.path.relpath(path))
        print("%d file(s) drift from %s" % (len(_DRIFT), GENERATOR))
        return 1 if _DRIFT else 0
    print("%d blocks, %d models, %d symbols, %d stencils (%d blocks), %d slants (%d blocks)" % (
        len(blocks), len(model_text), len(SYMBOLS), len(catalogue),
        sum(s.parts for s in catalogue), len(slants), sum(s.parts for s in slants)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
