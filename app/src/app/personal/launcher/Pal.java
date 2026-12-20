package app.personal.launcher;

import android.content.Context;
import android.graphics.Color;

/** Colour roles: Moonglass, dark only, in the chosen palette (Selenite, Moonstone or Holo). */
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

    /** Prism's own screens (Settings, Feeds, sheets): Moonglass, with its glow, stars and orbits when "Sky glow" is on. */
    public static Pal pane(Context c) {
        return new Pal(c, LauncherApp.I.prefs.glow(), true);
    }

    private Pal(Context c, boolean glow) {
        this(c, glow, glow);
    }

    private Pal(Context c, boolean glow, boolean disc) {
        // Moonglass: the palette chosen in Settings (Selenite, Moonstone or Holo) sets every colour below
        Aurora.use(LauncherApp.I.prefs.palette());
        this.glow = glow;
        this.disc = disc;
        // Moonglass is dark only: there is no light mode, whatever the phone's setting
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
        onDanger = 0xFF2A1016;
        int panel = Aurora.GLASS_TOP & 0x00FFFFFF;
        if (disc) {
            // Prism's own screens: Frosted Satin cards on the night sky, the palette gradient for the
            // one main action and the current choice, the soft accent for secondary links and glyphs
            accentSoft = 0x1AFFFFFF;  // white 10%: the wash behind a pressed or chosen row
            scrim = 0x8002040E;       // the dimmed screen under a sheet (rgba(2,4,14,.5))
            card = Aurora.GLASS_SOLID;
            surface = 0xF5000000 | panel; // dialogs and menus drawn without the glass panel
            field = 0x0FFFFFFF;       // white 6%: text fields
            return;
        }
        // Home, the drawer and search, over the wallpaper: nothing is blurred behind them, so groups
        // use the standard's no-blur glass (solid #111522, the same edge and lines) and text stays readable
        accentSoft = Util.withAlpha(accent, 0x38);
        scrim = 0xB8000000 | (Aurora.SKY & 0x00FFFFFF);
        card = 0xF0111522;
        surface = 0xF5000000 | panel;
        field = 0xFF111522;
    }
}
