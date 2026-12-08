#!/usr/bin/env python3
"""Generates Tiered Foundry's JSON: blockstates, models, lang, loot, tags and recipes.

Run from anywhere:  python tools/foundry/gen.py
Edit the METALS table below to change what melts, at what temperature, and what it casts into; everything else
follows from it. Textures (placeholders from Tinkers' Construct, MIT) are not touched by this script.
"""
import json
import os
import re
import shutil

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'mods', 'tieredfoundry', 'src', 'main', 'resources')
NS = 'tieredfoundry'
ASSETS = os.path.join(ROOT, 'assets', NS)
DATA = os.path.join(ROOT, 'data', NS)
SG = 'silentgear'

ING, NUG, BLK = 90, 10, 810

# name: temperature, display name, then what melts and what casts.
#   melt: list of (ingredient, amount, ore?)   ingredient is "#tag" or "item"
#   ingot / nugget / plate / block: item made by casting (table with that cast, or basin for block)
#   mod: only load these recipes when this mod is present
METALS = {
    'iron': dict(temp=1000, name='Molten Iron', melt=[
        ('#c:ingots/iron', ING, False), ('#c:nuggets/iron', NUG, False), ('#c:storage_blocks/iron', BLK, False),
        ('#c:plates/iron', ING, False), ('#c:raw_materials/iron', ING, True), ('#c:storage_blocks/raw_iron', BLK, True),
        ('#c:ores/iron', ING, True), ('create:crushed_raw_iron', ING, True)],
        ingot='minecraft:iron_ingot', nugget='minecraft:iron_nugget', plate='create:iron_sheet', block='minecraft:iron_block'),
    'gold': dict(temp=1000, name='Molten Gold', melt=[
        ('#c:ingots/gold', ING, False), ('#c:nuggets/gold', NUG, False), ('#c:storage_blocks/gold', BLK, False),
        ('#c:plates/gold', ING, False), ('#c:raw_materials/gold', ING, True), ('#c:storage_blocks/raw_gold', BLK, True),
        ('#c:ores/gold', ING, True), ('create:crushed_raw_gold', ING, True), (f'{NS}:gold_cast', 180, False)],
        ingot='minecraft:gold_ingot', nugget='minecraft:gold_nugget', plate='create:golden_sheet', block='minecraft:gold_block'),
    'copper': dict(temp=1000, name='Molten Copper', melt=[
        ('#c:ingots/copper', ING, False), ('#c:nuggets/copper', NUG, False), ('#c:storage_blocks/copper', BLK, False),
        ('#c:plates/copper', ING, False), ('#c:raw_materials/copper', ING, True), ('#c:storage_blocks/raw_copper', BLK, True),
        ('#c:ores/copper', ING, True), ('create:crushed_raw_copper', ING, True)],
        ingot='minecraft:copper_ingot', nugget='create:copper_nugget', plate='create:copper_sheet', block='minecraft:copper_block'),
    'zinc': dict(temp=1000, name='Molten Zinc', melt=[
        ('#c:ingots/zinc', ING, False), ('#c:nuggets/zinc', NUG, False), ('#c:storage_blocks/zinc', BLK, False),
        ('#c:raw_materials/zinc', ING, True), ('#c:storage_blocks/raw_zinc', BLK, True), ('#c:ores/zinc', ING, True),
        ('create:crushed_raw_zinc', ING, True)],
        ingot='create:zinc_ingot', nugget='create:zinc_nugget', block='create:zinc_block'),
    'brass': dict(temp=1000, name='Molten Brass', melt=[
        ('#c:ingots/brass', ING, False), ('#c:nuggets/brass', NUG, False), ('#c:storage_blocks/brass', BLK, False),
        ('#c:plates/brass', ING, False)],
        ingot='create:brass_ingot', nugget='create:brass_nugget', plate='create:brass_sheet', block='create:brass_block'),
    # The Lead Age / The Silver Age: base metals, melted by any solid fuel like iron, gold and copper
    'lead': dict(temp=1000, name='Molten Lead', mod='theleadage', melt=[
        ('#c:ingots/lead', ING, False), ('#c:nuggets/lead', NUG, False), ('#c:storage_blocks/lead', BLK, False),
        ('#c:plates/lead', ING, False), ('#c:raw_materials/lead', ING, True), ('#c:storage_blocks/raw_lead', BLK, True),
        ('#c:ores/lead', ING, True), ('create:crushed_raw_lead', ING, True)],
        ingot='theleadage:lead_ingot', nugget='theleadage:lead_nugget', plate='theleadage:lead_sheet', block='theleadage:lead_block'),
    'silver': dict(temp=1000, name='Molten Silver', mod='thesilverage', melt=[
        ('#c:ingots/silver', ING, False), ('#c:nuggets/silver', NUG, False), ('#c:storage_blocks/silver', BLK, False),
        ('#c:plates/silver', ING, False), ('#c:raw_materials/silver', ING, True), ('#c:storage_blocks/raw_silver', BLK, True),
        ('#c:ores/silver', ING, True), ('create:crushed_raw_silver', ING, True)],
        ingot='thesilverage:silver_ingot', nugget='thesilverage:silver_nugget', plate='thesilverage:silver_sheet', block='thesilverage:silver_block'),
    # Create Riftborne (beta): End ore, fire brick foundry with fans
    'noctite': dict(temp=1900, name='Molten Noctite', mod='create_riftborne', melt=[
        ('create_riftborne:noctite_ingot', ING, False), ('create_riftborne:noctite_nugget', NUG, False),
        ('create_riftborne:raw_noctite', ING, True), ('create_riftborne:nocturnal_end_stone_noctite_ore', ING, True)],
        ingot='create_riftborne:noctite_ingot', nugget='create_riftborne:noctite_nugget'),
    'netherite': dict(temp=2000, name='Molten Netherite', melt=[
        ('#c:ingots/netherite', ING, False), ('#c:storage_blocks/netherite', BLK, False)],
        ingot='minecraft:netherite_ingot', plate='emp_engines:netherite_plate', block='minecraft:netherite_block'),
    'ancient_debris': dict(temp=2000, name='Molten Ancient Debris', melt=[
        ('minecraft:ancient_debris', 100, True), ('minecraft:netherite_scrap', 100, False)],
        ingot=('minecraft:netherite_scrap', 100)),
    'crimson_iron': dict(temp=1600, name='Molten Crimson Iron', mod=SG, melt=[
        (f'{SG}:crimson_iron_ingot', ING, False), (f'{SG}:crimson_iron_nugget', NUG, False), (f'{SG}:crimson_iron_block', BLK, False),
        (f'{SG}:raw_crimson_iron', ING, True), (f'{SG}:raw_crimson_iron_block', BLK, True), (f'{SG}:crimson_iron_ore', ING, True)],
        ingot=f'{SG}:crimson_iron_ingot', nugget=f'{SG}:crimson_iron_nugget', block=f'{SG}:crimson_iron_block'),
    'azure_silver': dict(temp=1600, name='Molten Azure Silver', mod=SG, melt=[
        (f'{SG}:azure_silver_ingot', ING, False), (f'{SG}:azure_silver_nugget', NUG, False), (f'{SG}:azure_silver_block', BLK, False),
        (f'{SG}:raw_azure_silver', ING, True), (f'{SG}:raw_azure_silver_block', BLK, True), (f'{SG}:azure_silver_ore', ING, True)],
        ingot=f'{SG}:azure_silver_ingot', nugget=f'{SG}:azure_silver_nugget', block=f'{SG}:azure_silver_block'),
    'blaze_gold': dict(temp=1800, name='Molten Blaze Gold', mod=SG, melt=[
        (f'{SG}:blaze_gold_ingot', ING, False), (f'{SG}:blaze_gold_nugget', NUG, False), (f'{SG}:blaze_gold_block', BLK, False)],
        ingot=f'{SG}:blaze_gold_ingot', nugget=f'{SG}:blaze_gold_nugget', block=f'{SG}:blaze_gold_block'),
    'crimson_steel': dict(temp=2000, name='Molten Crimson Steel', mod=SG, melt=[
        (f'{SG}:crimson_steel_ingot', ING, False), (f'{SG}:crimson_steel_nugget', NUG, False), (f'{SG}:crimson_steel_block', BLK, False)],
        ingot=f'{SG}:crimson_steel_ingot', nugget=f'{SG}:crimson_steel_nugget', block=f'{SG}:crimson_steel_block'),
    'azure_electrum': dict(temp=1900, name='Molten Azure Electrum', mod=SG, melt=[
        (f'{SG}:azure_electrum_ingot', ING, False), (f'{SG}:azure_electrum_nugget', NUG, False), (f'{SG}:azure_electrum_block', BLK, False)],
        ingot=f'{SG}:azure_electrum_ingot', nugget=f'{SG}:azure_electrum_nugget', block=f'{SG}:azure_electrum_block'),
    'tyrian_steel': dict(temp=2000, name='Molten Tyrian Steel', mod=SG, melt=[
        (f'{SG}:tyrian_steel_ingot', ING, False), (f'{SG}:tyrian_steel_nugget', NUG, False), (f'{SG}:tyrian_steel_block', BLK, False)],
        ingot=f'{SG}:tyrian_steel_ingot', nugget=f'{SG}:tyrian_steel_nugget', block=f'{SG}:tyrian_steel_block'),
    'diamond': dict(temp=1100, name='Molten Diamond', melt=[
        ('#c:gems/diamond', ING, False), ('#c:storage_blocks/diamond', BLK, False), ('#c:ores/diamond', ING, True)],
        gem='minecraft:diamond', plate='emp_engines:diamond_plate', block='minecraft:diamond_block'),
    'shulker': dict(temp=1200, name='Molten Shulker', melt=[('minecraft:shulker_shell', 100, False)]),
    'blaze': dict(temp=1000, name='Molten Blaze', melt=[('minecraft:blaze_rod', 400, False), ('minecraft:blaze_powder', 100, False)]),
    'magma_cream': dict(temp=1000, name='Molten Magma Cream', melt=[('minecraft:magma_cream', 100, False), ('minecraft:magma_block', 400, False)]),
    'ender': dict(temp=1000, name='Molten Ender', melt=[('minecraft:ender_pearl', 100, False)]),
    # Point Blank's gun metal: alloyed in the foundry from iron and copper (its crafting/smelting route is removed)
    'gun_metal': dict(temp=1100, name='Molten Gun Metal', mod='pointblank', melt=[
        ('pointblank:gunmetal_ingot', ING, False), ('pointblank:gunmetal_nugget', NUG, False)],
        ingot='pointblank:gunmetal_ingot', nugget='pointblank:gunmetal_nugget'),
    # sand melts at 1000° (coal, or charcoal with a fan): only a foundry makes molten glass, so fire bricks need tier 1
    'glass': dict(temp=1000, name='Molten Glass', melt=[
        ('#c:sands', 1000, False), ('#c:glass_blocks', 1000, False), ('#c:glass_panes', 250, False)],
        block=('minecraft:glass', 1000)),
    # Glue fluids: not melted from an item — a horse or deer rendered down in the foundry yields these (see
    # ControllerBlockEntity.hazard). Cast through a ball mould into horse/deer glue items.
    'horse_glue': dict(temp=300, name='Molten Horse Glue', melt=[]),
    'deer_glue': dict(temp=300, name='Molten Deer Glue', melt=[]),
}

