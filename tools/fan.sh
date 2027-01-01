#!/bin/bash
# Starts all journeys at the same time, each on its own phone, with the builds of an earlier run: fan.sh <run>. Prints the new runs.
J=tenfold.app.JourneyTest; go() { gh workflow run part.yml -f apks=$R "$@" | grep -oE "[0-9]+$"; sleep 1; }; R=$1
go -f class="$J#a_welcome"; go -f class="$J#b_sitting"; go -f class="$J#f_pages"; go -f class="$J#g_cues,$J#h_otherApps,$J#i_copies,$J#l_days"; go -f class="$J#j_listen,$J#m_dial,$J#n_coach"; go -f class=tenfold.app.VoiceTest; go -f small=true -f class="$J#a_welcome"; go -f small=true -f class="$J#b_sitting"; go -f class="$J#c_acts"
