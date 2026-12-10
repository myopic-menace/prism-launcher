package app.personal.launcher;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Base64;

/**
 * Icons that Android hands back blank. Vanadium ships its launcher art in a layer the
 * system does not resolve for other launchers, so it is embedded here (artwork from the
 * GrapheneOS Vanadium project, which is MIT licensed).
 */
final class BuiltinIcons {
    private BuiltinIcons() {}

    private static final String VANADIUM_FG =
        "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" +
        "KBVC6Pb+ZfHS2c4fcKbGRl5eHlasWBGvLOVsg+TUVbT3FTOklD2MsfeVUn8G8Kbb7f7g9ttvH0m0VsFgUNEEXRJYRlk14Mw8xzHxm5dzXsk5r1" +
        "FKLeCclyulygDMVkoVMMZylVI5UkphV+eNxmKxCIABznk/gF4A3QC6ABxQSn06ODjYed999yVttGBvegcaKCaBZfx9b2xsZLt37+Z79uw5p2vW" +
        "0NCg9/f3a9FoVMvNzWX19fUYGBiQ0WjUuvLKK421a9ea54jX2O7du8WaNWucsTkSFQksewXX3t7OFi9ezNrb21UoFDrvZINSioVCIV5cXMx6e3" +
        "tVW1ubam5uVhRTkcCICT6fxPLZiW/TrSIIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAI" +
        "giAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiAIgiCISeL/AxmpiK" +
        "bp8tHLAAAAAElFTkSuQmCC";

    private static final String VANADIUM_BG =
        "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";

    private static Drawable vanadium;

    /** A replacement icon for this app, or null to use the system's. */
    static Drawable override(Context c, AppEntry e) {
        if (e.pkg.contains("vanadium") || "Vanadium".equals(e.label)) {
            return vanadium(c);
        }
        return null;
    }

    private static synchronized Drawable vanadium(Context c) {
        if (vanadium == null) {
            try {
                vanadium = new AdaptiveIconDrawable(layer(c, VANADIUM_BG), layer(c, VANADIUM_FG));
            } catch (Throwable t) {
                return null;
            }
        }
        return vanadium.getConstantState() != null ? vanadium.getConstantState().newDrawable().mutate() : vanadium;
    }

    private static Drawable layer(Context c, String b64) {
        byte[] raw = Base64.decode(b64, Base64.DEFAULT);
        return new BitmapDrawable(c.getResources(), BitmapFactory.decodeByteArray(raw, 0, raw.length));
    }
}
