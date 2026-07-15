package com.example.myapplication;

import android.animation.ObjectAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 文件整理 Activity
 * - 用户选择一个文本文件（TXT / MD / Java / XML / CSV 等）
 * - 读取文件内容（最多前 6000 字符，防止 token 超限）
 * - 调用 DeepSeek API，让其用「一句话」总结文件内容
 * - 展示摘要 + 文件内容预览
 */
public class FileAnalyzeActivity extends AppCompatActivity {

    private static final int    REQUEST_PICK_FILE = 1001;

    // DeepSeek API 配置（与 ChatActivity 共用同一个 Key）
    private static final String API_KEY  = "sk-338b79c17faf4191b54547457bc37357";
    private static final String BASE_URL = "https://api.deepseek.com/v1/chat/completions";
    private static final String MODEL    = "deepseek-chat";

    // 读取文件内容的最大字符数（防止超出 token 限制）
    private static final int MAX_CONTENT_CHARS = 6000;

    // ────────── Views ──────────
    private View          uploadArea;
    private TextView      tvUploadHint;
    private LinearLayout  layoutFileInfo;
    private TextView      tvFileName;
    private TextView      tvFileSize;
    private TextView      tvReselect;
    private Button        btnAnalyze;
    private LinearLayout  layoutLoading;
    private TextView      tvLoadingHint;
    private LinearLayout  layoutResult;
    private TextView      tvSummary;
    private TextView      btnCopy;
    private TextView      btnToggleDetail;
    private TextView      tvFilePreview;
    private TextView      tvError;

