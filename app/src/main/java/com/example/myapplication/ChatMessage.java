package com.example.myapplication;

/**
 * 聊天消息数据模型
 */
public class ChatMessage {

    public static final int TYPE_USER = 0;
    public static final int TYPE_AI   = 1;

    private String content;
    private final int type;
    private boolean isStreaming; // AI 正在流式输出中

    public ChatMessage(String content, int type) {
        this.content = content;
        this.type = type;
        this.isStreaming = false;
    }

    public String getContent()             { return content; }
    public void   setContent(String c)     { this.content = c; }
    public int    getType()                { return type; }
    public boolean isStreaming()           { return isStreaming; }
    public void   setStreaming(boolean s)  { this.isStreaming = s; }
}
