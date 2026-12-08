"""Let It Walk on early materials: walkers are built from iron and Crude Mechanisms, not Klaxium.

Every Let It Walk recipe in the jar has its ingredients swapped by SWAP (Klaxium -> iron, precision parts -> Crude
Mechanisms). Sequenced assembly recipes become shapeless crafting from the same parts (fluids dropped), so no
deployer line is needed. Recipes that only make the Klaxium material itself are removed and their outputs hidden in EMI.
Overrides go to pack/kubejs/data/let_it_walk/recipe/<same path>.

  py -3 tools/recipes/build_let_it_walk.py <let_it_walk jar>
"""
import json, re, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'pack/kubejs/data/let_it_walk/recipe'
HIDDEN = ROOT / 'pack/kubejs/data/c/tags/item/hidden_from_recipe_viewers.json'
REMOVED = {'neoforge:conditions': [{'type': 'neoforge:false'}]}
MECH = {'tag': 'emp_engines:crude_mechanisms'}
SWAP = {   # ingredient (tag or item) -> replacement
    'c:ingots/klaxium': {'tag': 'c:ingots/iron'}, 'c:plates/klaxium': {'tag': 'c:plates/iron'},
    'c:nuggets/klaxium': {'tag': 'c:nuggets/iron'}, 'let_it_walk:klaxium_sheet': {'tag': 'c:plates/iron'},
    'create:precision_mechanism': MECH, 'create:electron_tube': MECH,
}
MATERIAL = re.compile(r'^let_it_walk:klaxium_(ingot|nugget|sheet)$')   # the Klaxium material: no longer made or shown


def key(ing):
    return ing.get('tag') or ing.get('item')


def swap(node):
    if isinstance(node, dict):
        if key(node) in SWAP and set(node) <= {'tag', 'item'}:
            return dict(SWAP[key(node)])
        return {k: swap(v) for k, v in node.items()}
    if isinstance(node, list):
        return [swap(v) for v in node]
    return node


def outputs(r):
    res = r.get('result') or (r.get('results') or [{}])[0]
    return res.get('id') or res.get('item', '')


def crafted(r):
    """A sequenced assembly as shapeless crafting: the base part plus everything deployed onto it."""
    transitional = r['transitional_item']['id']
    parts = [r['ingredient']]
    for step in r['sequence']:
        parts += [i for i in step.get('ingredients', []) if key(i) and key(i) != transitional and 'amount' not in i]
    res = r['results'][0]
    return {'type': 'minecraft:crafting_shapeless', 'category': 'building', 'ingredients': parts,
            'result': {'id': res['id'], 'count': res.get('count', 1)}}


def main(jar):
    changed, removed, hide = 0, 0, set()
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            m = re.match(r'data/let_it_walk/recipe/(.+\.json)$', n)
            if not m:
                continue
            r = json.loads(z.read(n).decode('utf-8-sig'))
            dest = OUT / m.group(1)
            dest.parent.mkdir(parents=True, exist_ok=True)
            out = outputs(r)
            if MATERIAL.match(out):
                dest.write_text(json.dumps(REMOVED) + '\n', newline='\n'); removed += 1; hide.add(out)
                continue
            new = swap(crafted(r) if r.get('type') == 'create:sequenced_assembly' else r)
            if new != r:
                dest.write_text(json.dumps(new, indent=2) + '\n', newline='\n'); changed += 1
    hide |= {f'let_it_walk:klaxium_{m}' for m in ('ingot', 'nugget', 'sheet')}
    tag = json.loads(HIDDEN.read_text())
    have = {v['id'] if isinstance(v, dict) else v for v in tag['values']}
    tag['values'] += [{'id': i, 'required': False} for i in sorted(hide - have)]
    HIDDEN.write_text(json.dumps(tag, indent=2) + '\n', newline='\n')
    print(f'{changed} recipes now use iron and Crude Mechanisms, {removed} Klaxium material recipes removed')


if __name__ == '__main__':
    main(sys.argv[1])
