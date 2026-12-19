package app.personal.launcher;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lenient feed date parsing (RFC 822 / ISO 8601 and common deviations). */
public final class Dates {
    private Dates() {}

    private static final String[] PATTERNS = {
        "EEE, dd MMM yy HH:mm:ss zzz", "EEE, dd MMM yy HH:mm:ss Z", "EEE, d MMM yy HH:mm:ss Z",
        "dd MMM yy HH:mm:ss Z",
        "dd MMM yy HH:mm:ss zzz", "EEE, dd MMM yy HH:mm Z", "yy-MM-dd HH:mm:ss Z",
        "yy-MM-dd HH:mm:ss", "yy-MM-dd'T'HH:mm:ssZ", "yy-MM-dd'T'HH:mm:ss.SSSZ",
        "EEE MMM dd HH:mm:ss zzz yy", "MMM dd, yy HH:mm:ss"
    };

    /** Formatters are costly to build and not thread-safe: one set per fetching thread. */
    private static final ThreadLocal<SimpleDateFormat[]> FORMATS = new ThreadLocal<SimpleDateFormat[]>() {
        @Override
        protected SimpleDateFormat[] initialValue() {
            SimpleDateFormat[] out = new SimpleDateFormat[PATTERNS.length];
            for (int i = 0; i < out.length; i++) {
                out[i] = new SimpleDateFormat(PATTERNS[i], Locale.US);
                out[i].setTimeZone(TimeZone.getTimeZone("UTC"));
                out[i].setLenient(true);
            }
            return out;
        }
    };

    /** Anything earlier than 1990 is a mis-parse (e.g. two-digit years read literally). */
    private static final long MIN_PLAUSIBLE = 631152000000L;

    /** @return epoch millis, or 0 if unparseable. */
    public static long parse(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.length() == 0) return 0;
        long t = parseAsWritten(s);
        if (t != 0) return t;
        String fixed = tidyZone(s);
        return fixed.equals(s) ? 0 : parseAsWritten(fixed);
    }

    private static final Pattern ZULU = Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?) ?(?:Z|UT)$");
    private static final Pattern COLON_OFFSET = Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?) ?([+-]\\d{2}):(\\d{2})$");
    private static final Pattern NO_ZONE = Pattern.compile("[A-Za-z]{3,9},? .*\\d{1,2}:\\d{2}(?::\\d{2})?$");

    /**
     * Zone spellings that real feeds use on an RFC 822 date and the formats above do not read: "Z" and "UT" for
     * GMT, an offset written "+01:00", and no zone at all (read as GMT, as most readers do).
     */
    static String tidyZone(String s) {
        Matcher m = ZULU.matcher(s);
        if (m.find()) return s.substring(0, m.start()) + m.group(1) + " GMT";
        m = COLON_OFFSET.matcher(s);
        if (m.find()) return s.substring(0, m.start()) + m.group(1) + " " + m.group(2) + m.group(3);
        if (NO_ZONE.matcher(s).matches()) return s + " GMT";
        return s;
    }

    private static long parseAsWritten(String s) {
        long t;
        try {
            t = ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
            if (t > MIN_PLAUSIBLE) return t;
        } catch (Exception ignored) {
        }
        try {
            t = OffsetDateTime.parse(s).toInstant().toEpochMilli();
            if (t > MIN_PLAUSIBLE) return t;
        } catch (Exception ignored) {
        }
        try {
            t = LocalDateTime.parse(s).toInstant(ZoneOffset.UTC).toEpochMilli();
            if (t > MIN_PLAUSIBLE) return t;
        } catch (Exception ignored) {
        }
        try {
            t = LocalDate.parse(s).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
            if (t > MIN_PLAUSIBLE) return t;
        } catch (Exception ignored) {
        }
        SimpleDateFormat[] fs = FORMATS.get();
        for (SimpleDateFormat f : fs) {
            try {
                t = f.parse(s).getTime();
                if (t > MIN_PLAUSIBLE) return t;
            } catch (Exception ignored) {
            }
        }
        return 0;
    }
}
