#!/usr/bin/env python3
"""Foundry Agitator models: Create's mixer whisk, scaled up to fill a 1x1, 3x3 or 5x5 foundry.

    py -3 tools/art/agitator.py            (writes tools/art/agitator/ and installs into the mod's resources)
    py -3 tools/art/agitator.py --preview  (also draws preview PNGs; needs numpy)

A column of agitator layers draws one big whisk: a square iron shaft up the middle and two wire loops crossing on
it, like the Mechanical Mixer's head. The top layer carries the loops' top bars into the shaft, the bottom layer
their bottom bars, and the layers between only the upright wires, so the loops run the whole height of the column.
No two boxes overlap and the faces where layers meet are left out, so nothing z-fights. The wires stay one pixel
inside the layer's square, so the whisk turns without touching the foundry walls.

Outputs, per size N in (1, 3, 5) and per part of the column (single, top, middle, bottom), centred on the layer's
middle block (model space: that block is 0..16):
  agitator/agitator_N_PART.bbmodel   Blockbench project ("Generic Model" format), to view and edit
  agitator/agitator_N_PART.obj/.mtl  the game model (NeoForge's OBJ loader: no -16..32 limits)
  agitator/agitator_N_PART.json      the model file pointing NeoForge at the OBJ
  agitator/agitator.png              the shared 64x64 texture (the mixer whisk's palette)
and copies into mods/tieredfoundry/src/main/resources/assets/tieredfoundry/ (models/block/agitator/,
textures/block/agitator.png). Edit SIZES to reshape a size.

AgitatorRenderer (mods/tieredfoundry, client) picks the part from the layers above and below, and spins it.
"""
import base64
import io
import json
import math
import os
import shutil
import sys
import uuid


from PIL import Image


HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'agitator')
ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
RES = os.path.join(ROOT, 'mods', 'tieredfoundry', 'src', 'main', 'resources', 'assets', 'tieredfoundry')
NS = 'tieredfoundry'

# per size: wire thickness, shaft half-width (pixels)
SIZES = {
    1: dict(wire=1, hub=1),
    3: dict(wire=2, hub=2),
    5: dict(wire=3, hub=3),
}
PARTS = ('single', 'top', 'middle', 'bottom')
ARMS = 4   # two loops crossing on the shaft, as on the mixer

# Create's mixer whisk colours, light to dark
WHISK = [(180, 193, 184), (154, 164, 157), (130, 135, 132), (112, 117, 112), (96, 99, 95), (80, 83, 81), (64, 69, 67)]

# texture regions (x, y, w, h) on the 64x64 sheet
REG = {
    'wire_v': (0, 0, 16, 16),    # upright wire: shading across its width (columns)
    'wire_h': (0, 16, 64, 16),   # crossbar: shading across its thickness (rows)
    'hub': (16, 0, 16, 16),      # shaft side
    'hub_end': (32, 0, 16, 16),  # shaft end
}


# ---------------------------------------------------------------- texture
def texture():
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    put = lambda x, y, c: im.putpixel((x, y), c + (255,))
    shade = [0, 1, 3, 4, 5, 6]   # lit side first, as the whisk's wire
    x0, y0, w, h = REG['wire_v']
    for x in range(w):
        for y in range(h):
            put(x0 + x, y0 + y, WHISK[shade[min(x, len(shade) - 1)]])
    x0, y0, w, h = REG['wire_h']
    for x in range(w):
        for y in range(h):
            put(x0 + x, y0 + y, WHISK[shade[min(y, len(shade) - 1)]])
    # shaft: plain mid iron, a lit edge and a dark edge
    x0, y0, w, h = REG['hub']
    for x in range(w):
        for y in range(h):
            c = WHISK[3]
            if x == 0: c = WHISK[1]
            elif x == w - 1: c = WHISK[5]
            put(x0 + x, y0 + y, c)
    x0, y0, w, h = REG['hub_end']
    for x in range(w):
        for y in range(h):
            put(x0 + x, y0 + y, WHISK[5] if x in (0, w - 1) or y in (0, h - 1) else WHISK[2])
    return im


# ---------------------------------------------------------------- geometry
def cube(name, frm, to, rot=0.0, tex='wire_v', ends=None, skip=()):
    """A box in model pixels, turned rot degrees about the vertical axis through the block centre (8, *, 8).
    skip: faces left out (where the box meets another box or the next layer)."""
    return dict(name=name, frm=list(frm), to=list(to), rot=rot, tex=tex, ends=ends or tex, skip=set(skip))


