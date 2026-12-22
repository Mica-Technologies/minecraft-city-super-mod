#!/usr/bin/env python3
"""
build_conveyors_release_demo.py -- builds the demo world for the conveyor, escalator, antenna
array and fire alarm range batch, over the MCMCP orchestrator.

Load (or let --create make) a FLAT creative world named "Conveyors Release Demo" in the dev
client with every module, and run this with the client's instance id. Flat ground's top is y 3;
everything stands on y 4. The site, in world blocks:

  area       x          z          what
  hall       -2..40     0..18      a baggage hall: two feed chests of tagged bags, a check-in belt
                                   with a tag printer merging into the main line, a warning beacon
                                   and buzzer, a photo-eye, a hill, the screening machine, gravity
                                   rollers, a tag reader, swing-arm, pop-up and right-angle gates,
                                   three accumulation zones, a status panel, an E-stop and a
                                   pull-cord, and a splitter into three claim chests
  carousels  34..42     4..15      a claim carousel filled by a feed head, and a make-up carousel
  loops      0..30      24..40     a closed corner loop that runs forever, a lift up to an overhead
                                   belt and a drop chute back down, a two-wide run with its
                                   slopes, and a two-wide ring
  bags       34..46     24..30     every bag prop, standing
  arrays     50..54     0..6       a monopole with the standard, Large and Extra Large arrays
  alarm      -200, 0..  -40        the fire alarm panel, 200 blocks west of its building
  building   -14..-4    24..40     its building: pull station, horn strobe, NAC booster
  escalators 60..100    0..40      a mezzanine for the escalators (built with the planner in game)

The feed chests refill from the stone button beside each (a command block).

Usage:
    py -3 build_conveyors_release_demo.py --instance run-f2eb58 [--create] [--only hall,...]
"""
import argparse
import json
import os
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from mcmcp_orchestrator import Orchestrator  # noqa: E402

AREAS = ('hall', 'carousels', 'loops', 'bags', 'arrays', 'alarm', 'escalators')

ap = argparse.ArgumentParser(description='Build the conveyors release demo world.')
ap.add_argument('--instance', required=True, help="the dev game's id, e.g. run-f2eb58")
ap.add_argument('--create', action='store_true', help='create and load the flat world first')
ap.add_argument('--only', default=None, help='comma-separated areas: ' + ','.join(AREAS))
ARGS = ap.parse_args()
ONLY = set(AREAS) if not ARGS.only else set(a.strip() for a in ARGS.only.split(','))

WORLD_NAME = 'Conveyors Release Demo'
O = Orchestrator()
CLIENT, SERVER = ARGS.instance + '.client', ARGS.instance + '.server'
if ARGS.create:
    O.call('client_world_create', instance=CLIENT, name=WORLD_NAME, worldType='flat',
           generateStructures=False, seed='1222')
    time.sleep(15)
_info = O.call('server_world_info', instance=SERVER)
if WORLD_NAME not in json.dumps(_info):
    sys.exit('refusing: the world on %s is not "%s"' % (SERVER, WORLD_NAME))
PLAYER = O.call('server_list_players', instance=SERVER)['players'][0]['name']
O.call('server_pregen_chunks', instance=SERVER, x=-40, z=-20, toX=110, toZ=50, chunksPerTick=4)
O.call('server_pregen_chunks', instance=SERVER, centerX=-200, centerZ=-40, radius=16)
O.call('server_teleport_player', instance=SERVER, player=PLAYER, x=14, y=12, z=18, yaw=180,
       pitch=30, fly=True)
O.call('server_run_commands', instance=SERVER, commands=[
    'difficulty peaceful', 'gamerule doDaylightCycle false', 'time set 6000'])
time.sleep(2)

Y = 4
S, W, N, E = 0, 1, 2, 3          # horizontal index: a belt's facing is the way it carries
blocks = []


def put(x, y, z, block, meta=0, nbt=None):
    b = {'x': x, 'y': y, 'z': z, 'block': block if ':' in block else 'csm:' + block,
         'metadata': meta}
    if nbt:
        b['nbt'] = nbt
    blocks.append(b)


def flush():
    global blocks
    for i in range(0, len(blocks), 800):
        O.call('server_set_blocks', instance=SERVER, mode='list', blocks=blocks[i:i + 800],
               load=True)
    blocks = []


