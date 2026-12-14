"""
gen_venues_common.py -- what the Sports & Venues generators share.

Not run on its own. gen_venues_seating.py (and the later event floor, scoreboard and concourse
generators) import it for:

  * a Catalogue of blocks writing into the Sports & Venues module's tree: the Life Safety
    catalogue (registry, the Java that constructs it, four-language names, models, blockstate,
    optional item model, extra files) pointed at modules/venues, with its writing, --check and
    --fragments, and model_depth's separating and pruning run over every JSON model it writes;
  * the arena palette as small swatch textures every model shares;
  * a minimal OBJ writer for the parts no JSON element can draw (a rail or a guard on a 1 in 2
    slope): convex polygons in pixel space, written in block space with their normals, v down
    the texture (no flip-v, since a multipart part cannot pass Forge's custom data), with the
    faces that would z-fight moved a hair apart first (separate_depths), so every OBJ passes
    audit_obj_models.py;
  * Forge blockstates for a horizontal facing and a keyed multipart helper.

Every model faces north (towards the event floor) with what it backs onto at +Z, as every
rotatable block in the mod is drawn.
"""
import copy
import json
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import life_safety_gen_common as lsc  # noqa: E402

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(REPO, "modules", "venues", "src", "main", "resources", "assets", "csm")
LOCALES = lsc.LOCALES

# The Life Safety helpers, re-exported so a venues generator imports one module.
box = lsc.box
face = lsc.face
model = lsc.model
fill = lsc.fill
rect = lsc.rect
frame = lsc.frame
bevel = lsc.bevel
disc = lsc.disc
shade = lsc.shade
clamp = lsc.clamp
draw_text = lsc.draw_text
draw_text_centred = lsc.draw_text_centred
text_width = lsc.text_width
facing_state = lsc.facing_state
dump = lsc.dump

SEATING = "Sports & Venues - Seating & Venue"
HIDDEN = "hidden"

FACINGS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))

# ------------------------------------------------------------------------------------------
# Palette
# ------------------------------------------------------------------------------------------
SHELL_GREY = (232, 232, 230)    # a seat shell's plastic before its colour's tint
CAST = (70, 72, 76)             # powder-coated cast aluminium standards
ARMREST = (34, 34, 36)          # black moulded armrests and cupholders
ALUMINIUM = (192, 196, 200)
STAINLESS = (198, 202, 206)
STEEL_DARK = (88, 92, 98)
ACCESS_BLUE = (0, 84, 160)
LED_WARM = (255, 236, 196)


def catalogue(name, sub):
    """A catalogue writing textures under textures/blocks/venues/<sub> and models under
    models/block/venues/<sub>, into the Sports & Venues module's tree."""
    return lsc.Catalogue(name, "venues/" + sub, "venues/" + sub, assets=ASSETS)


def swatch(colour, seed, grain=3, size=16):
    """A flat painted or plastic surface: the swatch every model of that colour shares."""
    return fill(colour, size=size, grain=grain, seed=seed)


