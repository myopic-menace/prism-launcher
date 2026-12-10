package app.personal.launcher;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "5 km in miles", "72 f to c", "2 cups in ml" for the search bar. */
final class Units {
    private Units() {}

    private static final class U {
        final String kind, label;
        final double factor; // to the base unit of its kind
        U(String kind, String label, double factor) {
            this.kind = kind;
            this.label = label;
            this.factor = factor;
        }
    }

    private static final Map<String, U> MAP = new HashMap<String, U>();

    private static void add(String kind, String label, double f, String... names) {
        U u = new U(kind, label, f);
        for (String n : names) MAP.put(n, u);
    }

    static {
        add("len", "m", 1, "m", "meter", "meters", "metre", "metres");
        add("len", "km", 1000, "km", "kilometer", "kilometers", "kilometre", "kilometres");
        add("len", "cm", 0.01, "cm", "centimeter", "centimeters", "centimetre", "centimetres");
        add("len", "mm", 0.001, "mm", "millimeter", "millimeters", "millimetre", "millimetres");
        add("len", "mi", 1609.344, "mi", "mile", "miles");
        add("len", "ft", 0.3048, "ft", "foot", "feet");
        add("len", "in", 0.0254, "in", "inch", "inches");
        add("len", "yd", 0.9144, "yd", "yard", "yards");
        add("mass", "kg", 1, "kg", "kilogram", "kilograms", "kilo", "kilos");
        add("mass", "g", 0.001, "g", "gram", "grams");
        add("mass", "mg", 0.000001, "mg", "milligram", "milligrams");
        add("mass", "lb", 0.45359237, "lb", "lbs", "pound", "pounds");
        add("mass", "oz", 0.028349523125, "oz", "ounce", "ounces");
        add("mass", "st", 6.35029318, "stone", "stones");
        add("vol", "L", 1, "l", "liter", "liters", "litre", "litres");
        add("vol", "mL", 0.001, "ml", "milliliter", "milliliters", "millilitre", "millilitres");
        add("vol", "gal", 3.785411784, "gal", "gallon", "gallons");
        add("vol", "qt", 0.946352946, "qt", "quart", "quarts");
        add("vol", "pt", 0.473176473, "pint", "pints");
        add("vol", "cup", 0.2365882365, "cup", "cups");
        add("vol", "fl oz", 0.0295735295625, "floz", "fl oz", "fluid ounce", "fluid ounces");
        add("vol", "tbsp", 0.01478676478125, "tbsp", "tablespoon", "tablespoons");
        add("vol", "tsp", 0.00492892159375, "tsp", "teaspoon", "teaspoons");
        add("speed", "m/s", 1, "m/s", "mps");
        add("speed", "km/h", 1000 / 3600.0, "km/h", "kph", "kmh", "kmph");
        add("speed", "mph", 0.44704, "mph");
        add("speed", "kn", 0.514444, "kn", "knot", "knots");
        add("data", "B", 1, "b", "byte", "bytes");
        add("data", "KB", 1000, "kb", "kilobyte", "kilobytes");
        add("data", "MB", 1e6, "mb", "megabyte", "megabytes");
        add("data", "GB", 1e9, "gb", "gigabyte", "gigabytes");
        add("data", "TB", 1e12, "tb", "terabyte", "terabytes");
        add("temp", "°C", 1, "c", "°c", "celsius", "degc");
        add("temp", "°F", 1, "f", "°f", "fahrenheit", "degf");
        add("temp", "K", 1, "k", "kelvin");
        add("time", "s", 1, "s", "sec", "second", "seconds");
        add("time", "min", 60, "min", "mins", "minute", "minutes");
        add("time", "h", 3600, "h", "hr", "hrs", "hour", "hours");
        add("time", "days", 86400, "day", "days");
        add("time", "weeks", 604800, "week", "weeks");
    }

    private static final Pattern P = Pattern.compile(
            "^\\s*(-?[0-9]*\\.?[0-9]+)\\s*([a-z°/ ]+?)\\s+(?:to|in|into|as|->|=)\\s+([a-z°/ ]+?)\\s*$");

    /** @return e.g. "3.10686 mi", or null when the text is not a conversion. */
    static String convert(String input) {
        if (input == null || input.length() > 60) return null;
        Matcher m = P.matcher(input.toLowerCase(Locale.ROOT));
        if (!m.matches()) return null;
        double v;
        try {
            v = Double.parseDouble(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
        U a = MAP.get(m.group(2).trim()), b = MAP.get(m.group(3).trim());
        if (a == null || b == null || !a.kind.equals(b.kind)) return null;
        double out;
        if (a.kind.equals("temp")) {
            double c = a.label.equals("°F") ? (v - 32) * 5 / 9 : (a.label.equals("K") ? v - 273.15 : v);
            out = b.label.equals("°F") ? c * 9 / 5 + 32 : (b.label.equals("K") ? c + 273.15 : c);
        } else {
            out = v * a.factor / b.factor;
        }
        String num = Calc.format(Math.abs(out) >= 1e6 || (out != 0 && Math.abs(out) < 1e-4) ? out : Math.rint(out * 1e3) / 1e3);
        return num + (b.label.startsWith("°") || b.label.equals("K") ? "" : " ") + b.label;
    }
}