# Melts into a fluid that isn't ours (no molten fluid, no casting): fluid id, temperature, then (ingredient, mB).
# Lava is the renewable mid-game fuel for lava heaters: netherrack with coal, cobblestone once fans add heat.
OTHER_MELTS = {
    'lava': ('minecraft:lava', [('#c:netherracks', 250, 1000), ('#c:cobblestones', 100, 1300)]),
}

# Foundry fuels by heat class: the item tags the controller reads (heats are in the server config, fuel section).
# Any other furnace fuel burns at otherFuelHeat; tag 'other' is only what EMI shows for it.
FUELS = {
    'coal': ['minecraft:coal', 'minecraft:coal_block'],
    'charcoal': ['minecraft:charcoal'],
    'blaze': ['minecraft:blaze_rod'],
    'other': ['#minecraft:planks', '#minecraft:logs_that_burn'],
}

# Mixed inside a foundry with a running fan: ([(metal, mB)...], (metal, mB), temperature)
ALLOYS = {
    'brass': ([('copper', 30), ('zinc', 10)], ('brass', 40), 900),
    'netherite': ([('ancient_debris', 40), ('gold', 36)], ('netherite', 9), 1500),
    'blaze_gold': ([('gold', 90), ('blaze', 200)], ('blaze_gold', 90), 1300),
    'crimson_steel': ([('crimson_iron', 810), ('blaze', 200), ('magma_cream', 100)], ('crimson_steel', 270), 1600),
    'azure_electrum': ([('azure_silver', 360), ('gold', 180), ('ender', 100)], ('azure_electrum', 90), 1500),
    # an ingot of iron and one of copper make one of gun metal, as Point Blank's own mesh did
    'gun_metal': ([('iron', 90), ('copper', 90)], ('gun_metal', 90), 1100),
    # meant for the pressure lid (tier 2.5); fire bricks until that exists
    'tyrian_steel': ([('crimson_steel', 90), ('azure_electrum', 90), ('shulker', 100), ('ancient_debris', 100)], ('tyrian_steel', 360), 1800),
}
ALLOY_MOD = {'gun_metal': 'pointblank', 'blaze_gold': SG, 'crimson_steel': SG, 'azure_electrum': SG, 'tyrian_steel': SG}