def layer(n, part):
    p = SIZES[n]
    w, hw = p['wire'], p['hub']
    c = 8.0
    R = n * 8 - 1                      # outer face of the upright wire: one pixel inside the square
    top = part in ('single', 'top')
    bottom = part in ('single', 'bottom')
    parts = []
    # the shaft, full height; its ends only where the column ends
    parts.append(cube('hub', (c - hw, 0, c - hw), (c + hw, 16, c + hw), 0.0, 'hub', ends='hub_end',
                      skip=(() if top else ('up',)) + (() if bottom else ('down',))))
    for k in range(ARMS):
        th = k * 360.0 / ARMS
        # upright wire at the rim; its ends hidden where it meets a crossbar or the next layer
        parts.append(cube(f'wire_{k}', (c + R - w, 0, c - w / 2), (c + R, 16, c + w / 2), th, 'wire_v',
                          skip=('up', 'down')))
        # crossbars from the shaft to the upright, at the top and bottom of the column (the loop's ends)
        if top:
            parts.append(cube(f'top_{k}', (c + hw, 16 - w, c - w / 2), (c + R - w, 16, c + w / 2), th, 'wire_h',
                              skip=('west', 'east')))
        if bottom:
            parts.append(cube(f'bottom_{k}', (c + hw, 0, c - w / 2), (c + R - w, w, c + w / 2), th, 'wire_h',
                              skip=('west', 'east')))
    # where the column ends, the upright's end shows: give it a cap of its own
    for k in range(ARMS):
        th = k * 360.0 / ARMS
        if top:
            parts.append(cube(f'cap_top_{k}', (c + R - w, 16, c - w / 2), (c + R, 16, c + w / 2), th, 'wire_h',
                              skip=('north', 'south', 'west', 'east', 'down')))
        if bottom:
            parts.append(cube(f'cap_bottom_{k}', (c + R - w, 0, c - w / 2), (c + R, 0, c + w / 2), th, 'wire_h',
                              skip=('north', 'south', 'west', 'east', 'up')))
    return parts


def corners(pt):
    (x0, y0, z0), (x1, y1, z1) = pt['frm'], pt['to']
    r = math.radians(pt['rot'])
    cs, sn = math.cos(r), math.sin(r)

    def tr(x, y, z):
        dx, dz = x - 8, z - 8
        return (8 + dx * cs + dz * sn, y, 8 - dx * sn + dz * cs)
    return {key: tr(x, y, z) for key, (x, y, z) in {
        'a': (x0, y0, z0), 'b': (x1, y0, z0), 'c': (x1, y0, z1), 'd': (x0, y0, z1),
        'e': (x0, y1, z0), 'f': (x1, y1, z0), 'g': (x1, y1, z1), 'h': (x0, y1, z1)}.items()}


# faces: name -> (corner keys counter-clockwise seen from outside, which size along u, which along v)
FACES = {
    'north': ('baef', 'x', 'y'), 'south': ('dcgh', 'x', 'y'), 'west': ('adhe', 'z', 'y'),
    'east': ('cbfg', 'z', 'y'), 'up': ('hgfe', 'x', 'z'), 'down': ('abcd', 'x', 'z'),
}


def uv_for(pt, face):
    """Pixel UV inside the part's texture region: one texel per pixel where it fits, squeezed where it doesn't."""
    tex = pt['ends'] if face in ('up', 'down') else pt['tex']
    rx, ry, rw, rh = REG[tex]
    size = {'x': pt['to'][0] - pt['frm'][0], 'y': pt['to'][1] - pt['frm'][1], 'z': pt['to'][2] - pt['frm'][2]}
    _, uax, vax = FACES[face]
    w, h = min(rw, abs(size[uax])), min(rh, abs(size[vax]))
    if tex == 'hub_end':
        return [rx, ry, rx + rw, ry + rh]
    return [rx, ry, rx + w, ry + h]


# ---------------------------------------------------------------- writers
def write_obj(n, parts, name):
    lines = [f'# Foundry Agitator {name}, generated by tools/art/agitator.py', f'mtllib {name}.mtl', f'o {name}']
    vts, faces, vi, ti = [], [], 1, 1
    for pt in parts:
        cs = corners(pt)
        for face, (keys, _, _) in FACES.items():
            if face in pt['skip']:
                continue
            u1, v1, u2, v2 = uv_for(pt, face)
            for key in keys:
                x, y, z = cs[key]
                lines.append(f'v {x / 16:.5f} {y / 16:.5f} {z / 16:.5f}')
            for u, v in ((u1, v2), (u2, v2), (u2, v1), (u1, v1)):
                vts.append(f'vt {u / 64:.5f} {1 - v / 64:.5f}')
            faces.append(f'f {vi}/{ti} {vi + 1}/{ti + 1} {vi + 2}/{ti + 2} {vi + 3}/{ti + 3}')
            vi += 4; ti += 4
    lines += vts + ['usemtl agitator', 's off'] + faces
    open(os.path.join(OUT, name + '.obj'), 'w', newline='\n').write('\n'.join(lines) + '\n')
    open(os.path.join(OUT, name + '.mtl'), 'w', newline='\n').write(
        f'newmtl agitator\nmap_Kd #texture\n')
    # flip_v: the .obj stores V bottom-up (the OBJ convention); the game samples textures top-down
    model = {'loader': 'neoforge:obj', 'model': f'{NS}:models/block/agitator/{name}.obj', 'flip_v': True,
             'emissive_ambient': False, 'automatic_culling': False, 'shade_quads': True, 'render_type': 'minecraft:cutout',
             'textures': {'texture': f'{NS}:block/agitator', 'particle': f'{NS}:block/agitator'}}
    open(os.path.join(OUT, name + '.json'), 'w', newline='\n').write(json.dumps(model, indent=2) + '\n')


