#!/usr/bin/env python3
"""
Generates the truss signal mast arms (GitHub #99): the two-chord signal arms of Massachusetts, New
Hampshire and New Jersey, where a monotube mast arm would be used elsewhere.

WHAT A TRUSS SIGNAL ARM IS
--------------------------
Two pipes leave the pole one above the other and meet at the tip, with a few vertical struts
between them. The whole arm is the truss: there is no upsweep handing off to a horizontal arm, so
one block places the entire arm, pole to tip. Three shapes, from the requester's photos:

  level     the top chord is straight and level, the bottom chord climbs from lower on the pole to
            meet it at the tip (Boston, MassDOT). Every signal head sits at one height.
  sloped    both chords climb away from the pole and converge at the tip (New Jersey).
  diagonal  a level-top arm that leaves the pole at 45 degrees in plan, across the corner of an
            intersection, on the same lattice as the angled thin traffic pole
            (`trafficpolehorizontalangle*`): one cell per diagonal step.

THE NEW YORK CITY ARM
---------------------
The same script writes a second family, the guyed signal arm of New York City (`nycsignalarm*`,
NycSignalArmProfile): one tapered pipe that leaves a clamp low on the pole steeply, eases to a
shallow climb and carries the signal head hanging from its tip, held up by two thin guy rods that
run from the ends of a crossbar higher on the pole, wider than the pole, in to the tip fitting. Regular and diagonal, in brown, galvanized
and black. It is the truss arm's machinery with different members: the rods are where a level
truss's top chord is (so the block is placed at their height, the height the head hangs from), the
pipe is where the bottom chord is, and the pipe's bend is a few straight members joined by shared
mitre rings. Only the pipe takes mount hardware and street name sign hangers; the rods are too
thin to hold anything. The tip stops just past the middle of the last cell, so a wire mount under
that cell hangs a head from the very end.

HOW IT IS BUILT
---------------
The mast arm curves' way (MAST_ARM_CURVE_SYSTEM.md): one real block per cell the arm passes
through, all placed or none, the cell index in a tile entity, and the cell list and hitboxes
generated together with the geometry. The block is BlockTrafficPoleMastArmCurve, driven through
ICurvedArmProfile by the enum this script writes (TrussSignalArmProfile).

Every member is a straight pipe, so a member is cut only where it crosses a cell boundary: one
band per member per cell, which is why a 12 block arm is a few hundred triangles.

THE POLE JOINT
--------------
Both chords are narrower than every CSM pole, so each is saddle-cut against the pole's own
cylinder, once per CsmPoleFit (LARGE 6, THIN 4, PEDESTAL 3), and wears a clamp collar round the
pole there. Only the two cells holding a chord's pole end differ between fits.

A diagonal arm's pole is not behind its first cell but diagonally behind it, and its first cell is
diagonal to the pole, where nothing can be clicked. So a diagonal arm is placed against a pole's
face like everything else, and the block then moves itself one step to the right: placed on the
north face it reaches north-east, on the east face south-east, and so on round. The profile says
so by giving cell 0 a non-zero offset and by `getPoleOffset`.

MOUNT HARDWARE
--------------
A signal head, sign or camera against a cell grows a band, a bracket and a face plate toward it,
as on a pole and on the mast arm curves. Which sides a cell can grow hardware on is per cell (a
side that is another cell of the same arm never can), so the `shape` property is packed per cell:
`base[cell] + fit * 2^n + mask`, where the mask holds only that cell's own sides. That keeps the
block state count to what the arm can actually show. A stub hangs off whichever chord is nearest
the face it reaches, so a sign under the arm hangs from the bottom chord.

OUTPUT
------
  models/block/trafficaccessories/shared_models/trusssignalarm_<id>_c<n>.obj        one per cell
  models/block/trafficaccessories/shared_models/trusssignalarm_<id>_c<n>_<fit>.obj  pole-joint cells
  models/block/trafficaccessories/shared_models/trusssignalarm_stub_<n>.obj         mount hardware,
                                                       shared wherever two cells' stubs agree
  models/block/trafficaccessories/shared_models/trusssignalarm_<id>_inv.obj         inventory icon
  models/block/trafficaccessories/shared_models/trusssignalarm.mtl
  blockstates/trusssignalarm<id><finish>.json
  src/main/java/.../trafficaccessories/TrussSignalArmProfile.java                    (generated enum)
and the same set as nycsignalarm_*, blockstates/nycsignalarm<id><finish>.json and
NycSignalArmProfile.java for the New York City arms (they share the truss arms' .mtl), plus
  textures/blocks/trafficsignals/shared_textures/metal_brown.png      the brown finish, tinted from
                                                                      metal_silver

Run:  python dev-env-utils/scripts/gen_truss_signal_arms.py [--check] [--fragments]
"""

import io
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
TEXTURE_REL = "textures/blocks/trafficsignals/shared_textures"
MTL_NAME = "trusssignalarm.mtl"
MATERIAL = "body"

# (finish id, texture, label). Galvanized steel is the pole family's "unpainted" texture.
FINISHES = [
    ("galvanized", "csm:blocks/trafficsignals/shared_textures/metal_white", "Galvanized"),
    ("silver", "csm:blocks/trafficsignals/shared_textures/metal_silver", "Silver"),
    ("black", "csm:blocks/trafficsignals/shared_textures/metal_black", "Black"),
]

INSET = 0.01                # keeps the tip cap off the block boundary plane
CHORD_SIDES = 10
STRUT_SIDES = 6

# The pole in the placement frame: centred on the block behind the placed one, axis at x 8, z 24.
POLE_X, POLE_Z = 8.0, 24.0
# CsmPoleFit's order and radii; the ordinal is what the shape slot is computed from.
FITS = [("large", 6.0), ("thin", 4.0), ("pedestal", 3.0)]

# Pipe radii (px). The top chord is the one signal heads clamp to.
R_TOP, R_LOW, R_STRUT = 2.6, 2.1, 1.25
# How far below the top chord the bottom chord leaves the pole (px, centre to centre).
DEPTH_LEVEL = 20.0
DEPTH_SLOPED = 22.0
# Where the bottom chord ends, measured below the top chord's centre: far enough inside the top
# chord that its end cap is buried.
WELD_DROP = 0.4
# The top chord's height in its row. Level arms sit centred, as `trafficpolehorizontal` does, so a
# signal head against one lines up as it does on a monotube arm.
Y_LEVEL = 8.0
# A sloped arm starts a pixel low so that no chord crosses a row and a column boundary at once.
Y_SLOPED = 7.0

COLLAR_STANDOFF = 0.55      # the clamp collar's radius beyond the pole's
COLLAR_MARGIN = 0.9         # the collar reaches this far above and below the chord it holds
COLLAR_SIDES = 14

