#!/system/bin/sh
# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.
MODDIR=${0%/*}
. "$MODDIR/common.sh"
. "$MODDIR/i18n.sh"
mkdir -p "$STATE"
chmod 700 "$STATE"

set_mode_off() {
  echo MODE=off > "$MODDIR/config"
  touch "$MODDIR/skip_mount"
  restore_settings
  setprop sys.xiaomi_esim_h4.active 0
  setprop sys.xiaomi_esim_h4.mount_ok 0
  echo "RESULT=OFF_APPLIED"
  logmsg "$(msg turned_off)"
}

set_mode_on() {
  echo MODE=on > "$MODDIR/config"
  rm -f "$MODDIR/skip_mount"
  cleanup_legacy_probe_pkg
  cleanup_unprivileged_lpa
  if [ -f /product/etc/permissions/privapp-permissions-euicc.xml ] \
     && [ -f /product/priv-app/MIUIEsimLPA/MIUIEsimLPA.apk ] \
     && is_lpa_system_pkg; then
    setprop sys.xiaomi_esim_h4.mount_ok 1
    setprop sys.xiaomi_esim_h4.active 1
    if [ -x /data/adb/ksud ]; then
      /data/adb/ksud resetprop -n ro.vendor.miui.support_esim true
    else
      resetprop -n ro.vendor.miui.support_esim true
    fi
    apply_mode_on
    echo "RESULT=ACTIVE_NOW"
    logmsg "$(msg active_now)"
  else
    setprop sys.xiaomi_esim_h4.mount_ok 0
    if is_ksu_missing_metamodule; then
      echo "RESULT=MISSING_METAMODULE"
      logmsg "$(msg on_need_metamodule)"
    else
      echo "RESULT=NEED_REBOOT"
      logmsg "$(msg on_need_reboot)"
    fi
  fi
}

case "$1" in
  on)
    set_mode_on
    ;;
  off)
    set_mode_off
    ;;
  umount_guard)
    case "$2" in
      on|off) ;;
      *) echo "RESULT=ERROR"; echo "Invalid umount guard value."; exit 1 ;;
    esac
    read_umount_guard
    previous_guard=$UMOUNT_GUARD
    if ! echo "UMOUNT_GUARD=$2" > "$STATE/umount_guard"; then
      echo "RESULT=ERROR"
      echo "Failed to save the umount guard setting."
      exit 1
    fi
    if ! sync_lpa_umount_guard; then
      echo "UMOUNT_GUARD=$previous_guard" > "$STATE/umount_guard"
      echo "RESULT=ERROR"
      exit 1
    fi
    echo "RESULT=OK"
    ;;
  isdr_se)
    case "$2" in
      se0|se1) sel=$2 ;;
      *) sel=auto ;;
    esac
    echo "ISDR_SE=$sel" > "$STATE/isdr_se"
    setprop sys.xiaomi_esim_h4.isdr_se "$sel"
    am force-stop com.miui.euicc >/dev/null 2>&1
    logmsg "ISD-R selection set to $sel (reboot to refresh EID in Settings)."
    echo "RESULT=OK"
    ;;
  *)
    read_mode
    if [ "$MODE" = on ]; then
      set_mode_off
    else
      set_mode_on
    fi
    ;;
esac
