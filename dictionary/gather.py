"""Reads the open sources and writes what the later steps need: words.jsonl (every headword), todo/*.jsonl (texts to put into Tamil), core.json.

Sources: Open English WordNet (CC BY 4.0), Wiktionary through kaikki.org (CC BY-SA 4.0), Tatoeba (CC BY 2.0 FR),
CMU Pronouncing Dictionary (BSD style), wordfreq (Apache-2.0 / CC BY-SA 4.0)."""
import bz2, collections, gzip, json, os, re, sys, xml.etree.ElementTree as ET
import numpy as np, orjson
from wordfreq import zipf_frequency
from say import Say
from acts import ACTS

SRC, OUT, SHARDS = sys.argv[1], sys.argv[2], int(sys.argv[3])
os.makedirs(f'{OUT}/todo', exist_ok=True)
POS = {'n': 'noun', 'v': 'verb', 'a': 'adjective', 's': 'adjective', 'r': 'adverb'}
KPOS = {'noun': 'noun', 'verb': 'verb', 'adj': 'adjective', 'adv': 'adverb', 'prep': 'preposition', 'conj': 'conjunction', 'pron': 'pronoun', 'det': 'determiner', 'intj': 'interjection', 'num': 'number'}
BAD_TAGS = {'obsolete', 'archaic', 'vulgar', 'offensive', 'slur', 'derogatory', 'ethnic', 'nonstandard', 'misspelling', 'form-of', 'alt-of', 'abbreviation', 'initialism', 'dated', 'rare', 'dialectal', 'surname', 'given-name', 'Internet', 'pejorative'}
UNFIT = re.compile(r'\b(sex\w*|genital\w*|penis|vagina\w*|breasts?|prostitut\w*|rap(e|ed|es|ist|ing)|suicid\w*|masturbat\w*|incest|\w*erotic\w*|porn\w*|excrement|fa?eces|urinat\w*|semen|slur|nazi\w*|coitus|copulat\w*|orgasm\w*|anus|buttocks|whore|murder\w*|kill(s|ed|ing)?|negro|condom\w*|terroris\w*|intercourse|lewd|obscen\w*)\b', re.I)

RUDE = set('shit fuck cunt cock prick pussy bitch bastard arse ass whore slut crap piss dick twat screw bonk shag hump fag faggot dyke nigger nigga spic kike retard wog coon chink paki'.split())
def say(*a): print(*a, flush=True)

# ---------- WordNet
say('wordnet')
synsets, senses, entries, rel = {}, {}, collections.defaultdict(list), {}
for _, e in ET.iterparse(gzip.open(f'{SRC}/wordnet.xml.gz')):
    if e.tag == 'LexicalEntry':
        l = e.find('Lemma'); w = l.get('writtenForm')
        for s in e.findall('Sense'):
            entries[w].append((POS[l.get('partOfSpeech')], s.get('synset'))); senses[s.get('id')] = (w, s.get('synset'))
            for r in s.findall('SenseRelation'):
                if r.get('relType') == 'antonym': rel.setdefault((w, s.get('synset')), []).append(r.get('target'))
        e.clear()
    elif e.tag == 'Synset':
        d = e.find('Definition')
        synsets[e.get('id')] = dict(d=''.join(d.itertext()).strip() if d is not None else '', ex=[''.join(x.itertext()).strip().strip('"“”') for x in e.findall('Example')], lex=e.get('lexfile') or '', m=[])
        e.clear()
for w, l in entries.items():
    for _, s in l: synsets[s]['m'].append(w)
say(len(entries), 'lemmas', len(synsets), 'synsets')

def tidy(d):
    d = re.sub(r'\s+', ' ', d).strip().rstrip(';.,: ')
    return d

zipf = lambda w: zipf_frequency(w, 'en')
WORD = re.compile(r"^[a-z][a-z'-]*[a-z]$|^[ai]$")
def wanted(w):
    if WORD.match(w): return zipf(w) >= 1.35
    return ' ' in w and re.match(r'^[a-z]+( [a-z]+){1,2}$', w) and any(p == 'verb' for p, _ in entries.get(w, [])) and zipf(w) >= 2.2
heads = {w for w in entries if wanted(w) and w not in RUDE}
say(len(heads), 'headwords from WordNet')

