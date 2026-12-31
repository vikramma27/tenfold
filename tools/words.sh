#!/bin/bash
# Fetches the finished dictionary (built by the workflow "Dictionary") that this version of the app carries.
set -e; T=$(cat dictionary/release.txt); A=app/src/main/assets; [ "$(cat $A/words.tag 2>/dev/null)" = "$T" ] && exit 0
[ "$T" = none ] && { touch $A/words.db $A/voices.bin; echo none > $A/words.tag; exit 0; }
for f in words.db.gz voices.bin; do curl -fsSL --retry 5 -o "$A/$f" "https://github.com/vikramma27/tenfold/releases/download/$T/$f"; done
gunzip -f $A/words.db.gz; echo "$T" > $A/words.tag; ls -l $A
