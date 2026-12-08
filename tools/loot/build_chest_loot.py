"""Chest loot the pack adds to every chest, and the Silent Gear swap for loot gear. Edit the settings below and re-run.

  py -3 tools/loot/build_chest_loot.py <researchenchanting jar>

Writes into pack/kubejs/data:
  emp_engines/loot_table/blueprints/chest.json     rolled into every chest: a BLUEPRINT_CHANCE chance of one
                                                   blueprint, a gun blueprint or a focus by GUN_WEIGHT : FOCUS_WEIGHT
  emp_engines/loot_table/blueprints/focus.json     a Research Focus that already holds one enchantment at level 1 up to
                                                   FOCUS_MAX_LEVEL, one entry per focus line and level, all as likely.
                                                   Foci come from the Research Enchanting jar, then the pack's own
                                                   (pack/kubejs/data/*/research_enchanting/focus), which win
  emp_engines/loot_modifiers/chest_blueprints.json adds chest.json to every chest (condition emp_engines:chest_loot)
  emp_engines/loot_modifiers/silent_gear_swap.json loot tools, weapons and armour become Silent Gear's (SWAPS)
  neoforge/loot_modifiers/global_loot_modifiers.json  the pack's list of loot modifiers
The gun blueprint table (blueprints/guns.json) is written by tools/guns/build_guns.py.
"""
import json
import re
import sys
import zipfile
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / 'pack/kubejs/data'
NS = 'emp_engines'

BLUEPRINT_CHANCE = 0.10
GUN_WEIGHT, FOCUS_WEIGHT = 70, 30
FOCUS_MAX_LEVEL = 2

# item tag -> the Silent Gear item it becomes; first match wins. The material comes from what the original is
# repaired with (see SilentGearSwapModifier in the emp_engines mod)
SWAPS = [
    ('c:tools/knife', 'silentgear:knife'),
    ('minecraft:swords', 'silentgear:sword'),
    ('minecraft:pickaxes', 'silentgear:pickaxe'),
    ('minecraft:axes', 'silentgear:axe'),
    ('minecraft:shovels', 'silentgear:shovel'),
    ('minecraft:hoes', 'silentgear:hoe'),
    ('minecraft:head_armor', 'silentgear:helmet'),
    ('minecraft:chest_armor', 'silentgear:chestplate'),
    ('minecraft:leg_armor', 'silentgear:leggings'),
    ('minecraft:foot_armor', 'silentgear:boots'),
]
ROD_MATERIAL = 'silentgear:wood'

FOCUS_RE = re.compile(r'^data/([^/]+)/research_enchanting/focus/(.+)\.json$')


def write(rel, obj):
    p = DATA / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + '\n', newline='\n')


def foci(jar):
    found = {}
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            m = FOCUS_RE.match(n)
            if m:
                found[f'{m[1]}:{m[2]}'] = json.loads(z.read(n))
    for p in DATA.glob('*/research_enchanting/focus/**/*.json'):
        rel = p.relative_to(DATA).as_posix()
        m = FOCUS_RE.match('data/' + rel)
        if m:
            found[f'{m[1]}:{m[2]}'] = json.loads(p.read_text())
    return found


def main(jar):
    entries = []
    for focus, f in sorted(foci(jar).items()):
        for line in f.get('lines', []):
            for level in range(1, min(FOCUS_MAX_LEVEL, line.get('max_level', 1)) + 1):
                entries.append({'type': 'minecraft:item', 'name': 'researchenchanting:research_focus',
                                'functions': [{'function': 'minecraft:set_components', 'components': {
                                    'researchenchanting:research': {'focus': focus, 'enchantment': line['enchantment'],
                                                                    'level': level}}}]})
    write(f'{NS}/loot_table/blueprints/focus.json', {'type': 'minecraft:chest', 'pools': [{'rolls': 1, 'entries': entries}]})
    write(f'{NS}/loot_table/blueprints/chest.json', {'type': 'minecraft:chest', 'pools': [{
        'rolls': 1,
        'conditions': [{'condition': 'minecraft:random_chance', 'chance': BLUEPRINT_CHANCE}],
        'entries': [{'type': 'minecraft:loot_table', 'value': f'{NS}:blueprints/guns', 'weight': GUN_WEIGHT},
                    {'type': 'minecraft:loot_table', 'value': f'{NS}:blueprints/focus', 'weight': FOCUS_WEIGHT}]}]})
    write(f'{NS}/loot_modifiers/chest_blueprints.json', {
        'type': 'neoforge:add_table', 'conditions': [{'condition': f'{NS}:chest_loot'}], 'table': f'{NS}:blueprints/chest'})
    write(f'{NS}/loot_modifiers/silent_gear_swap.json', {
        'type': f'{NS}:silent_gear_swap', 'conditions': [],
        'swaps': [{'tag': t, 'gear': g} for t, g in SWAPS], 'rod_material': ROD_MATERIAL})
    write('neoforge/loot_modifiers/global_loot_modifiers.json', {
        'replace': False, 'entries': [f'{NS}:chest_blueprints', f'{NS}:silent_gear_swap']})
    print(f'{len(entries)} focus entries (levels 1-{FOCUS_MAX_LEVEL}), blueprints in {BLUEPRINT_CHANCE:.0%} of chests '
          f'({GUN_WEIGHT}/{FOCUS_WEIGHT} gun/focus), {len(SWAPS)} gear swaps')


if __name__ == '__main__':
    main(sys.argv[1])
