package com.qinghe.music163pro.util;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.qinghe.music163pro.R;

/**
 * 「听 B 站」模块的统一 UI 构件（2026-12-07 二次重构）。
 *
 * <h3>为什么单独抽一套</h3>
 * <p>B 站相关的 8 个页面原来各写一份标题栏和列表行：标题栏是 {@code px(80)} 的高栏里塞一个
 * 30dp 返回箭头（比内容行还高，把首屏内容顶掉一截）、行背景用 surfaceContainerHigh 平涂
 * （没有按下反馈、圆角也不统一）、字号 16/13/12/11/10 混着用。跟主 App 的 M3E 卡片语言
 * 完全不是一回事。</p>
 *
 * <h3>现在的一套</h3>
 * <ul>
 *   <li><b>页面骨架</b>：{@link #page} 统一 10dp 内边距，{@link #header} 统一居中标题
 *       （左上角返回交给全局浮动的 {@link WatchBackButton}，不再每页自绘一条高栏）；</li>
 *   <li><b>卡片</b>：{@link #cardBg} 20dp 圆角 + 主题涟漪，颜色取 {@code surfaceContainerHigh}，
 *       换主题自动跟随；</li>
 *   <li><b>视频行</b>：{@link #videoRow} 圆底播放标记 + 标题（≤2 行）+ 元信息 + 尾部箭头，
 *       当前播放项高亮（{@code active}）；</li>
 *   <li><b>动作行</b>：{@link #actionRow} 与设置首页同构（34dp 圆底图标 + 标题/副标题 + 箭头）；</li>
 *   <li><b>输入行</b>：{@link #input} 胶囊输入框（左内嵌放大镜）+ {@link #inputRow} 右侧胶囊按钮；</li>
 *   <li><b>文本行</b>：{@link #textRow} 搜索历史 / 联想词（可带尾部删除键）；</li>
 *   <li><b>按钮</b>：{@link #primaryButton} / {@link #ghostButton} 36dp 胶囊，与全站一致。</li>
 * </ul>
 *
 * <p>所有尺寸走 {@link #px} 换算（跟随全局界面缩放），颜色一律取主题色 —— 换设备、换主题
 * 都不需要改这里。</p>
 */
public final class BilibiliUi {

    /** 卡片圆角（与全站 m3_corner_l 一致）。 */
    private static final int CARD_RADIUS_DP = 20;
    /** 行间距。 */
    private static final int ROW_GAP_DP = 6;
    /** 页面左右内边距。 */
    private static final int PAGE_PADDING_DP = 10;
    /** 输入框 / 输入行高度。 */
    private static final int INPUT_HEIGHT_DP = 34;
    /** 文本行最小高度（触控目标下限）。 */
    private static final int TEXT_ROW_MIN_DP = 44;

    private BilibiliUi() {
    }

    public static int px(Activity a, int dp) {
        float density = a.getResources().getDisplayMetrics().density;
        if (density <= 0f) {
            density = 1f;
        }
        return (int) (dp * density + 0.5f);
    }

    // ==================== 卡片底 ====================

    /** 卡片底：20dp 圆角 + 主题色涟漪（按下态跟随主题，不露直角）。 */
    public static Drawable cardBg(Activity a) {
        return roundedRipple(a, ThemeManager.surfaceContainerHigh(a), CARD_RADIUS_DP, 0x33);
    }

    /** 高亮卡片底（当前播放项 / 选中项）。 */
    public static Drawable activeCardBg(Activity a) {
        return roundedRipple(a,
                blend(ThemeManager.surfaceContainerHigh(a),
                        UiKit.withAlpha(ThemeManager.accentColor(a), 0x33)),
                CARD_RADIUS_DP, 0x33);
    }

    /**
     * 生成「圆角 + 涟漪」的背景。
     *
     * @param alpha255 涟漪色透明度（0~255），与主色相乘
     */
    private static Drawable roundedRipple(Activity a, int color, int radiusDp, int alpha255) {
        GradientDrawable body = new GradientDrawable();
        body.setColor(color);
        body.setCornerRadius(px(a, radiusDp));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(px(a, radiusDp));
        return new RippleDrawable(
                ColorStateList.valueOf(UiKit.withAlpha(ThemeManager.accentColor(a), alpha255)),
                body, mask);
    }

