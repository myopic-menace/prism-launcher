package app.personal.launcher;

import android.content.Intent;
import android.net.Uri;
import android.provider.CalendarContract;
import android.text.format.DateFormat;
import app.personal.launcher.Commands;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
final class Answers {
    private static final String PROTON_CALENDAR = "me.proton.android.calendar";
    private static final Random RNG = new Random();
    private static final Pattern BANG = Pattern.compile("^!([a-z]+)\\s+(.+)$", 2);
    private static final String[][] SITES = {new String[]{"w", "Wikipedia", "https://en.wikipedia.org/w/index.php?search="}, new String[]{"m", "Maps", "geo:0,0?q="}, new String[]{"yt", "YouTube", "https://www.youtube.com/results?search_query="}, new String[]{"gh", "GitHub", "https://github.com/search?q="}, new String[]{"r", "Reddit", "https://www.reddit.com/search/?q="}, new String[]{"d", "DuckDuckGo", "https://duckduckgo.com/?q="}, new String[]{"i", "Images", "https://duckduckgo.com/?ia=images&iax=images&q="}, new String[]{"a", "Amazon", "https://www.amazon.com/s?k="}, new String[]{"def", "a dictionary", "https://en.wiktionary.org/w/index.php?search="}};
    private static final Pattern REMIND_AT = Pattern.compile("^remind me (?:to )?(.+) (?:at|by) (.+)$", 2);
    private static final Pattern REMIND_IN = Pattern.compile("^remind me (?:to )?(.+) in (.+)$", 2);
    private static final Pattern REMIND_IN_FIRST = Pattern.compile("^remind me in (.+?) to (.+)$", 2);
    private static final Pattern STOPWATCH = Pattern.compile("^(?:start (?:a |the )?)?stop ?watch$");
    private static final Pattern COIN = Pattern.compile("^(?:flip (?:a )?coin|coin flip|heads or tails|toss a coin)$");
    private static final Pattern AMPM = Pattern.compile(".*(?:am|pm|a|p)$");
    private static final Pattern LEAD_HOUR = Pattern.compile("^(\\d{1,2})");
    private static final String[][] SETTINGS = {new String[]{"wifi|wi-fi|wi fi|wireless", "Wi-Fi", "Turn Wi-Fi on or off", "android.settings.panel.action.WIFI"}, new String[]{"internet|mobile data|data|cellular", "Internet", "Wi-Fi and mobile data", "android.settings.panel.action.INTERNET_CONNECTIVITY"}, new String[]{"bluetooth|bt", "Bluetooth", "Turn Bluetooth on or off", "android.settings.BLUETOOTH_SETTINGS"}, new String[]{"nfc|tap to pay", "NFC", "Turn NFC on or off", "android.settings.panel.action.NFC"}, new String[]{"volume|sound|ringer", "Volume", "Sound levels", "android.settings.panel.action.VOLUME"}, new String[]{"dnd|do not disturb|silent|quiet", "Do Not Disturb", "Turn Do Not Disturb on or off", "android.settings.ZEN_MODE_SETTINGS"}, new String[]{"dark mode|dark theme|light mode|night mode", "Dark theme", "Display settings", "android.settings.DARK_THEME_SETTINGS|android.settings.DISPLAY_SETTINGS"}, new String[]{"rotate|rotation|auto rotate|auto-rotate", "Auto-rotate", "Display settings", "android.settings.AUTO_ROTATE_SETTINGS|android.settings.DISPLAY_SETTINGS"}, new String[]{"airplane|airplane mode|flight mode|aeroplane", "Airplane mode", "Network settings", "android.settings.AIRPLANE_MODE_SETTINGS"}, new String[]{"hotspot|tethering", "Hotspot & tethering", "Share your connection", "android.settings.TETHER_SETTINGS|android.settings.WIRELESS_SETTINGS"}, new String[]{"location|gps", "Location", "Turn location on or off", "android.settings.LOCATION_SOURCE_SETTINGS"}};
    private static final Pattern VERB = Pattern.compile("^(?:turn (?:on |off )?|toggle |open |enable |disable |switch (?:on |off )?)?(.+?)(?: (?:on|off|settings|panel))?$");
    private static final Pattern APP_INFO = Pattern.compile("^(?:app info|info|uninstall|app settings for) (.+)$");
    private static final Pattern FROM_NOW = Pattern.compile("^(?:in )?(\\d{1,6}) (day|days|week|weeks|month|months|year|years)(?: (from now|from today|later|ago|before today))?$");
    private static final Pattern WHAT_DAY = Pattern.compile("^(?:what day is|what day of the week is|day of|which day is) (.+?)\\??$");
    private static final Pattern ZONE = Pattern.compile("^(\\d{1,2}(?:[:.]\\d{2})?\\s*(?:am|pm|a|p)?)(?: in| at)?(?: ([a-z .]+?))? (?:in|to) ([a-z .]+)$");
    private static final Pattern TIP_A = Pattern.compile("^tip (?:of )?(\\d+(?:\\.\\d+)?)\\s?%? (?:on |of |for )?\\$?(\\d+(?:\\.\\d+)?)$");
    private static final Pattern TIP_B = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s?% tip (?:on |of |for )?\\$?(\\d+(?:\\.\\d+)?)$");
    private static final Pattern TIP_C = Pattern.compile("^tip (?:on |for )?\\$?(\\d+(?:\\.\\d+)?)$");
    private static final Pattern SPLIT = Pattern.compile("^split \\$?(\\d+(?:\\.\\d+)?)(?: (?:by|between|among|in|into))? (\\d{1,4})(?: ways| people)?$|^\\$?(\\d+(?:\\.\\d+)?) split (?:by |between )?(\\d{1,4})(?: ways| people)?$");
    private static final Pattern PCT_OF = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s?% of (\\d+(?:\\.\\d+)?)$");
    private static final Pattern WHAT_PCT = Pattern.compile("^(\\d+(?:\\.\\d+)?) (?:is what|is what percent|as a percent|as %|is what %) (?:of )?(\\d+(?:\\.\\d+)?)\\??$|^(\\d+(?:\\.\\d+)?) of (\\d+(?:\\.\\d+)?) (?:as a percent|as %|in percent)$");
    private static final Pattern PCT_WHAT = Pattern.compile("^(\\d+(?:\\.\\d+)?) is (\\d+(?:\\.\\d+)?)\\s?% of what\\??$");
    private static final Pattern PCT_CHANGE = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s?([+-])\\s?(\\d+(?:\\.\\d+)?)\\s?%$");
    private static final Pattern PCT_DIFF = Pattern.compile("^(?:percent change|% change|change) (?:from )?(\\d+(?:\\.\\d+)?) (?:to|->) (\\d+(?:\\.\\d+)?)$");
    private static final Pattern DICE = Pattern.compile("^roll (?:a )?(?:(\\d{0,3})d(\\d{1,4})|die|dice|a die)$");
    private static final Pattern RANGE = Pattern.compile("^(?:random|random number|pick a number|rand)(?: (?:between|from))? (-?\\d{1,9})\\s?(?:-|to|and)\\s?(-?\\d{1,9})$");
    private static final Pattern PICK = Pattern.compile("^(?:pick|choose|decide)(?: between| from)? (.+)$");
    private static final Pattern EVENT = Pattern.compile("^(?:(?:add |new )?event:? )?(.+?)\\s+(?:on\\s+)?(today|tomorrow|tmrw|mon(?:day)?|tue(?:s|sday)?|wed(?:nesday)?|thu(?:rs|rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?|[a-z]{3,9}\\.? \\d{1,2}|\\d{1,2}/\\d{1,2})\\s+(?:at\\s+)?(\\d{1,2}(?:[:.]\\d{2})?\\s*(?:am|pm|a|p)?)$", 2);

