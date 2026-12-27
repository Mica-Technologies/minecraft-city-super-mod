#!/usr/bin/env python3
"""
Finds the block models you can see straight through: single-sided shells, open caps, panels
with no back, a box missing the face against the wall (issue #397).

Minecraft draws every face single-sided and culls back faces, so a mesh that is a single skin,
or a shell left open where the author expected a wall or ceiling to cover it, is invisible from
the other side: from behind a meter on a pole you see the sky through it, from above a ceiling
light you look into its hollow, and in the inventory (which looks down on a model) it can draw
as a floating rim. The cure is geometry -- close the shell with the missing back or cap faces,
wound outward -- not turning culling off.

Both kinds of model are read: OBJ (Forge's loader) and JSON element models, whose elements are
turned into their faces' quads with their rotation applied, a child model taking its parent's
elements. A JSON element draws only the faces it lists, which is how most of these open backs
happen: a wall device whose boxes leave out "south" because a wall is there.

This is the repo-wide companion of ``audit_obj_models.py``. That script reads a handful of
lighting OBJs in depth (z-fighting, winding seams, UV range); this one sweeps every model under
every tree's ``assets/csm/models`` (3,400+ OBJ, 13,000+ JSON) for the one fault that a player
reports as "it has a clear back", and ranks them so the worst are read first.

What it measures, per model:

  * SEE-THROUGH -- rays cast from fourteen directions (six axes, eight corners) across the
    model's silhouette; a ray whose NEAREST hit is a back face draws nothing, so you look through
    the model there. Reported as the worst direction's share of the rays that hit the model.
  * MOUNTED -- the same, for the directions in which the model touches the block boundary it
    would be mounted against (a ceiling light looking down from above, a wall sconce from inside
    the wall). ``audit_obj_models.py`` excuses these outright; here they are reported in their
    own column, because a fixture is not always mounted against a full opaque block: under a
    slab, a glass ceiling or a pole bracket, and in the inventory, the open side shows.
  * OPEN EDGES -- edges used by exactly one triangle, i.e. the surface is not closed there.
    Counted, not judged: a lattice of boxes that merely touch each other is open in this sense
    and perfectly solid to the eye. The see-through share is the number that means something.
  * SINGLE-SIDED PANELS -- connected pieces that are flat (one plane) with open edges and no
    back face: a card that vanishes edge-on and from behind.

Usage:
    py -3 audit_model_closure.py                     # every OBJ in every tree, worst first
    py -3 audit_model_closure.py --kind json         # every JSON block model instead (or "all")
    py -3 audit_model_closure.py --threshold 0.05    # flag above 5% (default 0.10)
    py -3 audit_model_closure.py --mounted           # flag the mounted directions too
    py -3 audit_model_closure.py --folder utilities  # only paths containing this text
    py -3 audit_model_closure.py --json out.json     # every model's numbers, for diffing
    py -3 audit_model_closure.py <a.obj> <b.json>    # specific files, every line printed
    py -3 audit_model_closure.py --max-flagged N     # exit 1 when more than N are flagged

Reading it: a share near 1.0 in one direction is a single skin seen from behind (or an open cap
seen into); a few percent is usually a seam or a deliberately open mouth (a shade, a cage) and
wants a look in game before anything is changed. A file that is one PART of a block (a mast arm
cell, a water tower band, the ring a pole cap wears round its shaft) is open where it meets the
next part by design and scores high on its own: judge the whole block, not the file. Identical
files (the stub families repeat) are measured once.
"""

import argparse
import hashlib
import json
import math
import os
import sys

import numpy as np

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)
import csm_layout as layout  # noqa: E402

REPO_ROOT = layout.REPO_ROOT

#: The six axes and the eight corners: the views a player actually takes of a block.
VIEW_DIRECTIONS = ([(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
                   + [(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)])
RAY_GRID = 28
QUANT = 1e-4
#: Triangles per Moller-Trumbore batch; keeps the (triangles x rays) arrays small.
CHUNK = 1024


def load(path):
    """Triangles of a model as an (n, 3, 3) float array in block units."""
    if path.endswith(".json"):
        return load_json(path)
    return load_obj(path)


#: A JSON element face: its outward normal and the corners, each picking the element's min (0)
#: or max (1) on x, y and z.
FACE_CORNERS = {
    "down": ((0, -1, 0), [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)]),
    "up": ((0, 1, 0), [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)]),
    "north": ((0, 0, -1), [(0, 0, 0), (0, 1, 0), (1, 1, 0), (1, 0, 0)]),
    "south": ((0, 0, 1), [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)]),
    "west": ((-1, 0, 0), [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)]),
    "east": ((1, 0, 0), [(1, 0, 0), (1, 1, 0), (1, 1, 1), (1, 0, 1)]),
}


