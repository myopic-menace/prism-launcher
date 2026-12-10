package app.personal.launcher;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;

/* loaded from: classes.dex */
final class Torch {
    private static String cameraId;
    private static boolean listening;
    private static boolean on;

    private Torch() {
    }

    private static String camera(CameraManager cameraManager) {
        if (cameraId != null) {
            return cameraId;
        }
        try {
            for (String str : cameraManager.getCameraIdList()) {
                CameraCharacteristics cameraCharacteristics = cameraManager.getCameraCharacteristics(str);
                Boolean bool = (Boolean) cameraCharacteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer num = (Integer) cameraCharacteristics.get(CameraCharacteristics.LENS_FACING);
                if (bool != null && bool.booleanValue() && num != null && num.intValue() == 1) {
                    cameraId = str;
                    return str;
                }
            }
        } catch (Exception e) {
        }
        return null;
    }

    private static CameraManager cm(Context context) {
        return (CameraManager) context.getApplicationContext().getSystemService("camera");
    }

    static boolean isOn() {
        return on;
    }

    static void listen(Context context) {
        if (listening) {
            return;
        }
        try {
            CameraManager cm = cm(context);
            camera(cm);
            cm.registerTorchCallback(new CameraManager.TorchCallback() { // from class: app.personal.launcher.Torch.1
                @Override // android.hardware.camera2.CameraManager.TorchCallback
                public void onTorchModeChanged(String str, boolean z) {
                    if (str.equals(Torch.cameraId) || Torch.cameraId == null) {
                        boolean unused = Torch.on = z;
                    }
                }
            }, LauncherApp.I.main);
            listening = true;
        } catch (Exception e) {
        }
    }

    static boolean set(Context context, boolean z) {
        CameraManager cm = cm(context);
        String camera = camera(cm);
        if (camera == null) {
            return false;
        }
        try {
            cm.setTorchMode(camera, z);
            on = z;
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
