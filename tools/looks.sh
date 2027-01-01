#!/bin/bash
# Waits for many runs with one question at a time, then brings all results home together: looks.sh <folder> <run>...
D=$1; shift; mkdir -p "$D"; for i in $(seq 60); do L=$(gh run list --workflow part.yml --limit 40 --json databaseId,status --jq '.[]|select(.status!="completed")|.databaseId') && { w=; for r in "$@"; do case "$L" in *$r*) w=1;; esac; done; [ -z "$w" ] && break; }; sleep 12; done
for r in "$@"; do bash tools/look.sh "$D" $r > "$D/$r.txt" 2>&1 & sleep .7; done; wait; for r in "$@"; do cat "$D/$r.txt"; done