def _resolve_model(ref, here):
    """A model reference to a file in some tree, or None for vanilla's and missing ones."""
    if ref.startswith("minecraft:") or ":" not in ref and not ref.startswith("csm"):
        return None
    rel = ref.split(":", 1)[-1]
    if not rel.startswith(("block/", "item/")):
        rel = "block/" + rel
    found = layout.resolve_asset("models/%s.json" % rel)
    return found if found and os.path.abspath(found) != os.path.abspath(here) else None


def json_elements(path, depth=0):
    """A JSON model's elements, a child taking its parent's when it has none of its own."""
    try:
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
    except (OSError, ValueError):
        return []
    if "elements" in data:
        return data["elements"]
    parent = data.get("parent")
    if parent and depth < 8:
        found = _resolve_model(parent, path)
        if found:
            return json_elements(found, depth + 1)
    return []


def _rotate(points, rotation):
    if not rotation:
        return points
    angle = math.radians(float(rotation.get("angle", 0.0)))
    if abs(angle) < 1e-9:
        return points
    axis = "xyz".index(rotation.get("axis", "y"))
    origin = np.array(rotation.get("origin", [8, 8, 8]), dtype=np.float64)
    c, s = math.cos(angle), math.sin(angle)
    if axis == 0:
        m = np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    elif axis == 1:
        m = np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    else:
        m = np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
    return (points - origin) @ m.T + origin


def load_json(path):
    tris = []
    for element in json_elements(path):
        lo = np.array(element.get("from", [0, 0, 0]), dtype=np.float64)
        hi = np.array(element.get("to", [16, 16, 16]), dtype=np.float64)
        for face in element.get("faces", {}):
            if face not in FACE_CORNERS:
                continue
            outward, corners = FACE_CORNERS[face]
            quad = np.array([[hi[i] if pick[i] else lo[i] for i in range(3)]
                             for pick in corners])
            quad = _rotate(quad, element.get("rotation"))
            want = _rotate(np.array([outward], dtype=np.float64)
                           + np.array(element.get("rotation", {}).get("origin", [8, 8, 8]),
                                      dtype=np.float64), element.get("rotation"))[0] \
                - np.array(element.get("rotation", {}).get("origin", [8, 8, 8]), dtype=np.float64)
            for tri in ((quad[0], quad[1], quad[2]), (quad[0], quad[2], quad[3])):
                n = np.cross(tri[1] - tri[0], tri[2] - tri[0])
                if np.linalg.norm(n) < 1e-12:
                    continue
                tris.append(tri if n @ want > 0 else (tri[0], tri[2], tri[1]))
    if not tris:
        return np.zeros((0, 3, 3))
    return np.array(tris, dtype=np.float64) / 16.0


def load_obj(path):
    """Triangles of an OBJ as an (n, 3, 3) float array, polygons fanned."""
    positions, faces = [], []
    with open(path, encoding="utf-8", errors="replace") as handle:
        for line in handle:
            parts = line.split()
            if not parts:
                continue
            if parts[0] == "v":
                positions.append([float(v) for v in parts[1:4]])
            elif parts[0] == "f":
                idx = [int(p.split("/")[0]) for p in parts[1:]]
                idx = [i - 1 if i > 0 else len(positions) + i for i in idx]
                for k in range(1, len(idx) - 1):
                    faces.append((idx[0], idx[k], idx[k + 1]))
    if not faces:
        return np.zeros((0, 3, 3))
    pos = np.array(positions, dtype=np.float64)
    return pos[np.array(faces)]


