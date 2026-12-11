"""Draws the sign plates a crosswalk push button can carry (issue #412).

The US push buttons (Campbell Guardian, Polara iN2 and the PedSafety housing) draw a sign plate
above the button. Its legend used to be fixed: the R10-3e family, hand-drawn, with the
direction arrow picked by the button's ``arrowdir`` (0 left, 1 right, 2 both, 3 none). The
Signal Configuration Tool now cycles the plate through the designs below as well; each is read
from its 2024 Standard Highway Signs drawing (``shs_signs.sign2024``), the 11th Edition design.

A design whose drawing has a direction arrow is written four times, one per ``arrowdir``: the
arrow as drawn, mirrored, both ways (drawn and mirrored together) and taken out. The arrow is
found as the dark shape on the face, at least a fifth of its width, that is short and has a head: a part at least two and
a half times as tall as the median of its columns. A full-width divider has no head, the
border is as tall as the sign, and a word's letters are short. Only that shape moves, mirrored
about its own centre, so the words beside it (R10-3a's STREET) stay as they read. A short arrow
beside a word has no two-way form, so "both" keeps it as drawn.

Each face is stored at 256 x 256, the size of the hand-drawn R10-3e faces, on the plate's model
face (7 x 9 sixteenths of a block, the whole texture stretched over it). The drawing is cropped
to the sign's edge and stretched over the whole face, as the hand-drawn R10-3e faces are: the
housing textures have that original sign painted under the plate, so any part of the face left
transparent beside a narrower sign shows the old one through it. A 9 x 12 design reads about 30%
wider than drawn; a 9 x 15 one about as drawn.

The street-name plates, R10-3f to R10-3i, end PUSH BUTTON TO CROSS with the name of the street
the button crosses; their drawings carry a sample one (Maple Drive). Its line, the lowest line
of words in the bottom panel, is painted out to the panel's background, and the player's own
name is drawn there by the button's renderer (``TileEntityTrafficSignalAPSRenderer``). Where to
draw it is measured here, before the paint-out, and is a contract with ``PushButtonPlate.java``:
the name's centre (the panel's centre across, the capitals' centre down), its cap height (the
first capital's, so a descender does not count) and the widest it may run (the panel's inside
width at those rows less half a cap height each side), all as fractions of the face, plus the
ink and the stretch the face puts on the drawing. ``--fragments`` prints them as Java, and
``--check`` fails if the enum's numbers differ.

Usage:
    py -3 gen_push_button_plates.py               write the textures
    py -3 gen_push_button_plates.py --check       fail if a committed texture or the enum's
                                                  street-name numbers differ
    py -3 gen_push_button_plates.py --fragments   print the enum's street-name numbers
"""
import argparse
import io
import os
import re
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

import shs_signs as shs

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'modules', 'roads', 'src', 'main', 'resources', 'assets', 'csm',
                   'textures', 'blocks', 'trafficsignals', 'shared_textures')
ENUM = os.path.join(ROOT, 'modules', 'roads', 'src', 'main', 'java', 'com',
                    'micatechnologies', 'minecraft', 'csm', 'trafficsignals',
                    'PushButtonPlate.java')

# The plate's model face, in sixteenths: the drawing is stretched over it whatever its aspect.
FACE_W, FACE_H = 7.0, 9.0

# (texture name, designation, has an arrow). Names are a contract with PushButtonPlate.java:
# the enum's texture names are these.
PLATES = [
    ('push_button_plate_r10-3', 'R10-3', True),
    ('push_button_plate_r10-3a', 'R10-3a', True),
    ('push_button_plate_r10-3b', 'R10-3b', True),
    ('push_button_plate_r10-3c', 'R10-3c', True),
    ('push_button_plate_r10-3d', 'R10-3d', True),
    ('push_button_plate_r10-3e', 'R10-3e', True),
    ('push_button_plate_r10-4', 'R10-4', True),
    ('push_button_plate_r10-4a', 'R10-4a', True),
    ('push_button_plate_r10-24', 'R10-24', False),
    ('push_button_plate_r10-25', 'R10-25', False),
    ('push_button_plate_r10-26', 'R10-26', True),
    ('push_button_plate_r10-3f', 'R10-3f', True),
    ('push_button_plate_r10-3g', 'R10-3g', True),
    ('push_button_plate_r10-3h', 'R10-3h', True),
    ('push_button_plate_r10-3i', 'R10-3i', True),
]

