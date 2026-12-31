"""Writes what a version says about itself: update-json.py <apk> <code> <name> <url> <news.json> <out> [minSdk]"""
import hashlib, json, os, sys
apk, code, name, url, news, out = sys.argv[1:7]; b = open(apk, 'rb').read()
json.dump({'code': int(code), 'name': name, 'size': len(b), 'sha256': hashlib.sha256(b).hexdigest(), 'url': url, 'minSdk': int(sys.argv[7]) if len(sys.argv) > 7 else 28, 'news': json.load(open(news, encoding='utf-8'))}, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print(open(out, encoding='utf-8').read())
