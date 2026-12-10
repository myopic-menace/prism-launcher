package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.Thread;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/* loaded from: classes.dex */
final class ErrorLog {
    private static final long MAX = 65536;
    private static File file;
    private static String version = "?";

    private ErrorLog() {
    }

    static synchronized void clear() {
        synchronized (ErrorLog.class) {
            if (file != null) {
                file.delete();
            }
        }
    }

    static void install(Context context) {
        file = new File(context.getFilesDir(), "errors.log");
        try {
            version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable th) {
        }
        final Thread.UncaughtExceptionHandler defaultUncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { // from class: app.personal.launcher.ErrorLog.1
            @Override // java.lang.Thread.UncaughtExceptionHandler
            public void uncaughtException(Thread thread, Throwable th2) {
                ErrorLog.record("Crash on " + thread.getName(), th2);
                if (defaultUncaughtExceptionHandler != null) {
                    defaultUncaughtExceptionHandler.uncaughtException(thread, th2);
                }
            }
        });
    }

    static synchronized String read() {
        String str;
        int i;
        int read;
        int i2 = 0;
        synchronized (ErrorLog.class) {
            if (file == null || !file.exists()) {
                str = "";
            } else {
                try {
                    byte[] bArr = new byte[(int) Math.min(file.length(), 131072L)];
                    FileInputStream fileInputStream = new FileInputStream(file);
                    while (true) {
                        try {
                            i = i2;
                            if (i >= bArr.length || (read = fileInputStream.read(bArr, i, bArr.length - i)) < 0) {
                                break;
                            }
                            i2 = read + i;
                        } finally {
                            fileInputStream.close();
                        }
                    }
                    str = new String(bArr, 0, i, "UTF-8");
                } catch (Throwable th) {
                    str = "";
                }
            }
        }
        return str;
    }

    static synchronized void record(String str, Throwable th) {
        synchronized (ErrorLog.class) {
            if (file != null) {
                try {
                    StringWriter stringWriter = new StringWriter();
                    PrintWriter printWriter = new PrintWriter(stringWriter);
                    printWriter.println("— " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()) + "  Prism " + version + "  " + str);
                    th.printStackTrace(printWriter);
                    printWriter.println();
                    printWriter.flush();
                    String str2 = read() + stringWriter.toString();
                    if (str2.length() > MAX) {
                        str2 = str2.substring((int) (str2.length() - MAX));
                    }
                    FileOutputStream fileOutputStream = new FileOutputStream(file);
                    try {
                        fileOutputStream.write(str2.getBytes("UTF-8"));
                        fileOutputStream.close();
                    } catch (Throwable th2) {
                        fileOutputStream.close();
                        throw th2;
                    }
                } catch (Throwable th3) {
                }
            }
        }
    }

    static void show(Context context) {
        Pal pal = HomeActivity.I.panePal;
        final String read = read();
        Sheet sheet = new Sheet(context, "Error log");
        TextView text = Ui.text(context, read.length() == 0 ? "No errors recorded." : read, 11.5f, pal.text2, Typeface.MONOSPACE);
        text.setTextIsSelectable(true);
        text.setPadding(Util.dp(context, 20.0f), Util.dp(context, 4.0f), Util.dp(context, 20.0f), Util.dp(context, 12.0f));
        ScrollView scrollView = new ScrollView(context);
        scrollView.addView(text);
        sheet.body.addView(scrollView, new LinearLayout.LayoutParams(-1, Util.dp(context, read.length() == 0 ? 60.0f : 320.0f)));
        if (read.length() > 0) {
            sheet.row(10, "Share log", "Send it to whoever is fixing Prism", false, new Runnable() { // from class: app.personal.launcher.ErrorLog.2
                @Override // java.lang.Runnable
                public void run() {
                    Intent intent = new Intent("android.intent.action.SEND");
                    intent.setType("text/plain");
                    intent.putExtra("android.intent.extra.SUBJECT", "Prism error log");
                    intent.putExtra("android.intent.extra.TEXT", read);
                    HomeActivity.I.startSafely(Intent.createChooser(intent, "Share log"));
                }
            });
            sheet.row(12, "Clear log", null, true, new Runnable() { // from class: app.personal.launcher.ErrorLog.3
                @Override // java.lang.Runnable
                public void run() {
                    ErrorLog.clear();
                }
            });
        }
        sheet.show();
    }
}
