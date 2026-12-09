#!/usr/bin/env python3
"""Generate the signs that fill the gaps found by the 2026-09 catalogue review.

One catalogue, one command. Each entry names a sign, the shape of plate it goes on, where its
face comes from (the official FHWA drawing through shs_signs, or Highway Gothic text through
render_sign where the book has no sign at the mod's wording), the plain sign it sits beside in
the creative tab, and its display name in the four shipped languages.
From that the script writes:

    textures/blocks/trafficsigns/<registry>.png          square, drawn at the plate's aspect
    textures/blocks/trafficsigns/<registry>_back.png     silhouette signs only: the gray back
    blockstates/<registry>.json                          the shape sibling's, retextured

and with --apply also inserts the lang line into every language file and the tab line after
its sibling in CsmTabRoadSigns. Without --apply the lang and tab lines are printed.

Plates and aspects. A sign texture is square but is stretched onto its model's plate, so the
face is drawn at the plate's aspect and then squished to 128 x 128; in the world it comes back
out at the right proportions. It is stored at the size sign_texture_size gives its plate
(85.3 texels a block: 128 px up to 1.5 blocks, which is every shape but the landscape and
ultratall ones, at 256). The shapes and the sibling whose blockstate is cloned for each:

    diamond    23 x 23  signbump            warning diamonds
    portrait   16 x 21  signspeed65         speed limits and other tall regulatory signs
    square     16 x 16  signnouturn         square regulatory signs and 24" plaques
    wide       22 x 16  signwrongway        landscape regulatory signs
    plaque     16 x 8   signaheadplaque     supplemental plaques
    silhouette 23 x 23  yieldsign           anything whose outline is none of the above: the
                                            yield model draws the texture's own alpha on a bare
                                            plate, with a gray back texture on slot "2"
    paddle     8 x 24   (itself)            the in-street pedestrian sign, a 12 x 36 face on a
                                            low base (model in_street_sign, double sided); no
                                            pole, so the shift and downward variants are inert

Run from the repo root:  python dev-env-utils/scripts/gen_gap_signs.py [--apply] [--check]
"""

import json
import math
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402
import render_sign as rs  # noqa: E402
import shs_signs as shs  # noqa: E402
import sign_texture_size as sts  # noqa: E402

SS = rs.SS
SIZE = rs.SIZE  # supersampled square canvas
OWNER = layout.owner_of_folder('trafficsigns')
TEX_DIR = layout.asset_dir_for_write(OWNER, 'textures/blocks/trafficsigns')
BS_DIR = layout.asset_dir_for_write(OWNER, 'blockstates')
LANG_DIR = layout.asset_dir_for_write(OWNER, 'lang')
TAB = layout.resolve_source('tabs/CsmTabRoadSigns.java')

YELLOW = shs.MOD_COLOURS['yellow']
WHITE = shs.MOD_COLOURS['white']
BLACK = shs.MOD_COLOURS['black']
RED = shs.MOD_COLOURS['red']
FYG = shs.MOD_COLOURS['fyg']
GREEN = shs.MOD_COLOURS['green']

SHAPES = {
    'diamond': ('signbump', 1.0),
    'portrait': ('signspeed65', 16 / 21),
    'square': ('signnouturn', 1.0),
    'wide': ('signwrongway', 22 / 16),
    'plaque': ('signaheadplaque', 2.0),
    'silhouette': ('yieldsign', 1.0),
    'circle': ('signfdcstandpipe', 1.0),
    # the in-street paddle: its own model (in_street_sign, 8 x 24 double sided on a low base)
    # and its own blockstate, so the shape clones itself
    'paddle': ('signstatelawstopforpeds', 8 / 24),
    'landscape': ('signrdclosed', 32 / 24),   # the 48 x 36 rectangles (ROAD CLOSED)
    'ultratall': ('signpost50min30', 20 / 40),
    'banner': ('buslanesign', 26 / 11),       # the NYC bus lane banner (end_road_work_sign model)  # the 24 x 48 speed / minimum signs (metal_sign_ultratall_wide)
    # the narrow tall plates the kept-artwork signs brought (12.6 x 21 and 10.5 x 21, one
    # block tall) and the 16 x 40 ultratall, for the 11th Edition signs drawn at those shapes
    'narrow': ('ladotsignalsync', 12.6 / 21),
    'extranarrow': ('verizondig', 10.5 / 21),
    'ultratallnarrow': ('thicklysettledspeedlimit25mphsign', 16 / 40),
}
# Plates gen_sign_plates.py cuts for the 11th Edition signs no plate above fits: a sibling's
# blockstate is cloned and its three shift models swapped for the plate's own
_PLATE_MODELS = {
    'bikes_use_ped_signal_sign': 'metal_sign_%s',
    'metal_signpostback_tall_sign_setback': 'metal_signpostback_%s_sign_setback',
    'metal_signpostback_tall_sign_back_to_back': 'metal_signpostback_%s_sign_back_to_back',
    'ahead_sign': 'metal_sign_%s',
    'metal_signpostback_half_sign_setback': 'metal_signpostback_%s_sign_setback',
    'metal_signpostback_half_sign_back_to_back': 'metal_signpostback_%s_sign_back_to_back',
    'ahead_straight_arrow_sign': 'metal_sign_%s',
    'metal_signpostback_sign_setback': 'metal_signpostback_%s_sign_setback',
    'metal_signpostback_sign_back_to_back': 'metal_signpostback_%s_sign_back_to_back',
}
NEW_PLATES = {   # shape: (sibling, aspect, plate in gen_sign_plates.PLATES)
    'tallr7': ('signspeed65', 14 / 21, 'tall_r7'),
    'strip3': ('signaheadplaque', 3.0, 'strip_third'),
    'strip4': ('signaheadplaque', 4.0, 'strip_quarter'),
    'lanewide': ('signnouturn', 22 / 13.75, 'lane_wide'),
    'squat': ('signnouturn', 7 / 6, 'squat'),
}
for _shape, (_sib, _aspect, _plate) in NEW_PLATES.items():
    SHAPES[_shape] = (_sib, _aspect)
LANGS = ('en_us', 'es_es', 'de_de', 'sv_se')


# ----------------------------------------------------------------------------- canvases

def _canvas(aspect):
    """A transparent supersampled canvas at the plate's aspect (width = aspect * height)."""
    w = int(round(SIZE * aspect)) if aspect >= 1 else SIZE
    h = SIZE if aspect >= 1 else int(round(SIZE / aspect))
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def _finish(img, size=128):
    """Squish the aspect canvas to the square texture the plate stretches back out."""
    return img.resize((size, size), Image.LANCZOS)


def _rounded_panel(img, bg, fg, radius=7):
    """Rounded panel filling the canvas with the thin inset border every rendered sign has."""
    d = ImageDraw.Draw(img)
    m, inset, stroke = 3 * SS, 2 * SS, 3 * SS
    box = (m, m, img.width - m, img.height - m)
    d.rounded_rectangle(box, radius=radius * SS, fill=bg)
    d.rounded_rectangle((box[0] + inset, box[1] + inset, box[2] - inset, box[3] - inset),
                        radius=max(2, radius * SS - inset), outline=fg, width=stroke)
    pad = inset + stroke + 5 * SS
    return d, (box[0] + pad, box[1] + pad, box[2] - pad, box[3] - pad)


