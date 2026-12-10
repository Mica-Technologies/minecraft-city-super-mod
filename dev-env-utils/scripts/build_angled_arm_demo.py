#!/usr/bin/env python3
"""
build_angled_arm_demo.py -- builds the Angled Mast Arm demo world, over the MCMCP orchestrator:
the straight mast arms at the road paint's slopes (#415) and the signal head mounts that meet
them (the built-in Plumbizer Mount, and the Overhead Mount landing on an off-centre tube), and
the push button sign plates the Signal Configuration Tool can swap (#412).

Create a fresh FLAT creative world named "Angled Mast Arm Demo" in the dev client (Roads is all it
needs; --create does it for you), and run this with the client's instance id. It sets creative,
peaceful, a fixed midday and clear weather, and lays out, west to east along the x axis (x and z
relative to the site origin, which is the player's position unless --x/--z say otherwise):

  street   (x 0)    a two-lane street running at 1:2 across the grid, painted with the 1:2 road
                    paint (yellow double centre line, white edge lines), and two silver 1:2 arms
                    reaching across it square to the street, one from each side, each carrying
                    face-mounted heads on the Plumbizer Mount over its lanes
  gallery  (x 40)   one silver 1:2 arm running north with every way of mounting to it: heads on
                    the Plumbizer Mount on both sides, the separate plumbizer block with a head
                    beyond it, heads hung under it on the Overhead Mount, a preemption beacon and
                    a preemption detector on top
  straight (x 60)   the same mounts on a straight horizontal arm, for comparison
  slopes   (x 80)   all twenty blocks: a row per slope (1:2, 1:3, 1:4, 1:8), a column per colour,
                    the drift alternating from arm to arm
  plates   (x 150)  the US push buttons' sign plates (#412): a row per button (Campbell Guardian
                    yellow and black, Polara iN2, PedSafety), a column per plate, each on a thin
                    pole facing south with a sign naming it; behind them a row of the arrowed
                    plates with each arrow (left, right, both, none)
  roots    (x 200)  an arm at every slope running east, from a large, a thin and a pedestal pole
                    (a column per pole, a row per slope), the drift alternating; a radar sensor
                    beside the fourth cell of each
  junction (x 310)  the skewed T junction that prompted #415: two 1:2 arms of 18 and 21 blocks
                    reaching across the main road from either side, and a 25-block one over the
                    side road, square to them

Each arm is placed the way a player places one: the first block against the pole's side (the arm
reaches away from that face and slants toward the half clicked), then right-clicks on the arm
with the same item, each adding a block at its tip. A cell keeps its index in a tile entity, so
setting the blocks directly would not make an arm.

Everything goes through the orchestrator by instance id; the script never opens a game port, and
it refuses any world not named "Angled Mast Arm Demo".

Usage:
    py -3 build_angled_arm_demo.py --instance run-f2eb58 [--create] [--x X --z Z]
                                   [--only street,gallery,straight,slopes,plates,roots,
                                           junction]
"""
import argparse
import json
import math
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mcmcp_orchestrator import Orchestrator  # noqa: E402

PARTS = ('street', 'gallery', 'straight', 'slopes', 'plates', 'roots', 'junction')
ap = argparse.ArgumentParser(description='Build the Angled Mast Arm demo world.')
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

WORLD_NAME = 'Angled Mast Arm Demo'
O = Orchestrator()
CLIENT, SERVER = ARGS.instance + '.client', ARGS.instance + '.server'
if ARGS.create:
    O.call('client_world_create', instance=CLIENT, name=WORLD_NAME, worldType='flat',
           generateStructures=False, seed='415')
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
ARM = Y + 6                    # arm height
S, W, N, E = 0, 1, 2, 3        # horizontal facing index; a head's metadata is it times four
UP, F_NORTH = 1, 2             # EnumFacing index: a vertical pole; a straight arm running north
STEP = {S: (0, 1), W: (-1, 0), N: (0, -1), E: (1, 0)}
CW = {N: E, E: S, S: W, W: N}  # facing.rotateY()
CCW = {v: k for k, v in CW.items()}
FACE_NAME = {S: 'south', W: 'west', N: 'north', E: 'east'}
HEAD = 'controllableverticalsolidsignal'
MT_OVERHEAD, MT_PLUMBIZER = 4, 5
ASPHALT, YELLOW_C = ('minecraft:concrete', 15), 4
SLOPES = (2, 3, 4, 8)
COLOURS = ('silver', 'black', 'tan', 'white', 'unpainted')

blocks = []
uses = []
mounts = []                    # (x, y, z, mountType) for heads, set once they exist


def put(x, y, z, block, meta=0, nbt=None):
    """A block at site coordinates (x, z relative to the origin, y absolute)."""
    b = {'x': X0 + x, 'y': y, 'z': Z0 + z, 'block': block if ':' in block else 'csm:' + block,
         'metadata': meta}
    if nbt:
        b['nbt'] = nbt
    blocks.append(b)