    // ────────── State ──────────
    private String  selectedFileName  = null;
    private String  selectedFileContent = null; // 读取到的文件文本
    private boolean detailExpanded    = false;
    private boolean isAnalyzing       = false;
    private Call    currentCall;

    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_file_analyze);

        // 返回按钮
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        uploadArea      = findViewById(R.id.upload_area);
        tvUploadHint    = findViewById(R.id.tv_upload_hint);
        layoutFileInfo  = findViewById(R.id.layout_file_info);
        tvFileName      = findViewById(R.id.tv_file_name);
        tvFileSize      = findViewById(R.id.tv_file_size);
        tvReselect      = findViewById(R.id.tv_reselect);
        btnAnalyze      = findViewById(R.id.btn_analyze);
        layoutLoading   = findViewById(R.id.layout_loading);
        tvLoadingHint   = findViewById(R.id.tv_loading_hint);
        layoutResult    = findViewById(R.id.layout_result);
        tvSummary       = findViewById(R.id.tv_summary);
        btnCopy         = findViewById(R.id.btn_copy);
        btnToggleDetail = findViewById(R.id.btn_toggle_detail);
        tvFilePreview   = findViewById(R.id.tv_file_preview);
        tvError         = findViewById(R.id.tv_error);

        // 点击上传区域
        uploadArea.setOnClickListener(v -> pickFile());

        // 重新选择
        tvReselect.setOnClickListener(v -> pickFile());

        // 整理按钮
        btnAnalyze.setOnClickListener(v -> {
            if (!isAnalyzing) analyzeFile();
        });

        // 复制摘要
        btnCopy.setOnClickListener(v -> {
            String text = tvSummary.getText().toString();
            if (!TextUtils.isEmpty(text)) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("summary", text));
                animateScale(btnCopy);
                Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
            }
        });

        // 展开/折叠文件预览
        btnToggleDetail.setOnClickListener(v -> {
            detailExpanded = !detailExpanded;
            tvFilePreview.setVisibility(detailExpanded ? View.VISIBLE : View.GONE);
            btnToggleDetail.setText(detailExpanded ? "▼ 收起文件内容" : "▶ 查看文件内容预览");
        });
    }

    // ────────────────────────────────────────
    //  文件选择
    // ────────────────────────────────────────

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        // 过滤常见文本 MIME 类型
        String[] mimeTypes = {
                "text/plain", "text/markdown", "text/csv",
                "text/xml", "application/json",
                "application/pdf",
                "text/x-java-source", "text/html"
        };
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "选择文件"), REQUEST_PICK_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_FILE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                loadFile(uri);
            }
        }
    }

    // ────────────────────────────────────────
    //  读取文件内容
    // ────────────────────────────────────────

    private void loadFile(Uri uri) {
        // 获取文件名和大小
        String name = getFileName(uri);
        long   size = getFileSize(uri);

        // 读取内容
        String content = readFileContent(uri);

        if (content == null) {
            showError("无法读取文件内容，请选择文本类型的文件（TXT / MD / Java / XML 等）");
            return;
        }

        selectedFileName    = name;
        selectedFileContent = content;

        // 更新 UI
        tvFileName.setText(name != null ? name : "未知文件名");
        tvFileSize.setText(formatSize(size) + "  ·  " + content.length() + " 字符");
        layoutFileInfo.setVisibility(View.VISIBLE);
        uploadArea.setVisibility(View.GONE);

        // 启用整理按钮
        btnAnalyze.setEnabled(true);
        btnAnalyze.setAlpha(1f);

        // 清除旧结果
        layoutResult.setVisibility(View.GONE);
        tvError.setVisibility(View.GONE);

        // 按钮入场动画
        animateBounce(btnAnalyze);
    }

    /** 从 URI 读取文本内容，最多 MAX_CONTENT_CHARS 字符 */
    private String readFileContent(Uri uri) {
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) return null;

            // 手动读取所有字节（兼容所有 Android API）
            byte[] bytes = readAllBytes(is);
            is.close();

            // 优先尝试 UTF-8
            Charset[] charsets = {
                StandardCharsets.UTF_8,
                Charset.forName("GBK"),
                StandardCharsets.ISO_8859_1
            };
            for (Charset cs : charsets) {
                try {
                    String text = new String(bytes, cs);
                    return text.length() > MAX_CONTENT_CHARS
                            ? text.substring(0, MAX_CONTENT_CHARS) + "\n…（已截断，仅展示前 " + MAX_CONTENT_CHARS + " 字符）"
                            : text;
                } catch (Exception ignored) {}
            }
            return null;

        } catch (Exception e) {
            return null;
        }
    }

    /** 兼容所有 API 的字节读取 */
    private byte[] readAllBytes(InputStream is) throws IOException {
        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while ((read = is.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return buffer.toByteArray();
    }

    /** 获取文件名 */
    private String getFileName(Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) result = cursor.getString(idx);
                }
            }
        }
        if (result == null) {
            result = uri.getLastPathSegment();
        }
        return result;
    }

    /** 获取文件大小（字节） */
    private long getFileSize(Uri uri) {
        long size = -1;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (idx >= 0) size = cursor.getLong(idx);
                }
            }
        }
        return size;
    }

    private String formatSize(long bytes) {
        if (bytes < 0) return "未知大小";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024));
    }

    // ────────────────────────────────────────
    //  调用 DeepSeek 整理
    // ────────────────────────────────────────

    private void analyzeFile() {
        if (TextUtils.isEmpty(selectedFileContent)) return;
        isAnalyzing = true;
        btnAnalyze.setEnabled(false);
        layoutLoading.setVisibility(View.VISIBLE);
        layoutResult.setVisibility(View.GONE);
        tvError.setVisibility(View.GONE);

        String prompt = "请仔细阅读以下文件内容，然后用**一句话**（不超过80个字）准确概括这个文件的主要内容或核心功能，直接输出这句话，不要有任何前缀或说明。\n\n"
                + "文件名：" + (selectedFileName != null ? selectedFileName : "未知") + "\n\n"
                + "文件内容：\n" + selectedFileContent;

        try {
            JSONObject body = new JSONObject();
            body.put("model", MODEL);
            body.put("stream", false); // 一句话摘要不需要流式

            JSONArray msgs = new JSONArray();
            JSONObject sys = new JSONObject();
            sys.put("role", "system");
            sys.put("content", "你是一个专业的文件整理助手，擅长精炼、准确地概括文件内容。请严格按照用户要求输出，不要添加多余内容。");
            msgs.put(sys);

            JSONObject userMsg = new JSONObject();
            userMsg.put("role", "user");
            userMsg.put("content", prompt);
            msgs.put(userMsg);

            body.put("messages", msgs);
            body.put("max_tokens", 256);
            body.put("temperature", 0.3); // 低温度，输出更确定

            RequestBody reqBody = RequestBody.create(
                    body.toString(),
                    MediaType.parse("application/json; charset=utf-8"));

            Request request = new Request.Builder()
                    .url(BASE_URL)
                    .addHeader("Authorization", "Bearer " + API_KEY)
                    .post(reqBody)
                    .build();

            currentCall = httpClient.newCall(request);
            currentCall.enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    if (call.isCanceled()) return;
                    mainHandler.post(() -> {
                        finishAnalyze();
                        showError("请求失败：" + e.getMessage());
                    });
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        String errBody = response.body() != null ? response.body().string() : "unknown";
                        mainHandler.post(() -> {
                            finishAnalyze();
                            showError("API 错误 " + response.code() + "：" + errBody);
                        });
                        return;
                    }

                    ResponseBody responseBody = response.body();
                    if (responseBody == null) {
                        mainHandler.post(() -> {
                            finishAnalyze();
                            showError("响应为空");
                        });
                        return;
                    }

                    String jsonStr = responseBody.string();
                    try {
                        JSONObject json = new JSONObject(jsonStr);
                        JSONArray choices = json.optJSONArray("choices");
                        String summary = "";
                        if (choices != null && choices.length() > 0) {
                            JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
                            if (msg != null) {
                                summary = msg.optString("content", "").trim();
                            }
                        }
                        final String finalSummary = summary.isEmpty() ? "（DeepSeek 未返回有效内容）" : summary;
                        mainHandler.post(() -> {
                            finishAnalyze();
                            showResult(finalSummary);
                        });
                    } catch (JSONException e) {
                        mainHandler.post(() -> {
                            finishAnalyze();
                            showError("解析响应失败：" + e.getMessage());
                        });
                    }
                }
            });

        } catch (JSONException e) {
            finishAnalyze();
            showError("构造请求失败：" + e.getMessage());
        }
    }

    // ────────────────────────────────────────
    //  UI 辅助
    // ────────────────────────────────────────

    private void finishAnalyze() {
        isAnalyzing = false;
        layoutLoading.setVisibility(View.GONE);
        btnAnalyze.setEnabled(true);
    }

    private void showResult(String summary) {
        tvSummary.setText(summary);

        // 文件内容预览（最多显示500字）
        String preview = selectedFileContent;
        if (preview != null && preview.length() > 500) {
            preview = preview.substring(0, 500) + "\n…（仅展示前500字符）";
        }
        tvFilePreview.setText(preview);

        // 重置展开状态
        detailExpanded = false;
        tvFilePreview.setVisibility(View.GONE);
        btnToggleDetail.setText("▶ 查看文件内容预览");

        layoutResult.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);

        // 入场动画
        layoutResult.setAlpha(0f);
        layoutResult.setTranslationY(30f);
        layoutResult.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(400)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .start();
    }

    private void showError(String msg) {
        tvError.setText("❌ " + msg);
        tvError.setVisibility(View.VISIBLE);
        layoutResult.setVisibility(View.GONE);
    }

    private void animateBounce(View v) {
        ObjectAnimator sx = ObjectAnimator.ofFloat(v, "scaleX", 0.85f, 1.05f, 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(v, "scaleY", 0.85f, 1.05f, 1f);
        sx.setDuration(350);
        sy.setDuration(350);
        sx.setInterpolator(new OvershootInterpolator(2.5f));
        sy.setInterpolator(new OvershootInterpolator(2.5f));
        sx.start();
        sy.start();
    }

    private void animateScale(View v) {
        ObjectAnimator sx = ObjectAnimator.ofFloat(v, "scaleX", 1f, 0.88f, 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(v, "scaleY", 1f, 0.88f, 1f);
        sx.setDuration(200);
        sy.setDuration(200);
        sx.start();
        sy.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (currentCall != null) currentCall.cancel();
    }
}
