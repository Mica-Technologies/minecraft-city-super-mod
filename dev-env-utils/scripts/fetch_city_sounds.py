"""Fetch, trim and loop the CSM: Biomes city soundscape recordings. CC0 only.

Every sound comes from Freesound (https://freesound.org) and must be released under Creative
Commons 0 (public domain): the script asks Freesound for each pinned sound's licence at fetch time
and refuses anything else. It uses the Freesound API's high-quality OGG previews (token auth; the
originals need OAuth), which are CC0 like their sources.

    py -3 dev-env-utils/scripts/fetch_city_sounds.py --search            # candidates for every sound
    py -3 dev-env-utils/scripts/fetch_city_sounds.py --search city_gulls # one sound
    py -3 dev-env-utils/scripts/fetch_city_sounds.py                     # fetch + process every pick
    py -3 dev-env-utils/scripts/fetch_city_sounds.py city_gulls          # just one

The API key is read from the FREESOUND_API_KEY environment variable, else from
~/.config/csm/freesound_api_key. It is never written to the repository. Requests carry a generic
User-Agent and nothing that identifies the person running the script.

Writes, in modules/biomes/src/main/resources/assets/csm/:
  sounds/biomes/<event>.ogg       beds: a seamless crossfaded loop; spots: trimmed, mono, faded
  sounds.json                     one entry per event (beds stream)
  sounds/biomes/CREDITS.md        every source: Freesound id, title, author, link, licence
Downloads are cached in build/city_sounds_cache/ (gitignored with build/). There is no --check:
Vorbis output is not byte-stable across encoder builds. Re-run a sound after changing its pick
or its processing, listen to it, and commit the OGG with the change. The event still needs its
constant in BiomesSounds; CsmSoundsTest fails the build until it has one.
"""

import argparse
import json
import os
import subprocess
import sys
import urllib.parse
import urllib.request

import numpy as np

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(REPO, 'modules', 'biomes', 'src', 'main', 'resources', 'assets', 'csm')
OUT_DIR = os.path.join(ASSETS, 'sounds', 'biomes')
SOUNDS_JSON = os.path.join(ASSETS, 'sounds.json')
CREDITS = os.path.join(OUT_DIR, 'CREDITS.md')
CACHE = os.path.join(REPO, 'build', 'city_sounds_cache')
API = 'https://freesound.org/apiv2'
UA = 'csm-sound-fetch/1.0'
CC0 = 'creativecommons.org/publicdomain/zero/1.0'
RATE = 44100

