package com.qinghe.music163pro.util;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qinghe.music163pro.R;

/**
 * 统一的操作菜单弹层（替代 {@code AlertDialog.setTitle(…).setItems(…)}）。
 *
 * <h3>为什么要自己写</h3>
 * <p>原来的写法在手表窄屏（约 216dp）+ 界面缩放放大后，<b>标题折成两行</b>，而 AlertDialog
 * 内部把标题与列表容器的高度算错，往下滑一段距离列表首项就会压到标题上（文字重叠）。</p>
 *
 * <p>这里把标题与列表彻底分开：标题是<b>固定单行</b>（超出省略）；列表单独放在 ScrollView 里，
 * 最多占屏幕高度的 {@link #MAX_LIST_RATIO}，条目再多也只滚列表，
 * <b>不可能与标题重叠</b>。</p>
 *
 * <h3>样式（2026-12-06 按 M3E 重做）</h3>
 * <ul>
 *   <li>浮层：{@link UiKit#DP_DIALOG_RADIUS} 圆角卡片底，<b>不再画 1px 分隔线</b>
 *       （M3E 用留白分层，不用横线切）；</li>
 *   <li>标题：13sp 粗体居中，上下留白；</li>
 *   <li>条目：行内不留单选圆圈，改成<b>选中项整行浅主色底 + 右侧对勾</b>，
 *       未选中项按压才有淡紫反馈（{@code bg_selectable_rounded}）；</li>
 *   <li>危险项：红色文字；</li>
 *   <li>底部「取消」是胶囊按钮（M3E 全圆角），点弹层外部也可关闭。</li>
 * </ul>
 *
 * <p>所有尺寸都用 dp / 屏宽比例推算，不同表盘与显示缩放下自动缩放，没有写死的像素。</p>
 */
public final class WatchMenuDialog {

    /** 列表最多占屏幕高度的比例（超出则列表内部滚动）。 */
    private static final float MAX_LIST_RATIO = 0.66f;
    private static final int ROW_MIN_HEIGHT_DP = 40;
    private static final int DIALOG_MARGIN_DP = 8;
    private static final int ROW_RADIUS_DP = 14;
    private static final int ROW_VERTICAL_PADDING_DP = 9;

    public static final int NO_SELECTION = -1;
    public static final int NO_DANGER = -1;

    /** 条目点击回调。 */
    public interface OnItemSelected {
        void onSelected(int index);
    }

    private WatchMenuDialog() {
    }

    /** 纯色 + 圆角的底（UiKit.rounded 是私有实现，这里自备一份）。 */
    private static android.graphics.drawable.GradientDrawable tintedBg(
            Context context, int color, int radiusDp) {
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        bg.setColor(color);
        bg.setCornerRadius(UiKit.dp(context, radiusDp));
        return bg;
    }

    public static void show(Context context, CharSequence title, String[] items,
                            OnItemSelected callback) {
        show(context, title, items, NO_SELECTION, NO_DANGER, callback);
    }

    public static void show(Context context, CharSequence title, String[] items,
                            int selectedIndex, OnItemSelected callback) {
        show(context, title, items, selectedIndex, NO_DANGER, callback);
    }

    /**
     * @param selectedIndex 当前项下标（浅主色底 + 对勾），{@link #NO_SELECTION} 表示无
     * @param dangerIndex   危险项下标（红色文字），{@link #NO_DANGER} 表示无
     */
    public static void show(Context context, CharSequence title, String[] items,
                            int selectedIndex, int dangerIndex, OnItemSelected callback) {
        if (context == null || items == null || items.length == 0) {
            return;
        }
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiKit.dialogCard(context));

