#!/usr/bin/env python3
"""
build_slope_tilt_demo.py -- builds the Slope Tilts and Reflectors demo world, over the MCMCP
orchestrator: the road reflectors on every road paint slope (#419), every tilting signal device
at every tilt and facing (#416), and signal heads squared up to streets under the angled mast
arms they were made for.

Create a fresh FLAT creative world named "Slope Tilt Demo" in the dev client (--create does it for
you; Roads is all it needs) and run this with the client's instance id. It sets creative, peaceful,
a fixed midday and clear weather, and lays out (x and z relative to the site origin, which is the
player's position unless --x/--z say otherwise):

  reflectors (z < 0)  a panel for every way a line can lie: each slope along Z and along X,
                      drifting either way (the 1:1 axis bit both ways with it), in rows by axis
                      and drift, columns by slope. In each, three lines on asphalt: a dashed
                      white line with white/red reflectors in the gaps (the first half _pos, the
                      second _neg), a dashed yellow line with yellow/red reflectors on a
                      half-slab road, and a solid yellow double line with yellow/yellow
                      reflectors stacked on it
  tilts      (z 80)   for each device (signal head; head with a backplate; horizontal head with
                      its backplate; head over an add-on, both with backplates; head with the
                      dynamic cover; head on a pole-top mount; pedestrian signal; blank-out
                      sign; lane-control signal; the camera, bell, GRIDSMART, Miovision, radar
                      and Vantage sensors; the preempt detector; a dynamic guide sign on its
                      post) a grid: a column per tilt in the tool's order
                      (45 left to 45 right, thirteen), a row per facing, then a row per mount
                      type facing south (every head mount; rear, left and right for the rest)
  arms       (z 160)  a 1:2, 1:3, 1:4 and 1:8 street with an angled mast arm across it, square to
                      it, and three heads hung under each arm at the matching slope tilt, so they
                      face square down the street; the street's centre line is the paint at that
                      slope
  plates     (z 240)  the street-name push button plates (#417), R10-3f to R10-3i: a row per US
                      button (Campbell yellow and black, Polara iN2, PedSafety), a group per
                      plate, and in each group the four facings, named with a short, a typical
                      and an over-long name (cut to 24 characters), and one left unnamed
  span       (x 300, z 180)  a span wire between two poles with a wire mount and a head under it
                      for each tilt, in the tool's order west to east, each with a backplate,
                      strung by the Span Wire Tool
  stencils   (z 300)  the slanted stencils (#421), laid from assets/docs/
                      road_paint_slant_stencils.json as a world generator would: a row per
                      marking, a column per slope (1:1 to 1:8) and lean (left, right), each on
                      a short lane of thin lines at that slope on asphalt, travelling south;
                      a cell over a line is stacked a layer up

Everything goes through the orchestrator by instance id; the script never opens a game port, and
it refuses any world not named "Slope Tilt Demo".

Usage:
    py -3 build_slope_tilt_demo.py --instance run-f2eb58 [--create] [--x X --z Z]
                                   [--only reflectors,tilts,arms,plates,span,stencils]
"""
import argparse
import json
import math
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

PARTS = ('reflectors', 'tilts', 'arms', 'plates', 'span', 'stencils')
ap = argparse.ArgumentParser(description='Build the Slope Tilts and Reflectors demo world.')
ap.add_argument('--instance', required=True, help="the dev game's id, e.g. run-f2eb58")
ap.add_argument('--create', action='store_true', help='create and load the flat world first')
ap.add_argument('--x', type=int, default=None, help='site origin x (default: player)')
ap.add_argument('--z', type=int, default=None, help='site origin z (default: player)')
ap.add_argument('--only', default=None, help='comma-separated parts: ' + ','.join(PARTS))
ARGS = ap.parse_args()
ONLY = set(PARTS) if not ARGS.only else {p.strip() for p in ARGS.only.split(',')}
for _p in ONLY:
    if _p not in PARTS:
        sys.exit('unknown part %r (parts: %s)' % (_p, ', '.join(PARTS)))

