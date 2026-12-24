package app.personal.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where you stopped in each article you left before its end, so it opens there again. An unfinished one also stays
 * in the Unread list for a few days, or until you finish it or mark everything as read.
 */
final class ReadPlaces {
    private ReadPlaces() {}

    static final class Place {
        /** The block at the top of the screen, how far through it (0 to 1), and how many blocks there were. */
        int block, blocks;
        float into;
        /** How much of the article was read (0 to 1), and when. */
        float part;
        long at;
        /** Still shown in Unread. */
        boolean listed = true;
    }

    private static final String KEY = "reader_places";
    private static final int MOST = 80;
    private static final long LISTED_FOR = 4L * 24 * 3600 * 1000;
    /** Less than this and it was only opened; more than that and it was read. */
    static final float BEGUN = 0.04f, DONE = 0.93f;
    private static LinkedHashMap<Long, Place> places;

    private static Map<Long, Place> all() {
        if (places != null) return places;
        places = new LinkedHashMap<Long, Place>();
        try {
            JSONArray a = new JSONArray(LauncherApp.I.prefs.getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Place p = new Place();
                p.block = o.getInt("b");
                p.blocks = o.getInt("n");
                p.into = (float) o.getDouble("i");
                p.part = (float) o.getDouble("p");
                p.at = o.getLong("t");
                p.listed = o.optBoolean("l", true);
                places.put(o.getLong("id"), p);
            }
        } catch (JSONException e) {
            places.clear();
        }
        return places;
    }

    private static void save() {
        JSONArray a = new JSONArray();
        try {
            for (Map.Entry<Long, Place> en : places.entrySet()) {
                Place p = en.getValue();
                a.put(new JSONObject().put("id", en.getKey()).put("b", p.block).put("n", p.blocks).put("i", p.into)
                        .put("p", p.part).put("t", p.at).put("l", p.listed));
            }
        } catch (JSONException e) {
            return;
        }
        LauncherApp.I.prefs.putString(KEY, a.toString());
    }

    static synchronized Place of(long id) {
        return all().get(id);
    }

    static synchronized void put(long id, Place p) {
        all().remove(id); // the newest goes last
        places.put(id, p);
        while (places.size() > MOST) places.remove(places.keySet().iterator().next());
        save();
    }

    static synchronized void forget(long id) {
        if (all().remove(id) != null) save();
    }

    /** Takes these out of Unread (all of them for null); each still opens where it was left. */
    static synchronized void unlist(Long id) {
        boolean any = false;
        for (Map.Entry<Long, Place> en : all().entrySet()) {
            if (!en.getValue().listed || (id != null && !id.equals(en.getKey()))) continue;
            en.getValue().listed = false;
            any = true;
        }
        if (any) save();
    }

    static synchronized boolean listed(long id) {
        Place p = all().get(id);
        return p != null && p.listed && System.currentTimeMillis() - p.at < LISTED_FOR;
    }

    /** The unfinished articles that belong in Unread, as "3,17,20", or "". */
    static synchronized String listedIds() {
        StringBuilder b = new StringBuilder();
        for (Long id : all().keySet()) if (listed(id)) b.append(b.length() > 0 ? "," : "").append(id.longValue());
        return b.toString();
    }

    /** Read again from the settings (after a test or a restore changed them). */
    static synchronized void reset() {
        places = null;
    }
}
