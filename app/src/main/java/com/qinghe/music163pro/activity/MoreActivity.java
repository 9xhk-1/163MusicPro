package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Toast;


import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.MusicApiHelper;
import com.qinghe.music163pro.model.PlaylistInfo;
import com.qinghe.music163pro.model.Song;
import com.qinghe.music163pro.player.MusicPlayerManager;
import com.qinghe.music163pro.util.MoreMenuPreferences;
import com.qinghe.music163pro.util.PlaybackMode;

import java.util.ArrayList;
import java.util.List;

/**
 * More menu activity - shows a flat tile list of functions:
 * 收藏列表, 搜索, 下载列表, 铃声管理, 排行榜, 历史记录,
 * 个人中心(登录后), 私人漫游, 登录, 设置
 *
 * Supports right-swipe gesture to go back to the player screen.
 */
public class MoreActivity extends BaseWatchActivity {

    /**
     * 「更多」页磁贴的自适应比例（2026-12-06）。
     *
     * <p>全部相对「磁贴格可用宽度」取值，不写死 dp —— 224dp 的 OWW211 与更宽/更窄的
     * 表盘、以及系统显示缩放变化，都按同一套比例自动放大缩小。</p>
     */
    /** 磁贴之间的空隙占可用宽度的比例（一行 3 格共 6 个空隙）。 */
    private static final float GAP_RATIO = 0.018f;
    /** 图标边长占格子宽度的比例。 */
    private static final float ICON_RATIO = 0.40f;
    /** 文字字号占格子宽度的比例（换算成 px 后落到 TextView 上）。 */
    private static final float LABEL_RATIO = 0.155f;

