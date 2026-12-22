# App conventions

Rules that apply to every app in this project.

## Target and delivery
- Device: Pixel 10 running the latest GrapheneOS.
- Deliver a directly downloadable signed APK. No GitHub or other accounts for him to set up.
- Every release is signed with the same key so it installs over the previous one and keeps data. Never ship the keystore in a source zip.
- Send source code as a zip only when he asks.
- Test as far as possible without a device (decompiled-bytecode checks, JVM tests, Playwright). Say plainly when something could not be run on a phone.

## Look and feel
- Default palette: Noctilucent Zen (`noctilucent-zen-palette`), glassy: translucent surfaces, soft light borders, teal-to-plum gradient top to bottom.
- Exceptions are named per app (Nona uses Aurora Alloy).
- Since 5.7 Prism follows Duskfall 2.1, Ev's one shared look for all his apps (duskfall/Duskfall-2.1.md in the project files); it wins over the older notes below. One card everywhere (Raised.card; on Home Raised.home, frosted over Prism's wallpapers, solid #0E1424 over others): faint white-13% line, outer shadows, 22dp corners, 20dp inside. Card titles mint (Aurora.cardTitle), numbers white, buttons are pills, lists are rows in one card (the feed's rows are Raised.piece). Widgets line up with the dock and are 20dp apart (CellLayout.INSET_DP). Only the dock keeps the bright line (Glass.dock). Sheets, menus and the reader keep the 2.0 surface.
- WidgetHost: other apps' widgets get no margin from Android, sit on the same card, and are told with the widget option `duskfall_glass` = true (a boolean Ev's other apps read, so never rename it). A Smart Stack casts one shadow for its cards, as they are clipped at its edge.
- Since 5.3 Prism's Home and drawer follow Ev's Prism design handoff, which wins over Duskfall where they differ: glass with a fine outline (Glass.java: line 1.3dp at 140 degrees, 22dp corners), two-tone launcher icons (TwoTone.java holds the 24 drawings, IconDrawings.java decides which app gets which; one app per drawing, a hand-picked drawing wins), bare icons in the dock. The drawer's Letters layout is LettersView (the letters) with the grid or WheelView. Two-tone art is for launcher icons only; icons inside screens stay line icons.
- ACTION_USER_PRESENT is sent by SystemUI, not the system user: a receiver registered RECEIVER_NOT_EXPORTED never gets it. PrismWallpaper registers exported, and HomeActivity.onResume tells it too (homeShown).
- Since 5.6.3 every drawer layout has one Glass.bar for search, chips are Glass.pill (without categories Hidden Apps is an eye in the bar instead, Ev's pick), and a dark fade sits behind them (DrawerView.fade).
- Since 5.6 PrismWallpaper can draw the Cut Glass numerals on the lock screen (LockClock, pref lock_clock, off by default; switch in SettingsView.lockClock, reached from Settings and the Wallpapers sheet). It redraws on ACTION_TIME_TICK, registered only while the locked wallpaper is in sight. CutGlassWidget is the same clock as an Android widget, a picture redrawn by a non-waking exact alarm each minute; res/layout-anydpi and res/xml-anydpi are packed by mkres.py, and axml.py knows only the widget attributes used there.
- Since 5.5 Prism's Home cards all use Glass.card. CutGlass.java draws the clock numerals: a tint and one outside line per digit, nothing inside a digit. The Timer widget (PrismTimer) is Prism's own, one at a time, kept as an end time plus AlarmManager.setAlarmClock; typed timers still go to the Clock app. The Music widget reads media sessions through BadgeService's access, never notification content.
- Since 5.4 Prism has its own live wallpaper (PrismWallpaper, SceneGl; shaders and finished stills in assets/scenes/, copied from the handoff). It plays once on unlock and never loops. Frosted glass on Home (Frost.java) is a small blurred copy of the still, made once and lined up with the screen; never blur live. With any other wallpaper glass uses its plain solid fill. The app never changes the wallpaper by itself.
- Since 5.3.1 Prism's other screens (Settings, sheets, feed, search, dialogs) follow Duskfall 2.0 (standard in the project files, duskfall/), which replaces 1.1: cards, bars and sheets 22dp corners, 20dp between cards and inside them, line icons 2.1 thick. Reading pages keep 14dp (Aurora.R_READ). The 1.1 notes below hold for everything else.
- Since Dec 21 2026 (Prism 5.2) the look is Duskfall 1.1, Ev's standard for all his apps (it replaces Moonglass; the standard is in the project files, duskfall/). One dark palette: backdrop #04091A to #141F38 (55%) to #000103, nothing moving behind screens; raised surfaces (Raised.java): #050810 at 38% over the backdrop or #0A0E18 where nothing is blurred (Home, dock, search), the 145-degree white-7% sheen and the five-layer shadow stack; corners 14dp cards and navigation, 12dp buttons, fields, chips and tiles, 22dp sheet tops; 20dp gutters, 26dp gaps, 54dp buttons, 58dp rows. Text #F4F6FA and #AEB6CC in Jost (300 numbers with tabular figures, 400 titles and body, 500-600 labels), uppercase headings tracked 0.16em. The gradient #BAF8F0, #B4C0FF (55%), #E4C0F4 only for primary actions, key numbers (the clock), active markers and data. Motion: one curve cubic-bezier(.45,.05,.25,1); enter 24dp over 0.9s staggered 65ms (max 325ms); travel 0.48s; press grows to 104.5% over 0.16s; no shimmer, spark, glare, bounce or ripples; reduced motion shows the final state. Sheets anchored at the bottom with a handle; confirmations and destructive choices in a centred dialog with Cancel; both over a 5dp blur. Launcher icons: the Duskfall look (folded gradient artwork on a raised tile). Tokens stay in Aurora.java, motion in Moon.java, the backdrop in AuroraSky.java. The Moonglass notes below are history.
- Since Dec 20 2026 (Prism 5.1) the look is Moonglass, Ev's standard for all his apps (it replaced Skyglass, 5.0): dark only; a night sky with a faint palette glow, stars, orbit rings with two moons and a passing comet behind Prism's own screens; Frosted Satin glass everywhere (22dp corners, 21% white edge, a line inside the top and the inner line 6dp in); one light, the palette gradient (accent 1 to 3, left to right) for the headline, main action, progress and current choice; Bai Jamjuree for all text; motion on cubic-bezier(.45,.05,.25,1) with no overshoot (slides 0.7s, rises 1.1s from 34dp, press dips to 96%); shimmer, spark and glare and no other glows. Three palettes, chosen in Settings › Home Screen › Theme: Selenite (default), Moonstone, Holo; nothing else. Tokens live in Aurora.java, motion and effects in Moon.java, the backdrop in AuroraSky.java.
- Bundled fonts are fine (Ev, Dec 15 2026): Bai Jamjuree (Regular, Medium, SemiBold, Bold) ships under the OFL in assets/fonts. Keep the app footprint small.
- No auto-generated matching wallpapers or time-of-day color shifts (Prism).

## Working style
- Give suggestions as a numbered list so he can reply with numbers.
- He often approves several ideas per round.
- Keep replies short. After a build: version, how it installs, what changed.
- He reports bugs briefly ("it crashed", "not lined up"); diagnose the root cause without a clarifying round.

## Versioning
- Semantic-ish: major for redesigns or big feature sets, minor for features, patch for fixes.
- A release should install over the previous one and keep progress and data.
