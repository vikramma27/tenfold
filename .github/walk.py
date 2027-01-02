"""Walks through the finished, shrunken app the way a finger does. The other tests use the test build; only this one sees what people install."""
import re, subprocess, sys, time, xml.etree.ElementTree as X
PKG = 'io.github.vikramma27.tenfold'
def adb(*a, t=60): return subprocess.run(['adb', *a], capture_output=True, timeout=t).stdout
def sh(c, t=60): return adb('shell', c, t=t).decode('utf-8', 'replace')
def tree():
    for _ in range(6):
        s = sh('uiautomator dump /sdcard/w.xml > /dev/null 2>&1; cat /sdcard/w.xml')
        try: return list(X.fromstring(s[s.index('<?xml'):] if '<?xml' in s else s).iter('node'))
        except Exception: time.sleep(1)
    return []
def box(n): return [int(v) for v in re.findall(r'\d+', n.get('bounds'))]
def words(n): return [n.get('text') or '', n.get('content-desc') or '']
def find(w, part=False, last=False):
    l = [n for n in tree() if any((w in x) if part else x == w for x in words(n)) and box(n)[3] > box(n)[1]]
    return (l[-1] if last else l[0]) if l else None
k = 0
def shot(n):
    global k; k += 1; open(f'shots/{k:02d}-{n}.png', 'wb').write(adb('exec-out', 'screencap', '-p'))
def dead():
    if not sh(f'pidof {PKG}').strip(): shot('stopped'); sys.exit('the app is not running any more')
def wait(w, part=False, s=30, scroll=False, last=False):
    end = time.time() + (max(s, 100) if scroll else s); i = 0
    while time.time() < end:
        n = find(w, part, last)
        if n is not None: return n
        x = next((n for n in tree() if n.get('text') in ('Wait', 'Close app')), None)   # somebody else's app hangs on this slow phone
        if x is not None: tap(x); continue
        dead()
        if scroll: sh(f'input swipe 540 1500 540 {900 if i < 12 else 2100} 300'); i += 1
        time.sleep(.6)
    shot('missing'); sys.exit(f'never saw "{w}". On screen: ' + ' | '.join(x for n in tree() for x in words(n) if x))
def tap(n): a = box(n); sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}'); time.sleep(1.2)
def touch(w, **q): tap(wait(w, **q)); print('touched', w, flush=True)
def write(t, s=30):
    end = time.time() + s
    while True:   # the page may still be turning
        dead(); e = [n for n in tree() if n.get('class', '').endswith('EditText')]
        if e: break
        if time.time() > end: shot('missing'); sys.exit('nowhere to write. On screen: ' + ' | '.join(x for n in tree() for x in words(n) if x))
        time.sleep(.6)
    tap(e[0]); sh("input text '" + t.replace(' ', '%s') + "'"); time.sleep(.8)
def back(): sh('input keyevent 4'); time.sleep(1)
def greet():
    """The first minutes: the opening, the test, the rhythm, the voices."""
    touch('Begin', s=120)
    n = 1; wait('1 of ', part=True)
    while find('You know about', True) is None:   # 1.0.0 asks eighteen, later versions twelve
        if find(f'{n} of ', True) is not None: touch('Half known' if n % 3 else 'New to me', scroll=True); n += 1
        elif n > 19: sys.exit('the test does not end')
    time.sleep(2); touch('Continue', scroll=True); touch("No messages, thanks", scroll=True); time.sleep(1); old = find('Start without them') is None; touch('Show me my ten' if old else 'Start without them', scroll=True)
    if old: touch("Start today's words", scroll=True, s=60)
    wait('Got it', s=60)
def sit(n):
    """Meets n words and answers what is asked in between."""
    k = 0
    while k < n:
        dead(); l = [w for x in tree() for w in words(x) if w]
        if 'I knew this' in l: touch('Got it'); k += 1
        elif 'Carry on' in l: touch('Carry on')
        elif "I don't remember" in l or 'Close' in l: touch("I don't remember", scroll=True)
        else: time.sleep(.5)

def learnt():
    """What the list of today says; the lesson rests meanwhile."""
    if find("Today's words") is None: touch('Back' if find('Back') is not None else 'Close'); time.sleep(2); return wait('still to meet', part=True, scroll=True).get('text')   # 1.0.0
    touch("Today's words", s=60); t = wait('still to meet', part=True).get('text'); touch('Back'); return t
left = lambda t: int(re.search(r'(\d+) still', t)[1])
sh(f'am start -W -n {PKG}/tenfold.app.Main'); wait('Begin', s=120); time.sleep(2); shot('opening'); greet(); shot('today')
time.sleep(2); shot('word'); sit(4); shot('sitting')
sh(f'am force-stop {PKG}'); t = time.time(); sh(f'am start -W -n {PKG}/tenfold.app.Main'); wait("Today's words", s=40); print('open again after', round(time.time() - t, 1), 's', flush=True); shot('after-a-restart')
touch('Words'); time.sleep(3); shot('words'); write('candid'); wait('candid'); time.sleep(1); shot('search'); back(); n = [m for m in tree() if 'candid' in words(m) and not m.get('class', '').endswith('EditText')]; tap(n[0]); wait('Hear candid'); time.sleep(2); shot('candid'); back(); touch('Clear')
touch('Settings'); touch('Voices and speaking', scroll=True); wait('Indian English voice'); time.sleep(1); shot('voices')
# The ear and a voice as people load them; the shrunken app must still be able to run both.
for name in ('Indian English voice', 'Check my speaking'):
    y = box(wait(name, scroll=True))[1]; b = [m for m in tree() if any(w.startswith('Download') for w in words(m)) and box(m)[1] > y]
    if not b: sh('input swipe 540 1500 540 1000 400'); time.sleep(1); y = box(wait(name))[1]; b = [m for m in tree() if any(w.startswith('Download') for w in words(m)) and box(m)[1] > y]
    tap(b[0]); m = find('Use mobile data')
    if m is not None: tap(m)
    end = time.time() + 400
    while time.time() < end:
        dead(); l = tree(); y = [box(m)[1] for m in l if name in words(m)]
        if y and any('Remove' in words(m) and 0 < box(m)[1] - y[0] < 700 for m in l): print('got', name, flush=True); break
        time.sleep(2)
    else: shot('no-download'); sys.exit('download failed: ' + name)
shot('got-both'); touch('Hear it', scroll=True); time.sleep(6); dead(); back(); time.sleep(1)
sh(f'pm grant {PKG} android.permission.RECORD_AUDIO'); sh(f'am start -n {PKG}/tenfold.app.Wild -a android.intent.action.PROCESS_TEXT -t text/plain --es android.intent.extra.PROCESS_TEXT resilient'); wait('Say it yourself'); time.sleep(1.5); shot('lookup'); touch('Say it yourself'); time.sleep(3); shot('listening'); time.sleep(8); dead(); shot('listened')
e = sh('logcat -d -v brief AndroidRuntime:E *:S'); assert PKG not in e, e[-3000:]
print('the finished app walked the whole way')
