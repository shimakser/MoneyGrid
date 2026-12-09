package by.shimakser.moneygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.CurrencyPickerPage
import by.shimakser.moneygrid.ui.components.CurrencyPickerScreen
import by.shimakser.moneygrid.ui.components.EditCategoriesBar
import by.shimakser.moneygrid.ui.components.MoneyGridTopBar
import by.shimakser.moneygrid.data.model.SpanKind
import by.shimakser.moneygrid.ui.components.PeriodSheet
import by.shimakser.moneygrid.ui.entry.EntryRequest
import by.shimakser.moneygrid.ui.entry.QuickEntrySheet
import by.shimakser.moneygrid.ui.navigation.TopLevelDestination
import by.shimakser.moneygrid.ui.screens.accounts.AccountsScreen
import by.shimakser.moneygrid.ui.screens.budget.BudgetScreen
import by.shimakser.moneygrid.ui.screens.categories.CategoriesScreen
import by.shimakser.moneygrid.ui.screens.operations.OperationPickerSheet
import by.shimakser.moneygrid.ui.screens.operations.OperationSearchSheet
import by.shimakser.moneygrid.ui.screens.operations.OperationsScreen
import by.shimakser.moneygrid.ui.screens.operations.OperationsViewModel
import by.shimakser.moneygrid.ui.screens.overview.OverviewScreen
import by.shimakser.moneygrid.ui.screens.planning.PlanningScreen
import by.shimakser.moneygrid.ui.settings.AboutDialog
import by.shimakser.moneygrid.ui.settings.AppDrawer
import by.shimakser.moneygrid.ui.settings.DataScreen
import by.shimakser.moneygrid.ui.settings.LockScreen
import by.shimakser.moneygrid.ui.settings.SettingsScreen
import by.shimakser.moneygrid.ui.shell.ShellViewModel
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun MoneyGridApp(shell: ShellViewModel = viewModel()) {
    val settings by ServiceLocator.settings.settings.collectAsState()
    val lockTick by ServiceLocator.settings.lockTick.collectAsState()
    val locked = remember(lockTick, settings.pinEnabled, settings.pinHash) { ServiceLocator.settings.shouldLock() }
    val english = settings.english
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = TopLevelDestination.fromRoute(currentRoute)
    val totalText by shell.totalText.collectAsState()
    val monthText by shell.monthText.collectAsState()
    val month by shell.month.collectAsState()
    val span by shell.span.collectAsState()
    val window by shell.window.collectAsState()
    val periodPast by shell.periodPast.collectAsState()
    val operationFilter by shell.operationFilter.collectAsState()
    val accountFilter by shell.accountFilter.collectAsState()
    val operationsViewModel: OperationsViewModel = viewModel()
    val search by operationsViewModel.searchState.collectAsState()
    var showPeriod by rememberSaveable { mutableStateOf(false) }
    var createToken by rememberSaveable { mutableIntStateOf(0) }
    var planToken by rememberSaveable { mutableIntStateOf(0) }
    var budgetToken by rememberSaveable { mutableIntStateOf(0) }
    var entry by remember { mutableStateOf<EntryRequest?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var section by rememberSaveable { mutableStateOf("none") }
    var showAbout by remember { mutableStateOf(false) }
    var editingCategories by rememberSaveable { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val tabs = TopLevelDestination.entries.filter { destination ->
        when (destination) {
            TopLevelDestination.Budget -> settings.budgetEnabled
            TopLevelDestination.Planning -> settings.planningEnabled
            else -> true
        }
    }
    LaunchedEffect(currentDestination) {
        if (currentDestination != TopLevelDestination.Categories) editingCategories = false
    }
    val startRoute = tabs.firstOrNull { it.route == settings.startScreen }?.route ?: TopLevelDestination.Accounts.route

    if (!settings.currencyChosen) {
        CurrencyPickerScreen(
            english = english,
            selected = "",
            title = tr(english, "Валюта по умолчанию", "Default currency"),
            initialPage = CurrencyPickerPage.OTHER,
            onClose = null,
            onPick = { code ->
                ServiceLocator.settings.update { current ->
                    current.copy(baseCurrency = code, currencyChosen = true, analysisSecondary = code)
                }
            },
        )
        return
    }

    if (locked) {
        LockScreen(onUnlocked = { ServiceLocator.settings.markUnlocked() })
        return
    }

    if (section == "settings" || section == "data") {
        BackHandler { section = "none" }
        if (section == "settings") SettingsScreen(onBack = { section = "none" }) else DataScreen(onBack = { section = "none" })
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            AppDrawer(
                onSettings = {
                    scope.launch { drawerState.close() }
                    section = "settings"
                },
                onData = {
                    scope.launch { drawerState.close() }
                    section = "data"
                },
                onAbout = {
                    scope.launch { drawerState.close() }
                    showAbout = true
                },
            )
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                val onOperations = currentDestination == TopLevelDestination.Operations
                val onCategories = currentDestination == TopLevelDestination.Categories
                val onOverview = currentDestination == TopLevelDestination.Overview
                val onBudget = currentDestination == TopLevelDestination.Budget
                if (onCategories && editingCategories) {
                    EditCategoriesBar(english, onBack = { editingCategories = false })
                } else {
                    MoneyGridTopBar(
                        scopeTitle = tr(english, "Все счета", "All accounts"),
                        totalText = totalText,
                        showMonthSelector = currentDestination != TopLevelDestination.Accounts,
                        monthText = monthText,
                        onPreviousMonth = { shell.shift(-1) },
                        onNextMonth = { shell.shift(1) },
                        onMonthClick = { showPeriod = true },
                        highlightMonth = periodPast,
                        canShift = span.kind != SpanKind.ALL,
                        trailingIcon = when {
                            onOperations -> Icons.Filled.Search
                            onCategories -> Icons.Outlined.Edit
                            onOverview -> null
                            onBudget -> Icons.Filled.BarChart
                            else -> Icons.Filled.Add
                        },
                        trailingDescription = when {
                            onOperations -> tr(english, "Поиск", "Search")
                            onCategories -> tr(english, "Изменить категории", "Edit categories")
                            onBudget -> tr(english, "Бюджет", "Budget")
                            else -> tr(english, "Добавить", "Add")
                        },
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onTrailingClick = {
                            when (currentDestination) {
                                TopLevelDestination.Accounts -> createToken += 1
                                TopLevelDestination.Operations -> showSearch = true
                                TopLevelDestination.Planning -> planToken += 1
                                TopLevelDestination.Categories -> editingCategories = true
                                TopLevelDestination.Overview -> Unit
                                TopLevelDestination.Budget -> budgetToken += 1
                                else -> entry = EntryRequest()
                            }
                        },
                    )
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val currentEntry = backStackEntry
                    tabs.forEach { destination ->
                        val selected = currentEntry?.destination?.hierarchy
                            ?.any { it.route == destination.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.title(english)) },
                            label = {
                                Text(
                                    destination.title(english),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 10.sp,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startRoute,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(TopLevelDestination.Accounts.route) {
                    AccountsScreen(
                        createToken = createToken,
                        window = window,
                        onTransactions = { accountId ->
                            shell.setAccountFilter(accountId)
                            navController.navigate(TopLevelDestination.Operations.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onEntry = { entry = it },
                    )
                }
                composable(TopLevelDestination.Categories.route) {
                    CategoriesScreen(
                        month = month,
                        window = window,
                        editing = editingCategories,
                        onExitEdit = { editingCategories = false },
                        onAddTransaction = { categoryId, type ->
                            entry = EntryRequest(categoryId = categoryId, type = type)
                        },
                        onShowOperations = { categoryId ->
                            shell.setOperationFilter(categoryId)
                            navController.navigate(TopLevelDestination.Operations.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
                composable(TopLevelDestination.Operations.route) {
                    OperationsScreen(
                        month = month,
                        window = window,
                        categoryFilter = operationFilter,
                        accountFilter = accountFilter,
                        onClearFilter = { shell.setOperationFilter(null) },
                        onClearAccount = { shell.setAccountFilter(null) },
                        onAdd = { showPicker = true },
                        onEdit = { id -> entry = EntryRequest(transactionId = id) },
                        onClearSearch = { operationsViewModel.setSearch(by.shimakser.moneygrid.ui.screens.operations.OperationSearch()) },
                        viewModel = operationsViewModel,
                    )
                }
                composable(TopLevelDestination.Overview.route) {
                    OverviewScreen(month = month, window = window, kind = span.kind)
                }
                composable(TopLevelDestination.Budget.route) {
                    BudgetScreen(month = month, window = window, kind = span.kind, planToken = budgetToken)
                }
                composable(TopLevelDestination.Planning.route) {
                    PlanningScreen(month = month, createToken = planToken)
                }
            }
        }
    }

    if (showPeriod) {
        PeriodSheet(
            span = span,
            onDismiss = { showPeriod = false },
            onPick = {
                shell.setSpan(it)
                showPeriod = false
            },
        )
    }
    if (showSearch) {
        OperationSearchSheet(
            initial = search,
            onDismiss = { showSearch = false },
            onApply = {
                operationsViewModel.setSearch(it)
                showSearch = false
            },
        )
    }
    if (showPicker) {
        OperationPickerSheet(
            month = month,
            onDismiss = { showPicker = false },
            onCategory = { type, categoryId ->
                showPicker = false
                entry = EntryRequest(type = type, categoryId = categoryId)
            },
            onAccount = { accountId ->
                showPicker = false
                entry = EntryRequest(type = TransactionType.TRANSFER, accountId = accountId)
            },
        )
    }
    if (entry != null) {
        QuickEntrySheet(request = entry!!, month = month, onDismiss = { entry = null })
    }
    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
}
