package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.core.configureAppCheck
import com.example.data.FoodScan
import com.example.data.NutriScanAiService
import com.example.data.NutritionRepository
import com.example.data.ScanMode
import com.example.ui.NutriScanViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.MealDetailSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.NutriScanTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class AppDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Today", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    SCAN("Scan", Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt, "nav_scan"),
    JOURNAL("Journal", Icons.Rounded.Book, Icons.Outlined.Book, "nav_journal"),
    PROFILE("Goals", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_profile")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NutriScanTheme {
                NutriScanRoot()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun NutriScanRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener drives navigation cleanly */ })
    } else {
        key(user.uid) {
            AuthenticatedNutriScanApp(
                currentUserId = user.uid,
                userName = user.displayName,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedNutriScanApp(
    currentUserId: String,
    userName: String?,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NutriScanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NutriScanViewModel(
                    repository = NutritionRepository(db),
                    aiService = NutriScanAiService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val scansState by viewModel.scansState.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val hydrationState by viewModel.hydrationState.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var preferredScanMode by remember { mutableStateOf(ScanMode.MEAL_PHOTO) }
    var selectedScan by remember { mutableStateOf<FoodScan?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val message = snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    BackHandler(enabled = currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        AppDestination.entries.forEach { destination ->
                            val selected = destination == currentDestination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.label
                                    )
                                },
                                label = { Text(destination.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppDestination.entries.forEach { destination ->
                            val selected = destination == currentDestination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.label
                                    )
                                },
                                label = { Text(destination.label) },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentDestination,
                        label = "main_tab_crossfade"
                    ) { destination ->
                        when (destination) {
                            AppDestination.HOME -> HomeScreen(
                                scansState = scansState,
                                profileState = profileState,
                                hydrationState = hydrationState,
                                userDisplayName = userName,
                                isSaving = isSaving,
                                onSaveGoals = { calorieGoal, proteinGoalG, carbsGoalG, fatGoalG, fiberGoalG, dietaryTags, onComplete ->
                                    viewModel.saveProfileGoals(
                                        calorieGoal = calorieGoal,
                                        proteinGoalG = proteinGoalG,
                                        carbsGoalG = carbsGoalG,
                                        fatGoalG = fatGoalG,
                                        fiberGoalG = fiberGoalG,
                                        dietaryTags = dietaryTags,
                                        onComplete = onComplete
                                    )
                                },
                                onAddWater = viewModel::addWater,
                                onSaveWaterGoal = { goalMl, onComplete ->
                                    viewModel.saveWaterGoal(goalMl, onComplete)
                                },
                                onLaunchScan = { mode ->
                                    preferredScanMode = mode
                                    currentDestination = AppDestination.SCAN
                                },
                                onOpenJournal = { currentDestination = AppDestination.JOURNAL },
                                onScanClick = { selectedScan = it }
                            )

                            AppDestination.SCAN -> ScanScreen(
                                initialMode = preferredScanMode,
                                analysisState = analysisState,
                                isSaving = isSaving,
                                onAnalyzeBitmap = viewModel::analyzeBitmap,
                                onAnalyzeText = viewModel::analyzeText,
                                onRetryAnalysis = viewModel::retryLastAnalysis,
                                onClearAnalysis = viewModel::clearAnalysis,
                                onLogMeal = { draft, mealType, servings ->
                                    viewModel.logAnalyzedMeal(
                                        draft = draft,
                                        mealType = mealType,
                                        servings = servings,
                                        onSaved = { currentDestination = AppDestination.HOME }
                                    )
                                }
                            )

                            AppDestination.JOURNAL -> JournalScreen(
                                scansState = scansState,
                                profileState = profileState,
                                syncStatus = syncStatus,
                                onScanClick = { selectedScan = it },
                                onStartScan = {
                                    preferredScanMode = ScanMode.MEAL_PHOTO
                                    currentDestination = AppDestination.SCAN
                                },
                                onRetrySync = viewModel::retryScansSync
                            )

                            AppDestination.PROFILE -> ProfileScreen(
                                profileState = profileState,
                                userName = userName,
                                userEmail = userEmail,
                                isSaving = isSaving,
                                onSaveGoals = viewModel::saveProfileGoals,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedScan?.let { scan ->
        MealDetailSheet(
            scan = scan,
            isSaving = isSaving,
            onSave = { name, mealType, servings ->
                viewModel.updateScan(
                    scanId = scan.id,
                    foodName = name,
                    mealType = mealType,
                    servings = servings,
                    dateKey = scan.dateKey,
                    onComplete = { selectedScan = null }
                )
            },
            onRelogToday = {
                viewModel.relogScanToday(
                    scan = scan,
                    onComplete = { selectedScan = null }
                )
            },
            onDelete = {
                viewModel.deleteScan(
                    scanId = scan.id,
                    onComplete = { selectedScan = null }
                )
            },
            onDismiss = { selectedScan = null }
        )
    }
}
