package app.personal.launcher;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
final class Commands {
    private static final Pattern BATTERY;
    private static final String[][] CITY;
    private static final Pattern CONVERT;
    private static final Pattern DAYS_UNTIL;
    private static final String[] MONTHS;
    private static final Pattern TIME_IN;
    private static final String[] WEEKDAYS;
    private static final Pattern DAY_DATE = Pattern.compile("^([a-z]+)\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?$|^(\\d{1,2})(?:st|nd|rd|th)?\\s+([a-z]+)(?:,? (\\d{4}))?$|^(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?$");
    private static final Pattern COUNTDOWN_DATE = Pattern.compile("^([a-z]+)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?$|^(\\d{1,2})(?:st|nd|rd|th)?\\s+([a-z]+)$|^(\\d{1,2})/(\\d{1,2})$");
    private static final Pattern TIMER_A = Pattern.compile("^(?:set (?:a )?|start (?:a )?)?timer(?: for)? (.+)$", 2);
    private static final Pattern BARE_TIMER = Pattern.compile("^(?:set (?:a )?|start (?:a )?)?timers?$", 2);
    private static final Pattern TIMER_B = Pattern.compile("^(.+?) timer$", 2);
    private static final Pattern PART = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)?(?![a-z])");
    private static final Pattern ALARM = Pattern.compile("^(?:set (?:an )?)?alarm(?: for| at)? (.+)$|^wake me(?: up)?(?: at)? (.+)$", 2);
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})(?:[:.](\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?|a|p)?$");
    private static final Pattern CALL = Pattern.compile("^(?:call|phone|dial) (.+)$", 2);
    private static final Pattern TEXT = Pattern.compile("^(?:text|message|sms) (.+)$", 2);
    private static final Pattern NOTE = Pattern.compile("^(?:note|add note|jot|remember)[:\\s]\\s*(.+)$", 34);
    private static final Pattern DIRECTIONS = Pattern.compile("^(?:directions to|navigate to|take me to|route to|map of|map) (.+)$", 2);
    private static final Pattern LIGHT = Pattern.compile("^(?:turn (?:the )?)?(?:flashlight|torch)(?: (on|off))?$|^turn (on|off) (?:the )?(?:flashlight|torch)$", 2);
    private static final Pattern NUMBER = Pattern.compile("^[+\\d][\\d\\s().-]{2,}$");
    private static final Map<String, Unit> UNITS = new HashMap();
    private static final Map<String, String> DEFAULT_TO = new HashMap();

    static final class Command {
        final int glyph;
        final Runnable run;
        final String sub;
        final String title;

        Command(int i, String str, String str2, Runnable runnable) {
            this.glyph = i;
            this.title = str;
            this.sub = str2;
            this.run = runnable;
        }
    }

    static final class PersonQuery {
        String name;
        boolean text;

        PersonQuery() {
        }
    }

    private static final class Unit {
        final String dim;
        final double k;
        final String name;

        Unit(String str, String str2, double d) {
            this.dim = str;
            this.name = str2;
            this.k = d;
        }
    }

    static {
        unit("len", "mm", 0.001d, "millimeter", "millimeters", "millimetre", "millimetres");
        unit("len", "cm", 0.01d, "centimeter", "centimeters", "centimetre", "centimetres");
        unit("len", "m", 1.0d, "meter", "meters", "metre", "metres");
        unit("len", "km", 1000.0d, "kilometer", "kilometers", "kilometre", "kilometres", "kms");
        unit("len", "in", 0.0254d, "inch", "inches", "\"");
        unit("len", "ft", 0.3048d, "foot", "feet", "'");
        unit("len", "yd", 0.9144d, "yard", "yards", "yds");
        unit("len", "mi", 1609.344d, "mile", "miles");
        unit("mass", "g", 1.0d, "gram", "grams", "gm");
        unit("mass", "kg", 1000.0d, "kilogram", "kilograms", "kilo", "kilos", "kgs");
        unit("mass", "oz", 28.349523125d, "ounce", "ounces");
        unit("mass", "lb", 453.59237d, "lbs", "pound", "pounds");
        unit("mass", "st", 6350.29318d, "stone", "stones");
        unit("vol", "ml", 1.0d, "milliliter", "milliliters", "millilitre", "millilitres");
        unit("vol", "l", 1000.0d, "liter", "liters", "litre", "litres", "ltr");
        unit("vol", "tsp", 4.92892d, "teaspoon", "teaspoons");
        unit("vol", "tbsp", 14.7868d, "tablespoon", "tablespoons");
        unit("vol", "fl oz", 29.5735d, "floz", "fluidounce", "fluidounces");
        unit("vol", "cup", 236.588d, "cups");
        unit("vol", "pt", 473.176d, "pint", "pints");
        unit("vol", "qt", 946.353d, "quart", "quarts");
        unit("vol", "gal", 3785.41d, "gallon", "gallons");
        unit("speed", "km/h", 0.2777777777777778d, "kmh", "kph", "kmph");
        unit("speed", "mph", 0.44704d, "mi/h");
        unit("speed", "m/s", 1.0d, "mps");
        unit("speed", "knots", 0.514444d, "knot", "kn", "kt");
        unit("data", "KB", 1000.0d, "kb", "kilobyte", "kilobytes");
        unit("data", "MB", 1000000.0d, "mb", "megabyte", "megabytes");
        unit("data", "GB", 1.0E9d, "gb", "gigabyte", "gigabytes");
        unit("data", "TB", 1.0E12d, "tb", "terabyte", "terabytes");
        unit("temp", "°C", 0.0d, "c", "celsius", "centigrade");
        unit("temp", "°F", 0.0d, "f", "fahrenheit");
        unit("temp", "K", 0.0d, "k", "kelvin");
        for (String[] strArr : new String[][]{new String[]{"km", "mi"}, new String[]{"mi", "km"}, new String[]{"m", "ft"}, new String[]{"ft", "m"}, new String[]{"cm", "in"}, new String[]{"in", "cm"}, new String[]{"mm", "in"}, new String[]{"yd", "m"}, new String[]{"kg", "lb"}, new String[]{"lb", "kg"}, new String[]{"g", "oz"}, new String[]{"oz", "g"}, new String[]{"st", "kg"}, new String[]{"l", "gal"}, new String[]{"gal", "l"}, new String[]{"ml", "fl oz"}, new String[]{"fl oz", "ml"}, new String[]{"cup", "ml"}, new String[]{"tbsp", "ml"}, new String[]{"tsp", "ml"}, new String[]{"pt", "ml"}, new String[]{"qt", "l"}, new String[]{"km/h", "mph"}, new String[]{"mph", "km/h"}, new String[]{"m/s", "km/h"}, new String[]{"knots", "km/h"}, new String[]{"KB", "MB"}, new String[]{"MB", "GB"}, new String[]{"GB", "MB"}, new String[]{"TB", "GB"}, new String[]{"°C", "°F"}, new String[]{"°F", "°C"}, new String[]{"K", "°C"}}) {
            DEFAULT_TO.put(strArr[0], strArr[1]);
        }
        CONVERT = Pattern.compile("^(?:convert\\s+)?(-?\\d{1,3}(?:,\\d{3})+|-?\\d+(?:[.,]\\d+)?)\\s*([a-zA-Z°/\"'.]+(?:\\s[a-zA-Z]+)?)(?:\\s+(?:to|in|into|as)\\s+([a-zA-Z°/\"'.]+(?:\\s[a-zA-Z]+)?))?\\s*$", 2);
        BATTERY = Pattern.compile("^(?:battery|battery level|battery life|charge|charging)\\??$", 2);
        TIME_IN = Pattern.compile("^(?:what time is it in|what's the time in|time in|time at)\\s+(.+?)\\??$", 2);
        CITY = new String[][]{new String[]{"san francisco", "America/Los_Angeles"}, new String[]{"sf", "America/Los_Angeles"}, new String[]{"seattle", "America/Los_Angeles"}, new String[]{"la", "America/Los_Angeles"}, new String[]{"portland", "America/Los_Angeles"}, new String[]{"las vegas", "America/Los_Angeles"}, new String[]{"san diego", "America/Los_Angeles"}, new String[]{"salt lake city", "America/Denver"}, new String[]{"laramie", "America/Denver"}, new String[]{"cheyenne", "America/Denver"}, new String[]{"dallas", "America/Chicago"}, new String[]{"houston", "America/Chicago"}, new String[]{"austin", "America/Chicago"}, new String[]{"boston", "America/New_York"}, new String[]{"miami", "America/New_York"}, new String[]{"atlanta", "America/New_York"}, new String[]{"washington", "America/New_York"}, new String[]{"dc", "America/New_York"}, new String[]{"nyc", "America/New_York"}, new String[]{"beijing", "Asia/Shanghai"}, new String[]{"delhi", "Asia/Kolkata"}, new String[]{"new delhi", "Asia/Kolkata"}, new String[]{"mumbai", "Asia/Kolkata"}, new String[]{"munich", "Europe/Berlin"}, new String[]{"hawaii", "Pacific/Honolulu"}, new String[]{"utc", "UTC"}, new String[]{"gmt", "GMT"}};
        WEEKDAYS = new String[]{"sun", "mon", "tue", "wed", "thu", "fri", "sat"};
        DAYS_UNTIL = Pattern.compile("^(?:how many )?days? (?:until|till|til|to|before)\\s+(.+?)\\??$", 2);
        MONTHS = new String[]{"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
    }

    private Commands() {
    }

    static Command battery(HomeActivity homeActivity) {
        String str;
        BatteryManager batteryManager = (BatteryManager) homeActivity.getSystemService(BatteryManager.class);
        int intProperty = batteryManager == null ? -1 : batteryManager.getIntProperty(4);
        if (batteryManager != null && batteryManager.isCharging()) {
            long computeChargeTimeRemaining = batteryManager.computeChargeTimeRemaining();
            str = computeChargeTimeRemaining >= 60000 ? "Charging · full in about " + describe((int) (computeChargeTimeRemaining / 1000)) : "Charging";
        } else {
            str = "Not charging";
        }
        return new Command(35, intProperty >= 0 ? "Battery " + intProperty + "%" : "Battery", str, new Runnable() { // from class: app.personal.launcher.Commands.9
            @Override // java.lang.Runnable
            public void run() {
                Commands.start(new Intent("android.intent.action.POWER_USAGE_SUMMARY").addFlags(268435456));
            }
        });
    }

    static String clock(int i, int i2) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(11, i);
        calendar.set(12, i2);
        return DateFormat.getTimeFormat(LauncherApp.I).format(calendar.getTime());
    }

    static Command convert(String str) {
        Matcher matcher = CONVERT.matcher(str);
        if (!matcher.find()) {
            return null;
        }
        try {
            String group = matcher.group(1);
            double parseDouble = Double.parseDouble(group.matches("-?\\d{1,3}(?:,\\d{3})+") ? group.replace(",", "") : group.replace(',', '.'));
            Unit findUnit = findUnit(matcher.group(2));
            Unit findUnit2 = matcher.group(3) != null ? findUnit(matcher.group(3)) : null;
            if (findUnit == null && matcher.group(3) == null) {
                String[] split = matcher.group(2).trim().split("\\s+");
                if (split.length == 2) {
                    findUnit = findUnit(split[0]);
                    findUnit2 = findUnit(split[1]);
                    if (findUnit2 == null) {
                        return null;
                    }
                }
            }
            if (findUnit == null) {
                return null;
            }
            if (matcher.group(3) != null && findUnit2 == null) {
                return null;
            }
            if (findUnit2 == null) {
                String str2 = DEFAULT_TO.get(findUnit.name);
                findUnit2 = str2 == null ? null : UNITS.get(str2);
            }
            if (findUnit2 == null || !findUnit2.dim.equals(findUnit.dim) || findUnit2 == findUnit) {
                return null;
            }
            String str3 = num(fromBase(findUnit2, toBase(findUnit, parseDouble))) + " " + findUnit2.name;
            return new Command(8, num(parseDouble) + " " + findUnit.name + " = " + str3, "Tap to copy", copier(str3));
        } catch (Exception e) {
            return null;
        }
    }

    static Runnable copier(final String str) {
        return new Runnable() { // from class: app.personal.launcher.Commands.8
            @Override // java.lang.Runnable
            public void run() {
                HomeActivity homeActivity = HomeActivity.I;
                if (homeActivity == null) {
                    return;
                }
                ClipboardManager clipboardManager = (ClipboardManager) homeActivity.getSystemService("clipboard");
                if (clipboardManager != null) {
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("Prism", str));
                }
                homeActivity.toast("Copied " + str, null, null, null);
            }
        };
    }

    static Command daysUntil(String str) {
        String str2;
        int i;
        Matcher matcher = DAYS_UNTIL.matcher(str);
        if (!matcher.find()) {
            return null;
        }
        String replace = matcher.group(1).trim().toLowerCase(Locale.ROOT).replace("'s", "").replace("’s", "");
        int i2 = -1;
        if (replace.startsWith("christmas") || replace.equals("xmas")) {
            i2 = 11;
            str2 = "Christmas";
            i = 25;
        } else if (replace.startsWith("new year")) {
            str2 = "New Year’s Day";
            i = 1;
            i2 = 0;
        } else if (replace.startsWith("halloween")) {
            i2 = 9;
            str2 = "Halloween";
            i = 31;
        } else if (replace.startsWith("valentine")) {
            str2 = "Valentine’s Day";
            i = 14;
            i2 = 1;
        } else if (replace.startsWith("independence day") || replace.equals("july 4") || replace.equals("4th of july")) {
            i2 = 6;
            str2 = "Independence Day";
            i = 4;
        } else {
            Matcher matcher2 = COUNTDOWN_DATE.matcher(replace);
            if (!matcher2.find()) {
                return null;
            }
            String group = matcher2.group(1) != null ? matcher2.group(1) : matcher2.group(4);
            String group2 = matcher2.group(2) != null ? matcher2.group(2) : matcher2.group(3);
            if (matcher2.group(5) != null) {
                i2 = Integer.parseInt(matcher2.group(5)) - 1;
                str2 = null;
                i = Integer.parseInt(matcher2.group(6));
            } else {
                for (int i3 = 0; i3 < 12; i3++) {
                    if (group.startsWith(MONTHS[i3])) {
                        i2 = i3;
                    }
                }
                int parseInt = Integer.parseInt(group2);
                str2 = null;
                i = parseInt;
            }
        }
        if (i2 < 0 || i2 > 11 || i < 1 || i > 31) {
            return null;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.set(11, 0);
        calendar.set(12, 0);
        calendar.set(13, 0);
        calendar.set(14, 0);
        Calendar calendar2 = (Calendar) calendar.clone();
        calendar2.set(5, 1);
        calendar2.set(2, i2);
        for (int i4 = 0; i4 < 8; i4++) {
            if (i <= calendar2.getActualMaximum(5)) {
                calendar2.set(5, i);
                if (!calendar2.before(calendar)) {
                    break;
                }
            }
            calendar2.set(5, 1);
            calendar2.add(1, 1);
        }
        if (calendar2.before(calendar) || calendar2.get(5) != i) {
            return null;
        }
        long round = Math.round((calendar2.getTimeInMillis() - calendar.getTimeInMillis()) / 8.64E7d);
        String format = new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(calendar2.getTime());
        if (str2 == null) {
            str2 = new SimpleDateFormat("MMM d", Locale.getDefault()).format(calendar2.getTime());
        }
        return new Command(31, round == 0 ? str2 + " is today" : round + (round == 1 ? " day until " : " days until ") + str2, format, copier(round + (round == 1 ? " day" : " days")));
    }

    static String describe(int i) {
        int i2 = i / 3600;
        int i3 = (i % 3600) / 60;
        int i4 = i % 60;
        StringBuilder sb = new StringBuilder();
        if (i2 > 0) {
            sb.append(i2).append(i2 == 1 ? " hour" : " hours");
        }
        if (i3 > 0) {
            sb.append(sb.length() > 0 ? " " : "").append(i3).append(i3 == 1 ? " minute" : " minutes");
        }
        if (i4 > 0) {
            sb.append(sb.length() > 0 ? " " : "").append(i4).append(i4 == 1 ? " second" : " seconds");
        }
        return sb.toString();
    }

    static int duration(String str) {
        String replace = str.trim().replace(" and ", " ");
        if (replace.length() == 0) {
            return -1;
        }
        Matcher matcher = PART.matcher(replace);
        int i = 0;
        int i2 = 0;
        long j = 0;
        while (matcher.find()) {
            if (replace.substring(i, matcher.start()).trim().length() > 0) {
                return -1;
            }
            double parseDouble = Double.parseDouble(matcher.group(1));
            String group = matcher.group(2);
            j += (group == null || group.startsWith("m")) ? Math.round(parseDouble * 60.0d) : group.startsWith("h") ? Math.round(parseDouble * 3600.0d) : Math.round(parseDouble);
            i = matcher.end();
            i2++;
        }
        if (i2 == 0 || replace.substring(i).trim().length() > 0) {
            return -1;
        }
        return (j <= 0 || j > 86400) ? -1 : (int) j;
    }

    private static Unit findUnit(String str) {
        if (str == null) {
            return null;
        }
        String trim = str.toLowerCase(Locale.ROOT).replace("°", "").replace("degrees", "").replace("degree", "").trim();
        String substring = trim.endsWith(".") ? trim.substring(0, trim.length() - 1) : trim;
        Unit unit = UNITS.get(substring);
        if (unit == null) {
            unit = UNITS.get(substring.replace(" ", ""));
        }
        return (unit != null || str.trim().length() > 2) ? unit : UNITS.get(str.trim());
    }

    private static double fromBase(Unit unit, double d) {
        return !unit.dim.equals("temp") ? d / unit.k : unit.name.equals("°F") ? ((9.0d * d) / 5.0d) + 32.0d : unit.name.equals("K") ? d + 273.15d : d;
    }

    private static String num(double d) {
        double abs = Math.abs(d);
        String format = String.format(Locale.US, abs >= 1000.0d ? "%,.0f" : abs >= 100.0d ? "%.1f" : abs >= 1.0d ? "%.2f" : "%.4f", Double.valueOf(d));
        return format.contains(".") ? format.replaceAll("0+$", "").replaceAll("\\.$", "") : format;
    }

    static List<Command> parse(String str) {
        final String str2;
        ArrayList arrayList = new ArrayList();
        String trim = str.trim();
        final HomeActivity homeActivity = HomeActivity.I;
        if (trim.length() < 3 || homeActivity == null) {
            return arrayList;
        }
        Matcher matcher = TIMER_A.matcher(trim);
        String group = matcher.find() ? matcher.group(1) : null;
        if (group == null) {
            Matcher matcher2 = TIMER_B.matcher(trim);
            if (matcher2.find()) {
                group = matcher2.group(1);
            }
        }
        if (group != null) {
            int duration = duration(group.toLowerCase(Locale.ROOT));
            if (duration > 0) {
                arrayList.add(timerCommand(homeActivity, duration));
            }
        } else if (BARE_TIMER.matcher(trim).matches()) {
            for (int i : new int[]{15, 30, 45, 60}) {
                arrayList.add(timerCommand(homeActivity, i * 60));
            }
        }
        Matcher matcher3 = ALARM.matcher(trim);
        if (matcher3.find()) {
            String group2 = matcher3.group(1) != null ? matcher3.group(1) : matcher3.group(2);
            final int[] time = group2 == null ? null : time(group2);
            if (time != null) {
                final String clock = clock(time[0], time[1]);
                arrayList.add(new Command(31, "Set an alarm for " + clock, "Clock", new Runnable() { // from class: app.personal.launcher.Commands.2
                    @Override // java.lang.Runnable
                    public void run() {
                        if (Commands.start(new Intent("android.intent.action.SET_ALARM").putExtra("android.intent.extra.alarm.HOUR", time[0]).putExtra("android.intent.extra.alarm.MINUTES", time[1]).putExtra("android.intent.extra.alarm.SKIP_UI", true).addFlags(268435456))) {
                            homeActivity.toast("Alarm set for " + clock, null, null, null);
                        }
                    }
                }));
            }
        }
        Matcher matcher4 = CALL.matcher(trim);
        if (matcher4.find() && NUMBER.matcher(matcher4.group(1).trim()).matches()) {
            final String replaceAll = matcher4.group(1).replaceAll("[^+\\d]", "");
            arrayList.add(new Command(32, "Call " + matcher4.group(1).trim(), "Phone", new Runnable() { // from class: app.personal.launcher.Commands.3
                @Override // java.lang.Runnable
                public void run() {
                    Commands.start(new Intent("android.intent.action.DIAL", Uri.parse("tel:" + Uri.encode(replaceAll))).addFlags(268435456));
                }
            }));
        }
        Matcher matcher5 = TEXT.matcher(trim);
        if (matcher5.find()) {
            String trim2 = matcher5.group(1).trim();
            String str3 = trim2.split("\\s+")[0];
            if (NUMBER.matcher(str3).matches()) {
                final String replaceAll2 = str3.replaceAll("[^+\\d]", "");
                final String trim3 = trim2.substring(str3.length()).trim();
                arrayList.add(new Command(33, "Text " + str3, trim3.length() > 0 ? "“" + trim3 + "”" : "Messages", new Runnable() { // from class: app.personal.launcher.Commands.4
                    @Override // java.lang.Runnable
                    public void run() {
                        Commands.sms(replaceAll2, trim3);
                    }
                }));
            }
        }
        Matcher matcher6 = NOTE.matcher(trim);
        if (matcher6.find()) {
            String trim4 = matcher6.group(1).trim();
            int indexOf = trim4.indexOf(58);
            final String byName = indexOf > 0 ? Notes.byName(trim4.substring(0, indexOf)) : null;
            if (byName == null || trim4.substring(indexOf + 1).trim().length() <= 0) {
                byName = null;
                str2 = trim4;
            } else {
                str2 = trim4.substring(indexOf + 1).trim();
            }
            if (byName == null) {
                byName = Notes.target();
            }
            if (str2.length() > 0) {
                arrayList.add(new Command(36, "Add to " + (Notes.name(byName).length() > 0 ? Notes.name(byName) : "Quick Note"), "“" + str2 + "”", new Runnable() { // from class: app.personal.launcher.Commands.5
                    @Override // java.lang.Runnable
                    public void run() {
                        Notes.add(byName, str2);
                        if (!homeActivity.surface.hasNote(byName)) {
                            homeActivity.toast("Added to your note. Add a Quick Note widget to see it on Home.", null, null, null);
                        } else {
                            homeActivity.toast(Notes.addedTo(byName), null, null, null);
                            homeActivity.surface.onReturn();
                        }
                    }
                }));
            }
        }
        Matcher matcher7 = DIRECTIONS.matcher(trim);
        if (matcher7.find()) {
            final String trim5 = matcher7.group(1).trim();
            arrayList.add(new Command(34, "Directions to " + trim5, "Maps", new Runnable() { // from class: app.personal.launcher.Commands.6
                @Override // java.lang.Runnable
                public void run() {
                    Commands.start(new Intent("android.intent.action.VIEW", Uri.parse("geo:0,0?q=" + Uri.encode(trim5))).addFlags(268435456));
                }
            }));
        }
        Matcher matcher8 = LIGHT.matcher(trim);
        if (matcher8.find()) {
            String group3 = matcher8.group(1) != null ? matcher8.group(1) : matcher8.group(2);
            Boolean valueOf = group3 == null ? null : Boolean.valueOf("on".equalsIgnoreCase(group3));
            final boolean booleanValue = valueOf != null ? valueOf.booleanValue() : !Torch.isOn();
            arrayList.add(new Command(35, booleanValue ? "Turn on the flashlight" : "Turn off the flashlight", null, new Runnable() { // from class: app.personal.launcher.Commands.7
                @Override // java.lang.Runnable
                public void run() {
                    if (Torch.set(HomeActivity.this, booleanValue)) {
                        return;
                    }
                    HomeActivity.this.toast("This phone has no flashlight available", null, null, null);
                }
            }));
        }
        Command convert = convert(trim);
        if (convert != null) {
            arrayList.add(convert);
        }
        if (BATTERY.matcher(trim).matches()) {
            arrayList.add(battery(homeActivity));
        }
        Command timeIn = timeIn(trim);
        if (timeIn != null) {
            arrayList.add(timeIn);
        }
        Command daysUntil = daysUntil(trim);
        if (daysUntil != null) {
            arrayList.add(daysUntil);
        }
        arrayList.addAll(Answers.parse(trim, homeActivity));
        return arrayList;
    }

    static Calendar parseDay(String str) {
        int i;
        int i2;
        String group;
        int i3;
        int i4;
        String replace = str.trim().toLowerCase(Locale.ROOT).replace("'s", "").replace("’s", "").replace(".", "");
        Calendar calendar = Calendar.getInstance();
        calendar.set(11, 0);
        calendar.set(12, 0);
        calendar.set(13, 0);
        calendar.set(14, 0);
        if (replace.equals("today")) {
            return calendar;
        }
        if (replace.equals("tomorrow") || replace.equals("tmrw")) {
            calendar.add(5, 1);
            return calendar;
        }
        for (int i5 = 0; i5 < 7; i5++) {
            if (replace.startsWith(WEEKDAYS[i5]) && replace.length() <= 9) {
                calendar.add(5, (((i5 + 1) - calendar.get(7)) + 7) % 7);
                return calendar;
            }
        }
        int i6 = -1;
        if (replace.startsWith("christmas") || replace.equals("xmas")) {
            i = 11;
            i2 = 25;
        } else if (replace.startsWith("new year")) {
            i2 = 1;
            i = 0;
        } else if (replace.startsWith("halloween")) {
            i = 9;
            i2 = 31;
        } else if (replace.startsWith("valentine")) {
            i2 = 14;
            i = 1;
        } else {
            Matcher matcher = DAY_DATE.matcher(replace);
            if (!matcher.find()) {
                return null;
            }
            if (matcher.group(7) != null) {
                i4 = Integer.parseInt(matcher.group(7)) - 1;
                i3 = Integer.parseInt(matcher.group(8));
                group = matcher.group(9);
            } else {
                String group2 = matcher.group(1) != null ? matcher.group(1) : matcher.group(5);
                int parseInt = Integer.parseInt(matcher.group(2) != null ? matcher.group(2) : matcher.group(4));
                group = matcher.group(3) != null ? matcher.group(3) : matcher.group(6);
                for (int i7 = 0; i7 < 12; i7++) {
                    if (group2.startsWith(MONTHS[i7])) {
                        i6 = i7;
                    }
                }
                i3 = parseInt;
                i4 = i6;
            }
            if (group != null) {
                int parseInt2 = Integer.parseInt(group);
                if (parseInt2 < 100) {
                    parseInt2 += 2000;
                }
                calendar.set(5, 1);
                calendar.set(1, parseInt2);
                if (i4 < 0 || i4 > 11) {
                    return null;
                }
                calendar.set(2, i4);
                if (i3 < 1 || i3 > calendar.getActualMaximum(5)) {
                    return null;
                }
                calendar.set(5, i3);
                return calendar;
            }
            i2 = i3;
            i = i4;
        }
        if (i < 0 || i > 11 || i2 < 1) {
            return null;
        }
        Calendar calendar2 = (Calendar) calendar.clone();
        calendar.set(5, 1);
        calendar.set(2, i);
        for (int i8 = 0; i8 < 8; i8++) {
            if (i2 <= calendar.getActualMaximum(5)) {
                calendar.set(5, i2);
                if (!calendar.before(calendar2)) {
                    return calendar;
                }
            }
            calendar.set(5, 1);
            calendar.add(1, 1);
        }
        return null;
    }

    static PersonQuery person(String str) {
        String trim = str.trim();
        Matcher matcher = CALL.matcher(trim);
        if (matcher.find() && !NUMBER.matcher(matcher.group(1).trim()).matches()) {
            PersonQuery personQuery = new PersonQuery();
            personQuery.name = matcher.group(1).trim();
            return personQuery;
        }
        Matcher matcher2 = TEXT.matcher(trim);
        if (!matcher2.find()) {
            return null;
        }
        String trim2 = matcher2.group(1).trim();
        if (NUMBER.matcher(trim2.split("\\s+")[0]).matches()) {
            return null;
        }
        PersonQuery personQuery2 = new PersonQuery();
        personQuery2.text = true;
        personQuery2.name = trim2;
        return personQuery2;
    }

    static void sms(String str, String str2) {
        Intent intent = new Intent("android.intent.action.SENDTO", Uri.parse("smsto:" + Uri.encode(str)));
        if (str2 != null && str2.length() > 0) {
            intent.putExtra("sms_body", str2);
        }
        intent.addFlags(268435456);
        start(intent);
    }

    static boolean start(Intent intent) {
        try {
            HomeActivity.I.startActivity(intent);
            return true;
        } catch (Exception e) {
            if (HomeActivity.I != null) {
                HomeActivity.I.toast("No app on this phone can do that", null, null, null);
            }
            return false;
        }
    }

    static int[] time(String str) {
        int i;
        Matcher matcher = TIME.matcher(str.trim().toLowerCase(Locale.ROOT).replace("o'clock", "").trim());
        if (!matcher.find()) {
            return null;
        }
        int parseInt = Integer.parseInt(matcher.group(1));
        int parseInt2 = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
        if (parseInt2 > 59 || parseInt > 23) {
            return null;
        }
        String group = matcher.group(3);
        if (group != null) {
            if (parseInt < 1 || parseInt > 12) {
                return null;
            }
            i = (group.startsWith("p") ? 12 : 0) + (parseInt % 12);
        } else if (parseInt > 12 || parseInt == 0) {
            i = parseInt;
        } else {
            Calendar calendar = Calendar.getInstance();
            int i2 = (calendar.get(11) * 60) + calendar.get(12);
            int i3 = ((parseInt % 12) * 60) + parseInt2;
            int i4 = (((parseInt % 12) + 12) * 60) + parseInt2;
            if (((i3 - i2) + 1440) % 1440 > ((i4 - i2) + 1440) % 1440) {
                i3 = i4;
            }
            i = i3 / 60;
        }
        return new int[]{i, parseInt2};
    }

    static Command timeIn(String str) {
        String lowerCase;
        String zoneFor;
        String str2;
        Matcher matcher = TIME_IN.matcher(str);
        if (!matcher.find() || (zoneFor = zoneFor((lowerCase = matcher.group(1).trim().toLowerCase(Locale.ROOT)))) == null) {
            return null;
        }
        TimeZone timeZone = TimeZone.getTimeZone(zoneFor);
        java.text.DateFormat timeFormat = DateFormat.getTimeFormat(LauncherApp.I);
        timeFormat.setTimeZone(timeZone);
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("EEEE", Locale.getDefault());
        simpleDateFormat.setTimeZone(timeZone);
        Date date = new Date();
        String str3 = timeFormat.format(date) + ", " + simpleDateFormat.format(date);
        long offset = timeZone.getOffset(date.getTime()) - TimeZone.getDefault().getOffset(date.getTime());
        int abs = (int) (Math.abs(offset) / 60000);
        if (offset == 0) {
            str2 = "Same time as here";
        } else {
            str2 = (abs / 60) + (abs % 60 != 0 ? ":" + String.format(Locale.US, "%02d", Integer.valueOf(abs % 60)) : "") + ((abs / 60 == 1 && abs % 60 == 0) ? " hour " : " hours ") + (offset > 0 ? "ahead" : "behind");
        }
        return new Command(31, (Character.toUpperCase(lowerCase.charAt(0)) + lowerCase.substring(1)) + " · " + str3, str2, copier(str3));
    }

    private static Command timerCommand(final HomeActivity homeActivity, final int i) {
        return new Command(38, "Start a " + describe(i) + " timer", "Clock", new Runnable() { // from class: app.personal.launcher.Commands.1
            @Override // java.lang.Runnable
            public void run() {
                if (Commands.start(new Intent("android.intent.action.SET_TIMER").putExtra("android.intent.extra.alarm.LENGTH", i).putExtra("android.intent.extra.alarm.SKIP_UI", true).addFlags(268435456))) {
                    homeActivity.toast("Timer started · " + Commands.describe(i), null, null, null);
                }
            }
        });
    }

    private static double toBase(Unit unit, double d) {
        return !unit.dim.equals("temp") ? d * unit.k : unit.name.equals("°F") ? ((d - 32.0d) * 5.0d) / 9.0d : unit.name.equals("K") ? d - 273.15d : d;
    }

    private static void unit(String str, String str2, double d, String... strArr) {
        Unit unit = new Unit(str, str2, d);
        UNITS.put(str2, unit);
        for (String str3 : strArr) {
            UNITS.put(str3, unit);
        }
    }

    static String zoneFor(String str) {
        String lowerCase = str.trim().toLowerCase(Locale.ROOT);
        for (String[] strArr : CITY) {
            if (strArr[0].equals(lowerCase)) {
                return strArr[1];
            }
        }
        for (String str2 : TimeZone.getAvailableIDs()) {
            int lastIndexOf = str2.lastIndexOf(47);
            if (lastIndexOf >= 0 && str2.substring(lastIndexOf + 1).replace('_', ' ').toLowerCase(Locale.ROOT).equals(lowerCase)) {
                return str2;
            }
        }
        return null;
    }
}
