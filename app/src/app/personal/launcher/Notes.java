package app.personal.launcher;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Quick Note text and names, kept in preferences (and so in backups). */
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

    /**
     * Adds a line to a note from outside its editor (quick note box, notification, share, search).
     * It goes at the bottom (the default since 3.13.1) or the top (Settings › Quick Note), and
     * continues a bullet or checklist found there.
     */
    static void add(String id, String line) {
        // typed "- milk" or "[ ] call back" becomes a real bullet or task
        String t = NoteText.normalize(line.trim());
        if (t.length() == 0) return;
        // a line that brings its own bullet or checkbox keeps it, instead of getting a second one
        boolean own = NoteText.marked(t, 0, NoteText.lineEnd(t, 0));
        String cur = get(id).replaceAll("\\s+$", "");
        if (cur.trim().length() == 0) set(id, t);
        else if (LauncherApp.I.prefs.noteTop()) set(id, (own ? "" : NoteText.markerForTop(cur)) + t + "\n" + cur);
        else set(id, cur + "\n" + (own ? "" : NoteText.markerForAppend(cur)) + t);
        lastTouched = id;
        lastTouchedAt = System.currentTimeMillis();
        touched(id);
    }

    /** Toast text after adding: "Added to Groceries", or "Added to your note" for an unnamed note. */
    static String addedTo(String id) {
        String n = name(id);
        return n.length() > 0 ? "Added to " + n : "Added to your note";
    }

    // ------------------------------------------------------------------ names (3.13)

    /** A note's optional name (up to 24 characters, set at the top of its editor), or "". */
    static String name(String id) {
        return LauncherApp.I.prefs.getString("notename_" + id, "");
    }

    /** The name, or "Note" when it has none (the widget header). */
    static String label(String id) {
        String n = name(id);
        return n.length() > 0 ? n : "Note";
    }

    static void setName(String id, String name) {
        String t = name == null ? "" : name.trim();
        if (t.equals(name(id))) return;
        if (t.length() == 0) LauncherApp.I.prefs.edit().remove("notename_" + id).apply();
        else LauncherApp.I.prefs.putString("notename_" + id, t);
        for (Listener l : listeners) l.onNoteChanged(id);
    }

    /** The note on Home with this name (case ignored), or null. */
    static String byName(String name) {
        String t = name.trim();
        if (t.length() == 0) return null;
        for (String id : onHome()) {
            if (name(id).equalsIgnoreCase(t)) return id;
        }
        return null;
    }

    /** Clears a removed widget's note and its name. */
    static void forget(String id) {
        set(id, "");
        setName(id, "");
    }

    // ------------------------------------------------------------------ where quick notes go

    /** Quick Note widgets on Home, in layout order. */
    static List<String> onHome() {
        HomeActivity a = HomeActivity.I;
        return a == null || a.surface == null ? new java.util.ArrayList<String>() : a.surface.noteIds();
    }

    /** The note last written in, if it is still on Home; otherwise the first note there. */
    static String target() {
        String last = LauncherApp.I.prefs.getString("qn_target", null);
        HomeActivity a = HomeActivity.I;
        if (a == null || a.surface == null) return last != null ? last : MAIN;
        return last != null && a.surface.hasNote(last) ? last : a.surface.targetNoteId();
    }

    /** Remembers the note just written in as the target for the next quick note. */
    static void touched(String id) {
        if (id.equals(LauncherApp.I.prefs.getString("qn_target", null))) return;
        LauncherApp.I.prefs.putString("qn_target", id);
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
