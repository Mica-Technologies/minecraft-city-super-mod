"""Generate the CSM: Biomes table: every climate x location city biome, from one Python table.

A city biome is a climate (how warm, how wet, what the plants and water look like) paired with
a location (how built-up it is, what lives there, what it sounds like). The tables below are the
one source of truth. The script writes:

  modules/biomes/src/main/java/com/micatechnologies/minecraft/csm/biomes/CityBiomeTable.java
      every biome's registry path, display name, climate, location, temperature, rainfall,
      precipitation, grass/foliage/water/sky colours, mob-spawn class and dictionary types
  modules/biomes/src/main/resources/assets/csm_biomes/dsurround/manifest.json
  modules/biomes/src/main/resources/assets/csm_biomes/dsurround/data/csm_biomes.json
      the Dynamic Surroundings rules: one entry per biome, matched by display name, with
      soundReset (so DS's own plains/forest rules never leak in), the soundscape and the fog

    py -3 dev-env-utils/scripts/gen_city_biomes.py            # write everything
    py -3 dev-env-utils/scripts/gen_city_biomes.py --check    # write nothing, exit 1 on drift
    py -3 dev-env-utils/scripts/gen_city_biomes.py --list     # print the biome names (for docs)

Adding a location or climate: add a row below, re-run, build. The display name is what Dynamic
Surroundings matches on, so renaming a biome means re-running this script, never hand-editing the
JSON. Registry paths are what saved worlds store: never rename one that has shipped.
"""

import argparse
import colorsys
import json
import os
import sys

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MODULE = os.path.join(REPO, 'modules', 'biomes', 'src', 'main')
JAVA_OUT = os.path.join(MODULE, 'java', 'com', 'micatechnologies', 'minecraft', 'csm', 'biomes',
                        'CityBiomeTable.java')
DS_DIR = os.path.join(MODULE, 'resources', 'assets', 'csm_biomes', 'dsurround')
DS_MANIFEST = os.path.join(DS_DIR, 'manifest.json')
DS_DATA = os.path.join(DS_DIR, 'data', 'csm_biomes.json')

# ---------------------------------------------------------------------------------------------
# Climates. temp feeds vanilla rain/snow (snow below 0.15) and HVAC's outdoor baseline
# (tempF = temp * 90 - 4); keep it at or under 1.3 and never in Forge's forbidden 0.1..0.2.
# precip: 'rain' | 'snow' | 'none'. Colours are 0xRRGGBB.
# ---------------------------------------------------------------------------------------------
CLIMATES = [
    dict(id='tropical', name='Tropical', temp=0.95, rain=0.90, precip='rain',
         grass=0x59C93C, foliage=0x30BB0B, water=0x2FC3C8, sky=0x6FB8FF,
         types=['HOT', 'WET', 'LUSH'], fog=(200, 225, 235)),
    dict(id='seasonal', name='Seasonal', temp=0.70, rain=0.60, precip='rain',
         grass=0x91BD59, foliage=0x77AB2F, water=0x3F76E4, sky=0x7BA4FF,
         types=[], fog=(190, 200, 215)),
    dict(id='winter', name='Winter', temp=0.05, rain=0.50, precip='snow',
         grass=0x80B497, foliage=0x60A17B, water=0x3D57D6, sky=0x8BB0E8,
         types=['COLD', 'SNOWY'], fog=(215, 225, 235)),
    dict(id='desert', name='Desert', temp=1.20, rain=0.05, precip='none',
         grass=0xBFB755, foliage=0xAEA42A, water=0x32A598, sky=0xA6C8F2,
         types=['HOT', 'DRY', 'SANDY'], fog=(235, 220, 190)),
    dict(id='coastal', name='Coastal', temp=0.80, rain=0.40, precip='rain',
         grass=0x9BAE5E, foliage=0x7E9A3F, water=0x1E5FC9, sky=0x74A9FF,
         types=['DRY'], fog=(205, 215, 225)),
    dict(id='northern', name='Northern', temp=0.50, rain=0.95, precip='rain',
         grass=0x5F8F4A, foliage=0x4A7A35, water=0x3B6670, sky=0x9AA9BC,
         types=['WET', 'CONIFEROUS'], fog=(170, 178, 185)),
]

