#!/usr/bin/env bash
# Draws Prism's real screens and icon looks to PNG files on a computer, with no phone or emulator: the app's own
# classes run on Robolectric (Android's own drawing code) with made-up apps and feed articles.
#
#   tools/screen-shots/shots.sh [out dir] [test] [screens]
#     test:    Shots#icons (every icon look in a grid), Shots#screens, Shots#columns (Home at 3 to 6
#              columns, set by tapping, with checks), Shots#underline (a tab underline on its way)
#              Shots#sheet (every app icon in its three forms), DrawerChecks (letters, wheel, icon drawings, no pictures),
#              WidgetChecks (clock, music, timer and note cards; WidgetChecks#sizes draws each at every size)
#              Checks (what the app does, with no pictures: undo, reading place, blur, feeds and more)
#              PowerChecks (what Prism costs while nothing much happens; grep POWER in the log for the numbers)
#              PartChecks (one check for each thing the 5.7.6 audit put right)
#              ReachChecks (feed lists from other apps, connections that drop)
#              WeekChecks (what a normal week of use turned up in 5.7.9: reminders, calls, the feed keeping its place)
#              LookChecks (measures every screen and what every button in Settings opens: cut-off, overlapping, hard to
#              read, too close to an edge; run it with FONT=1.3 and FONT=2 too; faults are the LOOK lines in the log)
#              StayChecks (settings are kept, Back gets Home, leaving and coming back, files and internet that fail,
#              updating over old data, unread counts that agree)
#              QuietChecks (the shorter screens of 5.11: everything that was folded up or moved is still there and works)
#              PinChecks (Add to Home from other apps), HandyChecks (likely apps, what is waiting in an icon's menu)
#              or TouchChecks (two fingers, double taps, clock and dark mode changes, and a random tapper: SEEDS=1,2
#              picks its runs, TRACE=1 prints every step). Run the Checks classes one at a time.
#     screens: comma list of home, settings, icons, drawerset, homeset, clock, drawer, drawerchips, feed, reader,
#              sheet, colours, widgets, cards, confirm, prompt, search, hidden, drawerfew, drawermany, homefull,
#              homelabels, folder, appmenu, stackmenu, edit, resize, dragfolder, dragremove, homemenu, stackedit,
#              noteedit, undo, searchset, noteset, feedset, motion, general, badges, hiddenapps, apppicker, customize,
#              glyphstyles, feedman, feedone, addfeed, feedempty, feedmenu, refresh, readerend, readerkinds, readertheme, searchempty,
#              searchcalc, searchnone, quicknote, private, privatelocked, drawersearch (see the open_* methods in Shots.java)
#              letterwave, letterfirst, wheel, wheelsearch, wavesearch, wheelprivate, letterstop, letterscols, drawings, wallpapers, glass, timerset, lockclock,
#              drawerbar, drawerbarhidden, drawerbartop
#     SCENE=0 to 3 puts one of Prism's wallpapers behind Home
#     APPS=folder draws a realistic app list from the pictures there (apps.txt: name|package|picture.png|kind|#background)
#     FONT=1.3 (or up to 2) draws them with the phone's larger text sizes
#
# Needs Java 17+, Maven, git and the toolchain from tools/toolchain.sh (TC). The first run downloads about 600 MB
# into ~/.m2. Only github.com and Maven Central are used: androidx.test:monitor, which Robolectric needs and only
# Google's Maven publishes, is compiled here from its source. .github/workflows/checks.yml
# runs all of them on every pull request and before every release. Nothing here goes into the APK.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd); ROOT=$(cd "$HERE/../.." && pwd)
OUT=${1:-/tmp/prism-screen-shots/out}; T=${2:-Shots}; SCR=${3:-home,settings,drawer,feed,reader,sheet}
WORK=${WORK:-/tmp/prism-screen-shots}; M2=${M2:-$HOME/.m2/repository}; TC=${TC:-$HOME/tc}
SDK=16-robolectric-13921718
ANDROID_TEST=d32bb14109c3a7dcff24166dbdbe5c13acd0825e   # android/android-test, source of androidx.test:monitor
mkdir -p "$WORK" "$OUT"
q() { grep -vE 'JAVA_TOOL|_JAVA_OPTIONS|^Note' || true; }
# Maven Central now and then drops a download; try a few times before giving up
get() { local i; for i in 1 2 3; do mvn -q -B dependency:get "$@" && return 0; sleep $((i * 10)); done; return 1; }
AA=$M2/org/robolectric/android-all/$SDK/android-all-$SDK.jar
[ -f "$AA" ] || get -Dartifact=org.robolectric:android-all:$SDK 2>&1 | q
[ -f "$M2/org/robolectric/android-all-instrumented/$SDK-i7/android-all-instrumented-$SDK-i7.jar" ] || get -Dartifact=org.robolectric:android-all-instrumented:$SDK-i7 2>&1 | q
if [ ! -f "$M2/local/androidx/test/monitor/1/monitor-1.jar" ]; then
  EP=$M2/com/google/errorprone/error_prone_annotations/2.36.0/error_prone_annotations-2.36.0.jar
  [ -f "$EP" ] || get -Dartifact=com.google.errorprone:error_prone_annotations:2.36.0 2>&1 | q
  AT=$WORK/android-test
  if [ "$(git -C "$AT" rev-parse HEAD 2>/dev/null || true)" != "$ANDROID_TEST" ]; then
    rm -rf "$AT"; git init -q "$AT"
    git -C "$AT" fetch -q --depth 1 https://github.com/android/android-test "$ANDROID_TEST"
    git -C "$AT" checkout -q FETCH_HEAD
  fi
  rm -rf "$WORK/monitor"; mkdir -p "$WORK/monitor"
  javac -nowarn -proc:none -cp "$AA:$EP" -d "$WORK/monitor" $(find "$HERE/stubs" -name '*.java') \
    $(find "$AT/runner/monitor/java" -name '*.java' | grep -v 'runtime/ExposedInstrumentationApi') 2>&1 | q
  (cd "$WORK/monitor" && jar cf "$WORK/monitor.jar" .)
  mvn -q -B install:install-file -Dfile="$WORK/monitor.jar" -DgroupId=local.androidx.test -DartifactId=monitor -Dversion=1 -Dpackaging=jar 2>&1 | q
