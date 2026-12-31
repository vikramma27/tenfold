"""Joins the gathered words, their Tamil and the hand-written ones into the app's database. pack.py <gathered> <tamil> <out>"""
import collections, difflib, glob, json, os, re, sqlite3, sys
G, T, OUT = sys.argv[1:4]; here = os.path.dirname(os.path.abspath(__file__)); os.makedirs(OUT, exist_ok=True)
words = [json.loads(l) for l in open(f'{G}/words.jsonl', encoding='utf-8')]; forms = json.load(open(f'{G}/forms.json'))
load = lambda k: dict(json.loads(l) for f in glob.glob(f'{T}/**/{k}-*.jsonl', recursive=True) for l in open(f, encoding='utf-8'))
ta, back = load('ta'), load('back'); print(len(words), 'words', len(ta), 'translations', len(back), 'back')
people = json.load(open(f'{G}/people.json', encoding='utf-8')) if os.path.exists(f'{G}/people.json') else {}
hand = {}
for l in open(f'{here}/hand.txt', encoding='utf-8'):
    if l.strip() and l[0] != '#': p = l.rstrip('\n').split('|'); hand[p[0]] = p
# Only Tamil letters, no leftovers of other scripts.
TAMIL = re.compile('^[\u0b80-\u0bff\u200c0-9 .,;:!?()"“”‘’\'%/–—-]+$')
def clean(t): return t.strip() if t and TAMIL.match(t.strip()) and re.search('[\u0b80-\u0bff]', t) else ''
def full(t):
    """A sentence may keep a name in Latin letters, but must be mostly Tamil."""
    t = re.sub(r'ஃ(?=\s|$)', ':', (t or '').strip()); n = len(re.findall('[\u0b80-\u0bff]', t)); return t if n and n > 2 * len(re.findall('[A-Za-z]', t)) and not re.search('[\u0900-\u0b7f\u0c00-\u0dff]', t) else ''
C = dict(zip('கஙசஞடணதநபமயரலவழளறனஜஷஸஹ', 'k n s n t n t n p m y r l v l l r n j s s h'.split()))
def bones(t): return re.sub(r'(.)\1+', r'\1', ''.join(C.get(c, '') for c in t))
def ebones(w):
    w = w.replace('ph', 'p').replace('th', 't').replace('sh', 's').replace('ch', 's').replace('ck', 'k').replace('ce', 'se').replace('ci', 'si').replace('x', 'ks').replace('qu', 'kv')
    return re.sub(r'(.)\1+', r'\1', w.translate(str.maketrans('bcdfgqzwj', 'pktpkksvs', 'aeiouhy')))
def borrowed(w, t): return difflib.SequenceMatcher(None, ebones(w), bones(t)).ratio() > .74
stem = lambda w: re.sub(r'(ingly|edly|ness|ing|ied|ies|ely|ed|es|ly|s|e|y)$', '', w.lower())
def word_ta(x):
    if x['w'] in hand: return hand[x['w']][3], 3
    seen = list(dict.fromkeys(t for t, _ in x['wta'] if clean(t)))
    # What people wrote: first what the translator also came to for the word or its first meanings, then in the order they wrote it.
    heard = ' '.join([ta.get(x['w'], '')] + [ta.get(s['d'][0].upper() + s['d'][1:] + '.', '') for s in x['s'][:2]]); near = {q[:4] for q in re.findall('[\u0b80-\u0bff]+', heard) if len(q) > 3}
    own = [p for p in people.get(x['w'], []) if clean(p) and not borrowed(x['w'], p) and not re.search('ாகும்$', p.strip(' .'))]
    own.sort(key=lambda p: -any(q[:4] in near for q in p.split() if len(q) > 3))
    seen = list(dict.fromkeys(seen + own))
    if seen:
        got = []
        for p in seen:
            if len(got) < 4 and not any(p in g or g in p for g in got) and sum(map(len, got)) + len(p) < 60: got.append(p)
        return ', '.join(got or seen[:1]), 2
    m = clean(ta.get(x['w'], '')).rstrip('.')
    if not m or len(m.split()) > 4: return '', 0
    b = {stem(q) for q in re.findall('[a-z]+', back.get(ta[x['w']], '').lower())}; ok = {stem(x['w'])} | {stem(q) for s in x['s'] for q in s['syn']}
    return (m, 1) if b & ok and not borrowed(x['w'], m) else ('', 0)

