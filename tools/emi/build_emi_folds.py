"""Writes pack/config/remi/stack_groups/*.json: Reliable EMI (REMI) stack groups for items with many variants.

Each group folds into one expandable EMI entry; searching still finds the single item (search "blue wool" and you
get blue wool). Regex groups match full ids ("mod:item"); when an item fits several groups, the one with the
higher priority wins.

Three kinds of group:
  1. GROUPS below: written by hand (vanilla colour sets, Steam 'n' Rails, Silent Gear, potions, Apotheosis...).
  2. Ores: one folder per metal or gem, holding every stone variant (Seamless Ores) and every mod's copy of it.
  3. Colour sets, found automatically: every item in the pack (read from the mod jars, the same scan and cache
     as the quest editor, plus blocks named only in the lang files) whose id only differs from 3+ others by a dye colour ("supplementaries:flag_red",
     "create:red_seat") is folded with them, plus the plain uncoloured one if there is one. Items a hand-written
     group already covers are left to that group. Add a family to SKIP_AUTO to keep it unfolded.

Group items, fluids ("fluid:create:potion") or tags ("#c:..."); an item id folds every variant of that item
(each potion, each Silent Gear material, each Apotheosis gem).

  py -3 tools/emi/build_emi_folds.py            (rescans the jars only when one changed)
"""
import importlib.util
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / 'pack/config/remi/stack_groups'

COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan',
          'purple', 'blue', 'brown', 'green', 'red', 'black']


def colored(pattern):
    return [pattern.replace('$', c) for c in COLORS]


def group(gid, name, contents=None, regexes=None, priority=0):
    g = {'id': 'emp_engines:' + gid, 'name': name, 'type': 'remi:group'}
    if contents:
        g['contents'] = contents
    if regexes:
        g['regexes'] = regexes
    if priority:
        g['priority'] = priority
    return g


GROUPS = [
    # vanilla colour sets
    group('dyes', 'Dyes', colored('minecraft:$_dye')),
    group('wool', 'Wool', colored('minecraft:$_wool')),
    group('carpets', 'Carpets', colored('minecraft:$_carpet')),
    group('beds', 'Beds', colored('minecraft:$_bed')),
    group('banners', 'Banners', colored('minecraft:$_banner')),
    group('candles', 'Candles', ['minecraft:candle'] + colored('minecraft:$_candle')),
    group('terracotta', 'Terracotta', ['minecraft:terracotta'] + colored('minecraft:$_terracotta')),
    group('glazed_terracotta', 'Glazed Terracotta', colored('minecraft:$_glazed_terracotta')),
    group('concrete', 'Concrete', colored('minecraft:$_concrete')),
    group('concrete_powder', 'Concrete Powder', colored('minecraft:$_concrete_powder')),
    group('stained_glass', 'Stained Glass', colored('minecraft:$_stained_glass')),
    group('stained_glass_panes', 'Stained Glass Panes', colored('minecraft:$_stained_glass_pane')),
    group('shulker_boxes', 'Shulker Boxes', ['minecraft:shulker_box'] + colored('minecraft:$_shulker_box')),
    group('spawn_eggs', 'Spawn Eggs', regexes=['.*:.*_spawn_egg']),

    # Create colour sets and copycats (Create's own plus every Create: Copycats+ block)
    group('create_seats', 'Seats', colored('create:$_seat')),
    group('create_toolboxes', 'Toolboxes', colored('create:$_toolbox')),
    group('create_valve_handles', 'Valve Handles', colored('create:$_valve_handle')),
    group('copycats', 'Copycats', ['create:copycat_step', 'create:copycat_panel'], ['copycats:.*']),

    # Weaver's Paradise: dyes come in endless colours (one id, many colour components), stencils, flags
    group('weavers_dyes', "Weaver's Dyes", ['weaversparadise:bottled_dye', 'weaversparadise:pure_dye']),
    group('weavers_dye_cores', 'Dye Cores', ['weaversparadise:dye_core']),
    group('weavers_stencils', "Weaver's Stencils", ['#weaversparadise:stensils']),
    group('weavers_spools', "Weaver's Spools", ['#weaversparadise:full_spools']),
    group('weavers_flags', 'Pride Flags', regexes=['weaversparadise:flag_.*']),
    group('weavers_cosmetics', "Weaver's Cosmetics", regexes=['weaversparadise:.*_cosmetics']),

    # Steam 'n' Rails (~1900 colour/wood variants and no tags to group them by)
    group('railways_tracks_narrow', 'Narrow Tracks', regexes=['railways:track_.*_narrow'], priority=10),
    group('railways_tracks_wide', 'Wide Tracks', regexes=['railways:track_.*_wide'], priority=10),
    group('railways_tracks', 'Tracks', regexes=['railways:track_.*'], priority=5),
    group('railways_hazard', 'Hazard Stripes', regexes=['railways:.*hazard_stripes.*'], priority=8),
    group('railways_caps', 'Conductor Caps', regexes=['railways:.*conductor_cap.*'], priority=8),
    group('railways_pitchers', 'Paint Pitchers', regexes=['railways:.*paint_pitcher.*'], priority=8),
    group('railways_smokestacks', 'Smokestacks', regexes=['railways:smokestack_.*'], priority=8),
    group('railways_couplers', 'Couplers & Headstocks',
          regexes=['railways:.*(headstock|coupler|link_and_pin|buffer).*'], priority=8),
    group('railways_windows', 'Locometal Windows', regexes=['railways:.*locometal.*window.*'], priority=6),
    group('railways_doors', 'Locometal Doors', regexes=['railways:.*locometal.*door.*'], priority=6),
    group('railways_boilers', 'Locometal Boilers & Smokeboxes',
          regexes=['railways:.*locometal.*(boiler|smokebox|flywheel).*'], priority=6),
    group('railways_locometal', 'Locometal', regexes=['railways:.*locometal.*'], priority=1),
]