    private Answers() {
    }

    private static Commands.Command answer(String str, String str2) {
        return new Commands.Command(7, "= " + str, str2 + " · tap to copy", Commands.copier(str));
    }

    static Commands.Command appInfo(String str) {
        final AppEntry appEntry;
        Commands.Command command = null;
        Matcher matcher = APP_INFO.matcher(str);
        if (matcher.find()) {
            String fold = AppEntry.fold(matcher.group(1).trim());
            Iterator<AppEntry> it = LauncherApp.I.apps.all().iterator();
            AppEntry appEntry2 = null;
            while (true) {
                if (!it.hasNext()) {
                    appEntry = appEntry2;
                    break;
                }
                AppEntry next = it.next();
                String fold2 = AppEntry.fold(next.label);
                if (fold2.equals(fold)) {
                    appEntry = next;
                    break;
                }
                if (appEntry2 != null || !fold2.startsWith(fold)) {
                    next = appEntry2;
                }
                appEntry2 = next;
            }
            if (appEntry != null) {
                final boolean startsWith = str.startsWith("uninstall");
                command = new Commands.Command(startsWith ? 12 : 29, (startsWith ? "Uninstall " : "App info: ") + appEntry.label, startsWith ? "Asks first" : "Permissions, storage, notifications", new Runnable() { // from class: app.personal.launcher.Answers.6
                    @Override // java.lang.Runnable
                    public void run() {
                        if (startsWith) {
                            LauncherApp.I.apps.uninstall(appEntry);
                        } else {
                            LauncherApp.I.apps.appInfo(appEntry, null);
                        }
                    }
                });
            }
        }
        return command;
    }

