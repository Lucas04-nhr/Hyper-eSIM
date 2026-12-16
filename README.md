# Hyper eSIM

Hyper eSIM connects a removable eSIM card in SIM slot 2 to the Xiaomi LPA on HyperOS, so that you can install and manage eSIM profiles in system settings.

It consists of an LSPosed module with a control app (`top.lucas04.hyperesim`) and a flashable module for KernelSU, SukiSU, Magisk or APatch. You need both.

## Disclaimer

- This is a third-party module. It is not affiliated with, endorsed by or supported by Xiaomi or HyperOS, or by any card maker or carrier.
- It works on eSIM profiles and changes how the phone app and the Xiaomi LPA behave. This can cause loss of mobile service, failed installs or lost profiles. **You use it at your own risk.**
- Back up your profile information first: activation codes, carrier contacts and, where possible, the account you bought the profile with. Many carriers do not let you download a deleted profile again.
- **Proprietary Xiaomi component:** the flashable module contains an unmodified copy of the Xiaomi LPA (`MIUIEsimLPA.apk`, `com.miui.euicc`). It belongs to Xiaomi, is not covered by this project's license, and is distributed without Xiaomi's authorization. It may be removed at any time, and whether you may use it can depend on your device and region. The file is not in this repository.
- All trademarks belong to their owners.

The app shows this statement and the privacy policy on first launch, and under Settings > About > Legal and privacy.

## Origin

