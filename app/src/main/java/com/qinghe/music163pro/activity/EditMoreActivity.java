package com.qinghe.music163pro.activity;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qinghe.music163pro.util.MoreMenuPreferences;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Edit visible entries for the more screen.
 * Entries are split into "已加入" (enabled, removable via top-right x,
 * long-press to drag-reorder) and "未加入" (disabled, tap whole row to add).
 */
public class EditMoreActivity extends BaseWatchActivity {

    private final Map<String, String> itemLabels = new LinkedHashMap<>();
    private SharedPreferences prefs;
    private LinearLayout enabledContainer;
    /** 「页面样式」两个选项（磁贴 / 列表），切换后要刷新高亮。 */
    private TextView styleTileChip;
    private TextView styleListChip;
    private LinearLayout disabledContainer;
    private final List<String> enabledKeys = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        itemLabels.put(MoreMenuPreferences.KEY_FAVORITES, "收藏列表");
        itemLabels.put(MoreMenuPreferences.KEY_MY_PLAYLISTS, "我的歌单");
        itemLabels.put(MoreMenuPreferences.KEY_DAILY_RECOMMEND, "每日推荐");
        itemLabels.put(MoreMenuPreferences.KEY_RADAR_PLAYLIST, "雷达歌单");
        itemLabels.put(MoreMenuPreferences.KEY_MUSIC_CLOUD, "音乐云盘");
        itemLabels.put(MoreMenuPreferences.KEY_SEARCH, "搜索");
        itemLabels.put(MoreMenuPreferences.KEY_SONG_RECOGNITION, "听歌识曲");
        itemLabels.put(MoreMenuPreferences.KEY_DOWNLOADS, "下载管理");
        itemLabels.put(MoreMenuPreferences.KEY_RINGTONES, "铃声管理");
        itemLabels.put(MoreMenuPreferences.KEY_TOPLIST, "排行榜");
        itemLabels.put(MoreMenuPreferences.KEY_HISTORY, "历史记录");
        itemLabels.put(MoreMenuPreferences.KEY_PROFILE, "个人中心");
        itemLabels.put(MoreMenuPreferences.KEY_PERSONAL_FM, "私人漫游");
        itemLabels.put(MoreMenuPreferences.KEY_LOGIN, "登录");
        itemLabels.put(MoreMenuPreferences.KEY_BILIBILI, "听bilibili");
        itemLabels.put(MoreMenuPreferences.KEY_OPEN_LINK, "打开链接");

        prefs = MoreMenuPreferences.getPrefs(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(com.qinghe.music163pro.util.UiKit.COLOR_BG_SURFACE);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(8), px(8), px(8), px(8));
        scroll.addView(root);
        setContentView(scroll);

