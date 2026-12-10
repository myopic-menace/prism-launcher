package app.personal.launcher;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/* loaded from: classes.dex */
final class Notes {
    static final String MAIN = "main";
    static String lastTouched;
    static long lastTouchedAt;
    private static final List<Listener> listeners = new CopyOnWriteArrayList();
    private static final Map<String, String> unsaved = new HashMap();
    private static final Runnable writer = new Runnable() { // from class: app.personal.launcher.Notes.1
        @Override // java.lang.Runnable
        public void run() {
            Notes.flush();
        }
    };

    interface Listener {
        void onNoteChanged(String str);
    }

    private Notes() {
    }

    static void add(String str, String str2) {
        String trim = str2.trim();
        if (trim.length() == 0) {
            return;
        }
        String replaceAll = get(str).replaceAll("\\s+$", "");
        if (replaceAll.trim().length() == 0) {
            set(str, trim);
        } else if (LauncherApp.I.prefs.noteTop()) {
            set(str, NoteText.markerForTop(replaceAll) + trim + "\n" + replaceAll);
        } else {
            set(str, replaceAll + "\n" + NoteText.markerForAppend(replaceAll) + trim);
        }
        lastTouched = str;
        lastTouchedAt = System.currentTimeMillis();
        touched(str);
    }

    static void addListener(Listener listener) {
        listeners.add(listener);
    }

    static String addedTo(String str) {
        String name = name(str);
        return name.length() > 0 ? "Added to " + name : "Added to your note";
    }

    static String byName(String str) {
        String trim = str.trim();
        if (trim.length() == 0) {
            return null;
        }
        for (String str2 : onHome()) {
            if (name(str2).equalsIgnoreCase(trim)) {
                return str2;
            }
        }
        return null;
    }

    static void flush() {
        LauncherApp.I.main.removeCallbacks(writer);
        if (unsaved.isEmpty()) {
            return;
        }
        SharedPreferences.Editor edit = LauncherApp.I.prefs.edit();
        for (Map.Entry<String, String> entry : unsaved.entrySet()) {
            if (entry.getValue().length() == 0) {
                edit.remove("note_" + entry.getKey());
            } else {
                edit.putString("note_" + entry.getKey(), entry.getValue());
            }
        }
        edit.apply();
        unsaved.clear();
    }

    static void forget(String str) {
        set(str, "");
        setName(str, "");
    }

    static String get(String str) {
        String str2 = unsaved.get(str);
        return str2 != null ? str2 : LauncherApp.I.prefs.getString("note_" + str, "");
    }

    static String idOf(String str) {
        if (str == null || !str.startsWith("note:")) {
            return null;
        }
        return str.substring(5);
    }

    static String label(String str) {
        String name = name(str);
        return name.length() > 0 ? name : "Note";
    }

    static String name(String str) {
        return LauncherApp.I.prefs.getString("notename_" + str, "");
    }

    static String newId() {
        return Long.toString(System.currentTimeMillis(), 36);
    }

    static List<String> onHome() {
        HomeActivity homeActivity = HomeActivity.I;
        return (homeActivity == null || homeActivity.surface == null) ? new ArrayList() : homeActivity.surface.noteIds();
    }

    static void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    static void set(String str, String str2) {
        if (str2.equals(get(str))) {
            return;
        }
        unsaved.put(str, str2);
        LauncherApp.I.main.removeCallbacks(writer);
        LauncherApp.I.main.postDelayed(writer, 600L);
        Iterator<Listener> it = listeners.iterator();
        while (it.hasNext()) {
            it.next().onNoteChanged(str);
        }
    }

    static void setName(String str, String str2) {
        String trim = str2 == null ? "" : str2.trim();
        if (trim.equals(name(str))) {
            return;
        }
        if (trim.length() == 0) {
            LauncherApp.I.prefs.edit().remove("notename_" + str).apply();
        } else {
            LauncherApp.I.prefs.putString("notename_" + str, trim);
        }
        Iterator<Listener> it = listeners.iterator();
        while (it.hasNext()) {
            it.next().onNoteChanged(str);
        }
    }

    static String target() {
        String string = LauncherApp.I.prefs.getString("qn_target", null);
        HomeActivity homeActivity = HomeActivity.I;
        return (homeActivity == null || homeActivity.surface == null) ? string == null ? MAIN : string : (string == null || !homeActivity.surface.hasNote(string)) ? homeActivity.surface.targetNoteId() : string;
    }

    static void touched(String str) {
        if (str.equals(LauncherApp.I.prefs.getString("qn_target", null))) {
            return;
        }
        LauncherApp.I.prefs.putString("qn_target", str);
    }
}
