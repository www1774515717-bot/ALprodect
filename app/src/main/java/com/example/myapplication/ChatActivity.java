package com.example.myapplication;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * DeepSeek AI 对话 Activity
 * - 使用 OkHttp 调用 DeepSeek Chat API（SSE 流式输出）
 * - 消息气泡：用户右侧紫色，AI 左侧深蓝
 * - 支持流式打字机效果
 */
public class ChatActivity extends AppCompatActivity {

    private static final String API_KEY  = "sk-338b79c17faf4191b54547457bc37357";
    //sk-dd58540a8dce4fd298d07eb9d37a8f3e
    private static final String BASE_URL = "https://api.deepseek.com/v1/chat/completions";
    private static final String MODEL    = "deepseek-chat";

    private RecyclerView   rvChat;
    private EditText       etInput;
    private TextView       btnSend;
    private TextView       tvStatusHint;

    private final List<ChatMessage>   messageList = new ArrayList<>();
    private final List<JSONObject>    history     = new ArrayList<>(); // API 历史消息
    private ChatAdapter               adapter;
    private final OkHttpClient        httpClient  = new OkHttpClient();
    private final Handler             mainHandler = new Handler(Looper.getMainLooper());

    private boolean isWaiting = false;  // 是否正在等待 AI 响应
    private Call    currentCall;        // 当前网络请求，用于取消

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        // 让键盘弹出时上移布局
        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN |
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        rvChat       = findViewById(R.id.rv_chat);
        etInput      = findViewById(R.id.et_input);
        btnSend      = findViewById(R.id.btn_send);
        tvStatusHint = findViewById(R.id.tv_status_hint);

        adapter = new ChatAdapter(messageList);
        rvChat.setLayoutManager(new LinearLayoutManager(this));
        rvChat.setAdapter(adapter);

        // 设置输入框 hint 颜色
        etInput.setHintTextColor(0x44FFFFFF);
        etInput.setHint("输入消息…");

        // 发送按钮
        btnSend.setOnClickListener(v -> {
            if (isWaiting) {
                stopRequest();
            } else {
                sendMessage();
            }
        });

