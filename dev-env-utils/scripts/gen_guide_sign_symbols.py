#!/usr/bin/env python3
"""The symbols the dynamic guide sign sets beside a destination (GuideSignSymbolType).

The bicycle destination guide signs of the 11th Edition MUTCD (D1-1b to D1-3c, D2-1a to D2-3a)
put the bicycle symbol beside each destination, or once, oversized, over the list. The symbol is
taken from the 2024 Standard Highway Signs drawing of the D2-1a, where it stands alone over the
legend: everything white inside the sign's green field, above the clear band between the
symbol and the legend, set white on transparency (the renderer tints it, as it does the arrows,
so it reads dark on a yellow patch).

What it writes:

    dev-env-utils/src/main/resources/guidesign/shields/symbol_bicycle.png   the source artwork
    .../textures/blocks/trafficaccessories/guidesign/sign_atlas.png         cell (6, 10) only

The atlas is ``GuideSignAtlasTool``'s output and stays so: the tool lists this PNG and stretches
it over the padded cell, as it does every PNG, so a full regeneration reproduces the cell. This
script stamps the one cell into the committed atlas, touching no other pixel, so the two cannot
be out of step without ``--check`` saying so.

The symbol is stretched to fill the square cell; the renderer restores its proportions from
``GuideSignSymbolType``'s aspect, which ``--check`` also compares with the drawing's.

Usage:
    py -3 gen_guide_sign_symbols.py            # write both files
    py -3 gen_guide_sign_symbols.py --check    # write nothing; exit 1 on drift
"""

import argparse
import os
import re
import sys
from collections import deque

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import shs_signs as shs  # noqa: E402

REPO = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SHIELD_DIR = os.path.join(REPO, "dev-env-utils", "src", "main", "resources", "guidesign", "shields")
ATLAS = os.path.join(REPO, "modules", "roads", "src", "main", "resources", "assets", "csm",
                     "textures", "blocks", "trafficaccessories", "guidesign", "sign_atlas.png")
SYMBOL_ENUM = os.path.join(REPO, "modules", "roads", "src", "main", "java", "com", "micatechnologies",
                           "minecraft", "csm", "trafficaccessories", "guidesign",
                           "GuideSignSymbolType.java")

# GuideSignAtlasTool's cell layout
CELL_SIZE = 64
SHIELD_PADDING = 2
#: Side of the squared source PNG
SIDE = 256

#: constant -> (2024 drawing it is cut from, atlas column, atlas row, source PNG)
SYMBOLS = {
    "BICYCLE": ("D2-1a", 6, 10, "symbol_bicycle.png"),
}