def brushed(colour, seed, size=16):
    """Brushed metal: fine horizontal streaks."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (size, size))
    px = img.load()
    rows = [rng.uniform(-0.06, 0.06) for _ in range(size)]
    for y in range(size):
        for x in range(size):
            px[x, y] = shade(colour, 1.0 + rows[y] + rng.uniform(-0.015, 0.015)) + (255,)
    return img


def tinted(el, faces=None):
    """Marks an element's faces (all, or ``faces``) with tint index 0: the seat's colour."""
    for name, f in el["faces"].items():
        if faces is None or name in faces:
            f["tintindex"] = 0
    return el


def mirror_x(el):
    """The element mirrored across x = 8 (a left part made right): from/to swapped, east and
    west faces swapped with their uv windows flipped so a picture still reads."""
    out = json.loads(json.dumps(el))
    x0, x1 = el["from"][0], el["to"][0]
    out["from"][0] = round(16 - x1, 3)
    out["to"][0] = round(16 - x0, 3)
    faces = out["faces"]
    east, west = faces.pop("east", None), faces.pop("west", None)
    if east is not None:
        faces["west"] = east
    if west is not None:
        faces["east"] = west
    for name in ("north", "south", "up", "down"):
        if name in faces and "uv" in faces[name]:
            u = faces[name]["uv"]
            if name in ("north", "south", "up", "down"):
                faces[name]["uv"] = [round(16 - u[2], 3), u[1], round(16 - u[0], 3), u[3]]
    if "rotation" in out:
        r = out["rotation"]
        r["origin"][0] = round(16 - r["origin"][0], 3)
        if r["axis"] in ("y", "z"):
            r["angle"] = -r["angle"]
    return out


# ------------------------------------------------------------------------------------------
# OBJ
# ------------------------------------------------------------------------------------------
def _sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def _cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def _dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _norm(v):
    m = math.sqrt(_dot(v, v)) or 1.0
    return (v[0] / m, v[1] / m, v[2] / m)


class Poly(object):
    """A convex polygon in pixel space: its corners, their uvs (0..1, v down the texture), its
    normal and its material. Wound to face ``outward``."""

    def __init__(self, pts, mat, outward, uvs=None):
        self.pts = [tuple(float(c) for c in p) for p in pts]
        self.mat = mat
        if uvs is None:
            uvs = ([(0, 1), (1, 1), (1, 0), (0, 0)] if len(pts) == 4
                   else [(0.5, 0.5)] * len(pts))
        self.uvs = list(uvs)
        n = (0.0, 0.0, 0.0)
        p0 = self.pts[0]
        for i in range(1, len(self.pts) - 1):
            c = _cross(_sub(self.pts[i], p0), _sub(self.pts[i + 1], p0))
            n = (n[0] + c[0], n[1] + c[1], n[2] + c[2])
        if _dot(n, outward) < 0:
            self.pts.reverse()
            self.uvs.reverse()
        self.normal = _norm(outward)


#: How far the depth pass moves a face, in pixels: well under anything the eye can see, but
#: more than the depth buffer needs to tell two surfaces apart a block or two away, and more
#: than the 1/1000 block audit_obj_models.py rounds a plane to.
DEPTH_STEP = 0.03


def _plan(pts, normal):
    """The polygon's corners in 2D, dropping the axis its normal is closest to."""
    axis = max(range(3), key=lambda i: abs(normal[i]))
    keep = [i for i in range(3) if i != axis]
    return [(p[keep[0]], p[keep[1]]) for p in pts]


def _area(pts2):
    a = 0.0
    for i in range(len(pts2)):
        (x0, y0), (x1, y1) = pts2[i], pts2[(i + 1) % len(pts2)]
        a += x0 * y1 - x1 * y0
    return abs(a) / 2.0


def _overlap2(p, q, tol=1e-4):
    """Separating-axis test on two convex polygons; touching edges do not count."""
    for poly in (p, q):
        for i in range(len(poly)):
            (x0, y0), (x1, y1) = poly[i], poly[(i + 1) % len(poly)]
            ax, ay = -(y1 - y0), x1 - x0
            m = math.hypot(ax, ay)
            if m < 1e-9:
                continue
            ax, ay = ax / m, ay / m
            pv = [ax * x + ay * y for x, y in p]
            qv = [ax * x + ay * y for x, y in q]
            if min(pv) >= max(qv) - tol or min(qv) >= max(pv) - tol:
                return False
    return True


def _face_normal(pts):
    n = (0.0, 0.0, 0.0)
    for i in range(1, len(pts) - 1):
        c = _cross(_sub(pts[i], pts[0]), _sub(pts[i + 1], pts[0]))
        n = (n[0] + c[0], n[1] + c[1], n[2] + c[2])
    return _norm(n)


