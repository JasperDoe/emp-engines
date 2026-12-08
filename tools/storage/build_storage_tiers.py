"""Sophisticated Storage tiers for the pack: four tiers above basic, each made from plates.

  T1 basic -> iron      #c:plates/iron
  T2 iron  -> gold      #c:plates/brass      (Sophisticated Storage's "gold" tier, renamed Brass in-game)
  T3 gold  -> diamond   #c:plates/diamond
  T4 diamond -> netherite  #c:plates/netherite

Every Sophisticated Storage recipe that makes a tier upgrade or a tiered storage block (chests, barrels, limited
barrels, shulker boxes, tanks, double chests) gets its material swapped by MATERIALS; the copper tier is dropped
(its recipes removed and its items hidden in EMI). Overrides go to pack/kubejs/data/sophisticatedstorage/recipe.
Tier names are renamed by RENAME in every English string that has them (pack/kubejs/assets/.../lang/en_us.json).

  py -3 tools/storage/build_storage_tiers.py <sophisticatedstorage jar, or its data/.../recipe folder>
"""
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'pack/kubejs/data/sophisticatedstorage/recipe'
HIDDEN = ROOT / 'pack/kubejs/data/c/tags/item/hidden_from_recipe_viewers.json'
REMOVED = {'neoforge:conditions': [{'type': 'neoforge:false'}]}

MATERIALS = {'c:ingots/iron': 'c:plates/iron', 'c:ingots/gold': 'c:plates/brass',
             'c:gems/diamond': 'c:plates/diamond', 'c:ingots/netherite': 'c:plates/netherite'}
DROPPED_TIER = 'copper'
RENAME = {'Gold': 'Brass'}
LANG_OUT = ROOT / 'pack/kubejs/assets/sophisticatedstorage/lang/en_us.json'
LANG_IN = 'assets/sophisticatedstorage/lang/en_us.json'


def lang(src):
    """Sophisticated Storage's English strings, from the jar or from the source tree the recipe folder is in."""
    src = Path(src)
    if src.is_file():
        with zipfile.ZipFile(src) as z:
            return json.loads(z.read(LANG_IN).decode('utf-8-sig'))
    for up in src.parents:
        for f in up.glob('src/main/resources/' + LANG_IN):
            return json.loads(f.read_text(encoding='utf-8-sig'))
    return {}
TIERED = re.compile(r'(_tier_upgrade$|_tier_from_|(iron|gold|diamond|netherite|copper)_(chest|barrel|shulker_box|tank)$'
                    r'|^limited_(iron|gold|diamond|netherite|copper)_barrel_\d$)')


def recipes(src):
    src = Path(src)
    if src.is_dir():
        return {f.stem: json.loads(f.read_text(encoding='utf-8-sig')) for f in src.glob('*.json')}
    out = {}
    with zipfile.ZipFile(src) as z:
        for n in z.namelist():
            if n.startswith('data/sophisticatedstorage/recipe/') and n.endswith('.json') and n.count('/') == 3:
                out[n.rsplit('/', 1)[1][:-5]] = json.loads(z.read(n).decode('utf-8-sig'))
    return out


def swap(node):
    if isinstance(node, dict):
        if node.get('tag') in MATERIALS:
            return {**node, 'tag': MATERIALS[node['tag']]}
        return {k: swap(v) for k, v in node.items()}
    if isinstance(node, list):
        return [swap(v) for v in node]
    return node


def main(src):
    OUT.mkdir(parents=True, exist_ok=True)
    changed, removed, hide = 0, 0, set()
    for rid, r in sorted(recipes(src).items()):
        result = (r.get('result') or {}).get('id', '')
        if DROPPED_TIER in rid or DROPPED_TIER in result:
            (OUT / f'{rid}.json').write_text(json.dumps(REMOVED) + '\n', newline='\n')
            if result.startswith('sophisticatedstorage:') and DROPPED_TIER in result:
                hide.add(result)
            removed += 1
        elif TIERED.search(rid):
            new = swap(r)
            if new != r:
                (OUT / f'{rid}.json').write_text(json.dumps(new, indent=2) + '\n', newline='\n')
                changed += 1
    if HIDDEN.exists():
        tag = json.loads(HIDDEN.read_text())
        have = {v['id'] if isinstance(v, dict) else v for v in tag['values']}
        tag['values'] += [{'id': i, 'required': False} for i in sorted(hide - have)]
        HIDDEN.write_text(json.dumps(tag, indent=2) + '\n', newline='\n')
    names = {}
    for key, text in lang(src).items():
        new = text
        for old, to in RENAME.items():
            new = re.sub(rf'{old}(?![a-z])', to, new)   # also after a format code: '%s%sGold Chest'
        if new != text and DROPPED_TIER not in key:
            names[key] = new
    LANG_OUT.parent.mkdir(parents=True, exist_ok=True)
    LANG_OUT.write_text(json.dumps(names, indent=2, ensure_ascii=False) + '\n', newline='\n')
    print(f'{changed} tier recipes now take plates, {removed} {DROPPED_TIER}-tier recipes removed, {len(hide)} items hidden, {len(names)} names renamed')


if __name__ == '__main__':
    main(sys.argv[1])
