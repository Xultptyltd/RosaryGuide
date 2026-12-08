package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType

/**
 * iOS `GuideTextButton`: underlined body text in ink (`textPrimary`), left-aligned.
 * Used for "Back to today" and "View prayer history".
 */
@Composable
fun GuideTextButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accessibilityLabel: String = title,
) {
    val palette = LocalThemePalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = accessibilityLabel },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = title,
            style = RosaryType.bodyPray.copy(textDecoration = TextDecoration.Underline),
            color = palette.ink,
            modifier = Modifier.padding(vertical = 10.dp),
        )
    }
}
