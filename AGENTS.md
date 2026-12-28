# AGENTS.md

Notes for coding agents working in this repository. They collect the conventions and
decisions from earlier work sessions. The user-facing documentation is [README.md](README.md)
(English).

## Project

Hyper eSIM: a KernelSU / SukiSU / Magisk + LSPosed module that bridges removable physical eUICC cards
(ESTKme, Xiaobai, 9eSIM, Xesim, 5ber and other EasyEUICC-compatible cards) in SIM slot 2 to the
stock Xiaomi LPA (`MIUIEsimLPA.apk`, unmodified) on HyperOS 4 (Android 15-17). It is based on
`jabe1122/HyperOS4-ESTKme-eSIM-LPA` and maintained independently.

- `probe/app`: LSPosed module and control app. Source package `io.github.local.esimh4probe`,
  applicationId `top.lucas04.hyperesim` (matches the LSPosed Repo entry; do not change).
  - `CompatModule.java`: LibXposed entry point and helpers shared by the hooks. The hooks are in
    `PhoneHooks.java` (`com.android.phone`, control IPC) and `LpaHooks.java` (Xiaomi LPA);
    `OmapiBridge.java` is the APDU bridge. Install hooks through `HookHealth` so that the
    troubleshooting page can report the ones that fail.
  - `Apdu`, `IsdrAid`, `EuiccInfo`, `EstkInfo`, `SeOptions`, `ActivationCode`, `AgreementCode`, `Versions`, `Changelog`,
    `SimTextRewriter`, `Troubleshooting`: logic without Android imports, covered by the JVM unit tests in
    `probe/app/src/test`. Keep them free of Android imports and update the tests with them.
  - SEs of eSTK.me cards are SE0 and SE1 everywhere, as on the card. `OmapiBridge.sePref()` resolves
    the SE setting for the inserted card.
  - `CardTypeGuard.java`: fail-closed ISD-R detection and switch-state cache.
  - `MainActivity.java` holds the logic of the main screen and `MainScreen.kt` its Compose pages;
    `DashboardModel.java` / `MainUiState.kt` hold the state they show.
  - `TesterPage.java`: the "Test" tab (simulated carrier provisioning).
  - `Onboarding.java`: first-run pages and the legal and privacy statement, shown by
    `OnboardingActivity` (first launch) and `LegalActivity` (About page). Keep the statement true:
    update it with any change to network access, stored data or permissions, and raise
    `STATEMENT_VERSION` when users have to agree again. Agreeing needs scrolling to the end and
    typing the code (`AgreementCode`) shown below the last section after a 10-second progress bar; the last first-run page
    reloads the app like a language change (`AppRestart`); the About
    page shows the statement without the code, opens the first-run pages again, and can withdraw
    the agreement (`Onboarding.withdraw`), which also turns the eSIM bridge off
    and soft-reboots (restarts zygote, so that temporary root survives; seven taps on
    the title of the dialog skip the restart). Seven taps on the
    first text of that statement open the first-run pages with the code, for tests.
  - Secondary pages come in pairs: `*Activity.java` plus a Compose `*Screen.kt`.
    Read-only information pages extend `InfoPageActivity`, shown by `InfoPageScreen.kt`.
- `probe/ui`: shared UI module (`io.github.local.esimh4ui`): theme config, glass and background
  effects, bottom bar, language setting, the message dialog (`UiKit.java`), `MiuixKit.kt`.
- `module_src/`: shell scripts and configuration of the flashable module. CI runs ShellCheck on them.
- `build_module.py`: packages the flashable module from `module_src/` (ships the arm64-v8a APK of the ABI split).
  It also writes `reboot.sha256`, a hash of what only a reboot loads: the code of `CompatModule` and every
  class it uses, the Xposed metadata, `system/` and `post-fs-data.sh`. When it equals that of the running
  module, `customize.sh` asks the manager for a hot install without a reboot. Keep UI code out of the
  classes that the hooks use, or every UI change needs a reboot again.
- `finalize_release.py`: checks the outputs and writes SHA-256 sums.
- `.github/workflows/nightly.yml`: nightly CI build, and stable builds started by hand.

## Licensing