def cmds(lines, quiet=False):
    """quiet: a bag summon reports a failure though it worked (the item becomes a bag)."""
    flush()
    r = O.call('server_run_commands', instance=SERVER, commands=lines, allResults=True)
    for res in r.get('results', []):
        if not res.get('succeeded') and not quiet:
            print('  command failed:', lines[res['i']], res.get('output'))
    return r


def fill(x0, y0, z0, x1, y1, z1, block, meta=0):
    flush()
    O.call('server_set_blocks', instance=SERVER, mode='fill', load=True,
           block=block if ':' in block else 'csm:' + block, metadata=meta,
           x=min(x0, x1), y=min(y0, y1), z=min(z0, z1),
           toX=max(x0, x1), toY=max(y0, y1), toZ=max(z0, z1))


def run(x0, z0, n, facing, block='conveyor_belt', y=Y):
    """n pieces from (x0, z0) going the way `facing` carries."""
    dx, dz = {N: (0, -1), S: (0, 1), E: (1, 0), W: (-1, 0)}[facing]
    for i in range(n):
        put(x0 + dx * i, y, z0 + dz * i, block, facing)


def filt(*items):
    return {'fl': [{'m': 0, 'i': i if ':' in i else 'csm:' + i, 'd': 0} for i in items]}


def sign(x, y, z, meta, *lines):
    lines = (list(lines) + ['', '', '', ''])[:4]
    nbt = {'Text%d' % (i + 1): json.dumps({'text': t}) for i, t in enumerate(lines)}
    put(x, y, z, 'minecraft:standing_sign', meta, nbt)


def bag_stack(slot, name, count=64, code=None):
    item = {'Slot': slot, 'id': 'csm:baggage_' + name, 'Count': count, 'Damage': 0}
    if code:
        item['tag'] = {'CsmBagTag': code}
    return item


def chest_items(stacks):
    return {'Items': stacks}


BAGS = ('suitcase_large_black', 'suitcase_large_red', 'suitcase_large_blue',
        'suitcase_carryon_silver', 'suitcase_carryon_teal', 'suitcase_carryon_purple', 'duffel',
        'backpack', 'garment_bag', 'golf_bag', 'box', 'tote_bin')

# Main feed: tagged bags. CLAIM1 goes off at the tag reader; duffels at the swing arm, backpacks
# at the pop-up wheels, golf bags at the transfer, a TNT now and then at the screening machine.
MAIN_FEED = [bag_stack(i, b, 3, code='CLAIM1' if b.startswith('suitcase_large') else None)
             for i, b in enumerate(BAGS)]
MAIN_FEED.append({'Slot': 12, 'id': 'minecraft:tnt', 'Count': 4, 'Damage': 0})
CHECKIN_FEED = [bag_stack(i, b, 2) for i, b in enumerate(BAGS[3:9])]


def refill_button(cx, cy, cz, stacks, bx, bz, facing_meta):
    """A command block under the button's block that puts `stacks` back in the chest."""
    cmd = 'blockdata %d %d %d %s' % (cx, cy, cz, json.dumps({'Items': stacks})
                                     .replace('"Slot"', 'Slot').replace('"id"', 'id')
                                     .replace('"Count"', 'Count').replace('"Damage"', 'Damage')
                                     .replace('"tag"', 'tag').replace('"CsmBagTag"', 'CsmBagTag'))
    put(bx, Y - 1, bz, 'minecraft:command_block', 0, {'Command': cmd})
    put(bx, Y, bz, 'minecraft:stone_button', 5)   # on the floor, pressed from above


