"""The website's icon as a picture, and the picture that messages show for a link to it. Needs tools/snap.sh (a browser without a window)."""
import os, subprocess, sys
from PIL import Image
T = os.path.join(os.environ.get('TEMP', '/tmp'), 'tenfold-pictures'); os.makedirs(T, exist_ok=True); here = 'file:///' + os.path.abspath('.').replace('\\', '/').replace(' ', '%20')
def page(html, out, w, h): open(T + '/p.html', 'w', encoding='utf-8').write(html); subprocess.run(['bash', 'tools/snap.sh', 'file:///' + T.replace('\\', '/') + '/p.html', out, str(w), str(h)], check=True); return Image.open(out).convert('RGB').crop((0, 0, w, h))
svg = open('site/icon.svg', encoding='utf-8').read(); flat = svg.replace('rx="118"', 'rx="0"')
page(f'<body style="margin:0"><div style="width:540px;height:540px">{flat}</div>', T + '/i.png', 540, 540).resize((180, 180), Image.LANCZOS).save('site/assets/icon-180.png', optimize=True)
page(f'''<style>@font-face{{font-family:L;src:url({here}/app/src/main/res/font/anybody.ttf);font-weight:100 900;font-stretch:50% 150%}}@font-face{{font-family:R;src:url({here}/app/src/main/res/font/anek_latin.ttf);font-weight:100 800}}</style>
<body style="margin:0;width:1200px;height:630px;background:radial-gradient(circle at 72% 30%,#8a3a10,#2a0c10 55%,#17060D);color:#FFF6E2;position:relative;overflow:hidden"><div style="position:absolute;right:80px;top:115px;width:400px">{svg}</div>
<div style="position:absolute;left:72px;top:190px;font:800 122px/1 L;font-stretch:104%">Tenfold</div><div style="position:absolute;left:76px;top:350px;font:560 38px/1.35 R">Ten new words a day.<br><span style="color:#FFD68C">Each one performs what it means.</span></div>''', T + '/c.png', 1200, 630).save('site/assets/card.jpg', quality=88, optimize=True, progressive=True)
