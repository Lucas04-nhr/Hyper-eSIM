#!/system/bin/sh
# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.
. "$MODPATH/i18n.sh"
[ "$BOOTMODE" = true ] || abort "$(msg need_booted)"
SDK=$(getprop ro.build.version.sdk)
[ -n "$SDK" ] && [ "$SDK" -ge 35 ] 2>/dev/null || abort "$(msg need_sdk)"
[ -d /data/adb/modules/XiaomiEsimLPA ] && abort "$(msg conflict_module)"
OLD=/data/adb/modules/XiaomiEsimLPAHyperOS4
[ -f "$OLD/config" ] && cp "$OLD/config" "$MODPATH/config"
MODDIR=$MODPATH
. "$MODPATH/common.sh"
if is_ksu_missing_metamodule; then
  abort "$(msg need_metamodule)"
fi
if pm path com.miui.euicc >/dev/null 2>&1; then
  if is_lpa_unprivileged_user_pkg; then
    ui_print "$(msg repair_lpa)" 2>/dev/null || true
    pm uninstall com.miui.euicc >/dev/null 2>&1
    rm -f "$STATE/lpa.sha256"
  elif [ ! -f "$STATE/originals.saved" ] && [ ! -d "$OLD" ] && is_lpa_system_pkg; then
    abort "$(msg stock_lpa)"
  fi
fi
save_originals || abort "$(msg backup_failed)"
cp "$MODPATH/compat.apk" "$STATE/restore-helper.apk"
chmod 600 "$STATE/restore-helper.apk"
rm -f "$STATE/lpa.sha256"
if pm path io.github.local.esimh4probe >/dev/null 2>&1; then
  ui_print "$(msg remove_legacy)" 2>/dev/null || true
  pm uninstall io.github.local.esimh4probe >/dev/null 2>&1
fi
sync_apk_if_needed top.lucas04.hyperesim "$MODPATH/compat.apk" "$STATE/compat.sha256"
refresh_lsposed_index
read_mode
if [ "$MODE" = on ]; then
  sync_lpa_umount_guard
  sync_lpa_bridge_on
fi
set_perm_recursive "$MODPATH" 0 0 0755 0644
for script in common.sh i18n.sh action.sh post-fs-data.sh service.sh uninstall.sh diagnostics.sh restore.sh restore-guard.sh; do
  set_perm "$MODPATH/$script" 0 0 0755
done
mkdir -p /data/adb/service.d
cp "$MODPATH/restore-guard.sh" /data/adb/service.d/xiaomi-esim-h4-restore.sh
set_perm /data/adb/service.d/xiaomi-esim-h4-restore.sh 0 0 0755
ui_print "$(msg version)" 2>/dev/null || true
ui_print "$(msg supported)" 2>/dev/null || true
ui_print "$(msg enable_scope)" 2>/dev/null || true
if pm path io.github.jabe1122.esimh4probe >/dev/null 2>&1; then
  ui_print "$(msg original_app)" 2>/dev/null || true
fi
ui_print "$(msg metamodule_tip)" 2>/dev/null || true
ui_print "$(msg settings_saved)" 2>/dev/null || true
