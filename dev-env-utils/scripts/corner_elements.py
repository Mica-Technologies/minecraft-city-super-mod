#!/usr/bin/env python3
"""Corner pieces for runs that turn corners by themselves (#428), built from the run's body.

A run block (a counter, a bench, a screen) whose Java class keeps Core's CsmRunCorners.SHAPE
draws, on a corner, a piece in which its own run and the other run of the L meet. When every
element of the run's body runs the block's full width (x 0..16, facing north), that piece can be
made from the body itself: the other run is the body turned a quarter (to face east) and the
block's own run is the body cut where the other one starts. This module does that for plain JSON
model elements ({"from", "to", "faces": {face: {"texture", "uv", ...}}}), as written by the
transit, parks and wall-finish generators; gen_furniture_office.py does the same for its own
element specs.

* outer_corner(body): the other run behind the block, facing east; the front wraps round the
  north and east sides (CsmRunShape OUTER_RIGHT). Its mirror_x is OUTER_LEFT's.
* inner_corner(body): the other run in front of the block, facing east; the two fronts meet in
  the inside of the L at the front right (INNER_RIGHT). Its mirror_x is INNER_LEFT's.
* turn, clip and mirror_x keep each face's texture: a side face keeps its window (the window a
  face had is the one it has once turned), an up or down face keeps its window and turns it with
  the element, and a cut face's window is cut in proportion, so a picture across a face (a
  counter front) is cut rather than squeezed.

The SHAPE_* strings are the multipart conditions on CsmRunShape's names: which shapes draw a
straight body, an end on either side, or a joint to either side.

Elements with a rotation of their own cannot be cut or turned here; a run whose body has them
(a raked bench back) draws its corner some other way.
"""
import copy

# Which shapes draw the straight body, an end where the run stops on the block's left or right
# (seen from behind it, facing out: the model's west and east), and a joint on either side.
SHAPE_STRAIGHT = "single|end_left|end_right|straight"
SHAPE_ENDS_LEFT = "single|end_left|outer_right_end|inner_left_end"
SHAPE_ENDS_RIGHT = "single|end_right|outer_left_end|inner_right_end"
SHAPE_JOINS_LEFT = "end_right|straight"
SHAPE_JOINS_RIGHT = "end_left|straight"
# A straight piece that stops on that side (the ends a corner piece draws for itself)
SHAPE_STRAIGHT_ENDS_LEFT = "single|end_left"
SHAPE_STRAIGHT_ENDS_RIGHT = "single|end_right"
SHAPE_CORNERS = ("outer_right", "outer_right_end", "outer_left", "outer_left_end",
                 "inner_right", "inner_right_end", "inner_left", "inner_left_end")
SHAPE_ANY_CORNER = "|".join(SHAPE_CORNERS)

_LO_HI = {0: ("west", "east"), 2: ("north", "south")}
# The model axis each face's u (and, for up and down, v) runs along, and whether it runs from
# the high end; a side face's v runs down y, which nothing here cuts.
_FACE_AXES = {"north": ((0, True), None), "south": ((0, False), None),
              "east": ((2, True), None), "west": ((2, False), None),
              "up": ((0, False), (2, False)), "down": ((0, False), (2, True))}
_TURN = {"north": "east", "east": "south", "south": "west", "west": "north"}
_MIRROR = {"east": "west", "west": "east"}


def position_uv(face, frm, to):
    """A face's window from where it lies, as a block model's default uv."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    uv = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
          "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0],
          "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}[face]
    uv = [min(16.0, max(0.0, v)) for v in uv]
    if uv[0] == uv[2]:
        uv[2] = uv[0] + 0.01
    if uv[1] == uv[3]:
        uv[3] = uv[1] + 0.01
    return [round(v, 4) for v in uv]


def _r(v):
    return round(v, 4)


def _axes(face, fc):
    """The model axes a face's u and v run along, (axis, reversed) each, None for y: an up or down
    face turned with its element (turn) carries a rotation, and its window turned with it."""
    u, v = _FACE_AXES[face]
    if face in ("up", "down"):
        rot = fc.get("rotation", 0)
        turns = rot // 90 if face == "up" else {0: 0, 270: 1, 180: 2, 90: 3}[rot]
        for _ in range(turns):
            # a quarter turn takes a run along +x to +z, and one along +z to -x
            u, v = [((2, r) if a == 0 else (0, not r)) for a, r in (u, v)]
    return u, v


def _check(e, what):
    if "rotation" in e:
        raise ValueError("%s: an element with a rotation of its own" % what)


def clip(elements, axis, lo, hi):
    """The part of each element between lo and hi along axis (0 x, 2 z). The faces on a cut are
    dropped, being inside the piece, and each other face's window is cut in proportion."""
    out = []
    for e in elements:
        _check(e, "clip")
        a0, a1 = e["from"][axis], e["to"][axis]
        b0, b1 = max(a0, lo), min(a1, hi)
        if a0 == a1:
            if not lo <= a0 <= hi:
                continue
        elif b1 - b0 < 1e-6:
            continue
        n = copy.deepcopy(e)
        n["from"][axis], n["to"][axis] = _r(b0), _r(b1)
        lo_face, hi_face = _LO_HI[axis]
        if b0 > a0:
            n["faces"].pop(lo_face, None)
        if b1 < a1:
            n["faces"].pop(hi_face, None)
        span = a1 - a0
        for face, fc in n["faces"].items():
            if span == 0 or "uv" not in fc:
                continue
            for k, ax in enumerate(_axes(face, fc)):
                if ax is None or ax[0] != axis:
                    continue
                i0, i1 = (0, 2) if k == 0 else (1, 3)
                u0, u1 = fc["uv"][i0], fc["uv"][i1]
                if ax[1]:
                    t0, t1 = (a1 - b1) / span, (a1 - b0) / span
                else:
                    t0, t1 = (b0 - a0) / span, (b1 - a0) / span
                fc["uv"][i0] = _r(u0 + (u1 - u0) * t0)
                fc["uv"][i1] = _r(u0 + (u1 - u0) * t1)
        if n["faces"]:
            out.append(n)
    return out


