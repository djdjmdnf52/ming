package com.zcshou.gogogo;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 把未捕获异常的堆栈写到应用私有目录，方便在闪退时拿到真实原因。
 * 落盘位置：/sdcard/Android/data/<包名>/files/crash/crash-时间.txt
 * 同时在 Logcat 里输出一条 FATAL 级别日志。
 */
public final class CrashHandler {

    private static final String TAG = "CrashHandler";

    private CrashHandler() {
    }

    public static void install(final Context context) {
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                writeToFile(app, thread, throwable);
            } catch (Throwable ignored) {
                // 记录失败也不能影响原流程
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            }
        });
    }

    private static void writeToFile(Context app, Thread thread, Throwable throwable) throws java.io.IOException {
        Log.e(TAG, "FATAL EXCEPTION on thread " + thread.getName(), throwable);

        File dir = app.getExternalFilesDir("crash");
        if (dir == null) {
            dir = new File(app.getFilesDir(), "crash");
        }
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }

        String name = "crash-"
                + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date())
                + ".txt";
        File file = new File(dir, name);
        try (PrintWriter writer = new PrintWriter(new FileWriter(file, true))) {
            writer.println("time   : " + new Date());
            writer.println("device : " + Build.MANUFACTURER + " " + Build.MODEL + " / API " + Build.VERSION.SDK_INT);
            writer.println("thread : " + thread.getName());
            writer.println();
            throwable.printStackTrace(writer);
        }
    }
}
