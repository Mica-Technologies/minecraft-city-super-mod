"""The curved and sloped conveyor geometry, for gen_transit_conveyors.py.

A JSON model has only boxes turned 22.5 or 45 degrees, so a belt's corner cannot curve and a slope
of half a block a cell cannot be drawn true. Those pieces are Wavefront OBJs written here, and
every one is the SAME cross-section (``Section``) swept along a path: straight, sloped or a quarter
turn. A corner or a slope therefore meets the flat pieces, whose JSON boxes use the same numbers,
edge to edge by construction, and ``Mesh.check_ends`` fails the generator if one ever does not.

Coordinates are sixteenths, drawn facing north (items run toward z = 0), as in the generator.
"""

import math

# a turn's belt length in texels: a whole number of slat pitches, so the slats meet the flat belts
# on either side (the true middle arc is 12.57, so the slats run within 5% of the belt's speed)
TURN_TEXELS = 12
TURN_STEPS = 12      # one step a texel: each step's quad is exactly one texel row, no shear


class Section(object):
    """A belt's cross-section across x: the deck between two rails, or up to the cell's edge on
    a side that has none. Heights are over the cell's floor on a flat piece."""

    def __init__(self, rail, rail_top, base=0.0, deck=8.0, rail_mat="rail", width=16.0):
        self.rail = rail
        self.rail_top = rail_top
        self.base = base
        self.deck = deck
        self.rail_mat = rail_mat
        self.width = width


class Mesh(object):
    """Flat polygons with a material, texture coordinates and an outside."""

    def __init__(self):
        self.faces = []      # (material, [(x, y, z)], [(u, v)], (nx, ny, nz))

    def poly(self, mat, pts, uvs, out):
        """A polygon whose normal is turned to agree with the direction ``out``."""
        keep_p, keep_uv = [], []
        for p, t in zip(pts, uvs):      # a fan's tip gives the same point twice
            if not keep_p or max(abs(p[k] - keep_p[-1][k]) for k in range(3)) > 1e-6:
                keep_p.append(p)
                keep_uv.append(t)
        if len(keep_p) > 1 and max(abs(keep_p[0][k] - keep_p[-1][k]) for k in range(3)) < 1e-6:
            keep_p.pop()
            keep_uv.pop()
        if len(keep_p) < 3:
            return
        n = _normal(keep_p)
        if sum(a * b for a, b in zip(n, out)) < 0:
            keep_p, keep_uv = keep_p[::-1], keep_uv[::-1]
            n = tuple(-c for c in n)
        self.faces.append((mat, keep_p, keep_uv, n))

    def mirrored(self):
        """The same piece turned left for right (texture u follows x, so it is mirrored too)."""
        m = Mesh()
        for mat, pts, uvs, n in self.faces:
            m.faces.append((mat, [(16.0 - x, y, z) for x, y, z in pts][::-1],
                            [(16.0 - u, v) for u, v in uvs][::-1], (-n[0], n[1], n[2])))
        return m

    def obj(self, name, mtl, header):
        """The OBJ text: coordinates in blocks, v down the texture (no flip-v, which a multipart
        blockstate cannot ask for)."""
        vs, vts, vns, by_mat = [], [], [], {}
        for mat, pts, uvs, n in self.faces:
            refs = []
            for (x, y, z), (u, v) in zip(pts, uvs):
                assert -1e-6 <= u <= 16 + 1e-6 and -1e-6 <= v <= 16 + 1e-6, (name, mat, u, v)
                vs.append("v %.5f %.5f %.5f" % (x / 16.0, y / 16.0, z / 16.0))
                vts.append("vt %.5f %.5f" % (min(1, max(0, u / 16.0)), min(1, max(0, v / 16.0))))
                vns.append("vn %.5f %.5f %.5f" % n)
                refs.append(len(vs))
            by_mat.setdefault(mat, []).append(refs)
        lines = [header, "mtllib %s.mtl" % mtl, "o %s" % name] + vs + vts + vns
        for mat in sorted(by_mat):
            lines.append("usemtl " + mat)
            for refs in by_mat[mat]:
                lines.append("f " + " ".join("%d/%d/%d" % (r, r, r) for r in refs))
        return "\n".join(lines) + "\n"

    def check_ends(self, name, plane, heights, across):
        """Fails unless the piece's points on an end plane are exactly the section's corners
        there: ``plane`` picks a point's (across, up) if it lies on the end, else None."""
        got = set()
        for _, pts, _, _ in self.faces:
            for p in pts:
                q = plane(p)
                if q is not None:
                    got.add((round(q[0], 3), round(q[1], 3)))
        want_x = set(round(a, 3) for a in across)
        want_y = set(round(h, 3) for h in heights)
        bad = [q for q in got if q[0] not in want_x or q[1] not in want_y]
        assert got and not bad, "%s does not meet its neighbour at %s" % (name, sorted(bad))


