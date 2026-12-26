#!/usr/bin/env bash
# Sets up what app/build.sh needs, in $TC (default $HOME/tc): android.jar 36, dx.jar, and the
# Python packages its signer and verifier use (cryptography, apksigtool).
# Used by .github/workflows/build-release.yml and by anyone building locally.
# Every download is pinned and checked against its SHA-256, because this runs in the job that holds the signing key.
set -euo pipefail
TC=${TC:-$HOME/tc}
SABLE=1e98db1a199e8f7f85541af26bfc27019501b132     # Sable/android-platforms (android.jar stubs)
PREBUILT=f61cfbcb609173e1040753a2b9e8fbe8517343f9  # LineageOS/android_prebuilts_build-tools lineage-21.0

get() { # url, dest, sha256
  mkdir -p "$(dirname "$2")"
  if [ ! -f "$2" ] || ! echo "$3  $2" | sha256sum -c --quiet - 2>/dev/null; then
    curl -sSfL --retry 6 --retry-all-errors --retry-delay 10 "$1" -o "$2.part"
    echo "$3  $2.part" | sha256sum -c --quiet - || { echo "✗ checksum mismatch: $1" >&2; rm -f "$2.part"; exit 1; }
    mv "$2.part" "$2"
  fi
}

echo "▸ android.jar 36"
get https://raw.githubusercontent.com/Sable/android-platforms/$SABLE/android-36/android.jar $TC/aj/android-36/android.jar d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a

echo "▸ dx"
get https://raw.githubusercontent.com/LineageOS/android_prebuilts_build-tools/$PREBUILT/common/framework/dx.jar $TC/bt/common/framework/dx.jar 5f6487da171f50eb500abe1f1a465f19b1978ca3ef4cbfcc05ce01418bfaba3a

echo "▸ Python packages (signer + verifier)"
python3 -m pip install -q cryptography==44.0.3 apksigtool==0.1.0
echo "▸ Toolchain ready in $TC"