# ---------- Wiktionary
say('wiktionary'); wik = {}
forms = collections.defaultdict(set)
for n, line in enumerate(gzip.open(f'{SRC}/wiktionary.jsonl.gz', 'rb')):
    d = orjson.loads(line); w = d.get('word', ''); p = d.get('pos')
    if p not in KPOS or not (w in heads or (WORD.match(w) and zipf(w) >= 2.6)): continue
    x = wik.setdefault(w, dict(ipa={}, audio=[], syl=None, orig='', ta=[], ex=[], gl=[], bad=False))
    for s in d.get('sounds', []):
        t = ' '.join(s.get('tags', []))
        if s.get('ipa', '').startswith('/'):
            k = 'uk' if re.search('Received|UK|British', t) else 'us' if re.search('US|General-American', t) else 'any'
            x['ipa'].setdefault(k, s['ipa'])
        if s.get('ogg_url') or s.get('mp3_url'):
            a = s.get('audio', ''); k = 0 if re.search(r'uk|gb|RP|Southern', a + t) else 1 if re.search(r'us|US', a + t) else 2 if re.search('AU|au|CA|ca', a + t) else 3
            # Only recordings of the word alone.
            if re.search(r'(?i)' + re.escape(w.replace(' ', '_')) + r'\d?\.(ogg|oga|wav|flac|mp3)$', a) or re.search(r'(?i)[-)(_ ]' + re.escape(w) + r'\.(ogg|oga|wav|flac|mp3)$', a): x['audio'].append((k, a, s.get('mp3_url') or s['ogg_url']))
    h = d.get('hyphenations') or []
    if h and not x['syl'] and h[0].get('parts'): x['syl'] = h[0]['parts']
    e = d.get('etymology_text') or ''
    if e and not x['orig']:
        e = re.split(r'\n', e.split('\n\n')[-1] if e.startswith('Etymology tree') else e)[-1 if e.startswith('Etymology tree') else 0].strip()
        x['orig'] = e
    good = False
    for s in d.get('senses', []):
        t = set(s.get('tags', []))
        if t & {'vulgar', 'offensive', 'slur', 'derogatory'} and not good: x['bad'] = True
        if t & BAD_TAGS or not s.get('glosses'): continue
        good = True
        if len(x['gl']) < 6: x['gl'].append((KPOS[p], tidy(s['glosses'][-1])))
        for q in s.get('examples', []):
            if q.get('type') == 'example' and q.get('text') and '\n' not in q['text'] and not q.get('ref'): x['ex'].append(q['text'].strip())
    for t in d.get('translations', []) + [t for s in d.get('senses', []) for t in s.get('translations', [])]:
        if (t.get('lang_code') or t.get('code')) == 'ta' and t.get('word') and re.match('^[\u0b80-\u0bff ]+$', t['word']): x['ta'].append((t['word'].strip(), t.get('sense', '')))
    for f in d.get('forms', []):
        g = set(f.get('tags', [])); q = f.get('form', '')
        if g & {'plural', 'past', 'participle', 'present', 'comparative', 'superlative', 'third-person'} and not g & {'obsolete', 'archaic', 'nonstandard', 'dialectal', 'rare'} and re.match(r"^[a-z]+$", q) and q != w: forms[q].add(w)
say(len(wik), 'words from Wiktionary')

# ---------- Join
say('join'); spell = Say(f'{SRC}/cmudict.dict'); words = {}
def origin(e):
    e = re.sub(r'\s*\((?:[^()]|\([^()]*\))*\)', '', e); e = re.sub(r'\s+', ' ', e).strip()
    if len(e) < 15 or re.search(r'template|unknown etymology|^See ', e, re.I): return ''
    out = ''
    for s in re.split(r'(?<=[.;])\s+(?=[A-Z])', e):
        if out and len(out) + len(s) > 230: break
        out = (out + ' ' + s).strip()
    return out if len(out) <= 320 else ''
for w in sorted(heads | {w for w, x in wik.items() if x['gl'] and w not in entries}):
    x = wik.get(w); s = []; seen = set(); most = collections.Counter(p for p, _ in entries.get(w, []))
    # The kind of word that has most meanings leads: "run" is a verb first.
    for p, sid in sorted(entries.get(w, []), key=lambda q: -most[q[0]]):
        y = synsets[sid]; d = tidy(y['d'])
        if not d or d in seen: continue
        seen.add(d); ants = [senses[t][0] for t in rel.get((w, sid), []) if t in senses]
        s.append(dict(p=p, d=d, syn=[m for m in y['m'] if m != w and zipf(m) > 1 and m.lower() not in RUDE][:6], ant=ants[:4], ex=y['ex'], lex=y['lex'], src='w'))
    if not s and x: s = [dict(p=p, d=d, syn=[], ant=[], ex=[], lex='', src='k') for p, d in x['gl'][:3]]
    if not s: continue
    z = zipf(w); au = sorted(x['audio']) if x else []
    ipa = (x['ipa'].get('uk') or x['ipa'].get('us') or x['ipa'].get('any') or '') if x else ''
    words[w] = dict(w=w, z=round(z, 2), ipa=ipa, say=spell.respell(w, ipa), syl=spell.split(w, x['syl'] if x else None), audio=[(a, u) for _, a, u in dict.fromkeys(au)][:3], orig=origin(x['orig']) if x else '', wta=x['ta'] if x else [], s=s[:5], wex=x['ex'] if x else [], bad=bool(x and x['bad']))