def write_bbmodel(n, parts, name, png):
    tex_id = str(uuid.uuid4())
    elements, outliner = [], []
    for pt in parts:
        uid = str(uuid.uuid4())
        faces = {face: {'uv': uv_for(pt, face), 'texture': 0} if face not in pt['skip'] else
                 {'uv': [0, 0, 0, 0], 'texture': None} for face in FACES}
        elements.append({'name': pt['name'], 'type': 'cube', 'box_uv': False, 'rescale': False, 'locked': False,
                         'from': [round(v, 4) for v in pt['frm']], 'to': [round(v, 4) for v in pt['to']],
                         'origin': [8, 8, 8], 'rotation': [0, round(pt['rot'], 4), 0],
                         'autouv': 0, 'color': 0, 'faces': faces, 'uuid': uid})
        outliner.append(uid)
    groups = {}
    for el in elements:
        groups.setdefault(el['name'].split('_')[0], []).append(el['uuid'])
    outliner = [{'name': g, 'origin': [8, 8, 8], 'uuid': str(uuid.uuid4()), 'export': True, 'isOpen': False,
                 'visibility': True, 'children': kids} for g, kids in groups.items()]
    bb = {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False},
          'name': name, 'model_identifier': name, 'visible_box': [n, 1, n], 'variable_placeholders': '',
          'resolution': {'width': 64, 'height': 64}, 'elements': elements, 'outliner': outliner,
          'textures': [{'path': '', 'name': 'agitator.png', 'folder': 'block', 'namespace': NS, 'id': '0',
                        'width': 64, 'height': 64, 'uv_width': 64, 'uv_height': 64, 'particle': True,
                        'render_mode': 'default', 'visible': True, 'internal': True, 'saved': True,
                        'uuid': tex_id, 'source': 'data:image/png;base64,' + base64.b64encode(png).decode()}]}
    open(os.path.join(OUT, name + '.bbmodel'), 'w', newline='\n').write(json.dumps(bb, indent=1))


