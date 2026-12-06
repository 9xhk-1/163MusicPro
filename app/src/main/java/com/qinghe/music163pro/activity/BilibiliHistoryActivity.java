package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.manager.BilibiliHistoryManager;
import com.qinghe.music163pro.util.BilibiliUi;
import com.qinghe.music163pro.util.UiKit;
import com.qinghe.music163pro.util.WatchPopup;

import java.util.List;

/**
 * 「听bilibili」打开过的 BV 号历史。
 *
 * <p>BV 号本身记不住，看过的视频过了就找不回来 —— 这个页面按「最近打开在前」列出来，
 * 点一条直接回到那个视频的分 P 页。数据由 {@link BilibiliHistoryManager} 记录
 * （BilibiliPlaylistActivity 打开时 + 播放 B 站曲目时各记一次）。</p>
 *
 * <p>2026-12-07 二次重构：标题栏里那个 48px 的「清空」挪到列表底部做成胶囊按钮 ——
 * 原来它和返回箭头挤在一条 80px 高栏里，既压标题又容易被误触；列表行统一成
 * {@link BilibiliUi#videoRow}，长按删除单条。</p>
 */
public class BilibiliHistoryActivity extends BaseWatchActivity {

    private LinearLayout listContainer;
    private TextView emptyView;
    private TextView sectionLabel;
    private TextView btnClear;

    @Override
    protected boolean shouldShowBackButton() {
        // 圆屏：返回箭头内联进标题栏（浮动按钮会落在圆外）；方屏仍用全局浮动按钮
        return !com.qinghe.music163pro.util.BilibiliUi.useInlineBack(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scrollView.setFillViewport(true);

        LinearLayout root = BilibiliUi.page(this);
        root.addView(BilibiliUi.titleRow(this, "B站历史"));

        sectionLabel = BilibiliUi.sectionLabel(this, "最近打开 · 长按删除");
        sectionLabel.setVisibility(TextView.GONE);
        root.addView(sectionLabel);

        emptyView = BilibiliUi.emptyState(this, "还没有打开过 B 站视频");
        root.addView(emptyView);

        listContainer = BilibiliUi.listContainer(this);
        root.addView(listContainer);

        // 清空：底部胶囊按钮（破坏性操作放到最后，避开顶部返回键）
        com.google.android.material.button.MaterialButton clear =
                BilibiliUi.ghostButton(this, "清空历史");
        BilibiliUi.gapAbove(this, clear, 10);
        clear.setOnClickListener(v -> confirmClear());
        root.addView(clear);
        btnClear = clear;

        scrollView.addView(root);
        setContentView(scrollView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderHistory();
    }

    private void renderHistory() {
        if (listContainer == null) {
            return;
        }
        listContainer.removeAllViews();
        List<BilibiliHistoryManager.Entry> entries = BilibiliHistoryManager.getAll(this);
        boolean empty = entries.isEmpty();
        emptyView.setVisibility(empty ? TextView.VISIBLE : TextView.GONE);
        sectionLabel.setVisibility(empty ? TextView.GONE : TextView.VISIBLE);
        btnClear.setVisibility(empty ? TextView.GONE : TextView.VISIBLE);
        for (BilibiliHistoryManager.Entry entry : entries) {
            // 第二行：BV号 · UP主 · 多久之前 —— 一行里把「这是哪个视频」补全
            StringBuilder sb = new StringBuilder(entry.bvid);
            if (!TextUtils.isEmpty(entry.owner)) {
                sb.append(" · ").append(entry.owner);
            }
            String when = BilibiliHistoryManager.formatTime(entry.timestamp);
            if (!TextUtils.isEmpty(when)) {
                sb.append(" · ").append(when);
            }
            LinearLayout row = BilibiliUi.videoRow(this, entry.displayName(), sb.toString(),
                    () -> openEntry(entry));
            row.setOnLongClickListener(v -> {
                confirmRemove(entry);
                return true;
            });
            listContainer.addView(row);
        }
    }

    /** 点一条：回到那个视频的分 P 页（与收藏页的行为一致）。 */
    private void openEntry(BilibiliHistoryManager.Entry entry) {
        Intent intent = new Intent(this, BilibiliPlaylistActivity.class);
        intent.putExtra("bvid", entry.bvid);
        intent.putExtra("video_title", entry.title);
        intent.putExtra("owner_name", entry.owner);
        startActivity(intent);
    }

    private void confirmRemove(final BilibiliHistoryManager.Entry entry) {
        WatchPopup.confirm(this, "删除这条记录",
                entry.displayName(), "删除", true, () -> {
                    BilibiliHistoryManager.remove(this, entry.bvid);
                    renderHistory();
                });
    }

    private void confirmClear() {
        if (BilibiliHistoryManager.getAll(this).isEmpty()) {
            UiKit.toast(this, "历史已经是空的");
            return;
        }
        WatchPopup.confirm(this, "清空 B 站历史",
                "只清记录，不影响收藏与下载。", "清空", true, () -> {
                    BilibiliHistoryManager.clear(this);
                    renderHistory();
                    UiKit.toast(this, "已清空");
                });
    }
}
