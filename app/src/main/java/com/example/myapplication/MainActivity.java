package com.example.myapplication;

import android.annotation.SuppressLint;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
//第三版测试发送
//第二版发送
public class MainActivity extends AppCompatActivity
        implements BluetoothStateReceiver.BluetoothStateListener {

    // ---- UI 组件 ----
    private TextView tvStatus;
    private TextView tvStatusDesc;
    private TextView tvStatusBadge;
    private ImageView ivBluetoothIcon;
    private View statusCard;
    private View iconBgRing;
    private RecyclerView rvCards;
    private CardAdapter cardAdapter;
    //这个第二版测试的东西
    private ItemTouchHelper itemTouchHelper;

    // ---- 蓝牙 ----
    private BluetoothStateReceiver bluetoothReceiver;
    private int currentCardRes = -1;
    private final ActivityResultLauncher<Intent> overlayPermLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (Settings.canDrawOverlays(this)) {
                            startFloatingService();
                        } else {
                            Toast.makeText(this, "未授予悬浮窗权限，无法启动", Toast.LENGTH_SHORT).show();
                        }
                    });

    // =======================================================================
    // 卡片默认数据（id → CardItem）
    // =======================================================================

    private static final LinkedHashMap<String, CardItem> DEFAULT_CARD_MAP = new LinkedHashMap<>();

    static {
        DEFAULT_CARD_MAP.put("h_comm",  new CardItem(CardItem.Type.HEADER,   "h_comm",  "📡", "通信监控", null, R.drawable.divider_glass, null));
        DEFAULT_CARD_MAP.put("c_float", new CardItem(CardItem.Type.CARD,     "c_float", "📡", "悬浮框监听", "实时蓝牙状态", R.drawable.card_glass_blue, "overlay"));
        DEFAULT_CARD_MAP.put("c_net",   new CardItem(CardItem.Type.CARD,     "c_net",   "🌐", "网络状态", "WiFi & 数据监控", R.drawable.card_glass_blue, "NetworkActivity"));
        DEFAULT_CARD_MAP.put("h_ai",    new CardItem(CardItem.Type.HEADER,   "h_ai",    "💬", "智能助手", null, R.drawable.divider_glass, null));
        DEFAULT_CARD_MAP.put("c_chat",  new CardItem(CardItem.Type.CARD,     "c_chat",  "💬", "AI 对话", "智能聊天助手", R.drawable.card_glass_teal, "ChatActivity"));
        DEFAULT_CARD_MAP.put("c_file",  new CardItem(CardItem.Type.CARD,     "c_file",  "📂", "文件整理", "一键整理文件", R.drawable.card_glass_teal, "FileAnalyzeActivity"));
        DEFAULT_CARD_MAP.put("h_dev",   new CardItem(CardItem.Type.HEADER,   "h_dev",   "📱", "设备工具", null, R.drawable.divider_glass, null));
        DEFAULT_CARD_MAP.put("c_contacts", new CardItem(CardItem.Type.CARD, "c_contacts", "👥", "通讯录", "联系人搜索", R.drawable.card_glass_green, "ContactsActivity"));
        DEFAULT_CARD_MAP.put("c_device",  new CardItem(CardItem.Type.CARD, "c_device",  "📱", "设备信息", "硬件详情查看", R.drawable.card_glass_green, "DeviceInfoActivity"));
        DEFAULT_CARD_MAP.put("c_scan",    new CardItem(CardItem.Type.CARD, "c_scan",    "🔍", "二维码扫描", "扫描与生成", R.drawable.card_glass_green, "ScanActivity"));
        DEFAULT_CARD_MAP.put("c_photos",  new CardItem(CardItem.Type.CARD, "c_photos",  "📸", "今日相册", "今日拍摄回顾", R.drawable.card_glass_rose, "TodayPhotosActivity"));
        DEFAULT_CARD_MAP.put("h_more",  new CardItem(CardItem.Type.HEADER,   "h_more",  "⚙", "更多功能", null, R.drawable.divider_glass, null));
        DEFAULT_CARD_MAP.put("c_usage", new CardItem(CardItem.Type.CARD,     "c_usage", "📊", "使用追踪", "App 时间分析", R.drawable.card_glass_purple, "UsageTrackActivity"));
        DEFAULT_CARD_MAP.put("c_quick", new CardItem(CardItem.Type.CARD,     "c_quick", "⚡", "快捷拍照", "音量键触发", R.drawable.card_glass_purple, "accessibility"));
        DEFAULT_CARD_MAP.put("c_pet",   new CardItem(CardItem.Type.CARD,     "c_pet",   "🐾", "虚拟宠物", "桌面电子宠物", R.drawable.card_glass_teal, "PetActivity"));
        DEFAULT_CARD_MAP.put("c_web",   new CardItem(CardItem.Type.CARD,     "c_web",   "🔗", "在线工具", "浏览器打开", R.drawable.card_glass_rose, "browser"));
        DEFAULT_CARD_MAP.put("h_magic", new CardItem(CardItem.Type.HEADER,   "h_magic", "🔮", "魔法世界", null, R.drawable.divider_glass, null));
        DEFAULT_CARD_MAP.put("c_magic_ball", new CardItem(CardItem.Type.CARD_FULL, "c_magic_ball", "🔮", "魔法水晶球", "摇一摇获取预言", R.drawable.card_glass_magic, "MagicActivity"));
        DEFAULT_CARD_MAP.put("c_sound", new CardItem(CardItem.Type.CARD,     "c_sound", "🎵", "声波咒语", "声音频率可视化", R.drawable.card_glass_purple, "SoundSpellActivity"));
        DEFAULT_CARD_MAP.put("c_radar", new CardItem(CardItem.Type.CARD,     "c_radar", "🧭", "磁场雷达", "实时磁场探测", R.drawable.card_glass_purple, "MagneticRadarActivity"));
        DEFAULT_CARD_MAP.put("c_dim",   new CardItem(CardItem.Type.CARD,     "c_dim",   "🌀", "维度罗盘", "3D 陀螺仪", R.drawable.card_glass_purple, "DimensionCompassActivity"));
        DEFAULT_CARD_MAP.put("c_aura",  new CardItem(CardItem.Type.CARD,     "c_aura",  "🎨", "灵魂色卡", "你的专属色彩", R.drawable.card_glass_rose, "AuraActivity"));
        DEFAULT_CARD_MAP.put("c_eye",   new CardItem(CardItem.Type.CARD,     "c_eye",   "👁", "网络天眼", "连接拓扑可视化", R.drawable.card_glass_blue, "NetworkEyeActivity"));
        DEFAULT_CARD_MAP.put("c_icon",  new CardItem(CardItem.Type.CARD,     "c_icon",  "✨", "图标魔法师", "自定义App图标", R.drawable.card_glass_magic, "CustomIconActivity"));
        DEFAULT_CARD_MAP.put("c_space", new CardItem(CardItem.Type.CARD,     "c_space", "🌌", "宇宙今日", "星空与天文", R.drawable.card_glass_purple, "SpaceTodayActivity"));
        DEFAULT_CARD_MAP.put("c_time",  new CardItem(CardItem.Type.CARD,     "c_time",  "⏳", "时间胶囊", "封存此刻记忆", R.drawable.card_glass_amber, "TimeCapsuleActivity"));
        DEFAULT_CARD_MAP.put("c_draw",  new CardItem(CardItem.Type.CARD,     "c_draw",  "🖌️", "画图", "自由绘画创作", R.drawable.card_glass_teal, "DrawingActivity"));
        DEFAULT_CARD_MAP.put("c_checkup", new CardItem(CardItem.Type.CARD_FULL, "c_checkup", "🩺", "手机体检中心", "全面检测手机健康", R.drawable.card_glass_checkup, "PhoneCheckupActivity"));
    }

    // =======================================================================
    // onCreate
    // =======================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // ---- 静态 UI ----
        tvStatus        = findViewById(R.id.tv_status);
        tvStatusDesc    = findViewById(R.id.tv_status_desc);
        tvStatusBadge   = findViewById(R.id.tv_status_badge);
        ivBluetoothIcon = findViewById(R.id.iv_bluetooth_icon);
        statusCard      = findViewById(R.id.status_card);
        iconBgRing      = findViewById(R.id.icon_bg_ring);

        // ---- RecyclerView 初始化 ----
        rvCards = findViewById(R.id.rv_cards);
        GridLayoutManager layoutManager = new GridLayoutManager(this, 2);
        List<CardItem> cardItems = loadCardItems();
        cardAdapter = new CardAdapter(this, cardItems);
        layoutManager.setSpanSizeLookup(cardAdapter.getSpanSizeLookup());
        rvCards.setLayoutManager(layoutManager);
        rvCards.setAdapter(cardAdapter);

        // ---- ItemTouchHelper 拖拽 ----
        CardDragCallback dragCallback = new CardDragCallback(cardAdapter);
        itemTouchHelper = new ItemTouchHelper(dragCallback);
        itemTouchHelper.attachToRecyclerView(rvCards);

        // ---- 拖拽提示动画 ----
        TextView dragHint = findViewById(R.id.tv_drag_hint);
        dragHint.animate()
                .alpha(0.8f)
                .setStartDelay(2000)
                .setDuration(800)
                .withEndAction(() -> dragHint.animate()
                        .alpha(0f)
                        .setStartDelay(4000)
                        .setDuration(1200)
                        .start())
                .start();

        // ---- 入场动画 ----
        View headerLayout = findViewById(R.id.header_layout);
        View infoCard     = findViewById(R.id.info_card);
        animateEnter(headerLayout, 0);
        animateEnter(statusCard,   120);
        animateEnter(infoCard,     260);
        animateEnter(rvCards,      380);

        // ---- 蓝牙 ----
        bluetoothReceiver = new BluetoothStateReceiver(this);
    }

    // =======================================================================
    // 卡片顺序：加载 / 保存
    // =======================================================================

    private static final String PREFS_NAME  = "smart_toolbox_prefs";
    private static final String KEY_ORDER   = "card_order";

    /** 加载卡片列表（优先从 SharedPreferences 读取自定义顺序） */
    private List<CardItem> loadCardItems() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String savedOrder = prefs.getString(KEY_ORDER, null);

        if (savedOrder != null) {
            // 按保存的顺序重建列表
            List<String> savedIds = Arrays.asList(savedOrder.split(","));
            List<CardItem> items = new ArrayList<>();
            for (String id : savedIds) {
                CardItem item = DEFAULT_CARD_MAP.get(id);
                if (item != null) items.add(item);
            }
            // 添加新增的卡片（不在保存顺序中的）
            for (Map.Entry<String, CardItem> entry : DEFAULT_CARD_MAP.entrySet()) {
                if (!savedIds.contains(entry.getKey())) {
                    items.add(entry.getValue());
                }
            }
            return items;
        }

        // 默认顺序
        return new ArrayList<>(DEFAULT_CARD_MAP.values());
    }

    /** 保存当前卡片顺序到 SharedPreferences */
    private void saveCardOrder() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        StringBuilder sb = new StringBuilder();
        for (String id : cardAdapter.getOrderIds()) {
            if (sb.length() > 0) sb.append(",");
            sb.append(id);
        }
        prefs.edit().putString(KEY_ORDER, sb.toString()).apply();
    }

    // =======================================================================
    // 生命周期
    // =======================================================================

    @Override
    protected void onStart() {
        super.onStart();
        registerReceiver(bluetoothReceiver,
                new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCurrentState();
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(bluetoothReceiver);
        // 保存卡片顺序
        saveCardOrder();
    }

    // =======================================================================
    // 入场动画
    // =======================================================================

    private void animateEnter(View view, long delay) {
        view.setAlpha(0f);
        view.setTranslationY(80f);
        view.setScaleX(0.85f);
        view.setScaleY(0.85f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(delay)
                .setDuration(600)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .start();
    }

    // =======================================================================
    // 蓝牙状态刷新
    // =======================================================================

    @SuppressLint("MissingPermission")
    private void refreshCurrentState() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            updateUI(BluetoothAdapter.ERROR, "此设备不支持蓝牙");
            return;
        }
        int state = adapter.getState();
        onBluetoothStateChanged(state, BluetoothStateReceiver.getStateText(state));
    }

    @Override
    public void onBluetoothStateChanged(int state, String stateText) {
        updateUI(state, stateText);
    }

    private void updateUI(int state, String stateText) {
        int cardDrawable;
        String desc;
        String badge;

        switch (state) {
            case BluetoothAdapter.STATE_ON:
                cardDrawable = R.drawable.card_bt_on_glass;
                desc  = "蓝牙已开启，可被其他设备发现";
                badge = "已开启";
                break;
            case BluetoothAdapter.STATE_OFF:
                cardDrawable = R.drawable.card_bt_off_glass;
                desc  = "蓝牙已关闭，无法与设备通信";
                badge = "已关闭";
                break;
            case BluetoothAdapter.STATE_TURNING_ON:
                cardDrawable = R.drawable.card_bt_turning_on_glass;
                desc  = "正在启动蓝牙，请稍候…";
                badge = "正在开启";
                break;
            case BluetoothAdapter.STATE_TURNING_OFF:
                cardDrawable = R.drawable.card_bt_turning_off_glass;
                desc  = "正在关闭蓝牙，请稍候…";
                badge = "正在关闭";
                break;
            default:
                cardDrawable = R.drawable.card_bt_off_glass;
                desc  = "无法读取蓝牙状态";
                badge = "未知";
                break;
        }

        animateCardChange(cardDrawable);
        animateTextChange(tvStatus, stateText);
        animateTextChange(tvStatusDesc, desc);
        animateTextChange(tvStatusBadge, badge);

        ivBluetoothIcon.clearAnimation();
        if (state == BluetoothAdapter.STATE_TURNING_ON) {
            startPulseAnim();
        } else if (state == BluetoothAdapter.STATE_TURNING_OFF) {
            startBlinkSpinAnim();
        } else if (state == BluetoothAdapter.STATE_ON) {
            ObjectAnimator pulse = ObjectAnimator.ofFloat(ivBluetoothIcon, "scaleX", 1f, 1.3f, 1f);
            ObjectAnimator pulseY = ObjectAnimator.ofFloat(ivBluetoothIcon, "scaleY", 1f, 1.3f, 1f);
            pulse.setDuration(400);
            pulseY.setDuration(400);
            pulse.setInterpolator(new OvershootInterpolator(2f));
            pulseY.setInterpolator(new OvershootInterpolator(2f));
            AnimatorSet set = new AnimatorSet();
            set.playTogether(pulse, pulseY);
            set.start();
        }
    }

    // =======================================================================
    // 动画方法
    // =======================================================================

    private void animateCardChange(int newDrawableRes) {
        if (currentCardRes == newDrawableRes) return;
        currentCardRes = newDrawableRes;

        ObjectAnimator scaleXOut = ObjectAnimator.ofFloat(statusCard, "scaleX", 1f, 0.88f);
        ObjectAnimator scaleYOut = ObjectAnimator.ofFloat(statusCard, "scaleY", 1f, 0.88f);
        ObjectAnimator alphaOut  = ObjectAnimator.ofFloat(statusCard, "alpha",  1f, 0.5f);
        ObjectAnimator rotateOut = ObjectAnimator.ofFloat(statusCard, "rotationY", 0f, 12f);
        scaleXOut.setDuration(180); scaleYOut.setDuration(180);
        alphaOut.setDuration(180);  rotateOut.setDuration(180);

        AnimatorSet outSet = new AnimatorSet();
        outSet.playTogether(scaleXOut, scaleYOut, alphaOut, rotateOut);
        outSet.start();

        statusCard.postDelayed(() -> {
            statusCard.setBackgroundResource(newDrawableRes);
            ObjectAnimator scaleXIn = ObjectAnimator.ofFloat(statusCard, "scaleX", 0.88f, 1f);
            ObjectAnimator scaleYIn = ObjectAnimator.ofFloat(statusCard, "scaleY", 0.88f, 1f);
            ObjectAnimator alphaIn  = ObjectAnimator.ofFloat(statusCard, "alpha",  0.5f, 1f);
            ObjectAnimator rotateIn = ObjectAnimator.ofFloat(statusCard, "rotationY", -12f, 0f);
            scaleXIn.setDuration(400); scaleYIn.setDuration(400);
            alphaIn.setDuration(400);  rotateIn.setDuration(400);
            scaleXIn.setInterpolator(new OvershootInterpolator(2f));
            scaleYIn.setInterpolator(new OvershootInterpolator(2f));
            rotateIn.setInterpolator(new DecelerateInterpolator(1.5f));
            AnimatorSet inSet = new AnimatorSet();
            inSet.playTogether(scaleXIn, scaleYIn, alphaIn, rotateIn);
            inSet.start();
        }, 200);
    }

    private void animateTextChange(TextView tv, String newText) {
        tv.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            tv.setText(newText);
            tv.animate().alpha(1f).setDuration(200).start();
        }).start();
    }

    private void startPulseAnim() {
        ivBluetoothIcon.clearAnimation();
        Animation pulse = AnimationUtils.loadAnimation(this, R.anim.pulse);
        ivBluetoothIcon.startAnimation(pulse);
    }

    private void startBlinkSpinAnim() {
        ivBluetoothIcon.clearAnimation();
        Animation spin = AnimationUtils.loadAnimation(this, R.anim.blink_spin);
        ivBluetoothIcon.startAnimation(spin);
    }

    // =======================================================================
    // 悬浮窗启动
    // =======================================================================

    private void startFloatingService() {
        Intent serviceIntent = new Intent(this, FloatingBluetoothService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
        Toast.makeText(this, "悬浮框已启动，退出 App 后仍可监听", Toast.LENGTH_SHORT).show();
    }
}
