package app.personal.launcher;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the day and time out of "call mom tomorrow at 6pm", "at 9 friday to pay rent" or "7 tomorrow".
 * The Clock app rings at the next such time and takes no day, so {@link #rings} says whether that is the one meant.
 */
final class Moments {
    private Moments() {}

    private static final String DAY = "(today|this morning|this afternoon|this evening|tonight|(?:tomorrow|tmrw)(?: morning| afternoon| evening| night)?"
            + "|mon(?:day)?|tue(?:s|sday)?|wed(?:nesday)?|thu(?:rs|rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?"
            + "|[a-z]{3,9}\\.? \\d{1,2}(?:st|nd|rd|th)?(?:,? \\d{4})?|the \\d{1,2}(?:st|nd|rd|th)|\\d{1,2}/\\d{1,2}(?:/(?:\\d{4}|\\d{2}))?)";
    private static final String TIME = "(noon|midday|midnight|\\d{1,2}(?:[:.]\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?|a|p)?(?: o'clock)?(?: in the (?:morning|afternoon|evening)| at night)?)";

    private static Pattern p(String s) {
        return Pattern.compile("^" + s + "$", Pattern.CASE_INSENSITIVE);
    }

    // the time first: "tomorrow at 9 to call mom", "at 9 tomorrow to call mom", "at 9 to call mom"
    private static final Pattern DAY_TIME_WHAT = p("(?:on )?" + DAY + ",? (?:at |by |around )?" + TIME + " to (.+)");
    private static final Pattern TIME_DAY_WHAT = p("(?:at |by |around )?" + TIME + " (?:on )?" + DAY + " to (.+)");
    private static final Pattern TIME_WHAT = p("(?:at |by |around )" + TIME + " to (.+)");
    // what to do first; it is greedy, so "stop by the store at 5" splits at the last " at"
    private static final Pattern WHAT_DAY_TIME = p("(?:to )?(.+?) (?:on |by )?" + DAY + ",? (?:at |by |around )?" + TIME);
    private static final Pattern WHAT_TIME_DAY = p("(?:to )?(.+) (?:at|by|around) " + TIME + " (?:on )?" + DAY);
    private static final Pattern WHAT_TIME = p("(?:to )?(.+) (?:at|by|around) " + TIME);
    private static final Pattern DAY_TIME = p("(?:on |for )?" + DAY + ",? (?:at |for )?" + TIME);
    private static final Pattern TIME_DAY = p("(?:at |for )?" + TIME + " (?:on |for )?" + DAY);
    private static final Pattern TOMORROW = Pattern.compile("\\b(?:tomorrow|tmrw)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern NEXT_WEEK = Pattern.compile(".*\\bnext (?:mon|tue|wed|thu|fri|sat|sun)[a-z]*\\b.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLOCK = Pattern.compile("^(\\d{1,2})(?:[:.](\\d{2}))?\\s*(?:(a|p)\\.?m?\\.?)?$");

    /** What to do, and when: {@code at} is null when no day was typed, and then only the time counts. */
    static final class Reminder {
        String what, time;
        Calendar at;
    }

    /** The text after "remind me", or null when it holds no time that is still to come. */
    static Reminder reminder(String s, Calendar now) {
        s = s.trim();
        if (NEXT_WEEK.matcher(s).matches()) return null; // this week's or the one after: not for us to guess
        Reminder r = made(DAY_TIME_WHAT.matcher(s), 3, 1, 2, now);
        if (r == null) r = made(TIME_DAY_WHAT.matcher(s), 3, 2, 1, now);
        if (r == null) r = made(TIME_WHAT.matcher(s), 2, 0, 1, now);
        if (r == null) r = made(WHAT_DAY_TIME.matcher(s), 1, 2, 3, now);
        if (r == null) r = made(WHAT_TIME_DAY.matcher(s), 1, 3, 2, now);
        if (r == null) r = made(WHAT_TIME.matcher(s), 1, 0, 2, now);
        return r == null || (r.at != null && !r.at.after(now)) ? null : r;
    }

    // a day and no time: "tomorrow to call the dentist", "pay rent on the 1st"
    private static final Pattern DAY_WHAT = p("(?:on )?" + DAY + ",? (?:to )?(.+)");
    private static final Pattern WHAT_DAY = p("(?:to )?(.+?) (?:on |by )?" + DAY);

    /** What to do and the day, when no time was typed: nine in the morning, or eight for "tonight". Null when there is no day, or it's gone by. */
    static Reminder dayOnly(String s, Calendar now) {
        s = s.trim();
        Matcher m = DAY_WHAT.matcher(s);
        int what = 2, day = 1;
        if (!m.find()) {
            m = WHAT_DAY.matcher(s);
            what = 1;
            day = 2;
            if (!m.find()) return null;
        }
        Reminder r = new Reminder();
        r.what = m.group(what).trim();
        String d = m.group(day).toLowerCase(Locale.ROOT);
        for (String t : d.endsWith("night") || d.endsWith("evening") ? new String[]{d.endsWith("night") ? "8pm" : "6pm", "9:30pm"}
                : d.endsWith("noon") ? new String[]{"2pm", "4pm"} : new String[]{"9am", "12pm", "3pm", "6pm", "9pm"}) {
            r.at = at(d, t, false, now);
            if (r.at == null) return null;
            if (r.at.after(now)) return r;
        }
        return null;
    }

    private static final Pattern NEXT = Pattern.compile("\\bnext (?=" + Phrases.WEEKDAY + "\\b)", Pattern.CASE_INSENSITIVE);

    /** Without "next" in front of a weekday, or null when it isn't there. */
    static String withoutNext(String s) {
        Matcher m = NEXT.matcher(s);
        return m.find() ? m.replaceFirst("") : null;
    }

    /** "next tuesday" for a day that comes this same week usually means the one after. Both are offered, the likelier first. */
    static Calendar[] nextOf(Calendar coming, Calendar now) {
        Calendar after = (Calendar) coming.clone();
        after.add(Calendar.DAY_OF_MONTH, 7);
        Calendar sunday = (Calendar) now.clone();
        set(sunday, 0, 0);
        sunday.add(Calendar.DAY_OF_MONTH, 8 - now.get(Calendar.DAY_OF_WEEK));
        return coming.before(sunday) ? new Calendar[]{after, coming} : new Calendar[]{coming, after};
    }

    private static Reminder made(Matcher m, int what, int day, int time, Calendar now) {
        if (!m.find()) return null;
        Reminder r = new Reminder();
        r.what = m.group(what).trim();
        r.time = m.group(time).trim();
        // "call mom tomorrow about dinner at 6"
        String d = day > 0 ? m.group(day) : TOMORROW.matcher(r.what).find() ? "tomorrow" : null;
        if (d == null) return clock(r.time, "") == null ? null : r;
        r.at = at(d, r.time, false, now);
        return r.at == null ? null : r;
    }

    /** "7 tomorrow", "tomorrow at 7:30", "7am friday" for an alarm: that moment, or null when no day is in it. */
    static Calendar alarm(String s, Calendar now) {
        s = s.trim();
        if (NEXT_WEEK.matcher(s).matches()) return null;
        Matcher m = DAY_TIME.matcher(s);
        if (m.find()) return at(m.group(1), m.group(2), true, now);
        m = TIME_DAY.matcher(s);
        return m.find() ? at(m.group(2), m.group(1), true, now) : null;
    }

    /**
     * @param early without am or pm, whether 7 means the morning (an alarm), or 1 to 7 the afternoon (a plan)
     */
    static Calendar at(String day, String time, boolean early, Calendar now) {
        String d = day.trim().toLowerCase(Locale.ROOT), half = "";
        if (d.endsWith(" morning")) half = "a";
        else if (d.endsWith("noon") || d.endsWith("evening") || d.endsWith("night")) half = "p";
        boolean today = d.startsWith("to") && !d.startsWith("tom") || d.startsWith("this ");
        boolean tomorrow = d.startsWith("tom") || d.startsWith("tmrw");
        int[] hm = clock(time, half);
        if (hm == null) return null;
        boolean open = hm[2] == 0; // no am or pm to go by
        int h = hm[0];
        if (open && !early && h >= 1 && h <= 7) h += 12;
        Calendar c;
        if (today || tomorrow) {
            c = (Calendar) now.clone();
            if (tomorrow) c.add(Calendar.DAY_OF_MONTH, 1);
        } else {
            c = Commands.parseDay(d);
            if (c == null) return null;
        }
        set(c, h, hm[1]);
        // "today at 9", typed at ten, is tonight's
        if (open && (today || !early) && h < 12 && !c.after(now) && sameDay(c, now)) set(c, h + 12, hm[1]);
        // a weekday whose time has gone by today means next week's
        if (!today && !tomorrow && Character.isLetter(d.charAt(0)) && !d.matches(".*\\d.*") && !c.after(now)) c.add(Calendar.DAY_OF_MONTH, 7);
        return c;
    }

    private static void set(Calendar c, int h, int min) {
        c.set(Calendar.HOUR_OF_DAY, h);
        c.set(Calendar.MINUTE, min);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
    }

    static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    /** "noon" and "7 in the morning" the way {@link Commands#time} reads them. */
    static String plain(String t) {
        t = t.trim().toLowerCase(Locale.ROOT).replace("o'clock", "").replaceAll("\\s+", " ").trim();
        if (t.equals("noon") || t.equals("midday")) return "12 pm";
        if (t.equals("midnight")) return "12 am";
        boolean night = t.endsWith(" at night");
        String half = t.endsWith(" in the morning") ? "am" : t.endsWith(" in the afternoon") || t.endsWith(" in the evening") || night ? "pm" : null;
        if (half == null) return t;
        t = t.replaceAll(" (?:in the [a-z]+|at night)$", "").trim();
        if (night && t.startsWith("12")) half = "am"; // midnight
        return t.matches("[\\d:.]+") ? t + " " + half : t;
    }

    /** {hour, minute, 1 when am, pm or the 24-hour clock settles which}, or null. */
    private static int[] clock(String t, String half) {
        Matcher m = CLOCK.matcher(plain(t));
        if (!m.find()) return null;
        int h = Integer.parseInt(m.group(1)), min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        if (h > 23 || min > 59) return null;
        String ap = m.group(3) != null ? m.group(3) : h >= 1 && h < 12 ? half : "";
        if (ap.length() > 0) {
            if (h < 1 || h > 12) return null;
            return new int[]{h % 12 + (ap.equals("p") ? 12 : 0), min, 1};
        }
        return new int[]{h, min, h == 0 || h >= 12 ? 1 : 0};
    }

    /** When a time with no day comes round next: 1 to 6 with no am or pm is the afternoon, as long as it isn't the small hours now. */
    static Calendar next(String time, Calendar now) {
        int[] hm = clock(time, "");
        if (hm == null) return null;
        Calendar c = (Calendar) now.clone();
        set(c, hm[0], hm[1]);
        if (hm[2] == 0 && hm[0] >= 1 && hm[0] <= 6 && now.get(Calendar.HOUR_OF_DAY) >= 5) set(c, hm[0] + 12, hm[1]);
        else if (hm[2] == 0 && !c.after(now)) set(c, hm[0] + 12, hm[1]);
        if (!c.after(now)) c.add(Calendar.DAY_OF_MONTH, 1);
        // tomorrow, with nothing to say which half: the morning
        if (hm[2] == 0 && hm[0] > 6 && !sameDay(c, now)) set(c, hm[0], hm[1]);
        return c;
    }

    /** Whether an alarm for that hour and minute, set now, first rings at {@code at}. */
    static boolean rings(Calendar at, Calendar now) {
        Calendar next = (Calendar) now.clone();
        set(next, at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE));
        if (!next.after(now)) next.add(Calendar.DAY_OF_MONTH, 1);
        return sameDay(next, at);
    }
}
