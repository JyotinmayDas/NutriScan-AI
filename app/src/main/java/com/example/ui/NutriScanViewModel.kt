package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ThumbnailCodec
import com.example.data.AiAnalysisDraft
import com.example.data.DailyHydration
import com.example.data.FoodScan
import com.example.data.MealType
import com.example.data.NutriScanAiService
import com.example.data.NutritionRepository
import com.example.data.ScanMode
import com.example.data.ScansSnapshot
import com.example.data.SyncStatus
import com.example.data.UserProfile
import com.example.data.toAnalysisDraft
import com.example.data.todayDateKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NutriScanVM"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface ScanAnalysisState {
    data object Idle : ScanAnalysisState
    data class Analyzing(
        val mode: ScanMode,
        val previewBitmap: Bitmap? = null,
        val statusMessage: String = "Inspecting image…"
    ) : ScanAnalysisState
    data class Result(val draft: AiAnalysisDraft, val previewBitmap: Bitmap? = null) : ScanAnalysisState
    data class Error(
        val message: String,
        val canRetrySameInput: Boolean = false
    ) : ScanAnalysisState
}

class NutriScanViewModel(
    private val repository: NutritionRepository,
    private val aiService: NutriScanAiService,
    private val currentUserId: String
) : ViewModel() {

    private val _scansRetryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val scansSnapshotState: StateFlow<DataUiState<ScansSnapshot>> = _scansRetryTrigger
        .flatMapLatest {
            repository.observeScansSnapshot(currentUserId)
                .map<ScansSnapshot, DataUiState<ScansSnapshot>> { DataUiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing scans", rootError)
                    emit(DataUiState.Error(rootError.message ?: "Unable to load your meal history."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    val scansState: StateFlow<DataUiState<List<FoodScan>>> = scansSnapshotState
        .map { state ->
            when (state) {
                is DataUiState.Loading -> DataUiState.Loading
                is DataUiState.Success -> DataUiState.Success(state.data.scans)
                is DataUiState.Error -> DataUiState.Error(state.message)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    val syncStatus: StateFlow<SyncStatus> = scansSnapshotState
        .map { state ->
            when (state) {
                is DataUiState.Success -> state.data.syncStatus
                is DataUiState.Loading -> SyncStatus.SYNCING
                is DataUiState.Error -> SyncStatus.OFFLINE_CACHE
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SyncStatus.SYNCING
        )

    val profileState: StateFlow<DataUiState<UserProfile>> = repository.observeProfile(currentUserId)
        .map<UserProfile, DataUiState<UserProfile>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(DataUiState.Error(rootError.message ?: "Unable to load nutrition goals."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    val hydrationState: StateFlow<DataUiState<DailyHydration>> = repository.observeHydration(currentUserId)
        .map<DailyHydration, DataUiState<DailyHydration>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing hydration", rootError)
            emit(DataUiState.Error(rootError.message ?: "Unable to load water intake."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    private val _analysisState = MutableStateFlow<ScanAnalysisState>(ScanAnalysisState.Idle)
    val analysisState: StateFlow<ScanAnalysisState> = _analysisState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var analysisJob: Job? = null
    private var lastBitmap: Bitmap? = null
    private var lastMode: ScanMode? = null
    private var lastDescription: String? = null

    private fun currentDietaryTags(): List<String> =
        (profileState.value as? DataUiState.Success)?.data?.dietaryTags.orEmpty()

    fun analyzeBitmap(bitmap: Bitmap, mode: ScanMode) {
        analysisJob?.cancel()
        lastBitmap = bitmap
        lastMode = mode
        lastDescription = null

        analysisJob = viewModelScope.launch {
            _analysisState.value = ScanAnalysisState.Analyzing(
                mode = mode,
                previewBitmap = bitmap,
                statusMessage = if (mode == ScanMode.LABEL_SCAN) "Reading nutrition label…" else "Analyzing your meal…"
            )
            try {
                val draft = aiService.analyzeImage(
                    bitmap = bitmap,
                    mode = mode,
                    dietaryTags = currentDietaryTags(),
                    onStageChanged = { stage ->
                        val current = _analysisState.value
                        if (current is ScanAnalysisState.Analyzing) {
                            _analysisState.value = current.copy(statusMessage = stage)
                        }
                    }
                )
                _analysisState.value = ScanAnalysisState.Result(draft = draft, previewBitmap = bitmap)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image analysis timed out", e)
                _analysisState.value = ScanAnalysisState.Error(
                    message = "Analysis timed out. Please check your connection and try again.",
                    canRetrySameInput = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                _analysisState.value = ScanAnalysisState.Error(
                    message = e.localizedMessage ?: "Could not analyze this photo. Please try again.",
                    canRetrySameInput = true
                )
            }
        }
    }

    fun analyzeText(description: String) {
        val clean = description.trim()
        if (clean.length < 3) {
            _analysisState.value = ScanAnalysisState.Error(
                message = "Please enter a short description of your meal.",
                canRetrySameInput = false
            )
            return
        }
        analysisJob?.cancel()
        lastBitmap = null
        lastMode = ScanMode.TEXT_LOG
        lastDescription = clean

        analysisJob = viewModelScope.launch {
            _analysisState.value = ScanAnalysisState.Analyzing(
                mode = ScanMode.TEXT_LOG,
                statusMessage = "Estimating nutrition…"
            )
            try {
                val draft = aiService.analyzeDescription(
                    description = clean,
                    dietaryTags = currentDietaryTags(),
                    onStageChanged = { stage ->
                        val current = _analysisState.value
                        if (current is ScanAnalysisState.Analyzing) {
                            _analysisState.value = current.copy(statusMessage = stage)
                        }
                    }
                )
                _analysisState.value = ScanAnalysisState.Result(draft = draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Text analysis timed out", e)
                _analysisState.value = ScanAnalysisState.Error(
                    message = "Analysis timed out. Please try again in a moment.",
                    canRetrySameInput = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text analysis failed", e)
                _analysisState.value = ScanAnalysisState.Error(
                    message = e.localizedMessage ?: "Could not analyze this meal. Please try again.",
                    canRetrySameInput = true
                )
            }
        }
    }

    fun retryLastAnalysis() {
        val bitmap = lastBitmap
        val mode = lastMode
        val description = lastDescription
        when {
            bitmap != null && mode != null -> analyzeBitmap(bitmap, mode)
            !description.isNullOrBlank() -> analyzeText(description)
            else -> clearAnalysis()
        }
    }

    fun clearAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        _analysisState.value = ScanAnalysisState.Idle
    }

    fun logAnalyzedMeal(
        draft: AiAnalysisDraft,
        mealType: MealType,
        servings: Double,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val previewBitmap = (_analysisState.value as? ScanAnalysisState.Result)?.previewBitmap
            val thumbnailBase64 = if (previewBitmap != null) {
                withContext(Dispatchers.Default) {
                    ThumbnailCodec.encodeThumbnailBase64(previewBitmap).orEmpty()
                }
            } else {
                ""
            }
            val result = repository.addScan(
                userId = currentUserId,
                draft = draft,
                mealType = mealType,
                servings = servings,
                dateKey = todayDateKey(),
                thumbnailBase64 = thumbnailBase64
            )
            _isSaving.value = false
            result.onSuccess {
                _analysisState.value = ScanAnalysisState.Idle
                _snackbarMessage.value = "Logged ${draft.foodName} to ${mealType.label}."
                onSaved()
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to save meal."
            }
        }
    }

    fun updateScan(
        scanId: String,
        foodName: String,
        mealType: MealType,
        servings: Double,
        dateKey: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateScan(
                userId = currentUserId,
                scanId = scanId,
                foodName = foodName,
                mealType = mealType,
                servings = servings,
                dateKey = dateKey
            )
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "Updated meal entry."
                onComplete()
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to update meal."
            }
        }
    }

    fun retryScansSync() {
        _scansRetryTrigger.value += 1
    }

    fun relogScanToday(scan: FoodScan, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addScan(
                userId = currentUserId,
                draft = scan.toAnalysisDraft(),
                mealType = scan.parsedMealType,
                servings = scan.servings,
                dateKey = todayDateKey(),
                thumbnailBase64 = scan.thumbnailBase64
            )
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "Re-logged ${scan.foodName} for today."
                onComplete()
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to re-log meal."
            }
        }
    }

    fun deleteScan(scanId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteScan(currentUserId, scanId)
            result.onSuccess {
                _snackbarMessage.value = "Removed from your journal."
                onComplete()
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to delete entry."
            }
        }
    }

    fun saveProfileGoals(
        calorieGoal: Int,
        proteinGoalG: Int,
        carbsGoalG: Int,
        fatGoalG: Int,
        fiberGoalG: Int,
        dietaryTags: List<String>,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(
                userId = currentUserId,
                calorieGoal = calorieGoal,
                proteinGoalG = proteinGoalG,
                carbsGoalG = carbsGoalG,
                fatGoalG = fatGoalG,
                fiberGoalG = fiberGoalG,
                dietaryTags = dietaryTags
            )
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "Nutrition goals saved."
                onComplete()
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to save goals."
            }
        }
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch {
            val currentGoal = (hydrationState.value as? DataUiState.Success)?.data?.goalMl?.toInt() ?: 2500
            val result = repository.adjustHydration(
                userId = currentUserId,
                deltaMl = deltaMl,
                fallbackGoalMl = currentGoal
            )
            result.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to update water intake."
            }
        }
    }

    fun saveWaterGoal(goalMl: Int, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveHydrationGoal(
                userId = currentUserId,
                goalMl = goalMl
            )
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessage.value = "Daily water goal updated."
                onComplete()
            }.onFailure { error ->
                _snackbarMessage.value = error.localizedMessage ?: "Failed to update water goal."
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }
}
