"""The app replaces itself, the way it does on a phone: 9.0.0 finds 9.1.0, 9.1.0 is followed by 9.2.0 without a touch. In between everything goes wrong once."""
import http.server, json, os, subprocess, sys, threading, time
exec(open('.github/walk.py').read().split("\nsh(f'am start")[0])
API = int(sh('getprop ro.build.version.sdk')); BASE = 'http://127.0.0.1:8099/'; mode = {'offer': None, 'how': 'good'}; asked = []
class Shop(http.server.BaseHTTPRequestHandler):
    """Stands in for GitHub."""
    def log_message(self, *a): pass
    def do_GET(self):
        asked.append((self.path, self.headers.get('Range'), self.headers.get('User-Agent'))); o = mode['offer']
        if o is None: return self.send_error(404)
        if self.path == '/latest/download/update.json': b = open(f'apks/{o}.json', 'rb').read(); self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b); return
        b = open(f'apks/{o}.apk', 'rb').read(); r = self.headers.get('Range'); a = int(r[6:].split('-')[0]) if r else 0
        if mode['how'] == 'damaged': b = b[:-1000] + bytes(1000)
        self.send_response(206 if r else 200); self.send_header('Content-Length', str(len(b) - a))
        if r: self.send_header('Content-Range', f'bytes {a}-{len(b)-1}/{len(b)}')
        self.end_headers()
        try:
            if mode['how'] == 'cut': mode['how'] = 'good'; self.wfile.write(b[a:len(b) // 2]); self.wfile.flush(); self.close_connection = True; self.connection.close(); return
            self.wfile.write(b[a:])
        except OSError: pass
threading.Thread(target=http.server.ThreadingHTTPServer(('127.0.0.1', 8099), Shop).serve_forever, daemon=True).start(); print(adb('reverse', 'tcp:8099', 'tcp:8099'))
version = lambda: (re.search(r'versionName=(\S+)', sh(f'dumpsys package {PKG}')) or [0, ''])[1]
start = lambda: sh(f'am start -W -n {PKG}/tenfold.app.Main')
def until(what, f, s=120):
    end = time.time() + s
    while time.time() < end:
        if f(): print('seen:', what, flush=True); return
        time.sleep(2)
    shot('missing'); print(sh('logcat -d -v brief *:E | tail -60')); print(sh(f'dumpsys jobscheduler | grep -A12 {PKG} | head -60')); sys.exit(f'never: {what}. version {version()}. asked {asked[-6:]}. On screen: ' + ' | '.join(x for n in tree() for x in words(n) if x))
def on(w, part=False): return find(w, part) is not None
def agree():
    """Android's own question, on phones that ask."""
    for w in ('Update', 'UPDATE', 'Install', 'INSTALL', 'Update anyway', 'Install anyway'):
        n = next((n for n in tree() if n.get('package', '').endswith('packageinstaller') and n.get('text') == w), None)
        if n is not None: shot('android-asks'); tap(n); print('agreed', w, flush=True); return True
def becomes(v, s=150): until(f'version {v}', lambda: version() == v or (agree() and False), s)
def page():
    touch('Settings'); touch('New versions', scroll=True); wait('Look for new versions', scroll=True); sh('input swipe 540 700 540 1900 200'); time.sleep(1)
def look(): touch('Look now')
def load():
    touch('Update now', scroll=True); m = find('Use mobile data')
    if m is not None: tap(m)
def kept():
    """What was learnt is still there."""
    # Android stops the app twice: when it lays the new version down, and seconds later when it clears the old one away. Opened in between, it closes once more.
    time.sleep(10)
    for i in range(6):
        start(); time.sleep(8)
        if any(PKG in l for l in sh('dumpsys activity activities').splitlines() if 'ResumedActivity' in l): break
        print('Android closed it once more, opened again', flush=True)
    if find('Today') is None: back()
    wait('Carry on', scroll=True, s=60); wait('still to meet', part=True, scroll=True)

r = subprocess.run(['adb', 'install', 'apks/a.apk'], capture_output=True, text=True); print(r.stdout, r.stderr); assert version() == '9.0.0'
if API >= 33: sh(f'pm grant {PKG} android.permission.POST_NOTIFICATIONS')   # without it Android shows no message, and the page alone says to open the app again
start(); greet(); assert not on('Tenfold is now', True), 'news on a new phone'
touch("Start today's words", scroll=True); sit(3); touch('Back' if on('Back') else 'Close'); time.sleep(2); wait('Carry on', scroll=True)

# Nothing there, then nothing new.
page(); look(); wait('I could not look just now', part=True); shot('no-answer')
mode['offer'] = 'a'; look(); wait('You have the newest version'); shot('newest')
# A damaged file, then one that somebody else signed.
mode.update(offer='b', how='damaged'); look(); wait('Version 9.1.0 is here'); shot('found'); load(); wait('arrived damaged', part=True, s=120); shot('damaged'); assert version() == '9.0.0'
# Its text is another one, so the app has to look again first: a restart after a day does that, here the page is left and the clock of the last look is old.
def fresh_look():
    """A found version hides the button to look; the app looks by itself when it comes up and the last look is long ago."""
    f = f'/data/data/{PKG}/shared_prefs/updates.xml'; sh(f'am force-stop {PKG}'); cmd = '''sed -i 's/name="looked" value="[0-9]*"/name="looked" value="1000"/' ''' + f; sh(cmd); assert 'name="looked" value="1000"' in sh(f'cat {f}'), (cmd, sh(f'cat {f}')); start(); wait('Today', s=60)
mode.update(offer='alien', how='good'); fresh_look(); until('the app looked by itself', lambda: asked[-1][0].endswith('update.json')); time.sleep(3); page(); load(); wait('does not come from the makers', part=True, s=120); shot('alien'); assert version() == '9.0.0'
# The line breaks off in the middle: it goes on from there.
mode.update(offer='b', how='cut'); fresh_look(); time.sleep(4); wait('Tenfold 9.1.0 is here', scroll=True); shot('card'); touch('See it'); wait('Update now', scroll=True); asked.clear(); load()
wait("Open Android's settings", s=180, scroll=True); shot('one-step-left'); l = [x for x in asked if x[0].endswith('.apk')]; assert len(l) == 2 and l[0][1] is None and l[1][1], l; assert all(x[2] == 'Tenfold' for x in asked), asked
touch("Open Android's settings"); n = next(x for x in (wait('Allow from this source', s=30),)); shot('settings'); tap(n); time.sleep(2); back()
becomes('9.1.0'); print('replaced itself', flush=True)
until('the message that it is ready', lambda: 'Tenfold 9.1.0 is ready' in sh('dumpsys notification --noredact'), 60)
kept(); wait('Tenfold is now 9.1.0', scroll=True); shot('news'); touch('Continue', scroll=True); assert not on('Tenfold is now 9.1.0')
# From now on by itself: nobody touches anything.
mode.update(offer='c', how='good'); page(); touch('Install by itself', scroll=True); time.sleep(1); shot('by-itself'); sh('input swipe 540 700 540 1900 200'); time.sleep(1); look(); until('it is loaded', lambda: on('Version 9.2.0 is loaded', True), 120); time.sleep(2); assert version() == '9.1.0', 'not while somebody uses it'
if API >= 31:
    sh('input keyevent 3'); becomes('9.2.0', 420); print('nobody touched anything', flush=True)
else: touch('Install now', scroll=True); becomes('9.2.0')
kept(); wait('Tenfold is now 9.2.0', scroll=True); touch('Continue', scroll=True)
# The same version once more.
when = lambda: re.search(r'lastUpdateTime=(.*)', sh(f'dumpsys package {PKG}'))[1]; page(); look(); wait('You have the newest version'); w = when(); touch('Install this version again', scroll=True); m = find('Use mobile data'); tap(m) if m is not None else None
until('installed again', lambda: when() != w or (agree() and False), 150); kept(); assert not on('Tenfold is now', True)
# Removed from the phone with "keep the data", and installed anew.
print(sh(f'cmd package uninstall -k {PKG}')); assert sh(f'pidof {PKG}').strip() == ''; r = subprocess.run(['adb', 'install', '-r', 'apks/c.apk'], capture_output=True, text=True); print(r.stdout, r.stderr); kept(); shot('back-again')
e = sh('logcat -d -v brief AndroidRuntime:E *:S'); assert PKG not in e, e[-3000:]
print('every update went through, and nothing is lost')