    static Commands.Command bang(String str) {
        Matcher matcher = BANG.matcher(str);
        if (!matcher.find()) {
            return null;
        }
        String lowerCase = matcher.group(1).toLowerCase(Locale.ROOT);
        String trim = matcher.group(2).trim();
        for (String[] strArr : SITES) {
            if (strArr[0].equals(lowerCase)) {
                return new Commands.Command(9, "Search " + strArr[1] + " for “" + trim + "”", "!" + strArr[0], opener(new Intent("android.intent.action.VIEW", Uri.parse(strArr[2] + Uri.encode(trim)))));
            }
        }
        return null;
    }

    private static String cap(String str) {
        String trim = str.trim();
        return trim.isEmpty() ? trim : Character.toUpperCase(trim.charAt(0)) + trim.substring(1);
    }

    static Commands.Command dateMath(String str) {
        Calendar parseDay;
        int i = 3;
        Matcher matcher = FROM_NOW.matcher(str);
        if (!matcher.find() || (!str.startsWith("in ") && matcher.group(3) == null)) {
            Matcher matcher2 = WHAT_DAY.matcher(str);
            if (!matcher2.find() || (parseDay = Commands.parseDay(matcher2.group(1).trim())) == null) {
                return null;
            }
            String format = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(parseDay.getTime());
            return new Commands.Command(31, format, "Tap to copy", Commands.copier(format));
        }
        int parseInt = Integer.parseInt(matcher.group(1));
        if (parseInt > 100000) {
            return null;
        }
        String group = matcher.group(2);
        boolean z = matcher.group(3) != null && (matcher.group(3).equals("ago") || matcher.group(3).startsWith("before"));
        Calendar calendar = Calendar.getInstance();
        if (group.startsWith("day")) {
            i = 5;
        } else if (!group.startsWith("week")) {
            i = group.startsWith("month") ? 2 : 1;
        }
        calendar.add(i, z ? -parseInt : parseInt);
        String format2 = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(calendar.getTime());
        return new Commands.Command(31, format2, parseInt + " " + group + (z ? " ago" : " from today"), Commands.copier(format2));
    }

    static Commands.Command event(String str) {
        Matcher matcher = EVENT.matcher(str.trim());
        if (!matcher.find()) {
            return null;
        }
        final String cap = cap(matcher.group(1));
        if (cap.length() < 2) {
            return null;
        }
        Calendar parseDay = Commands.parseDay(matcher.group(2).toLowerCase(Locale.ROOT));
        int[] eventTime = eventTime(matcher.group(3));
        if (parseDay == null || eventTime == null) {
            return null;
        }
        parseDay.set(11, eventTime[0]);
        parseDay.set(12, eventTime[1]);
        parseDay.set(13, 0);
        parseDay.set(14, 0);
        final long timeInMillis = parseDay.getTimeInMillis();
        String str2 = new SimpleDateFormat("EEE MMM d", Locale.getDefault()).format(parseDay.getTime()) + ", " + DateFormat.getTimeFormat(LauncherApp.I).format(parseDay.getTime());
        final boolean installed = installed(PROTON_CALENDAR);
        return new Commands.Command(7, "New event: " + cap, str2 + (installed ? " · Proton Calendar" : " · your calendar"), new Runnable() { // from class: app.personal.launcher.Answers.7
            @Override // java.lang.Runnable
            public void run() {
                Intent addFlags = new Intent("android.intent.action.INSERT", CalendarContract.Events.CONTENT_URI).putExtra("title", cap).putExtra("beginTime", timeInMillis).putExtra("endTime", timeInMillis + 3600000).addFlags(268435456);
                if (installed) {
                    try {
                        HomeActivity.I.startActivity(new Intent(addFlags).setPackage(Answers.PROTON_CALENDAR));
                        return;
                    } catch (Exception e) {
                    }
                }
                try {
                    HomeActivity.I.startActivity(addFlags);
                } catch (Exception e2) {
                    HomeActivity.I.toast(installed ? "Proton Calendar can't take new events from other apps yet" : "No calendar app can add events", null, null, null);
                }
            }
        });
    }

