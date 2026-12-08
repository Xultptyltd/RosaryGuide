package app.rosaryguide.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTokenTest {
    @Test
    fun marianBlueIs0054FF() {
        assertEquals(0xFF0054FFL, RosaryHex.MarianBlue)
    }

    @Test
    fun feastGoldMatchesIosLightAndDark() {
        assertEquals(0xFFAA7F26L, RosaryHex.FeastGoldLight)
        assertEquals(0xFFE2B75AL, RosaryHex.FeastGoldDark)
    }

    @Test
    fun groupedBackgroundAndInk() {
        assertEquals(0xFFF8F8FAL, RosaryHex.GroupedBackgroundLight)
        assertEquals(0xFF000000L, RosaryHex.BackgroundDark)
        assertEquals(0xFF5C5C5CL, RosaryHex.TextSecondaryLight)
        assertEquals(0xFFAEAEAEL, RosaryHex.TextSecondaryDark)
    }

    @Test
    fun destructiveAndSuccessStandardContrast() {
        assertEquals(0xFFC92E25L, RosaryHex.DestructiveLight)
        assertEquals(0xFFFF453AL, RosaryHex.DestructiveDark)
        assertEquals(0xFF34C759L, RosaryHex.SuccessLight)
        assertEquals(0xFF30D158L, RosaryHex.SuccessDark)
    }

    @Test
    fun darkAccentTextIsReadableBlue() {
        assertEquals(0xFF3D7DFFL, RosaryHex.MarianBlueDarkText)
    }

    @Test
    fun layoutTokensResolveFromSizeClassAndWidth() {
        val compact = GuideLayout.compact
        assertEquals(16f, compact.screenMargin.value)
        assertEquals(44f, compact.sectionSpacing.value)
        assertEquals(12f, compact.stackSpacing.value)
        assertEquals(16f, compact.cardPadding.value)
        assertEquals(null, compact.readableWidth)
        assertEquals(16f, compact.sheetPadding.value)
        assertEquals(32f, compact.sheetPaddingTop.value)
        assertEquals(24f, compact.sheetPaddingBottom.value)

        val regular = GuideLayout.regular
        assertEquals(24f, regular.screenMargin.value)
        assertEquals(48f, regular.sectionSpacing.value)
        assertEquals(16f, regular.stackSpacing.value)
        assertEquals(20f, regular.cardPadding.value)
        assertEquals(720f, regular.readableWidth!!.value)
        assertEquals(24f, regular.sheetPadding.value)
        assertEquals(32f, regular.sheetPaddingTop.value)
        assertEquals(32f, regular.sheetPaddingBottom.value)

        assertEquals(1024f, GuideLayout.wideRegularMinWidth.value)
        assertEquals(compact, GuideLayout.metrics(regularSizeClass = false, widthDp = 1366f))
        assertEquals(compact, GuideLayout.metrics(regularSizeClass = true, widthDp = 956f))
        assertEquals(regular, GuideLayout.metrics(regularSizeClass = true, widthDp = 1024f))
        assertEquals(regular, GuideLayout.metrics(regularSizeClass = true, widthDp = 1366f))
        assertEquals(compact, GuideLayout.metrics(956f))
        assertEquals(regular, GuideLayout.metrics(1024f))
        assertEquals(16f, GuideLayout.gutter(956f).value)
        assertEquals(24f, GuideLayout.gutter(1024f).value)

        assertEquals(576f, compact.readableWidth(GuideLayout.articlePreferredWidth)!!.value)
        assertEquals(560f, compact.readableWidth(GuideLayout.learnPreferredWidth)!!.value)
        assertEquals(640f, compact.readableWidth(GuideLayout.settingsPreferredWidth)!!.value)
        assertEquals(720f, regular.readableWidth(GuideLayout.articlePreferredWidth)!!.value)
        assertEquals(null, compact.readableWidth())
    }
}
