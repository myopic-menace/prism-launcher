package app.personal.launcher;

import android.content.Context;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * Finer haptics on phones that support vibration primitives (Pixels do): a soft tick when a page
 * snaps, a light thud when the drawer reaches the top, a rising press on long-press and a double
 * tap when a task is completed. Played as touch vibrations, so they follow the system's touch
 * feedback setting; on other phones the standard haptic constants are used instead.
 */
final class Haptics {
    private Haptics() {}

    private static Vibrator vibrator;
    private static Boolean rich;
    private static final VibrationAttributes TOUCH = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH);

    private static Vibrator vib(Context c) {
        if (vibrator == null) {
            try {
                VibratorManager vm = c.getApplicationContext().getSystemService(VibratorManager.class);
                vibrator = vm != null ? vm.getDefaultVibrator() : null;
            } catch (Throwable ignored) {
            }
        }
        return vibrator;
    }

    private static boolean rich(Context c) {
        if (rich == null) {
            boolean ok = false;
            try {
                Vibrator v = vib(c);
                ok = v != null && v.hasVibrator() && v.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                        VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_THUD,
                        VibrationEffect.Composition.PRIMITIVE_QUICK_RISE);
            } catch (Throwable ignored) {
            }
            rich = ok;
        }
        return rich;
    }

    private static boolean on() {
        return LauncherApp.I == null || LauncherApp.I.prefs.haptics();
    }

    private static void play(View v, VibrationEffect.Composition comp, int fallback) {
        if (v == null || !on()) return;
        Context c = v.getContext();
        if (rich(c)) {
            try {
                vib(c).vibrate(comp.compose(), TOUCH);
                return;
            } catch (Throwable ignored) {
            }
        }
        v.performHapticFeedback(fallback);
    }

    /** A page of Home settled. */
    static void pageSnap(View v) {
        play(v, VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.6f),
                HapticFeedbackConstants.CLOCK_TICK);
    }

    /** The chosen letter changed under the finger: the lightest tick there is. */
    static void letter(View v) {
        play(v, VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.35f),
                HapticFeedbackConstants.CLOCK_TICK);
    }

    /** The drawer reached the top. */
    static void drawerTop(View v) {
        play(v, VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.28f),
                HapticFeedbackConstants.CLOCK_TICK);
    }

    /** Long-press: a short swell that lands in a click. */
    static void longPress(View v) {
        play(v, VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.3f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f),
                HapticFeedbackConstants.LONG_PRESS);
    }

    /** Something finished (a task checked off). */
    static void complete(View v) {
        play(v, VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.55f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f, 55),
                HapticFeedbackConstants.CONFIRM);
    }

    /** A folder or sheet opened. */
    static void open(View v) {
        play(v, VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f),
                HapticFeedbackConstants.CLOCK_TICK);
    }
}
