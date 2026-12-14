package io.github.yuuarr.flowcast.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import io.github.yuuarr.flowcast.ui.theme.Brand
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import io.github.yuuarr.flowcast.ui.plan.brief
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
    Tab("plan", "Rencana", FlowIcons.Flag),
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

    fun go(r: String) = nav.navigate(r) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }

    // One planning model for Home, Rencana and the simulator, so they always show the same numbers.
    val plan: io.github.yuuarr.flowcast.ui.plan.PlanViewModel = viewModel(factory = viewModelFactory {
        initializer {
            io.github.yuuarr.flowcast.ui.plan.PlanViewModel(repo, app.settings.payday, { app.settings.setPayday(it) }, clock,
                { app.ai.current() }, app.settings.aiNoticeAck, { app.settings.setAiNoticeAck() })
        }
    })

    // The plan as text for Ask AI and the monthly insight, unless the user turned that off.
    val planText: suspend () -> String? = {
        if (!app.settings.sharePlanAi.first()) null
        else io.github.yuuarr.flowcast.ui.plan.loadPlan(repo, app.settings.payday.first(), java.time.LocalDate.now(clock))
            .brief().text()
    }

    // Widget, notification or "Bagikan ke Flowcast": open the asked screen once.
    val request by app.launch.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(request) {
        val r = request ?: return@LaunchedEffect
        if (r.text == null && r.image == null) app.launch.value = null
        if (r.route in tabs.map { it.route }) go(r.route) else nav.navigate(r.route) { launchSingleTop = true }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        if (tabs.any { it.route == route }) PillNavBar(route, ::go)
    }) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("home") {
                val name by app.settings.userName.collectAsStateWithLifecycle("")
                val hidden by app.settings.hideBalance.collectAsStateWithLifecycle(false)
                val scope = rememberCoroutineScope()
                HomeScreen(viewModel(factory = viewModelFactory { initializer { HomeViewModel(repo, clock) } }),
                    onAdd = { nav.navigate("tx/new?type=EXPENSE") }, onOpenTx = { nav.navigate("tx/$it") },
                    onAi = { nav.navigate("entry") }, onAsk = { nav.navigate("ask") }, onSummary = { nav.navigate("summary") },
                    onHistory = { go("history") }, onWallets = { go("wallets") },
                    userName = name, onRename = { scope.launch { app.settings.setUserName(it) } },
                    hideBalance = hidden, onToggleHide = { scope.launch { app.settings.setHideBalance(!hidden) } },
                    onTransfer = { nav.navigate("tx/new?type=TRANSFER") },
                    plan = plan.state.collectAsStateWithLifecycle().value, onPlan = { go("plan") },
                    onPostBill = { plan.post(it) }, onSkipBill = { plan.skip(it) },
                    notif = repo.notifDrafts().collectAsStateWithLifecycle(emptyList()).value,
                    onReviewNotif = { nav.navigate("entry?notif=true") },
                    onDismissNotif = { id -> scope.launch { repo.dismissNotifDraft(id) } })
            }
            composable("history") {
                HistoryScreen(viewModel(factory = viewModelFactory { initializer { HistoryViewModel(repo, clock) } }),
                    onOpenTx = { nav.navigate("tx/$it") })
            }
            composable("plan") { io.github.yuuarr.flowcast.ui.plan.PlanScreen(plan, onWhatIf = { nav.navigate("whatif") }) }
            composable("whatif") { io.github.yuuarr.flowcast.ui.plan.WhatIfScreen(plan, onBack = { nav.popBackStack() }) }
            composable("wallets") {
                WalletScreen(viewModel(factory = viewModelFactory { initializer { WalletViewModel(repo, clock) } }),
                    onTransfer = { nav.navigate("tx/new?type=TRANSFER") })
            }
            composable("settings") {
                SettingsScreen(onCategories = { nav.navigate("categories") }) {
                    io.github.yuuarr.flowcast.ui.settings.ProfileSection(app.settings)
                    io.github.yuuarr.flowcast.ui.settings.ReminderSection(app.settings)
                    io.github.yuuarr.flowcast.ui.settings.NotifSection(app.settings)
                    io.github.yuuarr.flowcast.ui.settings.AiSection(app.settings, app.vault, app.http)
                    io.github.yuuarr.flowcast.ui.settings.DataSection(repo, clock)
                    settingsExtra()
                }
            }
            composable("entry?notif={notif}", arguments = listOf(navArgument("notif") {
                type = NavType.BoolType; defaultValue = false
            })) { entryBack ->
                val vm: io.github.yuuarr.flowcast.ui.entry.EntryViewModel = viewModel(factory = viewModelFactory {
                    initializer {
                        io.github.yuuarr.flowcast.ui.entry.EntryViewModel(
                            repo, { app.ai.current() }, app.settings.aiNoticeAck, { app.settings.setAiNoticeAck() }, clock,
                        )
                    }
                })
                val context = androidx.compose.ui.platform.LocalContext.current
                val fromNotif = entryBack.arguments?.getBoolean("notif") == true
                androidx.compose.runtime.LaunchedEffect(fromNotif) { if (fromNotif) vm.loadNotifications() }
                // Something shared into Flowcast lands here, ready to send (the user still taps the button).
                androidx.compose.runtime.LaunchedEffect(request) {
                    val r = request ?: return@LaunchedEffect
                    if (r.route != "entry" || (r.text == null && r.image == null)) return@LaunchedEffect
                    app.launch.value = null
                    r.text?.let(vm::setText)
                    r.image?.let { uri ->
                        val jpeg = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { io.github.yuuarr.flowcast.image.ImagePrep.toJpeg(context, uri) }.getOrNull()
                        }
                        if (jpeg != null) vm.setImage(jpeg) else vm.showError("Gambar yang dibagikan tidak bisa dibaca")
                    }
                }
                io.github.yuuarr.flowcast.ui.entry.EntryScreen(vm, onBack = { nav.popBackStack() })
            }
            composable("ask") {
                io.github.yuuarr.flowcast.ui.ask.AskScreen(viewModel(factory = viewModelFactory {
                    initializer {
                        io.github.yuuarr.flowcast.ui.ask.AskViewModel(
                            repo, { app.ai.current() }, app.settings.aiNoticeAck, { app.settings.setAiNoticeAck() }, clock, planText,
                        )
                    }
                }), onBack = { nav.popBackStack() })
            }
            composable("summary") {
                io.github.yuuarr.flowcast.ui.summary.SummaryScreen(viewModel(factory = viewModelFactory {
                    initializer {
                        io.github.yuuarr.flowcast.ui.summary.SummaryViewModel(repo, { app.ai.current() }, app.settings.aiNoticeAck, clock, planText)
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
                val vm: io.github.yuuarr.flowcast.ui.tx.TxDetailViewModel =
                    viewModel(factory = viewModelFactory { initializer { io.github.yuuarr.flowcast.ui.tx.TxDetailViewModel(repo, id) } })
                // Coming back from "Ubah" shows the edited values.
                androidx.compose.runtime.LaunchedEffect(e.lifecycle) { vm.reload() }
                io.github.yuuarr.flowcast.ui.tx.TxDetailScreen(vm, onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("tx/$id/edit") })
            }
            composable("tx/{id}/edit", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments!!.getLong("id")
                TxEditScreen(viewModel(factory = viewModelFactory { initializer { TxEditViewModel(repo, clock, id) } }),
                    onDone = { nav.popBackStack() })
            }
        }
    }
}

@Composable
internal fun PillNavBar(route: String?, onSelect: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp, top = 4.dp), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = Brand.Ink, shadowElevation = 8.dp, border = inkEdge()) {
            Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEach { tab ->
                    val selected = route == tab.route
                    Surface(
                        onClick = { onSelect(tab.route) }, shape = CircleShape,
                        color = if (selected) Brand.Lime else Color.Transparent,
                        contentColor = if (selected) Brand.Ink else Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.semantics { contentDescription = tab.label },
                    ) {
                        Row(Modifier.padding(horizontal = if (selected) 16.dp else 13.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(tab.icon, null, Modifier.size(22.dp))
                            if (selected) Text(tab.label, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}
