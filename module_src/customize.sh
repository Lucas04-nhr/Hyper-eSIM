#!/system/bin/sh
# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.
. "$MODPATH/i18n.sh"
[ "$BOOTMODE" = true ] || abort "$(msg need_booted)"
SDK=$(getprop ro.build.version.sdk)
[ -n "$SDK" ] && [ "$SDK" -ge 35 ] 2>/dev/null || abort "$(msg need_sdk)"
[ -d /data/adb/modules/XiaomiEsimLPA ] && abort "$(msg conflict_module)"
OLD=/data/adb/modules/XiaomiEsimLPAHyperOS4
NEEDS_REBOOT=false
[ -f "$OLD/config" ] && cp "$OLD/config" "$MODPATH/config"
MODDIR=$MODPATH
. "$MODPATH/common.sh"

# Whether the module that runs since the last boot (OLD) has the same hooks and mounted files as this
# one, see reboot_fingerprint in build_module.py. Anything unclear counts as no.
can_update_without_reboot() {
  [ ! -f "$OLD/disable" ] && [ ! -f "$OLD/remove" ] || return 1
  # An earlier update still waits for a reboot
  [ ! -f "$OLD/update" ] || return 1
  # post-fs-data.sh sets this: the module was active at boot
  [ -n "$(getprop sys.xiaomi_esim_h4.active)" ] || return 1
  new_print=$(cat "$MODPATH/reboot.sha256" 2>/dev/null)
  [ -n "$new_print" ] && [ "$new_print" = "$(cat "$OLD/reboot.sha256" 2>/dev/null)" ] || return 1
  # service.sh would retry a failed app update on the next boot
  app_path=$(pm path top.lucas04.hyperesim 2>/dev/null | head -n 1 | cut -d : -f 2)
  [ -n "$app_path" ] || return 1
  [ "$(sha256sum "$app_path" 2>/dev/null | cut -d ' ' -f 1)" = "$(sha256sum "$MODPATH/compat.apk" | cut -d ' ' -f 1)" ]
}

if is_ksu_missing_metamodule; then
  abort "$(msg need_metamodule)"
fi
if pm path com.miui.euicc >/dev/null 2>&1; then
  if is_lpa_unprivileged_user_pkg; then
    NEEDS_REBOOT=true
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
  NEEDS_REBOOT=true
  ui_print "$(msg remove_legacy)" 2>/dev/null || true
  pm uninstall io.github.local.esimh4probe >/dev/null 2>&1
fi
sync_apk_if_needed top.lucas04.hyperesim "$MODPATH/compat.apk" "$STATE/compat.sha256"
refresh_lsposed_index
read_mode
if [ "$MODE" = on ]; then
  sync_lpa_umount_guard || NEEDS_REBOOT=true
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
# KernelSU, SukiSU Ultra and KernelSU Next can apply the update at once and then offer no reboot.
# Other managers ignore the request and apply it on the next boot.
if [ "$KSU_HAS_HOT_INSTALL" = true ] && [ "$NEEDS_REBOOT" = false ] && can_update_without_reboot; then
  [ -f "$OLD/skip_mount" ] && touch "$MODPATH/skip_mount"
  # The LPA shows texts of the app by resource ID, which can differ in the new APK. Its hooks load
  # again with the process.
  am force-stop com.miui.euicc >/dev/null 2>&1
  # Read by the manager's installer
  # shellcheck disable=SC2034
  MODULE_HOT_INSTALL_REQUEST=true
  ui_print "$(msg no_reboot)" 2>/dev/null || true
fi
