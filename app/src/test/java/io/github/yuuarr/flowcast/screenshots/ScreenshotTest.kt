package io.github.yuuarr.flowcast.screenshots

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.foundation.background
import io.github.yuuarr.flowcast.core.ai.FakeAiProvider
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import io.github.yuuarr.flowcast.ui.home.HomeScreen
import io.github.yuuarr.flowcast.ui.home.HomeViewModel
import io.github.yuuarr.flowcast.ui.onboarding.OnboardingScreen
import io.github.yuuarr.flowcast.ui.summary.SummaryScreen
import io.github.yuuarr.flowcast.ui.summary.SummaryViewModel
import io.github.yuuarr.flowcast.ui.theme.FlowcastTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime

/**
 * Renders key screens with DEMO data to app/build/screenshots/ so the design can be checked
 * without a phone. Skipped unless Gradle gets -Pscreenshots. Not an assertion test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestDb()

    @Before fun onlyOnRequest() =
        Assume.assumeTrue("run with -Pscreenshots", System.getProperty("flowcast.screenshots") == "true")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Before fun mainDispatcher() = Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @After fun tearDown() { t.close(); Dispatchers.resetMain() }

    private fun demoData() = runBlocking {
        t.seed()
        val tunai = t.wallet("Tunai"); val dana = t.wallet("DANA"); val bank = t.wallet("Bank")
        t.repo.adjustBalance(bank, 2_450_000, LocalDateTime.of(2026, 7, 1, 8, 0))
        t.repo.adjustBalance(dana, 350_000, LocalDateTime.of(2026, 7, 1, 8, 0))
        t.repo.adjustBalance(tunai, 120_000, LocalDateTime.of(2026, 7, 1, 8, 0))
        suspend fun tx(type: TxType, amount: Long, wallet: Long, cat: String, merchant: String?, at: LocalDateTime) =
            Tx(0, type, amount, wallet, null, t.category(cat), "", merchant, at, TxSource.MANUAL)
        val rows = listOf(
            tx(TxType.EXPENSE, 25_000, dana, "Makan", "Warung Bu Sri", LocalDateTime.of(2026, 12, 9, 9, 30)),
            tx(TxType.EXPENSE, 18_000, dana, "Minuman & Jajan", "Kedai Kopi", LocalDateTime.of(2026, 12, 8, 16, 0)),
            tx(TxType.EXPENSE, 12_000, tunai, "Transportasi", "Ojek online", LocalDateTime.of(2026, 12, 8, 7, 40)),
            tx(TxType.EXPENSE, 100_000, bank, "Pulsa & Internet", "Paket data", LocalDateTime.of(2026, 12, 5, 10, 0)),
            tx(TxType.INCOME, 1_500_000, bank, "Gaji/Uang Saku", "Uang saku", LocalDateTime.of(2026, 12, 1, 8, 0)),
        )
        rows.forEach { t.repo.saveTx(it) }
        listOf(7 to 900_000L, 8 to 1_100_000L, 9 to 750_000L, 10 to 1_300_000L, 11 to 980_000L).forEach { (m, amount) ->
            t.repo.saveTx(tx(TxType.EXPENSE, amount, bank, "Belanja", "Belanja bulanan", LocalDateTime.of(2026, m, 10, 12, 0)))
            t.repo.saveTx(tx(TxType.INCOME, 1_500_000, bank, "Gaji/Uang Saku", "Uang saku", LocalDateTime.of(2026, m, 1, 8, 0)))
        }
    }

    private fun shoot(name: String, dialog: Boolean = false) {
        compose.waitForIdle()
        val node = if (dialog) compose.onNode(androidx.compose.ui.test.isDialog()) else compose.onRoot()
        val bitmap = node.captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() {
        demoData()
        val vm = HomeViewModel(t.repo, t.clock)
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    HomeScreen(vm, {}, {}, {}, {}, {}, userName = "Rina")
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.recent.size >= 5 }
        shoot("home")
    }

    private fun entry(name: String, setup: (io.github.yuuarr.flowcast.ui.entry.EntryViewModel) -> Unit, ready: (io.github.yuuarr.flowcast.ui.entry.EntryState) -> Boolean) {
        runBlocking { t.seed() }
        val slow = object : io.github.yuuarr.flowcast.core.ai.AiProvider by FakeAiProvider() {
            override suspend fun extract(input: io.github.yuuarr.flowcast.core.ai.AiInput, ctx: io.github.yuuarr.flowcast.core.ai.AiContext) =
                kotlinx.coroutines.awaitCancellation()
        }
        val vm = io.github.yuuarr.flowcast.ui.entry.EntryViewModel(t.repo, { slow }, MutableStateFlow(true), {}, t.clock)
        compose.setContent { FlowcastTheme(dark = false) { io.github.yuuarr.flowcast.ui.entry.EntryScreen(vm) {} } }
        compose.runOnIdle { setup(vm) }
        compose.waitUntil(60_000) { ready(vm.state.value) }
        shoot(name)
    }

    @Test fun entry_empty() = entry("entry_empty", {}, { true })

    @Test fun entry_quick() = entry("entry_quick", { it.setText("beli makan 5k, parkir 7k pakai dana"); it.submit() }, { it.drafts.size == 2 })

    @Test fun entry_busy() = entry("entry_busy", { it.setText("struk belanja"); it.setImage(ByteArray(0)); it.submit() }, { it.busy })

    @Test fun summary() {
        demoData()
        val vm = SummaryViewModel(t.repo, { FakeAiProvider() }, MutableStateFlow(true), t.clock)
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { SummaryScreen(vm) {} }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.history.sumOf { it.expense } > 0 }
        shoot("summary")
    }

    @Test fun ask() {
        demoData()
        val fake = FakeAiProvider(reply = "Di Desember 2026, kategori terbesarmu Makan (Rp180.000). " +
            "Transaksi tunggal terbesar: belanja bulanan Rp120.000 di Superindo.")
        val vm = io.github.yuuarr.flowcast.ui.ask.AskViewModel(t.repo, { fake }, MutableStateFlow(true), {}, t.clock)
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.ask.AskScreen(vm) {}
                }
            }
        }
        vm.setQuestion("Apa pengeluaran terbesarku bulan ini?")
        vm.ask()
        compose.waitUntil(60_000) { vm.state.value.answer != null }
        shoot("ask")
    }

    @Test fun tx_edit_and_nav() {
        demoData()
        val vm = io.github.yuuarr.flowcast.ui.tx.TxEditViewModel(t.repo, t.clock, null)
        compose.setContent {
            FlowcastTheme(dark = false) {
                androidx.compose.material3.Scaffold(bottomBar = { io.github.yuuarr.flowcast.ui.PillNavBar("home") {} }) { p ->
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        io.github.yuuarr.flowcast.ui.tx.TxEditScreen(vm) {}
                    }
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.wallets.isNotEmpty() }
        vm.setAmount("25rb")
        vm.setMerchant("Makan siang")
        shoot("tx_edit")
    }

    @Test fun tx_edit_income_dark() {
        demoData()
        val vm = io.github.yuuarr.flowcast.ui.tx.TxEditViewModel(t.repo, t.clock, null)
        compose.setContent { FlowcastTheme(dark = true) { io.github.yuuarr.flowcast.ui.tx.TxEditScreen(vm) {} } }
        compose.waitUntil(60_000) { vm.state.value.wallets.isNotEmpty() && vm.state.value.history.isNotEmpty() }
        vm.setType(io.github.yuuarr.flowcast.core.model.TxType.INCOME)
        vm.addAmount(100_000)
        shoot("tx_edit_income_dark")
    }

    @Test fun wallets() {
        demoData()
        val vm = io.github.yuuarr.flowcast.ui.wallet.WalletViewModel(t.repo, t.clock)
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.wallet.WalletScreen(vm, {})
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.items.size == 3 }
        shoot("wallets")
    }

    @Test fun home_dark() {
        demoData()
        val vm = HomeViewModel(t.repo, t.clock)
        compose.setContent {
            FlowcastTheme(dark = true) {
                androidx.compose.material3.Scaffold(containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = { io.github.yuuarr.flowcast.ui.PillNavBar("home") {} }) { p ->
                    HomeScreen(vm, {}, {}, {}, {}, {}, userName = "Rina", modifier = Modifier.padding(p))
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.recent.size >= 5 }
        shoot("home_dark")
    }

    @Test fun tx_detail() {
        demoData()
        val id = runBlocking {
            t.repo.saveTx(Tx(0, TxType.EXPENSE, 32_000, t.wallet("DANA"), null, t.category("Makan"), "nasi padang + es teh",
                "Makan siang", LocalDateTime.of(2026, 12, 9, 12, 30), TxSource.AI_PHOTO))
        }
        val vm = io.github.yuuarr.flowcast.ui.tx.TxDetailViewModel(t.repo, id)
        compose.setContent { FlowcastTheme(dark = false) { io.github.yuuarr.flowcast.ui.tx.TxDetailScreen(vm, {}, {}) } }
        compose.waitUntil(60_000) { vm.state.value.detail != null }
        shoot("tx_detail")
    }

    @Test fun wallets_archived_dark() {
        demoData()
        val vm = io.github.yuuarr.flowcast.ui.wallet.WalletViewModel(t.repo, t.clock)
        compose.setContent {
            FlowcastTheme(dark = true) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.wallet.WalletScreen(vm, {})
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.items.size == 3 }
        vm.archive(vm.state.value.items.last().wallet)
        compose.waitUntil(60_000) { vm.state.value.archived.size == 1 }
        shoot("wallets_archived_dark")
    }

    @Test fun history() {
        demoData()
        val vm = io.github.yuuarr.flowcast.ui.history.HistoryViewModel(t.repo, t.clock)
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.history.HistoryScreen(vm, {})
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.items.size >= 5 }
        shoot("history")
    }

    @Test fun onboarding() {
        compose.setContent { FlowcastTheme(dark = false) { OnboardingScreen {} } }
        shoot("onboarding")
    }

    /** Demo plans for "Rina": budgets, a bill due soon, a goal, debts. */
    private fun demoPlans() = runBlocking {
        demoData()
        val bank = t.wallet("Bank")
        t.repo.setBudget(t.category("Makan"), 600_000)
        t.repo.setBudget(t.category("Minuman & Jajan"), 40_000)
        t.repo.setBudget(t.category("Transportasi"), 300_000)
        t.repo.saveRecurring(io.github.yuuarr.flowcast.core.model.Recurring(0, "Kos", TxType.EXPENSE, 700_000, bank,
            t.category("Belanja"), 20, java.time.YearMonth.of(2026, 7), java.time.YearMonth.of(2026, 11)))
        t.repo.saveRecurring(io.github.yuuarr.flowcast.core.model.Recurring(0, "Paket data", TxType.EXPENSE, 100_000, bank,
            t.category("Pulsa & Internet"), 5, java.time.YearMonth.of(2026, 7), java.time.YearMonth.of(2026, 12)))
        t.repo.saveRecurring(io.github.yuuarr.flowcast.core.model.Recurring(0, "Langganan musik", TxType.EXPENSE, 55_000, t.wallet("DANA"),
            t.category("Hiburan"), 7, java.time.YearMonth.of(2026, 7), java.time.YearMonth.of(2026, 11)))
        val goal = t.repo.saveGoal(io.github.yuuarr.flowcast.core.model.Goal(0, "Laptop baru", 6_000_000,
            java.time.LocalDate.of(2027, 8, 1), java.time.LocalDate.of(2026, 9, 1)))
        listOf(9 to 400_000L, 10 to 300_000L, 11 to 350_000L).forEach { (m, a) ->
            t.repo.deposit(goal, a, java.time.LocalDate.of(2026, m, 2))
        }
        t.repo.saveGoal(io.github.yuuarr.flowcast.core.model.Goal(0, "Dana darurat", 3_000_000, null, java.time.LocalDate.of(2026, 12, 1)))
        t.repo.saveDebt(io.github.yuuarr.flowcast.core.model.Debt(0, "Dimas", io.github.yuuarr.flowcast.core.model.DebtKind.OWE,
            150_000, "patungan tiket", java.time.LocalDate.of(2026, 12, 20), false, java.time.LocalDate.of(2026, 12, 2)))
        t.repo.saveDebt(io.github.yuuarr.flowcast.core.model.Debt(0, "Ayu", io.github.yuuarr.flowcast.core.model.DebtKind.LENT,
            50_000, "", null, false, java.time.LocalDate.of(2026, 12, 4)))
    }

    private fun planVm() = io.github.yuuarr.flowcast.ui.plan.PlanViewModel(t.repo, MutableStateFlow(25), {}, t.clock)

    private fun shootPlan(name: String, dark: Boolean) {
        demoPlans()
        val vm = planVm()
        compose.setContent {
            FlowcastTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.plan.PlanScreen(vm, {})
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.loaded && vm.state.value.goals.size == 2 && vm.state.value.debts.size == 2 }
        shoot(name)
    }

    @Test fun plan() = shootPlan("plan", dark = false)

    /** Tall render: shows goals, debts and the what-if card below the fold. */
    @Config(qualifiers = "w393dp-h1700dp-xhdpi")
    @Test fun plan_lower() {
        demoPlans()
        val vm = planVm()
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.plan.PlanScreen(vm, {})
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.loaded && vm.state.value.goals.size == 2 && vm.state.value.debts.size == 2 }
        shoot("plan_lower")
    }

    @Test fun plan_dark() = shootPlan("plan_dark", dark = true)

    @Test fun whatif() {
        demoPlans()
        val vm = planVm()
        compose.setContent {
            FlowcastTheme(dark = false) { io.github.yuuarr.flowcast.ui.plan.WhatIfScreen(vm, {}, initialMonthly = "1,5jt") }
        }
        compose.waitUntil(60_000) { vm.state.value.loaded && vm.state.value.averages.months > 0 }
        shoot("whatif")
    }

    @Test fun home_plan() {
        demoPlans()
        val vm = HomeViewModel(t.repo, t.clock)
        val plan = planVm()
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    val p = plan.state.collectAsState().value
                    HomeScreen(vm, {}, {}, {}, {}, {}, userName = "Rina", plan = p)
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.recent.size >= 5 && plan.state.value.loaded }
        shoot("home_plan")
    }

    @Test fun home_notif() {
        demoPlans()
        runBlocking {
            listOf(
                Triple("Pembayaran Berhasil", "Kamu berhasil membayar Rp32.000 ke Warung Padang Sederhana", LocalDateTime.of(2026, 12, 9, 12, 14)),
                Triple("Dana Masuk", "Kamu menerima Rp50.000 dari Ayu", LocalDateTime.of(2026, 12, 9, 9, 2)),
            ).forEach { (title, text, at) ->
                t.repo.addNotifDraft(io.github.yuuarr.flowcast.notify.PaymentNotifications.draft("DANA", title, text, at)!!)
            }
        }
        val vm = HomeViewModel(t.repo, t.clock)
        val plan = planVm()
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    val p = plan.state.collectAsState().value
                    val n = t.repo.notifDrafts().collectAsState(emptyList()).value
                    HomeScreen(vm, {}, {}, {}, {}, {}, userName = "Rina", plan = p, notif = n)
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.recent.size >= 5 && plan.state.value.loaded }
        compose.waitForIdle()
        shoot("home_notif")
    }

    @Test fun whatif_ai() {
        demoPlans()
        val fake = FakeAiProvider(reply = "Dengan cicilan Rp1,5jt, saldomu turun pelan tapi masih positif sampai Juni 2027 " +
            "(sisa sekitar Rp675rb). Ruangnya tipis: satu bulan boros saja bisa bikin minus.\n\n" +
            "Saran: 1) Turunkan jajan Rp100rb/bulan. 2) Tunda setoran Laptop baru sampai cicilan lunas.")
        val vm = io.github.yuuarr.flowcast.ui.plan.PlanViewModel(t.repo, MutableStateFlow(25), {}, t.clock, { fake }, MutableStateFlow(true))
        compose.setContent {
            FlowcastTheme(dark = false) { io.github.yuuarr.flowcast.ui.plan.WhatIfScreen(vm, {}, initialMonthly = "1,5jt") }
        }
        compose.waitUntil(60_000) { vm.state.value.loaded && vm.state.value.averages.months > 0 }
        compose.waitForIdle()
        vm.explainWhatIf(io.github.yuuarr.flowcast.core.Scenario(extraMonthlyExpense = 1_500_000, months = 6))
        compose.waitUntil(60_000) { vm.state.value.ai.whatIf != null }
        compose.onRoot().performTouchInput { swipeUp() }
        shoot("whatif_ai")
    }

    @Test fun plan_ai_budgets() {
        demoPlans()
        val fake = FakeAiProvider(reply = """{"budgets":[
            {"category":"Belanja","limit":900000,"reason":"rata-rata Rp1jt, kurangi sedikit"},
            {"category":"Makan","limit":550000,"reason":"cukup untuk makan harian"},
            {"category":"Minuman & Jajan","limit":60000,"reason":"jaga jajan tetap kecil"}]}""")
        val vm = io.github.yuuarr.flowcast.ui.plan.PlanViewModel(t.repo, MutableStateFlow(25), {}, t.clock, { fake }, MutableStateFlow(true))
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    io.github.yuuarr.flowcast.ui.plan.PlanScreen(vm, {})
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.loaded && vm.state.value.categoryAverages.isNotEmpty() }
        vm.suggestBudgets()
        compose.waitUntil(60_000) { vm.state.value.ai.budgets != null }
        shoot("plan_ai_budgets", dialog = true)
    }

    @Test fun history_calendar() {
        demoData()
        val vm = io.github.yuuarr.flowcast.ui.history.HistoryViewModel(t.repo, t.clock)
        compose.setContent {
            FlowcastTheme(dark = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    val s = vm.state.collectAsState().value
                    io.github.yuuarr.flowcast.ui.history.HistoryContent(s, vm::setMonth, vm::setQuery, vm::selectDay,
                        vm::filterWallet, vm::filterCategory, {}, calendarOn = true)
                }
            }
        }
        compose.waitUntil(60_000) { vm.state.value.dailyExpense.size >= 3 }
        vm.selectDay(java.time.LocalDate.of(2026, 12, 8))
        compose.waitUntil(60_000) { vm.state.value.items.size == 2 }
        shoot("history_calendar")
    }
}
