package com.zcshow.gogogo.license;

import android.app.Activity;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.lang.ref.WeakReference;

/**
 * 卡密校验闸门。
 * <p>
 * 关键点：
 * 1. 回调必须强引用，否则匿名回调在 onCreate 返回后只剩弱引用，GC 一旦回收，
 *    激活成功也拿不到 onAuthorized，页面就停在白屏。
 * 2. 用户未激活直接退出激活页时，必须回调 onDenied，否则宿主 Activity
 *    因为没有执行 setContentView 而永久白屏。
 */
public final class LicenseGate {
    public interface Callback {
        void onAuthorized(JSONObject payload);

        void onDenied(String reason);
    }

    private static Callback sCallback;
    private static WeakReference<Activity> sHost;

    private LicenseGate() {
    }

    public static void ensure(Activity activity, Callback cb) {
        sCallback = cb;
        sHost = new WeakReference<>(activity);
        final Activity host = activity;

        new Thread(() -> {
            JSONObject payload = null;
            try {
                payload = LicenseManager.get(host).ensureLicense();
            } catch (Exception ignored) {
                // 没有令牌、令牌失效、时段未开放等，统一走激活页
            }
            final JSONObject ok = payload;
            runOnUi(host, () -> {
                if (ok != null) {
                    dispatchAuthorized(ok);
                } else {
                    Intent intent = new Intent(host, LicenseActivity.class);
                    host.startActivity(intent);
                }
            });
        }).start();
    }

    /** 激活成功（由 LicenseActivity 或后台校验调用）。 */
    public static void dispatchAuthorized(JSONObject payload) {
        Callback cb = sCallback;
        sCallback = null;
        if (cb != null) {
            cb.onAuthorized(payload);
        }
    }

    /** 用户放弃激活（激活页按返回键）。 */
    public static void dispatchDenied(String reason) {
        Callback cb = sCallback;
        sCallback = null;
        if (cb != null) {
            cb.onDenied(reason);
        }
    }

    /** 宿主 Activity 销毁时清理，避免引用泄漏。 */
    public static void clear() {
        sCallback = null;
        sHost = null;
    }

    private static void runOnUi(Activity activity, Runnable action) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(() -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                action.run();
            }
        });
    }
}
