#!/usr/bin/env bash
# Makes Prism the home app, as it is on a real phone.
set -euo pipefail
adb shell cmd package set-home-activity "$APP/.HomeActivity" > /dev/null
