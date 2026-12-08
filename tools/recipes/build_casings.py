"""Machine casings are made from mechanisms: applying a mechanism to a stripped log or wood makes the casing, instead
of Create's andesite alloy, copper or brass ingot. CASINGS says which mechanism tag makes which casing; the mechanism
generators (build_crude_mechanism.py, build_airtight_mechanism.py) read it too, so a recipe that already takes the
casing does not get a second mechanism.

Writes overrides of Create's item_application recipes to pack/kubejs/data/<ns>/recipe/.

  py -3 tools/recipes/build_casings.py <create jar> [more jars...]
"""
import io, json, sys, zipfile
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / 'pack/kubejs/data'
# casing item -> the mechanism tag applied to a log to make it
CASINGS = {
    'create:andesite_casing': 'emp_engines:crude_mechanisms',
    'create:copper_casing': 'emp_engines:airtight_mechanisms',
    'create:brass_casing': 'emp_engines:brass_mechanisms',
}
BASES = ('c:stripped_logs', 'c:stripped_woods')   # the block the mechanism is applied to stays as it is


def uses_casing(recipe, mechanism_tag):
    """True if a recipe already takes the casing that this mechanism tag makes."""
    casings = [c for c, tag in CASINGS.items() if tag == mechanism_tag]
    text = json.dumps(recipe)
    return any(f'"{c}"' in text for c in casings)


def recipes(jar):
    out = {}
    def scan(z):
        for n in z.namelist():
            if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):
                scan(zipfile.ZipFile(io.BytesIO(z.read(n))))
            elif n.startswith('data/') and '/recipe/' in n and n.endswith('.json'):
                ns, path = n[5:].split('/recipe/', 1)
                try:
                    out[(ns, path)] = json.loads(z.read(n).decode('utf-8-sig'))
                except ValueError:
                    pass
    scan(zipfile.ZipFile(jar))
    return out


def main(jars):
    allr = {}
    for j in jars:
        allr.update(recipes(j))
    done = []
    for (ns, path), r in sorted(allr.items()):
        if r.get('type') != 'create:item_application':
            continue
        out = (r.get('results') or [{}])[0].get('id')
        if out not in CASINGS:
            continue
        r = json.loads(json.dumps(r))
        r['ingredients'] = [i if i.get('tag') in BASES else {'tag': CASINGS[out]} for i in r['ingredients']]
        f = DATA / ns / 'recipe' / path
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(json.dumps(r, indent=2) + '\n', newline='\n')
        done.append(f'{ns}:{path[:-5]}')
    print(f'{len(done)} casing recipes now take a mechanism:\n  ' + '\n  '.join(done))


if __name__ == '__main__':
    main(sys.argv[1:])