def separate_depths(polys):
    """Moves apart the faces that would z-fight, in place, and returns the polygons to write.

    The OBJ counterpart of model_depth.py for the JSON models, holding audit_obj_models.py's two
    failures to nothing:

      * a face lying on a block face (x, y or z at 0 or 16) and facing into the block is at the
        depth of the neighbouring block's own face, so it moves DEPTH_STEP into its block;
      * two faces in one plane facing the same way and overlapping (a decal on its backing, a
        cap flush with the face of the box it stands on) are drawn at one depth, so the smaller
        moves DEPTH_STEP out along its normal (the later one, if they are the same size, which
        is the one added over the other). An exact copy in the same material is dropped.

    Nothing moves further than a few DEPTH_STEPs, so no shape changes; every polygon keeps its
    own vertices in the OBJ, so moving one opens no gap in another.
    """
    normals = [_face_normal(p.pts) for p in polys]
    # On a block face, facing in.
    for poly, normal in zip(polys, normals):
        for axis in range(3):
            vals = [p[axis] for p in poly.pts]
            if max(vals) - min(vals) > 1e-4:
                continue
            for plane, inward in ((0.0, 1.0), (16.0, -1.0)):
                if abs(vals[0] - plane) < 1e-3 and normal[axis] * inward > 0.9:
                    poly.pts = [tuple(p[k] + (inward * DEPTH_STEP if k == axis else 0.0)
                                      for k in range(3)) for p in poly.pts]
    # Coplanar and overlapping.
    info = []
    for poly, n in zip(polys, normals):
        info.append([_dot(n, poly.pts[0]), _area(_plan(poly.pts, n))])
    dropped = set()
    for _ in range(8):
        moved = False
        for i in range(len(polys)):
            if i in dropped:
                continue
            for j in range(i + 1, len(polys)):
                if j in dropped:
                    continue
                a, b = polys[i], polys[j]
                if _dot(normals[i], normals[j]) < 0.999 or abs(info[i][0] - info[j][0]) > 0.02:
                    continue
                if not _overlap2(_plan(a.pts, normals[i]), _plan(b.pts, normals[i])):
                    continue
                if (a.mat == b.mat and len(a.pts) == len(b.pts)
                        and sorted(a.pts) == sorted(b.pts)):
                    dropped.add(j)
                    continue
                k = i if info[i][1] < info[j][1] - 1e-6 else j
                poly = polys[k]
                poly.pts = [tuple(p[c] + normals[k][c] * DEPTH_STEP for c in range(3))
                            for p in poly.pts]
                info[k][0] += DEPTH_STEP
                moved = True
        if not moved:
            break
    return [p for idx, p in enumerate(polys) if idx not in dropped]


def split_for_forge(poly):
    """A polygon as pieces Forge will draw whole: its OBJ loader draws only the first four
    corners of a face, so a polygon of more than four is cut into a fan of quads (and a last
    triangle) when it is convex, and into triangles by ear clipping when it is not. Every piece
    keeps its corners' uvs and the polygon's winding and normal."""
    n = len(poly.pts)
    if n <= 4:
        return [poly]
    normal = _face_normal(poly.pts)

    def piece(idx):
        out = copy.copy(poly)
        out.pts = [poly.pts[i] for i in idx]
        out.uvs = [poly.uvs[i] for i in idx]
        return out

    def turn(a, b, c):
        return _dot(_cross(_sub(poly.pts[b], poly.pts[a]), _sub(poly.pts[c], poly.pts[b])), normal)

    if all(turn(i, (i + 1) % n, (i + 2) % n) >= -1e-6 for i in range(n)):
        pieces, i = [], 1
        while i < n - 1:
            idx = [0] + list(range(i, min(i + 3, n)))
            pieces.append(piece(idx))
            i += 2
        return pieces

    def inside(q, a, b, c):
        return all(_dot(_cross(_sub(poly.pts[y], poly.pts[x]), _sub(q, poly.pts[x])), normal) > 1e-6
                   for x, y in ((a, b), (b, c), (c, a)))
    ring, pieces = list(range(n)), []
    while len(ring) > 3:
        for k in range(len(ring)):
            a, b, c = ring[k - 1], ring[k], ring[(k + 1) % len(ring)]
            if turn(a, b, c) <= 1e-6:
                continue
            if any(inside(poly.pts[q], a, b, c) for q in ring if q not in (a, b, c)):
                continue
            pieces.append(piece([a, b, c]))
            ring.pop(k)
            break
        else:
            raise SystemExit("cannot cut a polygon into triangles: %s" % (poly.pts,))
    pieces.append(piece(ring))
    return pieces


