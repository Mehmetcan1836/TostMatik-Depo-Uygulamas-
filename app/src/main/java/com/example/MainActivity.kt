package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.DailySlipScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.GurmeDepoTheme
import com.example.ui.viewmodel.DailySlipViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.ReportsViewModel
import kotlinx.coroutines.launch

const val ROUTE_DAILY_SLIP = "daily_slip"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_REPORTS = "reports"
const val ROUTE_PRODUCTS = "products"

data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    TopDestination(ROUTE_DAILY_SLIP, "Günlük Fiş", Icons.Filled.Assignment, Icons.Outlined.Assignment),
    TopDestination(ROUTE_INVENTORY, "Envanter", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    TopDestination(ROUTE_REPORTS, "Raporlar", Icons.Filled.Analytics, Icons.Outlined.Analytics),
    TopDestination(ROUTE_PRODUCTS, "Ürünler", Icons.Filled.Category, Icons.Outlined.Category)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        setContent {
            GurmeDepoTheme {
                GurmeDepoApp(container)
            }
        }
    }
}

@Composable
fun GurmeDepoApp(container: AppContainer) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val dailySlipVm: DailySlipViewModel = viewModel(
        factory = DailySlipViewModel.Factory(container.repository)
    )
    val inventoryVm: InventoryViewModel = viewModel(
        factory = InventoryViewModel.Factory(container.repository)
    )
    val reportsVm: ReportsViewModel = viewModel(
        factory = ReportsViewModel.Factory(container.repository)
    )

    val slipFeedback by dailySlipVm.feedbackMessage.collectAsStateWithLifecycle()
    val invFeedback by inventoryVm.feedbackMessage.collectAsStateWithLifecycle()
    val repFeedback by reportsVm.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(slipFeedback) {
        slipFeedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            dailySlipVm.clearFeedback()
        }
    }
    LaunchedEffect(invFeedback) {
        invFeedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            inventoryVm.clearFeedback()
        }
    }
    LaunchedEffect(repFeedback) {
        repFeedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            reportsVm.clearFeedback()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DAILY_SLIP

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                    NavigationRail {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DAILY_SLIP,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DAILY_SLIP) {
                        DailySlipScreen(
                            viewModel = dailySlipVm,
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                    composable(ROUTE_INVENTORY) {
                        InventoryScreen(viewModel = inventoryVm)
                    }
                    composable(ROUTE_REPORTS) {
                        ReportsScreen(
                            viewModel = reportsVm,
                            onOpenSlipDate = { dateIso ->
                                dailySlipVm.selectDate(dateIso)
                                navigateToTab(ROUTE_DAILY_SLIP)
                            }
                        )
                    }
                    composable(ROUTE_PRODUCTS) {
                        ProductsScreen(viewModel = inventoryVm)
                    }
                }
            }
        }
    }
}
