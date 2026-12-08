package app.rosaryguide.feature.settings

import app.rosaryguide.core.designsystem.theme.guideScreenMargins

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.rosaryguide.core.data.notify.TimeOfDay
import app.rosaryguide.core.data.prefs.UserSettings
import app.rosaryguide.core.designsystem.component.GuideDetailTopBar
import app.rosaryguide.core.designsystem.component.GuideDialogButton
import app.rosaryguide.core.designsystem.theme.LocalThemePalette
import app.rosaryguide.core.designsystem.theme.RosarySpace
import app.rosaryguide.core.designsystem.theme.RosaryType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.DateRange

enum class NotificationPermissionState { Granted, Denied, NotDetermined }

@Composable
fun NotificationsSettingsScreen(
    settings: UserSettings,
    onDailyEnabled: (Boolean) -> Unit,
    onDailyMinutes: (Int) -> Unit,
    onFeastEnabled: (Boolean) -> Unit,
    onFeastMinutes: (Int) -> Unit,
    onQuoteEnabled: (Boolean) -> Unit = {},
    onQuoteMinutes: (Int) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalThemePalette.current
    val context = LocalContext.current
    var permission by remember { mutableStateOf(currentPermission(context)) }
    var permissionWasDenied by remember { mutableStateOf(permission == NotificationPermissionState.Denied) }
    var timePickerTarget by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = if (granted) NotificationPermissionState.Granted else NotificationPermissionState.Denied
        if (!granted) permissionWasDenied = true
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permission = currentPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestOrApply(enable: Boolean, apply: (Boolean) -> Unit) {
        if (!enable) {
            apply(false)
            return
        }
        when (permission) {
            NotificationPermissionState.Granted -> apply(true)
            NotificationPermissionState.NotDetermined -> {
                if (Build.VERSION.SDK_INT >= 33) {
                    markNotificationPermissionAsked(context); launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    apply(true)
                }
            }
            NotificationPermissionState.Denied -> {
                permissionWasDenied = true
                apply(false)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg),
    ) {
        GuideDetailTopBar(title = "Notifications", onBack = onBack, milkyOnPlain = true, chevronBack = true)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .guideScreenMargins()
                // iOS SettingsDetailScaffold: GuideDetailChrome.contentTop (16) under the bar.
                .padding(top = RosarySpace.lg, bottom = RosarySpace.xxl),
        ) {
            SettingsToggleRow(
                title = "Daily rosary reminder",
                icon = SettingsSymbols.bell,
                checked = settings.dailyReminderEnabled,
                onCheckedChange = { requestOrApply(it, onDailyEnabled) },
            )
            if (settings.dailyReminderEnabled) {
                SettingsDivider()
                SettingsTimeRow(
                    title = "Reminder time",
                    icon = SettingsSymbols.clock,
                    time = TimeOfDay.format(settings.dailyReminderMinutes),
                    onClick = { timePickerTarget = "daily" },
                )
            }
            SettingsDivider()
            SettingsToggleRow(
                title = "Feast day alerts",
                icon = SettingsSymbols.calendar,
                checked = settings.feastAlertsEnabled,
                onCheckedChange = { requestOrApply(it, onFeastEnabled) },
            )
            if (settings.feastAlertsEnabled) {
                SettingsDivider()
                SettingsTimeRow(
                    title = "Alert time",
                    icon = SettingsSymbols.clock,
                    time = TimeOfDay.format(settings.feastAlertMinutes),
                    onClick = { timePickerTarget = "feast" },
                )
            }
            SettingsDivider()
            SettingsToggleRow(
                title = "Sunday Rosary quote",
                icon = SettingsSymbols.quoteOpening,
                checked = settings.quoteAlertsEnabled,
                onCheckedChange = { requestOrApply(it, onQuoteEnabled) },
                // Last row of the group (toggle rows trim; iOS time rows don't).
                modifier = if (settings.quoteAlertsEnabled) Modifier else Modifier.settingsLastRowTrim(),
            )
            if (settings.quoteAlertsEnabled) {
                SettingsDivider()
                SettingsTimeRow(
                    title = "Quote time",
                    icon = SettingsSymbols.clock,
                    time = TimeOfDay.format(settings.quoteAlertMinutes),
                    onClick = { timePickerTarget = "quote" },
                )
            }

            val planEmpty = !settings.dailyReminderEnabled && !settings.feastAlertsEnabled && !settings.quoteAlertsEnabled
            when {
                permission == NotificationPermissionState.NotDetermined && !planEmpty -> {
                    // iOS: a separate DividedRows group, sectionGap (44) below.
                    Spacer(Modifier.height(RosarySpace.section))
                    SettingsNavigationRow(
                        modifier = Modifier.settingsLastRowTrim(),
                        title = "Allow notifications",
                        icon = SettingsSymbols.bellBadge,
                        showChevron = false,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                markNotificationPermissionAsked(context); launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    SettingsFootnote("Your reminders came from your account. Allow notifications on this phone so they can be shown.")
                }
                permission == NotificationPermissionState.Denied && (permissionWasDenied || !planEmpty) -> {
                    Spacer(Modifier.height(RosarySpace.section))
                    SettingsNavigationRow(
                        modifier = Modifier.settingsLastRowTrim(),
                        title = "Turn on in Android Settings",
                        external = true,
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        },
                    )
                    SettingsFootnote("Notifications are turned off for Rosary Guide in Android Settings, so reminders can't be shown.")
                }
                else -> {
                    SettingsFootnote("The daily reminder names that day's mysteries. Feast day alerts arrive at your chosen time on feast days in the Rosary Guide calendar. A Sunday quote shows a Rosary quote from the app once a week at your chosen time.")
                }
            }
        }
    }

    timePickerTarget?.let { target ->
        val minutes = when (target) {
            "daily" -> settings.dailyReminderMinutes
            "quote" -> settings.quoteAlertMinutes
            else -> settings.feastAlertMinutes
        }
        MaterialTimePickerDialog(
            initialMinutes = minutes,
            onDismiss = { timePickerTarget = null },
            onConfirm = { picked ->
                when (target) {
                    "daily" -> onDailyMinutes(picked)
                    "quote" -> onQuoteMinutes(picked)
                    else -> onFeastMinutes(picked)
                }
                timePickerTarget = null
            },
        )
    }
}