# Mount directions, in bit order. (name, {along, up, side} of the neighbour, face centre, normal).
# The first four are MastArmCurveProfile's MOUNT_* bits, in its order.
DIRECTIONS = [
    ("down", (0, -1, 0), (8.0, 0.0, 8.0), (0.0, -1.0, 0.0)),
    ("up", (0, 1, 0), (8.0, 16.0, 8.0), (0.0, 1.0, 0.0)),
    ("east", (0, 0, 1), (16.0, 8.0, 8.0), (1.0, 0.0, 0.0)),
    ("west", (0, 0, -1), (0.0, 8.0, 8.0), (-1.0, 0.0, 0.0)),
    ("ahead", (1, 0, 0), (8.0, 8.0, 0.0), (0.0, 0.0, -1.0)),
    ("back", (-1, 0, 0), (8.0, 8.0, 16.0), (0.0, 0.0, 1.0)),
]
BAND_MARGIN = 0.7           # how far the clamp band stands off the pipe it grips
BAND_LEN = 2.6
BRACKET_R = 1.2
PLATE_R = 2.8
PLATE_LEN = 1.0

# (id, kind, size, label). `size` is the run in blocks, or the diagonal steps.
CATALOGUE = [
    ("level6", "level", 6, "Truss Signal Mast Arm, Level Top, 6 Blocks"),
    ("level8", "level", 8, "Truss Signal Mast Arm, Level Top, 8 Blocks"),
    ("level10", "level", 10, "Truss Signal Mast Arm, Level Top, 10 Blocks"),
    ("level12", "level", 12, "Truss Signal Mast Arm, Level Top, 12 Blocks"),
    ("sloped8", "sloped", 8, "Truss Signal Mast Arm, Sloped, 8 Blocks"),
    ("sloped12", "sloped", 12, "Truss Signal Mast Arm, Sloped, 12 Blocks"),
    ("diagonal5", "diagonal", 5, "Truss Signal Mast Arm, Diagonal, 5 Blocks"),
    ("diagonal8", "diagonal", 8, "Truss Signal Mast Arm, Diagonal, 8 Blocks"),
    # The long arms (#382) come last so the shared stub meshes the earlier arms number keep their
    # numbers; the creative tab orders them by length all the same.
    ("level16", "level", 16, "Truss Signal Mast Arm, Level Top, 16 Blocks"),
    ("level20", "level", 20, "Truss Signal Mast Arm, Level Top, 20 Blocks"),
    ("level24", "level", 24, "Truss Signal Mast Arm, Level Top, 24 Blocks"),
    ("sloped16", "sloped", 16, "Truss Signal Mast Arm, Sloped, 16 Blocks"),
    ("sloped20", "sloped", 20, "Truss Signal Mast Arm, Sloped, 20 Blocks"),
    ("sloped24", "sloped", 24, "Truss Signal Mast Arm, Sloped, 24 Blocks"),
]
# A sloped arm's rise over its run, in blocks: about 7 to 9 degrees, as the New Jersey arms climb.
SLOPED_RISE = {8: 1.0, 12: 2.0, 16: 2.5, 20: 3.0, 24: 3.5}
# The truss's depth at the pole, top chord to bottom, in px. Up to 12 blocks every arm keeps the
# depth it always had; the long arms (#382: 40-75 ft arterial arms) are deeper at the pole, as the
# real ones are, and still converge to the tip.
LONG_DEPTH = {16: 4.0, 20: 8.0, 24: 12.0}


def depth_of(kind, size):
    base = DEPTH_SLOPED if kind == "sloped" else DEPTH_LEVEL
    return base + LONG_DEPTH.get(size, 0.0)

# ---- the New York City guyed arm
BROWN = "metal_brown"
BROWN_FROM = "metal_silver"
BROWN_RGB = (84, 54, 40)    # the city's street furniture brown
NYC_FINISHES = [
    ("brown", "csm:blocks/trafficsignals/shared_textures/" + BROWN, "Brown"),
    ("galvanized", "csm:blocks/trafficsignals/shared_textures/metal_white", "Galvanized"),
    ("black", "csm:blocks/trafficsignals/shared_textures/metal_black", "Black"),
]
NYC_CATALOGUE = [
    ("regular4", "guyed", 4, "NYC Signal Mast Arm, 4 Blocks"),
    ("regular6", "guyed", 6, "NYC Signal Mast Arm, 6 Blocks"),
    ("regular8", "guyed", 8, "NYC Signal Mast Arm, 8 Blocks"),
    ("diagonal4", "guyeddiagonal", 4, "NYC Signal Mast Arm, Diagonal, 4 Blocks"),
    ("diagonal6", "guyeddiagonal", 6, "NYC Signal Mast Arm, Diagonal, 6 Blocks"),
    ("diagonal8", "guyeddiagonal", 8, "NYC Signal Mast Arm, Diagonal, 8 Blocks"),
    ("diagonal12", "guyeddiagonal", 12, "NYC Signal Mast Arm, Diagonal, 12 Blocks"),
]
# Where the pipe's centreline meets the pole's axis (px; the placed row is 0..16, so -12 is one
# block down and -24 two). Chosen so the clamp collar stays inside one row of the pole and the
# pipe climbs 13 to 16 degrees overall.
GUYED_FOOT = {("guyed", 4): -12.0, ("guyed", 6): -24.0, ("guyed", 8): -27.0,
              ("guyeddiagonal", 4): -23.0, ("guyeddiagonal", 6): -27.0,
              # The longer diagonals start lower, so they still climb about 13 degrees.
              ("guyeddiagonal", 8): -40.0, ("guyeddiagonal", 12): -59.0}
GUYED_TIP_Y = 5.0           # the pipe's centre at the tip
GUYED_TIP_PAST = 3.5        # how far past the middle of the last cell the tip is
GUYED_R_BUTT, GUYED_R_TIP = 2.8, 1.9
# The bend: the slope falls evenly from three times the shaft's slope to the shaft's slope over
# this much reach, as straight members between these stations (px from the pole's axis). The
# stations stay clear of every cell boundary of both the regular and the diagonal arm.
GUYED_BEND = 36.0
GUYED_STATIONS = [0.0, 11.0, 19.5, 28.0, 36.0]
GUYED_FITTING_R, GUYED_FITTING_LEN = 2.8, 2.8
GUYED_ROD_R = 0.5
GUYED_ROD_Y = 9.5           # the rods' height at the pole
# Half the gap between the rods, at the pole and at the tip. At the pole they stand well outside
# the pole, on the ends of a crossbar a block and a half long, as the city's do; the same crossbar
# on every pole, so the rods are one model whatever the pole. The crossbar and the rods' first
# pixels overhang the blocks either side of the arm, and stay in the arm's own cells all the same.
GUYED_ROD_SPREAD = (11.2, 1.2)
GUYED_BAR_R = 0.9
GUYED_BAR_HALF = 12.0       # the crossbar's reach each side of the pole's axis
GUYED_ROD_BAND = 0.9        # stands in for a chord radius: the crossbar's pole band is this + margin tall

