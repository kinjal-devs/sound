package app.sound.money

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val Green = Color(0xFF246B4A)
private val Ink = Color(0xFF1B2922)
private val Muted = Color(0xFF75827A)
private val Paper = Color(0xFFF3F6F2)
private fun cash(cents: Long) = "₹" + String.format(Locale("en","IN"), "%,.2f", cents / 100.0)

data class Tx(val id: Long, val title: String, val cents: Long, val type: String, val category: String, val wallet: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SoundApp(getSharedPreferences("sound-local", Context.MODE_PRIVATE)) }
    }
}

@Composable
fun SoundApp(prefs: android.content.SharedPreferences) {
    var tx by remember { mutableStateOf(load(prefs)) }
    var page by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var budget by remember { mutableStateOf(prefs.getString("budget", "0") ?: "0") }
    var goal by remember { mutableStateOf(prefs.getString("goal", "") ?: "") }
    var target by remember { mutableStateOf(prefs.getString("target", "0") ?: "0") }
    fun persist(list: List<Tx>) { tx = list; save(prefs, list) }
    MaterialTheme(colorScheme = lightColorScheme(primary=Green, background=Paper, surface=Color.White, onSurface=Ink)) {
        Scaffold(
            containerColor=Paper,
            floatingActionButton={ if(page<2) FloatingActionButton(onClick={showAdd=true},containerColor=Green,contentColor=Color.White){Icon(Icons.Default.Add,null)} },
            bottomBar={ NavigationBar(containerColor=Color.White) {
                listOf(Icons.Default.Home to "Home",Icons.Default.ReceiptLong to "Activity",Icons.Default.PieChart to "Budget",Icons.Default.Flag to "Goals",Icons.Default.Shield to "Privacy").forEachIndexed { i,p ->
                    NavigationBarItem(selected=page==i,onClick={page=i},icon={Icon(p.first,null)},label={Text(p.second)})
                }
            }}
        ) { padding ->
            when(page) {
                0 -> Home(tx, Modifier.padding(padding))
                1 -> Activity(tx, Modifier.padding(padding), onDelete={item -> persist(tx.filterNot { it.id==item.id })})
                2 -> BudgetPage(tx, budget, { budget=it; prefs.edit().putString("budget",it).apply() }, Modifier.padding(padding))
                3 -> GoalPage(goal,target,{goal=it;prefs.edit().putString("goal",it).apply()},{target=it;prefs.edit().putString("target",it).apply()},Modifier.padding(padding))
                else -> PrivacyPage(tx.size, Modifier.padding(padding))
            }
        }
        if(showAdd) AddDialog(onClose={showAdd=false}) { title,amount,type,category,wallet ->
            persist(listOf(Tx(System.currentTimeMillis(),title,amount,type,category,wallet))+tx)
            showAdd=false
        }
    }
}

private fun load(prefs: android.content.SharedPreferences): List<Tx> {
    val arr = try { JSONArray(prefs.getString("transactions","[]")) } catch (_: Exception) { JSONArray() }
    return (0 until arr.length()).mapNotNull { i ->
        try { val o=arr.getJSONObject(i); Tx(o.getLong("id"),o.getString("title"),o.getLong("cents"),o.getString("type"),o.getString("category"),o.getString("wallet")) } catch (_: Exception) { null }
    }
}
private fun save(prefs: android.content.SharedPreferences, list: List<Tx>) {
    val arr=JSONArray()
    list.forEach { t -> arr.put(JSONObject().put("id",t.id).put("title",t.title).put("cents",t.cents).put("type",t.type).put("category",t.category).put("wallet",t.wallet)) }
    prefs.edit().putString("transactions",arr.toString()).apply()
}

