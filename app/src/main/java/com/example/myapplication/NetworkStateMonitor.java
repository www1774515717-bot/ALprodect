package com.example.myapplication;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

/**
 * 网络状态监听工具类
 *
 * 使用 ConnectivityManager.NetworkCallback（API 21+）实时监听网络可用性，
 * 同时提供静态方法快速查询当前状态。
 *
 * 网络类型枚举：
 *   WIFI        — Wi-Fi 可用
 *   CELLULAR    — 移动数据可用
 *   ETHERNET    — 以太网可用
 *   OTHER       — 其他类型可用
 *   UNAVAILABLE — 无网络
 */
public class NetworkStateMonitor {

    // -----------------------------------------------------------------------
    // 网络类型枚举
    // -----------------------------------------------------------------------

    public enum NetworkType {
        WIFI("Wi-Fi"),
        CELLULAR("移动数据"),
        ETHERNET("以太网"),
        OTHER("其他网络"),
        UNAVAILABLE("无网络");

        private final String label;
        NetworkType(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    // -----------------------------------------------------------------------
    // 回调接口
    // -----------------------------------------------------------------------

    public interface NetworkStateListener {
        /**
         * 网络状态变化时回调（已切换到主线程）
         *
         * @param available  是否可用
         * @param type       网络类型
         * @param typeLabel  网络类型文字
         */
        void onNetworkStateChanged(boolean available, NetworkType type, String typeLabel);
    }

    // -----------------------------------------------------------------------
    // 字段
    // -----------------------------------------------------------------------

    private final ConnectivityManager connectivityManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private NetworkStateListener listener;
    private ConnectivityManager.NetworkCallback networkCallback;

    // -----------------------------------------------------------------------
    // 构造
    // -----------------------------------------------------------------------

    public NetworkStateMonitor(Context context) {
        connectivityManager = (ConnectivityManager)
                context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    // -----------------------------------------------------------------------
    // 启动 / 停止监听
    // -----------------------------------------------------------------------

    public void startMonitoring(NetworkStateListener listener) {
        this.listener = listener;

        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();

        networkCallback = new ConnectivityManager.NetworkCallback() {

            @Override
            public void onAvailable(@NonNull Network network) {
                NetworkType type = getNetworkType(network);
                notifyListener(true, type);
            }

            @Override
            public void onLost(@NonNull Network network) {
                // 检查是否还有其他可用网络
                NetworkType current = getCurrentNetworkType();
                if (current == NetworkType.UNAVAILABLE) {
                    notifyListener(false, NetworkType.UNAVAILABLE);
                } else {
                    notifyListener(true, current);
                }
            }

            @Override
            public void onCapabilitiesChanged(@NonNull Network network,
                                              @NonNull NetworkCapabilities caps) {
                boolean thisNetOk = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);

                if (thisNetOk) {
                    // 当前网络可用，直接上报
                    notifyListener(true, getNetworkType(network));
                } else {
                    // 当前网络不可用（例如 Wi-Fi 断开），先检查是否还有其他可用网络
                    // 避免 Wi-Fi 断开瞬间、移动数据切换完成前，出现短暂"无网络"闪烁
                    NetworkType fallback = getCurrentNetworkType();
                    if (fallback != NetworkType.UNAVAILABLE) {
                        notifyListener(true, fallback);
                    } else {
                        notifyListener(false, NetworkType.UNAVAILABLE);
                    }
                }
            }
        };

        connectivityManager.registerNetworkCallback(request, networkCallback);
    }

    public void stopMonitoring() {
        if (networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {}
            networkCallback = null;
        }
    }

    // -----------------------------------------------------------------------
    // 即时查询（不依赖回调，用于界面刷新）
    // -----------------------------------------------------------------------

    public NetworkType getCurrentNetworkType() {
        if (connectivityManager == null) return NetworkType.UNAVAILABLE;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network active = connectivityManager.getActiveNetwork();
            if (active == null) return NetworkType.UNAVAILABLE;
            NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
            if (caps == null) return NetworkType.UNAVAILABLE;
            return detectType(caps);
        } else {
            // API < 23 fallback
            android.net.NetworkInfo info = connectivityManager.getActiveNetworkInfo();
            if (info == null || !info.isConnected()) return NetworkType.UNAVAILABLE;
            if (info.getType() == ConnectivityManager.TYPE_WIFI) return NetworkType.WIFI;
            if (info.getType() == ConnectivityManager.TYPE_MOBILE) return NetworkType.CELLULAR;
            return NetworkType.OTHER;
        }
    }

    public boolean isNetworkAvailable() {
        return getCurrentNetworkType() != NetworkType.UNAVAILABLE;
    }

    // -----------------------------------------------------------------------
    // 内部工具
    // -----------------------------------------------------------------------

    private NetworkType getNetworkType(Network network) {
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(network);
        if (caps == null) return NetworkType.UNAVAILABLE;
        return detectType(caps);
    }

    private NetworkType detectType(NetworkCapabilities caps) {
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))     return NetworkType.WIFI;
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return NetworkType.CELLULAR;
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return NetworkType.ETHERNET;
        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NetworkType.OTHER;
        return NetworkType.UNAVAILABLE;
    }

    private void notifyListener(boolean available, NetworkType type) {
        if (listener == null) return;
        mainHandler.post(() ->
                listener.onNetworkStateChanged(available, type, type.getLabel()));
    }
}