        // ── 标题：固定单行、居中、不参与滚动；M3E 风格不画分隔线，只用留白 ──
        if (title != null && title.length() > 0) {
            TextView tvTitle = new TextView(context);
            tvTitle.setText(title);
            tvTitle.setTextColor(0xFFFFFFFF);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setSingleLine(true);
            tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tvTitle.setGravity(Gravity.CENTER);
            int ph = UiKit.dp(context, 12);
            tvTitle.setPadding(ph, UiKit.dp(context, 14), ph, UiKit.dp(context, 6));
            card.addView(tvTitle, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // ── 列表：独立滚动区，永远不会盖到标题 ──
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        int listPad = UiKit.dp(context, 6);
        list.setPadding(listPad, UiKit.dp(context, 2), listPad, UiKit.dp(context, 4));
        scroll.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int checkSize = UiKit.dp(context, 18);
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            boolean selected = (i == selectedIndex);
            boolean danger = (i == dangerIndex);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            // 未选中：透明底 + 按下淡紫（圆角）；选中：整行浅主色底（M3E 的 secondary container 口径）
            if (selected) {
                row.setBackground(tintedBg(context,
                        UiKit.withAlpha(UiKit.COLOR_ACCENT, 0x2E), ROW_RADIUS_DP));
            } else {
                row.setBackgroundResource(R.drawable.bg_selectable_rounded);
            }
            int rowPh = UiKit.dp(context, 12);
            int rowPv = UiKit.dp(context, ROW_VERTICAL_PADDING_DP);
            row.setPadding(rowPh, rowPv, rowPh, rowPv);
            row.setClickable(true);
            row.setFocusable(true);
            row.setMinimumHeight(UiKit.dp(context, ROW_MIN_HEIGHT_DP));

            TextView label = new TextView(context);
            label.setText(items[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (danger) {
                label.setTextColor(0xFFFF6B6B);
            } else if (selected) {
                label.setTextColor(UiKit.COLOR_ACCENT);
                label.setTypeface(null, Typeface.BOLD);
            } else {
                label.setTextColor(0xFFFFFFFF);
            }
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(label);

            // 选中项右侧对勾（原来左侧的圆圈在窄屏上很占地方，且看着像未完成的单选框）
            if (selected) {
                ImageView check = new ImageView(context);
                check.setImageResource(R.drawable.ic_check_circle);
                check.setImageTintList(android.content.res.ColorStateList.valueOf(UiKit.COLOR_ACCENT));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(checkSize, checkSize);
                clp.setMargins(UiKit.dp(context, 8), 0, 0, 0);
                row.addView(check, clp);
            }

            row.setOnClickListener(v -> {
                dialog.dismiss();
                if (callback != null) {
                    callback.onSelected(index);
                }
            });
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, UiKit.dp(context, 1), 0, UiKit.dp(context, 1));
            list.addView(row, rowLp);
        }

        // 列表高度：先把 list 按真实宽度量一遍，拿到**实际**行高（字号放大 / 不同字体
        // 都会让行高变化，用固定 pitch 猜会算少，最后一项会被「取消」压掉一半，已实测）。
        // 量完再按屏高比例封顶，超出部分只在列表内部滚动。
        int cardWidth = context.getResources().getDisplayMetrics().widthPixels
                - 2 * UiKit.dp(context, DIALOG_MARGIN_DP);
        int listWidth = Math.max(UiKit.dp(context, 40), cardWidth - 2 * listPad);
        list.measure(View.MeasureSpec.makeMeasureSpec(listWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int measuredContent = list.getMeasuredHeight();
        if (measuredContent <= 0) {
            // 兜底：量不到就按行数估算
            measuredContent = items.length * UiKit.dp(context, ROW_MIN_HEIGHT_DP + 2)
                    + UiKit.dp(context, 6);
        }
        int maxListHeight =
                (int) (context.getResources().getDisplayMetrics().heightPixels * MAX_LIST_RATIO);
        int listHeight = Math.min(measuredContent, maxListHeight);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listHeight));

        // ── 取消：胶囊按钮（M3E 全圆角），与列表留一点空 ──
        TextView cancel = new TextView(context);
        cancel.setText("取消");
        cancel.setTextColor(0xB3FFFFFF);
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackgroundResource(R.drawable.bg_dialog_cancel);
        cancel.setPadding(0, UiKit.dp(context, 10), 0, UiKit.dp(context, 10));
        cancel.setClickable(true);
        cancel.setFocusable(true);
        cancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelLp.setMargins(UiKit.dp(context, 6), UiKit.dp(context, 2),
                UiKit.dp(context, 6), UiKit.dp(context, 6));
        card.addView(cancel, cancelLp);

        dialog.setContentView(card);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setDimAmount(0.55f);
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            android.view.WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.width = context.getResources().getDisplayMetrics().widthPixels
                    - 2 * UiKit.dp(context, DIALOG_MARGIN_DP);
            window.setAttributes(attrs);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }
}
