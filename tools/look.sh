#!/bin/bash
# Waits for runs of "Part" or "Check" and brings their pictures home: look.sh <folder> <run>...
D=$1; shift; for R in "$@"; do for i in $(seq 21); do s=$(gh run view $R --json status --jq .status); [ "$s" = completed ] && break; sleep 25; done; echo "== $R $(gh run view $R --json conclusion --jq .conclusion)"; [ "$s" = completed ] || continue; rm -rf "$D/$R"; gh run download $R -p 'shots-*' -D "$D/$R" || continue
for f in $D/$R/*/; do echo "-- $(basename $f)"; grep -hE "STATUS: test=|STATUS_CODE: -|STATUS: stack|^OK|Tests run" $f/result.txt | cut -c1-600 | uniq | awk '/test=/{t=$0;next}{if(/stack|CODE: -/)print t;print}' | uniq; grep "E/Journey" $f/errors.txt | grep -vE "touched|now:" | cut -c1-260; grep -A12 "FATAL EXC" $f/errors.txt | cut -c1-200 | head -30; done; done
