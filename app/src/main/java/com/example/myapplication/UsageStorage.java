package com.example.myapplication;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * 使用记录 JSON 持久化存储
 */
public class UsageStorage {

    private static final String FILE_NAME = "usage_records.json";

    private static File getFile(Context ctx) {
        return new File(ctx.getFilesDir(), FILE_NAME);
    }

    /** 加载全部记录 */
    public static List<UsageRecord> loadAll(Context ctx) {
        List<UsageRecord> list = new ArrayList<>();
        File file = getFile(ctx);
        if (!file.exists()) return list;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) {
                list.add(fromJson(arr.getJSONObject(i)));
            }
        } catch (Exception ignored) {}
        return list;
    }

    /** 追加一条记录 */
    public static void append(Context ctx, UsageRecord record) {
        List<UsageRecord> list = loadAll(ctx);
        list.add(record);
        if (list.size() > 5000) {
            list = list.subList(list.size() - 5000, list.size());
        }
        save(ctx, list);
    }

    private static void save(Context ctx, List<UsageRecord> list) {
        File file = getFile(ctx);
        JSONArray arr = new JSONArray();
        for (UsageRecord r : list) arr.put(toJson(r));
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(arr.toString());
            writer.flush();
        } catch (Exception ignored) {}
    }

    /** 获取今日记录 */
    public static List<UsageRecord> loadToday(Context ctx) {
        List<UsageRecord> all = loadAll(ctx);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();

        List<UsageRecord> today = new ArrayList<>();
        for (UsageRecord r : all) {
            if (r.timestamp >= todayStart) today.add(r);
        }
        return today;
    }

    /** 清空 */
    public static void clearAll(Context ctx) {
        File file = getFile(ctx);
        if (file.exists()) file.delete();
    }

    private static JSONObject toJson(UsageRecord r) {
        JSONObject o = new JSONObject();
        try {
            o.put("type", r.type != null ? r.type : "");
            o.put("packageName", r.packageName != null ? r.packageName : "");
            o.put("appName", r.appName != null ? r.appName : "");
            o.put("timestamp", r.timestamp);
            o.put("duration", r.duration);
        } catch (Exception ignored) {}
        return o;
    }

    private static UsageRecord fromJson(JSONObject o) {
        UsageRecord r = new UsageRecord();
        r.type = o.optString("type");
        r.packageName = o.optString("packageName");
        r.appName = o.optString("appName");
        r.timestamp = o.optLong("timestamp");
        r.duration = o.optLong("duration");
        return r;
    }
}
