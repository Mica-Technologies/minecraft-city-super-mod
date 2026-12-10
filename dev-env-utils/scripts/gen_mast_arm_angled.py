#!/usr/bin/env python3
"""
Procedural generator for the angled signal mast arms (GitHub #415).

WHY THIS EXISTS
---------------
A signal mast arm ran either square to the block grid (`trafficpolehorizontal*`) or at 45 degrees
(`trafficpolehorizontalangle*`). A street that crosses at a skew fits neither, so its arm could not
run square to the road it serves. These arms run at the road paint's slants, so an arm lines up with
the stop bar and lane lines painted at the same slope:

    1:2  26.6 deg      1:3  18.4 deg      1:4  14.0 deg      1:8  7.1 deg

(1:1 is the existing 45-degree angle arm.)

ONE BLOCK PER ROW, ANY LENGTH
-----------------------------
An arm is a run of real blocks, one per row of the grid it crosses, each drawing its own slice of
one straight tube, the way the mast arm curves are built (MAST_ARM_CURVE_SYSTEM.md): the arm stays
on screen when the pole's chunk section is culled, and every cell can carry mount hardware. Unlike
a curve its length is not fixed: the first cell is placed against a pole and each further cell is
added at the tip, so the cells repeat. A slope of 1:N repeats every N rows, which makes a cell's
geometry depend only on

  * k, its row along the arm modulo N (row r = cell index + 1, counted from the pole's row);
  * whether it is the root (against the pole), the tip (capped), both, or neither;
  * for the root, how wide the pole behind it is (see NARROW POLES);
  * which way the arm drifts (toward model east, or mirrored toward model west).

THE LINE PASSES THROUGH THE POLE'S AXIS
---------------------------------------
The road paint lays a 1:N slant so that the line crosses its column from one side to the other over
N rows. At 1:2, 1:4 and 1:8 a line in that phase cannot pass through a cell's centre, so an arm in
it would miss the pole's axis by 4, 2 or 1 units and poke out of the side of the pole. The arm's
line therefore goes through the pole's axis instead. In row r its centreline at mid-row sits
r/N blocks along the drift from the pole's axis; the cell is the column nearest that point, ties
(1:2's odd rows, 1:4's row 2, ...) going to the column the arm came from, so the cell's offset o
from its own centre is in (-0.5, 0.5] and a row's cell is

    column c(r) = ceil(r/N - 1/2)        o(r) = r/N - c(r)

A row's tube may reach into the next column, where the line really is; the hardware reaches it.

NARROW POLES
------------
On the large pole (12 across) the root runs the tube into the pole to its axis and caps it there,
hidden. The thin traffic pole (8 across) and the pedestal pole (6 across) are no wider than the
tube, so a slanted tube's flanks and its cap would show past them. There the root ends the tube
flat inside a bolted bracket, as the mast arm curves do (MAST_ARM_CURVE_SYSTEM.md, "Narrow poles:
the bracket"): a plate standing off the pole's front skin, sized off the tube's own cut, a saddle
block behind it hugging the pole, and two straps round the pole. The block reads the pole behind
the root through CsmPoleFit and picks the root slot for it.

FRAME
-----
Model space is the arm facing north: it runs toward -Z, the pole is in the block behind (axis at
x 8, z 24 in the root cell's frame) and the arm drifts toward +X (model east); the mirrored models
drift toward -X. The blockstate's y rotation carries the arm to the other facings. The tube is 8
across with its axis 8 up, as `trafficpolehorizontal` is.

OUTPUT
------
  models/block/trafficaccessories/shared_models/mastarmangled_<slope>_s<slot>[_m].obj  tube cells
  models/block/trafficaccessories/shared_models/mastarmangled_stub_<n>.obj   mount hardware, shared
                                                                             wherever two agree
  models/block/trafficaccessories/shared_models/mastarmangled_<slope>_inv.obj  inventory icon
  models/block/trafficaccessories/shared_models/mastarmangled.mtl
  blockstates/trafficpolemastarmangled<slope><colour>.json                   multipart
  src/main/java/.../trafficaccessories/AngledMastArmProfile.java             (generated enum)

Run:  py -3 dev-env-utils/scripts/gen_mast_arm_angled.py [--check] [--fragments]
"""

import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402
import forge_multipart  # noqa: E402

OWNER = layout.owner_of_folder("trafficaccessories")
MODEL_REL = "models/block/trafficaccessories/shared_models"
MODEL_PREFIX = "csm:trafficaccessories/shared_models"
MTL_NAME = "mastarmangled.mtl"
MATERIAL = "body"
PREFIX = "mastarmangled"
REGISTRY_PREFIX = "trafficpolemastarmangled"

# (id, N, human label). N is the run in blocks for one block of drift.
SLOPES = [
    ("1x2", 2, "1:2"),
    ("1x3", 3, "1:3"),
    ("1x4", 4, "1:4"),
    ("1x8", 8, "1:8"),
]

