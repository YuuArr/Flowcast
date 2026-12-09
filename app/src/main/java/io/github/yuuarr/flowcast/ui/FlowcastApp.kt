package io.github.yuuarr.flowcast.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.yuuarr.flowcast.FlowcastApplication
import io.github.yuuarr.flowcast.ui.category.CategoryScreen
import io.github.yuuarr.flowcast.ui.category.CategoryViewModel
import io.github.yuuarr.flowcast.ui.history.HistoryScreen
import io.github.yuuarr.flowcast.ui.history.HistoryViewModel
import io.github.yuuarr.flowcast.ui.home.HomeScreen
import io.github.yuuarr.flowcast.ui.home.HomeViewModel
import io.github.yuuarr.flowcast.ui.settings.SettingsScreen
import io.github.yuuarr.flowcast.ui.tx.TxEditScreen
import io.github.yuuarr.flowcast.ui.tx.TxEditViewModel
import io.github.yuuarr.flowcast.ui.wallet.WalletScreen
import io.github.yuuarr.flowcast.ui.wallet.WalletViewModel

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Suppress("DEPRECATION") // Icons.Filled.List: the auto-mirrored one lives in the (large) extended icon set.
private val tabs = listOf(
    Tab("home", "Beranda", Icons.Filled.Home),
    Tab("history", "Riwayat", Icons.Filled.List),
    Tab("wallets", "Dompet", Icons.Filled.AccountBox),
    Tab("settings", "Pengaturan", Icons.Filled.Settings),
)

@Composable
fun FlowcastApp(app: FlowcastApplication, settingsExtra: @Composable () -> Unit = {}) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val repo = app.repository
    val clock = app.clock

    Scaffold(bottomBar = {
        if (tabs.any { it.route == route }) NavigationBar {
            tabs.forEach { tab ->
                NavigationBarItem(
                    selected = route == tab.route,
                    onClick = { nav.navigate(tab.route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
                    icon = { Icon(tab.icon, null) }, label = { Text(tab.label) },
                )
            }
        }
    }) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("home") {
                HomeScreen(viewModel(factory = viewModelFactory { initializer { HomeViewModel(repo, clock) } }),
                    onAdd = { nav.navigate("tx/new?type=EXPENSE") }, onOpenTx = { nav.navigate("tx/$it") },
                    onAi = { nav.navigate("entry") }, onAsk = { nav.navigate("ask") }, onSummary = { nav.navigate("summary") })
            }
            composable("history") {
                HistoryScreen(viewModel(factory = viewModelFactory { initializer { HistoryViewModel(repo, clock) } }),
                    onOpenTx = { nav.navigate("tx/$it") })
            }
            composable("wallets") {
                WalletScreen(viewModel(factory = viewModelFactory { initializer { WalletViewModel(repo, clock) } }),
                    onTransfer = { nav.navigate("tx/new?type=TRANSFER") })
            }
            composable("settings") {
                SettingsScreen(onCategories = { nav.navigate("categories") }) {
                    io.github.yuuarr.flowcast.ui.settings.AiSection(app.settings, app.vault, app.http)
                    io.github.yuuarr.flowcast.ui.settings.DataSection(repo, clock)
                    settingsExtra()
                }
            }
            composable("entry") {
                io.github.yuuarr.flowcast.ui.entry.EntryScreen(viewModel(factory = viewModelFactory {
                    initializer {
                        io.github.yuuarr.flowcast.ui.entry.EntryViewModel(
                            repo, { app.ai.current() }, app.settings.aiNoticeAck, { app.settings.setAiNoticeAck() }, clock,
                        )
                    }
                }), onBack = { nav.popBackStack() })
            }
            composable("ask") {
                io.github.yuuarr.flowcast.ui.ask.AskScreen(viewModel(factory = viewModelFactory {
                    initializer {
                        io.github.yuuarr.flowcast.ui.ask.AskViewModel(
                            repo, { app.ai.current() }, app.settings.aiNoticeAck, { app.settings.setAiNoticeAck() }, clock,
                        )
                    }
                }), onBack = { nav.popBackStack() })
            }
            composable("summary") {
                io.github.yuuarr.flowcast.ui.summary.SummaryScreen(viewModel(factory = viewModelFactory {
                    initializer {
                        io.github.yuuarr.flowcast.ui.summary.SummaryViewModel(repo, { app.ai.current() }, app.settings.aiNoticeAck, clock)
                    }
                }), onBack = { nav.popBackStack() })
            }
            composable("categories") {
                CategoryScreen(viewModel(factory = viewModelFactory { initializer { CategoryViewModel(repo) } }),
                    onBack = { nav.popBackStack() })
            }
            composable("tx/new?type={type}", arguments = listOf(navArgument("type") { defaultValue = "EXPENSE" })) { e ->
                val vm: TxEditViewModel = viewModel(factory = viewModelFactory { initializer { TxEditViewModel(repo, clock, null) } })
                val type = e.arguments?.getString("type")
                if (type == "TRANSFER") androidx.compose.runtime.LaunchedEffect(Unit) {
                    vm.setType(io.github.yuuarr.flowcast.core.model.TxType.TRANSFER)
                }
                TxEditScreen(vm, onDone = { nav.popBackStack() })
            }
            composable("tx/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments!!.getLong("id")
                TxEditScreen(viewModel(factory = viewModelFactory { initializer { TxEditViewModel(repo, clock, id) } }),
                    onDone = { nav.popBackStack() })
            }
        }
    }
}