# ---------------------------------------------------------------------------------------------
# The catalogue. kind: 'bed' (a background loop, stereo, streamed) or 'spot' (a one-shot, mono).
# query/dur: the Freesound search (CC0 is always added). pick: the chosen Freesound id, set after
# reviewing --search; start: seconds into the source to take the sound from; length: seconds kept
# (a bed's loop length, a spot's cap).
# ---------------------------------------------------------------------------------------------
CATALOG = [
    # Beds
    dict(event='city_traffic_heavy', kind='bed', query='city traffic ambience busy street', dur=(30, 600)),
    dict(event='city_traffic_light', kind='bed', query='distant traffic ambience', dur=(30, 600)),
    dict(event='city_downtown_day', kind='bed', query='street ambience pedestrians traffic', dur=(30, 600)),
    dict(event='city_downtown_night', kind='bed', query='city night ambience', dur=(30, 600)),
    dict(event='city_crowd', kind='bed', query='crowd murmur outdoor walla', dur=(20, 600)),
    dict(event='city_plaza_fountain', kind='bed', query='fountain plaza ambience', dur=(20, 600)),
    dict(event='city_nightlife', kind='bed', query='bar outside people night', dur=(30, 600)),
    dict(event='city_mall', kind='bed', query='shopping mall ambience', dur=(30, 600)),
    dict(event='city_harbor', kind='bed', query='harbour ambience', dur=(30, 600)),
    dict(event='city_surf', kind='bed', query='waves beach surf', dur=(30, 600)),
    dict(event='city_highway', kind='bed', query='highway traffic', dur=(30, 600)),
    dict(event='city_rail_yard', kind='bed', query='train station ambience', dur=(30, 600)),
    dict(event='city_airport', kind='bed', query='airport tarmac', dur=(30, 600)),
    dict(event='city_industrial', kind='bed', query='factory ambience', dur=(30, 600)),
    dict(event='city_suburb_day', kind='bed', query='suburban neighborhood ambience birds', dur=(30, 600)),
    dict(event='city_suburb_night', kind='bed', query='suburb night crickets', dur=(30, 600)),
    dict(event='city_farm', kind='bed', query='farm ambience', dur=(30, 600)),
    dict(event='city_countryside', kind='bed', query='countryside meadow birds wind', dur=(30, 600)),
    dict(event='city_park', kind='bed', query='city park ambience birds', dur=(30, 600)),
    dict(event='city_tropical_night', kind='bed', query='tropical night insects frogs', dur=(30, 600)),
    dict(event='city_desert_wind', kind='bed', query='desert wind', dur=(30, 600)),
    dict(event='city_winter_wind', kind='bed', query='cold winter wind', dur=(30, 600)),
    dict(event='city_rain_street', kind='bed', query='rain city street', dur=(30, 600)),
    dict(event='city_ski_village', kind='bed', query='ski slope', dur=(30, 600)),
    dict(event='city_campus', kind='bed', query='university campus ambience students', dur=(30, 600)),
    # Spots
    dict(event='city_car_horn', kind='spot', query='car horn honk', dur=(0.3, 10)),
    dict(event='city_siren', kind='spot', query='siren passing ambulance', dur=(4, 30)),
    dict(event='city_bus_brakes', kind='spot', query='bus brakes air', dur=(1, 15)),
    dict(event='city_motorcycle', kind='spot', query='motorcycle pass by', dur=(2, 20)),
    dict(event='city_pigeons', kind='spot', query='pigeons', dur=(1, 20)),
    dict(event='city_gulls', kind='spot', query='seagull call', dur=(1, 20)),
    dict(event='city_foghorn', kind='spot', query='foghorn', dur=(2, 30)),
    dict(event='city_ship_horn', kind='spot', query='ship horn', dur=(2, 30)),
    dict(event='city_train_horn', kind='spot', query='train horn distant', dur=(2, 30)),
    dict(event='city_freight_clank', kind='spot', query='railway wagons', dur=(1, 30)),
    dict(event='city_jet', kind='spot', query='jet airplane flyover', dur=(5, 60)),
    dict(event='city_helicopter', kind='spot', query='helicopter flyby', dur=(5, 60)),
    dict(event='city_dog_bark', kind='spot', query='dog barking distant', dur=(1, 20)),
    dict(event='city_lawnmower', kind='spot', query='lawn mower', dur=(5, 60)),
    dict(event='city_kids_playing', kind='spot', query='children playing playground', dur=(5, 60)),
    dict(event='city_church_bells', kind='spot', query='church bells ringing', dur=(5, 60)),
    dict(event='city_jackhammer', kind='spot', query='jackhammer construction', dur=(2, 30)),
    dict(event='city_reverse_beep', kind='spot', query='truck reversing beep', dur=(2, 30)),
    dict(event='city_rooster', kind='spot', query='rooster crowing', dur=(1, 20)),
    dict(event='city_cows', kind='spot', query='cow moo', dur=(1, 20)),
    dict(event='city_tractor', kind='spot', query='tractor passing', dur=(5, 60)),
    dict(event='city_snowplow', kind='spot', query='snow plow scraping', dur=(3, 60)),
    dict(event='city_wind_chimes', kind='spot', query='wind chimes', dur=(3, 60)),
]

# Chosen Freesound ids (and where to take the sound from), set after reviewing --search.
# event: (freesound id, start seconds, length seconds)
PICKS = {
    # beds: (id, start, loop length)
    'city_traffic_heavy': (36734, 20, 40),     # citystreet3: binaural city street
    'city_traffic_light': (330427, 20, 40),    # Downtown LA late night, semi-distant traffic
    'city_downtown_day': (639703, 10, 40),     # Times Square, crowd and traffic
    'city_downtown_night': (237329, 5, 40),    # night city atmosphere
    'city_crowd': (634880, 0, 27),             # generic exterior walla
    'city_plaza_fountain': (784461, 20, 40),   # Madrid plaza, walla and distant fountain
    'city_nightlife': (690323, 30, 40),        # village bar at night
    'city_mall': (316781, 15, 40),             # shopping mall
    'city_harbor': (182612, 20, 40),           # small harbour
    'city_surf': (241824, 30, 40),             # waves
    'city_highway': (17924, 10, 40),           # urban highway
    'city_rail_yard': (260192, 20, 40),        # NYC street under an elevated train
    'city_airport': (465440, 0, 32),           # runway with airplane
    'city_industrial': (393398, 10, 40),       # factory machinery
    'city_suburb_day': (614273, 30, 40),       # spring day, suburb
    'city_suburb_night': (195969, 60, 40),     # back yard at night, crickets
    'city_farm': (488064, 2, 40),              # farm ambience
    'city_countryside': (731819, 20, 40),      # French countryside field
    'city_park': (563547, 10, 40),             # European city park, birds, light wind
    'city_tropical_night': (615001, 10, 40),   # frogs and insects at night
    'city_desert_wind': (156414, 10, 40),      # wind in cactus spines, Atacama
    'city_winter_wind': (454365, 10, 40),      # gusty cold winter wind
    'city_rain_street': (380651, 10, 40),      # light rain on a street
    'city_ski_village': (720302, 10, 40),      # ski slope, skiers
    'city_campus': (366097, 5, 40),            # campus, students outdoors
    # spots: (id, start, max length)
    'city_car_horn': (182474, 0, 5),
    'city_siren': (469363, 4, 16),
    'city_bus_brakes': (801435, 0, 3),
    'city_motorcycle': (484486, 0, 14),
    'city_pigeons': (616623, 0, 8),
    'city_gulls': (532092, 0, 8),
    'city_foghorn': (99630, 0, 8),
    'city_ship_horn': (636075, 0, 6),
    'city_train_horn': (591873, 0, 12),
    'city_freight_clank': (434710, 0, 8),
    'city_jet': (648468, 0, 20),
    'city_helicopter': (546805, 5, 20),
    'city_dog_bark': (54545, 0, 8),
    'city_lawnmower': (245790, 5, 15),
    'city_kids_playing': (84359, 0, 15),
    'city_church_bells': (252789, 0, 15),
    'city_jackhammer': (453393, 0, 8),
    'city_reverse_beep': (882933, 0, 6),
    'city_rooster': (435508, 0, 3),
    'city_cows': (163727, 0, 10),
    'city_tractor': (460442, 0, 15),
    'city_snowplow': (635742, 10, 20),
    'city_wind_chimes': (437335, 0, 15),
}

