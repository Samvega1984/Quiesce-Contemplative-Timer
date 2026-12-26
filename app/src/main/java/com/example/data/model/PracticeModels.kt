package com.example.data.model

/**
 * Display posture for practice tracking across Home, History, Completion, and Widgets.
 * - [PRESENCE_AND_GRACE]: Default non-punitive 30-day presence + weekly rhythm with grace days.
 * - [CLASSIC_STREAK]: Opt-in consecutive day streak counters.
 * - [HIDE_ALL_STATS]: Minimalist practice log with zero numeric metrics or charts.
 */
enum class ConsistencyDisplayMode(
    val id: String,
    val displayName: String,
    val description: String,
) {
    PRESENCE_AND_GRACE(
        id = "presence_grace",
        displayName = "Presence & Grace Days",
        description = "30-day presence and weekly rhythm with emergency grace days",
    ),
    CLASSIC_STREAK(
        id = "classic_streak",
        displayName = "Classic Streak",
        description = "Consecutive day counter alongside practice stats",
    ),
    HIDE_ALL_STATS(
        id = "hide_all_stats",
        displayName = "Hide All Statistics",
        description = "Pure minimalist practice log without metrics or charts",
    );

    companion object {
        fun fromId(id: String?): ConsistencyDisplayMode =
            entries.firstOrNull { it.id == id } ?: PRESENCE_AND_GRACE
    }
}

/**
 * A single timed (or open-ended final) phase within a structured multi-stage meditation preset
 * (for example: 5m Breath Pacing -> 15m Silent Stillness).
 *
 * When [durationSec] <= 0 (encoded as `-1` on the final stage), the stage runs open-ended
 * counting upward until the practitioner ends the sit.
 *
 * Optional per-stage overrides (`null` = inherit from the profile or app defaults):
 * - [transitionBellId]: Bell sounded upon entering this stage (stages 2+).
 * - [ambientSoundId]: Ambient soundscape active during this stage (including Silence).
 * - [breathPacerEnabled]: Explicit On/Off override for the breath pacer during this stage.
 */
data class SessionStage(
    val label: String,
    val durationSec: Int,
    val transitionBellId: String? = null,
    val ambientSoundId: String? = null,
    val breathPacerEnabled: Boolean? = null,
) {
    val isOpenEnded: Boolean
        get() = durationSec <= 0

    val durationMinutes: Int
        get() = if (isOpenEnded) 0 else (durationSec / 60).coerceAtLeast(1)

    val transitionBellOverride: BellSound?
        get() = transitionBellId?.takeIf { it.isNotBlank() }?.let { id ->
            BellSound.entries.firstOrNull { it.id == id }
        }

    val ambientSoundOverride: AmbientSound?
        get() = ambientSoundId?.takeIf { it.isNotBlank() }?.let { id ->
            AmbientSound.entries.firstOrNull { it.id == id }
        }

    val hasCueOverrides: Boolean
        get() = hasCueOverrides(isFirstStage = false)

    fun hasCueOverrides(isFirstStage: Boolean): Boolean =
        (!isFirstStage && transitionBellOverride != null) ||
            ambientSoundOverride != null ||
            breathPacerEnabled != null

    fun cueSummary(isFirstStage: Boolean): String {
        val parts = buildList {
            if (isOpenEnded) add("Open-ended")
            if (!isFirstStage) {
                transitionBellOverride?.let { add(it.displayName) }
            }
            ambientSoundOverride?.let { add(it.displayName) }
            when (breathPacerEnabled) {
                true -> add("Breath on")
                false -> add("Breath off")
                null -> Unit
            }
        }
        return if (parts.isEmpty()) "Default cues" else parts.joinToString(" · ")
    }

    companion object {
        const val OPEN_ENDED_DURATION_SEC = -1
    }
}

data class StageTemplate(
    val title: String,
    val summary: String,
    val stages: List<SessionStage>,
    val cooldownSec: Int = 0,
    val openingText: String = "",
    val closingText: String = "",
)

/**
 * Pure-Kotlin serializer/deserializer for stage lists stored in Room and JSON backups.
 * Uses an escaped line-delimited format (`durationSec|label` or `durationSec|label|bellId|ambientId|breath`)
 * so legacy 2-field strings decode identically while per-stage cues and open-ended final stages round-trip cleanly.
 */
