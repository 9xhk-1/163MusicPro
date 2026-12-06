package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.BilibiliApiHelper;
import com.qinghe.music163pro.manager.BilibiliFavoritesManager;
import com.qinghe.music163pro.model.BilibiliFavorite;
import com.qinghe.music163pro.model.Song;
import com.qinghe.music163pro.player.MusicPlayerManager;
import com.qinghe.music163pro.util.BilibiliUi;
import com.qinghe.music163pro.util.UiKit;

import java.util.ArrayList;
import java.util.List;

/**
 * 通过 BV 号打开 B 站视频：粘贴 BV 号 → 解析分 P → 取音频流播放。
 *
 * <p>2026-12-07 二次重构：</p>
 * <ul>
 *   <li>输入区从「直角输入框 + 主色平涂卡片」改成<b>一行</b>胶囊输入 + 胶囊「解析」按钮；</li>
 *   <li>解析结果的状态提示收成一行居中信息（原标题 + UP 主 + 集数挤在 TextView 里换行）；</li>
 *   <li>「全部播放 / 收藏BV号」两个按钮按主次分开：播放是主按钮，收藏是动作行（图标随状态切换）；</li>
 *   <li>分集行统一成 {@link BilibiliUi#videoRow}。</li>
 * </ul>
 */
public class BilibiliBvidActivity extends BaseWatchActivity {

    private EditText etBvid;
    private LinearLayout llPagesList;
    private TextView tvStatus;
    private TextView sectionLabel;
    private MaterialButton btnFetch;
    private LinearLayout favoriteRow;
    private BilibiliFavoritesManager favoritesManager;
    private final List<BilibiliApiHelper.BilibiliPage> fetchedPages = new ArrayList<>();
    private String currentBvid = "";
    private String currentTitle = "";
    private String currentOwner = "";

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
        root.addView(BilibiliUi.titleRow(this, "从BV号打开"));

        // ── 一行输入：胶囊输入框 + 胶囊「解析」按钮 ──
        etBvid = BilibiliUi.input(this, "BV1xxxxxxxxx", R.drawable.ic_video_library);
        btnFetch = BilibiliUi.primaryButton(this, "解析");
        root.addView(BilibiliUi.inputRow(this, etBvid, btnFetch));
        btnFetch.setOnClickListener(v -> fetchVideo());

        tvStatus = BilibiliUi.statusLine(this);
        root.addView(tvStatus);

        favoriteRow = BilibiliUi.actionRow(this, R.drawable.ic_favorite_border,
                "收藏这个视频", "加到本机收藏",
                () -> toggleFavoriteCurrentBvid());
        favoriteRow.setVisibility(TextView.GONE);
        root.addView(favoriteRow);

        sectionLabel = BilibiliUi.sectionLabel(this, "分集");
        sectionLabel.setVisibility(TextView.GONE);
        root.addView(sectionLabel);

        llPagesList = BilibiliUi.listContainer(this);
        root.addView(llPagesList);

