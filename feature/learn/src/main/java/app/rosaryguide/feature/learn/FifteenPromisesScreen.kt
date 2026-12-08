package app.rosaryguide.feature.learn

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.rosaryguide.core.data.catalog.RosaryPromises
import app.rosaryguide.core.designsystem.component.GuideSectionLabel
import app.rosaryguide.core.designsystem.theme.Hairline
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.PageStyle
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType

/**
 * iOS `FifteenPromisesView`. Pushed from Learn under the prayer tiles.
 */
@Composable
fun FifteenPromisesScreen(modifier: Modifier = Modifier) {
    val palette = LocalThemePalette.current
    val shape = RoundedCornerShape(RosarySpace.containerRadius)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .guideScreenMargins()
            .padding(top = RosarySpace.xxl, bottom = RosarySpace.section)
            .padding(bottom = RosarySpace.tabBarContentClearance),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 576.dp)
                .fillMaxWidth(),
        ) {
            GuideSectionLabel(text = "The Rosary", strong = true)
            Spacer(Modifier.height(RosarySpace.sectionTitleGap - 4.dp))
            Text(
                text = RosaryPromises.heading,
                style = RosaryType.headingPrimaryPray,
                color = palette.ink,
            )
            Spacer(Modifier.height(RosarySpace.xl))
            Text(
                text = RosaryPromises.provenance,
                style = RosaryType.bodyReading,
                color = palette.dim,
            )
            Spacer(Modifier.height(RosarySpace.xl))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.cardSurface(PageStyle.Grouped))
                    .border(1.dp, palette.cardSurfaceStroke, shape)
                    .padding(horizontal = RosarySpace.lg),
            ) {
                RosaryPromises.items.forEachIndexed { index, text ->
                    val label = "${index + 1}. $text"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = RosarySpace.lg)
                            .semantics(mergeDescendants = true) {
                                contentDescription = label
                            },
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = RosaryType.captionPray,
                            color = palette.dim,
                            modifier = Modifier.width(28.dp).alignByBaseline(),
                        )
                        Text(
                            text = text,
                            style = RosaryType.calloutPromises,
                            color = palette.ink,
                            modifier = Modifier.weight(1f).alignByBaseline(),
                        )
                    }
                    if (index < RosaryPromises.items.lastIndex) {
                        HorizontalDivider(thickness = Hairline.thickness, color = palette.hair)
                    }
                }
            }
        }
    }
}
