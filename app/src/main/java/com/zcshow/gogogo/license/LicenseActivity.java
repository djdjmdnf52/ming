package com.zcshow.gogogo.license;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import com.zcshou.gogogo.R;

import org.json.JSONObject;

public class LicenseActivity extends AppCompatActivity {
    private EditText etCard;
    private AppCompatButton btnActivate;
    private ProgressBar progress;
    private TextView tvStatus;
    private boolean activated = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_license);

        etCard = findViewById(R.id.etCard);
        btnActivate = findViewById(R.id.btnActivate);
        progress = findViewById(R.id.progress);
        tvStatus = findViewById(R.id.tvStatus);

        etCard.addTextChangedListener(new TextWatcher() {
            private boolean editing = false;
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if (editing) return;
                editing = true;
                // 只做大写转换和非法字符过滤，不再强行按 4 位分组。
                // 原来按 4 位重排会把 MONTH-XXXX-XXXX-XXXX 这类带前缀的卡密切碎，
                // 导致发到服务端的 key 和用户输入的完全不是一个东西。
                String raw = s.toString().toUpperCase()
                        .replaceAll("[^A-Z0-9-]", "")
                        .replaceAll("-{2,}", "-");
                if (raw.length() > 32) raw = raw.substring(0, 32);
                if (!raw.equals(s.toString())) {
                    etCard.setText(raw);
                    etCard.setSelection(raw.length());
                }
                editing = false;
            }
        });

        btnActivate.setOnClickListener(v -> {
            // 发送前去掉横杠/空格：服务端按"无横杠、纯大写"做 SHA-256 匹配
            String key = LicenseManager.normalizeKey(etCard.getText().toString());
            if (key.isEmpty()) {
                showError("请输入卡密");
                return;
            }
            if (key.length() < 8) {
                showError("卡密长度不正确，请检查是否输错");
                return;
            }
            setLoading(true);
            new Thread(() -> {
                try {
                    JSONObject p = LicenseManager.get(this).activate(key);
                    runOnUiThread(() -> {
                        activated = true;
                        tvStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                        tvStatus.setText("激活成功，正在进入");
                        tvStatus.setVisibility(View.VISIBLE);
                        btnActivate.postDelayed(() -> {
                            LicenseGate.dispatchAuthorized(p);
                            finish();
                        }, 800);
                    });
                } catch (final Exception e) {
                    runOnUiThread(() -> {
                        setLoading(false);
                        showError(friendlyError(e));
                    });
                }
            }).start();
        });
    }

    @Override
    public void onBackPressed() {
        // 未激活就退出：必须通知宿主，否则 WelcomeActivity 没有 setContentView，会停在白屏
        if (!activated) {
            LicenseGate.dispatchDenied("用户取消激活");
        }
        super.onBackPressed();
    }

    private void setLoading(boolean l) {
        progress.setVisibility(l ? View.VISIBLE : View.GONE);
        btnActivate.setEnabled(!l);
        btnActivate.setText(l ? "" : "继续");
    }

    private void showError(String msg) {
        tvStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        tvStatus.setText(msg);
        tvStatus.setVisibility(View.VISIBLE);
    }

    private String friendlyError(Exception e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("HTTP 404")) return "卡密不存在";
        if (m.contains("HTTP 403") && m.contains("非使用时间")) return "当前不在使用时间（每日 06:00-22:00 开放）";
        if (m.contains("HTTP 403") && m.contains("仅限周一至周五")) return "周末休息，该周卡仅限周一至周五使用";
        if (m.contains("HTTP 409")) return "该卡密已绑定其他设备";
        if (m.contains("timeout") || m.contains("Failed to connect")) return "网络异常，请检查手机和电脑是否在同一 WiFi";
        return m;
    }
}