for w in words: forms.pop(w, None)
say(len(words), 'headwords', sum(len(x['s']) for x in words.values()), 'senses', sum(bool(x['say']) for x in words.values()), 'with a respelling', sum(bool(x['audio']) for x in words.values()), 'with a recording')

# ---------- Sentences people wrote
say('tatoeba'); lines = collections.defaultdict(list); back = {}
for w in words: back[w] = w
for f, l in forms.items():
    l = [w for w in l if w in words]
    if l: back.setdefault(f, max(l, key=zipf))
STALE = re.compile(r"\b(Tom|Mary|Boston|Tatoeba|Esperanto|Ziri|Yanni|Sami|Layla|Skura|Mennad|Algeria\w*|Kabyl\w*|Berber\w*|Marika|Rima|Baya|John|Dan|Linda)\b")
SENT = re.compile(r"[A-Za-z']+")
for line in bz2.open(f'{SRC}/tatoeba.tsv.bz2', 'rt', encoding='utf-8'):
    i, _, t = line.rstrip('\n').split('\t', 2)
    if not 35 <= len(t) <= 135 or STALE.search(t) or UNFIT.search(t) or not t[0].isupper() or t[-1] not in '.!?': continue
    k = SENT.findall(t)
    if not 7 <= len(k) <= 22: continue
    for q in {q.lower() for q in k}:
        w = back.get(q)
        if w and words[w]['z'] < 5.2 and len(lines[w]) < 220: lines[w].append((t, 't', i))
def holds(w, t): return any(back.get(q.lower()) == w for q in SENT.findall(t)) or (' ' in w and w in t.lower())
for w, x in words.items():
    for s in x['s']:
        for t in s['ex']:
            if holds(w, t) and 4 <= len(t.split()) <= 24 and not UNFIT.search(t): lines[w].append((t, 'w', ''))
    for t in x['wex']:
        if holds(w, t) and 5 <= len(t.split()) <= 24 and not UNFIT.search(t): lines[w].append((t, 'k', ''))
    x.pop('wex')

# ---------- Meaning as numbers: sentences find their sense, words find how they behave and what they could be mistaken for
from sentence_transformers import SentenceTransformer
net = SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2'); net.max_seq_length = 64
enc = lambda t: net.encode(t, batch_size=256, normalize_embeddings=True, show_progress_bar=False)
hand = set(open(os.path.join(os.path.dirname(__file__), 'chosen.txt'), encoding='utf-8').read().split())
DULL = {'noun.plant', 'noun.animal', 'noun.body', 'noun.food', 'noun.location', 'noun.substance', 'noun.quantity', 'noun.shape', 'noun.group', 'noun.time'}
SPECIAL = re.compile(r'\b(genus|family|chemical|enzyme|anatom\w*|surgical|unit of|currency|dialect|islam\w*|christian\w*|church|biblical|roman catholic|native or inhabitant|of or relating to|of or pertaining to|relating to|botany|medicine|mathemat\w*|military|baseball|cricket|golf|musical|instrument|(city|town|river|state|capital) (in|of)|computer science|game|drug|disease|inflammation)\b', re.I)
def fit(w):
    x = words[w]; s = x['s'][0]
    if w in hand: return 99
    if x["bad"] or not (1.9 <= x['z'] <= 4.35) or not re.match('^[a-z]{4,14}$', w) or not x['say'] or s['src'] != 'w' or UNFIT.search(s['d']) or SPECIAL.search(s['d']) or s['lex'] in DULL or not 3 <= len(s['d'].split()) <= 20 or len(lines[w]) < 2: return 0
    if re.search(r'(ly|ness|ing|ed|er|ers|able)$', w) and w not in ('comely', 'homely', 'surly', 'burly', 'wily', 'sully'): return 0
    if re.search(r'\b' + re.escape(w[:5]) + r'\w*', s['d']): return 0
    v = 2 + {'adjective': 2, 'verb': 1.6, 'adverb': .4, 'noun': .6}[s['p']] + min(len(lines[w]), 12) * .08 + (.7 if x['audio'] else 0) + (.4 if x['orig'] else 0) - abs(x['z'] - 3.1) * .7
    return v - .5 * (len(x['s']) > 3)
