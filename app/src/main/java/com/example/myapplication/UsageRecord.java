package com.example.myapplication;

/**
 * 使用记录数据模型
 * type: screen_on / screen_off / app_open / app_close
 */
public class UsageRecord {
    public String type;        // screen_on | screen_off | app_open | app_close
    public String packageName; // 应用包名（仅 app 事件有值）
    public String appName;     // 应用显示名
    public long timestamp;     // 事件发生时间戳（毫秒）
    public long duration;      // 停留时长（秒），仅 app_close 有效

    public UsageRecord() {}

    public UsageRecord(String type, String packageName, String appName, long timestamp, long duration) {
        this.type = type;
        this.packageName = packageName;
        this.appName = appName;
        this.timestamp = timestamp;
        this.duration = duration;
    }

    /** 屏幕解锁 */
    public static UsageRecord screenOn(long ts) {
        return new UsageRecord("screen_on", null, null, ts, 0);
    }

    /** 屏幕锁定 */
    public static UsageRecord screenOff(long ts) {
        return new UsageRecord("screen_off", null, null, ts, 0);
    }

    /** 打开应用 */
    public static UsageRecord appOpen(String pkg, String name, long ts) {
        return new UsageRecord("app_open", pkg, name, ts, 0);
    }

    /** 离开应用（含停留时长） */
    public static UsageRecord appClose(String pkg, String name, long ts, long durationSec) {
        return new UsageRecord("app_close", pkg, name, ts, durationSec);
    }

    public String getTypeLabel() {
        switch (type) {
            case "screen_on":  return "解锁";
            case "screen_off": return "锁屏";
            case "app_open":   return "打开";
            case "app_close":  return "离开";
            default:           return type;
        }
    }
}