# ---------------------------------------------------------------------------------------------
# Locations. urban: 0 (open land) .. 1 (downtown core) greys and darkens plants and adds haze.
# tint: (target colour, strength) blended in after the urban shift (straw farmland, lush parks).
# animals: farm animals spawn (D12; no location ever spawns hostiles). water: harbour/beach.
# climates: None = every climate, else the allowed set (D11). rename: per-climate (id, name).
# sound: the soundscape preset (SOUNDSCAPES below).
# ---------------------------------------------------------------------------------------------
STRAW = 0xC9BC6A
LUSH = 0x3FA034
EVERY = None

LOCATIONS = [
    # The core
    dict(id='downtown', name='Downtown', urban=1.0, sound='core'),
    dict(id='financial_district', name='Financial District', urban=1.0, sound='core'),
    dict(id='midtown', name='Midtown', urban=0.9, sound='core'),
    dict(id='old_town', name='Old Town', urban=0.75, sound='old_town'),
    dict(id='civic_center', name='Civic Center', urban=0.7, sound='plaza'),
    dict(id='entertainment_district', name='Entertainment District', urban=0.85, sound='plaza'),
    dict(id='nightlife_strip', name='Nightlife Strip', urban=0.85, sound='core'),
    dict(id='chinatown', name='Chinatown', urban=0.85, sound='core'),
    # Commercial
    dict(id='main_street', name='Main Street', urban=0.6, sound='main_street'),
    dict(id='shopping_mall', name='Shopping Mall', urban=0.7, sound='retail'),
    dict(id='commercial_strip', name='Commercial Strip', urban=0.65, sound='retail'),
    # Residential, from dense to sparse
    dict(id='inner_city', name='Inner-City Apartments', urban=0.8, sound='inner_city'),
    dict(id='rowhouses', name='Rowhouse Streets', urban=0.6, sound='residential'),
    dict(id='side_streets', name='Quiet Side Streets', urban=0.45, sound='residential'),
    dict(id='suburban', name='Suburban', urban=0.3, tint=(LUSH, 0.15), sound='suburban'),
    dict(id='gated_community', name='Gated Community', urban=0.25, tint=(LUSH, 0.25),
         sound='suburban'),
    dict(id='hillside_estates', name='Hillside Estates', urban=0.15, tint=(LUSH, 0.2),
         sound='estates'),
    dict(id='mobile_home_park', name='Mobile Home Park', urban=0.35, tint=(STRAW, 0.15),
         sound='suburban'),
    dict(id='exurban', name='Exurban', urban=0.1, tint=(STRAW, 0.1), animals=True,
         sound='exurban'),
    # Institutional
    dict(id='university', name='University Campus', urban=0.4, tint=(LUSH, 0.2), sound='campus'),
    dict(id='medical_center', name='Medical Center', urban=0.75, sound='core'),
    # Water
    dict(id='waterfront', name='Waterfront', urban=0.65, water=True, sound='harbor'),
    dict(id='beach', name='Beach', urban=0.2, water=True, sound='beach',
         rename={'winter': ('lakeshore', 'Lakeshore'), 'northern': ('lakeshore', 'Lakeshore')}),
    dict(id='marina', name='Marina', urban=0.4, water=True, sound='harbor'),
    # Industrial and transport
    dict(id='industrial', name='Industrial', urban=0.9, sound='industrial'),
    dict(id='warehouse_district', name='Warehouse District', urban=0.8, sound='industrial'),
    dict(id='rail_yard', name='Rail Yard', urban=0.8, sound='industrial'),
    dict(id='airport', name='Airport', urban=0.6, sound='airport'),
    dict(id='highway_corridor', name='Highway Corridor', urban=0.6, sound='highway'),
    dict(id='truck_stop', name='Truck Stop', urban=0.5, sound='highway'),
    # Open land
    dict(id='park', name='City Park', urban=0.0, tint=(LUSH, 0.3), animals=True,
         sound='park'),
    dict(id='farmland', name='Farmland', urban=0.0, tint=(STRAW, 0.35), animals=True,
         sound='farm'),
    dict(id='orchard_ranch', name='Orchard & Ranch', urban=0.0, tint=(STRAW, 0.15), animals=True,
         sound='farm'),
    dict(id='vineyard', name='Vineyard', urban=0.0, tint=(STRAW, 0.2), sound='countryside',
         climates={'tropical', 'seasonal', 'desert', 'coastal', 'northern'}),
    dict(id='ski_village', name='Ski Village', urban=0.4, sound='ski',
         climates={'winter', 'northern'}),
]

