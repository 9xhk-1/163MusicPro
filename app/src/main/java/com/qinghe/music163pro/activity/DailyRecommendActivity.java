package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.MusicApiHelper;
import com.qinghe.music163pro.model.Song;
import com.qinghe.music163pro.player.MusicPlayerManager;
import com.qinghe.music163pro.util.NetworkImageLoader;

import java.util.ArrayList;
import java.util.List;

/**
 * Daily recommend songs screen.
 */
public class DailyRecommendActivity extends BaseWatchActivity {

    private static final int REQUEST_DAILY_HISTORY = 0x52;

    private final List<Song> songs = new ArrayList<>();
    private ArrayAdapter<Song> adapter;
    private TextView tvStatus;
    private ListView listView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_daily_recommend);

        // 标题栏要撑到浮动返回按钮的占位高度，否则按钮会压住列表第一行的封面
        com.qinghe.music163pro.util.WatchBackButton.applyTitleBarInset(
                this, findViewById(R.id.tv_title));
        // 2026-12-07：标题在「返回按钮 ↔ 右上角 ☰」之间居中
        View titleBar = findViewById(R.id.layout_daily_title_bar);
        TextView tvTitle = findViewById(R.id.tv_title);
        if (titleBar != null && tvTitle != null) {
            com.qinghe.music163pro.util.WatchBackButton.centerTitleBetweenActions(
                    this, titleBar, tvTitle, dpToPx(30));
        }
        View btnMenu = findViewById(R.id.btn_daily_menu);
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> showDailyMenu());
        }

        tvStatus = findViewById(R.id.tv_status);
        listView = findViewById(R.id.lv_daily_songs);

        adapter = new ArrayAdapter<Song>(this, R.layout.item_song, R.id.tv_item_name, songs) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                Song song = getItem(position);
                if (song != null) {
                    TextView tvName = view.findViewById(R.id.tv_item_name);
                    TextView tvArtist = view.findViewById(R.id.tv_item_artist);
                    ImageView ivCover = view.findViewById(R.id.iv_cover);
                    tvName.setText((position + 1) + ". " + song.getDisplayName());
                    tvArtist.setText(song.getArtist());
                    // VIP 标识（与搜索页一致）
                    View vipBadge = view.findViewById(R.id.tv_vip_badge);
                    if (vipBadge != null) {
                        vipBadge.setVisibility(song.isVip() ? View.VISIBLE : View.GONE);
                    }
                    if (ivCover != null) {
                        NetworkImageLoader.load(ivCover, song.getCoverUrl());
                    }
                }
                return view;
            }
        };
        listView.setAdapter(adapter);
        NetworkImageLoader.attachListViewOptimization(listView, adapter, position ->
                position >= 0 && position < songs.size()
                        ? songs.get(position).getCoverUrl() : null);
        listView.setOnItemClickListener((parent, view, position, id) -> playFromDailyRecommend(position));

        loadDailyRecommend();
    }

    private void loadDailyRecommend() {
        String cookie = MusicPlayerManager.getInstance().getCookie();
        if (cookie == null || cookie.isEmpty() || !cookie.contains("MUSIC_U")) {
            tvStatus.setText("请先登录");
            listView.setVisibility(View.GONE);
            return;
        }
        tvStatus.setText("正在加载...");
        MusicApiHelper.getDailyRecommendSongs(cookie, new MusicApiHelper.SearchCallback() {
            @Override
            public void onResult(List<Song> result) {
                songs.clear();
                songs.addAll(result);
                adapter.notifyDataSetChanged();
                tvStatus.setText(result.isEmpty() ? "暂无推荐歌曲" : result.size() + " 首歌曲");
                listView.setVisibility(result.isEmpty() ? View.GONE : View.VISIBLE);
                // 2026-12-07：成功加载当天日推后存一份快照，供「浏览历史日推」回看
                if (!result.isEmpty()) {
                    com.qinghe.music163pro.util.DailyRecommendHistory.save(
                            com.qinghe.music163pro.util.DailyRecommendHistory.today(), result);
                }
            }

            @Override
            public void onError(String message) {
                tvStatus.setText("加载失败: " + message);
                listView.setVisibility(View.GONE);
            }
        });
    }

    /** 右上角 ☰：只放一项「浏览历史日推」，点开跳到日期选择页（不让日期铺满菜单）。 */
    private void showDailyMenu() {
        com.qinghe.music163pro.util.WatchMenuDialog.show(this, "每日推荐",
                new String[]{"浏览历史日推"}, which -> {
                    if (which != 0) {
                        return;
                    }
                    if (com.qinghe.music163pro.util.DailyRecommendHistory.listDates().isEmpty()) {
                        com.qinghe.music163pro.util.UiKit.toast(this, "暂无历史记录");
                        return;
                    }
                    startActivityForResult(
                            new Intent(this, DailyHistoryActivity.class), REQUEST_DAILY_HISTORY);
                });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_DAILY_HISTORY || resultCode != RESULT_OK || data == null) {
            return;
        }
        String date = data.getStringExtra(DailyHistoryActivity.EXTRA_RESULT_DATE);
        if (date != null && !date.isEmpty()) {
            loadHistoryDate(date);
        }
    }

    /** 加载指定日期的历史日推快照（不覆盖当天缓存）。 */
    private void loadHistoryDate(String date) {
        List<Song> history = com.qinghe.music163pro.util.DailyRecommendHistory.load(date);
        if (history.isEmpty()) {
            com.qinghe.music163pro.util.UiKit.toast(this, "该日期没有历史记录");
            return;
        }
        songs.clear();
        songs.addAll(history);
        adapter.notifyDataSetChanged();
        tvStatus.setText(date + " · " + history.size() + " 首（历史）");
        listView.setVisibility(View.VISIBLE);
        listView.setSelection(0);
    }

    private void playFromDailyRecommend(int index) {
        if (songs.isEmpty() || index < 0 || index >= songs.size()) {
            return;
        }
        MusicPlayerManager playerManager = MusicPlayerManager.getInstance();
        playerManager.setPlaylist(new ArrayList<>(songs), index);
        playerManager.playCurrent();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        NetworkImageLoader.cancelAll();
    }
}
