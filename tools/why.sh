#!/bin/bash
# Why a run failed, in a few lines: why.sh <run>
for j in $(gh run view $1 --json jobs --jq '.jobs[]|select(.conclusion=="failure")|.databaseId'); do echo "== $j"; gh api repos/vikramma27/tenfold/actions/jobs/$j/logs --allow-escape-sequences | cut -c30- | grep -E "^e: |^error|FAILED|##\[error|Error:|AssertionError|never |CoreTest|What went wrong|^> |Journey" | cut -c1-420 | head -${2:-70}; done
