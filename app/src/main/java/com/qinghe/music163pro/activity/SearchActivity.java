package com.qinghe.music163pro.activity;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.MusicApiHelper;
import com.qinghe.music163pro.fragment.SearchListFragment;
import com.qinghe.music163pro.fragment.SearchMvsFragment;
import com.qinghe.music163pro.fragment.SearchPlaylistsFragment;
import com.qinghe.music163pro.fragment.SearchSongsFragment;
import com.qinghe.music163pro.player.MusicPlayerManager;
import com.qinghe.music163pro.util.NetworkImageLoader;
import com.qinghe.music163pro.util.WatchConfirmDialog;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * 搜索页（S1：三个结果标签改用 ViewPager2 + Fragment；S1 收尾：按需求方口径去掉多 Tab 标签行）。
 *
 * <p>本类只保留「搜索框 / 搜索历史 / 结果页信息行 / 翻页」，三个结果列表分别由
 * {@link SearchSongsFragment} / {@link SearchPlaylistsFragment} / {@link SearchMvsFragment} 承载，
 * 它们共用一个分页与滚动加载的基类 {@link SearchListFragment}。</p>
 *
 * <p><b>去 Tab 口径</b>（需求方 2026-10-17：其他 ViewPager2 + Fragment 的页面同 收藏页）：
 * 原「单曲 / 歌单 / MV」标签行删除，结果页靠左右滑切换；当前是哪一页、已加载多少条，
 * 由搜索框下方的独立信息行显示（`多Tab实例_1.bmp` 的「其他需要展示的内容」）。</p>
 *
 * <p><b>搜索历史</b>不属于标签页（文档 S1 的口径），仍留在本页：未搜索时显示历史列表，
 * 搜索后隐藏；表单与历史键 {@code search_history} 的持久化行为与改造前完全一致。</p>
 */
public class SearchActivity extends BaseWatchActivity implements SearchListFragment.Host {

    private static final String PREFS_NAME = "music163_settings";
    private static final String KEY_SEARCH_HISTORY = "search_history";
    /** 「可以解析网易云链接」浮窗提示只弹一次（与主界面 pager_hint_shown 同一模式）。 */
    private static final String KEY_LINK_HINT_SHOWN = "search_link_hint_shown";
    /** 提示词轮播（2026-11-28）。 */
    private boolean hintRotationStarted;
    private Runnable hintRunnable;
    /** 输入框初始提示（静态文案），轮播时用来还原。 */
    private CharSequence originalHint;
    private static final int MAX_HISTORY = 20;

    private static final int TAB_SONGS = 0;
    private static final int TAB_PLAYLISTS = 1;
    private static final int TAB_MVS = 2;

    /** 信息行里的结果页名字，下标与 ViewPager2 的页一一对应。 */
    private static final String[] PAGE_NAMES = {"单曲", "歌单", "MV"};

    private EditText etSearch;
    private ListView lvHistory;
    private TextView tvSearchInfo;
    /** 搜索历史的小标题（2026-12-06）：有历史时才出现，起「分区标题」作用。 */
    private TextView tvHistoryHeader;
    private ViewPager2 vpSearchTabs;
    private ArrayAdapter<String> historyAdapter;
    /** 每个结果页最近一次回写的摘要（切页时直接取用，避免显示上一页的条数）。 */
    private final String[] pageSummaries = new String[PAGE_NAMES.length];

    private final List<String> historyList = new ArrayList<>();
    private MusicPlayerManager playerManager;
    private SharedPreferences prefs;