@Composable private fun Header(title:String, subtitle:String, modifier:Modifier=Modifier) {
    Column(modifier.padding(bottom=16.dp)) { Text(title,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,color=Ink); Text(subtitle,color=Muted) }
}
@Composable private fun Home(tx:List<Tx>, modifier:Modifier=Modifier) {
    val income=tx.filter{it.type=="INCOME"}.sumOf{it.cents}
    val expense=tx.filter{it.type=="EXPENSE"}.sumOf{it.cents}
    LazyColumn(modifier.fillMaxSize().padding(horizontal=18.dp),contentPadding=PaddingValues(top=24.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Header("Your money","A calmer view of where it goes") }
        item {
            Card(colors=CardDefaults.cardColors(containerColor=Ink),shape=RoundedCornerShape(26.dp),modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp)) {
                    Text("TOTAL BALANCE",color=Color.LightGray,style=MaterialTheme.typography.labelMedium)
                    Text(cash(income-expense),color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Column { Text("INCOME",color=Color.LightGray); Text(cash(income),color=Color(0xFF9BE0B2),fontWeight=FontWeight.Bold) }
                        Column { Text("EXPENSES",color=Color.LightGray); Text(cash(expense),color=Color(0xFFFFB7A6),fontWeight=FontWeight.Bold) }
                    }
                }
            }
        }
        item { Text("Cash flow",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
        item {
            Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text("Income",color=Green); Text("Expenses",color=Color(0xFFC36A54)) }
                    val total=(income+expense).coerceAtLeast(1).toFloat()
                    Row(Modifier.fillMaxWidth().height(14.dp).padding(top=4.dp).background(Color(0xFFFFE7E0),CircleShape)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(income/total).background(Green,CircleShape))
                    }
                    Text("All-time · "+tx.size+" transactions",color=Muted,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=10.dp))
                }
            }
        }
        item { Text("Recent activity",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
        if(tx.isEmpty()) item { Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(18.dp)){Icon(Icons.Default.AutoGraph,null,tint=Green);Text("Your story starts here",fontWeight=FontWeight.Bold);Text("Tap + to add your first transaction.",color=Muted)}} }
        items(tx.take(5)) { TxRow(it) }
    }
}
@Composable private fun Activity(tx:List<Tx>,modifier:Modifier=Modifier,onDelete:(Tx)->Unit) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    val visible=tx.filter{(filter=="ALL"||it.type==filter)&&(it.title.contains(search,true)||it.category.contains(search,true))}
    Column(modifier.fillMaxSize().padding(18.dp)) {
        Header("Activity","Every transaction in one place")
        OutlinedTextField(search,{search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search")},leadingIcon={Icon(Icons.Default.Search,null)})
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.padding(vertical=10.dp)) { listOf("ALL","INCOME","EXPENSE").forEach { FilterChip(filter==it,{filter=it},{Text(it)}) } }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(visible,key={it.id}) { TxRow(it){onDelete(it)} } }
    }
}
@Composable private fun TxRow(t:Tx,onDelete:(()->Unit)?=null) {
    Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(17.dp),modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(if(t.type=="INCOME")Color(0xFFDDEFE4) else Color(0xFFFFE8E1),CircleShape),contentAlignment=Alignment.Center) { Icon(if(t.type=="INCOME")Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,null,tint=if(t.type=="INCOME")Green else Color(0xFFC36A54)) }
            Column(Modifier.weight(1f).padding(start=12.dp)) { Text(t.title,fontWeight=FontWeight.SemiBold); Text(t.category+" · "+t.wallet,color=Muted,style=MaterialTheme.typography.bodySmall) }
            Column(horizontalAlignment=Alignment.End) {
                Text((if(t.type=="INCOME")"+" else "−")+cash(t.cents),fontWeight=FontWeight.Bold)
                if(onDelete!=null) TextButton(onClick=onDelete,contentPadding=PaddingValues(0.dp)){Text("Delete",color=Color(0xFFB45B4B))}
            }
        }
    }
}
@Composable private fun BudgetPage(tx:List<Tx>,budget:String,onBudget:(String)->Unit,modifier:Modifier=Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Header("Budget","Set a monthly spending target")
        OutlinedTextField(budget,onBudget,label={Text("Monthly budget (₹)")},modifier=Modifier.fillMaxWidth())
        val spent=tx.filter{it.type=="EXPENSE"}.sumOf{it.cents}
        val limit=(budget.toLongOrNull()?:0)*100
        Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp),modifier=Modifier.padding(top=16.dp).fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("Tracked spending",color=Muted)
                Text(cash(spent),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                Text("Budget: "+cash(limit),color=Muted)
                LinearProgressIndicator(progress={(spent.toFloat()/limit.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().padding(top=12.dp))
                Text("This initial budget view totals recorded expenses. Category budgets and month selectors are planned next.",color=Muted,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=10.dp))
            }
        }
    }
}
@Composable private fun GoalPage(goal:String,target:String,onGoal:(String)->Unit,onTarget:(String)->Unit,modifier:Modifier=Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Header("Savings goal","Keep a meaningful target in view")
        OutlinedTextField(goal,onGoal,label={Text("What are you saving for?")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(target,onTarget,label={Text("Target amount (₹)")},modifier=Modifier.fillMaxWidth().padding(top=8.dp))
        Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp),modifier=Modifier.padding(top=16.dp).fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) { Text("Your goal",color=Muted); Text(if(goal.isBlank())"Add a goal above" else goal,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold); Text("Target: ₹"+target, color=Muted) }
        }
        Text("Multiple goals and contribution history are planned for the next update.",color=Muted,modifier=Modifier.padding(top=12.dp))
    }
}
@Composable private fun PrivacyPage(count:Int,modifier:Modifier=Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Header("Privacy","Your finances stay on your device")
        Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Shield,null,tint=Green,modifier=Modifier.size(34.dp))
                Text("Offline by default",fontWeight=FontWeight.Bold)
                Text("No internet permission, account, advertising, analytics or bank connection.",color=Muted)
                Divider()
                Text(count.toString()+" transactions stored locally",fontWeight=FontWeight.SemiBold)
                Text("Records are stored in app-private local preferences. Backup and restore tools are a release blocker before treating this as a finished finance app.",color=Muted)
            }
        }
        Text("SOUND · 1.0.0",color=Muted,modifier=Modifier.padding(top=18.dp))
    }
}
@Composable private fun AddDialog(onClose:()->Unit,onSave:(String,Long,String,String,String)->Unit) {
    var title by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var type by remember{mutableStateOf("EXPENSE")};var category by remember{mutableStateOf("Food")};var wallet by remember{mutableStateOf("Cash")}
    val cats=if(type=="INCOME")listOf("Salary","Gift","Interest","Other")else listOf("Food","Travel","Shopping","Bills","Health","Education","Other")
    AlertDialog(onDismissRequest=onClose,title={Text("Add transaction")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){FilterChip(type=="EXPENSE",{type="EXPENSE";category="Food"},{Text("Expense")});FilterChip(type=="INCOME",{type="INCOME";category="Salary"},{Text("Income")})}
        OutlinedTextField(title,{title=it},label={Text("Description")},singleLine=true)
        OutlinedTextField(amount,{amount=it.filter{c->c.isDigit()||c=='.'}},label={Text("Amount in ₹")},singleLine=true)
        Text("Category",style=MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){cats.take(4).forEach{FilterChip(category==it,{category=it},{Text(it)})}}
        Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){cats.drop(4).forEach{FilterChip(category==it,{category=it},{Text(it)})}}
        OutlinedTextField(wallet,{wallet=it},label={Text("Wallet / account")},singleLine=true)
    }},confirmButton={TextButton(onClick={val cents=((amount.toDoubleOrNull()?:0.0)*100).toLong();if(title.isNotBlank()&&cents>0)onSave(title,cents,type,category,wallet)}){Text("Save")}},dismissButton={TextButton(onClick=onClose){Text("Cancel")}})
}