def open_edges_and_panels(tris):
    """(open edge count, single-sided flat panels) for a triangle soup."""
    keys = np.round(tris / QUANT).astype(np.int64)
    edge_uses = {}
    for t in range(len(keys)):
        a, b, c = (tuple(k) for k in keys[t])
        for e in ((a, b), (b, c), (c, a)):
            edge_uses.setdefault(frozenset(e), []).append(t)
    open_edges = sum(1 for uses in edge_uses.values() if len(uses) == 1)

    # Connected pieces through shared edges.
    parent = list(range(len(keys)))

    def find(i):
        while parent[i] != i:
            parent[i] = parent[parent[i]]
            i = parent[i]
        return i

    for uses in edge_uses.values():
        for other in uses[1:]:
            ra, rb = find(uses[0]), find(other)
            if ra != rb:
                parent[ra] = rb
    pieces = {}
    for t in range(len(keys)):
        pieces.setdefault(find(t), []).append(t)

    normals = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    lengths = np.linalg.norm(normals, axis=1)
    panels = 0
    for members in pieces.values():
        m = np.array(members)
        good = m[lengths[m] > 1e-12]
        if len(good) == 0:
            continue
        n = normals[good] / lengths[good, None]
        if np.all(n @ n[0] > 0.999):
            d = np.einsum("ij,ij->i", n, tris[good, 0])
            if np.ptp(d) < 1e-4:
                panels += 1
    return open_edges, panels


def see_through(tris, samples=RAY_GRID):
    """Per view direction: (direction, back-first rays, rays that hit, mounted)."""
    if len(tris) == 0:
        return []
    v0 = tris[:, 0]
    e1 = tris[:, 1] - v0
    e2 = tris[:, 2] - v0
    normals = np.cross(e1, e2)
    lengths = np.linalg.norm(normals, axis=1)
    keep = lengths > 1e-12
    v0, e1, e2 = v0[keep], e1[keep], e2[keep]
    normals = normals[keep] / lengths[keep, None]
    if len(v0) == 0:
        return []

    verts = tris.reshape(-1, 3)
    lo, hi = verts.min(axis=0), verts.max(axis=0)
    centre, radius = (lo + hi) / 2.0, float(np.linalg.norm(hi - lo)) / 2.0 + 1e-3
    touches_max = [bool((verts[:, i] > 1.0 - 1e-4).any()) for i in range(3)]
    touches_min = [bool((verts[:, i] < 1e-4).any()) for i in range(3)]

    def mounted(direction):
        for i, component in enumerate(direction):
            if component < 0 and touches_max[i]:
                return True
            if component > 0 and touches_min[i]:
                return True
        return False

    results = []
    steps = np.linspace(-radius, radius, samples)
    grid_u, grid_w = np.meshgrid(steps, steps)
    for direction in VIEW_DIRECTIONS:
        d = np.array(direction, dtype=np.float64)
        d /= np.linalg.norm(d)
        helper = np.array([0.0, 1.0, 0.0]) if abs(d[1]) < 0.9 else np.array([1.0, 0.0, 0.0])
        u = np.cross(d, helper)
        u /= np.linalg.norm(u)
        w = np.cross(d, u)
        origins = (centre - d * radius * 2.0
                   + grid_u.reshape(-1, 1) * u + grid_w.reshape(-1, 1) * w)
        # The nearest hit of any facing, and the nearest FRONT-facing hit. A ray is drawn when a
        # front face is (within a hair of) the nearest thing it meets, which keeps a double-sided
        # panel -- a plane and its reverse at one depth, the usual way to model glass -- from
        # counting as see-through on the toss of which of the two came first.
        best = np.full(len(origins), np.inf)
        best_front_t = np.full(len(origins), np.inf)
        for start in range(0, len(v0), CHUNK):
            a = v0[start:start + CHUNK]
            b1 = e1[start:start + CHUNK]
            b2 = e2[start:start + CHUNK]
            nn = normals[start:start + CHUNK]
            pvec = np.cross(d, b2)                       # (t, 3)
            det = np.einsum("ij,ij->i", b1, pvec)        # (t,)
            ok = np.abs(det) > 1e-12
            if not ok.any():
                continue
            a, b1, b2, nn, pvec, det = a[ok], b1[ok], b2[ok], nn[ok], pvec[ok], det[ok]
            inv = 1.0 / det
            tvec = origins[None, :, :] - a[:, None, :]   # (t, r, 3)
            uu = np.einsum("trk,tk->tr", tvec, pvec) * inv[:, None]
            qvec = np.cross(tvec, b1[:, None, :])        # (t, r, 3)
            vv = (qvec @ d) * inv[:, None]
            tt = np.einsum("trk,tk->tr", qvec, b2) * inv[:, None]
            hit = (uu >= 0) & (vv >= 0) & (uu + vv <= 1) & (tt > 1e-6)
            tt = np.where(hit, tt, np.inf)
            best = np.minimum(best, tt.min(axis=0))
            front = (nn @ d) < 0.0
            if front.any():
                best_front_t = np.minimum(best_front_t, tt[front].min(axis=0))
        seen = np.isfinite(best)
        through = seen & ~(best_front_t <= best + 1e-4)
        results.append((direction, int(through.sum()), int(seen.sum()), mounted(direction)))
    return results


