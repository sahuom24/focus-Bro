package dev.breakmode.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private data class DayOption(
    val dayOfWeek: Int,
    val shortLabel: String,
    val fullName: String,
)

private val DayOptions = listOf(
    DayOption(Calendar.SUNDAY, "S", "Sunday"),
    DayOption(Calendar.MONDAY, "M", "Monday"),
    DayOption(Calendar.TUESDAY, "T", "Tuesday"),
    DayOption(Calendar.WEDNESDAY, "W", "Wednesday"),
    DayOption(Calendar.THURSDAY, "T", "Thursday"),
    DayOption(Calendar.FRIDAY, "F", "Friday"),
    DayOption(Calendar.SATURDAY, "S", "Saturday"),
)

/**
 * Clean 7-day pill selector with day initials displayed directly inside each toggle button.
 */
@Composable
fun DayOfWeekSelector(
    selectedDays: Set<Int>,
    onToggleDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val activeTextColor = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayOptions.forEach { day ->
            val isSelected = day.dayOfWeek in selectedDays
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) activeColor else inactiveColor)
                    .semantics { contentDescription = day.fullName }
                    .toggleable(
                        value = isSelected,
                        role = Role.Checkbox,
                        onValueChange = { onToggleDay(day.dayOfWeek) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = day.shortLabel,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) activeTextColor else labelColor,
                )
            }
        }
    }
}
