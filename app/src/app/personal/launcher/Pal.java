package app.personal.launcher;

import android.content.Context;

/** Colour roles: Duskfall, its one dark palette. */
public final class Pal {
    public final int accent, accentSoft, onAccent, homeAccent;
    public final int text, text2, text3;
    public final int scrim, card, cardStroke, surface, divider, field, paneBg;
    /** Destructive actions, and text on them. */
    public final int danger, onDanger;
    /** Prism's own screens (see {@link #pane}); false over the wallpaper. */
    public final boolean disc;

    /** Home, its menus and the drawer. */
    public static Pal of(Context c) {
        return new Pal(false);
    }

    /** Prism's own screens (Settings, Feeds, search, sheets), on the quiet Duskfall backdrop. */
    public static Pal pane(Context c) {
        return new Pal(true);
    }

    private Pal(boolean disc) {
        this.disc = disc;
        // Duskfall is dark only: there is no light mode, whatever the phone's setting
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
            card = Raised.CARD_SOLID;
            surface = Aurora.SHEET_FILL; // dialogs and menus
            field = 0x0FFFFFFF;       // white 6%: text fields
            return;
        }
        // Home and the drawer, over the wallpaper: nothing is blurred behind them, so
        // surfaces use the standard's no-blur fill (#0E1424)
        accentSoft = Util.withAlpha(accent, 0x38);
        scrim = 0xB8000000 | (Aurora.SKY & 0x00FFFFFF);
        card = Raised.CARD_SOLID;
        surface = Aurora.SHEET_FILL;
        field = Raised.CARD_SOLID;
    }
}
