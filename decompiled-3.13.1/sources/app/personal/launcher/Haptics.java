package app.personal.launcher;

import android.content.Context;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.View;

/* loaded from: classes.dex */
final class Haptics {
    private static final VibrationAttributes TOUCH = VibrationAttributes.createForUsage(18);
    private static Boolean rich;
    private static Vibrator vibrator;

    private Haptics() {
    }

    static void complete(View view) {
        play(view, VibrationEffect.startComposition().addPrimitive(1, 0.55f).addPrimitive(7, 0.45f, 55), 16);
    }

    static void drawerTop(View view) {
        play(view, VibrationEffect.startComposition().addPrimitive(2, 0.28f), 4);
    }

    static void longPress(View view) {
        play(view, VibrationEffect.startComposition().addPrimitive(4, 0.3f).addPrimitive(1, 0.8f), 0);
    }

    private static boolean on() {
        return LauncherApp.I == null || LauncherApp.I.prefs.haptics();
    }

    static void open(View view) {
        play(view, VibrationEffect.startComposition().addPrimitive(8, 0.7f), 4);
    }

    static void pageSnap(View view) {
        play(view, VibrationEffect.startComposition().addPrimitive(8, 0.6f), 4);
    }

    private static void play(View view, VibrationEffect.Composition composition, int i) {
        if (view == null || !on()) {
            return;
        }
        Context context = view.getContext();
        if (rich(context)) {
            try {
                vib(context).vibrate(composition.compose(), TOUCH);
                return;
            } catch (Throwable th) {
            }
        }
        view.performHapticFeedback(i);
    }

    private static boolean rich(Context context) {
        boolean z = false;
        if (rich == null) {
            try {
                Vibrator vib = vib(context);
                if (vib != null && vib.hasVibrator()) {
                    if (vib.areAllPrimitivesSupported(7, 8, 1, 2, 4)) {
                        z = true;
                    }
                }
            } catch (Throwable th) {
            }
            rich = Boolean.valueOf(z);
        }
        return rich.booleanValue();
    }

    private static Vibrator vib(Context context) {
        if (vibrator == null) {
            try {
                VibratorManager vibratorManager = (VibratorManager) context.getApplicationContext().getSystemService(VibratorManager.class);
                vibrator = vibratorManager != null ? vibratorManager.getDefaultVibrator() : null;
            } catch (Throwable th) {
            }
        }
        return vibrator;
    }
}
