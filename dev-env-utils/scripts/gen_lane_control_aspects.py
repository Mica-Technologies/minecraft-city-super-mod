"""Generate the lane control signal's preferential-lane aspects and its face atlas.

The lane control signal's older faces (arrows and X's) are hand-drawn tiles. The three
preferential-lane faces are drawn here, each over the dark `off.png` tile the way the lit
hand-drawn ones are, in the white a real lane-use signal shows a regulatory legend in:

    bus_only.png   BUS / ONLY in two lines
    diamond.png    the preferential-lane (HOV) diamond
    bus.png        a front-view bus symbol

It then writes `lane_control_signal_atlas.png`: every tile in `LaneControlSignalType` ordinal
order, left to right and top to bottom, in a 4 x 4 grid of 256 px tiles (the grid
`LaneControlSignalTextureMap` reads). `LaneControlSignalAtlasTool` in dev-env-utils writes the
same atlas from the same list; keep the two lists and the enum in step.

Run from the repo root:
    python dev-env-utils/scripts/gen_lane_control_aspects.py           write
    python dev-env-utils/scripts/gen_lane_control_aspects.py --check   fail on drift
"""

import io
import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFont

REPO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
DIR = os.path.join(REPO, 'modules', 'roads', 'src', 'main', 'resources', 'assets', 'csm',
                   'textures', 'blocks', 'trafficaccessories', 'lane_control_signal')
FONT = os.path.join(REPO, 'assets', 'fonts', 'MicaOpenHighway-SeriesE.ttf')

TILE = 256
COLS = 4
ROWS = 4
ATLAS = 'lane_control_signal_atlas.png'

# LaneControlSignalType ordinal order. Appended to only: placed signals store the ordinal.
ORDER = [
    'green_arrow', 'off', 'red_x', 'shared_turn', 'turn', 'yellow_left_arrow',
    'yellow_right_arrow', 'yellow_x', 'bus_only', 'diamond', 'bus',
]

WHITE = (255, 255, 255)

# Masks are drawn at SS times the tile and reduced, so edges come out smooth.
SS = 4


def _mask():
    return Image.new('L', (TILE * SS, TILE * SS), 0)


def _s(*values):
    return tuple(int(round(v * SS)) for v in values)


def mask_bus_only():
    mask = _mask()
    draw = ImageDraw.Draw(mask)
    # One size for both lines, set by the wider word, so the two read as one legend.
    size = 10
    while True:
        font = ImageFont.truetype(FONT, (size + 2) * SS)
        if max(draw.textlength(word, font=font) for word in ('BUS', 'ONLY')) > 196 * SS:
            break
        size += 2
    font = ImageFont.truetype(FONT, size * SS)
    for word, centre_y in (('BUS', 82), ('ONLY', 174)):
        draw.text(_s(TILE / 2, centre_y), word, font=font, fill=255, anchor='mm')
    return mask


def mask_diamond():
    mask = _mask()
    draw = ImageDraw.Draw(mask)
    cx, cy, half_w, half_h, stroke = 128, 128, 58, 100, 16
    outer = [(cx, cy - half_h), (cx + half_w, cy), (cx, cy + half_h), (cx - half_w, cy)]
    # Inset by the stroke measured across the side, not along an axis, so all four sides are
    # the same thickness whatever the diamond's proportions.
    side = (half_w ** 2 + half_h ** 2) ** 0.5
    inner_w = half_w - stroke * side / half_h
    inner_h = half_h - stroke * side / half_w
    inner = [(cx, cy - inner_h), (cx + inner_w, cy), (cx, cy + inner_h), (cx - inner_w, cy)]
    draw.polygon([_s(*p) for p in outer], fill=255)
    draw.polygon([_s(*p) for p in inner], fill=0)
    return mask


def mask_bus():
    mask = _mask()
    draw = ImageDraw.Draw(mask)

    def rect(x1, y1, x2, y2, radius, fill):
        draw.rounded_rectangle(_s(x1, y1, x2, y2), radius=radius * SS, fill=fill)

    # Wheels first, so the body covers their tops.
    rect(66, 196, 96, 226, 6, 255)
    rect(160, 196, 190, 226, 6, 255)
    # Body.
    rect(52, 34, 204, 206, 22, 255)
    # Mirrors.
    rect(32, 84, 48, 122, 5, 255)
    rect(208, 84, 224, 122, 5, 255)
    rect(44, 90, 56, 98, 0, 255)
    rect(200, 90, 212, 98, 0, 255)
    # Destination sign, windscreen, headlights, bumper line.
    rect(84, 46, 172, 62, 4, 0)
    rect(66, 72, 190, 142, 8, 0)
    rect(66, 160, 92, 180, 6, 0)
    rect(164, 160, 190, 180, 6, 0)
    rect(108, 164, 148, 176, 3, 0)
    return mask


FACES = {
    'bus_only': mask_bus_only,
    'diamond': mask_diamond,
    'bus': mask_bus,
}


def render_face(name):
    """The lit legend over the dark tile, as the hand-drawn lit tiles are."""
    tile = Image.open(os.path.join(DIR, 'off.png')).convert('RGB')
    mask = FACES[name]().resize((TILE, TILE), Image.LANCZOS)
    tile.paste(WHITE, (0, 0), mask)
    return tile


def render_atlas(tiles):
    atlas = Image.new('RGBA', (COLS * TILE, ROWS * TILE), (0, 0, 0, 0))
    for index, name in enumerate(ORDER):
        atlas.paste(tiles[name].convert('RGBA'), ((index % COLS) * TILE, (index // COLS) * TILE))
    return atlas


def build():
    tiles = {}
    outputs = {}
    for name in ORDER:
        if name in FACES:
            tiles[name] = render_face(name)
            outputs[name + '.png'] = tiles[name]
        else:
            tiles[name] = Image.open(os.path.join(DIR, name + '.png')).convert('RGB')
            if tiles[name].size != (TILE, TILE):
                raise SystemExit('%s.png is %s, not %dx%d' % (name, tiles[name].size, TILE, TILE))
    outputs[ATLAS] = render_atlas(tiles)
    return outputs


def _same(path, image):
    if not os.path.exists(path):
        return False
    with open(path, 'rb') as handle:
        existing = Image.open(io.BytesIO(handle.read()))
    existing.load()
    if existing.size != image.size:
        return False
    mode = 'RGBA' if 'A' in image.mode else 'RGB'
    return ImageChops.difference(existing.convert(mode), image.convert(mode)).getbbox() is None


def main():
    check = '--check' in sys.argv[1:]
    drift = []
    for filename, image in sorted(build().items()):
        path = os.path.join(DIR, filename)
        if _same(path, image):
            continue
        if check:
            drift.append(filename)
        else:
            image.save(path)
            print('wrote', os.path.relpath(path, REPO))
    if drift:
        print('out of date: ' + ', '.join(drift))
        print('run python dev-env-utils/scripts/gen_lane_control_aspects.py')
        return 1
    if check:
        print('lane control aspects up to date')
    return 0


if __name__ == '__main__':
    sys.exit(main())
