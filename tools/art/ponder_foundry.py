"""Writes the Ponder schematics for the Tiered Foundry scenes.

Run: python tools/art/ponder_foundry.py   (needs: pip install nbtlib)
- .../assets/tieredfoundry/ponder/foundry.nbt     tier 1: bricks, solid fuel heaters, 7 x 5 x 7
- .../assets/tieredfoundry/ponder/foundry_t2.nbt  tier 2: fire bricks, lava heaters, a lava port, 7 x 5 x 7
- .../assets/tieredfoundry/ponder/melter.nbt  the Melter: a solid fuel heater (2,1,2) under the melter (2,2,2), a tap on
  its west side (1,2,2) facing west over a casting table (1,1,2), 5 x 3 x 5 (not mirrored)
- .../assets/tieredfoundry/ponder/foundry_agitator.nbt  tier 1 without the casting side, with a 3-layer Foundry
  Agitator up the middle of the inside (3, 2..4, 3), a vertical shaft (3, 5, 3) and a creative motor facing down
  (3, 6, 3), 7 x 7 x 7
The scenes' texts go into the lang file from tools/foundry/gen.py, which reads FoundryScenes.java.

Ponder's camera looks at the north and west faces, so everything a scene points at faces north or west. The layout is
written below with z mirrored (z -> 6-z) when written out, giving:
  inside: air x 2..4, z 2..4, y 2..4; heaters under it at y 1; brick ring at y 1 with an air intake at (2,1,1) and an
  encased fan at (2,1,0) blowing south into it; walls y 2..4, brick walls up the corners;
  controller (3,2,1) facing north; fluid hatches (1,3,4) and (1,3,2) in the west wall with taps (0,3,4) and (0,3,2)
  facing west, over a casting table (0,2,4) and a cauldron (0,2,2), each standing on industrial iron at y 1;
  tier 2 only: a lava hatch in the ring around the heaters at (1,1,3).
"""
import os

import nbtlib
from nbtlib.tag import Compound, Int, List, String

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "tieredfoundry", "src", "main")
OUT = os.path.join(ROOT, "resources", "assets", "tieredfoundry", "ponder")
TOP = 4   # highest wall row


def build(tier, agitator=False):
    palette, blocks = [], []

    def state(name, **props):
        key = (name, tuple(sorted(props.items())))
        for i, p in enumerate(palette):
            if p[0] == key:
                return i
        palette.append((key, name, props))
        return len(palette) - 1

    flip = {'north': 'south', 'south': 'north'}

    def put(x, y, z, name, **props):   # mirrored: see the module docstring
        props = {flip.get(k, k): (flip.get(v, v) if k == 'facing' else v) for k, v in props.items()}
        blocks.append((x, y, 6 - z, state(name, **props)))

    T = dict(tier=str(tier), lit="false")
    brick = "minecraft:bricks" if tier == 1 else "tieredfoundry:fire_bricks"
    wall = "minecraft:brick_wall" if tier == 1 else "tieredfoundry:fire_brick_wall"
    heater = "tieredfoundry:solid_fuel_heater" if tier == 1 else "tieredfoundry:lava_heater"
    ports = set() if agitator else {(1, 3, 2), (1, 3, 4)}

    for x in range(7):
        for z in range(7):
            put(x, 0, z, "minecraft:polished_andesite" if (x + z) % 2 == 0 else "minecraft:andesite")
    for x in range(1, 6):
        for z in range(1, 6):
            inside = 2 <= x <= 4 and 2 <= z <= 4
            if x in (1, 5) and z in (1, 5):   # corner walls, joined to the bricks beside them (tall below another wall)
                for y in range(1, TOP + 1):
                    h = 'tall' if y < TOP else 'low'
                    put(x, y, z, wall, up='true', waterlogged='false',
                        east=h if x == 1 else 'none', west=h if x == 5 else 'none',
                        south=h if z == 1 else 'none', north=h if z == 5 else 'none')
                continue
            if inside:
                put(x, 1, z, heater, **T)
                continue
            if (x, z) == (2, 5):
                put(x, 1, z, "tieredfoundry:air_duct", **T)
            elif (x, z) == (1, 3) and tier == 2:   # lava input: a fluid port in the ring around the heaters
                put(x, 1, z, "tieredfoundry:foundry_drain", **T)
            else:
                put(x, 1, z, brick)
            for y in range(2, TOP + 1):
                if (x, y, z) == (3, 2, 5):
                    put(x, y, z, "tieredfoundry:foundry_controller", facing="south", **T)
                elif (x, y, z) in ports:
                    put(x, y, z, "tieredfoundry:foundry_drain", **T)
                else:
                    put(x, y, z, brick)
    if agitator:
        for y in range(2, TOP + 1):
            put(3, y, 3, "tieredfoundry:foundry_agitator", size="3")
        put(3, TOP + 1, 3, "create:shaft", axis="y")
        put(3, TOP + 2, 3, "create:creative_motor", facing="down")
    else:
        put(2, 1, 6, "create:encased_fan", facing="north")
        for z, target in ((2, "tieredfoundry:casting_table"), (4, "minecraft:cauldron")):
            put(0, 1, z, "create:industrial_iron_block")
            put(0, 2, z, target)
            put(0, 3, z, "tieredfoundry:foundry_tap", facing="west", tier=str(tier))
    height = TOP + 3 if agitator else TOP + 1

    root = Compound({
        "DataVersion": Int(3955),
        "size": List[Int]([Int(7), Int(height), Int(7)]),
        "palette": List[Compound]([
            Compound({"Name": String(name), **({"Properties": Compound({k: String(v) for k, v in props.items()})} if props else {})})
            for _, name, props in palette]),
        "blocks": List[Compound]([
            Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(s)}) for x, y, z, s in blocks]),
        "entities": List[Compound]([]),
    })
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, "foundry_agitator.nbt" if agitator else "foundry.nbt" if tier == 1 else "foundry_t2.nbt")
    nbtlib.File(root).save(path, gzipped=True)
    print("schematic written:", path, len(blocks), "blocks")


def build_melter():
    palette, blocks = [], []

    def put(x, y, z, name, **props):
        key = (name, tuple(sorted(props.items())))
        if key not in palette:
            palette.append(key)
        blocks.append((x, y, z, palette.index(key)))

    T = dict(tier="1", lit="false")
    for x in range(5):
        for z in range(5):
            put(x, 0, z, "minecraft:polished_andesite" if (x + z) % 2 == 0 else "minecraft:andesite")
    put(2, 1, 2, "tieredfoundry:solid_fuel_heater", **T)
    put(2, 2, 2, "tieredfoundry:melter", facing="north", **T)
    put(1, 2, 2, "tieredfoundry:foundry_tap", facing="west", tier="1")
    put(1, 1, 2, "tieredfoundry:casting_table")

    root = Compound({
        "DataVersion": Int(3955),
        "size": List[Int]([Int(5), Int(3), Int(5)]),
        "palette": List[Compound]([
            Compound({"Name": String(name), **({"Properties": Compound({k: String(v) for k, v in props})} if props else {})})
            for name, props in palette]),
        "blocks": List[Compound]([
            Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(s)}) for x, y, z, s in blocks]),
        "entities": List[Compound]([]),
    })
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, "melter.nbt")
    nbtlib.File(root).save(path, gzipped=True)
    print("schematic written:", path, len(blocks), "blocks")


if __name__ == "__main__":
    build(1)
    build(2)
    build(1, agitator=True)
    build_melter()