# One family per generated enum: (file and registry prefix, enum, finishes, catalogue, javadoc).
FAMILIES = [
    {"prefix": "trusssignalarm", "java": "TrussSignalArmProfile", "finishes": FINISHES,
     "catalogue": CATALOGUE,
     "doc": " * The truss signal mast arms (level top, sloped, and diagonal across a corner), and "
            "the exact\n * block cells each one occupies."},
    {"prefix": "nycsignalarm", "java": "NycSignalArmProfile", "finishes": NYC_FINISHES,
     "catalogue": NYC_CATALOGUE,
     "doc": " * The New York City guyed signal mast arms (a tapered pipe under two guy rods, "
            "regular and\n * diagonal across a corner), and the exact block cells each one "
            "occupies."},
]
DIAGONAL_KINDS = ("diagonal", "guyeddiagonal")
GUYED_KINDS = ("guyed", "guyeddiagonal")


# --------------------------------------------------------------------------- vectors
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


def lerp(a, b, u):
    return (a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u)


# --------------------------------------------------------------------------- mesh
class Mesh:
    def __init__(self):
        self.v, self.vt, self.vn, self.f = [], [], [], []
        self._i = [{}, {}, {}]

    def _add(self, k, store, item):
        key = tuple(round(c, 6) for c in item)
        if key not in self._i[k]:
            store.append(item)
            self._i[k][key] = len(store)
        return self._i[k][key]

    def tri(self, a, b, c, outward):
        """A triangle wound to face `outward`: (position, uv, normal) per corner. Every face here
        has an obvious outward side, and none is worth reasoning about winding by hand."""
        cr = vcross(vsub(b[0], a[0]), vsub(c[0], a[0]))
        if vlen(cr) < 1e-9:
            return
        if vdot(cr, outward) < 0.0:
            b, c = c, b
        self.f.append([(self._add(0, self.v, p), self._add(1, self.vt, t), self._add(2, self.vn, n))
                       for p, t, n in (a, b, c)])

    def empty(self):
        return not self.f

    def key(self):
        return (tuple(tuple(round(c, 5) for c in p) for p in self.v), tuple(map(tuple, self.f)))

    def same_as(self, other):
        return self.key() == other.key()

    def bounds(self):
        return ([min(p[k] for p in self.v) for k in range(3)],
                [max(p[k] for p in self.v) for k in range(3)])

    def moved(self, shift):
        m = Mesh()
        m.v = [vadd(p, shift) for p in self.v]
        m.vt, m.vn = list(self.vt), list(self.vn)
        m.f = [list(t) for t in self.f]
        m._i = [{}, {}, {}]
        return m

    def append(self, other):
        base, tbase, nbase = len(self.v), len(self.vt), len(self.vn)
        self.v += other.v
        self.vt += other.vt
        self.vn += other.vn
        self.f += [[(a + base, b + tbase, c + nbase) for a, b, c in t] for t in other.f]

    def text(self, name, header, scale=1.0, shift=(0.0, 0.0, 0.0)):
        out = io.StringIO()
        out.write("# Generated by dev-env-utils/scripts/gen_truss_signal_arms.py -- do not edit\n")
        out.write("# %s\nmtllib %s\no %s\n" % (header, MTL_NAME, name))
        for p in self.v:
            out.write("v %.6f %.6f %.6f\n" % tuple((p[k] - shift[k]) * scale / 16.0 for k in range(3)))
        for t in self.vt:
            out.write("vt %.6f %.6f\n" % t)
        for n in self.vn:
            out.write("vn %.6f %.6f %.6f\n" % n)
        out.write("usemtl %s\n" % MATERIAL)
        for t in self.f:
            out.write("f %s\n" % " ".join("%d/%d/%d" % i for i in t))
        return out.getvalue()


def pingpong(x):
    x = x % 2.0
    return x if x <= 1.0 else 2.0 - x


def uv(u, v):
    """Into the sprite's middle half, mirrored: a UV never leaves the sprite (an atlas does not
    tile) and never touches its border, where mip levels bleed."""
    return (0.25 + 0.5 * pingpong(u), 1.0 - (0.25 + 0.5 * pingpong(v)))


def band(mesh, ra, rb, va, vb):
    """The strip between two rings of (position, normal)."""
    n = len(ra)
    for i in range(n):
        j = (i + 1) % n
        ua, ub = i / n, (i + 1) / n
        a, b, c, d = ra[i], ra[j], rb[j], rb[i]
        out = vadd(a[1], b[1])
        mesh.tri((a[0], uv(ua, va), a[1]), (d[0], uv(ua, vb), d[1]), (c[0], uv(ub, vb), c[1]), out)
        mesh.tri((a[0], uv(ua, va), a[1]), (c[0], uv(ub, vb), c[1]), (b[0], uv(ub, va), b[1]), out)


def cap(mesh, rng, outward):
    """A fan closing a ring, facing `outward`."""
    n = len(rng)
    cen = tuple(sum(p[0][k] for p in rng) / n for k in range(3))
    for i in range(n):
        j = (i + 1) % n
        mesh.tri((cen, uv(0.5, 0.5), outward), (rng[i][0], uv(0.2, 0.3), outward),
                 (rng[j][0], uv(0.8, 0.3), outward), outward)


def frame(axis):
    """Two unit vectors square to `axis` and to each other."""
    if abs(axis[1]) < 0.99:
        side = vnorm(vcross(axis, (0.0, 1.0, 0.0)))
    else:
        side = (1.0, 0.0, 0.0)
    return side, vcross(side, axis)


def ring_at(centre, axis, r, sides):
    side, up = frame(axis)
    out = []
    for i in range(sides):
        a = 2.0 * math.pi * i / sides
        d = vadd(vmul(side, math.cos(a)), vmul(up, math.sin(a)))
        out.append((vadd(centre, vmul(d, r)), d))
    return out


def cylinder(mesh, a, b, r, sides, caps=(True, True)):
    axis = vnorm(vsub(b, a))
    ra, rb = ring_at(a, axis, r, sides), ring_at(b, axis, r, sides)
    band(mesh, ra, rb, 0.0, vlen(vsub(b, a)) / 16.0)
    if caps[0]:
        cap(mesh, ra, vmul(axis, -1.0))
    if caps[1]:
        cap(mesh, rb, axis)


