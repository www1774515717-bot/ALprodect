package com.example.myapplication;

/**
 * 单条扫描记录数据模型
 */
public class ScanRecord {
    public String content;      // 扫描内容
    public String format;       // 码制 (QR_CODE, CODE_128 等)
    public long timestamp;      // 扫描时间戳 (毫秒)
    public String typeLabel;    // 内容类型标签 (URL/文本/电话/等)

    public ScanRecord() {}

    public ScanRecord(String content, String format, long timestamp) {
        this.content = content;
        this.format = format;
        this.timestamp = timestamp;
        this.typeLabel = classifyContent(content);
    }

    /**
     * 根据扫描内容自动分类
     */
    public static String classifyContent(String content) {
        if (content == null || content.isEmpty()) return "空";
        String lower = content.toLowerCase().trim();
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return "链接";
        } else if (lower.startsWith("tel:") || content.matches("^[\\d\\-+() ]{7,}$")) {
            return "电话";
        } else if (lower.startsWith("mailto:") || content.contains("@")) {
            return "邮箱";
        } else if (lower.startsWith("geo:")) {
            return "位置";
        } else if (lower.startsWith("wifi:")) {
            return "Wi-Fi";
        } else if (lower.startsWith("matmsg:") || lower.startsWith("begin:vc")) {
            return "名片";
        } else if (content.matches("^[\\d]+$")) {
            return "数字";
        } else {
            return "文本";
        }
    }
}
