package com.qinghe.music163pro.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qinghe.music163pro.R;
import com.qinghe.music163pro.util.ThemeManager;
import com.qinghe.music163pro.util.UiKit;

/**
 * 设置首页（需求 2026-11-21 重构）：把所有设置项按「外观 / 播放 / 交互 / 数据 / 关于」分成五类，
 * 不再把所有开关都塞进一个「开关选项」页。
 */
public class SettingsHomeActivity extends BaseWatchActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getResources().getColor(R.color.bg_dark));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(16));
        scroll.addView(root, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(4), 0, dpToPx(10));
        root.addView(title);        com.qinghe.music163pro.util.WatchBackButton.applyTitleBarInset(this, title);


        root.addView(category("外观与显示", "主题、缩放、背景",
                R.drawable.ic_wb_sunny, v -> open("appearance")));
        root.addView(category("播放与音质", "模式、均衡器",
                R.drawable.ic_music_note, v -> open("playback")));
        root.addView(category("交互与浮层", "返回手势、歌词",
                R.drawable.ic_tune, v -> open("interaction")));
        root.addView(category("数据与工具", "缓存、导出、更多页",
                R.drawable.ic_insert_drive_file, v -> open("data")));
        root.addView(category("关于", "更新、帮助、开源",
                R.drawable.ic_info, v -> open("about")));

        setContentView(scroll);
    }

    private void open(String page) {
        android.content.Intent i = new android.content.Intent(this, SettingsPageActivity.class);
        i.putExtra(SettingsPageActivity.EXTRA_PAGE, page);
        startActivity(i);
    }

    /**
     * 一个分类卡片（2026-12-06 按 M3E 重做）。
     *
     * <p>M3E 的列表项是「前导图标 + 标题/副标题 + 尾部指示箭头」，左右各留 16dp，
     * 卡片圆角 20dp（与全站 m3_corner_l 一致）。这里补上前导图标与箭头，
     * 副标题收成单行省略 —— 原来两行副标题把卡片撑得很高，滚一屏看不全 5 类。</p>
     */
    private LinearLayout category(String name, String sub, int iconRes, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(12), dpToPx(8), dpToPx(10), dpToPx(8));
        row.setMinimumHeight(dpToPx(56));
        row.setBackground(rippleBackground());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dpToPx(6);
        row.setLayoutParams(rp);
        row.setClickable(true);
        row.setFocusable(true);

        // 前导图标：34dp 主色淡底圆 + 18dp 主色图标（M3E 的 leading icon 容器）
        android.widget.FrameLayout iconWrap = new android.widget.FrameLayout(this);
        android.graphics.drawable.GradientDrawable circleBg =
                new android.graphics.drawable.GradientDrawable();
        circleBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circleBg.setColor(UiKit.withAlpha(ThemeManager.accentColor(this), 0x2E));
        iconWrap.setBackground(circleBg);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(dpToPx(34), dpToPx(34));
        iconWrap.setLayoutParams(wrapLp);

        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(
                ThemeManager.accentColor(this)));
        android.widget.FrameLayout.LayoutParams iconLp =
                new android.widget.FrameLayout.LayoutParams(dpToPx(18), dpToPx(18));
        iconLp.gravity = android.view.Gravity.CENTER;
        iconWrap.addView(icon, iconLp);
        row.addView(iconWrap);

        // 标题 + 副标题
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textsLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textsLp.setMarginStart(dpToPx(10));
        row.addView(texts, textsLp);

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurface(this));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(t);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this));
        s.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10.5f);
        s.setSingleLine(true);          // 单行：5 类要一屏看全，超长由省略号收尾
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        s.setPadding(0, dpToPx(1), 0, 0);
        texts.addView(s);

        // 尾部箭头（用返回箭头翻转，工程里没有 chevron 资源）
        android.widget.ImageView chevron = new android.widget.ImageView(this);
        chevron.setImageResource(R.drawable.ic_arrow_back);
        chevron.setRotation(180f);
        chevron.setImageAlpha(0x66);
        chevron.setImageTintList(android.content.res.ColorStateList.valueOf(
                com.qinghe.music163pro.util.ThemeManager.onSurfaceVariant(this)));
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(dpToPx(16), dpToPx(16));
        chLp.setMarginStart(dpToPx(6));
        row.addView(chevron, chLp);

        row.setOnClickListener(l);
        return row;
    }

    /** 深色圆角 + 运行时主题色涟漪（跟随自定义 hex）；圆角 20dp 对齐 M3E 卡片。 */
    private android.graphics.drawable.Drawable rippleBackground() {
        android.graphics.drawable.GradientDrawable body = new android.graphics.drawable.GradientDrawable();
        body.setColor(0xFF1E1F24);
        body.setCornerRadius(dpToPx(20));
        android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dpToPx(20));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        UiKit.withAlpha(ThemeManager.accentColor(this), 0x33)),
                body, mask);
    }
}
