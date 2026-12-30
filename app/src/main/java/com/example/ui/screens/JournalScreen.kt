package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FoodScan
import com.example.data.HistoryRangeFilter
import com.example.data.MealType
import com.example.data.ScanMode
import com.example.data.SyncStatus
import com.example.data.UserProfile
import com.example.data.dateKeyDaysAgo
import com.example.data.toDailyTotals
import com.example.data.toHistorySummary
import com.example.ui.DataUiState
import com.example.ui.components.EmptyJournalCard
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.ScanEntryCard

@Composable
fun JournalScreen(
    scansState: DataUiState<List<FoodScan>>,
    profileState: DataUiState<UserProfile>,
    syncStatus: SyncStatus,
    onScanClick: (FoodScan) -> Unit,
    onStartScan: () -> Unit,
    onRetrySync: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedRange by remember { mutableStateOf(HistoryRangeFilter.ALL) }
    var selectedMealFilter by remember { mutableStateOf<MealType?>(null) }
    var selectedModeFilter by remember { mutableStateOf<ScanMode?>(null) }
    var viewMode by remember { mutableStateOf(HistoryViewMode.LIST) }
    var showExportDialog by remember { mutableStateOf(false) }

    val allScans = (scansState as? DataUiState.Success)?.data.orEmpty()
    val profile = (profileState as? DataUiState.Success)?.data
    val dailyCalorieGoal = profile?.calorieGoal?.toInt()
    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedRange != HistoryRangeFilter.ALL ||
        selectedMealFilter != null ||
        selectedModeFilter != null

    val cutoffDateKey = remember(selectedRange) {
        selectedRange.days?.let { days -> dateKeyDaysAgo(days - 1) }
    }

    val baseFilteredScans = remember(allScans, searchQuery, cutoffDateKey, selectedModeFilter) {
        val q = searchQuery.trim()
        allScans.filter { scan ->
            val matchesRange = cutoffDateKey == null || scan.dateKey >= cutoffDateKey
            val matchesMode = selectedModeFilter == null || scan.parsedScanMode == selectedModeFilter
            val matchesSearch = q.isEmpty() ||
                scan.foodName.contains(q, ignoreCase = true) ||
                scan.aiSummary.contains(q, ignoreCase = true) ||
                scan.ingredients.any { it.contains(q, ignoreCase = true) }
            matchesRange && matchesMode && matchesSearch
        }
    }

    val mealCounts = remember(baseFilteredScans) {
        MealType.entries.associateWith { type ->
            baseFilteredScans.count { it.parsedMealType == type }
        }
    }

    val filteredScans = remember(baseFilteredScans, selectedMealFilter) {
        if (selectedMealFilter == null) {
            baseFilteredScans
        } else {
            baseFilteredScans.filter { it.parsedMealType == selectedMealFilter }
        }
    }

    val summary = remember(filteredScans) { filteredScans.toHistorySummary() }
    val grouped = remember(filteredScans) {
        filteredScans.groupBy { it.dateKey }.toSortedMap(compareByDescending { it })
    }

    val clearFilters = {
        searchQuery = ""
        selectedRange = HistoryRangeFilter.ALL
        selectedMealFilter = null
        selectedModeFilter = null
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val useSupportingPane = maxWidth >= 840.dp

        if (useSupportingPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1200.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HistoryHeader(
                        syncStatus = syncStatus,
                        canExport = allScans.isNotEmpty(),
                        onExportClick = { showExportDialog = true }
                    )
                    HistoryFilterControls(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        selectedRange = selectedRange,
                        onRangeSelected = { selectedRange = it },
                        selectedMealFilter = selectedMealFilter,
                        onMealFilterSelected = { selectedMealFilter = it },
                        totalBaseCount = baseFilteredScans.size,
                        mealCounts = mealCounts,
                        selectedModeFilter = selectedModeFilter,
                        onModeFilterSelected = { selectedModeFilter = it },
                        hasActiveFilters = hasActiveFilters,
                        onClearFilters = clearFilters
                    )
                    HistoryViewModeToggle(
                        selectedMode = viewMode,
                        onModeSelected = { viewMode = it }
                    )
                    if (scansState is DataUiState.Success && filteredScans.isNotEmpty()) {
                        HistoryBreakdownCard(
                            summary = summary,
                            dailyCalorieGoal = dailyCalorieGoal
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    historyListContent(
                        scansState = scansState,
                        allScansEmpty = allScans.isEmpty(),
                        grouped = grouped,
                        viewMode = viewMode,
                        galleryColumns = 3,
                        hasActiveFilters = hasActiveFilters,
                        onClearFilters = clearFilters,
                        onScanClick = onScanClick,
                        onStartScan = onStartScan,
                        onRetrySync = onRetrySync
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "history_header_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HistoryHeader(
                            syncStatus = syncStatus,
                            canExport = allScans.isNotEmpty(),
                            onExportClick = { showExportDialog = true }
                        )
                        HistoryFilterControls(
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            selectedRange = selectedRange,
                            onRangeSelected = { selectedRange = it },
                            selectedMealFilter = selectedMealFilter,
                            onMealFilterSelected = { selectedMealFilter = it },
                            totalBaseCount = baseFilteredScans.size,
                            mealCounts = mealCounts,
                            selectedModeFilter = selectedModeFilter,
                            onModeFilterSelected = { selectedModeFilter = it },
                            hasActiveFilters = hasActiveFilters,
                            onClearFilters = clearFilters
                        )
                        HistoryViewModeToggle(
                            selectedMode = viewMode,
                            onModeSelected = { viewMode = it }
                        )
                    }
                }

                if (scansState is DataUiState.Success && filteredScans.isNotEmpty()) {
                    item(key = "history_summary_card") {
                        HistoryBreakdownCard(
                            summary = summary,
                            dailyCalorieGoal = dailyCalorieGoal
                        )
                    }
                }

                historyListContent(
                    scansState = scansState,
                    allScansEmpty = allScans.isEmpty(),
                    grouped = grouped,
                    viewMode = viewMode,
                    galleryColumns = 2,
                    hasActiveFilters = hasActiveFilters,
                    onClearFilters = clearFilters,
                    onScanClick = onScanClick,
                    onStartScan = onStartScan,
                    onRetrySync = onRetrySync
                )

                item(key = "history_bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showExportDialog) {
        ExportReportDialog(
            allScans = allScans,
            filteredScans = filteredScans,
            hasActiveFilters = hasActiveFilters,
            profile = profile,
            onDismiss = { showExportDialog = false }
        )
    }
}

@Composable
private fun HistoryHeader(
    syncStatus: SyncStatus,
    canExport: Boolean,
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Meal History",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Synced logs & nutritional breakdowns",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (canExport) {
                IconButton(
                    onClick = onExportClick,
                    modifier = Modifier.testTag("history_export_csv_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = "Export CSV report",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            SyncStatusBadge(status = syncStatus)
        }
    }
}

@Composable
private fun HistoryFilterControls(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedRange: HistoryRangeFilter,
    onRangeSelected: (HistoryRangeFilter) -> Unit,
    selectedMealFilter: MealType?,
    onMealFilterSelected: (MealType?) -> Unit,
    totalBaseCount: Int,
    mealCounts: Map<MealType, Int>,
    selectedModeFilter: ScanMode?,
    onModeFilterSelected: (ScanMode?) -> Unit,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit
) {
    val mealChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search meals or ingredients") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("journal_search_input")
        )

        // Dedicated meal category filter chips row (All, Breakfast, Lunch, Dinner, Snacks)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "meal_filter_all") {
                FilterChip(
                    selected = selectedMealFilter == null,
                    onClick = { onMealFilterSelected(null) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Restaurant,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    label = {
                        Text(if (totalBaseCount > 0) "All · $totalBaseCount" else "All")
                    },
                    colors = mealChipColors,
                    modifier = Modifier.testTag("history_meal_all")
                )
            }
            items(MealType.entries) { type ->
                val count = mealCounts[type] ?: 0
                val displayName = if (type == MealType.SNACK) "Snacks" else type.label
                val icon = when (type) {
                    MealType.BREAKFAST -> Icons.Rounded.FreeBreakfast
                    MealType.LUNCH -> Icons.Rounded.LunchDining
                    MealType.DINNER -> Icons.Rounded.DinnerDining
                    MealType.SNACK -> Icons.Rounded.Cookie
                }
                FilterChip(
                    selected = selectedMealFilter == type,
                    onClick = {
                        onMealFilterSelected(if (selectedMealFilter == type) null else type)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    label = {
                        Text(if (count > 0) "$displayName · $count" else displayName)
                    },
                    colors = mealChipColors,
                    modifier = Modifier.testTag("history_meal_${type.name.lowercase()}")
                )
            }
        }

        // Secondary date range & scan source filters
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(HistoryRangeFilter.entries) { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { onRangeSelected(range) },
                    label = { Text(range.label) },
                    modifier = Modifier.testTag("history_range_${range.name.lowercase()}")
                )
            }
            items(ScanMode.entries) { mode ->
                FilterChip(
                    selected = selectedModeFilter == mode,
                    onClick = {
                        onModeFilterSelected(if (selectedModeFilter == mode) null else mode)
                    },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("history_mode_${mode.name.lowercase()}")
                )
            }
            if (hasActiveFilters) {
                item(key = "clear_all_filters") {
                    FilterChip(
                        selected = false,
                        onClick = onClearFilters,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.FilterListOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Reset") },
                        modifier = Modifier.testTag("history_reset_filters")
                    )
                }
            }
        }
    }
}

