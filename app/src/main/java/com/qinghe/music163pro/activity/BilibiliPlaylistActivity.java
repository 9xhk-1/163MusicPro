package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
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
 * 一个 BV 号的「分 P 列表」—— 从搜索 / 收藏 / 历史 / BV 号打开都落到这里。
 *
 * <p>2026-12-07 二次重构：</p>
 * <ul>
 *   <li>标题栏里的收藏图标挪到正文做成动作行 —— 30dp 的图标挤在 80px 高栏里，
 *       既点不准、也看不出当前是否已收藏；现在整行可点、文案随状态在
 *       「收藏这个 BV 号 / 已收藏」之间切换；</li>
 *   <li>「全部播放」「复制视频链接」从两个裸按钮改成「主按钮 + 动作行」的组合，
 *       破坏性/次要操作不再和主操作长得一样；</li>
 *   <li>分集行改成 {@link BilibiliUi#videoRow} 的高亮版：正在播的那一集播放标记反白、
 *       标题取主色、卡片底叠一层主色，扫一眼就知道放到第几集了。</li>
 * </ul>
 */
public class BilibiliPlaylistActivity extends BaseWatchActivity {

    private String bvid;
    private String videoTitle;
    private String ownerName;

    private TextView tvStatus;
    private LinearLayout favoriteRow;
    private LinearLayout listContainer;
    private MaterialButton btnPlayAll;

    private final List<BilibiliApiHelper.BilibiliPage> fetchedPages = new ArrayList<>();
    private BilibiliFavoritesManager favoritesManager;

    @Override
    protected boolean shouldShowBackButton() {
        // 圆屏：返回箭头内联进标题栏（浮动按钮会落在圆外）；方屏仍用全局浮动按钮
        return !com.qinghe.music163pro.util.BilibiliUi.useInlineBack(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        favoritesManager = new BilibiliFavoritesManager(this);
        bvid = getIntent().getStringExtra("bvid");
        videoTitle = getIntent().getStringExtra("video_title");
        ownerName = getIntent().getStringExtra("owner_name");

        // 打开即记录历史：本页是 BV 号的统一入口（从BV号打开 / 搜索 / 收藏 / 播放列表都到这里），
        // 所以记在这里覆盖面最全 —— 用户要的正是「所有打开过的 BV 号」。
        com.qinghe.music163pro.manager.BilibiliHistoryManager
                .record(this, bvid, videoTitle, ownerName);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scrollView.setFillViewport(true);

        LinearLayout root = BilibiliUi.page(this);
        root.addView(BilibiliUi.titleRow(this,
                TextUtils.isEmpty(videoTitle) ? "BV视频列表" : videoTitle));

        // 收藏（整行可点，文案随状态变化）
        favoriteRow = BilibiliUi.actionRow(this, R.drawable.ic_favorite_border,
                "收藏这个视频", "加到本机收藏",
                () -> toggleFavorite());
        root.addView(favoriteRow);

        // 复制分享链接（不是播放直链）
        root.addView(BilibiliUi.actionRow(this, R.drawable.ic_link,
                "复制视频链接", "分享页地址",
                () -> copyVideoLink()));

        btnPlayAll = BilibiliUi.primaryButton(this, "全部播放");
        BilibiliUi.gapAbove(this, btnPlayAll, 8);
        btnPlayAll.setEnabled(false);
        btnPlayAll.setOnClickListener(v -> playIndex(0));
        root.addView(btnPlayAll);

        tvStatus = BilibiliUi.statusLine(this);
        root.addView(tvStatus);

        root.addView(BilibiliUi.sectionLabel(this, "分集"));

        listContainer = BilibiliUi.listContainer(this);
        root.addView(listContainer);

        scrollView.addView(root);
        setContentView(scrollView);

        updateFavoriteRow();
        loadPages();
    }

    private String safeBvid() {
        return TextUtils.isEmpty(bvid) ? "" : bvid;
    }

    private void loadPages() {
        if (TextUtils.isEmpty(bvid)) {
            tvStatus.setVisibility(TextView.VISIBLE);
            tvStatus.setText("缺少 BV 号");
            return;
        }
        tvStatus.setVisibility(TextView.VISIBLE);
        tvStatus.setText("正在加载视频列表…");
        btnPlayAll.setEnabled(false);
        listContainer.removeAllViews();
        String cookie = getSharedPreferences("music163_settings", MODE_PRIVATE)
                .getString("bilibili_cookie", "");
        BilibiliApiHelper.getVideoInfo(bvid, cookie, new BilibiliApiHelper.VideoInfoCallback() {
            @Override
            public void onResult(List<BilibiliApiHelper.BilibiliPage> pages) {
                fetchedPages.clear();
                fetchedPages.addAll(pages);
                if (pages.isEmpty()) {
                    tvStatus.setText("没有可播放分集");
                    return;
                }
                videoTitle = pages.get(0).videoTitle;
                ownerName = pages.get(0).ownerName;
                StringBuilder sb = new StringBuilder(safeBvid());
                if (!TextUtils.isEmpty(ownerName)) {
                    sb.append(" · ").append(ownerName);
                }
                sb.append(" · 共 ").append(pages.size()).append(" 集");
                tvStatus.setText(sb.toString());
                btnPlayAll.setText("全部播放 (" + pages.size() + "集)");
                btnPlayAll.setEnabled(true);
                updateFavoriteRow();
                renderPageList();
            }

            @Override
            public void onError(String message) {
                tvStatus.setText("加载失败：" + message);
            }
        });
    }

    private void renderPageList() {
        listContainer.removeAllViews();
        int currentIndex = findCurrentIndexInPlayer();
        for (int i = 0; i < fetchedPages.size(); i++) {
            BilibiliApiHelper.BilibiliPage page = fetchedPages.get(i);
            final int index = i;
            String name = TextUtils.isEmpty(page.part) ? page.videoTitle : page.part;
            String meta = "P" + page.page + " · " + formatDuration(page.duration)
                    + (i == currentIndex ? " · 正在播放" : "");
            listContainer.addView(BilibiliUi.videoRow(this, name, meta,
                    i == currentIndex, () -> playIndex(index)));
        }
    }

    private int findCurrentIndexInPlayer() {
        Song currentSong = MusicPlayerManager.getInstance().getCurrentSong();
        if (currentSong == null || !currentSong.isBilibili()
                || !bvid.equalsIgnoreCase(currentSong.getBvid())) {
            return -1;
        }
        return MusicPlayerManager.getInstance().getCurrentIndex();
    }

    private void playIndex(int index) {
        if (index < 0 || index >= fetchedPages.size()) {
            return;
        }
        MusicPlayerManager playerManager = MusicPlayerManager.getInstance();
        if (canUseCurrentPlaylist()) {
            playerManager.playFromCurrentPlaylist(index);
            finishToPlayer();
            return;
        }

        UiKit.toast(this, "正在获取音频...");
        List<Song> songs = buildSongsFromPages(fetchedPages);
        playerManager.setPlaylist(songs, index);
        BilibiliApiHelper.BilibiliPage page = fetchedPages.get(index);
        String cookie = getSharedPreferences("music163_settings", MODE_PRIVATE)
                .getString("bilibili_cookie", "");
        BilibiliApiHelper.getAudioStreamUrl(page.bvid, page.cid, cookie,
                new BilibiliApiHelper.AudioStreamCallback() {
                    @Override
                    public void onResult(String audioUrl) {
                        songs.get(index).setUrl(audioUrl);
                        playerManager.playCurrent();
                        finishToPlayer();
                    }

                    @Override
                    public void onError(String message) {
                        UiKit.toast(BilibiliPlaylistActivity.this, "获取音频失败: " + message);
                    }
                });
    }

    private boolean canUseCurrentPlaylist() {
        List<Song> playlist = MusicPlayerManager.getInstance().getPlaylist();
        if (playlist == null || playlist.size() != fetchedPages.size() || playlist.isEmpty()) {
            return false;
        }
        for (Song song : playlist) {
            if (!song.isBilibili() || !bvid.equalsIgnoreCase(song.getBvid())) {
                return false;
            }
        }
        return true;
    }

    private List<Song> buildSongsFromPages(List<BilibiliApiHelper.BilibiliPage> pages) {
        List<Song> songs = new ArrayList<>();
        for (BilibiliApiHelper.BilibiliPage page : pages) {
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
        return songs;
    }

    private void finishToPlayer() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void toggleFavorite() {
        if (TextUtils.isEmpty(bvid)) {
            return;
        }
        if (favoritesManager.isFavorite(bvid)) {
            favoritesManager.removeFavorite(bvid);
            UiKit.toast(this, "已取消收藏 BV 号");
        } else {
            favoritesManager.addFavorite(new BilibiliFavorite(bvid, videoTitle, ownerName));
            UiKit.toast(this, "已收藏 BV 号");
        }
        updateFavoriteRow();
    }

    private void updateFavoriteRow() {
        if (favoriteRow == null) {
            return;
        }
        boolean favorite = !TextUtils.isEmpty(bvid) && favoritesManager.isFavorite(bvid);
        BilibiliUi.setRowIcon(favoriteRow,
                favorite ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        BilibiliUi.setRowTitle(favoriteRow,
                favorite ? "已收藏" : "收藏这个视频");
    }

    private String formatDuration(int seconds) {
        int min = seconds / 60;
        int sec = seconds % 60;
        return String.format("%d:%02d", min, sec);
    }

    /**
     * 复制视频分享链接。
     *
     * <p>注意是<b>分享页地址</b>（{@code https://www.bilibili.com/video/{bvid}}），
     * 不是播放直链 —— 直链有时效性而且没法分享给别人。</p>
     */
    private void copyVideoLink() {
        if (TextUtils.isEmpty(bvid)) {
            UiKit.toast(this, "还没有视频链接可复制");
            return;
        }
        String link = "https://www.bilibili.com/video/" + bvid;
        android.content.ClipboardManager cm =
                (android.content.ClipboardManager) getSystemService(
                        android.content.Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            UiKit.toast(this, "剪贴板不可用");
            return;
        }
        cm.setPrimaryClip(android.content.ClipData.newPlainText("bilibili", link));
        UiKit.toast(this, "已复制：" + link);
    }

    private long buildBilibiliSongId(String bvid, long cid) {
        long mixed = ((((long) (bvid != null ? bvid.hashCode() : 0)) & 0xFFFFFFFFL) << 32)
                ^ (cid & 0xFFFFFFFFL);
        return -Math.abs(mixed == 0 ? cid + 1 : mixed);
    }
}