    /** 把带透明度的前景色叠到不透明底色上（用于「卡片 + 一层主色」的高亮底）。 */
    private static int blend(int base, int overlay) {
        float a = ((overlay >>> 24) & 0xFF) / 255f;
        int r = Math.round(((overlay >> 16) & 0xFF) * a + ((base >> 16) & 0xFF) * (1 - a));
        int g = Math.round(((overlay >> 8) & 0xFF) * a + ((base >> 8) & 0xFF) * (1 - a));
        int b = Math.round((overlay & 0xFF) * a + (base & 0xFF) * (1 - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // ==================== 页面骨架 ====================

    /**
     * 页面根容器：竖直排列、10dp 左右内边距、6dp 上内边距（让标题与浮动返回按钮同轴）。
     *
     * <p>圆屏上四边统一收进内接正方形（{@link RoundScreen#inset}），保证没有任何内容
     * 落到表盘圆角外 —— 方屏设备该值恒为 0，布局与原来完全一致。</p>
     */
    public static LinearLayout page(Activity a) {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        // 只留基础内边距：圆屏的安全区不靠 padding 实现 —— 列表要铺满，靠 padding 会把
        // 列表一起缩窄，而负 margin 又会在嵌套容器里被裁掉（实测行尾箭头只露 13px）。
        // 所以：列表满宽；标题/按钮/卡片各自加 {@link #safeMargins} 的左右外边距。
        root.setPadding(px(a, PAGE_PADDING_DP), px(a, 6),
                px(a, PAGE_PADDING_DP), px(a, PAGE_PADDING_DP));
        return root;
    }

    /**
     * 固定控件（标题 / 按钮 / 输入行 / 卡片）在圆屏上再收进内接正方形。
     *
     * <p>用<b>正</b>外边距实现，不用 padding、更不用负 margin：这些控件是固定不滚动的，
     * 一旦渲染到圆外就点不到，必须落在安全区里；正 margin 只是把它们往里推，
     * 任何容器都不会裁。</p>
     */
    public static void safeMargins(Activity a, View v) {
        int inset = RoundScreen.inset(a);
        if (inset <= 0 || v == null) {
            return;
        }
        int extra = Math.max(0, inset - px(a, PAGE_PADDING_DP));
        if (extra == 0) {
            return;
        }
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (!(raw instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) raw;
        lp.leftMargin += extra;
        lp.rightMargin += extra;
        v.setLayoutParams(lp);
    }

    /**
     * 页面标题行，按屏幕形状自动选形态：
     * <ul>
     *   <li><b>圆屏</b>：内联返回箭头 + 居中标题（{@link #titleBar}）——
     *       浮动返回按钮在圆屏上落在圆外，点不到也看不见；</li>
     *   <li><b>方屏 / 圆角矩形</b>：居中标题，左上角返回交给全局浮动按钮（{@link #header}）。</li>
     * </ul>
     *
     * <p>与 {@link #useInlineBack} 必须成对使用：那边的返回值决定
     * {@code shouldShowBackButton()}。</p>
     */
    public static View titleRow(Activity a, String title) {
        return useInlineBack(a) ? titleBar(a, title) : header(a, title);
    }

    /** 标题行是否自带返回箭头（= 圆屏，此时不要挂浮动返回按钮）。 */
    public static boolean useInlineBack(Activity a) {
        return RoundScreen.isRound(a);
    }

    /**
     * 页面标题：居中、不占额外高度（左上角返回由全局浮动按钮承担）。
     *
     * <p>{@link WatchBackButton#applySingleRowTitleBarInset} 只保留「按钮底边」这一条竖直
     * 占位，横向不再把整行推歪 —— 取代原来每页自绘的 80px 高标题栏。</p>
     */
    public static TextView header(Activity a, String title) {
        TextView tv = centerTitle(a, title);
        // 只做**竖直**占位（保证紧跟着的列表不被浮动返回按钮压住），横向一律不避让 ——
        // 标题在整屏宽度上居中，这才是 M3E 的顶栏口径。
        //
        // 为什么不直接用 WatchBackButton.applySingleRowTitleBarInset：那个入口会把
        // paddingStart 撑到「按钮宽 + 2×外边距」，然后靠 alignTitleStart 把占位压回去，
        // 而 alignTitleStart 只认**资源 id 里带 title** 的 TextView —— 这里是代码里动态建的
        // 标题（无 id），压不回去，标题于是被挤到按钮右侧，明明是居中却看着偏右。
        int reserved = Math.max(px(a, 26), WatchBackButton.getReservedTopHeight(a));
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, reserved));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(false);
        tv.setMaxLines(2);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        safeMargins(a, tv);
        fitTitle(tv, 11f);
        return tv;
    }

    /**
     * 圆屏专用标题栏：内联返回箭头 + 居中标题。
     *
     * <p>圆屏上浮动返回按钮落在圆外（点不到也看不见），返回入口必须进到内容里；
     * 箭头与标题同处一行，44dp 高，左右各留一个等宽占位让标题真正居中。</p>
     */
    public static LinearLayout titleBar(Activity a, String title) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(a, 44)));