BED_LENGTH = 40.0       # seconds in a bed loop
BED_CROSSFADE = 3.0     # seconds folded from the end into the start so the loop is seamless
BED_RMS_DB = -26.0      # bed loudness; DS mixes several, so they sit low
SPOT_RMS_DB = -20.0
SPOT_PEAK_DB = -1.0
SPOT_MAX = 20.0


def api_key():
    k = os.environ.get('FREESOUND_API_KEY')
    if not k:
        p = os.path.join(os.path.expanduser('~'), '.config', 'csm', 'freesound_api_key')
        with open(p, encoding='utf-8') as f:
            k = f.read().strip()
    return k


def get_json(path, params):
    params = dict(params)
    params['token'] = api_key()
    url = API + path + '?' + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={'User-Agent': UA})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read().decode('utf-8'))


def download(url, dest):
    req = urllib.request.Request(url, headers={'User-Agent': UA})
    with urllib.request.urlopen(req, timeout=120) as r, open(dest, 'wb') as f:
        f.write(r.read())


FIELDS = 'id,name,username,license,duration,avg_rating,num_ratings,num_downloads,tags,previews,url'


def search(entry, n=8):
    lo, hi = entry['dur']
    res = get_json('/search/text/', {
        'query': entry['query'],
        'filter': 'license:"Creative Commons 0" duration:[%s TO %s]' % (lo, hi),
        'sort': 'downloads_desc', 'page_size': n, 'fields': FIELDS})
    return res.get('results', [])


def decode(path, channels):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-f', 'f32le', '-ac', str(channels),
                          '-ar', str(RATE), '-'], check=True, capture_output=True).stdout
    a = np.frombuffer(raw, dtype=np.float32)
    return a.reshape(-1, channels).copy()


def encode(samples, dest, quality):
    samples = np.clip(samples, -1, 1).astype(np.float32)
    ch = samples.shape[1]
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ac', str(ch), '-ar', str(RATE),
                    '-i', '-', '-c:a', 'libvorbis', '-q:a', str(quality), dest],
                   input=samples.tobytes(), check=True)


def rms_db(a):
    return 20 * np.log10(max(1e-9, float(np.sqrt(np.mean(a ** 2)))))


def gain_to(a, target_db):
    return a * (10 ** ((target_db - rms_db(a)) / 20))


def make_bed(src, start, length):
    a = decode(src, 2)
    s = int(start * RATE)
    n = int(length * RATE)
    x = int(BED_CROSSFADE * RATE)
    if len(a) < s + n + x:
        s = max(0, len(a) - n - x)
        n = min(n, len(a) - x - s)
    seg = a[s:s + n + x]
    loop = seg[:n].copy()
    ramp = np.linspace(0, 1, x, dtype=np.float32)[:, None]
    # The tail past the loop point fades out over the loop's first seconds, which fade in:
    # playing the loop end-to-start then continues exactly as the source did.
    loop[:x] = seg[:x] * ramp + seg[n:n + x] * (1 - ramp)
    return gain_to(loop, BED_RMS_DB)


