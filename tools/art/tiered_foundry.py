#!/usr/bin/env python3
"""Tiered Foundry block faces: a copper-framed window, a drain hole and an air grate, drawn onto the foundry's own
bricks (vanilla bricks for tier 1, the fire brick texture for tier 2), so the controller, drains and ducts sit
in the wall like part of it. Placeholder art.

    python tools/art/tiered_foundry.py [<minecraft 1.21.1 client jar>]

With no jar given it uses the Minecraft resources jar from any of our mods' build folders
(mods/*/build/moddev/artifacts/*client-extra*.jar), so update-client.bat can run it on its own.

Also the Fire Brick item: the vanilla brick item in the fire brick block's colours.
The jar is only read for bricks.png, the blast furnace front (off and lit) and the brick item. The controller's centre is
the vanilla blast furnace's grille box in the cauldron's iron colours; lit, the grille glows and flickers exactly like the
vanilla blast furnace's.
"""
import io
import json
import os
import sys
import zipfile

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
TEX = os.path.join(ROOT, 'mods', 'tieredfoundry', 'src', 'main', 'resources', 'assets', 'tieredfoundry', 'textures', 'block')

COPPER_LIGHT, COPPER, COPPER_DARK, COPPER_DEEP = (227, 130, 108), (192, 107, 78), (144, 73, 49), (106, 52, 36)
IRON_LIGHT, IRON, IRON_DARK = (197, 197, 197), (156, 156, 156), (84, 84, 84)
HOLE = (16, 11, 10)


def px(im, x, y, c):
    im.putpixel((x, y), c + (255,) if len(c) == 3 else c)


def rect(im, x1, y1, x2, y2, c):
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            px(im, x, y, c)


def bevel(im, x1, y1, x2, y2, light, dark, mid):
    """A 1 px frame, lit from the top left."""
    for x in range(x1, x2 + 1):
        px(im, x, y1, light)
        px(im, x, y2, dark)
    for y in range(y1, y2 + 1):
        px(im, x1, y, light)
        px(im, x2, y, dark)
    px(im, x2, y1, mid)
    px(im, x1, y2, mid)


# the part of the vanilla blast furnace front used for the controller: its grille box (x 3..12, y 6..13)
BLAST_BOX = (3, 6, 13, 14)
# vanilla cauldron colours, dark to light (as tools/art/foundry_iron.py), so the box matches the foundry's ironwork
CAULDRON = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in
            ('27272b', '2d2d32', '343438', '3f3e42', '494848', '4f4f4f', '595858', '5d5d5d', '676161')]


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def blast_front(bg, off, lit_frame=None):
    """The controller centre: the vanilla blast furnace's grille box (10x8) set into the bricks where it sits in
    the vanilla texture, its iron recoloured shade for shade to the cauldron's palette. The slots stay black when off;
    lit, they take the vanilla glow, so the grille flickers like the vanilla blast furnace's."""
    x0, y0, x1, y1 = BLAST_BOX
    shades = sorted({round(lum(off.getpixel((x, y)))) for x in range(x0, x1) for y in range(y0, y1)
                     if lum(off.getpixel((x, y))) > 40})
    box = Image.new('RGBA', (x1 - x0, y1 - y0))
    for x in range(x0, x1):
        for y in range(y0, y1):
            c = off.getpixel((x, y))
            if lit_frame is not None and lit_frame.getpixel((x, y)) != c:
                c = lit_frame.getpixel((x, y))[:3]
            elif lum(c) > 40:
                c = CAULDRON[round(shades.index(round(lum(c))) / max(1, len(shades) - 1) * (len(CAULDRON) - 1))]
            box.putpixel((x - x0, y - y0), c[:3] + (255,))
    im = bg.copy()
    im.paste(box, (x0, y0))
    return im


def drain(bg, lit):
    im = bg.copy()
    # octagonal copper rim around a hole
    rim = [(5, 3), (6, 3), (7, 3), (8, 3), (9, 3), (10, 3), (4, 4), (11, 4), (3, 5), (12, 5), (3, 6), (12, 6),
           (3, 7), (12, 7), (3, 8), (12, 8), (3, 9), (12, 9), (3, 10), (12, 10), (4, 11), (11, 11),
           (5, 12), (6, 12), (7, 12), (8, 12), (9, 12), (10, 12)]
    for x, y in rim:
        top_left = y < 8 and x < 8 or y < 5 or x < 4
        px(im, x, y, COPPER_LIGHT if top_left else COPPER_DARK)
    for x, y in [(4, 3), (11, 3), (3, 4), (12, 4), (3, 11), (12, 11), (4, 12), (11, 12)]:
        px(im, x, y, COPPER)
    for y in range(4, 12):
        lo, hi = (5, 10) if y in (4, 11) else (4, 11)
        for x in range(lo, hi + 1):
            px(im, x, y, HOLE)
    if lit:
        for x, y, c in [(5, 10, (196, 70, 12)), (6, 10, (232, 120, 24)), (7, 10, (250, 170, 50)), (8, 10, (250, 170, 50)),
                        (9, 10, (232, 120, 24)), (10, 10, (196, 70, 12)), (6, 11, (196, 70, 12)), (7, 11, (232, 120, 24)),
                        (8, 11, (232, 120, 24)), (9, 11, (196, 70, 12)), (6, 9, (120, 40, 10)), (9, 9, (120, 40, 10))]:
            px(im, x, y, c)
    else:
        for x in range(5, 11):
            px(im, x, 11 if 5 < x < 10 else 10, (34, 26, 24))
    return im


