package com.example.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Zero-permission audio output routing detector used by Headphones-Only Audio Safety
 * to verify whether personal headphones, earbuds, or hearing aids are currently connected.
 */
object AudioRoutingHelper {

    fun isHeadphonesConnected(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return isHeadphonesConnected(am)
    }

    fun isHeadphonesConnected(audioManager: AudioManager): Boolean {
        val outputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return false
        return outputs.any { isPersonalHeadphoneType(it.type) }
    }

    @android.annotation.SuppressLint("InlinedApi")
    internal fun isPersonalHeadphoneType(deviceType: Int): Boolean = when (deviceType) {
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }
}
