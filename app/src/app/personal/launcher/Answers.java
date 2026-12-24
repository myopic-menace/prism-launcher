package app.personal.launcher;

import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * More things search understands: system switches and settings, reminders, calendar events, the
 * stopwatch, date maths, time-zone conversion, tips and splits, percentages, random picks and
 * site prefixes ("!w", "!yt"). Each comes back as a command row; Enter runs the first one.
 */
final class Answers {
    private Answers() {}

    private static final Random RNG = new Random();

    static List<Commands.Command> parse(String raw, HomeActivity act) {
        List<Commands.Command> out = new ArrayList<Commands.Command>();
        try {
            parse(raw, act, out);
        } catch (RuntimeException e) {
            // an answer that can't be worked out (an absurd number) is simply not shown
        }
        return out;
    }

    private static void parse(String raw, HomeActivity act, List<Commands.Command> out) {
        String q = raw.trim();
        String ql = q.toLowerCase(Locale.ROOT);
        Commands.Command c;
        if ((c = bang(q)) != null) {
            out.add(c);
            return; // a prefix means exactly that
        }
        if ((c = reminder(q, act)) != null) out.add(c);
        if ((c = stopwatch(ql)) != null) out.add(c);
        if ((c = toggleOrSetting(ql, act)) != null) out.add(c);
        if ((c = appInfo(ql)) != null) out.add(c);
        if ((c = dateMath(ql)) != null) out.add(c);
        if ((c = zoneConvert(ql)) != null) out.add(c);
        String plain = ql.replaceAll("(?<=\\d),(?=\\d{3}(?!\\d))", ""); // "1,200" is 1200
        if ((c = tip(plain)) != null) out.add(c);
        if ((c = split(plain)) != null) out.add(c);
        if ((c = percent(plain)) != null) out.add(c);
        if ((c = random(ql)) != null) out.add(c);
        if (!CLOCKED.matcher(ql).find() && (c = event(q)) != null) out.add(c);
    }

    private static boolean start(Intent i) {
        return Commands.start(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Reminders and alarms, which find their own day and time. */
    private static final Pattern CLOCKED = Pattern.compile("^(?:remind me|wake me|(?:set (?:an )?)?alarm)\\b");

    private static Runnable opener(final Intent i) {
        return new Runnable() {
            @Override
            public void run() {
                start(i);
            }
        };
    }

    private static String money(double v) {
        return String.format(Locale.getDefault(), "%,.2f", v);
    }

    private static String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) return String.format(Locale.US, "%,.0f", v);
        String s = String.format(Locale.US, "%,.2f", v);
        return s.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ------------------------------------------------------------------ prefixes

    private static final Pattern BANG = Pattern.compile("^!([a-z]+)\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final String[][] SITES = {
        {"w", "Wikipedia", "https://en.wikipedia.org/w/index.php?search="},
        {"m", "Maps", "geo:0,0?q="},
        {"yt", "YouTube", "https://www.youtube.com/results?search_query="},
        {"gh", "GitHub", "https://github.com/search?q="},
        {"r", "Reddit", "https://www.reddit.com/search/?q="},
        {"d", "DuckDuckGo", "https://duckduckgo.com/?q="},
        {"i", "Images", "https://duckduckgo.com/?ia=images&iax=images&q="},
        {"a", "Amazon", "https://www.amazon.com/s?k="},
        {"def", "a dictionary", "https://en.wiktionary.org/w/index.php?search="},
    };

    /** "!w aurora", "!yt lo-fi", "!m coffee": search that site directly. */
    static Commands.Command bang(String q) {
        Matcher m = BANG.matcher(q);
        if (!m.find()) return null;
        String key = m.group(1).toLowerCase(Locale.ROOT), term = m.group(2).trim();
        for (String[] s : SITES) {
            if (!s[0].equals(key)) continue;
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(s[2] + Uri.encode(term)));
            return new Commands.Command(Glyphs.SEARCH, "Search " + s[1] + " for “" + term + "”", "!" + s[0], opener(i));
        }
        return null;
    }

    // ------------------------------------------------------------------ reminders

