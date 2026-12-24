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
            + "|[a-z]{3,9}\\.? \\d{1,2}(?:st|nd|rd|th)?(?:,? \\d{4})?|\\d{1,2}/\\d{1,2}(?:/(?:\\d{4}|\\d{2}))?)";
    private static final String TIME = "(noon|\\d{1,2}(?:[:.]\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?|a|p)?(?: o'clock)?(?: in the (?:morning|afternoon|evening)| at night)?)";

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
        if (t.equals("noon")) return "12 pm";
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

    /** Whether an alarm for that hour and minute, set now, first rings at {@code at}. */
    static boolean rings(Calendar at, Calendar now) {
        Calendar next = (Calendar) now.clone();
        set(next, at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE));
        if (!next.after(now)) next.add(Calendar.DAY_OF_MONTH, 1);
        return sameDay(next, at);
    }
}
