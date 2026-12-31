"""Draws the ten-blade iris, the sign of Tenfold: the app icon, the small mark, and the picture for the website. The geometry is that of ui/Iris.kt."""
from math import *
def blades(c, R, open_, turn=-1.3, gap=0.0):
    hole = R * (.07 + .60 * open_); tw = turn + open_ * 1.15
    v = lambda i: (c + hole * cos(i * pi / 5 + tw), c + hole * sin(i * pi / 5 + tw))
    def out(f, d):
        x, y = f[0] - c, f[1] - c; b = x * d[0] + y * d[1]; q = x * x + y * y - R * R; t = -b + sqrt(b * b - q); return (f[0] + d[0] * t, f[1] + d[1] * t)
    r = []
    for i in range(10):
        a, b, z = v(i), v(i + 1), v(i - 1); n = lambda p, q: ((q[0] - p[0]) / hypot(q[0] - p[0], q[1] - p[1]), (q[1] - p[1]) / hypot(q[0] - p[0], q[1] - p[1]))
        p1, p0 = out(b, n(a, b)), out(a, n(z, a)); m = atan2(p0[1] + p1[1] - 2 * c, p0[0] + p1[0] - 2 * c); r.append((a, b, p1, p0, (c + R * cos(m), c + R * sin(m))))
    return r
f = lambda p: f'{p[0]:.2f},{p[1]:.2f}'
mix = lambda a, b, t: tuple(round(x + (y - x) * t) for x, y in zip(a, b)); hx = lambda c: '%02X%02X%02X' % c
RED, GOLD, DARK = (0xE8, 0x34, 0x22), (0xFF, 0xC9, 0x4A), (0x6B, 0x10, 0x22)
def shades(i): t = (1 - cos(i * pi / 5)) / 2; hi = mix(RED, GOLD, t); return hi, mix(hi, DARK, .62)
def path(b, R): return f'M{f(b[0])}L{f(b[1])}L{f(b[2])}A{R:.2f},{R:.2f} 0 0 0 {f(b[3])}Z'
def vector(size, R, op):
    c = size / 2; o = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{size}" android:viewportHeight="{size}">',
        f'<path android:pathData="M{c-R},{c}a{R},{R} 0 1,0 {2*R},0a{R},{R} 0 1,0 {-2*R},0"><aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="{c}" android:centerY="{c}" android:gradientRadius="{R}"><item android:offset="0" android:color="#FFFFF6DC" /><item android:offset="0.45" android:color="#FFFFD978" /><item android:offset="1" android:color="#FFE83422" /></gradient></aapt:attr></path>']
    for i, b in enumerate(blades(c, R, op)):
        h, l = shades(i); o.append(f'<path android:pathData="{path(b, R)}" android:strokeColor="#66200008" android:strokeWidth="{R*.014:.2f}"><aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="{b[4][0]:.2f}" android:startY="{b[4][1]:.2f}" android:endX="{b[0][0]:.2f}" android:endY="{b[0][1]:.2f}" android:startColor="#FF{hx(h)}" android:endColor="#FF{hx(l)}" /></aapt:attr></path>')
        o.append(f'<path android:pathData="M{f(b[0])}L{f(b[3])}" android:strokeColor="#CCFFE7B0" android:strokeWidth="{R*.016:.2f}" android:strokeLineCap="round" />')
    return '\n'.join(o + ['</vector>', ''])
def svg(size, R, op, back=False):
    c = size / 2; o = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}">', '<defs><radialGradient id="l"><stop offset="0" stop-color="#FFF6DC"/><stop offset=".45" stop-color="#FFD978"/><stop offset="1" stop-color="#E83422"/></radialGradient><radialGradient id="d" cx=".5" cy=".38" r=".75"><stop offset="0" stop-color="#5E1426"/><stop offset="1" stop-color="#17060D"/></radialGradient>']; q = []
    for i, b in enumerate(blades(c, R, op)):
        h, l = shades(i); o.append(f'<linearGradient id="g{i}" gradientUnits="userSpaceOnUse" x1="{b[4][0]:.2f}" y1="{b[4][1]:.2f}" x2="{b[0][0]:.2f}" y2="{b[0][1]:.2f}"><stop stop-color="#{hx(h)}"/><stop offset="1" stop-color="#{hx(l)}"/></linearGradient>'); q.append(f'<path d="{path(b, R)}" fill="url(#g{i})" stroke="#200008" stroke-opacity=".4" stroke-width="{R*.014:.2f}"/><path d="M{f(b[0])}L{f(b[3])}" stroke="#FFE7B0" stroke-opacity=".8" stroke-width="{R*.016:.2f}" stroke-linecap="round"/>')
    return '\n'.join(o + ['</defs>'] + ([f'<rect width="{size}" height="{size}" rx="{size*.22}" fill="url(#d)"/>'] if back else []) + [f'<circle cx="{c}" cy="{c}" r="{R}" fill="url(#l)"/>'] + q + ['</svg>', ''])
def mono(size, R, op):
    """One colour: the gaps between the blades stay empty."""
    c = size / 2; o = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{size}" android:viewportHeight="{size}">']
    for a, b, p1, p0, m in blades(c, R, op):
        s = R * .055; g = lambda p, q: (p[0] + (q[0] - p[0]) * s / hypot(q[0] - p[0], q[1] - p[1]), p[1] + (q[1] - p[1]) * s / hypot(q[0] - p[0], q[1] - p[1])); w = ((a[0]+b[0]+p1[0]+p0[0]) / 4, (a[1]+b[1]+p1[1]+p0[1]) / 4); a, b, p1, p0 = (g(x, w) for x in (a, b, p1, p0)); r = hypot(p1[0] - c, p1[1] - c)
        o.append(f'<path android:fillColor="#FFFFFFFF" android:pathData="M{f(a)}L{f(b)}L{f(p1)}A{r:.2f},{r:.2f} 0 0 0 {f(p0)}Z" />')
    return '\n'.join(o + ['</vector>', ''])
if __name__ == '__main__':
    import os; w = lambda p, s: (os.makedirs(os.path.dirname(p), exist_ok=True), open(p, 'w', encoding='utf-8', newline='\n').write(s)); r = 'app/src/main/res/drawable/'
    w(r + 'icon_front.xml', vector(108, 31, .42)); w(r + 'icon_mono.xml', mono(108, 30, .42)); w(r + 'mark.xml', mono(24, 11, .42)); w('site/icon.svg', svg(512, 190, .42, True)); w('art/iris.svg', svg(512, 250, .42))
