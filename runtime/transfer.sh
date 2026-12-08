#!/system/bin/sh
set -eu
export CLASSPATH=/data/adb/acol_battery_k80/runtime/bin/daemon.dex.jar
exec /system/bin/app_process /system/bin cn.astriafr.acobattery.daemon.Admin transfer-run
