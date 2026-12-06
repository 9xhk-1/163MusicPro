package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.BilibiliApiHelper;
import com.qinghe.music163pro.util.BilibiliUi;
import com.qinghe.music163pro.util.UiKit;

import java.util.ArrayList;
import java.util.List;

/**
 * 某个云端收藏夹里的视频列表（需要登录）。
 *
 * <p>2026-12-07 二次重构：标题居中单行 + 浮动返回，视频行统一成
 * {@link BilibiliUi#videoRow}（原来是一块平涂卡片里塞三行字，没有按下反馈也没有播放标记）。</p>
 */
public class BilibiliCloudFavoriteVideosActivity extends BaseWatchActivity {

    private long mediaId;
    private String folderTitle;
    private TextView tvStatus;
    private TextView emptyView;
    private LinearLayout listContainer;
    private final List<BilibiliApiHelper.BilibiliSearchVideo> videos = new ArrayList<>();

    @Override
    protected boolean shouldShowBackButton() {
        // 圆屏：返回箭头内联进标题栏（浮动按钮会落在圆外）；方屏仍用全局浮动按钮
        return !com.qinghe.music163pro.util.BilibiliUi.useInlineBack(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mediaId = getIntent().getLongExtra("media_id", 0);
        folderTitle = getIntent().getStringExtra("folder_title");

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scrollView.setFillViewport(true);

        LinearLayout root = BilibiliUi.page(this);
        root.addView(BilibiliUi.titleRow(this,
                TextUtils.isEmpty(folderTitle) ? "收藏夹视频" : folderTitle));

        tvStatus = BilibiliUi.statusLine(this);
        root.addView(tvStatus);

        emptyView = BilibiliUi.emptyState(this, "收藏夹里还没有视频");
        root.addView(emptyView);

        listContainer = BilibiliUi.listContainer(this);
        root.addView(listContainer);

        scrollView.addView(root);
        setContentView(scrollView);

        loadVideos();
    }

    private void loadVideos() {
        SharedPreferences prefs = getSharedPreferences("music163_settings", MODE_PRIVATE);
        String cookie = prefs.getString("bilibili_cookie", "");
        if (TextUtils.isEmpty(cookie) || !cookie.contains("SESSDATA")) {
            UiKit.toast(this, "请先登录B站");
            finish();
            return;
        }
        tvStatus.setVisibility(TextView.VISIBLE);
        tvStatus.setText("正在加载收藏夹视频…");
        emptyView.setVisibility(TextView.GONE);
        listContainer.removeAllViews();
        BilibiliApiHelper.getFavoriteFolderVideos(mediaId, cookie,
                new BilibiliApiHelper.FavoriteFolderVideosCallback() {
                    @Override
                    public void onResult(String actualFolderTitle,
                                        List<BilibiliApiHelper.BilibiliSearchVideo> result) {
                        if (!TextUtils.isEmpty(actualFolderTitle)) {
                            folderTitle = actualFolderTitle;
                        }
                        videos.clear();
                        videos.addAll(result);
                        tvStatus.setText((TextUtils.isEmpty(folderTitle) ? "收藏夹" : folderTitle)
                                + " · " + videos.size() + " 个视频");
                        renderVideos();
                    }

                    @Override
                    public void onError(String message) {
                        tvStatus.setText("加载失败：" + message);
                        emptyView.setVisibility(TextView.VISIBLE);
                        emptyView.setText("无法获取收藏夹视频");
                    }
                });
    }

    private void renderVideos() {
        listContainer.removeAllViews();
        emptyView.setVisibility(videos.isEmpty() ? TextView.VISIBLE : TextView.GONE);
        emptyView.setText("收藏夹里还没有视频");
        for (BilibiliApiHelper.BilibiliSearchVideo video : videos) {
            String meta = video.bvid
                    + (TextUtils.isEmpty(video.ownerName) ? "" : " · " + video.ownerName)
                    + " · " + formatDuration(video.duration);
            listContainer.addView(BilibiliUi.videoRow(this, video.title, meta,
                    () -> openVideo(video)));
        }
    }

    private void openVideo(BilibiliApiHelper.BilibiliSearchVideo video) {
        Intent intent = new Intent(this, BilibiliPlaylistActivity.class);
        intent.putExtra("bvid", video.bvid);
        intent.putExtra("video_title", video.title);
        intent.putExtra("owner_name", video.ownerName);
        startActivity(intent);
    }

    private String formatDuration(int seconds) {
        int min = seconds / 60;
        int sec = seconds % 60;
        return String.format("%d:%02d", min, sec);
    }
}
