package com.gagan.growth.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gagan.growth.data.backup.BackupFormat
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.HeatmapMetric
import com.gagan.growth.domain.model.WeekStartDay
import com.gagan.growth.ui.GrowthUiState
import com.gagan.growth.ui.GrowthViewModel
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary
import com.gagan.growth.ui.theme.ErrorRed
import java.time.LocalDate

@Composable
fun SettingsScreen(
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = uiState.preferences
    val pendingPreview by viewModel.pendingBackupPreview.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.inspectBackup(uri)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setReminder(true, prefs.reminderHour, prefs.reminderMinute)
        } else {
            viewModel.setReminder(false, prefs.reminderHour, prefs.reminderMinute)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DarkTextPrimary)
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkTextPrimary
                )
            }
        }

        // Data & Backup
        item {
            SettingsCard(title = "Backup & restore") {
                Text(
                    text = "Import JSON backups from Growth v1.0.0 or this version. Exports include all dimensions, goals, and logged actions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            exportLauncher.launch("growth-backup-${LocalDate.now()}.json")
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
                    ) {
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restore JSON")
                    }
                }
            }
        }

        // Reminders
        item {
            SettingsCard(title = "Daily reminder") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Remind if nothing logged today",
                            style = MaterialTheme.typography.bodyLarge,
                            color = DarkTextPrimary
                        )
                        Text(
                            text = "Scheduled for %02d:%02d".format(prefs.reminderHour, prefs.reminderMinute),
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary
                        )
                    }
                    Switch(
                        checked = prefs.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setReminder(enabled, prefs.reminderHour, prefs.reminderMinute)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                viewModel.setReminder(prefs.reminderEnabled, hour, minute)
                            },
                            prefs.reminderHour,
                            prefs.reminderMinute,
                            true
                        ).show()
                    }
                ) {
                    Text("Change time")
                }
            }
        }

        // Display preferences
        item {
            SettingsCard(title = "Preferences") {
                Text("Week starts on", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.weekStartDay == WeekStartDay.MONDAY,
                        onClick = { viewModel.setWeekStartDay(WeekStartDay.MONDAY) },
                        label = { Text("Monday") }
                    )
                    FilterChip(
                        selected = prefs.weekStartDay == WeekStartDay.SUNDAY,
                        onClick = { viewModel.setWeekStartDay(WeekStartDay.SUNDAY) },
                        label = { Text("Sunday") }
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text("Default heatmap metric", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.defaultMetric == HeatmapMetric.ACTION_COUNT,
                        onClick = { viewModel.setDefaultMetric(HeatmapMetric.ACTION_COUNT) },
                        label = { Text("Actions") }
                    )
                    FilterChip(
                        selected = prefs.defaultMetric == HeatmapMetric.MINUTES,
                        onClick = { viewModel.setDefaultMetric(HeatmapMetric.MINUTES) },
                        label = { Text("Minutes") }
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text("Quiet dimension threshold", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = prefs.neglectThresholdDays == days,
                            onClick = { viewModel.setNeglectThresholdDays(days) },
                            label = { Text("${days}d") }
                        )
                    }
                }
            }
        }

        // Home screen widget info + Widget shows selector (matching v1.0.0)
        item {
            SettingsCard(title = "Home-screen widget") {
                Text(
                    text = "Displays your activity grid on the left and a large streak day count on the right.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Text("Widget shows", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = prefs.widgetDimensionId == null,
                        onClick = { viewModel.setWidgetDimensionId(null) },
                        label = { Text("All dimensions") }
                    )
                    uiState.activeDimensions.forEach { dim ->
                        val emoji = DimensionEmojis.resolve(dim.iconKey)
                        FilterChip(
                            selected = prefs.widgetDimensionId == dim.id,
                            onClick = { viewModel.setWidgetDimensionId(dim.id) },
                            label = { Text("$emoji ${dim.name}") }
                        )
                    }
                }
            }
        }

        // Reset
        item {
            SettingsCard(title = "Danger zone") {
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                ) {
                    Text("Clear all data")
                }
            }
        }

        item {
            Text(
                text = "Growth 1.2.0",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    pendingPreview?.let { preview ->
        val sourceLabel = if (preview.format == BackupFormat.LEGACY_V1) "Growth v1.0.0 backup" else "Growth backup"
        AlertDialog(
            onDismissRequest = { viewModel.dismissBackupPreview() },
            containerColor = DarkSurface,
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "Detected $sourceLabel with ${preview.dimensionsCount} dimensions, ${preview.goalsCount} goals, and ${preview.actionsCount} actions. Everything currently in the app will be replaced.",
                    color = DarkTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRestoreBackup() },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissBackupPreview() }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = DarkSurface,
            title = { Text("Clear all data?") },
            text = {
                Text(
                    "This permanently deletes all dimensions, goals, and logged actions. Export a backup first if you want to keep your history.",
                    color = DarkTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Clear all") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = DarkSurface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