class Obj(object):
    """An OBJ in 0..1 block space, its materials in an MTL beside it. Its faces go through
    separate_depths, and are cut by split_for_forge, before they are written."""

    def __init__(self, gen, mtl, name):
        self.gen, self.mtl, self.name = gen, mtl, name
        self.polys = []

    def add(self, poly):
        self.polys.append(copy.copy(poly))

    def text(self):
        v, t, n, faces = [], [], [], []
        for poly in [q for p in separate_depths(self.polys) for q in split_for_forge(p)]:
            refs = []
            for p, uv in zip(poly.pts, poly.uvs):
                v.append("v %.5f %.5f %.5f" % (p[0] / 16.0 + 0.0, p[1] / 16.0 + 0.0,
                                               p[2] / 16.0 + 0.0))
                t.append("vt %.5f %.5f" % (min(1, max(0, uv[0])), min(1, max(0, uv[1]))))
                n.append("vn %.5f %.5f %.5f" % poly.normal)
                refs.append(len(v))
            faces.append((poly.mat, refs))
        lines = ["# Generated by dev-env-utils/scripts/%s -- do not edit" % self.gen,
                 "mtllib %s.mtl" % self.mtl, "o %s" % self.name]
        lines += v + t + n
        current = None
        for mat, refs in sorted(faces, key=lambda f: f[0]):
            if mat != current:
                lines.append("usemtl " + mat)
                current = mat
            lines.append("f " + " ".join("%d/%d/%d" % (r, r, r) for r in refs))
        return "\n".join(lines) + "\n"


def mtl_text(gen, materials):
    text = ["# Generated by dev-env-utils/scripts/%s -- do not edit" % gen]
    for mat, tex in sorted(materials.items()):
        text += ["newmtl " + mat, "map_Kd " + tex]
    return "\n".join(text) + "\n"


