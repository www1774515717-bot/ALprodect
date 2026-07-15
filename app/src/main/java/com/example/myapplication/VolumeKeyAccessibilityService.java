package com.example.myapplication;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Build;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * 无障碍服务：全局监听音量键长按（500ms），触发后台静默拍照
 */
public class VolumeKeyAccessibilityService extends AccessibilityService {

    private static final long LONG_PRESS_THRESHOLD = 500; // 长按阈值 ms
    private static final int TARGET_KEY = KeyEvent.KEYCODE_VOLUME_DOWN;

    private long keyDownTime = 0;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        // 无障碍服务启动时，预启动相机服务，确保锁屏状态也能拍照
        Intent intent = new Intent(this, StealthCameraService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (keyCode != TARGET_KEY) return false;

        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            // 记录按下时间，不拦截 → 系统正常处理音量
            keyDownTime = System.currentTimeMillis();
            return false;
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            if (keyDownTime > 0) {
                long elapsed = System.currentTimeMillis() - keyDownTime;
                keyDownTime = 0;
                if (elapsed >= LONG_PRESS_THRESHOLD) {
                    dispatchCapture();
                }
            }
            return false;
        }
        return false;
    }

    private void dispatchCapture() {
        Intent intent = new Intent(this, StealthCameraService.class);
        intent.setAction("CAPTURE");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }
}