def flush():
    global blocks, uses, mounts
    for i in range(0, len(blocks), 800):
        O.call('server_set_blocks', instance=SERVER, mode='list', blocks=blocks[i:i + 800],
               load=True)
    blocks = []
    if uses:
        # A click the player makes far from where it stands is refused as unloaded, even with
        # load: true and the chunks held, so the player goes to the clicks first.
        O.call('server_teleport_player', instance=SERVER, player=PLAYER, fly=True,
               x=sum(u['x'] for u in uses) / len(uses), y=ARM + 12,
               z=sum(u['z'] for u in uses) / len(uses))
    for i in range(0, len(uses), 900):
        r = O.call('server_use_item_on_blocks', instance=SERVER, player=PLAYER,
                   uses=uses[i:i + 900], load=True)
        if r.get('failed') or r.get('refused'):
            print('  some clicks failed:', r.get('failed'), r.get('refused'),
                  json.dumps(r)[:600])
    uses = []
    if mounts:
        cmds(*['blockdata %d %d %d {mT:%d}' % (X0 + x, y, Z0 + z, t) for x, y, z, t in mounts])
    mounts = []


def fill(x0, y0, z0, x1, y1, z1, block, meta=0):
    flush()
    name = block if ':' in block else 'csm:' + block
    xa, xb = min(x0, x1), max(x0, x1)
    for x in range(xa, xb + 1, 24):             # in slabs of x, under the batch limit
        O.call('server_set_blocks', instance=SERVER, mode='fill', load=True, block=name,
               metadata=meta, x=X0 + x, y=y0, z=Z0 + min(z0, z1), toX=X0 + min(xb, x + 23),
               toY=y1, toZ=Z0 + max(z0, z1))


def cmds(*cs):
    out = []
    for i in range(0, len(cs), 200):
        out.append(O.call('server_run_commands', instance=SERVER, commands=list(cs[i:i + 200]),
                          load=False))
    return out


def sign(x, z, lines, rot=0, y=Y):
    """A standing sign; rot 0 faces south, 4 west, 8 north, 12 east."""
    parts = ['Text%d:%s' % (i + 1, json.dumps(json.dumps({'text': t})))
             for i, t in enumerate(lines[:4])]
    put(x, y, z, 'minecraft:standing_sign', rot, '{' + ','.join(parts) + '}')


def column(n, cell):
    """The arm's column at a cell: AngledMastArmProfile.column."""
    return (2 * (cell + 1) - n + 2 * n - 1) // (2 * n)


def pole(px, pz, top=ARM, block='trafficpolevertical'):
    for y in range(Y, top + 1):
        put(px, y, pz, block, UP)


def arm(px, pz, facing, drift, n, colour, cells):
    """An angled arm from the pole at (px, pz), placed and extended by clicks. drift is the side
    it slants toward: facing's clockwise or counter-clockwise neighbour. Returns the cells."""
    item = {'id': 'csm:trafficpolemastarmangled1x%d%s' % (n, colour)}
    # The hit position on the clicked face picks the drift: the arm slants toward the clicked
    # half, measured along facing.rotateY().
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


def head(x, y, z, facing, mount):
    put(x, y, z, HEAD, facing * 4)
    if mount:
        mounts.append((x, y, z, mount))


# ------------------------------------------------------------------------------------------
def street():
    """A two-lane street at 1:2 (drifting east as it runs south), painted, with an arm across it
    from each side, square to it: a 1:2 arm running east and drifting north, and one running west
    and drifting south."""
    flush()
    zs = range(-26, 27)

    def centre(z):                              # the centre line's column at row z
        return (z + 26) // 2 - 13
    for z in zs:
        c = centre(z)
        for x in range(c - 5, c + 6):
            put(x, G, z, *ASPHALT)
    flush()
    for z in zs:
        c = centre(z)
        k = (z + 26) % 2                        # the cell within its two-cell unit, toward +Z
        put(c, Y, z, 'road_paint_yellow_double_1x2', k)
        put(c - 4, Y, z, 'road_paint_white_thick_1x2', k)
        put(c + 4, Y, z, 'road_paint_white_thick_1x2', k)
    flush()
    # Southern arm: pole west of the street, the arm running east and drifting north, square to
    # the street; heads on its south side face south, to traffic coming north.
    pz = 8
    px = centre(pz) - 7
    pole(px, pz)
    cells = arm(px, pz, E, N, 2, 'silver', 10)
    for i in (5, 7):                            # over the northbound (east) lane
        cx, cz = cells[i]
        head(cx, ARM, cz + 1, S, MT_PLUMBIZER)
    sign(px - 1, pz + 2, ['1:2 arm, square', 'to a 1:2 street', 'Plumbizer Mount', 'heads'], 0)
    # Northern arm: pole east of the street, running west and drifting south; heads on its north
    # side face north, to traffic coming south.
    pz = -8
    px = centre(pz) + 7
    pole(px, pz)
    cells = arm(px, pz, W, S, 2, 'silver', 10)
    for i in (6, 7):                            # over the southbound (west) lane
        cx, cz = cells[i]
        head(cx, ARM, cz - 1, N, MT_PLUMBIZER)
    sign(centre(0) - 8, 0, ['Angled Mast Arm', 'Demo', '#415', 'walk east'], 4)
    flush()


