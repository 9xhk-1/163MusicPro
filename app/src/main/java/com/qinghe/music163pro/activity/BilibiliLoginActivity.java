package com.qinghe.music163pro.activity;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.qinghe.music163pro.R;
import com.qinghe.music163pro.api.BilibiliApiHelper;
import com.qinghe.music163pro.util.BilibiliUi;
import com.qinghe.music163pro.util.QrCodeGenerator;
import com.qinghe.music163pro.util.ThemeManager;
import com.qinghe.music163pro.util.UiKit;

/**
 * B 站登录页：扫码登录（主）+ 粘贴 Cookie（备用）。
 *
 * <p>2026-12-07 二次重构：标题改居中单行（浮动返回），两块内容拆成两张 M3E 卡片 ——
 * 上面一张只放二维码与刷新，下面一张放 Cookie 输入，各带分节标题；二维码不再是
 * 「140dp 图标 + 三个按钮」挤在同一张平涂卡里。</p>
 *
 * <p>逻辑未动：二维码 3s 轮询、Cookie 先过 {@code /x/web-interface/nav} 校验再落盘。</p>
 */
public class BilibiliLoginActivity extends BaseWatchActivity {

    private ImageView ivQrCode;
    private TextView tvStatus;
    private TextView tvCookieStatus;
    private EditText etCookie;
    private MaterialButton btnRefresh;

    private String qrcodeKey = "";
    private final Handler pollHandler = new Handler();
    private boolean polling = false;

    private static final int POLL_INTERVAL_MS = 3000;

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
        root.addView(BilibiliUi.titleRow(this, "B站登录"));

        // ── 卡片 1：扫码登录 ──
        LinearLayout qrCard = BilibiliUi.card(this);
        qrCard.addView(BilibiliUi.sectionLabel(this, "扫码登录"));

        ivQrCode = new ImageView(this);
        int qrSize = Math.min(BilibiliUi.px(this, 150), 300);
        LinearLayout.LayoutParams qrParams = new LinearLayout.LayoutParams(qrSize, qrSize);
        qrParams.gravity = Gravity.CENTER_HORIZONTAL;
        qrParams.topMargin = BilibiliUi.px(this, 4);
        ivQrCode.setLayoutParams(qrParams);
        // 二维码本身是方形，圆角底色会把四角露白，反而影响扫码；这里保持直角纯白底。
        ivQrCode.setBackgroundColor(getResources().getColor(R.color.qr_background));
        ivQrCode.setPadding(BilibiliUi.px(this, 6), BilibiliUi.px(this, 6),
                BilibiliUi.px(this, 6), BilibiliUi.px(this, 6));
        qrCard.addView(ivQrCode);

        tvStatus = new TextView(this);
        tvStatus.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        tvStatus.setTextColor(ThemeManager.onSurfaceVariant(this));
        tvStatus.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setPadding(0, BilibiliUi.px(this, 8), 0, BilibiliUi.px(this, 6));
        qrCard.addView(tvStatus);

        btnRefresh = BilibiliUi.ghostButton(this, "刷新二维码");
        btnRefresh.setOnClickListener(v -> startQrLogin());
        qrCard.addView(btnRefresh);
        root.addView(qrCard);

        // ── 卡片 2：Cookie 登录（扫码不便时的备用方式）──
        LinearLayout cookieCard = BilibiliUi.card(this);
        cookieCard.addView(BilibiliUi.sectionLabel(this, "或粘贴 Cookie 登录"));

