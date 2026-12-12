"""The stencilled road markings: arrows, words, symbols and transverse markings, each laid over a
footprint of whole blocks (``BlockRoadPaintStencil``), and the artwork of the four older lane
symbols (``BlockRoadPaintSymbol``).

Every marking is drawn at its MUTCD 11th Edition size, a block being a metre, from the real FHWA
drawings where one exists (``shs_pavement``): the SHS Pavement Markings chapter for the elongated
alphabet, the lane-use arrows, the bicycle, the rail crossing, the yield-ahead triangle, the speed
hump chevrons and the accessibility symbol; the MUTCD's own figures for the U-turn arrows (Figure
3B-21) and the shared-lane marking (Figure 9E-9). The few with no drawing (the yield line's
triangles, the dotted extension dash, the speed reduction mark, the NACTO crossing square) are
plain geometry from the dimensions the MUTCD gives.

A footprint is W blocks across the lane by L along it, W odd so the marking centres on the block
the player clicks. The art is centred in it, the front (the way traffic travels) up, and is only
ever scaled down to fit (by the reduction MUTCD 3B.20 allows), never up.

``catalogue()`` lists them; ``footprint_mask(entry, px)`` draws one over its whole footprint.
gen_road_paint.py cuts that into the per-block textures and writes the blocks.
"""

import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import shs_pavement as shs  # noqa: E402

FT = 0.3048
IN = 0.0254
SS = 4                     # supersampling while drawing

#: Letter spacing of the elongated alphabet, as a share of the letter height: the gaps of the SHS
#: SCHOOL layout (sheet 10-18), 13.5 pt between letters 356 pt tall.
LETTER_GAP = 13.5 / 356.0


class Stencil(object):
    """One marking: ``token`` names its blocks (``road_paint_<colour>_<token>``)."""

    def __init__(self, token, colour, width, length, name, art, turnable=None, px=64,
                 bold=0, exact=False):
        self.px = px
        self.exact = exact      # drawn to the footprint's own grid: never fitted down            # texture pixels a block
        self.bold = bold        # pixels to thicken strokes by, for art drawn small
        self.token = token
        self.colour = colour
        self.width = width
        self.length = length
        self.name = name
        self.art = art
        # A one-block marking turns a quarter on an empty-hand click, like a one-block symbol.
        self.turnable = (width * length == 1) if turnable is None else turnable

    @property
    def key(self):
        """Names the stencil's enum constant, cell files and translations: the token, with the
        colour in front for any paint but white (a white stencil's names predate colours)."""
        return self.token if self.colour == 'white' else '%s_%s' % (self.colour, self.token)

    @property
    def cells(self):
        return self.width * self.length

    @property
    def parts(self):
        return (self.cells + 3) // 4


# --- art: each returns an L image of the marking alone, front up, and its size in metres -------
def _sheet_art(number, clip=None, piece=None, join=3.0, white=False, page=None):
    page = page or shs.sheet(number)
    fills = shs.shapes(page, clip=clip, white_paint=white)
    if piece is not None:
        fills = shs.split(fills, join=join)[piece]['fills']
    return shs.Art(fills)


def drawn(art_fn, length_m=None, width_m=None, turn=0, mirror=False):
    """Art from a drawing at a real size: ``length_m`` along travel (the drawing's height once
    turned), ``width_m`` across; give one and the other follows the drawing's proportions."""
    def make(px_per_m):
        art = art_fn()
        aspect = art.aspect if turn % 2 == 0 else 1.0 / art.aspect
        l = length_m if length_m is not None else width_m * aspect
        w = width_m if width_m is not None else length_m / aspect
        pw, ph = max(1, int(round(w * px_per_m * SS))), max(1, int(round(l * px_per_m * SS)))
        return art.mask(pw, ph, turn=turn, mirror=mirror), (w, l)
    return make


def word(text, height_m):
    """A word set in the elongated alphabet, letters ``height_m`` tall."""
    def make(px_per_m):
        h = int(round(height_m * px_per_m * SS))
        gap = int(round(LETTER_GAP * h))
        glyphs = []
        for ch in text:
            art = shs.letter(ch)
            glyphs.append(art.mask(max(1, int(round(h / art.aspect))), h))
        width = sum(g.size[0] for g in glyphs) + gap * (len(glyphs) - 1)
        image = Image.new('L', (width, h), 0)
        x = 0
        for g in glyphs:
            image.paste(g, (x, 0))
            x += g.size[0] + gap
        return image, (width / float(px_per_m * SS), height_m)
    return make


