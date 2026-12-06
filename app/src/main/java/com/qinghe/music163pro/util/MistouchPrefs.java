package com.qinghe.music163pro.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 防误触模式（2026-12-06 新增）。
 *
 * <p>打开后，只有连接了蓝牙耳机才允许播放；键盘快捷键、线控、播放键、
 * 列表点击等所有入口都一律拦住。默认关闭，避免改变老用户习惯。</p>
 */
public final class MistouchPrefs {

    private static final String PREFS = "mistouch_settings";
    private static final String KEY_ENABLED = "mistouch_enabled";

    private MistouchPrefs() {
    }

    public static boolean isEnabled(Context context) {
        if (context == null) {
            return false;
        }
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        if (context == null) {
            return;
        }
        SharedPreferences.Editor editor = context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        editor.putBoolean(KEY_ENABLED, enabled).commit();
    }
}
