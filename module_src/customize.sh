#!/system/bin/sh
# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.
[ "$BOOTMODE" = true ] || abort "请从已开机的 KernelSU / SukiSU / Magisk / APatch 管理器中刷入。 / Install from KernelSU/SukiSU/Magisk/APatch while Android is running."
SDK=$(getprop ro.build.version.sdk)
[ -n "$SDK" ] && [ "$SDK" -ge 35 ] 2>/dev/null || abort "本模块仅支持小米澎湃 HyperOS 4 (Android 15+ / SDK 35+)。 / This module requires Xiaomi HyperOS 4 (Android 15+ / SDK 35+)."
[ -d /data/adb/modules/XiaomiEsimLPA ] && abort "检测到冲突的旧版 XiaomiEsimLPA 模块，请先移除并重启后再安装。 / Remove conflicting XiaomiEsimLPA module first."
OLD=/data/adb/modules/XiaomiEsimLPAHyperOS4
[ -f "$OLD/config" ] && cp "$OLD/config" "$MODPATH/config"
MODDIR=$MODPATH
. "$MODPATH/common.sh"
if is_ksu_missing_metamodule; then
  abort "检测到 KernelSU / SukiSU 未启用系统挂载元模块！请先安装并启用系统挂载元模块（推荐 Hybrid Mount 或 meta-overlayfs，不建议使用 Magic Mount-rs）并重启手机后再刷入本模块。 / KernelSU or SukiSU requires an active system-mount metamodule (Hybrid Mount or meta-overlayfs recommended) first."
fi
if pm path com.miui.euicc >/dev/null 2>&1; then
  if is_lpa_unprivileged_user_pkg; then
    ui_print "- 检测到无系统特权的 /data/app 小米 LPA 残留，正在自动卸载修复... / Repairing unprivileged /data/app com.miui.euicc install..." 2>/dev/null || true
    pm uninstall com.miui.euicc >/dev/null 2>&1
    rm -f "$STATE/lpa.sha256"
  elif [ ! -f "$STATE/originals.saved" ] && [ ! -d "$OLD" ] && is_lpa_system_pkg; then
    abort "检测到系统自带原生小米 LPA (com.miui.euicc)，无需刷入本适配模块。 / Existing stock system LPA detected; aborting."
  fi
fi
save_originals || abort "系统原始设置备份校验失败，已中止安装（未修改任何系统状态）。 / Settings backup failed validation. Nothing will be changed."
cp "$MODPATH/compat.apk" "$STATE/restore-helper.apk"
chmod 600 "$STATE/restore-helper.apk"
rm -f "$STATE/lpa.sha256"
if pm path io.github.local.esimh4probe >/dev/null 2>&1; then
  ui_print "- 检测到 v0.4.0 旧包名 io.github.local.esimh4probe，正在自动卸载清理... / Removing legacy io.github.local.esimh4probe..." 2>/dev/null || true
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
for script in common.sh action.sh post-fs-data.sh service.sh uninstall.sh diagnostics.sh restore.sh restore-guard.sh; do
  set_perm "$MODPATH/$script" 0 0 0755
done
mkdir -p /data/adb/service.d
cp "$MODPATH/restore-guard.sh" /data/adb/service.d/xiaomi-esim-h4-restore.sh
set_perm /data/adb/service.d/xiaomi-esim-h4-restore.sh 0 0 0755
ui_print "- 版本 / Version: v@VERSION_NAME@ (@VERSION_CODE@)" 2>/dev/null || true
ui_print "- 适用范围 / Scope: HyperOS 4 (SDK 35+) / SIM2 可插拔实体 eSIM (ESTKme, 小白卡, 9eSIM, Xesim 等)" 2>/dev/null || true
ui_print "- 重要提示 / Reminder: 请在 LSPosed 中启用 Hyper eSIM 并勾选作用域 / Enable Hyper eSIM and its scope in LSPosed (top.lucas04.hyperesim)！" 2>/dev/null || true
if pm path io.github.jabe1122.esimh4probe >/dev/null 2>&1; then
  ui_print "- 检测到原版应用 io.github.jabe1122.esimh4probe。请在 LSPosed 中停用它，两者不能同时启用。 / The original app is installed. Disable it in LSPosed; the two must not be active together." 2>/dev/null || true
fi
ui_print "- SukiSU/KernelSU 提示: 推荐使用 Hybrid Mount 或 meta-overlayfs 元模块，内置内核 umount 自动免疫。" 2>/dev/null || true
ui_print "- 原始设置已备份，不修改卡内任何现有 eSIM 配置。 / Original settings saved; no eSIM profile is changed." 2>/dev/null || true
