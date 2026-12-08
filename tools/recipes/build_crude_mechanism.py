"""Puts the Crude Mechanism (Many More Mechanisms' Wooden Mechanism, renamed) into andesite machinery and
Aeronautics/Simulated parts, as recipe overrides in pack/kubejs/data. Water wheels, windmill bearings and the
rest are left alone. Each recipe gets one mechanism in the most natural free spot; hand-edit the JSON afterwards
if a spot looks wrong (re-running overwrites them).

Recipes refer to the item tag #emp_engines:crude_mechanisms (pack/kubejs/data/emp_engines/tags/item), so only that
tag names the actual item id.

  py -3 tools/recipes/build_crude_mechanism.py <create jar> <create-aeronautics-bundled jar>
"""
import io, json, sys, zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_casings import uses_casing   # a recipe that already takes the casing gets no second mechanism

DATA = Path(__file__).resolve().parents[2] / 'pack/kubejs/data'
MECH_ID = 'createmechanisms:wooden_mechanism'
MECH = {'tag': 'emp_engines:crude_mechanisms'}

# recipe id -> how to add the mechanism ("M"):
#   'left'  : column recipes (X / casing / Y): mechanism beside the casing
#   rows    : a full replacement pattern using the recipe's own keys plus M
#   'add'   : shapeless, one more ingredient
CREATE = {
    'create:crafting/kinetics/mechanical_press': ' S|MC| I',
    'create:crafting/kinetics/mechanical_mixer': ' S|MC| I',
    'create:crafting/kinetics/mechanical_drill': ' A |AIA|MC ',
    'create:crafting/kinetics/mechanical_saw': ' A |AIA|MC ',
    'create:crafting/kinetics/mechanical_harvester': 'AIA|AIA|MC ',
    'create:crafting/kinetics/mechanical_plough': 'III|AAA|MC ',
    'create:crafting/kinetics/mechanical_roller': ' A|MC| I',
    'create:crafting/kinetics/deployer': ' B|MC| I',
    'create:crafting/kinetics/encased_fan': ' S|MA| P',
    'create:crafting/kinetics/millstone': ' C|MS| I',
    'create:crafting/kinetics/mechanical_piston': ' B|MC| I',
    'create:crafting/kinetics/mechanical_bearing': ' B|MC| I',
    'create:crafting/kinetics/rope_pulley': ' B|MC| I',
    'create:crafting/kinetics/gantry_carriage': ' B|MC| I',
    'create:crafting/kinetics/contraption_controls': ' B|MC| I',
    'create:crafting/kinetics/cart_assembler': 'CRC|LML',
    'create:crafting/kinetics/sticker': 'ISI|CRC| M ',
    'create:crafting/kinetics/chain_conveyor': 'MC |CAC| C ',
    'create:crafting/kinetics/portable_storage_interface': 'add',
}
AERO = {
    'aeronautics:andesite_propeller': ' P|MC| S',
    'aeronautics:propeller_bearing': ' A |MS | B ',
    'aeronautics:smart_propeller': ' P|MG| B',
    'aeronautics:gyroscopic_propeller_bearing': ' A |MG | B ',
    'aeronautics:adjustable_burner': 'SMS|SCS|ARA',
    'simulated:physics_assembler': 'MN |ARA',
    'simulated:steering_wheel': ' C|MA| S',
    'simulated:torsion_spring': ' A|MS| C',
    'simulated:swivel_bearing': ' A | B |MC ',
    'simulated:rope_winch': ' I|MH| S',
    'simulated:directional_gearshift': 'add',
    'offroad:wheel_mount': ' C|MS| P',
    'offroad:borehead_bearing': ' S|MG| I',
}


def recipes(jar):
    """All recipe JSON in a jar and the jars nested in it: {recipe id: json}."""
    out = {}
    def scan(z):
        for n in z.namelist():
            if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):
                scan(zipfile.ZipFile(io.BytesIO(z.read(n))))
            elif n.startswith('data/') and '/recipe/' in n and n.endswith('.json'):
                ns, path = n[5:].split('/recipe/', 1)
                out[f'{ns}:{path[:-5]}'] = json.loads(z.read(n))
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
        assert used <= set(r['key']), f'{rid}: {used - set(r["key"])} not in {r["key"].keys()}'
        assert used == set(r['key']), f'{rid}: drops {set(r["key"]) - used}'
        r['pattern'] = pattern
        r['key']['M'] = MECH
    return r


def main(create_jar, aero_jar):
    allr = {**recipes(create_jar), **recipes(aero_jar)}
    written = []
    skipped = []
    for rid, how in {**CREATE, **AERO}.items():
        ns, path = rid.split(':')
        f = DATA / ns / 'recipe' / f'{path}.json'
        if uses_casing(allr[rid], MECH['tag']):
            f.unlink(missing_ok=True)   # the casing already holds a mechanism: keep the original recipe
            skipped.append(rid)
            continue
        r = edit(rid, allr[rid], how)
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(json.dumps(r, indent=2) + '\n', newline='\n')
        written.append(rid)
    tag = DATA / 'emp_engines/tags/item/crude_mechanisms.json'
    tag.parent.mkdir(parents=True, exist_ok=True)
    tag.write_text(json.dumps({'values': [{'id': MECH_ID, 'required': False}]}, indent=2) + '\n', newline='\n')
    print(f'{len(written)} recipes now take a Crude Mechanism:\n  ' + '\n  '.join(written))
    print(f'{len(skipped)} left as they are (they take an Andesite Machine Casing):\n  ' + '\n  '.join(skipped))


if __name__ == '__main__':
    main(*sys.argv[1:3])
