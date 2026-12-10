package app.personal.launcher;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
final class Units {
    private static final Map<String, U> MAP = new HashMap();
    private static final Pattern P;

    private static final class U {
        final double factor;
        final String kind;
        final String label;

        U(String str, String str2, double d) {
            this.kind = str;
            this.label = str2;
            this.factor = d;
        }
    }

    static {
        add("len", "m", 1.0d, "m", "meter", "meters", "metre", "metres");
        add("len", "km", 1000.0d, "km", "kilometer", "kilometers", "kilometre", "kilometres");
        add("len", "cm", 0.01d, "cm", "centimeter", "centimeters", "centimetre", "centimetres");
        add("len", "mm", 0.001d, "mm", "millimeter", "millimeters", "millimetre", "millimetres");
        add("len", "mi", 1609.344d, "mi", "mile", "miles");
        add("len", "ft", 0.3048d, "ft", "foot", "feet");
        add("len", "in", 0.0254d, "in", "inch", "inches");
        add("len", "yd", 0.9144d, "yd", "yard", "yards");
        add("mass", "kg", 1.0d, "kg", "kilogram", "kilograms", "kilo", "kilos");
        add("mass", "g", 0.001d, "g", "gram", "grams");
        add("mass", "mg", 1.0E-6d, "mg", "milligram", "milligrams");
        add("mass", "lb", 0.45359237d, "lb", "lbs", "pound", "pounds");
        add("mass", "oz", 0.028349523125d, "oz", "ounce", "ounces");
        add("mass", "st", 6.35029318d, "stone", "stones");
        add("vol", "L", 1.0d, "l", "liter", "liters", "litre", "litres");
        add("vol", "mL", 0.001d, "ml", "milliliter", "milliliters", "millilitre", "millilitres");
        add("vol", "gal", 3.785411784d, "gal", "gallon", "gallons");
        add("vol", "qt", 0.946352946d, "qt", "quart", "quarts");
        add("vol", "pt", 0.473176473d, "pint", "pints");
        add("vol", "cup", 0.2365882365d, "cup", "cups");
        add("vol", "fl oz", 0.0295735295625d, "floz", "fl oz", "fluid ounce", "fluid ounces");
        add("vol", "tbsp", 0.01478676478125d, "tbsp", "tablespoon", "tablespoons");
        add("vol", "tsp", 0.00492892159375d, "tsp", "teaspoon", "teaspoons");
        add("speed", "m/s", 1.0d, "m/s", "mps");
        add("speed", "km/h", 0.2777777777777778d, "km/h", "kph", "kmh", "kmph");
        add("speed", "mph", 0.44704d, "mph");
        add("speed", "kn", 0.514444d, "kn", "knot", "knots");
        add("data", "B", 1.0d, "b", "byte", "bytes");
        add("data", "KB", 1000.0d, "kb", "kilobyte", "kilobytes");
        add("data", "MB", 1000000.0d, "mb", "megabyte", "megabytes");
        add("data", "GB", 1.0E9d, "gb", "gigabyte", "gigabytes");
        add("data", "TB", 1.0E12d, "tb", "terabyte", "terabytes");
        add("temp", "°C", 1.0d, "c", "°c", "celsius", "degc");
        add("temp", "°F", 1.0d, "f", "°f", "fahrenheit", "degf");
        add("temp", "K", 1.0d, "k", "kelvin");
        add("time", "s", 1.0d, "s", "sec", "second", "seconds");
        add("time", "min", 60.0d, "min", "mins", "minute", "minutes");
        add("time", "h", 3600.0d, "h", "hr", "hrs", "hour", "hours");
        add("time", "days", 86400.0d, "day", "days");
        add("time", "weeks", 604800.0d, "week", "weeks");
        P = Pattern.compile("^\\s*(-?[0-9]*\\.?[0-9]+)\\s*([a-z°/ ]+?)\\s+(?:to|in|into|as|->|=)\\s+([a-z°/ ]+?)\\s*$");
    }

    private Units() {
    }

    private static void add(String str, String str2, double d, String... strArr) {
        U u = new U(str, str2, d);
        for (String str3 : strArr) {
            MAP.put(str3, u);
        }
    }

    static String convert(String str) {
        if (str == null || str.length() > 60) {
            return null;
        }
        Matcher matcher = P.matcher(str.toLowerCase(Locale.ROOT));
        if (!matcher.matches()) {
            return null;
        }
        try {
            double parseDouble = Double.parseDouble(matcher.group(1));
            U u = MAP.get(matcher.group(2).trim());
            U u2 = MAP.get(matcher.group(3).trim());
            if (u == null || u2 == null || !u.kind.equals(u2.kind)) {
                return null;
            }
            if (u.kind.equals("temp")) {
                if (u.label.equals("°F")) {
                    parseDouble = ((parseDouble - 32.0d) * 5.0d) / 9.0d;
                } else if (u.label.equals("K")) {
                    parseDouble -= 273.15d;
                }
                if (u2.label.equals("°F")) {
                    parseDouble = ((parseDouble * 9.0d) / 5.0d) + 32.0d;
                } else if (u2.label.equals("K")) {
                    parseDouble += 273.15d;
                }
            } else {
                parseDouble = (parseDouble * u.factor) / u2.factor;
            }
            if (Math.abs(parseDouble) < 1000000.0d && (parseDouble == 0.0d || Math.abs(parseDouble) >= 1.0E-4d)) {
                parseDouble = Math.rint(parseDouble * 1000.0d) / 1000.0d;
            }
            return Calc.format(parseDouble) + ((u2.label.startsWith("°") || u2.label.equals("K")) ? "" : " ") + u2.label;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