private fun currentPermission(context: android.content.Context): NotificationPermissionState {
    if (Build.VERSION.SDK_INT < 33) {
        return if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            NotificationPermissionState.Granted
        } else {
            NotificationPermissionState.Denied
        }
    }
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    if (granted) return NotificationPermissionState.Granted
    // iOS .notDetermined: the app has never asked on this device (for example reminders
    // restored from the account). On API 33+ an unasked runtime permission also reports
    // notifications disabled, so remember whether we have asked.
    if (!notificationPermissionAsked(context)) return NotificationPermissionState.NotDetermined
    return if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        NotificationPermissionState.NotDetermined
    } else {
        NotificationPermissionState.Denied
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialTimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val palette = LocalThemePalette.current
    val state = rememberTimePickerState(
        initialHour = TimeOfDay.hour(initialMinutes),
        initialMinute = TimeOfDay.minute(initialMinutes),
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            GuideDialogButton(
                text = "OK",
                onClick = { onConfirm(TimeOfDay.minutes(state.hour, state.minute)) },
            )
        },
        dismissButton = {
            GuideDialogButton(text = "Cancel", onClick = onDismiss)
        },
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = palette.surface,
                    clockDialSelectedContentColor = palette.onAccent,
                    clockDialUnselectedContentColor = palette.ink,
                    selectorColor = palette.accent,
                    containerColor = palette.bg,
                    periodSelectorBorderColor = palette.strokeRegular,
                    periodSelectorSelectedContainerColor = palette.accent,
                    periodSelectorUnselectedContainerColor = palette.surface,
                    periodSelectorSelectedContentColor = palette.onAccent,
                    periodSelectorUnselectedContentColor = palette.ink,
                    timeSelectorSelectedContainerColor = palette.accent,
                    timeSelectorUnselectedContainerColor = palette.surface,
                    timeSelectorSelectedContentColor = palette.onAccent,
                    timeSelectorUnselectedContentColor = palette.ink,
                ),
            )
        },
        containerColor = palette.bg,
    )
}

private const val NotificationPrefs = "rg_notification_permission"

private fun notificationPermissionAsked(context: android.content.Context): Boolean =
    context.getSharedPreferences(NotificationPrefs, android.content.Context.MODE_PRIVATE).getBoolean("asked", false)

private fun markNotificationPermissionAsked(context: android.content.Context) {
    context.getSharedPreferences(NotificationPrefs, android.content.Context.MODE_PRIVATE).edit().putBoolean("asked", true).apply()
}
