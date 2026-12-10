# Prism Launcher

Ev's custom Android home-screen launcher (package `app.personal.launcher`): home grid and dock, app drawer with categories and private space, universal search with typed commands (timers, conversions, calculator, notes), RSS feeds and reader, Quick Note widgets (named notes, Quick Settings tiles, share/selected-text, notification jot box), Smart Stacks, glass icon looks with tilt shimmer, and the Noctilucent Glow theme.

**Latest release: 3.13.1 (versionCode 36).**

## What's in this repo, and what's missing

The full editable source of the newest versions was never saved outside the session that built them, so this backup is in three parts:

| Folder | What it is | Version |
|---|---|---|
| `app/` | Complete, buildable source (Java, resources, custom packers, signer) | **3.8** (last source zip, 2026-11-10) |
| `releases/` | Signed APKs: `prism-launcher-3.13.1.apk` (install this) and `prism-3.8.apk` | 3.13.1, 3.8 |
| `decompiled-3.13.1/` | The 3.13.1 APK decompiled with jadx 1.5.1: Java for every class plus `resources/` (manifest, res) | 3.13.1 |

The changes from 3.9 to 3.13.1 (private space folding, hidden apps on Home, Noctilucent Glow, the 3.10.1 bug sweep, the Prism Launcher rename and icon, quick-note tiles/notification/share, named notes, feed long-press unsubscribe, notes added at the bottom) exist only in the APK and its decompiled Java. About 20 methods across 12 classes (SearchView, AppRepo, Backup, StackView, FeedPageView, HtmlBlocks, FeedManagerView, Tilt, SettingsView, Customize, Sheet, ResizeOverlay) did not decompile cleanly and are marked in the output. Comments and original local variable names are lost in decompiled code. To continue from 3.13.1, port the decompiled changes into `app/`, and keep a source copy of every future release here.

Release notes: [`docs/prism-notes.md`](docs/prism-notes.md) (3.12 onward) and [`docs/prism-notes-3.8-3.11.md`](docs/prism-notes-3.8-3.11.md).

## Build (3.8 source)

`app/build.sh <name>`: javac, dx, then `tools/mkres.py` and `tools/axml.py` (own resource and manifest packers), `tools/mkapk.py`, and `tools/sign.py` (APK Signature Scheme v3 signer, needs Python `cryptography`). Set `KEY` (path to the .p12) and `KEY_PASS`. Paths at the top assume `/home/claude/launcher`; edit `ROOT` for your machine. No lambdas or method references (dx).

## Signing key

Not in this repository, on purpose. Every release must be signed with the same key to install over the previous one and keep data. The key is `prism-signing-key.p12`, which was sent to Ev in the Launcher chat on 2026-11-10; it is not stored in the project (certificate SHA-256 starts `CD 2C 40 86`). Build scripts read the password from a file or `KEY_PASS`; none is stored here.

## Building

Gradle-free, no Android SDK. Set up the toolchain described in [`docs/android-build-toolchain.md`](docs/android-build-toolchain.md) (dx, zipalign, android.jar, aapt2, apksig, all from GitHub/PyPI), restore the key, then run the build script as shown above. Conventions shared by all of Ev's apps (target device, versioning, look) are in [`docs/app-conventions.md`](docs/app-conventions.md); the default palette is in [`docs/noctilucent-zen-palette.md`](docs/noctilucent-zen-palette.md).

Target: Pixel 10 on GrapheneOS, sideloaded APK.
