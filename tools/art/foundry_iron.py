"""Recolours Create's industrial iron, girder pole and valve handle into the vanilla cauldron's palette, for the foundry
tap and casting table (textures/block/foundry_iron). Needs Pillow; give it the source PNGs' folder.

Run: python tools/art/foundry_iron.py <folder with industrial_iron_block.png, industrial_iron_block_top.png,
     girder_pole_side.png, valve_handle_copper.png>
"""
import os
import sys

from PIL import Image

# vanilla 1.21.1 cauldron textures' colours, dark to light (measured from cauldron_side/top/inner/bottom)
RAMP = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in
        ('27272b', '2d2d32', '343438', '3f3e42', '494848', '4f4f4f', '595858', '5d5d5d', '676161')]
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'mods', 'tieredfoundry', 'src', 'main', 'resources',
                   'assets', 'tieredfoundry', 'textures', 'block', 'foundry_iron')


def lum(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def recolour(src, dst, lo, hi):
    """Each shade of the source, by brightness rank, becomes a ramp colour between lo and hi."""
    im = Image.open(src).convert('RGBA')
    shades = sorted({round(lum(p)) for p in im.getdata() if p[3] > 0})
    out = im.copy()
    for y in range(im.height):
        for x in range(im.width):
            p = im.getpixel((x, y))
            if p[3]:
                r = shades.index(round(lum(p))) / max(1, len(shades) - 1)
                out.putpixel((x, y), RAMP[lo + round(r * (hi - lo))] + (255,))
    out.save(dst)


if __name__ == '__main__':
    src = sys.argv[1]
    os.makedirs(OUT, exist_ok=True)
    for name, out, lo, hi in (('industrial_iron_block', 'side', 1, 8), ('industrial_iron_block_top', 'top', 1, 8),
                              ('girder_pole_side', 'leg', 0, 7), ('valve_handle_copper', 'handle', 2, 8)):
        recolour(os.path.join(src, name + '.png'), os.path.join(OUT, out + '.png'), lo, hi)
    print('wrote', OUT)
