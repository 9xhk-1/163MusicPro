package com.qinghe.music163pro.util;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * UI 现代化的**统一样式工具**（圆角卡片风）。
 *
 * <p>设计令牌都收在这里，各页面要用卡片 / 按钮 / 分区标题时从这里拿，
 * 不要再各自 new 一个 {@link GradientDrawable} 写死颜色和圆角 ——
 * 之前弹窗底色出现两套、列表行样式各写各的，就是这么来的。</p>
 *
 * <p>令牌（2026-10-16 改版）：**全 App 圆角化**。卡片 / 列表行 / Tab 统一
 * {@link #DP_CARD_RADIUS}，弹窗与浮层统一 {@link #DP_DIALOG_RADIUS}，
 * 按钮统一 {@link #DP_BUTTON_RADIUS}，不允许各页面自定圆角。</p>
 *
 * <p>圆角取值来自参考图实测（{@code 界面_1.png} / {@code Local_1.png} / {@code Local_2.png}
 * 三张图一致）：卡片左上角圆弧水平跨度 19px，本机 density=2.0 ⇒ 约 10dp。</p>
 * <ul>
 *   <li>页面底色 {@code #121212}（维持原样；**整屏背景不参与圆角**）；</li>
 *   <li>卡片 / 列表行 {@code #1E1F24}、圆角 10dp；列表行内边距 8dp，选中态由
 *       {@code bg_card_row} 的涟漪表现；</li>
 *   <li>主按钮：主色实心、圆角 10dp、高 44dp；次按钮：透明底 + 1dp 描边；</li>
 *   <li>弹窗 / 浮层 {@code #1E1F24}、圆角 14dp；</li>
 *   <li>字号阶梯：见下方 {@code SP_TEXT_*}（G2 建立，XML 侧对应 dimens.xml 的
 *       {@code watch_text_*}；两套世界必须取同一档，别再写 px(n) 当字号）。</li>
 * </ul>
 */
public final class UiKit {

    public static final int COLOR_PAGE = 0xFF121212;
    // ===== M3 语义色 token（2026-11-28）=====
    /** 纯黑表面（Wear M3E 规范）。 */
    public static final int COLOR_BG_SURFACE = 0xFF000000;
    /** 次要文字（muted）。 */
    public static final int COLOR_TEXT_MUTED = 0xFFA49FB0;
    /** surface container high。 */
    public static final int COLOR_SURFACE_HIGH = 0xFF26272D;

    public static final int COLOR_CARD = 0xFF1E1F24;
    /**
     * 主题强调色（P1-10）。
     *
     * <p><b>故意不加 final</b>：static final int 会被编译器内联到引用处，
     * 主题切换后引用方拿到的仍是旧值；由 {@link ThemeManager#applyTo} 在页面创建时刷新。</p>
     */
    public static int COLOR_ACCENT = 0xFFBB86FC;
    public static final int COLOR_ON_ACCENT = 0xFF1D1D1D;

    /** 给颜色套一个 alpha（0x00~0xFF），用于选中态 / 高亮底色（P1-10 主题化）。 */
    public static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    /** 页内二级标签的选中 / 未选中文字色（与「收藏」页一致）。同样随主题刷新。 */
    public static int COLOR_TAB_ACTIVE = COLOR_ACCENT;
    public static final int COLOR_TAB_INACTIVE = 0xB3FFFFFF;
    /** 标签行高度（与「收藏」页一致）。 */
    public static final int DP_TAB_ROW_HEIGHT = 32;

    public static final int DP_CARD_RADIUS = 18;   // M3E：卡片圆角放大一档
    public static final int DP_ROW_RADIUS = 18;
    public static final int DP_DIALOG_RADIUS = 24;   // M3E：弹窗/浮层用 corner_xl
    /** 按钮统一圆角（全 App 唯一值）：与卡片同值，保持观感一致。 */
    public static final int DP_BUTTON_RADIUS = 999;  // M3E：按钮走 full（胶囊）
    public static final int DP_BUTTON_HEIGHT = 44;

    // ==================== G2 字号与尺寸令牌（技术文档 [1-5]） ====================
    //
    // 背景：全 App 的字号原本是散的 —— XML 里写 13/14/11sp，代码自绘页面却写
    // setTextSize(COMPLEX_UNIT_PX, px(15))。这两套**不同源**：
    //     XML 的 sp → density × fontScale
    //     px(n)     → 屏幕宽/320 × 用户缩放，**完全不含 density**
    // 本机实测 14sp 渲染字高约 31px，而 px(14) 只有约 19px —— 同一个「14」差一大截，
    // 这正是「有的页面字大、有的页面字小」的根因。
    //
    // 所以令牌只定义**一套标称值**（sp 语义），两套世界共用：
    //     XML  → res/values/dimens.xml 的 watch_text_* / watch_*
    //     自绘 → 本类的 text*Px(context) / *Px(context)
    // 自绘页面**不要**再拿 COMPLEX_UNIT_PX + px(n) 当字号，改用 sp(c, n) 或下面的取值器。
    //
    // 取值依据：参考图 界面_1.png / Local_1.png / Local_2.png 的墨迹高度实测后换算
    // （见技术文档 [1-5]）。刻意按**默认 100% 缩放**定标 —— 100% 即达参考图比例，
    // 115%/130% 只会更大（验收口径是「不小于」）。

    /** 字号阶梯（标称 sp；与 dimens.xml 的 watch_text_* 一一对应）。 */
    public static final float SP_TEXT_HERO = 21f;
    /** 页面标题（原 XML 16sp / 自绘 px(15)）。 */
    public static final float SP_TEXT_TITLE = 18f;
    /** 列表项主标题（原 13sp）。 */
    public static final float SP_TEXT_ITEM = 17f;
    /** 行标签 / 正文（原 14sp）。 */
    public static final float SP_TEXT_BODY = 16f;
    /** 列表项副标题（原 11sp）。 */
    public static final float SP_TEXT_SUB = 13f;
    /** 次要数值 / 说明（原 11sp）。 */
    public static final float SP_TEXT_CAPTION = 12f;
    /** 小徽章（原自绘 8~10px）。 */
    public static final float SP_TEXT_BADGE = 11f;

    /** 尺寸阶梯（标称 dp；与 dimens.xml 的 watch_* 一一对应）。 */
    public static final int DP_ROW_MIN_HEIGHT = 56;
    public static final int DP_ROW_PADDING_V = 6;
    public static final int DP_ROW_PADDING_H = 12;
    public static final int DP_CARD_PADDING = 12;
    public static final int DP_COVER_SIZE = 40;
    public static final int DP_ICON_SIZE = 24;
    /** 触控目标下限（与 {@code WatchBackButton.MIN_SIZE_DP} 同值，避免两处漂移）。 */
    public static final int DP_TOUCH_MIN = 40;

    /**
     * sp → px：**走系统 sp 度量**，与 XML 里的 {@code sp} 同源。
     *
     * <p>自绘页面要设字号请用它，不要再写
     * {@code setTextSize(COMPLEX_UNIT_PX, px(n))} —— 那条路不含 density，会明显偏小。</p>
     */
    public static int sp(Context c, float spValue) {
        if (c == null) {
            return Math.round(spValue);
        }
        return Math.round(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, spValue,
                c.getResources().getDisplayMetrics()));
    }

    public static int textHeroPx(Context c) { return sp(c, SP_TEXT_HERO); }

    public static int textTitlePx(Context c) { return sp(c, SP_TEXT_TITLE); }

    public static int textItemPx(Context c) { return sp(c, SP_TEXT_ITEM); }

    public static int textBodyPx(Context c) { return sp(c, SP_TEXT_BODY); }

    public static int textSubPx(Context c) { return sp(c, SP_TEXT_SUB); }

    public static int textCaptionPx(Context c) { return sp(c, SP_TEXT_CAPTION); }

    public static int textBadgePx(Context c) { return sp(c, SP_TEXT_BADGE); }

    public static int rowMinHeightPx(Context c) { return dp(c, DP_ROW_MIN_HEIGHT); }

    public static int rowPaddingVPx(Context c) { return dp(c, DP_ROW_PADDING_V); }

    public static int rowPaddingHPx(Context c) { return dp(c, DP_ROW_PADDING_H); }

    public static int cardPaddingPx(Context c) { return dp(c, DP_CARD_PADDING); }

    public static int coverSizePx(Context c) { return dp(c, DP_COVER_SIZE); }

    public static int iconSizePx(Context c) { return dp(c, DP_ICON_SIZE); }

    public static int touchMinPx(Context c) { return dp(c, DP_TOUCH_MIN); }

    // ==================== 统一 Toast ====================

    /** 当前正在显示的 Toast；连续调用时先取消，避免两个 Toast 叠在一起。 */
    private static android.widget.Toast appToast;

    /**
     * 统一 Toast：深色圆角底、最多 3 行、同一时刻只显示一个。
     *
     * <p>系统 Toast 在 MD3 主题下会出现「文字被挤成两行 + 重叠」的观感（需求方
     * 2026-11-14 截图反馈），而且连续点击会排队叠字。这里固定一套自绘视图：
     * 圆角与卡片一致、内边距固定、最多 3 行，保证长文案也不会被裁切。</p>
     */
    public static void toast(Context c, CharSequence text) {
        showToast(c, text, android.widget.Toast.LENGTH_SHORT);
    }

    /** 长 Toast（与 {@link #toast} 同一套样式，只是停留更久）。 */
    public static void toastLong(Context c, CharSequence text) {
        showToast(c, text, android.widget.Toast.LENGTH_LONG);
    }

    /** 资源 id 版本（原来 `Toast.makeText(ctx, R.string.x, ...)` 的写法可以直接换过来）。 */
    public static void toast(Context c, int resId) {
        if (c == null) {
            return;
        }
        showToast(c, c.getResources().getText(resId), android.widget.Toast.LENGTH_SHORT);
    }

    public static void toastLong(Context c, int resId) {
        if (c == null) {
            return;
        }
        showToast(c, c.getResources().getText(resId), android.widget.Toast.LENGTH_LONG);
    }

    /**
     * 小号 Toast：字号是常规的 60%（2026-11-28 需求）。
     *
     * <p>「导出 Cookie」这类操作会带一长串补充说明，常规字号在小屏手表上会把
     * 底部按钮挤出去，所以单独给一个小号版本。</p>
     */
    public static void toastSmall(Context c, CharSequence text) {
        showToast(c, text, android.widget.Toast.LENGTH_SHORT, 0.6f);
    }

    private static void showToast(Context c, CharSequence text, int duration) {
        showToast(c, text, duration, 1f);
    }

    private static void showToast(Context c, CharSequence text, int duration, float scale) {
        if (c == null || text == null || text.length() == 0) {
            return;
        }
        Context app = c.getApplicationContext();
        if (appToast != null) {
            appToast.cancel();
        }
        TextView tv = new TextView(app);
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12 * scale);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(3);
        tv.setPadding(dp(app, 12), dp(app, 8), dp(app, 12), dp(app, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE2A2A2A);
        bg.setCornerRadius(dp(app, DP_CARD_RADIUS));
        tv.setBackground(bg);
        android.widget.Toast t = new android.widget.Toast(app);
        t.setView(tv);
        t.setDuration(duration);
        t.show();
        appToast = t;
    }

    // ==================== M3E 组件封装（2026-11-28） ====================

    /**
     * M3 卡片：大圆角 + surface container 底 + 无描边无阴影。
     *
     * <p>页面里别再自己 {@code GradientDrawable} 画卡片，统一用这个，
     * 以后换圆角/换色只改一处。</p>
     */
    public static com.google.android.material.card.MaterialCardView m3Card(Context c) {
        com.google.android.material.card.MaterialCardView card =
                new com.google.android.material.card.MaterialCardView(c);
        card.setCardBackgroundColor(COLOR_CARD);
        card.setRadius(dp(c, DP_CARD_RADIUS));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);
        card.setUseCompatPadding(false);
        card.setPreventCornerOverlap(false);
        return card;
    }

    /**
     * M3 按钮：胶囊形。
     *
     * @param filled true = 主操作（主色实心，深色文字）；false = 次要操作（tonal）
     */
    public static com.google.android.material.button.MaterialButton m3Button(
            Context c, CharSequence text, boolean filled) {
        com.google.android.material.button.MaterialButton btn =
                new com.google.android.material.button.MaterialButton(c);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setCornerRadius(dp(c, DP_BUTTON_RADIUS));
        btn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setInsetTop(0);
        btn.setInsetBottom(0);
        btn.setMinHeight(dp(c, 44));
        if (filled) {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ThemeManager.accentColor(c)));
            btn.setTextColor(0xFF1B1226);
        } else {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF26272D));
            btn.setTextColor(0xFFF2EEF8);
        }
        return btn;
    }

    /** M3 选择型 Chip（单选/多选标签），选中用主色 tonal。 */
    public static com.google.android.material.button.MaterialButton m3Chip(
            Context c, CharSequence text, boolean selected) {
        com.google.android.material.button.MaterialButton chip =
                new com.google.android.material.button.MaterialButton(c);
        chip.setText(text);
        chip.setAllCaps(false);
        chip.setCornerRadius(dp(c, DP_BUTTON_RADIUS));
        chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        chip.setMinHeight(dp(c, 34));
        chip.setInsetTop(0);
        chip.setInsetBottom(0);
        chip.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                selected ? 0xFF3B2F4D : 0xFF232329));
        chip.setTextColor(selected ? ThemeManager.accentColor(c) : 0xFFA49FB0);
        return chip;
    }

    // ==================== 说明文字：过长先省略 → 点击展开 ====================

    /** 「过长先省略、点击展开」的说明文字在布局里的 tag 值（用 tag 免去逐条写 id）。 */
    public static final String TAG_COLLAPSIBLE_DESC = "collapsible_desc";

    /**
     * 说明文字短于此字数时按「单行数据」处理（2026-11-27 需求）。
     *
     * <p>「320 dpi」「5 秒后可关闭」这类短文案本来就一行放得下，折叠/展开对它没有意义；
     * 更糟的是 TextView 一旦可点，就会把行内下半部分的点击全部吃掉，设置项本体反而点不动。
     * 所以短文案一律：单行显示、不折叠、<b>不接管点击</b>。</p>
     */
    public static final int SHORT_DESC_MAX = 12;

    /**
     * 把一段说明文字做成「过长先省略、点击展开 / 再点收起」。
     *
     * <p>设置项下方的说明常常比一行宽（例如「隐藏本地音乐 / 本地歌单 / 局域网传歌…」）。
     * 直接多行显示会把行撑得很高、整页显得啰嗦；强行截断又看不到全文。统一约定为：
     * <b>默认折叠成单行 + 结尾省略（…），点一下展开显示全文，再点一下收起。</b></p>
     *
     * <p><b>状态不持久化</b>：展开态不写 SharedPreferences，因此重新进入页面（或页面被重建）
     * 会自然回到折叠态 —— 这正是需求方要的「重进再次折叠」。状态本身直接用
     * {@code getMaxLines()} 表达（1 = 折叠），不额外存字段，也就不存在漏改清理的问题。</p>
     *
     * <p>用法：布局里给说明 {@code TextView} 加 {@code android:tag="collapsible_desc"}
     * 与 {@code android:singleLine="true"}（折叠态默认值），再在 Activity 里调用
     * {@link #makeDescriptionsCollapsible(View)} 传根容器即可。</p>
     */
    public static void makeDescriptionCollapsible(final TextView tv) {
        if (tv == null) {
            return;
        }
        // 2026-11-27：短文案不折叠、不接管点击 —— 只保证「一行显示」。
        CharSequence text = tv.getText();
        if (text == null || text.length() < SHORT_DESC_MAX) {
            setDescriptionCollapsed(tv, true);
            tv.setClickable(false);
            tv.setFocusable(false);
            tv.setOnClickListener(null);
            return;
        }
        tv.setClickable(true);
        tv.setFocusable(true);
        setDescriptionCollapsed(tv, true);
        // 用 ellipsize 表达状态，不用 getMaxLines()：部分设备 / API 上 setSingleLine(false)
        // 之后 getMaxLines() 未必按预期变化，会让「再点收起」永远走不到（点击像没反应）。
        // 折叠态 ellipsize=END，展开态为 null，这个判据在 API 23~27 上稳定。
        tv.setOnClickListener(v -> setDescriptionCollapsed(tv, tv.getEllipsize() == null));
    }

    /**
     * 折叠 / 展开一段说明文字。
     *
     * <p>显式写全 {@code maxLines} / {@code ellipsize} / {@code horizontallyScrolling}，
     * 不依赖 {@code setSingleLine(false)} 的内部副作用 —— 展开态必须真的能换行，
     * 否则「点了展开却还是一行省略」。</p>
     */
    public static void setDescriptionCollapsed(TextView tv, boolean collapsed) {
        if (tv == null) {
            return;
        }
        tv.setSingleLine(collapsed);
        tv.setMaxLines(collapsed ? 1 : Integer.MAX_VALUE);
        tv.setEllipsize(collapsed ? android.text.TextUtils.TruncateAt.END : null);
        tv.setHorizontallyScrolling(collapsed);
    }

    /** 遍历视图树，把所有 tag 为 {@link #TAG_COLLAPSIBLE_DESC} 的 TextView 接上折叠行为。 */
    public static void makeDescriptionsCollapsible(View root) {
        if (root == null) {
            return;
        }
        if (root instanceof TextView && TAG_COLLAPSIBLE_DESC.equals(root.getTag())) {
            makeDescriptionCollapsible((TextView) root);
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                makeDescriptionsCollapsible(group.getChildAt(i));
            }
        }
    }

    /** 卡片 / 列表行的圆角像素值。自绘页面直接 new GradientDrawable 时用它取值，别再写 0。 */
    public static int cardRadiusPx(Context c) {
        return dp(c, DP_CARD_RADIUS);
    }

    /** 弹窗 / 浮层的圆角像素值。 */
    public static int dialogRadiusPx(Context c) {
        return dp(c, DP_DIALOG_RADIUS);
    }

    private UiKit() {
    }

    private static GradientDrawable rounded(Context c, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** 卡片背景（圆角 {@link #DP_CARD_RADIUS}）。 */
    public static GradientDrawable card(Context c) {
        return rounded(c, COLOR_CARD, DP_CARD_RADIUS);
    }

    /**
     * 圆角纯色背景 —— 用来替换 {@code View.setBackgroundColor()}。
     *
     * <p>选中态 / 当前项常常用 {@code setBackgroundColor(0x33BB86FC)} 直接刷一层纯色，
     * 那是**矩形**：圆角卡片一按下就露出四个直角（需求方所谓「假圆角」）。
     * 这里用同一套圆角半径生成 GradientDrawable，颜色完全一致，只是四角变圆。</p>
     */
    public static GradientDrawable roundedFill(Context c, int color) {
        return rounded(c, color, DP_CARD_RADIUS);
    }

    /** 弹窗背景（圆角 {@link #DP_DIALOG_RADIUS}）。 */
    public static GradientDrawable dialogCard(Context c) {
        return rounded(c, COLOR_CARD, DP_DIALOG_RADIUS);
    }

    /** 分区小标题（次要色、11sp）。 */
    public static TextView sectionHeader(Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(0x80FFFFFF);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 4));
        return tv;
    }

    /** 主按钮：主色实心、圆角 10dp、高 44dp、字号 14。 */
    public static TextView primaryButton(Context c, String text) {
        TextView b = baseButton(c, text);
        GradientDrawable bg = rounded(c, COLOR_ACCENT, 10);
        b.setBackground(bg);
        b.setTextColor(COLOR_ON_ACCENT);
        return b;
    }

    /** 次按钮：透明底 + 1dp 主色描边、统一圆角 10dp、高 44dp。 */
    public static TextView secondaryButton(Context c, String text) {
        TextView b = baseButton(c, text);
        GradientDrawable bg = rounded(c, 0x00000000, DP_BUTTON_RADIUS);
        bg.setStroke(dp(c, 1), COLOR_ACCENT);
        b.setBackground(bg);
        b.setTextColor(COLOR_ACCENT);
        return b;
    }

    private static TextView baseButton(Context c, String text) {
        TextView b = new TextView(c);
        b.setText(text);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        b.setClickable(true);
        b.setFocusable(true);
        b.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, dp(c, DP_BUTTON_HEIGHT)));
        return b;
    }

    /** 统一的 dp 换算。 */
    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ==================== 圆屏安全边距（对齐 headless M3E Dp）====================

    /** 是否圆屏（API 23+ 的 Configuration.isScreenRound）。 */
    public static boolean isRound(Context c) {
        return c != null && c.getResources().getConfiguration().isScreenRound();
    }

    /** 屏幕宽度（dp），用于按屏宽分档。 */
    public static int screenWidthDp(Context c) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return Math.round(dm.widthPixels / (dm.density <= 0f ? 1f : dm.density));
    }

    /**
     * 页面左右安全边距（对齐 headless Dp.gutter）：
     * 圆屏 20/22/26dp（按 ≤240 / ≤320 / 更宽），方屏 12/14/16dp。
     */
    public static int gutter(Context c) {
        int w = screenWidthDp(c);
        if (isRound(c)) return dp(c, w <= 240 ? 20 : (w <= 320 ? 22 : 26));
        return dp(c, w <= 240 ? 12 : (w <= 360 ? 14 : 16));
    }

    /**
     * 内接正方形安全边距（对齐 headless Dp.safeSquare）：圆屏 0.1465×屏宽（225dp≈33dp），
     * 用在从顶排到底的块（宫格 / 长列表）。方屏等同 gutter。
     */
    public static int safeSquare(Context c) {
        int w = screenWidthDp(c);
        if (!isRound(c)) return gutter(c);
        return Math.max(gutter(c), Math.round(w * 0.1465f));
    }

    // ==================== 页内二级标签 ====================

    /**
     * 造一个页内二级标签：**纯文字、无底衬、等宽**，只靠文字颜色区分选中态。
     *
     * <p>这是「收藏」页（{@code activity_favorites_list.xml} 的 tab_fav_* ）定下的样式，
     * 现在统一成全 App 的标签样式 —— 之前有的页面用圆角底衬胶囊（{@code bg_tab_selected}），
     * 和收藏页两种观感并存，故收口到这里。改样式只改这一个方法 + 那个布局。</p>
     *
     * <p>宽度由调用方通过 {@link #tabRowParams} 给权重（等宽平分），或用 MATCH_PARENT 独占一行。</p>
     */
    public static TextView tab(Context c, CharSequence text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(COLOR_TAB_INACTIVE);
        tv.setClickable(true);
        tv.setFocusable(true);
        applySelectableItemBackground(c, tv);
        return tv;
    }

    /** 标签行容器：高度 {@link #DP_TAB_ROW_HEIGHT}、下方留 4dp，横向排布。 */
    public static LinearLayout tabRow(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(c, DP_TAB_ROW_HEIGHT));
        lp.bottomMargin = dp(c, 4);
        row.setLayoutParams(lp);
        return row;
    }

    /** 标签在 {@link #tabRow} 里的布局参数：等宽平分、撑满行高。 */
    public static LinearLayout.LayoutParams tabRowParams() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
    }

    /** 刷新标签选中态（只管颜色，不管底衬 —— 本来就没有底衬）。 */
    public static void setTabSelected(TextView tab, boolean selected) {
        if (tab == null) {
            return;
        }
        tab.setTextColor(selected ? COLOR_TAB_ACTIVE : COLOR_TAB_INACTIVE);
        // 2026-12-07：13sp 下只换颜色太难分辨，选中再加一档字重
        tab.setTypeface(null, selected
                ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    /**
     * 把 XML 里的 {@code ?attr/selectableItemBackground} 等效地应用到代码创建的视图上
     * （纯文字标签没有底衬，仍需要按下涟漪作为反馈）。
     */
    private static void applySelectableItemBackground(Context c, View v) {
        // 系统 ?attr/selectableItemBackground 是矩形 ripple，铺在圆角行上按下会露直角。
        // 换成同半径圆角 mask 的版本，透明底不影响原有卡片背景。
        v.setBackgroundResource(
                com.qinghe.music163pro.R.drawable.bg_selectable_rounded);
    }
}
