package com.example.myapplication;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class NetworkEyeActivity extends AppCompatActivity {
    private final OkHttpClient client = new OkHttpClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextView tvSignal;
    private TextView tvLocation;
    private TextView tvLatency;
    private TextView tvVerdict;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_network_eye);
        tvSignal = findViewById(R.id.tv_signal);
        tvLocation = findViewById(R.id.tv_location);
        tvLatency = findViewById(R.id.tv_latency);
        tvVerdict = findViewById(R.id.tv_verdict);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_scan).setOnClickListener(v -> scan());
        scan();
    }

    private void scan() {
        tvSignal.setText("正在展开网络天眼...");
        tvLocation.setText("公网坐标：扫描中");
        tvLatency.setText("延迟脉冲：扫描中");
        tvVerdict.setText("结论：等待信号落地");
        executor.execute(() -> {
            String location = "公网坐标不可见";
            long latency = -1L;
            try {
                long start = System.currentTimeMillis();
                JSONObject json = new JSONObject(get("https://ipwho.is/"));
                latency = System.currentTimeMillis() - start;
                location = json.optString("ip", "未知 IP") + "\n"
                        + json.optString("city", "未知城市") + ", "
                        + json.optString("country", "未知国家") + "\n"
                        + json.optString("connection", "");
            } catch (Exception ignored) {
            }
            final String finalLocation = location;
            final long finalLatency = latency;
            mainHandler.post(() -> showResult(finalLocation, finalLatency));
        });
    }

    private void showResult(String location, long latency) {
        int signal = latency < 0 ? 13 : (int) Math.max(1, Math.min(99, 100 - latency / 6));
        tvSignal.setText("信号清晰度 " + signal + "%");
        tvLocation.setText("公网坐标：\n" + location);
        tvLatency.setText(latency < 0 ? "延迟脉冲：未捕获" : String.format(Locale.US, "延迟脉冲：%d ms", latency));
        if (latency >= 0 && latency < 500) tvVerdict.setText("结论：这条网络线很亮，适合召唤远方数据。");
        else tvVerdict.setText("结论：信号有雾，但天眼仍捕捉到了痕迹。");
    }

    private String get(String url) throws IOException {
        Request request = new Request.Builder().url(url).header("User-Agent", "NetworkEye/1.0").build();
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("HTTP " + response.code());
            return body.string();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
