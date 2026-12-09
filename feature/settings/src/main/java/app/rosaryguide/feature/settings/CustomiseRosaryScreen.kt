package app.rosaryguide.feature.settings

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import app.rosaryguide.core.designsystem.component.guideFooterBackdrop
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.rosaryguide.core.designsystem.component.GuideDetailTopBar
import app.rosaryguide.core.designsystem.component.GuideDialogButton
import app.rosaryguide.core.designsystem.component.GuideTertiaryButton
import app.rosaryguide.core.designsystem.component.SectionBand
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.model.BibleTranslation
import app.rosaryguide.core.model.RosaryConfig

@Composable
fun CustomiseRosaryScreen(
    config: RosaryConfig,
    onConfigChange: (RosaryConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Customise rosary",
    showChrome: Boolean = true,
    initialConfirmReset: Boolean = false,
    /** Screenshot hook: open the Bible translation menu. */
    initialTranslationMenu: Boolean = false,
) {
    val palette = LocalThemePalette.current
    var confirmReset by remember { mutableStateOf(initialConfirmReset) }
    Column(
        modifier = modifier
            .fillMaxSize()
            // iOS SettingsDetailScaffold: plain page background, rows not carded.
            .background(palette.bg),
    ) {
        if (showChrome) {
            GuideDetailTopBar(title = title, onBack = onBack, milkyOnPlain = true, chevronBack = true)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .guideScreenMargins()
                .padding(top = RosarySpace.lg),
        ) {
            RosarySettingsRows(config = config, onConfigChange = onConfigChange, initialTranslationMenu = initialTranslationMenu)
        }
        // iOS pins Reset below the rows with Space.md; the leftover in this
        // column is the large (~6% of frame) gap above the pill.
        GuideTertiaryButton(
            title = "Reset to default",
            onClick = { confirmReset = true },
            modifier = Modifier
                .guideFooterBackdrop(palette.bg, palette.isDark)
                .guideScreenMargins()
                .padding(top = RosarySpace.md, bottom = RosarySpace.md),
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset to default?") },
            confirmButton = {
                GuideDialogButton(
                    text = "Reset",
                    onClick = {
                        onConfigChange(RosaryConfig.default)
                        confirmReset = false
                    },
                    destructive = true,
                )
            },
            dismissButton = {
                GuideDialogButton(text = "Cancel", onClick = { confirmReset = false })
            },
        )
    }
}

@Composable
fun RosarySettingsRows(
    config: RosaryConfig,
    onConfigChange: (RosaryConfig) -> Unit,
    modifier: Modifier = Modifier,
    initialTranslationMenu: Boolean = false,
) {
    var translationMenu by remember { mutableStateOf(initialTranslationMenu) }
    Column(modifier = modifier.fillMaxWidth()) {
        // iOS DividedRows on the page, GuideSectionBoundary bands between groups.
        Column(Modifier.fillMaxWidth()) {
            SettingsToggleRow("Choose intentions", config.intentionsStep) {
                onConfigChange(config.copy(intentionsStep = it))
            }
            SettingsDivider()
            SettingsToggleRow("Show rosary beads", config.showBeads, modifier = Modifier.settingsLastRowTrim()) {
                onConfigChange(config.copy(showBeads = it))
            }
        }

        SectionBand()
        SettingsSection(
            title = "Each decade",
            icon = SettingsRepeatIcon,
        ) {
            Box {
                SettingsNavigationRow(
                    title = "Bible translation",
                    // A leftover `.webCatholic` value still decodes, but the picker offers
                    // only Douay-Rheims and the Vulgate. Show it as Douay-Rheims without
                    // rewriting storage until the user picks a translation.
                    value = config.translation.resolved.title,
                    onClick = { translationMenu = true },
                    showChevron = false,
                )
                // iOS Picker(.menu): a checkmark on the current translation, wrapped titles,
                // the panel set in from the row's leading edge.
                app.rosaryguide.core.designsystem.component.GuideDropdownMenu(
                    expanded = translationMenu,
                    onDismissRequest = { translationMenu = false },
                    // iOS opens the panel over the row (top ~28 pt above it), not below.
                    offset = androidx.compose.ui.unit.DpOffset(68.dp, (-58).dp),
                ) {
                    BibleTranslation.selectableCases.forEach { option ->
                        app.rosaryguide.core.designsystem.component.GuideMenuItem(
                            text = option.title,
                            selected = option == config.translation.resolved,
                            onClick = {
                                onConfigChange(config.copy(translation = option))
                                translationMenu = false
                            },
                        )
                    }
                }
            }
            SettingsDivider()
            SettingsToggleRow("Fatima prayer", config.fatimaPrayer) {
                onConfigChange(config.copy(fatimaPrayer = it))
            }
            SettingsDivider()
            SettingsToggleRow("O Sacrament Most Holy", config.oSacrament) {
                onConfigChange(config.copy(oSacrament = it))
            }
        }

        SectionBand()
        SettingsSection(
            title = "Closing prayers",
            icon = SettingsMoonStarsIcon,
        ) {
            SettingsToggleRow("Hail, holy Queen", config.closingPrayers) {
                onConfigChange(config.copy(closingPrayers = it))
            }
            SettingsDivider()
            SettingsToggleRow("Memorare", config.memorare) {
                onConfigChange(config.copy(memorare = it))
            }
            SettingsDivider()
            SettingsToggleRow("Saint Michael", config.saintMichael) {
                onConfigChange(config.copy(saintMichael = it))
            }
        }
    }
}
