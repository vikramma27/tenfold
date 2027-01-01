#!/bin/bash
# A picture of a page without opening a window: snap.sh <file or address> <out.png> <width> <height>
"/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" --headless=new --disable-gpu --hide-scrollbars --user-data-dir="${TEMP}/snap-edge" --window-size="$3,$4" --virtual-time-budget="${5:-3000}" --screenshot="$2" "$1" > /dev/null 2>&1
