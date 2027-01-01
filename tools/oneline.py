"""Finds local "fun x() = expression; more" on one line, which Kotlin does not parse. Fails when there is one."""
import glob, re, sys
bad = 0
for p in glob.glob('**/src/**/*.kt', recursive=True):
    for n, l in enumerate(open(p, encoding='utf-8'), 1):
        for m in re.finditer(r'[;{] *(?:/\*.*?\*/ )?(fun \w+\([^)]*\)(?:: \w+\??)? = )', l):
            d = 0
            for i, c in enumerate(l[m.end():]):
                if c in '([{': d += 1
                elif c in ')]}':
                    d -= 1
                    if d < 0: break
                elif c == ';' and d == 0: print(p, n, m[1], l[m.end()+max(0, i-30):m.end()+i+25]); bad = 1; break
sys.exit(bad)
