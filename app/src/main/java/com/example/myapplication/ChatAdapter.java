package com.example.myapplication;

import android.animation.ObjectAnimator;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * 聊天消息 RecyclerView 适配器
 */
public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private final List<ChatMessage> messages;

    public ChatAdapter(List<ChatMessage> messages) {
        this.messages = messages;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == ChatMessage.TYPE_USER) {
            View v = inflater.inflate(R.layout.item_message_user, parent, false);
            return new UserViewHolder(v);
        } else {
            View v = inflater.inflate(R.layout.item_message_ai, parent, false);
            return new AiViewHolder(v);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage msg = messages.get(position);
        if (holder instanceof UserViewHolder) {
            UserViewHolder h = (UserViewHolder) holder;
            h.tvMessage.setText(msg.getContent());
            // 入场动画
            animateItem(h.itemView, position);
        } else if (holder instanceof AiViewHolder) {
            AiViewHolder h = (AiViewHolder) holder;
            h.tvMessage.setText(msg.getContent());
            // 流式光标
            if (msg.isStreaming()) {
                h.tvCursor.setVisibility(View.VISIBLE);
                AlphaAnimation blink = new AlphaAnimation(1f, 0f);
                blink.setDuration(500);
                blink.setRepeatMode(AlphaAnimation.REVERSE);
                blink.setRepeatCount(AlphaAnimation.INFINITE);
                h.tvCursor.startAnimation(blink);
            } else {
                h.tvCursor.setVisibility(View.GONE);
                h.tvCursor.clearAnimation();
            }
            animateItem(h.itemView, position);
        }
    }

    private void animateItem(View v, int position) {
        v.setAlpha(0f);
        v.setTranslationY(24f);
        ObjectAnimator alpha = ObjectAnimator.ofFloat(v, "alpha", 0f, 1f);
        ObjectAnimator ty    = ObjectAnimator.ofFloat(v, "translationY", 24f, 0f);
        alpha.setDuration(250);
        ty.setDuration(250);
        alpha.setStartDelay(0);
        ty.setStartDelay(0);
        alpha.start();
        ty.start();
    }

    @Override
    public int getItemCount() { return messages.size(); }

    // ---- ViewHolder ----

    static class UserViewHolder extends RecyclerView.ViewHolder {
        final TextView tvMessage;
        UserViewHolder(@NonNull View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tv_message);
        }
    }

    static class AiViewHolder extends RecyclerView.ViewHolder {
        final TextView tvMessage;
        final TextView tvCursor;
        AiViewHolder(@NonNull View v) {
            super(v);
            tvMessage = v.findViewById(R.id.tv_message);
            tvCursor  = v.findViewById(R.id.tv_cursor);
        }
    }
}