# The pole family's colours, with the same textures the mast arm curves wear (gen_mast_arm_curves).
COLORS = [
    ("silver", "csm:blocks/trafficsignals/shared_textures/metal_silver", "Silver"),
    ("black", "csm:blocks/trafficsignals/shared_textures/metal_black", "Black"),
    ("tan", "csm:blocks/trafficaccessories/shared_textures/metal_mattetan", "Tan"),
    ("white", "csm:blocks/trafficsignals/shared_textures/metal_mattewhite", "White"),
    ("unpainted", "csm:blocks/trafficsignals/shared_textures/metal_white", "Unpainted"),
]

SIDES = 16           # the tube's cross-section, as the mast arm curves'
R_TUBE = 4.0         # 8 across: trafficpolehorizontal's diameter
Y_AXIS = 8.0
POLE_Z = 24.0        # the pole's axis in the root cell's frame (x 8)
TIP_Z = 4.0          # where the tip's cap sits, along the centreline, in the tip cell's frame

# Mount directions, in bit order: MastArmCurveProfile's MOUNT_DOWN, UP, EAST, WEST.
# (name, centre of the face it reaches, that face's outward normal)
DIRECTIONS = [
    ("down", (8.0, 0.0, 8.0), (0.0, -1.0, 0.0)),
    ("up", (8.0, 16.0, 8.0), (0.0, 1.0, 0.0)),
    ("east", (16.0, 8.0, 8.0), (1.0, 0.0, 0.0)),
    ("west", (0.0, 8.0, 8.0), (-1.0, 0.0, 0.0)),
]
# The pole widths a root can stand against, in CsmPoleFit's order (LARGE, THIN, PEDESTAL): its
# ordinal picks the root slot. (label, pole radius).
POLE_FITS = [
    ("large", 6.0),
    ("thin", 4.0),        # trafficpolehorizontal* standing (8 across)
    ("pedestal", 3.0),    # trafficpolepedestal* (gen_pedestal_pole.py's R_SHAFT)
]
# The narrow-pole bracket, the mast arm curves' (gen_mast_arm_curves.py) to the unit.
PLATE_T = 1.2          # bracket plate thickness
PLATE_GAP = 0.3        # the plate stands this far off the pole's front skin
PLATE_MARGIN = 0.9     # the plate extends this far past the tube's cut end all round
TUBE_INTO_PLATE = 0.4  # the tube's flat end sits this far inside the plate's front face
SADDLE_INSET = 1.0     # the saddle block stops this far short of the plate's top and bottom
SADDLE_BITE = 0.3      # how far the saddle block's concave back reaches inside the pole skin
STRAP_STANDOFF = 0.45  # band strap radius beyond the pole's
STRAP_H = 1.4
STRAP_INSET = 0.9      # straps sit this far in from the plate's top and bottom edges
BAND_MARGIN = 0.9
BAND_LEN = 3.0
BRACKET_R = 1.6
PLATE_R = 3.2
PLATE_LEN = 1.2
INSET = 0.01


# --------------------------------------------------------------------------------------------
# Vector helpers
# --------------------------------------------------------------------------------------------

def vsub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def vadd(a, b):
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def vmul(a, k):
    return (a[0] * k, a[1] * k, a[2] * k)


def vdot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def vlen(a):
    return math.sqrt(vdot(a, a))


def vnorm(a):
    n = vlen(a) or 1e-9
    return (a[0] / n, a[1] / n, a[2] / n)


def vcross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def pingpong(x):
    x = x % 2.0
    return x if x <= 1.0 else 2.0 - x


def uv(u_frac, v_frac):
    """Into the sprite's middle half (the block atlas has no wrap mode, and the border bleeds
    under mipmapping); flip-v is on, so v is written inverted."""
    return (0.25 + 0.5 * pingpong(u_frac), 1.0 - (0.25 + 0.5 * pingpong(v_frac)))