WORLD_NAME = 'Slope Tilt Demo'
O = Orchestrator()
CLIENT, SERVER = ARGS.instance + '.client', ARGS.instance + '.server'
if ARGS.create:
    O.call('client_world_create', instance=CLIENT, name=WORLD_NAME, worldType='flat',
           generateStructures=False, seed='416')
    time.sleep(15)
_info = O.call('server_world_info', instance=SERVER)
if WORLD_NAME not in json.dumps(_info):
    sys.exit('refusing: the world on %s is not "%s"' % (SERVER, WORLD_NAME))
_players = O.call('server_list_players', instance=SERVER)['players']
PLAYER = _players[0] if isinstance(_players[0], str) else _players[0]['name']
_me = O.call('server_player_state', instance=SERVER, player=PLAYER)
X0 = ARGS.x if ARGS.x is not None else int(_me['position']['x'])
Z0 = ARGS.z if ARGS.z is not None else int(_me['position']['z'])

G, Y = 3, 4                    # the flat world's ground block, and where things stand
ARM = Y + 6
S, W, N, E = 0, 1, 2, 3        # horizontal facing index
UP = 1
STEP = {S: (0, 1), W: (-1, 0), N: (0, -1), E: (1, 0)}
CW = {N: E, E: S, S: W, W: N}
FACE_NAME = {S: 'south', W: 'west', N: 'north', E: 'east'}
ROT = {N: 0.0, W: 90.0, S: 180.0, E: 270.0}     # the renderers' rotation about +Y
ASPHALT = ('minecraft:concrete', 15)
SLAB = ('minecraft:stone_slab', 0)              # a half-height road
MT_OVERHEAD = 4

# (token, cells per unit, cell bits, fixed along-x or None): RoadPaintSlope.
SLOPES = [('straight', 1, 0, None), ('1x1', 1, 0, None), ('1x2', 2, 1, None),
          ('1x3', 3, 2, None), ('1x4', 4, 2, None), ('1x8_z', 8, 3, False),
          ('1x8_x', 8, 3, True)]

# TrafficSignalBodyTilt ordinals in the tool's cycle order, with their names.
TILTS = [(0, 'L 45'), (5, 'L 1:2'), (1, 'L 22.5'), (7, 'L 1:3'), (9, 'L 1:4'), (11, 'L 1:8'),
         (2, 'none'), (12, 'R 1:8'), (10, 'R 1:4'), (8, 'R 1:3'), (3, 'R 22.5'), (6, 'R 1:2'),
         (4, 'R 45')]
SLOPE_TILT = {2: (5, 6), 3: (7, 8), 4: (9, 10), 8: (11, 12)}   # run -> (left, right) ordinal

blocks = []
uses = []


def put(x, y, z, block, meta=0, nbt=None):
    b = {'x': X0 + x, 'y': y, 'z': Z0 + z, 'block': block if ':' in block else 'csm:' + block,
         'metadata': meta}
    if nbt:
        b['nbt'] = nbt
    blocks.append(b)


def flush():
    global blocks, uses
    for i in range(0, len(blocks), 800):
        r = O.call('server_set_blocks', instance=SERVER, mode='list', blocks=blocks[i:i + 800],
                   load=True)
        missed = {k: r.get(k) for k in ('unloaded', 'failed', 'notKept') if r.get(k)}
        if missed:
            print('  some blocks were not written:', json.dumps(missed)[:600])
    blocks = []
    if uses:
        O.call('server_teleport_player', instance=SERVER, player=PLAYER, fly=True,
               x=sum(u['x'] for u in uses) / len(uses), y=ARM + 12,
               z=sum(u['z'] for u in uses) / len(uses))
    for i in range(0, len(uses), 900):
        r = O.call('server_use_item_on_blocks', instance=SERVER, player=PLAYER,
                   uses=uses[i:i + 900], load=True)
        if r.get('failed') or r.get('refused'):
            print('  some clicks failed:', json.dumps(r)[:600])
    uses = []


def cmds(*cs):
    for i in range(0, len(cs), 200):
        O.call('server_run_commands', instance=SERVER, commands=list(cs[i:i + 200]), load=False)


