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

The R10-3f to R10-3i drawings carry a sample street name (Maple Drive) and are left out: they
need a street name a player can type.

Usage:
    py -3 gen_push_button_plates.py           write the textures
    py -3 gen_push_button_plates.py --check   fail if a committed texture differs
"""
import argparse
import io
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

import shs_signs as shs

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'modules', 'roads', 'src', 'main', 'resources', 'assets', 'csm',
                   'textures', 'blocks', 'trafficsignals', 'shared_textures')

# (texture name, designation, has an arrow). Order and names are a contract with
# PushButtonPlate.java: the enum's texture names are these, and its order is the cycle order.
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
]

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


def _on_face(img):
    """The drawing on the 256 x 256 face texture, cropped to the sign's edge and filling it."""
    edge = img.getchannel('A').point(lambda a: 255 if a > 8 else 0).getbbox()
    return img.crop(edge).resize((SIZE, SIZE), Image.LANCZOS)


def faces():
    """Every texture, name -> PNG image."""
    out = {}
    for name, code, has_arrow in PLATES:
        drawing = shs.recolour(shs.sign2024(code), PALETTE)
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
    args = parser.parse_args()
    drift = []
    written = faces()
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