object SessionStageCodec {
    val STARTER_TEMPLATES: List<StageTemplate> = listOf(
        StageTemplate(
            title = "Breath → Silence",
            summary = "5m 0.1 Hz Breath → 15m Silence · 30s cool-off",
            stages = listOf(
                SessionStage(
                    label = "Resonance Breath",
                    durationSec = 5 * 60,
                    breathPacerEnabled = true,
                ),
                SessionStage(
                    label = "Silent Stillness",
                    durationSec = 15 * 60,
                    ambientSoundId = AmbientSound.SILENCE.id,
                    breathPacerEnabled = false,
                ),
            ),
            cooldownSec = 30,
        ),
        StageTemplate(
            title = "Centering Prayer 20m",
            summary = "2m Settling → 18m Silent Consent · 2m silent close",
            stages = listOf(
                SessionStage(
                    label = "Settling",
                    durationSec = 2 * 60,
                    ambientSoundId = AmbientSound.SILENCE.id,
                ),
                SessionStage(
                    label = "Centering Silence",
                    durationSec = 18 * 60,
                    ambientSoundId = AmbientSound.SILENCE.id,
                ),
            ),
            cooldownSec = 120,
            openingText = "Be still and consent to presence.",
            closingText = "Return gently into the day in peace.",
        ),
        StageTemplate(
            title = "Zazen + Kinhin",
            summary = "25m Zazen → 10m Kinhin Walking → 20m Zazen",
            stages = listOf(
                SessionStage("Zazen", 25 * 60, ambientSoundId = AmbientSound.SILENCE.id),
                SessionStage("Kinhin Walking", 10 * 60, transitionBellId = BellSound.WOODBLOCK.id),
                SessionStage("Zazen", 20 * 60, ambientSoundId = AmbientSound.SILENCE.id),
            ),
        ),
        StageTemplate(
            title = "Metta · Breath · Open",
            summary = "5m Metta → 15m Breath → 5m Open Awareness",
            stages = listOf(
                SessionStage("Metta", 5 * 60),
                SessionStage("Breath Awareness", 15 * 60),
                SessionStage("Open Awareness", 5 * 60),
            ),
        ),
        StageTemplate(
            title = "Walking · Sitting",
            summary = "15m Walking → 25m Sitting",
            stages = listOf(
                SessionStage("Walking Meditation", 15 * 60),
                SessionStage("Sitting Stillness", 25 * 60),
            ),
        ),
        StageTemplate(
            title = "Chant · Silence · Dedication",
            summary = "3m Chant → 20m Silence → 2m Dedication",
            stages = listOf(
                SessionStage("Chant / Intention", 3 * 60),
                SessionStage("Silent Stillness", 20 * 60),
                SessionStage("Dedication", 2 * 60),
            ),
        ),
    )

    fun encode(stages: List<SessionStage>): String {
        val normalized = stages.mapIndexedNotNull { idx, stage ->
            val isLast = idx == stages.lastIndex
            if (stage.isOpenEnded) {
                if (isLast && stages.size >= 2) stage.copy(durationSec = SessionStage.OPEN_ENDED_DURATION_SEC) else null
            } else if (stage.durationSec >= 60) {
                stage
            } else {
                null
            }
        }
        if (normalized.size < 2) return ""
        // Ensure at least one timed stage precedes an open-ended final stage
        if (normalized.all { it.isOpenEnded }) return ""
        val cleaned = normalized.mapIndexed { idx, stage ->
            val safeLabel = stage.label.trim()
                .ifBlank { "Stage" }
                .replace("|", "/")
                .replace("\n", " ")
                .replace("\r", " ")
            val safeDuration = if (stage.isOpenEnded && idx == normalized.lastIndex) {
                SessionStage.OPEN_ENDED_DURATION_SEC
            } else {
                stage.durationSec.coerceIn(60, 180 * 60)
            }
            val bellToken = if (idx == 0) "" else stage.transitionBellOverride?.id.orEmpty()
            val ambientToken = stage.ambientSoundOverride?.id.orEmpty()
            val breathToken = when (stage.breathPacerEnabled) {
                true -> "1"
                false -> "0"
                null -> ""
            }
            if (bellToken.isEmpty() && ambientToken.isEmpty() && breathToken.isEmpty()) {
                "$safeDuration|$safeLabel"
            } else {
                "$safeDuration|$safeLabel|$bellToken|$ambientToken|$breathToken"
            }
        }
        return if (cleaned.size < 2) "" else cleaned.joinToString("\n")
    }