- The project is distributed under GPL-3.0 (`LICENSE`). The original code stays under Apache-2.0
  (`LICENSE-APACHE`). Keep `NOTICE`, the file headers and the app's licenses page (`LicenseData.java`)
  in step.
- New source files start with `SPDX-License-Identifier: GPL-3.0-or-later` and
  `Copyright (C) 2026 Lucas04-nhr`. Files with code from the original project or from other projects
  keep the notices they have.
- `MIUIEsimLPA.apk` is proprietary. Never commit it: CI downloads it from the `LPA_APK_URL` secret and
  checks it against the SHA-256 in its file name. Do not write the hash or the address into the repository.

## Local builds

- Do not build or test locally unless the user explicitly asks for it. This covers every Gradle task,
  including unit tests and the packaging scripts. Permission for one build does not cover later ones.
  Otherwise, stop at the edits, say clearly that the change has not been built or tested, and leave it to CI.
- Do not download or install a toolchain (JDK, Gradle, Android SDK packages) without asking first.
- The build number follows the same rule as CI: the highest `refs/build-number/<number>` on `origin`
  plus one, the number that CI would take for the next commit. Read it, but never create the ref locally:

  ```sh
  git ls-remote origin 'refs/build-number/*' | sed 's|.*/||' | sort -n | tail -n 1
  ```

  Pass the next number in `BUILD_VERSION_CODE`.
- The version name of a local build always ends in `-debug`, never in `-nightly` or `-stable`.
  `probe/app/build.gradle.kts` does not do this yet: it adds `-nightly` outside CI too. Before the first
  local build, make it add `-debug` when `GITHUB_ACTIONS` is not `true`, and let `Versions.java` accept that
  suffix and treat it like a nightly, because the update check rejects it now. HyperBackport has both changes.
- Name a copy of the module `XiaomiEsimLPA-HyperOS4-v<version>-debug.<number>.zip`, such as
  `XiaomiEsimLPA-HyperOS4-v1.2.3-debug.1026.zip`.
- Sign local builds, debug builds included, with the release key, so that they can replace an installed CI
  build. Gradle reads it from `signing.*` in `probe/local.properties`, which Git ignores. Without these entries it
  falls back to the debug key: stop and tell the user instead. Never commit or print signing material.

## Building and verification

- The user builds through CI. Build locally only as described in "Local builds".
- CI command: `gradle -p probe clean assembleRelease` (or `assembleDebug`), then
  `python build_module.py [--debug]` and `python finalize_release.py [--debug]`.
- CI runs the unit tests first: `gradle -p probe :app:testDebugUnitTest`.
- Release builds are R8-minified and signed; signing comes from `probe/local.properties`
  (`signing.*`) or `SIGNING_*` environment variables. Never commit signing material.
- APKs are split by ABI: universal, `arm64-v8a`, `armeabi-v7a` only.

## Dependencies and toolchain

- Versions live in [probe/gradle/libs.versions.toml](probe/gradle/libs.versions.toml). AGP and
  Kotlin follow the `compose-miuix-ui/miuix` main branch; Miuix is on a `0.9.5` release candidate. Keep code
  easy to move to later Miuix releases.
- AGP 9 compiles Kotlin itself. Modules must not apply `org.jetbrains.kotlin.android`; it is only
  declared at the root to pin the Kotlin version.
- Compose comes in through Miuix. Do not add a Compose BOM.
- The open source licenses list is generated at build time by the AboutLibraries Gradle plugin.
  Do not maintain it by hand.

## CI (nightly)

- Publish nightlies as workflow artifacts, not as GitHub Releases.
- The default build is the R8 release; `workflow_dispatch` has an option to build the debug APK
  instead. Upload the R8 mapping file as an artifact.
- Pushes to every branch build a nightly. Pushing a version tag (`v1.0.1`) makes a stable build, which the
  `release` job publishes as a GitHub Release. The tag must match `versionName`, and `CHANGELOG.md`
  must have a section for that version (`## 1.0.1`): it becomes the release notes.
