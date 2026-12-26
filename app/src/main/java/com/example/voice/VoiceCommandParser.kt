package com.example.voice

import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import com.example.data.local.MeditationPreset

/**
 * Destination routes reachable by voice assistants (e.g., "Open practice history in Quiesce").
 */
enum class VoiceDestination {
    TIMER,
    HISTORY,
    SETTINGS,
    RETREAT,
    QUOTES,
    GROUNDING,
}

/**
 * Structured voice / shortcut command parsed from Android App Actions (`shortcuts.xml`),
 * dynamic shortcuts, or `quiesce://` deep links.
 */
sealed class VoiceCommand {
    data class StartSession(
        val presetId: Long? = null,
        val presetQuery: String? = null,
        val durationSec: Int? = null,
        val openSession: Boolean = false,
    ) : VoiceCommand()

    data object PauseSession : VoiceCommand()

    data object ResumeSession : VoiceCommand()

    /**
     * Stops an active meditation session.
     *
     * Defaults to [logElapsed] = `true` (Finish & Log with ending bell if >= 30s elapsed),
     * switching to `false` (Discard quietly) only when the spoken command explicitly asks
     * to discard or not log the session.
     */
    data class StopSession(val logElapsed: Boolean = true) : VoiceCommand()

    data class OpenScreen(val destination: VoiceDestination) : VoiceCommand()
}

/**
 * Pure, offline parser for voice assistant intents, ISO-8601 / spoken durations,
 * profile-name matching, and stop-vs-discard intent detection.
 *
 * Deliberately ignores generic clock/kitchen timer intents (`AlarmClock.ACTION_SET_TIMER`)
 * so voice assistants never confuse Quiesce with a general cooking timer.
 */
object VoiceCommandParser {

    const val SCHEME = "quiesce"
    const val HOST_START = "start"
    const val HOST_PAUSE = "pause"
    const val HOST_RESUME = "resume"
    const val HOST_STOP = "stop"
    const val HOST_DISCARD = "discard"
    const val HOST_OPEN = "open"

    const val EXTRA_EXERCISE = "exercise"
    const val EXTRA_DURATION = "duration"
    const val EXTRA_FEATURE = "feature"
    const val EXTRA_PRESET_ID = "preset_id"
    const val EXTRA_PRESET_NAME = "preset_name"
    const val EXTRA_OPEN_SESSION = "open_session"
    const val EXTRA_DISCARD = "discard"

    private const val MIN_DURATION_SEC = 60
    private const val MAX_DURATION_SEC = 180 * 60

