package com.example.myapplication;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class MagicActivity extends AppCompatActivity {

    private final OkHttpClient httpClient = new OkHttpClient();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private TextView tvCrystal;
    private TextView tvStatus;
    private TextView tvPrediction;
    private TextView tvNetworkEcho;
    private TextView tvKnowledge;
    private TextView tvQuote;
    private Button btnSummon;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_magic);

        tvCrystal = findViewById(R.id.tv_crystal);
        tvStatus = findViewById(R.id.tv_status);
        tvPrediction = findViewById(R.id.tv_prediction);
        tvNetworkEcho = findViewById(R.id.tv_network_echo);
        tvKnowledge = findViewById(R.id.tv_knowledge);
        tvQuote = findViewById(R.id.tv_quote);
        btnSummon = findViewById(R.id.btn_summon);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnSummon.setOnClickListener(v -> summonMagic());

        summonMagic();
    }

    private void summonMagic() {
        btnSummon.setEnabled(false);
        btnSummon.setText("正在召唤...");
        tvStatus.setText("正在向互联网的三个角落发出信号");
        tvCrystal.setText("?");
        tvPrediction.setText("水晶球正在转动。");
        tvNetworkEcho.setText("网络回声：连接中");
        tvKnowledge.setText("随机知识：捕捉中");
        tvQuote.setText("灵感句子：等待落下");

        Animation pulse = AnimationUtils.loadAnimation(this, R.anim.pulse);
        tvCrystal.startAnimation(pulse);

        executor.execute(() -> {
            MagicResult result = new MagicResult();
            result.location = fetchLocation();
            result.knowledge = fetchRandomKnowledge();
            result.quote = fetchQuote();
            result.prediction = buildPrediction(result);

            mainHandler.post(() -> showResult(result));
        });
    }

    private void showResult(MagicResult result) {
        tvCrystal.clearAnimation();
        tvCrystal.setText(result.symbol);
        tvStatus.setText("水晶球已同步到此刻");
        tvPrediction.setText(result.prediction);
        tvNetworkEcho.setText("网络回声：" + result.location);
        tvKnowledge.setText("随机知识：" + result.knowledge);
        tvQuote.setText("灵感句子：" + result.quote);
        btnSummon.setEnabled(true);
        btnSummon.setText("再召唤一次");
    }

    private String fetchLocation() {
        try {
            JSONObject json = new JSONObject(get("https://ipwho.is/"));
            if (!json.optBoolean("success", false)) {
                return "位置云雾太厚，只确认你已经连上世界。";
            }
            String city = json.optString("city", "");
            String country = json.optString("country", "");
            String ip = json.optString("ip", "");
            String place = joinNonEmpty(city, country);
            if (TextUtils.isEmpty(place)) {
                place = "未知方位";
            }
            return place + " 的信号被捕捉到了，公网印记 " + maskIp(ip);
        } catch (Exception e) {
            return "网络方位暂时不可见，但召唤仍然继续。";
        }
    }

    private String fetchRandomKnowledge() {
        try {
            JSONObject json = new JSONObject(get("https://zh.wikipedia.org/api/rest_v1/page/random/summary"));
            String title = json.optString("title", "一个未知条目");
            String extract = json.optString("extract", "");
            if (extract.length() > 90) {
                extract = extract.substring(0, 90) + "...";
            }
            return title + " - " + (TextUtils.isEmpty(extract) ? "世界给了一个沉默的提示。" : extract);
        } catch (Exception e) {
            return "知识星图暂时缺页，但这也是一种随机。";
        }
    }

    private String fetchQuote() {
        try {
            JSONObject json = new JSONObject(get("https://v1.hitokoto.cn/?encode=json&c=i&c=k&c=d"));
            String text = json.optString("hitokoto", "");
            String from = json.optString("from", "");
            if (TextUtils.isEmpty(text)) {
                return "今天先相信自己的第一反应。";
            }
            return TextUtils.isEmpty(from) ? text : text + " - " + from;
        } catch (Exception e) {
            return "风没有留下句子，于是把空白留给你。";
        }
    }

    @NonNull
    private String get(String url) throws IOException {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", "SmartToolboxMagic/1.0")
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) {
                throw new IOException("HTTP " + response.code());
            }
            return body.string();
        }
    }

    private String buildPrediction(MagicResult result) {
        String seed = result.location + result.knowledge + result.quote + System.currentTimeMillis();
        int hash = Math.abs(seed.hashCode());
        int energy = 40 + hash % 61;
        String[] symbols = {"星", "光", "门", "桥", "火", "海", "镜", "风"};
        String[] openings = {
                "你今天会碰到一个看似普通、其实很关键的小线索。",
                "有件事正在靠近答案，只差你多试一次。",
                "今天适合把脑子里那个怪点子写下来，它比你想的更有生命力。",
                "你会从一个无关信息里，看见真正要解决的问题。",
                "适合做一个轻微冒险：换个路径、问个问题、点开一个没点过的入口。"
        };
        String[] actions = {
                "把最拖延的那件小事切成 10 分钟。",
                "给一个旧文件、旧照片或旧想法一次复活机会。",
                "先做原型，不要先审判灵感。",
                "找一个人聊三分钟，答案会在话里变形出现。",
                "保留一点荒唐感，今天它是燃料。"
        };
        result.symbol = symbols[hash % symbols.length];
        return openings[hash % openings.length]
                + "\n\n今日魔力值：" + energy + "/100"
                + "\n行动暗号：" + actions[(hash / 7) % actions.length];
    }

    private String joinNonEmpty(String first, String second) {
        if (TextUtils.isEmpty(first)) return second;
        if (TextUtils.isEmpty(second)) return first;
        return first + ", " + second;
    }

    private String maskIp(String ip) {
        if (TextUtils.isEmpty(ip)) return "不可读";
        int dot = ip.lastIndexOf('.');
        if (dot <= 0) return "已隐藏";
        return ip.substring(0, dot + 1) + "*";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private static class MagicResult {
        String symbol = "?";
        String location;
        String knowledge;
        String quote;
        String prediction;
    }
}