- Version names follow `1.1.0-nightly` < `1.1.0-stable` < `1.2.0-nightly` < `1.2.0-stable`. `versionName` in
  `probe/app/build.gradle.kts` is the next stable version, without a suffix; Gradle adds `-stable` to
  CI builds made from a version tag and `-nightly` to all other CI builds. Tags and changelog headings have
  no suffix. Raise `versionName` in the first commit after a release, or CI stops the nightly. Nightlies
  have no tag and no changelog section of their own: their changes go under the heading of the stable version.
- The update dialog reads `CHANGELOG.md` and its translations (`CHANGELOG.zh-CN.md`, `CHANGELOG.zh-TW.md`,
  `CHANGELOG.ja.md`) from GitHub, at the release tag or the nightly's commit. Update all four together and
  keep the `## <version>` headings the same; a version without a translation is shown in English.
  For a nightly it shows the entries that the changelog at the installed build's commit does not have yet.
- Nightly and stable builds share one build number: the last one plus one, stored as the git ref
  `refs/build-number/<number>`. Do not delete those refs.
- Scheduled runs and pushes skip commits that already have a nightly. The app's update check reads
  the number from the artifact name, so keep the name format and `Versions.java` in step.
- The job summary lists each artifact with its size and SHA-256.

## UI conventions

The app has one UI style, Miuix. Material 3 support was removed; do not add it back.

- **Compose everywhere.** Every page must be written in Compose with Miuix components, not with
  Views.
- Reference implementations for the Miuix look: SukiSU Ultra's Miuix theme and the
  `compose-miuix-ui/miuix` example app. Match them for progressive background blur, glass and
  floating-glass top bars, buttons whose background fades in on scroll, the floating liquid-glass
  bottom bar, and predictive back.
- Secondary pages use the OS4 background effect and the glass back button. When scrolled, their
  top bar must look like the other Compose pages. Keep top bar title sizes moderate.
- Status uses SukiSU-style colors: green for working, red for not working. The top of the home
  page has a SukiSU-style status banner.
- Use pull-to-refresh (Miuix's own component where one exists) instead of refresh buttons.
- Use system `Toast` for all messages, not custom snackbars.
- Tappable cards use the Miuix press-feedback tilt with haptic feedback.
- Settings sliders show a value indicator and the theme's colors.
- Keep page state in the model classes (`DashboardModel`, `MainUiState`), not in the composables.
- When the mock app is disabled, hide the "mock install" button on the home page.
- Launcher icon: themed monochrome foreground only (no legacy icons), kept inside the adaptive
  icon safe zone so that launchers with strong masks do not crop it.
- The app name is `Hyper eSIM`. Localized strings exist for `values`, `values-zh`,
  `values-b+zh+Hant` and `values-ja`; update all of them when adding strings.
- About and licenses pages: no commit counts, and no "adapted from the Miuix example" credit
  lines. Tapping a third-party library opens its web page.

## Safety rules (do not weaken)

- The test flow (`test.esim.local`) must never send write or reset APDUs to the physical card.
- Only sync the `/data/app` update layer after the `/product/priv-app` privileged mount
  (`FLAG_SYSTEM`) is confirmed.
- Disabling or removing the module must restore everything (`pm uninstall-system-updates`,
  backed-up settings and properties).
- Fail safe when the removable card is pulled while the bridge is still active, and restore
  physical SIM selection when the eUICC is removed.

## Git

- Never commit, amend, rebase or push without the user's explicit approval for that action.
  Propose the commit message first.
- Do not add `Co-authored-by` or AI attribution trailers.
- Commit messages: Conventional Commits in English (`feat:`, `fix:`, `build:`, `chore(style):`).
- Commits are GPG-signed (`commit.gpgsign` is on). When rewriting history, keep the original
  author dates.
- Remotes: `origin` is `Lucas04-nhr/Hyper-eSIM`. `fork` (`Lucas04-nhr/HyperOS4-ESTKme-eSIM-LPA`) is
  only for pull requests to `upstream`, the original repository. Its `main` and `feat/miuix` branches
  are the heads of open pull requests, so do not push Hyper eSIM changes there.

## Writing style

- Reply to the user in the language they use (usually Chinese).
- Code comments and commit messages are in English. The README is in English.
- No emoji in code, comments, docs or commit messages.
