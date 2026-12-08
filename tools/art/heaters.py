#!/usr/bin/env python3
"""Tiered Foundry heater faces (the side texture of both heaters; top and bottom stay the foundry's bricks).

    python tools/art/heaters.py [<minecraft 1.21.1 client jar>]

Solid Fuel Heater: vanilla bricks with a cast-iron stove front in the cauldron's palette (the foundry's ironwork):
a riveted frame, a fire door with grate bars over the firebox, and an ash-pit door with a draft vent underneath.
Off, the grate shows a cold bed of ash and dead coals; lit, the coals glow and flames lick up behind the bars
(4-frame flicker), and the ash-pit vent glows.

Lava Heater: the fire brick texture with a copper feed pipe across the top (Create fluid pipe colours) dropping into
an iron-framed sight glass. Off, the glass shows a cooled dark crust; lit, it shows vanilla lava, animated with
vanilla lava's own frames and timing.

With no jar given it uses the Minecraft resources jar from any of our mods' build folders, like tiered_foundry.py.
"""
import io
import json
import os
import random
import sys
import zipfile

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
TEX = os.environ.get('TF_TEX') or os.path.join(ROOT, 'mods', 'tieredfoundry', 'src', 'main', 'resources', 'assets',
                                                'tieredfoundry', 'textures', 'block')

# vanilla cauldron colours, dark to light (as foundry_iron.py and tiered_foundry.py)
CAULDRON = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in
            ('27272b', '2d2d32', '343438', '3f3e42', '494848', '4f4f4f', '595858', '5d5d5d', '676161')]
COPPER_LIGHT, COPPER, COPPER_DARK, COPPER_DEEP = (227, 130, 108), (192, 107, 78), (144, 73, 49), (106, 52, 36)
HOLE = (16, 11, 10)
ASH = [(38, 35, 34), (52, 48, 46), (68, 63, 60), (84, 79, 75)]
EMBER = [(70, 14, 6), (122, 28, 8), (178, 52, 10), (222, 96, 18), (247, 150, 36), (255, 206, 82), (255, 240, 170)]


def px(im, x, y, c):
    im.putpixel((x, y), c[:3] + (255,))


def rect(im, x1, y1, x2, y2, c):
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            px(im, x, y, c)


def bevel(im, x1, y1, x2, y2, light, dark, corner):
    """A 1 px frame, lit from the top left (vanilla's light direction)."""
    for x in range(x1, x2 + 1):
        px(im, x, y1, light)
        px(im, x, y2, dark)
    for y in range(y1, y2 + 1):
        px(im, x1, y, light)
        px(im, x2, y, dark)
    px(im, x2, y1, corner)
    px(im, x1, y2, corner)


# ------------------------------------------------------------------------------------------------ solid fuel heater

GRATE_BARS = (5, 8, 11)          # vertical bars across the firebox
FIRE = (4, 4, 12, 9)              # firebox opening x1, y1, x2, y2
VENT = ((5, 12), (7, 12), (9, 12), (11, 12))   # draft holes in the ash-pit door


def stove_frame(bricks):
    im = bricks.copy()
    C = CAULDRON
    # outer cast frame, x 2..13, y 2..14
    rect(im, 2, 2, 13, 14, C[4])
    bevel(im, 2, 2, 13, 14, C[7], C[1], C[4])
    # fire door surround
    bevel(im, 3, 3, 12, 10, C[2], C[6], C[4])
    # ash-pit door, x 3..12, y 11..13
    rect(im, 4, 11, 12, 13, C[3])
    bevel(im, 3, 11, 12, 13, C[6], C[1], C[3])
    # rivets
    for x, y in ((3, 2), (12, 2), (2, 14), (13, 14)):
        px(im, x, y, C[8])
    # door handle on the ash pit
    px(im, 12, 12, C[8])
    return im


def stove_off(bricks):
    im = stove_frame(bricks)
    x1, y1, x2, y2 = FIRE
    rect(im, x1, y1, x2, y2, HOLE)
    # cold bed: dead coal lumps (coal-block blacks with a grey edge) sitting in grey ash on the grate
    rng = random.Random(7)
    coal = [(22, 22, 24), (34, 34, 38), (58, 58, 62)]
    heights = [2, 1, 2, 2, 1, 2, 3, 2, 1]
    for i, x in enumerate(range(x1, x2 + 1)):
        h = heights[i]
        for d in range(h):
            y = y2 - d
            px(im, x, y, coal[0] if d < h - 1 else coal[1])
        if rng.random() < 0.5:
            px(im, x, y2 - h + 1, coal[2])         # lit edge on top of a lump
        px(im, x, y2, ASH[rng.randrange(1, 4)] if rng.random() < 0.45 else coal[0])
    for x in GRATE_BARS:
        for y in range(y1, y2 + 1):
            px(im, x, y, CAULDRON[5])
        px(im, x, y1, CAULDRON[7])
    for x, y in VENT:
        px(im, x, y, HOLE)
    return im


