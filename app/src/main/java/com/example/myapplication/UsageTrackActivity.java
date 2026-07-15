package com.example.myapplication;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class UsageTrackActivity extends AppCompatActivity {

    private RecyclerView rvTimeline;
    private View layoutEmpty;
    private TextView tvCount;
    private TextView tvStatus;
    private View dotStatus;
    private Button btnToggle;
    private Button btnClear;

    private final List<UsageRecord> records = new ArrayList<>();
    private TimelineAdapter adapter;
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private boolean isServiceRunning = false;

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usage_track);

        rvTimeline  = findViewById(R.id.rv_timeline);
        layoutEmpty = findViewById(R.id.layout_empty);
        tvCount     = findViewById(R.id.tv_count);
        tvStatus    = findViewById(R.id.tv_status);
        dotStatus   = findViewById(R.id.dot_status);
        btnToggle   = findViewById(R.id.btn_toggle);
        btnClear    = findViewById(R.id.btn_clear);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());

        rvTimeline.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TimelineAdapter();
        rvTimeline.setAdapter(adapter);

        // 检查 UsageStats 权限
        if (!hasUsageStatsPermission()) {
            showPermissionDialog();
        }

        isServiceRunning = UsageTrackService.isRunning;
        updateServiceUI();

        btnToggle.setOnClickListener(v -> {
            if (isServiceRunning) {
                stopTrackService();
            } else {
                if (!hasUsageStatsPermission()) {
                    showPermissionDialog();
                    return;
                }
                startTrackService();
            }
        });

        btnClear.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("清空记录")
                    .setMessage("确定清空全部使用记录？")
                    .setPositiveButton("确定", (d, w) -> {
                        UsageStorage.clearAll(this);
                        refreshData();
                    })
                    .setNegativeButton("取消", null)
                    .show();
        });

        refreshData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isServiceRunning = UsageTrackService.isRunning;
        updateServiceUI();
        startAutoRefresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        refreshHandler.removeCallbacks(refreshRunnable);
    }

    private void startAutoRefresh() {
        refreshHandler.postDelayed(refreshRunnable, 3000);
    }

    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            refreshData();
            isServiceRunning = UsageTrackService.isRunning;
            updateServiceUI();
            refreshHandler.postDelayed(this, 3000);
        }
    };

    private void refreshData() {
        List<UsageRecord> all = UsageStorage.loadAll(this);
        // 倒序展示最新在前
        Collections.reverse(all);
        records.clear();
        records.addAll(all);
        adapter.notifyDataSetChanged();

        if (records.isEmpty()) {
            rvTimeline.setVisibility(View.GONE);
            layoutEmpty.setVisibility(View.VISIBLE);
        } else {
            rvTimeline.setVisibility(View.VISIBLE);
            layoutEmpty.setVisibility(View.GONE);
        }
        tvCount.setText("共 " + records.size() + " 条");
    }

    private void updateServiceUI() {
        if (isServiceRunning) {
            tvStatus.setText("追踪服务运行中");
            ((android.graphics.drawable.GradientDrawable) dotStatus.getBackground()).setColor(0xFF4CAF50);
            btnToggle.setText("停止追踪");
            btnToggle.setBackgroundResource(R.drawable.btn_small_danger);
        } else {
            tvStatus.setText("追踪服务已停止");
            ((android.graphics.drawable.GradientDrawable) dotStatus.getBackground()).setColor(0xFF666666);
            btnToggle.setText("开始追踪");
            btnToggle.setBackgroundResource(R.drawable.btn_small);
        }
    }

    private void startTrackService() {
        Intent intent = new Intent(this, UsageTrackService.class);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        isServiceRunning = true;
        updateServiceUI();
        Toast.makeText(this, "追踪已启动", Toast.LENGTH_SHORT).show();
    }

    private void stopTrackService() {
        stopService(new Intent(this, UsageTrackService.class));
        isServiceRunning = false;
        updateServiceUI();
        Toast.makeText(this, "追踪已停止", Toast.LENGTH_SHORT).show();
    }

    private boolean hasUsageStatsPermission() {
        android.app.AppOpsManager appOps = (android.app.AppOpsManager)
                getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode = appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), getPackageName());
        return mode == android.app.AppOpsManager.MODE_ALLOWED;
    }

    private void showPermissionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("需要使用情况访问权限")
                .setMessage("请在设置中开启「使用情况访问权限」，才能追踪应用使用记录。")
                .setPositiveButton("去设置", (d, w) -> {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---- Adapter ----

    private class TimelineAdapter extends RecyclerView.Adapter<TimelineAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_timeline, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            UsageRecord r = records.get(pos);

            // 类型标签
            h.tvType.setText(r.getTypeLabel());
            int badgeRes;
            switch (r.type) {
                case "screen_on":  badgeRes = R.drawable.badge_screen_on; break;
                case "screen_off": badgeRes = R.drawable.badge_screen_off; break;
                case "app_open":   badgeRes = R.drawable.badge_app_open; break;
                case "app_close":  badgeRes = R.drawable.badge_app_close; break;
                default:           badgeRes = R.drawable.badge_screen; break;
            }
            h.tvType.setBackgroundResource(badgeRes);

            // 详情
            if (r.appName != null && !r.appName.isEmpty()) {
                h.tvDetail.setText(r.appName);
                h.tvDetail.setVisibility(View.VISIBLE);
            } else {
                h.tvDetail.setVisibility(View.GONE);
            }

            // 停留时长
            if (r.duration > 0) {
                h.tvDuration.setText(formatDuration(r.duration));
                h.tvDuration.setVisibility(View.VISIBLE);
            } else {
                h.tvDuration.setVisibility(View.GONE);
            }

            // 时间
            h.tvTime.setText(timeFmt.format(new Date(r.timestamp)));
        }

        @Override
        public int getItemCount() {
            return records.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvType, tvDetail, tvDuration, tvTime;
            VH(View v) {
                super(v);
                tvType     = v.findViewById(R.id.tv_type);
                tvDetail   = v.findViewById(R.id.tv_detail);
                tvDuration = v.findViewById(R.id.tv_duration);
                tvTime     = v.findViewById(R.id.tv_time);
            }
        }
    }

    private String formatDuration(long sec) {
        if (sec < 60) return sec + "秒";
        long min = sec / 60;
        long s = sec % 60;
        if (min < 60) return min + "分" + s + "秒";
        long h = min / 60;
        min = min % 60;
        return h + "时" + min + "分";
    }
}