class Mesh:
    """Positions, uvs, normals and triangles for one OBJ file, in 0..16 units."""

    def __init__(self):
        self.v, self.vt, self.vn, self.f = [], [], [], []
        self._vi, self._ti, self._ni = {}, {}, {}

    @staticmethod
    def _key(tpl):
        return tuple(round(c, 6) for c in tpl)

    def _add(self, store, index, tpl):
        k = self._key(tpl)
        if k not in index:
            store.append(tpl)
            index[k] = len(store)
        return index[k]

    def tri(self, verts):
        """Three (position, uv, normal), wound so the face agrees with the normals' mean."""
        (a, ua, na), (b, ub, nb), (c, uc, nc) = verts
        cr = vcross(vsub(b, a), vsub(c, a))
        n = vadd(vadd(na, nb), nc)
        if vdot(cr, n) < 0.0:
            verts = [verts[0], verts[2], verts[1]]
        idx = []
        for (p, t, nn) in verts:
            idx.append((self._add(self.v, self._vi, p),
                        self._add(self.vt, self._ti, t),
                        self._add(self.vn, self._ni, nn)))
        self.f.append(idx)

    def quad(self, a, b, c, d):
        self.tri([a, b, c])
        self.tri([a, c, d])

    def bounds(self):
        xs = [p[0] for p in self.v]
        ys = [p[1] for p in self.v]
        zs = [p[2] for p in self.v]
        return (min(xs), min(ys), min(zs)), (max(xs), max(ys), max(zs))

    def text(self, name, header, scale=1.0, shift=(0.0, 0.0, 0.0)):
        lines = ["# Generated by dev-env-utils/scripts/gen_mast_arm_angled.py -- do not edit",
                 "# " + header, "mtllib %s" % MTL_NAME, "o %s" % name]
        for p in self.v:
            lines.append("v %.6f %.6f %.6f" % tuple((p[k] - shift[k]) * scale / 16.0
                                                    for k in range(3)))
        for t in self.vt:
            lines.append("vt %.6f %.6f" % t)
        for n in self.vn:
            lines.append("vn %.6f %.6f %.6f" % n)
        lines.append("usemtl %s" % MATERIAL)
        for tri in self.f:
            lines.append("f " + " ".join("%d/%d/%d" % i for i in tri))
        return "\n".join(lines) + "\n"


def emit_cylinder(mesh, a, b, r, sides=12):
    """A capped cylinder from a to b."""
    axis = vnorm(vsub(b, a))
    seed = (0.0, 0.0, 1.0) if abs(axis[2]) < 0.9 else (1.0, 0.0, 0.0)
    p = vnorm(vcross(axis, seed))
    q = vcross(axis, p)
    ra, rb, normals = [], [], []
    for i in range(sides):
        ang = 2.0 * math.pi * i / sides
        d = vadd(vmul(p, math.cos(ang)), vmul(q, math.sin(ang)))
        normals.append(d)
        ra.append(vadd(a, vmul(d, r)))
        rb.append(vadd(b, vmul(d, r)))
    for i in range(sides):
        j = (i + 1) % sides
        ua, ub = i / sides, (i + 1) / sides
        mesh.quad((ra[i], uv(ua, 0.0), normals[i]), (rb[i], uv(ua, r / 16.0), normals[i]),
                  (rb[j], uv(ub, r / 16.0), normals[j]), (ra[j], uv(ub, 0.0), normals[j]))
    cu = uv(0.5, 0.5)
    for (centre_pt, rng, n) in ((a, ra, vmul(axis, -1.0)), (b, rb, axis)):
        for i in range(sides):
            j = (i + 1) % sides
            mesh.tri([(centre_pt, cu, n), (rng[i], uv(0.3, 0.3), n), (rng[j], uv(0.7, 0.7), n)])


# --------------------------------------------------------------------------------------------
# The line
# --------------------------------------------------------------------------------------------

def column(r, n):
    """The column of row r (r >= 1 counted from the pole's row), in blocks of drift."""
    return math.ceil(r / n - 0.5 - 1e-12)


def offset(k, n):
    """The centreline's offset from its cell's centre at mid-row, in blocks, for row k mod N."""
    return k / n - column(k, n)


def centre_x(z, k, n, sgn):
    """The centreline's x at z, in the frame of a cell of row k (mod N)."""
    return 8.0 + sgn * (16.0 * offset(k, n) + (8.0 - z) / n)


def direction(n, sgn):
    """Unit vector along the arm, away from the pole."""
    return vnorm((sgn / n, 0.0, -1.0))


def frame(n, sgn):
    """(along, side, up): the tube's axis and two unit vectors square to it."""
    u = direction(n, sgn)
    up = (0.0, 1.0, 0.0)
    side = vnorm(vcross(u, up))
    return u, side, up


def ring_on_plane(z0, k, n, sgn):
    """The tube's rails where they cross the plane z = z0 (a row boundary): an ellipse, the
    same points the neighbouring cell's tube reaches from its side, so the two meet exactly."""
    u, side, up = frame(n, sgn)
    out = []
    for i in range(SIDES):
        a = 2.0 * math.pi * i / SIDES
        d = vadd(vmul(side, math.cos(a)), vmul(up, math.sin(a)))
        # the centreline point whose rail i lies on the plane
        w = z0 - R_TUBE * d[2]
        c = (centre_x(w, k, n, sgn), Y_AXIS, w)
        out.append((vadd(c, vmul(d, R_TUBE)), d))
    return out


def ring_square(zc, k, n, sgn):
    """The tube's ring square to its axis, centred on the centreline at z = zc."""
    u, side, up = frame(n, sgn)
    c = (centre_x(zc, k, n, sgn), Y_AXIS, zc)
    out = []
    for i in range(SIDES):
        a = 2.0 * math.pi * i / SIDES
        d = vadd(vmul(side, math.cos(a)), vmul(up, math.sin(a)))
        out.append((vadd(c, vmul(d, R_TUBE)), d))
    return out, c