    private String currentKeyword = "";
    /** 官方默认搜索词（/search/default），用于输入框提示与空输入兜底。 */
    private String defaultKeyword = "";
    private int currentTab = TAB_SONGS;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        // 搜索栏左侧留白（2026-12-06 需求）：输入框要**扩到左边、贴着返回按钮**，
        // 不再在返回键右侧多留一段空白。
        //   - 有返回按钮：paddingStart = 按钮宽 + 按钮外边距 − 根布局左内边距，
        //     这样输入框左缘正好落在按钮右缘；
        //   - 无返回按钮：paddingStart = 0，输入框一直顶到屏幕左边；
        //   - 有返回按钮时把输入框左侧的放大镜去掉 —— 它会被按钮压住（用户反馈的「重叠」）。
        etSearch = findViewById(R.id.et_search);
        applySearchBarInset();

        lvHistory = findViewById(R.id.lv_history);
        tvSearchInfo = findViewById(R.id.tv_search_info);
        tvHistoryHeader = findViewById(R.id.tv_history_header);
        vpSearchTabs = findViewById(R.id.vp_search_tabs);
        TextView btnSearch = findViewById(R.id.btn_search);
        // 归零 MaterialButton 默认上下 inset，让按钮底衬铺满 30dp，与输入框等高
        if (btnSearch instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb =
                    (com.google.android.material.button.MaterialButton) btnSearch;
            mb.setInsetTop(0);
            mb.setInsetBottom(0);
        }

