package app.sound.money

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import app.sound.money.data.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

private fun soundColorScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFFA995E8), onPrimary = Color(0xFF211A35),
        secondary = Color(0xFF82CDB5), onSecondary = Color(0xFF102820),
        tertiary = Color(0xFFF0B99F), background = Color(0xFF171B27),
        onBackground = Color(0xFFF5F2FF), surface = Color(0xFF242A39),
        onSurface = Color(0xFFF5F2FF), surfaceVariant = Color(0xFF30384A),
        onSurfaceVariant = Color(0xFFB8B6C8), primaryContainer = Color(0xFF39445C),
        onPrimaryContainer = Color(0xFFF5F2FF), secondaryContainer = Color(0xFF303B42),
        onSecondaryContainer = Color(0xFFD8F5E9), error = Color(0xFFFF9D9D),
        errorContainer = Color(0xFF512D38), outline = Color(0xFF50576A)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF8064B5), onPrimary = Color.White,
        secondary = Color(0xFF438A73), onSecondary = Color.White,
        tertiary = Color(0xFFC8795D), background = Color(0xFFF8F5FC),
        onBackground = Color(0xFF29243A), surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF29243A), surfaceVariant = Color(0xFFECE5F6),
        onSurfaceVariant = Color(0xFF716B7D), primaryContainer = Color(0xFFDCCCF5),
        onPrimaryContainer = Color(0xFF392B55), secondaryContainer = Color(0xFFBFE8D9),
        onSecondaryContainer = Color(0xFF234B3D), error = Color(0xFFB84D58),
        errorContainer = Color(0xFFF8DDE0), outline = Color(0xFFD9D1E5)
    )
}
fun money(value: Long) = NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(value / 100.0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = Room.databaseBuilder(applicationContext, SoundDatabase::class.java, "sound-finance.db").build()
        val repository = SoundRepository(database, getSharedPreferences("sound-local", MODE_PRIVATE))
        lifecycleScope.launch {
            repository.initializeAndMigrateLegacyData()
            setContent { SoundApp(repository) }
        }
    }
}