def model_files(kind="obj", folder_filter=None):
    """Every model of a kind ("obj", "json" or "all") under every tree's models/. JSON models
    are block models only: an item model drawn from a texture has no geometry to read."""
    suffixes = {"obj": (".obj",), "json": (".json",), "all": (".obj", ".json")}[kind]
    files = []
    for _module, path, rel in layout.walk_assets("models", suffixes=suffixes):
        if rel.endswith(".json") and not rel.startswith("models/block/"):
            continue
        if folder_filter and folder_filter not in rel:
            continue
        files.append(path)
    return sorted(files)


def measure(path, samples):
    tris = load(path)
    open_edges, panels = open_edges_and_panels(tris) if len(tris) else (0, 0)
    rays = see_through(tris, samples)
    worst_open = max(((c / s if s else 0.0), dr) for dr, c, s, m in rays if not m) \
        if any(not m for *_x, m in rays) else (0.0, None)
    worst_mounted = max(((c / s if s else 0.0), dr) for dr, c, s, m in rays if m) \
        if any(m for *_x, m in rays) else (0.0, None)
    return {
        "triangles": int(len(tris)),
        "open_edges": int(open_edges),
        "panels": int(panels),
        "open_share": round(worst_open[0], 4),
        "open_direction": worst_open[1],
        "mounted_share": round(worst_mounted[0], 4),
        "mounted_direction": worst_mounted[1],
        "directions": [[list(dr), c, s, m] for dr, c, s, m in rays],
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("paths", nargs="*", help="specific OBJ files (default: every tree)")
    parser.add_argument("--threshold", type=float, default=0.10,
                        help="flag a model whose worst direction is see-through above this share")
    parser.add_argument("--mounted", action="store_true",
                        help="also flag see-through in directions the model mounts against")
    parser.add_argument("--kind", choices=("obj", "json", "all"), default="obj",
                        help="which models to sweep when no files are named (default obj)")
    parser.add_argument("--folder", help="only model paths containing this text")
    parser.add_argument("--rays", type=int, default=RAY_GRID, help="rays per side per direction")
    parser.add_argument("--json", help="write every model's numbers here")
    parser.add_argument("--max-flagged", type=int, default=None,
                        help="exit 1 when more than this many models are flagged")
    args = parser.parse_args()

    explicit = bool(args.paths)
    paths = ([os.path.abspath(p) for p in args.paths] if explicit
             else model_files(args.kind, args.folder))
    by_hash, results = {}, {}
    for number, path in enumerate(paths, 1):
        with open(path, "rb") as handle:
            digest = hashlib.sha1(handle.read()).hexdigest()
        if digest not in by_hash:
            by_hash[digest] = measure(path, args.rays)
        results[path] = by_hash[digest]
        if not explicit and number % 250 == 0:
            print("  ... %d / %d" % (number, len(paths)), file=sys.stderr)

    def share(r):
        return max(r["open_share"], r["mounted_share"] if args.mounted else 0.0)

    flagged = sorted((p for p, r in results.items() if explicit or share(r) > args.threshold),
                     key=lambda p: -share(results[p]))
    for path in flagged:
        r = results[path]
        rel = os.path.relpath(path, REPO_ROOT).replace(os.sep, "/")
        mark = "SEE " if share(r) > args.threshold else "ok  "
        print("%s open=%5.1f%% %-13s mounted=%5.1f%% %-13s edges=%-5d panels=%-3d tris=%-5d %s"
              % (mark, 100 * r["open_share"], tuple(r["open_direction"] or ()),
                 100 * r["mounted_share"], tuple(r["mounted_direction"] or ()),
                 r["open_edges"], r["panels"], r["triangles"], rel))
    if not explicit:
        print("%d model files (%d distinct), %d flagged above %.0f%%%s"
              % (len(paths), len(by_hash), len(flagged), 100 * args.threshold,
                 " counting mounted directions" if args.mounted else ""))
    if args.json:
        with open(args.json, "w", encoding="utf-8", newline="\n") as handle:
            json.dump({os.path.relpath(p, REPO_ROOT).replace(os.sep, "/"): r
                       for p, r in sorted(results.items())}, handle, indent=1)
    if args.max_flagged is not None and len(flagged) > args.max_flagged:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
