package com.qinghe.music163pro.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.DisplayMetrics;

/**
 * 圆屏安全区（2026-12-07 新增）。
 *
 * <h3>为什么需要</h3>
 * <p>圆表的可视区是个圆，而 App 拿到的绘制区仍是矩形 —— 贴到四角的元素会被表盘边缘切掉。
 * 需求方给的示意是「<b>内容整体落在圆的内接正方形里</b>」：圆半径 r 时，内接正方形边长
 * {@code r·√2}，也就是每边缩进 {@code (直径 - 直径/√2) / 2 ≈ 14.6% 直径}。</p>
 *
 * <p>按这个口径，圆屏上：</p>
 * <ul>
 *   <li>内容列宽 = {@code 直径 × 0.707}，四边各留 {@code 14.6%} 的边距；</li>
 *   <li>滚动内容在这个正方形里滚，四角不会再有内容被切；</li>
 *   <li>左上角不能再挂浮动返回按钮（它正好在圆外），改用标题栏内联返回箭头。</li>
 * </ul>
 *
 * <h3>怎么判断圆屏</h3>
 * <p>Android 的 {@link Configuration#screenLayout} 有 {@code SCREENLAYOUT_ROUND_YES} 位，
 * 手表厂商会在 framework 里置上，这是唯一可靠来源（{@code DisplayCutout} 拿不到圆角半径，
 * 也不能判断「圆 vs 圆角矩形」）。</p>
 *
 * <h3>方屏/圆角矩形设备</h3>
 * <p>不满足圆屏条件时 {@link #inset(Context)} 返回 0，布局完全走原来的全宽口径 ——
 * 也就是说这套适配<b>只影响圆屏设备</b>，其他机型零变化。</p>
 *
 * <h3>预览开关</h3>
 * <p>方屏机器上想核对圆屏效果，可以把 {@code music163_settings} 里的
 * {@link #PREF_FORCE_ROUND} 置 true，强制按圆屏布局渲染（调试用，默认关）。</p>
 */
public final class RoundScreen {

    private static final String PREFS = "music163_settings";

    /** 预览开关：在非圆屏设备上强制套用圆屏安全区。 */
    public static final String PREF_FORCE_ROUND = "round_screen_force";

    /** 内接正方形边长 / 直径 = 1/√2。 */
    private static final float INSCRIBED_RATIO = 0.70710678f;

    private RoundScreen() {
    }

    /** 是否是圆屏（或被预览开关强制为圆屏）。 */
    public static boolean isRound(Context c) {
        if (c == null) {
            return false;
        }
        try {
            SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (prefs.getBoolean(PREF_FORCE_ROUND, false)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        Configuration cfg = c.getResources().getConfiguration();
        return (cfg.screenLayout & Configuration.SCREENLAYOUT_ROUND_YES)
                == Configuration.SCREENLAYOUT_ROUND_YES;
    }

    /**
     * 内容要缩进多少像素（左右各一份，上下同理）。
     *
     * <p>= {@code (圆直径 - 内接正方形边长) / 2}；非圆屏返回 0。</p>
     */
    public static int inset(Context c) {
        if (!isRound(c)) {
            return 0;
        }
        DisplayMetrics metrics = c.getResources().getDisplayMetrics();
        int diameter = Math.min(metrics.widthPixels, metrics.heightPixels);
        if (diameter <= 0) {
            return 0;
        }
        int side = Math.round(diameter * INSCRIBED_RATIO);
        return Math.max(0, (diameter - side) / 2);
    }

    /** 内容安全区宽度（圆屏 = 内接正方形边长；非圆屏 = 屏宽）。 */
    public static int safeWidth(Context c) {
        DisplayMetrics metrics = c.getResources().getDisplayMetrics();
        return Math.max(0, metrics.widthPixels - inset(c) * 2);
    }
}
