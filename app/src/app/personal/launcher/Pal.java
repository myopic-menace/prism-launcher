package app.personal.launcher;

import android.content.Context;
import android.graphics.Color;

/** Colour roles: Duskfall, its one dark palette. */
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

    /** Prism's own screens (Settings, Feeds, sheets): Duskfall, on its quiet backdrop (no glow: the old "Sky glow" setting is gone). */
    public static Pal pane(Context c) {
        return new Pal(c, false, true);
    }

    private Pal(Context c, boolean glow) {
        this(c, glow, glow);
    }

    private Pal(Context c, boolean glow, boolean disc) {
        this.glow = glow;
        this.disc = disc;
        // Duskfall is dark only: there is no light mode, whatever the phone's setting
        night = true;
        accent = Aurora.ACCENT;
        onAccent = Aurora.INK;
        homeAccent = Aurora.ACCENT;
        text = Aurora.TEXT;
        text2 = Aurora.SUB;
        text3 = Aurora.MUTE;
        divider = Aurora.LINE;
        cardStroke = Aurora.EDGE;
        paneBg = Aurora.SKY;
        danger = Aurora.LOW;
        onDanger = Aurora.INK;
        if (disc) {
            // Prism's own screens: raised surfaces on the Duskfall backdrop, the gradient for primary
            // actions, key numbers and active markers, the soft accent for secondary links
            accentSoft = 0x14FFFFFF;  // white 8%: the wash behind a chosen row
            scrim = 0x99000103;       // the dimmed screen under a sheet or dialog
            card = Aurora.GLASS_SOLID;
            surface = Aurora.SHEET_FILL; // dialogs and menus
            field = 0x0FFFFFFF;       // white 6%: text fields
            return;
        }
        // Home, the drawer and search, over the wallpaper: nothing is blurred behind them, so
        // surfaces use the standard's no-blur fill (#0A0E18) and keep their shading
        accentSoft = Util.withAlpha(accent, 0x38);
        scrim = 0xB8000000 | (Aurora.SKY & 0x00FFFFFF);
        card = Aurora.GLASS_SOLID;
        surface = Aurora.SHEET_FILL;
        field = Aurora.GLASS_SOLID;
    }
}
