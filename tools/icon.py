"""Draws the sign of Tenfold: an English letter stands in the light, and its shadow on the wall is the Tamil one. The app icon, the one-colour icon, the small mark, the website's icon and the picture for links."""
import math
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
F = 'app/src/main/res/font/'
def glyph(font, axes, ch):
    f = instantiateVariableFont(TTFont(F + font), axes); return f.getGlyphSet(), f.getBestCmap()[ord(ch)]
EN = glyph('anybody.ttf', dict(wght=850, wdth=112), 'a'); TA = glyph('anek_tamil.ttf', dict(wght=800), 'அ')
def path(g, x, y, h=None, w=None, tilt=0):
    """The letter as a path: [x] its middle, [y] its foot, [h] its height."""
    s, n = g; b = BoundsPen(s); s[n].draw(b); x0, y0, x1, y1 = b.bounds; k = h / (y1 - y0) if h else w / (x1 - x0); c, d = math.cos(math.radians(tilt)), math.sin(math.radians(tilt)); mx, my = (x0 + x1) / 2, (y0 + y1) / 2; cy = y - k * (y1 - y0) / 2; p = SVGPathPen(s, lambda v: f'{v:.2f}'.rstrip('0').rstrip('.')); s[n].draw(TransformPen(p, (k * c, k * d, k * d, -k * c, x - k * (c * mx + d * my), cy - k * (d * mx - c * my)))); return p.getCommands(), k * (x1 - x0), k * (y1 - y0)
def parts(size, scale=1.0):
    """Shadow and letter on a square of [size], inside the circle that every launcher leaves."""
    c = size / 2; u = size / 108 * scale; sh = path(TA, c - 3.5 * u, c + 4.5 * u, w=52 * u); en = path(EN, c + 12 * u, c + 24.5 * u, h=26 * u, tilt=-7); return sh, en
HEAD = '<vector xmlns:android="http://schemas.android.com/apk/res/android"{x} android:width="{s}dp" android:height="{s}dp" android:viewportWidth="{s}" android:viewportHeight="{s}">'
AAPT = ' xmlns:aapt="http://schemas.android.com/aapt"'
def front(size=108, scale=.9, shade='7A1020', rim='F5702A'):
    (sh, *_), (en, w, h) = parts(size, scale); c = size / 2
    return '\n'.join([HEAD.format(x='', s=size), f'<path android:fillColor="#FF{shade}" android:pathData="{sh}" />', f'<path android:fillColor="#FFFFF6E4" android:strokeColor="#FF{rim}" android:strokeWidth="{size / 108 * scale * 6:.1f}" android:strokeLineJoin="round" android:pathData="{en}" />', f'<path android:fillColor="#FFFFF6E4" android:pathData="{en}" />', '</vector>', ''])
def back(size=108):
    return '\n'.join([HEAD.format(x=AAPT, s=size), f'<path android:pathData="M0,0h{size}v{size}h-{size}z"><aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="{size*.56:.1f}" android:centerY="{size*.40:.1f}" android:gradientRadius="{size*.72:.1f}"><item android:offset="0" android:color="#FFFFC53D" /><item android:offset="0.45" android:color="#FFFF8A2B" /><item android:offset="1" android:color="#FFD9341F" /></gradient></aapt:attr></path>', '</vector>', ''])
def mono(size, scale):
    """One colour: the letter whole, its shadow lighter."""
    (sh, *_), (en, *_) = parts(size, scale)
    return '\n'.join([HEAD.format(x='', s=size), f'<path android:fillColor="#FFFFFFFF" android:fillAlpha="0.42" android:pathData="{sh}" />', f'<path android:fillColor="#FFFFFFFF" android:pathData="{en}" />', '</vector>', ''])
def small():
    """In the status bar there is room for one letter."""
    return '\n'.join([HEAD.format(x='', s=24), f'<path android:fillColor="#FFFFFFFF" android:pathData="{path(EN, 12, 20.5, h=17, tilt=-7)[0]}" />', '</vector>', ''])
def svg(size=512, scale=1.22):
    (sh, *_), (en, *_) = parts(size, scale)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}"><defs><radialGradient id="l" cx=".56" cy=".4" r=".72"><stop stop-color="#FFC53D"/><stop offset=".45" stop-color="#FF8A2B"/><stop offset="1" stop-color="#D9341F"/></radialGradient></defs><rect width="{size}" height="{size}" rx="{size*.23:.0f}" fill="url(#l)"/><path fill="#7A1020" d="{sh}"/><path fill="#FFF6E4" stroke="#F5702A" stroke-width="{size / 108 * scale * 6:.1f}" stroke-linejoin="round" d="{en}"/><path fill="#FFF6E4" d="{en}"/></svg>\n'
if __name__ == '__main__':
    w = lambda p, s: open(p, 'w', encoding='utf-8', newline='\n').write(s); r = 'app/src/main/res/drawable/'
    w(r + 'icon_front.xml', front()); w(r + 'icon_back.xml', back()); w(r + 'icon_mono.xml', mono(108, .9)); w(r + 'mark.xml', small()); w(r + 'icon_start.xml', front(shade='FF8A2B', rim='17060D')); w('site/icon.svg', svg())
