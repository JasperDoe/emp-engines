"""Vic's Point Blank in the pack: gun classes, their research locks and where their blueprints are found.

Edit CLASSES (which guns are in which class, the stage that unlocks them, and how common its blueprint is next to
the others) and re-run. Everything else is generated into pack/kubejs/data:

  emp_engines/tags/item/guns/<class>.json              the class's guns (EMI folds them, see tools/emi)
  emp_engines/chapters/stages/guns_<class>.json        Chapters stage that locks crafting them (and hides them)
  emp_engines/expresearch/research/guns_<class>.json   the research that grants the stage; loot-only (config
                                                       research.lootOnlyCategories), so it isn't researched at a table
  emp_engines/expresearch/category/armory.json
  emp_engines/loot_table/blueprints/guns.json          one Researched Blueprint, its class picked by weight; how
                                                       often a chest rolls it is in tools/loot/build_chest_loot.py
  pointblank/recipe/<ammo>.json                        bullets: brass casing and lead (tags), plus Point Blank's powder

  py -3 tools/guns/build_guns.py <pointblank jar>
"""
import json
import sys
import zipfile
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / 'pack/kubejs/data'
NS = 'emp_engines'

# class: title, icon, research tree position, weight (how often its blueprint is picked over the others), guns
CLASSES = {
    'pistols': ('Pistols', 'glock17', (0, 0), 12,
                ['glock17', 'glock18', 'm9', 'm1911a1', 'p30l', 'usp45', 'tti_viper', 'deserteagle', 'rhino']),
    'smgs': ('Submachine Guns', 'mp5', (1, 0), 8,
             ['mp5', 'mp7', 'ump45', 'vector', 'p90', 'tmp', 'ro635', 'm950']),
    'shotguns': ('Shotguns', 'm870', (1, 1), 8,
                 ['m590', 'm870', 'spas12', 'm1014', 'aa12', 'citoricxs', 'hs12']),
    'rifles': ('Assault Rifles', 'm4a1', (2, 0), 6,
               ['m4a1', 'm4a1mod1', 'm4sopmodii', 'm16a1', 'hk416', 'scarl', 'xm7', 'g36c', 'g36k', 'aug', 'g41',
                'ak47', 'ak74', 'ak12', 'an94', 'ar57', 'star15', 'xm29']),
    'marksman': ('Marksman Rifles', 'mk14ebr', (2, 1), 5, ['sl8', 'mk14ebr', 'uar10', 'g3']),
    'lmgs': ('Machine Guns', 'm249', (3, 0), 4, ['aughbar', 'lamg', 'mk48', 'm249', 'm134minigun']),
    'snipers': ('Sniper Rifles', 'l96a1', (3, 1), 4, ['wa2000', 'xm3', 'c14', 'l96a1', 'ballista', 'gm6lynx']),
    'launchers': ('Launchers', 'smaw', (4, 0), 3, ['m32mgl', 'smaw', 'at4', 'javelin']),
}

# Bullets: Point Blank's recipes made of copper and gunpowder only. The copper becomes a brass casing plus the same
# count of lead (tags); counts and powder stay as Point Blank has them, the yield is multiplied by AMMO_YIELD.
CASING, BULLET = 'c:ingots/brass', 'c:ingots/lead'
AMMO_YIELD = 2


def bullet_recipes(jar):
    """{recipe path: json} for every Point Blank recipe that is only copper ingots and gunpowder."""
    out = {}
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            if not (n.startswith('data/pointblank/recipe/') and n.endswith('.json')):
                continue
            r = json.loads(z.read(n).decode('utf-8-sig'))
            items = {i.get('item') for i in r.get('ingredients', [])}
            if r.get('type') == 'pointblank:default' and items == {'minecraft:copper_ingot', 'minecraft:gunpowder'}:
                out[n[len('data/pointblank/recipe/'):-5]] = r
    return out


def write(rel, obj):
    p = DATA / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + '\n', newline='\n')


def main(jar):
    opt = lambda i: {'id': i, 'required': False}
    write(f'{NS}/expresearch/category/armory.json', {'title': 'Armory', 'icon': 'pointblank:glock17', 'order': 50})
    entries = []
    for cls, (title, icon, (x, y), weight, guns) in CLASSES.items():
        ids = [f'pointblank:{g}' for g in guns]
        stage = f'{NS}:guns_{cls}'
        write(f'{NS}/tags/item/guns/{cls}.json', {'values': [opt(i) for i in ids]})
        write(f'{NS}/chapters/stages/guns_{cls}.json', {
            'restrictions': {'preventCraft': True, 'hideInJei': True, 'preventPickup': False,
                             'dropFromInventory': False, 'preventTransfer': False},
            'items': ids, 'namespaces': []})
        write(f'{NS}/expresearch/research/guns_{cls}.json', {
            'category': f'{NS}:armory', 'title': title,
            'description': f'Lets your team build {title.lower()} at the Point Blank workstation. '
                           f'Found only as a blueprint in chests out in the world.',
            'icon': f'pointblank:{icon}', 'x': x, 'y': y, 'parents': [], 'xp': 0, 'samples': [], 'locks': [stage]})
        entries.append({'type': 'minecraft:item', 'name': 'expresearch:researched_blueprint', 'weight': weight,
                        'functions': [{'function': 'minecraft:set_components',
                                       'components': {'expresearch:research': f'{NS}:guns_{cls}'}}]})
    write(f'{NS}/loot_table/blueprints/guns.json', {'type': 'minecraft:chest', 'pools': [{'rolls': 1, 'entries': entries}]})
    bullets = bullet_recipes(jar)
    for path, r in bullets.items():
        ings = []
        for i in r['ingredients']:
            if i.get('item') == 'minecraft:copper_ingot':
                ings += [{'count': i.get('count', 1), 'tag': CASING}, {'count': i.get('count', 1), 'tag': BULLET}]
            else:
                ings.append(i)
        result = {**r['result'], 'count': r['result'].get('count', 1) * AMMO_YIELD}
        write(f'pointblank/recipe/{path}.json', {**r, 'ingredients': ings, 'result': result})
    print(f'{len(CLASSES)} gun classes, {sum(len(c[4]) for c in CLASSES.values())} guns, {len(bullets)} bullet recipes')


if __name__ == '__main__':
    main(sys.argv[1])
