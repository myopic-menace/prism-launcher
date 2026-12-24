package app.personal.launcher;

import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Things you can type in search and run with Enter: timers, alarms, calls, texts, notes,
 * directions and the flashlight.
 */
final class Commands {
    // dates typed in search ("dec 25", "25 december", "12/25/2026"), compiled once
    private static final Pattern DAY_DATE = Pattern.compile("^([a-z]+)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?$|^(\\d{1,2})(?:st|nd|rd|th)?\\s+([a-z]+)$|^(\\d{1,2})/(\\d{1,2})$");
    // the year at the end of one ("dec 25, 2027", "christmas 2027", "12/25/27"), or the whole date as 2027-12-25
    private static final Pattern YEAR_LAST = Pattern.compile("^(.*[a-z0-9.])(?:\\s*,\\s*|\\s+|/)(\\d{4})$|^(\\d{1,2}/\\d{1,2})/(\\d{2})$");
    private static final Pattern YEAR_FIRST = Pattern.compile("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$");

    private Commands() {}

    static final class Command {
        final int glyph;
        final String title, sub;
        final Runnable run;
        /** A guess at what was meant: shown, but Enter does something surer first. */
        boolean guess;

        Command guess(boolean g) {
            guess = g;
            return this;
        }

        Command(int glyph, String title, String sub, Runnable run) {
            this.glyph = glyph;
            this.title = title;
            this.sub = sub;
            this.run = run;
        }
    }

    /** A call or text to someone by name: needs a contacts lookup before it can be shown. */
    static final class PersonQuery {
        boolean text, email; // neither = call
        String name;
        /** "mobile", "home" or "work" when one was asked for. */
        String kind = "";
    }

    private static final Pattern TIMER_A = Pattern.compile("^(?:set (?:a )?|start (?:a )?)?timer(?: for)? (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE_TIMER = Pattern.compile("^(?:set (?:a )?|start (?:a )?)?timers?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIMER_B = Pattern.compile("^(?:(?:set|start) )?(.+?) timer$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PART = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)?(?![a-z])");
    private static final Pattern ALARM = Pattern.compile("^(?:set (?:an )?)?alarm(?: for| at)? (.+)$|^wake me(?: up)?(?: at)? (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})(?:[:.](\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?|a|p)?$");
    private static final Pattern CALL = Pattern.compile("^(?:call|phone|dial) (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TEXT = Pattern.compile("^(?:text|message|sms) (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOTE = Pattern.compile("^(?:note|add note|jot|remember)[:\\s]\\s*(.+)$", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern DIRECTIONS = Pattern.compile("^(?:directions to|navigate to|take me to|route to|map of|map) (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LIGHT = Pattern.compile("^(?:turn (?:the )?)?(?:flashlight|torch)(?: (on|off))?$|^turn (on|off) (?:the )?(?:flashlight|torch)$", Pattern.CASE_INSENSITIVE);
    /** A phone number typed on its own: "555-123-4567", "(555) 123 4567", "+1 555 123 4567", "555-1234", "5551234567", "911". */
    private static final Pattern PHONE = Pattern.compile("^(?:911|988|1?[2-9]\\d{9}|\\d{3}[.-]\\d{4})$|^\\+?(?:\\d{1,3}[ .-]?)?\\(?\\d{3}\\)?[ .-]?\\d{3}[ .-]\\d{4}$");
    private static final Pattern NUMBER = Pattern.compile("^[+(\\d][\\d\\s().-]{2,}$");
    /** A phone number with a message after it: "555 123 4567 on my way". */
    private static final Pattern NUMBER_FIRST = Pattern.compile("^(?:\\+?(?:\\d{1,3}[ .-]?)?\\(?\\d{3}\\)?[ .-]?\\d{3}[ .-]?\\d{4}|\\d{3}[ .-]\\d{4}|\\+\\d[\\d ().-]{6,}\\d)(?=\\s|$)");

    /** The phone number some text starts with, or null. */
    static String leadingNumber(String s) {
        Matcher m = NUMBER_FIRST.matcher(s);
        if (m.find()) return m.group();
        String first = s.split("\\s+")[0];
        return NUMBER.matcher(first).matches() ? first : null;
    }

    private static final Pattern HALF_HOUR = Pattern.compile("^(?:an? )?half(?: an?)?[ -]hour$");
    private static final Pattern AND_A_HALF = Pattern.compile("^(an?|one|\\d+)(?: (hour|minute))? and a half(?: (hour|minute)s?)?$");
    private static final Pattern ONE = Pattern.compile("^(?:(?:an?|one) )?(hour|minute)\\b");

    private static final Pattern COLONS = Pattern.compile("^(\\d{1,3}):([0-5]\\d)(?::([0-5]\\d))?$");

    /** Seconds in "10 min", "1h 30m", "90s", "5" (minutes), "an hour", "half an hour", or -1. */
    static int duration(String s) {
        s = s.trim();
        if (HALF_HOUR.matcher(s).matches()) return 30 * 60;
        Matcher w = AND_A_HALF.matcher(s);
        if (w.find() && (w.group(2) == null) != (w.group(3) == null)) {
            s = (Character.isDigit(s.charAt(0)) ? w.group(1) : "1") + ".5 " + (w.group(2) != null ? w.group(2) : w.group(3));
        }
        s = ONE.matcher(s).replaceFirst("1 $1");
        s = s.replaceFirst("^an? (?=\\d)", ""); // "set a 10 minute timer"
        s = s.replace(" and ", " ");
        if (s.length() == 0) return -1;
        Matcher c = COLONS.matcher(s);
        if (c.matches()) {
            // "1:30" is a minute and a half, "1:30:00" an hour and a half, as on a timer's face
            int a = Integer.parseInt(c.group(1)), b = Integer.parseInt(c.group(2));
            long secs = c.group(3) == null ? a * 60L + b : a * 3600L + b * 60L + Integer.parseInt(c.group(3));
            return secs > 0 && secs <= 24 * 3600 ? (int) secs : -1;
        }
        Matcher m = PART.matcher(s);
        long total = 0; // long, so an absurd length can't wrap round into a valid one
        int found = 0, end = 0;
        while (m.find()) {
            if (s.substring(end, m.start()).trim().length() > 0) return -1;
            double v = Double.parseDouble(m.group(1));
            String u = m.group(2);
            if (u == null || u.startsWith("m")) total += Math.round(v * 60);
            else if (u.startsWith("h")) total += Math.round(v * 3600);
            else total += Math.round(v);
            found++;
            end = m.end();
        }
        if (found == 0 || s.substring(end).trim().length() > 0) return -1;
        return total > 0 && total <= 24 * 3600 ? (int) total : -1;
    }

    static String describe(int secs) {
        int h = secs / 3600, m = (secs % 3600) / 60, sec = secs % 60;
        StringBuilder b = new StringBuilder();
        if (h > 0) b.append(h).append(h == 1 ? " hour" : " hours");
        if (m > 0) b.append(b.length() > 0 ? " " : "").append(m).append(m == 1 ? " minute" : " minutes");
        if (sec > 0) b.append(b.length() > 0 ? " " : "").append(sec).append(sec == 1 ? " second" : " seconds");
        return b.toString();
    }

    private static final Pattern BARE_CLOCK = Pattern.compile("^(\\d{1,2})([0-5]\\d)(\\s*(?:a|p)\\.?m?\\.?)?$");

    /** {hour, minute} for "6:30", "6:30pm", "7 am", "18:45"; plain "6" means the next 6 o'clock. */
    static int[] time(String s) {
        String p = Moments.plain(s);
        Matcher m = TIME.matcher(BARE_CLOCK.matcher(p).replaceFirst("$1:$2$3")); // "630" is 6:30
        if (!m.find()) return null;
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        if (min > 59 || h > 23) return null;
        String ap = m.group(3);
        if (ap != null) {
            if (h < 1 || h > 12) return null;
            boolean pm = ap.startsWith("p");
            h = h % 12 + (pm ? 12 : 0);
        } else if (h <= 12 && h != 0) {
            // no am/pm: whichever comes next
            Calendar now = Calendar.getInstance();
            int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
            int a = (h % 12) * 60 + min, b = (h % 12 + 12) * 60 + min;
            int da = (a - nowMin + 1440) % 1440, db = (b - nowMin + 1440) % 1440;
            h = (da <= db ? a : b) / 60;
        }
        return new int[]{h, min};
    }

    static String clock(int h, int m) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, h);
        c.set(Calendar.MINUTE, m);
        return android.text.format.DateFormat.getTimeFormat(LauncherApp.I).format(c.getTime());
    }

    /** "Start a 10 minute timer", "Start an 8 minute timer". */
    static String timerTitle(int secs) {
        String d = describe(secs).replace("hours", "hour").replace("minutes", "minute").replace("seconds", "second");
        return (d.startsWith("8") || d.startsWith("11 ") || d.startsWith("18 ") ? "Start an " : "Start a ") + d + " timer";
    }

    private static Command timerCommand(final HomeActivity act, final int secs, final String name) {
        return new Command(Glyphs.TIMER, timerTitle(secs) + (name.length() > 0 ? ": " + name : ""), "Clock", new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, secs)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (name.length() > 0) i.putExtra(AlarmClock.EXTRA_MESSAGE, name);
                if (start(i)) act.toast("Timer started \u00b7 " + describe(secs), null, null, null);
            }
        });
    }

