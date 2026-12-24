package app.personal.launcher;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everyday wordings, put into the ones the rest of search reads: "ten minute timer" is "timer 10 minute",
 * "reminder call mom at 6" is "remind me to call mom at 6", "tokyo time" is "time in tokyo". Needs no phone.
 */
final class Phrases {
    private Phrases() {}

    private static final int I = Pattern.CASE_INSENSITIVE;
    private static final String UNIT = "(?:hours?|hrs?|minutes?|mins?|seconds?|secs?)";
    static final String WEEKDAY = "(?:mon(?:day)?|tue(?:s|sday)?|wed(?:nesday)?|thu(?:rs|rsday)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?)";

    /** Each wording and what it becomes, tried in this order, one after another. */
    private static final Object[][] RULES = {
        {"^(?:please|hey prism|ok prism|can you|could you) (.+)$", "$1"},
        {"^(?:how long|how many (?:days|sleeps)|time|countdown) (?:until|till|til|to|before) (.+)$", "days until $1"},
        {"^countdown (?:for |of )?(\\d.*)$", "timer $1"},
        {"^(?:take a |a )?(?:power )?nap(?: for)? (\\d+)$", "nap timer $1 min"},
        {"^(?:take a |a )?(?:power )?nap(?: for)? (\\d.*)$", "nap timer $1"},
        {"^(\\d+ ?" + UNIT + "(?:(?: and)? \\d+ ?" + UNIT + ")*)$", "timer $1"},
        {"^set alarm (.+)$", "alarm $1"},
        {"^(?:(?:set|add|create|make|new) )?(?:a |an )?reminder(?::| to| for| about)? ((?:at|in|on|tomorrow|today|tonight|every|" + WEEKDAY + ") .+)$", "remind me $1"},
        {"^(?:(?:set|add|create|make|new) )?(?:a |an )?reminder(?::| to| for)? (.+)$", "remind me to $1"},
        {"^remind me:? (?!to |about |at |by |around |in |on |tomorrow|tmrw|today|tonight|this |next |every |daily|\\d|" + WEEKDAY + "\\b)(.+)$", "remind me to $1"},
        {"^(?:ring|facetime|give) ([^ ].*?)(?: a (?:call|ring))?$", "call $1"},
        {"^(?:msg|tell) (.+)$", "text $1"},
        {"^(?:drive|how do i get|get directions|way) to (.+)$", "directions to $1"},
        {"^(?:navigate|directions|drive|take me) home$", "directions to home"},
        {"^(?:add|put) (.+) (?:to|on|in) (?:my |the )?(?:quick )?notes?$", "note $1"},
        {"^(?:todo|to-do|to do):? (.+)$", "note $1"},
        {"^(?:what's|whats|what is) (?:the )?time in (.+)$", "time in $1"},
        {"^random number$", "random number 1-100"},
        {"^(.+) and split(?: it)?(?: by| between)? (\\d+)$", "$1 split $2"},
    };
    private static final Pattern[] FROM = new Pattern[RULES.length];

    static {
        for (int i = 0; i < RULES.length; i++) FROM[i] = Pattern.compile((String) RULES[i][0], I);
    }

    static String plain(String q) {
        q = q.trim().replace('’', '\'');
        q = digits(q);
        for (int i = 0; i < FROM.length; i++) {
            Matcher m = FROM[i].matcher(q);
            if (m.find()) q = m.replaceFirst((String) RULES[i][1]);
        }
        return q;
    }

    private static final String[] ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
        "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
    private static final Pattern COUNT;

    static {
        StringBuilder o = new StringBuilder(), t = new StringBuilder();
        for (int i = 1; i < ONES.length; i++) o.append(o.length() > 0 ? "|" : "").append(ONES[i]);
        for (String s : TENS) t.append(t.length() > 0 ? "|" : "").append(s);
        COUNT = Pattern.compile("\\b(?:(" + t + ")(?:[ -](one|two|three|four|five|six|seven|eight|nine))?|(" + o + "))(?=[ -](?:" + UNIT + "|days?|weeks?|months?|years?)\\b)", I);
    }

