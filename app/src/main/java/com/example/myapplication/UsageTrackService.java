package com.example.myapplication;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;

import java.util.Calendar;
import java.util.List;

/**
 * 前台服务：实时追踪屏幕解锁/锁定 + 应用切换 + 停留时长
 */
public class UsageTrackService extends Service {

    private static final String CHANNEL_ID = "usage_track_channel";
    private static final int NOTIFY_ID = 2001;
    private static final long POLL_INTERVAL = 2000; // 每 2 秒轮询当前前台应用

    public static boolean isRunning = false;

    private Handler bgHandler;
    private HandlerThread bgThread;
    private BroadcastReceiver screenReceiver;

    private String currentPkg = "";
    private String currentAppName = "";
    private long currentEnterTime = 0;
    private boolean screenOn = true;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFY_ID, buildNotification("使用追踪运行中"));

        isRunning = true;

        // 后台线程
        bgThread = new HandlerThread("UsageTrackBg");
        bgThread.start();
        bgHandler = new Handler(bgThread.getLooper());

        // 注册屏幕状态广播
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    onScreenOn();
                } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    onScreenOff();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenReceiver, filter);

        // 开始轮询前台应用
        bgHandler.post(pollRunnable);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        // 记录离开当前应用
        recordCurrentAppClose();

        bgHandler.removeCallbacks(pollRunnable);
        bgThread.quitSafely();
        if (screenReceiver != null) {
            unregisterReceiver(screenReceiver);
        }
        super.onDestroy();
    }

    // ---- 屏幕事件 ----

    private void onScreenOn() {
        screenOn = true;
        long now = System.currentTimeMillis();
        UsageStorage.append(this, UsageRecord.screenOn(now));
        // 屏幕解锁后立即轮询一次
        bgHandler.post(pollRunnable);
    }

    private void onScreenOff() {
        screenOn = false;
        long now = System.currentTimeMillis();
        // 记录离开当前应用
        recordCurrentAppClose();
        UsageStorage.append(this, UsageRecord.screenOff(now));
    }

    // ---- 应用轮询 ----

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!screenOn) {
                bgHandler.postDelayed(this, POLL_INTERVAL);
                return;
            }
            detectForegroundApp();
            bgHandler.postDelayed(this, POLL_INTERVAL);
        }
    };

    private void detectForegroundApp() {
        long now = System.currentTimeMillis();

        String topPkg = getForegroundPackage();
        if (topPkg == null || topPkg.isEmpty()) return;

        // 忽略自身
        if (topPkg.equals(getPackageName())) return;

        if (topPkg.equals(currentPkg)) return; // 没切换

        // 离开上一个应用
        recordCurrentAppClose();

        // 进入新应用
        currentPkg = topPkg;
        currentAppName = getAppName(currentPkg);
        currentEnterTime = now;

        UsageStorage.append(this, UsageRecord.appOpen(currentPkg, currentAppName, now));
    }

    private void recordCurrentAppClose() {
        long now = System.currentTimeMillis();
        if (currentPkg != null && !currentPkg.isEmpty() && currentEnterTime > 0) {
            long duration = (now - currentEnterTime) / 1000; // 秒
            if (duration >= 1) { // 至少停留 1 秒才记录
                UsageStorage.append(this, UsageRecord.appClose(
                        currentPkg, currentAppName, now, duration));
            }
        }
        currentPkg = "";
        currentAppName = "";
        currentEnterTime = 0;
    }

    /**
     * 通过 UsageStatsManager 获取当前前台应用包名
     */
    private String getForegroundPackage() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        if (usm == null) return null;

        long endTime = System.currentTimeMillis();
        long beginTime = endTime - 10000; // 最近 10 秒

        List<android.app.usage.UsageStats> stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY, beginTime, endTime);

        if (stats == null || stats.isEmpty()) return null;

        // 取 lastTimeUsed 最大的那个
        android.app.usage.UsageStats top = null;
        for (android.app.usage.UsageStats s : stats) {
            if (top == null || s.getLastTimeUsed() > top.getLastTimeUsed()) {
                top = s;
            }
        }
        return top != null ? top.getPackageName() : null;
    }

    private String getAppName(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(
                    pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    // ---- 通知 ----

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "使用追踪", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("应用使用时间追踪服务");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        Intent intent = new Intent(this, UsageTrackActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("使用追踪")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_recent_history)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }
}
