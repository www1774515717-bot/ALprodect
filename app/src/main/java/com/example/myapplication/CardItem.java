package com.example.myapplication;

/**
 * 功能卡片数据模型
 *
 * 三种类型：
 *   HEADER  — 分类标题（不可拖拽）
 *   CARD    — 半宽卡片（GridLayoutManager span=1）
 *   CARD_FULL — 全宽高亮卡片（span=2）
 */
public class CardItem {

    public enum Type { HEADER, CARD, CARD_FULL }

    // ---- 通用字段 ----
    private Type type;
    private String emoji;          // 卡片/标题 emoji
    private String title;          // 标题文字
    private String subtitle;       // 卡片描述（HEADER 为 null）
    private int bgDrawable;        // 背景 drawable resId
    private String targetActivity; // 目标 Activity 全类名（HEADER 为 null）

    // ---- 序列化标识 ----
    private String id;             // 用于保存顺序的唯一 key

    public CardItem(Type type, String id, String emoji, String title,
                    String subtitle, int bgDrawable, String targetActivity) {
        this.type = type;
        this.id = id;
        this.emoji = emoji;
        this.title = title;
        this.subtitle = subtitle;
        this.bgDrawable = bgDrawable;
        this.targetActivity = targetActivity;
    }

    // ---- Getters ----
    public Type getType()           { return type; }
    public String getId()           { return id; }
    public String getEmoji()        { return emoji; }
    public String getTitle()        { return title; }
    public String getSubtitle()     { return subtitle; }
    public int    getBgDrawable()   { return bgDrawable; }
    public String getTargetActivity(){ return targetActivity; }

    // ---- Setters (拖拽换序后需更新) ----
    public void setType(Type type)                 { this.type = type; }
    public void setBgDrawable(int bgDrawable)      { this.bgDrawable = bgDrawable; }
}