def duct(bg, lit):
    im = bg.copy()
    bevel(im, 2, 2, 13, 13, IRON_DARK, IRON_LIGHT, IRON)
    back = (34, 42, 52) if lit else (22, 20, 20)
    rect(im, 3, 3, 12, 12, back)
    for x in (4, 7, 10):   # three iron bars with a lit edge
        for y in range(3, 13):
            px(im, x, y, IRON_LIGHT)
            px(im, x + 1, y, IRON_DARK)
    for x in range(3, 13):   # cross brace
        px(im, x, 7, IRON)
        px(im, x, 8, IRON_DARK)
    if lit:
        for x, y in [(6, 4), (9, 5), (12, 10), (6, 11), (3, 5)]:
            px(im, x, y, (120, 160, 200))
    return im


def save(im, rel, mcmeta=None):
    path = os.path.join(TEX, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)
    if mcmeta is not None:
        with open(path + '.mcmeta', 'w', newline='\n') as f:
            json.dump(mcmeta, f, indent=2)
            f.write('\n')
    elif os.path.exists(path + '.mcmeta'):
        os.remove(path + '.mcmeta')


def fire_brick_item(brick_item, fire_bricks):
    """The vanilla brick item recoloured with the fire brick block's palette (shade for shade, by brightness)."""
    pal = sorted({c[:3] for c in fire_bricks.getdata() if c[3]}, key=sum)
    src = sorted({c[:3] for c in brick_item.getdata() if c[3]}, key=sum)
    to = {c: pal[min(len(pal) - 1, round(i * (len(pal) - 1) / max(1, len(src) - 1)))] for i, c in enumerate(src)}
    out = Image.new('RGBA', brick_item.size)
    for x in range(brick_item.width):
        for y in range(brick_item.height):
            c = brick_item.getpixel((x, y))
            if c[3]:
                out.putpixel((x, y), to[c[:3]] + (c[3],))
    return out


def main(jar):
    z = zipfile.ZipFile(jar)
    read = lambda p: Image.open(io.BytesIO(z.read('assets/minecraft/textures/block/' + p))).convert('RGBA')
    off = read('blast_furnace_front.png')
    on = read('blast_furnace_front_on.png')
    on_meta = json.loads(z.read('assets/minecraft/textures/block/blast_furnace_front_on.png.mcmeta'))
    frames = [on.crop((0, i * 16, 16, i * 16 + 16)) for i in range(on.height // 16)]
    backgrounds = {1: read('bricks.png'), 2: Image.open(os.path.join(TEX, 'fire_bricks.png')).convert('RGBA')}
    for tier, bg in backgrounds.items():
        save(blast_front(bg, off), f'tier{tier}/controller_off.png')
        strip = Image.new('RGBA', (16, 16 * len(frames)))
        for i, f in enumerate(frames):
            strip.paste(blast_front(bg, off, f), (0, i * 16))
        save(strip, f'tier{tier}/controller_on.png', on_meta)
        save(drain(bg, False), f'tier{tier}/drain_off.png')
        save(drain(bg, True), f'tier{tier}/drain_on.png')
        save(duct(bg, False), f'tier{tier}/duct_off.png')
        save(duct(bg, True), f'tier{tier}/duct_on.png')
    item = Image.open(io.BytesIO(z.read('assets/minecraft/textures/item/brick.png'))).convert('RGBA')
    path = os.path.join(TEX, '..', 'item', 'fire_brick.png')
    fire_brick_item(item, backgrounds[2]).save(path)
    print('wrote controller, drain and duct faces for tiers 1 and 2, and the fire brick item')


def find_client_jar():
    import glob
    hits = sorted(glob.glob(os.path.join(ROOT, 'mods', '*', 'build', 'moddev', 'artifacts', '*client-extra*.jar')))
    return hits[-1] if hits else None


if __name__ == '__main__':
    jar = sys.argv[1] if len(sys.argv) > 1 else find_client_jar()
    if not jar:
        sys.exit('No Minecraft client jar found: build one of the mods once (tools/build-mods.ps1), or pass its path.\n' + __doc__)
    main(jar)