# Grey the city fades plants toward, and the haze it adds (DS fog, density per unit urban).
URBAN_GREY = 0x8C9080
URBAN_FOG_DENSITY = 0.06

# ---------------------------------------------------------------------------------------------
# Soundscapes. Until the CC0 city recordings land (Phase 4/5 of the plan), each preset uses
# Dynamic Surroundings' own sounds so a city biome is at least never full of bison and wolves.
# Each layer: (sound, conditions, extra keys). Climate layers are added on top.
# ---------------------------------------------------------------------------------------------
DAY = 'weather.isNotRaining && diurnal.isDay'
NIGHT = 'weather.isNotRaining && diurnal.isNight'
WARM = '!weather.canWaterFreeze'

SOUNDSCAPES = {
    'core': [],
    'old_town': [('dsurround:bird', DAY, dict(soundType='spot', weight=3))],
    'plaza': [('dsurround:bird', DAY, dict(soundType='spot', weight=4))],
    'main_street': [('dsurround:bird', DAY, dict(soundType='spot', weight=5))],
    'retail': [],
    'inner_city': [('dsurround:village.dogbark', 'weather.isNotRaining && !player.isInside',
                    dict(soundType='periodic', repeatDelay=1200, repeatDelayRandom=2400))],
    'residential': [('dsurround:crickets', NIGHT + ' && ' + WARM, dict(volume=0.4)),
                    ('dsurround:bird', DAY, dict(soundType='spot', weight=6))],
    'suburban': [('dsurround:plains', DAY + ' && ' + WARM, dict(volume=0.5)),
                 ('dsurround:crickets', NIGHT + ' && ' + WARM, dict(volume=0.7)),
                 ('dsurround:bird', DAY, dict(soundType='spot', weight=8)),
                 ('dsurround:village.dogbark', 'weather.isNotRaining && !player.isInside',
                  dict(soundType='periodic', repeatDelay=600, repeatDelayRandom=1200))],
    'estates': [('dsurround:forest', DAY + ' && ' + WARM, dict(volume=0.5)),
                ('dsurround:crickets', NIGHT + ' && ' + WARM, dict(volume=0.7)),
                ('dsurround:bird', DAY, dict(soundType='spot', weight=8)),
                ('dsurround:owl', NIGHT, dict(soundType='spot', weight=3))],
    'exurban': [('dsurround:plains', DAY + ' && ' + WARM, {}),
                ('dsurround:crickets', NIGHT + ' && ' + WARM, {}),
                ('dsurround:village.dogbark', 'weather.isNotRaining && !player.isInside',
                 dict(soundType='periodic', repeatDelay=900, repeatDelayRandom=1800)),
                ('dsurround:village.rooster', 'weather.isNotRaining && diurnal.isSunrise',
                 dict(soundType='periodic', repeatDelay=100, repeatDelayRandom=100))],
    'campus': [('dsurround:bird', DAY, dict(soundType='spot', weight=8)),
               ('dsurround:crickets', NIGHT + ' && ' + WARM, dict(volume=0.4))],
    'harbor': [('dsurround:beach', '', dict(volume=0.4)),
               ('dsurround:seagulls', 'diurnal.isDay', dict(soundType='spot', weight=8))],
    'beach': [('dsurround:beach', '', {}),
              ('dsurround:seagulls', 'diurnal.isDay', dict(soundType='spot', weight=8))],
    'industrial': [],
    'airport': [('dsurround:wind', '', dict(volume=0.15))],
    'highway': [('dsurround:wind', '', dict(volume=0.12))],
    'park': [('dsurround:forest', DAY + ' && ' + WARM, dict(volume=0.7)),
             ('dsurround:crickets', NIGHT + ' && ' + WARM, {}),
             ('dsurround:bird', DAY, dict(soundType='spot', weight=10)),
             ('dsurround:woodpecker', DAY, dict(soundType='spot', weight=2)),
             ('dsurround:owl', NIGHT, dict(soundType='spot', weight=3))],
    'farm': [('dsurround:plains', DAY + ' && ' + WARM, {}),
             ('dsurround:crickets', NIGHT + ' && ' + WARM, {}),
             ('dsurround:village.rooster', 'weather.isNotRaining && diurnal.isSunrise',
              dict(soundType='periodic', repeatDelay=100, repeatDelayRandom=100)),
             ('dsurround:village.dogbark', 'weather.isNotRaining && !player.isInside',
              dict(soundType='periodic', repeatDelay=1200, repeatDelayRandom=2400)),
             ('dsurround:crow', DAY, dict(soundType='spot', weight=3))],
    'countryside': [('dsurround:plains', DAY + ' && ' + WARM, dict(volume=0.7)),
                    ('dsurround:crickets', NIGHT + ' && ' + WARM, {}),
                    ('dsurround:bird', DAY, dict(soundType='spot', weight=6))],
    'ski': [('dsurround:wind', '', dict(volume=0.35))],
}