private fun LazyListScope.historyListContent(
    scansState: DataUiState<List<FoodScan>>,
    allScansEmpty: Boolean,
    grouped: Map<String, List<FoodScan>>,
    viewMode: HistoryViewMode,
    galleryColumns: Int,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    onScanClick: (FoodScan) -> Unit,
    onStartScan: () -> Unit,
    onRetrySync: () -> Unit
) {
    when (scansState) {
        is DataUiState.Loading -> {
            item(key = "history_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                        Text(
                            text = "Syncing your meal history…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        is DataUiState.Error -> {
            item(key = "history_error") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    InlineErrorBanner(message = scansState.message)
                    OutlinedButton(
                        onClick = onRetrySync,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("history_retry_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry Sync")
                    }
                }
            }
        }

        is DataUiState.Success -> {
            if (grouped.isEmpty()) {
                item(key = "history_empty") {
                    EmptyJournalCard(
                        drawableRes = R.drawable.img_empty_journal_1798534155443,
                        title = if (allScansEmpty) "No scanned meals yet" else "No matching meals",
                        subtitle = if (allScansEmpty) {
                            "Every meal or label you scan syncs here automatically with full calories and macros."
                        } else {
                            "Try clearing your search or adjusting your date and meal filters."
                        },
                        ctaLabel = if (allScansEmpty || !hasActiveFilters) "Scan a Meal" else "Reset Filters",
                        onCtaClick = if (allScansEmpty || !hasActiveFilters) onStartScan else onClearFilters
                    )
                }
            } else if (viewMode == HistoryViewMode.GALLERY) {
                grouped.forEach { (dateKey, dayScans) ->
                    val dayTotals = dayScans.toDailyTotals()
                    item(key = "gallery_header_$dateKey") {
                        DaySectionHeader(
                            dateKey = dateKey,
                            totals = dayTotals
                        )
                    }
                    val rows = dayScans.chunked(galleryColumns)
                    items(rows.size, key = { idx -> "gallery_row_${dateKey}_$idx" }) { rowIndex ->
                        val rowItems = rows[rowIndex]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { scan ->
                                MealGalleryTile(
                                    scan = scan,
                                    onClick = { onScanClick(scan) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(galleryColumns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                grouped.forEach { (dateKey, dayScans) ->
                    val dayTotals = dayScans.toDailyTotals()
                    item(key = "header_$dateKey") {
                        DaySectionHeader(
                            dateKey = dateKey,
                            totals = dayTotals
                        )
                    }
                    items(dayScans, key = { it.id }) { scan ->
                        ScanEntryCard(
                            scan = scan,
                            onClick = { onScanClick(scan) }
                        )
                    }
                }
            }
        }
    }
}
