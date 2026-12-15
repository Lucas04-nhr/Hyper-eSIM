#!/system/bin/sh
# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.
MODDIR=${0%/*}
. "$MODDIR/common.sh"
. "$MODDIR/i18n.sh"
echo MODE=off > "$MODDIR/config"
touch "$MODDIR/skip_mount"
restore_settings
setprop sys.xiaomi_esim_h4.active 0
setprop sys.xiaomi_esim_h4.mount_ok 0
reset_property
logmsg "$(msg restored)"
