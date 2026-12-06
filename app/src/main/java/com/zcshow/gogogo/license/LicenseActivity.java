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
                String raw = s.toString().toUpperCase().replaceAll("[^A-Z0-9]", "");
                StringBuilder fmt = new StringBuilder();
                for (int i = 0; i < Math.min(raw.length(), 16); i++) {
                    if (i > 0 && i % 4 == 0) fmt.append('-');
                    fmt.append(raw.charAt(i));
                }
                etCard.setText(fmt.toString());
                etCard.setSelection(fmt.length());
                editing = false;
            }
        });

        btnActivate.setOnClickListener(v -> {
            String key = etCard.getText().toString().trim();
            if (key.isEmpty()) { showError("请输入卡密"); return; }
            setLoading(true);
            new Thread(() -> {
                try {
                    JSONObject p = LicenseManager.get(this).activate(key);
                    runOnUiThread(() -> {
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