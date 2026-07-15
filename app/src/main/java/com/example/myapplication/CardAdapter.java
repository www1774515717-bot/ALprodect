package com.example.myapplication;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.animation.ObjectAnimator;
import android.animation.AnimatorSet;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 功能卡片 RecyclerView 适配器
 *
 * 三种 ViewType：
 *   HEADER    — 分类标题行 (span=2, 不可拖拽)
 *   CARD      — 半宽功能卡片 (span=1)
 *   CARD_FULL — 全宽高亮卡片 (span=2)
 */
public class CardAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder>
        implements CardDragCallback.OnItemMoveListener {

    private static final int TYPE_HEADER    = 0;
    private static final int TYPE_CARD      = 1;
    private static final int TYPE_CARD_FULL = 2;

    private final AppCompatActivity activity;
    private final List<CardItem> items;

    /** 长按拖拽时的缩放系数 */
    private static final float DRAG_SCALE = 1.08f;
    private static final float DRAG_ALPHA = 0.9f;

    public CardAdapter(AppCompatActivity activity, List<CardItem> items) {
        this.activity = activity;
        this.items = items;
    }

    // =======================================================================
    // ViewType & Span
    // =======================================================================

    @Override
    public int getItemViewType(int position) {
        CardItem item = items.get(position);
        switch (item.getType()) {
            case HEADER:    return TYPE_HEADER;
            case CARD:      return TYPE_CARD;
            case CARD_FULL: return TYPE_CARD_FULL;
            default:        return TYPE_CARD;
        }
    }

    /** 给 GridLayoutManager 提供 spanSize */
    public GridLayoutManager.SpanSizeLookup getSpanSizeLookup() {
        return new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                int viewType = getItemViewType(position);
                return (viewType == TYPE_CARD) ? 1 : 2; // CARD 占1格, HEADER/CARD_FULL 占2格
            }
        };
    }

    // =======================================================================
    // ViewHolder 创建
    // =======================================================================

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            View v = inflater.inflate(R.layout.item_header, parent, false);
            return new HeaderViewHolder(v);
        } else if (viewType == TYPE_CARD_FULL) {
            View v = inflater.inflate(R.layout.item_card_full, parent, false);
            return new CardFullViewHolder(v);
        } else {
            View v = inflater.inflate(R.layout.item_card, parent, false);
            return new CardViewHolder(v);
        }
    }

    // =======================================================================
    // 数据绑定
    // =======================================================================

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        CardItem item = items.get(position);

        if (holder instanceof HeaderViewHolder) {
            HeaderViewHolder h = (HeaderViewHolder) holder;
            h.tvEmoji.setText(item.getEmoji());
            h.tvTitle.setText(item.getTitle());
            // 标题不可拖拽
        } else if (holder instanceof CardViewHolder) {
            CardViewHolder c = (CardViewHolder) holder;
            bindCard(c.cardRoot, c.tvEmoji, c.tvTitle, c.tvSubtitle, item);
        } else if (holder instanceof CardFullViewHolder) {
            CardFullViewHolder c = (CardFullViewHolder) holder;
            bindCard(c.cardRoot, c.tvEmoji, c.tvTitle, c.tvSubtitle, item);
        }
    }

    private void bindCard(FrameLayout root, TextView tvEmoji, TextView tvTitle,
                          TextView tvSubtitle, CardItem item) {
        root.setBackgroundResource(item.getBgDrawable());
        tvEmoji.setText(item.getEmoji());
        tvTitle.setText(item.getTitle());
        tvSubtitle.setText(item.getSubtitle());

        // 点击事件
        root.setOnClickListener(v -> {
            animateButtonPress(v);
            v.postDelayed(() -> handleCardClick(item), 140);
        });

        // 长按启动拖拽（视觉提示：轻微放大）
        root.setOnLongClickListener(v -> {
            // 让 ItemTouchHelper 处理拖拽，这里只给视觉反馈
            return false; // ItemTouchHelper 会接管
        });
    }

    // =======================================================================
    // 点击处理
    // =======================================================================

    private void handleCardClick(CardItem item) {
        String target = item.getTargetActivity();
        if (target == null) return;

        switch (target) {
            case "overlay":
                // 悬浮窗权限流程
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                        && !Settings.canDrawOverlays(activity)) {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + activity.getPackageName()));
                    // 使用 launcher（需要 MainActivity 中处理回调）
                    activity.startActivity(intent);
                    Toast.makeText(activity, "请授予悬浮窗权限后重新点击",
                            Toast.LENGTH_LONG).show();
                } else {
                    startFloatingService();
                }
                break;

            case "accessibility":
                Intent accIntent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                activity.startActivity(accIntent);
                Toast.makeText(activity,
                        "请在无障碍设置中找到「My Application」并开启，\n之后长按音量减键即可拍照",
                        Toast.LENGTH_LONG).show();
                break;

            case "browser":
                Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://8b8e2276ecd84b57bb1d7ce573d031ab.app.codebuddy.work"));
                activity.startActivity(browserIntent);
                break;

            default:
                // 普通 Activity 跳转
                try {
                    Class<?> cls = Class.forName("com.example.myapplication." + target);
                    Intent intent = new Intent(activity, cls);
                    activity.startActivity(intent);
                    activity.overridePendingTransition(R.anim.slide_up_in, android.R.anim.fade_out);
                } catch (ClassNotFoundException e) {
                    Toast.makeText(activity, "功能开发中…", Toast.LENGTH_SHORT).show();
                }
                break;
        }
    }

    private void startFloatingService() {
        Intent serviceIntent = new Intent(activity, FloatingBluetoothService.class);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            activity.startForegroundService(serviceIntent);
        } else {
            activity.startService(serviceIntent);
        }
        Toast.makeText(activity, "悬浮框已启动，退出 App 后仍可监听", Toast.LENGTH_SHORT).show();
    }

    // =======================================================================
    // 按钮按下弹跳动画
    // =======================================================================

    private void animateButtonPress(View view) {
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(view, "scaleX", 1f, 0.92f, 1.04f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(view, "scaleY", 1f, 0.92f, 1.04f, 1f);
        scaleX.setDuration(320);
        scaleY.setDuration(320);
        scaleX.setInterpolator(new OvershootInterpolator(2f));
        scaleY.setInterpolator(new OvershootInterpolator(2f));
        AnimatorSet set = new AnimatorSet();
        set.playTogether(scaleX, scaleY);
        set.start();
    }

    // =======================================================================
    // ItemTouchHelper 拖拽回调接口
    // =======================================================================

    @Override
    public boolean onItemMove(int fromPosition, int toPosition) {
        // 不允许拖拽到 HEADER 位置上（HEADER 保持固定位置）
        if (items.get(toPosition).getType() == CardItem.Type.HEADER) {
            return false;
        }
        if (items.get(fromPosition).getType() == CardItem.Type.HEADER) {
            return false;
        }
        Collections.swap(items, fromPosition, toPosition);
        notifyItemMoved(fromPosition, toPosition);
        return true;
    }

    @Override
    public void onItemDragStart(RecyclerView.ViewHolder holder) {
        // 拖拽开始：轻微放大 + 半透明
        holder.itemView.animate()
                .scaleX(DRAG_SCALE)
                .scaleY(DRAG_SCALE)
                .alpha(DRAG_ALPHA)
                .setDuration(200)
                .start();
        holder.itemView.setElevation(12f);
    }

    @Override
    public void onItemDragEnd(RecyclerView.ViewHolder holder) {
        // 拖拽结束：恢复原始大小
        holder.itemView.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(250)
                .setInterpolator(new OvershootInterpolator(1.5f))
                .start();
        holder.itemView.setElevation(0f);
    }

    // =======================================================================
    // ViewHolder 类
    // =======================================================================

    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvEmoji;
        TextView tvTitle;
        HeaderViewHolder(View v) {
            super(v);
            tvEmoji = v.findViewById(R.id.tv_header_emoji);
            tvTitle = v.findViewById(R.id.tv_header_title);
        }
    }

    static class CardViewHolder extends RecyclerView.ViewHolder {
        FrameLayout cardRoot;
        TextView tvEmoji;
        TextView tvTitle;
        TextView tvSubtitle;
        CardViewHolder(View v) {
            super(v);
            cardRoot   = v.findViewById(R.id.card_root);
            tvEmoji    = v.findViewById(R.id.tv_card_emoji);
            tvTitle    = v.findViewById(R.id.tv_card_title);
            tvSubtitle = v.findViewById(R.id.tv_card_subtitle);
        }
    }

    static class CardFullViewHolder extends RecyclerView.ViewHolder {
        FrameLayout cardRoot;
        TextView tvEmoji;
        TextView tvTitle;
        TextView tvSubtitle;
        CardFullViewHolder(View v) {
            super(v);
            cardRoot   = v.findViewById(R.id.card_root);
            tvEmoji    = v.findViewById(R.id.tv_card_emoji);
            tvTitle    = v.findViewById(R.id.tv_card_title);
            tvSubtitle = v.findViewById(R.id.tv_card_subtitle);
        }
    }

    // =======================================================================
    // getItemCount
    // =======================================================================

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** 获取当前排序后的 id 列表（用于持久化） */
    public List<String> getOrderIds() {
        List<String> ids = new ArrayList<>();
        for (CardItem item : items) {
            ids.add(item.getId());
        }
        return ids;
    }
}