# Silent Gear part casting (was Silent Gear Metalworks): part, part type, gear type (Silent Gear's own, as in its
# part recipes), ingots' worth (Silent Gear Metalworks' counts), cast texture.
# Order matters: it is the cast item's model override order (CastItem.PARTS in Java).
SG_PARTS = [
    ('arrow_heads', 'main', 'arrow', 1, 'arrow'), ('axe_head', 'main', 'axe', 3, 'small_axe_head'),
    ('boot_plates', 'main', 'boots', 4, 'boots_plating'), ('bow_limbs', 'main', 'bow', 3, 'bow_limb'),
    ('bracelet_band', 'main', 'bracelet', 3, 'coin'), ('chestplate_plates', 'main', 'chestplate', 8, 'chestplate_plating'),
    ('crossbow_limbs', 'main', 'crossbow', 3, 'bow_limb'), ('dagger_blade', 'main', 'dagger', 1, 'small_blade'),
    ('excavator_head', 'main', 'excavator', 5, 'large_plate'), ('fishing_reel_and_hook', 'main', 'fishing_rod', 2, 'wire'),
    ('hammer_head', 'main', 'hammer', 6, 'hammer_head'), ('helmet_plates', 'main', 'helmet', 5, 'helmet_plating'),
    ('hoe_head', 'main', 'hoe', 2, 'adze_head'), ('katana_blade', 'main', 'katana', 3, 'broad_blade'),
    ('knife_blade', 'main', 'knife', 1, 'small_blade'), ('legging_plates', 'main', 'leggings', 7, 'leggings_plating'),
    ('machete_blade', 'main', 'machete', 3, 'broad_blade'), ('mattock_head', 'main', 'mattock', 4, 'adze_head'),
    ('necklace_chain', 'main', 'necklace', 3, 'maille'), ('paxel_head', 'main', 'paxel', 5, 'broad_axe_head'),
    ('pickaxe_head', 'main', 'pickaxe', 3, 'pick_head'), ('prospector_hammer_head', 'main', 'prospector_hammer', 2, 'hammer_head'),
    ('ring_shank', 'main', 'ring', 2, 'coin'), ('saw_blade', 'main', 'saw', 5, 'gear'),
    ('shear_blades', 'main', 'shears', 2, 'small_blade'), ('shield_plate', 'main', 'shield', 2, 'large_plate'),
    ('shovel_head', 'main', 'shovel', 1, 'adze_head'), ('sickle_blade', 'main', 'sickle', 3, 'small_blade'),
    ('slingshot_limbs', 'main', 'slingshot', 2, 'bow_limb'), ('spear_tip', 'main', 'spear', 1, 'arrow'),
    ('sword_blade', 'main', 'sword', 2, 'small_blade'), ('tip', 'tip', 'tool', 2, 'tool_binding'),
    ('rod', 'rod', 'tool', 2, 'tool_handle'), ('trident_prongs', 'main', 'trident', 3, 'broad_blade'),
]
BASE_PATTERNS = ['ingot', 'nugget', 'plate', 'gem', 'ball']

BLOCKS = {
    'fire_bricks': 'Fire Bricks', 'fire_brick_wall': 'Fire Brick Wall', 'foundry_controller': 'Foundry Controller', 'solid_fuel_heater': 'Solid Fuel Heater',
    'lava_heater': 'Lava Heater', 'air_duct': 'Air Intake', 'foundry_drain': 'Foundry Fluid Hatch', 'foundry_tap': 'Foundry Tap',
    'casting_table': 'Casting Table', 'casting_basin': 'Casting Basin (retired)',
    'item_input_hatch': 'Foundry Item Hatch', 'additive_input': 'Additive Input', 'foundry_glass': 'Reinforced Foundry Glass',
    'foundry_agitator': 'Foundry Agitator', 'melter': 'Melter',
}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def ingredient(s):
    return {'tag': s[1:]} if s.startswith('#') else {'item': s}


def conditions(mod):
    return {'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': mod}]} if mod else {}


def molten(m):
    return f'{NS}:molten_{m}'


def tex(p):
    return f'{NS}:block/{p}'


def bricks(tier):
    return 'minecraft:block/bricks' if tier == 1 else tex('fire_bricks')


# ---------------------------------------------------------------------------------------------------------------- models

# cast iron in the vanilla cauldron's exact palette (textures/block/foundry_iron: Create's industrial iron and girder
# recoloured to the cauldron's colours by tools/art/foundry_iron.py)
IRON, IRON_TOP = f'{NS}:block/foundry_iron/side', f'{NS}:block/foundry_iron/top'
SIDES = ('north', 'south', 'east', 'west')


def box(frm, to, tex_all, faces=None, **extra):
    """A model element with every face on one texture (uv from the element's position) unless overridden."""
    f = {d: {'texture': tex_all} for d in (*SIDES, 'up', 'down')}
    for d, v in (faces or {}).items():
        if v is None:
            f.pop(d, None)
        else:
            f[d] = v if isinstance(v, dict) else {'texture': v}
    return {'from': frm, 'to': to, 'faces': f, **extra}


def tap_model():
    return {
        'textures': {'particle': '#iron', 'iron': IRON, 'top': IRON_TOP, 'dark': 'minecraft:block/cauldron_inner',
                     'handle': f'{NS}:block/foundry_iron/handle'},
        'elements': [
            box([3, 3, 15], [13, 11, 16], '#iron', {'north': '#top'}),                            # flange on the source
            box([5, 5, 8], [11, 9, 15], '#iron', {'up': '#top'}),                                 # spout body
            box([6, 3, 8], [10, 5, 12], '#iron', {'down': '#dark', 'up': None}),                  # nozzle, open below
            box([7, 9, 11], [9, 11, 13], '#iron'),                                               # valve stem
            box([4, 11, 11], [12, 12, 13], '#handle', {d: {'texture': '#handle', 'uv': [0, 0, 6, 2]} for d in (*SIDES, 'up', 'down')}),
            box([7, 11, 8], [9, 12, 16], '#handle', {d: {'texture': '#handle', 'uv': [0, 2, 6, 4]} for d in (*SIDES, 'up', 'down')}),
        ],
        'display': {
            'gui': {'rotation': [30, 225, 0], 'translation': [2, 0, 0], 'scale': [0.8, 0.8, 0.8]},
            'ground': {'translation': [0, 3, -1], 'scale': [0.25, 0.25, 0.25]},
            'fixed': {'translation': [0, 0, -1], 'scale': [0.5, 0.5, 0.5]},
            'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
            'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 0.5, 0], 'scale': [0.4, 0.4, 0.4]},
            'firstperson_lefthand': {'rotation': [0, 135, 0], 'translation': [0, 0.5, 0], 'scale': [0.4, 0.4, 0.4]},
        },
    }


def melter_model():
    b, inner = '#bricks', '#inner'
    return {
        'parent': 'minecraft:block/block',
        'textures': {'particle': '#bricks', 'bricks': 'minecraft:block/bricks', 'inner': 'minecraft:block/cauldron_inner'},
        'elements': [
            box([0, 0, 0], [16, 4, 16], b, {'up': inner}),                                       # floor
            box([0, 4, 0], [16, 16, 2], b, {'south': inner}),                                    # north wall
            box([0, 4, 14], [16, 16, 16], b, {'north': inner}),                                  # south wall
            box([0, 4, 2], [2, 16, 14], b, {'east': inner, 'north': None, 'south': None}),       # west wall
            box([14, 4, 2], [16, 16, 14], b, {'west': inner, 'north': None, 'south': None}),     # east wall
        ],
    }


