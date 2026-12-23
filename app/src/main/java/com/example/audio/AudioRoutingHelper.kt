package com.example.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Classifies the active audio output path for DSP tuning and UI clarity:
 * - [PHONE_SPEAKER]: built-in phone speaker only (engages 80 Hz subsonic guard + 185 Hz warmth).
 * - [HEADPHONES]: wired/USB/BLE headphones, headsets, or hearing aids (full-range 25 Hz).
 * - [EXTERNAL_AUDIO]: Bluetooth A2DP/BLE speakers or headphones, USB DACs, AUX, or HDMI (full-range 25 Hz).
 */
enum class AudioOutputRoute {
    PHONE_SPEAKER,
    HEADPHONES,
    EXTERNAL_AUDIO,
}

/**
 * Zero-permission audio output routing detector used by:
 * 1. Headphones-Only Audio Safety ([isHeadphonesConnected]) — strictly requires personal audio devices.
 * 2. Phone Speaker Optimization ([classifyOutputRoute]) —
 *    distinguishes the tiny built-in phone speaker from full-range headphones, Bluetooth speakers,
 *    USB-C DACs, and AUX/HDMI outputs.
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

    fun classifyOutputRoute(context: Context): AudioOutputRoute {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioOutputRoute.PHONE_SPEAKER
        return classifyOutputRoute(am)
    }

    fun classifyOutputRoute(audioManager: AudioManager): AudioOutputRoute {
        val outputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return AudioOutputRoute.PHONE_SPEAKER
        return classifyOutputDeviceTypes(outputs.map { it.type })
    }

    @android.annotation.SuppressLint("InlinedApi")
    internal fun classifyOutputDeviceTypes(deviceTypes: Collection<Int>): AudioOutputRoute {
        if (deviceTypes.any { isDedicatedHeadphoneType(it) }) {
            return AudioOutputRoute.HEADPHONES
        }
        if (deviceTypes.any { isExternalFullRangeOutputType(it) }) {
            return AudioOutputRoute.EXTERNAL_AUDIO
        }
        return AudioOutputRoute.PHONE_SPEAKER
    }

    /**
     * Strict personal-listening check for Headphones-Only Audio Safety (never includes room speakers).
     */
    @android.annotation.SuppressLint("InlinedApi")
    internal fun isPersonalHeadphoneType(deviceType: Int): Boolean = when (deviceType) {
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }

    /**
     * Unambiguously personal headphones/earbuds (excluding A2DP which can be a Bluetooth speaker).
     */
    @android.annotation.SuppressLint("InlinedApi")
    internal fun isDedicatedHeadphoneType(deviceType: Int): Boolean = when (deviceType) {
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }

    /**
     * Any external audio output with larger drivers than a phone speaker (headphones, Bluetooth
     * A2DP & LE Audio speakers, USB DACs/speakers, AUX/Line-Out, and HDMI) that should receive
     * full-range 25 Hz synthesis instead of 80 Hz Phone Speaker Mode protection.
     */
    @android.annotation.SuppressLint("InlinedApi")
    internal fun isExternalFullRangeOutputType(deviceType: Int): Boolean =
        isPersonalHeadphoneType(deviceType) || when (deviceType) {
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_AUX_LINE,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_LINE_DIGITAL,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_HDMI_ARC,
            AudioDeviceInfo.TYPE_HDMI_EARC -> true
            else -> false
        }
}
