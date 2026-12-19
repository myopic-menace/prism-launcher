import app.personal.launcher.Dates;

import java.time.Instant;

/**
 * Tests for reading the dates feeds send (Dates.java), run on a computer:
 *
 *     javac -d /tmp/dates app/src/app/personal/launcher/Dates.java tests/DatesTest.java
 *     java -cp /tmp/dates DatesTest
 *
 * What must hold: every spelling below gives the moment beside it, and text that is not a date gives 0
 * (the caller then uses the time the feed was fetched).
 */
public class DatesTest {
    static int n, failed;

    static void is(String in, String want) {
        n++;
        long t = Dates.parse(in);
        String got = t == 0 ? "0" : Instant.ofEpochMilli(t).toString();
        if (!got.equals(want)) {
            failed++;
            System.out.println("FAIL " + in + " gave " + got + ", wanted " + want);
        } else System.out.println("  ok " + in);
    }

    public static void main(String[] args) {
        String at = "2026-12-19T02:46:14Z";
        // RFC 822, as RSS asks for
        is("Sat, 19 Dec 2026 02:46:14 GMT", at);
        is("Sat, 19 Dec 2026 02:46:14 +0000", at);
        is("Sat, 19 Dec 2026 02:46:14 -0700", "2026-12-19T09:46:14Z");
        is("Sat, 19 Dec 2026 02:46:14 EST", "2026-12-19T07:46:14Z");
        is("19 Dec 2026 02:46:14 +0100", "2026-12-19T01:46:14Z");
        is("Sat, 19 Dec 26 02:46:14 GMT", at);
        is("Fri, 19 Dec 2026 02:46:14 +0000", at); // wrong weekday
        is("Sat, 19 Dec 2026 02:46 GMT", "2026-12-19T02:46:00Z");
        // 4.6.1: zone spellings that used to give no date at all
        is("Sat, 19 Dec 2026 02:46:14 Z", at);
        is("Sat, 19 Dec 2026 02:46:14 UT", at);
        is("Sat, 19 Dec 2026 02:46 UT", "2026-12-19T02:46:00Z");
        is("Sat, 19 Dec 2026 02:46:14 +01:00", "2026-12-19T01:46:14Z");
        is("Sat, 19 Dec 2026 02:46:14 -07:00", "2026-12-19T09:46:14Z");
        is("Sat, 19 Dec 2026 02:46:14", at);
        // ISO 8601, as Atom and JSON Feed ask for
        is("2026-12-19T02:46:14Z", at);
        is("2026-12-19T02:46:14+00:00", at);
        is("2026-12-19T02:46:14.123+0100", "2026-12-19T01:46:14.123Z");
        is("2026-12-19T02:46:14", at);
        is("2026-12-19 02:46:14", at);
        is("2026-12-19 02:46:14 +0000", at);
        is("2026-12-19", "2026-12-19T00:00:00Z");
        // not dates
        is(null, "0");
        is("", "0");
        is("null", "0");
        is("yesterday", "0");
        is("Sat, 19 Dec 2026", "0");
        System.out.println(failed == 0 ? "DatesTest: all " + n + " checks passed" : "DatesTest: " + failed + " of " + n + " FAILED");
        if (failed != 0) System.exit(1);
    }
}
