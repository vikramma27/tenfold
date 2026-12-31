"""Tamil words that people wrote for English ones: reads the Tamil Wiktionary (CC BY-SA 4.0). people.py <dump.xml.bz2> <words.jsonl> <out.json>"""
import bz2, html, json, re, sys
want = {json.loads(l)['w'] for l in open(sys.argv[2], encoding='utf-8')}
STOP = re.compile('விளக்கம்|உசாத்துணை|ஆதாரம்|ஆதாரங்கள்|சொல்வளம்|சொல் ?வளம்|தொடர்பு|இணைப்பு|மேற்கோள்|மூல ஆவணம்|எடுத்துக்காட்டு|பயன்பாடு|ஒத்த|எதிர்|மொழிபெயர்ப்பு|வாக்கிய|பலுக்கல்|ஒலிப்பு|பிறமொழி|References|See also|External', re.I)
GO = re.compile('பொருள்|பெயர்ச்சொல்|வினைச்சொல்|உரிச்சொல்|PAGENAME|மொழி')
def strip(t):
    t = re.sub(r'<ref.*?(</ref>|/>)|<!--.*?-->|<[^>]+>', '', t); t = re.sub(r'\[\[(?:[^\]|]*\|)?([^\]]*)\]\]', r'\1', t); return re.sub(r"\{\{[^}]*\}\}|\[https?:\S+ ?[^\]]*\]|'{3,}", '', t)
def read(text):
    text = html.unescape(re.sub('<text[^>]*>|</text>', '', text)); plain, special, on, english = [], [], True, True
    for l in text.split('\n'):
        l = l.strip()
        h = re.match(r'^=+\s*(.*?)\s*=+$|^;(.*)$', l)
        if h:
            q = h[1] or h[2] or ''
            if l.startswith('==') and not l.startswith('==='): english = 'ஆங்கில' in q or '|en' in q or not re.search('மொழி|மலாய்|பிரான்சி|பிரெஞ்சு|இடாய்ச்சு|செருமன்|எசுப்பானி|இத்தாலி', q)
            on = not STOP.search(q); continue
        if re.match(r'^\{\{(விளக்கம்|ஆதார)|^\[\[பகுப்பு|^-{3,}|^\{\[\[', l): on = l.startswith('---') and on; 
        if 'பொருள்}}' in l or 'PAGENAME' in l: on = 'audio' not in l and 'வாக்கிய' not in l or on; continue
        m = re.match(r'^[#*:]+\s*(.*)$', l)
        if not (m and on and english): continue
        t = m[1]; d = re.match(r"^\(?''[^']+''\)?[.: ]*", t); t = strip(t[d.end():] if d else t)
        e = re.match(r'^\(?[\u0b80-\u0bff ]{3,18}(\.|:| -)\s+', t)
        if e and not d: d = e; t = t[e.end():]
        t = re.sub(r'\([^)]*\)', '', t).replace("''", '')
        for p in re.split(r'[;,/]|\.\s|\.$', t):
            p = re.sub(r'\s+', ' ', p).strip(' .-–:!?"“”\u200c')
            if re.match('^[\u0b80-\u0bff][\u0b80-\u0bff\u200c -]+$', p) and 1 <= len(p.split()) <= 3 and 2 < len(p) <= 30: (special if d else plain).append(p)
    return list(dict.fromkeys(plain + special))[:14]
out, title, buf, inside = {}, '', [], False
for l in bz2.open(sys.argv[1], 'rt', encoding='utf-8'):
    if '<title>' in l: title = html.unescape(re.search('<title>(.*?)</title>', l)[1])
    if '<text' in l: buf, inside = [], True
    if inside: buf.append(l)
    if '</text>' in l:
        inside = False; w = title if title in want else title.lower() if title.lower() in want and title.lower() not in out else ''
        if w:
            r = read(''.join(buf))
            if r: out[w] = r
json.dump(out, open(sys.argv[3], 'w', encoding='utf-8'), ensure_ascii=False); print(len(out), 'words with Tamil by people')