score = {w: fit(w) for w in words}; core = sorted([w for w in words if score[w] > 0], key=lambda w: -score[w])[:4200]; coreset = set(core)
say(len(core), 'words to learn; asked for by hand but missing:', sorted(hand - coreset))
defs = enc([f"{w}: {words[w]['s'][0]['d']}" for w in core])
acts = {a: enc(t) for a, t in ACTS.items()}; names = list(acts)
sims = np.stack([(defs @ acts[a].T).max(1) for a in names], 1)
for i, w in enumerate(core):
    j = int(sims[i].argmax()); words[w]['act'] = names[j] if sims[i, j] > .19 else 'still'
say(collections.Counter(words[w]['act'] for w in core))
near = defs @ defs.T; pos = np.array([words[w]['s'][0]['p'] for w in core])
for i, w in enumerate(core):
    ok = np.where((near[i] < .48) & (near[i] > .15) & (pos == pos[i]) & (np.arange(len(core)) != i))[0]
    syn = set(words[w]['s'][0]['syn']); words[w]['mix'] = [core[j] for j in ok[np.argsort(-near[i][ok])] if core[j] not in syn][:8]

def choose(w, most):
    c = {}
    for t, s, i in lines[w]: c.setdefault(t.strip('"“”'), (s, i))
    c = [(t, *v) for t, v in c.items()]
    if not c: return []
    x = words[w]; e = enc([t for t, *_ in c]); d = enc([f"{w}: {s['d']}" for s in x['s']]); m = e @ d.T; best = m.argmax(1)
    # Whole sentences from life before the clipped ones of WordNet; plain neighbours; the first sense first.
    def worth(k):
        t, s, _ = c[k]; hard = sum(zipf(q.lower()) < 3.2 for q in SENT.findall(t) if back.get(q.lower()) != w)
        return m[k].max() * 1.2 + (.12 if t[-1] in '.!?' and t[0].isupper() else -.1) - .12 * hard - .1 * best[k] - .004 * abs(len(t.split()) - 12) + (.05 if s == 'k' else 0) - (.12 if re.match(r'(I|He|She|It|They|We|You) (is|was|are|am|were)\b', t) else 0)
    v = np.array([worth(k) for k in range(len(c))]); got = []
    while len(got) < most and len(got) < len(c):
        p = [v[k] - (.75 * max(float(e[k] @ e[g]) for g in got) if got else 0) if k not in got else -9 for k in range(len(c))]
        k = int(np.argmax(p))
        if p[k] < -.35 and got: break
        got.append(k)
    return [dict(t=c[k][0], src=c[k][1], ref=c[k][2], s=int(best[k])) for k in got]
say('sentences')
for n, (w, x) in enumerate(words.items()):
    if w in coreset: x['ex'] = choose(w, 4)
    else:
        l = sorted({t: (t, s, i) for t, s, i in lines[w]}.values(), key=lambda q: (q[1] == 't', abs(len(q[0].split()) - 11)))[:2]; x['ex'] = [dict(t=t.strip('"“”'), src=s, ref=i, s=0) for t, s, i in l]
    for s in x['s']: s.pop('ex'); s.pop('lex')
    x['core'] = w in coreset

with open(f'{OUT}/words.jsonl', 'w', encoding='utf-8') as o:
    for x in words.values(): o.write(json.dumps(x, ensure_ascii=False) + '\n')
json.dump({f: back[f] for f in forms if f in back}, open(f'{OUT}/forms.json', 'w'))
# ---------- For the translator: every meaning, every word alone, and the sentences of the words to learn
todo = {}
for x in words.values():
    todo[x['w']] = 1
    for s in x['s'][:4]: todo[s['d'][0].upper() + s['d'][1:] + '.'] = 1
    if x['core']:
        for e in x['ex']: todo[e['t']] = 1
todo = sorted(todo, key=len); say(len(todo), 'texts for the translator')
for k in range(SHARDS):
    with open(f'{OUT}/todo/{k}.jsonl', 'w', encoding='utf-8') as o:
        for t in todo[k::SHARDS]: o.write(json.dumps(t, ensure_ascii=False) + '\n')
for w in core[:12] + core[2000:2006]: say(json.dumps(words[w], ensure_ascii=False)[:900])