        playerManager = MusicPlayerManager.getInstance();
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // S1：结果区改成 ViewPager2，三个标签各一个 Fragment
        vpSearchTabs.setAdapter(new SearchTabsAdapter(this));
        vpSearchTabs.setOffscreenPageLimit(1);
        vpSearchTabs.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                currentTab = position;
                updateInfoRow(position);
            }
        });

        initListeners(btnSearch);
        loadSearchHistory();

        historyAdapter = new ArrayAdapter<>(this, R.layout.item_history,
                R.id.tv_history_text, historyList);
        lvHistory.setAdapter(historyAdapter);
        updateHistoryVisibility();
        updateInfoRow(currentTab);

        loadDefaultKeyword();
        showPasteLinkDialog();
    }

    /**
     * 进搜索页时弹一个「浮窗提示」：一句话告诉用户「这里可以解析网易云链接」（2026-11-28）。
     *
     * <p>需求方明确要的是**提示气泡**，不是带输入框/按钮的卡片 —— 只显示一行文字 +
     * 一个关闭 X，浮在搜索框下方，不遮全屏、不拦截背景操作。X 在 5 秒后才可点，
     * 逼用户至少看一眼这个入口（与设置页首次提示同一套交互）。</p>
     *
     * <p>2026-11-28 追加：改成只弹一次 —— 用 {@link #KEY_LINK_HINT_SHOWN} 标记，
     * 与主界面「左右滑动切换」首次提示（{@code pager_hint_shown}）同一套逻辑，
     * 不再每次进搜索页都弹。</p>
     */
    private void showPasteLinkDialog() {
        // 只弹一次：弹过就写标记，后续进搜索页直接返回
        if (prefs.getBoolean(KEY_LINK_HINT_SHOWN, false)) {
            return;
        }
        prefs.edit().putBoolean(KEY_LINK_HINT_SHOWN, true).apply();

        FrameLayout rootView = (FrameLayout) getWindow().getDecorView()
                .findViewById(android.R.id.content);

        final LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.HORIZONTAL);
        bubble.setGravity(Gravity.CENTER_VERTICAL);
        bubble.setPadding(dpToPx(10), dpToPx(6), dpToPx(4), dpToPx(6));
        bubble.setBackground(com.qinghe.music163pro.util.UiKit.roundedFill(this, 0xF2302A38));
        bubble.setElevation(dpToPx(6));

        // 浮在搜索框正下方、水平居中，不遮整屏
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        bp.topMargin = dpToPx(46);
        bubble.setLayoutParams(bp);

        TextView text = new TextView(this);
        text.setText("可以解析网易云链接");
        text.setTextColor(0xFFFFFFFF);
        text.setTextSize(12);
        text.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMarginEnd(dpToPx(4));
        text.setLayoutParams(tp);
        bubble.addView(text);

        // 关闭 X：5 秒后才可点（禁用期间半透明）
        final ImageView btnClose = new ImageView(this);
        btnClose.setImageResource(R.drawable.ic_close);
        btnClose.setColorFilter(0xFFAAAAAA);
        btnClose.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dpToPx(30), dpToPx(30));
        btnClose.setLayoutParams(cp);
        btnClose.setAlpha(0.35f);
        btnClose.setEnabled(false);
        final Runnable[] countdownRef = new Runnable[1];
        final Runnable closeSelf = () -> {
            if (bubble.getParent() != null) {
                ((ViewGroup) bubble.getParent()).removeView(bubble);
            }
            if (countdownRef[0] != null) {
                bubble.removeCallbacks(countdownRef[0]);
            }
        };
        btnClose.setOnClickListener(v -> closeSelf.run());
        bubble.addView(btnClose);

        // 点气泡本身不关闭；点搜索页其它地方也不受影响（气泡不是全屏遮罩）
        bubble.setClickable(true);

        final int[] remain = {5};
        countdownRef[0] = new Runnable() {
            @Override
            public void run() {
                remain[0]--;
                if (remain[0] <= 0) {
                    btnClose.setEnabled(true);
                    btnClose.setAlpha(1f);
                    btnClose.setColorFilter(0xFFFFFFFF);
                    return;
                }
                bubble.postDelayed(this, 1000);
            }
        };
        bubble.postDelayed(countdownRef[0], 1000);

        rootView.addView(bubble);
    }

    /** S1：ViewPager2 的页面适配器（第 0/1/2 页 = 单曲 / 歌单 / MV）。 */
    private final class SearchTabsAdapter extends FragmentStateAdapter {
        SearchTabsAdapter(@NonNull androidx.fragment.app.FragmentActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case TAB_PLAYLISTS:
                    return new SearchPlaylistsFragment();
                case TAB_MVS:
                    return new SearchMvsFragment();
                case TAB_SONGS:
                default:
                    return new SearchSongsFragment();
            }
        }

        @Override
        public int getItemCount() {
            return 3;
        }
    }

    /**
     * 拉一个官方默认搜索词填进输入框提示。
     *
     * <p>手表上打字很难，有默认词至少能让人「不输入也能搜一下」。拿到后同时存进
     * {@link #defaultKeyword}，空输入时按搜索键会直接用它，而不是毫无反应。</p>
     */
    private void loadDefaultKeyword() {
        originalHint = etSearch.getHint();
        MusicApiHelper.getDefaultSearchKeyword(playerManager.getCookie(),
                new MusicApiHelper.DefaultKeywordCallback() {
                    @Override
                    public void onResult(String keyword) {
                        if (keyword == null || keyword.isEmpty()) {
                            return;
                        }
                        defaultKeyword = keyword;
                        // 用户已经输入了内容就不要改动提示，避免干扰。
                        // 不写「试试：」前缀 —— 输入框在表盘上只有 ~200px，
                        // 多两个汉字就把关键词本身挤没了，直接显示词更有用。
                        if (etSearch.getText().length() == 0) {
                            etSearch.setHint(keyword);
                        }
                        // 2026-11-28：提示词在两个文案间轮播，告诉用户可以粘贴链接/ID，
                        // 用 hint 轮播而不是加控件 —— 完全不改变页面布局
                        startHintRotation();
                    }

                    @Override
                    public void onError(String message) {
                        // 拿不到就保持原来的静态提示
                        if (etSearch.getText().length() == 0) {
                            etSearch.setHint(originalHint);
                        }
                    }
                });
    }

    /** 提示词轮播：默认搜索词 ↔ 「可粘贴链接/ID/直链」（2026-11-28）。 */
    private void startHintRotation() {
        if (hintRotationStarted) {
            return;
        }
        hintRotationStarted = true;
        hintRunnable = new Runnable() {
            private boolean showTip;

            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                // 用户已经在输入就不打扰，等下一轮
                if (etSearch.getText().length() == 0) {
                    showTip = !showTip;
                    etSearch.setHint(showTip
                            ? getString(R.string.search_hint_tip)
                            : (defaultKeyword != null ? defaultKeyword : originalHint));
                }
                etSearch.postDelayed(this, 4000);
            }
        };
        etSearch.postDelayed(hintRunnable, 4000);
    }

    private void initListeners(TextView btnSearch) {
        lvHistory.setOnItemClickListener((parent, view, position, id) -> {
            String keyword = historyList.get(position);
            etSearch.setText(keyword);
            etSearch.setSelection(keyword.length());
            doSearch();
        });

        lvHistory.setOnItemLongClickListener((parent, view, position, id) -> {
            String keyword = historyList.get(position);
            showConfirmDialog("确认删除", "确定删除搜索记录「" + keyword + "」？", () -> {
                historyList.remove(position);
                saveSearchHistory();
                historyAdapter.notifyDataSetChanged();
                updateHistoryVisibility();
            });
            return true;
        });

        btnSearch.setOnClickListener(v -> doSearch());
    }

    // 去 Tab 后不再有标签按钮，结果页靠左右滑切换；当前页信息由信息行显示。
    // 注意：currentTab 仍保留 —— 点搜索时把结果区复位到上次看的那一页（改造前同款行为）。

    private void doSearch() {
        String keyword = etSearch.getText().toString().trim();
        if (keyword.isEmpty()) {
            // 空输入：退回官方默认词（/search/default），让搜索键始终有反应
            if (defaultKeyword != null && !defaultKeyword.isEmpty()) {
                keyword = defaultKeyword;
                etSearch.setText(keyword);
                etSearch.setSelection(keyword.length());
            } else {
                return;
            }
        }

        // 2026-11-28：短链（163cn.tv/xxx）先联网跟跳转拿到真实 ID，再当关键词搜
        com.qinghe.music163pro.util.NeteaseLinkParser.Result linkHit =
                com.qinghe.music163pro.util.NeteaseLinkParser.parse(keyword);
        if (linkHit.type == com.qinghe.music163pro.util.NeteaseLinkParser.Result.Type.SHORT_LINK) {
            resolveShortLinkThenSearch(linkHit.url);
            return;
        }
        // 2026-11-28：音频直链（.mp3/.flac…）直接播，不再当关键词搜（搜文本必然搜不到）
        if (linkHit.type == com.qinghe.music163pro.util.NeteaseLinkParser.Result.Type.DIRECT_AUDIO) {
            if (com.qinghe.music163pro.util.DirectPlayback.play(this, linkHit.url)) {
                startActivity(new android.content.Intent(this,
                        com.qinghe.music163pro.activity.MainActivity.class));
                finish();
            } else {
                com.qinghe.music163pro.util.UiKit.toast(this, "直链播放失败");
            }
            return;
        }

        currentKeyword = keyword;
        addToSearchHistory(keyword);

        tvSearchInfo.setVisibility(View.VISIBLE);
        vpSearchTabs.setVisibility(View.VISIBLE);
        lvHistory.setVisibility(View.GONE);
        if (tvHistoryHeader != null) {
            tvHistoryHeader.setVisibility(View.GONE);
        }
        vpSearchTabs.setCurrentItem(currentTab, false);
        // 已创建的页各自重搜；之后才创建的页会在 onViewCreated 里用当前关键词补搜
        searchCreatedFragments(keyword);
    }

    /**
     * 短链解析：{@code 163cn.tv/xxx} → 真实 ID（2026-11-28 新增）。
     *
     * <p>解析成功后把 ID 填回搜索框再走正常搜索 —— 这样「结果第一位是该歌」的逻辑
     * 与「直接输 ID」完全一致，不用在结果页里再写一套。</p>
     */
    private void resolveShortLinkThenSearch(final String shortUrl) {
        tvSearchInfo.setVisibility(View.VISIBLE);
        tvSearchInfo.setText("正在解析短链…");
        lvHistory.setVisibility(View.GONE);
        if (tvHistoryHeader != null) {
            tvHistoryHeader.setVisibility(View.GONE);
        }
        new Thread(() -> {
            String keyword = null;
            try {
                com.qinghe.music163pro.util.ShortLinkResolver.Target target =
                        com.qinghe.music163pro.util.ShortLinkResolver.resolve(shortUrl);
                if (target.id > 0) {
                    keyword = String.valueOf(target.id);
                }
            } catch (Exception ignored) {
                // 解析失败落到下面的提示
            }
            final String resolved = keyword;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (resolved == null) {
                    tvSearchInfo.setText("短链解析失败，请检查网络或直接粘贴歌曲 ID");
                    return;
                }
                etSearch.setText(resolved);
                etSearch.setSelection(resolved.length());
                doSearch();
            });
        }).start();
    }

    /** 把新关键词分发给当前已经创建的结果页（后面才创建的页由 Fragment 自己补）。 */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void searchCreatedFragments(String keyword) {
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            if (fragment instanceof SearchListFragment && fragment.isAdded()) {
                ((SearchListFragment) fragment).search(keyword);
            }
        }
    }

    private void loadSearchHistory() {
        historyList.clear();
        String json = prefs.getString(KEY_SEARCH_HISTORY, "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                historyList.add(arr.getString(i));
            }
        } catch (Exception ignored) {
        }
    }

    private void saveSearchHistory() {
        JSONArray arr = new JSONArray();
        for (String keyword : historyList) {
            arr.put(keyword);
        }
        prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply();
    }

    private void addToSearchHistory(String keyword) {
        historyList.remove(keyword);
        historyList.add(0, keyword);
        if (historyList.size() > MAX_HISTORY) {
            historyList.remove(historyList.size() - 1);
        }
        saveSearchHistory();
        if (historyAdapter != null) {
            historyAdapter.notifyDataSetChanged();
        }
    }

    /** 未搜索时显示历史；搜索后隐藏（历史不属于结果标签页）。 */
    private void updateHistoryVisibility() {
        boolean showHistory = currentKeyword.isEmpty() && !historyList.isEmpty();
        if (tvHistoryHeader != null) {
            tvHistoryHeader.setVisibility(showHistory ? View.VISIBLE : View.GONE);
        }
        lvHistory.setVisibility(showHistory ? View.VISIBLE : View.GONE);
        if (showHistory) {
            tvSearchInfo.setVisibility(View.GONE);
            vpSearchTabs.setVisibility(View.GONE);
        }
    }

    /**
     * 按「返回按钮是否显示」重排搜索栏。
     *
     * <p>口径（2026-12-06 需求方示意图）：<b>输入框永远从左边缘起、一栏到底</b>；
     * 返回按钮是缩到与输入框同高的圆钮，<b>压在输入框左端内部</b>（相当于 PixPin 图里
     * 「开」的那一版：箭头在胶囊里，放大镜不出现）。所以这里不再把整行右移，
     * 只把输入框内部的左内边距让出一个按钮位，文字不会被按钮压住。</p>
     */
    private void applySearchBarInset() {
        final View searchBar = findViewById(R.id.layout_search_bar);
        if (searchBar == null) {
            return;
        }
        final boolean backVisible = com.qinghe.music163pro.util.WatchBackButton
                .isBackButtonVisible(this);

        int rootPadStart = 0;
        int rootPadTop = 0;
        if (searchBar.getParent() instanceof View) {
            rootPadStart = ((View) searchBar.getParent()).getPaddingStart();
            rootPadTop = ((View) searchBar.getParent()).getPaddingTop();
        }

        // 整行始终顶到左边（返按钮是浮层，压在输入框里，不占行宽）
        searchBar.setPadding(0, searchBar.getPaddingTop(),
                searchBar.getPaddingEnd(), searchBar.getPaddingBottom());

        // 输入框高度取 XML 的固定值（px），据此把返回按钮缩到同高
        int barHeight = 0;
        if (etSearch != null && etSearch.getLayoutParams() != null) {
            barHeight = etSearch.getLayoutParams().height;
        }
        if (barHeight <= 0) {
            barHeight = dpToPx(34);
        }

        // 按钮外边距：reserved = 按钮宽 + 2×外边距
        int reserved = com.qinghe.music163pro.util.WatchBackButton.getReservedStartPadding(this);
        int baseSize = com.qinghe.music163pro.util.WatchBackButton.getBackButtonSize(this);
        int margin = Math.max(0, (reserved - baseSize) / 2);

        if (etSearch != null) {
            // 有按钮：左侧让出一个按钮位 + 一点间隙，文字从按钮右缘开始
            // 无按钮：放大镜要落在「胶囊左端那个圆的圆心」上 —— 圆半径 = 栏高一半，
            //        所以图标左缘 = 半径 − 图标半宽（之前固定 18dp，在圆里是偏左偏上的，用户已指出）
            int iconSize = dpToPx(18);
            if (backVisible) {
                int textStart = Math.max(dpToPx(18),
                        margin + barHeight - rootPadStart + dpToPx(6));
                etSearch.setPadding(textStart, etSearch.getPaddingTop(),
                        etSearch.getPaddingEnd(), etSearch.getPaddingBottom());
                etSearch.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
            } else {
                android.graphics.drawable.Drawable icon =
                        getResources().getDrawable(R.drawable.ic_search, getTheme()).mutate();
                icon.setBounds(0, 0, iconSize, iconSize);
                int colorAttr = com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this);
                icon.setTint(colorAttr);
                etSearch.setCompoundDrawablesRelative(icon, null, null, null);
                int textStart = Math.max(dpToPx(12), barHeight / 2 - iconSize / 2);
                etSearch.setPadding(textStart, etSearch.getPaddingTop(),
                        etSearch.getPaddingEnd(), etSearch.getPaddingBottom());
            }
        }

        if (backVisible) {
            // 按钮缩到与输入框同高、同顶，压在胶囊左端内部（左缘比胶囊内缩 2dp，不外溢）
            com.qinghe.music163pro.util.WatchBackButton.resizeForActivity(
                    this, barHeight, rootPadTop, rootPadStart + dpToPx(2));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        applySearchBarInset();
    }

    @Override
    public String getSearchKeyword() {
        return currentKeyword;
    }

    @Override
    public String getCookie() {
        return playerManager.getCookie();
    }

    // ==================== 结果页信息行（去 Tab 后的「其他需要展示的内容」） ====================

    @Override
    public void onSearchPageSummary(int page, CharSequence summary) {
        if (page < 0 || page >= pageSummaries.length) {
            return;
        }
        pageSummaries[page] = summary == null ? "" : summary.toString();
        // 只回写当前可见页；其余页的摘要先存着，滑过去时再显示。
        if (vpSearchTabs != null && vpSearchTabs.getCurrentItem() == page) {
            updateInfoRow(page);
        }
    }

    /** 信息行：显示「结果页 · 已加载条数」；还没结果时先显示页名，不留空白行。 */
    private void updateInfoRow(int page) {
        if (tvSearchInfo == null || page < 0 || page >= PAGE_NAMES.length) {
            return;
        }
        String text = pageSummaries[page];
        if (text == null || text.isEmpty()) {
            text = PAGE_NAMES[page];
        }
        tvSearchInfo.setText(text);
    }

    private void showConfirmDialog(String title, String message, Runnable onConfirm) {
        WatchConfirmDialog.show(this, title, message, onConfirm,
                WatchConfirmDialog.Options.defaultOptions());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        NetworkImageLoader.cancelAll();
    }
}
