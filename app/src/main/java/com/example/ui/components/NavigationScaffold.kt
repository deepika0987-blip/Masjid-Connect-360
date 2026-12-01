package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SampleDataRepository
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.model.AppRoute
import com.example.model.DemoUser
import com.example.model.PlatformModuleInfo
import com.example.model.UserRole
import com.example.ui.theme.*
import kotlinx.coroutines.launch

private data class DrawerNavItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val testTag: String
)

private data class NavTabItem(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResponsiveAppScaffold(
    user: DemoUser,
    currentRoute: AppRoute,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    pendingRegistrationsCount: Int,
    pendingExpensesCount: Int,
    unreadAlertCount: Int = 0,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleEnglishArabic: () -> Unit = { onSelectLanguage(selectedLanguage.toggledEnglishArabic()) },
    onToggleDarkTheme: (Boolean) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable (PaddingValues) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showModulesSheet by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }

    val navItems = listOf(
        NavTabItem(AppRoute.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavTabItem(AppRoute.MY_MASJID, strings.navMyMasjid, Icons.Filled.Mosque, Icons.Outlined.Mosque, "nav_masjid"),
        NavTabItem(AppRoute.ACCOUNTS, strings.navAccounts, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_accounts"),
        NavTabItem(AppRoute.PHOTOS, strings.navPhotos, Icons.Filled.PhotoCamera, Icons.Outlined.PhotoCamera, "nav_photos"),
        NavTabItem(AppRoute.REPORTS, strings.navReports, Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_reports")
    )

    val drawerItems = remember(user, strings, pendingRegistrationsCount, pendingExpensesCount, unreadAlertCount) {
        if (user.role.canViewAllBranches) {
            // HQ, Regional, District, Inspector, Mufti, Auditor links
            buildList {
                add(
                    DrawerNavItem(
                        route = AppRoute.HOME,
                        label = strings.hqDashboard,
                        icon = Icons.Default.Dashboard,
                        testTag = "drawer_hq_home"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.MY_MASJID,
                        label = strings.masjidProfile,
                        icon = Icons.Default.Mosque,
                        badgeCount = if (user.role.canApproveRegistrations) pendingRegistrationsCount else 0,
                        testTag = "drawer_hq_masjids"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.LOCATOR,
                        label = strings.masjidLocatorTitle,
                        icon = Icons.Default.TravelExplore,
                        testTag = "drawer_hq_locator"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.PHOTOS,
                        label = strings.monthlyPhotoInspection,
                        icon = Icons.Default.PhotoCamera,
                        testTag = "drawer_hq_photos"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.ACCOUNTS,
                        label = strings.accountingTitle,
                        icon = Icons.Default.AccountBalanceWallet,
                        badgeCount = if (user.role.canApproveAccounts) pendingExpensesCount else 0,
                        testTag = "drawer_hq_accounts"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.FINANCE_DASHBOARD,
                        label = strings.financialDashboardTitle,
                        icon = Icons.Default.BarChart,
                        testTag = "drawer_hq_finance_charts"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.NOTIFICATIONS,
                        label = strings.notificationsCenterTitle,
                        icon = Icons.Default.NotificationsActive,
                        badgeCount = unreadAlertCount,
                        testTag = "drawer_hq_alerts"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.REPORTS,
                        label = strings.navReports,
                        icon = Icons.Default.Assessment,
                        testTag = "drawer_hq_reports"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.SETTINGS,
                        label = strings.settingsTitle,
                        icon = Icons.Default.AdminPanelSettings,
                        testTag = "drawer_hq_settings"
                    )
                )
            }
        } else {
            // Masjid Branch links (Imam, Chairman, Treasurer, Committee Member)
            buildList {
                add(
                    DrawerNavItem(
                        route = AppRoute.HOME,
                        label = strings.branchDashboard,
                        icon = Icons.Default.Home,
                        testTag = "drawer_branch_home"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.MY_MASJID,
                        label = strings.navMyMasjid,
                        icon = Icons.Default.Mosque,
                        testTag = "drawer_branch_masjid"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.LOCATOR,
                        label = strings.masjidLocatorTitle,
                        icon = Icons.Default.TravelExplore,
                        testTag = "drawer_branch_locator"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.ACCOUNTS,
                        label = strings.accountingTitle,
                        icon = Icons.Default.AccountBalanceWallet,
                        badgeCount = if (user.role.canApproveAccounts) pendingExpensesCount else 0,
                        testTag = "drawer_branch_accounts"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.FINANCE_DASHBOARD,
                        label = strings.financialDashboardTitle,
                        icon = Icons.Default.BarChart,
                        testTag = "drawer_branch_finance_charts"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.NOTIFICATIONS,
                        label = strings.notificationsCenterTitle,
                        icon = Icons.Default.NotificationsActive,
                        badgeCount = unreadAlertCount,
                        testTag = "drawer_branch_alerts"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.PHOTOS,
                        label = strings.monthlyPhotoInspection,
                        icon = Icons.Default.PhotoCamera,
                        testTag = "drawer_branch_photos"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.REPORTS,
                        label = strings.navReports,
                        icon = Icons.Default.PictureAsPdf,
                        testTag = "drawer_branch_reports"
                    )
                )
                add(
                    DrawerNavItem(
                        route = AppRoute.SETTINGS,
                        label = strings.settingsTitle,
                        icon = Icons.Default.Settings,
                        testTag = "drawer_branch_settings"
                    )
                )
            }
        }
    }

    val drawerSheetContent: @Composable (isPermanent: Boolean) -> Unit = { isPermanent ->
        DrawerSheetBody(
            user = user,
            currentRoute = currentRoute,
            drawerItems = drawerItems,
            selectedLanguage = selectedLanguage,
            isDarkTheme = isDarkTheme,
            onSelectLanguage = onSelectLanguage,
            onToggleDarkTheme = onToggleDarkTheme,
            onSelectRoute = { route ->
                onNavigate(route)
                if (!isPermanent) {
                    scope.launch { drawerState.close() }
                }
            },
            onOpenAllModules = {
                if (!isPermanent) {
                    scope.launch { drawerState.close() }
                }
                showModulesSheet = true
            },
            onLogout = {
                if (!isPermanent) {
                    scope.launch { drawerState.close() }
                }
                onLogout()
            }
        )
    }

    val scaffoldBody: @Composable (showMenuButton: Boolean) -> Unit = { showMenuButton ->
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (showMenuButton) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("drawer_menu_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = strings.openMenu)
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${user.role.title} • ${user.assignedMasjidId ?: user.district}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Emerald800,
                        titleContentColor = PureWhite,
                        navigationIconContentColor = PureWhite,
                        actionIconContentColor = PureWhite
                    ),
                    actions = {
                        TopBarLanguageToggleButton(
                            selectedLanguage = selectedLanguage,
                            onToggleEnglishArabic = onToggleEnglishArabic,
                            testTag = "topbar_en_ar_toggle"
                        )
                        Box {
                            IconButton(
                                onClick = { showLanguageMenu = true },
                                modifier = Modifier.testTag("topbar_language_button")
                            ) {
                                Icon(Icons.Default.Translate, contentDescription = strings.selectLanguage)
                            }
                            DropdownMenu(
                                expanded = showLanguageMenu,
                                onDismissRequest = { showLanguageMenu = false }
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = lang.nativeName,
                                                    fontWeight = if (lang == selectedLanguage) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (lang.englishName != lang.nativeName) {
                                                    Text(
                                                        text = "(${lang.englishName})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (lang.isRtl) {
                                                    Text(
                                                        text = "RTL",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Gold600
                                                    )
                                                }
                                            }
                                        },
                                        leadingIcon = {
                                            if (lang == selectedLanguage) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = Emerald800)
                                            }
                                        },
                                        onClick = {
                                            onSelectLanguage(lang)
                                            showLanguageMenu = false
                                        },
                                        modifier = Modifier.testTag("topbar_lang_${lang.code}")
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("topbar_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadAlertCount > 0) {
                                        Badge(containerColor = StatusRejected, contentColor = PureWhite) {
                                            Text(if (unreadAlertCount > 9) "9+" else "$unreadAlertCount")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = strings.notificationsCenterTitle
                                )
                            }
                        }
                        IconButton(
                            onClick = { onNavigate(AppRoute.LOCATOR) },
                            modifier = Modifier.testTag("topbar_locator_button")
                        ) {
                            Icon(Icons.Default.TravelExplore, contentDescription = strings.masjidLocatorTitle)
                        }
                        IconButton(
                            onClick = { showModulesSheet = true },
                            modifier = Modifier.testTag("all_modules_button")
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = strings.allModulesTitle)
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle)
                        }
                    }
                )
            },
            bottomBar = {
                if (showMenuButton) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onNavigate(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            content(innerPadding)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val usePermanentDrawer = maxWidth >= 840.dp

        if (usePermanentDrawer) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(300.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        drawerSheetContent(true)
                    }
                }
            ) {
                scaffoldBody(false)
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.widthIn(max = 320.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        drawerSheetContent(false)
                    }
                }
            ) {
                scaffoldBody(true)
            }
        }
    }

    if (showModulesSheet) {
        ModalBottomSheet(onDismissRequest = { showModulesSheet = false }) {
            val allowedModules = SampleDataRepository.allPlatformModules.filter { mod ->
                mod.restrictedToRoles == null || mod.restrictedToRoles.contains(user.role)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.allModulesTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Showing modules authorized for ${user.role.title}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allowedModules) { mod ->
                        ModuleSheetItem(
                            module = mod,
                            onClick = {
                                if (mod.targetRoute != null) {
                                    onNavigate(mod.targetRoute)
                                    showModulesSheet = false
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
private fun DrawerSheetBody(
    user: DemoUser,
    currentRoute: AppRoute,
    drawerItems: List<DrawerNavItem>,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectRoute: (AppRoute) -> Unit,
    onOpenAllModules: () -> Unit,
    onLogout: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Branded Emerald & Gold Drawer Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Emerald900, Emerald800, Emerald700)))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Gold500.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Gold300.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = user.role.hierarchyLevel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold300,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (user.role.isReadOnly) {
                        Surface(
                            color = PureWhite.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Read-Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                )
                Text(
                    text = user.role.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Gold300
                )
                Text(
                    text = user.assignedMasjidId?.let { "Branch: $it (${user.district})" } ?: "Jurisdiction: ${user.district}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Emerald100
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Role-specific section heading
        Text(
            text = if (user.role.canViewAllBranches) strings.hqDrawerSection else strings.branchDrawerSection,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        )

        drawerItems.forEach { item ->
            NavigationDrawerItem(
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                selected = currentRoute == item.route,
                onClick = { onSelectRoute(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                badge = if (item.badgeCount > 0) {
                    {
                        Badge(containerColor = Gold500, contentColor = Emerald900) {
                            Text("${item.badgeCount}")
                        }
                    }
                } else null,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .testTag(item.testTag)
            )
        }

        // Restricted Religious Review indicator for Mufti / HQ / Imam
        if (user.role.canReviewReligiousCases || user.role == UserRole.HQ_ADMIN) {
            NavigationDrawerItem(
                label = { Text("Nikah & Talaq Board (Phase 4)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                selected = false,
                onClick = onOpenAllModules,
                icon = { Icon(Icons.Default.Gavel, contentDescription = "Religious review board") },
                badge = {
                    Text("P4", style = MaterialTheme.typography.labelSmall, color = Gold600)
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }

        NavigationDrawerItem(
            label = { Text(strings.allModulesTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            selected = false,
            onClick = onOpenAllModules,
            icon = { Icon(Icons.Default.Apps, contentDescription = strings.allModulesTitle) },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp).testTag("drawer_all_modules")
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp))

        // Language Selection (EN / Arabic RTL / Urdu RTL / Hindi / 中文 / Русский)
        Text(
            text = strings.governanceDrawerSection,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EnglishArabicToggleBar(
                selectedLanguage = selectedLanguage,
                onSelectLanguage = onSelectLanguage,
                testTagPrefix = "drawer_en_ar_toggle"
            )
            Text(
                text = strings.selectLanguage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LanguagePillRow(
                selectedLanguage = selectedLanguage,
                onSelectLanguage = onSelectLanguage
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.darkModeLabel, style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = onToggleDarkTheme,
                    modifier = Modifier.testTag("drawer_dark_mode_switch")
                )
            }
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("drawer_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.switchRoleLogout, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ModuleSheetItem(
    module: PlatformModuleInfo,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (module.isPhase1Active) Modifier.clickable(onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(
            containerColor = if (module.isPhase1Active)
                MaterialTheme.colorScheme.surface
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ),
        border = BorderStroke(
            1.dp,
            if (module.isPhase1Active) Emerald800.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${module.number}. ${module.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = module.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(
                text = if (module.isPhase1Active) strings.phase1Ready else "${strings.upcomingPhase}: ${module.phaseLabel}",
                tone = if (module.isPhase1Active) BadgeTone.APPROVED else BadgeTone.INFO
            )
        }
    }
}