def _diamond_panel(img, bg, fg):
    """The warning diamond on a square canvas, as render_sign draws it."""
    m, inset, stroke = 3 * SS, 2 * SS, 3 * SS
    side = int((SIZE - 2 * m) / math.sqrt(2))
    sq = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sq)
    r = int(8 * SS)
    sd.rounded_rectangle((0, 0, side - 1, side - 1), radius=r, fill=bg)
    sd.rounded_rectangle((inset, inset, side - 1 - inset, side - 1 - inset),
                         radius=max(2, r - inset), outline=fg, width=stroke)
    sq = sq.rotate(45, expand=True, resample=Image.BICUBIC)
    img.alpha_composite(sq, ((SIZE - sq.width) // 2, (SIZE - sq.height) // 2))
    return ImageDraw.Draw(img)


def text_sign(shape, lines, bg, fg):
    """A text-only sign on the given plate shape, set in the FHWA series. A diamond is the book's
    W8-1 panel laid out by gen_official_faces.TEXT_DIAMOND, as the re-faced worded warnings are;
    any other shape is the rounded panel with the lines at the largest cap height that fits, in
    the widest of Series D, C, B that fits at it."""
    if shape == 'diamond':
        import gen_official_faces as gof
        return gof.TEXT_DIAMOND(list(lines), bg, shift=True)()[0].fn(1.0)
    aspect = SHAPES[shape][1]
    img = _canvas(aspect)
    _d, (x0, y0, x1, y1) = _rounded_panel(img, bg, fg)
    n = len(lines)
    bw, bh = x1 - x0, y1 - y0
    cap = min(bh * 0.55, bh / (n * 1.5 - 0.5) * 0.9)
    while cap > 8:
        series = shs.pick_series(lines, cap, bw, ('D', 'C', 'B'))
        if all(shs.legend_width(t, series, cap) <= bw for t in lines):
            break
        cap *= 0.97
    pitch = cap * 1.5
    first = (y0 + y1) / 2 - (n - 1) * pitch / 2
    for k, t in enumerate(lines):
        shs.set_legend_line(img, t, (x0 + x1) / 2, first + k * pitch, cap, bw, fg, series)
    return _finish(img, _size(shape))


# ----------------------------------------------------------------------------- official faces
# Everything whose design FHWA publishes is rendered from the Standard Highway Signs drawings
# (shs_signs.py) rather than drawn here; only the legends the book does not carry at the
# mod's wording (1000 FT, NEXT 2 MILES, the lane closures with AHEAD, ...) are set in text.
# The palette mapping and the plate fit live in shs_signs.official_face.

def _stretch(shape):
    # a silhouette IS its outline; every other plate is filled edge to edge
    return 0.0 if shape == 'silhouette' else None


def _size(shape):
    # The size a face is DRAWN at. A plaque's small two-line legend and the 1:3 paddle's are
    # set at 256 so the strokes are crisp; the stored size is the plate's
    # (sign_texture_size.fit in main), which brings the one-block plaque and paddle to 128
    # and keeps the landscape and ultratall plates, two blocks and more, at 256
    return 256 if shape in ('plaque', 'paddle', 'landscape', 'ultratall') else shs.DEFAULT_TEX


def SHS(shape, chapter, page, pick=0, mirror=False, palette=None, replace=None,
        mirror_symbols=False):
    """A face from a page of the 2004 SHS book (0-based page; ``pick`` for pages with more
    than one sign). ``mirror`` makes the left-hand version of a symbol sign the book draws
    right-handed only; ``mirror_symbols`` does the same for a sign with a legend, flipping
    the arrow but not the words; ``replace=('50', '10')`` re-sets the one numeral the page
    draws."""
    return lambda: shs.official_face(shs.book_sign(chapter, page, pick, replace=replace,
                                                   mirror_symbols=mirror_symbols),
                                     SHAPES[shape][1], mirror, palette, size=_size(shape),
                                     stretch_tol=_stretch(shape))


# The 2024 drawings print their green and orange a little off the 2004 book's; mapped exactly
# here rather than in shs_signs.SHS_PALETTE, so no existing face's edge pixels move
SHS2024_PALETTE = {(0, 111, 84): GREEN, (247, 146, 29): shs.MOD_COLOURS['orange']}


def S24(shape, code, sheet=1, pick=None, mirror=False, palette=None, flip_band=None, **kw):
    """A face from the 2024 edition of the book, the 11th Edition design, by its designation
    (shs_signs.sign2024). ``mirror`` flips the whole face (a symbol sign's other hand). The
    2024 pages set their words as outlines, so ``mirror_symbols`` would flip the words too: for
    the other hand of an arrow that has a band of the sign to itself, ``flip_band=(top,
    bottom)`` (fractions of the face's height) mirrors just that band. Drawn at 256 and stored
    at the plate's size by sign_texture_size.fit, as every face is."""
    pal = dict(SHS2024_PALETTE)
    pal.update(palette or {})

    def draw():
        face = shs.official_face(shs.sign2024(code, pick, sheet, **kw), SHAPES[shape][1],
                                 mirror, pal, size=256, stretch_tol=_stretch(shape))
        if flip_band:
            box = (0, int(round(flip_band[0] * face.height)), face.width,
                   int(round(flip_band[1] * face.height)))
            face.paste(face.crop(box).transpose(Image.FLIP_LEFT_RIGHT), box[:2])
        return face
    return draw


def SHSI(shape, code, variant=None):
    """A face from an interim SHS ZIP (a sign added or redrawn since the book)."""
    return lambda: shs.official_face(shs.interim_sign(code, variant), SHAPES[shape][1],
                                     size=_size(shape), stretch_tol=_stretch(shape))


# ----------------------------------------------------------------------------- custom legends
# Signs no drawing exists for, set line by line from a photograph.

def _legend_line_at(img, text, cx, cy, cap_h, max_w, colour=BLACK, condense=1.0):
    """:func:`_legend_line` centred on ``cx`` rather than on the canvas."""
    layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
    _legend_line(layer, text, cy, cap_h, max_w, colour, condense)
    box = layer.getbbox()
    if box is None:
        return
    img.alpha_composite(layer.crop(box), (int(round(cx - (box[2] - box[0]) / 2)), box[1]))


def _legend_line(img, text, cy, cap_h, max_w, colour=BLACK, condense=1.0):
    """One line centred at ``cy`` with capitals ``cap_h`` tall (canvas px), in the FHWA series
    the book would use (shs_signs.set_legend_line) and never wider than ``max_w``. ``condense``
    is a series name or tuple of them; an old float squash factor maps onto the narrower series
    it stood in for (shs_signs.prefer_for)."""
    shs.set_legend_line(img, text, img.width / 2, cy, cap_h, max_w, colour, condense)


def ct_construction_ahead():
    """Connecticut's construction-zone liability sign (Conn. Gen. Stat. 13a-115 / 13a-145):
    a 48 x 36 orange rectangle with a black border and six lines in three sizes, as
    photographed on the state's work zones."""
    img = _canvas(SHAPES['landscape'][1])
    W, H = img.width, img.height
    d = ImageDraw.Draw(img)
    m = int(H * 0.012)
    d.rounded_rectangle((m, m, W - m, H - m), radius=int(H * 0.04), fill=rs.ORANGE)
    inset, stroke = int(H * 0.035), int(H * 0.022)
    d.rounded_rectangle((inset, inset, W - inset, H - inset), radius=int(H * 0.03),
                        outline=BLACK, width=stroke)
    max_w = W * 0.86
    # (text, centre y, cap height, condense) as fractions of the height
    for text, cy, cap, cond in (
            ('CONSTRUCTION', 0.190, 0.095, 0.78),
            ('AHEAD', 0.345, 0.095, 0.78),
            ('ROAD  USE  RESTRICTED', 0.500, 0.072, 0.74),
            ('STATE  LIABILITY  LIMITED', 0.625, 0.072, 0.74),
            ('GENERAL  STATUTES      SEC.  13a-115,13a-145', 0.745, 0.046, 0.72),
            ('COMMISSIONER  OF  TRANSPORTATION', 0.845, 0.046, 0.72)):
        _legend_line(img, text, cy * H, cap * H, max_w, condense=cond)
    return _finish(img, _size('landscape'))


ACCESSIBLE_ICON = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'artwork', 'accessible_icon.svg')


def _accessible_icon(w, h):
    """The Accessible Icon Project's symbol (accessibleicon.org, free to use), rendered white
    on transparency to fit ``w`` x ``h``."""
    import fitz
    doc = fitz.open(ACCESSIBLE_ICON)
    page = doc[0]
    # the artwork sits in the middle of a letter-sized canvas: crop to its ink
    rect = None
    for d in page.get_drawings():
        rect = d['rect'] if rect is None else rect | d['rect']
    scale = min(w / rect.width, h / rect.height)
    pix = page.get_pixmap(matrix=fitz.Matrix(scale, scale), clip=rect, alpha=True)
    icon = Image.frombytes('RGBA', (pix.width, pix.height), pix.samples)
    white = Image.new('RGBA', icon.size, (255, 255, 255, 255))
    white.putalpha(icon.getchannel('A'))
    return white


def accessible_icon_variant(shape, chapter, page, pick=0, palette=None):
    """An official sign with the wheelchair symbol replaced by the Accessible Icon: the
    symbol's blue panel is found on the rendered face by colour, repainted, and the icon set
    in it with the same margins the original symbol keeps."""
    def make():
        import numpy as np
        face = shs.official_face(shs.book_sign(chapter, page, pick), SHAPES[shape][1],
                                 palette=palette, size=256, stretch_tol=_stretch(shape))
        px = np.array(face)
        blue = np.array(shs.MOD_COLOURS['blue'][:3])
        mask = (np.abs(px[:, :, :3].astype(int) - blue).sum(axis=2) < 60) & (px[:, :, 3] > 200)
        ys, xs = np.where(mask)
        x0, y0, x1, y1 = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
        # fill the panel's box (which is what the mask covers, holes and all)
        px[y0:y1, x0:x1] = np.where(px[y0:y1, x0:x1, 3:4] > 200, np.array(list(blue) + [255], dtype=px.dtype), px[y0:y1, x0:x1])
        out = Image.fromarray(px, 'RGBA')
        # the face is squished to the plate: the panel's true proportions come back with it
        aspect = SHAPES[shape][1]
        bw, bh = (x1 - x0), (y1 - y0)
        margin = 0.16
        iw, ih = bw * (1 - 2 * margin), bh * (1 - 2 * margin)
        icon = _accessible_icon(iw * 4 / (aspect if aspect < 1 else 1), ih * 4 * (aspect if aspect > 1 else 1))
        icon = icon.resize((max(1, int(iw)), max(1, int(ih))), Image.LANCZOS)
        out.alpha_composite(icon, (int(x0 + (bw - icon.width) / 2), int(y0 + (bh - icon.height) / 2)))
        return out
    return make


# ----------------------------------------------------------------------------- catalogue
# registry, display (en, es, de, sv), shape, drawer, tab sibling (insert after)

def DIAMOND(lines, colour):
    """A worded diamond on the book's W8-1 panel, laid out by gen_official_faces.TEXT_DIAMOND
    (the same drawer the re-faced worded warnings use), so a new sign matches them."""
    def make():
        import gen_official_faces as gof
        face, _mirror, _palette = gof.TEXT_DIAMOND(lines, shs.MOD_COLOURS[colour], shift=True)()
        return face.fn(1.0)
    return make


def COMPOSED(shape, drawer, **kw):
    """A face from one of gen_official_faces' drawn signs (BUS_LANE, ...), at this shape's plate."""
    def make():
        import gen_official_faces as gof
        face, _mirror, _palette = getattr(gof, drawer)(**kw)()
        return face.fn(SHAPES[shape][1])
    return make


def ART_SYM(name, colour, size=256):
    """A recreational pictogram the book does not draw, from black-on-clear ink in ``artwork/``,
    set white on the mod's rounded ``colour`` panel exactly as the book's pictograms are (the
    golfer, lifted off a Caltrans G200-80 golf course sign)."""
    def make():
        ink = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'artwork', name))
        return shs.symbol_on_panel(ink, shs.MOD_COLOURS[colour], 1.0, size=size)
    return make


