package com.example.myapplication;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 扫描记录 JSON 文件存储
 * 文件路径: /data/data/<pkg>/files/scan_records.json
 */
public class ScanStorage {

    private static final String FILE_NAME = "scan_records.json";
    private static final String TAG = "ScanStorage";

    private final File file;

    public ScanStorage(Context context) {
        this.file = new File(context.getFilesDir(), FILE_NAME);
    }

    /**
     * 保存一条扫描记录
     */
    public void save(ScanRecord record) {
        JSONArray records = loadJsonArray();
        try {
            JSONObject obj = new JSONObject();
            obj.put("content", record.content);
            obj.put("format", record.format != null ? record.format : "UNKNOWN");
            obj.put("timestamp", record.timestamp);
            obj.put("type", record.typeLabel);
            records.put(obj);
            writeJsonArray(records);
        } catch (Exception e) {
            Log.e(TAG, "保存扫描记录失败", e);
        }
    }

    /**
     * 读取全部扫描记录（按时间倒序）
     */
    public List<ScanRecord> loadAll() {
        List<ScanRecord> list = new ArrayList<>();
        JSONArray records = loadJsonArray();
        try {
            for (int i = records.length() - 1; i >= 0; i--) {
                JSONObject obj = records.getJSONObject(i);
                ScanRecord r = new ScanRecord();
                r.content = obj.optString("content", "");
                r.format = obj.optString("format", "UNKNOWN");
                r.timestamp = obj.optLong("timestamp", 0);
                r.typeLabel = obj.optString("type", "文本");
                list.add(r);
            }
        } catch (Exception e) {
            Log.e(TAG, "读取扫描记录失败", e);
        }
        return list;
    }

    /**
     * 获取总扫描次数
     */
    public int getTotalCount() {
        return loadJsonArray().length();
    }

    /**
     * 获取各类型统计（用于饼图/条形图展示）
     * 返回 Map<类型标签, 数量>
     */
    public Map<String, Integer> getTypeStatistics() {
        Map<String, Integer> stats = new HashMap<>();
        JSONArray records = loadJsonArray();
        try {
            for (int i = 0; i < records.length(); i++) {
                JSONObject obj = records.getJSONObject(i);
                String type = obj.optString("type", "文本");
                stats.put(type, stats.getOrDefault(type, 0) + 1);
            }
        } catch (Exception e) {
            Log.e(TAG, "统计失败", e);
        }
        return stats;
    }

    /**
     * 获取今日扫描次数
     */
    public int getTodayCount() {
        int count = 0;
        Calendar today = Calendar.getInstance();
        JSONArray records = loadJsonArray();
        try {
            for (int i = 0; i < records.length(); i++) {
                JSONObject obj = records.getJSONObject(i);
                long ts = obj.optLong("timestamp", 0);
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(ts);
                if (cal.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                        && cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) {
                    count++;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "统计今日失败", e);
        }
        return count;
    }

    /**
     * 获取最近 N 天的每日扫描次数
     */
    public Map<String, Integer> getDailyStats(int days) {
        Map<String, Integer> daily = new HashMap<>();
        SimpleDateFormat sdf = new SimpleDateFormat("MM-dd", Locale.getDefault());
        Calendar cal = Calendar.getInstance();

        // 初始化所有日期
        for (int i = days - 1; i >= 0; i--) {
            cal.setTimeInMillis(System.currentTimeMillis());
            cal.add(Calendar.DAY_OF_YEAR, -i);
            daily.put(sdf.format(cal.getTime()), 0);
        }

        // 统计
        JSONArray records = loadJsonArray();
        try {
            long cutoff = System.currentTimeMillis() - (long) days * 24 * 3600 * 1000;
            for (int i = 0; i < records.length(); i++) {
                JSONObject obj = records.getJSONObject(i);
                long ts = obj.optLong("timestamp", 0);
                if (ts >= cutoff) {
                    String dateKey = sdf.format(new Date(ts));
                    daily.put(dateKey, daily.getOrDefault(dateKey, 0) + 1);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "每日统计失败", e);
        }
        return daily;
    }

    /**
     * 清空所有记录
     */
    public void clearAll() {
        writeJsonArray(new JSONArray());
    }

    // ---- 内部 JSON 读写 ----

    private JSONArray loadJsonArray() {
        try {
            if (!file.exists()) return new JSONArray();
            FileInputStream fis = new FileInputStream(file);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(fis, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();
            String json = sb.toString().trim();
            if (json.isEmpty()) return new JSONArray();
            return new JSONArray(json);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void writeJsonArray(JSONArray arr) {
        try {
            FileOutputStream fos = new FileOutputStream(file);
            OutputStreamWriter writer = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
            writer.write(arr.toString(2));  // 缩进 2 空格，方便调试
            writer.flush();
            writer.close();
        } catch (Exception e) {
            Log.e(TAG, "写入扫描记录失败", e);
        }
    }
}
