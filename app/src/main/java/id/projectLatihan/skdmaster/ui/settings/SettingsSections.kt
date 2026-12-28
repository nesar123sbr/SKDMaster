package id.projectLatihan.skdmaster.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.AppThemeMode
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val fontPresets = listOf(
    0.85f to R.string.settings_font_small,
    1.00f to R.string.settings_font_normal,
    1.15f to R.string.settings_font_large,
    1.30f to R.string.settings_font_xlarge,
)

private val dailyTargetPresets = listOf(10, 20, 30, 50, 110)

@Composable
internal fun AppearanceSettingsCard(
    preferences: UserPreferences,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectFontScale: (Float) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_appearance_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_theme_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val themes = listOf(
                    AppThemeMode.SYSTEM to R.string.settings_theme_system,
                    AppThemeMode.LIGHT to R.string.settings_theme_light,
                    AppThemeMode.DARK to R.string.settings_theme_dark,
                )
                themes.forEach { (mode, labelRes) ->
                    FilterChip(
                        selected = preferences.themeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_font_size_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                fontPresets.forEach { (scale, labelRes) ->
                    FilterChip(
                        selected = abs(preferences.fontScale - scale) < 0.04f,
                        onClick = { onSelectFontScale(scale) },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExamAndTargetSettingsCard(
    preferences: UserPreferences,
    onSelectProfile: (ThresholdProfile) -> Unit,
    onSelectDailyTarget: (Int) -> Unit,
    onOpenDatePicker: () -> Unit,
    onClearExamDate: () -> Unit,
    onToggleOnlyReviewed: (Boolean) -> Unit,
    onToggleTempoIndicator: (Boolean) -> Unit,
) {
    val formattedDate = preferences.examDateEpochDay?.let { formatEpochDayId(it) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_exam_section_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_profile_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThresholdProfile.entries.forEach { profile ->
                    FilterChip(
                        selected = preferences.defaultThresholdProfile == profile,
                        onClick = { onSelectProfile(profile) },
                        label = { Text(profile.displayTitle) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.settings_daily_target_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                dailyTargetPresets.forEach { count ->
                    FilterChip(
                        selected = preferences.dailyTargetQuestions == count,
                        onClick = { onSelectDailyTarget(count) },
                        label = { Text(stringResource(R.string.settings_daily_target_chip_fmt, count)) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.settings_exam_date_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formattedDate ?: stringResource(
                        R.string.settings_exam_date_default_fmt,
                        formatEpochDayId(UserPreferences.DEFAULT_EXAM_DATE_EPOCH_DAY),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = onOpenDatePicker) {
                    Text(stringResource(R.string.settings_exam_date_pick))
                }
                if (preferences.examDateEpochDay != null) {
                    OutlinedButton(onClick = onClearExamDate) {
                        Text(stringResource(R.string.settings_exam_date_clear))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_only_reviewed_title),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_only_reviewed_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = preferences.onlyReviewedQuestions,
                    onCheckedChange = onToggleOnlyReviewed,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_tempo_title),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_tempo_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = preferences.showTempoIndicator,
                    onCheckedChange = onToggleTempoIndicator,
                )
            }
        }
    }
}

@Composable
internal fun BackupAndResetCards(
    isBusy: Boolean,
    autoBackupTreeUri: String?,
    lastAutoBackupStatus: String,
    onPickAutoBackupFolder: () -> Unit,
    onClearAutoBackupFolder: () -> Unit,
    onExportClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onResetClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.img_cadangan_progres),
                    contentDescription = stringResource(R.string.cd_img_cadangan_progres),
                    modifier = Modifier.size(68.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_section_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_backup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = onExportClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_backup_export_button))
            }
            OutlinedButton(
                onClick = onRestoreClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_backup_restore_button))
            }
            Text(
                text = stringResource(R.string.settings_auto_backup_title),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = if (autoBackupTreeUri.isNullOrBlank()) {
                    stringResource(R.string.settings_auto_backup_unset)
                } else {
                    stringResource(R.string.settings_auto_backup_active)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!autoBackupTreeUri.isNullOrBlank() && lastAutoBackupStatus.isNotBlank()) {
                val isFailed = lastAutoBackupStatus.startsWith("Gagal")
                Text(
                    text = lastAutoBackupStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onPickAutoBackupFolder,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.settings_auto_backup_pick))
                }
                if (!autoBackupTreeUri.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onClearAutoBackupFolder,
                        enabled = !isBusy,
                    ) {
                        Text(stringResource(R.string.settings_exam_date_clear))
                    }
                }
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_reset_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.settings_reset_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onResetClick,
                enabled = !isBusy,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_reset_button))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExamDatePickerModal(
    initialEpochDay: Long?,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit,
) {
    val initialUtcMillis = initialEpochDay?.let { day ->
        LocalDate.ofEpochDay(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedMillis = pickerState.selectedDateMillis
                    if (selectedMillis != null) {
                        val day = Instant.ofEpochMilli(selectedMillis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toEpochDay()
                        onDateSelected(day)
                    }
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
internal fun DoubleResetConfirmDialogs(
    step: Int,
    onDismiss: () -> Unit,
    onProceedToStep2: () -> Unit,
    onConfirmFinalReset: () -> Unit,
) {
    if (step == 1) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.settings_reset_step1_title)) },
            text = { Text(stringResource(R.string.settings_reset_step1_body)) },
            confirmButton = {
                TextButton(onClick = onProceedToStep2) {
                    Text(stringResource(R.string.settings_reset_step1_next))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    } else if (step == 2) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.settings_reset_step2_title)) },
            text = { Text(stringResource(R.string.settings_reset_step2_body)) },
            confirmButton = {
                Button(
                    onClick = onConfirmFinalReset,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.settings_reset_step2_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

internal fun formatEpochDayId(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"))
    return date.format(formatter)
}