def sign(x, z, lines, rot=0, y=Y):
    """A standing sign; rot 0 faces south, 4 west, 8 north, 12 east."""
    parts = ['Text%d:%s' % (i + 1, json.dumps(json.dumps({'text': t})))
             for i, t in enumerate(lines[:4])]
    put(x, y, z, 'minecraft:standing_sign', rot, '{' + ','.join(parts) + '}')


def to_meta(cell, cell_bits, fixed, drift_negative, along_x):
    """RoadPaintShape.toMeta."""
    meta = cell | ((1 << cell_bits) if drift_negative else 0)
    if fixed is None and along_x:
        meta |= 1 << (cell_bits + 1)
    return meta


def line_cells(token, cells, length, along_x, drift_negative):
    """(along, lateral, cell index) of each cell of a line from (0, 0), drifting as told."""
    out = []
    for i in range(length):
        unit, k = divmod(i, cells)
        if token == 'straight':
            lat = 0
        elif token == '1x1':
            lat = i
        else:
            lat = unit
        out.append((i, -lat if drift_negative else lat, k))
    return out


# ------------------------------------------------------------------------------------------
def clear(x0, z0, x1, z1):
    """Grass at ground level and air above it over a box (a /fill would skip unloaded chunks)."""
    for xa in range(x0, x1 + 1, 64):
        for za in range(z0, z1 + 1, 64):
            box = dict(x=X0 + xa, z=Z0 + za, toX=X0 + min(xa + 63, x1), toZ=Z0 + min(za + 63, z1))
            O.call('server_set_blocks', instance=SERVER, mode='fill', block='minecraft:grass',
                   y=G, toY=G, load=True, **box)
            O.call('server_set_blocks', instance=SERVER, mode='fill', block='minecraft:air',
                   y=Y, toY=Y + 6, load=True, **box)


def reflector_variants():
    """Every way a reflector line can lie: each slope along Z and along X (1:8 has a block for
    each), drifting either way, and for 1:1 the axis bit both ways."""
    out = []
    for token, cells, bits, fixed in SLOPES:
        axes = (fixed,) if fixed is not None else (False, True)
        for along_x in axes:
            drifts = (False,) if token == 'straight' else (False, True)
            for drift_negative in drifts:
                out.append((token, cells, bits, fixed, along_x, drift_negative))
    return out


def reflectors():
    """A panel per variant: a dashed white line with white/red reflectors in its gaps (the first
    half _pos, the second _neg), a dashed yellow line with yellow/red ones on a half-slab road,
    and a solid yellow double line with yellow/yellow ones on it. Panels go in rows by
    (along-X, drift) and in columns by slope, north of the site origin."""
    length = 24
    clear(-6, -260, 330, 50)
    rows = {}
    for v in reflector_variants():
        rows.setdefault((v[4], v[5]), []).append(v)
    for r, key in enumerate(sorted(rows)):
        along_x, drift_negative = key
        pz = -40 - 64 * r
        px = 0
        for token, cells, bits, fixed, _, _ in rows[key]:
            line = line_cells(token, cells, length, along_x, drift_negative)
            lo = min(0, line[-1][1])
            hi = max(0, line[-1][1])
            # three lines, 7 apart across the run; the panel's asphalt covers them all
            for a in range(-2, length + 2):
                for lat in range(lo - 3, hi + 18):
                    x, z = (a, lat) if along_x else (lat, a)
                    put(px + x - (lo if not along_x else 0), G,
                        pz + z - (lo if along_x else 0), *ASPHALT)
            flush()
            for li, (colours, paint, road) in enumerate((
                    ('white_red', 'road_paint_white_thick_%s' % token, 'flat'),
                    ('yellow_red', 'road_paint_yellow_thin_%s' % token, 'slab'),
                    ('yellow_yellow', 'road_paint_yellow_double_%s' % token, 'flat'))):
                base = li * 7
                for i, lat, k in line:
                    x, z = (i, base + lat) if along_x else (base + lat, i)
                    x += px - (lo if not along_x else 0)
                    z += pz - (lo if along_x else 0)
                    meta = to_meta(k, bits, fixed, drift_negative, along_x)
                    ry = Y
                    if road == 'slab':
                        put(x, Y, z, *SLAB)
                        ry = Y + 1
                    if colours == 'yellow_yellow':
                        put(x, ry, z, paint, meta)
                        if i % 4 == 1:
                            put(x, ry + 1, z, 'road_reflector_yellow_yellow_%s' % token, meta)
                    elif i % 6 in (0, 1, 2):
                        put(x, ry, z, paint, meta)
                    elif i % 6 == 4:
                        facing = 'pos' if i < length // 2 else 'neg'
                        put(x, ry, z, 'road_reflector_%s_%s_%s' % (colours, token, facing),
                            meta)
            flush()
            sign(px - 3, pz - 3, ['Reflectors ' + token.replace('x', ':', 1),
                                  'along X' if along_x else 'along Z',
                                  'drift -' if drift_negative else 'drift +',
                                  '1st half _pos'], 8)
            flush()
            px += 40


