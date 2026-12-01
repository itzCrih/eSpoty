"""Generates the anti-aliased shape / effect textures used by the eSpoty UI.

Run from the project root:  python tools/gen_textures.py
Every texture gets a .mcmeta with blur=true so Minecraft samples it with linear filtering,
which is what makes scaled rounded corners, shadows and glows look smooth on every version.
"""
import json
import math
import os

from PIL import Image, ImageDraw, ImageFilter

OUT = 'src/main/resources/assets/espoty/textures/gui'
FX_OUT = 'src/main/resources/assets/espoty/textures/font'
SS = 4  # supersampling for shapes


def save(img, name, out=OUT, blur=True):
    os.makedirs(out, exist_ok=True)
    path = os.path.join(out, name)
    img.save(path)
    if blur:
        with open(path + '.mcmeta', 'w') as f:
            json.dump({"texture": {"blur": True, "clamp": True}}, f)


def supersampled(size, draw_fn):
    big = Image.new('L', (size * SS, size * SS), 0)
    draw_fn(ImageDraw.Draw(big), size * SS)
    return big.resize((size, size), Image.LANCZOS)


def white_with_alpha(alpha):
    img = Image.new('RGBA', alpha.size, (255, 255, 255, 0))
    img.putalpha(alpha)
    return img


def circle():
    a = supersampled(128, lambda d, s: d.ellipse((0, 0, s - 1, s - 1), fill=255))
    save(white_with_alpha(a), 'circle.png')


def rings():
    # stroke widths relative to a 64px radius: corners of outlined rounded rects
    for name, stroke in (('ring_thin', 5), ('ring', 9), ('ring_thick', 16)):
        def fn(d, s, stroke=stroke):
            sw = stroke * SS
            d.ellipse((0, 0, s - 1, s - 1), fill=255)
            d.ellipse((sw, sw, s - 1 - sw, s - 1 - sw), fill=0)
        save(white_with_alpha(supersampled(128, fn)), name + '.png')


def shadow():
    # blurred square: corners of a soft drop shadow (9-slice, the middle is solid)
    size = 128
    a = Image.new('L', (size, size), 0)
    d = ImageDraw.Draw(a)
    d.rectangle((40, 40, size - 41, size - 41), fill=255)
    a = a.filter(ImageFilter.GaussianBlur(14))
    save(white_with_alpha(a), 'shadow.png')


def glow():
    size = 128
    a = Image.new('L', (size, size), 0)
    px = a.load()
    for y in range(size):
        for x in range(size):
            dx = (x - 63.5) / 64.0
            dy = (y - 63.5) / 64.0
            d = dx * dx + dy * dy
            v = max(0.0, math.exp(-d * 3.6) - 0.027) / 0.973
            px[x, y] = int(round(255 * max(0.0, min(1.0, v))))
    save(white_with_alpha(a), 'glow.png')
    return a


def ramp():
    w, h = 256, 4
    a = Image.new('L', (w, h), 0)
    px = a.load()
    for x in range(w):
        t = x / (w - 1)
        for y in range(h):
            px[x, y] = int(round(255 * (1.0 - t)))
    save(white_with_alpha(a), 'ramp.png')


def streak():
    w, h = 128, 16
    a = Image.new('L', (w, h), 0)
    px = a.load()
    for y in range(h):
        for x in range(w):
            u = x / 127.0
            vy = (y - 7.5) / 7.5
            along = math.pow(1.0 - u, 1.8) * min(1.0, u * 10.0)
            across = math.exp(-vy * vy * (5.0 + u * 10.0))
            px[x, y] = int(round(255 * along * across))
    return a