def emit_tube(mesh, ra, rb, va, vb):
    for i in range(SIDES):
        j = (i + 1) % SIDES
        ua, ub = i / SIDES, (i + 1) / SIDES
        mesh.quad((ra[i][0], uv(ua, va), ra[i][1]), (rb[i][0], uv(ua, vb), rb[i][1]),
                  (rb[j][0], uv(ub, vb), rb[j][1]), (ra[j][0], uv(ub, va), ra[j][1]))


def emit_cap(mesh, rng, centre_pt, normal):
    cu = uv(0.5, 0.5)
    for i in range(SIDES):
        j = (i + 1) % SIDES
        ai = 2.0 * math.pi * i / SIDES
        aj = 2.0 * math.pi * j / SIDES
        mesh.tri([(centre_pt, cu, normal),
                  (rng[i][0], uv(0.5 + 0.4 * math.cos(ai), 0.5 + 0.4 * math.sin(ai)), normal),
                  (rng[j][0], uv(0.5 + 0.4 * math.cos(aj), 0.5 + 0.4 * math.sin(aj)), normal)])


# --------------------------------------------------------------------------------------------
# Slots
# --------------------------------------------------------------------------------------------

def slot_count(n):
    return 2 * n + 2 * len(POLE_FITS)


def slot_spec(slot, n):
    """(k, root, tip, fit) of a slot: N interior rows, N tips, then per pole fit the root and the
    root that is also the tip (an arm of one cell). fit indexes POLE_FITS (0 for a non-root)."""
    if slot < n:
        return slot, False, False, 0
    if slot < 2 * n:
        return slot - n, False, True, 0
    fit, tip = divmod(slot - 2 * n, 2)
    return 1 % n, True, tip == 1, fit


def bracket_planes(pole_r):
    """The z planes of the narrow-pole bracket in the root cell's frame: the pole's front skin,
    the plate's back and front, and where the tube is cut."""
    z_front = POLE_Z - pole_r
    z_plate_back = z_front - PLATE_GAP
    z_plate_front = z_plate_back - PLATE_T
    return z_front, z_plate_back, z_plate_front, z_plate_front + TUBE_INTO_PLATE


