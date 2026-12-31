"""The website's icon and the picture that messages show for a link to it. Same geometry as the icon."""
import sys; sys.path.insert(0, 'tools')
from icon import blades, shades
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math
def glow(w, h, spots, base):
    o = Image.new('RGB', (w // 8, h // 8), base); p = o.load()
    for y in range(h // 8):
        for x in range(w // 8):
            c = list(base)
            for sx, sy, r, col, a in spots:
                k = max(0, 1 - math.hypot(x * 8 - sx, y * 8 - sy) / r) ** 1.6 * a; c = [v + (t - v) * k for v, t in zip(c, col)]
            p[x, y] = tuple(map(int, c))
    return o.resize((w, h), Image.BICUBIC)
def iris(im, cx, cy, R, op):
    S = 3; n = int(2 * R * S) + 12; t = Image.new('RGBA', (n, n)); c = n / 2
    light = glow(n, n, [(c, c, R * S * .9, (255, 246, 220), 1), (c, c, R * S * 1.3, (255, 200, 90), .6)], (232, 52, 34)); m = Image.new('L', (n, n)); ImageDraw.Draw(m).ellipse((c - R*S, c - R*S, c + R*S, c + R*S), fill=255); t.paste(light, (0, 0), m)
    lines = []
    for i, (a, b, p1, p0, far) in enumerate(blades(c, R * S, op)):
        hi, lo = shades(i); a1 = math.atan2(p1[1] - c, p1[0] - c); a0 = math.atan2(p0[1] - c, p0[0] - c); d = a0 - a1
        while d > math.pi: d -= 2 * math.pi
        while d < -math.pi: d += 2 * math.pi
        poly = [a, b, p1] + [(c + R*S * math.cos(a1 + d * k / 24), c + R*S * math.sin(a1 + d * k / 24)) for k in range(25)]
        m = Image.new('L', (n, n)); ImageDraw.Draw(m).polygon(poly, fill=255); g = Image.new('RGB', (n, n)); q = 64; gx = Image.new('RGB', (q, q)); px = gx.load(); L = (far[0] - a[0]) ** 2 + (far[1] - a[1]) ** 2
        for y in range(q):
            for x in range(q): k = max(0, min(1, ((x * n / q - far[0]) * (a[0] - far[0]) + (y * n / q - far[1]) * (a[1] - far[1])) / L)); px[x, y] = tuple(int(u + (v - u) * k) for u, v in zip(hi, lo))
        t.paste(gx.resize((n, n), Image.BICUBIC), (0, 0), m); lines.append([a, p0])
    for l in lines: ImageDraw.Draw(t).line(l, fill=(255, 231, 176, 255), width=max(2, int(R * S * .016)))
    t = t.resize((n // S, n // S), Image.LANCZOS); im.paste(t, (int(cx - t.width / 2), int(cy - t.height / 2)), t)
i = glow(720, 720, [(360, 270, 540, (94, 20, 38), 1)], (23, 6, 13)); iris(i, 360, 360, 267, .42); i.resize((180, 180), Image.LANCZOS).save('site/assets/icon-180.png', optimize=True)
W, H = 1200, 630; o = glow(W, H, [(860, 120, 900, (178, 96, 18), 1), (900, 300, 420, (255, 190, 80), .5)], (28, 12, 6)); iris(o, 905, 315, 235, .5); d = ImageDraw.Draw(o)
def font(p, s, **k): f = ImageFont.truetype(p, s); f.set_variation_by_axes([k.get(a['name'].decode() if isinstance(a['name'], bytes) else a['name'], a['default']) for a in f.get_variation_axes()]); return f
F = 'app/src/main/res/font/'; d.text((70, 215), 'Tenfold', (255, 246, 226), font(F + 'anybody.ttf', 124, Weight=800, Width=104)); r = font(F + 'anek_latin.ttf', 37, Weight=560); d.text((74, 372), 'Ten new words a day.', (255, 246, 226), r); d.text((74, 424), 'Each one performs what it means.', (255, 214, 140), r)
o.save('site/assets/card.jpg', quality=88, optimize=True, progressive=True)