CLIMATE_LAYERS = {
    'tropical': [('dsurround:jungle', NIGHT, dict(volume=0.25))],
    'desert': [('dsurround:desert.wind', '', dict(volume=0.12))],
    'winter': [('dsurround:wind', '', dict(volume=0.18))],
    'northern': [],
    'coastal': [],
    'seasonal': [],
}

# Locations quiet enough that the climate's ambient layer reads (not the dense core).
CLIMATE_LAYER_MAX_URBAN = 0.85


# ---------------------------------------------------------------------------------------------

def rgb(c):
    return (c >> 16) & 255, (c >> 8) & 255, c & 255


def pack(r, g, b):
    return (int(round(r)) << 16) | (int(round(g)) << 8) | int(round(b))


def blend(a, b, t):
    ar, ag, ab = rgb(a)
    br, bg, bb = rgb(b)
    return pack(ar + (br - ar) * t, ag + (bg - ag) * t, ab + (bb - ab) * t)


def plant_colour(base, loc):
    """A climate's plant colour shifted for a location: the city greys and darkens it, then a
    farm straw or park lushness tint is blended in."""
    urban = loc['urban']
    c = blend(base, URBAN_GREY, 0.35 * urban)
    h, l, s = colorsys.rgb_to_hls(*[v / 255 for v in rgb(c)])
    l *= 1.0 - 0.08 * urban
    c = pack(*[v * 255 for v in colorsys.hls_to_rgb(h, l, s)])
    if 'tint' in loc:
        target, strength = loc['tint']
        c = blend(c, target, strength)
    return c


def biomes():
    out = []
    for cl in CLIMATES:
        for loc in LOCATIONS:
            allowed = loc.get('climates')
            if allowed is not None and cl['id'] not in allowed:
                continue
            loc_id, loc_name = loc.get('rename', {}).get(cl['id'], (loc['id'], loc['name']))
            # CSMCITY on every city biome; one type per location (shared across climates, so a
            # Lakeshore is still CSMCITY_BEACH) and per climate, for `/csm biome set ... replace
            # #<type>` and for other mods. Then Forge's own climate types.
            types = (['CSMCITY', 'CSMCITY_' + loc['id'].upper(), 'CSMCLIMATE_' + cl['id'].upper()]
                     + cl['types'])
            if loc['urban'] == 0.0:
                types.append('PLAINS')
            if loc.get('water'):
                types.append('BEACH')
            out.append(dict(
                path='%s_city_%s' % (cl['id'], loc_id),
                name='%s City - %s' % (cl['name'], loc_name),
                climate=cl, location=loc, loc_id=loc_id,
                grass=plant_colour(cl['grass'], loc),
                foliage=plant_colour(cl['foliage'], loc),
                water=blend(cl['water'], 0x5A6A6A, 0.25 * loc['urban']),
                types=types,
            ))
    return out


