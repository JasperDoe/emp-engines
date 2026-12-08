"""Metal dust sprites for Empyrean Engines.

The dust shape comes from Mekanism's dust sprites (MIT licence, see tools/art/dust_base/MEKANISM_LICENSE.txt).
A dust either uses a base sprite as it is, or is recoloured from one: the base sprite's shades are mapped, light to
dark, onto the colours of a reference texture (usually that metal's ingot), so a new metal only needs a line in DUSTS.

  py -3 tools/art/dusts.py <create jar>
"""
import io, sys, zipfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
BASE = Path(__file__).resolve().parent / 'dust_base'
OUT = ROOT / 'mods/emp_engines/src/main/resources/assets/emp_engines/textures/item'

# dust id -> (base sprite in dust_base, reference texture in the given jar to take colours from, or None to keep as is)
DUSTS = {
    'copper_dust': ('mek_dust_copper.png', None),
    'zinc_dust':   ('mek_dust_copper.png', 'assets/create/textures/item/zinc_ingot.png'),
    'brass_dust':  ('mek_dust_copper.png', 'assets/create/textures/item/brass_ingot.png'),
}


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def ramp(img):
    """The distinct opaque colours of an image, light to dark."""
    cols = {p[:3] for p in img.convert('RGBA').getdata() if p[3] > 0}
    return sorted(cols, key=lum, reverse=True)


def recolour(base, ref):
    src, dst = ramp(base), ramp(ref)
    pick = {c: dst[round(i * (len(dst) - 1) / max(1, len(src) - 1))] for i, c in enumerate(src)}
    out = base.convert('RGBA').copy()
    out.putdata([(*pick[p[:3]], p[3]) if p[3] > 0 else p for p in out.getdata()])
    return out


def main(jar):
    OUT.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(jar) as z:
        for name, (base, ref) in DUSTS.items():
            img = Image.open(BASE / base).convert('RGBA')
            if ref:
                img = recolour(img, Image.open(io.BytesIO(z.read(ref))))
            img.save(OUT / f'{name}.png')
            print('wrote', name)


if __name__ == '__main__':
    main(sys.argv[1])