def _normal(pts):
    nx = ny = nz = 0.0
    for i in range(len(pts)):
        p, q = pts[i], pts[(i + 1) % len(pts)]
        nx += (p[1] - q[1]) * (p[2] + q[2])
        ny += (p[2] - q[2]) * (p[0] + q[0])
        nz += (p[0] - q[0]) * (p[1] + q[1])
    d = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
    return (nx / d, ny / d, nz / d)


# --- paths: (across, up, s) -> point; s runs 0 at the entry to 1 at the exit -------------------
def slope(base_shift, rise):
    """Straight on, climbing ``rise`` over the cell, from ``base_shift`` over a flat belt."""
    return lambda x, y, s: (x, y + base_shift + rise * s, 16.0 * (1.0 - s))


def turn_left(x, y, s):
    """A quarter turn fed from the left (west), leaving north, about the north-west corner: the
    distance across is the radius."""
    a = s * math.pi / 2.0
    return (x * math.sin(a), y, x * math.cos(a))


def _sweep(mesh, mat, path, a, b, out2, steps, uv):
    """The strip between section points a and b, (across, up), swept along a path; ``out2`` is
    its outside in the section, ``uv(across, up, s)`` its texture."""
    for i in range(steps):
        s0, s1 = i / float(steps), (i + 1) / float(steps)
        pts = [path(a[0], a[1], s0), path(b[0], b[1], s0), path(b[0], b[1], s1),
               path(a[0], a[1], s1)]
        mid = ((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0)
        sm = (s0 + s1) / 2.0
        p = path(mid[0], mid[1], sm)
        q = path(mid[0] + 0.01 * out2[0], mid[1] + 0.01 * out2[1], sm)
        mesh.poly(mat, pts, [uv(a[0], a[1], s0), uv(b[0], b[1], s0), uv(b[0], b[1], s1),
                             uv(a[0], a[1], s1)], [q[k] - p[k] for k in range(3)])


def _cap(mesh, mat, path, x0, y0, x1, y1, s):
    """An end face: the section's rectangle at one end of the path."""
    if x1 - x0 < 1e-6 or y1 - y0 < 1e-6:
        return
    away = 1e-3 if s == 0 else -1e-3
    p, q = path((x0 + x1) / 2.0, y0, s), path((x0 + x1) / 2.0, y0, s + away)
    mesh.poly(mat, [path(x0, y0, s), path(x1, y0, s), path(x1, y1, s), path(x0, y1, s)],
              [(x0, 16 - y0), (x1, 16 - y0), (x1, 16 - y1), (x0, 16 - y1)],
              [p[k] - q[k] for k in range(3)])


def _side_uv(sec, turn):
    """A rail's side: along the belt, and down from its top for a hazard-striped guard, or by its
    height as the flat pieces' boxes have it."""
    length = TURN_TEXELS if turn else 16.0
    if sec.rail_mat == "guard":
        return lambda x, y, s: (length * s, sec.rail_top - y)
    return lambda x, y, s: (length * s, 16.0 - y)


def frame(sec, path, steps, x0, x1, rails=(True, True)):
    """The bed under the deck, from x0 to x1: its underside, its ends, and a skirt on a side
    that has no rail."""
    m = Mesh()
    turn = steps > 1
    _sweep(m, "frame", path, (x0, sec.base), (x1, sec.base), (0, -1), steps,
           lambda x, y, s: (x, 16.0 * s))
    for s in (0, 1):
        _cap(m, "frame", path, x0, sec.base, x1, sec.deck, s)
    for x, has, out in ((x0, rails[0], -1), (x1, rails[1], 1)):
        if not has:
            _sweep(m, "frame", path, (x, sec.base), (x, sec.deck), (out, 0), steps,
                   _side_uv(sec, turn))
    return m


def rail(sec, path, steps, x0, x1, inner):
    """A side rail from x0 to x1 over the section's whole height; ``inner`` is the x of its face
    toward the belt, drawn above the deck only."""
    m = Mesh()
    turn = steps > 1
    outer = x0 if inner == x1 else x1
    side = _side_uv(sec, turn)
    if not (turn and outer == 0):        # a turn's inside rail has no outside: it is the pivot
        _sweep(m, sec.rail_mat, path, (outer, sec.base), (outer, sec.rail_top),
               (1 if outer > inner else -1, 0), steps, side)
    _sweep(m, sec.rail_mat, path, (inner, sec.deck), (inner, sec.rail_top),
           (1 if inner > outer else -1, 0), steps, side)
    _sweep(m, "steel", path, (x0, sec.rail_top), (x1, sec.rail_top), (0, 1), steps,
           lambda x, y, s: (min(16.0, x), 16.0 * (1 - s)))
    _sweep(m, "steel", path, (x0, sec.base), (x1, sec.base), (0, -1), steps,
           lambda x, y, s: (min(16.0, x), 16.0 * (1 - s)))
    for s in (0, 1):
        _cap(m, sec.rail_mat, path, x0, sec.base, x1, sec.rail_top, s)
    return m


def deck(sec, path, steps, x0, x1, mat):
    """The belt: its slats across it, moving to the exit as the texture's rows move to v = 0."""
    m = Mesh()
    length = TURN_TEXELS if steps > 1 else 16.0
    _sweep(m, mat, path, (x0, sec.deck), (x1, sec.deck), (0, 1), steps,
           lambda x, y, s: (x, length * (1 - s)))
    return m


def join(*meshes):
    out = Mesh()
    for m in meshes:
        out.faces += m.faces
    return out


def turn_filler(sec, radius=16.0):
    """The plate between a two-wide inside corner's curve and the cell's far corner, where the
    outer lane's belts pass."""
    m = Mesh()
    for i in range(TURN_STEPS):
        a = turn_left(radius, sec.deck, i / float(TURN_STEPS))
        b = turn_left(radius, sec.deck, (i + 1) / float(TURN_STEPS))
        pts = [a, b, (16.0, sec.deck, 16.0)]
        uvs = [(p[0], p[2]) for p in pts]
        m.poly("steel", pts, uvs, (0, 1, 0))
        m.poly("frame", [(p[0], sec.base, p[2]) for p in pts], uvs, (0, -1, 0))
    return m


def check_turn(name, mesh, sec, across):
    """A turn's two ends lie on the flat section's corners."""
    ys = (sec.base, sec.deck, sec.rail_top)
    mesh.check_ends(name, lambda p: (p[2], p[1]) if abs(p[0]) < 1e-4 else None, ys, across)
    mesh.check_ends(name, lambda p: (p[0], p[1]) if abs(p[2]) < 1e-4 else None, ys, across)


def check_slope(name, mesh, sec, across, shift, rise):
    ys = (sec.base, sec.deck, sec.rail_top)
    mesh.check_ends(name, lambda p: (p[0], p[1] - shift) if abs(p[2] - 16) < 1e-4 else None, ys,
                    across)
    mesh.check_ends(name, lambda p: (p[0], p[1] - shift - rise) if abs(p[2]) < 1e-4 else None,
                    ys, across)


# --- rollers ------------------------------------------------------------------------------------
def end_roller(mat, x0, x1, head, radius=4.0):
    """The belt along the cell and round its end drum: flat to the drum, then over and under it,
    out to the cell's very edge (the exit's, for the head)."""
    m = Mesh()
    top = 2 * radius
    zc = radius if head else 16.0 - radius
    # the flat part keeps the flat belts' texture (v = z)
    za, zb = (zc, 16.0) if head else (0.0, zc)
    m.poly(mat, [(x0, top, za), (x1, top, za), (x1, top, zb), (x0, top, zb)],
           [(x0, za), (x1, za), (x1, zb), (x0, zb)], (0, 1, 0))
    steps = 8
    texels = 12.0        # pi * 4 = 12.57, as a turn's belt: three slat pitches
    sign = -1.0 if head else 1.0
    for i in range(steps):
        a0, a1 = math.pi * i / steps, math.pi * (i + 1) / steps
        p0 = (zc + sign * radius * math.sin(a0), radius + radius * math.cos(a0))
        p1 = (zc + sign * radius * math.sin(a1), radius + radius * math.cos(a1))
        # v runs on from the flat part's edge, moved by whole pitches into the texture
        v0 = texels * (1 - i / float(steps)) if head else texels * i / float(steps)
        v1 = texels * (1 - (i + 1) / float(steps)) if head else texels * (i + 1) / float(steps)
        am = (a0 + a1) / 2.0
        m.poly(mat, [(x0, p0[1], p0[0]), (x1, p0[1], p0[0]), (x1, p1[1], p1[0]),
                     (x0, p1[1], p1[0])], [(x0, v0), (x1, v0), (x1, v1), (x0, v1)],
               (0, math.cos(am), sign * math.sin(am)))
    return m


def rollers_across(mat, centres, y, radius, x0, x1, segs=6):
    """Rollers lying across the lane, their upper halves only (the bed hides the rest)."""
    m = Mesh()
    for zc in centres:
        for i in range(segs):
            a0, a1 = math.pi * i / segs, math.pi * (i + 1) / segs
            z0, y0 = zc - radius * math.cos(a0), y + radius * math.sin(a0)
            z1, y1 = zc - radius * math.cos(a1), y + radius * math.sin(a1)
            am = (a0 + a1) / 2.0
            v0, v1 = 16.0 * i / segs, 16.0 * (i + 1) / segs
            m.poly(mat, [(x0, y0, z0), (x1, y0, z0), (x1, y1, z1), (x0, y1, z1)],
                   [(x0, v0), (x1, v0), (x1, v1), (x0, v1)],
                   (0, math.sin(am), -math.cos(am)))
    return m
