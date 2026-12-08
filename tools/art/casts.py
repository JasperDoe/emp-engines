"""Cast textures: a full gold/sand cast plate with the exact silhouette of the item it moulds carved out of it.

Silent Gear parts use the part item's own base layer (layer0 of silentgear:models/item/<part>.json), so the cooled
part drawn in the cast (CastingRenderer, same transform as the cast) fills the hole pixel for pixel. Base shapes use
the vanilla/Create item they are named after.

  py -3 tools/art/casts.py <silent-gear.jar> <create.jar> <vanilla items dir: iron_ingot, iron_nugget, diamond, slime_ball>
"""
import io, json, sys, zipfile, random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / 'mods/tieredfoundry/src/main/resources/assets/tieredfoundry/textures/item'
FIT = OUT.parents[1] / 'cast_fit.json'
PALETTES = {  # light rim, mids, dark rim (from the original gold/sand ingot casts)
    # gold: smooth, a soft diagonal shade from light to mid with only a few speckles (smooth=True)
    'gold': dict(light=0xfeffbd, mids=[0xfdf55f, 0xfce24e, 0xf4c730], dark=0xedad17, smooth=True),
    'sand': dict(light=0xedebcb, mids=[0xe3dbb0, 0xe7e4bb, 0xdacfa3, 0xe3dbb0, 0xd5c496], dark=0xd1ba8a),
}
PARTS = ('arrow_heads axe_head boot_plates bow_limbs bracelet_band chestplate_plates crossbow_limbs dagger_blade '
         'excavator_head fishing_reel_and_hook hammer_head helmet_plates hoe_head katana_blade knife_blade legging_plates '
         'machete_blade mattock_head necklace_chain paxel_head pickaxe_head prospector_hammer_head ring_shank saw_blade '
         'shear_blades shield_plate shovel_head sickle_blade slingshot_limbs spear_tip sword_blade tip rod trident_prongs').split()


def rgba(c, a=255):
    return (c >> 16 & 255, c >> 8 & 255, c & 255, a)


def mask(img):
    img = img.convert('RGBA').resize((16, 16), Image.NEAREST)
    return [[img.getpixel((x, y))[3] > 0 for x in range(16)] for y in range(16)]


R = 4  # cast textures are 64x64: the 16 px plate drawn 4x, so a shrunk hole (3/4 size) still lands on whole texels


def fit(hole):
    """Where the hole goes: (scale, dx, dy) in 16-px units, mapping a part pixel u to scale*u + dx. A shape within one
    pixel of the edge (or touching it) is moved to the middle, and shrunk to 3/4 if it can't keep a 2 px rim."""
    cells = [(x, y) for y in range(16) for x in range(16) if hole[y][x]]
    x0, x1 = min(c[0] for c in cells), max(c[0] for c in cells)
    y0, y1 = min(c[1] for c in cells), max(c[1] for c in cells)
    if x0 >= 2 and y0 >= 2 and x1 <= 13 and y1 <= 13:
        return 1.0, 0.0, 0.0
    w, h = x1 - x0 + 1, y1 - y0 + 1
    if w <= 12 and h <= 12:
        return 1.0, float((16 - w) // 2 - x0), float((16 - h) // 2 - y0)
    # 3/4 size: each part pixel is 3 texels; centre it on the 64 px grid
    return 0.75, ((64 - 3 * w) // 2 - 3 * x0) / R, ((64 - 3 * h) // 2 - 3 * y0) / R


def cast(kind, hole, seed, where):
    p = PALETTES[kind]
    rnd = random.Random(seed)  # same plate grain for every shape of a kind
    plate = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            if y == 0 or x == 0:
                c = p['light'] if p.get('smooth') or (x + y) % 3 else p['mids'][0]
            elif y == 15 or x == 15:
                c = p['dark']
            elif p.get('smooth'):
                # band by distance from the top-left, so the plate shades evenly; rare one-step speckles
                band = 0 if x + y < 13 else 1 if x + y < 22 else 2
                if rnd.random() < 0.06:
                    band = max(0, band - 1)
                c = p['mids'][band]
            else:
                c = rnd.choice(p['mids'])
            plate.putpixel((x, y), rgba(c))
    im = plate.resize((16 * R, 16 * R), Image.NEAREST)
    scale, dx, dy = where
    step = round(scale * R)  # texels per part pixel
    ox, oy = round(dx * R), round(dy * R)
    n = 16 * R

    def h(X, Y):
        if not (0 <= X < n and 0 <= Y < n):
            return False
        u, v = (X - ox) // step, (Y - oy) // step
        return 0 <= u < 16 and 0 <= v < 16 and hole[v][u]

    for Y in range(n):
        for X in range(n):
            if h(X, Y):
                im.putpixel((X, Y), (0, 0, 0, 0))
            elif any(h(X + k, Y) or h(X, Y + k) for k in range(1, step + 1)):  # wall above/left: in shadow
                im.putpixel((X, Y), rgba(p['dark']))
            elif any(h(X - k, Y) or h(X, Y - k) for k in range(1, step + 1)):  # wall below/right: catches the light
                im.putpixel((X, Y), rgba(p['light']))
    return im


def main(sg_jar, create_jar, vanilla):
    shapes = {}
    with zipfile.ZipFile(sg_jar) as z:
        for part in PARTS:
            layer0 = json.loads(z.read(f'assets/silentgear/models/item/{part}.json'))['textures']['layer0']
            ns, path = layer0.split(':')
            shapes['part_' + part] = mask(Image.open(io.BytesIO(z.read(f'assets/{ns}/textures/{path}.png'))))
    with zipfile.ZipFile(create_jar) as z:
        shapes['plate'] = mask(Image.open(io.BytesIO(z.read('assets/create/textures/item/iron_sheet.png'))))
    v = Path(vanilla)
    for name, item in (('ingot', 'iron_ingot'), ('nugget', 'iron_nugget'), ('gem', 'diamond'), ('ball', 'slime_ball')):
        shapes[name] = mask(Image.open(v / f'{item}.png'))
    OUT.mkdir(parents=True, exist_ok=True)
    fits = {}
    for name, hole in shapes.items():
        where = fit(hole)
        if where != (1.0, 0.0, 0.0):
            # keyed by the cast's pattern component; CastingRenderer moves the cooled item the same way
            fits[('item:silentgear:' + name[5:]) if name.startswith('part_') else name] = list(where)
        for kind in PALETTES:
            cast(kind, hole, kind, where).save(OUT / f'{kind}_cast_{name}.png')
    FIT.write_text(json.dumps(dict(sorted(fits.items())), indent=2) + '\n')
    print(f'{len(shapes) * len(PALETTES)} cast textures -> {OUT}')


if __name__ == '__main__':
    main(*sys.argv[1:4])