        etCookie = new EditText(this);
        LinearLayout.LayoutParams cookieLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, BilibiliUi.px(this, 64));
        cookieLp.topMargin = BilibiliUi.px(this, 4);
        etCookie.setLayoutParams(cookieLp);
        etCookie.setBackgroundResource(R.drawable.bg_input_field);
        etCookie.setHint("SESSDATA=... 或 {\"cookies\":\"...\"}");
        etCookie.setHintTextColor(ThemeManager.onSurfaceVariant(this));
        etCookie.setTextColor(ThemeManager.onSurface(this));
        etCookie.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10.5f);
        etCookie.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etCookie.setPadding(BilibiliUi.px(this, 10), BilibiliUi.px(this, 8),
                BilibiliUi.px(this, 10), BilibiliUi.px(this, 8));
        etCookie.setGravity(Gravity.TOP);
        cookieCard.addView(etCookie);

        tvCookieStatus = BilibiliUi.statusLine(this);
        cookieCard.addView(tvCookieStatus);

        MaterialButton btnCookieLogin = BilibiliUi.primaryButton(this, "使用 Cookie 登录");
        BilibiliUi.gapAbove(this, btnCookieLogin, 6);
        btnCookieLogin.setOnClickListener(v -> loginWithCookie(btnCookieLogin));
        cookieCard.addView(btnCookieLogin);
        root.addView(cookieCard);

        scrollView.addView(root);
        setContentView(scrollView);

        startQrLogin();
    }

    private void startQrLogin() {
        stopPolling();
        tvStatus.setText("正在获取二维码...");
        ivQrCode.setImageBitmap(null);

        BilibiliApiHelper.generateQrCode(new BilibiliApiHelper.QrCodeCallback() {
            @Override
            public void onResult(String qrUrl, String key) {
                qrcodeKey = key;
                Bitmap qrBitmap = generateQrBitmap(qrUrl, 300);
                if (qrBitmap != null) {
                    ivQrCode.setImageBitmap(qrBitmap);
                    tvStatus.setText("请使用哔哩哔哩App扫码登录");
                    startPolling();
                } else {
                    tvStatus.setText("二维码生成失败");
                }
            }

            @Override
            public void onError(String message) {
                tvStatus.setText("获取二维码失败: " + message);
            }
        });
    }

    private Bitmap generateQrBitmap(String content, int size) {
        try {
            boolean[][] matrix = QrCodeGenerator.encode(content);
            if (matrix == null) {
                return null;
            }

            int matrixSize = matrix.length;
            int cellSize = size / matrixSize;
            int bitmapSize = cellSize * matrixSize;

            Bitmap bitmap = Bitmap.createBitmap(bitmapSize, bitmapSize, Bitmap.Config.ARGB_8888);
            for (int y = 0; y < matrixSize; y++) {
                for (int x = 0; x < matrixSize; x++) {
                    int color = matrix[y][x] ? Color.BLACK : Color.WHITE;
                    for (int dy = 0; dy < cellSize; dy++) {
                        for (int dx = 0; dx < cellSize; dx++) {
                            bitmap.setPixel(x * cellSize + dx, y * cellSize + dy, color);
                        }
                    }
                }
            }
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    private void startPolling() {
        polling = true;
        pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
    }

    private void stopPolling() {
        polling = false;
        pollHandler.removeCallbacks(pollRunnable);
    }

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!polling || qrcodeKey.isEmpty()) {
                return;
            }

            BilibiliApiHelper.pollQrLogin(qrcodeKey, new BilibiliApiHelper.QrPollCallback() {
                @Override
                public void onResult(int code, String message, String cookie) {
                    switch (code) {
                        case 86101:
                            tvStatus.setText("等待扫码...");
                            if (polling) {
                                pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
                            }
                            break;
                        case 86090:
                            tvStatus.setText("已扫码，请在手机上确认登录");
                            if (polling) {
                                pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
                            }
                            break;
                        case 0:
                            stopPolling();
                            if (cookie == null || cookie.isEmpty()) {
                                tvStatus.setText("登录成功但未获取到Cookie");
                                break;
                            }
                            tvStatus.setText("登录成功!");
                            saveBilibiliCookie(cookie);
                            UiKit.toastLong(BilibiliLoginActivity.this, "B站登录成功");
                            pollHandler.postDelayed(() -> finish(), 1500);
                            break;
                        case 86038:
                            tvStatus.setText("二维码已过期，请刷新");
                            stopPolling();
                            break;
                        default:
                            tvStatus.setText("状态: " + code + " " + message);
                            if (polling) {
                                pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
                            }
                            break;
                    }
                }

                @Override
                public void onError(String errMsg) {
                    tvStatus.setText("检查状态失败: " + errMsg);
                    if (polling) {
                        pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
                    }
                }
            });
        }
    };

    /**
     * 用粘贴的 Cookie 登录，<b>必须先验证</b>。
     *
     * <p>以前只检查字符串里有没有 {@code SESSDATA=}，乱填一个也能「登录成功」，
     * 结果后面所有需要登录的接口都 401。现在先做本地格式检查，再调
     * {@code /x/web-interface/nav} 让 B 站确认（返回 {@code isLogin=true} 才算登录成功），
     * 校验通过才落盘。</p>
     *
     * <p>支持两种输入：纯 Cookie 串（{@code SESSDATA=...; bili_jct=...}），
     * 或浏览器插件导出的 JSON（{@code {"cookies":"..."}}）。</p>
     */
    private void loginWithCookie(MaterialButton button) {
        String raw = etCookie.getText() == null ? "" : etCookie.getText().toString().trim();
        if (raw.isEmpty()) {
            UiKit.toast(this, "请先粘贴 Cookie");
            return;
        }
        String cookie = raw;
        if (raw.startsWith("{")) {
            try {
                org.json.JSONObject obj = new org.json.JSONObject(raw);
                String inner = obj.optString("cookies", "");
                if (!inner.isEmpty()) {
                    cookie = inner.trim();
                }
            } catch (Throwable ignored) {
            }
        }
        String sessData = extractCookieValue(cookie, "SESSDATA");
        if (sessData.isEmpty()) {
            UiKit.toast(this, "Cookie 里缺少 SESSDATA，无法登录");
            return;
        }
        // 本地先挡掉明显不是 SESSDATA 的东西（真实值是一长串 URL 编码字符，至少 20 位）
        if (sessData.length() < 20 || sessData.contains(" ") || sessData.contains("...")) {
            showCookieStatus("Cookie 格式不对：SESSDATA 看起来是占位符或已截断");
            UiKit.toast(this, "SESSDATA 不完整，请从浏览器里完整复制");
            return;
        }

        final String finalCookie = cookie;
        if (button != null) {
            button.setEnabled(false);
        }
        showCookieStatus("正在向B站验证 Cookie…");
        BilibiliApiHelper.getNavInfo(finalCookie, new BilibiliApiHelper.NavCallback() {
            @Override
            public void onResult(boolean loggedIn, String uname) {
                if (button != null) {
                    button.setEnabled(true);
                }
                if (!loggedIn) {
                    // 不落盘：无效 Cookie 存下来只会让后续每个接口都失败，且用户以为已登录
                    showCookieStatus("Cookie 无效或已过期，请重新复制");
                    UiKit.toastLong(BilibiliLoginActivity.this,
                            "Cookie 无效或已过期，登录未生效");
                    return;
                }
                saveBilibiliCookie(finalCookie);
                String who = uname == null || uname.isEmpty() ? "" : "：" + uname;
                showCookieStatus("登录成功" + who);
                UiKit.toastLong(BilibiliLoginActivity.this, "B站登录成功" + who);
                finish();
            }

            @Override
            public void onError(String message) {
                if (button != null) {
                    button.setEnabled(true);
                }
                showCookieStatus("校验失败：" + message + "（检查网络后重试）");
                UiKit.toastLong(BilibiliLoginActivity.this,
                        "无法连接B站校验 Cookie，请检查网络后重试");
            }
        });
    }

    private void showCookieStatus(String text) {
        if (tvCookieStatus == null) {
            return;
        }
        tvCookieStatus.setVisibility(TextView.VISIBLE);
        tvCookieStatus.setText(text);
    }

    /** 从 Cookie 串里取某个键的值（不区分大小写，值到 ; 或串尾为止）。 */
    private static String extractCookieValue(String cookie, String key) {
        if (cookie == null || cookie.isEmpty()) {
            return "";
        }
        for (String part : cookie.split(";")) {
            String item = part.trim();
            int eq = item.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            if (item.substring(0, eq).trim().equalsIgnoreCase(key)) {
                return item.substring(eq + 1).trim();
            }
        }
        return "";
    }

    private void saveBilibiliCookie(String cookie) {
        if (cookie == null || cookie.isEmpty()) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences("music163_settings", MODE_PRIVATE);
        prefs.edit().putString("bilibili_cookie", cookie).apply();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPolling();
    }
}