ROOT = Path(__file__).resolve().parents[2]

# ---------------------------------------------------------------- Silent Gear, potions, Apotheosis
SG_GEAR = ['sword', 'katana', 'machete', 'spear', 'trident', 'knife', 'dagger', 'mace', 'pickaxe', 'shovel', 'axe',
           'paxel', 'hammer', 'excavator', 'saw', 'prospector_hammer', 'hoe', 'mattock', 'sickle', 'shears',
           'fishing_rod', 'bow', 'crossbow', 'slingshot', 'arrow', 'shield', 'helmet', 'chestplate', 'leggings',
           'boots', 'elytra', 'ring', 'bracelet', 'necklace', 'crude_hammer', 'crude_knife']
SG_PARTS = ['sword_blade', 'katana_blade', 'machete_blade', 'spear_tip', 'trident_prongs', 'knife_blade',
            'dagger_blade', 'mace_core', 'pickaxe_head', 'shovel_head', 'axe_head', 'paxel_head', 'hammer_head',
            'excavator_head', 'saw_blade', 'prospector_hammer_head', 'hoe_head', 'mattock_head', 'sickle_blade',
            'shear_blades', 'fishing_reel_and_hook', 'bow_limbs', 'crossbow_limbs', 'slingshot_limbs',
            'arrow_heads', 'shield_plate', 'helmet_plates', 'chestplate_plates', 'legging_plates', 'boot_plates',
            'elytra_wings', 'ring_shank', 'bracelet_band', 'necklace_chain', 'rod', 'tip', 'coating', 'grip',
            'binding', 'cord', 'fletching', 'lining', 'setting']

GROUPS += [
    group('silentgear_gear', 'Silent Gear Tools & Armour', ['silentgear:' + g for g in SG_GEAR], priority=20),
    group('silentgear_parts', 'Silent Gear Parts', ['silentgear:' + p for p in SG_PARTS], priority=20),
    group('silentgear_blueprints', 'Silent Gear Blueprints',
          regexes=['silentgear:.*_blueprint', 'silentgear:blueprint'], priority=20),
    group('silentgear_templates', 'Silent Gear Templates',
          regexes=['silentgear:.*_template', 'silentgear:template'], priority=19),
    group('silentgear_repair_kits', 'Repair Kits', regexes=['silentgear:.*repair_kit'], priority=20),

    group('potions', 'Potions', ['minecraft:potion']),
    group('splash_potions', 'Splash Potions', ['minecraft:splash_potion']),
    group('lingering_potions', 'Lingering Potions', ['minecraft:lingering_potion']),
    group('tipped_arrows', 'Tipped Arrows', ['minecraft:tipped_arrow']),
    group('enchanted_books', 'Enchanted Books', ['minecraft:enchanted_book']),
    group('potion_fluids', 'Potion Fluids', ['fluid:create:potion']),
    group('music_discs', 'Music Discs', regexes=['.*:music_disc_.*']),

    group('apotheosis_gems', 'Gems', ['apotheosis:gem']),
    group('apotheosis_charms', 'Potion Charms',
          ['apotheosis:potion_charm', 'apotheosis:potion_charm_glow', 'apotheosis:potion_charm_broke']),
    group('apotheosis_sigils', 'Sigils', regexes=['apotheosis:sigil_of_.*']),
    group('apotheosis_spawner_runes', 'Spawner Runes', regexes=['apotheosis:.*spawner.*rune']),
    group('apotheosis_smithing', 'Upgrade Templates', regexes=['apotheosis:.*_upgrade_smithing_template']),
]

