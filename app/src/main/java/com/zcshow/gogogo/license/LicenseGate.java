
package com.zcshow.gogogo.license;

import android.app.Activity;
import android.content.Intent;
import org.json.JSONObject;
import java.lang.ref.WeakReference;

public final class LicenseGate {
    public interface Callback { void onAuthorized(JSONObject payload); void onDenied(String reason); }
    private static WeakReference<Callback> pendingCallback;

    public static void ensure(Activity activity, Callback cb) {
        pendingCallback = new WeakReference<>(cb);
        new Thread(() -> {
            try {
                final JSONObject p = LicenseManager.get(activity).ensureLicense();
                activity.runOnUiThread(() -> dispatchAuthorized(p));
            } catch (final Exception e) {
                activity.runOnUiThread(() -> {
                    Intent i = new Intent(activity, LicenseActivity.class);
                    activity.startActivity(i);
                });
            }
        }).start();
    }

    static void dispatchAuthorized(JSONObject payload) {
        Callback cb = pendingCallback == null ? null : pendingCallback.get();
        if (cb != null) { cb.onAuthorized(payload); pendingCallback = null; }
    }
}