@Composable
private fun SoundApp(repository: SoundRepository) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var themeMode by remember { mutableStateOf(context.getSharedPreferences("sound-local", android.content.Context.MODE_PRIVATE).getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<ByteArray?>(null) }
    var pendingBackupPassword by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val bytes = repository.encryptedBackup(pendingBackupPassword).also { pendingBackupPassword = "" }
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Could not create backup file")
                message = "Encrypted backup saved."
            }.onFailure { message = it.message ?: "Backup export failed" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            pendingRestore = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Could not read backup file")
        }.onFailure { message = it.message ?: "Could not open backup" }
    }
    var page by remember { mutableIntStateOf(0) }
    var showMore by remember { mutableStateOf(false) }
    var wallets by remember { mutableStateOf(emptyList<WalletEntity>()) }
    var entries by remember { mutableStateOf(emptyList<TransactionEntity>()) }
    var goals by remember { mutableStateOf(emptyList<SavingsGoalEntity>()) }
    var budgets by remember { mutableStateOf(emptyList<BudgetEntity>()) }
    var showEntry by remember { mutableStateOf(false) }
    var showWallet by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }

    suspend fun refresh() {
        wallets = repository.wallets()
        entries = repository.transactions()
        goals = repository.goals()
        budgets = repository.budgets(java.time.YearMonth.now().toString())
    }
    LaunchedEffect(Unit) { refresh() }
    fun runTask(block: suspend () -> Unit) {
        scope.launch {
            runCatching { block(); refresh() }
                .onFailure { message = it.message ?: "Something went wrong" }
        }
    }

    MaterialTheme(colorScheme = soundColorScheme(darkTheme)) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                if (page == 2) FloatingActionButton(onClick = { showEntry = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White) {
                    Icon(Icons.Default.Add, contentDescription = "Add transaction")
                }
            },
            bottomBar = {
                // Five destinations fit narrow phones. Less-frequent screens live under More.
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    tonalElevation = 8.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    val tabs = listOf(
                        Triple(Icons.Default.Home, "Home", 0),
                        Triple(Icons.Default.AccountBalanceWallet, "Wallets", 1),
                        Triple(Icons.Default.ReceiptLong, "Activity", 2),
                        Triple(Icons.Default.BarChart, "Reports", 3),
                        Triple(Icons.Default.MoreHoriz, "More", 4)
                    )
                    tabs.forEach { tab ->
                        val isMore = tab.third == 4
                        NavigationBarItem(
                            selected = if (isMore) page >= 4 else page == tab.third,
                            onClick = { if (isMore) showMore = true else page = tab.third },
                            icon = { Icon(tab.first, contentDescription = tab.second) },
                            label = { Text(tab.second, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        ) { padding ->
            when (page) {
                0 -> HomeScreen(wallets, entries, Modifier.padding(padding))
                1 -> WalletScreen(wallets, entries, Modifier.padding(padding), onAdd = { showWallet = true }, onTransfer = { showTransfer = true })
                2 -> ActivityScreen(entries, wallets, Modifier.padding(padding), onDelete = { id -> runTask { repository.deleteTransaction(id) } })
                3 -> ReportsScreen(entries, Modifier.padding(padding))
                4 -> BudgetScreen(budgets, entries, Modifier.padding(padding), onSet = { category, amount -> runTask { repository.setBudget(java.time.YearMonth.now().toString(), category, amount) } }, onDelete = { id -> runTask { repository.deleteBudget(id) } })
                5 -> GoalsScreen(goals, Modifier.padding(padding), onAdd = { showGoal = true }, onProgress = { id, amount -> runTask { repository.setGoalProgress(id, amount) } }, onDelete = { id -> runTask { repository.deleteGoal(id) } })
                else -> BackupScreen(Modifier.padding(padding), onExport = { password -> pendingBackupPassword = password; exportLauncher.launch("sound-backup.sndb") }, onImport = { password -> pendingBackupPassword = password; importLauncher.launch(arrayOf("application/octet-stream", "application/*")) })
            }
        }

        if (showMore) {
            AlertDialog(
                onDismissRequest = { showMore = false },
                title = { Text("More") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (mode, label) ->
                                FilterChip(selected = themeMode == mode, onClick = {
                                    themeMode = mode
                                    context.getSharedPreferences("sound-local", android.content.Context.MODE_PRIVATE)
                                        .edit().putString("theme_mode", mode).apply()
                                }, label = { Text(label) })
                            }
                        }

                        OutlinedButton(onClick = { page = 4; showMore = false }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.width(8.dp)); Text("Budget") }
                        OutlinedButton(onClick = { page = 5; showMore = false }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Flag, null); Spacer(Modifier.width(8.dp)); Text("Savings goals") }
                        OutlinedButton(onClick = { page = 6; showMore = false }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Security, null); Spacer(Modifier.width(8.dp)); Text("Backup and restore") }
                    }
                },
                confirmButton = { TextButton(onClick = { showMore = false }) { Text("Close") } }
            )
        }

        if (showEntry) EntryDialog(wallets, onClose = { showEntry = false }) { title, amount, type, category, walletId ->
            runTask {
                if (type == "INCOME") repository.addIncome(title, amount, category, walletId)
                else repository.addExpense(title, amount, category, walletId)
            }
            showEntry = false
        }
        if (showWallet) WalletDialog(onClose = { showWallet = false }) { name, kind, opening ->
            runTask { repository.addWallet(name, kind, opening) }
            showWallet = false
        }
        if (showTransfer) TransferDialog(wallets, onClose = { showTransfer = false }) { amount, from, to ->
            runTask { repository.transfer("Wallet transfer", amount, from, to) }
            showTransfer = false
        }
        if (showGoal) GoalDialog(onClose = { showGoal = false }) { name, target ->
            runTask { repository.addGoal(name, target) }
            showGoal = false
        }

        pendingRestore?.let { bytes ->
            AlertDialog(
                onDismissRequest = { pendingRestore = null },
                title = { Text("Replace local data?") },
                text = { Text("Restoring replaces the wallets, transactions, budgets and goals currently stored on this device. Continue only if this is the backup you intended to restore.") },
                confirmButton = { TextButton(onClick = {
                    pendingRestore = null
                    runTask { repository.restoreEncryptedBackup(bytes, pendingBackupPassword); pendingBackupPassword = ""; message = "Backup restored." }
                }) { Text("Restore") } },
                dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } }
            )
        }
        message?.let { msg ->
            AlertDialog(onDismissRequest = { message = null }, title = { Text("SOUND") }, text = { Text(msg) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
        }
    }
}

