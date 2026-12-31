"""Installs the version people have, learns a few words in it, and lays the new one over it. Nothing may be lost."""
import subprocess, sys, time
exec(open('.github/walk.py').read().split("\nsh(f'am start")[0])
def put(f, *o): r = subprocess.run(['adb', 'install', *o, f], capture_output=True, text=True); print(f, r.stdout, r.stderr); assert 'Success' in r.stdout
start = lambda: sh(f'am start -W -n {PKG}/tenfold.app.Main'); put('old.apk'); start(); greet(); touch("Start today's words", scroll=True); sit(3); touch('Back' if find('Back') is not None else 'Close'); time.sleep(2); before = wait('still to meet', part=True, scroll=True).get('text'); shot('before')
put('new.apk', '-r'); time.sleep(8); start(); after = wait('still to meet', part=True, scroll=True, s=120).get('text'); shot('after'); assert before == after, (before, after); touch('Carry on', scroll=True); time.sleep(3); shot('goes-on'); dead()
e = sh('logcat -d -v brief AndroidRuntime:E *:S'); assert PKG not in e, e[-3000:]
print('the new version stands on the old one, and nothing is lost:', after)
