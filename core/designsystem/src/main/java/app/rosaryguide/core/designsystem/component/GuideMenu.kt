package app.rosaryguide.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosaryType

/**
 * Pop-up menu styled like the iOS `Menu`/`Picker(.menu)` (iOS 1b97d1c translation picker):
 * a 245 pt wide rounded panel (#F9F9F9 light, #111111 dark) with a soft shadow, body-size
 * rows that wrap, and a checkmark column in front of the selected row.
 */
@Composable
fun GuideDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalThemePalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.width(GuideMenuWidth),
        offset = offset,
        shape = RoundedCornerShape(22.dp),
        containerColor = if (palette.isDark) Color(0xFF111111) else Color(0xFFF9F9F9),
        tonalElevation = 0.dp,
        shadowElevation = 16.dp,
        // iOS dark menus carry a faint light rim.
        border = if (palette.isDark) BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)) else null,
    ) {
        Spacer(Modifier.height(4.dp))
        content()
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * One menu row. [selected] null leaves no checkmark column; true/false reserves it, as
 * iOS does for a picker menu (the tick sits 20 pt in, the title 40 pt in).
 */
@Composable
fun GuideMenuItem(
    text: String,
    onClick: () -> Unit,
    selected: Boolean? = null,
    /** iOS destructive menu role: red label. */
    destructive: Boolean = false,
) {
    val palette = LocalThemePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (selected != null) this.selected = selected }
            .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected != null) {
            Box(Modifier.width(20.dp), contentAlignment = Alignment.CenterStart) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Text(text = text, style = RosaryType.body, color = if (destructive) Color(0xFFFF3B30) else palette.ink)
    }
}

private val GuideMenuWidth = 245.dp