@Composable private fun PageHeader(title: String, subtitle: String) {
    Column(Modifier.padding(bottom = 18.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
    }
}
private fun walletBalance(wallet: WalletEntity, entries: List<TransactionEntity>): Long {
    return entries.fold(wallet.openingBalanceMinor) { total, item ->
        when {
            item.type == "INCOME" && item.walletId == wallet.id -> Math.addExact(total, item.amountMinor)
            item.type == "EXPENSE" && item.walletId == wallet.id -> Math.subtractExact(total, item.amountMinor)
            item.type == "TRANSFER" && item.walletId == wallet.id -> Math.subtractExact(total, item.amountMinor)
            item.type == "TRANSFER" && item.destinationWalletId == wallet.id -> Math.addExact(total, item.amountMinor)
            else -> total
        }
    }
}

@Composable private fun HomeScreen(wallets: List<WalletEntity>, entries: List<TransactionEntity>, modifier: Modifier = Modifier) {
    val income = entries.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
    val expense = entries.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
    val wealth = wallets.sumOf { walletBalance(it, entries) }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { PageHeader("Your money", "A calmer view of where it goes") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp)) {
                    Text("TOTAL BALANCE", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
                    Text(money(wealth), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("INCOME", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)); Text(money(income), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold) }
                        Column { Text("EXPENSES", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)); Text(money(expense), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        item { Text("Your wallets", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(wallets.filter { !it.archived }) { wallet ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text(wallet.name, fontWeight = FontWeight.SemiBold); Text(wallet.kind, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(money(walletBalance(wallet, entries)), fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Text("Recent activity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (entries.isEmpty()) item { Text("Add your first transaction to get started.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(entries.take(6), key = { it.id }) { TransactionRow(it) }
    }
}

@Composable private fun WalletScreen(wallets: List<WalletEntity>, entries: List<TransactionEntity>, modifier: Modifier, onAdd: () -> Unit, onTransfer: () -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp)) {
        PageHeader("Wallets", "Track cash, bank accounts and more")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAdd) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("New wallet") }
            OutlinedButton(onClick = onTransfer, enabled = wallets.count { !it.archived } >= 2) { Icon(Icons.Default.SwapHoriz, null); Spacer(Modifier.width(4.dp)); Text("Transfer") }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(wallets.filter { !it.archived }) { wallet ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column { Text(wallet.name, fontWeight = FontWeight.Bold); Text(wallet.kind, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(money(walletBalance(wallet, entries)), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable private fun ActivityScreen(entries: List<TransactionEntity>, wallets: List<WalletEntity>, modifier: Modifier, onDelete: (String) -> Unit) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    val visible = entries.filter { (filter == "ALL" || it.type == filter) && (it.title.contains(search, true) || it.category.contains(search, true)) }
    Column(modifier.fillMaxSize().padding(18.dp)) {
        PageHeader("Activity", "Income, expenses and transfers")
        OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search transactions") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp)
        ) {
            listOf("ALL", "INCOME", "EXPENSE", "TRANSFER").forEach { type ->
                FilterChip(filter == type, { filter = type }, { Text(type) })
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visible, key = { it.id }) { entry ->
                TransactionRow(entry, onDelete = { onDelete(entry.id) }, walletName = wallets.firstOrNull { it.id == entry.walletId }?.name ?: "Wallet")
            }
        }
    }
}

@Composable private fun TransactionRow(entry: TransactionEntity, onDelete: (() -> Unit)? = null, walletName: String = "") {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(if (entry.type == "INCOME") MaterialTheme.colorScheme.secondaryContainer else if (entry.type == "TRANSFER") MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(when (entry.type) { "INCOME" -> Icons.Default.ArrowDownward; "TRANSFER" -> Icons.Default.SwapHoriz; else -> Icons.Default.ArrowUpward }, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold)
                Text(entry.category + if (walletName.isBlank()) "" else " · $walletName", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.End) {
                val prefix = when (entry.type) { "INCOME" -> "+"; "EXPENSE" -> "−"; else -> "↔ " }
                Text(prefix + money(entry.amountMinor), fontWeight = FontWeight.Bold)
                if (onDelete != null) TextButton(onClick = onDelete, contentPadding = PaddingValues(0.dp)) { Text("Delete") }
            }
        }
    }
}

@Composable private fun ReportsScreen(entries: List<TransactionEntity>, modifier: Modifier) {
    var period by remember { mutableStateOf("MONTH") }
    var chartMode by remember { mutableStateOf("TREND") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val now = java.time.YearMonth.now()
    val selected = if (period == "ALL") entries else entries.filter {
        java.time.YearMonth.from(java.time.Instant.ofEpochMilli(it.occurredAtMillis).atZone(java.time.ZoneId.systemDefault())) == now
    }
    val income = selected.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
    val expenses = selected.filter { it.type == "EXPENSE" }
    val total = expenses.sumOf { it.amountMinor }
    val groups = expenses.groupBy { it.category }.mapValues { it.value.sumOf { row -> row.amountMinor } }.toList().sortedByDescending { it.second }
    val palette = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary, Color(0xFF6D9ECF), Color(0xFFD69AB8), Color(0xFFB2A36B)
    )
    val trendMonths = (5 downTo 0).map { now.minusMonths(it.toLong()) }
    val trend = trendMonths.map { month ->
        val rows = entries.filter {
            java.time.YearMonth.from(java.time.Instant.ofEpochMilli(it.occurredAtMillis).atZone(java.time.ZoneId.systemDefault())) == month
        }
        month to (rows.filter { it.type == "INCOME" }.sumOf { it.amountMinor } to rows.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor })
    }
    val categoryRows = selectedCategory?.let { category -> expenses.filter { it.category == category } } ?: emptyList()
    Column(modifier.fillMaxSize().padding(18.dp)) {
        PageHeader("Reports", "Cash flow and spending insights")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(period == "MONTH", { period = "MONTH"; selectedCategory = null }, { Text("This month") })
            FilterChip(period == "ALL", { period = "ALL"; selectedCategory = null }, { Text("All time") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
            SummaryCard("Income", money(income), Modifier.weight(1f))
            SummaryCard("Expenses", money(total), Modifier.weight(1f))
        }
        SummaryCard("Net cash flow", money(income - total), Modifier.fillMaxWidth().padding(top = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)) {
            FilterChip(chartMode == "TREND", { chartMode = "TREND" }, { Icon(Icons.Default.ShowChart, null); Spacer(Modifier.width(4.dp)); Text("Trend") })
            FilterChip(chartMode == "BREAKDOWN", { chartMode = "BREAKDOWN" }, { Icon(Icons.Default.PieChart, null); Spacer(Modifier.width(4.dp)); Text("Breakdown") })
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                if (chartMode == "TREND") {
                    Text("Cash flow trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Monthly income and expenses · last 6 months", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    CashFlowChart(trend)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        ChartLegend("Income", MaterialTheme.colorScheme.primary)
                        ChartLegend("Expenses", MaterialTheme.colorScheme.secondary)
                    }
                } else {
                    Text("Spending breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (groups.isEmpty()) "No expenses in this period yet" else "Where your money went", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (groups.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            SpendingDonut(groups.map { it.second }, total, palette)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                groups.take(5).forEachIndexed { index, item ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(9.dp).background(palette[index % palette.size], CircleShape))
                                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                            Text(item.first, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                            Text(money(item.second), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Text("Spending by category", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        if (groups.isEmpty()) Text("Your category report will appear after you add expenses.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        groups.forEach { (category, amount) ->
            val index = groups.indexOfFirst { it.first == category }
            Card(
                onClick = { selectedCategory = if (selectedCategory == category) null else category },
                colors = CardDefaults.cardColors(containerColor = if (selectedCategory == category) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(category); Text(money(amount), fontWeight = FontWeight.SemiBold) }
                    LinearProgressIndicator(progress = { if (total == 0L) 0f else amount.toFloat() / total }, color = palette[index % palette.size], modifier = Modifier.fillMaxWidth().padding(top = 7.dp))
                }
            }
        }
        if (selectedCategory != null) {
            Text("Transactions · $selectedCategory", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            categoryRows.forEach { row -> Text(row.title + " · " + money(row.amountMinor), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 3.dp)) }
        }
        Text("Transfers are excluded from income and expense totals.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 14.dp, bottom = 16.dp))
    }
}

@Composable private fun ChartLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun CashFlowChart(data: List<Pair<java.time.YearMonth, Pair<Long, Long>>>) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val values = data.flatMap { listOf(it.second.first.toFloat(), it.second.second.toFloat()) }
    val maxValue = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(156.dp)) {
            val left = 8.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 10.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            repeat(4) { index ->
                val y = top + (bottom - top) * index / 3f
                drawLine(grid, androidx.compose.ui.geometry.Offset(left, y), androidx.compose.ui.geometry.Offset(right, y), 1.dp.toPx())
            }
            fun point(index: Int, value: Long): androidx.compose.ui.geometry.Offset {
                val x = if (data.size <= 1) (left + right) / 2f else left + (right - left) * index / (data.size - 1).toFloat()
                val y = bottom - (value.toFloat() / maxValue) * (bottom - top)
                return androidx.compose.ui.geometry.Offset(x, y)
            }
            fun drawSeries(selector: (Pair<Long, Long>) -> Long, color: Color) {
                val path = androidx.compose.ui.graphics.Path()
                data.forEachIndexed { index, item ->
                    val p = point(index, selector(item.second))
                    if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                data.forEachIndexed { index, item -> drawCircle(color, radius = 3.dp.toPx(), center = point(index, selector(item.second))) }
            }
            drawSeries({ it.first }, primary)
            drawSeries({ it.second }, secondary)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            data.forEach { (month, _) ->
                Text(month.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
        }
    }
}

@Composable private fun SpendingDonut(values: List<Long>, total: Long, colors: List<Color>) {
    Box(Modifier.size(142.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            var start = -90f
            values.forEachIndexed { index, value ->
                val sweep = if (total <= 0L) 0f else value.toFloat() / total.toFloat() * 360f
                drawArc(colors[index % colors.size], start, sweep, false, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 20.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Butt))
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(money(total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable private fun SummaryCard(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable private fun GoalsScreen(goals: List<SavingsGoalEntity>, modifier: Modifier, onAdd: () -> Unit, onProgress: (String, Long) -> Unit, onDelete: (String) -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp)) {
        PageHeader("Savings goals", "Small steps toward something meaningful")
        Button(onClick = onAdd) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("New goal") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
            items(goals, key = { it.id }) { goal ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(goal.name, fontWeight = FontWeight.Bold)
                        Text(money(goal.savedMinor) + " saved of " + money(goal.targetMinor), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LinearProgressIndicator(progress = { (goal.savedMinor.toFloat() / goal.targetMinor.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onProgress(goal.id, goal.savedMinor + 10000) }) { Text("Add ₹100") }
                            TextButton(onClick = { onDelete(goal.id) }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun AmountField(value: String, onValue: (String) -> Unit, label: String) {
    OutlinedTextField(value, onValue, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}
private fun minor(text: String) = ((text.toDoubleOrNull() ?: 0.0) * 100).toLong()

@Composable private fun EntryDialog(wallets: List<WalletEntity>, onClose: () -> Unit, onSave: (String, Long, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("EXPENSE") }
    var category by remember { mutableStateOf("Food") }
    var wallet by remember { mutableStateOf(wallets.firstOrNull { !it.archived }?.id ?: "") }
    val categories = if (type == "INCOME") listOf("Salary", "Gift", "Interest", "Other") else listOf("Food", "Travel", "Shopping", "Bills", "Health", "Education", "Other")
    AlertDialog(onDismissRequest = onClose, title = { Text("Add transaction") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(type == "EXPENSE", { type = "EXPENSE"; category = "Food" }, { Text("Expense") }); FilterChip(type == "INCOME", { type = "INCOME"; category = "Salary" }, { Text("Income") }) }
            AmountField(title, { title = it }, "Description")
            AmountField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, "Amount (₹)")
            Text("Category")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { categories.take(4).forEach { FilterChip(category == it, { category = it }, { Text(it) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { categories.drop(4).forEach { FilterChip(category == it, { category = it }, { Text(it) }) } }
            wallets.filter { !it.archived }.forEach { item -> FilterChip(wallet == item.id, { wallet = item.id }, { Text(item.name) }) }
        }
    }, confirmButton = { TextButton(enabled = title.isNotBlank() && minor(amount) > 0 && wallet.isNotBlank(), onClick = { onSave(title, minor(amount), type, category, wallet) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

@Composable private fun WalletDialog(onClose: () -> Unit, onSave: (String, String, Long) -> Unit) {
    var name by remember { mutableStateOf("") }; var kind by remember { mutableStateOf("CASH") }; var opening by remember { mutableStateOf("0") }
    AlertDialog(onDismissRequest = onClose, title = { Text("New wallet") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountField(name, { name = it }, "Wallet name")
            listOf("CASH", "BANK", "SAVINGS", "DIGITAL").chunked(2).forEach { options ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    options.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(option, maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            AmountField(opening, { opening = it.filter { c -> c.isDigit() || c == '.' } }, "Opening balance (₹)")
        }
    }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name, kind, minor(opening)) }) { Text("Create") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

@Composable private fun TransferDialog(wallets: List<WalletEntity>, onClose: () -> Unit, onSave: (Long, String, String) -> Unit) {
    var amount by remember { mutableStateOf("") }; var from by remember { mutableStateOf(wallets.firstOrNull()?.id ?: "") }; var to by remember { mutableStateOf(wallets.getOrNull(1)?.id ?: "") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Transfer money") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, "Amount (₹)")
            Text("From")
            wallets.filter { !it.archived }.forEach { item -> FilterChip(from == item.id, { from = item.id }, { Text(item.name) }) }
            Text("To")
            wallets.filter { !it.archived && it.id != from }.forEach { item -> FilterChip(to == item.id, { to = item.id }, { Text(item.name) }) }
        }
    }, confirmButton = { TextButton(enabled = minor(amount) > 0 && from != to && from.isNotBlank() && to.isNotBlank(), onClick = { onSave(minor(amount), from, to) }) { Text("Transfer") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

@Composable private fun GoalDialog(onClose: () -> Unit, onSave: (String, Long) -> Unit) {
    var name by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("New savings goal") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { AmountField(name, { name = it }, "Goal name"); AmountField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, "Target amount (₹)") }
    }, confirmButton = { TextButton(enabled = name.isNotBlank() && minor(amount) > 0, onClick = { onSave(name, minor(amount)) }) { Text("Create") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}