def emit_box(mesh, lo, hi):
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    faces = [
        ((x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (0.0, 0.0, -1.0)),
        ((x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (0.0, 0.0, 1.0)),
        ((x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0), (-1.0, 0.0, 0.0)),
        ((x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0), (1.0, 0.0, 0.0)),
        ((x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1), (0.0, -1.0, 0.0)),
        ((x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1), (0.0, 1.0, 0.0)),
    ]
    for a, b, c, d, n in faces:
        mesh.quad((a, uv(0.0, 0.0), n), (b, uv(0.3, 0.0), n), (c, uv(0.3, 0.3), n),
                  (d, uv(0.0, 0.3), n))


def emit_saddle_block(mesh, pole_r, y0, y1, z_front, segments=8):
    """Between the bracket plate and the pole: flat against the plate, its back an arc just
    inside the pole's skin, so it hugs the pole all the way across (gen_mast_arm_curves')."""
    half = 0.85 * pole_r
    r_arc = pole_r - SADDLE_BITE
    xs = [8.0 - half + 2.0 * half * k / segments for k in range(segments + 1)]
    back = [POLE_Z - math.sqrt(max(0.0, r_arc * r_arc - (x - 8.0) ** 2)) for x in xs]
    for k in range(segments):
        xa, xb, za, zb = xs[k], xs[k + 1], back[k], back[k + 1]
        for y, ny in ((y1, 1.0), (y0, -1.0)):
            n = (0.0, ny, 0.0)
            mesh.quad(((xa, y, z_front), uv(0.0, 0.0), n), ((xb, y, z_front), uv(0.1, 0.0), n),
                      ((xb, y, zb), uv(0.1, 0.1), n), ((xa, y, za), uv(0.0, 0.1), n))
        n = vnorm((8.0 - (xa + xb) / 2.0, 0.0, POLE_Z - (za + zb) / 2.0))
        mesh.quad(((xa, y0, za), uv(0.0, 0.0), n), ((xb, y0, zb), uv(0.1, 0.0), n),
                  ((xb, y1, zb), uv(0.1, 0.1), n), ((xa, y1, za), uv(0.0, 0.1), n))
    for x, z, n in ((xs[0], back[0], (-1.0, 0.0, 0.0)), (xs[-1], back[-1], (1.0, 0.0, 0.0))):
        mesh.quad(((x, y0, z_front), uv(0.0, 0.0), n), ((x, y0, z), uv(0.1, 0.0), n),
                  ((x, y1, z), uv(0.1, 0.1), n), ((x, y1, z_front), uv(0.0, 0.1), n))
    n = (0.0, 0.0, -1.0)
    mesh.quad(((xs[0], y0, z_front), uv(0.0, 0.0), n), ((xs[-1], y0, z_front), uv(0.1, 0.0), n),
              ((xs[-1], y1, z_front), uv(0.1, 0.1), n), ((xs[0], y1, z_front), uv(0.0, 0.1), n))


def emit_bracket(mesh, cut_ring, pole_r):
    """Plate, saddle block and straps for a root on a narrow pole. The plate is sized off the
    tube's own cut, PLATE_MARGIN past it all round, and centred on the pole."""
    _z_front, z_back, z_plate, _z_cut = bracket_planes(pole_r)
    half_w = round(max(abs(p[0][0] - 8.0) for p in cut_ring) + PLATE_MARGIN, 1)
    y0 = round(min(p[0][1] for p in cut_ring) - PLATE_MARGIN, 1)
    y1 = round(max(p[0][1] for p in cut_ring) + PLATE_MARGIN, 1)
    emit_box(mesh, (8.0 - half_w, y0, z_plate), (8.0 + half_w, y1, z_back))
    # The saddle block starts a fifth of a unit inside the plate so the two share no face.
    emit_saddle_block(mesh, pole_r, y0 + SADDLE_INSET, y1 - SADDLE_INSET, z_back - 0.2)
    for yc in (y0 + STRAP_INSET + STRAP_H / 2.0, y1 - STRAP_INSET - STRAP_H / 2.0):
        emit_cylinder(mesh, (8.0, yc - STRAP_H / 2.0, POLE_Z), (8.0, yc + STRAP_H / 2.0, POLE_Z),
                      pole_r + STRAP_STANDOFF, sides=16)


def cell_tube(slot, n, sgn):
    """One slot's tube mesh, and the stretch of centreline it draws as (z_start, z_end)."""
    k, root, tip, fit = slot_spec(slot, n)
    m = Mesh()
    u = direction(n, sgn)
    if root and fit > 0:
        # A narrow pole: the tube ends flat inside the bracket plate, which hides the cut.
        pole_r = POLE_FITS[fit][1]
        z_start = bracket_planes(pole_r)[3]
        ra = ring_on_plane(z_start, k, n, sgn)
        emit_bracket(m, ra, pole_r)
    elif root:
        ra, ca = ring_square(POLE_Z, k, n, sgn)
        emit_cap(m, ra, ca, vmul(u, -1.0))
        z_start = POLE_Z
    else:
        ra = ring_on_plane(16.0, k, n, sgn)
        z_start = 16.0
    if tip:
        rb, cb = ring_square(TIP_Z, k, n, sgn)
        emit_cap(m, rb, cb, u)
        z_end = TIP_Z
    else:
        rb = ring_on_plane(0.0, k, n, sgn)
        z_end = 0.0
    emit_tube(m, ra, rb, 0.0, (z_start - z_end) / abs(u[2]) / 16.0)
    return m, (z_start, z_end)


def emit_stub(mesh, slot, n, sgn, face_centre, face_normal):
    """One direction's mount hardware: a band at the point of the tube nearest the face's
    centre (the tube is rarely under the cell's middle), a bracket to the face and a plate lying
    flat on it. As the mast arm curves' (gen_mast_arm_curves.emit_stub)."""
    k = slot_spec(slot, n)[0]
    _m, (z_start, z_end) = cell_tube(slot, n, sgn)
    z_hi, z_lo = min(z_start, 16.0), max(z_end, 0.0)
    best = None
    for i in range(129):
        z = z_hi + (z_lo - z_hi) * i / 128.0
        pt = (centre_x(z, k, n, sgn), Y_AXIS, z)
        d = vlen(vsub(face_centre, pt))
        if best is None or d < best[0]:
            best = (d, pt)
    dist, anchor = best
    u = direction(n, sgn)
    half = vmul(u, BAND_LEN / 2.0)
    emit_cylinder(mesh, vsub(anchor, half), vadd(anchor, half), R_TUBE + BAND_MARGIN, sides=16)
    plate_inner = vadd(face_centre, vmul(face_normal, -PLATE_LEN))
    emit_cylinder(mesh, plate_inner, vadd(face_centre, vmul(face_normal, -INSET)), PLATE_R,
                  sides=8)
    if dist > R_TUBE + BAND_MARGIN + 1.0:
        to_face = vnorm(vsub(face_centre, anchor))
        emit_cylinder(mesh, vadd(anchor, vmul(to_face, R_TUBE - 0.6)), plate_inner, BRACKET_R)


def inventory_mesh(n):
    """Three rows of tube, capped both ends, for the item."""
    m = Mesh()
    sgn = 1.0
    u = direction(n, sgn)
    ra, ca = ring_square(16.0, 0, n, sgn)
    # the same line continued: centre_x for row 0 holds at any z
    rb, cb = ring_square(-32.0, 0, n, sgn)
    emit_cap(m, ra, ca, vmul(u, -1.0))
    emit_tube(m, ra, rb, 0.0, 3.0)
    emit_cap(m, rb, cb, u)
    return m


def check_continuity(n):
    """Each cell's exit ring, in world blocks, is the next cell's entry ring."""
    for sgn in (1.0, -1.0):
        for r in range(1, 3 * n + 1):
            k, k2 = r % n, (r + 1) % n
            cx = sgn * column(r, n) * 16.0
            cx2 = sgn * column(r + 1, n) * 16.0
            ex = ring_on_plane(0.0, k, n, sgn)
            en = ring_on_plane(16.0, k2, n, sgn)
            for (p, _), (q, _) in zip(ex, en):
                a = (p[0] + cx, p[1], p[2] - 16.0 * r)
                b = (q[0] + cx2, q[1], q[2] - 16.0 * (r + 1))
                if vlen(vsub(a, b)) > 1e-6:
                    raise AssertionError("1:%d row %d does not meet row %d: %s vs %s"
                                         % (n, r, r + 1, a, b))
            if abs(offset(k, n)) > 0.5 + 1e-9 or offset(k, n) <= -0.5 + 1e-9:
                raise AssertionError("1:%d row %d offset %.3f out of (-0.5, 0.5]"
                                     % (n, r, offset(k, n)))
        # the root's line passes through the pole's axis
        x = centre_x(POLE_Z, 1 % n, n, sgn)
        if abs(x - 8.0) > 1e-9:
            raise AssertionError("1:%d misses the pole axis by %.4f" % (n, x - 8.0))


# --------------------------------------------------------------------------------------------
# Outputs
# --------------------------------------------------------------------------------------------

def registry(slope_id, color_id):
    return "%s%s%s" % (REGISTRY_PREFIX, slope_id, color_id)


def cell_model(slope_id, slot, mirrored):
    return "%s_%s_s%d%s.obj" % (PREFIX, slope_id, slot, "_m" if mirrored else "")


class StubPool:
    """Mount hardware meshes, one file per distinct mesh."""

    def __init__(self):
        self.meshes, self.by_text = [], {}

    def add(self, mesh):
        key = mesh.text("x", "x")
        if key not in self.by_text:
            self.by_text[key] = len(self.meshes)
            self.meshes.append(mesh)
        return "%s_stub_%d.obj" % (PREFIX, self.by_text[key])


def build(slope_id, n, pool):
    """Per mirror, per slot: (model file, mesh, box, rail, [stub file per direction])."""
    check_continuity(n)
    out = {}
    for mirrored in (False, True):
        sgn = -1.0 if mirrored else 1.0
        slots = []
        for slot in range(slot_count(n)):
            mesh, (z_start, z_end) = cell_tube(slot, n, sgn)
            k = slot_spec(slot, n)[0]
            lo, hi = mesh.bounds()
            box = tuple(min(1.0, max(0.0, v / 16.0)) for v in (lo + hi))
            z_hi, z_lo = min(z_start, 16.0), max(z_end, 0.0)
            rail = (centre_x(z_hi, k, n, sgn), Y_AXIS, z_hi,
                    centre_x(z_lo, k, n, sgn), Y_AXIS, z_lo, R_TUBE)
            stubs = []
            for (_name, face_centre, face_normal) in DIRECTIONS:
                sm = Mesh()
                emit_stub(sm, slot, n, sgn, face_centre, face_normal)
                stubs.append(pool.add(sm))
            slots.append((cell_model(slope_id, slot, mirrored), mesh, box, rail, stubs))
        out[mirrored] = slots
    return out


def location(model_file, texture):
    return forge_multipart.obj_location("%s/%s" % (MODEL_PREFIX, model_file),
                                        {"flip-v": True}, {"#" + MATERIAL: texture})


FACINGS = [("north", 0), ("east", 90), ("south", 180), ("west", 270)]


def blockstate(slope_id, n, built, texture):
    """Multipart: facing x mirror x shape, shape = slot * 16 + mount mask (as the curves pack
    it). Built straight from the parts table: each cell model and each stub a rule."""
    shapes = [str(v) for v in range(slot_count(n) * 16)]
    props = {"facing": [f for f, _ in FACINGS], "mirror": ["false", "true"], "shape": shapes}
    table = {}
    for facing, y in FACINGS:
        for mirror in ("false", "true"):
            slots = built[mirror == "true"]
            for shape in shapes:
                slot, mask = divmod(int(shape), 16)
                model_file, _m, _b, _r, stubs = slots[slot]
                parts = [(location(model_file, texture), 0, y)]
                for bit in range(len(DIRECTIONS)):
                    if mask & (1 << bit):
                        parts.append((location(stubs[bit], texture), 0, y))
                table[(("facing", facing), ("mirror", mirror), ("shape", shape))] = parts
    inv = forge_multipart.obj_location("%s/%s_%s_inv.obj" % (MODEL_PREFIX, PREFIX, slope_id),
                                       {"flip-v": True}, {"#" + MATERIAL: texture},
                                       "forge:default-block")
    return forge_multipart.obj_multipart(props, table, inv)


def inventory_text(slope_id, n):
    m = inventory_mesh(n)
    lo, hi = m.bounds()
    span = max(hi[k] - lo[k] for k in range(3))
    shift = tuple(lo[k] - (span - (hi[k] - lo[k])) / 2.0 for k in range(3))
    return m.text("%s_%s_inv" % (PREFIX, slope_id), "1:%d angled mast arm, inventory icon" % n,
                  scale=16.0 / span, shift=shift)


def java_enum(entries):
    body = []
    for i, (slope_id, n, label, built) in enumerate(entries):
        boxes = ",\n          ".join("{%s}" % ", ".join("%.5fD" % v for v in s[2])
                                     for s in built[False])
        rails = ",\n          ".join("{%s}" % ", ".join("%.4fF" % v for v in s[3])
                                     for s in built[False])
        term = "," if i < len(entries) - 1 else ";"
        body.append(
            "  /**\n"
            "   * %s: one block of drift for every %d of run, %.1f degrees off the grid.\n"
            "   */\n"
            "  S%s(%d,\n"
            "      new double[][]{%s},\n"
            "      new float[][]{%s})%s"
            % (label, n, math.degrees(math.atan2(1.0, n)), slope_id.upper(), n, boxes, rails,
               term))
    return '''package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmPoleFit;

/**
 * The slopes of the angled signal mast arms, and each cell's measured hitbox and tube.
 *
 * <p><b>Generated by {@code dev-env-utils/scripts/gen_mast_arm_angled.py}. Do not edit by
 * hand.</b> The slot packing, the hitboxes and the rails here are those the generator built the
 * OBJ cells from, so the block and its models cannot disagree.
 *
 * <p>A slope of 1:N repeats every N rows. Row {@code r} of an arm (its cell index plus one: the
 * pole stands in row 0) is in column {@link #column(int)} along the drift, and its geometry is
 * slot {@code r mod N}, or a tip, root or one-cell slot (see {@link #slot}); a root's slot also
 * depends on the width of the pole behind it ({@link CsmPoleFit}). The line passes
 * through the pole's axis, not the road paint's phase: at 1:2, 1:4 and 1:8 the paint's line
 * cannot pass through a cell's centre, and an arm in it would poke out of the pole's side.
 *
 * <p>Boxes and rails are for the arm facing north and drifting toward +X (model east), in the
 * cell's own block; a mirrored arm reflects x about the block's centre.
 */
public enum AngledMastArmProfile {

%(body)s

  private final int n;
  private final double[][] boxes;
  private final float[][] rails;

  AngledMastArmProfile(int n, double[][] boxes, float[][] rails) {
    this.n = n;
    this.boxes = boxes;
    this.rails = rails;
  }

  /**
   * How many blocks of run the arm covers for one block of drift.
   *
   * @return N of the slope 1:N
   */
  public int getRun() {
    return n;
  }

  /**
   * How many geometry slots one drift direction has: N interior rows, N tips, and for each
   * {@link CsmPoleFit} the root and a root that is also its tip.
   *
   * @return the slot count
   */
  public int getSlotCount() {
    return 2 * n + 2 * CsmPoleFit.values().length;
  }

  /**
   * How many {@code shape} values the blockstate has: one per slot per mount mask.
   *
   * @return the shape count
   */
  public int getShapeCount() {
    return getSlotCount() * MastArmCurveProfile.SHAPE_STRIDE;
  }

  /**
   * The column of a cell, in blocks along the drift from the pole's column.
   *
   * @param cell the cell index, 0 being the root beside the pole
   *
   * @return the column offset
   */
  public int column(int cell) {
    // ceil((cell + 1) / N - 1/2), in integers: ceil(a / b) with a = 2(cell + 1) - N, b = 2N
    int a = 2 * (cell + 1) - n;
    int b = 2 * n;
    return Math.floorDiv(a + b - 1, b);
  }

  /**
   * The geometry slot of a cell.
   *
   * @param cell the cell index, 0 being the root beside the pole
   * @param tip  whether no cell follows it
   * @param fit  the pole behind the root, which picks how it joins the pole (ignored for any
   *             other cell): the large pole hides the tube's end, a narrower one gets a bracket
   *
   * @return the slot
   */
  public int slot(int cell, boolean tip, CsmPoleFit fit) {
    if (cell == 0) {
      return 2 * n + 2 * fit.ordinal() + (tip ? 1 : 0);
    }
    int k = (cell + 1) %% n;
    return tip ? n + k : k;
  }

  /**
   * A slot's tube extent inside its block, {@code {minX, minY, minZ, maxX, maxY, maxZ}} in 0..1,
   * facing north and drifting east.
   *
   * @param slot the slot
   *
   * @return the box; callers must not mutate it
   */
  public double[] getBox(int slot) {
    return boxes[slot];
  }

  /**
   * A slot's stretch of tube centreline inside its block, {@code {x0, y0, z0, x1, y1, z1, r}} in
   * sixteenths, facing north and drifting east, from the pole's side outward.
   *
   * @param slot the slot
   *
   * @return the rail; callers must not mutate it
   */
  public float[] getRail(int slot) {
    return rails[slot];
  }
}
''' % {"body": "\n".join(body)}


def mtl_text():
    return ("# Generated by dev-env-utils/scripts/gen_mast_arm_angled.py -- do not edit\n"
            "# One material: every colour's blockstate overrides #body.\n"
            "newmtl %s\nmap_Kd %s\n" % (MATERIAL, COLORS[0][1]))


def outputs():
    files = {("asset", MODEL_REL + "/" + MTL_NAME): mtl_text()}
    pool = StubPool()
    entries = []
    for slope_id, n, label in SLOPES:
        built = build(slope_id, n, pool)
        for mirrored, slots in built.items():
            for slot, (model_file, mesh, _box, _rail, _stubs) in enumerate(slots):
                k, root, tip, fit = slot_spec(slot, n)
                files[("asset", MODEL_REL + "/" + model_file)] = mesh.text(
                    model_file[:-4], "1:%d, row %d mod %d%s%s%s" % (
                        n, k, n, ", root on a %s pole" % POLE_FITS[fit][0] if root else "",
                        ", tip" if tip else "", ", mirrored" if mirrored else ""))
        files[("asset", MODEL_REL + "/%s_%s_inv.obj" % (PREFIX, slope_id))] = inventory_text(
            slope_id, n)
        for color_id, texture, _clabel in COLORS:
            files[("asset", "blockstates/%s.json" % registry(slope_id, color_id))] = json.dumps(
                blockstate(slope_id, n, built, texture), indent=1) + "\n"
        entries.append((slope_id, n, label, built))
    for i, m in enumerate(pool.meshes):
        files[("asset", MODEL_REL + "/%s_stub_%d.obj" % (PREFIX, i))] = m.text(
            "%s_stub_%d" % (PREFIX, i), "mount hardware")
    files[("java", "trafficaccessories/AngledMastArmProfile.java")] = java_enum(entries)
    return files


def path_of(kind, rel):
    if kind == "asset":
        return layout.asset_for_write(OWNER, rel)
    return layout.source_for_write(OWNER, rel)


def fragments():
    for slope_id, n, label in SLOPES:
        for color_id, _t, _c in COLORS:
            print('    initTabBlock(new BlockTrafficPoleMastArmAngled("%s", '
                  'AngledMastArmProfile.S%s));' % (registry(slope_id, color_id), slope_id.upper()))
    for slope_id, n, label in SLOPES:
        for color_id, _t, clabel in COLORS:
            print("tile.%s.name=%s Angled Mast Arm %s (%.1f\u00b0)"
                  % (registry(slope_id, color_id), clabel, label,
                     math.degrees(math.atan2(1.0, n))))


def main(argv):
    if "--fragments" in argv:
        fragments()
        return 0
    files = outputs()
    check = "--check" in argv
    model_dir = os.path.dirname(path_of("asset", MODEL_REL + "/" + MTL_NAME))
    bs_dir = os.path.dirname(path_of("asset", "blockstates/x.json"))
    owned = {os.path.normcase(os.path.abspath(path_of(k, r))) for k, r in files}
    stale = [os.path.join(model_dir, f) for f in os.listdir(model_dir) if f.startswith(PREFIX)]
    stale += [os.path.join(bs_dir, f) for f in os.listdir(bs_dir)
              if f.startswith(REGISTRY_PREFIX)]
    stale = [p for p in stale if os.path.normcase(os.path.abspath(p)) not in owned]
    drift = []
    for (kind, rel), text in files.items():
        path = path_of(kind, rel)
        data = text.encode("utf-8")
        if check:
            if not os.path.exists(path):
                drift.append(rel)
            else:
                with open(path, "rb") as fh:
                    if fh.read().replace(b"\r\n", b"\n") != data:
                        drift.append(rel)
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as fh:
            fh.write(data)
    if check:
        if drift or stale:
            for rel in drift:
                print("out of date: %s" % rel)
            for p in stale:
                print("stale: %s" % p)
            return 1
        print("gen_mast_arm_angled: %d files up to date" % len(files))
        return 0
    for p in stale:
        os.remove(p)
    print("gen_mast_arm_angled: wrote %d files (%d stale removed)" % (len(files), len(stale)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
