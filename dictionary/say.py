"""How a word is said, written with ordinary letters: ephemeral, ih-FEM-er-uhl. From the CMU dictionary; where it is silent, from the IPA."""
import re
VOW = dict(AA='ah', AE='a', AH='uh', AO='aw', AW='ow', AY='eye', EH='eh', ER='er', EY='ay', IH='ih', IY='ee', OW='oh', OY='oy', UH='uu', UW='oo')
CON = dict(B='b', CH='ch', D='d', DH='th', F='f', G='g', HH='h', JH='j', K='k', L='l', M='m', N='n', NG='ng', P='p', R='r', S='s', SH='sh', T='t', TH='th', V='v', W='w', Y='y', Z='z', ZH='zh')
ONSET = {'', *'B CH D DH F G HH JH K L M N P R S SH T TH V W Y Z ZH'.split(), *'P L|P R|B L|B R|T R|T W|D R|D W|K L|K R|K W|G L|G R|F L|F R|TH R|SH R|S P|S T|S K|S M|S N|S L|S W|S P L|S P R|S T R|S K R|S K W|HH Y|K Y|P Y|B Y|F Y|M Y|V Y'.replace(' ', '-').split('|')}
IPA = {'tʃ': 'CH', 'dʒ': 'JH', 'eɪ': 'EY', 'aɪ': 'AY', 'ɔɪ': 'OY', 'aʊ': 'AW', 'əʊ': 'OW', 'oʊ': 'OW', 'ɪə': 'IY AH', 'eə': 'EH R', 'ɛə': 'EH R', 'ʊə': 'UH AH', 'ɜː': 'ER', 'ɑː': 'AA', 'ɔː': 'AO', 'iː': 'IY', 'uː': 'UW', 'ɝ': 'ER', 'ɚ': 'ER', 'ɛ': 'EH', 'e': 'EH', 'æ': 'AE', 'a': 'AE', 'ʌ': 'AH', 'ə': 'AH', 'ɐ': 'AH', 'ɪ': 'IH', 'i': 'IY', 'ɒ': 'AA', 'ɑ': 'AA', 'ɔ': 'AO', 'ʊ': 'UH', 'u': 'UW', 'ɹ': 'R', 'r': 'R', 'ɾ': 'T', 'θ': 'TH', 'ð': 'DH', 'ʃ': 'SH', 'ʒ': 'ZH', 'ŋ': 'NG', 'j': 'Y', 'ɡ': 'G', 'g': 'G', 'h': 'HH', 'b': 'B', 'd': 'D', 'f': 'F', 'k': 'K', 'l': 'L', 'ɫ': 'L', 'm': 'M', 'n': 'N', 'p': 'P', 's': 'S', 't': 'T', 'v': 'V', 'w': 'W', 'z': 'Z', 'n̩': 'AH N', 'l̩': 'AH L', 'm̩': 'AH M'}
class Say:
    def __init__(s, path):
        s.d = {}
        for l in open(path, encoding='latin-1'):
            p = l.split('#')[0].split()
            if len(p) > 1 and '(' not in p[0]: s.d[p[0]] = p[1:]
        try:
            import pyphen; s.h = pyphen.Pyphen(lang='en_GB')
        except ImportError: s.h = None
    @staticmethod
    def ipa(t):
        t = re.sub(r'[()‿/\[\]͡]', '', t); out = []; stress = ''; i = 0
        while i < len(t):
            if t[i] in 'ˈˌ': stress = '1' if t[i] == 'ˈ' else '2'; i += 1; continue
            for n in (2, 1):
                m = IPA.get(t[i:i + n])
                if m:
                    for q in m.split():
                        if q in VOW: out.append(q + (stress or '0')); stress = ''
                        else: out.append(q)
                    i += n; break
            else:
                if t[i] not in '.ː -ʰˑ': return None
                i += 1
        return out
    def parts(s, w, ipa=''):
        p = s.d.get(w) or (sum((s.d.get(q, ['?']) for q in re.split('[ -]', w)), []) if re.search('[ -]', w) else None)
        if not p or '?' in p: p = s.ipa(ipa) if ipa else None
        if not p: return []
        at = [i for i, q in enumerate(p) if q[-1].isdigit()]
        if not at: return []
        out = []; start = 0
        for k, v in enumerate(at):
            if k + 1 == len(at): out.append(p[start:]); break
            mid = p[v + 1:at[k + 1]]; cut = next(c for c in range(len(mid) + 1) if '-'.join(mid[c:]) in ONSET)
            # A short stressed vowel keeps a consonant: FEM-er, not FEH-mer.
            if cut == 0 and mid and p[v][-1] == '1' and p[v][:2] in ('AE', 'EH', 'IH', 'AH', 'UH'): cut = 1
            out.append(p[start:v + 1 + cut]); start = v + 1 + cut
        return out
    def respell(s, w, ipa=''):
        out = []; parts = s.parts(w, ipa)
        for b in parts:
            t = ''
            for i, q in enumerate(b):
                if q[-1].isdigit():
                    v = VOW[q[:-1]]; end = i + 1 == len(b)
                    if q[:-1] == 'EH' and not end: v = 'e'
                    if q[:-1] == 'IH' and not end: v = 'i'
                    if q[:-1] == 'AY' and t: v = 'y' if end else 'ie'
                    if q[:-1] == 'AA' and not end and b[i + 1] != 'R': v = 'o'
                    t += v
                else: t += CON[q]
            out.append(t.upper() if any(q.endswith('1') for q in b) and len(parts) > 1 else t)
        return '-'.join(out)
    def split(s, w, given=None):
        if given and ''.join(given).lower() == w: return '·'.join(given)
        return s.h.inserted(w, '·') if s.h and ' ' not in w and '-' not in w else w
if __name__ == '__main__':
    import sys
    s = Say(sys.argv[1])
    for w in 'ephemeral plummet serendipity resilient brittle meticulous gregarious candid idea psychology entrepreneur photograph measure future quiet choir'.split(): print(w, s.respell(w), s.split(w))
    print(s.respell('zzz', '/ˌɒb.fʌsˈkeɪ.ʃən/'))
