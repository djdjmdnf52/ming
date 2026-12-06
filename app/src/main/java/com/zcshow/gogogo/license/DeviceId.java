package com.zcshow.gogogo.license;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import java.security.MessageDigest;

public final class DeviceId {
    private DeviceId() {}
    public static String get(Context context) {
        String androidId = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ANDROID_ID);
        if (androidId == null) androidId = "";
        String raw = androidId + "|" + Build.BOARD + "|" + Build.BRAND + "|" + Build.DEVICE + "|" + Build.HARDWARE + "|" + Build.MANUFACTURER + "|" + Build.MODEL + "|" + Build.PRODUCT;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(raw.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}