def head_with(block, plate=None, addon=None, addon_plate=None, cover=None, pole_top=None):
    """A device that is a head and what goes with it, placed by (x, z, facing, nbt)."""
    def place(x, z, f, nbt):
        bx, bz = STEP[f]
        y = Y + 1
        put(x, Y, z, 'minecraft:stone')
        if pole_top:
            put(x, Y + 1, z, 'trafficpolevertical', UP)
            put(x, Y + 2, z, pole_top, {S: 3, N: 2, W: 4, E: 5}[f])
            y = Y + 3
        if addon:
            put(x, y, z, addon, f * 4, nbt)
            if addon_plate:
                put(x - bx, y, z - bz, addon_plate, {S: 2, N: 3, E: 4, W: 5}[f])
            y += 1
        put(x, y, z, block, f * 4, nbt)
        if plate:
            # behind the head, facing away from it (the head is at its back)
            put(x - bx, y, z - bz, plate, {S: 2, N: 3, E: 4, W: 5}[f])
        if cover:
            # in front of the head, facing the same way
            put(x + bx, y, z + bz, cover, {S: 3, N: 2, W: 4, E: 5}[f])
    return place


def simple(block, meta_of):
    def place(x, z, f, nbt):
        put(x, Y, z, 'minecraft:stone')
        put(x, Y + 1, z, block, meta_of(f), nbt)
    return place


def guide_sign(x, z, f, nbt):
    """A two-block dynamic guide sign on a centre post, its tilt in the sign's JSON (#422): the
    demo's '{tlt:N}' becomes GuideSignData's "tilt":N. The post reaches three blocks below."""
    ordinal = int(nbt.split(':')[1].split(',')[0].rstrip('}'))
    data = {'postType': 2, 'minWidth': 32,
            'panels': [{'rows': [{'elements': [{'type': 0, 'text': 'EXIT', 'textScale': 1.0}]}]}]}
    if ordinal != 2:
        data['tilt'] = ordinal
    put(x, Y, z, 'minecraft:stone')
    put(x, Y + 4, z, 'dynamic_guide_sign', f, '{signData:%s}' % json.dumps(json.dumps(data)))


HEAD = 'controllableverticalsolidsignal'
# (name, placer, mount types to show in rows below the facings)
DEVICES = [
    ('Signal head', head_with(HEAD), (1, 2, 3, 4, 5)),
    ('Head + backplate', head_with(HEAD, plate='tlborderblackblack'), ()),
    ('Horizontal + plate', head_with('controllablehorizontalsolidsignal', plate='tlhborderblack'),
     ()),
    ('Add-on + plates', head_with(HEAD, plate='tlborderblackblack',
                                  addon='controllableverticalleftaddonfyasignal',
                                  addon_plate='tlborderaddonblackblack'), ()),
    ('Head + cover', head_with(HEAD, cover='tlvcover'), ()),
    ('Pole top', head_with(HEAD, pole_top='tlpmblack'), ()),
    ('Pedestrian', simple('controllablecrosswalksingle', lambda f: f * 4), (1, 2, 3)),
    ('Blank-out', simple('blankout_box', lambda f: f * 4), (1, 2, 3)),
    ('Lane control', simple('lane_control_signal', lambda f: f), (1, 2, 3)),
    # The detection sensors and the preempt detector, turned by their DeviceTilt about their mount
    ('Camera sensor', simple('trafficlightsensor', lambda f: f), ()),
    ('Bell camera', simple('trafficlightsensorbell', lambda f: f), ()),
    ('GRIDSMART', simple('trafficlightsensormodern', lambda f: f), ()),
    ('Miovision 360', simple('trafficlightsensormiovision360', lambda f: f), ()),
    ('Radar box', simple('trafficlightsensorbox', lambda f: f), ()),
    ('Vantage Vector', simple('trafficlightsensorvantagevector', lambda f: f), ()),
    ('Preempt detector', simple('preempt_detector', lambda f: f), ()),
    # A guide sign on its post turns to the road's bearing the same way (GuideSignData.tilt)
    ('Guide sign', guide_sign, ()),
]


