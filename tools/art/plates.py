"""Item textures for the plates our mods add (emp_engines:<material>_plate): a flat sheet seen at an angle, the
same shape for every material, coloured from a five-step palette (light to dark) plus an outline colour.

  py -3 tools/art/plates.py      (writes mods/emp_engines/src/main/resources/assets/emp_engines/textures/item/)
"""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / 'mods/emp_engines/src/main/resources/assets/emp_engines/textures/item'

# material: (light, light-mid, mid, mid-dark, dark), outline
PALETTES = {
    'diamond': (['d8fff8', 'a1fbe8', '4aedd9', '2cc0b4', '1a8f87'], '0f5a56'),
    'netherite': (['8a7f80', '6e6466', '5a5052', '4a4042', '3b3335'], '1e1819'),
}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def plate(colours, outline):
    c = [rgb(h) for h in colours]
    o = rgb(outline)
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    # a sheet leaning back: each row from y=4 to y=11 shifts one pixel right every two rows
    rows = list(range(4, 12))
    for i, y in enumerate(rows):
        x0 = 1 + (len(rows) - 1 - i) // 2
        x1 = x0 + 11
        for x in range(x0, x1 + 1):
            edge = x in (x0, x1) or y in (rows[0], rows[-1])
            if edge:
                col = o
            elif y == rows[0] + 1:
                col = c[0]                       # lit top edge
            elif y == rows[-1] - 1:
                col = c[4]                       # shadowed bottom edge
            elif x == x1 - 1:
                col = c[3]
            elif x == x0 + 1:
                col = c[1]
            else:
                col = c[2]
            im.putpixel((x, y), col)
    # a glint across the face
    for x, y in ((5, 6), (6, 6), (7, 7)):
        im.putpixel((x, y), c[0])
    # thickness: the front lip below the bottom edge
    y = rows[-1] + 1
    for x in range(1, 13):
        im.putpixel((x, y), c[4] if 1 < x < 12 else o)
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, (colours, outline) in PALETTES.items():
        plate(colours, outline).save(OUT / f'{name}_plate.png')
        print(OUT / f'{name}_plate.png')


if __name__ == '__main__':
    main()