def stove_on(bricks, frame):
    im = stove_frame(bricks)
    x1, y1, x2, y2 = FIRE
    rng = random.Random(100 + frame)
    for x in range(x1, x2 + 1):
        flame = rng.randint(1, 4)                     # how far the flames reach up this column
        for y in range(y1, y2 + 1):
            depth = y2 - y                            # 0 at the coal bed
            if depth == 0:
                c = EMBER[rng.choice((4, 5, 5, 6))]
            elif depth == 1:
                c = EMBER[rng.choice((3, 4, 5))]
            elif depth <= flame:
                c = EMBER[max(1, 5 - depth + rng.randint(-1, 0))]
            else:
                c = EMBER[0] if depth == flame + 1 else HOLE
            px(im, x, y, c)
    for x in GRATE_BARS:
        for y in range(y1, y2 + 1):
            px(im, x, y, CAULDRON[3] if y < y2 - 1 else (96, 52, 40))   # bars dark against the fire, hot at the bed
        px(im, x, y1, CAULDRON[7])
    for i, (x, y) in enumerate(VENT):
        px(im, x, y, EMBER[2 + (i + frame) % 3])
    # warm light spilling onto the frame lip under the firebox
    for x in range(x1, x2 + 1):
        if x not in GRATE_BARS:
            px(im, x, y2 + 1, (110, 70, 56))
    return im


# ------------------------------------------------------------------------------------------------ lava heater

GLASS = (4, 8, 11, 13)          # sight glass x1, y1, x2, y2


def lava_frame(fire_bricks):
    im = fire_bricks.copy()
    # copper feed pipe across the top (rows 2..5), with couplings that tile across neighbouring heaters
    for x in range(16):
        px(im, x, 2, COPPER_DARK)
        px(im, x, 3, COPPER_LIGHT)
        px(im, x, 4, COPPER)
        px(im, x, 5, COPPER_DEEP)
    for cx in (0, 15):               # coupling rings at the block edges
        for y in range(1, 7):
            px(im, cx, y, COPPER_DARK if y in (1, 6) else (COPPER_LIGHT if cx == 0 else COPPER_DEEP))
    # drop pipe from the feed into the glass frame
    for y in (6, 7):
        px(im, 7, y, COPPER_LIGHT)
        px(im, 8, y, COPPER_DARK)
    # iron sight-glass frame, x 3..12, y 7..14
    C = CAULDRON
    rect(im, 3, 7, 12, 14, C[4])
    bevel(im, 3, 7, 12, 14, C[7], C[1], C[4])
    px(im, 7, 7, COPPER)             # where the drop pipe enters
    px(im, 8, 7, COPPER_DARK)
    for x, y in ((3, 7), (12, 7), (3, 14), (12, 14)):
        px(im, x, y, C[8])
    return im


def lava_off(fire_bricks, lava0):
    im = lava_frame(fire_bricks)
    x1, y1, x2, y2 = GLASS
    crust = [(26, 16, 15), (38, 22, 18), (52, 28, 20), (72, 34, 22)]
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            l = sum(lava0.getpixel((x, y))[:3]) / 765
            px(im, x, y, crust[min(3, int(l * 4))])
    for x, y in ((6, 11), (7, 11), (9, 12)):   # a few dull red cracks
        px(im, x, y, (96, 30, 16))
    px(im, x1, y1, (70, 64, 66))                # glass glint
    return im


def lava_on(fire_bricks, lava_frame_img):
    im = lava_frame(fire_bricks)
    x1, y1, x2, y2 = GLASS
    for x in range(x1, x2 + 1):
        for y in range(y1, y2 + 1):
            px(im, x, y, lava_frame_img.getpixel((x, y)))
    px(im, x1, y1, (255, 236, 190))             # glass glint
    # warm reflection on the frame's inner lip
    for x in range(x1, x2 + 1):
        px(im, x, y2 + 1, (112, 72, 58))
    return im


# ------------------------------------------------------------------------------------------------ output

def save(im, name, mcmeta=None):
    path = os.path.join(TEX, name)
    im.save(path)
    meta = path + '.mcmeta'
    if mcmeta is not None:
        with open(meta, 'w', newline='\n') as f:
            json.dump(mcmeta, f, indent=2)
            f.write('\n')
    elif os.path.exists(meta):
        os.remove(meta)


def strip(frames):
    out = Image.new('RGBA', (16, 16 * len(frames)))
    for i, f in enumerate(frames):
        out.paste(f, (0, 16 * i))
    return out


def main(jar):
    z = zipfile.ZipFile(jar)
    read = lambda p: Image.open(io.BytesIO(z.read('assets/minecraft/textures/block/' + p))).convert('RGBA')
    bricks = read('bricks.png')
    lava = read('lava_still.png')
    lava_meta = json.loads(z.read('assets/minecraft/textures/block/lava_still.png.mcmeta'))
    lava_frames = [lava.crop((0, 16 * i, 16, 16 * i + 16)) for i in range(lava.height // 16)]
    fire_bricks = Image.open(os.path.join(TEX, 'fire_bricks.png')).convert('RGBA')

    save(stove_off(bricks), 'heater_off.png')
    save(strip([stove_on(bricks, i) for i in range(4)]), 'heater_on.png',
         {'animation': {'frametime': 3, 'frames': [0, 1, 2, 3, 2, 1]}})
    save(lava_off(fire_bricks, lava_frames[0]), 'lava_heater_off.png')
    save(strip([lava_on(fire_bricks, f) for f in lava_frames]), 'lava_heater_on.png', lava_meta)
    print('wrote solid fuel and lava heater faces (off + animated on)')


def find_client_jar():
    import glob
    hits = sorted(glob.glob(os.path.join(ROOT, 'mods', '*', 'build', 'moddev', 'artifacts', '*client-extra*.jar')))
    return hits[-1] if hits else None


if __name__ == '__main__':
    jar = sys.argv[1] if len(sys.argv) > 1 else find_client_jar()
    if not jar:
        sys.exit('No Minecraft client jar found: build one of the mods once (tools/build-mods.ps1), or pass its path.\n' + __doc__)
    main(jar)