def hall():
    z = 10                                     # the main line runs east along z 10
    # Feed: chest -> hopper -> tail roller
    put(0, Y + 2, z, 'minecraft:chest', 2, chest_items(MAIN_FEED))
    put(0, Y + 1, z, 'minecraft:hopper', 0)
    put(0, Y, z, 'conveyor_tail_roller', E)
    refill_button(0, Y + 2, z, MAIN_FEED, -1, z + 2, 0)
    sign(-1, Y, z + 3, 8, 'Main feed', 'button: refill', 'large cases', 'tagged CLAIM1')
    run(1, z, 1, E)
    put(2, Y, z, 'conveyor_merge', E)          # the check-in belt joins from the north
    # Check-in: chest -> hopper -> tail roller -> tag printer -> belts south into the merge
    put(2, Y + 2, 4, 'minecraft:chest', 2, chest_items(CHECKIN_FEED))
    put(2, Y + 1, 4, 'minecraft:hopper', 0)
    put(2, Y, 4, 'conveyor_tail_roller', S)
    put(2, Y, 5, 'conveyor_tag_printer', S, {'pc': 'CLAIM2'})
    run(2, 6, 4, S)
    refill_button(2, Y + 2, 4, CHECKIN_FEED, 4, 3, 0)
    sign(3, Y, 5, 4, 'Check-in', 'printer tags', 'CLAIM2')
    run(3, z, 3, E)
    put(4, Y, z + 1, 'conveyor_beacon_buzzer', 1)      # standing on the floor beside the belt
    put(5, Y, z + 1, 'conveyor_photo_eye', N)           # looking across the cell at (5, 10)
    put(5, Y, z + 2, 'minecraft:redstone_wire', 0)
    put(5, Y, z + 3, 'minecraft:redstone_lamp', 0)
    # A hill: up, along the top, down
    put(6, Y, z, 'conveyor_incline', E)
    put(7, Y + 1, z, 'conveyor_incline_b', E)
    run(8, z, 2, E, y=Y + 1)
    put(10, Y + 1, z, 'conveyor_decline', E)
    put(11, Y, z, 'conveyor_decline_b', E)
    # Screening: TNT goes left (north) to a chest
    put(12, Y, z, 'conveyor_screening_machine', E, filt('minecraft:tnt'))
    put(12, Y, z - 1, 'conveyor_belt', N)
    put(12, Y, z - 2, 'minecraft:chest', 2)
    put(12, Y, z + 1, 'minecraft:unpowered_comparator', N)   # its input is the machine
    put(12, Y, z + 2, 'minecraft:redstone_lamp', 0)
    run(13, z, 2, E, 'conveyor_gravity_rollers')
    # Tag reader: CLAIM1 right (south) to a claim chest
    put(15, Y, z, 'conveyor_tag_reader', E, {'dc': 'CLAIM1', 'dr': 1})
    run(15, z + 1, 2, S)
    put(15, Y, z + 3, 'conveyor_head_roller', S)
    put(15, Y, z + 4, 'minecraft:chest', 2)
    run(16, z, 1, E)
    # Swing arm: duffels left; pop-up wheels: backpacks right; transfer: golf bags left
    for x, block, item, right in ((17, 'conveyor_swing_diverter', 'baggage_duffel', 0),
                                  (19, 'conveyor_popup_diverter', 'baggage_backpack', 1),
                                  (21, 'conveyor_right_angle_transfer', 'baggage_golf_bag', 0)):
        nbt = filt(item)
        nbt['dr'] = right
        put(x, Y, z, block, E, nbt)
        dz = 1 if right else -1
        put(x, Y, z + dz, 'conveyor_belt', S if right else N)
        put(x, Y, z + 2 * dz, 'conveyor_head_roller', S if right else N)
        put(x, Y, z + 3 * dz, 'minecraft:chest', 2)
        run(x + 1, z, 1, E)
    run(23, z, 3, E, 'conveyor_accumulation_zone')
    run(26, z, 2, E)
    put(26, Y, z + 1, 'conveyor_status_panel', S)
    put(27, Y, z - 1, 'conveyor_estop', S)
    put(24, Y + 1, z + 1, 'conveyor_pull_cord', N)
    # Splitter into three claim chests
    put(28, Y, z, 'conveyor_splitter', E)
    for (bx, bz, f) in ((29, z, E), (28, z - 1, N), (28, z + 1, S)):
        put(bx, Y, bz, 'conveyor_head_roller', f)
    put(30, Y, z, 'minecraft:chest', 2)
    put(28, Y, z - 2, 'minecraft:chest', 2)
    put(28, Y, z + 2, 'minecraft:chest', 2)
    put(29, Y, z + 2, 'conveyor_beacon', 1)
    put(29, Y, z - 2, 'conveyor_buzzer', 1)
    flush()


def carousels():
    feed = [bag_stack(i, b, 1) for i, b in enumerate(BAGS[:7])]
    put(34, Y + 2, 13, 'minecraft:chest', 2, chest_items(feed))
    put(34, Y + 1, 13, 'minecraft:hopper', 0)
    put(34, Y, 13, 'conveyor_tail_roller', E)
    run(35, 13, 1, E)
    put(36, Y, 13, 'conveyor_feed_head', E)
    fill(37, Y, 13, 42, Y, 14, 'airport_baggage_carousel')
    sign(39, Y, 16, 8, 'Claim carousel', 'fed by the', 'feed head')
    fill(37, Y, 5, 42, Y, 7, 'conveyor_makeup_carousel')
    sign(39, Y, 9, 8, 'Make-up carousel')
    flush()
    cmds(['summon minecraft:item %d.5 %d.7 %d.5 {Item:{id:"csm:baggage_%s",Count:1b},'
          'PickupDelay:32767}' % (x, Y, z, b)
          for (x, z), b in zip(((38, 5), (41, 5), (40, 7)), BAGS[6:9])], quiet=True)


