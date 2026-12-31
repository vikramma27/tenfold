"""Fetches people's recordings of the words to learn (Wikimedia Commons), evens them out and puts them into one file. record.py <out>"""
import json, os, re, sqlite3, subprocess, sys, time, urllib.error, urllib.parse, urllib.request, collections
from concurrent.futures import ThreadPoolExecutor
OUT = sys.argv[1]; urls = json.load(open(f'{OUT}/urls.json')); os.makedirs('rec', exist_ok=True); why = collections.Counter()
def get(u):
    for k in range(6):
        try: return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'tenfold-dictionary-build/1.0 (offline dictionary; one pass, slow)'}), timeout=30).read()
        except urllib.error.HTTPError as e:
            why[e.code] += 1
            if e.code == 404: return None
            time.sleep(max(int(e.headers.get('Retry-After') or 0), 8 * 2 ** k) if k < 4 else 0)
        except OSError: time.sleep(3)
    return None
old = json.load(open('rec/names.json')) if os.path.exists('rec/names.json') else {}
# What is there is kept, so the next run goes on from here instead of starting again.
START = time.time(); BUDGET = int(os.environ.get('BUDGET', 20 * 60))
# Wikimedia asks for patience: hardly more than one file in ten seconds. A copy of many of the same files, each with
# its address on Commons, lies on Hugging Face; what is there is taken from there.
MIRROR = 'https://huggingface.co/datasets/Reza2kn/wiktionary-ipa-audio-en/resolve/6fddef704d13100a74e908872e339ea22a8aaaa6/'
def key(u): p = urllib.parse.unquote(u).split('/'); return (p[-2] if '/transcoded/' in u else p[-1]).replace(' ', '_').lower()
there = {}
for l in (get(MIRROR + 'metadata.jsonl') or b'').decode().splitlines(): x = json.loads(l); there.setdefault(key(x['audio_url']), MIRROR + x['file_name'])
def original(u): return re.sub(r'/transcoded/(.*)/[^/]+$', r'/\1', u)
for w, l in urls.items(): l.sort(key=lambda q: key(q[1]) not in there)
print(sum(key(l[0][1]) in there for l in urls.values()), 'of', len(urls), 'words are in the copy', flush=True)
def one(it):
    w, l = it
    if old.get(w) and os.path.exists(f'rec/{w}.ogg'): return w, old[w]
    far = key(l[0][1]) not in there
    if far and time.time() - START > BUDGET: why['left for the next run'] += 1; return w, None
    for name, u in l:
        u = there.get(key(u)) or original(u); b = get(u)
        if 'wikimedia' in u: time.sleep(8)
        if not b: continue
        r = f'rec/{w}.in'; o = f'rec/{w}.ogg'; open(r, 'wb').write(b)
        # No silence around it, the same loudness for all, and a breath of fade at the ends.
        f = 'silenceremove=start_periods=1:start_threshold=-42dB:start_silence=0.03,areverse,silenceremove=start_periods=1:start_threshold=-42dB:start_silence=0.08,areverse,highpass=f=70,loudnorm=I=-17:TP=-1.5:LRA=7,aresample=48000'
        p = subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', r, '-ac', '1', '-af', f, '-c:a', 'libopus', '-b:a', '26k', '-application', 'voip', o], capture_output=True, text=True); os.remove(r)
        if p.returncode == 0 and os.path.getsize(o) > 900:
            d = float(subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', o], capture_output=True, text=True).stdout or 0)
            if .2 < d < 3.2: return w, name
            why['length'] += 1
        else: why['bad file'] += 1
    return w, None
t = time.time(); done = []
near = [i for i in urls.items() if key(i[1][0][1]) in there]; far = [i for i in urls.items() if key(i[1][0][1]) not in there]
def every():
    with ThreadPoolExecutor(6) as ex: yield from ex.map(one, near)
    yield from map(one, far)
for n, r in enumerate(every()):
    done.append(r)
    if n % 100 == 99: json.dump({**old, **{w: x for w, x in done if x}}, open('rec/names.json', 'w'))
    if n % 200 == 0: print(n, 'of', len(urls), round(time.time() - t), 's', dict(why), flush=True)
json.dump({w: n for w, n in done if n}, open('rec/names.json', 'w'))
db = sqlite3.connect(f'{OUT}/words.db'); at = 0
with open(f'{OUT}/voices.bin', 'wb') as o:
    for w, name in done:
        if name: b = open(f'rec/{w}.ogg', 'rb').read(); o.write(b); db.execute('UPDATE word SET off=?,len=?,rec=? WHERE w=?', (at, len(b), name, w)); at += len(b)
db.commit(); db.execute('VACUUM'); print(sum(bool(n) for _, n in done), 'recordings,', at // 1024, 'KB', dict(why))
