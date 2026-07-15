package com.example.myapplication;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
/**
 * 通讯录 RecyclerView 适配器
 * - 支持实时搜索过滤
 * - item 进入动画（交错淡入+位移）
 * - 头像首字显示
 * - 点击电话按钮直接拨号
 */
public class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.ViewHolder> {

    private final Context context;
    /** 原始完整列表 */
    private final List<ContactItem> allContacts;
    /** 过滤后当前显示列表 */
    private List<ContactItem> filteredContacts;

    /** 记录最后一个已动画的位置，避免重复播动画 */
    private int lastAnimPosition = -1;

    // 头像背景颜色池
    private static final int[] AVATAR_COLORS = {
            0xFF7B1FA2, 0xFF1976D2, 0xFF388E3C,
            0xFF0097A7, 0xFFE64A19, 0xFF455A64,
            0xFFF57C00, 0xFFAD1457, 0xFF00695C
    };

    public ContactsAdapter(Context context, List<ContactItem> contacts) {
        this.context          = context;
        this.allContacts      = contacts;
        this.filteredContacts = new ArrayList<>(contacts);
    }

    // -----------------------------------------------------------------------
    // 搜索过滤
    // -----------------------------------------------------------------------

    public void filter(String query) {
        filteredContacts = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            filteredContacts.addAll(allContacts);
        } else {
            String lower = query.toLowerCase().trim();
            for (ContactItem item : allContacts) {
                if (item.getName().toLowerCase().contains(lower)
                        || item.getPhone().contains(lower)) {
                    filteredContacts.add(item);
                }
            }
        }
        lastAnimPosition = -1;
        notifyDataSetChanged();
    }

    public int getFilteredCount() {
        return filteredContacts.size();
    }

    // -----------------------------------------------------------------------
    // RecyclerView.Adapter
    // -----------------------------------------------------------------------

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context)
                .inflate(R.layout.item_contact, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ContactItem item = filteredContacts.get(position);

        // 头像首字 + 颜色
        String letter = item.getAvatarLetter();
        holder.tvAvatarLetter.setText(letter);
        int color = AVATAR_COLORS[Math.abs(item.getName().hashCode()) % AVATAR_COLORS.length];
        if (holder.avatarBg.getBackground() != null) {
            holder.avatarBg.getBackground().setTint(color);
        }

        // 姓名 + 电话
        holder.tvName.setText(item.getName());
        if (item.getPhone().isEmpty()) {
            holder.tvPhone.setText("暂无电话");
        } else {
            holder.tvPhone.setText(item.getPhone());
        }

        // 点击拨号按钮
        holder.ivCall.setOnClickListener(v -> {
            if (!item.getPhone().isEmpty()) {
                animateCallButton(v);
                v.postDelayed(() -> {
                    Intent intent = new Intent(Intent.ACTION_DIAL,
                            Uri.parse("tel:" + item.getPhone()));
                    context.startActivity(intent);
                }, 150);
            }
        });

        // item 入场动画（交错）
        if (position > lastAnimPosition) {
            lastAnimPosition = position;
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationX(-40f);
            holder.itemView.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setStartDelay(position * 30L)
                    .setDuration(280)
                    .start();
        }
    }

    @Override
    public int getItemCount() {
        return filteredContacts.size();
    }

    private void animateCallButton(View v) {
        ObjectAnimator sx = ObjectAnimator.ofFloat(v, "scaleX", 1f, 0.85f, 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(v, "scaleY", 1f, 0.85f, 1f);
        sx.setDuration(220);
        sy.setDuration(220);
        sx.setInterpolator(new OvershootInterpolator(3f));
        sy.setInterpolator(new OvershootInterpolator(3f));
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy);
        set.start();
    }

    // -----------------------------------------------------------------------
    // ViewHolder
    // -----------------------------------------------------------------------

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View      avatarBg;
        final TextView  tvAvatarLetter;
        final TextView  tvName;
        final TextView  tvPhone;
        final ImageView ivCall;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            avatarBg       = itemView.findViewById(R.id.view_avatar_bg);
            tvAvatarLetter = itemView.findViewById(R.id.tv_avatar_letter);
            tvName         = itemView.findViewById(R.id.tv_contact_name);
            tvPhone        = itemView.findViewById(R.id.tv_contact_phone);
            ivCall         = itemView.findViewById(R.id.iv_call);
        }
    }
}
