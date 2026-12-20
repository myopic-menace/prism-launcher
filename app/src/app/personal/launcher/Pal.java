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
    /** Aurora glow: the band of aurora light in the Afterglow backdrop behind Prism's own screens (see {@link AuroraSky}). */
    public final boolean glow;
    /** The Aurora look (Afterglow backdrop, Open layout, teal accent) on Prism's own screens in dark mode. */
    public final boolean disc;

    /** Home, the drawer and search: the user's theme. */
    public static Pal of(Context c) {
        return new Pal(c, false);
    }

    /** Prism's own screens (Settings, Feeds, sheets): Skyglass, which is dark only, with its glow when "Sky glow" is on. */
    public static Pal pane(Context c) {
        return new Pal(c, LauncherApp.I.prefs.glow(), true);
    }

    private Pal(Context c, boolean glow) {
        this(c, glow, glow);
    }

    private Pal(Context c, boolean glow, boolean disc) {
        this.glow = glow;
        this.disc = disc;
        night = disc || Util.isNight(c);
        if (disc) {
            // Skyglass: frosted glass cards on the dark sky, the aurora for the one main action and
            // the current choice, soft mint for secondary links and glyphs.
            accent = Aurora.ACCENT;
            onAccent = Aurora.INK;
            accentSoft = 0x1AFFFFFF;  // white 10%: the wash behind a pressed or chosen row
            homeAccent = accent;
            text = Aurora.TEXT;
            text2 = Aurora.SUB;
            text3 = Aurora.MUTE;
            scrim = 0x8002040E;       // the dimmed screen under a sheet (rgba(2,4,14,.5))
            card = Aurora.GLASS_SOLID;
            cardStroke = Aurora.EDGE;
            surface = 0xF5131A33;     // dialogs and menus drawn without the glass panel
            divider = Aurora.LINE;
            field = 0x0FFFFFFF;       // white 6%: text fields
            paneBg = AuroraSky.BOTTOM;
            danger = Aurora.LOW;
            onDanger = 0xFF2A1016;
            return;
        }
        danger = Rows.RED;
        onDanger = Color.WHITE;
        int theme = LauncherApp.I.prefs.theme();
        if (theme == Prefs.THEME_CYAN) {
            // Skyglass's soft mint at night
            accent = night ? Aurora.ACCENT : 0xFF0B7A85;
            onAccent = night ? Aurora.INK : Color.WHITE;
        } else if (theme == Prefs.THEME_MONO) {
            accent = night ? 0xFFE6EBF5 : 0xFF2A2F3A;
            onAccent = night ? 0xFF10131A : Color.WHITE;
        } else {
            accent = c.getColor(night ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
            onAccent = night ? c.getColor(android.R.color.system_accent1_900) : Color.WHITE;
        }
        accentSoft = Util.withAlpha(accent, 0x38);
        if (theme == Prefs.THEME_CYAN) homeAccent = Aurora.ACCENT;
        else if (theme == Prefs.THEME_MONO) homeAccent = 0xFFE6EBF5;
        else homeAccent = c.getColor(android.R.color.system_accent1_200);
        if (night) {
            // Skyglass over the wallpaper: dense deep-blue glass for groups (the wallpaper never shows
            // through text), a 1px white edge, white text with soft blue-grey for the rest
            text = Aurora.TEXT;
            text2 = Aurora.SUB;
            text3 = Aurora.MUTE;
            scrim = 0xB8050814;
            card = 0xF0131A33;
            cardStroke = Aurora.EDGE;
            surface = 0xF5131A33;
            divider = Aurora.LINE;
            field = 0xFF131A33;
            paneBg = AuroraSky.BOTTOM;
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
