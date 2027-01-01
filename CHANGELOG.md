# Changelog

The release workflow publishes the section of the tagged version as the release notes.

## 1.2.3

- The copyright notice on the About page now shows only the current year, based on the device’s date.
- Local builds now use the `-debug` suffix. You can update to a published build with the same build number.

## 1.2.1

- Fixed update checks not finding the stable build when a nightly of the same version is installed, for example 1020 after 1019. Nightly update checks now also offer stable builds with a higher build number.
- The troubleshooting page now opens with seven taps on the status card of the home page, in place of the diagnostic report, and is no longer listed in Settings. It now checks with root by itself when it opens and when you pull down.
- Nightly builds are now named after the next version, for example 1.2.1-nightly before 1.2.1-stable. The stable version counts as newer than its nightlies.

## 1.2.0

- The code for agreeing to the legal and privacy statement now appears 10 seconds after you reach the end of the statement. A progress bar is shown until then.
- The confirm button for withdrawing your agreement is now red.
- Updated the included Xiaomi LPA from 4.1.0.1 to 5.1.2.1.
- Fixed system apps and the Xiaomi LPA being told that the phone does not support eSIM while the bridge was on.

## 1.1.0

- Fixed update checks and downloads failing with `NOT_ENOUGH_SCTS` on Android 17 when an app such as AdGuard filters HTTPS traffic. Its certificate must be installed as a system certificate.
- Withdrawing your agreement now restarts Android right after the eSIM bridge is turned off. The phone does not fully reboot, so that temporary root is kept. The confirm button can be tapped after 10 seconds.
- Fixed the confirm button of that dialog wrapping onto two lines in English.
- On the About page, showing the first-run pages again and withdrawing your agreement are now on their own card at the bottom, and the authors come before the open source licenses.
- The app icon and name on the first first-run page now use the same gradient as on the About page.
- The code for agreeing to the legal and privacy statement is now at the end of the statement.
- The button on the last first-run page now reloads the app with its launch animation, like changing the language.
- The last first-run page now closes with the opening animation played backwards.
- The update dialog now shows what is new, in the language of the app.
- The update dialog now shows a progress bar while the update downloads. It can be closed without stopping the download.
- The eSIM card details page now shows the model, serial number, bootloader, firmware and language of eSTK.me cards that report them.
- The same page now shows the EID. For an eSTK.me card with two SEs, it shows the EID, free storage and free memory of each one. The middle part of EIDs, AIDs and serial numbers stays hidden until you tap it.
- The "Use SE1 for eSTK.me" switch is now "eSTK.me SE selection" with Auto, SE0 and SE1. It can be changed when the card has two SEs. Auto uses the SE that has the enabled profile. After a change you can soft-reboot right from the dialog. Your setting is kept.
- Updating the module no longer asks for a reboot when the hooks and system files have not changed. This works on KernelSU, SukiSU Ultra and KernelSU Next versions that support hot install, starting with the first update after this version.

## 1.0.2

- Releases are now built and published automatically, with notes from this changelog. The app and the module work the same as in 1.0.1.

## 1.0.1

First release of Hyper eSIM as an independent project.

- New first-run pages in the style of a phone setup wizard. To agree to the legal and privacy statement, scroll to its end and enter the code shown in it.
- The About page can show the first-run pages again and withdraw your agreement. Withdrawing also turns off the eSIM bridge and closes the app.
- The app now has one interface, Miuix. The Material 3 interface was removed; phones that used it switch to Miuix.
- Messages of the flashable module follow the system language: English, Simplified Chinese, Traditional Chinese or Japanese.
- Tested on a Xiaomi 17 Pro with HyperOS 4.0.10.0 and an eSTK.me Max card.