# --------------------------------------------------------------------------- members
def diagonal_q(p):
    """How many diagonal steps from the pole's axis a point is, measured along the diagonal."""
    return ((p[0] - POLE_X) - (p[2] - POLE_Z)) / 32.0


class Member:
    """A straight pipe from `a` to `b` (px, placement frame). `pole`: `a` is inside the pole and
    the pipe is cut where it leaves the pole's skin. `chord`: mount hardware may clamp to it.
    `r_b`: the radius at `b`, for a tapered pipe. `collar_r`: the chord radius its pole collar is
    sized for, False for none. `ring_a`, `ring_b`: a ring shared with the member it joins at that
    end (a mitre), in place of a square end and its cap."""

    def __init__(self, a, b, r, sides, pole=False, chord=False, r_b=None, collar_r=None,
                 ring_a=None, ring_b=None):
        self.a, self.b, self.r, self.sides, self.pole, self.chord = a, b, r, sides, pole, chord
        self.r_b = r if r_b is None else r_b
        self.collar_r = r if collar_r is None else collar_r
        self.ring_a, self.ring_b = ring_a, ring_b
        self.axis = vnorm(vsub(b, a))
        self.length = vlen(vsub(b, a))

    def centre(self, u):
        return lerp(self.a, self.b, u)

    def radius(self, u):
        return self.r + (self.r_b - self.r) * u

    def ring(self, u):
        return ring_at(self.centre(u), self.axis, self.radius(u), self.sides)

    def crossings(self, kind=None):
        """Every u in (0, 1) where the centreline crosses a cell boundary, merged where it crosses
        two at once (a diagonal arm crosses x and z together at every step)."""
        us = []
        if kind == "guyeddiagonal":
            # A guy rod runs beside the diagonal, so it is cut where it passes from one diagonal
            # step to the next, not where it happens to cross the world's grid.
            qa, qb = diagonal_q(self.a), diagonal_q(self.b)
            if abs(qb - qa) > 1e-9:
                lo, hi = sorted((qa, qb))
                m = max(1, math.ceil(lo - 0.5 - 1e-9))
                while m + 0.5 < hi - 1e-9:
                    u = (m + 0.5 - qa) / (qb - qa)
                    if 1e-6 < u < 1.0 - 1e-6:
                        us.append(u)
                    m += 1
        # A regular guyed arm's crossbar and rods overhang sideways without leaving its cells.
        for k in ((1,) if kind == "guyeddiagonal" else (1, 2) if kind == "guyed" else range(3)):
            lo, hi = sorted((self.a[k], self.b[k]))
            if hi - lo < 1e-9:
                continue
            m = math.ceil(lo / 16.0 - 1e-9)
            while 16.0 * m < hi - 1e-9:
                u = (16.0 * m - self.a[k]) / (self.b[k] - self.a[k])
                if 1e-6 < u < 1.0 - 1e-6:
                    us.append(u)
                m += 1
        us.sort()
        out = []
        for u in us:
            if not out or (u - out[-1]) * self.length > 1e-3:
                out.append(u)
        return out


def pole_cut(member, pole_r):
    """Each rail's point on the pole's skin. A rail runs parallel to the centreline less than a
    pole radius off the axis, so its distance from the axis only grows with u: one crossing."""
    ring, us = [], []
    for i in range(member.sides):
        def outside(u):
            p = member.ring(u)[i][0]
            return (p[0] - POLE_X) ** 2 + (p[2] - POLE_Z) ** 2 - pole_r * pole_r
        lo, hi = 0.0, min(1.0, (pole_r + 6.0) / member.length)
        assert outside(lo) < 0.0 < outside(hi), "a rail does not cross the pole's skin"
        for _ in range(60):
            mid = (lo + hi) / 2.0
            if outside(mid) < 0.0:
                lo = mid
            else:
                hi = mid
        u = (lo + hi) / 2.0
        us.append(u)
        ring.append(member.ring(u)[i])
    return ring, us


def collar(mesh, y, pole_r, chord_r):
    """The clamp collar round the pole where a chord leaves it. Its end discs are inside the pole
    except for the rim that shows."""
    half = chord_r + COLLAR_MARGIN
    r = pole_r + COLLAR_STANDOFF
    cylinder(mesh, (POLE_X, y - half, POLE_Z), (POLE_X, y + half, POLE_Z), r, COLLAR_SIDES)


# --------------------------------------------------------------------------- arm shapes
def strut_positions(count_for, lo, hi):
    """`count_for` struts at cell centres spread over lo..hi (cell indices)."""
    n = count_for
    out = []
    for k in range(1, n + 1):
        c = int(round(lo + (hi - lo) * k / (n + 1.0)))
        if c not in out:
            out.append(c)
    return out


def straight_members(run, y0, rise_px, depth):
    """A level or sloped arm: t is blocks from the pole's face (z 16), the pole's axis at -0.5."""
    def top(t):
        return (8.0, y0 + rise_px * (t + 0.5) / (run + 0.5) if rise_px else y0, 16.0 - 16.0 * t)
    t_tip = run - INSET / 16.0
    t_weld = run - 0.5
    low_a = vadd(top(-0.5), (0.0, -depth, 0.0))
    low_b = vadd(top(t_weld), (0.0, -WELD_DROP, 0.0))
    members = [
        Member(top(-0.5), top(t_tip), R_TOP, CHORD_SIDES, pole=True, chord=True),
        Member(low_a, low_b, R_LOW, CHORD_SIDES, pole=True, chord=True),
    ]
    for c in strut_positions(max(2, int(round(run / 2.6))), 0, run - 1):
        t = c + 0.5
        u = (t + 0.5) / (t_weld + 0.5)
        foot = lerp(low_a, low_b, u)
        head = top(t)
        if head[1] - foot[1] > R_TOP + R_LOW + 2.0:
            members.append(Member(foot, head, R_STRUT, STRUT_SIDES))
    return members


def diagonal_members(steps, depth):
    """A level-top arm at 45 degrees in plan: q is diagonal steps from the pole's axis, cell k
    covering k - 0.5 .. k + 0.5."""
    def top(q):
        return (POLE_X + 16.0 * q, Y_LEVEL, POLE_Z - 16.0 * q)
    q_tip = steps + 0.5 - INSET / 16.0
    q_weld = steps
    low_a = vadd(top(0.0), (0.0, -depth, 0.0))
    low_b = vadd(top(q_weld), (0.0, -WELD_DROP, 0.0))
    members = [
        Member(top(0.0), top(q_tip), R_TOP, CHORD_SIDES, pole=True, chord=True),
        Member(low_a, low_b, R_LOW, CHORD_SIDES, pole=True, chord=True),
    ]
    for c in strut_positions(max(2, int(round(steps * 1.414 / 2.7))), 1, steps):
        u = c / float(q_weld)
        foot = lerp(low_a, low_b, u)
        head = top(float(c))
        if head[1] - foot[1] > R_TOP + R_LOW + 2.0:
            members.append(Member(foot, head, R_STRUT, STRUT_SIDES))
    return members


