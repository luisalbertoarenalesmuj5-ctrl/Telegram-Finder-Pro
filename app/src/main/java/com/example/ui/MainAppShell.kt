package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.model.GroupStatus
import com.example.data.model.TelegramGroup
import com.example.data.model.UiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EditGroupDialog
import com.example.ui.components.FilterModalSheet
import com.example.ui.components.GroupDetailSheet
import com.example.ui.components.ReportGroupDialog
import com.example.ui.components.openTelegramLinkSafely
import com.example.ui.components.openWebTelegramSearch
import com.example.ui.components.shareLiveTelegramResult
import com.example.ui.components.shareTelegramGroup
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublishScreen
import com.example.ui.theme.ThemePreference
import com.example.viewmodel.TelegramFinderViewModel

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DISCOVER(R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    FAVORITES(R.string.nav_favorites, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_favorites"),
    PUBLISH(R.string.nav_publish, Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline, "nav_publish"),
    ADMIN(R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

@Composable
fun MainAppShell(
    viewModel: TelegramFinderViewModel,
    themePreference: ThemePreference,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val liveSearchState by viewModel.liveSearchState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val approvedState by viewModel.approvedGroupsState.collectAsStateWithLifecycle()
    val filteredGroups by viewModel.filteredGroups.collectAsStateWithLifecycle()
    val recommendedGroups by viewModel.recommendedGroups.collectAsStateWithLifecycle()
    val mySubmissionsState by viewModel.mySubmissionsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteGroupIds.collectAsStateWithLifecycle()
    val historyState by viewModel.searchHistoryState.collectAsStateWithLifecycle()
    val adminGroupsState by viewModel.adminGroupsState.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DISCOVER) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var detailGroup by remember { mutableStateOf<TelegramGroup?>(null) }
    var reportTarget by remember { mutableStateOf<TelegramGroup?>(null) }
    var editTarget by remember { mutableStateOf<TelegramGroup?>(null) }
    var deleteTarget by remember { mutableStateOf<TelegramGroup?>(null) }

    val tabs = remember(isAdmin) {
        if (isAdmin) AppTab.entries else AppTab.entries.filter { it != AppTab.ADMIN }
    }

    val pendingModerationCount = remember(adminGroupsState, adminReportsState) {
        val pending = (adminGroupsState as? UiState.Success)?.data
            ?.count { it.parsedStatus == GroupStatus.PENDING } ?: 0
        val reports = (adminReportsState as? UiState.Success)?.data
            ?.count { it.status == "open" } ?: 0
        pending + reports
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handler on non-home tabs returns cleanly to Explorar
    BackHandler(enabled = currentTab != AppTab.DISCOVER) {
        currentTab = AppTab.DISCOVER
    }

    val recentHistory = (historyState as? UiState.Success)?.data.orEmpty()
    val mySubmissionsCount = (mySubmissionsState as? UiState.Success)?.data?.size ?: 0
    val favoritesCount = (favoritesState as? UiState.Success)?.data?.size ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.ADMIN && pendingModerationCount > 0) {
                                                Badge { Text(pendingModerationCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars),
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        tabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.ADMIN && pendingModerationCount > 0) {
                                                Badge { Text(pendingModerationCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tabTransition",
                    ) { tab ->
                        when (tab) {
                            AppTab.DISCOVER -> DiscoverScreen(
                                approvedState = approvedState,
                                filteredGroups = filteredGroups,
                                recommendedGroups = recommendedGroups,
                                recentHistory = recentHistory,
                                favoriteIds = favoriteIds,
                                filters = filters,
                                liveSearchState = liveSearchState,
                                isBusy = isBusy,
                                onQueryChange = viewModel::updateQuery,
                                onSearchSubmit = viewModel::commitCurrentSearchToHistory,
                                onSearchLiveTelegram = { viewModel.searchLiveTelegram() },
                                onClearLiveSearch = viewModel::clearLiveSearch,
                                onOpenLiveTelegram = { live ->
                                    openTelegramLinkSafely(context, live.telegramLink)
                                },
                                onSaveLiveResult = viewModel::saveLiveResultToDirectory,
                                onShareLiveResult = { live -> shareLiveTelegramResult(context, live) },
                                onOpenWebFallback = { q -> openWebTelegramSearch(context, q) },
                                onCategoryChange = viewModel::updateCategory,
                                onCountryChange = viewModel::updateCountry,
                                onSortChange = viewModel::updateSort,
                                onApplyHistory = { entry ->
                                    viewModel.applyHistoryEntry(entry)
                                    if (entry.query.trim().length >= 2) {
                                        viewModel.searchLiveTelegram(entry.query)
                                    }
                                },
                                onResetFilters = {
                                    viewModel.resetFilters()
                                    viewModel.clearLiveSearch()
                                },
                                onOpenFiltersSheet = { showFilterSheet = true },
                                onGroupClick = { detailGroup = it },
                                onOpenTelegram = { group ->
                                    openTelegramLinkSafely(context, group.telegramLink) {
                                        viewModel.recordVisit(group)
                                    }
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onShare = { group -> shareTelegramGroup(context, group) },
                                onNavigateToPublish = { currentTab = AppTab.PUBLISH },
                            )

                            AppTab.FAVORITES -> FavoritesScreen(
                                favoritesState = favoritesState,
                                historyState = historyState,
                                onOpenFavoriteLink = { url -> openTelegramLinkSafely(context, url) },
                                onRemoveFavorite = viewModel::removeFavorite,
                                onApplyHistory = { entry ->
                                    viewModel.applyHistoryEntry(entry)
                                    currentTab = AppTab.DISCOVER
                                    if (entry.query.trim().length >= 2) {
                                        viewModel.searchLiveTelegram(entry.query)
                                    }
                                },
                                onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                                onClearHistory = viewModel::clearAllHistory,
                                onNavigateToDiscover = { currentTab = AppTab.DISCOVER },
                            )

                            AppTab.PUBLISH -> PublishScreen(
                                isAdmin = isAdmin,
                                isBusy = isBusy,
                                mySubmissionsState = mySubmissionsState,
                                onSubmitGroup = { name, desc, cat, country, lang, link, kw, type, approve, reset ->
                                    viewModel.submitGroup(
                                        name = name,
                                        description = desc,
                                        category = cat,
                                        country = country,
                                        language = lang,
                                        rawLink = link,
                                        keywordsRaw = kw,
                                        entityType = type,
                                        approveImmediately = approve,
                                        onSuccess = reset,
                                    )
                                },
                                onEditGroup = { editTarget = it },
                                onDeleteGroup = { deleteTarget = it },
                                onVerifyLiveLink = viewModel::verifyLiveLink,
                            )

                            AppTab.ADMIN -> if (isAdmin) {
                                AdminScreen(
                                    allGroupsState = adminGroupsState,
                                    reportsState = adminReportsState,
                                    isBusy = isBusy,
                                    onApprove = { viewModel.moderateGroup(it.id, GroupStatus.APPROVED, "Aprobado por moderación") },
                                    onReject = { group, note -> viewModel.moderateGroup(group.id, GroupStatus.REJECTED, note) },
                                    onEdit = { editTarget = it },
                                    onDelete = { deleteTarget = it },
                                    onResolveReport = viewModel::updateReportStatus,
                                    onRegisterOfficial = viewModel::registerOfficialChannel,
                                )
                            }

                            AppTab.PROFILE -> ProfileScreen(
                                displayName = viewModel.currentUserName,
                                email = viewModel.currentUserEmail,
                                photoUrl = viewModel.currentUserPhotoUrl,
                                isAdmin = isAdmin,
                                submissionsCount = mySubmissionsCount,
                                favoritesCount = favoritesCount,
                                historyCount = recentHistory.size,
                                themePreference = themePreference,
                                onThemeChange = viewModel::setThemePreference,
                                onSignOut = {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterModalSheet(
            filters = filters,
            onUpdateCategory = viewModel::updateCategory,
            onUpdateCountry = viewModel::updateCountry,
            onUpdateLanguage = viewModel::updateLanguage,
            onUpdateEntityType = viewModel::updateEntityType,
            onUpdateSort = viewModel::updateSort,
            onReset = viewModel::resetFilters,
            onDismiss = {
                showFilterSheet = false
                viewModel.commitCurrentSearchToHistory()
            },
        )
    }

    detailGroup?.let { group ->
        GroupDetailSheet(
            group = group,
            isFavorite = group.id in favoriteIds,
            canManage = isAdmin || group.ownerId == viewModel.currentUserId,
            onDismiss = { detailGroup = null },
            onOpenTelegram = {
                openTelegramLinkSafely(context, group.telegramLink) {
                    viewModel.recordVisit(group)
                }
            },
            onToggleFavorite = { viewModel.toggleFavorite(group) },
            onShare = { shareTelegramGroup(context, group) },
            onReport = {
                reportTarget = group
                detailGroup = null
            },
            onEdit = {
                editTarget = group
                detailGroup = null
            },
            onDelete = {
                deleteTarget = group
                detailGroup = null
            },
        )
    }

    reportTarget?.let { group ->
        ReportGroupDialog(
            group = group,
            isBusy = isBusy,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                viewModel.submitReport(group, reason, details) {
                    reportTarget = null
                }
            },
        )
    }

    editTarget?.let { group ->
        EditGroupDialog(
            group = group,
            isAdmin = isAdmin,
            isBusy = isBusy,
            onDismiss = { editTarget = null },
            onSave = { name, desc, cat, country, lang, link, kw, type ->
                viewModel.updateOwnGroup(
                    group = group,
                    name = name,
                    description = desc,
                    category = cat,
                    country = country,
                    language = lang,
                    rawLink = link,
                    keywordsRaw = kw,
                    entityType = type,
                ) { editTarget = null }
            },
        )
    }

    deleteTarget?.let { group ->
        ConfirmDeleteDialog(
            title = "Eliminar publicación",
            message = "¿Seguro que deseas eliminar \"${group.name}\" de forma permanente?",
            onConfirm = {
                viewModel.deleteGroup(group.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
