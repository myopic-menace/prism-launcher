package app.personal.launcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Which apps search suggests, over made-up weeks. Nothing here needs a phone. Run by app/build.sh. */
public final class LikelyTest {
    private static int run, bad;

    private static void eq(String what, Object got, Object want) {
        run++;
        if (want.equals(got)) return;
        bad++;
        System.out.println("✗ " + what + "\n    got  " + got + "\n    want " + want);
    }

    /** Day 0 is a Monday. */
    private static Likely.Open at(String app, int day, int hour, int min, boolean sound) {
        return new Likely.Open(app, 1440L * (20000 + day) + hour * 60 + min, hour * 60 + min, day % 7 > 4, sound);
    }

    private static List<String> top(List<Likely.Open> log, Likely.Open now, int n) {
        List<String> r = Likely.rank(log, now, new HashMap<String, Integer>());
        return r.subList(0, Math.min(n, r.size()));
    }

    public static void main(String[] args) {
        List<Likely.Open> log = new ArrayList<Likely.Open>();
        for (int d = 0; d < 28; d++) {
            boolean weekend = d % 7 > 4;
            Likely.add(log, at("news", d, 7, 10 + d % 9, false));
            if (!weekend) {
                Likely.add(log, at("work", d, 8, 55, false));
                Likely.add(log, at("chat", d, 12, 5, false));
                Likely.add(log, at("bank", d, 12, 8, false)); // always right after chat
            } else {
                Likely.add(log, at("maps", d, 9, 0, false));
            }
            if (d % 3 == 0) Likely.add(log, at("run", d, 17, 30, true));
            Likely.add(log, at("read", d, 22, 0, false));
        }
        eq("a weekday morning", top(log, at(null, 28, 7, 20, false), 1).toString(), "[news]");
        eq("nine on a weekday", top(log, at(null, 28, 9, 0, false), 1).toString(), "[work]");
        eq("nine on a Saturday", top(log, at(null, 33, 9, 0, false), 1).toString(), "[maps]");
        eq("late", top(log, at(null, 28, 22, 30, false), 1).toString(), "[read]");
        eq("past midnight is still late", top(log, at(null, 28, 0, 20, false), 1).toString(), "[read]");
        eq("headphones on at an odd time", top(log, at(null, 28, 15, 0, true), 1).toString(), "[run]");
        eq("no headphones then", top(log, at(null, 28, 15, 0, false), 1).toString().equals("[run]"), false);
        List<Likely.Open> more = new ArrayList<Likely.Open>(log);
        more.add(at("chat", 28, 19, 0, false));
        eq("after the app it always follows", top(more, at("chat", 28, 19, 1, false), 1).toString(), "[bank]");
        eq("but not an hour later", top(more, at("chat", 28, 20, 30, false), 1).toString().equals("[bank]"), false);

        // a habit that ended gives way to a new one
        List<Likely.Open> moved = new ArrayList<Likely.Open>();
        for (int d = 0; d < 28; d++) Likely.add(moved, at("old", d, 7, 0, false));
        for (int d = 28; d < 56; d++) Likely.add(moved, at("new", d, 7, 0, false));
        eq("a new habit", top(moved, at(null, 56, 7, 0, false), 1).toString(), "[new]");

        // the first day: the most opened apps, and never one that was never opened
        Map<String, Integer> counts = new HashMap<String, Integer>();
        counts.put("a", 40);
        counts.put("b", 90);
        counts.put("c", 0);
        eq("nothing learned yet", Likely.rank(new ArrayList<Likely.Open>(), at(null, 0, 8, 0, false), counts).toString(), "[b, a]");
        eq("no use at all", Likely.rank(new ArrayList<Likely.Open>(), at(null, 0, 8, 0, false), new HashMap<String, Integer>()).toString(), "[]");

        // what is kept
        eq("read back", Likely.text(Likely.parse(Likely.text(log))), Likely.text(log));
        eq("damaged lines", Likely.parse("x\n\t1\t2\t3\na\tb\tc\td\nok\t5\t6\t3\nlate\t5\t1440\t0\n").size(), 1);
        List<Likely.Open> l = new ArrayList<Likely.Open>();
        Likely.add(l, at("a", 0, 8, 0, false));
        Likely.add(l, at("a", 0, 8, 1, false));
        eq("back and forth is one visit", l.size(), 1);
        for (int i = 0; i < 2000; i++) Likely.add(l, at("a" + i % 5, i / 20, 8, i % 60, false));
        eq("never grows past its size", l.size(), Likely.KEEP);
        // a clock set back must not make an old opening count more than a fresh one
        List<Likely.Open> odd = new ArrayList<Likely.Open>();
        odd.add(at("future", 400, 8, 0, false));
        for (int d = 0; d < 3; d++) odd.add(at("real", d, 8, 0, false));
        eq("a wrong clock", top(odd, at(null, 3, 8, 0, false), 1).toString(), "[real]");

        if (bad > 0) {
            System.out.println(bad + " of " + run + " checks failed");
            System.exit(1);
        }
        System.out.println("▸ Likely: " + run + " checks passed");
    }
}