fi
# the resources as Android reads them: the build's unsigned APK (build.sh stops at signing without the key, after making it)
TC=$TC KEY_PASS=${KEY_PASS:-none} bash "$ROOT/app/build.sh" >/dev/null 2>&1 || true
[ -f "$ROOT/app/build/out/unsigned.apk" ] || { echo "app/build.sh did not make unsigned.apk" >&2; exit 1; }
S=$WORK/stage; rm -rf "$S"; mkdir -p "$S/src" "$S/testres/com/android/tools"
cp -r "$ROOT/app/src/app" "$S/src/"
printf 'android_merged_manifest=%s\nandroid_resource_apk=%s\nandroid_custom_package=app.personal.launcher\n' "$ROOT/app/AndroidManifest.xml" "$ROOT/app/build/out/unsigned.apk" > "$S/testres/com/android/tools/test_config.properties"
LOG=$WORK/maven.log
if ! (cd "$HERE" && mvn -B -Dstage="$S" -Dshots.out="$OUT" -Dtest="$T" -Dshots.screens="$SCR" -Dshots.font="${FONT:-1}" test) > "$LOG" 2>&1; then
  grep -vE 'JAVA_TOOL|_JAVA_OPTIONS' "$LOG" | grep -E 'ERROR|Exception|Caused by|SHOT' | head -30 >&2
  echo "✗ failed, full log: $LOG" >&2; exit 1
fi
grep 'SHOT FAIL' "$LOG" >&2 || true
echo "✓ pictures in $OUT"