def table_model():
    leg = {d: {'texture': '#leg', 'uv': [6, 6, 10, 16]} for d in SIDES}
    leg.update(up={'texture': '#top'}, down={'texture': '#top'})
    bar = lambda: {'north': {'texture': '#leg', 'uv': [6, 5, 8, 11], 'rotation': 90},
                   'south': {'texture': '#leg', 'uv': [6, 5, 8, 11], 'rotation': 90},
                   'up': {'texture': '#leg', 'uv': [6, 5, 8, 11], 'rotation': 90},
                   'down': {'texture': '#leg', 'uv': [6, 5, 8, 11], 'rotation': 90},
                   'east': {'texture': '#leg', 'uv': [6, 5, 8, 7]}, 'west': {'texture': '#leg', 'uv': [6, 5, 8, 7]}}
    rim = lambda frm, to: box(frm, to, '#side', {'up': '#rim', 'down': None})
    return {
        'parent': 'minecraft:block/block',
        'textures': {'particle': '#side', 'side': f'{NS}:block/foundry_iron/side_plain', 'top': IRON_TOP, 'tray': 'minecraft:block/cauldron_inner',
                     'rim': 'minecraft:block/cauldron_top', 'bottom': 'minecraft:block/cauldron_bottom',
                     'leg': f'{NS}:block/foundry_iron/leg'},
        'elements': [
            box([0, 10, 0], [16, 15, 16], '#side', {'up': '#tray', 'down': '#bottom'}),             # the tray
            rim([0, 15, 0], [16, 16, 1]), rim([0, 15, 15], [16, 16, 16]),
            rim([0, 15, 1], [1, 16, 15]), rim([15, 15, 1], [16, 16, 15]),
            {'from': [1, 0, 1], 'to': [5, 10, 5], 'faces': leg}, {'from': [11, 0, 1], 'to': [15, 10, 5], 'faces': leg},
            {'from': [1, 0, 11], 'to': [5, 10, 15], 'faces': leg}, {'from': [11, 0, 11], 'to': [15, 10, 15], 'faces': leg},
        ],
    }


# ---------------------------------------------------------------------------------------------------------------- assets

