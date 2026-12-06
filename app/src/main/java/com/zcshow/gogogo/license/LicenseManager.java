package com.zcshow.gogogo.license;

import android.content.Context;
import android.content.SharedPreferences;
import okhttp3.*;
import org.json.JSONObject;
import java.io.IOException;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public class LicenseManager {
    private static final MediaType JSON_TYPE = MediaType.parse("application/json; charset=utf-8");
    private static LicenseManager instance;
    private final Context context;
    private final SharedPreferences prefs;
    private final OkHttpClient http;

    public static synchronized LicenseManager get(Context c) {
        if (instance == null) instance = new LicenseManager(c.getApplicationContext());
        return instance;
    }

    private LicenseManager(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences("license", Context.MODE_PRIVATE);
        this.http = new OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).build();
    }

    private JSONObject post(String path, JSONObject body) throws IOException {
        Request req = new Request.Builder().url(LicenseConfig.API_BASE + path)
                .post(RequestBody.create(body.toString(), JSON_TYPE)).build();
        try (Response resp = http.newCall(req).execute()) {
            String text = resp.body() == null ? "" : resp.body().string();
            if (!resp.isSuccessful()) throw new IOException("HTTP " + resp.code() + ": " + text);
            return new JSONObject(text);
        } catch (Exception e) { throw new IOException(e.getMessage(), e); }
    }

    /**
     * 卡密规范化：大写、去空格、去横杠。
     * 服务端入库和校验都用同一套规则，否则带不带横杠会算成两张不同的卡。
     */
    public static String normalizeKey(String key) {
        if (key == null) {
            return "";
        }
        return key.trim().toUpperCase().replace("-", "").replace(" ", "");
    }

    public JSONObject activate(String cardKey) throws Exception {
        JSONObject body = new JSONObject();
        body.put("card_key", normalizeKey(cardKey));
        body.put("device_id", DeviceId.get(context));
        JSONObject resp = post("/api/activate", body);
        String token = resp.getString("token");
        prefs.edit().putString("token", token).putLong("last_hb", System.currentTimeMillis() / 1000).apply();
        return LicenseCrypto.verify(token);
    }

    public JSONObject ensureLicense() throws Exception {
        String token = prefs.getString("token", null);
        if (token == null) throw new IllegalStateException("请先输入卡密");
        JSONObject p = LicenseCrypto.verify(token);
        checkPayload(p);

        long last = prefs.getLong("last_hb", 0L);
        long now = System.currentTimeMillis() / 1000;
        boolean offlineTooLong = (now - last) > LicenseConfig.OFFLINE_GRACE_SECONDS;

        try {
            JSONObject body = new JSONObject();
            body.put("token", token);
            body.put("device_id", DeviceId.get(context));
            JSONObject resp = post("/api/heartbeat", body);
            String newToken = resp.getString("token");
            prefs.edit().putString("token", newToken).putLong("last_hb", now).apply();
            return LicenseCrypto.verify(newToken);
        } catch (Exception e) {
            if (offlineTooLong) throw new IllegalStateException("需要联网验证", e);
            return p;
        }
    }

    public void checkPayload(JSONObject p) throws Exception {
        if (!DeviceId.get(context).equals(p.optString("device"))) throw new SecurityException("设备不匹配");

        String type = p.optString("type");
        // 永久卡不受使用时段、星期限制
        boolean lifetime = "lifetime".equalsIgnoreCase(type);
        if (!lifetime) {
            Calendar cal = Calendar.getInstance();
            int hour = cal.get(Calendar.HOUR_OF_DAY);
            int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
            if (hour < 6 || hour >= 22) throw new SecurityException("当前不在使用时间（每日 06:00-22:00 开放）");
            if ("week".equals(type) && (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY)) {
                throw new SecurityException("周卡仅限周一至周五使用");
            }
        }

        long le = p.optLong("license_exp", 0L);
        if (le > 0 && System.currentTimeMillis() / 1000 > le) throw new SecurityException("授权已过期");
    }
}