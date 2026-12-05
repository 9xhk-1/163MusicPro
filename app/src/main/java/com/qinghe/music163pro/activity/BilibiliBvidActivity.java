package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;
import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.BilibiliApiHelper;
import com.qinghe.music163pro.manager.BilibiliFavoritesManager;
import com.qinghe.music163pro.model.BilibiliFavorite;
import com.qinghe.music163pro.model.Song;
import com.qinghe.music163pro.player.MusicPlayerManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Activity for opening Bilibili video by BV ID.
 * User inputs BV ID, app fetches video info, shows pages, adds to playlist.
 */
public class BilibiliBvidActivity extends BaseWatchActivity {

    private EditText etBvid;
    private LinearLayout llPagesList;
    private TextView tvStatus;
    private MaterialButton btnFetch;
    private MaterialButton btnFavorite;
    private BilibiliFavoritesManager favoritesManager;
    private final List<BilibiliApiHelper.BilibiliPage> fetchedPages = new ArrayList<>();
    private String currentBvid = "";
    private String currentTitle = "";
    private String currentOwner = "";

    /**
     * 页面标题栏里已经有返回控件，不再叠加左上角浮动返回按钮，避免出现两个返回入口。
     */
    @Override
    protected boolean shouldShowBackButton() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        favoritesManager = new BilibiliFavoritesManager(this);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scrollView.setFillViewport(true);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(px(10), px(8), px(10), px(10));

        container.addView(createTitleBar());

        LinearLayout inputCard = new LinearLayout(this);
        inputCard.setOrientation(LinearLayout.VERTICAL);
        inputCard.setBackground(com.qinghe.music163pro.util.UiKit.roundedFill(inputCard.getContext(), com.qinghe.music163pro.util.ThemeManager.surfaceContainerHigh(this)));
        inputCard.setPadding(px(10), px(10), px(10), px(10));
        container.addView(inputCard);