def loops():
    # A closed loop: corners form where a belt is fed from its side; it runs for ever
    x0, z0 = 0, 24
    run(x0, z0, 6, E)
    run(x0 + 6, z0, 6, S)
    run(x0 + 6, z0 + 6, 6, W)
    run(x0, z0 + 6, 6, N)
    sign(x0 + 4, Y, z0 + 3, 8, 'Corner loop', 'runs for ever')
    # a belt feeding into the side of a straight one: the rail opens for it, no corner
    put(x0 + 2, Y, z0 + 2, 'conveyor_tail_roller', N)
    put(x0 + 2, Y, z0 + 1, 'conveyor_belt', N)
    # Lift up, overhead belt, drop chute back down, round again
    x1, z1 = 12, 26
    run(x1, z1, 3, E)                                  # (12..14, 26) east
    for y in range(Y, Y + 4):
        put(x1 + 3, y, z1, 'conveyor_lift_up', E)      # (15, 4..7) rising
    run(x1 + 4, z1, 3, S, 'conveyor_belt_overhead', y=Y + 3)    # (16, 7, 26..28)
    run(x1 + 4, z1 + 3, 1, W, 'conveyor_belt_overhead', y=Y + 3)  # (16, 7, 29) west
    for y in range(Y, Y + 4):
        put(x1 + 3, y, z1 + 3, 'conveyor_drop_chute', W)          # (15, 4..7, 29) falling
    run(x1 + 2, z1 + 3, 3, W)                          # (14..12, 29) west
    run(x1 - 1, z1 + 3, 3, N)                          # (11, 29..27) north
    run(x1 - 1, z1, 1, E)                              # (11, 26) back into the line
    for y in range(Y, Y + 3):
        put(x1 + 4, y, z1 + 1, 'minecraft:iron_bars', 0)          # props for the overhead belt
    # Two-wide run with its slopes, ends and corners
    x2, z2 = 22, 26
    for dz in (0, 1):
        put(x2, Y, z2 + dz, 'conveyor_wide_tail_roller', E)
        run(x2 + 1, z2 + dz, 1, E, 'conveyor_wide_belt')
        put(x2 + 2, Y, z2 + dz, 'conveyor_wide_incline', E)
        put(x2 + 3, Y + 1, z2 + dz, 'conveyor_wide_incline_b', E)
        run(x2 + 4, z2 + dz, 1, E, 'conveyor_wide_belt', y=Y + 1)
        put(x2 + 5, Y + 1, z2 + dz, 'conveyor_wide_decline', E)
        put(x2 + 6, Y, z2 + dz, 'conveyor_wide_decline_b', E)
        put(x2 + 7, Y, z2 + dz, 'conveyor_wide_head_roller', E)
    put(x2, Y + 2, z2, 'minecraft:chest', 2, chest_items(
        [bag_stack(i, b, 2) for i, b in enumerate(BAGS)]))
    put(x2, Y + 1, z2, 'minecraft:hopper', 0)
    put(x2 + 8, Y, z2, 'minecraft:chest', 2)
    put(x2 + 8, Y, z2 + 1, 'minecraft:chest', 2)
    # A closed two-wide ring: each turn is an inside corner and an outside corner
    x3, z3, n = 22, 31, 7
    ring = 'conveyor_wide_belt'
    last = n - 1
    for lane in (0, 1):
        turn = 'conveyor_wide_inside_corner' if lane else 'conveyor_wide_outside_corner'
        lo, hi = lane, last - lane
        run(x3 + lo + 1, z3 + lo, hi - lo - 1, E, ring)
        run(x3 + hi, z3 + lo + 1, hi - lo - 1, S, ring)
        run(x3 + hi - 1, z3 + hi, hi - lo - 1, W, ring)
        run(x3 + lo, z3 + hi - 1, hi - lo - 1, N, ring)
        for cx, cz, f in ((lo, lo, E), (hi, lo, S), (hi, hi, W), (lo, hi, N)):
            put(x3 + cx, Y, z3 + cz, turn, f)
    sign(x3 + 3, Y, z3 + 3, 8, 'Two-wide ring', 'both lanes turn')
    # Single pieces on show
    for i, piece in enumerate(('conveyor_end_stop', 'conveyor_feed_head',
                               'conveyor_belt_guarded', 'conveyor_belt')):
        put(x3 + 2 * i, Y, z3 + n + 1, piece, E)
    flush()
    # Seed the loop with bags
    lines = []
    for i, b in enumerate(BAGS[:8]):
        x, z = [(1, 24), (3, 24), (5, 24), (6, 27), (6, 29), (4, 30), (2, 30), (0, 28)][i]
        lines.append('summon minecraft:item %d.5 %d.7 %d.5 {Item:{id:"csm:baggage_%s",Count:1b},'
                     'PickupDelay:32767}' % (x, Y, z, b))
    for i in range(3):
        lines.append('summon minecraft:item %d.5 %d.7 26.5 {Item:{id:"csm:baggage_%s",Count:1b},'
                     'PickupDelay:32767}' % (12 + i, Y, BAGS[i + 3]))
    for i, (x, z) in enumerate(((24, 31), (26, 32), (28, 34), (27, 35), (25, 37), (22, 34))):
        lines.append('summon minecraft:item %d.5 %d.7 %d.5 {Item:{id:"csm:baggage_%s",Count:1b},'
                     'PickupDelay:32767}' % (x, Y, z, BAGS[i]))
    cmds(lines, quiet=True)


