package com.example.data.model

/**
 * A single timed phase within a structured multi-stage meditation preset
 * (for example: 5m Metta -> 20m Breath Awareness -> 5m Open Awareness).
 */
data class SessionStage(
    val label: String,
    val durationSec: Int,
) {
    val durationMinutes: Int
        get() = (durationSec / 60).coerceAtLeast(1)
}

data class StageTemplate(
    val title: String,
    val summary: String,
    val stages: List<SessionStage>,
)

/**
 * Pure-Kotlin serializer/deserializer for stage lists stored in Room and JSON backups.
 * Uses an escaped line-delimited format (`durationSec|label`) so it stays lightweight,
 * readable, and testable on the JVM without external JSON dependencies.
 */
object SessionStageCodec {
    val STARTER_TEMPLATES: List<StageTemplate> = listOf(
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
        val cleaned = stages
            .filter { it.durationSec >= 60 }
            .map { stage ->
                val safeLabel = stage.label.trim()
                    .ifBlank { "Stage" }
                    .replace("|", "/")
                    .replace("\n", " ")
                    .replace("\r", " ")
                "${stage.durationSec.coerceIn(60, 180 * 60)}|$safeLabel"
            }
        return if (cleaned.size < 2) "" else cleaned.joinToString("\n")
    }

    fun decode(raw: String?): List<SessionStage> {
        if (raw.isNullOrBlank()) return emptyList()
        val parsed = raw.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            val sep = trimmed.indexOf('|')
            if (sep <= 0) return@mapNotNull null
            val sec = trimmed.substring(0, sep).trim().toIntOrNull() ?: return@mapNotNull null
            val label = trimmed.substring(sep + 1).trim().ifBlank { "Stage" }
            if (sec < 60) return@mapNotNull null
            SessionStage(label = label, durationSec = sec.coerceIn(60, 180 * 60))
        }
        return if (parsed.size < 2) emptyList() else parsed
    }

    /**
     * Computes cumulative elapsed-second boundaries where stage transitions occur.
     * For stages [300s, 900s, 300s], returns [300, 1200] (transition into stage 2 and stage 3).
     */
    fun transitionBoundariesSec(stages: List<SessionStage>): List<Int> {
        if (stages.size < 2) return emptyList()
        val boundaries = mutableListOf<Int>()
        var cumulative = 0
        for (i in 0 until stages.lastIndex) {
            cumulative += stages[i].durationSec
            boundaries.add(cumulative)
        }
        return boundaries
    }
}

/**
 * Curated optional practice tags practitioners can attach to completed or manual sessions.
 */
object PracticeTags {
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

    fun encode(tags: Collection<String>): String = tags
        .map { it.trim().replace(",", "") }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(",")

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
}
