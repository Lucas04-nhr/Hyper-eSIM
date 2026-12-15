#!/system/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Lucas04-nhr
#
# Messages the module scripts show to the user. Source this file, then use "$(msg <key>)".
# The language follows the system: English, Simplified Chinese, Traditional Chinese or Japanese.
# Markers the app reads (RESULT=...) and log lines for developers are not translated.

module_lang() {
  locale=$(getprop persist.sys.locale)
  [ -n "$locale" ] || locale=$(getprop ro.product.locale)
  case "$locale" in
    zh*Hant*|zh*TW*|zh*HK*|zh*MO*) echo zh-Hant ;;
    zh*) echo zh-Hans ;;
    ja*) echo ja ;;
    *) echo en ;;
  esac
}
MODULE_LANG=$(module_lang)

# pick <English> <Simplified Chinese> <Traditional Chinese> <Japanese>
pick() {
  case "$MODULE_LANG" in
    zh-Hans) echo "$2" ;;
    zh-Hant) echo "$3" ;;
    ja) echo "$4" ;;
    *) echo "$1" ;;
  esac
}

msg() {
  case "$1" in
    # customize.sh: reasons to stop the installation
    need_booted) pick \
      "Install this module from KernelSU, SukiSU, Magisk or APatch while Android is running." \
      "请在系统正常运行时，从 KernelSU、SukiSU、Magisk 或 APatch 管理器中刷入。" \
      "請在系統正常執行時，從 KernelSU、SukiSU、Magisk 或 APatch 管理器中刷入。" \
      "Android の起動中に、KernelSU、SukiSU、Magisk、APatch のいずれかからインストールしてください。" ;;
    need_sdk) pick \
      "This module requires Xiaomi HyperOS 4 (Android 15 or later)." \
      "本模块仅支持小米 HyperOS 4（Android 15 及以上）。" \
      "本模組僅支援小米 HyperOS 4（Android 15 以上）。" \
      "このモジュールには Xiaomi HyperOS 4（Android 15 以降）が必要です。" ;;
    conflict_module) pick \
      "The XiaomiEsimLPA module conflicts with this one. Remove it, reboot, and try again." \
      "检测到有冲突的 XiaomiEsimLPA 模块，请先移除并重启，然后再安装。" \
      "偵測到有衝突的 XiaomiEsimLPA 模組，請先移除並重新啟動，然後再安裝。" \
      "XiaomiEsimLPA モジュールと競合しています。削除して再起動してから、もう一度お試しください。" ;;
    need_metamodule) pick \
      "KernelSU or SukiSU has no mount metamodule enabled. Install and enable Hybrid Mount or meta-overlayfs (Magic Mount-rs is not recommended), reboot, and try again." \
      "KernelSU 或 SukiSU 未启用挂载元模块。请先安装并启用 Hybrid Mount 或 meta-overlayfs（不建议使用 Magic Mount-rs），重启后再刷入本模块。" \
      "KernelSU 或 SukiSU 未啟用掛載元模組。請先安裝並啟用 Hybrid Mount 或 meta-overlayfs（不建議使用 Magic Mount-rs），重新啟動後再刷入本模組。" \
      "KernelSU または SukiSU でマウント用メタモジュールが有効になっていません。Hybrid Mount または meta-overlayfs をインストールして有効にし（Magic Mount-rs は非推奨）、再起動してからもう一度お試しください。" ;;
    stock_lpa) pick \
      "This system already includes the Xiaomi LPA (com.miui.euicc), so the module is not needed." \
      "系统已自带小米 LPA（com.miui.euicc），无需安装本模块。" \
      "系統已內建小米 LPA（com.miui.euicc），無需安裝本模組。" \
      "このシステムには Xiaomi LPA（com.miui.euicc）が既に含まれているため、このモジュールは不要です。" ;;
    backup_failed) pick \
      "Could not back up the original settings. The installation was stopped." \
      "无法备份系统原始设置，安装已中止。" \
      "無法備份系統原始設定，安裝已中止。" \
      "元の設定をバックアップできなかったため、インストールを中止しました。" ;;

    # customize.sh: progress and notes
    repair_lpa) pick \
      "- Removing a copy of the Xiaomi LPA that was installed without system privileges..." \
      "- 正在移除没有系统特权的小米 LPA 残留……" \
      "- 正在移除沒有系統特權的小米 LPA 殘留……" \
      "- システム権限なしでインストールされた Xiaomi LPA を削除しています..." ;;
    remove_legacy) pick \
      "- Removing the old v0.4.0 app (io.github.local.esimh4probe)..." \
      "- 正在卸载 v0.4.0 旧版应用（io.github.local.esimh4probe）……" \
      "- 正在解除安裝 v0.4.0 舊版應用程式（io.github.local.esimh4probe）……" \
      "- 古い v0.4.0 のアプリ（io.github.local.esimh4probe）を削除しています..." ;;
    version) pick \
      "- Version: v@VERSION_NAME@ (@VERSION_CODE@)" \
      "- 版本：v@VERSION_NAME@（@VERSION_CODE@）" \
      "- 版本：v@VERSION_NAME@（@VERSION_CODE@）" \
      "- バージョン：v@VERSION_NAME@（@VERSION_CODE@）" ;;
    supported) pick \
      "- For HyperOS 4 and removable eSIM cards in SIM slot 2 (ESTKme, Xiaobai, 9eSIM, Xesim and others)" \
      "- 适用于 HyperOS 4 和卡槽 2 中的可插拔 eSIM 卡（ESTKme、小白卡、9eSIM、Xesim 等）" \
      "- 適用於 HyperOS 4 和卡槽 2 中的可插拔 eSIM 卡（ESTKme、小白卡、9eSIM、Xesim 等）" \
      "- 対象：HyperOS 4 と、SIM スロット 2 の取り外し可能な eSIM カード（ESTKme、Xiaobai、9eSIM、Xesim など）" ;;
    enable_scope) pick \
      "- Important: enable Hyper eSIM (top.lucas04.hyperesim) and its scope in LSPosed." \
      "- 重要：请在 LSPosed 中启用 Hyper eSIM（top.lucas04.hyperesim）并勾选作用域。" \
      "- 重要：請在 LSPosed 中啟用 Hyper eSIM（top.lucas04.hyperesim）並勾選作用域。" \
      "- 重要：LSPosed で Hyper eSIM（top.lucas04.hyperesim）とそのスコープを有効にしてください。" ;;
    original_app) pick \
      "- The original app (io.github.jabe1122.esimh4probe) is installed. Disable it in LSPosed: the two must not be active at the same time." \
      "- 检测到原版应用（io.github.jabe1122.esimh4probe）。请在 LSPosed 中停用它，两者不能同时启用。" \
      "- 偵測到原版應用程式（io.github.jabe1122.esimh4probe）。請在 LSPosed 中停用它，兩者不能同時啟用。" \
      "- 元のアプリ（io.github.jabe1122.esimh4probe）がインストールされています。同時に有効にできないため、LSPosed で無効にしてください。" ;;
    metamodule_tip) pick \
      "- KernelSU and SukiSU: Hybrid Mount or meta-overlayfs is recommended. The LPA stays available to apps after umount." \
      "- KernelSU 和 SukiSU：推荐使用 Hybrid Mount 或 meta-overlayfs。应用被 umount 后仍可使用 LPA。" \
      "- KernelSU 和 SukiSU：建議使用 Hybrid Mount 或 meta-overlayfs。應用程式被 umount 後仍可使用 LPA。" \
      "- KernelSU と SukiSU：Hybrid Mount または meta-overlayfs を推奨します。umount 後もアプリから LPA を利用できます。" ;;
    settings_saved) pick \
      "- The original settings were backed up. No eSIM profile was changed." \
      "- 已备份系统原始设置，未改动卡内的 eSIM 配置。" \
      "- 已備份系統原始設定，未變更卡片內的 eSIM 設定檔。" \
      "- 元の設定をバックアップしました。eSIM プロファイルは変更していません。" ;;
    no_reboot) pick \
      "- The hooks and system files have not changed, so this update needs no reboot." \
      "- hook 和系统文件没有变化，本次更新无需重启。" \
      "- hook 和系統檔案沒有變化，本次更新無需重新啟動。" \
      "- フックとシステムファイルに変更がないため、今回の更新では再起動は不要です。" ;;

    # action.sh and restore.sh
    turned_off) pick \
      "Turned off and settings restored. Reboot to remove the remaining system changes." \
      "已关闭并还原设置。请重启手机，以撤销其余的系统改动。" \
      "已關閉並還原設定。請重新啟動手機，以撤銷其餘的系統變更。" \
      "オフにして設定を元に戻しました。残りのシステム変更を取り消すには、再起動してください。" ;;
    active_now) pick \
      "Turned on. The Xiaomi LPA is already mounted, so no reboot is needed." \
      "已开启。小米 LPA 已挂载，无需重启。" \
      "已開啟。小米 LPA 已掛載，無需重新啟動。" \
      "オンにしました。Xiaomi LPA は既にマウントされているため、再起動は不要です。" ;;
    on_need_metamodule) pick \
      "Warning: KernelSU or SukiSU has no mount metamodule enabled. Install and enable Hybrid Mount or meta-overlayfs, then reboot." \
      "警告：KernelSU 或 SukiSU 未启用挂载元模块。请先安装并启用 Hybrid Mount 或 meta-overlayfs，然后重启手机。" \
      "警告：KernelSU 或 SukiSU 未啟用掛載元模組。請先安裝並啟用 Hybrid Mount 或 meta-overlayfs，然後重新啟動手機。" \
      "警告：KernelSU または SukiSU でマウント用メタモジュールが有効になっていません。Hybrid Mount または meta-overlayfs をインストールして有効にしてから、再起動してください。" ;;
    on_need_reboot) pick \
      "Turned on. Reboot the phone to load the Xiaomi LPA." \
      "已开启。请重启手机以加载小米 LPA。" \
      "已開啟。請重新啟動手機以載入小米 LPA。" \
      "オンにしました。Xiaomi LPA を読み込むには、再起動してください。" ;;
    restored) pick \
      "The original settings were restored. Reboot to finish. The card was not changed." \
      "已还原系统原始设置，重启后完成。卡内配置未修改。" \
      "已還原系統原始設定，重新啟動後完成。卡片內的設定檔未變更。" \
      "元の設定に戻しました。再起動すると完了します。カードは変更していません。" ;;
    *) echo "$1" ;;
  esac
}