def guyed_members(kind, size):
    """A New York City arm: the bent, tapered pipe, its tip fitting and the two guy rods. `d` is
    the reach in px from the pole's axis, along the arm; the middle of cell k is at step * k."""
    diagonal = kind == "guyeddiagonal"
    step = 16.0 * math.sqrt(2.0) if diagonal else 16.0

    def at(d, y, off=0.0):
        if diagonal:
            h, o = d / math.sqrt(2.0), off / math.sqrt(2.0)
            return (POLE_X + h + o, y, POLE_Z - h + o)
        return (POLE_X + off, y, POLE_Z - d)

    d_tip = step * size + GUYED_TIP_PAST
    foot = GUYED_FOOT[(kind, size)]
    shaft = (GUYED_TIP_Y - foot) / (d_tip + GUYED_BEND)
    steep = 3.0 * shaft

    def height(d):
        if d < GUYED_BEND:
            return foot + steep * d - (steep - shaft) * d * d / (2.0 * GUYED_BEND)
        return foot + (steep + shaft) / 2.0 * GUYED_BEND + shaft * (d - GUYED_BEND)

    def pipe_r(d):
        return GUYED_R_BUTT + (GUYED_R_TIP - GUYED_R_BUTT) * d / d_tip

    # The pipe ends inside the fitting, so its end cap is buried.
    stations = GUYED_STATIONS + [d_tip - 0.6]
    points = [at(d, height(d)) for d in stations]
    axes = [vnorm(vsub(points[k + 1], points[k])) for k in range(len(points) - 1)]
    mitres = [None]
    for k in range(1, len(points) - 1):
        mitres.append(ring_at(points[k], vnorm(vadd(axes[k - 1], axes[k])), pipe_r(stations[k]),
                              CHORD_SIDES))
    mitres.append(None)
    members = []
    for k in range(len(points) - 1):
        members.append(Member(points[k], points[k + 1], pipe_r(stations[k]), CHORD_SIDES,
                              pole=(k == 0), chord=True, r_b=pipe_r(stations[k + 1]),
                              ring_a=mitres[k], ring_b=mitres[k + 1]))
    tip = at(d_tip, height(d_tip))
    members.append(Member(vsub(tip, vmul(axes[-1], GUYED_FITTING_LEN)), tip, GUYED_FITTING_R,
                          CHORD_SIDES))
    for n, sign in enumerate((-1.0, 1.0)):
        # Half the crossbar, out of the pole's side (cut on its skin; the first half brings the
        # band), and the rod from just inside its end.
        members.append(Member(
            at(0.0, GUYED_ROD_Y), at(0.0, GUYED_ROD_Y, sign * GUYED_BAR_HALF),
            GUYED_BAR_R, STRUT_SIDES, pole=True, collar_r=GUYED_ROD_BAND if n == 0 else False))
        members.append(Member(
            at(0.0, GUYED_ROD_Y, sign * GUYED_ROD_SPREAD[0]),
            at(d_tip - GUYED_FITTING_LEN / 2.0, height(d_tip) + 1.5, sign * GUYED_ROD_SPREAD[1]),
            GUYED_ROD_R, STRUT_SIDES))
    return members


def members_of(kind, size):
    if kind in GUYED_KINDS:
        return guyed_members(kind, size)
    if kind == "level":
        return straight_members(size, Y_LEVEL, 0.0, depth_of(kind, size))
    if kind == "sloped":
        return straight_members(size, Y_SLOPED, 16.0 * SLOPED_RISE[size], depth_of(kind, size))
    return diagonal_members(size, DEPTH_LEVEL)


# --------------------------------------------------------------------------- cells
def cell_of(p, kind):
    """Cell (along, up, side) of a point: along counts blocks from the pole's face, side to the
    right of the arm's facing. A point still inside the pole's column belongs to the first cell."""
    along = int(math.floor((16.0 - p[2]) / 16.0 + 1e-9))
    up = int(math.floor(p[1] / 16.0 + 1e-9))
    side = int(math.floor(p[0] / 16.0 + 1e-9))
    if kind == "guyeddiagonal":
        # By the diagonal step, so a rod running beside the diagonal stays in the arm's cells.
        k = max(1, int(math.floor(diagonal_q(p) + 0.5 + 1e-9)))
        return (k - 1, up, k)
    if kind == "guyed":
        side = 0
    if kind == "diagonal":
        if side < 1:
            along, side = 0, 1
    elif along < 0:
        along = 0
    return (along, up, side)


def sweep(members, pole_r, kind):
    """Every member's bands, assigned to cells: {cell: Mesh} in the placement frame, the spans of
    each chord inside each cell ({cell: [(member, u0, u1)]}), and the pole-joint cells."""
    cells, spans, joints = {}, {}, set()

    def mesh_for(c):
        if c not in cells:
            cells[c] = Mesh()
        return cells[c]

    for member in members:
        us = member.crossings(kind)
        rings = []
        if member.pole:
            cut, cut_us = pole_cut(member, pole_r)
            first = max(cut_us)
            us = [u for u in us if (u - first) * member.length > 1e-3]
            rings.append((cut, sum(cut_us) / len(cut_us), first))
        else:
            rings.append((member.ring_a or member.ring(0.0), 0.0, 0.0))
        rings += [(member.ring(u), u, u) for u in us]
        rings.append((member.ring_b or member.ring(1.0), 1.0, 1.0))
        first_c = last_c = None
        for k in range(len(rings) - 1):
            ra, ua, ua_far = rings[k]
            rb, ub, _ = rings[k + 1]
            c = cell_of(member.centre((ua_far + ub) / 2.0), kind)
            band(mesh_for(c), ra, rb, ua * member.length / 16.0, ub * member.length / 16.0)
            if member.chord:
                spans.setdefault(c, []).append((member, ua_far, ub))
            if first_c is None:
                first_c = c
            last_c = c
        if member.pole or member.ring_a is None:
            cap(mesh_for(first_c), rings[0][0], vmul(member.axis, -1.0))
        if member.ring_b is None:
            cap(mesh_for(last_c), rings[-1][0], member.axis)
        if member.pole:
            if member.collar_r is not False:
                collar(mesh_for(first_c), member.a[1], pole_r, member.collar_r)
            joints.add(first_c)
    return cells, spans, joints


def origin_of(c):
    """The corner of a cell in the placement frame."""
    return (16.0 * c[2], 16.0 * c[1], -16.0 * c[0])


def local(mesh, c):
    return mesh.moved(vmul(origin_of(c), -1.0))