# Point Blank guns, one folder per class: the classes are the item tags emp_engines:guns/<class> that
# tools/guns/build_guns.py writes (so a new gun only goes into that script's table)
GUN_TAGS = ROOT / 'pack/kubejs/data/emp_engines/tags/item/guns'
GUN_TITLES = {'pistols': 'Pistols', 'smgs': 'Submachine Guns', 'shotguns': 'Shotguns', 'rifles': 'Assault Rifles',
              'marksman': 'Marksman Rifles', 'lmgs': 'Machine Guns', 'snipers': 'Sniper Rifles', 'launchers': 'Launchers'}
if GUN_TAGS.is_dir():
    for f in sorted(GUN_TAGS.glob('*.json')):
        ids = [v['id'] if isinstance(v, dict) else v for v in json.loads(f.read_text())['values']]
        GROUPS.append(group('guns_' + f.stem, GUN_TITLES.get(f.stem, f.stem.replace('_', ' ').title()), ids, priority=18))

GROUPS += [
    # The Silver Age: every silver building block and its weathering/waxed variants in one folder (not the ingot,
    # nugget, sheet, raw silver, dusts or tools: those stay loose; ores are in the ore groups)
    group('silver_blocks', 'Silver Blocks', regexes=[
        'thesilverage:(?!raw_silver$|silver_(ingot|nugget|sheet|dust|clump|crystal|shard|arrow)$|dirty_silver_dust$'
        '|moon_dial$|.*_ore$).*'], priority=15),
]

GROUPS += [
    # Sophisticated Storage: one folder per kind of block, plus upgrades (tier upgrades and stack upgrades apart)
    group('sophisticated_chests', 'Sophisticated Chests', regexes=['sophisticatedstorage:([a-z]+_)?chest'], priority=16),
    group('sophisticated_barrels', 'Sophisticated Barrels', regexes=['sophisticatedstorage:([a-z]+_)?barrel'], priority=16),
    group('sophisticated_drawers', 'Limited Barrels (Drawers)', regexes=['sophisticatedstorage:limited_([a-z]+_)?barrel_[0-9]'], priority=17),
    group('sophisticated_shulkers', 'Sophisticated Shulker Boxes', regexes=['sophisticatedstorage:([a-z]+_)?shulker_box'], priority=16),
    group('sophisticated_tier_upgrades', 'Storage Tier Upgrades', regexes=['sophisticatedstorage:.*tier_upgrade'], priority=17),
    group('sophisticated_stack_upgrades', 'Stack Upgrades', regexes=['sophisticatedstorage:stack_(up|down)grade_.*'], priority=17),
    group('sophisticated_upgrades', 'Storage Upgrades', regexes=['sophisticatedstorage:.*_upgrade', 'sophisticatedstorage:upgrade_base'], priority=15),
    group('sophisticated_connectors', 'Storage Connectors', regexes=['sophisticatedstorage:.*_storage_connector'], priority=16),
    group('sophisticated_controller', 'Storage Controller & Links',
          ['sophisticatedstorage:controller'], ['sophisticatedstorage:storage_(link|input|output|io)'], priority=16),
]

# ---------------------------------------------------------------- ores
# One folder per ore, holding every stone it comes in ("granite_iron_ore", "deepslate_iron_ore") from any mod.
# Only ids ending in _ore; raw metal and blocks stay separate. Longer names first so "crimson_iron" isn't "iron".
ORES = {
    'coal': 'Coal Ores', 'iron': 'Iron Ores', 'copper': 'Copper Ores', 'gold': 'Gold Ores',
    'redstone': 'Redstone Ores', 'lapis': 'Lapis Ores', 'diamond': 'Diamond Ores', 'emerald': 'Emerald Ores',
    'quartz': 'Quartz Ores', 'zinc': 'Zinc Ores', 'lead': 'Lead Ores', 'silver': 'Silver Ores', 'tin': 'Tin Ores',
    'thorium': 'Thorium Ores', 'crimson_iron': 'Crimson Iron Ores', 'azure_silver': 'Azure Silver Ores',
    'bort': 'Bort Ores',
}
for ore, name in ORES.items():
    GROUPS.append(group('ores_' + ore, name, regexes=[f'.*:(.*_)?{ore}_ore'], priority=30 + ore.count('_') * 5))

