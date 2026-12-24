package app.personal.launcher;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Locale;

/** Tiny expression evaluator for the search bar. */
public final class Calc {
    private final String s;
    private int pos;
    private boolean complex;

    private Calc(String s) {
        this.s = s;
    }

    /** @return formatted result, or null if the text is not a calculation worth showing. */
    public static String eval(String input) {
        if (input == null) return null;
        input = Phrases.sum(input);
        // a phone number ("555-123-4567") or a date ("2026-12-13", "12/25/2026") is not a sum
        if (NOT_A_SUM.matcher(input.trim()).matches()) return null;
        String t = input.toLowerCase(Locale.ROOT).replace(" ", "").replace(",", "").replace('×', '*')
                .replace('÷', '/').replace('−', '-');
        if (t.length() < 2 || t.length() > 80) return null;
        boolean hasDigit = false;
        for (int i = 0; i < t.length(); i++) if (Character.isDigit(t.charAt(i))) hasDigit = true;
        if (!hasDigit) return null;
        if (t.endsWith("=")) t = t.substring(0, t.length() - 1);
        Calc c = new Calc(t);
        try {
            double v = c.expr();
            if (c.pos != t.length() || !c.complex) return null;
            if (Double.isNaN(v) || Double.isInfinite(v)) return null;
            return format(v);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static final java.util.regex.Pattern NOT_A_SUM = java.util.regex.Pattern.compile(
            "\\d{3}-\\d{4}|(?:\\+?\\d{1,3}[ -]?)?\\(?\\d{3}\\)?[ -]?\\d{3}-\\d{4}|\\d{4}([-/.])\\d{1,2}\\1\\d{1,2}|\\d{1,2}([-/.])\\d{1,2}\\2\\d{4}|\\d{1,2}/\\d{1,2}/\\d{2}");

    static String format(double v) {
        double size = Math.abs(v);
        // a hair off a whole number is rounding, but near nothing it can be the answer (1/3000000000)
        if (Math.abs(v - Math.rint(v)) < (size < 0.5 ? 1e-13 : 1e-9) && size < 1e15) return String.valueOf((long) Math.rint(v));
        // ten digits, or as many as it takes to show the decimals of a large number
        int whole = size < 1 ? 1 : (int) Math.floor(Math.log10(size)) + 1;
        return new BigDecimal(v).round(new MathContext(Math.max(10, Math.min(15, whole + 4)))).stripTrailingZeros().toPlainString();
    }

    private double expr() {
        int start = pos;
        double v = term();
        boolean pct = barePercent(start);
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c != '+' && c != '-') break;
            pos++;
            complex = true;
            int from = pos;
            double t = term();
            boolean tPct = barePercent(from);
            // "50 + 10%" means 50 plus 10% of 50 (55), as on a pocket calculator
            if (tPct && !pct) t *= v;
            v = c == '+' ? v + t : v - t;
            pct &= tPct;
        }
        return v;
    }

    /** Whether the term just read (from {@code from} to here) is a plain number followed by %. */
    private boolean barePercent(int from) {
        if (pos - from < 2 || s.charAt(pos - 1) != '%') return false;
        for (int i = from; i < pos - 1; i++) {
            char ch = s.charAt(i);
            if (!Character.isDigit(ch) && ch != '.') return false;
        }
        return true;
    }

    private double term() {
        double v = power();
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '*') {
                pos++;
                complex = true;
                v *= power();
            } else if (c == '/') {
                pos++;
                complex = true;
                v /= power();
            } else break;
        }
        return v;
    }

    /** A sign applies after powers, as on paper: -2^2 is -4. */
    private double power() {
        if (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '-') {
                pos++;
                return -power();
            }
            if (c == '+') {
                pos++;
                return power();
            }
        }
        double b = unary();
        if (pos < s.length() && s.charAt(pos) == '^') {
            pos++;
            complex = true;
            return Math.pow(b, power());
        }
        return b;
    }

    private double unary() {
        double v = primary();
        while (pos < s.length() && (s.charAt(pos) == '%' || s.charAt(pos) == '!')) {
            complex = true;
            if (s.charAt(pos++) == '%') {
                v /= 100.0;
            } else {
                if (v < 0 || v > 20 || v != Math.rint(v)) throw new IllegalArgumentException();
                double f = 1;
                for (int i = 2; i <= v; i++) f *= i;
                v = f;
            }
        }
        return v;
    }

    private double primary() {
        if (pos >= s.length()) throw new IllegalArgumentException();
        char c = s.charAt(pos);
        if (c == '(') {
            pos++;
            complex = true;
            double v = expr();
            if (pos >= s.length() || s.charAt(pos) != ')') throw new IllegalArgumentException();
            pos++;
            return v;
        }
        if (Character.isDigit(c) || c == '.') {
            int st = pos;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
            return Double.parseDouble(s.substring(st, pos));
        }
        if (Character.isLetter(c)) {
            int st = pos;
            while (pos < s.length() && Character.isLetter(s.charAt(pos))) pos++;
            String id = s.substring(st, pos);
            if (id.equals("pi")) return Math.PI;
            if (id.equals("e")) return Math.E;
            if (pos < s.length() && s.charAt(pos) == '(') {
                pos++;
                double a = expr();
                if (pos >= s.length() || s.charAt(pos) != ')') throw new IllegalArgumentException();
                pos++;
                complex = true;
                if (id.equals("sqrt")) return Math.sqrt(a);
                if (id.equals("sin")) return Math.sin(Math.toRadians(a));
                if (id.equals("cos")) return Math.cos(Math.toRadians(a));
                if (id.equals("tan")) return Math.tan(Math.toRadians(a));
                if (id.equals("ln")) return Math.log(a);
                if (id.equals("log")) return Math.log10(a);
                if (id.equals("abs")) return Math.abs(a);
                if (id.equals("round")) return Math.rint(a);
            }
        }
        throw new IllegalArgumentException();
    }
}