def tilts():
    """For each device a grid: a column per tilt in the tool's order, a row per facing, then a
    row per mount type (facing south)."""
    facings = (S, W, N, E)
    clear(-6, 74, len(DEVICES) * 60 + 4, 152)
    dx0 = 0
    for name, place, mounts in DEVICES:
        for col, (ordinal, label) in enumerate(TILTS):
            x = dx0 + col * 4
            sign(x, 78, [name, 'tilt', label], 8)
            for row, f in enumerate(facings):
                place(x, 82 + row * 6, f, '{tlt:%d}' % ordinal)
            for k, mt in enumerate(mounts):
                place(x, 82 + (4 + k) * 6, S, '{tlt:%d,mT:%d}' % (ordinal, mt))
        flush()
        dx0 += len(TILTS) * 4 + 8


def column(n, cell):
    """The arm's column at a cell: AngledMastArmProfile.column."""
    return (2 * (cell + 1) - n + 2 * n - 1) // (2 * n)


def arm(px, pz, facing, drift, n, colour, cells):
    """An angled arm from the pole at (px, pz), placed and extended by clicks."""
    item = {'id': 'csm:trafficpolemastarmangled1x%d%s' % (n, colour)}
    cw = CW[facing]
    along = 0.8 if drift == cw else 0.2
    hit = {'hitX': 0.5, 'hitY': 0.5, 'hitZ': 0.5}
    if cw in (E, W):
        hit['hitX'] = along if cw == E else 1.0 - along
    else:
        hit['hitZ'] = along if cw == S else 1.0 - along
    uses.append(dict(x=X0 + px, y=ARM, z=Z0 + pz, face=FACE_NAME[facing], item=item, **hit))
    fx, fz = STEP[facing]
    dx, dz = STEP[drift]
    out = [(px + fx * (c + 1) + dx * column(n, c), pz + fz * (c + 1) + dz * column(n, c))
           for c in range(cells)]
    for _ in range(cells - 1):
        uses.append({'x': X0 + out[0][0], 'y': ARM, 'z': Z0 + out[0][1], 'face': 'up',
                     'item': item})
    return out