def gallery():
    """Every way of mounting to one 1:2 arm running north and drifting east."""
    gx = 40
    pole(gx, 0)
    cells = arm(gx, 0, N, E, 2, 'silver', 13)

    def at(i, dx=0, dy=0):
        return cells[i][0] + dx, ARM + dy, cells[i][1]
    # Plumbizer Mount: the head right beside the cell, facing away from the arm.
    for i in (1, 3):
        x, y, z = at(i, dx=1)
        head(x, y, z, E, MT_PLUMBIZER)
    x, y, z = at(5, dx=-1)
    head(x, y, z, W, MT_PLUMBIZER)
    # The separate plumbizer block, with the head a block further out on no mount of its own.
    x, y, z = at(7, dx=1)
    put(x, y, z, 'plumbizer_signal_mount', E)
    head(x + 1, y, z, E, 0)
    # Overhead Mount: hung under the arm, the head's top just under it.
    for i in (9, 11):
        x, y, z = at(i, dy=-2)
        head(x, y, z, S, MT_OVERHEAD)
    # On top.
    x, y, z = at(4, dy=1)
    put(x, y, z, 'tlpreemptbeacon', E)
    x, y, z = at(10, dy=1)
    put(x, y, z, 'preempt_detector', 0)
    flush()
    sign(gx + 3, 1, ['Plumbizer Mount', 'heads beside the', 'arm: cells 2, 4', '(east), 6 (west)'],
         0)
    sign(gx + 5, -7, ['Plumbizer block', '+ head beyond it', '(the old way)'], 12)
    sign(gx + 8, -9, ['Overhead Mount', 'heads hung under', 'it land on the', 'tube'], 12)
    sign(gx - 2, 1, ['Gallery', '1:2 silver arm', 'beacon + detector', 'on top'], 0)
    flush()


def straight():
    """The same mounts on a straight horizontal arm running north."""
    sx = 60
    pole(sx, 0)
    for c in range(1, 11):
        put(sx, ARM, -c, 'trafficpolehorizontal', F_NORTH)
    head(sx + 1, ARM, -3, E, MT_PLUMBIZER)
    head(sx - 1, ARM, -3, W, MT_PLUMBIZER)
    put(sx + 1, ARM, -6, 'plumbizer_signal_mount', E)
    head(sx + 2, ARM, -6, E, 0)
    head(sx, ARM - 2, -9, S, MT_OVERHEAD)
    sign(sx - 2, 1, ['Straight arm', 'Plumbizer Mount', 'both sides, block', 'and Overhead'], 0)
    flush()


def slopes():
    """All twenty blocks: a row per slope, a column per colour."""
    bx = 80
    for r, n in enumerate(SLOPES):
        pz = 20 - 16 * r
        for i, colour in enumerate(COLOURS):
            px = bx + 12 * i
            pole(px, pz)
            arm(px, pz, N, E if i % 2 == 0 else W, n, colour, 10)
            sign(px, pz + 1, [colour.capitalize(), '1:%d' % n], 0)
        flush()


# The plates in PushButtonPlate order (the ordinal is the tile entity's cwPl), and whether each
# is drawn with an arrow.
PLATES = (('Original', 'R10-3e', True), ('R10-3', '', True), ('R10-3a', '', True),
          ('R10-3b', '', True), ('R10-3c', '', True), ('R10-3d', '', True),
          ('R10-3e', '2024', True), ('R10-4', '', True), ('R10-4a', '', True),
          ('R10-24', 'bicycle', False), ('R10-25', 'warning', False),
          ('R10-26', 'bicycle', True))
BUTTONS = (('controllablecrosswalkbuttonaudible', 'Campbell', 'yellow'),
           ('controllablecrosswalkbuttonfemale', 'Campbell', 'black'),
           ('controllablecrosswalkbuttonmale', 'Polara iN2', ''),
           ('controllablecrosswalkbuttonpsgray', 'PedSafety', 'gray'))
ARROWS = ('left', 'right', 'both', 'none')