def box_of(meshes):
    lo = [min(m.bounds()[0][k] for m in meshes) for k in range(3)]
    hi = [max(m.bounds()[1][k] for m in meshes) for k in range(3)]
    box = [min(1.0, max(0.0, v / 16.0)) for v in lo + hi]
    # Never a sliver: a cell a pipe only clips still has to be something a player can hit.
    for k in range(3):
        if box[k + 3] - box[k] < 0.125:
            mid = (box[k] + box[k + 3]) / 2.0
            box[k], box[k + 3] = max(0.0, mid - 0.0625), min(1.0, mid + 0.0625)
    return [round(v, 5) for v in box]


def stub(spans, c, direction):
    """One direction's mount hardware for one cell, in the cell's own frame: a band round the
    nearest chord at its point closest to the face, a bracket, and a plate flat on the face."""
    _name, _offset, face_centre, normal = direction
    origin = origin_of(c)
    best = None
    for member, u0, u1 in spans[c]:
        a, b = vsub(member.centre(u0), origin), vsub(member.centre(u1), origin)
        ab = vsub(b, a)
        k = min(1.0, max(0.0, vdot(vsub(face_centre, a), ab) / vdot(ab, ab)))
        # keep the band clear of the cell's ends, where the next cell's band would meet it
        margin = min(0.45, (BAND_LEN / 2.0 + 0.2) / vlen(ab))
        k = min(1.0 - margin, max(margin, k))
        p = lerp(a, b, k)
        d = vlen(vsub(face_centre, p))
        if best is None or d < best[0] - 1e-9:
            best = (d, p, member, member.radius(u0 + (u1 - u0) * k))
    dist, anchor, member, pipe_r = best
    mesh = Mesh()
    half = vmul(member.axis, BAND_LEN / 2.0)
    cylinder(mesh, vsub(anchor, half), vadd(anchor, half), pipe_r + BAND_MARGIN, 12)
    plate_inner = vadd(face_centre, vmul(normal, -PLATE_LEN))
    cylinder(mesh, plate_inner, vadd(face_centre, vmul(normal, -INSET)), PLATE_R, 8)
    if dist > pipe_r + BAND_MARGIN + PLATE_LEN + 0.3:
        to_face = vnorm(vsub(plate_inner, anchor))
        cylinder(mesh, vadd(anchor, vmul(to_face, pipe_r - 0.5)), plate_inner, BRACKET_R, 8,
                 caps=(False, False))
    return mesh


def build(pid, kind, size):
    members = members_of(kind, size)
    per_fit = [sweep(members, r, kind) for _, r in FITS]
    cells_l, spans, joints = per_fit[0]
    diagonal = kind in DIAGONAL_KINDS
    root = (0, 0, 1) if diagonal else (0, 0, 0)
    assert root in cells_l, "%s: the first cell holds no geometry" % pid
    order = [root] + sorted(c for c in cells_l if c != root)
    for cells_f, _s, joints_f in per_fit[1:]:
        assert set(cells_f) == set(cells_l) and joints_f == joints, "%s: a fit changed the cells" % pid
    # Every cell must touch another by a face, or the arm is not one connected run of blocks.
    for c in order:
        if len(order) > 1:
            assert any(tuple(c[k] + d[k] for k in range(3)) in cells_l or diagonal
                       for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0))), (pid, c)
    meshes = [local(cells_l[c], c) for c in order]
    fits = {}             # cell index -> [mesh per narrower fit]
    for idx, c in enumerate(order):
        if c in joints:
            fits[idx] = [local(cells_f[c], c) for cells_f, _s, _j in per_fit[1:]]
    boxes = [box_of([meshes[i]] + fits.get(i, [])) for i in range(len(order))]
    # Which sides each cell can grow hardware on: a cell a chord passes through, toward any side
    # that is not another cell of this arm. A cell holding only the bottom chord hangs things
    # below it; one holding the top chord takes them on every free side. A New York City arm has
    # one pipe, which takes them below and beside it: over it are the guy rods.
    top = members[0]
    dirs = []
    for c in order:
        has_top = any(m is top for m, _a, _b in spans.get(c, []))
        allowed = 0
        for bit, (name, off, _f, _n) in enumerate(DIRECTIONS):
            if c not in spans:
                continue
            if name in ("ahead", "back") and not diagonal:
                continue
            if kind in GUYED_KINDS:
                if name == "up":
                    continue
            elif not has_top and name != "down":
                continue
            if tuple(c[k] + off[k] for k in range(3)) in cells_l:
                continue
            allowed |= 1 << bit
        dirs.append(allowed)
    stubs = {}            # (cell index, bit) -> Mesh
    for idx, c in enumerate(order):
        for bit, direction in enumerate(DIRECTIONS):
            if dirs[idx] & (1 << bit):
                stubs[(idx, bit)] = stub(spans, c, direction)
    # The pole a joint cell reads, as {along, side} from the cell.
    pole_at = {}
    for idx, c in enumerate(order):
        if c in joints:
            pole_at[idx] = (-1 - c[0], -c[2])
    whole = Mesh()
    for idx, c in enumerate(order):
        whole.append(meshes[idx].moved(origin_of(c)))
    # Each cell's chords as centreline segments in its own frame, for whatever hangs from the arm
    # and has to find the pipe (a street name sign's hangers): {x0, y0, z0, x1, y1, z1, radius}.
    rails = []
    for c in order:
        origin = origin_of(c)
        rails.append([vsub(member.centre(u0), origin) + vsub(member.centre(u1), origin)
                      + (member.radius((u0 + u1) / 2.0),)
                      for member, u0, u1 in spans.get(c, [])])
    return {"id": pid, "kind": kind, "size": size, "order": order, "meshes": meshes, "fits": fits,
            "boxes": boxes, "dirs": dirs, "stubs": stubs, "pole_at": pole_at, "whole": whole,
            "rails": rails}


def shape_layout(prof):
    """Per cell: (base, bits). A cell's block of shape values is `fits * 2^bits` long."""
    out, base = [], 0
    for idx in range(len(prof["order"])):
        bits = bin(prof["dirs"][idx]).count("1")
        out.append((base, bits))
        base += (len(FITS) if idx in prof["fits"] else 1) << bits
    return out, base


# --------------------------------------------------------------------------- output
def registry(fam, pid, finish):
    return "%s%s%s" % (fam["prefix"], pid, finish)


def cell_model(fam, pid, idx, fit=None):
    return "%s_%s_c%d%s.obj" % (fam["prefix"], pid, idx, "_" + fit if fit else "")