# ---------------------------------------------------------------- colour sets, found automatically
DYES = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan',
        'purple', 'blue', 'brown', 'green', 'red', 'black', 'dark_gray']
DYE_RE = re.compile(r'(^|_)(' + '|'.join(sorted(DYES, key=len, reverse=True)) + r')(_|$)')
DYE_WORDS = re.compile(r'\b(' + '|'.join(sorted((d.replace('_', ' ') for d in DYES), key=len, reverse=True))
                       + r'|grey|light grey|dark grey)\b\s*', re.I)
MIN_AUTO = 4             # a family needs at least this many colours to fold
SKIP_AUTO = {            # families to leave unfolded ("namespace:stem" with # where the colour goes)
    'minecraft:#_tulip',
}


def jar_items():
    """Every item id and name in the pack, from the quest editor's jar scan (cached in tools/questedit/.cache)."""
    spec = importlib.util.spec_from_file_location('questedit_serve', ROOT / 'tools/questedit/serve.py')
    qe = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(qe)
    index = qe.Index(qe.find_jars([], []))
    index.load()
    if index.error:
        sys.exit('Item scan failed: ' + index.error)
    items = {i['id']: i['name'] for i in index.data['items']}
    # Blocks whose item model is made at runtime (Loconautics' dyed controllers, boilers...) only show up as
    # "block.<mod>.<id>" names in the lang files; add those too, so their colour sets fold like the rest.
    items.update({k: v for k, v in block_names(index.data['jars']).items() if k not in items})
    return items


def block_names(jars):
    import zipfile
    out = {}
    for jar in jars:
        try:
            z = qe_open(jar)
        except Exception:
            continue
        for n in z.namelist():
            m = re.match(r'^assets/([^/]+)/lang/en_us\.json$', n)
            if not m:
                continue
            try:
                lang = json.loads(z.read(n).decode('utf-8', 'replace'))
            except ValueError:
                continue
            for k, v in lang.items():
                parts = k.split('.')
                if len(parts) == 3 and parts[0] == 'block' and parts[1] == m.group(1) and isinstance(v, str):
                    out[f'{parts[1]}:{parts[2]}'] = v
    return out


def qe_open(spec):
    """A jar, or a jar inside a jar ("outer.jar!META-INF/jarjar/inner.jar"), as the quest editor's scan lists them."""
    import io
    import zipfile
    if '!' in spec:
        outer, inner = spec.split('!', 1)
        with zipfile.ZipFile(outer) as z:
            return zipfile.ZipFile(io.BytesIO(z.read(inner)))
    return zipfile.ZipFile(spec)


def covered(gid_items, groups):
    """Items the hand-written groups already fold (contents and regexes; tags are left to REMI)."""
    out = set()
    pats = [re.compile(r) for g in groups for r in g.get('regexes', [])]
    listed = {c for g in groups for c in g.get('contents', []) if not c.startswith('#')}
    for i in gid_items:
        if i in listed or any(p.fullmatch(i) for p in pats):
            out.add(i)
    return out


def auto_groups(items, taken):
    families = defaultdict(list)
    for iid in items:
        ns, path = iid.split(':', 1)
        m = DYE_RE.search(path)
        if m and iid not in taken:
            families[f'{ns}:{path[:m.start(2)]}#{path[m.end(2):]}'].append(iid)
    out = []
    for key, members in sorted(families.items()):
        if len(members) < MIN_AUTO or key in SKIP_AUTO:
            continue
        ns, stem = key.split(':', 1)
        plain = ns + ':' + re.sub(r'_?#_?', '_', stem).strip('_')
        if plain in items and plain not in taken and plain not in members:
            members = [plain] + members
        name = DYE_WORDS.sub('', items.get(members[-1], '')).strip() or stem.replace('#', '').strip('_').replace('_', ' ').title()
        gid = 'auto_' + ns + '_' + re.sub(r'[^a-z0-9]+', '_', stem.replace('#', 'x')).strip('_')
        out.append(group(gid, name, sorted(members, key=lambda i: (i != plain, i))))
    return out


def main():
    items = jar_items()
    taken = covered(items, GROUPS)
    auto = auto_groups(items, taken)
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob('*.json'):       # every file here is ours: rewrite the lot so retired groups go
        old.unlink()
    for g in GROUPS + auto:
        (OUT / (g['id'].split(':')[1] + '.json')).write_text(json.dumps(g, indent=2) + '\n', newline='\n')
    print(f'{OUT}: {len(GROUPS)} hand-written groups and {len(auto)} colour sets '
          f'({sum(len(g["contents"]) for g in auto)} items) from {len(items)} items')


if __name__ == '__main__':
    main()
