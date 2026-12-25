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
    CUSTOM("custom", "Custom Bell", "Imported local audio"),
    NONE("none", "None (Vibrate)", "Silent haptic cue");

    companion object {
        val builtInSounds: List<BellSound>
            get() = listOf(TIBETAN_BOWL, TINGSHA, ZEN_GONG, WOODBLOCK, CHIME, NONE)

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
        contemplativeUse = "Natural soundscapes reliably ease stress while softly masking sudden room sounds.",
        category = AmbientCategory.NATURAL,
    ),
    STREAM(
        id = "stream",
        displayName = "Stream",
        subtitle = "Calm flowing brook",
        acousticSpec = "Riverbed current · stone eddies · micro-bubbles",
        contemplativeUse = "Living water acoustics ease nervous-system tension and gently anchor attention.",
        category = AmbientCategory.NATURAL,
    ),
    BROWN_NOISE(
        id = "brown_noise",
        displayName = "Brown Noise",
        subtitle = "Deep velvety rumble",
        acousticSpec = "−6 dB/oct (1/f²) · deep bass",
        contemplativeUse = "Masks low traffic and HVAC rumble; keep volume modest and try Silence or Nature if focus feels dull.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    PINK_NOISE(
        id = "pink_noise",
        displayName = "Pink Noise",
        subtitle = "Balanced 1/f hush",
        acousticSpec = "−3 dB/oct (1/f) · equal energy per octave",
        contemplativeUse = "Helpful for ADHD focus and steady masking; non-ADHD practitioners often settle better with Silence or Nature.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    GREEN_NOISE(
        id = "green_noise",
        displayName = "Green Noise",
        subtitle = "Warm mid-band breeze",
        acousticSpec = "500 Hz mid-band contour · gentle foliage sway",
        contemplativeUse = "Softens sub-bass and high hiss for relaxed, nature-like masking during wind-down.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    GREY_NOISE(
        id = "grey_noise",
        displayName = "Grey Noise",
        subtitle = "Perceptually flat",
        acousticSpec = "Inverse ISO 226 · volume-adaptive contour",
        contemplativeUse = "Dips the sensitive 2–5 kHz ear-canal peak for long, low-fatigue environmental masking.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    SOFT_WHITE(
        id = "soft_white",
        displayName = "Soft White",
        subtitle = "Silk broadband veil",
        acousticSpec = "Gaussian white · −3 dB high-shelf > 8 kHz",
        contemplativeUse = "Masks nearby chatter and can aid ADHD focus; Silence or Nature is often calmer for quiet rooms.",
        category = AmbientCategory.ACOUSTIC_COLOR,
    ),
    VELVET_NOISE(
        id = "velvet_noise",
        displayName = "Velvet Noise",
        subtitle = "Ultra-smooth mist",
        acousticSpec = "Sparse high-density impulses · ultra-low CPU",
        contemplativeUse = "Perceptually silkier masking than white noise with minimal battery draw on long sits.",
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
