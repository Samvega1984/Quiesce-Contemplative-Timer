package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.stats.StreakCalculator

/**
 * Shared preset daily practice goal options in seconds (0 = Any logged session).
 */
val DAILY_GOAL_PRESET_SECONDS: List<Int> = listOf(
    0,
    60,
    5 * 60,
    10 * 60,
    15 * 60,
    20 * 60,
    30 * 60,
    45 * 60,
    60 * 60,
)

/**
 * Parses and validates user-entered custom minutes and seconds into a total daily goal in seconds.
 * Returns null if the entry is invalid, zero, or exceeds 180 minutes (10,800 seconds).
 */
internal fun parseCustomDailyGoalSeconds(minutesText: String, secondsText: String): Int? {
    val cleanMin = minutesText.trim()
    val cleanSec = secondsText.trim()
    if (cleanMin.isEmpty() && cleanSec.isEmpty()) return null
    val mins = if (cleanMin.isEmpty()) 0 else cleanMin.toIntOrNull() ?: return null
    val secs = if (cleanSec.isEmpty()) 0 else cleanSec.toIntOrNull() ?: return null
    if (mins < 0 || secs < 0 || secs > 59 || mins > 180) return null
    val total = mins * 60 + secs
    return total.takeIf { it in 1..(180 * 60) }
}

/**
 * Minimalist dialog allowing users to enter any custom daily practice goal (1 second to 180 minutes).
 */
@Composable
fun CustomDailyGoalDialog(
    initialSeconds: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val seedSec = if (initialSeconds in 1..(180 * 60)) initialSeconds else 15 * 60
    var minutesInput by remember(initialSeconds) {
        mutableStateOf((seedSec / 60).toString())
    }
    var secondsInput by remember(initialSeconds) {
        val rem = seedSec % 60
        mutableStateOf(if (rem > 0) rem.toString() else "")
    }

    val parsedTotalSec = remember(minutesInput, secondsInput) {
        parseCustomDailyGoalSeconds(minutesInput, secondsInput)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text(
                text = "Custom Daily Goal",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Set any daily target between 1 second and 180 minutes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = minutesInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            minutesInput = digits
                        },
                        label = { Text("Minutes") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_daily_goal_minutes_input"),
                    )
                    OutlinedTextField(
                        value = secondsInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            secondsInput = digits
                        },
                        label = { Text("Seconds") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_daily_goal_seconds_input"),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (parsedTotalSec != null) {
                        "Goal: ${StreakCalculator.formatGoalReadable(parsedTotalSec)} per day"
                    } else {
                        "Enter a valid time (seconds 0–59, total up to 180 minutes)."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (parsedTotalSec != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedTotalSec?.let(onConfirm) },
                enabled = parsedTotalSec != null,
                modifier = Modifier.testTag("confirm_custom_daily_goal_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_custom_daily_goal_button"),
            ) {
                Text("Cancel")
            }
        },
    )
}
