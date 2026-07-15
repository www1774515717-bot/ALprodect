package com.example.myapplication;

import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 蓝牙状态广播接收器
 * 监听蓝牙开关的所有状态变化：
 *   STATE_OFF         (10) -> 已关闭
 *   STATE_TURNING_ON  (11) -> 正在开启
 *   STATE_ON          (12) -> 已开启
 *   STATE_TURNING_OFF (13) -> 正在关闭
 */
public class BluetoothStateReceiver extends BroadcastReceiver {

    public interface BluetoothStateListener {
        void onBluetoothStateChanged(int state, String stateText);
    }

    private final BluetoothStateListener listener;

    public BluetoothStateReceiver(BluetoothStateListener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(intent.getAction())) {
            int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
            String stateText = getStateText(state);
            if (listener != null) {
                listener.onBluetoothStateChanged(state, stateText);
            }
        }
    }

    /**
     * 将蓝牙状态码转为可读文字
     */
    public static String getStateText(int state) {
        switch (state) {
            case BluetoothAdapter.STATE_OFF:
                return "蓝牙已关闭";
            case BluetoothAdapter.STATE_TURNING_ON:
                return "蓝牙正在开启…";
            case BluetoothAdapter.STATE_ON:
                return "蓝牙已开启";
            case BluetoothAdapter.STATE_TURNING_OFF:
                return "蓝牙正在关闭…";
            default:
                return "蓝牙状态未知";
        }
    }
}