    private static final Pattern REMIND_IN = Pattern.compile("^remind me (?:to )?(.+) in (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern REMIND_IN_FIRST = Pattern.compile("^remind me in (.+?) to (.+)$", Pattern.CASE_INSENSITIVE);

    /**
     * "remind me to call mom at 6": an alarm labelled with what to do. "remind me to stretch in
     * 20 minutes": a labelled timer. Both go to your Clock app, so they ring even offline. One for a
     * later day than the Clock can take becomes a calendar event.
     */
    static Commands.Command reminder(String q, final HomeActivity act) {
        if (!q.toLowerCase(Locale.ROOT).startsWith("remind me")) return null;
        Matcher m = REMIND_IN_FIRST.matcher(q);
        String what = null, in = null;
        if (m.find()) {
            in = m.group(1);
            what = m.group(2);
        }
        if (what == null) {
            m = REMIND_IN.matcher(q);
            if (m.find()) {
                what = m.group(1);
                in = m.group(2);
            }
        }
        if (what != null && in != null) {
            final int secs = Commands.duration(in.toLowerCase(Locale.ROOT));
            if (secs > 0) {
                final String label = cap(what);
                return new Commands.Command(Glyphs.TIMER, "Remind me in " + Commands.describe(secs) + ": " + label,
                        "A labelled timer · Clock", new Runnable() {
                    @Override
                    public void run() {
                        Intent i = new Intent(AlarmClock.ACTION_SET_TIMER)
                                .putExtra(AlarmClock.EXTRA_LENGTH, secs)
                                .putExtra(AlarmClock.EXTRA_MESSAGE, label)
                                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
                        if (start(i)) act.toast("Reminder in " + Commands.describe(secs), null, null, null);
                    }
                });
            }
        }
        final Calendar now = Calendar.getInstance();
        Moments.Reminder r = Moments.reminder(q.substring("remind me".length()), now);
        if (r == null) return null;
        final String label = cap(r.what);
        // the Clock takes no day: when its next ring isn't the one meant, the calendar holds the reminder
        if (r.at != null && !Moments.rings(r.at, now)) return event(label, r.at);
        final int[] hm = r.at == null ? Commands.time(r.time) : new int[]{r.at.get(Calendar.HOUR_OF_DAY), r.at.get(Calendar.MINUTE)};
        if (hm == null) return null;
        final String when = Commands.clock(hm[0], hm[1]);
        final String day = r.at != null && !Moments.sameDay(r.at, now) ? "tomorrow " : "";
        return new Commands.Command(Glyphs.BELL, "Remind me " + day + "at " + when + ": " + label, "An alarm with that label · Clock",
                new Runnable() {
                    @Override
                    public void run() {
                        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                                .putExtra(AlarmClock.EXTRA_HOUR, hm[0])
                                .putExtra(AlarmClock.EXTRA_MINUTES, hm[1])
                                .putExtra(AlarmClock.EXTRA_MESSAGE, label)
                                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
                        if (start(i)) act.toast("Reminder set for " + (day.length() > 0 ? "tomorrow at " : "") + when, null, null, null);
                    }
                });
    }

    private static String cap(String s) {
        s = s.trim();
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ------------------------------------------------------------------ stopwatch

    private static final Pattern STOPWATCH = Pattern.compile("^(?:start (?:a |the )?)?stop ?watch$");
    private static final Pattern COIN = Pattern.compile("^(?:flip (?:a )?coin|coin flip|heads or tails|toss a coin)$");
    private static final Pattern AMPM = Pattern.compile(".*(?:am|pm|a|p)$");
    private static final Pattern LEAD_HOUR = Pattern.compile("^(\\d{1,2})");

    static Commands.Command stopwatch(String ql) {
        if (!STOPWATCH.matcher(ql).matches()) return null;
        return new Commands.Command(Glyphs.TIMER, "Start the stopwatch", "Clock", new Runnable() {
            @Override
            public void run() {
                // the AOSP Clock (GrapheneOS's too) starts its stopwatch with this; otherwise show timers
                Intent i = new Intent("com.android.deskclock.action.START_STOPWATCH");
                try {
                    HomeActivity.I.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception e) {
                    start(new Intent(AlarmClock.ACTION_SHOW_TIMERS));
                }
            }
        });
    }

    // ------------------------------------------------------------------ switches and settings

    /** keywords, title, subtitle, intent action (alternatives after "|") */
    private static final String[][] SETTINGS = {
        {"wifi|wi-fi|wi fi|wireless", "Wi-Fi", "Turn Wi-Fi on or off", Settings.Panel.ACTION_WIFI},
        {"internet|mobile data|data|cellular", "Internet", "Wi-Fi and mobile data", Settings.Panel.ACTION_INTERNET_CONNECTIVITY},
        {"bluetooth|bt", "Bluetooth", "Turn Bluetooth on or off", Settings.ACTION_BLUETOOTH_SETTINGS},
        {"nfc|tap to pay", "NFC", "Turn NFC on or off", Settings.Panel.ACTION_NFC},
        {"volume|sound|ringer", "Volume", "Sound levels", Settings.Panel.ACTION_VOLUME},
        {"dnd|do not disturb|silent|quiet", "Do Not Disturb", "Turn Do Not Disturb on or off", "android.settings.ZEN_MODE_SETTINGS"},
        {"dark mode|dark theme|light mode|night mode", "Dark theme", "Display settings", "android.settings.DARK_THEME_SETTINGS|" + Settings.ACTION_DISPLAY_SETTINGS},
        {"rotate|rotation|auto rotate|auto-rotate", "Auto-rotate", "Display settings", "android.settings.AUTO_ROTATE_SETTINGS|" + Settings.ACTION_DISPLAY_SETTINGS},
        {"airplane|airplane mode|flight mode|aeroplane", "Airplane mode", "Network settings", Settings.ACTION_AIRPLANE_MODE_SETTINGS},
        {"hotspot|tethering", "Hotspot & tethering", "Share your connection", "android.settings.TETHER_SETTINGS|" + Settings.ACTION_WIRELESS_SETTINGS},
        {"location|gps", "Location", "Turn location on or off", Settings.ACTION_LOCATION_SOURCE_SETTINGS},
    };

    private static final Pattern VERB = Pattern.compile("^(?:turn (?:on |off )?|toggle |open |enable |disable |switch (?:on |off )?)?(.+?)(?: (?:on|off|settings|panel))?$");

    /** "wifi", "turn on bluetooth", "dnd", "storage": straight to that switch or settings screen. */
    static Commands.Command toggleOrSetting(String ql, HomeActivity act) {
        Matcher m = VERB.matcher(ql);
        String key = m.find() ? m.group(1).trim() : ql;
        boolean verb = !key.equals(ql);
        for (String[] s : SETTINGS) {
            for (String k : s[0].split("\\|")) {
                if (!k.equals(key)) continue;
                // plain "bluetooth", "location"... already show in search's Settings section
                if (!verb && s[3].startsWith("android.settings.") && !s[3].contains("THEME") && !s[3].contains("ROTATE")
                        && !s[3].contains("TETHER") && !s[3].contains("ZEN")) continue;
                final String[] actions = s[3].split("\\|");
                return new Commands.Command(Glyphs.SLIDERS, s[1], s[2], new Runnable() {
                    @Override
                    public void run() {
                        for (String a : actions) {
                            try {
                                HomeActivity.I.startActivity(new Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                                return;
                            } catch (Exception ignored) {
                            }
                        }
                        start(new Intent(Settings.ACTION_SETTINGS));
                    }
                });
            }
        }
        return null;
    }

    private static final Pattern APP_INFO = Pattern.compile("^(?:app info|info|uninstall|app settings for) (.+)$");

    /** "app info proton mail": that app's system info page. */
    static Commands.Command appInfo(String ql) {
        Matcher m = APP_INFO.matcher(ql);
        if (!m.find()) return null;
        String name = AppEntry.fold(m.group(1).trim());
        AppEntry best = null;
        for (AppEntry e : LauncherApp.I.apps.all()) {
            String l = AppEntry.fold(e.label);
            if (l.equals(name)) {
                best = e;
                break;
            }
            if (best == null && l.startsWith(name)) best = e;
        }
        if (best == null) return null;
        final AppEntry e = best;
        boolean uninstall = ql.startsWith("uninstall");
        final boolean un = uninstall;
        return new Commands.Command(uninstall ? Glyphs.TRASH : Glyphs.INFO, (uninstall ? "Uninstall " : "App info: ") + e.label,
                uninstall ? "Asks first" : "Permissions, storage, notifications", new Runnable() {
            @Override
            public void run() {
                if (un) LauncherApp.I.apps.uninstall(e);
                else LauncherApp.I.apps.appInfo(e, null);
            }
        });
    }

    // ------------------------------------------------------------------ dates

    private static final Pattern FROM_NOW = Pattern.compile("^(?:in )?(\\d{1,6}) (day|days|week|weeks|month|months|year|years)(?: (from now|from today|later|ago|before today))?$");
    private static final Pattern WHAT_DAY = Pattern.compile("^(?:what day is|what day of the week is|day of|which day is) (.+?)\\??$");

    /** "in 3 weeks", "90 days from today", "100 days ago", "what day is dec 25". */
    static Commands.Command dateMath(String ql) {
        Matcher m = FROM_NOW.matcher(ql);
        if (m.find() && (ql.startsWith("in ") || m.group(3) != null)) {
            int n = Integer.parseInt(m.group(1));
            if (n > 100000) return null;
            String u = m.group(2);
            boolean ago = m.group(3) != null && (m.group(3).equals("ago") || m.group(3).startsWith("before"));
            Calendar c = Calendar.getInstance();
            int field = u.startsWith("day") ? Calendar.DAY_OF_MONTH : u.startsWith("week") ? Calendar.WEEK_OF_YEAR
                    : u.startsWith("month") ? Calendar.MONTH : Calendar.YEAR;
            c.add(field, ago ? -n : n);
            String date = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(c.getTime());
            return new Commands.Command(Glyphs.CLOCK, date, n + " " + u + (ago ? " ago" : " from today"), Commands.copier(date));
        }
        m = WHAT_DAY.matcher(ql);
        if (m.find()) {
            Calendar c = Commands.parseDay(m.group(1).trim());
            if (c == null) return null;
            String date = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(c.getTime());
            return new Commands.Command(Glyphs.CLOCK, date, "Tap to copy", Commands.copier(date));
        }
        return null;
    }

    // ------------------------------------------------------------------ time zones

    private static final Pattern ZONE = Pattern.compile("^(\\d{1,2}(?:[:.]\\d{2})?\\s*(?:am|pm|a|p)?)(?: in| at)?(?: ([a-z .]+?))? (?:in|to) ([a-z .]+)$");

    /** "3pm denver in tokyo", "9am in london": that moment in another city. */
    static Commands.Command zoneConvert(String ql) {
        Matcher m = ZONE.matcher(ql);
        if (!m.find()) return null;
        int[] hm = Commands.time(m.group(1));
        if (hm == null) return null;
        String fromCity = m.group(2) == null ? null : m.group(2).trim();
        String toCity = m.group(3).trim();
        String fromId = fromCity == null || fromCity.isEmpty() ? java.util.TimeZone.getDefault().getID() : Commands.zoneFor(fromCity);
        String toId = Commands.zoneFor(toCity);
        if (fromId == null || toId == null) return null;
        java.util.TimeZone from = java.util.TimeZone.getTimeZone(fromId), to = java.util.TimeZone.getTimeZone(toId);
        Calendar c = Calendar.getInstance(from);
        c.set(Calendar.HOUR_OF_DAY, hm[0]);
        c.set(Calendar.MINUTE, hm[1]);
        c.set(Calendar.SECOND, 0);
        java.text.DateFormat tf = android.text.format.DateFormat.getTimeFormat(LauncherApp.I);
        tf.setTimeZone(from);
        String a = tf.format(c.getTime());
        tf.setTimeZone(to);
        String b = tf.format(c.getTime());
        SimpleDateFormat day = new SimpleDateFormat("EEE", Locale.getDefault());
        day.setTimeZone(to);
        String fromName = fromCity == null || fromCity.isEmpty() ? "here" : cap(fromCity);
        String answer = b + " " + cap(toCity);
        return new Commands.Command(Glyphs.CLOCK, a + " " + fromName + " = " + b + " " + cap(toCity) + " (" + day.format(c.getTime()) + ")",
                "Tap to copy", Commands.copier(answer));
    }

    // ------------------------------------------------------------------ money

    private static final Pattern TIP_A = Pattern.compile("^tip (?:of )?(\\d+(?:\\.\\d+)?)\\s?%? (?:on |of |for )?\\$?(\\d+(?:\\.\\d+)?)$");
    private static final Pattern TIP_B = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s?% tip (?:on |of |for )?\\$?(\\d+(?:\\.\\d+)?)$");
    private static final Pattern TIP_C = Pattern.compile("^tip (?:on |for )?\\$?(\\d+(?:\\.\\d+)?)$");

    /** "tip 20% 64", "18% tip on 52.40", "tip 64" (20%): the tip and the total. */
    static Commands.Command tip(String ql) {
        double pct, bill;
        Matcher m = TIP_A.matcher(ql);
        if (m.find()) {
            pct = Double.parseDouble(m.group(1));
            bill = Double.parseDouble(m.group(2));
        } else if ((m = TIP_B.matcher(ql)).find()) {
            pct = Double.parseDouble(m.group(1));
            bill = Double.parseDouble(m.group(2));
        } else if ((m = TIP_C.matcher(ql)).find()) {
            pct = 20;
            bill = Double.parseDouble(m.group(1));
        } else {
            return null;
        }
        if (pct <= 0 || pct > 100) return null;
        double t = bill * pct / 100;
        String title = "Tip " + money(t) + " · total " + money(bill + t);
        return new Commands.Command(Glyphs.PLUS, title, num(pct) + "% of " + money(bill) + " · tap to copy the total",
                Commands.copier(money(bill + t)));
    }

    private static final Pattern SPLIT = Pattern.compile("^split \\$?(\\d+(?:\\.\\d+)?)(?: (?:by|between|among|in|into))? (\\d{1,4})(?: ways| people)?$|^\\$?(\\d+(?:\\.\\d+)?) split (?:by |between )?(\\d{1,4})(?: ways| people)?$");

    /** "split 120 by 4", "120 split 3 ways": each share. */
    static Commands.Command split(String ql) {
        Matcher m = SPLIT.matcher(ql);
        if (!m.find()) return null;
        double total = Double.parseDouble(m.group(1) != null ? m.group(1) : m.group(3));
        int n = Integer.parseInt(m.group(2) != null ? m.group(2) : m.group(4));
        if (n < 2 || n > 1000) return null;
        String each = money(total / n);
        return new Commands.Command(Glyphs.PLUS, each + " each", money(total) + " split " + n + " ways · tap to copy", Commands.copier(each));
    }

    // ------------------------------------------------------------------ percentages

    private static final Pattern PCT_OF = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s?% of (\\d+(?:\\.\\d+)?)$");
    private static final Pattern WHAT_PCT = Pattern.compile("^(\\d+(?:\\.\\d+)?) (?:is what|is what percent|as a percent|as %|is what %) (?:of )?(\\d+(?:\\.\\d+)?)\\??$|^(\\d+(?:\\.\\d+)?) of (\\d+(?:\\.\\d+)?) (?:as a percent|as %|in percent)$");
    private static final Pattern PCT_WHAT = Pattern.compile("^(\\d+(?:\\.\\d+)?) is (\\d+(?:\\.\\d+)?)\\s?% of what\\??$");
    private static final Pattern PCT_CHANGE = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s?([+-])\\s?(\\d+(?:\\.\\d+)?)\\s?%$");
    private static final Pattern PCT_DIFF = Pattern.compile("^(?:percent change|% change|change) (?:from )?(\\d+(?:\\.\\d+)?) (?:to|->) (\\d+(?:\\.\\d+)?)$");

    /** "15% of 80", "80 is what % of 120", "80 is 20% of what", "50 + 10%", "change from 40 to 50". */
    static Commands.Command percent(String ql) {
        Matcher m = PCT_OF.matcher(ql);
        if (m.find()) {
            double v = Double.parseDouble(m.group(1)) * Double.parseDouble(m.group(2)) / 100;
            return answer(num(v), m.group(1) + "% of " + m.group(2));
        }
        m = WHAT_PCT.matcher(ql);
        if (m.find()) {
            double a = Double.parseDouble(m.group(1) != null ? m.group(1) : m.group(3));
            double b = Double.parseDouble(m.group(2) != null ? m.group(2) : m.group(4));
            if (b == 0) return null;
            return answer(num(a / b * 100) + "%", num(a) + " of " + num(b));
        }
        m = PCT_WHAT.matcher(ql);
        if (m.find()) {
            double p = Double.parseDouble(m.group(2));
            if (p == 0) return null;
            return answer(num(Double.parseDouble(m.group(1)) * 100 / p), m.group(1) + " is " + m.group(2) + "% of it");
        }
        m = PCT_CHANGE.matcher(ql);
        if (m.find()) {
            double base = Double.parseDouble(m.group(1)), p = Double.parseDouble(m.group(3));
            double v = m.group(2).equals("+") ? base * (1 + p / 100) : base * (1 - p / 100);
            return answer(num(v), num(base) + " " + m.group(2) + " " + num(p) + "%");
        }
        m = PCT_DIFF.matcher(ql);
        if (m.find()) {
            double a = Double.parseDouble(m.group(1)), b = Double.parseDouble(m.group(2));
            if (a == 0) return null;
            double v = (b - a) / a * 100;
            return answer((v >= 0 ? "+" : "") + num(v) + "%", "From " + num(a) + " to " + num(b));
        }
        return null;
    }

    private static Commands.Command answer(String value, String sub) {
        return new Commands.Command(Glyphs.PLUS, "= " + value, sub + " · tap to copy", Commands.copier(value));
    }

    // ------------------------------------------------------------------ random

    private static final Pattern DICE = Pattern.compile("^roll (?:a )?(?:(\\d{0,3})d(\\d{1,4})|die|dice|a die)$");
    private static final Pattern RANGE = Pattern.compile("^(?:random|random number|pick a number|rand)(?: (?:between|from))? (-?\\d{1,9})\\s?(?:-|to|and)\\s?(-?\\d{1,9})$");
    private static final Pattern PICK = Pattern.compile("^(?:pick|choose|decide)(?: between| from)? (.+)$");

    /** "flip a coin", "roll d20", "roll 2d6", "random 1-100", "pick pizza or tacos". */
    static Commands.Command random(String ql) {
        if (COIN.matcher(ql).matches()) {
            String r = RNG.nextBoolean() ? "Heads" : "Tails";
            return new Commands.Command(Glyphs.REFRESH, r, "Coin flip · type it again for another", Commands.copier(r));
        }
        Matcher m = DICE.matcher(ql);
        if (m.find()) {
            int count = m.group(1) == null || m.group(1).isEmpty() ? 1 : Integer.parseInt(m.group(1));
            int sides = m.group(2) == null ? 6 : Integer.parseInt(m.group(2));
            if (count < 1 || count > 50 || sides < 2 || sides > 1000) return null;
            int total = 0;
            StringBuilder each = new StringBuilder();
            for (int i = 0; i < count; i++) {
                int v = 1 + RNG.nextInt(sides);
                total += v;
                if (i > 0) each.append(" + ");
                each.append(v);
            }
            String sub = count > 1 ? each + " · " + count + "d" + sides : "d" + sides;
            return new Commands.Command(Glyphs.REFRESH, "Rolled " + total, sub, Commands.copier(String.valueOf(total)));
        }
        m = RANGE.matcher(ql);
        if (m.find()) {
            long a = Long.parseLong(m.group(1)), b = Long.parseLong(m.group(2));
            long lo = Math.min(a, b), hi = Math.max(a, b);
            if (hi - lo >= Integer.MAX_VALUE) return null;
            long v = lo + RNG.nextInt((int) (hi - lo + 1));
            return new Commands.Command(Glyphs.REFRESH, String.valueOf(v), "Random number from " + lo + " to " + hi, Commands.copier(String.valueOf(v)));
        }
        m = PICK.matcher(ql);
        if (m.find()) {
            String[] opts = m.group(1).split("\\s*(?:,|\\bor\\b)\\s*");
            List<String> real = new ArrayList<String>();
            for (String o : opts) if (o.trim().length() > 0) real.add(o.trim());
            if (real.size() < 2) return null;
            String r = cap(real.get(RNG.nextInt(real.size())));
            return new Commands.Command(Glyphs.REFRESH, r, "Picked from " + real.size() + " · type it again for another", Commands.copier(r));
        }
        return null;
    }

    // ------------------------------------------------------------------ calendar events

    private static final String PROTON_CALENDAR = "me.proton.android.calendar";
    private static final Pattern WEEKDAY = Pattern.compile("(?:mon|tue|wed|thu|fri|sat|sun)[a-z]*", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENT = Pattern.compile(
            "^(?:(?:add |new )?event:? )?(.+?)\\s+(?:on\\s+)?(today|tomorrow|tmrw|mon(?:day)?|tue(?:s|sday)?|wed(?:nesday)?|thu(?:rs|rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?|[a-z]{3,9}\\.? \\d{1,2}(?:,? \\d{4})?|\\d{1,2}/\\d{1,2}(?:/(?:\\d{4}|\\d{2}))?)\\s+(?:at\\s+)?(\\d{1,2}(?:[:.]\\d{2})?\\s*(?:am|pm|a|p)?)$",
            Pattern.CASE_INSENSITIVE);

    /**
     * "lunch with Sam fri 12:30", "dentist tomorrow at 2pm", "event standup mon 9am": a new event,
     * filled in and ready to save in your calendar app (Proton Calendar when it can take it).
     */
    static Commands.Command event(String q) {
        Matcher m = EVENT.matcher(q.trim());
        if (!m.find()) return null;
        final String title = cap(m.group(1));
        if (title.length() < 2) return null;
        Calendar day = Commands.parseDay(m.group(2).toLowerCase(Locale.ROOT));
        int[] hm = eventTime(m.group(3));
        if (day == null || hm == null) return null;
        day.set(Calendar.HOUR_OF_DAY, hm[0]);
        day.set(Calendar.MINUTE, hm[1]);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        // a weekday whose time has gone by today means next week's
        if (WEEKDAY.matcher(m.group(2)).matches() && day.getTimeInMillis() < System.currentTimeMillis()) day.add(Calendar.DAY_OF_MONTH, 7);
        return event(title, day);
    }

    /** A new event at that moment, filled in and ready to save. */
    static Commands.Command event(final String title, Calendar day) {
        final long begin = day.getTimeInMillis();
        String when = new SimpleDateFormat(day.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR) ? "EEE MMM d" : "EEE MMM d, yyyy", Locale.getDefault()).format(day.getTime()) + ", "
                + android.text.format.DateFormat.getTimeFormat(LauncherApp.I).format(day.getTime());
        final boolean proton = installed(PROTON_CALENDAR);
        return new Commands.Command(Glyphs.PLUS, "New event: " + title, when + (proton ? " · Proton Calendar" : " · your calendar"),
                new Runnable() {
                    @Override
                    public void run() {
                        Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                                .putExtra(CalendarContract.Events.TITLE, title)
                                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 3600000L)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        if (proton) {
                            Intent p = new Intent(i).setPackage(PROTON_CALENDAR);
                            try {
                                HomeActivity.I.startActivity(p);
                                return;
                            } catch (Exception ignored) {
                                // this Proton Calendar version can't take new events from other apps
                            }
                        }
                        try {
                            HomeActivity.I.startActivity(i);
                        } catch (Exception e) {
                            HomeActivity.I.toast(proton ? "Proton Calendar can’t take new events from other apps yet" : "No calendar app can add events",
                                    null, null, null);
                        }
                    }
                });
    }

    /** An event's time: without am/pm, 1 to 7 means the afternoon or evening ("lunch fri 12:30" is midday). */
    private static int[] eventTime(String t) {
        String tl = t.trim().toLowerCase(Locale.ROOT);
        boolean ampm = AMPM.matcher(tl).matches();
        int[] hm = Commands.time(tl);
        if (hm == null || ampm) return hm;
        Matcher m = LEAD_HOUR.matcher(tl);
        if (!m.find()) return hm;
        int h = Integer.parseInt(m.group(1));
        if (h > 12) return hm;
        int min = hm[1];
        if (h >= 1 && h <= 7) h += 12;
        if (h == 24) h = 12;
        return new int[]{h % 24, min};
    }

    private static boolean installed(String pkg) {
        try {
            LauncherApp.I.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