def inside_field(is_field):
    """The artwork inside the sign's coloured field: flood the non-field pixels in from the
    border (the white border and the transparent corners) and keep what it never reached."""
    h, w = is_field.shape
    other = ~is_field
    seen = np.zeros((h, w), bool)
    q = deque()
    for x in range(w):
        for y in (0, h - 1):
            if other[y, x] and not seen[y, x]:
                seen[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if other[y, x] and not seen[y, x]:
                seen[y, x] = True
                q.append((y, x))
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < h and 0 <= nx < w and not seen[ny, nx] and other[ny, nx]:
                seen[ny, nx] = True
                q.append((ny, nx))
    return other & ~seen


def build(code):
    """The symbol, white on transparency and cropped to its ink, and its width:height."""
    face = shs.recolour(shs.sign2024(code), dict(shs.SHS_PALETTE))
    px = np.array(face)
    # the 2024 green prints a little off the 2004 book's: take the field as whatever colour
    # the middle of the top margin has, which is inside the field and clear of the legend
    h, w = px.shape[:2]
    field = px[int(h * 0.08), w // 2, :3].astype(int)
    is_field = (np.abs(px[:, :, :3].astype(int) - field).sum(axis=2) < 90) & (px[:, :, 3] > 200)
    inside = inside_field(is_field)

    # the symbol is the top block of ink; the first empty row under it ends it
    per_row = inside.sum(axis=1)
    rows = np.where(per_row > 0)[0]
    top = rows[0]
    bottom = next(y for y in range(top, h) if per_row[y] == 0)
    sym = np.zeros_like(inside)
    sym[top:bottom, :] = inside[top:bottom, :]
    ys, xs = np.where(sym)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1

    # coverage, not a hard mask: the anti-aliased edge keeps its partial alpha, read off how
    # far each pixel is from the field's colour toward white
    rgb = px[y0:y1, x0:x1, :3].astype(float)
    white = np.array(shs.MOD_COLOURS["white"][:3], dtype=float)
    span = np.linalg.norm(white - field)
    cover = 1.0 - np.linalg.norm(rgb - white, axis=2) / span
    cover = np.clip(cover, 0.0, 1.0) * (px[y0:y1, x0:x1, 3] / 255.0)
    out = np.zeros((y1 - y0, x1 - x0, 4), np.uint8)
    out[:, :, :3] = 255
    out[:, :, 3] = np.round(cover * 255).astype(np.uint8)
    img = Image.fromarray(out, "RGBA")
    aspect = img.width / float(img.height)
    return img.resize((SIDE, SIDE), Image.LANCZOS), aspect


def stamped_atlas(atlas, square, col, row):
    """The atlas with cell (col, row) replaced as GuideSignAtlasTool.drawPngShield draws it."""
    cell = square.resize((CELL_SIZE - 2 * SHIELD_PADDING,) * 2, Image.LANCZOS)
    blank = Image.new("RGBA", (CELL_SIZE, CELL_SIZE), (0, 0, 0, 0))
    blank.paste(cell, (SHIELD_PADDING, SHIELD_PADDING))
    atlas.paste(blank, (col * CELL_SIZE, row * CELL_SIZE))
    return atlas


def enum_aspects():
    """The aspect each GuideSignSymbolType constant declares."""
    with open(SYMBOL_ENUM, encoding="utf-8") as fh:
        src = fh.read()
    return {m.group(1): float(m.group(2)) for m in
            re.finditer(r"^\s*([A-Z_]+)\(\d+,\s*\d+,\s*([0-9.]+)f", src, re.M)}


def same_picture(path, img):
    """Whether the file holds these pixels."""
    if not os.path.exists(path):
        return False
    cur = Image.open(path).convert("RGBA")
    return cur.size == img.size and cur.tobytes() == img.tobytes()


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true",
                    help="write nothing; exit 1 if the tree differs from what would be generated")
    args = ap.parse_args()

    atlas = Image.open(ATLAS).convert("RGBA")
    pngs, aspects = {}, {}
    for name, (code, col, row, png) in SYMBOLS.items():
        square, aspect = build(code)
        pngs[os.path.join(SHIELD_DIR, png)] = square
        aspects[name] = round(aspect, 3)
        atlas = stamped_atlas(atlas, square, col, row)

    if args.check:
        drift = [p for p, img in list(pngs.items()) + [(ATLAS, atlas)] if not same_picture(p, img)]
        declared = enum_aspects()
        for name, aspect in aspects.items():
            if abs(declared.get(name, -1) - aspect) > 0.0015:
                drift.append("GuideSignSymbolType.%s aspect %s (the drawing's is %s)"
                             % (name, declared.get(name), aspect))
        if drift:
            print("DRIFT: %d item(s) differ from the generator:" % len(drift))
            for p in drift:
                print("  " + (os.path.relpath(p, REPO) if os.path.isabs(p) else p))
            return 1
        print("the guide sign symbols match the generator (%s)"
              % ", ".join("%s %s" % kv for kv in aspects.items()))
        return 0

    for path, img in pngs.items():
        img.save(path)
        print("wrote " + os.path.relpath(path, REPO))
    atlas.save(ATLAS)
    print("stamped " + ", ".join("cell (%d, %d)" % (c, r) for _, c, r, _ in SYMBOLS.values()))
    for name, aspect in aspects.items():
        print("GuideSignSymbolType.%s aspect %sf" % (name, aspect))
    return 0


if __name__ == "__main__":
    sys.exit(main())
