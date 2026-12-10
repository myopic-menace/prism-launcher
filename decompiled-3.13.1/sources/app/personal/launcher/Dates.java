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

/* loaded from: classes.dex */
public final class Dates {
    private static final long MIN_PLAUSIBLE = 631152000000L;
    private static final String[] PATTERNS = {"EEE, dd MMM yy HH:mm:ss zzz", "EEE, dd MMM yy HH:mm:ss Z", "EEE, d MMM yy HH:mm:ss Z", "dd MMM yy HH:mm:ss Z", "dd MMM yy HH:mm:ss zzz", "EEE, dd MMM yy HH:mm Z", "yy-MM-dd HH:mm:ss Z", "yy-MM-dd HH:mm:ss", "yy-MM-dd'T'HH:mm:ssZ", "yy-MM-dd'T'HH:mm:ss.SSSZ", "EEE MMM dd HH:mm:ss zzz yy", "MMM dd, yy HH:mm:ss"};
    private static final ThreadLocal<SimpleDateFormat[]> FORMATS = new ThreadLocal<SimpleDateFormat[]>() { // from class: app.personal.launcher.Dates.1
        /* JADX INFO: Access modifiers changed from: protected */
        @Override // java.lang.ThreadLocal
        public SimpleDateFormat[] initialValue() {
            SimpleDateFormat[] simpleDateFormatArr = new SimpleDateFormat[Dates.PATTERNS.length];
            for (int i = 0; i < simpleDateFormatArr.length; i++) {
                simpleDateFormatArr[i] = new SimpleDateFormat(Dates.PATTERNS[i], Locale.US);
                simpleDateFormatArr[i].setTimeZone(TimeZone.getTimeZone("UTC"));
                simpleDateFormatArr[i].setLenient(true);
            }
            return simpleDateFormatArr;
        }
    };

    private Dates() {
    }

    public static long parse(String str) {
        long time;
        if (str == null) {
            return 0L;
        }
        String trim = str.trim();
        if (trim.length() == 0) {
            return 0L;
        }
        try {
            long epochMilli = ZonedDateTime.parse(trim, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
            if (epochMilli > MIN_PLAUSIBLE) {
                return epochMilli;
            }
        } catch (Exception e) {
        }
        try {
            long epochMilli2 = OffsetDateTime.parse(trim).toInstant().toEpochMilli();
            if (epochMilli2 > MIN_PLAUSIBLE) {
                return epochMilli2;
            }
        } catch (Exception e2) {
        }
        try {
            long epochMilli3 = LocalDateTime.parse(trim).toInstant(ZoneOffset.UTC).toEpochMilli();
            if (epochMilli3 > MIN_PLAUSIBLE) {
                return epochMilli3;
            }
        } catch (Exception e3) {
        }
        try {
            long epochMilli4 = LocalDate.parse(trim).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
            if (epochMilli4 > MIN_PLAUSIBLE) {
                return epochMilli4;
            }
        } catch (Exception e4) {
        }
        for (SimpleDateFormat simpleDateFormat : FORMATS.get()) {
            try {
                time = simpleDateFormat.parse(trim).getTime();
            } catch (Exception e5) {
            }
            if (time > MIN_PLAUSIBLE) {
                return time;
            }
        }
        return 0L;
    }
}