def assets():
    bs, bm, im = os.path.join(ASSETS, 'blockstates'), os.path.join(ASSETS, 'models', 'block'), os.path.join(ASSETS, 'models', 'item')
    for d in (bs, bm, im):
        if os.path.isdir(d):
            for f in os.listdir(d):
                if f.endswith('.json'):
                    os.remove(os.path.join(d, f))

    write(f'{bm}/fire_bricks.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex('fire_bricks')}})
    write(f'{bs}/fire_bricks.json', {'variants': {'': {'model': f'{NS}:block/fire_bricks'}}})
    # Reinforced Foundry Glass: a window in any foundry's walls. Clear glass in an iron rim; Continuity joins the panes
    # (texture and connected tiles: tools/art/foundry_glass.py)
    write(f'{bm}/foundry_glass.json', {'parent': 'minecraft:block/cube_all', 'render_type': 'minecraft:cutout',
                                       'textures': {'all': tex('foundry_glass')}})
    write(f'{bs}/foundry_glass.json', {'variants': {'': {'model': f'{NS}:block/foundry_glass'}}})
    # Fire Brick Wall, laid out like vanilla's brick wall (a tier 2 foundry's corners)
    for m, parent in (('post', 'template_wall_post'), ('side', 'template_wall_side'), ('side_tall', 'template_wall_side_tall')):
        write(f'{bm}/fire_brick_wall_{m}.json', {'parent': f'minecraft:block/{parent}', 'textures': {'wall': tex('fire_bricks')}})
    write(f'{bm}/fire_brick_wall_inventory.json', {'parent': 'minecraft:block/wall_inventory', 'textures': {'wall': tex('fire_bricks')}})
    parts = [{'when': {'up': 'true'}, 'apply': {'model': f'{NS}:block/fire_brick_wall_post'}}]
    for side, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for h, m in (('low', 'side'), ('tall', 'side_tall')):
            a = {'model': f'{NS}:block/fire_brick_wall_{m}', 'uvlock': True}
            if y:
                a['y'] = y
            parts.append({'when': {side: h}, 'apply': a})
    write(f'{bs}/fire_brick_wall.json', {'multipart': parts})

    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for t in (1, 2):
        for lit in (False, True):
            name = f'controller_t{t}_{"on" if lit else "off"}'
            write(f'{bm}/{name}.json', {'parent': 'minecraft:block/orientable', 'textures': {
                'front': tex(f'tier{t}/controller_{"on" if lit else "off"}'), 'side': bricks(t), 'top': bricks(t)}})
            for f, y in rot.items():
                v = {'model': f'{NS}:block/{name}'}
                if y:
                    v['y'] = y
                variants[f'facing={f},lit={str(lit).lower()},tier={t}'] = v
    write(f'{bs}/foundry_controller.json', {'variants': variants})

    # Melter: an open brick tub (4 px floor, 2 px walls; MelterBlock's shape matches) that sits on a solid fuel heater.
    # The molten metal and items inside are drawn by ControllerRenderer. Placeholder art: vanilla bricks.
    write(f'{bm}/melter.json', melter_model())
    variants = {}
    for t in (1, 2):
        for lit in (False, True):
            for f, y in rot.items():
                v = {'model': f'{NS}:block/melter'}
                if y:
                    v['y'] = y
                variants[f'facing={f},lit={str(lit).lower()},tier={t}'] = v
    write(f'{bs}/melter.json', {'variants': variants})

    def part(block, model_for):
        variants = {}
        for t in (1, 2):
            for lit in (False, True):
                name, model = model_for(t, lit)
                write(f'{bm}/{name}.json', model)
                variants[f'lit={str(lit).lower()},tier={t}'] = {'model': f'{NS}:block/{name}'}
        write(f'{bs}/{block}.json', {'variants': variants})

    on = lambda lit: 'on' if lit else 'off'
    part('solid_fuel_heater', lambda t, lit: (f'solid_fuel_heater_{on(lit)}', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
        'side': tex(f'heater_{on(lit)}'), 'top': bricks(t), 'bottom': bricks(t)}}))
    part('lava_heater', lambda t, lit: (f'lava_heater_t{t}_{on(lit)}', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
        'side': tex(f'lava_heater_{on(lit)}'), 'top': bricks(t), 'bottom': bricks(t)}}))
    part('air_duct', lambda t, lit: (f'air_duct_t{t}_{on(lit)}', {'parent': 'minecraft:block/cube_all', 'textures': {
        'all': tex(f'tier{t}/duct_{on(lit)}')}}))
    part('foundry_drain', lambda t, lit: (f'drain_t{t}_{on(lit)}', {'parent': 'minecraft:block/cube_column', 'textures': {
        'side': tex(f'tier{t}/drain_{on(lit)}'), 'end': bricks(t)}}))
    # New wall parts. Placeholder: reuse the drain texture until item_input_hatch / additive_input textures are drawn.
    part('item_input_hatch', lambda t, lit: (f'item_input_hatch_t{t}_{on(lit)}', {'parent': 'minecraft:block/cube_column', 'textures': {
        'side': tex(f'tier{t}/drain_{on(lit)}'), 'end': bricks(t)}}))
    part('additive_input', lambda t, lit: (f'additive_input_t{t}_{on(lit)}', {'parent': 'minecraft:block/cube_column', 'textures': {
        'side': tex(f'tier{t}/drain_{on(lit)}'), 'end': bricks(t)}}))

    # Tap: an iron spout in Create's style (valve on top), the same at both tiers. Source to the south, pours at z 8..12.
    write(f'{bm}/tap.json', tap_model())
    variants = {}
    for t in (1, 2):
        for f, y in rot.items():
            v = {'model': f'{NS}:block/tap'}
            if y:
                v['y'] = y
            variants[f'facing={f},tier={t}'] = v
    write(f'{bs}/foundry_tap.json', {'variants': variants})

    # Casting table: an iron tray on girder legs. The retired basin keeps its old model.
    write(f'{bm}/casting_table.json', table_model())
    write(f'{bs}/casting_table.json', {'variants': {'': {'model': f'{NS}:block/casting_table'}}})
    write(f'{bm}/casting_basin.json', {'parent': f'{NS}:block/template/basin', 'textures': {
        'top': tex('casting/basin_top'), 'side': tex('casting/basin_side'), 'bottom': tex('casting/basin_bottom')}})
    write(f'{bs}/casting_basin.json', {'variants': {'': {'model': f'{NS}:block/casting_basin'}}})
    # Foundry Agitator: the block is drawn by AgitatorRenderer (the spinning OBJ drums in models/block/agitator/, from
    # tools/art/agitator.py); the block state model only gives the breaking particles
    write(f'{bm}/foundry_agitator.json', {'textures': {'particle': tex('agitator')}})
    write(f'{bs}/foundry_agitator.json', {'variants': {f'size={n}': {'model': f'{NS}:block/foundry_agitator'} for n in range(1, 6)}})
    # A cauldron holding molten metal looks like any cauldron (the metal is drawn by CastingRenderer)
    write(f'{bs}/molten_cauldron.json', {'variants': {'': {'model': 'minecraft:block/cauldron'}}})

    item_parent = {'fire_bricks': 'fire_bricks', 'fire_brick_wall': 'fire_brick_wall_inventory', 'foundry_controller': 'controller_t1_off', 'solid_fuel_heater': 'solid_fuel_heater_off',
                   'lava_heater': 'lava_heater_t2_off', 'air_duct': 'air_duct_t1_off', 'foundry_drain': 'drain_t1_off',
                   'foundry_tap': 'tap', 'casting_table': 'casting_table', 'casting_basin': 'casting_basin',
                   'item_input_hatch': 'item_input_hatch_t1_off', 'additive_input': 'additive_input_t1_off',
                   'foundry_glass': 'foundry_glass', 'melter': 'melter'}
    for item, model in item_parent.items():
        write(f'{im}/{item}.json', {'parent': f'{NS}:block/{model}'})

    # the agitator item: the 1x1 drum (an OBJ model can't be a parent, so the item model loads it itself)
    write(f'{im}/foundry_agitator.json', {'parent': 'minecraft:block/block', 'loader': 'neoforge:obj',
                                          'model': f'{NS}:models/block/agitator/agitator_1_single.obj', 'flip_v': True,
                                          'automatic_culling': False, 'shade_quads': True, 'render_type': 'minecraft:cutout',
                                          'textures': {'texture': tex('agitator'), 'particle': tex('agitator')}})
    write(f'{im}/fire_clay.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'minecraft:item/clay_ball'}})
    write(f'{im}/fire_brick.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/fire_brick'}})
    # glue textures: deer/horse glue balls (cream / darker honey), animal glue bottle
    write(f'{im}/crushed_calcite.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'minecraft:item/sugar'}})
    write(f'{im}/horse_glue.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/horse_glue'}})
    write(f'{im}/deer_glue.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/deer_glue'}})
    write(f'{im}/animal_glue.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/animal_glue'}})
    for kind in ('gold_cast', 'sand_cast'):
        overrides = []
        # each shape's own texture, carved from the moulded item's silhouette by tools/art/casts.py
        shapes = [(p, p) for p in BASE_PATTERNS] + [('part_' + part, 'part_' + part) for part, _, _, _, _ in SG_PARTS]
        for i, (name, texture) in enumerate(shapes):
            if i == 0:
                continue
            write(f'{im}/{kind}_{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{kind}_{texture}'}})
            overrides.append({'predicate': {f'{NS}:pattern': i}, 'model': f'{NS}:item/{kind}_{name}'})
        write(f'{im}/{kind}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{kind}_ingot'},
                                    'overrides': overrides})

    for m in METALS:
        write(f'{bm}/molten_{m}.json', {'textures': {'particle': tex('fluid/molten_still')}})
        write(f'{bs}/molten_{m}.json', {'variants': {'': {'model': f'{NS}:block/molten_{m}'}}})
        write(f'{im}/molten_{m}_bucket.json', {'parent': 'neoforge:item/bucket', 'loader': 'neoforge:fluid_container',
                                                 'fluid': molten(m)})

    lang = {'itemGroup.tieredfoundry': 'Tiered Foundry'}
    for b, n in BLOCKS.items():
        lang[f'block.{NS}.{b}'] = n
    lang[f'block.{NS}.molten_cauldron'] = 'Cauldron'
    lang[f'item.{NS}.fire_clay'] = 'Fire Clay'
    lang[f'item.{NS}.fire_brick'] = 'Fire Brick'
    lang[f'item.{NS}.crushed_calcite'] = 'Crushed Calcite'
    lang[f'item.{NS}.horse_glue'] = 'Horse Glue'
    lang[f'item.{NS}.deer_glue'] = 'Deer Glue'
    lang[f'item.{NS}.animal_glue.super'] = 'Super Glue'
    lang[f'item.{NS}.animal_glue.honey'] = 'Honey Glue'
    lang[f'message.{NS}.glue_super'] = 'Super Glue'
    lang[f'message.{NS}.glue_honey'] = 'Honey Glue'
    for kind, n in (('gold_cast', 'Gold'), ('sand_cast', 'Sand')):
        lang[f'item.{NS}.{kind}'] = f'{n} Cast'
        for p in BASE_PATTERNS:
            lang[f'item.{NS}.{kind}.{p}'] = f'{n} {p.title()} Cast'
        lang[f'item.{NS}.{kind}.part'] = f'{n} %s Cast'
    for m, d in METALS.items():
        lang[f'fluid.{NS}.molten_{m}'] = d['name']
        lang[f'fluid_type.{NS}.molten_{m}'] = d['name']
        lang[f'block.{NS}.molten_{m}'] = d['name']
        lang[f'item.{NS}.molten_{m}_bucket'] = f'{d["name"]} Bucket'
    lang.update({
        'tooltip.tieredfoundry.gold_cast': 'Reusable. Place on a casting table and pour.',
        'tooltip.tieredfoundry.sand_cast': 'Breaks after one pour.',
        'message.tieredfoundry.not_linked': 'Not part of a formed foundry',
        'message.tieredfoundry.filter_set': 'Only accepts %s',
        'message.tieredfoundry.filter_cleared': 'Filter cleared',
        'screen.tieredfoundry.title': 'Brick Foundry',
        'screen.tieredfoundry.title_fire': 'Fire Brick Foundry',
        'screen.tieredfoundry.title_unformed': 'Brick Foundry (not formed)',
        'screen.tieredfoundry.title_melter': 'Melter',
        'screen.tieredfoundry.title_melter_unformed': 'Melter (not formed)',
        'screen.tieredfoundry.help_melter': 'Place it on top of a Solid Fuel Heater. Put fuel in, then the metal to melt; a Foundry Tap on its side pours into a casting table below.',
        'screen.tieredfoundry.help': 'Build behind it: an air interior up to 7×7×8 over a floor of heaters, ringed by bricks (air intakes in the ring), walls of bricks and fluid hatches, brick walls up every corner, all one kind of brick.',
        'screen.tieredfoundry.mb': '%s',
        'screen.tieredfoundry.total': 'Total %s / %s',
        'screen.tieredfoundry.pours_first': 'Fluid hatches pour this first',
        'screen.tieredfoundry.click_bottom': 'Click to pour this first',
        'screen.tieredfoundry.heat': 'Heat %s° (heading for %s°)',
        'screen.tieredfoundry.max_heat': 'These bricks take up to %s°',
        'screen.tieredfoundry.heat_loss': 'Loses %s° a second when the heaters stop (better bricks and more fans: slower)',
        'screen.tieredfoundry.fan': 'Fan blowing at %s RPM: hotter',
        'screen.tieredfoundry.no_fan': 'No fan: blow a Create fan into an air intake for more heat',
        'screen.tieredfoundry.agitator': '%s×%s agitator at %s RPM: alloying on',
        'screen.tieredfoundry.agitator_slow': 'Agitator at %s RPM: too slow to mix',
        'screen.tieredfoundry.no_agitator': 'No agitator: alloying needs a %s-layer Foundry Agitator turning inside',
        'screen.tieredfoundry.lava': 'Lava %s / %s mB',
        'screen.tieredfoundry.lava_hint': 'Fill through a fluid hatch in the ring around the heaters (the bottom row)',
        'screen.tieredfoundry.burning': 'Burning: %s%% of this fuel left',
        'screen.tieredfoundry.not_burning': 'Not burning',
        'screen.tieredfoundry.fans': '%s fans blowing at %s RPM',
        'message.tieredfoundry.port_lava': 'Lava input (ring around the heaters)',
        'message.tieredfoundry.port_molten': 'Molten metal in and out',
        'screen.tieredfoundry.melts_at': 'Melts at %s°',
        'screen.tieredfoundry.melts_to': 'Into %s of %s',
        'screen.tieredfoundry.too_cold': 'Too cold to melt yet',
        'screen.tieredfoundry.full_yield': '%s° for %s× yield',
        'status.tieredfoundry.unchecked': 'Checking…',
        'status.tieredfoundry.ok': 'Running',
        'status.tieredfoundry.no_interior': 'The block behind the controller must be air (the inside of the foundry)',
        'status.tieredfoundry.too_wide': 'The inside is wider than 7 blocks',
        'status.tieredfoundry.blocked_interior': 'Something is in the way inside the foundry',
        'status.tieredfoundry.bad_floor': 'Floor block at %s must be a heater: the whole floor under the inside is heaters',
        'status.tieredfoundry.bad_ring': 'Block at %s, in the ring around the heaters, must be bricks, an air intake, or a fluid hatch (lava input)',
        'status.tieredfoundry.bad_corner': 'Corner at %s must be a wall of the foundry\'s bricks (Brick Wall, or Fire Brick Wall for fire bricks)',
        'status.tieredfoundry.mixed_heaters': 'Mixed heaters at %s: the floor is all solid fuel heaters or all lava heaters',
        'status.tieredfoundry.bad_wall': 'Wall block at %s must be bricks, a fluid hatch or another hatch',
        'status.tieredfoundry.two_controllers': 'A second controller is in the wall at %s',
        'status.tieredfoundry.mixed_bricks': 'Mixed bricks at %s: use one kind throughout',
        'status.tieredfoundry.shared_part': 'The block at %s belongs to another foundry',
        'status.tieredfoundry.no_heaters': 'No heaters in the floor',
        'status.tieredfoundry.melter_no_heater': 'Needs a Solid Fuel Heater under it',
        'status.tieredfoundry.lava_needs_fire_bricks': 'Lava heaters only work in a fire brick foundry',
        'status.tieredfoundry.no_fuel': 'Out of fuel: put fuel in a solid fuel heater',
        'status.tieredfoundry.no_lava': 'Out of lava: pipe lava into a fluid hatch in the ring around the heaters',
        'status.tieredfoundry.no_fuel_or_lava': 'Out of fuel and lava',
        'status.tieredfoundry.full': 'Full: drain some metal out',
        'status.tieredfoundry.too_hot_for_tier': '%s needs hotter bricks than these',
        'status.tieredfoundry.needs_more_heat': '%s needs more heat (better fuel, a fan or lava)',
        'status.tieredfoundry.needs_agitator': 'Ready to alloy: put a %s-layer Foundry Agitator up the middle of the inside and turn it',
        'status.tieredfoundry.agitator_size': 'Agitator off-centre: move it to where a %s-wide drum fits the inside',
        'status.tieredfoundry.agitator_layers': 'Agitator too short: this foundry needs %s layers, the top one level with the top of the inside',
        'status.tieredfoundry.agitator_top': 'Agitator too low: its top layer must be level with the top of the inside, under the shaft',
        'status.tieredfoundry.agitator_slow': 'Agitator too slow: turn it at %s RPM or more (or it is overstressed)',
        'emi.category.tieredfoundry.melting': 'Foundry Melting',
        'emi.category.tieredfoundry.alloying': 'Foundry Alloying',
        'emi.category.tieredfoundry.casting_table': 'Table Casting',
        'emi.category.tieredfoundry.casting_basin': 'Cauldron Casting',
        'emi.tieredfoundry.temp': 'Temp: %s°C',
        'emi.tieredfoundry.temp_fan': '%s°C + fan',
        'emi.tieredfoundry.ore': 'Ore up to ×%s',
        'emi.tieredfoundry.alloy_temp': '%s°, needs an agitator',
        'emi.tieredfoundry.needs': '%s°C: %s',
        'emi.tieredfoundry.amount': '%s mB',
        'emi.tieredfoundry.fans': '×%s',
        'emi.tieredfoundry.fans_tip': '%s encased fan(s) blowing into an air intake at 256 RPM (slower fans add less heat)',
        'emi.tieredfoundry.fuel_tip': 'Fuel for the heaters: this or anything hotter',
        'emi.tieredfoundry.lava_tip': 'Lava piped into a fluid hatch in the ring around the heaters',
        'emi.tieredfoundry.agitator_tip': 'A turning Foundry Agitator inside mixes the metals',
        'emi.tieredfoundry.too_hot': '%s°C: hotter than any foundry gets',
        'emi.tieredfoundry.brick.1': 'Bricks',
        'emi.tieredfoundry.brick.2': 'Fire Bricks',
        'emi.info.tieredfoundry.sand_cast': 'Put an ingot, nugget, plate, gem or Silent Gear part on a casting table, then click it with sand: you get the item back and a sand cast that breaks after one pour.',
        'emi.info.tieredfoundry.structure1': 'Foundry: put the controller in a wall facing out. Behind it, an inside of air up to 7×7 and 8 tall.',
        'emi.info.tieredfoundry.structure2': 'Floor under the inside: all heaters (solid fuel or lava). Around it, a ring of bricks; air intakes go in this ring. Walls all round: bricks, Reinforced Foundry Glass, fluid hatches or item hatches. Every corner, top to bottom, is a wall block: Brick Wall (Fire Brick Wall in a fire brick foundry).',
        'emi.info.tieredfoundry.structure3': 'One kind of brick throughout. Vanilla bricks: tier 1, any solid fuel heats to 1000°, up to 1600° with Create fans blowing into air intakes. Ores melt to ×1.5 at their melting point and +10% per 100° hotter, up to ×2.',
        'emi.info.tieredfoundry.structure4': 'Fire bricks (Fire Clay on a casting table glazed with 250 mB of molten glass, 4 to a block): tier 2, lava heaters at 1600°, up to 2000° with fans, and they hold heat longer. Fuel use grows by one heater\'s worth per 9 heaters.',
        'emi.info.tieredfoundry.melter1': 'Melter: a one-block foundry for casting your first metal tools. Place it on a Solid Fuel Heater and fuel it: it melts like a brick foundry with no fans (any solid fuel, 1000°, ores ×1.5), only slower, with 3 slots and room for 1000 mB.',
        'emi.info.tieredfoundry.melter2': 'It can\'t make alloys. A Foundry Tap on its side pours into a casting table or cauldron below.',
        'emi.info.tieredfoundry.structure5': 'Alloying needs a Foundry Agitator turning inside: a column up the middle, the top layer level with the top of the inside and turned from above by a shaft or gearbox. Its drum is the largest odd square that fits the inside (1×1, 3×3 or 5×5) and it needs as many layers as it is wide, or the full inside height in a lower foundry. At least 16 RPM; faster and bigger mixes more, and each layer adds stress.',
        'emi.info.tieredfoundry.casting1': 'A tap on a fluid hatch pours into the casting table or cauldron below: click it or pulse it with redstone. Molten metal in a cauldron cools into a block; take it by hand or with a hopper underneath.',
        'emi.info.tieredfoundry.casting2': 'Sneak-click a casting table or molten cauldron with a filled bucket or tank to only accept that fluid; sneak-click with an empty hand to clear.',
    })
    lang.update(ponder_lang())
    write(os.path.join(ASSETS, 'lang', 'en_us.json'), lang)