def obox(x0, x1, y0, y1, z0, z1, mat, faces="nsewud"):
    """An upright box, in pixels, as polygons."""
    out = []
    if "n" in faces:
        out.append(Poly([(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], mat, (0, 0, -1)))
    if "s" in faces:
        out.append(Poly([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], mat, (0, 0, 1)))
    if "w" in faces:
        out.append(Poly([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], mat, (-1, 0, 0)))
    if "e" in faces:
        out.append(Poly([(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], mat, (1, 0, 0)))
    if "u" in faces:
        out.append(Poly([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], mat, (0, 1, 0)))
    if "d" in faces:
        out.append(Poly([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], mat, (0, -1, 0)))
    return out


def opost(xc, zc, r, y0, y1, mat, cap=True):
    """An upright octagon (a round post), sides and top."""
    ring = [(xc + r * math.cos(math.radians(22.5 + 45 * i)),
             zc + r * math.sin(math.radians(22.5 + 45 * i))) for i in range(8)]
    out = []
    for i in range(8):
        (xa, za), (xb, zb) = ring[i], ring[(i + 1) % 8]
        n = ((xa + xb) / 2 - xc, 0, (za + zb) / 2 - zc)
        out.append(Poly([(xa, y0, za), (xb, y0, zb), (xb, y1, zb), (xa, y1, za)], mat, n))
    if cap:
        out.append(Poly([(x, y1, z) for x, z in ring], mat, (0, 1, 0)))
    return out


def orail_z(xc, line, r, z0, z1, mat, caps=True):
    """A round rail running along z from z0 to z1, its centre at (xc, line(z)): an octagon
    sheared up the slope, so its ends are vertical (square to the run) and meet the next cell's
    rail exactly; its vertical radius is scaled by the slope's secant so it looks as thick as a
    level rail."""
    slope = (line(z1) - line(z0)) / float(z1 - z0)
    k = math.sqrt(1 + slope * slope)
    ring = [(r * math.cos(math.radians(22.5 + 45 * i)), r * k * math.sin(math.radians(22.5 + 45 * i)))
            for i in range(8)]
    out = []
    ya, yb = line(z0), line(z1)
    for i in range(8):
        (xa, da), (xb, db) = ring[i], ring[(i + 1) % 8]
        n = ((xa + xb) / 2, (da + db) / 2, -slope * (da + db) / 2)
        out.append(Poly([(xc + xa, ya + da, z0), (xc + xb, ya + db, z0), (xc + xb, yb + db, z1),
                         (xc + xa, yb + da, z1)], mat, n))
    if caps:
        out.append(Poly([(xc + x, ya + d, z0) for x, d in ring], mat, (0, 0, -1)))
        out.append(Poly([(xc + x, yb + d, z1) for x, d in ring], mat, (0, 0, 1)))
    return out


def obar_z(x0, x1, lo, hi, z0, z1, mat, ends=True):
    """A rectangular bar along z whose bottom follows lo(z) and top hi(z) (both straight across
    the span): a sheared box with vertical ends."""
    out = []
    l0, l1, h0, h1 = lo(z0), lo(z1), hi(z0), hi(z1)
    out.append(Poly([(x0, l0, z0), (x0, l1, z1), (x0, h1, z1), (x0, h0, z0)], mat, (-1, 0, 0)))
    out.append(Poly([(x1, l1, z1), (x1, l0, z0), (x1, h0, z0), (x1, h1, z1)], mat, (1, 0, 0)))
    s_top = (h1 - h0) / float(z1 - z0)
    s_bot = (l1 - l0) / float(z1 - z0)
    out.append(Poly([(x0, h1, z1), (x1, h1, z1), (x1, h0, z0), (x0, h0, z0)], mat, (0, 1, -s_top)))
    out.append(Poly([(x0, l0, z0), (x1, l0, z0), (x1, l1, z1), (x0, l1, z1)], mat, (0, -1, s_bot)))
    if ends:
        out.append(Poly([(x1, l0, z0), (x0, l0, z0), (x0, h0, z0), (x1, h0, z0)], mat, (0, 0, -1)))
        out.append(Poly([(x0, l1, z1), (x1, l1, z1), (x1, h1, z1), (x0, h1, z1)], mat, (0, 0, 1)))
    return out


def oplane_x(x, lo, hi, z0, z1, mat, both=True):
    """A plane at x from z0 to z1, bottom lo(z) and top hi(z): glass. Both faces unless told,
    v running from its top to its foot."""
    pts = [(x, lo(z0), z0), (x, lo(z1), z1), (x, hi(z1), z1), (x, hi(z0), z0)]
    ymin = min(lo(z0), lo(z1))
    ymax = max(hi(z0), hi(z1))
    span = (ymax - ymin) or 1.0

    def uv(p):
        return (p[2] / 16.0, (ymax - p[1]) / span)
    out = [Poly(pts, mat, (1, 0, 0), [uv(p) for p in pts])]
    if both:
        out.append(Poly(list(reversed(pts)), mat, (-1, 0, 0), [uv(p) for p in reversed(pts)]))
    return out


def check_json(paths):
    """Parses every JSON file the generator wrote, so a malformed one fails the run."""
    for p in paths:
        if p.endswith(".json") or p.endswith(".mcmeta"):
            with open(p, encoding="utf-8") as fh:
                json.load(fh)


# ------------------------------------------------------------------------------------------
# Shared by the event floor and later generators
# ------------------------------------------------------------------------------------------
ROT_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def animation(cat, name, frames, frametime, interpolate=False):
    """Registers an animated texture: ``frames`` is a list of functions drawing one square frame
    each; the texture is their vertical strip, and its .mcmeta goes into the catalogue's extra
    files, so the game plays it with nothing ticking."""
    def draw():
        imgs = [f() for f in frames]
        w = imgs[0].width
        strip = Image.new("RGBA", (w, w * len(imgs)))
        for i, im in enumerate(imgs):
            strip.paste(im, (0, i * w))
        return strip
    cat.textures[name] = draw
    meta = {"animation": {"frametime": frametime}}
    if interpolate:
        meta["animation"]["interpolate"] = True
    rel = "textures/blocks/%s/%s.png.mcmeta" % (cat.tex_dir, name)
    cat.extra[rel] = json.dumps(meta, indent=2) + "\n"


def keyed_state(props, choose, inventory=None):
    """A Forge blockstate listing every combination of ``props`` (an ordered list of
    (name, [values])) as a full variant key; ``choose(values_dict)`` returns the variant body.
    Used where two properties together pick the geometry."""
    variants = {}

    def walk(i, acc):
        if i == len(props):
            key = ",".join("%s=%s" % (n, acc[n]) for n in sorted(acc))
            variants[key] = [choose(dict(acc))]
            return
        name, values = props[i]
        for v in values:
            acc[name] = v
            walk(i + 1, acc)
        del acc[name]
    walk(0, {})
    if inventory is not None:
        variants["inventory"] = [inventory]
    return {"forge_marker": 1, "variants": variants}


def ovquad(p0, p1, y0, y1, mat, outward, v_of=None):
    """A vertical quad from the plan point p0 to p1 (x, z in pixels), y0 to y1, facing
    ``outward`` (a plan vector). u runs 0..1 along it; v is (16 - y) / 16 unless ``v_of`` maps
    a height to v, so a texture's rows land at the heights a JSON box would put them."""
    if v_of is None:
        v_of = (lambda y: (16.0 - y) / 16.0)
    pts = [(p0[0], y0, p0[1]), (p1[0], y0, p1[1]), (p1[0], y1, p1[1]), (p0[0], y1, p0[1])]
    uvs = [(0, v_of(y0)), (1, v_of(y0)), (1, v_of(y1)), (0, v_of(y1))]
    return Poly(pts, mat, (outward[0], 0, outward[1]), uvs)


def ohpoly(pts2, y, mat, up=True):
    """A horizontal convex polygon at height y from plan points (x, z), facing up or down, its
    uv the plan position (x / 16, z / 16)."""
    pts = [(p[0], y, p[1]) for p in pts2]
    uvs = [(p[0] / 16.0, p[1] / 16.0) for p in pts2]
    return Poly(pts, mat, (0, 1 if up else -1, 0), uvs)


# ------------------------------------------------------------------------------------------
# Runs that turn corners by themselves, as stairs do (#428)
# ------------------------------------------------------------------------------------------
# The Java class keeps one shape property (Core's CsmRunShape, worked out by CsmRunCorners from
# the neighbours), and the multipart picks the body on a straight piece, an end where the run
# stops, and on a corner the corner piece turning right or its mirror image turning left, all at
# the block's own facing. An outer corner has the other run behind it facing across, its front
# wrapping round the outside of the L; an inner one has it in front, the two fronts meeting
# inside the L. Each corner piece is drawn facing north turning right: outer, the other run
# behind facing east and its own run going on to the west; inner, the other run in front facing
# east and its own run going on to the east. A corner's _end form adds the end on its own run's
# side (a short L). The same table as the office's (gen_furniture_office.py).
RUN_SHAPE_RULES = [
    ("", {"shape": "single|end_left|end_right|straight"}),
    ("_end_l", {"shape": "single|end_left|outer_right_end|inner_left_end"}),
    ("_end_r", {"shape": "single|end_right|outer_left_end|inner_right_end"}),
    ("_outer", {"shape": "outer_right|outer_right_end"}),
    ("_outer_left", {"shape": "outer_left|outer_left_end"}),
    ("_inner", {"shape": "inner_right|inner_right_end"}),
    ("_inner_left", {"shape": "inner_left|inner_left_end"}),
]

_TURN_FACE = {"north": "east", "east": "south", "south": "west", "west": "north",
              "up": "up", "down": "down"}
# How each face's uv follows an axis: (uv index of the coordinate, +1 if it grows with the axis,
# -1 if it shrinks), as box() fits it.
_UV_OF = {0: {"north": (0, -1), "south": (0, 1), "up": (0, 1), "down": (0, 1)},
          2: {"east": (0, -1), "west": (0, 1), "up": (1, 1), "down": (1, -1)}}


def _fitted(el, name):
    """The uv box() would give the face ``name`` of an element of this size."""
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    return {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
            "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}[name]


def _same_uv(a, b):
    return all(abs(p - q) < 0.02 for p, q in zip(a, b))


def turn_y(el):
    """An element turned a quarter clockwise seen from above, about the block's middle, as a
    blockstate's y 90 turns it: a part facing north comes to face east. The side faces keep
    their uv windows (a face's width runs the same way round); a top or bottom fitted to its
    element is fitted to the turned one, and any other gets a quarter-turned texture."""
    out = copy.deepcopy(el)
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    out["from"] = [round(16 - z1, 4), y0, round(x0, 4)]
    out["to"] = [round(16 - z0, 4), y1, round(x1, 4)]
    faces = {}
    for name, f in el["faces"].items():
        g = copy.deepcopy(f)
        if "cullface" in g:
            g["cullface"] = _TURN_FACE[g["cullface"]]
        faces[_TURN_FACE[name]] = g
    out["faces"] = faces
    for name in ("up", "down"):
        if name in faces and "uv" in faces[name]:
            if _same_uv(el["faces"][name]["uv"], [min(16, max(0, v)) for v in _fitted(el, name)]):
                faces[name]["uv"] = [round(min(16, max(0, v)), 4) for v in _fitted(out, name)]
            elif faces[name]["uv"] != [0, 0, 16, 16]:
                faces[name]["rotation"] = (faces[name].get("rotation", 0) + 90) % 360
    if "rotation" in el:
        r = copy.deepcopy(el["rotation"])
        ox, oy, oz = r["origin"]
        r["origin"] = [round(16 - oz, 4), oy, round(ox, 4)]
        if r["axis"] == "x":
            r["axis"] = "z"
        elif r["axis"] == "z":
            r["axis"] = "x"
            r["angle"] = -r["angle"]
        out["rotation"] = r
    return out


def clip_axis(el, axis, lo, hi):
    """An element cut to lo..hi along axis 0 (x) or 2 (z), its faces' uv windows cut with it,
    or None where nothing is left. A rotated element is cut only along its own axis."""
    a0, a1 = el["from"][axis], el["to"][axis]
    c0, c1 = max(a0, lo), min(a1, hi)
    if c1 - c0 < 0.001 and not (a1 - a0 < 0.001 and lo <= a0 <= hi):
        return None
    if c0 == a0 and c1 == a1:
        return copy.deepcopy(el)
    if "rotation" in el:
        assert el["rotation"]["axis"] == "xyz"[axis], "a rotated element cut across its axis"
    out = copy.deepcopy(el)
    out["from"][axis], out["to"][axis] = round(c0, 4), round(c1, 4)
    span = a1 - a0
    t0, t1 = (c0 - a0) / span, (c1 - a0) / span
    for name, f in out["faces"].items():
        rule = _UV_OF[axis].get(name)
        if rule is None or "uv" not in f:
            continue
        assert "rotation" not in f, "a quarter-turned face cut"
        i, sign = rule
        p0, p1 = f["uv"][i], f["uv"][i + 2]
        if sign > 0:
            n0, n1 = p0 + t0 * (p1 - p0), p0 + t1 * (p1 - p0)
        else:
            n0, n1 = p0 + (1 - t1) * (p1 - p0), p0 + (1 - t0) * (p1 - p0)
        f["uv"][i], f["uv"][i + 2] = round(n0, 4), round(n1, 4)
    return out


def _close(el, name):
    """el with its face ``name`` drawn, where a corner cut it open: the element's own material,
    the uv fitted. Nothing is added to a face of no area."""
    if name in el["faces"]:
        return el
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    if (name in ("north", "south") and x1 - x0 < 0.001) or (
            name in ("east", "west") and z1 - z0 < 0.001):
        return el
    tex = next(iter(el["faces"].values()))["texture"]
    el["faces"][name] = {"texture": tex,
                         "uv": [round(min(16, max(0, v)), 4) for v in _fitted(el, name)]}
    return el


def _runs_across(el):
    """Whether an element runs the block's width (from x 0 to x 16): a run's seat, rail or top,
    which a corner turns; any other (a leg, a bracket) is a fitting under it."""
    return el["from"][0] <= 0.02 and el["to"][0] >= 15.98


def _corner(body, outer):
    out = []
    for s in body:
        z0, z1 = s["from"][2], s["to"][2]
        t = turn_y(s)
        if not _runs_across(s):
            # a fitting: the turned run's, kept whole where its middle lies on that run's part
            zc = (t["from"][2] + t["to"][2]) / 2
            if (z0 <= zc <= 16) if outer else (0 <= zc <= z1):
                out.append(t)
            continue
        own = clip_axis(s, 0, 0, 16 - z1) if outer else clip_axis(s, 0, 16 - z0, 16)
        if own is not None:
            cut = "east" if outer else "west"
            if (own["to"][0] < s["to"][0]) if outer else (own["from"][0] > s["from"][0]):
                own["faces"].pop(cut, None)
            out.append(own)
        other = clip_axis(t, 2, z0, 16) if outer else clip_axis(t, 2, 0, z1)
        if other is not None:
            if outer and other["from"][2] > t["from"][2]:
                other = _close(other, "north")
            elif not outer and other["to"][2] < t["to"][2]:
                other = _close(other, "south")
            out.append(other)
    return out


def outer_corner(body):
    """An outer corner from a run's body (drawn facing north): the other run (the body turned to
    face east) comes in from the south and runs through to the front of each element, and the
    block's own run butts against it from the west, so the front wraps round the north and east
    sides. Each element that runs the block's width makes its own L; a fitting under it (a leg,
    a bracket) is the turned run's, where it still stands under that run."""
    return _corner(body, True)


def inner_corner(body):
    """An inner corner from a run's body: the other run (the body turned to face east) comes in
    from the north and runs through to the back of each element, and the block's own run butts
    against it from the east. Seen from above the two meet in an L of each element, whose inside
    is the front right."""
    return _corner(body, False)


def corner_run_models(prefix, tex, body, end, outer=None, inner=None, ao=True):
    """A run's models that turn corners: the body, its ends, the corner pieces turning right
    (outer, inner: from the body unless given) and their mirror images turning left, and the
    item (the body closed at both ends)."""
    outer = outer_corner(body) if outer is None else outer
    inner = inner_corner(body) if inner is None else inner
    mx = [mirror_x(e) for e in end]
    return {prefix: model(tex, body, ao=ao),
            prefix + "_end_l": model(tex, end, ao=ao),
            prefix + "_end_r": model(tex, mx, ao=ao),
            prefix + "_outer": model(tex, outer, ao=ao),
            prefix + "_outer_left": model(tex, [mirror_x(e) for e in outer], ao=ao),
            prefix + "_inner": model(tex, inner, ao=ao),
            prefix + "_inner_left": model(tex, [mirror_x(e) for e in inner], ao=ao),
            prefix + "_item": model(tex, body + end + mx, ao=ao)}


def corner_run_state(prefix, path, when=None, extra=None, name_of=None):
    """The multipart of a run that turns corners: each part keyed on its shape values, at the
    block's facing. ``path(name)`` gives a model's location; ``when`` adds conditions to every
    rule (a finish), ``extra`` lists more model names drawn on every shape, and ``name_of(suffix)``
    names each part's model where it is not ``prefix + suffix`` (suffix "" the body, "_end_l",
    "_end_r", "_outer", "_outer_left", "_inner", "_inner_left")."""
    name_of = name_of or (lambda suffix: prefix + suffix)
    rules = []
    for facing, y in FACINGS:
        def ap(name):
            a = {"model": path(name)}
            if y:
                a["y"] = y
            return a
        base = dict(when or {}, facing=facing)
        for name in extra or ():
            rules.append({"when": dict(base), "apply": ap(name)})
        for suffix, cond in RUN_SHAPE_RULES:
            rules.append({"when": dict(base, **cond), "apply": ap(name_of(suffix))})
    return rules
