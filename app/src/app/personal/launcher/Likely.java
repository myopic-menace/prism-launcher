package app.personal.launcher;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which apps you probably want now (5.9): learned from what you opened at this time of day before, on
 * weekdays or weekends, right after the app you just used, or with headphones on.
 *
 * Kept in a file of its own on the phone, out of backups, and forgotten when the switch in Settings goes
 * off. Private and hidden apps are never written down. The ranking itself needs no phone (tests/LikelyTest).
 */
final class Likely {
    /** About two months of ordinary use; older openings count for little anyway. */
    static final int KEEP = 700;
    /** Two apps opened within this many minutes belong together. */
    private static final int TOGETHER = 6;

    static final class Open {
        final String app;
        /** Minutes since 1970, for how long ago it was. */
        final long at;
        /** Minutes since midnight on the clock then, so a trip to another time zone keeps your day's shape. */
        final int minute;
        final boolean weekend, sound;

        Open(String app, long at, int minute, boolean weekend, boolean sound) {
            this.app = app;
            this.at = at;
            this.minute = minute;
            this.weekend = weekend;
            this.sound = sound;
        }

        static Open now(String app, long millis, boolean sound) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(millis);
            int d = c.get(Calendar.DAY_OF_WEEK);
            return new Open(app, millis / 60000L, c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE),
                    d == Calendar.SATURDAY || d == Calendar.SUNDAY, sound);
        }
    }

    /**
     * The apps in order, likeliest first. {@code now} is this moment, its app being the one used last (or null).
     * {@code counts} is how often each was opened in all, which decides while there is little to go on.
     */
    static List<String> rank(List<Open> log, Open now, Map<String, Integer> counts) {
        final Map<String, Double> score = new HashMap<String, Double>();
        int most = 1;
        for (Integer n : counts.values()) most = Math.max(most, n);
        for (Map.Entry<String, Integer> c : counts.entrySet()) {
            if (c.getValue() > 0) score.put(c.getKey(), 0.8 * c.getValue() / most);
        }
        // the app in use last, if that was a moment ago
        String before = null;
        if (now.app != null && !log.isEmpty()) {
            Open last = log.get(log.size() - 1);
            if (last.app.equals(now.app) && now.at - last.at <= TOGETHER) before = last.app;
        }
        for (int i = 0; i < log.size(); i++) {
            Open o = log.get(i);
            double days = Math.max(0, now.at - o.at) / 1440.0;
            double w = Math.pow(0.5, days / 21);
            int apart = Math.abs(o.minute - now.minute);
            apart = Math.min(apart, 1440 - apart);
            double near = Math.exp(-(apart * apart) / (2.0 * 60 * 60));
            double s = w * near * (o.weekend == now.weekend ? 1 : 0.3) + w * 0.03;
            // headphones just went on: what you play matters more than what time it is
            if (now.sound && o.sound) s += w * 0.4;
            if (before != null && i > 0 && !o.app.equals(before)) {
                Open p = log.get(i - 1);
                if (p.app.equals(before) && o.at - p.at <= TOGETHER) s += w * 1.2;
            }
            Double had = score.get(o.app);
            score.put(o.app, (had == null ? 0 : had) + s);
        }
        List<String> out = new ArrayList<String>(score.keySet());
        Collections.sort(out, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int c = Double.compare(score.get(b), score.get(a));
                return c != 0 ? c : a.compareTo(b);
            }
        });
        return out;
    }

    // ------------------------------------------------------------------ as text

    /** One opening a line. A line that can't be read is passed over. */
    static List<Open> parse(String s) {
        List<Open> out = new ArrayList<Open>();
        for (String l : s.split("\n")) {
            String[] p = l.split("\t");
            if (p.length != 4) continue;
            try {
                int f = Integer.parseInt(p[3]);
                int m = Integer.parseInt(p[2]);
                if (p[0].isEmpty() || m < 0 || m >= 1440) continue;
                out.add(new Open(p[0], Long.parseLong(p[1]), m, (f & 1) != 0, (f & 2) != 0));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    static String text(List<Open> log) {
        StringBuilder b = new StringBuilder();
        for (Open o : log) {
            b.append(o.app).append('\t').append(o.at).append('\t').append(o.minute).append('\t')
                    .append((o.weekend ? 1 : 0) | (o.sound ? 2 : 0)).append('\n');
        }
        return b.toString();
    }

    /** Adds an opening. The same app again within a couple of minutes is one visit, not two. */
    static void add(List<Open> log, Open o) {
        if (!log.isEmpty()) {
            Open last = log.get(log.size() - 1);
            if (last.app.equals(o.app) && o.at - last.at <= 2) return;
        }
        log.add(o);
        while (log.size() > KEEP) log.remove(0);
    }
}
