"""Keeps every face of a JSON block model inside its own texture.

A texture covers 0 to 16 in a face's UVs. Past that the game does not repeat it: it reads the
sprite that happens to lie next to it in the block atlas, so a saguaro's arm showed a white cube
with coloured dots (#465). It comes about on any box longer than a block, whether the UVs are
written out or left to the game, which then takes them from the box's own coordinates.

``wrap`` puts it right, as the texture would look if it did repeat. A face whose UVs lie wholly
past the edge, or are no longer than the texture, is only shifted; one up to ``STRETCH`` too long
is fitted to the texture; a longer one has its box cut where the texture starts again, each piece
keeping its texels' size. The cut faces between the pieces are left out.

``model_depth.separate`` runs it last over what a generator wrote, so every JSON-model generator
has it. ``python dev-env-utils/scripts/model_uv.py`` lists the models in the tree that still have
such a face (none, or ``ModelUvRangeTest`` fails), and ``--apply PATH...`` puts right models that
no generator writes.
"""
import copy
import glob
import itertools
import json
import math
import os
import sys

_REPO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
# Past this the game samples the next sprite's edge; less is rounding.
EPS = 0.01
# A face this many texels too long is fitted rather than cut: nobody sees a tenth.
STRETCH = 1.6


def _default_uv(fn, el):
    import model_depth
    return model_depth._default_uv(fn, el["from"], el["to"])


def _axes(fn, face):
    """((axis, direction), (axis, direction)): which box axis u and v run along."""
    import model_depth
    ua, ud, va, vd = model_depth._UVMAP[fn]
    turn = face.get("rotation", 0) % 360
    if turn % 180:
        raise ValueError("a face turned %d degrees has UVs past its texture" % turn)
    return ((ua, -ud), (va, -vd)) if turn else ((ua, ud), (va, vd))


def _outside(lo, hi):
    return lo < -EPS or hi > 16 + EPS


def out_of_range(el):
    """The names of the element's faces with a UV past the texture."""
    out = []
    for fn, face in el.get("faces", {}).items():
        uv = face.get("uv") or _default_uv(fn, el)
        if _outside(min(uv), max(uv)):
            out.append(fn)
    return out


def _shift_or_fit(c0, c1):
    """The two ends of a UV run moved into the texture, or None if the box must be cut."""
    lo, hi = min(c0, c1), max(c0, c1)
    if not _outside(lo, hi):
        return c0, c1
    if hi - lo > 16 + STRETCH:
        return None
    if hi - lo > 16:
        return (0, 16) if c0 < c1 else (16, 0)
    by = -16 * math.floor((lo + EPS) / 16)
    if hi + by > 16 + EPS:  # straddles an edge: slide it back to the nearer end
        by = -lo if lo < 0 else 16 - hi
    return c0 + by, c1 + by


def _cuts(el):
    """Where the element must be cut, per axis, for each piece's faces to fit the texture."""
    cuts = {0: set(), 1: set(), 2: set()}
    f, t = el["from"], el["to"]
    for fn in out_of_range(el):
        face = el["faces"][fn]
        uv = face.get("uv") or _default_uv(fn, el)
        for (axis, way), (c0, c1) in zip(_axes(fn, face), ((uv[0], uv[2]), (uv[1], uv[3]))):
            if _shift_or_fit(c0, c1) is not None:
                continue
            lo, hi = min(c0, c1), max(c0, c1)
            for k in range(math.floor(lo / 16), math.ceil(hi / 16) + 1):
                edge = 16 * k
                if lo + EPS < edge < hi - EPS:
                    frac = (edge - c0) / (c1 - c0)
                    at = f[axis] + (t[axis] - f[axis]) * (frac if way > 0 else 1 - frac)
                    cuts[axis].add(round(at, 4))
    return cuts


def wrap_element(el):
    """The element with every face inside its texture: itself, or the pieces it was cut into."""
    if not out_of_range(el):
        return [el]
    f, t = el["from"], el["to"]
    cuts = _cuts(el)
    spans = []
    for axis in range(3):
        ends = [f[axis]] + sorted(cuts[axis]) + [t[axis]]
        spans.append(list(zip(ends, ends[1:])))
    out = []
    for box in itertools.product(*spans):
        piece = copy.deepcopy(el)
        piece["from"] = [b[0] for b in box]
        piece["to"] = [b[1] for b in box]
        for fn in list(piece["faces"]):
            axis = "xyz".index({"down": "y", "up": "y", "north": "z", "south": "z",
                                "west": "x", "east": "x"}[fn])
            top = fn in ("up", "south", "east")
            if (box[axis][1] != t[axis]) if top else (box[axis][0] != f[axis]):
                del piece["faces"][fn]  # between two pieces
                continue
            face = piece["faces"][fn]
            uv = el["faces"][fn].get("uv") or _default_uv(fn, el)
            new = [0, 0, 0, 0]
            for i, (ax, way) in enumerate(_axes(fn, face)):
                c0, c1 = uv[i], uv[i + 2]
                size = t[ax] - f[ax]
                if size:
                    a, b = ((box[ax][0] - f[ax]) / size, (box[ax][1] - f[ax]) / size)
                    if way < 0:
                        a, b = 1 - b, 1 - a
                    c0, c1 = c0 + (c1 - c0) * a, c0 + (c1 - c0) * b
                new[i], new[i + 2] = _shift_or_fit(c0, c1)
            if "uv" in face or new != [round(v, 4) for v in _default_uv(fn, piece)]:
                face["uv"] = [_num(min(16, max(0, v))) for v in new]
        if piece["faces"]:
            out.append(piece)
    return out


def _num(v):
    v = round(v, 4)
    return int(v) if v == int(v) else v


def wrap_model(data):
    """Puts a model's elements right in place; whether anything changed."""
    els = data.get("elements")
    if not els or not any(out_of_range(e) for e in els):
        return False
    data["elements"] = [p for e in els for p in wrap_element(e)]
    return True


def wrap(find, written, dump):
    """Puts right the models among ``written`` that own elements; how many were changed.

    :param find: a path under the output root -> the file it was written to
    :param dump: the generator's JSON writer, ``dump(path, data)``
    """
    n = 0
    for rel in sorted({os.path.normpath(w) for w in written}):
        if not rel.startswith("models" + os.sep) or not rel.endswith(".json"):
            continue
        path = find(rel)
        if not path:
            continue
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
        if wrap_model(data):
            dump(path, data)
            n += 1
    return n


def tree_models():
    for base in ["src/main"] + sorted(glob.glob(os.path.join(_REPO, "modules", "*", "src", "main"))):
        yield from sorted(glob.glob(os.path.join(_REPO, base, "resources", "assets", "csm",
                                                 "models", "**", "*.json"), recursive=True))


def main(argv):
    if argv[:1] == ["--apply"]:
        for path in argv[1:]:
            with open(path, encoding="utf-8", newline="") as handle:
                text = handle.read()
            data = json.loads(text)
            if wrap_model(data):
                nl = "\r\n" if "\r\n" in text else "\n"
                out = json.dumps(data, indent=2, ensure_ascii=False).replace("\n", nl)
                with open(path, "w", encoding="utf-8", newline="") as handle:
                    handle.write(out + (nl if text.endswith("\n") else ""))
                print("wrapped", path)
        return 0
    bad = 0
    for path in tree_models():
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
        faces = sum(len(out_of_range(e)) for e in data.get("elements") or [])
        if faces:
            bad += 1
            print("%4d faces  %s" % (faces, os.path.relpath(path, _REPO).replace(os.sep, "/")))
    print("%d models have a face past its texture" % bad)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
