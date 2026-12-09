"""Pavement markings from the FHWA drawings: the Standard Highway Signs (SHS) Pavement Markings
chapter and the MUTCD 11th Edition's own figures.

Both are US government works (public domain) published by FHWA as vector PDFs. On a drawing page
a marking is a set of dark filled paths -- its counters and holes are white fills painted over
them -- drawn among a light grid, dimension lines (hairline strokes), dimension arrowheads (dark
fills a few points across) and captions (text). Keeping only the fills, arrowheads dropped, and
redrawing them on a blank page leaves the marking alone, at the drawing's own proportions, so a
generated marking carries the real design rather than a hand-drawn approximation.

    from shs_pavement import shapes, Art
    art = Art(shapes(sheet('10-10'), clip=(60, 120, 300, 600)))   # the through arrow
    mask = art.mask(width_px, height_px)                          # L image, 255 = paint

``sheet('10-16')`` is a page of the 2004 SHS chapter (``/SHSe/Pavement.pdf``); ``figure('3B-21')``
is the page of the MUTCD Part 3 or Part 9 PDF whose caption names that figure. Downloads go to
``_shs_cache/`` (gitignored) beside ``shs_signs.py`` on first use. Rendering is deterministic,
so a generator's ``--check`` compares its output byte for byte.

The elongated alphabet (sheets 10-1 to 10-7) is read into single glyphs by ``letter(ch)``, and
``word(text)`` sets a word from them at the spacing of the SHS SCHOOL layout (sheet 10-18).
"""

import os
import sys

import fitz
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from shs_signs import BOOK_URL, _fetch  # noqa: E402

MUTCD_URL = 'https://mutcd.fhwa.dot.gov/pdfs/11th_Editionr1/%s.pdf'
ARROWHEAD_PT = 7.5     # a dimension arrowhead is ~5 pt across; nothing of a marking is this small
DARK = 0.5             # a fill darker than this (max channel) is marking, lighter is a hole

_DOCS = {}


def _doc(path):
    if path not in _DOCS:
        _DOCS[path] = fitz.open(path)
    return _DOCS[path]


def sheet(number):
    """The page of the SHS Pavement Markings chapter numbered ``number`` ('10-1' .. '10-23')."""
    doc = _doc(_fetch(BOOK_URL % 'Pavement', 'Pavement.pdf'))
    return doc[int(number.split('-')[1]) - 1]


def figure(number):
    """The page of the MUTCD 11th Edition Rev 1 whose caption is 'Figure <number>.'."""
    part = number[0]
    doc = _doc(_fetch(MUTCD_URL % ('part%sr1' % part), 'mutcd_part%sr1.pdf' % part))
    caption = 'Figure %s.' % number
    for page in doc:
        for line in page.get_text().split('\n'):
            if line.startswith(caption):
                return page
    raise SystemExit('no %s in the MUTCD Part %s PDF' % (caption, part))


def _area(items):
    """The area a path's outline encloses, its curves taken as chords (enough to tell a hairline
    drawn as a fill from a shape)."""
    pts = []
    for it in items:
        if it[0] == 're':
            r = fitz.Rect(it[1])
            return r.width * r.height
        if it[0] == 'qu':
            q = it[1]
            pts += [q.ul, q.ur, q.lr, q.ll]
            continue
        p = [x for x in it[1:] if isinstance(x, fitz.Point)]
        if not pts or pts[-1] != p[0]:
            pts.append(p[0])
        pts.append(p[-1])
    s = 0.0
    for a, b in zip(pts, pts[1:] + pts[:1]):
        s += a.x * b.y - b.x * a.y
    return abs(s) / 2.0


def shapes(page, clip=None, white_paint=False):
    """The fills of a marking on ``page``, in paint order: (paint, items, even_odd, rect).

    ``clip`` (x0, y0, x1, y1 in points) keeps the fills whose bounding box lies inside it.
    ``white_paint`` reads a figure that draws the marking white on a grey road (the MUTCD's plan
    views): white fills are the paint, black ones the holes. A hairline drawn as a fill (an SHS
    radius dimension) encloses almost nothing, and is dropped."""
    out = []
    box = fitz.Rect(clip) if clip else None
    for d in page.get_drawings():
        fill = d.get('fill')
        if not fill:
            continue
        r = d['rect']
        if box is not None and not box.contains(r):
            continue
        if white_paint:
            if min(fill) > 0.9:
                dark = True
            elif max(fill) < 0.1:
                dark = False
            else:
                continue
        else:
            dark = max(fill) < DARK
            if dark and max(r.width, r.height) < ARROWHEAD_PT:
                continue
            if dark and _area(d['items']) < 0.02 * r.width * r.height:
                continue
        out.append((dark, d['items'], bool(d.get('even_odd')), fitz.Rect(r)))
    return out


