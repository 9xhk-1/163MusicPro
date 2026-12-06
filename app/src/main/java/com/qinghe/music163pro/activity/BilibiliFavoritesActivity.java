package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.manager.BilibiliFavoritesManager;
import com.qinghe.music163pro.model.BilibiliFavorite;
import com.qinghe.music163pro.util.BilibiliUi;
import com.qinghe.music163pro.util.WatchPopup;

import java.util.List;

/**
 * 「听bilibili」本机收藏的 BV 号。
 *
 * <p>2026-12-07 二次重构：标题改居中单行（浮动返回），列表行统一成 {@link BilibiliUi#videoRow}，
 * 长按取消收藏（原来只能回到视频页再取消）。</p>
 */
public class BilibiliFavoritesActivity extends BaseWatchActivity {

    private BilibiliFavoritesManager favoritesManager;
    private LinearLayout listContainer;
    private TextView emptyView;
    private TextView sectionLabel;

    /** 2026-12-07：改用全局浮动返回按钮，标题居中。 */
    @Override
    protected boolean shouldShowBackButton() {
        // 圆屏：返回箭头内联进标题栏（浮动按钮会落在圆外）；方屏仍用全局浮动按钮
        return !com.qinghe.music163pro.util.BilibiliUi.useInlineBack(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        favoritesManager = new BilibiliFavoritesManager(this);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scrollView.setFillViewport(true);

        LinearLayout root = BilibiliUi.page(this);
        root.addView(BilibiliUi.titleRow(this, "B站收藏"));

        sectionLabel = BilibiliUi.sectionLabel(this, "本机收藏 · 长按取消");
        sectionLabel.setVisibility(TextView.GONE);
        root.addView(sectionLabel);

        emptyView = BilibiliUi.emptyState(this, "还没有收藏的 BV 号\n在视频页点右上角的收藏");
        root.addView(emptyView);

        listContainer = BilibiliUi.listContainer(this);
        root.addView(listContainer);

        scrollView.addView(root);
        setContentView(scrollView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderFavorites();
    }

    private void renderFavorites() {
        if (listContainer == null) {
            return;
        }
        listContainer.removeAllViews();
        List<BilibiliFavorite> favorites = favoritesManager.getFavorites();
        boolean empty = favorites.isEmpty();
        emptyView.setVisibility(empty ? TextView.VISIBLE : TextView.GONE);
        sectionLabel.setVisibility(empty ? TextView.GONE : TextView.VISIBLE);
        for (BilibiliFavorite favorite : favorites) {
            String title = TextUtils.isEmpty(favorite.getTitle())
                    ? favorite.getBvid() : favorite.getTitle();
            String meta = TextUtils.isEmpty(favorite.getOwner())
                    ? favorite.getBvid()
                    : favorite.getBvid() + " · " + favorite.getOwner();
            LinearLayout row = BilibiliUi.videoRow(this, title, meta,
                    () -> openVideo(favorite));
            row.setOnLongClickListener(v -> {
                confirmRemove(favorite);
                return true;
            });
            listContainer.addView(row);
        }
    }

    private void openVideo(BilibiliFavorite favorite) {
        Intent intent = new Intent(this, BilibiliPlaylistActivity.class);
        intent.putExtra("bvid", favorite.getBvid());
        intent.putExtra("video_title", favorite.getTitle());
        intent.putExtra("owner_name", favorite.getOwner());
        startActivity(intent);
    }

    private void confirmRemove(BilibiliFavorite favorite) {
        String name = TextUtils.isEmpty(favorite.getTitle())
                ? favorite.getBvid() : favorite.getTitle();
        WatchPopup.confirm(this, "取消收藏", name, "取消收藏", true, () -> {
            favoritesManager.removeFavorite(favorite.getBvid());
            renderFavorites();
            com.qinghe.music163pro.util.UiKit.toast(this, "已取消收藏");
        });
    }
}
