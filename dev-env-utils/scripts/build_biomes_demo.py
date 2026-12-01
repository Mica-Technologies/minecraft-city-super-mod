#!/usr/bin/env python3
"""
build_biomes_demo.py -- builds the CSM: Biomes demo world, over the MCMCP orchestrator.

Load (or let --create make) a FLAT creative world named "Biomes Demo" in the dev client (with
csm_biomes and RoughlyEnoughIDs; add Dynamic Surroundings + OreLib to hear the soundscapes) and
run this with the client's instance id. Flat ground's top is y 3.

  area     x          z          what
  board    0..62      -29..-5    the sound board: one button per city sound event (beds on the
                                 north wall, spots on the south wall), each playing that sound on
                                 its own at the player, plus stop, day, night, rain and clear
                                 buttons. Spawn is at (24, 4, -17). Painted Mushroom Island,
                                 which Dynamic Surroundings gives no background sound
  grid     0..1679    32..319    one 48 x 48 plot (three chunks square) per climate x location:
                                 climates are rows (z), locations are columns (x), in the
                                 generator's order. Each plot is painted its city biome and holds
                                 a road edge, a pond, an oak, tall grass and a sign with its name.
                                 A gated pair (no such biome) stays plains, signed "not offered"

Plots are 48 wide, not smaller, because Dynamic Surroundings mixes the sounds of every biome within
about 20 blocks: at a plot's centre the survey sees only that plot.

Painting goes through `/csm biome set` (asynchronous), after pregenerating the grid's chunks (the
painter skips chunks that were never generated). The script then waits for the paint queue and
checks every plot centre with server_get_biomes, failing loudly on a mismatch. Leave and reload
the world afterwards before listening: Dynamic Surroundings caches client chunks, so painted
districts keep their old sounds until they reload.

Everything goes through the orchestrator by instance id; it refuses any world not named
"Biomes Demo".

Usage:
    py -3 build_biomes_demo.py --instance run-f2eb58 [--create] [--only board,grid,paint,verify]
                               [--dry-run]
"""
import argparse
import json
import os
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import gen_city_biomes as gcb  # noqa: E402
import fetch_city_sounds as fcs  # noqa: E402

STEPS = ('board', 'grid', 'paint', 'verify')

ap = argparse.ArgumentParser(description='Build the CSM: Biomes demo world.')
ap.add_argument('--instance', required=True, help="the dev game's id, e.g. run-f2eb58")
ap.add_argument('--create', action='store_true', help='create and load a flat "Biomes Demo" first')
ap.add_argument('--only', default=None, help='comma-separated steps: ' + ','.join(STEPS))
ap.add_argument('--dry-run', action='store_true', help='print the counts, touch no game')
ARGS = ap.parse_args()
ONLY = set(STEPS) if not ARGS.only else set(a.strip() for a in ARGS.only.split(','))
for _a in ONLY:
    if _a not in STEPS:
        sys.exit('unknown step %r (steps: %s)' % (_a, ', '.join(STEPS)))

WORLD_NAME = 'Biomes Demo'
G = 3    # flat ground top
Y = 4
P = 48   # plot size
GX, GZ = 0, 32   # grid origin (chunk aligned)
SPAWN = (24, Y, -17)

ROWS = gcb.biomes()
BY_PAIR = {(b['climate']['id'], b['location']['id']): b for b in ROWS}


# ------------------------------------------------------------------------------------------
# Block helpers
# ------------------------------------------------------------------------------------------
def blk(x, y, z, block, meta=0, nbt=None):
    b = {'x': x, 'y': y, 'z': z, 'block': block, 'metadata': meta}
    if nbt:
        b['nbt'] = nbt
    return b