class Art(object):
    """A marking: its fills and their bounding box (the dark ones'), in drawing points."""

    def __init__(self, fills, bbox=None):
        self.fills = fills
        dark = [f[3] for f in fills if f[0]]
        if not dark:
            raise SystemExit('a marking with no paint')
        if bbox is None:
            bbox = fitz.Rect(dark[0])
            for r in dark[1:]:
                bbox |= r
        self.bbox = fitz.Rect(bbox)

    @property
    def aspect(self):
        """Height over width, front (the drawing's top) up."""
        return self.bbox.height / self.bbox.width

    def mask(self, width, height, turn=0, mirror=False):
        """An L image ``width`` x ``height``, 255 where paint is, the bounding box stretched onto
        it. ``turn`` quarter turns clockwise first (a figure drawn pointing right needs -1 to
        point up), ``mirror`` flips left for right after the turn."""
        src = self.bbox
        doc = fitz.open()
        page = doc.new_page(width=src.width, height=src.height)
        for dark, items, even_odd, _r in self.fills:
            shape = page.new_shape()
            for it in items:
                kind = it[0]
                pts = [p - src.tl for p in it[1:] if isinstance(p, fitz.Point)]
                if kind == 'l':
                    shape.draw_line(pts[0], pts[1])
                elif kind == 'c':
                    shape.draw_bezier(pts[0], pts[1], pts[2], pts[3])
                elif kind == 're':
                    shape.draw_rect(fitz.Rect(it[1]) - (src.x0, src.y0, src.x0, src.y0))
                elif kind == 'qu':
                    q = it[1]
                    shape.draw_quad(fitz.Quad(q.ul - src.tl, q.ur - src.tl, q.ll - src.tl,
                                              q.lr - src.tl))
            shape.finish(fill=(0, 0, 0) if dark else (1, 1, 1), color=None, even_odd=even_odd,
                         closePath=True)
            shape.commit()
        turned = turn % 2 == 1
        out_w, out_h = (height, width) if turned else (width, height)
        zoom = fitz.Matrix(out_w / src.width, out_h / src.height)
        pix = page.get_pixmap(matrix=zoom, colorspace=fitz.csGRAY, alpha=False)
        image = Image.frombytes('L', (pix.width, pix.height), pix.samples)
        image = image.point(lambda v: 255 - v)
        if image.size != (out_w, out_h):
            image = image.resize((out_w, out_h), Image.LANCZOS)
        if turn % 4:
            image = image.rotate(-90 * (turn % 4), expand=True)
        if mirror:
            image = image.transpose(Image.FLIP_LEFT_RIGHT)
        return image


def split(fills, join=0.0):
    """Groups fills into the separate pieces of a sheet, left to right: each dark fill starts a
    piece, dark fills whose boxes come within ``join`` points of each other share one, and a
    white fill (a hole) goes with the smallest piece around it. Fill order is kept."""
    pieces = []
    for i, f in enumerate(fills):
        if not f[0]:
            continue
        r = fitz.Rect(f[3])
        grown = fitz.Rect(r.x0 - join, r.y0 - join, r.x1 + join, r.y1 + join)
        hit = [p for p in pieces if join > 0 and p['rect'].intersects(grown)]
        merged = {'rect': r, 'idx': [i]}
        for p in hit:
            pieces.remove(p)
            merged['rect'] = merged['rect'] | p['rect']
            merged['idx'] = p['idx'] + merged['idx']
        pieces.append(merged)
    for i, f in enumerate(fills):
        if f[0]:
            continue
        around = [p for p in pieces if p['rect'].contains(f[3])]
        if around:
            min(around, key=lambda p: p['rect'].width * p['rect'].height)['idx'].append(i)
    for p in pieces:
        p['fills'] = [fills[i] for i in sorted(p['idx'])]
    pieces.sort(key=lambda p: p['rect'].x0)
    return pieces


#: The alphabet sheets, each glyph listed left to right as the sheet places it.
_ALPHABET = [
    ('10-1', 'CADBE'),
    ('10-2', 'HFIJGK'),
    ('10-3', 'NLOMP'),
    ('10-4', 'SQTRU'),
    ('10-5', 'XVYWZ'),
    ('10-6', '31425'),
    ('10-7', '86970'),
]
_GLYPHS = {}


def letter(ch):
    """The Art of one elongated letter or digit (SHS 10-1 to 10-7), its box the glyph's own."""
    if not _GLYPHS:
        for number, chars in _ALPHABET:
            pieces = split(shapes(sheet(number)))
            if len(pieces) != len(chars):
                raise SystemExit('sheet %s: %d glyphs, expected %d' % (number, len(pieces),
                                                                       len(chars)))
            for p, c in zip(pieces, chars):
                _GLYPHS[c] = Art(p['fills'])
    return _GLYPHS[ch]
