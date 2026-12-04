package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutGoogleAndFirebase
import com.example.data.FirestoreUserRepository
import com.example.localization.LanguagePreferencesStore
import com.example.model.AlertSeverity
import com.example.model.AppRoute
import com.example.model.ExpenseApprovalStatus
import com.example.model.NavGraphRoutes
import com.example.model.RegistrationStatus
import com.example.notifications.MasjidNotificationHelper
import com.example.reports.ExportHistoryStore
import com.example.ui.components.ResponsiveAppScaffold
import com.example.ui.screens.*
import com.example.ui.theme.MasjidConnectTheme
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MasjidConnectApp()
        }
    }
}

@Composable
fun MasjidConnectApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }

    val viewModel: MainViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repo = runCatching { FirestoreUserRepository(app.applicationContext) }.getOrNull()
                val langStore = LanguagePreferencesStore(app.applicationContext)
                val historyStore = ExportHistoryStore(app.applicationContext)
                MainViewModel(
                    firestoreRepo = repo,
                    languageStore = langStore,
                    exportHistoryStore = historyStore
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val firebaseAuth = remember { runCatching { Firebase.auth }.getOrNull() }
    val firebaseUser by remember(firebaseAuth) {
        firebaseAuth?.authStateFlow() ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)

    val snackbarHostState = remember { SnackbarHostState() }
    val rootNavController = rememberNavController()

    // Silent Credential Manager check on cold start when signed out
    LaunchedEffect(firebaseAuth, credentialManager) {
        if (firebaseAuth != null && firebaseAuth.currentUser == null && credentialManager != null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { user ->
                    viewModel.onGoogleUserAuthenticated(
                        uid = user.uid,
                        displayName = user.displayName,
                        email = user.email
                    )
                },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    // Sync Firebase Auth state into MainViewModel
    LaunchedEffect(firebaseUser) {
        val fbUser = firebaseUser
        if (fbUser != null) {
            viewModel.onGoogleUserAuthenticated(
                uid = fbUser.uid,
                displayName = fbUser.displayName,
                email = fbUser.email
            )
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Keep top-level NavHost synchronized with authentication status
    val isAuthenticated = state.currentUser != null
    val currentRootBackStack by rootNavController.currentBackStackEntryAsState()
    LaunchedEffect(isAuthenticated, currentRootBackStack) {
        val currentDestination = currentRootBackStack?.destination?.route ?: return@LaunchedEffect
        if (isAuthenticated && currentDestination != NavGraphRoutes.MAIN_DASHBOARD) {
            rootNavController.navigate(NavGraphRoutes.MAIN_DASHBOARD) {
                popUpTo(rootNavController.graph.findStartDestination().id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        } else if (!isAuthenticated && currentDestination == NavGraphRoutes.MAIN_DASHBOARD) {
            rootNavController.navigate(NavGraphRoutes.LOGIN) {
                popUpTo(rootNavController.graph.findStartDestination().id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        }
    }

    MasjidConnectTheme(
        language = state.language,
        darkTheme = state.isDarkTheme
    ) {
        NavHost(
            navController = rootNavController,
            startDestination = NavGraphRoutes.LOGIN
        ) {
            composable(NavGraphRoutes.LOGIN) {
                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { padding ->
                    LoginScreen(
                        selectedLanguage = state.language,
                        isDarkTheme = state.isDarkTheme,
                        onSelectLanguage = viewModel::setLanguage,
                        onToggleDarkTheme = viewModel::toggleDarkTheme,
                        onLoginWithCredentials = viewModel::loginWithCredentials,
                        onForgotPassword = viewModel::requestPasswordReset,
                        onGoogleAuthSuccess = { fbUser ->
                            viewModel.onGoogleUserAuthenticated(
                                uid = fbUser.uid,
                                displayName = fbUser.displayName,
                                email = fbUser.email
                            )
                        },
                        onQuickLogin = viewModel::loginAsDemoUser,
                        onNavigateToRegistration = {
                            rootNavController.navigate(NavGraphRoutes.REGISTRATION) {
                                launchSingleTop = true
                            }
                        },
                        modifier = Modifier.padding(padding)
                    )
                }
            }

            composable(NavGraphRoutes.REGISTRATION) {
                RegistrationScreen(
                    selectedLanguage = state.language,
                    onToggleEnglishArabic = viewModel::toggleEnglishArabic,
                    onNavigateBack = { rootNavController.popBackStack() },
                    onSubmitRegistration = { email, name, address, stateName, district, city, pin, lat, lng, year, imam, phone, chair, treas, comm, area, cap, floors, wudu, toilets, elec, water, cond, doc, openBal, country, branchType ->
                        viewModel.registerMasjidFromOnboarding(
                            applicantEmail = email,
                            name = name,
                            address = address,
                            stateName = stateName,
                            district = district,
                            city = city,
                            pinCode = pin,
                            lat = lat,
                            lng = lng,
                            estYear = year,
                            imamName = imam,
                            imamPhone = phone,
                            chairmanName = chair,
                            treasurerName = treas,
                            committeeCount = comm,
                            landAreaSqFt = area,
                            hallCapacity = cap,
                            floors = floors,
                            hasWudu = wudu,
                            hasToilets = toilets,
                            hasElectricity = elec,
                            hasWater = water,
                            condition = cond,
                            regDocRef = doc,
                            openingBalance = openBal,
                            country = country,
                            branchType = branchType
                        )
                    }
                )
            }

            composable(NavGraphRoutes.MAIN_DASHBOARD) {
                val activeUser = state.currentUser
                if (activeUser != null) {
                    val sessionKey = state.firebaseUid ?: activeUser.id
                    key(sessionKey) {
                        MainDashboardGraph(
                            viewModel = viewModel,
                            snackbarHostState = snackbarHostState,
                            onLogout = {
                                viewModel.cancelCloudListenersBeforeSignOut()
                                if (credentialManager != null) {
                                    signOutGoogleAndFirebase(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = { viewModel.logout() }
                                    )
                                } else {
                                    viewModel.logout()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainDashboardGraph(
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser = state.currentUser ?: return
    val activeBranch = state.masjids.firstOrNull { it.masjidId == state.selectedBranchId }
        ?: state.masjids.firstOrNull()
        ?: return

    val dashboardNavController = rememberNavController()
    val backStackEntry by dashboardNavController.currentBackStackEntryAsState()
    val activeRoute = AppRoute.entries.firstOrNull {
        it.route == backStackEntry?.destination?.route
    } ?: AppRoute.HOME

    fun navigateDashboard(route: AppRoute) {
        viewModel.navigateTo(route)
        dashboardNavController.navigate(route.route) {
            popUpTo(dashboardNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val context = LocalContext.current
    val pendingRegsCount = state.masjids.count { it.status == RegistrationStatus.PENDING_HQ }
    val pendingExpsCount = state.expenses.count {
        it.approvalStatus == ExpenseApprovalStatus.PENDING_COMMITTEE &&
            (currentUser.role.canViewAllBranches || it.masjidId == activeBranch.masjidId)
    }
    val activeAlerts = remember(state.alerts) { state.alerts.filter { !it.isDismissed } }
    val topAlertTitle = activeAlerts.firstOrNull()?.title

    val dispatchedRuleKeys = remember { mutableSetOf<String>() }
    LaunchedEffect(state.alerts, state.osNotificationsEnabled) {
        if (!state.osNotificationsEnabled) return@LaunchedEffect
        val newlyTriggered = state.alerts.filter {
            !it.isDismissed &&
                !it.isRead &&
                (it.severity == AlertSeverity.CRITICAL || it.severity == AlertSeverity.WARNING) &&
                !dispatchedRuleKeys.contains(it.ruleKey)
        }
        if (newlyTriggered.isNotEmpty() && MasjidNotificationHelper.hasNotificationPermission(context)) {
            MasjidNotificationHelper.dispatchAlertBatch(context, newlyTriggered, maxCount = 3)
            newlyTriggered.forEach { dispatchedRuleKeys.add(it.ruleKey) }
        }
    }

    ResponsiveAppScaffold(
        user = currentUser,
        currentRoute = activeRoute,
        selectedLanguage = state.language,
        isDarkTheme = state.isDarkTheme,
        pendingRegistrationsCount = pendingRegsCount,
        pendingExpensesCount = pendingExpsCount,
        unreadAlertCount = state.unreadAlertCount,
        onSelectLanguage = viewModel::setLanguage,
        onToggleEnglishArabic = viewModel::toggleEnglishArabic,
        onToggleDarkTheme = viewModel::toggleDarkTheme,
        onNavigate = ::navigateDashboard,
        onOpenNotifications = { navigateDashboard(AppRoute.NOTIFICATIONS) },
        onOpenSettings = { navigateDashboard(AppRoute.SETTINGS) },
        onLogout = onLogout,
        snackbarHostState = snackbarHostState
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = dashboardNavController,
                startDestination = AppRoute.HOME.route
            ) {
                composable(AppRoute.HOME.route) {
                    if (currentUser.role.canViewAllBranches) {
                        HqDashboardScreen(
                            user = currentUser,
                            masjids = state.masjids,
                            incomes = state.incomes,
                            expenses = state.expenses,
                            photoSubmissions = state.photoSubmissions,
                            auditLogs = state.auditLogs,
                            selectedMonth = state.selectedMonth,
                            stateFilter = state.hqStateFilter,
                            statusFilter = state.hqStatusFilter,
                            onSelectMonth = viewModel::selectMonth,
                            onSelectStateFilter = viewModel::setHqStateFilter,
                            onSelectStatusFilter = viewModel::setHqStatusFilter,
                            onApproveMasjid = viewModel::updateMasjidRegistrationStatus,
                            onSelectBranchForDrilldown = viewModel::selectBranch,
                            onNavigate = ::navigateDashboard,
                            activeAlertsCount = activeAlerts.size,
                            criticalAlertsCount = state.criticalAlertCount,
                            topAlertTitle = topAlertTitle
                        )
                    } else {
                        BranchDashboardScreen(
                            user = currentUser,
                            masjid = activeBranch,
                            allMasjids = state.masjids,
                            incomes = state.incomes,
                            expenses = state.expenses,
                            photoSubmission = state.photoSubmissions.firstOrNull {
                                it.masjidId == activeBranch.masjidId && it.monthKey == state.selectedMonth
                            },
                            circulars = state.circulars,
                            selectedMonth = state.selectedMonth,
                            onSelectBranch = viewModel::selectBranch,
                            onNavigate = ::navigateDashboard,
                            activeAlertsCount = activeAlerts.size,
                            criticalAlertsCount = state.criticalAlertCount,
                            topAlertTitle = topAlertTitle
                        )
                    }
                }

                composable(AppRoute.MY_MASJID.route) {
                    MasjidRegistrationScreen(
                        user = currentUser,
                        masjids = state.masjids,
                        selectedBranchId = activeBranch.masjidId,
                        onSelectBranch = viewModel::selectBranch,
                        onApproveMasjid = viewModel::updateMasjidRegistrationStatus,
                        onRegisterNewMasjid = viewModel::registerNewMasjid,
                        onOpenLocator = { navigateDashboard(AppRoute.LOCATOR) }
                    )
                }

                composable(AppRoute.LOCATOR.route) {
                    MasjidLocatorScreen(
                        masjids = state.masjids,
                        selectedBranchId = activeBranch.masjidId,
                        onSelectBranch = viewModel::selectBranch,
                        onOpenDirectory = { navigateDashboard(AppRoute.MY_MASJID) }
                    )
                }

                composable(AppRoute.ACCOUNTS.route) {
                    AccountingScreen(
                        user = currentUser,
                        masjid = activeBranch,
                        allMasjids = state.masjids,
                        incomes = state.incomes,
                        expenses = state.expenses,
                        selectedMonth = state.selectedMonth,
                        onSelectBranch = viewModel::selectBranch,
                        onSelectMonth = viewModel::selectMonth,
                        onAddIncome = viewModel::addIncomeEntry,
                        onAddExpense = viewModel::addExpenseEntry,
                        onReviewExpense = viewModel::reviewExpense,
                        onOpenChartsDashboard = { navigateDashboard(AppRoute.FINANCE_DASHBOARD) }
                    )
                }

                composable(AppRoute.FINANCE_DASHBOARD.route) {
                    FinancialDashboardScreen(
                        user = currentUser,
                        masjid = activeBranch,
                        allMasjids = state.masjids,
                        incomes = state.incomes,
                        expenses = state.expenses,
                        selectedMonth = state.selectedMonth,
                        isExporting = state.isExportingReport,
                        onSelectBranch = viewModel::selectBranch,
                        onSelectMonth = viewModel::selectMonth,
                        onAddIncome = viewModel::addIncomeEntry,
                        onAddExpense = viewModel::addExpenseEntry,
                        onOpenFullCashbook = { navigateDashboard(AppRoute.ACCOUNTS) },
                        onExportPdf = { ctx, consolidated -> viewModel.exportReport(ctx, "PDF", consolidated) },
                        onExportXlsx = { ctx, consolidated -> viewModel.exportReport(ctx, "XLSX", consolidated) },
                        onOpenExportCenter = { navigateDashboard(AppRoute.REPORTS) }
                    )
                }

                composable(AppRoute.PHOTOS.route) {
                    PhotoInspectionScreen(
                        user = currentUser,
                        masjid = activeBranch,
                        allMasjids = state.masjids,
                        photoSubmissions = state.photoSubmissions,
                        selectedMonth = state.selectedMonth,
                        isUploadingPhoto = state.isUploadingPhoto,
                        uploadingSlotLabel = state.uploadingSlotLabel,
                        isCloudConnected = !state.firebaseUid.isNullOrBlank(),
                        onSelectBranch = viewModel::selectBranch,
                        onSelectMonth = viewModel::selectMonth,
                        onUploadPhoto = { masjidId, monthKey, slot, uri, gps, description, capturedAt ->
                            viewModel.uploadMonthlyPhoto(
                                masjidId = masjidId,
                                monthKey = monthKey,
                                slot = slot,
                                localUriString = uri,
                                gpsNote = gps,
                                description = description,
                                capturedAtOverride = capturedAt
                            )
                        },
                        onReviewSubmission = viewModel::reviewPhotoSubmission
                    )
                }

                composable(AppRoute.REPORTS.route) {
                    ReportsScreen(
                        user = currentUser,
                        masjid = activeBranch,
                        allMasjids = state.masjids,
                        incomes = state.incomes,
                        expenses = state.expenses,
                        selectedMonth = state.selectedMonth,
                        lastExported = state.lastExportedReport,
                        exportHistory = state.exportHistory,
                        isExporting = state.isExportingReport,
                        onSelectBranch = viewModel::selectBranch,
                        onSelectMonth = viewModel::selectMonth,
                        onGeneratePdf = { ctx, consolidated -> viewModel.exportReport(ctx, "PDF", consolidated) },
                        onGenerateXlsx = { ctx, consolidated -> viewModel.exportReport(ctx, "XLSX", consolidated) },
                        onGenerateCsv = { ctx, consolidated -> viewModel.exportReport(ctx, "CSV", consolidated) },
                        onSaveReportToUri = { ctx, src, dest -> viewModel.saveExportedReportToUri(ctx, src, dest) },
                        onPrepareExportLogAction = { ctx, log, cb -> viewModel.prepareExportLogAction(ctx, log, cb) },
                        onRedownloadExportLog = { ctx, log, dest -> viewModel.redownloadExportLog(ctx, log, dest) }
                    )
                }

                composable(AppRoute.NOTIFICATIONS.route) {
                    NotificationsScreen(
                        user = currentUser,
                        masjid = activeBranch,
                        allMasjids = state.masjids,
                        expenses = state.expenses,
                        selectedMonth = state.selectedMonth,
                        alerts = state.alerts,
                        thresholdRules = state.thresholdRules,
                        paymentObligations = state.paymentObligations,
                        osNotificationsEnabled = state.osNotificationsEnabled,
                        onToggleOsNotifications = viewModel::setOsNotificationsEnabled,
                        onPushToOsTray = viewModel::pushActiveAlertsToOsTray,
                        onMarkAlertRead = viewModel::markAlertRead,
                        onMarkAllRead = viewModel::markAllAlertsRead,
                        onDismissAlert = viewModel::dismissAlert,
                        onNavigateToRoute = ::navigateDashboard,
                        onSaveThreshold = { mId, limit, warnRatio, incPending, enabled ->
                            viewModel.saveExpenseThreshold(
                                masjidId = mId,
                                monthlyLimitInr = limit,
                                warningRatio = warnRatio,
                                includePendingBills = incPending,
                                isEnabled = enabled
                            )
                        },
                        onAddPaymentObligation = { mId, title, cat, vendor, amt, due, lead, crit, notes ->
                            viewModel.addPaymentObligation(
                                masjidId = mId,
                                title = title,
                                category = cat,
                                vendorOrPayee = vendor,
                                amountInr = amt,
                                dueDate = due,
                                reminderDaysBefore = lead,
                                isCritical = crit,
                                notes = notes
                            )
                        },
                        onMarkPaymentPaid = { id -> viewModel.markPaymentObligationPaid(id) },
                        onIssueCustomAlert = { mId, title, msg, sev, cat, route ->
                            viewModel.issueCustomAdminAlert(
                                masjidId = mId,
                                title = title,
                                message = msg,
                                severity = sev,
                                category = cat,
                                targetRoute = route
                            )
                        }
                    )
                }

                composable(AppRoute.SETTINGS.route) {
                    SettingsScreen(
                        user = currentUser,
                        selectedLanguage = state.language,
                        isDarkTheme = state.isDarkTheme,
                        auditLogs = state.auditLogs,
                        onSelectLanguage = viewModel::setLanguage,
                        onToggleDarkTheme = viewModel::toggleDarkTheme,
                        onLogout = onLogout
                    )
                }
            }
        }
    }
}
