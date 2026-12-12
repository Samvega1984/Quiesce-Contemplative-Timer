package com.example.data.model

/**
 * Controls how Quiesce bridges active meditation sessions and gentle haptic cues
 * to paired smartwatches (Wear OS, Galaxy Watch, Garmin, Fitbit, etc.).
 */
enum class WatchBridgeMode(
    val id: String,
    val label: String,
    val description: String,
) {
    STANDARD(
        id = "standard",
        label = "Watch Controls",
        description = "Bridges a quiet session card with live timer and Pause/Stop controls to your watch without wrist vibrations.",
    ),
    WRIST_CUES(
        id = "wrist_cues",
        label = "Wrist Cues",
        description = "Bridges active Pause/Stop controls plus gentle wrist vibrations at chosen session milestones across Pixel Watch, Wear OS, Galaxy Watch, Garmin, and Fitbit.",
    ),
    QUIET_WATCH(
        id = "quiet_watch",
        label = "Quiet Watch",
        description = "Keeps active meditation sessions strictly on your phone so your wrist stays completely undisturbed.",
    );

    companion object {
        fun fromId(id: String?): WatchBridgeMode =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}