def java_string(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'


def render_java(rows):
    lines = []
    for b in rows:
        cl, loc = b['climate'], b['location']
        lines.append(
            '      new CityBiomeSpec(%s, %s, %s, %s, %sf, %sf, Precipitation.%s, 0x%06X, 0x%06X, '
            '0x%06X, 0x%06X, %s, %s,\n          new String[]{%s}),' % (
                java_string(b['path']), java_string(b['name']), java_string(cl['id']),
                java_string(b['loc_id']), cl['temp'], cl['rain'], cl['precip'].upper(),
                b['grass'], b['foliage'], b['water'], cl['sky'],
                'true' if loc.get('animals') else 'false',
                'true' if loc.get('water') else 'false',
                ', '.join(java_string(t) for t in b['types'])))
    climate_ids = ', '.join(java_string(c['id']) for c in CLIMATES)
    return '''package com.micatechnologies.minecraft.csm.biomes;

import com.micatechnologies.minecraft.csm.biomes.CityBiomeSpec.Precipitation;

/**
 * Every CSM city biome. GENERATED by {@code dev-env-utils/scripts/gen_city_biomes.py}: edit the
 * tables there and re-run it, never this file (its {@code --check} fails the drift).
 *
 * @since 2026.12
 */
public final class CityBiomeTable {

  /** The climate ids, in table order. */
  public static final String[] CLIMATES = {%s};

  /** Every biome, climate by climate, each climate's locations in table order. */
  public static final CityBiomeSpec[] BIOMES = {
%s
  };

  private CityBiomeTable() {
  }
}
''' % (climate_ids, '\n'.join(lines))


def ds_sound(sound, cond, extra):
    d = {'sound': sound}
    if cond:
        d['conditions'] = cond
    d.update(extra)
    return d


def render_ds(rows):
    entries = []
    for b in rows:
        cl, loc = b['climate'], b['location']
        layers = list(SOUNDSCAPES[loc['sound']])
        if loc['urban'] <= CLIMATE_LAYER_MAX_URBAN:
            layers += CLIMATE_LAYERS[cl['id']]
        # Snow silences the warm-weather beds already (canWaterFreeze); a winter city adds wind.
        entry = {
            'conditions': "biome.name == '%s'" % b['name'],
            '_comment': 'CSM city biome %s' % b['path'],
            'soundReset': True,
            'dust': False,
            'aurora': False,
            'sounds': [ds_sound(*layer) for layer in layers],
        }
        density = round(URBAN_FOG_DENSITY * loc['urban'] + (0.04 if cl['id'] == 'northern' else 0),
                        3)
        if density > 0:
            entry['fog'] = True
            fog = blend(pack(*cl['fog']), URBAN_GREY, 0.3 * loc['urban'])
            entry['fogColor'] = '%d,%d,%d' % rgb(fog)
            entry['fogDensity'] = density
        entries.append(entry)
    return json.dumps({'biomes': entries}, indent='\t') + '\n'


MANIFEST = json.dumps({
    'version': 0,
    'name': 'CSM: Biomes',
    'author': 'Mica Technologies',
    'website': 'https://github.com/Mica-Technologies/minecraft-city-super-mod',
}, indent='\t') + '\n'


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    ap.add_argument('--check', action='store_true', help='write nothing; exit 1 on drift')
    ap.add_argument('--list', action='store_true', help='print every biome name and path')
    args = ap.parse_args()

    rows = biomes()
    paths = [b['path'] for b in rows]
    names = [b['name'] for b in rows]
    assert len(set(paths)) == len(paths), 'duplicate biome path'
    assert len(set(names)) == len(names), 'duplicate biome name'
    for c in CLIMATES:
        assert not (0.1 <= c['temp'] <= 0.2), c['id'] + ': Forge forbids temperatures 0.1-0.2'
        assert c['temp'] <= 1.3, c['id'] + ': too hot for the HVAC baseline'
    for loc in LOCATIONS:
        assert loc['sound'] in SOUNDSCAPES, loc['id']

    if args.list:
        for b in rows:
            print('%-45s %s' % (b['path'], b['name']))
        print('%d biomes' % len(rows))
        return 0

    outputs = {JAVA_OUT: render_java(rows), DS_MANIFEST: MANIFEST, DS_DATA: render_ds(rows)}
    json.loads(outputs[DS_DATA])
    stale = []
    for path, text in outputs.items():
        old = None
        if os.path.exists(path):
            with open(path, encoding='utf-8', newline='') as f:
                old = f.read().replace('\r\n', '\n')  # core.autocrlf checks out CRLF
        if old != text:
            stale.append(os.path.relpath(path, REPO))
            if not args.check:
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, 'w', encoding='utf-8', newline='\n') as f:
                    f.write(text)
    if args.check:
        if stale:
            print('out of date (re-run without --check):\n  ' + '\n  '.join(stale))
            return 1
        print('city biomes up to date (%d biomes)' % len(rows))
        return 0
    print('%d biomes; wrote %s' % (len(rows), ', '.join(stale) if stale else 'nothing (up to date)'))
    return 0


if __name__ == '__main__':
    sys.exit(main())