def arms():
    """A street at each slope running north-south and an arm across it from its west side,
    running east and drifting north; heads under it face south, turned by the slope."""
    sx = 0
    for n in (2, 3, 4, 8):
        length = 48
        # The arm turns from east toward north: + in the renderers' rotation, so the heads (and
        # the street they face down) turn right by atan(1/n).
        left, right = SLOPE_TILT[n]
        tilt = right
        r = math.radians(ROT[S] + math.degrees(math.atan(1.0 / n)))
        vx, vz = -math.sin(r), -math.cos(r)        # the heads' facing, which the street runs along
        drift_negative = (vx / vz) < 0             # as z rises, x falls
        token, _cells, bits, fixed = next(sl for sl in SLOPES
                                          if sl[0] in ('1x%d' % n, '1x%d_z' % n))
        z0 = 160
        lines = line_cells(token, n, length, False, drift_negative)
        cx0 = sx + 24
        for i, lat, k in lines:
            z = z0 + i
            for x in range(cx0 + lat - 6, cx0 + lat + 7):
                put(x, G, z, *ASPHALT)
        flush()
        for i, lat, k in lines:
            meta = to_meta(k, bits, fixed, drift_negative, False)
            put(cx0 + lat, Y, z0 + i, 'road_paint_yellow_double_%s' % token, meta)
            if i % 6 == 3:
                put(cx0 + lat - 3, Y, z0 + i, 'road_reflector_white_red_%s_pos' % token, meta)
                put(cx0 + lat + 3, Y, z0 + i, 'road_reflector_white_red_%s_neg' % token, meta)
        # pole on the west side, arm east drifting north, square to the street
        mid = length // 2
        pz = z0 + mid
        px = cx0 + lines[mid][1] - 9
        for y in range(Y, ARM + 1):
            put(px, y, pz, 'trafficpolevertical', UP)
        flush()
        cells = arm(px, pz, E, N, n, 'silver', 14)
        flush()
        for i in (6, 9, 12):
            hx, hz = cells[i]
            put(hx, ARM - 1, hz, 'controllableverticalsolidsignal', S * 4,
                '{tlt:%d,mT:%d}' % (tilt, MT_OVERHEAD))
        sign(px - 1, pz + 2, ['1:%d street' % n, 'heads tilted', 'right 1:%d' % n, ''], 0)
        flush()
        sx += 60


BUTTONS = (('controllablecrosswalkbuttonaudible', 'Campbell yellow'),
           ('controllablecrosswalkbuttonfemale', 'Campbell black'),
           ('controllablecrosswalkbuttonmale', 'Polara iN2'),
           ('controllablecrosswalkbuttonpsgray', 'PedSafety'))
STREET_PLATES = ((12, 'R10-3f'), (13, 'R10-3g'), (14, 'R10-3h'), (15, 'R10-3i'))
NAMES = ('Main St', 'Maple Drive', 'Martin Luther King Jr Boulevard', '')


def plates():
    """Every street-name plate on every US button, at every facing, on a thin pole."""
    z0 = 240
    for r, (block, label) in enumerate(BUTTONS):
        z = z0 + 10 * r
        sign(-3, z, [label, 'street-name', 'plates'], 4)
        for g, (ordinal, code) in enumerate(STREET_PLATES):
            gx = g * 20
            sign(gx, z - 3, [code], 8)
            for k, f in enumerate((S, W, N, E)):
                x = gx + 4 * k
                name = NAMES[(k + g) % 4]
                bx, bz = STEP[f]
                for y in range(Y, Y + 3):
                    put(x - bx, y, z - bz, 'trafficpolehorizontal', UP)
                nbt = '{cwPl:%db,cwAo:0%s}' % (ordinal, (',cwSn:%s' % json.dumps(name))
                                              if name else '')
                put(x, Y + 1, z, block, f * 4, nbt)
        flush()


def span():
    """A span wire running east between two poles, a head per tilt hung from it, facing south."""
    x0, x1, z = 300, 356, 180
    clear(x0 - 4, z - 6, x1 + 4, z + 8)
    top = Y + 10
    O.call('server_set_blocks', instance=SERVER, mode='fill', block='minecraft:air', load=True,
           x=X0 + x0 - 4, y=Y + 7, z=Z0 + z - 6, toX=X0 + x1 + 4, toY=top + 2, toZ=Z0 + z + 8)
    for x in (x0, x1):
        for y in range(Y, top + 1):
            put(x, y, z, 'trafficpolevertical', UP)
    # anchors face the pole they bolt to (horizontal index: W 1, E 3)
    put(x0 + 1, top, z, 'spanwireanchor', W)
    put(x1 - 1, top, z, 'spanwireanchor', E)
    for col, (ordinal, label) in enumerate(TILTS):
        x = x0 + 4 + col * 4
        # a block below the cable, which sags about 2.7 blocks at midspan
        t = (x - x0 - 1) / float(x1 - x0 - 2)
        my = int(math.floor(top + 0.5 - 2.7 * 4 * t * (1 - t))) - 1
        put(x, my, z, 'tlitevertwiremount', 3)
        put(x, my - 1, z, HEAD, S * 4, '{tlt:%d}' % ordinal)
        put(x, my - 1, z - 1, 'tlborderblackblack', 2)
        sign(x, z + 3, ['Span wire', 'tilt', label], 0)
    flush()
    tool = {'id': 'csm:spanwiretool'}
    for ax in (x0 + 1, x1 - 1):
        uses.append({'x': X0 + ax, 'y': top, 'z': Z0 + z, 'face': 'up', 'item': tool})
    flush()


