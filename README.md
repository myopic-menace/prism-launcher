# Prism Launcher

Ev's custom Android home-screen launcher (package `app.personal.launcher`): home grid and dock, app drawer with categories and private space, websites, chats and app actions added to Home from other apps, universal search with the apps you likely want now and typed commands (timers, conversions, calculator, notes), RSS feeds and reader, a Cut Glass clock, Music and Timer widgets, Quick Note widgets (named notes, Quick Settings tiles, share/selected-text, notification jot box), Smart Stacks, two-tone launcher icons and an outlined glass dock (Ev's Prism design handoff, since 5.3), a letter-wave or wheel app drawer, four live wallpapers that play once on unlock (with an optional Cut Glass lock screen clock, also an Android widget), and the Duskfall 2.1 look (Ev's one look for all his apps: one dark palette, one frosted card with a faint line and a raised shadow, mint titles, pill buttons, a mint-periwinkle-lilac gradient for bars and main buttons, Jost) everywhere. Screens keep to one line for each thing, with the less used parts folded up or under More; holding a line in Settings reads what it does. `tools/screen-shots/` draws Prism's real screens and icon looks to PNGs without a phone.

**Latest release:** see the repository's Releases page (versions and notes are in `releases/`).

## What's in this repo

| Folder | What it is |
|---|---|
| `app/` | Complete, buildable source of the current release (Java, resources, manifest, custom packers, signer) |
| `releases/` | The signed APK of the current release, published by the release workflow |
| `archive/` | Older APKs (3.8) |

Only the 3.8 source had been saved, so the 3.9 to 3.13.1 changes were ported back from a jadx decompile of the signed 3.13.1 APK (2026-12-10). Checks: the rebuilt APK's manifest, resources.arsc and every resource file are byte-identical to 3.13.1, and decompiling the rebuilt classes.dex matches the 3.13.1 classes except for compiler-level differences (inlined private helpers, constant folding). The port has not been run on a phone yet, so treat the next release as the real test.

Release notes: `releases/notes-<version>.md` (3.13.1 onward), [`docs/prism-notes.md`](docs/prism-notes.md) (3.12, 3.13) and [`docs/prism-notes-3.8-3.11.md`](docs/prism-notes-3.8-3.11.md).

## Build

`TC=<toolchain dir> KEY=<path to .p12> KEY_PASS=<password> app/build.sh [name]`: javac, dx, then `tools/mkres.py` and `tools/axml.py` (own resource and manifest packers), `tools/mkapk.py`, `tools/sign.py` (APK Signature Scheme v3 signer, needs Python `cryptography`) and `apksigtool verify` (`pip install apksigtool`). `TC` needs `aj/android-36/android.jar` and `bt/common/framework/dx.jar`; `TC=<dir> tools/toolchain.sh` sets both up and installs the Python packages. Output: `app/build/out/<name>.apk`. No lambdas or method references (dx).

## Signing key

Not in this repository, on purpose. Every release must be signed with the same key to install over the previous one and keep data. The key is `prism-signing-key.p12` (alias `launcher`, certificate SHA-256 starts `CD 2C 40 86`, pinned in `signing-cert.sha256`). The owner keeps the one saved copy with the build notes for their apps, outside this repository. Every build, by a person or an assistant, must use that saved key and nothing else; never create a new one, and if it can't be found, stop and ask. Build scripts read the password from a file or `KEY_PASS`; none is stored here.

## Building

Gradle-free, no Android SDK. Set up the toolchain described in [`docs/android-build-toolchain.md`](docs/android-build-toolchain.md) (dx, zipalign, android.jar, aapt2, apksig, all from GitHub/PyPI), restore the key, then run the build script as shown above. Conventions shared by all of Ev's apps (target device, versioning, look) are in [`docs/app-conventions.md`](docs/app-conventions.md).

Target: Pixel 10 on GrapheneOS, sideloaded APK.

## Releasing (Obtainium)

Installs and updates come from this repo's GitHub Releases, which Obtainium watches (add the app in Obtainium with this repo's URL).

1. Bump the version in `AndroidManifest.xml` (`versionCode` must go up).
2. Build and sign with the same key as every earlier release (see Signing key). A different key can't install over the old app.
3. Commit the APK as `releases/PrismLauncher-<version>.apk`, with optional notes in `releases/notes-<version>.md`, along with the source changes. Move the previous APK to `archive/` or delete it.
4. Push to `main`. `.github/workflows/release.yml` creates release `v<version>` with the APK attached, and Obtainium offers the update.

### Releasing from GitHub (no key on your computer)

GitHub can build and sign a release itself, so any assistant (Claude, ChatGPT/Codex) or a person can ship from the repository alone:

1. Bump `android:versionCode` and `android:versionName` in `app/AndroidManifest.xml`, add `releases/notes-<version>.md`, and push to `main`.
2. Run **Actions > Build and sign release > Run workflow** on `main`. It sets up the toolchain (`tools/toolchain.sh`, pinned downloads), restores the key from the repository secrets `PRISM_KEYSTORE_B64` and `PRISM_KEYSTORE_PASSWORD`, runs `build.sh` (which refuses any key but the pinned one), commits `releases/PrismLauncher-<version>.apk` in place of the previous APK, and starts the publish workflow.
3. Tick **dry run** to only build and sign, with nothing committed or published.

The secrets hold the same saved key as above. If they are missing the workflow stops; never replace them with a new key.
