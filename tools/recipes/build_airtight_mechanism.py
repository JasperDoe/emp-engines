"""Puts the Airtight Mechanism (Many More Mechanisms' Fluid Mechanism, renamed) into Create's fluid machinery, as
recipe overrides in pack/kubejs/data. Plain copper fluid pipes stay as they are. Each recipe gets one mechanism in
the most natural free spot; hand-edit the JSON afterwards if a spot looks wrong (re-running overwrites them).

Recipes refer to the item tag #emp_engines:airtight_mechanisms, and the mechanism itself is made from tags
(#c:plates/copper, #c:plates/lead, #emp_engines:airtight_seals = any #c:rubber), so only the tag files name items.
Add a recipe to TARGETS to gate another fluid block (another mod's too: pass its jar as well).

  py -3 tools/recipes/build_airtight_mechanism.py <create jar> <create_polymer jar> [more jars...]
"""
import io, json, sys, zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_casings import uses_casing   # a recipe that already takes the casing gets no second mechanism

DATA = Path(__file__).resolve().parents[2] / 'pack/kubejs/data'
MECH_ID = 'createmechanisms:fluid_mechanism'
INCOMPLETE_ID = 'createmechanisms:incomplete_fluid_mechanism'
MECH = {'tag': 'emp_engines:airtight_mechanisms'}

# recipe id -> a replacement pattern using the recipe's own keys plus M, or 'add' for shapeless
TARGETS = {
    'create:crafting/kinetics/mechanical_pump': 'add',
    'create:crafting/kinetics/fluid_tank': ' B|MC| B',
    'create:crafting/kinetics/spout': 'MT| P',
    'create:crafting/kinetics/item_drain': ' P|MS',
    'create:crafting/kinetics/hose_pulley': ' B|MC| I',
    'create:crafting/kinetics/portable_fluid_interface': 'add',
    'create:crafting/kinetics/fluid_valve': 'add',
    'create:crafting/kinetics/smart_fluid_pipe': ' I|MS| P',
    # Create Polymer's rubber versions of the same blocks
    'createpolymer:create/crafting/kinetics/spout': 'MT| P',
    'createpolymer:create/crafting/kinetics/hose_pulley': ' B|MC| I',
    'createpolymer:create/crafting/kinetics/fluid_valve': 'LQT| M ',
}


def recipes(jar):
    """All recipe JSON in a jar and the jars nested in it: {recipe id: json}. Unreadable files are skipped."""
    out = {}
    def scan(z):
        for n in z.namelist():
            if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):
                scan(zipfile.ZipFile(io.BytesIO(z.read(n))))
            elif n.startswith('data/') and '/recipe/' in n and n.endswith('.json'):
                ns, path = n[5:].split('/recipe/', 1)
                try:
                    out[f'{ns}:{path[:-5]}'] = json.loads(z.read(n).decode('utf-8-sig'))
                except ValueError:
                    pass
    scan(zipfile.ZipFile(jar))
    return out


def edit(rid, r, how):
    r = json.loads(json.dumps(r))
    if how == 'add':
        assert r['type'] == 'minecraft:crafting_shapeless', rid
        r['ingredients'].append(MECH)
    else:
        assert r['type'] == 'minecraft:crafting_shaped', rid
        pattern = how.split('|')
        used = set(''.join(pattern)) - {' ', 'M'}
        assert used == set(r['key']), f'{rid}: pattern keys {used} vs recipe keys {set(r["key"])}'
        r['pattern'] = pattern
        r['key']['M'] = MECH
    return r


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n', newline='\n')


def main(jars):
    allr = {}
    for j in jars:
        allr.update(recipes(j))
    skipped = []
    for rid, how in TARGETS.items():
        ns, path = rid.split(':')
        f = DATA / ns / 'recipe' / f'{path}.json'
        if uses_casing(allr[rid], MECH['tag']):
            f.unlink(missing_ok=True)   # the Waterproof Casing already holds a mechanism: keep the original recipe
            skipped.append(rid)
            continue
        write(f, edit(rid, allr[rid], how))
    tags = DATA / 'emp_engines/tags/item'
    write(tags / 'airtight_mechanisms.json', {'values': [{'id': MECH_ID, 'required': False}]})
    write(tags / 'airtight_seals.json', {'values': [{'id': '#c:rubber', 'required': False}]})
    # the mechanism: copper sheet, then a lead sheet and a rubber seal deployed on, then pressed shut
    inc = {'item': INCOMPLETE_ID}
    write(DATA / 'emp_engines/recipe/airtight_mechanism.json', {
        'type': 'create:sequenced_assembly', 'ingredient': {'tag': 'c:plates/copper'}, 'loops': 1,
        'results': [{'id': MECH_ID}], 'transitional_item': {'id': INCOMPLETE_ID},
        'sequence': [
            {'type': 'create:deploying', 'ingredients': [inc, {'tag': 'c:plates/lead'}], 'results': [{'id': INCOMPLETE_ID}]},
            {'type': 'create:deploying', 'ingredients': [inc, {'tag': 'emp_engines:airtight_seals'}], 'results': [{'id': INCOMPLETE_ID}]},
            {'type': 'create:pressing', 'ingredients': [inc], 'results': [{'id': INCOMPLETE_ID}]},
        ]})
    print(f'{len(TARGETS) - len(skipped)} recipes now take a Waterproof Mechanism; left as they are (they take a Waterproof Casing):\n  ' + '\n  '.join(skipped))


if __name__ == '__main__':
    main(sys.argv[1:])
