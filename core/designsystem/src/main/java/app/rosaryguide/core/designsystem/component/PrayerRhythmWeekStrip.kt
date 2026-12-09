package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import app.rosaryguide.core.designsystem.theme.isAccessibilitySize
import app.rosaryguide.core.designsystem.theme.symbolScale

/**
 * One day in the shared Profile "Your prayer" week row (iOS `PrayerRhythm.Day`).
 */
data class WeekStripDay(
    val label: String,
    val prayed: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean,
)

/**
 * The current week's row from the Profile "Your prayer" card: weekday labels above
 * each day's marker (prayed tick, today ring, or dot). Shared with the streaks sheet.
 * Port of iOS `PrayerRhythmWeekStrip`.
 */
@Composable
fun PrayerRhythmWeekStrip(
    days: List<WeekStripDay>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val accessibility = isAccessibilitySize()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        days.forEach { day ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(RosarySpace.sm),
            ) {
                val label = if (accessibility) day.label.take(1) else day.label
                Text(
                    text = label,
                    // iOS `TypeRole.calendarCaption`.
                    style = RosaryType.calendarCaption,
                    color = palette.textSecondary,
                    maxLines = 1,
                )
                WeekStripDayMarker(day)
            }
        }
    }
}

@Composable
private fun WeekStripDayMarker(day: WeekStripDay) {
    val palette = LocalThemePalette.current
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            // iOS `PrayedTick(size: tickSize 21, color: accent)`: a filled disc with the tick cut out.
            // It grows with Dynamic Type on iOS and overflows the 24 pt marker frame at AX sizes.
            day.prayed -> Box(Modifier.requiredSize(PrayedTickSize * symbolScale()), contentAlignment = Alignment.Center) {
                PrayedTick(size = PrayedTickSize * symbolScale(), color = palette.accent)
            }
            day.isToday -> Box(
                modifier = Modifier
                    .padding(1.dp)
                    .size(22.dp)
                    .border(2.dp, palette.strokeSelected, CircleShape),
            )
            else -> Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (day.isFuture) palette.strokeRegular else palette.strokeStrong),
            )
        }
    }
}