    /** Commands that need nothing looked up. */
    static List<Command> parse(final String raw) {
        List<Command> out = new ArrayList<Command>();
        final String q = Phrases.plain(raw);
        final HomeActivity act = HomeActivity.I;
        if (q.length() < 3 || act == null) return out;

        Matcher m = TIMER_A.matcher(q);
        boolean bare = BARE_TIMER.matcher(q).matches();
        String dur = !bare && m.find() ? m.group(1) : null;
        if (dur == null && !bare) {
            m = TIMER_B.matcher(q);
            if (m.find()) dur = m.group(1);
        }
        if (dur != null) {
            final int secs = duration(dur.toLowerCase(Locale.ROOT));
            if (secs > 0) out.add(timerCommand(act, secs, ""));
        }
        if (out.isEmpty() && !bare) {
            Phrases.Timer named = Phrases.timer(q);
            if (named != null) out.add(timerCommand(act, named.secs, named.name));
        }
        if (bare) {
            // just "timer": offer the usual lengths
            int[] mins = {15, 30, 45, 60};
            for (int mn : mins) out.add(timerCommand(act, mn * 60, ""));
        }

        m = ALARM.matcher(q);
        if (m.find()) alarms(act, out, m.group(1) != null ? m.group(1).trim() : m.group(2).trim(), m.group(1) == null);

        if (END_TIMER.matcher(q).matches()) endTimer(act, out);

        if (PHONE.matcher(q).matches()) {
            // a bare phone number: call or text it
            final String num = q.replaceAll("[^+\\d]", "");
            out.add(new Command(Glyphs.PHONE, "Call " + q, "Phone", new Runnable() {
                @Override
                public void run() {
                    start(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(num))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }));
            if (num.length() > 3) out.add(new Command(Glyphs.MESSAGE, "Text " + q, "Messages", new Runnable() {
                @Override
                public void run() {
                    sms(num, "");
                }
            }));
        }

        m = CALL.matcher(q);
        if (m.find() && NUMBER.matcher(m.group(1).trim()).matches()) {
            final String num = m.group(1).replaceAll("[^+\\d]", "");
            out.add(new Command(Glyphs.PHONE, "Call " + m.group(1).trim(), "Phone", new Runnable() {
                @Override
                public void run() {
                    start(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(num))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }));
        }

        m = TEXT.matcher(q);
        if (m.find()) {
            String rest = m.group(1).trim();
            final String first = leadingNumber(rest);
            if (first != null) {
                final String num = first.replaceAll("[^+\\d]", "");
                final String msg = rest.substring(first.length()).trim();
                out.add(new Command(Glyphs.MESSAGE, "Text " + first, msg.length() > 0 ? "“" + msg + "”" : "Messages", new Runnable() {
                    @Override
                    public void run() {
                        sms(num, msg);
                    }
                }));
            }
        }

        m = NOTE.matcher(q);
        if (m.find()) {
            String body = m.group(1).trim();
            // "note groceries: milk" goes to the note named Groceries; otherwise to the usual target
            int colon = body.indexOf(':');
            String named = colon > 0 ? Notes.byName(body.substring(0, colon)) : null;
            final String line;
            if (named != null && body.substring(colon + 1).trim().length() > 0) {
                line = body.substring(colon + 1).trim();
            } else {
                named = null;
                line = body;
            }
            final String id = named != null ? named : Notes.target();
            if (line.length() > 0) {
                String label = Notes.name(id).length() > 0 ? Notes.name(id) : "Quick Note";
                out.add(new Command(Glyphs.NOTE, "Add to " + label, "“" + line + "”", new Runnable() {
                    @Override
                    public void run() {
                        Notes.add(id, line);
                        if (act.surface.hasNote(id)) {
                            act.toast(Notes.addedTo(id), null, null, null);
                            act.surface.onReturn();
                        } else {
                            act.toast("Added to your note. Add a Quick Note widget to see it on Home.", null, null, null);
                        }
                    }
                }).guess(Character.isDigit(line.charAt(0)) && raw.trim().toLowerCase(Locale.ROOT).matches("note \\d.*"))); // "note 9 pro" is a phone
            }
        }

        m = DIRECTIONS.matcher(q);
        if (m.find()) {
            final String place = m.group(1).trim();
            out.add(new Command(Glyphs.PIN, "Directions to " + place, "Maps", new Runnable() {
                @Override
                public void run() {
                    start(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }).guess(q.toLowerCase(Locale.ROOT).startsWith("map ")));
        }

        m = NEAR.matcher(q);
        if (m.find()) {
            final String what = (m.group(1) != null ? m.group(1) : m.group(2)).trim();
            out.add(new Command(Glyphs.PIN, "Find " + what + " nearby", "Maps", new Runnable() {
                @Override
                public void run() {
                    start(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(what))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }).guess(m.group(2) != null || what.split(" ").length > 3)); // "nearest" is also half of a question
        }

        m = LIGHT.matcher(q);
        if (m.find()) {
            String want = m.group(1) != null ? m.group(1) : m.group(2);
            final Boolean on = want == null ? null : "on".equalsIgnoreCase(want);
            boolean next = on != null ? on : !Torch.isOn();
            final boolean target = next;
            out.add(new Command(Glyphs.BOLT, target ? "Turn on the flashlight" : "Turn off the flashlight", null, new Runnable() {
                @Override
                public void run() {
                    if (!Torch.set(act, target)) act.toast("This phone has no flashlight available", null, null, null);
                }
            }));
        }

        Command c2 = convert(q);
        if (c2 != null) out.add(c2);
        if (BATTERY.matcher(q).matches()) out.add(battery(act));
        c2 = timeIn(q);
        if (c2 != null) out.add(c2);
        c2 = daysUntil(q);
        if (c2 != null) out.add(c2);
        out.addAll(Answers.parse(q, act));
        return out;
    }

    // ------------------------------------------------------------------ alarms

    private static final Pattern END_TIMER = Pattern.compile("^(?:cancel|stop|end|delete|clear|pause) (?:the |my |all )?timers?$", Pattern.CASE_INSENSITIVE);
    /** An hour with nothing to say which half of the day it's in. */
    private static final Pattern OPEN_HOUR = Pattern.compile("^(?:0?[1-9]|1[01])(?:[:.]?[0-5]\\d)?$");

    private static void endTimer(final HomeActivity act, List<Command> out) {
        if (PrismTimer.state() != PrismTimer.IDLE) {
            out.add(new Command(Glyphs.CLOSE, "Cancel the timer on Home", MusicCard.clock(PrismTimer.left() + 999) + " left", new Runnable() {
                @Override
                public void run() {
                    PrismTimer.stop(act);
                    act.toast("Timer cancelled", null, null, null);
                }
            }));
        }
        out.add(new Command(Glyphs.TIMER, "Open your timers", "Clock", new Runnable() {
            @Override
            public void run() {
                start(new Intent(AlarmClock.ACTION_SHOW_TIMERS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        }));
    }

    /**
     * "6:30", "in 20 minutes", "7 tomorrow", "6:30 am weekdays". Without am or pm, waking up means the morning;
     * an alarm typed after noon offers the morning first and this evening second.
     */
    private static void alarms(HomeActivity act, List<Command> out, String t, boolean wake) {
        Calendar now = Calendar.getInstance();
        Phrases.Often o = Phrases.often(t);
        if (o != null) {
            int[] at = morning(o.rest.replaceFirst("(?i)^(?:at|for) ", ""));
            if (at != null) out.add(alarm(act, at, o.said + " at " + clock(at[0], at[1]), "", o.days, "Clock"));
            return;
        }
        if (t.toLowerCase(Locale.ROOT).startsWith("in ")) {
            int secs = duration(t.substring(3).toLowerCase(Locale.ROOT));
            if (secs < 60) return;
            now.add(Calendar.SECOND, secs + 30); // to the nearest minute, as the Clock rings on one
            int[] at = {now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)};
            out.add(alarm(act, at, clock(at[0], at[1]), "", null, "In " + describe(secs) + " · Clock"));
            return;
        }
        int[] at = time(t);
        if (at != null) {
            String p = Moments.plain(t);
            if (OPEN_HOUR.matcher(p).matches()) {
                int[] early = morning(t);
                if (wake && early[0] >= 4) {
                    at = early;
                } else if (at[0] >= 12 && early[0] >= 4) {
                    out.add(alarm(act, early, clock(early[0], early[1]) + " tomorrow", "", null, "Clock"));
                }
            }
            out.add(alarm(act, at, clock(at[0], at[1]), "", null, "Clock"));
            return;
        }
        // "7 tomorrow": the Clock takes no day, so only when its next ring is that one
        Calendar c = Moments.alarm(t, now);
        if (c != null && Moments.rings(c, now)) {
            at = new int[]{c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)};
            out.add(alarm(act, at, clock(at[0], at[1]) + (Moments.sameDay(c, now) ? "" : " tomorrow"), "", null, "Clock"));
        } else if (c != null && c.after(now)) {
            out.add(Answers.event("Alarm", c)); // further off: the calendar can hold it
        }
    }

    /** {@link #time}, with an hour that has no am or pm taken as the morning's. */
    static int[] morning(String t) {
        int[] at = time(t);
        if (at != null && at[0] >= 12 && OPEN_HOUR.matcher(Moments.plain(t)).matches()) at[0] -= 12;
        return at;
    }

    /** An alarm at an hour and minute, once or (with {@code days}, as Calendar numbers them) on those days each week. */
    static Command alarm(final HomeActivity act, final int[] at, final String when, final String label, final ArrayList<Integer> days, String sub) {
        return new Command(label.length() > 0 ? Glyphs.BELL : Glyphs.CLOCK, label.length() > 0 ? "Remind me " + when + ": " + label
                : "Set an alarm " + (days == null ? "for " : "") + when, sub, new Runnable() {
            @Override
            public void run() {
                Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, at[0])
                        .putExtra(AlarmClock.EXTRA_MINUTES, at[1])
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (label.length() > 0) i.putExtra(AlarmClock.EXTRA_MESSAGE, label);
                if (days != null) i.putExtra(AlarmClock.EXTRA_DAYS, days);
                if (start(i)) act.toast((label.length() > 0 ? "Reminder set " : days == null ? "Alarm set for " : "Alarm set ") + when, null, null, null);
            }
        });
    }

    // ------------------------------------------------------------------ answers

    static Runnable copier(final String text) {
        return new Runnable() {
            @Override
            public void run() {
                HomeActivity a = HomeActivity.I;
                if (a == null) return;
                android.content.ClipboardManager cb = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                if (cb != null) cb.setPrimaryClip(android.content.ClipData.newPlainText("Prism", text));
                a.toast("Copied " + text, null, null, null);
            }
        };
    }

    static String num(double v) {
        double av = Math.abs(v);
        if (av > 1e-12 && av < 0.001) return new java.math.BigDecimal(v).round(new java.math.MathContext(3)).stripTrailingZeros().toPlainString();
        String f = av >= 1000 ? "%,.0f" : av >= 100 ? "%.1f" : av >= 1 ? "%.2f" : "%.4f";
        String out = String.format(Locale.US, f, v);
        if (out.contains(".")) out = out.replaceAll("0+$", "").replaceAll("\\.$", "");
        return out;
    }

    /** An amount the way it was typed, with its own decimals. */
    static String typed(double v) {
        if (Math.abs(v) < 0.001) return num(v);
        return new java.text.DecimalFormat("#,##0.######", java.text.DecimalFormatSymbols.getInstance(Locale.US)).format(v);
    }

    /** A unit: what it measures, its short name, and its size in that dimension's base unit. */
    private static final class Unit {
        final String dim, name;
        final double k;

        Unit(String dim, String name, double k) {
            this.dim = dim;
            this.name = name;
            this.k = k;
        }
    }

    private static final java.util.Map<String, Unit> UNITS = new java.util.HashMap<String, Unit>();
    private static final java.util.Map<String, String> DEFAULT_TO = new java.util.HashMap<String, String>();

    private static void unit(String dim, String name, double k, String... aliases) {
        Unit u = new Unit(dim, name, k);
        UNITS.put(name, u);
        for (String a : aliases) UNITS.put(a, u);
    }

    static {
        unit("len", "mm", 0.001, "millimeter", "millimeters", "millimetre", "millimetres");
        unit("len", "cm", 0.01, "centimeter", "centimeters", "centimetre", "centimetres");
        unit("len", "m", 1, "meter", "meters", "metre", "metres");
        unit("len", "km", 1000, "kilometer", "kilometers", "kilometre", "kilometres", "kms");
        unit("len", "in", 0.0254, "inch", "inches", "\"");
        unit("len", "ft", 0.3048, "foot", "feet", "'");
        unit("len", "yd", 0.9144, "yard", "yards", "yds");
        unit("len", "mi", 1609.344, "mile", "miles");
        unit("mass", "g", 1, "gram", "grams", "gm");
        unit("mass", "kg", 1000, "kilogram", "kilograms", "kilo", "kilos", "kgs");
        unit("mass", "oz", 28.349523125, "ounce", "ounces");
        unit("mass", "lb", 453.59237, "lbs", "pound", "pounds");
        unit("mass", "st", 6350.29318, "stone", "stones");
        unit("vol", "ml", 1, "milliliter", "milliliters", "millilitre", "millilitres");
        unit("vol", "l", 1000, "liter", "liters", "litre", "litres", "ltr");
        unit("vol", "tsp", 4.92892, "teaspoon", "teaspoons");
        unit("vol", "tbsp", 14.7868, "tablespoon", "tablespoons");
        unit("vol", "fl oz", 29.5735, "floz", "fluidounce", "fluidounces");
        unit("vol", "cup", 236.588, "cups");
        unit("vol", "pt", 473.176, "pint", "pints");
        unit("vol", "qt", 946.353, "quart", "quarts");
        unit("vol", "gal", 3785.41, "gallon", "gallons");
        unit("area", "sq ft", 0.09290304, "sqft", "ft2", "square feet", "square foot");
        unit("area", "sq m", 1, "sqm", "m2", "square meters", "square metres", "square meter");
        unit("area", "acres", 4046.8564224, "acre");
        unit("area", "ha", 10000, "hectare", "hectares");
        unit("area", "sq mi", 2589988.110336, "sqmi", "square miles", "square mile");
        unit("speed", "km/h", 1 / 3.6, "kmh", "kph", "kmph");
        unit("speed", "mph", 0.44704, "mi/h");
        unit("speed", "m/s", 1, "mps");
        unit("speed", "knots", 0.514444, "knot", "kn", "kt");
        unit("data", "KB", 1e3, "kb", "kilobyte", "kilobytes");
        unit("data", "MB", 1e6, "mb", "megabyte", "megabytes");
        unit("data", "GB", 1e9, "gb", "gigabyte", "gigabytes");
        unit("data", "TB", 1e12, "tb", "terabyte", "terabytes");
        unit("temp", "°C", 0, "c", "celsius", "centigrade");
        unit("temp", "°F", 0, "f", "fahrenheit");
        unit("temp", "K", 0, "k", "kelvin");
        String[][] d = {{"km", "mi"}, {"mi", "km"}, {"m", "ft"}, {"ft", "m"}, {"cm", "in"}, {"in", "cm"}, {"mm", "in"},
            {"yd", "m"}, {"kg", "lb"}, {"lb", "kg"}, {"g", "oz"}, {"oz", "g"}, {"st", "kg"}, {"l", "gal"}, {"gal", "l"},
            {"ml", "fl oz"}, {"fl oz", "ml"}, {"cup", "ml"}, {"tbsp", "ml"}, {"tsp", "ml"}, {"pt", "ml"}, {"qt", "l"},
            {"km/h", "mph"}, {"mph", "km/h"}, {"m/s", "km/h"}, {"knots", "km/h"}, {"KB", "MB"}, {"MB", "GB"}, {"GB", "MB"},
            {"TB", "GB"}, {"sq ft", "sq m"}, {"sq m", "sq ft"}, {"acres", "sq ft"}, {"ha", "acres"}, {"sq mi", "acres"}, {"°C", "°F"}, {"°F", "°C"}, {"K", "°C"}};
        for (String[] p : d) DEFAULT_TO.put(p[0], p[1]);
    }

    private static Unit findUnit(String raw) {
        if (raw == null) return null;
        String u = raw.toLowerCase(Locale.ROOT).replace("°", "").replace("degrees", "").replace("degree", "").trim();
        if (u.endsWith(".")) u = u.substring(0, u.length() - 1);
        Unit hit = UNITS.get(u);
        if (hit == null) hit = UNITS.get(u.replace(" ", ""));
        if (hit == null && raw.trim().length() <= 2) hit = UNITS.get(raw.trim()); // KB, MB, GB as typed
        return hit;
    }

    private static final Pattern CONVERT = Pattern.compile(
            "^(?:convert\\s+)?(-?\\d{1,3}(?:,\\d{3})+|-?\\d+(?:[.,]\\d+)?)\\s*([a-zA-Z°/\"'.]+(?:\\s[a-zA-Z]+)?)(?:\\s+(?:to|in|into|as)\\s+([a-zA-Z°/\"'.]+(?:\\s[a-zA-Z]+)?))?\\s*$",
            Pattern.CASE_INSENSITIVE);

    private static double toBase(Unit u, double v) {
        if (!u.dim.equals("temp")) return v * u.k;
        if (u.name.equals("°F")) return (v - 32) * 5 / 9;
        if (u.name.equals("K")) return v - 273.15;
        return v;
    }

    private static double fromBase(Unit u, double v) {
        if (!u.dim.equals("temp")) return v / u.k;
        if (u.name.equals("°F")) return v * 9 / 5 + 32;
        if (u.name.equals("K")) return v + 273.15;
        return v;
    }

    /** Two units that go together: "5 ft 10", "5'10\" in cm", "2 lbs 4 oz in g". */
    private static final Pattern FT_IN = Pattern.compile("^(\\d{1,3})\\s*(?:ft|foot|feet|')\\s*(\\d{1,2}(?:\\.\\d+)?)\\s*(?:inches|inch|in|\"|'')?(?:\\s+(?:to|in|into)\\s+([a-z]+))?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LB_OZ = Pattern.compile("^(\\d{1,4})\\s*(?:lbs?|pounds?)\\s*(\\d{1,2}(?:\\.\\d+)?)\\s*(?:oz|ounces?)(?:\\s+(?:to|in|into)\\s+([a-z]+))?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FRACTION = Pattern.compile("^(?:(\\d+) )?(\\d+)/([1-9]\\d*)(?= ?[a-z])", Pattern.CASE_INSENSITIVE);
    private static final Pattern RUN = Pattern.compile("^(\\d+(?:\\.\\d+)?)k(?= (?:to|in|into) (?:mi|miles?|km|m|meters?|feet|ft)$)", Pattern.CASE_INSENSITIVE);

    private static Command converted(String left, Unit to, double base) {
        double n = fromBase(to, base);
        String answer = num(n) + " " + (to.name.equals("cup") && n > 1.004 ? "cups" : to.name);
        return new Command(Glyphs.SLIDERS, left + " = " + answer, "Tap to copy", copier(answer));
    }

    /** "5 km", "72 f to c", "3 cups in ml", "5 ft 10 in cm", "1/3 cup in tbsp": the answer, tap to copy it. */
    static Command convert(String q) {
        Matcher m = FT_IN.matcher(q);
        if (m.find()) {
            Unit to = findUnit(m.group(3) == null ? "cm" : m.group(3));
            if (to != null && to.dim.equals("len")) return converted(m.group(1) + " ft " + m.group(2) + " in", to,
                    Integer.parseInt(m.group(1)) * 0.3048 + Double.parseDouble(m.group(2)) * 0.0254);
        }
        m = LB_OZ.matcher(q);
        if (m.find()) {
            Unit to = findUnit(m.group(3) == null ? "kg" : m.group(3));
            if (to != null && to.dim.equals("mass")) return converted(m.group(1) + " lb " + m.group(2) + " oz", to,
                    Integer.parseInt(m.group(1)) * 453.59237 + Double.parseDouble(m.group(2)) * 28.349523125);
        }
        String shown = null;
        m = FRACTION.matcher(q);
        if (m.find()) {
            shown = m.group();
            double f = (m.group(1) == null ? 0 : Double.parseDouble(m.group(1))) + Double.parseDouble(m.group(2)) / Double.parseDouble(m.group(3));
            q = String.format(Locale.US, "%.9f", f) + q.substring(m.end());
        }
        q = RUN.matcher(q).replaceFirst("$1 km");
        m = CONVERT.matcher(q);
        if (!m.find()) return null;
        double v;
        try {
            // "1,500" is a thousands separator; "1,5" a decimal comma
            String n = m.group(1);
            n = n.matches("-?\\d{1,3}(?:,\\d{3})+") ? n.replace(",", "") : n.replace(',', '.');
            v = Double.parseDouble(n);
        } catch (Exception e) {
            return null;
        }
        Unit from = findUnit(m.group(2));
        Unit to = m.group(3) != null ? findUnit(m.group(3)) : null;
        if (from == null && m.group(3) == null) {
            // "5 in cm": the pattern took "in cm" as one unit; read it as from-unit, to-unit
            String[] parts = m.group(2).trim().split("\\s+");
            if (parts.length == 2) {
                from = findUnit(parts[0]);
                to = findUnit(parts[1]);
                if (to == null) return null;
            }
        }
        if (from == null) return null;
        if (m.group(3) != null && to == null) return null;
        if (to == null) {
            String d = DEFAULT_TO.get(from.name);
            to = d == null ? null : UNITS.get(d);
        }
        if (to == null || to == from) return null;
        // an ounce of something you pour is a fluid one
        if (from.name.equals("oz") && to.dim.equals("vol")) from = UNITS.get("fl oz");
        if (to.name.equals("oz") && from.dim.equals("vol")) to = UNITS.get("fl oz");
        if (!to.dim.equals(from.dim) || to == from) return null;
        String name = from.name.equals("cup") && v > 1 ? "cups" : from.name;
        return converted((shown != null ? shown : typed(v)) + " " + name, to, toBase(from, v));
    }

    private static final Pattern BATTERY = Pattern.compile("^(?:battery|battery level|battery life|charge|charging)\\??$", Pattern.CASE_INSENSITIVE);

    static Command battery(final HomeActivity act) {
        android.os.BatteryManager bm = act.getSystemService(android.os.BatteryManager.class);
        int level = bm == null ? -1 : bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        boolean charging = bm != null && bm.isCharging();
        String sub;
        if (charging) {
            long left = bm.computeChargeTimeRemaining();
            sub = left >= 60000 ? "Charging · full in about " + describe((int) (left / 1000)) : "Charging";
        } else {
            sub = "Not charging";
        }
        return new Command(Glyphs.BOLT, level >= 0 ? "Battery " + level + "%" : "Battery", sub, new Runnable() {
            @Override
            public void run() {
                start(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        });
    }

    private static final Pattern PLACE_TIME = Pattern.compile("^(?:the )?(.+?) time(?: now| right now)?\\??$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NEAR = Pattern.compile("^(?:find |show me |any )?(?:an? |the )?(?:nearest |closest )?(.+?) (?:near|close to|around) me\\??$|^(?:nearest|closest) (.+?)\\??$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME_IN = Pattern.compile("^(?:what time is it in|what's the time in|time in|time at)\\s+(.+?)\\??$", Pattern.CASE_INSENSITIVE);
    private static final String[][] CITY = {{"san francisco", "America/Los_Angeles"}, {"sf", "America/Los_Angeles"},
        {"seattle", "America/Los_Angeles"}, {"la", "America/Los_Angeles"}, {"portland", "America/Los_Angeles"},
        {"las vegas", "America/Los_Angeles"}, {"san diego", "America/Los_Angeles"}, {"salt lake city", "America/Denver"},
        {"laramie", "America/Denver"}, {"cheyenne", "America/Denver"}, {"dallas", "America/Chicago"},
        {"houston", "America/Chicago"}, {"austin", "America/Chicago"}, {"boston", "America/New_York"},
        {"miami", "America/New_York"}, {"atlanta", "America/New_York"}, {"washington", "America/New_York"},
        {"dc", "America/New_York"}, {"nyc", "America/New_York"}, {"beijing", "Asia/Shanghai"},
        {"delhi", "Asia/Kolkata"}, {"new delhi", "Asia/Kolkata"}, {"mumbai", "Asia/Kolkata"}, {"munich", "Europe/Berlin"},
        {"hawaii", "Pacific/Honolulu"},
        {"est", "America/New_York"}, {"edt", "America/New_York"}, {"et", "America/New_York"}, {"eastern", "America/New_York"}, {"cst", "America/Chicago"}, {"cdt", "America/Chicago"},
        {"ct", "America/Chicago"}, {"central", "America/Chicago"}, {"mst", "America/Denver"}, {"mdt", "America/Denver"}, {"mt", "America/Denver"}, {"mountain", "America/Denver"},
        {"pst", "America/Los_Angeles"}, {"pdt", "America/Los_Angeles"}, {"pt", "America/Los_Angeles"}, {"pacific", "America/Los_Angeles"}, {"bst", "Europe/London"}, {"cet", "Europe/Paris"}, {"jst", "Asia/Tokyo"},
        {"california", "America/Los_Angeles"}, {"oregon", "America/Los_Angeles"}, {"washington state", "America/Los_Angeles"}, {"nevada", "America/Los_Angeles"}, {"arizona", "America/Phoenix"},
        {"colorado", "America/Denver"}, {"wyoming", "America/Denver"}, {"utah", "America/Denver"}, {"montana", "America/Denver"}, {"new mexico", "America/Denver"}, {"texas", "America/Chicago"},
        {"illinois", "America/Chicago"}, {"minnesota", "America/Chicago"}, {"florida", "America/New_York"}, {"new jersey", "America/New_York"}, {"georgia", "America/New_York"}, {"ohio", "America/New_York"},
        {"michigan", "America/Detroit"}, {"alaska", "America/Anchorage"}, {"philadelphia", "America/New_York"}, {"fort collins", "America/Denver"}, {"washington dc", "America/New_York"},
        {"india", "Asia/Kolkata"}, {"japan", "Asia/Tokyo"}, {"china", "Asia/Shanghai"}, {"south korea", "Asia/Seoul"}, {"korea", "Asia/Seoul"}, {"germany", "Europe/Berlin"},
        {"france", "Europe/Paris"}, {"italy", "Europe/Rome"}, {"spain", "Europe/Madrid"}, {"uk", "Europe/London"}, {"england", "Europe/London"}, {"scotland", "Europe/London"},
        {"ireland", "Europe/Dublin"}, {"netherlands", "Europe/Amsterdam"}, {"sweden", "Europe/Stockholm"}, {"norway", "Europe/Oslo"}, {"poland", "Europe/Warsaw"}, {"ukraine", "Europe/Kyiv"},
        {"greece", "Europe/Athens"}, {"israel", "Asia/Jerusalem"}, {"philippines", "Asia/Manila"}, {"thailand", "Asia/Bangkok"}, {"vietnam", "Asia/Ho_Chi_Minh"}, {"new zealand", "Pacific/Auckland"}, {"utc", "UTC"}, {"gmt", "GMT"}};

    private static final String[] WEEKDAYS = {"sun", "mon", "tue", "wed", "thu", "fri", "sat"};

    /**
     * A day from "today", "tomorrow", a weekday (the next one, today included), "dec 25",
     * "25 dec", "12/25" or a holiday, with or without a year; midnight of that day, or null.
     */
    static Calendar parseDay(String t) {
        t = t.trim().toLowerCase(Locale.ROOT).replace("'s", "").replace("’s", "").replace(".", "");
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (t.equals("today")) return c;
        if (t.equals("tomorrow") || t.equals("tmrw")) {
            c.add(Calendar.DAY_OF_MONTH, 1);
            return c;
        }
        for (int i = 0; i < 7; i++) {
            if (t.startsWith(WEEKDAYS[i]) && t.length() <= 9) {
                int diff = (i + 1 - c.get(Calendar.DAY_OF_WEEK) + 7) % 7;
                c.add(Calendar.DAY_OF_MONTH, diff);
                return c;
            }
        }
        int[] typed = {0};
        t = withoutYear(t, typed);
        int year = typed[0], month, day;
        int h = Phrases.holiday(t);
        if (h >= 0) return holidayFrom(c, h, year);
        int[] md = monthAndDay(t);
        if (md == null) {
            Matcher nth = NTH.matcher(t);
            if (!nth.find()) return null;
            // "the 1st": the next one there is
            int want = Integer.parseInt(nth.group(1));
            if (want < 1 || want > 31) return null;
            for (int i = 0; i < 40 && c.get(Calendar.DAY_OF_MONTH) != want; i++) c.add(Calendar.DAY_OF_MONTH, 1);
            return c;
        }
        month = md[0];
        day = md[1];
        return dateIn(c, year, month, day);
    }

    private static final Pattern NTH = Pattern.compile("^(?:the )?(\\d{1,2})(?:st|nd|rd|th)$");

    /** That holiday in the given year, or with year 0 the next one from {@code today} on. */
    private static Calendar holidayFrom(Calendar today, int h, int year) {
        for (int y = year != 0 ? year : today.get(Calendar.YEAR); ; y++) {
            int[] md = Phrases.holidayIn(h, y);
            Calendar c = dateIn(today, y, md[0], md[1]);
            if (c == null || year != 0 || !c.before(today)) return c;
        }
    }

    /** What is left of a typed date without its year, and the year (0 when none was typed). */
    private static String withoutYear(String t, int[] year) {
        Matcher m = YEAR_FIRST.matcher(t);
        if (m.find()) {
            year[0] = Math.max(1, Integer.parseInt(m.group(1))); // 0 means none
            return m.group(2) + "/" + m.group(3);
        }
        m = YEAR_LAST.matcher(t);
        if (!m.find()) return t;
        if (m.group(3) != null) {
            year[0] = 2000 + Integer.parseInt(m.group(4));
            return m.group(3);
        }
        year[0] = Math.max(1, Integer.parseInt(m.group(2)));
        return m.group(1);
    }

    /** "dec 25", "25 december" or "12/25" as {month from 0, day}, or null. */
    private static int[] monthAndDay(String t) {
        Matcher m = DAY_DATE.matcher(t);
        if (!m.find()) return null;
        if (m.group(5) != null) return new int[]{Integer.parseInt(m.group(5)) - 1, Integer.parseInt(m.group(6))};
        String mon = m.group(1) != null ? m.group(1) : m.group(4);
        int day = Integer.parseInt(m.group(2) != null ? m.group(2) : m.group(3));
        for (int i = 0; i < 12; i++) if (mon.startsWith(MONTHS[i])) return new int[]{i, day};
        return null;
    }

    /**
     * That day in the given year, or with year 0 the next one from today on (Feb 29 waits for a leap year);
     * null when there is no such day.
     */
    private static Calendar dateIn(Calendar today, int year, int month, int day) {
        if (month < 0 || month > 11 || day < 1 || (year != 0 && year < 1600)) return null;
        Calendar c = (Calendar) today.clone();
        c.set(Calendar.DAY_OF_MONTH, 1); // so setting the month can't roll over (Oct 31 → "Nov 31")
        c.set(Calendar.MONTH, month);
        if (year != 0) c.set(Calendar.YEAR, year);
        for (int tries = 0; tries < (year != 0 ? 1 : 9); tries++) {
            if (day <= c.getActualMaximum(Calendar.DAY_OF_MONTH)) {
                c.set(Calendar.DAY_OF_MONTH, day);
                if (year != 0 || !c.before(today)) return c;
            }
            c.set(Calendar.DAY_OF_MONTH, 1);
            c.add(Calendar.YEAR, 1);
        }
        return null;
    }

    /** The time zone of a city ("tokyo", "new york", "sf"), or null. */
    static String zoneFor(String city) {
        city = city.trim().toLowerCase(Locale.ROOT);
        for (String[] c : CITY) if (c[0].equals(city)) return c[1];
        for (String z : java.util.TimeZone.getAvailableIDs()) {
            int slash = z.lastIndexOf('/');
            if (slash < 0) continue;
            if (z.substring(slash + 1).replace('_', ' ').toLowerCase(Locale.ROOT).equals(city)) return z;
        }
        return null;
    }

    /** "time in tokyo": the local time there and how far ahead or behind it is. */
    static Command timeIn(String q) {
        Matcher m = TIME_IN.matcher(q);
        if (!m.find()) {
            m = PLACE_TIME.matcher(q);
            if (!m.find()) return null;
        }
        String city = m.group(1).trim().toLowerCase(Locale.ROOT);
        String id = zoneFor(city);
        if (id == null) return null;
        java.util.TimeZone tz = java.util.TimeZone.getTimeZone(id);
        java.text.DateFormat f = android.text.format.DateFormat.getTimeFormat(LauncherApp.I);
        f.setTimeZone(tz);
        java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("EEEE", Locale.getDefault());
        day.setTimeZone(tz);
        java.util.Date now = new java.util.Date();
        String when = f.format(now) + ", " + day.format(now);
        long diff = tz.getOffset(now.getTime()) - java.util.TimeZone.getDefault().getOffset(now.getTime());
        int mins = (int) (Math.abs(diff) / 60000);
        String span = mins < 60 ? mins + " minutes"
                : mins / 60 + (mins % 60 != 0 ? ":" + String.format(Locale.US, "%02d", mins % 60) : "")
                        + (mins == 60 ? " hour" : " hours");
        String rel = diff == 0 ? "Same time as here" : span + (diff > 0 ? " ahead" : " behind");
        String name = Phrases.title(city);
        return new Command(Glyphs.CLOCK, name + " · " + when, rel, copier(when));
    }

    private static final Pattern DAYS_UNTIL = Pattern.compile("^(?:how many )?(days?|weeks?) (until|till|til|to|before|since|from)\\s+(.+?)\\??$", Pattern.CASE_INSENSITIVE);
    private static final String[] MONTHS = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};

    /** "days until christmas", "days until friday", "days until dec 25 2027", "days since jan 1", "weeks until march 1". */
    static Command daysUntil(String q) {
        Matcher m = DAYS_UNTIL.matcher(q);
        if (!m.find()) return null;
        String kind = m.group(2).toLowerCase(Locale.ROOT);
        boolean since = kind.equals("since") || kind.equals("from");
        String t = m.group(3).trim().toLowerCase(Locale.ROOT).replace("'s", "").replace("’s", "");
        int[] typed = {0};
        String bare = withoutYear(t, typed);
        int year = typed[0], h = Phrases.holiday(bare);
        String label = h < 0 ? null : Phrases.holidayName(h);
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        Calendar target;
        if (t.matches("\\d{4}")) {
            year = Math.max(1, Integer.parseInt(t));
            target = dateIn(today, year, 0, 1);
            label = "New Year’s Day";
        } else {
            target = parseDay(t);
        }
        if (target == null) return null;
        // "since jan 1" with no year is the last one gone by
        if (since && year == 0 && target.after(today)) {
            if (h >= 0) target = holidayFrom(today, h, target.get(Calendar.YEAR) - 1);
            else if (monthAndDay(t) != null) target.add(Calendar.YEAR, -1);
            else target.add(Calendar.DAY_OF_MONTH, -7); // a weekday
        }
        long days = Math.round((target.getTimeInMillis() - today.getTimeInMillis()) / 86400000.0);
        boolean past = days < 0;
        days = Math.abs(days);
        String date = new java.text.SimpleDateFormat(year != 0 || since ? "EEEE, MMMM d, yyyy" : "EEEE, MMMM d", Locale.getDefault()).format(target.getTime());
        if (label == null) label = Character.isLetter(t.charAt(0)) && monthAndDay(bare) == null ? Phrases.title(t)
                : new java.text.SimpleDateFormat(year != 0 ? "MMM d, yyyy" : "MMM d", Locale.getDefault()).format(target.getTime());
        else if (year != 0) label += " " + year;
        String span = days + (days == 1 ? " day" : " days");
        if (m.group(1).toLowerCase(Locale.ROOT).startsWith("week") && days >= 7) {
            span = days / 7 + (days / 7 == 1 ? " week" : " weeks") + (days % 7 == 0 ? "" : " and " + days % 7 + (days % 7 == 1 ? " day" : " days"));
        }
        String title = days == 0 ? label + " is today" : span + (past ? " since " : " until ") + label;
        return new Command(Glyphs.CLOCK, title, date, copier(span));
    }

    /** Words after "call" or "tell" that name nobody: "call of duty", "tell me a joke". */
    private static final Pattern NOBODY = Pattern.compile("^(?:of|me|us|a|an|the|it|if|for|to|in|on|at|and|is|time|center|centre|forwarding|history|log|message|not|speech)\\b.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern EMAIL = Pattern.compile("^(?:e-?mail|mail) (?!app\\b)(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern KIND = Pattern.compile("^(.+) (?:on (?:his |her |their |the )?)?(mobile|cell|cellphone|home|work|office)(?: phone| number)?$", Pattern.CASE_INSENSITIVE);

    /** "call mom", "text alex running late": a name to look up, or null. */
    static PersonQuery person(String raw) {
        String q = Phrases.plain(raw);
        PersonQuery p = new PersonQuery();
        Matcher m = CALL.matcher(q);
        if (m.find()) {
            p.name = m.group(1).trim();
            if (NUMBER.matcher(p.name).matches()) return null;
            Matcher k = KIND.matcher(p.name);
            if (k.find()) {
                p.name = k.group(1);
                String w = k.group(2).toLowerCase(Locale.ROOT);
                p.kind = w.startsWith("cell") ? "mobile" : w.equals("office") ? "work" : w;
            }
        } else if ((m = TEXT.matcher(q)).find()) {
            p.name = m.group(1).trim().replaceFirst("^([^:]{1,40}):\\s*", "$1 "); // "text mom: running late"
            p.text = true;
            if (leadingNumber(p.name) != null) return null;
        } else if ((m = EMAIL.matcher(q)).find()) {
            p.name = m.group(1).trim();
            p.email = true;
        } else {
            return null;
        }
        p.name = p.name.replaceFirst("(?i)^my ", "").trim();
        return p.name.length() == 0 || NOBODY.matcher(p.name).matches() ? null : p;
    }

    static boolean start(Intent i) {
        try {
            HomeActivity.I.startActivity(i);
            return true;
        } catch (Exception e) {
            if (HomeActivity.I != null) HomeActivity.I.toast("No app on this phone can do that", null, null, null);
            return false;
        }
    }

    static void sms(String number, String msg) {
        Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)));
        if (msg != null && msg.length() > 0) i.putExtra("sms_body", msg);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        start(i);
    }
}
