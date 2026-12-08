#!/usr/bin/env python3
"""How often modded structures spawn: all of them at OVERALL, and the ones on or in water at WATER on top of that.

    python tools/worldgen/build_water_structures.py [<mods folder>]   (default: mod-files/mods)

Every structure set from a mod (read from the jars) spawns OVERALL as often as its mod made it, except the namespaces
in SKIP and the sets in SKIP_SETS. Structures listed in WATER spawn a further WATER_FACTOR as often:
- a set of water structures only keeps its placement, thinned by OVERALL * WATER_FACTOR;
- a set that mixes them with land structures (Trek's groups) loses them, and they move to a set of their own under
  emp_engines:water/..., placed like the original (same spacing and separation, new salt). They can't just be weighted
  down inside the mixed set: in an ocean the land structures fail to place, so the game would still pick a water one.
Thinning: a minecraft:random_spread set gets its frequency multiplied. Other placement types (YUNG's, Supplementaries')
may not read a frequency, so their spacing and separation are stretched instead (the same density drop: spacing x 1/sqrt).
Overrides go to pack/kubejs/data/<mod>/worldgen/structure_set/. Re-run after a mod update.
"""
import glob
import json
import math
import os
import sys
import zipfile
import zlib

OVERALL = 0.7
WATER_FACTOR = 0.5

# left alone: the pack's own structures (sky islands, dungeons)
SKIP = {'minecraft', 'emp_engines'}
# left alone: mineshafts the pack tunes by hand (pack/kubejs/data/mmr), and Loconautics' rail grid, which only
# works as an unbroken grid
SKIP_SETS = {'loconautics:rail_grid'} | {f'mmr:{n}' for n in (
    'mineshaft', 'dark_oak_mineshaft', 'desert_mineshaft', 'snowy_mineshaft', 'mesa_mineshaft', 'jungle_mineshaft',
    'nether_mineshaft', 'deep_dark_mineshaft', 'mushroom_mineshaft')}

# Structures that spawn on or in water: oceans, rivers, swamps (not beaches, shores or land)
WATER = [
    'supplementaries:galleon',                              # ocean
    'cr_aero_structures:boat',                              # ocean
    'wabi_sabi_structures:river_boat',                      # rivers
    'wabi_sabi_structures:sunken_steamboat',                # mangrove swamp
    'wabi_sabi_structures:marine_observation_hub',          # deep cold ocean
    'wabi_sabi_structures:ice_shanty',                      # frozen river
    'trek:overworld/medium/offshore_platform_pillager',     # ocean
    'trek:overworld/medium/ship_pillager',                  # ocean
    'trek:overworld/medium/underwater_sword',               # ocean
    'trek:overworld/rare/cottage_island',                   # ocean
    'trek:overworld/rare/tower_island',                     # ocean
    'trek:overworld/rare/villager_island',                  # ocean
    'trek:overworld/rare/mushroom_island',                  # deep ocean
    'trek:overworld/rare/sleepy_island',                    # warm ocean
    'trek:overworld/very_rare/coves',                       # deep ocean
    'trek:overworld/very_rare/floating_farm_large',         # warm ocean
]

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'pack', 'kubejs', 'data')


def write(ns, path, obj):
    p = os.path.join(OUT, ns, 'worldgen', 'structure_set', path + '.json')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')
    return f'{ns}:{path}'


def thinned(placement, factor):
    p = dict(placement)
    if p['type'] in ('minecraft:random_spread', 'random_spread'):
        p['frequency'] = round(p.get('frequency', 1.0) * factor, 4)
        p.setdefault('frequency_reduction_method', 'default')
    elif 'spacing' in p:
        stretch = 1 / math.sqrt(factor)
        p['spacing'] = max(p['spacing'] + 1, round(p['spacing'] * stretch))
        p['separation'] = min(p['spacing'] - 1, round(p.get('separation', 0) * stretch))
    else:
        return None
    return p


def main(mods):
    water = set(WATER)
    found, done, skipped = set(), [], []
    for jar in sorted(glob.glob(os.path.join(mods, '*.jar'))):
        z = zipfile.ZipFile(jar)
        for n in z.namelist():
            parts = n.split('/')
            if len(parts) < 5 or parts[0] != 'data' or parts[2:4] != ['worldgen', 'structure_set'] or not n.endswith('.json'):
                continue
            ns, path = parts[1], '/'.join(parts[4:])[:-5]
            if ns in SKIP or f'{ns}:{path}' in SKIP_SETS:
                continue
            d = json.loads(z.read(n))
            structs = d.get('structures', [])
            if not structs:
                continue
            wet = [s for s in structs if s['structure'] in water]
            dry = [s for s in structs if s['structure'] not in water]
            found.update(s['structure'] for s in wet)
            if dry:
                p = thinned(d['placement'], OVERALL)
                if p is None:
                    skipped.append(f'{ns}:{path}')
                    continue
                done.append(write(ns, path, {**d, 'structures': dry, 'placement': p}))
            if wet and not dry:
                done.append(write(ns, path, {**d, 'placement': thinned(d['placement'], OVERALL * WATER_FACTOR)}))
            elif wet:
                own = dict(d['placement'])
                own['salt'] = zlib.crc32(f'emp_engines:water/{ns}/{path}'.encode()) & 0x7FFFFFFF
                done.append(write('emp_engines', f'water/{ns}/{path}',
                                  {'structures': wet, 'placement': thinned(own, OVERALL * WATER_FACTOR)}))
    for s in sorted(water - found):
        print('not found in any structure set (mod missing?):', s)
    for s in skipped:
        print('left alone (placement type has no spacing or frequency):', s)
    print(f'{len(done)} structure sets written: modded structures at {OVERALL:g}x, '
          f'{len(found)} water structures at {OVERALL * WATER_FACTOR:g}x')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'mod-files', 'mods'))
