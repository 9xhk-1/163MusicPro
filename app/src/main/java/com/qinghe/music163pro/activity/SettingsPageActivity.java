package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.util.ThemeManager;
import com.qinghe.music163pro.util.UiKit;

/**
 * 设置分类页（需求 2026-11-21 重构）：一个页面按 {@link #EXTRA_PAGE} 渲染五类之一，
 * 避免为每类复制一整页代码。
 *
 * <p>page 取值：appearance / playback / interaction / data / about。</p>
 */
public class SettingsPageActivity extends BaseWatchActivity {

    public static final String EXTRA_PAGE = "settings_page";

    private LinearLayout container;
    private String page;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        page = getIntent().getStringExtra(EXTRA_PAGE);
        if (page == null) page = "appearance";
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        buildStartMs = android.os.SystemClock.uptimeMillis();

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scroll.setFillViewport(true);
        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(16));
        scroll.addView(container, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        addTitle(titleOf(page));
        // 2026-11-22：分类引导简介 —— 完整显示，不截断
        addTitleIntro(introOf(page));
        if ("appearance".equals(page)) {
            buildAppearance();
        } else if ("playback".equals(page)) {
            buildPlayback();
        } else if ("interaction".equals(page)) {
            buildInteraction();
        } else if ("data".equals(page)) {
            buildData();
        } else {
            buildAbout();
        }
        // 2026-11-22：首次进入设置，提示简介可展开（5 秒内不可关闭）
        showExpandHintOnce();
        // 2026-11-22：卡顿定位 —— 项数越多越卡，先量化整段构建耗时
        com.qinghe.music163pro.util.MusicLog.i("SettingsPerf",
                "page=" + page + " 构建完成，rows=" + container.getChildCount()
                        + " 耗时=" + (android.os.SystemClock.uptimeMillis() - buildStartMs) + "ms");
    }

    private String titleOf(String p) {
        switch (p) {
            case "playback": return "播放与音质";
            case "interaction": return "交互与浮层";
            case "data": return "数据与工具";
            case "about": return "关于";
            default: return "外观与显示";
        }
    }

    // ==================== 存储键（2026-11-22 从 ToggleSettingsActivity 迁移） ====================

    private static final String PREFS_NAME = "music163_settings";
    private static final String PREF_RECOGNITION_MODE = "song_recognition_mode";
    private static final String PREF_LYRIC_SCROLL_MODE = "lyric_scroll_mode";
    private static final String PREF_LYRIC_RESUME_INTERVAL = "lyric_resume_interval";
    private static final String PREF_SLEEP_TIMER_EXIT_APP = "sleep_timer_exit_app";
    private static final String PREF_OLED_BURN_PROTECTION = "oled_burn_protection";
    private static final String PREF_SLEEP_TIMER_MODE = "sleep_timer_mode";
    private static final String PREF_FAV_MODE_CLOUD = "fav_mode_cloud";
    private static final String PREF_USE_WATCH_API = "use_watch_parse";
    private static final String PREF_SKIP_TRIAL_SONGS = "skip_trial_songs";
    private static final String PREF_RANDOM_SKIP_RANDOM = "random_skip_random";
    /** 2026-11-28：更新策略键，与 MainActivity 的 KEY_UPDATE_POLICY 同值。 */
    private static final String PREF_UPDATE_POLICY = "update_policy";
    private static final int MODE_MANUAL = 0;
    private static final int MODE_AUTO = 1;
    private static final int LYRIC_MODE_FOLLOW = 0;
    private static final int LYRIC_MODE_BLOCK = 1;
    private static final int SLEEP_TIMER_TOTAL = com.qinghe.music163pro.player.MusicPlayerManager.SLEEP_TIMER_MODE_TOTAL;
    private static final int SLEEP_TIMER_NET = com.qinghe.music163pro.player.MusicPlayerManager.SLEEP_TIMER_MODE_NET;
    private static final int SLEEP_TIMER_FINISH_TRACK = com.qinghe.music163pro.player.MusicPlayerManager.SLEEP_TIMER_MODE_FINISH_TRACK;

    private android.content.SharedPreferences prefs;
    /** 2026-11-22：性能定位 —— 分类页整段构建耗时。 */
    private long buildStartMs;
    /** 2026-11-27：说明文字短于此字数就按「单行数据」处理（不折叠、不拦点击）。 */
    private static final int SHORT_DESC_MAX = UiKit.SHORT_DESC_MAX;

    /** 「更新方式」行的说明文字，选中后原地刷新。 */
    private TextView updatePolicyRow;
    /** 「更多页样式」行的副标题（选中后原地刷新）。 */
    private TextView moreViewModeRow;

    /**
     * 「更多」页的呈现方式（2026-12-07 从「编辑更多页面」挪到这里）。
     *
     * <p>磁贴一屏放得下 9~12 个入口、标签只有 4 个字；M3E 列表一行一个、名称完整。
     * 两种共用同一份显隐与排序，切换只换渲染，所以放在「外观与显示」比放在编辑页更合理。</p>
     */
    private void addMoreViewModeRow() {
        moreViewModeRow = addRefreshableRow("更多页样式",
                com.qinghe.music163pro.util.MoreMenuPreferences.isListView(this) ? "M3E 列表" : "磁贴",
                () -> com.qinghe.music163pro.util.WatchMenuDialog.show(this, "更多页样式",
                        new String[]{"磁贴（默认，一屏 9~12 个）", "M3E 列表（一行一个，名称完整）"},
                        which -> {
                            com.qinghe.music163pro.util.MoreMenuPreferences.setListView(this, which == 1);
                            refreshMoreViewModeRow();
                        }));
    }

    private void refreshMoreViewModeRow() {
        if (moreViewModeRow == null) {
            return;
        }
        moreViewModeRow.setText(com.qinghe.music163pro.util.MoreMenuPreferences.isListView(this)
                ? "M3E 列表" : "磁贴");
    }

    // ==================== 外观与显示 ====================

    private void buildAppearance() {
        addSection("主题");
        addRow("主题", ThemeManager.name(this), () ->
                startActivity(new Intent(this, ThemeActivity.class)));
        addRow("背景", "封面 / 自定义图 / 网页 / 默认封面", () ->
                startActivity(new Intent(this, BackgroundHubActivity.class)));

        addSection("界面");
        addMoreViewModeRow();
        addRow("界面缩放", com.qinghe.music163pro.util.UiScale.getDpi(this) + " dpi", () -> {
            com.qinghe.music163pro.util.WatchPopup.input(this, "界面缩放（dpi）",
                    "320 为原始大小；确认后自动保存并生效", "dpi",
                    String.valueOf(com.qinghe.music163pro.util.UiScale.getDpi(this)), "确定", text -> {
                        try {
                            int v = Math.max(160, Math.min(640, Integer.parseInt(text.trim())));
                            com.qinghe.music163pro.util.UiScale.setDpi(this, v);
                            recreate();
                        } catch (NumberFormatException ignored) {
                        }
                    });
        });
        addRow("页面字号", com.qinghe.music163pro.util.UiScale.getFontPercent(this) + "%", () -> {
            com.qinghe.music163pro.util.WatchPopup.input(this, "页面字号（%）",
                    "100 为原始大小；确认后自动保存并生效", "%",
                    String.valueOf(com.qinghe.music163pro.util.UiScale.getFontPercent(this)), "确定", text -> {
                        try {
                            int v = Math.max(80, Math.min(200, Integer.parseInt(text.trim())));
                            com.qinghe.music163pro.util.UiScale.setFontPercent(this, v);
                            recreate();
                        } catch (NumberFormatException ignored) {
                        }
                    });
        });

        // 自定义字体（需求 2026-11-21）：入口暂时隐藏（功能代码保留，恢复时取消下面两行注释即可）
        // addRow("自定义字体",
        //         com.qinghe.music163pro.util.CustomFont.has(this) ? "已启用" : "系统默认",
        //         () -> startActivity(new Intent(this, FontSettingsActivity.class)));

        addSection("屏幕");
        addSwitchRow("屏幕常亮", "保持屏幕不熄灭",
                prefs.getBoolean("keep_screen_on", false),
                (btn, on) -> {
                    prefs.edit().putBoolean("keep_screen_on", on).apply();
                    if (on) {
                        getWindow().addFlags(
                                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    } else {
                        getWindow().clearFlags(
                                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    }
                });
        addSwitchRow("OLED 防烧屏", "主页面内容周期移位",
                prefs.getBoolean(PREF_OLED_BURN_PROTECTION, false),
                (btn, on) -> prefs.edit().putBoolean(PREF_OLED_BURN_PROTECTION, on).apply());

        addSection("播放页歌名");
        addSwitchRow("去曲师", "隐藏歌名末尾的「 / 曲师」",
                prefs.getBoolean(com.qinghe.music163pro.util.SongDisplay.PREF_HIDE_ARTIST, false),
                (btn, on) -> prefs.edit().putBoolean(
                        com.qinghe.music163pro.util.SongDisplay.PREF_HIDE_ARTIST, on).apply());
        addSwitchRow("去括号内容", "隐藏歌名里的「(Remix)」等括号内容",
                prefs.getBoolean(com.qinghe.music163pro.util.SongDisplay.PREF_STRIP_BRACKETS, false),
                (btn, on) -> prefs.edit().putBoolean(
                        com.qinghe.music163pro.util.SongDisplay.PREF_STRIP_BRACKETS, on).apply());

        addSection("歌词显示");
        final TextView originalFont = addValueRow("歌词字号·原文",
                com.qinghe.music163pro.util.LyricSettings.getOriginalFontSize(this) + " sp");
        bindFontInput(originalFont, 0);
        final TextView romajiFont = addValueRow("歌词字号·音译",
                com.qinghe.music163pro.util.LyricSettings.getRomanizationFontSize(this) + " sp");
        bindFontInput(romajiFont, 1);
        final TextView translationFont = addValueRow("歌词字号·翻译",
                com.qinghe.music163pro.util.LyricSettings.getTranslationFontSize(this) + " sp");
        bindFontInput(translationFont, 2);
        addSwitchRow("歌词底衬", "歌词文字后面的深色衬底",
                com.qinghe.music163pro.util.LyricSettings.isBackdropEnabled(this),
                (btn, on) -> com.qinghe.music163pro.util.LyricSettings.setBackdropEnabled(this, on));
        addRow("高级歌词翻译", "AI 词性着色 / 自动翻译", () ->
                startActivity(new Intent(this, LanguageLearningActivity.class)));
    }

    /** 2026-11-22：点击行弹输入框直接填字号（9~22 sp），不再「点一下加一、长按减一」。 */
    private void bindFontInput(TextView valueRow, final int which) {
        ((LinearLayout) valueRow.getParent()).setOnClickListener(v ->
                com.qinghe.music163pro.util.WatchPopup.input(this, "歌词字号（9~22 sp）",
                        "直接输入目标字号，确定后生效", "sp",
                        String.valueOf(fontSizeOf(which)), "确定", text -> {
                            try {
                                int target = Integer.parseInt(text.trim());
                                int guard = 0;
                                while (fontSizeOf(which) != target && guard++ < 30) {
                                    com.qinghe.music163pro.util.LyricSettings.stepFontSize(
                                            this, which, target > fontSizeOf(which) ? 1 : -1);
                                }
                                valueRow.setText(fontSizeOf(which) + " sp");
                            } catch (NumberFormatException ignored) {
                            }
                        }));
    }

    private int fontSizeOf(int which) {
        if (which == 1) {
            return com.qinghe.music163pro.util.LyricSettings.getRomanizationFontSize(this);
        }
        if (which == 2) {
            return com.qinghe.music163pro.util.LyricSettings.getTranslationFontSize(this);
        }
        return com.qinghe.music163pro.util.LyricSettings.getOriginalFontSize(this);
    }

    // ==================== 播放与音质 ====================

    private void buildPlayback() {
        addSection("音效");
        addRow("音效", "均衡器 " + (com.qinghe.music163pro.util.EqualizerController.isEnabled(this)
                        ? "已开启" : "已关闭") + " · 低音 / 响度增强",
                () -> startActivity(new Intent(this, EqualizerActivity.class)));

        // 2026-12-06：防误触模式 —— 未连接蓝牙耳机时禁止一切播放入口
        addSection("播放保护");
        addSwitchRow("防误触模式", "开启后，只有连接蓝牙耳机才能播放（快捷键 / 线控 / 播放键都拦）",
                com.qinghe.music163pro.util.MistouchPrefs.isEnabled(this),
                (btn, checked) ->
                        com.qinghe.music163pro.util.MistouchPrefs.setEnabled(this, checked));

        addSection("表冠");
        addSwitchRow("表冠调音量", "关闭后表冠不再调整音量",
                com.qinghe.music163pro.util.CrownVolumePrefs.isEnabled(this),
                (btn, checked) ->
                        com.qinghe.music163pro.util.CrownVolumePrefs.setEnabled(this, checked));
        addSwitchRow("表冠音量条", "关=横向音量条（与音量按钮一致），开=右侧竖向细条",
                com.qinghe.music163pro.util.CrownVolumePrefs.useVerticalBar(this),
                (btn, checked) ->
                        com.qinghe.music163pro.util.CrownVolumePrefs.setUseVerticalBar(this, checked));
        final TextView sens = addValueRow("表冠灵敏度",
                "×" + com.qinghe.music163pro.util.CrownVolumePrefs.getCustomSensitivity(this));
        ((LinearLayout) sens.getParent()).setOnClickListener(v ->
                com.qinghe.music163pro.util.WatchPopup.input(this,
                        "表冠灵敏度倍率", "1.0 为标准，0.1~5.0；越大转同样角度音量变化越多",
                        "×",
                        String.valueOf(com.qinghe.music163pro.util.CrownVolumePrefs
                                .getCustomSensitivity(this)),
                        "确定", text -> {
                            try {
                                float mult = Math.max(0.1f,
                                        Math.min(5.0f, Float.parseFloat(text.trim())));
                                com.qinghe.music163pro.util.CrownVolumePrefs
                                        .setCustomSensitivity(this, mult);
                                sens.setText("×" + mult);
                            } catch (NumberFormatException ignored) {
                            }
                        }));
        final TextView cap = addValueRow("表冠音量上限",
                com.qinghe.music163pro.util.CrownVolumePrefs.getMaxPercent(this) + "%");
        ((LinearLayout) cap.getParent()).setOnClickListener(v ->
                com.qinghe.music163pro.util.WatchPopup.input(this, "表冠音量上限（%）",
                        "10~100；到达后表冠不再加大音量（减小不受限）", "%",
                        String.valueOf(com.qinghe.music163pro.util.CrownVolumePrefs.getMaxPercent(this)),
                        "确定", text -> {
                            try {
                                int percent = Math.max(10, Math.min(100, Integer.parseInt(text.trim())));
                                com.qinghe.music163pro.util.CrownVolumePrefs.setMaxPercent(this, percent);
                                cap.setText(percent + "%");
                            } catch (NumberFormatException ignored) {
                            }
                        }));

        addSection("播放行为");
        addSwitchRow("随机歌序", "随机 / 列表顺序",
                prefs.getBoolean(PREF_RANDOM_SKIP_RANDOM, false),
                (btn, on) -> prefs.edit().putBoolean(PREF_RANDOM_SKIP_RANDOM, on).apply());
        addSwitchRow("跳过试听歌曲", "VIP 歌曲只播试听片段时自动跳下一首",
                prefs.getBoolean(PREF_SKIP_TRIAL_SONGS, false),
                (btn, on) -> prefs.edit().putBoolean(PREF_SKIP_TRIAL_SONGS, on).apply());
        addSwitchRow("手表接口解析", "使用手表接口解析音乐，可免费听部分 xtc 版可听的 VIP 歌曲",
                prefs.getBoolean(PREF_USE_WATCH_API, true),
                (btn, on) -> prefs.edit().putBoolean(PREF_USE_WATCH_API, on).apply());
        addSwitchRow("定时结束后退出 App", "倒计时结束时关闭应用",
                prefs.getBoolean(PREF_SLEEP_TIMER_EXIT_APP, false),
                (btn, on) -> prefs.edit().putBoolean(PREF_SLEEP_TIMER_EXIT_APP, on).apply());

        addSection("模式选择");
        final TextView modeRow = addValueRow("播放模式", playbackModeLabel());
        ((LinearLayout) modeRow.getParent()).setOnClickListener(v -> {
            boolean localOnly = prefs.getBoolean(
                    com.qinghe.music163pro.util.PlaybackMode.PREF_LOCAL_ONLY, false);
            boolean onlineOnly = prefs.getBoolean(
                    com.qinghe.music163pro.util.PlaybackMode.PREF_ONLINE_ONLY, false);
            boolean nextLocalOnly = !localOnly && !onlineOnly;
            boolean nextOnlineOnly = localOnly;
            prefs.edit()
                    .putBoolean(com.qinghe.music163pro.util.PlaybackMode.PREF_LOCAL_ONLY, nextLocalOnly)
                    .putBoolean(com.qinghe.music163pro.util.PlaybackMode.PREF_ONLINE_ONLY, nextOnlineOnly)
                    .apply();
            modeRow.setText(playbackModeLabel());
            com.qinghe.music163pro.util.UiKit.toast(this, "播放模式："
                    + playbackModeLabel());
        });
        final TextView favRow = addValueRow("收藏模式",
                prefs.getBoolean(PREF_FAV_MODE_CLOUD, false) ? "云端" : "本地");
        ((LinearLayout) favRow.getParent()).setOnClickListener(v -> {
            boolean next = !prefs.getBoolean(PREF_FAV_MODE_CLOUD, false);
            prefs.edit().putBoolean(PREF_FAV_MODE_CLOUD, next).apply();
            favRow.setText(next ? "云端" : "本地");
        });
        final TextView speedRow = addValueRow("变速模式", speedModeLabel());
        ((LinearLayout) speedRow.getParent()).setOnClickListener(v -> {
            // 2026-11-28：按「仅变音 → 仅变速 → 变音变速」的顺序循环
            int cur = prefs.getInt("speed_mode", 0);
            int next = cur == 2 ? 0 : cur == 0 ? 1 : 2;
            prefs.edit().putInt("speed_mode", next).apply();
            speedRow.setText(speedModeLabel());
        });
        final TextView sleepModeRow = addValueRow("定时计时口径", sleepTimerModeLabel());
        ((LinearLayout) sleepModeRow.getParent()).setOnClickListener(v -> {
            int cur = prefs.getInt(PREF_SLEEP_TIMER_MODE, SLEEP_TIMER_TOTAL);
            int next = cur == SLEEP_TIMER_TOTAL ? SLEEP_TIMER_NET
                    : cur == SLEEP_TIMER_NET ? SLEEP_TIMER_FINISH_TRACK : SLEEP_TIMER_TOTAL;
            prefs.edit().putInt(PREF_SLEEP_TIMER_MODE, next).apply();
            sleepModeRow.setText(sleepTimerModeLabel());
        });
    }

    private String playbackModeLabel() {
        boolean localOnly = prefs.getBoolean(
                com.qinghe.music163pro.util.PlaybackMode.PREF_LOCAL_ONLY, false);
        boolean onlineOnly = prefs.getBoolean(
                com.qinghe.music163pro.util.PlaybackMode.PREF_ONLINE_ONLY, false);
        if (localOnly) return "仅本机";
        if (onlineOnly) return "仅在线";
        return "本地与在线";
    }

    /**
     * 变速模式的显示名，与播放器实现一一对应（见 MusicPlayerManager#setSpeedMode）：
     * 0 = 速度变、音调不变 → 仅变速；1 = 两者都变 → 变音变速；2 = 只改音调 → 仅变音。
     */
    private String speedModeLabel() {
        switch (prefs.getInt("speed_mode", 0)) {
            case 1: return "变音变速";
            case 2: return "仅变音";
            default: return "仅变速";
        }
    }

    private String sleepTimerModeLabel() {
        switch (prefs.getInt(PREF_SLEEP_TIMER_MODE, SLEEP_TIMER_TOTAL)) {
            case SLEEP_TIMER_NET: return "播放净时长";
            case SLEEP_TIMER_FINISH_TRACK: return "放完当前曲";
            default: return "总时长";
        }
    }

    // ==================== 交互与浮层 ====================

    private void buildInteraction() {
        addSection("手势与返回");
        addSwitchRow("应用内左滑返回", "任意子页面从左往右滑返回上一页",
                prefs.getBoolean(com.qinghe.music163pro.util.BackGesture.KEY_ENABLED, true),
                (btn, on) -> prefs.edit().putBoolean(
                        com.qinghe.music163pro.util.BackGesture.KEY_ENABLED, on).apply());
        addSwitchRow("显示全局返回按钮", "左上角常驻的圆形返回按钮",
                prefs.getBoolean("show_back_button", true),
                (btn, on) -> prefs.edit().putBoolean("show_back_button", on).apply());
        // 2026-11-28：长按标题栏回主界面 / 标题栏上滑收起 / 多选栏滚动收起
        addSwitchRow("长按标题栏回主界面", "二级页长按标题栏一步回播放页",
                prefs.getBoolean(com.qinghe.music163pro.util.TitleBarLongPress.PREF_ENABLED, true),
                (btn, on) -> prefs.edit().putBoolean(
                        com.qinghe.music163pro.util.TitleBarLongPress.PREF_ENABLED, on).apply());
        addSwitchRow("标题栏上滑收起", "上滑收起标题栏，下滑或 2.5 秒后展开",
                prefs.getBoolean(com.qinghe.music163pro.util.TitleBarCollapse.PREF_ENABLED, true),
                (btn, on) -> prefs.edit().putBoolean(
                        com.qinghe.music163pro.util.TitleBarCollapse.PREF_ENABLED, on).apply());
        addSwitchRow("多选栏滚动收起", "多选时滚动列表只留「已选 N 首」一行",
                prefs.getBoolean(
                        com.qinghe.music163pro.util.MultiSelectController.PREF_SCROLL_COLLAPSE, true),
                (btn, on) -> prefs.edit().putBoolean(
                        com.qinghe.music163pro.util.MultiSelectController.PREF_SCROLL_COLLAPSE, on)
                        .apply());

        addSection("听歌识曲");
        // 2026-11-28：补上两种模式的差别说明
        final TextView recRow = addValueRow("识曲模式",
                "自动：每 3 秒尝试识别一次；手动：单击结束后才识别",
                recognitionModeLabel());
        ((LinearLayout) recRow.getParent()).setOnClickListener(v -> {
            int next = prefs.getInt(PREF_RECOGNITION_MODE, MODE_AUTO) == MODE_MANUAL
                    ? MODE_AUTO : MODE_MANUAL;
            prefs.edit().putInt(PREF_RECOGNITION_MODE, next).apply();
            recRow.setText(recognitionModeLabel());
        });

        addSection("歌词行为");
        final TextView scrollRow = addValueRow("滚动模式", lyricScrollModeLabel());
        ((LinearLayout) scrollRow.getParent()).setOnClickListener(v -> {
            int next = prefs.getInt(PREF_LYRIC_SCROLL_MODE, LYRIC_MODE_BLOCK) == LYRIC_MODE_BLOCK
                    ? LYRIC_MODE_FOLLOW : LYRIC_MODE_BLOCK;
            prefs.edit().putInt(PREF_LYRIC_SCROLL_MODE, next).apply();
            scrollRow.setText(lyricScrollModeLabel());
        });
        final TextView offsetRow = addValueRow("歌词偏移",
                prefs.getInt("lyric_offset_ms", 0) + " ms");
        ((LinearLayout) offsetRow.getParent()).setOnClickListener(v ->
                com.qinghe.music163pro.util.WatchPopup.input(this, "歌词偏移（毫秒）",
                        "正数让歌词提前，负数让歌词延后", "ms",
                        String.valueOf(prefs.getInt("lyric_offset_ms", 0)),
                        "确定", text -> {
                            try {
                                int offsetMs = Integer.parseInt(text.trim());
                                prefs.edit().putInt("lyric_offset_ms", offsetMs).apply();
                                offsetRow.setText(offsetMs + " ms");
                            } catch (NumberFormatException ignored) {
                            }
                        }));
        final TextView resumeRow = addValueRow("歌词恢复间隔",
                prefs.getInt(PREF_LYRIC_RESUME_INTERVAL, 3) + " 秒");
        ((LinearLayout) resumeRow.getParent()).setOnClickListener(v ->
                com.qinghe.music163pro.util.WatchPopup.input(this, "歌词恢复间隔（秒）",
                        "暂停/拖动后多久恢复自动滚动", "秒",
                        String.valueOf(prefs.getInt(PREF_LYRIC_RESUME_INTERVAL, 3)),
                        "确定", text -> {
                            try {
                                int s = Math.max(1, Math.min(30, Integer.parseInt(text.trim())));
                                prefs.edit().putInt(PREF_LYRIC_RESUME_INTERVAL, s).apply();
                                resumeRow.setText(s + " 秒");
                            } catch (NumberFormatException ignored) {
                            }
                        }));
    }

    private String recognitionModeLabel() {
        return prefs.getInt(PREF_RECOGNITION_MODE, MODE_AUTO) == MODE_MANUAL
                ? "手动" : "自动";
    }

    /** 2026-11-28：选项名改为「阻塞 / 每行」（原「分块 / 跟随」）。 */
    private String lyricScrollModeLabel() {
        return prefs.getInt(PREF_LYRIC_SCROLL_MODE, LYRIC_MODE_BLOCK) == LYRIC_MODE_FOLLOW
                ? "每行" : "阻塞";
    }

    // ==================== 数据与工具 ====================

    private void buildData() {
        addSection("存储");
        // 2026-11-28：清理缓存行显示实时占用（小字），菜单里多一个「清理整个缓存区」
        cacheSubView = addRowWithSub("清理缓存", "统计中…", this::showClearCacheMenu);
        refreshCacheStat();
        addRow("编辑更多页面", "自定义「更多」页显示项", () ->
                startActivity(new Intent(this, EditMoreActivity.class)));
        addRow("其它工具", "导出音乐 / 小天才模块", () ->
                startActivity(new Intent(this, SettingsActivity.class)));

        // 2026-11-29：更新方式从「关于」移到这里（它是常用设置，不该埋在关于里），
        // 且不再弹三个大按钮的浮层（小屏上过于挤压）——改成点一次行就切到下一个选项。
        addSection("更新");
        updatePolicyRow = addRowWithSub("更新方式", updatePolicyLabel(), this::cycleUpdatePolicy);
    }

    /** 点一次循环切换：自动安装 → 仅提示 → 手动 → 自动安装，不弹层。 */
    private void cycleUpdatePolicy() {
        final String[] values = {
                MainActivity.UPDATE_POLICY_AUTO,
                MainActivity.UPDATE_POLICY_NOTIFY,
                MainActivity.UPDATE_POLICY_MANUAL
        };
        final String[] labels = {"自动安装 · 发现新版自动下载安装",
                "仅提示 · 不自动下载安装", "手动 · 仅在本页点检测时检查"};
        String cur = prefs.getString(PREF_UPDATE_POLICY, MainActivity.UPDATE_POLICY_NOTIFY);
        int idx = indexOf(values, cur);
        int next = (idx + 1) % values.length;
        prefs.edit().putString(PREF_UPDATE_POLICY, values[next]).apply();
        if (updatePolicyRow != null) {
            updatePolicyRow.setText(updatePolicyLabel());
        }
        com.qinghe.music163pro.util.UiKit.toast(this, "更新方式：" + labels[next]);
    }

    /** 清理缓存行的小字控件（要在统计完成后原地改字）。 */
    private TextView cacheSubView;
    /** 最近一次统计结果的文案（菜单标题里复用，避免再遍历一次磁盘）。 */
    private String cacheStatText = "";

    /**
     * 清理缓存菜单。
     *
     * <p>原有的三项（元信息索引 / 本地音乐列表缓存 / 全部清理）之外，新增「清理整个缓存区」——
     * 直接清 app 私有 cacheDir 与历史更新包（见 {@link com.qinghe.music163pro.util.CacheManager}）。
     * 「全部清理」= 三项一起，因此也包含整区清理。</p>
     */
    private void showClearCacheMenu() {
        com.qinghe.music163pro.util.WatchMenuDialog.show(this, "清理缓存",
                new String[]{"清理元信息索引", "清理本地音乐列表缓存",
                        "清理整个缓存区" + (cacheStatText.isEmpty() ? "" : "（" + cacheStatText + "）"),
                        "全部清理"},
                index -> {
                    boolean all = index == 3;
                    boolean metaIndex = index == 0 || all;
                    boolean listCache = index == 1 || all;
                    boolean whole = index == 2 || all;
                    if (metaIndex) {
                        com.qinghe.music163pro.util.LocalMetadataIndex.clear(this);
                    }
                    if (listCache) {
                        com.qinghe.music163pro.util.LocalMusicCache.invalidate(this);
                        com.qinghe.music163pro.util.LocalLibraryCache.clear();
                    }
                    if (whole) {
                        clearWholeCacheArea();
                    } else {
                        Toast.makeText(this, "已清理，下次进入本地音乐会重新扫描",
                                Toast.LENGTH_SHORT).show();
                    }
                    refreshCacheStat();
                });
    }

    /** 清 app 私有缓存目录 + 历史更新包（含内存封面缓存），后台执行。 */
    private void clearWholeCacheArea() {
        new Thread(() -> {
            final boolean ok = com.qinghe.music163pro.util.CacheManager
                    .clearAll(getApplicationContext());
            runOnUiThread(() -> {
                if (isFinishing()) {
                    return;
                }
                com.qinghe.music163pro.util.UiKit.toast(this,
                        ok ? "已清理整个缓存区" : "部分缓存文件清理失败，请重试");
            });
        }, "clear-cache").start();
    }

    /** 后台统计缓存占用，回来后写成「占用 12.3 MB · 56 个文件」这种小字。 */
    private void refreshCacheStat() {
        final TextView target = cacheSubView;
        new Thread(() -> {
            final com.qinghe.music163pro.util.CacheManager.CacheStat stat =
                    com.qinghe.music163pro.util.CacheManager.getStat(getApplicationContext());
            final String text = "占用 "
                    + com.qinghe.music163pro.util.CacheManager.formatSize(stat.getTotalBytes())
                    + " · " + stat.fileCount + " 个文件";
            runOnUiThread(() -> {
                cacheStatText = text;
                if (!isFinishing() && target != null) {
                    target.setText(text);
                }
            });
        }, "cache-stat").start();
    }

    // ==================== 关于 ====================

    private void buildAbout() {
        addSection("应用");
        // 2026-12-07 修「点检测更新永远提示发现新版本」：这里原来直接跳 UpdateActivity
        //（页面标题就是「发现新版本」），根本没做版本比较。改为先拉清单、用
        // UpdateChecker.VersionInfo.isLatest()（版本名日期码比较）判定，
        // 已是最新就 Toast，确实有新版才进更新页（与旧设置页 checkUpdateManually 同一套逻辑）。
        addRow("检测更新", "检查是否有新版本", this::checkUpdateManually);
        // 2026-11-29：「更新方式」已移到「数据与工具」页，这里是关于页不再重复。
        addRow("帮助", "使用说明", () ->
                startActivity(new Intent(this, HelpActivity.class)));
        addRow("关于", "版本信息与作者", () ->
                startActivity(new Intent(this, AboutActivity.class)));
        addRow("开源信息", "第三方库许可", () ->
                startActivity(new Intent(this, OpenSourceActivity.class)));
    }

    /** 手动检测更新：先比版本再决定进更新页还是提示已最新（修复 2026-12-07）。 */
    private void checkUpdateManually() {
        com.qinghe.music163pro.util.UiKit.toast(this, "正在检测更新...");
        com.qinghe.music163pro.util.UpdateChecker.checkVersionInfo(this,
                new com.qinghe.music163pro.util.UpdateChecker.VersionCheckCallback() {
                    @Override
                    public void onResult(com.qinghe.music163pro.util.UpdateChecker.VersionInfo info) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (info.isLatest()) {
                            com.qinghe.music163pro.util.UiKit.toast(
                                    SettingsPageActivity.this, "当前已是最新版本");
                        } else {
                            Intent intent = new Intent(SettingsPageActivity.this,
                                    UpdateActivity.class);
                            if (info.getVersionName() != null
                                    && !info.getVersionName().trim().isEmpty()) {
                                intent.putExtra("target_version_name",
                                        info.getVersionName().trim());
                            }
                            startActivity(intent);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        com.qinghe.music163pro.util.UiKit.toast(
                                SettingsPageActivity.this, "检测失败: " + error);
                    }
                });
    }

    /** 读当前更新策略对应的说明文字。 */
    private String updatePolicyLabel() {
        String p = prefs.getString(PREF_UPDATE_POLICY, MainActivity.UPDATE_POLICY_NOTIFY);
        if (MainActivity.UPDATE_POLICY_AUTO.equals(p)) {
            return "自动安装 · 发现新版自动下载安装";
        }
        if (MainActivity.UPDATE_POLICY_MANUAL.equals(p)) {
            return "手动 · 仅在本页点检测时检查";
        }
        return "仅提示 · 不自动下载安装";
    }

    private static int indexOf(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equals(v)) return i;
        }
        return 0;
    }

    /** 首次进入设置时弹一次「简介可展开」的提示；5 秒倒计时内不可关闭。 */
    private void showExpandHintOnce() {
        try {
            if (prefs.getBoolean("settings_expand_hint_shown", false)) {
                return;
            }
            prefs.edit().putBoolean("settings_expand_hint_shown", true).apply();
            getWindow().getDecorView().postDelayed(this::showExpandHintDialog, 600L);
        } catch (Throwable ignored) {
        }
    }

    /** 提示弹窗：5 秒倒计时结束后才出现「知道了」并允许关闭。 */
    private void showExpandHintDialog() {
        if (isFinishing()) {
            return;
        }
        final android.app.Dialog dialog = new android.app.Dialog(this,
                android.R.style.Theme_Translucent_NoTitleBar);
        final android.widget.LinearLayout card = new android.widget.LinearLayout(this);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        card.setBackground(com.qinghe.music163pro.util.UiKit.dialogCard(this));
        int pad = dpToPx(16);
        card.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("小提示");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        card.addView(title);

        TextView body = new TextView(this);
        body.setText("较长的说明会折叠成一行，点灰色小字本身即可展开完整说明；"
                + "短说明（含数值）直接显示一行，不折叠。");
        body.setTextColor(com.qinghe.music163pro.util.UiKit.COLOR_TEXT_MUTED);
        body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        android.widget.LinearLayout.LayoutParams bodyLp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dpToPx(8);
        card.addView(body, bodyLp);

        final TextView countdown = new TextView(this);
        countdown.setText("5 秒后可关闭");
        countdown.setTextColor(0xFF888888);
        countdown.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        countdown.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams cLp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dpToPx(10);
        card.addView(countdown, cLp);

        final TextView ok = new TextView(this);
        ok.setText("知道了");
        ok.setTextColor(com.qinghe.music163pro.util.UiKit.COLOR_ACCENT);
        ok.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        ok.setGravity(android.view.Gravity.CENTER);
        ok.setPadding(0, dpToPx(10), 0, dpToPx(10));
        ok.setVisibility(android.view.View.GONE);
        android.widget.LinearLayout.LayoutParams okLp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        okLp.topMargin = dpToPx(8);
        card.addView(ok, okLp);
        ok.setOnClickListener(v -> dialog.dismiss());

        android.widget.FrameLayout wrapper = new android.widget.FrameLayout(this);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cardW = Math.min((int) (screenW * 0.9f), screenW - dpToPx(12));
        android.widget.FrameLayout.LayoutParams cardLp = new android.widget.FrameLayout.LayoutParams(
                cardW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = android.view.Gravity.CENTER;
        wrapper.addView(card, cardLp);
        dialog.setContentView(wrapper);
        // 5 秒内：无按钮、返回键无效、点外部无效
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();

        final android.os.Handler handler = new android.os.Handler(
                android.os.Looper.getMainLooper());
        final int[] remain = {5};
        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                remain[0]--;
                if (remain[0] > 0) {
                    countdown.setText(remain[0] + " 秒后可关闭");
                    handler.postDelayed(this, 1000L);
                } else {
                    countdown.setVisibility(android.view.View.GONE);
                    ok.setVisibility(android.view.View.VISIBLE);
                    dialog.setCancelable(true);
                    dialog.setCanceledOnTouchOutside(true);
                }
            }
        };
        handler.postDelayed(tick, 1000L);
    }

    // ==================== 行构建 ====================

    private void addTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(0, dpToPx(4), 0, dpToPx(10));
        // 2026-11-22：页标题同样自适应（「外观与显示」这类四字标题在窄屏上也会被裁）
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            t.setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        container.addView(t);
        com.qinghe.music163pro.util.WatchBackButton.applyTitleBarInset(this, t);
    }


    /**
     * 分类下的引导性简介（2026-12-07 按 M3E 收紧）。
     *
     * <p>原来「不截断、完整显示」：一段 20~30 字的简介在 224dp 高的表盘上要占掉
     * 三四行，进页面第一屏几乎全是灰字。现在收成<b>最多两行 + 省略号</b>，
     * 点一下展开完整内容（与设置项说明同一套交互），把首屏让给真正能点的设置行。</p>
     */
    private void addTitleIntro(String intro) {
        TextView t = new TextView(this);
        t.setText(intro);
        t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10.5f);
        t.setPadding(dpToPx(4), 0, dpToPx(4), dpToPx(6));
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setOnClickListener(v -> {
            boolean expanded = t.getMaxLines() != Integer.MAX_VALUE;
            t.setMaxLines(expanded ? Integer.MAX_VALUE : 2);
            t.setEllipsize(expanded ? null : android.text.TextUtils.TruncateAt.END);
        });
        container.addView(t);
    }

    /** 各分类的引导简介文案。 */
    private String introOf(String p) {
        switch (p) {
            case "playback": return "均衡器、表冠调音量、随机切歌、试听跳过、解析接口、定时退出、播放/收藏/变速/计时模式";
            case "interaction": return "左滑返回、全局返回按钮、识曲模式、歌词滚动模式与偏移校准";
            case "data": return "缓存清理、导出、Cookie、开源信息";
            case "about": return "版本信息、检测更新、开源许可";
            default: return "主题、背景、界面缩放与字号、屏幕常亮与防烧屏、播放页歌名显示、歌词字号与底衬";
        }
    }

    /** 小标题（需求 2026-11-21：设置页冗余标题已清理，不再渲染；方法保留避免改调用点）。 */
    private void addSection(String name) {
        // no-op
    }

    /** 加一行并返回它的副标题 TextView，便于原地刷新（不重建整页）。 */
    private TextView addRefreshableRow(String title, String sub, Runnable action) {
        LinearLayout row = buildRow(title, sub);
        row.setOnClickListener(v -> action.run());
        container.addView(row);
        return (TextView) row.getChildAt(row.getChildCount() - 1);
    }

    private void addRow(String title, String sub, Runnable action) {
        LinearLayout row = buildRow(title, sub);
        row.setOnClickListener(v -> action.run());
        container.addView(row);
    }

    /**
     * 和 {@link #addRow} 一样，但把「说明那一行」返回给调用方，方便之后原地改文字
     * （2026-11-28：清理缓存要显示实时占用）。这类动态说明一律**不折叠**，
     * 否则它会把整行的点击吃掉 —— 行本身是要点的按钮。
     */
    private TextView addRowWithSub(String title, String sub, Runnable action) {
        LinearLayout row = buildRow(title, sub, false);
        row.setOnClickListener(v -> action.run());
        container.addView(row);
        // buildRow 的两个子 View 依次是标题、说明
        return row.getChildCount() > 1 ? (TextView) row.getChildAt(1) : null;
    }

    /** 「标题 + 副标题 + MD3 开关」行（需求 2026-11-21：纯开关不再用「开/关」文字指示）。 */
    private void addSwitchRow(String title, String sub, boolean initial,
                              android.widget.CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(16), dpToPx(7), dpToPx(16), dpToPx(7));
        row.setMinimumHeight(dpToPx(52));
        row.setBackground(rippleBackground());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dpToPx(6);
        row.setLayoutParams(rp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        t.setSingleLine(true);
        // 2026-11-22：开关行的标题也要自适应 —— 手表窄屏上开关占了宽度，长标题会被裁出半个字
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            t.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        textCol.addView(t);
        textCol.addView(makeDescriptionText(sub));
        row.addView(textCol);

        com.google.android.material.materialswitch.MaterialSwitch sw =
                new com.google.android.material.materialswitch.MaterialSwitch(this);
        sw.setTextOn("");
        sw.setTextOff("");
        sw.setScaleX(0.8f);
        sw.setScaleY(0.8f);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener(l);
        row.addView(sw);

        row.setOnClickListener(v -> sw.toggle());
        container.addView(row);
    }

    private TextView addValueRow(String title, String initialValue) {
        return addValueRow(title, null, initialValue);
    }

    /**
     * 带说明的「标题 + 说明 + 右侧数值」行（2026-11-28：识曲模式这类需要解释的取值项）。
     * sub 传 null 时与 {@link #addValueRow(String, String)} 完全一致。
     */
    private TextView addValueRow(String title, String sub, String initialValue) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(16), dpToPx(7), dpToPx(16), dpToPx(7));
        row.setMinimumHeight(dpToPx(52));
        row.setBackground(rippleBackground());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dpToPx(6);
        row.setLayoutParams(rp);
        row.setClickable(true);
        row.setFocusable(true);

        if (sub == null || sub.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(title);
            t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            t.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            t.setSingleLine(true);
            row.addView(t);
        } else {
            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView t = new TextView(this);
            t.setText(title);
            t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            t.setSingleLine(true);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                t.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1,
                        android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            textCol.addView(t);
            textCol.addView(makeDescriptionText(sub));
            row.addView(textCol);
        }

        TextView value = new TextView(this);
        value.setText(initialValue);
        value.setTextColor(ThemeManager.accentColor(this));
        value.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        value.setSingleLine(true);
        row.addView(value);

        container.addView(row);
        return value;
    }

    private LinearLayout buildRow(String title, String sub) {
        return buildRow(title, sub, true);
    }

    /**
     * @param foldable 说明文字是否允许「一行省略 → 点开」；动态/数值类说明传 false，
     *                 这样整行都保持可点（点哪儿都触发这一行的动作）。
     */
    private LinearLayout buildRow(String title, String sub, boolean foldable) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dpToPx(16), dpToPx(7), dpToPx(16), dpToPx(7));
        row.setMinimumHeight(dpToPx(52));
        row.setBackground(rippleBackground());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dpToPx(6);
        row.setLayoutParams(rp);
        row.setClickable(true);
        row.setFocusable(true);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        t.setSingleLine(true);
        // 2026-11-22：标题超宽时自动缩小字号，避免出现「半个汉字」的裁切
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            t.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        row.addView(t);

        TextView s = makeDescriptionText(sub, foldable);
        row.addView(s);
        return row;
    }

    /**
     * 设置项下方的灰色说明文字（2026-11-27 需求）。
     *
     * <p>「轻触展开」上线后有明显副作用：说明文字默认是整行宽（LinearLayout 里
     * match_parent），点行内下半部分全被它吃掉，设置项本体反而不好点。现在按长度分流：</p>
     * <ul>
     *   <li><b>短文案</b>（少于 {@link #SHORT_DESC_MAX} 字，含「320 dpi」这类纯数值）：
     *       单行显示，<b>不折叠、也不设点击监听</b> —— 点击照旧落到整行按钮上；</li>
     *   <li><b>长文案</b>：保持「一行省略 → 点开完整说明」，但可点区域收窄到
     *       文字本身的宽度（WRAP_CONTENT），行内其余位置仍然点得动。</li>
     * </ul>
     */
    private TextView makeDescriptionText(String sub) {
        return makeDescriptionText(sub, true);
    }

    private TextView makeDescriptionText(String sub, boolean foldable) {
        String text = sub == null ? "" : sub;
        TextView s = new TextView(this);
        s.setText(text);
        s.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this));
        s.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10.5f);
        s.setPadding(0, dpToPx(2), 0, 0);
        if (!foldable || text.length() < SHORT_DESC_MAX) {
            s.setSingleLine(true);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            return s;
        }
        s.setMaxLines(1);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // 宽度只包住文字：否则 WRAP 之外的行内区域也会进这个 TextView 的点击区
        s.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        s.setOnClickListener(v -> {
            boolean expanded = s.getMaxLines() != Integer.MAX_VALUE;
            s.setMaxLines(expanded ? Integer.MAX_VALUE : 1);
            s.setEllipsize(expanded ? null : android.text.TextUtils.TruncateAt.END);
        });
        return s;
    }

    /** 2026-11-22：行背景缓存 —— 缓存 ConstantState，每行 newDrawable()：
     *  各行共享内部常量（省内存省构造），但状态彼此独立（涟漪各自正常）。
     *  之前直接缓存 Drawable 实例 + mutate() 是错的：mutate() 只复制一次，
     *  后续所有行拿到的是同一个对象，涟漪永远只出现在最后设置的行上。 */
    private android.graphics.drawable.Drawable.ConstantState rowBackgroundState;

    private android.graphics.drawable.Drawable rippleBackground() {
        if (rowBackgroundState != null) {
            return rowBackgroundState.newDrawable(getResources());
        }
        android.graphics.drawable.GradientDrawable body = new android.graphics.drawable.GradientDrawable();
        body.setColor(0xFF1E1F24);
        body.setCornerRadius(dpToPx(20));
        android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dpToPx(20));
        android.graphics.drawable.RippleDrawable ripple =
                new android.graphics.drawable.RippleDrawable(
                        android.content.res.ColorStateList.valueOf(
                                UiKit.withAlpha(ThemeManager.accentColor(this), 0x33)),
                        body, mask);
        rowBackgroundState = ripple.getConstantState();
        return ripple;
    }
}
