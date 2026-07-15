package com.example.myapplication;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class SpaceTodayActivity extends AppCompatActivity {

    private static final String APOD_URL =
            "https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY";

    private final OkHttpClient httpClient = new OkHttpClient();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private ImageView ivSpace;
    private TextView tvTitle;
    private TextView tvDate;
    private TextView tvDesc;
    private Button btnOpen;
    private String contentUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_space_today);

        ivSpace = findViewById(R.id.iv_space);
        tvTitle = findViewById(R.id.tv_title);
        tvDate = findViewById(R.id.tv_date);
        tvDesc = findViewById(R.id.tv_desc);
        btnOpen = findViewById(R.id.btn_open);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_refresh).setOnClickListener(v -> loadSpaceToday());
        btnOpen.setOnClickListener(v -> openContent());

        loadSpaceToday();
    }

    private void loadSpaceToday() {
        tvTitle.setText("正在接收宇宙信号...");
        tvDate.setText("");
        tvDesc.setText("请稍等，今天的天空正在从 NASA 飘过来。");
        btnOpen.setEnabled(false);
        contentUrl = null;

        executor.execute(() -> {
            try {
                Request request = new Request.Builder()
                        .url(APOD_URL)
                        .header("User-Agent", "SmartToolboxSpace/1.0")
                        .build();
                try (Response response = httpClient.newCall(request).execute()) {
                    ResponseBody body = response.body();
                    if (!response.isSuccessful() || body == null) {
                        throw new IOException("HTTP " + response.code());
                    }
                    JSONObject json = new JSONObject(body.string());
                    mainHandler.post(() -> showSpace(json));
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    tvTitle.setText("宇宙信号暂时走丢了");
                    tvDate.setText("");
                    tvDesc.setText("网络或 NASA 接口暂时不可用，可以稍后再试。");
                    btnOpen.setEnabled(false);
                });
            }
        });
    }

    private void showSpace(JSONObject json) {
        String title = json.optString("title", "今日宇宙");
        String date = json.optString("date", "");
        String explanation = json.optString("explanation", "今天的宇宙没有留下说明。");
        String mediaType = json.optString("media_type", "image");
        contentUrl = json.optString("hdurl", json.optString("url", ""));

        tvTitle.setText(title);
        tvDate.setText(TextUtils.isEmpty(date) ? "NASA Astronomy Picture of the Day" : date);
        tvDesc.setText(explanation);
        btnOpen.setEnabled(!TextUtils.isEmpty(contentUrl));

        if ("image".equals(mediaType) && !TextUtils.isEmpty(contentUrl)) {
            Glide.with(this)
                    .load(contentUrl)
                    .centerCrop()
                    .into(ivSpace);
        } else {
            ivSpace.setImageResource(R.mipmap.ic_launcher);
            tvDesc.setText(explanation + "\n\n今天 NASA 给的是视频或网页，点“打开原图”查看。");
        }
    }

    private void openContent() {
        if (TextUtils.isEmpty(contentUrl)) return;
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(contentUrl)));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
