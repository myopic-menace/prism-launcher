package app.personal.launcher;

import android.content.Intent;
import android.media.AudioManager;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.view.KeyEvent;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Prism's own places and everyday phone actions, by name: "notes", "saved articles", "edit home", "next song", "new contact", "help". */
final class Things {
    private Things() {}

    /** What is typed, and which thing it means. */
    private static final Object[][] NAMES = {
        {"help|commands|command list|what can (?:you|i) (?:do|type|say)|what can i ask|examples", "help"},
        {"(?:open |show |my |quick |the |edit )*(?:notes?|notepad)", "note"},
        {"(?:open |my |the |rss |news )*feeds?|news|articles|headlines", "feed"},
        {"(?:open |my )*(?:saved|bookmarked) (?:articles?|stories|links)|read later|bookmarks", "saved"},
        {"(?:refresh|update|check) (?:my |the )*(?:feeds?|news|articles)", "refresh"},
        {"(?:add|new)(?: a)? widgets?|widgets?", "widget"},
        {"(?:change|set|new)(?: my| the)? wallpaper", "wallpaper"},
        {"(?:edit|arrange|move|rearrange|customi[sz]e)(?: my| the)? (?:home(?: ?screen)?|icons|apps)", "edit"},
        {"hide(?: an?| my)? apps?|unhide(?: an?| my)? apps?|show hidden apps", "hidden"},
        {"prism|(?:prism|launcher) settings", "settings"},
        {"back ?up(?: prism| home| settings)?", "backup"},
        {"lock(?: my| the)? private space", "lock"},
        {"(?:pause|stop)(?: the| my)? (?:music|song|playback|player|podcast)|pause", "pause"},
        {"(?:play|resume|start)(?: the| my| some)? (?:music|song|playback|podcast)|unpause", "play"},
        {"(?:next|skip)(?: the| this)?(?: song| track)?", "next"},
        {"(?:previous|last|prev)(?: song| track)", "previous"},
        {"(?:new|add|create)(?: a)? contact", "contact"},
        {"(?:new|add|create)(?: an?)?(?: calendar)? (?:event|appointment)", "event"},
        {"(?:new|write|compose)(?: an?)? e-?mail", "email"},
        {"take(?: a)? (?:photo|picture|pic)|new photo", "photo"},
        {"(?:take(?: a)? )?selfie", "selfie"},
        {"(?:record|take)(?: a)? video", "video"},
    };
    private static final Pattern[] FROM = new Pattern[NAMES.length];

    static {
        for (int i = 0; i < NAMES.length; i++) FROM[i] = Pattern.compile("^(?:" + NAMES[i][0] + ")\\??$");
    }

    /** Which thing was typed, or null. */
    static String named(String q) {
        q = q.trim().toLowerCase(Locale.ROOT).replaceFirst("^(?:please|open up) ", "");
        for (int i = 0; i < FROM.length; i++) if (FROM[i].matcher(q).matches()) return (String) NAMES[i][1];
        return null;
    }

    private static final Pattern WIDGET = Pattern.compile("^(?:(?:add|new|put|get) )?(?:an? |the |my )?(.{2,30}?) widgets?(?: (?:to|on)(?: my| the)? home(?: ?screen)?)?$|^widgets? (?:for|from|of) (?:the |my )?(.{2,30})$");

    /** "weather widget": straight to that app's widgets, or to all of them when it has none. */
    private static Commands.Command widgetOf(String q, final HomeActivity act) {
        Matcher m = WIDGET.matcher(q.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) return null;
        String name = m.group(1) != null ? m.group(1) : m.group(2);
        AppEntry of = null;
        boolean own = false;
        for (String[] k : PrismCards.KINDS) if (SettingsIndex.startsWord(k[1].toLowerCase(Locale.ROOT), name)) own = true;
        for (AppEntry e : AppSearch.find(LauncherApp.I.apps.all(), name).apps) {
            if (!WidgetPicker.has(act, e)) continue;
            of = e;
            break;
        }
        if (of == null && !own) return null;
        final AppEntry app = of;
        return row(Glyphs.WIDGETS, app == null ? "Add a widget" : app.label + " widgets", app == null ? "Prism" : "Add one to Home", new Runnable() {
            @Override
            public void run() {
                act.pushPane(new WidgetPicker(act, null, app == null ? null : app.pkg));
            }
        });
    }

