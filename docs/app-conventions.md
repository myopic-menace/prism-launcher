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