def button(x, z, block, plate, arrow):
    """A button facing south on the south face of a thin pole, at chest height."""
    for y in range(Y, Y + 3):
        put(x, y, z - 1, 'trafficpolehorizontal', UP)       # a thin pole, standing
    put(x, Y + 1, z, block, S * 4, '{cwPl:%db,cwAo:%d}' % (plate, arrow))


def plates():
    """Every plate on every US button, then each arrow on the arrowed plates."""
    px = 150
    for r, (block, name, colour) in enumerate(BUTTONS):
        z = 20 - 6 * r
        for i, (code, note, _) in enumerate(PLATES):
            x = px + 3 * i
            button(x, z, block, i, 0)
            sign(x + 1, z, [code, note], 0)
        sign(px - 2, z, [name, colour, 'every plate', 'arrow left'], 0)
        flush()
    arrowed = [i for i, p in enumerate(PLATES) if p[2]]
    z = -10
    for k, i in enumerate(arrowed):
        for a in range(4):
            x = px + 13 * (k % 3) + 3 * a
            zz = z - 6 * (k // 3)
            button(x, zz, BUTTONS[0][0], i, a)
            sign(x + 1, zz, [PLATES[i][0], ARROWS[a]], 0)
    sign(px - 2, z, ['Arrowed plates', 'each arrow', 'Campbell yellow'], 0)
    flush()


ROOT_POLES = (('trafficpolevertical', 'large pole'), ('trafficpolehorizontal', 'thin pole'),
              ('trafficpolepedestalsilver', 'pedestal pole'))


def roots():
    """The arm's root on each pole width, on the east-west axis, at every slope."""
    rx = 200
    for c, (block, label) in enumerate(ROOT_POLES):
        for r, n in enumerate(SLOPES):
            px, pz = rx + 14 * r, -30 + 15 * c
            pole(px, pz, block=block)
            drift = N if (r + c) % 2 == 0 else S
            cells = arm(px, pz, E, drift, n, 'silver', 10)
            cx, cz = cells[3]
            sz = cz + (1 if drift == N else -1)
            put(cx, ARM, sz, 'trafficlightsensortrafiradar', 0)
            sign(px - 1, pz + 1, ['1:%d running east' % n, label, 'radar sensor', 'beside cell 4'], 0)
        flush()


def junction():
    """The T junction #415 was filed for, at 1:2: a main road running north and drifting east,
    its two arms reaching across it from either side (18 and 21 blocks), and the side road's arm
    (25 blocks) running with the main road, over the side road leaving east."""
    jx = 310

    def centre(z):                              # the main road's centre line at row z
        return jx + (z + 30) // 2 - 15
    for z in range(-30, 31):
        for x in range(centre(z) - 6, centre(z) + 7):
            put(x, G, z, *ASPHALT)
    flush()
    # The side road leaves east, square to the main road: its centre line runs two east for one
    # north from the main road's centre at z 0, and it is as wide as the main road.
    x0 = centre(0)
    for x in range(x0, x0 + 46):
        for z in range(-30, 12):
            across = abs((x - x0) + 2 * z) / math.sqrt(5.0)
            along = (2 * (x - x0) - z) / math.sqrt(5.0)
            if across <= 6.0 and along >= 0.0:
                put(x, G, z, *ASPHALT)
    flush()
    a = arm(centre(-14) - 8, -14, E, N, 2, 'silver', 18)
    pole(centre(-14) - 8, -14)
    b = arm(centre(18) + 8, 18, W, S, 2, 'silver', 21)
    pole(centre(18) + 8, 18)
    pole(centre(-14) + 13, -14 - 2 * 6)
    c = arm(centre(-14) + 13, -14 - 2 * 6, S, E, 2, 'silver', 25)
    for cells in (a, b):
        for i in (8, 11, 14):
            hx, hz = cells[i]
            head(hx, ARM, hz + (1 if cells is a else -1), S if cells is a else N, MT_PLUMBIZER)
    for i in (12, 16, 20):
        hx, hz = c[i]
        head(hx + 1, ARM, hz, E, MT_PLUMBIZER)
    sign(jx - 12, 0, ['The #415 T junction', 'at 1:2: arms of', '18, 21 and 25', 'blocks'], 4)
    flush()


# ------------------------------------------------------------------------------------------
cmds('gamemode 1 %s' % PLAYER, 'difficulty peaceful', 'gamerule doMobSpawning false',
     'gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'weather clear 1000000',
     'time set 6000', 'gamerule doTileDrops false')
BUILD = {'street': street, 'gallery': gallery, 'straight': straight, 'slopes': slopes,
         'plates': plates, 'roots': roots, 'junction': junction}
for name in PARTS:
    if name in ONLY:
        print('building', name)
        BUILD[name]()
cmds('tp %s %d %d %d' % (PLAYER, X0 - 20, Y, Z0 + 2))
O.close()
print('done: site origin at', X0, Z0)
