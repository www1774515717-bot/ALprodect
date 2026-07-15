package com.example.myapplication;

import android.animation.ObjectAnimator;
import android.animation.AnimatorSet;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ScanActivity extends AppCompatActivity {

    private Button btnScan;
    private Button btnCopy;
    private Button btnClear;
    private LinearLayout lastResultCard;
    private LinearLayout statCard;
    private LinearLayout layoutStatSummary;
    private LinearLayout layoutStatTypes;
    private LinearLayout layoutHistory;
    private TextView tvResultContent;
    private TextView tvResultType;
    private TextView tvResultTime;
    private TextView tvEmptyHistory;

    private ScanStorage storage;

    /** ZXing 扫描启动器 */
    private final ActivityResultLauncher<ScanOptions> barcodeLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() == null) {
                    // 用户取消扫描
                    return;
                }
                // 扫描成功
                String content = result.getContents();
                String format = result.getFormatName();

                // 创建记录并保存
                ScanRecord record = new ScanRecord(content, format, System.currentTimeMillis());
                storage.save(record);

                // 显示最新结果
                showLastResult(record);

                // 刷新统计和历史
                refreshStatistics();
                refreshHistory();

                // 短暂振动反馈
                animateNewResult();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        storage = new ScanStorage(this);

        btnScan = findViewById(R.id.btn_scan);
        btnCopy = findViewById(R.id.btn_copy);
        btnClear = findViewById(R.id.btn_clear);
        lastResultCard = findViewById(R.id.last_result_card);
        statCard = findViewById(R.id.stat_card);
        layoutStatSummary = findViewById(R.id.layout_stat_summary);
        layoutStatTypes = findViewById(R.id.layout_stat_types);
        layoutHistory = findViewById(R.id.layout_history);
        tvResultContent = findViewById(R.id.tv_result_content);
        tvResultType = findViewById(R.id.tv_result_type);
        tvResultTime = findViewById(R.id.tv_result_time);
        tvEmptyHistory = findViewById(R.id.tv_empty_history);

        btnScan.setOnClickListener(v -> {
            animateButtonPress(v);
            v.postDelayed(this::startScan, 150);
        });

        btnCopy.setOnClickListener(v -> {
            String text = tvResultContent.getText().toString();
            if (!text.isEmpty()) {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("scan_result", text));
                Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
            }
        });

        btnClear.setOnClickListener(v -> {
            storage.clearAll();
            refreshHistory();
            refreshStatistics();
            lastResultCard.setVisibility(View.GONE);
            Toast.makeText(this, "已清空扫描记录", Toast.LENGTH_SHORT).show();
        });

        // 入场动画
        View headerLayout = findViewById(R.id.header_layout);
        animateEnter(headerLayout, 0);
        animateEnter(btnScan, 100);

        // 加载已有数据
        refreshStatistics();
        refreshHistory();
    }

    // ===================================================================
    // 启动扫描
    // ===================================================================

    private void startScan() {
        ScanOptions options = new ScanOptions();
        options.setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES);
        options.setPrompt("将二维码/条形码放入框内");
        options.setCameraId(0);          // 后置摄像头
        options.setBeepEnabled(true);    // 扫描成功声音
        options.setOrientationLocked(true);
        barcodeLauncher.launch(options);
    }

    // ===================================================================
    // 显示最新扫描结果
    // ===================================================================

    private void showLastResult(ScanRecord record) {
        tvResultContent.setText(record.content);
        tvResultType.setText(record.typeLabel + " · " + record.format);

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        tvResultTime.setText(sdf.format(new Date(record.timestamp)));

        lastResultCard.setVisibility(View.VISIBLE);
    }

    private void animateNewResult() {
        lastResultCard.setScaleX(0.9f);
        lastResultCard.setScaleY(0.9f);
        lastResultCard.setAlpha(0f);
        lastResultCard.animate()
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(400)
                .setInterpolator(new OvershootInterpolator(2f))
                .start();
    }

    // ===================================================================
    // 统计信息刷新
    // ===================================================================

    private void refreshStatistics() {
        int totalCount = storage.getTotalCount();
        int todayCount = storage.getTodayCount();

        if (totalCount == 0) {
            statCard.setVisibility(View.GONE);
            return;
        }

        statCard.setVisibility(View.VISIBLE);
        layoutStatSummary.removeAllViews();
        layoutStatTypes.removeAllViews();

        // 概要
        addInfoRow(layoutStatSummary, "累计扫描", totalCount + " 次");
        addInfoRow(layoutStatSummary, "今日扫描", todayCount + " 次");

        // 类型统计
        Map<String, Integer> typeStats = storage.getTypeStatistics();
        if (!typeStats.isEmpty()) {
            TextView typeHeader = new TextView(this);
            typeHeader.setText("按类型分布：");
            typeHeader.setTextSize(12);
            typeHeader.setTextColor(0x88FFFFFF);
            typeHeader.setPadding(0, 10, 0, 6);
            layoutStatTypes.addView(typeHeader);

            for (Map.Entry<String, Integer> entry : typeStats.entrySet()) {
                TextView tv = new TextView(this);
                tv.setText(entry.getKey() + " · · · " + entry.getValue() + " 次");
                tv.setTextSize(12);
                tv.setTextColor(0xBBFFFFFF);
                tv.setPadding(0, 3, 0, 3);
                layoutStatTypes.addView(tv);
            }
        }
    }

    // ===================================================================
    // 历史记录刷新
    // ===================================================================

    private void refreshHistory() {
        List<ScanRecord> records = storage.loadAll();
        layoutHistory.removeAllViews();

        if (records.isEmpty()) {
            tvEmptyHistory.setVisibility(View.VISIBLE);
            return;
        }

        tvEmptyHistory.setVisibility(View.GONE);

        int maxShow = Math.min(records.size(), 50);
        for (int i = 0; i < maxShow; i++) {
            ScanRecord r = records.get(i);
            View itemView = createHistoryItem(r, i);
            layoutHistory.addView(itemView);
        }

        if (records.size() > 50) {
            TextView more = new TextView(this);
            more.setText("… 还有 " + (records.size() - 50) + " 条记录");
            more.setTextSize(11);
            more.setTextColor(0x55FFFFFF);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, 12, 0, 0);
            layoutHistory.addView(more);
        }
    }

    private View createHistoryItem(ScanRecord record, int index) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 12);
        item.setLayoutParams(params);
        item.setBackgroundColor(0x10FFFFFF);
        item.setPadding(12, 10, 12, 10);

        // 第一行：时间 + 类型标签
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        row1.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView tvTime = new TextView(this);
        tvTime.setText(DateFormat.format("MM-dd HH:mm", record.timestamp));
        tvTime.setTextSize(11);
        tvTime.setTextColor(0x88FFFFFF);
        LinearLayout.LayoutParams lpTime = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tvTime.setLayoutParams(lpTime);

        TextView tvType = new TextView(this);
        tvType.setText(record.typeLabel + " · " + record.format);
        tvType.setTextSize(10);
        tvType.setTextColor(0x99FFFFFF);
        tvType.setBackgroundColor(0x2066BB6A);
        tvType.setPadding(8, 2, 8, 2);

        row1.addView(tvTime);
        row1.addView(tvType);

        // 第二行：内容
        TextView tvContent = new TextView(this);
        tvContent.setText(record.content);
        tvContent.setTextSize(12);
        tvContent.setTextColor(0xCCFFFFFF);
        tvContent.setMaxLines(3);
        tvContent.setPadding(0, 6, 0, 0);
        tvContent.setLineSpacing(1.3f, 1.3f);

        item.addView(row1);
        item.addView(tvContent);

        // 入场动画
        item.setAlpha(0f);
        item.setTranslationY(20f);
        item.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * 40L)
                .setDuration(300)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        return item;
    }

    // ===================================================================
    // 工具方法
    // ===================================================================

    private void addInfoRow(LinearLayout container, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 3, 0, 3);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(12);
        tvLabel.setTextColor(0x99FFFFFF);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView tvValue = new TextView(this);
        tvValue.setText(value);
        tvValue.setTextSize(12);
        tvValue.setTextColor(0xFFFFFFFF);
        tvValue.setGravity(Gravity.END);
        tvValue.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        row.addView(tvLabel);
        row.addView(tvValue);
        container.addView(row);
    }

    private void animateButtonPress(View view) {
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(view, "scaleX", 1f, 0.95f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(view, "scaleY", 1f, 0.95f, 1f);
        scaleX.setDuration(180);
        scaleY.setDuration(180);
        scaleX.setInterpolator(new OvershootInterpolator(3f));
        scaleY.setInterpolator(new OvershootInterpolator(3f));
        AnimatorSet set = new AnimatorSet();
        set.playTogether(scaleX, scaleY);
        set.start();
    }

    private void animateEnter(View view, long delay) {
        view.setAlpha(0f);
        view.setTranslationY(40f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(500)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
    }
}
