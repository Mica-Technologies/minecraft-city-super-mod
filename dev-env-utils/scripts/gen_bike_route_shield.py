#!/usr/bin/env python3
"""The bicycle route markers (MUTCD M1-8 and M1-9) for the shared sign atlas.

Every other marker in `sign_atlas.png` came from a public-domain SVG on Commons, but there is
no blank M1-8 there worth using and the book draws the sign itself, numerals and all. So this
takes the book's own M1-8 -- the white 12 x 18 plate, the green oval and the bicycle symbol --
paints out its sample "13" with the oval's green, since the renderer sets the number, and
squares the result on transparency for the atlas cell.

The U.S. Bicycle Route marker (M1-9) has no 2024 drawing, and the 2004 book's is the superseded
black design with the number above the bicycle. The 11th Edition redrew it: green, with US and
the bicycle in a white shield and the number in a white panel below (Section 9D.07). So this
cuts it from the MUTCD's own vector figure (Figure 9D-1, sheet 3, in the Rev 1 Part 9 PDF that
shs_pavement.py fetches), measures the four placement values off its sample "23" and paints
the numerals out with the panel's white.

What it writes:

    dev-env-utils/src/main/resources/guidesign/shields/bikeroute.png     M1-8 source artwork
    dev-env-utils/src/main/resources/guidesign/shields/usbikeroute.png   M1-9 source artwork
    .../textures/blocks/trafficaccessories/guidesign/sign_atlas.png      cells (5, 10), (7, 10)

The atlas is `GuideSignAtlasTool`'s output and stays so -- the tool lists these PNGs and
reproduces the cells on a full regeneration. This script stamps the two cells into the
committed atlas so they cannot be out of step without `--check` saying so, and touches no other
pixel.

It also prints the four placement numbers `GuideSignShieldType.BIKE_ROUTE` and `US_BIKE_ROUTE`
carry. The markers are not in `measure_shield_legends.py`'s MARKERS (that script is for the
state, DC and province markers), so this is where they come from. After a change here, run
gen_route_markers.py: the Dynamic Route Marker Sign's faces are cut from these cells.

Usage:
    python gen_bike_route_shield.py            # write both files
    python gen_bike_route_shield.py --check    # write nothing; exit 1 on drift
"""

import argparse
import os
import sys
from collections import deque

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import shs_signs as shs  # noqa: E402

REPO = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SHIELDS_DIR = os.path.join(REPO, "dev-env-utils", "src", "main", "resources", "guidesign",
                           "shields")
SHIELD_PNG = os.path.join(SHIELDS_DIR, "bikeroute.png")
US_SHIELD_PNG = os.path.join(SHIELDS_DIR, "usbikeroute.png")
ATLAS = os.path.join(REPO, "modules", "roads", "src", "main", "resources", "assets", "csm",
                     "textures", "blocks", "trafficaccessories", "guidesign", "sign_atlas.png")

# Where the marker lives in the atlas, and how GuideSignAtlasTool lays a cell out.
CELL_COL, CELL_ROW = 5, 10
US_CELL_COL, US_CELL_ROW = 7, 10
CELL_SIZE = 64
SHIELD_PADDING = 2

#: Side of the squared source PNG. The tool stretches a PNG to fill the padded cell, so the
#: source is already square and the marker sits centred on transparency inside it.
SIDE = 256

#: The book page the M1-8 is drawn on, and which sign on it.
BOOK_CHAPTER, BOOK_PAGE, BOOK_PICK = "Guide", 8, 0

#: How tall the M1-9 is rendered before it is squared, in pixels.
US_RENDER_HEIGHT = 2000


def _face():
    """The book's M1-8, palette-mapped onto the mod's colours as every other face is."""
    return shs.recolour(shs.book_sign(BOOK_CHAPTER, BOOK_PAGE, BOOK_PICK),
                        dict(shs.SHS_PALETTE))


