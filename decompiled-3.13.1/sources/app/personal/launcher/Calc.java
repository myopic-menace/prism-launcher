package app.personal.launcher;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Locale;

/* loaded from: classes.dex */
public final class Calc {
    private boolean complex;
    private int pos;
    private final String s;

    private Calc(String str) {
        this.s = str;
    }

    private boolean barePercent(int i) {
        if (this.pos - i < 2 || this.s.charAt(this.pos - 1) != '%') {
            return false;
        }
        while (i < this.pos - 1) {
            char charAt = this.s.charAt(i);
            if (!Character.isDigit(charAt) && charAt != '.') {
                return false;
            }
            i++;
        }
        return true;
    }

    public static String eval(String str) {
        if (str == null) {
            return null;
        }
        String replace = str.toLowerCase(Locale.ROOT).replace(" ", "").replace(",", "").replace((char) 215, '*').replace((char) 247, '/').replace((char) 8722, '-');
        if (replace.length() < 2 || replace.length() > 80) {
            return null;
        }
        boolean z = false;
        for (int i = 0; i < replace.length(); i++) {
            if (Character.isDigit(replace.charAt(i))) {
                z = true;
            }
        }
        if (!z) {
            return null;
        }
        String substring = replace.endsWith("=") ? replace.substring(0, replace.length() - 1) : replace;
        Calc calc = new Calc(substring);
        try {
            double expr = calc.expr();
            if (calc.pos != substring.length() || !calc.complex) {
                return null;
            }
            if (Double.isNaN(expr) || Double.isInfinite(expr)) {
                return null;
            }
            return format(expr);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private double expr() {
        char charAt;
        int i = this.pos;
        double term = term();
        boolean barePercent = barePercent(i);
        while (this.pos < this.s.length() && ((charAt = this.s.charAt(this.pos)) == '+' || charAt == '-')) {
            this.pos++;
            this.complex = true;
            int i2 = this.pos;
            double term2 = term();
            boolean barePercent2 = barePercent(i2);
            if (barePercent2 && !barePercent) {
                term2 *= term;
            }
            term = charAt == '+' ? term + term2 : term - term2;
            barePercent &= barePercent2;
        }
        return term;
    }

    static String format(double d) {
        return (Math.abs(d - Math.rint(d)) >= 1.0E-9d || Math.abs(d) >= 1.0E15d) ? new BigDecimal(d).round(new MathContext(10)).stripTrailingZeros().toPlainString() : String.valueOf((long) Math.rint(d));
    }

    private double power() {
        double unary = unary();
        if (this.pos >= this.s.length() || this.s.charAt(this.pos) != '^') {
            return unary;
        }
        this.pos++;
        this.complex = true;
        return Math.pow(unary, power());
    }

    private double primary() {
        if (this.pos >= this.s.length()) {
            throw new IllegalArgumentException();
        }
        char charAt = this.s.charAt(this.pos);
        if (charAt == '(') {
            this.pos++;
            this.complex = true;
            double expr = expr();
            if (this.pos >= this.s.length() || this.s.charAt(this.pos) != ')') {
                throw new IllegalArgumentException();
            }
            this.pos++;
            return expr;
        }
        if (Character.isDigit(charAt) || charAt == '.') {
            int i = this.pos;
            while (this.pos < this.s.length() && (Character.isDigit(this.s.charAt(this.pos)) || this.s.charAt(this.pos) == '.')) {
                this.pos++;
            }
            return Double.parseDouble(this.s.substring(i, this.pos));
        }
        if (Character.isLetter(charAt)) {
            int i2 = this.pos;
            while (this.pos < this.s.length() && Character.isLetter(this.s.charAt(this.pos))) {
                this.pos++;
            }
            String substring = this.s.substring(i2, this.pos);
            if (substring.equals("pi")) {
                return 3.141592653589793d;
            }
            if (substring.equals("e")) {
                return 2.718281828459045d;
            }
            if (this.pos < this.s.length() && this.s.charAt(this.pos) == '(') {
                this.pos++;
                double expr2 = expr();
                if (this.pos >= this.s.length() || this.s.charAt(this.pos) != ')') {
                    throw new IllegalArgumentException();
                }
                this.pos++;
                this.complex = true;
                if (substring.equals("sqrt")) {
                    return Math.sqrt(expr2);
                }
                if (substring.equals("sin")) {
                    return Math.sin(Math.toRadians(expr2));
                }
                if (substring.equals("cos")) {
                    return Math.cos(Math.toRadians(expr2));
                }
                if (substring.equals("tan")) {
                    return Math.tan(Math.toRadians(expr2));
                }
                if (substring.equals("ln")) {
                    return Math.log(expr2);
                }
                if (substring.equals("log")) {
                    return Math.log10(expr2);
                }
                if (substring.equals("abs")) {
                    return Math.abs(expr2);
                }
                if (substring.equals("round")) {
                    return Math.rint(expr2);
                }
            }
        }
        throw new IllegalArgumentException();
    }

    private double term() {
        double power = power();
        while (this.pos < this.s.length()) {
            char charAt = this.s.charAt(this.pos);
            if (charAt != '*') {
                if (charAt != '/') {
                    break;
                }
                this.pos++;
                this.complex = true;
                power /= power();
            } else {
                this.pos++;
                this.complex = true;
                power *= power();
            }
        }
        return power;
    }

    private double unary() {
        if (this.pos < this.s.length()) {
            char charAt = this.s.charAt(this.pos);
            if (charAt == '-') {
                this.pos++;
                return -unary();
            }
            if (charAt == '+') {
                this.pos++;
                return unary();
            }
        }
        double primary = primary();
        while (this.pos < this.s.length() && this.s.charAt(this.pos) == '%') {
            this.pos++;
            this.complex = true;
            primary /= 100.0d;
        }
        return primary;
    }
}