def fills(x0, y0, z0, x1, y1, z1, block, meta=0):
    """Fill args, split so each holds at most 16,384 cells."""
    out = []
    xs, ys, zs = sorted((x0, x1)), sorted((y0, y1)), sorted((z0, z1))
    width = xs[1] - xs[0] + 1
    step = max(1, 16384 // width)
    for y in range(ys[0], ys[1] + 1):
        z = zs[0]
        while z <= zs[1]:
            z2 = min(zs[1], z + step - 1)
            out.append(dict(block=block, metadata=meta, x=xs[0], y=y, z=z, toX=xs[1], toY=y,
                            toZ=z2))
            z = z2 + 1
    return out


def sign_nbt(lines):
    parts = ['Text%d:%s' % (i + 1, json.dumps(json.dumps({'text': t})))
             for i, t in enumerate(lines[:4])]
    return '{' + ','.join(parts) + '}'


def wrap(text, width=15):
    lines = ['']
    for w in text.split():
        if lines[-1] and len(lines[-1]) + len(w) + 1 > width:
            lines.append('')
        lines[-1] = (lines[-1] + ' ' + w).strip()
    return lines


def cmd_block_nbt(command):
    return '{Command:%s,TrackOutput:0b}' % json.dumps(command)


# ------------------------------------------------------------------------------------------
# The sound board
# ------------------------------------------------------------------------------------------
def build_board():
    """Two walls of buttons facing a walkway: beds on the north wall (z -29), spots on the south
    wall (z -5), the walkway z -28..-6. A button press runs a command block behind the wall,
    which plays the sound at the nearest player (so a mono spot is not panned or attenuated)."""
    f, b = [], []
    f += fills(-4, Y, -32, 112, 12, -2, 'minecraft:air')
    f += fills(-4, G, -32, 112, G, -2, 'minecraft:concrete', 8)
    beds = [e['event'] for e in fcs.CATALOG if e['kind'] == 'bed']
    spots = [e['event'] for e in fcs.CATALOG if e['kind'] != 'bed']

    def wall(events, zwall, face_meta, button_meta, zfront, extras):
        n = len(events) + len(extras)
        x1 = 2 + 2 * n
        f.extend(fills(0, Y, zwall, x1, Y + 3, zwall, 'minecraft:stonebrick'))
        items = [(ev, 'execute @p ~ ~ ~ playsound csm:%s ambient @p ~ ~ ~ 1 1 1' % ev,
                  ev.replace('city_', '').replace('_', ' ')) for ev in events] + extras
        for i, (key, command, label) in enumerate(items):
            x = 2 + 2 * i
            b.append(blk(x, Y + 1, zwall, 'minecraft:command_block', 0, cmd_block_nbt(command)))
            b.append(blk(x, Y + 1, zfront, 'minecraft:stone_button', button_meta))
            b.append(blk(x, Y + 2, zfront, 'minecraft:wall_sign', face_meta,
                         sign_nbt(['%d' % (i + 1)] + wrap(label)[:3])))
        return x1

    stop = [('stop', 'stopsound @a', 'STOP all sounds')]
    env = [('day', 'time set 6000', 'set DAY'), ('night', 'time set 18000', 'set NIGHT'),
           ('rain', 'weather rain 1000000', 'set RAIN'),
           ('clear', 'weather clear 1000000', 'set CLEAR')]
    # North wall faces south: wall sign / button meta 3 is "facing south".
    wall(beds, -29, 3, 3, -28, stop + env)
    wall(spots, -5, 2, 4, -6, stop)
    b.append(blk(0, Y, -17, 'minecraft:standing_sign', 4,
                 sign_nbt(['CSM: Biomes', 'sound board', 'beds: north wall', 'spots: south'])))
    return f, b, ['gamerule commandBlockOutput false']


# ------------------------------------------------------------------------------------------
# The grid
# ------------------------------------------------------------------------------------------
def plot_origin(ci, li):
    return GX + li * P, GZ + ci * P


def build_grid():
    f, b = [], []
    x1 = GX + len(gcb.LOCATIONS) * P - 1
    z1 = GZ + len(gcb.CLIMATES) * P - 1
    f += fills(GX, Y, GZ, x1, 12, z1, 'minecraft:air')
    f += fills(GX, G, GZ, x1, G, z1, 'minecraft:grass')
    for ci, cl in enumerate(gcb.CLIMATES):
        for li, loc in enumerate(gcb.LOCATIONS):
            x0, z0 = plot_origin(ci, li)
            # road edge along the plot's north and west sides
            f += fills(x0, G, z0, x0 + P - 1, G, z0 + 1, 'minecraft:concrete', 7)
            f += fills(x0, G, z0, x0 + 1, G, z0 + P - 1, 'minecraft:concrete', 7)
            cx, cz = x0 + P // 2, z0 + P // 2
            # pond (water colour), 5 x 5, one deep
            f += fills(cx - 10, G, cz - 2, cx - 6, G, cz + 2, 'minecraft:water')
            # oak (foliage colour)
            tx, tz = cx + 8, cz
            for y in range(Y, Y + 5):
                b.append(blk(tx, y, tz, 'minecraft:log'))
            for y in range(Y + 3, Y + 7):
                r = 2 if y < Y + 5 else 1
                for dx in range(-r, r + 1):
                    for dz in range(-r, r + 1):
                        if (dx or dz) or y >= Y + 5:
                            if abs(dx) == r and abs(dz) == r and r == 2:
                                continue
                            b.append(blk(tx + dx, y, tz + dz, 'minecraft:leaves'))
            # tall grass and ferns (grass colour)
            for i, (dx, dz) in enumerate([(-3, 6), (-1, 7), (2, 6), (4, 8), (-5, 9), (1, -7),
                                          (3, -6), (-2, -8), (6, -9), (-6, -6)]):
                b.append(blk(cx + dx, Y, cz + dz, 'minecraft:tallgrass', 2 if i % 3 == 0 else 1))
            bio = BY_PAIR.get((cl['id'], loc['id']))
            if bio:
                lines = [cl['name'] + ' City'] + wrap(bio['name'].split(' - ', 1)[1])[:3]
            else:
                lines = [cl['name'] + ' City', loc['name'], '(not offered:', 'plains)']
            b.append(blk(cx, Y, cz + 3, 'minecraft:standing_sign', 0, sign_nbt(lines)))
            b.append(blk(cx, Y, cz - 3, 'minecraft:standing_sign', 8, sign_nbt(lines)))
    return f, b


def paint_commands():
    # The board and the gap to the grid: Mushroom Island, which no Dynamic Surroundings rule gives
    # a background sound (plains has DS's own wind and crickets, and The Void plays DS's End
    # ambience), so each board sound is heard on its own. Wide enough that DS's ~20-block survey
    # from the walkway sees nothing else.
    out = ['csm biome set minecraft:mushroom_island -48 -64 143 31']
    for ci, cl in enumerate(gcb.CLIMATES):
        for li, loc in enumerate(gcb.LOCATIONS):
            bio = BY_PAIR.get((cl['id'], loc['id']))
            if bio:
                x0, z0 = plot_origin(ci, li)
                out.append('csm biome set %s %d %d %d %d' % (bio['path'], x0, z0, x0 + P - 1,
                                                             z0 + P - 1))
    return out


# ------------------------------------------------------------------------------------------
# Sending
# ------------------------------------------------------------------------------------------
class Sender:
    def __init__(self, o, server):
        self.o, self.server = o, server

    def blocks(self, blocks):
        for i in range(0, len(blocks), 800):
            r = self.o.call('server_set_blocks', instance=self.server, mode='list',
                            blocks=blocks[i:i + 800], load=True)
            if isinstance(r, dict):
                for key in ('notKept', 'unloaded', 'errors', 'failed'):
                    if r.get(key):
                        print('  ! set_blocks %s: %s' % (key, json.dumps(r[key])[:300]))

    def fills(self, fl):
        for a in fl:
            self.o.call('server_set_blocks', instance=self.server, mode='fill', load=True, **a)

    def commands(self, lines):
        start = 0
        while start < len(lines):
            r = self.o.call('server_run_commands', instance=self.server, commands=lines[start:])
            if not isinstance(r, dict):
                break
            bad = [x for x in r.get('results', []) if isinstance(x, dict)
                   and (x.get('error') or x.get('succeeded') is False)]
            for x in bad[:5]:
                print('  ! %s' % json.dumps(x)[:300])
            nxt = r.get('nextIndex')
            if nxt is None:
                break
            start += int(nxt)


def verify(o, server):
    """Every plot centre (and two corners) must read its city biome; a gated pair plains."""
    bad = 0
    for ci, cl in enumerate(gcb.CLIMATES):
        for li, loc in enumerate(gcb.LOCATIONS):
            x0, z0 = plot_origin(ci, li)
            bio = BY_PAIR.get((cl['id'], loc['id']))
            want = ('csm:' + bio['path']) if bio else None
            r = o.call('server_get_biomes', instance=server, x=x0, z=z0, toX=x0 + P - 1,
                       toZ=z0 + P - 1, step=8, predict=False)
            text = json.dumps(r)
            if want and want not in text:
                bad += 1
                print('  ! plot %s/%s: want %s, got %s' % (cl['id'], loc['id'], want, text[:200]))
            elif want:
                biomes = r.get('biomes') if isinstance(r, dict) else None
                if isinstance(biomes, list) and len(biomes) != 1:
                    bad += 1
                    print('  ! plot %s/%s is mixed: %s' % (cl['id'], loc['id'], text[:200]))
    print('verify: %d plots checked, %d wrong' % (len(gcb.CLIMATES) * len(gcb.LOCATIONS), bad))
    return bad


def main():
    bf, bb, bc = build_board()
    gf, gb = build_grid()
    paints = paint_commands()
    print('board: %d fills, %d blocks' % (len(bf), len(bb)))
    print('grid:  %d fills, %d blocks; %d city biomes to paint, %d gated plots'
          % (len(gf), len(gb), len(ROWS), len(gcb.CLIMATES) * len(gcb.LOCATIONS) - len(ROWS)))
    if ARGS.dry_run:
        return
    from mcmcp_orchestrator import Orchestrator
    o = Orchestrator()
    client, server = ARGS.instance + '.client', ARGS.instance + '.server'
    if ARGS.create:
        print('creating "%s" ...' % WORLD_NAME)
        o.call('client_world_create', instance=client, name=WORLD_NAME, worldType='flat',
               gameMode='creative', allowCheats=True)
        o.call('client_wait', instance=client, waitFor='worldLoaded', ticks=2400)
        o.call('client_wait', instance=client, ticks=60)
    info = o.call('server_world_info', instance=server)
    if WORLD_NAME not in json.dumps(info):
        sys.exit('refusing: the world on %s is not "%s"' % (server, WORLD_NAME))
    s = Sender(o, server)
    s.commands(['gamerule doDaylightCycle false', 'gamerule doMobSpawning false',
                'gamerule doWeatherCycle false', 'difficulty peaceful', 'time set 6000',
                'weather clear 1000000'])
    t0 = time.time()
    # Generate every chunk first: writes never generate terrain, and the painter skips
    # never-generated chunks. At most 1024 chunks a call, so one climate row at a time.
    print('pregenerating ...')
    o.call('server_pregen_chunks', instance=server, x=-16, z=-48, toX=128, toZ=0, chunksPerTick=8)
    for ci in range(len(gcb.CLIMATES)):
        z0 = GZ + ci * P
        o.call('server_pregen_chunks', instance=server, x=GX, z=z0,
               toX=GX + len(gcb.LOCATIONS) * P - 1, toZ=z0 + P - 1, chunksPerTick=8)
    if 'board' in ONLY:
        print('board ...')
        s.commands(bc)
        s.fills(bf)
        s.blocks(bb)
    if 'grid' in ONLY:
        print('grid ...')
        s.fills(gf)
        s.blocks(gb)
    if 'paint' in ONLY:
        print('painting %d plots ...' % len(paints))
        s.commands(paints)
        # The painter does 16 chunks a tick; 205 plots of 9 chunks is ~2 s at 20 TPS. Give it
        # generous time, then verify.
        time.sleep(20)
    s.commands(['setworldspawn %d %d %d' % SPAWN, 'tp @a %d %d %d 0 0' % SPAWN])
    print('built in %.0f s' % (time.time() - t0))
    if 'verify' in ONLY:
        if verify(o, server):
            sys.exit(1)


if __name__ == '__main__':
    main()