def ponder_lang():
    """Ponder looks texts up as <modid>.ponder.<scene>.text_<n>, numbered in the order each scene shows them."""
    src = open(os.path.join(ROOT, '..', 'java', 'dev', 'empengines', NS, 'client', 'ponder',
                            'FoundryScenes.java'), encoding='utf-8').read()
    out = {}
    for body in re.split(r'public static void \w+\(SceneBuilder', src)[1:]:
        m = re.search(r'title\("(\w+)", "([^"]+)"\)', body)
        if not m:
            continue
        out[f'{NS}.ponder.{m.group(1)}.header'] = m.group(2)
        for i, t in enumerate(re.findall(r'\.text\("([^"]+)"\)', body), 1):
            out[f'{NS}.ponder.{m.group(1)}.text_{i}'] = t
    return out


# ------------------------------------------------------------------------------------------------------------------ data

def data():
    for sub in ('recipe', 'loot_table'):
        d = os.path.join(DATA, sub)
        if os.path.isdir(d):
            shutil.rmtree(d)
    rec = os.path.join(DATA, 'recipe')

    for b in BLOCKS:
        write(os.path.join(DATA, 'loot_table', 'blocks', f'{b}.json'), {
            'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{b}'}],
                                                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    # a molten cauldron is a cauldron: it drops one
    write(os.path.join(DATA, 'loot_table', 'blocks', 'molten_cauldron.json'), {
        'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:cauldron'}],
                                               'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    write(os.path.join(ROOT, 'data', 'minecraft', 'tags', 'block', 'mineable', 'pickaxe.json'),
          {'values': [f'{NS}:{b}' for b in BLOCKS] + [f'{NS}:molten_cauldron']})
    for kind in ('block', 'item'):   # so it connects like any wall, and counts as one for recipes
        write(os.path.join(ROOT, 'data', 'minecraft', 'tags', kind, 'walls.json'), {'values': [f'{NS}:fire_brick_wall']})

    for m in METALS:
        write(os.path.join(ROOT, 'data', 'c', 'tags', 'fluid', f'molten_{m}.json'),
              {'values': [molten(m), molten(m) + '_flowing']})

    for m, d in METALS.items():
        mod = d.get('mod')
        for ing, amount, ore in d['melt']:
            name = ing.replace('#', '').replace(':', '_').replace('/', '_')
            r = {'type': f'{NS}:melting', 'ingredient': ingredient(ing), 'result': {'id': molten(m), 'amount': amount},
                 'temperature': d['temp']}
            if ore:
                r['ore'] = True
            item_mod = None if ing.startswith('#') else ing.split(':')[0]
            need = mod or (item_mod if item_mod not in ('minecraft', NS) else None)
            write(f'{rec}/melting/{m}/{name}.json', {**conditions(need), **r})
        for kind, pattern, amount in (('ingot', 'ingot', ING), ('nugget', 'nugget', NUG), ('plate', 'plate', ING), ('gem', 'gem', ING), ('block', None, BLK)):
            out = d.get(kind)
            if not out:
                continue
            if isinstance(out, tuple):
                out, amount = out
            r = {'type': f'{NS}:casting', 'block': 'basin' if pattern is None else 'table'}
            if pattern:
                r['pattern'] = pattern
            r['fluid'] = {'tag': f'c:molten_{m}', 'amount': amount}
            r['result'] = {'id': out, 'count': 1}
            out_mod = out.split(':')[0]
            need = mod or (out_mod if out_mod not in ('minecraft', NS) else None)
            write(f'{rec}/casting/{m}/{kind}.json', {**conditions(need), **r})

    for name, (fluid, melts) in OTHER_MELTS.items():
        for ing, amount, temp in melts:
            iname = ing.replace('#', '').replace(':', '_').replace('/', '_')
            write(f'{rec}/melting/{name}/{iname}.json', {'type': f'{NS}:melting', 'ingredient': ingredient(ing),
                                                       'result': {'id': fluid, 'amount': amount}, 'temperature': temp})
    for name, items in FUELS.items():
        write(os.path.join(DATA, 'tags', 'item', 'fuels', f'{name}.json'), {'values': items})

    # Fire Clay on a casting table, glazed with our own molten glass (not the tag: no other mod's glass skips tier 1)
    write(f'{rec}/casting/glass/fire_brick.json', {'type': f'{NS}:casting', 'block': 'table', 'cast': {'item': f'{NS}:fire_clay'},
                                                   'fluid': {'fluid': molten('glass'), 'amount': 250},
                                                   'result': {'id': f'{NS}:fire_brick', 'count': 1}})

    # Glue chain: a ball mould casts molten horse/deer glue into the matching glue item; the two craft into animal glue.
    write(f'{rec}/casting/horse_glue.json', {'type': f'{NS}:casting', 'block': 'table', 'pattern': 'ball',
                                             'fluid': {'fluid': molten('horse_glue'), 'amount': 90}, 'result': {'id': f'{NS}:horse_glue', 'count': 1}})
    write(f'{rec}/casting/deer_glue.json', {'type': f'{NS}:casting', 'block': 'table', 'pattern': 'ball',
                                            'fluid': {'fluid': molten('deer_glue'), 'amount': 90}, 'result': {'id': f'{NS}:deer_glue', 'count': 1}})
    write(f'{rec}/crafting/animal_glue.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                               'ingredients': [ingredient(f'{NS}:horse_glue'), ingredient(f'{NS}:deer_glue'), ingredient('#c:plates/iron')],
                                               'result': {'id': f'{NS}:animal_glue', 'count': 1}})
    # a slime ball is the "ball" the ball mould is made against (sand or gold cast over it, as with any shape)
    write(os.path.join(ROOT, 'data', NS, 'tags', 'item', 'balls.json'), {'values': ['minecraft:slime_ball']})

    for name, (ins, out, temp) in ALLOYS.items():
        write(f'{rec}/alloying/{name}.json', {**conditions(ALLOY_MOD.get(name)), 'type': f'{NS}:alloying',
                                              'inputs': [{'tag': f'c:molten_{m}', 'amount': a} for m, a in ins],
                                              'result': {'id': molten(out[0]), 'amount': out[1]}, 'temperature': temp})

    for part, part_type, gear_type, count, _ in SG_PARTS:
        write(f'{rec}/part_casting/{part}.json', {**conditions(SG), 'type': f'{NS}:part_casting', 'part': f'{SG}:{part}',
                                                  'part_type': f'{SG}:{part_type}', 'gear_type': f'{SG}:{gear_type}',
                                                  'material_count': count})

    def shaped(name, pattern, key, result, count=1):
        write(f'{rec}/crafting/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern,
                                              'key': {k: ingredient(v) for k, v in key.items()},
                                              'result': {'id': result, 'count': count}})

    # the bricks are now Low Heat Mechanisms, and a Melter at the bottom: the foundry grows out of the melter
    shaped('foundry_controller', ['LCL', 'CGC', 'LML'], {'L': '#emp_engines:low_heat_mechanisms', 'C': '#c:ingots/copper', 'G': 'minecraft:glass_pane',
                                                         'M': f'{NS}:melter'}, f'{NS}:foundry_controller')
    shaped('solid_fuel_heater', ['BBB', 'BFB', 'BBB'], {'B': 'minecraft:brick', 'F': 'minecraft:furnace'}, f'{NS}:solid_fuel_heater')
    shaped('melter', ['B B', 'BCB', 'BFB'], {'B': 'minecraft:brick', 'C': 'minecraft:cauldron', 'F': 'minecraft:blast_furnace'}, f'{NS}:melter')
    shaped('fire_bricks', ['FF', 'FF'], {'F': f'{NS}:fire_brick'}, f'{NS}:fire_bricks')
    shaped('foundry_glass', ['III', 'IGI', 'III'], {'I': '#c:ingots/iron', 'G': '#c:glass_blocks/colorless'}, f'{NS}:foundry_glass', 4)
    shaped('fire_brick_wall', ['FFF', 'FFF'], {'F': f'{NS}:fire_bricks'}, f'{NS}:fire_brick_wall', 6)
    write(f'{rec}/stonecutting/fire_brick_wall.json', {'type': 'minecraft:stonecutting', 'ingredient': {'item': f'{NS}:fire_bricks'},
                                                        'result': {'id': f'{NS}:fire_brick_wall', 'count': 1}})
    write(f'{rec}/stonecutting/crushed_calcite.json', {'type': 'minecraft:stonecutting', 'ingredient': {'item': 'minecraft:calcite'},
                                                        'result': {'id': f'{NS}:crushed_calcite', 'count': 4}})
    shaped('lava_heater', ['FFF', 'PSP', 'FFF'], {'F': f'{NS}:fire_bricks', 'P': 'create:fluid_pipe', 'S': f'{NS}:solid_fuel_heater'}, f'{NS}:lava_heater')
    shaped('air_duct', ['BIB', 'I I', 'BIB'], {'B': 'minecraft:brick', 'I': 'minecraft:iron_bars'}, f'{NS}:air_duct')
    shaped('foundry_drain', ['B B', 'C C', 'B B'], {'B': 'minecraft:brick', 'C': '#c:ingots/copper'}, f'{NS}:foundry_drain')   # Foundry Fluid Hatch
    shaped('item_input_hatch', ['BBB', 'BHB', 'BBB'], {'B': 'minecraft:brick', 'H': 'minecraft:hopper'}, f'{NS}:item_input_hatch')
    shaped('additive_input', ['BBB', 'BDB', 'BBB'], {'B': 'minecraft:brick', 'D': 'minecraft:dropper'}, f'{NS}:additive_input')
    # iron: the tap is a spout with a valve, the table a tray of iron plates on girders (the basin is retired: use a cauldron)
    shaped('foundry_tap', ['IPI', ' I '], {'I': '#c:ingots/iron', 'P': '#c:plates/iron'}, f'{NS}:foundry_tap')
    # Foundry Agitator (placeholder recipe): a Create whisk on a shaft, between iron sheets. One per layer.
    shaped('foundry_agitator', [' S ', 'PWP', ' P '], {'S': 'create:shaft', 'W': 'create:whisk', 'P': '#c:plates/iron'}, f'{NS}:foundry_agitator')
    shaped('casting_table', ['PPP', 'G G', 'G G'], {'P': '#c:plates/iron', 'G': 'create:metal_girder'}, f'{NS}:casting_table')
    write(f'{rec}/crafting/fire_clay.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                             'ingredients': [{'item': 'minecraft:clay_ball'}, {'tag': 'minecraft:sand'}, {'item': 'minecraft:gravel'}],
                                             'result': {'id': f'{NS}:fire_clay', 'count': 1}})
    write(f'{rec}/mixing/fire_clay.json', {'type': 'create:mixing',
                                           'ingredients': [{'item': 'minecraft:clay_ball'}, {'tag': 'minecraft:sand'}, {'item': 'minecraft:gravel'}],
                                           'results': [{'id': f'{NS}:fire_clay', 'count': 2}]})


if __name__ == '__main__':
    assets()
    data()
    n = sum(len(f) for _, _, f in os.walk(ROOT))
    print(f'wrote Tiered Foundry JSON ({n} resource files in total)')