def bags():
    for i, b in enumerate(BAGS):
        put(34 + (i % 6) * 2, Y, 24 + (i // 6) * 3, 'baggage_' + b, S)
    sign(33, Y, 23, 8, 'Bag props', 'stand or ride')
    flush()


def arrays():
    x, z = 52, 3
    fill(x, Y, z, x, Y + 8, z, 'monopole_section')
    put(x, Y + 9, z, 'monopole_antenna_array', S)
    put(x, Y + 10, z, 'monopole_section', 0)
    put(x, Y + 11, z, 'monopole_antenna_array_large', S)
    put(x, Y + 12, z, 'monopole_section', 0)
    put(x, Y + 13, z, 'monopole_antenna_array_xl', S)
    sign(x, Y, z + 2, 8, 'Antenna arrays', 'standard, Large, XL', 'bottom one: decor only',
         '/csm radio repeaters')
    flush()
    # The standard array goes decor only by a sneak-click with an empty hand, made in the client
    # (a server-side use with no item does not reach the block's own click)
    print('  sneak-click the standard array at %d %d %d with an empty hand to make it decor only'
          % (x, Y + 9, z))


def alarm():
    # The panel far away; its building by the spawn
    px, pz = -200, -40
    put(px, Y, pz, 'firealarmcontrolpanel', N)
    sign(px, Y, pz + 2, 8, 'Fire alarm panel', 'its building is', '200 blocks east')
    fill(-14, Y, 24, -4, Y + 3, 40, 'minecraft:quartz_block')
    fill(-13, Y, 25, -5, Y + 2, 39, 'minecraft:air')
    put(-9, Y, 25, 'minecraft:air', 0)
    put(-9, Y + 1, 25, 'minecraft:air', 0)
    put(-12, Y + 1, 39, 'firealarmgenericpullstation', N)
    put(-10, Y + 2, 39, 'firealarmestintegrityhornstrobered', N)
    put(-8, Y + 1, 39, 'fire_alarm_nac_booster', N)
    put(-6, Y + 2, 39, 'firealarmestgenesisred', N)
    sign(-9, Y, 27, 8, 'Far building', 'pull at the back wall', 'panel is 200 west',
         'booster: right horn')
    flush()
    cmds(['csmfirealarm link %d %d %d -12 %d 39 -10 %d 39' % (px, Y, pz, Y + 1, Y + 2),
          'csmfirealarm link %d %d %d -8 %d 39 -8 %d 39' % (px, Y, pz, Y + 1, Y + 1),
          'csmfirealarm link -8 %d 39 -6 %d 39 -6 %d 39' % (Y + 1, Y + 2, Y + 2),
          'csmfirealarm status %d %d %d' % (px, Y, pz)])


def escalators():
    # A mezzanine 4 up; the planner builds the runs between floor and mezzanine in game
    fill(60, Y + 3, 24, 100, Y + 3, 40, 'minecraft:stone', 6)
    sign(62, Y, 21, 8, 'Escalators', 'built with the', 'Escalator Planner')
    flush()


for area in AREAS:
    if area in ONLY:
        print('building', area)
        globals()[area]()
print('done')
