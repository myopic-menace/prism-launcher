package app.personal.launcher;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;

/** The flashlight, for the "flashlight" search command. No camera permission is needed. */
final class Torch {
    private Torch() {}

    private static boolean on;
    private static boolean listening;
    private static String cameraId;

    private static CameraManager cm(Context c) {
        return (CameraManager) c.getApplicationContext().getSystemService(Context.CAMERA_SERVICE);
    }

    private static String camera(CameraManager m) {
        if (cameraId != null) return cameraId;
        try {
            for (String id : m.getCameraIdList()) {
                CameraCharacteristics ch = m.getCameraCharacteristics(id);
                Boolean flash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (flash != null && flash && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id;
                    return id;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Starts following the system torch state so "flashlight" knows whether to turn it on or off. */
    static void listen(Context c) {
        if (listening) return;
        try {
            final CameraManager m = cm(c);
            // know which camera has the torch first, so another camera's flash isn't mistaken for it
            camera(m);
            m.registerTorchCallback(new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String id, boolean enabled) {
                    if (id.equals(cameraId) || cameraId == null) on = enabled;
                }
            }, LauncherApp.I.main);
            listening = true;
        } catch (Exception ignored) {
        }
    }

    static boolean isOn() {
        return on;
    }

    static boolean set(Context c, boolean enable) {
        CameraManager m = cm(c);
        String id = camera(m);
        if (id == null) return false;
        try {
            m.setTorchMode(id, enable);
            on = enable;
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