    private val ISO_DURATION_REGEX = Regex(
        pattern = """^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SPOKEN_HOURS_MINUTES_REGEX = Regex(
        pattern = """(\d+)\s*(?:hours?|hrs?|h)\s*(?:and\s*)?(\d+)\s*(?:minutes?|mins?|m)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SPOKEN_HOURS_REGEX = Regex(
        pattern = """(\d+(?:\.\d+)?)\s*(?:hours?|hrs?|hr|h)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SPOKEN_MINUTES_REGEX = Regex(
        pattern = """(\d+)\s*(?:minutes?|mins?|min|m)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SPOKEN_SECONDS_REGEX = Regex(
        pattern = """(\d+)\s*(?:seconds?|secs?|sec|s)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val GENERIC_EXERCISE_TOKENS = setOf(
        "start", "begin", "launch", "open", "my", "a", "an", "the", "for", "with", "in", "on", "using",
        "quiesce", "meditation", "meditate", "mindfulness", "mindful", "session", "sit", "sitting",
        "practice", "timer", "breathing", "breath", "stillness", "contemplation", "contemplative",
        "quiet", "calm", "yoga", "zen", "relaxation", "minute", "minutes", "min", "mins", "hour",
        "hours", "hr", "hrs", "second", "seconds", "sec", "secs", "half", "quarter", "and",
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
        "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty", "sixty", "seventy",
        "eighty", "ninety", "hundred",
    )

    private val ONES_WORDS = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18,
        "nineteen" to 19,
    )

    private val TENS_WORDS = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
    )

    fun parseIntent(intent: Intent?): VoiceCommand? {
        if (intent == null) return null
        val action = intent.action
        // Never intercept generic system alarm/kitchen timers.
        if (action == AlarmClock.ACTION_SET_TIMER ||
            action == AlarmClock.ACTION_DISMISS_TIMER ||
            action == AlarmClock.ACTION_SHOW_TIMERS
        ) {
            return null
        }

        val data = intent.data
        val isQuiesceUri = data != null && data.scheme.equals(SCHEME, ignoreCase = true)
        if (!isQuiesceUri &&
            !intent.hasExtra(EXTRA_EXERCISE) &&
            !intent.hasExtra("exercise.name") &&
            !intent.hasExtra(EXTRA_DURATION) &&
            !intent.hasExtra("exercise.duration") &&
            !intent.hasExtra(EXTRA_FEATURE) &&
            !intent.hasExtra(EXTRA_PRESET_ID) &&
            !intent.hasExtra(EXTRA_PRESET_NAME) &&
            !intent.hasExtra(EXTRA_OPEN_SESSION) &&
            !intent.hasExtra(EXTRA_DISCARD)
        ) {
            return null
        }

        val host = data?.host?.lowercase()
        val exerciseExtra = firstNonBlank(
            data?.getQueryParameter("exercise"),
            intent.getStringExtra(EXTRA_EXERCISE),
            intent.getStringExtra("exercise.name"),
            data?.getQueryParameter("preset"),
            intent.getStringExtra(EXTRA_PRESET_NAME),
        )
        val durationExtra = firstNonBlank(
            data?.getQueryParameter("duration"),
            intent.getStringExtra(EXTRA_DURATION),
            intent.getStringExtra("exercise.duration"),
        )
        val featureExtra = firstNonBlank(
            data?.getQueryParameter("feature"),
            intent.getStringExtra(EXTRA_FEATURE),
        )
        val presetIdExtra = data?.getQueryParameter("presetId")?.toLongOrNull()
            ?: intent.getLongExtra(EXTRA_PRESET_ID, -1L).takeIf { it > 0L }
        val openFlag = data?.getQueryParameter("open")?.equals("true", ignoreCase = true) == true ||
            intent.getBooleanExtra(EXTRA_OPEN_SESSION, false)
        val discardFlag = data?.getQueryParameter("discard")?.equals("true", ignoreCase = true) == true ||
            data?.getQueryParameter("log")?.equals("false", ignoreCase = true) == true ||
            intent.getBooleanExtra(EXTRA_DISCARD, false)

        return parseComponents(
            host = host,
            exerciseText = exerciseExtra,
            durationText = durationExtra,
            featureText = featureExtra,
            presetId = presetIdExtra,
            openFlag = openFlag,
            discardFlag = discardFlag,
        )
    }

    internal fun parseComponents(
        host: String?,
        exerciseText: String? = null,
        durationText: String? = null,
        featureText: String? = null,
        presetId: Long? = null,
        openFlag: Boolean = false,
        discardFlag: Boolean = false,
    ): VoiceCommand? {
        return when (host) {
            HOST_PAUSE -> VoiceCommand.PauseSession
            HOST_RESUME -> VoiceCommand.ResumeSession
            HOST_DISCARD -> VoiceCommand.StopSession(logElapsed = false)
            HOST_STOP -> {
                val discard = discardFlag || shouldDiscardFromText(exerciseText)
                VoiceCommand.StopSession(logElapsed = !discard)
            }
            HOST_OPEN -> {
                val destination = parseDestination(featureText ?: exerciseText)
                VoiceCommand.OpenScreen(destination)
            }
            HOST_START -> buildStartCommand(
                presetId = presetId,
                exerciseText = exerciseText,
                durationText = durationText,
                openFlag = openFlag,
            )
            else -> {
                when {
                    discardFlag -> VoiceCommand.StopSession(logElapsed = false)
                    featureText != null -> VoiceCommand.OpenScreen(parseDestination(featureText))
                    presetId != null || exerciseText != null || durationText != null || openFlag -> {
                        buildStartCommand(
                            presetId = presetId,
                            exerciseText = exerciseText,
                            durationText = durationText,
                            openFlag = openFlag,
                        )
                    }
                    else -> null
                }
            }
        }
    }

    private fun buildStartCommand(
        presetId: Long?,
        exerciseText: String?,
        durationText: String?,
        openFlag: Boolean,
    ): VoiceCommand.StartSession {
        val wantsOpen = openFlag || isOpenSessionPhrase(exerciseText)
        val parsedDuration = if (wantsOpen) {
            0
        } else {
            parseDurationSeconds(durationText) ?: parseDurationSeconds(exerciseText)
        }
        return VoiceCommand.StartSession(
            presetId = presetId,
            presetQuery = exerciseText?.trim()?.takeIf { it.isNotEmpty() },
            durationSec = parsedDuration,
            openSession = wantsOpen,
        )
    }

    /**
     * Parses ISO-8601 durations (e.g. `PT20M`, `PT1H15M`, `PT90S`) as well as spoken
     * duration strings (e.g. `"20 minutes"`, `"1 hour 30 minutes"`, `"half an hour"`, `"15m"`).
     *
     * Returns seconds clamped to Quiesce's supported `[60, 10800]` range, or `null` if no
     * duration was specified.
     */
    fun parseDurationSeconds(raw: String?): Int? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        // 1. ISO-8601 duration (standard format emitted by Google Assistant / Gemini BIIs)
        ISO_DURATION_REGEX.matchEntire(text)?.let { match ->
            val days = match.groupValues[1].toIntOrNull() ?: 0
            val hours = match.groupValues[2].toIntOrNull() ?: 0
            val minutes = match.groupValues[3].toIntOrNull() ?: 0
            val seconds = match.groupValues[4].toIntOrNull() ?: 0
            val total = days * 86_400 + hours * 3_600 + minutes * 60 + seconds
            if (total > 0) return total.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        }

        // 2. Plain numeric minutes (e.g. "20")
        text.toIntOrNull()?.let { plainMinutes ->
            if (plainMinutes > 0) {
                return (plainMinutes * 60).coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
            }
        }

        val lower = text.lowercase()

        // 3. Natural spoken idioms (checked before number-word normalization)
        if (lower.contains("an hour and a half") ||
            lower.contains("one hour and a half") ||
            lower.contains("1 hour and a half") ||
            lower.contains("one and a half hour") ||
            lower.contains("1 and a half hour")
        ) {
            return 90 * 60
        }
        if (lower.contains("two and a half hour") ||
            lower.contains("2 and a half hour") ||
            lower.contains("two hours and a half") ||
            lower.contains("2 hours and a half")
        ) {
            return 150 * 60
        }
        if (lower.contains("half hour") || lower.contains("half an hour")) {
            return 30 * 60
        }
        if (lower.contains("quarter hour") || lower.contains("quarter of an hour")) {
            return 15 * 60
        }

        val normalized = normalizeSpokenNumbers(lower)

        if (lower.contains("an hour") || lower.contains("one hour")) {
            val extraMins = SPOKEN_MINUTES_REGEX.find(normalized)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            return (3_600 + extraMins * 60).coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        }

        // 4. Combined "X hours Y minutes"
        SPOKEN_HOURS_MINUTES_REGEX.find(normalized)?.let { match ->
            val hours = match.groupValues[1].toIntOrNull() ?: 0
            val minutes = match.groupValues[2].toIntOrNull() ?: 0
            val total = hours * 3_600 + minutes * 60
            if (total > 0) return total.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        }

        // 5. Hours only (supports "1.5 hours")
        SPOKEN_HOURS_REGEX.find(normalized)?.let { match ->
            val hours = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val total = (hours * 3_600.0).toInt()
            if (total > 0) return total.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        }

        // 6. Minutes only (e.g., "20 minute meditation", "fifteen mins", "twenty-five minutes")
        SPOKEN_MINUTES_REGEX.find(normalized)?.let { match ->
            val minutes = match.groupValues[1].toIntOrNull() ?: 0
            if (minutes > 0) return (minutes * 60).coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        }

        // 7. Seconds only (clamped to minimum 1 minute session)
        SPOKEN_SECONDS_REGEX.find(normalized)?.let { match ->
            val seconds = match.groupValues[1].toIntOrNull() ?: 0
            if (seconds > 0) return seconds.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        }

        return null
    }

    /**
     * Converts common English spoken number words (e.g. `"fifteen"`, `"twenty-five"`,
     * `"forty five"`, `"one hundred twenty"`) into numeric digits completely offline so
     * on-device speech recognition outputs parse identically to numeric strings.
     */
    internal fun normalizeSpokenNumbers(lower: String): String {
        val rawTokens = lower.replace('-', ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (rawTokens.isEmpty()) return lower
        val out = ArrayList<String>(rawTokens.size)
        var i = 0
        while (i < rawTokens.size) {
            val word = rawTokens[i]
            val ones = ONES_WORDS[word]
            val tens = TENS_WORDS[word]
            when {
                // "one hundred [and] [twenty] [five]"
                ones != null && ones in 1..9 && i + 1 < rawTokens.size && rawTokens[i + 1] == "hundred" -> {
                    var value = ones * 100
                    var next = i + 2
                    if (next < rawTokens.size && rawTokens[next] == "and") next++
                    val remTens = if (next < rawTokens.size) TENS_WORDS[rawTokens[next]] else null
                    val remOnes = if (next < rawTokens.size) ONES_WORDS[rawTokens[next]] else null
                    if (remTens != null) {
                        value += remTens
                        next++
                        val tailOnes = if (next < rawTokens.size) ONES_WORDS[rawTokens[next]] else null
                        if (tailOnes != null && tailOnes in 1..9) {
                            value += tailOnes
                            next++
                        }
                    } else if (remOnes != null) {
                        value += remOnes
                        next++
                    }
                    out.add(value.toString())
                    i = next
                }
                // "twenty five", "forty five"
                tens != null -> {
                    var value = tens
                    var next = i + 1
                    val tailOnes = if (next < rawTokens.size) ONES_WORDS[rawTokens[next]] else null
                    if (tailOnes != null && tailOnes in 1..9) {
                        value += tailOnes
                        next++
                    }
                    out.add(value.toString())
                    i = next
                }
                ones != null -> {
                    out.add(ones.toString())
                    i++
                }
                else -> {
                    out.add(word)
                    i++
                }
            }
        }
        return out.joinToString(" ")
    }

    /**
     * Returns `true` when spoken text explicitly asks to discard / cancel without logging
     * (e.g., "stop and discard session", "stop and do not log session", "don't log").
     */
    fun shouldDiscardFromText(raw: String?): Boolean {
        val text = raw?.lowercase()?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val normalized = text.replace("’", "'")
        return normalized.contains("discard") ||
            normalized.contains("do not log") ||
            normalized.contains("don't log") ||
            normalized.contains("dont log") ||
            normalized.contains("without logging") ||
            normalized.contains("not log") ||
            normalized.contains("no log") ||
            normalized.contains("don't save") ||
            normalized.contains("dont save") ||
            normalized.contains("do not save") ||
            normalized.contains("without saving") ||
            normalized.contains("cancel") ||
            normalized.contains("abort")
    }

    /**
     * Returns `true` when spoken text asks for an untimed Open Session.
     */
    fun isOpenSessionPhrase(raw: String?): Boolean {
        val text = raw?.lowercase()?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        return text.contains("open session") ||
            text.contains("open sit") ||
            text.contains("open meditation") ||
            text.contains("free sit") ||
            text.contains("untimed") ||
            text.contains("no timer") ||
            text.contains("indefinite")
    }

    /**
     * Returns `true` when spoken text is a generic request to open Retreat Mode / Retreat Planner
     * rather than a custom saved meditation profile name.
     */
    fun isRetreatNavigationQuery(raw: String?): Boolean {
        val text = raw?.lowercase()?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val tokens = tokenizeAll(text)
        if ("retreat" !in tokens && "retreats" !in tokens) return false
        val allowed = setOf(
            "retreat", "retreats", "my", "a", "the", "open", "start", "begin", "launch",
            "plan", "planner", "schedule", "day", "mode", "quiesce", "session", "meditation",
        )
        return tokens.all { it in allowed }
    }

    /**
     * Maps spoken `OPEN_APP_FEATURE` text to a Quiesce screen.
     */
    fun parseDestination(raw: String?): VoiceDestination {
        val text = raw?.lowercase()?.trim().orEmpty()
        return when {
            text.contains("ground") ||
                text.contains("calm down") ||
                text.contains("overwhelm") ||
                text.contains("anxious") ||
                text.contains("anxiety") -> VoiceDestination.GROUNDING

            text.contains("retreat") -> VoiceDestination.RETREAT

            text.contains("quote") ||
                text.contains("sanctuary") ||
                text.contains("wisdom") ||
                text.contains("reading") ||
                text.contains("reflection") ||
                text.contains("passage") -> VoiceDestination.QUOTES

            text.contains("history") ||
                text.contains("log") ||
                text.contains("stat") ||
                text.contains("streak") ||
                text.contains("calendar") ||
                text.contains("journal") ||
                text.contains("progress") -> VoiceDestination.HISTORY

            text.contains("setting") ||
                text.contains("sound") ||
                text.contains("bell") ||
                text.contains("ambient") ||
                text.contains("noise") ||
                text.contains("pref") ||
                text.contains("profile") ||
                text.contains("preset") ||
                text.contains("reminder") -> VoiceDestination.SETTINGS

            else -> VoiceDestination.TIMER
        }
    }

    /**
     * Matches a spoken exercise/profile query (e.g., `"Morning Practice"`, `"evening sit"`,
     * `"quick sit for 10 minutes"`) against the user's saved [presets].
     *
     * Returns `null` for generic meditation queries (`"meditation"`, `"mindfulness"`, `"yoga"`)
     * so Quiesce starts using the currently active profile.
     */
    fun matchPreset(query: String?, presets: List<MeditationPreset>): MeditationPreset? {
        val raw = query?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (presets.isEmpty()) return null

        val lowerRaw = raw.lowercase()
        // 1. Exact case-insensitive name match
        presets.firstOrNull { it.name.trim().equals(lowerRaw, ignoreCase = true) }?.let { return it }

        // 1b. Whole-word phrase containment for multi-word saved profiles (e.g., "Zen Sit",
        // "Breath Focus", "Quiet Stillness") whose individual words overlap generic meditation terms.
        // Longest matching profile phrase wins; generic single-word commands ("meditation", "yoga")
        // still fall through to preserve the user's active profile.
        val allQueryTokens = tokenizeAll(lowerRaw)
        if (allQueryTokens.size >= 2) {
            var longestPhraseMatch: MeditationPreset? = null
            var longestPhraseLen = 0
            for (preset in presets) {
                val presetAllTokens = tokenizeAll(preset.name.lowercase())
                if (presetAllTokens.size >= 2 &&
                    presetAllTokens.size > longestPhraseLen &&
                    containsContiguousSubsequence(allQueryTokens, presetAllTokens)
                ) {
                    longestPhraseMatch = preset
                    longestPhraseLen = presetAllTokens.size
                }
            }
            if (longestPhraseMatch != null) return longestPhraseMatch
        }

        // 2. Strip numbers and generic meditation filler words to isolate distinctive profile words
        val queryTokens = tokenizeMeaningful(lowerRaw)
        if (queryTokens.isEmpty()) return null

        // 3. Direct substring containment on cleaned query vs preset name
        val cleanedQuery = queryTokens.joinToString(" ")
        presets.firstOrNull { preset ->
            val presetLower = preset.name.trim().lowercase()
            presetLower == cleanedQuery ||
                presetLower.contains(cleanedQuery) ||
                cleanedQuery.contains(presetLower)
        }?.let { return it }

        // 4. Highest token-overlap score against meaningful preset tokens
        var bestPreset: MeditationPreset? = null
        var bestScore = 0.0
        for (preset in presets) {
            val presetTokens = tokenizeMeaningful(preset.name.lowercase())
                .ifEmpty { tokenizeAll(preset.name.lowercase()) }
            if (presetTokens.isEmpty()) continue
            val overlap = queryTokens.count { q ->
                presetTokens.any { p -> p == q || p.startsWith(q) || q.startsWith(p) }
            }
            if (overlap > 0) {
                val score = overlap.toDouble() / maxOf(queryTokens.size, presetTokens.size).toDouble()
                if (score > bestScore) {
                    bestScore = score
                    bestPreset = preset
                }
            }
        }
        return if (bestScore >= 0.5) bestPreset else null
    }

    private fun containsContiguousSubsequence(haystack: List<String>, needle: List<String>): Boolean {
        if (needle.isEmpty() || needle.size > haystack.size) return false
        outer@ for (start in 0..(haystack.size - needle.size)) {
            for (offset in needle.indices) {
                if (haystack[start + offset] != needle[offset]) continue@outer
            }
            return true
        }
        return false
    }

    private fun tokenizeAll(text: String): List<String> =
        text.split(Regex("[^a-z0-9]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.all(Char::isDigit) }

    private fun tokenizeMeaningful(text: String): List<String> =
        tokenizeAll(text).filterNot { it in GENERIC_EXERCISE_TOKENS }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    fun buildStartUri(
        presetId: Long? = null,
        durationSec: Int? = null,
        openSession: Boolean = false,
    ): Uri {
        val builder = Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST_START)
        if (presetId != null) builder.appendQueryParameter("presetId", presetId.toString())
        if (durationSec != null && durationSec > 0) {
            builder.appendQueryParameter("duration", "PT${durationSec}S")
        }
        if (openSession) builder.appendQueryParameter("open", "true")
        return builder.build()
    }
}
