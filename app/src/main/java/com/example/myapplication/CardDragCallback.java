package com.example.myapplication;

import android.graphics.Canvas;
import android.view.ViewParent;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

/**
 * 卡片拖拽排序回调
 *
 * 功能：
 * - 长按拖拽卡片（HEADER 不可拖拽）
 * - 拖拽时卡片轻微放大 + 半透明 + 阴影
 * - 拖拽时禁止父容器拦截触摸事件（避免与 NestedScrollView 冲突）
 * - 放下时弹性恢复 + 重新允许父容器拦截
 * - 左右滑动可删除（可选功能，当前禁用）
 */
public class CardDragCallback extends ItemTouchHelper.Callback {

    /** 拖拽方向：上下左右 */
    private static final int DRAG_FLAGS = ItemTouchHelper.UP | ItemTouchHelper.DOWN
            | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT;

    /** 是否启用滑动删除 */
    private static final boolean SWIPE_ENABLED = false;

    private final OnItemMoveListener listener;

    public interface OnItemMoveListener {
        /** 拖拽换位 */
        boolean onItemMove(int fromPosition, int toPosition);
        /** 拖拽开始 */
        void onItemDragStart(RecyclerView.ViewHolder holder);
        /** 拖拽结束 */
        void onItemDragEnd(RecyclerView.ViewHolder holder);
    }

    public CardDragCallback(OnItemMoveListener listener) {
        this.listener = listener;
    }

    // =======================================================================
    // 允许拖拽 / 禁用滑动删除
    // =======================================================================

    @Override
    public int getMovementFlags(@NonNull RecyclerView recyclerView,
                                @NonNull RecyclerView.ViewHolder viewHolder) {
        // HEADER 不允许拖拽
        if (viewHolder instanceof CardAdapter.HeaderViewHolder) {
            return makeMovementFlags(0, 0);
        }

        int dragFlags = DRAG_FLAGS;
        int swipeFlags = SWIPE_ENABLED ? ItemTouchHelper.START | ItemTouchHelper.END : 0;
        return makeMovementFlags(dragFlags, swipeFlags);
    }

    // =======================================================================
    // 拖拽换位
    // =======================================================================

    @Override
    public boolean onMove(@NonNull RecyclerView recyclerView,
                          @NonNull RecyclerView.ViewHolder viewHolder,
                          @NonNull RecyclerView.ViewHolder target) {
        // 不允许拖到 HEADER 上
        if (target instanceof CardAdapter.HeaderViewHolder) {
            return false;
        }
        return listener.onItemMove(viewHolder.getAdapterPosition(),
                target.getAdapterPosition());
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        // 滑动删除（当前禁用）
    }

    // =======================================================================
    // 拖拽视觉反馈 + 禁止父容器拦截触摸
    // =======================================================================

    @Override
    public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
        super.onSelectedChanged(viewHolder, actionState);
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            // ---- 关键：禁止父 NestedScrollView 拦截触摸事件 ----
            // 这样纵向拖拽卡片时，页面不会跟着滚动
            ViewParent parent = viewHolder.itemView.getParent();
            if (parent != null) {
                parent.requestDisallowInterceptTouchEvent(true);
                parent = parent.getParent();
                while (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(true);
                    parent = parent.getParent();
                }
            }
            listener.onItemDragStart(viewHolder);
        }
    }

    @Override
    public void clearView(@NonNull RecyclerView recyclerView,
                          @NonNull RecyclerView.ViewHolder viewHolder) {
        super.clearView(recyclerView, viewHolder);
        // ---- 拖拽结束：重新允许父容器拦截触摸事件 ----
        ViewParent parent = recyclerView.getParent();
        while (parent != null) {
            parent.requestDisallowInterceptTouchEvent(false);
            parent = parent.getParent();
        }
        listener.onItemDragEnd(viewHolder);
    }

    // =======================================================================
    // 绘制拖拽中的阴影效果
    // =======================================================================

    @Override
    public void onChildDraw(@NonNull Canvas c,
                            @NonNull RecyclerView recyclerView,
                            @NonNull RecyclerView.ViewHolder viewHolder,
                            float dX, float dY, int actionState,
                            boolean isCurrentlyActive) {
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && isCurrentlyActive) {
            // 拖拽中：在 Canvas 上绘制轻微阴影（由 elevation 处理）
        }
        super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
    }

    // =======================================================================
    // 长按触发拖拽
    // =======================================================================

    @Override
    public boolean isLongPressDragEnabled() {
        return true;
    }

    @Override
    public boolean isItemViewSwipeEnabled() {
        return SWIPE_ENABLED;
    }
}
