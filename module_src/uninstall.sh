#!/system/bin/sh
# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.
MODDIR=${0%/*}
. "$MODDIR/common.sh"
restore_settings
reset_property
setprop sys.xiaomi_esim_h4.active 0
setprop sys.xiaomi_esim_h4.mount_ok 0
rm -f /data/adb/service.d/xiaomi-esim-h4-restore.sh
rm -f "$STATE/lpa.sha256" "$STATE/umount_guard"
pm uninstall top.lucas04.hyperesim >/dev/null 2>&1
pm uninstall io.github.local.esimh4probe >/dev/null 2>&1
pm uninstall-system-updates com.miui.euicc >/dev/null 2>&1 || true
pm uninstall com.miui.euicc >/dev/null 2>&1 || true