class StubPool:
    """Stub models shared across cells and arms: most of a level arm's are the same mesh."""

    def __init__(self, prefix):
        self.prefix, self.names, self.meshes = prefix, {}, []

    def name(self, mesh):
        key = mesh.key()
        if key not in self.names:
            self.names[key] = "%s_stub_%d.obj" % (self.prefix, len(self.meshes))
            self.meshes.append(mesh)
        return self.names[key]


def blockstate(fam, prof, texture, pool):
    pid = prof["id"]
    layout_, _count = shape_layout(prof)
    shape = {}
    for idx, (base, bits) in enumerate(layout_):
        own = [b for b in range(len(DIRECTIONS)) if prof["dirs"][idx] & (1 << b)]
        fit_names = [None] + [f for f, _r in FITS[1:]] if idx in prof["fits"] else [None]
        for f, fit in enumerate(fit_names):
            for mask in range(1 << bits):
                variant = {"model": "%s/%s" % (MODEL_PREFIX, cell_model(fam, pid, idx, fit))}
                sub = {}
                for k, bit in enumerate(own):
                    if mask & (1 << k):
                        sub["mount_" + DIRECTIONS[bit][0]] = {
                            "model": "%s/%s" % (MODEL_PREFIX, pool.name(prof["stubs"][(idx, bit)])),
                            "custom": {"flip-v": True},
                            "textures": {"#" + MATERIAL: texture},
                        }
                if sub:
                    variant["submodel"] = sub
                shape[str(base + (f << bits) + mask)] = variant
    return {
        "forge_marker": 1,
        "defaults": {
            "model": "%s/%s" % (MODEL_PREFIX, cell_model(fam, pid, 0)),
            "custom": {"flip-v": True},
            "textures": {"#" + MATERIAL: texture, "particle": texture},
        },
        "variants": {
            "shape": shape,
            "facing": {"north": {"y": 0}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}},
            "inventory": [{"model": "%s/%s_%s_inv.obj" % (MODEL_PREFIX, fam["prefix"], pid),
                           "transform": "forge:default-block"}],
        },
    }


# The blockstate above is the Forge form, every (shape, facing) a variant with its stubs as
# sub-models: 38 thousand model locations across the two families. It is written as multipart
# (forge_multipart.convert_obj), one location a block, each cell model and each stub a rule
# listing the shape values that draw it; the finish and flip-v go in each OBJ's location.


def inventory_text(fam, prof, label):
    whole = prof["whole"]
    lo, hi = whole.bounds()
    span = max(hi[k] - lo[k] for k in range(3))
    shift = tuple(lo[k] - (span - (hi[k] - lo[k])) / 2.0 for k in range(3))
    return whole.text("%s_%s_inv" % (fam["prefix"], prof["id"]), "%s, inventory icon" % label,
                      scale=16.0 / span, shift=shift)


def java_enum(fam, profiles):
    body = []
    for i, ((pid, kind, size, label), prof) in enumerate(profiles):
        layout_, count = shape_layout(prof)
        n = len(prof["order"])
        cells = ", ".join("{%d, %d, %d}" % c for c in prof["order"])
        boxes = ",\n          ".join("{%s}" % ", ".join("%.5fD" % v for v in b) for b in prof["boxes"])
        dirs = ", ".join(str(d) for d in prof["dirs"])
        bases = ", ".join(str(b) for b, _bits in layout_)
        poles = ", ".join("{%d, %d}" % prof["pole_at"][k] if k in prof["pole_at"] else "null"
                          for k in range(n))
        rails = ",\n          ".join(
            "{%s}" % ", ".join("{%s}" % ", ".join("%.3fF" % v for v in seg) for seg in cell)
            for cell in prof["rails"])
        body.append(
            "  /** %s: %d cells, %d shapes. */\n"
            "  %s(\"%s\", %d,\n"
            "      new int[][]{%s},\n"
            "      new double[][]{%s},\n"
            "      new int[]{%s},\n"
            "      new int[]{%s},\n"
            "      new int[][]{%s},\n"
            "      new float[][][]{%s})%s"
            % (label, n, count, pid.upper(), label, count, cells, boxes, dirs, bases, poles, rails,
               "," if i < len(profiles) - 1 else ";"))
    return JAVA_TEMPLATE % {"body": "\n".join(body), "cls": fam["java"], "doc": fam["doc"]}


JAVA_TEMPLATE = '''package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmPoleFit;

/**
%(doc)s
 *
 * <p><b>Generated by {@code dev-env-utils/scripts/gen_truss_signal_arms.py}. Do not edit by
 * hand.</b> The cell lists are the lists the generator split the OBJ geometry on, and the boxes
 * are measured off it, as for {@link MastArmCurveProfile}.
 *
 * <p>Each cell is {@code {alongArm, up, side}} in blocks from the placed position, unrotated;
 * {@code side} counts to the right of the arm's facing. A diagonal arm's first cell is not at the
 * placed position but one step to its right, diagonal to the pole.
 *
 * <p>A {@code shape} value is {@code base[cell] + fit * 2^n + mask}: {@code n} is the number of
 * sides that cell can grow mount hardware on, {@code mask} holds those sides only, in
 * {@link ICurvedArmProfile}'s direction order, and {@code fit} is non-zero only for a cell that
 * holds a chord's pole end, on a narrower pole.
 */
public enum %(cls)s implements ICurvedArmProfile {

%(body)s

  private final String label;
  private final int shapeCount;
  private final int[][] cells;
  private final double[][] boxes;
  private final int[] mountDirections;
  private final int[] shapeBases;
  private final int[][] poleOffsets;
  private final float[][][] rails;

  %(cls)s(String label, int shapeCount, int[][] cells, double[][] boxes,
      int[] mountDirections, int[] shapeBases, int[][] poleOffsets, float[][][] rails) {
    this.label = label;
    this.shapeCount = shapeCount;
    this.cells = cells;
    this.boxes = boxes;
    this.mountDirections = mountDirections;
    this.shapeBases = shapeBases;
    this.poleOffsets = poleOffsets;
    this.rails = rails;
  }

  @Override
  public int getCellCount() {
    return cells.length;
  }

  @Override
  public int[] getCellOffset(int index) {
    return cells[index];
  }

  @Override
  public double[] getCellBox(int index) {
    return boxes[index];
  }

  @Override
  public int getShapeCount() {
    return shapeCount;
  }

  @Override
  public int poleSide(int cell) {
    return poleOffsets[cell] == null ? 0 : 1;
  }

  @Override
  public int[] getPoleOffset(int cell) {
    return poleOffsets[cell];
  }

  @Override
  public int getMountDirections(int cell) {
    return mountDirections[cell];
  }

  @Override
  public float[][] getCellRails(int cell) {
    return rails[cell];
  }

  @Override
  public int shapeIndex(int cell, int mountMask, CsmPoleFit fit) {
    int directions = mountDirections[cell];
    int packed = 0;
    int bits = 0;
    for (int bit = 0; bit < MOUNT_DIRECTION_COUNT; bit++) {
      if ((directions & (1 << bit)) != 0) {
        if ((mountMask & (1 << bit)) != 0) {
          packed |= 1 << bits;
        }
        bits++;
      }
    }
    int fitSlot = poleOffsets[cell] == null ? 0 : fit.ordinal();
    return shapeBases[cell] + (fitSlot << bits) + packed;
  }

  @Override
  public String describe() {
    return label;
  }
}
'''


