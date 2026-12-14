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
    /** Noctilucent Glow: the ribbon-of-light backdrop behind Prism's own screens (see {@link GlowDrawable}). */
    public final boolean glow;
    /** The Frostline look: dark slate, solid cards with a 1px ice edge, aqua accent (Prism's own screens in dark mode). */
    public final boolean disc;

    /** Home, the drawer and search: the user's theme. */
    public static Pal of(Context c) {
        return new Pal(c, false);
    }

    /** Prism's own screens (Settings, Feeds, sheets): the Discovery look in dark mode, over the Glow backdrop when that is on. */
    public static Pal pane(Context c) {
        boolean night = Util.isNight(c);
        return new Pal(c, night && LauncherApp.I.prefs.glow(), night);
    }

    private Pal(Context c, boolean glow) {
        this(c, glow, glow);
    }

    private Pal(Context c, boolean glow, boolean disc) {
        this.glow = glow;
        this.disc = disc;
        night = Util.isNight(c);
        if (disc) {
            // Frostline (Noctilucent Zen on dark slate): solid surfaces step up evenly, every edge is ice at 16%.
            accent = 0xFFA8E4F2;      // aqua
            onAccent = 0xFF0F1626;    // void
            accentSoft = 0xFF3A4660;  // slate tile: icon squares behind aqua glyphs
            homeAccent = accent;
            text = 0xFFF0F4FA;
            text2 = 0xFFCAD4E5;
            text3 = 0xFFA9B5C8;
            scrim = 0xB8070B16;
            card = glow ? 0xE61F2B42 : 0xFF1F2B42;  // solid card; a touch of the Glow shows through when it is on
            cardStroke = 0x29D3EFF7;  // ice edge, 16%
            surface = 0xFF212D44;     // raised: sheets, dialogs, menus
            divider = 0x1AD3EFF7;     // ice, 10%
            field = 0xFF172136;       // sunken
            paneBg = 0xFF0F1626;
            danger = 0xFFEFA8C8;
            onDanger = 0xFF2A1016;
            return;
        }
        danger = Rows.RED;
        onDanger = Color.WHITE;
        int theme = LauncherApp.I.prefs.theme();
        if (theme == Prefs.THEME_CYAN) {
            accent = night ? 0xFFA8E4F2 : 0xFF0B7A85;
            onAccent = night ? 0xFF06222A : Color.WHITE;
        } else if (theme == Prefs.THEME_MONO) {
            accent = night ? 0xFFE6EBF5 : 0xFF2A2F3A;
            onAccent = night ? 0xFF10131A : Color.WHITE;
        } else {
            accent = c.getColor(night ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
            onAccent = night ? c.getColor(android.R.color.system_accent1_900) : Color.WHITE;
        }
        accentSoft = Util.withAlpha(accent, 0x38);
        if (theme == Prefs.THEME_CYAN) homeAccent = 0xFFA8E4F2;
        else if (theme == Prefs.THEME_MONO) homeAccent = 0xFFE6EBF5;
        else homeAccent = c.getColor(android.R.color.system_accent1_200);
        if (night) {
            // Frostline over the wallpaper: solid slate result groups with the ice edge; only the dock and
            // the search field are glass, so the wallpaper never shows through text
            text = 0xFFF0F4FA;
            text2 = 0xFFCAD4E5;
            text3 = 0xFFA9B5C8;
            scrim = 0xB8070B16;
            card = 0xF21F2B42;
            cardStroke = 0x29D3EFF7;
            surface = 0xF5212D44;
            divider = 0x1AD3EFF7;
            field = 0xFF172136;
            paneBg = 0xFF0F1626;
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
