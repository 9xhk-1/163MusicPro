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
 * B 站账号里的收藏夹列表（需要登录）。
 *
 * <p>2026-12-07 二次重构：标题居中单行 + 浮动返回，收藏夹行改成 {@link BilibiliUi#actionRow}
 * （文件夹图标 + 名称 + 「N 个视频」副标题 + 箭头），状态提示统一走
 * {@link BilibiliUi#statusLine}。</p>
 */
public class BilibiliCloudFavoritesActivity extends BaseWatchActivity {

    private TextView tvStatus;
    private TextView emptyView;
    private LinearLayout listContainer;
    private final List<BilibiliApiHelper.BilibiliFavoriteFolder> folders = new ArrayList<>();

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
        root.addView(BilibiliUi.titleRow(this, "云端收藏"));

        tvStatus = BilibiliUi.statusLine(this);
        root.addView(tvStatus);

        emptyView = BilibiliUi.emptyState(this, "暂无云端收藏夹");
        root.addView(emptyView);

        listContainer = BilibiliUi.listContainer(this);
        root.addView(listContainer);

        scrollView.addView(root);
        setContentView(scrollView);

        loadFolders();
    }

    private void loadFolders() {
        SharedPreferences prefs = getSharedPreferences("music163_settings", MODE_PRIVATE);
        String cookie = prefs.getString("bilibili_cookie", "");
        if (TextUtils.isEmpty(cookie) || !cookie.contains("SESSDATA")) {
            UiKit.toast(this, "请先登录B站");
            finish();
            return;
        }
        tvStatus.setVisibility(TextView.VISIBLE);
        tvStatus.setText("正在加载云端收藏夹…");
        emptyView.setVisibility(TextView.GONE);
        listContainer.removeAllViews();
        BilibiliApiHelper.getFavoriteFolders(cookie, new BilibiliApiHelper.FavoriteFoldersCallback() {
            @Override
            public void onResult(List<BilibiliApiHelper.BilibiliFavoriteFolder> result) {
                folders.clear();
                folders.addAll(result);
                tvStatus.setText("共 " + folders.size() + " 个收藏夹");
                renderFolders();
            }

            @Override
            public void onError(String message) {
                tvStatus.setText("加载失败：" + message);
                emptyView.setVisibility(TextView.VISIBLE);
                emptyView.setText("无法获取云端收藏夹");
            }
        });
    }

    private void renderFolders() {
        listContainer.removeAllViews();
        emptyView.setVisibility(folders.isEmpty() ? TextView.VISIBLE : TextView.GONE);
        emptyView.setText("暂无云端收藏夹");
        for (BilibiliApiHelper.BilibiliFavoriteFolder folder : folders) {
            listContainer.addView(BilibiliUi.actionRow(this,
                    R.drawable.ic_bookmark, folder.title,
                    folder.mediaCount + " 个视频",
                    () -> openFolder(folder)));
        }
    }

    private void openFolder(BilibiliApiHelper.BilibiliFavoriteFolder folder) {
        Intent intent = new Intent(this, BilibiliCloudFavoriteVideosActivity.class);
        intent.putExtra("media_id", folder.mediaId);
        intent.putExtra("folder_title", folder.title);
        startActivity(intent);
    }
}
