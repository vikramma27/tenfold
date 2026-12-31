"""English to Tamil with IndicTrans2 (AI4Bharat, MIT) on a plain processor. translate.py <model folder> <in.jsonl> <out.jsonl> <from> <to>"""
import json, os, sys, time
import ctranslate2, sentencepiece as spm
try: from IndicTransToolkit.processor import IndicProcessor
except ImportError: from IndicTransToolkit import IndicProcessor
folder, src, out, a, b = sys.argv[1:6]
t0 = time.time(); model = ctranslate2.Translator(folder, device='cpu', compute_type='int8', inter_threads=1, intra_threads=os.cpu_count())
sp = spm.SentencePieceProcessor(model_file=f'{folder}/vocab/model.SRC'); ip = IndicProcessor(inference=True); print('loaded', round(time.time() - t0), 's', flush=True)
texts = [json.loads(l) for l in open(src, encoding='utf-8')]; texts.sort(key=len); done = 0
with open(out, 'w', encoding='utf-8') as o:
    for i in range(0, len(texts), 512):
        t = texts[i:i + 512]; ready = []
        for s in ip.preprocess_batch(t, src_lang=a, tgt_lang=b): x, y, rest = s.split(' ', 2) if s.count(' ') >= 2 else (a, b, s.split(' ')[-1]); ready.append([x, y] + sp.encode(rest, out_type=str))
        r = model.translate_batch(ready, max_batch_size=2048, batch_type='tokens', max_input_length=160, max_decoding_length=160, beam_size=4)
        said = [''.join(h.hypotheses[0]).replace('▁', ' ').strip() for h in r]
        for x, y in zip(t, ip.postprocess_batch(said, lang=b)): o.write(json.dumps([x, y.strip()], ensure_ascii=False) + '\n')
        done += len(t); print(done, 'of', len(texts), round(done / (time.time() - t0), 1), 'a second', '|', t[0], '->', y, flush=True)