def make_spot(src, start, length):
    a = decode(src, 1)
    s = int(start * RATE)
    a = a[s:s + int(min(length, SPOT_MAX) * RATE)]
    # trim leading/trailing near-silence
    env = np.abs(a[:, 0])
    thresh = max(1e-4, env.max() * 0.02)
    idx = np.where(env > thresh)[0]
    if len(idx):
        a = a[max(0, idx[0] - int(0.02 * RATE)):min(len(a), idx[-1] + int(0.25 * RATE))]
    a = gain_to(a, SPOT_RMS_DB)
    peak = np.abs(a).max()
    limit = 10 ** (SPOT_PEAK_DB / 20)
    if peak > limit:
        a *= limit / peak
    f_in, f_out = int(0.01 * RATE), int(0.3 * RATE)
    a[:f_in] *= np.linspace(0, 1, f_in, dtype=np.float32)[:, None]
    a[-f_out:] *= np.linspace(1, 0, min(f_out, len(a)), dtype=np.float32)[:, None]
    return a


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    ap.add_argument('--search', action='store_true', help='list CC0 candidates instead of fetching')
    ap.add_argument('events', nargs='*')
    args = ap.parse_args()
    by_event = {e['event']: e for e in CATALOG}
    events = args.events or [e['event'] for e in CATALOG]
    for ev in events:
        if ev not in by_event:
            sys.exit('unknown event ' + ev)

    os.makedirs(CACHE, exist_ok=True)
    if args.search:
        out = {}
        for ev in events:
            res = search(by_event[ev])
            out[ev] = res
            print('== %s (%s: %s)' % (ev, by_event[ev]['kind'], by_event[ev]['query']))
            for r in res:
                print('  %7d  %5.1fs  dl %-6d rating %.1f (%d)  %s | %s' % (
                    r['id'], r['duration'], r['num_downloads'], r['avg_rating'], r['num_ratings'],
                    r['name'][:60], ','.join(r['tags'][:8])))
        with open(os.path.join(CACHE, 'candidates.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(out, f, indent=1)
        return 0

    os.makedirs(OUT_DIR, exist_ok=True)
    credits = {}
    if os.path.exists(os.path.join(CACHE, 'credits.json')):
        with open(os.path.join(CACHE, 'credits.json'), encoding='utf-8') as f:
            credits = json.load(f)
    for ev in events:
        if ev not in PICKS:
            print('skip %s: no pick yet' % ev)
            continue
        sid, start, length = PICKS[ev]
        info = get_json('/sounds/%d/' % sid, {'fields': FIELDS})
        if CC0 not in info['license']:
            sys.exit('%s: Freesound %d is %s, not CC0; refusing' % (ev, sid, info['license']))
        src = os.path.join(CACHE, '%d.ogg' % sid)
        if not os.path.exists(src):
            download(info['previews']['preview-hq-ogg'], src)
        kind = by_event[ev]['kind']
        samples = make_bed(src, start, length) if kind == 'bed' else make_spot(src, start, length)
        encode(samples, os.path.join(OUT_DIR, ev + '.ogg'), 2 if kind == 'bed' else 3)
        credits[ev] = dict(id=sid, name=info['name'], author=info['username'], url=info['url'],
                           license=info['license'])
        print('%-22s <- %d %s by %s (%.1fs)' % (ev, sid, info['name'][:40], info['username'],
                                               len(samples) / RATE))
    with open(os.path.join(CACHE, 'credits.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(credits, f, indent=1, sort_keys=True)

    # sounds.json: every catalogue event that has an OGG
    sj = {}
    for e in CATALOG:
        if os.path.exists(os.path.join(OUT_DIR, e['event'] + '.ogg')):
            sj[e['event']] = {'category': 'ambient', 'sounds': [
                {'name': 'csm:biomes/' + e['event'], 'stream': e['kind'] == 'bed'}]}
    with open(SOUNDS_JSON, 'w', encoding='utf-8', newline='\n') as f:
        f.write(json.dumps(sj, indent=2) + '\n')
    json.loads(open(SOUNDS_JSON, encoding='utf-8').read())

    lines = ['# CSM: Biomes sound credits', '',
             'Every sound below is a recording from [Freesound](https://freesound.org) released under',
             '[Creative Commons 0](https://creativecommons.org/publicdomain/zero/1.0/) (public domain),',
             'trimmed, looped and levelled for CSM by `dev-env-utils/scripts/fetch_city_sounds.py`.',
             'CC0 asks for no credit; it is given anyway, with thanks.', '',
             '| Sound event | Source | Author |', '|---|---|---|']
    for e in CATALOG:
        c = credits.get(e['event'])
        if c and os.path.exists(os.path.join(OUT_DIR, e['event'] + '.ogg')):
            lines.append('| `csm:%s` | [%s](%s) (Freesound %d) | %s |' % (
                e['event'], c['name'].replace('|', '/'), c['url'], c['id'], c['author']))
    with open(CREDITS, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(lines) + '\n')
    return 0


if __name__ == '__main__':
    sys.exit(main())
