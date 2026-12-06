package com.example.data.model

enum class BellSound(
    val id: String,
    val displayName: String,
    val subtitle: String,
) {
    TIBETAN_BOWL("tibetan_bowl", "Tibetan Bowl", "Warm resonant bronze"),
    TINGSHA("tingsha", "Tingsha Cymbals", "Crisp metallic shimmer"),
    ZEN_GONG("zen_gong", "Zen Gong", "Deep grounding sustain"),
    WOODBLOCK("woodblock", "Soft Woodblock", "Gentle hollow click"),
    CHIME("chime", "Chime", "Delicate crystalline bell"),
    NONE("none", "None (Vibrate)", "Silent haptic cue");

    companion object {
        fun fromId(id: String?): BellSound =
            entries.firstOrNull { it.id == id } ?: TIBETAN_BOWL
    }
}

enum class AmbientSound(
    val id: String,
    val displayName: String,
    val subtitle: String,
) {
    SILENCE("silence", "Silence", "Pure quiet"),
    RAIN("rain", "Rain", "Soft steady rainfall"),
    BROWN_NOISE("brown_noise", "Brown Noise", "Deep velvety rumble"),
    PINK_NOISE("pink_noise", "Pink Noise", "Balanced gentle hush"),
    STREAM("stream", "Stream", "Calm flowing brook");

    companion object {
        fun fromId(id: String?): AmbientSound =
            entries.firstOrNull { it.id == id } ?: SILENCE
    }
}

enum class IntervalMode(
    val id: String,
    val displayName: String,
) {
    OFF("off", "Off"),
    FIXED("fixed", "Fixed Interval"),
    HALFWAY("halfway", "Halfway Bell"),
    QUARTERS("quarters", "Quarter Bells"),
    RANDOM("random", "Random Bells");

    companion object {
        fun fromId(id: String?): IntervalMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}
