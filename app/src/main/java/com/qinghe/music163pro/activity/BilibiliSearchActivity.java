package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.BilibiliApiHelper;
import com.qinghe.music163pro.util.BilibiliUi;
import com.qinghe.music163pro.util.ThemeManager;
import com.qinghe.music163pro.util.UiKit;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * 听 bili 搜索页。
 *
 * <p>2026-12-07 二次重构：与「听bilibili」首页统一到 {@link BilibiliUi} 一套构件 ——</p>
 * <ul>
 *   <li>标题改为居中单行（左上角返回交给全局浮动按钮），去掉原来 36px 的自绘高栏；</li>
 *   <li>搜索框从「主色平涂卡片 + 直角输入框 + 一个大按钮」改成<b>一行</b>：
 *       胶囊输入框（内嵌放大镜）+ 右侧胶囊「搜索」按钮，与主 App 搜索页同构；</li>
 *   <li>搜索历史 / 联想词从「裸文字列表」改成卡片行（圆角 + 按下反馈），历史行带尾部删除键，
 *       长按也能删；</li>
 *   <li>结果行改成 {@link BilibiliUi#videoRow}（圆底播放标记 + 两行标题 + 元信息 + 箭头）。</li>
 * </ul>
 *
 * <p>功能保持原样：300ms 防抖联想、分页加载、失败点状态行重试、历史本地存 30 条。</p>
 */
public class BilibiliSearchActivity extends BaseWatchActivity {

    private static final String PREFS = "music163_settings";
    private static final String KEY_HISTORY = "bili_search_history";
    private static final int HISTORY_LIMIT = 30;

    private EditText etKeyword;
    private MaterialButton btnSearch;
    private TextView tvStatus;
    private LinearLayout resultContainer;
    private LinearLayout historyContainer;
    private LinearLayout suggestContainer;
    private MaterialButton btnLoadMore;

    private final List<BilibiliApiHelper.BilibiliSearchVideo> searchResults = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    /** 当前关键词与页码（分页用）。 */
    private String currentKeyword = "";
    private int currentPage = 0;
    private boolean loading = false;
    private boolean hasMore = true;

    /** 2026-12-07：改成浮动返回按钮 + 居中标题，不再自绘标题栏。 */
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
        root.addView(BilibiliUi.titleRow(this, "搜索视频"));

        // ── 一行搜索：胶囊输入框 + 胶囊按钮 ──
        etKeyword = BilibiliUi.input(this, "标题 / UP 主");
        btnSearch = BilibiliUi.primaryButton(this, "搜索");
        root.addView(BilibiliUi.inputRow(this, etKeyword, btnSearch));
        btnSearch.setOnClickListener(v -> doSearch());

        // 历史 / 联想（互斥显示，共用同一块区域）
        historyContainer = BilibiliUi.listContainer(this);
        root.addView(historyContainer);

        suggestContainer = BilibiliUi.listContainer(this);
        suggestContainer.setVisibility(View.GONE);
        root.addView(suggestContainer);

        tvStatus = BilibiliUi.statusLine(this);
        root.addView(tvStatus);

        resultContainer = BilibiliUi.listContainer(this);
        root.addView(resultContainer);

        btnLoadMore = BilibiliUi.ghostButton(this, "加载更多");
        btnLoadMore.setVisibility(View.GONE);
        BilibiliUi.gapAbove(this, btnLoadMore, 8);
        btnLoadMore.setOnClickListener(v -> loadPage(currentKeyword, currentPage + 1, false));
        root.addView(btnLoadMore);

        scrollView.addView(root);
        setContentView(scrollView);

        // 输入联想（300ms 防抖）
        etKeyword.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                final String text = s == null ? "" : s.toString().trim();
                handler.removeCallbacksAndMessages(null);
                if (text.isEmpty()) {
                    suggestContainer.setVisibility(View.GONE);
                    renderHistory();
                    return;
                }
                historyContainer.setVisibility(View.GONE);
                handler.postDelayed(() -> {
                    // 回调里再比对一次关键词，避免旧请求回来覆盖新输入
                    BilibiliApiHelper.searchSuggestions(text,
                            new BilibiliApiHelper.SuggestionsCallback() {
                                @Override
                                public void onResult(List<String> suggestions) {
                                    if (!text.equals(etKeyword.getText().toString().trim())) {
                                        return;
                                    }
                                    renderSuggestions(suggestions);
                                }

                                @Override
                                public void onError(String message) {
                                    suggestContainer.setVisibility(View.GONE);
                                }
                            });
                }, 300L);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        renderHistory();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ==================== 搜索与分页 ====================

    private void doSearch() {
        String keyword = etKeyword.getText().toString().trim();
        if (TextUtils.isEmpty(keyword)) {
            UiKit.toast(this, "请输入搜索关键词");
            return;
        }
        // 相同关键词重复点搜索：不重复请求
        if (keyword.equals(currentKeyword) && !searchResults.isEmpty()) {
            hideOverlays();
            return;
        }
        hideOverlays();
        saveHistory(keyword);
        currentKeyword = keyword;
        currentPage = 0;
        hasMore = true;
        searchResults.clear();
        resultContainer.removeAllViews();
        loadPage(keyword, 1, true);
    }

    private void loadPage(final String keyword, final int page, final boolean replace) {
        if (loading) {
            return;
        }
        loading = true;
        btnSearch.setEnabled(false);
        btnLoadMore.setEnabled(false);
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setOnClickListener(null);
        tvStatus.setText(page <= 1 ? "正在搜索…" : "正在加载第 " + page + " 页…");

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String cookie = prefs.getString("bilibili_cookie", "");
        BilibiliApiHelper.searchVideos(keyword, page, cookie,
                new BilibiliApiHelper.SearchVideosCallback() {
                    @Override
                    public void onResult(List<BilibiliApiHelper.BilibiliSearchVideo> videos) {
                        loading = false;
                        btnSearch.setEnabled(true);
                        btnLoadMore.setEnabled(true);
                        if (replace) {
                            searchResults.clear();
                        }
                        searchResults.addAll(videos);
                        currentPage = page;
                        hasMore = !videos.isEmpty();
                        renderResults();
                        if (searchResults.isEmpty()) {
                            tvStatus.setText("没有找到相关视频");
                        } else {
                            tvStatus.setText("共 " + searchResults.size() + " 个结果");
                        }
                        btnLoadMore.setVisibility(hasMore ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message) {
                        loading = false;
                        btnSearch.setEnabled(true);
                        btnLoadMore.setEnabled(true);
                        // 失败不清空已有结果，页码也不前进（下次点重试同页）
                        tvStatus.setText("搜索失败：" + message + "（点此重试）");
                        tvStatus.setOnClickListener(v -> {
                            tvStatus.setOnClickListener(null);
                            loadPage(keyword, page, replace);
                        });
                        if (replace && searchResults.isEmpty()) {
                            btnLoadMore.setVisibility(View.GONE);
                        }
                    }
                });
    }

    private void renderResults() {
        resultContainer.removeAllViews();
        for (BilibiliApiHelper.BilibiliSearchVideo video : searchResults) {
            String meta = video.bvid
                    + (TextUtils.isEmpty(video.ownerName) ? "" : " · " + video.ownerName)
                    + " · " + formatDuration(video.duration);
            resultContainer.addView(BilibiliUi.videoRow(this, video.title, meta,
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

    // ==================== 历史 ====================

    private List<String> loadHistory() {
        List<String> out = new ArrayList<>();
        try {
            String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_HISTORY, "");
            if (raw != null && !raw.isEmpty()) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    String item = arr.optString(i, "");
                    if (!item.isEmpty()) {
                        out.add(item);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private void saveHistory(String keyword) {
        List<String> list = loadHistory();
        list.remove(keyword);
        list.add(0, keyword);
        // 上限 30 条，避免长期使用后无限膨胀
        while (list.size() > HISTORY_LIMIT) {
            list.remove(list.size() - 1);
        }
        writeHistory(list);
    }

    private void deleteHistory(String keyword) {
        List<String> list = loadHistory();
        list.remove(keyword);
        writeHistory(list);
        renderHistory();
    }

    private void writeHistory(List<String> list) {
        try {
            JSONArray arr = new JSONArray();
            for (String s : list) {
                arr.put(s);
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(KEY_HISTORY, arr.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    private void renderHistory() {
        historyContainer.removeAllViews();
        List<String> list = loadHistory();
        if (list.isEmpty()) {
            historyContainer.setVisibility(View.GONE);
            return;
        }
        historyContainer.setVisibility(View.VISIBLE);
        historyContainer.addView(BilibiliUi.sectionLabel(this, "搜索历史"));
        for (String item : list) {
            historyContainer.addView(BilibiliUi.textRow(this,
                    R.drawable.ic_history, item,
                    () -> {
                        etKeyword.setText(item);
                        etKeyword.setSelection(item.length());
                        hideOverlays();
                        doSearch();
                    },
                    () -> {
                        deleteHistory(item);
                        UiKit.toast(this, "已删除");
                    }));
        }
    }

    // ==================== 联想 ====================

    private void renderSuggestions(List<String> suggestions) {
        suggestContainer.removeAllViews();
        if (suggestions == null || suggestions.isEmpty()) {
            suggestContainer.setVisibility(View.GONE);
            return;
        }
        suggestContainer.setVisibility(View.VISIBLE);
        suggestContainer.addView(BilibiliUi.sectionLabel(this, "联想词"));
        String typed = etKeyword.getText().toString().trim();
        for (String item : suggestions) {
            if (item.equals(typed)) {
                continue;
            }
            suggestContainer.addView(BilibiliUi.textRow(this,
                    R.drawable.ic_search, item,
                    () -> {
                        etKeyword.setText(item);
                        etKeyword.setSelection(item.length());
                        hideOverlays();
                        doSearch();
                    }, null));
        }
    }

    private void hideOverlays() {
        historyContainer.setVisibility(View.GONE);
        suggestContainer.setVisibility(View.GONE);
    }

    private String formatDuration(int seconds) {
        int min = seconds / 60;
        int sec = seconds % 60;
        return String.format("%d:%02d", min, sec);
    }
}
