package com.example.myapplication;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.text.format.Formatter;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class DeviceInfoActivity extends AppCompatActivity {

    private ProgressBar loadingProgress;
    private TextView tvLoading;
    private LinearLayout contentContainer;
    private LinearLayout layoutHardware;
    private LinearLayout layoutSystem;
    private LinearLayout layoutScreen;
    private LinearLayout layoutStorage;
    private LinearLayout layoutBattery;
    private LinearLayout layoutSensors;
    private LinearLayout layoutApps;
    private TextView tvAppCount;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_device_info);

        loadingProgress = findViewById(R.id.loading_progress);
        tvLoading = findViewById(R.id.tv_loading);
        contentContainer = findViewById(R.id.content_container);
        layoutHardware = findViewById(R.id.layout_hardware);
        layoutSystem = findViewById(R.id.layout_system);
        layoutScreen = findViewById(R.id.layout_screen);
        layoutStorage = findViewById(R.id.layout_storage);
        layoutBattery = findViewById(R.id.layout_battery);
        layoutSensors = findViewById(R.id.layout_sensors);
        layoutApps = findViewById(R.id.layout_apps);
        tvAppCount = findViewById(R.id.tv_app_count);

        // 在后台线程收集所有信息
        new Thread(this::collectAllInfo).start();
    }

    // ===================================================================
    // 进度 & 状态更新
    // ===================================================================

    private void updateProgress(int progress, String text) {
        mainHandler.post(() -> {
            loadingProgress.setProgress(progress);
            tvLoading.setText(text);
        });
    }

    private void showContent() {
        mainHandler.post(() -> {
            loadingProgress.setVisibility(ProgressBar.GONE);
            tvLoading.setVisibility(TextView.GONE);
            contentContainer.setVisibility(LinearLayout.VISIBLE);
        });
    }

    // ===================================================================
    // 统一收集入口
    // ===================================================================

    private void collectAllInfo() {
        try {
            updateProgress(5, "正在收集硬件信息…");
            collectHardwareInfo();

            updateProgress(20, "正在收集系统信息…");
            collectSystemInfo();

            updateProgress(35, "正在收集屏幕信息…");
            collectScreenInfo();

            updateProgress(45, "正在收集存储信息…");
            collectStorageInfo();

            updateProgress(55, "正在收集电池信息…");
            collectBatteryInfo();

            updateProgress(65, "正在收集传感器信息…");
            collectSensorInfo();

            updateProgress(75, "正在扫描已安装应用…");
            collectAppInfo();

            updateProgress(100, "收集完成");
            showContent();
        } catch (Exception e) {
            mainHandler.post(() -> tvLoading.setText("收集信息出错: " + e.getMessage()));
        }
    }

    // ===================================================================
    // 工具方法：创建 KV 行（Label : Value）
    // ===================================================================

    private LinearLayout createInfoRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setPadding(0, 6, 0, 6);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(13);
        tvLabel.setTextColor(0xAAFFFFFF);
        LinearLayout.LayoutParams lpLabel = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tvLabel.setLayoutParams(lpLabel);

        TextView tvValue = new TextView(this);
        tvValue.setText(value != null ? value : "N/A");
        tvValue.setTextSize(13);
        tvValue.setTextColor(0xCCFFFFFF);
        tvValue.setGravity(Gravity.END);
        LinearLayout.LayoutParams lpValue = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f);
        tvValue.setLayoutParams(lpValue);

        row.addView(tvLabel);
        row.addView(tvValue);
        return row;
    }

    private void addInfoRow(LinearLayout container, String label, String value) {
        mainHandler.post(() -> container.addView(createInfoRow(label, value)));
    }

    // ===================================================================
    // 1. 硬件信息
    // ===================================================================

    private void collectHardwareInfo() {
        addInfoRow(layoutHardware, "制造商", Build.MANUFACTURER);
        addInfoRow(layoutHardware, "品牌", Build.BRAND);
        addInfoRow(layoutHardware, "型号", Build.MODEL);
        addInfoRow(layoutHardware, "产品名", Build.PRODUCT);
        addInfoRow(layoutHardware, "设备代号", Build.DEVICE);
        addInfoRow(layoutHardware, "主板", Build.BOARD);
        addInfoRow(layoutHardware, "硬件平台", Build.HARDWARE);

        // CPU 架构
        String cpuAbi;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cpuAbi = Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0
                    ? join(Build.SUPPORTED_ABIS, ", ") : Build.CPU_ABI;
        } else {
            cpuAbi = Build.CPU_ABI;
        }
        addInfoRow(layoutHardware, "CPU 架构", cpuAbi);

        // CPU 核心数
        int cores = Runtime.getRuntime().availableProcessors();
        addInfoRow(layoutHardware, "CPU 核心数", String.valueOf(cores));

        // CPU 最大频率
        String cpuMaxFreq = readCpuMaxFreq();
        if (cpuMaxFreq != null) {
            addInfoRow(layoutHardware, "CPU 最高频率", cpuMaxFreq);
        }

        // 总内存
        String totalRam = getTotalRam();
        addInfoRow(layoutHardware, "总内存 (RAM)", totalRam);

        // 可用内存
        String availRam = getAvailableRam();
        addInfoRow(layoutHardware, "可用内存 (RAM)", availRam);
    }

    // ===================================================================
    // 2. 系统信息
    // ===================================================================

    private void collectSystemInfo() {
        addInfoRow(layoutSystem, "Android 版本", Build.VERSION.RELEASE);
        addInfoRow(layoutSystem, "API 级别", String.valueOf(Build.VERSION.SDK_INT));
        addInfoRow(layoutSystem, "构建 ID", Build.DISPLAY);
        addInfoRow(layoutSystem, "构建指纹", Build.FINGERPRINT);

        // 安全补丁
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            addInfoRow(layoutSystem, "安全补丁级别", Build.VERSION.SECURITY_PATCH);
        }

        addInfoRow(layoutSystem, "构建类型", Build.TYPE);
        addInfoRow(layoutSystem, "用户", Build.USER);
        addInfoRow(layoutSystem, "构建标签", Build.TAGS);
        addInfoRow(layoutSystem, "Bootloader", Build.BOOTLOADER);
        addInfoRow(layoutSystem, "Radio 版本", Build.getRadioVersion());

        // 内核版本
        String kernel = readKernelVersion();
        if (kernel != null) {
            addInfoRow(layoutSystem, "内核版本", kernel);
        }

        // 开机时长
        long uptimeMillis = SystemClock.elapsedRealtime();
        String uptime = formatDuration(uptimeMillis);
        addInfoRow(layoutSystem, "开机时长", uptime);

        // 系统语言
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        addInfoRow(layoutSystem, "系统语言", locale.getDisplayLanguage() + " (" + locale + ")");

        // 时区
        addInfoRow(layoutSystem, "时区", TimeZone.getDefault().getID());

        // Android ID (隐私数据，仅展示前8位)
        @SuppressLint("HardwareIds")
        String androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        if (androidId != null && androidId.length() >= 8) {
            addInfoRow(layoutSystem, "Android ID", androidId.substring(0, 8) + "****");
        }

        // IP 地址
        String localIp = getLocalIpAddress();
        if (localIp != null) {
            addInfoRow(layoutSystem, "本地 IP", localIp);
        }

        // Wi-Fi MAC (Android 10+ 返回随机 MAC)
        addInfoRow(layoutSystem, "Wi-Fi MAC", getWifiMacAddress());
    }

    // ===================================================================
    // 3. 屏幕信息
    // ===================================================================

    private void collectScreenInfo() {
        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (wm != null) {
            wm.getDefaultDisplay().getRealMetrics(metrics);
        }

        int widthPx = metrics.widthPixels;
        int heightPx = metrics.heightPixels;
        addInfoRow(layoutScreen, "分辨率", widthPx + " x " + heightPx + " px");

        float density = metrics.density;
        addInfoRow(layoutScreen, "屏幕密度", density + " (" + metrics.densityDpi + " dpi)");
        addInfoRow(layoutScreen, "xdpi / ydpi", String.format(Locale.US, "%.1f / %.1f",
                metrics.xdpi, metrics.ydpi));

        // 屏幕尺寸 (英寸)
        double diagonalInches = Math.sqrt(
                Math.pow(widthPx / metrics.xdpi, 2) + Math.pow(heightPx / metrics.ydpi, 2));
        addInfoRow(layoutScreen, "屏幕尺寸", String.format(Locale.US, "%.1f 英寸", diagonalInches));

        addInfoRow(layoutScreen, "scaledDensity", String.valueOf(metrics.scaledDensity));
        addInfoRow(layoutScreen, "刷新率", String.format(Locale.US, "%.1f Hz",
                wm != null ? wm.getDefaultDisplay().getRefreshRate() : 60f));
    }

    // ===================================================================
    // 4. 存储信息
    // ===================================================================

    @SuppressWarnings("deprecation")
    private void collectStorageInfo() {
        // 内部存储
        File dataDir = Environment.getDataDirectory();
        StatFs statFs = new StatFs(dataDir.getPath());

        long blockSize, totalBlocks, availBlocks;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            blockSize = statFs.getBlockSizeLong();
            totalBlocks = statFs.getBlockCountLong();
            availBlocks = statFs.getAvailableBlocksLong();
        } else {
            blockSize = statFs.getBlockSize();
            totalBlocks = statFs.getBlockCount();
            availBlocks = statFs.getAvailableBlocks();
        }

        long totalBytes = blockSize * totalBlocks;
        long availBytes = blockSize * availBlocks;
        long usedBytes = totalBytes - availBytes;

        addInfoRow(layoutStorage, "总存储", Formatter.formatFileSize(this, totalBytes));
        addInfoRow(layoutStorage, "已用存储", Formatter.formatFileSize(this, usedBytes));
        addInfoRow(layoutStorage, "可用存储", Formatter.formatFileSize(this, availBytes));

        // 使用率百分比
        int usagePercent = totalBytes > 0 ? (int) (usedBytes * 100 / totalBytes) : 0;
        addInfoRow(layoutStorage, "使用率", usagePercent + "%");

        // 外部存储（SD 卡）
        if (Environment.getExternalStorageState().equals(Environment.MEDIA_MOUNTED)) {
            File extDir = Environment.getExternalStorageDirectory();
            if (extDir != null) {
                try {
                    StatFs extStat = new StatFs(extDir.getPath());
                    long extBlockSize, extTotalBlocks, extAvailBlocks;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                        extBlockSize = extStat.getBlockSizeLong();
                        extTotalBlocks = extStat.getBlockCountLong();
                        extAvailBlocks = extStat.getAvailableBlocksLong();
                    } else {
                        extBlockSize = extStat.getBlockSize();
                        extTotalBlocks = extStat.getBlockCount();
                        extAvailBlocks = extStat.getAvailableBlocks();
                    }
                    addInfoRow(layoutStorage, "外部存储总量",
                            Formatter.formatFileSize(this, extBlockSize * extTotalBlocks));
                    addInfoRow(layoutStorage, "外部存储可用",
                            Formatter.formatFileSize(this, extBlockSize * extAvailBlocks));
                } catch (Exception ignored) {}
            }
        }
    }

    // ===================================================================
    // 5. 电池信息
    // ===================================================================

    @SuppressLint("PrivateApi")
    private void collectBatteryInfo() {
        BatteryManager batteryManager = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);

        if (batteryManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // 电量
            int level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            addInfoRow(layoutBattery, "当前电量", level + "%");

            // 充电状态
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = registerReceiver(null, filter);
            if (batteryStatus != null) {
                int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                addInfoRow(layoutBattery, "电池状态", getBatteryStatusText(status));

                int health = batteryStatus.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                addInfoRow(layoutBattery, "电池健康", getBatteryHealthText(health));

                int plugged = batteryStatus.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
                addInfoRow(layoutBattery, "充电方式", getPluggedText(plugged));

                String technology = batteryStatus.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                addInfoRow(layoutBattery, "电池技术", technology);

                int temperature = batteryStatus.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                if (temperature > 0) {
                    addInfoRow(layoutBattery, "电池温度",
                            String.format(Locale.US, "%.1f °C", temperature / 10f));
                }

                int voltage = batteryStatus.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
                if (voltage > 0) {
                    addInfoRow(layoutBattery, "电池电压",
                            String.format(Locale.US, "%.3f V", voltage / 1000f));
                }
            }
        } else {
            addInfoRow(layoutBattery, "电池信息", "无法获取（API < 21）");
        }
    }

    // ===================================================================
    // 6. 传感器信息
    // ===================================================================

    private void collectSensorInfo() {
        SensorManager sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) {
            addInfoRow(layoutSensors, "传感器", "不可用");
            return;
        }

        List<Sensor> sensors = sensorManager.getSensorList(Sensor.TYPE_ALL);
        if (sensors == null || sensors.isEmpty()) {
            addInfoRow(layoutSensors, "传感器", "此设备无传感器");
            return;
        }

        for (Sensor sensor : sensors) {
            String info = String.format(Locale.US,
                    "%s (Vendor: %s | v%d | %.2f mA)",
                    sensor.getName(),
                    sensor.getVendor(),
                    sensor.getVersion(),
                    sensor.getPower());
            addInfoRow(layoutSensors, getSensorTypeName(sensor.getType()), info);
        }
    }

    // ===================================================================
    // 7. 已安装应用信息
    // ===================================================================

    private void collectAppInfo() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = null;

        try {
            apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        } catch (SecurityException e) {
            // QUERY_ALL_PACKAGES 权限被拒绝（常见于国产 ROM）
            tvAppCount.setText("无法获取应用列表（权限不足）");
            addInfoRow(layoutApps, "⚠️ 权限被拒绝",
                    "请在系统设置 → 应用权限中开启「查询所有应用」权限");
            return;
        }

        if (apps == null || apps.isEmpty()) {
            tvAppCount.setText("未找到应用");
            return;
        }

        int systemCount = 0;
        int userCount = 0;

        // 先展示用户应用
        for (ApplicationInfo appInfo : apps) {
            if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                systemCount++;
            } else {
                userCount++;
            }
        }

        tvAppCount.setText("共 " + (userCount + systemCount) + " 个应用（用户 " + userCount + " / 系统 " + systemCount + "）");

        // 展示用户安装的应用
        if (userCount > 0) {
            addInfoRow(layoutApps, "--- 用户应用 ---", "");
        }

        for (ApplicationInfo appInfo : apps) {
            if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;

            String appName = appInfo.loadLabel(pm).toString();
            String packageName = appInfo.packageName;
            String version = "N/A";
            String installDate = "N/A";
            int targetSdk = 0;

            try {
                PackageInfo pInfo = pm.getPackageInfo(packageName, 0);
                version = pInfo.versionName != null ? pInfo.versionName : "N/A";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    targetSdk = pInfo.applicationInfo.targetSdkVersion;
                }
                // 首次安装时间
                long firstInstall = pInfo.firstInstallTime;
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                installDate = sdf.format(new Date(firstInstall));
            } catch (PackageManager.NameNotFoundException ignored) {}

            String detail;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                detail = String.format("v%s | SDK:%d | %s", version, targetSdk, installDate);
            } else {
                detail = String.format("v%s | %s", version, installDate);
            }

            addInfoRow(layoutApps, appName + "\n(" + packageName + ")", detail);
        }

        // 展示系统应用（精简版，只展示前 30 个）
        if (systemCount > 0) {
            addInfoRow(layoutApps, "--- 系统应用（前30个） ---", "");
        }

        int sysShown = 0;
        for (ApplicationInfo appInfo : apps) {
            if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0) continue;
            if (sysShown >= 30) {
                addInfoRow(layoutApps, "… 还有 " + (systemCount - 30) + " 个系统应用", "");
                break;
            }

            String appName = appInfo.loadLabel(pm).toString();
            String packageName = appInfo.packageName;
            String version = "N/A";

            try {
                PackageInfo pInfo = pm.getPackageInfo(packageName, 0);
                version = pInfo.versionName != null ? pInfo.versionName : "N/A";
            } catch (PackageManager.NameNotFoundException ignored) {}

            addInfoRow(layoutApps, appName, packageName + " v" + version);
            sysShown++;
        }
    }

    // ===================================================================
    // 辅助方法
    // ===================================================================

    private String getTotalRam() {
        try {
            BufferedReader reader = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("MemTotal:")) {
                    String[] parts = line.split("\\s+");
                    long kb = Long.parseLong(parts[1]);
                    reader.close();
                    return Formatter.formatFileSize(this, kb * 1024);
                }
            }
            reader.close();
        } catch (Exception ignored) {}
        return "N/A";
    }

    private String getAvailableRam() {
        try {
            BufferedReader reader = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("MemAvailable:")) {
                    String[] parts = line.split("\\s+");
                    long kb = Long.parseLong(parts[1]);
                    reader.close();
                    return Formatter.formatFileSize(this, kb * 1024);
                }
            }
            reader.close();
        } catch (Exception ignored) {}
        return "N/A";
    }

    private String readCpuMaxFreq() {
        try {
            BufferedReader reader = new BufferedReader(
                    new FileReader("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq"));
            String line = reader.readLine();
            reader.close();
            if (line != null) {
                long khz = Long.parseLong(line.trim());
                return String.format(Locale.US, "%.2f GHz", khz / 1000000f);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String readKernelVersion() {
        try {
            Process process = Runtime.getRuntime().exec("uname -r");
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            reader.close();
            return line;
        } catch (Exception ignored) {}
        return null;
    }

    private String getLocalIpAddress() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr.getAddress().length == 4) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    @SuppressLint("HardwareIds")
    private String getWifiMacAddress() {
        try {
            WifiManager wifiManager = (WifiManager) getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wifiManager != null) {
                WifiInfo wifiInfo = wifiManager.getConnectionInfo();
                if (wifiInfo != null) {
                    String mac = wifiInfo.getMacAddress();
                    if (mac != null && !"02:00:00:00:00:00".equals(mac)) {
                        return mac;
                    }
                }
            }
        } catch (Exception ignored) {}
        return "不可用（隐私限制）";
    }

    private String getBatteryStatusText(int status) {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "充电中";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "放电中";
            case BatteryManager.BATTERY_STATUS_FULL: return "已充满";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "未充电";
            default: return "未知 (" + status + ")";
        }
    }

    private String getBatteryHealthText(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "良好";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "过热";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "损坏";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "电压过高";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "未知故障";
            case BatteryManager.BATTERY_HEALTH_COLD: return "过冷";
            default: return "未知 (" + health + ")";
        }
    }

    private String getPluggedText(int plugged) {
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC: return "交流电源";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "无线充电";
            default: return "未充电";
        }
    }

    private String getSensorTypeName(int type) {
        switch (type) {
            case Sensor.TYPE_ACCELEROMETER: return "加速度计";
            case Sensor.TYPE_MAGNETIC_FIELD: return "磁力计";
            case Sensor.TYPE_GYROSCOPE: return "陀螺仪";
            case Sensor.TYPE_LIGHT: return "光线传感器";
            case Sensor.TYPE_PRESSURE: return "气压计";
            case Sensor.TYPE_PROXIMITY: return "距离传感器";
            case Sensor.TYPE_GRAVITY: return "重力传感器";
            case Sensor.TYPE_LINEAR_ACCELERATION: return "线性加速度";
            case Sensor.TYPE_ROTATION_VECTOR: return "旋转向量";
            case Sensor.TYPE_AMBIENT_TEMPERATURE: return "环境温度";
            case Sensor.TYPE_RELATIVE_HUMIDITY: return "相对湿度";
            case Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED: return "未校准磁力计";
            case Sensor.TYPE_GYROSCOPE_UNCALIBRATED: return "未校准陀螺仪";
            case Sensor.TYPE_GAME_ROTATION_VECTOR: return "游戏旋转向量";
            case Sensor.TYPE_STEP_COUNTER: return "计步器";
            case Sensor.TYPE_STEP_DETECTOR: return "步测器";
            case Sensor.TYPE_SIGNIFICANT_MOTION: return "大幅运动";
            case Sensor.TYPE_HEART_RATE: return "心率";
            case Sensor.TYPE_POSE_6DOF: return "6DoF 姿态";
            case Sensor.TYPE_STATIONARY_DETECT: return "静止检测";
            case Sensor.TYPE_MOTION_DETECT: return "运动检测";
            case Sensor.TYPE_HEART_BEAT: return "心跳";
            default: return "传感器 (type=" + type + ")";
        }
    }

    private String formatDuration(long millis) {
        long seconds = millis / 1000;
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        if (days > 0) {
            return days + " 天 " + hours + " 小时 " + minutes + " 分钟";
        } else if (hours > 0) {
            return hours + " 小时 " + minutes + " 分钟";
        } else {
            return minutes + " 分钟";
        }
    }

    private static String join(String[] arr, String delimiter) {
        if (arr == null || arr.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) sb.append(delimiter);
            sb.append(arr[i]);
        }
        return sb.toString();
    }
}
