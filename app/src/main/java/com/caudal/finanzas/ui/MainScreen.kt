package com.caudal.finanzas.ui

import kotlinx.coroutines.launch
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.caudal.finanzas.AppViewModel
import com.caudal.finanzas.FinanceViewModel
import com.caudal.finanzas.ui.screens.BudgetScreen
import com.caudal.finanzas.ui.screens.HomeScreen
import com.caudal.finanzas.ui.screens.InvestKind
import com.caudal.finanzas.ui.screens.InvestmentsScreen
import com.caudal.finanzas.ui.screens.OnboardingScreen
import com.caudal.finanzas.domain.IncomeMath
import java.time.YearMonth
import com.caudal.finanzas.ui.screens.SettingsScreen
import com.caudal.finanzas.ui.screens.WealthScreen
import com.caudal.finanzas.ui.screens.FutureScreen
import com.caudal.finanzas.ui.screens.ProfileScreen
import com.caudal.finanzas.ui.screens.AccountScreen
import com.caudal.finanzas.ui.screens.InsightsScreen
import com.caudal.finanzas.ui.screens.ChatScreen
import com.caudal.finanzas.ui.screens.SimulatorScreen
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Filled.Home),
    PEPE("Pepe", Icons.Filled.AutoAwesome),
    WEALTH("Patrimonio", Icons.Filled.DonutLarge),
    BUDGET("Presupuesto", Icons.Filled.PieChart),
    INVEST("Inversión", Icons.AutoMirrored.Filled.TrendingUp),
    PROFILE("Perfil", Icons.Filled.Person),
}
private val Tab.barLabel get() = if (this == Tab.BUDGET) "Movimientos" else label
/** Las tres de la barra; las demás se abren desde el menú. */
private val BAR = listOf(Tab.HOME, Tab.PEPE, Tab.BUDGET)

/** Pantallas que se abren por encima de las pestañas. */
enum class Overlay { INSIGHTS, CHAT, SIMULATOR, AGE, PURCHASE, WRAPPED, NEWS, STREAK, MILK, PET, ACTIONS, FORECAST, INBOX, WEEK, LEARN, SEARCH }

/** Lo común a todas las pestañas: márgenes, abrir formularios y los botones de la cabecera. */
data class ScreenArgs(
    val contentPadding: PaddingValues,
    val onEdit: (Editing) -> Unit,
    val headerActions: @Composable () -> Unit,
    /** Abre la pantalla de una cuenta (saldo, movimientos, transferir). */
    val onOpenAccount: (com.caudal.finanzas.data.Account) -> Unit = {},
    /** Abre el análisis, el chat o el simulador. */
    val onOpen: (Overlay) -> Unit = {},
)

