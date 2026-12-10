package app.personal.launcher;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Quick Note text, kept in preferences (and so in backups). */
final class Notes {
    private Notes() {}

    interface Listener {
        void onNoteChanged(String id);
    }

    static final String MAIN = "main";
    private static final List<Listener> listeners = new CopyOnWriteArrayList<Listener>();
    /** The note most recently added to from search, and when (for the Smart Stack). */
    static String lastTouched;
    static long lastTouchedAt;

    static String idOf(String provider) {
        if (provider == null || !provider.startsWith("note:")) return null;
        return provider.substring(5);
    }

    // Typing changes a note on every keystroke; the text is kept here and written to storage a
    // moment after typing pauses (and when the launcher goes to the background).
    private static final java.util.Map<String, String> unsaved = new java.util.HashMap<String, String>();
    private static final Runnable writer = new Runnable() {
        @Override
        public void run() {
            flush();
        }
    };

    static String get(String id) {
        String t = unsaved.get(id);
        return t != null ? t : LauncherApp.I.prefs.getString("note_" + id, "");
    }

    static void set(String id, String text) {
        if (text.equals(get(id))) return;
        unsaved.put(id, text);
        LauncherApp.I.main.removeCallbacks(writer);
        LauncherApp.I.main.postDelayed(writer, 600);
        for (Listener l : listeners) l.onNoteChanged(id);
    }

    /** Writes pending note text now. */
    static void flush() {
        LauncherApp.I.main.removeCallbacks(writer);
        if (unsaved.isEmpty()) return;
        android.content.SharedPreferences.Editor ed = LauncherApp.I.prefs.edit();
        for (java.util.Map.Entry<String, String> e : unsaved.entrySet()) {
            if (e.getValue().length() == 0) ed.remove("note_" + e.getKey());
            else ed.putString("note_" + e.getKey(), e.getValue());
        }
        ed.apply();
        unsaved.clear();
    }

    /** Adds a line to the end of a note (from a typed "note …" command). */
    static void append(String id, String line) {
        String cur = get(id).replaceAll("\\s+$", "");
        set(id, cur.length() == 0 ? line : cur + "\n" + NoteText.markerForAppend(cur) + line);
        lastTouched = id;
        lastTouchedAt = System.currentTimeMillis();
    }

    static String newId() {
        return Long.toString(System.currentTimeMillis(), 36);
    }

    static void addListener(Listener l) {
        listeners.add(l);
    }

    static void removeListener(Listener l) {
        listeners.remove(l);
    }
}