def turn(elements):
    """The elements turned a quarter clockwise seen from above (north to east), as a blockstate's
    y = 90 turns a model: each face goes with its side, a side face keeps its window, and an up or
    down face keeps its window and turns it with the element."""
    out = []
    for e in elements:
        _check(e, "turn")
        n = copy.deepcopy(e)
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        n["from"] = [_r(16 - z1), y0, x0]
        n["to"] = [_r(16 - z0), y1, x1]
        faces = {}
        for face, fc in n["faces"].items():
            if face in ("up", "down"):
                rot = (fc.get("rotation", 0) + (90 if face == "up" else 270)) % 360
                if rot:
                    fc["rotation"] = rot
                else:
                    fc.pop("rotation", None)
            if fc.get("cullface") in _TURN:
                fc["cullface"] = _TURN[fc["cullface"]]
            faces[_TURN.get(face, face)] = fc
        n["faces"] = faces
        out.append(n)
    return out


def mirror_x(elements):
    """The elements reflected across x = 8: the east and west faces swap, and every face shows its
    texture mirrored."""
    out = []
    for e in elements:
        n = copy.deepcopy(e)
        n["from"][0], n["to"][0] = _r(16 - e["to"][0]), _r(16 - e["from"][0])
        if "rotation" in n:
            r = n["rotation"]
            r["origin"][0] = _r(16 - r["origin"][0])
            if r["axis"] in ("y", "z"):
                r["angle"] = -r["angle"]
        faces = {}
        for face, fc in n["faces"].items():
            if face in ("north", "south", "up", "down") and "uv" in fc:
                u = fc["uv"]
                fc["uv"] = [u[2], u[1], u[0], u[3]]
            if fc.get("cullface") in _MIRROR:
                fc["cullface"] = _MIRROR[fc["cullface"]]
            faces[_MIRROR.get(face, face)] = fc
        n["faces"] = faces
        out.append(n)
    return out


def _closed(piece, face, original):
    """piece with face drawn too: an end the corner's cut left open on the outside of the L. It
    takes the texture of the original's face on that side (its front or its back), or of its
    first face."""
    if face in piece["faces"]:
        return piece
    src = original["faces"].get(face) or next(iter(original["faces"].values()))
    n = copy.deepcopy(piece)
    n["faces"][face] = {"texture": src["texture"],
                        "uv": position_uv(face, n["from"], n["to"])}
    return n


def inner_corner(body):
    """An inner corner from a run's body, every element of which runs the block's width: the other
    run (the body turned to face east) comes in from the north and runs through to the back of
    each element, and the block's own run butts against it from the east. Seen from above the two
    meet in an L of each element, whose inside is the front right."""
    out = []
    for s in body:
        z0, z1 = s["from"][2], s["to"][2]
        out += clip([s], 0, 16 - z0, 16)
        for a in clip(turn([s]), 2, 0, z1):
            out.append(_closed(a, "south", s) if a["to"][2] < s["to"][0] else a)
    return out


def outer_corner(body):
    """An outer corner from a run's body: the other run (the body turned to face east) comes in
    from the south and runs through to the front of each element, and the block's own run butts
    against it from the west, so the front wraps round the north and east sides."""
    out = []
    for s in body:
        z0, z1 = s["from"][2], s["to"][2]
        out += clip([s], 0, 0, 16 - z1)
        for a in clip(turn([s]), 2, z0, 16):
            out.append(_closed(a, "north", s) if a["from"][2] > s["from"][0] else a)
    return out
