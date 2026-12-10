package app.personal.launcher;

import android.content.Context;
import android.graphics.Color;

/** Colour roles for panes. Dynamic (Material You) accent, translucent glass surfaces. */
public final class Pal {
    public final boolean night;
    public final int accent, accentSoft, onAccent, homeAccent;
    public final int text, text2, text3;
    public final int scrim, card, cardStroke, surface, divider, field, paneBg;
    /** Destructive actions, and text on them. */
    public final int danger, onDanger;
    /** Noctilucent Glow: navy glass over the glow backdrop (see {@link GlowDrawable}). */
    public final boolean glow;

    /** Home, the drawer and search: the user's theme. */
    public static Pal of(Context c) {
        return new Pal(c, false);
    }

    /** Prism's own screens (Settings, Feeds, sheets): Noctilucent Glow when it is on and the phone is in dark mode. */
    public static Pal pane(Context c) {
        return new Pal(c, Util.isNight(c) && LauncherApp.I.prefs.glow());
    }

    private Pal(Context c, boolean glow) {
        this.glow = glow;
        night = Util.isNight(c);
        if (glow) {
            // Every text colour keeps at least 7:1 against the brightest point of the glow behind it.
            accent = 0xFFBFD2FF;      // periwinkle
            onAccent = 0xFF17263E;
            accentSoft = 0x2EBFD2FF;
            homeAccent = accent;
            text = 0xFFF0F4FA;
            text2 = 0xFFCAD4E5;
            text3 = 0xFFB7C2D6;
            scrim = 0xB8080A0E;
            card = 0xB01A2340;        // navy glass, 69%
            cardStroke = 0x3DD3EFF7;  // ice rim
            surface = 0xE01A2340;
            divider = 0x1FD3EFF7;
            field = 0xD10F1629;
            paneBg = 0xFF0C1220;
            danger = 0xFFEFA8C8;      // rose: red on navy fell below 7:1
            onDanger = 0xFF17263E;
            return;
        }
        danger = Rows.RED;
        onDanger = Color.WHITE;
        int theme = LauncherApp.I.prefs.theme();
        if (theme == Prefs.THEME_CYAN) {
            accent = night ? 0xFF7FE3EA : 0xFF0B7A85;
            onAccent = night ? 0xFF06222A : Color.WHITE;
        } else if (theme == Prefs.THEME_MONO) {
            accent = night ? 0xFFE6EBF5 : 0xFF2A2F3A;
            onAccent = night ? 0xFF10131A : Color.WHITE;
        } else {
            accent = c.getColor(night ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
            onAccent = night ? c.getColor(android.R.color.system_accent1_900) : Color.WHITE;
        }
        accentSoft = Util.withAlpha(accent, 0x38);
        if (theme == Prefs.THEME_CYAN) homeAccent = 0xFF7FE3EA;
        else if (theme == Prefs.THEME_MONO) homeAccent = 0xFFE6EBF5;
        else homeAccent = c.getColor(android.R.color.system_accent1_200);
        if (night) {
            text = 0xFFFFFFFF;
            text2 = 0xBFFFFFFF;
            text3 = 0x80FFFFFF;
            scrim = 0xB8080A0E;
            card = 0x29FFFFFF;
            cardStroke = 0x3DFFFFFF;
            surface = 0xF2181A1F;
            divider = 0x24FFFFFF;
            field = 0x33FFFFFF;
            paneBg = 0xFF0B0C10;
        } else {
            text = 0xFF101216;
            text2 = 0xBF101216;
            text3 = 0x80101216;
            scrim = 0xB8F2F4F8;
            card = 0xA6FFFFFF;
            cardStroke = 0x80FFFFFF;
            surface = 0xF5FAFBFD;
            divider = 0x1F000000;
            field = 0x66FFFFFF;
            paneBg = 0xFFF2F3F7;
        }
    }
}
