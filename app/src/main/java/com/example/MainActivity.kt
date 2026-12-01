package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.LocalComplaintRepository
import com.example.data.local.LocalPreferencesRepository
import com.example.data.local.PengaduanDatabase
import com.example.data.remote.AppsScriptApiService
import com.example.ui.components.SegmentedTabSwitch
import com.example.ui.components.SigapBrandHeader
import com.example.ui.screens.ComplaintDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ReportFormScreen
import com.example.ui.theme.PengaduanTheme
import com.example.ui.viewmodel.ComplaintDetailViewModel
import com.example.ui.viewmodel.ComplaintsViewModel

const val ROUTE_MAIN = "main"
const val ROUTE_DETAIL = "detail/{complaintId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PengaduanTheme {
                PengaduanAppShell()
            }
        }
    }
}

@Composable
fun PengaduanAppShell() {
    val apiService = remember { AppsScriptApiService() }

    val mainViewModel: ComplaintsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dao = PengaduanDatabase.getInstance(app).complaintDao()
                ComplaintsViewModel(
                    complaintRepository = LocalComplaintRepository(app, dao, apiService),
                    preferencesRepository = LocalPreferencesRepository(app)
                )
            }
        }
    )

    val preferences by mainViewModel.userPreferences.collectAsStateWithLifecycle()
    val summaryStats by mainViewModel.summaryStats.collectAsStateWithLifecycle()
    val chartStats by mainViewModel.chartStats.collectAsStateWithLifecycle()
    val filteredComplaintsState by mainViewModel.filteredComplaints.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by mainViewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedStatus by mainViewModel.selectedStatusFilter.collectAsStateWithLifecycle()
    val selectedSeverity by mainViewModel.selectedSeverityFilter.collectAsStateWithLifecycle()
    val actionMessage by mainViewModel.actionMessage.collectAsStateWithLifecycle()
    val isSubmitting by mainViewModel.isSubmitting.collectAsStateWithLifecycle()
    val isSyncing by mainViewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncError by mainViewModel.lastSyncError.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(actionMessage.orEmpty())
            mainViewModel.clearActionMessage()
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_MAIN
    ) {
        composable(ROUTE_MAIN) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SigapBrandHeader()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        SegmentedTabSwitch(
                            selectedTabIndex = selectedTabIndex,
                            reportCount = summaryStats.total,
                            onSelectTab = { index ->
                                selectedTabIndex = index
                                if (index == 1) {
                                    mainViewModel.refreshFromServer()
                                }
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (selectedTabIndex == 0) {
                            val preAllocatedId = remember(summaryStats.total) {
                                mainViewModel.allocateReportId()
                            }
                            ReportFormScreen(
                                preAllocatedId = preAllocatedId,
                                preferences = preferences,
                                isSubmitting = isSubmitting,
                                onSubmit = { reportId, category, damageType, severity, roadName, district, lat, lng, accuracy, length, desc, photoName, repName, repPhone ->
                                    mainViewModel.submitNewComplaint(
                                        preAllocatedId = reportId,
                                        category = category,
                                        damageType = damageType,
                                        severity = severity,
                                        roadName = roadName,
                                        district = district,
                                        lat = lat,
                                        lng = lng,
                                        accuracyMeters = accuracy,
                                        estimatedLength = length,
                                        description = desc,
                                        localPhotoName = photoName,
                                        reporterName = repName,
                                        reporterPhone = repPhone,
                                        onSuccess = { createdId ->
                                            selectedTabIndex = 1
                                            navController.navigate("detail/$createdId")
                                        }
                                    )
                                }
                            )
                        } else {
                            HistoryScreen(
                                stats = summaryStats,
                                chartStats = chartStats,
                                complaintsState = filteredComplaintsState,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                selectedStatus = selectedStatus,
                                selectedSeverity = selectedSeverity,
                                isSyncing = isSyncing,
                                lastSyncError = lastSyncError,
                                onSearchQueryChange = mainViewModel::updateSearchQuery,
                                onSelectCategory = mainViewModel::selectCategory,
                                onSelectStatus = mainViewModel::selectStatusFilter,
                                onSelectSeverity = mainViewModel::selectSeverityFilter,
                                onClearAllFilters = mainViewModel::clearAllFilters,
                                onRefreshServer = mainViewModel::refreshFromServer,
                                onRetryPendingUploads = mainViewModel::retryPendingUploads,
                                onSwitchToForm = { selectedTabIndex = 0 },
                                onComplaintClick = { id -> navController.navigate("detail/$id") }
                            )
                        }
                    }
                }
            }
        }

        composable(
            route = ROUTE_DETAIL,
            arguments = listOf(navArgument("complaintId") { type = NavType.StringType })
        ) { backStackEntry ->
            val complaintId = backStackEntry.arguments?.getString("complaintId").orEmpty()
            val detailViewModel: ComplaintDetailViewModel = viewModel(
                key = complaintId,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dao = PengaduanDatabase.getInstance(app).complaintDao()
                        ComplaintDetailViewModel(
                            complaintRepository = LocalComplaintRepository(app, dao, apiService),
                            complaintId = complaintId
                        )
                    }
                }
            )
            val complaintState by detailViewModel.complaintState.collectAsStateWithLifecycle()
            val detailIsBusy by detailViewModel.isBusy.collectAsStateWithLifecycle()
            val detailFeedback by detailViewModel.feedbackMessage.collectAsStateWithLifecycle()

            ComplaintDetailScreen(
                complaintState = complaintState,
                isBusy = detailIsBusy,
                feedbackMessage = detailFeedback,
                onClearFeedback = detailViewModel::clearFeedback,
                onNavigateBack = { navController.popBackStack() },
                onRetrySync = detailViewModel::retrySyncToServer,
                onDeleteLocalDraft = {
                    detailViewModel.deleteLocalDraft {
                        navController.popBackStack()
                    }
                }
            )
        }
    }
}