        // 键盘 Send 键也触发发送
        etInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });

        // 返回按钮
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // 清空按钮
        findViewById(R.id.btn_clear).setOnClickListener(v -> clearChat());

        // 欢迎消息
        addAiMessage("你好！我是 DeepSeek，有什么可以帮你的？", false);
    }

    // ────────────────────────────────────────
    //  发送消息
    // ────────────────────────────────────────

    private void sendMessage() {
        String text = etInput.getText().toString().trim();
        if (TextUtils.isEmpty(text) || isWaiting) return;

        etInput.setText("");

        // 添加用户消息到界面
        ChatMessage userMsg = new ChatMessage(text, ChatMessage.TYPE_USER);
        messageList.add(userMsg);
        adapter.notifyItemInserted(messageList.size() - 1);
        scrollToBottom();

        // 记录到历史
        try {
            JSONObject userJson = new JSONObject();
            userJson.put("role", "user");
            userJson.put("content", text);
            history.add(userJson);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        // 添加 AI 占位消息（流式填充）
        ChatMessage aiMsg = new ChatMessage("", ChatMessage.TYPE_AI);
        aiMsg.setStreaming(true);
        messageList.add(aiMsg);
        int aiIndex = messageList.size() - 1;
        adapter.notifyItemInserted(aiIndex);
        scrollToBottom();

        // 状态更新
        setWaiting(true);

        // 调用 API
        callDeepSeekApi(aiIndex);
    }

    // ────────────────────────────────────────
    //  调用 DeepSeek API（SSE 流式）
    // ────────────────────────────────────────

    private void callDeepSeekApi(int aiIndex) {
        try {
            // 构造请求体
            JSONObject body = new JSONObject();
            body.put("model", MODEL);
            body.put("stream", true);

            JSONArray msgs = new JSONArray();
            // system prompt
            JSONObject sys = new JSONObject();
            sys.put("role", "system");
            sys.put("content", "你是一个有帮助的AI助手，使用简洁清晰的中文回答问题。");
            msgs.put(sys);
            // 历史消息（最多保留最近 20 条，防止 token 超限）
            int start = Math.max(0, history.size() - 20);
            for (int i = start; i < history.size(); i++) {
                msgs.put(history.get(i));
            }
            body.put("messages", msgs);
            body.put("max_tokens", 2048);
            body.put("temperature", 0.7);

            RequestBody reqBody = RequestBody.create(
                    body.toString(),
                    MediaType.parse("application/json; charset=utf-8"));

            Request request = new Request.Builder()
                    .url(BASE_URL)
                    .addHeader("Authorization", "Bearer " + API_KEY)
                    .addHeader("Accept", "text/event-stream")
                    .post(reqBody)
                    .build();

            currentCall = httpClient.newCall(request);
            currentCall.enqueue(new Callback() {
                @Override
                public void onFailure(@androidx.annotation.NonNull Call call, @androidx.annotation.NonNull IOException e) {
                    if (call.isCanceled()) return;
                    mainHandler.post(() -> {
                        updateAiMessage(aiIndex, "请求失败：" + e.getMessage(), false);
                        setWaiting(false);
                    });
                }

                @Override
                public void onResponse(@androidx.annotation.NonNull Call call,
                                       @androidx.annotation.NonNull Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        String errBody = response.body() != null ? response.body().string() : "unknown";
                        mainHandler.post(() -> {
                            updateAiMessage(aiIndex, "API 错误 " + response.code() + "：" + errBody, false);
                            setWaiting(false);
                        });
                        return;
                    }

                    ResponseBody responseBody = response.body();
                    if (responseBody == null) {
                        mainHandler.post(() -> {
                            updateAiMessage(aiIndex, "响应为空", false);
                            setWaiting(false);
                        });
                        return;
                    }

                    // 解析 SSE 流
                    StringBuilder fullText = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(responseBody.byteStream()))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            if (call.isCanceled()) break;
                            if (!line.startsWith("data: ")) continue;
                            String data = line.substring(6).trim();
                            if ("[DONE]".equals(data)) break;

                            try {
                                JSONObject chunk = new JSONObject(data);
                                JSONArray choices = chunk.optJSONArray("choices");
                                if (choices == null || choices.length() == 0) continue;
                                JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                                if (delta == null) continue;
                                String token = delta.optString("content", "");
                                if (!token.isEmpty()) {
                                    fullText.append(token);
                                    final String current = fullText.toString();
                                    mainHandler.post(() -> updateAiMessage(aiIndex, current, true));
                                }
                            } catch (JSONException ignored) {}
                        }
                    }

                    final String finalText = fullText.toString();
                    mainHandler.post(() -> {
                        updateAiMessage(aiIndex, finalText.isEmpty() ? "（无回复）" : finalText, false);
                        setWaiting(false);

                        // 将 AI 回复加入历史
                        try {
                            JSONObject aiJson = new JSONObject();
                            aiJson.put("role", "assistant");
                            aiJson.put("content", finalText);
                            history.add(aiJson);
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                    });
                }
            });

        } catch (JSONException e) {
            updateAiMessage(aiIndex, "构造请求失败：" + e.getMessage(), false);
            setWaiting(false);
        }
    }

    // ────────────────────────────────────────
    //  辅助方法
    // ────────────────────────────────────────

    private void updateAiMessage(int index, String content, boolean streaming) {
        if (index < 0 || index >= messageList.size()) return;
        ChatMessage msg = messageList.get(index);
        msg.setContent(content);
        msg.setStreaming(streaming);
        adapter.notifyItemChanged(index);
        scrollToBottom();
    }

    private void addAiMessage(String content, boolean streaming) {
        ChatMessage msg = new ChatMessage(content, ChatMessage.TYPE_AI);
        msg.setStreaming(streaming);
        messageList.add(msg);
        adapter.notifyItemInserted(messageList.size() - 1);
        scrollToBottom();
    }

    private void scrollToBottom() {
        rvChat.post(() -> rvChat.smoothScrollToPosition(
                Math.max(0, messageList.size() - 1)));
    }

    private void setWaiting(boolean waiting) {
        isWaiting = waiting;
        if (waiting) {
            btnSend.setText("■");
            tvStatusHint.setText("正在思考…");
            tvStatusHint.setTextColor(0xFFFFBF00);
            etInput.setEnabled(false);
        } else {
            btnSend.setText("↑");
            tvStatusHint.setText("准备就绪");
            tvStatusHint.setTextColor(0xFF4CAF50);
            etInput.setEnabled(true);
            currentCall = null;
        }
    }

    private void stopRequest() {
        if (currentCall != null) {
            currentCall.cancel();
        }
        // 找最后一条 AI 流式消息并标记结束
        for (int i = messageList.size() - 1; i >= 0; i--) {
            ChatMessage msg = messageList.get(i);
            if (msg.getType() == ChatMessage.TYPE_AI && msg.isStreaming()) {
                String cur = msg.getContent();
                updateAiMessage(i, cur.isEmpty() ? "（已停止）" : cur + " [已停止]", false);
                break;
            }
        }
        setWaiting(false);
    }

    private void clearChat() {
        messageList.clear();
        history.clear();
        adapter.notifyDataSetChanged();
        addAiMessage("对话已清空，有什么可以帮你的？", false);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (currentCall != null) currentCall.cancel();
    }
}