    fun decode(raw: String?): List<SessionStage> {
        if (raw.isNullOrBlank()) return emptyList()
        val rawLines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val parsed = rawLines.mapIndexedNotNull { idx, trimmed ->
            val parts = trimmed.split('|')
            if (parts.size < 2) return@mapIndexedNotNull null
            val sec = parts[0].trim().toIntOrNull() ?: return@mapIndexedNotNull null
            val isFinalOpenEnded = sec <= 0 && idx == rawLines.lastIndex && rawLines.size >= 2
            if (!isFinalOpenEnded && sec < 60) return@mapIndexedNotNull null
            val label = parts[1].trim().ifBlank { "Stage" }
            val bellId = parts.getOrNull(2)?.trim()?.takeIf { id ->
                id.isNotEmpty() && BellSound.entries.any { it.id == id }
            }
            val ambientId = parts.getOrNull(3)?.trim()?.takeIf { id ->
                id.isNotEmpty() && AmbientSound.entries.any { it.id == id }
            }
            val breathOverride = when (parts.getOrNull(4)?.trim()) {
                "1", "true" -> true
                "0", "false" -> false
                else -> null
            }
            SessionStage(
                label = label,
                durationSec = if (isFinalOpenEnded) SessionStage.OPEN_ENDED_DURATION_SEC else sec.coerceIn(60, 180 * 60),
                transitionBellId = bellId,
                ambientSoundId = ambientId,
                breathPacerEnabled = breathOverride,
            )
        }
        if (parsed.size < 2 || parsed.all { it.isOpenEnded }) return emptyList()
        return parsed
    }

    /**
     * Computes cumulative elapsed-second boundaries where stage transitions occur.
     * For stages [300s, 900s, 300s], returns [300, 1200] (transition into stage 2 and stage 3).
     * For stages [300s, OPEN_ENDED], returns [300].
     */
    fun transitionBoundariesSec(stages: List<SessionStage>): List<Int> {
        if (stages.size < 2) return emptyList()
        val boundaries = mutableListOf<Int>()
        var cumulative = 0
        for (i in 0 until stages.lastIndex) {
            if (stages[i].isOpenEnded) break
            cumulative += stages[i].durationSec
            boundaries.add(cumulative)
        }
        return boundaries
    }
}

/**
 * Curated and user-defined practice tags practitioners can attach to completed or manual sessions.
 */
object PracticeTags {
    const val MAX_TAG_LENGTH = 24
    const val MAX_CUSTOM_TAGS = 24

    val ALL: List<String> = listOf(
        "Sitting",
        "Walking",
        "Breath",
        "Metta",
        "Body Scan",
        "Open Awareness",
        "Chanting",
        "Contemplative",
        "Retreat",
    )

    /** Gentle, non-judgmental reflection prompts offered only when requested. */
    val REFLECTION_PROMPTS: List<String> = listOf(
        "What felt most present during this sit?",
        "How does the body feel right now?",
        "What gently settled as the minutes passed?",
        "Was there a recurring thought or emotion worth noting?",
        "What intention would you like to carry into the rest of the day?",
        "Where did attention naturally return when it wandered?",
    )

    fun sanitizeTag(raw: String): String? {
        val cleaned = raw
            .replace(",", " ")
            .replace("|", " ")
            .replace("\n", " ")
            .replace("\r", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_TAG_LENGTH)
        return cleaned.takeIf { it.isNotEmpty() }
    }

    fun mergeWithCustom(customTags: Collection<String>): List<String> {
        val seenLower = HashSet<String>()
        val result = mutableListOf<String>()
        ALL.forEach { tag ->
            if (seenLower.add(tag.lowercase())) result.add(tag)
        }
        customTags.forEach { raw ->
            val clean = sanitizeTag(raw) ?: return@forEach
            if (seenLower.add(clean.lowercase())) result.add(clean)
        }
        return result
    }

    fun encode(tags: Collection<String>): String = tags
        .mapNotNull { sanitizeTag(it) }
        .distinctBy { it.lowercase() }
        .joinToString(",")

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { sanitizeTag(it) }
            .distinctBy { it.lowercase() }
    }
}

/**
 * Non-evaluative post-sit affect labels supporting implicit emotion regulation
 * (Torre & Lieberman, 2018) without scoring or judging a sit.
 */
object AffectStates {
    val ALL: List<String> = listOf(
        "Settled",
        "Restless",
        "Clear",
        "Heavy",
        "Grateful",
    )

    fun sanitize(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        return ALL.firstOrNull { it.equals(clean, ignoreCase = true) } ?: ""
    }
}
