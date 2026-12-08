"""Reinforced Foundry Glass: clear glass in a two-pixel iron rim (the vanilla cauldron's rim), with connected
textures for Continuity, so a wall of it reads as one big window framed in iron.

  py -3 tools/art/foundry_glass.py [Minecraft client jar]   (default: the client-extra jar any mod build leaves behind)

Writes, under mods/tieredfoundry/src/main/resources/assets/tieredfoundry/:
  textures/block/foundry_glass.png              the block on its own (rim all round): what shows without Continuity
  optifine/ctm/foundry_glass/0..46.png          the 47 tiles of OptiFine's "ctm" layout
  optifine/ctm/foundry_glass/foundry_glass.properties
Where two panes touch, the rim between them goes; at an inside corner a 2x2 rivet plate stays, as on vanilla glass.
"""
import glob
import io
import os
import sys
import zipfile

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
ASSETS = os.path.join(ROOT, 'mods', 'tieredfoundry', 'src', 'main', 'resources', 'assets', 'tieredfoundry')
RIM = 2

# OptiFine "ctm" tile index -> (top, bottom, left, right edge drawn; top-left, top-right, bottom-left, bottom-right
# inside-corner drawn), read off the tile layout Continuity's own glass uses
T, F = True, False
TILES = {
    0: (T, T, T, T, F, F, F, F), 1: (T, T, T, F, F, F, F, F), 2: (T, T, F, F, F, F, F, F), 3: (T, T, F, T, F, F, F, F),
    4: (T, F, T, F, F, F, F, T), 5: (T, F, F, T, F, F, T, F), 6: (F, F, T, F, F, T, F, T), 7: (T, F, F, F, F, F, T, T),
    8: (F, F, F, F, T, F, T, T), 9: (F, F, F, F, T, T, T, F), 10: (F, F, F, F, F, T, F, T), 11: (F, F, F, F, F, F, T, T),
    12: (T, F, T, T, F, F, F, F), 13: (T, F, T, F, F, F, F, F), 14: (T, F, F, F, F, F, F, F), 15: (T, F, F, T, F, F, F, F),
    16: (F, T, T, F, F, T, F, F), 17: (F, T, F, T, T, F, F, F), 18: (F, T, F, F, T, T, F, F), 19: (F, F, F, T, T, F, T, F),
    20: (F, F, F, F, F, T, T, T), 21: (F, F, F, F, T, T, F, T), 22: (F, F, F, F, T, T, F, F), 23: (F, F, F, F, T, F, T, F),
    24: (F, F, T, T, F, F, F, F), 25: (F, F, T, F, F, F, F, F), 26: (F, F, F, F, F, F, F, F), 27: (F, F, F, T, F, F, F, F),
    28: (F, F, T, F, F, T, F, F), 29: (T, F, F, F, F, F, F, T), 30: (F, F, T, F, F, F, F, T), 31: (T, F, F, F, F, F, T, F),
    32: (F, F, F, F, F, F, F, T), 33: (F, F, F, F, F, F, T, F), 34: (F, F, F, F, T, F, F, T), 35: (F, F, F, F, F, T, T, F),
    36: (F, T, T, T, F, F, F, F), 37: (F, T, T, F, F, F, F, F), 38: (F, T, F, F, F, F, F, F), 39: (F, T, F, T, F, F, F, F),
    40: (F, T, F, F, T, F, F, F), 41: (F, F, F, T, F, F, T, F), 42: (F, T, F, F, F, T, F, F), 43: (F, F, F, T, T, F, F, F),
    44: (F, F, F, F, F, T, F, F), 45: (F, F, F, F, T, F, F, F), 46: (F, F, F, F, T, T, T, T),
}


def vanilla(jar, name):
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read(f'assets/minecraft/textures/block/{name}.png'))).convert('RGBA')


def tile(rim, glass, flags):
    top, bottom, left, right, tl, tr, bl, br = flags
    out = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    # the glass: vanilla's streaks, without its own outline
    for y in range(1, 15):
        for x in range(1, 15):
            c = glass.getpixel((x, y))
            if c[3]:
                out.putpixel((x, y), c)
    for y in range(16):
        for x in range(16):
            edge = (top and y < RIM) or (bottom and y >= 16 - RIM) or (left and x < RIM) or (right and x >= 16 - RIM)
            corner = ((tl and x < RIM and y < RIM) or (tr and x >= 16 - RIM and y < RIM)
                      or (bl and x < RIM and y >= 16 - RIM) or (br and x >= 16 - RIM and y >= 16 - RIM))
            if edge or corner:
                out.putpixel((x, y), rim.getpixel((x, y)))
    return out


def main(jar):
    rim = vanilla(jar, 'cauldron_top')   # its outer two pixels are the cauldron's iron rim
    glass = vanilla(jar, 'glass')
    os.makedirs(os.path.join(ASSETS, 'textures', 'block'), exist_ok=True)
    tile(rim, glass, TILES[0]).save(os.path.join(ASSETS, 'textures', 'block', 'foundry_glass.png'))
    ctm = os.path.join(ASSETS, 'optifine', 'ctm', 'foundry_glass')
    os.makedirs(ctm, exist_ok=True)
    for i, flags in TILES.items():
        tile(rim, glass, flags).save(os.path.join(ctm, f'{i}.png'))
    with open(os.path.join(ctm, 'foundry_glass.properties'), 'w', newline='\n') as f:
        f.write('# Reinforced Foundry Glass: connected textures (Continuity / OptiFine). Made by tools/art/foundry_glass.py\n'
                'method=ctm\nmatchBlocks=tieredfoundry:foundry_glass\ntiles=0-46\nconnect=block\n')
    print('Reinforced Foundry Glass: 1 texture + 47 connected tiles written under', ASSETS)


def find_client_jar():
    hits = sorted(glob.glob(os.path.join(ROOT, 'mods', '*', 'build', 'moddev', 'artifacts', '*client-extra*.jar')))
    return hits[-1] if hits else None


if __name__ == '__main__':
    jar = sys.argv[1] if len(sys.argv) > 1 else find_client_jar()
    if not jar:
        sys.exit('No Minecraft client jar found: build one of the mods once (tools/build-mods.ps1), or pass its path.\n' + __doc__)
    main(jar)
