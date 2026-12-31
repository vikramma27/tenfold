#!/bin/bash
# Pushes, runs "Part" and says how the build went: part.sh "<message>" [class] [more options for gh]
git add -A; git commit -qm "$1 [skip ci]

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>"; git push -q; U=$(gh workflow run part.yml ${2:+-f class=$2} "${@:3}"); R=${U##*/}; echo "run $R"
for i in $(seq 34); do sleep 15; S=$(gh run view $R --json jobs --jq '[.jobs[]|select(.name=="app" or .name=="core")|.conclusion//""]|join(" ")'); [ "$(wc -w <<< "$S")" = 2 ] && break; done; echo "$S"; bash tools/why.sh $R | grep -vE "^> "
