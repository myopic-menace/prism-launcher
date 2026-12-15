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

    /** Prism's own screens (Settings, Feeds, sheets): the Aurora look in dark mode, with the band of light when Aurora glow is on. */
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
            // Aurora (Afterglow + Open): no boxes on the teal-slate backdrop, hairlines between rows, a teal accent.
            // The thick teal-blue-violet aurora is kept for sliders, progress bars, rings and charts (see Aurora).
            accent = Aurora.TEAL;
            onAccent = Aurora.INK;
            accentSoft = 0x1A5EE9D4;  // teal 10%: the wash behind a selected choice
            homeAccent = accent;
            text = Aurora.TEXT;
            text2 = Aurora.SUB;
            text3 = Aurora.MUTE;
            scrim = 0xB8050A12;
            card = glow ? 0x8C0E1926 : 0xB30E1926;  // the few things that stay framed (choice cards, previews)
            cardStroke = Aurora.EDGE;
            surface = 0xFA132230;     // raised: sheets, dialogs, menus (the Discovery window's teal-slate)
            divider = Aurora.LINE;
            field = 0x14FFFFFF;       // white 8%: text fields and empty tracks
            paneBg = AuroraSky.BOTTOM;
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