# The plates whose last line is a street name the player types, by designation -> enum constant.
STREET_NAME = {'R10-3f': 'R10_3F', 'R10-3g': 'R10_3G', 'R10-3h': 'R10_3H', 'R10-3i': 'R10_3I'}

# How far the enum's numbers may stray from the drawing's before --check fails.
NUMBER_TOLERANCE = 0.002

# Pieces a drawing has lost, copied from another that has them: designation -> [(source
# designation, source box (left, top, right, bottom), destination's top-left)]. The 2024 R10-3g
# drawing's Vehicles has no i ("Veh cles"); its words stand exactly as R10-3f's do, 28 pixels to
# the right, so the i is taken from R10-3f.
PATCHES = {
    'R10-3g': [('R10-3f', (644, 340, 659, 430), (672, 340))],
}


def _drawing(code):
    """The 2024 drawing of ``code``, patched (``PATCHES``) and recoloured to the mod's palette."""
    img = shs.sign2024(code).convert('RGBA')
    for source, box, at in PATCHES.get(code, ()):
        img.paste(shs.sign2024(source).convert('RGBA').crop(box), at)
    return shs.recolour(img, PALETTE)

# The suffix for each arrowdir, 0 to 3.
ARROW_SUFFIXES = ('_l', '_r', '_lr', '_none')

SIZE = 256

PALETTE = dict(shs.SHS_PALETTE)
PALETTE.update({(0, 111, 84): shs.MOD_COLOURS['green'],
                (247, 146, 29): shs.MOD_COLOURS['orange']})


def _arrow_mask(img):
    """The arrow's pixels as a boolean mask, or None. ``img`` is the full-size RGBA drawing."""
    a = np.asarray(img.convert('RGBA')).astype(np.int32)
    dark = (a[..., 3] > 128) & (a[..., :3].sum(axis=-1) < 200)
    labels, count = ndimage.label(dark)
    h, w = dark.shape
    best, best_w = None, 0
    for index, sl in enumerate(ndimage.find_objects(labels), start=1):
        ys, xs = sl
        bw, bh = xs.stop - xs.start, ys.stop - ys.start
        if bw < 0.18 * w or bh > 0.2 * h:
            continue
        part = labels[sl] == index
        cols = part.sum(axis=0)
        cols = cols[cols > 0]
        if cols.max() < 2.5 * np.median(cols):
            continue                    # a divider: no head
        if bw > best_w:
            best, best_w = index, bw
    return None if best is None else labels == best


def _with_arrow(img, mask, which):
    """``img`` with its arrow as drawn ('drawn'), mirrored, both ways, or taken out."""
    if which == 'drawn':
        return img
    a = np.asarray(img.convert('RGBA')).copy()
    ys, xs = np.nonzero(mask)
    x0, x1 = xs.min(), xs.max()
    y0, y1 = ys.min(), ys.max()
    # The background under the arrow: the commonest colour round it in its box.
    box = a[y0:y1 + 1, x0:x1 + 1]
    around = box[~mask[y0:y1 + 1, x0:x1 + 1]]
    colours, counts = np.unique(around.reshape(-1, 4), axis=0, return_counts=True)
    background = colours[counts.argmax()]
    ink = np.median(a[mask], axis=0).astype(np.uint8) if which != 'none' else None
    flipped = np.zeros_like(mask)
    flipped[y0:y1 + 1, x0:x1 + 1] = mask[y0:y1 + 1, x0:x1 + 1][:, ::-1]
    if which in ('mirrored', 'none'):
        a[mask] = background
    if which in ('mirrored', 'both'):
        a[flipped] = ink
    return Image.fromarray(a, 'RGBA')


def _edge(img):
    """The sign's edge in the drawing, (left, top, right, bottom): what the face is cropped to."""
    return img.getchannel('A').point(lambda a: 255 if a > 8 else 0).getbbox()


def _on_face(img):
    """The drawing on the 256 x 256 face texture, cropped to the sign's edge and filling it."""
    return img.crop(_edge(img)).resize((SIZE, SIZE), Image.LANCZOS)