    private static int[] eventTime(String str) {
        int parseInt;
        String lowerCase = str.trim().toLowerCase(Locale.ROOT);
        boolean matches = AMPM.matcher(lowerCase).matches();
        int[] time = Commands.time(lowerCase);
        if (time == null || matches) {
            return time;
        }
        Matcher matcher = LEAD_HOUR.matcher(lowerCase);
        if (matcher.find() && (parseInt = Integer.parseInt(matcher.group(1))) <= 12) {
            int i = time[1];
            int i2 = (parseInt < 1 || parseInt > 7) ? parseInt : parseInt + 12;
            return new int[]{(i2 != 24 ? i2 : 12) % 24, i};
        }
        return time;
    }

    private static boolean installed(String str) {
        try {
            LauncherApp.I.getPackageManager().getPackageInfo(str, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String money(double d) {
        return String.format(Locale.getDefault(), "%,.2f", Double.valueOf(d));
    }

    private static String num(double d) {
        return Math.abs(d - Math.rint(d)) < 1.0E-9d ? String.format(Locale.US, "%,.0f", Double.valueOf(d)) : String.format(Locale.US, "%,.2f", Double.valueOf(d)).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static Runnable opener(final Intent intent) {
        return new Runnable() { // from class: app.personal.launcher.Answers.1
            @Override // java.lang.Runnable
            public void run() {
                Answers.start(intent);
            }
        };
    }

    static List<Commands.Command> parse(String str, HomeActivity homeActivity) {
        ArrayList arrayList = new ArrayList();
        try {
            parse(str, homeActivity, arrayList);
        } catch (RuntimeException e) {
        }
        return arrayList;
    }

    private static void parse(String str, HomeActivity homeActivity, List<Commands.Command> list) {
        String trim = str.trim();
        String lowerCase = trim.toLowerCase(Locale.ROOT);
        Commands.Command bang = bang(trim);
        if (bang != null) {
            list.add(bang);
            return;
        }
        Commands.Command reminder = reminder(trim, homeActivity);
        if (reminder != null) {
            list.add(reminder);
        }
        Commands.Command stopwatch = stopwatch(lowerCase);
        if (stopwatch != null) {
            list.add(stopwatch);
        }
        Commands.Command command = toggleOrSetting(lowerCase, homeActivity);
        if (command != null) {
            list.add(command);
        }
        Commands.Command appInfo = appInfo(lowerCase);
        if (appInfo != null) {
            list.add(appInfo);
        }
        Commands.Command dateMath = dateMath(lowerCase);
        if (dateMath != null) {
            list.add(dateMath);
        }
        Commands.Command zoneConvert = zoneConvert(lowerCase);
        if (zoneConvert != null) {
            list.add(zoneConvert);
        }
        Commands.Command tip = tip(lowerCase);
        if (tip != null) {
            list.add(tip);
        }
        Commands.Command split = split(lowerCase);
        if (split != null) {
            list.add(split);
        }
        Commands.Command percent = percent(lowerCase);
        if (percent != null) {
            list.add(percent);
        }
        Commands.Command random = random(lowerCase);
        if (random != null) {
            list.add(random);
        }
        Commands.Command event = event(trim);
        if (event != null) {
            list.add(event);
        }
    }

    static Commands.Command percent(String str) {
        Matcher matcher = PCT_OF.matcher(str);
        if (matcher.find()) {
            return answer(num((Double.parseDouble(matcher.group(1)) * Double.parseDouble(matcher.group(2))) / 100.0d), matcher.group(1) + "% of " + matcher.group(2));
        }
        Matcher matcher2 = WHAT_PCT.matcher(str);
        if (matcher2.find()) {
            double parseDouble = Double.parseDouble(matcher2.group(1) != null ? matcher2.group(1) : matcher2.group(3));
            double parseDouble2 = Double.parseDouble(matcher2.group(2) != null ? matcher2.group(2) : matcher2.group(4));
            if (parseDouble2 == 0.0d) {
                return null;
            }
            return answer(num((parseDouble / parseDouble2) * 100.0d) + "%", num(parseDouble) + " of " + num(parseDouble2));
        }
        Matcher matcher3 = PCT_WHAT.matcher(str);
        if (matcher3.find()) {
            double parseDouble3 = Double.parseDouble(matcher3.group(2));
            if (parseDouble3 == 0.0d) {
                return null;
            }
            return answer(num((Double.parseDouble(matcher3.group(1)) * 100.0d) / parseDouble3), matcher3.group(1) + " is " + matcher3.group(2) + "% of it");
        }
        Matcher matcher4 = PCT_CHANGE.matcher(str);
        if (matcher4.find()) {
            double parseDouble4 = Double.parseDouble(matcher4.group(1));
            double parseDouble5 = Double.parseDouble(matcher4.group(3));
            return answer(num(matcher4.group(2).equals("+") ? (1.0d + (parseDouble5 / 100.0d)) * parseDouble4 : (1.0d - (parseDouble5 / 100.0d)) * parseDouble4), num(parseDouble4) + " " + matcher4.group(2) + " " + num(parseDouble5) + "%");
        }
        Matcher matcher5 = PCT_DIFF.matcher(str);
        if (!matcher5.find()) {
            return null;
        }
        double parseDouble6 = Double.parseDouble(matcher5.group(1));
        double parseDouble7 = Double.parseDouble(matcher5.group(2));
        if (parseDouble6 == 0.0d) {
            return null;
        }
        double d = ((parseDouble7 - parseDouble6) / parseDouble6) * 100.0d;
        return answer((d >= 0.0d ? "+" : "") + num(d) + "%", "From " + num(parseDouble6) + " to " + num(parseDouble7));
    }

    static Commands.Command random(String str) {
        if (COIN.matcher(str).matches()) {
            String str2 = RNG.nextBoolean() ? "Heads" : "Tails";
            return new Commands.Command(3, str2, "Coin flip · type it again for another", Commands.copier(str2));
        }
        Matcher matcher = DICE.matcher(str);
        if (matcher.find()) {
            int parseInt = (matcher.group(1) == null || matcher.group(1).isEmpty()) ? 1 : Integer.parseInt(matcher.group(1));
            int parseInt2 = matcher.group(2) == null ? 6 : Integer.parseInt(matcher.group(2));
            if (parseInt < 1 || parseInt > 50 || parseInt2 < 2 || parseInt2 > 1000) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            int i = 0;
            for (int i2 = 0; i2 < parseInt; i2++) {
                int nextInt = RNG.nextInt(parseInt2) + 1;
                i += nextInt;
                if (i2 > 0) {
                    sb.append(" + ");
                }
                sb.append(nextInt);
            }
            return new Commands.Command(3, "Rolled " + i, parseInt > 1 ? ((Object) sb) + " · " + parseInt + "d" + parseInt2 : "d" + parseInt2, Commands.copier(String.valueOf(i)));
        }
        Matcher matcher2 = RANGE.matcher(str);
        if (matcher2.find()) {
            long parseLong = Long.parseLong(matcher2.group(1));
            long parseLong2 = Long.parseLong(matcher2.group(2));
            long min = Math.min(parseLong, parseLong2);
            long max = Math.max(parseLong, parseLong2);
            if (max - min >= 2147483647L) {
                return null;
            }
            long nextInt2 = min + RNG.nextInt((int) ((max - min) + 1));
            return new Commands.Command(3, String.valueOf(nextInt2), "Random number from " + min + " to " + max, Commands.copier(String.valueOf(nextInt2)));
        }
        Matcher matcher3 = PICK.matcher(str);
        if (!matcher3.find()) {
            return null;
        }
        String[] split = matcher3.group(1).split("\\s*(?:,|\\bor\\b)\\s*");
        ArrayList arrayList = new ArrayList();
        for (String str3 : split) {
            if (str3.trim().length() > 0) {
                arrayList.add(str3.trim());
            }
        }
        if (arrayList.size() < 2) {
            return null;
        }
        String cap = cap((String) arrayList.get(RNG.nextInt(arrayList.size())));
        return new Commands.Command(3, cap, "Picked from " + arrayList.size() + " · type it again for another", Commands.copier(cap));
    }

    static Commands.Command reminder(String str, final HomeActivity homeActivity) {
        String str2;
        String str3;
        final int[] time;
        final int duration;
        if (!str.toLowerCase(Locale.ROOT).startsWith("remind me")) {
            return null;
        }
        Matcher matcher = REMIND_IN_FIRST.matcher(str);
        if (matcher.find()) {
            str2 = matcher.group(1);
            str3 = matcher.group(2);
        } else {
            str2 = null;
            str3 = null;
        }
        if (str3 == null) {
            Matcher matcher2 = REMIND_IN.matcher(str);
            if (matcher2.find()) {
                str3 = matcher2.group(1);
                str2 = matcher2.group(2);
            }
        }
        if (str3 != null && str2 != null && (duration = Commands.duration(str2.toLowerCase(Locale.ROOT))) > 0) {
            final String cap = cap(str3);
            return new Commands.Command(38, "Remind me in " + Commands.describe(duration) + ": " + cap, "A labelled timer · Clock", new Runnable() { // from class: app.personal.launcher.Answers.2
                @Override // java.lang.Runnable
                public void run() {
                    if (Answers.start(new Intent("android.intent.action.SET_TIMER").putExtra("android.intent.extra.alarm.LENGTH", duration).putExtra("android.intent.extra.alarm.MESSAGE", cap).putExtra("android.intent.extra.alarm.SKIP_UI", true))) {
                        homeActivity.toast("Reminder in " + Commands.describe(duration), null, null, null);
                    }
                }
            });
        }
        Matcher matcher3 = REMIND_AT.matcher(str);
        if (!matcher3.find() || (time = Commands.time(matcher3.group(2))) == null) {
            return null;
        }
        final String cap2 = cap(matcher3.group(1));
        final String clock = Commands.clock(time[0], time[1]);
        return new Commands.Command(22, "Remind me at " + clock + ": " + cap2, "An alarm with that label · Clock", new Runnable() { // from class: app.personal.launcher.Answers.3
            @Override // java.lang.Runnable
            public void run() {
                if (Answers.start(new Intent("android.intent.action.SET_ALARM").putExtra("android.intent.extra.alarm.HOUR", time[0]).putExtra("android.intent.extra.alarm.MINUTES", time[1]).putExtra("android.intent.extra.alarm.MESSAGE", cap2).putExtra("android.intent.extra.alarm.SKIP_UI", true))) {
                    homeActivity.toast("Reminder set for " + clock, null, null, null);
                }
            }
        });
    }

    static Commands.Command split(String str) {
        Matcher matcher = SPLIT.matcher(str);
        if (!matcher.find()) {
            return null;
        }
        double parseDouble = Double.parseDouble(matcher.group(1) != null ? matcher.group(1) : matcher.group(3));
        int parseInt = Integer.parseInt(matcher.group(2) != null ? matcher.group(2) : matcher.group(4));
        if (parseInt < 2 || parseInt > 1000) {
            return null;
        }
        String money = money(parseDouble / parseInt);
        return new Commands.Command(7, money + " each", money(parseDouble) + " split " + parseInt + " ways · tap to copy", Commands.copier(money));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean start(Intent intent) {
        return Commands.start(intent.addFlags(268435456));
    }

    static Commands.Command stopwatch(String str) {
        if (STOPWATCH.matcher(str).matches()) {
            return new Commands.Command(38, "Start the stopwatch", "Clock", new Runnable() { // from class: app.personal.launcher.Answers.4
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        HomeActivity.I.startActivity(new Intent("com.android.deskclock.action.START_STOPWATCH").addFlags(268435456));
                    } catch (Exception e) {
                        Answers.start(new Intent("android.intent.action.SHOW_TIMERS"));
                    }
                }
            });
        }
        return null;
    }

    static Commands.Command tip(String str) {
        double d;
        double parseDouble;
        Matcher matcher = TIP_A.matcher(str);
        if (matcher.find()) {
            d = Double.parseDouble(matcher.group(1));
            parseDouble = Double.parseDouble(matcher.group(2));
        } else {
            Matcher matcher2 = TIP_B.matcher(str);
            if (matcher2.find()) {
                d = Double.parseDouble(matcher2.group(1));
                parseDouble = Double.parseDouble(matcher2.group(2));
            } else {
                Matcher matcher3 = TIP_C.matcher(str);
                if (!matcher3.find()) {
                    return null;
                }
                d = 20.0d;
                parseDouble = Double.parseDouble(matcher3.group(1));
            }
        }
        if (d <= 0.0d || d > 100.0d) {
            return null;
        }
        double d2 = (parseDouble * d) / 100.0d;
        return new Commands.Command(7, "Tip " + money(d2) + " · total " + money(parseDouble + d2), num(d) + "% of " + money(parseDouble) + " · tap to copy the total", Commands.copier(money(parseDouble + d2)));
    }

    static Commands.Command toggleOrSetting(String str, HomeActivity homeActivity) {
        Matcher matcher = VERB.matcher(str);
        String trim = matcher.find() ? matcher.group(1).trim() : str;
        boolean z = !trim.equals(str);
        for (String[] strArr : SETTINGS) {
            for (String str2 : strArr[0].split("\\|")) {
                if (str2.equals(trim) && (z || !strArr[3].startsWith("android.settings.") || strArr[3].contains("THEME") || strArr[3].contains("ROTATE") || strArr[3].contains("TETHER") || strArr[3].contains("ZEN"))) {
                    final String[] split = strArr[3].split("\\|");
                    return new Commands.Command(8, strArr[1], strArr[2], new Runnable() { // from class: app.personal.launcher.Answers.5
                        @Override // java.lang.Runnable
                        public void run() {
                            for (String str3 : split) {
                                try {
                                    HomeActivity.I.startActivity(new Intent(str3).addFlags(268435456));
                                    return;
                                } catch (Exception e) {
                                }
                            }
                            Answers.start(new Intent("android.settings.SETTINGS"));
                        }
                    });
                }
            }
        }
        return null;
    }

    static Commands.Command zoneConvert(String str) {
        int[] time;
        Matcher matcher = ZONE.matcher(str);
        if (!matcher.find() || (time = Commands.time(matcher.group(1))) == null) {
            return null;
        }
        String trim = matcher.group(2) == null ? null : matcher.group(2).trim();
        String trim2 = matcher.group(3).trim();
        String id = (trim == null || trim.isEmpty()) ? TimeZone.getDefault().getID() : Commands.zoneFor(trim);
        String zoneFor = Commands.zoneFor(trim2);
        if (id == null || zoneFor == null) {
            return null;
        }
        TimeZone timeZone = TimeZone.getTimeZone(id);
        TimeZone timeZone2 = TimeZone.getTimeZone(zoneFor);
        Calendar calendar = Calendar.getInstance(timeZone);
        calendar.set(11, time[0]);
        calendar.set(12, time[1]);
        calendar.set(13, 0);
        java.text.DateFormat timeFormat = DateFormat.getTimeFormat(LauncherApp.I);
        timeFormat.setTimeZone(timeZone);
        String format = timeFormat.format(calendar.getTime());
        timeFormat.setTimeZone(timeZone2);
        String format2 = timeFormat.format(calendar.getTime());
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("EEE", Locale.getDefault());
        simpleDateFormat.setTimeZone(timeZone2);
        return new Commands.Command(31, format + " " + ((trim == null || trim.isEmpty()) ? "here" : cap(trim)) + " = " + format2 + " " + cap(trim2) + " (" + simpleDateFormat.format(calendar.getTime()) + ")", "Tap to copy", Commands.copier(format2 + " " + cap(trim2)));
    }
}