        TextView title = new TextView(this);
        title.setText("编辑更多页面");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(15));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, px(8));
        root.addView(title);
        com.qinghe.music163pro.util.WatchBackButton.applyTitleBarInset(this, title);
        // G5：本页标题是代码自绘的 TextView（没有资源 id），遍历式识别命中不了，
        // 所以必须显式调用；**顺序硬约束**：必须在 applyTitleBarInset 之后，
        // 否则避让会被计两次（见技术文档 [1-11] 缺陷 1 与 [1-12]）。
        com.qinghe.music163pro.util.WatchBackButton.alignTitleStart(this, title);

        enabledContainer = new LinearLayout(this);
        enabledContainer.setOrientation(LinearLayout.VERTICAL);

        disabledContainer = new LinearLayout(this);
        disabledContainer.setOrientation(LinearLayout.VERTICAL);

        root.addView(makeSectionTitle("页面样式"));
        root.addView(makeStyleSelector());

        root.addView(makeSectionTitle("已加入（长按拖动排序）"));
        root.addView(enabledContainer);
        root.addView(makeSectionTitle("未加入（点击添加）"));
        root.addView(disabledContainer);

        rebuild();
    }

    /**
     * 「更多」页的呈现方式选择（2026-12-07）：磁贴 / M3E 列表。
     *
     * <p>磁贴一屏放得下 9~12 个入口、标签只有 4 个字；列表能显示完整名称、一行一个。
     * 两种共用同一份显隐与排序，切换只改渲染。</p>
     */
    private View makeStyleSelector() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(36)));
        int gap = px(4);
        styleTileChip = makeStyleChip("磁贴", false);
        styleListChip = makeStyleChip("列表", true);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp1.setMarginEnd(gap / 2);
        row.addView(styleTileChip, lp1);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp2.setMarginStart(gap / 2);
        row.addView(styleListChip, lp2);
        updateStyleChips();
        return row;
    }

    private TextView makeStyleChip(String text, final boolean listMode) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setBackgroundResource(com.qinghe.music163pro.R.drawable.bg_selectable_rounded);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setOnClickListener(v -> {
            MoreMenuPreferences.setListView(this, listMode);
            updateStyleChips();
        });
        return tv;
    }

    private void updateStyleChips() {
        boolean listMode = MoreMenuPreferences.isListView(this);
        if (styleTileChip != null) {
            styleTileChip.setTextColor(listMode
                    ? com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this)
                    : com.qinghe.music163pro.util.ThemeManager.accentColor(this));
            styleTileChip.setTypeface(null, listMode
                    ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        }
        if (styleListChip != null) {
            styleListChip.setTextColor(listMode
                    ? com.qinghe.music163pro.util.ThemeManager.accentColor(this)
                    : com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this));
            styleListChip.setTypeface(null, listMode
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    private View makeSectionTitle(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(com.qinghe.music163pro.util.UiKit.COLOR_ACCENT);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(12));
        tv.setPadding(0, px(8), 0, px(4));
        return tv;
    }

    private void rebuild() {
        enabledContainer.removeAllViews();
        disabledContainer.removeAllViews();
        enabledKeys.clear();

        List<String> order = MoreMenuPreferences.getOrder(prefs);
        for (String key : order) {
            if (!itemLabels.containsKey(key)) continue;
            if (MoreMenuPreferences.isEnabled(prefs, key)) {
                enabledKeys.add(key);
                enabledContainer.addView(buildEnabledRow(key));
            } else {
                disabledContainer.addView(buildDisabledRow(key));
            }
        }
    }

    private View buildEnabledRow(final String key) {
        FrameLayout row = new FrameLayout(this);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(52)));
        // 统一直角卡片底（bg_card_tile 自带 inset 缝隙与涟漪）
        row.setBackground(getResources().getDrawable(com.qinghe.music163pro.R.drawable.bg_card_tile));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(52));
        params.bottomMargin = px(4);
        row.setLayoutParams(params);

        TextView label = new TextView(this);
        label.setText(itemLabels.get(key));
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(14));
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        label.setPadding(px(12), 0, px(32), 0);
        label.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(label);

        TextView remove = new TextView(this);
        remove.setText("×");
        remove.setTextColor(0xFFCF6679);
        remove.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(18));
        remove.setGravity(Gravity.CENTER);
        remove.setPadding(px(8), px(4), px(8), px(4));
        remove.setClickable(true);
        remove.setFocusable(true);
        FrameLayout.LayoutParams removeParams = new FrameLayout.LayoutParams(
                px(36), px(30));
        removeParams.gravity = Gravity.TOP | Gravity.END;
        remove.setLayoutParams(removeParams);
        remove.setOnClickListener(v -> {
            MoreMenuPreferences.setEnabled(prefs, key, false);
            rebuild();
        });
        row.addView(remove);

        attachDrag(label, row, key);
        return row;
    }

    private View buildDisabledRow(final String key) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(12), 0, px(12), 0);
        // 统一直角卡片底（自带 inset 缝隙与涟漪）
        row.setBackground(getResources().getDrawable(com.qinghe.music163pro.R.drawable.bg_card_tile));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(52));
        params.bottomMargin = px(4);
        row.setLayoutParams(params);
        row.setClickable(true);
        row.setFocusable(true);

        TextView label = new TextView(this);
        label.setText(itemLabels.get(key));
        label.setTextColor(0x80FFFFFF);
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(14));
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);

        TextView check = new TextView(this);
        check.setText("＋");
        check.setTextColor(com.qinghe.music163pro.util.UiKit.COLOR_ACCENT);
        check.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(18));
        check.setGravity(Gravity.CENTER);
        check.setPadding(px(6), 0, 0, 0);
        row.addView(check);

        row.setOnClickListener(v -> {
            MoreMenuPreferences.setEnabled(prefs, key, true);
            rebuild();
        });
        return row;
    }

    private void attachDrag(final View dragHandle, final View row, final String key) {
        final int touchSlop = px(8);
        final int rowStep = px(52) + px(4);
        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            float fingerOffsetInRow;
            float downRawY;
            int containerScreenY;
            boolean dragging = false;
            int fromIndex = -1;
            int currentTarget = -1;
            final Handler handler = new Handler();
            Runnable longPressRunnable;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawY = e.getRawY();
                        int[] downLoc = new int[2];
                        enabledContainer.getLocationOnScreen(downLoc);
                        containerScreenY = downLoc[1];
                        fingerOffsetInRow = e.getRawY() - containerScreenY - row.getTop();
                        dragging = false;
                        longPressRunnable = () -> {
                            dragging = true;
                            fromIndex = enabledContainer.indexOfChild(row);
                            currentTarget = fromIndex;
                            row.getParent().requestDisallowInterceptTouchEvent(true);
                            row.animate().scaleX(1.03f).scaleY(1.03f)
                                    .setDuration(80).start();
                        };
                        handler.postDelayed(longPressRunnable, 350);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!dragging) {
                            if (Math.abs(e.getRawY() - downRawY) > touchSlop) {
                                handler.removeCallbacks(longPressRunnable);
                            }
                            return true;
                        }
                        float fingerY = e.getRawY() - containerScreenY;
                        float rowTop = fingerY - fingerOffsetInRow;
                        row.setTranslationY(rowTop - row.getTop());
                        int count = enabledContainer.getChildCount();
                        int target = (int) Math.floor((rowTop + row.getHeight() / 2f) / rowStep);
                        target = Math.max(0, Math.min(target, count - 1));
                        if (target != currentTarget) {
                            currentTarget = target;
                            shiftOtherRows(row, fromIndex, target, rowStep);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        handler.removeCallbacks(longPressRunnable);
                        if (dragging) {
                            dragging = false;
                            row.getParent().requestDisallowInterceptTouchEvent(false);
                            if (currentTarget >= 0 && currentTarget != fromIndex) {
                                enabledContainer.removeView(row);
                                enabledContainer.addView(row, currentTarget);
                                enabledKeys.remove(key);
                                enabledKeys.add(currentTarget, key);
                            }
                            for (int i = 0; i < enabledContainer.getChildCount(); i++) {
                                View child = enabledContainer.getChildAt(i);
                                child.animate().translationY(0).scaleX(1f).scaleY(1f)
                                        .setDuration(120).start();
                            }
                            persistOrder();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void shiftOtherRows(View draggedRow, int fromIndex, int target, int rowStep) {
        int count = enabledContainer.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = enabledContainer.getChildAt(i);
            if (child == draggedRow) continue;
            float ty = 0;
            if (target > fromIndex) {
                if (i > fromIndex && i <= target) ty = -rowStep;
            } else if (target < fromIndex) {
                if (i >= target && i < fromIndex) ty = rowStep;
            }
            child.setTranslationY(ty);
        }
    }

    private void persistOrder() {
        List<String> order = MoreMenuPreferences.getOrder(prefs);
        List<String> disabled = new ArrayList<>();
        for (String key : order) {
            if (!enabledKeys.contains(key) && itemLabels.containsKey(key)) {
                disabled.add(key);
            }
        }
        List<String> newOrder = new ArrayList<>(enabledKeys);
        newOrder.addAll(disabled);
        MoreMenuPreferences.setOrder(prefs, newOrder);
    }
}
