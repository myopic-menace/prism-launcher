# Prism Launcher notes

Newer than the Prism row and "Prism notes" section in `00-index` when the two disagree (that table is rewritten by other app chats, so Prism's release notes live here from 3.12 on).

- Notes for 3.12 and 3.13. Later releases have their notes in `releases/notes-<version>.md`. Package `app.personal.launcher`, label "Prism Launcher". Not confirmed on the phone (nothing since 3.8 is, though Ev said on 2026-11-17 he is "really loving" the launcher).
- Signing, source and build: see "Prism notes" in `00-index` (key file `prism-signing-key.p12` is with Ev, certificate SHA-256 starts `CD 2C 40 86 2C 0D 1F 5E`; source is not stored in the project).

## 4.6: icons kept between runs
A performance change; nothing looks different. `IconStore` renders every icon itself (the app's art worked into glass) and kept the results only in memory, so after Android closed Prism each icon on Home was drawn again, on the main thread, before Home could show, and the drawer's icons again in the background. Now a finished icon is also written to `cache/icons` (`IconDisk`: one small file per icon, the pixels deflated, the full key inside) and read back on the next run.

- Used only for the exact in-memory key plus what that key leaves to "the process restarted" (`IconStore.diskKey`): Prism's version, the system build, screen density, the system icon shape, and the system or tint colours the style draws with.
- Never stored: private-space apps, icons set in Customize, icons from an icon pack.
- Everything that empties the in-memory cache empties the files the same way: `clear`, `evict`, `evictPackage`. An app update also changes `AppEntry.stamp`, which is in the key.
- A file that is damaged, cut short or made for another key is refused and removed (`tests/IconDiskTest.java`, run by the release build).
- Written a few seconds after drawing and only if still the icon in use, so a colour slider doesn't write every shade. Housekeeping at start keeps at most 900 files or 40 MB, oldest out first.
- Layers for icon depth are still made by a background render.

Unverified on a device: how much sooner Home is complete after a cold start. On a computer a stored 168 px icon reads back in under half a millisecond.

## 3.13: named notes
Ev hadn't realised he could have more than one note widget and asked to label them.
- A note's name is set in a field at the top of its editor (pref `notename_<id>`, up to 24 characters; `Notes.name/label/setName/byName`). Removed with the note (`Notes.forget`).
- The name replaces "NOTE" in the widget's header, labels the chips in the Quick note box, and appears in toasts ("Added to Groceries").
- Search: "note groceries: milk" goes to the note named Groceries; without a matching name it goes to the usual target.

## 3.12: quicker notes
Ev's complaint: getting from another app into typing in the Quick Note widget felt clunky. He picked five ideas:
1. Quick Settings tile "Quick note" (`QuickNoteTile`) opens `QuickNoteActivity`, a translucent glass box over the current app with the keyboard up. Add, a tap outside, back, or leaving all save what was typed; empty just closes. Chips pick the note when Home has more than one.
2. Text shared to "Save to Prism" that has no link goes into the note (`SaveLinkActivity`); "Add to note" appears in the selected-text menu (`AddToNoteActivity`, PROCESS_TEXT).
3. The widget's editor opens on a fresh line with the keyboard coming up with the sheet; an unused fresh line is dropped on close (`NoteText.tidy`).
4. "note …" in search already existed; it now follows the same target and top/bottom rule.
5. Optional notification with a Jot reply box (`NoteBar`, `NoteBarReceiver`, channel `quicknote`, id 7001). Off by default. On/off: Settings switch, the "Note in shade" tile (`NoteBarTile`), its Hide button, or swiping it away. Re-posted when the launcher process starts.

Shared rules: `Notes.add` puts the line at the top (default) or bottom (Settings › Quick Note › New lines go to; pref `qn_top`), continuing a bullet or checklist; `Notes.target` is the note last written in (`qn_target`) if still on Home, else the first note there. Settings › Quick Note also has "Add Quick Settings tiles" (`StatusBarManager.requestAddTileService`). Tile icons are bitmaps `res/drawable-nodpi/qs_note.webp` and `qs_notebar.webp`.

Unverified on a device: the box's blur and keyboard insets, tile prompts on GrapheneOS, notification reply behaviour, the selected-text menu entry.
