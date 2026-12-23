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

enum class AmbientCategory {
    NATURAL,
    ACOUSTIC_COLOR,
}

enum class AmbientSound(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val acousticSpec: String,
    val contemplativeUse: String,
    val category: AmbientCategory,
) {
    SILENCE(
        id = "silence",
        displayName = "Silence",
        subtitle = "Pure quiet",
        acousticSpec = "No background audio",
        contemplativeUse = "Unaccompanied stillness and natural room presence.",
        category = AmbientCategory.NATURAL,
    ),
    RAIN(
        id = "rain",
        displayName = "Rain",
        subtitle = "Soft steady rainfall",
        acousticSpec = "Layered pink canopy · broadband leaf patter",
        contemplativeUse = "Gently masks sudden environmental sounds with calm outdoor depth.",
        category = AmbientCategory.NATURAL,
    ),
    STREAM(
        id = "stream",
        displayName = "Stream",
        subtitle = "Calm flowing brook",
        acousticSpec = "Riverbed current · stone eddies · micro-bubbles",
        contemplativeUse = "Steady, living water flow that anchors wandering attention.",
        category = AmbientCategory.NATURAL,
    ),
    BROWN_NOISE(
        id = "brown_noise",
        displayName = "Brown Noise",
        subtitle = "Deep velvety rumble",
        acousticSpec = "−6 dB/oct (1/f²) · deep bass",
        contemplativeUse = "Masks traffic and HVAC rumble; keep volume gentle as deep bass can feel quieter than it is.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    PINK_NOISE(
        id = "pink_noise",
        displayName = "Pink Noise",
        subtitle = "Balanced 1/f hush",
        acousticSpec = "−3 dB/oct (1/f) · equal energy per octave",
        contemplativeUse = "Balanced, steady focus and masking; pair with a fade-out timer for evening wind-down.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    GREEN_NOISE(
        id = "green_noise",
        displayName = "Green Noise",
        subtitle = "Warm mid-band breeze",
        acousticSpec = "500 Hz mid-band contour · gentle foliage sway",
        contemplativeUse = "Softens sub-bass and high hiss for relaxed, nature-like meditation wind-down.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    GREY_NOISE(
        id = "grey_noise",
        displayName = "Grey Noise",
        subtitle = "Perceptually flat",
        acousticSpec = "Inverse ISO 226 · volume-adaptive contour",
        contemplativeUse = "Dips the sensitive 2–5 kHz ear-canal peak for long, low-fatigue masking.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    SOFT_WHITE(
        id = "soft_white",
        displayName = "Soft White",
        subtitle = "Silk broadband veil",
        acousticSpec = "Gaussian white · −3 dB high-shelf > 8 kHz",
        contemplativeUse = "Masks nearby speech and chatter while softening piercing upper sibilance.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    VELVET_NOISE(
        id = "velvet_noise",
        displayName = "Velvet Noise",
        subtitle = "Ultra-smooth mist",
        acousticSpec = "Sparse high-density impulses · ultra-low CPU",
        contemplativeUse = "Perceptually silkier than white noise with minimal battery draw on long sits.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    );

    val isBassDominant: Boolean
        get() = this == BROWN_NOISE || this == STREAM

    companion object {
        val naturalSounds: List<AmbientSound>
            get() = entries.filter { it.category == AmbientCategory.NATURAL }

        val acousticColors: List<AmbientSound>
            get() = entries.filter { it.category == AmbientCategory.ACOUSTIC_COLOR }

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