def mtl_text():
    return ("# Generated by dev-env-utils/scripts/gen_truss_signal_arms.py -- do not edit\n"
            "# One material: every finish's blockstate overrides #body.\n"
            "newmtl %s\nmap_Kd %s\n" % (MATERIAL, FINISHES[0][1]))


def brown_texture():
    """The brown finish: metal_silver's grain, tinted. Returns PNG bytes."""
    from PIL import Image
    src = Image.open(layout.resolve_asset(TEXTURE_REL + "/" + BROWN_FROM + ".png")).convert("L")
    grey = list(src.tobytes())
    mean = sum(grey) / float(len(grey))
    out = Image.new("RGBA", src.size)
    out.putdata([tuple(min(255, int(round(c * g / mean))) for c in BROWN_RGB) + (255,)
                 for g in grey])
    data = io.BytesIO()
    out.save(data, "PNG")
    return data.getvalue()


def outputs():
    """Every file the script owns: (kind, tree-relative path) -> text (bytes for the texture),
    and per family its profiles."""
    files = {("asset", MODEL_REL + "/" + MTL_NAME): mtl_text(),
             ("asset", TEXTURE_REL + "/" + BROWN + ".png"): brown_texture()}
    families = []
    for fam in FAMILIES:
        prefix = fam["prefix"]
        profiles = []
        pool = StubPool(prefix)
        for meta in fam["catalogue"]:
            pid, kind, size, label = meta
            prof = build(pid, kind, size)
            for idx, m in enumerate(prof["meshes"]):
                files[("asset", MODEL_REL + "/" + cell_model(fam, pid, idx))] = m.text(
                    "%s_%s_c%d" % (prefix, pid, idx),
                    "%s, cell %d at %s" % (label, idx, list(prof["order"][idx])))
            for idx, fits in prof["fits"].items():
                for (fit, r), m in zip(FITS[1:], fits):
                    files[("asset", MODEL_REL + "/" + cell_model(fam, pid, idx, fit))] = m.text(
                        "%s_%s_c%d_%s" % (prefix, pid, idx, fit),
                        "%s, cell %d on the %s pole (radius %.0f)" % (label, idx, fit, r))
            files[("asset", MODEL_REL + "/%s_%s_inv.obj" % (prefix, pid))] = inventory_text(
                fam, prof, label)
            for fid, tex, _flabel in fam["finishes"]:
                files[("asset", "blockstates/%s.json" % registry(fam, pid, fid))] = json.dumps(
                    forge_multipart.convert_obj(blockstate(fam, prof, tex, pool)),
                    indent=1) + "\n"
            profiles.append((meta, prof))
        for k, m in enumerate(pool.meshes):
            files[("asset", MODEL_REL + "/%s_stub_%d.obj" % (prefix, k))] = m.text(
                "%s_stub_%d" % (prefix, k), "mount hardware")
        files[("java", "trafficaccessories/%s.java" % fam["java"])] = java_enum(fam, profiles)
        families.append((fam, profiles))
    return files, families


def path_of(kind, rel):
    if kind == "asset":
        return layout.asset_for_write(OWNER, rel)
    return layout.source_for_write(OWNER, rel)


def fragments(families):
    for fam, profiles in families:
        for (pid, _k, _s, _label), _prof in profiles:
            for fid, _t, _flabel in fam["finishes"]:
                print('    initTabBlock(new BlockTrafficPoleMastArmCurve("%s", %s.%s));'
                      % (registry(fam, pid, fid), fam["java"], pid.upper()))
    for fam, profiles in families:
        for (pid, _k, _s, label), _prof in profiles:
            for fid, _t, flabel in fam["finishes"]:
                print("tile.%s.name=%s (%s)" % (registry(fam, pid, fid), label, flabel))


def same_pixels(path, data):
    """Whether a PNG on disk holds the picture `data` encodes: an encoder's bytes are its own."""
    from PIL import Image
    a, b = Image.open(path).convert("RGBA"), Image.open(io.BytesIO(data)).convert("RGBA")
    return a.size == b.size and a.tobytes() == b.tobytes()


def main(argv):
    files, families = outputs()
    if "--fragments" in argv:
        fragments(families)
        return 0
    check = "--check" in argv
    model_dir = os.path.dirname(path_of("asset", MODEL_REL + "/" + MTL_NAME))
    bs_dir = os.path.dirname(path_of("asset", "blockstates/x.json"))
    owned = {os.path.normcase(os.path.abspath(path_of(k, r))) for k, r in files}
    prefixes = tuple(fam["prefix"] for fam in FAMILIES)
    stale = [os.path.join(model_dir, f) for f in os.listdir(model_dir) if f.startswith(prefixes)]
    stale += [os.path.join(bs_dir, f) for f in os.listdir(bs_dir) if f.startswith(prefixes)]
    stale = [p for p in stale if os.path.normcase(os.path.abspath(p)) not in owned]
    drift = []
    for (kind, rel), text in files.items():
        path = path_of(kind, rel)
        binary = isinstance(text, bytes)
        data = text if binary else text.encode("utf-8")
        if check:
            if not os.path.exists(path):
                drift.append(rel)
            elif binary:
                if not same_pixels(path, data):
                    drift.append(rel)
            else:
                with open(path, "rb") as fh:
                    if fh.read().replace(b"\r\n", b"\n") != data:
                        drift.append(rel)
            continue
        if binary and os.path.exists(path) and same_pixels(path, data):
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as fh:
            fh.write(data)
    if check:
        drift += [os.path.basename(p) + " (stale)" for p in stale]
        if drift:
            print("gen_truss_signal_arms: %d file(s) drifted:\n  %s" % (len(drift), "\n  ".join(drift)))
            return 1
        print("gen_truss_signal_arms: up to date")
        return 0
    for p in stale:
        os.remove(p)
    for fam, profiles in families:
        for (pid, _k, _s, _label), prof in profiles:
            _layout, count = shape_layout(prof)
            tris = sum(len(m.f) for m in prof["meshes"])
            print("  %-14s %-11s %2d cells  %4d tris  %4d shapes  pole joints at %s"
                  % (fam["prefix"], pid, len(prof["order"]), tris, count, sorted(prof["pole_at"])))
    print("wrote %d files" % len(files))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