@Composable
fun MainScreen(appVm: AppViewModel, activity: FragmentActivity) {
    val vm: FinanceViewModel = viewModel()
    val settings by appVm.settings.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val incomeSources by vm.incomeSources.collectAsStateWithLifecycle()
    val incomes by vm.incomes.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var investKind by rememberSaveable { mutableStateOf(InvestKind.CRYPTO) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showFuture by rememberSaveable { mutableStateOf(false) }
    var openAccount by rememberSaveable { mutableStateOf<Long?>(null) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    var openHolding by rememberSaveable { mutableStateOf<String?>(null) }
    val allExpenses by vm.allExpenses.collectAsStateWithLifecycle()
    val splits by vm.splits.collectAsStateWithLifecycle()
    val planning by vm.planning.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Editing?>(null) }
    var pepeAsk by remember { mutableStateOf<String?>(null) }
    val subscriptions = remember(planning?.data) { planning?.data?.let { d -> com.caudal.finanzas.domain.BillReminders.upcoming(d, d.bills.filter(com.caudal.finanzas.domain.BillReminders::isSubscription)) }.orEmpty() }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var celebrate by remember { mutableStateOf<List<com.caudal.finanzas.domain.Achievement>>(emptyList()) }
    val snackbar = remember { SnackbarHostState() }
    // La vaca que viaja entre pantallas, la hoja de revisar, la isla de confirmación y el menú.
    val stage = remember { com.caudal.finanzas.ui.penny.MascotStage() }
    val stageScope = androidx.compose.runtime.rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var review by rememberSaveable { mutableStateOf(false) }
    var island by remember { mutableStateOf<com.caudal.finanzas.ui.penny.IslandNote?>(null) }
    var burst by remember { mutableStateOf(0) }
    val pepeConfig by vm.pepeKey.config.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // Borrados en bloque: el aviso trae "Deshacer".
    LaunchedEffect(Unit) {
        vm.undo.collect { msg ->
            val r = snackbar.showSnackbar(msg, actionLabel = "Deshacer", duration = androidx.compose.material3.SnackbarDuration.Long)
            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.undoBulkDelete()
        }
    }
    // Permiso para avisarte cuando te acercas a un límite (Android 13+), una vez por sesión.
    val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(settings.onboardingDone, settings.savingStyle) {
        if (settings.onboardingDone && settings.savingStyle >= 0 && android.os.Build.VERSION.SDK_INT >= 33 && !com.caudal.finanzas.payments.Notifier.canNotify(context)) {
            askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Al principio, una vez: objetivos y cuán ahorrador quieres ser (fija los % de cada tipo de gasto).
    LaunchedEffect(settings.onboardingDone, settings.savingStyle) {
        if (settings.onboardingDone && settings.savingStyle < 0 && editing == null) editing = Editing.ProfileForm
    }
    LaunchedEffect(Unit) { vm.newAchievements.collect { celebrate = celebrate + it } }
    // Extracto del banco: elegir el archivo, leerlo y compararlo con lo apuntado.
    val transfersAll by vm.transfers.collectAsStateWithLifecycle()
    val importScope = androidx.compose.runtime.rememberCoroutineScope()
    val pickStatement = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) { editing = null; return@rememberLauncherForActivityResult }
        val name = uri.lastPathSegment.orEmpty()
        val file = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            ?.let { com.caudal.finanzas.domain.StatementParser.parseFile(it, name) }
        val rows = file?.rows.orEmpty()
        if (rows.isEmpty()) {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: ByteArray(0)
            editing = Editing.ImportFailed(com.caudal.finanzas.domain.StatementParser.diagnose(bytes, name))
        } else {
            importScope.launch { editing = vm.openStatement(file!!) }
        }
    }
    // Extracto compartido desde otra app ("Compartir → Ahorra, vaca"): directo a la revisión.
    val sharedStatement by appVm.sharedStatement.collectAsStateWithLifecycle()
    LaunchedEffect(sharedStatement) {
        val (bytes, name) = sharedStatement ?: return@LaunchedEffect
        appVm.sharedStatement.value = null
        val file = runCatching { com.caudal.finanzas.domain.StatementParser.parseFile(bytes, name) }.getOrNull()
        if (file == null || file.rows.isEmpty()) editing = Editing.ImportFailed(com.caudal.finanzas.domain.StatementParser.diagnose(bytes, name))
        else editing = vm.openStatement(file)
    }
    LaunchedEffect(editing) {
        if (editing == Editing.ImportPick) pickStatement.launch(arrayOf("text/*", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "application/octet-stream"))
    }
    // Algo compartido desde otra app (aviso del banco, Tricount, foto de un ticket): se abre el gasto ya rellenado para confirmarlo.
    val shared by appVm.shared.collectAsStateWithLifecycle()
    // Atajos del icono y "+" del widget.
    val request by appVm.openRequest.collectAsStateWithLifecycle()
    var homeRequest by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(request, categories) {
        val r = request ?: return@LaunchedEffect
        if (r == "add") {
            if (categories.isEmpty()) return@LaunchedEffect
            val bank = accounts.firstOrNull { it.id == settings.cardAccountId }?.id ?: accounts.firstOrNull { it.type == com.caudal.finanzas.data.AccountType.BANK }?.id
            editing = Editing.ExpenseForm(com.caudal.finanzas.data.Expense(categoryId = categories.firstOrNull { !it.isSavings }?.id ?: 0, amount = 0.0, epochDay = java.time.LocalDate.now().toEpochDay(), accountId = bank))
        } else if (r == "pepe") tab = Tab.PEPE
        else { tab = Tab.HOME; homeRequest = r }
        appVm.openRequest.value = null
    }
    val reading by appVm.readingTicket.collectAsStateWithLifecycle()
    LaunchedEffect(reading) { if (reading) snackbar.showSnackbar("Leyendo el ticket…") }
    LaunchedEffect(shared, categories, accounts) {
        val s = shared ?: return@LaunchedEffect
        if (categories.isEmpty()) return@LaunchedEffect
        appVm.receiveShared(null)
        val bank = accounts.firstOrNull { it.id == settings.cardAccountId }?.id ?: accounts.firstOrNull { it.type == com.caudal.finanzas.data.AccountType.BANK }?.id
        editing = if (s.income) Editing.IncomeForm(com.caudal.finanzas.data.Income(sourceId = null, amount = s.amount ?: 0.0, note = s.note, epochDay = s.day.toEpochDay(), accountId = bank))
        else {
            val tag = com.caudal.finanzas.domain.Classifier.classify(s.note, allExpenses)
            Editing.ExpenseForm(
                com.caudal.finanzas.data.Expense(
                    categoryId = com.caudal.finanzas.domain.Classifier.bucketFor(tag, categories) ?: categories.firstOrNull { !it.isSavings }?.id ?: 0,
                    amount = s.amount ?: 0.0, note = s.note, epochDay = s.day.toEpochDay(), accountId = bank, tag = tag.name,
                ),
            )
        }
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(
            if (s.amount == null) (if (s.from == "ticket") "No he podido leer el total del ticket: escríbelo tú" else "No he encontrado el importe: escríbelo tú")
            else "Revisa que esté bien y guárdalo",
        )
    }

    CompositionLocalProvider(LocalMoney provides MoneyFormat(settings.currency, settings.hideAmounts), com.caudal.finanzas.ui.penny.LocalMascot provides stage) {
        Box(Modifier.fillMaxSize().appBackground(P)) {
            if (!settings.onboardingDone) {
                OnboardingScreen(vm, onEdit = { editing = it }, onFinish = { appVm.setOnboardingDone(true); tab = Tab.HOME })
            } else {
            // Qué pantalla se ve, como clave: así la transición sabe si vas hacia dentro o vuelves.
            val screen = when {
                showSettings -> "settings"
                showFuture -> "future"
                openHolding != null -> "holding:" + openHolding
                overlay != null -> "overlay:" + overlay!!.name
                openAccount != null -> "account:" + openAccount
                else -> "tabs"
            }
            val reduce = com.caudal.finanzas.ui.Motion.reduced()
            val status = maxOf(WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(), WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
            val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
            // Todo lo que se abre desde el menú.
            val go: (() -> Unit) -> Unit = { action -> menu = false; action() }
            // Qué hay detrás de la hoja de revisar se desenfoca y se aclara.
            val behind by androidx.compose.animation.core.animateFloatAsState(if (review) 1f else 0f, androidx.compose.animation.core.tween(if (reduce) 0 else 260), label = "detrás")
            Box(Modifier.fillMaxSize().then(if (behind > 0.01f) Modifier.blur((14 * behind).dp) else Modifier)) {
            androidx.compose.animation.AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val inMs = com.caudal.finanzas.ui.Motion.ENTER_MS; val outMs = com.caudal.finanzas.ui.Motion.EXIT_MS
                    if (reduce) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                    else if (targetState != "tabs" && (initialState == "tabs" || initialState.length < targetState.length || initialState.startsWith("overlay") && targetState.startsWith("overlay"))) {
                        // Hacia dentro: entra desde la derecha, lo de detrás se aparta un poco.
                        (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(inMs)) { it / 4 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(inMs))) togetherWith
                            (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(outMs)) { -it / 10 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(outMs)))
                    } else {
                        // Volver: sale por la derecha, por donde entró.
                        (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(inMs)) { -it / 10 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(inMs))) togetherWith
                            (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(outMs)) { it / 4 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(outMs)))
                    }
                },
                label = "pantalla",
            ) { shown ->
            if (shown == "settings") {
                BackHandler { showSettings = false }
                SettingsScreen(appVm, vm, activity, onBack = { showSettings = false }, onRepeatSetup = { showSettings = false; appVm.setOnboardingDone(false) })
            } else if (shown == "future") {
                BackHandler { showFuture = false }
                FutureScreen(vm, onEdit = { editing = it }, onBack = { showFuture = false })
            } else if (shown.startsWith("holding:")) {
                BackHandler { openHolding = null }
                com.caudal.finanzas.ui.screens.HoldingDetailScreen(vm, shown.removePrefix("holding:"), settings.dayChanges, onEdit = { editing = it }, onBack = { openHolding = null })
            } else if (shown.startsWith("overlay:")) {
                // Atrás vuelve a la pantalla de la que vienes (Tu futuro → Tu plan, simulador → análisis, tienda → prado).
                BackHandler { overlay = when (overlay) { Overlay.FORECAST, Overlay.WEEK, Overlay.LEARN -> Overlay.ACTIONS; Overlay.SIMULATOR -> Overlay.INSIGHTS; else -> null } }
                val onEdit: (Editing) -> Unit = { editing = it }
                when (Overlay.valueOf(shown.removePrefix("overlay:"))) {
                    Overlay.INSIGHTS -> InsightsScreen(vm, settings, onEdit, onOpen = { overlay = it }, onBack = { overlay = null })
                    Overlay.CHAT -> ChatScreen(vm, onEdit, onBack = { overlay = null })
                    Overlay.SIMULATOR -> SimulatorScreen(vm, onBack = { overlay = Overlay.INSIGHTS })
                    Overlay.PURCHASE -> com.caudal.finanzas.ui.screens.PurchaseScreen(vm, onBack = { overlay = null })
                    Overlay.AGE -> com.caudal.finanzas.ui.screens.FinancialAgeScreen(vm, onEdit, onBack = { overlay = null })
                Overlay.WRAPPED -> com.caudal.finanzas.ui.screens.WrappedScreen(vm, settings.userName, onBack = { overlay = null })
                Overlay.NEWS -> com.caudal.finanzas.ui.screens.NewsScreen(vm, onBack = { overlay = null })
                Overlay.STREAK -> com.caudal.finanzas.ui.screens.StreakScreen(settings, onBack = { overlay = null })
                Overlay.MILK -> {
                    val planning by vm.planning.collectAsStateWithLifecycle()
                    val wallet = com.caudal.finanzas.ui.screens.milkWallet(settings, planning?.achievements?.count { it.unlocked } ?: 0)
                    com.caudal.finanzas.ui.screens.MilkScreen(
                        settings, wallet,
                        onFeed = { vm.feedPet(it, wallet.balance) },
                        onBuy = { vm.buy(it, wallet.balance) },
                        onUse = { if (it.kind == com.caudal.finanzas.domain.ShopKind.STYLE) vm.setStyle(it.id) else vm.setAppIcon(it.id) },
                        onBack = { overlay = null },
                        startTab = 1,
                        onPet = { overlay = Overlay.PET },
                    )
                }
                // Tu plan: nota de salud, acciones con euros, presupuesto sugerido, 6 meses y tu semana.
                Overlay.ACTIONS -> {
                    val planning by vm.planning.collectAsStateWithLifecycle()
                    val money = com.caudal.finanzas.ui.LocalMoney.current
                    planning?.let { p ->
                        val limits = com.caudal.finanzas.domain.Budgeting.parseLimits(settings.tagLimitsRaw)
                        val plan = remember(p.data, limits) { com.caudal.finanzas.domain.ActionPlanner.of(p.data, limits, money::format) }
                        val suggested = remember(p.data) { com.caudal.finanzas.domain.SuggestedBudget.of(p.data) }
                        com.caudal.finanzas.ui.screens.ActionPlanScreen(
                            plan, suggested, remember(p.data) { com.caudal.finanzas.domain.CashFlowHistory.of(p.data) }, remember(p.data) { com.caudal.finanzas.domain.WeekRecaps.of(p.data) },
                            onApplyLimits = { vm.applySuggestedLimits(suggested) },
                            onTarget = { t ->
                                when (t) {
                                    com.caudal.finanzas.domain.ActionTarget.WEALTH -> { overlay = null; tab = Tab.WEALTH }
                                    com.caudal.finanzas.domain.ActionTarget.SUBSCRIPTIONS -> { overlay = null; tab = Tab.HOME; homeRequest = "subs" }
                                    com.caudal.finanzas.domain.ActionTarget.LIMITS -> { overlay = null; tab = Tab.BUDGET }
                                    com.caudal.finanzas.domain.ActionTarget.INSIGHTS -> overlay = Overlay.INSIGHTS
                                    com.caudal.finanzas.domain.ActionTarget.NONE -> {}
                                }
                            },
                            onForecast = { overlay = Overlay.FORECAST },
                            onBack = { overlay = null },
                            states = settings.actionStates, onState = { id, st -> vm.setActionState(id, st) },
                            flow = remember(p.data) { com.caudal.finanzas.domain.MoneyFlows.of(p.data) },
                            onWeek = { overlay = Overlay.WEEK }, onLearn = { overlay = Overlay.LEARN }, lessonsDone = settings.lessonsDone.size,
                        )
                    }
                }
                Overlay.SEARCH -> com.caudal.finanzas.ui.penny.SearchScreen(allExpenses, incomes, onExpense = { editing = Editing.ExpenseForm(it) }, onIncome = { editing = Editing.IncomeForm(it) }, onBack = { overlay = null })
                Overlay.INBOX -> com.caudal.finanzas.ui.screens.InboxScreen(com.caudal.finanzas.domain.Notices.parse(settings.noticesRaw), onClear = { vm.clearNotices() }, onBack = { overlay = null })
                Overlay.LEARN -> com.caudal.finanzas.ui.screens.LearnScreen(settings.lessonsDone, onCorrect = { vm.completeLesson(it) }, onBack = { overlay = null })
                Overlay.WEEK -> {
                    val planning by vm.planning.collectAsStateWithLifecycle()
                    planning?.let { p ->
                        val d = p.data
                        val days = (6 downTo 0).map { d.today.minusDays(it.toLong()) }.map { day ->
                            day to d.spending.filter { it.epochDay == day.toEpochDay() && !com.caudal.finanzas.domain.Budgeting.isFixed(it, d.bills) }.sumOf { it.amount }
                        }
                        val money = com.caudal.finanzas.ui.LocalMoney.current
                        val upcoming = com.caudal.finanzas.domain.BillReminders.upcoming(d).filter { it.daysFrom(d.today) in 0..7 }.map { it.bill.name to money.format(it.bill.amount) }
                        val invested = d.wealth.invested
                        val today = d.stocks.sumOf { s -> s.shares * s.price * ((settings.dayChanges[s.ticker] ?: 0.0) / (100 + (settings.dayChanges[s.ticker] ?: 0.0))) } +
                            d.crypto.sumOf { c -> c.amount * c.price * ((settings.dayChanges[c.symbol] ?: 0.0) / (100 + (settings.dayChanges[c.symbol] ?: 0.0))) }
                        com.caudal.finanzas.ui.screens.WeekStoriesScreen(
                            com.caudal.finanzas.domain.WeekRecaps.of(d), days, d.snapshots.sortedBy { it.epochDay }.takeLast(60).map { it.total } + d.wealth.total,
                            upcoming, if (invested > 0) invested to today else null, onBack = { overlay = Overlay.ACTIONS },
                        )
                    }
                }
                // Tu futuro: patrimonio a 30 años con hitos de vida y probabilidad de llegar a la meta.
                Overlay.FORECAST -> {
                    val planning by vm.planning.collectAsStateWithLifecycle()
                    planning?.let { p ->
                        val base = com.caudal.finanzas.domain.ForecastInput(
                            p.data.wealth.total, p.data.wealth.invested, p.data.monthlyIncome,
                            com.caudal.finanzas.domain.ActionPlanner.averageMonthlySpend(p.data), emptyList(),
                        )
                        com.caudal.finanzas.ui.screens.ForecastScreen(
                            base, com.caudal.finanzas.domain.LifeEvent.parseAll(settings.forecastRaw), settings.forecastTarget,
                            onSave = { e, t -> vm.setForecast(e, t) },
                            onBack = { overlay = Overlay.ACTIONS },
                            eventsB = com.caudal.finanzas.domain.LifeEvent.parseAll(settings.forecastRawB), onSaveB = { vm.setForecastB(it) },
                        )
                    }
                }
                // El prado: la vaca como un juego (darle leche, misiones para ganar más).
                Overlay.PET -> {
                    val planning by vm.planning.collectAsStateWithLifecycle()
                    val pl = planning
                    val wallet = com.caudal.finanzas.ui.screens.milkWallet(settings, pl?.achievements?.count { it.unlocked } ?: 0)
                    val todayDay = java.time.LocalDate.now()
                    val visits = com.caudal.finanzas.domain.Visits.of(com.caudal.finanzas.domain.Visits.parse(settings.visitsRaw), todayDay.toEpochDay())
                    val petToday = pl?.let { p ->
                        val allowance = p.budget?.base?.takeIf { it > 0 }?.let { it / java.time.YearMonth.now().lengthOfMonth() } ?: p.safe.perDay
                        val spent = p.data.spending.filter { !com.caudal.finanzas.domain.Budgeting.isFixed(it, p.data.bills) && it.epochDay == p.data.today.toEpochDay() }.sumOf { it.amount }
                        com.caudal.finanzas.ui.screens.PetToday(spent, allowance)
                    }
                    val quests = buildList {
                        if (pl != null) {
                            val perDay = com.caudal.finanzas.domain.CashPlanner.of(pl.data, settings.bankBuffer)?.perDayBefore ?: 0.0
                            val active = settings.challengeRaw.split('|').takeIf { it.size == 2 }?.let { (id, day) ->
                                com.caudal.finanzas.domain.Challenges.byId(id)?.let { c -> day.toLongOrNull()?.let { com.caudal.finanzas.domain.Challenges.status(pl.data, c, java.time.LocalDate.ofEpochDay(it), perDay) } }
                            }
                            if (active != null && !active.done && active.failedOn == null) {
                                add(com.caudal.finanzas.ui.screens.PetQuest("Reto: ${active.challenge.title}", "Día ${active.day} de ${active.challenge.days}", active.challenge.litres, active.progress.toFloat()))
                            } else com.caudal.finanzas.domain.Challenges.suggest(pl.data).firstOrNull()?.let { c ->
                                add(com.caudal.finanzas.ui.screens.PetQuest("Reto: ${c.title}", c.hint, c.litres, 0f, "Empezar reto") { vm.startChallenge(c.id) })
                            }
                        }
                        visits.nextGoal?.let { g -> add(com.caudal.finanzas.ui.screens.PetQuest("Racha de $g días", "Llevas ${visits.current}. Entra cada día a mirar tus cuentas.", visits.nextReward ?: 0, visits.current / g.toFloat())) }
                        pl?.achievements?.filter { !it.unlocked }?.sortedByDescending { it.progress }?.take(3)?.forEach { a ->
                            add(com.caudal.finanzas.ui.screens.PetQuest("Logro: ${a.title}", a.description, com.caudal.finanzas.domain.Milk.PER_ACHIEVEMENT, a.progress.toFloat()))
                        }
                    }
                    com.caudal.finanzas.ui.screens.PetGameScreen(
                        settings.petHealth, wallet, visits, petToday, quests,
                        onFeed = { vm.feedPet(it, wallet.balance) },
                        onShop = { overlay = Overlay.MILK },
                        onBack = { overlay = null },
                    )
                }
                }
            } else if (shown.startsWith("account:")) {
                BackHandler { openAccount = null }
                AccountScreen(vm, shown.removePrefix("account:").toLong(), onEdit = { editing = it }, onBack = { openAccount = null })
            } else Box(Modifier.fillMaxSize()) {
                if (tab != Tab.HOME) BackHandler { tab = Tab.HOME }

                val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val args = ScreenArgs(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = status + 8.dp, bottom = nav + 104.dp),
                    onEdit = { editing = it },
                    headerActions = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.caudal.finanzas.ui.penny.GlassCircle(
                                if (settings.hideAmounts) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                if (settings.hideAmounts) "Mostrar importes" else "Ocultar importes", size = 44.dp, iconSize = 20.dp,
                            ) { appVm.setHideAmounts(!settings.hideAmounts) }
                            com.caudal.finanzas.ui.penny.GlassCircle(Icons.Filled.Add, "Añadir", size = 44.dp) { editing = Editing.Chooser }
                            com.caudal.finanzas.ui.penny.MenuCircle { menu = true }
                        }
                    },
                    onOpenAccount = { openAccount = it.id },
                    onOpen = { overlay = it },
                )

                androidx.compose.animation.Crossfade(tab, animationSpec = androidx.compose.animation.core.tween(if (reduce) 0 else com.caudal.finanzas.ui.Motion.ENTER_MS), label = "pestaña") { t ->
                when (t) {
                    Tab.HOME -> HomeScreen(
                        vm, settings, args,
                        onOpenSettings = { showSettings = true }, onStartSetup = { appVm.setOnboardingDone(false) },
                        onOpenFuture = { showFuture = true }, onOpenTab = { tab = it }, onOpenInvest = { investKind = it; tab = Tab.INVEST },
                        request = homeRequest, onRequestDone = { homeRequest = null },
                        onHide = { appVm.setHideAmounts(!settings.hideAmounts) }, onPepe = { q -> tab = Tab.PEPE; pepeAsk = q },
                        quickActions = listOf(
                            com.caudal.finanzas.ui.penny.QuickAction("Añadir", Icons.Filled.Add) { editing = Editing.Chooser },
                            com.caudal.finanzas.ui.penny.QuickAction("Mover", Icons.Filled.SwapHoriz) {
                                val from = accounts.firstOrNull { it.id == settings.cardAccountId } ?: accounts.firstOrNull { it.type == com.caudal.finanzas.data.AccountType.BANK } ?: accounts.firstOrNull()
                                editing = if (from == null || accounts.size < 2) Editing.Chooser else Editing.TransferForm(from.id)
                            },
                            com.caudal.finanzas.ui.penny.QuickAction("Dividir", Icons.AutoMirrored.Filled.CallSplit) { editing = Editing.SplitPick },
                            com.caudal.finanzas.ui.penny.QuickAction("Cuentas", Icons.Filled.CreditCard) { tab = Tab.WEALTH },
                        ),
                    )
                    Tab.PEPE -> {
                        val ctx = planning?.let { pl -> com.caudal.finanzas.domain.PepeBot.Ctx(pl.data, com.caudal.finanzas.domain.CashPlanner.of(pl.data, settings.bankBuffer), pl.goals.firstOrNull(), settings.userName, MoneyFormat(settings.currency, settings.hideAmounts)::format) }
                        // Una pregunta que viene de Inicio se hace al llegar.
                        LaunchedEffect(pepeAsk, ctx != null) {
                            val q = pepeAsk ?: return@LaunchedEffect; if (ctx == null) return@LaunchedEffect
                            pepeAsk = null
                            if (q.isNotBlank()) vm.pepe.ask(q) { com.caudal.finanzas.domain.PepeBot.answer(it, ctx) }
                            else com.caudal.finanzas.domain.PepeBot.tips(ctx).firstOrNull()?.let { tip -> if (vm.pepe.items.none { (it as? com.caudal.finanzas.pepe.PepeItem.Said)?.text == tip }) vm.pepe.say(tip) }
                        }
                        com.caudal.finanzas.ui.penny.AssistantScreen(
                            vm.pepe, pepeConfig.hasKey, ctx, subscriptions, status,
                            onReview = { review = true },
                            onSaveGoal = { total, months ->
                                vm.setGoal(null, "Ahorro a ${"%.1f".format(com.caudal.finanzas.ui.penny.ES, months / 12f).removeSuffix(",0")} años", total, java.time.LocalDate.now().plusMonths(months.toLong()))
                                burst++; island = com.caudal.finanzas.ui.penny.IslandNote("Nuevo objetivo", total, "Guardado en Patrimonio")
                            },
                            onSetKey = { showSettings = true }, onHome = { tab = Tab.HOME },
                        )
                    }
                    Tab.WEALTH -> WealthScreen(vm, settings, args, onOpenInvest = { investKind = it; tab = Tab.INVEST }, onStartSetup = { appVm.setOnboardingDone(false) })
                    Tab.BUDGET -> BudgetScreen(vm, settings, args, onOpenFuture = { showFuture = true })
                    Tab.INVEST -> InvestmentsScreen(vm, args, investKind, settings.dayChanges, onKind = { investKind = it }, onOpenHolding = { openHolding = it })
                    Tab.PROFILE -> ProfileScreen(vm, appVm, settings, args)
                }
                }

                androidx.compose.animation.AnimatedVisibility(
                    tab != Tab.PEPE, Modifier.align(Alignment.BottomCenter),
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 }, exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it / 2 },
                ) { BottomBar(tab, onTab = { tab = it }, onSearch = { overlay = Overlay.SEARCH }) }
                if (tab == Tab.HOME || tab == Tab.PEPE) {
                    val unread = com.caudal.finanzas.domain.Notices.parse(settings.noticesRaw).any { it.at > settings.noticesSeenAt }
                    com.caudal.finanzas.ui.penny.TopCircles(status, unread, fade = tab == Tab.HOME, onMenu = { menu = true }, onBell = { vm.noticesSeen(); overlay = Overlay.INBOX })
                }
            }
            }
            }
            if (behind > 0.01f) Box(Modifier.fillMaxSize().background((if (P.isDark) Color.Black else Color(0xFFD3DADD)).copy(alpha = 0.55f * behind)).then(if (review) Modifier.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { review = false } else Modifier))
            val sheetTop = maxOf(status + 150.dp, screenH * 0.36f)
            val spot = when {
                review -> com.caudal.finanzas.ui.penny.CowSpot.REVIEW
                island != null -> com.caudal.finanzas.ui.penny.CowSpot.ISLAND
                screen == "tabs" && tab == Tab.HOME -> com.caudal.finanzas.ui.penny.CowSpot.HOME
                screen == "tabs" && tab == Tab.PEPE -> com.caudal.finanzas.ui.penny.CowSpot.PEPE
                else -> com.caudal.finanzas.ui.penny.CowSpot.AWAY
            }
            val cowMood = when (spot) {
                com.caudal.finanzas.ui.penny.CowSpot.ISLAND -> com.caudal.finanzas.ui.screens.VacaMood.HAPPY
                com.caudal.finanzas.ui.penny.CowSpot.PEPE -> if (vm.pepe.typing) com.caudal.finanzas.ui.screens.VacaMood.THINKING else com.caudal.finanzas.ui.screens.VacaMood.NEUTRAL
                com.caudal.finanzas.ui.penny.CowSpot.REVIEW -> com.caudal.finanzas.ui.screens.VacaMood.THINKING
                else -> stage.homeMood
            }
            com.caudal.finanzas.ui.penny.Island(island, status, onClose = { island = null }, modifier = Modifier.align(Alignment.TopCenter))
            com.caudal.finanzas.ui.penny.TravellingCow(spot, cowMood, stage, status, sheetTop)
            com.caudal.finanzas.ui.penny.ReviewSheet(
                review, subscriptions, java.time.LocalDate.now(), sheetTop,
                onRemove = { gone ->
                    gone.forEach { vm.delete(it) }
                    review = false; burst++
                    island = com.caudal.finanzas.ui.penny.IslandNote(
                        "Te ahorras al año", gone.sumOf { com.caudal.finanzas.domain.Bills.monthly(it) * 12 },
                        if (gone.size == 1) "${gone.first().name}, fuera" else "${gone.size} suscripciones fuera", undo = { gone.forEach { vm.save(it) } },
                    )
                },
                onEdit = { review = false; editing = Editing.BillForm(it) },
                onAll = { review = false; tab = Tab.HOME; homeRequest = "subs" }, onClose = { review = false },
            )
            com.caudal.finanzas.ui.penny.CoinFlight(burst, status + 60.dp, onLanded = { stage.cheer(stageScope) })
            if (menu) com.caudal.finanzas.ui.penny.MenuHub(
                listOf(
                    com.caudal.finanzas.ui.penny.MenuGroup("Tu dinero", listOf(
                        com.caudal.finanzas.ui.penny.MenuEntry("Patrimonio", Icons.Filled.AccountBalanceWallet) { go { tab = Tab.WEALTH } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Inversión", Icons.AutoMirrored.Filled.ShowChart) { go { tab = Tab.INVEST } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Suscripciones", Icons.Filled.Autorenew) { go { tab = Tab.HOME; homeRequest = "subs" } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Próximos cobros", Icons.Filled.CalendarMonth) { go { showFuture = true } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Tu plan", Icons.Filled.TaskAlt) { go { overlay = Overlay.ACTIONS } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Tu futuro", Icons.Filled.Timeline) { go { overlay = Overlay.FORECAST } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Análisis", Icons.Filled.Insights) { go { overlay = Overlay.INSIGHTS } },
                        com.caudal.finanzas.ui.penny.MenuEntry("¿Me lo compro?", Icons.Filled.ShoppingCart) { go { overlay = Overlay.PURCHASE } },
                    )),
                    com.caudal.finanzas.ui.penny.MenuGroup("Tu vaca", listOf(
                        com.caudal.finanzas.ui.penny.MenuEntry("El prado", Icons.Filled.Grass) { go { overlay = Overlay.PET } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Racha", Icons.Filled.LocalFireDepartment) { go { overlay = Overlay.STREAK } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Tienda", Icons.Filled.Storefront) { go { overlay = Overlay.MILK } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Aprende", Icons.Filled.School) { go { overlay = Overlay.LEARN } },
                    )),
                    com.caudal.finanzas.ui.penny.MenuGroup("Y además", listOf(
                        com.caudal.finanzas.ui.penny.MenuEntry("Perfil", Icons.Filled.Person) { go { tab = Tab.PROFILE } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Noticias", Icons.Outlined.Newspaper) { go { overlay = Overlay.NEWS } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Tu semana", Icons.Filled.AutoStories) { go { overlay = Overlay.WEEK } },
                        com.caudal.finanzas.ui.penny.MenuEntry("Ajustes", Icons.Filled.Settings) { go { showSettings = true } },
                    )),
                ),
                onDismiss = { menu = false },
            )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
        }

        val close = { editing = null }
        when (val e = editing) {
            null -> {}
            Editing.Chooser -> AddChooserSheet(onPick = { editing = it }, onDismiss = close, categories, accounts, settings.cardAccountId)
            is Editing.ExpenseForm -> ExpenseSheet(
                e.expense, categories, accounts, settings.currency,
                onSave = { vm.save(it); close() },
                onDelete = if (e.expense.id != 0L) ({ confirm = "este gasto" to { vm.delete(e.expense); close() } }) else null,
                onDismiss = close,
                refundPending = e.expense.id in settings.refundIds,
                onRefund = { vm.setRefund(e.expense.id, it) },
                onNotPayment = if (e.expense.fromCard && e.expense.id != 0L) ({ vm.notAPayment(e.expense); close() }) else null,
                onIsTransfer = { editing = Editing.ConvertTransfer(e.expense) },
                onSplit = if (com.caudal.finanzas.domain.Events.parse(e.expense.rawText) != null) ({ vm.splitEvent(e.expense); close() }) else null,
                hidden = e.expense.id in settings.hiddenIds,
                onHide = { vm.setHidden(e.expense, it) },
                onSplitTags = { editing = Editing.SplitTags(e.expense) },
                onRule = { editing = Editing.RuleForm(e.expense.note, com.caudal.finanzas.domain.SpendTag.of(e.expense.tag)) },
                onOwed = {
                    val known = com.caudal.finanzas.domain.Debts.people(com.caudal.finanzas.domain.Debts.parse(settings.debtsRaw), com.caudal.finanzas.domain.Debts.parseTricount(settings.tricountRaw))
                    editing = Editing.DebtForm(
                        com.caudal.finanzas.domain.Debt(0, known.firstOrNull() ?: "", e.expense.amount / 2, e.expense.note, e.expense.epochDay, e.expense.id),
                        e.expense.amount,
                    )
                },
            )
            is Editing.AccountForm -> AccountSheet(
                e.account, settings.currency,
                onSave = { vm.save(it); close() },
                onDelete = if (e.account.id != 0L) ({ confirm = "\"${e.account.name}\"" to { vm.delete(e.account); close() } }) else null,
                onDismiss = close,
                hiddenFromWorth = e.account.id in settings.hiddenAccounts,
                onHideFromWorth = { vm.setHiddenAccount(e.account.id, it) },
            )
            Editing.CoinSearch -> CoinSearchSheet(vm::searchCoins, onPick = { c ->
                editing = Editing.CryptoForm(com.caudal.finanzas.data.CryptoHolding(coinId = c.id, symbol = c.symbol, name = c.name, amount = 0.0, avgBuyPrice = 0.0))
            }, onDismiss = close)
            is Editing.CryptoForm -> CryptoSheet(
                e.holding, settings.currency, vm::cryptoPrice,
                onSave = { vm.save(it); close() },
                onDelete = if (e.holding.id != 0L) ({ confirm = e.holding.name to { vm.delete(e.holding); close() } }) else null,
                onDismiss = close,
            )
            is Editing.StockForm -> StockSheet(
                e.holding, settings.currency,
                onSave = { s, fetch -> vm.save(s, fetch); close() },
                onDelete = if (e.holding.id != 0L) ({ confirm = e.holding.ticker to { vm.delete(e.holding); close() } }) else null,
                onDismiss = close,
            )
            Editing.Income -> MonthlyIncomeSheet(settings.monthlyIncome, settings.currency, onSave = { appVm.setIncome(it); close() }, onDismiss = close)
            Editing.Categories -> CategoriesSheet(categories, onSave = { vm.saveCategories(it); close() }, onDismiss = close)
            is Editing.TransferForm -> TransferSheet(e.fromAccountId, accounts, settings.currency, onSave = { vm.save(it); close() }, onDismiss = close)
            is Editing.QuickEntry -> QuickEntrySheet(
                e.text, allExpenses, accounts,
                defaultAccountId = accounts.firstOrNull { it.id == settings.cardAccountId }?.id ?: planning?.bankPlan?.main?.id,
                onSave = { list, acc -> vm.saveParsed(list, acc); close() }, onDismiss = close,
            )
            is Editing.SplitForm -> {
                val current = splits.firstOrNull { it.expenseId == e.expense.id }
                SplitSheet(
                    e.expense, current, onSave = { vm.save(it); close() },
                    onDelete = current?.let { c -> { vm.delete(c); close() } }, onDismiss = close,
                )
            }
            Editing.SplitPick -> com.caudal.finanzas.ui.penny.SplitPickSheet(
                allExpenses.filter { x -> categories.none { it.id == x.categoryId && it.isSavings } }.sortedWith(compareByDescending<com.caudal.finanzas.data.Expense> { it.epochDay }.thenByDescending { it.createdAt }).take(12),
                onPick = { editing = Editing.SplitForm(it) }, onDismiss = close,
            )
            Editing.BankPlanForm -> BankPlanSheet(
                accounts, planning?.bankPlan?.main?.id, planning?.bankPlan?.target?.id, settings.bankSavePct,
                onSave = { m, t, pc -> vm.setBankPlan(m, t, pc); close() }, onDismiss = close,
            )
            is Editing.GoalForm -> {
                val g = e.index?.let { planning?.goalList?.getOrNull(it) }
                com.caudal.finanzas.ui.screens.GoalSheet(
                    g?.name ?: "", g?.target ?: 0.0, g?.deadline, settings.currency,
                    onSave = { n, t, dl -> vm.setGoal(e.index, n, t, dl); close() },
                    onDelete = if (g != null) ({ vm.deleteGoal(e.index!!); close() }) else null,
                    onDismiss = close,
                )
            }
            is Editing.ConvertTransfer -> ConvertTransferSheet(e.expense, accounts, onConvert = { to -> vm.convertToTransfer(e.expense, to); close() }, onDismiss = close)
            is Editing.DebtForm -> com.caudal.finanzas.ui.screens.DebtSheet(
                e.debt, e.total,
                com.caudal.finanzas.domain.Debts.people(com.caudal.finanzas.domain.Debts.parse(settings.debtsRaw), com.caudal.finanzas.domain.Debts.parseTricount(settings.tricountRaw)),
                settings.currency,
                onSave = { vm.saveDebt(it); close() },
                onDelete = if (e.debt.id != 0L) ({ vm.deleteDebt(e.debt.id); close() }) else null,
                onDismiss = close,
            )
            is Editing.TricountForm -> com.caudal.finanzas.ui.screens.TricountSheet(
                e.person, com.caudal.finanzas.domain.Debts.parseTricount(settings.tricountRaw).entries.firstOrNull { it.key.equals(e.person, true) }?.value,
                settings.currency, onSave = { p, a -> vm.setTricount(p, a); close() }, onDismiss = close,
            )
            is Editing.ExpectedIncome -> com.caudal.finanzas.ui.screens.ExpectedIncomeSheet(
                e.source, e.month, settings.expectedIncome[IncomeMath.key(e.source.id, e.month)],
                IncomeMath.variableAverage(e.source, incomes, e.month), settings.currency,
                onSave = { vm.setExpectedIncome(e.source, e.month, it); close() }, onDismiss = close,
            )
            is Editing.TagDetail -> {
                val month by vm.month.collectAsStateWithLifecycle()
                TagDetailSheet(
                    e.tag, month, allExpenses.filter { x -> categories.none { it.id == x.categoryId && it.isSavings } }, accounts,
                    planning?.budget?.items?.firstOrNull { it.tag == e.tag }?.monthly,
                    onOpenExpense = { editing = Editing.ExpenseForm(it) },
                    onSetLimit = { editing = Editing.TagLimitForm(e.tag) },
                    onDismiss = close,
                )
            }
            is Editing.TagLimitForm -> com.caudal.finanzas.ui.screens.TagLimitSheet(
                e.tag, planning?.limits?.get(e.tag), settings.currency,
                onSave = { vm.setTagLimit(e.tag, it); close() },
                onAuto = { vm.setTagLimit(e.tag, null); close() }, onDismiss = close,
                rollover = e.tag.name in settings.rolloverTags, onRollover = { vm.setRollover(e.tag, it) },
            )
            is Editing.SplitTags -> com.caudal.finanzas.ui.screens.SplitTagsSheet(e.expense, onSave = { vm.splitByTag(e.expense, it); close() }, onDismiss = close)
            is Editing.RuleForm -> com.caudal.finanzas.ui.screens.RuleSheet(e.text, e.tag, onSave = { vm.addRule(it); close() }, onDismiss = close)
            Editing.Rules -> com.caudal.finanzas.ui.screens.RulesSheet(
                com.caudal.finanzas.domain.SpendRules.parse(settings.rulesRaw), onAdd = { editing = Editing.RuleForm("", null) },
                onRemove = { vm.removeRule(it) }, onDismiss = close,
            )
            Editing.Review -> {
                val all by vm.allExpenses.collectAsStateWithLifecycle()
                val pending = com.caudal.finanzas.domain.ReviewQueue.pending(all, settings.reviewedAt)
                com.caudal.finanzas.ui.screens.ReviewSheet(
                    pending, onTag = { x, t -> vm.bulkTag(listOf(x.id), t) }, onOpen = { editing = Editing.ExpenseForm(it) },
                    onDone = { vm.markAllReviewed(); close() }, onDismiss = close,
                )
            }
            Editing.ProfileForm -> com.caudal.finanzas.ui.screens.SavingProfileSheet(
                settings.savingStyle, settings.lifeGoals, settings.bankBuffer, onSave = { st, g, b -> vm.setSavingProfile(st, g); vm.setBankBuffer(b); close() }, onDismiss = close,
            )
            Editing.AgeForm -> com.caudal.finanzas.ui.screens.AgeSheet(settings.birthYear, onSave = { vm.setBirthYear(it); close() }, onDismiss = close)
            Editing.PlanForm -> PlanSheet(settings.planName, settings.planReserve, settings.currency, onSave = { n, a -> vm.setPlan(n, a); close() }, onDismiss = close)
            is Editing.BalanceForm -> BalanceSheet(e.account, settings.currency, onSave = { vm.setBalance(e.account, it); close() }, onDismiss = close)
            Editing.ImportPick -> {}
            is Editing.ImportFailed -> com.caudal.finanzas.ui.FormSheet("No he podido leer el extracto", close, primary = "Entendido", onPrimary = close) {
                Text(e.reason, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = P.ink)
            }
            is Editing.ImportReview -> com.caudal.finanzas.ui.screens.ImportStatementSheet(
                e.compare, accounts,
                e.accountId ?: accounts.firstOrNull { it.id == settings.cardAccountId }?.id ?: accounts.firstOrNull { it.type == com.caudal.finanzas.data.AccountType.BANK }?.id,
                balanceBefore = e.balanceBefore,
                onImport = { rows, acc, _ -> vm.importStatement(rows, acc, null); close() },
                onRemoveRepeated = { ex, inc -> vm.removeRepeated(ex, inc); close() },
                onSetBalance = { a, b -> vm.setBalance(a, b) },
                onDismiss = close,
            )
            Editing.TripForm -> com.caudal.finanzas.ui.screens.TripSheet(settings.currency, onStart = { n, b, d -> vm.startTrip(n, b, d); close() }, onDismiss = close)
            is Editing.BillForm -> BillSheet(
                e.bill, categories, accounts, settings.currency,
                onSave = { b, payNow -> vm.saveBill(b, payNow); close() },
                onDelete = if (e.bill.id != 0L) ({ confirm = "\"${e.bill.name}\"" to { vm.delete(e.bill); close() } }) else null,
                onDismiss = close,
            )
            is Editing.IncomeSourceForm -> IncomeSourceSheet(
                e.source, accounts,
                average = if (e.source.id != 0L) IncomeMath.variableAverage(e.source, incomes, YearMonth.now()) else null,
                currency = settings.currency,
                onSave = { vm.save(it); close() },
                onDelete = if (e.source.id != 0L) ({ confirm = "\"${e.source.name}\"" to { vm.delete(e.source); close() } }) else null,
                onDismiss = close,
            )
            is Editing.IncomeForm -> IncomeSheet(
                e.income, incomeSources.firstOrNull { it.id == e.income.sourceId }, accounts, settings.currency,
                onSave = { vm.save(it); close() },
                onDelete = if (e.income.id != 0L) ({ confirm = "este cobro" to { vm.delete(e.income); close() } }) else null,
                onDismiss = close,
            )
        }
        confirm?.let { (what, action) -> ConfirmDeleteDialog(what, onConfirm = action, onDismiss = { confirm = null }) }
        if (celebrate.isNotEmpty()) AchievementDialog(celebrate, onDismiss = { celebrate = emptyList() })
    }
}

