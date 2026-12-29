package app.sound.money

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import app.sound.money.data.BudgetEntity
import app.sound.money.data.TransactionEntity
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun BudgetScreen(
    budgets: List<BudgetEntity>,
    entries: List<TransactionEntity>,
    modifier: Modifier,
    onSet: (String, Long) -> Unit,
    onDelete: (String) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    val month = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))
    val spentByCategory = entries.filter { it.type == "EXPENSE" }.groupBy { it.category }
        .mapValues { (_, rows) -> rows.filter { java.time.Instant.ofEpochMilli(it.occurredAtMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString().startsWith(month) }.sumOf { it.amountMinor } }
    Column(modifier.fillMaxSize().padding(18.dp)) {
        Text("Budgets", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Category limits for $month", color = Color.Gray)
        Button(onClick = { showAdd = true }, modifier = Modifier.padding(top = 12.dp)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("Add category budget") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
            items(budgets, key = { it.id }) { budget ->
                val spent = spentByCategory[budget.category] ?: 0L
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(budget.category, fontWeight = FontWeight.Bold)
                            Text(money(spent) + " / " + money(budget.limitMinor))
                        }
                        LinearProgressIndicator(progress = { (spent.toFloat() / budget.limitMinor.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp))
                        TextButton(onClick = { onDelete(budget.id) }) { Text("Remove budget") }
                    }
                }
            }
        }
        if (budgets.isEmpty()) Text("No category budgets yet. Add a limit to start tracking.", color = Color.Gray, modifier = Modifier.padding(top = 12.dp))
    }
    if (showAdd) BudgetDialog(
        existing = budgets.map { it.category }.toSet(),
        onClose = { showAdd = false },
        onSave = { category, amount -> onSet(category, amount); showAdd = false }
    )
}

@Composable private fun BudgetDialog(existing: Set<String>, onClose: () -> Unit, onSave: (String, Long) -> Unit) {
    var category by remember { mutableStateOf("Food") }
    var amount by remember { mutableStateOf("") }
    val options = listOf("Food", "Travel", "Shopping", "Bills", "Health", "Education", "Other").filterNot { it in existing }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Category budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { item -> FilterChip(category == item, { category = item }, { Text(item) }) }
                OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Monthly limit (₹)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = category !in existing && ((amount.toDoubleOrNull() ?: 0.0) > 0), onClick = { onSave(category, ((amount.toDoubleOrNull() ?: 0.0) * 100).toLong()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
