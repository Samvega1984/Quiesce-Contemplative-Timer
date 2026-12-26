package com.example.health

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import com.example.data.local.MeditationSession
import com.example.data.model.PracticeTags
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthConnectStatus(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val supportsMindfulness: Boolean = false,
    val hasWritePermission: Boolean = false,
) {
    val canWrite: Boolean
        get() = availability == HealthConnectAvailability.AVAILABLE &&
            supportsMindfulness &&
            hasWritePermission
}

/**
 * Optional, strictly on-device Health Connect bridge for writing completed meditation sessions
 * as native MindfulnessSessionRecord entries (Android 8.0 / API 26+).
 */
@OptIn(ExperimentalMindfulnessSessionApi::class)
class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setOf(HealthPermission.getWritePermission(MindfulnessSessionRecord::class))
        } else {
            emptySet()
        }

    suspend fun getStatus(): HealthConnectStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectStatus(availability = HealthConnectAvailability.UNAVAILABLE)
        }
        return runCatching { getStatusApi26() }
            .getOrDefault(HealthConnectStatus(availability = HealthConnectAvailability.UNAVAILABLE))
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun getStatusApi26(): HealthConnectStatus {
        val sdkStatus = HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)
        return when (sdkStatus) {
            HealthConnectClient.SDK_UNAVAILABLE ->
                HealthConnectStatus(availability = HealthConnectAvailability.UNAVAILABLE)
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectStatus(availability = HealthConnectAvailability.UPDATE_REQUIRED)
            HealthConnectClient.SDK_AVAILABLE -> {
                val client = HealthConnectClient.getOrCreate(context)
                val featureAvailable = runCatching {
                    client.features.getFeatureStatus(
                        HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION
                    ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
                }.getOrDefault(false)
                val granted = runCatching {
                    client.permissionController.getGrantedPermissions()
                }.getOrDefault(emptySet())
                HealthConnectStatus(
                    availability = HealthConnectAvailability.AVAILABLE,
                    supportsMindfulness = featureAvailable,
                    hasWritePermission = granted.containsAll(requiredPermissions),
                )
            }
            else -> HealthConnectStatus(availability = HealthConnectAvailability.UNAVAILABLE)
        }
    }

    suspend fun writeSessionIfPermitted(session: MeditationSession): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (session.durationSeconds < 30) return false
        return runCatching { writeSessionsApi26(listOf(session)) > 0 }.getOrDefault(false)
    }

    suspend fun syncSessionsIfPermitted(sessions: List<MeditationSession>): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return 0
        val valid = sessions.filter { it.durationSeconds >= 30 }
        if (valid.isEmpty()) return 0
        return runCatching { writeSessionsApi26(valid) }.getOrDefault(0)
    }

    suspend fun deleteSessionIfPermitted(session: MeditationSession): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching { deleteSessionApi26(session) }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun deleteSessionApi26(session: MeditationSession): Boolean {
        val status = getStatusApi26()
        if (!status.canWrite) return false
        val client = HealthConnectClient.getOrCreate(context)
        client.deleteRecords(
            recordType = MindfulnessSessionRecord::class,
            recordIdsList = emptyList(),
            clientRecordIdsList = listOf(clientRecordIdFor(session)),
        )
        return true
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun writeSessionsApi26(sessions: List<MeditationSession>): Int {
        val status = getStatusApi26()
        if (!status.canWrite) return 0
        val client = HealthConnectClient.getOrCreate(context)
        val zone = ZoneId.systemDefault()
        val records = sessions.mapNotNull { session ->
            val start = Instant.ofEpochMilli(session.startTimestamp)
            val end = Instant.ofEpochMilli(
                session.startTimestamp + session.durationSeconds.coerceAtLeast(1) * 1000L
            )
            if (!end.isAfter(start)) return@mapNotNull null
            val recordedOffset = session.utcOffsetMinutes
                ?.takeIf { it in (-18 * 60)..(18 * 60) }
                ?.let { ZoneOffset.ofTotalSeconds(it * 60) }
            val startOffset = recordedOffset ?: zone.rules.getOffset(start)
            val endOffset = recordedOffset ?: zone.rules.getOffset(end)
            val tags = PracticeTags.decode(session.tags)
            val sessionType = resolveMindfulnessType(tags)
            val combinedNotes = buildString {
                if (tags.isNotEmpty()) append(tags.joinToString(" · "))
                if (session.notes.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(session.notes.trim())
                }
            }.ifBlank { null }

            MindfulnessSessionRecord(
                startTime = start,
                startZoneOffset = startOffset,
                endTime = end,
                endZoneOffset = endOffset,
                mindfulnessSessionType = sessionType,
                title = session.presetName.ifBlank { "Meditation" },
                notes = combinedNotes,
                metadata = Metadata.activelyRecorded(
                    clientRecordId = clientRecordIdFor(session),
                    clientRecordVersion = System.currentTimeMillis().coerceAtLeast(1L),
                    device = Device(type = Device.TYPE_PHONE),
                ),
            )
        }
        if (records.isEmpty()) return 0
        var syncedCount = 0
        for (batch in records.chunked(INSERT_BATCH_SIZE)) {
            client.insertRecords(batch)
            syncedCount += batch.size
        }
        return syncedCount
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun resolveMindfulnessType(tags: List<String>): Int {
        val lower = tags.map { it.lowercase() }
        return when {
            lower.any { it.contains("walk") } ->
                MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_MOVEMENT
            lower.any { it.contains("breath") } ->
                MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_BREATHING
            else ->
                MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_MEDITATION
        }
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
        private const val INSERT_BATCH_SIZE = 100

        fun clientRecordIdFor(session: MeditationSession): String =
            "stillness_${session.startTimestamp}"
    }
}
