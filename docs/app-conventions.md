# App conventions

Rules that apply to every app in this project.

## Target and delivery
- Device: Pixel 10 running the latest GrapheneOS.
- Deliver a directly downloadable signed APK. No GitHub or other accounts for him to set up.
- Every release is signed with the same key so it installs over the previous one and keeps data. Never ship the keystore in a source zip.
- Send source code as a zip only when he asks.
- Test as far as possible without a device (decompiled-bytecode checks, JVM tests, Playwright). Say plainly when something could not be run on a phone.

## Look and feel
- Since 5.7 Prism follows Duskfall 2.1, Ev's one shared look for all his apps (duskfall/Duskfall-2.1.md in the project files); it wins over the notes below. One card everywhere (Raised.card; on Home Raised.home, frosted over Prism's wallpapers, solid #0E1424 over others): faint white-13% line, outer shadows, 22dp corners, 20dp inside. Card titles mint (Aurora.cardTitle), numbers white, buttons are pills, lists are rows in one card (the feed's rows are Raised.piece). Widgets line up with the dock and are 20dp apart (CellLayout.INSET_DP). Only the dock keeps the bright line (Glass.dock). Sheets, menus and the reader keep the 2.0 surface.
- WidgetHost: other apps' widgets get no margin from Android, sit on the same card, and are told with the widget option `duskfall_glass` = true (a boolean Ev's other apps read, so never rename it). A Smart Stack casts one shadow for its cards, as they are clipped at its edge.
- Since 5.3 Prism's Home and drawer follow Ev's Prism design handoff, which wins over Duskfall where they differ: glass with a fine outline (Glass.java: line 1.3dp at 140 degrees, 22dp corners), two-tone launcher icons (TwoTone.java holds the 24 drawings, IconDrawings.java decides which app gets which; one app per drawing, a hand-picked drawing wins), bare icons in the dock. The drawer's Letters layout is LettersView (the letters) with the grid or WheelView. Two-tone art is for launcher icons only; icons inside screens stay line icons.
- ACTION_USER_PRESENT is sent by SystemUI, not the system user: a receiver registered RECEIVER_NOT_EXPORTED never gets it. PrismWallpaper registers exported, and HomeActivity.onResume tells it too (homeShown).
- Since 5.6.3 every drawer layout has one Glass.bar for search, chips are Glass.pill (without categories Hidden Apps is an eye in the bar instead, Ev's pick), and a dark fade sits behind them (DrawerView.fade).
- Since 5.6 PrismWallpaper can draw the Cut Glass numerals on the lock screen (LockClock, pref lock_clock, off by default; switch in SettingsView.lockClock, reached from Settings and the Wallpapers sheet). It redraws on ACTION_TIME_TICK, registered only while the locked wallpaper is in sight. CutGlassWidget is the same clock as an Android widget, a picture redrawn by a non-waking exact alarm each minute; res/layout-anydpi and res/xml-anydpi are packed by mkres.py, and axml.py knows only the widget attributes used there.
- Since 5.5 Prism's Home cards all use Glass.card. CutGlass.java draws the clock numerals: a tint and one outside line per digit, nothing inside a digit. The Timer widget (PrismTimer) is Prism's own, one at a time, kept as an end time plus AlarmManager.setAlarmClock; typed timers still go to the Clock app. The Music widget reads media sessions through BadgeService's access, never notification content.
- Since 5.9 a Home item can be a shortcut into an app (HomeItem.sid, Pins.java): an AppEntry like any other, so folders, the dock and Undo work on it. Android keeps a shortcut only while Prism has it pinned, and `pinShortcuts` replaces an app's whole list, so always go through Pins.keep. PinActivity is the box other apps' "Add to Home screen" opens.
- Since 5.10 an icon can have a second app or shortcut on a swipe up (HomeItem.up) and a folder can open its first app on a tap (HomeItem.cover); both are off until set, and without them a swipe up opens the drawer from anywhere. AutoBackup saves a backup a week to a picked folder as you leave Home; its own settings never go in a backup.
- Since 5.9 notification text is read in one place only, Peek.java: when an icon's menu opens, only after he turned it on, never kept. Likely.java (which apps search offers first) keeps its log in its own file, out of backups; turning it off forgets it.
- Since 5.4 Prism has its own live wallpaper (PrismWallpaper, SceneGl; shaders and finished stills in assets/scenes/, copied from the handoff). It plays once on unlock and never loops. Frosted glass on Home (Frost.java) is a small blurred copy of the still, made once and lined up with the screen; never blur live. With any other wallpaper glass uses its plain solid fill. The app never changes the wallpaper by itself.
- Since 5.3.1 Prism's other screens (Settings, sheets, feed, search, dialogs) follow Duskfall 2.0 (standard in the project files, duskfall/): cards, bars and sheets 22dp corners, 20dp between cards and inside them, line icons 2.1 thick. Reading pages keep 14dp (Aurora.R_READ).
- Tokens every version of Duskfall shares: one dark palette, backdrop #04091A to #141F38 (55%) to #000103 with nothing moving behind screens; 12dp corners for fields, chips and tiles; 20dp gutters, 54dp buttons, 58dp rows; text #F4F6FA and #AEB6CC in Jost, uppercase headings tracked 0.16em; the gradient #BAF8F0, #B4C0FF (55%), #E4C0F4 only for primary actions, key numbers, active markers and data. Motion: one curve cubic-bezier(.45,.05,.25,1); enter 24dp over 0.9s staggered 65ms (max 325ms); travel 0.48s; press grows to 104.5% over 0.16s; nothing bounces, flashes or loops; reduced motion shows the final state. Sheets sit at the bottom with a handle; confirmations and destructive choices in a centred dialog with Cancel; both over a 5dp blur. Tokens are in Aurora.java, motion in Moon.java, the backdrop in AuroraSky.java. (Those class names are from older looks.)
- Bundled fonts are fine (Ev, Dec 15 2026): Jost ships under the OFL in assets/fonts. Keep the app footprint small.
- No auto-generated matching wallpapers or time-of-day color shifts (Prism).

## Working style
- Give suggestions as a numbered list so he can reply with numbers.
- He often approves several ideas per round.
- Keep replies short. After a build: version, how it installs, what changed.
- He reports bugs briefly ("it crashed", "not lined up"); diagnose the root cause without a clarifying round.

## Versioning
- Semantic-ish: major for redesigns or big feature sets, minor for features, patch for fixes.
- A release should install over the previous one and keep progress and data.