Hyper eSIM is based on [jabe1122/HyperOS4-ESTKme-eSIM-LPA](https://github.com/jabe1122/HyperOS4-ESTKme-eSIM-LPA). The original project has not been updated for some time; Hyper eSIM is maintained independently. Please report problems with Hyper eSIM here, not to the original author.

## Changes from the original

Fixes:

- Restores the physical SIM selection when the eSIM card is removed while the bridge is active.
- No longer uses the EID, AID and channels of the previous card after a card swap.
- Finds the LPA mount through the mount namespace of `system_server`, and reports failures of the umount guard instead of hiding them.
- Checks the actual package state when removing the LPA update layer, because some builds return an error after a successful removal.
- Asks for confirmation before an `LPA:1$...` link from another app or a web page is opened, and keeps full activation codes out of the logs.

New features:

- A Miuix interface written in Compose, with glass effects, a floating bottom bar and predictive back.
- Support for cards that use a vendor-specific ISD-R AID, and SE selection for eSTK.me cards with two SEs.
- Pages for eSIM card details (with pending notifications and the product details of eSTK.me cards), device status and troubleshooting.
- A Quick Settings tile, stable and nightly update checks, and log export.
- English, Simplified Chinese, Traditional Chinese and Japanese.

## Requirements

- A Xiaomi or REDMI phone with HyperOS 4 (Android 15 or later)
- Root: KernelSU, SukiSU, Magisk or APatch
- LSPosed with support for libxposed API 101
- A removable eSIM card in SIM slot 2 that follows GSMA SGP.22, such as eSTK.me, Xiaobai, 9eSIM, Xesim or 5ber
- KernelSU and SukiSU only: the Hybrid Mount or meta-overlayfs metamodule. Magic Mount-rs may not mount the LPA fully on HyperOS 4.

Tested with:

| Device | HyperOS version | eSIM card |
| --- | --- | --- |
| Xiaomi 17 Pro | 4.0.10.0 | eSTK.me Max |

## Moving from the original app

The package name is different, so Hyper eSIM cannot be installed over the original app.

1. Uninstall the original app (`io.github.jabe1122.esimh4probe`), or at least disable it in LSPosed. The two must not be active at the same time.
2. Flash the Hyper eSIM module. It replaces the original flashable module and keeps its on/off state.
3. Enable Hyper eSIM in LSPosed, select its scope again, and reboot.

Profiles on the card are not affected. App settings such as the theme are not carried over.

## Installation

1. On KernelSU or SukiSU, enable Hybrid Mount or meta-overlayfs and reboot.
2. Download `XiaomiEsimLPA-HyperOS4-<version>.zip` from [Releases](https://github.com/Lucas04-nhr/Hyper-eSIM/releases), flash it in your root manager, and reboot. It installs the app too. Later updates need a reboot only if the manager offers one. A new installation starts switched off.
3. In LSPosed, enable **Hyper eSIM** with the scopes `com.android.phone` and `com.miui.euicc`.
4. Insert the eSIM card into SIM slot 2, open Hyper eSIM, turn on the eSIM bridge, and reboot when asked.

If you installed only the APK, for example from the LSPosed module repository, you still need the ZIP: it mounts the Xiaomi LPA as a system app.

## Usage

- Tap **Manage eSIM** in the app, or open Settings > Mobile network > eSIM, to install and manage profiles.
- If something does not work, tap the status card on the home page of the app seven times to open the troubleshooting page. It checks each step in order and can export logs.
- The Test tab checks the install flow with the mock code `LPA:1$test.esim.local$MOCK-TEST-001`. Codes with `test.esim.local` are never written to the card.
- To remove the module, uninstall it in the root manager and reboot. The system settings it changed are restored, and profiles on the card stay.

| Switch | Root | Description |
| --- | --- | --- |
| eSIM bridge | Yes | Turns the whole module on or off |
| System eSIM | No | Syncs with the eSIM switch in mobile network settings |
| Carrier app installs | No | Lets carrier and roaming apps open the install dialog |
| Open `LPA://` links | No | Opens activation links in the Xiaomi installer |
| Fix eSIM text in Settings | No | Replaces the "Replace SIM 2" hint |
| Keep LPA after umount | Yes | Keeps a copy of the LPA in `/data/app`, for apps that root managers unmount |
| eSTK.me SE selection | Yes | Auto (the SE that has the enabled profile), SE0 or SE1; only for cards with two SEs |

## Building

You need JDK 21, Gradle 9 and the Android SDK. Signing is read from `signing.*` in `probe/local.properties` or from the `SIGNING_*` environment variables.

```bash
gradle -p probe :app:testDebugUnitTest
gradle -p probe clean assembleRelease
python build_module.py
python finalize_release.py
```

`build_module.py` needs the Xiaomi LPA at `prebuilt/<SHA-256 of the file>.apk`. This repository does not provide it. The module was made for version 5.1.2.1 from the official global HyperOS 4 firmware of the Xiaomi 17 Ultra (`OS4.0.6.0.XPAMIXM`), where it is in `product/priv-app/MIUIEsimLPA` of the `mi_ext` partition. The APK of the app can be built without it.

The [Nightly Build](.github/workflows/nightly.yml) workflow downloads the file from the address in the `LPA_APK_URL` secret, which must end in `<SHA-256>.apk`, and checks it against that name. Every pushed commit gets a nightly build. Nightlies are named after the next stable version and come before it: `1.1.0-nightly` < `1.1.0-stable` < `1.2.0-nightly` < `1.2.0-stable`. Pushing a version tag such as `v1.0.1`, which must match `versionName` in `probe/app/build.gradle.kts`, builds and publishes a stable release, with the notes of that version from [CHANGELOG.md](CHANGELOG.md). Nightly and stable builds share one build number, which goes up by one with each build.

## License

Hyper eSIM is distributed under the [GNU General Public License, version 3](LICENSE).

The original code by jabe1122 is licensed under the [Apache License 2.0](LICENSE-APACHE), which allows it to be included in a GPLv3 project; its copyright and license notices are kept. The changes and additions by Lucas04-nhr are licensed under the GPL, version 3 or later. The app also contains GPL-3.0-only code from InstallerX Revived and KernelSU, so the combined work is available under version 3 only. See [NOTICE](NOTICE) for details.

The Xiaomi LPA in the flashable module is not covered by these licenses.