path = f'{OUT}/words.db'
if os.path.exists(path): os.remove(path)
db = sqlite3.connect(path); db.executescript('''PRAGMA page_size=4096; PRAGMA journal_mode=OFF;
CREATE TABLE word(id INTEGER PRIMARY KEY, w TEXT NOT NULL, z REAL, kind TEXT, ipa TEXT, say TEXT, syl TEXT, orig TEXT, core INT, act TEXT, ta TEXT, how INT, mix TEXT, off INT, len INT, rec TEXT);
CREATE TABLE sense(word INT, n INT, pos TEXT, en TEXT, ta TEXT, syn TEXT, ant TEXT, how INT);
CREATE TABLE line(word INT, n INT, s INT, en TEXT, ta TEXT, src TEXT, ref TEXT);
CREATE TABLE form(f TEXT PRIMARY KEY, w TEXT) WITHOUT ROWID;
CREATE TABLE tam(t TEXT, word INT);
CREATE TABLE info(k TEXT PRIMARY KEY, v TEXT);''')
stat = collections.Counter(); ids = {}; urls = {}
from acts import ACTS
have = {x['w'] for x in words}; print('by hand but not among the sources:', set(hand) - have)
# Words that only Wiktionary has and that are hardly words: a-double-s, a-machine.
words = [x for x in words if '-' not in x['w'] or x['s'][0]['src'] == 'w']; words.sort(key=lambda x: x['w'])
for i, x in enumerate(words, 1):
    w = x['w']; ids[w] = i; h = hand.get(w); t, how = word_ta(x); stat[f'word tamil {how}'] += 1; core = x.get('core') or bool(h)
    act = h[1] if h else x.get('act', ''); assert not act or act in ACTS, act
    if core:
        stat['core'] += 1; stat[f'core tamil {how}'] += 1
        if x['audio']: urls[w] = x['audio']
    s = x['s']
    if h:
        # The hand-written meaning leads; the sources' meanings follow, without the one it replaces.
        # It replaces the first meaning of its own kind: what begins with "to" is a verb.
        verb = h[2].startswith('to '); k = next((k for k, q in enumerate(s) if (q['p'] == 'verb') == verb), None)
        s = [dict(s[k], d=h[2], t=h[4], how=3)] + s[:k] + s[k + 1:] if k is not None else [dict(s[0], p='verb' if verb else 'adjective', d=h[2], t=h[4], how=3)] + s
    db.execute('INSERT INTO word VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,0,0,?)', (i, w, x['z'], s[0]['p'], x['ipa'], x['say'], x['syl'], x['orig'], 1 if h else 2 if core else 0, act, t, how, '|'.join(x.get('mix', [])), ''))
    for n, q in enumerate(s):
        m = q.get('t') or full(ta.get(q['d'][0].upper() + q['d'][1:] + '.', '')).rstrip('.'); stat['sense'] += 1; stat['sense with tamil'] += bool(m)
        db.execute('INSERT INTO sense VALUES(?,?,?,?,?,?,?,?)', (i, n, q['p'], q['d'], m, ', '.join(q['syn']), ', '.join(q['ant']), q.get('how', 1 if m else 0)))
    e = [dict(t=q, src='h', ref='', s=0) for q in h[5:8]] if h else x['ex']
    for n, q in enumerate(e): db.execute('INSERT INTO line VALUES(?,?,?,?,?,?,?)', (i, n, q['s'], q['t'], full(ta.get(q['t'], '')), q['src'], q['ref'])); stat['line'] += 1
    for q in {p.strip() for p in t.split(',') if p.strip()}: db.execute('INSERT INTO tam VALUES(?,?)', (q, i))
db.executemany('INSERT OR IGNORE INTO form VALUES(?,?)', [(f, w) for f, w in forms.items() if w in ids])
db.executescript('CREATE INDEX a ON word(w,z); CREATE INDEX b ON word(z); CREATE INDEX c ON sense(word); CREATE INDEX d ON line(word); CREATE INDEX e ON tam(t); CREATE INDEX g ON word(core) WHERE core>0;')
db.execute('INSERT INTO info VALUES(?,?)', ('words', str(len(words)))); db.commit(); db.execute('VACUUM'); db.close()
json.dump(urls, open(f'{OUT}/urls.json', 'w')); print(dict(stat), os.path.getsize(path) // 1024, 'KB')
missing = [x['w'] for x in words if x.get('core') and not (ta.get(x['w']) or x['w'] in hand)]; print('no translation at all:', len(missing), missing[:20])
d = sqlite3.connect(path)
for w in ['aloof', 'banter', 'cumbersome', 'debris', 'frugal', 'glib', 'havoc', 'run', 'water', 'photosynthesis', 'ephemeral', 'bank']:
    r = d.execute('SELECT id,w,say,ipa,act,ta,how FROM word WHERE w=?', (w,)).fetchone(); print(r)
    if r: print('   ', d.execute('SELECT en,ta FROM sense WHERE word=? LIMIT 2', (r[0],)).fetchall(), d.execute('SELECT en,ta,src FROM line WHERE word=? LIMIT 3', (r[0],)).fetchall())
