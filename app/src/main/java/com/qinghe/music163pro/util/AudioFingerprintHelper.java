package com.qinghe.music163pro.util;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.util.ArrayDeque;

/**
 * 网易 AFP 音频指纹生成器。
 *
 * <p>2026-12-07 重构：从「每次识别 new 一个 WebView + 重新实例化 308KB WASM + destroy」
 * 改为**进程内单例常驻 WebView**（参考 MeloX-Android 做法）。WASM runtime 在页面里
 * 只初始化一次（afp.js 的 {@code _runtimePromise} 单例），后续识别只需把 PCM 传进
 * 已就绪的 runtime。这样：
 * <ul>
 *   <li>消除反复创建/销毁 WebView 的开销与内存抖动；</li>
 *   <li>消除 WASM 反复实例化挂死导致的状态机死锁（此前自动识曲会永久停在「轮询中」）；</li>
 *   <li>请求串行执行（AFP runtime 非线程安全），失败/超时都会推进队列，绝不卡死。</li>
 * </ul>
 */
public final class AudioFingerprintHelper {

    private static final String TAG = "AudioFingerprintHelper";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int PCM16_BYTES_PER_SAMPLE = 2;
    /** 单次指纹生成超时：JS/WASM 任何环节卡死都要能回调失败，避免上层状态机死锁。 */
    private static final long FINGERPRINT_TIMEOUT_MS = 15000L;

    public interface Callback {
        void onSuccess(String fingerprintBase64, int durationSec);
        void onError(String message);
    }

    private AudioFingerprintHelper() {
    }

    /** 排队的请求；AFP runtime 只能串行使用。 */
    private static final class Request {
        final String pcmBase64;
        final int durationSec;
        final Callback callback;

        Request(String pcmBase64, int durationSec, Callback callback) {
            this.pcmBase64 = pcmBase64;
            this.durationSec = durationSec;
            this.callback = callback;
        }
    }

    private static final ArrayDeque<Request> QUEUE = new ArrayDeque<>();
    private static WebView webView;
    private static boolean runtimeReady;
    private static Request active;
    private static Runnable timeoutTask;

    /** 供外部在页面销毁时显式释放（可选；常驻 WebView 用 Application context，不泄漏 Activity）。 */
    public static void release() {
        MAIN.post(() -> {
            cancelTimeout();
            failAll("指纹服务已释放");
            runtimeReady = false;
            if (webView != null) {
                try {
                    webView.stopLoading();
                    webView.removeJavascriptInterface("AndroidFingerprintBridge");
                    webView.destroy();
                } catch (Exception e) {
                    MusicLog.w(TAG, "WebView release failed: " + e.getMessage());
                }
                webView = null;
            }
        });
    }

    public static void generateFingerprint(Activity activity, byte[] pcmData, int pcm16SampleRate,
                                           Callback callback) {
        if (activity == null || pcmData == null || pcmData.length == 0) {
            callback.onError("录音数据为空");
            return;
        }
        int durationSec = Math.max(1,
                (int) Math.ceil(pcmData.length / (pcm16SampleRate * (double) PCM16_BYTES_PER_SAMPLE)));
        String pcmBase64 = android.util.Base64.encodeToString(pcmData, android.util.Base64.NO_WRAP);
        final Context appContext = activity.getApplicationContext();
        MAIN.post(() -> {
            QUEUE.add(new Request(pcmBase64, durationSec, callback));
            ensureWebView(appContext);
            dispatchNext();
        });
    }

    /** 确保单例 WebView 已创建并开始加载指纹页面（只做一次）。 */
    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private static void ensureWebView(Context appContext) {
        if (webView != null) {
            return;
        }
        runtimeReady = false;
        webView = new WebView(appContext);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        // 指纹资源全在 app assets 本地，放行 file 访问；网络和内容访问保持关闭。
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setDomStorageEnabled(true);
        settings.setBlockNetworkLoads(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setUserAgentString(
                "Mozilla/5.0 (Linux; Android 8.1.0; Watch) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/95.0.4638.69 Mobile Safari/537.36");
        webView.addJavascriptInterface(new Bridge(), "AndroidFingerprintBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                // 页面加载完成 = JS 函数（generateFingerprintFromPcm）可用；
                // WASM runtime 首次初始化仍可能耗时，但由单次识别的 watchdog 兜底。
                runtimeReady = true;
                MusicLog.i(TAG, "指纹页面就绪，WASM runtime 常驻复用");
                dispatchNext();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        && request != null && request.isForMainFrame()) {
                    CharSequence description = error != null ? error.getDescription() : null;
                    String msg = description != null ? description.toString() : "指纹页面加载失败";
                    // 页面加载失败时 runtime 永远不会 ready，不能只 failActive（那样
                    // dispatchNext 会被 !runtimeReady 挡住、队列剩余请求永久悬挂）。
                    // 把队列里全部请求一并回调失败，保证状态机彻底闭环。
                    failAll(msg);
                }
            }
        });
        webView.loadUrl("file:///android_asset/audio_fingerprint.html");
    }

    /** 取出队首请求送入已就绪的 WebView；同一时刻只有一个活跃请求。 */
    private static void dispatchNext() {
        if (active != null || !runtimeReady || QUEUE.isEmpty() || webView == null) {
            return;
        }
        active = QUEUE.poll();
        String script = "window.generateFingerprintFromPcm(" + JSONObject.quote(active.pcmBase64) + ");";
        webView.evaluateJavascript(script, null);
        // 单次 watchdog：任何环节卡死都要推进队列，杜绝永久「轮询中」。
        cancelTimeout();
        timeoutTask = () -> failActive("指纹生成超时");
        MAIN.postDelayed(timeoutTask, FINGERPRINT_TIMEOUT_MS);
    }

    /** 当前请求成功：取走回调、清 watchdog、继续下一个。 */
    private static void succeed(String fingerprintBase64) {
        Request req = active;
        active = null;
        cancelTimeout();
        if (req == null) {
            return;
        }
        if (fingerprintBase64 == null || fingerprintBase64.isEmpty()) {
            req.callback.onError("音频指纹为空");
        } else {
            req.callback.onSuccess(fingerprintBase64, req.durationSec);
        }
        dispatchNext();
    }

    /** 当前请求失败：取走回调、清 watchdog、继续下一个（保证状态机不死锁）。 */
    private static void failActive(String message) {
        Request req = active;
        active = null;
        cancelTimeout();
        if (req == null) {
            return;
        }
        req.callback.onError(message == null || message.isEmpty() ? "指纹生成失败" : message);
        dispatchNext();
    }

    /** 失败所有排队请求（页面加载失败等不可恢复场景），确保没有请求悬挂。 */
    private static void failAll(String message) {
        Request req;
        while ((req = QUEUE.poll()) != null) {
            req.callback.onError(message);
        }
        failActive(message);
    }

    private static void cancelTimeout() {
        if (timeoutTask != null) {
            MAIN.removeCallbacks(timeoutTask);
            timeoutTask = null;
        }
    }

    private static final class Bridge {
        @JavascriptInterface
        public void onSuccess(String fingerprintBase64) {
            MAIN.post(() -> succeed(fingerprintBase64));
        }

        @JavascriptInterface
        public void onError(String message) {
            MAIN.post(() -> failActive(message));
        }
    }
}