    private View btnLocalMusic;
    private View btnProfile;
    private View btnPersonalFM;
    private View btnMyPlaylists;
    private View btnDailyRecommend;
    private View btnRadarPlaylist;
    private View btnMusicCloud;
    private View btnFavorites;
    private View btnSearch;
    private View btnSongRecognition;
    private View btnDownloads;
    private View btnBilibili;
    private View btnRingtones;
    private View btnTopList;
    private View btnHistory;
    private View btnLogin;
    private View btnSettings;
    /** 2026-11-28：打开链接入口，默认隐藏，可在「编辑更多页面」里开启。 */
    private View btnOpenLink;
    private GestureDetector gestureDetector;
    private SharedPreferences prefs;
    /** 磁贴容器（三列）与列表容器（一行一个），由「编辑更多页面」里的样式开关决定显示哪个。 */
    private android.view.ViewGroup moreGrid;
    private android.widget.LinearLayout moreList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_more);

        // 标题栏撑到返回按钮的占位高度：否则按钮会压住第一个磁贴的图标，
        // 而「本机音乐」在本地模式下正好排在最前，会被压得最狠
        com.qinghe.music163pro.util.WatchBackButton.applyTitleBarInset(
                this, findViewById(R.id.tv_more_title));

        // Apply keep screen on setting
        prefs = getSharedPreferences(MoreMenuPreferences.PREFS_NAME, MODE_PRIVATE);
        if (prefs.getBoolean("keep_screen_on", false)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        btnLocalMusic = findViewById(R.id.btn_menu_local_music);
        btnFavorites = findViewById(R.id.btn_menu_favorites);
        btnMyPlaylists = findViewById(R.id.btn_menu_my_playlists);
        btnDailyRecommend = findViewById(R.id.btn_menu_daily_recommend);
        btnRadarPlaylist = findViewById(R.id.btn_menu_radar_playlist);
        btnMusicCloud = findViewById(R.id.btn_menu_music_cloud);
        btnSearch = findViewById(R.id.btn_menu_search);
        btnSongRecognition = findViewById(R.id.btn_menu_song_recognition);
        btnOpenLink = findViewById(R.id.btn_menu_open_link);
        btnDownloads = findViewById(R.id.btn_menu_downloads);
        btnBilibili = findViewById(R.id.btn_menu_bilibili);
        btnRingtones = findViewById(R.id.btn_menu_ringtones);
        btnTopList = findViewById(R.id.btn_menu_toplist);
        btnHistory = findViewById(R.id.btn_menu_history);

        btnProfile = findViewById(R.id.btn_menu_profile);
        btnPersonalFM = findViewById(R.id.btn_menu_personal_fm);
        btnLogin = findViewById(R.id.btn_menu_login);
        btnSettings = findViewById(R.id.btn_menu_settings);

        moreGrid = findViewById(R.id.layout_more_grid);
        moreList = findViewById(R.id.layout_more_list);

        // 本机音乐：本地播放模式下的主入口，直接落到「本地音乐管理」的本地页（左右滑可切下载）
        if (btnLocalMusic != null) {
            btnLocalMusic.setOnClickListener(v -> {
                Intent intent = new Intent(this, DownloadListActivity.class);
                intent.putExtra(DownloadListActivity.EXTRA_INITIAL_TAB, 1);
                startActivity(intent);
            });
        }

        btnFavorites.setOnClickListener(v ->
                startActivity(new Intent(this, FavoritesListActivity.class)));

        btnMyPlaylists.setOnClickListener(v ->
                startActivity(new Intent(this, MyPlaylistsActivity.class)));

        btnDailyRecommend.setOnClickListener(v ->
                startActivity(new Intent(this, DailyRecommendActivity.class)));

        btnRadarPlaylist.setOnClickListener(v -> openRadarPlaylist());

        btnMusicCloud.setOnClickListener(v ->
                startActivity(new Intent(this, MusicCloudActivity.class)));

        btnSearch.setOnClickListener(v ->
                startActivity(new Intent(this, SearchActivity.class)));

        if (btnOpenLink != null) {
            btnOpenLink.setOnClickListener(v ->
                    startActivity(new Intent(this, PlayLinkActivity.class)));
        }

        btnSongRecognition.setOnClickListener(v ->
                startActivity(new Intent(this, SongRecognitionActivity.class)));

        btnDownloads.setOnClickListener(v ->
                startActivity(new Intent(this, DownloadListActivity.class)));

        // 听bilibili：只保留「从BV号打开」与「本机收藏」两条不依赖账号的链路
        // 听bilibili：只保留「从BV号打开」与「本机收藏」两条不依赖账号的链路
        if (btnBilibili != null) {
            btnBilibili.setOnClickListener(v ->
                    startActivity(new Intent(this, BilibiliActivity.class)));
        }

        btnRingtones.setOnClickListener(v ->
                startActivity(new Intent(this, RingtoneListActivity.class)));

        btnTopList.setOnClickListener(v ->
                startActivity(new Intent(this, TopListActivity.class)));

        btnHistory.setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));

        btnProfile.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        btnPersonalFM.setOnClickListener(v ->
                startActivity(new Intent(this, PersonalFMActivity.class)));

        btnLogin.setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));

        btnSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsHomeActivity.class)));

        // Set up right-swipe to go back to player
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 != null && e2 != null) {
                    float diffX = e2.getX() - e1.getX();
                    float diffY = Math.abs(e2.getY() - e1.getY());
                    if (diffX > 80 && diffY < 200 && Math.abs(velocityX) > 200) {
                        finish();
                        return true;
                    }
                }
                return false;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        gestureDetector.onTouchEvent(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateLoginDependentVisibility();
        updateMenuVisibility();
    }

    private void updateLoginDependentVisibility() {
        String cookie = MusicPlayerManager.getInstance().getCookie();
        boolean loggedIn = cookie != null && !cookie.isEmpty() && cookie.contains("MUSIC_U");
        btnProfile.setTag(loggedIn);
        btnMyPlaylists.setTag(loggedIn);
        btnDailyRecommend.setTag(loggedIn);
        btnRadarPlaylist.setTag(loggedIn);
        btnMusicCloud.setTag(loggedIn);
        btnPersonalFM.setTag(true);
        btnLogin.setTag(true);
    }

    private void updateMenuVisibility() {
        // 本机音乐磁贴的显隐完全由播放模式决定，不参与「编辑更多菜单」的勾选体系
        boolean localOnlyMode = PlaybackMode.isLocalOnly(this);
        if (btnLocalMusic != null) {
            btnLocalMusic.setVisibility(localOnlyMode ? View.VISIBLE : View.GONE);
        }
        // 需求（2026-11-20）：仅本地模式隐藏「收藏」「历史记录」——两者都是在线的内容
        if (localOnlyMode) {
            if (btnFavorites != null) btnFavorites.setVisibility(View.GONE);
        } else {
            applyVisibility(btnFavorites, MoreMenuPreferences.KEY_FAVORITES, false);
        }
        // 「我的歌单」：页内已分「在线歌单 / 本地歌单」两个二级界面。纯本地播放模式下这页退化为
        // 纯本地入口（只留本地那一栏），属于离线可用功能 —— 因此放行：既不按云端功能隐藏，
        // 也不要求登录。云音乐模式下仍沿用原来的「需登录」规则，行为与改动前完全一致。
        boolean myPlaylistsEnabled = MoreMenuPreferences.isEnabled(prefs, MoreMenuPreferences.KEY_MY_PLAYLISTS);
        boolean myPlaylistsVisible = localOnlyMode
                ? myPlaylistsEnabled
                : (myPlaylistsEnabled && Boolean.TRUE.equals(btnMyPlaylists.getTag()));
        btnMyPlaylists.setVisibility(myPlaylistsVisible ? View.VISIBLE : View.GONE);
        applyVisibility(btnDailyRecommend, MoreMenuPreferences.KEY_DAILY_RECOMMEND, true);
        applyVisibility(btnRadarPlaylist, MoreMenuPreferences.KEY_RADAR_PLAYLIST, true);
        applyVisibility(btnMusicCloud, MoreMenuPreferences.KEY_MUSIC_CLOUD, true);
        applyVisibility(btnSearch, MoreMenuPreferences.KEY_SEARCH, false);
        applyVisibility(btnSongRecognition, MoreMenuPreferences.KEY_SONG_RECOGNITION, false);
        applyVisibility(btnDownloads, MoreMenuPreferences.KEY_DOWNLOADS, false);
        // 不需要登录，所以 requireLogin = false
        applyVisibility(btnBilibili, MoreMenuPreferences.KEY_BILIBILI, false);
        applyVisibility(btnRingtones, MoreMenuPreferences.KEY_RINGTONES, false);
        applyVisibility(btnTopList, MoreMenuPreferences.KEY_TOPLIST, false);
        if (localOnlyMode) {
            if (btnHistory != null) btnHistory.setVisibility(View.GONE);
        } else {
            applyVisibility(btnHistory, MoreMenuPreferences.KEY_HISTORY, false);
        }
        applyVisibility(btnProfile, MoreMenuPreferences.KEY_PROFILE, true);
        applyVisibility(btnPersonalFM, MoreMenuPreferences.KEY_PERSONAL_FM, false);
        applyVisibility(btnLogin, MoreMenuPreferences.KEY_LOGIN, false);
        // 打开链接：默认隐藏（KEY_OPEN_LINK 在 MoreMenuPreferences 里默认关闭）
        applyVisibility(btnOpenLink, MoreMenuPreferences.KEY_OPEN_LINK, false);
        applyMenuOrder();
        applyM3eTileStyle();
        applyMoreViewMode();
    }


    /**
     * 按「编辑更多页面」里选的样式渲染：磁贴（默认）或 M3E 列表（2026-12-07）。
     *
     * <p>两种形态共用同一份显隐与排序 —— 列表行是从磁贴视图里「克隆」出来的
     * （图标、文字、点击都取自同一个磁贴），所以不用维护第二张菜单表。</p>
     */
    private void applyMoreViewMode() {
        if (moreGrid == null || moreList == null) {
            return;
        }
        boolean listView = MoreMenuPreferences.isListView(this);
        moreGrid.setVisibility(listView ? View.GONE : View.VISIBLE);
        moreList.setVisibility(listView ? View.VISIBLE : View.GONE);
        if (listView) {
            buildListRows();
        }
    }

    /** 把当前可见的磁贴逐个克隆成 M3E 列表行（圆底图标 + 名称 + 箭头）。 */
    private void buildListRows() {
        moreList.removeAllViews();
        if (moreGrid == null) {
            return;
        }
        for (int i = 0; i < moreGrid.getChildCount(); i++) {
            View tile = moreGrid.getChildAt(i);
            if (!(tile instanceof android.view.ViewGroup) || tile.getVisibility() != View.VISIBLE) {
                continue;
            }
            android.view.ViewGroup group = (android.view.ViewGroup) tile;
            android.widget.TextView label = null;
            android.widget.ImageView icon = null;
            for (int j = 0; j < group.getChildCount(); j++) {
                View child = group.getChildAt(j);
                if (label == null && child instanceof android.widget.TextView) {
                    label = (android.widget.TextView) child;
                } else if (icon == null && child instanceof android.widget.ImageView) {
                    icon = (android.widget.ImageView) child;
                }
            }
            moreList.addView(createListRow(label, icon, tile));
        }
    }

    /** 单个列表行：圆底图标 + 名称（可完整显示）+ 尾部箭头，点击转给原磁贴。 */
    private View createListRow(android.widget.TextView label, android.widget.ImageView icon,
                               final View tile) {
        int accent = com.qinghe.music163pro.util.ThemeManager.accentColor(this);
        android.widget.LinearLayout row = new android.widget.LinearLayout(this);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dpToPx(52));
        row.setPadding(dpToPx(12), dpToPx(6), dpToPx(10), dpToPx(6));
        row.setBackgroundResource(com.qinghe.music163pro.R.drawable.bg_card_row);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dpToPx(4);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> tile.performClick());

        android.widget.FrameLayout circle = new android.widget.FrameLayout(this);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        bg.setColor(com.qinghe.music163pro.util.UiKit.withAlpha(accent, 0x2E));
        circle.setBackground(bg);
        circle.setLayoutParams(new android.widget.LinearLayout.LayoutParams(dpToPx(32), dpToPx(32)));
        android.widget.ImageView glyph = new android.widget.ImageView(this);
        android.widget.FrameLayout.LayoutParams glp = new android.widget.FrameLayout.LayoutParams(
                dpToPx(18), dpToPx(18));
        glp.gravity = android.view.Gravity.CENTER;
        glyph.setLayoutParams(glp);
        if (icon != null && icon.getDrawable() != null) {
            glyph.setImageDrawable(icon.getDrawable().mutate());
        }
        glyph.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
        circle.addView(glyph);
        row.addView(circle);

        android.widget.TextView title = new android.widget.TextView(this);
        title.setText(label != null ? label.getText() : "");
        title.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        android.widget.LinearLayout.LayoutParams tlp = new android.widget.LinearLayout.LayoutParams(
                0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dpToPx(10));
        row.addView(title, tlp);

        android.widget.ImageView chevron = new android.widget.ImageView(this);
        chevron.setLayoutParams(new android.widget.LinearLayout.LayoutParams(dpToPx(16), dpToPx(16)));
        chevron.setImageResource(com.qinghe.music163pro.R.drawable.ic_arrow_back);
        chevron.setRotation(180f);
        chevron.setImageAlpha(0x66);
        chevron.setImageTintList(android.content.res.ColorStateList.valueOf(
                com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this)));
        row.addView(chevron);
        return row;
    }

    /**
     * 2026-12-06：参考 M3E「更多」页，把纵向菜单行改造成三列磁贴。
     *
     * <p>只改外观、不动排序与显隐：{@link #applyMenuOrder()} 仍然按用户偏好重排，
     * 排完再统一套磁贴的布局参数与内部排版。</p>
     */
    private void applyM3eTileStyle() {
        if (btnFavorites == null || btnFavorites.getParent() == null) {
            return;
        }
        final android.view.ViewGroup parent = (android.view.ViewGroup) btnFavorites.getParent();
        if (!(parent instanceof android.widget.GridLayout)) {
            return;
        }
        // 必须等 parent 拿到真实宽度：GridLayout 的 weight 列在旧版本上会把子项量成 0
        // （整页只剩标题、磁贴全不可见，已实测）。这里改成「按可用宽度算固定列宽」，
        // 显式行列下标，不依赖任何权重分配。
        parent.post(() -> layoutMoreTiles(parent));
    }

    /**
     * 把「更多」页的纵向菜单行排成 3 列方形磁贴（图标在上、文字在下）。
     *
     * <p>尺寸全部由「磁贴格的实测可用宽度」按比例推算：换任何表盘尺寸 / 显示缩放
     * 都不需要改常量，也不会出现挤成细长条或文字被裁。</p>
     */
    private void layoutMoreTiles(android.view.ViewGroup parent) {
        if (parent == null || parent.getChildCount() == 0) {
            return;
        }
        int gridWidth = parent.getWidth();
        if (gridWidth <= 0) {
            gridWidth = getResources().getDisplayMetrics().widthPixels;
        }
        int usable = gridWidth - parent.getPaddingLeft() - parent.getPaddingRight();
        if (usable <= 0) {
            usable = getResources().getDisplayMetrics().widthPixels;
        }
        // 3 列 + 每格左右各留 gap → 一行共 6 个 gap
        int gap = Math.max(1, Math.round(usable * GAP_RATIO));
        int cellWidth = (usable - gap * 6) / 3;
        if (cellWidth <= 0) {
            return;
        }
        int tileHeight = cellWidth;                                   // 方形，跟随屏宽
        int inner = Math.max(1, Math.round(cellWidth * 0.08f));        // 磁贴内边距
        int iconSize = Math.max(1, Math.round(cellWidth * ICON_RATIO));
        int labelSizePx = Math.max(1, Math.round(cellWidth * LABEL_RATIO));

        int cell = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            android.view.View tile = parent.getChildAt(i);
            if (!(tile instanceof android.widget.LinearLayout)
                    || tile.getVisibility() != android.view.View.VISIBLE) {
                continue;
            }
            android.widget.LinearLayout row = (android.widget.LinearLayout) tile;
            row.setOrientation(android.widget.LinearLayout.VERTICAL);
            row.setGravity(android.view.Gravity.CENTER);
            row.setPadding(inner, inner, inner, inner);
            // 磁贴尺寸只有 1/3 屏宽，必须换成不内缩的底（bg_card_tile_ripple 左右内缩 6dp，
            // 会把磁贴压成细长胶囊）
            row.setBackgroundResource(com.qinghe.music163pro.R.drawable.bg_more_tile);

            int colIdx = cell % 3;
            int rowIdx = cell / 3;
            cell++;
            android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams(
                    android.widget.GridLayout.spec(rowIdx),
                    android.widget.GridLayout.spec(colIdx));
            lp.width = cellWidth;
            lp.height = tileHeight;
            lp.setMargins(gap, gap, gap, gap);
            row.setLayoutParams(lp);

            if (row.getChildCount() < 2) {
                continue;
            }
            android.view.View icon = row.getChildAt(0);
            android.view.ViewGroup.LayoutParams ip = icon.getLayoutParams();
            ip.width = iconSize;
            ip.height = iconSize;
            icon.setLayoutParams(ip);
            icon.setAlpha(1f);
            if (icon instanceof android.widget.ImageView) {
                ((android.widget.ImageView) icon).setImageTintList(
                        android.content.res.ColorStateList.valueOf(themeColor(android.R.attr.colorPrimary)));
            }
            android.view.View label = row.getChildAt(1);
            if (label instanceof android.widget.TextView) {
                android.widget.TextView tv = (android.widget.TextView) label;
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setSingleLine(true);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                        fitLabelSize(tv, cellWidth - inner * 2, labelSizePx));
                android.widget.LinearLayout.LayoutParams tp =
                        new android.widget.LinearLayout.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                tp.topMargin = Math.round(inner * 0.6f);
                label.setLayoutParams(tp);
            }
        }
    }
    /**
     * 按实测字宽把字号收到能塞进磁贴为止（长词如「本地音乐管理」在窄屏不会被切掉）。
     *
     * <p>不用 autosize：它在同尺寸下有的机器上不生效，这里直接量一次宽度更可靠。</p>
     */
    private int fitLabelSize(android.widget.TextView tv, int availableWidth, int preferPx) {
        CharSequence text = tv.getText();
        if (text == null || text.length() == 0 || availableWidth <= 0) {
            return preferPx;
        }
        android.text.TextPaint paint = new android.text.TextPaint(tv.getPaint());
        paint.setTextSize(preferPx);
        float textWidth = paint.measureText(text.toString());
        if (textWidth <= 0 || textWidth <= availableWidth) {
            return preferPx;
        }
        float scaled = preferPx * availableWidth / textWidth * 0.98f;
        // 下限 55%：再小就没了辨识度，宁可留省略号
        return Math.max(1, Math.round(Math.max(scaled, preferPx * 0.55f)));
    }


    private int themeColor(int attr) {
        android.util.TypedValue value = new android.util.TypedValue();
        if (getTheme().resolveAttribute(attr, value, true)) {
            return value.data;
        }
        return 0xFFFFFFFF;
    }

    private void applyMenuOrder() {
        if (btnFavorites == null || btnFavorites.getParent() == null) return;
        ViewGroup parent = (ViewGroup) btnFavorites.getParent();
        // ⚠️ G3 起，标题栏已移出本容器（固定在滚动容器之外，见布局的固定标题栏结构），
        // 所以这里**不能**再「取 child[0] 当标题、removeAllViews 之后再把它加回来」：
        // 现在 child[0] 就是第一个菜单行，把它当标题重加会与后面的循环重复 addView，
        // 直接抛 IllegalStateException（"The specified child already has a parent"）。
        // 本容器现在只装菜单行，removeAllViews() 后按顺序重排即可。

        java.util.Map<String, View> viewByKey = new java.util.LinkedHashMap<>();
        viewByKey.put(MoreMenuPreferences.KEY_FAVORITES, btnFavorites);
        viewByKey.put(MoreMenuPreferences.KEY_MY_PLAYLISTS, btnMyPlaylists);
        viewByKey.put(MoreMenuPreferences.KEY_DAILY_RECOMMEND, btnDailyRecommend);
        viewByKey.put(MoreMenuPreferences.KEY_RADAR_PLAYLIST, btnRadarPlaylist);
        viewByKey.put(MoreMenuPreferences.KEY_MUSIC_CLOUD, btnMusicCloud);
        viewByKey.put(MoreMenuPreferences.KEY_SEARCH, btnSearch);
        viewByKey.put(MoreMenuPreferences.KEY_SONG_RECOGNITION, btnSongRecognition);
        viewByKey.put(MoreMenuPreferences.KEY_DOWNLOADS, btnDownloads);
        viewByKey.put(MoreMenuPreferences.KEY_BILIBILI, btnBilibili);
        viewByKey.put(MoreMenuPreferences.KEY_RINGTONES, btnRingtones);
        viewByKey.put(MoreMenuPreferences.KEY_TOPLIST, btnTopList);
        viewByKey.put(MoreMenuPreferences.KEY_HISTORY, btnHistory);
        viewByKey.put(MoreMenuPreferences.KEY_PROFILE, btnProfile);
        viewByKey.put(MoreMenuPreferences.KEY_PERSONAL_FM, btnPersonalFM);
        viewByKey.put(MoreMenuPreferences.KEY_LOGIN, btnLogin);
        viewByKey.put(MoreMenuPreferences.KEY_OPEN_LINK, btnOpenLink);

        java.util.List<String> order = MoreMenuPreferences.getOrder(prefs);
        parent.removeAllViews();
        // 本地播放列表（本机音乐）与在线「我的歌单」是同一类入口，排到它前面紧挨着，
        // 让本地 / 在线两个播放列表在菜单里并排出现（「挪到和在线的播放列表按钮一样的地方」）。
        // 注意：本机音乐不在 order 列表里（显隐由播放模式决定），必须显式补回，否则
        // removeAllViews() 之后它会整块消失（「漏注册 ≠ 排到后面，而是整块不见了」那个坑）。
        boolean localInserted = false;
        for (String key : order) {
            if (MoreMenuPreferences.KEY_MY_PLAYLISTS.equals(key)
                    && btnLocalMusic != null
                    && btnLocalMusic.getVisibility() == View.VISIBLE) {
                parent.addView(btnLocalMusic);
                localInserted = true;
            }
            View view = viewByKey.get(key);
            if (view != null) parent.addView(view);
        }
        // 兜底：用户排序里没有「我的歌单」的极端情况，本地音乐回到**置顶**位置。
        // 索引由 1 改为 0：本容器里已经没有标题了（标题固定在滚动容器之外），
        // 原来的 1 是「标题之后 = 第一行」，现在 1 会排到第一行后面去。
        if (!localInserted && btnLocalMusic != null
                && btnLocalMusic.getVisibility() == View.VISIBLE) {
            parent.addView(btnLocalMusic, 0);
        }
        parent.addView(btnSettings);
    }

    private void applyVisibility(View target, String key, boolean requireLogin) {
        if (target == null) return;
        boolean enabled = MoreMenuPreferences.isEnabled(prefs, key);
        boolean loggedIn = !requireLogin || Boolean.TRUE.equals(target.getTag());
        // 本地播放模式下，依赖账号/网络的云端入口一律隐藏。这里只做「藏起来」，
        // 不动任何播放链路 —— 云音乐模式下所有判定都与改动前完全一致。
        boolean cloudAllowed = !PlaybackMode.isLocalOnly(this)
                || !PlaybackMode.isCloudFeature(key);
        target.setVisibility(enabled && loggedIn && cloudAllowed ? View.VISIBLE : View.GONE);
    }

    private void startPersonalFM() {
        // Kept for compatibility but no longer called; PersonalFMActivity handles this
        startActivity(new Intent(this, PersonalFMActivity.class));
    }

    private void openRadarPlaylist() {
        String cookie = MusicPlayerManager.getInstance().getCookie();
        if (cookie == null || cookie.isEmpty() || !cookie.contains("MUSIC_U")) {
            com.qinghe.music163pro.util.UiKit.toast(this, "请先登录");
            return;
        }
        com.qinghe.music163pro.util.UiKit.toast(this, "正在获取雷达歌单...");
        MusicApiHelper.getRadarPlaylist(cookie, new MusicApiHelper.DailyRecommendPlaylistCallback() {
            @Override
            public void onResult(PlaylistInfo playlist) {
                Intent intent = new Intent(MoreActivity.this, PlaylistDetailActivity.class);
                intent.putExtra("playlist_id", playlist.getId());
                intent.putExtra("playlist_name", playlist.getName());
                intent.putExtra("track_count", playlist.getTrackCount());
                intent.putExtra("creator", playlist.getCreator());
                intent.putExtra("creator_user_id", playlist.getUserId());
                intent.putExtra("is_liked_playlist", playlist.isLikedPlaylist());
                startActivity(intent);
            }

            @Override
            public void onError(String message) {
                com.qinghe.music163pro.util.UiKit.toast(MoreActivity.this, "获取失败: " + message);
            }
        });
    }


}