        ImageView back = new ImageView(a);
        back.setLayoutParams(new LinearLayout.LayoutParams(px(a, 30), px(a, 30)));
        back.setPadding(px(a, 6), px(a, 6), px(a, 6), px(a, 6));
        back.setImageResource(R.drawable.ic_arrow_back);
        back.setImageTintList(ColorStateList.valueOf(ThemeManager.onSurface(a)));
        back.setBackground(roundedRipple(a, 0x00000000, 999, 0x33));
        back.setContentDescription(a.getString(R.string.back));
        back.setOnClickListener(v -> a.onBackPressed());
        bar.addView(back);

        TextView tv = new TextView(a);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(px(a, 4));
        tv.setLayoutParams(tlp);
        // 圆屏上标题左对齐（M3 顶栏口径）：安全区只有 268px 宽，再给右侧留 30dp 等宽占位
        // 标题就只剩三分之二字宽，「从BV号打开」这种 7 个字都要省略。
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        tv.setText(title);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTextColor(ThemeManager.onSurface(a));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        bar.addView(tv);
        safeMargins(a, bar);
        fitTitle(tv, 11f);
        return bar;
    }


    /**
     * 标题放不下就等比缩小（下限 11sp），不直接省略。
     *
     * <p>视频标题、收藏夹名都是运行时填进来的，长一点就只剩「…」；这里按
     * {@link android.graphics.Paint#measureText} 实测宽度缩放 —— 与本项目
     * {@code MoreActivity.fitLabelSize} 同一套做法（XML 的 autoSize 在本机不生效）。</p>
     */
    static void fitTitle(final TextView tv, final float minSp) {
        if (tv == null) {
            return;
        }
        tv.post(() -> {
            CharSequence text = tv.getText();
            int available = tv.getWidth() - tv.getPaddingStart() - tv.getPaddingEnd();
            if (text == null || available <= 0) {
                return;
            }
            float current = tv.getTextSize();
            float needed = tv.getPaint().measureText(text.toString());
            int lines = Math.max(1, tv.getMaxLines());
            if (needed <= (float) available * lines || current <= 0f) {
                return;
            }
            float minPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, minSp,
                    tv.getResources().getDisplayMetrics());
            float target = Math.max(minPx, current * available / needed);
            if (target < current) {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, target);
            }
        });
    }

    /** 主 App 统一的浮动返回按钮页面的标题（居中、无内联箭头）。 */
    public static TextView centerTitle(Activity a, String title) {
        TextView tv = new TextView(a);
        tv.setText(title);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTextColor(ThemeManager.onSurface(a));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setPadding(0, px(a, 6), 0, px(a, 8));
        return tv;
    }

    /** 卡片容器（20dp 圆角、12dp 内边距、与上一行 6dp 间距）。 */
    public static LinearLayout card(Activity a) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(cardBg(a));
        c.setPadding(px(a, 12), px(a, 10), px(a, 12), px(a, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(a, ROW_GAP_DP);
        c.setLayoutParams(lp);
        safeMargins(a, c);
        return c;
    }

    // ==================== 按钮 ====================

    /** 主按钮：填充、胶囊、36dp 高、13sp。 */
    public static MaterialButton primaryButton(Activity a, String text) {
        return styledButton(a, text, false);
    }

    /** 次按钮：描边、胶囊、36dp 高、13sp。 */
    public static MaterialButton ghostButton(Activity a, String text) {
        return styledButton(a, text, true);
    }

    private static MaterialButton styledButton(Activity a, String text, boolean outlined) {
        int styleAttr = outlined
                ? com.google.android.material.R.attr.materialButtonOutlinedStyle
                : com.google.android.material.R.attr.materialButtonStyle;
        MaterialButton button = new MaterialButton(a, null, styleAttr);
        button.setText(text);
        button.setTextColor(ThemeManager.onSurface(a));
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setAllCaps(false);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(px(a, UiKit.DP_BUTTON_RADIUS));
        int minHeightPx = px(a, 36);
        button.setMinHeight(minHeightPx);
        button.setMinimumHeight(minHeightPx);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        safeMargins(a, button);
        return button;
    }

    /** 给按钮加一段上间距（卡片内并排两个按钮时用）。 */
    public static void gapAbove(Activity a, View view, int dp) {
        ViewGroup.LayoutParams raw = view.getLayoutParams();
        if (!(raw instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) raw;
        lp.topMargin = px(a, dp);
        view.setLayoutParams(lp);
    }

    // ==================== 输入 ====================

    /** 胶囊输入框（34dp，左侧内嵌放大镜）。 */
    public static EditText input(Activity a, String hint) {
        return input(a, hint, R.drawable.ic_search);
    }

    /**
     * 胶囊输入框（34dp，左侧内嵌指定图标）。
     *
     * @param iconRes 前导图标（搜索用放大镜、BV 号输入用视频图标），传 0 表示不画
     */
    public static EditText input(Activity a, String hint, int iconRes) {
        EditText et = new EditText(a);
        et.setLayoutParams(new LinearLayout.LayoutParams(
                0, px(a, INPUT_HEIGHT_DP), 1f));
        et.setBackgroundResource(R.drawable.bg_search_box);
        et.setHint(hint);
        et.setHintTextColor(ThemeManager.onSurfaceVariant(a));
        et.setTextColor(ThemeManager.onSurface(a));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        et.setSingleLine(true);
        et.setGravity(Gravity.CENTER_VERTICAL);
        et.setPaddingRelative(px(a, 12), 0, px(a, 10), 0);

        if (iconRes != 0) {
            Drawable icon = a.getResources().getDrawable(iconRes, a.getTheme()).mutate();
            int size = px(a, 16);
            icon.setBounds(0, 0, size, size);
            icon.setTint(ThemeManager.onSurfaceVariant(a));
            et.setCompoundDrawablesRelative(icon, null, null, null);
            et.setCompoundDrawablePadding(px(a, 6));
        }
        return et;
    }

    /**
     * 输入行：左边胶囊输入框（weight 1）+ 右边胶囊按钮。
     *
     * @param btn 由调用方先创建（通常 {@link #primaryButton}），这里只负责尺寸与排布
     */
    public static LinearLayout inputRow(Activity a, EditText et, MaterialButton btn) {
        boolean round = RoundScreen.isRound(a);
        LinearLayout row = new LinearLayout(a);
        // 圆屏：竖排 —— 安全区只有 268px，横排时输入框被按钮挤到 150px（实测提示语被截断）。
        // 方屏：横排（输入框 weight 1 + 右侧胶囊按钮）。
        row.setOrientation(round ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (round) {
            et.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, px(a, INPUT_HEIGHT_DP)));
        }
        row.addView(et);

        LinearLayout.LayoutParams blp = round
                ? new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, px(a, 36))
                : new LinearLayout.LayoutParams(px(a, 56), px(a, INPUT_HEIGHT_DP));
        if (round) {
            blp.topMargin = px(a, 6);
        } else {
            blp.setMarginStart(px(a, 6));
        }
        btn.setLayoutParams(blp);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setPaddingRelative(px(a, 2), 0, px(a, 2), 0);
        btn.setCornerRadius(px(a, UiKit.DP_BUTTON_RADIUS));
        row.addView(btn);
        safeMargins(a, row);
        return row;
    }


    /**
     * 列表容器：竖向、且**不裁剪子 View**。
     *
     * <p>圆屏上列表行用负 margin 铺到安全区外，只要有一层 ViewGroup 的
     * {@code clipChildren}/{@code clipToPadding} 是 true，行尾的箭头就会被裁回内边距框内
     * （实测只露出 13px）。所有承载列表行的容器都必须用这个工厂方法建。</p>
     */
    public static LinearLayout listContainer(Activity a) {
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        return list;
    }

    // ==================== 行 ====================

    /**
     * 视频行：圆角卡片 + 播放标记 + 标题 / 元信息 + 尾部箭头。
     *
     * @param title 视频标题（最多两行，超出省略）
     * @param meta  BV 号 · UP 主 · 时长，可传 null
     */
    public static LinearLayout videoRow(Activity a, String title, String meta, Runnable onClick) {
        return videoRow(a, title, meta, false, onClick);
    }

    /**
     * 视频行（可高亮）。
     *
     * @param active 当前正在播放的那一集 —— 播放标记反白（主色底 + 深色三角）、标题取主色、
     *               卡片底叠一层主色，一眼能看出「放到哪了」
     */
    public static LinearLayout videoRow(Activity a, String title, String meta, boolean active,
                                        Runnable onClick) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(a, 10), px(a, 9), px(a, 8), px(a, 9));
        row.setBackground(active ? activeCardBg(a) : cardBg(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(a, ROW_GAP_DP);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        if (onClick != null) {
            row.setOnClickListener(v -> onClick.run());
        }

        int accent = ThemeManager.accentColor(a);
        // 播放标记：32dp 圆 + 16dp 播放三角（高亮项反白）
        FrameLayout badge = new FrameLayout(a);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(active ? accent : UiKit.withAlpha(accent, 0x2E));
        badge.setBackground(circle);
        badge.setLayoutParams(new LinearLayout.LayoutParams(px(a, 32), px(a, 32)));
        ImageView play = new ImageView(a);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(px(a, 16), px(a, 16));
        plp.gravity = Gravity.CENTER;
        play.setLayoutParams(plp);
        play.setImageResource(R.drawable.ic_play_arrow);
        play.setImageTintList(ColorStateList.valueOf(
                active ? UiKit.COLOR_ON_ACCENT : accent));
        badge.addView(play);
        row.addView(badge);

        LinearLayout texts = new LinearLayout(a);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(px(a, 10));
        row.addView(texts, tlp);

        TextView tvTitle = new TextView(a);
        tvTitle.setText(TextUtils.isEmpty(title) ? "未命名视频" : title);
        tvTitle.setTextColor(active ? accent : ThemeManager.onSurface(a));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setMaxLines(2);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(tvTitle);

        if (!TextUtils.isEmpty(meta)) {
            TextView tvMeta = new TextView(a);
            tvMeta.setText(meta);
            tvMeta.setTextColor(ThemeManager.onSurfaceVariant(a));
            tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tvMeta.setSingleLine(true);
            tvMeta.setEllipsize(TextUtils.TruncateAt.END);
            tvMeta.setPadding(0, px(a, 2), 0, 0);
            texts.addView(tvMeta);
        }

        row.addView(chevron(a));
        return row;
    }


    /** 动作行：与设置首页同构（圆底图标 + 标题 + 副标题 + 箭头）。 */
    public static LinearLayout actionRow(Activity a, int iconRes, String title, String sub,
                                         Runnable onClick) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(a, 12), px(a, 7), px(a, 10), px(a, 7));
        row.setMinimumHeight(px(a, 52));
        row.setBackground(cardBg(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(a, ROW_GAP_DP);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        if (onClick != null) {
            row.setOnClickListener(v -> onClick.run());
        }

        row.addView(iconCircle(a, iconRes, 32, 17, false));

        LinearLayout texts = new LinearLayout(a);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(px(a, 10));
        row.addView(texts, tlp);

        TextView tvTitle = new TextView(a);
        tvTitle.setText(title);
        tvTitle.setTextColor(ThemeManager.onSurface(a));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(tvTitle);

        if (!TextUtils.isEmpty(sub)) {
            TextView tvSub = new TextView(a);
            tvSub.setText(sub);
            tvSub.setTextColor(ThemeManager.onSurfaceVariant(a));
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tvSub.setSingleLine(true);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            tvSub.setPadding(0, px(a, 1), 0, 0);
            texts.addView(tvSub);
        }

        row.addView(chevron(a));
        return row;
    }

    /**
     * 文本行：搜索历史 / 联想词这类「只有一行字」的条目。
     *
     * @param iconRes  前导图标，传 0 表示不画
     * @param onDelete 不为 null 时在尾部显示小叉（点叉删除，点击本体仍走 {@code onClick}）
     */
    public static LinearLayout textRow(Activity a, int iconRes, String text,
                                       Runnable onClick, Runnable onDelete) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(a, TEXT_ROW_MIN_DP));
        row.setPadding(px(a, 10), px(a, 6), px(a, 4), px(a, 6));
        row.setBackground(cardBg(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(a, 3);
        row.setLayoutParams(lp);
        if (onClick != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> onClick.run());
        }

        if (iconRes != 0) {
            row.addView(iconCircle(a, iconRes, 28, 15, false));
        }

        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(ThemeManager.onSurface(a));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(iconRes != 0 ? px(a, 9) : 0);
        row.addView(tv, tlp);

        if (onDelete != null) {
            ImageView del = new ImageView(a);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(px(a, 30), px(a, 30));
            del.setLayoutParams(dlp);
            del.setPadding(px(a, 8), px(a, 8), px(a, 8), px(a, 8));
            del.setImageResource(R.drawable.ic_close);
            del.setImageTintList(ColorStateList.valueOf(ThemeManager.onSurfaceVariant(a)));
            del.setBackground(roundedRipple(a, 0x00000000, 999, 0x33));
            del.setContentDescription("删除");
            del.setClickable(true);
            del.setFocusable(true);
            del.setOnClickListener(v -> onDelete.run());
            row.addView(del);
        }
        return row;
    }

    /** 圆底图标（28/34dp 圆 + 主色图标）。 */
    public static FrameLayout iconCircle(Activity a, int iconRes, int circleDp, int glyphDp,
                                         boolean filled) {
        int accent = ThemeManager.accentColor(a);
        FrameLayout wrap = new FrameLayout(a);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(filled ? accent : UiKit.withAlpha(accent, 0x2E));
        wrap.setBackground(circle);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(px(a, circleDp), px(a, circleDp)));
        ImageView icon = new ImageView(a);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(px(a, glyphDp), px(a, glyphDp));
        ilp.gravity = Gravity.CENTER;
        icon.setLayoutParams(ilp);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(filled ? UiKit.COLOR_ON_ACCENT : accent));
        wrap.addView(icon);
        return wrap;
    }

    // ==================== 行内容更新 ====================

    /**
     * 改 {@link #actionRow} 的前导图标（收藏 ↔ 取消收藏这类状态切换）。
     *
     * <p>动作行的结构是固定的「圆底图标 | 文字 | 箭头」，这里按顺序取第一个 ImageView
     * （圆底里那个），箭头在最后，不会被误改。</p>
     */
    public static void setRowIcon(View row, int iconRes) {
        ImageView icon = findFirst(row, ImageView.class);
        if (icon != null) {
            icon.setImageResource(iconRes);
        }
    }

    /** 改 {@link #actionRow} 的标题文字（副标题不动）。 */
    public static void setRowTitle(View row, String text) {
        TextView title = findFirst(row, TextView.class);
        if (title != null) {
            title.setText(text);
        }
    }

    private static <T extends View> T findFirst(View root, Class<T> type) {
        if (root == null) {
            return null;
        }
        if (type.isInstance(root)) {
            return type.cast(root);
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                T found = findFirst(group.getChildAt(i), type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** 尾部指示箭头（工程里没有 chevron 资源，用返回箭头翻转）。 */    public static ImageView chevron(Activity a) {
        ImageView v = new ImageView(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(px(a, 16), px(a, 16)));
        v.setImageResource(R.drawable.ic_arrow_back);
        v.setRotation(180f);
        v.setImageAlpha(0x66);
        v.setImageTintList(ColorStateList.valueOf(ThemeManager.onSurfaceVariant(a)));
        return v;
    }

    /** 分节小标题（「搜索历史」「分集」这类）。 */
    public static TextView sectionLabel(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(ThemeManager.onSurfaceVariant(a));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setLetterSpacing(0.08f);
        tv.setSingleLine(true);
        tv.setPadding(px(a, 8), px(a, 10), px(a, 8), px(a, 2));
        return tv;
    }

    /** 空态文字。 */
    public static TextView emptyState(Activity a, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(ThemeManager.onSurfaceVariant(a));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(px(a, 8), px(a, 40), px(a, 8), px(a, 8));
        return tv;
    }

    /** 状态/提示行（「共 12 个结果」「正在搜索…」）。 */
    public static TextView statusLine(Activity a) {
        TextView tv = new TextView(a);
        tv.setTextColor(ThemeManager.onSurfaceVariant(a));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(0, px(a, 6), 0, px(a, 2));
        tv.setVisibility(View.GONE);
        return tv;
    }

    /** 分隔用留白。 */
    public static View spacer(Activity a, int dp) {
        View v = new View(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(a, dp)));
        return v;
    }
}