        scrollView.addView(root);
        setContentView(scrollView);
    }

    private void fetchVideo() {
        String bvid = etBvid.getText().toString().trim();

        // Auto-prepend "BV" if not present
        if (!bvid.startsWith("BV") && !bvid.startsWith("bv")) {
            bvid = "BV" + bvid;
        }

        if (bvid.length() < 5) {
            UiKit.toast(this, "请输入有效的BV号");
            return;
        }

        btnFetch.setEnabled(false);
        tvStatus.setVisibility(TextView.VISIBLE);
        tvStatus.setText("正在解析视频…");
        favoriteRow.setVisibility(TextView.GONE);
        sectionLabel.setVisibility(TextView.GONE);
        llPagesList.removeAllViews();
        fetchedPages.clear();

        String cookie = getBilibiliCookie();
        final String finalBvid = bvid;

        BilibiliApiHelper.getVideoInfo(finalBvid, cookie, new BilibiliApiHelper.VideoInfoCallback() {
            @Override
            public void onResult(List<BilibiliApiHelper.BilibiliPage> pages) {
                btnFetch.setEnabled(true);
                if (pages.isEmpty()) {
                    tvStatus.setText("未找到视频分集");
                    return;
                }

                fetchedPages.clear();
                fetchedPages.addAll(pages);
                currentBvid = finalBvid;
                currentTitle = pages.get(0).videoTitle;
                currentOwner = pages.get(0).ownerName;
                updateFavoriteRow();
                favoriteRow.setVisibility(TextView.VISIBLE);
                sectionLabel.setVisibility(TextView.VISIBLE);

                tvStatus.setText(pages.size() + " 集 · 点任意一集开始播放");

                // 全部播放：主按钮放最上面（第一屏就能点到）
                MaterialButton btnPlayAll = BilibiliUi.primaryButton(
                        BilibiliBvidActivity.this, "全部播放 (" + pages.size() + "集)");
                BilibiliUi.gapAbove(BilibiliBvidActivity.this, btnPlayAll, 8);
                btnPlayAll.setOnClickListener(v -> playAll(0));
                llPagesList.addView(btnPlayAll);

                for (int i = 0; i < pages.size(); i++) {
                    BilibiliApiHelper.BilibiliPage page = pages.get(i);
                    final int index = i;
                    String name = TextUtils.isEmpty(page.part) ? page.videoTitle : page.part;
                    String meta = "P" + page.page + " · " + formatDuration(page.duration);
                    llPagesList.addView(BilibiliUi.videoRow(
                            BilibiliBvidActivity.this, name, meta, () -> playAll(index)));
                }
            }

            @Override
            public void onError(String message) {
                btnFetch.setEnabled(true);
                tvStatus.setText("解析失败：" + message);
            }
        });
    }

    private void playAll(int startIndex) {
        if (fetchedPages.isEmpty()) {
            return;
        }

        UiKit.toast(this, "正在获取音频...");

        // Convert all pages to Songs
        List<Song> songs = new ArrayList<>();
        for (BilibiliApiHelper.BilibiliPage page : fetchedPages) {
            Song song = new Song();
            song.setId(buildBilibiliSongId(page.bvid, page.cid));
            song.setName(TextUtils.isEmpty(page.part) ? page.videoTitle : page.part);
            song.setArtist(page.ownerName);
            song.setAlbum(page.videoTitle);
            song.setSource("bilibili");
            song.setBvid(page.bvid);
            song.setCid(page.cid);
            songs.add(song);
        }

        MusicPlayerManager playerManager = MusicPlayerManager.getInstance();
        playerManager.setPlaylist(songs, startIndex);

        BilibiliApiHelper.BilibiliPage startPage = fetchedPages.get(startIndex);
        String cookie = getBilibiliCookie();

        BilibiliApiHelper.getAudioStreamUrl(startPage.bvid, startPage.cid, cookie,
                new BilibiliApiHelper.AudioStreamCallback() {
                    @Override
                    public void onResult(String audioUrl) {
                        Song currentSong = songs.get(startIndex);
                        currentSong.setUrl(audioUrl);
                        playerManager.playCurrent();

                        Intent intent = new Intent(BilibiliBvidActivity.this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onError(String message) {
                        UiKit.toast(BilibiliBvidActivity.this, "获取音频失败: " + message);
                    }
                });
    }

    private String getBilibiliCookie() {
        SharedPreferences prefs = getSharedPreferences("music163_settings", MODE_PRIVATE);
        return prefs.getString("bilibili_cookie", "");
    }

    private void updateFavoriteRow() {
        if (favoriteRow == null) {
            return;
        }
        boolean favorite = !TextUtils.isEmpty(currentBvid)
                && favoritesManager.isFavorite(currentBvid);
        BilibiliUi.setRowIcon(favoriteRow,
                favorite ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        BilibiliUi.setRowTitle(favoriteRow,
                favorite ? "已收藏" : "收藏这个视频");
    }

    private void toggleFavoriteCurrentBvid() {
        if (TextUtils.isEmpty(currentBvid)) {
            return;
        }
        if (favoritesManager.isFavorite(currentBvid)) {
            favoritesManager.removeFavorite(currentBvid);
            UiKit.toast(this, "已取消收藏 BV 号");
        } else {
            favoritesManager.addFavorite(new BilibiliFavorite(currentBvid, currentTitle, currentOwner));
            UiKit.toast(this, "已收藏 BV 号");
        }
        updateFavoriteRow();
    }

    private String formatDuration(int seconds) {
        int min = seconds / 60;
        int sec = seconds % 60;
        return String.format("%d:%02d", min, sec);
    }

    private long buildBilibiliSongId(String bvid, long cid) {
        long mixed = ((((long) (bvid != null ? bvid.hashCode() : 0)) & 0xFFFFFFFFL) << 32)
                ^ (cid & 0xFFFFFFFFL);
        return -Math.abs(mixed == 0 ? cid + 1 : mixed);
    }
}