    static Commands.Command parse(String q, final HomeActivity act) {
        final String t = named(q);
        if (t == null && q.toLowerCase(Locale.ROOT).contains("widget")) return widgetOf(q, act);
        if (t == null) return null;
        if (t.equals("help")) return row(Glyphs.LIST, "What you can type", "Examples of everything search understands", new Runnable() {
            @Override
            public void run() {
                act.pushPane(new CommandsPane(act));
            }
        });
        if (t.equals("note")) {
            // an app of that name, or a note app, still comes first when one is there
            return row(Glyphs.NOTE, "Quick Note", "Open your note", new Runnable() {
                @Override
                public void run() {
                    act.startSafely(new Intent(act, QuickNoteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            });
        }
        if (t.equals("feed") || t.equals("saved") || t.equals("refresh")) {
            return row(Glyphs.RSS, t.equals("feed") ? "Your feed" : t.equals("saved") ? "Saved articles" : "Check for new articles", "Prism", new Runnable() {
                @Override
                public void run() {
                    if (t.equals("saved")) act.surface.feedPage.show(2);
                    act.surface.showFeed();
                    if (t.equals("refresh")) act.surface.feedPage.refresh();
                }
            });
        }
        if (t.equals("widget")) return row(Glyphs.WIDGETS, "Add a widget", "Prism", new Runnable() {
            @Override
            public void run() {
                act.pushPane(new WidgetPicker(act));
            }
        });
        if (t.equals("edit")) return row(Glyphs.GRID, "Arrange Home", "Move, group and remove icons", new Runnable() {
            @Override
            public void run() {
                act.surface.closeDrawer();
                act.surface.enterEdit(null);
            }
        });
        if (t.equals("hidden")) return row(Glyphs.EYEOFF, "Hidden Apps", "To hide one, hold it, press More, then Hide App", new Runnable() {
            @Override
            public void run() {
                act.pushPane(new HiddenAppsPane(act));
            }
        });
        if (t.equals("settings")) return row(Glyphs.SLIDERS, "Prism’s settings", null, new Runnable() {
            @Override
            public void run() {
                act.openSettings();
            }
        });
        if (t.equals("wallpaper") || t.equals("backup")) return row(Glyphs.SLIDERS, t.equals("backup") ? "Back up Prism" : "Wallpaper", "Prism’s settings", new Runnable() {
            @Override
            public void run() {
                act.openSettingsAt(t.equals("backup") ? "Back up…" : "Wallpaper");
            }
        });
        if (t.equals("lock")) {
            if (!LauncherApp.I.apps.showPrivateSpace() || LauncherApp.I.apps.privateLocked()) return null;
            return row(Glyphs.LOCK, "Lock the private space", null, new Runnable() {
                @Override
                public void run() {
                    act.toast(LauncherApp.I.apps.setPrivateLocked(true) ? "Private space locked" : "Android didn’t let Prism lock it", null, null, null);
                }
            });
        }
        if (t.equals("pause") || t.equals("play") || t.equals("next") || t.equals("previous")) {
            final int key = t.equals("pause") ? KeyEvent.KEYCODE_MEDIA_PAUSE : t.equals("play") ? KeyEvent.KEYCODE_MEDIA_PLAY
                    : t.equals("next") ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            return row(Glyphs.MUSIC, t.equals("pause") ? "Pause the music" : t.equals("play") ? "Play music" : t.equals("next") ? "Next song" : "Previous song", "Whatever played last", new Runnable() {
                @Override
                public void run() {
                    AudioManager am = act.getSystemService(AudioManager.class);
                    if (am == null) return;
                    am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
                    am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
                }
            });
        }
        final Intent i;
        String title;
        if (t.equals("contact")) {
            title = "New contact";
            i = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI);
        } else if (t.equals("email")) {
            title = "New email";
            i = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:"));
        } else if (t.equals("event")) {
            title = "New event";
            i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
        } else {
            title = t.equals("video") ? "Record a video" : t.equals("selfie") ? "Take a selfie" : "Take a photo";
            i = new Intent(t.equals("video") ? MediaStore.INTENT_ACTION_VIDEO_CAMERA : MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
            if (t.equals("selfie")) i.putExtra("android.intent.extras.CAMERA_FACING", 1).putExtra("android.intent.extra.USE_FRONT_CAMERA", true);
        }
        return row(t.equals("contact") ? Glyphs.PERSON : t.equals("email") ? Glyphs.MESSAGE : t.equals("event") ? Glyphs.PLUS : Glyphs.OPEN, title, null, new Runnable() {
            @Override
            public void run() {
                Commands.start(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        });
    }

    private static Commands.Command row(int glyph, String title, String sub, Runnable run) {
        return new Commands.Command(glyph, title, sub, run);
    }
}