        TextView tvLabel = new TextView(this);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tvLabel.setText("输入BV号");
        tvLabel.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this));
        tvLabel.setTextSize(11);
        tvLabel.setPadding(0, 0, 0, px(4));
        inputCard.addView(tvLabel);

        etBvid = new EditText(this);
        etBvid.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(44)));
        etBvid.setBackground(com.qinghe.music163pro.util.UiKit.roundedFill(etBvid.getContext(), com.qinghe.music163pro.util.ThemeManager.surfaceContainerHigh(this)));
        etBvid.setHint("BV1xxxxxxxxx");
        etBvid.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        etBvid.setHintTextColor(getResources().getColor(R.color.text_disabled));
        etBvid.setTextSize(12);
        etBvid.setInputType(InputType.TYPE_CLASS_TEXT);
        etBvid.setPadding(px(8), px(4), px(8), px(4));
        etBvid.setSingleLine(true);
        inputCard.addView(etBvid);

        btnFetch = createWatchButton("解析视频", false);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.topMargin = px(8);
        btnFetch.setLayoutParams(btnParams);
        btnFetch.setOnClickListener(v -> fetchVideo());
        inputCard.addView(btnFetch);

        tvStatus = new TextView(this);
        tvStatus.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tvStatus.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this));
        tvStatus.setTextSize(11);
        tvStatus.setPadding(0, px(8), 0, px(4));
        tvStatus.setVisibility(View.GONE);
        container.addView(tvStatus);

        btnFavorite = createWatchButton("收藏BV号", true);
        btnFavorite.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) btnFavorite.getLayoutParams()).topMargin = px(4);
        btnFavorite.setVisibility(View.GONE);
        btnFavorite.setOnClickListener(v -> toggleFavoriteCurrentBvid());
        container.addView(btnFavorite);

        llPagesList = new LinearLayout(this);
        llPagesList.setOrientation(LinearLayout.VERTICAL);
        llPagesList.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(llPagesList);

        scrollView.addView(container);
        setContentView(scrollView);
    }

    private void fetchVideo() {
        String bvid = etBvid.getText().toString().trim();

        // Auto-prepend "BV" if not present
        if (!bvid.startsWith("BV") && !bvid.startsWith("bv")) {
            bvid = "BV" + bvid;
        }

        if (bvid.length() < 5) {
            com.qinghe.music163pro.util.UiKit.toast(this, "请输入有效的BV号");
            return;
        }

        btnFetch.setEnabled(false);
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setText("正在解析视频...");
        btnFavorite.setVisibility(View.GONE);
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

                tvStatus.setText(currentTitle + " - " + currentOwner + "\n共" + pages.size() + "集");

                MaterialButton btnPlayAll = createWatchButton("全部播放 (" + pages.size() + "集)", true);
                LinearLayout.LayoutParams playAllParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                playAllParams.topMargin = px(4);
                btnPlayAll.setLayoutParams(playAllParams);
                btnPlayAll.setOnClickListener(v -> playAll(0));
                llPagesList.addView(btnPlayAll);

                updateFavoriteButton();
                btnFavorite.setVisibility(View.VISIBLE);

                for (int i = 0; i < pages.size(); i++) {
                    BilibiliApiHelper.BilibiliPage page = pages.get(i);
                    final int index = i;

                    LinearLayout row = new LinearLayout(BilibiliBvidActivity.this);
                    LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rowParams.topMargin = px(6);
                    row.setLayoutParams(rowParams);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(px(12), px(10), px(12), px(10));
                    row.setClickable(true);
                    row.setFocusable(true);
                    row.setBackground(com.qinghe.music163pro.util.UiKit.roundedFill(row.getContext(), com.qinghe.music163pro.util.ThemeManager.surfaceContainerHigh(BilibiliBvidActivity.this)));
                    row.setOnClickListener(v -> playAll(index));

                    TextView tvNum = new TextView(BilibiliBvidActivity.this);
                    tvNum.setLayoutParams(new LinearLayout.LayoutParams(
                            px(24),
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                    tvNum.setText(String.valueOf(page.page));
                    tvNum.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(BilibiliBvidActivity.this));
                    tvNum.setTextSize(11);
                    tvNum.setGravity(Gravity.CENTER);
                    row.addView(tvNum);

                    LinearLayout infoCol = new LinearLayout(BilibiliBvidActivity.this);
                    infoCol.setOrientation(LinearLayout.VERTICAL);
                    infoCol.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView tvPart = new TextView(BilibiliBvidActivity.this);
                    tvPart.setText(page.part.isEmpty() ? page.videoTitle : page.part);
                    tvPart.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(BilibiliBvidActivity.this));
                    tvPart.setTextSize(13);
                    tvPart.setSingleLine(true);
                    tvPart.setEllipsize(TextUtils.TruncateAt.END);
                    infoCol.addView(tvPart);

                    TextView tvDur = new TextView(BilibiliBvidActivity.this);
                    tvDur.setText(formatDuration(page.duration) + " · " + currentBvid);
                    tvDur.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(BilibiliBvidActivity.this));
                    tvDur.setTextSize(11);
                    infoCol.addView(tvDur);

                    row.addView(infoCol);
                    llPagesList.addView(row);
                }
            }

            @Override
            public void onError(String message) {
                btnFetch.setEnabled(true);
                tvStatus.setText("解析失败: " + message);
            }
        });
    }

    private void playAll(int startIndex) {
        if (fetchedPages.isEmpty()) return;

        com.qinghe.music163pro.util.UiKit.toast(this, "正在获取音频...");

        // Convert all pages to Songs
        List<Song> songs = new ArrayList<>();
        for (BilibiliApiHelper.BilibiliPage page : fetchedPages) {
            Song song = new Song();
            song.setId(buildBilibiliSongId(page.bvid, page.cid));
            song.setName(page.part.isEmpty() ? page.videoTitle : page.part);
            song.setArtist(page.ownerName);
            song.setAlbum(page.videoTitle);
            song.setSource("bilibili");
            song.setBvid(page.bvid);
            song.setCid(page.cid);
            songs.add(song);
        }

        // Set playlist and start playing
        MusicPlayerManager playerManager = MusicPlayerManager.getInstance();
        playerManager.setPlaylist(songs, startIndex);

        // Fetch audio URL for the first song, then start playing
        BilibiliApiHelper.BilibiliPage startPage = fetchedPages.get(startIndex);
        String cookie = getBilibiliCookie();

        BilibiliApiHelper.getAudioStreamUrl(startPage.bvid, startPage.cid, cookie,
                new BilibiliApiHelper.AudioStreamCallback() {
                    @Override
                    public void onResult(String audioUrl) {
                        Song currentSong = songs.get(startIndex);
                        currentSong.setUrl(audioUrl);
                        playerManager.playCurrent();

                        // Navigate back to main activity
                        Intent intent = new Intent(BilibiliBvidActivity.this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onError(String message) {
                        com.qinghe.music163pro.util.UiKit.toast(BilibiliBvidActivity.this, "获取音频失败: " + message);
                    }
                });
    }

    private String getBilibiliCookie() {
        SharedPreferences prefs = getSharedPreferences("music163_settings", MODE_PRIVATE);
        return prefs.getString("bilibili_cookie", "");
    }

    private LinearLayout createTitleBar() {
        LinearLayout bar = new LinearLayout(this);
        // 2026-11-28：标题栏高度用统一入口撑到浮动返回按钮的占位，
        // 否则列表第一行会被按钮压住（手算 max() 会算矮）
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        insetTitleBar(bar);
        // 2026-11-28：标题栏直接给固定高度 —— 浮动返回按钮实测占 y=8~88，
        // 用 applyTitleBarTopInset 会被「可收起标题栏」逻辑再压回一行高。
        ViewGroup.LayoutParams barLp = bar.getLayoutParams();
        barLp.height = px(80);
        bar.setLayoutParams(barLp);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        ImageView back = new ImageView(this);
        back.setLayoutParams(new LinearLayout.LayoutParams(px(30), px(30)));
        back.setPadding(px(5), px(5), px(5), px(5));
        back.setImageResource(R.drawable.ic_arrow_back);
        back.setColorFilter(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        back.setOnClickListener(v -> finish());
        bar.addView(back);

        TextView title = new TextView(this);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(titleParams);
        title.setGravity(Gravity.CENTER);
        title.setText("从BV号打开");
        title.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        bar.addView(title);

        ImageView placeholder = new ImageView(this);
        placeholder.setLayoutParams(new LinearLayout.LayoutParams(px(30), px(30)));
        bar.addView(placeholder);
        return bar;
    }

    private void updateFavoriteButton() {
        boolean favorite = !TextUtils.isEmpty(currentBvid) && favoritesManager.isFavorite(currentBvid);
        btnFavorite.setText(favorite ? "取消收藏BV号" : "收藏BV号");
    }

    private void toggleFavoriteCurrentBvid() {
        if (TextUtils.isEmpty(currentBvid)) {
            return;
        }
        if (favoritesManager.isFavorite(currentBvid)) {
            favoritesManager.removeFavorite(currentBvid);
            com.qinghe.music163pro.util.UiKit.toast(this, "已取消收藏BV号");
        } else {
            favoritesManager.addFavorite(new BilibiliFavorite(currentBvid, currentTitle, currentOwner));
            com.qinghe.music163pro.util.UiKit.toast(this, "已收藏BV号");
        }
        updateFavoriteButton();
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
