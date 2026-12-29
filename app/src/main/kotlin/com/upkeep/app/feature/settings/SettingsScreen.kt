package com.upkeep.app.feature.settings

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.common.currencyLabel
import com.upkeep.app.core.common.formatTimeOfDay
import com.upkeep.app.core.model.ThemeMode
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.notifications.rememberNotificationPermissionState
import com.upkeep.app.core.security.canUseAppLock

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCosts: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenUnlock: () -> Unit,
    onOpenBackup: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermission = rememberNotificationPermissionState()
    val lockAvailable = remember { canUseAppLock(context) }
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var showReminderPicker by rememberSaveable { mutableStateOf(false) }

    UpkeepScreenScaffold(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = UpkeepSpacing.lg,
                top = UpkeepSpacing.sm,
                end = UpkeepSpacing.lg,
                bottom = UpkeepSpacing.xxl,
            ),
        ) {
            item {
                SectionHeader(titleRes = R.string.settings_section_appearance)
                ThemeSelector(
                    selected = settings.themeMode,
                    onSelect = viewModel::setThemeMode,
                )
            }
            item {
                SettingsSwitchRow(
                    titleRes = R.string.settings_dynamic_color,
                    supportingRes = R.string.settings_dynamic_color_supporting,
                    checked = settings.dynamicColor,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    onCheckedChange = viewModel::setDynamicColor,
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_region)
                SettingsRow(
                    titleRes = R.string.settings_currency,
                    value = currencyLabel(settings.currencyCode),
                    supportingRes = R.string.settings_currency_supporting,
                    onClick = { showCurrencyPicker = true },
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_reminders)
                SettingsRow(
                    titleRes = R.string.settings_reminder_time,
                    value = formatTimeOfDay(settings.reminderHour, settings.reminderMinute),
                    supportingRes = R.string.settings_reminder_time_supporting,
                    onClick = { showReminderPicker = true },
                )
                SettingsSwitchRow(
                    titleRes = R.string.settings_reminders_switch,
                    supportingRes = R.string.settings_reminders_switch_supporting,
                    checked = settings.remindersEnabled,
                    enabled = true,
                    onCheckedChange = viewModel::setRemindersEnabled,
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_data)
                SettingsRow(
                    titleRes = R.string.settings_backup,
                    supportingRes = R.string.settings_backup_supporting,
                    onClick = onOpenBackup,
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_upkeep)
                SettingsRow(
                    titleRes = R.string.settings_unlock,
                    supportingRes = R.string.settings_unlock_supporting,
                    onClick = onOpenUnlock,
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_reports)
                SettingsRow(
                    titleRes = R.string.settings_report,
                    supportingRes = R.string.settings_report_supporting,
                    onClick = onOpenReport,
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_costs)
                SettingsRow(
                    titleRes = R.string.settings_costs,
                    supportingRes = R.string.settings_costs_supporting,
                    onClick = onOpenCosts,
                )
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_notifications)
                SettingsRow(
                    titleRes = R.string.settings_notifications,
                    value = if (notificationPermission.granted) {
                        stringResource(R.string.settings_notifications_on)
                    } else {
                        stringResource(R.string.settings_notifications_off)
                    },
                    supportingRes = if (notificationPermission.granted) {
                        R.string.settings_notifications_supporting
                    } else {
                        R.string.settings_notifications_denied
                    },
                    onClick = {
                        if (notificationPermission.canAsk) {
                            notificationPermission.request()
                        } else {
                            notificationPermission.openSettings()
                        }
                    },
                )
                if (!notificationPermission.granted) {
                    Button(
                        onClick = {
                            if (notificationPermission.canAsk) {
                                notificationPermission.request()
                            } else {
                                notificationPermission.openSettings()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = UpkeepSpacing.touchTarget),
                    ) {
                        Text(
                            text = stringResource(
                                if (notificationPermission.canAsk) {
                                    R.string.settings_notifications_enable
                                } else {
                                    R.string.settings_notifications_open_settings
                                },
                            ),
                        )
                    }
                    if (settings.remindersEnabled) {
                        CaptionText(textRes = R.string.settings_reminders_need_permission)
                    }
                }
            }
            item {
                SectionHeader(titleRes = R.string.settings_section_privacy)
                CaptionText(textRes = R.string.settings_privacy_supporting)
                SettingsSwitchRow(
                    titleRes = R.string.settings_lock,
                    supportingRes = if (lockAvailable) {
                        R.string.settings_lock_supporting
                    } else {
                        R.string.settings_lock_unavailable
                    },
                    checked = settings.biometricLock,
                    enabled = lockAvailable,
                    onCheckedChange = viewModel::setBiometricLock,
                )
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            currentCode = settings.currencyCode,
            onDismiss = { showCurrencyPicker = false },
            onConfirm = { code ->
                viewModel.setCurrencyCode(code)
                showCurrencyPicker = false
            },
        )
    }

    if (showReminderPicker) {
        ReminderTimeDialog(
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            onDismiss = { showReminderPicker = false },
            onConfirm = { hour, minute ->
                viewModel.setReminderTime(hour, minute)
                showReminderPicker = false
            },
        )
    }
}

@Composable
private fun SectionHeader(@StringRes titleRes: Int) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = UpkeepSpacing.lg, bottom = UpkeepSpacing.sm),
    )
}

@Composable
private fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
    ) {
        ThemeMode.entries.forEach { mode ->
            FilterChip(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                label = { Text(text = stringResource(mode.labelRes())) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

@Composable
private fun SettingsRow(
    @StringRes titleRes: Int,
    value: String? = null,
    @StringRes supportingRes: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = UpkeepSpacing.touchTarget)
            .padding(vertical = UpkeepSpacing.md, horizontal = UpkeepSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(titleRes), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(supportingRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = UpkeepSpacing.md),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    @StringRes titleRes: Int,
    @StringRes supportingRes: Int,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UpkeepSpacing.touchTarget)
            .padding(vertical = UpkeepSpacing.md, horizontal = UpkeepSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(titleRes), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(supportingRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.padding(start = UpkeepSpacing.md),
        )
    }
}

@Composable
private fun CaptionText(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = UpkeepSpacing.xs, vertical = UpkeepSpacing.xs),
    )
}