    /** "ten minutes" as "10 minutes", "forty five min" as "45 min". */
    static String digits(String q) {
        Matcher m = COUNT.matcher(q);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            int n = 0;
            if (m.group(1) != null) {
                n = (at(TENS, m.group(1)) + 2) * 10 + (m.group(2) == null ? 0 : at(ONES, m.group(2)));
            } else {
                n = at(ONES, m.group(3));
            }
            m.appendReplacement(b, String.valueOf(n));
        }
        return m.appendTail(b).toString();
    }

    private static int at(String[] in, String word) {
        for (int i = 0; i < in.length; i++) if (in[i].equalsIgnoreCase(word)) return i;
        return 0;
    }

    // ------------------------------------------------------------------ timers with a name

    static final class Timer {
        int secs;
        String name = "";
    }

    private static final Pattern NOT_A_NAME = Pattern.compile("\\b(?:apps?|best|how|online|download|video|videos|music|song|youtube|google|buy|price|vs|what|why|when|where)\\b", I);

    /** "pasta timer 9 min", "9 minute pasta timer", "timer 10 minutes for the oven": how long and what for, or null. */
    static Timer timer(String q) {
        String[] w = q.trim().replaceFirst("^(?i)(?:set|start|make|run) ", "").split("\\s+");
        int at = -1;
        for (int i = 0; i < w.length; i++) if (w[i].equalsIgnoreCase("timer")) at = i;
        if (at < 0 || w.length < 2 || w.length > 12) return null;
        // the longest run of words that is a length of time
        for (int n = w.length - 1; n >= 1; n--) {
            for (int from = 0; from + n <= w.length; from++) {
                if (from <= at && at < from + n) continue;
                String part = join(w, from, from + n);
                if (!Character.isDigit(part.charAt(0)) && !part.toLowerCase(Locale.ROOT).matches("(?:an?|half|one)\\b.*")) continue;
                int secs = Commands.duration(part.toLowerCase(Locale.ROOT));
                if (secs <= 0) continue;
                StringBuilder name = new StringBuilder();
                for (int i = 0; i < w.length; i++) {
                    if (i == at || (i >= from && i < from + n)) continue;
                    name.append(name.length() > 0 ? " " : "").append(w[i]);
                }
                Timer t = new Timer();
                t.secs = secs;
                t.name = name.toString().replaceAll("(?i)^(?:(?:a|an|the|for|of|my|called|named)(?: |$))+", "").trim();
                if (NOT_A_NAME.matcher(t.name).find()) return null;
                // "timer 10 rules": a bare number is a length only at the end, or when nothing is left over
                boolean unit = Pattern.compile("[a-z:]", I).matcher(part).find();
                if (!unit && t.name.length() > 0 && from + n != w.length) return null;
                if (t.name.length() > 0) t.name = Character.toUpperCase(t.name.charAt(0)) + t.name.substring(1);
                return t;
            }
        }
        return null;
    }

    private static String join(String[] w, int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) b.append(i > from ? " " : "").append(w[i]);
        return b.toString();
    }

    // ------------------------------------------------------------------ again and again

    private static final Pattern EVERY = Pattern.compile("(?:^|\\s)(?:on )?(every ?day|daily|each day|every morning|every night|every evening|(?:every |on )?weekdays?|(?:every |on )?weekends?|mon(?:day)?(?: ?- ?| to | through | thru )fri(?:day)?|every " + WEEKDAY
            + "(?:(?:,| and|, and) " + WEEKDAY + ")*|(?:mon|tues|wednes|thurs|fri|satur|sun)days(?: and (?:mon|tues|wednes|thurs|fri|satur|sun)days)*)(?=\\s|$)", I);

    /** What is left once "every day", "weekdays" or "every monday and friday" is taken out, and which days it means (as {@link Calendar} counts them). */
    static final class Often {
        String rest, said;
        java.util.ArrayList<Integer> days = new java.util.ArrayList<Integer>();
        /** Said without a time: "every morning" and "every night" bring their own. */
        String time = "9am";
    }

    static Often often(String q) {
        Matcher m = EVERY.matcher(q);
        if (!m.find()) return null;
        // "check the daily report" is what to do, not how often
        String tail = q.substring(m.end()).trim().toLowerCase(Locale.ROOT);
        if (m.start() > 0 && tail.length() > 0 && !tail.startsWith("at ") && !tail.startsWith("to ") && !tail.matches("\\d.*")) return null;
        Often o = new Often();
        String d = m.group(1).toLowerCase(Locale.ROOT);
        o.rest = (q.substring(0, m.start()) + " " + q.substring(m.end())).replaceAll("\\s+", " ").trim();
        if (d.contains("weekday") || d.matches("mon.*fri.*") && !d.contains("and")) {
            for (int i = Calendar.MONDAY; i <= Calendar.FRIDAY; i++) o.days.add(i);
            o.said = "every weekday";
        } else if (d.contains("weekend")) {
            o.days.add(Calendar.SATURDAY);
            o.days.add(Calendar.SUNDAY);
            o.said = "every weekend";
        } else if (d.contains("day") && (d.startsWith("every") && d.replace(" ", "").equals("everyday") || d.equals("daily") || d.equals("each day")) || d.equals("daily")
                || d.endsWith("morning") || d.endsWith("night") || d.endsWith("evening")) {
            for (int i = Calendar.SUNDAY; i <= Calendar.SATURDAY; i++) o.days.add(i);
            o.said = d.startsWith("every m") || d.startsWith("every n") || d.startsWith("every ev") && !d.contains("day") ? d : "every day";
            if (d.endsWith("night")) o.time = "9pm";
            else if (d.endsWith("evening")) o.time = "6pm";
        } else {
            String[] names = {"sun", "mon", "tue", "wed", "thu", "fri", "sat"}, full = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
            StringBuilder said = new StringBuilder();
            for (int i = 0; i < 7; i++) {
                if (!Pattern.compile("\\b" + names[i]).matcher(d).find()) continue;
                o.days.add(i + 1);
                said.append(said.length() > 0 ? " and " : "every ").append(full[i]);
            }
            o.said = said.toString();
        }
        return o.days.isEmpty() ? null : o;
    }

    // ------------------------------------------------------------------ holidays

    private static final Object[][] HOLIDAYS = {
        // name, how it starts when typed, month from 0, day; or month, weekday, which one (-1 the last)
        {"Christmas Eve", "(?:christmas|xmas) eve", 11, 24}, {"New Year’s Eve", "new ?years? eve|nye", 11, 31}, {"Christmas", "christmas|xmas", 11, 25},
        {"New Year’s Day", "new ?year", 0, 1}, {"Halloween", "halloween", 9, 31}, {"Valentine’s Day", "valentine", 1, 14},
        {"Independence Day", "independence day|july 4th|july 4$|(?:the )?(?:4th|fourth) of july", 6, 4}, {"St. Patrick’s Day", "(?:st|saint) patrick", 2, 17}, {"Juneteenth", "juneteenth", 5, 19},
        {"Veterans Day", "veterans? day", 10, 11}, {"Groundhog Day", "groundhog", 1, 2}, {"Cinco de Mayo", "cinco de mayo", 4, 5}, {"Earth Day", "earth day", 3, 22}, {"April Fools’ Day", "april fool", 3, 1},
        {"Thanksgiving", "thanksgiving", 10, Calendar.THURSDAY, 4}, {"Mother’s Day", "mothers? day", 4, Calendar.SUNDAY, 2}, {"Father’s Day", "fathers? day", 5, Calendar.SUNDAY, 3},
        {"Memorial Day", "memorial day", 4, Calendar.MONDAY, -1}, {"Labor Day", "labou?r day", 8, Calendar.MONDAY, 1},
        {"Martin Luther King Jr. Day", "mlk|martin luther king", 0, Calendar.MONDAY, 3}, {"Presidents’ Day", "presidents? day", 1, Calendar.MONDAY, 3}, {"Columbus Day", "columbus day|indigenous peoples", 9, Calendar.MONDAY, 2},
        {"Black Friday", "black friday"}, {"Easter", "easter"}, {"Good Friday", "good friday"}, {"Daylight saving time", "(?:daylight savings?(?: time)?|dst)(?: starts| begins)?$", 2, Calendar.SUNDAY, 2},
    };

    /** The place in the list of the holiday typed ("thanksgiving", "mothers day"), or -1. */
    static int holiday(String t) {
        t = t.trim().toLowerCase(Locale.ROOT).replace("'", "").replace("’", "").replace(".", "");
        for (int i = 0; i < HOLIDAYS.length; i++) if (Pattern.compile("^(?:" + HOLIDAYS[i][1] + ")").matcher(t).find()) return i;
        return -1;
    }

    static String holidayName(int i) {
        return (String) HOLIDAYS[i][0];
    }

    /** {month from 0, day} of that holiday in a year. */
    static int[] holidayIn(int i, int year) {
        Object[] h = HOLIDAYS[i];
        if (h.length == 4) return new int[]{(Integer) h[2], (Integer) h[3]};
        Calendar c = Calendar.getInstance();
        c.clear();
        if (h.length == 5) {
            int nth = (Integer) h[4];
            c.set(year, (Integer) h[2], 1);
            if (nth < 0) c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH) - 6);
            c.add(Calendar.DAY_OF_MONTH, ((Integer) h[3] - c.get(Calendar.DAY_OF_WEEK) + 7) % 7 + Math.max(0, nth - 1) * 7);
        } else if (h[0].equals("Black Friday")) {
            int[] t = holidayIn(holiday("thanksgiving"), year);
            c.set(year, t[0], t[1] + 1);
        } else {
            // Easter, the usual reckoning (Meeus)
            int a = year % 19, b = year / 100, d = year % 100, e = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30;
            int l = (32 + 2 * (b % 4) + 2 * (d / 4) - e - d % 4) % 7, m = (a + 11 * e + 22 * l) / 451, x = e + l - 7 * m + 114;
            c.set(year, x / 31 - 1, x % 31 + 1);
            if (h[0].equals("Good Friday")) c.add(Calendar.DAY_OF_MONTH, -2);
        }
        return new int[]{c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)};
    }

    // ------------------------------------------------------------------ sums

    private static final Object[][] SUMS = {
        {"^(?:what's|whats|what is|calculate|how much is) (.+)$", "$1"},
        {"(\\d|\\)) ?[x×] ?(?=[\\d(.])", "$1*"},
        {"^(?:the )?square root of (\\d+(?:\\.\\d+)?)$", "sqrt($1)"},
        {"^sqrt (\\d+(?:\\.\\d+)?)$", "sqrt($1)"},
        {"^√ ?(\\d+(?:\\.\\d+)?)$", "sqrt($1)"},
        {"^half (?:of )?(\\d+(?:\\.\\d+)?)$", "$1/2"},
        {"^(?:a )?third of (\\d+(?:\\.\\d+)?)$", "$1/3"},
        {"^(?:a )?quarter of (\\d+(?:\\.\\d+)?)$", "$1/4"},
        {"^double (\\d+(?:\\.\\d+)?)$", "$1*2"},
        {"^\\$?(\\d+(?:\\.\\d+)?) ?% off (?:of )?\\$?(\\d+(?:\\.\\d+)?)$", "$2-$1%"},
        {"^\\$?(\\d+(?:\\.\\d+)?) (?:less|minus) (\\d+(?:\\.\\d+)?) ?%$", "$1-$2%"},
        {"^\\$?(\\d+(?:\\.\\d+)?) plus (\\d+(?:\\.\\d+)?) ?%$", "$1+$2%"},
        {"(\\d) plus (?=\\d)", "$1+"}, {"(\\d) minus (?=\\d)", "$1-"}, {"(\\d) times (?=\\d)", "$1*"}, {"(\\d) divided by (?=\\d)", "$1/"},
        {"(\\d) squared$", "$1^2"}, {"(\\d) cubed$", "$1^3"},
    };
    private static final Pattern[] SUM = new Pattern[SUMS.length];

    static {
        for (int i = 0; i < SUMS.length; i++) SUM[i] = Pattern.compile((String) SUMS[i][0], I);
    }

    /** "12 x 4" as "12*4", "20% off 45" as "45-20%", "half of 90" as "90/2". */
    static String sum(String q) {
        q = q.trim().replace('’', '\'');
        if (!Pattern.compile("\\d").matcher(q).find()) return q;
        for (int i = 0; i < SUM.length; i++) q = SUM[i].matcher(q).replaceAll((String) SUMS[i][1]);
        return q;
    }

    /** "new york" as "New York", "utc" as "UTC". */
    static String title(String s) {
        s = s.trim();
        if (s.matches("(?i)[a-z]{1,2}t|utc|gmt|usa?|uk|uae|dc|nyc|sf|la|[ecmpah][sd]t")) return s.toUpperCase(Locale.ROOT);
        StringBuilder b = new StringBuilder();
        boolean start = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(start ? Character.toUpperCase(c) : c);
            start = c == ' ' || c == '-';
        }
        return b.toString();
    }
}
