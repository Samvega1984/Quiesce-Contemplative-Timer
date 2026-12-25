package com.example.data.model

/**
 * Type of block inside a gentle half-day or full-day Retreat Rhythm schedule.
 */
enum class RetreatBlockKind(val id: String, val displayName: String) {
    SIT("sit", "Sit"),
    BREAK("break", "Mindful Break");

    companion object {
        fun fromId(id: String?): RetreatBlockKind =
            entries.firstOrNull { it.id == id } ?: SIT
    }
}

/**
 * A single scheduled block in a Retreat Day plan (either a meditation sit or a mindful break/walk).
 */
data class RetreatBlock(
    val label: String,
    val durationSec: Int,
    val kind: RetreatBlockKind = RetreatBlockKind.SIT,
    val presetId: Long? = null,
    val bellSoundId: String? = null,
    val ambientSoundId: String? = null,
) {
    val durationMinutes: Int
        get() = (durationSec / 60).coerceAtLeast(1)

    val bellSoundOverride: BellSound?
        get() = bellSoundId?.takeIf { it.isNotBlank() }?.let { id ->
            BellSound.entries.firstOrNull { it.id == id }
        }

    val ambientSoundOverride: AmbientSound?
        get() = ambientSoundId?.takeIf { it.isNotBlank() }?.let { id ->
            AmbientSound.entries.firstOrNull { it.id == id }
        }
}

data class RetreatTemplate(
    val title: String,
    val subtitle: String,
    val blocks: List<RetreatBlock>,
) {
    val totalMinutes: Int get() = blocks.sumOf { it.durationMinutes }
    val sitCount: Int get() = blocks.count { it.kind == RetreatBlockKind.SIT }
}

/**
 * Pure-Kotlin line-delimited codec for storing [RetreatBlock] schedules inside Room and JSON backups.
 * Format: `kind|durationSec|label|presetId|bellId|ambientId`
 */
object RetreatBlockCodec {
    const val MAX_BLOCKS = 12

    val STARTER_TEMPLATES: List<RetreatTemplate> = listOf(
        RetreatTemplate(
            title = "Silent Evening",
            subtitle = "3 blocks · 45m gentle transition into stillness",
            blocks = listOf(
                RetreatBlock("Settling Sit", 15 * 60, RetreatBlockKind.SIT),
                RetreatBlock("Mindful Walk", 10 * 60, RetreatBlockKind.BREAK),
                RetreatBlock("Quiet Stillness", 20 * 60, RetreatBlockKind.SIT),
            ),
        ),
        RetreatTemplate(
            title = "Half-Day Sanctuary",
            subtitle = "4 blocks · 1h 20m alternating sitting and walking",
            blocks = listOf(
                RetreatBlock("Morning Sit", 25 * 60, RetreatBlockKind.SIT),
                RetreatBlock("Walking Meditation", 15 * 60, RetreatBlockKind.BREAK),
                RetreatBlock("Silent Stillness", 25 * 60, RetreatBlockKind.SIT),
                RetreatBlock("Loving-Kindness", 15 * 60, RetreatBlockKind.SIT),
            ),
        ),
        RetreatTemplate(
            title = "Full-Day Retreat",
            subtitle = "6 blocks · 2h 20m unhurried contemplative rhythm",
            blocks = listOf(
                RetreatBlock("Dawn Sit", 30 * 60, RetreatBlockKind.SIT),
                RetreatBlock("Walking Meditation", 15 * 60, RetreatBlockKind.BREAK),
                RetreatBlock("Breath & Body", 30 * 60, RetreatBlockKind.SIT),
                RetreatBlock("Tea & Quiet Rest", 20 * 60, RetreatBlockKind.BREAK),
                RetreatBlock("Open Awareness", 30 * 60, RetreatBlockKind.SIT),
                RetreatBlock("Evening Dedication", 15 * 60, RetreatBlockKind.SIT),
            ),
        ),
    )

    fun encode(blocks: List<RetreatBlock>): String {
        val cleaned = blocks
            .take(MAX_BLOCKS)
            .filter { it.durationSec >= 60 }
            .map { block ->
                val safeLabel = block.label.trim()
                    .ifBlank { if (block.kind == RetreatBlockKind.SIT) "Sit" else "Break" }
                    .replace("|", "/")
                    .replace("\n", " ")
                    .replace("\r", " ")
                    .take(40)
                val safeDuration = block.durationSec.coerceIn(60, 180 * 60)
                val presetToken = block.presetId?.takeIf { it > 0L }?.toString().orEmpty()
                val bellToken = block.bellSoundOverride?.id.orEmpty()
                val ambientToken = block.ambientSoundOverride?.id.orEmpty()
                listOf(
                    block.kind.id,
                    safeDuration.toString(),
                    safeLabel,
                    presetToken,
                    bellToken,
                    ambientToken,
                ).joinToString("|")
            }
        return cleaned.joinToString("\n")
    }

    fun decode(raw: String?): List<RetreatBlock> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            val parts = trimmed.split('|')
            if (parts.size < 3) return@mapNotNull null
            val kind = RetreatBlockKind.fromId(parts[0].trim())
            val sec = parts[1].trim().toIntOrNull() ?: return@mapNotNull null
            if (sec < 60) return@mapNotNull null
            val label = parts[2].trim().ifBlank { if (kind == RetreatBlockKind.SIT) "Sit" else "Break" }
            val presetId = parts.getOrNull(3)?.trim()?.toLongOrNull()?.takeIf { it > 0L }
            val bellId = parts.getOrNull(4)?.trim()?.takeIf { id ->
                id.isNotEmpty() && BellSound.entries.any { it.id == id }
            }
            val ambientId = parts.getOrNull(5)?.trim()?.takeIf { id ->
                id.isNotEmpty() && AmbientSound.entries.any { it.id == id }
            }
            RetreatBlock(
                label = label,
                durationSec = sec.coerceIn(60, 180 * 60),
                kind = kind,
                presetId = presetId,
                bellSoundId = bellId,
                ambientSoundId = ambientId,
            )
        }.take(MAX_BLOCKS)
    }

    fun isBlockCompleted(completedMask: Long, index: Int): Boolean {
        if (index !in 0 until 62) return false
        return (completedMask and (1L shl index)) != 0L
    }

    fun markBlockCompleted(completedMask: Long, index: Int): Long {
        if (index !in 0 until 62) return completedMask
        return completedMask or (1L shl index)
    }

    fun completedCount(completedMask: Long, totalBlocks: Int): Int {
        val count = totalBlocks.coerceIn(0, 62)
        var done = 0
        for (i in 0 until count) {
            if (isBlockCompleted(completedMask, i)) done++
        }
        return done
    }

    fun nextIncompleteIndex(completedMask: Long, totalBlocks: Int): Int? {
        val count = totalBlocks.coerceIn(0, 62)
        for (i in 0 until count) {
            if (!isBlockCompleted(completedMask, i)) return i
        }
        return null
    }
}