def preview(all_parts, tex):
    """Textured previews with a small z-buffer renderer (numpy): each size at an angle, plus a 3-layer 3x3 column."""
    import numpy as np
    T = np.asarray(tex.convert('RGBA'), dtype=float) / 255
    light = {'up': 1.0, 'north': 0.82, 'south': 0.82, 'east': 0.66, 'west': 0.66, 'down': 0.5}

    def render(layers, size=520, elev=30, azim=-50, pad=1.08):
        tris = []
        for parts, dy in layers:
            for pt in parts:
                cs = corners(pt)
                for face, (keys, _, _) in FACES.items():
                    if face in pt['skip']:
                        continue
                    u1, v1, u2, v2 = uv_for(pt, face)
                    q = [cs[k] for k in keys]
                    q = [(x, y + dy, z) for x, y, z in q]
                    uv = [(u1, v2), (u2, v2), (u2, v1), (u1, v1)]
                    for a, b, c in ((0, 1, 2), (0, 2, 3)):
                        tris.append((q[a], q[b], q[c], uv[a], uv[b], uv[c], light[face]))
        P = np.array([[*v] for t in tris for v in t[:3]])
        ctr = (P.max(0) + P.min(0)) / 2
        az, el = math.radians(azim), math.radians(elev)
        def proj(v):
            x, y, z = v[0] - ctr[0], v[1] - ctr[1], v[2] - ctr[2]
            x1 = x * math.cos(az) - z * math.sin(az); z1 = x * math.sin(az) + z * math.cos(az)
            y2 = y * math.cos(el) + z1 * math.sin(el); d = -y * math.sin(el) + z1 * math.cos(el)
            return x1, -y2, d
        pts = np.array([proj(v) for v in P])
        span = max(np.ptp(pts[:, 0]), np.ptp(pts[:, 1])) * pad
        sc = size / span
        img = np.zeros((size, size, 3)); img[:] = (27 / 255, 28 / 255, 34 / 255)
        zb = np.full((size, size), np.inf)
        for i, t in enumerate(tris):
            V = pts[i * 3:i * 3 + 3]
            X = V[:, 0] * sc + size / 2; Y = V[:, 1] * sc + size / 2; Z = V[:, 2]
            x0, x1 = int(max(0, np.floor(X.min()))), int(min(size - 1, np.ceil(X.max())))
            y0, y1 = int(max(0, np.floor(Y.min()))), int(min(size - 1, np.ceil(Y.max())))
            if x1 < x0 or y1 < y0:
                continue
            den = (Y[1] - Y[2]) * (X[0] - X[2]) + (X[2] - X[1]) * (Y[0] - Y[2])
            if abs(den) < 1e-9:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            w0 = ((Y[1] - Y[2]) * (gx - X[2]) + (X[2] - X[1]) * (gy - Y[2])) / den
            w1 = ((Y[2] - Y[0]) * (gx - X[2]) + (X[0] - X[2]) * (gy - Y[2])) / den
            w2 = 1 - w0 - w1
            m = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not m.any():
                continue
            z = w0 * Z[0] + w1 * Z[1] + w2 * Z[2]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            m &= z < sub
            if not m.any():
                continue
            uvs = np.array(t[3:6])
            u = w0 * uvs[0][0] + w1 * uvs[1][0] + w2 * uvs[2][0]
            v = w0 * uvs[0][1] + w1 * uvs[1][1] + w2 * uvs[2][1]
            ui = np.clip(u.astype(int), 0, 63); vi = np.clip(v.astype(int), 0, 63)
            col = T[vi, ui, :3] * t[6] * 1.15
            alpha = T[vi, ui, 3] > 0.5
            m &= alpha
            sub[m] = z[m]
            img[y0:y1 + 1, x0:x1 + 1][m] = np.clip(col[m], 0, 1)
        return Image.fromarray((img * 255).astype('uint8'))

    col = lambda n: [(all_parts[(n, 'bottom')], 0)] + [(all_parts[(n, 'middle')], 16 * i) for i in range(1, n - 1)] + \
        [(all_parts[(n, 'top')], 16 * (n - 1))]
    views = [render([(all_parts[(1, 'single')], 0)]), render(col(3), elev=20), render(col(5), elev=20),
             render(col(5), elev=60)]
    labels = ['1x1: one layer', '3x3: three layers', '5x5: five layers', '5x5 from above']
    from PIL import ImageDraw
    sheet = Image.new('RGB', (520 * 4 + 50, 560), (27, 28, 34))
    d = ImageDraw.Draw(sheet)
    for i, (im, lab) in enumerate(zip(views, labels)):
        sheet.paste(im, (10 + i * 530, 36))
        d.text((20 + i * 530, 10), lab, fill=(230, 230, 234))
    sheet.save(os.path.join(OUT, 'agitator_preview.png'))



def main():
    os.makedirs(OUT, exist_ok=True)
    tex = texture()
    buf = io.BytesIO(); tex.save(buf, 'PNG'); png = buf.getvalue()
    open(os.path.join(OUT, 'agitator.png'), 'wb').write(png)
    all_parts = {}
    for n in SIZES:
        for part in PARTS:
            parts = layer(n, part)
            all_parts[(n, part)] = parts
            name = f'agitator_{n}_{part}'
            write_obj(n, parts, name)
            write_bbmodel(n, parts, name, png)
            print(f'{name}: {len(parts)} boxes')
    if '--preview' in sys.argv:
        preview(all_parts, tex)
        print('preview:', os.path.join(OUT, 'agitator_preview.png'))
    if os.path.isdir(RES):
        mdir = os.path.join(RES, 'models', 'block', 'agitator')
        os.makedirs(mdir, exist_ok=True)
        os.makedirs(os.path.join(RES, 'textures', 'block'), exist_ok=True)
        for old in os.listdir(mdir):   # models of the old drum design
            if old.startswith('agitator_') and old.rsplit('.', 1)[0].count('_') == 1:
                os.remove(os.path.join(mdir, old))
        for n in SIZES:
            for part in PARTS:
                for ext in ('obj', 'mtl', 'json'):
                    f = f'agitator_{n}_{part}.{ext}'
                    shutil.copyfile(os.path.join(OUT, f), os.path.join(mdir, f))
        shutil.copyfile(os.path.join(OUT, 'agitator.png'), os.path.join(RES, 'textures', 'block', 'agitator.png'))
        print('installed into', RES)


if __name__ == '__main__':
    main()
