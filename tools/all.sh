#!/bin/bash
# Build, and when it is good, all journeys at once; results come home together: all.sh "<message>" <folder>
O=$(bash tools/part.sh "$1" 2>&1 | grep -v "Failed to save"); echo "$O" | tail -20; R=$(echo "$O" | grep -oE "^run [0-9]+" | grep -oE "[0-9]+"); echo "$O" | grep -q failure && exit 1
bash tools/looks.sh "$2" $(bash tools/fan.sh $R)