def _street_name(img, code):
    """``img`` with its sample street name painted out, and where the typed one goes.

    The name is the lowest line of words on the sign: the letter-sized dark shapes (no border,
    divider, arrow or symbol box) grouped into lines by their rows. Returns the painted image
    and a dict of the numbers PushButtonPlate.java carries, as fractions of the face."""
    a = np.asarray(img.convert('RGBA')).copy()
    h, w = a.shape[:2]
    dark = (a[..., 3] > 128) & (a[..., :3].astype(np.int32).sum(axis=-1) < 200)
    labels, _ = ndimage.label(dark)
    parts = []
    for index, sl in enumerate(ndimage.find_objects(labels), start=1):
        ys, xs = sl
        bw, bh = xs.stop - xs.start, ys.stop - ys.start
        if bh > 0.06 * h or bw > 0.2 * w or bh < 0.02 * h:
            continue                    # the border, a divider, the arrow, a box; or a speck
        parts.append((ys.start, ys.stop, xs.start, xs.stop, index))
    # Lines: a shape joins the line whose rows it shares at least half of.
    lines = []
    for part in sorted(parts):
        for line in lines:
            top, bottom = max(line['top'], part[0]), min(line['bottom'], part[1])
            if bottom - top >= 0.5 * min(part[1] - part[0], line['bottom'] - line['top']):
                line['parts'].append(part)
                line['top'], line['bottom'] = min(line['top'], part[0]), max(line['bottom'],
                                                                             part[1])
                break
        else:
            lines.append({'top': part[0], 'bottom': part[1], 'parts': [part]})
    line = max(lines, key=lambda l: (l['top'] + l['bottom']) / 2)
    if len(line['parts']) < 4:
        raise SystemExit('%s: no street name line found' % code)
    # The cap height is the first capital's: a descender (the p of Maple) would overstate it.
    first = min(line['parts'], key=lambda p: p[2])
    heights = sorted(p[1] - p[0] for p in line['parts'])
    if first[1] - first[0] < heights[len(heights) // 2]:
        raise SystemExit('%s: the street name does not start with a capital' % code)
    cap_top, cap_bottom = first[0], first[1]
    cap = cap_bottom - cap_top
    mask = np.isin(labels, [p[4] for p in line['parts']])
    ink = np.median(a[mask][:, :3], axis=0).astype(int)
    # Paint the line out to the panel's background: the commonest light colour round it.
    pad = max(3, int(round(cap * 0.12)))
    y0, y1 = line['top'] - pad, line['bottom'] + pad
    x0 = min(p[2] for p in line['parts']) - pad
    x1 = max(p[3] for p in line['parts']) + pad
    box = a[y0:y1, x0:x1]
    light = box[~dark[y0:y1, x0:x1]]
    colours, counts = np.unique(light.reshape(-1, 4), axis=0, return_counts=True)
    box[...] = colours[counts.argmax()]
    # The panel's inside at the name's rows, read on the painted drawing, where nothing but the
    # border is left on them: the narrowest row, since the panel's bottom corners are round.
    still_dark = (a[..., 3] > 128) & (a[..., :3].astype(np.int32).sum(axis=-1) < 200)
    centre = w // 2
    left, right = 0, w
    for y in range(y0, y1):
        row = np.nonzero(still_dark[y])[0]
        left = max(left, row[row < centre].max() + 1)
        right = min(right, row[row > centre].min())
    ex0, ey0, ex1, ey1 = _edge(img)
    ew, eh = ex1 - ex0, ey1 - ey0
    numbers = {
        'centre_x': ((left + right) / 2.0 - ex0) / ew,
        'centre_y': ((cap_top + cap_bottom) / 2.0 - ey0) / eh,
        'cap': cap / float(eh),
        'max_width': (right - left - cap) / float(ew),
        'ink': '0x%02X%02X%02X' % tuple(ink),
        'stretch': (FACE_W / FACE_H) / (ew / float(eh)),
    }
    return Image.fromarray(a, 'RGBA'), numbers


def street_names():
    """The street-name plates' numbers, designation -> dict (see ``_street_name``)."""
    return {code: _street_name(_drawing(code), code)[1]
            for code in STREET_NAME}


def _enum_drift(numbers):
    """Where PushButtonPlate.java's street-name numbers differ from the drawings'."""
    with open(ENUM, encoding='utf-8') as f:
        source = f.read()
    drift = []
    stretches = {round(n['stretch'], 3) for n in numbers.values()}
    inks = {n['ink'] for n in numbers.values()}
    if len(stretches) != 1 or len(inks) != 1:
        drift.append('the street-name plates differ in stretch or ink; give each its own')
    m = re.search(r'NAME_STRETCH\s*=\s*([0-9.]+)f', source)
    if not m or abs(float(m.group(1)) - next(iter(stretches))) > NUMBER_TOLERANCE:
        drift.append('NAME_STRETCH')
    m = re.search(r'NAME_INK\s*=\s*(0x[0-9A-Fa-f]{6})', source)
    if not m or m.group(1).upper() != next(iter(inks)).upper():
        drift.append('NAME_INK')
    for code, constant in STREET_NAME.items():
        m = re.search(r'^\s*%s\((.*?)\)[,;]' % constant, source, re.M | re.S)
        floats = [float(v) for v in re.findall(r'([0-9]+\.[0-9]+)f', m.group(1))] if m else []
        n = numbers[code]
        want = [n['centre_x'], n['centre_y'], n['cap'], n['max_width']]
        if len(floats) != 4 or any(abs(x - y) > NUMBER_TOLERANCE for x, y in zip(floats, want)):
            drift.append(constant)
    return drift


def _fragments(numbers):
    """The enum's street-name numbers as Java."""
    any_numbers = next(iter(numbers.values()))
    print('  private static final float NAME_STRETCH = %.3ff;' % any_numbers['stretch'])
    print('  private static final int NAME_INK = %s;' % any_numbers['ink'])
    for code, constant in STREET_NAME.items():
        n = numbers[code]
        print('  %s(... %.4ff, %.4ff, %.4ff, %.4ff),' % (
            constant, n['centre_x'], n['centre_y'], n['cap'], n['max_width']))


def faces():
    """Every texture, name -> PNG image."""
    out = {}
    for name, code, has_arrow in PLATES:
        drawing = _drawing(code)
        if code in STREET_NAME:
            drawing = _street_name(drawing, code)[0]
        if not has_arrow:
            out[name] = _on_face(drawing)
            continue
        mask = _arrow_mask(drawing)
        if mask is None:
            raise SystemExit('%s: no arrow found on the drawing' % code)
        # Which way the drawing points: the tip is the end that narrows to a point; the tail
        # ends square, at the shaft's full thickness.
        cols = mask.sum(axis=0)
        xs = np.nonzero(cols)[0]
        end = max(2, (xs.max() - xs.min()) // 30)
        points_right = cols[xs.max() - end + 1:xs.max() + 1].mean() < \
            cols[xs.min():xs.min() + end].mean()
        right = 'drawn' if points_right else 'mirrored'
        left = 'mirrored' if points_right else 'drawn'
        # A short arrow beside a word (R10-3a's and R10-4a's STREET) has no two-way form: its
        # two heads would meet in the middle. Both ways keeps it as drawn there.
        both = 'both' if xs.max() - xs.min() >= 0.35 * drawing.width else 'drawn'
        for suffix, which in zip(ARROW_SUFFIXES, (left, right, both, 'none')):
            out[name + suffix] = _on_face(_with_arrow(drawing, mask, which))
    return out


def _png(img):
    buf = io.BytesIO()
    img.save(buf, 'PNG', optimize=True)
    return buf.getvalue()


def main():
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--fragments', action='store_true')
    args = parser.parse_args()
    if args.fragments:
        _fragments(street_names())
        return
    drift = []
    written = faces()
    if args.check:
        drift.extend(_enum_drift(street_names()))
    for name, img in written.items():
        path = os.path.join(OUT, name + '.png')
        if args.check:
            if not os.path.exists(path):
                drift.append(name + ' (missing)')
                continue
            old = np.asarray(Image.open(path).convert('RGBA')).astype(np.int32)
            new = np.asarray(img).astype(np.int32)
            if old.shape != new.shape or np.abs(old - new).max() > 2:
                drift.append(name)
        else:
            with open(path, 'wb') as f:
                f.write(_png(img))
    if args.check:
        if drift:
            print('push button plates out of date: %s' % ', '.join(drift))
            sys.exit(1)
        print('push button plates up to date')
    else:
        print('wrote the push button plate textures')


if __name__ == '__main__':
    main()
