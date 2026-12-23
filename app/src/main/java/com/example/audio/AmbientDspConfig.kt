package com.example.audio

/**
 * Live runtime acoustic parameters read lock-free on the real-time ambient audio render thread.
 */
data class AmbientDspConfig(
    /**
     * When true (e.g. built-in phone speaker without headphones), engages an 80 Hz 2nd-order
     * Butterworth subsonic guard plus a gentle 185 Hz warmth shelf so tiny phone drivers
     * reproduce rich body without excursion distortion.
     * When false (headphones / external audio), uses full-range 25 Hz Butterworth DC protection.
     */
    val phoneSpeakerMode: Boolean = false,
    /**
     * Enables subtle organic breathing amplitude modulation (0.05–0.15 Hz, ±1.5 dB)
     * evoking calm rhythmic presence without disrupting acoustic masking.
     */
    val breathModulationEnabled: Boolean = false,
    /**
     * Modulation rate in Hz, clamped to the physiological breathing band [0.05, 0.15] Hz
     * (6.7 to 20 seconds per full breath cycle; default 0.10 Hz = 10s cycle).
     */
    val breathRateHz: Double = 0.10,
    /**
     * Current UI volume slider fraction [0f, 1f], used by Grey Noise for dynamic ISO 226
     * equal-loudness compensation (curves flatten naturally as listening SPL rises).
     */
    val volumeFraction: Float = 0.65f,
) {
    val safeBreathRateHz: Double
        get() = breathRateHz.coerceIn(0.05, 0.15)
}
