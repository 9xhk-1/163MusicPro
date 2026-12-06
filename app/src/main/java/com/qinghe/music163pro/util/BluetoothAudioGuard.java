package com.qinghe.music163pro.util;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.media.AudioManager;

import java.util.List;

/**
 * 蓝牙音频设备检测（2026-12-06 新增，供「防误触模式」判定）。
 *
 * <p>两条判定路径都要看，单看一条会漏：</p>
 * <ul>
 *   <li>{@link AudioManager#isBluetoothA2dpOn()}：当前音频确实走蓝牙 A2DP；</li>
 *   <li>{@link BluetoothManager#getConnectedDevices(int)}：耳机已配对连接但音频焦点还没切过去
 *       （例如刚连上还没切输出），这时也算「已连接」。</li>
 * </ul>
 */
public final class BluetoothAudioGuard {

    private BluetoothAudioGuard() {
    }

    /** 是否已连接蓝牙耳机 / 蓝牙音频设备。 */
    public static boolean isBluetoothAudioConnected(Context context) {
        if (context == null) {
            return false;
        }
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null && (am.isBluetoothA2dpOn() || am.isBluetoothScoOn())) {
                return true;
            }
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                return false;
            }
            BluetoothManager bm =
                    (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
            if (bm == null) {
                return false;
            }
            int[] profiles = {BluetoothProfile.HEADSET, BluetoothProfile.A2DP};
            for (int profile : profiles) {
                List<BluetoothDevice> devices = bm.getConnectedDevices(profile);
                if (devices != null && !devices.isEmpty()) {
                    return true;
                }
            }
        } catch (Exception | LinkageError ignored) {
            // 没有蓝牙硬件 / 权限被拒时按「未连接」处理，防误触模式会禁止播放
        }
        return false;
    }
}
