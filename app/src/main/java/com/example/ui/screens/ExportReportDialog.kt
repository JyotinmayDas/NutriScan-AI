package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.NutritionCsvExporter
import com.example.data.FoodScan
import com.example.data.UserProfile
import com.example.ui.components.InlineErrorBanner
import kotlinx.coroutines.launch

@Composable
fun ExportReportDialog(
    allScans: List<FoodScan>,
    filteredScans: List<FoodScan>,
    hasActiveFilters: Boolean,
    profile: UserProfile?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportFilteredOnly by remember { mutableStateOf(hasActiveFilters && filteredScans.isNotEmpty()) }
    var includeDailyTotals by remember { mutableStateOf(true) }
    var includeGoalsRow by remember { mutableStateOf(profile != null) }
    var isExporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedScans = if (exportFilteredOnly && hasActiveFilters) filteredScans else allScans

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        title = { Text("Export CSV Report") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Generate a spreadsheet-ready report of your meals, calories, macros, and health grades to share with a nutritionist.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasActiveFilters) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = exportFilteredOnly,
                            onClick = { exportFilteredOnly = true },
                            label = { Text("Filtered (${filteredScans.size})") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_scope_filtered")
                        )
                        FilterChip(
                            selected = !exportFilteredOnly,
                            onClick = { exportFilteredOnly = false },
                            label = { Text("All (${allScans.size})") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_scope_all")
                        )
                    }
                } else {
                    Text(
                        text = "${allScans.size} synced ${if (allScans.size == 1) "meal" else "meals"} will be included.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                ExportOptionRow(
                    title = "Include daily totals",
                    subtitle = "Adds a summary row for each logged day",
                    checked = includeDailyTotals,
                    onCheckedChange = { includeDailyTotals = it },
                    testTag = "export_toggle_daily_totals"
                )

                if (profile != null) {
                    ExportOptionRow(
                        title = "Include daily goals",
                        subtitle = "Adds your calorie, macro & dietary targets",
                        checked = includeGoalsRow,
                        onCheckedChange = { includeGoalsRow = it },
                        testTag = "export_toggle_goals"
                    )
                }

                errorMessage?.let { msg ->
                    InlineErrorBanner(message = msg)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedScans.isEmpty()) {
                        errorMessage = "No meals available to export."
                        return@Button
                    }
                    isExporting = true
                    errorMessage = null
                    scope.launch {
                        val result = NutritionCsvExporter.exportAndShare(
                            context = context,
                            scans = selectedScans,
                            profile = profile,
                            includeDailySummaries = includeDailyTotals,
                            includeGoalsRow = includeGoalsRow
                        )
                        isExporting = false
                        result.onSuccess {
                            onDismiss()
                        }.onFailure { err ->
                            errorMessage = err.localizedMessage ?: "Unable to export CSV report."
                        }
                    }
                },
                enabled = !isExporting && selectedScans.isNotEmpty(),
                modifier = Modifier.testTag("export_share_csv_button")
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share CSV")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isExporting
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ExportOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
