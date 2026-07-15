package com.example.myapplication;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

/**
 * 前台 Service：在系统级悬浮框上实时显示蓝牙状态
 * 即使退出 App 也能继续监听并更新悬浮框
 *
 * 需要权限：SYSTEM_ALERT_WINDOW（运行时申请）/ FOREGROUND_SERVICE
 */
public class FloatingBluetoothService extends Service
        implements BluetoothStateReceiver.BluetoothStateListener {

    public static final String ACTION_STOP = "com.example.myapplication.ACTION_STOP_FLOAT";
    private static final String CHANNEL_ID  = "bluetooth_float_channel";
    private static final int    NOTIF_ID    = 1001;

    private WindowManager windowManager;
    private View          floatView;
    private WindowManager.LayoutParams layoutParams;

    private TextView  tvFloatStatus;
    private ImageView ivFloatDot;

    private BluetoothStateReceiver bluetoothReceiver;

    // -----------------------------------------------------------------------
    // 生命周期
    // -----------------------------------------------------------------------

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIF_ID, buildNotification("蓝牙状态监听中"));

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createFloatView();

        bluetoothReceiver = new BluetoothStateReceiver(this);
        IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        registerReceiver(bluetoothReceiver, filter);

        // 启动时立即同步当前状态
        refreshState();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY; // 被系统杀死后自动重启
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (bluetoothReceiver != null) {
            unregisterReceiver(bluetoothReceiver);
        }
        if (floatView != null && windowManager != null) {
            windowManager.removeView(floatView);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // -----------------------------------------------------------------------
    // 悬浮框创建
    // -----------------------------------------------------------------------

    private void createFloatView() {
        // 外层容器
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(android.view.Gravity.CENTER_VERTICAL);
        container.setPadding(dp(12), dp(8), dp(12), dp(8));
        container.setBackgroundColor(0xEE1976D2);  // 半透明蓝

        // 状态圆点
        ivFloatDot = new ImageView(this);
        int dotSize = dp(10);
        LinearLayout.LayoutParams dotParams =
                new LinearLayout.LayoutParams(dotSize, dotSize);
        dotParams.setMarginEnd(dp(8));
        ivFloatDot.setLayoutParams(dotParams);
        ivFloatDot.setBackgroundColor(0xFFFFFFFF);
        makeCircle(ivFloatDot, dotSize);
        container.addView(ivFloatDot);

        // 状态文字
        tvFloatStatus = new TextView(this);
        tvFloatStatus.setTextColor(0xFFFFFFFF);
        tvFloatStatus.setTextSize(13f);
        tvFloatStatus.setText("读取中…");
        container.addView(tvFloatStatus);

        // 关闭按钮
        TextView btnClose = new TextView(this);
        btnClose.setText("  ×");
        btnClose.setTextColor(0xCCFFFFFF);
        btnClose.setTextSize(16f);
        btnClose.setOnClickListener(v -> stopSelf());
        container.addView(btnClose);

        floatView = container;

        // WindowManager 参数
        int wmType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                wmType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.x = 20;
        layoutParams.y = 120;

        windowManager.addView(floatView, layoutParams);

        // 支持拖动
        enableDrag(floatView);
    }

    /** 将 View 外观改为圆形（通过 ShapeDrawable 近似） */
    private void makeCircle(View view, int size) {
        android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(0xFFFFFFFF);
        view.setBackground(circle);
    }

    // -----------------------------------------------------------------------
    // 拖动逻辑
    // -----------------------------------------------------------------------

    private void enableDrag(View view) {
        view.setOnTouchListener(new View.OnTouchListener() {
            private int initX, initY;
            private float touchX, touchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX  = layoutParams.x;
                        initY  = layoutParams.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        layoutParams.x = initX + (int)(event.getRawX() - touchX);
                        layoutParams.y = initY + (int)(event.getRawY() - touchY);
                        windowManager.updateViewLayout(floatView, layoutParams);
                        return true;
                }
                return false;
            }
        });
    }

    // -----------------------------------------------------------------------
    // 蓝牙状态回调
    // -----------------------------------------------------------------------

    @Override
    public void onBluetoothStateChanged(int state, String stateText) {
        updateFloatView(state, stateText);
        updateNotification(stateText);
    }

    private void refreshState() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            updateFloatView(BluetoothAdapter.ERROR, "不支持蓝牙");
            return;
        }
        int state = adapter.getState();
        onBluetoothStateChanged(state, BluetoothStateReceiver.getStateText(state));
    }

    private void updateFloatView(int state, String text) {
        if (tvFloatStatus == null || ivFloatDot == null) return;

        int bgColor;
        int dotColor;
        switch (state) {
            case BluetoothAdapter.STATE_ON:
                bgColor  = 0xEE1976D2;  // 蓝
                dotColor = 0xFF4CAF50;  // 绿点
                break;
            case BluetoothAdapter.STATE_OFF:
                bgColor  = 0xEE616161;  // 灰
                dotColor = 0xFFBDBDBD;  // 灰点
                break;
            case BluetoothAdapter.STATE_TURNING_ON:
                bgColor  = 0xEE1565C0;  // 深蓝
                dotColor = 0xFFFFEB3B;  // 黄点（过渡）
                break;
            case BluetoothAdapter.STATE_TURNING_OFF:
                bgColor  = 0xEE9E9E9E;  // 浅灰
                dotColor = 0xFFFF9800;  // 橙点（过渡）
                break;
            default:
                bgColor  = 0xEEB71C1C;
                dotColor = 0xFFFFFFFF;
                break;
        }

        final int finalBg   = bgColor;
        final int finalDot  = dotColor;
        final String finalText = text;

        // WindowManager 操作必须在主线程
        floatView.post(() -> {
            floatView.setBackgroundColor(finalBg);
            android.graphics.drawable.GradientDrawable circle =
                    new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(finalDot);
            ivFloatDot.setBackground(circle);
            tvFloatStatus.setText(finalText);
        });
    }

    // -----------------------------------------------------------------------
    // 前台通知
    // -----------------------------------------------------------------------

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "蓝牙状态悬浮框", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("保持悬浮框蓝牙状态监听");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        Intent stopIntent = new Intent(this, FloatingBluetoothService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(
                this, 0, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPending = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("蓝牙状态监听")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_bluetooth)
                .setContentIntent(openPending)
                .addAction(0, "停止监听", stopPending)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String text) {
        Notification notif = buildNotification(text);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIF_ID, notif);
    }

    // -----------------------------------------------------------------------
    // 工具方法
    // -----------------------------------------------------------------------

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }
}
