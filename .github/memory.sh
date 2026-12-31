# The old Android comes up with 16 MB for each process, its own system included, and dies of that. Real phones have 192 MB and more.
memory() { G=$(adb shell getprop dalvik.vm.heapgrowthlimit); echo "memory limit: '$G'"
case "$G" in ""|?m|??m) adb root; adb wait-for-device; adb shell "setprop dalvik.vm.heapgrowthlimit 192m; setprop dalvik.vm.heapsize 512m; setprop sys.boot_completed 0; stop; sleep 3; start"
  for i in $(seq 90); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done; sleep 15; adb shell getprop dalvik.vm.heapgrowthlimit; adb shell input keyevent 82;; esac; }