/** Barra de cristal con tres pestañas y, aparte, el buscador. La pastilla gris viaja de una a otra. */
@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val p = P
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val index = BAR.indexOf(tab)
    Row(
        // El contenido se funde con el fondo antes de llegar a la barra.
        modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to p.bg.copy(alpha = 0f), 0.6f to p.bg.copy(alpha = 0.85f), 1f to p.bg))
            .navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).widthIn(max = 420.dp).glass(CircleShape).height(62.dp).padding(5.dp).selectableGroup()) {
            val w = maxWidth / BAR.size
            val x by androidx.compose.animation.core.animateDpAsState(w * index.coerceAtLeast(0), androidx.compose.animation.core.spring(0.78f, 320f), label = "pastilla")
            if (index >= 0) Box(Modifier.offset(x = x).size(w, 52.dp).clip(CircleShape).background(if (p.isDark) p.chip else Color(0xFFE5E5E5)))
            Row(Modifier.fillMaxSize()) {
                BAR.forEach { t ->
                    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Box(
                        Modifier.weight(1f).fillMaxHeight().pressScale(source, 0.9f)
                            .selectable(selected = t == tab, interactionSource = source, indication = null, role = androidx.compose.ui.semantics.Role.Tab) {
                                if (t != tab) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                onTab(t)
                            }.semantics { contentDescription = t.barLabel },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (t) {
                            Tab.HOME -> Icon(Icons.Filled.Home, null, Modifier.size(26.dp), tint = p.ink)
                            // Una cabecita negra con dos ojos: Pepe y la vaca.
                            Tab.PEPE -> androidx.compose.foundation.Canvas(Modifier.size(28.dp, 24.dp)) {
                                val u = size.width / 28f; val o = androidx.compose.ui.geometry.Offset(0f, 0f)
                                drawOval(p.ink, androidx.compose.ui.geometry.Offset(0f, 5 * u), androidx.compose.ui.geometry.Size(9 * u, 6 * u)); drawOval(p.ink, androidx.compose.ui.geometry.Offset(19 * u, 5 * u), androidx.compose.ui.geometry.Size(9 * u, 6 * u))
                                drawRoundRect(p.ink, androidx.compose.ui.geometry.Offset(4 * u, 1 * u) + o, androidx.compose.ui.geometry.Size(20 * u, 22 * u), androidx.compose.ui.geometry.CornerRadius(10 * u))
                                val eye = androidx.compose.ui.geometry.Size(3.4f * u, 6 * u)
                                drawOval(p.card, androidx.compose.ui.geometry.Offset(9 * u, 7 * u), eye); drawOval(p.card, androidx.compose.ui.geometry.Offset(15.6f * u, 7 * u), eye)
                            }
                            else -> androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
                                val b = size.width / 24f
                                listOf(9f, 15f, 21f).forEachIndexed { i, h -> drawRoundRect(p.ink, androidx.compose.ui.geometry.Offset((2 + i * 7.5f) * b, (22 - h) * b), androidx.compose.ui.geometry.Size(5 * b, h * b), androidx.compose.ui.geometry.CornerRadius(2.5f * b)) }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        com.caudal.finanzas.ui.penny.GlassCircle(Icons.Filled.Search, "Buscar", size = 62.dp, iconSize = 25.dp, onClick = onSearch)
    }
}

/** Celebración cuando se consigue un logro nuevo. */
@Composable
private fun AchievementDialog(list: List<com.caudal.finanzas.domain.Achievement>, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = P.card,
        icon = { com.caudal.finanzas.ui.screens.AchievementBadge(list.first(), 72.dp) },
        title = { Text(if (list.size == 1) "¡Nuevo logro!" else "¡${list.size} logros nuevos!", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                list.take(4).forEach { a ->
                    Text(a.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = P.ink)
                    Text("${a.description} · +${a.points} pts", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = P.muted)
                    Spacer(Modifier.height(8.dp))
                }
                if (list.size > 4) Text("y ${list.size - 4} más en tu perfil", color = P.muted)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("¡Genial!", color = P.accent, fontWeight = FontWeight.Bold) } },
    )
}
