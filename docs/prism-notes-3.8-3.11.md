## Prism notes
- Releases since 3.7.5: 3.8 (Smart Stack hands vertical swipes to a scrollable widget, right-edge grip always flips; app-list retries; widgets survive a restore), 3.9 (private space folds; hidden apps stay on Home and can be launched), 3.10 (Noctilucent Glow behind Settings, Feeds and the reader, band at 25%), 3.10.1 (bug sweep: search duplicates, categories by whole words, reader colours on Paper/Sepia, restore, Settings staying open after a theme change), 3.11 (label "Prism Launcher" on the app and Home activity; icon redrawn in the ribbon colours by `app/tools/icon_art.py`).
- None of 3.8 to 3.11 is confirmed on the phone yet.
- Signing: the original key was lost in a sandbox reset, so 3.8 started a new key (3.8 could not install over 3.7.5). Certificate SHA-256 starts `CD 2C 40 86 2C 0D 1F 5E`. The key file was sent to Ev as `prism-signing-key.p12`; it is not stored in this project. Ask him for it if the sandbox is empty.
- Source is not stored in this project (about 26,000 lines of Java). Ev has source zips for 3.7.5 and 3.8; later source exists only in the session that built it unless he asks for a zip.
- Build is Gradle-free: `app/build.sh <name>` (javac → dx → own resource/manifest packers → `tools/sign.py`, an APK Signature Scheme v3 signer). No lambdas or method references in the Java (dx).