SLANT_TABLE = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(
    __file__)))), 'assets', 'docs', 'road_paint_slant_stencils.json')
SLANT_CELL_BITS = {1: 0, 2: 1, 3: 2, 4: 2, 8: 3}


def stencils():
    """Every slanted stencil on a lane of its slope, written straight from the cell table."""
    with open(SLANT_TABLE, encoding='utf-8') as f:
        table = json.load(f)
    table.pop('_about', None)
    items = []
    for name, entry in table.items():
        if entry['item'] not in items:
            items.append(entry['item'])
    z0 = 300
    columns = [(n, lean) for n in (1, 2, 3, 4, 8) for lean in ('left', 'right')]
    for c, (n, lean) in enumerate(columns):
        sign(c * 16 + 2, z0 - 4, ['1:%d' % n, 'leaning %s' % lean, 'travel south'], 0)
    for r, item in enumerate(items):
        z = z0 + r * 13
        sign(-4, z + 3, [item.replace('road_paint_white_', '').replace('_', ' ')], 4)
        for c, (n, lean) in enumerate(columns):
            # Travelling south (+Z), the road user's left is +X: a lane leaning left drifts +X.
            neg = lean == 'right'
            x0 = c * 16 + (10 // n if neg else 0)
            bits = SLANT_CELL_BITS[n]
            block = 'road_paint_white_thin_%s' % ('1x8_z' if n == 8 else '1x%d' % n)
            lines = set()
            for dz in range(11):
                col = dz // n
                cx = x0 - col if neg else x0 + col
                for lx in (cx, cx + 4):
                    for ax in range(lx - 1, lx + 2):
                        put(ax, G, z + dz, *ASPHALT)
                    put(lx, Y, z + dz, block, (dz % n) | ((1 if neg else 0) << bits))
                    lines.add((lx, z + dz))
                for ax in range(cx + 1, cx + 4):
                    put(ax, G, z + dz, *ASPHALT)
            entry = table['%s_1x%d_%s' % (item, n, lean[0])]
            ox, oz = (x0 - 2 // n if neg else x0 + 2 // n) + 2, z + 2   # lane centre, row 2
            for cell, (row, across) in enumerate(entry['cells']):
                # ahead is +Z, the road user's right is -X; over a line, a layer up
                x, cz = ox - across, oz + row
                part = cell // 4
                rn = '%s_1x%d_%s%s' % (item, n, lean[0], '_part%d' % part if part else '')
                put(x, Y + (1 if (x, cz) in lines else 0), cz, rn, S | (cell % 4) << 2)
        flush()


# ------------------------------------------------------------------------------------------
# A write never generates terrain: cells in a chunk nobody has visited are skipped. Generate the
# whole site first (chunks already on disk are skipped, so a rerun costs little).
for _x0, _x1 in ((-16, 280), (281, 600)):
    for _z0, _z1 in ((-280, 100), (101, 480)):   # at most 1,024 chunks a call
        O.call('server_pregen_chunks', instance=SERVER, x=X0 + _x0, z=Z0 + _z0, toX=X0 + _x1,
               toZ=Z0 + _z1, chunksPerTick=4)
cmds('gamemode 1 %s' % PLAYER, 'difficulty peaceful', 'gamerule doMobSpawning false',
     'gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'weather clear 1000000',
     'time set 6000', 'gamerule doTileDrops false')
BUILD = {'reflectors': reflectors, 'tilts': tilts, 'arms': arms, 'plates': plates,
         'span': span, 'stencils': stencils}
for name in PARTS:
    if name in ONLY:
        print('building', name)
        BUILD[name]()
cmds('tp %s %d %d %d' % (PLAYER, X0 - 10, Y + 10, Z0 - 10))
O.close()
print('done: site origin at', X0, Z0)