def BIKE_OVER(shape, lines, chapter='Regulatory', page=122):
    """The book's bicycle over the mod's own ``lines`` on a plate the R9-5 panel cannot be
    stretched to: the bike is lifted off the blank panel at its own proportions and set in the
    top of the rounded panel, the lines below it as text_sign sets them."""
    def make():
        import numpy as np
        panel = shs.recolour(shs.book_sign(chapter, page, blank=True), shs.SHS_PALETTE)
        a = np.asarray(panel.convert('RGBA')).astype(np.int32)
        h, w = a.shape[:2]
        dark = (a[..., :3].sum(axis=2) < 200) & (a[..., 3] > 128)
        # inside the border only: the bike is the ink in the top half, clear of the rim
        m = int(min(w, h) * 0.1)
        inner = np.zeros_like(dark)
        inner[m:h // 2, m:w - m] = True
        ys, xs = np.where(dark & inner)
        bike = panel.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
        img = _canvas(SHAPES[shape][1])
        _d, (x0, y0, x1, y1) = _rounded_panel(img, WHITE, BLACK)
        bw, bh = x1 - x0, y1 - y0
        # the bike takes the top 55% of the field, the legend the rest
        sy1 = y0 + bh * 0.55
        scale = min(bw * 0.86 / bike.width, (sy1 - y0) * 0.9 / bike.height)
        bike = bike.resize((int(bike.width * scale), int(bike.height * scale)), Image.LANCZOS)
        img.alpha_composite(bike, (int((x0 + x1 - bike.width) / 2), int((y0 + sy1 - bike.height) / 2)))
        n = len(lines)
        band = y1 - sy1
        cap = min(band * 0.6, band / (n * 1.5 - 0.5) * 0.9)
        while cap > 8:
            series = shs.pick_series(lines, cap, bw, ('D', 'C', 'B'))
            if all(shs.legend_width(t, series, cap) <= bw for t in lines):
                break
            cap *= 0.97
        pitch = cap * 1.5
        first = (sy1 + y1) / 2 - (n - 1) * pitch / 2
        for k, t in enumerate(lines):
            shs.set_legend_line(img, t, (x0 + x1) / 2, first + k * pitch, cap, bw, BLACK, series)
        return _finish(img, _size(shape))
    return make


# --- electric vehicle charging (#315). The D9-11b symbol (the EV pump) is not in the 2004 book
# (it came with the 2009 MUTCD) and has no interim ZIP, so it is FHWA's drawing as redrawn on
# Wikimedia Commons ("MUTCD D9-11b.svg", public domain), kept in artwork/. Its blue is mapped
# onto the mod's services blue; the D9-11bP plaque is the official interim drawing (SHSI).
EV_SVG = 'mutcd_d9_11b.svg'
EV_PALETTE = {(21, 81, 150): shs.MOD_COLOURS['blue'], (255, 255, 255): WHITE, (0, 0, 0): BLACK}
BLUE = shs.MOD_COLOURS['blue']


def _ev_sign(size=1024):
    import gen_official_faces as gof
    return shs.recolour(gof._svg_image(EV_SVG, size), EV_PALETTE)


def _ev_pump(size=1024):
    """The pump alone, white on clear: the symbol's white ink inside its border."""
    import numpy as np
    a = np.asarray(_ev_sign(size).convert('RGBA')).copy()
    h, w = a.shape[:2]
    m = int(w * 0.1)
    white = (a[..., :3].min(axis=2) > 200) & (a[..., 3] > 128)
    inner = np.zeros_like(white)
    inner[m:h - m, m:w - m] = True
    keep = white & inner
    out = np.zeros_like(a)
    out[keep] = list(WHITE[:3]) + [255]
    # the anti-aliased edge: partly white pixels keep a partial alpha
    soft = inner & ~keep & (a[..., 3] > 0)
    lum = a[..., :3].astype(np.float32).mean(axis=2)
    blue_l = float(np.mean(BLUE[:3]))
    k = np.clip((lum - blue_l) / (245 - blue_l), 0, 1)
    out[soft, :3] = WHITE[:3]
    out[soft, 3] = (k[soft] * 255).astype(np.uint8)
    img = Image.fromarray(out, 'RGBA')
    return img.crop(img.getchannel('A').getbbox())


def _lines_in(img, lines, x0, y0, x1, y1, colour, cap_frac=0.6):
    """``lines`` centred in the box at the largest cap height that fits, as BIKE_OVER sets
    its legend."""
    n = len(lines)
    bw, bh = x1 - x0, y1 - y0
    cap = min(bh * cap_frac, bh / (n * 1.5 - 0.5) * 0.9)
    while cap > 8:
        series = shs.pick_series(lines, cap, bw, ('D', 'C', 'B'))
        if all(shs.legend_width(t, series, cap) <= bw for t in lines):
            break
        cap *= 0.97
    pitch = cap * 1.5
    first = (y0 + y1) / 2 - (n - 1) * pitch / 2
    for k, t in enumerate(lines):
        shs.set_legend_line(img, t, (x0 + x1) / 2, first + k * pitch, cap, bw, colour, series)


def EV_SYMBOL(shape):
    """The D9-11b sign whole, fitted to the plate."""
    return lambda: shs.fit_plate(_ev_sign(), SHAPES[shape][1], size=_size(shape))


def EV_ONLY(shape, lines):
    """An R7-style permissive parking sign: green legend on white under the D9-11b symbol,
    as cities post EV CHARGING ONLY at a charging stall (the MUTCD has no federal design)."""
    def make():
        img = _canvas(SHAPES[shape][1])
        _d, (x0, y0, x1, y1) = _rounded_panel(img, WHITE, GREEN)
        bw, bh = x1 - x0, y1 - y0
        side = int(min(bw * 0.62, bh * 0.42))
        sym = _ev_sign(1024).resize((side, side), Image.LANCZOS)
        img.alpha_composite(sym, (int((x0 + x1 - side) / 2), int(y0 + bh * 0.02)))
        _lines_in(img, lines, x0, y0 + bh * 0.02 + side + bh * 0.04, x1, y1, GREEN)
        return _finish(img, _size(shape))
    return make


def EV_ARROW(shape, left):
    """An EV wayfinding sign for a lot or a garage: the D9-11b pump and a directional arrow,
    white on the services blue, the arrow on the side it points to."""
    def make():
        img = _canvas(SHAPES[shape][1])
        d, (x0, y0, x1, y1) = _rounded_panel(img, BLUE, WHITE)
        bw, bh = x1 - x0, y1 - y0
        pump = _ev_pump(1024)
        ph = bh * 0.8
        pw = pump.width * ph / pump.height
        pump = pump.resize((int(pw), int(ph)), Image.LANCZOS)
        half = bw * 0.46
        pcx = x1 - half / 2 if left else x0 + half / 2
        img.alpha_composite(pump, (int(pcx - pw / 2), int((y0 + y1 - ph) / 2)))
        # the arrow: shaft and head in the proportions of the M6-1 auxiliary
        ax0, ax1 = (x0 + bw * 0.04, x0 + bw * 0.5) if left else (x1 - bw * 0.5, x1 - bw * 0.04)
        cy = (y0 + y1) / 2
        head_l, head_h, shaft_h = (ax1 - ax0) * 0.48, bh * 0.62, bh * 0.2
        if left:
            tip, base, tail = ax0, ax0 + head_l, ax1
        else:
            tip, base, tail = ax1, ax1 - head_l, ax0
        d.polygon([(tip, cy), (base, cy - head_h / 2), (base, cy - shaft_h / 2),
                   (tail, cy - shaft_h / 2), (tail, cy + shaft_h / 2), (base, cy + shaft_h / 2),
                   (base, cy + head_h / 2)], fill=WHITE)
        return _finish(img, _size(shape))
    return make


def T(shape, lines, bg=YELLOW, fg=BLACK):
    return lambda: text_sign(shape, lines, bg, fg)


def gray_back(face):
    """The back of a silhouette sign: the face's outline in unpainted gray."""
    return shs.back_texture(face)


CATALOGUE = [
    # --- regulatory
    ('signpostkeepleft', ('Keep Left Sign', 'Señal de Mantenerse a la Izquierda',
                          'Links Halten Schild', 'Håll Vänster-Vägmärke'),
     'portrait', SHS('portrait', 'Regulatory', 71), 'signpostkeepright'),
    ('signspeed10', ('Speed Limit 10 Sign', 'Señal de Límite de Velocidad 10',
                     'Geschwindigkeitsbegrenzung 10 Schild', 'Hastighetsbegränsning 10-Vägmärke'),
     'portrait', SHS('portrait', 'Regulatory', 11, replace=('50', '10')), 'signspeed0'),
    ('signspeed60', ('Speed Limit 60 Sign', 'Señal de Límite de Velocidad 60',
                     'Geschwindigkeitsbegrenzung 60 Schild', 'Hastighetsbegränsning 60-Vägmärke'),
     'portrait', SHS('portrait', 'Regulatory', 11, replace=('50', '60')), 'signpostspeed55'),
    ('signspeed70', ('Speed Limit 70 Sign', 'Señal de Límite de Velocidad 70',
                     'Geschwindigkeitsbegrenzung 70 Schild', 'Hastighetsbegränsning 70-Vägmärke'),
     'portrait', SHS('portrait', 'Regulatory', 11, replace=('50', '70')), 'signspeed65'),
    ('signrightmustturnright', ('Right Lane Must Turn Right Sign',
                                'Señal de Carril Derecho Debe Girar a la Derecha',
                                'Rechte Spur Muss Rechts Abbiegen Schild',
                                'Höger Körfält Måste Svänga Höger-Vägmärke'),
     'square', SHS('square', 'Regulatory', 32), 'signrightahead'),
    ('signnoleftoruturn', ('No Left Turn or U-Turn Sign', 'Señal de Prohibido Girar a la Izquierda o en U',
                           'Kein Linksabbiegen oder Wenden Schild', 'Förbjuden Vänstersväng eller U-sväng-Vägmärke'),
     'square', SHS('square', 'Regulatory', 61), 'signnoleftturn'),
    ('signroundaboutdirectional', ('Roundabout Directional Arrow Sign', 'Señal de Flecha Direccional de Rotonda',
                                   'Kreisverkehr Richtungspfeil Schild', 'Rondell Riktningspil-Vägmärke'),
     'wide', SHSI('wide', 'r06_04'), 'signr105a'),
    ('signroundaboutplaque', ('Roundabout Sign (Plaque)', 'Señal de Rotonda (Placa)',
                              'Kreisverkehr Schild (Zusatzschild)', 'Rondell-Vägmärke (Tilläggsskylt)'),
     'plaque', T('plaque', ['ROUNDABOUT'], WHITE, BLACK), 'signroundaboutdirectional'),
    # --- warning
    ('signbepreparedtostop', ('Be Prepared To Stop Sign', 'Señal de Prepárese para Detenerse',
                              'Bremsbereit Sein Schild', 'Var Beredd att Stanna-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 25), 'basestationradiosign'),
    ('signfallingrocks', ('Fallen Rocks Sign', 'Señal de Rocas Caídas',
                          'Steinschlag Schild', 'Stenras-Vägmärke'),
     'diamond', SHSI('diamond', 'w08_14', '24x24'), 'signexit25'),
    ('signhorse', ('Horse Crossing Sign', 'Señal de Cruce de Caballos',
                   'Reiter Schild', 'Ridande-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 97), 'signhill'),
    ('signloosegravel', ('Loose Gravel Sign', 'Señal de Gravilla Suelta',
                         'Rollsplitt Schild', 'Löst Grus-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 64), 'signleftrightarrow'),
    ('signreversecurveleft', ('Reverse Curve Left Sign', 'Señal de Curva Inversa a la Izquierda',
                              'Doppelkurve Links Schild', 'Dubbelkurva Vänster-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 4, mirror=True), 'signrampsignalahead'),
    ('signreversecurveright', ('Reverse Curve Right Sign', 'Señal de Curva Inversa a la Derecha',
                               'Doppelkurve Rechts Schild', 'Dubbelkurva Höger-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 4), 'signreversecurveleft'),
    ('signreverseturnleft', ('Reverse Turn Left Sign', 'Señal de Giro Inverso a la Izquierda',
                             'Doppelkurve Scharf Links Schild', 'Skarp Dubbelkurva Vänster-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 3, mirror=True), 'signreversecurveright'),
    ('signreverseturnright', ('Reverse Turn Right Sign', 'Señal de Giro Inverso a la Derecha',
                              'Doppelkurve Scharf Rechts Schild', 'Skarp Dubbelkurva Höger-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 3), 'signreverseturnleft'),
    ('signroadnarrows', ('Road Narrows Sign', 'Señal de Estrechamiento de Calzada',
                         'Fahrbahnverengung Schild', 'Avsmalnande Väg-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 35), 'signhightideroadflood'),
    ('signroughroad', ('Rough Road Sign', 'Señal de Calzada Irregular',
                       'Unebene Fahrbahn Schild', 'Ojämn Väg-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 65), 'signroadsplit'),
    ('signrunawaytruckramp', ('Runaway Truck Ramp Sign', 'Señal de Rampa de Escape para Camiones',
                              'Notfallspur Schild', 'Nödficka för Lastbilar-Vägmärke'),
     'wide', SHS('wide', 'Warning', 53), 'signroundabout'),
    ('signnopassingzone', ('No Passing Zone Sign', 'Señal de Zona de Prohibido Adelantar',
                           'Überholverbot Schild', 'Omkörningsförbud-Vägmärke'),
     'silhouette', SHS('silhouette', 'Warning', 118), 'signnooutlet'),
    # --- plaques
    ('signcrosstrafficdoesnotstop', ('Cross Traffic Does Not Stop Sign (Plaque)',
                                     'Señal de Tráfico Transversal No Se Detiene (Placa)',
                                     'Querverkehr Hält Nicht Schild (Zusatzschild)',
                                     'Korsande Trafik Stannar Inte-Vägmärke (Tilläggsskylt)'),
     'plaque', SHS('plaque', 'Warning', 32), 'signcow'),
    ('sign500feet', ('500 Feet Sign (Plaque)', 'Señal de 500 Pies (Placa)',
                     '500 Fuß Schild (Zusatzschild)', '500 Fot-Vägmärke (Tilläggsskylt)'),
     'plaque', SHS('plaque', 'Warning', 122), 'sign4way'),
    ('sign1000feet', ('1000 Feet Sign (Plaque)', 'Señal de 1000 Pies (Placa)',
                      '1000 Fuß Schild (Zusatzschild)', '1000 Fot-Vägmärke (Tilläggsskylt)'),
     'plaque', T('plaque', ['1000 FT']), 'sign500feet'),
    ('signnext2miles', ('Next 2 Miles Sign (Plaque)', 'Señal de Próximas 2 Millas (Placa)',
                        'Nächste 2 Meilen Schild (Zusatzschild)', 'Nästa 2 Miles-Vägmärke (Tilläggsskylt)'),
     'plaque', T('plaque', ['NEXT 2 MILES']), 'signnewsignal'),
    # The fire station emergency-exit signal's plaques, under the W11-8 fire truck sign (#391).
    # The book's W11-12p (Warning p. 2-103) is the three-line EMERGENCY SIGNAL AHEAD, 24 x 18 (4:3),
    # drawn here off that page onto the 22 x 16 plate (3% wider than the drawing); the two-line
    # EMERGENCY SIGNAL wording some agencies post has no drawing, so it is set in the FHWA series
    # on the ordinary 2:1 supplemental plaque.
    ('signemergencysignalplaque', ('Emergency Signal Sign (Plaque)',
                                   'Señal de Semáforo de Emergencia (Placa)',
                                   'Notsignal-Schild (Zusatzschild)',
                                   'Nödsignal-Vägmärke (Tilläggsskylt)'),
     'plaque', T('plaque', ['EMERGENCY', 'SIGNAL']), 'signfiretruck'),
    ('signemergencysignalahead', ('Emergency Signal Ahead Sign (Plaque)',
                                  'Señal de Semáforo de Emergencia Adelante (Placa)',
                                  'Notsignal Voraus Schild (Zusatzschild)',
                                  'Nödsignal Framför-Vägmärke (Tilläggsskylt)'),
     'wide', SHS('wide', 'Warning', 102), 'signemergencysignalplaque'),
    # --- pedestrian and school (Phase 2)
    ('signyieldheretopeds', ('Yield Here To Pedestrians Sign', 'Señal de Ceda el Paso Aquí a Peatones',
                             'Hier Fußgängern Vorfahrt Gewähren Schild', 'Lämna Företräde Här för Fotgängare-Vägmärke'),
     'square', SHS('square', 'Regulatory', 6), 'signusecrosswalkright'),
    ('signendschoolzone', ('End School Zone Sign', 'Señal de Fin de Zona Escolar',
                           'Ende Schulzone Schild', 'Slut på Skolzon-Vägmärke'),
     'portrait', SHS('portrait', 'School', 11), 'signyieldheretopeds'),
    ('signschoolbusstopahead', ('School Bus Stop Ahead Sign', 'Señal de Parada de Autobús Escolar Adelante',
                                'Schulbushaltestelle Voraus Schild', 'Skolbusshållplats Framför-Vägmärke'),
     'silhouette', SHSI('silhouette', 's03_01'), 'signendschoolzone'),
    ('signschoolcrossing', ('School Crossing Sign', 'Señal de Cruce Escolar',
                            'Schulweg Schild', 'Skolövergång-Vägmärke'),
     'silhouette', SHS('silhouette', 'School', 0, palette={(255, 245, 0): FYG}), 'signschoolbusstopahead'),
    # --- rail crossing (Phase 4)
    ('signrailroadcrossbuck', ('Railroad Crossing Sign (Crossbuck)', 'Señal de Cruce Ferroviario (Cruz de San Andrés)',
                               'Bahnübergang Andreaskreuz Schild', 'Järnvägskorsning Kryssmärke-Vägmärke'),
     'silhouette', SHS('silhouette', 'Regulatory', 172), 'signphotoenforced'),
    ('signrailroadtracks2', ('2 Tracks Sign (Plaque)', 'Señal de 2 Vías (Placa)',
                             '2 Gleise Schild (Zusatzschild)', '2 Spår-Vägmärke (Tilläggsskylt)'),
     'plaque', T('plaque', ['2 TRACKS'], WHITE, BLACK), 'signrailroadcrossbuck'),
    ('signdonotstopontracks', ('Do Not Stop On Tracks Sign', 'Señal de No Detenerse Sobre las Vías',
                               'Nicht auf den Gleisen Anhalten Schild', 'Stanna Inte på Spåret-Vägmärke'),
     'portrait', SHS('portrait', 'Regulatory', 113), 'signdonotpass'),
    ('signrailroadadvance', ('Railroad Crossing Advance Warning Sign', 'Señal de Advertencia Anticipada de Cruce Ferroviario',
                             'Bahnübergang Vorwarnung Schild', 'Järnvägskorsning Förvarning-Vägmärke'),
     'circle', SHS('circle', 'Warning', 75), 'signradioradiation'),
    # --- work zone (Phase 3): the lane-closure family, all legends
    ('signleftlaneclosedahead', ('Left Lane Closed Ahead Sign', 'Señal de Carril Izquierdo Cerrado Adelante',
                                 'Linke Spur Gesperrt Voraus Schild', 'Vänster Körfält Avstängt Framför-Vägmärke'),
     'diamond', T('diamond', ['LEFT LANE', 'CLOSED', 'AHEAD'], rs.ORANGE), 'landworkaheadsign'),
    ('signrightlaneclosedahead', ('Right Lane Closed Ahead Sign', 'Señal de Carril Derecho Cerrado Adelante',
                                  'Rechte Spur Gesperrt Voraus Schild', 'Höger Körfält Avstängt Framför-Vägmärke'),
     'diamond', T('diamond', ['RIGHT LANE', 'CLOSED', 'AHEAD'], rs.ORANGE), 'rgrchickensign'),
    ('signonelaneroadahead', ('One Lane Road Ahead Sign', 'Señal de Carretera de Un Carril Adelante',
                              'Einspurige Straße Voraus Schild', 'Enfilig Väg Framför-Vägmärke'),
     'diamond', T('diamond', ['ONE LANE', 'ROAD', 'AHEAD'], rs.ORANGE), 'noguardrailssignrr'),
    ('signfreshoilandchips', ('Fresh Oil and Chips Sign', 'Señal de Aceite y Gravilla Recién Aplicados',
                              'Frischer Rollsplitt Schild', 'Nylagd Oljegrus-Vägmärke'),
     'diamond', DIAMOND(['FRESH', 'OIL AND', 'CHIPS'], 'orange'), 'signonelaneroadahead'),
    ('signfreshchipsandsalsa', ('Fresh Chips and Salsa Sign', 'Señal de Totopos y Salsa Frescos',
                                'Frische Chips und Salsa Schild', 'Färska Chips och Salsa-Vägmärke'),
     'diamond', DIAMOND(['FRESH', 'CHIPS AND', 'SALSA'], 'orange'), 'signfreshoilandchips'),
    ('buslanesignnohours', ('Bus Lane Buses Only & Right Turns Sign', 'Señal de Carril Bus Solo Autobuses y Giros a la Derecha',
                            'Busspur Nur Busse und Rechtsabbieger Schild', 'Busfil Endast Buss och Högersväng-Vägmärke'),
     'banner', COMPOSED('banner', 'BUS_LANE', hours=False), 'buslanesign'),
    ('signla2hourparking', ('2 Hour Parking 9AM-8PM Sign', 'Señal de Estacionamiento 2 Horas 9AM-8PM',
                            '2 Stunden Parken 9-20 Uhr Schild', '2 Timmars Parkering 9-20-Vägmärke'),
     'square', COMPOSED('square', 'LA_TWO_HOUR'), 'ladotnostopping'),
    ('signutilityworkahead', ('Utility Work Ahead Sign', 'Señal de Trabajos de Servicios Adelante',
                              'Versorgungsarbeiten Voraus Schild', 'Ledningsarbete Framför-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 158), 'signunmarkedpavement'),
    ('signshoulderwork', ('Shoulder Work Sign', 'Señal de Trabajos en el Arcén',
                          'Arbeiten am Seitenstreifen Schild', 'Vägrensarbete-Vägmärke'),
     'diamond', SHS('diamond', 'Warning', 154), 'signsignalworkahead'),
    ('signbridgeout', ('Bridge Out Sign', 'Señal de Puente Fuera de Servicio',
                       'Brücke Gesperrt Schild', 'Bro Avstängd-Vägmärke'),
     'wide', T('wide', ['BRIDGE', 'OUT'], WHITE, BLACK), 'signblastingzone'),
    ('signstatelawstopforpeds', ('State Law Stop For Pedestrians In Crosswalk Sign',
                                 'Señal de Ley Estatal Deténgase por Peatones en el Cruce',
                                 'Landesgesetz Für Fußgänger im Zebrastreifen Anhalten Schild',
                                 'Delstatslag Stanna för Fotgängare på Övergångsstället-Vägmärke'),
     'paddle', SHSI('paddle', 'r01_06c'), 'signslowschool'),
    ('signpostsidewalkclosedright', ('Sidewalk Closed Sign (Right)', 'Señal de Acera Cerrada (Derecha)',
                                     'Gehweg Gesperrt Schild (Rechts)', 'Trottoar Stängd-Vägmärke (Höger)'),
     'plaque', SHS('plaque', 'Regulatory', 127, mirror_symbols=True), 'signpostsidewalkclosed'),
    ('signpost55min40', ('Speed Limit 55 Minimum 40 Sign', 'Señal de Límite de Velocidad 55 Mínimo 40',
                         'Tempolimit 55 Mindesttempo 40 Schild', 'Hastighetsbegränsning 55 Minimum 40-Vägmärke'),
     'ultratall', SHS('ultratall', 'Regulatory', 19, replace=[('55', '55'), ('30', '40')]), 'signpost50min30'),
    ('signpost65min45', ('Speed Limit 65 Minimum 45 Sign', 'Señal de Límite de Velocidad 65 Mínimo 45',
                         'Tempolimit 65 Mindesttempo 45 Schild', 'Hastighetsbegränsning 65 Minimum 45-Vägmärke'),
     'ultratall', SHS('ultratall', 'Regulatory', 19, replace=[('55', '65'), ('30', '45')]), 'signpost55min40'),
    ('signhandicapaccessibleicon', ('Accessibility Sign (Accessible Icon)',
                                    'Señal de Accesibilidad (Icono Accesible)',
                                    'Barrierefreiheit Schild (Accessible Icon)',
                                    'Tillgänglighet-Vägmärke (Accessible Icon)'),
     'square', accessible_icon_variant('square', 'Guide', 64), 'signhandicap'),
    ('signhandicapreservedparkingaccessibleicon', ('Reserved Parking Sign (Accessible Icon)',
                                                   'Señal de Estacionamiento Reservado (Icono Accesible)',
                                                   'Reservierter Parkplatz Schild (Accessible Icon)',
                                                   'Reserverad Parkering-Vägmärke (Accessible Icon)'),
     'portrait', accessible_icon_variant('portrait', 'Regulatory', 93, pick=3,
                                         palette={(74, 87, 120): shs.MOD_COLOURS['blue']}),
     'signhandicapreservedparking'),
    # R7-8P VAN ACCESSIBLE, the 18 x 9 plaque posted under an R7-8 at a van space: green
    # legend and border on white like the R7-8 above it. The plaque came with the 2009 MUTCD,
    # after the 2004 book, and FHWA has published no interim drawing of it, so it is set.
    ('signvanaccessibleplaque', ('Van Accessible Sign (Plaque)',
                                 'Señal de Accesible para Camionetas (Placa)',
                                 'Rollstuhlgerechter Van Schild (Zusatzschild)',
                                 'Tillgänglig för Minibuss-Vägmärke (Tilläggsskylt)'),
     'plaque', T('plaque', ['VAN', 'ACCESSIBLE'], WHITE, GREEN),
     'signhandicapreservedparkingaccessibleicon'),
    # --- custom (photographed, no SHS drawing)
    ('signconstructionaheadliability', ('Construction Ahead Road Use Restricted Sign',
                                        'Señal de Construcción Adelante Uso de Carretera Restringido',
                                        'Baustelle Voraus Straßennutzung Eingeschränkt Schild',
                                        'Vägarbete Framför Begränsad Väganvändning-Vägmärke'),
     'landscape', ct_construction_ahead, 'signbridgeout'),
    # --- route marker directional arrow auxiliaries (M6): the white plaques a route marker
    # is posted over. The mod already had the M5 advance-turn arrows and the yellow warning
    # arrows; these are the 21 x 15 black-on-white ones, straight off the book's
    # DIRECTIONAL ARROW AUXILIARY pages. The book draws only the right-hand M6-1 and M6-2,
    # and the MUTCD reverses them for the other way, which is what mirror= does here.
    ('signroutearrowright', ('Route Directional Arrow Sign (Right)',
                             'Señal de Flecha Direccional de Ruta (Derecha)',
                             'Routenrichtungspfeil-Schild (Rechts)',
                             'Vägnummerpil-Vägmärke (Höger)'),
     'wide', SHS('wide', 'Guide', 20, 4), 'signjct'),
    ('signroutearrowleft', ('Route Directional Arrow Sign (Left)',
                            'Señal de Flecha Direccional de Ruta (Izquierda)',
                            'Routenrichtungspfeil-Schild (Links)',
                            'Vägnummerpil-Vägmärke (Vänster)'),
     'wide', SHS('wide', 'Guide', 20, 4, mirror=True), 'signroutearrowright'),
    ('signroutearrowdiagonalright', ('Route Directional Arrow Sign (Diagonal Right)',
                                     'Señal de Flecha Direccional de Ruta (Diagonal Derecha)',
                                     'Routenrichtungspfeil-Schild (Diagonal Rechts)',
                                     'Vägnummerpil-Vägmärke (Diagonal Höger)'),
     'wide', SHS('wide', 'Guide', 21, 0), 'signroutearrowleft'),
    ('signroutearrowdiagonalleft', ('Route Directional Arrow Sign (Diagonal Left)',
                                    'Señal de Flecha Direccional de Ruta (Diagonal Izquierda)',
                                    'Routenrichtungspfeil-Schild (Diagonal Links)',
                                    'Vägnummerpil-Vägmärke (Diagonal Vänster)'),
     'wide', SHS('wide', 'Guide', 21, 0, mirror=True), 'signroutearrowdiagonalright'),
    ('signroutearrowahead', ('Route Directional Arrow Sign (Straight Ahead)',
                             'Señal de Flecha Direccional de Ruta (Recto)',
                             'Routenrichtungspfeil-Schild (Geradeaus)',
                             'Vägnummerpil-Vägmärke (Rakt Fram)'),
     'wide', SHS('wide', 'Guide', 21, 2), 'signroutearrowdiagonalleft'),
    ('signroutearrowleftright', ('Route Directional Arrow Sign (Left/Right)',
                                 'Señal de Flecha Direccional de Ruta (Izquierda/Derecha)',
                                 'Routenrichtungspfeil-Schild (Links/Rechts)',
                                 'Vägnummerpil-Vägmärke (Vänster/Höger)'),
     'wide', SHS('wide', 'Guide', 21, 4), 'signroutearrowahead'),
# --- the rest of the M-series route marker auxiliaries, from the book's own pages.
# M5 is the advance turn arrow (one arrow that runs up and bends off), which is NOT the
# two-headed lane-use arrow the mod already had; M6 is the directional arrow a marker is
# posted over; M7 is the same family in green for a bicycle route. The book draws the
# right-hand member of a pair only and the MUTCD reverses it, which is what mirror= does.
# The green BEGIN / END / TO are set rather than lifted: the book's are 24 x 6, four times
# as wide as they are tall, and no plate in the mod is that shape -- squeezing the drawing
# onto the 2:1 plaque stretched the legend. M2-2 is deliberately absent: it is a 60 x 48
# composed panel carrying real route shields, which is what the dynamic guide sign builds.
    ('signrouteadvanceturnleft', ('Route Advance Turn Arrow Sign (Left)',
     'Señal de Flecha de Giro Anticipado de Ruta (Izquierda)',
     'Routen-Vorankündigungspfeil-Schild (Links)',
     'Vägnummer Förvarningspil-Vägmärke (Vänster)'),
     'wide', SHS('wide', 'Guide', 20, 0), 'signroutearrowleftright'),
    ('signrouteadvanceturnright', ('Route Advance Turn Arrow Sign (Right)',
     'Señal de Flecha de Giro Anticipado de Ruta (Derecha)',
     'Routen-Vorankündigungspfeil-Schild (Rechts)',
     'Vägnummer Förvarningspil-Vägmärke (Höger)'),
     'wide', SHS('wide', 'Guide', 20, 0, mirror=True), 'signrouteadvanceturnleft'),
    ('signrouteadvanceturndiagonalleft', ('Route Advance Turn Arrow Sign (Diagonal Left)',
     'Señal de Flecha de Giro Anticipado de Ruta (Diagonal Izquierda)',
     'Routen-Vorankündigungspfeil-Schild (Diagonal Links)',
     'Vägnummer Förvarningspil-Vägmärke (Diagonal Vänster)'),
     'wide', SHS('wide', 'Guide', 20, 2), 'signrouteadvanceturnright'),
    ('signrouteadvanceturndiagonalright', ('Route Advance Turn Arrow Sign (Diagonal Right)',
     'Señal de Flecha de Giro Anticipado de Ruta (Diagonal Derecha)',
     'Routen-Vorankündigungspfeil-Schild (Diagonal Rechts)',
     'Vägnummer Förvarningspil-Vägmärke (Diagonal Höger)'),
     'wide', SHS('wide', 'Guide', 20, 2, mirror=True), 'signrouteadvanceturndiagonalleft'),
    ('signroutearrowdiagonaltwoway', ('Route Directional Arrow Sign (Diagonal Two-Way)',
     'Señal de Flecha Direccional de Ruta (Diagonal de Doble Sentido)',
     'Routenrichtungspfeil-Schild (Diagonal Zweiseitig)',
     'Vägnummerpil-Vägmärke (Diagonal Dubbelriktad)'),
     'wide', SHS('wide', 'Guide', 22, 0), 'signrouteadvanceturndiagonalright'),
    ('signroutearrowaheadorright', ('Route Directional Arrow Sign (Ahead or Right)',
     'Señal de Flecha Direccional de Ruta (Recto o Derecha)',
     'Routenrichtungspfeil-Schild (Geradeaus oder Rechts)',
     'Vägnummerpil-Vägmärke (Rakt Fram eller Höger)'),
     'wide', SHS('wide', 'Guide', 22, 2), 'signroutearrowdiagonaltwoway'),
    ('signroutearrowaheadorleft', ('Route Directional Arrow Sign (Ahead or Left)',
     'Señal de Flecha Direccional de Ruta (Recto o Izquierda)',
     'Routenrichtungspfeil-Schild (Geradeaus oder Links)',
     'Vägnummerpil-Vägmärke (Rakt Fram eller Vänster)'),
     'wide', SHS('wide', 'Guide', 22, 2, mirror=True), 'signroutearrowaheadorright'),
    ('signroutearrowaheadordiagonalright', ('Route Directional Arrow Sign (Ahead or Diagonal Right)',
     'Señal de Flecha Direccional de Ruta (Recto o Diagonal Derecha)',
     'Routenrichtungspfeil-Schild (Geradeaus oder Diagonal Rechts)',
     'Vägnummerpil-Vägmärke (Rakt Fram eller Diagonal Höger)'),
     'wide', SHS('wide', 'Guide', 22, 4), 'signroutearrowaheadorleft'),
    ('signroutearrowaheadordiagonalleft', ('Route Directional Arrow Sign (Ahead or Diagonal Left)',
     'Señal de Flecha Direccional de Ruta (Recto o Diagonal Izquierda)',
     'Routenrichtungspfeil-Schild (Geradeaus oder Diagonal Links)',
     'Vägnummerpil-Vägmärke (Rakt Fram eller Diagonal Vänster)'),
     'wide', SHS('wide', 'Guide', 22, 4, mirror=True), 'signroutearrowaheadordiagonalright'),
    ('signroutearrowaheadandright', ('Route Directional Arrow Sign (Ahead and Right)',
     'Señal de Flecha Direccional de Ruta (Recto y Derecha)',
     'Routenrichtungspfeil-Schild (Geradeaus und Rechts)',
     'Vägnummerpil-Vägmärke (Rakt Fram och Höger)'),
     'square', SHS('square', 'Guide', 23, 0), 'signroutearrowaheadordiagonalleft'),
    ('signroutearrowaheadandleft', ('Route Directional Arrow Sign (Ahead and Left)',
     'Señal de Flecha Direccional de Ruta (Recto e Izquierda)',
     'Routenrichtungspfeil-Schild (Geradeaus und Links)',
     'Vägnummerpil-Vägmärke (Rakt Fram och Vänster)'),
     'square', SHS('square', 'Guide', 23, 0, mirror=True), 'signroutearrowaheadandright'),
    ('signroutearrowsplitleftright', ('Route Directional Arrow Sign (Left and Right)',
     'Señal de Flecha Direccional de Ruta (Izquierda y Derecha)',
     'Routenrichtungspfeil-Schild (Links und Rechts)',
     'Vägnummerpil-Vägmärke (Vänster och Höger)'),
     'wide', SHS('wide', 'Guide', 23, 1), 'signroutearrowaheadandleft'),
    ('signjctinterstate', ('JCT Sign (Interstate)',
     'Señal JCT (Interestatal)',
     'JCT-Schild (Interstate)',
     'JCT-Vägmärke (Interstate)'),
     'wide', SHS('wide', 'Guide', 12, 1), 'signroutearrowsplitleftright'),
    ('signtempplaque', ('Temp Sign (Plaque)',
     'Señal Temporal Abreviada (Placa)',
     'Temporär-Schild (Zusatzschild)',
     'Tillfälligt-Vägmärke (Tillfällig)'),
     'plaque', SHS('plaque', 'Guide', 17, 0), 'signjctinterstate'),
    ('signtointerstate', ('To Sign (Interstate)',
     'Señal «Hacia» (Interestatal)',
     'Nach Schild (Interstate)',
     'Till-Vägmärke (Interstate)'),
     'plaque', SHS('plaque', 'Guide', 16, 3), 'signtempplaque'),
    ('signbeginbikeroute', ('Begin Sign (Bike Route)',
     'Señal de Inicio (Ruta Ciclista)',
     'Beginn-Schild (Radroute)',
     'Börjar-Vägmärke (Cykelled)'),
     'plaque', T('plaque', ['BEGIN'], GREEN, WHITE), 'signtointerstate'),
    ('signendbikeroute', ('End Sign (Bike Route)',
     'Señal de Fin (Ruta Ciclista)',
     'Ende-Schild (Radroute)',
     'Slut-Vägmärke (Cykelled)'),
     'plaque', T('plaque', ['END'], GREEN, WHITE), 'signbeginbikeroute'),
    ('signtobikeroute', ('To Sign (Bike Route)',
     'Señal «Hacia» (Ruta Ciclista)',
     'Nach Schild (Radroute)',
     'Till-Vägmärke (Cykelled)'),
     'plaque', T('plaque', ['TO'], GREEN, WHITE), 'signendbikeroute'),
    ('signbikerouteright', ('Bike Route Directional Arrow Sign (Right)',
     'Señal de Flecha Direccional de Ruta Ciclista (Derecha)',
     'Radroutenrichtungspfeil-Schild (Rechts)',
     'Cykelledspil-Vägmärke (Höger)'),
     'landscape', SHS('landscape', 'Guide', 24, 0), 'signtobikeroute'),
    ('signbikerouteahead', ('Bike Route Directional Arrow Sign (Ahead)',
     'Señal de Flecha Direccional de Ruta Ciclista (Recto)',
     'Radroutenrichtungspfeil-Schild (Geradeaus)',
     'Cykelledspil-Vägmärke (Rakt Fram)'),
     'landscape', SHS('landscape', 'Guide', 24, 1), 'signbikerouteright'),
    ('signbikeroutediagonaltwoway', ('Bike Route Directional Arrow Sign (Diagonal Two-Way)',
     'Señal de Flecha Direccional de Ruta Ciclista (Diagonal de Doble Sentido)',
     'Radroutenrichtungspfeil-Schild (Diagonal Zweiseitig)',
     'Cykelledspil-Vägmärke (Diagonal Dubbelriktad)'),
     'landscape', SHS('landscape', 'Guide', 24, 2), 'signbikerouteahead'),
    ('signbikeroutediagonalright', ('Bike Route Directional Arrow Sign (Diagonal Right)',
     'Señal de Flecha Direccional de Ruta Ciclista (Diagonal Derecha)',
     'Radroutenrichtungspfeil-Schild (Diagonal Rechts)',
     'Cykelledspil-Vägmärke (Diagonal Höger)'),
     'landscape', SHS('landscape', 'Guide', 24, 3), 'signbikeroutediagonaltwoway'),
    ('signbikerouteleftright', ('Bike Route Directional Arrow Sign (Left and Right)',
     'Señal de Flecha Direccional de Ruta Ciclista (Izquierda y Derecha)',
     'Radroutenrichtungspfeil-Schild (Links und Rechts)',
     'Cykelledspil-Vägmärke (Vänster och Höger)'),
     'landscape', SHS('landscape', 'Guide', 25, 0), 'signbikeroutediagonalright'),
    ('signbikerouteaheadorright', ('Bike Route Directional Arrow Sign (Ahead or Right)',
     'Señal de Flecha Direccional de Ruta Ciclista (Recto o Derecha)',
     'Radroutenrichtungspfeil-Schild (Geradeaus oder Rechts)',
     'Cykelledspil-Vägmärke (Rakt Fram eller Höger)'),
     'landscape', SHS('landscape', 'Guide', 25, 1), 'signbikerouteleftright'),
    ('signbikerouteaheadordiagonalright', ('Bike Route Directional Arrow Sign (Ahead or Diagonal Right)',
     'Señal de Flecha Direccional de Ruta Ciclista (Recto o Diagonal Derecha)',
     'Radroutenrichtungspfeil-Schild (Geradeaus oder Diagonal Rechts)',
     'Cykelledspil-Vägmärke (Rakt Fram eller Diagonal Höger)'),
     'landscape', SHS('landscape', 'Guide', 25, 2), 'signbikerouteaheadorright'),
    # The D11-1 itself: the green panel with the bicycle over BIKE ROUTE, which a route is
    # signed with where a marker is not used. The mod had BIKE LANE and the warning diamond
    # but never this one.
    ('signbikeroute', ('Bike Route Sign',
     'Señal de Ruta Ciclista',
     'Radroute-Schild',
     'Cykelled-Vägmärke'),
     'landscape', SHS('landscape', 'Guide', 85, 0), 'signtobikeroute'),
    # The bike signal sign on a square plate, for a bike head where the tall R9-5 panel does
    # not fit: the book's bike at its own proportions over SIGNAL (#268)
    ('signbikesignalsquare', ('Bike Signal Sign (Square)',
     'Señal de Semáforo para Bicicletas (Cuadrada)',
     'Fahrrad-Signal-Schild (Quadratisch)',
     'Cykelsignal-Vägmärke (Kvadratisk)'),
     'square', BIKE_OVER('square', ['SIGNAL']), 'signbikesignaldoublesided'),
    # --- recreation: no golf symbol in the book, so the golfer is artwork on the RS panel
    ('signgolf', ('Golf Sign', 'Señal de Golf', 'Golf-Schild', 'Golf-Vägmärke'),
     'square', ART_SYM('golfer.png', 'brown'), 'signpicnic'),
    # --- electric vehicle charging (#315): the D9-11b symbol and its D9-11bP plaque with the
    # motorist services, the wayfinding arrows after them, EV CHARGING ONLY with the parking
    # restrictions
    ('signevcharging', ('Electric Vehicle Charging Sign', 'Señal de Carga de Vehículos Eléctricos',
                        'Ladestation für Elektrofahrzeuge Schild', 'Laddning av Elfordon-Vägmärke'),
     'square', EV_SYMBOL('square'), 'signdiesel'),
    ('signevchargingplaque', ('Electric Vehicle Charging Sign (Plaque)',
                              'Señal de Carga de Vehículos Eléctricos (Placa)',
                              'Ladestation für Elektrofahrzeuge Schild (Zusatzschild)',
                              'Laddning av Elfordon-Vägmärke (Tilläggsskylt)'),
     'wide', SHSI('wide', 'd09_11bp', '24x18'), 'signevcharging'),
    ('signevchargingarrowleft', ('EV Charging Arrow Sign (Left)',
                                 'Señal de Flecha de Carga de Vehículos Eléctricos (Izquierda)',
                                 'Ladestation Pfeil Schild (Links)',
                                 'Laddstation Pil-Vägmärke (Vänster)'),
     'wide', EV_ARROW('wide', True), 'signevchargingplaque'),
    ('signevchargingarrowright', ('EV Charging Arrow Sign (Right)',
                                  'Señal de Flecha de Carga de Vehículos Eléctricos (Derecha)',
                                  'Ladestation Pfeil Schild (Rechts)',
                                  'Laddstation Pil-Vägmärke (Höger)'),
     'wide', EV_ARROW('wide', False), 'signevchargingarrowleft'),
    ('signevchargingonly', ('EV Charging Only Sign', 'Señal de Solo Carga de Vehículos Eléctricos',
                            'Nur Laden von Elektrofahrzeugen Schild',
                            'Endast Laddning av Elfordon-Vägmärke'),
     'portrait', EV_ONLY('portrait', ['EV CHARGING', 'ONLY']), 'signemergencyparkingonly'),
]

# The 11th Edition signs, drawn from the 2024 book by designation (mutcd11_signs.py holds the
# list); each is placed by its English name in its tab section
import mutcd11_signs  # noqa: E402
for _reg, _code, _shape, _section, _names, _opt in mutcd11_signs.ROWS:
    _opt = dict(_opt)
    CATALOGUE.append((_reg, _names, _shape, S24(_shape, _code, mirror=_opt.pop('mirror', False), **_opt),
                      '@' + _section))
# I1-1 is not among the 2024 releases; the 2004 book draws it
CATALOGUE.append(('signsignalssetfor25', ('Signals Set for 25 MPH Sign',
                                          'Señal de Semáforos Sincronizados a 25 MPH',
                                          'Ampeln auf 25 MPH Abgestimmt Schild',
                                          'Signaler Inställda för 25 MPH-Vägmärke'),
                  'tallr7', SHS('tallr7', 'Guide', 94), '@guide'))
for _mph, _after in ((10, 'signaddright'), (15, 'signadvisoryspeed10'), (20, 'signadvisoryspeed15'),
                     (25, 'signadvisoryspeed20'), (30, 'signadvisoryspeed25'), (35, 'signadvisoryspeed30'),
                     (40, 'signadvisoryspeed35'), (45, 'signadvisoryspeed40')):
    CATALOGUE.append(('signadvisoryspeed%d' % _mph,
                      ('Advisory Speed %d MPH Sign (Plaque)' % _mph,
                       'Señal de Velocidad Recomendada %d MPH (Placa)' % _mph,
                       'Richtgeschwindigkeit %d MPH Schild (Zusatzschild)' % _mph,
                       'Rekommenderad Hastighet %d MPH-Vägmärke (Tilläggsskylt)' % _mph),
                      'square', T('square', ['%d' % _mph, 'MPH']), _after))


# ----------------------------------------------------------------------------- wiring

def write_blockstate(registry, shape, has_back):
    sibling = SHAPES[shape][0]
    src = os.path.join(BS_DIR, sibling + '.json')
    with open(src, 'rb') as fh:
        raw = fh.read()
    text = raw.decode('utf-8')
    d = json.loads(text)
    old_tex = d['defaults']['textures']['1']
    new_tex = 'csm:blocks/trafficsigns/' + registry
    assert old_tex in text, (sibling, old_tex)
    out = text.replace('"%s"' % old_tex, '"%s"' % new_tex)
    if shape in NEW_PLATES:
        plate = NEW_PLATES[shape][2]
        swapped = 0
        for old, new in _PLATE_MODELS.items():
            needle = '"csm:trafficsigns/%s"' % old
            if needle in out:
                out = out.replace(needle, '"csm:trafficsigns/%s"' % (new % plate))
                swapped += 1
        assert swapped == 3, (registry, shape, swapped)
    if has_back:
        # the yield model reads the back from slot "2"; give this sign its own
        eol = '\r\n' if '\r\n' in text else '\n'
        out = out.replace('"1": "%s"' % new_tex,
                          '"1": "%s",%s      "2": "%s_back"' % (new_tex, eol, new_tex), 1)
        assert '_back' in out, registry
    dst = os.path.join(BS_DIR, registry + '.json')
    with open(dst, 'wb') as fh:
        fh.write(out.encode('utf-8'))
    return dst


def insert_after(path, needle_line_pred, new_line, exists_pred):
    """Insert ``new_line`` after the first line matching the predicate, keeping the file's
    line endings; no-op if a line already satisfies exists_pred."""
    with open(path, 'rb') as fh:
        raw = fh.read()
    eol = b'\r\n' if b'\r\n' in raw else b'\n'
    lines = raw.decode('utf-8').split(eol.decode())
    if any(exists_pred(l) for l in lines):
        return False
    idx = next(i for i, l in enumerate(lines) if needle_line_pred(l))
    lines.insert(idx + 1, new_line)
    with open(path, 'wb') as fh:
        fh.write(eol.decode().join(lines).encode('utf-8'))
    return True


# A sibling written '@<section>' places the sign by its English name among that section of
# the tab, each of which runs in display-name order; the marker is the section's comment
SECTIONS = {
    'regulatory': '// --- Regulatory signs',
    'warning': '// --- Warning signs',
    'pedbike': '// --- Pedestrian and bicycle signs',
    'school': '// --- School zone signs',
    'ttc': '// --- Temporary traffic control',
    'guide': '// --- Guide and route signs',
    'services': '// --- Motorist services',
}


def _en_names():
    names = {}
    with open(os.path.join(LANG_DIR, 'en_us.lang'), encoding='utf-8') as fh:
        for line in fh:
            if line.startswith('tile.') and '.name=' in line:
                key, _, val = line.rstrip('\r\n').partition('=')
                names[key[5:-5]] = val
    for registry, display, _s, _d, _a in CATALOGUE:
        names.setdefault(registry, display[0])
    return names


def resolve_after(after, registry):
    """The tab line a sign goes after: ``after`` itself, or for '@<section>' the last sign of
    that section whose English name sorts before this one's (the section's first sign when
    none does, so it goes after the section's marker comment instead -- returned as None)."""
    if not after.startswith('@'):
        return after
    import re
    names = _en_names()
    me = names[registry].lower()
    with open(TAB, encoding='utf-8') as fh:
        lines = fh.read().splitlines()
    start = next(i for i, l in enumerate(lines) if SECTIONS[after[1:]] in l)
    end = next((i for i in range(start + 1, len(lines)) if '// ---' in lines[i]), len(lines))
    best = None
    for l in lines[start:end]:
        m = re.search(r'new Block(?:TrafficSign|InStreetSign)\("([a-z0-9_]+)"\)', l)
        if m and m.group(1) != registry and m.group(1) in names \
                and names[m.group(1)].lower() <= me:
            best = m.group(1)
    if best is None:
        # before the section's first sign: straight after the section's marker comment
        return '//' + after[1:]
    return best


def _block_class(registry):
    """The block class a sign registers with: the in-street paddle settles onto the road below
    it (BlockInStreetSign, TRAFFIC_SIGNS.md "The In-Street Pedestrian Sign"); every other sign
    is a BlockTrafficSign."""
    shape = next(c[2] for c in CATALOGUE if c[0] == registry)
    return 'BlockInStreetSign' if shape == 'paddle' else 'BlockTrafficSign'


def _section_first(section):
    """The first sign registered in a tab section (a lang line to put a new one beside)."""
    import re
    with open(TAB, encoding='utf-8') as fh:
        lines = fh.read().splitlines()
    start = next(i for i, l in enumerate(lines) if SECTIONS[section] in l)
    for l in lines[start:]:
        m = re.search(r'new Block(?:TrafficSign|InStreetSign)\("([a-z0-9_]+)"\)', l)
        if m:
            return m.group(1)


def main():
    apply = '--apply' in sys.argv
    check = '--check' in sys.argv
    drift = []
    lang_lines, tab_lines = [], []
    only = None
    if '--only' in sys.argv:   # a comma-separated list of registries: just those signs
        only = set(sys.argv[sys.argv.index('--only') + 1].split(','))
    todo = [c for c in CATALOGUE if only is None or c[0] in only]
    if not check:
        # sts.fit finds the plate through the blockstates that paint the texture, and measures
        # them all once: every new sign's blockstate has to exist before the first face is
        # fitted, or the new faces are stored at the drawn size
        for registry, names, shape, draw, after in todo:
            write_blockstate(registry, shape, shape == 'silhouette')
        sts._SPANS = None
    for registry, names, shape, draw, after in todo:
        png = os.path.join(TEX_DIR, registry + '.png')
        face = sts.fit(draw(), png)   # at its plate's size, before it is compared or saved
        if check:
            if not os.path.exists(png):
                drift.append(png)
            else:
                cur = Image.open(png).convert('RGBA')
                if cur.size != face.size or cur.tobytes() != face.tobytes():
                    drift.append(png)
            if shape == 'silhouette':
                back_png = os.path.join(TEX_DIR, registry + '_back.png')
                back = gray_back(face)
                cur = Image.open(back_png).convert('RGBA') if os.path.exists(back_png) else None
                if cur is None or cur.size != back.size or cur.tobytes() != back.tobytes():
                    drift.append(back_png)
            continue
        face.save(png)
        has_back = shape == 'silhouette'
        if has_back:
            gray_back(face).save(os.path.join(TEX_DIR, registry + '_back.png'))
        for code, name in zip(LANGS, names):
            lang_lines.append((code, registry, name))
        tab_lines.append((registry, after))
        print('wrote %s (%s%s)' % (registry, shape, ', +back' if has_back else ''))

    if check:
        if drift:
            print('DRIFT: %d texture(s) differ from the generator:' % len(drift))
            for p in drift:
                print('  ' + p)
            sys.exit(1)
        print('all %d gap-sign textures match the generator' % len(CATALOGUE))
        return

    if not apply:
        print('\n# lang (en_us):')
        for code, registry, name in lang_lines:
            if code == 'en_us':
                print('tile.%s.name=%s' % (registry, name))
        print('\n# tab:')
        for registry, after in tab_lines:
            print('    initTabBlock(new %s("%s"));  // after %s' % (_block_class(registry), registry, after))
        print('\n(--apply inserts these into the lang files and the tab)')
        return

    # Tab lines: in catalogue order, so a sign that names an earlier catalogue entry as its
    # sibling finds it already inserted.
    resolved = {}
    for registry, after in tab_lines:
        after = resolved[registry] = resolve_after(after, registry)
        needle = '("%s"));' % after
        if after.startswith('//'):
            needle = SECTIONS[after[2:]]
            # the section's marker comment may run over two lines: insert after the last
            with open(TAB, encoding='utf-8') as fh:
                tl = fh.read().splitlines()
            i = next(k for k, l in enumerate(tl) if needle in l)
            while tl[i + 1].strip().startswith('//'):
                i += 1
            needle = tl[i].strip()
            resolved[registry] = _section_first(after[2:])
        line = '    initTabBlock(new %s("%s"));' % (_block_class(registry), registry)
        added = insert_after(TAB, lambda l: needle in l, line,
                             lambda l: '("%s")' % registry in l)   # any Block subclass
        print('tab: %s %s' % (registry, 'inserted after ' + after if added else 'already present'))
    for code in LANGS:
        path = os.path.join(LANG_DIR, code + '.lang')
        n = 0
        for lcode, registry, name in lang_lines:
            if lcode != code:
                continue
            # after the sibling's lang line when it has one, else at the end of the sign block
            after = resolved[registry]
            key = 'tile.%s.name=' % registry
            n += insert_after(path, lambda l, a=after: l.startswith('tile.%s.name=' % a),
                              key + name, lambda l, k=key: l.startswith(k))
        print('lang %s: %d added' % (code, n))


if __name__ == '__main__':
    main()
