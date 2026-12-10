package app.personal.launcher;

import android.R;
import android.content.Context;

/* loaded from: classes.dex */
public final class Pal {
    public final int accent;
    public final int accentSoft;
    public final int card;
    public final int cardStroke;
    public final int danger;
    public final int divider;
    public final int field;
    public final boolean glow;
    public final int homeAccent;
    public final boolean night;
    public final int onAccent;
    public final int onDanger;
    public final int paneBg;
    public final int scrim;
    public final int surface;
    public final int text;
    public final int text2;
    public final int text3;

    private Pal(Context context, boolean z) {
        this.glow = z;
        this.night = Util.isNight(context);
        if (z) {
            this.accent = -4205825;
            this.onAccent = -15260098;
            this.accentSoft = 784323327;
            this.homeAccent = this.accent;
            this.text = -985862;
            this.text2 = -3484443;
            this.text3 = -4734250;
            this.scrim = -1207432690;
            this.card = -1340464320;
            this.cardStroke = 1037299703;
            this.surface = -535157952;
            this.divider = 533983223;
            this.field = -787540439;
            this.paneBg = -15986144;
            this.danger = -1070904;
            this.onDanger = -15260098;
            return;
        }
        this.danger = Rows.RED;
        this.onDanger = -1;
        int theme = LauncherApp.I.prefs.theme();
        if (theme == 0) {
            this.accent = this.night ? -8395798 : -16024955;
            this.onAccent = this.night ? -16375254 : -1;
        } else if (theme == 2) {
            this.accent = this.night ? -1643531 : -14012614;
            this.onAccent = this.night ? -15723750 : -1;
        } else {
            this.accent = context.getColor(this.night ? R.color.system_accent1_200 : R.color.system_accent1_600);
            this.onAccent = this.night ? context.getColor(R.color.system_accent1_900) : -1;
        }
        this.accentSoft = Util.withAlpha(this.accent, 56);
        if (theme == 0) {
            this.homeAccent = -8395798;
        } else if (theme == 2) {
            this.homeAccent = -1643531;
        } else {
            this.homeAccent = context.getColor(R.color.system_accent1_200);
        }
        if (this.night) {
            this.text = -1;
            this.text2 = -1073741825;
            this.text3 = -2130706433;
            this.scrim = -1207432690;
            this.card = 704643071;
            this.cardStroke = 1040187391;
            this.surface = -233301473;
            this.divider = 620756991;
            this.field = 872415231;
            this.paneBg = -16053232;
            return;
        }
        this.text = -15724010;
        this.text2 = -1089465834;
        this.text3 = -2146430442;
        this.scrim = -1192037128;
        this.card = -1493172225;
        this.cardStroke = -2130706433;
        this.surface = -168100867;
        this.divider = 520093696;
        this.field = 1728053247;
        this.paneBg = -855049;
    }

    public static Pal of(Context context) {
        return new Pal(context, false);
    }

    public static Pal pane(Context context) {
        return new Pal(context, Util.isNight(context) && LauncherApp.I.prefs.glow());
    }
}