def two_lines(top, bottom, height_m, line_gap_m):
    """Two words, ``top`` the further from the road user (it is read second)."""
    def make(px_per_m):
        a, (aw, _) = word(top, height_m)(px_per_m)
        b, (bw, _) = word(bottom, height_m)(px_per_m)
        gap = int(round(line_gap_m * px_per_m * SS))
        w = max(a.size[0], b.size[0])
        image = Image.new('L', (w, a.size[1] + gap + b.size[1]), 0)
        image.paste(a, ((w - a.size[0]) // 2, 0))
        image.paste(b, ((w - b.size[0]) // 2, a.size[1] + gap))
        return image, (w / float(px_per_m * SS), image.size[1] / float(px_per_m * SS))
    return make


def per_block(arts, block_m=1.0, fill=0.9):
    """Several arts one to a block, front first (the first is drawn in the block ahead), each
    scaled to fit ``fill`` of its block and centred in it."""
    def make(px_per_m):
        k = px_per_m * SS
        n = len(arts)
        side = int(round(block_m * k))
        image = Image.new('L', (side, side * n), 0)
        for i, art in enumerate(arts):
            piece, (w, l) = art(px_per_m)
            s = min(fill * block_m / w, fill * block_m / l, 1.0)
            piece = piece.resize((max(1, int(piece.size[0] * s)), max(1, int(piece.size[1] * s))),
                                 Image.LANCZOS)
            image.paste(piece, ((side - piece.size[0]) // 2,
                                i * side + (side - piece.size[1]) // 2))
        return image, (block_m, block_m * n)
    return make


def stacked(arts, gap_m):
    """Several arts one ahead of the other, front first, ``gap_m`` apart, centred across."""
    def make(px_per_m):
        k = px_per_m * SS
        pieces = [a(px_per_m)[0] for a in arts]
        gap = int(round(gap_m * k))
        w = max(p.size[0] for p in pieces)
        h = sum(p.size[1] for p in pieces) + gap * (len(pieces) - 1)
        image = Image.new('L', (w, h), 0)
        y = 0
        for p in pieces:
            image.paste(p, ((w - p.size[0]) // 2, y))
            y += p.size[1] + gap
        return image, (w / float(k), h / float(k))
    return make


def geometry(width_m, length_m, draw_fn):
    """Plain geometry: ``draw_fn(draw, k)`` draws on a canvas ``width_m`` x ``length_m``, k pixels
    a metre."""
    def make(px_per_m):
        k = px_per_m * SS
        image = Image.new('L', (int(round(width_m * k)), int(round(length_m * k))), 0)
        draw_fn(ImageDraw.Draw(image), k)
        return image, (width_m, length_m)
    return make


def _shark_teeth(draw, k):
    # MUTCD 3B.19 10-12: triangles 12-24 in at the base, 1.5 times as tall, 3-12 in apart,
    # pointing at the traffic that yields. Two to a block: 16.5 in bases, 3.2 in gaps.
    base, gap = 0.42, 0.08
    tall = base * 1.5
    y0 = (1.0 - tall) / 2.0
    for i in range(2):
        x0 = gap / 2.0 + i * (base + gap)
        draw.polygon([(x0 * k, y0 * k), ((x0 + base) * k, y0 * k),
                      ((x0 + base / 2.0) * k, (y0 + tall) * k)], fill=255)


def _dash(width_m):
    # MUTCD 3A.04 07: a dotted extension is 2 ft lines with 2-6 ft gaps; one dash to a block,
    # centred where a straight line runs.
    def fn(draw, k):
        x0, y0 = (1.0 - width_m) / 2.0, (1.0 - 2 * FT) / 2.0
        draw.rectangle([x0 * k, y0 * k, (x0 + width_m) * k - 1, (y0 + 2 * FT) * k - 1], fill=255)
    return fn


def _square(draw, k):
    # NACTO's crossing marking ("elephant's feet"): squares 14-20 in a side; 18 in here.
    s = 18 * IN
    o = (1.0 - s) / 2.0
    draw.rectangle([o * k, o * k, (o + s) * k - 1, (o + s) * k - 1], fill=255)


def _advance_bar(width_ft, blocks):
    # MUTCD Figure 3B-28: the advance warning markings for a speed hump are 12 in white bars
    # across the lane centre, 8 ft wide nearest the hump down to 1 ft wide 100 ft before it.
    def fn(draw, k):
        w, along = width_ft * FT, 12 * IN
        x0, y0 = (blocks - w) / 2.0, (1.0 - along) / 2.0
        draw.rectangle([x0 * k, y0 * k, (x0 + w) * k - 1, (y0 + along) * k - 1], fill=255)
    return fn


#: The stroke of a gore chevron: the Wide Bar's, 8/16 of a block (20 in; MUTCD 3J.03 asks for
#: 12-24 in), so the 1:1 Wide Bar slants carry its arms on with no change of width.
CHEVRON_STROKE = 0.5


def _gore_chevron(draw, k):
    # MUTCD 3J.03 and Figure 3J-2: a chevron in a gore or flush island points at the traffic
    # approaching it. On a 5 x 2 footprint, its arms leave the front edge at the grid corners
    # (1, 2) and (4, 2) at 45 degrees -- where a 1:1 slant's centre line starts -- so a Wide Bar
    # 1:1 slant laid on from each corner continues the arm seamlessly. Block coordinates: x
    # across from the left, y along from the rear; the image's top is the front (y = 2).
    d = CHEVRON_STROKE / 2.0 * 2 ** 0.5     # half the stroke, measured along a row
    pts = [(1 - d, 2), (2.5, 0.5 - d), (4 + d, 2), (4 - d, 2), (2.5, 0.5 + d), (1 + d, 2)]
    draw.polygon([(x * k, (2 - y) * k) for x, y in pts], fill=255)


def _speed_reduction(draw, k):
    # MUTCD 3B.28: transverse marks at most 12 in along the road and 18 in into the lane, from
    # its edge (the left edge of the block; turn the block for the other side).
    along, into = 12 * IN, 18 * IN
    y0 = (1.0 - along) / 2.0
    draw.rectangle([0, y0 * k, into * k - 1, (y0 + along) * k - 1], fill=255)


def _isa():
    """The International Symbol of Accessibility, the wheelchair figure alone in white (SHS
    10-22 draws it white on a blue square: the square is a coloured fill and is left out)."""
    def make(px_per_m):
        art = _sheet_art('10-22', piece=0)
        w = 24 * IN                       # MUTCD 3B.22 09: the standard symbol is 24 in wide
        l = w * art.aspect
        pw, ph = int(round(w * px_per_m * SS)), int(round(l * px_per_m * SS))
        square = art.mask(pw, ph)
        inset = int(round(0.08 * pw))
        box = Image.new('L', square.size, 0)
        ImageDraw.Draw(box).rectangle([inset, inset, pw - 1 - inset, ph - 1 - inset], fill=255)
        figure_ = ImageChops.subtract(box, square)
        return figure_, (w, l)
    return make


def _from_texture(path, length_m):
    """The white of an existing painted texture (the EV stall legends, white on green): its
    near-white pixels."""
    def make(px_per_m):
        image = Image.open(path).convert('RGB')
        r, g, b = image.split()
        white = ImageChops.multiply(ImageChops.multiply(
            r.point(lambda v: 255 if v > 200 else 0), g.point(lambda v: 255 if v > 200 else 0)),
            b.point(lambda v: 255 if v > 200 else 0))
        bbox = white.getbbox()
        white = white.crop(bbox)
        aspect = white.size[1] / float(white.size[0])
        ph = int(round(length_m * px_per_m * SS))
        pw = max(1, int(round(ph / aspect)))
        # The legend reads from the side its block's front faces: turned, it reads for the
        # driver pulling in.
        white = white.resize((pw, ph), Image.NEAREST).rotate(180)
        return white, (ph / aspect / (px_per_m * SS), length_m)
    return make


# --- the pieces of the drawings ---------------------------------------------------------------
def through_arrow():
    return _sheet_art('10-10', clip=(100, 135, 252, 575))


def turn_arrow():
    return _sheet_art('10-10', clip=(236, 150, 515, 515))


def combo_arrow():
    return _sheet_art('10-8', piece=0)


def uturn_arrow():
    return _sheet_art(None, page=shs.figure('3B-21'), clip=(98, 283, 233, 390))


def uturn_turn_arrow():
    return _sheet_art(None, page=shs.figure('3B-21'), clip=(292, 283, 546, 390))


def lane_reduction_arrow():
    return _sheet_art('10-9', piece=0)


def wrong_way_arrow():
    return _sheet_art('10-13', clip=(190, 230, 460, 335))


def rr_symbol():
    return _sheet_art('10-14', piece=0)


def bicycle():
    return _sheet_art('10-16', clip=(95, 110, 245, 372))


def bike_word(which):
    clip = (360, 205, 490, 375) if which == 'LANE' else (360, 518, 490, 690)
    return lambda: _sheet_art('10-16', clip=clip)


def bike_detector():
    return _sheet_art('10-17', clip=(214, 194, 424, 599))


def diamond():
    return _sheet_art('10-12', clip=(405, 235, 500, 530))


def yield_ahead():
    return _sheet_art('10-20', clip=(250, 450, 372, 662))


def hump(which):
    clips = {'a': (98, 166, 241, 311), 'b': (354, 166, 497, 311), 'c': (222, 435, 400, 684)}
    return lambda: _sheet_art('10-21', clip=clips[which])


def sharrow():
    # Figure 9E-9 A: the shared-lane marking, white on the grey road, 112 x 40 in.
    return _sheet_art(None, page=shs.figure('9E-9'), clip=(95, 147, 106, 175), white=True)


# --- the catalogue ----------------------------------------------------------------------------
_EV_DIR = None


def catalogue(ev_dir):
    """Every stencil, in creative order. ``ev_dir`` is the folder of the EV stall textures."""
    turn_l = 8 * FT
    return [
        # Lane-use arrows: SHS 10-10 (through 9.5 ft, turn 8 ft), 10-8 (combination 12.75 ft),
        # MUTCD Figure 3B-21 D/E (U-turn) at that figure's scale, SHS 10-9, 10-13.
        Stencil('arrow_through', 'white', 1, 3, 'Through Arrow',
                drawn(through_arrow, length_m=9.5 * FT)),
        Stencil('arrow_left', 'white', 3, 3, 'Left Turn Arrow',
                drawn(turn_arrow, length_m=turn_l)),
        Stencil('arrow_right', 'white', 3, 3, 'Right Turn Arrow',
                drawn(turn_arrow, length_m=turn_l, mirror=True)),
        Stencil('arrow_through_left', 'white', 3, 4, 'Through and Left Arrow',
                drawn(combo_arrow, length_m=12.75 * FT)),
        Stencil('arrow_through_right', 'white', 3, 4, 'Through and Right Arrow',
                drawn(combo_arrow, length_m=12.75 * FT, mirror=True)),
        Stencil('arrow_uturn', 'white', 3, 3, 'U-Turn Arrow',
                drawn(uturn_arrow, width_m=99 / 15.0 * FT, turn=-1)),
        Stencil('arrow_uturn_left', 'white', 3, 5, 'U-Turn and Left Arrow',
                drawn(uturn_turn_arrow, width_m=99 / 15.0 * FT, turn=-1)),
        Stencil('arrow_lane_reduction_right', 'white', 3, 6, 'Lane Reduction Arrow (Right Lane Ends)',
                drawn(lane_reduction_arrow, length_m=18 * FT)),
        Stencil('arrow_lane_reduction_left', 'white', 3, 6, 'Lane Reduction Arrow (Left Lane Ends)',
                drawn(lane_reduction_arrow, length_m=18 * FT, mirror=True)),
        Stencil('arrow_wrong_way', 'white', 1, 7, 'Wrong-Way Arrow',
                drawn(wrong_way_arrow, length_m=23.5 * FT, turn=-1)),
        # Words: 8 ft elongated letters (MUTCD 3B.20 01, 3B.21), SCHOOL 10 ft (Figure 7C-1).
        Stencil('word_stop', 'white', 3, 3, 'STOP', word('STOP', 8 * FT)),
        Stencil('word_ahead', 'white', 3, 3, 'AHEAD', word('AHEAD', 8 * FT)),
        Stencil('word_only', 'white', 3, 3, 'ONLY', word('ONLY', 8 * FT)),
        Stencil('word_bus', 'white', 3, 3, 'BUS', word('BUS', 8 * FT)),
        Stencil('word_xing', 'white', 3, 3, 'XING', word('XING', 8 * FT)),
        Stencil('word_ped', 'white', 3, 3, 'PED', word('PED', 8 * FT)),
        Stencil('word_slow', 'white', 3, 3, 'SLOW', word('SLOW', 8 * FT)),
        Stencil('word_keep', 'white', 3, 3, 'KEEP', word('KEEP', 8 * FT)),
        Stencil('word_clear', 'white', 3, 3, 'CLEAR', word('CLEAR', 8 * FT)),
        Stencil('word_signal', 'white', 3, 3, 'SIGNAL', word('SIGNAL', 8 * FT)),
        Stencil('word_school', 'white', 5, 3, 'SCHOOL', word('SCHOOL', 10 * FT)),
        # Transverse and other markings.
        Stencil('yield_line', 'white', 1, 1, 'Yield Line (Shark Teeth)',
                geometry(1.0, 1.0, _shark_teeth)),
        Stencil('dot_thin', 'white', 1, 1, 'Dotted Extension, Thin',
                geometry(1.0, 1.0, _dash(2.0 / 16))),
        Stencil('dot_thick', 'white', 1, 1, 'Dotted Extension, Thick',
                geometry(1.0, 1.0, _dash(4.0 / 16))),
        Stencil('yield_ahead', 'white', 3, 4, 'Yield Ahead Triangle',
                drawn(yield_ahead, length_m=13 * FT, width_m=6 * FT)),
        Stencil('yield_ahead_long', 'white', 3, 6, 'Yield Ahead Triangle, High Speed',
                drawn(yield_ahead, length_m=20 * FT, width_m=6 * FT)),
        Stencil('rr_crossing', 'white', 3, 6, 'Railroad Crossing (X and RR)',
                drawn(rr_symbol, length_m=20 * FT)),
        Stencil('hov_diamond', 'white', 3, 4, 'Preferential Lane Diamond',
                drawn(diamond, length_m=12 * FT)),
        Stencil('speed_hump_a', 'white', 3, 2, 'Speed Hump Chevron (Option A)',
                drawn(hump('a'), length_m=6 * FT, width_m=6 * FT, turn=2)),
        Stencil('speed_hump_b', 'white', 3, 2, 'Speed Hump Chevron (Option B)',
                drawn(hump('b'), length_m=6 * FT, width_m=6 * FT, turn=2)),
        Stencil('speed_hump_c', 'white', 3, 4, 'Speed Hump Chevron (Option C)',
                drawn(hump('c'), length_m=12 * FT, width_m=9.5 * FT, turn=2)),
        # Figure 3B-28's advance warning bars, one stencil a width (the spacing is in
        # ROAD_PAINT_SYSTEM.md).
        Stencil('speed_hump_bar_8ft', 'white', 3, 1, 'Speed Hump Advance Bar (8 ft)',
                geometry(3.0, 1.0, _advance_bar(8, 3)), exact=True),
        Stencil('speed_hump_bar_7ft', 'white', 3, 1, 'Speed Hump Advance Bar (7 ft)',
                geometry(3.0, 1.0, _advance_bar(7, 3)), exact=True),
        Stencil('speed_hump_bar_6ft', 'white', 3, 1, 'Speed Hump Advance Bar (6 ft)',
                geometry(3.0, 1.0, _advance_bar(6, 3)), exact=True),
        Stencil('speed_hump_bar_5ft', 'white', 3, 1, 'Speed Hump Advance Bar (5 ft)',
                geometry(3.0, 1.0, _advance_bar(5, 3)), exact=True),
        Stencil('speed_hump_bar_4ft', 'white', 3, 1, 'Speed Hump Advance Bar (4 ft)',
                geometry(3.0, 1.0, _advance_bar(4, 3)), exact=True),
        Stencil('speed_hump_bar_3ft', 'white', 1, 1, 'Speed Hump Advance Bar (3 ft)',
                geometry(1.0, 1.0, _advance_bar(3, 1)), exact=True),
        Stencil('speed_hump_bar_2ft', 'white', 1, 1, 'Speed Hump Advance Bar (2 ft)',
                geometry(1.0, 1.0, _advance_bar(2, 1)), exact=True),
        Stencil('speed_hump_bar_1ft', 'white', 1, 1, 'Speed Hump Advance Bar (1 ft)',
                geometry(1.0, 1.0, _advance_bar(1, 1)), exact=True),
        Stencil('speed_reduction', 'white', 1, 1, 'Speed Reduction Mark',
                geometry(1.0, 1.0, _speed_reduction)),
        Stencil('gore_chevron', 'white', 5, 2, 'Gore Chevron (White)',
                geometry(5.0, 2.0, _gore_chevron), exact=True),
        Stencil('gore_chevron', 'yellow', 5, 2, 'Gore Chevron (Yellow)',
                geometry(5.0, 2.0, _gore_chevron), exact=True),
        Stencil('accessible_parking', 'white', 1, 1, 'Accessible Parking Symbol', _isa(),
                px=128),
        Stencil('ev_charging', 'white', 1, 1, 'EV Charging Symbol',
                _from_texture(os.path.join(ev_dir, 'ev_stall_marking_symbol.png'), 0.8)),
        Stencil('ev_only', 'white', 1, 1, 'EV ONLY',
                _from_texture(os.path.join(ev_dir, 'ev_stall_marking_ev_only.png'), 0.8)),
        # Bicycle facilities: the MUTCD's sizes (Figure 9E-1, 9E-9), at full scale.
        Stencil('bike_symbol', 'white', 1, 2, 'Bicycle Symbol', drawn(bicycle, length_m=72 * IN), px=128),
        Stencil('bike_arrow', 'white', 1, 2, 'Bike Lane Arrow',
                drawn(through_arrow, length_m=72 * IN)),
        Stencil('bike_arrow_left', 'white', 1, 2, 'Bike Turn Arrow (Left)',
                drawn(turn_arrow, length_m=72 * IN)),
        Stencil('bike_arrow_right', 'white', 1, 2, 'Bike Turn Arrow (Right)',
                drawn(turn_arrow, length_m=72 * IN, mirror=True)),
        Stencil('sharrow_full', 'white', 1, 3, 'Shared Lane Marking, Full Size',
                drawn(sharrow, length_m=112 * IN), px=128),
        Stencil('word_bike', 'white', 1, 1, 'BIKE', drawn(bike_word('BIKE'), length_m=44 * IN),
                px=128),
        Stencil('word_lane', 'white', 1, 1, 'LANE', drawn(bike_word('LANE'), length_m=44 * IN),
                px=128),
        Stencil('bike_detector', 'white', 1, 1, 'Bicycle Detector Symbol',
                drawn(bike_detector, length_m=0.95), px=128),
        Stencil('crossing_square', 'white', 1, 1, 'Bike Crossing Square',
                geometry(1.0, 1.0, _square)),
    ]


def footprint_mask(stencil, px_per_block):
    """The L mask of a stencil over its whole footprint, ``px_per_block`` pixels a block, front
    up, and the scale it was drawn at (1.0 = full size)."""
    image, (w, l) = stencil.art(px_per_block)
    fw, fl = stencil.width, stencil.length
    scale = 1.0 if stencil.exact else min(1.0, 0.98 * fw / w, 0.98 * fl / l)
    full = (fw * px_per_block * SS, fl * px_per_block * SS)
    if scale < 1.0:
        image = image.resize((max(1, int(image.size[0] * scale)),
                              max(1, int(image.size[1] * scale))), Image.LANCZOS)
    canvas = Image.new('L', full, 0)
    canvas.paste(image, ((full[0] - image.size[0]) // 2, (full[1] - image.size[1]) // 2))
    out = canvas.resize((fw * px_per_block, fl * px_per_block), Image.LANCZOS)
    out = out.point(lambda a: 255 if a >= 128 else 0)
    if stencil.bold:
        out = out.filter(ImageFilter.MaxFilter(2 * stencil.bold + 1))
    return out, scale


def cell_masks(stencil, px_per_block):
    """The footprint cut into cells, numbered row by row from the rear (the end nearest the road
    user) and across each row from the left: the order of ``BlockRoadPaintStencil``'s cells."""
    mask, _scale = footprint_mask(stencil, px_per_block)
    cells = []
    for row in range(stencil.length):
        top = (stencil.length - 1 - row) * px_per_block
        for col in range(stencil.width):
            left = col * px_per_block
            cells.append(mask.crop((left, top, left + px_per_block, top + px_per_block)))
    return cells


#: The stencils laid at an angle too, on a lane painted with the slanted lines (#421): the lane-use
#: arrows, ONLY, the bicycle, then the U-turn, the lane reductions and BUS, STOP and SLOW.
SLANT_BASES = ('arrow_through', 'arrow_left', 'arrow_right', 'arrow_through_left',
               'arrow_through_right', 'word_only', 'bike_symbol', 'arrow_uturn',
               'arrow_lane_reduction_right', 'arrow_lane_reduction_left', 'word_bus', 'word_stop',
               'word_slow')
#: The slopes of the slanted paint, as N of 1:N (1:8 is one slant here: the axis is the travel's).
SLANT_RUNS = (1, 2, 3, 4, 8)
#: How much finer than its texture a slant is drawn before it is turned, so the turn is smooth.
SLANT_SS = 4


class SlantStencil(Stencil):
    """A stencil turned to a paint slope: its art leans ``atan(1/n)`` off the travel direction,
    to the road user's right (``veer`` 'r') or left ('l'), about the middle of the block clicked.
    Its cells are the blocks the turned art crosses (and the block clicked, painted or not), each
    ``(row, across)``: blocks ahead of the block clicked and blocks to the road user's right,
    numbered by row from the rear and across each row from the left, as the straight ones are."""

    def __init__(self, base, n, veer):
        token = '%s_1x%d_%s' % (base.token, n, veer)
        name = '%s, Slant 1:%d %s' % (base.name, n, 'Right' if veer == 'r' else 'Left')
        Stencil.__init__(self, token, base.colour, base.width, base.length, name, base.art,
                         turnable=False, px=base.px, bold=base.bold, exact=base.exact)
        self.base = base
        self.n = n
        self.veer = veer
        self._cells = None

    @property
    def key(self):
        return self.token if self.colour == 'white' else '%s_%s' % (self.colour, self.token)

    def _turned(self):
        if self._cells is None:
            self._cells = slant_cells(self)
        return self._cells

    @property
    def offsets(self):
        return [rc for rc, _mask in self._turned()]

    @property
    def cells(self):
        return len(self._turned())

    @property
    def parts(self):
        return (self.cells + 3) // 4

    def cell_masks(self):
        return [mask for _rc, mask in self._turned()]


def slant_cells(slant):
    """The turned art of a slant cut into the blocks it crosses: ``[((row, across), mask)]``."""
    import math
    base = slant.base
    px = base.px
    fine = px * SLANT_SS
    mask, _scale = footprint_mask(base, fine)
    w, l = base.width, base.length
    reach = int(math.ceil(math.hypot(w, l))) + 1
    pad = reach * fine
    big = Image.new('L', (mask.size[0] + 2 * pad, mask.size[1] + 2 * pad), 0)
    big.paste(mask, (pad, pad))
    # The pivot: the middle of the rear row's middle block, the block clicked.
    cx, cy = pad + w * fine // 2, pad + (2 * l - 1) * fine // 2
    angle = math.degrees(math.atan(1.0 / slant.n))
    # PIL turns anticlockwise on screen; front up, a lean to the right is clockwise.
    turned = big.rotate(-angle if slant.veer == 'r' else angle, resample=Image.BICUBIC,
                        center=(cx, cy))
    # Back to texture pixels, on a grid with the block clicked a whole cell.
    ox, oy = cx - fine // 2, cy - fine // 2
    lo_x = ox - reach * fine
    lo_y = oy - reach * fine
    span = 2 * reach + 1
    turned = turned.crop((lo_x, lo_y, lo_x + span * fine, lo_y + span * fine))
    turned = turned.resize((span * px, span * px), Image.LANCZOS)
    turned = turned.point(lambda a: 255 if a >= 128 else 0)
    if base.bold:
        turned = turned.filter(ImageFilter.MaxFilter(2 * base.bold + 1))
    out = []
    for gy in range(span):
        for gx in range(span):
            row, across = reach - gy, gx - reach
            cell = turned.crop((gx * px, gy * px, (gx + 1) * px, (gy + 1) * px))
            if cell.getbbox() is not None or (row, across) == (0, 0):
                out.append(((row, across), cell))
    out.sort(key=lambda e: (e[0][0], e[0][1]))
    return out


def slant_catalogue(catalogue):
    """Every slant of every stencil in ``SLANT_BASES``, base by base, slope by slope, left then
    right."""
    by_key = dict((s.key, s) for s in catalogue)
    return [SlantStencil(by_key[k], n, veer) for k in SLANT_BASES for n in SLANT_RUNS
            for veer in ('l', 'r')]


def legacy_symbols():
    """The art of the four older lane symbols (``BlockRoadPaintSymbol``), redrawn from the same
    drawings at a reduced size: the bicycle upright for the road user, its wheels side by side
    across the lane at the near end. Their ids and metadata are a contract and stay; a long one
    keeps the bicycle on its rear block. Drawn small, their strokes are thickened a pixel."""
    bike = drawn(bicycle, length_m=72 * IN)
    arrow = drawn(through_arrow, length_m=72 * IN)
    return {
        'sharrow': Stencil('sharrow', 'white', 1, 1, '', drawn(sharrow, length_m=112 * IN),
                           px=128, bold=1),
        'sharrow_long': Stencil('sharrow_long', 'white', 1, 2, '',
                                drawn(sharrow, length_m=112 * IN), px=128, bold=1),
        'bike_lane': Stencil('bike_lane', 'white', 1, 1, '', stacked([arrow, bike], 12 * IN),
                             px=128, bold=1),
        'bike_lane_long': Stencil('bike_lane_long', 'white', 1, 2, '', per_block([arrow, bike]),
                                  px=128, bold=1),
    }


#: The other languages' names of the stencils, (de_de, es_es, sv_se). A word painted on the road
#: keeps its English letters: it is what the marking says.
def _w(word_):
    return ('Schriftzug %s' % word_, 'Palabra %s' % word_, 'Ordet %s' % word_)


NAMES_I18N = {
    'arrow_through': ('Pfeil Geradeaus', 'Flecha Recto', 'Pil Rakt Fram'),
    'arrow_left': ('Pfeil Links', 'Flecha Izquierda', 'Pil Vänster'),
    'arrow_right': ('Pfeil Rechts', 'Flecha Derecha', 'Pil Höger'),
    'arrow_through_left': ('Pfeil Geradeaus und Links', 'Flecha Recto e Izquierda',
                           'Pil Rakt Fram och Vänster'),
    'arrow_through_right': ('Pfeil Geradeaus und Rechts', 'Flecha Recto y Derecha',
                            'Pil Rakt Fram och Höger'),
    'arrow_uturn': ('Wendepfeil', 'Flecha de Cambio de Sentido', 'U-svängspil'),
    'arrow_uturn_left': ('Wendepfeil und Links', 'Flecha de Cambio de Sentido e Izquierda',
                         'U-svängspil och Vänster'),
    'arrow_lane_reduction_right': ('Verschwenkungspfeil (Rechter Fahrstreifen Endet)',
                                   'Flecha de Reducción de Carril (Termina el Derecho)',
                                   'Körfältsminskningspil (Höger Körfält Upphör)'),
    'arrow_lane_reduction_left': ('Verschwenkungspfeil (Linker Fahrstreifen Endet)',
                                  'Flecha de Reducción de Carril (Termina el Izquierdo)',
                                  'Körfältsminskningspil (Vänster Körfält Upphör)'),
    'arrow_wrong_way': ('Falschfahrerpfeil', 'Flecha de Sentido Contrario', 'Pil mot Fel Riktning'),
    'word_stop': _w('STOP'), 'word_ahead': _w('AHEAD'), 'word_only': _w('ONLY'),
    'word_bus': _w('BUS'), 'word_xing': _w('XING'), 'word_ped': _w('PED'),
    'word_slow': _w('SLOW'), 'word_keep': _w('KEEP'), 'word_clear': _w('CLEAR'),
    'word_signal': _w('SIGNAL'), 'word_school': _w('SCHOOL'),
    'word_bike': _w('BIKE'), 'word_lane': _w('LANE'),
    'yield_line': ('Haifischzähne', 'Línea de Ceda el Paso (Dientes de Tiburón)',
                   'Väjningslinje (Hajtänder)'),
    'dot_thin': ('Punktierte Verlängerung, Dünn', 'Extensión Punteada, Fina',
                 'Prickad Förlängning, Tunn'),
    'dot_thick': ('Punktierte Verlängerung, Dick', 'Extensión Punteada, Gruesa',
                  'Prickad Förlängning, Tjock'),
    'yield_ahead': ('Vorfahrt-Gewähren-Dreieck', 'Triángulo de Ceda el Paso Adelante',
                    'Väjningstriangel'),
    'yield_ahead_long': ('Vorfahrt-Gewähren-Dreieck, Hohe Geschwindigkeit',
                         'Triángulo de Ceda el Paso Adelante, Alta Velocidad',
                         'Väjningstriangel, Hög Hastighet'),
    'rr_crossing': ('Bahnübergang (X und RR)', 'Paso a Nivel (X y RR)', 'Järnvägskorsning (X och RR)'),
    'hov_diamond': ('Raute für Vorrangfahrstreifen', 'Rombo de Carril Preferente',
                    'Romb för Prioriterat Körfält'),
    'speed_hump_a': ('Bodenschwellen-Winkel (Variante A)', 'Cheurón de Reductor (Opción A)',
                     'Farthindersvinkel (Alternativ A)'),
    'speed_hump_b': ('Bodenschwellen-Winkel (Variante B)', 'Cheurón de Reductor (Opción B)',
                     'Farthindersvinkel (Alternativ B)'),
    'speed_hump_c': ('Bodenschwellen-Winkel (Variante C)', 'Cheurón de Reductor (Opción C)',
                     'Farthindersvinkel (Alternativ C)'),
    'speed_hump_bar_8ft': ('Schwellen-Vorwarnbalken (8 ft)', 'Barra de Aviso de Reductor (8 ft)',
                          'Förvarningsstreck för Farthinder (8 ft)'),
    'speed_hump_bar_7ft': ('Schwellen-Vorwarnbalken (7 ft)', 'Barra de Aviso de Reductor (7 ft)',
                          'Förvarningsstreck för Farthinder (7 ft)'),
    'speed_hump_bar_6ft': ('Schwellen-Vorwarnbalken (6 ft)', 'Barra de Aviso de Reductor (6 ft)',
                          'Förvarningsstreck för Farthinder (6 ft)'),
    'speed_hump_bar_5ft': ('Schwellen-Vorwarnbalken (5 ft)', 'Barra de Aviso de Reductor (5 ft)',
                          'Förvarningsstreck för Farthinder (5 ft)'),
    'speed_hump_bar_4ft': ('Schwellen-Vorwarnbalken (4 ft)', 'Barra de Aviso de Reductor (4 ft)',
                          'Förvarningsstreck för Farthinder (4 ft)'),
    'speed_hump_bar_3ft': ('Schwellen-Vorwarnbalken (3 ft)', 'Barra de Aviso de Reductor (3 ft)',
                          'Förvarningsstreck för Farthinder (3 ft)'),
    'speed_hump_bar_2ft': ('Schwellen-Vorwarnbalken (2 ft)', 'Barra de Aviso de Reductor (2 ft)',
                          'Förvarningsstreck för Farthinder (2 ft)'),
    'speed_hump_bar_1ft': ('Schwellen-Vorwarnbalken (1 ft)', 'Barra de Aviso de Reductor (1 ft)',
                          'Förvarningsstreck för Farthinder (1 ft)'),
    'gore_chevron': ('Sperrflächen-Winkel (Weiß)', 'Cheurón de Isleta (Blanco)',
                     'Spärrområdesvinkel (Vit)'),
    'yellow_gore_chevron': ('Sperrflächen-Winkel (Gelb)', 'Cheurón de Isleta (Amarillo)',
                            'Spärrområdesvinkel (Gul)'),
    'speed_reduction': ('Geschwindigkeitsreduzierungs-Markierung', 'Marca de Reducción de Velocidad',
                        'Hastighetsdämpande Markering'),
    'accessible_parking': ('Behindertenparkplatz-Symbol', 'Símbolo de Estacionamiento Accesible',
                           'Symbol för Tillgänglig Parkering'),
    'ev_charging': ('E-Auto-Ladesymbol', 'Símbolo de Carga de VE', 'Laddsymbol för Elbil'),
    'ev_only': _w('EV ONLY'),
    'bike_symbol': ('Fahrradsymbol', 'Símbolo de Bicicleta', 'Cykelsymbol'),
    'bike_arrow': ('Radfahrstreifen-Pfeil', 'Flecha de Carril Bici', 'Cykelfältspil'),
    'bike_arrow_left': ('Fahrrad-Abbiegepfeil (Links)', 'Flecha de Giro Bici (Izquierda)',
                        'Svängpil för Cykel (Vänster)'),
    'bike_arrow_right': ('Fahrrad-Abbiegepfeil (Rechts)', 'Flecha de Giro Bici (Derecha)',
                         'Svängpil för Cykel (Höger)'),
    'sharrow_full': ('Gemeinsame Fahrspur, Volle Größe', 'Carril Compartido, Tamaño Completo',
                     'Delat Körfält, Full Storlek'),
    'bike_detector': ('Fahrraddetektor-Symbol', 'Símbolo de Detector de Bicicletas',
                      'Symbol för Cykeldetektor'),
    'crossing_square': ('Fahrrad-Querungsquadrat', 'Cuadro de Cruce Ciclista', 'Cykelöverfartsruta'),
}