def fx_font(glow_alpha):
    """Bitmap font whose private-use glyphs are a soft glow, a light streak and a spark.
    Drawing them as text lets the 3D sky lyrics render glows with the same code on every version."""
    cell = 64
    sheet = Image.new('RGBA', (cell * 4, cell), (255, 255, 255, 0))
    g = glow_alpha.resize((cell, cell), Image.LANCZOS)
    sheet.paste(white_with_alpha(g), (0, 0))
    s = streak().resize((cell, 8), Image.LANCZOS)
    st = Image.new('L', (cell, cell), 0)
    st.paste(s, (0, cell // 2 - 4))
    sheet.paste(white_with_alpha(st), (cell, 0))
    # spark: 4 point star
    sp = supersampled(cell, lambda d, sz: [
        d.polygon([(sz / 2, 0), (sz / 2 + sz * 0.07, sz / 2 - sz * 0.07), (sz, sz / 2),
                   (sz / 2 + sz * 0.07, sz / 2 + sz * 0.07), (sz / 2, sz), (sz / 2 - sz * 0.07, sz / 2 + sz * 0.07),
                   (0, sz / 2), (sz / 2 - sz * 0.07, sz / 2 - sz * 0.07)], fill=255)])
    sp = sp.filter(ImageFilter.GaussianBlur(1.2))
    sheet.paste(white_with_alpha(sp), (cell * 2, 0))
    # soft dot
    dot = supersampled(cell, lambda d, sz: d.ellipse((sz * 0.3, sz * 0.3, sz * 0.7, sz * 0.7), fill=255))
    dot = dot.filter(ImageFilter.GaussianBlur(4))
    sheet.paste(white_with_alpha(dot), (cell * 3, 0))
    os.makedirs(FX_OUT, exist_ok=True)
    sheet.save(os.path.join(FX_OUT, 'fx.png'))


def icons():
    out = OUT + '/icon'
    S = 128 * SS

    def make(name, fn):
        a = Image.new('L', (S, S), 0)
        fn(ImageDraw.Draw(a), S / 128.0)
        save(white_with_alpha(a.resize((128, 128), Image.LANCZOS)), name + '.png', out)

    def thick_line(d, pts, w, k):
        d.line([(x * k, y * k) for x, y in pts], fill=255, width=int(w * k), joint='curve')
        for x, y in (pts[0], pts[-1]):
            r = w * k / 2
            d.ellipse((x * k - r, y * k - r, x * k + r, y * k + r), fill=255)

    make('chevron', lambda d, k: thick_line(d, [(34, 50), (64, 80), (94, 50)], 13, k))
    make('check', lambda d, k: thick_line(d, [(30, 66), (54, 90), (98, 40)], 14, k))
    make('plus', lambda d, k: (thick_line(d, [(64, 26), (64, 102)], 13, k), thick_line(d, [(26, 64), (102, 64)], 13, k)))

    def cloud(d, k):
        for (cx, cy, r) in ((44, 74, 24), (66, 58, 30), (90, 74, 22)):
            d.ellipse(((cx - r) * k, (cy - r) * k, (cx + r) * k, (cy + r) * k), fill=255)
        d.rectangle((44 * k, 74 * k, 90 * k, 96 * k), fill=255)
        d.ellipse((20 * k, 50 * k, 68 * k, 98 * k), fill=255)
        d.ellipse((68 * k, 52 * k, 112 * k, 96 * k), fill=255)
    make('cloud', cloud)

    def palette(d, k):
        d.ellipse((14 * k, 18 * k, 114 * k, 110 * k), fill=255)
        d.ellipse((70 * k, 66 * k, 96 * k, 92 * k), fill=0)
        for (cx, cy) in ((42, 46), (64, 36), (88, 46), (38, 72)):
            d.ellipse(((cx - 8) * k, (cy - 8) * k, (cx + 8) * k, (cy + 8) * k), fill=0)
    make('palette', palette)

    def move(d, k):
        thick_line(d, [(64, 20), (64, 108)], 10, k)
        thick_line(d, [(20, 64), (108, 64)], 10, k)
        for pts in (((48, 36), (64, 20), (80, 36)), ((48, 92), (64, 108), (80, 92)),
                    ((36, 48), (20, 64), (36, 80)), ((92, 48), (108, 64), (92, 80))):
            thick_line(d, list(pts), 10, k)
    make('move', move)

    def sparkle(d, k):
        def star(cx, cy, r, w):
            d.polygon([((cx) * k, (cy - r) * k), ((cx + w) * k, (cy - w) * k), ((cx + r) * k, cy * k),
                       ((cx + w) * k, (cy + w) * k), (cx * k, (cy + r) * k), ((cx - w) * k, (cy + w) * k),
                       ((cx - r) * k, cy * k), ((cx - w) * k, (cy - w) * k)], fill=255)
        star(56, 70, 44, 10)
        star(98, 30, 20, 5)
    make('sparkle', sparkle)


if __name__ == '__main__':
    icons()
    circle()
    rings()
    shadow()
    glow()
    ramp()
    print('textures generated')
