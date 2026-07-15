package com.example.myapplication;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * 网络状态监听 Activity
 * 实时显示：网络可用 / 不可用 / 网络类型（Wi-Fi / 移动数据 / 以太网）
 * 含多种动画：入场、卡片切换（缩放+渐变）、脉冲、文字淡入淡出
 */
public class NetworkActivity extends AppCompatActivity
        implements NetworkStateMonitor.NetworkStateListener {

    private LinearLayout statusCard;
    private ImageView ivNetIcon;
    private TextView tvNetStatus;
    private TextView tvNetType;
    private TextView tvNetDesc;

    private NetworkStateMonitor networkMonitor;

    /** 避免相同状态重复触发动画 */
    private int currentCardRes = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_network);

        statusCard  = findViewById(R.id.net_status_card);
        ivNetIcon   = findViewById(R.id.iv_net_icon);
        tvNetStatus = findViewById(R.id.tv_net_status);
        tvNetType   = findViewById(R.id.tv_net_type);
        tvNetDesc   = findViewById(R.id.tv_net_desc);

        networkMonitor = new NetworkStateMonitor(this);

        // 入场动画
        View headerLayout = findViewById(R.id.header_layout);
        View infoCard     = findViewById(R.id.info_card);

        animateEnter(headerLayout, 0);
        animateEnter(statusCard,   120);
        animateEnter(infoCard,     260);
    }

    @Override
    protected void onResume() {
        super.onResume();
        networkMonitor.startMonitoring(this);
        // 主动刷新
        NetworkStateMonitor.NetworkType type = networkMonitor.getCurrentNetworkType();
        onNetworkStateChanged(type != NetworkStateMonitor.NetworkType.UNAVAILABLE, type, type.getLabel());
    }

    @Override
    protected void onPause() {
        super.onPause();
        networkMonitor.stopMonitoring();
    }

    // -----------------------------------------------------------------------
    // 入场动画
    // -----------------------------------------------------------------------

    private void animateEnter(View view, long delay) {
        view.setAlpha(0f);
        view.setTranslationY(60f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(500)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
    }

    // -----------------------------------------------------------------------
    // 卡片切换动画（缩放弹入 + 换背景）
    // -----------------------------------------------------------------------

    private void animateCardChange(int newDrawableRes) {
        if (currentCardRes == newDrawableRes) return;
        currentCardRes = newDrawableRes;

        ObjectAnimator scaleXOut = ObjectAnimator.ofFloat(statusCard, "scaleX", 1f, 0.92f);
        ObjectAnimator scaleYOut = ObjectAnimator.ofFloat(statusCard, "scaleY", 1f, 0.92f);
        ObjectAnimator alphaOut  = ObjectAnimator.ofFloat(statusCard, "alpha",  1f, 0.6f);
        scaleXOut.setDuration(150);
        scaleYOut.setDuration(150);
        alphaOut .setDuration(150);

        AnimatorSet outSet = new AnimatorSet();
        outSet.playTogether(scaleXOut, scaleYOut, alphaOut);
        outSet.start();

        statusCard.postDelayed(() -> {
            statusCard.setBackgroundResource(newDrawableRes);
            ObjectAnimator scaleXIn = ObjectAnimator.ofFloat(statusCard, "scaleX", 0.92f, 1f);
            ObjectAnimator scaleYIn = ObjectAnimator.ofFloat(statusCard, "scaleY", 0.92f, 1f);
            ObjectAnimator alphaIn  = ObjectAnimator.ofFloat(statusCard, "alpha",  0.6f,  1f);
            scaleXIn.setDuration(320);
            scaleYIn.setDuration(320);
            alphaIn .setDuration(320);
            scaleXIn.setInterpolator(new OvershootInterpolator(2.5f));
            scaleYIn.setInterpolator(new OvershootInterpolator(2.5f));
            AnimatorSet inSet = new AnimatorSet();
            inSet.playTogether(scaleXIn, scaleYIn, alphaIn);
            inSet.start();
        }, 160);
    }

    // -----------------------------------------------------------------------
    // 图标动画
    // -----------------------------------------------------------------------

    private void startPulseAnim() {
        ivNetIcon.clearAnimation();
        Animation pulse = AnimationUtils.loadAnimation(this, R.anim.pulse);
        ivNetIcon.startAnimation(pulse);
    }

    private void stopIconAnim() {
        ivNetIcon.clearAnimation();
        // 弹跳一次表示状态到达
        ObjectAnimator bounceX = ObjectAnimator.ofFloat(ivNetIcon, "scaleX", 1f, 0.8f, 1.15f, 1f);
        ObjectAnimator bounceY = ObjectAnimator.ofFloat(ivNetIcon, "scaleY", 1f, 0.8f, 1.15f, 1f);
        bounceX.setDuration(400);
        bounceY.setDuration(400);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(bounceX, bounceY);
        set.start();
    }

    // -----------------------------------------------------------------------
    // 文字切换动画
    // -----------------------------------------------------------------------

    private void animateTextChange(TextView tv, String newText) {
        tv.animate().alpha(0f).setDuration(130).withEndAction(() -> {
            tv.setText(newText);
            tv.animate().alpha(1f).setDuration(200).start();
        }).start();
    }

    // -----------------------------------------------------------------------
    // NetworkStateListener 回调
    // -----------------------------------------------------------------------

    @Override
    public void onNetworkStateChanged(boolean available,
                                      NetworkStateMonitor.NetworkType type,
                                      String typeLabel) {
        int cardDrawable;
        String statusText;
        String typeText;
        String descText;

        if (available) {
            switch (type) {
                case WIFI:
                    cardDrawable = R.drawable.card_net_wifi;
                    statusText   = "网络已连接";
                    typeText     = "Wi-Fi";
                    descText     = "正在使用 Wi-Fi 网络，连接稳定";
                    break;
                case CELLULAR:
                    cardDrawable = R.drawable.card_net_cellular;
                    statusText   = "网络已连接";
                    typeText     = "移动数据";
                    descText     = "正在使用移动数据，可能产生流量费用";
                    break;
                case ETHERNET:
                    cardDrawable = R.drawable.card_net_wifi;   // 复用蓝色
                    statusText   = "网络已连接";
                    typeText     = "以太网";
                    descText     = "正在使用有线以太网，连接稳定";
                    break;
                default:
                    cardDrawable = R.drawable.card_net_wifi;
                    statusText   = "网络已连接";
                    typeText     = "其他网络";
                    descText     = "正在使用其他类型的网络连接";
                    break;
            }
        } else {
            cardDrawable = R.drawable.card_net_offline;
            statusText   = "无网络连接";
            typeText     = "已断网";
            descText     = "请检查 Wi-Fi 或移动数据是否已开启";
        }

        final int    finalCard   = cardDrawable;
        final String finalStatus = statusText;
        final String finalType   = typeText;
        final String finalDesc   = descText;
        final boolean isAvail    = available;

        runOnUiThread(() -> {
            animateCardChange(finalCard);
            animateTextChange(tvNetStatus, finalStatus);
            animateTextChange(tvNetType,   finalType);
            animateTextChange(tvNetDesc,   finalDesc);

            if (isAvail) {
                startPulseAnim();
            } else {
                stopIconAnim();
            }
        });
    }
}