def _inside_oval(px, is_green):
    """The marker's white artwork that is INSIDE the green oval: the bicycle and the numerals.

    Found by flooding the non-green pixels in from the border -- that reaches the white plate
    and everything outside it, and stops at the oval -- and taking what it never reached. A
    plain "white pixel" test cannot do this: the plate is white too.
    """
    h, w = is_green.shape
    not_green = ~is_green
    seen = np.zeros((h, w), bool)
    q = deque()
    for x in range(w):
        for y in (0, h - 1):
            if not_green[y, x] and not seen[y, x]:
                seen[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not_green[y, x] and not seen[y, x]:
                seen[y, x] = True
                q.append((y, x))
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < h and 0 <= nx < w and not seen[ny, nx] and not_green[ny, nx]:
                seen[ny, nx] = True
                q.append((ny, nx))
    return not_green & ~seen


def build():
    """The squared source PNG, and the placement the book's numerals imply."""
    face = _face()
    w, h = face.size
    px = np.array(face)
    green = np.array(shs.MOD_COLOURS["green"][:3])
    is_green = ((np.abs(px[:, :, :3].astype(int) - green).sum(axis=2) < 90)
                & (px[:, :, 3] > 200))
    inside = _inside_oval(px, is_green)

    ys, xs = np.where(is_green)
    oy0, oy1 = ys.min(), ys.max()

    # The bicycle is above the middle and the numerals below it, with a clear row between.
    per_row = inside.sum(axis=1)
    mid = (oy0 + oy1) // 2
    gap = next(y for y in range(mid - (oy1 - oy0) // 8, oy1) if per_row[y] == 0)
    numerals = np.zeros_like(inside)
    numerals[gap:, :] = inside[gap:, :]
    ys, xs = np.where(numerals)
    nx0, nx1, ny0, ny1 = xs.min(), xs.max(), ys.min(), ys.max()

    placement = {
        "cap": (ny1 - ny0 + 1) / float(h),
        "cy": ((ny0 + ny1) / 2.0) / float(h),
        "width": (nx1 - nx0 + 1) / float(w),
        "cx": ((nx0 + nx1) / 2.0) / float(w),
    }

    # Paint the sample number out with the oval's green.
    pad = int(0.010 * h)
    band = np.zeros_like(inside)
    band[max(oy0, ny0 - pad):min(oy1, ny1 + pad) + 1, :] = True
    paint = band & (inside | is_green)
    px[:, :, :3] = np.where(paint[:, :, None], green.astype(px.dtype), px[:, :, :3])
    clean = Image.fromarray(px, "RGBA")

    marker_w = int(round(w * SIDE / float(h)))
    square = Image.new("RGBA", (SIDE, SIDE), (0, 0, 0, 0))
    square.alpha_composite(clean.resize((marker_w, SIDE), Image.LANCZOS),
                           ((SIDE - marker_w) // 2, 0))
    placement["k"] = marker_w / float(SIDE)
    return square, placement


def _figure_m1_9():
    """The M1-9 on Figure 9D-1's third sheet: the page, the sign's rect and its number panel's.

    The sign is the green fill around the one white panel about twice as wide as tall (the
    number's); nothing else on the sheet is shaped like it."""
    import shs_pavement as sp
    doc = sp._doc(sp._fetch(sp.MUTCD_URL % "part9r1", "mutcd_part9r1.pdf"))
    page = next(p for p in doc if "Figure 9D-1." in p.get_text()
                and "Sheet 3 of 3" in p.get_text())
    fills = [(d["rect"], d["fill"]) for d in page.get_drawings() if d.get("fill")]
    panel = next(r for r, f in fills if min(f) > 0.95 and 1.8 < r.width / r.height < 2.1
                 and 60 < r.width < 100)
    sign = max((r for r, f in fills if f[0] < 0.1 and f[1] > 0.3 and r.contains(panel)),
               key=lambda r: r.width * r.height)
    return page, sign, panel


def build_us():
    """The M1-9 cut from the MUTCD figure, numerals painted out, squared on transparency."""
    import fitz
    page, sign, panel = _figure_m1_9()
    zoom = US_RENDER_HEIGHT / sign.height
    pix = page.get_pixmap(clip=sign, matrix=fitz.Matrix(zoom, zoom), alpha=False)
    rgb = np.frombuffer(pix.samples, np.uint8).reshape(pix.height, pix.width, 3)
    h, w = rgb.shape[:2]
    # The figure is green and white only: its red channel says how white each pixel is.
    t = (rgb[:, :, 0].astype(np.float64) / 255.0)[:, :, None]
    green = np.array(shs.MOD_COLOURS["green"][:3], np.float64)
    white = np.array(shs.MOD_COLOURS["white"][:3], np.float64)
    px = np.zeros((h, w, 4), np.float64)
    px[:, :, :3] = green * (1.0 - t) + white * t
    px[:, :, 3] = 255.0

    # Outside the rounded corners is the page's white: flood it in from the corners.
    light = t[:, :, 0] > 0.6
    seen = np.zeros((h, w), bool)
    q = deque((y, x) for y, x in ((0, 0), (0, w - 1), (h - 1, 0), (h - 1, w - 1)) if light[y, x])
    for y, x in q:
        seen[y, x] = True
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < h and 0 <= nx < w and not seen[ny, nx] and light[ny, nx]:
                seen[ny, nx] = True
                q.append((ny, nx))
    px[:, :, 3] = np.where(seen, 0.0, 255.0)

    # The sample "23": the green inside the number panel, kept clear of the panel's edges.
    x0, x1 = (panel.x0 - sign.x0) * zoom, (panel.x1 - sign.x0) * zoom
    y0, y1 = (panel.y0 - sign.y0) * zoom, (panel.y1 - sign.y0) * zoom
    inset = 0.08 * (y1 - y0)
    box = np.zeros((h, w), bool)
    box[int(y0 + inset):int(y1 - inset), int(x0 + inset):int(x1 - inset)] = True
    ys, xs = np.where(box & (t[:, :, 0] < 0.5))
    nx0, nx1, ny0, ny1 = xs.min(), xs.max(), ys.min(), ys.max()
    placement = {
        "cap": (ny1 - ny0 + 1) / float(h),
        "cy": ((ny0 + ny1) / 2.0) / float(h),
        # The width the renderer may fill: the panel's, less its inset, not the sample's.
        "width": (x1 - x0 - 2 * inset) / float(w),
        "cx": ((x0 + x1) / 2.0) / float(w),
    }
    px[:, :, :3] = np.where(box[:, :, None], white, px[:, :, :3])

    clean = Image.fromarray(px.round().astype(np.uint8), "RGBA")
    marker_w = int(round(w * SIDE / float(h)))
    square = Image.new("RGBA", (SIDE, SIDE), (0, 0, 0, 0))
    square.alpha_composite(clean.resize((marker_w, SIDE), Image.LANCZOS),
                           ((SIDE - marker_w) // 2, 0))
    placement["k"] = marker_w / float(SIDE)
    return square, placement


def enum_values(p):
    """The four numbers GuideSignShieldType.BIKE_ROUTE carries, as fractions of the CELL."""
    padf = SHIELD_PADDING / float(CELL_SIZE)
    span = (CELL_SIZE - 2 * SHIELD_PADDING) / float(CELL_SIZE)
    return {
        "routeTextMaxFraction": round(p["width"] * p["k"] * span, 2),
        "routeTextCapFraction": round(p["cap"] * span, 2),
        "routeTextCenterX": round(padf + (0.5 + (p["cx"] - 0.5) * p["k"]) * span, 3),
        "routeTextCenterY": round(padf + p["cy"] * span, 3),
    }


def stamped_atlas(cells):
    """The committed atlas with each ((col, row), square) cell replaced, and nothing else."""
    atlas = Image.open(ATLAS).convert("RGBA")
    for (col, row), square in cells:
        cell = square.resize((CELL_SIZE - 2 * SHIELD_PADDING,) * 2, Image.LANCZOS)
        box = (col * CELL_SIZE, row * CELL_SIZE, (col + 1) * CELL_SIZE, (row + 1) * CELL_SIZE)
        blank = Image.new("RGBA", (CELL_SIZE, CELL_SIZE), (0, 0, 0, 0))
        blank.paste(cell, (SHIELD_PADDING, SHIELD_PADDING))
        atlas.paste(blank, box)
    return atlas


def _same(path, img):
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

    square, placement = build()
    us_square, us_placement = build_us()
    atlas = stamped_atlas((((CELL_COL, CELL_ROW), square),
                           ((US_CELL_COL, US_CELL_ROW), us_square)))
    values = enum_values(placement)
    us_values = enum_values(us_placement)
    files = ((SHIELD_PNG, square), (US_SHIELD_PNG, us_square), (ATLAS, atlas))

    if args.check:
        drift = [p for p, img in files if not _same(p, img)]
        if drift:
            print("DRIFT: %d file(s) differ from the generator:" % len(drift))
            for p in drift:
                print("  " + os.path.relpath(p, REPO))
            return 1
        print("the bike route markers match the generator")
        print("BIKE_ROUTE placement: " + ", ".join("%s=%s" % kv for kv in values.items()))
        print("US_BIKE_ROUTE placement: " + ", ".join("%s=%s" % kv for kv in us_values.items()))
        return 0

    for path, img in files:
        img.save(path)
    print("Wrote %s and %s and stamped atlas cells (%d, %d) and (%d, %d)"
          % (os.path.relpath(SHIELD_PNG, REPO), os.path.relpath(US_SHIELD_PNG, REPO),
             CELL_COL, CELL_ROW, US_CELL_COL, US_CELL_ROW))
    for name, vals in (("BIKE_ROUTE", values), ("US_BIKE_ROUTE", us_values)):
        print("GuideSignShieldType.%s placement:" % name)
        for k, v in vals.items():
            print("  %-22s %s" % (k, v))
    return 0


if __name__ == "__main__":
    sys.exit(main())
